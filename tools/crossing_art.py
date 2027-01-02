"""Everybody in the Crossing, and everything that they're trying to sell you. And the man who has come about the money.

Run by tools/art.py, or by itself: cd tools && python3 crossing_art.py
"""
import json, math, random
from PIL import Image
from art import Model, lerp, out, shade
import kiln_art
from kiln_art import LIGHT, flat, iron, item, pixel, side, wood
from gloam_art import cloth, lit, plain
import wear_art

LAMP, INK, PARCHMENT, BLOOD = (255, 206, 120), (24, 18, 24), (236, 222, 188), (206, 44, 40)
BRASS = iron((214, 172, 84), (136, 96, 44), (255, 228, 150))
DARKIRON = iron((74, 72, 84), (36, 34, 44), (120, 118, 134))
SKINS = ((226, 180, 146), (168, 116, 82), (120, 80, 60), (236, 204, 180), (196, 150, 116))


def skin(c):
    return lambda f, x, y, w, h, r: {"base": shade(c, LIGHT[f] * (0.95 + 0.07 * r.random()))}


def striped(a, b, every=2):
    return lambda f, x, y, w, h, r: {"base": shade(a if x // every % 2 == 0 else b, LIGHT[f] * (0.92 + 0.1 * r.random()))}


def patched(a, b, c):
    under = cloth(a, b)

    def paint(f, x, y, w, h, r):
        if side(f) and (x // 3 * 5 + y // 4 * 7) % 11 == 0:
            edge = x % 3 in (0,) or y % 4 in (0,)
            return {"base": shade(lerp(c, a, 0.3) if edge else c, LIGHT[f])}
        return under(f, x, y, w, h, r)
    return paint


def face(c, hair=None, beard=None, eyes=(40, 30, 34)):
    def paint(f, x, y, w, h, r):
        if f != "front":
            return {"base": shade(hair if hair and (f == "up" or y < h - 2 and f != "down") else c, LIGHT[f] * (0.9 + 0.12 * r.random()))}
        if hair and y < 2:
            return {"base": shade(hair, 0.9 + 0.15 * r.random())}
        if y == 4 and x in (1, w - 2):
            return {"base": eyes}
        if y == 4 and x in (2, w - 3):
            return {"base": (240, 236, 230)}
        if beard and (y > 5 or y == 5 and x in (0, w - 1)):
            return {"base": shade(beard, 0.85 + 0.2 * r.random())}
        if y == 6 and 2 < x < w - 3:
            return {"base": shade(c, 0.72)}
        return {"base": shade(c, 0.97 + 0.05 * r.random())}
    return paint


def person(m, tall, broad, coat, legs, arms, head, boots=(60, 42, 36), hands=(200, 156, 126), deep=4, skirt=None):
    """tall is the top of the shoulders, and the head goes on from there."""
    hip = tall * 0.5
    m.bone("root", (0, 0, 0))
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone("leg_" + n, (s * broad * 0.5, hip, 0), "root")
        wide = max(2, broad * 0.85)
        m.cube("leg_" + n, (0.15 if s > 0 else -0.15 - wide, 0, -wide / 2), (wide, hip, wide), lambda f, x, y, w, h, r: plain(boots)(f, x, y, w, h, r) if y > h * 0.66 or f == "down" else legs(f, x, y, w, h, r))
    m.bone("chest", (0, hip, 0), "root")
    m.cube("chest", (-broad, hip, -deep / 2), (2 * broad, tall - hip, deep), coat)
    if skirt:
        m.bone("skirt", (0, hip + 1, 0), "root")
        m.cube("skirt", (-broad - 0.5, hip - skirt, -deep / 2 - 0.5), (2 * broad + 1, skirt + 1, deep + 1), coat)
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        thick = max(2.4, broad * 0.75)
        x = broad if s > 0 else -broad - thick
        m.bone("arm_" + n, (s * (broad + thick / 2), tall - 1, 0), "chest")
        m.cube("arm_" + n, (x, tall * 0.74, -thick / 2), (thick, tall * 0.26, thick), arms)
        m.bone("fore_" + n, (s * (broad + thick / 2), tall * 0.75, 0), "arm_" + n)
        m.cube("fore_" + n, (x, tall * 0.5, -thick / 2), (thick, tall * 0.26, thick), lambda f, x, y, w, h, r: plain(hands)(f, x, y, w, h, r) if y > h - 3 or f == "down" else arms(f, x, y, w, h, r))
    m.bone("head", (0, tall, 0), "chest")
    m.cube("head", (-4, tall, -4), (8, 8, 8), head)


def hat(m, tall, brim, high, paint, band, wide=3.5, tilt=0):
    m.bone("hat", (0, tall + 6.5, 0), "head", (tilt, 0, 0))
    m.cube("hat", (-brim, tall + 6.5, -brim), (2 * brim, 1, 2 * brim), paint)
    m.cube("hat", (-wide - 0.8, tall + 7.4, -wide - 0.8), (2 * wide + 1.6, 1.5, 2 * wide + 1.6), band)
    m.cube("hat", (-wide, tall + 8, -wide), (2 * wide, high, 2 * wide), paint)


def folk():
    """Five people, who between them run everything."""
    looks = (
        dict(coat=patched((122, 84, 60), (80, 52, 44), (84, 120, 116)), legs=cloth((92, 80, 84), (58, 50, 62)), skin=0, hair=(96, 60, 40), beard=None, hat=((98, 70, 50), (196, 64, 50), 6, 3)),
        dict(coat=striped((226, 214, 186), (190, 76, 62)), legs=cloth((70, 60, 74), (46, 40, 54)), skin=2, hair=(38, 30, 34), beard=(44, 34, 38), hat=((240, 234, 220), (210, 200, 186), 4.5, 6)),
        dict(coat=cloth((66, 74, 128), (40, 42, 84), (232, 190, 96)), legs=cloth((60, 50, 70), (40, 34, 52)), skin=3, hair=(206, 200, 206), beard=(214, 210, 216), hat=((62, 68, 118), (232, 190, 96), 5, 8)),
        dict(coat=cloth((52, 116, 104), (30, 72, 74), (240, 214, 140)), legs=cloth((84, 62, 52), (58, 42, 40)), skin=1, hair=(150, 70, 44), beard=None, hat=None),
        dict(coat=cloth((170, 52, 56), (104, 28, 42), (250, 212, 120)), legs=striped((50, 42, 52), (76, 64, 76)), skin=4, hair=(30, 26, 32), beard=(30, 26, 32), hat=((40, 34, 42), (200, 60, 54), 5.5, 5)))
    for i, look in enumerate(looks):
        m = Model(f"stallkeeper_{i}", 128, 128)
        c = SKINS[look["skin"]]
        person(m, 24, 4, look["coat"], look["legs"], look["coat"], face(c, look["hair"], look["beard"]), hands=c, skirt=7)
        m.cube("chest", (-4.3, 12, -2.4), (8.6, 1.6, 4.8), plain((66, 46, 38)))
        m.cube("chest", (-0.9, 11.8, -2.8), (1.8, 2, 1), BRASS)
        if look["hat"]:
            a, b, brim, high = look["hat"]
            hat(m, 24, brim, high, cloth(a, shade(a, 0.66)), plain(b), tilt=-4)
        else:
            # A scarf instead, tied at the back.
            m.cube("head", (-4.4, 28, -4.4), (8.8, 4.6, 8.8), striped((240, 190, 84), (206, 96, 60), 2))
            m.cube("head", (-1.5, 26, 4), (3, 5, 2), striped((240, 190, 84), (206, 96, 60), 2))
            m.cube("head", (-4.8, 25.8, -0.5), (1, 2, 1), BRASS)
            m.cube("head", (3.8, 25.8, -0.5), (1, 2, 1), BRASS)
        if i == 0:
            # Everything they own is on their back.
            m.bone("pack", (0, 20, 2), "chest")
            m.cube("pack", (-5, 12, 2.2), (10, 12, 6), patched((140, 112, 74), (98, 74, 54), (108, 62, 52)))
            m.cube("pack", (-6, 24, 3), (12, 3, 4), striped((120, 60, 54), (190, 160, 110), 3))
            m.cube("pack", (5, 14, 3.5), (2, 4, 3), BRASS)
            m.cube("pack", (-6.6, 10, 4), (1.4, 12, 1.4), wood)
        if i == 2:
            m.cube("head", (-3.2, 27.2, -4.7), (2.6, 2.6, 1), lambda f, x, y, w, h, r: {"base": (236, 200, 110)} if x in (0, w - 1) or y in (0, h - 1) else {"base": (170, 214, 230)})
            m.cube("head", (0.6, 27.2, -4.7), (2.6, 2.6, 1), lambda f, x, y, w, h, r: {"base": (236, 200, 110)} if x in (0, w - 1) or y in (0, h - 1) else {"base": (170, 214, 230)})
        m.save()


def footpad():
    m = Model("footpad", 128, 128)
    coat = patched((62, 58, 66), (36, 34, 44), (88, 62, 54))

    def hidden(f, x, y, w, h, r):
        if f == "front" and y in (3, 4):
            if x in (1, 2, 5, 6) and y == 4:
                return {"base": (255, 226, 150), "glow": (230, 180, 90)} if x in (2, 5) else {"base": (240, 236, 230)}
            return {"base": shade(SKINS[0], 0.85)}
        if f == "front" and y > 4:
            return {"base": shade((150, 50, 46), 0.85 + 0.2 * r.random() - 0.12 * ((x + y) % 3 == 0))}
        return {"base": shade((40, 36, 44), LIGHT[f])}
    person(m, 21.5, 3.2, coat, cloth((58, 48, 50), (38, 32, 38)), coat, hidden, hands=(92, 70, 60), deep=4, skirt=5)
    m.cube("chest", (-4, 19, -3), (8, 3, 6), cloth((150, 50, 46), (96, 28, 34)))
    m.cube("head", (-4.5, 27.4, -4.5), (9, 2.6, 9), cloth((58, 54, 62), (34, 32, 42)))
    m.cube("head", (-4.5, 25, 1), (9, 3, 3.6), cloth((58, 54, 62), (34, 32, 42)))
    m.bone("tail", (0, 20, 3), "chest")
    m.cube("tail", (-1.5, 11, 3), (3, 9, 1), cloth((150, 50, 46), (96, 28, 34), rag=3))
    for s in (-1, 1):
        n = "right" if s < 0 else "left"
        m.bone("knife_" + n, (s * 4.4, 11.4, 0), "fore_" + n)
        m.cube("knife_" + n, (s * 4.4 - 0.5, 10.6, -2.4), (1, 1.4, 3), wood)
        m.cube("knife_" + n, (s * 4.4 - 0.4, 10.8, -8), (0.8, 1.2, 6), iron((206, 210, 222), (150, 154, 170), (255, 255, 255)))
    m.cube("chest", (-3.8, 9.6, -2.6), (2.5, 3, 1.5), plain((110, 78, 50)))
    m.save()


def bailiff():
    m = Model("bailiff", 128, 128)
    coat = cloth((48, 40, 46), (26, 22, 30), BLOOD)
    plate = DARKIRON

    def grille(f, x, y, w, h, r):
        if f == "front" and 2 <= y <= 5 and x not in (0, w - 1):
            return {"base": (255, 96, 60), "glow": (255, 80, 44)} if y in (3,) and x in (2, 5) else {"base": (14, 12, 16)} if x % 2 == 0 else plate(f, x, y, w, h, r)
        return plate(f, x, y, w, h, r)
    person(m, 28, 5, coat, plain((40, 36, 42)), plain((54, 46, 52)), grille, boots=(34, 30, 34), hands=(70, 68, 80), deep=6, skirt=9)
    m.cube("chest", (-5.5, 17, -3.8), (11, 9, 1.5), plate)
    m.cube("chest", (-1.6, 15, -4.3), (3.2, 10, 1), lambda f, x, y, w, h, r: {"base": shade(PARCHMENT, 0.95)} if (y % 3 or x % 3 == 0) else {"base": (120, 90, 80)})
    for s in (-1, 1):
        m.cube("chest", (4.6 if s > 0 else -10.6, 24, -3.5), (6, 4, 7), plate)
        m.cube("chest", (5.6 if s > 0 else -9.6, 28, -1), (4, 1.4, 2), lit((180, 40, 36)))
    # A tall hat, which is part of the uniform.
    hat(m, 28, 6, 8, cloth((34, 28, 34), (18, 16, 22)), plain(BLOOD), wide=3.8)
    m.cube("hat", (-1.2, 36, -4.9), (2.4, 2.4, 1), BRASS)
    # What he stamps things with.
    m.bone("stamp", (-6.9, 14.6, 0), "fore_right")
    m.cube("stamp", (-7.6, 1, -0.7), (1.4, 22, 1.4), wood)
    m.cube("stamp", (-9.9, -5.5, -3), (6, 6.5, 6), plate)
    m.cube("stamp", (-10.4, -7.2, -3.5), (7, 2, 7), lambda f, x, y, w, h, r: {"base": shade(BLOOD, 0.8 + 0.3 * r.random()), "glow": shade(BLOOD, 0.45)})
    m.cube("stamp", (-8.3, 22.5, -1.4), (2.8, 2.8, 2.8), BRASS)
    m.bone("coil", (6.9, 14, 0), "fore_left")
    for i in range(3):
        m.cube("coil", (4.4, 11.5 - i * 1.7, -2.6), (5, 1.4, 5.2), lambda f, x, y, w, h, r: {} if f in ("up", "down") and 0 < x < w - 1 and 0 < y < h - 1 else plate(f, x, y, w, h, r))
    m.save()


def troll():
    m = Model("toll_troll", 256, 128)

    def hide(f, x, y, w, h, r):
        n = 0.5 + 0.5 * math.sin(x * 0.9 + 1.7 * math.sin(y * 0.6))
        c = lerp((126, 138, 112), (82, 92, 84), min(1, 0.5 * n + 0.4 * r.random()))
        if (x * 7 + y * 3) % 23 == 0:
            c = lerp(c, (64, 74, 62), 0.7)
        if f == "up" and r.random() < 0.55:
            c = lerp((96, 138, 66), (62, 96, 50), r.random())
        return {"base": shade(c, LIGHT[f])}

    def slab(f, x, y, w, h, r):
        seam = y % 5 == 0 or (x + (y // 5 % 2) * 4) % 8 == 0
        return {"base": shade(lerp((132, 130, 134), (96, 94, 102), r.random()) if not seam else (70, 68, 76), LIGHT[f])}

    def look(f, x, y, w, h, r):
        if f == "front" and y in (3, 4) and x in (2, 3, w - 4, w - 3):
            return {"base": (255, 214, 96), "glow": (230, 170, 60)} if x in (3, w - 4) else {"base": (40, 40, 36)}
        if f == "front" and y == h - 3 and 1 < x < w - 2:
            return {"base": (50, 42, 42)}
        return hide(f, x, y, w, h, r)
    m.bone("root", (0, 0, 0))
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone("leg_" + n, (s * 6, 15, 1), "root")
        m.cube("leg_" + n, (1.5 if s > 0 else -10.5, 0, -4), (9, 15, 9), hide)
        for t in range(3):
            m.cube("leg_" + n, ((2 if s > 0 else -10) + t * 2.8, 0, -6), (2.4, 2.4, 2.4), plain((70, 62, 56)))
    m.bone("chest", (0, 14, 1), "root")
    m.cube("chest", (-11, 13, -6), (22, 12, 14), hide)
    m.cube("chest", (-13, 24, -7), (26, 14, 16), hide)
    m.cube("chest", (-11.5, 12, -6.6), (23, 4, 15.2), patched((104, 78, 54), (70, 50, 42), (142, 112, 74)))
    # Bits of every bridge it has ever had.
    m.cube("chest", (-9, 27, 8), (18, 12, 5), slab)
    m.cube("chest", (-5, 38, 2), (10, 5, 9), slab)
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.cube("chest", (10 if s > 0 else -18, 33, -5), (8, 6, 11), slab)
        m.bone("arm_" + n, (s * 15, 34, 0), "chest")
        m.cube("arm_" + n, (11.5 if s > 0 else -19.5, 20, -4), (8, 15, 8), hide)
        m.bone("fore_" + n, (s * 15.5, 21, 0), "arm_" + n)
        m.cube("fore_" + n, (10.5 if s > 0 else -20.5, 7, -5), (10, 15, 10), hide)
        for t in range(3):
            m.cube("fore_" + n, ((11 if s > 0 else -20) + t * 3.1, 3.5, -4.5), (2.8, 4.5, 6), hide)
    m.bone("head", (0, 34, -6), "chest")
    m.cube("head", (-6, 30, -17), (12, 11, 11), look)
    m.cube("head", (-1.8, 31.5, -20.5), (3.6, 5, 4), hide)
    m.bone("jaw", (0, 32, -9), "head")
    m.cube("jaw", (-6.5, 27, -18), (13, 5, 10), hide)
    for s in (-1, 1):
        m.cube("jaw", (4 if s > 0 else -6, 31.5, -18.4), (2, 4, 2), plain((232, 222, 190)))
        m.cube("head", (6 if s > 0 else -11, 33.5, -12), (5, 3.5, 1.2), hide)
    m.cube("head", (-4.5, 40.6, -15), (9, 1.5, 8), plain((86, 128, 58)))
    m.bone("lamp", (0, 41, 5), "chest")
    m.cube("lamp", (8.5, 30, 12.5), (4, 5, 4), lambda f, x, y, w, h, r: BRASS(f, x, y, w, h, r) if x in (0, w - 1) or y in (0, h - 1) else {"base": LAMP, "glow": LAMP})
    m.cube("lamp", (10, 35, 14), (1, 5, 1), DARKIRON)
    m.save()


def snail():
    m = Model("pack_snail", 256, 128)

    def slug(f, x, y, w, h, r):
        c = lerp((196, 176, 140), (150, 126, 104), 0.5 + 0.5 * math.sin(x * 1.1 + y * 0.8 + 2 * r.random()))
        return {"base": shade(c if f != "down" else (210, 190, 160), LIGHT[f])}

    def shell(f, x, y, w, h, r):
        if f in ("left", "right"):
            # Round and round, which is how you can tell how old it is.
            dx, dy = x - w / 2 + 0.5, y - h / 2 + 0.5
            d, a = math.hypot(dx, dy), math.atan2(dy, dx)
            if d > w / 2 + 0.4:
                return {"base": shade((96, 62, 70), LIGHT[f])}
            turn = (d / 2.6 - a / (2 * math.pi)) % 1
            c = lerp((206, 112, 86), (126, 58, 70), turn) if turn > 0.16 else (70, 38, 50)
            return {"base": shade(c, LIGHT[f] * (0.95 + 0.1 * r.random()))}
        return {"base": shade(lerp((176, 92, 80), (110, 54, 66), 0.5 * r.random() + 0.5 * (y % 4 == 0)), LIGHT[f])}
    m.bone("body", (0, 0, 0))
    m.cube("body", (-5, 0, -14), (10, 5, 28), slug)
    m.cube("body", (-3.5, 0, 14), (7, 3, 7), slug)
    m.bone("neck", (0, 4, -12), "body")
    m.cube("neck", (-4, 2, -20), (8, 8, 9), slug)
    m.cube("neck", (-3, 3.5, -21), (6, 3, 1), plain((120, 96, 80)))
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone("eye_" + n, (s * 2.4, 9.5, -18), "neck", (-16, 0, s * 12))
        m.cube("eye_" + n, (s * 2.4 - 0.6, 9.5, -18.6), (1.2, 7, 1.2), slug)
        m.cube("eye_" + n, (s * 2.4 - 1.3, 16, -19.3), (2.6, 2.6, 2.6), lambda f, x, y, w, h, r: {"base": (30, 26, 32)} if f == "front" and x == 1 and y == 1 else {"base": (240, 234, 214)})
    m.bone("shell", (0, 5, 2), "body")
    m.cube("shell", (-7, 4, -9), (14, 20, 20), shell)
    m.cube("shell", (-8, 7, -6), (16, 14, 14), shell)
    m.cube("shell", (-5, 24, -5), (10, 1.5, 12), shell)
    # And the post.
    m.bone("pack", (0, 24, 1), "shell")
    strap = plain((74, 50, 40))
    for z in (-4, 5):
        m.cube("pack", (-8.3, 3.8, z), (16.6, 21, 1.4), strap)
    m.cube("pack", (-6, 25, -5), (12, 5, 11), patched((150, 118, 78), (106, 80, 56), (176, 70, 56)))
    m.cube("pack", (-4, 30, -3), (7, 4, 6), plain((196, 158, 104)))
    m.cube("pack", (-0.9, 30, -3.1), (1, 4.2, 6.2), plain((176, 50, 46)))
    m.cube("pack", (3.5, 30, 0), (3, 7, 3), plain(PARCHMENT))
    for s in (-1, 1):
        m.cube("pack", (8 if s > 0 else -13, 9, -4), (5, 8, 9), patched((124, 92, 62), (86, 62, 48), (84, 112, 116)))
    m.bone("lamp", (0, 27, -7), "pack")
    m.cube("lamp", (-0.5, 26.5, -12), (1, 1, 7), wood)
    m.cube("lamp", (-1.8, 21.5, -13.5), (3.6, 4.6, 3.6), lambda f, x, y, w, h, r: BRASS(f, x, y, w, h, r) if x in (0, w - 1) or y in (0, h - 1) else {"base": LAMP, "glow": LAMP})
    m.save()


def collector():
    """All coat. What there is inside it is mostly paperwork."""
    m = Model("collector", 256, 256)

    def coat(f, x, y, w, h, r):
        fold = 0.5 + 0.5 * math.sin(x * 1.3 + 0.7 * math.sin(y * 0.3))
        c = lerp((46, 36, 44), (16, 12, 20), min(1, 0.75 * fold + 0.25 * r.random()))
        if side(f) and y >= h - 2:
            c = BLOOD
        return {"base": shade(c, LIGHT[f])}

    def bills(f, x, y, w, h, r):
        """Pages of it, all overlapping."""
        row, col = y // 5, (x + (y // 5 % 2) * 2) // 4
        k = ((row * 7 + col * 13) % 5) / 5
        c = lerp(PARCHMENT, (176, 150, 116), k)
        if y % 5 == 4 or (x + (y // 5 % 2) * 2) % 4 == 3:
            c = shade(c, 0.68)
        elif y % 5 in (1, 3) and r.random() < 0.7:
            c = lerp(c, INK, 0.62) if (row + col) % 4 else lerp(c, BLOOD, 0.8)
        if side(f) and y >= h - 5 and (x * 7 + len(f)) % 5 < (y - h + 6) * 0.9:
            return {}
        return {"base": shade(c, LIGHT[f])}
    m.bone("root", (0, 0, 0))
    m.bone("skirt", (0, 30, 0), "root")
    m.cube("skirt", (-7, 20, -5), (14, 12, 10), coat)
    m.cube("skirt", (-8, 11, -6), (16, 11, 12), bills)
    m.cube("skirt", (-9.5, 0.5, -7.5), (19, 12, 15), bills)
    m.bone("train", (0, 24, 5), "skirt")
    m.cube("train", (-8, 1, 6), (16, 24, 2), bills)
    m.bone("chest", (0, 31, 0), "root")
    m.cube("chest", (-7, 31, -4.5), (14, 12, 9), coat)
    m.cube("chest", (-9, 42, -5.5), (18, 9, 11), coat)
    m.cube("chest", (-2.6, 33, -5.2), (5.2, 17, 1), lambda f, x, y, w, h, r: {"base": shade((226, 218, 206), LIGHT[f])} if y % 4 else {"base": (255, 214, 120), "glow": (120, 90, 40)} if x in (2, 3) else {"base": (196, 186, 176)})
    # A chain, with what looks like a pocket watch on the end. It's a set of scales.
    m.cube("chest", (-7.3, 36, -5.3), (5, 1, 1), BRASS)
    m.cube("chest", (-8.6, 32.6, -5.6), (2.4, 3.4, 1.2), BRASS)
    for s in (-1, 1):
        m.cube("chest", (7.4 if s > 0 else -12.4, 46, -5), (5, 6, 10), coat)
    m.bone("collar", (0, 51, 0), "chest")
    m.cube("collar", (-7, 50, -4.5), (1.4, 11, 11), coat)
    m.cube("collar", (5.6, 50, -4.5), (1.4, 11, 11), coat)
    m.cube("collar", (-7, 50, 5.4), (14, 12, 1.4), coat)
    m.bone("head", (0, 51, 0), "chest")

    def nobody(f, x, y, w, h, r):
        if f == "front":
            if y in (3, 4) and x in (2, 3):
                return {"base": (20, 14, 18)}
            if y == 7 and 1 < x < w - 2:
                return {"base": (90, 26, 30)}
            return {"base": shade((206, 196, 190), 0.9 + 0.1 * r.random())}
        return {"base": shade((60, 50, 58), LIGHT[f])}
    m.cube("head", (-4, 51, -4.5), (8, 9, 8), nobody)
    # Just the one lens. There isn't an eye behind it, there's a light.
    m.cube("head", (0.6, 54.6, -5.4), (3, 3, 1), lambda f, x, y, w, h, r: {"base": (255, 110, 80), "glow": (255, 70, 46)} if x == 1 and y == 1 else {"base": (226, 180, 90)})
    m.cube("head", (-1, 50.4, -6.4), (2, 4, 3), plain((206, 196, 190)))
    m.cube("head", (-5.5, 59.5, -6), (11, 1.2, 11), cloth((38, 30, 38), (18, 14, 22)))
    m.cube("head", (-4, 60.5, -4.5), (8, 3, 8), plain(BLOOD))
    m.cube("head", (-4, 63, -4.5), (8, 11, 8), cloth((38, 30, 38), (18, 14, 22)))
    # Receipts, on a spike.
    m.cube("head", (-3, 74, -3.5), (6, 1, 6), plain(PARCHMENT))
    m.cube("head", (-2.4, 75, -3), (6, 1, 5), plain(shade(PARCHMENT, 0.85)))
    m.cube("head", (-0.5, 74, -1), (1, 5, 1), DARKIRON)
    sleeve = coat
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone("arm_" + n, (s * 11, 49, 0), "chest")
        m.cube("arm_" + n, (9 if s > 0 else -13, 36, -2), (4, 14, 4), sleeve)
        m.bone("fore_" + n, (s * 11, 37, 0), "arm_" + n)
        m.cube("fore_" + n, (8.4 if s > 0 else -13.6, 25, -2.6), (5.2, 13, 5.2), sleeve)
        m.cube("fore_" + n, (9.5 if s > 0 else -12.5, 23.5, -1.5), (3, 2, 3), plain((226, 218, 206)))
        m.bone("hand_" + n, (s * 11, 23.5, 0), "fore_" + n)
        m.cube("hand_" + n, (9.7 if s > 0 else -12.3, 20, -1.2), (2.6, 3.6, 2.4), plain((206, 196, 190)))
        for f_ in range(3):
            m.cube("hand_" + n, ((9.7 if s > 0 else -12.3) + f_ * 0.9, 15.5, -0.8), (0.8, 5, 1), plain((206, 196, 190)))
        # Two more, further down, which do the writing.
        m.bone("under_" + n, (s * 7, 39, -2), "chest")
        m.cube("under_" + n, (6 if s > 0 else -9, 28, -3.5), (3, 12, 3), sleeve)
        m.bone("wrist_" + n, (s * 7.5, 29, -2), "under_" + n)
        m.cube("wrist_" + n, (5.8 if s > 0 else -9.2, 19, -3.7), (3.4, 11, 3.4), sleeve)
        m.cube("wrist_" + n, (6.3 if s > 0 else -8.7, 16, -3), (2.4, 3.4, 2), plain((206, 196, 190)))
    # It was a pen. It has been sharpened a great many times.
    m.bone("scythe", (-11, 20, 0), "hand_right")
    m.cube("scythe", (-11.7, -18, -0.7), (1.4, 66, 1.4), lambda f, x, y, w, h, r: {"base": shade(lerp((236, 228, 214), (170, 156, 150), y / h), LIGHT[f])})

    def barb(f, x, y, w, h, r):
        if f in ("up", "down"):
            return {}
        u = x if f == "left" else w - 1 - x
        edge = h * 0.5 * (1 - abs(u / w - 0.4) * 1.5)
        if abs(y - h / 2) > edge or (u * 3 + y) % 9 == 0 and abs(y - h / 2) > edge * 0.5:
            return {}
        return {"base": shade(lerp((70, 30, 40), (24, 14, 24), r.random()), 1)}
    m.cube("scythe", (-11.2, 22, -7), (0.01, 26, 14), barb)
    m.bone("nib", (-11, -18, 0), "scythe", (-62, 0, 0))
    steel = lambda f, x, y, w, h, r: {"base": shade(lerp((226, 200, 130), (150, 110, 60), r.random()), LIGHT[f])} if y < h - 2 else {"base": (255, 80, 60), "glow": (255, 50, 36)}
    m.cube("nib", (-12, -38, -3), (2, 20, 6), steel)
    m.cube("nib", (-11.6, -46, -2), (1.2, 9, 4), steel)
    m.cube("nib", (-11.5, -51, -1), (1, 6, 2), lit((255, 70, 50)))
    m.save()

    # What he writes it all down in.
    m = Model("ledger", 128, 64)
    m.bone("book", (0, 0, 0))
    leather = lambda f, x, y, w, h, r: {"base": shade(lerp((96, 30, 34), (56, 16, 24), r.random()) if 0 < x < w - 1 and 0 < y < h - 1 else (200, 156, 74), LIGHT[f])}
    written = lambda f, x, y, w, h, r: {"base": lerp(PARCHMENT, INK, 0.6) if y % 3 == 1 and 1 < x < w - 2 and r.random() < 0.8 else lerp(PARCHMENT, BLOOD, 0.7) if x == w - 3 else PARCHMENT, "glow": shade(PARCHMENT, 0.2)}
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone(n, (0, 0, 0), "book", (0, s * -14, 0))
        m.cube(n, (0 if s > 0 else -11, -8, 0), (11, 16, 1), leather)
        m.cube(n, (0.3 if s > 0 else -10.3, -7, -1.4), (10, 14, 1.4), written)
    m.bone("leaf", (0, 0, 0), "book")
    m.cube("leaf", (0, -7, -1.8), (10, 14, 0.01), written)
    m.save()


def signs():
    """Boards, all pointing at somewhere else."""
    faces = ("north", "south", "east", "west", "up", "down")
    rng = random.Random(4)
    for n, (a, b) in dict(signpost_wood=((124, 88, 56), (84, 58, 40)), signpost_board=((196, 156, 100), (150, 112, 72)), signpost_old=((110, 116, 104), (76, 80, 78))).items():
        im = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                c = lerp(a, b, min(1, 0.5 * (0.5 + 0.5 * math.sin(y * 1.6 + 0.9 * math.sin(x * 0.5))) + 0.4 * rng.random()))
                if n == "signpost_board" and y % 4 == 1 and 3 < x < 13 and (x * 7 + y * 3) % 5:
                    c = lerp(c, (52, 36, 30), 0.75)
                im.putpixel((x, y), (*c, 255))
        im.save(out("textures/block", n + ".png"))
    els = [{"from": [7, 0, 7], "to": [9, 32, 9], "faces": {f: {"texture": "#wood", "uv": [0, 0, 2, 16]} for f in faces}},
           {"from": [7.5, 32, 7.5], "to": [8.5, 32, 8.5], "faces": {}},
           {"from": [5, 0, 5], "to": [11, 2, 11], "faces": {f: {"texture": "#old", "uv": [0, 0, 6, 6]} for f in faces}}]
    els.pop(1)

    def board(y, turn, tex, flip):
        a, b = ([8.8, y, 6.4], [21, y + 4, 7]) if not flip else ([-5, y, 6.4], [7.2, y + 4, 7])
        for (f, t) in (((a, b)), (([b[0] if not flip else a[0] - 1.6, y + 1, 6.4], [b[0] + 1.6 if not flip else a[0], y + 3, 7]))):
            els.append({"from": f, "to": t, "rotation": {"origin": [8, y, 8], "axis": "y", "angle": turn}, "faces": {n: {"texture": tex, "uv": [0, 2, 13, 6]} for n in faces}})
    board(26, 22.5, "#board", False)
    board(21, -22.5, "#board", True)
    board(16.5, -45, "#old", False)
    board(12.5, 45, "#board", True)
    json.dump({"ambientocclusion": False, "textures": {"wood": "projectmagus:block/signpost_wood", "board": "projectmagus:block/signpost_board", "old": "projectmagus:block/signpost_old", "particle": "projectmagus:block/signpost_wood"}, "elements": els,
               "display": {"gui": {"rotation": [20, 30, 0], "translation": [0, -4, 0], "scale": [0.42, 0.42, 0.42]}, "ground": {"scale": [0.4, 0.4, 0.4]}, "fixed": {"scale": [0.5, 0.5, 0.5]}, "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2, 0], "scale": [0.35, 0.35, 0.35]}, "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.35, 0.35, 0.35]}}}, open(out("models/block", "signpost.json"), "w"), indent="\t")
    json.dump({"variants": {"": {"model": "projectmagus:block/signpost"}}}, open(out("blockstates", "signpost.json"), "w"), indent="\t")
    item("signpost", {"type": "minecraft:model", "model": "projectmagus:block/signpost"})
    # A flagstone with two roads cut into it. They never meet up with the next one along, and nobody knows why.
    for i in range(3):
        im = Image.new("RGBA", (16, 16))
        rng = random.Random(40 + i)
        for x in range(16):
            for y in range(16):
                c = lerp((176, 164, 140), (136, 124, 110), rng.random())
                if x in (0, 15) or y in (0, 15):
                    c = shade(c, 0.72)
                cut = (abs(x - 7.5) < 1 and (i != 1 or y < 9)) or (abs(y - 7.5) < 1 and (i != 2 or x > 6))
                if cut and 1 < x < 14 and 1 < y < 14:
                    c = shade((112, 98, 84), 0.85 + 0.2 * rng.random())
                if i == 0 and math.hypot(x - 7.5, y - 7.5) < 2.3:
                    c = (206, 166, 96) if math.hypot(x - 7.5, y - 7.5) > 1.2 else (240, 206, 130)
                im.putpixel((x, y), (*[int(v) for v in c], 255))
        im.save(out("textures/block", f"waystone_{i}.png"))
        json.dump({"parent": "minecraft:block/cube_all", "textures": {"all": f"projectmagus:block/waystone_{i}"}}, open(out("models/block", f"waystone_{i}.json"), "w"), indent="\t")
    json.dump({"variants": {"": [{"model": f"projectmagus:block/waystone_{i}", "y": y, "weight": 1 if i == 0 else 3} for i in range(3) for y in (0, 90)]}}, open(out("blockstates", "waystone.json"), "w"), indent="\t")
    item("waystone", {"type": "minecraft:model", "model": "projectmagus:block/waystone_0"})
    for n in ("wayward_door", "way_out"):
        json.dump({"variants": {"": {"model": "projectmagus:block/forge_station"}}}, open(out("blockstates", n + ".json"), "w"), indent="\t")


# ---------------------------------------------------------------- weapons

def texture(name, paint, seed=3):
    rng, im = random.Random(seed), Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            c = paint("front", x, y, 16, 16, rng)
            im.putpixel((x, y), (*[int(max(0, min(255, v))) for v in c["base"][:3]], 255))
    im.save(out("textures/item", name + ".png"))


def box(o, s, tex, turn=None, glow=0):
    face = lambda w, h: {"uv": [0, 0, max(1, min(16, w)), max(1, min(16, h))], "texture": tex}
    e = {"from": [round(v, 2) for v in o], "to": [round(a + b, 2) for a, b in zip(o, s)], "faces": {"north": face(s[0], s[1]), "south": face(s[0], s[1]), "east": face(s[2], s[1]), "west": face(s[2], s[1]), "up": face(s[0], s[2]), "down": face(s[0], s[2])}}
    if turn:
        e["rotation"] = {"origin": turn[0], "axis": turn[1], "angle": turn[2]}
    if glow:
        e["light_emission"] = glow
        e["shade"] = False
    return e


def arm(name, textures, elements, grip=0, scale=0.9, icon=0.62, lift=0, low=1):
    """Held by about the middle of the handle, which is at nought. grip: how much higher to hold it."""
    lo, hi = min(e["from"][1] for e in elements), max(e["to"][1] for e in elements)
    if lo < -16 or hi > 32:  # which is as far as a model is allowed to go
        k = 47.5 / (hi - lo)
        for e in elements:
            e["from"][1], e["to"][1] = round((e["from"][1] - lo) * k - 15.8, 2), round((e["to"][1] - lo) * k - 15.8, 2)
    both = lambda r, t, s: {"rotation": r, "translation": t, "scale": [s, s, s]}
    display = {"thirdperson_righthand": both([28, 90, 0], [0, 5.5 + grip, 1.5], scale), "thirdperson_lefthand": both([28, 90, 0], [0, 5.5 + grip, 1.5], scale),
               "firstperson_righthand": both([-10, 80, 12], [1.6, 1.6 + grip * 0.6, -1.4], scale * 0.62), "firstperson_lefthand": both([-10, 80, 12], [1.6, 1.6 + grip * 0.6, -1.4], scale * 0.62),
               "gui": both([20, 20, -45], [-1 - lift, -1.5 - lift, 0], icon), "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]}, "fixed": both([0, 0, -45], [-lift, -lift, 0], icon)}
    t = {k: "projectmagus:item/" + v for k, v in textures.items()}
    t["particle"] = next(iter(t.values()))
    json.dump({"textures": t, "elements": elements, "display": display}, open(out("models/item", name + ".json"), "w"), indent="\t")
    item(name, {"type": "minecraft:model", "model": "projectmagus:item/" + name})


def arms():
    texture("arm_steel", iron((206, 212, 226), (150, 156, 176), (255, 255, 255)))
    texture("arm_brass", BRASS)
    texture("arm_dark", DARKIRON)
    texture("arm_ebony", lambda f, x, y, w, h, r: {"base": lerp((64, 46, 48), (34, 26, 32), 0.5 + 0.5 * math.sin(y * 1.2 + x) * r.random())})
    texture("arm_red", lambda f, x, y, w, h, r: {"base": lerp((226, 60, 50), (150, 24, 32), r.random())})
    texture("arm_bone", lambda f, x, y, w, h, r: {"base": lerp((240, 232, 216), (190, 176, 160), r.random() * 0.7 + 0.02 * y)})
    texture("arm_barb", lambda f, x, y, w, h, r: {"base": lerp((90, 34, 46), (36, 18, 30), r.random() * 0.6 + 0.4 * ((x + y) % 3 == 0))})
    t = dict(steel="arm_steel", brass="arm_brass", dark="arm_dark", ebony="arm_ebony", red="arm_red", bone="arm_bone", barb="arm_barb")
    arm("swordstick", t, [box((7.3, -6, 7.3), (1.4, 9, 1.4), "#ebony"), box((6.9, 3, 6.9), (2.2, 1, 2.2), "#brass"), box((7.5, 4, 7.7), (1, 20, 0.6), "#steel"), box((7.7, 24, 7.75), (0.6, 2, 0.5), "#steel"),
                          box((6.6, -8, 6.6), (2.8, 2.4, 2.8), "#brass"), box((7.1, -9, 5), (1.8, 1.6, 3.4), "#brass"), box((7.3, -8.6, 3.4), (1.4, 1, 2), "#brass")], lift=1)
    arm("bailiffs_stamp", t, [box((7.2, -9, 7.2), (1.6, 23, 1.6), "#ebony"), box((6.6, -10.5, 6.6), (2.8, 2, 2.8), "#brass"), box((4, 13, 4), (8, 7, 8), "#dark"), box((3.2, 20, 3.2), (9.6, 2.4, 9.6), "#red", glow=5), box((3.4, 12, 3.4), (9.2, 1.4, 9.2), "#brass")], lift=1, icon=0.56)
    arm("azberiths_quill", t, [box((7.5, -10, 7.5), (1, 30, 1), "#bone"), box((7.9, 4, 3.6), (0.2, 15, 3.8), "#barb"), box((7.9, 2, 8.6), (0.2, 15, 3), "#barb"), box((7.9, 19, 5), (0.2, 4, 2.6), "#barb"),
                               box((7.1, -14, 7), (1.8, 5, 2), "#brass"), box((7.4, -18, 7.4), (1.2, 4, 1.2), "#brass"), box((7.7, -20.5, 7.7), (0.6, 2.6, 0.6), "#red", glow=12),
                               box((7.1, 20, 7), (1.8, 4, 2), "#brass"), box((7.3, 24, 6.6), (1.4, 5, 2.8), "#steel"), box((7.5, 29, 7.3), (1, 3, 1.4), "#red", glow=12)], lift=2, icon=0.5)
    # A hand of cards, held like one.
    rows = {"r": (196, 46, 44), "k": (36, 28, 36), "a": (246, 238, 220), "b": (212, 198, 174), "g": (222, 176, 92), "h": (150, 30, 40)}
    pixel("marked_deck", ["................", "......kkkk......", ".kkk..kaak.kkk..", "kaaakkkaakkaaak.", "kaaaakaaaakaaaak", ".karaakarakaarak", ".kaaaakaaakaaakk", "..kaaaaaaaaaaak.", "..kkaarraarraak.", "...kaarrrrrraak.", "...kkaarrrraakk.", "....kaaarraaak..", "....kkaaraaakk..", ".....kaaaaabk...", ".....kkkkkkkk...", "................"], rows)
    json.dump({"parent": "minecraft:item/handheld", "textures": {"layer0": "projectmagus:item/marked_deck"}}, open(out("models/item", "marked_deck.json"), "w"), indent="\t")
    item("marked_deck", {"type": "minecraft:model", "model": "projectmagus:item/marked_deck"})


def icons():
    g = {"a": (255, 232, 160), "b": (226, 180, 88), "c": (160, 112, 50), "d": (88, 56, 34), "k": (40, 26, 26), "w": (250, 244, 230), "p": (222, 206, 172), "q": (176, 150, 112), "r": (206, 50, 46), "s": (136, 26, 34), "t": (120, 190, 190), "u": (58, 110, 120), "o": (196, 140, 84), "n": (132, 88, 56)}
    coin = ["................", "................", ".....dddddd.....", "...ddbbbbbbdd...", "...dbaabbaabd...", "..dbabbaabbabd..", "..dbabbaabbabd..", "..dbaaaaaaaabd..", "..dbaaaaaaaabd..", "..dbabbaabbacd..", "..dbbbbaabbbcd..", "...dbbbaabbcd...", "...ddcccccCdd...".replace("C", "c"), ".....dddddd.....", "................", "................"]
    copper = {**g, "a": (244, 186, 132), "b": (206, 128, 78), "c": (144, 78, 48), "d": (78, 40, 32)}
    pixel("crossing_penny", coin, copper)
    lucky = [r for r in coin]
    lucky[6], lucky[7], lucky[8], lucky[9] = "..dbabkkkkbabd..", "..dbaakkkkaabd..", "..dbaakkkkaabd..", "..dbabkkkkbacd.."
    pixel("lucky_penny", lucky, {**g, "k": (30, 24, 30)})
    pixel("wrens_coin", ["................", ".....dddddd.....", "...ddbbbbbbdd...", "..dbbaaaaaabbd..", ".dbaaaakaaaaabd.", ".dbaakkkkaaaabd.", ".dbakkrrkkaaabd.", "dbaakkrrrkkaaabd", "dbaaakrrrrkkkabd", ".dbaaakrrrkkabd.", ".dbaaaakkkkaabd.", ".dbbaaaakaaabcd.", "..dbbaakkaabcd..", "...ddbbbbccdd...", ".....dddddd.....", "................"], {**g, "k": (96, 66, 48), "r": (214, 120, 70)})
    pixel("blank_card", ["................", "....kkkkkkkkk...", "...kwwwwwwwwpk..", "...kwppppppwpk..", "...kwpwwwwpwpk..", "...kwpwwwwpwpk..", "...kwpwwwwpwpk..", "...kwpwwwwpwpk..", "...kwpwwwwpwpk..", "...kwpwwwwpwpk..", "...kwpwwwwpwpk..", "...kwppppppwpk..", "...kwwwwwwwwpk..", "...kppppppppqk..", "....kkkkkkkkk...", "................"], g)
    pixel("first_stamp", ["................", "................", "..p.p.p.p.p.p...", ".pppppppppppppp.", "..puuuuuuuuuup..", ".ppuuuuaauuuupp.", "..puuuaaaauuup..", ".ppuuaauuaauupp.", "..puuaauuaauup..", ".ppuuuaaaauuupp.", "..puuuuaauuuup..", ".ppuuaaaaaauupp.", "..puuuuuuuuuup..", ".pppppppppppppp.", "..p.p.p.p.p.p...", "................"], {**g, "a": (250, 226, 160)})
    pixel("pinch_of_salt", ["................", "................", "................", ".......w........", "......www.......", ".....wwpww......", "....wpwwwpw.....", "...wwwwpwwww....", "..wwpwwwwwpww...", ".wwwwwpwwwwwwp..", ".pwwwwwwwpwwpp..", "..ppwpwwwwppp...", "....pppppp......", "..w.........w...", "......w..w......", "................"], {"w": (250, 250, 255), "p": (200, 206, 222)})
    pixel("parcel", ["................", "................", "..nnnnnnnnnnn...", ".nooooroooooon..", ".noooororooooon.", ".nooorrrrroooonn", ".nnnnnrrrnnnnnon", ".noooorroooonoon", ".noooorroooonoon", ".nrrrrrrrrrrnrrn", ".noooorroooonoon", ".noooorroooonon.", ".noooorroooonn..", ".nnnnnnnnnnnn...", "................", "................"], g)
    pixel("pocket_door", ["................", "....nnnnnnnn....", "...nooooooooon..", "...nouuuuuuuon..", "...noutttttuon..", "...noutwwttuon..", "...noutwtttuon..", "...noutttttuon..", "...noutttttban..", "...noutttttuon..", "...noutttttuon..", "...noutttttuon..", "...nouuuuuuuon..", "...nooooooooon..", "..kkkkkkkkkkkkk.", "................"], g)
    pixel("crossing_seal", ["................", ".....bbbbbb.....", "...bbaaaaaabb...", "..baaccccccabb..", "..bacduuuudcab..", ".baadudttdudcab.", ".bacuudttduucbb.", ".bacttttttttcbb.", ".bacttttttttcbb.", ".bacuudttduucbb.", "..bacudttdudcb..", "..bbaccccccbcc..", "...bbbaabbbcc...", ".....bccccc.....", "................"], g)
    paper = {"a": (240, 230, 204), "b": (214, 198, 164), "c": (160, 136, 104), "i": (96, 78, 70), "r": (196, 60, 50), "t": (110, 160, 160)}
    pixel("road_page", ["................", "..aaaaaaaaab....", "..aiiiaiiiabb...", "..aaaaaaaaabc...", "..aiiaiiiiabc...", "..aaaaaaaaabc...", "..ccccccccccc...", "..aiiiiaiiabc...", "..aaaaaaaaabc...", "..aiiaiiaarrb...", "..aaaaaaarrrr...", "..biiiaiarrrr...", "..bbaaaabbrrb...", "..ccccccccccc...", "................"], paper)
    for n in ("crossing_penny", "lucky_penny", "wrens_coin", "blank_card", "first_stamp", "pinch_of_salt", "parcel", "pocket_door", "crossing_seal", "road_page"):
        flat(n)

    def piece(name, rows, a, b, c, d, h, e=None, k=(26, 20, 30), **more):
        pixel(name, rows, dict(a=a, b=b, c=c, d=d, h=h, e=e or h, k=k, **more))
        flat(name)
    coat = ((196, 150, 98), (150, 108, 72), (104, 72, 54), (52, 34, 34), (240, 206, 130), (72, 122, 124))
    WIDE = ["", "", "", ".....dddddd", "....dabbbbcd", "....dabbbbcd", "....dabbbbcd", "....deeeeeed", "....dehheeed", ".ddddabbbbcdddd", "dabbbbbbbbbbbbcd", ".dddbbbbbbbbccd", "....dddddddddd"]
    for n, rows in (("hat", WIDE), ("coat", wear_art.ROBE), ("trousers", wear_art.LEGS), ("boots", wear_art.FEET)):
        piece("wayfarer_" + n, rows, *coat)
    piece("tally_hat", ["....dddddddd", "....dabbbbcd", "....dabhbbcd", "....dabhbbcd", "....dabhbbcd", "....dabbbbcd", "....dabhbbcd", "....dabhbbcd", "....dabbbbcd", "....deeeeeed", "....dehheeed", ".ddddabbbbcdddd", "dabbbbbbbbbbbbcd", ".dddddddddddddd"], (88, 78, 92), (58, 50, 64), (38, 32, 44), (18, 14, 22), (240, 230, 204), (196, 46, 44))
    league = [r.ljust(16, ".") for r in wear_art.FEET]
    league[9], league[10] = "hddabcddabcdd..h", "hhabbcdabbbccdhh"
    piece("seven_league_boots", league, (160, 76, 62), (116, 46, 46), (78, 28, 38), (36, 16, 26), (255, 222, 140), (240, 190, 90))
    piece("sleight_glove", ["", "....dd.dd.dd", "...dabdabdabd", "...dabdabdabd", "...dabdabdabd.d", "...dabbabbabddad", "...dabbbbbbbdabd", "...dabkkkbbbbbd", "...dabkwkbbbbd", "...dabkrkbbbcd", "...dabkkkbbcd", "....dabbbbcd", "....dhhhhhhd", "....dabbbbcd", "...dabbbbbccd", "...ddddddddd"], (240, 236, 230), (206, 198, 196), (150, 140, 146), (62, 52, 62), (226, 176, 90), k=(40, 30, 38), w=(250, 244, 230), r=(206, 50, 46))
    kiln_art.gloved("sleight_glove")
    bone_ = (238, 230, 214)
    piece("meal_pie", ["", "", ".....s...s", "....s...s", ".....s...s", "", "...dddddddd", "..dahahahahcd", ".dabbhbbhbbbcd", ".dahbbhbbhbbcd", ".ddddddddddddd", "..dccccccccd", "..deeeeeeeed", "...dddddddd"], (244, 196, 120), (214, 152, 82), (160, 102, 60), (88, 52, 40), (250, 222, 160), (176, 180, 190), s=(226, 220, 214))
    piece("meal_chestnuts", ["", "....ddd..ddd", "...dabbddabbd", "..ddbbcddbbcd", ".dabbdddabbdd", ".dbbcdabbdbcdd", "..dddabbbcddhd", "..dhhdbbcddhhd", "..dhhhdddhhhed", "..dhhhhhhhhhed", "...dhhrrrrhhed", "...dhhrhhrhed", "...dhhrrrrhed", "....dhhhhheed", "....ddddddddd"], (176, 102, 64), (126, 64, 42), (84, 40, 32), (44, 24, 26), (236, 222, 188), (196, 176, 140), r=(190, 70, 56))
    piece("meal_cider", ["", "....s..s", ".....s..s", "....s..s", "", "..dddddddddd", "..dwwwwwwwwddd", "..daywywyyad.d", "..dabbbbbbcd.d", "..dhhhhhhhhd.d", "..dabbbbbbcd.d", "..dabbbbbbcddd", "..dhhhhhhhhd", "..dabbbbbbcd", "..dddddddddd"], (186, 132, 84), (146, 98, 62), (102, 66, 46), (54, 34, 32), (176, 180, 194), s=(230, 222, 214), w=(255, 246, 216), y=(240, 180, 70))
    for n in ("meal_pie", "meal_chestnuts", "meal_cider"):
        im = Image.new("RGBA", (18, 18))
        im.paste(Image.open(out("textures/item", n + ".png")), (1, 1))
        im.save(out("textures/mob_effect", n + ".png"))


def worn():
    def way(part, f, x, y, w, h, r):
        fold = 0.5 + 0.5 * math.sin(x * 1.9 + 0.6 * math.sin(y * 0.5))
        c = lerp((168, 124, 80), (110, 78, 58), min(1, 0.6 * fold + 0.35 * r.random()))
        teal, brass = (70, 118, 120), (236, 198, 116)
        if part == "head":
            return None if f == "down" or f == "front" and y > 1 or side(f) and y > 3 else teal if y == 3 else c
        if part == "chest":
            if f == "front" and x in (3, 4):
                return brass if y % 3 == 1 else (226, 212, 180) if y < 5 else shade(c, 0.7)
            return (64, 46, 40) if y == 9 else teal if y == 0 else c
        if part == "arm":
            return teal if y in (h - 3, h - 4) and side(f) else None if y > h - 3 else c
        if part == "waist":
            return c if y > 8 else None
        if part == "leg":
            return None if y > 9 else lerp((86, 80, 90), (56, 50, 64), r.random()) if y > 3 else c
        return None if y < 5 and side(f) or f == "up" else brass if y == 7 and f == "front" and x in (1, 2) else teal if y == 5 else lerp((96, 64, 48), (62, 40, 36), r.random())
    wear_art.dress("wayfarer", way)
    only = lambda which, paint: lambda part, f, x, y, w, h, r: paint(part, f, x, y, w, h, r) if part in which else None
    wear_art.dress("tally_hat", only((), None))
    wear_art.dress("seven_league_boots", only(("boot",), lambda p, f, x, y, w, h, r: None if y < 2 and side(f) or f == "up" else (250, 212, 120) if y in (2, 3) else (70, 26, 34) if y > 10 or f == "down" else lerp((156, 62, 54), (104, 36, 42), r.random())))

    def brimmed(name, brim, high, wide, paint, band, extra=None):
        m = Model(name, 128, 64)
        m.bone("all", (0, 0, 0))
        m.cube("all", (-brim, 6.2, -brim), (2 * brim, 1, 2 * brim), paint)
        m.cube("all", (-wide - 0.3, 7, -wide - 0.3), (2 * wide + 0.6, 2, 2 * wide + 0.6), band)
        m.cube("all", (-wide, 8, -wide), (2 * wide, high, 2 * wide), paint)
        if extra:
            extra(m)
        m.save()
    felt = cloth((168, 124, 80), (116, 82, 60))

    def feather(m):
        m.bone("feather", (wide_, 8, 1), "all", (38, 0, -14))
        m.cube("feather", (wide_, 8, 0), (0.01, 12, 4), lambda f, x, y, w, h, r: {} if f in ("up", "down", "front", "back") or x in (0, 3) and (y < 2 or y > 9) or (x + y) % 7 == 0 else {"base": (244, 236, 220)} if x in (1, 2) and y > 3 else {"base": (70, 140, 140)})
    wide_ = 4.6
    brimmed("wear_widehat", 7.5, 4, 4.4, felt, plain((70, 118, 120)), feather)
    notch = lambda f, x, y, w, h, r: {"base": PARCHMENT} if side(f) and y > 2 and x % 2 == 1 and x < 8 and y < 8 else cloth((66, 56, 68), (34, 28, 40))(f, x, y, w, h, r)
    brimmed("wear_tallyhat", 6, 11, 4.2, notch, plain((190, 44, 44)))
    m = Model("wear_sleight", 64, 64)
    m.bone("all", (0, 0, 0))
    kid = lambda f, x, y, w, h, r: {"base": shade((236, 230, 224) if not (f == "front" and x % 2 and y > 1) else (190, 180, 180), LIGHT[f])}
    m.cube("all", (-2, -10, -2), (4, 7, 4), kid, inflate=0.34)
    m.cube("all", (-2, -3, -2), (4, 1, 4), plain((226, 176, 90)), inflate=0.5)
    for i in range(3):
        m.bone(f"card{i}", (2.2, -4, 0), "all", (-16 + 16 * i, 0, 0))
        m.cube(f"card{i}", (2.5 + 0.12 * i, -4, -1.5), (0.1, 5, 3), lambda f, x, y, w, h, r: {"base": (200, 50, 46)} if 0 < x < w - 1 and 0 < y < h - 1 and (x + y) % 2 == 0 else {"base": (250, 244, 228)})
    m.save()


def pictures():
    """Cards, for the table. Thirteen of them, and a back."""
    font = {"A": "010101111101101", "2": "110001010100111", "3": "110001010001110", "4": "101101111001001", "5": "111100110001110", "6": "011100111101111", "7": "111001010010010", "8": "111101010101111", "9": "111101111001110", "T": "101111111111101", "J": "001001001101010", "Q": "010101101111011", "K": "101101110101101"}
    for i, c in enumerate("A23456789TJQK"):
        im = Image.new("RGBA", (40, 56))
        ink = BLOOD if i % 2 == 0 else (40, 32, 40)
        for x in range(40):
            for y in range(56):
                corner = min(x, 39 - x) + min(y, 55 - y) < 2
                edge = x in (0, 39) or y in (0, 55)
                if not corner:
                    im.putpixel((x, y), (60, 44, 44, 255) if edge else (*lerp((250, 242, 222), (236, 222, 192), (x + y) / 96), 255))
        glyph = font[c]
        for gx in range(3):
            for gy in range(5):
                if glyph[gy * 3 + gx] == "1":
                    im.putpixel((3 + gx, 4 + gy), (*ink, 255))
                    im.putpixel((36 - gx, 51 - gy), (*ink, 255))
        # As many doors as it is worth, or one very large one.
        spots = {1: [(20, 28)], 2: [(20, 16), (20, 40)], 3: [(20, 14), (20, 28), (20, 42)], 4: [(13, 16), (27, 16), (13, 40), (27, 40)]}
        n = i + 1
        if n > 4:
            rows = [n // 2, n - n // 2] if n < 9 else [n // 3, n - 2 * (n // 3), n // 3]
            spots[n] = [(20 + (k - (len(rows) - 1) / 2) * 11, 28 + (j - (q - 1) / 2) * (38 / max(rows))) for k, q in enumerate(rows) for j in range(q)]
        big = n == 1 or n > 10
        for (cx, cy) in ([(20, 28)] if big else spots[n]):
            a, b = (9, 16) if big else (2.2, 3.2)
            for x in range(40):
                for y in range(56):
                    dx, dy = abs(x - cx), y - cy
                    inside = dx <= a and (dy <= b and dy >= -b + a or math.hypot(dx, dy + b - a) <= a)
                    if inside and not (big and dx < a - 2.5 and dy < b - 1 and (math.hypot(dx, dy + b - a) < a - 2.5 or dy > -b + a)):
                        im.putpixel((x, y), (*ink, 255))
                    elif big and inside:
                        im.putpixel((x, y), (*{1: (250, 206, 120), 11: (110, 170, 170), 12: (206, 120, 150), 13: (236, 180, 80)}[n], 255))
            if big and n > 1:
                for x in range(12, 29):
                    if (x - 12) % (4 if n == 11 else 3) < (1 if n == 11 else 2):
                        for y in range(6, 12):
                            if im.getpixel((x, y))[3]:
                                im.putpixel((x, y + 0), (*ink, 255))
        im.save(out("textures/gui/cards", f"{n}.png"))
    im = Image.new("RGBA", (40, 56))
    for x in range(40):
        for y in range(56):
            if min(x, 39 - x) + min(y, 55 - y) >= 2:
                edge = x in (0, 39) or y in (0, 55)
                rim = min(x, 39 - x, y, 55 - y) < 4
                c = (60, 44, 44) if edge else (244, 232, 206) if rim else (196, 60, 52) if ((x - 20) + (y - 28)) % 6 < 3 != (((x - 20) - (y - 28)) % 6 < 3) else (150, 36, 42)
                im.putpixel((x, y), (*c, 255))
    im.save(out("textures/gui/cards", "back.png"))


def marks():
    """The things that get drawn on the floor, and a picture of a page."""
    n = 128
    im = Image.new("RGBA", (n, n))
    for x in range(n):
        for y in range(n):
            u, v = (x - 63.5) / 62, (y - 63.5) / 62
            d = math.hypot(u, v)
            a = math.atan2(v, u)
            on = 0
            if 0.9 < d < 1 or 0.72 < d < 0.76:
                on = 1
            elif 0.76 < d < 0.9 and int((a + math.pi) * 24 / math.pi) % 3 == 0:
                on = 0.8
            elif d < 0.72 and (abs(v) < 0.1 and abs(u) < 0.6 or abs(u) < 0.07 and abs(v) < 0.5 or abs(abs(u) - 0.42) + abs(v - 0.2) * 1.2 < 0.2 or abs(v + 0.5) < 0.04 and abs(u) < 0.3):
                on = 0.95
            noise = 0.75 + 0.25 * random.Random(x * 131 + y).random()
            im.putpixel((x, y), (255, 255, 255, int(255 * on * noise)))
    im.save(out("textures/fx", "seal_mark.png"))
    im = Image.new("RGBA", (64, 96))
    rng = random.Random(9)
    for x in range(64):
        for y in range(96):
            c = lerp((244, 232, 204), (206, 184, 148), 0.5 * rng.random() * 0.4 + 0.5 * abs(x - 32) / 32 * 0.7)
            if 8 < x < 56 and y > 16 and y < 80 and y % 6 in (0, 1) and rng.random() < 0.86 and x < 56 - (y // 6 * 7) % 15:
                c = lerp(c, (40, 30, 36), 0.7)
            if 14 < x < 50 and 6 < y < 11:
                c = lerp(c, (40, 30, 36), 0.85)
            d = math.hypot(x - 46, y - 82)
            if d < 7:
                c = lerp((206, 44, 40), (130, 20, 30), d / 9 + 0.2 * rng.random())
            torn = x < 1 + (y * 5) % 3 or x > 62 - (y * 7) % 3 or y < 1 + (x * 3) % 2 or y > 94 - (x * 5) % 3
            if not torn:
                im.putpixel((x, y), (*c, 255))
    im.save(out("textures/fx", "contract.png"))
    im = Image.new("RGBA", (16, 64))
    for x in range(16):
        for y in range(64):
            v = y % 16
            link = (v < 10 and (x in (4, 5, 10, 11) and 1 < v < 8 or v in (0, 1, 8, 9) and 4 < x < 11)) or 8 <= v and x in (7, 8)
            if link:
                im.putpixel((x, y), (255, 255, 255, 255))
    im.save(out("textures/fx", "links.png"))


kiln_art.EGGS.update({"footpad": ((62, 58, 66), (190, 60, 54)), "bailiff": ((44, 38, 46), (206, 44, 40)), "toll_troll": ((126, 138, 112), (132, 130, 134)), "pack_snail": ((196, 176, 140), (196, 98, 82)), "stallkeeper": ((170, 124, 80), (240, 200, 110)), "collector": ((28, 20, 28), (236, 222, 188))})


def build():
    folk()
    footpad()
    bailiff()
    troll()
    snail()
    collector()
    signs()
    arms()
    icons()
    worn()
    pictures()
    marks()


if __name__ == "__main__":
    build()
    kiln_art.eggs()
