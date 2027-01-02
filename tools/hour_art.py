"""Everybody in the Long Hour, and what it's built out of. And the man who's holding the door.

Run by tools/art.py, or by itself: cd tools && python3 hour_art.py
"""
import json, math, random
from PIL import Image
from art import Model, lerp, out, shade
import kiln_art
from kiln_art import LIGHT, flat, iron, item, pixel, side, wood
from gloam_art import cloth, lit, plain
from crossing_art import BRASS, arm, box, face, hat, person, striped, texture
import wear_art

GOLD = iron((222, 180, 92), (150, 104, 48), (255, 236, 168))
IVORY = iron((232, 222, 200), (186, 172, 150), (255, 250, 236))
NIGHT = iron((58, 66, 100), (26, 30, 54), (108, 120, 166))
SAND, GLASS, AMBER = (255, 226, 150), (190, 222, 236), (255, 168, 62)


def dial(rim=(222, 180, 92), back=(246, 238, 220), ink=(50, 44, 60), glow=None, at=(10, 2)):
    """A clock, on whichever face is at the front."""
    def paint(f, x, y, w, h, r):
        if f != "front":
            return {"base": shade(rim, LIGHT[f] * (0.85 + 0.2 * r.random()))}
        u, v = x - w / 2 + 0.5, y - h / 2 + 0.5
        d = math.hypot(u, v) / (w / 2)
        if d > 1.04:
            return {"base": shade(rim, 0.7)}
        if d > 0.8:
            return {"base": rim}
        for hour, long in ((at[0], 0.42), (at[1], 0.66)):
            a = hour / 12 * 2 * math.pi
            along = u * math.sin(a) - v * math.cos(a)
            if 0 <= along <= long * w / 2 * 1.1 and abs(u * math.cos(a) + v * math.sin(a)) < 0.6:
                return {"base": ink}
        if 0.6 < d and any(abs(u - math.sin(k * math.pi / 2) * w * 0.35) < 0.6 and abs(v + math.cos(k * math.pi / 2) * w * 0.35) < 0.6 for k in range(4)):
            return {"base": ink}
        c = {"base": shade(back, 0.94 + 0.08 * r.random())}
        if glow:
            c["glow"] = shade(glow, 1 - 0.4 * d)
        return c
    return paint


def plumes(c):
    return lambda f, x, y, w, h, r: {} if side(f) and r.random() < 0.12 * (y == 0) else {"base": shade(c, LIGHT[f] * (0.82 + 0.3 * r.random()))}


def soldier(name, sash, archer):
    """Blue if they thought that he should hang on, and red if they thought that he shouldn't."""
    m = Model(name, 128, 128)
    coat = cloth(shade(sash, 0.95), shade(sash, 0.55), (236, 200, 120))

    def visor(f, x, y, w, h, r):
        if f == "front" and y == 4 and x not in (0, 7):
            return {"base": (255, 236, 170), "glow": (255, 214, 120)} if x in (2, 5) else {"base": (22, 20, 34)}
        if f == "front" and y > 4 and x in (2, 5) and y % 2 == 1:
            return {"base": (30, 30, 50)}
        if f == "front" and x in (3, 4):
            return GOLD(f, x, y, w, h, r)
        return IVORY(f, x, y, w, h, r)
    plate = IVORY
    person(m, 25, 4.2, coat, plate, coat if archer else plate, visor, boots=(70, 64, 86), hands=(214, 176, 96), deep=5, skirt=7)
    if not archer:
        m.cube("chest", (-4.8, 15, -3.4), (9.6, 10, 6.8), plate)
        m.cube("chest", (-2.6, 17.6, -4.2), (5.2, 5.2, 1), dial(at=(4, 0)))
    else:
        m.cube("chest", (-4.5, 21, -3), (9, 4, 6), plate)
        m.cube("chest", (-1.5, 21.4, -3.6), (3, 3, 1), dial(at=(4, 0)))
    m.cube("chest", (-4.9, 12, -3.5), (9.8, 2, 7), GOLD)
    for s in (-1, 1):
        m.cube("chest", (3.8 if s > 0 else -9.3, 23, -3), (5.5, 3.5, 6), plate)
        m.cube("chest", (3.6 if s > 0 else -9.5, 22.2, -3.2), (6, 1, 6.4), GOLD)
    # A bit like the minute hand, and a bit like a feather.
    m.cube("head", (-0.6, 33, -3), (1.2, 2, 6), GOLD)
    m.bone("plume", (0, 34, 1), "head", (-12, 0, 0))
    m.cube("plume", (-1, 34, -3), (2, 5, 7), plumes(sash))
    m.cube("plume", (-1, 30, 3.6), (2, 8, 2), plumes(shade(sash, 0.85)))
    if archer:
        # It's one of the great ones, bent, and strung with something you can't see.
        m.bone("bow", (6.3, 13.4, 0), "fore_left")
        m.cube("bow", (5.8, 8.5, -2.6), (1.2, 10, 1.2), GOLD)
        for s in (-1, 1):
            n = f"limb{'a' if s > 0 else 'b'}"
            m.bone(n, (6.4, 13.5 + 5 * s, -2), "bow", (s * 26, 0, 0))
            m.cube(n, (5.9, 18.5 if s > 0 else -1.5, -2.5), (1, 10, 1), GOLD)
            m.cube(n, (5.7, 28 if s > 0 else -2.9, -2.8), (1.4, 1.6, 1.6), lit((255, 226, 150)))
        m.bone("quiver", (0, 22, 4), "chest", (0, 0, 24))
        m.cube("quiver", (-2, 13, 3), (4, 11, 3), plain((88, 62, 60)))
        for i in range(3):
            m.cube("quiver", (-1.6 + 1.2 * i, 24, 4), (0.8, 4 + i % 2, 0.8), GOLD)
    else:
        m.bone("sword", (-6, 13.3, 0), "fore_right")
        m.cube("sword", (-6.6, 11.6, -3.6), (1.2, 1.6, 7), plain((70, 50, 52)))
        m.cube("sword", (-8.6, 11.8, -4.6), (5.2, 1.2, 1.2), GOLD)
        m.cube("sword", (-6.6, 11.2, -20), (1.2, 2.4, 15.5), iron((222, 228, 240), (160, 168, 190), (255, 255, 255)))
        m.cube("sword", (-6.5, 11.9, -23), (1, 1, 3), iron((240, 244, 252), (190, 196, 214), (255, 255, 255)))
        m.bone("shield", (6.3, 14.5, 0), "fore_left")
        m.cube("shield", (7, 7, -6), (1.6, 15, 12), lambda f, x, y, w, h, r: (GOLD if x in (0, w - 1) or y in (0, h - 1) or abs(x - w / 2 + 0.5) < 1 and y > 9 else plain(sash))(f, x, y, w, h, r))
        m.cube("shield", (8, 11.5, -3), (1.4, 6, 6), lambda f, x, y, w, h, r: dial(at=(4, 0))("front" if f in ("left", "right") else "up", x, y, w, h, r))
    m.save()


