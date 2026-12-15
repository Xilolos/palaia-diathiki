#!/usr/bin/env python3
"""
Scrape the Old Testament (LXX + Kolitsaras + Trempelas commentaries) from bibles.gr
and build the offline SQLite database at app/src/main/assets/old_testament.db.
"""

from __future__ import annotations

import concurrent.futures
import gzip
import html
import os
import re
import shutil
import sqlite3
import sys
import time
import unicodedata
import urllib.error
import urllib.request
from dataclasses import dataclass
from html.parser import HTMLParser
from pathlib import Path
from typing import Dict, List, Optional, Tuple

BASE_URL = "https://bibles.gr"
ROOT_DIR = Path(__file__).resolve().parent.parent
CACHE_DIR = Path(__file__).resolve().parent / "cache"
DB_PATH = ROOT_DIR / "app" / "src" / "main" / "assets" / "old_testament.db"

DROP_CAPS = "ΑΒΓΔΕΖΗΘΙΚΛΜΝΞΟΠΡΣΤΥΦΧΨΩ"  # E36..E59 (24 letters)
IGNORED_IMAGES = {"E28.jpg", "E30.jpg", "E31.gif"}


@dataclass(frozen=True)
class BookSpec:
    slug: str
    title: str
    short_title: str
    category: str  # historical | poetic | prophetic
    index_page: Optional[str]  # page listing chapters, None if chapters are directly specified
    chapter_pages: Optional[List[str]] = None
    intro_page: Optional[str] = None


