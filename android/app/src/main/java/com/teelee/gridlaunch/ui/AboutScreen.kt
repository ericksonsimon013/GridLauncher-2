package com.teelee.gridlaunch.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.teelee.gridlaunch.BuildConfig
import com.teelee.gridlaunch.theme.LocalGridLaunchTokens

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val tokens = LocalGridLaunchTokens.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sha256 = BuildConfig.APK_SHA256.trim()
    val websiteUrl = BuildConfig.OFFICIAL_WEBSITE_URL

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.scrimColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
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
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "GridLaunch",
                    style = MaterialTheme.typography.headlineSmall,
                    color = tokens.onScrimColor
                )
                Text(
                    "Teelee Interactives · Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Designed for responsive performance across Android 10–15 devices with local-first Voice AI, split panels, App Freezer, and Hidden Vault.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.secondaryTextColor
                )
            }
        }

        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Release Integrity & Website",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.drawerBackgroundColor)
                        .border(1.dp, tokens.borderColor, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("APK SHA-256 Checksum", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
                    if (sha256.isNotBlank()) {
                        Text(
                            sha256,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = tokens.secondaryTextColor
                        )
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(sha256))
                                Toast.makeText(context, "SHA-256 checksum copied", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text("Copy SHA-256")
                        }
                    } else {
                        Text(
                            "Embedded during signed release builds. Verify against the SHA-256 digest published on the official website.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.secondaryTextColor
                        )
                    }
                }
                Text(
                    "Official Download & Changelog: $websiteUrl",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.secondaryTextColor
                )
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(websiteUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure {
                            clipboard.setText(AnnotatedString(websiteUrl))
                            Toast.makeText(context, "Link copied to clipboard", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open Official Website & Changelog")
                }
            }
        }

        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Privacy & Strictly Opt-In Permissions",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Zero analytics, zero ad SDKs, no DeviceAdmin, and no SYSTEM_ALERT_WINDOW. Voice commands run locally using native Android SpeechRecognizer & TextToSpeech.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.secondaryTextColor
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "• AccessibilityService (Opt-In): Enables the floating Voice AI bubble, screen button clicking/scrolling, and optional double-tap home lock or screenshot.\n" +
                        "• CALL_PHONE & READ_CONTACTS (Opt-In): Used only when you ask Voice AI to call or message a contact.\n" +
                        "• NotificationListenerService (Opt-In): Powers the grouped Notification Panel, app badges, and spoken notification digests with OTP code redaction.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.onScrimColor
                )
            }
        }
    }
}
