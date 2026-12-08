package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dangerous
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.AuthenticityVerdict
import com.example.data.model.BarcodeAuthenticityValidator
import com.example.data.model.BarcodeChecksumStatus
import com.example.data.model.ProductInfo
import com.example.data.model.VerifiedBrand
import com.example.ui.theme.HealthAmber
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.HealthRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.AuthenticityUiState

@Composable
fun AuthenticityCheckCard(
    product: ProductInfo,
    authenticityState: AuthenticityUiState,
    language: AppLanguage,
    onCameraVerify: () -> Unit,
    onGalleryVerify: () -> Unit,
    modifier: Modifier = Modifier,
    verifiedBrand: VerifiedBrand? = null
) {
    val isBn = language == AppLanguage.BANGLA
    val context = LocalContext.current
    val gs1Report = remember(product.barcode, product.dataSource, product.originCountry, product.isUnidentified) {
        BarcodeAuthenticityValidator.validate(product)
    }

    val checksumTint = when (gs1Report.checksumStatus) {
        BarcodeChecksumStatus.VALID_GS1 -> HealthGreen
        BarcodeChecksumStatus.INVALID_CHECKSUM -> HealthRed
        BarcodeChecksumStatus.NON_STANDARD_OR_PHOTO_ID -> HealthAmber
    }

    ElevatedCard(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("authenticity_check_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(checksumTint.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = when (gs1Report.checksumStatus) {
                            BarcodeChecksumStatus.VALID_GS1 -> Icons.Rounded.GppGood
                            BarcodeChecksumStatus.INVALID_CHECKSUM -> Icons.Rounded.GppBad
                            BarcodeChecksumStatus.NON_STANDARD_OR_PHOTO_ID -> Icons.Rounded.GppMaybe
                        },
                        contentDescription = null,
                        tint = checksumTint,
                        modifier = Modifier.size(25.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "আসল নাকি নকল যাচাই সিস্টেম" else "Counterfeit & Authenticity Check",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isBn) "GS1 চেকসাম + AI প্যাকেট সিল ও বানান পরীক্ষা" else "GS1 Checksum + AI Packaging Seal Inspection",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (verifiedBrand != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HealthGreen.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, HealthGreen.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verified_brand_seal")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = HealthGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isBn) "✓ অফিসিয়াল ভেরিফায়েড ব্র্যান্ড" else "✓ Official Verified Brand",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = HealthGreen
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${verifiedBrand.brandName} • ${verifiedBrand.motherCompany} (${verifiedBrand.country})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val tip = if (isBn) {
                            verifiedBrand.verificationTipBn.ifBlank { verifiedBrand.verificationTipEn }
                        } else {
                            verifiedBrand.verificationTipEn.ifBlank { verifiedBrand.verificationTipBn }
                        }
                        if (tip.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = tip,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val officialUrl = verifiedBrand.officialUrl?.trim()
                        if (!officialUrl.isNullOrBlank() && (officialUrl.startsWith("https://") || officialUrl.startsWith("http://"))) {
                            TextButton(
                                onClick = {
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(officialUrl)))
                                    } catch (_: Exception) {
                                    }
                                }
                            ) {
                                Text(
                                    text = if (isBn) "অফিসিয়াল ওয়েবসাইট দেখুন" else "Visit Official Brand Site",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HealthGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = HealthGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Deterministic GS1 / Barcode Check Block
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = checksumTint.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, checksumTint.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = checksumTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when (gs1Report.checksumStatus) {
                                BarcodeChecksumStatus.VALID_GS1 ->
                                    if (isBn) "GS1 বারকোড চেক-ডিজিট বৈধ" else "Valid GS1 Check-Digit"
                                BarcodeChecksumStatus.INVALID_CHECKSUM ->
                                    if (isBn) "ভুল GS1 চেক-ডিজিট (সন্দেহজনক)" else "Invalid GS1 Checksum!"
                                BarcodeChecksumStatus.NON_STANDARD_OR_PHOTO_ID ->
                                    if (isBn) "ফটো / কাস্টম আইডি" else "Photo / Custom ID"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = checksumTint,
                            modifier = Modifier.weight(1f)
                        )
                        if (!gs1Report.gs1RegisteredCountry.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Text(
                                    text = "${gs1Report.gs1CountryFlag} ${gs1Report.gs1RegisteredCountry}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = if (isBn) gs1Report.summaryBn else gs1Report.summaryEn,
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (gs1Report.originMatchesGs1 == false) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "⚠️ পণ্যের দাবি করা দেশ ও বারকোড প্রিফিক্সের দেশে পার্থক্য রয়েছে—প্যাকেজিং পরীক্ষা করুন।"
                            } else {
                                "⚠️ Declared origin country differs from GS1 barcode prefix — check importer/repacking label."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = HealthAmber
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // AI Packaging Inspection Prompt & Buttons
            Text(
                text = if (isBn) {
                    "প্যাকেটের প্রিন্ট, ব্র্যান্ড বানান, BSTI/ট্যাক্স স্ট্যাম্প ও মেয়াদ যাচাই করতে প্যাকেটের ছবি দিন:"
                } else {
                    "Inspect label print quality, brand typos, BSTI/tax stamp & expiry date with a photo:"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onCameraVerify,
                    enabled = authenticityState !is AuthenticityUiState.Analyzing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("verify_authenticity_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isBn) "ছবি তুলুন" else "Camera",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onGalleryVerify,
                    enabled = authenticityState !is AuthenticityUiState.Analyzing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("verify_authenticity_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isBn) "গ্যালারি" else "Gallery",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            when (authenticityState) {
                is AuthenticityUiState.Idle -> Unit

                is AuthenticityUiState.Analyzing -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (isBn) {
                                    "প্যাকেটের বানান, BSTI সিল, প্রিন্ট ও মেয়াদ পরীক্ষা হচ্ছে..."
                                } else {
                                    "Inspecting packaging typography, BSTI seal & expiry date..."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                is AuthenticityUiState.Error -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isBn) authenticityState.messageBn else authenticityState.messageEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is AuthenticityUiState.Result -> {
                    val result = authenticityState.inspection
                    val verdictColor = when (result.verdict) {
                        AuthenticityVerdict.LIKELY_AUTHENTIC -> HealthGreen
                        AuthenticityVerdict.SUSPICIOUS_CHECK_CAREFULLY -> HealthAmber
                        AuthenticityVerdict.HIGH_FAKE_RISK -> HealthRed
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = verdictColor.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = when (result.verdict) {
                                            AuthenticityVerdict.LIKELY_AUTHENTIC -> Icons.Rounded.VerifiedUser
                                            AuthenticityVerdict.SUSPICIOUS_CHECK_CAREFULLY -> Icons.Rounded.WarningAmber
                                            AuthenticityVerdict.HIGH_FAKE_RISK -> Icons.Rounded.Dangerous
                                        },
                                        contentDescription = null,
                                        tint = verdictColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isBn) result.verdict.labelBn else result.verdict.labelEn,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = verdictColor
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = verdictColor
                                ) {
                                    Text(
                                        text = "${result.confidenceScore}%",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = if (isBn) result.summaryBn else result.summaryEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            DetailBulletRow(
                                label = if (isBn) "BSTI / সিল:" else "Seal / BSTI:",
                                value = result.bstiOrSealStatusBn
                            )
                            DetailBulletRow(
                                label = if (isBn) "মেয়াদ:" else "Expiry:",
                                value = result.expiryDateDetected
                            )
                            DetailBulletRow(
                                label = if (isBn) "ব্যাচ / QR:" else "Batch / QR:",
                                value = result.batchOrQrDetected
                            )

                            if (result.redFlagsBn.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (isBn) "সন্দেহজনক লক্ষণ:" else "Red Flags Detected:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthRed
                                )
                                result.redFlagsBn.forEach { flag ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier.padding(top = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = HealthRed,
                                            modifier = Modifier.size(14.dp).padding(top = 2.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = flag,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            if (result.passedChecksBn.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (isBn) "সঠিক পাওয়া গেছে:" else "Passed Checks:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthGreen
                                )
                                result.passedChecksBn.forEach { check ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier.padding(top = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = HealthGreen,
                                            modifier = Modifier.size(14.dp).padding(top = 2.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = check,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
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
private fun DetailBulletRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(86.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
