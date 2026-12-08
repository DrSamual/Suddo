package com.example.admin.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class SponsoredCampaign(
    @DocumentId val id: String = "",
    val name: String = "",
    val brandAndCountry: String = "",
    val categoryKeywords: String = "all",
    val reasonBn: String = "",
    val reasonEn: String = "",
    val actionUrl: String? = null,
    val bangladeshi: Boolean = true,
    val active: Boolean = true,
    val priority: Int = 50,
    val impressions: Int = 0,
    val clicks: Int = 0,
    val createdBy: String = ""
)

@Keep
@IgnoreExtraProperties
data class VerifiedBrand(
    @DocumentId val id: String = "",
    val brandName: String = "",
    val motherCompany: String = "",
    val country: String = "",
    val verificationTipBn: String = "",
    val verificationTipEn: String = "",
    val officialUrl: String? = null,
    val active: Boolean = true,
    val verifiedBy: String = ""
)

enum class ReportReason(val labelBn: String, val labelEn: String) {
    WRONG_INFO("ভুল তথ্য/স্কোর", "Wrong Info/Score"),
    COUNTERFEIT_SUSPECT("নকল সন্দেহ", "Counterfeit Suspect"),
    HALAL_DISPUTE("হালাল আপত্তি", "Halal Dispute"),
    OTHER("অন্যান্য", "Other")
}

enum class ReportStatus(val labelBn: String, val labelEn: String) {
    OPEN("অপেক্ষমাণ", "Open"),
    RESOLVED("সমাধান হয়েছে", "Resolved"),
    DISMISSED("বাতিল", "Dismissed")
}

@Keep
@IgnoreExtraProperties
data class ProductReportItem(
    @DocumentId val id: String = "",
    val barcode: String = "",
    val productName: String = "",
    val reason: ReportReason = ReportReason.WRONG_INFO,
    val details: String = "",
    val reporterUid: String = "",
    val reporterEmail: String? = null,
    val status: ReportStatus = ReportStatus.OPEN,
    val adminNote: String? = null
)

@Keep
@IgnoreExtraProperties
data class AppConfig(
    val dailyFreeAiLimit: Int = 5,
    val sponsoredAdsEnabled: Boolean = true,
    val announcementBn: String = "",
    val announcementEn: String = ""
)

@Keep
@IgnoreExtraProperties
data class AdminOperator(
    @DocumentId val uid: String = "",
    val email: String = "",
    val name: String = "",
    val addedBy: String = ""
)

@Keep
@IgnoreExtraProperties
data class CatalogProduct(
    @DocumentId val id: String = "",
    val barcode: String = "",
    val name: String = "",
    val brand: String = "",
    val motherCompany: String = "",
    val originCountry: String = "",
    val categories: String = "",
    val healthGrade: String = "MODERATE",
    val healthScore: Int = 50,
    val healthSummary: String = "",
    val halalStatus: String = "UNKNOWN",
    val halalDetails: String = "",
    val scanCount: Int = 1,
    val dataSource: String = ""
)
