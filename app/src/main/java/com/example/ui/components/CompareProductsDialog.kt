package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.CountryFlagHelper
import com.example.data.model.ProductInfo
import com.example.ui.theme.HealthAmber
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.HealthRed
import com.example.ui.viewmodel.AppLanguage

@Composable
fun CompareProductsDialog(
    primaryProduct: ProductInfo,
    availableProducts: List<ProductInfo>,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    val isBn = language == AppLanguage.BANGLA
    val candidates = remember(availableProducts, primaryProduct.barcode) {
        availableProducts.filter { it.barcode != primaryProduct.barcode }
    }
    var secondProduct by remember(candidates) {
        mutableStateOf(candidates.firstOrNull() ?: primaryProduct)
    }
    var showSelector by remember { mutableStateOf(false) }

    val winner = when {
        primaryProduct.healthScore > secondProduct.healthScore -> primaryProduct
        secondProduct.healthScore > primaryProduct.healthScore -> secondProduct
        else -> null
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CompareArrows,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isBn) "দুটি পণ্যের তুলনা" else "Compare Products",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = if (isBn) "বন্ধ করুন" else "Close"
                        )
                    }
                }

                if (candidates.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { showSelector = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBn) "দ্বিতীয় পণ্য বদলান: ${secondProduct.name}" else "Swap 2nd item: ${secondProduct.name}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        DropdownMenu(
                            expanded = showSelector,
                            onDismissRequest = { showSelector = false }
                        ) {
                            candidates.forEach { candidate ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${candidate.name} (${candidate.healthScore}/100)",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = {
                                        secondProduct = candidate
                                        showSelector = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (winner != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = HealthGreen.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, HealthGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = HealthGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBn) {
                                    "বেশি স্বাস্থ্যকর: ${winner.name} (${winner.healthScore}/100)"
                                } else {
                                    "Healthier Choice: ${winner.name} (${winner.healthScore}/100)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = HealthGreen
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Header Titles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = primaryProduct.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "VS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = secondProduct.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider()

                CompareRow(
                    metric = if (isBn) "হেলথ স্কোর" else "Health Score",
                    left = "${primaryProduct.healthScore}/100",
                    right = "${secondProduct.healthScore}/100",
                    leftHighlight = primaryProduct.healthScore > secondProduct.healthScore,
                    rightHighlight = secondProduct.healthScore > primaryProduct.healthScore
                )
                CompareRow(
                    metric = if (isBn) "মান / গ্রেড" else "Grade",
                    left = if (isBn) primaryProduct.healthGrade.banglaLabel else primaryProduct.healthGrade.label,
                    right = if (isBn) secondProduct.healthGrade.banglaLabel else secondProduct.healthGrade.label
                )
                CompareRow(
                    metric = if (isBn) "মাদার কোম্পানি" else "Parent Co.",
                    left = "${CountryFlagHelper.flagForCountry(primaryProduct.originCountry)} ${primaryProduct.motherCompany}",
                    right = "${CountryFlagHelper.flagForCountry(secondProduct.originCountry)} ${secondProduct.motherCompany}"
                )
                CompareRow(
                    metric = if (isBn) "হালাল" else "Halal",
                    left = if (isBn) primaryProduct.halalStatus.banglaLabel else primaryProduct.halalStatus.label,
                    right = if (isBn) secondProduct.halalStatus.banglaLabel else secondProduct.halalStatus.label
                )
                CompareRow(
                    metric = "Nutri-Score",
                    left = primaryProduct.nutriScore?.uppercase() ?: "-",
                    right = secondProduct.nutriScore?.uppercase() ?: "-"
                )
                CompareRow(
                    metric = if (isBn) "চিনি (১০০g)" else "Sugar / 100g",
                    left = primaryProduct.sugarGrams?.let { "${"%.1f".format(it)}g" } ?: "-",
                    right = secondProduct.sugarGrams?.let { "${"%.1f".format(it)}g" } ?: "-",
                    leftHighlight = (primaryProduct.sugarGrams ?: 999.0) < (secondProduct.sugarGrams ?: 999.0) && primaryProduct.sugarGrams != null && secondProduct.sugarGrams != null,
                    rightHighlight = (secondProduct.sugarGrams ?: 999.0) < (primaryProduct.sugarGrams ?: 999.0) && primaryProduct.sugarGrams != null && secondProduct.sugarGrams != null
                )
                CompareRow(
                    metric = if (isBn) "সোডিয়াম" else "Sodium",
                    left = primaryProduct.sodiumMg?.let { "${it.toInt()}mg" } ?: "-",
                    right = secondProduct.sodiumMg?.let { "${it.toInt()}mg" } ?: "-"
                )
            }
        }
    }
}

@Composable
private fun CompareRow(
    metric: String,
    left: String,
    right: String,
    leftHighlight: Boolean = false,
    rightHighlight: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = metric,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp, top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = left,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (leftHighlight) FontWeight.Bold else FontWeight.Medium,
                color = if (leftHighlight) HealthGreen else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = right,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (rightHighlight) FontWeight.Bold else FontWeight.Medium,
                color = if (rightHighlight) HealthGreen else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}
