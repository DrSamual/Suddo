package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class SponsoredAlternative(
    @DocumentId val id: String = "",
    val name: String = "",
    val brandAndCountry: String = "",
    val categoryKeywords: String = "",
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

@Keep
@IgnoreExtraProperties
data class AppConfig(
    val dailyFreeAiLimit: Int = 5,
    val sponsoredAdsEnabled: Boolean = true,
    val announcementBn: String = "",
    val announcementEn: String = ""
)

enum class ReportReason(val labelBn: String, val labelEn: String) {
    WRONG_INFO("পণ্যের তথ্য বা স্কোর ভুল", "Wrong product info or score"),
    COUNTERFEIT_SUSPECT("বাজারে নকল পণ্য সন্দেহ", "Suspected counterfeit batch"),
    HALAL_DISPUTE("হালাল / উপাদান নিয়ে আপত্তি", "Halal or ingredient issue"),
    OTHER("অন্যান্য সমস্যা", "Other issue")
}

enum class ReportStatus(val labelBn: String, val labelEn: String) {
    OPEN("অপেক্ষমাণ", "Open"),
    RESOLVED("সমাধান হয়েছে", "Resolved"),
    DISMISSED("বাতিল", "Dismissed")
}

@Keep
@IgnoreExtraProperties
data class ProductReport(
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
