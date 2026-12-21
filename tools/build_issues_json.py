#!/usr/bin/env python3
"""Post-validate AI-verified proofreading issues against old_testament.db.gz
and produce docs/issues.json for the GitHub Pages questionnaire.
"""

from __future__ import annotations

import argparse
import gzip
import json
import os
import sqlite3
import tempfile
from collections import Counter, defaultdict
from pathlib import Path
from typing import Dict, List, Optional, Sequence, Tuple

DB_GZ_DEFAULT = Path("app/src/main/assets/old_testament.db.gz")
SCRATCH_DEFAULT = Path(
    "/Users/giannis/.gemini/antigravity/brain/da1061bd-b5b5-4301-96cc-a94f53845594/scratch"
)
OUT_DEFAULT = Path("docs/issues.json")

FIELD_ORDER = {"intro": 0, "lxx": 1, "kol": 2, "trem": 3}
FIELD_LABELS = {
    "intro": "Εισαγωγή",
    "lxx": "Ο΄ (Εβδομήκοντα)",
    "kol": "Κολιτσάρας",
    "trem": "Τρεμπέλας",
}
VALID_CATEGORIES = {
    "ocr_typo",
    "spacing_split",
    "spacing_glued",
    "latin_char",
    "mixed_case",
    "sigma_error",
    "duplicate_word",
    "punctuation_symbol",
    "truncation",
}


def clean_intro_text(raw: str) -> str:
    """Exact port of BibleDatabase.cleanIntroText() in Kotlin."""
    trimmed = raw.strip()
    if trimmed.startswith("Η ΓΕΝΕΣΙΣ"):
        return trimmed
    if len(trimmed) >= 3 and trimmed[0].isalpha() and trimmed[1] in (" ", "\t"):
        idx = 1
        while idx < len(trimmed) and trimmed[idx] in (" ", "\t"):
            idx += 1
        if idx < len(trimmed) and trimmed[idx].isalpha():
            return trimmed[0] + trimmed[idx:]
    return trimmed


def build_group_title(book_titles: Sequence[str], book_ids: Sequence[int]) -> str:
    if len(book_titles) == 1:
        return book_titles[0]
    if book_ids == [9, 10, 11, 12]:
        return "Βασιλειῶν Α΄–Δ΄"
    if book_ids == [13, 14]:
        return "Παραλειπομένων Α΄–Β΄"
    if book_ids == [21, 22, 23, 24]:
        return "Μακκαβαίων Α΄–Δ΄"
    if len(book_ids) == 12 and book_ids[0] == 32:
        return "Δώδεκα Μικροί Προφήτες (Ὡσηέ–Μαλαχίας)"
    return f"{book_titles[0]} – {book_titles[-1]}"


