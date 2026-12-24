package com.aiytmaster.app.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CancelScheduleSend
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aiytmaster.app.model.PostStatus
import com.aiytmaster.app.model.VideoPost
import com.aiytmaster.app.ui.components.SectionHeader
import com.aiytmaster.app.ui.components.StatusPill
import com.aiytmaster.app.ui.components.StudioCard
import com.aiytmaster.app.ui.components.formatTimestamp
import com.aiytmaster.app.ui.components.statusColor
import com.aiytmaster.app.ui.theme.BrandEmerald
import com.aiytmaster.app.ui.theme.BrandRed
import com.aiytmaster.app.ui.theme.BrandSky
import com.aiytmaster.app.ui.theme.TextMuted
import com.aiytmaster.app.ui.theme.TextPrimary
import com.aiytmaster.app.ui.theme.TextSecondary

private enum class QueueFilter(val label: String) {
    ALL("All"),
    SCHEDULED("Scheduled"),
    DRAFTS("Drafts"),
    POSTED("Posted")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QueueScreen(
    posts: List<VideoPost>,
    uploadingPostId: String?,
    hasYouTubeToken: Boolean,
    onUploadNow: (VideoPost) -> Unit,
    onSharePost: (VideoPost) -> Unit,
    onCopyPost: (VideoPost) -> Unit,
    onCancelSchedule: (VideoPost) -> Unit,
    onMarkPosted: (VideoPost) -> Unit,
    onOpenYouTube: (String) -> Unit,
    onDeletePost: (String) -> Unit
) {
    var filter by remember { mutableStateOf(QueueFilter.ALL) }

    val filtered = when (filter) {
        QueueFilter.ALL -> posts
        QueueFilter.SCHEDULED -> posts.filter { it.status == PostStatus.SCHEDULED || it.status == PostStatus.UPLOADING }
        QueueFilter.DRAFTS -> posts.filter { it.status == PostStatus.DRAFT || it.status == PostStatus.FAILED }
        QueueFilter.POSTED -> posts.filter { it.status == PostStatus.POSTED }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Auto-Post Queue",
                subtitle = "Manage drafts, scheduled uploads & posted YouTube videos"
            )
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QueueFilter.entries.forEach { tab ->
                    FilterChip(
                        selected = filter == tab,
                        onClick = { filter = tab },
                        label = { Text(tab.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandRed.copy(alpha = 0.22f),
                            selectedLabelColor = TextPrimary
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                StudioCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Nothing in ${filter.label}", style = MaterialTheme.typography.titleMedium)
                        Text("Use the AI Studio tab to create and schedule posts.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { post ->
                val isUploading = uploadingPostId == post.id || post.status == PostStatus.UPLOADING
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

                        Text(post.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)

                        if (post.description.isNotBlank()) {
                            Text(
                                post.fullDescriptionWithHashtags(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!post.videoName.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.VideoFile, null, tint = BrandEmerald, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(post.videoName, style = MaterialTheme.typography.bodySmall, color = BrandEmerald)
                            }
                        }

                        if (post.scheduledAtMillis != null && post.status == PostStatus.SCHEDULED) {
                            Text(
                                "Auto-post at: ${formatTimestamp(post.scheduledAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandSky
                            )
                        }

                        if (!post.lastError.isNullOrBlank()) {
                            Text(
                                post.lastError,
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandRed
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (post.status == PostStatus.POSTED && !post.youtubeVideoId.isNullOrBlank()) {
                                Button(
                                    onClick = { onOpenYouTube(post.youtubeVideoId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open YouTube")
                                }
                            } else {
                                if (hasYouTubeToken && !post.videoUri.isNullOrBlank()) {
                                    Button(
                                        onClick = { onUploadNow(post) },
                                        enabled = !isUploading,
                                        colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (isUploading) {
                                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Uploading...")
                                        } else {
                                            Icon(Icons.Rounded.CloudUpload, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Upload Now")
                                        }
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onSharePost(post) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Share to YT")
                                    }
                                }
                            }

                            IconButton(onClick = { onCopyPost(post) }) {
                                Icon(Icons.Rounded.ContentCopy, "Copy SEO", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                            if (post.status == PostStatus.SCHEDULED) {
                                IconButton(onClick = { onCancelSchedule(post) }) {
                                    Icon(Icons.Rounded.CancelScheduleSend, "Cancel Schedule", tint = BrandSky, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (post.status != PostStatus.POSTED) {
                                IconButton(onClick = { onMarkPosted(post) }) {
                                    Icon(Icons.Rounded.CheckCircle, "Mark Posted", tint = BrandEmerald, modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { onDeletePost(post.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Delete", tint = BrandRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