def tock():
    """A wheel that got loose, and grew legs. It bites."""
    m = Model("tock", 64, 64)
    m.bone("body", (0, 7, 0))

    def cog(f, x, y, w, h, r):
        if f in ("left", "right"):
            u, v = x - w / 2 + 0.5, y - h / 2 + 0.5
            d = math.hypot(u, v)
            if d > w / 2 + 0.3:
                return {}
            if d < 1.6:
                return {"base": (255, 220, 130), "glow": (255, 190, 90)}
            if 2.4 < d < w / 2 - 1.6 and int((math.atan2(v, u) + math.pi) * 6 / (2 * math.pi)) % 2 == 0:
                return {"base": shade((96, 62, 40), 0.9 + 0.2 * r.random())}
        return GOLD(f, x, y, w, h, r)
    m.cube("body", (-2, 2, -5), (4, 10, 10), cog)
    for i in range(8):
        a = i * 45
        m.bone(f"tooth{i}", (0, 7, 0), "body", (a, 0, 0))
        m.cube(f"tooth{i}", (-1.5, 11.6, -1), (3, 2, 2), GOLD)
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.cube("body", (2 if s > 0 else -3, 5.5, -1.5), (1, 3, 3), dial(at=(10, 2)) if False else plain((240, 232, 214)))
        for i, z in enumerate((-3, 0, 3)):
            m.bone(f"leg_{n}{i}", (s * 2, 5, z), None, (0, 0, s * 38))
            m.cube(f"leg_{n}{i}", (1.6 if s > 0 else -2.4, 0, z - 0.4), (0.8, 5.5, 0.8), iron((90, 84, 100), (50, 46, 62), (150, 144, 160)))
    m.bone("jaw_right", (-1, 7, -5), None)
    m.cube("jaw_right", (-2, 5.6, -9), (1, 2, 4.5), iron((210, 214, 226), (150, 156, 176), (255, 255, 255)))
    m.bone("jaw_left", (1, 7, -5), None)
    m.cube("jaw_left", (1, 5.6, -9), (1, 2, 4.5), iron((210, 214, 226), (150, 156, 176), (255, 255, 255)))
    m.save()


def echo():
    """You can see the wallpaper through it."""
    m = Model("hour_echo", 128, 64)

    def mist(f, x, y, w, h, r):
        fold = 0.5 + 0.5 * math.sin(x * 1.4 + 0.5 * math.sin(y * 0.5))
        c = lerp((206, 222, 236), (120, 140, 176), min(1, 0.7 * fold + 0.3 * y / max(1, h)))
        a = 190 if (x + y) % 7 else 120
        if side(f) and y >= h - 4 and r.random() < (y - h + 5) * 0.2:
            return {}
        return {"base": (*shade(c, LIGHT[f]), a), "glow": shade((90, 110, 150), 0.5)}

    def nobody(f, x, y, w, h, r):
        if f == "front" and y in (3, 4) and x in (1, 2, 5, 6):
            return {"base": (26, 32, 54, 230)}
        if f == "front" and y == 6 and x in (3, 4):
            return {"base": (60, 72, 104, 220)}
        return mist(f, x, y, w, 99, r)
    m.bone("root", (0, 0, 0))
    m.bone("skirt", (0, 13, 0), "root")
    m.cube("skirt", (-4.5, 1, -3), (9, 13, 6), mist)
    m.bone("chest", (0, 13, 0), "root")
    m.cube("chest", (-4, 13, -2.2), (8, 11, 4.4), lambda f, x, y, w, h, r: mist(f, x, y, w, 99, r))
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone("arm_" + n, (s * 5.5, 23, 0), "chest")
        m.cube("arm_" + n, (4 if s > 0 else -7, 17.5, -1.5), (3, 6.5, 3), lambda f, x, y, w, h, r: mist(f, x, y, w, 99, r))
        m.bone("fore_" + n, (s * 5.5, 18, 0), "arm_" + n)
        m.cube("fore_" + n, (3.6 if s > 0 else -7.4, 10, -1.9), (3.8, 8.5, 3.8), mist)
    m.bone("head", (0, 24, 0), "chest")
    m.cube("head", (-4, 24, -4), (8, 8, 8), nobody)
    m.cube("head", (-4.6, 25, -3.5), (9.2, 8, 8.2), lambda f, x, y, w, h, r: {} if f in ("front", "down") else mist(f, x, y, w, h, r))
    m.save()


