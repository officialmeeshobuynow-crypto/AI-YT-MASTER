package com.aiytmaster.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aiytmaster.app.service.NotificationHelper
import com.aiytmaster.app.service.ShareHelper
import com.aiytmaster.app.ui.screens.DashboardScreen
import com.aiytmaster.app.ui.screens.QueueScreen
import com.aiytmaster.app.ui.screens.SettingsScreen
import com.aiytmaster.app.ui.screens.StudioScreen
import com.aiytmaster.app.ui.theme.AiYtMasterTheme
import com.aiytmaster.app.ui.theme.BrandEmerald
import com.aiytmaster.app.ui.theme.BrandRed
import com.aiytmaster.app.ui.theme.StudioBg
import com.aiytmaster.app.ui.theme.StudioSurface
import com.aiytmaster.app.ui.theme.StudioSurfaceHigh
import com.aiytmaster.app.ui.theme.TextMuted
import com.aiytmaster.app.ui.theme.TextPrimary

private enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    STUDIO("AI Studio", Icons.Rounded.AutoAwesome),
    QUEUE("Queue", Icons.Rounded.Schedule),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannel(this)
        enableEdgeToEdge()
        setContent {
            AiYtMasterTheme {
                AiYtMasterApp()
            }
        }
    }
}

@Composable
private fun AiYtMasterApp(vm: MainViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearBanner()
    }

    Scaffold(
        containerColor = StudioBg,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = if (state.isErrorBanner) Color(0xFF4A1922) else StudioSurfaceHigh,
                    contentColor = if (state.isErrorBanner) TextPrimary else BrandEmerald
                )
            }
        },
        bottomBar = {
            NavigationBar(containerColor = StudioSurface) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = {
                            if (tab == AppTab.HOME || tab == AppTab.QUEUE) vm.refreshPosts()
                            currentTab = tab
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BrandRed,
                            selectedTextColor = BrandRed,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted,
                            indicatorColor = BrandRed.copy(alpha = 0.14f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .background(StudioBg)
                .padding(innerPadding)
        ) {
            when (currentTab) {
                AppTab.HOME -> DashboardScreen(
                    posts = state.posts,
                    settings = state.settings,
                    onCreateClick = { currentTab = AppTab.STUDIO },
                    onOpenQueueClick = { currentTab = AppTab.QUEUE },
                    onOpenSettingsClick = { currentTab = AppTab.SETTINGS },
                    onSharePost = { ShareHelper.shareToYouTube(context, it) },
                    onCopyPost = {
                        ShareHelper.copyToClipboard(
                            context,
                            "YouTube Metadata",
                            it.copyableMetadataBlock(),
                            "Copied SEO title, description & tags!"
                        )
                    }
                )

                AppTab.STUDIO -> StudioScreen(
                    state = state,
                    onGenerate = vm::generateWithAi,
                    onSelectTitle = vm::selectGeneratedTitle,
                    onSavePost = { topic, title, description, tags, hashtags, hook, script, thumb, comment, uri, name, format, privacy, scheduledAt ->
                        vm.savePost(
                            topic, title, description, tags, hashtags, hook, script, thumb, comment,
                            uri, name, format, privacy, scheduledAt
                        )
                        currentTab = AppTab.QUEUE
                    }
                )

                AppTab.QUEUE -> QueueScreen(
                    posts = state.posts,
                    uploadingPostId = state.uploadingPostId,
                    hasYouTubeToken = state.settings.isYouTubeConnected,
                    onUploadNow = vm::uploadNow,
                    onSharePost = { ShareHelper.shareToYouTube(context, it) },
                    onCopyPost = {
                        ShareHelper.copyToClipboard(
                            context,
                            "YouTube Metadata",
                            it.copyableMetadataBlock(),
                            "Copied SEO title, description & tags!"
                        )
                    },
                    onCancelSchedule = vm::cancelSchedule,
                    onMarkPosted = vm::markPosted,
                    onOpenYouTube = { ShareHelper.openYouTubeVideo(context, it) },
                    onDeletePost = vm::deletePost
                )

                AppTab.SETTINGS -> SettingsScreen(
                    state = state,
                    onSaveSettings = vm::updateSettings,
                    onTestGemini = vm::testGeminiKey,
                    onVerifyYouTube = vm::verifyYouTubeToken
                )
            }
        }
    }
}
