# -*- coding: utf-8 -*-
"""
Assembler & strict validator for LexiFlow B1-B2 seed catalog.
Reads modular JSON chunks from tools/b1_b2_chunks/chunk_*.json,
validates zero overlap with seed_c1_c2.json and all linguistic/schema invariants,
and writes app/src/main/assets/seed_b1_b2.json.
"""
from __future__ import annotations

import json
import re
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
C12_PATH = ROOT / "app" / "src" / "main" / "assets" / "seed_c1_c2.json"
OUT_PATH = ROOT / "app" / "src" / "main" / "assets" / "seed_b1_b2.json"
CHUNKS_DIR = Path(__file__).resolve().parent / "b1_b2_chunks"

TRACKS = [
    {
        "id": "b1_b2_core",
        "title": "B1–B2 Core Essentials",
        "description": "High-frequency upper-intermediate vocabulary for confident everyday and professional British English.",
        "levelRange": "B1–B2",
        "iconName": "auto_awesome",
        "isBuiltIn": True,
    },
    {
        "id": "b1_b2_everyday_life",
        "title": "Everyday Life & Travel",
        "description": "Practical words and expressions for shopping, housing, transport, holidays, and daily conversations in the UK.",
        "levelRange": "B1–B2",
        "iconName": "public",
        "isBuiltIn": True,
    },
    {
        "id": "b1_b2_work_career",
        "title": "Workplace & Career B2",
        "description": "Clear, natural language for meetings, emails, job interviews, teamwork, and managing projects.",
        "levelRange": "B1–B2",
        "iconName": "business_center",
        "isBuiltIn": True,
    },
    {
        "id": "b1_b2_education_exams",
        "title": "B2 First & Study Skills",
        "description": "Key vocabulary, collocations, and discourse markers for studying, exams, and structured writing.",
        "levelRange": "B1–B2",
        "iconName": "school",
        "isBuiltIn": True,
    },
    {
        "id": "b1_b2_media_tech",
        "title": "Digital World & Media",
        "description": "Modern English for apps, online safety, news, entertainment, and technology discussions.",
        "levelRange": "B1–B2",
        "iconName": "newspaper",
        "isBuiltIn": True,
    },
    {
        "id": "b1_b2_people_mind",
        "title": "People, Health & Society",
        "description": "Expressing feelings, personality, habits, relationships, health, and everyday social issues.",
        "levelRange": "B1–B2",
        "iconName": "psychology",
        "isBuiltIn": True,
    },
    {
        "id": "b1_b2_idioms",
        "title": "Essential B1–B2 Idioms",
        "description": "Everyday idiomatic phrases native speakers genuinely use at work, over coffee, and in films.",
        "levelRange": "B1–B2",
        "iconName": "forum",
        "isBuiltIn": True,
    },
    {
        "id": "b1_b2_phrasals",
        "title": "Core Phrasal Verbs B1–B2",
        "description": "Indispensable two- and three-part verbs that make spoken British English sound effortless.",
        "levelRange": "B1–B2",
        "iconName": "bolt",
        "isBuiltIn": True,
    },
    {
        "id": "b1_b2_opinions_debate",
        "title": "Opinions, Debate & Logic",
        "description": "Accurate verbs, adjectives, and linking phrases for explaining reasons, agreeing, and disagreeing politely.",
        "levelRange": "B2",
        "iconName": "gavel",
        "isBuiltIn": True,
    },
    {
        "id": "b1_b2_polish_traps",
        "title": "Polish False Friends B1–B2",
        "description": "High-impact words, prepositions, and false friends where Polish learners frequently stumble.",
        "levelRange": "B1–B2",
        "iconName": "auto_stories",
        "isBuiltIn": True,
    },
]

VALID_TRACK_IDS = {t["id"] for t in TRACKS}
VALID_SCENES = {
    "radar", "mist", "balance", "compass", "lens", "prism", "shield", "sword",
    "hourglass", "bridge", "spark", "quill", "chess", "wave", "mountain", "key",
    "gears", "mask", "knot", "seed", "anchor", "tightrope", "lantern", "megaphone",
}
VALID_LEVELS = {"B1", "B2", "B1/B2"}
VALID_TYPES = {"WORD", "IDIOM", "PHRASAL_VERB"}
BANNED_TRADEMARKS = re.compile(
    r"\b(pixar|dreamworks|disney|bbc|financial times|the economist|the guardian|cambridge proficiency|wordup|apple)\b",
    re.IGNORECASE,
)


def make_image_prompt(term: str, metaphor: str) -> str:
    clean_meta = metaphor.strip().rstrip(".")
    return (
        f"Vibrant stylized 3D animated film illustration depicting the English concept '{term}' ({clean_meta}). "
        "Warm cinematic volumetric lighting, expressive stylized characters or charming objects, "
        "crisp depth of field, vivid saturated colors, clean 1:1 square framing, "
        "strictly no text, no letters, no words, no logos."
    )


