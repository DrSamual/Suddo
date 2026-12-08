package com.example.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.admin.model.AppConfig
import com.example.admin.model.CatalogProduct
import com.example.admin.model.ProductReportItem
import com.example.admin.model.ReportStatus
import com.example.admin.model.SponsoredCampaign
import com.example.admin.model.VerifiedBrand
import com.example.admin.theme.AdminEmerald
import com.example.admin.theme.AdminGold
import com.example.admin.theme.AdminGreen
import com.example.admin.theme.AdminRed

private enum class AdminTab(val label: String, val icon: ImageVector) {
    OVERVIEW("কনফিগ", Icons.Rounded.Dashboard),
    SPONSORED("প্রমোশন", Icons.Rounded.Campaign),
    BRANDS("ভেরিফায়েড", Icons.Rounded.Verified),
    MODERATION("রিপোর্ট ও পণ্য", Icons.Rounded.Flag)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: AdminViewModel,
    onSignOut: () -> Unit
) {
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val campaigns by viewModel.campaigns.collectAsStateWithLifecycle()
    val verifiedBrands by viewModel.verifiedBrands.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val catalogProducts by viewModel.catalogProducts.collectAsStateWithLifecycle()
    val admins by viewModel.admins.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AdminTab.OVERVIEW) }
    var editingCampaign by remember { mutableStateOf<Pair<Boolean, SponsoredCampaign?>>(false to null) }
    var editingBrand by remember { mutableStateOf<Pair<Boolean, VerifiedBrand?>>(false to null) }
    var moderatingReport by remember { mutableStateOf<ProductReportItem?>(null) }
    var editingProduct by remember { mutableStateOf<CatalogProduct?>(null) }
    var showAddAdminDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = AdminEmerald
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("শুদ্ধ Admin", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = viewModel.currentEmail.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onSignOut, modifier = Modifier.testTag("admin_sign_out")) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                AdminTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        },
        floatingActionButton = {
            when (currentTab) {
                AdminTab.SPONSORED -> FloatingActionButton(
                    onClick = { editingCampaign = true to null },
                    containerColor = AdminEmerald,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("fab_add_campaign")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Campaign")
                }
                AdminTab.BRANDS -> FloatingActionButton(
                    onClick = { editingBrand = true to null },
                    containerColor = AdminEmerald,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("fab_add_brand")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Brand")
                }
                else -> Unit
            }
        }
    ) { padding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                when (currentTab) {
                    AdminTab.OVERVIEW -> OverviewAndConfigTab(
                        config = appConfig,
                        campaignCount = campaigns.count { it.active },
                        totalImpressions = campaigns.sumOf { it.impressions },
                        totalClicks = campaigns.sumOf { it.clicks },
                        brandCount = verifiedBrands.count { it.active },
                        openReportsCount = reports.count { it.status == ReportStatus.OPEN },
                        productCount = catalogProducts.size,
                        admins = admins,
                        onSaveConfig = { viewModel.saveConfig(it) },
                        onOpenAddAdmin = { showAddAdminDialog = true },
                        onRemoveAdmin = { viewModel.removeAdmin(it) }
                    )

                    AdminTab.SPONSORED -> SponsoredTab(
                        campaigns = campaigns,
                        onToggle = { viewModel.toggleCampaignActive(it) },
                        onEdit = { editingCampaign = true to it },
                        onDelete = { viewModel.deleteCampaign(it.id) }
                    )

                    AdminTab.BRANDS -> VerifiedBrandsTab(
                        brands = verifiedBrands,
                        onToggle = { viewModel.toggleBrandActive(it) },
                        onEdit = { editingBrand = true to it },
                        onDelete = { viewModel.deleteVerifiedBrand(it.id) }
                    )

                    AdminTab.MODERATION -> ModerationTab(
                        reports = reports,
                        products = catalogProducts,
                        onReviewReport = { moderatingReport = it },
                        onDeleteReport = { viewModel.deleteReport(it.id) },
                        onEditProduct = { editingProduct = it },
                        onDeleteProduct = { viewModel.deleteProduct(it.id) }
                    )
                }
            }
        }
    }

    if (editingCampaign.first) {
        CampaignEditorDialog(
            initial = editingCampaign.second,
            onSave = { viewModel.saveCampaign(it) },
            onDismiss = { editingCampaign = false to null }
        )
    }

    if (editingBrand.first) {
        VerifiedBrandEditorDialog(
            initial = editingBrand.second,
            onSave = { viewModel.saveVerifiedBrand(it) },
            onDismiss = { editingBrand = false to null }
        )
    }

    moderatingReport?.let { rep ->
        ReportModerationDialog(
            report = rep,
            onUpdate = { st, note -> viewModel.updateReport(rep.id, st, note) },
            onDismiss = { moderatingReport = null }
        )
    }

    editingProduct?.let { prod ->
        ProductEditorDialog(
            product = prod,
            onSave = { viewModel.updateProduct(it) },
            onDismiss = { editingProduct = null }
        )
    }

    if (showAddAdminDialog) {
        AddAdminDialog(
            onAdd = { uid, email, name -> viewModel.addAdmin(uid, email, name) },
            onDismiss = { showAddAdminDialog = false }
        )
    }
}

