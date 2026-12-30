#!/usr/bin/env python3
"""24/7 Google Drive -> Gemini AI -> YouTube Auto-Post Pipeline.

Scans a Google Drive folder for unposted videos, generates SEO title/description/tags
with Gemini AI (with a smart offline fallback), uses either a matching custom thumbnail
or an auto-generated 1280x720 thumbnail, uploads to YouTube via Data API v3, and moves
processed files into a `Posted/` subfolder to guarantee zero duplicate uploads.
"""

from __future__ import annotations

import io
import json
import logging
import os
import re
import shutil
import subprocess
import sys
import tempfile
import textwrap
import time
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Any, Optional

import requests
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont

try:
    from google.auth.transport.requests import Request
    from google.oauth2.credentials import Credentials
    from googleapiclient.discovery import build
    from googleapiclient.errors import HttpError
    from googleapiclient.http import MediaFileUpload, MediaIoBaseDownload
except ImportError:  # Allows running pure unit tests without installing Google client libs
    Request = None  # type: ignore
    Credentials = None  # type: ignore
    build = None  # type: ignore
    HttpError = Exception  # type: ignore
    MediaFileUpload = None  # type: ignore
    MediaIoBaseDownload = None  # type: ignore

SCOPES = [
    "https://www.googleapis.com/auth/drive",
    "https://www.googleapis.com/auth/youtube.upload",
    "https://www.googleapis.com/auth/youtube.readonly",
]

IMAGE_EXTENSIONS = {".jpg", ".jpeg", ".png", ".webp"}
NOTE_EXTENSIONS = {".txt", ".json"}
VALID_PRIVACY = {"public", "unlisted", "private"}
THUMBNAIL_MAX_BYTES = 2_000_000
YOUTUBE_TAGS_MAX_CHARS = 480  # Stay safely under YouTube's 500-char combined limit

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(message)s",
)
log = logging.getLogger("ai_yt_master")


@dataclass
class VideoMetadata:
    title: str
    description: str
    tags: list[str]
    hashtags: list[str]
    thumbnail_headline: str
    source: str
    is_short: bool


@dataclass
class VideoInfo:
    width: int = 0
    height: int = 0
    duration_sec: float = 0.0

    @property
    def is_short(self) -> bool:
        return self.height > self.width > 0 and 0 < self.duration_sec <= 180.0


def extract_folder_id(raw: str) -> str:
    """Accept either a bare Drive folder ID or a full Google Drive folder URL."""
    cleaned = (raw or "").strip()
    if not cleaned:
        raise ValueError("DRIVE_FOLDER_ID is empty.")
    match = re.search(r"/folders/([a-zA-Z0-9_-]+)", cleaned)
    if match:
        return match.group(1)
    match = re.search(r"[?&]id=([a-zA-Z0-9_-]+)", cleaned)
    if match:
        return match.group(1)
    return cleaned.split("?")[0].strip("/")


def clean_topic_from_filename(filename: str) -> str:
    stem = Path(filename).stem
    stem = re.sub(r"[_\-]+", " ", stem)
    stem = re.sub(r"\s+", " ", stem).strip()
    return stem or "New YouTube Video"


def trim_tags_to_youtube_limit(tags: list[str], max_total_chars: int = YOUTUBE_TAGS_MAX_CHARS) -> list[str]:
    result: list[str] = []
    seen: set[str] = set()
    used = 0
    for raw in tags:
        tag = re.sub(r"\s+", " ", str(raw)).strip().lstrip("#")
        if not tag or len(tag) > 100:
            continue
        key = tag.lower()
        if key in seen:
            continue
        # Account for comma separator / quoting overhead used by YouTube API
        extra = len(tag) + (2 if " " in tag else 0) + (1 if result else 0)
        if used + extra > max_total_chars:
            break
        result.append(tag)
        seen.add(key)
        used += extra
    return result


def normalize_hashtags(hashtags: list[str], is_short: bool) -> list[str]:
    out: list[str] = []
    seen: set[str] = set()
    candidates = (["#Shorts"] if is_short else []) + list(hashtags)
    for raw in candidates:
        token = re.sub(r"[^a-zA-Z0-9_\u0900-\u097F]", "", str(raw).strip().lstrip("#"))
        if not token:
            continue
        tag = f"#{token}"
        if tag.lower() not in seen:
            out.append(tag)
            seen.add(tag.lower())
        if len(out) >= 6:
            break
    return out


