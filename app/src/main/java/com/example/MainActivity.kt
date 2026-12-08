package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.configureAppCheck
import com.example.ui.scanner.CameraScannerView
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.theme.ShuddhoTheme
import com.example.ui.viewmodel.ProductUiState
import com.example.ui.viewmodel.ProductViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            ShuddhoTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ShuddhoApp()
                }
            }
        }
    }
}

@Composable
fun ShuddhoApp(viewModel: ProductViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isCameraScannerActive by viewModel.isCameraScannerActive.collectAsStateWithLifecycle()
    val currentLanguage by viewModel.currentLanguage.collectAsStateWithLifecycle()

    when {
        isCameraScannerActive -> {
            CameraScannerView(
                language = currentLanguage,
                onBarcodeDetected = { barcode ->
                    viewModel.lookupProduct(barcode)
                },
                onClose = {
                    viewModel.setCameraScannerActive(false)
                }
            )
        }
        uiState is ProductUiState.Success -> {
            val product = (uiState as ProductUiState.Success).product
            ProductDetailScreen(
                product = product,
                viewModel = viewModel,
                onBack = {
                    viewModel.clearCurrentProduct()
                }
            )
        }
        else -> {
            HomeScreen(
                viewModel = viewModel,
                onNavigateToDetail = { product ->
                    viewModel.selectProduct(product)
                }
            )
        }
    }
}
