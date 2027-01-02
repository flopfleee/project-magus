"""Everything in the Gloaming that has to be looked at: its animals, its people, the loom, the jewellery, and the Kind Vayle.

Run by tools/art.py, or by itself: cd tools && python3 gloam_art.py
"""
import json, math, random
import numpy as np
from PIL import Image
from art import Model, fbm, lerp, out, shade
import kiln_art
from kiln_art import LIGHT, flat, iron, item, pixel, side, wood

MOON, PALE, NIGHT, ROSE = (214, 232, 255), (236, 230, 244), (44, 40, 70), (244, 170, 204)
SILVER = iron((196, 204, 222), (118, 124, 150), (238, 244, 255))


def fur(a, b, tips=None, belly=None):
    def paint(face, x, y, w, h, rng):
        lay = 0.5 + 0.5 * math.sin(x * 2.1 + y * 0.9 + 1.3 * math.sin(y * 0.7))
        c = lerp(a, b, min(1, 0.55 * lay + 0.3 * y / max(1, h) * side(face) + 0.25 * rng.random()))
        if tips and rng.random() < 0.06:
            c = lerp(c, tips, 0.6)
        if belly and (face == "down" or side(face) and y >= h - 1):
            c = lerp(c, belly, 0.55)
        return {"base": shade(c, LIGHT[face])}
    return paint


def plain(colour, jitter=0.12):
    return lambda f, x, y, w, h, r: {"base": shade(colour, LIGHT[f] * (1 - jitter / 2 + jitter * r.random()))}


def lit(colour):
    return lambda f, x, y, w, h, r: {"base": colour, "glow": colour}


def cloth(a, b, hem=None, rag=0):
    def paint(face, x, y, w, h, rng):
        fold = 0.5 + 0.5 * math.sin(x * 1.7 + 0.5 * math.sin(y * 0.45))
        c = lerp(a, b, min(1, 0.6 * fold + 0.3 * y / max(1, h) + 0.16 * rng.random()))
        if hem and side(face) and y >= h - 2:
            c = lerp(c, hem, 0.7)
        if rag and side(face) and y >= h - rag and (x * 7 + len(face)) % 5 < (y - h + rag + 1) * 1.6:
            return {}
        return {"base": shade(c, LIGHT[face])}
    return paint


def stag(m, hide, mane, hoof, bone, eye, prefix="", head_paint=None):
    """Long in the leg, and it carries its head like it has somewhere to be."""
    p = prefix
    m.bone(p + "body", (0, 19, 0))
    m.cube(p + "body", (-3.5, 15, -10), (7, 8, 11), hide)
    m.cube(p + "body", (-3, 15.5, 1), (6, 7, 9), hide)
    m.cube(p + "body", (-4, 14.5, -11), (8, 8, 5), mane)
    m.bone(p + "tail", (0, 21, 10), p + "body")
    m.cube(p + "tail", (-1, 17.5, 9.5), (2, 4, 2), mane)
    m.bone(p + "neck", (0, 20, -9), p + "body")
    m.cube(p + "neck", (-2, 18, -12), (4, 11, 4), hide)
    m.cube(p + "neck", (-2.5, 16.5, -12.5), (5, 7, 5), mane)
    m.bone(p + "head", (0, 28, -10.5), p + "neck")

    def skull(face, x, y, w, h, rng):
        if face in ("left", "right") and y == 1 and x in ((1, 2) if face == "left" else (w - 3, w - 2)):
            return {"base": eye, "glow": eye}
        return hide(face, x, y, w, h, rng)
    m.cube(p + "head", (-2, 26.5, -15), (4, 4, 6), head_paint or skull)
    m.cube(p + "head", (-1.5, 26.5, -19), (3, 3, 4), head_paint or plain(tuple(int(v * 0.8) for v in lerp((120, 110, 130), (90, 80, 104), 0.5))))
    for s in (-1, 1):
        n = p + ("ear_left" if s > 0 else "ear_right")
        m.bone(n, (s * 2, 30, -10), p + "head")
        m.cube(n, (2 if s > 0 else -4, 29.5, -10.5), (2, 1, 2), hide)
        n = p + ("antler_left" if s > 0 else "antler_right")
        m.bone(n, (s * 1.2, 30, -11), p + "head", (-14, 0, s * 24))

        def at(x, y, z, a, b, c):
            m.cube(n, (x if s > 0 else -x - a, y, z), (a, b, c), bone)
        at(0.7, 30, -11.5, 1, 7, 1)
        at(0.7, 36, -11.5, 1, 1, 5)
        at(0.7, 37, -7.5, 1, 6, 1)
        at(1.7, 33, -11.5, 3, 1, 1)
        at(4.7, 33, -11.5, 1, 5, 1)
        at(0.7, 32, -15.5, 1, 1, 4)
        at(0.7, 32, -15.5, 1, 4, 1)
        at(1.7, 39, -7.5, 3, 1, 1)
        at(3.7, 40, -7.5, 1, 4, 1)
    uv = {}
    for name, x, z in (("fl", 2.2, -8), ("fr", -2.2, -8), ("bl", 2.2, 7), ("br", -2.2, 7)):
        m.bone(p + "leg_" + name, (x, 17, z), p + "body")
        uv["leg"] = m.cube(p + "leg_" + name, (x - 1.5, 9, z - 1.5), (3, 8, 3), hide, same_uv=uv.get("leg"))
        m.bone(p + "shin_" + name, (x, 9.5, z), p + "leg_" + name)
        uv["shin"] = m.cube(p + "shin_" + name, (x - 1, 1.5, z - 1), (2, 8, 2), hide, same_uv=uv.get("shin"))
        uv["hoof"] = m.cube(p + "shin_" + name, (x - 1.5, 0, z - 1.5), (3, 2, 3), hoof, same_uv=uv.get("hoof"))


