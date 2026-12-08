package com.example.data.repository

import android.util.Log
import com.example.data.ai.AiProductAnalyzer
import com.example.data.ai.ProductAlternative
import com.example.data.local.ProductDao
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.model.AppConfig
import com.example.data.model.HealthGrade
import com.example.data.model.OpenFoodFactsProduct
import com.example.data.model.ProductInfo
import com.example.data.model.ReportReason
import com.example.data.model.SponsoredAlternative
import com.example.data.model.VerifiedBrand
import com.example.data.remote.FirestoreProductDataSource
import com.example.data.remote.OpenFoodFactsApi
import com.example.data.remote.UpcItemDbApi
import com.example.data.remote.WikipediaSearchApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

private const val TAG = "ProductRepository"

class ProductRepository(
    private val productDao: ProductDao,
    private val openFoodFactsApi: OpenFoodFactsApi,
    private val upcItemDbApi: UpcItemDbApi,
    private val wikipediaApi: WikipediaSearchApi,
    private val firestoreDataSource: FirestoreProductDataSource,
    private val aiAnalyzer: AiProductAnalyzer = AiProductAnalyzer(),
    private val currentUserId: String
) {

    /**
     * Combines real-time Cloud Firestore user scans with full Room details so cross-device scans
     * appear automatically while preserving rich local product cache fields.
     */
    fun observeHistory(): Flow<List<ProductInfo>> {
        val localFlow = productDao.getAllScannedProducts().map { list -> list.map { it.toDomain() } }
        val cloudFlow = firestoreDataSource.observeUserScans(currentUserId)

        return combine(cloudFlow, localFlow) { cloudScans, localScans ->
            val localMap = localScans.associateBy { it.barcode }
            val merged = mutableMapOf<String, ProductInfo>()

            cloudScans.forEach { cloudSummary ->
                val localFull = localMap[cloudSummary.barcode]
                merged[cloudSummary.barcode] = if (localFull != null) {
                    localFull.copy(
                        isBookmarked = cloudSummary.isBookmarked,
                        scannedAt = maxOf(localFull.scannedAt, cloudSummary.scannedAt)
                    )
                } else {
                    cloudSummary
                }
            }

            localScans.forEach { localItem ->
                if (!merged.containsKey(localItem.barcode)) {
                    merged[localItem.barcode] = localItem
                }
            }

            merged.values.sortedByDescending { it.scannedAt }
        }
    }

    /**
     * Looks up a product by barcode:
     * 1. Checks shared Firebase Firestore catalog (`/products/{barcode}`) first (unless forceRefresh).
     * 2. Falls back to Room cache if offline and already AI-analyzed.
     * 3. Searches multiple online sources (OpenFoodFacts, OpenProductsFacts, OpenBeautyFacts,
     *    UPCitemdb, Wikipedia) for product specs, ingredients, and nutrition metrics.
     * 4. Evaluates corporate lineage, health score, and Halal status using Gemini 4 Carbon (High Thinking).
     * 5. Saves result to Cloud Firestore (`/products/{barcode}` & `/users/{uid}/scans/{barcode}`) and Room.
     */
    suspend fun getProductDetails(barcode: String, forceRefresh: Boolean = false): ProductInfo {
        val cleanBarcode = barcode.trim()
        val localCached = productDao.getProductByBarcode(cleanBarcode)?.toDomain()
        val existingBookmark = localCached?.isBookmarked ?: false

        // 1. Check Shared Firebase Firestore Catalog (only short-circuit if fully identified)
        if (!forceRefresh) {
            val cloudProduct = firestoreDataSource.getSharedProduct(cleanBarcode)
            if (cloudProduct != null && !cloudProduct.isUnidentified) {
                val served = cloudProduct.copy(
                    isBookmarked = existingBookmark,
                    scanCount = cloudProduct.scanCount + 1,
                    dataSource = formatCloudSource(cloudProduct.dataSource),
                    scannedAt = System.currentTimeMillis()
                )
                productDao.insertProduct(served.toEntity())
                firestoreDataSource.incrementScanCount(cleanBarcode)
                firestoreDataSource.upsertUserScan(served, existingBookmark)
                return served
            }
        }

        // 2. If offline / cached locally with complete identified details and not forced
        if (!forceRefresh && localCached != null && localCached.isAiAnalyzed && !localCached.isUnidentified && localCached.corporateDetails.isNotBlank()) {
            firestoreDataSource.saveOrUpdateSharedProduct(localCached)
            firestoreDataSource.upsertUserScan(localCached, existingBookmark)
            return localCached
        }

        // 3. Search Online Sources in parallel
        var productName = localCached?.name?.takeUnless { it.startsWith("Product #") } ?: ""
        var brandName = localCached?.brand ?: ""
        var imageUrl = localCached?.imageUrl
        var quantity = localCached?.quantity
        var categories = localCached?.categories
        var originCountry = localCached?.originCountry
        var ingredients = localCached?.ingredientsText ?: ""
        var nutriScore = localCached?.nutriScore
        var novaGroup = localCached?.novaGroup
        var energyKcal = localCached?.energyKcal
        var sugarGrams = localCached?.sugarGrams
        var fatGrams = localCached?.fatGrams
        var satFatGrams = localCached?.saturatedFatGrams
        var sodiumMg = localCached?.sodiumMg
        var proteinGrams = localCached?.proteinGrams
        val additives = localCached?.additives?.toMutableList() ?: mutableListOf()
        val allergens = localCached?.allergens?.toMutableList() ?: mutableListOf()
        val discoveredSources = mutableListOf<String>()
        val webContextBuilder = StringBuilder()

        coroutineScope {
            val offFoodDeferred = async {
                fetchOpenFacts("https://world.openfoodfacts.org/api/v2/product/$cleanBarcode.json")
            }
            val offProductsDeferred = async {
                fetchOpenFacts("https://world.openproductsfacts.org/api/v2/product/$cleanBarcode.json")
            }
            val offBeautyDeferred = async {
                fetchOpenFacts("https://world.openbeautyfacts.org/api/v2/product/$cleanBarcode.json")
            }
            val upcDeferred = async {
                fetchUpcItemDb(cleanBarcode)
            }

            val foodProduct = offFoodDeferred.await()
            val generalProduct = if (foodProduct == null) offProductsDeferred.await() else null
            val beautyProduct = if (foodProduct == null && generalProduct == null) offBeautyDeferred.await() else null
            val upcItem = upcDeferred.await()

            val matchedFacts: Pair<String, OpenFoodFactsProduct>? = when {
                foodProduct != null -> "OpenFoodFacts" to foodProduct
                generalProduct != null -> "OpenProductsFacts" to generalProduct
                beautyProduct != null -> "OpenBeautyFacts" to beautyProduct
                else -> null
            }

            if (matchedFacts != null) {
                val (sourceName, p) = matchedFacts
                discoveredSources.add(sourceName)
                productName = p.productName?.takeIf { it.isNotBlank() } ?: productName
                brandName = p.brands?.takeIf { it.isNotBlank() } ?: brandName
                imageUrl = p.imageFrontUrl ?: p.imageUrl ?: imageUrl
                quantity = p.quantity ?: quantity
                categories = p.categories ?: categories
                originCountry = p.countries ?: p.manufacturingPlaces ?: originCountry
                ingredients = p.ingredientsText ?: ingredients
                nutriScore = p.nutriScoreGrade ?: nutriScore
                novaGroup = p.novaGroup ?: novaGroup
                p.additivesTags?.forEach { if (!additives.contains(it)) additives.add(it) }
                p.allergensTags?.forEach { if (!allergens.contains(it)) allergens.add(it) }

                val n = p.nutriments
                if (n != null) {
                    energyKcal = n.energyKcal100g ?: energyKcal
                    sugarGrams = n.sugars100g ?: sugarGrams
                    fatGrams = n.fat100g ?: fatGrams
                    satFatGrams = n.saturatedFat100g ?: satFatGrams
                    sodiumMg = n.sodium100g?.times(1000) ?: sodiumMg
                    proteinGrams = n.proteins100g ?: proteinGrams
                }
            }

            if (upcItem != null) {
                discoveredSources.add("UPCitemdb")
                if (productName.isBlank()) productName = upcItem.title?.takeIf { it.isNotBlank() } ?: productName
                if (brandName.isBlank()) brandName = upcItem.brand?.takeIf { it.isNotBlank() } ?: brandName
                if (categories.isNullOrBlank()) categories = upcItem.category
                if (quantity.isNullOrBlank()) quantity = upcItem.size ?: upcItem.weight
                if (imageUrl.isNullOrBlank()) imageUrl = upcItem.images?.firstOrNull { it.isNotBlank() }
                upcItem.description?.takeIf { it.isNotBlank() }?.let {
                    webContextBuilder.append("UPCitemdb Description: ").append(it).append('\n')
                }
            }
        }

        // Enrich with Wikipedia search when we have product name or brand (or barcode fallback)
        val wikiQuery = listOf(brandName, productName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { cleanBarcode }

        val wikiSummary = fetchWikipediaContext(wikiQuery)
        if (!wikiSummary.isNullOrBlank()) {
            discoveredSources.add("Wikipedia")
            webContextBuilder.append("Wikipedia Context: ").append(wikiSummary)
        }

        if (productName.isBlank()) {
            productName = "Product #$cleanBarcode"
        }

        // 4. Score & evaluate with Gemini 4 Hydrogen + Google Search Grounding
        val aiResult = aiAnalyzer.analyzeProduct(
            barcode = cleanBarcode,
            productName = productName,
            brand = brandName,
            ingredients = ingredients,
            categories = categories,
            webContext = webContextBuilder.toString().takeIf { it.isNotBlank() },
            nutriScore = nutriScore,
            novaGroup = novaGroup,
            sugarGrams = sugarGrams,
            saturatedFatGrams = satFatGrams,
            sodiumMg = sodiumMg
        )

        // If online DBs missed the barcode, apply product identity discovered via Google Search Grounding
        if (productName == "Product #$cleanBarcode" || productName.isBlank()) {
            aiResult.resolvedName?.let { productName = it }
        }
        if (brandName.isBlank()) {
            aiResult.resolvedBrand?.let { brandName = it }
        }
        if (categories.isNullOrBlank()) {
            aiResult.resolvedCategory?.let { categories = it }
        }
        if (quantity.isNullOrBlank()) {
            aiResult.resolvedQuantity?.let { quantity = it }
        }
        if (ingredients.isBlank()) {
            aiResult.resolvedIngredients?.let { ingredients = it }
        }

        aiResult.flaggedAdditives.forEach { if (!additives.contains(it)) additives.add(it) }
        aiResult.flaggedAllergens.forEach { if (!allergens.contains(it)) allergens.add(it) }

        if (aiResult.isAiAnalyzed) {
            if (aiResult.usedGoogleSearch) discoveredSources.add("Google Search")
            discoveredSources.add("Gemini AI")
        } else {
            discoveredSources.add("Smart Rule Engine")
        }

        val sourceSummary = discoveredSources.distinct().joinToString(" + ").ifBlank { "Online Search" }

        val finalProduct = ProductInfo(
            barcode = cleanBarcode,
            name = productName,
            brand = if (brandName.isBlank()) aiResult.motherCompany else brandName,
            imageUrl = imageUrl,
            quantity = quantity,
            categories = categories,
            originCountry = originCountry ?: aiResult.motherCompanyCountry,
            motherCompany = aiResult.motherCompany,
            motherCompanyCountry = aiResult.motherCompanyCountry,
            corporateDetails = aiResult.corporateDetails,
            healthGrade = aiResult.healthGrade,
            healthScore = aiResult.healthScore,
            healthSummary = aiResult.healthSummaryBn.ifBlank { aiResult.healthSummaryEn },
            nutriScore = nutriScore ?: mapGradeToNutri(aiResult.healthGrade),
            novaGroup = (novaGroup ?: 3).coerceIn(1, 4),
            energyKcal = energyKcal,
            sugarGrams = sugarGrams,
            fatGrams = fatGrams,
            saturatedFatGrams = satFatGrams,
            sodiumMg = sodiumMg,
            proteinGrams = proteinGrams,
            halalStatus = aiResult.halalStatus,
            halalDetails = aiResult.halalDetailsBn,
            ingredientsText = ingredients,
            additives = additives,
            allergens = allergens,
            aiThinkingAnalysis = aiResult.deepThinkingAnalysis,
            isAiAnalyzed = aiResult.isAiAnalyzed,
            dataSource = sourceSummary,
            scanCount = (localCached?.scanCount ?: 0) + 1,
            contributedBy = currentUserId,
            isBookmarked = existingBookmark,
            scannedAt = System.currentTimeMillis()
        )

        // 5. Save to Room & Cloud Firestore (only publish identified entries to shared /products catalog)
        productDao.insertProduct(finalProduct.toEntity())
        if (!finalProduct.isUnidentified) {
            firestoreDataSource.saveOrUpdateSharedProduct(finalProduct)
        }
        firestoreDataSource.upsertUserScan(finalProduct, existingBookmark)

        return finalProduct
    }

    /**
     * Allows the user to supply the product's printed name when a local/BD barcode
     * isn't indexed online; enriches via Wikipedia + Gemini AI and saves to Firestore.
     */
    suspend fun identifyUnlistedProductByName(
        barcode: String,
        productNameInput: String
    ): ProductInfo {
        val cleanBarcode = barcode.trim()
        val cleanName = productNameInput.trim()
        val localCached = productDao.getProductByBarcode(cleanBarcode)?.toDomain()
        val existingBookmark = localCached?.isBookmarked ?: false

        val wikiSummary = fetchWikipediaContext(cleanName)
        val webContext = buildString {
            if (cleanBarcode.startsWith("894")) {
                append("GS1 Prefix 894 (Bangladesh). ")
            }
            if (!wikiSummary.isNullOrBlank()) {
                append("Wikipedia: ").append(wikiSummary)
            }
        }.takeIf { it.isNotBlank() }

        val aiResult = aiAnalyzer.analyzeProduct(
            barcode = cleanBarcode,
            productName = cleanName,
            brand = null,
            ingredients = localCached?.ingredientsText,
            categories = localCached?.categories,
            webContext = webContext
        )

        val sources = mutableListOf("User Input")
        if (!wikiSummary.isNullOrBlank()) sources.add("Wikipedia")
        sources.add(if (aiResult.isAiAnalyzed) "Gemini AI" else "Smart Rule Engine")

        val product = ProductInfo(
            barcode = cleanBarcode,
            name = cleanName,
            brand = aiResult.motherCompany,
            imageUrl = localCached?.imageUrl,
            quantity = localCached?.quantity,
            categories = localCached?.categories,
            originCountry = aiResult.motherCompanyCountry,
            motherCompany = aiResult.motherCompany,
            motherCompanyCountry = aiResult.motherCompanyCountry,
            corporateDetails = aiResult.corporateDetails,
            healthGrade = aiResult.healthGrade,
            healthScore = aiResult.healthScore,
            healthSummary = aiResult.healthSummaryBn.ifBlank { aiResult.healthSummaryEn },
            nutriScore = mapGradeToNutri(aiResult.healthGrade),
            novaGroup = localCached?.novaGroup ?: 3,
            halalStatus = aiResult.halalStatus,
            halalDetails = aiResult.halalDetailsBn,
            ingredientsText = localCached?.ingredientsText ?: "",
            additives = aiResult.flaggedAdditives,
            allergens = aiResult.flaggedAllergens,
            aiThinkingAnalysis = aiResult.deepThinkingAnalysis,
            isAiAnalyzed = aiResult.isAiAnalyzed,
            dataSource = sources.joinToString(" + "),
            scanCount = (localCached?.scanCount ?: 0) + 1,
            contributedBy = currentUserId,
            isBookmarked = existingBookmark,
            scannedAt = System.currentTimeMillis()
        )

        productDao.insertProduct(product.toEntity())
        firestoreDataSource.saveOrUpdateSharedProduct(product)
        firestoreDataSource.upsertUserScan(product, existingBookmark)
        return product
    }

    /**
     * Identifies a product directly from a camera frame or gallery photo using Gemini Multimodal Vision.
     * Useful when barcodes are curved, damaged, missing (e.g. cigarette packs), or local BD items
     * not yet indexed in OpenFoodFacts/UPCitemdb.
     */
    suspend fun analyzeProductFromImage(
        bitmap: android.graphics.Bitmap,
        knownBarcode: String? = null
    ): ProductInfo {
        val visionResult = aiAnalyzer.analyzeProductImage(bitmap, knownBarcode)
        val rawBarcode = visionResult.detectedBarcode
            .ifBlank { knownBarcode?.trim().orEmpty() }

        val resolvedId = if (rawBarcode.isNotBlank()) {
            firestoreDataSource.sanitizeDocId(rawBarcode)
        } else {
            val slug = (visionResult.brand + "_" + visionResult.productName)
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(36)
                .ifBlank { "item" }
            val hash = kotlin.math.abs((visionResult.brand + visionResult.productName).hashCode())
            "PHOTO_${slug}_$hash".take(128)
        }

        val localCached = productDao.getProductByBarcode(resolvedId)?.toDomain()
        val existingBookmark = localCached?.isBookmarked ?: false
        val analysis = visionResult.analysis

        val product = ProductInfo(
            barcode = resolvedId,
            name = visionResult.productName,
            brand = visionResult.brand,
            imageUrl = localCached?.imageUrl,
            quantity = visionResult.quantity ?: localCached?.quantity,
            categories = visionResult.category ?: localCached?.categories,
            originCountry = analysis.motherCompanyCountry,
            motherCompany = analysis.motherCompany,
            motherCompanyCountry = analysis.motherCompanyCountry,
            corporateDetails = analysis.corporateDetails,
            healthGrade = analysis.healthGrade,
            healthScore = analysis.healthScore,
            healthSummary = analysis.healthSummaryBn.ifBlank { analysis.healthSummaryEn },
            nutriScore = mapGradeToNutri(analysis.healthGrade),
            novaGroup = localCached?.novaGroup ?: 3,
            energyKcal = localCached?.energyKcal,
            sugarGrams = localCached?.sugarGrams,
            fatGrams = localCached?.fatGrams,
            saturatedFatGrams = localCached?.saturatedFatGrams,
            sodiumMg = localCached?.sodiumMg,
            proteinGrams = localCached?.proteinGrams,
            halalStatus = analysis.halalStatus,
            halalDetails = analysis.halalDetailsBn,
            ingredientsText = visionResult.ingredients.ifBlank { localCached?.ingredientsText ?: "" },
            additives = analysis.flaggedAdditives,
            allergens = analysis.flaggedAllergens,
            aiThinkingAnalysis = analysis.deepThinkingAnalysis,
            isAiAnalyzed = true,
            dataSource = "Camera AI Vision + Gemini",
            scanCount = (localCached?.scanCount ?: 0) + 1,
            contributedBy = currentUserId,
            isBookmarked = existingBookmark,
            scannedAt = System.currentTimeMillis()
        )

        productDao.insertProduct(product.toEntity())
        firestoreDataSource.saveOrUpdateSharedProduct(product)
        firestoreDataSource.upsertUserScan(product, existingBookmark)

        return product
    }

    suspend fun verifyPackagingAuthenticity(
        bitmap: android.graphics.Bitmap,
        product: ProductInfo
    ) = aiAnalyzer.verifyProductAuthenticity(
        bitmap = bitmap,
        expectedName = product.name,
        expectedBrand = product.brand,
        expectedBarcode = product.barcode
    )

    suspend fun fetchAlternatives(product: ProductInfo) = aiAnalyzer.suggestAlternatives(
        productName = product.name,
        brand = product.brand,
        category = product.categories,
        motherCompanyCountry = product.motherCompanyCountry ?: product.originCountry,
        healthScore = product.healthScore
    )

    suspend fun getAppConfig(): AppConfig = firestoreDataSource.getAppConfig()

    suspend fun isUserAdmin(): Boolean = firestoreDataSource.isUserAdmin()

    suspend fun findVerifiedBrand(product: ProductInfo): VerifiedBrand? {
        return firestoreDataSource.getActiveVerifiedBrand(product.brand, product.motherCompany)
    }

    suspend fun fetchAlternativesWithCacheAndSponsored(
        product: ProductInfo,
        sponsoredEnabled: Boolean,
        canCallFreshAi: suspend () -> Boolean
    ): Pair<List<SponsoredAlternative>, List<ProductAlternative>> = coroutineScope {
        val sponsoredDeferred = async {
            if (sponsoredEnabled) {
                val items = firestoreDataSource.getMatchingSponsoredAlternatives(
                    productName = product.name,
                    brand = product.brand,
                    categories = product.categories
                )
                items.forEach { firestoreDataSource.recordSponsoredImpression(it.id) }
                items
            } else {
                emptyList()
            }
        }

        val organicDeferred = async {
            val cached = firestoreDataSource.getCachedAlternatives(product.barcode)
            if (!cached.isNullOrEmpty()) {
                cached
            } else if (canCallFreshAi()) {
                val generated = fetchAlternatives(product)
                if (generated.isNotEmpty()) {
                    firestoreDataSource.saveCachedAlternatives(product.barcode, generated)
                }
                generated
            } else {
                emptyList()
            }
        }

        sponsoredDeferred.await() to organicDeferred.await()
    }

    suspend fun recordSponsoredClick(campaignId: String) {
        firestoreDataSource.recordSponsoredClick(campaignId)
    }

    suspend fun submitReport(
        barcode: String,
        productName: String,
        reason: ReportReason,
        details: String,
        reporterEmail: String?
    ): Result<Unit> = firestoreDataSource.submitProductReport(
        barcode = barcode,
        productName = productName,
        reason = reason,
        details = details,
        reporterEmail = reporterEmail
    )

    private fun formatCloudSource(original: String): String {
        val clean = original.removePrefix("Firebase Cloud • ").trim()
        return if (clean.isBlank()) "Firebase Cloud" else "Firebase Cloud • $clean"
    }

    private suspend fun fetchOpenFacts(url: String): OpenFoodFactsProduct? {
        return try {
            val response = openFoodFactsApi.getProductFromUrl(url)
            if (response.isSuccessful && response.body()?.status == 1) {
                response.body()?.product
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Online lookup failed for $url: ${e.message}")
            null
        }
    }

    private suspend fun fetchUpcItemDb(barcode: String) = try {
        val response = upcItemDbApi.lookupUpc(barcode)
        if (response.isSuccessful) {
            response.body()?.items?.firstOrNull()
        } else {
            null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "UPCitemdb lookup failed: ${e.message}")
        null
    }

    private suspend fun fetchWikipediaContext(query: String): String? {
        return try {
            val response = wikipediaApi.searchTopic(query)
            if (!response.isSuccessful) return null
            val items = response.body()?.query?.search.orEmpty()
            if (items.isEmpty()) return null
            items.joinToString(" | ") { item ->
                val cleanSnippet = (item.snippet ?: "").replace(Regex("<[^>]*>"), "")
                "${item.title}: $cleanSnippet"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Wikipedia search failed: ${e.message}")
            null
        }
    }

    private fun mapGradeToNutri(grade: HealthGrade): String {
        return when (grade) {
            HealthGrade.EXCELLENT -> "a"
            HealthGrade.GOOD -> "b"
            HealthGrade.MODERATE -> "c"
            HealthGrade.POOR -> "d"
            HealthGrade.CRITICAL -> "e"
            HealthGrade.UNKNOWN -> "c"
        }
    }

    suspend fun toggleBookmark(product: ProductInfo, isBookmarked: Boolean): Result<Unit> {
        productDao.updateBookmark(product.barcode, isBookmarked)
        val updateResult = firestoreDataSource.updateUserScanBookmark(product.barcode, isBookmarked)
        return if (updateResult.isSuccess) {
            updateResult
        } else {
            firestoreDataSource.upsertUserScan(product, isBookmarked)
        }
    }

    suspend fun deleteProduct(barcode: String): Result<Unit> {
        productDao.deleteProduct(barcode)
        return firestoreDataSource.deleteUserScan(barcode)
    }

    suspend fun clearHistory(): Result<Unit> {
        productDao.clearHistory()
        return firestoreDataSource.clearUserScans()
    }
}