BOOKS: List[BookSpec] = [
    # Historical (24)
    BookSpec("genesis", "Γένεσις", "Γένεσις", "historical", "genesis.html", intro_page="genesis00.html"),
    BookSpec("exodos", "Ἔξοδος", "Έξοδος", "historical", "exodos.html", intro_page="exodos00.html"),
    BookSpec("leyitikon", "Λευϊτικόν", "Λευϊτικόν", "historical", "leyitikon.html", intro_page="leyitikon00.html"),
    BookSpec("arithmoi", "Ἀριθμοί", "Αριθμοί", "historical", "arithmoi.html", intro_page="arithmoi00.html"),
    BookSpec("deyteronomion", "Δευτερονόμιον", "Δευτερονόμιον", "historical", "deyteronomion.html", intro_page="deyteronomion00.html"),
    BookSpec("ihsoys", "Ἰησοῦς τοῦ Ναυῆ", "Ιησούς Ναυή", "historical", "ihsoys.html", intro_page="ihsoys00.html"),
    BookSpec("kritai", "Κριταί", "Κριταί", "historical", "kritai.html", intro_page="kritai00.html"),
    BookSpec("royth", "Ῥούθ", "Ρούθ", "historical", "royth.html", intro_page="royth00.html"),
    BookSpec("basileion-1", "Βασιλειῶν Α΄", "Βασ. Α΄", "historical", "basileion-1.html", intro_page="basileion00.html"),
    BookSpec("basileion-2", "Βασιλειῶν Β΄", "Βασ. Β΄", "historical", "basileion-2.html", intro_page="basileion00.html"),
    BookSpec("basileion-3", "Βασιλειῶν Γ΄", "Βασ. Γ΄", "historical", "basileion-3.html", intro_page="basileion00.html"),
    BookSpec("basileion-4", "Βασιλειῶν Δ΄", "Βασ. Δ΄", "historical", "basileion-4.html", intro_page="basileion00.html"),
    BookSpec("paraleipomenon-1", "Παραλειπομένων Α΄", "Παραλ. Α΄", "historical", "paraleipomenon-1.html", intro_page="paraleipomenon.html"),
    BookSpec("paraleipomenon-2", "Παραλειπομένων Β΄", "Παραλ. Β΄", "historical", "paraleipomenon-2.html", intro_page="paraleipomenon.html"),
    BookSpec("esdras-1", "Ἔσδρας Α΄", "Έσδρας Α΄", "historical", "esdras-1.html", intro_page="esdras-100.html"),
    BookSpec("esdras-2", "Ἔσδρας Β΄", "Έσδρας Β΄", "historical", "esdras-2.html", intro_page="esdras-200.html"),
    BookSpec("neemias", "Νεεμίας", "Νεεμίας", "historical", "neemias.html", intro_page="neemias00.html"),
    BookSpec("tobit", "Τωβίτ", "Τωβίτ", "historical", "tobit.html", intro_page="tobit00.html"),
    BookSpec("ioydith", "Ἰουδίθ", "Ιουδίθ", "historical", "ioydith.html", intro_page="ioydith00.html"),
    BookSpec("esthir", "Ἐσθήρ", "Εσθήρ", "historical", "esthir.html", intro_page="esthir00.html"),
    BookSpec("makkabaion-1", "Μακκαβαίων Α΄", "Μακκ. Α΄", "historical", "makkabaion-1.html", intro_page="makkabaion00.html"),
    BookSpec("makkabaion-2", "Μακκαβαίων Β΄", "Μακκ. Β΄", "historical", "makkabaion-2.html", intro_page="makkabaion00.html"),
    BookSpec("makkabaion-3", "Μακκαβαίων Γ΄", "Μακκ. Γ΄", "historical", "makkabaion-3.html", intro_page="makkabaion00.html"),
    BookSpec("makkabaion-4", "Μακκαβαίων Δ΄", "Μακκ. Δ΄", "historical", "makkabaion-4.html", intro_page="makkabaion00.html"),
    # Poetic & Wisdom (7)
    BookSpec("psalmoi", "Ψαλμοί", "Ψαλμοί", "poetic", "psalmoi.html", intro_page="psalmos00.html"),
    BookSpec("iob", "Ἰώβ", "Ιώβ", "poetic", "iob.html", intro_page="iob00.html"),
    BookSpec("paroimiai", "Παροιμίαι Σολομῶντος", "Παροιμίαι", "poetic", "paroimiai.html", intro_page="paroimiai00.html"),
    BookSpec("ekklisiastis", "Ἐκκλησιαστής", "Εκκλησιαστής", "poetic", "ekklisiastis.html", intro_page="ekklisiastis00.html"),
    BookSpec("asma", "Ἆσμα Ἀσμάτων", "Άσμα Ασμάτων", "poetic", "asma.html", intro_page="asma00.html"),
    BookSpec("sofia", "Σοφία Σολομῶντος", "Σοφ. Σολ.", "poetic", "sofia.html", intro_page="sofia00.html"),
    BookSpec("seirax", "Σοφία Σειράχ", "Σοφ. Σειράχ", "poetic", "seirax.html", intro_page="seirax00.html"),
    # Prophetic — 12 Minor Prophets + 7 Major Prophets (19)
    BookSpec("osie", "Ὡσηέ", "Ωσηέ", "prophetic", None, [f"osie{i:02d}.html" for i in range(1, 15)], "profitis.html"),
    BookSpec("amos", "Ἀμώς", "Αμώς", "prophetic", None, [f"amos{i:02d}.html" for i in range(1, 10)], "profitis.html"),
    BookSpec("mixaias", "Μιχαίας", "Μιχαίας", "prophetic", None, [f"mixaias{i:02d}.html" for i in range(1, 8)], "profitis.html"),
    BookSpec("ioil", "Ἰωήλ", "Ιωήλ", "prophetic", None, [f"ioil{i:02d}.html" for i in range(1, 5)], "profitis.html"),
    BookSpec("obdioy", "Ὀβδιού", "Οβδιού", "prophetic", None, ["obdioy.html"], "profitis.html"),
    BookSpec("ionas", "Ἰωνᾶς", "Ιωνάς", "prophetic", None, [f"ionas{i:02d}.html" for i in range(1, 5)], "profitis.html"),
    BookSpec("naoym", "Ναούμ", "Ναούμ", "prophetic", None, [f"naoym{i:02d}.html" for i in range(1, 4)], "profitis.html"),
    BookSpec("ambakoym", "Ἀμβακούμ", "Αμβακούμ", "prophetic", None, [f"ambakoym{i:02d}.html" for i in range(1, 4)], "profitis.html"),
    BookSpec("sofonias", "Σοφονίας", "Σοφονίας", "prophetic", None, [f"sofonias{i:02d}.html" for i in range(1, 4)], "profitis.html"),
    BookSpec("aggaios", "Ἀγγαῖος", "Αγγαίος", "prophetic", None, [f"aggaios{i:02d}.html" for i in range(1, 3)], "profitis.html"),
    BookSpec("zaxarias", "Ζαχαρίας", "Ζαχαρίας", "prophetic", None, [f"zaxarias{i:02d}.html" for i in range(1, 15)], "profitis.html"),
    BookSpec("malaxias", "Μαλαχίας", "Μαλαχίας", "prophetic", None, [f"malaxias{i:02d}.html" for i in range(1, 5)], "profitis.html"),
    BookSpec("isaias", "Ἠσαΐας", "Ησαΐας", "prophetic", "isaias.html", intro_page="isaias00.html"),
    BookSpec("ieremias", "Ἱερεμίας", "Ιερεμίας", "prophetic", "ieremias.html", intro_page="ieremias00.html"),
    BookSpec("baroyx", "Βαρούχ", "Βαρούχ", "prophetic", "baroyx.html", intro_page="baroyx00.html"),
    BookSpec("thrinoi", "Θρῆνοι Ἱερεμίου", "Θρήνοι", "prophetic", "thrinoi.html", intro_page="thrinoi00.html"),
    BookSpec("epistoli", "Ἐπιστολὴ Ἱερεμίου", "Επιστ. Ιερ.", "prophetic", None, ["epistoli.html"], None),
    BookSpec("iezekiil", "Ἰεζεκιήλ", "Ιεζεκιήλ", "prophetic", "iezekiil.html", intro_page="iezekiil00.html"),
    BookSpec("daniil", "Δανιήλ", "Δανιήλ", "prophetic", "daniil.html", intro_page="daniil00.html"),
]


