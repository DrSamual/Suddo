package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.PersonalHealthAlert
import com.example.data.local.UserHealthProfile
import com.example.ui.theme.HealthAmber
import com.example.ui.theme.HealthRed
import com.example.ui.viewmodel.AppLanguage

@Composable
fun PersonalAlertsBanner(
    alerts: List<PersonalHealthAlert>,
    language: AppLanguage,
    onEditProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (alerts.isEmpty()) return
    val isBn = language == AppLanguage.BANGLA
    val hasCritical = alerts.any { it.isCritical }
    val accent = if (hasCritical) HealthRed else HealthAmber

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = accent.copy(alpha = 0.1f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("personal_alerts_banner")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBn) "ব্যক্তিগত স্বাস্থ্য ও অ্যালার্জি সতর্কতা" else "Personal Health & Allergy Alerts",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.16f),
                    onClick = onEditProfile
                ) {
                    Text(
                        text = if (isBn) "প্রোফাইল" else "Profile",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            alerts.forEach { alert ->
                val itemColor = if (alert.isCritical) HealthRed else HealthAmber
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, itemColor.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Text(
                        text = if (isBn) alert.titleBn else alert.titleEn,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun HealthProfileDialog(
    currentProfile: UserHealthProfile,
    language: AppLanguage,
    onSave: (UserHealthProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val isBn = language == AppLanguage.BANGLA
    var draft by remember(currentProfile) { mutableStateOf(currentProfile) }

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
                    .padding(20.dp)
            ) {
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
                            imageVector = Icons.Rounded.HealthAndSafety,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isBn) "স্বাস্থ্য ও অ্যালার্জি প্রোফাইল" else "Health & Allergy Profile",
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

                Text(
                    text = if (isBn) {
                        "আপনার পছন্দ সেট করুন — কোনো পণ্যে ঝুঁকিপূর্ণ উপাদান থাকলে তাৎক্ষণিক সতর্কতা পাবেন।"
                    } else {
                        "Set your dietary & allergy preferences for instant product warnings."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()

                ProfileSwitchRow(
                    title = if (isBn) "ডায়াবেটিস / কম চিনি" else "Diabetes / Limit Sugar",
                    subtitle = if (isBn) "প্রতি ১০০ গ্রামে ১০g+ চিনি হলে সতর্ক করবে" else "Warn on >10g/100g sugar or added syrups",
                    checked = draft.limitSugarDiabetes,
                    onCheckedChange = { draft = draft.copy(limitSugarDiabetes = it) }
                )
                ProfileSwitchRow(
                    title = if (isBn) "উচ্চ রক্তচাপ / কম লবণ" else "Hypertension / Low Sodium",
                    subtitle = if (isBn) "প্রতি ১০০ গ্রামে ৪০০mg+ সোডিয়াম হলে সতর্ক করবে" else "Warn on >400mg/100g sodium",
                    checked = draft.limitSodiumHypertension,
                    onCheckedChange = { draft = draft.copy(limitSodiumHypertension = it) }
                )
                ProfileSwitchRow(
                    title = if (isBn) "দুধ / ডেইরি অ্যালার্জি" else "Dairy / Lactose Allergy",
                    subtitle = if (isBn) "দুধ, ল্যাক্টোজ বা ছানা শনাক্ত হলে সতর্ক করবে" else "Alert on milk, whey, lactose ingredients",
                    checked = draft.avoidDairyMilk,
                    onCheckedChange = { draft = draft.copy(avoidDairyMilk = it) }
                )
                ProfileSwitchRow(
                    title = if (isBn) "বাদাম অ্যালার্জি" else "Peanut & Tree Nut Allergy",
                    subtitle = if (isBn) "চিনাবাদাম, কাজু বা আমন্ড থাকলে সতর্ক করবে" else "Alert on peanuts or tree nuts",
                    checked = draft.avoidPeanutsNuts,
                    onCheckedChange = { draft = draft.copy(avoidPeanutsNuts = it) }
                )
                ProfileSwitchRow(
                    title = if (isBn) "গ্লুটেন / গম অ্যালার্জি" else "Gluten / Wheat Sensitivity",
                    subtitle = if (isBn) "গম বা গ্লুটেনযুক্ত উপাদানে সতর্ক করবে" else "Alert on wheat, barley, gluten",
                    checked = draft.avoidGlutenWheat,
                    onCheckedChange = { draft = draft.copy(avoidGlutenWheat = it) }
                )
                ProfileSwitchRow(
                    title = if (isBn) "কঠোর হালাল যাচাই" else "Strict Halal Filter",
                    subtitle = if (isBn) "হারাম বা সন্দেহজনক উপাদানে সতর্ক করবে" else "Alert on Haram or Mashbooh ingredients",
                    checked = draft.strictHalalOnly,
                    onCheckedChange = { draft = draft.copy(strictHalalOnly = it) }
                )

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        onSave(draft)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_health_profile_button")
                ) {
                    Text(
                        text = if (isBn) "সেভ করুন" else "Save Preferences",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
