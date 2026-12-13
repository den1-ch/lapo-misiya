#!/usr/bin/env python3
"""
«Лапо-Місія» (PawReading) — Trailer Generator Pipeline (Draft 360p -> Final 720p)

Zero-dependency Python 3 + Gemini Interactions REST API + ffmpeg:
  • Video:  gemini-omni-1.2-flash (--first-frame from media/trailer/shared/keyframes/)
  • Voice:  gemini-3.8-flash-tts (warm Dad voice `Achird`, natural 1.00x Ukrainian pace)
  • Music:  lyria-3.5 (playful, warm acoustic family instrumental soundtrack)
  • Mix:    ffmpeg xfade 0.35s crossfades, silenceremove, stereo 48kHz, animated Scene 06 title card

Directory layout under media/trailer/:
  shared/
    keyframes/01_valley.jpg .. 06_outro.jpg     — approved 16:9 storybook starting frames
    music/soundtrack.mp3                        — shared Lyria 3.5 soundtrack
    title_card_uk.png                           — crisp RGBA title overlay for Scene 06
  drafts/<version>/
    README.md
    scenes/01_valley.mp4 .. 06_outro.mp4        — 360p draft clips
    tts/<lang>/01_valley.wav .. 06_outro.wav    — Achird voiceover tracks
    preview_<lang>.mp4                          — assembled 360p full trailer
  final/<version>_720p/
    scenes/01_valley.mp4 .. 06_outro.mp4        — 720p final clips (reuses drafts/<version>/tts)
    lapo_misiya_<version>_720p_<lang>.mp4       — assembled 720p master trailer
  .tmp/                                         — gitignored temp trimmed audio files

Usage:
  python3 scripts/generate_trailer.py --version v1_47s --mode draft --dry-run
  python3 scripts/generate_trailer.py --version v1_47s --mode draft --only tts
  python3 scripts/generate_trailer.py --version v1_47s --mode draft --lang uk
  python3 scripts/generate_trailer.py --version v1_47s --mode draft --only video --scene 3 --force
  python3 scripts/generate_trailer.py --version v1_47s --mode draft --only assemble --lang uk
  python3 scripts/generate_trailer.py --version v1_47s --mode final --lang uk
"""

from __future__ import annotations

import argparse
import base64
import concurrent.futures
import json
import os
import shutil
import ssl
import subprocess
import sys
import time
import urllib.error
import urllib.request
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, List, Optional, Sequence

REPO_ROOT = Path(__file__).resolve().parent.parent
TRAILER_ROOT = REPO_ROOT / "media" / "trailer"
API_INTERACTIONS_URL = "https://generativelanguage.googleapis.com/v1beta/interactions"
API_FILES_BASE = "https://generativelanguage.googleapis.com/v1beta"

DEFAULT_VERSION = "v1_53s"
DEFAULT_VOICE = "Achird"

MUSIC_PROMPT = (
    "Warm, joyful, whimsical children's storybook animated film instrumental soundtrack, "
    "around 108 BPM in C major. Bright acoustic ukulele and gentle acoustic guitar strumming, "
    "playful wooden marimba melody, delicate sparkling glockenspiel accents, soft pizzicato strings, "
    "and light cozy shaker percussion. Uplifting, heartwarming, safe and welcoming family atmosphere "
    "with a gentle warm resolving cadence at the end. Strictly instrumental, no vocals, no lyrics, no singing."
)

TTS_STYLE_UK = (
    "native Ukrainian speaker (uk-UA), warm loving father narrating a joyful children's animated trailer, "
    "crystal-clear Ukrainian Bukvar pronunciation with hard non-palatalized consonants before Е and И "
    "and soft Ukrainian glottal Г, smiling, gentle, clear unhurried natural pacing"
)

TTS_STYLE_EN = (
    "warm loving father narrating a joyful children's animated trailer in clear English, "
    "smiling, gentle, reassuring, unhurried natural pacing"
)


@dataclass(frozen=True)
class SceneSpec:
    id: int
    slug: str
    duration_sec: int
    first_frame_rel: str
    video_prompt: str
    subtitles: Dict[str, str]
    tts_text: Dict[str, str]


