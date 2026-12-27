"""Cuts each connected piece of a transparent sheet into its own PNG."""
import sys
from collections import deque
from PIL import Image, ImageDraw, ImageFilter, features

def pieces(source, min_area=9000):
    im = source if isinstance(source, Image.Image) else Image.open(source).convert('RGBA')
    mask = im.getchannel('A').point(lambda v: 255 if v > 40 else 0).filter(ImageFilter.MaxFilter(5))
    w, h = mask.size
    px = bytearray(mask.tobytes())
    for start in range(w * h):
        if not px[start]:
            continue
        px[start] = 0
        q, found = deque([start]), []
        while q:
            i = q.popleft(); found.append(i)
            x = i % w
            for j in (i - w, i + w, i - 1 if x else -1, i + 1 if x < w - 1 else -1):
                if 0 <= j < w * h and px[j]:
                    px[j] = 0; q.append(j)
        xs = [i % w for i in found]; ys = [i // w for i in found]
        box = (min(xs), min(ys), max(xs) + 1, max(ys) + 1)
        if (box[2] - box[0]) * (box[3] - box[1]) < min_area:
            continue
        own = bytearray(w * h)
        for i in found:
            own[i] = 255
        piece = Image.composite(im, Image.new('RGBA', im.size), Image.frombytes('L', im.size, bytes(own)))
        yield box, piece.crop(box)

if __name__ == '__main__':
    out = sys.argv[1]
    print('raqm', features.check('raqm'))
    for name in ('sheet_4', 'sheet_6'):
        found = sorted(pieces(f'design/{name}.webp'), key=lambda p: (p[0][1] // 150, p[0][0]))
        cell = 180
        board = Image.new('RGB', (cell * 10, cell * ((len(found) + 9) // 10)), (120, 160, 120))
        d = ImageDraw.Draw(board)
        for n, (box, piece) in enumerate(found):
            piece.save(f'{out}/{name}_{n:02}.png')
            t = piece.copy(); t.thumbnail((cell, cell))
            at = (n % 10 * cell, n // 10 * cell)
            board.paste(t, at, t)
            d.text(at, f'{n} {piece.width}x{piece.height}', fill='white')
        board.save(f'{out}/{name}_board.png')
        print(name, len(found))
