package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.CorporateFare
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppConfig
import com.example.data.model.HalalStatus
import com.example.data.model.HealthGrade
import com.example.data.model.ProductInfo
import com.example.ui.auth.signOutUser
import com.example.ui.components.CompareProductsDialog
import com.example.ui.components.HealthProfileDialog
import com.example.ui.components.LanguageToggle
import com.example.ui.components.ProductCard
import com.example.ui.theme.CorporateBlue
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.TealBright
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.HistoryState
import com.example.ui.viewmodel.ProductUiState
import com.example.ui.viewmodel.ProductViewModel

private enum class HomeDestination(
    val titleBn: String,
    val titleEn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    SCAN("স্ক্যান", "Scan", Icons.Rounded.QrCodeScanner, Icons.Outlined.QrCodeScanner),
    HISTORY("ইতিহাস", "History", Icons.Rounded.History, Icons.Outlined.History),
    SAVED("সংরক্ষিত", "Saved", Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks)
}

private enum class ListFilter(val labelBn: String, val labelEn: String) {
    ALL("সব", "All"),
    HEALTHY("স্বাস্থ্যকর", "Healthy"),
    HALAL("হালাল", "Halal"),
    CAUTION("সতর্কতা", "Caution")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ProductViewModel,
    userDisplayName: String? = null,
    userEmail: String? = null,
    onNavigateToDetail: (ProductInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val language by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val scanHistory by viewModel.scanHistory.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val healthProfile by viewModel.healthProfile.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val quotaUsedToday by viewModel.quotaUsedToday.collectAsStateWithLifecycle()
    val isAdminUser by viewModel.isAdminUser.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val isBn = language == AppLanguage.BANGLA
    var barcodeInput by remember { mutableStateOf("") }
    var currentDestination by remember { mutableStateOf(HomeDestination.SCAN) }
    var activeFilter by remember { mutableStateOf(ListFilter.ALL) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showHealthProfileDialog by remember { mutableStateOf(false) }
    var showCompareDialog by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.analyzeImageFromUri(context, uri)
        }
    }