SCENES: List[SceneSpec] = [
    SceneSpec(
        id=1,
        slug="01_valley",
        duration_sec=9,
        first_frame_rel="media/trailer/shared/keyframes/01_valley.jpg",
        video_prompt=(
            "Use this image as the starting frame. Single continuous unbroken shot, no scene cuts. "
            "Warm hand-painted children's storybook 2D animation in bright morning sunlight. "
            "The golden-caramel puppy Tosia in the sky-blue sunflower bandana stands happily on the daisy-covered hill, "
            "gently waving her raised paw back and forth while her tail wags smoothly and naturally "
            "(no frozen cartoon motion lines) and her cocoa floppy ears bob slightly. She blinks and smiles warmly "
            "without speaking. Colorful butterflies flutter softly across the wildflowers. In the sunlit blue sky, "
            "the three distant hot air balloons and five small colorful balloons drift slowly upward. Across the rolling hills, "
            "the distant red-and-blue toy train chugs gently along the track puffing soft white steam, gentle smoke rises "
            "from the cozy white cottage chimney, and the blue stream sparkles under the rainbow wooden bridge. "
            "Very slow, gentle forward camera drift. Soft peaceful meadow ambience with distant birdsong; "
            "no dialogue, no speech, no music, no text."
        ),
        subtitles={
            "uk": "Знайомтеся — це Тося! З нею діти починають читати українською легко й без сліз.",
            "en": "Meet Tosia! With her, kids start learning to read in Ukrainian easily and without tears.",
        },
        tts_text={
            "uk": "Знайомтеся — це Тося! З нею діти починають читати українською легко й без сліз.",
            "en": "Meet Tosia! With her, kids start learning to read in Ukrainian easily and without tears.",
        },
    ),
    SceneSpec(
        id=2,
        slug="02_bridge",
        duration_sec=10,
        first_frame_rel="media/trailer/shared/keyframes/02_bridge.jpg",
        video_prompt=(
            "Use this image as the starting frame. Single continuous unbroken shot, no scene cuts. "
            "Warm hand-painted children's storybook 2D animation. The red vintage toy pickup truck driven by the smiling "
            "golden-caramel puppy Tosia (wearing her sky-blue sunflower bandana and holding the steering wheel) rolls smoothly "
            "from left to right across the rainbow-planked wooden bridge toward the wooden riverside dock on the right. "
            "The blue block with the crisp white letter 'М' stays steady and clear in the truck bed as it drives closer to "
            "the coral-pink block with the crisp white letter 'А' resting on the right dock. Shimmering golden sparkles glide "
            "smoothly along the glowing rainbow arc connecting the 'М' block to the 'А' block. Soft white puffs, tiny musical notes, "
            "and little pink hearts drift gently behind the exhaust pipe. In the sparkling stream below, the two green frogs on "
            "lily pads blink and bob slightly while the two yellow ducklings paddle gently forward. Distant hot air balloons drift "
            "slowly in the sunny sky. Keep the exact letters 'М' and 'А' razor-sharp and unaltered; do not add any new text or letters. "
            "Gentle subtle camera pan following the truck slightly right. Soft cheerful nature ambience and gentle toy-car hum; "
            "no dialogue, no speech, no music."
        ),
        subtitles={
            "uk": "На Містку звуки самі зливаються у перші склади — із теплим живим озвученням.",
            "en": "On the Syllable Bridge, sounds naturally blend into first syllables with warm, lively narration.",
        },
        tts_text={
            "uk": "На Містку звуки самі зливаються у перші склади́ — із теплим живим озвученням.",
            "en": "On the Syllable Bridge, sounds naturally blend into first syllables with warm, lively narration.",
        },
    ),
    SceneSpec(
        id=3,
        slug="03_balloons",
        duration_sec=7,
        first_frame_rel="media/trailer/shared/keyframes/03_balloons.jpg",
        video_prompt=(
            "Use this image as the starting frame. Single continuous unbroken shot, no scene cuts. "
            "Warm hand-painted children's storybook 2D animation. On the sunny grassy hill at the bottom left, the seated "
            "golden-caramel puppy Tosia in her sky-blue sunflower bandana smiles warmly without speaking, blinks joyfully, "
            "wags her tail gently, and waves her raised paw up toward the sky. All five glossy balloons float and bob smoothly "
            "on their wavy white strings in a gentle breeze: the red heart balloon reading 'МА', the golden star balloon reading 'КО', "
            "the sky-blue cat-shaped balloon reading 'СА', the teal sun-shaped balloon reading 'ТА', and the purple bear-shaped "
            "balloon on the top right (which has no text). Soft golden sparkles twinkle and shimmer brightly around the golden star "
            "balloon 'КО', and gentle warm sunbeams shift subtly across the blue sky as foreground daisies sway in the breeze. "
            "Keep all four syllable labels 'МА', 'КО', 'СА', and 'ТА' completely crisp, readable, and unchanged; do not pop or distort "
            "any balloons and do not add text to the purple bear balloon. Very gentle floating camera drift. Light sunny breeze ambience; "
            "no dialogue, no speech, no music."
        ),
        subtitles={
            "uk": "У небі з кульками малюк тренує слух і весело впізнає знайомі склади.",
            "en": "In the balloon sky, little learners train their ear and happily recognize familiar syllables.",
        },
        tts_text={
            "uk": "У небі з кульками малюк тренує слух і весело впізнає знайомі склади́.",
            "en": "In the balloon sky, little learners train their ear and happily recognize familiar syllables.",
        },
    ),
    SceneSpec(
        id=4,
        slug="04_train",
        duration_sec=9,
        first_frame_rel="media/trailer/shared/keyframes/04_train.jpg",
        video_prompt=(
            "Use this image as the starting frame. Single continuous unbroken shot, no scene cuts. "
            "Warm hand-painted children's storybook 2D animation. The cheerful red-and-blue steam locomotive chugs steadily "
            "forward from right to left along the diagonal railway track toward the bottom-left corner, with its spoked wheels "
            "and metal coupling rods rotating smoothly. Leaning out of the cab window, the golden-caramel puppy Tosia in her "
            "sky-blue sunflower bandana waves her paw happily without speaking while her floppy cocoa ear flutters gently in the breeze. "
            "Soft pastel pink-and-white steam clouds puff rhythmically from the smokestack and trail backward into the sunlit sky. "
            "Bright golden star sparkles pulse and shimmer warmly around the glowing coupling connecting the two colorful wooden wagons, "
            "each displaying a crisp dark-blue sign plaque reading 'МА' and 'МА'. On the distant right hillside, the wooden windmill "
            "blades turn slowly above the golden wheat fields, and foreground sunflowers sway softly in the breeze. Keep both 'МА' "
            "wagon signs completely sharp, legible, and unchanged; do not add any extra text or pop-up objects. Smooth subtle tracking "
            "camera moving gently with the train. Soft rhythmic toy-train chug and gentle breeze ambience; no dialogue, no speech, no music."
        ),
        subtitles={
            "uk": "Складовий потяг поєднує вагончики у справжні слова, що одразу оживають.",
            "en": "The Syllable Train couples wagons together into real words that come alive right away.",
        },
        tts_text={
            "uk": "Складовий потяг поєднує вагончики у справжні слова, що одразу оживають.",
            "en": "The Syllable Train couples wagons together into real words that come alive right away.",
        },
    ),
    SceneSpec(
        id=5,
        slug="05_words_album",
        duration_sec=9,
        first_frame_rel="media/trailer/shared/keyframes/05_words_album.jpg",
        video_prompt=(
            "Use this image as the starting frame. Single continuous unbroken shot, no scene cuts. "
            "Warm hand-painted children's storybook 2D animation. On the sunny lawn on the left, the joyful golden-caramel "
            "puppy Tosia in her sky-blue sunflower bandana hops lightly up and down in celebration with both front paws raised, "
            "tail wagging happily and eyes sparkling without speaking. Colorful paper confetti and tiny golden four-point sparkles "
            "drift and twinkle slowly through the warm sunbeams. On the wooden table in the foreground, the four colorful letter blocks "
            "spelling 'М', 'А', 'М', 'А' stay rock-steady and crisp while the two glowing golden curved syllable arcs underneath "
            "'МА' and 'МА' pulse softly with warm magical light. On the right side of the table, the open illustrated album remains "
            "steady and clear, showing the four animal stickers (cat, owl, fox, lion) on the left page and the two round golden-framed "
            "portraits of smiling Mom and glasses-wearing Dad on the right page. Background cottage sunflowers and green tree leaves sway "
            "gently. Keep the four letters 'М', 'А', 'М', 'А', the animal stickers, and both family portraits completely sharp and "
            "unchanged; do not add or morph any text in the book. Very slow, gentle camera push-in toward the wooden table. "
            "Soft cheerful garden ambience; no dialogue, no speech, no music."
        ),
        subtitles={
            "uk": "Дитина складає слова, збирає наліпки й читає імена рідних із сімейними фото.",
            "en": "Children build words, collect stickers, and even read loved ones' names with family photos.",
        },
        tts_text={
            "uk": "Дитина складає слова, збирає наліпки й читає імена рідних із сімейними фото.",
            "en": "Children build words, collect stickers, and even read loved ones' names with family photos.",
        },
    ),
    SceneSpec(
        id=6,
        slug="06_outro",
        duration_sec=9,
        first_frame_rel="media/trailer/shared/keyframes/06_outro.jpg",
        video_prompt=(
            "Use this image as the starting frame. Single continuous unbroken shot, no scene cuts. "
            "Warm hand-painted children's storybook 2D animation at cozy golden-hour twilight. Keep the camera virtually locked "
            "with only imperceptible gentle breathing motion so the wide open twilight sky on the upper-center and right stays "
            "completely calm, clear, and uncluttered for a title card overlay. On the lower-left grassy hill, the seated "
            "golden-caramel puppy Tosia in her sky-blue sunflower bandana smiles tenderly without speaking, blinks slowly, "
            "wags her tail gently, and waves her raised paw softly. On the far left, thin curls of soft smoke drift lazily from "
            "the white cottage chimney while its warm yellow windows glow steadily. Low in the foreground meadow and over the winding "
            "blue stream and rainbow bridge, tiny golden fireflies drift and blink gently. High in the twilight indigo sky, tiny stars "
            "twinkle softly around the stationary pale-yellow crescent moon in the far top-right corner. Do not let any clouds, birds, "
            "smoke, or objects enter the open right-center twilight sky area; do not generate any text or logos. "
            "Peaceful warm evening cricket and gentle stream ambience; no dialogue, no speech, no music."
        ),
        subtitles={
            "uk": "Повністю офлайн і без реклами. Лапо-Місія — перші кроки до читання з усмішкою!",
            "en": "Completely offline and ad-free. Lapo-Misiya — first steps to reading with a smile!",
        },
        tts_text={
            "uk": "Повністю офлайн і без реклами. Ла́по-Мі́сія — перші кроки до читання з усмішкою!",
            "en": "Completely offline and ad-free. Lapo-Misiya — first steps to reading with a smile!",
        },
    ),
]


