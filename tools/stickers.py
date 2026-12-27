"""Builds the bundled sticker pack and catalog.json from the user's mascot sheets.

Text is laid out by Edge, which shapes Bangla correctly (PIL here cannot).
Run from the project root: python -I tools/stickers.py
"""
import json
import math
import pathlib
import shutil
import subprocess
import tempfile

from PIL import Image

from cut import pieces

ROOT = pathlib.Path.cwd()
OUT = ROOT / 'app/src/main/assets/stickers'
EDGE = r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'
SIZE, COLS = 512, 8

# (sheet, piece number in reading order, which half when two poses touch)
POSES = {
    'hooray': ('sheet_4', 1), 'heart': ('sheet_4', 2), 'laptop': ('sheet_4', 3), 'cool': ('sheet_4', 4),
    'board': ('sheet_4', 5), 'sleep': ('sheet_4', 6, 0), 'gift': ('sheet_4', 6, 1), 'party': ('sheet_4', 7),
    'rocket': ('sheet_4', 8), 'cape': ('sheet_4', 9), 'boba': ('sheet_4', 10),
    'thumbs': ('sheet_6', 0), 'star': ('sheet_6', 1), 'dance': ('sheet_6', 2), 'phone': ('sheet_6', 4),
    'music': ('sheet_6', 5), 'wink': ('sheet_6', 6), 'loveeyes': ('sheet_6', 7), 'laugh': ('sheet_6', 8),
    'wow': ('sheet_6', 9), 'nap': ('sheet_6', 11, 0), 'cry': ('sheet_6', 11, 1), 'confused': ('sheet_6', 12, 1),
    'hug': ('sheet_6', 13), 'thanks': ('sheet_6', 16), 'pray': ('sheet_6', 17), 'flowers': ('sheet_6', 18),
    'grad': ('sheet_6', 19), 'celebrate': ('sheet_6', 21),
}

# category: (text colour, second colour, decoration, search words)
CATEGORIES = {
    'birthday': ('#E8327A', '#7B3FF2', 'confetti', 'birthday জন্মদিন cake party'),
    'friendship': ('#F0556B', '#F59E0B', 'hearts', 'friendship friend বন্ধু বন্ধুত্ব'),
    'love': ('#E11D48', '#FF6F61', 'hearts', 'love ভালোবাসা প্রেম heart'),
    'good_morning': ('#F97316', '#F59E0B', 'sun', 'good morning শুভ সকাল sunrise'),
    'good_night': ('#1E2A78', '#4C5FD5', 'moon', 'good night শুভ রাত্রি ঘুম sleep'),
    'thank_you': ('#0F9D8A', '#F0556B', 'stars', 'thank you thanks ধন্যবাদ'),
    'congratulations': ('#7C3AED', '#F59E0B', 'confetti', 'congratulations congrats অভিনন্দন success'),
    'eid': ('#047857', '#C89B2C', 'geometric', 'eid mubarak ঈদ মোবারক'),
    'ramadan': ('#065F46', '#C89B2C', 'geometric', 'ramadan রমজান রোজা iftar'),
    'anniversary': ('#BE185D', '#C89B2C', 'hearts', 'anniversary বার্ষিকী'),
    'wedding': ('#9D174D', '#C89B2C', 'rings', 'wedding marriage বিয়ে শুভ বিবাহ'),
    'islamic': ('#065F46', '#B7862A', 'geometric', 'islamic ইসলামিক দোয়া dua'),
    'funny': ('#EA580C', '#EAB308', 'stars', 'funny fun মজা হাসি lol'),
    'motivation': ('#1D4ED8', '#65A30D', 'burst', 'motivation অনুপ্রেরণা success dream'),
    'sorry': ('#4F46E5', '#F0556B', 'drops', 'sorry দুঃখিত মাফ'),
    'get_well': ('#0D9488', '#3B82F6', 'plus', 'get well soon সুস্থতা health'),
}

