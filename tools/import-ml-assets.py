#!/usr/bin/env python3
"""Import and convert official Magic Lantern and M-Film assets into Recipe Lab ML.

Sources (all cached under out/ml-source/, which is gitignored):
- Magic Lantern (frantony/magic-lantern unified branch, GPL-2.0-or-later):
  * doc/logo-trans.png -> assets/ml/logo.png + res/drawable-*/ic_launcher.png + dist/icon-512.png
  * icons/*.png (17 icons, no donate asset) -> assets/ml/icons/*.png (RGBA tinted-ready)
  * data/cropmks/*.bmp & data/cropmks_rle/*.bmp -> assets/ml/cropmks/*.bmp (unaltered)
  * src/font-med.in -> assets/fonts/MagicLanternOSD.ttf (static TrueType font)
- Magic Lantern (dannephoto/magic-lantern_jip_hop master, GPL-2.0-or-later):
  * data/cropmks/2_1.bmp -> assets/ml/cropmks/2_1.bmp (unaltered)
- M-Film (HNGSeries/mfilm-canon-film-simulation main):
  * ml-dev/filmos/fonts/BarlowCondensed-Bold.ttf & OFL.txt (SIL OFL 1.1)
    -> assets/fonts/MlBarlowCondensed-Bold.ttf

Run:
    uv run --with pillow,fonttools python3 tools/import-ml-assets.py
"""

from pathlib import Path
from urllib.request import urlretrieve
import shutil

try:
    from PIL import Image, ImageDraw
except ImportError as exc:
    raise SystemExit("Pillow is required: uv run --with pillow,fonttools python3 tools/import-ml-assets.py") from exc

try:
    from fontTools import subset
    from fontTools.fontBuilder import FontBuilder
    from fontTools.pens.ttGlyphPen import TTGlyphPen
    from fontTools.ttLib import TTFont
except ImportError as exc:
    raise SystemExit("fonttools is required: uv run --with pillow,fonttools python3 tools/import-ml-assets.py") from exc

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / "out" / "ml-source"
ASSETS_ML = ROOT / "assets" / "ml"
ASSETS_ICONS = ASSETS_ML / "icons"
ASSETS_CROPS = ASSETS_ML / "cropmks"
ASSETS_FONTS = ROOT / "assets" / "fonts"

ML_RAW = "https://raw.githubusercontent.com/frantony/magic-lantern/unified"
ML_JIP_RAW = "https://raw.githubusercontent.com/dannephoto/magic-lantern_jip_hop/master"
GFONTS_BARLOW_RAW = "https://raw.githubusercontent.com/google/fonts/main/ofl/barlowcondensed"

ICONS = [
    "audio.png",
    "expo.png",
    "overlay.png",
    "movie.png",
    "shoot.png",
    "focus.png",
    "display.png",
    "prefs.png",
    "debug.png",
    "info.png",
    "mymenu.png",
    "script.png",
    "Q-forward.png",
    "Q-back.png",
    "forward.png",
    "modules.png",
    "modified.png",
]

CROPMARKS = [
    (f"{ML_RAW}/data/cropmks/CineSco2.bmp", "CineSco2.bmp"),
    (f"{ML_RAW}/data/cropmks/PhiPhoto.bmp", "PhiPhoto.bmp"),
    (f"{ML_RAW}/data/cropmks/PhiVideo.bmp", "PhiVideo.bmp"),
    (f"{ML_RAW}/data/cropmks/CrssMtr2.bmp", "CrssMtr2.bmp"),
    (f"{ML_RAW}/data/cropmks/Passport.bmp", "Passport.bmp"),
    (f"{ML_RAW}/data/cropmks_rle/16x9_blk.bmp", "16x9_blk.bmp"),
    (f"{ML_RAW}/data/cropmks_rle/hd_ta.bmp", "hd_ta.bmp"),
    (f"{ML_JIP_RAW}/data/cropmks/2_1.bmp", "2_1.bmp"),
]

# Extra 19x15 pixel grids matching src/font-med.in proportions for ASCII/punctuation chars missing in font-med.in
EXTRA_GRIDS = {
    ";": [
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "   ###         ",
        "   ###         ",
        "   ###         ",
        "               ",
        "               ",
        "               ",
        "   ###         ",
        "   ###         ",
        "   ###         ",
        "    ##         ",
        "   ##          ",
        "               ",
        "               ",
    ],
    "?": [
        "               ",
        "               ",
        "               ",
        "  ######       ",
        " ##    ##      ",
        " ##    ##      ",
        "       ##      ",
        "      ##       ",
        "     ##        ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "               ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "               ",
        "               ",
        "               ",
    ],
    "|": [
        "               ",
        "               ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "    ##         ",
        "               ",
    ],
    "\u00b7": [  # middle dot '·'
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "   ###         ",
        "   ###         ",
        "   ###         ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
    ],
    "\u2013": [  # en dash '–'
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        " ########      ",
        " ########      ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
    ],
    "\u2014": [  # em dash '—'
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        " ###########   ",
        " ###########   ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
    ],
    "\u2212": [  # minus '−'
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        " ########      ",
        " ########      ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
        "               ",
    ],
}