def load_api_key() -> Optional[str]:
    """Resolve GEMINI_API_KEY from env, local .env, or scratch key file without ever printing it."""
    env_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if env_key:
        return env_key

    dotenv_path = REPO_ROOT / ".env"
    if dotenv_path.is_file():
        for raw_line in dotenv_path.read_text(encoding="utf-8").splitlines():
            line = raw_line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            k, v = line.split("=", 1)
            if k.strip() == "GEMINI_API_KEY":
                cleaned = v.strip().strip('"').strip("'")
                if cleaned:
                    return cleaned

    scratch_key = Path(os.environ.get("PAWREADING_SCRATCH_DIR", "/tmp/pawreading_scratch")) / ".gemini_key"
    if scratch_key.is_file():
        cleaned = scratch_key.read_text(encoding="utf-8").strip()
        if cleaned:
            return cleaned

    return None


def get_mime_type(file_path: Path) -> str:
    ext = file_path.suffix.lower()
    if ext in (".jpg", ".jpeg"):
        return "image/jpeg"
    if ext == ".png":
        return "image/png"
    if ext == ".webp":
        return "image/webp"
    return "application/octet-stream"


def has_ffmpeg() -> bool:
    return shutil.which("ffmpeg") is not None and shutil.which("ffprobe") is not None


