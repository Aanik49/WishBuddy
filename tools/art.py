"""Cuts the Gemini sheets (design/gemini_*.jpeg, flat colour background) into app drawables.

Run from the project root: python -I tools/art.py
"""
import pathlib
from collections import deque

from PIL import Image, ImageChops, ImageFilter

OUT = pathlib.Path('app/src/main/res/drawable-nodpi')

ICONS = [
    'icon_smiley', 'icon_poster', 'icon_gif', 'icon_video', 'icon_birthday',
    'icon_love', 'icon_funny', 'icon_motivation', 'icon_morning', 'icon_night',
    'icon_flowers', 'icon_trophy', 'icon_mosque', 'icon_lantern', 'icon_rings',
    'icon_gift', 'icon_friendship', 'icon_sorry', 'icon_getwell', 'panda_head',
]
PANDAS = ['panda_gift', 'panda_banner', 'panda_painter', 'panda_gallery']


def key_out(image, tolerance=110):
    """Makes the flat background transparent, flooding from the edges so similar inner colours survive."""
    rgb = image.convert('RGB')
    w, h = rgb.size
    px = rgb.load()
    key = px[2, 2]

    def near(x, y):
        return sum(abs(a - b) for a, b in zip(px[x, y], key)) < tolerance

    alpha = bytearray([255]) * (w * h)
    queue = deque((x, y) for x in range(w) for y in (0, h - 1))
    queue.extend((x, y) for y in range(h) for x in (0, w - 1))
    # Gaps enclosed by the art are cleared too when they are almost exactly the background colour.
    queue.extend((x, y) for x in range(0, w, 4) for y in range(0, h, 4)
                 if sum(abs(a - b) for a, b in zip(px[x, y], key)) < tolerance // 3)
    while queue:
        x, y = queue.popleft()
        if 0 <= x < w and 0 <= y < h and alpha[y * w + x] and near(x, y):
            alpha[y * w + x] = 0
            queue.extend(((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)))

    mask = Image.frombytes('L', (w, h), bytes(alpha))
    mask = mask.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.7))
    # Take the background tint out of the soft rim.
    r, g, b = rgb.split()
    rim = ImageChops.subtract(mask.filter(ImageFilter.MaxFilter(7)), mask.filter(ImageFilter.MinFilter(7)))
    if key[1] > max(key[0], key[2]):
        g = Image.composite(ImageChops.darker(g, ImageChops.lighter(r, b)), g, rim)
    else:
        limit = ImageChops.lighter(g, ImageChops.darker(r, b).point(lambda v: v // 2))
        r = Image.composite(ImageChops.darker(r, ImageChops.lighter(limit, b)), r, rim)
    result = Image.merge('RGB', (r, g, b)).convert('RGBA')
    result.putalpha(mask)
    return result


def cut(sheet, names, columns, size):
    rows = len(names) // columns
    keyed = key_out(Image.open(sheet))
    w, h = keyed.width // columns, keyed.height // rows
    for i, name in enumerate(names):
        cell = keyed.crop((i % columns * w, i // columns * h, (i % columns + 1) * w, (i // columns + 1) * h))
        box = cell.getchannel('A').point(lambda v: 255 if v > 40 else 0).getbbox()
        assert box, f'{name}: empty cell'
        art = cell.crop(box)
        side = max(art.size)
        square = Image.new('RGBA', (side, side))
        square.paste(art, ((side - art.width) // 2, side - art.height))
        square.thumbnail((size, size), Image.LANCZOS)
        square.save(OUT / f'{name}.webp', quality=92)


if __name__ == '__main__':
    cut('design/gemini_icons.jpeg', ICONS, 5, 256)
    cut('design/gemini_pandas.jpeg', PANDAS, 2, 640)
    board = Image.new('RGB', (1200, 1000), (120, 130, 150))
    for i, name in enumerate(ICONS + PANDAS):
        art = Image.open(OUT / f'{name}.webp').convert('RGBA')
        art.thumbnail((200, 200))
        board.paste(art, (i % 6 * 200, i // 6 * 200), art)
    board.save('design/art_board.jpg')
    print('ok')
