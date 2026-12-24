package com.aiytmaster.app.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.aiytmaster.app.model.VideoPost

object ShareHelper {

    fun copyToClipboard(context: Context, label: String, text: String, toastMsg: String = "Copied!") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
    }

    fun shareToYouTube(context: Context, post: VideoPost) {
        copyToClipboard(
            context,
            "YouTube Metadata",
            post.copyableMetadataBlock(),
            toastMsg = "Title & description copied! Ready to paste in YouTube."
        )

        val videoUri = post.videoUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (videoUri != null) {
            val ytIntent = Intent(Intent.ACTION_SEND).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, videoUri)
                putExtra(Intent.EXTRA_SUBJECT, post.title)
                putExtra(Intent.EXTRA_TEXT, post.fullDescriptionWithHashtags())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setPackage("com.google.android.youtube")
            }
            val started = runCatching {
                context.startActivity(ytIntent)
                true
            }.getOrDefault(false)

            if (!started) {
                val chooser = Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "video/*"
                        putExtra(Intent.EXTRA_STREAM, videoUri)
                        putExtra(Intent.EXTRA_SUBJECT, post.title)
                        putExtra(Intent.EXTRA_TEXT, post.fullDescriptionWithHashtags())
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    },
                    "Upload / Share Video"
                )
                context.startActivity(chooser)
            }
        } else {
            val textIntent = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, post.title)
                    putExtra(Intent.EXTRA_TEXT, post.copyableMetadataBlock())
                },
                "Share YouTube Post Details"
            )
            context.startActivity(textIntent)
        }
    }

    fun openYouTubeVideo(context: Context, videoId: String) {
        val url = if (videoId == "uploaded") "https://studio.youtube.com" else "https://youtu.be/$videoId"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
