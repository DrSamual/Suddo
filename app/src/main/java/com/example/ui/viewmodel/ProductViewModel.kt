package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AuthenticityInspectionResult
import com.example.data.ai.ProductAlternative
import com.example.data.local.DailyAiQuotaStore
import com.example.data.local.UserHealthProfile
import com.example.data.local.UserHealthProfileStore
import com.example.data.model.AppConfig
import com.example.data.model.ProductInfo
import com.example.data.model.ReportReason
import com.example.data.model.SponsoredAlternative
import com.example.data.model.VerifiedBrand
import com.example.data.repository.ProductRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppLanguage {
    BANGLA, ENGLISH
}

sealed interface ProductUiState {
    data object Idle : ProductUiState
    data class Loading(val barcode: String) : ProductUiState
    data class Success(val product: ProductInfo) : ProductUiState
    data class Error(val messageBn: String, val messageEn: String) : ProductUiState
}

sealed interface HistoryState {
    data object Loading : HistoryState
    data class Success(val items: List<ProductInfo>) : HistoryState
    data class Error(val message: String) : HistoryState
}

sealed interface AuthenticityUiState {
    data object Idle : AuthenticityUiState
    data object Analyzing : AuthenticityUiState
    data class Result(val inspection: AuthenticityInspectionResult) : AuthenticityUiState
    data class Error(val messageBn: String, val messageEn: String) : AuthenticityUiState
}

