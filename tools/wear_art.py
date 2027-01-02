"""The shadow whale, everything to wear that isn't kilnsteel, and everything to eat, drink or throw.

Run by tools/art.py, or by itself: cd tools && python3 wear_art.py
"""
import json, math, random
import numpy as np
from PIL import Image
from art import Model, fbm, lerp, out, shade
import kiln_art
from kiln_art import LIGHT, flat, item, pixel, side
from gloam_art import cloth, fur, lit, plain

SKY, DUST = fbm(256, 7, 501), fbm(256, 19, 502)


def space(bright=1.0):
    """Night, a long way from anywhere. Different on every face, so that no two bits of it match."""
    def paint(face, x, y, w, h, rng):
        o = {"up": 0, "down": 40, "left": 90, "right": 130, "front": 180, "back": 215}[face] + w * 3
        a, b = SKY[(y * 2 + o) % 256, (x * 2 + o) % 256], DUST[(y * 2 + o) % 256, (x * 2 + o * 2) % 256]
        k = max(0, min(1, (0.7 * a + 0.3 * b - 0.34) * 3))
        c = lerp((12, 8, 30), (84, 44, 158), k)
        c = lerp(c, (64, 150, 200), max(0, min(1, (b - 0.56) * 4)) * k)
        c = lerp(c, (236, 130, 200), max(0, min(1, (a - 0.68) * 5)) * 0.6)
        r = rng.random()
        if r < 0.022:
            s = (255, 255, 255) if r < 0.01 else (190, 214, 255) if r < 0.017 else (255, 220, 170)
            return {"base": s, "glow": s}
        return {"base": shade(c, 0.9), "glow": shade(c, 0.62 * bright)}
    return paint


def hide(face, x, y, w, h, rng):
    """Plates, as black as anything gets, and a line of light where each of them stops."""
    edge = min(x, w - 1 - x, y, h - 1 - y)
    n = SKY[(y * 3 + w) % 256, (x * 3 + h) % 256]
    c = lerp((34, 30, 54), (16, 14, 30), min(1, n * 1.2))
    if edge == 0:
        c = lerp(c, (96, 86, 150), 0.6)
    elif edge == 1:
        c = lerp(c, (60, 54, 100), 0.5)
    crack = abs(math.sin(x * 0.31 + 2.2 * n + y * 0.07) + math.cos(y * 0.27 + 3 * n)) < 0.045
    if crack and edge > 1:
        return {"base": (120, 84, 220), "glow": (104, 70, 204)}
    if rng.random() < 0.006:
        return {"base": (200, 210, 255), "glow": (160, 170, 230)}
    return {"base": shade(c, LIGHT[face] * 1.05)}


def horn(face, x, y, w, h, rng):
    c = lerp((214, 206, 240), (120, 108, 176), rng.random() * 0.5 + 0.4 * (y / max(1, h)))
    return {"base": shade(c, LIGHT[face]), "glow": shade((96, 84, 160), 0.5)}


