#!/usr/bin/env python3
"""Раскладка иконок Ящика из icon-1024.png / icon-fg-1024.png во все размеры.

Правила (skill app-icon-pipeline):
- desktop: 512/256/128/64/32 + icon.ico;
- Android legacy: ic_launcher.png 48/72/96/144/192, ic_launcher_round.png — круглая маска;
- Android adaptive foreground: 108dp canvas, рисунок в safe zone 66% по центру;
- магазин: 512x512 непрозрачный (фон + знак).
"""
import math
import os
import shutil
import subprocess
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ICONS = os.path.join(ROOT, 'src-tauri', 'icons')
ANDROID = os.path.join(ICONS, 'android')
BG = (39, 49, 65, 255)


def save(img, path, size=None):
    if size is not None:
        img = img.resize((size, size), Image.LANCZOS)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    return img


def round_mask(img):
    w, h = img.size
    m = Image.new('L', (w, h), 0)
    ImageDraw.Draw(m).ellipse((0, 0, w - 1, h - 1), fill=255)
    out = img.copy()
    out.putalpha(m)
    return out


def fg_safe(fg, canvas, mode='square', frac=0.66):
    # Для circle-режима frac — доля ХОЛСТА, равная диагонали bbox: safe zone
    # адаптивной иконки Android — круг диаметром 66dp из 108dp = 0.611 холста;
    # берём 0.60 с запасом, чтобы не срезало ни один лаунчер.
    """Вырезать рисунок по альфе и вписать в холст.

    mode='square' — рисунок вписан в квадрат frac×холст (стор-иконки, магазин);
    mode='circle' — рисунок целиком внутри круга диаметром frac×холст
    (safe zone адаптивной иконки Android: 66dp из 108dp; маска лаунчера
    срезает всё, что выходит за круг, поэтому диагональ bbox = frac×холст).
    """
    box = fg.getbbox()
    glyph = fg.crop(box)
    gw, gh = glyph.size
    if mode == 'circle':
        k = canvas * frac / math.hypot(gw, gh)
    else:
        k = canvas * frac / max(gw, gh)
    nw, nh = max(1, int(round(gw * k))), max(1, int(round(gh * k)))
    glyph = glyph.resize((nw, nh), Image.LANCZOS)
    out = Image.new('RGBA', (canvas, canvas), (0, 0, 0, 0))
    out.alpha_composite(glyph, ((canvas - nw) // 2, (canvas - nh) // 2))
    return out


def main():
    full = Image.open(os.path.join(ICONS, 'icon-1024.png')).convert('RGBA')
    fg = Image.open(os.path.join(ICONS, 'icon-fg-1024.png')).convert('RGBA')

    # desktop / Tauri
    save(full, os.path.join(ICONS, 'icon.png'), 512)
    save(full, os.path.join(ICONS, '128x128@2x.png'), 256)
    save(full, os.path.join(ICONS, '128x128.png'), 128)
    save(full, os.path.join(ICONS, '64x64.png'), 64)
    save(full, os.path.join(ICONS, '32x32.png'), 32)
    magick = shutil.which('magick') or shutil.which('convert')
    if magick:
        subprocess.run([magick, os.path.join(ICONS, 'icon-1024.png'),
                        '-define', 'icon:auto-resize=256,128,64,48,32,16',
                        os.path.join(ICONS, 'icon.ico')], check=False)

    # Android
    legacy = {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}
    for dens, size in legacy.items():
        d = os.path.join(ANDROID, 'mipmap-' + dens)
        save(full, os.path.join(d, 'ic_launcher.png'), size)
        save(round_mask(full), os.path.join(d, 'ic_launcher_round.png'), size)
        canvas = int(round(108 * size / 48))  # 108dp в этой плотности
        save(fg_safe(fg, canvas, mode='circle', frac=0.60), os.path.join(d, 'ic_launcher_foreground.png'))

    # Магазин: 512x512, полностью непрозрачный (фон + знак 70%)
    sq = Image.new('RGBA', (512, 512), BG)
    glyph = fg_safe(fg, 512)
    sq.alpha_composite(glyph)
    save(sq, os.path.join(ROOT, 'store', 'fastlane', 'metadata', 'android', 'en-US', 'images', 'icon.png'))
    save(sq, os.path.join(ICONS, 'icon-512-store.png'))

    # Контроль заполнения кадра (skill app-icon-pipeline)
    box = fg.getbbox()
    print('fg bbox', box, 'fill w=%.2f h=%.2f' % ((box[2] - box[0]) / 1024, (box[3] - box[1]) / 1024))
    for dens in legacy:
        p = os.path.join(ANDROID, 'mipmap-' + dens, 'ic_launcher_foreground.png')
        im = Image.open(p)
        b = im.getbbox()
        w, h = im.size
        print('fg', dens, im.size, 'bbox', b, 'safe %.2f' % ((b[2] - b[0]) / w))
    print('layout_icons: ok')


if __name__ == '__main__':
    main()
