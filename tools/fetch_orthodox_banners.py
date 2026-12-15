#!/usr/bin/env python3
"""
Download curated public-domain Eastern Orthodox icons & Byzantine frescoes from Wikimedia Commons
for the Notion-style BookDetailScreen banners, strip any scanner/frame margins, crop cleanly to
high-resolution 1200x630 WebP, and save into app/src/main/assets/banners/.
"""

import json
import subprocess
import tempfile
import time
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "app" / "src" / "main" / "assets" / "banners"

USER_AGENT = "PalaiaDiathikiAndroid/1.1 (https://github.com/Xilolos/palaia-diathiki; offline educational app)"

TARGET_W = 1200
TARGET_H = 630
MIN_SOURCE_W = 950
MIN_SOURCE_H = 600

# Exact curated Wikimedia Commons File: titles (high-res Orthodox icons & Byzantine frescoes)
CURATED_BANNERS: dict[str, str] = {
    "creation": "File:Angelsatmamre-trinity-rublev-1410.jpg",
    "moses_bush": "File:Moses & Bush Icon Sinai c12th century.jpg",
    "aaron": "File:The High Priest Aaron - Google Art Project.jpg",
    "moses": "File:Moses-Saint Vitale.jpg",
    "joshua": "File:Byzantine fresca from St-Lucas.jpg",
    "gideon": "File:Icon of Gideon (17th c., North Russia, priv. coll.).jpg",
    "samuel": "File:Prophets02 (Kirillo-Belozersk) 4.jpg",
    "david": "File:Icône du Prophète David- Galerie Tretiakov.JPG",
    "elijah": "File:Iliya prorok ikona Pskov.jpg",
    "temple_prophets": "File:Prophets01 (Ferapontov).jpg",
    "archangels": "File:Archangels.JPG",
    "forefathers": "File:Week of the Holy Fathers.jpg",
    "maccabees": "File:Menaion icon (17 c., TsAK) - August.jpg",
    "patriarch": "File:The Hospitality of Abraham - Google Art Project.jpg",
    "solomon": "File:Virgin with David and Solomon (Annunciation Cathedral in Moscow).jpg",
    "sophia": "File:Holy Wisdom (16th c., Novgorod museum).jpg",
    "hosea": "File:Спас на крови 127.jpg",
    "amos": "File:Menaion icon (17 c., TsAK) - June.jpg",
    "micah": "File:Micah (Annunciation cathedral in Moscow).jpg",
    "joel": "File:Prophets from Ferapontov02 (Kirillo-Belozersk).jpg",
    "obadiah": "File:Menaion icon (17 c., TsAK) - November.jpg",
    "jonah": "File:Joel and Jonah (1420s, Sergiev Posad).jpg",
    "nahum": "File:Prophets02 (Kirillo-Belozersk) 1.jpg",
    "habakkuk": "File:Ezekiel and Habbakkuk (1420s. Sergiev Posad).jpg",
    "zephaniah": "File:Zephaniah (GRM).jpg",
    "haggai": "File:Prophets02 (Kirillo-Belozersk) 2.jpg",
    "zechariah": "File:Prophets from Ferapontov05 (Kirillo-Belozersk).jpg",
    "malachi": "File:Menaion icon (17 c., TsAK) - January.jpg",
    "isaiah": "File:Icon of Isaiah (19th c, priv.coll.).jpg",
    "jeremiah": "File:Пророк Иеремия, Романовский Крестовоздвиженский собор, южная стена четверика, фреска Гурия Никитина.jpg",
    "baruch": "File:Prophets02 (Kirillo-Belozersk) 3.jpg",
    "ezekiel": "File:Novgorod School - The Prophet Hesekiel - NG.M.01772 - National Museum of Art, Architecture and Design.jpg",
    "daniel": "File:The Prophet Daniel -Tretyakov Gallery (1069).JPG",
}

CROP_Y_OVERRIDES: dict[str, float] = {
    "jeremiah": 0.56,
}


def fetch_image_info(file_title: str) -> tuple[str, dict]:
    qs = urllib.parse.urlencode({
        "action": "query",
        "format": "json",
        "titles": file_title,
        "prop": "imageinfo",
        "iiprop": "url|size|mime",
        "iiurlwidth": 1600,
    })
    url = f"https://commons.wikimedia.org/w/api.php?{qs}"
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=30) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    pages = data.get("query", {}).get("pages", {})
    for page in pages.values():
        infos = page.get("imageinfo") or []
        if infos:
            return page.get("title", file_title), infos[0]
    raise RuntimeError(f"File not found on Commons: {file_title}")


