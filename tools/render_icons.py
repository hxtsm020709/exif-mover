#!/usr/bin/env python3
"""Render Exif Mover icon candidates (1024px squircles) and a contact sheet."""
import math, os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

S = 1024
OUT = "/sdcard/Download/DSH-Go/Exif-Mover-icons"
os.makedirs(OUT, exist_ok=True)
FONT_BOLD = "/usr/share/fonts/truetype/freefont/FreeSansBold.ttf"
FONT_CJK = "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc"
INDIGO = (0x31, 0x5E, 0xFB, 255)
TEAL = (0x63, 0xE6, 0xD4, 255)
WHITE = (255, 255, 255, 255)
NAVY = (0x17, 0x23, 0x3B, 255)


def lerp(c1, c2, t):
    return tuple(int(round(c1[i] + (c2[i] - c1[i]) * t)) for i in range(3))


def gradient(c1, c2, angle_deg=45):
    img = Image.new("RGB", (S, S), c1)
    d = ImageDraw.Draw(img)
    a = math.radians(angle_deg)
    dx, dy = math.cos(a), math.sin(a)
    proj = [x * dx + y * dy for x, y in ((0, 0), (S, 0), (0, S), (S, S))]
    lo, hi = min(proj), max(proj)
    n = 700
    for i in range(n):
        t = i / (n - 1)
        p = lo + (hi - lo) * t
        cx, cy = p * dx, p * dy
        L = 2000
        d.line([(cx - dy * L, cy + dx * L), (cx + dy * L, cy - dx * L)], fill=lerp(c1, c2, t), width=4)
    return img.convert("RGBA")


def squircle_mask(size=S, radius_ratio=0.27):
    m = Image.new("L", (size, size), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size - 1, size - 1], radius=int(size * radius_ratio), fill=255)
    return m


def overlay(img, draw_fn):
    """Draw translucent shapes with real alpha blending (ImageDraw replaces pixels otherwise)."""
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    draw_fn(ImageDraw.Draw(layer))
    img.alpha_composite(layer)


def card(w, h, r, fill=WHITE, mountain=None, sun=None, stroke=None, stroke_w=0):
    c = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(c)
    d.rounded_rectangle([0, 0, w - 1, h - 1], radius=r, fill=fill, outline=stroke, width=stroke_w)
    if sun:
        sx, sy, sr, scol = sun
        d.ellipse([sx - sr, sy - sr, sx + sr, sy + sr], fill=scol)
    if mountain:
        col = mountain
        base = h * 0.88
        d.polygon([(w * 0.06, base), (w * 0.44, h * 0.38), (w * 0.70, base)], fill=col)
        d.polygon([(w * 0.44, base), (w * 0.68, h * 0.55), (w * 0.95, base)], fill=col)
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, w - 1, h - 1], radius=r, fill=255)
    c.putalpha(Image.composite(c.getchannel("A"), Image.new("L", (w, h), 0), m))
    return c


def arc_arrow(d, center, r, a_from, a_to, color, width, head=60):
    """Short arc from a_from to a_to with an arrow head at a_to (angles: 0=right, 90=down)."""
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


def arrow_right(d, x0, x1, cy, color, thickness):
    d.rounded_rectangle([x0, cy - thickness / 2, x1 - thickness * 0.8, cy + thickness / 2],
                        radius=thickness / 2, fill=color)
    d.polygon([(x1, cy), (x1 - thickness * 1.5, cy - thickness * 1.25),
               (x1 - thickness * 1.5, cy + thickness * 1.25)], fill=color)


def finish(img):
    img.putalpha(squircle_mask())
    return img


def icon_a():  # current design
    img = gradient((0x35, 0x64, 0xFC), (0x2A, 0x54, 0xF0), 90)
    d = ImageDraw.Draw(img)
    d.ellipse([-140, 540, 440, 1120], fill=(0x4D, 0x74, 0xFF, 255))
    d.ellipse([580, -180, 1140, 380], fill=(0x1B, 0x4A, 0xE6, 255))
    img.alpha_composite(card(380, 380, 64, fill=(255, 255, 255, 175), mountain=(0x31, 0x5E, 0xFB, 210),
                             sun=(112, 112, 44, (0x63, 0xE6, 0xD4, 255))), (236, 180))
    img.alpha_composite(card(392, 392, 64, mountain=INDIGO, sun=(122, 122, 48, TEAL)), (416, 324))
    arc_arrow(d, (400, 640), 150, 122, 40, TEAL, 36, head=86)
    return finish(img)


def icon_b():  # swap badge
    img = gradient((0x4F, 0x6B, 0xFF), (0x8B, 0x5C, 0xF6), 45)
    d = ImageDraw.Draw(img)
    overlay(img, lambda o: o.ellipse([-160, -160, 420, 420], fill=(255, 255, 255, 28)))
    img.alpha_composite(card(350, 350, 58, fill=(255, 255, 255, 185), mountain=(0x6D, 0x4A, 0xFF, 190)), (222, 178))
    img.alpha_composite(card(380, 380, 60, mountain=(0x6D, 0x4A, 0xFF, 255), sun=(118, 118, 46, TEAL)), (424, 368))
    d.ellipse([720 - 168, 716 - 168, 720 + 168, 716 + 168], fill=WHITE)
    arc_arrow(d, (720, 716), 90, 200, 340, INDIGO, 30, head=58)
    arc_arrow(d, (720, 716), 90, 20, 160, INDIGO, 30, head=58)
    return finish(img)