@Composable
private fun OverviewAndConfigTab(
    config: AppConfig,
    campaignCount: Int,
    totalImpressions: Int,
    totalClicks: Int,
    brandCount: Int,
    openReportsCount: Int,
    productCount: Int,
    admins: List<com.example.admin.model.AdminOperator>,
    onSaveConfig: (AppConfig) -> Unit,
    onOpenAddAdmin: () -> Unit,
    onRemoveAdmin: (String) -> Unit
) {
    var limitInput by remember(config) { mutableStateOf(config.dailyFreeAiLimit.toString()) }
    var adsEnabled by remember(config) { mutableStateOf(config.sponsoredAdsEnabled) }
    var announcementBn by remember(config) { mutableStateOf(config.announcementBn) }
    var announcementEn by remember(config) { mutableStateOf(config.announcementEn) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("সক্রিয় প্রমোশন", "$campaignCount", "দেখা: $totalImpressions • ক্লিক: $totalClicks", AdminGold, Modifier.weight(1f))
                KpiCard("ভেরিফায়েড ব্র্যান্ড", "$brandCount", "পণ্য: $productCount", AdminGreen, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("নতুন রিপোর্ট", "$openReportsCount", "দ্রুত যাচাই প্রয়োজন", if (openReportsCount > 0) AdminRed else AdminEmerald, Modifier.weight(1f))
                KpiCard("ফ্রি AI কোটা", "${config.dailyFreeAiLimit}/দিন", if (config.sponsoredAdsEnabled) "বিজ্ঞাপন চালু" else "বিজ্ঞাপন বন্ধ", AdminEmerald, Modifier.weight(1f))
            }
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                    Text("অ্যাপ কনফিগারেশন ও খরচ নিয়ন্ত্রণ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = limitInput,
                        onValueChange = { limitInput = it.filter { c -> c.isDigit() } },
                        label = { Text("দৈনিক ফ্রি AI ছবি/যাচাই লিমিট (1-100)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ইউজার অ্যাপে স্পন্সরড সাজেশন চালু রাখুন", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = adsEnabled, onCheckedChange = { adsEnabled = it })
                    }
                    OutlinedTextField(
                        value = announcementBn,
                        onValueChange = { announcementBn = it },
                        label = { Text("হোম স্ক্রিন নোটিশ (বাংলা — খালি রাখলে দেখাবে না)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = announcementEn,
                        onValueChange = { announcementEn = it },
                        label = { Text("Home Banner Notice (English)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveConfig(
                                AppConfig(
                                    dailyFreeAiLimit = (limitInput.toIntOrNull() ?: 5).coerceIn(1, 100),
                                    sponsoredAdsEnabled = adsEnabled,
                                    announcementBn = announcementBn.trim(),
                                    announcementEn = announcementEn.trim()
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("কনফিগারেশন সেভ করুন")
                    }
                }
            }
        }

        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("এডমিন অপারেটর (${admins.size + 1})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton(onClick = onOpenAddAdmin) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("যোগ করুন")
                        }
                    }
                    Text("প্রধান মালিক: abdullahgalib0@gmail.com (Bootstrap Owner)", style = MaterialTheme.typography.bodySmall, color = AdminGreen)
                    admins.forEach { admin ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(admin.name, style = MaterialTheme.typography.labelLarge)
                                    Text("${admin.email} • ${admin.uid}", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { onRemoveAdmin(admin.uid) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = AdminRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, subtitle: String, tint: Color, modifier: Modifier = Modifier) {
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = tint, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SponsoredTab(
    campaigns: List<SponsoredCampaign>,
    onToggle: (SponsoredCampaign) -> Unit,
    onEdit: (SponsoredCampaign) -> Unit,
    onDelete: (SponsoredCampaign) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (campaigns.isEmpty()) {
            item { EmptyStateText("কোনো স্পন্সরড ক্যাম্পেইন নেই। '+' বাটনে ট্যাপ করে নতুন ক্যাম্পেইন যোগ করুন।") }
        }
        items(campaigns, key = { it.id }) { cmp ->
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cmp.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${cmp.brandAndCountry} • Priority ${cmp.priority}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Switch(checked = cmp.active, onCheckedChange = { onToggle(cmp) })
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Keywords: ${cmp.categoryKeywords}", style = MaterialTheme.typography.labelSmall)
                    Text(cmp.reasonBn, style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("👁️ ${cmp.impressions} • 👆 ${cmp.clicks}", style = MaterialTheme.typography.labelMedium, color = AdminGold)
                        Row {
                            IconButton(onClick = { onEdit(cmp) }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                            IconButton(onClick = { onDelete(cmp) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = AdminRed) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerifiedBrandsTab(
    brands: List<VerifiedBrand>,
    onToggle: (VerifiedBrand) -> Unit,
    onEdit: (VerifiedBrand) -> Unit,
    onDelete: (VerifiedBrand) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (brands.isEmpty()) {
            item { EmptyStateText("কোনো ভেরিফায়েড ব্র্যান্ড নেই। '+' দিয়ে ব্র্যান্ড যোগ করুন।") }
        }
        items(brands, key = { it.id }) { brand ->
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("✓ ${brand.brandName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AdminGreen)
                            Text("${brand.motherCompany} (${brand.country})", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = brand.active, onCheckedChange = { onToggle(brand) })
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(brand.verificationTipBn, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = { onEdit(brand) }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                        IconButton(onClick = { onDelete(brand) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = AdminRed) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModerationTab(
    reports: List<ProductReportItem>,
    products: List<CatalogProduct>,
    onReviewReport: (ProductReportItem) -> Unit,
    onDeleteReport: (ProductReportItem) -> Unit,
    onEditProduct: (CatalogProduct) -> Unit,
    onDeleteProduct: (CatalogProduct) -> Unit
) {
    var showCatalog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            FilterChip(
                selected = !showCatalog,
                onClick = { showCatalog = false },
                label = { Text("ইউজার রিপোর্ট (${reports.size})") },
                leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            FilterChip(
                selected = showCatalog,
                onClick = { showCatalog = true },
                label = { Text("পণ্য ডাটাবেস (${products.size})") },
                leadingIcon = { Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }

        if (!showCatalog) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (reports.isEmpty()) item { EmptyStateText("কোনো ইউজার রিপোর্ট পাওয়া যায়নি।") }
                items(reports, key = { it.id }) { rep ->
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(rep.productName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when (rep.status) {
                                        ReportStatus.OPEN -> AdminRed.copy(alpha = 0.14f)
                                        ReportStatus.RESOLVED -> AdminGreen.copy(alpha = 0.14f)
                                        ReportStatus.DISMISSED -> Color.Gray.copy(alpha = 0.2f)
                                    }
                                ) {
                                    Text(
                                        text = rep.status.labelBn,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text("${rep.reason.labelBn} • #${rep.barcode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            if (rep.details.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(rep.details, style = MaterialTheme.typography.bodySmall)
                            }
                            if (!rep.adminNote.isNullOrBlank()) {
                                Text("Admin Note: ${rep.adminNote}", style = MaterialTheme.typography.bodySmall, color = AdminEmerald)
                            }
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = { onReviewReport(rep) }) { Text("স্ট্যাটাস আপডেট") }
                                IconButton(onClick = { onDeleteReport(rep) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = AdminRed) }
                            }
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("নাম, ব্র্যান্ড বা বারকোড খুঁজুন...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            val filtered = remember(products, searchQuery) {
                val q = searchQuery.trim().lowercase()
                if (q.isBlank()) products else products.filter {
                    it.name.lowercase().contains(q) || it.barcode.lowercase().contains(q) || it.brand.lowercase().contains(q)
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (filtered.isEmpty()) item { EmptyStateText("কোনো পণ্য পাওয়া যায়নি।") }
                items(filtered, key = { it.id }) { prod ->
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(prod.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${prod.brand} • ${prod.motherCompany} (${prod.originCountry})", style = MaterialTheme.typography.bodySmall)
                            Text("Barcode: ${prod.barcode} • Score: ${prod.healthScore}/100 • ${prod.halalStatus} • Scans: ${prod.scanCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = { onEditProduct(prod) }) { Text("এডিট") }
                                IconButton(onClick = { onDeleteProduct(prod) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = AdminRed) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStateText(message: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
        )
    }
}
