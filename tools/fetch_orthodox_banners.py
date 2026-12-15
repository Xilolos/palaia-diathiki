#!/usr/bin/env python3
"""
Download curated public-domain Eastern Orthodox icons, mosaics & Byzantine frescoes from
Wikimedia Commons for the Notion-style BookDetailScreen banners, strip any scanner/frame
margins, crop cleanly to high-resolution 1200x630 WebP, and save into
app/src/main/assets/banners/.
"""

import json
import subprocess
import sys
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
MIN_SOURCE_W = 850
MIN_SOURCE_H = 600

# Exact curated Wikimedia Commons File: titles matching either book author or honored subject/event
CURATED_BANNERS: dict[str, str] = {
    "creation": "File:Angelsatmamre-trinity-rublev-1410.jpg",
    "moses_bush": "File:Moses & Bush Icon Sinai c12th century.jpg",
    "aaron": "File:The High Priest Aaron - Google Art Project.jpg",
    "moses": "File:Moses-Saint Vitale.jpg",
    "joshua": "File:Byzantine fresca from St-Lucas.jpg",
    "gideon": "File:Icon of Gideon (17th c., North Russia, priv. coll.).jpg",
    "ruth": "File:Ruth IMG 28111.JPG",
    "samuel": "File:Psautier de Paris, Zalving van David.jpg",
    "david": "File:Icône du Prophète David- Galerie Tretiakov.JPG",
    "elijah": "File:Iliya prorok ikona Pskov.jpg",
    "elijah_chariot": "File:Абраз \"Вогненнае ўзыходжанне прарока Іллі\".JPG",
    "ezra": "File:FlorenceBaptistery Ezra.png",
    "nehemiah": "File:FlorenceBaptistery Nehemiah.png",
    "tobit": "File:Angelo Puccinelli Tobit Blessing His Son, Tobias, Accompanied by Archangel Raphael, 1390s, Philbrook Museum of Art, Tulsa, OK.jpg",
    "judith": "File:Judith and Holofernes (Michelangelo).jpg",
    "esther": "File:Esther IMG 28101.JPG",
    "maccabees": "File:Pilastro con icone, 600-650 ca. 03 solomone e i maccabei.jpg",
    "job": "File:Icon of Job (North Russia, 17 c.).jpg",
    "solomon": "File:Virgin with David and Solomon (Annunciation Cathedral in Moscow).jpg",
    "sophia": "File:Holy Wisdom (16th c., Novgorod museum).jpg",
    "hosea": "File:Спас на крови 127.jpg",
    "amos": "File:Kirillo-Belozersky iconostasis 06. Hosea, Amos, Zephaniah.jpg",
    "micah": "File:Micah (Annunciation cathedral in Moscow).jpg",
    "joel": "File:Prophets from Ferapontov02 (Kirillo-Belozersk).jpg",
    "obadiah": "File:Pammakaristos Church Main dome mosaic Obadiah and Habakkuk in 2010 06 9613.jpg",
    "jonah": "File:Пророки Иона, Исайя и Захария.jpg",
    "nahum": "File:Prophets02 (Kirillo-Belozersk) 1.jpg",
    "habakkuk": "File:Ezekiel and Habbakkuk (1420s. Sergiev Posad).jpg",
    "zephaniah": "File:Zephaniah (GRM).jpg",
    "haggai": "File:Kirillo-Belozersky iconostasis 02. Nathan, Haggai, Samuel.jpg",
    "zechariah": "File:Prophets from Ferapontov05 (Kirillo-Belozersk).jpg",
    "malachi": "File:Kirillo-Belozersky iconostasis 08. Malachi, Naum.jpg",
    "isaiah": "File:Icon of Isaiah (19th c, priv.coll.).jpg",
    "jeremiah": "File:Пророк Иеремия, Романовский Крестовоздвиженский собор, южная стена четверика, фреска Гурия Никитина.jpg",
    "baruch": "File:Prophets01 (Ferapontov).jpg",
    "ezekiel": "File:Novgorod School - The Prophet Hesekiel - NG.M.01772 - National Museum of Art, Architecture and Design.jpg",
    "daniel": "File:The Prophet Daniel -Tretyakov Gallery (1069).JPG",
}

