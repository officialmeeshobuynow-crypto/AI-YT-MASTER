# AI-YT-MASTER — 24/7 Drive → Gemini AI → YouTube Auto-Post

Fully automated pipeline that runs every **30 minutes** on **GitHub Actions** (even when your phone is off):

1. Scans a Google Drive folder for unposted videos
2. Detects **Shorts (9:16)** vs **Long Videos (16:9)** via `ffprobe`
3. Generates high-CTR **Title, SEO Description, Tags & Hashtags** using **Gemini AI** (Hinglish, Hindi, or English)
4. Uploads either your matching custom thumbnail (`<video_name>.jpg/.png`) or an auto-generated **1280×720 HD thumbnail**
5. Uploads to **YouTube Data API v3** and moves processed files to **`Posted/`** on Drive (zero duplicates!)

👉 **Setup Guide (Hinglish):** [automation/SETUP_GUIDE_HINGLISH.md](automation/SETUP_GUIDE_HINGLISH.md)

## Quick File Map
- [automation/auto_post.py](automation/auto_post.py) — Main Drive → Gemini → YouTube pipeline
- [automation/get_refresh_token.py](automation/get_refresh_token.py) — One-time permanent OAuth refresh token helper
- [automation/test_auto_post.py](automation/test_auto_post.py) — Unit tests (`pytest`)
- [.github/workflows/drive-to-youtube.yml](.github/workflows/drive-to-youtube.yml) — 24/7 cron workflow + manual `dry_run` test mode

*(Android companion app code is on the `android-app` branch / PR #1.)*
