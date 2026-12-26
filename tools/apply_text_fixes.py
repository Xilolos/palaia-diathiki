#!/usr/bin/env python3
"""Apply unambiguous high-confidence proofreading fixes and bold emphasis markup
directly to app/src/main/assets/old_testament.db.gz, rebuild verses_fts, bump
content_version to 2, and regenerate docs/issues.json with ONLY the remaining
items that still need user review.
"""

from __future__ import annotations

import argparse
import gzip
import json
import os
import re
import sqlite3
import tempfile
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path
from typing import Dict, List, Sequence, Tuple

DB_GZ_DEFAULT = Path("app/src/main/assets/old_testament.db.gz")
ISSUES_DEFAULT = Path("docs/issues.json")

FIELD_TO_COL = {
    "lxx": "lxx_text",
    "kol": "kolitsaras_text",
    "trem": "trempelas_text",
}
FIELD_ORDER = {"intro": 0, "lxx": 1, "kol": 2, "trem": 3}

BOLD_TAG_RE = re.compile(r"</?b>")
NON_ALNUM_RE = re.compile(r"[^\w\d]+", re.UNICODE)
MULTI_SPACE_RE = re.compile(r"\s+")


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


def strip_bold(text: str) -> str:
    if "<b>" not in text and "</b>" not in text:
        return text
    return BOLD_TAG_RE.sub("", text)


def normalize_greek(text: str) -> str:
    """Matches GreekNormalizer.normalize() and tools/scrape_bibles.py."""
    cleaned_tags = strip_bold(text)
    if not cleaned_tags.strip():
        return ""
    nfd = unicodedata.normalize("NFD", cleaned_tags)
    stripped = "".join(c for c in nfd if unicodedata.category(c) != "Mn")
    lower = stripped.lower().replace("ς", "σ")
    # Replace non-alphanumeric (including underscore) with space
    chars = [c if c.isalnum() else " " for c in lower]
    return MULTI_SPACE_RE.sub(" ", "".join(chars)).strip()


def is_spaced_emphasis(item: Dict) -> bool:
    if item["category"] != "spacing_split":
        return False
    parts = item["original"].split(" ")
    return len(parts) >= 3 and sum(1 for p in parts if len(p) == 1) >= 3


def should_auto_apply(item: Dict) -> bool:
    return (
        item["confidence"] == "high"
        and abs(len(item["original"]) - len(item["proposed"])) <= 10
    )