def normalize_greek(text: str) -> str:
    """
    Normalize Greek text for accent-insensitive FTS search.
    Must stay identical to GreekNormalizer.kt on Android!
    """
    nfd = unicodedata.normalize("NFD", text)
    stripped = "".join(ch for ch in nfd if unicodedata.category(ch) != "Mn")
    lower = stripped.lower().replace("ς", "σ")
    cleaned = re.sub(r"[^a-zα-ω0-9]+", " ", lower)
    return re.sub(r"\s+", " ", cleaned).strip()


def fetch_page(filename: str, retries: int = 4) -> str:
    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    cache_file = CACHE_DIR / filename.replace("/", "_")
    if cache_file.exists() and cache_file.stat().st_size > 200:
        return cache_file.read_bytes().decode("windows-1253", errors="replace")

    url = f"{BASE_URL}/{filename}"
    last_err: Optional[Exception] = None
    for attempt in range(retries):
        try:
            req = urllib.request.Request(
                url,
                headers={
                    "User-Agent": "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36",
                    "Accept": "text/html,application/xhtml+xml",
                },
            )
            with urllib.request.urlopen(req, timeout=20) as resp:
                data = resp.read()
            cache_file.write_bytes(data)
            return data.decode("windows-1253", errors="replace")
        except (urllib.error.URLError, TimeoutError, OSError) as exc:
            last_err = exc
            time.sleep(1.2 * (attempt + 1))
    raise RuntimeError(f"Failed to fetch {url}: {last_err}")


def extract_dropcap_char(src: str, context: str) -> Optional[str]:
    base = src.split("/")[-1]
    if base in IGNORED_IMAGES:
        return None
    m = re.fullmatch(r"E(\d+)\.(?:jpg|jpeg|gif|png)", base, re.I)
    if not m:
        return None
    num = int(m.group(1))
    idx = num - 36
    if 0 <= idx < len(DROP_CAPS):
        return DROP_CAPS[idx]
    raise ValueError(f"Unexpected drop-cap image {src!r} in {context}")