def probe_duration_sec(file_path: Path) -> float:
    out = subprocess.check_output(
        [
            "ffprobe",
            "-v",
            "error",
            "-show_entries",
            "format=duration",
            "-of",
            "default=noprint_wrappers=1:nokey=1",
            str(file_path),
        ],
        text=True,
    ).strip()
    try:
        val = float(out)
        return val if val > 0 else 0.0
    except ValueError:
        return 0.0


def probe_dimensions(file_path: Path) -> tuple[int, int]:
    out = subprocess.check_output(
        [
            "ffprobe",
            "-v",
            "error",
            "-select_streams",
            "v:0",
            "-show_entries",
            "stream=width,height",
            "-of",
            "csv=s=x:p=0",
            str(file_path),
        ],
        text=True,
    ).strip()
    if "x" in out:
        w_s, h_s = out.split("x", 1)
        return int(w_s), int(h_s)
    return 1280, 720


def make_ssl_context() -> ssl.SSLContext:
    if os.path.exists("/etc/ssl/cert.pem"):
        return ssl.create_default_context(cafile="/etc/ssl/cert.pem")
    return ssl.create_default_context()


def post_interaction(api_key: str, payload: dict, timeout_sec: int = 360) -> dict:
    body = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(
        API_INTERACTIONS_URL,
        data=body,
        headers={
            "x-goog-api-key": api_key,
            "Api-Revision": "2026-05-20",
            "Content-Type": "application/json",
        },
        method="POST",
    )
    ctx = make_ssl_context()
    try:
        with urllib.request.urlopen(req, timeout=timeout_sec, context=ctx) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as exc:
        err_text = exc.read().decode("utf-8", errors="replace")[:800]
        raise RuntimeError(f"Gemini Interactions API HTTP {exc.code}: {err_text}") from exc


def extract_media_output(interaction: dict, media_type: str) -> dict:
    """Extract the last model_output content block matching media_type ('video' or 'audio')."""
    # Convenience fallback if API ever returns top-level field
    top_key = f"output_{media_type}"
    if isinstance(interaction.get(top_key), dict):
        return interaction[top_key]

    found: Optional[dict] = None
    for step in interaction.get("steps", []):
        if step.get("type") != "model_output":
            continue
        for item in step.get("content", []):
            if item.get("type") == media_type:
                found = item
    if found is not None:
        return found

    # Fallback: check outputs array if returned in alternate schema
    for item in interaction.get("outputs", []):
        if item.get("type") == media_type:
            found = item
    if found is not None:
        return found

    raise RuntimeError(
        f"No '{media_type}' output found in interaction (status={interaction.get('status')}, "
        f"keys={list(interaction.keys())})."
    )


def download_file_uri(api_key: str, uri: str, out_path: Path) -> None:
    download_url = uri
    if not download_url.startswith("http"):
        clean = uri.lstrip("/")
        download_url = f"{API_FILES_BASE}/{clean}:download?alt=media"
    elif "alt=media" not in download_url:
        sep = "&" if "?" in download_url else "?"
        download_url = f"{download_url}{sep}alt=media"

    req = urllib.request.Request(
        download_url,
        headers={"x-goog-api-key": api_key},
        method="GET",
    )
    ctx = make_ssl_context()
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with urllib.request.urlopen(req, timeout=240, context=ctx) as resp:
        out_path.write_bytes(resp.read())