def parse_gemini_json(raw_text: str) -> dict[str, Any]:
    cleaned = raw_text.strip()
    cleaned = re.sub(r"^```(?:json)?\s*", "", cleaned, flags=re.IGNORECASE)
    cleaned = re.sub(r"\s*```$", "", cleaned)
    return json.loads(cleaned)


def build_youtube_body(
    meta: VideoMetadata,
    privacy: str = "unlisted",
    category_id: str = "22",
) -> dict[str, Any]:
    safe_privacy = privacy.strip().lower()
    if safe_privacy not in VALID_PRIVACY:
        safe_privacy = "unlisted"

    title = meta.title.strip()
    if meta.is_short and "#short" not in title.lower():
        if len(title) <= 91:
            title = f"{title} #Shorts"
        else:
            title = f"{title[:91].rstrip()} #Shorts"
    title = title[:100].strip() or "New Video"

    hash_line = " ".join(normalize_hashtags(meta.hashtags, meta.is_short))
    desc = meta.description.strip()
    if hash_line and hash_line.lower() not in desc.lower():
        desc = f"{desc}\n\n{hash_line}".strip()
    desc = desc[:5000]

    tags = list(meta.tags)
    if meta.is_short and all(t.lower() != "shorts" for t in tags):
        tags.insert(0, "shorts")
    safe_tags = trim_tags_to_youtube_limit(tags)

    return {
        "snippet": {
            "title": title,
            "description": desc,
            "tags": safe_tags,
            "categoryId": str(category_id or "22"),
        },
        "status": {
            "privacyStatus": safe_privacy,
            "selfDeclaredMadeForKids": False,
        },
    }


def generate_fallback_metadata(
    filename: str,
    notes: str,
    language: str,
    is_short: bool,
) -> VideoMetadata:
    topic = clean_topic_from_filename(filename)
    if notes.strip():
        first_line = notes.strip().splitlines()[0].strip()
        if 3 <= len(first_line) <= 80:
            topic = first_line

    keywords = [w for w in re.split(r"[^a-zA-Z0-9]+", topic.lower()) if len(w) > 2][:6]
    lang = (language or "hinglish").lower()
    short_tag = " #Shorts" if is_short else ""

    if lang == "hindi":
        title = f"{topic} — पूरी जानकारी आसान भाषा में!{short_tag}"
        desc = (
            f"इस वीडियो में जानिए {topic} से जुड़ी सबसे ज़रूरी बातें।\n"
            "वीडियो पसंद आए तो LIKE और चैनल को SUBSCRIBE ज़रूर करें! कमेंट में अपना सवाल पूछें।"
        )
        hashtags = (["#Shorts"] if is_short else []) + ["#Hindi", "#YouTubeIndia"] + [f"#{k.capitalize()}" for k in keywords[:2]]
        headline = "ज़रूर देखें!" if not is_short else "देखें अभी!"
    elif lang == "english":
        title = f"{topic} — Everything You Need to Know!{short_tag}"
        desc = (
            f"Quick breakdown covering {topic}. "
            "Hit Like & Subscribe for more videos, and drop your questions in the comments!"
        )
        hashtags = (["#Shorts"] if is_short else []) + ["#YouTube", "#Tips"] + [f"#{k.capitalize()}" for k in keywords[:2]]
        headline = " ".join(topic.upper().split()[:3]) or "WATCH NOW"
    else:
        title = f"{topic} — Ye Sabse Important Hai!{short_tag}"
        desc = (
            f"Is video mein dekhiye {topic} ke baare mein sabse useful info.\n"
            "Video pasand aaye to LIKE, SHARE aur SUBSCRIBE zaroor karein! Comment mein apna feedback batao."
        )
        hashtags = (["#Shorts"] if is_short else []) + ["#HindiTech", "#YouTubeIndia"] + [f"#{k.capitalize()}" for k in keywords[:2]]
        headline = " ".join(topic.upper().split()[:3]) or "MUST WATCH"

    tags = trim_tags_to_youtube_limit(
        [topic.lower()] + keywords + (["shorts", "youtube shorts"] if is_short else ["youtube video", "viral"])
    )
    return VideoMetadata(
        title=title[:100],
        description=desc,
        tags=tags,
        hashtags=normalize_hashtags(hashtags, is_short),
        thumbnail_headline=headline[:28],
        source="Fallback SEO Generator",
        is_short=is_short,
    )


