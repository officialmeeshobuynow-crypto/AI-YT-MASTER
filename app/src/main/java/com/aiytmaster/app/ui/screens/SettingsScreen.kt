package com.aiytmaster.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.aiytmaster.app.MainUiState
import com.aiytmaster.app.model.AppLanguage
import com.aiytmaster.app.model.AppSettings
import com.aiytmaster.app.model.ContentFormat
import com.aiytmaster.app.model.PrivacyStatus
import com.aiytmaster.app.ui.components.SectionHeader
import com.aiytmaster.app.ui.components.StatusPill
import com.aiytmaster.app.ui.components.StudioCard
import com.aiytmaster.app.ui.theme.BrandEmerald
import com.aiytmaster.app.ui.theme.BrandGold
import com.aiytmaster.app.ui.theme.BrandRed
import com.aiytmaster.app.ui.theme.BrandSky
import com.aiytmaster.app.ui.theme.StudioBorder
import com.aiytmaster.app.ui.theme.TextMuted
import com.aiytmaster.app.ui.theme.TextPrimary
import com.aiytmaster.app.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainUiState,
    onSaveSettings: (AppSettings) -> Unit,
    onTestGemini: (apiKey: String, model: String) -> Unit,
    onVerifyYouTube: (token: String) -> Unit
) {
    val s = state.settings
    var geminiKey by remember(s.geminiApiKey) { mutableStateOf(s.geminiApiKey) }
    var geminiModel by remember(s.geminiModel) { mutableStateOf(s.geminiModel) }
    var ytToken by remember(s.youtubeAccessToken) { mutableStateOf(s.youtubeAccessToken) }
    var language by remember(s.language) { mutableStateOf(s.language) }
    var defaultPrivacy by remember(s.defaultPrivacy) { mutableStateOf(s.defaultPrivacy) }
    var defaultFormat by remember(s.defaultFormat) { mutableStateOf(s.defaultFormat) }
    var autoNotify by remember(s.autoNotify) { mutableStateOf(s.autoNotify) }

    var showGeminiKey by remember { mutableStateOf(false) }
    var showYtToken by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BrandRed,
        unfocusedBorderColor = StudioBorder,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = BrandRed,
        unfocusedLabelColor = TextMuted,
        cursorColor = BrandRed
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Setup & Settings",
                subtitle = "Connect Gemini AI & YouTube Data API v3 (all keys stay on your phone)"
            )
        }

        // Gemini API Card
        item {
            StudioCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = BrandGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Gemini AI Key", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusPill(
                            if (s.isGeminiConfigured) "Live AI" else "Offline Mode",
                            if (s.isGeminiConfigured) BrandEmerald else BrandGold
                        )
                    }
                    Text(
                        "Optional: Paste your Google AI Studio Gemini API key for live AI scripts & SEO. Leave empty to use built-in Smart Offline AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("GEMINI_API_KEY") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                                Icon(
                                    if (showGeminiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    "Toggle key visibility",
                                    tint = TextSecondary
                                )
                            }
                        },
                        colors = fieldColors
                    )
                    OutlinedTextField(
                        value = geminiModel,
                        onValueChange = { geminiModel = it },
                        label = { Text("Gemini Model") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = fieldColors
                    )
                    OutlinedButton(
                        onClick = { onTestGemini(geminiKey, geminiModel) },
                        enabled = !state.isTestingGemini && geminiKey.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isTestingGemini) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Test & Save Gemini Key")
                    }
                }
            }
        }

        // YouTube Data API v3 Card
        item {
            StudioCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.VerifiedUser, null, tint = BrandSky, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("YouTube Auto-Upload", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusPill(
                            if (s.isYouTubeConnected) "Connected" else "1-Tap Share",
                            if (s.isYouTubeConnected) BrandEmerald else BrandSky
                        )
                    }
                    if (s.youtubeChannelName.isNotBlank()) {
                        Text(
                            "Channel: ${s.youtubeChannelName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandEmerald
                        )
                    }
                    Text(
                        "Optional: For direct background uploads via YouTube Data API v3, paste a Google OAuth 2.0 Bearer token with scope 'youtube.upload' & 'youtube.readonly'. Without a token, scheduled alerts still work and 'Share to YT' opens YouTube in 1 tap!",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = ytToken,
                        onValueChange = { ytToken = it },
                        label = { Text("OAuth 2.0 Access Token") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showYtToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showYtToken = !showYtToken }) {
                                Icon(
                                    if (showYtToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    "Toggle token visibility",
                                    tint = TextSecondary
                                )
                            }
                        },
                        colors = fieldColors
                    )
                    OutlinedButton(
                        onClick = { onVerifyYouTube(ytToken) },
                        enabled = !state.isTestingYouTube && ytToken.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isTestingYouTube) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Verify Channel & Save Token")
                    }
                }
            }
        }

        // Defaults Card
        item {
            StudioCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader("Creator Defaults", "Pre-selected options in AI Studio")

                    Text("Language", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = { language = lang },
                                label = { Text(lang.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandGold.copy(alpha = 0.22f),
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }

                    Text("Default Format", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ContentFormat.entries.forEach { f ->
                            FilterChip(
                                selected = defaultFormat == f,
                                onClick = { defaultFormat = f },
                                label = { Text(f.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandRed.copy(alpha = 0.22f),
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }

                    Text("Default Privacy", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrivacyStatus.entries.forEach { p ->
                            FilterChip(
                                selected = defaultPrivacy == p,
                                onClick = { defaultPrivacy = p },
                                label = { Text(p.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandSky.copy(alpha = 0.22f),
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Scheduled Upload Notifications", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("Alert me when an upload posts or needs 1-tap share", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                        Switch(checked = autoNotify, onCheckedChange = { autoNotify = it })
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        OutlinedButton(
                            onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Allow Notification Permission")
                        }
                    }

                    Button(
                        onClick = {
                            onSaveSettings(
                                AppSettings(
                                    geminiApiKey = geminiKey.trim(),
                                    geminiModel = geminiModel.trim().ifBlank { "gemini-2.5-flash" },
                                    youtubeAccessToken = ytToken.trim(),
                                    youtubeChannelName = if (ytToken.trim() == s.youtubeAccessToken) s.youtubeChannelName else "",
                                    language = language,
                                    defaultPrivacy = defaultPrivacy,
                                    defaultFormat = defaultFormat,
                                    autoNotify = autoNotify
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Save, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save All Settings", color = Color.White)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
