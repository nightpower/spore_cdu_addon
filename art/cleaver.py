"""Texture of the cleaver arm, painted with the pixels of Spore's own cleaver.

python art/cleaver.py <picture of spore:item/cleaver>

The boxes are read from MutationModels.cleaver(), so the layout always fits. Bones, flesh, teeth and fingers get the colours the
same place of the item has. One texture for every frame of the item.
"""
import math
import re
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / 'src/main/java/com/Harbinger/sporeaddon/client/mutation/MutationModels.java'
OUT = ROOT / 'src/main/resources/assets/sporeaddon/textures/entity/mutation'
SCALE = 2  # texels per model unit
WHITE, LIGHT, BONE, PINK, TAN, CLAY = (0xFD, 0xF1, 0xEC), (0xFF, 0xDC, 0xC4), (0xF3, 0xC4, 0xB0), (0xE6, 0xA9, 0x9A), (0xD4, 0x86, 0x73), (0xC0, 0x75, 0x62)
RED, DARK, DEEP, BLACK = (0xAD, 0x00, 0x36), (0x8E, 0x00, 0x2C), (0x5D, 0x00, 0x1D), (0x49, 0x00, 0x17)


def boxes():
    """(name, number of the box, u, v, size) of every box of the cleaver."""
    source = JAVA.read_text(encoding='utf8')
    source = source[source.index('LayerDefinition cleaver()'):]
    source = source[:source.index('return LayerDefinition')]
    for name, body in re.findall(r'addOrReplaceChild\("(\w+)",\s*CubeListBuilder\.create\(\)(.*?), PartPose', source, re.S):
        numbers = re.findall(r'texOffs\((\d+), (\d+)\)\.addBox\(([^()]*?)(?:, new|\))', body)
        for index, (u, v, box) in enumerate(numbers):
            yield name, index, int(u), int(v), [float(n.strip().rstrip('F')) for n in box.split(',')][3:6]


class Sprite:
    """The item, turned so that the blade lies along one axis: 0 at the guard, 1 at the tip, and 0 to 1 from the back to the teeth."""
    def __init__(self, image, top):
        self.image, self.top = image, top

    def solid(self, x, y):
        return 0 <= x < 32 and 0 <= y < 32 and self.image.getpixel((x, self.top + y))[3] > 40

    def at(self, along, across):
        """`along` in turned pixels, `across` from 0 to 1 over what is solid there, without teeth and fingers."""
        root = math.sqrt(2)
        line = []
        for i in range(-60, 61):
            t = i * 0.25
            x, y = (along * root + 31 + t * root) / 2, (31 - along * root + t * root) / 2
            line.append((math.floor(x + 0.5), math.floor(y + 0.5)))
        # The longest solid stretch is the blade, the rest are teeth
        runs, run = [], []
        for pixel in line:
            if self.solid(*pixel):
                run.append(pixel)
            elif run:
                runs.append(run)
                run = []
        if run:
            runs.append(run)
        if not runs:
            return None
        run = max(runs, key=len)
        x, y = run[min(len(run) - 1, int(across * len(run)))]
        return self.image.getpixel((x, self.top + y))[:3]


def is_flesh(colour):
    return colour[1] < 70


def ramp(colours, share):
    return colours[max(0, min(len(colours) - 1, int(share * len(colours))))]


