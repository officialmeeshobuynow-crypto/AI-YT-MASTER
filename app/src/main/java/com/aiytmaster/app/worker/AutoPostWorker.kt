package com.aiytmaster.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.aiytmaster.app.data.PostStorage
import com.aiytmaster.app.model.PostStatus
import com.aiytmaster.app.service.NotificationHelper
import com.aiytmaster.app.service.YouTubeUploadService
import java.util.concurrent.TimeUnit

class AutoPostWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val postId = inputData.getString(KEY_POST_ID) ?: return Result.failure()
        val storage = PostStorage(applicationContext)
        val settings = storage.loadSettings()
        val post = storage.getPost(postId) ?: return Result.success()

        // If user has OAuth token and video attached, attempt real background YouTube upload
        if (settings.isYouTubeConnected && !post.videoUri.isNullOrBlank()) {
            storage.upsertPost(post.copy(status = PostStatus.UPLOADING, lastError = null))
            val uploadResult = YouTubeUploadService.uploadVideo(
                context = applicationContext,
                post = post,
                accessToken = settings.youtubeAccessToken
            )
            return uploadResult.fold(
                onSuccess = { videoId ->
                    storage.upsertPost(
                        post.copy(
                            status = PostStatus.POSTED,
                            youtubeVideoId = videoId,
                            lastError = null
                        )
                    )
                    if (settings.autoNotify) {
                        NotificationHelper.showPostNotification(
                            applicationContext,
                            postId.hashCode(),
                            "Uploaded to YouTube!",
                            "\"${post.title}\" is now live (${post.privacy.label})."
                        )
                    }
                    Result.success()
                },
                onFailure = { err ->
                    val reason = err.message ?: "Upload failed"
                    storage.upsertPost(post.copy(status = PostStatus.FAILED, lastError = reason))
                    if (settings.autoNotify) {
                        NotificationHelper.showPostNotification(
                            applicationContext,
                            postId.hashCode(),
                            "Auto-upload failed",
                            "Tap to open AI YT Master and post \"${post.title}\" manually. Reason: $reason"
                        )
                    }
                    Result.failure()
                }
            )
        } else {
            // No OAuth token or no video attached: keep ready and fire posting reminder notification
            storage.upsertPost(
                post.copy(
                    status = PostStatus.DRAFT,
                    lastError = "Ready for 1-tap Share to YouTube (no OAuth token or video file attached)."
                )
            )
            if (settings.autoNotify) {
                NotificationHelper.showPostNotification(
                    applicationContext,
                    postId.hashCode(),
                    "Time to post on YouTube!",
                    "\"${post.title}\" is ready. Tap to copy SEO & share straight to YouTube."
                )
            }
            return Result.success()
        }
    }

    companion object {
        const val KEY_POST_ID = "post_id"

        fun schedule(context: Context, postId: String, scheduledAtMillis: Long) {
            val delayMillis = (scheduledAtMillis - System.currentTimeMillis()).coerceAtLeast(10_000L)
            val request = OneTimeWorkRequestBuilder<AutoPostWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_POST_ID to postId))
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                uniqueName(postId),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancel(context: Context, postId: String) {
            WorkManager.getInstance(context).cancelUniqueWork(uniqueName(postId))
        }

        private fun uniqueName(postId: String) = "yt_autopost_$postId"
    }
}