# id, category, pose ('' = typography only), headline, second line, flags (t = popular, g = animated)
STICKERS = [
    ('bn_birthday_1', 'birthday', 'party', 'শুভ জন্মদিন', '', 'tg'),
    ('bn_birthday_2', 'birthday', 'gift', 'হ্যাপি বার্থডে', 'অনেক অনেক ভালোবাসা', ''),
    ('en_birthday_1', 'birthday', 'hooray', 'Happy Birthday!', '', 't'),
    ('en_birthday_2', 'birthday', 'gift', 'Many Happy Returns', '', ''),
    ('bn_friendship_1', 'friendship', 'thumbs', 'বন্ধু চিরকাল', '', 't'),
    ('en_friendship_1', 'friendship', 'boba', 'Besties Forever', '', ''),
    ('en_friendship_2', 'friendship', 'phone', 'Miss You, Buddy', '', ''),
    ('bn_friendship_2', 'friendship', 'wink', 'কেমন আছো বন্ধু?', '', ''),
    ('bn_love_1', 'love', 'heart', 'ভালোবাসি তোমায়', '', 't'),
    ('en_love_1', 'love', 'loveeyes', 'Love You!', '', 'tg'),
    ('en_love_2', 'love', 'hug', 'You Are My Heart', '', ''),
    ('bn_love_2', 'love', 'flowers', 'শুধু তোমার জন্য', '', ''),
    ('bn_morning_1', 'good_morning', 'boba', 'শুভ সকাল', '', 't'),
    ('en_morning_1', 'good_morning', 'thumbs', 'Good Morning', 'Have a lovely day', 't'),
    ('bn_morning_2', 'good_morning', 'dance', 'সুন্দর সকাল', 'দিনটি ভালো কাটুক', ''),
    ('bn_night_1', 'good_night', 'sleep', 'শুভ রাত্রি', '', 't'),
    ('en_night_1', 'good_night', 'nap', 'Good Night', 'Sweet dreams', ''),
    ('en_night_2', 'good_night', 'sleep', 'Sleep Tight', '', ''),
    ('bn_thanks_1', 'thank_you', 'pray', 'অনেক ধন্যবাদ', '', 't'),
    ('en_thanks_1', 'thank_you', 'thanks', 'So Kind of You', '', 't'),
    ('en_thanks_2', 'thank_you', '', 'Thank You', 'I truly appreciate it', ''),
    ('bn_congrats_1', 'congratulations', 'celebrate', 'অভিনন্দন!', '', 'tg'),
    ('en_congrats_1', 'congratulations', 'grad', 'Congratulations!', '', ''),
    ('en_congrats_2', 'congratulations', 'cape', 'You Did It!', '', ''),
    ('bn_congrats_2', 'congratulations', '', 'আন্তরিক অভিনন্দন', 'আপনার সাফল্য কামনায়', ''),
    ('bn_eid_1', 'eid', '', 'ঈদ মোবারক', 'খুশিতে ভরুক আপনার ঘর', 't'),
    ('en_eid_1', 'eid', '', 'Eid Mubarak', 'Peace and joy to you', 't'),
    ('bn_eid_2', 'eid', 'hooray', 'ঈদের শুভেচ্ছা', '', ''),
    ('bn_ramadan_1', 'ramadan', '', 'রমজান মোবারক', '', ''),
    ('en_ramadan_1', 'ramadan', '', 'Ramadan Kareem', 'A blessed month to you', ''),
    ('bn_anniversary_1', 'anniversary', 'flowers', 'শুভ বিবাহ বার্ষিকী', '', ''),
    ('en_anniversary_1', 'anniversary', 'heart', 'Happy Anniversary', '', ''),
    ('bn_wedding_1', 'wedding', '', 'শুভ বিবাহ', 'নতুন জীবনের শুভকামনা', ''),
    ('en_wedding_1', 'wedding', '', 'Happy Married Life', 'With warmest wishes', ''),
    ('bn_islamic_1', 'islamic', '', 'জুম্মা মোবারক', '', 't'),
    ('bn_islamic_2', 'islamic', '', 'আলহামদুলিল্লাহ', 'সব প্রশংসা আল্লাহর', ''),
    ('en_islamic_1', 'islamic', '', 'Jumma Mubarak', '', ''),
    ('bn_funny_1', 'funny', 'laugh', 'হাসতে হাসতে শেষ!', '', 'g'),
    ('en_funny_1', 'funny', 'cool', 'Too Cool!', '', 't'),
    ('en_funny_2', 'funny', 'wow', 'Wait, What?!', '', ''),
    ('bn_funny_2', 'funny', 'confused', 'কী বললা?', '', ''),
    ('bn_motivation_1', 'motivation', 'rocket', 'এগিয়ে যাও!', '', 't'),
    ('en_motivation_1', 'motivation', 'star', 'Dream Big', '', ''),
    ('en_motivation_2', 'motivation', 'laptop', 'Keep Going', 'You have got this', ''),
    ('bn_sorry_1', 'sorry', 'cry', 'আমি দুঃখিত', '', ''),
    ('en_sorry_1', 'sorry', 'cry', 'I Am Sorry', '', ''),
    ('bn_well_1', 'get_well', 'flowers', 'দ্রুত সুস্থ হও', '', ''),
    ('en_well_1', 'get_well', 'hug', 'Get Well Soon', '', ''),
    ('mixed_birthday', 'birthday', 'party', 'Happy জন্মদিন', '', ''),
    ('mixed_eid', 'eid', 'celebrate', 'Eid মোবারক', '', ''),
    ('art_love', 'love', 'heart', '', '', ''),
    ('art_dance', 'funny', 'dance', '', '', ''),
    ('art_music', 'friendship', 'music', '', '', ''),
    ('art_star', 'motivation', 'star', '', '', ''),
]


