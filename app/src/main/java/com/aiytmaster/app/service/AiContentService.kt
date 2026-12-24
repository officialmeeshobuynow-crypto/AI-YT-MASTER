package com.aiytmaster.app.service

import com.aiytmaster.app.model.AiGenerationResult
import com.aiytmaster.app.model.AppLanguage
import com.aiytmaster.app.model.ContentFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object AiContentService {

    suspend fun generateMetadata(
        topic: String,
        format: ContentFormat,
        language: AppLanguage,
        apiKey: String,
        model: String
    ): Result<AiGenerationResult> = withContext(Dispatchers.IO) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a video topic first."))
        }

        if (apiKey.isBlank()) {
            return@withContext Result.success(generateOffline(cleanTopic, format, language))
        }

        val remote = runCatching {
            callGeminiApi(cleanTopic, format, language, apiKey.trim(), model.ifBlank { "gemini-2.5-flash" })
        }
        remote.fold(
            onSuccess = { Result.success(it) },
            onFailure = { err ->
                // Return error clearly if user explicitly configured a key so they know why it fell back or failed
                Result.failure(err)
            }
        )
    }

    suspend fun testGeminiKey(apiKey: String, model: String): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("API key is empty."))
        }
        runCatching {
            val safeModel = model.ifBlank { "gemini-2.5-flash" }
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent?key=${apiKey.trim()}"
            val payload = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(
                        JSONObject().put("text", "Reply with just: OK")
                    ))
                ))
            }
            val text = postJson(endpoint, payload.toString())
            val root = JSONObject(text)
            val reply = extractCandidateText(root).trim()
            "Connected to $safeModel (${reply.take(24).ifBlank { "OK" }})"
        }
    }

    private fun callGeminiApi(
        topic: String,
        format: ContentFormat,
        language: AppLanguage,
        apiKey: String,
        model: String
    ): AiGenerationResult {
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val formatNote = if (format == ContentFormat.SHORT) {
            "YouTube Short (vertical 9:16, under 60 seconds, fast hook in first 2 seconds)"
        } else {
            "Long-form YouTube video (horizontal 16:9, 6-12 minutes with clear chapter timestamps)"
        }

        val prompt = """
            You are an expert YouTube growth strategist and SEO writer.
            Create high-CTR YouTube packaging for:
            Topic: "$topic"
            Format: $formatNote
            Language style: ${language.promptHint}

            Respond ONLY with valid JSON (no markdown code fences) matching this exact schema:
            {
              "titles": ["title 1 (under 90 chars)", "title 2", "title 3", "title 4"],
              "description": "engaging SEO description with CTA and timestamps if long video",
              "tags": ["tag1", "tag2", "tag3", "tag4", "tag5", "tag6", "tag7", "tag8"],
              "hashtags": ["#Tag1", "#Tag2", "#Tag3", "#Tag4", "#Tag5"],
              "hook": "attention-grabbing opening line for first 3 seconds",
              "script": "concise beat-by-beat script outline",
              "thumbnailIdea": "high-contrast thumbnail visual + max 4 word text overlay",
              "pinnedComment": "engaging question to boost comments"
            }
        """.trimIndent()

        val requestBody = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(
                    JSONObject().put("text", prompt)
                ))
            ))
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.8)
                put("responseMimeType", "application/json")
            })
        }

        val rawResponse = postJson(endpoint, requestBody.toString())
        val root = JSONObject(rawResponse)
        val rawText = extractCandidateText(root)
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val parsed = JSONObject(rawText)
        return AiGenerationResult(
            titles = parsed.optJSONArray("titles").toList().ifEmpty { listOf(topic.take(90)) },
            description = parsed.optString("description", topic),
            tags = parsed.optJSONArray("tags").toList(),
            hashtags = parsed.optJSONArray("hashtags").toList().map { if (it.startsWith("#")) it else "#$it" },
            hook = parsed.optString("hook"),
            script = parsed.optString("script"),
            thumbnailIdea = parsed.optString("thumbnailIdea"),
            pinnedComment = parsed.optString("pinnedComment"),
            source = "Gemini AI ($model)"
        )
    }

    fun generateOffline(
        topic: String,
        format: ContentFormat,
        language: AppLanguage
    ): AiGenerationResult {
        val clean = topic.trim()
        val shortSuffix = if (format == ContentFormat.SHORT) " #Shorts" else ""
        val keywords = clean.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length > 2 }
            .distinct()
            .take(5)

        val baseHashtags = buildList {
            if (format == ContentFormat.SHORT) add("#Shorts")
            add("#YouTube")
            keywords.take(3).forEach { kw ->
                add("#" + kw.replaceFirstChar { it.uppercase() })
            }
            if (language != AppLanguage.ENGLISH) add("#HindiTech") else add("#CreatorTips")
        }.distinct()

        val tags = buildList {
            add(clean.lowercase())
            addAll(keywords)
            add(if (format == ContentFormat.SHORT) "youtube shorts" else "youtube video")
            add(if (language == AppLanguage.ENGLISH) "viral tips" else "viral hindi")
            add("2026 guide")
        }.distinct().take(10)

        return when (language) {
            AppLanguage.HINGLISH -> AiGenerationResult(
                titles = listOf(
                    "$clean — Ye Secret Koi Nahi Batata!$shortSuffix",
                    "Maine Try Kiya $clean (Shocking Result!)$shortSuffix",
                    "$clean: Complete Step-by-Step Guide (2026)$shortSuffix",
                    "Galti Mat Karo! $clean Se Pehle Ye Dekho$shortSuffix"
                ).map { it.take(98) },
                description = if (format == ContentFormat.SHORT) {
                    "$clean ke baare mein sabse useful tips sirf 45 seconds mein! Video pasand aaye to LIKE aur SUBSCRIBE zaroor karein. Comment karke batao next topic kya chahiye!"
                } else {
                    "Is video mein hum $clean ko bilkul easy aur practical tarike se samjhenge.\n\n⏱️ Timestamps:\n00:00 - Hook & Problem\n00:45 - Step-by-Step Demo ($clean)\n03:30 - Common Mistakes to Avoid\n06:00 - Pro Tips & Final Result\n\nAgar video helpful lagi to Like, Share aur Channel ko Subscribe karna mat bhoolna!"
                },
                tags = tags,
                hashtags = baseHashtags,
                hook = "Ruko! Agar aap $clean try karne wale ho to pehle ye 3 second ki baat sun lo...",
                script = if (format == ContentFormat.SHORT) {
                    "0–3s (Hook): Bold problem line about $clean\n3–15s: Fast setup / surprising fact\n15–38s: 3 crisp actionable tips\n38–48s: Result reveal + Subscribe CTA"
                } else {
                    "Intro (0:00): Quick result preview + why $clean matters\nPart 1 (1:00): Exact setup & basics\nPart 2 (3:30): Live walkthrough & tips\nPart 3 (6:00): Biggest mistakes to avoid\nOutro (7:30): Summary + next video tease"
                },
                thumbnailIdea = "Dark high-contrast backdrop, bold yellow/white text 'DON'T MISS THIS' (3-4 words), clean cutout visual of $clean + red arrow.",
                pinnedComment = "Aapka $clean ke baare mein sabse bada question kya hai? Niche comment karo — main sabko reply karunga! 👇",
                source = "Smart Offline AI"
            )

            AppLanguage.HINDI -> AiGenerationResult(
                titles = listOf(
                    "$clean — ये तरीका 99% लोग नहीं जानते!$shortSuffix",
                    "$clean का पूरा सच | आसान गाइड (2026)$shortSuffix",
                    "सिर्फ 1 मिनट में सीखें $clean$shortSuffix",
                    "$clean से पहले यह वीडियो ज़रूर देखें!$shortSuffix"
                ).map { it.take(98) },
                description = if (format == ContentFormat.SHORT) {
                    "इस शॉर्ट वीडियो में जानिए $clean के सबसे काम के टिप्स। वीडियो पसंद आए तो लाइक करें और ऐसे ही वीडियो के लिए चैनल को सब्सक्राइब करें!"
                } else {
                    "इस वीडियो में हमने $clean को बिल्कुल आसान भाषा में समझाया है।\n\n⏱️ समय सूची:\n00:00 - परिचय\n01:00 - $clean की पूरी प्रक्रिया\n04:00 - ज़रूरी सावधानियाँ\n06:30 - निष्कर्ष और टिप्स\n\nवीडियो को लाइक, शेयर और सब्सक्राइब ज़रूर करें!"
                },
                tags = tags,
                hashtags = baseHashtags,
                hook = "रुकिए! $clean के बारे में यह बात शायद ही किसी ने आपको बताई हो...",
                script = "0–3 सेकंड: ज़ोरदार शुरुआत (हुक)\nमध्य भाग: $clean के 3 आसान पॉइंट्स और उदाहरण\nअंत: मुख्य सीख और सब्सक्राइब करने की अपील",
                thumbnailIdea = "गहरे बैकग्राउंड पर चमकदार पीला टेक्स्ट 'ज़रूर देखें' और $clean का साफ़ विज़ुअल।",
                pinnedComment = "आपको $clean का कौन सा पॉइंट सबसे अच्छा लगा? कमेंट में ज़रूर बताएं! 👇",
                source = "Smart Offline AI"
            )

            AppLanguage.ENGLISH -> AiGenerationResult(
                titles = listOf(
                    "I Tried $clean So You Don't Have To!$shortSuffix",
                    "The Real Truth About $clean (2026 Guide)$shortSuffix",
                    "Stop Making This Mistake With $clean$shortSuffix",
                    "$clean Explained in 60 Seconds$shortSuffix"
                ).map { it.take(98) },
                description = if (format == ContentFormat.SHORT) {
                    "Everything you need to know about $clean in under 60 seconds. Hit Like & Subscribe for daily creator tips!"
                } else {
                    "In this complete breakdown, we cover $clean step by step so you can get faster results without the guesswork.\n\n⏱️ Chapters:\n00:00 - The Hook\n00:50 - Core Breakdown ($clean)\n03:45 - Mistakes to Avoid\n06:15 - Action Plan & Final Takeaway\n\nSubscribe for more practical guides every week!"
                },
                tags = tags,
                hashtags = baseHashtags,
                hook = "Most people get $clean completely wrong in the first 10 seconds — here's the fix.",
                script = if (format == ContentFormat.SHORT) {
                    "0–3s: Contrarian hook on $clean\n3–18s: Show the common mistake\n18–42s: Deliver the 3-step fix fast\n42–50s: Loop ending + CTA"
                } else {
                    "Intro (0:00): Payoff tease + stakes\nSection 1 (1:00): The foundation\nSection 2 (3:30): Live example\nSection 3 (6:00): Pro shortcuts\nOutro (7:45): Clear next step"
                },
                thumbnailIdea = "Minimal dark background, bold white/gold 3-word hook, high-contrast subject showing $clean before vs after.",
                pinnedComment = "What's your biggest challenge with $clean? Drop it below and I'll cover it next! 👇",
                source = "Smart Offline AI"
            )
        }
    }

    private fun extractCandidateText(root: JSONObject): String {
        val candidates = root.optJSONArray("candidates")
            ?: throw IllegalStateException("No AI candidates returned.")
        val first = candidates.optJSONObject(0)
            ?: throw IllegalStateException("Empty AI response.")
        val content = first.optJSONObject("content")
            ?: throw IllegalStateException("Missing AI content.")
        val parts = content.optJSONArray("parts")
            ?: throw IllegalStateException("Missing AI parts.")
        return parts.optJSONObject(0)?.optString("text").orEmpty()
    }

    private fun postJson(endpoint: String, jsonBody: String): String {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 35_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
                writer.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty().ifBlank { "HTTP $code" }
                throw IllegalStateException("Gemini API error: $msg")
            }
            return body
        } finally {
            conn.disconnect()
        }
    }

    private fun JSONArray?.toList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val v = optString(i).trim()
                if (v.isNotEmpty()) add(v)
            }
        }
    }
}