def generate_metadata_with_gemini(
    filename: str,
    notes: str,
    language: str,
    is_short: bool,
    api_key: str,
    model: str = "gemini-3.5-flash-lite",
) -> VideoMetadata:
    if not api_key.strip():
        return generate_fallback_metadata(filename, notes, language, is_short)

    lang_hint = {
        "hinglish": "Natural Hinglish (Hindi written in Roman script mixed with crisp English creator terms)",
        "hindi": "Clear engaging Hindi in Devanagari script",
        "english": "Punchy high-retention English YouTube creator tone",
    }.get((language or "hinglish").lower(), "Natural Hinglish (Roman Hindi + English)")

    topic_hint = clean_topic_from_filename(filename)
    fmt = "YouTube Short (vertical 9:16)" if is_short else "Long-form YouTube video (16:9)"
    extra = f"\nExtra creator notes:\n{notes.strip()[:1500]}" if notes.strip() else ""

    prompt = f"""
You are a top YouTube SEO & packaging expert.
Generate metadata for this video:
- File name / topic hint: "{topic_hint}"
- Format: {fmt}
- Language style: {lang_hint}{extra}

Respond ONLY with valid JSON (no markdown code fences) matching:
{{
  "title": "High-CTR YouTube title under 90 characters",
  "description": "Engaging SEO description (2-4 short paragraphs + CTA, no hashtags inside)",
  "tags": ["tag1", "tag2", "tag3", "tag4", "tag5", "tag6", "tag7", "tag8", "tag9", "tag10"],
  "hashtags": ["#Tag1", "#Tag2", "#Tag3", "#Tag4"],
  "thumbnail_headline": "2 TO 4 PUNCHY WORDS IN UPPERCASE"
}}
""".strip()

    endpoint = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
    try:
        resp = requests.post(
            endpoint,
            params={"key": api_key.strip()},
            json={
                "contents": [{"parts": [{"text": prompt}]}],
                "generationConfig": {
                    "temperature": 0.75,
                    "responseMimeType": "application/json",
                },
            },
            timeout=45,
        )
        resp.raise_for_status()
        data = resp.json()
        raw_text = data["candidates"][0]["content"]["parts"][0]["text"]
        parsed = parse_gemini_json(raw_text)
        return VideoMetadata(
            title=str(parsed.get("title") or topic_hint)[:100],
            description=str(parsed.get("description") or f"{topic_hint} - Like & Subscribe!"),
            tags=trim_tags_to_youtube_limit(list(parsed.get("tags") or [])),
            hashtags=normalize_hashtags(list(parsed.get("hashtags") or []), is_short),
            thumbnail_headline=str(parsed.get("thumbnail_headline") or " ".join(topic_hint.upper().split()[:3]))[:32],
            source=f"Gemini AI ({model})",
            is_short=is_short,
        )
    except Exception as exc:
        log.warning("Gemini API failed (%s); falling back to offline SEO generator.", exc)
        return generate_fallback_metadata(filename, notes, language, is_short)


def probe_video_info(video_path: Path) -> VideoInfo:
    if not shutil.which("ffprobe"):
        return VideoInfo()
    try:
        cmd = [
            "ffprobe",
            "-v", "error",
            "-select_streams", "v:0",
            "-show_entries", "stream=width,height:format=duration",
            "-of", "json",
            str(video_path),
        ]
        out = subprocess.check_output(cmd, timeout=20).decode("utf-8", errors="ignore")
        data = json.loads(out)
        streams = data.get("streams") or [{}]
        fmt = data.get("format") or {}
        return VideoInfo(
            width=int(streams[0].get("width") or 0),
            height=int(streams[0].get("height") or 0),
            duration_sec=float(fmt.get("duration") or 0.0),
        )
    except Exception as exc:
        log.warning("ffprobe failed (%s); continuing with filename heuristic.", exc)
        return VideoInfo()