# Optional post-trim sub-region crops (x0, y0, x1, y1) as fractions of width/height
CROP_REGION_OVERRIDES: dict[str, tuple[float, float, float, float]] = {
    "amos": (0.31, 0.10, 0.70, 0.88),
    "haggai": (0.30, 0.10, 0.70, 0.88),
    "malachi": (0.04, 0.18, 0.56, 0.92),
    "obadiah": (0.03, 0.14, 0.44, 0.80),
    "jonah": (0.02, 0.02, 0.46, 0.68),
    "elijah_chariot": (0.04, 0.08, 0.96, 0.62),
    "tobit": (0.04, 0.06, 0.96, 0.68),
    "judith": (0.22, 0.18, 0.65, 0.56),
    "ruth": (0.06, 0.05, 0.94, 0.75),
    "esther": (0.06, 0.04, 0.94, 0.74),
    "samuel": (0.04, 0.06, 0.96, 0.78),
    "maccabees": (0.06, 0.06, 0.92, 0.92),
}

CROP_Y_OVERRIDES: dict[str, float] = {
    "jeremiah": 0.56,
    "job": 0.42,
    "amos": 0.05,
    "haggai": 0.05,
    "jonah": 0.02,
    "ezra": 0.12,
    "nehemiah": 0.12,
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


def download_and_convert(
    url: str,
    dest_webp: Path,
    crop_region: tuple[float, float, float, float] | None = None,
    crop_y_override: float | None = None,
) -> tuple[int, int, float]:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=60) as resp:
        raw = resp.read()
    with tempfile.NamedTemporaryFile(suffix=".img", delete=False) as tmp:
        tmp.write(raw)
        tmp_path = Path(tmp.name)

    with tempfile.NamedTemporaryFile(suffix=".png", delete=False) as trimmed:
        trimmed_path = Path(trimmed.name)

    try:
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

        if crop_region is not None:
            x0, y0, x1, y1 = crop_region
            rw = max(64, int(round(orig_w * (x1 - x0))))
            rh = max(64, int(round(orig_h * (y1 - y0))))
            rx = max(0, int(round(orig_w * x0)))
            ry = max(0, int(round(orig_h * y0)))
            subprocess.run(
                [
                    "magick",
                    str(trimmed_path),
                    "-crop", f"{rw}x{rh}+{rx}+{ry}",
                    "+repage",
                    str(trimmed_path),
                ],
                check=True,
            )
            orig_w, orig_h = rw, rh

        scale = max(TARGET_W / orig_w, TARGET_H / orig_h)
        new_w = max(TARGET_W, int(round(orig_w * scale)))
        new_h = max(TARGET_H, int(round(orig_h * scale)))

        crop_x = max(0, (new_w - TARGET_W) // 2)
        extra_h = max(0, new_h - TARGET_H)
        if crop_y_override is not None:
            crop_y = min(extra_h, int(extra_h * crop_y_override))
        elif crop_region is not None:
            crop_y = min(extra_h, int(extra_h * 0.25))
        elif orig_h > orig_w * 1.15:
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
        region = list(CROP_REGION_OVERRIDES[key]) if key in CROP_REGION_OVERRIDES else None
        cy_ov = CROP_Y_OVERRIDES.get(key)
        if (
            not force
            and dest.exists()
            and prev
            and prev.get("title") == file_title
            and prev.get("output_size") == f"{TARGET_W}x{TARGET_H}"
            and prev.get("region") == region
            and prev.get("crop_y_override") == cy_ov
        ):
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
            crop_region=CROP_REGION_OVERRIDES.get(key),
            crop_y_override=cy_ov,
        )
        size_kb = dest.stat().st_size / 1024.0
        warn = ""
        if max_edge_white > 0.25:
            warn = f"  [WARN edge_white={max_edge_white:.2f}]"
            flagged.append(f"{key} (edge_white={max_edge_white:.2f})")
        print(f"       saved {dest.name} ({size_kb:.1f} KB, cropped {trimmed_w}x{trimmed_h}){warn}")
        manifest[key] = {
            "file": dest.name,
            "title": resolved_title,
            "source_size": f"{src_w}x{src_h}",
            "output_size": f"{TARGET_W}x{TARGET_H}",
            "size_kb": round(size_kb, 1),
            "edge_white": round(max_edge_white, 3),
            "region": region,
            "crop_y_override": cy_ov,
        }
        time.sleep(0.2)

    sources_path.write_text(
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
