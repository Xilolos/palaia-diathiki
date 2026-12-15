#!/usr/bin/env python3
"""
Download curated public-domain Eastern Orthodox icons & Byzantine frescoes from Wikimedia Commons
for the Notion-style BookDetailScreen banners, crop/scale cleanly to 800x420 WebP,
and save them into app/src/main/assets/banners/.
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

# Exact curated Wikimedia Commons File: titles (100% genuine Orthodox icons & Byzantine frescoes)
CURATED_BANNERS: dict[str, str] = {
    "creation": "File:Angelsatmamre-trinity-rublev-1410.jpg",
    "moses_bush": "File:Moses & Bush Icon Sinai c12th century.jpg",
    "aaron": "File:Aaron-icon.jpg",
    "moses": "File:Moses-icon.jpg",
    "joshua": "File:Byzantine fresca from St-Lucas.jpg",
    "gideon": "File:Gideon.jpg",
    "samuel": "File:Kirillo-Belozersky iconostasis 02. Nathan, Haggai, Samuel.jpg",
    "david": "File:David-icon.jpg",
    "elijah": "File:Elijah.jpg",
    "temple_prophets": "File:Prophets01 (Ferapontov).jpg",
    "archangels": "File:Archangels.JPG",
    "forefathers": "File:Week of the Holy Fathers.jpg",
    "maccabees": "File:Menaion icon (17 c., TsAK) - August.jpg",
    "patriarch": "File:Zhdan Dementiyev 05 Abraham (1630).jpg",
    "solomon": "File:King-Solomon-Russian-icon.jpg",
    "sophia": "File:Holy Wisdom (16th c., Novgorod museum).jpg",
    "hosea": "File:Hosea.jpg",
    "amos": "File:Amos-prophet.jpg",
    "micah": "File:Micah prophet.jpg",
    "joel": "File:Joel-prophet.jpg",
    "obadiah": "File:Obadiah (Овдий).jpg",
    "jonah": "File:Jonah.jpg",
    "nahum": "File:Nahum-prophet.jpg",
    "habakkuk": "File:Habakkuk.jpg",
    "zephaniah": "File:Zephaniah.jpg",
    "haggai": "File:Haggai-prophet.jpg",
    "zechariah": "File:Пророк Захария (Кижи).jpg",
    "malachi": "File:Malachi.jpg",
    "isaiah": "File:Isaiah.jpg",
    "jeremiah": "File:Jeremiah.jpg",
    "baruch": "File:Baruch and Jonah (16th c., Yaroslavl museum).jpg",
    "ezekiel": "File:Ezekiel-icon.jpg",
    "daniel": "File:Daniel-prophet.jpg",
}


def fetch_image_info(file_title: str) -> tuple[str, dict]:
    qs = urllib.parse.urlencode({
        "action": "query",
        "format": "json",
        "titles": file_title,
        "prop": "imageinfo",
        "iiprop": "url|size|mime",
        "iiurlwidth": 1000,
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


def download_and_convert(url: str, dest_webp: Path) -> None:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=45) as resp:
        raw = resp.read()
    with tempfile.NamedTemporaryFile(suffix=".img", delete=False) as tmp:
        tmp.write(raw)
        tmp_path = Path(tmp.name)

    try:
        ident = subprocess.check_output(
            ["magick", "identify", "-format", "%w %h", f"{tmp_path}[0]"],
            text=True,
        ).strip()
        w_str, h_str = ident.split()
        orig_w, orig_h = int(w_str), int(h_str)

        target_w, target_h = 800, 420
        scale = max(target_w / orig_w, target_h / orig_h)
        new_w = max(target_w, int(round(orig_w * scale)))
        new_h = max(target_h, int(round(orig_h * scale)))

        crop_x = max(0, (new_w - target_w) // 2)
        extra_h = max(0, new_h - target_h)
        if orig_h > orig_w * 1.15:
            # Portrait icons: keep upper torso, face & halo centered without cutting top edge
            crop_y = min(extra_h, int(extra_h * 0.06))
        else:
            crop_y = min(extra_h, int(extra_h * 0.20))

        subprocess.run(
            [
                "magick",
                f"{tmp_path}[0]",
                "-auto-orient",
                "-resize", f"{new_w}x{new_h}!",
                "-crop", f"{target_w}x{target_h}+{crop_x}+{crop_y}",
                "+repage",
                "-strip",
                "-quality", "78",
                str(dest_webp),
            ],
            check=True,
        )
    finally:
        tmp_path.unlink(missing_ok=True)


def main() -> int:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    # Remove any old non-curated webps (e.g. from test queries)
    valid_names = {f"{k}.webp" for k in CURATED_BANNERS}
    for old_file in OUT_DIR.glob("*.webp"):
        if old_file.name not in valid_names:
            old_file.unlink()

    manifest: dict[str, dict] = {}
    for key, file_title in CURATED_BANNERS.items():
        dest = OUT_DIR / f"{key}.webp"
        if dest.exists() and dest.stat().st_size > 4000:
            manifest[key] = {"file": dest.name, "title": file_title, "cached": True}
            continue

        resolved_title, info = fetch_image_info(file_title)
        dl_url = info.get("thumburl") or info.get("url")
        print(f"[DOWN] {key} <- {resolved_title}")
        download_and_convert(dl_url, dest)
        size_kb = dest.stat().st_size / 1024.0
        print(f"       saved {dest.name} ({size_kb:.1f} KB)")
        manifest[key] = {"file": dest.name, "title": resolved_title, "size_kb": round(size_kb, 1)}
        time.sleep(0.35)

    (OUT_DIR / "sources.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    total_kb = sum(p.stat().st_size for p in OUT_DIR.glob("*.webp")) / 1024.0
    print(f"Done! {len(list(OUT_DIR.glob('*.webp')))} WebP banners totaling {total_kb:.1f} KB ({total_kb/1024:.2f} MB)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
