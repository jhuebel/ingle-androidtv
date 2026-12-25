#!/usr/bin/env python3 -I
"""Draw the launcher icon and the TV banner: the shelf of books on a woven knot, in St Patrick's blue and gold.

  python3 -I tools/make_icons.py        writes app/src/main/res/mipmap-xxhdpi/ic_launcher.png (144x144)
                                        and app/src/main/res/drawable/banner.png (320x180)

Needs Pillow. The same drawing is in app/src/main/kotlin/.../ui/Brand.kt (ShelfLogo); keep them in step.
"""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
NIGHT = (10, 18, 41); GLOW = (32, 62, 112); INK = (6, 12, 30)
GOLD = (226, 178, 70); CREAM = (244, 239, 224); TEAL = (92, 168, 160); BRICK = (200, 90, 74); WOOD = (180, 140, 60)
COLOURS = [GOLD, CREAM, TEAL, BRICK]
BOOKS = [(330, 560, 150), (505, 440, 120), (650, 620, 170), (845, 500, 130), (1000, 380, 160), (1185, 560, 120), (1330, 470, 150), (1505, 590, 125)]
FONT = "/usr/share/fonts/google-noto/NotoSans-Bold.ttf"        # everything but the name
NAME_FONT = "/usr/share/fonts/google-noto/NotoSerif-Bold.ttf"   # the name only


def line(d, pts, colour, width):
    d.line(pts, fill=colour, width=int(width), joint="curve")
    r = width / 2
    for x, y in (pts[0], pts[-1]): d.ellipse((x - r, y - r, x + r, y + r), fill=colour)


def plait(d, x0, x1, cy, amp, period, width):
    def strand(sign, a=x0, b=x1):
        n = int(a); pts = []
        while n <= b:
            pts.append((n, cy + sign * amp * math.sin(2 * math.pi * (n - x0) / period))); n += 2
        return pts
    for pts, c in ((strand(-1), CREAM), (strand(1), GOLD)):
        line(d, pts, INK, width * 1.5); line(d, pts, c, width)
    k = 0; x = x0 + period / 2
    while x < x1 - 4:
        if k % 2 == 0:
            seg = strand(-1, x - width * .9, x + width * .9)
            line(d, seg, INK, width * 1.5); line(d, seg, CREAM, width)
        k += 1; x += period / 2


def logo(size_w):
    """The books and the woven shelf, on a transparent square-ish canvas size_w wide."""
    S = 4; W = int(size_w * S); k = W / 1660
    im = Image.new("RGBA", (W, int(800 * k)), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    def at(x, y): return ((x + 100 - 250) * k, (y - 370) * k)
    base = 1010
    for i, (x, top, w) in enumerate(BOOKS):
        x0, y0 = at(x, top); x1, y1 = at(x + w, base)
        d.rounded_rectangle((x0 - 4 * k, y0 - 4 * k, x1 + 4 * k, y1 + 4 * k), 20 * k, fill=INK)
        d.rounded_rectangle((x0, y0, x1, y1), 16 * k, fill=COLOURS[i % 4])
        sx0, sy0 = at(x + w * .18, top + 70); sx1, sy1 = at(x + w * .82, top + 100)
        d.rounded_rectangle((sx0, sy0, sx1, sy1), 12 * k, fill=INK)
        cx, cy = at(x + w / 2, base - 66); r = 14 * k
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=COLOURS[(i + 1) % 4])
    sy = (base - 370) * k
    d.rounded_rectangle((0, sy - 3 * k, 1660 * k, sy + 39 * k), 21 * k, fill=INK)
    d.rounded_rectangle((3 * k, sy, 1657 * k, sy + 36 * k), 18 * k, fill=WOOD)
    plait(d, 20 * k, 1640 * k, (base + 110 - 370) * k, 30 * k, 120 * k, 20 * k)
    return im


def background(w, h):
    im = Image.new("RGB", (w, h), NIGHT)
    glow = Image.new("L", (w, h), 0)
    ImageDraw.Draw(glow).ellipse((w * .15, h * .1, w * .85, h * .9), fill=110)
    glow = glow.filter(ImageFilter.GaussianBlur(w / 8))
    return Image.composite(Image.new("RGB", (w, h), GLOW), im, glow)


def paste_logo(bg, width, cx, top):
    lg = logo(width).resize((int(width), int(width * 800 / 1660)), Image.LANCZOS)
    bg.paste(lg, (int(cx - lg.width / 2), int(top)), lg)


def main():
    # launcher icon: just the books, on a rounded-looking square
    S = 4; w = 144 * S
    icon = background(w, w); paste_logo(icon, w * 0.84, w / 2, w * 0.26)
    icon.resize((144, 144), Image.LANCZOS).save(RES / "mipmap-xxhdpi/ic_launcher.png")
    # TV banner: books on the left and the name on the right, as Android TV requires the app name on it
    W, H = 320 * S, 180 * S
    ban = background(W, H); paste_logo(ban, W * 0.46, W * 0.28, H * 0.26)
    d = ImageDraw.Draw(ban)
    f1 = ImageFont.truetype(NAME_FONT, int(H * 0.30)); f2 = ImageFont.truetype(FONT, int(H * 0.082))
    d.text((W * 0.53, H * 0.27), "Seilf", font=f1, fill=CREAM)
    d.text((W * 0.535, H * 0.62), "Audiobook Player", font=f2, fill=GOLD)
    ban.resize((320, 180), Image.LANCZOS).save(RES / "drawable/banner.png")


main()
