"""The colours of Fungal Infection: Spore, taken from its own block textures. Everything drawn for the addon uses only these.

    python art/spore_palette.py <picture.png> ...   repaints pictures with the nearest colours of the palette
"""
import sys
import numpy as np
from PIL import Image

# Every ramp goes from dark to light
RAMPS = {
    'flesh': [(66, 19, 15), (73, 38, 37), (87, 48, 46), (99, 54, 46), (112, 58, 48), (126, 69, 63), (145, 81, 70)],  # biomass, calcified_biomass
    'cap': [(66, 19, 15), (99, 34, 30), (140, 54, 35)],                                          # fleshy_fungus
    'stalk': [(105, 78, 69), (140, 112, 104), (189, 146, 115)],                                  # fleshy_fungus
    'bulb': [(88, 42, 42), (98, 47, 47), (108, 52, 52), (126, 61, 61)],                          # growth_mycelium
    'mycelium': [(129, 111, 111), (143, 128, 128), (158, 146, 146), (168, 159, 159)],            # growth_mycelium
    'thread': [(109, 47, 47), (124, 66, 63), (140, 93, 83), (171, 130, 105), (206, 155, 126)],   # mycelium_roots, mycelium_growths
    'bone': [(177, 173, 173), (226, 223, 223)],                                                  # calcified_biomass
    'bile': [(145, 81, 70), (199, 124, 32), (210, 138, 41), (227, 150, 52), (237, 168, 83)],     # gastric_biomass
    'plate': [(93, 0, 29), (192, 117, 98), (212, 134, 115), (230, 169, 154), (243, 196, 176), (255, 220, 196), (253, 241, 236)],  # cleaver: bone
    'blood': [(93, 0, 29), (142, 0, 44), (173, 0, 54)],                                          # cleaver: flesh
}


def snap(picture, *ramps):
    """Every pixel gets the nearest colour of these ramps (all of them if none is named). Alpha stays."""
    picture = np.array(picture)
    colours = np.array([c for name in (ramps or [name for name in RAMPS if name not in ('plate', 'blood')]) for c in RAMPS[name]], float)
    solid = picture[..., 3] > 0
    pixels = picture[solid][:, :3].astype(float)
    weights = np.array([.3, .59, .11]) ** .5
    distance = (((pixels[:, None] - colours[None]) * weights) ** 2).sum(-1)
    picture[solid, :3] = colours[distance.argmin(1)].astype(np.uint8)
    return picture


if __name__ == '__main__':
    for path in sys.argv[1:]:
        Image.fromarray(snap(Image.open(path).convert('RGBA'))).save(path)
