package com.example.data.model

object CountryFlagHelper {

    fun flagForCountry(country: String?): String {
        val c = country?.trim()?.lowercase().orEmpty()
        if (c.isBlank()) return "🌐"
        return when {
            "bangladesh" in c || "bd" == c || "বাংলাদেশ" in c -> "🇧🇩"
            "switzerland" in c || "swiss" in c || "সুইজারল্যান্ড" in c -> "🇨🇭"
            "united kingdom" in c || "uk" in c || "england" in c || "britain" in c || "যুক্তরাজ্য" in c -> "🇬🇧"
            "united states" in c || "usa" in c || "u.s." in c || "america" in c || "যুক্তরাষ্ট্র" in c -> "🇺🇸"
            "india" in c || "ভারত" in c -> "🇮🇳"
            "pakistan" in c || "পাকিস্তান" in c -> "🇵🇰"
            "china" in c || "চীন" in c -> "🇨🇳"
            "japan" in c || "জাপান" in c -> "🇯🇵"
            "korea" in c || "কোরিয়া" in c -> "🇰🇷"
            "thailand" in c || "থাইল্যান্ড" in c -> "🇹🇭"
            "malaysia" in c || "মালয়েশিয়া" in c -> "🇲🇾"
            "indonesia" in c || "ইন্দোনেশিয়া" in c -> "🇮🇩"
            "singapore" in c || "সিঙ্গাপুর" in c -> "🇸🇬"
            "turkey" in c || "türkiye" in c || "তুরস্ক" in c -> "🇹🇷"
            "uae" in c || "emirates" in c || "dubai" in c -> "🇦🇪"
            "saudi" in c || "সৌদি" in c -> "🇸🇦"
            "germany" in c || "জার্মানি" in c -> "🇩🇪"
            "france" in c || "ফ্রান্স" in c -> "🇫🇷"
            "italy" in c || "ইতালি" in c -> "🇮🇹"
            "spain" in c || "স্পেন" in c -> "🇪🇸"
            "netherlands" in c || "holland" in c -> "🇳🇱"
            "australia" in c || "অস্ট্রেলিয়া" in c -> "🇦🇺"
            "canada" in c || "কানাডা" in c -> "🇨🇦"
            "vietnam" in c -> "🇻🇳"
            "brazil" in c -> "🇧🇷"
            "mexico" in c -> "🇲🇽"
            "new zealand" in c -> "🇳🇿"
            else -> "🌍"
        }
    }
}