def extract_video_frame(video_path: Path, out_path: Path, duration_sec: float = 0.0) -> bool:
    if not shutil.which("ffmpeg"):
        return False
    seek_sec = max(0.5, min(duration_sec * 0.2, 8.0)) if duration_sec > 0 else 1.5
    try:
        subprocess.check_call(
            [
                "ffmpeg", "-y",
                "-ss", f"{seek_sec:.2f}",
                "-i", str(video_path),
                "-frames:v", "1",
                "-q:v", "2",
                str(out_path),
            ],
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
            timeout=30,
        )
        return out_path.exists() and out_path.stat().st_size > 1000
    except Exception:
        return False


def _load_bold_font(size: int) -> ImageFont.FreeTypeFont | ImageFont.ImageFont:
    candidates = [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
        "/usr/share/fonts/truetype/noto/NotoSansDevanagari-Bold.ttf",
    ]
    for path in candidates:
        if Path(path).exists():
            try:
                return ImageFont.truetype(path, size=size)
            except OSError:
                continue
    return ImageFont.load_default()


def generate_thumbnail(
    output_path: Path,
    headline: str,
    is_short: bool = False,
    frame_path: Optional[Path] = None,
) -> Path:
    """Generate a high-contrast 1280x720 YouTube thumbnail JPEG under 2 MB."""
    width, height = 1280, 720

    if frame_path and frame_path.exists():
        base = Image.open(frame_path).convert("RGB")
        # Cover-crop to 1280x720
        src_ratio = base.width / max(base.height, 1)
        dst_ratio = width / height
        if src_ratio > dst_ratio:
            new_w = int(base.height * dst_ratio)
            left = (base.width - new_w) // 2
            base = base.crop((left, 0, left + new_w, base.height))
        else:
            new_h = int(base.width / dst_ratio)
            top = (base.height - new_h) // 2
            base = base.crop((0, top, base.width, top + new_h))
        base = base.resize((width, height), Image.Resampling.LANCZOS)
        base = base.filter(ImageFilter.GaussianBlur(radius=1.5))
        base = ImageEnhance.Brightness(base).enhance(0.58)
        base = ImageEnhance.Contrast(base).enhance(1.22)
    else:
        # Rich dark studio gradient with subtle crimson accent
        base = Image.new("RGB", (width, height), (14, 15, 22))
        draw_bg = ImageDraw.Draw(base)
        for y in range(height):
            t = y / height
            r = int(14 + 34 * (1 - t))
            g = int(14 + 10 * t)
            b = int(24 + 28 * t)
            draw_bg.line([(0, y), (width, y)], fill=(r, g, b))
        draw_bg.ellipse([-140, -180, 560, 520], fill=(120, 22, 38))
        draw_bg.ellipse([820, 260, 1420, 860], fill=(55, 38, 10))
        base = base.filter(ImageFilter.GaussianBlur(radius=60))

    overlay = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(overlay)

    # Dark vignette strip on bottom-left for razor-sharp headline legibility
    draw.rectangle([0, 0, width, height], fill=(8, 9, 14, 95))
    draw.rectangle([0, 0, 18, height], fill=(255, 45, 70, 255))

    badge_text = "SHORTS" if is_short else "NEW VIDEO"
    badge_font = _load_bold_font(34)
    bbox = draw.textbbox((0, 0), badge_text, font=badge_font)
    text_w = bbox[2] - bbox[0]
    text_h = bbox[3] - bbox[1]
    pad_x, pad_y = 28, 14
    pill_left, pill_top = 72, 68
    pill_right = pill_left + text_w + pad_x * 2
    pill_bottom = pill_top + text_h + pad_y * 2
    draw.rounded_rectangle([pill_left, pill_top, pill_right, pill_bottom], radius=18, fill=(255, 45, 70, 255))
    draw.text((pill_left + pad_x - bbox[0], pill_top + pad_y - bbox[1]), badge_text, font=badge_font, fill=(255, 255, 255, 255))

    text = (headline or "MUST WATCH").strip().upper()[:36]
    wrapped = textwrap.wrap(text, width=14)[:3]
    font_size = 112 if len(wrapped) <= 2 else 90
    title_font = _load_bold_font(font_size)

    y_pos = 210 if len(wrapped) <= 2 else 185
    for idx, line in enumerate(wrapped):
        color = (255, 198, 26, 255) if idx == 0 else (255, 255, 255, 255)
        # Drop shadow
        draw.text((78, y_pos + 7), line, font=title_font, fill=(0, 0, 0, 210))
        draw.text((72, y_pos), line, font=title_font, fill=color)
        y_pos += int(font_size * 1.18)

    # Bottom branding bar
    brand_font = _load_bold_font(28)
    draw.text((72, height - 76), "AI YT MASTER", font=brand_font, fill=(220, 224, 240, 215))

    final = Image.alpha_composite(base.convert("RGBA"), overlay).convert("RGB")
    quality = 92
    while quality >= 55:
        buf = io.BytesIO()
        final.save(buf, format="JPEG", quality=quality, optimize=True)
        if buf.tell() <= THUMBNAIL_MAX_BYTES:
            output_path.write_bytes(buf.getvalue())
            return output_path
        quality -= 10
    final.save(output_path, format="JPEG", quality=50)
    return output_path


