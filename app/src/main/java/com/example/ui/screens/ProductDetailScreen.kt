package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.PersonalHealthAlertEvaluator
import com.example.data.model.CountryFlagHelper
import com.example.data.model.ProductInfo
import com.example.data.model.ReportReason
import com.example.ui.components.AuthenticityCheckCard
import com.example.ui.components.CompareProductsDialog
import com.example.ui.components.HalalStatusBadge
import com.example.ui.components.HealthProfileDialog
import com.example.ui.components.HealthScoreBadge
import com.example.ui.components.LanguageToggle
import com.example.ui.components.MotherCompanyCard
import com.example.ui.components.NutriScoreMeter
import com.example.ui.components.PersonalAlertsBanner
import com.example.ui.components.SmartAlternativesCard
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TealBright
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.ProductViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailScreen(
    product: ProductInfo,
    viewModel: ProductViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val language by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val healthProfile by viewModel.healthProfile.collectAsStateWithLifecycle()
    val authenticityState by viewModel.authenticityState.collectAsStateWithLifecycle()
    val alternatives by viewModel.alternatives.collectAsStateWithLifecycle()
    val sponsoredAlternatives by viewModel.sponsoredAlternatives.collectAsStateWithLifecycle()
    val verifiedBrand by viewModel.verifiedBrand.collectAsStateWithLifecycle()
    val isLoadingAlternatives by viewModel.isLoadingAlternatives.collectAsStateWithLifecycle()
    val scanHistory by viewModel.scanHistory.collectAsStateWithLifecycle()
    val reportResultMessage by viewModel.reportResultMessage.collectAsStateWithLifecycle()

    val isBn = language == AppLanguage.BANGLA
    var isAiReasoningExpanded by remember { mutableStateOf(true) }
    var showHealthProfileDialog by remember { mutableStateOf(false) }
    var showCompareDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(reportResultMessage, isBn) {
        val msg = reportResultMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(if (isBn) msg.first else msg.second)
        viewModel.clearReportMessage()
    }

    val personalAlerts = remember(product, healthProfile) {
        PersonalHealthAlertEvaluator.evaluate(product, healthProfile)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.analyzeImageFromUri(context, uri, hintBarcode = product.barcode)
        }
    }

    val authPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectPackagingAuthenticity(context, uri, product)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isBn) "পণ্যের পূর্ণাঙ্গ বিশ্লেষণ" else "Product Intelligence",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isBn) "ফিরে যান" else "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { shareProductReport(context, product, isBn) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = if (isBn) "শেয়ার করুন" else "Share Report",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleBookmark(product) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (product.isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (isBn) "সংরক্ষণ করুন" else "Bookmark",
                            tint = if (product.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    LanguageToggle(
                        currentLanguage = language,
                        onToggle = { viewModel.toggleLanguage() },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier
    ) { padding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Product Hero Card
                item {
                    ElevatedCard(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(124.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                if (!product.imageUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = product.imageUrl,
                                        contentDescription = product.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(114.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Fastfood,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(54.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = product.name,
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = product.brand,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            if (verifiedBrand != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = HealthGreen.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = null,
                                            tint = HealthGreen,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (isBn) "অফিসিয়াল ভেরিফায়েড ব্র্যান্ড" else "Verified Official Brand",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = HealthGreen
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            clipboardManager.setText(AnnotatedString(product.barcode))
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    if (isBn) "বারকোড কপি করা হয়েছে" else "Barcode copied"
                                                )
                                            }
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCode2,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = product.barcode,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = if (isBn) "কপি করুন" else "Copy barcode",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }

                                if (!product.quantity.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Inventory2,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = product.quantity,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isBn) {
                                            "তথ্য সূত্র: ${product.dataSource} • স্ক্যান: ${product.scanCount} বার"
                                        } else {
                                            "Source: ${product.dataSource} • Scans: ${product.scanCount}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // 1a. Personal Health & Allergy Alerts Banner
                if (personalAlerts.isNotEmpty()) {
                    item {
                        PersonalAlertsBanner(
                            alerts = personalAlerts,
                            language = language,
                            onEditProfile = { showHealthProfileDialog = true }
                        )
                    }
                }

                // 1b. Unidentified Product -> Quick Photo / Name AI Identification Prompt
                if (product.isUnidentified) {
                    item {
                        var manualName by remember(product.barcode) { mutableStateOf("") }
                        ElevatedCard(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = if (isBn) "বারকোডটি অনলাইন ডাটাবেসে পাওয়া যায়নি" else "Barcode Not Found in Public Databases",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isBn) {
                                        "স্থানীয় পণ্য বা কসমেটিকসের বারকোড পাবলিক ডাটাবেসে না থাকলে নিচে পণ্যের নাম লিখুন অথবা লেবেলের ছবি তুলুন — AI বিশ্লেষণ করে ফায়ারবেসে সেভ করবে।"
                                    } else {
                                        "Local or non-food barcodes may not exist in public food databases. Type the product name below or snap a label photo to identify, score, and save it to Firebase."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = manualName,
                                        onValueChange = { manualName = it },
                                        placeholder = {
                                            Text(
                                                text = if (isBn) "পণ্যের নাম (যেমন: Meril Lip Balm)" else "Product name (e.g. Meril Lip Balm)",
                                                fontSize = 12.sp
                                            )
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    androidx.compose.material3.Button(
                                        onClick = { viewModel.identifyByName(product.barcode, manualName) },
                                        enabled = manualName.isNotBlank(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(52.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    androidx.compose.material3.Button(
                                        onClick = { viewModel.setCameraScannerActive(true) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CameraAlt,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isBn) "ছবি তুলুন" else "Camera", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PhotoLibrary,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isBn) "গ্যালারি" else "Gallery", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Mother Company Lineage Card (with country flag)
                item {
                    MotherCompanyCard(
                        brand = product.brand,
                        motherCompany = product.motherCompany,
                        originCountry = product.originCountry,
                        corporateDetails = product.corporateDetails,
                        language = language
                    )
                }

                // 2b. Authenticity & Counterfeit Verification Card
                item {
                    AuthenticityCheckCard(
                        product = product,
                        authenticityState = authenticityState,
                        language = language,
                        onCameraVerify = { viewModel.openCameraForAuthenticity(product) },
                        onGalleryVerify = {
                            authPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        verifiedBrand = verifiedBrand
                    )
                }

                // 3. Health & Quality Gauge Card
                item {
                    HealthScoreBadge(
                        score = product.healthScore,
                        grade = product.healthGrade,
                        language = language,
                        summary = product.healthSummary
                    )
                }

                // 4. Nutri-Score & Macro Matrix Card
                item {
                    NutriScoreMeter(
                        nutriScore = product.nutriScore,
                        novaGroup = product.novaGroup,
                        sugarGrams = product.sugarGrams,
                        fatGrams = product.fatGrams,
                        sodiumMg = product.sodiumMg,
                        energyKcal = product.energyKcal,
                        language = language
                    )
                }

                // 5. Halal & Additives Card
                item {
                    HalalStatusBadge(
                        status = product.halalStatus,
                        details = product.halalDetails,
                        additives = product.additives,
                        allergens = product.allergens,
                        language = language
                    )
                }

                // 5b. Smart Bangladeshi & Healthy Alternatives
                if (!product.isUnidentified) {
                    item {
                        SmartAlternativesCard(
                            alternatives = alternatives,
                            isLoading = isLoadingAlternatives,
                            language = language,
                            onLoadAlternatives = { viewModel.loadAlternatives(product) },
                            sponsoredAlternatives = sponsoredAlternatives,
                            onSponsoredClick = { viewModel.onSponsoredClicked(it.id) }
                        )
                    }
                }

                // 6. Gemini Deep Thinking Deep Analysis Card
                item {
                    ElevatedCard(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                            MaterialTheme.colorScheme.surface
                                        )
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { isAiReasoningExpanded = !isAiReasoningExpanded }
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(listOf(EmeraldPrimary, TealBright))
                                            )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Psychology,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = if (isBn) "জেমিনাই ডিপ থিংকিং বিশ্লেষণ" else "Gemini High Thinking Insights",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "gemini-4-hydrogen • Vision & Search",
                                                fontFamily = MonoFontFamily,
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                Icon(
                                    imageVector = if (isAiReasoningExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (isBn) "সংকুচিত বা প্রসারিত করুন" else "Toggle details",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            AnimatedVisibility(visible = isAiReasoningExpanded) {
                                Column {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = product.aiThinkingAnalysis.ifBlank {
                                                if (isBn) "বিশ্লেষণ সম্পন্ন হয়েছে।" else "Analysis completed."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            lineHeight = 22.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Compare & Re-analyze Actions
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (scanHistory.any { it.barcode != product.barcode }) {
                            OutlinedButton(
                                onClick = { showCompareDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("compare_products_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CompareArrows,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isBn) "অন্য পণ্যের সাথে তুলনা করুন" else "Compare with Another Product",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { viewModel.lookupProduct(product.barcode, forceRefresh = true) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("reanalyze_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBn) "পুনরায় তথ্য রিফ্রেশ করুন" else "Re-analyze with Gemini AI",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        OutlinedButton(
                            onClick = { showReportDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("report_product_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBn) "ভুল তথ্য বা নকল রিপোর্ট করুন" else "Report Wrong Info or Counterfeit",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.navigationBarsPadding().height(16.dp))
                }
            }
        }
    }

    if (showHealthProfileDialog) {
        HealthProfileDialog(
            currentProfile = healthProfile,
            language = language,
            onSave = { viewModel.updateHealthProfile(it) },
            onDismiss = { showHealthProfileDialog = false }
        )
    }

    if (showCompareDialog) {
        CompareProductsDialog(
            primaryProduct = product,
            availableProducts = scanHistory,
            language = language,
            onDismiss = { showCompareDialog = false }
        )
    }

    if (showReportDialog) {
        var selectedReason by remember { mutableStateOf(ReportReason.WRONG_INFO) }
        var detailsInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = {
                Text(
                    text = if (isBn) "সমস্যা বা নকল রিপোর্ট করুন" else "Report Product Issue",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportReason.entries.forEach { reason ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedReason = reason }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = selectedReason == reason,
                                onClick = { selectedReason = reason }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBn) reason.labelBn else reason.labelEn,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    OutlinedTextField(
                        value = detailsInput,
                        onValueChange = { detailsInput = it },
                        label = {
                            Text(if (isBn) "বিস্তারিত লিখুন (ঐচ্ছিক)" else "Details (optional)")
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitProductReport(product, selectedReason, detailsInput)
                        showReportDialog = false
                    },
                    modifier = Modifier.testTag("submit_report_button")
                ) {
                    Text(if (isBn) "রিপোর্ট পাঠান" else "Submit Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

private fun shareProductReport(context: Context, product: ProductInfo, isBn: Boolean) {
    val flag = CountryFlagHelper.flagForCountry(product.originCountry)
    val report = if (isBn) {
        """
        🌿 শুদ্ধ (Shuddho) — পণ্য যাচাই রিপোর্ট
        
        📦 পণ্য: ${product.name}
        🏷️ ব্র্যান্ড: ${product.brand}
        🏢 মাদার কোম্পানি: ${product.motherCompany} ($flag ${product.originCountry ?: "Unknown"})
        📊 হেলথ স্কোর: ${product.healthScore}/100 (${product.healthGrade.banglaLabel})
        🕌 হালাল স্ট্যাটাস: ${product.halalStatus.banglaLabel}
        🔢 বারকোড: ${product.barcode}
        
        📝 সারসংক্ষেপ: ${product.healthSummary}
        """.trimIndent()
    } else {
        """
        🌿 Shuddho — Product Intelligence Report
        
        📦 Product: ${product.name}
        🏷️ Brand: ${product.brand}
        🏢 Parent Co.: ${product.motherCompany} ($flag ${product.originCountry ?: "Unknown"})
        📊 Health Score: ${product.healthScore}/100 (${product.healthGrade.label})
        🕌 Halal Status: ${product.halalStatus.label}
        🔢 Barcode: ${product.barcode}
        
        📝 Summary: ${product.healthSummary}
        """.trimIndent()
    }

    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, product.name)
        putExtra(Intent.EXTRA_TEXT, report)
    }
    context.startActivity(Intent.createChooser(sendIntent, if (isBn) "রিপোর্ট শেয়ার করুন" else "Share Product Report"))
}
