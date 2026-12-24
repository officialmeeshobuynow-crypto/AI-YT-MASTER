# AI YT Master — Android App (Kotlin + Jetpack Compose)

Official Android app for **AI-YT-MASTER** (*YouTube Auto-Post Studio*).

## Features

- **Dashboard**: Track Drafts, Scheduled, Posted, and Video-Ready counts plus live AI/YouTube connection status.
- **AI Content Studio**:
  - Generate viral **Titles**, **SEO Descriptions**, **Tags**, **Hashtags**, **3-sec Hooks**, **Script Outlines**, **Thumbnail Ideas**, and **Pinned Comments**.
  - Supports **Hinglish**, **Hindi**, and **English** for both **Shorts (9:16)** and **Long Videos (16:9)**.
  - Works **out-of-the-box** using built-in **Smart Offline AI**, or connect your own **Gemini API key** in Settings for live Gemini generation.
- **Auto-Post Queue & Scheduler**:
  - Pick local videos from your gallery with persistent read permissions.
  - Schedule posts using Android **WorkManager**.
  - Direct **YouTube Data API v3** resumable upload when an OAuth 2.0 Bearer token (`youtube.upload`, `youtube.readonly`) is added in Settings.
  - **1-Tap Share to YouTube** works immediately even without OAuth (automatically copies title, description & hashtags and opens YouTube).
- **Privacy First**: All API keys/tokens stay strictly on your device in local app preferences (excluded from cloud backup).

## Build & Test

Requirements: **JDK 21**, **Gradle 8.8+**, **Android SDK 35**.

```bash
gradle testDebugUnitTest assembleDebug
```

Debug APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## GitHub Actions Auto-Build

Push to `main` (or trigger manually under **Actions → Build AI YT Master APK**) to automatically build and download `ai-yt-master-debug-apk`.