def beasts():
    # The dogs. All leg and rib, and a stripe down the back that catches what light there is.
    coat = fur((70, 62, 104), (34, 30, 54), (150, 146, 210), (96, 84, 120))

    def back(face, x, y, w, h, rng):
        if face == "up" and abs(x - w / 2 + 0.5) < 1.2 and rng.random() < 0.75:
            c = lerp((150, 170, 240), (90, 96, 180), rng.random())
            return {"base": c, "glow": shade(c, 0.7)}
        if face in ("left", "right") and x % 3 == 1 and 1 < y < h - 1:
            return {"base": shade((30, 26, 46), LIGHT[face])}
        return coat(face, x, y, w, h, rng)

    def snout(face, x, y, w, h, rng):
        if face in ("left", "right") and y == 1 and x in ((0, 1) if face == "left" else (w - 2, w - 1)) or face == "front" and h > 3 and y == 1 and x in (0, w - 1):
            return {"base": (255, 120, 140), "glow": (255, 120, 140)}
        return coat(face, x, y, w, h, rng)

    def fangs(face, x, y, w, h, rng):
        return {"base": shade((226, 220, 232), LIGHT[face])} if x % 2 == 0 else {}
    m = Model("dusk_hound", 128, 64)
    m.bone("body", (0, 12, 0))
    m.cube("body", (-3, 9.5, -7), (6, 7, 7), back)
    m.cube("body", (-2.5, 10.5, 0), (5, 5, 7), back)
    m.cube("body", (-3.5, 11, -8), (7, 6, 4), fur((86, 76, 124), (44, 38, 68), (170, 166, 226)))
    m.bone("neck", (0, 14, -7), "body")
    m.cube("neck", (-2, 12, -11), (4, 5, 5), coat)
    m.bone("head", (0, 15.5, -10), "neck")
    m.cube("head", (-2.5, 13.5, -14), (5, 4, 5), snout)
    m.cube("head", (-1.5, 13.5, -19), (3, 2, 5), snout)
    m.cube("head", (-1, 15, -19.5), (2, 1, 1), plain((22, 20, 30)))
    m.cube("head", (-1.5, 12.8, -18.5), (3, 1, 4), fangs)
    for s in (-1, 1):
        m.bone("ear_left" if s > 0 else "ear_right", (s * 2, 17, -10), "head", (-20, 0, s * 12))
        m.cube("ear_left" if s > 0 else "ear_right", (1 if s > 0 else -3, 17, -10.5), (2, 4, 1), coat)
    m.bone("jaw", (0, 13.5, -13), "head")
    m.cube("jaw", (-1.5, 12.3, -18), (3, 1, 5), coat)
    m.bone("tail", (0, 15, 7), "body")
    m.cube("tail", (-1, 14, 6.5), (2, 2, 6), coat)
    m.bone("tip", (0, 15, 12), "tail")
    m.cube("tip", (-0.5, 14.5, 12), (1, 1, 6), lit((130, 140, 220)))
    uv = {}
    for name, x, z in (("fl", 2, -5.5), ("fr", -2, -5.5), ("bl", 2, 5), ("br", -2, 5)):
        m.bone("leg_" + name, (x, 11, z), "body")
        uv["leg"] = m.cube("leg_" + name, (x - 1, 5, z - 1.5), (2, 7, 3), coat, same_uv=uv.get("leg"))
        m.bone("shin_" + name, (x, 5.5, z), "leg_" + name)
        uv["shin"] = m.cube("shin_" + name, (x - 0.5, 0.5, z - 0.5), (1, 5, 1), coat, same_uv=uv.get("shin"))
        uv["paw"] = m.cube("shin_" + name, (x - 1, 0, z - 2), (2, 1, 3), coat, same_uv=uv.get("paw"))
    m.save()

    for name, hide, mane, bone, eye in (("dusk_hart", fur((126, 100, 128), (76, 62, 92), (220, 200, 230), (190, 170, 190)), fur((92, 78, 112), (54, 46, 74), (180, 170, 210)), lambda f, x, y, w, h, r: {"base": shade(lerp((214, 196, 190), (160, 140, 150), r.random()), LIGHT[f]), "glow": shade((120, 130, 190), 0.6) if r.random() < 0.4 else None}, (190, 220, 255)),
                                        ("white_hart", fur((236, 236, 248), (190, 192, 218), (255, 255, 255), (250, 250, 255)), fur((222, 222, 240), (170, 172, 206), (255, 255, 255)), lit((220, 236, 255)), (255, 220, 150))):
        m = Model(name, 128, 128)
        stag(m, hide, mane, plain((40, 34, 50)), bone, eye)
        m.save()

    # Wings like somebody's best curtains.
    def wing(front):
        def paint(face, x, y, w, h, rng):
            if face not in ("up", "down"):
                return {}
            # Out from the body along x, and the front edge at y = 0.
            u, v = (x + 0.5) / w, (y + 0.5) / h
            edge = (1.05 - 0.5 * v) if front else (0.94 - 0.7 * abs(v - 0.35))
            if u > edge:
                return {}
            c = lerp((196, 214, 246), (104, 116, 186), min(1, u * 0.9 + 0.25 * math.sin(v * 9 + u * 6)))
            eye = math.hypot((u - (0.62 if front else 0.48)) * w, (v - (0.45 if front else 0.4)) * h)
            if eye < 1.3:
                return {"base": (255, 246, 214), "glow": (255, 246, 214)}
            if eye < 2.5:
                return {"base": (58, 50, 104)}
            if eye < 3.4:
                return {"base": (236, 190, 224), "glow": (120, 90, 120)}
            if edge - u < 1.4 / w:
                return {"base": (240, 246, 255), "glow": (150, 170, 220)}
            return {"base": shade(c, 0.94 + 0.12 * rng.random()), "glow": shade(c, 0.22)}
        return paint
    m = Model("moon_moth", 128, 64)
    fluff = fur((232, 232, 246), (176, 180, 214), (255, 255, 255))
    m.bone("body", (0, 7, 0))
    m.cube("body", (-2.5, 5, -4), (5, 5, 6), fluff)
    m.cube("body", (-1.5, 5.5, 2), (3, 3, 9), fur((206, 206, 232), (140, 146, 190)))
    m.bone("head", (0, 7.5, -4), "body")
    m.cube("head", (-1.5, 6, -7), (3, 3, 3), fluff)
    m.cube("head", (-2.2, 6.6, -6.6), (1, 2, 2), lit((120, 170, 255)))
    m.cube("head", (1.2, 6.6, -6.6), (1, 2, 2), lit((120, 170, 255)))
    for s in (-1, 1):
        n = "left" if s > 0 else "right"

        def feather(face, x, y, w, h, rng):
            return {"base": (244, 236, 214)} if y == 0 or x % 2 == 0 else {}
        m.bone("feeler_" + n, (s, 9, -6), "head", (30, 0, s * 26))
        m.cube("feeler_" + n, (s - 1.5, 9, -6), (3, 7, 0.01), feather)

        def flip(paint):
            return (lambda f, x, y, w, h, r: paint(f, x if s > 0 else w - 1 - x, y, w, h, r))
        m.bone("wing_" + n, (s * 2, 9, -1), "body")
        m.cube("wing_" + n, (2 if s > 0 else -18, 9, -8), (16, 0.01, 11), flip(wing(True)))
        m.bone("hind_" + n, (s * 2, 8.6, 1), "body")
        m.cube("hind_" + n, (2 if s > 0 else -13, 8.6, 1), (11, 0.01, 12), flip(wing(False)))
    m.save()

    # It has nearly got it right.
    def dark(face, x, y, w, h, rng):
        run = abs(math.sin(x * 2.3 + 0.8 * math.sin(y * 0.5)))
        c = lerp((30, 26, 44), (12, 10, 20), run)
        if rng.random() < 0.03:
            return {"base": (120, 96, 190), "glow": (70, 56, 120)}
        return {"base": shade(c, LIGHT[face])}

    def face_(face, x, y, w, h, rng):
        if face == "front":
            if y == 3 and x in (1, 2, 5, 6):
                return {"base": (250, 246, 255), "glow": (250, 246, 255)}
            # Too wide, and it goes up too far.
            if (y, x) in ((5, 0), (5, 7), (6, 1), (6, 2), (6, 3), (6, 4), (6, 5), (6, 6)):
                return {"base": (250, 246, 255), "glow": (200, 190, 230)}
            return {"base": shade((58, 48, 72), 0.85 + 0.2 * rng.random())}
        return dark(face, x, y, w, h, rng)
    m = Model("nightmare", 64, 64)
    m.bone("root", (0, 0, 0))
    m.bone("chest", (0, 15, 0), "root")
    m.cube("chest", (-3.5, 14, -1.5), (7, 11, 3), dark)
    m.bone("head", (0, 25, 0), "chest")
    m.cube("head", (-4, 25, -4), (8, 8, 8), face_)
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone("arm_" + n, (s * 4.5, 24, 0), "chest")
        m.cube("arm_" + n, (3.5 if s > 0 else -5.5, 14, -1), (2, 11, 2), dark)
        m.bone("fore_" + n, (s * 4.5, 14.5, 0), "arm_" + n)
        m.cube("fore_" + n, (3.5 if s > 0 else -5.5, 4, -1), (2, 11, 2), dark)
        for i in range(3):
            m.cube("fore_" + n, ((3.2 if s > 0 else -5.8) + i, -0.5 + (i == 1) * -1, -0.5), (0.6, 5, 1), plain((226, 220, 240)))
        m.bone("leg_" + n, (s * 1.8, 14.5, 0), "root")
        m.cube("leg_" + n, (0.8 if s > 0 else -2.8, 0, -1), (2, 15, 2), dark)
    m.save()


