package com.example.data.model

enum class BarcodeChecksumStatus {
    VALID_GS1,
    INVALID_CHECKSUM,
    NON_STANDARD_OR_PHOTO_ID
}

data class BarcodeAuthenticityReport(
    val checksumStatus: BarcodeChecksumStatus,
    val gs1RegisteredCountry: String?,
    val gs1CountryFlag: String,
    val databaseVerified: Boolean,
    val originMatchesGs1: Boolean?,
    val summaryBn: String,
    val summaryEn: String
)

object BarcodeAuthenticityValidator {

    /**
     * Validates standard GS1 barcodes (EAN-13, EAN-8, UPC-A, GTIN-14) using the official
     * Modulo-10 check digit algorithm and compares the GS1 country prefix against product origin.
     */
    fun validate(product: ProductInfo): BarcodeAuthenticityReport {
        val rawCode = product.barcode.trim()
        val isNumericStandard = rawCode.all { it.isDigit() } && rawCode.length in setOf(8, 12, 13, 14)

        val checksumStatus = if (isNumericStandard) {
            if (isValidGs1CheckDigit(rawCode)) {
                BarcodeChecksumStatus.VALID_GS1
            } else {
                BarcodeChecksumStatus.INVALID_CHECKSUM
            }
        } else {
            BarcodeChecksumStatus.NON_STANDARD_OR_PHOTO_ID
        }

        val gs1Country = if (rawCode.all { it.isDigit() } && rawCode.length >= 3) {
            resolveGs1Country(rawCode)
        } else {
            null
        }
        val flag = CountryFlagHelper.flagForCountry(gs1Country)

        val dbVerified = !product.isUnidentified && (
            "OpenFoodFacts" in product.dataSource ||
                "OpenProductsFacts" in product.dataSource ||
                "OpenBeautyFacts" in product.dataSource ||
                "UPCitemdb" in product.dataSource ||
                "Google Search" in product.dataSource ||
                "Firebase Cloud" in product.dataSource
            )

        val claimedOrigin = product.originCountry?.lowercase().orEmpty()
        val originMatchesGs1 = if (gs1Country != null && claimedOrigin.isNotBlank() &&
            "unknown" !in claimedOrigin && "international" !in claimedOrigin
        ) {
            val gs1Lower = gs1Country.lowercase()
            gs1Lower in claimedOrigin || claimedOrigin in gs1Lower ||
                (gs1Lower == "united states" && ("usa" in claimedOrigin || "america" in claimedOrigin)) ||
                (gs1Lower == "united kingdom" && ("uk" in claimedOrigin || "britain" in claimedOrigin))
        } else {
            null
        }

        val (summaryBn, summaryEn) = when (checksumStatus) {
            BarcodeChecksumStatus.INVALID_CHECKSUM -> Pair(
                "⚠️ সতর্কতা: এই বারকোডের GS1 চেক-ডিজিট গাণিতিকভাবে ভুল! নকল বা প্রিন্ট ত্রুটিপূর্ণ স্টিকার হতে পারে।",
                "⚠️ Warning: Barcode GS1 check digit is mathematically invalid! Possible counterfeit or misprinted label."
            )
            BarcodeChecksumStatus.VALID_GS1 -> {
                if (dbVerified) {
                    Pair(
                        "✓ GS1 বারকোড চেকসাম বৈধ (${gs1Country ?: "আন্তর্জাতিক"} নিবন্ধন) এবং অনলাইন রেকর্ড পাওয়া গেছে। প্যাকেটের মেয়াদ, বানান ও সিল ছবি দিয়ে যাচাই করুন।",
                        "✓ Valid GS1 checksum (${gs1Country ?: "Global"} registry) & online match found. Inspect seal & print via photo check for full verification."
                    )
                } else {
                    Pair(
                        "✓ GS1 বারকোড ফরম্যাট সঠিক (${gs1Country ?: "আন্তর্জাতিক"}), তবে পাবলিক ডাটাবেসে পাওয়া যায়নি। নিচে ছবি তুলে নকল-আসল যাচাই করুন।",
                        "✓ Valid GS1 format (${gs1Country ?: "Global"}), not yet listed publicly. Run photo inspection below to check packaging."
                    )
                }
            }
            BarcodeChecksumStatus.NON_STANDARD_OR_PHOTO_ID -> Pair(
                "ছবি বা কাস্টম কোড থেকে বিশ্লেষিত—আসল-নকল নিশ্চিত হতে প্যাকেটের সিল, বানান ও মেয়াদের ছবি যাচাই করুন।",
                "Identified via photo or custom code — inspect packaging seal, spelling & expiry date below."
            )
        }

        return BarcodeAuthenticityReport(
            checksumStatus = checksumStatus,
            gs1RegisteredCountry = gs1Country,
            gs1CountryFlag = flag,
            databaseVerified = dbVerified,
            originMatchesGs1 = originMatchesGs1,
            summaryBn = summaryBn,
            summaryEn = summaryEn
        )
    }

    fun isValidGs1CheckDigit(digits: String): Boolean {
        if (digits.length !in setOf(8, 12, 13, 14) || !digits.all { it.isDigit() }) {
            return false
        }
        val body = digits.dropLast(1)
        val expectedCheckDigit = digits.last().digitToInt()
        var sum = 0
        // GS1 Modulo-10: starting from the rightmost digit of body, weights alternate 3, 1, 3, 1...
        for (i in body.indices) {
            val digit = body[body.length - 1 - i].digitToInt()
            val weight = if (i % 2 == 0) 3 else 1
            sum += digit * weight
        }
        val computed = (10 - (sum % 10)) % 10
        return computed == expectedCheckDigit
    }

    fun resolveGs1Country(digits: String): String? {
        if (digits.length < 3 || !digits.take(3).all { it.isDigit() }) return null
        val prefix3 = digits.take(3).toInt()
        val prefix2 = digits.take(2).toInt()
        return when {
            prefix3 == 894 -> "Bangladesh"
            prefix3 == 890 -> "India"
            prefix3 == 896 -> "Pakistan"
            prefix3 in 690..699 -> "China"
            prefix3 == 885 -> "Thailand"
            prefix3 == 880 -> "South Korea"
            prefix3 == 888 -> "Singapore"
            prefix3 == 955 -> "Malaysia"
            prefix3 == 899 -> "Indonesia"
            prefix3 == 893 -> "Vietnam"
            prefix3 == 869 -> "Turkey"
            prefix3 == 629 -> "UAE"
            prefix3 == 628 -> "Saudi Arabia"
            prefix3 in 450..459 || prefix3 in 490..499 -> "Japan"
            prefix3 in 500..509 -> "United Kingdom"
            prefix3 in 760..769 -> "Switzerland"
            prefix3 in 400..440 -> "Germany"
            prefix3 in 300..379 -> "France"
            prefix3 in 800..839 -> "Italy"
            prefix3 in 840..849 -> "Spain"
            prefix3 in 870..879 -> "Netherlands"
            prefix3 in 930..939 -> "Australia"
            prefix2 in 0..13 -> "United States"
            else -> null
        }
    }
}
