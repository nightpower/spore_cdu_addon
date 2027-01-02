"""Draws what the hand of roots leaves behind: the cage of threads around ore and the threads that light up in infected ground.

    python art/ore_sense.py
"""
import os
import numpy as np
from PIL import Image
from spore_palette import RAMPS as R

OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/sporeaddon/textures/entity/mutation/')
BLOOD, THREAD, BILE, PLATE = R['blood'], R['thread'], R['bile'], R['plate']


def mark():
    """A frame that is thick in the corners and sends threads inwards. The middle stays free for the ore."""
    rng, a = np.random.default_rng(5), np.zeros((16, 16, 4), np.uint8)
    for i in range(16):
        corner = min(i, 15 - i)
        if corner < 6:
            for x, y in ((i, 0), (i, 15), (0, i), (15, i)): a[y, x] = (*BLOOD[1 if corner < 4 else 2], 255)
        if corner < 3:
            for x, y in ((i, 1), (15 - i, 14), (1, 15 - i), (14, i)): a[y, x] = (*(BLOOD[2] if corner > 1 else PLATE[1]), 255)
    for cx, cy in ((0, 0), (15, 0), (0, 15), (15, 15)):
        x, y, sx, sy = cx, cy, 1 if cx == 0 else -1, 1 if cy == 0 else -1
        for k in range(6):
            a[y, x] = (*(PLATE[2] if k > 3 else BLOOD[2]), 255)
            if k % 2: x += sx
            else: y += sy
        a[y, x] = (*BILE[4], 255)
    return a


def vein():
    """A net of threads that runs over the edges on all four sides, so that neighbours join up."""
    a = np.zeros((16, 16, 4), np.uint8)
    paths = [[(0, 5), (2, 5), (3, 6), (5, 6), (6, 7), (8, 7), (9, 8), (11, 8), (12, 6), (14, 5), (15, 5)],
             [(5, 0), (5, 2), (6, 3), (6, 5), (7, 7), (7, 9), (6, 11), (6, 13), (5, 14), (5, 15)],
             [(11, 8), (11, 10), (12, 11), (12, 13), (13, 15)], [(13, 0), (13, 2), (12, 4), (12, 6)], [(0, 12), (2, 12), (4, 11), (6, 11)], [(12, 12), (15, 12)]]
    def dot(x, y, c, alpha):
        if 0 <= x < 16 and 0 <= y < 16 and a[y, x, 3] < alpha: a[y, x] = (*c, alpha)
    for path in paths:
        for (x0, y0), (x1, y1) in zip(path, path[1:]):
            n = max(abs(x1 - x0), abs(y1 - y0))
            for k in range(n + 1):
                x, y = round(x0 + (x1 - x0) * k / n), round(y0 + (y1 - y0) * k / n)
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)): dot(x + dx, y + dy, BLOOD[2], 150)
                dot(x, y, BILE[4], 255)
    for x, y in ((7, 7), (6, 11), (12, 6), (11, 8)): a[y, x] = (*PLATE[5], 255)
    a[a[..., 3] == 0] = (*BLOOD[1], 46)
    return a


if __name__ == '__main__':
    for name, picture in (('ore_mark', mark()), ('ore_vein', vein())): Image.fromarray(picture).save(OUT + name + '.png')