    if (uiState is ProductUiState.Success) {
        onNavigateToDetail((uiState as ProductUiState.Success).product)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HomeDestination.entries.forEach { dest ->
                        val selected = currentDestination == dest
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentDestination = dest },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = if (isBn) dest.titleBn else dest.titleEn
                                )
                            },
                            label = {
                                Text(
                                    text = if (isBn) dest.titleBn else dest.titleEn,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(EmeraldPrimary, TealBright)
                                            )
                                        )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (isBn) "শুদ্ধ" else "Shuddho",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isBn) "স্মার্ট পণ্য ও খাদ্য যাচাই" else "Product & Food Intelligence",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showHealthProfileDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_health_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HealthAndSafety,
                                    contentDescription = if (isBn) "স্বাস্থ্য প্রোফাইল" else "Health Profile",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (scanHistory.size >= 2) {
                                IconButton(
                                    onClick = { showCompareDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("home_compare_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CompareArrows,
                                        contentDescription = if (isBn) "পণ্যের তুলনা" else "Compare Products",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            LanguageToggle(
                                currentLanguage = language,
                                onToggle = { viewModel.toggleLanguage() }
                            )
                            Box {
                                IconButton(
                                    onClick = { showAccountMenu = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("account_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountCircle,
                                        contentDescription = if (isBn) "অ্যাকাউন্ট" else "Account",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                DropdownMenu(
                                    expanded = showAccountMenu,
                                    onDismissRequest = { showAccountMenu = false }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.CloudDone,
                                                contentDescription = null,
                                                tint = HealthGreen,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = userDisplayName?.takeIf { it.isNotBlank() }
                                                    ?: if (isBn) "ফায়ারবেস সিঙ্ক চালু" else "Cloud Sync Active",
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (!userEmail.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = userEmail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (isBn) "সাইন-আউট করুন" else "Sign out")
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showAccountMenu = false
                                            signOutUser(credentialManager, scope)
                                        },
                                        modifier = Modifier.testTag("sign_out_menu_item")
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            HomeDestination.entries.forEach { dest ->
                                val selected = currentDestination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentDestination = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = if (isBn) dest.titleBn else dest.titleEn
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (isBn) dest.titleBn else dest.titleEn,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) { padding ->
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    AnimatedContent(
                        targetState = currentDestination,
                        label = "destinationTransition",
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                    ) { destination ->
                        when (destination) {
                            HomeDestination.SCAN -> ScanDashboardContent(
                                isBn = isBn,
                                language = language,
                                barcodeInput = barcodeInput,
                                onBarcodeInputChange = { barcodeInput = it },
                                onOpenCamera = { viewModel.setCameraScannerActive(true) },
                                onPickPhoto = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onSearch = { code ->
                                    focusManager.clearFocus()
                                    viewModel.lookupProduct(code)
                                },
                                recentScans = scanHistory.take(3),
                                onSelectProduct = { viewModel.selectProduct(it) },
                                onToggleBookmark = { viewModel.toggleBookmark(it) },
                                onViewAllHistory = { currentDestination = HomeDestination.HISTORY },
                                appConfig = appConfig,
                                quotaUsedToday = quotaUsedToday,
                                isAdminUser = isAdminUser
                            )

                            HomeDestination.HISTORY -> ProductCollectionList(
                                isBn = isBn,
                                language = language,
                                isHistoryTab = true,
                                products = scanHistory,
                                activeFilter = activeFilter,
                                onFilterChange = { activeFilter = it },
                                onSelectProduct = { viewModel.selectProduct(it) },
                                onToggleBookmark = { viewModel.toggleBookmark(it) },
                                onClearHistory = { viewModel.clearHistory() },
                                onScanNow = { viewModel.setCameraScannerActive(true) }
                            )

                            HomeDestination.SAVED -> ProductCollectionList(
                                isBn = isBn,
                                language = language,
                                isHistoryTab = false,
                                products = bookmarks,
                                activeFilter = activeFilter,
                                onFilterChange = { activeFilter = it },
                                onSelectProduct = { viewModel.selectProduct(it) },
                                onToggleBookmark = { viewModel.toggleBookmark(it) },
                                onClearHistory = {},
                                onScanNow = { viewModel.setCameraScannerActive(true) }
                            )
                        }
                    }
                    if (historyState is HistoryState.Error) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(12.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = (historyState as HistoryState.Error).message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Premium AI Loading Dialog
    if (uiState is ProductUiState.Loading) {
        val loadingBarcode = (uiState as ProductUiState.Loading).barcode
        Dialog(onDismissRequest = {}) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.5.dp,
                            modifier = Modifier.size(60.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = if (isBn) "ফায়ারবেস, অনলাইন ও AI বিশ্লেষণ চলছে..." else "Searching Cloud, Web & AI...",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isBn) "ডাটাবেস, অনলাইন সোর্স, মাদার কোম্পানি ও স্বাস্থ্য স্কোর যাচাই হচ্ছে (#$loadingBarcode)" else "Checking Firestore catalog, online sources, parent co. & health score (#$loadingBarcode)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    // Error Dialog
    if (uiState is ProductUiState.Error) {
        val error = uiState as ProductUiState.Error
        Dialog(onDismissRequest = { viewModel.clearCurrentProduct() }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = if (isBn) "অনুসন্ধান ব্যর্থ হয়েছে" else "Lookup Failed",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isBn) error.messageBn else error.messageEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = { viewModel.clearCurrentProduct() },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (isBn) "ঠিক আছে" else "Dismiss")
                    }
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

    if (showCompareDialog && scanHistory.size >= 2) {
        CompareProductsDialog(
            primaryProduct = scanHistory.first(),
            availableProducts = scanHistory,
            language = language,
            onDismiss = { showCompareDialog = false }
        )
    }
}

@Composable
private fun ScanDashboardContent(
    isBn: Boolean,
    language: AppLanguage,
    barcodeInput: String,
    onBarcodeInputChange: (String) -> Unit,
    onOpenCamera: () -> Unit,
    onPickPhoto: () -> Unit,
    onSearch: (String) -> Unit,
    recentScans: List<ProductInfo>,
    onSelectProduct: (ProductInfo) -> Unit,
    onToggleBookmark: (ProductInfo) -> Unit,
    onViewAllHistory: () -> Unit,
    appConfig: AppConfig,
    quotaUsedToday: Int,
    isAdminUser: Boolean
) {
    val announcement = if (isBn) {
        appConfig.announcementBn.ifBlank { appConfig.announcementEn }
    } else {
        appConfig.announcementEn.ifBlank { appConfig.announcementBn }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (announcement.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_announcement_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = announcement,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // 1. Editorial Hero Card with Custom Art Banner
        item {
            ElevatedCard(
                shape = RoundedCornerShape(26.dp),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_scanner_1796724615654),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                    )

                    // Rich Editorial Gradient Overlay
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        EmeraldDark.copy(alpha = 0.72f),
                                        EmeraldDark.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )

                    Column(modifier = Modifier.padding(22.dp)) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = TealBright.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, TealBright.copy(alpha = 0.4f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = TealBright,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isBn) "গ্লোবাল ও বাংলাদেশি পণ্য যাচাই" else "Global & BD Product Intelligence",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontSize = 11.sp,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = if (isBn) "যেকোনো খাবার বা পণ্যের\nআসল সত্য জানুন" else "Uncover the Truth Behind\nEvery Product",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = if (isBn) "বারকোড বা কিউআর কোড স্ক্যান করে জানুন মাদার কোম্পানি, হেলথ স্কোর এবং হালাল স্ট্যাটাস।" else "Scan any barcode or QR code to verify parent company, nutrition grade, and Halal safety.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = onOpenCamera,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TealBright,
                                contentColor = EmeraldDark
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("open_camera_scanner_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) "ক্যামেরা দিয়ে স্ক্যান করুন" else "Scan Barcode / Photo",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        androidx.compose.material3.OutlinedButton(
                            onClick = onPickPhoto,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pick_photo_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBn) "গ্যালারি থেকে ছবি দিয়ে পণ্য চিনুন" else "Identify from Gallery Photo",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_ai_quota_pill")
                        ) {
                            Text(
                                text = when {
                                    isAdminUser -> if (isBn) {
                                        "👑 এডমিন মোড: আনলিমিটেড ফ্রি AI ভিশন ও যাচাই"
                                    } else {
                                        "👑 Admin Mode: Unlimited AI Vision"
                                    }
                                    else -> if (isBn) {
                                        "✨ আজকের ফ্রি AI ছবি/যাচাই ব্যবহার: $quotaUsedToday/${appConfig.dailyFreeAiLimit} (বারকোড আনলিমিটেড)"
                                    } else {
                                        "✨ Daily Free AI Photo Quota: $quotaUsedToday/${appConfig.dailyFreeAiLimit} (Barcodes Unlimited)"
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Three Key Pillars Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PillarTile(
                    icon = Icons.Rounded.CorporateFare,
                    title = if (isBn) "মাদার কোম্পানি" else "Parent Co.",
                    tint = CorporateBlue,
                    modifier = Modifier.weight(1f)
                )
                PillarTile(
                    icon = Icons.Rounded.MonitorHeart,
                    title = if (isBn) "হেলথ স্কোর" else "Health Grade",
                    tint = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                PillarTile(
                    icon = Icons.Rounded.VerifiedUser,
                    title = if (isBn) "হালাল যাচাই" else "Halal Check",
                    tint = HealthGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Manual Barcode Search & Presets Card
        item {
            ElevatedCard(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isBn) "কোড বা পণ্যের নাম্বার দিয়ে খুঁজুন" else "Lookup by Barcode Number",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = barcodeInput,
                        onValueChange = onBarcodeInputChange,
                        placeholder = {
                            Text(
                                text = if (isBn) "নাম্বার লিখুন (যেমন: 7622210449283)" else "Enter code (e.g. 7622210449283)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (barcodeInput.isNotBlank()) {
                                IconButton(
                                    onClick = { onBarcodeInputChange("") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (barcodeInput.isNotBlank()) onSearch(barcodeInput)
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("barcode_input_field")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { if (barcodeInput.isNotBlank()) onSearch(barcodeInput) },
                        enabled = barcodeInput.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("manual_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isBn) "তথ্য অনুসন্ধান করুন" else "Analyze Product",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = if (isBn) "জনপ্রিয় পণ্য (এক ট্যাপে দেখুন):" else "Quick Test Presets:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val presets = listOf(
                            "KitKat" to "7622210449283",
                            "Coca-Cola" to "5449000000996",
                            "Pran Mango" to "8941100511019",
                            "Nutella" to "3017620422003",
                            "Radhuni" to "8941103000015",
                            "Maggi" to "8901058852309"
                        )
                        presets.forEach { (label, code) ->
                            SuggestionChip(
                                onClick = {
                                    onBarcodeInputChange(code)
                                    onSearch(code)
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                )
                            )
                        }
                    }
                }
            }
        }

        // 4. Recent Scans Preview
        if (recentScans.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isBn) "সাম্প্রতিক স্ক্যান" else "Recent Scans",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onViewAllHistory) {
                        Text(if (isBn) "সব দেখুন" else "See All")
                    }
                }
            }

            items(recentScans, key = { it.barcode }) { product ->
                ProductCard(
                    product = product,
                    language = language,
                    onClick = { onSelectProduct(product) },
                    onToggleBookmark = { onToggleBookmark(product) }
                )
            }
        }
    }
}

@Composable
private fun PillarTile(
    icon: ImageVector,
    title: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.12f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProductCollectionList(
    isBn: Boolean,
    language: AppLanguage,
    isHistoryTab: Boolean,
    products: List<ProductInfo>,
    activeFilter: ListFilter,
    onFilterChange: (ListFilter) -> Unit,
    onSelectProduct: (ProductInfo) -> Unit,
    onToggleBookmark: (ProductInfo) -> Unit,
    onClearHistory: () -> Unit,
    onScanNow: () -> Unit
) {
    val filtered = remember(products, activeFilter) {
        when (activeFilter) {
            ListFilter.ALL -> products
            ListFilter.HEALTHY -> products.filter {
                it.healthGrade == HealthGrade.EXCELLENT || it.healthGrade == HealthGrade.GOOD
            }
            ListFilter.HALAL -> products.filter { it.halalStatus == HalalStatus.HALAL }
            ListFilter.CAUTION -> products.filter {
                it.healthGrade == HealthGrade.POOR || it.healthGrade == HealthGrade.CRITICAL || it.halalStatus != HalalStatus.HALAL
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isHistoryTab) {
                        if (isBn) "স্ক্যানের ইতিহাস (${products.size})" else "Scan History (${products.size})"
                    } else {
                        if (isBn) "সংরক্ষিত পণ্য (${products.size})" else "Saved Products (${products.size})"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (isHistoryTab && products.isNotEmpty()) {
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isBn) "মুছুন" else "Clear")
                    }
                }
            }
        }

        if (products.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ListFilter.entries.forEach { filter ->
                        val selected = activeFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { onFilterChange(filter) },
                            label = {
                                Text(if (isBn) filter.labelBn else filter.labelEn)
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize)
                                    )
                                }
                            } else null,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                ElevatedCard(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_scan_1796724614925),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(160.dp)
                                .clip(RoundedCornerShape(20.dp))
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (isHistoryTab) {
                                if (isBn) "এখনো কোনো পণ্য স্ক্যান করা হয়নি" else "No Products Scanned Yet"
                            } else {
                                if (isBn) "কোনো সংরক্ষিত পণ্য নেই" else "No Saved Products Yet"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) "ক্যামেরা দিয়ে বারকোড স্ক্যান করুন অথবা হোম স্ক্রিন থেকে কোড লিখে সার্চ করুন।" else "Point your camera at any barcode or search a product code from the Scan tab.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = onScanNow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isBn) "এখনই স্ক্যান করুন" else "Scan a Product")
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.barcode }) { product ->
                ProductCard(
                    product = product,
                    language = language,
                    onClick = { onSelectProduct(product) },
                    onToggleBookmark = { onToggleBookmark(product) }
                )
            }
        }
    }
}
