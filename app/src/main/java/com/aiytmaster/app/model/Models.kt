package com.aiytmaster.app.model

enum class PostStatus(val label: String) {
    DRAFT("Draft"),
    SCHEDULED("Scheduled"),
    UPLOADING("Uploading"),
    POSTED("Posted"),
    FAILED("Failed")
}

enum class PrivacyStatus(val apiValue: String, val label: String) {
    PUBLIC("public", "Public"),
    UNLISTED("unlisted", "Unlisted"),
    PRIVATE("private", "Private")
}

enum class ContentFormat(val label: String, val aspectLabel: String) {
    SHORT("Shorts", "9:16"),
    VIDEO("Long Video", "16:9")
}

enum class AppLanguage(val label: String, val promptHint: String) {
    HINGLISH("Hinglish", "Natural Hinglish (Hindi words written in Roman script mixed with crisp English creator terms)"),
    HINDI("हिन्दी", "Clear conversational Hindi in Devanagari script with engaging YouTube creator tone"),
    ENGLISH("English", "Punchy, high-retention English YouTube creator tone")
}

data class VideoPost(
    val id: String,
    val topic: String,
    val title: String,
    val description: String,
    val tags: List<String> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val hook: String = "",
    val script: String = "",
    val thumbnailIdea: String = "",
    val pinnedComment: String = "",
    val videoUri: String? = null,
    val videoName: String? = null,
    val format: ContentFormat = ContentFormat.SHORT,
    val privacy: PrivacyStatus = PrivacyStatus.PUBLIC,
    val status: PostStatus = PostStatus.DRAFT,
    val scheduledAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val youtubeVideoId: String? = null,
    val lastError: String? = null
) {
    fun fullDescriptionWithHashtags(): String {
        val hashLine = hashtags
            .map { tag -> if (tag.startsWith("#")) tag else "#$tag" }
            .joinToString(" ")
        return if (hashLine.isBlank()) description.trim()
        else "${description.trim()}\n\n$hashLine"
    }

    fun copyableMetadataBlock(): String = buildString {
        appendLine(title.trim())
        appendLine()
        appendLine(fullDescriptionWithHashtags())
        if (tags.isNotEmpty()) {
            appendLine()
            appendLine("Tags: ${tags.joinToString(", ")}")
        }
    }.trim()
}

data class AiGenerationResult(
    val titles: List<String>,
    val description: String,
    val tags: List<String>,
    val hashtags: List<String>,
    val hook: String,
    val script: String,
    val thumbnailIdea: String,
    val pinnedComment: String,
    val source: String
)

data class AppSettings(
    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-2.5-flash",
    val youtubeAccessToken: String = "",
    val youtubeChannelName: String = "",
    val language: AppLanguage = AppLanguage.HINGLISH,
    val defaultPrivacy: PrivacyStatus = PrivacyStatus.PUBLIC,
    val defaultFormat: ContentFormat = ContentFormat.SHORT,
    val autoNotify: Boolean = true
) {
    val isGeminiConfigured: Boolean get() = geminiApiKey.isNotBlank()
    val isYouTubeConnected: Boolean get() = youtubeAccessToken.isNotBlank()
}