class CellTextParser(HTMLParser):
    """Converts HTML inside a single <td> or intro block to clean text while preserving drop-caps."""

    def __init__(self, context: str) -> None:
        super().__init__(convert_charrefs=True)
        self.context = context
        self.parts: List[str] = []
        self.ignore_depth = 0
        self.has_dropcap = False

    def handle_starttag(self, tag: str, attrs: List[Tuple[str, Optional[str]]]) -> None:
        t = tag.lower()
        if t in ("script", "style"):
            self.ignore_depth += 1
        elif t == "br":
            self.parts.append("\n")
        elif t in ("p", "div", "tr"):
            if self.parts and not self.parts[-1].endswith("\n"):
                self.parts.append("\n")
        elif t == "img":
            attr_map = dict(attrs)
            src = (attr_map.get("src") or "").strip()
            if src:
                ch = extract_dropcap_char(src, self.context)
                if ch is not None:
                    self.parts.append(ch)
                    self.has_dropcap = True

    def handle_endtag(self, tag: str) -> None:
        t = tag.lower()
        if t in ("script", "style") and self.ignore_depth > 0:
            self.ignore_depth -= 1
        elif t in ("p", "div", "tr"):
            if self.parts and not self.parts[-1].endswith("\n"):
                self.parts.append("\n")

    def handle_data(self, data: str) -> None:
        if self.ignore_depth == 0:
            self.parts.append(data)

    def get_text(self) -> str:
        raw = "".join(self.parts)
        raw = raw.replace("\xa0", " ")
        # Collapse spaces/tabs/newlines inside lines while keeping intentional line breaks clean
        lines = [re.sub(r"[ \t\r\n]+", " ", line).strip() for line in raw.split("\n")]
        text = " ".join(line for line in lines if line)
        text = re.sub(r"\s+", " ", text).strip()
        if self.has_dropcap and len(text) >= 3 and text[0] in ("Ο", "Η") and text[1].isupper() and text[2].islower():
            text = f"{text[0]} {text[1:]}"
        return text


def html_fragment_to_text(fragment: str, context: str) -> Tuple[str, bool]:
    parser = CellTextParser(context)
    parser.feed(fragment)
    parser.close()
    return parser.get_text(), parser.has_dropcap


class Layer4TableParser(HTMLParser):
    """Extracts 3-column (lxx, kolitsaras, trempelas) HTML cell fragments from Layer4's inner table."""

    def __init__(self) -> None:
        super().__init__(convert_charrefs=False)
        self.table_depth = 0
        self.in_tr = False
        self.in_td = False
        self.td_depth = 0
        self.current_row: List[str] = []
        self.current_cell: List[str] = []
        self.rows: List[List[str]] = []

    def handle_starttag(self, tag: str, attrs: List[Tuple[str, Optional[str]]]) -> None:
        t = tag.lower()
        if t == "table":
            self.table_depth += 1
        if self.table_depth == 2:
            if t == "tr":
                self.in_tr = True
                self.current_row = []
            elif t == "td" and self.in_tr:
                self.in_td = True
                self.td_depth = 1
                self.current_cell = []
                return
        if self.in_td:
            if t == "td":
                self.td_depth += 1
            self.current_cell.append(self.get_starttag_text() or f"<{tag}>")

    def handle_endtag(self, tag: str) -> None:
        t = tag.lower()
        if self.in_td:
            if t == "td":
                self.td_depth -= 1
                if self.td_depth == 0:
                    self.in_td = False
                    self.current_row.append("".join(self.current_cell))
                    self.current_cell = []
                    return
            self.current_cell.append(f"</{tag}>")
        if self.table_depth == 2 and t == "tr" and self.in_tr:
            self.in_tr = False
            if len(self.current_row) == 3:
                self.rows.append(self.current_row)
            self.current_row = []
        if t == "table" and self.table_depth > 0:
            self.table_depth -= 1

    def handle_startendtag(self, tag: str, attrs: List[Tuple[str, Optional[str]]]) -> None:
        if self.in_td:
            self.current_cell.append(self.get_starttag_text() or f"<{tag}/>")

    def handle_data(self, data: str) -> None:
        if self.in_td:
            self.current_cell.append(data)

    def handle_entityref(self, name: str) -> None:
        if self.in_td:
            self.current_cell.append(f"&{name};")

    def handle_charref(self, name: str) -> None:
        if self.in_td:
            self.current_cell.append(f"&#{name};")


