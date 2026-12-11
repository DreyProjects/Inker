"""Icono provisional de Inker: un frasco de tinta."""
import pathlib
from PIL import Image, ImageDraw
res = pathlib.Path(__file__).resolve().parent.parent / 'android/app/src/main/res'
BG, S = (68, 83, 199, 255), 1728

def bottle():
    im = Image.new('RGBA', (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    w = (255, 255, 255, 255)
    d.rounded_rectangle((684, 470, 1044, 590), 36, fill=w)      # tapa
    d.rectangle((744, 590, 984, 690), fill=w)                   # cuello
    d.rounded_rectangle((552, 670, 1176, 1250), 140, fill=w)    # frasco
    d.polygon([(864, 800), (768, 980), (960, 980)], fill=BG)    # gota
    d.ellipse((754, 900, 974, 1120), fill=BG)
    return im

fg = bottle()
full = Image.new('RGBA', (S, S), BG); full.alpha_composite(fg)
square = full.crop((288, 288, 1440, 1440))                      # zona visible 72 de 108 dp
for name, k in [('mdpi', 1), ('hdpi', 1.5), ('xhdpi', 2), ('xxhdpi', 3), ('xxxhdpi', 4)]:
    d = res / f'mipmap-{name}'
    fg.resize((int(108*k),)*2, Image.LANCZOS).save(d / 'ic_launcher_foreground.png')
    size = (int(48*k),)*2
    for file, radius in [('ic_launcher.png', 200), ('ic_launcher_round.png', 576)]:
        mask = Image.new('L', square.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, 1151, 1151), radius, fill=255)
        out = Image.new('RGBA', square.size); out.paste(square, mask=mask)
        out.resize(size, Image.LANCZOS).save(d / file)
for p in res.glob('drawable*/splash.png'):
    w, h = Image.open(p).size
    s = Image.new('RGBA', (w, h), (18, 20, 27, 255))
    m = int(min(w, h) * 0.9)
    s.alpha_composite(fg.resize((m, m), Image.LANCZOS), ((w - m)//2, (h - m)//2))
    s.convert('RGB').save(p)
(res / 'values/ic_launcher_background.xml').write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#4453C7</color>\n</resources>\n')
full.resize((1024, 1024), Image.LANCZOS).save(res.parents[3].parent / 'icono-1024.png')
