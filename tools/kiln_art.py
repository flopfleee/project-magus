"""Everything in the Kiln that has to be looked at: the stations of the Forge, the metal, the monsters, and the kilnsteel set.

Run by tools/art.py, or by itself: cd tools && python3 kiln_art.py
"""
import json, math, os, random
import numpy as np
from PIL import Image, ImageDraw
from art import ASSETS, Model, fbm, lerp, out, shade

LIGHT = {"up": 1.18, "front": 1.0, "left": 0.84, "right": 0.84, "back": 0.78, "down": 0.55}
EMBER, HOT = (255, 104, 30), (255, 204, 110)


def side(face):
    return face not in ("up", "down")


def brick(face, x, y, w, h, rng):
    row = y // 4
    mortar = y % 4 == 3 or (x + (row % 2) * 4) % 8 == 7
    c = (38, 32, 34) if mortar else lerp((96, 74, 70), (64, 50, 52), ((x + row * 5) // 8 * 37 + row * 53) % 10 / 10 * 0.8 + 0.2 * rng.random())
    if not mortar and side(face) and h > 10:
        c = lerp(c, (30, 24, 26), 0.35 * max(0, 1 - y / h))  # soot
    return {"base": shade(c, LIGHT[face])}


def iron(a=(92, 94, 104), b=(44, 44, 54), edge=(128, 130, 140)):
    def paint(face, x, y, w, h, rng):
        c = lerp(a, b, min(1, 0.15 + 0.5 * y / max(1, h - 1) + 0.35 * rng.random()))
        if w > 3 and h > 3 and (x in (0, w - 1) or y == 0):
            c = lerp(edge, c, 0.35 + 0.3 * rng.random())
        return {"base": shade(c, LIGHT[face])}
    return paint


def wood(face, x, y, w, h, rng):
    grain = 0.5 + 0.5 * math.sin((x if h > w else y) * 2.3 + 0.7 * math.sin((y if h > w else x) * 0.5))
    return {"base": shade(lerp((98, 66, 42), (58, 38, 26), min(1, 0.7 * grain + 0.3 * rng.random())), LIGHT[face])}


def leather(face, x, y, w, h, rng):
    fold = y % 3
    return {"base": shade(lerp((122, 78, 48), (62, 38, 26), fold / 2.4 + 0.15 * rng.random()), LIGHT[face])}


def coals(face, x, y, w, h, rng):
    hot = 0.5 + 0.5 * math.sin(x * 1.7 + math.sin(y * 2.1) * 2) * math.cos(y * 1.3)
    c = lerp((44, 20, 16), EMBER if hot < 0.75 else HOT, min(1, hot * 1.1))
    return {"base": c, "glow": shade(c, 0.9) if hot > 0.3 else None}


def sand(face, x, y, w, h, rng):
    return {"base": shade(lerp((126, 92, 62), (88, 62, 44), rng.random()), LIGHT[face])}


def metal(face, x, y, w, h, rng):
    """Grey, so that it can be tinted to however hot it is."""
    c = lerp((255, 255, 255), (176, 176, 180), 0.3 * rng.random() + (0.45 if min(x, w - 1 - x, y, h - 1 - y) == 0 else 0) * 0.6)
    return {"base": shade(c, 0.82 + 0.18 * LIGHT[face])}


def band(inner, at=(0, -1), what=None):
    """Something, with an iron strap round it."""
    what = what or iron()

    def paint(face, x, y, w, h, rng):
        if side(face) and (y in at or y - h in at):
            return what(face, x, y, w, h, rng)
        return inner(face, x, y, w, h, rng)
    return paint


def stations():
    m = Model("forge_crucible", 128, 128)
    m.bone("base", (0, 0, 0))

    def firebox(face, x, y, w, h, rng):
        if face == "front" and 5 <= x < w - 5 and h - 9 <= y < h - 1:
            arch = (x + 0.5 - w / 2) ** 2 / 36 + (h - 1 - y) ** 2 / 66
            if arch < 1:
                return coals(face, x, y, w, h, rng)
            return {"base": (52, 44, 46)}
        return brick(face, x, y, w, h, rng)
    m.cube("base", (-12, 0, -9), (24, 13, 20), firebox)
    m.cube("base", (-13, 12, -10), (26, 2, 22), iron())
    m.cube("base", (-9, 13.5, -7), (18, 1, 16), coals)
    for x in (-11, 9):
        m.cube("base", (x, 14, 0), (2, 9, 2), iron())
    m.save()

    m = Model("forge_pot", 64, 64)
    m.bone("pot", (0, 0, 0))
    clay = iron((120, 104, 98), (66, 54, 54), (150, 132, 120))
    m.cube("pot", (-6, 0, -6), (12, 2, 12), clay)
    for o, s in (((-7, 1, -7), (14, 12, 2)), ((-7, 1, 5), (14, 12, 2)), ((-7, 1, -5), (2, 12, 10)), ((5, 1, -5), (2, 12, 10))):
        m.cube("pot", o, s, band(clay, (2, 3, -3)))
    m.cube("pot", (-2, 11, -9), (4, 2, 2), clay)
    m.save()

    # What goes in it, before it has melted.
    m = Model("forge_lumps", 64, 64)
    r = random.Random(12)

    def ore(face, x, y, w, h, rng):
        if rng.random() < 0.16:
            return {"base": lerp(EMBER, HOT, rng.random())}
        return {"base": shade(lerp((150, 150, 164), (82, 80, 94), rng.random()), LIGHT[face])}
    for i, (x, y, z) in enumerate(((-2.4, 2, -2.2), (2.4, 2, 1.9), (2.2, 2.2, -2.5), (-2.3, 2.2, 2.4), (0, 4.6, 0), (-2.2, 6.4, -1.4), (2.3, 6.6, 1.6), (0.4, 8.6, -0.4))):
        m.bone(f"lump_{i}", (x, y, z))
        m.cube(f"lump_{i}", (x - 2.4, y, z - 2.2), (4 + r.randrange(2), 4, 4 + r.randrange(2)), ore)
    m.save()

    # The pot, at the size that it actually is.
    m = Model("forge_kettle", 256, 256)
    m.bone("pot", (0, 29, 0))
    black = iron((96, 88, 92), (46, 40, 46), (132, 124, 130))

    def riveted(face, x, y, w, h, rng):
        c = black(face, x, y, w, h, rng)["base"]
        if side(face) and y in (1, h - 4) and x % 6 == 3:
            return {"base": shade((170, 160, 166), LIGHT[face])}
        if side(face) and (y < 5 or y > h - 7):
            return {"base": lerp(c, (30, 26, 30), 0.35)}
        if side(face) and rng.random() < 0.05:
            return {"base": lerp(c, (150, 70, 40), 0.5)}  # scale, coming off
        return {"base": c}
    m.cube("pot", (-15, 0, -15), (30, 5, 30), black)
    for o, t in (((-17, 4, -17), (34, 13, 4)), ((-17, 4, 13), (34, 13, 4)), ((-17, 4, -13), (4, 13, 26)), ((13, 4, -13), (4, 13, 26))):
        m.cube("pot", o, t, riveted)
    for o, t in (((-20, 15, -20), (40, 23, 5)), ((-20, 15, 15), (40, 23, 5)), ((-20, 15, -15), (5, 23, 30)), ((15, 15, -15), (5, 23, 30))):
        m.cube("pot", o, t, riveted)
    for x in (-36, 20):
        m.cube("pot", (x, 26, -3), (16, 6, 6), iron())
    m.cube("pot", (-7, 31, -26), (14, 5, 7), black)
    for x in (-9, 7):
        m.cube("pot", (x, 33, -26), (2, 6, 7), black)
    m.save()

    # What it hangs by. These stay upright while the pot turns in them, and the chains come down to the tops of them.
    m = Model("forge_hanger", 128, 64)
    m.bone("hanger", (0, 0, 0))
    strap = iron((104, 100, 110), (58, 54, 64), (150, 146, 156))
    for x in (-34, 30):
        m.cube("hanger", (x, 22, -5), (4, 4, 10), strap)
        m.cube("hanger", (x, 32, -5), (4, 3, 10), strap)
        m.cube("hanger", (x, 26, -5), (4, 6, 2), strap)
        m.cube("hanger", (x, 26, 3), (4, 6, 2), strap)
        m.cube("hanger", (x + 0.5, 35, -1.5), (3, 5, 3), strap)
        m.cube("hanger", (x - 0.5, 39, -2.5), (5, 3, 5), strap)
    m.save()

    m = Model("forge_wheel", 128, 64)
    m.bone("post", (0, 0, 0))
    m.cube("post", (-6, 0, -4), (12, 3, 10), brick)
    m.cube("post", (-3, 3, -1), (6, 22, 5), iron())
    m.cube("post", (-2, 19, -4), (4, 4, 4), iron())
    m.cube("post", (-2.5, 18.5, -6.4), (5, 5, 3), iron())  # over where they all meet
    for i in range(8):
        m.bone(f"spoke_{i}", (0, 21, -4))
        m.cube(f"spoke_{i}", (-1, 22, -5), (2, 9, 2), wood)
        m.cube(f"spoke_{i}", (-5.2, 31, -5.5), (10.4, 3, 3), band(wood, (0,)))
        if i % 2 == 0:
            m.cube(f"spoke_{i}", (-1, 34, -5), (2, 4, 2), wood)
    m.save()

    # What it pours into. This one is drawn at twice the size.
    m = Model("forge_bed", 128, 128)
    m.bone("flask", (0, 0, 0))
    m.cube("flask", (-12, 0, -12), (24, 3, 24), brick)
    for o, t in (((-12, 3, -12), (24, 5, 3)), ((-12, 3, 9), (24, 5, 3)), ((-12, 3, -9), (3, 5, 18)), ((9, 3, -9), (3, 5, 18))):
        m.cube("flask", o, t, iron())
    m.bone("sand", (0, 0, 0))
    m.cube("sand", (-9, 3, -9), (18, 4, 18), sand)
    m.save()

    m = Model("forge_bellows", 128, 128)
    m.bone("stand", (0, 0, 0))
    for x in (-9, 7):
        m.cube("stand", (x, 0, -4), (2, 9, 2), wood)
        m.cube("stand", (x, 0, 6), (2, 9, 2), wood)
    m.cube("stand", (-8, 8, -8), (16, 2, 18), band(wood, (0,)))
    # All the way into the wall of the keep, where there is a collar for it.
    m.cube("stand", (-2.5, 8.5, 9), (5, 5, 4), iron())
    m.cube("stand", (-2, 9, 13), (4, 4, 15), iron())
    m.cube("stand", (-3, 8, 18), (6, 6, 2), iron((70, 66, 74), (40, 38, 46), (120, 116, 126)))
    m.cube("stand", (-4.5, 6.5, 25), (9, 9, 2.5), iron((70, 66, 74), (40, 38, 46), (120, 116, 126)))
    m.bone("bag", (0, 10, 9), "stand")
    m.cube("bag", (-7, 10, -7), (14, 7, 15), leather)
    m.bone("top", (0, 17, 9), "stand")
    m.cube("top", (-8, 16.5, -8), (16, 2, 18), band(wood, (0,)))
    m.cube("top", (-1, 17.5, -17), (2, 2, 11), wood)
    m.save()

    m = Model("forge_mould", 128, 128)
    m.bone("table", (0, 0, 0))
    for x in (-10, 7):
        for z in (-9, 6):
            m.cube("table", (x, 0, z), (3, 9, 3), wood)
    m.cube("table", (-12, 8.5, -11), (24, 2, 22), band(wood, (0,)))
    m.bone("flask", (0, 10, 0))
    for o, s in (((-10, 10.5, -10), (20, 4, 2)), ((-10, 10.5, 8), (20, 4, 2)), ((-10, 10.5, -8), (2, 4, 16)), ((8, 10.5, -8), (2, 4, 16))):
        m.cube("flask", o, s, iron())
    m.bone("sand", (0, 10, 0))
    m.cube("sand", (-8, 10.5, -8), (16, 3, 16), sand)
    m.save()

    m = Model("forge_hearth", 128, 128)
    m.bone("base", (0, 0, 0))
    m.cube("base", (-12, 0, -10), (24, 11, 20), brick)
    for o, s in (((-12, 11, -10), (24, 3, 2)), ((-12, 11, 8), (24, 3, 2)), ((-12, 11, -8), (2, 3, 16)), ((10, 11, -8), (2, 3, 16))):
        m.cube("base", o, s, iron())
    m.cube("base", (-10, 11, -8), (20, 2, 16), coals)
    m.save()

    m = Model("forge_anvil", 128, 64)
    m.bone("anvil", (0, 0, 0))
    m.cube("anvil", (-6, 0, -6), (12, 5, 12), band(wood, (1, -2)))
    dark = iron((84, 86, 98), (40, 40, 50), (150, 154, 168))
    m.cube("anvil", (-6, 5, -4), (12, 2, 8), dark)
    m.cube("anvil", (-3, 7, -3), (6, 3, 6), dark)
    m.cube("anvil", (-8, 10, -6), (16, 5, 12), dark)
    m.cube("anvil", (8, 11, -3), (5, 3, 6), dark)
    m.cube("anvil", (13, 12, -1.5), (3, 2, 3), dark)
    m.cube("anvil", (-11, 12, -4), (3, 3, 8), dark)
    m.save()

    m = Model("forge_trough", 128, 128)
    m.bone("trough", (0, 0, 0))
    m.cube("trough", (-8, 0, -12), (16, 2, 24), wood)
    for o, s in (((-9, 1, -13), (18, 11, 2)), ((-9, 1, 11), (18, 11, 2)), ((-9, 1, -11), (2, 11, 22)), ((7, 1, -11), (2, 11, 22))):
        m.cube("trough", o, s, band(wood, (1, 2, -3)))
    m.save()

    m = Model("forge_rack", 64, 64)
    m.bone("rack", (0, 0, 0))
    for x in (-10, 8):
        m.cube("rack", (x, 0, 3), (2, 26, 2), wood)
    for y in (10, 21):
        m.cube("rack", (-11, y, 2), (22, 2, 2), band(wood, (0,)))
    for i, x in enumerate((-7, -2.5, 2, 6)):
        m.cube("rack", (x, 9 if i % 2 else 11, 0.5), (1, 12, 1), wood)
        m.cube("rack", (x - 1, 21 if i % 2 else 22, -0.5), (3, 3, 4) if i % 2 else (2, 3, 2), iron())
    m.save()

    # What is on the anvil. Painted white, and tinted by however hot it is.
    shapes = {
        "helmet": [((-5, 0, -5), (10, 6, 10)), ((-4, 6, -4), (8, 2, 8)), ((-6, 0, -6), (12, 1, 12))],
        "chestplate": [((-6, 0, -5), (12, 2, 10)), ((-5, 2, -4), (10, 1, 8)), ((-8, 0, -4), (2, 2, 4)), ((6, 0, -4), (2, 2, 4))],
        "leggings": [((-6, 0, -5), (12, 2, 4)), ((-6, 0, -1), (5, 2, 7)), ((1, 0, -1), (5, 2, 7))],
        "boots": [((-6, 0, -2), (4, 2, 7)), ((-6, 2, 2), (4, 4, 3)), ((2, 0, -2), (4, 2, 7)), ((2, 2, 2), (4, 4, 3))],
        "gauntlet": [((-3, 0, -2), (6, 3, 8)), ((-3, 0, -5), (6, 2, 3)), ((-3, 0, -7), (1, 1, 2)), ((-1, 0, -7.5), (1, 1, 3)), ((1, 0, -7), (1, 1, 2)), ((3, 0, -2), (2, 2, 2))],
    }
    for name, cubes in shapes.items():
        m = Model("work_" + name, 64, 64)
        m.bone("work", (0, 0, 0))
        for o, s in cubes:
            m.cube("work", o, s, metal)
        m.save()
    return shapes


def monsters():
    def crust(face, x, y, w, h, rng, cracks=0.16):
        seam = abs(math.sin(x * 0.9 + 1.7 * math.sin(y * 0.6 + w)))
        if seam < cracks and side(face):
            c = lerp(HOT, EMBER, rng.random())
            return {"base": c, "glow": c}
        return {"base": shade(lerp((128, 108, 106), (62, 50, 56), min(1, 0.2 + 0.4 * y / max(1, h) + 0.5 * rng.random())), LIGHT[face])}

    def belly(face, x, y, w, h, rng):
        c = lerp(HOT, (200, 50, 16), min(1, abs(math.sin(x * 1.1 + y * 0.8)) + 0.2 * rng.random()))
        return {"base": c, "glow": c}

    def snout(face, x, y, w, h, rng):
        if face in ("left", "right") and y == 1 and x in ((1, 2) if face == "left" else (w - 3, w - 2)):
            return {"base": HOT, "glow": HOT}
        return crust(face, x, y, w, h, rng, 0.06)

    def teeth(face, x, y, w, h, rng):
        return {"base": shade((210, 196, 176), LIGHT[face])} if (x + y) % 2 else {}
    m = Model("slag_hound", 128, 64)
    m.bone("body", (0, 11, 0))
    m.cube("body", (-4, 8, -8), (8, 7, 15), crust)
    m.cube("body", (-3, 7, -6), (6, 2, 11), belly)
    for i, z in enumerate((-7, -3, 1, 5)):
        m.cube("body", (-2.5, 14.5, z), (5, 3 - i // 2, 3), crust)
    m.bone("head", (0, 13, -8), "body")
    m.cube("head", (-3, 10, -14), (6, 6, 7), snout)
    m.cube("head", (-2, 10, -18), (4, 3, 4), snout)
    m.bone("jaw", (0, 10, -12), "head")
    m.cube("jaw", (-2, 8.5, -17.5), (4, 2, 6), crust)
    m.cube("jaw", (-1.5, 9.5, -17), (3, 2, 4), teeth)
    m.bone("tail", (0, 14, 7), "body")
    m.cube("tail", (-1, 13, 7), (2, 2, 8), crust)
    uv = {}
    for name, x, z in (("fl", 3, -6), ("fr", -3, -6), ("bl", 3, 5), ("br", -3, 5)):
        m.bone("leg_" + name, (x, 10, z), "body")
        uv["leg"] = m.cube("leg_" + name, (x - 1.5, 4, z - 1.5), (3, 7, 3), crust, same_uv=uv.get("leg"))
        m.bone("paw_" + name, (x, 4.5, z), "leg_" + name)
        uv["paw"] = m.cube("paw_" + name, (x - 1, 0, z - 2), (2, 5, 3), crust, same_uv=uv.get("paw"))
    m.save()

    def shell(face, x, y, w, h, rng):
        """Plates of it, with the fire between them."""
        px, py = x % 7, (y + (x // 7 % 2) * 3) % 6
        if (px == 0 or py == 0) and rng.random() < 0.8:
            c = lerp(EMBER, (160, 44, 16), rng.random())
            return {"base": c, "glow": c}
        return {"base": shade(lerp((112, 104, 108), (62, 56, 64), 0.5 * rng.random() + 0.08 * py), LIGHT[face])}

    def hide(face, x, y, w, h, rng):
        return {"base": shade(lerp((128, 92, 72), (78, 54, 46), rng.random()), LIGHT[face])}

    def muzzle(face, x, y, w, h, rng):
        if face in ("left", "right") and y == 2 and x in ((2, 3) if face == "left" else (w - 4, w - 3)):
            return {"base": HOT, "glow": HOT}
        if face == "front" and y == h - 2 and x in (1, w - 2):
            return {"base": (30, 20, 20)}
        return hide(face, x, y, w, h, rng)
    m = Model("kilnback", 256, 128)
    m.bone("body", (0, 12, 0))
    m.cube("body", (-13, 8, -15), (26, 6, 31), hide)
    m.cube("body", (-16, 13, -18), (32, 8, 36), shell)
    m.cube("body", (-12, 21, -13), (24, 6, 26), shell)
    for o, t in (((-8, 27, -9), (16, 3, 3)), ((-8, 27, 6), (16, 3, 3)), ((-8, 27, -6), (3, 3, 12)), ((5, 27, -6), (3, 3, 12))):
        m.cube("body", o, t, shell)
    m.cube("body", (-5, 27, -6), (10, 1.5, 12), belly)
    m.bone("head", (0, 12, -16), "body")
    m.cube("head", (-4, 9, -22), (8, 7, 8), hide)
    m.cube("head", (-5, 9, -30), (10, 8, 9), muzzle)
    m.bone("tail", (0, 11, 16), "body")
    m.cube("tail", (-2, 9, 15), (4, 4, 9), hide)
    uv = {}
    for name, x, z in (("fl", 10, -11), ("fr", -10, -11), ("bl", 10, 11), ("br", -10, 11)):
        m.bone("leg_" + name, (x, 11, z), "body")
        uv["leg"] = m.cube("leg_" + name, (x - 3.5, 0, z - 3.5), (7, 12, 7), hide, same_uv=uv.get("leg"))
    m.save()

    def ash(face, x, y, w, h, rng):
        return {"base": shade(lerp((92, 84, 86), (52, 46, 50), rng.random()), LIGHT[face])}

    def face_(face, x, y, w, h, rng):
        if face == "front" and y in (2, 3) and x in (1, 2, w - 3, w - 2):
            return {"base": HOT, "glow": HOT}
        if face == "up":
            c = lerp(HOT, EMBER, rng.random())
            return {"base": c, "glow": c}
        return ash(face, x, y, w, h, rng)
    m = Model("ashling", 64, 32)
    m.bone("body", (0, 3, 0))
    m.cube("body", (-3.5, 2.5, -3), (7, 6, 6), face_)
    m.bone("flame", (0, 8, 0), "body")
    m.cube("flame", (-1.5, 8, -1.5), (3, 3, 3), belly)
    m.cube("flame", (-0.5, 11, -0.5), (1, 2, 1), belly)
    for name, x in (("right", -3.5), ("left", 3.5)):
        m.bone("arm_" + name, (x, 6.5, 0), "body")
        m.cube("arm_" + name, (x - (1 if x < 0 else 0), 3, -0.5), (1, 4, 1), ash)
        m.bone("leg_" + name, (x * 0.5, 3, 0))
        m.cube("leg_" + name, (x * 0.5 - 1, 0, -1), (2, 3, 2), ash)
    m.save()

    steel = iron((150, 148, 156), (78, 74, 84), (186, 182, 188))

    def rough(face, x, y, w, h, rng):
        """Cast, and never cleaned up afterwards."""
        seam = side(face) and x == w // 2 and face in ("front", "back")
        if seam or rng.random() < 0.02:
            return {"base": EMBER, "glow": EMBER}
        c = steel(face, x, y, w, h, rng)["base"]
        return {"base": lerp(c, (70, 50, 44), 0.5 if rng.random() < 0.12 else 0)}

    def half_face(face, x, y, w, h, rng):
        if face == "front":
            if y == 3 and x in (1, 2):
                return {"base": HOT, "glow": HOT}
            if x >= w // 2 + 1:
                return {"base": shade((96, 92, 100), 0.9 + 0.1 * ((x + y) % 2))}  # she hadn't got to that side
            if y == 6 and 1 <= x <= 3:
                return {"base": (40, 34, 38)}
        return rough(face, x, y, w, h, rng)

    def hollow(face, x, y, w, h, rng):
        if face == "front" and abs(x + 0.5 - w / 2) < 2.6 and 3 <= y <= 8:
            c = lerp(HOT, EMBER, rng.random())
            return {"base": c, "glow": c}
        return rough(face, x, y, w, h, rng)
    m = Model("unfinished", 128, 128)
    m.bone("hips", (0, 17, 0))
    m.cube("hips", (-5, 15, -3), (10, 4, 6), rough)
    m.bone("chest", (0, 19, 0), "hips")
    m.cube("chest", (-7, 19, -4), (14, 13, 8), hollow)
    m.bone("head", (0, 32, 0), "chest")
    m.cube("head", (-4, 32, -4), (8, 8, 7), half_face)
    m.cube("head", (-1, 40, -1), (2, 3, 2), steel)  # where it was poured
    m.bone("arm_right", (-8, 30, 0), "chest")
    m.cube("arm_right", (-13, 21, -3), (6, 11, 6), rough)
    m.bone("fore_right", (-10, 22, 0), "arm_right")
    m.cube("fore_right", (-14, 9, -4), (8, 13, 8), rough)
    m.cube("fore_right", (-15, 4, -5), (10, 6, 10), rough)
    m.bone("arm_left", (8, 30, 0), "chest")
    m.cube("arm_left", (7, 22, -2), (4, 10, 4), rough)
    m.bone("fore_left", (9, 23, 0), "arm_left")
    m.cube("fore_left", (8, 12, -1), (2, 11, 2), steel)  # nothing on it yet
    uv = {}
    for name, x in (("right", -3.5), ("left", 3.5)):
        m.bone("leg_" + name, (x, 16, 0), "hips")
        uv["leg"] = m.cube("leg_" + name, (x - 2.5, 7, -2.5), (5, 10, 5), rough, same_uv=uv.get("leg"))
        m.bone("shin_" + name, (x, 8, 0), "leg_" + name)
        uv["shin"] = m.cube("shin_" + name, (x - 3, 0, -3.5), (6, 8, 7), rough, same_uv=uv.get("shin"))
    m.save()


def first_try():
    """Cast in one go, by somebody who had only ever made shelves. Nobody has taken the sprues off."""
    def hot(x, y, w, h, rng):
        v = 0.5 + 0.5 * math.sin(x * 0.55 + 1.9 * math.sin(y * 0.4 + w)) * math.cos(y * 0.5 + 0.8 * math.sin(x * 0.7))
        return lerp((205, 52, 14), (255, 186, 84), min(1, 0.85 * v + 0.15 * rng.random()))

    def cast(a, b, edge, scale=0.1, seam=True):
        inner = iron(a, b, edge)

        def paint(face, x, y, w, h, rng):
            c = inner(face, x, y, w, h, rng)["base"]
            n = math.sin(x * 0.8 + 2.1 * math.sin(y * 0.45 + h)) * math.sin(y * 0.7 + 1.3 * math.sin(x * 0.35))
            if n > 0.62:
                c = lerp(c, (88, 54, 40), 0.55)  # rust, or sand that never came off
            elif n < -0.9:
                c = lerp(c, (30, 28, 32), 0.5)  # a bubble
            edge_ = 0.45 if min(x, w - 1 - x, y, h - 1 - y) == 0 else 1
            out = {"base": c, "heat": shade(hot(x, y, w, h, rng), edge_ * {"up": 1.1, "front": 0.95, "left": 0.7, "right": 0.7, "back": 0.6, "down": 0.5}[face])}
            if seam and face in ("front", "back") and x == w // 2 and h > 6 and y % 7 != 3:
                out["base"] = lerp(EMBER, HOT, rng.random() * 0.5)
                out["glow"] = shade(out["base"], 0.85)
                out["heat"] = None
            return out
        return paint
    body = cast((150, 146, 154), (92, 88, 98), (190, 186, 192))
    dark = cast((104, 98, 104), (62, 58, 66), (136, 130, 136), seam=False)
    plate = cast((188, 188, 200), (128, 126, 140), (228, 228, 236), seam=False)

    def riveted(face, x, y, w, h, rng):
        o = plate(face, x, y, w, h, rng)
        if side(face) and w > 6 and h > 6:
            if x in (1, w - 2) and y % 4 == 2 or y in (1, h - 2) and x % 4 == 2:
                o["base"] = (214, 212, 220)
            elif x in (0, w - 1) or y in (0, h - 1):
                o["base"] = shade(o["base"], 0.62)
        return o

    def molten(face, x, y, w, h, rng):
        c = lerp((255, 226, 150), (226, 70, 18), min(1, abs(math.sin(x * 0.8 + y * 0.6 + 1.5 * math.sin(y * 0.5))) + 0.15 * rng.random()))
        return {"base": c, "glow": c}

    def poured(face, x, y, w, h, rng):
        """A bar that the metal went in through. It is still hot at the end."""
        if face == "up" or side(face) and y < 2 + (x * 7) % 3:
            c = lerp(HOT, EMBER, rng.random())
            return {"base": c, "glow": c}
        return dark(face, x, y, w, h, rng)

    def face_(face, x, y, w, h, rng):
        o = body(face, x, y, w, h, rng)
        o.pop("glow", None)
        if face == "front":
            if 5 <= y <= 7 and 2 <= x <= 5:  # the one eye she finished
                c = HOT if y == 6 and 3 <= x <= 4 else EMBER
                return {"base": c, "glow": c}
            if y == 6 and 8 <= x <= 11:  # and where the other one was marked out
                return {"base": (30, 26, 30)}
            if y in (10, 11) and 3 <= x <= 10 and (y == 10 or x % 2):
                c = (150, 46, 18)
                return {"base": c, "glow": c}
        return o
    m = Model("first_try", 512, 256)
    m.bone("hips", (0, 30, 0))
    m.cube("hips", (-9, 26, -6), (18, 9, 12), body)
    m.cube("hips", (-10, 31, -7), (20, 3, 14), dark)
    m.bone("body", (0, 34, 0), "hips")
    m.cube("body", (-8, 34, -5), (16, 8, 11), dark)
    m.bone("chest", (0, 41, 0), "body")
    m.cube("chest", (-15, 41, -2), (30, 21, 11), body)
    m.cube("chest", (-15, 41, -9), (6, 21, 7), body)  # either side of a hole
    m.cube("chest", (9, 41, -9), (6, 21, 7), body)
    m.cube("chest", (-9, 57, -9), (18, 5, 7), body)
    m.cube("chest", (-9, 41, -9), (18, 3, 7), body)
    m.bone("core", (0, 50, -5), "chest")
    m.cube("core", (-8.5, 44, -6), (17, 13, 4.5), molten)
    for i in range(3):  # ribs, which is as far as she got with that idea
        m.cube("core", (-8.9, 46 + i * 4, -8), (17.8, 1, 1), dark)
    m.bone("sprues", (0, 58, 6), "chest")
    for x, y, z, t, tall in ((-11, 60, 4, 4, 13), (-4, 61, 6, 3, 19), (3, 60, 5, 4, 15), (9, 60, 4, 3, 9), (-1, 56, 9, 3, 11)):
        m.cube("sprues", (x, y, z), (t, tall, t), poured)
    m.cube("sprues", (-10, 64, 5), (22, 3, 2.4), dark)
    m.bone("plate2", (0, 52, -9), "chest")
    m.cube("plate2", (-10, 42, -11.5), (20, 18, 3), riveted)
    m.cube("plate2", (-3, 46, -13), (6, 9, 2), riveted)
    m.bone("plate0", (17, 60, 0), "chest")
    m.cube("plate0", (11, 57, -8), (15, 7, 16), riveted)
    m.cube("plate0", (14, 63.5, -6), (9, 3, 12), riveted)
    m.bone("head", (0, 62, -3), "chest")
    m.cube("head", (-7, 62, -11), (14, 14, 13), face_)
    m.cube("head", (-5, 60, -9), (10, 3, 9), dark)
    m.bone("jaw", (0, 64, -3), "head")
    m.cube("jaw", (-6, 61, -12), (12, 3, 9), dark)
    m.cube("head", (-2, 76, -5), (4, 8, 4), poured)
    m.bone("plate3", (0, 70, -11), "head")
    m.cube("plate3", (0.5, 63, -12.5), (7, 12, 9), riveted)  # half a helmet
    m.cube("plate3", (0.5, 74.5, -12), (7, 2.5, 14), riveted)
    # The arm that she got wrong, and then gave him a use for.
    m.bone("arm_right", (-16, 59, 1), "chest")
    m.cube("arm_right", (-26, 46, -6), (12, 17, 13), body)
    m.bone("fore_right", (-20, 47, 1), "arm_right")
    m.cube("fore_right", (-26.5, 30, -6.5), (13, 18, 14), dark)
    m.cube("fore_right", (-30, 15, -10), (20, 16, 21), body)
    m.cube("fore_right", (-31, 24, -11), (22, 3, 23), riveted)
    m.cube("fore_right", (-28, 11, -8), (16, 4, 17), dark)
    # And the one that she got right.
    m.bone("arm_left", (17, 59, 1), "chest")
    m.cube("arm_left", (15, 46, -4), (8, 16, 9), body)
    m.bone("fore_left", (19, 47, 1), "arm_left")
    m.cube("fore_left", (15.5, 31, -3.5), (7, 17, 8), plate)
    m.cube("fore_left", (15, 35, -4), (8, 4, 9), riveted)
    m.cube("fore_left", (16, 24, -3), (6, 8, 7), plate)
    m.bone("fingers", (19, 24, -1), "fore_left")
    for z in (-3, -0.5, 2):
        m.cube("fingers", (16, 17, z), (3, 7, 2), plate)
    m.bone("thumb", (21, 26, -3), "fore_left")
    m.cube("thumb", (20, 20, -5), (2.5, 7, 2.5), plate)
    for name, x in (("right", -6), ("left", 6)):
        m.bone("leg_" + name, (x, 29, 0), "hips")
        m.cube("leg_" + name, (x - 5, 14, -5), (10, 15, 10), body if name == "right" else dark)
        m.bone("shin_" + name, (x, 15, 0), "leg_" + name)
        m.cube("shin_" + name, (x - 6, 3, -6), (12, 13, 12), body)
        m.cube("shin_" + name, (x - 7, 0, -9), (14, 4, 16), dark)
    m.bone("plate1", (-6, 22, -5), "leg_right")
    m.cube("plate1", (-12, 13, -7.5), (12, 17, 3), riveted)
    m.cube("plate1", (-13, 15, -7), (3, 13, 11), riveted)
    m.save()


def cinderkin():
    """People, more or less. There isn't much to see under the hoods except for what they have been looking at all their lives."""
    def cloth(a, b, trim=EMBER, hem=0):
        def paint(face, x, y, w, h, rng):
            fold = 0.5 + 0.5 * math.sin(x * 1.9 + 0.6 * math.sin(y * 0.4))
            c = lerp(a, b, min(1, 0.65 * fold + 0.3 * y / max(1, h) + 0.15 * rng.random()))
            if hem and side(face) and y >= h - hem:
                # Scorched, where it drags.
                if rng.random() < 0.3 and y == h - 1:
                    return {"base": trim, "glow": trim}
                c = lerp(c, (26, 20, 20), 0.75)
            return {"base": shade(c, LIGHT[face])}
        return paint

    def trimmed(inner, trim, rows):
        def paint(face, x, y, w, h, rng):
            if side(face) and y in rows:
                c = shade(trim, 0.8 + 0.3 * rng.random())
                return {"base": c}
            return inner(face, x, y, w, h, rng)
        return paint

    def shadow(eyes):
        def paint(face, x, y, w, h, rng):
            if face == "front" and y == eyes and x in (w // 2 - 2, w // 2 + 1):
                return {"base": HOT, "glow": HOT}
            return {"base": shade((34, 24, 24), 0.9 + 0.2 * rng.random())}
        return paint

    def skin(face, x, y, w, h, rng):
        c = lerp((96, 66, 56), (66, 46, 44), rng.random())
        if rng.random() < 0.12:
            return {"base": EMBER, "glow": shade(EMBER, 0.7)}
        return {"base": shade(c, LIGHT[face])}

    def flame(face, x, y, w, h, rng):
        c = lerp(HOT, EMBER, min(1, 0.3 + 0.7 * rng.random()))
        return {"base": c, "glow": c}

    def robe(m, s, a, b, trim, tall, broad, sleeve=None):
        """@param tall how high the shoulders are"""
        main = cloth(a, b, hem=3)
        m.bone("root", (0, 0, 0))
        m.bone("skirt", (0, tall * 0.55, 0), "root")
        m.cube("skirt", (-broad - 1, tall * 0.28, -3.5), (2 * broad + 2, tall * 0.3, 7), cloth(a, b))
        m.cube("skirt", (-broad - 2, 0.2, -4.5), (2 * broad + 4, tall * 0.29, 9), main)
        m.bone("chest", (0, tall * 0.55, 0), "root")
        m.cube("chest", (-broad, tall * 0.55, -2.5), (2 * broad, tall * 0.45, 5), cloth(a, b))
        m.cube("chest", (-broad - 0.4, tall * 0.56, -2.9), (2 * broad + 0.8, 2, 5.8), lambda f, x, y, w, h, r: {"base": shade(lerp(trim, (110, 60, 30), 0.5 * r.random()), LIGHT[f])})
        m.cube("chest", (-1, tall * 0.3, -3.9), (2, tall * 0.5, 1), trimmed(cloth(trim, shade(trim, 0.6)), (240, 190, 90), (1, 5, 9)))
        for name, x in (("right", -broad - 1.5), ("left", broad + 1.5)):
            m.bone("arm_" + name, (x, tall - 1, 0), "chest")
            m.cube("arm_" + name, (x - 1.5, tall - 6, -1.5), (3, 6, 3), cloth(a, b))
            m.bone("fore_" + name, (x, tall - 5.5, 0), "arm_" + name)
            m.cube("fore_" + name, (x - 2, tall - 10.5, -2), (4, 5, 4), trimmed(cloth(a, b), trim, (4,)))
            m.cube("fore_" + name, (x - 1, tall - 12.5, -1), (2, 3, 2), skin)
    # Small, and in somebody else's robes.
    m = Model("cinder_acolyte", 128, 64)
    robe(m, 0, (150, 52, 34), (88, 30, 26), (222, 130, 50), 13, 3, None)
    m.bone("head", (0, 13, 0), "chest")
    m.cube("head", (-3, 13, -2.5), (6, 5, 5), shadow(2))
    hood = cloth((164, 56, 36), (100, 32, 28))
    m.cube("head", (-4, 18, -3.5), (8, 2, 7.5), hood)
    m.cube("head", (-4, 12.5, -3), (1, 6, 7), hood)
    m.cube("head", (3, 12.5, -3), (1, 6, 7), hood)
    m.cube("head", (-4, 12.5, 3), (8, 6, 1), hood)
    m.cube("head", (-2.5, 20, -1.5), (5, 2, 5), hood)
    m.bone("tip", (0, 21, 2), "head")
    m.cube("tip", (-1.5, 20, 2), (3, 2, 4), hood)
    m.cube("tip", (-0.5, 19, 5.5), (1, 2, 2), hood)
    m.save()
    # Somebody has to stand at the door.
    grey = iron((128, 124, 132), (64, 60, 70), (176, 172, 180))
    m = Model("cinder_warden", 128, 128)
    robe(m, 0, (74, 56, 58), (40, 32, 38), (206, 84, 34), 25, 5, None)
    m.cube("chest", (-6, 17, -4), (12, 8, 8), grey)
    for x in (-10, 5):
        m.cube("arm_right" if x < 0 else "arm_left", (x, 22, -3), (5, 4, 6), grey)
    m.bone("head", (0, 25, 0), "chest")
    m.cube("head", (-3.5, 25, -3.5), (7, 8, 7), shadow(3))

    def mask(face, x, y, w, h, rng):
        if face == "front" and (y == 3 and x not in (0, 4, w - 1) or y > 5 and x % 2 == 1):
            return {}
        return grey(face, x, y, w, h, rng)
    m.cube("head", (-4.5, 25, -4.5), (9, 9, 9), mask)
    m.cube("head", (-1, 34, -4), (2, 2, 9), cloth((206, 84, 34), (140, 40, 22)))
    m.bone("hammer", (-6.5, 13.5, 0), "fore_right")
    m.cube("hammer", (-7, 13, -14), (1.5, 1.5, 24), wood)
    m.cube("hammer", (-9.5, 10.5, -19), (6, 7, 6), iron((84, 80, 90), (40, 38, 48), (130, 126, 136)))
    m.cube("hammer", (-9, 11, -20), (5, 6, 1), flame)
    m.save()
    # The one who remembers how it is done.
    m = Model("cinderwright", 128, 128)
    robe(m, 0, (196, 170, 138), (128, 98, 78), (226, 92, 30), 23, 4, None)
    m.cube("chest", (-5.5, 20, -4), (11, 4, 8), cloth((168, 44, 28), (100, 26, 22)))
    m.bone("head", (0, 23, 0), "chest")
    m.cube("head", (-3.5, 23, -3.5), (7, 7, 7), shadow(3))

    def beard(face, x, y, w, h, rng):
        c = lerp((90, 84, 86), (46, 42, 46), rng.random())
        if y >= h - 2 and rng.random() < 0.6:
            return {"base": EMBER, "glow": EMBER}
        return {"base": shade(c, LIGHT[face])}
    m.cube("head", (-2.5, 16, -4.2), (5, 9, 2), beard)
    hood = cloth((180, 50, 30), (112, 30, 24))
    m.cube("head", (-4.5, 29, -4), (9, 2, 9), hood)
    m.cube("head", (-4.5, 22.5, -3), (1, 7, 8), hood)
    m.cube("head", (3.5, 22.5, -3), (1, 7, 8), hood)
    m.cube("head", (-4.5, 22.5, 4), (9, 7, 1), hood)
    gold = iron((214, 168, 80), (140, 96, 44), (250, 222, 140))
    m.cube("head", (-5, 30.5, -4.5), (10, 1.5, 10), gold)
    m.bone("crown", (0, 32, 0), "head")
    for x, z, t in ((-5, -4.5, 4), (-0.5, -4.5, 6), (4, -4.5, 4), (-5, 4.5, 3), (4, 4.5, 3)):
        m.cube("crown", (x, 32, z), (1, t, 1), flame)
    m.bone("staff", (-5.5, 11, 0), "fore_right")
    m.cube("staff", (-6, 0, -0.5), (1, 30, 1), wood)
    for x in (-8, -4.5):
        m.cube("staff", (x, 29, -0.5), (1, 6, 1), gold)
    m.cube("staff", (-7.5, 28.5, -0.5), (4, 1, 1), gold)
    m.cube("staff", (-7, 30.5, -1.5), (3, 3, 3), flame)
    m.save()


def plants():
    """Nobody waters them."""
    def leaf(im, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            im.putpixel((x, y), (*[max(0, min(255, int(v))) for v in c], 255))
    rng = random.Random(12)
    grass, bloom, reed = (Image.new("RGBA", (16, 16)) for _ in range(3))
    for i in range(9):
        x0, tall, lean = 1 + i * 1.7, rng.randrange(5, 12), rng.uniform(-0.28, 0.28)
        for h in range(tall):
            k = h / tall
            leaf(grass, int(x0 + lean * h * (1 + k)), 15 - h, lerp((58, 44, 46), (232, 110, 44), k ** 2.2))
    for h in range(9):
        leaf(bloom, 7 + (h > 5), 15 - h, lerp((58, 40, 40), (120, 66, 44), h / 9))
    for x, y in ((6, 13), (5, 12), (9, 11), (10, 10), (11, 10)):
        leaf(bloom, x, y, (110, 60, 46))
    for x in range(16):
        for y in range(8):
            d, a = math.hypot(x - 7.5, y - 4), math.atan2(y - 4, x - 7.5)
            edge = 3.1 + 1.1 * math.cos(a * 5 + 0.6)
            if d < edge:
                leaf(bloom, x, y, lerp((255, 244, 190), (236, 70, 30), min(1, d / 3.6)))
    for x0, tall in ((4, 13), (8, 15), (11, 10), (6, 8)):
        for h in range(tall):
            c = lerp((196, 88, 40), (255, 222, 150), h / tall)
            leaf(reed, x0 + (h > tall * 0.6), 15 - h, shade(c, 0.85 + 0.2 * (h % 3 == 0)))
        for d in (-1, 0, 1):
            leaf(reed, x0 + 1 + d, 15 - tall, (255, 236, 180))
    for n, im in (("cinder_grass", grass), ("ember_bloom", bloom), ("glass_reed", reed)):
        im.save(out("textures/block", n + ".png"))
        json.dump({"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": "projectmagus:block/" + n}}, open(out("models/block", n + ".json"), "w"), indent="\t")
        json.dump({"variants": {"": {"model": "projectmagus:block/" + n}}}, open(out("blockstates", n + ".json"), "w"), indent="\t")
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "projectmagus:block/" + n}}, open(out("models/item", n + ".json"), "w"), indent="\t")
        item(n, {"type": "minecraft:model", "model": "projectmagus:item/" + n})


# ---------------------------------------------------------------- flat pictures

def pixel(name, rows, colours, folder="textures/item"):
    im = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, c in enumerate(row.ljust(16, ".")[:16]):
            if c != ".":
                im.putpixel((x, y), (*colours[c], 255))
    im.save(out(folder, name + ".png"))


def item(name, model):
    json.dump({"model": model}, open(out("items", name + ".json"), "w"), indent="\t")


def flat(name):
    json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "projectmagus:item/" + name}}, open(out("models/item", name + ".json"), "w"), indent="\t")
    item(name, {"type": "minecraft:model", "model": "projectmagus:item/" + name})


STEEL = {"a": (176, 178, 190), "b": (122, 122, 136), "c": (78, 76, 90), "d": (44, 42, 54), "o": (255, 138, 44), "y": (255, 214, 120), "r": (184, 62, 22)}


def icons():
    pixel("raw_kilnsteel", ["................", "................", ".....bbab.......", "...bbaabcbb.....", "..baabcoobab....", "..bacbyoocbab...", ".bbcooccbbcab...", ".bccbccaabboc...", ".cbccoabbcoyc...", ".cccbooccbboc...", "..ccdcybccccd...", "..ddccdoccdd....", "....dddcddd.....", "................"], STEEL)
    pixel("everember", ["................", ".......y........", "......yy..o.....", "..o...yoy.o.....", "......ooyo......", ".....oroyyo.....", "....orrooyyo....", "...orrdrooyo....", "...rrddrryoo....", "...rddcddroo....", "...rdcccdroor...", "....rddddrrr....", ".....rrrrrr.....", "................"], STEEL)
    s = {"a": (176, 134, 92), "b": (138, 100, 68), "c": (100, 72, 50), "d": (70, 48, 34)}
    pixel("casting_sand", ["................", "................", "................", "................", ".......a........", "......aba.......", ".....aabba......", "....aababbb.....", "...aabbabbcb....", "..aababbbbbcc...", "..abbabbcbbccc..", ".abbabbbbcbcbcc.", ".bbcbbcbccbccdd.", "..ccdccddcdddd.."], s)
    pixel("kilnsteel_helmet", ["................", "................", "....bbbbbbbb....", "...baaaaaaabc...", "..baaabbbbaabc..", "..baabboobbabc..", "..baabboobbabc..", "..babbbyybbbbc..", "..bbcddyyddccc..", "..bbcddoodddcc..", "..bbcdd..dddcc..", "..bccd....dccc..", "..ccd......dcd..", "................"], STEEL)
    pixel("kilnsteel_chestplate", ["................", "..bab......bac..", ".baabc....baabc.", ".babbbbbbbbbabc.", ".bbcbaaaaabbcbc.", ".dd.baabbaabc.dd", "....bababbabc...", "....babooybbc...", "....bbooyyobc...", "....babooybbc...", "....bbabbbbcc...", "....cbbbbbccc...", "....ccobbocdd...", ".....dddddddd..."], STEEL)
    pixel("kilnsteel_leggings", ["................", "...bbbbbbbbbb...", "...baaooooaac...", "...baabbbbabc...", "...babbccbbac...", "...bab.dd.bac...", "...bab....bac...", "...bbo....obc...", "...bab....bac...", "...bab....bac...", "...bbo....obc...", "...bbc....bcc...", "...ccd....ccd...", "................"], STEEL)
    pixel("kilnsteel_boots", ["................", "................", "................", "...bab....bac...", "...bab....bac...", "...bbo....obc...", "...bab....bac...", "...bab....bac...", "..bbabb..bbabc..", ".baaabb..bbaabc.", ".babbbo..obbbbc.", ".ccccdd..ddcccd.", "................"], STEEL)
    pixel("kilnsteel_gauntlet", ["................", "...ba.ba........", "...bb.bb.ba.....", "...bb.bb.bb.....", "...babbabbb.....", "..bbaaaaabb.....", "bbcbabboabb.....", "babbabooybc.....", ".bbcbaboobc.....", "..ccbbbbbcc.....", "....bbabcc......", "...baaaaabc.....", "...boooooyc.....", "...bbbbbbcc.....", "....cccddd......"], STEEL)
    p = {"a": (206, 176, 128), "b": (178, 146, 100), "c": (132, 100, 66), "d": (66, 44, 34), "r": (196, 54, 30), "o": (255, 140, 50), "k": (34, 24, 22)}
    pixel("scorched_map", ["................", "..kd.ddd........", ".kbaabbadddk....", ".dabbaaaabbad...", "..abdbabaabbad..", ".dbaadbbaabaad..", ".dabbadabrbrbd..", ".dbaabbdaarabd..", "..aabaabdrbrad..", ".dbbaabaaabbad..", ".daabbaabbaabk..", ".kbbaaabbaabo...", "..dbabbaabkok...", "...ddddbako.....", ".......dk.......", "................"], p)
    pixel("first_heart", ["................", "................", "...bb....bbb....", "..baab..baabc...", ".baoooabaoobbc..", ".baoyyobooyobc..", ".bboyyyoyyyobc..", ".bcooyyyyyoocc..", "..bcooyyyoocc...", "..ccbooyoobcd...", "...ccbooobcd....", "....ccbobcd.....", ".....ccbcd......", "......ccd.......", ".......d........", "................"], STEEL)
    pixel("kiln_seal", ["................", ".....bbbbbb.....", "...bbaaaaaabb...", "..baaccccccabb..", "..bacdoooodcab..", ".baadoyddyodcab.", ".bacoydrrdyocbb.", ".bacoydryrdocbb.", ".bacoddrrddocbb.", ".bacdoyddyodcbb.", "..bacdoooodcbc..", "..bbaccccccbcc..", "...bbbaabbbcc...", ".....bccccc.....", "................"], STEEL)
    pixel("first_hand", ["................", "..ab.ab.ab......", "..ab.ab.ab......", "..ab.ab.ab.ab...", "..oo.oo.oo.ab...", "..ab.ab.ab.ab...", "..aababaab.oo...", "..aaaaaaab.ab...", "..abooooabbab...", "..aboyyobaab....", "..aboyyobab.....", "..abooooab......", "...abbbbb.......", "...oooooo.......", "...abbbbc.......", "...bbbbcc......."], STEEL)
    paper = {"a": (232, 214, 172), "b": (208, 184, 138), "c": (160, 128, 88), "i": (92, 70, 58), "k": (40, 30, 28), "o": (226, 100, 40)}
    pixel("torn_page", ["................", "...aaaaaaaab....", "...aiiaiiiab....", "...aaaaaaaabb...", "...aiiiiaiibb...", "...aaaaaaaabc...", "...aiiaiiiibc...", "...baaaaaaabc...", "...biiiaiiabc...", "...bbaaaaabcc...", "...biiaiiiab....", "...bbaabaabb....", "...bb.ab.bb.....", "....b..b..b.....", "................"], paper)
    pixel("sooty_page", ["................", "....kbaaaab.....", "...kaiiaiiab....", "...baaaaaaabk...", "...biiiaiiibk...", "...baaaaaabck...", "...kiiaiiabck...", "...kbaaaabbco...", "...kbiiaiibk....", "..okbbaabbk.....", "...kkbiabko.....", "....okbbk.......", ".....kkko.......", "......o.........", "................"], paper)
    for n in ("torn_page", "sooty_page", "first_heart", "kiln_seal", "first_hand", "scorched_map", "raw_kilnsteel", "everember", "casting_sand", *("kilnsteel_" + p for p in ("helmet", "chestplate", "leggings", "boots", "gauntlet"))):
        flat(n)


def blocks():
    rng = random.Random(3)
    ore, bed = Image.new("RGBA", (16, 16)), Image.new("RGBA", (16, 16))
    spots = [(4, 4, 2.3), (11, 6, 2.6), (6, 11, 2.5), (13, 13, 1.8)]
    for x in range(16):
        for y in range(16):
            c = lerp((52, 44, 50), (28, 24, 30), rng.random())
            d = min(math.hypot(x - a, y - b) / r for a, b, r in spots)
            if d < 1:
                c = lerp((196, 196, 208), (112, 110, 126), min(1, d + 0.3 * rng.random()))
            elif d < 1.4:
                c = lerp(EMBER, (150, 50, 20), rng.random())
            ore.putpixel((x, y), (*c, 255))
            bed.putpixel((x, y), (*lerp((132, 98, 66), (92, 64, 46), rng.random() * 0.8 + 0.2 * ((x + y * 3) % 5 == 0)), 255))
    ore.save(out("textures/block", "kilnsteel_ore.png"))
    bed.save(out("textures/block", "casting_sand_bed.png"))
    dark = Image.new("RGBA", (16, 16), (50, 46, 54, 255))
    dark.save(out("textures/block", "forge_station.png"))
    for n in ("kilnsteel_ore", "casting_sand_bed"):
        json.dump({"parent": "minecraft:block/cube_all", "textures": {"all": "projectmagus:block/" + n}}, open(out("models/block", n + ".json"), "w"), indent="\t")
        json.dump({"variants": {"": {"model": "projectmagus:block/" + n}}}, open(out("blockstates", n + ".json"), "w"), indent="\t")
    item("kilnsteel_ore", {"type": "minecraft:model", "model": "projectmagus:block/kilnsteel_ore"})
    json.dump({"textures": {"particle": "projectmagus:block/forge_station"}, "elements": []}, open(out("models/block", "forge_station.json"), "w"), indent="\t")
    for n in ("crucible", "wheel", "bellows", "mould", "hearth", "anvil", "trough", "rack", "door"):
        json.dump({"variants": {"": {"model": "projectmagus:block/forge_station"}}}, open(out("blockstates", "forge_" + n + ".json"), "w"), indent="\t")


def worn():
    """What the set looks like on somebody: overlapping plates, with the seams still hot."""
    def suit(name, boxes):
        im = Image.new("RGBA", (64, 32))
        rng = random.Random(name)
        for (u, v, w, h, d), part in boxes:
            faces = dict(up=(u + d, v, w, d), down=(u + d + w, v, w, d), right=(u, v + d, d, h), front=(u + d, v + d, w, h), left=(u + d + w, v + d, d, h), back=(u + 2 * d + w, v + d, w, h))
            for face, (x0, y0, fw, fh) in faces.items():
                for x in range(fw):
                    for y in range(fh):
                        c = lerp((118, 118, 132), (58, 56, 70), min(1, 0.1 + 0.55 * (y % 4) / 3 + 0.3 * rng.random()))
                        if y % 4 == 3 and side(face) and part != "head":
                            c = lerp((40, 38, 48), EMBER, 0.75 if rng.random() < 0.28 else 0)
                        if y % 4 == 0 and side(face):
                            c = lerp(c, (176, 178, 192), 0.5)
                        if part == "head":
                            if face == "front" and y in (4, 5) and 1 <= x <= 6 and x not in (3, 4):
                                continue  # to see out of
                            if face == "front" and y >= 6 and x in (3, 4) or face == "down":
                                continue
                            if face in ("front", "back", "up") and x in (3, 4) and not (face == "front" and y > 3):
                                c = lerp(EMBER, HOT, rng.random())
                        if part == "chest" and face == "front":
                            r = math.hypot(x + 0.5 - 4, (y + 0.5 - 4) * 0.9)
                            if r < 1.7:
                                c = lerp(HOT, EMBER, r / 2)
                            elif r < 2.5:
                                c = (44, 42, 54)
                        if part == "boot" and y < 7:
                            continue
                        if part == "leg" and y > 9:
                            continue
                        im.putpixel((x0 + x, y0 + y), (*[int(max(0, min(255, k * (LIGHT[face] * 0.6 + 0.4)))) for k in c], 255))
        return im
    main = suit("worn", [((0, 0, 8, 8, 8), "head"), ((16, 16, 8, 12, 4), "chest"), ((40, 16, 4, 12, 4), "arm"), ((0, 16, 4, 12, 4), "boot")])
    main.save(out("textures/entity/equipment/humanoid", "kilnsteel.png"))
    legs = suit("legs", [((16, 16, 8, 12, 4), "waist"), ((0, 16, 4, 12, 4), "leg")])
    legs.save(out("textures/entity/equipment/humanoid_leggings", "kilnsteel.png"))
    layer = [{"texture": "projectmagus:kilnsteel"}]
    json.dump({"layers": {"humanoid": layer, "humanoid_leggings": layer}}, open(out("equipment", "kilnsteel.json"), "w"), indent="\t")


# ---------------------------------------------------------------- things held in the hand

HEATS = [((74, 66, 72), (44, 38, 44), 0), ((176, 44, 22), (104, 22, 18), 6), ((255, 120, 32), (212, 62, 16), 12), ((255, 206, 92), (255, 150, 40), 15), ((255, 250, 222), (255, 224, 140), 15)]


def held(shapes):
    rng = random.Random(5)
    for i, (a, b, _) in enumerate(HEATS):
        im = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                im.putpixel((x, y), (*lerp(a, b, min(1, rng.random() * 0.8 + (0.3 if min(x, y, 15 - x, 15 - y) == 0 else 0))), 255))
        im.save(out("textures/item", f"heat_{i}.png"))
    for n, paint in (("tool_iron", iron((172, 174, 186), (104, 102, 116), (214, 214, 224))), ("tool_wood", wood), ("tool_clay", iron((120, 104, 98), (66, 54, 54), (150, 132, 120)))):
        im = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                im.putpixel((x, y), (*[int(v) for v in paint("front", x, y, 16, 16, rng)["base"]], 255))
        im.save(out("textures/item", n + ".png"))

    def box(o, s, tex, glow=0):
        face = lambda w, h: {"uv": [0, 0, max(1, min(16, w)), max(1, min(16, h))], "texture": tex}
        e = {"from": [round(v, 2) for v in o], "to": [round(a + b, 2) for a, b in zip(o, s)], "faces": {"north": face(s[0], s[1]), "south": face(s[0], s[1]), "east": face(s[2], s[1]), "west": face(s[2], s[1]), "up": face(s[0], s[2]), "down": face(s[0], s[2])}}
        if glow:
            e["light_emission"] = glow
            e["shade"] = False
        return e
    # Upright in the fist, the way that any other tool is held.
    display = {
        "thirdperson_righthand": {"rotation": [28, 90, 0], "translation": [0, 5.5, 1.5], "scale": [0.9, 0.9, 0.9]},
        "thirdperson_lefthand": {"rotation": [28, 90, 0], "translation": [0, 5.5, 1.5], "scale": [0.9, 0.9, 0.9]},
        "firstperson_righthand": {"rotation": [-10, 80, 12], "translation": [1.6, 1.6, -1.4], "scale": [0.55, 0.55, 0.55]},
        "firstperson_lefthand": {"rotation": [-10, 80, 12], "translation": [1.6, 1.6, -1.4], "scale": [0.55, 0.55, 0.55]},
        "gui": {"rotation": [20, 0, -45], "translation": [-1, -1.5, 0], "scale": [0.62, 0.62, 0.62]},
        "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]}, "fixed": {"rotation": [0, 0, -45], "scale": [0.7, 0.7, 0.7]}}
    textures = {"iron": "projectmagus:item/tool_iron", "wood": "projectmagus:item/tool_wood", "clay": "projectmagus:item/tool_clay", "particle": "projectmagus:item/tool_iron"}

    def tongs(open_):
        o = open_
        return [box((6.2 - o * 0.4, -5, 7.5), (1, 14, 1), "#iron"), box((8.8 + o * 0.4, -5, 7.5), (1, 14, 1), "#iron"), box((7, 8, 7), (2, 2, 2), "#iron"),
                box((6.8 - o, 9.5, 7.5), (1, 6, 1), "#iron"), box((8.2 + o, 9.5, 7.5), (1, 6, 1), "#iron"), box((7 - o, 15, 7), (1.2, 2, 2), "#iron"), box((7.8 + o, 15, 7), (1.2, 2, 2), "#iron")]

    def model(name, elements, heat=None):
        t = dict(textures)
        if heat is not None:
            t["hot"] = f"projectmagus:item/heat_{heat}"
        json.dump({"textures": t, "elements": elements, "display": display}, open(out("models/item", name + ".json"), "w"), indent="\t")
    model("tongs", tongs(0.2))
    entries = []
    for p, (name, cubes) in enumerate(shapes.items()):
        for h, (_, _, glow) in enumerate(HEATS):
            # Gripped by the near edge, and seen from above.
            lump = [box((8 + o[0] * 0.6, 20 + o[2] * 0.6, 8 - 0.5 + o[1] * 0.6 - 1), (s[0] * 0.6, s[2] * 0.6, s[1] * 0.6), "#hot", glow) for o, s in cubes]
            model(f"tongs_{name}_{h}", tongs(0.6) + lump, h)
            entries.append({"threshold": 1 + p * 5 + h, "model": {"type": "minecraft:model", "model": f"projectmagus:item/tongs_{name}_{h}"}})
    item("tongs", {"type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0, "entries": entries, "fallback": {"type": "minecraft:model", "model": "projectmagus:item/tongs"}})
    model("smiths_hammer", [box((7.2, -3, 7.2), (1.6, 17, 1.6), "#wood"), box((4, 13, 6), (8, 4.5, 4), "#iron"), box((3, 13.5, 6.5), (1, 3.5, 3), "#iron"), box((12, 14, 6.5), (1.5, 2.5, 3), "#iron")])
    # Round the forearm. The hand ends at z = 8, and the arm goes back from there.
    display = {"thirdperson_righthand": {}, "thirdperson_lefthand": {}, "firstperson_righthand": {"translation": [0, -40, 0], "scale": [0.01, 0.01, 0.01]}, "firstperson_lefthand": {"translation": [0, -40, 0], "scale": [0.01, 0.01, 0.01]}}
    model("gauntlet_worn", [box((5.5, 3.5, 7.4), (5, 5, 4.2), "#iron"), box((5.1, 3.1, 11.6), (5.8, 5.8, 1), "#hot", 12), box((5.3, 3.3, 12.6), (5.4, 5.4, 3), "#iron"), box((4.8, 2.8, 15.6), (6.4, 6.4, 1.2), "#iron"), box((6, 8.5, 8), (1, 0.8, 3), "#iron"), box((9, 8.5, 8), (1, 0.8, 3), "#iron"), box((7.2, 8.5, 9), (1.6, 1, 1.6), "#hot", 15)], 3)
    item("kilnsteel_gauntlet", {"type": "minecraft:select", "property": "minecraft:display_context", "cases": [{"when": ["gui", "ground", "fixed", "on_shelf"], "model": {"type": "minecraft:model", "model": "projectmagus:item/kilnsteel_gauntlet"}}], "fallback": {"type": "minecraft:model", "model": "projectmagus:item/gauntlet_worn"}})
    item("first_hand", {"type": "minecraft:select", "property": "minecraft:display_context", "cases": [{"when": ["gui", "ground", "fixed", "on_shelf"], "model": {"type": "minecraft:model", "model": "projectmagus:item/first_hand"}}], "fallback": {"type": "minecraft:model", "model": "projectmagus:item/gauntlet_worn"}})
    item("smiths_hammer", {"type": "minecraft:model", "model": "projectmagus:item/smiths_hammer"})


def puddle():
    """Metal that has got out: round, more or less."""
    hot = np.asarray(Image.open(out("textures/fx", "molten.png")).convert("RGBA").resize((128, 128))).astype(float)
    y, x = np.mgrid[0:128, 0:128]
    dx, dy = (x - 63.5) / 64, (y - 63.5) / 64
    a = np.arctan2(dy, dx)
    edge = 0.83 + 0.07 * np.sin(a * 3 + 1) + 0.05 * np.sin(a * 5 + 2.2) + 0.03 * np.sin(a * 9)
    far = np.hypot(dx, dy) / edge
    skin = np.clip((far - 0.72) / 0.24, 0, 1)[..., None]
    hot[..., :3] = hot[..., :3] * (1 - skin) + np.array([70, 26, 16]) * skin
    hot[..., 3] = 255 * np.clip((1 - far) * 14, 0, 1)
    Image.fromarray(hot.astype(np.uint8)).save(out("textures/fx", "molten_pool.png"))


def marks(shapes):
    """What each piece looks like pressed into sand, seen from above."""
    for name, cubes in shapes.items():
        im = Image.new("L", (64, 64))
        px = im.load()
        for o, s in cubes:
            for x in range(64):
                for y in range(64):
                    u, v = (x + 0.5) / 4 - 8, (y + 0.5) / 4 - 8
                    if o[0] <= u <= o[0] + s[0] and o[2] <= v <= o[2] + s[2]:
                        px[x, y] = 255
        for y in range(0, 8):  # the way in
            for x in range(29, 35):
                px[x, y + 2] = 255
        rgba = Image.new("RGBA", (64, 64), (255, 255, 255, 0))
        rgba.putalpha(im)
        rgba.save(out("textures/fx", "cast_" + name + ".png"))
        hot = Image.open(out("textures/fx", "molten.png")).convert("RGBA")
        hot.putalpha(im)
        hot.save(out("textures/fx", "cast_" + name + "_hot.png"))


def tile(size, cells, seed):
    """Noise that carries on over its own edges."""
    return fbm(size, cells, seed)


def heavens():
    """Molten metal, and the sky, which has a good deal of it in."""
    # A skin that keeps breaking up, with the hot metal showing between the pieces. Kept to big pixels, like everything else.
    n = 64
    warp = tile(n, 4, 31), tile(n, 4, 37)
    ix, iy = np.meshgrid(np.arange(n), np.arange(n))
    a = tile(n, 4, 41)[(iy + (warp[0] * 26).astype(int)) % n, (ix + (warp[1] * 26).astype(int)) % n]
    b = tile(n, 8, 47)[(iy + (warp[1] * 18).astype(int)) % n, (ix + (warp[0] * 18).astype(int)) % n]
    ridge = 1 - np.clip(np.abs(a - 0.47) * 9, 0, 1)
    ridge = np.clip(ridge + 0.55 * (1 - np.clip(np.abs(b - 0.5) * 10, 0, 1)), 0, 1)
    ramp = [(150, 34, 8), (214, 66, 12), (250, 122, 22), (255, 178, 52), (255, 226, 120), (255, 250, 214)]
    steps = np.clip((0.12 + 0.3 * b + 0.72 * ridge ** 1.4) * 5.99, 0, 5).astype(int)
    im = np.zeros((n, n, 4), np.uint8)
    im[..., :3] = np.array(ramp, np.uint8)[steps]
    im[..., 3] = 255
    Image.fromarray(im).save(out("textures/fx", "molten.png"))
    im[..., 3] = (255 * np.clip(ridge * 1.5 - 0.5, 0, 1)).astype(np.uint8)
    Image.fromarray(im).save(out("textures/fx", "molten_veins.png"))

    # Smoke that is lit from underneath.
    n = 256
    c = tile(n, 5, 61) * 0.65 + tile(n, 11, 67) * 0.35
    c = np.clip((c - 0.42) * 4.2, 0, 1)
    under = np.clip(c - np.roll(c, -7, 0), 0, 1)
    im = np.zeros((n, n, 4), np.uint8)
    im[..., :3] = 255
    fade = np.clip(np.arange(n) / n * 3, 0, 1) * np.clip((n - np.arange(n)) / n * 3, 0, 1)
    im[..., 3] = (255 * c * fade[:, None]).astype(np.uint8)
    Image.fromarray(im).save(out("textures/fx", "kiln_smoke.png"))
    im[..., 3] = (255 * np.clip(under * 2.6, 0, 1) * fade[:, None]).astype(np.uint8)
    Image.fromarray(im).save(out("textures/fx", "kiln_underlight.png"))

    # The sun that she was making. It never got as far as being lit properly.
    n = 256
    y, x = np.mgrid[0:n, 0:n]
    u, v = (x + 0.5) / n * 2 - 1, (y + 0.5) / n * 2 - 1
    r = np.hypot(u, v) / 0.94
    z = np.sqrt(np.clip(1 - r * r, 0, 1))
    k = 0.5 / (0.55 + z)
    sx, sy = ((u * k * 1.3 + 0.5) * n).astype(int) % n, ((v * k * 1.3 + 0.5) * n).astype(int) % n
    f = (tile(n, 6, 71) * 0.7 + tile(n, 13, 73) * 0.3)[sy, sx]
    g = tile(n, 9, 79)[sy, sx]
    crack = np.clip(1 - np.abs(f - 0.5) * 20, 0, 1) + 0.7 * np.clip(1 - np.abs(g - 0.47) * 26, 0, 1)
    hole = np.clip((f - 0.6) * 9, 0, 1)  # where the plates were never put on
    mask = np.clip((1 - r) * 40, 0, 1)
    im = np.zeros((n, n, 4), np.uint8)
    body = (0.35 + 0.65 * z)[..., None] * (np.array([92, 58, 50]) * (0.7 + 0.6 * g)[..., None])
    im[..., :3] = np.clip(body, 0, 255)
    im[..., 3] = 255 * mask
    Image.fromarray(im).save(out("textures/fx", "cold_sun.png"))
    heat = np.clip(crack + hole * 1.2, 0, 1) * mask * (0.45 + 0.55 * z)
    im[..., :3] = np.clip(np.array([255, 120, 36])[None, None] + np.array([0, 110, 150])[None, None] * (hole * 0.9 + crack * 0.25)[..., None], 0, 255)
    im[..., 3] = 255 * heat
    Image.fromarray(im).save(out("textures/fx", "cold_sun_fire.png"))


EGGS = {"slag_hound": ((58, 46, 50), (255, 138, 44)), "unfinished": ((134, 132, 146), (214, 96, 40)), "kilnback": ((108, 78, 64), (255, 130, 44)), "ashling": ((84, 76, 80), (255, 216, 120)), "noctharoth": ((22, 16, 34), (126, 70, 190)), "arch_duke": ((92, 18, 22), (255, 170, 60)), "michael": ((236, 232, 220), (244, 196, 88)), "first_try": ((146, 144, 156), (255, 138, 44)), "cinder_acolyte": ((150, 52, 34), (255, 204, 110)), "cinder_warden": ((74, 60, 66), (206, 84, 34)), "cinderwright": ((196, 170, 138), (180, 50, 30))}


def eggs():
    shape = ["......####......", ".....######.....", "....########....", "...##########...", "...##########...", "..############..", "..############..", "..############..", "..############..", "..############..", "..############..", "...##########...", "...##########...", "....########....", "......####......"]
    for i, (name, (a, b)) in enumerate(EGGS.items()):
        rng = random.Random(90 + i)
        im = Image.new("RGBA", (16, 16))
        for y, row in enumerate(shape):
            for x, c in enumerate(row):
                if c == "#":
                    edge = row[x - 1] == "." or (x + 1 < 16 and row[x + 1] == ".") or y in (0, 14)
                    im.putpixel((x, y), (*[int(v) for v in shade(a, 0.62 if edge else 1.16 - 0.03 * (x + y) + 0.1 * rng.random())], 255))
        for _ in range(7):
            x, y = rng.randrange(4, 11), rng.randrange(2, 12)
            for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1))[:rng.randrange(2, 5)]:
                im.putpixel((x + dx, y + dy), (*[int(v) for v in shade(b, 0.85 + 0.3 * rng.random())], 255))
        im.save(out("textures/item", name + "_spawn_egg.png"))
        flat(name + "_spawn_egg")


def build():
    heavens()
    eggs()
    shapes = stations()
    monsters()
    first_try()
    cinderkin()
    plants()
    icons()
    blocks()
    worn()
    held(shapes)
    marks(shapes)
    puddle()


if __name__ == "__main__":
    build()
    print("kiln done")