def extract_div_block(page_html: str, layer_id: str) -> Optional[str]:
    m = re.search(rf'<div[^>]*id="{layer_id}"[^>]*>(.*?)(?=<div[^>]*id="Layer\d+"|</body>)', page_html, re.S | re.I)
    return m.group(1) if m else None


def strip_leading_verse_number(text: str) -> Tuple[Optional[int], str]:
    m = re.match(r"^\s*(\d+)\s+(.*)$", text)
    if m:
        return int(m.group(1)), m.group(2).strip()
    m2 = re.match(r"^\s*(\d+)([^\d\s].*)$", text)
    if m2:
        return int(m2.group(1)), m2.group(2).strip()
    return None, text.strip()


def parse_single_layer_fallback(layer_html: str, context: str) -> List[Tuple[int, str]]:
    """Fallback parser for Layer1/2/3 when Layer4 is absent or incomplete."""
    # Split by <br> inside the main content cell
    m = re.search(r"<table[^>]*text-align:\s*left[^>]*>(.*?)</table>", layer_html, re.S | re.I)
    block = m.group(1) if m else layer_html
    lines = re.split(r"<br\s*/?>", block, flags=re.I)
    verses: List[Tuple[int, str]] = []
    for line in lines:
        txt, has_dropcap = html_fragment_to_text(line, context)
        if not txt:
            continue
        low = txt.lower()
        if any(h in low for h in ("πρωτότυπο κείμενο", "ερμηνεία ιωάννου", "ἑρμηνεία ἰωάννου", "ερμηνεία παναγιώτη", "ἑρμηνεία παναγιώτη")) and len(txt) < 45:
            continue
        vnum, cleaned = strip_leading_verse_number(txt)
        if vnum is None:
            if not verses and has_dropcap:
                vnum = 1
            elif not verses:
                vnum = 0
            else:
                vnum = verses[-1][0] + 1
        verses.append((vnum, cleaned))
    return verses


def parse_chapter_page(page_html: str, filename: str) -> List[Tuple[int, str, str, str]]:
    """Returns list of (verse_num, lxx_text, kolitsaras_text, trempelas_text)."""
    layer4 = extract_div_block(page_html, "Layer4")
    if layer4:
        tp = Layer4TableParser()
        tp.feed(layer4)
        tp.close()

        parsed_rows: List[Tuple[int, str, str, str]] = []
        last_verse = 0
        for r_idx, (c_lxx, c_kol, c_trem) in enumerate(tp.rows):
            t_lxx, d_lxx = html_fragment_to_text(c_lxx, f"{filename}:r{r_idx}:lxx")
            t_kol, d_kol = html_fragment_to_text(c_kol, f"{filename}:r{r_idx}:kol")
            t_trem, d_trem = html_fragment_to_text(c_trem, f"{filename}:r{r_idx}:trem")

            if not (t_lxx or t_kol or t_trem):
                continue

            # Skip column header row
            if ("Πρωτότυπο" in t_lxx or "Κείμενο" in t_lxx) and ("Κολιτσάρα" in t_kol or "Τρεμπέλα" in t_trem) and len(t_lxx) < 40:
                continue

            n1, s1 = strip_leading_verse_number(t_lxx)
            n2, s2 = strip_leading_verse_number(t_kol)
            n3, s3 = strip_leading_verse_number(t_trem)

            vnum = n1 or n2 or n3
            if vnum is None:
                if last_verse == 0 and (d_lxx or d_kol or d_trem):
                    vnum = 1
                elif last_verse == 0:
                    vnum = 0  # superscription / heading
                else:
                    vnum = last_verse + 1

            last_verse = vnum
            parsed_rows.append((vnum, s1, s2, s3))

        if parsed_rows:
            return parsed_rows

    # Fallback: combine Layer1, Layer2, Layer3
    l1 = parse_single_layer_fallback(extract_div_block(page_html, "Layer1") or "", f"{filename}:L1")
    l2 = parse_single_layer_fallback(extract_div_block(page_html, "Layer2") or "", f"{filename}:L2")
    l3 = parse_single_layer_fallback(extract_div_block(page_html, "Layer3") or "", f"{filename}:L3")

    by_verse: Dict[int, List[str]] = {}
    for vnum, txt in l1:
        by_verse.setdefault(vnum, ["", "", ""])[0] = txt
    for vnum, txt in l2:
        by_verse.setdefault(vnum, ["", "", ""])[1] = txt
    for vnum, txt in l3:
        by_verse.setdefault(vnum, ["", "", ""])[2] = txt

    return [(v, cols[0], cols[1], cols[2]) for v, cols in sorted(by_verse.items())]


