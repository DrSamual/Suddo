package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.HalalStatus
import com.example.data.model.HealthGrade
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.roundToInt

private const val TAG = "AiProductAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiProductAnalyzer {

    // Primary model with Google Search Grounding for finding unlisted barcodes (e.g. BD GS1 894 products)
    private val primarySearchModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            tools = listOf(Tool.googleSearch())
        )
    }

    // Standard multimodal / text model without search tool (used for photos or if search tool unsupported)
    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    // Ultra-fast fallback model
    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private suspend fun <T> runWithFallback(
        useGoogleSearch: Boolean = false,
        block: suspend (GenerativeModel) -> T
    ): T {
        val firstModel = if (useGoogleSearch) primarySearchModel else primaryModel
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(firstModel)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms, failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!useGoogleSearch && !isTransientFailure(e)) {
                throw e
            }
            // If Google Search tool returns 400/unsupported or transient error, still fail over cleanly
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                throw e
            }
            Log.w(TAG, "Primary model error (${e.message}), failing over to fallback", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(fallbackModel)
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in msg }
        }
        return false
    }

    /**
     * Conducts corporate ownership, health/safety, and Halal evaluation.
     * Uses Google Search Grounding (`Tool.googleSearch()`) so even unlisted barcodes
     * (like Bangladeshi 894... products) are looked up on Google automatically!
     */
    suspend fun analyzeProduct(
        barcode: String,
        productName: String?,
        brand: String?,
        ingredients: String?,
        categories: String?,
        webContext: String? = null,
        nutriScore: String? = null,
        novaGroup: Int? = null,
        sugarGrams: Double? = null,
        saturatedFatGrams: Double? = null,
        sodiumMg: Double? = null
    ): AiProductResult {
        val prompt = buildAnalysisPrompt(
            barcode = barcode,
            name = productName,
            brand = brand,
            ingredients = ingredients,
            categories = categories,
            webContext = webContext,
            nutriScore = nutriScore,
            novaGroup = novaGroup,
            sugarGrams = sugarGrams,
            saturatedFatGrams = saturatedFatGrams,
            sodiumMg = sodiumMg
        )

        return try {
            val rawOutput = runWithFallback(useGoogleSearch = true) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            parseAiOutput(
                rawText = rawOutput,
                barcode = barcode,
                productName = productName,
                brand = brand,
                ingredients = ingredients,
                nutriScore = nutriScore,
                novaGroup = novaGroup,
                sugarGrams = sugarGrams,
                saturatedFatGrams = saturatedFatGrams,
                sodiumMg = sodiumMg,
                usedGoogleSearch = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed AI product analysis, using nutrition/GS1 fallback", e)
            fallbackRuleBasedEvaluation(
                barcode = barcode,
                name = productName,
                brand = brand,
                ingredients = ingredients,
                nutriScore = nutriScore,
                novaGroup = novaGroup,
                sugarGrams = sugarGrams,
                saturatedFatGrams = saturatedFatGrams,
                sodiumMg = sodiumMg,
                aiSucceeded = false
            )
        }
    }

    /**
     * Multimodal Vision analysis: reads Bengali & English labels, barcode digits, brand logos,
     * tobacco warnings, cosmetic labels, and food packs directly from an image.
     */
    suspend fun analyzeProductImage(
        bitmap: Bitmap,
        hintBarcode: String? = null
    ): AiImageProductResult {
        val scaledBitmap = scaleBitmapForAi(bitmap, maxDim = 1280)
        val promptText = """
You are an expert product intelligence, food/cosmetic/consumer-goods safety, and corporate analyst specializing in Bangladeshi and international retail products.
Carefully inspect the product(s) visible in this photo (including Bengali and English label text, logos, tobacco warning banners, ingredients, and any printed barcode digits).
${if (!hintBarcode.isNullOrBlank()) "Known scanned barcode hint: \"$hintBarcode\"." else ""}

If multiple products appear, focus on the primary/most clearly readable product and briefly mention the other in the reasoning if helpful.
Note: Products may be FOOD, COSMETICS/PERSONAL CARE (e.g., Meril Lip Balm by Square Toiletries Ltd.), TOBACCO/CIGARETTES (e.g., 10-stick cigarette pack with BD health warning), MEDICINE, or HOUSEHOLD goods:
- For CIGARETTES / TOBACCO: healthGrade MUST be "CRITICAL", healthScore between 0 and 10, clearly warn about nicotine/cancer risks, and halalStatus should be "HARAM".
- For COSMETICS / LIP BALM (e.g. Meril Lip Balm): evaluate skin/ingredient safety, identify parent company (e.g., Square Toiletries Ltd. / Square Group, Bangladesh), and check Halal suitability of waxes/oils.

Respond strictly with a JSON object wrapped in ```json ``` containing these exact keys:
{
  "detectedBarcode": "Digits printed under barcode if readable, else empty string",
  "productName": "Accurate product name (e.g. Meril Lip Balm / মেরিল লিপ বাম)",
  "brand": "Brand name (e.g. Meril)",
  "category": "Product category (e.g. Cosmetics / Lip Care, Tobacco / Cigarettes, Snacks)",
  "quantity": "Weight or pack size if visible (e.g. 4.8g, 10 Sticks), else empty string",
  "ingredients": "Visible or standard ingredients summary",
  "motherCompany": "Ultimate parent company (e.g. Square Group / Square Toiletries Ltd.)",
  "motherCompanyCountry": "Parent company country (e.g. Bangladesh)",
  "corporateDetails": "Short background of ownership in Bengali & English",
  "healthGrade": "EXCELLENT|GOOD|MODERATE|POOR|CRITICAL",
  "healthScore": 75,
  "healthSummaryBn": "বাংলায় স্বাস্থ্য ও নিরাপত্তার মূল্যায়ন",
  "healthSummaryEn": "English health and safety verdict",
  "halalStatus": "HALAL|HARAM|MASHBOOH",
  "halalDetailsBn": "হালাল বা ব্যবহারের উপযোগিতা সংক্রান্ত বিস্তারিত বাংলা তথ্য",
  "flaggedAdditives": ["Key ingredients, chemicals, or risks"],
  "flaggedAllergens": ["Any allergens or health warnings"],
  "deepThinkingReasoningBn": "ছবি থেকে প্রাপ্ত পণ্যের পূর্ণাঙ্গ বাংলা বিশ্লেষণ, মাদার কোম্পানি ও ব্যবহারের সতর্কতা।"
}
        """.trimIndent()

        val input = content {
            image(scaledBitmap)
            text(promptText)
        }

        val rawOutput = runWithFallback(useGoogleSearch = false) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val jsonString = extractJsonFromText(rawOutput)
        val json = JSONObject(jsonString)

        val detectedBarcode = json.optString("detectedBarcode", "").trim()
            .ifBlank { hintBarcode?.trim().orEmpty() }
        val productName = json.optString("productName", "Scanned Product").ifBlank { "Scanned Product" }
        val brand = json.optString("brand", "").ifBlank { "Unknown" }
        val category = json.optString("category", "").takeIf { it.isNotBlank() }
        val quantity = json.optString("quantity", "").takeIf { it.isNotBlank() }
        val ingredients = json.optString("ingredients", "")

        val baseAnalysis = parseAiOutput(
            rawText = rawOutput,
            barcode = detectedBarcode,
            productName = productName,
            brand = brand,
            ingredients = ingredients,
            nutriScore = null,
            novaGroup = null,
            sugarGrams = null,
            saturatedFatGrams = null,
            sodiumMg = null,
            usedGoogleSearch = false
        )

        return AiImageProductResult(
            detectedBarcode = detectedBarcode,
            productName = productName,
            brand = brand,
            category = category,
            quantity = quantity,
            ingredients = ingredients,
            analysis = baseAnalysis
        )
    }

    /**
     * Counterfeit & Packaging Authenticity Verification using Gemini Vision:
     * Inspects spelling typos, print quality, BSTI/tax seals, holograms, expiry/batch codes,
     * and barcode match against the expected product.
     */
    suspend fun verifyProductAuthenticity(
        bitmap: Bitmap,
        expectedName: String,
        expectedBrand: String,
        expectedBarcode: String
    ): AuthenticityInspectionResult {
        val scaledBitmap = scaleBitmapForAi(bitmap, maxDim = 1280)
        val promptText = """
You are a forensic anti-counterfeit packaging specialist and BSTI/retail quality inspector for Bangladeshi & international consumer goods.
Inspect this packaging photo carefully to check for signs of counterfeit/fake ("নকল") vs genuine ("আসল") product manufacturing.
Expected Product Context (if known):
- Product Name: "$expectedName"
- Brand: "$expectedBrand"
- Barcode: "$expectedBarcode"

Evaluate strictly based ONLY on visual evidence in the photo:
1. SPELLING & TYPOGRAPHY: Check brand names, slogans, and Bengali/English spelling for counterfeit typos (e.g., "Sqaure", "Neslte", "Meriil", broken Bengali conjuncts, mismatched fonts).
2. PRINT & PACKAGING QUALITY: Look for blurry/pixelated logos, color bleeding, crooked labels, tampered glue, or photocopied stickers.
3. BSTI / HOLOGRAM / TAX STAMP / SECURITY SEAL: Check if BSTI certification logo, revenue/tax banderole, security hologram, or official verification QR is visible and clean.
4. EXPIRY DATE & BATCH NUMBER: Read any visible Mfg Date, Expiry Date, Batch/Lot No. Check if expired, smudged, scratched off, or stamped abnormally.
5. BARCODE / LABEL CONSISTENCY: Check if the visible product/barcode aligns with "$expectedName ($expectedBrand)".

Be honest: if packaging looks clean and consistent with authentic goods, give LIKELY_AUTHENTIC; if image is unclear or missing key seals/dates, give SUSPICIOUS_CHECK_CAREFULLY; if clear typos, mismatched product, tampered seal, or fake print are detected, give HIGH_FAKE_RISK.

Respond strictly with a JSON object wrapped in ```json ```:
{
  "verdict": "LIKELY_AUTHENTIC|SUSPICIOUS_CHECK_CAREFULLY|HIGH_FAKE_RISK",
  "confidenceScore": 82,
  "bstiOrSealStatusBn": "BSTI চিহ্ন / হোলোগ্রাম / ট্যাক্স স্ট্যাম্পের অবস্থা (বাংলায়)",
  "expiryDateDetected": "Detected Mfg/Exp date or 'Not clearly visible'",
  "batchOrQrDetected": "Detected Batch No / QR link or 'None visible'",
  "passedChecksBn": ["যাচাইকৃত পজিটিভ দিকসমূহ বাংলায়"],
  "redFlagsBn": ["সন্দেহজনক বা ত্রুটিপূর্ণ দিকসমূহ (না থাকলে খালি লিস্ট [])"],
  "summaryBn": "সামগ্রিক আসল-নকল যাচাইয়ের চূড়ান্ত পরামর্শ বাংলায়",
  "summaryEn": "Overall authenticity risk summary in English"
}
        """.trimIndent()

        val input = content {
            image(scaledBitmap)
            text(promptText)
        }

        val rawOutput = runWithFallback(useGoogleSearch = false) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val json = JSONObject(extractJsonFromText(rawOutput))
        val verdictStr = json.optString("verdict", "SUSPICIOUS_CHECK_CAREFULLY")
        val verdict = enumValues<AuthenticityVerdict>().firstOrNull { it.name == verdictStr }
            ?: AuthenticityVerdict.SUSPICIOUS_CHECK_CAREFULLY

        val passed = mutableListOf<String>()
        json.optJSONArray("passedChecksBn")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let { passed.add(it) }
            }
        }

        val redFlags = mutableListOf<String>()
        json.optJSONArray("redFlagsBn")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let { redFlags.add(it) }
            }
        }

        return AuthenticityInspectionResult(
            verdict = verdict,
            confidenceScore = json.optInt("confidenceScore", 65).coerceIn(0, 100),
            bstiOrSealStatusBn = json.optString("bstiOrSealStatusBn", "সিল তথ্য অস্পষ্ট"),
            expiryDateDetected = json.optString("expiryDateDetected", "দৃশ্যমান নয়"),
            batchOrQrDetected = json.optString("batchOrQrDetected", "দৃশ্যমান নয়"),
            passedChecksBn = passed,
            redFlagsBn = redFlags,
            summaryBn = json.optString("summaryBn", "প্যাকেজিং পর্যালোচনা সম্পন্ন হয়েছে।"),
            summaryEn = json.optString("summaryEn", "Packaging inspection completed.")
        )
    }

    /**
     * Suggests up to 3 healthier and/or Bangladeshi (Made in BD) product alternatives.
     */
    suspend fun suggestAlternatives(
        productName: String,
        brand: String,
        category: String?,
        motherCompanyCountry: String?,
        healthScore: Int
    ): List<ProductAlternative> {
        val prompt = """
Suggest 3 practical, healthier and/or Bangladeshi (দেশি Made in Bangladesh) consumer alternatives for:
- Product: "$productName" ($brand)
- Category: "${category ?: "Consumer Product"}"
- Parent Country: "${motherCompanyCountry ?: "Unknown"}"
- Current Health Score: $healthScore/100

Focus on realistic options available in Bangladesh (local brands like PRAN, Square, Akij, Ispahani, Aarong, Meril, Teer, or healthier natural foods). If the item is tobacco/cigarette, recommend smoking cessation / healthy nicotine-free habits instead.

Respond strictly with JSON wrapped in ```json ```:
{
  "alternatives": [
    {
      "name": "Alternative Product Name",
      "brandAndCountry": "Brand (Bangladesh 🇧🇩 or Origin)",
      "reasonBn": "কেন এটি ভালো বা স্বাস্থ্যকর বিকল্প (বাংলায় ১ বাক্য)",
      "reasonEn": "Why it is a better/local choice (1 short sentence)",
      "isBangladeshi": true
    }
  ]
}
        """.trimIndent()

        return try {
            val rawOutput = runWithFallback(useGoogleSearch = false) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val json = JSONObject(extractJsonFromText(rawOutput))
            val arr = json.optJSONArray("alternatives") ?: return emptyList()
            val list = mutableListOf<ProductAlternative>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    ProductAlternative(
                        name = obj.optString("name", ""),
                        brandAndCountry = obj.optString("brandAndCountry", ""),
                        reasonBn = obj.optString("reasonBn", ""),
                        reasonEn = obj.optString("reasonEn", ""),
                        isBangladeshi = obj.optBoolean("isBangladeshi", false)
                    )
                )
            }
            list.filter { it.name.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load alternatives: ${e.message}")
            emptyList()
        }
    }

    private fun scaleBitmapForAi(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDim && height <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
        val newWidth = (width * ratio).roundToInt().coerceAtLeast(1)
        val newHeight = (height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    private fun buildAnalysisPrompt(
        barcode: String,
        name: String?,
        brand: String?,
        ingredients: String?,
        categories: String?,
        webContext: String?,
        nutriScore: String?,
        novaGroup: Int?,
        sugarGrams: Double?,
        saturatedFatGrams: Double?,
        sodiumMg: Double?
    ): String {
        val gs1Hint = detectGs1CountryHint(barcode)
        val isUnknownName = name.isNullOrBlank() || name.startsWith("Product #")
        val nutritionSnapshot = buildString {
            nutriScore?.let { append("Nutri-Score=${it.uppercase()}; ") }
            novaGroup?.let { append("NOVA=$it; ") }
            sugarGrams?.let { append("Sugar=${it}g/100g; ") }
            saturatedFatGrams?.let { append("SatFat=${it}g/100g; ") }
            sodiumMg?.let { append("Sodium=${it.roundToInt()}mg/100g; ") }
        }.ifBlank { "No numeric nutrition table found" }

        return """
You are an expert global product scientist, toxicologist, and corporate intelligence analyst specializing in Bangladeshi and worldwide consumer goods (food, drinks, cosmetics, personal care, tobacco, medicine, and household items).

IMPORTANT: Use Google Search if the product name or ingredients below are missing or incomplete! Search Google for the exact barcode "$barcode" (e.g., query "$barcode" product name brand manufacturer) to find what retail product this barcode belongs to (including Bangladeshi e-commerce listings like Square Toiletries, Chaldal, Shwapno, Daraz, Bmart, Prince Bazar, Paimart, etc.).

Product Input Data:
- Barcode / Code: "$barcode" ${if (gs1Hint != null) "($gs1Hint)" else ""}
- Current Known Product Name: "${if (isUnknownName) "Unknown — PLEASE SEARCH GOOGLE FOR BARCODE $barcode" else name}"
- Current Known Brand: "${brand?.takeIf { it.isNotBlank() } ?: "Unknown"}"
- Categories: "${categories ?: "Not specified"}"
- Ingredients: "${ingredients ?: "Not specified"}"
- Nutrition Telemetry: $nutritionSnapshot
- Additional Online Context: "${webContext?.take(1500) ?: "None"}"

Evaluate carefully:
1. PRODUCT IDENTITY (পণ্যের আসল নাম ও ব্র্যান্ড):
   - Return the true productName, brand, category, quantity, and ingredients discovered from Google Search or input data.
   - If even Google Search yields zero product match for "$barcode", keep productName as empty string "" and healthGrade as "UNKNOWN" (do NOT invent a fake product name!).
2. MOTHER COMPANY (মাদার কোম্পানি):
   - Ultimate parent company/conglomerate (e.g., Meril -> Square Toiletries Ltd. / Square Group, Bangladesh; KitKat -> Nestlé S.A., Switzerland; Oreo -> Mondelēz International, USA; Dove/Horlicks -> Unilever, UK; Pran Frooto -> PRAN-RFL Group, Bangladesh; Radhuni -> Square Group, Bangladesh; Teer -> City Group, Bangladesh; Mojo -> Akij Group, Bangladesh).
3. HEALTH & SAFETY ASSESSMENT (স্বাস্থ্যসম্মত কিনা ও গুণমান):
   - Health Grade: EXCELLENT, GOOD, MODERATE, POOR, CRITICAL, or UNKNOWN.
   - Health Score: 0 to 100.
4. HALAL & INGREDIENT SAFETY (হালাল/হারাম ও উপাদান):
   - Status: HALAL, HARAM, MASHBOOH, or UNKNOWN.
5. IN-DEPTH REASONING (বিস্তারিত পর্যালোচনা):
   - Clear explanation in Bengali with key English terms.

Respond with a strictly formatted JSON block wrapped in ```json ``` with these exact keys:
{
  "productName": "Actual discovered product name or empty string if unknown",
  "brand": "Actual brand name",
  "category": "Product category",
  "quantity": "Pack size or weight if known",
  "ingredients": "Ingredients list if known",
  "motherCompany": "Parent Conglomerate Name",
  "motherCompanyCountry": "Country",
  "corporateDetails": "Short background of ownership in Bengali & English",
  "healthGrade": "EXCELLENT|GOOD|MODERATE|POOR|CRITICAL|UNKNOWN",
  "healthScore": 65,
  "healthSummaryBn": "বাংলায় স্বাস্থ্য মূল্যায়ন",
  "healthSummaryEn": "English health verdict",
  "halalStatus": "HALAL|HARAM|MASHBOOH|UNKNOWN",
  "halalDetailsBn": "হালাল সংক্রান্ত বিস্তারিত বাংলা তথ্য",
  "flaggedAdditives": ["E-number or additive names"],
  "flaggedAllergens": ["Allergen names"],
  "deepThinkingReasoningBn": "বিস্তারিত অভিভাবক কোম্পানি, গুণমান ও স্বাস্থ্য প্রভাবের বিশ্লেষণ..."
}
        """.trimIndent()
    }

    private fun detectGs1CountryHint(barcode: String): String? {
        val clean = barcode.trim()
        return when {
            clean.startsWith("894") -> "GS1 Prefix 894: Registered in Bangladesh"
            clean.startsWith("890") -> "GS1 Prefix 890: Registered in India"
            clean.startsWith("896") -> "GS1 Prefix 896: Registered in Pakistan"
            clean.startsWith("69") -> "GS1 Prefix 690-699: Registered in China"
            clean.startsWith("885") -> "GS1 Prefix 885: Registered in Thailand"
            clean.startsWith("880") -> "GS1 Prefix 880: Registered in South Korea"
            clean.startsWith("49") || clean.startsWith("45") -> "GS1 Prefix: Registered in Japan"
            clean.startsWith("50") -> "GS1 Prefix 50: Registered in UK"
            clean.startsWith("76") -> "GS1 Prefix 76: Registered in Switzerland"
            else -> null
        }
    }

    private fun parseAiOutput(
        rawText: String,
        barcode: String,
        productName: String?,
        brand: String?,
        ingredients: String?,
        nutriScore: String?,
        novaGroup: Int?,
        sugarGrams: Double?,
        saturatedFatGrams: Double?,
        sodiumMg: Double?,
        usedGoogleSearch: Boolean
    ): AiProductResult {
        val jsonString = extractJsonFromText(rawText)
        return try {
            val json = JSONObject(jsonString)
            val resolvedName = json.optString("productName", "").trim().takeIf {
                it.isNotBlank() && !it.startsWith("Product #") && !it.equals("Unknown", ignoreCase = true)
            }
            val resolvedBrand = json.optString("brand", "").trim().takeIf {
                it.isNotBlank() && !it.equals("Unknown", ignoreCase = true)
            }
            val resolvedCategory = json.optString("category", "").trim().takeIf { it.isNotBlank() }
            val resolvedQuantity = json.optString("quantity", "").trim().takeIf { it.isNotBlank() }
            val resolvedIngredients = json.optString("ingredients", "").trim().takeIf { it.isNotBlank() }

            val motherCompany = json.optString("motherCompany", resolvedBrand ?: brand ?: "Unknown").ifBlank { "Unknown" }
            val country = json.optString("motherCompanyCountry", "Unknown")
            val corporateDetails = json.optString("corporateDetails", "")
            val healthGradeStr = json.optString("healthGrade", "MODERATE")
            val healthScore = json.optInt("healthScore", 55).coerceIn(0, 100)
            val healthSummaryBn = json.optString("healthSummaryBn", "")
            val healthSummaryEn = json.optString("healthSummaryEn", "")
            val halalStatusStr = json.optString("halalStatus", "MASHBOOH")
            val halalDetailsBn = json.optString("halalDetailsBn", "")
            val deepThinking = json.optString("deepThinkingReasoningBn", rawText)

            val additives = mutableListOf<String>()
            val additivesArr = json.optJSONArray("flaggedAdditives")
            if (additivesArr != null) {
                for (i in 0 until additivesArr.length()) {
                    additivesArr.optString(i).takeIf { it.isNotBlank() }?.let { additives.add(it) }
                }
            }

            val allergens = mutableListOf<String>()
            val allergensArr = json.optJSONArray("flaggedAllergens")
            if (allergensArr != null) {
                for (i in 0 until allergensArr.length()) {
                    allergensArr.optString(i).takeIf { it.isNotBlank() }?.let { allergens.add(it) }
                }
            }

            val grade = enumValues<HealthGrade>().firstOrNull { it.name == healthGradeStr } ?: HealthGrade.MODERATE
            val halal = enumValues<HalalStatus>().firstOrNull { it.name == halalStatusStr } ?: HalalStatus.MASHBOOH

            AiProductResult(
                resolvedName = resolvedName,
                resolvedBrand = resolvedBrand,
                resolvedCategory = resolvedCategory,
                resolvedQuantity = resolvedQuantity,
                resolvedIngredients = resolvedIngredients,
                motherCompany = motherCompany,
                motherCompanyCountry = country,
                corporateDetails = corporateDetails,
                healthGrade = grade,
                healthScore = healthScore,
                healthSummaryBn = healthSummaryBn,
                healthSummaryEn = healthSummaryEn,
                halalStatus = halal,
                halalDetailsBn = halalDetailsBn,
                flaggedAdditives = additives,
                flaggedAllergens = allergens,
                deepThinkingAnalysis = deepThinking,
                isAiAnalyzed = true,
                usedGoogleSearch = usedGoogleSearch
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing JSON from AI output: $rawText", e)
            fallbackRuleBasedEvaluation(
                barcode = barcode,
                name = productName,
                brand = brand,
                ingredients = ingredients,
                nutriScore = nutriScore,
                novaGroup = novaGroup,
                sugarGrams = sugarGrams,
                saturatedFatGrams = saturatedFatGrams,
                sodiumMg = sodiumMg,
                aiSucceeded = false
            )
        }
    }

    private fun extractJsonFromText(text: String): String {
        val fencePattern = Regex("```(?:json)?\\s*([\\s\\S]*?)\\s*```")
        val match = fencePattern.find(text)
        if (match != null) {
            return match.groupValues[1].trim()
        }
        val firstBrace = text.indexOf('{')
        val lastBrace = text.lastIndexOf('}')
        if (firstBrace != -1 && lastBrace != -1 && lastBrace > firstBrace) {
            return text.substring(firstBrace, lastBrace + 1).trim()
        }
        return text
    }

    private fun fallbackRuleBasedEvaluation(
        barcode: String,
        name: String?,
        brand: String?,
        ingredients: String?,
        nutriScore: String?,
        novaGroup: Int?,
        sugarGrams: Double?,
        saturatedFatGrams: Double?,
        sodiumMg: Double?,
        aiSucceeded: Boolean
    ): AiProductResult {
        val lowerBrand = (brand ?: "").lowercase()
        val lowerName = (name ?: "").lowercase()
        val lowerIng = (ingredients ?: "").lowercase()
        val isBangladeshBarcode = barcode.trim().startsWith("894")

        var parent = brand?.takeIf { it.isNotBlank() } ?: if (isBangladeshBarcode) "Bangladeshi Registered Brand (GS1 894)" else "Unknown Manufacturer"
        var country = if (isBangladeshBarcode) "Bangladesh" else "International / Local"
        var corpDetails = if (isBangladeshBarcode) {
            "বারকোড প্রিফিক্স 894 অনুযায়ী এটি বাংলাদেশের নিবন্ধিত পণ্য। সঠিক ব্র্যান্ড ও নাম পেতে পণ্যের সামনের ছবি তুলে AI দিয়ে যাচাই করুন।"
        } else {
            "অনলাইন ডাটাবেস ও রুল ইঞ্জিন দ্বারা পণ্যের উৎস যাচাই করা হয়েছে।"
        }

        when {
            "meril" in lowerName || "meril" in lowerBrand || "square" in lowerBrand || "radhuni" in lowerName || "ruchi" in lowerName || "chashi" in lowerName -> {
                parent = "Square Group (Square Toiletries / Consumer)"
                country = "Bangladesh"
                corpDetails = "স্কয়ার গ্রুপ বাংলাদেশের অন্যতম বৃহৎ ও বিশ্বস্ত দেশীয় শিল্পপ্রতিষ্ঠান।"
            }
            "nestle" in lowerBrand || "kitkat" in lowerName || "maggi" in lowerName || "nescafe" in lowerName -> {
                parent = "Nestlé S.A."
                country = "Switzerland"
                corpDetails = "নেস্‌লে বিশ্বের বৃহত্তম খাদ্য ও পানীয় উৎপাদনকারী বহুজাতিক কোম্পানি (সুইজারল্যান্ড)।"
            }
            "unilever" in lowerBrand || "knorr" in lowerName || "horlicks" in lowerName || "dove" in lowerName || "lipton" in lowerName -> {
                parent = "Unilever PLC"
                country = "United Kingdom"
                corpDetails = "ইউনিলিভার লন্ডনভিত্তিক অন্যতম বৃহৎ কনজিউমার গুডস কোম্পানি।"
            }
            "pran" in lowerBrand || "frooto" in lowerName || "pran" in lowerName -> {
                parent = "PRAN-RFL Group"
                country = "Bangladesh"
                corpDetails = "প্রাণ-আরএফএল গ্রুপ বাংলাদেশের অন্যতম শীর্ষস্থানীয় খাদ্য প্রক্রিয়াজাতকরণ ও রপ্তানিকারক প্রতিষ্ঠান।"
            }
            "akij" in lowerBrand || "mojo" in lowerName || "speed" in lowerName || "clemon" in lowerName -> {
                parent = "Akij Food & Beverage Ltd. (Akij Group)"
                country = "Bangladesh"
                corpDetails = "আকিজ গ্রুপ বাংলাদেশের অন্যতম বৃহৎ দেশীয় শিল্পপ্রতিষ্ঠান।"
            }
            "city group" in lowerBrand || "teer" in lowerName -> {
                parent = "City Group"
                country = "Bangladesh"
                corpDetails = "তীর ব্র্যান্ড সিটি গ্রুপের অন্যতম প্রধান ভোক্তা পণ্য।"
            }
            "coca-cola" in lowerBrand || "coke" in lowerName || "sprite" in lowerName || "fanta" in lowerName -> {
                parent = "The Coca-Cola Company"
                country = "United States"
                corpDetails = "আমেরিকান বহুজাতিক বেভারেজ কোম্পানি।"
            }
            "pepsi" in lowerBrand || "lays" in lowerName || "kurkure" in lowerName || "7up" in lowerName -> {
                parent = "PepsiCo, Inc."
                country = "United States"
                corpDetails = "আমেরিকান বহুজাতিক স্ন্যাক্স ও পানীয় প্রস্তুতকারক প্রতিষ্ঠান।"
            }
            "mondelez" in lowerBrand || "oreo" in lowerName || "cadbury" in lowerName -> {
                parent = "Mondelēz International"
                country = "United States"
                corpDetails = "বিশ্বখ্যাত কনফেকশনারি ও স্ন্যাক্স বহুজাতিক প্রতিষ্ঠান।"
            }
        }

        val isUnidentified = name.isNullOrBlank() || name.startsWith("Product #")
        if (isUnidentified && nutriScore == null && sugarGrams == null) {
            return AiProductResult(
                motherCompany = parent,
                motherCompanyCountry = country,
                corporateDetails = corpDetails,
                healthGrade = HealthGrade.UNKNOWN,
                healthScore = 50,
                healthSummaryBn = "এই বারকোডটি অনলাইন পাবলিক ডাটাবেসে পাওয়া যায়নি—পণ্যের ছবি তুলে AI দিয়ে যাচাই করুন।",
                healthSummaryEn = "Barcode not indexed in public databases yet — capture a photo to identify with AI.",
                halalStatus = HalalStatus.UNKNOWN,
                halalDetailsBn = "উপাদানের তথ্য না থাকায় হালাল যাচাই অসম্পূর্ণ রয়েছে।",
                flaggedAdditives = emptyList(),
                flaggedAllergens = emptyList(),
                deepThinkingAnalysis = "বারকোড #$barcode অনলাইন পাবলিক ডাটাবেসে পাওয়া যায়নি। বাংলাদেশি বা স্থানীয় অনেক পণ্য (যেমন প্রসাধনী, লিপ বাম, বা সিগারেট) উন্মুক্ত ফুড ডাটাবেসে তালিকাভুক্ত থাকে না। উপরের বাটন থেকে পণ্যের নাম লিখুন অথবা লেবেলের ছবি তুলুন।",
                isAiAnalyzed = false
            )
        }

        var score = when (nutriScore?.lowercase()) {
            "a" -> 90
            "b" -> 76
            "c" -> 58
            "d" -> 38
            "e" -> 22
            else -> 64
        }

        when (novaGroup) {
            1 -> score += 8
            2 -> score += 2
            3 -> score -= 4
            4 -> score -= 12
        }

        if (sugarGrams != null) {
            when {
                sugarGrams > 25.0 -> score -= 14
                sugarGrams > 12.5 -> score -= 7
                sugarGrams < 5.0 -> score += 4
            }
        }
        if (saturatedFatGrams != null) {
            when {
                saturatedFatGrams > 10.0 -> score -= 10
                saturatedFatGrams > 5.0 -> score -= 5
            }
        }
        if (sodiumMg != null) {
            when {
                sodiumMg > 600.0 -> score -= 10
                sodiumMg > 300.0 -> score -= 5
            }
        }

        score = score.coerceIn(10, 96)

        val grade = when {
            score >= 82 -> HealthGrade.EXCELLENT
            score >= 66 -> HealthGrade.GOOD
            score >= 46 -> HealthGrade.MODERATE
            score >= 28 -> HealthGrade.POOR
            else -> HealthGrade.CRITICAL
        }

        val hasPorkOrAlcohol = "pork" in lowerIng || "lard" in lowerIng || "carmine" in lowerIng ||
            "e120" in lowerIng || "bacon" in lowerIng || "wine" in lowerIng || "rum" in lowerIng
        val hasDoubtful = "gelatin" in lowerIng || "e471" in lowerIng || "e472" in lowerIng ||
            "emulsifier" in lowerIng || "rennet" in lowerIng

        val halalStatus = when {
            hasPorkOrAlcohol -> HalalStatus.HARAM
            hasDoubtful -> HalalStatus.MASHBOOH
            else -> HalalStatus.HALAL
        }

        val halalDetails = when (halalStatus) {
            HalalStatus.HARAM -> "উপাদান তালিকায় হারাম বা নিষিদ্ধ উপাদান (যেমন অ্যালকোহল/পর্ক/E120) পাওয়া গেছে।"
            HalalStatus.MASHBOOH -> "ইমালসিফায়ার বা জেলাটিন জাতীয় উপাদান রয়েছে—উৎস (উদ্ভিজ্জ নাকি প্রাণিজ) প্যাকেটে যাচাই করুন।"
            HalalStatus.HALAL -> "উপাদান বিশ্লেষণে স্পষ্ট কোনো হারাম বা সন্দেহজনক উপাদান পাওয়া যায়নি।"
            HalalStatus.UNKNOWN -> "পর্যাপ্ত উপাদান তথ্য পাওয়া যায়নি।"
        }

        val healthBn = when (grade) {
            HealthGrade.EXCELLENT -> "পুষ্টিগুণ চমৎকার ও প্রক্রিয়াজাত উপাদান কম—নিয়মিত গ্রহণের উপযোগী।"
            HealthGrade.GOOD -> "স্বাস্থ্যসম্মত পুষ্টিমান রয়েছে; পরিমিত গ্রহণে নিরাপদ।"
            HealthGrade.MODERATE -> "মাঝারি পুষ্টিমান—অতিরিক্ত চিনি, লবণ বা ফ্যাট থাকলে পরিমিত গ্রহণ করুন।"
            HealthGrade.POOR -> "চিনি/স্যাচুরেটেড ফ্যাট বা প্রক্রিয়াকরণের মাত্রা বেশি—সতর্কতার সাথে সীমিত গ্রহণ করুন।"
            HealthGrade.CRITICAL -> "অতি-প্রক্রিয়াজাত বা অতিরিক্ত ঝুঁকিপূর্ণ উপাদান—স্বাস্থ্যের জন্য ক্ষতিকর হতে পারে।"
            HealthGrade.UNKNOWN -> "পুষ্টি তথ্য সীমিত।"
        }

        val healthEn = when (grade) {
            HealthGrade.EXCELLENT -> "High nutritional quality with minimal processing."
            HealthGrade.GOOD -> "Balanced nutrition profile suitable for regular moderate intake."
            HealthGrade.MODERATE -> "Moderate nutrition score; watch sugar, sodium, or saturated fat."
            HealthGrade.POOR -> "High sugar, fat, sodium, or ultra-processing detected; limit intake."
            HealthGrade.CRITICAL -> "Ultra-processed or high-risk profile; avoid or consume rarely."
            HealthGrade.UNKNOWN -> "Limited nutrition data available."
        }

        return AiProductResult(
            motherCompany = parent,
            motherCompanyCountry = country,
            corporateDetails = corpDetails,
            healthGrade = grade,
            healthScore = score,
            healthSummaryBn = healthBn,
            healthSummaryEn = healthEn,
            halalStatus = halalStatus,
            halalDetailsBn = halalDetails,
            flaggedAdditives = emptyList(),
            flaggedAllergens = emptyList(),
            deepThinkingAnalysis = "${name ?: "পণ্য #$barcode"} ($parent)-এর অনলাইন পুষ্টিমান (স্কোর: $score/100) ও উপাদান বিশ্লেষণের ভিত্তিতে মূল্যায়ন সম্পন্ন হয়েছে।",
            isAiAnalyzed = aiSucceeded
        )
    }
}

data class AiProductResult(
    val resolvedName: String? = null,
    val resolvedBrand: String? = null,
    val resolvedCategory: String? = null,
    val resolvedQuantity: String? = null,
    val resolvedIngredients: String? = null,
    val motherCompany: String,
    val motherCompanyCountry: String,
    val corporateDetails: String,
    val healthGrade: HealthGrade,
    val healthScore: Int,
    val healthSummaryBn: String,
    val healthSummaryEn: String,
    val halalStatus: HalalStatus,
    val halalDetailsBn: String,
    val flaggedAdditives: List<String>,
    val flaggedAllergens: List<String>,
    val deepThinkingAnalysis: String,
    val isAiAnalyzed: Boolean = true,
    val usedGoogleSearch: Boolean = false
)

data class AiImageProductResult(
    val detectedBarcode: String,
    val productName: String,
    val brand: String,
    val category: String?,
    val quantity: String?,
    val ingredients: String,
    val analysis: AiProductResult
)

enum class AuthenticityVerdict(val labelBn: String, val labelEn: String) {
    LIKELY_AUTHENTIC("সম্ভাব্য আসল পণ্য", "Likely Authentic"),
    SUSPICIOUS_CHECK_CAREFULLY("সতর্কতা: ভালোভাবে যাচাই করুন", "Check Carefully"),
    HIGH_FAKE_RISK("নকল হওয়ার উচ্চ ঝুঁকি!", "High Counterfeit Risk")
}

data class AuthenticityInspectionResult(
    val verdict: AuthenticityVerdict,
    val confidenceScore: Int,
    val bstiOrSealStatusBn: String,
    val expiryDateDetected: String,
    val batchOrQrDetected: String,
    val passedChecksBn: List<String>,
    val redFlagsBn: List<String>,
    val summaryBn: String,
    val summaryEn: String
)

data class ProductAlternative(
    val name: String,
    val brandAndCountry: String,
    val reasonBn: String,
    val reasonEn: String,
    val isBangladeshi: Boolean
)
