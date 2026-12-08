package com.example.admin.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.admin.model.CatalogProduct
import com.example.admin.model.ProductReportItem
import com.example.admin.model.ReportStatus
import com.example.admin.model.SponsoredCampaign
import com.example.admin.model.VerifiedBrand

@Composable
fun CampaignEditorDialog(
    initial: SponsoredCampaign?,
    onSave: (SponsoredCampaign) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var brandAndCountry by remember { mutableStateOf(initial?.brandAndCountry.orEmpty()) }
    var keywords by remember { mutableStateOf(initial?.categoryKeywords ?: "snacks, chips, drinks") }
    var reasonBn by remember { mutableStateOf(initial?.reasonBn.orEmpty()) }
    var reasonEn by remember { mutableStateOf(initial?.reasonEn.orEmpty()) }
    var actionUrl by remember { mutableStateOf(initial?.actionUrl.orEmpty()) }
    var priority by remember { mutableStateOf((initial?.priority ?: 80).toString()) }
    var bangladeshi by remember { mutableStateOf(initial?.bangladeshi ?: true) }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "নতুন স্পন্সরড ক্যাম্পেইন" else "ক্যাম্পেইন এডিট করুন",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("পণ্যের নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = brandAndCountry,
                    onValueChange = { brandAndCountry = it },
                    label = { Text("ব্র্যান্ড ও দেশ * (যেমন: Pran • Bangladesh)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keywords,
                    onValueChange = { keywords = it },
                    label = { Text("টার্গেট কীওয়ার্ড * (বা 'all')") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reasonBn,
                    onValueChange = { reasonBn = it },
                    label = { Text("প্রচার বার্তা (বাংলা) *") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reasonEn,
                    onValueChange = { reasonEn = it },
                    label = { Text("Promo Message (English) *") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = actionUrl,
                    onValueChange = { actionUrl = it },
                    label = { Text("স্টোর / অফার লিংক (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priority,
                    onValueChange = { priority = it.filter { c -> c.isDigit() } },
                    label = { Text("Priority (1-100)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("🇧🇩 বাংলাদেশি পণ্য?", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = bangladeshi, onCheckedChange = { bangladeshi = it })
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ক্যাম্পেইন চালু (Active)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedPriority = (priority.toIntOrNull() ?: 50).coerceIn(1, 100)
                    onSave(
                        (initial ?: SponsoredCampaign()).copy(
                            name = name.trim(),
                            brandAndCountry = brandAndCountry.trim(),
                            categoryKeywords = keywords.trim(),
                            reasonBn = reasonBn.trim(),
                            reasonEn = reasonEn.trim(),
                            actionUrl = actionUrl.trim().takeIf { it.isNotBlank() },
                            priority = parsedPriority,
                            bangladeshi = bangladeshi,
                            active = active
                        )
                    )
                    onDismiss()
                },
                enabled = name.isNotBlank() && brandAndCountry.isNotBlank() && keywords.isNotBlank()
            ) {
                Text("সেভ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
fun VerifiedBrandEditorDialog(
    initial: VerifiedBrand?,
    onSave: (VerifiedBrand) -> Unit,
    onDismiss: () -> Unit
) {
    var brandName by remember { mutableStateOf(initial?.brandName.orEmpty()) }
    var motherCompany by remember { mutableStateOf(initial?.motherCompany.orEmpty()) }
    var country by remember { mutableStateOf(initial?.country ?: "Bangladesh") }
    var tipBn by remember { mutableStateOf(initial?.verificationTipBn.orEmpty()) }
    var tipEn by remember { mutableStateOf(initial?.verificationTipEn.orEmpty()) }
    var officialUrl by remember { mutableStateOf(initial?.officialUrl.orEmpty()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "নতুন ভেরিফায়েড ব্র্যান্ড" else "ব্র্যান্ড তথ্য এডিট",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = brandName,
                    onValueChange = { brandName = it },
                    label = { Text("ব্র্যান্ড নাম * (যেমন: Meril)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = motherCompany,
                    onValueChange = { motherCompany = it },
                    label = { Text("মাদার কোম্পানি * (যেমন: Square Toiletries)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    label = { Text("দেশ *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tipBn,
                    onValueChange = { tipBn = it },
                    label = { Text("আসল চেনার টিপস (বাংলা) *") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tipEn,
                    onValueChange = { tipEn = it },
                    label = { Text("Authenticity Tip (English) *") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = officialUrl,
                    onValueChange = { officialUrl = it },
                    label = { Text("অফিসিয়াল ওয়েবসাইট (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ব্যাজ সক্রিয় (Active)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: VerifiedBrand()).copy(
                            brandName = brandName.trim(),
                            motherCompany = motherCompany.trim(),
                            country = country.trim(),
                            verificationTipBn = tipBn.trim(),
                            verificationTipEn = tipEn.trim(),
                            officialUrl = officialUrl.trim().takeIf { it.isNotBlank() },
                            active = active
                        )
                    )
                    onDismiss()
                },
                enabled = brandName.isNotBlank() && motherCompany.isNotBlank()
            ) {
                Text("সেভ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
fun ReportModerationDialog(
    report: ProductReportItem,
    onUpdate: (ReportStatus, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedStatus by remember { mutableStateOf(report.status) }
    var note by remember { mutableStateOf(report.adminNote.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("রিপোর্ট পর্যালোচনা", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${report.productName} (#${report.barcode})", style = MaterialTheme.typography.labelLarge)
                if (report.details.isNotBlank()) {
                    Text(report.details, style = MaterialTheme.typography.bodySmall)
                }
                ReportStatus.entries.forEach { st ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedStatus = st }
                            .padding(vertical = 2.dp)
                    ) {
                        RadioButton(selected = selectedStatus == st, onClick = { selectedStatus = st })
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(st.labelBn, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("এডমিন নোট") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onUpdate(selectedStatus, note)
                    onDismiss()
                }
            ) {
                Text("আপডেট করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
fun ProductEditorDialog(
    product: CatalogProduct,
    onSave: (CatalogProduct) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(product.name) }
    var brand by remember { mutableStateOf(product.brand) }
    var motherCompany by remember { mutableStateOf(product.motherCompany) }
    var originCountry by remember { mutableStateOf(product.originCountry) }
    var healthScore by remember { mutableStateOf(product.healthScore.toString()) }
    var healthGrade by remember { mutableStateOf(product.healthGrade) }
    var halalStatus by remember { mutableStateOf(product.halalStatus) }
    var healthSummary by remember { mutableStateOf(product.healthSummary) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("পণ্যের তথ্য সংশোধন", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("Barcode: ${product.barcode}", style = MaterialTheme.typography.labelSmall)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("পণ্যের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("ব্র্যান্ড") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = motherCompany, onValueChange = { motherCompany = it }, label = { Text("মাদার কোম্পানি *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = originCountry, onValueChange = { originCountry = it }, label = { Text("দেশ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = healthScore,
                    onValueChange = { healthScore = it.filter { c -> c.isDigit() } },
                    label = { Text("Health Score (0-100)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = healthGrade,
                    onValueChange = { healthGrade = it.uppercase() },
                    label = { Text("Grade (EXCELLENT/GOOD/MODERATE/POOR/CRITICAL)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = halalStatus,
                    onValueChange = { halalStatus = it.uppercase() },
                    label = { Text("Halal (HALAL/HARAM/MASHBOOH/UNKNOWN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = healthSummary,
                    onValueChange = { healthSummary = it },
                    label = { Text("Health Summary") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeGrade = if (healthGrade in listOf("EXCELLENT", "GOOD", "MODERATE", "POOR", "CRITICAL", "UNKNOWN")) healthGrade else product.healthGrade
                    val safeHalal = if (halalStatus in listOf("HALAL", "HARAM", "MASHBOOH", "UNKNOWN")) halalStatus else product.halalStatus
                    val safeScore = (healthScore.toIntOrNull() ?: product.healthScore).coerceIn(0, 100)
                    onSave(
                        product.copy(
                            name = name.trim(),
                            brand = brand.trim(),
                            motherCompany = motherCompany.trim(),
                            originCountry = originCountry.trim(),
                            healthScore = safeScore,
                            healthGrade = safeGrade,
                            halalStatus = safeHalal,
                            healthSummary = healthSummary.trim()
                        )
                    )
                    onDismiss()
                },
                enabled = name.isNotBlank() && motherCompany.isNotBlank()
            ) {
                Text("আপডেট সেভ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
fun AddAdminDialog(
    onAdd: (uid: String, email: String, name: String) -> Unit,
    onDismiss: () -> Unit
) {
    var uid by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন এডমিন যোগ করুন", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "এডমিন অ্যাপের Access Denied স্ক্রিনে থাকা UID কপি করে এখানে দিন।",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("Firebase UID *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(uid.trim(), email.trim(), name.trim())
                    onDismiss()
                },
                enabled = uid.isNotBlank() && email.contains("@") && name.isNotBlank()
            ) {
                Text("যোগ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
