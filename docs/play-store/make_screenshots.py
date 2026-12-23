"""Frames and captions the Play Store phone screenshots (#441).

Takes the raw 1080x2340 captures in screenshots/raw-2026-12/ and writes screenshots/1-home.png ...
8-themes.png at 1440x2560: Play only takes 9:16 (or 16:9) phone screenshots, so the full-height
S23 capture goes into a phone frame on the feature graphic's brown, with an English caption above
it (one set for all 11 listings, as decided in #441).

The captions are Noto Serif Bold (OFL) and Roboto (Apache 2.0), the feature graphic's fonts. They
aren't in this public repo; pull them from any Android system image:
    adb pull /system/fonts/NotoSerif-Bold.ttf
    adb pull /system/fonts/Roboto-Regular.ttf

    python docs/play-store/make_screenshots.py FONT_DIR

Needs Pillow (pip install pillow).
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(HERE, "screenshots", "raw-2026-12")
OUT = os.path.join(HERE, "screenshots")

W, H = 1440, 2560
SS = 4  # supersampling for the rounded corners

# The feature graphic's colors (feature-graphic.svg): the brown tile, its glow, the gold name
# and the cream tagline.
TILE_TOP, TILE_BOTTOM = (0x8C, 0x62, 0x34), (0x57, 0x3A, 0x1A)
GLOW = (0xB0, 0x80, 0x49)
GOLD = (0xF6, 0xD8, 0x93)
CREAM = (0xF7, 0xEF, 0xDF)
BEZEL = (0x1A, 0x16, 0x12)
RIM = (0x4A, 0x3A, 0x2A)

# (output, raw capture, caption, line under it). Public-domain text only (BSB, KJV, Lutherbibel
# 1912, Reina-Valera 1909), never Lockman text, and no personal data (#441).
SHOTS = [
    ("1-home.png", "01-home.png", "A verse for every day",
     "With a daily reminder and a home screen widget"),
    ("2-reader.png", "02-reader.png", "Read and highlight",
     "Psalms and poetry keep their lines"),
    ("3-search-by-meaning.png", "03-search-meaning.png", "Search by meaning",
     "Find verses about what you mean, in any words"),
    ("4-bible-helper.png", "04-bible-helper.png", "Ask the Bible Helper",
     "Answers that cite the verses they rest on"),
    ("5-memorize.png", "05-memorize.png", "Memorize verses",
     "Practice with seven short games"),
    ("6-compare.png", "06-compare.png", "Compare versions",
     "One verse in several translations"),
    ("7-audio.png", "07-audio.png", "Listen to the Bible",
     "The Berean Standard Bible, read aloud in English"),
]
THEMES = ("8-themes.png", "Six color themes", "Each one in light and dark")

# ThemePalette's primary colors (ui/theme/Color.kt), light then dark, for the swatches.
PALETTES = [
    ("Parchment", (0x80, 0x5A, 0x2B), (0xD9, 0xA8, 0x5C)),
    ("Ink", (0x11, 0x11, 0x11), (0xFF, 0xFF, 0xFF)),
    ("Graphite", (0x3F, 0x48, 0x56), (0xB6, 0xC0, 0xCF)),
    ("Sage", (0x4C, 0x68, 0x42), (0xA9, 0xC7, 0x9A)),
    ("Slate", (0x2D, 0x5B, 0x88), (0x9C, 0xC2, 0xEA)),
    ("Rose", (0x8B, 0x4A, 0x63), (0xE8, 0xAF, 0xC2)),
]


def background():
    img = Image.new("RGB", (W, H))
    px = ImageDraw.Draw(img)
    for y in range(H):
        t = y / (H - 1)
        px.line([(0, y), (W, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(TILE_TOP, TILE_BOTTOM)))
    # A soft glow behind the caption, like the one behind the feature graphic's book.
    glow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(glow).ellipse([W / 2 - 900, -700, W / 2 + 900, 1000], fill=140)
    glow = glow.filter(ImageFilter.GaussianBlur(220))
    img.paste(Image.new("RGB", (W, H), GLOW), (0, 0), glow)
    return img


def rounded_mask(size, radius):
    w, h = size
    m = Image.new("L", (w * SS, h * SS), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, w * SS - 1, h * SS - 1], radius * SS, fill=255)
    return m.resize(size, Image.LANCZOS)


def phone(raw_path, screen_w):
    """The capture scaled to screen_w, with rounded corners, in a dark bezel."""
    shot = Image.open(raw_path).convert("RGB")
    screen_h = round(screen_w * shot.height / shot.width)
    shot = shot.resize((screen_w, screen_h), Image.LANCZOS)
    bezel = round(screen_w * 0.024)
    radius = round(screen_w * 0.075)
    pw, ph = screen_w + 2 * bezel, screen_h + 2 * bezel
    body = Image.new("RGB", (pw, ph), BEZEL)
    rim = Image.new("RGB", (pw, ph), RIM)
    # A 3 px lighter rim around the bezel so it doesn't melt into the dark brown.
    inner = rounded_mask((pw - 6, ph - 6), radius + bezel - 3)
    rim.paste(body.crop((0, 0, pw - 6, ph - 6)), (3, 3), inner)
    rim.paste(shot, (bezel, bezel), rounded_mask((screen_w, screen_h), radius))
    return rim, rounded_mask((pw, ph), radius + bezel)


def place(canvas, raw_path, screen_w, x, y):
    img, mask = phone(raw_path, screen_w)
    shadow = Image.new("L", canvas.size, 0)
    shadow.paste(mask.point(lambda v: v * 0.55), (x, y + 28))
    shadow = shadow.filter(ImageFilter.GaussianBlur(36))
    canvas.paste(Image.new("RGB", canvas.size, (0x24, 0x17, 0x09)), (0, 0), shadow)
    canvas.paste(img, (x, y), mask)
    return img.size


def caption(canvas, fonts, title, line):
    d = ImageDraw.Draw(canvas)
    d.text((W / 2, 250), title, font=fonts["title"], fill=GOLD, anchor="ms")
    d.text((W / 2, 345), line, font=fonts["line"], fill=CREAM, anchor="ms")


def swatches(canvas, fonts, top):
    d = ImageDraw.Draw(canvas)
    size, step = 104, 196
    x0 = (W - (step * (len(PALETTES) - 1) + size)) / 2
    for i, (name, light, dark) in enumerate(PALETTES):
        x = round(x0 + i * step)
        # Each circle is the theme's light primary on the left and its dark primary on the right.
        disc = Image.new("RGB", (size, size), light)
        disc.paste(Image.new("RGB", (size // 2, size), dark), (size // 2, 0))
        ring = Image.new("RGB", (size + 8, size + 8), CREAM)
        canvas.paste(ring, (x - 4, top - 4), rounded_mask(ring.size, (size + 8) // 2))
        canvas.paste(disc, (x, top), rounded_mask((size, size), size // 2))
        d.text((x + size / 2, top + size + 56), name, font=fonts["label"], fill=CREAM, anchor="ms")


def main(font_dir):
    roboto = os.path.join(font_dir, "Roboto-Regular.ttf")
    fonts = {
        "title": ImageFont.truetype(os.path.join(font_dir, "NotoSerif-Bold.ttf"), 104),
        "line": ImageFont.truetype(roboto, 50),
        "label": ImageFont.truetype(roboto, 36),
    }

    screen_w = 900
    for out, raw, title, line in SHOTS:
        img = background()
        caption(img, fonts, title, line)
        place(img, os.path.join(RAW, raw), screen_w, (W - screen_w - 2 * round(screen_w * 0.024)) // 2, 450)
        img.save(os.path.join(OUT, out), optimize=True)
        print(out)

    # Themes: Rose light and Ink dark behind, Sage dark in front, and the six palettes' swatches.
    img = background()
    caption(img, fonts, *THEMES[1:])
    side, front = 620, 760
    side_h = round(side * 2340 / 1080) + 2 * round(side * 0.024)
    front_h = round(front * 2340 / 1080) + 2 * round(front * 0.024)
    front_top = 430
    side_top = front_top + (front_h - side_h) // 2
    place(img, os.path.join(RAW, "08b-theme-rose-light.png"), side, 70, side_top)
    place(img, os.path.join(RAW, "08c-theme-ink-dark-home.png"), side, W - 70 - side - 2 * round(side * 0.024), side_top)
    place(img, os.path.join(RAW, "08a-theme-sage-dark.png"), front, (W - front - 2 * round(front * 0.024)) // 2, front_top)
    swatches(img, fonts, front_top + front_h + 70)
    img.save(os.path.join(OUT, THEMES[0]), optimize=True)
    print(THEMES[0])


if __name__ == "__main__":
    main(sys.argv[1])
