#!/usr/bin/env python3
"""
Fetches 12 Free-Tier Gemini 3.8 Flash TTS studio batch WAVs for «Лапо-Місія»:
Actor Duet "Tato (Achird) + Mama (Voice Design uk-UA)" into a staging folder.
Reads GEMINI_API_KEY from environment (never hardcoded) and spaces calls politely
for Free-Tier rate limits. Zero gTTS fallback!
"""

import base64
import json
import os
import sys
import time
import urllib.error
import urllib.request

DEFAULT_OUT_DIR = "/tmp/lapo_gemini_duet_batches"
API_BASE = "https://generativelanguage.googleapis.com/v1beta"
MODEL = "gemini-3.8-flash-tts"
TATO_VOICE = "Achird"
DEFAULT_MAMA_VOICE = "voice_mnihwxtnvekq"


def ensure_mama_voice(api_key: str) -> str:
    """Uses the project's Ukrainian Voice Design persona or creates one if needed."""
    override = os.environ.get("LAPO_MAMA_VOICE")
    if override:
        return override
    try:
        req = urllib.request.Request(
            f"{API_BASE}/voices/{DEFAULT_MAMA_VOICE}",
            headers={"x-goog-api-key": api_key, "Api-Revision": "2026-05-20"},
            method="GET",
        )
        with urllib.request.urlopen(req, timeout=30) as resp:
            data = json.loads(resp.read().decode("utf-8"))
            if data.get("id"):
                return data["id"]
    except Exception:
        pass

    payload = {
        "store": True,
        "voice": {
            "model": MODEL,
            "type": "prompted",
            "display_name": "LapoMisiya Warm Ukrainian Storyteller",
            "gender": "female",
            "language_code": "uk-UA",
            "prompted": {
                "input": (
                    "A warm, affectionate Ukrainian kindergarten teacher in her early 30s "
                    "with a soft, smiling, soothing voice and crystal-clear native Ukrainian "
                    "pronunciation, speaking gently to a young child."
                )
            },
        },
    }
    req = urllib.request.Request(
        f"{API_BASE}/voices",
        data=json.dumps(payload).encode("utf-8"),
        headers={
            "x-goog-api-key": api_key,
            "Api-Revision": "2026-05-20",
            "Content-Type": "application/json",
        },
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=60) as resp:
        return json.loads(resp.read().decode("utf-8"))["id"]


def post_interaction(api_key: str, payload: dict) -> bytes:
    data = json.dumps(payload).encode("utf-8")
    headers = {
        "x-goog-api-key": api_key,
        "Api-Revision": "2026-05-20",
        "Content-Type": "application/json",
    }
    for attempt in range(4):
        req = urllib.request.Request(f"{API_BASE}/interactions", data=data, headers=headers, method="POST")
        try:
            with urllib.request.urlopen(req, timeout=90) as resp:
                body = json.loads(resp.read().decode("utf-8"))
                for step in reversed(body.get("steps", [])):
                    if step.get("type") == "model_output":
                        for item in reversed(step.get("content", [])):
                            if item.get("type") == "audio" and item.get("data"):
                                return base64.b64decode(item["data"])
                raise RuntimeError("No audio returned in interaction response")
        except urllib.error.HTTPError as e:
            err = e.read().decode("utf-8", errors="replace")
            if e.code == 429 and "requests per day" in err and payload.get("model") == "gemini-3.8-flash-tts":
                payload = dict(payload)
                payload["model"] = "gemini-3.8-flash-lite-tts"
                data = json.dumps(payload).encode("utf-8")
                time.sleep(3)
                continue
            if e.code == 429 and attempt < 3:
                time.sleep(22 * (attempt + 1))
                continue
            raise


