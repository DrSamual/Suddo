package com.example.data.ai

import android.util.Log
import com.example.data.model.HalalStatus
import com.example.data.model.HealthGrade
import com.example.data.model.ProductInfo
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiProductAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L

class AiProductAnalyzer {

    // Primary model as requested: gemini-4-carbon with ThinkingLevel.HIGH and no maxOutputTokens
    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            }
        )
    }

    // High availability fallback model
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

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primaryModel)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary gemini-4-carbon timed out after ${PRIMARY_TIMEOUT_MS}ms, failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient error, falling over to fallback", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(fallbackModel)
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || "400" in msg || "403" in msg) return false
            return "429" in msg || "503" in msg || "504" in msg || "overloaded" in msg || "quota" in msg
        }
        return false
    }

    /**
     * Conducts a deep corporate ownership, health risk, and Halal suitability evaluation.
     */
    suspend fun analyzeProduct(
        barcode: String,
        productName: String?,
        brand: String?,
        ingredients: String?,
        categories: String?
    ): AiProductResult {
        val prompt = buildAnalysisPrompt(barcode, productName, brand, ingredients, categories)

        return try {
            val rawOutput = runWithFallback { model ->
                val response = model.generateContent(prompt)
                response.text.orEmpty()
            }
            parseAiOutput(rawOutput, productName, brand)
        } catch (e: Exception) {
            Log.e(TAG, "Failed AI product analysis", e)
            fallbackRuleBasedEvaluation(barcode, productName, brand, ingredients)
        }
    }

    private fun buildAnalysisPrompt(
        barcode: String,
        name: String?,
        brand: String?,
        ingredients: String?,
        categories: String?
    ): String {
        return """
You are an expert global food scientist and corporate intelligence analyst specializing in Bangladeshi and worldwide consumer goods.
Analyze the following product:
- Barcode / Code: "$barcode"
- Product Name: "${name ?: "Unknown"}"
- Brand: "${brand ?: "Unknown"}"
- Ingredients: "${ingredients ?: "Not specified"}"
- Categories: "${categories ?: "Not specified"}"

Perform deep thinking to uncover:
1. MOTHER COMPANY (মাদার কোম্পানি):
   - What is the ultimate parent company/conglomerate that owns this brand? (e.g., KitKat -> Nestlé, Switzerland; Oreo -> Mondelēz International, USA; Dove/Horlicks -> Unilever, UK; Pran Frooto -> PRAN-RFL Group, Bangladesh; Radhuni Mustard Oil -> Square Group, Bangladesh; Teer Sugar/Oil -> City Group, Bangladesh; Maggi -> Nestlé; Pepsi/Lays -> PepsiCo, USA).
   - Country of origin of the parent company.
   - Any notable corporate ownership notes or ethical context.

2. HEALTH & QUALITY ASSESSMENT (স্বাস্থ্যসম্মত কিনা ও গুণমান):
   - Health Grade: Choose one: EXCELLENT, GOOD, MODERATE, POOR, or CRITICAL.
   - Health Score: 0 to 100.
   - Is it healthy? Detail high sugars, sodium, trans fats, palm oil, artificial colors/preservatives, processing degree.
   - Short verdict summary in both Bengali and English.

3. HALAL & INGREDIENT SAFETY (হালাল/হারাম ও প্রিজারভেটিভ):
   - Status: Choose one: HALAL, HARAM, or MASHBOOH (doubtful).
   - Check for E-numbers (e.g. E120 carmine/cochineal is haram, E471/E472 mono-diglycerides may be animal or plant source, gelatin sources, alcohol residues).
   - List flagged additives and allergens.

4. IN-DEPTH REASONING (বিস্তারিত পর্যালোচনা):
   - A clear, authoritative explanation in Bengali with key English terms explaining the mother company's background and nutritional impact.

Respond with a strictly formatted JSON block wrapped in ```json ``` with these exact keys:
{
  "motherCompany": "Parent Conglomerate Name",
  "motherCompanyCountry": "Country",
  "corporateDetails": "Short background of ownership in Bengali & English",
  "healthGrade": "EXCELLENT|GOOD|MODERATE|POOR|CRITICAL",
  "healthScore": 65,
  "healthSummaryBn": "বাংলায় স্বাস্থ্য মূল্যায়ন",
  "healthSummaryEn": "English health verdict",
  "halalStatus": "HALAL|HARAM|MASHBOOH",
  "halalDetailsBn": "হালাল সংক্রান্ত বিস্তারিত বাংলা তথ্য",
  "flaggedAdditives": ["E-number or additive names"],
  "flaggedAllergens": ["Allergen names"],
  "deepThinkingReasoningBn": "বিস্তারিত অভিভাবক কোম্পানি, গুণমান ও স্বাস্থ্য প্রভাবের বিশ্লেষণ..."
}
        """.trimIndent()
    }

    private fun parseAiOutput(rawText: String, productName: String?, brand: String?): AiProductResult {
        val jsonString = extractJsonFromText(rawText)
        return try {
            val json = JSONObject(jsonString)
            val motherCompany = json.optString("motherCompany", brand ?: "Unknown")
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
                    additives.add(additivesArr.getString(i))
                }
            }

            val allergens = mutableListOf<String>()
            val allergensArr = json.optJSONArray("flaggedAllergens")
            if (allergensArr != null) {
                for (i in 0 until allergensArr.length()) {
                    allergens.add(allergensArr.getString(i))
                }
            }

            val grade = try {
                HealthGrade.valueOf(healthGradeStr)
            } catch (e: Exception) {
                HealthGrade.MODERATE
            }

            val halal = try {
                HalalStatus.valueOf(halalStatusStr)
            } catch (e: Exception) {
                HalalStatus.MASHBOOH
            }

            AiProductResult(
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
                deepThinkingAnalysis = deepThinking
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing JSON from AI output: $rawText", e)
            fallbackRuleBasedEvaluation("", productName, brand, null)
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
        ingredients: String?
    ): AiProductResult {
        val lowerBrand = (brand ?: "").lowercase()
        val lowerName = (name ?: "").lowercase()
        val lowerIng = (ingredients ?: "").lowercase()

        var parent = "Unknown Manufacturer"
        var country = "International / Local"
        var corpDetails = "তথ্য যাচাইাধীন রয়েছে।"

        // Known multinational and Bangladeshi conglomerates rule-matching
        when {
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
            "square" in lowerBrand || "radhuni" in lowerName || "ruchi" in lowerName || "chashi" in lowerName -> {
                parent = "Square Group (Square Consumer Products)"
                country = "Bangladesh"
                corpDetails = "স্কয়ার গ্রুপ বাংলাদেশের একটি অন্যতম শীর্ষস্থানীয় দেশীয় ব্যবসায়িক প্রতিষ্ঠান।"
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

        val hasPork = "pork" in lowerIng || "lard" in lowerIng || "carmine" in lowerIng || "e120" in lowerIng
        val halalStatus = if (hasPork) HalalStatus.HARAM else HalalStatus.HALAL

        return AiProductResult(
            motherCompany = parent,
            motherCompanyCountry = country,
            corporateDetails = corpDetails,
            healthGrade = HealthGrade.MODERATE,
            healthScore = 60,
            healthSummaryBn = "পরিমিত মাত্রায় গ্রহণ উপযোগী খাদ্য উপাদান রয়েছে।",
            healthSummaryEn = "Suitable for consumption in moderate quantities.",
            halalStatus = halalStatus,
            halalDetailsBn = if (hasPork) "হারাম উপাদান শনাক্ত হয়েছে।" else "সাধারণত কোনো স্পষ্ট নিষিদ্ধ উপাদান পাওয়া যায়নি।",
            flaggedAdditives = emptyList(),
            flaggedAllergens = emptyList(),
            deepThinkingAnalysis = "$parent-এর অধীনস্থ পণ্য $name। পুষ্টি উপাদান ও প্রিজারভেটিভ মাত্রা সহনশীল রাখতে অতিরিক্ত চিনি ও সোডিয়াম সতর্কতার সাথে গ্রহণ করুন।"
        )
    }
}

data class AiProductResult(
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
    val deepThinkingAnalysis: String
)