def generate_scene_video(
    api_key: str,
    scene: SceneSpec,
    resolution: str,
    out_path: Path,
    force: bool,
) -> None:
    if not force and out_path.is_file():
        print(f"[VIDEO] Skip (exists): {out_path}")
        return

    frame_path = REPO_ROOT / scene.first_frame_rel
    img_b64 = base64.b64encode(frame_path.read_bytes()).decode("ascii")
    mime_type = get_mime_type(frame_path)

    print(
        f"[VIDEO] Generating Scene {scene.id} ({scene.duration_sec}s, {resolution}) from {scene.first_frame_rel}...",
        flush=True,
    )
    t0 = time.time()
    interaction = post_interaction(
        api_key,
        {
            "model": "gemini-omni-1.2-flash",
            "input": [
                {
                    "type": "image",
                    "data": img_b64,
                    "mime_type": mime_type,
                },
                {
                    "type": "text",
                    "text": scene.video_prompt,
                },
            ],
            "response_format": {
                "type": "video",
                "aspect_ratio": "16:9",
                "resolution": resolution,
                "duration": f"{scene.duration_sec}s",
            },
        },
        timeout_sec=420,
    )

    video_block = extract_media_output(interaction, "video")
    out_path.parent.mkdir(parents=True, exist_ok=True)
    if video_block.get("data"):
        out_path.write_bytes(base64.b64decode(video_block["data"]))
    elif video_block.get("uri"):
        download_file_uri(api_key, video_block["uri"], out_path)
    else:
        raise RuntimeError(f"Scene {scene.id} returned video block without data or uri.")

    kb = out_path.stat().st_size / 1024
    print(f"[VIDEO] Saved: {out_path} ({kb:.0f} KB, {time.time() - t0:.1f}s)", flush=True)


def generate_voiceover(
    api_key: str,
    scene: SceneSpec,
    lang: str,
    voice: str,
    out_path: Path,
    force: bool,
) -> None:
    if not force and out_path.is_file():
        print(f"[TTS]   Skip (exists): {out_path}")
        return

    text = scene.tts_text[lang]
    style = TTS_STYLE_UK if lang == "uk" else TTS_STYLE_EN
    print(f"[TTS]   Generating Scene {scene.id} ({lang.upper()}, voice={voice})...", flush=True)

    interaction = post_interaction(
        api_key,
        {
            "model": "gemini-3.8-flash-tts",
            "input": [
                {
                    "type": "user_input",
                    "content": [
                        {
                            "type": "text",
                            "text": text,
                            "annotations": [
                                {
                                    "type": "speech_metadata",
                                    "style": style,
                                }
                            ],
                        }
                    ],
                }
            ],
            "response_format": {"type": "audio"},
            "generation_config": {
                "speech_config": [{"voice": voice}],
            },
        },
        timeout_sec=180,
    )

    audio_block = extract_media_output(interaction, "audio")
    if not audio_block.get("data"):
        raise RuntimeError(f"No audio data returned for TTS Scene {scene.id} ({lang}).")

    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_bytes(base64.b64decode(audio_block["data"]))
    dur = probe_duration_sec(out_path) if has_ffmpeg() else 0.0
    print(
        f"[TTS]   Saved: {out_path} ({out_path.stat().st_size / 1024:.0f} KB, raw_dur={dur:.2f}s)",
        flush=True,
    )


def generate_music(api_key: str, out_path: Path, force: bool) -> None:
    if not force and out_path.is_file():
        print(f"[MUSIC] Skip (exists): {out_path}")
        return

    print("[MUSIC] Generating warm storybook soundtrack with lyria-3.5...", flush=True)
    interaction = post_interaction(
        api_key,
        {
            "model": "lyria-3.5",
            "input": MUSIC_PROMPT,
            "response_format": {"type": "audio"},
        },
        timeout_sec=240,
    )

    audio_block = extract_media_output(interaction, "audio")
    if not audio_block.get("data"):
        raise RuntimeError("No audio data returned from lyria-3.5.")

    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_bytes(base64.b64decode(audio_block["data"]))
    print(f"[MUSIC] Saved: {out_path} ({out_path.stat().st_size / 1024:.0f} KB)", flush=True)


def ensure_title_card(lang: str) -> Optional[Path]:
    card_path = TRAILER_ROOT / "shared" / f"title_card_{lang}.png"
    if card_path.is_file():
        return card_path
    swift_script = REPO_ROOT / "scripts" / "render_title_card.swift"
    if lang == "uk" and swift_script.is_file() and shutil.which("swift"):
        print(f"[TITLE] Rendering {card_path} via Swift CoreGraphics...", flush=True)
        subprocess.check_call(["swift", "-module-cache-path", "/tmp/swift_modcache", str(swift_script), str(card_path)])
        return card_path
    return None


