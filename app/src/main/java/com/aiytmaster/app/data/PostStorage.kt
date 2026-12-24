package com.aiytmaster.app.data

import android.content.Context
import com.aiytmaster.app.model.AppLanguage
import com.aiytmaster.app.model.AppSettings
import com.aiytmaster.app.model.ContentFormat
import com.aiytmaster.app.model.PostStatus
import com.aiytmaster.app.model.PrivacyStatus
import com.aiytmaster.app.model.VideoPost
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object PostCodec {

    fun encodePosts(posts: List<VideoPost>): String {
        val array = JSONArray()
        posts.forEach { array.put(postToJson(it)) }
        return array.toString()
    }

    fun decodePosts(raw: String?): List<VideoPost> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(jsonToPost(obj))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun postToJson(post: VideoPost): JSONObject = JSONObject().apply {
        put("id", post.id)
        put("topic", post.topic)
        put("title", post.title)
        put("description", post.description)
        put("tags", JSONArray(post.tags))
        put("hashtags", JSONArray(post.hashtags))
        put("hook", post.hook)
        put("script", post.script)
        put("thumbnailIdea", post.thumbnailIdea)
        put("pinnedComment", post.pinnedComment)
        if (post.videoUri != null) put("videoUri", post.videoUri) else put("videoUri", JSONObject.NULL)
        if (post.videoName != null) put("videoName", post.videoName) else put("videoName", JSONObject.NULL)
        put("format", post.format.name)
        put("privacy", post.privacy.name)
        put("status", post.status.name)
        if (post.scheduledAtMillis != null) put("scheduledAtMillis", post.scheduledAtMillis)
        else put("scheduledAtMillis", JSONObject.NULL)
        put("createdAtMillis", post.createdAtMillis)
        if (post.youtubeVideoId != null) put("youtubeVideoId", post.youtubeVideoId)
        else put("youtubeVideoId", JSONObject.NULL)
        if (post.lastError != null) put("lastError", post.lastError)
        else put("lastError", JSONObject.NULL)
    }

    fun jsonToPost(obj: JSONObject): VideoPost = VideoPost(
        id = obj.optString("id", UUID.randomUUID().toString()),
        topic = obj.optString("topic"),
        title = obj.optString("title"),
        description = obj.optString("description"),
        tags = obj.optJSONArray("tags").toStringList(),
        hashtags = obj.optJSONArray("hashtags").toStringList(),
        hook = obj.optString("hook"),
        script = obj.optString("script"),
        thumbnailIdea = obj.optString("thumbnailIdea"),
        pinnedComment = obj.optString("pinnedComment"),
        videoUri = obj.optNullableString("videoUri"),
        videoName = obj.optNullableString("videoName"),
        format = enumOrDefault(obj.optString("format"), ContentFormat.SHORT),
        privacy = enumOrDefault(obj.optString("privacy"), PrivacyStatus.PUBLIC),
        status = enumOrDefault(obj.optString("status"), PostStatus.DRAFT),
        scheduledAtMillis = if (obj.isNull("scheduledAtMillis")) null else obj.optLong("scheduledAtMillis"),
        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
        youtubeVideoId = obj.optNullableString("youtubeVideoId"),
        lastError = obj.optNullableString("lastError")
    )

    fun encodeSettings(s: AppSettings): String = JSONObject().apply {
        put("geminiApiKey", s.geminiApiKey)
        put("geminiModel", s.geminiModel)
        put("youtubeAccessToken", s.youtubeAccessToken)
        put("youtubeChannelName", s.youtubeChannelName)
        put("language", s.language.name)
        put("defaultPrivacy", s.defaultPrivacy.name)
        put("defaultFormat", s.defaultFormat.name)
        put("autoNotify", s.autoNotify)
    }.toString()

    fun decodeSettings(raw: String?): AppSettings {
        if (raw.isNullOrBlank()) return AppSettings()
        return runCatching {
            val obj = JSONObject(raw)
            AppSettings(
                geminiApiKey = obj.optString("geminiApiKey"),
                geminiModel = obj.optString("geminiModel", "gemini-2.5-flash").ifBlank { "gemini-2.5-flash" },
                youtubeAccessToken = obj.optString("youtubeAccessToken"),
                youtubeChannelName = obj.optString("youtubeChannelName"),
                language = enumOrDefault(obj.optString("language"), AppLanguage.HINGLISH),
                defaultPrivacy = enumOrDefault(obj.optString("defaultPrivacy"), PrivacyStatus.PUBLIC),
                defaultFormat = enumOrDefault(obj.optString("defaultFormat"), ContentFormat.SHORT),
                autoNotify = obj.optBoolean("autoNotify", true)
            )
        }.getOrDefault(AppSettings())
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val value = optString(i)
                if (value.isNotBlank()) add(value)
            }
        }
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(default)
}

