#!/usr/bin/env python3
"""
LexiFlow C1-C2 Local Batch 3D Art Generator
-------------------------------------------
Generates unique 512x512 Pixar/DreamWorks-style WebP illustrations directly into
`d:\\ENGAPP\\app\\src\\main\\assets\\art\\` using your GEMINI_API_KEY or OPENAI_API_KEY,
and updates `artAssetKey` inside `seed_c1_c2.json` after every image (crash-safe resume).

Usage:
  python tools/generate_all_art.py --provider gemini --band 1 --limit 50
  python tools/generate_all_art.py --provider openai --limit 100 --delay 1.0
  python tools/generate_all_art.py --provider gemini
"""
from __future__ import annotations

import argparse
import base64
import io
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path
from typing import Optional

from PIL import Image

REPO_ROOT = Path(__file__).resolve().parent.parent
SEED_PATH = REPO_ROOT / "app" / "src" / "main" / "assets" / "seed_c1_c2.json"
ART_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "art"


def slugify(term: str) -> str:
    s = term.lower().strip()
    s = re.sub(r"[^a-z0-9]+", "_", s)
    s = re.sub(r"_+", "_", s).strip("_")
    return f"art_{s[:48]}"


def post_json(url: str, payload: dict, headers: dict, timeout: int = 90) -> dict:
    data = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=data,
        headers={"Content-Type": "application/json", **headers},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def generate_with_gemini(api_key: str, prompt: str) -> bytes:
    # Try Imagen 3 first; fall back to Gemini 2.5 Flash Image
    imagen_url = f"https://generativelanguage.googleapis.com/v1beta/models/imagen-3.0-generate-002:predict?key={api_key}"
    imagen_payload = {
        "instances": [{"prompt": prompt}],
        "parameters": {"sampleCount": 1, "aspectRatio": "1:1"},
    }
    try:
        resp = post_json(imagen_url, imagen_payload, {})
        b64 = resp["predictions"][0]["bytesBase64Encoded"]
        return base64.b64decode(b64)
    except urllib.error.HTTPError as err:
        if err.code not in (400, 403, 404):
            body = err.read().decode("utf-8", errors="replace")[:260]
            raise RuntimeError(f"Imagen HTTP {err.code}: {body}") from err

    flash_url = f"https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-image:generateContent?key={api_key}"
    flash_payload = {
        "contents": [{"role": "user", "parts": [{"text": prompt}]}],
        "generationConfig": {"responseModalities": ["IMAGE"]},
    }
    resp = post_json(flash_url, flash_payload, {})
    parts = resp["candidates"][0]["content"]["parts"]
    for p in parts:
        inline = p.get("inlineData") or p.get("inline_data")
        if inline and inline.get("data"):
            return base64.b64decode(inline["data"])
    raise RuntimeError("No image returned by Gemini Flash Image.")


def generate_with_openai(api_key: str, prompt: str) -> bytes:
    url = "https://api.openai.com/v1/images/generations"
    payload = {"model": "gpt-image-1", "prompt": prompt, "size": "1024x1024"}
    resp = post_json(url, payload, {"Authorization": f"Bearer {api_key}"})
    item = resp["data"][0]
    if item.get("b64_json"):
        return base64.b64decode(item["b64_json"])
    if item.get("url"):
        with urllib.request.urlopen(item["url"], timeout=60) as img_resp:
            return img_resp.read()
    raise RuntimeError("No image data returned by OpenAI.")


def save_square_webp(raw_bytes: bytes, dest: Path, size: int = 512, quality: int = 80) -> None:
    with Image.open(io.BytesIO(raw_bytes)) as im:
        im = im.convert("RGB")
        w, h = im.size
        side = min(w, h)
        im = im.crop(((w - side) // 2, (h - side) // 2, (w + side) // 2, (h + side) // 2))
        im = im.resize((size, size), Image.Resampling.LANCZOS)
        im.save(dest, "WEBP", quality=quality, method=6)


def main() -> int:
    parser = argparse.ArgumentParser(description="Batch-generate offline 3D Pixar WebP art for LexiFlow C1-C2.")
    parser.add_argument("--provider", choices=["gemini", "openai"], default="gemini")
    parser.add_argument("--band", type=int, default=0, help="Knowledge Map band 1..10 (0 = all bands).")
    parser.add_argument("--limit", type=int, default=0, help="Max images to generate in this run (0 = unlimited).")
    parser.add_argument("--delay", type=float, default=1.5, help="Seconds to wait between API calls.")
    parser.add_argument("--overwrite", action="store_true", help="Regenerate even if art_*.webp already exists.")
    args = parser.parse_args()

    api_key = os.getenv("GEMINI_API_KEY" if args.provider == "gemini" else "OPENAI_API_KEY", "").strip()
    if not api_key:
        env_var = "GEMINI_API_KEY" if args.provider == "gemini" else "OPENAI_API_KEY"
        print(f"ERROR: Set environment variable {env_var} first.", file=sys.stderr)
        return 1

    ART_DIR.mkdir(parents=True, exist_ok=True)
    seed = json.loads(SEED_PATH.read_text(encoding="utf-8"))
    entries = sorted(seed["entries"], key=lambda e: e.get("frequencyRank", 9999))

    def in_band(entry: dict) -> bool:
        if args.band <= 0:
            return True
        rank = entry.get("frequencyRank", 9999)
        lo = (args.band - 1) * 100 + 1
        hi = args.band * 100
        return lo <= rank <= hi

    generated = 0
    for entry in entries:
        if not in_band(entry):
            continue
        term = entry["term"]
        key = entry.get("artAssetKey") or slugify(term)
        dest = ART_DIR / f"{key}.webp"
        if dest.exists() and dest.stat().st_size > 1000 and not args.overwrite:
            if not entry.get("artAssetKey"):
                entry["artAssetKey"] = key
            continue

        prompt = entry.get("imagePrompt") or (
            f"Vibrant stylized 3D animated movie illustration, Pixar/DreamWorks quality, depicting '{term}' "
            f"({entry.get('definitionEn', '')}). {entry.get('visualMetaphor', '')}. "
            "Warm cinematic volumetric lighting, square 1:1 framing, strictly no text, no letters, no words, no logos."
        )

        print(f"[{generated + 1}] Generating #{entry.get('frequencyRank')} '{term}' -> {dest.name} ...", flush=True)
        try:
            raw = generate_with_gemini(api_key, prompt) if args.provider == "gemini" else generate_with_openai(api_key, prompt)
            save_square_webp(raw, dest)
            entry["artAssetKey"] = key
            SEED_PATH.write_text(json.dumps(seed, ensure_ascii=False, indent=2), encoding="utf-8")
            generated += 1
            print(f"    Saved ({dest.stat().st_size // 1024} KB)", flush=True)
        except Exception as exc:
            print(f"    FAILED: {exc}", file=sys.stderr, flush=True)

        if args.limit > 0 and generated >= args.limit:
            break
        if args.delay > 0:
            time.sleep(args.delay)

    print(f"Done. Generated {generated} unique 3D WebP artworks.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
