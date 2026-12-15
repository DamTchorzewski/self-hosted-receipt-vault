"""Renders made-up receipts, invoices and warranty cards from the extraction test set into images for the demo
instance behind the README screenshots (scripts/demo-seed.mjs). Shops and products are invented; tax numbers are
replaced by zeros, so nothing points at a real business.

    python scripts/demo-receipts.py            (needs Pillow; writes build/demo/*.png)
"""

import re
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

SOURCE = Path("backend/src/test/resources/extraction")
OUT = Path("build/demo")
# (test file, output name, paper width in characters)
DOCUMENTS = [
    ("03-pl-invoice-laptop", "faktura-laptop", 66),
    ("06-pl-warranty-card-mower", "karta-gwarancyjna-kosiarka", 46),
    ("11-en-receipt-headphones-eur", "receipt-headphones", 42),
    ("15-en-warranty-espresso", "warranty-espresso-machine", 46),
    ("16-pl-invoice-car-service", "faktura-serwis-auta", 58),
]
FONTS = [
    "C:/Windows/Fonts/consola.ttf",
    "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf",
    "/System/Library/Fonts/Menlo.ttc",
]
# Names in the test set that could belong to a real business or person, swapped for invented ones.
NAMES = {
    "ELEKTRO-MAX Sp. z o.o.": "KOLIBER KOMPUTERY",
    "AUTO SERWIS TŁOK Marek Wójcik": "AUTO SERWIS TŁOK",
    "Ogrody Zielona Łąka sp. z o.o.": "Ogrody Modraszek",
    "Jan Kowalski": "Ada Nowak",
}
TAX_ID = re.compile(r"(NIP:?\s*|VAT\s+)([A-Z]{2})?[0-9][0-9 -]{8,13}[0-9]")


def font(size: int) -> ImageFont.FreeTypeFont:
    for path in FONTS:
        if Path(path).exists():
            return ImageFont.truetype(path, size)
    sys.exit("No monospace font found; add one to FONTS.")


def text_of(name: str) -> list[str]:
    raw = (SOURCE / f"{name}.txt").read_text(encoding="utf-8").split("=== expected")[0]
    for real, invented in NAMES.items():
        raw = raw.replace(real, invented)
    made_up = TAX_ID.sub(lambda m: m.group(1) + (m.group(2) or "") + ("0000000000" if m.group(2) else "000-000-00-00"), raw)
    return made_up.rstrip().splitlines()


def render(lines: list[str], width_chars: int) -> Image.Image:
    face = font(30)
    char = face.getbbox("M")[2]
    line_height = 42
    margin = 48
    width = margin * 2 + char * width_chars
    height = margin * 2 + line_height * len(lines)
    paper = Image.new("RGB", (width, height), (250, 248, 242))
    draw = ImageDraw.Draw(paper)
    for i, line in enumerate(lines):
        draw.text((margin, margin + i * line_height), line, font=face, fill=(34, 30, 26))
    return paper


def photo(receipt: Image.Image) -> Image.Image:
    """The receipt as a phone would see it: on a dark desk, turned a little and seen at a slant."""
    width, height = 1200, 1600
    desk = Image.linear_gradient("L").resize((width, height)).point(lambda v: 38 + v // 10)
    desk = Image.merge("RGB", (desk.point(lambda v: v + 6), desk.point(lambda v: v + 2), desk))
    paper = receipt.resize((receipt.width * 1000 // receipt.width, receipt.height * 1000 // receipt.width))
    corners = [(150, 260), (1040, 190), (1090, 1300), (120, 1380)]  # where the paper's corners land
    coefficients = perspective(corners, paper.size)
    warped = paper.transform((width, height), Image.Transform.PERSPECTIVE, coefficients, Image.Resampling.BICUBIC)
    mask = Image.new("L", paper.size, 255).transform(
        (width, height), Image.Transform.PERSPECTIVE, coefficients, Image.Resampling.BICUBIC
    )
    desk.paste(warped, (0, 0), mask)
    return desk


def perspective(corners: list[tuple[int, int]], size: tuple[int, int]) -> list[float]:
    """Coefficients mapping the output plane back onto the paper (PIL's PERSPECTIVE transform)."""
    import numpy

    w, h = size
    source = [(0, 0), (w, 0), (w, h), (0, h)]
    rows = []
    for (x, y), (u, v) in zip(corners, source):
        rows.append([x, y, 1, 0, 0, 0, -u * x, -u * y])
        rows.append([0, 0, 0, x, y, 1, -v * x, -v * y])
    targets = [c for point in source for c in point]
    return list(numpy.linalg.solve(numpy.array(rows, dtype=float), numpy.array(targets, dtype=float)))


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    for source, name, width in DOCUMENTS:
        out = OUT / f"{name}.png"
        render(text_of(source), width).save(out, optimize=True)
        print(out)
    shot = OUT / "photo-receipt.jpg"
    photo(Image.open("backend/src/integrationTest/resources/fixtures/receipt-pl.png").convert("RGB")).save(
        shot, quality=88
    )
    print(shot)


if __name__ == "__main__":
    main()