class ProductViewModel(
    private val repository: ProductRepository,
    private val healthProfileStore: UserHealthProfileStore,
    private val quotaStore: DailyAiQuotaStore,
    val currentUserId: String
) : ViewModel() {

    private val _currentLanguage = MutableStateFlow(AppLanguage.BANGLA)
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    private val _uiState = MutableStateFlow<ProductUiState>(ProductUiState.Idle)
    val uiState: StateFlow<ProductUiState> = _uiState.asStateFlow()

    private val _isCameraScannerActive = MutableStateFlow(false)
    val isCameraScannerActive: StateFlow<Boolean> = _isCameraScannerActive.asStateFlow()

    private val _authenticityCaptureTarget = MutableStateFlow<ProductInfo?>(null)
    val authenticityCaptureTarget: StateFlow<ProductInfo?> = _authenticityCaptureTarget.asStateFlow()

    private val _authenticityState = MutableStateFlow<AuthenticityUiState>(AuthenticityUiState.Idle)
    val authenticityState: StateFlow<AuthenticityUiState> = _authenticityState.asStateFlow()

    private val _alternatives = MutableStateFlow<List<ProductAlternative>>(emptyList())
    val alternatives: StateFlow<List<ProductAlternative>> = _alternatives.asStateFlow()

    private val _sponsoredAlternatives = MutableStateFlow<List<SponsoredAlternative>>(emptyList())
    val sponsoredAlternatives: StateFlow<List<SponsoredAlternative>> = _sponsoredAlternatives.asStateFlow()

    private val _isLoadingAlternatives = MutableStateFlow(false)
    val isLoadingAlternatives: StateFlow<Boolean> = _isLoadingAlternatives.asStateFlow()

    private val _appConfig = MutableStateFlow(AppConfig())
    val appConfig: StateFlow<AppConfig> = _appConfig.asStateFlow()

    private val _isAdminUser = MutableStateFlow(false)
    val isAdminUser: StateFlow<Boolean> = _isAdminUser.asStateFlow()

    private val _verifiedBrand = MutableStateFlow<VerifiedBrand?>(null)
    val verifiedBrand: StateFlow<VerifiedBrand?> = _verifiedBrand.asStateFlow()

    private val _isSubmittingReport = MutableStateFlow(false)
    val isSubmittingReport: StateFlow<Boolean> = _isSubmittingReport.asStateFlow()

    private val _reportResultMessage = MutableStateFlow<Pair<String, String>?>(null)
    val reportResultMessage: StateFlow<Pair<String, String>?> = _reportResultMessage.asStateFlow()

    val quotaUsedToday: StateFlow<Int> = quotaStore.usedTodayFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0
        )

    val healthProfile: StateFlow<UserHealthProfile> = healthProfileStore.profileFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserHealthProfile()
        )

    val historyState: StateFlow<HistoryState> = repository.observeHistory()
        .map<List<ProductInfo>, HistoryState> { HistoryState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(HistoryState.Error(rootError.localizedMessage ?: "Failed to sync history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = HistoryState.Loading
        )

    val scanHistory: StateFlow<List<ProductInfo>> = historyState
        .map { state -> (state as? HistoryState.Success)?.items ?: emptyList() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val bookmarks: StateFlow<List<ProductInfo>> = scanHistory
        .map { list -> list.filter { it.isBookmarked } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            _appConfig.value = repository.getAppConfig()
            _isAdminUser.value = repository.isUserAdmin()
        }
    }

    fun toggleLanguage() {
        _currentLanguage.value = if (_currentLanguage.value == AppLanguage.BANGLA) {
            AppLanguage.ENGLISH
        } else {
            AppLanguage.BANGLA
        }
    }

    fun updateHealthProfile(profile: UserHealthProfile) {
        viewModelScope.launch {
            healthProfileStore.updateProfile(profile)
        }
    }

    fun setCameraScannerActive(active: Boolean) {
        if (!active) {
            _authenticityCaptureTarget.value = null
        }
        _isCameraScannerActive.value = active
    }

    fun openCameraForAuthenticity(product: ProductInfo) {
        _authenticityCaptureTarget.value = product
        _isCameraScannerActive.value = true
    }

    fun handleCameraPhotoCaptured(bitmap: Bitmap) {
        val target = _authenticityCaptureTarget.value
        _authenticityCaptureTarget.value = null
        _isCameraScannerActive.value = false
        if (target != null) {
            inspectPackagingAuthenticityBitmap(bitmap, target)
        } else {
            analyzeProductImage(bitmap)
        }
    }

    private suspend fun consumeDailyAiQuota(): Boolean {
        return quotaStore.tryConsumeAiCall(
            limit = _appConfig.value.dailyFreeAiLimit,
            isUnlimited = _isAdminUser.value
        )
    }

    private fun quotaExceededProductError(): ProductUiState.Error {
        val limit = _appConfig.value.dailyFreeAiLimit
        return ProductUiState.Error(
            messageBn = "আজকের ফ্রি AI ছবি/তথ্য যাচাই লিমিট ($limit/$limit) শেষ হয়েছে। বারকোড স্ক্যান বা সেভ করা পণ্য দেখা সম্পূর্ণ ফ্রি ও আনলিমিটেড!",
            messageEn = "Daily free AI vision limit ($limit/$limit) reached. Standard barcode lookups remain free and unlimited!"
        )
    }

    private fun loadExtrasForProduct(product: ProductInfo) {
        viewModelScope.launch {
            _verifiedBrand.value = repository.findVerifiedBrand(product)
            if (!product.isUnidentified) {
                val (sponsored, cachedOrganic) = repository.fetchAlternativesWithCacheAndSponsored(
                    product = product,
                    sponsoredEnabled = _appConfig.value.sponsoredAdsEnabled,
                    canCallFreshAi = { false }
                )
                _sponsoredAlternatives.value = sponsored
                if (cachedOrganic.isNotEmpty()) {
                    _alternatives.value = cachedOrganic
                }
            }
        }
    }

    fun lookupProduct(barcode: String, forceRefresh: Boolean = false) {
        val clean = barcode.trim()
        if (clean.isBlank()) return

        _uiState.value = ProductUiState.Loading(clean)
        _isCameraScannerActive.value = false
        _authenticityCaptureTarget.value = null
        resetPerProductExtras()

        viewModelScope.launch {
            try {
                val product = repository.getProductDetails(clean, forceRefresh)
                _uiState.value = ProductUiState.Success(product)
                loadExtrasForProduct(product)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ProductUiState.Error(
                    messageBn = "পণ্যের তথ্য লোড করতে সমস্যা হয়েছে: ${e.localizedMessage ?: "অজ্ঞাত ত্রুটি"}",
                    messageEn = "Failed to load product info: ${e.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    fun analyzeProductImage(bitmap: Bitmap, hintBarcode: String? = null) {
        _uiState.value = ProductUiState.Loading(hintBarcode ?: "AI Vision")
        _isCameraScannerActive.value = false
        _authenticityCaptureTarget.value = null
        resetPerProductExtras()

        viewModelScope.launch {
            try {
                if (!consumeDailyAiQuota()) {
                    _uiState.value = quotaExceededProductError()
                    return@launch
                }
                val product = repository.analyzeProductFromImage(bitmap, hintBarcode)
                _uiState.value = ProductUiState.Success(product)
                loadExtrasForProduct(product)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ProductUiState.Error(
                    messageBn = "ছবি থেকে পণ্য শনাক্ত করা যায়নি: ${e.localizedMessage ?: "অজ্ঞাত ত্রুটি"}",
                    messageEn = "Could not identify product from photo: ${e.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    fun analyzeImageFromUri(context: Context, uri: Uri, hintBarcode: String? = null) {
        _uiState.value = ProductUiState.Loading(hintBarcode ?: "AI Vision")
        _isCameraScannerActive.value = false
        resetPerProductExtras()

        viewModelScope.launch {
            try {
                if (!consumeDailyAiQuota()) {
                    _uiState.value = quotaExceededProductError()
                    return@launch
                }
                val bitmap = withContext(Dispatchers.IO) {
                    decodeBitmapFromUri(context, uri)
                }
                if (bitmap == null) {
                    _uiState.value = ProductUiState.Error(
                        messageBn = "নির্বাচিত ছবিটি লোড করা যায়নি।",
                        messageEn = "Unable to decode the selected image."
                    )
                    return@launch
                }
                val product = repository.analyzeProductFromImage(bitmap, hintBarcode)
                _uiState.value = ProductUiState.Success(product)
                loadExtrasForProduct(product)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ProductUiState.Error(
                    messageBn = "ছবি বিশ্লেষণে সমস্যা হয়েছে: ${e.localizedMessage ?: "অজ্ঞাত ত্রুটি"}",
                    messageEn = "Photo analysis failed: ${e.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    fun identifyByName(barcode: String, productName: String) {
        val cleanName = productName.trim()
        if (cleanName.isBlank()) return

        _uiState.value = ProductUiState.Loading(barcode)
        _isCameraScannerActive.value = false
        resetPerProductExtras()

        viewModelScope.launch {
            try {
                if (!consumeDailyAiQuota()) {
                    _uiState.value = quotaExceededProductError()
                    return@launch
                }
                val product = repository.identifyUnlistedProductByName(barcode, cleanName)
                _uiState.value = ProductUiState.Success(product)
                loadExtrasForProduct(product)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ProductUiState.Error(
                    messageBn = "পণ্যের নাম বিশ্লেষণে সমস্যা হয়েছে: ${e.localizedMessage ?: "অজ্ঞাত ত্রুটি"}",
                    messageEn = "Name analysis failed: ${e.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    fun inspectPackagingAuthenticity(context: Context, uri: Uri, product: ProductInfo) {
        _authenticityState.value = AuthenticityUiState.Analyzing
        viewModelScope.launch {
            try {
                if (!consumeDailyAiQuota()) {
                    val limit = _appConfig.value.dailyFreeAiLimit
                    _authenticityState.value = AuthenticityUiState.Error(
                        messageBn = "আজকের ফ্রি AI যাচাই লিমিট ($limit/$limit) পূর্ণ হয়েছে। আগামীকাল আবার চেষ্টা করুন।",
                        messageEn = "Daily free AI check limit ($limit/$limit) reached. Try again tomorrow."
                    )
                    return@launch
                }
                val bitmap = withContext(Dispatchers.IO) { decodeBitmapFromUri(context, uri) }
                if (bitmap == null) {
                    _authenticityState.value = AuthenticityUiState.Error(
                        messageBn = "প্যাকেটের ছবিটি লোড করা যায়নি।",
                        messageEn = "Could not load packaging image."
                    )
                    return@launch
                }
                val result = repository.verifyPackagingAuthenticity(bitmap, product)
                _authenticityState.value = AuthenticityUiState.Result(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _authenticityState.value = AuthenticityUiState.Error(
                    messageBn = "নকল-আসল যাচাই ব্যর্থ হয়েছে: ${e.localizedMessage ?: "অজ্ঞাত ত্রুটি"}",
                    messageEn = "Authenticity inspection failed: ${e.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    fun inspectPackagingAuthenticityBitmap(bitmap: Bitmap, product: ProductInfo) {
        _authenticityState.value = AuthenticityUiState.Analyzing
        viewModelScope.launch {
            try {
                if (!consumeDailyAiQuota()) {
                    val limit = _appConfig.value.dailyFreeAiLimit
                    _authenticityState.value = AuthenticityUiState.Error(
                        messageBn = "আজকের ফ্রি AI যাচাই লিমিট ($limit/$limit) পূর্ণ হয়েছে। আগামীকাল আবার চেষ্টা করুন।",
                        messageEn = "Daily free AI check limit ($limit/$limit) reached. Try again tomorrow."
                    )
                    return@launch
                }
                val result = repository.verifyPackagingAuthenticity(bitmap, product)
                _authenticityState.value = AuthenticityUiState.Result(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _authenticityState.value = AuthenticityUiState.Error(
                    messageBn = "নকল-আসল যাচাই ব্যর্থ হয়েছে: ${e.localizedMessage ?: "অজ্ঞাত ত্রুটি"}",
                    messageEn = "Authenticity inspection failed: ${e.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    fun loadAlternatives(product: ProductInfo) {
        if (_isLoadingAlternatives.value) return
        _isLoadingAlternatives.value = true
        viewModelScope.launch {
            try {
                val (sponsored, organic) = repository.fetchAlternativesWithCacheAndSponsored(
                    product = product,
                    sponsoredEnabled = _appConfig.value.sponsoredAdsEnabled,
                    canCallFreshAi = { consumeDailyAiQuota() }
                )
                _sponsoredAlternatives.value = sponsored
                _alternatives.value = organic
            } finally {
                _isLoadingAlternatives.value = false
            }
        }
    }

    fun onSponsoredClicked(campaignId: String) {
        viewModelScope.launch {
            repository.recordSponsoredClick(campaignId)
        }
    }

    fun submitProductReport(product: ProductInfo, reason: ReportReason, details: String) {
        if (_isSubmittingReport.value) return
        _isSubmittingReport.value = true
        viewModelScope.launch {
            try {
                val result = repository.submitReport(
                    barcode = product.barcode,
                    productName = product.name,
                    reason = reason,
                    details = details,
                    reporterEmail = Firebase.auth.currentUser?.email
                )
                _reportResultMessage.value = if (result.isSuccess) {
                    "রিপোর্ট সফলভাবে জমা হয়েছে! এডমিন এটি যাচাই করবেন।" to "Report submitted! Our team will review it shortly."
                } else {
                    "রিপোর্ট জমা দেওয়া যায়নি। পরে আবার চেষ্টা করুন।" to "Failed to submit report. Please try again."
                }
            } finally {
                _isSubmittingReport.value = false
            }
        }
    }

    fun clearReportMessage() {
        _reportResultMessage.value = null
    }

    private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun toggleBookmark(product: ProductInfo) {
        viewModelScope.launch {
            val newStatus = !product.isBookmarked
            repository.toggleBookmark(product, newStatus)
            val current = _uiState.value
            if (current is ProductUiState.Success && current.product.barcode == product.barcode) {
                _uiState.value = ProductUiState.Success(current.product.copy(isBookmarked = newStatus))
            }
        }
    }

    fun deleteFromHistory(barcode: String) {
        viewModelScope.launch {
            repository.deleteProduct(barcode)
            val current = _uiState.value
            if (current is ProductUiState.Success && current.product.barcode == barcode) {
                _uiState.value = ProductUiState.Idle
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun clearCurrentProduct() {
        _uiState.value = ProductUiState.Idle
        resetPerProductExtras()
    }

    fun selectProduct(product: ProductInfo) {
        _isCameraScannerActive.value = false
        resetPerProductExtras()
        if (product.corporateDetails.isBlank() && product.aiThinkingAnalysis.isBlank()) {
            lookupProduct(product.barcode, forceRefresh = false)
        } else {
            _uiState.value = ProductUiState.Success(product)
            loadExtrasForProduct(product)
        }
    }

    private fun resetPerProductExtras() {
        _authenticityState.value = AuthenticityUiState.Idle
        _alternatives.value = emptyList()
        _sponsoredAlternatives.value = emptyList()
        _verifiedBrand.value = null
        _isLoadingAlternatives.value = false
    }
}
