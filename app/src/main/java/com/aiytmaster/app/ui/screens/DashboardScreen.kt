package com.aiytmaster.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aiytmaster.app.model.AppSettings
import com.aiytmaster.app.model.PostStatus
import com.aiytmaster.app.model.VideoPost
import com.aiytmaster.app.ui.components.MetricTile
import com.aiytmaster.app.ui.components.SectionHeader
import com.aiytmaster.app.ui.components.StatusPill
import com.aiytmaster.app.ui.components.StudioCard
import com.aiytmaster.app.ui.components.formatTimestamp
import com.aiytmaster.app.ui.components.statusColor
import com.aiytmaster.app.ui.theme.BrandEmerald
import com.aiytmaster.app.ui.theme.BrandGold
import com.aiytmaster.app.ui.theme.BrandRed
import com.aiytmaster.app.ui.theme.BrandRedDark
import com.aiytmaster.app.ui.theme.BrandSky
import com.aiytmaster.app.ui.theme.StudioBorder
import com.aiytmaster.app.ui.theme.TextMuted
import com.aiytmaster.app.ui.theme.TextPrimary
import com.aiytmaster.app.ui.theme.TextSecondary

@Composable
fun DashboardScreen(
    posts: List<VideoPost>,
    settings: AppSettings,
    onCreateClick: () -> Unit,
    onOpenQueueClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onSharePost: (VideoPost) -> Unit,
    onCopyPost: (VideoPost) -> Unit
) {
    val scheduled = posts.filter { it.status == PostStatus.SCHEDULED }
    val drafts = posts.filter { it.status == PostStatus.DRAFT }
    val posted = posts.filter { it.status == PostStatus.POSTED }
    val readyWithVideo = posts.count { !it.videoUri.isNullOrBlank() && it.status != PostStatus.POSTED }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(BrandRed, BrandRedDark))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = "AI YT Master",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "AI YT Master",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            "YouTube Auto-Post Studio",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Connection Status Pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.clickable { onOpenSettingsClick() }) {
                    StatusPill(
                        label = if (settings.isGeminiConfigured) "Gemini Live" else "Offline AI Ready",
                        color = if (settings.isGeminiConfigured) BrandEmerald else BrandGold
                    )
                }
                Box(Modifier.clickable { onOpenSettingsClick() }) {
                    StatusPill(
                        label = if (settings.isYouTubeConnected) {
                            settings.youtubeChannelName.ifBlank { "YT Connected" }
                        } else {
                            "YT 1-Tap Share Mode"
                        },
                        color = if (settings.isYouTubeConnected) BrandEmerald else BrandSky
                    )
                }
            }
        }

        // Hero Create Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF2B1117), Color(0xFF1A1423), Color(0xFF151925))
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = BrandGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "AI CONTENT CO-PILOT",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandGold
                        )
                    }
                    Text(
                        "Topic daalo, Viral Title, SEO, Script aur Schedule ek click mein banao.",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Works in Hinglish, Hindi & English — with Gemini AI or Smart Offline mode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onCreateClick,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Create AI Post", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // 2x2 Metrics Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Scheduled",
                        value = scheduled.size.toString(),
                        icon = Icons.Rounded.Schedule,
                        accent = BrandSky,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Drafts",
                        value = drafts.size.toString(),
                        icon = Icons.Rounded.Description,
                        accent = BrandGold,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Posted",
                        value = posted.size.toString(),
                        icon = Icons.Rounded.CheckCircle,
                        accent = BrandEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Video Ready",
                        value = readyWithVideo.toString(),
                        icon = Icons.Rounded.VideoLibrary,
                        accent = BrandRed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Upcoming Queue Preview
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Recent & Upcoming",
                    subtitle = "Tap share to copy SEO and open YouTube"
                )
                Text(
                    text = "See all",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandRed,
                    modifier = Modifier.clickable { onOpenQueueClick() }
                )
            }
        }

        if (posts.isEmpty()) {
            item {
                StudioCard(borderColor = StudioBorder) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No posts yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tap 'Create AI Post' above to generate your first viral YouTube post.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }
        } else {
            items(posts.take(4), key = { it.id }) { post ->
                StudioCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(post.status.label, statusColor(post.status))
                            Text(
                                "${post.format.label} • ${post.privacy.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Text(
                            text = post.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (post.scheduledAtMillis != null) {
                            Text(
                                text = "Scheduled: ${formatTimestamp(post.scheduledAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandSky
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(onClick = { onCopyPost(post) }) {
                                Icon(Icons.Rounded.ContentCopy, "Copy SEO", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onSharePost(post) }) {
                                Icon(Icons.Rounded.Share, "Share to YouTube", tint = BrandRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
