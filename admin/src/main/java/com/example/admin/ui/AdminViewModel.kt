package com.example.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.admin.data.AdminRepository
import com.example.admin.model.AdminOperator
import com.example.admin.model.AppConfig
import com.example.admin.model.CatalogProduct
import com.example.admin.model.ProductReportItem
import com.example.admin.model.ReportStatus
import com.example.admin.model.SponsoredCampaign
import com.example.admin.model.VerifiedBrand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AdminAccessState {
    data object Checking : AdminAccessState
    data object Authorized : AdminAccessState
    data class Denied(val uid: String, val email: String?) : AdminAccessState
}

class AdminViewModel(
    private val repository: AdminRepository,
    val currentUid: String,
    val currentEmail: String?
) : ViewModel() {

    private val _accessState = MutableStateFlow<AdminAccessState>(AdminAccessState.Checking)
    val accessState: StateFlow<AdminAccessState> = _accessState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val appConfig: StateFlow<AppConfig> = repository.observeAppConfig()
        .catch { emit(AppConfig()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppConfig())

    val campaigns: StateFlow<List<SponsoredCampaign>> = repository.observeSponsoredCampaigns()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val verifiedBrands: StateFlow<List<VerifiedBrand>> = repository.observeVerifiedBrands()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val reports: StateFlow<List<ProductReportItem>> = repository.observeReports()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val catalogProducts: StateFlow<List<CatalogProduct>> = repository.observeCatalogProducts()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val admins: StateFlow<List<AdminOperator>> = repository.observeAdmins()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        recheckAccess()
    }

    fun recheckAccess() {
        _accessState.value = AdminAccessState.Checking
        viewModelScope.launch {
            val allowed = repository.verifyIsAdmin()
            _accessState.value = if (allowed) {
                AdminAccessState.Authorized
            } else {
                AdminAccessState.Denied(uid = currentUid, email = currentEmail)
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun saveConfig(config: AppConfig) {
        viewModelScope.launch {
            val res = repository.saveAppConfig(config)
            _statusMessage.value = if (res.isSuccess) {
                "অ্যাপ কনফিগারেশন সেভ হয়েছে।"
            } else {
                "কনফিগারেশন সেভ ব্যর্থ: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun saveCampaign(campaign: SponsoredCampaign) {
        viewModelScope.launch {
            val res = repository.saveSponsoredCampaign(campaign)
            _statusMessage.value = if (res.isSuccess) {
                "স্পন্সরড ক্যাম্পেইন সংরক্ষণ হয়েছে।"
            } else {
                "ক্যাম্পেইন সেভ ব্যর্থ: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun toggleCampaignActive(campaign: SponsoredCampaign) {
        saveCampaign(campaign.copy(active = !campaign.active))
    }

    fun deleteCampaign(id: String) {
        viewModelScope.launch {
            val res = repository.deleteSponsoredCampaign(id)
            _statusMessage.value = if (res.isSuccess) "ক্যাম্পেইন মুছে ফেলা হয়েছে।" else "ডিলিট ব্যর্থ।"
        }
    }

    fun saveVerifiedBrand(brand: VerifiedBrand) {
        viewModelScope.launch {
            val res = repository.saveVerifiedBrand(brand)
            _statusMessage.value = if (res.isSuccess) {
                "ভেরিফায়েড ব্র্যান্ড সংরক্ষণ হয়েছে।"
            } else {
                "ব্র্যান্ড সেভ ব্যর্থ: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun toggleBrandActive(brand: VerifiedBrand) {
        saveVerifiedBrand(brand.copy(active = !brand.active))
    }

    fun deleteVerifiedBrand(id: String) {
        viewModelScope.launch {
            val res = repository.deleteVerifiedBrand(id)
            _statusMessage.value = if (res.isSuccess) "ব্র্যান্ড মুছে ফেলা হয়েছে।" else "ডিলিট ব্যর্থ।"
        }
    }

    fun updateReport(reportId: String, status: ReportStatus, adminNote: String) {
        viewModelScope.launch {
            val res = repository.updateReportStatus(reportId, status, adminNote)
            _statusMessage.value = if (res.isSuccess) "রিপোর্ট আপডেট হয়েছে।" else "আপডেট ব্যর্থ।"
        }
    }

    fun deleteReport(reportId: String) {
        viewModelScope.launch {
            val res = repository.deleteReport(reportId)
            _statusMessage.value = if (res.isSuccess) "রিপোর্ট মুছে ফেলা হয়েছে।" else "ডিলিট ব্যর্থ।"
        }
    }

    fun updateProduct(product: CatalogProduct) {
        viewModelScope.launch {
            val res = repository.updateCatalogProduct(product)
            _statusMessage.value = if (res.isSuccess) {
                "পণ্যের তথ্য আপডেট হয়েছে।"
            } else {
                "পণ্য আপডেট ব্যর্থ: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun deleteProduct(docId: String) {
        viewModelScope.launch {
            val res = repository.deleteCatalogProduct(docId)
            _statusMessage.value = if (res.isSuccess) "পণ্য ডাটাবেস থেকে মুছে ফেলা হয়েছে।" else "ডিলিট ব্যর্থ।"
        }
    }

    fun addAdmin(uid: String, email: String, name: String) {
        viewModelScope.launch {
            val res = repository.addAdmin(uid, email, name)
            _statusMessage.value = if (res.isSuccess) {
                "নতুন এডমিন যোগ হয়েছে।"
            } else {
                "এডমিন যোগ ব্যর্থ: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun removeAdmin(uid: String) {
        viewModelScope.launch {
            val res = repository.removeAdmin(uid)
            _statusMessage.value = if (res.isSuccess) "এডমিন সরানো হয়েছে।" else "অপারেশন ব্যর্থ।"
        }
    }
}
