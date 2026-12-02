#!/usr/bin/env python3
"""Generate 17 realistic 35mm film box-flap + metallic patrone (canister) PNG graphics.

Outputs 180x136 RGBA PNGs to assets/ml/films/<key>.png using the bundled fonts
MlBarlowCondensed-Bold.ttf and MagicLanternOSD.ttf. Uses authentic film-stock color
palettes, process codes, DX-style canisters, perforated film leaders, and paper grain
without trademarked corporate wordmarks.

Run:
    uv run --with pillow python3 tools/generate-film-art.py
"""

from pathlib import Path
import random

try:
    from PIL import Image, ImageDraw, ImageFont
except ImportError as exc:
    raise SystemExit("Pillow is required: uv run --with pillow python3 tools/generate-film-art.py") from exc

ROOT = Path(__file__).resolve().parents[1]
OUT_DIR = ROOT / "assets" / "ml" / "films"
BARLOW_TTF = ROOT / "assets" / "fonts" / "MlBarlowCondensed-Bold.ttf"
OSD_TTF = ROOT / "assets" / "fonts" / "MagicLanternOSD.ttf"

# Upsample 2x (360x272) then Lanczos-downsample to 180x136 for crisp edges and specular shading.
W, H = 180, 136
S = 2
CW, CH = W * S, H * S

