"""Skin of the offspring, a torn off piece of the player's flesh. Patches: see OffspringRenderer.shape.

    python art/offspring.py
"""
import os
import numpy as np
from PIL import Image
from spore_palette import RAMPS

OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/sporeaddon/textures/entity/mutation/offspring.png')
rng = np.random.default_rng(7)


def noise(h, w, cell):
    """Smooth spots, the same size in all directions, between 0 and 1."""
    grid = rng.random((h // cell + 2, w // cell + 2))
    y, x = np.mgrid[0:h, 0:w] / cell
    i, j = y.astype(int), x.astype(int)
    u, v = y - i, x - j
    u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v)
    out = (grid[i, j] * (1 - v) + grid[i, j + 1] * v) * (1 - u) + (grid[i + 1, j] * (1 - v) + grid[i + 1, j + 1] * v) * u
    return (out - out.min()) / (out.max() - out.min())


def paint(value, ramp):
    ramp = np.array(ramp)
    return ramp[np.clip((value * len(ramp)).astype(int), 0, len(ramp) - 1)]


skin = np.zeros((64, 64, 3), np.uint8)
# Muscle: fibres along the body with dark folds
fibres = .55 * noise(32, 64, 6) + .3 * np.repeat(noise(32, 64, 3)[:, ::4], 4, 1)[:, :64] + .15 * rng.random((32, 64))
skin[:32] = paint((fibres - .15) * 1.25, RAMPS['flesh'])
# Threads of mycelium creep over it
for _ in range(9):
    y, x, way = rng.integers(32), rng.integers(64), rng.choice([-1, 1])
    for step in range(rng.integers(5, 14)):
        skin[y % 32, x % 64] = RAMPS['thread'][2 + (step * 7 + y) % 3]
        x += way
        y += rng.choice([-1, 0, 0, 1])
# Caps with pale spots
skin[32:48, :32] = paint(.5 * noise(16, 32, 4) + .5 * rng.random((16, 32)) ** 1.5, RAMPS['cap'])
for _ in range(16):
    skin[32 + rng.integers(16), rng.integers(32)] = RAMPS['stalk'][2]
# Bone, dirty where it comes out of the flesh
skin[32:48, 32:] = paint(.6 * noise(16, 32, 3) + .4 * rng.random((16, 32)), [RAMPS['stalk'][1], *RAMPS['mycelium'][2:], *RAMPS['bone']])
# Tentacles with rings, and stalks
rings = .5 * (np.arange(32) % 3 / 2)[None] + .5 * rng.random((16, 32))
skin[48:, :32] = paint(rings, RAMPS['thread'][:4])
# The throat is dark, the bulbs are full of bile
skin[48:, 32:48] = paint(rng.random((16, 16)) * .6, RAMPS['flesh'][:3])
skin[48:, 48:] = paint(.6 * noise(16, 16, 3) + .4 * rng.random((16, 16)), RAMPS['bile'][1:])

Image.fromarray(np.dstack([skin, np.full((64, 64), 255, np.uint8)])).save(OUT)
