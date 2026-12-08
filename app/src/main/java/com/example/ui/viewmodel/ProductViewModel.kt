package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiProductAnalyzer
import com.example.data.local.AppDatabase
import com.example.data.model.ProductInfo
import com.example.data.remote.NetworkModule
import com.example.data.repository.ProductRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppLanguage {
    BANGLA, ENGLISH
}

sealed interface ProductUiState {
    data object Idle : ProductUiState
    data class Loading(val barcode: String) : ProductUiState
    data class Success(val product: ProductInfo) : ProductUiState
    data class Error(val messageBn: String, val messageEn: String) : ProductUiState
}

class ProductViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ProductRepository

    init {
        val database = AppDatabase.getInstance(application)
        val api = NetworkModule.openFoodFactsApi
        val ai = AiProductAnalyzer()
        repository = ProductRepository(database.productDao(), api, ai)
    }

    private val _currentLanguage = MutableStateFlow(AppLanguage.BANGLA)
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    private val _uiState = MutableStateFlow<ProductUiState>(ProductUiState.Idle)
    val uiState: StateFlow<ProductUiState> = _uiState.asStateFlow()

    private val _isCameraScannerActive = MutableStateFlow(false)
    val isCameraScannerActive: StateFlow<Boolean> = _isCameraScannerActive.asStateFlow()

    val scanHistory: StateFlow<List<ProductInfo>> = repository.allScannedProducts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val bookmarks: StateFlow<List<ProductInfo>> = repository.bookmarkedProducts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun toggleLanguage() {
        _currentLanguage.value = if (_currentLanguage.value == AppLanguage.BANGLA) {
            AppLanguage.ENGLISH
        } else {
            AppLanguage.BANGLA
        }
    }

    fun setCameraScannerActive(active: Boolean) {
        _isCameraScannerActive.value = active
    }

    fun lookupProduct(barcode: String, forceRefresh: Boolean = false) {
        val clean = barcode.trim()
        if (clean.isBlank()) return

        _uiState.value = ProductUiState.Loading(clean)
        _isCameraScannerActive.value = false

        viewModelScope.launch {
            try {
                val product = repository.getProductDetails(clean, forceRefresh)
                _uiState.value = ProductUiState.Success(product)
            } catch (e: Exception) {
                _uiState.value = ProductUiState.Error(
                    messageBn = "পণ্যের তথ্য লোড করতে সমস্যা হয়েছে: ${e.localizedMessage ?: "অজ্ঞাত ত্রুটি"}",
                    messageEn = "Failed to load product info: ${e.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    fun toggleBookmark(product: ProductInfo) {
        viewModelScope.launch {
            val newStatus = !product.isBookmarked
            repository.toggleBookmark(product.barcode, newStatus)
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
    }

    fun selectProduct(product: ProductInfo) {
        _uiState.value = ProductUiState.Success(product)
        _isCameraScannerActive.value = false
    }
}