# (key, title, subtitle, iso_tag, box_bg, box_band, box_accent, box_fg, can_body, can_accent, can_fg, leader_tint, seed)
STOCKS = [
    # Kodak (12)
    ("kodak_portra", "PORTRA", "PRO C-41  135-36", "400",
     (242, 223, 186), (218, 165, 58), (138, 42, 48), (34, 24, 18),
     (228, 178, 66), (146, 46, 52), (32, 22, 16), (92, 54, 34), 101),
    ("kodak_portra160", "PORTRA", "NATURAL C-41", "160",
     (244, 234, 212), (206, 152, 62), (48, 92, 134), (30, 26, 22),
     (222, 174, 88), (48, 92, 134), (28, 24, 20), (88, 52, 34), 118),
    ("kodak_portra800", "PORTRA", "HIGH SPEED C-41", "800",
     (236, 206, 148), (196, 138, 42), (128, 34, 42), (32, 22, 16),
     (214, 158, 52), (128, 34, 42), (30, 20, 14), (92, 54, 34), 125),
    ("kodak_gold", "GOLD", "COLOR NEG C-41", "200",
     (246, 198, 28), (212, 52, 32), (24, 24, 26), (22, 18, 14),
     (244, 192, 26), (206, 46, 30), (24, 20, 16), (86, 50, 32), 102),
    ("kodak_colorplus", "COLORPLUS", "WARM NEG C-41", "200",
     (240, 184, 34), (178, 44, 32), (44, 42, 40), (26, 20, 16),
     (236, 180, 32), (178, 44, 32), (26, 20, 16), (86, 50, 32), 126),
    ("kodak_proimage", "PRO IMAGE", "PORTRAIT C-41", "100",
     (246, 244, 238), (242, 194, 30), (198, 42, 38), (26, 24, 22),
     (242, 194, 30), (198, 42, 38), (24, 22, 20), (88, 52, 34), 127),
    ("kodak_ultramax", "ULTRAMAX", "ALL-AROUND C-41", "400",
     (244, 202, 32), (28, 68, 146), (208, 44, 36), (22, 24, 28),
     (28, 68, 146), (244, 202, 32), (248, 248, 250), (88, 52, 34), 119),
    ("kodak_ektar", "EKTAR", "FINE GRAIN C-41", "100",
     (28, 28, 32), (194, 38, 44), (226, 178, 52), (248, 244, 236),
     (204, 42, 46), (230, 182, 58), (248, 244, 236), (82, 46, 32), 103),
    ("kodak_e100", "E100", "EKTACHROME E-6", "100",
     (26, 30, 38), (238, 190, 32), (38, 136, 196), (246, 248, 250),
     (32, 36, 46), (238, 190, 32), (246, 248, 250), (48, 58, 72), 128),
    ("kodachrome_64", "KODACHROME", "CLASSIC SLIDE K-14", "64",
     (238, 188, 34), (186, 34, 32), (22, 22, 24), (24, 20, 16),
     (186, 34, 32), (238, 188, 34), (250, 248, 244), (72, 44, 36), 120),
    ("kodak_trix", "TRI-X", "PANCHRO B&W", "400",
     (242, 196, 30), (34, 36, 40), (220, 222, 226), (24, 24, 26),
     (240, 194, 32), (38, 40, 44), (22, 22, 24), (54, 54, 58), 104),
    ("kodak_tmax", "T-MAX", "T-GRAIN B&W", "400",
     (240, 192, 30), (84, 52, 118), (32, 34, 38), (24, 22, 26),
     (238, 190, 32), (84, 52, 118), (24, 22, 26), (52, 52, 58), 129),
    # Fuji Film (8)
    ("fujicolor_100", "FUJICOLOR", "DAYLIGHT C-41", "100",
     (246, 248, 244), (18, 146, 82), (212, 42, 46), (22, 32, 26),
     (22, 148, 84), (212, 42, 46), (248, 252, 248), (72, 54, 40), 130),
    ("fuji_c200", "C200", "COLOR NEG C-41", "200",
     (20, 142, 80), (206, 40, 44), (242, 246, 242), (248, 252, 248),
     (24, 146, 84), (242, 246, 242), (24, 30, 26), (74, 52, 38), 131),
    ("fuji_reala", "REALA", "4TH COLOR LAYER", "100",
     (16, 108, 68), (198, 162, 72), (188, 42, 52), (248, 250, 244),
     (18, 116, 74), (198, 162, 72), (248, 250, 244), (70, 54, 42), 132),
    ("fuji_pro400h", "PRO 400H", "4TH LAYER PASTEL", "400H",
     (22, 124, 78), (234, 238, 234), (168, 54, 72), (248, 252, 248),
     (232, 236, 234), (22, 124, 78), (24, 28, 26), (72, 56, 44), 121),
    ("fuji_superia", "SUPERIA", "X-TRA 400 C-41", "400",
     (24, 138, 84), (238, 242, 238), (206, 44, 48), (248, 252, 248),
     (26, 148, 90), (206, 46, 50), (248, 252, 248), (74, 52, 38), 109),
    ("fuji_premium400", "PREMIUM", "SUPERIA 400 JP", "400",
     (18, 128, 76), (214, 178, 92), (198, 38, 46), (250, 250, 244),
     (214, 178, 92), (18, 128, 76), (26, 28, 24), (76, 54, 40), 133),
    ("fuji_simpleace", "SIMPLE ACE", "LENS-IN FILM", "400",
     (22, 152, 86), (28, 30, 34), (218, 38, 42), (248, 252, 248),
     (28, 30, 34), (22, 152, 86), (248, 252, 248), (74, 52, 38), 134),
    ("fuji_natura", "NATURA", "HIGH SPEED C-41", "1600",
     (24, 38, 56), (34, 148, 94), (232, 122, 44), (246, 248, 250),
     (28, 44, 64), (232, 122, 44), (246, 248, 250), (62, 54, 52), 122),
    # Fuji Sim (7)
    ("fuji_provia", "PROVIA", "STANDARD SIM", "100F",
     (20, 116, 72), (36, 108, 196), (240, 244, 248), (246, 250, 248),
     (26, 134, 82), (42, 118, 206), (246, 250, 248), (44, 54, 68), 107),
    ("fuji_velvia", "VELVIA", "SLIDE REVERSAL E-6", "50",
     (18, 108, 66), (26, 28, 32), (208, 46, 118), (246, 250, 246),
     (22, 128, 76), (212, 56, 126), (246, 250, 246), (48, 40, 60), 106),
    ("fuji_astia", "ASTIA", "SOFT SLIDE E-6", "100F",
     (22, 122, 76), (226, 112, 134), (244, 246, 244), (248, 252, 248),
     (26, 132, 82), (226, 112, 134), (248, 252, 248), (56, 48, 62), 135),
    ("fuji_chrome", "CL. CHROME", "DOCUMENTARY SIM", "200",
     (34, 48, 42), (178, 136, 72), (112, 146, 126), (242, 236, 222),
     (168, 126, 66), (34, 52, 44), (246, 240, 228), (64, 56, 46), 108),
    ("fuji_classicneg", "CL. NEG", "STREET COLOR", "200",
     (38, 48, 46), (198, 84, 48), (138, 158, 142), (244, 242, 236),
     (44, 54, 52), (198, 84, 48), (244, 242, 236), (68, 52, 42), 136),
    ("fuji_eterna", "ETERNA", "MOTION PICTURE", "400T",
     (22, 36, 42), (54, 118, 126), (188, 156, 84), (238, 246, 246),
     (28, 44, 52), (54, 118, 126), (238, 246, 246), (46, 58, 64), 137),
    ("fuji_acros", "ACROS", "ORTHO MONO", "100",
     (188, 194, 200), (42, 46, 52), (26, 142, 86), (28, 30, 34),
     (176, 182, 190), (26, 142, 86), (24, 26, 30), (50, 52, 56), 110),
    # Cine (2)
    ("cinestill_800t", "800T", "TUNGSTEN HALATION", "800",
     (18, 24, 38), (204, 42, 54), (56, 189, 248), (244, 248, 252),
     (24, 32, 48), (212, 46, 58), (244, 248, 252), (42, 56, 76), 111),
    ("cinestill_50d", "50D", "DAYLIGHT CINE", "50D",
     (34, 44, 58), (222, 168, 52), (66, 154, 198), (244, 246, 250),
     (46, 58, 74), (222, 168, 52), (244, 246, 250), (48, 60, 76), 123),
    # Ilford (2)
    ("ilford_hp5", "HP5+", "MONO SILVER B&W", "400",
     (238, 240, 242), (24, 26, 30), (34, 168, 84), (22, 24, 28),
     (28, 30, 34), (34, 168, 84), (244, 246, 248), (48, 50, 54), 112),
    ("ilford_delta3200", "DELTA", "HIGH SPEED B&W", "3200",
     (26, 28, 32), (234, 236, 240), (212, 46, 46), (246, 248, 250),
     (36, 38, 42), (212, 46, 46), (246, 248, 250), (42, 44, 48), 124),
    # Other Stocks (2) + fallback
    ("agfa_vista", "VISTA", "CLASSIC COLOR", "200",
     (208, 44, 38), (224, 226, 232), (34, 36, 42), (248, 246, 244),
     (210, 48, 40), (232, 234, 238), (248, 246, 244), (82, 46, 34), 113),
    ("polaroid_instax", "INSTANT", "INTEGRAL PRINT", "800",
     (244, 242, 236), (34, 36, 42), (232, 168, 42), (24, 26, 30),
     (236, 234, 228), (214, 56, 48), (24, 26, 30), (70, 54, 44), 114),
    ("sony_isp", "CINE-LOG", "BIONZ ISP CURVE", "LOG",
     (18, 26, 36), (34, 48, 66), (56, 189, 248), (238, 246, 252),
     (28, 38, 52), (56, 189, 248), (238, 246, 252), (40, 52, 68), 117),
]