def download_and_convert(url: str, dest_webp: Path, crop_y_override: float | None = None) -> tuple[int, int, float]:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=60) as resp:
        raw = resp.read()
    with tempfile.NamedTemporaryFile(suffix=".img", delete=False) as tmp:
        tmp.write(raw)
        tmp_path = Path(tmp.name)

    with tempfile.NamedTemporaryFile(suffix=".png", delete=False) as trimmed:
        trimmed_path = Path(trimmed.name)

    try:
        # 1) Orient, trim scanner/white background margins, and shave 4% L/R + 1% T/B photo borders
        subprocess.run(
            [
                "magick",
                f"{tmp_path}[0]",
                "-auto-orient",
                "-fuzz", "15%",
                "-trim",
                "+repage",
                "-shave", "4%x1%",
                "+repage",
                str(trimmed_path),
            ],
            check=True,
        )

        ident = subprocess.check_output(
            ["magick", "identify", "-format", "%w %h", str(trimmed_path)],
            text=True,
        ).strip()
        w_str, h_str = ident.split()
        orig_w, orig_h = int(w_str), int(h_str)

        scale = max(TARGET_W / orig_w, TARGET_H / orig_h)
        new_w = max(TARGET_W, int(round(orig_w * scale)))
        new_h = max(TARGET_H, int(round(orig_h * scale)))

        crop_x = max(0, (new_w - TARGET_W) // 2)
        extra_h = max(0, new_h - TARGET_H)
        if crop_y_override is not None:
            crop_y = min(extra_h, int(extra_h * crop_y_override))
        elif orig_h > orig_w * 1.15:
            # Portrait icons: preserve upper torso, face & halo near top without losing edge detail
            crop_y = min(extra_h, int(extra_h * 0.10))
        else:
            crop_y = min(extra_h, int(extra_h * 0.22))

        subprocess.run(
            [
                "magick",
                str(trimmed_path),
                "-filter", "Lanczos",
                "-resize", f"{new_w}x{new_h}!",
                "-crop", f"{TARGET_W}x{TARGET_H}+{crop_x}+{crop_y}",
                "+repage",
                "-strip",
                "-quality", "80",
                str(dest_webp),
            ],
            check=True,
        )

        edge_white_l = float(
            subprocess.check_output(
                [
                    "magick", str(dest_webp),
                    "-crop", f"24x{TARGET_H}+0+0", "+repage",
                    "-colorspace", "Gray", "-threshold", "90%",
                    "-format", "%[fx:mean]", "info:",
                ],
                text=True,
            ).strip()
        )
        edge_white_r = float(
            subprocess.check_output(
                [
                    "magick", str(dest_webp),
                    "-crop", f"24x{TARGET_H}+{TARGET_W - 24}+0", "+repage",
                    "-colorspace", "Gray", "-threshold", "90%",
                    "-format", "%[fx:mean]", "info:",
                ],
                text=True,
            ).strip()
        )
        return orig_w, orig_h, max(edge_white_l, edge_white_r)
    finally:
        tmp_path.unlink(missing_ok=True)
        trimmed_path.unlink(missing_ok=True)


def main() -> int:
    import sys
    force = "--force" in sys.argv
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    valid_names = {f"{k}.webp" for k in CURATED_BANNERS}
    for extra in OUT_DIR.glob("*.webp"):
        if extra.name not in valid_names:
            extra.unlink()

    existing_manifest: dict[str, dict] = {}
    sources_path = OUT_DIR / "sources.json"
    if sources_path.exists():
        try:
            existing_manifest = json.loads(sources_path.read_text(encoding="utf-8"))
        except Exception:
            existing_manifest = {}

    manifest: dict[str, dict] = {}
    flagged: list[str] = []

    for key, file_title in CURATED_BANNERS.items():
        dest = OUT_DIR / f"{key}.webp"
        prev = existing_manifest.get(key)
        if not force and dest.exists() and prev and prev.get("title") == file_title and prev.get("output_size") == f"{TARGET_W}x{TARGET_H}":
            manifest[key] = prev
            continue
        resolved_title, info = fetch_image_info(file_title)
        src_w = int(info.get("width", 0))
        src_h = int(info.get("height", 0))
        if src_w < MIN_SOURCE_W or src_h < MIN_SOURCE_H:
            raise RuntimeError(
                f"Low resolution source for {key}: {resolved_title} ({src_w}x{src_h})"
            )

        dl_url = info["url"] if src_w <= 2400 else (info.get("thumburl") or info["url"])
        print(f"[DOWN] {key:16s} ({src_w}x{src_h}) <- {resolved_title}")
        trimmed_w, trimmed_h, max_edge_white = download_and_convert(
            dl_url,
            dest,
            crop_y_override=CROP_Y_OVERRIDES.get(key),
        )
        size_kb = dest.stat().st_size / 1024.0
        warn = ""
        if max_edge_white > 0.25:
            warn = f"  [WARN edge_white={max_edge_white:.2f}]"
            flagged.append(f"{key} (edge_white={max_edge_white:.2f})")
        print(f"       saved {dest.name} ({size_kb:.1f} KB, trimmed {trimmed_w}x{trimmed_h}){warn}")
        manifest[key] = {
            "file": dest.name,
            "title": resolved_title,
            "source_size": f"{src_w}x{src_h}",
            "output_size": f"{TARGET_W}x{TARGET_H}",
            "size_kb": round(size_kb, 1),
            "edge_white": round(max_edge_white, 3),
        }
        time.sleep(0.25)

    (OUT_DIR / "sources.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    total_kb = sum(p.stat().st_size for p in OUT_DIR.glob("*.webp")) / 1024.0
    print(
        f"Done! {len(list(OUT_DIR.glob('*.webp')))} WebP banners ({TARGET_W}x{TARGET_H}) "
        f"totaling {total_kb:.1f} KB ({total_kb/1024:.2f} MB)"
    )
    if flagged:
        print("Flagged potential bright edges:", ", ".join(flagged))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
