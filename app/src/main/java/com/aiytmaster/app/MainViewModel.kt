package com.aiytmaster.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aiytmaster.app.data.PostStorage
import com.aiytmaster.app.model.AiGenerationResult
import com.aiytmaster.app.model.AppLanguage
import com.aiytmaster.app.model.AppSettings
import com.aiytmaster.app.model.ContentFormat
import com.aiytmaster.app.model.PostStatus
import com.aiytmaster.app.model.PrivacyStatus
import com.aiytmaster.app.model.VideoPost
import com.aiytmaster.app.service.AiContentService
import com.aiytmaster.app.service.YouTubeUploadService
import com.aiytmaster.app.worker.AutoPostWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class MainUiState(
    val posts: List<VideoPost> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val isGenerating: Boolean = false,
    val generated: AiGenerationResult? = null,
    val selectedTitleIndex: Int = 0,
    val statusBanner: String? = null,
    val isErrorBanner: Boolean = false,
    val isTestingGemini: Boolean = false,
    val isTestingYouTube: Boolean = false,
    val uploadingPostId: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = PostStorage(application)
    private val _uiState = MutableStateFlow(
        MainUiState(
            posts = storage.loadPosts(),
            settings = storage.loadSettings()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun refreshPosts() {
        _uiState.update { it.copy(posts = storage.loadPosts()) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null, isErrorBanner = false) }
    }

    fun generateWithAi(topic: String, format: ContentFormat, language: AppLanguage) {
        val clean = topic.trim()
        if (clean.isEmpty()) {
            showBanner("Pehle video topic likhein.", isError = true)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, statusBanner = null, isErrorBanner = false) }
            val s = _uiState.value.settings
            val result = AiContentService.generateMetadata(
                topic = clean,
                format = format,
                language = language,
                apiKey = s.geminiApiKey,
                model = s.geminiModel
            )
            result.fold(
                onSuccess = { generated ->
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            generated = generated,
                            selectedTitleIndex = 0,
                            statusBanner = "Generated with ${generated.source}",
                            isErrorBanner = false
                        )
                    }
                },
                onFailure = { err ->
                    // Fall back cleanly to offline generator while telling user why Gemini failed
                    val offline = AiContentService.generateOffline(clean, format, language)
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            generated = offline,
                            selectedTitleIndex = 0,
                            statusBanner = "${err.message ?: "Gemini failed"} — using Smart Offline AI.",
                            isErrorBanner = true
                        )
                    }
                }
            )
        }
    }

    fun selectGeneratedTitle(index: Int) {
        _uiState.update { it.copy(selectedTitleIndex = index) }
    }

    fun savePost(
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
    ) {
        val isScheduled = scheduledAtMillis != null && scheduledAtMillis > System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val post = VideoPost(
            id = id,
            topic = topic.trim(),
            title = title.trim().ifBlank { topic.trim() },
            description = description.trim(),
            tags = tags,
            hashtags = hashtags,
            hook = hook.trim(),
            script = script.trim(),
            thumbnailIdea = thumbnailIdea.trim(),
            pinnedComment = pinnedComment.trim(),
            videoUri = videoUri,
            videoName = videoName,
            format = format,
            privacy = privacy,
            status = if (isScheduled) PostStatus.SCHEDULED else PostStatus.DRAFT,
            scheduledAtMillis = if (isScheduled) scheduledAtMillis else null,
            createdAtMillis = System.currentTimeMillis()
        )
        val updated = storage.upsertPost(post)
        if (isScheduled && scheduledAtMillis != null) {
            AutoPostWorker.schedule(getApplication(), id, scheduledAtMillis)
            showBanner("Auto-post scheduled successfully!")
        } else {
            showBanner("Saved to Drafts!")
        }
        _uiState.update { it.copy(posts = updated, generated = null, selectedTitleIndex = 0) }
    }

    fun cancelSchedule(post: VideoPost) {
        AutoPostWorker.cancel(getApplication(), post.id)
        val updated = storage.upsertPost(post.copy(status = PostStatus.DRAFT, scheduledAtMillis = null))
        _uiState.update { it.copy(posts = updated) }
        showBanner("Schedule canceled — moved to Drafts.")
    }

    fun markPosted(post: VideoPost) {
        AutoPostWorker.cancel(getApplication(), post.id)
        val updated = storage.upsertPost(post.copy(status = PostStatus.POSTED, lastError = null))
        _uiState.update { it.copy(posts = updated) }
        showBanner("Marked as Posted!")
    }

    fun deletePost(postId: String) {
        AutoPostWorker.cancel(getApplication(), postId)
        val updated = storage.deletePost(postId)
        _uiState.update { it.copy(posts = updated) }
        showBanner("Post deleted.")
    }

    fun uploadNow(post: VideoPost) {
        val token = _uiState.value.settings.youtubeAccessToken
        if (token.isBlank()) {
            showBanner("Add YouTube OAuth token in Settings (or use Share to YouTube).", isError = true)
            return
        }
        if (post.videoUri.isNullOrBlank()) {
            showBanner("Attach a video file to this post before uploading.", isError = true)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(uploadingPostId = post.id) }
            val uploading = storage.upsertPost(post.copy(status = PostStatus.UPLOADING, lastError = null))
            _uiState.update { it.copy(posts = uploading) }

            val result = YouTubeUploadService.uploadVideo(getApplication(), post, token)
            result.fold(
                onSuccess = { videoId ->
                    AutoPostWorker.cancel(getApplication(), post.id)
                    val done = storage.upsertPost(
                        post.copy(status = PostStatus.POSTED, youtubeVideoId = videoId, lastError = null)
                    )
                    _uiState.update {
                        it.copy(
                            posts = done,
                            uploadingPostId = null,
                            statusBanner = "Uploaded to YouTube! Video ID: $videoId",
                            isErrorBanner = false
                        )
                    }
                },
                onFailure = { err ->
                    val failed = storage.upsertPost(
                        post.copy(status = PostStatus.FAILED, lastError = err.message)
                    )
                    _uiState.update {
                        it.copy(
                            posts = failed,
                            uploadingPostId = null,
                            statusBanner = err.message ?: "YouTube upload failed.",
                            isErrorBanner = true
                        )
                    }
                }
            )
        }
    }

    fun updateSettings(newSettings: AppSettings) {
        storage.saveSettings(newSettings)
        _uiState.update { it.copy(settings = newSettings) }
        showBanner("Settings saved.")
    }

    fun testGeminiKey(apiKey: String, model: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingGemini = true) }
            val res = AiContentService.testGeminiKey(apiKey, model)
            res.fold(
                onSuccess = { msg ->
                    val updated = _uiState.value.settings.copy(geminiApiKey = apiKey.trim(), geminiModel = model.trim())
                    storage.saveSettings(updated)
                    _uiState.update { it.copy(isTestingGemini = false, settings = updated) }
                    showBanner(msg)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isTestingGemini = false) }
                    showBanner(err.message ?: "Gemini test failed.", isError = true)
                }
            )
        }
    }

    fun verifyYouTubeToken(token: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingYouTube = true) }
            val res = YouTubeUploadService.verifyChannelToken(token)
            res.fold(
                onSuccess = { channelName ->
                    val updated = _uiState.value.settings.copy(
                        youtubeAccessToken = token.trim(),
                        youtubeChannelName = channelName
                    )
                    storage.saveSettings(updated)
                    _uiState.update { it.copy(isTestingYouTube = false, settings = updated) }
                    showBanner("Connected YouTube channel: $channelName")
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isTestingYouTube = false) }
                    showBanner(err.message ?: "YouTube verification failed.", isError = true)
                }
            )
        }
    }

    private fun showBanner(message: String, isError: Boolean = false) {
        _uiState.update { it.copy(statusBanner = message, isErrorBanner = isError) }
    }
}
