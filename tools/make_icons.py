#!/usr/bin/env python3 -I
"""Draw the launcher icon and the TV banner: leather-bound books on a walnut shelf above a small trefoil knot, on St Patrick's blue.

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
GOLD = (226, 178, 70); CREAM = (244, 239, 224); WALNUT = (91, 58, 30)
# leather: oxblood, chestnut, tan, forest green; the spine bands are gilt
LEATHER = [(124, 43, 48), (138, 90, 46), (185, 138, 82), (47, 94, 72)]
BOOKS = [(330, 560, 150), (505, 440, 120), (650, 620, 170), (845, 500, 130), (1000, 380, 160), (1185, 560, 120), (1330, 470, 150), (1505, 590, 125)]
FONT = "/usr/share/fonts/google-noto/NotoSans-Bold.ttf"        # everything but the name
NAME_FONT = "/usr/share/fonts/google-noto/NotoSerif-Bold.ttf"   # the name only


def lighten(c, f): return tuple(min(255, int(v + (255 - v) * f)) for v in c)
def darken(c, f): return tuple(int(v * (1 - f)) for v in c)


def line(d, pts, colour, width):
    d.line(pts, fill=colour, width=int(width), joint="curve")
    r = width / 2
    for x, y in (pts[0], pts[-1]): d.ellipse((x - r, y - r, x + r, y + r), fill=colour)


def knot_band(d, x0, x1, cy, R, w):
    """Two thin gold lines with a small cream trefoil knot between them, under the shelf."""
    mid = (x0 + x1) / 2; gap = R * 2.0
    for xa, xb in ((x0 + 20, mid - gap), (mid + gap, x1 - 20)):
        line(d, [(xa, cy), (xb, cy)], INK, w * .8 * 1.55); line(d, [(xa, cy), (xb, cy)], GOLD, w * .8)
    pts = [(mid + R * 1.15 * (math.sin(t) + 2 * math.sin(2 * t)) / 3, cy - R * 1.15 * (math.cos(t) - 2 * math.cos(2 * t)) / 3)
           for t in (i * 2 * math.pi / 200 for i in range(201))]
    line(d, pts, INK, w * 1.55); line(d, pts, CREAM, w)


def logo(width):
    """Leather-bound books on a walnut shelf above a small trefoil knot between two gold lines, on a transparent canvas `width` wide (aspect 1660:800)."""
    S = 4; W = int(width * S); k = W / 1660
    im = Image.new("RGBA", (W, int(800 * k)), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    def at(x, y): return ((x + 100 - 250) * k, (y - 370) * k)
    base = 1010
    for i, (x, top, w) in enumerate(BOOKS):
        c = LEATHER[i % 4]; x0, y0 = at(x, top); x1, y1 = at(x + w, base)
        d.rounded_rectangle((x0 - 4 * k, y0 - 4 * k, x1 + 4 * k, y1 + 4 * k), 20 * k, fill=INK)
        d.rounded_rectangle((x0, y0, x1, y1), 16 * k, fill=c)
        sx0, _ = at(x + w * .08, 0); sx1, _ = at(x + w * .26, 0)          # a soft sheen down the left side
        d.rounded_rectangle((sx0, y0 + 12 * k, sx1, y1 - 12 * k), 10 * k, fill=lighten(c, .12))
        gx0, _ = at(x + w * .12, 0); gx1, _ = at(x + w * .88, 0)
        for dy in (46, 72): d.rectangle((gx0, at(0, top + dy)[1], gx1, at(0, top + dy + 11)[1]), fill=GOLD)   # gilt bands
        for dy in (118, 92): d.rectangle((gx0, at(0, base - dy)[1], gx1, at(0, base - dy + 11)[1]), fill=GOLD)
        fx0, fy0 = at(x + w * .14, top + 100); fx1, fy1 = at(x + w * .86, base - 140)                          # a panel pressed into the leather
        d.rounded_rectangle((fx0, fy0, fx1, fy1), 6 * k, outline=darken(c, .38), width=int(5 * k))
    sy = (base - 370) * k
    d.rounded_rectangle((0, sy - 3 * k, 1660 * k, sy + 39 * k), 21 * k, fill=INK)
    d.rounded_rectangle((3 * k, sy, 1657 * k, sy + 36 * k), 18 * k, fill=WALNUT)
    d.rectangle((26 * k, sy + 6 * k, 1634 * k, sy + 11 * k), fill=lighten(WALNUT, .18))
    knot_band(d, 20 * k, 1640 * k, (base + 110 - 370) * k, 36 * k, 10 * k)
    return im.resize((int(width), int(width * 800 / 1660)), Image.LANCZOS)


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