def format_srt_timestamp(sec: float) -> str:
    ms_total = max(0, int(round(sec * 1000)))
    hours, rem = divmod(ms_total, 3_600_000)
    minutes, rem = divmod(rem, 60_000)
    seconds, millis = divmod(rem, 1000)
    return f"{hours:02d}:{minutes:02d}:{seconds:02d},{millis:03d}"


def write_srt_subtitles(
    out_video_path: Path,
    cues: List[tuple[float, float, SceneSpec]],
    langs: Sequence[str] = ("uk", "en"),
) -> None:
    stem = out_video_path.stem
    for suffix in ("_uk", "_en"):
        if stem.endswith(suffix):
            stem = stem[: -len(suffix)]
            break
    for srt_lang in langs:
        srt_path = out_video_path.with_name(f"{stem}_{srt_lang}.srt")
        lines: List[str] = []
        for idx, (start_s, end_s, scene) in enumerate(cues, start=1):
            text = scene.subtitles.get(srt_lang) or scene.subtitles.get("uk", "")
            lines.append(f"{idx}")
            lines.append(f"{format_srt_timestamp(start_s)} --> {format_srt_timestamp(end_s)}")
            lines.append(text)
            lines.append("")
        srt_path.write_text("\n".join(lines), encoding="utf-8")
        print(f"[SRT]   Saved: {srt_path}")