def icon_c():  # EXIF tag
    img = gradient((0x10, 0x1B, 0x3F), (0x1E, 0x30, 0x74), 135)
    d = ImageDraw.Draw(img)
    overlay(img, lambda o: o.ellipse([620, -140, 1200, 440], outline=(255, 255, 255, 60), width=22))
    img.alpha_composite(card(470, 430, 60, mountain=INDIGO, sun=(124, 112, 46, (0xFF, 0xB4, 0x54, 255))), (206, 326))
    d.rounded_rectangle([556, 204, 872, 352], radius=38, fill=(0x2E, 0xD3, 0xB7, 255))
    d.ellipse([590, 251, 634, 295], fill=(0x16, 0x25, 0x55, 255))
    f = ImageFont.truetype(FONT_BOLD, 86)
    d.text((662, 278), "EXIF", font=f, fill=(0x10, 0x1B, 0x3F, 255), anchor="lm")
    return finish(img)


def icon_d():  # move glyph
    img = gradient((0xF4, 0xF6, 0xFB), (0xE4, 0xE9, 0xF5), 90)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([236, 236, 566, 566], radius=72, outline=(0xB4, 0xC0, 0xD9, 255), width=24)
    d.rounded_rectangle([470, 470, 812, 812], radius=72, fill=INDIGO)
    arrow_right(d, 524, 758, 641, WHITE, 46)
    d.ellipse([790, 440, 850, 500], fill=TEAL)
    return finish(img)


def icon_e():  # letter mark
    img = gradient((0x0E, 0xA5, 0xE9), (0x63, 0x66, 0xF1), 45)
    d = ImageDraw.Draw(img)
    overlay(img, lambda o: o.ellipse([-150, 620, 330, 1100], fill=(255, 255, 255, 40)))
    f = ImageFont.truetype(FONT_BOLD, 580)
    d.text((512, 505), "M", font=f, fill=WHITE, anchor="mm")
    d.ellipse([700, 700, 796, 796], fill=TEAL)
    return finish(img)


def icon_f():  # outline frames
    img = gradient((0xF8, 0xF9, 0xFC), (0xEC, 0xEF, 0xF7), 90)
    d = ImageDraw.Draw(img)
    img.alpha_composite(card(370, 370, 56, fill=(255, 255, 255, 255), mountain=(0xDD, 0xE6, 0xFF, 255),
                             sun=(118, 112, 44, TEAL), stroke=INDIGO, stroke_w=24), (226, 192))
    img.alpha_composite(card(370, 370, 56, fill=(255, 255, 255, 255), mountain=INDIGO,
                             stroke=INDIGO, stroke_w=24), (430, 392))
    arc_arrow(d, (400, 660), 160, 122, 40, (0x14, 0xB8, 0xA6, 255), 34, head=84)
    return finish(img)


ICONS = [
    ("A", "当前方案 · 双照片 + 箭头", icon_a()),
    ("B", "交换 · 双卡 + 循环箭头徽章", icon_b()),
    ("C", "标签 · 照片 + EXIF 吊牌", icon_c()),
    ("D", "搬移 · 方块位移箭头", icon_d()),
    ("E", "字母 · M 标记", icon_e()),
    ("F", "线条 · 描边相框", icon_f()),
]

for key, _, img in ICONS:
    img.save(f"{OUT}/Exif-Mover-icon-{key}.png")

# Contact sheet
cols, cell_w, icon_size, row_h = 3, 600, 480, 640
W, H = cols * cell_w, 120 + 2 * row_h
sheet = Image.new("RGB", (W, H), (0xE8, 0xEB, 0xF1))
sd = ImageDraw.Draw(sheet)
sd.text((40, 34), "Exif Mover 图标候选", font=ImageFont.truetype(FONT_CJK, 60), fill=NAVY)
sd.text((W - 40, 50), "选择 A–F", font=ImageFont.truetype(FONT_CJK, 40), fill=(0x66, 0x70, 0x85), anchor="ra")
label_font = ImageFont.truetype(FONT_CJK, 40)
for i, (key, label, img) in enumerate(ICONS):
    col, row = i % cols, i // cols
    x = col * cell_w + (cell_w - icon_size) // 2
    y = 120 + row * row_h + 20
    shadow = Image.new("RGBA", (icon_size + 80, icon_size + 80), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle([40, 50, 40 + icon_size, 50 + icon_size],
                                             radius=int(icon_size * 0.27), fill=(0x20, 0x2A, 0x40, 90))
    shadow = shadow.filter(ImageFilter.GaussianBlur(18))
    sheet.paste(shadow, (x - 40, y - 30), shadow)
    sheet.paste(img.resize((icon_size, icon_size), Image.LANCZOS), (x, y), img.resize((icon_size, icon_size), Image.LANCZOS))
    sd.rounded_rectangle([x + icon_size - 54, y - 14, x + icon_size + 14, y + 54], radius=34, fill=NAVY)
    sd.text((x + icon_size - 20, y + 20), key, font=ImageFont.truetype(FONT_BOLD, 40), fill=WHITE, anchor="mm")
    sd.text((col * cell_w + cell_w // 2, y + icon_size + 60), label, font=label_font, fill=NAVY, anchor="mm")
sheet.save(f"{OUT}/Exif-Mover-icons.png", optimize=True)
sheet.save(f"{OUT}/Exif-Mover-icons.jpg", quality=92)
print("done", OUT)
