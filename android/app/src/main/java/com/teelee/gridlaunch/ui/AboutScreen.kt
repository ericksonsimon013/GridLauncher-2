package com.teelee.gridlaunch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.teelee.gridlaunch.theme.LocalGridLaunchTokens

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val tokens = LocalGridLaunchTokens.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.scrimColor)
            .statusBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = tokens.onScrimColor
                )
            }
            Text(
                "About GridLaunch",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.onScrimColor
            )
        }

        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    "GridLaunch",
                    style = MaterialTheme.typography.headlineSmall,
                    color = tokens.onScrimColor
                )
                Text(
                    "Teelee Interactives · Version 2.2.0-lowram",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Engineered for smooth 60fps performance and low active RAM on Android 10–12 devices (Nokia 2.4 · 3 GB RAM · Helio P22).",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.secondaryTextColor
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Privacy & Compliance: Zero trackers, zero ads, no DeviceAdmin, no SYSTEM_ALERT_WINDOW. Optional AccessibilityService is used only for double-tap lock or screenshot after explicit disclosure. Optional NotificationListenerService powers the grouped Notification Panel with OTP redaction.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.secondaryTextColor
                )
            }
        }
    }
}