class PostStorage(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun loadPosts(): List<VideoPost> {
        val raw = prefs.getString(KEY_POSTS, null)
        if (raw == null) {
            val seeded = samplePosts()
            savePosts(seeded)
            return seeded
        }
        return PostCodec.decodePosts(raw).sortedByDescending { it.createdAtMillis }
    }

    @Synchronized
    fun savePosts(posts: List<VideoPost>) {
        prefs.edit().putString(KEY_POSTS, PostCodec.encodePosts(posts)).commit()
    }

    @Synchronized
    fun upsertPost(post: VideoPost): List<VideoPost> {
        val current = loadPosts().toMutableList()
        val idx = current.indexOfFirst { it.id == post.id }
        if (idx >= 0) current[idx] = post else current.add(0, post)
        val sorted = current.sortedByDescending { it.createdAtMillis }
        savePosts(sorted)
        return sorted
    }

    @Synchronized
    fun getPost(id: String): VideoPost? = loadPosts().firstOrNull { it.id == id }

    @Synchronized
    fun deletePost(id: String): List<VideoPost> {
        val updated = loadPosts().filterNot { it.id == id }
        savePosts(updated)
        return updated
    }

    @Synchronized
    fun loadSettings(): AppSettings = PostCodec.decodeSettings(prefs.getString(KEY_SETTINGS, null))

    @Synchronized
    fun saveSettings(settings: AppSettings) {
        prefs.edit().putString(KEY_SETTINGS, PostCodec.encodeSettings(settings)).commit()
    }

    private fun samplePosts(): List<VideoPost> {
        val now = System.currentTimeMillis()
        return listOf(
            VideoPost(
                id = "sample-short-1",
                topic = "5 Free AI Tools for Students 2026",
                title = "5 Free AI Tools Jo Har Student Ko Pata Hone Chahiye! 🚀 #Shorts",
                description = "Is short mein jaaniye 5 bilkul free AI tools jo assignments, notes aur presentation ko 10x fast bana dete hain. Comment karein aapka favourite tool!",
                tags = listOf("ai tools", "students", "free ai tools", "productivity", "shorts"),
                hashtags = listOf("#Shorts", "#AITools", "#Students", "#TechHindi"),
                hook = "Stop! Agar aap abhi bhi notes haath se bana rahe ho to ye 5 free AI tools miss kar rahe ho...",
                script = "0-3s: Hook\n3-20s: Tool #1 se #3 fast demo\n20-40s: Tool #4 aur #5 bonus\n40-50s: Subscribe & comment CTA",
                thumbnailIdea = "Split screen: Tired student vs glowing AI brain icon + bold yellow text '5 FREE AI'",
                pinnedComment = "Inmein se kaunsa tool pehle try karoge? 1-5 comment mein batao! 👇",
                format = ContentFormat.SHORT,
                privacy = PrivacyStatus.PUBLIC,
                status = PostStatus.DRAFT,
                createdAtMillis = now - 600_000L
            ),
            VideoPost(
                id = "sample-video-2",
                topic = "YouTube Channel Growth Guide 2026",
                title = "0 Se 1000 Subscribers Fast! Complete YouTube Growth Strategy (2026)",
                description = "Naye YouTube channel ko grow karne ka step-by-step roadmap: Hook formula, CTR thumbnail tricks, upload consistency aur AI SEO tips.",
                tags = listOf("youtube growth", "1000 subscribers", "youtube seo", "creator tips"),
                hashtags = listOf("#YouTubeTips", "#GrowOnYouTube", "#CreatorStudio"),
                hook = "90% naye channels pehle 30 din mein ye ek galti kar dete hain...",
                script = "Intro (0:00)\n1. Niche & Hook (1:00)\n2. Thumbnail CTR (3:30)\n3. AI SEO & Scheduling (6:00)\nOutro CTA (8:00)",
                thumbnailIdea = "Red upward graph arrow '0 -> 1K' with surprised creator reaction & dark studio backdrop",
                pinnedComment = "Aapka channel kis niche par hai? Link mat daalna, sirf niche batao — main title idea dunga! 🔥",
                format = ContentFormat.VIDEO,
                privacy = PrivacyStatus.PUBLIC,
                status = PostStatus.SCHEDULED,
                scheduledAtMillis = now + 24L * 60L * 60L * 1000L,
                createdAtMillis = now - 1_200_000L
            )
        )
    }

    companion object {
        const val PREFS_NAME = "ai_yt_master_prefs"
        private const val KEY_POSTS = "posts_json"
        private const val KEY_SETTINGS = "settings_json"
    }
}