def fetch(url: str, rel: str) -> Path:
    dst = CACHE / rel
    dst.parent.mkdir(parents=True, exist_ok=True)
    if not dst.is_file():
        print(f"fetching {url}")
        part = dst.with_suffix(dst.suffix + ".part")
        urlretrieve(url, part)
        part.replace(dst)
    return dst


def build_logo_and_launchers():
    src = fetch(f"{ML_RAW}/doc/logo-trans.png", "doc/logo-trans.png")
    im = Image.open(src).convert("RGBA")
    bbox = im.getbbox()
    if bbox:
        l, t, r, b = bbox
        l = max(0, l - 2)
        t = max(0, t - 2)
        r = min(im.width, r + 2)
        b = min(im.height, b + 2)
        cropped = im.crop((l, t, r, b))
    else:
        cropped = im
    ASSETS_ML.mkdir(parents=True, exist_ok=True)
    logo_out = ASSETS_ML / "logo.png"
    cropped.save(logo_out, format="PNG")
    print(f"saved {logo_out.relative_to(ROOT)} ({cropped.width}x{cropped.height})")

    # Generate rounded console tiles containing the genuine ML logo
    launcher_targets = [
        (ROOT / "res/drawable-mdpi/ic_launcher.png", 48),
        (ROOT / "res/drawable-hdpi/ic_launcher.png", 72),
        (ROOT / "res/drawable-xhdpi/ic_launcher.png", 96),
        (ROOT / "res/drawable-xxhdpi/ic_launcher.png", 144),
        (ROOT / "dist/icon-512.png", 512),
    ]
    base_size = 512
    tile = Image.new("RGBA", (base_size, base_size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(tile)
    pad = 16
    radius = 96
    draw.rounded_rectangle(
        [pad, pad, base_size - pad, base_size - pad],
        radius=radius,
        fill=(10, 15, 24, 255),
        outline=(56, 189, 248, 220),
        width=12,
    )
    # Subtle inner technical frame
    draw.rounded_rectangle(
        [pad + 20, pad + 20, base_size - pad - 20, base_size - pad - 20],
        radius=radius - 16,
        outline=(56, 189, 248, 64),
        width=4,
    )
    max_logo = int(base_size * 0.72)
    scale = min(max_logo / cropped.width, max_logo / cropped.height)
    lw = max(1, int(round(cropped.width * scale)))
    lh = max(1, int(round(cropped.height * scale)))
    logo_scaled = cropped.resize((lw, lh), Image.Resampling.LANCZOS)
    lx = (base_size - lw) // 2
    ly = (base_size - lh) // 2
    tile.paste(logo_scaled, (lx, ly), logo_scaled)

    for path, sz in launcher_targets:
        path.parent.mkdir(parents=True, exist_ok=True)
        out_im = tile if sz == base_size else tile.resize((sz, sz), Image.Resampling.LANCZOS)
        out_im.save(path, format="PNG")
        print(f"saved {path.relative_to(ROOT)} ({sz}x{sz})")


def build_icons():
    ASSETS_ICONS.mkdir(parents=True, exist_ok=True)
    for name in ICONS:
        src = fetch(f"{ML_RAW}/icons/{name}", f"icons/{name}")
        im = Image.open(src).convert("RGB")
        # Crop Xpad=3, Ypad=4 per Magic Lantern icons/make-icons.py when sized 46x42
        if im.width >= 40 and im.height >= 36:
            im = im.crop((3, 4, im.width - 3, im.height - 4))
        rgba = Image.new("RGBA", im.size)
        src_px = im.load()
        dst_px = rgba.load()
        for y in range(im.height):
            for x in range(im.width):
                r, g, b = src_px[x, y]
                lum = max(r, g, b)
                # Clean very faint compression noise near 0
                alpha = 0 if lum < 12 else lum
                dst_px[x, y] = (255, 255, 255, alpha)
        out_path = ASSETS_ICONS / name
        rgba.save(out_path, format="PNG")
    print(f"saved {len(ICONS)} tinted-ready ML icons to {ASSETS_ICONS.relative_to(ROOT)}")


def import_cropmarks():
    ASSETS_CROPS.mkdir(parents=True, exist_ok=True)
    for url, fname in CROPMARKS:
        src = fetch(url, f"cropmks/{fname}")
        dst = ASSETS_CROPS / fname
        shutil.copyfile(src, dst)
    print(f"saved {len(CROPMARKS)} genuine ML .bmp cropmarks to {ASSETS_CROPS.relative_to(ROOT)}")


def parse_font_med(text: str) -> dict:
    lines = text.splitlines()
    glyphs = {}
    i = 0
    while i < len(lines):
        line = lines[i]
        if len(line) >= 3 and line[1:] == " =":
            ch = line[0]
            grid = []
            for j in range(1, 20):
                row = lines[i + j] if i + j < len(lines) else ""
                row = (row + "               ")[:15]
                grid.append(row)
            glyphs[ch] = grid
            i += 20
        else:
            i += 1
    return glyphs


def build_ml_osd_font():
    src = fetch(f"{ML_RAW}/src/font-med.in", "src/font-med.in")
    raw_text = src.read_text(encoding="latin-1")
    grids = parse_font_med(raw_text)
    for ch, g in EXTRA_GRIDS.items():
        if ch not in grids:
            grids[ch] = g

    upm = 2048
    scale = 112
    tabular_chars = set("0123456789+-=/:.\u2212")

    glyph_order = [".notdef"]
    cmap = {}
    char_entries = []
    for ch in sorted(grids.keys(), key=lambda c: ord(c)):
        cp = ord(ch)
        gname = "space" if cp == 0x20 else f"uni{cp:04X}"
        glyph_order.append(gname)
        cmap[cp] = gname
        char_entries.append((ch, gname, grids[ch]))

    fb = FontBuilder(upm, isTTF=True)
    fb.setupGlyphOrder(glyph_order)
    fb.setupCharacterMap(cmap)

    glyf_map = {}
    metrics = {}

    # .notdef box
    pen = TTGlyphPen(None)
    pen.moveTo((140, 0))
    pen.lineTo((140, 1450))
    pen.lineTo((980, 1450))
    pen.lineTo((980, 0))
    pen.closePath()
    pen.moveTo((280, 140))
    pen.lineTo((840, 140))
    pen.lineTo((840, 1310))
    pen.lineTo((280, 1310))
    pen.closePath()
    glyf_map[".notdef"] = pen.glyph()
    metrics[".notdef"] = (1120, 140)

    for ch, gname, grid in char_entries:
        min_c = 15
        max_c = -1
        for row in grid:
            for c_idx, px in enumerate(row):
                if px == "#":
                    if c_idx < min_c:
                        min_c = c_idx
                    if c_idx > max_c:
                        max_c = c_idx

        pen = TTGlyphPen(None)
        if max_c < min_c:
            # Blank glyph (e.g. space)
            glyf_map[gname] = pen.glyph()
            adv = (7 * scale) if ch == " " else (11 * scale)
            metrics[gname] = (adv, 0)
            continue

        px_w = max_c - min_c + 1
        if ch in tabular_chars:
            adv_cols = 11
            left_pad = max(1, (adv_cols - px_w) // 2)
        else:
            adv_cols = px_w + 2
            left_pad = 1

        for r_idx, row in enumerate(grid):
            # Row 15 rests at y=0, row 3 cap top is at y=1456
            y0 = (15 - r_idx) * scale
            y1 = (16 - r_idx) * scale
            c_idx = min_c
            while c_idx <= max_c:
                if row[c_idx] == "#":
                    run_start = c_idx
                    while c_idx + 1 <= max_c and row[c_idx + 1] == "#":
                        c_idx += 1
                    run_end = c_idx + 1
                    x0 = (left_pad + (run_start - min_c)) * scale
                    x1 = (left_pad + (run_end - min_c)) * scale
                    # Clockwise rectangle contour for TrueType outer fill
                    pen.moveTo((x0, y0))
                    pen.lineTo((x0, y1))
                    pen.lineTo((x1, y1))
                    pen.lineTo((x1, y0))
                    pen.closePath()
                c_idx += 1

        glyf_map[gname] = pen.glyph()
        metrics[gname] = (adv_cols * scale, left_pad * scale)

    fb.setupGlyf(glyf_map)
    fb.setupHorizontalMetrics(metrics)
    fb.setupHorizontalHeader(ascent=1800, descent=-420, lineGap=0)
    fb.setupNameTable({
        "familyName": "Magic Lantern OSD",
        "styleName": "Regular",
        "uniqueFontIdentifier": "MagicLanternOSD-Regular-RecipeLabML",
        "fullName": "Magic Lantern OSD",
        "version": "Version 1.0",
        "psName": "MagicLanternOSD-Regular",
    })
    fb.setupOS2(
        sTypoAscender=1800,
        sTypoDescender=-420,
        sTypoLineGap=0,
        usWinAscent=1850,
        usWinDescent=420,
        sxHeight=1008,
        sCapHeight=1456,
    )
    fb.setupPost()

    ASSETS_FONTS.mkdir(parents=True, exist_ok=True)
    out_font = ASSETS_FONTS / "MagicLanternOSD.ttf"
    fb.save(out_font)
    print(f"saved {out_font.relative_to(ROOT)} ({len(char_entries)} glyphs, {out_font.stat().st_size} bytes)")


def build_mfilm_barlow_font():
    src_ttf = fetch(f"{GFONTS_BARLOW_RAW}/BarlowCondensed-Bold.ttf", "barlow/BarlowCondensed-Bold.ttf")
    src_ofl = fetch(f"{GFONTS_BARLOW_RAW}/OFL.txt", "barlow/OFL.txt")

    chars = set(range(0x20, 0x7F)) | {0x00B7, 0x2013, 0x2014, 0x2212}
    font = TTFont(src_ttf)
    options = subset.Options()
    options.layout_features = []
    options.name_IDs = ["*"]
    options.name_languages = ["*"]
    options.notdef_outline = True
    options.hinting = False
    options.glyph_names = False
    sub = subset.Subsetter(options)
    sub.populate(unicodes=sorted(chars))
    sub.subset(font)

    for table in ("GSUB", "GPOS", "GDEF", "STAT", "HVAR", "MVAR", "avar", "fvar", "gvar"):
        if table in font:
            del font[table]

    family = "ML Barlow Condensed Bold"
    for record in font["name"].names:
        if record.nameID in (1, 4, 16):
            record.string = family
        elif record.nameID == 6:
            record.string = family.replace(" ", "")
        elif record.nameID in (2, 17):
            record.string = "Regular"
    font["name"].names = [r for r in font["name"].names if r.nameID not in (16, 17, 25)]

    ASSETS_FONTS.mkdir(parents=True, exist_ok=True)
    out_font = ASSETS_FONTS / "MlBarlowCondensed-Bold.ttf"
    font.save(out_font)
    shutil.copyfile(src_ofl, ASSETS_FONTS / "Barlow-OFL.txt")
    print(f"saved {out_font.relative_to(ROOT)} ({out_font.stat().st_size} bytes)")


def write_license_notice():
    ASSETS_ML.mkdir(parents=True, exist_ok=True)
    notice = """Magic Lantern & M-Film Asset Attribution
========================================

1. Magic Lantern Open-Source Assets (GPL-2.0-or-later)
   Upstream sources:
   - https://github.com/frantony/magic-lantern (branch: unified)
     * doc/logo-trans.png -> assets/ml/logo.png & ic_launcher artwork
     * icons/*.png (17 icons, converted to alpha-tinted RGBA PNGs) -> assets/ml/icons/
     * data/cropmks/*.bmp & data/cropmks_rle/*.bmp -> assets/ml/cropmks/
     * src/font-med.in -> compiled into assets/fonts/MagicLanternOSD.ttf
   - https://github.com/dannephoto/magic-lantern_jip_hop (branch: master)
     * data/cropmks/2_1.bmp -> assets/ml/cropmks/2_1.bmp

   Copyright (C) 2009 Trammell Hudson & the Magic Lantern contributors.
   Licensed under the GNU General Public License, version 2 or (at your option) any later version.
   Compatible with Recipe Lab's GPL-3.0 license.

2. Barlow Condensed Font (SIL Open Font License 1.1)
   Upstream source:
   - https://github.com/google/fonts/tree/main/ofl/barlowcondensed
     * BarlowCondensed-Bold.ttf (ASCII static subset, Copyright 2017 The Barlow Project Authors / Jeremy Tribby)
       -> assets/fonts/MlBarlowCondensed-Bold.ttf
     * Full SIL OFL 1.1 text preserved in assets/fonts/Barlow-OFL.txt.
"""
    (ASSETS_ML / "LICENSE-ML.txt").write_text(notice, encoding="utf-8")
    print("saved assets/ml/LICENSE-ML.txt")


def main():
    build_logo_and_launchers()
    build_icons()
    import_cropmarks()
    build_ml_osd_font()
    build_mfilm_barlow_font()
    write_license_notice()


if __name__ == "__main__":
    main()