def assemble_trailer(
    *,
    scenes_dir: Path,
    tts_dir: Path,
    music_file: Path,
    tmp_dir: Path,
    out_video_path: Path,
    lang: str,
    enable_title_card: bool,
    output_dimensions: Optional[tuple[int, int]] = None,
) -> None:
    video_files = [scenes_dir / f"{s.slug}.mp4" for s in SCENES]
    tts_files = [tts_dir / lang / f"{s.slug}.wav" for s in SCENES]

    missing = [p for p in [*video_files, *tts_files, music_file] if not p.is_file()]
    if missing:
        print("[MIX]   Missing inputs for assembly:")
        for p in missing:
            print(f"        - {p}")
        return

    if not has_ffmpeg():
        print("[MIX]   ffmpeg/ffprobe not found in PATH. Install with: brew install ffmpeg")
        return

    actual_durs = [probe_duration_sec(vf) or float(SCENES[i].duration_sec) for i, vf in enumerate(video_files)]
    src_w, src_h = probe_dimensions(video_files[0])
    out_w, out_h = output_dimensions if output_dimensions else (src_w, src_h)
    fade_sec = 0.35

    scene_starts: List[float] = []
    xfade_offsets: List[float] = []
    cursor = 0.0
    for i, dur in enumerate(actual_durs):
        scene_starts.append(cursor)
        if i < len(actual_durs) - 1:
            offset = cursor + dur - fade_sec
            xfade_offsets.append(offset)
            cursor = offset
        else:
            cursor += dur
    total_video_sec = cursor

    trimmed_dir = tmp_dir / "trimmed_tts" / lang
    trimmed_dir.mkdir(parents=True, exist_ok=True)
    trimmed_items = []

    for i, scene in enumerate(SCENES):
        src = tts_files[i]
        dst = trimmed_dir / f"{scene.slug}.wav"
        subprocess.check_call(
            [
                "ffmpeg",
                "-y",
                "-i",
                str(src),
                "-af",
                "silenceremove=start_periods=1:start_duration=0.05:start_threshold=-40dB:"
                "stop_periods=-1:stop_duration=0.25:stop_threshold=-40dB",
                str(dst),
            ],
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
        )
        dur = probe_duration_sec(dst)
        next_start = scene_starts[i + 1] if i < len(SCENES) - 1 else total_video_sec
        trimmed_items.append(
            {
                "path": dst,
                "duration_sec": dur,
                "scene": scene,
                "start_sec": scene_starts[i],
                "effective_window": next_start - scene_starts[i],
            }
        )

    title_card_path = ensure_title_card(lang) if enable_title_card else None

    args: List[str] = ["ffmpeg", "-y"]
    for vf in video_files:
        args.extend(["-i", str(vf)])
    for item in trimmed_items:
        args.extend(["-i", str(item["path"])])
    args.extend(["-i", str(music_file)])
    if title_card_path and title_card_path.is_file():
        args.extend(["-loop", "1", "-t", f"{total_video_sec:.2f}", "-i", str(title_card_path)])

    filter_parts: List[str] = []
    for i in range(len(video_files)):
        filter_parts.append(
            f"[{i}:v]fps=24,scale={out_w}:{out_h}:flags=lanczos,setsar=1,format=yuv420p,settb=1/24000,setpts=PTS-STARTPTS[sv{i}]"
        )

    prev_v = "sv0"
    for i in range(1, len(video_files)):
        is_last = i == len(video_files) - 1
        next_v = "v_base" if (is_last and title_card_path) else ("vout" if is_last else f"vx{i}")
        filter_parts.append(
            f"[{prev_v}][sv{i}]xfade=transition=fade:duration={fade_sec:.2f}:offset={xfade_offsets[i - 1]:.3f}[{next_v}]"
        )
        prev_v = next_v

    tts_input_start = len(video_files)
    music_idx = tts_input_start + len(trimmed_items)
    title_idx = music_idx + 1

    if title_card_path and title_card_path.is_file():
        title_fade_in_start = scene_starts[-1] + 0.55
        filter_parts.append(
            f"[{title_idx}:v]scale={out_w}:{out_h}:flags=lanczos,format=rgba,"
            f"fade=t=in:st={title_fade_in_start:.2f}:d=0.65:alpha=1[title_ov]"
        )
        filter_parts.append(
            f"[v_base][title_ov]overlay=0:0:enable='gte(t,{title_fade_in_start:.2f})',format=yuv420p[vout]"
        )

    voice_labels: List[str] = []
    subtitle_cues: List[tuple[float, float, SceneSpec]] = []
    for i, item in enumerate(trimmed_items):
        scene: SceneSpec = item["scene"]
        dur = item["duration_sec"]
        start_sec = item["start_sec"]
        eff_win = item["effective_window"]
        lead_in = 0.30 if i == 0 else fade_sec + 0.05
        max_win = max(3.0, eff_win - lead_in - 0.15)
        tempo = min(1.15, dur / max_win) if dur > max_win else 1.0
        delay_ms = round((start_sec + lead_in) * 1000)
        cue_start = delay_ms / 1000.0
        cue_end = min(total_video_sec - 0.05, cue_start + (dur / tempo) + 0.25)
        subtitle_cues.append((cue_start, cue_end, scene))
        tempo_filter = f"atempo={tempo:.3f}," if tempo > 1.02 else ""
        headroom = eff_win - lead_in - (dur / tempo)
        print(
            f"[MIX]   Scene {scene.id} (win {eff_win:.2f}s): TTS={dur:.2f}s | tempo={tempo:.2f}x | "
            f"start={delay_ms / 1000:.2f}s | tail_breath={headroom:.2f}s"
        )
        label = f"a_v{i + 1}"
        voice_labels.append(f"[{label}]")
        filter_parts.append(
            f"[{tts_input_start + i}:a]{tempo_filter}aresample=48000,aformat=channel_layouts=stereo,"
            f"adelay={delay_ms}|{delay_ms},volume=1.10[{label}]"
        )

    fade_out_start = max(0.0, total_video_sec - 2.8)
    filter_parts.append(
        f"[{music_idx}:a]atrim=0:{total_video_sec:.2f},aresample=48000,aformat=channel_layouts=stereo,"
        f"afade=t=in:st=0:d=1.0,afade=t=out:st={fade_out_start:.2f}:d=2.8,volume=0.20[mus]"
    )
    filter_parts.append(
        f"{''.join(voice_labels)}[mus]amix=inputs={len(trimmed_items) + 1}:duration=longest:"
        f"dropout_transition=0:normalize=0,alimiter=limit=0.95[aout]"
    )

    out_video_path.parent.mkdir(parents=True, exist_ok=True)
    args.extend(
        [
            "-filter_complex",
            ";".join(filter_parts),
            "-map",
            "[vout]",
            "-map",
            "[aout]",
            "-c:v",
            "libx264",
            "-preset",
            "medium",
            "-crf",
            "20",
            "-pix_fmt",
            "yuv420p",
            "-c:a",
            "aac",
            "-ar",
            "48000",
            "-ac",
            "2",
            "-b:a",
            "192k",
            "-t",
            f"{total_video_sec:.2f}",
            "-movflags",
            "+faststart",
            str(out_video_path),
        ]
    )

    print(f"[MIX]   Assembling {out_video_path} ({out_w}x{out_h}, {total_video_sec:.2f}s, {fade_sec}s xfade)...", flush=True)
    subprocess.check_call(args)
    mb = out_video_path.stat().st_size / (1024 * 1024)
    print(f"[MIX]   Done: {out_video_path} ({mb:.2f} MB)")
    write_srt_subtitles(out_video_path, subtitle_cues, langs=("uk", "en"))


