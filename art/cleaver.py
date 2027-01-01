"""Texture of the arm that carries the cleaver, in the colours of Spore's cleaver. The blade uses the picture of the item itself.

python art/cleaver.py
"""
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/sporeaddon/textures/entity/mutation/cleaver.png'
BONES = [(0xFD, 0xF1, 0xEC), (0xFF, 0xDC, 0xC4), (0xF3, 0xC4, 0xB0), (0xE6, 0xA9, 0x9A), (0xD4, 0x86, 0x73), (0xC0, 0x75, 0x62)]
RED, DARK, DEEP = (0xAD, 0x00, 0x36), (0x8E, 0x00, 0x2C), (0x5D, 0x00, 0x1D)
# One texel is half a model unit, the pixels of the blade are one: paint in blocks of two
BLOCK, WIDE, HIGH, TOP = 2, 16, 8, 4
# Lower edge of the bone plates around the arm: outside, front, inside, back. They hang down like scales in the middle of a side
EDGE = [0, 1, 1, 0, 0, 1, 1, 0, 0, 1, 1, 0, 0, 1, 1, 0]


def colour(x, y):
    row = y + 2 - EDGE[x]
    place = row % 4
    if place == 3:
        # The flesh below a plate, deeper in the corners of the arm
        return DEEP if EDGE[x] == 0 else RED
    # Light above and dark below, the inside of the arm lies in the shade as the lower half of the blade does
    return BONES[place + (1 if 8 <= x < 12 else 0)]


image = Image.new('RGBA', (128, 128))
for y in range(HIGH + TOP):
    for x in range(WIDE):
        if y < TOP:
            if not 4 <= x < 12:
                continue
            # Cut through: flesh with the bones in it
            pixel = BONES[2] if (x + y * 3) % 7 == 0 else RED if (x + y) % 3 else DARK
        else:
            pixel = colour(x, y - TOP)
        for dy in range(BLOCK):
            for dx in range(BLOCK):
                image.putpixel((x * BLOCK + dx, y * BLOCK + dy), pixel + (255,))
image.save(OUT)