def make_intro_excerpt(text: str, start: int, end: int, window: int = 280) -> Tuple[str, int, int]:
    n = len(text)
    if n <= window + 80:
        return text, start, end

    half = max(60, (window - (end - start)) // 2)
    s = max(0, start - half)
    e = min(n, end + half)

    if s > 0:
        sp = text.rfind(" ", max(0, s - 25), s + 1)
        if sp != -1:
            s = sp + 1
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
    parser.add_argument("--issues", type=Path, default=ISSUES_DEFAULT)
    args = parser.parse_args()

    payload = json.loads(args.issues.read_text(encoding="utf-8"))
    all_items: List[Dict] = payload["issues"]
    print(f"Loaded {len(all_items)} issues from {args.issues}")

    auto_items: List[Dict] = []
    remaining_items: List[Dict] = []
    bold_converted: List[str] = []

    for it in all_items:
        if should_auto_apply(it):
            if is_spaced_emphasis(it):
                replacement = f"<b>{it['proposed']}</b>"
                it_copy = dict(it)
                it_copy["_replacement"] = replacement
                auto_items.append(it_copy)
                bold_converted.append(f"{it['id']} [{it['book_title']}] {it['original']!r} -> {replacement!r}")
            else:
                it_copy = dict(it)
                it_copy["_replacement"] = it["proposed"]
                auto_items.append(it_copy)
        else:
            remaining_items.append(dict(it))

    print(f"Partitioned: AUTO-APPLY={len(auto_items)} (bold={len(bold_converted)}), REMAINING={len(remaining_items)}")
    for b in bold_converted:
        print(f"  BOLD: {b}")

    # Decompress DB to temp file
    with tempfile.NamedTemporaryFile(suffix=".db", delete=False) as tf:
        with gzip.open(args.db, "rb") as f:
            tf.write(f.read())
        db_path = tf.name

    try:
        conn = sqlite3.connect(db_path)
        cur = conn.cursor()

        # Load books (with clean_intro_text matching BibleDatabase.kt)
        books_rows = list(
            cur.execute("SELECT id, slug, title, sort_order, intro_text FROM books ORDER BY sort_order ASC")
        )
        book_intros: Dict[int, str] = {}
        book_sort: Dict[int, int] = {}
        canonical = [r for r in books_rows if r[1] != "makkabaion-4"]
        appendix = [r for r in books_rows if r[1] == "makkabaion-4"]
        for new_order, (b_id, slug, title, _old_sort, intro_raw) in enumerate(canonical + appendix, 1):
            book_intros[b_id] = clean_intro_text(intro_raw or "")
            book_sort[b_id] = new_order

        # Group auto-apply intro edits per book_id
        intro_edits_by_book: Dict[int, List[Dict]] = defaultdict(list)
        verse_edits_by_loc: Dict[Tuple[int, int, int, str], List[Dict]] = defaultdict(list)

        for it in auto_items:
            if it["field"] == "intro":
                for bid in it["book_ids"]:
                    intro_edits_by_book[bid].append(it)
            else:
                key = (it["book_id"], it["chapter"], it["verse"], it["field"])
                verse_edits_by_loc[key].append(it)

        # Apply intro edits (start from cleaned intro_text so drop-caps are cleaned in DB too!)
        updated_intro_books = 0
        applied_intro_edits = 0
        for b_id, orig_intro in list(book_intros.items()):
            edits = intro_edits_by_book.get(b_id, [])
            if edits:
                # Sort descending by full_offset so earlier edits never shift later offsets
                edits.sort(key=lambda x: x["full_offset"], reverse=True)
                txt = orig_intro
                for e in edits:
                    off = e["full_offset"]
                    orig = e["original"]
                    rep = e["_replacement"]
                    actual = txt[off : off + len(orig)]
                    assert actual == orig, (
                        f"Intro offset mismatch on {e['id']} book_id={b_id} off={off}: "
                        f"expected {orig!r}, got {actual!r}"
                    )
                    txt = txt[:off] + rep + txt[off + len(orig) :]
                    applied_intro_edits += 1
                book_intros[b_id] = txt
            # Also save cleaned intro_text back for all books whose raw text differed
            cur.execute("UPDATE books SET intro_text = ? WHERE id = ?", (book_intros[b_id], b_id))
            if edits:
                updated_intro_books += 1

        # Apply verse edits (handle duplicate (book_id, chapter, verse) rows cleanly)
        applied_verse_edits = 0
        for (book_id, chapter, verse, field), edits in verse_edits_by_loc.items():
            col = FIELD_TO_COL[field]
            rows = list(
                cur.execute(
                    f"SELECT id, {col} FROM verses WHERE book_id = ? AND chapter = ? AND verse = ? ORDER BY id DESC",
                    (book_id, chapter, verse),
                )
            )
            assert rows, f"Verse not found: {(book_id, chapter, verse, field)}"
            # Group edits onto the exact matching row id (newest row first matches build_issues_json.py dict behavior)
            edits_by_row: Dict[int, List[Dict]] = defaultdict(list)
            row_texts: Dict[int, str] = {r_id: (r_txt or "") for r_id, r_txt in rows}
            for e in edits:
                off = e["full_offset"]
                orig = e["original"]
                matched_id = None
                for r_id, r_txt in rows:
                    r_txt = r_txt or ""
                    if r_txt[off : off + len(orig)] == orig:
                        matched_id = r_id
                        break
                assert matched_id is not None, (
                    f"Verse offset mismatch on {e['id']} {(book_id, chapter, verse, field)} off={off}: "
                    f"expected {orig!r} across {len(rows)} row(s)"
                )
                edits_by_row[matched_id].append(e)

            for r_id, r_edits in edits_by_row.items():
                txt = row_texts[r_id]
                r_edits.sort(key=lambda x: x["full_offset"], reverse=True)
                for e in r_edits:
                    off = e["full_offset"]
                    orig = e["original"]
                    rep = e["_replacement"]
                    assert txt[off : off + len(orig)] == orig, (
                        f"Overlap/shift on {e['id']} row_id={r_id} off={off}: expected {orig!r}"
                    )
                    txt = txt[:off] + rep + txt[off + len(orig) :]
                    applied_verse_edits += 1
                cur.execute(f"UPDATE verses SET {col} = ? WHERE id = ?", (txt, r_id))

        print(f"Applied edits: {applied_intro_edits} intro instances across {updated_intro_books} books, {applied_verse_edits} verse edits")

        # Rebuild verses_fts
        print("Rebuilding verses_fts...")
        cur.execute("DELETE FROM verses_fts;")
        all_verses = list(
            cur.execute(
                "SELECT id, book_id, chapter, verse, lxx_text, kolitsaras_text, trempelas_text "
                "FROM verses ORDER BY id ASC"
            )
        )
        fts_rows = [
            (
                v_id,
                b_id,
                ch,
                vs,
                normalize_greek(lxx or ""),
                normalize_greek(kol or ""),
                normalize_greek(trem or ""),
            )
            for v_id, b_id, ch, vs, lxx, kol, trem in all_verses
        ]
        cur.executemany(
            """
            INSERT INTO verses_fts(verse_id, book_id, chapter, verse, lxx_norm, kolitsaras_norm, trempelas_norm)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """,
            fts_rows,
        )

        # Bump metadata content_version to 2
        cur.execute("UPDATE metadata SET value = '2' WHERE key = 'content_version';")
        conn.commit()
        cur.execute("VACUUM;")

        # --- Assertions on updated DB ---
        judith_row = cur.execute(
            "SELECT id, lxx_text, kolitsaras_text, trempelas_text FROM verses "
            "WHERE book_id = 19 AND chapter = 10 AND verse = 1"
        ).fetchone()
        assert judith_row is not None
        j_id, j_lxx, j_kol, j_trem = judith_row
        assert "Ὅταν" in j_kol and "Κταν" not in j_kol, f"Judith kol check failed: {j_kol[:80]!r}"
        assert "Ὅταν" in j_trem and "Κταν" not in j_trem, f"Judith trem check failed: {j_trem[:80]!r}"
        print(f"Verified Judith 10:1 kol starts: {j_kol[:40]!r}")
        print(f"Verified Judith 10:1 trem starts: {j_trem[:40]!r}")

        for expected_bold in ("<b>γενέσεως</b>", "<b>Γένεσιν</b>", "<b>Ἔξοδος</b>", "<b>Κριταί</b>"):
            cnt = cur.execute(
                "SELECT COUNT(*) FROM books WHERE intro_text LIKE ?",
                (f"%{expected_bold}%",),
            ).fetchone()[0]
            assert cnt >= 1, f"Missing bold tag in DB: {expected_bold}"
        print("Verified all 4 bold emphasis tags exist in books.intro_text")

        fts_cnt = cur.execute("SELECT COUNT(*) FROM verses_fts").fetchone()[0]
        assert fts_cnt == len(all_verses) == 28629, f"FTS count mismatch: {fts_cnt}"
        fts_hit = cur.execute(
            "SELECT verse_id FROM verses_fts WHERE verse_id = ? AND verses_fts MATCH 'οταν'",
            (j_id,),
        ).fetchone()
        assert fts_hit is not None, "FTS search for 'οταν' did not match Judith 10:1!"
        print(f"Verified verses_fts ({fts_cnt} rows) matches 'οταν' on Judith 10:1")

        # Build updated lookup map for remaining items (ORDER BY id ASC so last row wins, matching build_issues_json.py)
        updated_verses_map: Dict[Tuple[int, int, int], Dict[str, str]] = {}
        updated_verses_rows: Dict[Tuple[int, int, int], List[Dict[str, str]]] = defaultdict(list)
        for _, b_id, ch, vs, lxx, kol, trem in all_verses:
            rec = {
                "lxx": lxx or "",
                "kol": kol or "",
                "trem": trem or "",
            }
            updated_verses_map[(b_id, ch, vs)] = rec
            updated_verses_rows[(b_id, ch, vs)].append(rec)

        conn.close()

        # Compress updated SQLite back to old_testament.db.gz (deterministic mtime=0)
        with open(db_path, "rb") as raw_in:
            raw_bytes = raw_in.read()
        with open(args.db, "wb") as gz_out:
            with gzip.GzipFile(filename="", mode="wb", fileobj=gz_out, compresslevel=9, mtime=0) as gz:
                gz.write(raw_bytes)
        print(f"Wrote {args.db} ({args.db.stat().st_size:,} bytes, raw {len(raw_bytes):,} bytes)")

    finally:
        if os.path.exists(db_path):
            os.unlink(db_path)

    # Rebuild docs/issues.json with ONLY the remaining items
    rebuilt_remaining: List[Dict] = []
    skipped_remaining: List[str] = []

    for it in remaining_items:
        field = it["field"]
        orig = it["original"]
        if field == "intro":
            target_text = book_intros[it["book_id"]]
            parallel = None
        else:
            v_data = updated_verses_map[(it["book_id"], it["chapter"], it["verse"])]
            target_text = v_data[field]
            parallel = {
                "lxx": v_data["lxx"],
                "kol": v_data["kol"],
                "trem": v_data["trem"],
            }

        if it["category"] == "truncation" and not target_text.strip():
            excerpt = "(Το κείμενο αυτού του στίχου είναι κενό)"
            full_offset = 0
            ms, me = 0, len(excerpt)
        else:
            pos = target_text.find(orig)
            if pos == -1:
                # Could happen if an auto-fix overlapped/modified the same word; report cleanly
                skipped_remaining.append(f"{it['id']} [{it['book_title']} {it['chapter']}:{it['verse']} {field}] {orig!r}")
                continue
            full_offset = pos
            end_offset = pos + len(orig)
            if field == "intro":
                excerpt, ms, me = make_intro_excerpt(target_text, pos, end_offset)
            else:
                excerpt = target_text
                ms, me = pos, end_offset
            assert excerpt[ms:me] == orig, f"Remaining excerpt mismatch on {it['id']}"

        rebuilt_remaining.append(
            {
                "book_id": it["book_id"],
                "book_ids": it["book_ids"],
                "book_title": it["book_title"],
                "book_sort_order": book_sort[it["book_id"]],
                "chapter": it["chapter"],
                "verse": it["verse"],
                "field": field,
                "field_label": it["field_label"],
                "category": it["category"],
                "confidence": it["confidence"],
                "original": orig,
                "proposed": it["proposed"],
                "reason": it["reason"],
                "excerpt": excerpt,
                "match_start": ms,
                "match_end": me,
                "full_offset": full_offset,
                "parallel": parallel,
            }
        )

    rebuilt_remaining.sort(
        key=lambda x: (
            x["book_sort_order"],
            x["chapter"],
            x["verse"],
            FIELD_ORDER[x["field"]],
            x["full_offset"],
        )
    )

    final_remaining: List[Dict] = []
    for idx, it in enumerate(rebuilt_remaining, 1):
        it_out = {k: v for k, v in it.items() if k != "book_sort_order"}
        it_out["id"] = f"ERR-{idx:04d}"
        final_remaining.append(it_out)

    # Assert 100% verbatim offsets on rebuilt remaining issues
    for it in final_remaining:
        if it["original"]:
            assert it["excerpt"][it["match_start"] : it["match_end"]] == it["original"]

    args.issues.write_text(
        json.dumps(
            {
                "version": 2,
                "total": len(final_remaining),
                "issues": final_remaining,
            },
            ensure_ascii=False,
            separators=(",", ":"),
        ),
        encoding="utf-8",
    )

    print(f"\nWrote remaining {args.issues}: {len(final_remaining)} issues ({args.issues.stat().st_size:,} bytes)")
    if skipped_remaining:
        print(f"Skipped remaining (superseded by auto-fix overlap): {len(skipped_remaining)}")
        for s in skipped_remaining[:10]:
            print(f"  - {s}")

    print("\nApplied fixes by category:")
    for k, v in Counter(it["category"] for it in auto_items).most_common():
        print(f"  {k:22s}: {v}")

    print("\nRemaining issues by category:")
    for k, v in Counter(it["category"] for it in final_remaining).most_common():
        print(f"  {k:22s}: {v}")
    print("\nRemaining issues by field:")
    for k in ("intro", "lxx", "kol", "trem"):
        print(f"  {k:10s}: {sum(1 for it in final_remaining if it['field'] == k)}")


if __name__ == "__main__":
    main()
