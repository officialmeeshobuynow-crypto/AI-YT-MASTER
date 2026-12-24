package com.aiytmaster.app

import com.aiytmaster.app.data.PostCodec
import com.aiytmaster.app.model.AppLanguage
import com.aiytmaster.app.model.AppSettings
import com.aiytmaster.app.model.ContentFormat
import com.aiytmaster.app.model.PostStatus
import com.aiytmaster.app.model.PrivacyStatus
import com.aiytmaster.app.model.VideoPost
import com.aiytmaster.app.service.AiContentService
import com.aiytmaster.app.service.YouTubeUploadService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiYtMasterUnitTest {

    @Test
    fun offlineGeneratorProducesValidTitlesAndHashtagsForAllLanguages() {
        AppLanguage.entries.forEach { lang ->
            ContentFormat.entries.forEach { format ->
                val result = AiContentService.generateOffline("AI Video Editing", format, lang)
                assertEquals(4, result.titles.size)
                assertTrue(result.titles.all { it.isNotBlank() && it.length <= 100 })
                assertTrue(result.description.isNotBlank())
                assertTrue(result.hashtags.all { it.startsWith("#") })
                assertTrue(result.tags.isNotEmpty())
                assertEquals("Smart Offline AI", result.source)
                if (format == ContentFormat.SHORT) {
                    assertTrue(result.hashtags.contains("#Shorts"))
                }
            }
        }
    }

    @Test
    fun postCodecRoundTripPreservesFields() {
        val original = listOf(
            VideoPost(
                id = "post-1",
                topic = "YouTube Automation",
                title = "Top 5 Automation Tips",
                description = "Full guide description",
                tags = listOf("youtube", "automation"),
                hashtags = listOf("#Shorts", "#YouTube"),
                hook = "Stop scrolling!",
                script = "0-3s hook",
                thumbnailIdea = "Red arrow",
                pinnedComment = "Which tip?",
                videoUri = "content://media/video/123",
                videoName = "demo.mp4",
                format = ContentFormat.SHORT,
                privacy = PrivacyStatus.UNLISTED,
                status = PostStatus.SCHEDULED,
                scheduledAtMillis = 1_800_000_000_000L,
                createdAtMillis = 1_700_000_000_000L,
                youtubeVideoId = "abc123",
                lastError = null
            )
        )
        val encoded = PostCodec.encodePosts(original)
        val decoded = PostCodec.decodePosts(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun settingsCodecRoundTripPreservesPreferences() {
        val settings = AppSettings(
            geminiApiKey = "test-key",
            geminiModel = "gemini-2.5-flash",
            youtubeAccessToken = "token-123",
            youtubeChannelName = "Demo Channel",
            language = AppLanguage.HINDI,
            defaultPrivacy = PrivacyStatus.PRIVATE,
            defaultFormat = ContentFormat.VIDEO,
            autoNotify = false
        )
        val encoded = PostCodec.encodeSettings(settings)
        val decoded = PostCodec.decodeSettings(encoded)
        assertEquals(settings, decoded)
    }

    @Test
    fun youtubeMetadataBuilderClampsLongTitleAndSetsPrivacy() {
        val post = VideoPost(
            id = "p2",
            topic = "Fallback",
            title = "A".repeat(150),
            description = "Desc body",
            tags = listOf("one", "two"),
            hashtags = listOf("Shorts", "#AI"),
            privacy = PrivacyStatus.PRIVATE
        )
        val json = YouTubeUploadService.buildMetadataJson(post)
        val snippet = json.getJSONObject("snippet")
        val status = json.getJSONObject("status")

        assertEquals(100, snippet.getString("title").length)
        assertTrue(snippet.getString("description").contains("#Shorts #AI"))
        assertEquals(2, snippet.getJSONArray("tags").length())
        assertEquals("private", status.getString("privacyStatus"))
        assertEquals(false, status.getBoolean("selfDeclaredMadeForKids"))
    }
}