def whale():
    stars, dim = space(), space(0.75)

    m = Model("whale_head", 512, 256)
    m.bone("skull", (0, 16, 18))
    m.cube("skull", (-16, 11, -16), (32, 18, 38), hide)
    m.cube("skull", (-12, 12, -37), (24, 14, 22), hide)
    m.cube("skull", (-8, 13, -50), (16, 9, 14), hide)
    m.cube("skull", (-14, 28, -18), (28, 5, 20), hide)
    m.cube("skull", (-11, 31, -4), (22, 5, 26), hide)
    m.cube("skull", (-7, 25.5, -38), (14, 4, 22), hide)
    m.cube("skull", (-4, 21.5, -51), (8, 3, 15), hide)
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.cube("skull", (15 if s > 0 else -19, 9, -10), (4, 17, 30), hide)
        m.cube("skull", (11 if s > 0 else -14, 16, -31), (3, 8, 16), hide)
        # Three a side, and only ever one of them looking at you.
        for i, (y, z, t) in enumerate(((18, -24, 4), (21.5, -17, 3), (15.5, -17.5, 2))):
            m.bone(f"eye_{n}{i}", (s * 14.2, y + t / 2, z + t / 2), "skull")
            m.cube(f"eye_{n}{i}", (13.6 if s > 0 else -14.6, y, z), (1, t, t), lit((236, 244, 255) if i == 0 else (176, 160, 255)))
        # Something like antlers, and something like the spokes of a broken crown.
        for i, (x, z, long, up, out_) in enumerate(((9, -2, 26, 38, 14), (12, 6, 20, 24, 34), (5, 8, 22, 52, 6))):
            b = f"horn_{n}{i}"
            m.bone(b, (s * x, 31, z), "skull", (up, s * out_, 0))
            m.cube(b, (s * x - 1.5, 29.5, z), (3, 3, long), horn)
            m.bone(b + "t", (s * x, 31, z + long - 1), b, (-26, s * -8, 0))
            m.cube(b + "t", (s * x - 1, 30, z + long - 1), (2, 2, long * 0.6), horn)
            m.bone(b + "u", (s * x, 31, z + long * 0.55), b, (34, s * 20, 0))
            m.cube(b + "u", (s * x - 1, 30, z + long * 0.55), (2, 2, long * 0.4), horn)
    m.bone("jaw", (0, 13, 12), None)
    m.cube("jaw", (-14, 3, -32), (28, 8, 46), stars)
    m.cube("jaw", (-9, 5, -46), (18, 6, 15), stars)
    m.cube("jaw", (-15, 7, -14), (30, 5, 28), hide)

    def strands(face, x, y, w, h, rng):
        if x % 3 or y > h - 1 - (x * 7) % 3:
            return {}
        c = lerp((170, 240, 255), (110, 90, 230), y / h)
        return {"base": c, "glow": c}
    for s in (-1, 1):
        m.cube("jaw", (s * 11.8, 10, -31), (0.01, 6, 30), strands)
    m.cube("jaw", (-8, 10, -44.5), (16, 5, 0.01), strands)
    m.save()

    m = Model("whale_body", 512, 256)
    m.bone("body", (0, 16, 0))
    m.cube("body", (-17, 8, -24), (34, 21, 48), hide)
    m.cube("body", (-14, 2, -23), (28, 7, 46), stars)
    for i in range(3):
        z = -23 + i * 15
        m.cube("body", (-14.5 + i * 0.3, 28 + i * 0.4, z), (29 - (i == 1), 4, 17), hide)
        m.bone(f"spine_{i}", (0, 31, z + 5), "body", (-32, 0, 0))
        m.cube(f"spine_{i}", (-1.5, 30, z + 3), (3, 12 - i, 7), hide)
        m.cube(f"spine_{i}", (-0.5, 41 - i, z + 4), (1, 5, 4), horn)
        for s in (-1, 1):
            m.cube("body", (16.6 if s > 0 else -19.6, 10 + i * 0.3, z + 1), (3, 15, 12), hide)
            m.cube("body", (17.6 if s > 0 else -18.6, 4.5, z + 4), (1, 6, 5), stars)
    m.save()

    m = Model("whale_fins", 512, 256)
    for s in (-1, 1):
        n = "left" if s > 0 else "right"

        def at(x, wide):
            return x if s > 0 else -x - wide

        def sail(front, back):
            """A flat bit of night with a bone along the front of it, and ragged behind."""
            def paint(face, x, y, w, h, rng):
                u = x if s > 0 else w - 1 - x
                if face in ("up", "down"):
                    if y >= h - back and (u * 5 + y * 3) % 7 < (y - h + back) * 7 / max(1, back):
                        return {}
                    if y < front:
                        return hide(face, x, y, w, h, rng)
                    if u % 9 == 0:
                        return {"base": (70, 60, 120)}
                    return stars(face, x, y, w, h, rng) if face == "down" else dim(face, x, y, w, h, rng) if rng.random() < 0.5 else {"base": shade((26, 20, 52), 0.8 + 0.4 * rng.random())}
                return hide(face, x, y, w, h, rng) if face != "back" else {}
            return paint
        m.bone(f"fin_{n}0", (s * 15, 15, 0))
        m.cube(f"fin_{n}0", (at(15, 32), 13, -17), (32, 3, 38), sail(7, 4))
        m.bone(f"fin_{n}1", (s * 47, 14.5, 0), f"fin_{n}0")
        m.cube(f"fin_{n}1", (at(47, 28), 13.5, -13), (28, 2, 31), sail(5, 6))
        m.bone(f"fin_{n}2", (s * 75, 14.5, 0), f"fin_{n}1")
        m.cube(f"fin_{n}2", (at(75, 26), 14, -7), (26, 1, 22), sail(3, 9))
        m.bone(f"claw_{n}", (s * 47, 15, -13), f"fin_{n}0", (0, s * -24, 0))
        m.cube(f"claw_{n}", (s * 47 - 1.5, 13.5, -27), (3, 3, 15), horn)
    m.save()

    m = Model("whale_tail", 512, 256)
    m.bone("tail", (0, 16, -24))
    m.cube("tail", (-10, 9, -26), (20, 15, 34), hide)
    m.cube("tail", (-7, 6, -25), (14, 4, 32), stars)
    m.bone("tip", (0, 16, 7), "tail")
    m.cube("tip", (-5, 12, 6), (10, 8, 26), hide)
    m.cube("tip", (-3.5, 10.5, 6), (7, 2, 25), stars)
    for s in (-1, 1):
        n = "left" if s > 0 else "right"

        def fluke(face, x, y, w, h, rng):
            u = (x if s > 0 else w - 1 - x) / w
            if face in ("up", "down"):
                top = h * 0.75 * u ** 1.6
                if y < top or y > h * (0.62 + 0.38 * u) + (x * 5) % 3 - 1:
                    return {}
                return hide(face, x, y, w, h, rng) if y < top + 3 else stars(face, x, y, w, h, rng)
            return {}
        m.bone("fluke_" + n, (s * 3, 16, 26), "tip", (0, 0, s * 8))
        m.cube("fluke_" + n, (2 if s > 0 else -50, 15, 20), (48, 1, 44), fluke)
    m.save()


# ---------------------------------------------------------------- on somebody

HEAD, CHEST, ARM, FOOT = ((0, 0, 8, 8, 8), "head"), ((16, 16, 8, 12, 4), "chest"), ((40, 16, 4, 12, 4), "arm"), ((0, 16, 4, 12, 4), "boot")
WAIST, LEG = ((16, 16, 8, 12, 4), "waist"), ((0, 16, 4, 12, 4), "leg")