def make_intro_excerpt(text: str, start: int, end: int, window: int = 280) -> Tuple[str, int, int]:
    """Return (~window-char excerpt snapped to word boundaries with …, match_start, match_end)."""
    n = len(text)
    if n <= window + 80:
        return text, start, end

    half = max(60, (window - (end - start)) // 2)
    s = max(0, start - half)
    e = min(n, end + half)

    # Snap start forward to a whitespace boundary (unless already at start or close)
    if s > 0:
        sp = text.rfind(" ", max(0, s - 25), s + 1)
        if sp != -1:
            s = sp + 1
    # Snap end backward to a whitespace boundary
    if e < n:
        sp = text.find(" ", e, min(n, e + 25))
        if sp != -1:
            e = sp

    prefix = "…" if s > 0 else ""
    suffix = "…" if e < n else ""
    excerpt = prefix + text[s:e] + suffix
    ms = len(prefix) + (start - s)
    me = ms + (end - start)
    return excerpt, ms, me


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--db", type=Path, default=DB_GZ_DEFAULT)
    parser.add_argument("--input", type=Path, default=SCRATCH_DEFAULT / "ai_verified_issues.json")
    parser.add_argument("--out", type=Path, default=OUT_DEFAULT)
    args = parser.parse_args()

    raw_items = json.loads(args.input.read_text(encoding="utf-8"))
    print(f"Loaded {len(raw_items)} raw AI-verified items from {args.input}")

    with tempfile.NamedTemporaryFile(suffix=".db", delete=False) as tf:
        with gzip.open(args.db, "rb") as f:
            tf.write(f.read())
        db_path = tf.name

    try:
        con = sqlite3.connect(db_path)
        books_rows = list(
            con.execute(
                "SELECT id, slug, title, short_title, sort_order, intro_text "
                "FROM books ORDER BY sort_order ASC"
            )
        )
        verses_rows = list(
            con.execute(
                "SELECT book_id, chapter, verse, lxx_text, kolitsaras_text, trempelas_text "
                "FROM verses"
            )
        )
        con.close()
    finally:
        if os.path.exists(db_path):
            os.unlink(db_path)

    # Compute app sort order (makkabaion-4 placed last as Appendix, sort_order = 50)
    canonical = [r for r in books_rows if r[1] != "makkabaion-4"]
    appendix = [r for r in books_rows if r[1] == "makkabaion-4"]
    ordered_books = canonical + appendix

    book_meta: Dict[int, Dict] = {}
    intro_groups_by_text: Dict[str, List[int]] = defaultdict(list)
    for new_order, (b_id, slug, title, short_title, old_sort, intro_raw) in enumerate(ordered_books, 1):
        cleaned = clean_intro_text(intro_raw or "")
        book_meta[b_id] = {
            "id": b_id,
            "slug": slug,
            "title": title,
            "short_title": short_title,
            "sort_order": new_order,
            "intro": cleaned,
        }
        if cleaned:
            intro_groups_by_text[cleaned].append(b_id)

    # Map book_id -> (book_ids, group_title)
    intro_group_info: Dict[int, Tuple[List[int], str]] = {}
    for cleaned, b_ids in intro_groups_by_text.items():
        titles = [book_meta[bid]["title"] for bid in b_ids]
        g_title = build_group_title(titles, b_ids)
        for bid in b_ids:
            intro_group_info[bid] = (b_ids, g_title)

    verses_map: Dict[Tuple[int, int, int], Dict[str, str]] = {}
    for b_id, ch, vs, lxx, kol, trem in verses_rows:
        verses_map[(b_id, ch, vs)] = {
            "lxx": lxx or "",
            "kol": kol or "",
            "trem": trem or "",
        }

    # Validate every entry verbatim
    validated: List[Dict] = []
    dropped_reasons: Counter = Counter()

    for item in raw_items:
        try:
            book_id = int(item["book_id"])
            chapter = int(item["chapter"])
            verse = int(item["verse"])
            field = str(item["field"]).strip()
            category = str(item["category"]).strip()
            confidence = str(item["confidence"]).strip()
            original = str(item["original"])
            proposed = str(item["proposed"])
            reason = str(item["reason"]).strip()
        except (KeyError, ValueError, TypeError):
            dropped_reasons["malformed"] += 1
            continue

        if field not in FIELD_ORDER:
            dropped_reasons["bad_field"] += 1
            continue
        if category not in VALID_CATEGORIES:
            dropped_reasons["bad_category"] += 1
            continue
        if confidence not in ("high", "medium"):
            confidence = "medium"
        if book_id not in book_meta:
            dropped_reasons["missing_book"] += 1
            continue
        if not reason:
            dropped_reasons["empty_reason"] += 1
            continue

        if field == "intro":
            chapter = 0
            verse = 0
            target_text = book_meta[book_id]["intro"]
            if not target_text:
                dropped_reasons["empty_intro"] += 1
                continue
            book_ids, book_title = intro_group_info[book_id]
            canon_book_id = book_ids[0]
            parallel = None
        else:
            v_data = verses_map.get((book_id, chapter, verse))
            if v_data is None:
                dropped_reasons["missing_verse"] += 1
                continue
            target_text = v_data[field]
            book_ids = [book_id]
            canon_book_id = book_id
            book_title = book_meta[book_id]["title"]
            parallel = {
                "lxx": v_data["lxx"],
                "kol": v_data["kol"],
                "trem": v_data["trem"],
            }

        # Special handling for genuinely blank/truncated verse translations
        if category == "truncation" and not target_text.strip():
            original = ""
            if not proposed:
                proposed = "[Συμπλήρωση κειμένου που λείπει]"
            excerpt = "(Το κείμενο αυτού του στίχου είναι κενό)"
            full_offset = 0
            ms, me = 0, len(excerpt)
        else:
            if not original or not proposed:
                dropped_reasons["empty_orig_or_prop"] += 1
                continue
            if original == proposed:
                dropped_reasons["noop"] += 1
                continue
            pos = target_text.find(original)
            if pos == -1:
                dropped_reasons["original_not_found"] += 1
                continue
            full_offset = pos
            end_offset = pos + len(original)
            if field == "intro":
                excerpt, ms, me = make_intro_excerpt(target_text, pos, end_offset)
                assert excerpt[ms:me] == original, "Intro excerpt slice mismatch!"
            else:
                excerpt = target_text
                ms, me = pos, end_offset
                assert excerpt[ms:me] == original, "Verse excerpt slice mismatch!"

        validated.append(
            {
                "book_id": canon_book_id,
                "book_ids": book_ids,
                "book_title": book_title,
                "book_sort_order": book_meta[canon_book_id]["sort_order"],
                "chapter": chapter,
                "verse": verse,
                "field": field,
                "field_label": FIELD_LABELS[field],
                "category": category,
                "confidence": confidence,
                "original": original,
                "proposed": proposed,
                "reason": reason,
                "excerpt": excerpt,
                "match_start": ms,
                "match_end": me,
                "full_offset": full_offset,
                "parallel": parallel,
            }
        )

    # Sort canonically & deduplicate overlapping spans on same (book_id, chapter, verse, field)
    # Prefer 'high' confidence and shorter exact spans on identical overlap
    validated.sort(
        key=lambda x: (
            x["book_sort_order"],
            x["chapter"],
            x["verse"],
            FIELD_ORDER[x["field"]],
            x["full_offset"],
            0 if x["confidence"] == "high" else 1,
            len(x["original"]),
        )
    )

    deduped: List[Dict] = []
    spans_by_loc: Dict[Tuple[int, int, int, str], List[Tuple[int, int]]] = defaultdict(list)
    dup_dropped = 0
    for item in validated:
        loc = (item["book_id"], item["chapter"], item["verse"], item["field"])
        s = item["full_offset"]
        e = s + len(item["original"])
        if item["category"] == "truncation" and item["original"] == "":
            # Deduplicate empty truncation per loc
            if (0, 0) in spans_by_loc[loc]:
                dup_dropped += 1
                continue
            spans_by_loc[loc].append((0, 0))
            deduped.append(item)
            continue
        overlaps = any(not (e <= es or s >= ee) for es, ee in spans_by_loc[loc])
        if overlaps:
            dup_dropped += 1
            continue
        spans_by_loc[loc].append((s, e))
        deduped.append(item)

    # Assign stable sequential IDs & drop internal sort key
    final_issues: List[Dict] = []
    for idx, item in enumerate(deduped, 1):
        out_item = {
            "id": f"ERR-{idx:04d}",
            "book_id": item["book_id"],
            "book_ids": item["book_ids"],
            "book_title": item["book_title"],
            "chapter": item["chapter"],
            "verse": item["verse"],
            "field": item["field"],
            "field_label": item["field_label"],
            "category": item["category"],
            "confidence": item["confidence"],
            "original": item["original"],
            "proposed": item["proposed"],
            "reason": item["reason"],
            "excerpt": item["excerpt"],
            "match_start": item["match_start"],
            "match_end": item["match_end"],
            "full_offset": item["full_offset"],
            "parallel": item["parallel"],
        }
        final_issues.append(out_item)

    # Final sanity assertions
    assert len(final_issues) > 0, "No validated issues found!"
    for it in final_issues:
        if it["original"]:
            assert it["excerpt"][it["match_start"] : it["match_end"]] == it["original"], (
                f"Offset mismatch on {it['id']}"
            )
            assert it["original"] != it["proposed"], f"No-op on {it['id']}"

    judith_hits = [
        it for it in final_issues
        if it["book_id"] == 19 and it["chapter"] == 10 and it["verse"] == 1 and "Κταν" in it["original"]
    ]

    # Write compact UTF-8 JSON
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(
        json.dumps(
            {
                "version": 1,
                "total": len(final_issues),
                "issues": final_issues,
            },
            ensure_ascii=False,
            separators=(",", ":"),
        ),
        encoding="utf-8",
    )

    print(f"\nValidated: {len(validated)} | Deduped dropped: {dup_dropped} | Final: {len(final_issues)}")
    if dropped_reasons:
        print("Dropped reasons:")
        for k, v in dropped_reasons.most_common():
            print(f"  {k:22s}: {v}")
        drop_rate = sum(dropped_reasons.values()) / max(1, len(raw_items)) * 100
        print(f"  Total drop rate       : {drop_rate:.1f}%")

    print("\nFinal by category:")
    for k, v in Counter(it["category"] for it in final_issues).most_common():
        print(f"  {k:22s}: {v}")
    print("\nFinal by field:")
    for k in ("intro", "lxx", "kol", "trem"):
        print(f"  {k:10s}: {sum(1 for it in final_issues if it['field'] == k)}")
    print("\nFinal by confidence:")
    for k in ("high", "medium"):
        print(f"  {k:10s}: {sum(1 for it in final_issues if it['confidence'] == k)}")

    print(f"\nJudith 10:1 (Κταν) in final issues: {len(judith_hits)}")
    for h in judith_hits:
        print(f"  {h['id']} [{h['field']}] {h['original']!r} -> {h['proposed']!r} | {h['reason']}")

    print(f"\nWrote {args.out} ({args.out.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