def parse_args(argv: Sequence[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Lapo-Misiya Trailer Generator Pipeline")
    parser.add_argument("--version", default=DEFAULT_VERSION, help=f"Version folder name (default: {DEFAULT_VERSION})")
    parser.add_argument("--mode", choices=["draft", "final"], default="draft", help="draft=360p, final=720p")
    parser.add_argument("--only", choices=["all", "video", "tts", "music", "assemble"], default="all")
    parser.add_argument("--lang", choices=["uk", "en", "both"], default="uk")
    parser.add_argument("--scene", default="", help="Comma-separated scene IDs, e.g. 1,3,6")
    parser.add_argument("--voice", default=DEFAULT_VOICE, help=f"TTS voice name (default: {DEFAULT_VOICE})")
    parser.add_argument("--force", action="store_true", help="Overwrite cached files")
    parser.add_argument("--dry-run", action="store_true", help="Validate inputs and print cost estimate without API calls")
    parser.add_argument("--no-title-card", action="store_true", help="Disable Scene 06 title card overlay")
    return parser.parse_args(argv)


def main(argv: Sequence[str]) -> int:
    opts = parse_args(argv)
    resolution = "720p" if opts.mode == "final" else "360p"
    langs = ["uk", "en"] if opts.lang == "both" else [opts.lang]

    if opts.scene.strip():
        wanted_ids = {int(x.strip()) for x in opts.scene.split(",") if x.strip()}
        selected_scenes = [s for s in SCENES if s.id in wanted_ids]
    else:
        selected_scenes = list(SCENES)

    if not selected_scenes:
        print("[ERROR] No matching scenes selected.", file=sys.stderr)
        return 1

    draft_dir = TRAILER_ROOT / "drafts" / opts.version
    target_dir = (
        TRAILER_ROOT / "final" / f"{opts.version}_{resolution}"
        if opts.mode == "final"
        else draft_dir
    )
    scenes_dir = target_dir / "scenes"
    tts_dir = draft_dir / "tts"
    music_file = TRAILER_ROOT / "shared" / "music" / "soundtrack.mp3"
    tmp_dir = TRAILER_ROOT / ".tmp"

    for s in selected_scenes:
        fp = REPO_ROOT / s.first_frame_rel
        if not fp.is_file():
            print(f"[ERROR] Missing keyframe image: {fp}", file=sys.stderr)
            return 1

    per_sec = 0.070 if resolution == "720p" else 0.023
    uncached_video_sec = sum(
        s.duration_sec
        for s in selected_scenes
        if opts.force or not (scenes_dir / f"{s.slug}.mp4").is_file()
    )
    est_video = uncached_video_sec * per_sec if opts.only in ("all", "video") else 0.0
    est_music = 0.08 if (opts.only in ("all", "music") and (opts.force or not music_file.is_file())) else 0.0
    uncached_tts = sum(
        1
        for lang in langs
        for s in selected_scenes
        if opts.force or not (tts_dir / lang / f"{s.slug}.wav").is_file()
    )
    est_tts = 0.01 if (opts.only in ("all", "tts") and uncached_tts > 0) else 0.0
    est_total = est_video + est_music + est_tts

    api_key = load_api_key()
    title_card = TRAILER_ROOT / "shared" / f"title_card_{langs[0]}.png"

    print(f"=== Лапо-Місія Trailer Pipeline ({opts.version}) ===")
    print(f"Mode: {opts.mode} ({resolution}) | Only: {opts.only} | Lang: {opts.lang} | Voice: {opts.voice}")
    print(f"Scenes Dir: {scenes_dir}")
    print(f"TTS Dir:    {tts_dir}")
    print(f"Music File: {music_file}")
    print(f"Title Card: {title_card} ({'ENABLED' if not opts.no_title_card else 'DISABLED'})")
    scene_summary = ", ".join(f"{s.id}({s.duration_sec}s)" for s in selected_scenes)
    total_raw = sum(s.duration_sec for s in selected_scenes)
    print(f"Scenes: {scene_summary} | Total raw: {total_raw}s | Uncached video: {uncached_video_sec}s")
    print(
        f"API Key: {'PRESENT' if api_key else 'MISSING (set GEMINI_API_KEY or .env)'} | "
        f"ffmpeg: {'AVAILABLE' if has_ffmpeg() else 'MISSING'}"
    )
    print(f"Estimated API cost for uncached assets: ~${est_total:.2f}")

    if opts.dry_run:
        print("\n[DRY-RUN] Validation passed. No API calls made.")
        return 0

    if opts.only != "assemble" and not api_key:
        print("[ERROR] GEMINI_API_KEY is required for generation.", file=sys.stderr)
        return 1

    if opts.only in ("all", "tts"):
        assert api_key is not None
        for lang in langs:
            for s in selected_scenes:
                generate_voiceover(
                    api_key,
                    s,
                    lang,
                    opts.voice,
                    tts_dir / lang / f"{s.slug}.wav",
                    opts.force,
                )

    if opts.only in ("all", "music"):
        assert api_key is not None
        generate_music(api_key, music_file, opts.force)

    if opts.only in ("all", "video"):
        assert api_key is not None
        with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
            futures = [
                pool.submit(
                    generate_scene_video,
                    api_key,
                    s,
                    resolution,
                    scenes_dir / f"{s.slug}.mp4",
                    opts.force,
                )
                for s in selected_scenes
            ]
            for fut in futures:
                fut.result()

    if opts.only in ("all", "assemble"):
        for lang in langs:
            out_name = (
                f"lapo_misiya_{opts.version}_1080p_{lang}.mp4"
                if opts.mode == "final"
                else f"preview_{lang}.mp4"
            )
            assemble_trailer(
                scenes_dir=scenes_dir,
                tts_dir=tts_dir,
                music_file=music_file,
                tmp_dir=tmp_dir,
                out_video_path=target_dir / out_name,
                lang=lang,
                enable_title_card=not opts.no_title_card,
                output_dimensions=(1920, 1080) if opts.mode == "final" else None,
            )

    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
