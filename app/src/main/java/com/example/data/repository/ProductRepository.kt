package com.example.data.repository

import android.util.Log
import com.example.data.ai.AiProductAnalyzer
import com.example.data.local.ProductDao
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.model.HealthGrade
import com.example.data.model.ProductInfo
import com.example.data.remote.OpenFoodFactsApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val TAG = "ProductRepository"

class ProductRepository(
    private val productDao: ProductDao,
    private val api: OpenFoodFactsApi,
    private val aiAnalyzer: AiProductAnalyzer = AiProductAnalyzer()
) {

    val allScannedProducts: Flow<List<ProductInfo>> =
        productDao.getAllScannedProducts().map { list -> list.map { it.toDomain() } }

    val bookmarkedProducts: Flow<List<ProductInfo>> =
        productDao.getBookmarkedProducts().map { list -> list.map { it.toDomain() } }

    /**
     * Looks up a product by barcode or product number.
     * 1. Checks local Room cache.
     * 2. Queries Open Food Facts API.
     * 3. Runs Gemini 4 Carbon with High Thinking for deep corporate, health, and halal analysis.
     * 4. Persists the enriched product in Room.
     */
    suspend fun getProductDetails(barcode: String, forceRefresh: Boolean = false): ProductInfo {
        val cleanBarcode = barcode.trim()
        val cached = productDao.getProductByBarcode(cleanBarcode)

        if (cached != null && !forceRefresh && cached.isAiAnalyzed) {
            return cached.toDomain()
        }

        var productName = cached?.name ?: ""
        var brandName = cached?.brand ?: ""
        var imageUrl = cached?.imageUrl
        var quantity = cached?.quantity
        var categories = cached?.categories
        var originCountry = cached?.originCountry
        var ingredients = cached?.ingredientsText ?: ""
        var nutriScore = cached?.nutriScore
        var novaGroup = cached?.novaGroup
        var energyKcal = cached?.energyKcal
        var sugarGrams = cached?.sugarGrams
        var fatGrams = cached?.fatGrams
        var satFatGrams = cached?.saturatedFatGrams
        var sodiumMg = cached?.sodiumMg
        var proteinGrams = cached?.proteinGrams
        val additives = cached?.let { it.toDomain().additives }?.toMutableList() ?: mutableListOf()
        val allergens = cached?.let { it.toDomain().allergens }?.toMutableList() ?: mutableListOf()

        // Fetch from Open Food Facts API
        try {
            val response = api.getProductByBarcode(cleanBarcode)
            if (response.isSuccessful && response.body()?.status == 1) {
                val p = response.body()?.product
                if (p != null) {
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
            }
        } catch (e: Exception) {
            Log.w(TAG, "OpenFoodFacts API query error or offline: ${e.message}")
        }

        // If product name is still unknown, give a default searchable name from barcode
        if (productName.isBlank()) {
            productName = "Product #$cleanBarcode"
        }

        // Run Gemini 4 Carbon High Thinking analysis
        val aiResult = aiAnalyzer.analyzeProduct(
            barcode = cleanBarcode,
            productName = productName,
            brand = brandName,
            ingredients = ingredients,
            categories = categories
        )

        // Merge additives & allergens
        aiResult.flaggedAdditives.forEach { if (!additives.contains(it)) additives.add(it) }
        aiResult.flaggedAllergens.forEach { if (!allergens.contains(it)) allergens.add(it) }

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
            novaGroup = novaGroup ?: 3,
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
            isAiAnalyzed = true,
            isBookmarked = cached?.isBookmarked ?: false,
            scannedAt = System.currentTimeMillis()
        )

        productDao.insertProduct(finalProduct.toEntity())
        return finalProduct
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

    suspend fun toggleBookmark(barcode: String, isBookmarked: Boolean) {
        productDao.updateBookmark(barcode, isBookmarked)
    }

    suspend fun deleteProduct(barcode: String) {
        productDao.deleteProduct(barcode)
    }

    suspend fun clearHistory() {
        productDao.clearHistory()
    }
}
