# 🚀 24/7 Automatic Setup Guide (Google Drive → Gemini AI → YouTube)

Is setup ke baad aap bas apne **Google Drive folder** mein video upload karein — har **30 minute** mein GitHub Actions automatically:
1. Naya video Drive se uthayega
2. **Shorts (`9:16`) ya Long Video (`16:9`)** detect karega
3. **Gemini AI** se proper **Title, SEO Description, Tags & Hashtags** banayega
4. Agar same naam ki image (`video.jpg` / `video.png`) folder mein hai to **wohi custom thumbnail** lagayega — warna automatically **1280×720 HD thumbnail** generate karke upload karega
5. **YouTube** par upload karke video ko Drive ke **`Posted/`** subfolder mein move kar dega (taaki kabhi duplicate post na ho!)

---

## Step 1: Google Cloud API Enable Karein (Free)
1. [Google Cloud Console](https://console.cloud.google.com/) kholein → ek naya Project banayein (e.g. `ai-yt-master`).
2. **APIs & Services → Library** mein jaakar ye **2 APIs Enable** karein:
   - **Google Drive API**
   - **YouTube Data API v3**
3. **OAuth consent screen** → **External** select karein → App name `AI YT Master`, apna email daalein → **Test users** mein **apna YouTube Google email** zaroor add karein!
   *(Tip: Agar app "Testing" mode mein rakhenge to refresh token 7 din baad expire ho sakta hai. "Publish App" kar dene se permanent chalega — sirf apne account par warning screen par "Advanced → Continue" click karna hoga.)*
4. **Credentials → Create Credentials → OAuth client ID**:
   - Application type: **Web application** (agar OAuth Playground use kar rahe hain, Redirect URI add karein: `https://developers.google.com/oauthplayground`) — ya **Desktop app** (agar Python script use kar rahe hain).
   - **`Client ID`** aur **`Client Secret`** copy kar lein.

---

## Step 2: Permanent `GOOGLE_REFRESH_TOKEN` Nikalein

### Method A (Phone Browser — No PC needed!)
1. [Google OAuth 2.0 Playground](https://developers.google.com/oauthplayground) kholein.
2. Top-right ⚙️ **Settings** icon click karein → **Use your own OAuth credentials** ON karein → apna **Client ID** aur **Client Secret** paste karein.
3. Left side scopes box mein ye 3 URLs ek-ek karke add karein:
   - `https://www.googleapis.com/auth/drive`
   - `https://www.googleapis.com/auth/youtube.upload`
   - `https://www.googleapis.com/auth/youtube.readonly`
4. **Authorize APIs** click karein → apne YouTube Google account se login karke **Allow** karein.
5. **Exchange authorization code for tokens** dabayein → **`refresh_token`** copy kar lein!

### Method B (PC / Termux)
```bash
pip install google-auth-oauthlib
python3 automation/get_refresh_token.py
```

---

## Step 3: Drive Folder ID & Gemini Key Lein
- **Google Drive Folder ID:** Drive mein ek folder banayein (e.g. `YouTube_Queue`). Browser mein uska URL dekhein:
  `https://drive.google.com/drive/folders/1AbC_XYZ...` → `/folders/` ke baad wala ID copy karein (ya poora URL bhi paste kar sakte hain!).
- **Gemini API Key (Free):** [Google AI Studio](https://aistudio.google.com/app/apikey) se API key banayein.

---

## Step 4: GitHub Secrets Add Karein
Apne repo **`officialmeeshobuynow-crypto/AI-YT-MASTER`** par jaayein:
**Settings → Secrets and variables → Actions → New repository secret**

Ye **5 Secrets** add karein:
| Secret Name | Kya Paste Karein |
| :--- | :--- |
| `GOOGLE_CLIENT_ID` | Step 1 ka Client ID |
| `GOOGLE_CLIENT_SECRET` | Step 1 ka Client Secret |
| `GOOGLE_REFRESH_TOKEN` | Step 2 ka Refresh Token |
| `DRIVE_FOLDER_ID` | Step 3 ka Drive Folder ID (ya URL) |
| `GEMINI_API_KEY` | Step 3 ki Gemini API Key |

### Optional Repository Variables (**Variables** tab)
- `OUTPUT_LANGUAGE`: `hinglish` (default), `hindi`, ya `english`
- `YOUTUBE_PRIVACY`: `unlisted` (default safe), `public`, ya `private`
- `MAX_VIDEOS_PER_RUN`: `1` (default — YouTube free quota ~6 uploads/day)

---

## Step 5: Test & Start 24/7 Auto-Post!
1. Is PR ko **`main`** branch mein **Merge** karein *(cron schedule sirf `main` branch par automatically chalta hai)*.
2. Drive folder mein 1 video daalein. *(Optional: extra context ke liye same naam ki `.txt` file ya custom thumbnail ke liye same naam ki `.jpg`/`.png` file saath mein daal sakte hain!)*
3. Repo → **Actions → Drive to YouTube Auto-Post → Run workflow**:
   - Pehle **`dry_run = true`** se test karein — Artifacts mein generated thumbnail + title/description/tags dekh sakte hain!
   - Sab sahi lage to **`dry_run = false`** run karein (aur public post ke liye `YOUTUBE_PRIVACY = public` set kar dein).
4. Uske baad har **30 minute** mein ye 24/7 automatically chalta rahega!

> **Note:** Custom thumbnail upload ke liye aapka YouTube channel **phone-verified** hona chahiye (YouTube Studio → Settings → Channel → Feature eligibility). Agar verified nahi hoga to video phir bhi upload ho jayega, sirf thumbnail step skip ho kar log mein warning aa jayegi.