def dress(look, paint, glow=None):
    """paint(part, face, x, y, w, h, rng) gives a colour, or None for nothing there."""
    for folder, boxes in (("humanoid", (HEAD, CHEST, ARM, FOOT)), ("humanoid_leggings", (WAIST, LEG))):
        im, rng = Image.new("RGBA", (64, 32)), random.Random(look + folder)
        for (u, v, w, h, d), part in boxes:
            faces = dict(up=(u + d, v, w, d), down=(u + d + w, v, w, d), right=(u, v + d, d, h), front=(u + d, v + d, w, h), left=(u + d + w, v + d, d, h), back=(u + 2 * d + w, v + d, w, h))
            for face, (x0, y0, fw, fh) in faces.items():
                if part == "arm" and face == "down" and not paint(part, "front", 1, 11, 4, 12, rng):
                    continue  # or there is a plate floating where the sleeve stops short of it
                for x in range(fw):
                    for y in range(fh):
                        c = paint(part, face, x, y, fw, fh, rng)
                        if c:
                            im.putpixel((x0 + x, y0 + y), (*[int(max(0, min(255, k * (LIGHT[face] * 0.6 + 0.4)))) for k in c[:3]], 255))
        im.save(out("textures/entity/equipment/" + folder, look + ".png"))
    layer = [{"texture": "projectmagus:" + look}]
    json.dump({"layers": {"humanoid": layer, "humanoid_leggings": layer}}, open(out("equipment", look + ".json"), "w"), indent="\t")