def find_matching_sidecar(
    files: list[dict[str, Any]],
    video_name: str,
    extensions: set[str],
) -> Optional[dict[str, Any]]:
    stem = Path(video_name).stem.lower()
    for f in files:
        p = Path(f.get("name", ""))
        if p.stem.lower() == stem and p.suffix.lower() in extensions:
            return f
    return None


def build_google_services():
    client_id = os.environ.get("GOOGLE_CLIENT_ID", "").strip()
    client_secret = os.environ.get("GOOGLE_CLIENT_SECRET", "").strip()
    refresh_token = os.environ.get("GOOGLE_REFRESH_TOKEN", "").strip()
    missing = [
        name
        for name, val in [
            ("GOOGLE_CLIENT_ID", client_id),
            ("GOOGLE_CLIENT_SECRET", client_secret),
            ("GOOGLE_REFRESH_TOKEN", refresh_token),
        ]
        if not val
    ]
    if missing:
        raise RuntimeError(f"Missing required Google OAuth secrets: {', '.join(missing)}")

    creds = Credentials(
        token=None,
        refresh_token=refresh_token,
        token_uri="https://oauth2.googleapis.com/token",
        client_id=client_id,
        client_secret=client_secret,
        scopes=SCOPES,
    )
    creds.refresh(Request())
    drive = build("drive", "v3", credentials=creds, cache_discovery=False)
    youtube = build("youtube", "v3", credentials=creds, cache_discovery=False)
    return drive, youtube


def get_or_create_subfolder(drive, parent_id: str, folder_name: str) -> str:
    safe_name = folder_name.replace("'", "\\'")
    query = (
        f"'{parent_id}' in parents and name = '{safe_name}' "
        "and mimeType = 'application/vnd.google-apps.folder' and trashed = false"
    )
    resp = drive.files().list(q=query, fields="files(id, name)", pageSize=1).execute()
    existing = resp.get("files") or []
    if existing:
        return existing[0]["id"]
    created = drive.files().create(
        body={
            "name": folder_name,
            "mimeType": "application/vnd.google-apps.folder",
            "parents": [parent_id],
        },
        fields="id",
    ).execute()
    return created["id"]


def list_folder_files(drive, folder_id: str) -> list[dict[str, Any]]:
    query = f"'{folder_id}' in parents and trashed = false"
    files: list[dict[str, Any]] = []
    page_token: Optional[str] = None
    while True:
        resp = drive.files().list(
            q=query,
            orderBy="createdTime asc",
            pageSize=100,
            pageToken=page_token,
            fields="nextPageToken, files(id, name, mimeType, size, createdTime, appProperties, description)",
        ).execute()
        files.extend(resp.get("files") or [])
        page_token = resp.get("nextPageToken")
        if not page_token:
            break
    return files


