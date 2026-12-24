package com.aiytmaster.app.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ScheduleSend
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aiytmaster.app.MainUiState
import com.aiytmaster.app.model.AppLanguage
import com.aiytmaster.app.model.ContentFormat
import com.aiytmaster.app.model.PrivacyStatus
import com.aiytmaster.app.service.ShareHelper
import com.aiytmaster.app.ui.components.SectionHeader
import com.aiytmaster.app.ui.components.StatusPill
import com.aiytmaster.app.ui.components.StudioCard
import com.aiytmaster.app.ui.components.formatTimestamp
import com.aiytmaster.app.ui.theme.BrandEmerald
import com.aiytmaster.app.ui.theme.BrandGold
import com.aiytmaster.app.ui.theme.BrandRed
import com.aiytmaster.app.ui.theme.BrandSky
import com.aiytmaster.app.ui.theme.StudioBorder
import com.aiytmaster.app.ui.theme.StudioSurfaceHigh
import com.aiytmaster.app.ui.theme.TextMuted
import com.aiytmaster.app.ui.theme.TextPrimary
import com.aiytmaster.app.ui.theme.TextSecondary
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    state: MainUiState,
    onGenerate: (topic: String, format: ContentFormat, language: AppLanguage) -> Unit,
    onSelectTitle: (Int) -> Unit,
    onSavePost: (
        topic: String,
        title: String,
        description: String,
        tags: List<String>,
        hashtags: List<String>,
        hook: String,
        script: String,
        thumbnailIdea: String,
        pinnedComment: String,
        videoUri: String?,
        videoName: String?,
        format: ContentFormat,
        privacy: PrivacyStatus,
        scheduledAtMillis: Long?
    ) -> Unit
) {
    val context = LocalContext.current
    var topic by remember { mutableStateOf("") }
    var format by remember(state.settings.defaultFormat) { mutableStateOf(state.settings.defaultFormat) }
    var language by remember(state.settings.language) { mutableStateOf(state.settings.language) }
    var privacy by remember(state.settings.defaultPrivacy) { mutableStateOf(state.settings.defaultPrivacy) }

    var editableTitle by remember { mutableStateOf("") }
    var editableDescription by remember { mutableStateOf("") }
    var editableTags by remember { mutableStateOf("") }
    var editableHashtags by remember { mutableStateOf("") }
    var hookText by remember { mutableStateOf("") }
    var scriptText by remember { mutableStateOf("") }
    var thumbnailIdea by remember { mutableStateOf("") }
    var pinnedComment by remember { mutableStateOf("") }

    var pickedVideoUri by remember { mutableStateOf<String?>(null) }
    var pickedVideoName by remember { mutableStateOf<String?>(null) }
    var scheduledMillis by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(state.generated, state.selectedTitleIndex) {
        val g = state.generated ?: return@LaunchedEffect
        editableTitle = g.titles.getOrElse(state.selectedTitleIndex) { g.titles.firstOrNull().orEmpty() }
        editableDescription = g.description
        editableTags = g.tags.joinToString(", ")
        editableHashtags = g.hashtags.joinToString(" ")
        hookText = g.hook
        scriptText = g.script
        thumbnailIdea = g.thumbnailIdea
        pinnedComment = g.pinnedComment
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            pickedVideoUri = uri.toString()
            pickedVideoName = queryDisplayName(context, uri) ?: "selected_video.mp4"
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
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
                title = "AI Content Studio",
                subtitle = "Generate viral titles, SEO tags, script & schedule auto-post"
            )
        }

        // Prompt Card
        item {
            StudioCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Video Topic / Idea") },
                        placeholder = { Text("e.g., 5 Best Budget Smartphones under 15000") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        colors = textFieldColors
                    )

                    Text("Format", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ContentFormat.entries.forEach { f ->
                            FilterChip(
                                selected = format == f,
                                onClick = { format = f },
                                label = { Text("${f.label} (${f.aspectLabel})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandRed.copy(alpha = 0.22f),
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }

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

                    Button(
                        onClick = { onGenerate(topic, format, language) },
                        enabled = !state.isGenerating && topic.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (state.isGenerating) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Generating AI Package...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Generate with AI", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Generated Title Options
        if (state.generated != null) {
            item {
                val g = state.generated
                StudioCard(borderColor = BrandGold.copy(alpha = 0.4f)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Pick Best Viral Title", style = MaterialTheme.typography.titleMedium)
                            StatusPill(g.source, BrandGold, dot = false)
                        }
                        g.titles.forEachIndexed { idx, option ->
                            val selected = idx == state.selectedTitleIndex
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectTitle(idx) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) BrandRed.copy(alpha = 0.16f) else StudioSurfaceHigh,
                                border = BorderStroke(1.dp, if (selected) BrandRed else StudioBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, null, tint = BrandRed, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text(option, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Editable Metadata Card
        item {
            StudioCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "Post Metadata & SEO",
                        subtitle = "Edit freely or copy any section"
                    )
                    OutlinedTextField(
                        value = editableTitle,
                        onValueChange = { editableTitle = it.take(100) },
                        label = { Text("Final Title (${editableTitle.length}/100)") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = textFieldColors,
                        trailingIcon = {
                            if (editableTitle.isNotBlank()) {
                                IconButton(onClick = { ShareHelper.copyToClipboard(context, "Title", editableTitle) }) {
                                    Icon(Icons.Rounded.ContentCopy, "Copy Title", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    )
                    OutlinedTextField(
                        value = editableDescription,
                        onValueChange = { editableDescription = it },
                        label = { Text("SEO Description") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        colors = textFieldColors
                    )
                    OutlinedTextField(
                        value = editableTags,
                        onValueChange = { editableTags = it },
                        label = { Text("Tags (comma separated)") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = textFieldColors
                    )
                    OutlinedTextField(
                        value = editableHashtags,
                        onValueChange = { editableHashtags = it },
                        label = { Text("Hashtags") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = textFieldColors
                    )
                }
            }
        }

        // Script / Hook / Thumbnail / Pinned Comment extras
        if (hookText.isNotBlank() || scriptText.isNotBlank() || thumbnailIdea.isNotBlank()) {
            item {
                StudioCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader("Creator Blueprint", "Hook, script outline & thumbnail concept")
                        if (hookText.isNotBlank()) {
                            BlueprintBlock("3-Sec Hook", hookText) {
                                ShareHelper.copyToClipboard(context, "Hook", hookText)
                            }
                        }
                        if (scriptText.isNotBlank()) {
                            BlueprintBlock("Script Outline", scriptText) {
                                ShareHelper.copyToClipboard(context, "Script", scriptText)
                            }
                        }
                        if (thumbnailIdea.isNotBlank()) {
                            BlueprintBlock("Thumbnail Idea", thumbnailIdea) {
                                ShareHelper.copyToClipboard(context, "Thumbnail Idea", thumbnailIdea)
                            }
                        }
                        if (pinnedComment.isNotBlank()) {
                            BlueprintBlock("Pinned Comment", pinnedComment) {
                                ShareHelper.copyToClipboard(context, "Pinned Comment", pinnedComment)
                            }
                        }
                    }
                }
            }
        }

        // Attach Video & Schedule Card
        item {
            StudioCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader("Attach Video & Schedule", "Choose file, privacy and optional auto-post time")

                    OutlinedButton(
                        onClick = { videoPickerLauncher.launch(arrayOf("video/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (pickedVideoUri != null) BrandEmerald else StudioBorder)
                    ) {
                        Icon(
                            Icons.Rounded.VideoFile,
                            null,
                            tint = if (pickedVideoUri != null) BrandEmerald else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            pickedVideoName ?: "Pick Video from Gallery",
                            color = if (pickedVideoUri != null) BrandEmerald else TextPrimary
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrivacyStatus.entries.forEach { p ->
                            FilterChip(
                                selected = privacy == p,
                                onClick = { privacy = p },
                                label = { Text(p.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandSky.copy(alpha = 0.22f),
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            pickDateTime(context) { chosen -> scheduledMillis = chosen }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (scheduledMillis != null) BrandSky else StudioBorder)
                    ) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            null,
                            tint = if (scheduledMillis != null) BrandSky else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            scheduledMillis?.let { "Scheduled: ${formatTimestamp(it)}" } ?: "Set Auto-Post Date & Time",
                            color = if (scheduledMillis != null) BrandSky else TextPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val finalTitle = editableTitle.ifBlank { topic }
                                if (finalTitle.isBlank()) return@OutlinedButton
                                onSavePost(
                                    topic.ifBlank { finalTitle },
                                    finalTitle,
                                    editableDescription,
                                    splitCsv(editableTags),
                                    splitHashtags(editableHashtags),
                                    hookText,
                                    scriptText,
                                    thumbnailIdea,
                                    pinnedComment,
                                    pickedVideoUri,
                                    pickedVideoName,
                                    format,
                                    privacy,
                                    null
                                )
                                topic = ""
                                editableTitle = ""
                                editableDescription = ""
                                editableTags = ""
                                editableHashtags = ""
                                hookText = ""
                                scriptText = ""
                                thumbnailIdea = ""
                                pinnedComment = ""
                                pickedVideoUri = null
                                pickedVideoName = null
                                scheduledMillis = null
                            },
                            enabled = editableTitle.isNotBlank() || topic.isNotBlank(),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Save, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Draft")
                        }

                        Button(
                            onClick = {
                                val finalTitle = editableTitle.ifBlank { topic }
                                val targetTime = scheduledMillis
                                if (finalTitle.isBlank() || targetTime == null) {
                                    pickDateTime(context) { chosen -> scheduledMillis = chosen }
                                    return@Button
                                }
                                onSavePost(
                                    topic.ifBlank { finalTitle },
                                    finalTitle,
                                    editableDescription,
                                    splitCsv(editableTags),
                                    splitHashtags(editableHashtags),
                                    hookText,
                                    scriptText,
                                    thumbnailIdea,
                                    pinnedComment,
                                    pickedVideoUri,
                                    pickedVideoName,
                                    format,
                                    privacy,
                                    targetTime
                                )
                                topic = ""
                                editableTitle = ""
                                editableDescription = ""
                                editableTags = ""
                                editableHashtags = ""
                                hookText = ""
                                scriptText = ""
                                thumbnailIdea = ""
                                pinnedComment = ""
                                pickedVideoUri = null
                                pickedVideoName = null
                                scheduledMillis = null
                            },
                            enabled = editableTitle.isNotBlank() || topic.isNotBlank(),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.ScheduleSend, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Schedule")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun BlueprintBlock(label: String, body: String, onCopy: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = StudioSurfaceHigh,
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = BrandGold)
                Icon(
                    Icons.Rounded.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = TextSecondary,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { onCopy() }
                )
            }
            Text(body, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
        }
    }
}

private fun splitCsv(raw: String): List<String> =
    raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }

private fun splitHashtags(raw: String): List<String> =
    raw.split(Regex("[\\s,]+"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { if (it.startsWith("#")) it else "#$it" }

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

private fun pickDateTime(context: android.content.Context, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1) }
    DatePickerDialog(
        context,
        { _, year, month, day ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    val chosen = Calendar.getInstance().apply {
                        set(year, month, day, hour, minute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onPicked(chosen.timeInMillis)
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                false
            ).show()
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).apply {
        datePicker.minDate = System.currentTimeMillis() - 1_000L
    }.show()
}
