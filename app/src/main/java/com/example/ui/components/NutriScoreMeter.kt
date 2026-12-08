package com.example.ui.components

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
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.HealthAmber
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.HealthLime
import com.example.ui.theme.HealthOrange
import com.example.ui.theme.HealthRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.AppLanguage

@Composable
fun NutriScoreMeter(
    nutriScore: String?,
    novaGroup: Int?,
    sugarGrams: Double?,
    fatGrams: Double?,
    sodiumMg: Double?,
    energyKcal: Double?,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val isBn = language == AppLanguage.BANGLA
    val activeNutri = nutriScore?.lowercase() ?: "c"

    ElevatedCard(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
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
                        imageVector = Icons.Rounded.Biotech,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isBn) "পুষ্টিমান ও প্রসেসিং মাত্রা" else "Nutrition & Processing",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (novaGroup != null) {
                    val novaLabel = when (novaGroup) {
                        1 -> if (isBn) "NOVA 1 • প্রাকৃতিক" else "NOVA 1 • Natural"
                        2 -> if (isBn) "NOVA 2 • রন্ধন উপাদান" else "NOVA 2 • Culinary"
                        3 -> if (isBn) "NOVA 3 • প্রক্রিয়াজাত" else "NOVA 3 • Processed"
                        else -> if (isBn) "NOVA 4 • আল্ট্রা-প্রসেসড" else "NOVA 4 • Ultra-Processed"
                    }
                    val novaColor = if (novaGroup <= 2) HealthGreen else if (novaGroup == 3) HealthAmber else HealthRed

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = novaColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, novaColor.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = novaLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 10.5.sp,
                            color = novaColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Nutri-Score Visual Ribbon
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                NutriPill(letter = "A", color = HealthGreen, isActive = activeNutri == "a", modifier = Modifier.weight(1f))
                NutriPill(letter = "B", color = HealthLime, isActive = activeNutri == "b", modifier = Modifier.weight(1f))
                NutriPill(letter = "C", color = HealthAmber, isActive = activeNutri == "c", modifier = Modifier.weight(1f))
                NutriPill(letter = "D", color = HealthOrange, isActive = activeNutri == "d", modifier = Modifier.weight(1f))
                NutriPill(letter = "E", color = HealthRed, isActive = activeNutri == "e", modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 2x2 Macro-Nutrient Mini Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NutriStatTile(
                    icon = Icons.Rounded.LocalFireDepartment,
                    label = if (isBn) "ক্যালোরি / ১০০ গ্রাম" else "Energy / 100g",
                    value = energyKcal?.let { "${it.toInt()} kcal" } ?: "N/A",
                    progress = energyKcal?.let { (it / 600.0).toFloat().coerceIn(0f, 1f) } ?: 0f,
                    isWarning = energyKcal != null && energyKcal > 400,
                    modifier = Modifier.weight(1f)
                )
                NutriStatTile(
                    icon = Icons.Rounded.WaterDrop,
                    label = if (isBn) "চিনি (Sugar)" else "Sugars",
                    value = sugarGrams?.let { "${"%.1f".format(it)}g" } ?: "N/A",
                    progress = sugarGrams?.let { (it / 30.0).toFloat().coerceIn(0f, 1f) } ?: 0f,
                    isWarning = sugarGrams != null && sugarGrams > 15,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NutriStatTile(
                    icon = Icons.Rounded.Opacity,
                    label = if (isBn) "চর্বি (Fat)" else "Total Fat",
                    value = fatGrams?.let { "${"%.1f".format(it)}g" } ?: "N/A",
                    progress = fatGrams?.let { (it / 35.0).toFloat().coerceIn(0f, 1f) } ?: 0f,
                    isWarning = fatGrams != null && fatGrams > 17.5,
                    modifier = Modifier.weight(1f)
                )
                NutriStatTile(
                    icon = Icons.Rounded.Grain,
                    label = if (isBn) "সোডিয়াম (Sodium)" else "Sodium",
                    value = sodiumMg?.let { "${it.toInt()}mg" } ?: "N/A",
                    progress = sodiumMg?.let { (it / 1200.0).toFloat().coerceIn(0f, 1f) } ?: 0f,
                    isWarning = sodiumMg != null && sodiumMg > 600,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun NutriPill(
    letter: String,
    color: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val height = if (isActive) 44.dp else 30.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isActive) color else color.copy(alpha = 0.25f))
    ) {
        Text(
            text = letter,
            fontFamily = MonoFontFamily,
            color = if (isActive) Color.White else color,
            fontSize = if (isActive) 18.sp else 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun NutriStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    progress: Float,
    isWarning: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = if (isWarning) HealthRed else MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (isWarning) HealthRed else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = accent,
                trackColor = accent.copy(alpha = 0.14f),
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            )
        }
    }
}