def shares_five_char_stem(a: str, b: str) -> bool:
    al, bl = a.strip().lower(), b.strip().lower()
    if " " in al or " " in bl or len(al) < 6 or len(bl) < 6:
        return False
    return al[:5] == bl[:5]


def normalize_entry(raw: dict) -> dict:
    term = str(raw.get("term", "")).strip()
    metaphor = str(raw.get("visualMetaphor", "")).strip()
    entry = {
        "term": term,
        "phoneticUk": str(raw.get("phoneticUk", "")).strip(),
        "phoneticUs": str(raw.get("phoneticUs", "")).strip() or str(raw.get("phoneticUk", "")).strip(),
        "partOfSpeech": str(raw.get("partOfSpeech", "word")).strip(),
        "cefrLevel": str(raw.get("cefrLevel", "B1")).strip(),
        "registerTag": str(raw.get("registerTag", "Neutral")).strip() or "Neutral",
        "entryType": str(raw.get("entryType", "WORD")).strip(),
        "definitionEn": str(raw.get("definitionEn", "")).strip(),
        "translationPl": str(raw.get("translationPl", "")).strip(),
        "nuanceNote": str(raw.get("nuanceNote", "")).strip(),
        "collocations": [str(c).strip() for c in raw.get("collocations", []) if str(c).strip()],
        "examples": [
            {
                "contextLabel": str(ex.get("contextLabel", "Everyday")).strip() or "Everyday",
                "sentence": str(ex.get("sentence", "")).strip(),
            }
            for ex in raw.get("examples", [])
            if isinstance(ex, dict) and str(ex.get("sentence", "")).strip()
        ],
        "synonyms": [str(s).strip() for s in raw.get("synonyms", []) if str(s).strip()],
        "etymology": str(raw.get("etymology", "")).strip(),
        "trackIds": [str(t).strip() for t in raw.get("trackIds", []) if str(t).strip()],
        "visualScene": str(raw.get("visualScene", "spark")).strip(),
        "visualMetaphor": metaphor,
        "artAssetKey": "",
        "wordFamily": str(raw.get("wordFamily", "")).strip(),
        "polishTrap": str(raw.get("polishTrap", "")).strip(),
        "imagePrompt": make_image_prompt(term, metaphor or term),
        "frequencyRank": 0,
    }
    return entry


def validate_entries(entries: list[dict], c12_terms: set[str], report_only: bool = False) -> list[str]:
    errors: list[str] = []
    seen: set[str] = set()
    track_counts: Counter[str] = Counter()
    trap_count = 0
    contrast_count = 0
    type_counts: Counter[str] = Counter()
    level_counts: Counter[str] = Counter()

    for i, e in enumerate(entries):
        term = e["term"]
        key = term.lower()
        if not term:
            errors.append(f"[{i}] empty term")
            continue
        if key in seen:
            errors.append(f"[{i}] duplicate B1-B2 term: {term}")
        seen.add(key)
        if key in c12_terms:
            errors.append(f"[{i}] overlap with C1-C2 catalog: {term}")
        if e["entryType"] not in VALID_TYPES:
            errors.append(f"{term}: invalid entryType {e['entryType']}")
        type_counts[e["entryType"]] += 1
        if e["cefrLevel"] not in VALID_LEVELS:
            errors.append(f"{term}: invalid cefrLevel {e['cefrLevel']}")
        level_counts[e["cefrLevel"]] += 1
        for fld in ("phoneticUk", "definitionEn", "translationPl", "nuanceNote", "wordFamily", "visualMetaphor", "etymology"):
            if not e[fld]:
                errors.append(f"{term}: empty {fld}")
            if "`" in e[fld]:
                errors.append(f"{term}: raw backtick in {fld}")
        if "`" in e["polishTrap"]:
            errors.append(f"{term}: raw backtick in polishTrap")
        if e["polishTrap"]:
            trap_count += 1
        if re.search(r"\bmore\s+(?:natural|vivid|precise|formal|informal|expressive|direct|concise|polite|idiomatic|common)\s+than\s+['‘\"“]", e["nuanceNote"], re.IGNORECASE):
            contrast_count += 1
        if e["visualScene"] not in VALID_SCENES:
            errors.append(f"{term}: invalid visualScene {e['visualScene']}")
        if len(e["collocations"]) < 4:
            errors.append(f"{term}: only {len(e['collocations'])} collocations (need >=4)")
        if len(e["examples"]) < 3:
            errors.append(f"{term}: only {len(e['examples'])} examples (need >=3)")
        if len(e["synonyms"]) < 2:
            errors.append(f"{term}: only {len(e['synonyms'])} synonyms (need >=2)")
        for s in e["synonyms"]:
            if s.lower() == key:
                errors.append(f"{term}: synonym identical to term")
        if not e["trackIds"]:
            errors.append(f"{term}: empty trackIds")
        for tid in e["trackIds"]:
            if tid not in VALID_TRACK_IDS:
                errors.append(f"{term}: invalid trackId {tid}")
            track_counts[tid] += 1
        blob = " ".join([
            term, e["definitionEn"], e["translationPl"], e["nuanceNote"],
            e["polishTrap"], e["etymology"], e["imagePrompt"],
            " ".join(ex["sentence"] for ex in e["examples"]),
        ])
        m = BANNED_TRADEMARKS.search(blob)
        if m:
            errors.append(f"{term}: banned trademark word '{m.group(0)}'")

    print(f"Summary: total={len(entries)}, types={dict(type_counts)}, levels={dict(level_counts)}")
    print(f"Traps={trap_count}, UpgradeContrasts={contrast_count}")
    print(f"TrackCounts={dict(track_counts)}")

    if not report_only:
        if len(entries) != 1000:
            errors.append(f"Expected 1000 entries, got {len(entries)}")
        if type_counts["WORD"] != 600:
            errors.append(f"Expected 600 WORD, got {type_counts['WORD']}")
        if type_counts["IDIOM"] != 200:
            errors.append(f"Expected 200 IDIOM, got {type_counts['IDIOM']}")
        if type_counts["PHRASAL_VERB"] != 200:
            errors.append(f"Expected 200 PHRASAL_VERB, got {type_counts['PHRASAL_VERB']}")
        if trap_count < 200:
            errors.append(f"Expected >= 200 polishTrap entries, got {trap_count}")
        if contrast_count < 350:
            errors.append(f"Expected >= 350 A2->B2 contrast nuanceNotes, got {contrast_count}")
        for tid in VALID_TRACK_IDS:
            if track_counts[tid] < 45:
                errors.append(f"Track {tid} has {track_counts[tid]} entries (need >=45)")
    return errors


