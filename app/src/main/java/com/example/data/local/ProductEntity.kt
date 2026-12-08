package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.HalalStatus
import com.example.data.model.HealthGrade
import com.example.data.model.ProductInfo

@Entity(tableName = "scanned_products")
data class ProductEntity(
    @PrimaryKey val barcode: String,
    val name: String,
    val brand: String,
    val imageUrl: String?,
    val quantity: String?,
    val categories: String?,
    val originCountry: String?,

    val motherCompany: String,
    val motherCompanyCountry: String?,
    val corporateDetails: String,

    val healthGrade: String,
    val healthScore: Int,
    val healthSummary: String,
    val nutriScore: String?,
    val novaGroup: Int?,
    val energyKcal: Double?,
    val sugarGrams: Double?,
    val fatGrams: Double?,
    val saturatedFatGrams: Double?,
    val sodiumMg: Double?,
    val proteinGrams: Double?,

    val halalStatus: String,
    val halalDetails: String,
    val ingredientsText: String,
    val additivesJson: String,
    val allergensJson: String,

    val aiThinkingAnalysis: String,
    val isAiAnalyzed: Boolean,
    val dataSource: String = "Local Cache",
    val scanCount: Int = 1,
    val contributedBy: String? = null,
    val isBookmarked: Boolean,
    val scannedAt: Long
)

fun ProductEntity.toDomain(): ProductInfo {
    val grade = enumValues<HealthGrade>().firstOrNull { it.name == healthGrade } ?: HealthGrade.UNKNOWN
    val halal = enumValues<HalalStatus>().firstOrNull { it.name == halalStatus } ?: HalalStatus.UNKNOWN
    val additivesList = if (additivesJson.isBlank()) emptyList() else additivesJson.split(";;").filter { it.isNotBlank() }
    val allergensList = if (allergensJson.isBlank()) emptyList() else allergensJson.split(";;").filter { it.isNotBlank() }

    return ProductInfo(
        barcode = barcode,
        name = name,
        brand = brand,
        imageUrl = imageUrl,
        quantity = quantity,
        categories = categories,
        originCountry = originCountry,
        motherCompany = motherCompany,
        motherCompanyCountry = motherCompanyCountry,
        corporateDetails = corporateDetails,
        healthGrade = grade,
        healthScore = healthScore,
        healthSummary = healthSummary,
        nutriScore = nutriScore,
        novaGroup = novaGroup,
        energyKcal = energyKcal,
        sugarGrams = sugarGrams,
        fatGrams = fatGrams,
        saturatedFatGrams = saturatedFatGrams,
        sodiumMg = sodiumMg,
        proteinGrams = proteinGrams,
        halalStatus = halal,
        halalDetails = halalDetails,
        ingredientsText = ingredientsText,
        additives = additivesList,
        allergens = allergensList,
        aiThinkingAnalysis = aiThinkingAnalysis,
        isAiAnalyzed = isAiAnalyzed,
        dataSource = dataSource,
        scanCount = scanCount,
        contributedBy = contributedBy,
        isBookmarked = isBookmarked,
        scannedAt = scannedAt
    )
}

fun ProductInfo.toEntity(): ProductEntity {
    return ProductEntity(
        barcode = barcode,
        name = name,
        brand = brand,
        imageUrl = imageUrl,
        quantity = quantity,
        categories = categories,
        originCountry = originCountry,
        motherCompany = motherCompany,
        motherCompanyCountry = motherCompanyCountry,
        corporateDetails = corporateDetails,
        healthGrade = healthGrade.name,
        healthScore = healthScore,
        healthSummary = healthSummary,
        nutriScore = nutriScore,
        novaGroup = novaGroup,
        energyKcal = energyKcal,
        sugarGrams = sugarGrams,
        fatGrams = fatGrams,
        saturatedFatGrams = saturatedFatGrams,
        sodiumMg = sodiumMg,
        proteinGrams = proteinGrams,
        halalStatus = halalStatus.name,
        halalDetails = halalDetails,
        ingredientsText = ingredientsText,
        additivesJson = additives.joinToString(";;"),
        allergensJson = allergens.joinToString(";;"),
        aiThinkingAnalysis = aiThinkingAnalysis,
        isAiAnalyzed = isAiAnalyzed,
        dataSource = dataSource,
        scanCount = scanCount,
        contributedBy = contributedBy,
        isBookmarked = isBookmarked,
        scannedAt = scannedAt
    )
}
