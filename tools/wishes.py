"""Cuts the My Wishes page art. Run from the repository root."""
from PIL import Image

OUT = "app/src/main/res/drawable-nodpi"
sheet = Image.open("design/sheet_6.webp").convert("RGBA")

# Boxes on sheet_6 (1500x1000).
BOXES = {
    "panda_star": (272, 18, 548, 402),
    "mood_love": (163, 418, 314, 547),
    "mood_celebrate": (333, 560, 478, 728),
    "mood_cool": (1303, 12, 1482, 232),
    "mood_sleepy": (788, 404, 956, 548),
    "mood_hug": (1372, 590, 1496, 728),
    "mood_winner": (940, 560, 1068, 728),
}

def largest_piece(image):
    """Drops slivers of the neighbouring poses that fall inside the box."""
    alpha, (w, h) = image.getchannel("A").load(), image.size
    left = {(x, y) for x in range(w) for y in range(h) if alpha[x, y] > 24}
    pieces = []
    while left:
        stack, piece = [left.pop()], []
        while stack:
            x, y = stack.pop()
            piece.append((x, y))
            for near in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                if near in left:
                    left.remove(near)
                    stack.append(near)
        pieces.append(piece)
    mask = Image.new("L", image.size)
    for point in max(pieces, key=len):
        mask.putpixel(point, 255)
    clean = Image.new("RGBA", image.size)
    clean.paste(image, mask=mask)
    return clean

def save(image, name):
    image = image.crop(image.getchannel("A").point(lambda a: 255 if a > 24 else 0).getbbox())
    image.save(f"{OUT}/{name}.webp", quality=92)

for name, box in BOXES.items():
    piece = sheet.crop(box)
    save(largest_piece(piece) if name == "panda_star" else piece, name)
mascot = Image.open("design/mascot_wishes.webp").convert("RGBA")
mascot.thumbnail((720, 720), Image.LANCZOS)
save(mascot, "panda_wishes")
