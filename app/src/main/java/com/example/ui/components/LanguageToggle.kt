package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.viewmodel.AppLanguage

@Composable
fun LanguageToggle(
    currentLanguage: AppLanguage,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = currentLanguage == AppLanguage.BANGLA

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(24.dp))
            .clickable { onToggle() }
            .testTag("language_toggle")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = if (isBn) "ভাষা পরিবর্তন করুন" else "Switch language",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 6.dp, end = 4.dp)
                    .size(15.dp)
            )

            val bnBg by animateColorAsState(
                targetValue = if (isBn) MaterialTheme.colorScheme.primary else Color.Transparent,
                animationSpec = spring(),
                label = "bnBg"
            )
            val bnText by animateColorAsState(
                targetValue = if (isBn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "bnText"
            )

            val enBg by animateColorAsState(
                targetValue = if (!isBn) MaterialTheme.colorScheme.primary else Color.Transparent,
                animationSpec = spring(),
                label = "enBg"
            )
            val enText by animateColorAsState(
                targetValue = if (!isBn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "enText"
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minHeight = 28.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(bnBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "বাংলা",
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 11.5.sp,
                    fontWeight = if (isBn) FontWeight.Bold else FontWeight.Medium,
                    color = bnText
                )
            }

            Spacer(modifier = Modifier.width(2.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minHeight = 28.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(enBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "EN",
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 11.5.sp,
                    fontWeight = if (!isBn) FontWeight.Bold else FontWeight.Medium,
                    color = enText
                )
            }
        }
    }
}
