package com.example

import com.example.data.local.PersonalHealthAlertEvaluator
import com.example.data.local.UserHealthProfile
import com.example.data.model.BarcodeAuthenticityValidator
import com.example.data.model.BarcodeChecksumStatus
import com.example.data.model.CountryFlagHelper
import com.example.data.model.HalalStatus
import com.example.data.model.HealthGrade
import com.example.data.model.ProductInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthenticityAndAlertUnitTest {

    @Test
    fun `valid GS1 barcodes pass modulo 10 check digit and resolve country`() {
        assertTrue(BarcodeAuthenticityValidator.isValidGs1CheckDigit("8941100501009"))
        assertTrue(BarcodeAuthenticityValidator.isValidGs1CheckDigit("7622210449283"))
        assertFalse(BarcodeAuthenticityValidator.isValidGs1CheckDigit("8941100501000"))

        assertEquals("Bangladesh", BarcodeAuthenticityValidator.resolveGs1Country("8941100501009"))
        assertEquals("Switzerland", BarcodeAuthenticityValidator.resolveGs1Country("7622210449283"))
    }

    @Test
    fun `country flag helper maps parent company nations accurately`() {
        assertEquals("🇧🇩", CountryFlagHelper.flagForCountry("Bangladesh"))
        assertEquals("🇨🇭", CountryFlagHelper.flagForCountry("Switzerland"))
        assertEquals("🇬🇧", CountryFlagHelper.flagForCountry("United Kingdom"))
        assertEquals("🇺🇸", CountryFlagHelper.flagForCountry("United States"))
    }

    @Test
    fun `authenticity validator flags invalid checksums and detects origin mismatch`() {
        val invalidProduct = sampleProduct(barcode = "8941100501000", originCountry = "Bangladesh")
        val invalidReport = BarcodeAuthenticityValidator.validate(invalidProduct)
        assertEquals(BarcodeChecksumStatus.INVALID_CHECKSUM, invalidReport.checksumStatus)

        val mismatchProduct = sampleProduct(barcode = "8941100501009", originCountry = "Switzerland")
        val mismatchReport = BarcodeAuthenticityValidator.validate(mismatchProduct)
        assertEquals(BarcodeChecksumStatus.VALID_GS1, mismatchReport.checksumStatus)
        assertEquals(false, mismatchReport.originMatchesGs1)
    }

    @Test
    fun `personal health evaluator detects diabetes, allergy, and halal alerts`() {
        val product = sampleProduct(
            barcode = "7622210449283",
            sugarGrams = 32.0,
            sodiumMg = 520.0,
            ingredients = "Sugar, Milk Powder, Wheat Flour, Peanuts",
            halalStatus = HalalStatus.HARAM
        )
        val profile = UserHealthProfile(
            limitSugarDiabetes = true,
            limitSodiumHypertension = true,
            avoidDairyMilk = true,
            avoidPeanutsNuts = true,
            avoidGlutenWheat = true,
            strictHalalOnly = true
        )

        val alerts = PersonalHealthAlertEvaluator.evaluate(product, profile)
        assertTrue(alerts.any { "ডায়াবেটিস" in it.titleBn && it.isCritical })
        assertTrue(alerts.any { "রক্তচাপ" in it.titleBn })
        assertTrue(alerts.any { "দুধ" in it.titleBn })
        assertTrue(alerts.any { "বাদাম" in it.titleBn })
        assertTrue(alerts.any { "গ্লুটেন" in it.titleBn })
        assertTrue(alerts.any { "হারাম" in it.titleBn })
    }

    private fun sampleProduct(
        barcode: String,
        originCountry: String = "Bangladesh",
        sugarGrams: Double? = 5.0,
        sodiumMg: Double? = 100.0,
        ingredients: String = "Water, Fruit Extract",
        halalStatus: HalalStatus = HalalStatus.HALAL
    ) = ProductInfo(
        barcode = barcode,
        name = "Test Product",
        brand = "Test Brand",
        motherCompany = "Test Group",
        originCountry = originCountry,
        corporateDetails = "Test corporate details",
        categories = "Snack",
        quantity = "100g",
        imageUrl = null,
        ingredientsText = ingredients,
        additives = emptyList(),
        allergens = emptyList(),
        nutriScore = "b",
        novaGroup = 3,
        sugarGrams = sugarGrams,
        fatGrams = 2.0,
        sodiumMg = sodiumMg,
        energyKcal = 150.0,
        healthScore = 72,
        healthGrade = HealthGrade.GOOD,
        healthSummary = "Good",
        halalStatus = halalStatus,
        halalDetails = "Halal",
        aiThinkingAnalysis = "Analysis",
        dataSource = "Firebase Cloud"
    )
}