def hunt():
    """The man on the stag. He was the best she had, and he is still doing as he was told."""
    m = Model("dusk_huntsman", 256, 128)
    stag(m, fur((46, 40, 66), (22, 20, 34), (110, 110, 170)), fur((66, 58, 90), (34, 30, 50), (140, 140, 200)), plain((18, 16, 26)), lit((196, 214, 255)), (255, 96, 120), "s_")
    cloak = cloth((74, 40, 58), (36, 22, 38), (120, 70, 90), 3)
    green = cloth((58, 62, 70), (30, 32, 44))
    m.bone("rider", (0, 23, -1), "s_body")
    m.cube("rider", (-3.5, 23, -2), (7, 11, 4), green)
    m.cube("rider", (-4, 30, -2.5), (8, 4, 5), fur((90, 78, 110), (48, 42, 66), (170, 160, 210)))
    m.cube("rider", (-4, 25, -2.6), (8, 1.5, 5.2), plain((96, 64, 52)))
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone("thigh_" + n, (s * 3.5, 23.5, -1), "rider")
        m.cube("thigh_" + n, (3 if s > 0 else -6, 15, -3), (3, 9, 4), green)
        m.cube("thigh_" + n, (3 if s > 0 else -6, 12, -4), (3, 4, 5), plain((46, 34, 36)))
        m.bone("arm_" + n, (s * 5, 33, 0), "rider")
        m.cube("arm_" + n, (3.5 if s > 0 else -6.5, 26, -1.5), (3, 8, 3), green)
        m.bone("fore_" + n, (s * 5, 27, 0), "arm_" + n)
        m.cube("fore_" + n, (3.5 if s > 0 else -6.5, 19.5, -1.5), (3, 8, 3), plain((84, 58, 50)))
    m.bone("cloak", (0, 33, 2), "rider")
    m.cube("cloak", (-5, 15, 2), (10, 19, 1), cloak)
    m.bone("head", (0, 34, 0), "rider")
    m.cube("head", (-3, 34, -3), (6, 7, 6), plain((16, 14, 22)))

    def skull(face, x, y, w, h, rng):
        if face == "front" and y in (2, 3) and x in (1, 2, w - 3, w - 2):
            return {"base": (255, 96, 120), "glow": (255, 96, 120)}
        if face == "front" and y == h - 1 and x % 2:
            return {"base": (70, 62, 78)}
        return {"base": shade(lerp((228, 222, 224), (176, 168, 182), rng.random()), LIGHT[face])}
    m.cube("head", (-3, 35, -4), (6, 6, 1), skull)
    m.cube("head", (-2, 32, -5), (4, 4, 2), skull)
    hood = cloth((60, 34, 50), (32, 20, 34))
    m.cube("head", (-4, 40.5, -3.5), (8, 2, 8), hood)
    m.cube("head", (-4, 33, -3), (1, 8, 7), hood)
    m.cube("head", (3, 33, -3), (1, 8, 7), hood)
    m.cube("head", (-4, 33, 3.5), (8, 8, 1), hood)
    for s in (-1, 1):
        n = "horn_left" if s > 0 else "horn_right"
        m.bone(n, (s * 2, 41, -3), "head", (0, 0, s * 20))
        for o, t in (((1.5, 41, -3.5), (1, 6, 1)), ((2.5, 44, -3.5), (3, 1, 1)), ((5, 44, -3.5), (1, 4, 1))):
            m.cube(n, (o[0] if s > 0 else -o[0] - t[0], o[1], o[2]), t, lit((196, 214, 255)))
    m.bone("spear", (-5, 20.5, 0), "fore_right")
    m.cube("spear", (-5.5, 20, -22), (1, 1, 36), wood)
    m.cube("spear", (-6, 19.5, -27), (2, 2, 5), SILVER)
    m.cube("spear", (-5.5, 20, -31), (1, 1, 4), lit((206, 224, 255)))
    m.cube("spear", (-6, 17, -20), (2, 3, 0.01), cloth((150, 60, 84), (90, 34, 54), None, 2))
    m.save()