def texel(name, index, side, along, across, x, seed, sprite):
    """Colour of one spot: `along` the part, `across` from the back (0) to the teeth (1), `x` over the thickness."""
    edge = side in ('north', 'south')
    if name.startswith('blade'):
        part = {'blade': 0, 'blade_1': 1, 'blade_2': 2, 'blade_3': 3, 'blade_4': 4, 'blade_5': 5, 'blade_6': 6, 'blade_tip': 7, 'blade_point': 8}[name]
        starts = [0, 1.8, 5.3, 8.8, 12.1, 15.2, 18.1, 21.5, 23.6, 25.8]
        if index == 1 or name == 'blade':
            # The flesh between two bones
            if side == 'south':
                return DEEP if seed % 3 else BLACK
            if side == 'north':
                return RED if seed % 4 else DARK
            return ramp([RED, RED, DARK, RED, DARK, DEEP], across * 0.999)
        length = starts[part] + along * (starts[part + 1] - starts[part])
        if side == 'north':
            return ramp([LIGHT, WHITE, WHITE, LIGHT], x)
        if side == 'south':
            return ramp([DARK, DEEP, DEEP, DARK], x) if part < 7 else ramp([TAN, CLAY], along)
        colour = sprite.at(-2 + length / starts[-1] * 23.5, across)
        if colour is None:
            return LIGHT
        if part >= 7:
            return ramp([WHITE, LIGHT, BONE, PINK], across) if is_flesh(colour) else colour
        if is_flesh(colour) and across < 0.6:
            # The seams are boxes of their own, here it is bone
            return ramp([WHITE, LIGHT, BONE, PINK], across / 0.6)
        return colour
    if name.startswith('tooth'):
        return ramp([TAN, PINK, TAN, CLAY], across if not edge else 0.9)
    if name.startswith('finger_tip'):
        return ramp([BONE, LIGHT, LIGHT, WHITE], along) if across < 0.6 else ramp([TAN, PINK, LIGHT], along)
    if name.startswith('finger'):
        return ramp([DARK, PINK, BONE, BONE], along) if across < 0.6 else ramp([DEEP, CLAY, TAN, PINK], along)
    if name.startswith('spur'):
        whole = along * 0.5 + (0.5 if name == 'spur_tip' else 0)
        return ramp([RED, LIGHT, WHITE, WHITE], whole * 1.6) if across < 0.5 else ramp([DARK, BONE, PINK, RED, DARK], whole)
    # The arm: what the item has between its guard and its handle, seamed like the blade
    wave = along * 8 + 1.1 * math.sin(x * math.pi) + across * 1.4
    band = wave % 2.7
    if band < 0.95:
        return RED if band < 0.5 else DARK
    shade = (band - 0.95) / 1.75
    return ramp([WHITE, LIGHT, BONE, PINK, TAN], shade * 0.55 + across * 0.45)


def paint(sprite):
    out = Image.new('RGBA', (64 * SCALE, 64 * SCALE))
    for name, index, u, v, (w, h, d) in boxes():
        faces = {'west': (u, v + d, d, h), 'north': (u + d, v + d, w, h), 'east': (u + d + w, v + d, d, h), 'south': (u + 2 * d + w, v + d, w, h),
                 'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d)}
        for side, (x0, y0, width, height) in sorted(faces.items(), key=lambda face: face[0] in ('top', 'bottom'), reverse=True):
            for ty in range(math.floor(y0 * SCALE + 0.01), math.ceil((y0 + height) * SCALE - 0.01)):
                for tx in range(math.floor(x0 * SCALE + 0.01), math.ceil((x0 + width) * SCALE - 0.01)):
                    a = min(0.999, max(0, ((tx + 0.5) / SCALE - x0) / width))
                    b = min(0.999, max(0, ((ty + 0.5) / SCALE - y0) / height))
                    along, across, x = b, 0.5, a
                    if side == 'west':
                        across, x = 1 - a - 0.001, 0
                    elif side == 'east':
                        across, x = a, 0
                    elif side == 'north':
                        across = 0
                    elif side == 'south':
                        across = 0.999
                    else:
                        along, across = (0 if side == 'top' else 0.999), b
                    out.putpixel((tx, ty), texel(name, index, side, along, across, x, tx * 7 + ty * 13, sprite) + (255,))
    return out


if __name__ == '__main__':
    item = Image.open(sys.argv[1]).convert('RGBA')
    for frame in range(item.height // 32):
        paint(Sprite(item, frame * 32)).save(OUT / f'cleaver_{frame + 1}.png')
