package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.AiProductAnalyzer
import com.example.data.ai.configureAppCheck
import com.example.data.local.AppDatabase
import com.example.data.local.DailyAiQuotaStore
import com.example.data.local.UserHealthProfileStore
import com.example.data.remote.FirestoreProductDataSource
import com.example.data.remote.NetworkModule
import com.example.data.repository.ProductRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.scanner.CameraScannerView
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.theme.ShuddhoTheme
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.ProductUiState
import com.example.ui.viewmodel.ProductViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            ShuddhoTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (FirebaseApp.getApps(this).isNotEmpty()) {
                        ShuddhoRoot()
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize().padding(24.dp)
                        ) {
                            Text(
                                text = "Firebase কনফিগারেশন পাওয়া যায়নি। অনুগ্রহ করে app/google-services.json যাচাই করে আবার বিল্ড করুন।",
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShuddhoRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var authLanguage by remember { mutableStateOf(AppLanguage.BANGLA) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            language = authLanguage,
            onToggleLanguage = {
                authLanguage = if (authLanguage == AppLanguage.BANGLA) AppLanguage.ENGLISH else AppLanguage.BANGLA
            },
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            AuthenticatedShuddhoApp(
                currentUserId = user.uid,
                userEmail = user.email,
                userDisplayName = user.displayName
            )
        }
    }
}

@Composable
private fun AuthenticatedShuddhoApp(
    currentUserId: String,
    userEmail: String?,
    userDisplayName: String?
) {
    val context = LocalContext.current.applicationContext
    val viewModel: ProductViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val database = AppDatabase.getInstance(context)
                val firestoreDb = FirebaseFirestore.getInstance(
                    context.getString(R.string.firestore_database_id)
                )
                val firestoreDataSource = FirestoreProductDataSource(firestoreDb)
                val repository = ProductRepository(
                    productDao = database.productDao(),
                    openFoodFactsApi = NetworkModule.openFoodFactsApi,
                    upcItemDbApi = NetworkModule.upcItemDbApi,
                    wikipediaApi = NetworkModule.wikipediaSearchApi,
                    firestoreDataSource = firestoreDataSource,
                    aiAnalyzer = AiProductAnalyzer(),
                    currentUserId = currentUserId
                )
                val healthProfileStore = UserHealthProfileStore(context)
                val quotaStore = DailyAiQuotaStore(context)
                ProductViewModel(
                    repository = repository,
                    healthProfileStore = healthProfileStore,
                    quotaStore = quotaStore,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isCameraScannerActive by viewModel.isCameraScannerActive.collectAsStateWithLifecycle()
    val authenticityCaptureTarget by viewModel.authenticityCaptureTarget.collectAsStateWithLifecycle()
    val currentLanguage by viewModel.currentLanguage.collectAsStateWithLifecycle()

    when {
        isCameraScannerActive -> {
            CameraScannerView(
                language = currentLanguage,
                isAuthenticityMode = authenticityCaptureTarget != null,
                onBarcodeDetected = { barcode ->
                    viewModel.lookupProduct(barcode)
                },
                onPhotoCaptured = { bitmap ->
                    viewModel.handleCameraPhotoCaptured(bitmap)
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
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                onNavigateToDetail = { product ->
                    viewModel.selectProduct(product)
                }
            )
        }
    }
}