def parse_intro_page(intro_html: str, filename: str) -> str:
    # Intros have their main prose in the table cell after B45/A50/A82 headers
    # Find the longest <td> text block in the page
    best = ""
    for m in re.finditer(r"<td[^>]*>(.*?)</td>", intro_html, re.S | re.I):
        cell = m.group(1)
        if "<table" in cell.lower():
            continue
        txt, _ = html_fragment_to_text(cell, f"intro:{filename}")
        if len(txt) > len(best):
            best = txt
    return best


def get_book_chapters(spec: BookSpec) -> List[str]:
    if spec.chapter_pages is not None:
        return spec.chapter_pages
    assert spec.index_page is not None
    idx_html = fetch_page(spec.index_page)
    links = re.findall(
        r'<a[^>]+href="([^"]+\.html)"[^>]*>(?:<b>)?<img[^>]+src="Y\d+\.jpg"',
        idx_html,
        re.I,
    )
    if not links:
        raise RuntimeError(f"No chapter links found in {spec.index_page}")
    return links


def build_database() -> None:
    print("1. Resolving chapter lists for all 50 books...")
    book_chapters: Dict[str, List[str]] = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
        futures = {pool.submit(get_book_chapters, b): b for b in BOOKS}
        for fut in concurrent.futures.as_completed(futures):
            b = futures[fut]
            book_chapters[b.slug] = fut.result()

    all_pages: List[str] = []
    for b in BOOKS:
        all_pages.extend(book_chapters[b.slug])
        if b.intro_page:
            all_pages.append(b.intro_page)
    unique_pages = sorted(set(all_pages))
    print(f"2. Fetching {len(unique_pages)} HTML pages (cached in tools/cache/)...")

    done = 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
        futs = {pool.submit(fetch_page, p): p for p in unique_pages}
        for fut in concurrent.futures.as_completed(futs):
            fut.result()
            done += 1
            if done % 150 == 0 or done == len(unique_pages):
                print(f"   Fetched {done}/{len(unique_pages)} pages...")

    print("3. Parsing verses and writing SQLite database...")
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    if DB_PATH.exists():
        DB_PATH.unlink()

    conn = sqlite3.connect(str(DB_PATH))
    cur = conn.cursor()
    cur.executescript(
        """
        CREATE TABLE metadata (
            key TEXT PRIMARY KEY,
            value TEXT NOT NULL
        );

        CREATE TABLE books (
            id INTEGER PRIMARY KEY,
            slug TEXT NOT NULL UNIQUE,
            title TEXT NOT NULL,
            short_title TEXT NOT NULL,
            category TEXT NOT NULL,
            sort_order INTEGER NOT NULL,
            chapter_count INTEGER NOT NULL,
            intro_text TEXT NOT NULL
        );

        CREATE TABLE verses (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            book_id INTEGER NOT NULL,
            chapter INTEGER NOT NULL,
            verse INTEGER NOT NULL,
            lxx_text TEXT NOT NULL,
            kolitsaras_text TEXT NOT NULL,
            trempelas_text TEXT NOT NULL
        );

        CREATE INDEX idx_verses_book_chapter ON verses(book_id, chapter, verse);

        CREATE VIRTUAL TABLE verses_fts USING fts4(
            verse_id UNINDEXED,
            book_id UNINDEXED,
            chapter UNINDEXED,
            verse UNINDEXED,
            lxx_norm,
            kolitsaras_norm,
            trempelas_norm,
            tokenize=unicode61
        );
        """
    )

    cur.execute("INSERT INTO metadata(key, value) VALUES ('schema_version', '1'), ('content_version', '1'), ('source', 'bibles.gr');")

    total_chapters = 0
    total_verses = 0
    empty_books: List[str] = []

    for sort_order, b in enumerate(BOOKS, start=1):
        chapters = book_chapters[b.slug]
        intro_text = ""
        if b.intro_page:
            intro_html = fetch_page(b.intro_page)
            intro_text = parse_intro_page(intro_html, b.intro_page)

        cur.execute(
            """
            INSERT INTO books(id, slug, title, short_title, category, sort_order, chapter_count, intro_text)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (sort_order, b.slug, b.title, b.short_title, b.category, sort_order, len(chapters), intro_text),
        )

        book_verse_count = 0
        for ch_idx, ch_file in enumerate(chapters, start=1):
            total_chapters += 1
            ch_html = fetch_page(ch_file)
            rows = parse_chapter_page(ch_html, ch_file)
            if not rows:
                raise RuntimeError(f"0 verses parsed for {b.slug} ch {ch_idx} ({ch_file})")

            for vnum, lxx, kol, trem in rows:
                cur.execute(
                    """
                    INSERT INTO verses(book_id, chapter, verse, lxx_text, kolitsaras_text, trempelas_text)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """,
                    (sort_order, ch_idx, vnum, lxx, kol, trem),
                )
                verse_id = cur.lastrowid
                cur.execute(
                    """
                    INSERT INTO verses_fts(verse_id, book_id, chapter, verse, lxx_norm, kolitsaras_norm, trempelas_norm)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        verse_id,
                        sort_order,
                        ch_idx,
                        vnum,
                        normalize_greek(lxx),
                        normalize_greek(kol),
                        normalize_greek(trem),
                    ),
                )
                book_verse_count += 1
                total_verses += 1

        if book_verse_count == 0:
            empty_books.append(b.slug)

    conn.commit()
    print("4. Running VACUUM...")
    conn.execute("VACUUM;")

    # Verification
    book_count = cur.execute("SELECT COUNT(*) FROM books").fetchone()[0]
    assert book_count == 50, f"Expected 50 books, got {book_count}"
    assert not empty_books, f"Empty books: {empty_books}"
    assert total_chapters > 1000, f"Expected >1000 chapters, got {total_chapters}"
    assert total_verses > 25000, f"Expected >25000 verses, got {total_verses}"

    print(f"\n=== BUILD SUCCESS ===")
    print(f"Database: {DB_PATH} ({DB_PATH.stat().st_size / (1024*1024):.2f} MB)")
    print(f"Books: {book_count}, Chapters: {total_chapters}, Verses: {total_verses}")

    samples = [
        ("genesis", 1, 1),
        ("genesis", 1, 2),
        ("psalmoi", 1, 1),
        ("makkabaion-1", 1, 1),
        ("obdioy", 1, 1),
        ("epistoli", 1, 1),
    ]
    for slug, ch, v in samples:
        row = cur.execute(
            """
            SELECT b.title, v.chapter, v.verse, v.lxx_text, v.kolitsaras_text, v.trempelas_text
            FROM verses v JOIN books b ON b.id = v.book_id
            WHERE b.slug = ? AND v.chapter = ? AND v.verse = ?
            LIMIT 1
            """,
            (slug, ch, v),
        ).fetchone()
        print(f"\n[{row[0]} {row[1]}:{row[2]}]")
        print(f"  LXX: {row[3][:120]}")
        print(f"  KOL: {row[4][:120]}")
        print(f"  TRE: {row[5][:120]}")

    conn.close()

    gz_path = DB_PATH.with_suffix(".db.gz")
    with open(DB_PATH, "rb") as src, gzip.open(gz_path, "wb", compresslevel=9) as dst:
        shutil.copyfileobj(src, dst)
    DB_PATH.unlink()
    print(f"Compressed asset written: {gz_path} ({gz_path.stat().st_size / (1024*1024):.2f} MB)")


if __name__ == "__main__":
    build_database()