def assign_ranks(entries: list[dict]) -> list[dict]:
    # Order harmoniously so Band 1..10 mix core words, Polish traps, phrasals, and idioms
    words = [e for e in entries if e["entryType"] == "WORD"]
    traps_first = [e for e in words if e["polishTrap"]]
    other_words = [e for e in words if not e["polishTrap"]]
    ordered_words = traps_first + other_words
    idioms = [e for e in entries if e["entryType"] == "IDIOM"]
    phrasals = [e for e in entries if e["entryType"] == "PHRASAL_VERB"]

    # Pattern per 10 entries: 6 words, 2 idioms, 2 phrasals -> exact 600/200/200 in 1000
    result = []
    wi = ii = pi = 0
    for block in range(100):
        for _ in range(6):
            if wi < len(ordered_words):
                result.append(ordered_words[wi])
                wi += 1
        for _ in range(2):
            if ii < len(idioms):
                result.append(idioms[ii])
                ii += 1
        for _ in range(2):
            if pi < len(phrasals):
                result.append(phrasals[pi])
                pi += 1
    for rest in (ordered_words[wi:], idioms[ii:], phrasals[pi:]):
        result.extend(rest)

    for idx, e in enumerate(result, start=1):
        e["frequencyRank"] = idx
    return result


def main() -> int:
    report_only = "--report" in sys.argv
    c12 = json.loads(C12_PATH.read_text(encoding="utf-8"))
    c12_terms = {e["term"].strip().lower() for e in c12["entries"]}

    chunk_files = sorted(CHUNKS_DIR.glob("chunk_*.json"))
    if not chunk_files:
        print(f"No chunk_*.json files found in {CHUNKS_DIR}")
        return 1

    entries: list[dict] = []
    for cf in chunk_files:
        data = json.loads(cf.read_text(encoding="utf-8"))
        if not isinstance(data, list):
            print(f"ERROR: {cf.name} must be a JSON array")
            return 1
        print(f"Loaded {cf.name}: {len(data)} entries")
        entries.extend(normalize_entry(r) for r in data)

    errors = validate_entries(entries, c12_terms, report_only=report_only)
    if errors:
        print(f"\nVALIDATION ISSUES ({len(errors)}):")
        for err in errors[:60]:
            print("  -", err)
        if len(errors) > 60:
            print(f"  ... and {len(errors) - 60} more")
        if not report_only:
            return 1

    if report_only:
        print("\nReport mode completed (no output written).")
        return 0

    ranked = assign_ranks(entries)
    payload = {"tracks": TRACKS, "entries": ranked}
    tmp = OUT_PATH.with_suffix(".json.tmp")
    tmp.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    tmp.replace(OUT_PATH)
    print(f"\nSUCCESS: wrote {len(ranked)} entries across {len(TRACKS)} tracks to {OUT_PATH}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
