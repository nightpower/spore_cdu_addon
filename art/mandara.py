"""Draws the mandara, a red spider lily in the colours of Spore: the sheet of the flower, its spores and the icon of the skill.

    python art/mandara.py
"""
import math, os
import numpy as np
from PIL import Image
from spore_palette import RAMPS as R

OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/sporeaddon/textures/')
rng = np.random.default_rng(7)
RED = R['blood'] + [R['plate'][1]]
STAMEN = R['blood'][1:] + [R['plate'][2]]
POLLEN, POLLEN_DARK = R['bile'][4], R['bile'][2]


def petal():
    """Base at the top, tip at the bottom, with wavy edges that get pale towards the tip."""
    a = np.zeros((32, 8, 4), np.uint8)
    for y in range(32):
        s = y / 31
        half = 1.1 + 2.6 * math.sin(math.pi * min(1, s * .95 + .08)) ** .8
        left, right = 3.5 - half + .55 * math.sin(y * 1.45), 3.5 + half + .55 * math.sin(y * 1.3 + 2)
        if s > .94: left, right = 3, 4
        for x in range(8):
            if x < left - .3 or x > right + .3: continue
            shade = 1 if s < .25 else 2
            if abs(x - 3.5) < 1: shade = 0 if s < .55 else 1
            elif (y * 3 + x * 5) % 7 == 0: shade -= 1
            if x - 1 < left - .3 or x + 1 > right + .3:
                shade = 3 if s > .72 or (s > .35 and y % 4 == 0) else 2 if s > .3 else 1
            a[y, x] = (*RED[shade], 255)
    return a


def strip(ramp, w, h, grain):
    a = np.zeros((h, w, 4), np.uint8)
    for y in range(h):
        for x in range(w):
            i = int((x + .5) / w * len(ramp)) + rng.choice([-1, 0, 1], p=[grain / 2, 1 - grain, grain / 2])
            a[y, x] = (*ramp[min(max(i, 0), len(ramp) - 1)], 255)
    return a


def sheet():
    """64 x 32: petal at 0, stem at 16, the flesh it grows from at 24, sepal at 40, stamen at 52, anther at 56."""
    t = np.zeros((32, 64, 4), np.uint8)
    t[:, 0:8] = petal()
    t[:, 16:20] = strip([R['stalk'][0], R['stalk'][1], R['stalk'][0]], 4, 32, .35)
    t[0:12, 24:36] = strip(R['flesh'][1:5], 12, 12, .9)
    for _ in range(9):
        y, x = rng.integers(0, 12, 2)
        t[y, 24 + x] = (*R['mycelium'][rng.integers(0, 3)], 255)
    for y in range(14):
        k = int(3 * (1 - y / 13) ** .7)
        t[y, 43 - k:44 + k] = (*R['thread'][4 if y % 3 else 3], 255)
    for y in range(32): t[y, 52] = (*STAMEN[min(2, y * 3 // 32)], 255)
    t[0:3, 56:59] = (*POLLEN, 255)
    t[0, 56] = t[2, 58] = (*POLLEN_DARK, 255)
    return t


COLOURS = {'a': RED[0], 'b': RED[1], 'c': RED[2], 'p': R['plate'][2], 'y': POLLEN, 'o': POLLEN_DARK, 'k': R['flesh'][0],
           's': R['stalk'][0], 'g': R['stalk'][1]}


def draw(rows):
    a = np.zeros((len(rows), len(rows[0]), 4), np.uint8)
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.': a[y, x] = (*COLOURS[c], 255)
    return a


SPORES = [
    ['y..y..y.', '.p.p.p..', '..ppp...', 'y.pcp.y.', '.ppcpp..', '...c....', '...b....', '...a....'],
    ['........', '.y...y..', '..p.p...', '...c..y.', '..pcpp..', '...b....', '..a.....', '........'],
    ['........', '....cp..', '...ccc..', '..bcc...', '.pbc....', '.bb.....', '.a......', '........'],
    ['........', '........', '...oo...', '..oyyo..', '..oyyo..', '...oo...', '........', '........'],
    ['........', '........', '........', '...yo...', '...oo...', '........', '........', '........']]
ICON = ['y....y..y....y..', '.p...p..p...p...', 'y.p..p..p..p..y.', '.p.p.pccp.p.p...', '..ppcccccccp....', '.cccpccccpccc...',
        'ccpcccbbcccpcc..', 'cb.ccbaabcc.bc..', 'c.bccbaabccb.c..', '..cc.cbbc.cc....', '..c...ss...c....', '..p...sg...p....',
        '......sg........', '.....sg.........', '....ssg.........', '...kaask........']

if __name__ == '__main__':
    for name, picture in [('entity/mutation/mandara', sheet()), ('gui/mutation/mandara', draw(ICON))] \
            + [(f'particle/mandara_{i + 1}', draw(rows)) for i, rows in enumerate(SPORES)]:
        Image.fromarray(picture).save(OUT + name + '.png')
