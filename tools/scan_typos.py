#!/usr/bin/env python3
"""Exhaustive deterministic typo/OCR scanner for Old Testament SQLite DB.

Scans 100% of books' cleaned intro_text (deduplicated) and 100% of verses
(lxx_text, kolitsaras_text, trempelas_text) and writes:
  - <out_dir>/all_intros.json
  - <out_dir>/raw_candidates.json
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
from typing import Dict, List, Optional, Sequence, Tuple

SCRATCH_DEFAULT = Path(
    "/Users/giannis/.gemini/antigravity/brain/da1061bd-b5b5-4301-96cc-a94f53845594/scratch"
)
DB_GZ_DEFAULT = Path("app/src/main/assets/old_testament.db.gz")

# Greek letter ranges (strictly filtered with ch.isalpha() to exclude U+0387 ano teleia,
# U+1FFE/U+1FBD spacing breathings, etc.)
SPACING_DIACRITICS = set("\u1fbd\u1fbf\u1fc0\u1fc1\u1fcd\u1fce\u1fcf\u1fdd\u1fde\u1fdf\u1fed\u1fee\u1fef\u1ffd\u1ffe\u0384\u0385\u00b4\u00a8")

COMMON_ABBREVS = (
    "π.Χ.", "μ.Χ.", "Π.Δ.", "Κ.Δ.", "κ.ά.", "κ.α.", "κ.λ.π.", "κ.τ.λ.",
    "κ.ο.κ.", "δηλ.", "π.χ.", "κεφ.", "στ.", "βλ.", "πρβλ.", "σελ.",
    "αρ.", "έκδ.", "μτφρ.", "σ.σ.", "α.α.", "Π.Χ.", "Μ.Χ.", "Κ.Λ.Π.",
    "Κ.Τ.Λ.", "Δ.Ι.", "Α.Ε.", "κλπ.", "κτλ.", "χρ.", "χ.Χ.", "π.Δ.",
    "ε.ε.", "σ.", "στ", "τ.", "α.", "β.", "γ.", "δ.", "μ.μ.", "π.μ.",
    "ἀρχ.", "βασ.", "γεν.", "δευτ.", "ἐξ.", "ἰησ.", "ἰω.", "κριτ.",
    "λευ.", "ματθ.", "μρκ.", "λουκ.", "παρ.", "ψαλ.", "ψαλμ.", "προφ.",
    "ῥωμ.", "κορ.", "γαλ.", "ἐφ.", "φιλ.", "κολ.", "θεσσ.", "τιμ.",
    "ἑβρ.", "ἰακ.", "πέτρ.", "ἀποκ.", "ἁγ.", "ἀγ.", "ἱερ.", "παλ.",
    "καιν.", "διαθ.", "ἑλλην.", "ἑβρ.", "σχ.", "ἀρ.", "ἐκδ.", "βιβλ.",
    "ἑρμ.", "ὑποσημ.", "σημ.", "μν.", "έτ.", "αἰ.", "βλ",
)

COMPOUND_PREFIXES = (
    "ανα", "αντι", "απο", "δια", "εισ", "εκ", "εξ", "εν", "επι", "κατα",
    "μετα", "παρα", "περι", "προ", "προσ", "συν", "συμ", "συγ", "συλ",
    "υπερ", "υπο", "αμφι", "δυσ", "ευ", "πολυ", "παν", "παμ", "αυτο",
    "ομο", "κακο", "καλο", "μεγαλο", "μικρο", "πρωτο", "ψευδο", "θεο",
    "φιλο", "χρυσο", "επτα", "δωδεκα", "τετρα", "τρι", "μονο", "αρχι",
    "νεο", "παλαι", "ξανα", "ξε", "αγαθο", "αισχρο", "αλλο", "ανδρο",
    "ανθρωπο", "βαρυ", "βραδυ", "γεω", "γλυκυ", "δημο", "ελευθερο",
    "ετερο", "ιερο", "ισο", "καρδιο", "κεντρο", "κοσμο", "λαο", "λιθο",
    "λογο", "μακρο", "μεσο", "μητρο", "μυριο", "νυκτο", "ξενο", "οικο",
    "ολιγο", "ολο", "ορθο", "πατρο", "πετρο", "πνευματο", "πολεμο",
    "πυρο", "σαρκο", "σιδηρο", "σκληρο", "σκοτο", "σοφο", "στρατο",
    "ταχυ", "τεκνο", "υδρο", "υψηλο", "φωτο", "χειρο", "χιλιο", "ψυχο",
    "αλληλο", "ασυμ", "αποκ", "διακ", "ενδ", "εξο", "επανα", "καθ",
    "μετ", "παρ", "συνδ", "υφ", "αμφο", "ανυπο", "απ", "αφ", "εφ",
    "αν", "δι", "επ", "κατ", "πε", "υπ", "αει", "βασιλει", "γεροντο",
    "γυναικο", "δεισιδαιμ", "δοξο", "εθν", "εκατον", "ενδεκα", "εννεα",
    "εξα", "εικοσι", "εργο", "εχθρο", "ζωο", "ηλιο", "ημι", "θαλασσο",
    "θανατο", "θηριο", "θυμο", "ισχυρο", "καινο", "καρπο", "κηπο",
    "κληρο", "κυριο", "λειτουργ", "μαιν", "ματαιο", "μελανο", "μισητ",
    "μυρο", "νεκρο", "νομο", "οικουμ", "ονειρο", "οπλο", "οργιλ",
    "ουρανο", "παιδο", "πεντα", "πλατο", "πλουτο", "ποδο", "πορνο",
    "προσκυν", "πρωτοτ", "ραδιο", "ρητορ", "ροδο", "σαββατ", "σημειο",
    "σιτο", "σκηνο", "σκυλο", "σπορο", "στερεο", "στομα", "συγγεν",
    "συμβουλ", "συμμαχ", "συμπαθ", "συνειδ", "συνεργ", "συντομ",
    "σφαγ", "ταπειν", "τεκν", "τηλε", "τιμο", "τολμ", "τραυμα",
    "τρυφ", "υπερηφ", "υπερο", "φαρμακ", "φθεγ", "φοβο", "φον",
    "φρενο", "φυγο", "χαριτ", "χειμαρ", "χορτο", "χριστο", "χρον",
    "χωρο", "ωμο", "ωραιο", "ωφελ",
)

# Authentic Biblical / LXX repetitions to ignore in duplicate_word check
ALLOWED_DUPLICATES = {
    "δυο", "σφοδρα", "αγιοσ", "αμην", "κυριε", "ω", "πασ", "ανθρωποσ",
    "γη", "ημερα", "αυτοσ", "φρεαρ", "φωνη", "χειρεσ", "ματαιοτησ",
    "ειρηνη", "ευλογων", "πληθυνων", "ιδου", "αβρααμ", "ισαακ", "ιακωβ",
    "σαμουηλ", "μωσησ", "μωυσησ", "δαβιδ", "ετι", "παλιν", "νεκροσ",
    "θεοσ", "κυριοσ", "βααλ", "ωσαννα", "ελεησον", "φωσ", "γενηθητω",
    "αλληλουια", "ουαι", "ιδομεν", "βλεπων", "ακουων", "μετα", "κατα",
    "εκατοσ", "χιλιοσ", "εν", "εισ", "τα", "μη", "ου", "ναι", "οχι",
    "χαρη", "καλα", "ωραια", "συχνα", "σιγα", "γρηγορα", "λιγο", "πολυ",
    "μαζι", "ενα", "τρισ", "επτα", "δεκα", "πεντε", "τρεισ", "τεσσερισ",
    "γυρω", "πανω", "κατω", "μεσα", "εξω", "εδω", "εκει", "τωρα", "ποτε",
    "πρωι", "βραδυ", "ολη", "ολοσ", "αλλη", "αλλοσ", "πολλα", "ταχυ",
    "βαθυ", "ψυχη", "καρδια", "ζων", "ζωη", "ο", "η", "α", "οσα", "οτι",
    "αδαμ", "σιων", "ιερουσαλημ", "ισραηλ", "δυσ", "πατασσων", "γαρ",
    "δε", "και", "σε", "με", "σου", "μου", "τον", "την", "το",
}

# Valid Greek OCR confusion pairs (both directions, normalized lowercase)
OCR_CONFUSION_PAIRS = [
    ("κ", "ο"), ("κ", "θ"), ("κ", "χ"), ("κ", "ν"), ("κ", "η"), ("κ", "ρ"), ("κ", "π"), ("κ", "ι"),
    ("ο", "θ"), ("ο", "α"), ("ο", "σ"), ("ο", "ε"), ("ο", "ω"), ("ο", "υ"), ("ο", "δ"),
    ("π", "η"), ("π", "ν"), ("π", "τ"), ("π", "ρ"), ("π", "μ"),
    ("η", "ν"), ("η", "ι"), ("η", "μ"), ("η", "υ"), ("η", "ε"),
    ("τ", "γ"), ("τ", "ι"), ("τ", "υ"), ("τ", "ρ"), ("τ", "ζ"), ("τ", "λ"),
    ("λ", "δ"), ("λ", "α"), ("λ", "μ"), ("λ", "χ"),
    ("ε", "σ"), ("ε", "ξ"), ("ε", "θ"), ("ε", "ς"), ("ε", "ι"), ("ε", "α"),
    ("β", "ρ"), ("β", "θ"), ("β", "δ"), ("β", "κ"), ("β", "η"),
    ("μ", "ν"), ("μ", "υ"), ("μ", "λ"),
    ("φ", "ψ"), ("φ", "ρ"), ("φ", "θ"), ("φ", "β"),
    ("ν", "υ"), ("ν", "γ"), ("ν", "ρ"), ("ν", "ζ"),
    ("ι", "υ"), ("ι", "ζ"), ("ι", "γ"), ("ι", "λ"),
    ("σ", "α"), ("σ", "δ"), ("σ", "ρ"), ("σ", "θ"), ("σ", "ς"),
    ("γ", "χ"), ("γ", "ζ"), ("γ", "ρ"),
    ("ω", "α"), ("ω", "υ"), ("ω", "μ"),
    ("ξ", "ζ"), ("δ", "θ"), ("δ", "α"), ("δ", "ρ"),
    ("χ", "ψ"), ("χ", "κ"), ("ζ", "ξ"),
    ("κ", "α"), ("τ", "π"), ("μ", "π"),
]
OCR_CONFUSIONS: Dict[str, set] = defaultdict(set)
for a, b in OCR_CONFUSION_PAIRS:
    OCR_CONFUSIONS[a].add(b)
    OCR_CONFUSIONS[b].add(a)

# Single-letter valid standalone Greek words (exclude from w2-split check unless unaccented/corrupt)
VALID_SINGLE_W2 = {"ἡ", "ὁ", "ἢ", "ἤ", "ᾖ", "ῇ", "ὃ", "ὅ", "ἃ", "ὦ", "α", "η", "ο", "ω", "ᾧ", "ᾡ"}
# Valid enclitic + article/pronoun pairs (not accidental duplicates)
ALLOWED_ENCLITIC_PAIRS = {"του", "τησ", "των", "τουσ", "τασ", "σασ", "μασ", "μου", "σου", "τα", "αυτη", "ο", "η", "ει", "εν", "α", "εισ", "μη", "ου"}
# Valid Biblical/Greek repetitions where identical word repeats legitimately
ALLOWED_EXACT_REPEATS = {"ευγε", "ακουσατε", "εξεγειρου", "οιμοι", "γενοιτο"}

# Capital-letter specific initial OCR confusions (checked on raw first char)
UPPER_OCR_CONFUSIONS: Dict[str, set] = {
    "Κ": {"ο", "θ", "χ", "η", "ε", "α", "ν"},
    "Ο": {"θ", "α", "ε", "σ", "ω", "δ", "κ"},
    "Θ": {"ο", "ε", "β", "α"},
    "Π": {"η", "ν", "τ", "μ", "ρ"},
    "Η": {"π", "ν", "μ", "ι", "κ", "ο"},
    "Ν": {"η", "π", "μ", "κ", "υ"},
    "Τ": {"γ", "ι", "π", "υ", "λ"},
    "Γ": {"τ", "ι", "π", "ρ", "ν"},
    "Ι": {"τ", "λ", "ε", "η", "ι"},
    "Λ": {"δ", "α", "λ", "μ"},
    "Δ": {"λ", "α", "ο", "θ"},
    "Α": {"λ", "δ", "ο", "ε", "κ"},
    "Ε": {"σ", "ξ", "θ", "ο", "α"},
    "Σ": {"ε", "ξ", "ζ", "ο"},
    "Ξ": {"ε", "σ", "ζ"},
    "Β": {"ρ", "θ", "δ", "ε"},
    "Ρ": {"β", "φ", "π", "κ"},
    "Μ": {"ν", "π", "η", "μ"},
    "Φ": {"ψ", "θ", "ρ", "ο"},
    "Ψ": {"φ", "υ", "χ"},
    "Χ": {"κ", "υ", "γ", "λ"},
    "Ω": {"ο", "α", "μ"},
}

STRAY_SYMBOLS_RE = re.compile(r"[*_œ|~^@#\\§£\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f\ufeff\ufffd]")
MULTI_SPACE_RE = re.compile(r"  +")
SPACE_BEFORE_PUNCT_RE = re.compile(r" [,.;:·!?)]")
GLUED_PUNCT_RE = re.compile(r"([,.;:·!?)>])([^\s,.;:·!?)>\"'’”»«\d(\[<=-])")
REPEATED_TRIPLE_RE = re.compile(r"([α-ωΑ-Ω])\1\1")


def is_greek_letter(ch: str) -> bool:
    if not ch.isalpha():
        return False
    cp = ord(ch)
    return (0x0370 <= cp <= 0x03FF) or (0x1F00 <= cp <= 0x1FFF)


def is_latin_letter(ch: str) -> bool:
    cp = ord(ch)
    return (0x0041 <= cp <= 0x005A) or (0x0061 <= cp <= 0x007A)


def is_greek_lower(ch: str) -> bool:
    return is_greek_letter(ch) and ch.islower()


def is_greek_upper(ch: str) -> bool:
    return is_greek_letter(ch) and ch.isupper()


def norm_word(w: str) -> str:
    nfd = unicodedata.normalize("NFD", w)
    stripped = "".join(c for c in nfd if unicodedata.category(c) != "Mn")
    return stripped.lower().replace("ς", "σ")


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


def tokenize_greek_words(text: str) -> List[Tuple[int, int, str]]:
    """Return list of (start, end, word) for contiguous Greek-letter tokens."""
    tokens: List[Tuple[int, int, str]] = []
    n = len(text)
    i = 0
    while i < n:
        if is_greek_letter(text[i]):
            j = i + 1
            while j < n and is_greek_letter(text[j]):
                j += 1
            tokens.append((i, j, text[i:j]))
            i = j
        else:
            i += 1
    return tokens


def snippet_around(text: str, start: int, end: int, radius: int = 55) -> str:
    s = max(0, start - radius)
    e = min(len(text), end + radius)
    prefix = "…" if s > 0 else ""
    suffix = "…" if e < len(text) else ""
    return prefix + text[s:e] + suffix


def is_standard_abbrev(text: str, punct_idx: int) -> bool:
    """Check if the punctuation at punct_idx is part of a standard abbreviation."""
    if text[punct_idx] != ".":
        return False
    left_start = max(0, punct_idx - 10)
    right_end = min(len(text), punct_idx + 10)
    window = text[left_start:right_end]
    rel = punct_idx - left_start
    for abbr in COMMON_ABBREVS:
        pos = window.find(abbr)
        while pos != -1:
            if pos <= rel < pos + len(abbr):
                return True
            pos = window.find(abbr, pos + 1)
    # Single-letter dotted abbreviations like π.Χ. / κ.ά. / μ.μ.
    if punct_idx >= 1 and is_greek_letter(text[punct_idx - 1]):
        before = punct_idx == 1 or not is_greek_letter(text[punct_idx - 2])
        if before and punct_idx + 1 < len(text) and is_greek_letter(text[punct_idx + 1]):
            return True
    return False


def has_compound_prefix(nw: str) -> bool:
    for p in COMPOUND_PREFIXES:
        if nw.startswith(p) and len(nw) > len(p) + 2:
            return True
    return False


def is_roman_or_greek_numeral_token(raw: str, text: str, end: int) -> bool:
    if len(raw) <= 2 and end < len(text) and text[end] in ("'", "΄", "’", "ʼ"):
        return True
    return False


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


def scan_text(
    text: str,
    book_id: int,
    book_title: str,
    chapter: int,
    verse: int,
    field: str,
    freq: Counter,
    cap_freq: Counter,
    by_len_del: Dict[Tuple[int, int], List[str]],
    by_tail: Dict[str, List[Tuple[str, int]]],
    by_len: Dict[int, List[str]],
    is_intro: bool,
    lxx: str = "",
    kol: str = "",
    trem: str = "",
    add_candidate=None,
) -> None:
    if not text:
        return

    # 1. Latin letters embedded in Greek text
    i = 0
    n = len(text)
    while i < n:
        if is_latin_letter(text[i]):
            j = i + 1
            while j < n and is_latin_letter(text[j]):
                j += 1
            lat = text[i:j]
            # Grab surrounding token for context
            s = i
            while s > 0 and (text[s - 1].isalpha() or text[s - 1].isdigit()):
                s -= 1
            e = j
            while e < n and (text[e].isalpha() or text[e].isdigit()):
                e += 1
            tok = text[s:e]
            # Filter out obvious intentional long Latin/English words (>= 4 Latin chars with no Greek)
            if not (len(lat) >= 4 and tok == lat and lat.isascii()):
                add_candidate(
                    "latin_char",
                    tok,
                    f"Λατινικοί χαρακτήρες «{lat}» μέσα σε «{tok}»",
                    s,
                    e,
                )
            i = e
        else:
            i += 1

    # 2. Mixed-case & II-for-Pi, sigma errors, 3+ repeated letters, glued lower+Upper, O/H glued, digits in Greek
    tokens = tokenize_greek_words(text)
    tok_norms = [norm_word(t[2]) for t in tokens]

    for idx, (s, e, raw) in enumerate(tokens):
        nw = tok_norms[idx]

        # Embedded digits attached to Greek letters
        has_digit_before = s > 0 and text[s - 1].isdigit()
        has_digit_after = e < n and text[e].isdigit()
        if (has_digit_before or has_digit_after) and len(raw) >= 2:
            # Skip verse/chapter numbers glued? Actually flag unless it's ordinal like 1η, 2ο, 3ος, 4ης
            ds = s
            while ds > 0 and text[ds - 1].isdigit():
                ds -= 1
            de = e
            while de < n and text[de].isdigit():
                de += 1
            combined = text[ds:de]
            # Ignore standard Greek numeric ordinals like 1η, 2ος, 3ης, 4ο, 5ου, 6ων, 7ης, 10ου, etc.
            if not re.fullmatch(r"\d+(η|ο|ος|η|ης|ου|ων|α|ας|οι|ες|ον|ω|ῷ|ῇ|ῇς|ῶν|ό|ή|ά|α|ὸ|ὴ|ὰ|ε|έ|ές|ό|ός)", combined.lower()):
                if not re.fullmatch(r"(π\.?Χ\.?|μ\.?Χ\.?)", raw):
                    add_candidate(
                        "ocr_typo",
                        combined,
                        f"Ψηφία ενωμένα με ελληνικά γράμματα: «{combined}»",
                        ds,
                        de,
                    )

        # Double Iota OCR for Pi (ΙΙερὶ)
        if raw.startswith("ΙΙ") and len(raw) >= 3 and is_greek_lower(raw[2]):
            add_candidate(
                "mixed_case",
                raw,
                f"Πιθανό «ΙΙ» αντί «Π» σε «{raw}»",
                s,
                e,
            )

        # Mixed case & glued lower+Upper
        if len(raw) >= 2:
            has_lower = any(is_greek_lower(c) for c in raw)
            has_upper = any(is_greek_upper(c) for c in raw)
            if has_lower and has_upper:
                # Find transitions
                lower_to_upper = [
                    k for k in range(len(raw) - 1)
                    if is_greek_lower(raw[k]) and is_greek_upper(raw[k + 1])
                ]
                if lower_to_upper:
                    # e.g. υἱοὺςἸσραὴλ OR δῈ / ἸωᾺβ / ἐσταμΆτησε
                    k = lower_to_upper[0]
                    # Check if uppercase char carries an accent/tonos inside a lowercase word (OCR)
                    # vs genuine start of a proper name (glued space)
                    tail_after = raw[k + 1:]
                    if len(tail_after) >= 2 and any(is_greek_lower(c) for c in tail_after):
                        # Could be υἱοὺςἸσραὴλ or ἐσταμΆτησε
                        up_ch = raw[k + 1]
                        nfd_up = unicodedata.normalize("NFD", up_ch)
                        has_accent = any(unicodedata.category(c) == "Mn" for c in nfd_up)
                        # If raw[k] is final sigma or tail starts with capital breathing/proper name, glued
                        if raw[k] == "ς" or (not has_accent and raw[k + 1].isupper() and (
                            freq[norm_word(raw[:k + 1])] >= 20 or cap_freq[raw[k + 1:]] >= 5
                        )):
                            add_candidate(
                                "spacing_glued",
                                raw,
                                f"Λείπει κενό ανάμεσα σε «{raw[:k+1]}» και «{raw[k+1:]}»",
                                s,
                                e,
                            )
                        else:
                            add_candidate(
                                "mixed_case",
                                raw,
                                f"Ανάμικτα κεφαλαία/πεζά σε «{raw}»",
                                s,
                                e,
                            )
                    else:
                        add_candidate(
                            "mixed_case",
                            raw,
                            f"Ανάμικτα κεφαλαία/πεζά σε «{raw}»",
                            s,
                            e,
                        )
                else:
                    # Upper followed by lower — check if 2+ uppercase then lowercase (e.g. ΑΒραὰμ or ΤΟΣο)
                    up_count = 0
                    while up_count < len(raw) and is_greek_upper(raw[up_count]):
                        up_count += 1
                    if up_count >= 2:
                        add_candidate(
                            "mixed_case",
                            raw,
                            f"Πολλαπλά κεφαλαία στην αρχή της λέξης «{raw}»",
                            s,
                            e,
                        )
                    elif raw[0] in ("Ο", "Η") and freq[nw] <= 2 and freq[norm_word(raw[1:])] >= 20 and len(raw) >= 4:
                        # Oβασιλιᾶς -> Ὁ βασιλιᾶς
                        add_candidate(
                            "spacing_glued",
                            raw,
                            f"Λείπει κενό μετά το «{raw[0]}» σε «{raw}»",
                            s,
                            e,
                        )

        # Sigma errors
        for k, ch in enumerate(raw):
            if ch == "ς" and k < len(raw) - 1 and is_greek_letter(raw[k + 1]):
                add_candidate(
                    "sigma_error",
                    raw,
                    f"Τελικό σίγμα «ς» μέσα στη λέξη «{raw}» (ίσως λείπει κενό)",
                    s,
                    e,
                )
                break
        if len(raw) >= 2 and raw[-1] == "σ":
            if not (e < n and text[e] == "."):
                add_candidate(
                    "sigma_error",
                    raw,
                    f"Μεσό σίγμα «σ» στο τέλος της λέξης «{raw}» αντί για «ς»",
                    s,
                    e,
                )

        # Triple identical normalized Greek letters (e.g. ννν, λλλ)
        m3 = REPEATED_TRIPLE_RE.search(nw)
        if m3 and len(nw) >= 4:
            # Skip authentic interjections like ααα / ωωω if any? Still worth showing
            add_candidate(
                "ocr_typo",
                raw,
                f"Τρία όμοια συνεχόμενα γράμματα «{m3.group(0)}» σε «{raw}»",
                s,
                e,
            )

        # Rare long lowercase word glued together
        if (
            raw.islower()
            and freq[nw] <= 2
            and len(nw) >= 8
            and not has_compound_prefix(nw)
        ):
            for split_at in range(2, len(nw) - 2):
                a = nw[:split_at]
                b = nw[split_at:]
                if len(a) >= 2 and len(b) >= 3:
                    # Prefer splits with high frequencies and avoid tiny ending suffixes
                    if freq[a] >= 120 and freq[b] >= 120:
                        # Avoid splitting normal Greek verb/noun suffixes or common prepositional compounds
                        if a in ("ου", "μη", "να", "τα", "το", "τη", "με", "σε", "δε", "αν", "εν", "εκ", "εξ", "επ", "κα", "πα", "πρ", "συ", "υπ", "απ", "αφ", "δι", "εφ"):
                            continue
                        if b in ("μου", "σου", "του", "τησ", "των", "τουσ", "τασ", "τον", "την", "αυτου", "αυτησ", "αυτων", "εμου", "εσου", "ειναι", "μεν", "γαρ", "ουν", "οτι", "αλλα"):
                            if freq[nw] <= 1:
                                add_candidate(
                                    "spacing_glued",
                                    raw,
                                    f"Πιθανή κολλημένη λέξη «{raw}» ({a} + {b})",
                                    s,
                                    e,
                                )
                                break
                        else:
                            # Higher bar for arbitrary two-word splits
                            if freq[a] >= 250 and freq[b] >= 250 and len(a) >= 3 and len(b) >= 4:
                                # Also skip known word-forming pieces like "μας"/"σας" handled above
                                if raw[split_at - 1] == "ς":
                                    pass
                                add_candidate(
                                    "spacing_glued",
                                    raw,
                                    f"Πιθανή κολλημένη λέξη «{raw}» ({a} + {b})",
                                    s,
                                    e,
                                )
                                break

    # 3. Spaced-out letters (3+ single Greek letters separated by single spaces)
    i_tok = 0
    while i_tok < len(tokens):
        if len(tokens[i_tok][2]) == 1:
            j_tok = i_tok + 1
            while (
                j_tok < len(tokens)
                and len(tokens[j_tok][2]) == 1
                and text[tokens[j_tok - 1][1]:tokens[j_tok][0]] in (" ", "  ")
            ):
                j_tok += 1
            if j_tok - i_tok >= 3:
                span_s = tokens[i_tok][0]
                span_e = tokens[j_tok - 1][1]
                phrase = text[span_s:span_e]
                joined = "".join(t[2] for t in tokens[i_tok:j_tok])
                add_candidate(
                    "spacing_split",
                    phrase,
                    f"Αραιωμένα γράμματα «{phrase}» (πιθανό «{joined}»)",
                    span_s,
                    span_e,
                )
            i_tok = j_tok
        else:
            i_tok += 1

    # 4. Split words (two adjacent Greek words separated by space(s))
    for idx in range(len(tokens) - 1):
        s1, e1, w1 = tokens[idx]
        s2, e2, w2 = tokens[idx + 1]
        sep = text[e1:s2]
        if sep not in (" ", "  ", "\t"):
            continue
        nw1 = tok_norms[idx]
        nw2 = tok_norms[idx + 1]
        if is_roman_or_greek_numeral_token(w2, text, e2):
            continue
        # Skip already-flagged spaced-out runs of 3+ single letters
        if len(w1) == 1 and len(w2) == 1:
            continue
        joined_norm = nw1 + nw2
        jfreq = freq[joined_norm]
        if jfreq < 5:
            continue
        phrase = text[s1:e2]
        flag = False
        if len(w2) == 1 and jfreq >= 5:
            # Skip valid standalone single-letter Greek words (articles/pronouns: ἡ, ὁ, ἢ, ᾧ, ...)
            # Keep broken final sigma 'ς', single consonants, or malformed breathings like 'ῷ'/'ᾦ'/'ἠ'
            if w2.lower() in VALID_SINGLE_W2:
                flag = False
            else:
                # e.g. ὅμω ς, ἔλθῃ ς, πᾶ ς, καὶ ἠ, ἐν ῷ
                flag = True
        elif len(w1) == 1 and jfreq >= 15:
            # Skip normal articles ὁ/ἡ/ο/η unless w2 is rare OR known split pattern (ἡ μέραν, ἡ μπορ*, ἢ μπόρ*)
            if nw1 in ("ο", "η"):
                if freq[nw2] <= 5 or (
                    w1 in ("ἡ", "ἢ") and (
                        nw2 in ("μεραν", "μερα", "μερων", "μεραι", "μερασ")
                        or nw2.startswith("μπορ")
                    )
                ):
                    flag = True
            elif nw1 == "α" and freq[nw2] >= 50:
                flag = False
            elif freq[nw2] <= 10 or (w1.islower() and w2.islower() and jfreq >= 40 and nw1 not in ("α", "ο", "η", "ω")):
                flag = True
        elif len(w1) >= 2 and len(w2) >= 2 and jfreq >= 15:
            # Skip classic false-positive phrase "μὰ τὴν" (swearing "by the ...")
            if nw1 == "μα" and nw2 == "την":
                flag = False
            # Classic split word: νὸ μίζεις, κα ταισχύνην, ὅπως δήποτε
            elif (freq[nw1] <= 10 or freq[nw2] <= 10) and not (w1.islower() and w2[0].isupper()):
                flag = True
            elif nw1 == "οπωσ" and nw2.startswith("δηποτε"):
                flag = True
            elif (freq[nw1] <= 25 and freq[nw2] <= 25 and jfreq >= 50):
                flag = True
        if flag:
            add_candidate(
                "spacing_split",
                phrase,
                f"Πιθανό παράξενο κενό μέσα στη λέξη «{phrase}» (ένωση: {joined_norm})",
                s1,
                e2,
            )

    # 5. OCR 1-edit word typos (high precision)
    for idx, (s, e, raw) in enumerate(tokens):
        nw = tok_norms[idx]
        if len(nw) < 3:
            continue
        f_nw = freq[nw]
        if f_nw > 3:
            continue
        if is_roman_or_greek_numeral_token(raw, text, e):
            continue
        # Skip ALL-CAPS short acronyms / numerals
        if raw.isupper() and len(raw) <= 4:
            continue
        # Skip mixed-case (already caught)
        if any(is_greek_lower(c) for c in raw) and any(is_greek_upper(c) for c in raw[1:]):
            continue
        # Skip if raw contains digits/latin (already caught)
        best_target = None
        best_score = 0
        best_kind = ""

        # 5a. Initial letter OCR confusion (len >= 4, e.g. Κταν -> οταν, ψαγῇ -> φαγη)
        if len(nw) >= 4:
            tail = nw[1:]
            allowed_first = OCR_CONFUSIONS.get(nw[0], set())
            if raw[0].isupper():
                allowed_first = allowed_first | UPPER_OCR_CONFUSIONS.get(raw[0], set())
            for cand in by_tail.get(tail, ()):
                cw, cf = cand
                if cw == nw or cf < 30:
                    continue
                if cw[0] in allowed_first:
                    if cf > best_score:
                        best_score = cf
                        best_target = cw
                        best_kind = f"αρχικό γράμμα «{raw[0]}» → «{cw[0]}»"

        # 5b. Internal single substitution or transposition strictly in positions 1..len-3
        # (never touching the last 2 inflectional ending letters!)
        if best_target is None and f_nw <= 2 and len(nw) >= 5:
            # Skip mid-sentence capitalized proper names unless target is also common capitalized
            is_cap = raw[0].isupper()
            prev_char = text[s - 1] if s > 0 else " "
            # Check if start of sentence
            j_prev = s - 1
            while j_prev >= 0 and text[j_prev] in " «\"'(<-":
                j_prev -= 1
            at_sent_start = j_prev < 0 or text[j_prev] in ".!?·:;\n"
            skip_proper = is_cap and not at_sent_start

            max_pos = len(nw) - 2  # exclusive; so 1 .. len-3 inclusive
            if not skip_proper:
                # Substitution inside stem
                for pos in range(1, max_pos):
                    orig_ch = nw[pos]
                    for rep in OCR_CONFUSIONS.get(orig_ch, ()):
                        cand = nw[:pos] + rep + nw[pos + 1:]
                        cf = freq.get(cand, 0)
                        if cf >= 40 and cf > best_score:
                            best_score = cf
                            best_target = cand
                            best_kind = f"αντικατάσταση «{orig_ch}» → «{rep}»"
                # Adjacent transposition inside stem
                for pos in range(1, max_pos - 1):
                    if nw[pos] != nw[pos + 1]:
                        cand = nw[:pos] + nw[pos + 1] + nw[pos] + nw[pos + 2:]
                        cf = freq.get(cand, 0)
                        if cf >= 40 and cf > best_score:
                            best_score = cf
                            best_target = cand
                            best_kind = "αντιμετάθεση γραμμάτων"

                # 5c. Single missing/extra letter inside stem (len >= 6, higher freq bar to stay clean)
                if best_target is None and len(nw) >= 6:
                    # Delete one internal char from nw -> matches freq >= 80
                    for pos in range(1, max_pos):
                        cand = nw[:pos] + nw[pos + 1:]
                        cf = freq.get(cand, 0)
                        if cf >= 80 and cf > best_score:
                            best_score = cf
                            best_target = cand
                            best_kind = f"επιπλέον γράμμα «{nw[pos]}»"
                    # Insert one internal char into nw -> matches freq >= 80
                    if best_target is None:
                        for pos in range(1, max_pos + 1):
                            for cw in by_len_del.get((len(nw) + 1, pos), ()):
                                if cw[:pos] == nw[:pos] and cw[pos + 1:] == nw[pos:]:
                                    cf = freq[cw]
                                    if cf >= 80 and cf > best_score:
                                        best_score = cf
                                        best_target = cw
                                        best_kind = f"λείπει γράμμα «{cw[pos]}»"

        if best_target is not None:
            add_candidate(
                "ocr_typo",
                raw,
                f"Πιθανό τυπογραφικό/OCR ({best_kind}): «{raw}» → μοιάζει με «{best_target}» (συχν. {best_score})",
                s,
                e,
            )

    # 6. Duplicate consecutive words (without intervening sentence punctuation)
    for idx in range(len(tokens) - 1):
        s1, e1, w1 = tokens[idx]
        s2, e2, w2 = tokens[idx + 1]
        sep = text[e1:s2]
        if not sep or any(p in sep for p in ".!?;:·,()<>\"'«»—–-[]"):
            continue
        if len(w1) == 1 and len(w2) == 1:
            continue
        nw1 = tok_norms[idx]
        nw2 = tok_norms[idx + 1]
        # Skip valid Greek enclitic + article/pronoun pairs like "του τοῦ", "σας σᾶς", "μας μᾶς"
        if nw1 == nw2 and nw1 not in ALLOWED_DUPLICATES and nw1 not in ALLOWED_EXACT_REPEATS:
            if w1 != w2 and nw1 in ALLOWED_ENCLITIC_PAIRS:
                continue
            phrase = text[s1:e2]
            add_candidate(
                "duplicate_word",
                phrase,
                f"Επαναλαμβανόμενη λέξη «{phrase}»",
                s1,
                e2,
            )

    # 7. Punctuation, stray symbols, detached diacritics, multiple spaces, glued punctuation
    # Detached spacing diacritics followed by space or Greek letter
    for idx_c, ch in enumerate(text):
        if ch in SPACING_DIACRITICS:
            nxt = text[idx_c + 1] if idx_c + 1 < n else ""
            prv = text[idx_c - 1] if idx_c > 0 else ""
            # Allow ΄ (U+0384) right after Greek numeral letters (Α΄, Β΄, Ο΄)
            if ch in ("\u0384", "\u02b9") and prv and is_greek_upper(prv):
                continue
            # Flag spacing breathings detached before space (῾  or ᾿ )
            if ch in ("\u1ffe", "\u1fbd", "\u1fbf") and (nxt == " " or not nxt):
                add_candidate(
                    "ocr_typo",
                    text[max(0, idx_c - 2):min(n, idx_c + 4)],
                    "Αποκομμένο πνεύμα/τόνος OCR",
                    max(0, idx_c - 1),
                    min(n, idx_c + 2),
                )

    for m in STRAY_SYMBOLS_RE.finditer(text):
        ch = m.group(0)
        s = max(0, m.start() - 3)
        e = min(n, m.end() + 3)
        add_candidate(
            "punctuation_symbol",
            text[s:e],
            f"Ασυνήθιστο σύμβολο {ch!r}",
            s,
            e,
        )

    # Stray '=' outside (=...) or <=...> glosses
    for m in re.finditer(r"=", text):
        pos = m.start()
        prv = text[pos - 1] if pos > 0 else ""
        nxt = text[pos + 1] if pos + 1 < n else ""
        if prv not in ("(", "<", " ") and nxt not in ("(", "<", " "):
            s = max(0, pos - 4)
            e = min(n, pos + 5)
            add_candidate(
                "punctuation_symbol",
                text[s:e],
                "Ασυνήθιστο σύμβολο «=»",
                s,
                e,
            )

    # Multiple spaces
    for m in MULTI_SPACE_RE.finditer(text):
        s = max(0, m.start() - 8)
        e = min(n, m.end() + 8)
        add_candidate(
            "spacing_split",
            text[s:e],
            "Πολλαπλά συνεχόμενα κενά",
            s,
            e,
        )

    # Space before punctuation
    for m in SPACE_BEFORE_PUNCT_RE.finditer(text):
        # Ignore spacing before ')' only if unusual; ignore inside math/etc.
        s = max(0, m.start() - 6)
        e = min(n, m.end() + 4)
        add_candidate(
            "punctuation_symbol",
            text[s:e],
            f"Κενό πριν από σημείο στίξης «{m.group(0).strip()}»",
            s,
            e,
        )

    # Glued punctuation followed by Greek letter without space
    for m in GLUED_PUNCT_RE.finditer(text):
        p_idx = m.start(1)
        nxt = m.group(2)
        if not is_greek_letter(nxt):
            continue
        if m.group(1) == "." and is_standard_abbrev(text, p_idx):
            continue
        # Skip valid Greek hypodiastole ὅ,τι / ό,τι (but keep ὅ,τὶ with wrong grave accent!)
        if m.group(1) == "," and p_idx >= 1 and text[p_idx - 1] in ("ὅ", "ό", "Ὅ", "Ό"):
            if text[p_idx + 1:p_idx + 3] == "τι" and (p_idx + 3 >= n or not is_greek_letter(text[p_idx + 3])):
                continue
        s = max(0, p_idx - 8)
        e = min(n, m.end(2) + 8)
        add_candidate(
            "spacing_glued",
            text[s:e],
            f"Λείπει κενό μετά το «{m.group(1)}»",
            s,
            e,
        )

    # Check << / >> / (( / )) inside single text
    for dbl in ("<<", ">>", "((", "))"):
        pos = text.find(dbl)
        if pos != -1:
            add_candidate(
                "punctuation_symbol",
                text[max(0, pos - 6):min(n, pos + 8)],
                f"Διπλό σύμβολο στίξης «{dbl}»",
                max(0, pos - 6),
                min(n, pos + 8),
            )

    # Unmatched ( / ) or < / > — for intros check directly; for verses check at chapter level in main()
    if is_intro:
        if text.count("(") != text.count(")"):
            add_candidate(
                "punctuation_symbol",
                text[:80] if len(text) > 80 else text,
                f"Μη ζευγαρωμένες παρενθέσεις: «(»={text.count('(')}, «)»={text.count(')')}",
                0,
                min(len(text), 40),
            )
        if text.count("<") != text.count(">"):
            add_candidate(
                "punctuation_symbol",
                text[:80] if len(text) > 80 else text,
                f"Μη ζευγαρωμένα εισαγωγικά: «<»={text.count('<')}, «>»={text.count('>')}",
                0,
                min(len(text), 40),
            )


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--db", type=Path, default=DB_GZ_DEFAULT)
    parser.add_argument("--out-dir", type=Path, default=SCRATCH_DEFAULT)
    args = parser.parse_args()

    args.out_dir.mkdir(parents=True, exist_ok=True)

    with tempfile.NamedTemporaryFile(suffix=".db", delete=False) as tf:
        with gzip.open(args.db, "rb") as f:
            tf.write(f.read())
        db_path = tf.name

    try:
        con = sqlite3.connect(db_path)
        books = list(
            con.execute(
                "SELECT id, slug, title, short_title, category, sort_order, chapter_count, intro_text "
                "FROM books ORDER BY sort_order ASC"
            )
        )
        verses = list(
            con.execute(
                "SELECT v.id, v.book_id, b.title, v.chapter, v.verse, "
                "v.lxx_text, v.kolitsaras_text, v.trempelas_text "
                "FROM verses v JOIN books b ON b.id = v.book_id "
                "ORDER BY b.sort_order ASC, v.chapter ASC, v.verse ASC, v.id ASC"
            )
        )
        con.close()
    finally:
        if os.path.exists(db_path):
            os.unlink(db_path)

    # Deduplicate cleaned introductions
    intro_groups: Dict[str, Dict] = {}
    for b_id, slug, title, short_title, category, sort_order, ch_count, intro_raw in books:
        cleaned = clean_intro_text(intro_raw or "")
        if not cleaned:
            continue
        if cleaned not in intro_groups:
            intro_groups[cleaned] = {
                "book_id": b_id,
                "book_ids": [b_id],
                "book_titles": [title],
                "sort_order": sort_order,
                "text": cleaned,
            }
        else:
            intro_groups[cleaned]["book_ids"].append(b_id)
            intro_groups[cleaned]["book_titles"].append(title)

    all_intros = []
    for entry in sorted(intro_groups.values(), key=lambda x: x["sort_order"]):
        all_intros.append(
            {
                "book_id": entry["book_id"],
                "book_ids": entry["book_ids"],
                "group_title": build_group_title(entry["book_titles"], entry["book_ids"]),
                "book_titles": entry["book_titles"],
                "char_count": len(entry["text"]),
                "text": entry["text"],
            }
        )

    # Build corpus-wide normalized word frequency counts
    freq: Counter = Counter()
    cap_freq: Counter = Counter()
    for intro in all_intros:
        for _, _, w in tokenize_greek_words(intro["text"]):
            freq[norm_word(w)] += 1
            if w[0].isupper():
                cap_freq[w] += 1
    for _, _, _, _, _, lxx, kol, trem in verses:
        for txt in (lxx, kol, trem):
            if not txt:
                continue
            for _, _, w in tokenize_greek_words(txt):
                freq[norm_word(w)] += 1
                if w[0].isupper():
                    cap_freq[w] += 1

    print(f"Loaded {len(books)} books ({len(all_intros)} unique non-empty intros), {len(verses)} verses")
    print(f"Unique normalized words: {len(freq):,}, total tokens: {sum(freq.values()):,}")

    # Build fast OCR lookup indices over frequent words
    by_tail: Dict[str, List[Tuple[str, int]]] = defaultdict(list)
    by_len: Dict[int, List[str]] = defaultdict(list)
    by_len_del: Dict[Tuple[int, int], List[str]] = defaultdict(list)
    for w, c in freq.items():
        if c >= 30 and len(w) >= 4:
            by_tail[w[1:]].append((w, c))
        if c >= 80 and len(w) >= 6:
            by_len[len(w)].append(w)
            for pos in range(1, len(w) - 2):
                by_len_del[(len(w), pos)].append(w)

    # Scan all verses
    candidates: List[Dict] = []
    seen_keys = set()

    for _, book_id, book_title, chapter, verse, lxx, kol, trem in verses:
        lxx = lxx or ""
        kol = kol or ""
        trem = trem or ""

        # Truncation check
        lengths = {"lxx": len(lxx.strip()), "kol": len(kol.strip()), "trem": len(trem.strip())}
        for field_key, f_len in lengths.items():
            others = sorted(v for k, v in lengths.items() if k != field_key)
            med = others[1]  # max of other two (or avg)
            min_other = others[0]
            if med >= 80 and min_other >= 50 and (f_len == 0 or f_len < 0.15 * min_other):
                txt = {"lxx": lxx, "kol": kol, "trem": trem}[field_key]
                candidates.append(
                    {
                        "book_id": book_id,
                        "book_title": book_title,
                        "chapter": chapter,
                        "verse": verse,
                        "field": field_key,
                        "category": "truncation",
                        "token": txt[:60],
                        "snippet": txt[:120] if txt else "(κενό)",
                        "hint": f"Πιθανώς κομμένο/κενό κείμενο ({f_len} χαρ. έναντι {lengths})",
                        "lxx": lxx,
                        "kol": kol,
                        "trem": trem,
                    }
                )

        for field_key, txt in (("lxx", lxx), ("kol", kol), ("trem", trem)):
            def _add(cat: str, token: str, hint: str, s: int, e: int, _fk=field_key, _txt=txt) -> None:
                key = (book_id, chapter, verse, _fk, cat, s, e)
                if key in seen_keys:
                    return
                seen_keys.add(key)
                candidates.append(
                    {
                        "book_id": book_id,
                        "book_title": book_title,
                        "chapter": chapter,
                        "verse": verse,
                        "field": _fk,
                        "category": cat,
                        "token": token,
                        "snippet": snippet_around(_txt, s, e),
                        "hint": hint,
                        "lxx": lxx,
                        "kol": kol,
                        "trem": trem,
                    }
                )

            scan_text(
                txt,
                book_id=book_id,
                book_title=book_title,
                chapter=chapter,
                verse=verse,
                field=field_key,
                freq=freq,
                cap_freq=cap_freq,
                by_len_del=by_len_del,
                by_tail=by_tail,
                by_len=by_len,
                is_intro=False,
                lxx=lxx,
                kol=kol,
                trem=trem,
                add_candidate=_add,
            )

    # Also check chapter-level unmatched < / > and ( / ) (skips multi-verse quotes like Gen 1:14-15!)
    chapters: Dict[Tuple[int, str, int, str], List[Tuple[int, str, str, str, str]]] = defaultdict(list)
    for _, book_id, book_title, chapter, verse, lxx, kol, trem in verses:
        chapters[(book_id, book_title, chapter, "lxx")].append((verse, lxx or "", lxx or "", kol or "", trem or ""))
        chapters[(book_id, book_title, chapter, "kol")].append((verse, kol or "", lxx or "", kol or "", trem or ""))
        chapters[(book_id, book_title, chapter, "trem")].append((verse, trem or "", lxx or "", kol or "", trem or ""))

    for (book_id, book_title, chapter, field_key), ch_verses in chapters.items():
        for open_ch, close_ch, label in (("<", ">", "εισαγωγικά"), ("(", ")", "παρενθέσεις")):
            stack: List[Tuple[int, str, str, str, str, int]] = []
            for v_num, txt, lxx, kol, trem in ch_verses:
                for ci, c in enumerate(txt):
                    if c == open_ch:
                        stack.append((v_num, txt, lxx, kol, trem, ci))
                    elif c == close_ch:
                        if stack:
                            stack.pop()
                        else:
                            # Stray closing delimiter with no matching opener in this chapter
                            candidates.append(
                                {
                                    "book_id": book_id,
                                    "book_title": book_title,
                                    "chapter": chapter,
                                    "verse": v_num,
                                    "field": field_key,
                                    "category": "punctuation_symbol",
                                    "token": snippet_around(txt, ci, ci + 1, radius=20),
                                    "snippet": snippet_around(txt, ci, ci + 1, radius=55),
                                    "hint": f"Μη ζευγαρωμένο κλείσιμο «{close_ch}» ({label})",
                                    "lxx": lxx,
                                    "kol": kol,
                                    "trem": trem,
                                }
                            )
            # Only report unclosed openers if there are 1-3 left (avoid noise if a single chapter has massive multi-chapter speech)
            for v_num, txt, lxx, kol, trem, ci in stack:
                candidates.append(
                    {
                        "book_id": book_id,
                        "book_title": book_title,
                        "chapter": chapter,
                        "verse": v_num,
                        "field": field_key,
                        "category": "punctuation_symbol",
                        "token": snippet_around(txt, ci, ci + 1, radius=20),
                        "snippet": snippet_around(txt, ci, ci + 1, radius=55),
                        "hint": f"Μη ζευγαρωμένο άνοιγμα «{open_ch}» ({label})",
                        "lxx": lxx,
                        "kol": kol,
                        "trem": trem,
                    }
                )

    # Also run deterministic scan on intros and attach hits to each intro entry (as extra hints for AI)
    intro_det_total = 0
    for intro in all_intros:
        det_hits: List[Dict] = []

        def _add_intro(cat: str, token: str, hint: str, s: int, e: int, _txt=intro["text"]) -> None:
            det_hits.append(
                {
                    "category": cat,
                    "token": token,
                    "hint": hint,
                    "snippet": snippet_around(_txt, s, e, radius=45),
                }
            )

        scan_text(
            intro["text"],
            book_id=intro["book_id"],
            book_title=intro["group_title"],
            chapter=0,
            verse=0,
            field="intro",
            freq=freq,
            cap_freq=cap_freq,
            by_len_del=by_len_del,
            by_tail=by_tail,
            by_len=by_len,
            is_intro=True,
            add_candidate=_add_intro,
        )
        intro["det_hits"] = det_hits
        intro_det_total += len(det_hits)

    # Save outputs
    intros_path = args.out_dir / "all_intros.json"
    cands_path = args.out_dir / "raw_candidates.json"
    with intros_path.open("w", encoding="utf-8") as f:
        json.dump(all_intros, f, ensure_ascii=False, indent=2)
    with cands_path.open("w", encoding="utf-8") as f:
        json.dump(candidates, f, ensure_ascii=False, indent=2)

    cat_counts = Counter(c["category"] for c in candidates)
    field_counts = Counter(c["field"] for c in candidates)
    print(f"\nVerse candidates: {len(candidates)} (plus {intro_det_total} deterministic hints inside intros)")
    print("By category:")
    for k, v in sorted(cat_counts.items(), key=lambda x: -x[1]):
        print(f"  {k:22s}: {v}")
    print("By field:")
    for k, v in sorted(field_counts.items(), key=lambda x: -x[1]):
        print(f"  {k:10s}: {v}")

    # Verify Judith 10:1 ground truth
    judith_hits = [
        c for c in candidates
        if c["book_id"] == 19 and c["chapter"] == 10 and c["verse"] == 1
    ]
    print(f"\nJudith 10:1 hits ({len(judith_hits)}):")
    for h in judith_hits:
        print(f"  [{h['field']}] {h['category']}: {h['token']!r} — {h['hint']}")


if __name__ == "__main__":
    main()
