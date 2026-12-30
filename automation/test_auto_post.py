from pathlib import Path

from PIL import Image

from auto_post import (
    THUMBNAIL_MAX_BYTES,
    YOUTUBE_TAGS_MAX_CHARS,
    VideoMetadata,
    build_youtube_body,
    extract_folder_id,
    find_matching_sidecar,
    generate_fallback_metadata,
    generate_thumbnail,
    parse_gemini_json,
    trim_tags_to_youtube_limit,
)


def test_extract_folder_id_supports_url_and_raw_id():
    assert extract_folder_id("1AbC_dEf-12345") == "1AbC_dEf-12345"
    assert (
        extract_folder_id("https://drive.google.com/drive/folders/1XyZ9988_abC?usp=sharing")
        == "1XyZ9988_abC"
    )
    assert extract_folder_id("https://drive.google.com/open?id=9988_folderID") == "9988_folderID"


def test_build_youtube_body_enforces_limits_and_shorts():
    meta = VideoMetadata(
        title="A" * 130,
        description="Watch this awesome clip!",
        tags=["tag " + str(i) for i in range(100)],
        hashtags=["Shorts", "#AI", "YouTube"],
        thumbnail_headline="WOW",
        source="test",
        is_short=True,
    )
    body = build_youtube_body(meta, privacy="invalid_value", category_id="22")
    snippet = body["snippet"]
    status = body["status"]

    assert len(snippet["title"]) <= 100
    assert snippet["title"].endswith("#Shorts")
    assert "#Shorts" in snippet["description"]
    assert status["privacyStatus"] == "unlisted"
    assert status["selfDeclaredMadeForKids"] is False
    assert sum(len(t) for t in snippet["tags"]) <= YOUTUBE_TAGS_MAX_CHARS


def test_trim_tags_deduplicates_and_strips_hashes():
    tags = trim_tags_to_youtube_limit(["#AI", "ai", "YouTube Tips", "youtube tips", "Coding"])
    assert tags == ["AI", "YouTube Tips", "Coding"]


def test_parse_gemini_json_handles_markdown_fences():
    raw = '```json\n{"title": "Test Title", "tags": ["a", "b"]}\n```'
    parsed = parse_gemini_json(raw)
    assert parsed["title"] == "Test Title"
    assert parsed["tags"] == ["a", "b"]


def test_fallback_metadata_languages():
    for lang in ("hinglish", "hindi", "english"):
        meta = generate_fallback_metadata("best_ai_tools_2026.mp4", "", lang, is_short=True)
        assert len(meta.title) <= 100
        assert meta.hashtags[0] == "#Shorts"
        assert meta.tags
        assert meta.thumbnail_headline


def test_find_matching_sidecar_case_insensitive():
    files = [
        {"id": "1", "name": "My_Video.mp4"},
        {"id": "2", "name": "my_video.JPG"},
        {"id": "3", "name": "my_video.txt"},
    ]
    img = find_matching_sidecar(files, "My_Video.mp4", {".jpg", ".png"})
    note = find_matching_sidecar(files, "My_Video.mp4", {".txt"})
    assert img is not None and img["id"] == "2"
    assert note is not None and note["id"] == "3"


def test_generate_thumbnail_creates_valid_1280x720_jpeg(tmp_path: Path):
    out = tmp_path / "thumb.jpg"
    generate_thumbnail(out, headline="5 FREE AI TOOLS", is_short=False)
    assert out.exists()
    assert out.stat().st_size <= THUMBNAIL_MAX_BYTES
    with Image.open(out) as img:
        assert img.size == (1280, 720)
        assert img.format == "JPEG"
