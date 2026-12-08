package com.example.data.remote

import com.example.data.ai.ProductAlternative
import com.example.data.model.AppConfig
import com.example.data.model.HalalStatus
import com.example.data.model.HealthGrade
import com.example.data.model.ProductInfo
import com.example.data.model.ReportReason
import com.example.data.model.SponsoredAlternative
import com.example.data.model.VerifiedBrand
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Cloud Firestore data source managing:
 * 1. Shared product catalog at `/products/{barcode}`
 * 2. Per-user scan history and bookmarks at `/users/{userId}/scans/{barcode}`
 *
 * Always injected with the named `FirebaseFirestore` instance obtained from `R.string.firestore_database_id`.
 */
class FirestoreProductDataSource(
    private val db: FirebaseFirestore
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun sanitizeDocId(barcode: String): String {
        return barcode.trim()
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(128)
            .ifBlank { "unknown" }
    }

    /**
     * Fetches a shared product profile from `/products/{barcode}` if available.
     */
    suspend fun getSharedProduct(barcode: String): ProductInfo? {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return null

        val docId = sanitizeDocId(barcode)
        val docRef = db.collection("products").document(docId)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) return null
            snapshotToProductInfo(snap, barcode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, docRef.path)
            null
        }
    }

    /**
     * Saves a newly analyzed product to `/products/{barcode}` or updates an existing shared product
     * while strictly preserving immutable `contributedBy` and `createdAt` fields.
     */
    suspend fun saveOrUpdateSharedProduct(product: ProductInfo): Result<Unit> {
        var docPath = "products/${sanitizeDocId(product.barcode)}"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(product.barcode)
            val docRef = db.collection("products").document(docId)
            docPath = docRef.path

            val existing = docRef.get().await()
            if (!existing.exists()) {
                val createMap = buildProductCreateMap(product, uid)
                docRef.set(createMap).await()
            } else {
                val updateMap = buildProductUpdateMap(product)
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Atomically increments `scanCount` when a product is served from the shared cloud database.
     */
    suspend fun incrementScanCount(barcode: String): Result<Unit> {
        var docPath = "products/${sanitizeDocId(barcode)}"
        return try {
            requireUserId()
            val docId = sanitizeDocId(barcode)
            val docRef = db.collection("products").document(docId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "scanCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Observes the authenticated user's scan history in real time from `/users/{userId}/scans`.
     */
    fun observeUserScans(userId: String): Flow<List<ProductInfo>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/scans"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("scans")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        snapshotToUserScanSummary(doc)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        FirestoreErrorHandler.handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Upserts the user's personal scan record under `/users/{userId}/scans/{barcode}`.
     */
    suspend fun upsertUserScan(product: ProductInfo, bookmarked: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scans/${sanitizeDocId(product.barcode)}"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(product.barcode)
            val docRef = db.collection("users").document(uid).collection("scans").document(docId)
            docPath = docRef.path

            val existing = docRef.get().await()
            val safeName = product.name.trim().take(300).ifBlank { "Product #${product.barcode}" }
            val safeBrand = product.brand.trim().take(200)
            val safeMother = product.motherCompany.trim().take(200).ifBlank { "Unknown" }
            val safeScore = product.healthScore.coerceIn(0, 100).toLong()
            val safeImage = product.imageUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000)

            if (!existing.exists()) {
                val createMap = linkedMapOf<String, Any?>(
                    "userId" to uid,
                    "barcode" to product.barcode.trim().take(128).ifBlank { docId },
                    "name" to safeName,
                    "brand" to safeBrand,
                    "motherCompany" to safeMother,
                    "healthGrade" to product.healthGrade.name,
                    "healthScore" to safeScore,
                    "halalStatus" to product.halalStatus.name,
                    "imageUrl" to safeImage,
                    "bookmarked" to bookmarked,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
            } else {
                val updateMap = linkedMapOf<String, Any?>(
                    "name" to safeName,
                    "brand" to safeBrand,
                    "motherCompany" to safeMother,
                    "healthGrade" to product.healthGrade.name,
                    "healthScore" to safeScore,
                    "halalStatus" to product.halalStatus.name,
                    "imageUrl" to safeImage,
                    "bookmarked" to bookmarked,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserScanBookmark(barcode: String, bookmarked: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scans/${sanitizeDocId(barcode)}"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(barcode)
            val docRef = db.collection("users").document(uid).collection("scans").document(docId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "bookmarked" to bookmarked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUserScan(barcode: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scans/${sanitizeDocId(barcode)}"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(barcode)
            val docRef = db.collection("users").document(uid).collection("scans").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearUserScans(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scans"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("scans")
            path = colRef.path
            val docs = colRef.get().await().documents
            if (docs.isNotEmpty()) {
                val batch = db.batch()
                docs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun getAppConfig(): AppConfig {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return AppConfig()
        val docRef = db.collection("app_config").document("settings")
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) return AppConfig()
            val data = snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return AppConfig()
            AppConfig(
                dailyFreeAiLimit = (data["dailyFreeAiLimit"] as? Number)?.toInt()?.coerceIn(1, 100) ?: 5,
                sponsoredAdsEnabled = data["sponsoredAdsEnabled"] as? Boolean ?: true,
                announcementBn = data["announcementBn"] as? String ?: "",
                announcementEn = data["announcementEn"] as? String ?: ""
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, docRef.path)
            AppConfig()
        }
    }

    suspend fun isUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.isEmailVerified && user.email == "abdullahgalib0@gmail.com") return true
        val docRef = db.collection("admins").document(user.uid)
        return try {
            docRef.get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun getActiveVerifiedBrand(brand: String, motherCompany: String): VerifiedBrand? {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return null
        val brandLower = brand.trim().lowercase()
        val motherLower = motherCompany.trim().lowercase()
        if (brandLower.isBlank() && motherLower.isBlank()) return null

        return try {
            val snaps = db.collection("verified_brands")
                .whereEqualTo("active", true)
                .get()
                .await()
            snaps.documents.firstNotNullOfOrNull { doc ->
                val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@firstNotNullOfOrNull null
                val bName = (data["brandName"] as? String).orEmpty()
                val mComp = (data["motherCompany"] as? String).orEmpty()
                val bLower = bName.trim().lowercase()
                val mLower = mComp.trim().lowercase()
                val matches = (bLower.isNotBlank() && (bLower in brandLower || brandLower in bLower || bLower in motherLower)) ||
                    (mLower.isNotBlank() && (mLower in motherLower || motherLower in mLower))
                if (!matches) return@firstNotNullOfOrNull null
                VerifiedBrand(
                    id = doc.id,
                    brandName = bName,
                    motherCompany = mComp,
                    country = (data["country"] as? String).orEmpty(),
                    verificationTipBn = (data["verificationTipBn"] as? String).orEmpty(),
                    verificationTipEn = (data["verificationTipEn"] as? String).orEmpty(),
                    officialUrl = data["officialUrl"] as? String,
                    active = true,
                    verifiedBy = (data["verifiedBy"] as? String).orEmpty()
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, "verified_brands")
            null
        }
    }

    suspend fun getMatchingSponsoredAlternatives(
        productName: String,
        brand: String,
        categories: String?
    ): List<SponsoredAlternative> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return emptyList()
        val searchHaystack = "$productName $brand ${categories.orEmpty()}".lowercase()

        return try {
            val snaps = db.collection("sponsored_alternatives")
                .whereEqualTo("active", true)
                .get()
                .await()

            val allActive = snaps.documents.mapNotNull { doc ->
                val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                SponsoredAlternative(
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
            }

            val keywordMatched = allActive.filter { item ->
                val keywords = item.categoryKeywords.split(",", " ").map { it.trim().lowercase() }.filter { it.length >= 2 }
                keywords.any { kw -> kw == "all" || kw == "general" || kw in searchHaystack }
            }

            val selected = keywordMatched
                .sortedByDescending { it.priority }
                .take(2)
            selected
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, "sponsored_alternatives")
            emptyList()
        }
    }

    suspend fun recordSponsoredImpression(campaignId: String): Result<Unit> {
        if (campaignId.isBlank()) return Result.success(Unit)
        val docRef = db.collection("sponsored_alternatives").document(campaignId)
        return try {
            requireUserId()
            docRef.update(
                mapOf(
                    "impressions" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordSponsoredClick(campaignId: String): Result<Unit> {
        if (campaignId.isBlank()) return Result.success(Unit)
        val docRef = db.collection("sponsored_alternatives").document(campaignId)
        return try {
            requireUserId()
            docRef.update(
                mapOf(
                    "clicks" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun getCachedAlternatives(barcode: String): List<ProductAlternative>? {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return null
        val docId = sanitizeDocId(barcode)
        val docRef = db.collection("product_alternatives").document(docId)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) return null
            val list = snap.get("alternatives") as? List<*> ?: return null
            list.mapNotNull { entry ->
                val map = entry as? Map<*, *> ?: return@mapNotNull null
                val name = (map["name"] as? String).orEmpty()
                if (name.isBlank()) return@mapNotNull null
                ProductAlternative(
                    name = name,
                    brandAndCountry = (map["brandAndCountry"] as? String).orEmpty(),
                    reasonBn = (map["reasonBn"] as? String).orEmpty(),
                    reasonEn = (map["reasonEn"] as? String).orEmpty(),
                    isBangladeshi = map["bangladeshi"] as? Boolean ?: false
                )
            }.takeIf { it.isNotEmpty() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, docRef.path)
            null
        }
    }

    suspend fun saveCachedAlternatives(barcode: String, alternatives: List<ProductAlternative>): Result<Unit> {
        if (alternatives.isEmpty()) return Result.success(Unit)
        val docId = sanitizeDocId(barcode)
        val docRef = db.collection("product_alternatives").document(docId)
        return try {
            val uid = requireUserId()
            val mappedList = alternatives.take(5).map { alt ->
                mapOf(
                    "name" to alt.name.take(200),
                    "brandAndCountry" to alt.brandAndCountry.take(200),
                    "reasonBn" to alt.reasonBn.take(500),
                    "reasonEn" to alt.reasonEn.take(500),
                    "bangladeshi" to alt.isBangladeshi
                )
            }
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "barcode" to barcode.trim().take(128).ifBlank { docId },
                        "alternatives" to mappedList,
                        "contributedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "alternatives" to mappedList,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitProductReport(
        barcode: String,
        productName: String,
        reason: ReportReason,
        details: String,
        reporterEmail: String?
    ): Result<Unit> {
        val docId = "rep_${System.currentTimeMillis()}_${kotlin.math.abs(barcode.hashCode())}"
        val docRef = db.collection("product_reports").document(docId)
        return try {
            val uid = requireUserId()
            val payload = linkedMapOf<String, Any?>(
                "barcode" to barcode.trim().take(128).ifBlank { "unknown" },
                "productName" to productName.trim().take(300).ifBlank { "Product #$barcode" },
                "reason" to reason.name,
                "details" to details.trim().take(1000),
                "reporterUid" to uid,
                "reporterEmail" to reporterEmail?.trim()?.takeIf { it.isNotBlank() }?.take(200),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    private fun buildProductCreateMap(product: ProductInfo, uid: String): Map<String, Any> {
        val map = buildProductBaseMap(product)
        map["barcode"] = product.barcode.trim().take(128).ifBlank { sanitizeDocId(product.barcode) }
        map["contributedBy"] = uid.take(128)
        map["scanCount"] = product.scanCount.coerceAtLeast(1).toLong()
        map["createdAt"] = FieldValue.serverTimestamp()
        map["updatedAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun buildProductUpdateMap(product: ProductInfo): Map<String, Any> {
        val map = buildProductBaseMap(product)
        map["scanCount"] = FieldValue.increment(1L)
        map["updatedAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun buildProductBaseMap(product: ProductInfo): LinkedHashMap<String, Any?> {
        val safeName = product.name.trim().take(300).ifBlank { "Product #${product.barcode}" }
        val safeBrand = product.brand.trim().take(200)
        val safeMother = product.motherCompany.trim().take(200).ifBlank { "Unknown" }
        val safeAdditives = product.additives.map { it.trim() }.filter { it.isNotBlank() }.take(30)
        val safeAllergens = product.allergens.map { it.trim() }.filter { it.isNotBlank() }.take(20)
        val safeNova = product.novaGroup?.takeIf { it in 1..4 }?.toLong()

        return linkedMapOf(
            "name" to safeName,
            "brand" to safeBrand,
            "imageUrl" to product.imageUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000),
            "quantity" to product.quantity?.trim()?.takeIf { it.isNotBlank() }?.take(100),
            "categories" to product.categories?.trim()?.takeIf { it.isNotBlank() }?.take(500),
            "originCountry" to product.originCountry?.trim()?.takeIf { it.isNotBlank() }?.take(150),
            "motherCompany" to safeMother,
            "motherCompanyCountry" to product.motherCompanyCountry?.trim()?.takeIf { it.isNotBlank() }?.take(150),
            "corporateDetails" to product.corporateDetails.trim().take(2000),
            "healthGrade" to product.healthGrade.name,
            "healthScore" to product.healthScore.coerceIn(0, 100).toLong(),
            "healthSummary" to product.healthSummary.trim().take(1000),
            "nutriScore" to product.nutriScore?.trim()?.takeIf { it.isNotBlank() }?.take(10),
            "novaGroup" to safeNova,
            "energyKcal" to product.energyKcal?.takeIf { it.isFinite() && it >= 0.0 },
            "sugarGrams" to product.sugarGrams?.takeIf { it.isFinite() && it >= 0.0 },
            "fatGrams" to product.fatGrams?.takeIf { it.isFinite() && it >= 0.0 },
            "saturatedFatGrams" to product.saturatedFatGrams?.takeIf { it.isFinite() && it >= 0.0 },
            "sodiumMg" to product.sodiumMg?.takeIf { it.isFinite() && it >= 0.0 },
            "proteinGrams" to product.proteinGrams?.takeIf { it.isFinite() && it >= 0.0 },
            "halalStatus" to product.halalStatus.name,
            "halalDetails" to product.halalDetails.trim().take(1500),
            "ingredientsText" to product.ingredientsText.trim().take(4000),
            "additives" to safeAdditives,
            "allergens" to safeAllergens,
            "aiThinkingAnalysis" to product.aiThinkingAnalysis.trim().take(8000),
            "dataSource" to product.dataSource.trim().take(200).ifBlank { "Firebase Cloud" },
            "aiAnalyzed" to product.isAiAnalyzed
        )
    }

    private fun snapshotToProductInfo(doc: DocumentSnapshot, fallbackBarcode: String): ProductInfo? {
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val gradeStr = data["healthGrade"] as? String ?: HealthGrade.UNKNOWN.name
        val halalStr = data["halalStatus"] as? String ?: HalalStatus.UNKNOWN.name
        val grade = enumValues<HealthGrade>().firstOrNull { it.name == gradeStr } ?: HealthGrade.UNKNOWN
        val halal = enumValues<HalalStatus>().firstOrNull { it.name == halalStr } ?: HalalStatus.UNKNOWN

        val additives = (data["additives"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val allergens = (data["allergens"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val updatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

        return ProductInfo(
            barcode = (data["barcode"] as? String)?.ifBlank { fallbackBarcode } ?: fallbackBarcode,
            name = data["name"] as? String ?: "Product #$fallbackBarcode",
            brand = data["brand"] as? String ?: "",
            imageUrl = data["imageUrl"] as? String,
            quantity = data["quantity"] as? String,
            categories = data["categories"] as? String,
            originCountry = data["originCountry"] as? String,
            motherCompany = data["motherCompany"] as? String ?: "Unknown",
            motherCompanyCountry = data["motherCompanyCountry"] as? String,
            corporateDetails = data["corporateDetails"] as? String ?: "",
            healthGrade = grade,
            healthScore = (data["healthScore"] as? Number)?.toInt() ?: 50,
            healthSummary = data["healthSummary"] as? String ?: "",
            nutriScore = data["nutriScore"] as? String,
            novaGroup = (data["novaGroup"] as? Number)?.toInt(),
            energyKcal = (data["energyKcal"] as? Number)?.toDouble(),
            sugarGrams = (data["sugarGrams"] as? Number)?.toDouble(),
            fatGrams = (data["fatGrams"] as? Number)?.toDouble(),
            saturatedFatGrams = (data["saturatedFatGrams"] as? Number)?.toDouble(),
            sodiumMg = (data["sodiumMg"] as? Number)?.toDouble(),
            proteinGrams = (data["proteinGrams"] as? Number)?.toDouble(),
            halalStatus = halal,
            halalDetails = data["halalDetails"] as? String ?: "",
            ingredientsText = data["ingredientsText"] as? String ?: "",
            additives = additives,
            allergens = allergens,
            aiThinkingAnalysis = data["aiThinkingAnalysis"] as? String ?: "",
            isAiAnalyzed = data["aiAnalyzed"] as? Boolean ?: true,
            dataSource = data["dataSource"] as? String ?: "Firebase Cloud",
            scanCount = (data["scanCount"] as? Number)?.toInt() ?: 1,
            contributedBy = data["contributedBy"] as? String,
            isBookmarked = false,
            scannedAt = updatedTs?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    private fun snapshotToUserScanSummary(doc: DocumentSnapshot): ProductInfo? {
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val barcode = data["barcode"] as? String ?: doc.id
        val gradeStr = data["healthGrade"] as? String ?: HealthGrade.UNKNOWN.name
        val halalStr = data["halalStatus"] as? String ?: HalalStatus.UNKNOWN.name
        val grade = enumValues<HealthGrade>().firstOrNull { it.name == gradeStr } ?: HealthGrade.UNKNOWN
        val halal = enumValues<HalalStatus>().firstOrNull { it.name == halalStr } ?: HalalStatus.UNKNOWN
        val updatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

        return ProductInfo(
            barcode = barcode,
            name = data["name"] as? String ?: "Product #$barcode",
            brand = data["brand"] as? String ?: "",
            imageUrl = data["imageUrl"] as? String,
            motherCompany = data["motherCompany"] as? String ?: "Unknown",
            healthGrade = grade,
            healthScore = (data["healthScore"] as? Number)?.toInt() ?: 50,
            halalStatus = halal,
            isBookmarked = data["bookmarked"] as? Boolean ?: false,
            dataSource = "Firebase Sync",
            scannedAt = updatedTs?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}