def colossus():
    """The biggest guard there ever was. They built him round a part of the clock, and then they needed the part."""
    m = Model("palace_colossus", 512, 256)
    steel = iron((74, 80, 108), (30, 32, 52), (136, 146, 186))

    def edged(every=0):
        def paint(f, x, y, w, h, r):
            if w > 4 and h > 4 and (x in (0, w - 1) or y in (0, h - 1)):
                return GOLD(f, x, y, w, h, r)
            if every and side(f) and y % every == every - 1:
                return {"base": (20, 18, 30), "glow": shade(AMBER, 0.55)} if x % 7 not in (0, 6) else {"base": (20, 18, 30)}
            return steel(f, x, y, w, h, r)
        return paint
    hot = lambda f, x, y, w, h, r: {"base": lerp(AMBER, (255, 236, 170), r.random() * 0.6), "glow": lerp(AMBER, (255, 220, 130), r.random() * 0.5)}
    chain = lambda f, x, y, w, h, r: {"base": shade((110, 106, 124) if (x + y) % 2 else (58, 56, 74), LIGHT[f])}
    m.bone("root", (0, 0, 0))
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone("leg_" + n, (s * 7, 32, 0), "root")
        m.cube("leg_" + n, (2.5 if s > 0 else -11.5, 16, -4.5), (9, 17, 9), chain)
        m.cube("leg_" + n, (1.8 if s > 0 else -12.2, 20, -5.4), (10.4, 11, 7), edged())
        m.bone("shin_" + n, (s * 7, 17, 0), "leg_" + n)
        m.cube("shin_" + n, (1.5 if s > 0 else -12.5, 3, -5.5), (11, 14, 11), edged(5))
        m.cube("shin_" + n, (2.5 if s > 0 else -11.5, 14, -7.4), (9, 6, 4), GOLD)
        m.cube("shin_" + n, (1 if s > 0 else -13, 0, -8.5), (12, 4, 15), edged())
    m.bone("chest", (0, 32, 0), "root")
    m.cube("chest", (-9, 30, -6), (18, 9, 12), chain)
    m.cube("chest", (-10.5, 29.5, -7), (21, 4, 14), GOLD)
    m.bone("tabard", (0, 30, -7), "chest")
    m.cube("tabard", (-5, 14, -8), (10, 17, 1), lambda f, x, y, w, h, r: {} if side(f) and y > h - 4 and abs(x - w / 2 + 0.5) > (h - y) * 1.3 else {"base": shade((70, 92, 156) if 0 < x < w - 1 else (232, 196, 110), LIGHT[f] * (0.85 + 0.2 * r.random()))})
    m.cube("chest", (-14, 38, -8.5), (28, 19, 17), edged())
    m.cube("chest", (-11, 56, -7), (22, 4, 14), GOLD)
    # Where his heart would go.
    m.cube("chest", (-7.5, 40, -10.5), (15, 15, 2.5), dial(rim=(232, 190, 100), back=(255, 206, 118), ink=(40, 24, 30), glow=(255, 170, 70), at=(11, 0)))
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        # A shoulder like half a bell.
        m.bone("arm_" + n, (s * 18, 53, 0), "chest")
        m.cube("arm_" + n, (14 if s > 0 else -22, 36, -4), (8, 18, 8), chain)
        m.cube("arm_" + n, (12.5 if s > 0 else -25.5, 48, -8), (13, 11, 16), edged())
        m.cube("arm_" + n, (14 if s > 0 else -24, 59, -6), (10, 3, 12), GOLD)
        m.cube("arm_" + n, (17.5 if s > 0 else -20.5, 61, -1.5), (3, 7, 3), GOLD)
        m.bone("fore_" + n, (s * 18, 38, 0), "arm_" + n)
        m.cube("fore_" + n, (12.5 if s > 0 else -23.5, 22, -5.5), (11, 16, 11), edged(5))
        m.cube("fore_" + n, (12 if s > 0 else -24, 35, -6), (12, 3, 12), GOLD)
        m.cube("fore_" + n, (13.5 if s > 0 else -22.5, 16, -4.5), (9, 7, 9), steel)
    m.bone("head", (0, 59, -1), "chest")

    def helm(f, x, y, w, h, r):
        if f == "front" and x in (5, 6) and 2 < y < 12:
            return {"base": (18, 14, 22)}
        if f == "front" and y in (6, 7) and 1 < x < w - 2:
            return {"base": (255, 226, 150), "glow": (255, 190, 80)} if x in (3, 4, 7, 8) else {"base": (18, 14, 22)}
        return edged()(f, x, y, w, h, r)
    m.cube("head", (-6, 58, -7), (12, 14, 12), helm)
    m.cube("head", (-7, 69, -8), (14, 3, 14), GOLD)
    # Twelve hands, standing up, and two of them a good bit taller. It isn't a crown. He isn't anybody.
    for i in range(12):
        a = i * 30
        m.bone(f"ray{i}", (0, 71, -1), "head", (0, a, 0))
        tall = 11 if i in (0,) else 8 if i in (4, 8) else 4
        m.cube(f"ray{i}", (-0.8, 71, -7.6), (1.6, tall, 1.4), GOLD if i % 4 else hot)
    m.cube("head", (-1, 54, -8.4), (2, 12, 2), GOLD)
    # It was the strike, out of the great clock. Nothing else would do it any damage.
    m.bone("maul", (-18, 18, 0), "fore_right")
    m.cube("maul", (-19.5, 16.5, -44), (3, 3, 62), lambda f, x, y, w, h, r: wood(f, x, y, w, h, r) if (x if f in ("left", "right") else y if f in ("up", "down") else 1) % 10 > 1 else GOLD(f, x, y, w, h, r))
    m.cube("maul", (-20.5, 15.5, 17), (5, 5, 5), GOLD)

    def drum(f, x, y, w, h, r):
        if f in ("up", "down"):
            u, v = x - w / 2 + 0.5, y - h / 2 + 0.5
            d = math.hypot(u, v)
            if d < 3:
                return hot(f, x, y, w, h, r)
            return GOLD(f, x, y, w, h, r) if d > 6 or int((math.atan2(v, u) + math.pi) / (math.pi / 6)) % 2 else {"base": (30, 26, 40)}
        if h > 20 and (h // 2 - 2) <= y <= (h // 2 + 1):
            return hot(f, x, y, w, h, r)
        return edged()(f, x, y, w, h, r)
    m.cube("maul", (-25.5, 2, -57), (15, 32, 15), drum)
    m.cube("maul", (-27, -1.5, -58.5), (18, 5, 18), lambda f, x, y, w, h, r: {} if f not in ("up", "down") and False else (GOLD if (x // 3) % 2 == 0 or f in ("up", "down") else edged())(f, x, y, w, h, r))
    m.cube("maul", (-27, 32.5, -58.5), (18, 5, 18), lambda f, x, y, w, h, r: (GOLD if (x // 3) % 2 == 0 or f in ("up", "down") else edged())(f, x, y, w, h, r))
    for i, z in enumerate((-60, -41)):
        m.cube("maul", (-20, 14, z), (4, 8, 3), hot)
    # A bit of a cape, which was for parades.
    m.bone("cape", (0, 56, 8.5), "chest", (6, 0, 0))
    m.cube("cape", (-12, 16, 9), (24, 41, 1), cloth((70, 92, 156), (30, 38, 84), (232, 196, 110), rag=5))
    m.save()


def court():
    """People who came for the dancing."""
    SK = ((232, 190, 160), (130, 88, 64), (206, 158, 124), (240, 212, 190))
    looks = (dict(a=(206, 196, 226), b=(140, 126, 176), trim=(240, 206, 130), hair=(238, 232, 226), gown=True), dict(a=(66, 86, 132), b=(36, 46, 84), trim=(240, 206, 130), hair=(238, 232, 226), gown=False),
             dict(a=(232, 176, 166), b=(170, 104, 110), trim=(250, 236, 214), hair=(110, 66, 50), gown=True), dict(a=(176, 62, 62), b=(104, 30, 40), trim=(240, 206, 130), hair=(60, 46, 48), gown=False))
    for i, look in enumerate(looks):
        m = Model(f"courtier_{i}", 128, 128)
        cloth_ = cloth(look["a"], look["b"], look["trim"])
        c = SK[i]
        # A mask, on a stick or otherwise. It's that sort of a party.
        base = face(c, look["hair"])

        def masked(f, x, y, w, h, r, trim=look["trim"]):
            if f == "front" and y in (3, 4, 5) and not (y == 5 and x in (3, 4)):
                return {"base": (40, 34, 46)} if y == 4 and x in (1, 2, 5, 6) else {"base": shade(trim, 0.9 + 0.15 * r.random())}
            return base(f, x, y, w, h, r)
        person(m, 24, 3.6, cloth_, plain((240, 234, 224)), cloth_, masked, boots=(50, 40, 50), hands=(246, 240, 232), deep=4, skirt=None if look["gown"] else 6)
        ruff = lambda f, x, y, w, h, r: {"base": shade((250, 246, 238), LIGHT[f] * (0.86 + 0.14 * (x % 2)))}
        m.cube("chest", (-3.5, 23, -3.2), (7, 1.6, 6.4), ruff)
        if look["gown"]:
            m.bone("gown", (0, 13, 0), "root")
            m.cube("gown", (-5, 8, -4), (10, 6, 8), cloth_)
            m.cube("gown", (-7.5, 0.3, -6.5), (15, 9, 13), lambda f, x, y, w, h, r: {"base": shade(look["trim"], LIGHT[f])} if side(f) and (y == h - 1 or (x % 6 == 0 and y > h - 4)) else cloth_(f, x, y, w, h, r))
            # Taller than she is, if you count the ship.
            m.cube("head", (-4.4, 30, -3.6), (8.8, 6, 8.4), plumes(look["hair"]))
            m.cube("head", (-3.4, 35.5, -2.6), (6.8, 5, 6.4), plumes(look["hair"]))
            m.cube("head", (-4.8, 24, 1.5), (2, 7, 2), plumes(look["hair"]))
            m.cube("head", (2.8, 24, 1.5), (2, 7, 2), plumes(look["hair"]))
            m.cube("head", (1.5, 33, -4.4), (2, 2, 1), plain((206, 70, 80)))
        else:
            m.cube("head", (-4.6, 26, -3), (9.2, 4, 7.6), plumes(look["hair"]))
            m.cube("head", (-1.2, 20, 4), (2.4, 7, 1.6), plumes(look["hair"]))
            m.cube("head", (-1.6, 25, 4.2), (3.2, 1.6, 1.8), plain(look["trim"]))
            m.cube("chest", (-1.4, 15, -2.6), (2.8, 8, 1), ruff)
            m.cube("chest", (-3, 15.5, -2.7), (1.4, 1.4, 1), GOLD)
            if i == 3:
                m.cube("head", (-6, 31.4, -6), (12, 1, 12), cloth_)
                m.cube("head", (-4, 32, -4), (8, 3, 8), cloth_)
                m.bone("feather", (4, 32, 2), "head", (34, 0, -16))
                m.cube("feather", (4, 32, 0), (1, 9, 4), plumes((246, 240, 230)))
        m.save()


def mayfly():
    m = Model("mayfly", 32, 32)
    m.bone("body", (0, 4, 0))
    m.cube("body", (-0.5, 3.5, -3), (1, 1, 6), lit((255, 232, 160)))
    m.cube("body", (-0.8, 3.2, -4), (1.6, 1.6, 1.6), plain((120, 92, 60)))
    for s in (-1, 0, 1):
        m.bone(f"tail{s + 1}", (0, 4, 3), "body", (10, s * 16, 0))
        m.cube(f"tail{s + 1}", (-0.2, 3.8, 3), (0.4, 0.4, 5), plain((240, 220, 170)))
    wing = lambda f, x, y, w, h, r: {"base": (236, 246, 255, 150) if (x + 2 * y) % 4 else (255, 240, 190, 220), "glow": (70, 76, 90)}
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone("wing_" + n, (s * 0.5, 4.4, 0), "body")
        m.cube("wing_" + n, (0.5 if s > 0 else -6.5, 4.4, -2), (6, 0.1, 4), wing)
        m.bone("hind_" + n, (s * 0.5, 4.4, 1), "body")
        m.cube("hind_" + n, (0.5 if s > 0 else -4.5, 4.3, 1.4), (4, 0.1, 3), wing)
    m.save()


def stone():
    m = Model("held_stone", 64, 32)
    m.bone("all", (0, 0, 0))
    m.cube("all", (-8, 0, -8), (16, 16, 16), lambda f, x, y, w, h, r: {"base": shade(lerp((222, 210, 188), (172, 158, 142), r.random()), LIGHT[f] * (0.74 if x in (0, 15) or y in (0, 15) else 0.84 if (x * 5 + y * 3) % 17 == 0 else 1))})
    m.save()


def king():
    """He's very tall, and he hasn't sat down in a long time. There's sand where there ought to be a good deal else."""
    m = Model("still_king", 256, 256)

    def robe(f, x, y, w, h, r):
        fold = 0.5 + 0.5 * math.sin(x * 1.15 + 0.6 * math.sin(y * 0.25))
        c = lerp((236, 226, 204), (160, 146, 138), min(1, 0.75 * fold + 0.2 * r.random()))
        if side(f) and h > 8 and y >= h - 3:
            c = (222, 180, 92) if y != h - 2 else (70, 84, 140)
        if side(f) and h > 8 and y < h - 4 and (x * 5 + y * 3) % 37 == 0:
            c = (232, 196, 110)
        return {"base": shade(c, LIGHT[f])}

    def mantle(f, x, y, w, h, r):
        c = lerp((62, 74, 128), (28, 32, 70), min(1, 0.5 + 0.5 * math.sin(x * 1.3)) * 0.7 + 0.3 * r.random())
        # Everybody's night, before there were any lights on in it.
        if (x * 13 + y * 7) % 29 == 0:
            return {"base": (255, 240, 200), "glow": (190, 170, 120)}
        if side(f) and y == h - 1 or f in ("front", "back") and x in (0, w - 1):
            c = (222, 180, 92)
        return {"base": shade(c, LIGHT[f])}
    flesh = plain((214, 190, 170))
    m.bone("root", (0, 0, 0))
    m.bone("skirt", (0, 30, 0), "root")
    m.cube("skirt", (-7, 20, -5), (14, 11, 10), robe)
    m.cube("skirt", (-8.5, 9, -6.5), (17, 11, 13), robe)
    m.cube("skirt", (-10, 0.5, -8), (20, 9, 16), robe)
    m.bone("train", (0, 44, 5.5), "root")
    m.cube("train", (-9, 1, 6), (18, 44, 1.5), mantle)
    m.bone("chest", (0, 31, 0), "root")
    m.cube("chest", (-6.5, 31, -4), (13, 11, 8), robe)
    m.cube("chest", (-8, 41, -5), (16, 9, 10), robe)
    for s in (-1, 1):
        m.cube("chest", (4.5 if s > 0 else -12.5, 45, -6), (8, 7, 12), mantle)
    # An hourglass, where you'd look for a heart. It isn't running.
    def sand(f, x, y, w, h, r):
        if f in ("up", "down") or y in (0, h - 1):
            return GOLD(f, x, y, w, h, r)
        half = y - (h - 1) / 2
        if abs(x - w / 2 + 0.5) > 0.6 + abs(half) * 0.62:
            return {"base": (44, 40, 62)}
        return {"base": SAND, "glow": (230, 180, 90)} if half < -0.5 and y > 2 or abs(half) < 1 and abs(x - w / 2 + 0.5) < 1 else {"base": (200, 226, 236)}
    m.cube("chest", (-3.5, 35, -6), (7, 11, 2.5), sand)
    m.bone("head", (0, 50, 0), "chest")

    def look(f, x, y, w, h, r):
        if f == "front":
            if y == 4 and x in (1, 2, 5, 6):
                return {"base": (255, 240, 200), "glow": (255, 226, 150)} if x in (2, 5) else {"base": (244, 236, 226)}
            if y == 3 and x in (1, 2, 5, 6):
                return {"base": (196, 190, 188)}
            if y == 5 and x in (1, 2, 5, 6):
                return {"base": (176, 148, 140)}
            if y >= 6:
                return {"base": shade((226, 222, 220), 0.86 + 0.16 * r.random())}
            return {"base": shade((222, 200, 182), 0.95 + 0.06 * r.random())}
        return {"base": shade((226, 222, 220), LIGHT[f] * (0.84 + 0.2 * r.random()))}
    m.cube("head", (-4, 50, -4), (8, 9, 8), look)
    m.bone("beard", (0, 52, -4), "head")
    m.cube("beard", (-3, 42, -5.2), (6, 10, 2), lambda f, x, y, w, h, r: {} if side(f) and y > h - 4 and abs(x - w / 2 + 0.5) > (h - y) * 0.9 else {"base": shade((230, 226, 224), LIGHT[f] * (0.8 + 0.1 * (x % 2) + 0.14 * r.random()))})
    m.cube("head", (-4.6, 45, 0), (9.2, 13, 5), lambda f, x, y, w, h, r: {"base": shade((226, 222, 220), LIGHT[f] * (0.78 + 0.1 * (x % 2) + 0.14 * r.random()))})
    m.bone("crown", (0, 59, 0), "head")
    m.cube("crown", (-4.6, 57.6, -4.6), (9.2, 2, 9.2), GOLD)
    for i in range(12):
        m.bone(f"hour{i}", (0, 59, 0), "crown", (0, i * 30, 0))
        m.cube(f"hour{i}", (-0.5, 59, -5), (1, 10 if i == 0 else 7 if i == 4 or i == 8 else 3, 1), GOLD if i % 4 else lit((255, 232, 160)))
    for s in (-1, 1):
        n = "left" if s > 0 else "right"
        m.bone("arm_" + n, (s * 10, 48, 0), "chest")
        m.cube("arm_" + n, (8 if s > 0 else -12, 35, -2.5), (4, 14, 5), robe)
        m.bone("fore_" + n, (s * 10, 36, 0), "arm_" + n)
        m.cube("fore_" + n, (7 if s > 0 else -13, 24, -3.5), (6, 13, 7), robe)
        m.bone("hand_" + n, (s * 10, 24, 0), "fore_" + n)
        m.cube("hand_" + n, (8.6 if s > 0 else -11.4, 19, -1.4), (2.8, 5.4, 2.8), flesh)
    # The short hand, off the great clock. It makes a very good sword, if you aren't in a hurry.
    m.bone("hour", (-10, 20.5, 0), "hand_right")
    m.cube("hour", (-10.8, 19.7, -12), (1.6, 1.6, 20), GOLD)
    m.cube("hour", (-11, 16.5, -20), (2, 8, 8), lambda f, x, y, w, h, r: (GOLD(f, x, y, w, h, r) if f not in ("left", "right") or 1.9 < math.hypot(x - 3.5, y - 3.5) < 4.4 else {}))
    m.cube("hour", (-10.8, 19, -42), (1.6, 3, 22), lambda f, x, y, w, h, r: {"base": shade(lerp((250, 226, 160), (186, 138, 70), r.random() * 0.7), LIGHT[f]), **({"glow": (150, 110, 50)} if y == 1 else {})})
    m.cube("hour", (-10.6, 19.7, -48), (1.2, 1.6, 6), lit((255, 236, 170)))
    m.save()


# ---------------------------------------------------------------- blocks

def block(name, paint, seed=1, size=16):
    im, rng = Image.new("RGBA", (size, size)), random.Random(seed)
    for x in range(size):
        for y in range(size):
            c = paint(x, y, rng)
            if c:
                im.putpixel((x, y), tuple(int(max(0, min(255, v))) for v in (c if len(c) == 4 else (*c, 255))))
    im.save(out("textures/block", name + ".png"))


def blocks():
    def brick(a, b, line):
        def paint(x, y, r):
            row = y // 4
            if y % 4 == 3 or (x + (row % 2) * 4) % 8 == 7:
                return shade(line, 0.92 + 0.14 * r.random())
            c = lerp(a, b, 0.55 * ((row * 5 + (x + (row % 2) * 4) // 8 * 3) % 4) / 3 + 0.25 * r.random())
            return shade(c, 1.07 if y % 4 == 0 else 1)
        return paint
    for i in range(3):
        block(f"hour_bricks_{i}", brick((226, 214, 190), (200, 186, 164), (164, 148, 130)), 11 + i)

    def gilded(x, y, r):
        if y in (0, 15) or x in (0, 15):
            return shade((170, 124, 58), 0.9 + 0.2 * r.random())
        if y in (1, 14) or x in (1, 14):
            return shade((244, 206, 120), 0.92 + 0.14 * r.random())
        d = abs(x - 7.5) + abs(y - 7.5)
        return shade((226, 184, 96) if 4 < d < 5.6 or d < 2 else (232, 222, 200), 0.94 + 0.1 * r.random())
    block("gilded_hour", gilded)

    def tile(i):
        def paint(x, y, r):
            u, v = x - 7.5, y - 7.5
            d = math.hypot(u, v)
            if x in (0, 15) or y in (0, 15):
                return shade((168, 152, 136), 0.9 + 0.16 * r.random())
            if 5.6 < d < 6.7:
                return shade((214, 172, 92), 0.9 + 0.2 * r.random())
            if d < 5.6:
                a = math.atan2(u, -v) % (2 * math.pi)
                want = (i * 1.9) % (2 * math.pi)
                off = abs((a - want + math.pi) % (2 * math.pi) - math.pi)
                if d < 4.6 and off * d < 0.7 or d < 0.9:
                    return (74, 70, 96)
            return shade(lerp((240, 232, 214), (218, 206, 184), r.random()), 1)
        return paint
    for i in range(4):
        block(f"clock_tile_{i}", tile(i), 30 + i)
    block("clock_face", lambda x, y, r: shade(lerp((255, 248, 226), (244, 230, 196), r.random()), 1))
    block("still_water", lambda x, y, r: (*lerp((176, 216, 240), (226, 244, 255), 0.5 + 0.5 * math.sin(y * 1.1 + 2 * math.sin(x * 0.8)) * r.random()), 150 if (x * 3 + y) % 5 else 215), 4)

    def works(x, y, r):
        u, v = (x % 8) - 3.5, (y % 8) - 3.5
        d, a = math.hypot(u, v), math.atan2(v, u)
        big = math.hypot(x - 7.5, y - 7.5)
        if big < 2.4:
            return (30, 24, 30) if big < 1.5 else (255, 226, 150)
        if d < 3.1 + 0.7 * (math.sin(a * 6) > 0) and d > 1:
            return shade(((214, 164, 84), (190, 196, 210), (176, 110, 72), (226, 190, 110))[(x // 8) + 2 * (y // 8)], 0.84 + 0.26 * r.random())
        return shade((48, 38, 44), 0.8 + 0.4 * r.random())
    block("cogwork", works)

    def gate(x, y, r):
        if x in (0, 15) or y in (0, 15):
            return shade((226, 184, 96), 0.84 + 0.24 * r.random())
        d = math.hypot(x - 7.5, y - 7.5)
        if 3 < d < 4.3 or d < 1:
            return (244, 210, 130)
        return shade(lerp((46, 54, 92), (30, 34, 64), r.random()), 1.1 if (x + y) % 8 == 0 else 1)
    block("throne_gate", gate)
    block("cog_silver", lambda x, y, r: shade(lerp((222, 228, 240), (160, 168, 190), r.random()), 1.1 if (x + y) % 7 == 0 else 1))
    W = lambda p, d: json.dump(d, open(out(*p), "w"), indent="\t")
    for n, many in (("hour_bricks", 3), ("clock_tile", 4)):
        for i in range(many):
            W(("models/block", f"{n}_{i}.json"), {"parent": "minecraft:block/cube_all", "textures": {"all": f"projectmagus:block/{n}_{i}"}})
        W(("blockstates", n + ".json"), {"variants": {"": [{"model": f"projectmagus:block/{n}_{i}", **({"y": y} if y else {})} for i in range(many) for y in ((0, 90, 180, 270) if n == "clock_tile" else (0,))]}})
        item(n, {"type": "minecraft:model", "model": f"projectmagus:block/{n}_0"})
    for n in ("gilded_hour", "clock_face", "still_water", "cogwork", "throne_gate"):
        W(("models/block", n + ".json"), {"parent": "minecraft:block/cube_all", "textures": {"all": f"projectmagus:block/{n}"}})
        W(("blockstates", n + ".json"), {"variants": {"": {"model": "projectmagus:block/" + n}}})
    item("gilded_hour", {"type": "minecraft:model", "model": "projectmagus:block/gilded_hour"})
    # A book that hasn't landed, and the thing that everybody's looking for, on its stand.
    faces = ("north", "south", "east", "west", "up", "down")
    cube = lambda a, b, t, uv=(0, 0, 8, 8), **more: {"from": a, "to": b, "faces": {f: {"texture": t, "uv": list(uv)} for f in faces}, **more}
    block("still_book", lambda x, y, r: (shade((150, 60, 58), 0.85 + 0.25 * r.random()) if x < 8 else shade((244, 236, 214), 0.9 + 0.12 * r.random()) if y % 3 else (150, 132, 116)))
    tilt = {"origin": [8, 8, 8], "axis": "z", "angle": 22.5}
    W(("models/block", "still_book.json"), {"textures": {"b": "projectmagus:block/still_book", "particle": "projectmagus:block/still_book"}, "elements": [cube([4, 7, 3], [12, 7.6, 13], "#b", rotation=tilt), cube([4.4, 7.6, 3.4], [7.8, 9.4, 12.6], "#b", (8, 0, 16, 8), rotation=tilt), cube([8.2, 7.6, 3.4], [11.6, 9.4, 12.6], "#b", (8, 0, 16, 8), rotation=tilt)]})
    W(("blockstates", "still_book.json"), {"variants": {"": [{"model": "projectmagus:block/still_book", **({"y": y} if y else {})} for y in (0, 90, 180, 270)]}})
    W(("models/block", "cog_stand.json"), {"textures": {"g": "projectmagus:block/gilded_hour", "s": "projectmagus:block/cog_silver", "particle": "projectmagus:block/gilded_hour"}, "elements": [cube([4, 0, 4], [12, 2, 12], "#g"), cube([7, 2, 7], [9, 5, 9], "#g"),
        cube([4, 6, 7], [12, 14, 9], "#s"), cube([3, 8, 7.2], [13, 12, 8.8], "#s"), cube([6, 5, 7.2], [10, 15, 8.8], "#s"), cube([4, 6, 7.1], [12, 14, 8.9], "#s", rotation={"origin": [8, 10, 8], "axis": "z", "angle": 45})]})
    W(("blockstates", "cog_stand.json"), {"variants": {"": {"model": "projectmagus:block/cog_stand"}}})
    for n in ("held_stone", "hour_gate"):
        W(("blockstates", n + ".json"), {"variants": {"": {"model": "projectmagus:block/forge_station"}}})
    W(("blockstates", "ticking_gate.json"), {"variants": {f"along_x={v}": {"model": "projectmagus:block/forge_station"} for v in ("true", "false")}})


# ---------------------------------------------------------------- things

def arms():
    texture("arm_gold", GOLD)
    texture("arm_ivory", IVORY)
    texture("arm_night", NIGHT)
    texture("arm_amber", lambda f, x, y, w, h, r: {"base": lerp((255, 214, 120), (255, 160, 60), r.random())})
    t = dict(gold="arm_gold", ivory="arm_ivory", night="arm_night", amber="arm_amber", ebony="arm_ebony", steel="arm_steel")
    arm("minute_hand", t, [box((7.3, -7, 7.3), (1.4, 8, 1.4), "#ebony"), box((6.9, -9, 6.9), (2.2, 2.2, 2.2), "#gold"), box((7.4, 1, 5.2), (1.2, 1.2, 5.6), "#gold"), box((7.4, 2, 7.1), (1.2, 4, 1.8), "#gold"),
                           box((7.5, 6, 5.9), (1, 1.2, 4.2), "#gold"), box((7.5, 7, 5.3), (1, 3, 1.2), "#gold"), box((7.5, 7, 9.5), (1, 3, 1.2), "#gold"), box((7.5, 10, 5.9), (1, 1.2, 4.2), "#gold"), box((7.7, 7.4, 7), (0.6, 2.6, 2), "#amber", glow=10),
                           box((7.5, 11, 7.2), (1, 15, 1.6), "#gold"), box((7.55, 12, 6.8), (0.9, 9, 2.4), "#steel"), box((7.6, 26, 7.5), (0.8, 4, 1), "#amber", glow=8)], lift=2, icon=0.54)
    arm("hour_hand", t, [box((7.2, -10, 7.2), (1.6, 12, 1.6), "#ebony"), box((6.7, -12.2, 6.7), (2.6, 2.6, 2.6), "#gold"), box((7, 2, 4), (2, 1.6, 8), "#gold"), box((7.2, 3.4, 6.6), (1.6, 5, 2.8), "#gold"),
                         box((7.1, 8, 4.6), (1.8, 1.8, 6.8), "#gold"), box((7.1, 9.4, 3.4), (1.8, 5.2, 2), "#gold"), box((7.1, 9.4, 10.6), (1.8, 5.2, 2), "#gold"), box((7.1, 14.2, 4.6), (1.8, 1.8, 6.8), "#gold"), box((7.4, 10, 6), (1.2, 4, 4), "#amber", glow=12),
                         box((7.1, 16, 5.8), (1.8, 9, 4.4), "#gold"), box((7.2, 25, 6.5), (1.6, 4, 3), "#gold"), box((7.3, 29, 7.2), (1.4, 3, 1.6), "#amber", glow=12)], lift=2, icon=0.5, scale=1.0)
    teeth = [box((2.2 + 3.1 * i, y, 1.4), (1.8, 3.4, 13.2), "#gold") for i in range(4) for y in (12.6, 23)]
    arm("palace_maul", t, [box((7.1, -14, 7.1), (1.8, 32, 1.8), "#ebony"), box((6.4, -16, 6.4), (3.2, 3, 3.2), "#gold"), box((6.8, 8, 6.8), (2.4, 2.4, 2.4), "#gold"), box((3, 13, 2), (10, 13, 12), "#night"), box((2.6, 18, 1.6), (10.8, 3, 12.8), "#amber", glow=12),
                           box((2.4, 12, 1.6), (11.2, 2.4, 12.8), "#gold"), box((2.4, 24.6, 1.6), (11.2, 2.4, 12.8), "#gold"), *teeth, box((6.6, 27, 6.6), (2.8, 3, 2.8), "#gold"), box((7.2, 30, 7.2), (1.6, 2, 1.6), "#amber", glow=12)], lift=2, icon=0.46, scale=1.05)


def icons():
    g = {"a": (255, 236, 168), "b": (226, 184, 96), "c": (164, 116, 54), "d": (84, 54, 38), "w": (250, 244, 228), "p": (222, 210, 184), "k": (46, 40, 58), "r": (206, 60, 54), "s": (196, 226, 238), "t": (130, 166, 190), "y": (255, 214, 120), "o": (240, 168, 70)}
    pixel("stopped_watch", [".......dd.......", "......daad......", "......dbbd......", ".....ddddddd....", "...ddbaabbcdd...", "..dbwwwwwwwwcd..", "..dbwwwkwwwpcd..", ".dbwwwwkwwwwpcd.", ".dawwwwkwwwwpcd.", ".dbwwwwkkkwwpcd.", ".dbwwwwwwwwwpcd.", "..dbwwwwwwwpcd..", "..dcppwwwpppcd..", "...ddcccccccd...", ".....ddddddd....", "................"], g)
    pixel("spare_second", ["................", "................", ".......y........", ".......y........", "......yay.......", "...y..yay..y....", "....yyaaayy.....", ".....yawaay.....", "..yyaawwwaayy...", ".....yawaay.....", "....yyaaayy.....", "...y..yay..y....", "......yay.......", ".......y........", ".......y........", "................"], g)
    cog = ["................", "......dddd......", "..dd..dabd..dd..", ".dabddabbcddabd.", ".dbbbabbbbbabcd.", "..dbabbccbbbcd..", "..dabbcddcbbcd..", "ddabbcd..dcbbcdd", "dabbbcd..dcbbbcd", "ddbbbcd..dcbbcdd", "..dbbbcddcbbcd..", "..dbbbbccbbbcd..", ".dbbbabbbbbbbcd.", ".dccddbbbcddccd.", "..dd..dccd..dd..", "......dddd......"]
    pixel("brass_cog", cog, g)
    pixel("silver_cog", cog, {"a": (250, 252, 255), "b": (200, 208, 222), "c": (134, 142, 164), "d": (66, 70, 92)})
    pixel("great_cog", [r.replace("dcbbcd", "dobbcd") for r in cog], {"a": (150, 164, 214), "b": (84, 94, 142), "c": (50, 56, 94), "d": (24, 24, 44), "o": (255, 176, 74)})
    pixel("hour_seal", ["................", ".....bbbbbb.....", "...bbaaaaaabb...", "..baaccccccabb..", "..bacddddddcab..", ".baacdssssdccab.", ".baccddyyddcccb.", ".bacccdyydccccb.", ".baccddyyddcccb.", ".bbacdsyysdcccb.", "..bacdyyyydccb..", "..bbaddddddccc..", "...bbbaabbbcc...", ".....bccccc.....", "................"], g)
    pixel("still_hourglass", ["..dddddddddddd..", "..dabbbbbbbbcd..", "..dddddddddddd..", "...dsssssssd....", "...dsyyyyysd....", "...dsyyyyysd....", "....dsyyysd.....", ".....dsysd......", "......dyd.......", ".....dsysd......", "....dsswssd.....", "...dssswsssd....", "...dsswwwssd....", "..dddddddddddd..", "..dabbbbbbbbcd..", "..dddddddddddd.."], g)
    pixel("still_page", ["................", "..aaaaaaaaab....", "..aiiiaiiiabb...", "..aaaaaaaaabc...", "..aiiaiiiiabc...", "..aaaaaaaaabc...", "..aiiiiaiiabc...", "..aaaaaaaaabc...", "..aiiaiigaabc...", "..aaaaagygabc...", "..aaaaaagaabc...", "..aaaaaaaabbc...", "..bbaaaabbbcc...", "..ccccccccccc...", "................"], {"a": (246, 240, 222), "b": (220, 208, 180), "c": (166, 148, 120), "i": (96, 84, 84), "g": (222, 180, 92), "y": (255, 232, 160)})
    for n in ("stopped_watch", "spare_second", "brass_cog", "silver_cog", "great_cog", "hour_seal", "still_hourglass", "still_page"):
        flat(n)

    def piece(name, rows, a, b, c, d, h, e=None, k=(26, 24, 40), **more):
        pixel(name, rows, dict(a=a, b=b, c=c, d=d, h=h, e=e or h, k=k, **more))
        flat(name)
    ivory = ((250, 244, 228), (216, 204, 180), (160, 146, 128), (60, 52, 60), (232, 190, 104), (72, 94, 158))
    helm = [r.ljust(16, ".") for r in wear_art.HELM]
    helm[0], helm[1] = ".......ee.......", ".....eeeeee....."
    for n, rows in (("helm", helm), ("cuirass", wear_art.PLATE), ("greaves", wear_art.LEGS), ("sabatons", wear_art.FEET)):
        piece("hourguard_" + n, rows, *ivory)
    piece("colossus_crown", [".......h", ".......h", "..h....h....h", "..h..h.h.h..h", "..h..h.h.h..h", "..hddhdhdhddh", "..dhhhhhhhhhd", "..dabbbbbbbcd", "..dabbkkbbbcd", "..dyykkkkyycd", "..dabbkkbbbcd", "..dabbkkbbbcd", "..dabbkkbbbcd", "...ddd..dddd"], (136, 148, 190), (78, 86, 122), (46, 50, 80), (22, 20, 36), (236, 194, 106), y=(255, 190, 80))
    piece("second_hand", ["", "....dd.dd.dd", "...dabdabdabd", "...dabdabdabd", "...dabdabdabd.d", "...dabbabbabddad", "...dabbbbbbbdabd", "...dabhhhbbbbbd", "...dahwkwhbbbd", "...dahwkkhbbcd", "...dahwwwhbcd", "....dahhhbcd", "....deeeeeed", "....dabbbbcd", "...dabbbbbccd", "...ddddddddd"], (150, 112, 88), (114, 78, 64), (78, 50, 46), (40, 26, 30), (236, 194, 106), (236, 194, 106), w=(250, 244, 228))
    kiln_art.gloved("second_hand")
    piece("meal_bun", ["", "", "", "....s...s", ".....s...s", "....s...s", "", ".....ddddd", "...ddabbbbdd", "..dabhabhabcd", ".dabbbbbhbbbcd", ".dabhbbbbbhbcd", ".dbbbbbbbbbccd", "..dcccccccccd", "...ddddddddd"], (246, 200, 126), (222, 158, 86), (166, 104, 58), (88, 52, 38), (255, 240, 206), s=(232, 226, 220))
    piece("meal_broth", ["", "....s..s", ".....s..s", "....s..s", "", ".dddddddddddd", "dhyyyyryyyyyhd", "dhyoyyyyyoyyhd", ".dhhhhhhhhhhd", ".dabbbbbbbbcd", ".dabbbbbbbbcd", "..dabbbbbbcd", "...dabbbbcd", "...dhhhhhhd", "....dddddd"], (246, 242, 234), (216, 208, 200), (160, 150, 152), (70, 60, 72), (232, 190, 104), s=(232, 226, 220), y=(240, 196, 100), r=(214, 90, 60), o=(240, 140, 60))
    for n in ("meal_bun", "meal_broth"):
        im = Image.new("RGBA", (18, 18))
        im.paste(Image.open(out("textures/item", n + ".png")), (1, 1))
        im.save(out("textures/mob_effect", n + ".png"))


def worn():
    white, shadow, gold, blue = (238, 228, 206), (186, 172, 150), (232, 190, 104), (66, 88, 150)

    def guard(part, f, x, y, w, h, r):
        c = lerp(white, shadow, 0.5 * r.random() + 0.4 * y / max(1, h))
        if part == "head":
            if f == "front" and (y == 4 and x in (1, 2, 5, 6) or y > 5 and x in (3, 4)):
                return None
            return gold if f == "front" and x in (3, 4) or side(f) and y == 2 or f == "up" and x in (3, 4) else c
        if part == "chest":
            if f == "front" and 2 <= x <= 5 and 3 <= y <= 6:
                return (60, 52, 66) if (x, y) in ((4, 4), (4, 5), (5, 5)) else gold if x in (2, 5) and y in (3, 6) else (250, 244, 228)
            return gold if y in (0, 9) else blue if f == "front" and y > 9 and x in (3, 4) else c
        if part == "arm":
            return gold if y in (3, 9) and side(f) else blue if 4 <= y <= 5 and side(f) else c
        if part == "waist":
            return gold if y == 9 else c if y > 9 else None
        if part == "leg":
            return gold if y in (4, 5) and f == "front" else None if y > 10 else c if y > 1 else blue
        return None if y < 5 and side(f) or f == "up" else gold if y == 5 else c
    wear_art.dress("hourguard", guard)
    wear_art.dress("colossus_crown", lambda part, f, x, y, w, h, r: None)
    m = Model("wear_plume", 64, 64)
    m.bone("all", (0, 0, 0))
    m.bone("plume", (0, 8.6, 1), "all", (-12, 0, 0))
    m.cube("plume", (-1, 8.6, -3), (2, 5, 7), plumes(blue))
    m.cube("plume", (-1, 5, 3.6), (2, 7, 2), plumes(shade(blue, 0.85)))
    m.save()
    m = Model("wear_rays", 128, 64)
    m.bone("all", (0, 0, 0))
    steel = iron((74, 80, 108), (30, 32, 52), (136, 146, 186))
    m.cube("all", (-4.9, 3, -4.9), (9.8, 5.6, 9.8), lambda f, x, y, w, h, r: {} if f == "down" or f == "front" and y > 2 and 1 < x < w - 2 else (GOLD if y < 2 and side(f) else steel)(f, x, y, w, h, r))
    for i in range(12):
        m.bone(f"ray{i}", (0, 8.4, 0), "all", (0, i * 30, 0))
        m.cube(f"ray{i}", (-0.5, 8, -5.4), (1, 7 if i == 0 else 5 if i in (4, 8) else 2.6, 1), GOLD if i % 4 else lit((255, 200, 100)))
    m.save()
    m = Model("wear_second", 64, 64)
    m.bone("all", (0, 0, 0))
    hide = lambda f, x, y, w, h, r: {"base": shade((126, 88, 70) if (x * 3 + y * 5) % 11 else (92, 60, 52), LIGHT[f] * (0.9 + 0.16 * r.random()))}
    m.cube("all", (-2, -10, -2), (4, 7, 4), hide, inflate=0.34)
    m.cube("all", (-2, -3, -2), (4, 1, 4), GOLD, inflate=0.5)
    m.bone("watch", (2.6, -7, 0), "all")
    m.cube("watch", (2.3, -9, -2), (1, 4, 4), lambda f, x, y, w, h, r: dial(at=(10, 2))("front" if f in ("left", "right") else "up", x, y, w, h, r))
    m.save()


def pictures():
    """The bars, and the face of the great clock, which has everything on it but the hands."""
    n = 256
    im = Image.new("RGBA", (n, n))
    for x in range(n):
        for y in range(n):
            u, v = (x - 127.5) / 126, (y - 127.5) / 126
            d, a = math.hypot(u, v), math.atan2(u, -v) % (2 * math.pi)
            if d > 1:
                continue
            c = (*lerp((255, 248, 228), (236, 220, 184), d), 255)
            hour = a / (math.pi / 6)
            off = abs(hour - round(hour)) * math.pi / 6 * d
            tick = a / (math.pi / 30)
            if d > 0.93 or 0.6 < d < 0.615 or 0.9 < d < 0.91:
                c = (186, 134, 62, 255)
            elif 0.66 < d < 0.86 and off < (0.045 if round(hour) % 3 == 0 else 0.018):
                c = (44, 40, 62, 255)
            elif 0.88 < d < 0.9 and abs(tick - round(tick)) < 0.14:
                c = (44, 40, 62, 255)
            elif d < 0.5 and 0.47 < d:
                c = (206, 158, 84, 255)
            elif d < 0.47 and abs(math.sin(a * 6) * 0.14 + 0.28 - d) < 0.012:
                c = (206, 158, 84, 255)
            im.putpixel((x, y), c)
    im.save(out("textures/fx", "great_clock.png"))
    im = Image.new("RGBA", (32, 64))
    for x in range(32):
        for y in range(64):
            bar = x % 8 in (3, 4)
            rail = y % 32 in (4, 5, 6)
            ring = 2.4 < math.hypot(x % 16 - 7.5, y % 32 - 20) < 4
            if bar or rail or ring:
                c = shade((234, 192, 106), (1.08 if x % 8 == 3 or y % 32 == 4 else 0.8) * (0.94 + 0.1 * random.Random(x * 99 + y).random()))
                im.putpixel((x, y), (*[min(255, int(v)) for v in c], 255))
    im.save(out("textures/fx", "gate_bars.png"))


kiln_art.EGGS.update({"hourguard": ((236, 226, 204), (66, 88, 150)), "hour_archer": ((236, 226, 204), (196, 62, 58)), "tock": ((222, 180, 92), (110, 76, 50)), "hour_echo": ((206, 222, 236), (110, 130, 170)), "palace_colossus": ((54, 60, 92), (255, 168, 62)),
                      "courtier": ((206, 196, 226), (240, 206, 130)), "mayfly": ((255, 232, 160), (190, 222, 236)), "still_king": ((240, 232, 212), (62, 74, 128)), "noctharoth_risen": ((10, 8, 26), (240, 240, 255))})


def risen():
    """The same thing, with all of them still in its eyes."""
    rng = random.Random(311)
    skin, glow = Image.open(out("textures/entity", "noctharoth.png")).convert("RGBA"), Image.open(out("textures/entity", "noctharoth_glow.png")).convert("RGBA")
    new, lit_ = Image.new("RGBA", skin.size), Image.new("RGBA", skin.size)
    for x in range(skin.width):
        for y in range(skin.height):
            r, g, b, a = skin.getpixel((x, y))
            if not a:
                continue
            k = (r + g + b) / 765
            c = lerp((8, 8, 24), (120, 126, 190), min(1, k * 1.7))
            new.putpixel((x, y), (*[int(v) for v in c], a))
            gr, gg, gb, ga = glow.getpixel((x, y))
            if ga and gr + gg + gb > 40:
                m = min(1, (gr + gg + gb) / 420)
                lit_.putpixel((x, y), (*[int(v) for v in lerp((90, 100, 190), (255, 248, 226), m)], ga))
            elif rng.random() < 0.05:
                s = rng.random()
                lit_.putpixel((x, y), (*[int(v) for v in shade(((255, 240, 210), (200, 214, 255), (255, 214, 160))[rng.randrange(3)], 0.35 + 0.65 * s)], 255))
    new.save(out("textures/entity", "noctharoth_risen.png"))
    lit_.save(out("textures/entity", "noctharoth_risen_glow.png"))
    pixel("last_light", ["................", ".......w........", ".......w........", "..y...www...y...", "...y..www..y....", "....yywwwyy.....", "....ywwwwwy.....", ".wwwwwwwwwwwww..", "....ywwwwwy.....", "....yywwwyy.....", "...y..www..y....", "..y...www...y...", ".......w........", ".......w........", "................", "................"], {"w": (255, 252, 240), "y": (255, 222, 150)})
    flat("last_light")


def build():
    risen()
    for name, c in (("", (66, 88, 150)), ("_red", (186, 58, 54))):
        soldier("hourguard" + name, c, False)
        soldier("hour_archer" + name, c, True)
    tock()
    echo()
    colossus()
    court()
    mayfly()
    stone()
    king()
    blocks()
    arms()
    icons()
    worn()
    pictures()


if __name__ == "__main__":
    build()
    kiln_art.eggs()