def worn():
    def folds(a, b, x, y, rng):
        return lerp(a, b, min(1, 0.6 * (0.5 + 0.5 * math.sin(x * 1.9 + 0.6 * math.sin(y * 0.5))) + 0.35 * rng.random()))

    def hood(face, x, y, deep=2):
        """Whether that bit of a hood is the hole that somebody looks out of."""
        return face == "front" and deep <= x <= 7 - deep + 0 and y >= 2 or face == "down"

    def cinder(part, face, x, y, w, h, rng):
        c = folds((104, 36, 26), (56, 20, 20), x, y, rng)
        hem = lerp((255, 190, 90), (255, 104, 30), rng.random())
        if part == "head":
            if hood(face, x, y, 1):
                return None
            return hem if face == "front" and (y == 1 and 0 < x < 7 or x in (0, 7) and False) else c
        if part == "chest":
            if face == "front" and x in (3, 4):
                return hem if (y + x) % 3 == 0 else (70, 52, 50)
            if face in ("front", "back") and abs(x - 3.5) + 1 > y * 1.4:
                return (88, 70, 66)
            return (44, 34, 36) if y in (8, 9) else c
        if part == "arm":
            return hem if y == h - 3 and side(face) else None if y > h - 3 else c
        if part == "waist":
            return (44, 34, 36) if y > 9 else None
        if part == "leg":
            return None if y > 9 else hem if y == 9 and rng.random() < 0.7 else c
        if part == "boot":
            return None if y < 6 and side(face) or face == "up" else (72, 56, 52) if y % 2 else (150, 92, 60) if rng.random() < 0.25 else (50, 38, 38)
    dress("cinderkin", cinder)

    def hunt(part, face, x, y, w, h, rng):
        plate = lerp((96, 92, 122), (48, 44, 68), min(1, 0.15 + 0.6 * (y % 4) / 3 + 0.3 * rng.random()))
        pelt = lerp((96, 74, 84), (54, 40, 54), rng.random())
        silver = (206, 216, 246)
        if part == "head":
            if face == "down" or face == "front" and (y in (3, 4) and x in (1, 2, 5, 6) or y > 5 and 1 < x < 6):
                return None
            return silver if face == "front" and (y == 2 or x in (3, 4)) else plate
        if part == "chest":
            if y < 3:
                return pelt
            if face == "front" and abs(x - 3.5) == abs(y - 6) * 0.5 + 0.5:
                return silver
            return (74, 46, 42) if y == 9 else plate
        if part == "arm":
            return pelt if y < 4 else plate if 4 <= y < 6 or y >= h - 4 else (50, 44, 60)
        if part == "waist":
            return (74, 46, 42) if y > 9 else None
        if part == "leg":
            return None if y > 9 else silver if y == 6 and face == "front" else plate if face == "front" else (52, 46, 64)
        return None if y < 6 and side(face) or face == "up" else silver if y == 7 and face == "back" else pelt if y == 6 else (60, 42, 42)
    dress("wild_hunt", hunt)

    def hush(part, face, x, y, w, h, rng):
        c = folds((70, 80, 96), (38, 42, 60), x, y, rng)
        leaf = lerp((106, 142, 130), (60, 86, 98), rng.random())
        if (x * 3 + y * 5) % 11 == 0 or (x * 3 + y * 5) % 11 == 1 and rng.random() < 0.5:
            c = leaf
        if part == "head":
            if hood(face, x, y, 1) and not (face == "front" and y > 4):
                return None
            return (52, 54, 76) if face == "front" and y > 4 else c  # over the nose
        if part == "chest" and face in ("front", "back") and abs((x if face == "front" else 7 - x) - y * 0.8) < 0.9:
            return (116, 88, 70)
        if part == "waist":
            return (116, 88, 70) if y == 10 else c if y == 11 else None
        if part == "leg":
            return None if y > 9 else c
        if part == "boot":
            return None if y < 7 and side(face) or face == "up" else (84, 70, 74) if y % 3 else (54, 46, 56)
        if part == "arm":
            return (84, 70, 74) if y >= h - 4 and y % 2 else c
        return c
    dress("hushed", hush)

    # The ones that are only one thing, which have nothing to say about the rest of you.
    def only(which, paint):
        return lambda part, face, x, y, w, h, rng: paint(part, face, x, y, w, h, rng) if part in which else None

    dress("wyrmbone_helm", only(("head",), lambda p, f, x, y, w, h, r: None if f == "down" or f == "front" and y > 2 else lerp((222, 210, 186), (150, 130, 108), r.random() * 0.7 + 0.3 * (y % 3 == 2))))
    dress("hollow_crown", only((), None))

    def veil(p, f, x, y, w, h, r):
        if f == "down" or f == "front" and 2 <= y and 0 < x < 7:
            return None
        return (255, 236, 200) if y == 1 and side(f) else lerp((250, 210, 232), (196, 150, 204), (0.5 + 0.5 * math.sin(x * 2.2)) * 0.6 + 0.4 * r.random())
    dress("vayles_veil", only(("head",), veil))

    def furnace(p, f, x, y, w, h, r):
        iron = lerp((92, 84, 88), (46, 40, 46), min(1, 0.2 + 0.6 * r.random()))
        if p == "arm":
            return None if y > 4 else (150, 138, 140) if y == 4 else iron
        if f == "front" and 1 <= x <= 6 and 3 <= y <= 8:
            if x in (1, 6) or y in (3, 8):
                return (150, 138, 140)
            return (40, 30, 32) if x in (3,) and False or y == 5 else lerp((255, 226, 130), (255, 96, 24), min(1, abs(x - 3.5) / 3 + 0.4 * r.random()))
        return (150, 138, 140) if y in (0, 11) or f == "back" and x in (1, 6) else iron
    dress("furnace_plate", only(("chest", "arm"), furnace))

    def star(p, f, x, y, w, h, r):
        if p == "arm" and y > 5:
            return None
        if f == "front" and p == "chest" and abs(x - 3.5) < 1.6 - 0.1 * y and y > 2:
            return (30, 26, 48)
        c = space()(f, x, y, w, h, r)["base"]
        return (176, 166, 226) if y == 0 or p == "arm" and y == 5 else lerp(c, (70, 46, 130), 0.25)
    dress("starhide_mantle", only(("chest", "arm"), star))

    def ash(p, f, x, y, w, h, r):
        if y < 5 and side(f) or f == "up":
            return None
        return lerp((255, 220, 120), (255, 96, 24), r.random()) if y >= h - 1 or f == "down" else (176, 168, 166) if y == 5 else lerp((70, 62, 66), (34, 30, 34), r.random()) if r.random() > 0.08 else (255, 120, 40)
    dress("ashwalkers", only(("boot",), ash))

    def shadow(p, f, x, y, w, h, r):
        if y < 5 + (x * 3) % 3 and side(f) or f == "up":
            return None
        return (176, 150, 255) if r.random() < 0.07 or f == "down" and (x + y) % 3 == 0 else lerp((48, 38, 78), (16, 12, 30), r.random())
    dress("shadowsteps", only(("boot",), shadow))

    # What a texture can't do. All of these sit on a head whose chin is at nought.
    bone = lambda f, x, y, w, h, r: {"base": shade(lerp((226, 214, 190), (158, 138, 114), 0.7 * r.random() + 0.3 * (y % 4 == 3)), LIGHT[f])}
    m = Model("wear_antlers", 64, 64)
    m.bone("all", (0, 0, 0))
    pale = lambda f, x, y, w, h, r: {"base": shade(lerp((206, 214, 244), (130, 134, 176), r.random()), LIGHT[f]), "glow": (40, 46, 84)}
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone(n, (s * 3, 8, -1), "all", (-16, 0, s * 26))
        for o, t in (((2.5, 8, -1.5), (1, 9, 1)), ((3.5, 11, -1.5), (3, 1, 1)), ((5.5, 12, -1.5), (1, 3, 1)), ((2.5, 15.5, -0.5), (1, 1, 4)), ((2.5, 16.5, 2.5), (1, 4, 1)), ((3.5, 15, -1.5), (2, 1, 1)), ((4.5, 16, -1.5), (1, 2, 1))):
            m.cube(n, (o[0] if s > 0 else -o[0] - t[0], o[1], o[2]), t, pale)
    m.save()

    m = Model("wear_skull", 64, 64)
    m.bone("all", (0, 0, 0))
    m.cube("all", (-3.5, 5, -11), (7, 4, 6), bone)

    def snout(f, x, y, w, h, r):
        if f == "front" and y == 1 and x in (1, 3) or f in ("left", "right") and y == h - 1 and x % 2:
            return {"base": (40, 32, 34)}
        return bone(f, x, y, w, h, r)
    m.cube("all", (-2.5, 4.5, -15), (5, 3, 4), snout)
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.cube("all", (1.5 if s > 0 else -4.5, 6.5, -9), (3, 2, 2), lambda f, x, y, w, h, r: {"base": (255, 150, 60), "glow": (255, 130, 50)} if f in ("left", "right", "front") and x == w // 2 and y == 0 else {"base": (44, 34, 36)})
        m.cube("all", (1.5 if s > 0 else -2.5, 2.5, -13.5), (1, 2, 1), bone)
        m.cube("all", (2.5 if s > 0 else -3.5, 3, -9), (1, 2, 1), bone)
        m.bone(n, (s * 3.5, 8, 2), "all", (38, s * 22, 0))
        m.cube(n, (2.5 if s > 0 else -4.5, 7, 2), (2, 2, 7), bone)
        m.bone(n + "t", (s * 3.5, 8, 8.5), n, (-24, 0, 0))
        m.cube(n + "t", (3 if s > 0 else -4, 7.5, 8.5), (1, 1, 5), bone)
    m.save()

    m = Model("wear_crown", 64, 32)
    m.bone("all", (0, 0, 0))
    gold = lambda f, x, y, w, h, r: {"base": shade(lerp((176, 164, 120), (84, 74, 70), r.random()), LIGHT[f])}
    m.cube("all", (-4.5, 6.5, -4.5), (9, 2, 9), lambda f, x, y, w, h, r: {} if f in ("up", "down") else {"base": (190, 150, 255), "glow": (150, 110, 240)} if y == 0 and x % 4 == 2 and False else gold(f, x, y, w, h, r))
    for i in range(8):
        a = i * math.pi / 4
        x, z = 4.3 * max(-1, min(1, 1.42 * math.sin(a))), 4.3 * max(-1, min(1, 1.42 * math.cos(a)))
        tall = 5 if i in (4,) else 3 if i % 2 == 0 else 2
        if i == 1:
            continue  # somebody has had that one
        m.cube("all", (x - 0.5, 8.5, z - 0.5), (1, tall, 1), gold)
    m.bone("stone", (0, 15.5, -4.3), "all")
    m.cube("stone", (-1, 14.5, -5.3), (2, 2, 2), lit((196, 160, 255)))
    m.save()

    m = Model("wear_veil", 64, 64)
    m.bone("all", (0, 0, 0))

    def gauze(f, x, y, w, h, r):
        if f in ("up", "down", "left", "right") or y > h - 1 - (x * 5) % 3:
            return {}
        c = lerp((255, 222, 240), (206, 160, 220), 0.5 + 0.5 * math.sin(x * 1.8))
        return {"base": (255, 250, 240) if (x * 7 + y * 3) % 17 == 0 else c}
    m.bone("front", (0, 6.5, -4.6), "all")
    m.cube("front", (-4, 0.5, -4.7), (8, 6, 0.01), gauze)
    m.bone("back", (0, 7.5, 4.6), "all")
    m.cube("back", (-5, -9, 4.7), (10, 17, 0.01), gauze)
    flower = lit((255, 190, 224))
    for x, y, z in ((-4.8, 7, -3), (3.4, 7.4, -4.9), (-2.6, 8, -4.9), (4, 6.6, -1)):
        m.cube("all", (x, y, z), (1.6, 1.6, 1.6), flower)
    m.save()

    # Round an arm, with the shoulder at nought. Turned round for the other one.
    for name, plate, hot in (("wear_gauntlet", kiln_art.iron((142, 142, 156), (74, 72, 86), (200, 202, 214)), lambda r: lerp((255, 226, 130), (255, 104, 30), r.random())),
                             ("wear_moonglove", kiln_art.iron((214, 222, 244), (138, 146, 186), (246, 248, 255)), lambda r: lerp((255, 252, 232), (160, 190, 255), r.random()))):
        m = Model(name, 64, 64)
        m.bone("all", (0, 0, 0))

        def hotly(f, x, y, w, h, r):
            c = hot(r)
            return {"base": c, "glow": c}

        def fingers(f, x, y, w, h, r):
            c = plate(f, x, y, w, h, r)["base"]
            return {"base": shade(c, 0.55)} if (f == "down" or y > 1 and f in ("front", "back", "left", "right")) and x % 2 == 1 and f != "left" else {"base": c}
        m.cube("all", (-2, -10, -2), (4, 4, 4), fingers, inflate=0.42)
        m.cube("all", (-2, -6, -2), (4, 1, 4), hotly, inflate=0.5)
        m.cube("all", (-2, -5, -2), (4, 4, 4), plate, inflate=0.46)
        m.cube("all", (-2, -1, -2), (4, 1, 4), plate, inflate=0.85)
        m.cube("all", (2, -4.5, -1.5), (1, 3, 3), plate)
        m.cube("all", (2.4, -4, -1), (1, 2, 2), hotly)
        for z in (-2, -0.5, 1):
            m.cube("all", (1.8, -8.2, z), (1, 2, 1), plate)
        m.save()

    m = Model("wear_mantle", 64, 64)
    m.bone("cape", (0, 0, 2))

    def night(f, x, y, w, h, r):
        if f in ("left", "right", "up", "down"):
            return {"base": (150, 140, 210)}
        if y > h - 4 and (x * 5) % 4 < y - h + 4:
            return {}
        return space(1.1)(f, x, y, w, h, r)
    m.cube("cape", (-6, -20, 2.2), (12, 20, 0.5), night)
    m.bone("collar", (0, 0, 0))
    m.cube("collar", (-5, -1.5, 1.6), (10, 3, 2), fur((60, 50, 100), (30, 24, 56), (190, 180, 250)))
    m.save()


# ---------------------------------------------------------------- what they look like in a bag

HOOD = ["", "", "....dddddddd", "...dabbbbbbcd", "..dabbbbbbbbcd", "..dabbddddbbcd", "..dabdkkkkdbcd", "..dabdkkkkdbcd", "..dabdkkkkdbcd", "..dabbdkkdbbcd", "..dabbbddbbbcd", "...dabbbbbbcd", "....dehheehd", ".....dddddd"]
HELM = ["", "", "....dddddddd", "...dahhhhhhcd", "..dabbbhhbbbcd", "..dabbbhhbbbcd", "..dahhhhhhhhcd", "..dakkkhhkkkcd", "..dabkkhhkkbcd", "..dabbbhhbbbcd", "..dabbdkkdbbcd", "..dacbdkkdbccd", "...dd.dkkd.dd"]
ROBE = ["", "..ddd......ddd", ".dabbddddddbbcd", ".dabbbhkkhbbbcd", ".dabbbbhhbbbbcd", ".dabdbbhebbdbcd", ".daddbbehbbddcd", "..d.dbbhebbd.d", "....deeeeeed", "...dabbhebbcd", "...dabbehbbcd", "..dabbbhebbbcd", "..dabbbehbbbcd", "..dhehehhehehd", "...ddddddddddd"]
PLATE = ["", "..ddd......ddd", ".dabbdd..ddbbcd", ".dabbbbddbbbbcd", ".dabbhbbbbhbbcd", ".dabdbhbbhbdbcd", "..dddbbhhbbddd", "....dabhhbcd", "....dabbbbcd", "....dhhhhhhd", "....dabbbbcd", "....dabccbcd", ".....dddddd"]
LEGS = ["", "...dddddddddd", "...deeehheeed", "...dabbbbbbcd", "...dabbbbbbcd", "...dabbddbbcd", "...dabbddbbcd", "...dabcddabcd", "...dhhcddahhd", "...dabcddabcd", "...dabcddabcd", "...dabcddabcd", "...dhecddaehd", "...ddddddddd"]
FEET = ["", "", "", "..ddddd.ddddd", "..dabcd.dabcd", "..dhhhd.dhhhd", "..dabcd.dabcd", "..dabcd.dabcd", "..dabcd.dabcd", ".ddabcddabcdd", "daabbcdabbbccd", "dabbbcdabbbbcd", "deeeeedeeeeeed", ".ddddd.dddddd"]


def icons():
    def piece(name, rows, a, b, c, d, h, e=None, k=(26, 20, 30), **more):
        pixel(name, rows, dict(a=a, b=b, c=c, d=d, h=h, e=e or h, k=k, **more))
        flat(name)
    fire = ((168, 66, 42), (120, 42, 30), (78, 26, 24), (38, 16, 20), (255, 186, 84), (255, 112, 36))
    for n, rows in (("hood", HOOD), ("robe", ROBE), ("trousers", LEGS), ("wraps", FEET)):
        piece("cinder_" + n, rows, *fire)
    deer = ((140, 138, 176), (94, 92, 126), (62, 58, 86), (30, 26, 44), (214, 224, 255), (112, 72, 60))
    antler = [r.ljust(16, ".") for r in HELM]
    antler[0], antler[1], antler[2], antler[3] = "h..h........h..h", "hh.h........h.hh", ".hhhddddddddhhh.", "..hdahhhhhhcdh.."
    for n, rows in (("helm", antler), ("cuirass", PLATE), ("greaves", LEGS)):
        piece("hunt_" + n, rows, *deer)
    spurs = [r.ljust(16, ".") for r in FEET]
    spurs[9], spurs[10], spurs[11] = ".ddabcddabcdd.h.", "daabbcdabbbccdhh", "dabbbcdabbbbcdh."
    piece("hunt_spurs", spurs, *deer)
    leaf = ((112, 128, 144), (74, 86, 106), (48, 54, 76), (24, 26, 42), (122, 164, 148), (132, 100, 82))
    for n, rows in (("hood", HOOD), ("jerkin", ROBE), ("trousers", LEGS), ("soles", FEET)):
        piece("hush_" + n, rows, *leaf)
    iron = ((140, 130, 134), (96, 86, 92), (60, 52, 58), (30, 24, 28))
    stove = [r.ljust(16, ".") for r in PLATE]
    stove[4:9] = [".dabhhhhhhhhbcd.", ".dabhyyeeyyhbcd.", "..ddhkkkkkkhdd..", "....heyyyyeh....", "....hhhhhhhh...."]
    piece("furnace_plate", stove, *iron, (190, 178, 178), (255, 120, 36), y=(255, 226, 130))
    piece("ashwalkers", FEET, *iron, (176, 168, 166), (255, 150, 50))
    dark = ((84, 68, 130), (54, 42, 92), (34, 26, 60), (16, 12, 30))
    steps = [r.ljust(16, ".") for r in FEET + ["", ""]]
    steps[1], steps[2], steps[14], steps[15] = "...h....h.......", "....d..d...h....", "..e..e..e..e....", ".ee.eee..ee.e..."
    piece("shadowsteps", steps, *dark, (190, 164, 255), (96, 70, 180))
    piece("starhide_mantle", ["", "...dd......dd", "..dhhddddddhhd", ".dhaahhhhhhaahd", ".dabbbsbbbbbbcd", ".dabbbbbbbpbbcd", ".dabsbbppbbbbcd", "..dabbppbbbscd", "..dabppbbbbbcd", "..dabpbbsbbbcd", "..dabbbbbbpbcd", "..dasbbbbppbcd", "..dabbbbpbbscd", "..dbcdbcdcbdcd", "...d..d.d.d.d"], *dark, (196, 186, 244), s=(255, 255, 255), p=(150, 96, 220))
    piece("wyrmbone_helm", ["", ".aa..........cc", "..ab........bc", "...ab.dddd.bc", "...dabaaaabcd", "..daabbbbbbccd", "..dabbbbbbbbcd", "..dabkkbbkkbcd", "..dabkobbokbcd", "..dabbbbbbbbcd", "...dabbbbbbcd", "...dabkbbkbcd", "....dabbbbcd", "....daxaxaxd", "....dxdxdxdd"], (236, 224, 198), (204, 188, 158), (150, 130, 108), (70, 56, 54), (255, 150, 60), k=(40, 30, 34), o=(255, 150, 60), x=(250, 244, 226))
    piece("hollow_crown", ["", ".......ee", ".......ee", "..a....bc....c", "..a.a..bc..b.c", "..a.a..bc..b.c", "..aba.abcb.b.c", "..aabbabcbbbcc", "..dabbbbbbbbcd", "..dhhbhhbhhbcd", "..dabbbbbbbbcd", "...dddddddddd"], (214, 200, 150), (170, 152, 108), (110, 94, 76), (50, 42, 46), (120, 104, 96), (196, 160, 255))
    piece("vayles_veil", ["", "....ee..ee..ee", "...eyeeyeeeyee", "..daaaaaaaaaacd", "..dabbbbbbbbbcd", "..dab.b.b.b.bcd", "..dabbbbbbbbbcd", "..dab.b.b.b.bcd", "..dabbbbbbbbbcd", "...dab.b.b.bcd", "...dabbbbbbbcd", "....dab.b.bcd", "....dabbbbbcd", ".....d.ab.cd", "......d..d"], (255, 236, 246), (240, 196, 224), (202, 152, 206), (132, 94, 146), (255, 240, 220), (255, 160, 206), y=(255, 236, 160))
    piece("moonlit_gauntlet", ["", "....dd.dd.dd", "...dabdabdabd", "...dabdabdabd", "...dabdabdabd.d", "...dabbabbabddad", "...dabbbbbbbdabd", "...dabbyyybbbbd", "...dabyykybbbd", "...dabyykkbbcd", "...dabyyybbcd", "....dabbbbcd", "....dhhhhhhd", "....dabbbbcd", "...dabbbbbccd", "...ddddddddd"], (222, 230, 250), (164, 174, 210), (108, 114, 156), (48, 48, 82), (240, 246, 255), k=(190, 200, 232), y=(255, 250, 226))
    kiln_art.gloved("moonlit_gauntlet")

    flask = ["", "......dddd", "......dkkd", ".......dd", "......daad", "......d..d", ".....d....d", "....d......d", "...dabbbbbbcd", "...dabwbbbbcd", "...dabbbwbbcd", "...dabbbbbbcd", "...dabbwbbbcd", "....dabbbbcd", ".....dddddd"]
    for n, a, b, c, w in (("mana_flask", (150, 200, 255), (70, 120, 240), (40, 70, 180), (220, 240, 255)), ("moonlit_flask", (236, 240, 255), (168, 150, 255), (104, 84, 210), (255, 250, 220)),
                          ("mending_flask", (255, 170, 170), (226, 64, 84), (150, 30, 60), (255, 226, 220)), ("deep_mending_flask", (255, 206, 140), (240, 96, 60), (170, 36, 50), (255, 244, 190))):
        rows = [r.ljust(16, ".") for r in flask]
        if n in ("moonlit_flask", "deep_mending_flask"):
            rows[5:8] = ["......dabd......", ".....dabbcd.....", "....dabbwbcd...."]
        piece(n, rows, a, b, c, (190, 204, 216), a, k=(140, 98, 64), w=w)
    meat = ["", "", "......dddd", "....ddabbbdd", "...dabbbbbbbd", "..dabbwbbbbbcd", "..dabwbbbwbbcd", "..dabbbbwwbbcd", "..dabbbbbbbbcd", "...dabbbbbbcd", "...ddabbbccd", "..ww.ddddd", ".www", ".ww"]
    bone_ = (238, 230, 214)
    piece("raw_venison", meat, (226, 110, 120), (176, 54, 74), (120, 34, 56), (70, 22, 40), bone_, w=(240, 200, 196))
    piece("meal_venison", meat, (190, 116, 74), (140, 76, 46), (96, 48, 34), (54, 28, 26), bone_, w=(226, 176, 120))
    piece("meal_steak", ["", "", "....ddddddd", "..ddabbbbbbdd", ".dabbobbbbobbd", ".dabbbobbobbbcd", ".dabwwbobbbbbcd", ".dabwwwbbobbbcd", ".dabbwbbobbobcd", "..dabbbobbbbcd", "...ddabbbbccd", ".....dddddd"], (134, 84, 76), (92, 52, 52), (62, 34, 40), (34, 20, 26), bone_, o=(255, 136, 50), w=(236, 220, 200))
    piece("raw_starmeat", meat, (150, 120, 226), (92, 60, 176), (56, 36, 120), (24, 16, 56), bone_, w=(240, 240, 255))
    piece("meal_starmeat", meat, (214, 170, 255), (140, 92, 210), (92, 52, 140), (40, 22, 70), bone_, w=(255, 246, 200))
    piece("meal_tea", [r.ljust(16, ".") for r in ["", "...s....s", "....s....s", "...s....s", "", "..dddddddddd", "..dbbwbbbbbdddd", "..dabbbbbbcd..d", "..daaaaaaacd..d", "..dahaaahacd.d", "..daaahaaacdd", "..dhaaaaahcd", "...daaaaacd", "....ddddddd", "..dddddddddd"]], (240, 240, 250), (140, 176, 255), (190, 194, 222), (76, 72, 110), (140, 150, 220), s=(214, 224, 255), w=(255, 255, 255))
    piece("meal_cake", ["", "", "", ".....ww..ww", "....wyywwyyw", "...dhhhhhhhhd", "..dhaahhaahhhd", "..dabbbbbbbbcd", "..dabebbebbbcd", "..dhhhhhhhhhhd", "..dabbbbebbbcd", "..dabbebbbbbcd", "...dddddddddd"], (246, 214, 140), (222, 174, 96), (170, 120, 64), (96, 62, 44), (255, 232, 170), (150, 92, 54), w=(232, 236, 255), y=(255, 206, 110))
    piece("meal_soup", ["", "", "....s...s", ".....s...s", "", "..dddddddddd", ".dkppkkwkkpkkd", ".dakkkppkkkkcd", ".dabbbbbbbbbcd", "..dabbbbbbbcd", "..dabbbbbbbcd", "...dabbbbbcd", "....dddddddd"], (176, 128, 88), (136, 92, 60), (94, 62, 44), (52, 34, 30), bone_, k=(110, 84, 160), p=(176, 126, 226), s=(210, 204, 230), w=(230, 240, 255))
    piece("meal_potato", ["", "", "", ".....ddddd", "...ddabbbbdd", "..dabwwyywbbd", "..dabwyyyywbcd", ".dabbbwyywbbcd", ".dabbbbwwbbbcd", ".dabbbbbbbbbcd", "..dabbbbbbbcd", "...ddabbbccd", ".....ddddd"], (208, 156, 92), (164, 112, 62), (110, 70, 44), (58, 36, 30), bone_, w=(255, 236, 180), y=(255, 250, 220))
    piece("smoke_bomb", ["", "..........oo", ".........ooy", "........h", ".......h", ".....dddd", "....dbhhbdd", "...dabbbbbcd", "..dabbbbbbbcd", "..dabbppbbbcd", "..dabpbbpbbcd", "..dabbppbbbcd", "...dabbbbbcd", "....dabbccd", ".....ddddd"], (120, 112, 150), (78, 72, 104), (50, 46, 72), (24, 22, 38), (190, 170, 130), o=(255, 150, 60), y=(255, 236, 160), p=(176, 168, 214))
    piece("ember_oil", ["", "......dddd", "......dkkd", "....d.dkkd.d", ".....ddaadd", ".....dabbcd", "....dabbbbcd", "...dabbyybbcd", "...dabyyyybcd", "...dabyooybcd", "...dabboobbcd", "...dabbbbbbcd", "....dabbbbcd", ".....dddddd"], (220, 130, 70), (160, 76, 38), (104, 44, 28), (48, 24, 24), bone_, k=(150, 110, 70), o=(255, 246, 200), y=(255, 190, 70))
    piece("star_flare", ["", ".......w", ".......w", "....w..w..w", ".....wyyyw", "......yyy", "..wwwyyyyywww", "......yyy", ".....wybyw", "....w.dbd.w", "......dab", ".....dabd", "....dabd", "...dabd", "..dabd", "...dd"], (190, 170, 220), (132, 106, 170), (90, 70, 130), (46, 34, 72), bone_, w=(180, 200, 255), y=(255, 252, 230))
    piece("star_ambergris", ["", "", "......dddd", "....ddabbbd", "...dabsbbbbd", "..dabbbbppbbd", "..dabbppbbsbcd", ".dabsbpbbbbbcd", ".dabbbbbbpbbcd", ".dabbpbsbbpbcd", "..dbbbppbbbccd", "..dabbbbbsbcd", "...ddcbbcccd", ".....ddddd"], (190, 176, 230), (122, 104, 184), (76, 62, 132), (36, 26, 70), bone_, s=(255, 255, 255), p=(240, 170, 226))

    # What the game shows in the corner for as long as a dinner lasts.
    for n in ("meal_venison", "meal_steak", "meal_tea", "meal_cake", "meal_soup", "meal_potato", "meal_starmeat", "ember_oil"):
        im = Image.new("RGBA", (18, 18))
        im.paste(Image.open(out("textures/item", n + ".png")), (1, 1))
        im.save(out("textures/mob_effect", ("oiled" if n == "ember_oil" else n) + ".png"))


kiln_art.EGGS.update({"shadow_whale": ((20, 16, 40), (150, 110, 240))})


def build():
    whale()
    worn()
    icons()


if __name__ == "__main__":
    build()
    kiln_art.eggs()
