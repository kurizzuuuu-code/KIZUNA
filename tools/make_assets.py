#!/usr/bin/env python3
"""Generate Kizuna demo assets and launcher icons from kurizu's portfolio art."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageOps, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
PORTFOLIO = ROOT.parent / "portfolio"
ART = PORTFOLIO / "assets" / "arts"
ASSETS = ROOT / "app" / "src" / "main" / "assets" / "demo"
RES = ROOT / "app" / "src" / "main" / "res"
FONTS = RES / "font"

INK = (47, 10, 68)
PLUM = (59, 17, 87)
GRAPE = (106, 47, 160)
VIOLET = (139, 79, 208)
ORCHID = (181, 122, 232)
LILAC = (220, 196, 247)
MIST = (243, 232, 255)
PAPER = (255, 248, 255)
PINK = (255, 142, 203)
PINK_HOT = (255, 79, 160)
LIME = (200, 255, 100)
CYAN = (126, 232, 255)
YELLOW = (255, 216, 77)


def font(name, size):
    return ImageFont.truetype(str(FONTS / name), size)


def open_art(name):
    img = Image.open(ART / "digital" / name).convert("RGBA")
    bg = Image.new("RGBA", img.size, INK + (255,))
    return Image.alpha_composite(bg, img).convert("RGB")


def open_trad(name):
    img = Image.open(ART / "traditional" / name).convert("RGBA")
    bg = Image.new("RGBA", img.size, (248, 240, 232, 255))
    return Image.alpha_composite(bg, img).convert("RGB")


def save_page(img, dest, max_w=1080, max_h=2200, quality=86):
    img = ImageOps.exif_transpose(img)
    scale = min(max_w / img.width, max_h / img.height, 1.0)
    if scale < 1.0:
        img = img.resize((round(img.width * scale), round(img.height * scale)), Image.LANCZOS)
    dest.parent.mkdir(parents=True, exist_ok=True)
    img.save(dest, "JPEG", quality=quality, optimize=True, progressive=True)
    print(f"  page {dest.relative_to(ASSETS)} {img.width}x{img.height}")


def cover(img, dest, title, subtitle="a kizuna original", label="KIZUNA ORIGINALS"):
    w, h = 600, 900
    img = ImageOps.fit(img, (w, h), method=Image.LANCZOS, centering=(0.5, 0.32)).convert("RGBA")
    # Purple wash
    wash = Image.new("RGBA", (w, h), (47, 10, 68, 0))
    wd = ImageDraw.Draw(wash)
    for y in range(h):
        if y < 300:
            a = int(20 + (y / 300) * 30)
        else:
            a = int(50 + ((y - 300) / (h - 300)) * 195)
        wd.line([(0, y), (w, y)], fill=(47, 10, 68, a))
    img = Image.alpha_composite(img, wash)

    d = ImageDraw.Draw(img)
    # Label sticker
    lf = font("silkscreen_regular.ttf", 15)
    lbox = d.textbbox((0, 0), label, font=lf)
    lw, lh = lbox[2] - lbox[0], lbox[3] - lbox[1]
    d.rounded_rectangle([28, 30, 28 + lw + 26, 30 + lh + 20], radius=7, fill=PINK, outline=INK, width=3)
    d.text((41, 38), label, font=lf, fill=INK)

    # Heart sticker top right
    draw_pixel_heart(d, 545, 62, 10, PINK, INK, 3, highlight=PAPER)

    # Title
    tf = font("chango.ttf", 58)
    lines = wrap_text(d, title.upper(), tf, 520)
    total_h = sum(d.textbbox((0, 0), line, font=tf)[3] for line in lines) + (len(lines) - 1) * 12
    y = h - 190 - total_h
    for line in lines:
        d.text((36, y), line, font=tf, fill=PAPER, stroke_width=4, stroke_fill=INK)
        y += d.textbbox((0, 0), line, font=tf)[3] + 12

    # Subtitle
    sf = font("gaegu_regular.ttf", 30)
    d.text((38, h - 128), subtitle, font=sf, fill=LILAC, stroke_width=2, stroke_fill=INK)

    # Accent bar + page count
    d.rounded_rectangle([38, h - 70, 180, h - 58], radius=6, fill=PINK_HOT, outline=INK, width=2)
    d.text((38, h - 52), "KURIZU.EXE  /  KIZUNA", font=font("silkscreen_regular.ttf", 12), fill=ORCHID)

    dest.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(dest, "JPEG", quality=90, optimize=True, progressive=True)
    print(f"  cover {dest.relative_to(ASSETS)}")


def wrap_text(draw, text, fnt, max_w):
    words = text.split()
    lines, line = [], ""
    for word in words:
        test = (line + " " + word).strip()
        if draw.textlength(test, font=fnt) <= max_w or not line:
            line = test
        else:
            lines.append(line)
            line = word
    if line:
        lines.append(line)
    return lines


def draw_pixel_heart(d, cx, cy, cell, fill, outline, outline_w=4, highlight=None):
    pattern = [
        "..##...##..",
        ".####.####.",
        "###########",
        "###########",
        ".#########.",
        "..#######..",
        "...#####...",
        "....###....",
        ".....#.....",
    ]
    cells = [(x, y) for y, row in enumerate(pattern) for x, ch in enumerate(row) if ch == "#"]
    ox = cx - (len(pattern[0]) * cell) // 2
    oy = cy - (len(pattern) * cell) // 2
    for x, y in cells:
        d.rectangle([ox + x * cell - outline_w, oy + y * cell - outline_w,
                     ox + (x + 1) * cell + outline_w, oy + (y + 1) * cell + outline_w], fill=outline)
    for x, y in cells:
        d.rectangle([ox + x * cell, oy + y * cell, ox + (x + 1) * cell, oy + (y + 1) * cell], fill=fill)
    if highlight:
        for x, y in [(2, 1), (3, 1), (1, 2), (2, 2), (7, 1), (8, 1), (8, 2)]:
            if 0 <= x < len(pattern[0]) and 0 <= y < len(pattern) and pattern[y][x] == "#":
                d.rectangle([ox + x * cell, oy + y * cell, ox + (x + 1) * cell, oy + (y + 1) * cell],
                            fill=highlight)


def draw_sparkle(d, x, y, size, color, outline):
    arm = max(2, size // 4)
    for dx, dy in [(0, 0)]:
        d.rectangle([x - arm - 3, y - size // 2 - 3, x + arm + 3, y + size // 2 + 3], fill=outline)
        d.rectangle([x - size // 2 - 3, y - arm - 3, x + size // 2 + 3, y + arm + 3], fill=outline)
        d.rectangle([x - arm, y - size // 2, x + arm, y + size // 2], fill=color)
        d.rectangle([x - size // 2, y - arm, x + size // 2, y + arm], fill=color)


def make_icon():
    size = 1024
    img = Image.new("RGBA", (size, size), INK + (255,))
    d = ImageDraw.Draw(img)
    # Vertical purple gradient
    for y in range(size):
        t = y / (size - 1)
        r = round(GRAPE[0] + (INK[0] - GRAPE[0]) * t)
        g = round(GRAPE[1] + (INK[1] - GRAPE[1]) * t)
        b = round(GRAPE[2] + (INK[2] - GRAPE[2]) * t)
        d.line([(0, y), (size, y)], fill=(r, g, b, 255))
    # Soft orbs
    glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([size * 0.55, -size * 0.25, size * 1.35, size * 0.55], fill=PINK + (36,))
    gd.ellipse([-size * 0.3, size * 0.55, size * 0.55, size * 1.4], fill=CYAN + (26,))
    glow = glow.filter(ImageFilter.GaussianBlur(90))
    img = Image.alpha_composite(img, glow)
    d = ImageDraw.Draw(img)
    # Grid
    for i in range(0, size, 64):
        d.line([(i, 0), (i, size)], fill=ORCHID + (22,), width=2)
        d.line([(0, i), (size, i)], fill=ORCHID + (22,), width=2)
    # Pixel heart
    draw_pixel_heart(d, 512, 500, 52, PINK, INK, 14, highlight=(255, 210, 235))
    # Sparkles
    draw_sparkle(d, 790, 300, 66, LIME, INK)
    draw_sparkle(d, 225, 740, 52, CYAN, INK)
    draw_sparkle(d, 795, 760, 34, YELLOW, INK)
    # Tiny stars
    for x, y in [(210, 250), (815, 545), (160, 530)]:
        d.rectangle([x - 9, y - 3, x + 9, y + 3], fill=PAPER + (200,))
        d.rectangle([x - 3, y - 9, x + 3, y + 9], fill=PAPER + (200,))

    img.convert("RGB").save(ROOT / "kizuna-icon.png", "PNG")
    for folder, px in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]:
        out = RES / f"mipmap-{folder}"
        out.mkdir(parents=True, exist_ok=True)
        small = img.convert("RGB").resize((px, px), Image.LANCZOS)
        small.save(out / "ic_launcher.png", "PNG")
        small.save(out / "ic_launcher_round.png", "PNG")
    print("  icon + mipmaps")


def main():
    print("Kizuna asset factory")
    wisteria = [
        ("wisteria-night-full.webp", "wisteria/01.jpg"),
        ("shadow-steps-full.webp", "wisteria/02.jpg"),
        ("half-lidded-full.webp", "wisteria/03.jpg"),
        ("close-up-violet-full.webp", "wisteria/04.jpg"),
        ("smug-mode-full.webp", "wisteria/05.jpg"),
        ("dance-loop-full.webp", "wisteria/06.jpg"),
        ("pink-dance-loop-full.webp", "wisteria/07.jpg"),
        ("running-through-fire-full.webp", "wisteria/08.jpg"),
    ]
    for src, dest in wisteria:
        save_page(open_art(src), ASSETS / dest)
    cover(open_art("wisteria-night-full.webp"), ASSETS / "wisteria/cover.jpg",
          "Wisteria Night", "moonlight, mischief & one very tired cat")

    lab = [
        ("two-at-the-keyboard-full.webp", "lab/01.jpg"),
        ("keyboard-chaos-full.webp", "lab/02.jpg"),
        ("summer-fit-full.webp", "lab/03.jpg"),
        ("the-whole-gang-full.webp", "lab/04.jpg"),
        ("stretch-break-full.webp", "lab/05.jpg"),
        ("cat-hoodie-full.webp", "lab/06.jpg"),
    ]
    for src, dest in lab:
        save_page(open_art(src), ASSETS / dest)
    cover(open_art("two-at-the-keyboard-full.webp"), ASSETS / "lab/cover.jpg",
          "3AM Lab", "coffee, chaos & questionable commits")

    sketch = [
        ("sketchbook-page-full.webp", "sketchbook/01.jpg"),
        ("sketchbook-nezuko-full.webp", "sketchbook/02.jpg"),
        ("nezuko-study-full.webp", "sketchbook/03.jpg"),
        ("nezuko-in-ink-full.webp", "sketchbook/04.jpg"),
        ("nezuko-ready-full.webp", "sketchbook/05.jpg"),
        ("the-hug-full.webp", "sketchbook/06.jpg"),
    ]
    for src, dest in sketch:
        save_page(open_trad(src), ASSETS / dest, max_w=1200, max_h=2000, quality=88)
    cover(open_trad("sketchbook-nezuko-full.webp"), ASSETS / "sketchbook/cover.jpg",
          "Ink & Paper", "a sketchbook from the kizuna vault", "KIZUNA SKETCHBOOK")

    # About art
    about = ASSETS / "about"
    about.mkdir(parents=True, exist_ok=True)
    mascot = Image.open(PORTFOLIO / "assets" / "sprites" / "mascot.webp").convert("RGBA")
    mascot.thumbnail((640, 640), Image.LANCZOS)
    mascot.save(about / "mascot.png", "PNG", optimize=True)
    avatar = Image.open(PORTFOLIO / "assets" / "sprites" / "avatar.webp").convert("RGBA")
    avatar.thumbnail((360, 360), Image.LANCZOS)
    avatar.save(about / "avatar.png", "PNG", optimize=True)
    print("  about art")

    make_icon()
    print("done")


if __name__ == "__main__":
    main()
