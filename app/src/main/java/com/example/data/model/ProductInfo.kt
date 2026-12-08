package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Domain representation of a scanned food or retail product.
 */
data class ProductInfo(
    val barcode: String,
    val name: String,
    val brand: String,
    val imageUrl: String? = null,
    val quantity: String? = null,
    val categories: String? = null,
    val originCountry: String? = null,

    // Mother Company & Corporate Lineage
    val motherCompany: String = "Unknown",
    val motherCompanyCountry: String? = null,
    val corporateDetails: String = "",

    // Health & Nutritional Quality
    val healthGrade: HealthGrade = HealthGrade.UNKNOWN,
    val healthScore: Int = 50,
    val healthSummary: String = "",
    val nutriScore: String? = null,
    val novaGroup: Int? = null,
    val energyKcal: Double? = null,
    val sugarGrams: Double? = null,
    val fatGrams: Double? = null,
    val saturatedFatGrams: Double? = null,
    val sodiumMg: Double? = null,
    val proteinGrams: Double? = null,

    // Halal, Additives & Safety
    val halalStatus: HalalStatus = HalalStatus.UNKNOWN,
    val halalDetails: String = "",
    val ingredientsText: String = "",
    val additives: List<String> = emptyList(),
    val allergens: List<String> = emptyList(),

    // AI Deep Thinking Analysis & Provenance
    val aiThinkingAnalysis: String = "",
    val isAiAnalyzed: Boolean = false,
    val dataSource: String = "Local Cache",
    val scanCount: Int = 1,
    val contributedBy: String? = null,

    val isBookmarked: Boolean = false,
    val scannedAt: Long = System.currentTimeMillis()
) {
    val isUnidentified: Boolean
        get() = name.startsWith("Product #")
}

enum class HealthGrade(val label: String, val banglaLabel: String) {
    EXCELLENT("Excellent", "খুবই ভালো ও পুষ্টিকর"),
    GOOD("Good", "স্বাস্থ্যসম্মত"),
    MODERATE("Moderate", "মাঝারি স্বাস্থ্যসম্মত"),
    POOR("Poor", "কম পুষ্টিকর / সতর্ক থাকুন"),
    CRITICAL("Harmful / Ultra-Processed", "অস্বাস্থ্যকর / ক্ষতিকর"),
    UNKNOWN("Evaluating", "যাচাই করা হচ্ছে")
}

enum class HalalStatus(val label: String, val banglaLabel: String) {
    HALAL("Halal / Suitable", "হালাল"),
    HARAM("Haram / Unsuitable", "হারাম / অনুপযুক্ত"),
    MASHBOOH("Doubtful / Check Additives", "সন্দেহজনক / উপাদান যাচাইযোগ্য"),
    UNKNOWN("Evaluating", "যাচাই করা হচ্ছে")
}

@JsonClass(generateAdapter = true)
data class OpenFoodFactsResponse(
    @Json(name = "code") val code: String? = null,
    @Json(name = "status") val status: Int? = null,
    @Json(name = "status_verbose") val statusVerbose: String? = null,
    @Json(name = "product") val product: OpenFoodFactsProduct? = null
)

@JsonClass(generateAdapter = true)
data class OpenFoodFactsProduct(
    @Json(name = "code") val code: String? = null,
    @Json(name = "product_name") val productName: String? = null,
    @Json(name = "brands") val brands: String? = null,
    @Json(name = "image_url") val imageUrl: String? = null,
    @Json(name = "image_front_url") val imageFrontUrl: String? = null,
    @Json(name = "quantity") val quantity: String? = null,
    @Json(name = "categories") val categories: String? = null,
    @Json(name = "countries") val countries: String? = null,
    @Json(name = "manufacturing_places") val manufacturingPlaces: String? = null,
    @Json(name = "nutriscore_grade") val nutriScoreGrade: String? = null,
    @Json(name = "nova_group") val novaGroup: Int? = null,
    @Json(name = "ingredients_text") val ingredientsText: String? = null,
    @Json(name = "additives_tags") val additivesTags: List<String>? = null,
    @Json(name = "allergens_tags") val allergensTags: List<String>? = null,
    @Json(name = "nutriments") val nutriments: Nutriments? = null
)

@JsonClass(generateAdapter = true)
data class Nutriments(
    @Json(name = "energy-kcal_100g") val energyKcal100g: Double? = null,
    @Json(name = "sugars_100g") val sugars100g: Double? = null,
    @Json(name = "fat_100g") val fat100g: Double? = null,
    @Json(name = "saturated-fat_100g") val saturatedFat100g: Double? = null,
    @Json(name = "sodium_100g") val sodium100g: Double? = null,
    @Json(name = "proteins_100g") val proteins100g: Double? = null
)

@JsonClass(generateAdapter = true)
data class UpcItemDbResponse(
    @Json(name = "code") val code: String? = null,
    @Json(name = "total") val total: Int? = null,
    @Json(name = "items") val items: List<UpcItemDbItem>? = null
)

@JsonClass(generateAdapter = true)
data class UpcItemDbItem(
    @Json(name = "ean") val ean: String? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "brand") val brand: String? = null,
    @Json(name = "category") val category: String? = null,
    @Json(name = "size") val size: String? = null,
    @Json(name = "weight") val weight: String? = null,
    @Json(name = "images") val images: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class WikipediaSearchResponse(
    @Json(name = "query") val query: WikipediaSearchQuery? = null
)

@JsonClass(generateAdapter = true)
data class WikipediaSearchQuery(
    @Json(name = "search") val search: List<WikipediaSearchItem>? = null
)

@JsonClass(generateAdapter = true)
data class WikipediaSearchItem(
    @Json(name = "title") val title: String? = null,
    @Json(name = "snippet") val snippet: String? = null
)
