package com.aiytmaster.app.service

import android.content.Context
import android.net.Uri
import com.aiytmaster.app.model.VideoPost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object YouTubeUploadService {

    /**
     * Pure helper to build a valid YouTube Data API v3 videos.insert metadata JSON payload.
     */
    fun buildMetadataJson(post: VideoPost): JSONObject {
        val safeTitle = post.title.trim().take(100).ifBlank { post.topic.trim().take(100).ifBlank { "New Video" } }
        val safeDescription = post.fullDescriptionWithHashtags().take(5000)
        val safeTags = post.tags
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(25)

        val snippet = JSONObject().apply {
            put("title", safeTitle)
            put("description", safeDescription)
            if (safeTags.isNotEmpty()) {
                put("tags", JSONArray(safeTags))
            }
            // Category 22 = People & Blogs (broad default for creators)
            put("categoryId", "22")
        }

        val status = JSONObject().apply {
            put("privacyStatus", post.privacy.apiValue)
            put("selfDeclaredMadeForKids", false)
        }

        return JSONObject().apply {
            put("snippet", snippet)
            put("status", status)
        }
    }

    suspend fun verifyChannelToken(accessToken: String): Result<String> = withContext(Dispatchers.IO) {
        val token = accessToken.trim()
        if (token.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("YouTube OAuth token is empty."))
        }
        runCatching {
            val url = URL("https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                val code = conn.responseCode
                val body = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
                if (code !in 200..299) {
                    throw IllegalStateException("YouTube API error ($code): ${extractErrorMessage(body)}")
                }
                val items = JSONObject(body).optJSONArray("items")
                val first = items?.optJSONObject(0)
                    ?: throw IllegalStateException("No YouTube channel found on this account.")
                first.optJSONObject("snippet")?.optString("title").orEmpty().ifBlank { "Connected Channel" }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun uploadVideo(
        context: Context,
        post: VideoPost,
        accessToken: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val token = accessToken.trim()
        if (token.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("YouTube OAuth token not configured in Settings."))
        }
        val uriString = post.videoUri
            ?: return@withContext Result.failure(IllegalStateException("No video file attached to this post."))

        runCatching {
            val uri = Uri.parse(uriString)
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(uri) ?: "video/mp4"
            val fileLength = contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            val metadataJson = buildMetadataJson(post).toString()

            // Step 1: Initiate YouTube resumable upload session
            val initUrl = URL("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status")
            val initConn = (initUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 30_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("X-Upload-Content-Type", mimeType)
                if (fileLength > 0) {
                    setRequestProperty("X-Upload-Content-Length", fileLength.toString())
                }
            }

            val uploadUrl = try {
                OutputStreamWriter(initConn.outputStream, Charsets.UTF_8).use {
                    it.write(metadataJson)
                    it.flush()
                }
                val code = initConn.responseCode
                if (code !in 200..299) {
                    val err = readStream(initConn.errorStream)
                    throw IllegalStateException("Upload init failed ($code): ${extractErrorMessage(err)}")
                }
                initConn.getHeaderField("Location")
                    ?: throw IllegalStateException("YouTube did not return a resumable upload Location URL.")
            } finally {
                initConn.disconnect()
            }

            // Step 2: Stream video bytes to resumable upload URL
            val uploadConn = (URL(uploadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                doOutput = true
                connectTimeout = 25_000
                readTimeout = 180_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", mimeType)
                if (fileLength > 0) {
                    setFixedLengthStreamingMode(fileLength)
                } else {
                    setChunkedStreamingMode(256 * 1024)
                }
            }

            try {
                contentResolver.openInputStream(uri)?.use { input ->
                    uploadConn.outputStream.use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                } ?: throw IllegalStateException("Could not open the selected video file.")

                val code = uploadConn.responseCode
                val body = readStream(if (code in 200..299) uploadConn.inputStream else uploadConn.errorStream)
                if (code !in 200..299) {
                    throw IllegalStateException("Video upload failed ($code): ${extractErrorMessage(body)}")
                }
                JSONObject(body).optString("id").ifBlank { "uploaded" }
            } finally {
                uploadConn.disconnect()
            }
        }
    }

    private fun readStream(stream: java.io.InputStream?): String =
        stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()

    private fun extractErrorMessage(body: String): String =
        runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull().orEmpty().ifBlank { body.take(180).ifBlank { "Unknown error" } }
}