def clamp8(v: float) -> int:
    return max(0, min(255, int(round(v))))


def shade(rgb, factor: float, lift: float = 0.0):
    return (
        clamp8(rgb[0] * factor + lift),
        clamp8(rgb[1] * factor + lift),
        clamp8(rgb[2] * factor + lift),
    )


def add_grain(img: Image.Image, rng: random.Random, strength: int = 5):
    px = img.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            d = rng.randint(-strength, strength)
            px[x, y] = (clamp8(r + d), clamp8(g + d), clamp8(b + d), a)


def draw_film_stock(spec):
    (key, title, subtitle, iso_tag, box_bg, box_band, box_accent, box_fg,
     can_body, can_accent, can_fg, leader_tint, seed) = spec
    rng = random.Random(seed)

    f_title = ImageFont.truetype(str(BARLOW_TTF), 21 * S)
    f_iso = ImageFont.truetype(str(BARLOW_TTF), 18 * S)
    f_sub = ImageFont.truetype(str(OSD_TTF), 7 * S)
    f_can = ImageFont.truetype(str(BARLOW_TTF), 11 * S)

    img = Image.new("RGBA", (CW, CH), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    # 1. Realistic tucked 35mm cardboard box flap (left-center)
    bx0, by0, bx1, by1 = 10 * S, 12 * S, 114 * S, 118 * S
    # Soft drop shadow
    d.rounded_rectangle([bx0 + 3 * S, by0 + 4 * S, bx1 + 4 * S, by1 + 5 * S], radius=6 * S, fill=(0, 0, 0, 115))
    # Cardboard thickness edge
    d.rounded_rectangle([bx0 - 1 * S, by0 - 1 * S, bx1 + 2 * S, by1 + 2 * S], radius=5 * S, fill=(210, 198, 178, 255))
    # Main box surface
    d.rounded_rectangle([bx0, by0, bx1, by1], radius=4 * S, fill=(*box_bg, 255))

    # Top perforated box-tab flap notch
    d.rectangle([bx0, by0, bx1, by0 + 18 * S], fill=(*box_band, 255))
    d.rectangle([bx0, by0 + 18 * S, bx1, by0 + 23 * S], fill=(*box_accent, 255))
    for nx in range(bx0 + 6 * S, bx1 - 4 * S, 9 * S):
        d.line([nx, by0 + 17 * S, nx + 4 * S, by0 + 17 * S], fill=(255, 255, 255, 110), width=1 * S)

    # Special Polaroid/Instax rainbow bar
    if key == "polaroid_instax":
        rainbow = [(222, 48, 42), (236, 128, 34), (242, 206, 38), (54, 168, 86), (48, 138, 214)]
        rw = (bx1 - bx0 - 16 * S) // len(rainbow)
        for idx, rc in enumerate(rainbow):
            rx = bx0 + 8 * S + idx * rw
            d.rectangle([rx, by1 - 24 * S, rx + rw, by1 - 15 * S], fill=(*rc, 255))

    # ISO speed pill in bottom-left of box
    iso_x0, iso_y0, iso_x1, iso_y1 = bx0 + 7 * S, by1 - 36 * S, bx0 + 46 * S, by1 - 14 * S
    d.rounded_rectangle([iso_x0, iso_y0, iso_x1, iso_y1], radius=3 * S, fill=(*box_accent, 255))
    d.text((iso_x0 + 5 * S, iso_y0 + 1 * S), iso_tag, font=f_iso, fill=(250, 250, 252, 255))

    # Stock title & subtitle on box face
    d.text((bx0 + 8 * S, by0 + 29 * S), title, font=f_title, fill=(*box_fg, 255))
    d.text((bx0 + 8 * S, by0 + 55 * S), subtitle, font=f_sub, fill=(*box_fg, 215))

    # Small corner registration bars
    d.rectangle([bx0 + 7 * S, by1 - 10 * S, bx0 + 54 * S, by1 - 7 * S], fill=(*box_band, 220))
    # Subtle paper texture on box only
    box_crop = img.crop((bx0, by0, bx1, by1))
    add_grain(box_crop, rng, strength=4)
    img.paste(box_crop, (bx0, by0), box_crop)

    # 2. Perforated 35mm film leader strip emerging out of canister bottom
    lx0, ly0, lx1, ly1 = 76 * S, 96 * S, 132 * S, 124 * S
    d.polygon([
        (lx0 + 8 * S, ly0),
        (lx1, ly0 + 4 * S),
        (lx1, ly1),
        (lx0 + 2 * S, ly1 - 4 * S),
    ], fill=(*leader_tint, 245), outline=(22, 18, 16, 220))
    # Sprocket perforations
    for px_s in range(lx0 + 10 * S, lx1 - 6 * S, 9 * S):
        d.rounded_rectangle([px_s, ly1 - 10 * S, px_s + 5 * S, ly1 - 6 * S], radius=1 * S, fill=(14, 16, 20, 220))

    # 3. 3D cylindrical 35mm metallic patrone (right foreground)
    cx0, cy0, cx1, cy1 = 104 * S, 24 * S, 168 * S, 122 * S
    cw = cx1 - cx0

    # Canister shadow
    d.rounded_rectangle([cx0 + 4 * S, cy0 + 4 * S, cx1 + 4 * S, cy1 + 4 * S], radius=6 * S, fill=(0, 0, 0, 130))

    # Spool knob on top + metal rim caps
    kx0, kx1 = cx0 + int(cw * 0.31), cx0 + int(cw * 0.69)
    for x in range(kx0, kx1):
        u = (x - kx0) / max(1, (kx1 - kx0 - 1))
        spec_f = 0.55 + 0.55 * (1.0 - abs(u - 0.35) * 2.0)
        col = shade((46, 50, 58), spec_f)
        d.line([x, cy0 - 11 * S, x, cy0], fill=(*col, 255))
    d.rectangle([kx0 - 1 * S, cy0 - 12 * S, kx1 + 1 * S, cy0 - 9 * S], fill=(92, 98, 108, 255))

    # Cylindrical body vertical specular strips
    body_top = cy0 + 4 * S
    body_bot = cy1 - 4 * S
    for x in range(cx0, cx1):
        u = (x - cx0) / max(1, (cw - 1))
        # Cylindrical highlight around u=0.30, shadow toward right edge u=0.88
        if u < 0.30:
            f = 0.72 + 0.48 * (u / 0.30)
        elif u < 0.85:
            f = 1.20 - 0.62 * ((u - 0.30) / 0.55)
        else:
            f = 0.58 + 0.16 * ((u - 0.85) / 0.15)
        lift = 28.0 if 0.22 <= u <= 0.36 else 0.0

        # Metal caps
        cap_col = shade((38, 42, 48), f, lift * 0.5)
        d.line([x, cy0, x, body_top], fill=(*cap_col, 255))
        d.line([x, body_bot, x, cy1], fill=(*cap_col, 255))

        # Colored canister body + lower accent band
        split_y = body_top + int((body_bot - body_top) * 0.68)
        main_col = shade(can_body, f, lift)
        band_col = shade(can_accent, f, lift * 0.7)
        d.line([x, body_top, x, split_y], fill=(*main_col, 255))
        d.line([x, split_y, x, body_bot], fill=(*band_col, 255))

    # Dark velvet light-trap lip on left of canister
    d.rectangle([cx0 - 4 * S, body_top + 6 * S, cx0 + 2 * S, body_bot - 6 * S], fill=(20, 22, 26, 255))

    # Silver DX code squares on back-right edge of canister
    dx_x = cx1 - 15 * S
    for row_i in range(4):
        dy = body_top + 10 * S + row_i * 12 * S
        is_silver = (row_i + seed) % 2 == 0
        c_dx = (206, 212, 220, 255) if is_silver else (24, 26, 30, 255)
        d.rectangle([dx_x, dy, dx_x + 9 * S, dy + 8 * S], fill=c_dx, outline=(16, 18, 22, 180))

    # Label text on canister face
    d.text((cx0 + 7 * S, body_top + 8 * S), title[:6], font=f_can, fill=(*can_fg, 255))
    d.text((cx0 + 8 * S, body_top + 24 * S), iso_tag, font=f_iso, fill=(*can_fg, 240))
    d.text((cx0 + 8 * S, body_bot - 16 * S), "35mm", font=f_sub, fill=(248, 248, 250, 235))

    # Rim highlight lines
    d.line([cx0, cy0, cx1, cy0], fill=(160, 168, 178, 190), width=1 * S)
    d.line([cx0, cy1, cx1, cy1], fill=(10, 12, 16, 220), width=1 * S)

    out_im = img.resize((W, H), Image.Resampling.LANCZOS)
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    out_path = OUT_DIR / f"{key}.png"
    out_im.save(out_path, format="PNG", optimize=True)
    return out_path


def main():
    paths = [draw_film_stock(s) for s in STOCKS]
    total = sum(p.stat().st_size for p in paths)
    print(f"generated {len(paths)} 35mm film stock artworks in {OUT_DIR.relative_to(ROOT)} ({total} bytes total)")


if __name__ == "__main__":
    main()