def download_drive_file(drive, file_id: str, dest: Path) -> Path:
    request = drive.files().get_media(fileId=file_id)
    with dest.open("wb") as fh:
        downloader = MediaIoBaseDownload(fh, request, chunksize=8 * 1024 * 1024)
        done = False
        while not done:
            _, done = downloader.next_chunk()
    return dest


def move_file_to_folder(
    drive,
    file_id: str,
    old_parent_id: str,
    new_parent_id: str,
    app_properties: Optional[dict[str, str]] = None,
    description: Optional[str] = None,
) -> None:
    body: dict[str, Any] = {}
    if app_properties:
        body["appProperties"] = app_properties
    if description is not None:
        body["description"] = description
    drive.files().update(
        fileId=file_id,
        addParents=new_parent_id,
        removeParents=old_parent_id,
        body=body or None,
        fields="id, parents",
    ).execute()


def upload_video_to_youtube(youtube, video_path: Path, body: dict[str, Any]) -> str:
    media = MediaFileUpload(str(video_path), chunksize=8 * 1024 * 1024, resumable=True)
    request = youtube.videos().insert(part="snippet,status", body=body, media_body=media)
    response = None
    retries = 0
    while response is None:
        try:
            status, response = request.next_chunk()
            if status:
                log.info("Upload progress: %d%%", int(status.progress() * 100))
        except HttpError as exc:
            if getattr(exc, "resp", None) and exc.resp.status in {500, 502, 503, 504} and retries < 4:
                retries += 1
                wait = 2 ** retries
                log.warning("Transient YouTube HTTP %s — retrying in %ss...", exc.resp.status, wait)
                time.sleep(wait)
                continue
            raise
    return response["id"]


def upload_thumbnail_to_youtube(youtube, video_id: str, thumb_path: Path) -> bool:
    try:
        mime = "image/png" if thumb_path.suffix.lower() == ".png" else "image/jpeg"
        media = MediaFileUpload(str(thumb_path), mimetype=mime, resumable=False)
        youtube.thumbnails().set(videoId=video_id, media_body=media).execute()
        log.info("Custom thumbnail uploaded for video %s", video_id)
        return True
    except Exception as exc:
        log.warning(
            "Thumbnail upload skipped/failed for %s (%s). "
            "(Note: YouTube requires a phone-verified channel for custom thumbnails.)",
            video_id,
            exc,
        )
        return False


