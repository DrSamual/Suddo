package com.example.admin.data

import android.util.Log
import com.example.admin.model.AdminOperator
import com.example.admin.model.AppConfig
import com.example.admin.model.CatalogProduct
import com.example.admin.model.ProductReportItem
import com.example.admin.model.ReportReason
import com.example.admin.model.ReportStatus
import com.example.admin.model.SponsoredCampaign
import com.example.admin.model.VerifiedBrand
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val TAG = "AdminRepository"
private const val BOOTSTRAP_ADMIN_EMAIL = "abdullahgalib0@gmail.com"

class AdminRepository(
    private val db: FirebaseFirestore
) {
    private val auth get() = Firebase.auth

    private fun requireUid(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Admin user must be signed in.")
    }

    private fun sanitizeDocId(raw: String): String {
        return raw.trim()
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(128)
            .ifBlank { "id_${System.currentTimeMillis()}" }
    }

    suspend fun verifyIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.isEmailVerified && user.email == BOOTSTRAP_ADMIN_EMAIL) return true
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Admin verification failed: ${e.message}")
            false
        }
    }

    fun observeAppConfig(): Flow<AppConfig> {
        if (auth.currentUser == null) return flowOf(AppConfig())
        return db.collection("app_config").document("settings")
            .snapshots()
            .map { doc ->
                val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (data == null) AppConfig()
                else AppConfig(
                    dailyFreeAiLimit = (data["dailyFreeAiLimit"] as? Number)?.toInt()?.coerceIn(1, 100) ?: 5,
                    sponsoredAdsEnabled = data["sponsoredAdsEnabled"] as? Boolean ?: true,
                    announcementBn = (data["announcementBn"] as? String).orEmpty(),
                    announcementEn = (data["announcementEn"] as? String).orEmpty()
                )
            }
    }

    suspend fun saveAppConfig(config: AppConfig): Result<Unit> = runCatching {
        val uid = requireUid()
        val ref = db.collection("app_config").document("settings")
        val payload = mapOf(
            "dailyFreeAiLimit" to config.dailyFreeAiLimit.coerceIn(1, 100).toLong(),
            "sponsoredAdsEnabled" to config.sponsoredAdsEnabled,
            "announcementBn" to config.announcementBn.trim().take(500),
            "announcementEn" to config.announcementEn.trim().take(500),
            "updatedBy" to uid.take(128),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(payload).await()
        } else {
            ref.update(payload).await()
        }
    }

    fun observeSponsoredCampaigns(): Flow<List<SponsoredCampaign>> {
        if (auth.currentUser == null) return flowOf(emptyList())
        return db.collection("sponsored_alternatives")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                    SponsoredCampaign(
                        id = doc.id,
                        name = (data["name"] as? String).orEmpty(),
                        brandAndCountry = (data["brandAndCountry"] as? String).orEmpty(),
                        categoryKeywords = (data["categoryKeywords"] as? String).orEmpty(),
                        reasonBn = (data["reasonBn"] as? String).orEmpty(),
                        reasonEn = (data["reasonEn"] as? String).orEmpty(),
                        actionUrl = data["actionUrl"] as? String,
                        bangladeshi = data["bangladeshi"] as? Boolean ?: true,
                        active = data["active"] as? Boolean ?: true,
                        priority = (data["priority"] as? Number)?.toInt() ?: 50,
                        impressions = (data["impressions"] as? Number)?.toInt() ?: 0,
                        clicks = (data["clicks"] as? Number)?.toInt() ?: 0,
                        createdBy = (data["createdBy"] as? String).orEmpty()
                    )
                }.sortedByDescending { it.priority }
            }
    }

    suspend fun saveSponsoredCampaign(campaign: SponsoredCampaign): Result<Unit> = runCatching {
        val uid = requireUid()
        val isNew = campaign.id.isBlank()
        val docId = if (isNew) "cmp_${System.currentTimeMillis()}" else sanitizeDocId(campaign.id)
        val ref = db.collection("sponsored_alternatives").document(docId)
        val cleanActionUrl = campaign.actionUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)

        val base = linkedMapOf<String, Any?>(
            "name" to campaign.name.trim().take(200).ifBlank { "Sponsored Product" },
            "brandAndCountry" to campaign.brandAndCountry.trim().take(200).ifBlank { "Bangladesh" },
            "categoryKeywords" to campaign.categoryKeywords.trim().take(400).ifBlank { "all" },
            "reasonBn" to campaign.reasonBn.trim().take(500).ifBlank { "মানসম্মত ও নিরাপদ পণ্য" },
            "reasonEn" to campaign.reasonEn.trim().take(500).ifBlank { "Quality trusted product" },
            "actionUrl" to cleanActionUrl,
            "bangladeshi" to campaign.bangladeshi,
            "active" to campaign.active,
            "priority" to campaign.priority.coerceIn(1, 100).toLong(),
            "impressions" to campaign.impressions.coerceAtLeast(0).toLong(),
            "clicks" to campaign.clicks.coerceAtLeast(0).toLong(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        if (isNew || !ref.get().await().exists()) {
            val createMap = base.toMutableMap().apply {
                this["createdBy"] = uid.take(128)
                this["createdAt"] = FieldValue.serverTimestamp()
            }
            ref.set(createMap).await()
        } else {
            ref.update(base).await()
        }
    }

    suspend fun deleteSponsoredCampaign(id: String): Result<Unit> = runCatching {
        requireUid()
        db.collection("sponsored_alternatives").document(sanitizeDocId(id)).delete().await()
    }

    fun observeVerifiedBrands(): Flow<List<VerifiedBrand>> {
        if (auth.currentUser == null) return flowOf(emptyList())
        return db.collection("verified_brands")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                    VerifiedBrand(
                        id = doc.id,
                        brandName = (data["brandName"] as? String).orEmpty(),
                        motherCompany = (data["motherCompany"] as? String).orEmpty(),
                        country = (data["country"] as? String).orEmpty(),
                        verificationTipBn = (data["verificationTipBn"] as? String).orEmpty(),
                        verificationTipEn = (data["verificationTipEn"] as? String).orEmpty(),
                        officialUrl = data["officialUrl"] as? String,
                        active = data["active"] as? Boolean ?: true,
                        verifiedBy = (data["verifiedBy"] as? String).orEmpty()
                    )
                }.sortedBy { it.brandName.lowercase() }
            }
    }

    suspend fun saveVerifiedBrand(brand: VerifiedBrand): Result<Unit> = runCatching {
        val uid = requireUid()
        val isNew = brand.id.isBlank()
        val docId = if (isNew) {
            "br_${sanitizeDocId(brand.brandName.lowercase())}_${System.currentTimeMillis() % 10000}"
        } else {
            sanitizeDocId(brand.id)
        }
        val ref = db.collection("verified_brands").document(docId)
        val cleanUrl = brand.officialUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)

        val base = linkedMapOf<String, Any?>(
            "brandName" to brand.brandName.trim().take(200).ifBlank { "Verified Brand" },
            "motherCompany" to brand.motherCompany.trim().take(200).ifBlank { "Parent Company" },
            "country" to brand.country.trim().take(150).ifBlank { "Bangladesh" },
            "verificationTipBn" to brand.verificationTipBn.trim().take(500).ifBlank { "অফিসিয়াল সিল ও মেয়াদ যাচাই করে কিনুন।" },
            "verificationTipEn" to brand.verificationTipEn.trim().take(500).ifBlank { "Check official seal and expiry date before purchase." },
            "officialUrl" to cleanUrl,
            "active" to brand.active,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        if (isNew || !ref.get().await().exists()) {
            val createMap = base.toMutableMap().apply {
                this["verifiedBy"] = uid.take(128)
                this["createdAt"] = FieldValue.serverTimestamp()
            }
            ref.set(createMap).await()
        } else {
            ref.update(base).await()
        }
    }

    suspend fun deleteVerifiedBrand(id: String): Result<Unit> = runCatching {
        requireUid()
        db.collection("verified_brands").document(sanitizeDocId(id)).delete().await()
    }

    fun observeReports(): Flow<List<ProductReportItem>> {
        if (auth.currentUser == null) return flowOf(emptyList())
        return db.collection("product_reports")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                    val reasonName = data["reason"] as? String ?: ReportReason.WRONG_INFO.name
                    val statusName = data["status"] as? String ?: ReportStatus.OPEN.name
                    ProductReportItem(
                        id = doc.id,
                        barcode = (data["barcode"] as? String).orEmpty(),
                        productName = (data["productName"] as? String).orEmpty(),
                        reason = enumValues<ReportReason>().firstOrNull { it.name == reasonName } ?: ReportReason.OTHER,
                        details = (data["details"] as? String).orEmpty(),
                        reporterUid = (data["reporterUid"] as? String).orEmpty(),
                        reporterEmail = data["reporterEmail"] as? String,
                        status = enumValues<ReportStatus>().firstOrNull { it.name == statusName } ?: ReportStatus.OPEN,
                        adminNote = data["adminNote"] as? String
                    )
                }
            }
    }

    suspend fun updateReportStatus(reportId: String, status: ReportStatus, adminNote: String): Result<Unit> = runCatching {
        requireUid()
        db.collection("product_reports").document(sanitizeDocId(reportId))
            .update(
                mapOf(
                    "status" to status.name,
                    "adminNote" to adminNote.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }

    suspend fun deleteReport(reportId: String): Result<Unit> = runCatching {
        requireUid()
        db.collection("product_reports").document(sanitizeDocId(reportId)).delete().await()
    }

    fun observeCatalogProducts(): Flow<List<CatalogProduct>> {
        if (auth.currentUser == null) return flowOf(emptyList())
        return db.collection("products")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                    CatalogProduct(
                        id = doc.id,
                        barcode = (data["barcode"] as? String).orEmpty(),
                        name = (data["name"] as? String).orEmpty(),
                        brand = (data["brand"] as? String).orEmpty(),
                        motherCompany = (data["motherCompany"] as? String).orEmpty(),
                        originCountry = (data["originCountry"] as? String).orEmpty(),
                        categories = (data["categories"] as? String).orEmpty(),
                        healthGrade = (data["healthGrade"] as? String) ?: "MODERATE",
                        healthScore = (data["healthScore"] as? Number)?.toInt() ?: 50,
                        healthSummary = (data["healthSummary"] as? String).orEmpty(),
                        halalStatus = (data["halalStatus"] as? String) ?: "UNKNOWN",
                        halalDetails = (data["halalDetails"] as? String).orEmpty(),
                        scanCount = (data["scanCount"] as? Number)?.toInt() ?: 1,
                        dataSource = (data["dataSource"] as? String).orEmpty()
                    )
                }
            }
    }

    suspend fun updateCatalogProduct(product: CatalogProduct): Result<Unit> = runCatching {
        requireUid()
        val ref = db.collection("products").document(sanitizeDocId(product.id))
        val updates = linkedMapOf<String, Any>(
            "name" to product.name.trim().take(300).ifBlank { "Product #${product.barcode}" },
            "brand" to product.brand.trim().take(200),
            "motherCompany" to product.motherCompany.trim().take(200).ifBlank { "Unknown" },
            "healthGrade" to product.healthGrade,
            "healthScore" to product.healthScore.coerceIn(0, 100).toLong(),
            "healthSummary" to product.healthSummary.trim().take(1000),
            "halalStatus" to product.halalStatus,
            "halalDetails" to product.halalDetails.trim().take(1500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (product.originCountry.isNotBlank()) {
            updates["originCountry"] = product.originCountry.trim().take(150)
        }
        if (product.categories.isNotBlank()) {
            updates["categories"] = product.categories.trim().take(500)
        }
        ref.update(updates).await()
    }

    suspend fun deleteCatalogProduct(docId: String): Result<Unit> = runCatching {
        requireUid()
        db.collection("products").document(sanitizeDocId(docId)).delete().await()
    }

    fun observeAdmins(): Flow<List<AdminOperator>> {
        val email = auth.currentUser?.email
        if (email != BOOTSTRAP_ADMIN_EMAIL) return flowOf(emptyList())
        return db.collection("admins")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                    AdminOperator(
                        uid = (data["uid"] as? String) ?: doc.id,
                        email = (data["email"] as? String).orEmpty(),
                        name = (data["name"] as? String).orEmpty(),
                        addedBy = (data["addedBy"] as? String).orEmpty()
                    )
                }
            }
    }

    suspend fun addAdmin(uidInput: String, emailInput: String, nameInput: String): Result<Unit> = runCatching {
        val currentUid = requireUid()
        val cleanUid = sanitizeDocId(uidInput)
        val ref = db.collection("admins").document(cleanUid)
        ref.set(
            mapOf(
                "uid" to cleanUid,
                "email" to emailInput.trim().take(200),
                "name" to nameInput.trim().take(200).ifBlank { "Admin" },
                "addedBy" to currentUid.take(128),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun removeAdmin(uid: String): Result<Unit> = runCatching {
        requireUid()
        db.collection("admins").document(sanitizeDocId(uid)).delete().await()
    }
}
