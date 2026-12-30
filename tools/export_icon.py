#!/usr/bin/env python3
"""Export icon F as Android launcher assets: glyph scaled/centred for the adaptive safe zone."""
import math, os, sys
from PIL import Image, ImageDraw

S = 1024
RES = "/sdcard/myagent/ExifCopier/app/src/main/res"
PREVIEW_DIR = "/sdcard/Download/DSH-Go/Exif-Mover-icons"
GLYPH_RATIO = float(os.environ.get("GLYPH_RATIO", "0.40"))  # glyph size relative to the 108dp layer
INDIGO = (0x31, 0x5E, 0xFB, 255)
TEAL = (0x63, 0xE6, 0xD4, 255)
WHITE = (255, 255, 255, 255)


def lerp(c1, c2, t):
    return tuple(int(round(c1[i] + (c2[i] - c1[i]) * t)) for i in range(3))


def gradient(c1, c2, angle_deg=90):
    img = Image.new("RGB", (S, S), c1)
    d = ImageDraw.Draw(img)
    a = math.radians(angle_deg)
    dx, dy = math.cos(a), math.sin(a)
    proj = [x * dx + y * dy for x, y in ((0, 0), (S, 0), (0, S), (S, S))]
    lo, hi = min(proj), max(proj)
    for i in range(700):
        t = i / 699
        p = lo + (hi - lo) * t
        cx, cy = p * dx, p * dy
        d.line([(cx - dy * 2000, cy + dx * 2000), (cx + dy * 2000, cy - dx * 2000)], fill=lerp(c1, c2, t), width=4)
    return img.convert("RGBA")


def card(w, h, r, fill=WHITE, mountain=None, sun=None, stroke=None, stroke_w=0):
    c = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(c)
    d.rounded_rectangle([0, 0, w - 1, h - 1], radius=r, fill=fill, outline=stroke, width=stroke_w)
    if sun:
        sx, sy, sr, scol = sun
        d.ellipse([sx - sr, sy - sr, sx + sr, sy + sr], fill=scol)
    if mountain:
        base = h * 0.88
        d.polygon([(w * 0.06, base), (w * 0.44, h * 0.38), (w * 0.70, base)], fill=mountain)
        d.polygon([(w * 0.44, base), (w * 0.68, h * 0.55), (w * 0.95, base)], fill=mountain)
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, w - 1, h - 1], radius=r, fill=255)
    c.putalpha(Image.composite(c.getchannel("A"), Image.new("L", (w, h), 0), m))
    return c


def arc_arrow(d, center, r, a_from, a_to, color, width, head=60):
    cx, cy = center
    diff = (a_to - a_from) % 360
    ccw = diff > 180
    start, end = (a_to, a_from) if ccw else (a_from, a_to)
    d.arc([cx - r, cy - r, cx + r, cy + r], start=start, end=end, fill=color, width=width)
    a = math.radians(a_to)
    px, py = cx + r * math.cos(a), cy + r * math.sin(a)
    tx, ty = (math.sin(a), -math.cos(a)) if ccw else (-math.sin(a), math.cos(a))
    tip = (px + tx * head * 0.95, py + ty * head * 0.95)
    bx, by = px - tx * head * 0.3, py - ty * head * 0.3
    nx, ny = -ty, tx
    d.polygon([tip, (bx + nx * head * 0.78, by + ny * head * 0.78),
               (bx - nx * head * 0.78, by - ny * head * 0.78)], fill=color)


def draw_glyph():
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    img.alpha_composite(card(370, 370, 56, fill=WHITE, mountain=(0xDD, 0xE6, 0xFF, 255),
                             sun=(118, 112, 44, TEAL), stroke=INDIGO, stroke_w=24), (226, 192))
    img.alpha_composite(card(370, 370, 56, fill=WHITE, mountain=INDIGO,
                             stroke=INDIGO, stroke_w=24), (430, 392))
    arc_arrow(d, (400, 660), 160, 122, 40, (0x14, 0xB8, 0xA6, 255), 34, head=84)
    return img


def centroid(img):
    a = img.getchannel("A")
    cols = list(a.resize((a.width, 1), Image.Resampling.BOX).getdata())
    rows = list(a.resize((1, a.height), Image.Resampling.BOX).getdata())

    def weighted(vals):
        total = sum(vals)
        return sum(i * v for i, v in enumerate(vals)) / total if total else 0.0
    return weighted(cols), weighted(rows)


def fit(glyph, ratio):
    """Scale the glyph so its longest side spans `ratio` of the layer, then centre it."""
    bbox = glyph.getbbox()
    bw, bh = bbox[2] - bbox[0], bbox[3] - bbox[1]
    scale = ratio * S / max(bw, bh)
    cx, cy = centroid(glyph)
    bx, by = (bbox[0] + bbox[2]) / 2, (bbox[1] + bbox[3]) / 2
    # Anchor between the bounding-box centre and the alpha centroid = perceived centre of mass.
    ax, ay = (cx + bx) / 2, (cy + by) / 2
    size = (round(S * scale), round(S * scale))
    scaled = glyph.resize(size, Image.Resampling.LANCZOS)
    layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    layer.alpha_composite(scaled, (round(S / 2 - ax * scale), round(S / 2 - ay * scale)))
    return layer


def mask(img, shape):
    m = Image.new("L", (S, S), 0)
    md = ImageDraw.Draw(m)
    if shape == "circle":
        md.ellipse([0, 0, S - 1, S - 1], fill=255)
    else:
        md.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * 0.27), fill=255)
    out = img.copy()
    out.putalpha(m)
    return out


def save(img, px, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.resize((px, px), Image.Resampling.LANCZOS).save(path, optimize=True)


def compose(foreground, shape):
    img = gradient((0xF8, 0xF9, 0xFC), (0xEC, 0xEF, 0xF7), 90)
    img.alpha_composite(foreground)
    return mask(img, shape)


if __name__ == "__main__":
    glyph = draw_glyph()
    foreground = fit(glyph, GLYPH_RATIO)
    if "--preview" in sys.argv:
        old = fit(glyph, 0.60)  # roughly the previous oversised placement
        sheet = Image.new("RGB", (1000, 560), (0x3A, 0x33, 0x30))
        d = ImageDraw.Draw(sheet)
        for i, (label, fg) in enumerate((("旧 v1.3.1", old), (f"新 ({int(GLYPH_RATIO*100)}%)", foreground))):
            x = 90 + i * 460
            icon = compose(fg, "squircle").resize((320, 320), Image.Resampling.LANCZOS)
            sheet.paste(icon, (x, 90), icon)
            d.text((x + 160, 460), label, fill=(255, 255, 255), anchor="mm")
            d.rounded_rectangle([x + 160 - 100, 510, x + 160 + 100, 540], radius=16, fill=(120, 120, 120))
        sheet.save(f"{PREVIEW_DIR}/icon-fit-preview.png")
        print("preview saved")
        sys.exit(0)
    for dpi, px in (("mdpi", 108), ("hdpi", 162), ("xhdpi", 216), ("xxhdpi", 324), ("xxxhdpi", 432)):
        save(foreground, px, f"{RES}/drawable-{dpi}/ic_launcher_foreground.png")
    squircle, circle = compose(foreground, "squircle"), compose(foreground, "circle")
    for dpi, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        save(squircle, px, f"{RES}/mipmap-{dpi}/ic_launcher.png")
        save(circle, px, f"{RES}/mipmap-{dpi}/ic_launcher_round.png")
        save(squircle, px, f"{RES}/drawable-{dpi}/ic_launcher_legacy.png")
    print("exported")