def load_poses(folder):
    cache = {}
    for name, (sheet, number, *half) in POSES.items():
        if sheet not in cache:
            found = list(pieces(ROOT / f'design/{sheet}.webp'))
            cache[sheet] = [p for _, p in sorted(found, key=lambda p: (p[0][1] // 150, p[0][0]))]
        image = cache[sheet][number]
        if half:
            # Two touching poses: cut at the emptiest column, then drop what belongs to the neighbour.
            alpha = image.getchannel('A')
            cut = min(range(image.width * 35 // 100, image.width * 65 // 100),
                      key=lambda x: sum(alpha.crop((x, 0, x + 1, image.height)).get_flattened_data()))
            side = image.crop((cut * half[0], 0, cut if half[0] == 0 else image.width, image.height))
            image = max((p for _, p in pieces(side, 400)), key=lambda p: p.width * p.height)
        if name == 'cry':  # the sleeper's "Z" leaks into this pose
            image.paste((0, 0, 0, 0), (0, 0, image.width * 13 // 100, image.height * 30 // 100))
        image.save(folder / f'{name}.png')


def decoration(kind, a, b):
    """Small vector ornaments around the edges; drawn here so no emoji or clip art is needed."""
    def path(d, x, y, s, fill, turn=0):
        return f'<path d="{d}" fill="{fill}" transform="translate({x} {y}) rotate({turn}) scale({s})"/>'
    star = 'M0,-20L5,-6L20,-6L8,3L12,18L0,9L-12,18L-8,3L-20,-6L-5,-6Z'
    heart = 'M0,16C-24,0 -18,-18 -7,-16C-2,-15 0,-10 0,-8C0,-10 2,-15 7,-16C18,-18 24,0 0,16Z'
    spots = [(48, 150, 1.0), (466, 170, 1.3), (34, 300, 0.8), (480, 330, 0.9), (70, 450, 1.1), (445, 455, 0.8)]
    shapes = {
        'hearts': heart, 'stars': star, 'burst': 'M-4,-22L10,-4L2,-3L6,22L-10,2L-2,1Z',
        'drops': 'M0,-20C10,-4 13,2 13,8A13,13 0 1 1 -13,8C-13,2 -10,-4 0,-20Z',
        'plus': 'M-6,-18H6V-6H18V6H6V18H-6V6H-18V-6H-6Z', 'sun': star, 'moon': star,
        'geometric': 'M0,-20L6,-14H14V-6L20,0L14,6V14H6L0,20L-6,14H-14V6L-20,0L-14,-6V-14H-6Z',
        'rings': 'M0,-18A18,18 0 1 1 -0.1,-18ZM0,-11A11,11 0 1 0 0.1,-11Z',
    }
    out = []
    if kind == 'confetti':
        for i in range(22):
            x = 24 + (i * 137) % 464
            y = 130 + (i * 89) % 340
            out.append(path('M-5,-11H5V11H-5Z', x, y, 1, [a, b, '#FFC93C', '#38BDF8'][i % 4], i * 47))
    else:
        out = [path(shapes[kind], x, y, s, [a, b][i % 2], (i * 25) % 50 - 25) for i, (x, y, s) in enumerate(spots)]
    if kind == 'sun':
        out.append('<circle cx="448" cy="150" r="34" fill="#FFC93C"/>')
    if kind == 'moon':
        out.append(path('M10,-30A32,32 0 1 0 30,14A25,25 0 0 1 10,-30Z', 448, 150, 1.2, '#FFC93C'))
    return ''.join(out)


def medallion(a, b):
    """Geometric eight-point medallion behind typography-only stickers."""
    squares = ''.join(
        f'<rect x="-165" y="-165" width="330" height="330" rx="28" fill="none" stroke="{b}" stroke-width="10" transform="rotate({r})"/>'
        for r in (0, 45))
    return f'<g transform="translate(256 256)"><circle r="196" fill="#FFF9EC"/>{squares}<circle r="150" fill="none" stroke="{a}" stroke-width="3" stroke-dasharray="2 12" stroke-linecap="round"/></g>'


def cell(index, sticker, poses):
    _, category, pose, head, sub, _ = sticker
    a, b, ornament, _ = CATEGORIES[category]
    style = f'left:{index % COLS * SIZE}px;top:{index // COLS * SIZE}px'
    art = decoration(ornament, a, b)
    body = ''
    if pose:
        top = (210 if sub else 165) if head else 40
        body += f'<img src="{(poses / f"{pose}.png").as_uri()}" style="top:{top}px;height:{500 - top}px">'
        if head:
            body += f'<div class="head" style="color:{a}">{head}</div>'
            if sub:
                body += f'<div class="sub" style="background:{b}">{sub}</div>'
    else:
        art = medallion(a, b) + art
        body += f'<div class="middle"><div class="title" style="color:{a}">{head}</div>'
        body += f'<div class="sub flow" style="background:{a}">{sub}</div></div>' if sub else '</div>'
    return f'<section style="{style}"><svg viewBox="0 0 512 512">{art}</svg>{body}</section>'


def render(poses, work):
    rows = math.ceil(len(STICKERS) / COLS)
    font = (ROOT / 'app/src/main/res/font/baloo_da_2.ttf').as_uri()
    html = f'''<!doctype html><meta charset="utf-8"><style>
@font-face{{font-family:B;src:url("{font}");font-weight:400 800}}
body{{margin:0;font-family:B;font-weight:800;text-align:center;background:transparent}}
section{{position:absolute;width:512px;height:512px;overflow:hidden}}
svg{{position:absolute;inset:0;width:512px;height:512px}}
img{{position:absolute;left:50%;transform:translateX(-50%);max-width:470px;object-fit:contain;
 filter:drop-shadow(4px 0 0 #fff) drop-shadow(-4px 0 0 #fff) drop-shadow(0 4px 0 #fff) drop-shadow(0 -4px 0 #fff) drop-shadow(0 6px 8px #0004)}}
.head,.title{{-webkit-text-stroke:14px #fff;paint-order:stroke fill;white-space:nowrap;line-height:1.25;filter:drop-shadow(0 5px 4px #0003)}}
.head{{position:absolute;top:14px;left:0;right:0;font-size:76px}}
.title{{font-size:74px}}
.sub{{position:absolute;top:126px;left:50%;transform:translateX(-50%);font-size:30px;color:#fff;border-radius:40px;padding:2px 22px;white-space:nowrap;border:4px solid #fff}}
.flow{{position:static;transform:none;display:inline-block;margin-top:14px}}
.middle{{position:absolute;left:0;right:0;top:50%;transform:translateY(-50%)}}
</style>
{''.join(cell(i, s, poses) for i, s in enumerate(STICKERS))}
<script>document.fonts.load('800 76px B','শুভ A').then(()=>document.querySelectorAll('.head,.title,.sub').forEach(e=>{{
 let s=parseFloat(getComputedStyle(e).fontSize);
 const r=document.createRange();r.selectNodeContents(e);
 const max=e.classList.contains('title')?400:470;
 while(r.getBoundingClientRect().width>max&&s>18){{e.style.fontSize=(s-=2)+'px'}}
}}))</script>'''
    page, shot = work / 'sheet.html', work / 'sheet.png'
    page.write_text(html, encoding='utf-8')
    subprocess.run([
        EDGE, '--headless=new', '--disable-gpu', '--hide-scrollbars', '--force-device-scale-factor=1',
        '--allow-file-access-from-files', f'--user-data-dir={work / "profile"}', '--virtual-time-budget=8000',
        '--default-background-color=00000000', f'--window-size={COLS * SIZE},{rows * SIZE}',
        f'--screenshot={shot}', page.as_uri(),
    ], check=True, capture_output=True, timeout=180)
    return Image.open(shot).convert('RGBA')


def animate(image, path):
    """Gentle bounce. GIF alpha is on/off only, so edges are thresholded."""
    frames = []
    for i in range(12):
        lift = round(abs(math.sin(math.pi * i / 12)) * 22)
        canvas = Image.new('RGBA', image.size)
        canvas.paste(image, (0, 12 - lift))
        canvas = canvas.resize((360, 360), Image.LANCZOS)
        frame = canvas.convert('RGB').quantize(255)
        frame.paste(255, mask=canvas.getchannel('A').point(lambda v: 255 if v < 128 else 0))
        frames.append(frame)
    frames[0].save(path, save_all=True, append_images=frames[1:], duration=70, loop=0, transparency=255, disposal=2)


def main():
    assert len({s[0] for s in STICKERS}) == len(STICKERS), 'duplicate id'
    shutil.rmtree(OUT, ignore_errors=True)
    OUT.mkdir(parents=True)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
        work = pathlib.Path(tmp)
        load_poses(work)
        board = render(work, work)
    catalog = []
    for i, (sid, category, pose, head, sub, flags) in enumerate(STICKERS):
        x, y = i % COLS * SIZE, i // COLS * SIZE
        image = board.crop((x, y, x + SIZE, y + SIZE))
        assert image.getbbox() and image.getpixel((1, 1))[3] == 0, f'{sid}: blank or not transparent'
        gif = 'g' in flags
        file = f'{sid}.{"gif" if gif else "webp"}'
        if gif:
            animate(image, OUT / file)
        else:
            image.save(OUT / file, quality=88, method=6)
        language = {'bn': 'BANGLA', 'en': 'ENGLISH', 'mi': 'MIXED', 'ar': 'NONE'}[sid[:2]]
        catalog.append({
            'id': sid,
            'name': head or f'{category.replace("_", " ").title()} panda',
            'category': category,
            'language': language,
            'file': file,
            'format': 'GIF' if gif else 'WEBP',
            'tags': ' '.join(filter(None, [head, sub, pose, CATEGORIES[category][3]])),
            'trending': 't' in flags,
        })
    for lang in ('BANGLA', 'ENGLISH'):
        assert sum(s['language'] == lang for s in catalog) >= 20, f'fewer than 20 {lang}'
    (OUT / 'catalog.json').write_text(json.dumps(catalog, ensure_ascii=False, indent=1), encoding='utf-8')
    preview = Image.new('RGBA', board.size, (150, 170, 190, 255))
    preview.alpha_composite(board)
    preview.convert('RGB').resize((board.width // 3, board.height // 3)).save(ROOT / 'design/sticker_preview.jpg')
    print(len(catalog), 'stickers', sum(f.stat().st_size for f in OUT.iterdir()) // 1024, 'KB')


if __name__ == '__main__':
    main()