def main() -> int:
    raw_folder = os.environ.get("DRIVE_FOLDER_ID", "")
    folder_id = extract_folder_id(raw_folder)
    gemini_key = os.environ.get("GEMINI_API_KEY", "").strip()
    gemini_model = os.environ.get("GEMINI_MODEL", "gemini-3.5-flash-lite").strip() or "gemini-3.5-flash-lite"
    language = os.environ.get("OUTPUT_LANGUAGE", "hinglish").strip().lower()
    privacy = os.environ.get("YOUTUBE_PRIVACY", "unlisted").strip().lower()
    category_id = os.environ.get("YOUTUBE_CATEGORY_ID", "22").strip() or "22"
    max_videos = max(1, int(os.environ.get("MAX_VIDEOS_PER_RUN", "1") or "1"))
    dry_run = os.environ.get("DRY_RUN", "false").strip().lower() in {"1", "true", "yes"}

    output_dir = Path("automation_output")
    output_dir.mkdir(exist_ok=True)
    summary: dict[str, Any] = {
        "dry_run": dry_run,
        "folder_id": folder_id,
        "privacy": privacy,
        "language": language,
        "processed": [],
    }

    drive, youtube = build_google_services()
    posted_folder_id = get_or_create_subfolder(drive, folder_id, "Posted") if not dry_run else ""

    all_files = list_folder_files(drive, folder_id)
    videos = [
        f
        for f in all_files
        if str(f.get("mimeType", "")).startswith("video/")
        and (f.get("appProperties") or {}).get("yt_posted") != "true"
    ]

    if not videos:
        log.info("No new unposted videos found in Drive folder %s.", folder_id)
        (output_dir / "run_summary.json").write_text(json.dumps(summary, indent=2))
        return 0

    log.info("Found %d unposted video(s). Processing up to %d.", len(videos), max_videos)

    for video_file in videos[:max_videos]:
        file_id = video_file["id"]
        file_name = video_file["name"]
        log.info("=== Processing: %s (id=%s) ===", file_name, file_id)

        with tempfile.TemporaryDirectory() as tmpdir:
            tmp = Path(tmpdir)
            local_video = download_drive_file(drive, file_id, tmp / file_name)

            # Optional notes file (.txt or .json) matching video stem
            note_file = find_matching_sidecar(all_files, file_name, NOTE_EXTENSIONS)
            notes_text = ""
            if note_file:
                note_path = download_drive_file(drive, note_file["id"], tmp / note_file["name"])
                notes_text = note_path.read_text(encoding="utf-8", errors="ignore")
                log.info("Loaded sidecar notes: %s", note_file["name"])

            info = probe_video_info(local_video)
            is_short = info.is_short or ("short" in file_name.lower())
            log.info(
                "Video info: %dx%d, %.1fs -> is_short=%s",
                info.width, info.height, info.duration_sec, is_short,
            )

            meta = generate_metadata_with_gemini(
                filename=file_name,
                notes=notes_text,
                language=language,
                is_short=is_short,
                api_key=gemini_key,
                model=gemini_model,
            )
            yt_body = build_youtube_body(meta, privacy=privacy, category_id=category_id)

            # Custom thumbnail sidecar or auto-generated 1280x720 JPEG
            thumb_sidecar = find_matching_sidecar(all_files, file_name, IMAGE_EXTENSIONS)
            if thumb_sidecar:
                thumb_path = download_drive_file(drive, thumb_sidecar["id"], tmp / thumb_sidecar["name"])
                thumb_source = f"custom:{thumb_sidecar['name']}"
            else:
                frame_path = tmp / "frame.jpg"
                has_frame = extract_video_frame(local_video, frame_path, info.duration_sec)
                thumb_path = generate_thumbnail(
                    tmp / f"{Path(file_name).stem}_thumb.jpg",
                    headline=meta.thumbnail_headline,
                    is_short=is_short,
                    frame_path=frame_path if has_frame else None,
                )
                thumb_source = "auto_generated_with_frame" if has_frame else "auto_generated_graphic"

            # Save thumbnail preview copy into workflow artifacts
            preview_copy = output_dir / f"thumb_{Path(file_name).stem}{thumb_path.suffix}"
            shutil.copy2(thumb_path, preview_copy)

            item_report: dict[str, Any] = {
                "drive_file_id": file_id,
                "drive_file_name": file_name,
                "metadata_source": meta.source,
                "thumbnail_source": thumb_source,
                "youtube_body": yt_body,
            }

            if dry_run:
                log.info("[DRY RUN] Would upload '%s' (%s) with thumbnail %s", yt_body["snippet"]["title"], privacy, thumb_source)
                item_report["status"] = "dry_run"
                summary["processed"].append(item_report)
                continue

            video_id = upload_video_to_youtube(youtube, local_video, yt_body)
            log.info("Uploaded to YouTube! Video ID: %s (https://youtu.be/%s)", video_id, video_id)
            thumb_ok = upload_thumbnail_to_youtube(youtube, video_id, thumb_path)

            move_file_to_folder(
                drive,
                file_id=file_id,
                old_parent_id=folder_id,
                new_parent_id=posted_folder_id,
                app_properties={"yt_posted": "true", "yt_video_id": video_id},
                description=f"Posted to YouTube: https://youtu.be/{video_id}",
            )
            if thumb_sidecar:
                move_file_to_folder(drive, thumb_sidecar["id"], folder_id, posted_folder_id)
            if note_file:
                move_file_to_folder(drive, note_file["id"], folder_id, posted_folder_id)

            item_report["status"] = "posted"
            item_report["youtube_video_id"] = video_id
            item_report["youtube_url"] = f"https://youtu.be/{video_id}"
            item_report["thumbnail_uploaded"] = thumb_ok
            summary["processed"].append(item_report)

    (output_dir / "run_summary.json").write_text(json.dumps(summary, indent=2, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