def hushed():
    """Leaves and grey wool, and a mask each, because a face shows up in the dark."""
    def leafy(a, b):
        under = cloth(a, b)

        def paint(face, x, y, w, h, rng):
            if (x + y * 3) % 7 == 0 and rng.random() < 0.8:
                return {"base": shade(lerp((96, 124, 112), (62, 84, 96), rng.random()), LIGHT[face])}
            return under(face, x, y, w, h, rng)
        return paint

    def mask(kind):
        def paint(face, x, y, w, h, rng):
            if face != "front":
                return {"base": shade((190, 184, 200), LIGHT[face])}
            if y == h // 2 - 1 and x in (1, w - 2):
                return {"base": (26, 22, 38)}
            if kind == "fox" and (y < 2 and x in (0, w - 1) or y > h - 3 and 1 < x < w - 2):
                return {"base": (222, 132, 120)}
            if kind == "owl" and math.hypot(x - 1, y - h / 2 + 0.5) < 1.9 or kind == "owl" and math.hypot(x - w + 2, y - h / 2 + 0.5) < 1.9:
                return {"base": (150, 160, 214)}
            if kind == "deer" and x in (w // 2 - 1, w // 2) and y < h - 1:
                return {"base": (150, 120, 170), "glow": (90, 80, 130)}
            return {"base": shade(PALE, 0.94 + 0.08 * rng.random())}
        return paint

    def body(m, tall, broad, a, b, kind, trim):
        cloak = leafy(a, b)
        m.bone("root", (0, 0, 0))
        hip = tall * 0.48
        for s in (-1, 1):
            n = "left" if s > 0 else "right"
            m.bone("leg_" + n, (s * broad * 0.5, hip, 0), "root")
            m.cube("leg_" + n, (0.3 if s > 0 else -0.3 - 2.5, 0, -1.5), (2.5, hip, 3), cloth(shade(a, 0.8), shade(b, 0.7)))
        m.bone("chest", (0, hip, 0), "root")
        m.cube("chest", (-broad, hip, -2), (2 * broad, tall - hip, 4), cloth(a, b))
        m.cube("chest", (-broad - 0.3, hip + 0.5, -2.3), (2 * broad + 0.6, 1.5, 4.6), plain(trim))
        for s in (-1, 1):
            n = "left" if s > 0 else "right"
            x = broad if s > 0 else -broad - 2.5
            m.bone("arm_" + n, (s * (broad + 1.2), tall - 1, 0), "chest")
            m.cube("arm_" + n, (x, tall - tall * 0.24, -1.5), (2.5, tall * 0.24, 3), cloth(a, b))
            m.bone("fore_" + n, (s * (broad + 1.2), tall * 0.77, 0), "arm_" + n)
            m.cube("fore_" + n, (x, tall * 0.53, -1.5), (2.5, tall * 0.25, 3), plain(shade(trim, 0.8)))
        m.bone("cloak", (0, tall, 2), "chest")
        m.cube("cloak", (-broad - 1, tall * 0.2, 2.2), (2 * broad + 2, tall * 0.82, 1), leafy(shade(a, 0.9), shade(b, 0.9)))
        m.cube("chest", (-broad - 1.5, tall - 2.5, -2.8), (2 * broad + 3, 3, 5.6), cloak)
        m.bone("head", (0, tall, 0), "chest")
        m.cube("head", (-3, tall, -3), (6, 6, 6), plain((24, 22, 34)))
        m.cube("head", (-3, tall, -3.6), (6, 6, 1), mask(kind))
        m.cube("head", (-3.6, tall + 5.5, -3.2), (7.2, 2, 7), cloak)
        m.cube("head", (-4, tall - 0.5, -2.6), (1, 7, 6.4), cloak)
        m.cube("head", (3, tall - 0.5, -2.6), (1, 7, 6.4), cloak)
        m.cube("head", (-4, tall - 0.5, 3), (8, 7, 1), cloak)
        m.bone("tip", (0, tall + 6.5, 3), "head")
        m.cube("tip", (-2, tall + 4.5, 3.5), (4, 3, 3), cloak)
    m = Model("hushed_cub", 128, 64)
    body(m, 14.5, 2.6, (106, 112, 120), (60, 62, 82), "fox", (150, 104, 84))
    for s in (-1, 1):
        m.cube("head", (1.6 if s > 0 else -3.6, 21, -3.4), (2, 2.5, 1), plain((222, 132, 120)))

    def net(face, x, y, w, h, rng):
        return {"base": (206, 196, 170)} if x % 3 == 0 or y % 3 == 0 else {}
    m.bone("net", (-3.8, 7.7, 0), "fore_right")
    m.cube("net", (-6.5, 1, -2.5), (5, 7, 5), net)
    m.save()
    m = Model("hushed_stalker", 128, 64)
    body(m, 24, 3.4, (72, 82, 92), (38, 40, 60), "owl", (104, 78, 66))
    m.bone("bow", (4.7, 13, 0), "fore_left")
    for o, t in (((4.2, 10, -1), (1, 6, 1)), ((4.2, 16, -0.5), (1, 5, 1)), ((4.2, 20.5, 0.5), (1, 4, 1)), ((4.2, 5, -0.5), (1, 5, 1)), ((4.2, 1.5, 0.5), (1, 4, 1))):
        m.cube("bow", o, t, wood)
    m.bone("quiver", (-2, 20, 3), "chest", (0, 0, 24))
    m.cube("quiver", (-3.5, 12, 3.2), (3, 10, 2.5), plain((92, 62, 52)))
    m.cube("quiver", (-3, 22, 3.7), (2, 3, 1.5), lambda f, x, y, w, h, r: {"base": PALE} if x % 2 == 0 else {})
    m.save()
    m = Model("hushed_seer", 128, 128)
    body(m, 27, 3.6, (128, 118, 156), (74, 68, 108), "deer", (196, 176, 130))
    robe = cloth((140, 130, 170), (80, 74, 116), (214, 196, 150))
    m.bone("skirt", (0, 13, 0), "root")
    m.cube("skirt", (-5, 0.3, -3.6), (10, 13, 7.2), robe)
    for s in (-1, 1):
        n = "horn_left" if s > 0 else "horn_right"
        m.bone(n, (s * 2, 34, -2), "head", (0, 0, s * 18))
        for o, t in (((1.5, 33, -2.5), (1, 7, 1)), ((2.5, 36, -2.5), (3, 1, 1)), ((5, 36, -2.5), (1, 4, 1))):
            m.cube(n, (o[0] if s > 0 else -o[0] - t[0], o[1], o[2]), t, plain((226, 210, 200)))
    m.bone("staff", (-4.8, 14.5, 0), "fore_right")
    m.cube("staff", (-5.3, 0, -0.5), (1, 36, 1), wood)
    m.cube("staff", (-5.3, 36, -4.5), (1, 1, 5), wood)
    m.bone("lamp", (-4.8, 36, -4), "staff")
    m.cube("lamp", (-5.3, 34, -4.5), (1, 2, 1), SILVER)
    m.cube("lamp", (-6.8, 29.5, -6), (4, 4.5, 4), lambda f, x, y, w, h, r: SILVER(f, x, y, w, h, r) if x in (0, w - 1) or y in (0, h - 1) else {"base": MOON, "glow": MOON})
    m.save()


def vayle():
    """Everybody who ever painted her made her smaller, or made her worse. She was tall, and she had a nice face."""
    skin = plain((234, 214, 226), 0.06)
    hair = fur((58, 46, 82), (28, 24, 46), (120, 100, 160))

    def gown(a, b, low=False):
        def paint(face, x, y, w, h, rng):
            fold = 0.5 + 0.5 * math.sin(x * 1.35 + 0.6 * math.sin(y * 0.3))
            k = y / max(1, h)
            c = lerp(a, b, min(1, 0.35 * fold + 0.65 * k))
            glow = None
            if side(face) and rng.random() < (0.05 if low else 0.02):
                c = glow = lerp(MOON, ROSE, rng.random())
            if low and side(face) and y > h - 5 and math.sin(x * 1.35) > 0.9 - 0.25 * (y - h + 5):
                return {}
            return {"base": shade(c, LIGHT[face]), "glow": glow}
        return paint
    m = Model("kind_vayle", 256, 256)
    m.bone("root", (0, 0, 0))
    m.bone("hips", (0, 27, 0), "root")
    dusk, deep = (214, 150, 190), (92, 72, 140)
    m.cube("hips", (-4, 24, -2.5), (8, 6, 5), gown((226, 168, 200), (190, 130, 184)))
    # The skirt is in three, so that it can be a step behind her.
    m.bone("skirt", (0, 26, 0), "hips")
    m.cube("skirt", (-4.5, 22, -3), (9, 4, 6), gown((226, 168, 200), (210, 146, 190)))
    m.cube("skirt", (-5.2, 17, -3.8), (10.4, 5, 7.6), gown((210, 146, 190), (180, 124, 182)))
    m.bone("skirt2", (0, 18, 0), "skirt")
    m.cube("skirt2", (-6, 13, -4.6), (12, 5, 9.2), gown((180, 124, 182), (148, 104, 172)))
    m.cube("skirt2", (-6.8, 9, -5.4), (13.6, 5, 10.8), gown((148, 104, 172), (118, 88, 160)))
    m.bone("skirt3", (0, 10, 0), "skirt2")
    m.cube("skirt3", (-7.6, 5, -6.2), (15.2, 5, 12.4), gown((118, 88, 160), (88, 68, 136)))
    m.cube("skirt3", (-8.6, 0, -7.2), (17.2, 5.5, 14.4), gown((88, 68, 136), (44, 38, 88), True))
    m.bone("train", (0, 8, 6), "skirt3")
    m.cube("train", (-7, 0, 6), (14, 2, 12), gown((90, 72, 140), (50, 42, 92)))
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone("leg_" + n, (s * 2, 25, 0), "hips")
        m.cube("leg_" + n, (0.5 if s > 0 else -3.5, 12, -1.5), (3, 13, 3), cloth((84, 72, 110), (48, 42, 72)))
        m.bone("shin_" + n, (s * 2, 12.5, 0), "leg_" + n)
        m.cube("shin_" + n, (0.5 if s > 0 else -3.5, 0, -1.5), (3, 13, 3), plain((70, 50, 62)))
    m.bone("chest", (0, 29, 0), "hips")
    m.cube("chest", (-3.5, 29, -2), (7, 5, 4), gown((236, 184, 210), (220, 160, 196)))
    m.cube("chest", (-4.5, 33.5, -2.5), (9, 6, 5), gown((240, 196, 216), (224, 168, 200)))
    m.cube("chest", (-4.7, 38.5, -2.7), (9.4, 1.5, 5.4), lambda f, x, y, w, h, r: {"base": (250, 244, 255), "glow": (150, 140, 170)})
    m.cube("chest", (-1.5, 39, -1.5), (3, 3, 3), skin)
    m.bone("head", (0, 41, 0), "chest")
    faces = {
        # Pleased to see you.
        "kind": {(2, 4): 1, (1, 4): 1, (5, 4): 1, (6, 4): 1, (2, 6): 3, (5, 6): 3, (3, 7): 3, (4, 7): 3},
        # Not so pleased. Eyes open.
        "upset": {(1, 3): 2, (2, 3): 2, (5, 3): 2, (6, 3): 2, (1, 4): 4, (2, 4): 2, (5, 4): 2, (6, 4): 4, (3, 6): 3, (4, 6): 3},
        # And this is what people were afraid of.
        "huntress": {(1, 3): 5, (2, 3): 5, (5, 3): 5, (6, 3): 5, (1, 4): 5, (6, 4): 5, (2, 6): 3, (3, 6): 3, (4, 6): 3, (5, 6): 3, (0, 2): 1, (1, 2): 1, (6, 2): 1, (7, 2): 1},
    }
    colours = {1: (74, 54, 92), 2: (250, 248, 255), 3: (196, 90, 126), 4: (96, 84, 170), 5: (190, 220, 255)}

    def features(which):
        def paint(face, x, y, w, h, rng):
            c = faces[which].get((x, y))
            if face == "front":
                if c:
                    return {"base": colours[c], "glow": colours[c] if c == 5 else None}
                if which == "kind" and y == 5 and x in (1, 6):
                    return {"base": (244, 184, 200)}
                if y == 0 or y == 1 and x in (0, 7):
                    return hair(face, x, y, w, h, rng)
            return skin(face, x, y, w, h, rng)
        return paint
    for which in faces:
        m.bone("face_" + which, (0, 41, 0), "head")
        m.cube("face_" + which, (-4, 41, -3.5), (8, 9, 7), features(which))
    m.cube("head", (-4.5, 48.5, -4), (9, 2.5, 8.5), hair)
    m.cube("head", (-4.8, 41, -2), (1, 9, 6), hair)
    m.cube("head", (3.8, 41, -2), (1, 9, 6), hair)
    m.cube("head", (-4.5, 41, 3.5), (9, 9, 1.5), hair)
    m.bone("hair1", (0, 43, 4.5), "head")
    m.cube("hair1", (-5, 32, 3.6), (10, 11, 2), hair)
    m.bone("hair2", (0, 33, 4.5), "hair1")
    m.cube("hair2", (-4.5, 22, 3.4), (9, 11, 2), hair)
    m.bone("hair3", (0, 23, 4.5), "hair2")
    m.cube("hair3", (-3.5, 13, 3.4), (7, 10, 1.5), hair)
    # Flowers, and then, later on, antlers.
    m.bone("flowers", (0, 50, 0), "head")
    for i in range(7):
        a = math.pi * (0.06 + i * 0.147) + math.pi
        x, z = 4.9 * math.cos(a), 4.6 * math.sin(a)
        c = (ROSE, MOON, (255, 232, 170))[i % 3]
        m.cube("flowers", (x - 1, 49.3 + (i % 2) * 0.5, z - 1), (2, 2, 2), lit(c))
    for s in (-1, 1):
        n = "horn_left" if s > 0 else "horn_right"
        m.bone(n, (s * 2.5, 50, 0), "head", (-10, 0, s * 20))
        for o, t in (((2, 50, -0.5), (1, 8, 1)), ((3, 53, -0.5), (4, 1, 1)), ((6, 54, -0.5), (1, 5, 1)), ((2, 57, 0.5), (1, 1, 4)), ((2, 58, 3.5), (1, 6, 1)), ((3, 60, 3.5), (3, 1, 1)), ((5, 61, 3.5), (1, 4, 1))):
            m.cube(n, (o[0] if s > 0 else -o[0] - t[0], o[1], o[2]), t, lit((206, 222, 255)))
        n = "left" if s > 0 else "right"
        m.bone("arm_" + n, (s * 5.7, 38.5, 0), "chest")
        m.cube("arm_" + n, (4.5 if s > 0 else -7, 30, -1.3), (2.5, 9, 2.6), skin)
        m.cube("arm_" + n, (4.2 if s > 0 else -7.4, 34, -1.8), (3.2, 5.5, 3.6), gown((240, 196, 216), (206, 148, 188)))
        m.bone("fore_" + n, (s * 5.7, 30.5, 0), "arm_" + n)
        m.cube("fore_" + n, (4.5 if s > 0 else -7, 21.5, -1.2), (2.4, 9, 2.4), skin)
        m.cube("fore_" + n, (4.3 if s > 0 else -7.3, 20, -1.5), (3, 3, 3), skin)

        def veil(face, x, y, w, h, rng):
            return {"base": shade(lerp((214, 176, 220), (130, 104, 176), y / max(1, h)), 0.9 + 0.2 * rng.random())} if (x * 3 + y) % 9 > y * 0.5 - 2 else {}
        m.bone("sleeve_" + n, (s * 5.7, 30, 0), "fore_" + n)
        m.cube("sleeve_" + n, (4 if s > 0 else -7.5, 15, 1.5), (3.5, 15, 1), veil)
    # Night, off her shoulders, with the stars still in it.

    def night(face, x, y, w, h, rng):
        if side(face) and y > h - 6 and (x * 5) % 7 < (y - h + 6) * 1.1:
            return {}
        if rng.random() < 0.035:
            c = lerp(MOON, (255, 240, 200), rng.random())
            return {"base": c, "glow": c}
        return {"base": shade(lerp((52, 44, 92), (20, 18, 44), min(1, y / max(1, h) + 0.2 * math.sin(x * 1.3))), LIGHT[face])}
    m.bone("mantle", (0, 39, 2.5), "chest")
    m.cube("mantle", (-7, 21, 2.4), (14, 18, 1), night)
    m.cube("mantle", (-7.4, 36, -3), (3.4, 4, 6.4), fur((96, 86, 140), (52, 46, 86), (200, 200, 240)))
    m.cube("mantle", (4, 36, -3), (3.4, 4, 6.4), fur((96, 86, 140), (52, 46, 86), (200, 200, 240)))
    m.bone("mantle2", (0, 21.5, 3), "mantle")
    m.cube("mantle2", (-9, 1, 2.6), (18, 21, 1), night)
    m.bone("bow", (5.7, 21.5, 0), "fore_left")
    for o, t in (((5.2, 17, -1), (1, 9, 1.4)), ((5.2, 26, -0.4), (1, 7, 1)), ((5.2, 33, 1), (1, 6, 1)), ((5.2, 38, 3), (1, 4, 1)), ((5.2, 10, -0.4), (1, 7, 1)), ((5.2, 4, 1), (1, 6, 1)), ((5.2, 1, 3), (1, 4, 1))):
        m.cube("bow", o, t, lambda f, x, y, w, h, r: {"base": shade(lerp((236, 226, 240), (170, 156, 196), r.random()), LIGHT[f]), "glow": (90, 100, 160) if r.random() < 0.2 else None})
    m.bone("knife", (-5.7, 21, 0), "fore_right")
    m.cube("knife", (-6.4, 20, -3), (1.4, 1.4, 4), plain((70, 46, 60)))
    m.cube("knife", (-6.2, 20, -12), (1, 1.6, 9), lit((210, 228, 255)))
    m.save()


def loom():
    """Hers, and she left it in the middle of something."""
    pale = lambda f, x, y, w, h, r: {"base": shade(lerp((226, 214, 212), (184, 168, 174), 0.5 + 0.5 * math.sin((x if h > w else y) * 2.1) * 0.7 + 0.15 * r.random()), LIGHT[f])}
    dark = lambda f, x, y, w, h, r: {"base": shade(lerp((92, 74, 84), (56, 44, 60), 0.5 + 0.5 * math.sin((x if h > w else y) * 1.9)), LIGHT[f])}
    m = Model("vayles_loom", 256, 128)
    m.bone("frame", (0, 0, 0))
    for x in (-20, 18):
        m.cube("frame", (x, 0, -3), (2, 30, 3), dark)
        m.cube("frame", (x, 0, 2), (2, 18, 2), dark)
        m.cube("frame", (x, 15, 0), (2, 2, 2), dark)
        m.cube("frame", (x - 1, 0, -5), (4, 2, 11), dark)
    m.cube("frame", (-21, 29, -3.5), (42, 3, 4), dark)
    m.cube("frame", (-18, 5, -2.5), (36, 2, 2), pale)  # between the posts, and a little further in
    m.cube("frame", (-18, 26, -2.5), (36, 2, 2), pale)
    m.cube("frame", (-3, 32, -2.5), (6, 3, 2), lambda f, x, y, w, h, r: {"base": MOON, "glow": MOON} if f in ("front", "back") and math.hypot(x - 2.5, y - 1) < 1.9 else dark(f, x, y, w, h, r))
    m.bone("threads", (0, 0, 0), "frame")

    def strung(face, x, y, w, h, rng):
        return {"base": shade((222, 232, 250), 0.9 + 0.1 * rng.random()), "glow": (70, 84, 120)} if x % 2 == 0 and face in ("front", "back") else {}
    m.cube("threads", (-17, 7, -1.6), (34, 19, 0.01), strung)
    m.bone("cloth", (0, 7, 0), "frame")
    m.cube("cloth", (-17, 7, -2.2), (34, 19, 1), lambda f, x, y, w, h, r: {"base": shade((255, 255, 255), 0.72 + 0.28 * ((x + y) % 2) + 0.06 * r.random() if (x // 4 + y // 4) % 2 else 0.9 - 0.14 * (x % 2))})
    m.bone("shuttle", (0, 16, -4), "frame")
    m.cube("shuttle", (-4, 15, -4.5), (8, 2, 2), pale)
    m.cube("shuttle", (-2, 15.4, -5), (4, 1.2, 3), lit((200, 214, 255)))
    m.save()
    m = Model("moon_basin", 128, 128)
    m.bone("bowl", (0, 0, 0))

    def carved(face, x, y, w, h, rng):
        c = lerp((216, 214, 228), (164, 162, 186), rng.random() * 0.6 + 0.4 * (y / max(1, h)))
        if side(face) and y == h // 2 and x % 4 != 3:
            return {"base": (150, 176, 232), "glow": (110, 140, 210)}
        return {"base": shade(c, LIGHT[face])}
    m.cube("bowl", (-6, 0, -6), (12, 5, 12), carved)
    m.cube("bowl", (-12, 4, -12), (24, 2, 24), carved)
    for o, t in (((-14, 5, -14), (28, 5, 3)), ((-14, 5, 11), (28, 5, 3)), ((-14, 5, -11), (3, 5, 22)), ((11, 5, -11), (3, 5, 22))):
        m.cube("bowl", o, t, carved)
    m.save()


def plants():
    def dot(im, x, y, c):
        if 0 <= x < im.width and 0 <= y < im.height:
            im.putpixel((int(x), int(y)), (*[max(0, min(255, int(v))) for v in c], 255))
    rng = random.Random(44)
    fern, petal, flax, cap = (Image.new("RGBA", (16, 16)) for _ in range(4))
    for a in (-1.25, -0.8, -0.42, -0.08, 0.3, 0.7, 1.2):
        tall = 15 if abs(a) < 0.5 else 13 if abs(a) < 1 else 11
        for h in range(tall):
            k = h / tall
            x, y = 7.5 + math.sin(a) * h * (0.7 + 0.5 * k), 15 - math.cos(a * 0.9) * h
            c = lerp((40, 62, 74), (112, 150, 158), k)
            dot(fern, x, y, c)
            if h % 2 == 0 and h > 1:
                wide = 2.6 * (1 - k) + 0.6
                for d in range(1, int(wide) + 1):
                    dot(fern, x - d, y + d * 0.4, shade(c, 0.86))
                    dot(fern, x + d, y + d * 0.4, shade(c, 1.06))
    for h in range(8):
        dot(petal, 7 + (h > 4), 15 - h, lerp((44, 62, 66), (86, 116, 112), h / 8))
    for x, y in ((5, 13), (6, 14), (9, 12), (10, 11), (4, 12)):
        dot(petal, x, y, (74, 104, 104))
    for x in range(16):
        for y in range(9):
            d, a = math.hypot(x - 7.5, y - 4), math.atan2(y - 4, x - 7.5)
            if d < 2.9 + 1.4 * math.cos(a * 6):
                dot(petal, x, y, lerp((255, 255, 250), (150, 186, 255), min(1, d / 4)))
    dot(petal, 7, 4, (255, 232, 160)), dot(petal, 8, 4, (255, 232, 160))
    for x0, tall in ((3, 11), (6, 15), (9, 13), (12, 14)):
        for h in range(tall):
            dot(flax, x0 + (h > tall * 0.55), 15 - h, lerp((66, 84, 88), (176, 196, 206), h / tall))
        for d, e in ((0, 0), (-1, 0), (1, 0), (0, -1), (0, 1)):
            dot(flax, x0 + 1 + d, 16 - tall + e, (206, 224, 255) if d or e else (255, 255, 255))
    for cx, tall, wide in ((5, 9, 3.4), (11, 6, 2.6), (8, 3, 1.8)):
        for h in range(tall):
            dot(cap, cx, 15 - h, (200, 190, 214)), dot(cap, cx + (wide > 3), 15 - h, (170, 158, 190))
        for x in range(16):
            for y in range(16):
                dx, dy = (x - cx - (0.5 if wide > 3 else 0)) / wide, (15 - tall - y + 0.6) / (wide * 0.8)
                if dx * dx + dy * dy < 1 and dy > -0.35:
                    dot(cap, x, y, (214, 236, 255) if rng.random() < 0.16 else lerp((170, 120, 220), (96, 66, 160), 0.5 - 0.5 * dy))
    for n, im in (("hushfern", fern), ("moonpetal", petal), ("moonflax", flax), ("duskcap", cap)):
        im.save(out("textures/block", n + ".png"))
        json.dump({"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": "projectmagus:block/" + n}}, open(out("models/block", n + ".json"), "w"), indent="\t")
        json.dump({"variants": {"": {"model": "projectmagus:block/" + n}}}, open(out("blockstates", n + ".json"), "w"), indent="\t")
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "projectmagus:block/" + n}}, open(out("models/item", n + ".json"), "w"), indent="\t")
        item(n, {"type": "minecraft:model", "model": "projectmagus:item/" + n})


def blocks():
    # A lantern, with the moon in it or not.
    for name, inside in (("moon_lantern", (70, 74, 108)), ("moon_lantern_lit", (255, 246, 214))):
        rng = random.Random(8)
        im = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                if x in (0, 15) or y in (0, 15) or x in (7, 8) and name == "moon_lantern" and False:
                    c = lerp((196, 204, 222), (120, 126, 154), rng.random())
                elif x in (1, 14) or y in (1, 14):
                    c = (84, 88, 116)
                else:
                    d = math.hypot(x - 7.5, y - 7.5)
                    c = lerp(inside, shade(inside, 0.72), min(1, d / 7 + 0.15 * rng.random()))
                    if 2.4 < d < 3.6 and x > 6 - (y % 2):
                        c = lerp(c, (255, 255, 255) if "lit" in name else (110, 118, 168), 0.7)
                im.putpixel((x, y), (*[int(v) for v in c], 255))
        im.save(out("textures/block", name + ".png"))
        top = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                top.putpixel((x, y), (*[int(v) for v in lerp((180, 188, 210), (104, 110, 140), rng.random() * 0.6 + 0.4 * (max(abs(x - 7.5), abs(y - 7.5)) / 7.5))], 255))
        top.save(out("textures/block", "moon_lantern_top.png"))
        faces = lambda t, u: {f: {"texture": t, "uv": u} for f in ("north", "south", "east", "west", "up", "down")}
        json.dump({"textures": {"side": "projectmagus:block/" + name, "top": "projectmagus:block/moon_lantern_top", "particle": "projectmagus:block/moon_lantern_top"}, "elements": [
            {"from": [3, 1, 3], "to": [13, 12, 13], "faces": {**faces("#side", [0, 0, 16, 16]), "up": {"texture": "#top", "uv": [3, 3, 13, 13]}, "down": {"texture": "#top", "uv": [3, 3, 13, 13]}}, **({"shade": False} if "lit" in name else {})},
            {"from": [2, 0, 2], "to": [14, 1, 14], "faces": faces("#top", [2, 2, 14, 14])},
            {"from": [1, 12, 1], "to": [15, 13.5, 15], "faces": faces("#top", [0, 0, 16, 16])},
            {"from": [4, 13.5, 4], "to": [12, 15, 12], "faces": faces("#top", [4, 4, 12, 12])},
            {"from": [6.5, 15, 6.5], "to": [9.5, 16, 9.5], "faces": faces("#top", [6, 6, 9, 9])}]}, open(out("models/block", name + ".json"), "w"), indent="\t")
    json.dump({"variants": {"lit=false": {"model": "projectmagus:block/moon_lantern"}, "lit=true": {"model": "projectmagus:block/moon_lantern_lit"}}}, open(out("blockstates", "moon_lantern.json"), "w"), indent="\t")
    for n in ("dusk_arch", "vayles_loom", "moon_basin"):
        json.dump({"variants": {"": {"model": "projectmagus:block/forge_station"}}}, open(out("blockstates", n + ".json"), "w"), indent="\t")


def icons():
    s = {"a": (236, 240, 252), "b": (186, 196, 222), "c": (120, 130, 168), "d": (62, 62, 98), "v": (206, 178, 190), "w": (150, 118, 142), "x": (92, 70, 100), "r": (206, 96, 110), "k": (40, 32, 58), "p": (174, 140, 232), "q": (108, 82, 176), "o": (255, 214, 236), "y": (255, 240, 200), "m": (150, 200, 255), "g": (232, 208, 130), "h": (176, 140, 74), "l": (112, 150, 142), "n": (64, 92, 100)}
    pixel("hart_velvet", ["................", ".....v....v.....", "...v.vw..vw.v...", "...vwvw..vwvw...", "....vvw..vvw....", ".....vw..vw.....", ".....vvvvvw.....", "....vvawwvvw....", "...vvaavwwvvw...", "...vvavvwxwvw...", "...vvvvwxxwww...", "...wvvwwxwwxx...", "....wwwxxwxx....", ".....xxxxxx.....", "................"], s)
    pixel("hound_fang", ["................", "...dd...........", "..dccd..........", "..dcrcd.........", "..dccrcd........", "...dabbcd.......", "...daabbcd......", "....daabbcd.....", ".....daabbd.....", "......daabbd....", ".......daabd....", "........daabd...", ".........daad...", "..........dad...", "...........dd...", "................"], s)
    pixel("moth_silk", ["................", "................", "......dddd......", "....ddabmadd....", "...dabaabmbad...", "..dambbmaabbcd..", "..dabaabbmabcd..", "..dbmaabaabbcd..", "..dabbmabbabcd..", "..dbaabbmabccd..", "...dbmabbabcd...", "....ddbbbccdd...", "......ddddd.aa..", "...........a..a.", "............aa..", "................"], s)
    pixel("mare_hair", ["................", "....kk..k.......", "...kqqkkqk......", "...kqpqqqqk.....", "....kqpqqqqk....", ".....kqpqpqqk...", ".....kqqpqpqk...", "....kgghgghk....", "....khgghggk....", ".....kqqpqqk....", "....kqpqqpqqk...", "...kqpqqkqpqk...", "...kqqkk.kqqqk..", "....kk....kkqk..", "............kk..", "................"], s)
    pixel("dream_silk", ["................", "..........oo....", ".....ooo.oyyo...", "...ooyyooyoo....", "..oyyoooyyo.....", ".oyooaaoyoo.....", ".ooaaaayooao....", "..oaayyaaaaoo...", "..ooyaaoooaayo..", ".oyyaao..ooayyo.", ".oyaaoo...oaayo.", ".ooaayoooooayoo.", "..ooyyaayyaaoo..", "....ooyyyooo....", "......ooo.......", "................"], {"o": (236, 150, 200), "a": (252, 210, 234), "y": (255, 246, 226)})
    pixel("gloam_seal", ["................", ".....bbbbbb.....", "...bbaaaaaabb...", "..baaccccccabb..", "..bacdppppdcab..", ".baadpqddqpdcab.", ".bacppdqqdppcbb.", ".bacpqdyqydqcbb.", ".bacpqdqydqpcbb.", ".bacdpqddqpdcbb.", "..bacdppppdcbc..", "..bbaccccccbcc..", "...bbbaabbbcc...", ".....bccccc.....", "................"], s)
    paper = {"a": (232, 226, 220), "b": (200, 192, 200), "c": (150, 140, 160), "i": (88, 76, 110), "l": (112, 150, 142), "n": (64, 92, 100), "r": (226, 150, 190)}
    pixel("pressed_page", ["................", "...aaaaaaaab....", "...aiiaiiiabl...", "...aaaaaaaabln..", "...aiiiaiilbln..", "...aaaaaalabnn..", "...aiiailabbn...", "...baaalaaabc...", "...biilnaiabc...", "...bbalnarrcc...", "...bilnairrc....", "...bblnaabb.....", "...bbnbbbbb.....", "................"], paper)
    pixel("hide_map", ["................", "..cc.ccc...c....", ".cbaabbaccbac...", ".cabbaaaabbaac..", "..abcbabaabbac..", ".cbaacbbaabaac..", ".cabbacabpqpbc..", ".cbaabbcaapqbc..", "..aabaabcpbqac..", ".cbbaabaaabbac..", ".caabbaabbaabc..", ".cbbaaabbaabc...", "..cbabbaabcb....", "...ccccbac......", ".......cc.......", "................"], {"a": (176, 160, 176), "b": (146, 130, 154), "c": (84, 70, 98), "p": (214, 226, 255), "q": (150, 170, 240)})
    for n in ("hart_velvet", "hound_fang", "moth_silk", "mare_hair", "dream_silk", "gloam_seal", "pressed_page", "hide_map"):
        flat(n)
    # The same ring and the same chain, with something different caught in each.
    stones = dict(hart=((255, 236, 190), (214, 170, 120), (140, 100, 80)), hound=((255, 150, 150), (200, 70, 84), (110, 34, 54)), moth=((236, 250, 255), (140, 200, 255), (70, 110, 190)), mare=((214, 180, 255), (140, 96, 220), (70, 46, 130)), kind=((255, 250, 236), (255, 176, 214), (196, 100, 160)))
    ring = ["................", "......hjjh......", ".....hjxyjh.....", ".....jxyyzj.....", ".....jyyzzj.....", ".....hjyzjh.....", "....bahjjhbc....", "...ba.b..c.cb...", "..ba........cc..", "..ab........bc..", "..ab........bc..", "..bb........cc..", "..bbb......bcc..", "...bbbb..bbcc...", ".....bccccc.....", "................"]
    amulet = ["..b..........c..", ".b............c.", ".b............c.", ".b............c.", "..b..........c..", "..b..........c..", "...b........c...", "....b..jj..c....", ".....bjxyjc.....", ".....jxxyyj.....", "....jxxyyyzj....", "....jxyyyzzj....", "....hjyyzzjh....", ".....hjyzjh.....", "......hjjh......", "................"]
    for essence, (x, y, z) in stones.items():
        metal = {"a": (246, 248, 255), "b": (190, 198, 222), "c": (116, 122, 160), "h": (96, 96, 134), "j": (226, 230, 248)}
        if essence == "kind":
            metal = {"a": (255, 246, 220), "b": (236, 204, 140), "c": (170, 128, 80), "h": (150, 104, 90), "j": (255, 232, 186)}
        colours = {**metal, "x": x, "y": y, "z": z}
        if essence != "kind":
            pixel(essence + "_ring", ring, colours)
            flat(essence + "_ring")
        pixel(essence + "_amulet", amulet, colours)
        flat(essence + "_amulet")


def heavens():
    """A moon with somebody's thumbprint on it, and mist."""
    n = 512
    ys, xs = np.mgrid[0:n, 0:n]
    u, v = (xs - (n - 1) / 2) / (n / 2 - 2), (ys - (n - 1) / 2) / (n / 2 - 2)
    far = np.hypot(u, v)
    # Wrapped round a ball, so that everything is squashed near the edge, as it would be.
    lat = far / np.maximum(1e-6, np.arcsin(np.minimum(1, far))) 
    bx, by = u / np.maximum(0.3, lat), v / np.maximum(0.3, lat)
    rough = fbm(n, 5, 71) * 0.6 + fbm(n, 11, 72) * 0.28 + fbm(n, 34, 73) * 0.12
    fine = fbm(n, 60, 74)
    smooth = lambda a, lo, hi: np.clip((a - lo) / (hi - lo), 0, 1) ** 2 * (3 - 2 * np.clip((a - lo) / (hi - lo), 0, 1))
    seas = smooth(rough, 0.46, 0.68) * 0.7
    for cx, cy, r in ((-0.34, -0.3, 0.34), (0.22, -0.42, 0.24), (0.38, 0.05, 0.2), (-0.1, 0.3, 0.22)):
        seas = np.maximum(seas, (1 - smooth(np.hypot(bx - cx, by - cy) + (rough - 0.5) * 0.9, r * 0.45, r * 1.15)) * 0.9)
    height = (rough - 0.5) * 0.1 - seas * 0.03 + (fine - 0.5) * 0.008
    light = np.zeros((n, n))
    rng = random.Random(75)
    craters = [(0.12, 0.62, 0.115, 1), (-0.52, 0.2, 0.075, 1), (0.6, -0.36, 0.06, 0.8)]
    craters += [(rng.uniform(-1.3, 1.3), rng.uniform(-1.3, 1.3), 0.012 + 0.06 * rng.random() ** 3, rng.uniform(0, 0.5)) for _ in range(230)]
    for cx, cy, r, rays in craters:
        d = np.hypot(bx - cx, by - cy) / r
        bowl = np.where(d < 1, -0.9 * (1 - d * d), 0) + np.exp(-((d - 1) / 0.2) ** 2) * 0.55
        height = height + bowl * r * 1.5
        light += np.exp(-(d / 1.5) ** 2) * 0.25 * rays
        if r > 0.055:
            a = np.arctan2(by - cy, bx - cx)
            spokes = np.clip(np.sin(a * 11 + cx * 9) * 0.5 + np.sin(a * 17 + 2) * 0.4 + 0.1, 0, 1)
            light += spokes * np.exp(-d / 3.2) * (d > 0.9) * 0.6 * rays
    gy, gx = np.gradient(height * n / 2)
    relief = np.clip(1 - (gx * 0.75 + gy * 0.65) * 0.2, 0.62, 1.12)
    k = np.clip(seas * 0.85 + 0.3 * rough + 0.16 * (fine - 0.5) - light, 0, 1)[..., None]
    c = np.array([255, 250, 240.]) * (1 - k) + np.array([172, 164, 212.]) * k
    c = c * (relief * (1 - 0.3 * np.clip(far, 0, 1) ** 5))[..., None]
    edge = np.clip((1 - far) * (n / 2) / 1.5 + 0.5, 0, 1)
    im = np.dstack([np.clip(c, 0, 255), edge * 255]).astype(np.uint8)
    Image.fromarray(im).save(out("textures/fx", "dusk_moon.png"))
    with open(out("textures/fx", "dusk_moon.png.mcmeta"), "w") as f:
        f.write('{"texture": {"blur": true, "clamp": true}}\n')
    wide, tall = 256, 64
    a, b = fbm(256, 6, 81), fbm(256, 15, 82)
    im = np.zeros((tall, wide, 4), np.uint8)
    for y in range(tall):
        v = y / tall
        for x in range(wide):
            # Goes round without a join.
            k = x / wide
            p = a[y, x] * (1 - k) + a[y, (x + 128) % 256] * k if x > 128 else a[y, x] * (1 - k) + a[y, (x + 128) % 256] * k
            q = 0.65 * p + 0.35 * b[y, x]
            m = max(0, min(1, (q - 0.34) * 2.3)) * math.sin(math.pi * min(1, v * 1.02)) ** 1.3
            im[y, x] = (255, 255, 255, int(255 * m))
    Image.fromarray(im).save(out("textures/fx", "dusk_mist.png"))
    # A hoof, and then another one.
    im = Image.new("RGBA", (16, 16))
    rows = ["................", "...aa......aa...", "..aaaa....aaaa..", ".aaaaa....aaaaa.", ".aaaaaa..aaaaaa.", ".aaaaaa..aaaaaa.", ".aaaaaa..aaaaaa.", ".aaaaaa..aaaaaa.", "..aaaaa..aaaaa..", "..aaaaa..aaaaa..", "...aaa....aaa...", "................", "....aa....aa....", "...aaa....aaa...", "....aa....aa....", "................"]
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c == "a":
                im.putpixel((x, y), (255, 255, 255, 255))
    im.save(out("textures/fx", "hoofprint.png"))
    # An eye, shut, half open and open, for the corner of the screen.
    for i, rows in enumerate((["................", "................", "................", "................", "................", "................", "................", "a..............a", ".aa..........aa.", "..aaaa....aaaa..", "..a.aaaaaaaa.a..", ".a..a..aa..a..a.", "....a..aa..a....", "................", "................", "................"],
                              ["................", "................", "................", "................", "................", "....aaaaaaaa....", "..aaaaaaaaaaaa..", ".aaa..bbbb..aaa.", "aa...bbccbb...aa", ".aa..bbccbb..aa.", "..aaa.bbbb.aaa..", "....aaaaaaaa....", "................", "................", "................", "................"],
                              ["................", "................", "......aaaa......", "....aaaaaaaa....", "...aaa....aaa...", "..aa..bbbb..aa..", ".aa..bbccbb..aa.", "aa...bccccb...aa", "aa...bccccb...aa", ".aa..bbccbb..aa.", "..aa..bbbb..aa..", "...aaa....aaa...", "....aaaaaaaa....", "......aaaa......", "................", "................"])):
        pixel("eye_" + str(i), rows, {"a": (255, 255, 255), "b": (200, 200, 200), "c": (70, 70, 70)}, "textures/gui/sprites/hud")


kiln_art.EGGS.update({"dusk_hound": ((62, 54, 94), (255, 120, 140)), "huntsman": ((46, 40, 66), (206, 224, 255)), "nightmare": ((24, 20, 36), (236, 230, 250)), "dusk_hart": ((126, 100, 128), (220, 200, 190)), "moon_moth": ((214, 224, 246), (120, 130, 200)),
                      "hushed_cub": ((106, 112, 120), (222, 132, 120)), "hushed_stalker": ((62, 72, 84), (150, 160, 214)), "hushed_seer": ((128, 118, 156), (236, 230, 244)), "kind_vayle": ((226, 168, 200), (92, 72, 140))})


def build():
    beasts()
    hunt()
    hushed()
    vayle()
    loom()
    plants()
    blocks()
    icons()
    heavens()


if __name__ == "__main__":
    build()
    kiln_art.eggs()