def main():
    api_key = os.environ.get("GEMINI_API_KEY") or os.environ.get("GOOGLE_API_KEY")
    if not api_key:
        raise SystemExit("Please export GEMINI_API_KEY first (Free Tier supported).")

    out_dir = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_OUT_DIR
    os.makedirs(out_dir, exist_ok=True)
    mama_voice = ensure_mama_voice(api_key)

    single_batches = [
        ("batch_01_vowels", mama_voice, "soft, clear, warm",
         "Аа. <short pause> Оо. <short pause> Уу. <short pause> Іі. <short pause> Ии. <short pause> Ее. <short pause> Її. <short pause> Яя."),
        ("batch_02_syllables_a", mama_voice, "soft, clear, encouraging",
         "Ма. <short pause> Ба. <short pause> Да. <short pause> Ко. <short pause> То. <short pause> Су. <short pause> Рі. <short pause> Лі. <short pause> Та. <short pause> Ді."),
        ("batch_03_syllables_b", mama_voice, "soft, clear, encouraging",
         "До. <short pause> Ка. <short pause> Ша. <short pause> Ри. <short pause> Со. <short pause> Ва. <short pause> Жа. <short pause> Во. <short pause> Ло. <short pause> Ґа."),
        ("batch_04_words_a", mama_voice, "warm, clear, gentle",
         "Кіт. <short pause> Пес. <short pause> Мак. <short pause> Дім. <short pause> Жук. <short pause> Сир. <short pause> Мед. <short pause> Ліс."),
        ("batch_05_words_b", mama_voice, "warm, clear, gentle",
         "Мама. <short pause> Тато. <short pause> Баба. <short pause> Дідо. <short pause> Каша. <short pause> Риба. <short pause> Сова."),
        ("batch_06_words_c", mama_voice, "warm, clear, gentle",
         "Жаба. <short pause> Вода. <short pause> Коло. <short pause> Їжак. <short pause> Поїзд. <short pause> Ґава. <short pause> Яма."),
        ("batch_07_tato_prompts", TATO_VOICE, "warm, playful, gentle",
         "Допоможи цуценятку переїхати через річку до літери! <short pause> <short pause> <short pause> Дивись, які кульки! Лусни правильну кульку! <short pause> <short pause> <short pause> Потяг вирушає! Причепи правильний вагончик!"),
        ("batch_08_mama_prompts", mama_voice, "warm, gentle, smiling",
         "Ой, хто тут у нас? Давай складемо це слово! <short pause> <short pause> <short pause> Це твій альбом друзів! Натисни на картинку! <short pause> <short pause> <short pause> Подивись уважно, підказка світиться для тебе!"),
        ("batch_09_tato_praises", TATO_VOICE, "cheerful, warm, encouraging",
         "Молодчинка! Так тримати! <short pause> <short pause> <short pause> Ого, як чудово у тебе вийшло!"),
        ("batch_10_mama_praises", mama_voice, "delighted, warm, smiling",
         "Ура! Ти справжня розумничка! <short pause> <short pause> <short pause> Чудова робота, сонечко!"),
    ]

    duet_clips = [
        ("batch_11_duet_prompt_bonus", [
            ("Tato", "warm, cheerful, excited", "Ура, свято!"),
            ("Mama", "smiling, delighted, playful", "Лопай кольорові бульбашки!"),
        ]),
        ("batch_12_duet_praise_5", [
            ("Tato", "warm, proud, joyful", "Лапо-місія виконана!"),
            ("Mama", "affectionate, smiling, proud", "Ми тобою пишаємось!"),
        ]),
    ]

    calls = 0
    for name, voice, style, text in single_batches:
        p = os.path.join(out_dir, f"{name}.wav")
        if os.path.exists(p) and os.path.getsize(p) > 4000:
            continue
        if calls > 0:
            time.sleep(6)
        wav = post_interaction(api_key, {
            "model": MODEL,
            "store": False,
            "input": [{"type": "user_input", "content": [
                {"type": "text", "text": text, "annotations": [{"type": "speech_metadata", "style": style}]}
            ]}],
            "response_format": {"type": "audio"},
            "generation_config": {"speech_config": [{"voice": voice}]},
        })
        open(p, "wb").write(wav)
        calls += 1
        print(f"Saved {name}.wav")

    for name, turns in duet_clips:
        p = os.path.join(out_dir, f"{name}.wav")
        if os.path.exists(p) and os.path.getsize(p) > 4000:
            continue
        if calls > 0:
            time.sleep(6)
        wav = post_interaction(api_key, {
            "model": MODEL,
            "store": False,
            "input": [{"type": "user_input", "content": [
                {"type": "text", "text": t, "annotations": [{"type": "speech_metadata", "speaker": s, "style": st}]}
                for s, st, t in turns
            ]}],
            "response_format": {"type": "audio"},
            "generation_config": {"speech_config": {"speakers": [
                {"speaker": "Tato", "voice": TATO_VOICE},
                {"speaker": "Mama", "voice": mama_voice},
            ]}},
        })
        open(p, "wb").write(wav)
        calls += 1
        print(f"Saved {name}.wav")


if __name__ == "__main__":
    main()
