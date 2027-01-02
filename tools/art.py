"""Builds every texture, model and icon in the mod. Run from the project root: python tools/art.py

Models are written twice: as Bedrock geometry the game loads, and as .bbmodel files to open in Blockbench.
If you edit a model in Blockbench, export it over the .geo.json and stop running this script for that model.
"""
import base64, io, json, math, os, random, uuid
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/projectmagus")
BB = os.path.join(ROOT, "blockbench")


def out(*parts):
    path = os.path.join(ASSETS, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    return path


def uid(text):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "projectmagus/" + text))


def lerp(a, b, t):
    return tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))


def rgb(h):
    return (h >> 16 & 255, h >> 8 & 255, h & 255)


# ---------------------------------------------------------------- models

class Model:
    """Collects bones and cubes, packs their box UVs, and paints each cube face with a function."""

    def __init__(self, name, tw, th):
        self.name, self.tw, self.th = name, tw, th
        self.bones, self.cubes = [], []
        self.layers = {}
        self.rng = random.Random(name)
        self.cx = self.cy = self.row = 0

    def bone(self, name, pivot, parent=None, rotation=(0, 0, 0)):
        self.bones.append(dict(name=name, pivot=list(pivot), parent=parent, rotation=list(rotation)))

    def cube(self, bone, origin, size, paint, inflate=0, same_uv=None):
        w, h, d = (int(math.ceil(s)) for s in size)
        if same_uv is not None:
            u, v = same_uv
        else:
            fw, fh = 2 * (w + d), h + d
            if self.cx + fw > self.tw:
                self.cx, self.cy, self.row = 0, self.cy + self.row, 0
            u, v = self.cx, self.cy
            self.cx += fw
            self.row = max(self.row, fh)
            assert self.cy + fh <= self.th, f"{self.name}: texture full at {self.cy + fh}"
            faces = dict(up=(u + d, v, w, d), down=(u + d + w, v, w, d), right=(u, v + d, d, h),
                         front=(u + d, v + d, w, h), left=(u + d + w, v + d, d, h), back=(u + 2 * d + w, v + d, w, h))
            for face, (x, y, fw_, fh_) in faces.items():
                for px in range(fw_):
                    for py in range(fh_):
                        for layer, colour in paint(face, px, py, fw_, fh_, self.rng).items():
                            if colour:
                                self.layer(layer).putpixel((x + px, y + py), colour if len(colour) == 4 else (*colour, 255))
        self.cubes.append(dict(bone=bone, origin=list(origin), size=[w, h, d], uv=[u, v], inflate=inflate))
        return u, v

    def layer(self, name):
        return self.layers.setdefault(name, Image.new("RGBA", (self.tw, self.th)))

    def save(self):
        for layer, image in self.layers.items():
            image.save(out("textures/entity", self.name + ("" if layer == "base" else "_" + layer) + ".png"))
        bones = []
        for b in self.bones:
            entry = dict(name=b["name"], pivot=b["pivot"])
            if b["parent"]:
                entry["parent"] = b["parent"]
            if any(b["rotation"]):
                entry["rotation"] = b["rotation"]
            cubes = []
            for c in self.cubes:
                if c["bone"] == b["name"]:
                    cube = dict(origin=c["origin"], size=c["size"], uv=c["uv"])
                    if c["inflate"]:
                        cube["inflate"] = c["inflate"]
                    cubes.append(cube)
            if cubes:
                entry["cubes"] = cubes
            bones.append(entry)
        geo = {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": "geometry.projectmagus." + self.name, "texture_width": self.tw, "texture_height": self.th,
                            "visible_bounds_width": 4, "visible_bounds_height": 4, "visible_bounds_offset": [0, 1, 0]},
            "bones": bones}]}
        json.dump(geo, open(out("geo", self.name + ".geo.json"), "w"), indent="\t")
        json.dump(self.bbmodel(), open(os.path.join(BB, self.name + ".bbmodel"), "w"), indent="\t")

    def bbmodel(self, animations=None):
        elements, groups = [], {}
        for b in self.bones:
            p, r = b["pivot"], b["rotation"]
            groups[b["name"]] = dict(name=b["name"], origin=[-p[0], p[1], p[2]], rotation=[-r[0], -r[1], r[2]],
                                     uuid=uid(self.name + b["name"]), export=True, isOpen=True, locked=False, visibility=True, autouv=0, children=[])
        for i, c in enumerate(self.cubes):
            o, s = c["origin"], c["size"]
            cube_id = uid(f"{self.name}{i}")
            pivot = groups[c["bone"]]["origin"]
            elements.append({"name": c["bone"], "box_uv": True, "rescale": False, "locked": False, "from": [-(o[0] + s[0]), o[1], o[2]],
                             "to": [-o[0], o[1] + s[1], o[2] + s[2]], "autouv": 0, "color": i % 8, "inflate": c["inflate"],
                             "origin": pivot, "uv_offset": c["uv"], "type": "cube", "uuid": cube_id})
            groups[c["bone"]]["children"].append(cube_id)
        outliner = []
        for b in self.bones:
            (groups[b["parent"]]["children"] if b["parent"] else outliner).append(groups[b["name"]])
        textures = []
        for i, (layer, image) in enumerate(self.layers.items()):
            buffer = io.BytesIO()
            image.save(buffer, "PNG")
            textures.append(dict(name=self.name + ("" if layer == "base" else "_" + layer) + ".png", folder="", namespace="", id=str(i),
                                 width=self.tw, height=self.th, uv_width=self.tw, uv_height=self.th, particle=False, visible=True, mode="bitmap",
                                 saved=True, uuid=uid(self.name + "tex" + layer), source="data:image/png;base64," + base64.b64encode(buffer.getvalue()).decode()))
        model = {"meta": {"format_version": "4.10", "model_format": "bedrock", "box_uv": True}, "name": self.name,
                 "model_identifier": "projectmagus." + self.name, "visible_box": [4, 4, 1], "resolution": {"width": self.tw, "height": self.th},
                 "elements": elements, "outliner": outliner, "textures": textures}
        if animations:
            model["animations"] = animations
        return model


def shade(colour, amount):
    return tuple(max(0, min(255, int(c * amount))) for c in colour)


def skull():
    m = Model("skull", 64, 64)
    bone_a, bone_b, dark = (226, 217, 188), (168, 153, 116), (24, 18, 20)
    light = {"up": 1.06, "front": 1.0, "left": 0.86, "right": 0.86, "back": 0.78, "down": 0.6}

    def bone(face, x, y, w, h, rng):
        t = y / max(1, h - 1) * 0.55 + rng.random() * 0.28
        return {"base": shade(lerp(bone_a, bone_b, t), light[face])}

    def cranium(face, x, y, w, h, rng):
        px = bone(face, x, y, w, h, rng)
        if face == "front":
            left = 1 <= x <= 3 and 3 <= y <= 6
            right = w - 4 <= x <= w - 2 and 3 <= y <= 6
            if (left or right) and not ((x in (1, w - 2)) and y == 6):
                px = {"base": dark}
                if (x in (2, 3) if left else x in (w - 4, w - 3)) and y in (4, 5):
                    px["glow"] = (190, 255, 120) if y == 4 else (110, 220, 60)
                elif y in (3, 6) or x in (1, w - 2):
                    px["glow"] = (60, 140, 30, 110)
            elif x in (w // 2 - 1, w // 2) and y >= 6:
                px = {"base": dark}
            elif y == 2 and rng.random() < 0.8:
                px["base"] = shade(bone_a, 1.08)
        elif face in ("left", "right") and y in (4, 5) and 3 <= x <= 6:
            px["base"] = shade(px["base"], 0.78)
        elif face == "up" and (x, y) in ((3, 2), (4, 3), (4, 4), (5, 5), (5, 6), (6, 6), (4, 5)):
            px["base"] = shade(bone_b, 0.6)
        return px

    def teeth(face, x, y, w, h, rng):
        if face in ("front", "left", "right"):
            return {"base": shade((240, 232, 205), light[face])} if x % 2 == 0 else {"base": dark}
        return bone(face, x, y, w, h, rng)

    m.bone("head", (0, 0, 0))
    m.cube("head", (-5, 5, -5), (10, 8, 10), cranium)
    m.cube("head", (-5, 10, -6), (10, 1, 1), bone)           # brow
    m.cube("head", (-5, 5, -6), (2, 2, 1), bone)              # cheekbones
    m.cube("head", (3, 5, -6), (2, 2, 1), bone)
    m.cube("head", (-3, 3, -5), (6, 2, 7), bone)              # upper jaw
    m.cube("head", (-3, 2, -5), (6, 1, 6), teeth)
    m.bone("jaw", (0, 4, 2), "head")
    m.cube("jaw", (-4, 0, -5), (8, 2, 7), bone)
    m.cube("jaw", (-3, 2, -5), (6, 1, 5), teeth, inflate=-0.1)
    m.save()


def soul():
    m = Model("soul", 64, 64)
    deep, mid, pale = (18, 84, 104), (64, 176, 180), (206, 255, 244)

    def cloth(face, x, y, w, h, rng):
        t = y / max(1, h - 1)
        fold = 0.5 + 0.5 * math.sin(x * 1.9)
        colour = lerp(lerp(mid, deep, t), pale, 0.18 * fold)
        alpha = int(235 - 90 * t - rng.random() * 25)
        return {"base": (*colour, alpha)}

    def ragged(face, x, y, w, h, rng):
        px = cloth(face, x, y, w, h, rng)
        if y > h * 0.55 and rng.random() < (y / h - 0.45):
            return {}
        return px

    def hood(face, x, y, w, h, rng):
        if face == "front":
            if 1 <= x < w - 1 and y >= 2:
                return {"base": (8, 34, 48, 250)} if y < h - 1 else {}
            return {"base": (*pale, 240)}
        return cloth(face, x, y, w, h, rng)

    def face_(face, x, y, w, h, rng):
        if face != "front":
            return {"base": (*mid, 220)}
        eye = y in (2, 3) and x in (1, 4) or y == 3 and x in (1, 4)
        px = {"base": (*lerp(pale, mid, y / h), 245)}
        if y in (2, 3) and x in (0, 1, 4, 5):
            px = {"base": (6, 22, 32, 255)}
        if eye:
            px["glow"] = (255, 255, 255)
        if y == 5 and x in (2, 3):
            px = {"base": (6, 22, 32, 255)}
        return px

    def claw(face, x, y, w, h, rng):
        return {"base": (*lerp(mid, pale, y / max(1, h - 1)), 240)}

    m.bone("body", (0, 10, 0))
    m.cube("body", (-4, 1, -2), (8, 9, 4), cloth)
    m.bone("hood", (0, 10, 0), "body")
    m.cube("hood", (-4, 9, -4), (8, 8, 8), hood, inflate=0.4)
    m.cube("hood", (-3, 10, -4), (6, 6, 1), face_)
    m.cube("hood", (-2, 14, 3), (4, 3, 4), cloth)            # the hood's trailing point
    m.bone("jaw", (0, 11, -2), "hood")
    m.cube("jaw", (-2, 8, -4), (4, 2, 2), claw)
    for side, x in (("right", -6), ("left", 4)):
        m.bone("arm_" + side, (x + 1, 9, 0), "body")
        m.cube("arm_" + side, (x, 1, -1), (2, 9, 2), cloth)
        for i in range(3):
            m.cube("arm_" + side, (x - 0.5 + i, -2, -1 + (i % 2)), (1, 3, 1), claw)
    for i in range(5):
        m.bone(f"tatter{i}", (-3.2 + i * 1.6, 2, 0.5), "body")
        m.cube(f"tatter{i}", (-4.2 + i * 1.6, -7 + (i % 2) * 2, 0 + (i % 2)), (2, 9 - (i % 2) * 2, 1), ragged)
    m.save()


def aegis():
    m = Model("aegis", 128, 64)
    gold, bronze, bright = (255, 206, 92), (140, 84, 30), (255, 246, 196)

    def plate(face, x, y, w, h, rng):
        edge = x in (0, w - 1) or y in (0, h - 1)
        if face in ("up", "down"):
            centre = abs(x - (w - 1) / 2) < 0.8
            colour = bright if edge else gold if centre or (x + y) % 5 == 0 and rng.random() < 0.7 else lerp((196, 134, 48), bronze, rng.random() * 0.6)
            return {"base": (*shade(colour, 1.0 if face == "up" else 0.88), 238)}
        return {"base": (*bright, 245)}

    def boss(face, x, y, w, h, rng):
        r = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
        if face in ("up", "down"):
            return {"base": (*(bright if r < 1.6 else gold if r < 3 else bronze), 250)}
        return {"base": (*gold, 250)}

    m.bone("root", (0, 0, 0))
    m.cube("root", (-4, -1, -4), (8, 3, 8), boss)
    inner = outer = spike = None
    for i in range(8):
        m.bone(f"plate{i}", (0, 1, 0), "root", (12, i * 45, 0))
        inner = m.cube(f"plate{i}", (-5, 0, -18), (10, 1, 14), plate, same_uv=inner)
        outer = m.cube(f"plate{i}", (-8, 0.4, -31), (16, 1, 14), plate, same_uv=outer)
        spike = m.cube(f"plate{i}", (-2, 0.7, -38), (4, 1, 9), plate, same_uv=spike)
    m.save()


def ice_fang():
    m = Model("ice_fang", 64, 32)

    def ice(face, x, y, w, h, rng):
        colour = lerp((236, 252, 255), (74, 160, 226), y / max(1, h - 1) * 0.7 + rng.random() * 0.25)
        if x == 0 or (x + y * 2) % 7 == 0:
            colour = (255, 255, 255)
        return {"base": (*colour, 232)}

    m.bone("root", (0, 0, 0))
    m.cube("root", (-3, 0, -3), (6, 7, 6), ice)
    m.cube("root", (-2, 7, -2), (4, 6, 4), ice)
    m.cube("root", (-1, 13, -1), (2, 6, 2), ice)
    m.cube("root", (-0.5, 19, -0.5), (1, 3, 1), ice)
    m.cube("root", (2, 0, -1), (2, 9, 2), ice)
    m.cube("root", (-4, 0, 0), (2, 6, 2), ice)
    m.save()


def chain():
    m = Model("chain", 32, 32)

    def link(face, x, y, w, h, rng):
        colour = lerp((255, 120, 110), (150, 8, 28), rng.random() * 0.75)
        if face == "up":
            colour = (255, 176, 160)
        return {"base": (*colour, 255)}

    m.bone("root", (0, 0, 0))
    m.cube("root", (-3, -1, -5), (2, 2, 10), link)
    m.cube("root", (1, -1, -5), (2, 2, 10), link)
    m.cube("root", (-1, -1, -5), (2, 2, 2), link)
    m.cube("root", (-1, -1, 3), (2, 2, 2), link)
    m.save()


def fist_shape(m, paint, knuckle, cuff):
    """A clenched right hand, knuckles forward (-Z), thumb folded across the front."""
    m.bone("root", (0, 0, 0))
    m.cube("root", (-5, -5, -4), (10, 10, 9), paint)
    for i in range(4):
        m.cube("root", (-5.2 + i * 2.6, -1 + (0.4 if i in (1, 2) else 0), -7), (2, 6, 4), knuckle)
        m.cube("root", (-5.2 + i * 2.6, -4.6, -6.2), (2, 4, 3), paint)
    m.cube("root", (-6.4, -4.5, -6.6), (3, 3, 7), knuckle)
    m.cube("root", (-4, -4, 5), (8, 8, 5), paint)
    m.cube("root", (-5, -5, 9), (10, 10, 3), cuff)


def light_fist():
    m = Model("light_fist", 128, 64)
    deep, mid, pale = (10, 120, 50), (52, 214, 104), (206, 255, 220)

    def lit(base):
        def paint(face, x, y, w, h, rng):
            edge = x in (0, w - 1) or y in (0, h - 1)
            line = (x + y) % 4 == 0
            c = pale if edge else lerp(mid, deep, 0.25 + rng.random() * 0.35 if not line else 0.05)
            return {"base": (*shade(c, base), 226 if edge else 176)}
        return paint
    fist_shape(m, lit(0.95), lit(1.08), lit(1.15))
    m.save()


def titan_fist():
    m = Model("titan_fist", 128, 128)
    a, b = (134, 118, 100), (78, 68, 60)

    def stone(crack):
        def paint(face, x, y, w, h, rng):
            t = rng.random() * 0.7 + 0.3 * (y / max(1, h - 1))
            px = {"base": shade(lerp(a, b, t), {"up": 1.12, "down": 0.6, "front": 1, "back": 0.8}.get(face, 0.9))}
            if x in (0, w - 1) and rng.random() < 0.4:
                px["base"] = shade(px["base"], 1.2)
            vein = w * 0.5 + math.sin(y * 0.55 + w) * w * 0.2 + math.sin(y * 1.7) * 0.8
            branch = w * 0.5 + (y - h * 0.45) * (0.7 if face in ("front", "left") else -0.7)
            if crack and (abs(x - vein) < 0.75 or abs(y - h * 0.45) < h * 0.2 and abs(x - branch) < 0.6):
                px = {"base": (255, 176, 74), "glow": (255, 170, 60, 235)}
            return px
        return paint

    m.bone("root", (0, 0, 0))
    m.cube("root", (-6, 24, -6), (12, 11, 12), stone(True))        # palm
    for i in range(4):
        m.cube("root", (-6.4 + i * 3.3, 33, -8), (3, 5, 9), stone(False))   # knuckles on top
        m.cube("root", (-6.4 + i * 3.3, 26, -9), (3, 7, 3), stone(i % 2 == 0))
    m.cube("root", (-8.5, 26, -9.5), (4, 4, 9), stone(False))      # thumb
    m.cube("root", (-5, 0, -5), (10, 25, 10), stone(True))         # forearm
    m.cube("root", (-7, 0, -7), (14, 7, 14), stone(False))         # broken ground round the wrist
    m.cube("root", (4, 5, -6), (3, 6, 4), stone(False))
    m.cube("root", (-7, 6, 1), (3, 5, 4), stone(False))
    m.save()


def blade():
    m = Model("blade", 64, 64)

    def steel(face, x, y, w, h, rng):
        long = max(w, h)
        along = (x if w >= h else y) / max(1, long - 1)
        c = lerp((255, 255, 255), (150, 140, 255), along * 0.6 + rng.random() * 0.2)
        return {"base": (*c, 240)}

    def gold(face, x, y, w, h, rng):
        return {"base": (*lerp((236, 226, 255), (112, 96, 214), rng.random() * 0.8), 255)}

    m.bone("root", (0, 0, 0))
    m.cube("root", (-1.5, -0.5, -4), (3, 1, 13), steel)
    m.cube("root", (-1, -0.5, 9), (2, 1, 3), steel)
    m.cube("root", (-0.5, -0.5, 12), (1, 1, 2), steel)
    m.cube("root", (-4, -1, -6), (8, 2, 2), gold)
    m.cube("root", (-0.5, -0.5, -10), (1, 1, 4), gold)
    m.cube("root", (-1, -1, -12), (2, 2, 2), gold)
    m.save()


def dragon():
    m = Model("dragon", 128, 128)
    deep, mid, pale = (74, 8, 48), (196, 34, 108), (255, 178, 212)

    def scale(face, x, y, w, h, rng):
        s = (x + (y // 2) * 2) % 4
        c = lerp(mid, deep, 0.2 + 0.5 * (y / max(1, h - 1)) + (0.18 if s == 0 else 0) - (0.12 if s == 2 else 0))
        if face == "up" and abs(x - (w - 1) / 2) < 1:
            c = lerp(c, pale, 0.5)
        return {"base": (*shade(c, 0.92 + rng.random() * 0.16), 236)}

    def skull_(face, x, y, w, h, rng):
        px = scale(face, x, y, w, h, rng)
        if face in ("left", "right") and 2 <= y <= 3:
            at = x if face == "right" else w - 1 - x
            if 5 <= at <= 7:
                px = {"base": (30, 4, 20, 255), "glow": (255, 236, 160) if at == 6 else (255, 150, 60)}
                px["base"] = (*px["glow"], 255)
        return px

    def horn(face, x, y, w, h, rng):
        return {"base": (*lerp((250, 224, 232), (110, 60, 92), rng.random() * 0.5 + 0.3 * x / max(1, w)), 246)}

    def fang(face, x, y, w, h, rng):
        return {"base": (255, 240, 244, 255)} if (x % 2 == 0) else {}

    def throat(face, x, y, w, h, rng):
        return {"base": (255, 120, 90, 255), "glow": (255, 150, 90)} if face in ("up", "front") else scale(face, x, y, w, h, rng)

    m.bone("neck", (0, 0, 6))
    m.cube("neck", (-4, -4, 2), (8, 8, 7), scale)
    m.cube("neck", (-3, -8, 7), (6, 8, 6), scale)
    m.bone("head", (0, 1, 3), "neck")
    m.cube("head", (-5, 0, -7), (10, 7, 10), skull_)
    m.cube("head", (-3.5, 0, -17), (7, 4, 10), scale)             # snout
    m.cube("head", (-3, 4, -16), (2, 1, 3), scale)                # nostrils
    m.cube("head", (1, 4, -16), (2, 1, 3), scale)
    m.cube("head", (-3.5, -2, -17), (7, 2, 9), fang)
    m.cube("head", (-5.5, 6, -8), (4, 2, 6), scale)               # brows
    m.cube("head", (1.5, 6, -8), (4, 2, 6), scale)
    for side, x in (("right", -5), ("left", 3)):
        m.bone("horn_" + side, (x + 1, 7, 1), "head", (28, -14 if side == "right" else 14, 0))
        m.cube("horn_" + side, (x, 6, 0), (2, 2, 9), horn)
        m.cube("horn_" + side, (x + 0.5, 6.5, 8), (1, 1, 6), horn)
    for i in range(3):
        m.cube("head", (-0.5, 7, -4 + i * 3), (1, 3 - i * 0.5, 2), horn)   # crest
    m.bone("jaw", (0, 0, -1), "head")
    m.cube("jaw", (-4, -3, -8), (8, 3, 8), throat)
    m.cube("jaw", (-3, -3, -16), (6, 2, 8), throat)
    m.cube("jaw", (-3, -1, -16), (6, 2, 8), fang)
    m.save()


def grave_hand():
    """A forearm and a clutching hand, all bone and old earth."""
    m = Model("grave_hand", 64, 64)
    pale, dark, soil = (206, 204, 168), (112, 108, 84), (70, 56, 42)

    def bone(face, x, y, w, h, rng):
        c = lerp(pale, dark, rng.random() * 0.45 + 0.25 * (y / max(1, h - 1)))
        return {"base": c if rng.random() > 0.14 else soil}

    def sleeve(face, x, y, w, h, rng):
        return {"base": shade(lerp(soil, dark, rng.random() * 0.5), 0.9)} if y < h - 1 or x % 2 else {}

    m.bone("arm", (0, 0, 0))
    m.cube("arm", (-1.5, 0, -0.5), (1, 9, 1), bone)
    m.cube("arm", (0.5, 0, -0.5), (1, 9, 1), bone)
    m.cube("arm", (-2, -1, -1.5), (4, 4, 3), sleeve)
    m.bone("hand", (0, 9, 0), "arm")
    m.cube("hand", (-2, 9, -1), (4, 3, 2), bone)
    for i in range(4):
        m.bone(f"finger{i}", (-1.5 + i, 12, 0), "hand", (0, 0, (i - 1.5) * 7))
        m.cube(f"finger{i}", (-2 + i, 12, -0.5), (1, 3, 1), bone)
        m.bone(f"tip{i}", (-1.5 + i, 15, 0.5), f"finger{i}")
        m.cube(f"tip{i}", (-2 + i, 15, -0.5), (1, 2 + (i in (1, 2)), 1), bone)
    m.bone("thumb", (2, 10, 0), "hand", (0, 0, -48))
    m.cube("thumb", (1.5, 10, -0.5), (1, 3, 1), bone)
    m.save()


def raven():
    m = Model("raven", 64, 32)

    def plume(face, x, y, w, h, rng):
        sheen = (x + y) % 3 == 0
        return {"base": lerp((22, 22, 34), (74, 72, 118), (0.5 if sheen else 0.1) + rng.random() * 0.25)}

    def wing(face, x, y, w, h, rng):
        if face in ("up", "down"):
            ragged = y >= h - 1 and x % 2 == 0
            return {} if ragged else {"base": lerp((18, 18, 30), (66, 64, 108), 0.15 + 0.5 * (x % 3 == 0) + rng.random() * 0.2)}
        return plume(face, x, y, w, h, rng)

    def head(face, x, y, w, h, rng):
        if face in ("left", "right") and y == 1 and x == 1:
            return {"base": (190, 170, 255), "glow": (200, 180, 255)}
        return plume(face, x, y, w, h, rng)

    m.bone("body", (0, 2, 0))
    m.cube("body", (-1.5, 1, -3), (3, 3, 6), plume)
    m.cube("body", (-1.5, 2, 3), (3, 1, 4), wing)
    m.bone("head", (0, 3, -3), "body")
    m.cube("head", (-1, 2.5, -6), (2, 3, 3), head)
    m.cube("head", (-0.5, 3, -8), (1, 1, 2), lambda *a: {"base": (54, 50, 60)})
    for side, x in (("right", -8), ("left", 1.5)):
        m.bone("wing_" + side, (-1.5 if side == "right" else 1.5, 3.5, 0), "body")
        m.cube("wing_" + side, (x if side == "right" else 1.5, 3.2, -2.5), (6.5, 1, 5), wing)
    m.save()


def hound():
    m = Model("hound", 64, 64)

    def pelt(face, x, y, w, h, rng):
        # Solid along the back, fraying into nothing underneath.
        low = y / max(1, h - 1) if face not in ("up", "down") else (0 if face == "up" else 1)
        if low > 0.7 and rng.random() < (low - 0.6) * 1.5:
            return {}
        return {"base": (*lerp((112, 96, 178), (30, 22, 62), low * 0.7 + rng.random() * 0.3), 246), **({"glow": (74, 58, 140)} if face == "up" or low < 0.12 else {})}

    def face_(face, x, y, w, h, rng):
        if face == "front" and y == 1 and x in (0, w - 1) or face in ("left", "right") and y == 1 and (x if face == "left" else w - 1 - x) == 0:
            return {"base": (190, 170, 255, 255), "glow": (206, 190, 255)}
        return {"base": (*lerp((118, 102, 186), (44, 34, 84), rng.random() * 0.7), 250)}

    def teeth(face, x, y, w, h, rng):
        return {"base": (222, 214, 255, 255), "glow": (120, 104, 190)} if x % 2 == 0 else {}

    m.bone("body", (0, 9, 0))
    m.cube("body", (-2.5, 7, -6), (5, 5, 6), pelt)
    m.cube("body", (-2, 7.5, 0), (4, 4, 7), pelt)
    m.cube("body", (-0.5, 11.5, -5), (1, 2, 9), pelt)      # hackles
    m.bone("head", (0, 11, -6), "body")
    m.cube("head", (-2, 9.5, -10), (4, 4, 4), face_)
    m.cube("head", (-1.5, 10.5, -14), (3, 2, 4), pelt)
    m.cube("head", (-1.5, 9.5, -14), (3, 1, 3), teeth)
    m.cube("head", (-2, 13, -8), (1, 3, 1), pelt)
    m.cube("head", (1, 13, -8), (1, 3, 1), pelt)
    m.bone("jaw", (0, 10, -10), "head")
    m.cube("jaw", (-1.5, 8.5, -13), (3, 1, 4), pelt)
    for name, x, z in (("front_left", 1, -5), ("front_right", -3, -5), ("back_left", 1, 4.5), ("back_right", -3, 4.5)):
        m.bone("leg_" + name, (x + 1, 8, z + 1), "body")
        m.cube("leg_" + name, (x, 0, z), (2, 8, 2), pelt)
    m.bone("tail", (0, 11, 7), "body")
    m.cube("tail", (-0.5, 10, 7), (1, 1, 7), pelt)
    m.save()


def statue():
    """A hooded saint with crossed arms, for hiding inside."""
    m = Model("statue", 128, 64)

    def stone(face, x, y, w, h, rng):
        c = lerp((168, 164, 154), (96, 94, 92), 0.18 + rng.random() * 0.34 + 0.25 * (y / max(1, h - 1)))
        if (x * 7 + y * 3) % 23 == 0:
            c = shade(c, 0.72)
        if face == "up" and rng.random() < 0.35 or y > h - 3 and rng.random() < 0.16:
            c = (92, 112, 70)
        return {"base": c}

    def folds(face, x, y, w, h, rng):
        c = stone(face, x, y, w, h, rng)["base"]
        return {"base": shade(c, 1.1 if x % 4 == 0 else 0.78 if x % 4 == 2 else 0.95)}

    def cowl(face, x, y, w, h, rng):
        if face == "front" and 1 < x < w - 2 and 2 < y < h - 1:
            return {"base": (34, 32, 36)}
        return stone(face, x, y, w, h, rng)

    m.bone("root", (0, 0, 0))
    m.cube("root", (-6, 0, -5), (12, 2, 10), stone)
    m.cube("root", (-5, 2, -3.5), (10, 11, 7), folds)
    m.cube("root", (-5, 13, -3), (10, 12, 6), folds)
    m.cube("root", (-5.5, 24, -5), (11, 9, 10), cowl)
    m.cube("root", (-6.5, 21, -3.5), (13, 4, 7), stone)
    m.cube("root", (-6.5, 13.5, -5.5), (13, 4, 4), stone)
    m.save()


def huntsman():
    """A dead rider on a dead horse, both mostly mist."""
    m = Model("huntsman", 128, 96)

    def mist(bright, dark):
        def paint(face, x, y, w, h, rng):
            low = y / max(1, h - 1) if face not in ("up", "down") else 0.3
            c = lerp(bright, dark, low * 0.7 + rng.random() * 0.3)
            return {"base": (*c, 235), **({"glow": shade(c, 0.45)} if rng.random() < 0.25 or face == "up" else {})}
        return paint

    hide, bone, cloak = mist((150, 214, 232), (44, 84, 112)), mist((232, 248, 250), (150, 196, 206)), mist((70, 112, 140), (22, 38, 58))

    def leg(face, x, y, w, h, rng):
        if y > h * 0.6 and rng.random() < (y / h - 0.5):
            return {}
        return hide(face, x, y, w, h, rng)

    def skull_(face, x, y, w, h, rng):
        if face in ("left", "right") and y in (1, 2) and 2 <= (x if face == "left" else w - 1 - x) <= 3:
            return {"base": (255, 255, 255, 255), "glow": (255, 255, 255)}
        return bone(face, x, y, w, h, rng)

    def hood(face, x, y, w, h, rng):
        if face == "front" and 0 < x < w - 1 and y > 0:
            eye = y == 2 and x in (1, w - 2)
            return {"base": (255, 255, 255, 255) if eye else (10, 18, 28, 255), **({"glow": (255, 255, 255)} if eye else {})}
        return cloak(face, x, y, w, h, rng)

    m.bone("body", (0, 14, 0))
    m.cube("body", (-3.5, 11, -8), (7, 7, 16), hide)
    m.bone("neck", (0, 17, -7), "body", (28, 0, 0))
    m.cube("neck", (-1.5, 15, -10), (3, 11, 5), hide)
    m.cube("neck", (-0.5, 17, -5.5), (1, 10, 2), bone)
    m.bone("head", (0, 25, -8), "neck", (22, 0, 0))
    m.cube("head", (-2, 22, -16), (4, 4, 9), skull_)
    m.bone("tail", (0, 17, 8), "body", (-30, 0, 0))
    m.cube("tail", (-1, 6, 7.5), (2, 11, 2), leg)
    for name, x, z in (("front_left", 1, -7), ("front_right", -3.5, -7), ("back_left", 1, 5), ("back_right", -3.5, 5)):
        m.bone("leg_" + name, (x + 1.2, 12, z + 1.2), "body")
        m.cube("leg_" + name, (x, 0, z), (2, 12, 2), leg)
    m.bone("rider", (0, 18, 1), "body")
    m.cube("rider", (-3, 18, -1), (6, 10, 4), cloak)
    m.cube("rider", (-4, 10, 0), (8, 9, 6), leg)
    m.bone("rider_head", (0, 28, 1), "rider")
    m.cube("rider_head", (-2.5, 28, -1.5), (5, 5, 5), hood)
    for side in (-1, 1):
        m.cube("rider_head", (side * 3 - 0.5, 32, 0), (1, 6, 1), bone)
        m.cube("rider_head", (side * 4.5 - 1, 35, 0), (2, 1, 1), bone)
        m.cube("rider_head", (side * 5.5 - 0.5, 35, 0), (1, 4, 1), bone)
    m.bone("lance", (-4, 25, 1), "rider", (12, 0, 0))
    m.cube("lance", (-5, 23, -4), (2, 2, 6), cloak)
    m.cube("lance", (-4.5, 23.5, -24), (1, 1, 30), bone)
    m.save()


def great_bell():
    m = Model("great_bell", 128, 96)

    def bronze(face, x, y, w, h, rng):
        c = lerp((150, 132, 78), (62, 70, 52), y / max(1, h - 1) * 0.5 + rng.random() * 0.4)
        if rng.random() < 0.2:
            c = (84, 128, 104)
        crack = face not in ("up", "down") and (x * 5 + y * 7 + w) % 19 == 0
        return {"base": (164, 255, 176) if crack else c, **({"glow": (120, 240, 150)} if crack else {})}

    def lip(face, x, y, w, h, rng):
        rune_ = face not in ("up", "down") and y == 1 and x % 3 != 0
        return {"base": (190, 255, 196) if rune_ else shade(bronze(face, x, y, w, h, rng)["base"], 0.85), **({"glow": (130, 250, 160)} if rune_ else {})}

    m.bone("bell", (0, 24, 0))
    m.cube("bell", (-1.5, 21, -1.5), (3, 4, 3), bronze)
    m.cube("bell", (-4, 18, -4), (8, 3, 8), bronze)
    m.cube("bell", (-5, 9, -5), (10, 9, 10), bronze)
    m.cube("bell", (-6, 4, -6), (12, 5, 12), bronze)
    m.cube("bell", (-7.5, 1, -7.5), (15, 3, 15), lip)
    m.bone("clapper", (0, 18, 0), "bell")
    m.cube("clapper", (-0.5, 1, -0.5), (1, 12, 1), bronze)
    m.cube("clapper", (-1.5, -2, -1.5), (3, 3, 3), lip)
    m.save()


def hourglass():
    m = Model("hourglass", 64, 64)

    def gold(face, x, y, w, h, rng):
        return {"base": lerp((255, 224, 130), (140, 92, 34), y / max(1, h - 1) * 0.5 + rng.random() * 0.4), "glow": (70, 46, 14)}

    def glass(face, x, y, w, h, rng):
        edge = x in (0, w - 1) or y in (0, h - 1)
        return {"base": (222, 240, 255, 150 if edge else 46)}

    def sand(face, x, y, w, h, rng):
        c = lerp((255, 232, 160), (214, 160, 70), rng.random())
        return {"base": c, "glow": shade(c, 0.7)}

    m.bone("frame", (0, 8, 0))
    m.cube("frame", (-4, 15, -4), (8, 2, 8), gold)
    m.cube("frame", (-4, -1, -4), (8, 2, 8), gold)
    for x in (-3.5, 2.5):
        for z in (-3.5, 2.5):
            m.cube("frame", (x, 1, z), (1, 14, 1), gold)
    m.bone("sand", (0, 8, 0), "frame")
    m.cube("sand", (-2, 1, -2), (4, 3, 4), sand)
    m.cube("sand", (-1.5, 10.5, -1.5), (3, 2, 3), sand)
    m.cube("sand", (-0.25, 3, -0.25), (1, 8, 1), sand, inflate=-0.25)
    m.cube("frame", (-2.5, 1, -2.5), (5, 5, 5), glass)
    m.cube("frame", (-2.5, 10, -2.5), (5, 5, 5), glass)
    m.cube("frame", (-1, 6, -1), (2, 4, 2), glass)
    m.save()


def training_dummy():
    """Straw and sacking on a post, with a target painted on by someone in a hurry."""
    m = Model("training_dummy", 128, 64)

    def wood(face, x, y, w, h, rng):
        c = lerp((150, 108, 62), (104, 70, 38), rng.random() * 0.5 + (0.4 if x % 3 == 0 else 0))
        return {"base": c}

    def straw(face, x, y, w, h, rng):
        c = lerp((226, 190, 92), (164, 122, 44), rng.random() * 0.6 + (0.35 if (x + rng.randrange(2)) % 3 == 0 else 0))
        if y in (3, h - 3) and face not in ("up", "down"):
            c = lerp((120, 84, 52), (90, 60, 36), rng.random())  # rope
        if face == "front":
            d = math.hypot(x + 0.5 - w / 2, y + 0.5 - h / 2)
            if d < 1.3 or 2.4 < d < 3.7:
                c = shade((196, 48, 44), 0.85 + rng.random() * 0.25)
            elif d < 2.4:
                c = shade((236, 226, 204), 0.88 + rng.random() * 0.12)
        return {"base": c}

    def sleeve(face, x, y, w, h, rng):
        end = face in ("left", "right") or x in (0, w - 1)
        return straw("back", x, 1, w, 9, rng) if end else sack(face, x, y, w, h, rng)

    def sack(face, x, y, w, h, rng):
        c = lerp((204, 176, 130), (164, 134, 92), rng.random() * 0.55 + 0.25 * ((x + y) % 2))
        if face == "front" and w == 8:
            eyes = (x, y) in ((1, 2), (3, 2), (2, 3), (1, 4), (3, 4), (5, 2), (6, 2), (5, 3), (6, 3))  # one cross, one button
            mouth = y == 6 and 1 <= x <= 6 or y == 7 and x in (2, 5)
            if eyes or mouth:
                c = (58, 42, 36)
        return {"base": c}

    m.bone("post", (0, 0, 0))
    m.cube("post", (-6, 0, -1.5), (12, 2, 3), wood)
    m.cube("post", (-1.5, 0, -6), (3, 2, 12), wood, inflate=-0.05)
    m.bone("body", (0, 2, 0))
    m.cube("body", (-1.5, 1, -1.5), (3, 11, 3), wood)
    m.cube("body", (-4.5, 10, -3), (9, 12, 6), straw)
    m.bone("head", (0, 22, 0), "body")
    m.cube("head", (-4, 22, -4), (8, 8, 8), sack)
    m.cube("head", (-1.5, 29.5, -1.5), (3, 2, 3), lambda *a: straw("back", a[1], 1, a[3], 9, a[5]))
    m.cube("head", (-3.5, 21.4, -3.5), (7, 1, 7), wood)
    for side, name in ((1, "arm_left"), (-1, "arm_right")):
        m.bone(name, (4.5 * side, 19, 0), "body")
        m.cube(name, (4.5 if side > 0 else -11.5, 17.5, -1.5), (7, 3, 3), sleeve)
        m.cube(name, (11.5 if side > 0 else -13.5, 18.2, -0.8), (2, 1.6, 1.6), wood)
    m.save()

    # What it looks like in the bag.
    icon = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(icon)
    dark, straws, light, cloth, red = (92, 62, 34, 255), (190, 148, 60, 255), (226, 190, 92, 255), (204, 176, 130, 255), (196, 48, 44, 255)
    d.rectangle((7, 11, 8, 14), fill=dark)
    d.rectangle((4, 15, 11, 15), fill=dark)
    d.rectangle((1, 7, 14, 8), fill=cloth)
    d.point([(0, 7), (15, 7), (0, 8), (15, 8)], fill=dark)
    d.rectangle((5, 6, 10, 12), fill=straws)
    d.line((6, 6, 6, 12), fill=light)
    d.line((9, 6, 9, 12), fill=light)
    d.rectangle((6, 8, 9, 11), fill=red)
    d.rectangle((7, 9, 8, 10), fill=(236, 226, 204, 255))
    d.rectangle((5, 1, 10, 5), fill=cloth)
    d.point([(6, 3), (9, 3)], fill=(58, 42, 36, 255))
    d.line((6, 5, 9, 5), fill=(140, 108, 72, 255))
    d.point([(7, 0), (8, 0)], fill=light)
    icon.save(out("textures/item", "training_dummy.png"))
    item_model("training_dummy")


def colossus():
    """From the waist up. The rest is smoke."""
    m = Model("colossus", 128, 128)

    def rock(face, x, y, w, h, rng):
        c = lerp((118, 86, 70), (44, 30, 30), 0.25 + rng.random() * 0.45 + 0.2 * (y / max(1, h - 1)))
        crack = (x * 3 + y * 5 + (x // 3) * 7) % 17 == 0
        return {"base": (255, 196, 96, 255) if crack else (*c, 255), **({"glow": (255, 140, 44)} if crack else {})}

    def fade(face, x, y, w, h, rng):
        if face == "down" or face != "up" and rng.random() < (y / h - 0.35) * 1.4:
            return {}
        return rock(face, x, y, w, h, rng)

    def mask(face, x, y, w, h, rng):
        if face != "front":
            return rock(face, x, y, w, h, rng)
        eye = y in (3, 4) and x in (1, 2, w - 3, w - 2)
        mouth = y == h - 2 and 1 < x < w - 2
        if eye or mouth:
            return {"base": (255, 240, 190, 255), "glow": (255, 214, 130)}
        gold = lerp((236, 186, 84), (150, 92, 36), rng.random() * 0.5 + 0.3 * y / h)
        return {"base": (*shade(gold, 0.7 if y == 2 or x in (w // 2 - 1, w // 2) and 2 < y < 6 else 1), 255), "glow": (54, 34, 10)}

    m.bone("body", (0, 12, 0))
    m.cube("body", (-5, 4, -3), (10, 9, 6), fade)
    m.cube("body", (-8, 13, -4), (16, 11, 8), rock)
    m.bone("head", (0, 24, 0), "body")
    m.cube("head", (-4, 24, -4.5), (8, 9, 8), mask)
    for side in (-1, 1):
        m.cube("head", (side * 5 - 1, 29, -1), (2, 3, 2), rock)
        m.cube("head", (side * 6.5 - 1, 31, -1), (2, 6, 2), rock)
    for name, side in (("left", 1), ("right", -1)):
        x = side * 11
        m.bone("arm_" + name, (side * 9, 22, 0), "body")
        m.cube("arm_" + name, (x - 3, 18, -4), (6, 7, 8), rock)
        m.cube("arm_" + name, (x - 2, 9, -2), (4, 9, 4), rock)
        m.bone("fore_" + name, (x, 9, 0), "arm_" + name)
        m.cube("fore_" + name, (x - 2.5, 0, -2.5), (5, 9, 5), rock)
        m.cube("fore_" + name, (x - 3.5, -6, -3.5), (7, 6, 7), rock)
    m.save()


def noctharoth():
    """The Dark Before Stars. A robe of tentacles, a chest that is a mouth, a face that is mostly eyes, and wings that watch you."""
    m = Model("noctharoth", 256, 256)
    HIDE_A, HIDE_B = (84, 70, 124), (22, 16, 40)
    light = {"up": 1.35, "front": 1.05, "left": 0.85, "right": 0.85, "back": 0.75, "down": 0.55}

    def hide(face, x, y, w, h, rng, bright=1.0):
        fold = 0.5 + 0.5 * math.sin(y * 0.9 + math.sin(x * 0.7 + w) * 1.6)
        c = shade(lerp(HIDE_A, HIDE_B, min(1, 0.25 + 0.45 * fold + rng.random() * 0.35)), light[face] * bright)
        if rng.random() < 0.0045:  # there are stars in there, a long way down
            star = rng.choice([(236, 226, 255), (176, 140, 255), (120, 200, 255)])
            return {"base": star, "glow": star}
        if abs(math.sin(x * 0.55 + math.cos(y * 0.5 + h) * 1.7)) < 0.045:
            return {"base": (92, 54, 160), "glow": (70, 32, 140)}  # veins
        return {"base": c}

    def eye_at(x, y, eyes):
        """eyes: (cx, cy, rx, ry). Gold round a black slit, with a bruised lid."""
        for cx, cy, rx, ry in eyes:
            dx, dy = (x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry
            d = dx * dx + dy * dy
            if d <= 1:
                if abs(x + 0.5 - cx) < max(0.55, rx * 0.2) and abs(dy) < 0.85:
                    return {"base": (6, 2, 10)}
                hot = (255, 248, 214) if d < 0.35 else (255, 196, 74) if d < 0.75 else (214, 74, 60)
                return {"base": hot, "glow": hot}
            if d <= 2.1:
                return {"base": (30, 12, 34)}
        return None

    def seeing(eyes, faces=("front",), bright=1.0):
        return lambda face, x, y, w, h, rng: (eye_at(x, y, eyes) if face in faces else None) or hide(face, x, y, w, h, rng, bright)

    def gullet(face, x, y, w, h, rng):
        """The inside of the mouth, which goes back further than the body does."""
        if face != "front":
            return hide(face, x, y, w, h, rng)
        dx, dy = (x + 0.5 - w / 2) / (w / 2), (y + 0.5 - h / 2) / (h / 2)
        r = math.hypot(dx, dy)
        swirl = 0.5 + 0.5 * math.sin(math.atan2(dy, dx) * 3 + r * 9)
        if r < 0.28:
            return {"base": (4, 0, 8)}
        if rng.random() < 0.05:
            return {"base": (255, 250, 255), "glow": (255, 250, 255)}
        c = lerp((150, 50, 255), (34, 6, 84), min(1, r * 0.8 + 0.4 * (1 - swirl)))
        return {"base": c, "glow": c}

    def bone_(face, x, y, w, h, rng):
        c = lerp((206, 190, 200), (112, 88, 124), 0.55 * y / max(1, h - 1) + 0.35 * rng.random())
        return {"base": shade(c, light[face])}

    def jaw(inner):
        def paint(face, x, y, w, h, rng):
            if face == "front":
                edge = x if inner == "low" else w - 1 - x
                if edge == 0:
                    return {"base": (120, 40, 200), "glow": (120, 40, 200)}
                if edge < 3 and y % 4 in (0, 1, 2):
                    return hide(face, x, y, w, h, rng, 1.3)
            return hide(face, x, y, w, h, rng, 1.15)
        return paint

    m.bone("body", (0, 16, 0))
    m.cube("body", (-7, 14, -5), (14, 14, 10), hide)
    m.bone("chest", (0, 28, 0), "body")
    m.cube("chest", (-10, 26, -6), (20, 18, 12), gullet)
    m.cube("chest", (-13, 40, -7), (26, 8, 14), seeing([(4, 4, 1.8, 1.8), (22, 4, 1.8, 1.8), (9, 6, 1.2, 1.2), (17, 5.5, 1.2, 1.2)]))
    # The chest opens down the middle.
    teeth = None
    for name, side in (("left", 1), ("right", -1)):
        m.bone("jaw_" + name, (side * 10, 34, -5), "chest")
        m.cube("jaw_" + name, (0 if side > 0 else -10, 19, -10), (10, 22, 5), jaw("low" if side > 0 else "high"))
        for i in range(6):
            uv = m.cube("jaw_" + name, (-3 if side > 0 else 0, 20.5 + i * 3.4, -9.4), (3, 1, 2), bone_, same_uv=teeth)
            teeth = teeth or uv
    # Neck and skull. The skull goes on for too long.
    m.bone("neck", (0, 47, -1), "chest")
    m.cube("neck", (-4, 45, -5), (8, 8, 8), hide)
    m.bone("head", (0, 52, -3), "neck")
    m.cube("head", (-7, 50, -11), (14, 13, 13), seeing([(7, 5.5, 2.9, 4.2), (1.6, 3.6, 1.1, 1.5), (12.4, 3.6, 1.1, 1.5), (2.0, 9.4, 1.2, 1.0), (12.0, 9.4, 1.2, 1.0)]))
    m.bone("skull", (0, 60, -4), "head", (-28, 0, 0))
    m.cube("skull", (-6, 58, -8), (12, 9, 16), seeing([(4, 5, 1.2, 1.2), (12, 4, 1.4, 1.4), (8.4, 6.4, 0.9, 0.9)], ("left", "right")))
    m.cube("skull", (-4.5, 60, 7), (9, 7, 10), hide)
    # Everything where a mouth should be.
    beard = {}
    for i, (x, z, long) in enumerate([(-5.5, -9, 4), (-3.2, -10, 5), (-1, -10.5, 6), (1.2, -10.5, 6), (3.4, -10, 5), (5.6, -9, 4), (-2, -7, 5), (2.2, -7, 5)]):
        parent, y = "head", 51
        for j in range(long):
            thick = [3, 3, 2, 2, 2, 1][j + (6 - long if j == long - 1 else 0)]
            bone = f"beard{i}_{j}"
            m.bone(bone, (x, y, z), parent)
            beard[thick] = m.cube(bone, (x - thick / 2, y - 5, z - thick / 2), (thick, 5, thick), hide, same_uv=beard.get(thick))
            parent, y = bone, y - 5
    # A crown that used to be a ring.
    m.bone("crown", (0, 60, 4), "head")
    spike = {}
    for i in range(11):
        if i in (3, 8):
            continue  # broken off
        a = math.radians(-125 + i * 25)
        bone = f"spike{i}"
        x, y = math.sin(a) * 15, 60 + math.cos(a) * 15
        m.bone(bone, (x, y, 5), "crown", (0, 0, math.degrees(a)))
        long = 13 if i % 2 == 1 else 8
        spike["ring"] = m.cube(bone, (x - 3.5, y - 1.5, 4), (7, 3, 2), bone_, same_uv=spike.get("ring"))
        spike[long] = m.cube(bone, (x - 1, y + 1, 4), (2, long, 2), bone_, same_uv=spike.get(long))
    # Two arms that reach, and two that pray.
    share = {}

    def part(key, bone, origin, size, paint):
        share[key] = m.cube(bone, origin, size, paint, same_uv=share.get(key))

    for name, side in (("left", 1), ("right", -1)):
        x = side * 15
        m.bone("arm_" + name, (side * 13, 44, 0), "chest")
        part("shoulder", "arm_" + name, (x - 4, 39, -4), (8, 9, 8), seeing([(4, 4.5, 2.2, 2.2)], ("front", "left", "right")))
        part("upper", "arm_" + name, (x - 2.5, 24, -2.5), (5, 16, 5), hide)
        m.bone("fore_" + name, (x, 25, 0), "arm_" + name)
        part("fore", "fore_" + name, (x - 2, 6, -2), (4, 20, 4), hide)
        part("palm", "fore_" + name, (x - 3.5, 2, -2.5), (7, 5, 5), seeing([(3.5, 2.5, 1.7, 1.7)], ("front", "back")))
        for f in range(4):
            fx = x + (f - 1.5) * 2
            m.bone(f"finger_{name}{f}", (fx, 3, 0), "fore_" + name)
            part("finger", f"finger_{name}{f}", (fx - 0.5, -5, -0.5), (1, 8, 1), bone_)
        m.bone("pray_" + name, (side * 9, 33, -4), "chest")
        px = side * 10
        part("thin", "pray_" + name, (px - 1.5, 20, -5.5), (3, 14, 3), hide)
        m.bone("prayer_" + name, (px, 21, -4), "pray_" + name)
        part("thin_fore", "prayer_" + name, (px - 1, 6, -5), (2, 15, 2), hide)
        for f in range(3):
            m.bone(f"claw_{name}{f}", (px + (f - 1) * 1.2, 6, -4), "prayer_" + name)
            part("claw", f"claw_{name}{f}", (px + (f - 1) * 1.2 - 0.5, 0, -4.5), (1, 6, 1), bone_)

    # Wings: a strut, a second strut, and torn skin with eyes in it.
    def skin(eyes):
        def paint(face, x, y, w, h, rng):
            if face not in ("front", "back"):
                return {}
            rag = h * (0.62 + 0.3 * abs(math.sin(x * 0.42 + 0.6)) + 0.08 * math.sin(x * 1.9))
            if y > rag or (y > 4 and math.sin(x * 0.8) * math.cos(y * 0.6 + x * 0.2) > 0.9):
                return {}
            seen = eye_at(x, y, eyes)
            if seen:
                return seen
            rib = abs((x + y * 0.12) % 9 - 1) < 0.8
            if rib:
                return {"base": (112, 90, 158)}
            t = y / h
            if rng.random() < 0.012:
                return {"base": (220, 210, 255), "glow": (220, 210, 255)}
            return {"base": (*shade(lerp((66, 40, 118), (24, 14, 52), t + 0.2 * rng.random()), 1), 236)}
        return paint

    for name, side in (("left", 1), ("right", -1)):
        m.bone("wing_" + name, (side * 8, 44, 6), "chest")
        far = 8 if side > 0 else -38
        part("strut", "wing_" + name, (far, 43, 5), (30, 3, 3), hide)
        part("skin", "wing_" + name, (far, 11, 6), (30, 33, 1), skin([(8, 9, 2.4, 3), (19, 14, 3, 3.6), (25, 6, 1.6, 2), (12, 19, 1.5, 2)]))
        m.bone("tip_" + name, (side * 38, 44, 6), "wing_" + name)
        far = 38 if side > 0 else -66
        part("strut2", "tip_" + name, (far, 43.5, 5.5), (28, 2, 2), hide)
        part("skin2", "tip_" + name, (far, 15, 6), (28, 30, 1), skin([(7, 8, 2, 2.6), (16, 11, 2.6, 3.2), (22, 6, 1.4, 1.8)]))

    # From the waist down it is this, all the way to the floor and along it.
    limb = {}
    for i in range(12):
        a = i * math.tau / 12 + 0.26
        inner = i % 2
        r = 4.5 if inner else 6.5
        x, z = math.sin(a) * r, math.cos(a) * r * 0.8
        parent, y = "body", 17
        for j, (thick, long) in enumerate([(6, 7), (5, 7), (4, 7), (3, 7), (2, 7), (1, 6)]):
            bone = f"limb{i}_{j}"
            m.bone(bone, (x, y, z), parent, (0, math.degrees(a), 0) if j == 0 else (0, 0, 0))

            def sucker(face, px, py, w, h, rng, thick=thick):
                if face == "back" and thick > 1 and py % 3 == 1 and abs(px + 0.5 - w / 2) < w / 4:
                    return {"base": (150, 96, 170), "glow": (46, 20, 70)}
                return hide(face, px, py, w, h, rng)

            limb[j] = m.cube(bone, (x - thick / 2, y - long, z - thick / 2), (thick, long, thick), sucker, same_uv=limb.get(j))
            parent, y = bone, y - long
    m.save()

    # One of them on its own, for when they come up through the floor.
    m = Model("deep_limb", 128, 64)
    parent, y = None, 0
    for j, thick in enumerate([9, 8, 7, 6, 5, 4, 3, 2]):
        m.bone(f"seg{j}", (0, y, 0), parent)

        def ring(face, px, py, w, h, rng, thick=thick):
            if face == "front" and thick > 2 and py % 3 == 1 and abs(px + 0.5 - w / 2) < w / 4:
                return {"base": (176, 112, 200), "glow": (80, 30, 120)}
            return hide(face, px, py, w, h, rng, 1.15)

        m.cube(f"seg{j}", (-thick / 2, y, -thick / 2), (thick, 8, thick), ring)
        parent, y = f"seg{j}", y + 8
    m.save()


def arch_duke():
    """The Arch Duke of Hell. Tall, thin, armoured and very well dressed, with a furnace where a heart would go."""
    m = Model("arch_duke", 256, 256)
    light = {"up": 1.3, "front": 1.05, "left": 0.86, "right": 0.86, "back": 0.78, "down": 0.55}
    IRON_A, IRON_B, GOLD, EMBER, HOT = (92, 84, 92), (30, 24, 32), (196, 142, 62), (255, 92, 26), (255, 206, 110)

    def iron(face, x, y, w, h, rng, cracks=0.05):
        c = lerp(IRON_A, IRON_B, min(1, 0.2 + 0.6 * y / max(1, h - 1) + 0.3 * rng.random()))
        if side(face) and y in (0, h - 1) and h > 5:
            return {"base": shade(lerp(GOLD, (96, 58, 26), rng.random() * 0.6), light[face])}
        if abs(math.sin(x * 0.8 + math.sin(y * 0.55 + w) * 2.1)) < cracks:
            hot = lerp(EMBER, (120, 22, 10), rng.random() * 0.7)
            return {"base": hot, "glow": hot}
        return {"base": shade(c, light[face])}

    def side(face):
        return face not in ("up", "down")

    def skin(face, x, y, w, h, rng):
        c = lerp((120, 34, 30), (50, 12, 16), min(1, 0.3 + 0.45 * y / max(1, h - 1) + 0.35 * rng.random()))
        return {"base": shade(c, light[face])}

    def bone_(face, x, y, w, h, rng):
        c = lerp((232, 214, 184), (128, 96, 74), 0.65 * y / max(1, h - 1) + 0.3 * rng.random())
        return {"base": shade(c, light[face])}

    def horn(face, x, y, w, h, rng):
        ring = 0.7 if y % 3 == 0 and side(face) else 1
        c = lerp((66, 48, 46), (20, 12, 16), rng.random() * 0.6)
        return {"base": shade(c, light[face] * ring)}

    def tip(face, x, y, w, h, rng):
        t = y / max(1, h - 1)
        c = lerp((255, 190, 90), (110, 26, 16), t) if side(face) else (255, 190, 90)
        return {"base": c, "glow": shade(c, 1 - t * 0.8)}

    def cloth(ragged, gold=True):
        def paint(face, x, y, w, h, rng):
            if not side(face):
                return {"base": (36, 8, 14)}
            if ragged and y > h * (0.6 + 0.34 * abs(math.sin(x * 1.1 + w))):
                return {}
            fold = 0.5 + 0.5 * math.sin(x * 1.5 + 0.6 * math.sin(y * 0.3))
            c = lerp((108, 14, 26), (38, 6, 16), min(1, 0.35 + 0.5 * fold + 0.2 * rng.random()))
            if gold and (x in (0, w - 1) and face in ("front", "back")):
                c = lerp(GOLD, (110, 64, 28), rng.random() * 0.5)
            if ragged and y > h * (0.52 + 0.34 * abs(math.sin(x * 1.1 + w))):
                return {"base": EMBER, "glow": shade(EMBER, 0.8)}  # still burning, along the hem
            return {"base": shade(c, light[face])}
        return paint

    def breast(face, x, y, w, h, rng):
        """An open ribcage with a fire in it, and plate round the rest."""
        if face != "front":
            return iron(face, x, y, w, h, rng)
        cx, cy = (x + 0.5 - w / 2) / 4.6, (y + 0.5 - 6.5) / 5.6
        if cx * cx + cy * cy < 1:
            if y % 3 == 1 and abs(x + 0.5 - w / 2) > 0.8:
                return {"base": lerp((224, 200, 168), (140, 104, 80), rng.random())}
            d = math.hypot(cx, cy)
            c = lerp(HOT, (190, 30, 10), min(1, d * 1.1 + 0.2 * rng.random()))
            return {"base": c, "glow": c}
        return iron(face, x, y, w, h, rng)

    def mask(face, x, y, w, h, rng):
        if face != "front":
            return skin(face, x, y, w, h, rng)
        # Bone, three eyes, and a mouth that goes further round than it should.
        for ex, ey, rx, ry in ((2.2, 4.2, 1.3, 0.9), (w - 2.2, 4.2, 1.3, 0.9), (w / 2, 1.7, 0.8, 1.1)):
            d = ((x + 0.5 - ex) / rx) ** 2 + ((y + 0.5 - ey) / ry) ** 2
            if d <= 1:
                return {"base": HOT, "glow": HOT}
            if d <= 2.4:
                return {"base": (36, 10, 12)}
        if y in (h - 2, h - 3) and 0 < x < w - 1:
            return {"base": (28, 6, 8)} if (x + y) % 2 else {"base": (240, 226, 200)}
        return bone_(face, x, y, w, h, rng)

    def blade(face, x, y, w, h, rng):
        if face in ("front", "back"):
            bite = 1 if math.sin(y * 1.7) > 0.55 else 0
            if x < bite or x >= w - (1 if math.sin(y * 1.3 + 2) > 0.6 else 0):
                return {}
            if h - y <= abs(x + 0.5 - w / 2) * 1.6:
                return {}
            if abs(x + 0.5 - w / 2) < 1:
                hot = lerp(HOT, EMBER, abs(math.sin(y * 0.6)))
                return {"base": hot, "glow": hot}
            return {"base": lerp((74, 68, 78), (28, 24, 32), rng.random() * 0.8)}
        return {"base": (150, 140, 150)}

    m.bone("hips", (0, 20, 0))
    m.cube("hips", (-4.5, 18, -3), (9, 5, 6), iron)
    m.cube("hips", (-1.5, 17.5, -4), (3, 4, 1), tip)
    m.bone("body", (0, 22, 0), "hips")
    m.cube("body", (-4, 22, -2.5), (8, 7, 5), skin)
    for i in range(3):
        m.cube("body", (-4.5, 22.8 + i * 2, -3), (9, 1, 6), iron)
    m.bone("chest", (0, 28, 0), "body")
    m.cube("chest", (-7, 28, -4), (14, 13, 8), breast)
    m.cube("chest", (-5, 41, -3), (10, 2, 6), iron)
    # A collar that says he has never had to look behind him.
    for name, s in (("left", 1), ("right", -1)):
        m.bone("collar_" + name, (s * 4, 42, 2), "chest", (14, 0, s * 22))
        m.cube("collar_" + name, (s * 4 - 2.5, 42, 2), (5, 8, 1), cloth(False))
    m.bone("collar_back", (0, 42, 3), "chest", (16, 0, 0))
    m.cube("collar_back", (-4, 42, 3), (8, 9, 1), cloth(False))

    m.bone("head", (0, 43, 0), "chest")
    m.cube("head", (-4, 43, -4.5), (8, 9, 8), mask)
    m.bone("jaw", (0, 45, -3), "head")
    m.cube("jaw", (-2.5, 41, -4.8), (5, 3, 4), bone_)
    uv = {}
    for name, s in (("left", 1), ("right", -1)):
        # Out, back, and a very long way up.
        parent = "head"
        x, y, z = s * 3.5, 50, -1
        for j, (thick, long, turn) in enumerate([(3, 6, (-12, 0, s * 62)), (3, 7, (-10, 0, s * -34)), (2, 7, (-8, 0, s * -30)), (1, 7, (10, 0, s * -18))]):
            bone = f"horn_{name}{j}"
            m.bone(bone, (x, y, z), parent, turn)
            uv[j] = m.cube(bone, (x - thick / 2, y - 0.5, z - thick / 2), (thick, long, thick), tip if j == 3 else horn, same_uv=uv.get(j))
            parent, y = bone, y + long - 1
    # And a crown, because of course.
    m.bone("crown", (0, 52, 0), "head")
    for i in range(8):
        a = i * math.tau / 8
        bone = f"point{i}"
        m.bone(bone, (math.sin(a) * 4.4, 51.5, math.cos(a) * 4.4 - 0.5), "crown", (0, math.degrees(a), 0))
        long = 5 if i % 2 == 0 else 3
        uv[f"p{long}"] = m.cube(bone, (math.sin(a) * 4.4 - 1, 51, math.cos(a) * 4.4 - 1), (2, long, 1), lambda face, x, y, w, h, rng: {"base": shade(lerp((255, 206, 110), (150, 90, 34), y / h + 0.2 * rng.random()), light[face])}, same_uv=uv.get(f"p{long}"))

    for name, s in (("right", -1), ("left", 1)):
        m.bone("arm_" + name, (s * 8.5, 39, 0), "chest")
        x = s * 9.5
        uv["shoulder"] = m.cube("arm_" + name, (x - 4, 36.5, -4), (8, 6, 8), iron, same_uv=uv.get("shoulder"))
        uv["spike"] = m.cube("arm_" + name, (x + s * 2 - 1, 42, -1), (2, 6, 2), tip, same_uv=uv.get("spike"))
        uv["spike2"] = m.cube("arm_" + name, (x - s * 1 - 1, 42, -1), (2, 4, 2), tip, same_uv=uv.get("spike2"))
        uv["upper"] = m.cube("arm_" + name, (x - 2, 27, -2), (4, 11, 4), skin, same_uv=uv.get("upper"))
        m.bone("fore_" + name, (x, 28, 0), "arm_" + name)
        uv["fore"] = m.cube("fore_" + name, (x - 2.5, 17, -2.5), (5, 11, 5), iron, same_uv=uv.get("fore"))
        uv["hand"] = m.cube("fore_" + name, (x - 2, 13.5, -2), (4, 4, 4), skin, same_uv=uv.get("hand"))
        for f in range(3):
            uv["claw"] = m.cube("fore_" + name, (x - 2 + f * 1.5, 11, -2), (1, 3, 1), bone_, same_uv=uv.get("claw"))
        m.bone("leg_" + name, (s * 3, 20, 0), "hips")
        uv["thigh"] = m.cube("leg_" + name, (s * 3 - 2.5, 10, -2.5), (5, 11, 5), iron, same_uv=uv.get("thigh"))
        m.bone("shin_" + name, (s * 3, 10.5, 0), "leg_" + name)
        uv["shin"] = m.cube("shin_" + name, (s * 3 - 2, 1, -2), (4, 10, 4), iron, same_uv=uv.get("shin"))
        uv["knee"] = m.cube("shin_" + name, (s * 3 - 1.5, 9, -4), (3, 4, 2), bone_, same_uv=uv.get("knee"))
        uv["foot"] = m.cube("shin_" + name, (s * 3 - 2.5, 0, -5), (5, 2, 7), iron, same_uv=uv.get("foot"))

    # The sword, which goes on in the same direction as the arm.
    m.bone("sword", (-9.5, 15, 0), "fore_right")
    m.cube("sword", (-10.5, 14, -1), (2, 7, 2), lambda face, x, y, w, h, rng: {"base": (64, 28, 24) if y % 2 else (34, 14, 14)})
    m.cube("sword", (-15.5, 12, -1.5), (12, 2, 3), iron)
    m.cube("sword", (-10.5, 20.5, -1), (2, 2, 2), tip)
    m.cube("sword", (-13, -26, -0.5), (7, 38, 1), lambda face, x, y, w, h, rng: blade(face, x, y, w, h, rng))

    # The same again by itself, for when he has thrown it.
    loose = Model("duke_sword", 64, 64)
    loose.bone("sword", (0, 0, 0))
    loose.cube("sword", (-1, 0, -1), (2, 7, 2), lambda face, x, y, w, h, rng: {"base": (64, 28, 24) if y % 2 else (34, 14, 14)})
    loose.cube("sword", (-6, -2, -1.5), (12, 2, 3), iron)
    loose.cube("sword", (-3.5, -40, -0.5), (7, 38, 1), lambda face, x, y, w, h, rng: blade(face, x, y, w, h, rng))
    loose.save()

    # A chain wound round the other wrist, with more of it than there should be.
    parent = "fore_left"
    y = 14
    for j in range(6):
        bone = f"link{j}"
        m.bone(bone, (9.5, y, 0), parent)
        flat = j % 2
        size = (1, 4, 3) if flat else (3, 4, 1)
        uv[f"link{flat}"] = m.cube(bone, (9.5 - size[0] / 2, y - 3.5, -size[2] / 2), size, lambda face, x, y, w, h, rng: {} if max(w, 3) == w and side(face) and 0 < x < w - 1 and 0 < y < h - 1 else {"base": shade(lerp((120, 110, 112), (52, 44, 50), rng.random()), light[face])}, same_uv=uv.get(f"link{flat}"))
        parent, y = bone, y - 3

    # A coat to below the knee, in four pieces that swing by themselves, and a cape.
    for name, x, z, w, d, turn in (("front", 0, -3.2, 5, 1, 0), ("back", 0, 2.6, 9, 1, 0), ("left", 4.4, 0, 1, 6, 0), ("right", -4.4, 0, 1, 6, 0)):
        m.bone("coat_" + name, (x, 20, z), "hips")
        m.cube("coat_" + name, (x - w / 2, 11, z - d / 2), (w, 9, d), cloth(False))
        m.bone("hem_" + name, (x, 11, z), "coat_" + name)
        m.cube("hem_" + name, (x - w / 2, 2, z - d / 2), (w, 9, d), cloth(True))
    parent, y = "chest", 41
    for j in range(4):
        bone = f"cape{j}"
        wide = 16 + j * 2
        m.bone(bone, (0, y, 4.5), parent)
        m.cube(bone, (-wide / 2, y - 10, 4.5), (wide, 10, 1), cloth(j == 3))
        parent, y = bone, y - 10
    m.save()


def michael():
    """The Archangel Michael Demiurgos. A soldier, not an ornament: plain silver that has been looked after, and six wings."""
    m = Model("michael", 256, 256)
    light = {"up": 1.12, "front": 1.04, "left": 0.9, "right": 0.9, "back": 0.86, "down": 0.66}
    STEEL_A, STEEL_B, GOLD, EYE = (232, 238, 246), (138, 150, 172), (236, 186, 84), (255, 232, 150)
    SKIN, HAIR, BLUE_A, BLUE_B = (150, 98, 66), (38, 27, 24), (70, 104, 168), (34, 52, 104)

    def side(face):
        return face not in ("up", "down")

    def plate(face, x, y, w, h, rng):
        """Rolled edges, one line down the middle, and a few marks that were never quite polished out."""
        c = lerp(STEEL_A, STEEL_B, min(1, 0.1 + 0.55 * y / max(1, h - 1) + 0.12 * rng.random()))
        if side(face) and h > 4 and y in (0, h - 1):
            c = lerp(GOLD, (158, 108, 40), 0.5 * rng.random())
        elif face == "front" and w > 5 and abs(x + 0.5 - w / 2) < 0.6:
            c = lerp(STEEL_B, (104, 114, 136), 0.5)
        elif rng.random() < 0.03:
            c = (116, 126, 146)
        return {"base": shade(c, light[face])}

    def breast(face, x, y, w, h, rng):
        if face == "front":
            # A sun, low on the chest, with the lines going up from it.
            dx, dy = x + 0.5 - w / 2, y + 0.5 - 6
            d = math.hypot(dx, dy)
            if d < 1.6:
                return {"base": (255, 240, 190), "glow": (255, 220, 140)}
            if d < 5 and math.cos(8 * math.atan2(dy, dx)) > 0.55:
                return {"base": shade(GOLD, 1.05)}
            if y > 8 and abs(dx) < 4.5 and (y - 9) % 2 == 0:
                return {"base": shade(STEEL_B, 0.82)}
        return plate(face, x, y, w, h, rng)

    def skin(face, x, y, w, h, rng):
        return {"base": shade(lerp(SKIN, (116, 72, 48), 0.3 * y / max(1, h - 1) + 0.25 * rng.random()), light[face])}

    def face_(face, x, y, w, h, rng):
        if face == "front":
            if y == 3 and x in (1, 2, 5, 6):
                return {"base": EYE, "glow": EYE}
            if y == 2 and x in (1, 2, 5, 6):
                return {"base": HAIR}
            if x in (3, 4) and y in (3, 4, 5):
                return {"base": shade(SKIN, 1.14 if y == 5 else 1.05)}
            if y == 6 and 2 <= x <= 5:
                return {"base": (104, 56, 44)}
        return skin(face, x, y, w, h, rng)

    def hair(face, x, y, w, h, rng):
        curl = 0.5 + 0.5 * math.sin(x * 2.1 + math.sin(y * 1.9) * 2)
        c = {"base": shade(lerp(HAIR, (76, 52, 42), curl * 0.6 + 0.2 * rng.random()), light[face])}
        if face == "front":
            return c if y < 2 - (1 if x in (3, 4) and rng.random() < 0.3 else 0) else {}
        if face in ("left", "right"):
            front = x if face == "left" else w - 1 - x
            return c if y < 3 or front > 3 and y < 7 else {}
        return c if face != "down" else {}

    def cloth(hem):
        def paint(face, x, y, w, h, rng):
            fold = 0.5 + 0.5 * math.sin(x * 1.4 + 0.5 * math.sin(y * 0.4))
            c = lerp(BLUE_A, BLUE_B, min(1, 0.2 + 0.55 * fold + 0.15 * rng.random()))
            if hem and y >= h - 2:
                c = lerp(GOLD, (160, 112, 44), rng.random() * 0.5)
            return {"base": shade(c, light[face])}
        return paint

    def blade(face, x, y, w, h, rng):
        if face in ("front", "back"):
            if h - 1 - y < abs(x + 0.5 - w / 2) * 2.4 - 1:
                return {}
            core = abs(x + 0.5 - w / 2) < 1
            c = (255, 250, 226) if core else lerp((255, 232, 166), (244, 196, 104), rng.random() * 0.6)
            return {"base": c, "glow": c if core else shade(c, 0.7)}
        return {"base": (255, 244, 206), "glow": (255, 226, 150)}

    def feather(rows, long):
        """Overlapping rows of them, and a ragged bottom edge. Rows are counted from the bone down."""
        def paint(face, x, y, w, h, rng):
            if face not in ("front", "back"):
                return {} if face != "up" else {"base": (238, 234, 224)}
            k = x // 3
            tip = h - 1 - long * (0.5 + 0.5 * math.sin(k * 2.3 + w)) - (1.6 if x % 3 != 1 else 0)
            if y > tip:
                return {}
            row = h / rows
            into = ((y + (k % 2) * row * 0.35) % row) / row
            c = lerp((255, 253, 246), (196, 196, 212), 0.12 + 0.62 * into * into + 0.1 * rng.random())
            if x % 3 == 0:
                c = shade(c, 0.9)
            if y > tip - 3:
                c = lerp(c, GOLD, 0.55)
            return {"base": shade(c, 1 if face == "front" else 0.94)}
        return paint

    def disc(face, x, y, w, h, rng):
        """His shield: round, with the same sun on it, and a good many dents."""
        if face not in ("front", "back"):
            return {"base": shade(STEEL_B, 0.8)}
        dx, dy = x + 0.5 - w / 2, y + 0.5 - h / 2
        d = math.hypot(dx, dy)
        if d > w / 2:
            return {}
        if d > w / 2 - 1.3:
            return {"base": lerp(GOLD, (150, 104, 40), rng.random() * 0.6)}
        if face == "back":
            return {"base": lerp((112, 82, 54), (78, 54, 38), rng.random())}
        if d < 2.2:
            return {"base": (255, 244, 200), "glow": (255, 226, 150)}
        if math.cos(12 * math.atan2(dy, dx)) > 0.3 and d < w / 2 - 2.5:
            return {"base": lerp(GOLD, (184, 132, 54), rng.random() * 0.5)}
        return {"base": shade(lerp(STEEL_A, STEEL_B, 0.15 + 0.35 * rng.random() + 0.2 * y / h), 0.98)}

    m.bone("hips", (0, 21, 0))
    m.cube("hips", (-4.5, 20, -2.5), (9, 4, 5), plate)
    m.bone("body", (0, 23, 0), "hips")
    m.cube("body", (-4, 23.5, -2.5), (8, 6, 5), cloth(False))
    m.cube("body", (-4.5, 23, -3), (9, 2, 6), lambda face, x, y, w, h, rng: {"base": shade(lerp(GOLD, (150, 102, 40), 0.5 * rng.random()), light[face])})
    m.bone("chest", (0, 29, 0), "body")
    m.cube("chest", (-6, 29, -3.5), (12, 11, 7), breast)
    m.cube("chest", (-3, 39.5, -2.5), (6, 2, 5), plate)
    m.bone("head", (0, 41, 0), "chest")
    m.cube("head", (-2, 40, -2), (4, 2, 4), skin)
    m.cube("head", (-4, 41.5, -4), (8, 8, 7), face_)
    m.cube("head", (-4, 41.5, -4), (8, 8, 7), hair, inflate=0.45)
    uv = {}
    for name, s in (("right", -1), ("left", 1)):
        x = s * 8
        m.bone("arm_" + name, (s * 7, 38, 0), "chest")
        uv["shoulder"] = m.cube("arm_" + name, (x - 3, 36, -3), (6, 5, 6), plate, same_uv=uv.get("shoulder"))
        uv["upper"] = m.cube("arm_" + name, (x - 2, 29, -2), (4, 8, 4), skin, same_uv=uv.get("upper"))
        m.bone("fore_" + name, (x, 29.5, 0), "arm_" + name)
        uv["fore"] = m.cube("fore_" + name, (x - 2, 22, -2), (4, 8, 4), plate, same_uv=uv.get("fore"), inflate=0.3)
        uv["hand"] = m.cube("fore_" + name, (x - 1.5, 19, -1.5), (3, 3, 3), skin, same_uv=uv.get("hand"))
        m.bone("leg_" + name, (s * 2.5, 21, 0), "hips")
        uv["thigh"] = m.cube("leg_" + name, (s * 2.5 - 2, 10.5, -2), (4, 10, 4), cloth(False), same_uv=uv.get("thigh"))
        m.bone("shin_" + name, (s * 2.5, 11, 0), "leg_" + name)
        uv["shin"] = m.cube("shin_" + name, (s * 2.5 - 2, 1, -2), (4, 10, 4), plate, same_uv=uv.get("shin"), inflate=0.25)
        uv["knee"] = m.cube("shin_" + name, (s * 2.5 - 2, 9.5, -3), (4, 3, 2), plate, same_uv=uv.get("knee"))
        uv["foot"] = m.cube("shin_" + name, (s * 2.5 - 2, 0, -4.5), (4, 2, 7), plate, same_uv=uv.get("foot"))
    for name, x, z, w, d in (("front", 0, -3, 6, 1), ("back", 0, 2.4, 8, 1), ("left", 4.6, 0, 1, 5), ("right", -4.6, 0, 1, 5)):
        m.bone("skirt_" + name, (x, 21.5, z), "hips")
        m.cube("skirt_" + name, (x - w / 2, 11.5, z - d / 2), (w, 10, d), cloth(True))

    # The sword goes on in the same direction as the arm.
    m.bone("sword", (-8, 20.5, 0), "fore_right")
    m.cube("sword", (-8.5, 18, -0.5), (1, 7, 1), lambda face, x, y, w, h, rng: {"base": (92, 62, 42) if y % 2 else (56, 36, 26)})
    m.cube("sword", (-9, 25, -1), (2, 2, 2), lambda face, x, y, w, h, rng: {"base": shade(GOLD, light[face])})
    m.cube("sword", (-12, 16.5, -1), (8, 2, 2), lambda face, x, y, w, h, rng: {"base": shade(lerp(GOLD, (160, 110, 44), 0.5 * rng.random()), light[face])})
    m.cube("sword", (-10, -11.5, -0.5), (4, 28, 1), blade)
    m.bone("shield", (8, 21, 0), "fore_left")
    m.cube("shield", (0, 13, -3.5), (16, 16, 1), disc)

    # Three to a side, each in two halves. They fold.
    for i, (y, out, inner, outer, turn) in enumerate([(37, 2.5, (15, 13), (19, 18), 0), (34, 2.5, (13, 12), (16, 15), 0), (31, 2, (11, 11), (13, 13), 0)]):
        for name, s in (("left", 1), ("right", -1)):
            m.bone(f"wing_{name}{i}", (s * out, y, 3.5 + 0.4 * i), "chest")
            x = s * out if s > 0 else -out - inner[0]
            uv[f"in{i}"] = m.cube(f"wing_{name}{i}", (x, y - inner[1] + 2, 3.5 + 0.4 * i), (*inner, 1), feather(3, 2), same_uv=uv.get(f"in{i}"))
            far = s * (out + inner[0])
            m.bone(f"tip_{name}{i}", (far, y + 1, 3.5 + 0.4 * i), f"wing_{name}{i}")
            x = far - 1 if s > 0 else far - outer[0] + 1
            uv[f"out{i}"] = m.cube(f"tip_{name}{i}", (x, y - outer[1] + 2, 3.7 + 0.4 * i), (*outer, 1), feather(3, 6), same_uv=uv.get(f"out{i}"))
    m.save()


def damned():
    """Somebody who has been down there a very long time. Skin, sinew, and not much else."""
    m = Model("damned", 64, 64)
    light = {"up": 1.2, "front": 1.05, "left": 0.86, "right": 0.86, "back": 0.8, "down": 0.55}
    A, B, GAP = (186, 122, 92), (92, 46, 36), (34, 12, 12)

    def sinew(face, x, y, w, h, rng):
        c = lerp(A, B, min(1, 0.25 + 0.4 * abs(math.sin(y * 0.9 + x * 1.3)) + 0.4 * rng.random()))
        return {"base": shade(c, light[face])}

    def ribs(face, x, y, w, h, rng):
        if face in ("front", "back", "left", "right") and y % 2 == 1 and not (face in ("front", "back") and abs(x + 0.5 - w / 2) < 0.7):
            return {"base": GAP}
        return sinew(face, x, y, w, h, rng)

    def skull(face, x, y, w, h, rng):
        if face == "front":
            if y in (2, 3) and x in (0, 1, 3, 4):
                hot = y == 2 and x in (1, 3)
                return {"base": (255, 170, 70), "glow": (255, 130, 40)} if hot else {"base": GAP}
            if y == 4 and x == 2:
                return {"base": GAP}
            if y == h - 1:
                return {"base": (226, 204, 168) if x % 2 else GAP}
        return sinew(face, x, y, w, h, rng)

    def teeth(face, x, y, w, h, rng):
        return {"base": (226, 204, 168) if x % 2 else GAP} if face == "front" and y == 0 else sinew(face, x, y, w, h, rng)

    def claw(face, x, y, w, h, rng):
        return {"base": shade((70, 40, 34), light[face])}

    m.bone("hips", (0, 14, 0))
    m.cube("hips", (-2.5, 13, -1.5), (5, 2, 3), sinew)
    m.bone("body", (0, 15, 0), "hips")
    m.cube("body", (-1.5, 15, -1), (3, 4, 2), sinew)
    m.cube("body", (-3.5, 18, -2), (7, 7, 4), ribs)
    m.bone("head", (0, 25, -0.5), "body")
    m.cube("head", (-1, 24, -1), (2, 3, 2), sinew)
    m.cube("head", (-2.5, 27, -3.5), (5, 6, 6), skull)
    m.bone("jaw", (0, 27.5, -0.5), "head")
    m.cube("jaw", (-2, 25.5, -3.5), (4, 2, 4), teeth)
    uv = {}
    for name, s in (("right", -1), ("left", 1)):
        x = s * 4.5
        m.bone("arm_" + name, (s * 4, 24, 0), "body")
        uv["arm"] = m.cube("arm_" + name, (x - 1, 15, -1), (2, 10, 2), sinew, same_uv=uv.get("arm"))
        m.bone("fore_" + name, (x, 15.5, 0), "arm_" + name)
        uv["fore"] = m.cube("fore_" + name, (x - 1, 6, -1), (2, 10, 2), sinew, same_uv=uv.get("fore"))
        for f in range(3):
            uv["claw"] = m.cube("fore_" + name, (x - 1.5 + f, 3, -1 + 0.5 * (f % 2)), (1, 3, 1), claw, same_uv=uv.get("claw"))
        x = s * 1.7
        m.bone("leg_" + name, (x, 14, 0), "hips")
        uv["thigh"] = m.cube("leg_" + name, (x - 1, 7, -1), (2, 7, 2), sinew, same_uv=uv.get("thigh"))
        m.bone("shin_" + name, (x, 7.3, 0), "leg_" + name)
        uv["shin"] = m.cube("shin_" + name, (x - 1, 0, -1), (2, 8, 2), sinew, same_uv=uv.get("shin"))
    m.save()


def soul_totems():
    """Three faces, one on top of another, and no two totems have the same three. Somebody is in there."""
    light = {"up": 1.3, "front": 1.05, "left": 0.9, "right": 0.9, "back": 0.8, "down": 0.55}
    for kind, hot, pale in (("gluttony", (255, 138, 42), (116, 78, 54)), ("wrath", (255, 58, 42), (104, 50, 48)), ("greed", (255, 208, 64), (122, 104, 56)), ("pride", (192, 112, 255), (92, 74, 116))):
        m = Model("totem_" + kind, 128, 128)

        def stone(face, x, y, w, h, rng, kind=kind, hot=hot, pale=pale):
            c = lerp(pale, (30, 24, 28), min(1, 0.3 + 0.35 * y / max(1, h - 1) + 0.4 * rng.random()))
            if abs(math.sin(x * 0.7 + math.sin(y * 0.6 + h) * 2)) < 0.05:
                return {"base": hot, "glow": shade(hot, 0.7)}
            return {"base": shade(c, light[face])}

        def face_of(level, kind=kind, hot=hot, pale=pale, stone=stone):
            def paint(face, x, y, w, h, rng):
                if face in ("up", "down"):
                    return stone(face, x, y, w, h, rng)
                u, v = (x + 0.5) / w * 2 - 1, (y + 0.5) / h * 2 - 1
                # Eyes: wide, narrowed, coins, or closed because nobody here is worth looking at.
                for s in (-1, 1):
                    ex, ey = (u - s * 0.45) / 0.26, (v + 0.3) / 0.26
                    if kind == "wrath":
                        ey += s * ex * 0.7
                    if kind == "pride":
                        if abs(ex) < 1.1 and abs(ey - 0.3 * ex * ex) < 0.28:
                            return {"base": (16, 10, 18)}
                        continue
                    d = ex * ex + ey * ey
                    if d < 1:
                        if kind == "greed" and abs(ex) < 0.3:
                            return {"base": (70, 44, 12)}
                        return {"base": hot, "glow": hot}
                    if d < 1.7:
                        return {"base": (18, 12, 16)}
                # Mouths: one that fills half the face, teeth, a smirk, a thin line.
                if kind == "gluttony":
                    mouth = (u / 0.82) ** 2 + ((v - 0.5) / 0.44) ** 2
                    if mouth < 1:
                        edge = mouth > 0.62 and x % 2 == 0
                        return {"base": (232, 214, 184)} if edge else {"base": shade(hot, 0.5 + 0.5 * (1 - mouth)), "glow": shade(hot, 0.9 - 0.6 * mouth)}
                elif kind == "wrath":
                    if abs(v - 0.5) < 0.2 and abs(u) < 0.72:
                        return {"base": (232, 214, 184)} if (x + (1 if v > 0.5 else 0)) % 2 else {"base": hot, "glow": hot}
                elif kind == "greed":
                    if abs(v - 0.48 + 0.3 * u * u) < 0.12 and abs(u) < 0.75:
                        return {"base": (255, 226, 130), "glow": (160, 110, 30)} if x % 3 == 0 else {"base": (18, 12, 16)}
                elif abs(v - 0.5 - 0.1 * u) < 0.08 and abs(u) < 0.45:
                    return {"base": (16, 10, 18)}
                return stone(face, x, y, w, h, rng)
            return paint

        m.bone("base", (0, 0, 0))
        m.cube("base", (-9, 0, -9), (18, 3, 18), stone)
        m.bone("low", (0, 3, 0))
        m.cube("low", (-7, 3, -7), (14, 12, 14), face_of(0))
        m.bone("middle", (0, 15, 0))
        m.cube("middle", (-6, 15, -6), (12, 11, 12), face_of(1))
        m.bone("top", (0, 26, 0))
        m.cube("top", (-5, 26, -5), (10, 10, 10), face_of(2))
        bone = lambda face, x, y, w, h, rng: {"base": shade(lerp((226, 208, 178), (120, 92, 72), 0.6 * y / max(1, h - 1) + 0.3 * rng.random()), light[face])}
        metal = lambda face, x, y, w, h, rng: {"base": shade(lerp((255, 214, 110), (140, 88, 30), 0.5 * y / max(1, h - 1) + 0.4 * rng.random()), light[face])}
        if kind == "gluttony":  # hands, holding its own belly
            for s in (-1, 1):
                m.bone(f"hand{s}", (s * 7, 9, -6), "low", (0, 0, s * 18))
                m.cube(f"hand{s}", (s * 7 - 2, 4, -9), (4, 7, 2), bone)
        elif kind == "wrath":
            for s in (-1, 1):
                m.bone(f"horn{s}", (s * 4, 34, -2), "top", (-14, 0, s * 34))
                m.cube(f"horn{s}", (s * 4 - 1.5, 33, -3.5), (3, 10, 3), bone)
        elif kind == "greed":
            for s in (-1, 1):
                m.bone(f"ring{s}", (s * 6, 22, 0), "middle")
                m.cube(f"ring{s}", (s * 7.5 - 1.5, 16, -2.5), (3, 5, 5), metal)
            m.cube("top", (-6, 35, -6), (12, 2, 12), metal)  # sticking up past the head, or the two tops fight over the same pixels
        else:
            m.bone("crown", (0, 36, 0), "top")
            for i, (x, z) in enumerate([(-5, -5), (0, -5), (4, -5), (-5, 4), (0, 4), (4, 4), (-5, 0), (4, 0)]):
                m.cube("crown", (x, 36, z), (1, 5 if i % 2 else 3, 1), metal)
        m.save()


def great_eye():
    n = 128
    image = Image.new("RGBA", (n, n))
    rng = random.Random("eye")
    for y in range(n):
        for x in range(n):
            u, v = (x // 4 * 4 + 2 - n / 2) / (n / 2), (y // 4 * 4 + 2 - n / 2) / (n / 2)
            if abs(v) > 0.98 * (1 - u * u):
                continue
            r = math.hypot(u, v * 0.8)
            a = math.atan2(v, u)
            if abs(u) < 0.09 * (1 - (v / 0.75) ** 2) and abs(v) < 0.75:
                c = (6, 0, 12)
            elif r < 0.55:
                c = lerp((255, 246, 200), (255, 168, 40), min(1, r / 0.5)) if math.sin(a * 17) > -0.2 else lerp((255, 214, 120), (206, 70, 40), min(1, r / 0.5))
            elif r < 0.62:
                c = (96, 16, 40)
            else:
                c = (150, 60, 120) if math.sin(a * 9 + r * 22) > 0.86 else lerp((214, 196, 226), (92, 60, 130), min(1, (r - 0.6) * 2.6))
            image.putpixel((x, y), (*c, 255))
    image.save(out("textures/fx", "great_eye.png"))


def corona():
    """Light round something, and none in the middle of it."""
    n = 128
    image = Image.new("RGBA", (n, n))
    for y in range(n):
        for x in range(n):
            r = math.hypot(x + 0.5 - n / 2, y + 0.5 - n / 2) / (n / 2)
            a = 0 if r > 1 or r < 0.44 else (r - 0.44) / 0.06 if r < 0.5 else (1 - (r - 0.5) / 0.5) ** 2.2
            image.putpixel((x, y), (255, 255, 255, int(255 * max(0, min(1, a)))))
    image.save(out("textures/fx", "corona.png"))


def black_effigy():
    """A little idol with too many arms, carved out of something that doesn't reflect."""
    rows = ["......x..x......", ".....x.xx.x.....", "......xhhx......", ".....xhEEhx.....", "......hhhh......", "......tttt......", ".x...hthhth...x.", ".xh.hhhhhhhh.hx.",
            "..hhhhvVVvhhhh..", "...hh.vVVv.hh...", "..xh..hvvh..hx..", ".x....hhhh....x.", ".....hhhhhh.....", "....hh.hh.hh....", "...bbbbbbbbbb...", "..bbbbbbbbbbbb.."]
    ink = dict(x=(168, 150, 180), h=(44, 34, 66), E=(255, 206, 90), t=(78, 60, 112), v=(120, 50, 220), V=(214, 170, 255), b=(58, 46, 40))
    image = Image.new("RGBA", (16, 16))
    rng = random.Random("effigy")
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".":
                image.putpixel((x, y), (*(ink[c] if c in "EV" else shade(ink[c], 0.8 + 0.4 * rng.random())), 255))
    image.save(out("textures/item", "black_effigy.png"))
    item_model("black_effigy")


def sky_shards():
    """A lump of the sun, and a lump of the moon. The same rock, cracked in two different ways."""
    for name, (light, dark, vein, hot) in dict(sun_shard=((255, 176, 62), (92, 40, 22), (255, 226, 130), (255, 190, 70)),
                                               moon_shard=((226, 224, 238), (118, 116, 138), (206, 186, 255), (196, 170, 255))).items():
        m = Model(name, 128, 64)

        def rock(face, x, y, w, h, rng, light=light, dark=dark, vein=vein, hot=hot, sun=name == "sun_shard"):
            t = 0.5 + 0.5 * math.sin(x * 0.9 + w) * math.cos(y * 0.8 + h * 0.6)
            px = {"base": shade(lerp(dark, light, min(1, max(0, t * 0.75 + rng.random() * 0.35 - 0.1))), {"up": 1.1, "down": 0.7}.get(face, 0.95))}
            crack = abs(math.sin(x * 0.75 + math.sin(y * 0.9 + w) * 1.4 + h)) < 0.2 or abs(math.sin(y * 0.6 + math.cos(x * 0.8) * 1.2 + w)) < 0.13
            if crack:
                px = {"base": vein, "glow": (*hot, 240)}
            elif sun and t > 0.72:
                px["glow"] = (*hot, 120)  # still alight in between
            elif not sun and rng.random() < 0.06:
                px["base"] = shade(dark, 0.7)  # craters
            return px

        m.bone("root", (0, 8, 0))
        m.cube("root", (-6, 2, -6), (12, 12, 12), rock)
        for i, (origin, size, turn) in enumerate([((-4, 0, -7), (9, 9, 9), (24, 18, 12)), ((-8, 5, -3), (9, 8, 9), (-18, 30, 22)), ((0, 6, -4), (8, 9, 8), (14, -26, -20)), ((-3, 9, -2), (7, 7, 8), (32, 8, 40)), ((-5, 3, 1), (8, 8, 7), (-30, 20, -14))]):
            m.bone(f"lump{i}", (0, 8, 0), "root", turn)
            m.cube(f"lump{i}", origin, size, rock)
        m.save()


# ---------------------------------------------------------------- relics, held in the hand

INK = dict(gold=(236, 190, 92), dgold=(150, 104, 44), steel=(204, 212, 226), dark=(52, 46, 62), wood=(96, 64, 46), bone=(226, 216, 190), glass=(206, 230, 244), sand=(236, 196, 112),
           bronze=(140, 122, 74), verd=(86, 130, 106), clay=(176, 98, 66), void=(20, 16, 26))
RELICS = {
    # name: (glow colour, boxes of (from, to, ink or "glow", optional rotation (axis, angle)))
    "worldsplitter": ((255, 236, 150), [((7, 1, 7), (9, 8, 9), "wood"), ((6.5, 2.5, 6.5), (9.5, 3.5, 9.5), "gold"), ((6.5, 5, 6.5), (9.5, 6, 9.5), "gold"), ((6, -1, 6), (10, 1, 10), "gold"), ((7, -2, 7), (9, -1, 9), "glow"),
                       ((2.5, 8, 6.5), (13.5, 10, 9.5), "gold"), ((1.5, 9, 7), (3.5, 12, 9), "dgold"), ((12.5, 9, 7), (14.5, 12, 9), "dgold"), ((6.5, 7.5, 6), (9.5, 10.5, 10), "glow"),
                       ((6.5, 10, 7.4), (9.5, 14, 8.6), "steel"), ((6.5, 14, 7.4), (8.5, 15.5, 8.6), "steel"), ((7.6, 10.5, 7.2), (8.4, 17, 8.8), "glow")]),
    "wild_hunt": ((150, 236, 255), [((12, 9, 6), (15, 14, 10), "bone", ("z", -22.5)), ((14, 9, 5.5), (15.5, 14.5, 10.5), "dgold", ("z", -22.5)), ((9.5, 6, 6.2), (13, 10, 9.8), "bone", ("z", 22.5)), ((6.5, 4.6, 6.6), (10.5, 7.8, 9.4), "bone"),
                   ((8, 4.3, 6.3), (9.2, 8.1, 9.7), "gold"), ((3.4, 5.2, 7), (7.2, 7.6, 9), "bone", ("z", -22.5)), ((1.4, 7.4, 7.3), (4, 9, 8.7), "bone", ("z", -45)), ((0.8, 9.2, 7.4), (2.2, 10.8, 8.6), "gold", ("z", -45)),
                   ((13.6, 10, 6.6), (15.7, 13.4, 9.4), "glow", ("z", -22.5)), ((9.8, 6.8, 6), (12, 7.6, 10), "glow", ("z", 22.5))]),
    "death_knell": ((150, 255, 170), [((7.2, 12, 7.2), (8.8, 16, 8.8), "wood"), ((6.5, 11, 6.5), (9.5, 12.4, 9.5), "dgold"), ((5.5, 9.4, 5.5), (10.5, 11, 10.5), "bronze"), ((4.8, 5.4, 4.8), (11.2, 9.4, 11.2), "bronze"),
                     ((4, 3, 4), (12, 5.4, 12), "verd"), ((3.2, 1.6, 3.2), (12.8, 3, 12.8), "bronze"), ((7, 0, 7), (9, 2.4, 9), "glow"), ((4.6, 7, 6.5), (11.4, 7.7, 9.5), "glow"), ((6.5, 7, 4.6), (9.5, 7.7, 11.4), "glow")]),
    "colossus": ((255, 170, 70), [((3.5, 3, 7), (12.5, 13, 9), "clay"), ((4.5, 1.4, 7), (11.5, 3, 8.8), "clay"), ((3, 10, 6.2), (13, 11.6, 9), "gold"), ((7.2, 5.6, 5.6), (8.8, 10, 7.2), "gold"), ((4.6, 7.6, 6.7), (6.8, 9, 7.2), "glow"), ((9.2, 7.6, 6.7), (11.4, 9, 7.2), "glow"),
                  ((5.4, 3.2, 6.7), (10.6, 4.4, 7.2), "glow"), ((6.6, 11.6, 6.6), (9.4, 14.4, 8.6), "gold"), ((2, 11, 7), (3.8, 13.4, 9), "bone"), ((1, 13, 7), (2.8, 16.4, 9), "bone"), ((12.2, 11, 7), (14, 13.4, 9), "bone"), ((13.2, 13, 7), (15, 16.4, 9), "bone")]),
    "standstill": ((255, 220, 130), [((4, 13.6, 4), (12, 15.2, 12), "gold"), ((4, 0.8, 4), (12, 2.4, 12), "gold"), ((4.4, 2.4, 4.4), (5.4, 13.6, 5.4), "dgold"), ((10.6, 2.4, 4.4), (11.6, 13.6, 5.4), "dgold"), ((4.4, 2.4, 10.6), (5.4, 13.6, 11.6), "dgold"),
                    ((10.6, 2.4, 10.6), (11.6, 13.6, 11.6), "dgold"), ((5.6, 2.4, 5.6), (10.4, 5.2, 10.4), "glow"), ((6.4, 5.2, 6.4), (9.6, 6.6, 9.6), "glass"), ((7.4, 6.6, 7.4), (8.6, 9.4, 8.6), "glow"), ((6.4, 9.4, 6.4), (9.6, 10.8, 9.6), "glass"), ((5.8, 10.8, 5.8), (10.2, 13.6, 10.2), "glass")]),
    # A little sky on a stand: the sun in the middle, cracked, and a moon going round it.
    "heavenfall": ((255, 176, 70), [((5, 0, 5), (11, 1.4, 11), "dgold"), ((6.4, 1.4, 6.4), (9.6, 2.4, 9.6), "gold"), ((7.3, 2.4, 7.3), (8.7, 5.4, 8.7), "dgold"), ((5.9, 6.9, 5.9), (10.1, 11.1, 10.1), "glow"), ((5.5, 8.2, 7.1), (10.5, 9.8, 8.9), "dark"), ((7.1, 6.5, 7), (8.9, 11.5, 9), "dark"),
                    ((1.6, 8.5, 1.6), (14.4, 9.3, 2.5), "gold"), ((1.6, 8.5, 13.5), (14.4, 9.3, 14.4), "gold"), ((1.6, 8.5, 2.5), (2.5, 9.3, 13.5), "gold"), ((13.5, 8.5, 2.5), (14.4, 9.3, 13.5), "gold"),
                    ((7.55, 5, 3), (8.45, 5.9, 13), "dgold"), ((7.55, 12.6, 3), (8.45, 13.5, 13), "dgold"), ((7.55, 5.9, 2.4), (8.45, 12.6, 3.3), "dgold"), ((7.55, 5.9, 12.7), (8.45, 12.6, 13.6), "dgold"), ((12.6, 7.7, 1), (14.9, 10, 3.3), "steel"), ((1, 8.1, 12.9), (2.7, 9.7, 14.6), "bone")]),
}


def relics():
    inks = list(INK) + ["glow"]
    hold = {"thirdperson_righthand": dict(rotation=[0, 0, 0], translation=[0, 3, 1], scale=[0.72] * 3), "firstperson_righthand": dict(rotation=[0, -70, 12], translation=[1.1, 3.8, 0], scale=[0.42] * 3),
            "ground": dict(translation=[0, 3, 0], scale=[0.5] * 3), "gui": dict(rotation=[18, 205, 0], translation=[0, 0.4, 0], scale=[0.92] * 3), "fixed": dict(rotation=[0, 180, 0], scale=[1] * 3), "head": dict(translation=[0, 8, 0], scale=[1] * 3)}
    for name, (glow, boxes) in RELICS.items():
        for kind in ("relic", "vessel"):
            sheet = Image.new("RGBA", (32, 32))
            rng = random.Random(name)
            for i, ink in enumerate(inks):
                for x in range(8):
                    for y in range(8):
                        c = glow if ink == "glow" else INK[ink]
                        if kind == "vessel":  # nobody home: cold, dull and unlit
                            grey = sum(c) / 3 if ink != "glow" else 40
                            c = lerp(c if ink != "glow" else (40, 36, 48), (grey, grey, grey * 1.05), 0.72)
                        c = shade(c, (0.95 if ink == "glow" and kind == "relic" else 0.78) + rng.random() * (0.05 if ink == "glow" else 0.3) - 0.02 * y)
                        sheet.putpixel((i % 4 * 8 + x, i // 4 * 8 + y), (*c, 255))
            sheet.save(out("textures/item", f"{kind}_{name}.png"))
            elements = []
            for lo, hi, ink, *turn in boxes:
                i = inks.index(ink)
                u, v = i % 4 * 4, i // 4 * 4
                sx, sy, sz = (min(4, abs(hi[k] - lo[k]) / 2 + 0.5) for k in range(3))
                face = lambda w, h: {"uv": [u, v, u + w, v + h], "texture": "#all"}
                e = {"from": list(lo), "to": list(hi), "faces": dict(north=face(sx, sy), south=face(sx, sy), east=face(sz, sy), west=face(sz, sy), up=face(sx, sz), down=face(sx, sz))}
                if turn:
                    e["rotation"] = dict(origin=[(lo[k] + hi[k]) / 2 for k in range(3)], axis=turn[0][0], angle=turn[0][1])
                if ink == "glow" and kind == "relic":
                    e["light_emission"] = 15
                elements.append(e)
            path = f"projectmagus:item/{kind}_{name}"
            json.dump({"textures": {"all": path, "particle": path}, "elements": elements, "display": hold}, open(out("models/item", f"{kind}_{name}.json"), "w"), indent="\t")
            json.dump({"model": {"type": "minecraft:model", "model": path}}, open(out("items", f"{kind}_{name}.json"), "w"), indent="\t")


def vows():
    """An emblem for each vow, the banner, the chalk circle, a bird, a halo, and the chalk."""
    for name, colour in dict(honour=0xFFD86A, mercy=0xA8F0D8, courage=0xFF9A6A, silence=0xB8C8FF, poverty=0xF4F0E6).items():
        s = 256
        shape = Image.new("L", (s, s))
        d = ImageDraw.Draw(shape)
        p = lambda *xy: [v * s for v in xy]
        d.ellipse(p(0.04, 0.04, 0.96, 0.96), outline=255, width=9)
        d.ellipse(p(0.1, 0.1, 0.9, 0.9), outline=130, width=4)
        if name == "honour":  # a sword, point up
            d.polygon(p(0.5, 0.14, 0.56, 0.26, 0.56, 0.62, 0.44, 0.62, 0.44, 0.26), fill=255)
            d.rectangle(p(0.32, 0.62, 0.68, 0.68), fill=255)
            d.rectangle(p(0.47, 0.66, 0.53, 0.84), fill=255)
        elif name == "mercy":  # a hand under something falling
            d.pieslice(p(0.22, 0.4, 0.78, 0.9), 0, 180, fill=255)
            d.polygon(p(0.5, 0.18, 0.62, 0.42, 0.5, 0.56, 0.38, 0.42), fill=255)
        elif name == "courage":  # a lion's worth of mane, near enough
            for i in range(12):
                a = i * math.tau / 12
                d.polygon([(s * (0.5 + math.cos(a - 0.2) * 0.2), s * (0.5 + math.sin(a - 0.2) * 0.2)), (s * (0.5 + math.cos(a) * 0.36), s * (0.5 + math.sin(a) * 0.36)), (s * (0.5 + math.cos(a + 0.2) * 0.2), s * (0.5 + math.sin(a + 0.2) * 0.2))], fill=255)
            d.ellipse(p(0.34, 0.34, 0.66, 0.66), fill=255)
            for x in (0.44, 0.56):
                d.ellipse(p(x - 0.03, 0.44, x + 0.03, 0.5), fill=0)
            d.polygon(p(0.46, 0.54, 0.54, 0.54, 0.5, 0.6), fill=0)
        elif name == "silence":  # a mouth, sewn up
            d.pieslice(p(0.2, 0.3, 0.8, 0.7), 0, 360, fill=255)
            d.line(p(0.22, 0.5, 0.78, 0.5), fill=0, width=9)
            for x in (0.32, 0.44, 0.56, 0.68):
                d.line(p(x, 0.38, x, 0.62), fill=0, width=9)
        else:  # a bowl with nothing in it
            d.pieslice(p(0.2, 0.2, 0.8, 0.8), 0, 180, fill=255)
            d.ellipse(p(0.2, 0.42, 0.8, 0.58), fill=255)
            d.ellipse(p(0.26, 0.45, 0.74, 0.55), fill=0)
            d.rectangle(p(0.4, 0.78, 0.6, 0.84), fill=255)
        mask = np.asarray(shape, float) / 255
        glow = np.asarray(shape.filter(ImageFilter.GaussianBlur(10)), float) / 255
        base = np.array(rgb(colour), float)
        yy = np.linspace(0, 1, s)[:, None, None]
        fill = (base * 0.55 + 255 * 0.45 - yy * 50) * mask[..., None] + base * 0.3 * (1 - mask[..., None])
        alpha = np.clip(np.maximum(mask * 255, glow * 120), 0, 255)
        Image.fromarray(np.dstack([np.clip(fill, 0, 255), alpha]).astype(np.uint8)).resize((64, 64), Image.LANCZOS).save(out("textures/vow", name + ".png"))

    # Chalk: a ring, an eight-pointed star in one line, and the four points the candles go on.
    n = 512
    rng = random.Random(3)
    image = Image.new("L", (n, n))
    d = ImageDraw.Draw(image)
    scale = n / 8
    at = lambda x, y: (n / 2 + x * scale, n / 2 + y * scale)
    for r, width in ((3.5, 7), (3.3, 3), (1.15, 4)):
        for k in range(120):  # drawn by hand, so never quite round
            a, b = k * math.tau / 120, (k + 1) * math.tau / 120
            wob = lambda q: r + 0.03 * math.sin(q * 5 + r) + 0.02 * math.sin(q * 11)
            d.line([at(wob(a) * math.cos(a), wob(a) * math.sin(a)), at(wob(b) * math.cos(b), wob(b) * math.sin(b))], fill=255, width=width)
    tips = [at(3.25 * math.cos(i * math.tau / 8), 3.25 * math.sin(i * math.tau / 8)) for i in range(8)]
    for i in range(8):
        d.line([tips[i], tips[(i + 3) % 8]], fill=255, width=5)
    for i in range(4):
        x, y = at(3 * math.cos(i * math.tau / 4), 3 * math.sin(i * math.tau / 4))
        d.ellipse([x - 20, y - 20, x + 20, y + 20], outline=255, width=4)
    for i in range(16):
        a = (i + 0.5) * math.tau / 16
        rune(d, *at(2.45 * math.cos(a), 2.45 * math.sin(a)), a, 12, rng, 4)
    dust = np.asarray(image.filter(ImageFilter.GaussianBlur(1.1)), float) / 255
    save_alpha("chalk_circle", np.clip(dust * (0.55 + 0.9 * fbm(n, 60, 7)), 0, 1))

    # The banner: cloth, with a sun on it, cut to two tails.
    w, h = 96, 192
    image = Image.new("RGBA", (w, h))
    d = ImageDraw.Draw(image)
    d.polygon([(4, 0), (w - 4, 0), (w - 4, h - 2), (w / 2, h - 40), (4, h - 2)], fill=(250, 244, 228, 255))
    d.line([(8, 0), (8, h - 16), (w / 2, h - 50), (w - 8, h - 16), (w - 8, 0)], fill=(226, 168, 62, 255), width=5)
    for i in range(16):
        a = i * math.tau / 16
        far = 34 if i % 2 == 0 else 26
        d.polygon([(48 + math.cos(a - 0.12) * 15, 66 + math.sin(a - 0.12) * 15), (48 + math.cos(a) * far, 66 + math.sin(a) * far), (48 + math.cos(a + 0.12) * 15, 66 + math.sin(a + 0.12) * 15)], fill=(226, 150, 50, 255))
    d.ellipse([34, 52, 62, 80], fill=(226, 150, 50, 255))
    d.ellipse([39, 57, 57, 75], fill=(255, 226, 140, 255))
    image.save(out("textures/fx", "banner.png"))

    # A wing, seen from above, for birds. White at the leading edge and going to nothing.
    s = 64
    a = np.zeros((s, s))
    for y in range(s):
        for x in range(s):
            u, v = x / s, y / s
            lead = 0.22 + 0.3 * u * u
            trail = lead + (1 - u) ** 0.6 * (0.42 + 0.08 * math.sin(u * 26))
            if lead < v < trail:
                a[y, x] = 1 - 0.55 * (v - lead) / max(0.01, trail - lead)
    save_alpha("bird_wing", a)

    # A halo: one thin bright ring with fine rays standing off it.
    x, y, r, t = grid(256)
    ring = np.exp(-((r - 0.62) / 0.03) ** 2) + 0.35 * np.exp(-((r - 0.62) / 0.1) ** 2)
    rays = np.clip(np.cos(t * 24), 0, 1) ** 6 * np.exp(-((r - 0.74) / 0.07) ** 2) * (r > 0.62) * 0.9
    save_alpha("halo", np.clip(ring + rays, 0, 1))

    ink = dict(w=(255, 252, 240), W=(232, 224, 200), g=(226, 176, 76), y=(255, 222, 120), k=(168, 156, 132))
    lines = ["................", "............ww..", "...........wWWk.", "..........wWWWk.", ".........wWWWk..", "........wWWWk...", ".......wWWWk....", "......gygWk.....",
             ".....wygyk......", "....wWWgk.......", "...wWWWk........", "..wWWWk.........", ".wWWWk..........", ".wWWk...........", "..kk............", "................"]
    item = Image.new("RGBA", (16, 16))
    for yy, row in enumerate(lines):
        for xx, ch in enumerate(row):
            if ch != ".":
                item.putpixel((xx, yy), (*ink[ch], 255))
    item.save(out("textures/item", "dawn_chalk.png"))
    item_model("dawn_chalk")


def ranks():
    """A badge and a robe trim for each rank in the 2D mode, and the Duelling Board."""
    colours = dict(novice=((150, 140, 168), (92, 84, 110)), adept=((190, 226, 244), (92, 134, 168)), magus=((255, 214, 110), (186, 118, 34)), archmagus=((214, 168, 255), (112, 60, 190)), demiurge=((255, 250, 226), (236, 188, 92)))
    s = 256
    yy, xx = np.mgrid[0:s, 0:s] / (s - 1)
    for step, (name, (light, dark)) in enumerate(colours.items()):
        shape = Image.new("L", (s, s))
        d = ImageDraw.Draw(shape)
        c = s / 2

        def star(points, outer, inner, turn=-math.pi / 2):
            return [(c + math.cos(turn + i * math.pi / points) * (outer if i % 2 == 0 else inner) * s, c + math.sin(turn + i * math.pi / points) * (outer if i % 2 == 0 else inner) * s) for i in range(points * 2)]

        def ring(r, w):
            d.ellipse([c - r * s, c - r * s, c + r * s, c + r * s], outline=255, width=int(w * s))

        if step == 4:  # rays all the way round
            for i in range(24):
                a = i * math.tau / 24
                far = 0.49 if i % 2 == 0 else 0.43
                d.polygon([(c + math.cos(a - 0.06) * 0.33 * s, c + math.sin(a - 0.06) * 0.33 * s), (c + math.cos(a) * far * s, c + math.sin(a) * far * s), (c + math.cos(a + 0.06) * 0.33 * s, c + math.sin(a + 0.06) * 0.33 * s)], fill=255)
        ring(0.33 if step == 4 else 0.4, 0.035)
        if step >= 2:
            ring(0.27 if step == 4 else 0.33, 0.016)
        size = 0.25 if step == 4 else 0.3
        if step == 0:
            d.ellipse([c - 0.1 * s, c - 0.1 * s, c + 0.1 * s, c + 0.1 * s], fill=255)
        else:
            d.polygon(star(step + 3, size, size * (0.5 if step < 3 else 0.55)), fill=255)
            hole = size * 0.3
            d.polygon(star(step + 3, hole, hole * 0.6), fill=60)
        mask = np.asarray(shape, float) / 255
        glow = np.asarray(shape.filter(ImageFilter.GaussianBlur(12)), float) / 255
        sheen = np.clip(1 - yy + 0.12 * np.sin((xx + yy) * 18), 0, 1)[..., None]
        fill = (np.array(light) * sheen + np.array(dark) * (1 - sheen)) * mask[..., None] + np.array(dark) * 0.5 * (1 - mask[..., None])
        alpha = np.clip(np.maximum((mask > 0.1) * 255.0, glow * 110), 0, 255)
        Image.fromarray(np.dstack([np.clip(fill, 0, 255), alpha]).astype(np.uint8)).resize((64, 64), Image.LANCZOS).save(out("textures/rank", name + ".png"))

        # The trim: thread along every edge of the robe, with more of it the higher you go.
        image = Image.new("RGBA", (64, 64))
        rng = random.Random(name)

        def box(u, v, w, h, dd, painter):
            faces = dict(right=(u, v + dd, dd, h), front=(u + dd, v + dd, w, h), left=(u + dd + w, v + dd, dd, h), back=(u + 2 * dd + w, v + dd, w, h))
            at = dict(right=0, front=dd, left=dd + w, back=2 * dd + w)
            for face, (x, y, fw, fh) in faces.items():
                for px in range(fw):
                    for py in range(fh):
                        p = painter(face, px, py, fw, fh, at[face] + px)
                        if p:
                            image.putpixel((x + px, y + py), (*[int(max(0, min(255, k))) for k in shade(p, 0.9 + rng.random() * 0.16)], 255))

        def coat(face, x, y, w, h, along):
            if face == "front" and x in (2, 5):
                return light
            if y == 0 and step >= 2:
                return dark
            if step >= 2 and face in ("front", "back") and y == 1 and x not in (3, 4):
                return light
            if step >= 3 and face == "back" and abs(abs(x - 3.5) + abs(y - 4.5) - 2.5) < 0.6:  # a diamond between the shoulders
                return light if step == 4 else dark
            if step == 4 and face == "back" and x in (3, 4) and y in (4, 5):
                return (255, 255, 255)
            return None

        def skirt(face, x, y, w, h, along):
            if y == h - 4:
                return light
            if step >= 2 and y == h - 6 and along % 2 == 0:
                return dark
            if step >= 3 and y == h - 7 and along % 4 == 1:
                return light
            return None

        def sleeve(face, x, y, w, h, along):
            if y == h - 4:
                return light
            if step >= 2 and y == h - 6:
                return dark
            if step >= 3 and y == h - 5 and along % 3 == 0:
                return light
            if step >= 3 and y == 1:
                return dark
            if step == 4 and y in (2, 3) and along % 4 == y:
                return light
            return None

        if step:
            box(16, 16, 8, 12, 4, coat)
            box(0, 16, 4, 12, 4, skirt)
            box(16, 48, 4, 12, 4, skirt)
            box(40, 16, 4, 12, 4, sleeve)
            box(32, 48, 4, 12, 4, sleeve)
        image.save(out("textures/entity/robes", f"trim_{name}.png"))

    # The board: dark slate in a carved frame, with brass corners. 44 by 32 pixels, kept in the corner of a 64 by 64.
    rng = random.Random(5)
    image = Image.new("RGBA", (64, 64), (52, 34, 22, 255))
    for x in range(44):
        for y in range(32):
            edge = min(x, y, 43 - x, 31 - y)
            if edge < 2:
                p = shade((96, 62, 36), (1.1 if edge == 0 and (y == 0 or x == 0) else 0.7 if edge == 1 else 0.9) + rng.random() * 0.12)
            else:
                p = shade((36, 34, 46), (0.72 if edge == 2 else 0.95) + rng.random() * 0.1)
            if min(x, 43 - x) + min(y, 31 - y) < 4 and edge < 2 or edge == 0 and x in (21, 22):
                p = shade((214, 166, 78), 0.85 + rng.random() * 0.25)
            image.putpixel((x, y), (*[int(min(255, k)) for k in p], 255))
    image.save(out("textures/block", "duelling_board.png"))
    u = lambda *px: [v / 4 for v in px]
    face = lambda *px: {"uv": u(*px), "texture": "#board"}
    json.dump({"parent": "minecraft:block/block", "textures": {"board": "projectmagus:block/duelling_board", "particle": "minecraft:block/dark_oak_planks"}, "elements": [
        {"from": [-14, -8, 14], "to": [30, 24, 16], "faces": {"north": face(0, 0, 44, 32), "south": face(46, 34, 60, 48), "east": face(0, 0, 2, 32), "west": face(42, 0, 44, 32), "up": face(0, 0, 44, 2), "down": face(0, 30, 44, 32)}}],
        "display": {"gui": {"rotation": [0, 180, 0], "scale": [0.36, 0.36, 0.36]}, "fixed": {"scale": [0.36, 0.36, 0.36]}, "ground": {"scale": [0.2, 0.2, 0.2], "translation": [0, 2, 0]},
                    "firstperson_righthand": {"rotation": [0, 160, 0], "scale": [0.26, 0.26, 0.26], "translation": [0, 3, 0]}, "thirdperson_righthand": {"rotation": [70, 180, 0], "scale": [0.24, 0.24, 0.24], "translation": [0, 3, 1]}}}, open(out("models/block", "duelling_board.json"), "w"), indent="\t")
    json.dump({"variants": {**{f"facing={way},part=false": {"model": "projectmagus:block/duelling_board", **({"y": turn} if turn else {})} for way, turn in dict(north=0, east=90, south=180, west=270).items()}, "part=true": {"model": "projectmagus:block/board_part"}}}, open(out("blockstates", "duelling_board.json"), "w"), indent="\t")
    json.dump({"model": {"type": "minecraft:model", "model": "projectmagus:block/duelling_board"}}, open(out("items", "duelling_board.json"), "w"), indent="\t")


def stones():
    """The Imbuing Altar and the pedestals."""
    rng = random.Random(77)

    def slab(lit):
        image = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                c = shade((58, 52, 70), 0.75 + rng.random() * 0.4)
                if x in (0, 15) or y in (0, 15):
                    c = shade((38, 34, 48), 0.9 + rng.random() * 0.2)
                image.putpixel((x, y), (*lit(x, y, c), 255))
        return image

    gold, violet = (206, 158, 74), (186, 120, 255)
    r = lambda x, y: math.hypot(x - 7.5, y - 7.5)
    slab(lambda x, y, c: gold if 1 <= x <= 14 and 1 <= y <= 14 and (x in (1, 14) or y in (1, 14)) else violet if 4.4 < r(x, y) < 5.6 or r(x, y) < 1.5 or (abs(x - 7.5) == abs(y - 7.5) and r(x, y) < 4.4) else c).save(out("textures/block", "altar_top.png"))
    slab(lambda x, y, c: gold if y in (1, 4) else violet if y in (8, 9, 10) and (x * 5 + y * 3) % 7 < 2 else c).save(out("textures/block", "altar_side.png"))
    slab(lambda x, y, c: gold if 4 < r(x, y) < 5.6 else violet if r(x, y) < 1.3 else c).save(out("textures/block", "pedestal_top.png"))
    slab(lambda x, y, c: gold if y in (2,) else violet if x in (7, 8) and 6 < y < 12 and (y % 2 == 0) else c).save(out("textures/block", "pedestal_side.png"))

    def box(lo, hi, side, top):
        f = lambda t, *uv: {"uv": list(uv), "texture": t}
        return {"from": lo, "to": hi, "faces": {**{k: f(side, lo[0], 16 - hi[1], hi[0], 16 - lo[1]) for k in ("north", "south", "east", "west")}, "up": f(top, lo[0], lo[2], hi[0], hi[2]), "down": f(side, lo[0], lo[2], hi[0], hi[2])}}

    for name, short, boxes in (("imbuing_altar", "altar", [([0, 0, 0], [16, 3, 16]), ([3, 3, 3], [13, 9, 13]), ([1, 9, 1], [15, 13, 15])]), ("offering_pedestal", "pedestal", [([3, 0, 3], [13, 2, 13]), ([5, 2, 5], [11, 11, 11]), ([3, 11, 3], [13, 14, 13])])):
        json.dump({"parent": "minecraft:block/block", "textures": {"side": f"projectmagus:block/{short}_side", "top": f"projectmagus:block/{short}_top", "particle": f"projectmagus:block/{short}_side"},
                   "elements": [box(lo, hi, "#side", "#top") for lo, hi in boxes]}, open(out("models/block", name + ".json"), "w"), indent="\t")
        json.dump({"variants": {"": {"model": f"projectmagus:block/{name}"}}}, open(out("blockstates", name + ".json"), "w"), indent="\t")
        json.dump({"model": {"type": "minecraft:model", "model": f"projectmagus:block/{name}"}}, open(out("items", name + ".json"), "w"), indent="\t")


# ---------------------------------------------------------------- effect textures

def grid(size):
    a = (np.arange(size) + 0.5) / size * 2 - 1
    x, y = np.meshgrid(a, a)
    return x, y, np.hypot(x, y), np.arctan2(y, x)


def save_alpha(name, alpha, colour=None, folder="textures/fx"):
    alpha = np.clip(alpha, 0, 1)
    size = alpha.shape
    image = np.zeros((*size, 4), np.uint8)
    image[..., :3] = 255 if colour is None else np.clip(colour, 0, 255)
    image[..., 3] = (alpha * 255).astype(np.uint8)
    Image.fromarray(image).save(out(folder, name + ".png"))


def smooth(lo, hi, v):
    t = np.clip((v - lo) / (hi - lo), 0, 1)
    return t * t * (3 - 2 * t)


def value_noise(size, cells, seed, wrap=True):
    rng = np.random.default_rng(seed)
    g = rng.random((cells, cells))
    c = np.arange(size) / size * cells
    i = c.astype(int)
    f = c - i
    f = f * f * (3 - 2 * f)
    j = (i + 1) % cells
    a = g[np.ix_(i, i)] * (1 - f)[None] + g[np.ix_(i, j)] * f[None]
    b = g[np.ix_(j, i)] * (1 - f)[None] + g[np.ix_(j, j)] * f[None]
    return a * (1 - f)[:, None] + b * f[:, None]


def fbm(size, cells, seed):
    return sum(value_noise(size, cells * 2 ** o, seed + o) / 2 ** (o + 1) for o in range(4))


def rune(draw, cx, cy, angle, size, rng, width):
    """An angular made-up letter, turned to face outwards from the middle of a circle."""
    points = [(-0.5, -1), (0.5, -1), (-0.5, 0), (0.5, 0), (-0.5, 1), (0.5, 1), (0, -0.5), (0, 0.5), (0, -1), (0, 1)]

    def place(p):
        x, y = p[0] * size * 0.6, p[1] * size * 0.6
        c, s = math.cos(angle + math.pi / 2), math.sin(angle + math.pi / 2)
        return cx + x * c - y * s, cy + x * s + y * c

    spine = rng.choice([((-0.5, -1), (-0.5, 1)), ((0, -1), (0, 1)), ((0.5, -1), (0.5, 1))])
    draw.line([place(spine[0]), place(spine[1])], fill=255, width=width)
    for _ in range(rng.randint(2, 3)):
        a, b = rng.sample(points, 2)
        draw.line([place(a), place(b)], fill=255, width=width)


def mandala(name, seed, stars, rings, runes, spokes=0, extra=None):
    s = 1024
    c = s / 2
    rng = random.Random(seed)
    image = Image.new("L", (s, s))
    d = ImageDraw.Draw(image)
    for r, w in rings:
        d.ellipse([c - r * c, c - r * c, c + r * c, c + r * c], outline=255, width=w)
    for points, step, r, w, turn in stars:
        p = [(c + r * c * math.cos(turn + i * 2 * math.pi / points), c + r * c * math.sin(turn + i * 2 * math.pi / points)) for i in range(points)]
        for i in range(points):
            d.line([p[i], p[(i + step) % points]], fill=255, width=w)
    for i in range(spokes):
        a = i * 2 * math.pi / spokes
        r0, r1 = (0.68, 0.76) if i % 2 else (0.64, 0.8)
        d.line([(c + r0 * c * math.cos(a), c + r0 * c * math.sin(a)), (c + r1 * c * math.cos(a), c + r1 * c * math.sin(a))], fill=255, width=5)
    for r, count, size in runes:
        for i in range(count):
            a = i * 2 * math.pi / count
            rune(d, c + r * c * math.cos(a), c + r * c * math.sin(a), a, size, rng, 6)
    if extra:
        extra(d, c)
    fine = 1024 if name == "mandala_sanctum" else 256  # that one covers a whole room
    sharp = image.resize((fine, fine), Image.LANCZOS)
    bloom = np.asarray(sharp.filter(ImageFilter.GaussianBlur(5 * fine / 256)), float) / 255
    save_alpha(name, np.asarray(sharp, float) / 255 * 0.95 + bloom * 0.75)


def effects():
    x, y, r, a = grid(128)
    save_alpha("glow", np.clip(1 - r, 0, 1) ** 2.2)
    save_alpha("orb", 1 - smooth(0.88, 1.0, r))
    rays = np.clip(1 - np.abs(x * y) * 90, 0, 1) * np.clip(1 - r, 0, 1) ** 1.3
    save_alpha("star", rays + np.clip(1 - r * 3, 0, 1) ** 2)
    x, y, r, a = grid(256)
    save_alpha("ring", np.exp(-((r - 0.9) / 0.022) ** 2) + 0.4 * np.exp(-((r - 0.84) / 0.07) ** 2) * (r < 0.95))
    # Streak: soft across its height, full strength along its length.
    v = (np.arange(64) + 0.5) / 64 * 2 - 1
    streak = np.clip(1 - np.abs(v), 0, 1)[:, None] ** 1.7 * np.ones((64, 64))
    save_alpha("streak", streak)
    n = fbm(128, 4, 5)
    u = (np.arange(128) + 0.5) / 128
    trail = np.clip(1 - np.abs((np.arange(128) + 0.5) / 128 * 2 - 1), 0, 1)[:, None] ** 1.3 * (0.35 + 1.1 * n) * (1 - u[None] * 0.3)
    save_alpha("wisp_trail", trail)
    ramp = u[:, None] ** 1.8 * (0.7 + 0.6 * value_noise(128, 8, 9)[0][None])
    save_alpha("fade_up", ramp * np.ones((128, 128)))
    n = fbm(256, 4, 21)
    smoke = np.clip((1 - r) * 1.6, 0, 1) * smooth(0.28, 0.75, n + (1 - r) * 0.35)
    tone = 150 + 105 * fbm(256, 6, 33)
    save_alpha("smoke", smoke, np.repeat(tone[..., None], 3, 2))
    # The rift: a ragged black oval, and its burning edge.
    edge = 0.86 + 0.09 * np.sin(a * 7) * 0.4 + 0.05 * np.sin(a * 13 + 1) + 0.03 * np.sin(a * 29)
    swirl = 0.5 + 0.5 * np.sin(a * 3 + r * 13)
    save_alpha("rift_hole", 1 - smooth(edge - 0.05, edge + 0.02, r), np.dstack([150 + 105 * swirl, 60 + 90 * swirl, 255 * np.ones_like(r)]))
    save_alpha("rift_rim", np.exp(-((r - edge) / 0.035) ** 2) + 0.35 * np.exp(-((r - edge) / 0.12) ** 2) * (0.4 + 0.6 * np.sin(a * 5) ** 2))
    disc = np.exp(-((r - 0.62) / 0.2) ** 2) * (0.35 + 0.65 * np.clip(np.sin(a * 2 + np.log(r + 0.05) * 7), 0, 1)) * smooth(0.2, 0.42, r) * (1 - smooth(0.88, 1, r))
    save_alpha("accretion", disc * 1.2)
    save_alpha("wind_ring", np.exp(-((r - 0.82) / 0.09) ** 2) * (0.2 + np.clip(np.sin(a * 4 + r * 9) * 1.3, 0, 1)) + 0.5 * np.exp(-((r - 0.62) / 0.05) ** 2) * np.clip(np.sin(a * 3 - r * 8), 0, 1))
    crystal = np.zeros_like(r)
    for i in range(6):
        t = i * math.pi / 3
        along, across = x * math.cos(t) + y * math.sin(t), np.abs(-x * math.sin(t) + y * math.cos(t))
        crystal += np.exp(-(across / 0.018) ** 2) * (along > 0) * (r < 0.9)
        for b in (0.35, 0.55, 0.72):
            crystal += np.exp(-((across - (along - b)) / 0.02) ** 2) * (along > b) * (along < b + 0.16)
    save_alpha("frost", np.clip(crystal, 0, 1) * (1 - smooth(0.7, 0.95, r)) + 0.35 * np.clip(1 - r, 0, 1) * (0.4 + fbm(256, 8, 3)))
    # Cracks: branching lines from the middle, for broken ground.
    image = Image.new("L", (512, 512))
    d = ImageDraw.Draw(image)
    rng = random.Random(12)

    def split(px, py, ang, length, width):
        while length > 0 and width >= 1:
            nx, ny = px + math.cos(ang) * 20, py + math.sin(ang) * 20
            d.line([(px, py), (nx, ny)], fill=255, width=int(width))
            px, py, length, width = nx, ny, length - 20, width * 0.93
            ang += rng.uniform(-0.55, 0.55)
            if rng.random() < 0.3:
                split(px, py, ang + rng.choice((-1, 1)) * rng.uniform(0.5, 1.0), length * 0.55, width * 0.65)
    for i in range(9):
        split(256, 256, i * 2 * math.pi / 9 + rng.uniform(-0.2, 0.2), 230, 11)
    sharp = image.resize((256, 256), Image.LANCZOS)
    glow = np.asarray(sharp.filter(ImageFilter.GaussianBlur(6)), float) / 255
    save_alpha("cracks", np.asarray(sharp, float) / 255 + glow * 0.9)
    # A scythe's edge, lying flat: bright outside, torn away behind.
    x, y, r, a = grid(256)
    outer = np.sqrt(x ** 2 + (y - 0.1) ** 2)
    inner = np.sqrt(x ** 2 + (y - 0.42) ** 2)
    blade = (1 - smooth(0.86, 0.9, outer)) * smooth(0.78, 0.94, inner) * (y < 0.36)
    edge = np.exp(-((outer - 0.86) / 0.03) ** 2) * (y < 0.1) + 0.6 * np.exp(-((outer - 0.84) / 0.1) ** 2) * (y < 0.2)
    torn = 0.45 + 0.75 * fbm(256, 7, 77)
    save_alpha("crescent", np.clip(blade * torn * 0.8 + edge, 0, 1) * (1 - smooth(0.7, 0.98, np.abs(x))))
    # Honeycomb, for the walls of a time dome.
    gx, gy = np.meshgrid(np.arange(128) / 128 * 4, np.arange(128) / 128 * 4 * 2 / math.sqrt(3) * 0.866)
    best, second = np.full((128, 128), 9.0), np.full((128, 128), 9.0)
    for cx in range(-1, 6):
        for cy in range(-1, 6):
            dist = np.maximum(np.abs(gx - cx - 0.5 * (cy % 2)), np.abs(gx - cx - 0.5 * (cy % 2)) * 0.5 + np.abs(gy - cy) * 0.866)
            second = np.where(dist < best, best, np.minimum(second, dist))
            best = np.minimum(best, dist)
    save_alpha("hex", 1 - smooth(0.0, 0.09, second - best) + 0.12)
    x, y, r, a = grid(256)
    hand = (np.abs(x) < 0.03 * (1.15 + y)) & (y < 0.06) & (y > -0.95) | (r < 0.07)
    soft = Image.fromarray((hand * 255).astype(np.uint8))
    save_alpha("clock_hand", hand * 1.0 + np.asarray(soft.filter(ImageFilter.GaussianBlur(5)), float) / 255)
    # Bands: a strip of glyphs that wraps round a trapped player.
    band = Image.new("L", (512, 128))
    d = ImageDraw.Draw(band)
    d.rectangle([0, 6, 512, 16], fill=255)
    d.rectangle([0, 112, 512, 122], fill=255)
    rng = random.Random(4)
    for i in range(8):
        rune(d, 32 + i * 64, 64, -math.pi / 2, 42, rng, 7)
    small = band.resize((128, 32), Image.LANCZOS)
    save_alpha("band", np.asarray(small, float) / 255 + 0.28)
    # A person-shaped blur for Blink's afterimages.
    body = Image.new("L", (128, 128))
    d = ImageDraw.Draw(body)
    for box in ((52, 4, 76, 30), (50, 31, 78, 78), (38, 31, 49, 76), (79, 31, 90, 76), (50, 78, 63, 126), (65, 78, 78, 126)):
        d.rectangle(box, fill=255)
    save_alpha("silhouette", np.asarray(body.filter(ImageFilter.GaussianBlur(3)), float) / 255)

    # ---- textures for the second half of the book
    x, y, r, a = grid(256)
    # Moon Chakram: a thin wheel with four swept blades.
    swept = np.mod(a * 4 / (2 * math.pi) + r * 1.1, 1)
    wheel = np.exp(-((r - 0.62) / 0.04) ** 2) + 0.35 * np.exp(-((r - 0.62) / 0.13) ** 2)
    blades = smooth(0.6, 0.66, r) * (1 - smooth(0.66, 0.7, r + swept * -0.32)) * (r < 0.99) * (0.45 + 0.55 * swept)
    save_alpha("chakram", np.clip(wheel + blades, 0, 1))
    # A wing of flame: feathers fanned from one corner, for both sides of Phoenix Rise.
    u, v = (x + 1) / 2, (y + 1) / 2
    ang, dist = np.arctan2(1 - v, u + 1e-6), np.hypot(u, 1 - v)
    feather = np.zeros_like(u)
    for i in range(9):
        t = 0.08 + i * 0.165
        long = 0.55 + 0.42 * math.sin(0.5 + i * 0.27)
        width = 0.085 * np.clip(1 - (dist / long) ** 3, 0, 1) * (0.5 + dist)
        feather = np.maximum(feather, np.exp(-((ang - t) / (width + 1e-3)) ** 2) * (dist < long) * (0.35 + 0.65 * dist / long))
    save_alpha("wing", feather * (0.75 + 0.5 * fbm(256, 8, 41)) * smooth(0.0, 0.12, dist))
    # Tidebreaker: water streaming up into a curl of foam.
    n = fbm(256, 5, 52)
    ragged = 0.2 + 0.1 * value_noise(256, 9, 14)[0][None]
    foam = np.exp(-((v - ragged) / 0.07) ** 2) * (0.6 + 0.9 * n)
    lines = (0.5 + 0.5 * np.sin(u * 55 + n * 9)) ** 3
    save_alpha("wave", np.clip(foam + smooth(0.16, 0.32, v) * (0.28 + 0.45 * lines + 0.2 * n), 0, 1) * (1 - 0.35 * v) * (v > ragged - 0.12))
    # Briars: tangled stems with hooked thorns, tiling sideways.
    image = Image.new("L", (1024, 512))
    d = ImageDraw.Draw(image)
    rng = random.Random(31)
    for stem in range(7):
        phase, turns, base, high = rng.random() * 6.28, rng.choice((1, 2, 3)), 505 - stem * 34, 60 + rng.random() * 70
        pts = [(px, base - high + high * math.sin(phase + px / 1024 * turns * 2 * math.pi) + 14 * math.sin(phase * 3 + px / 1024 * 8 * 2 * math.pi)) for px in range(0, 1025, 16)]
        d.line(pts, fill=255 - stem * 14, width=15 - stem, joint="curve")
        for (px, py) in pts[1::3]:
            up = rng.choice((-1, 1))
            d.polygon([(px - 9, py), (px + 9, py), (px + 16, py + up * 38)], fill=240)
    save_alpha("briar", np.asarray(image.resize((256, 128), Image.LANCZOS), float) / 255)
    # An open hand, palm on.
    image = Image.new("L", (256, 256))
    d = ImageDraw.Draw(image)
    d.rounded_rectangle([76, 122, 178, 226], radius=30, fill=255)
    for k, (top, lean) in enumerate(((52, -10), (30, -3), (34, 4), (62, 12))):
        fx = 88 + k * 26
        d.line([(fx, 140), (fx + lean, top)], fill=255, width=21)
        d.ellipse([fx + lean - 10, top - 10, fx + lean + 10, top + 10], fill=255)
    d.line([(172, 190), (214, 128)], fill=255, width=24)
    d.ellipse([202, 116, 226, 140], fill=255)
    solid = np.asarray(image.filter(ImageFilter.GaussianBlur(2)), float) / 255
    rim = np.asarray(image.filter(ImageFilter.FIND_EDGES).filter(ImageFilter.GaussianBlur(3)), float) / 255
    save_alpha("palm", solid * 0.45 + np.clip(rim * 3, 0, 1) + 0.3 * np.asarray(image.filter(ImageFilter.GaussianBlur(14)), float) / 255)
    # A doorway: sparks thrown off a spinning rim.
    fling = np.zeros_like(r)
    rng = random.Random(8)
    for i in range(70):
        t0, length = rng.random() * 2 * math.pi, 0.08 + rng.random() * 0.22
        along = np.mod(a - t0, 2 * math.pi)
        fling += np.exp(-((r - 0.78 - along * (0.25 + 0.2 * rng.random())) / 0.008) ** 2) * (along < length) * (1 - along / length)
    save_alpha("spark_ring", np.exp(-((r - 0.78) / 0.02) ** 2) + 0.4 * np.exp(-((r - 0.78) / 0.07) ** 2) + np.clip(fling, 0, 1))
    save_alpha("doorway", (1 - smooth(0.7, 0.78, r)) * (0.55 + 0.45 * fbm(256, 3, 88)))
    save_alpha("solid", np.ones((8, 8)))
    night = np.zeros((256, 256))
    rng = random.Random(5)
    for i in range(150):
        cx, cy, k, b = rng.randrange(256), rng.randrange(256), rng.choice((0.8, 0.8, 1.1, 1.8)), 0.4 + rng.random() * 0.6
        dx, dy = np.minimum(np.abs(np.arange(256) - cx), 256 - np.abs(np.arange(256) - cx)), np.minimum(np.abs(np.arange(256) - cy), 256 - np.abs(np.arange(256) - cy))
        night = np.maximum(night, b * np.exp(-(dx[None] ** 2 + dy[:, None] ** 2) / k ** 2))
    save_alpha("night", night + 0.34 * np.clip(fbm(256, 4, 19) * 1.7 - 0.75, 0, 1))
    # A pool of shadow with reaching edges.
    reach = 0.6 + 0.16 * np.sin(a * 5 + 1) * np.sin(a * 3) + 0.12 * np.sin(a * 11)
    save_alpha("shade", 1 - smooth(reach - 0.22, reach + 0.1, r))
    # A web of cracks in the air, for things that come undone.
    save_alpha("sound_wave", sum(np.exp(-((r - q) / 0.016) ** 2) * w for q, w in ((0.92, 1), (0.8, 0.7), (0.66, 0.45), (0.5, 0.25))))

    # Worldsplitter: a sword of light, point up, tall and narrow.
    wide, tall = 96, 768
    gx, gy = np.meshgrid((np.arange(wide) + 0.5) / wide * 2 - 1, (np.arange(tall) + 0.5) / tall)
    half = np.where(gy < 0.12, 0.42 * (gy / 0.12) ** 0.8, 0.42)
    inside = 1 - smooth(half - 0.05, half + 0.05, np.abs(gx))
    fuller = np.exp(-(gx / 0.07) ** 2) * smooth(0.1, 0.2, gy)
    halo = 0.5 * np.exp(-np.maximum(np.abs(gx) - half, 0) / 0.16) * (1 - smooth(0.75, 1, np.abs(gx)))
    marks = np.zeros((tall, wide))
    for k in range(17):
        cy = 0.17 + k * 0.047
        marks += np.exp(-((np.abs(gx) - 0.2 + 0.06 * (k % 3)) / 0.05) ** 2 - ((gy - cy) / 0.006) ** 2)
    save_alpha("great_sword", np.clip(inside * 0.28 + fuller * 0.75 + marks * 0.7 * inside + 0.45 * np.exp(-((np.abs(gx) - half) / 0.04) ** 2) + halo * 0.7, 0, 1) * smooth(0, 0.015, gy))
    # Light torn upwards out of the cut: uneven streaks, brightest at the floor, with no hard edges.
    cx, cy = np.meshgrid((np.arange(1024) + 0.5) / 1024, 1 - (np.arange(128) + 0.5) / 128)
    streak = value_noise(1024, 96, 92)[0][None]
    tall_here = 0.3 + 0.65 * value_noise(1024, 40, 93)[0][None]
    save_alpha("curtain", np.clip((1 - cy / tall_here), 0, 1) ** 1.4 * (0.35 + 0.65 * streak ** 2) * smooth(0, 0.05, cx) * (1 - smooth(0.93, 1, cx)))
    # What it leaves behind: a glowing crack that runs the length of the cut.
    sx, sy = np.meshgrid(np.arange(512), (np.arange(64) + 0.5) / 64 * 2 - 1)
    wander = 0.18 * np.sin(sx * 0.049) + 0.12 * np.sin(sx * 0.147 + 1) + 0.16 * (value_noise(512, 32, 91)[0][None] - 0.5)
    save_alpha("scar", np.clip(np.exp(-((sy - wander) / 0.09) ** 2) + 0.45 * np.exp(-((sy - wander) / 0.35) ** 2), 0, 1))

    tau = 2 * math.pi
    mandala("mandala_storm", 1, [(3, 1, 0.62, 9, -tau / 4), (3, 1, 0.62, 9, tau / 4), (12, 5, 0.6, 3, 0)],
            [(0.97, 10), (0.9, 4), (0.72, 5), (0.63, 7), (0.2, 7)], [(0.81, 18, 38)],
            extra=lambda d, c: d.line([(c + 30, c - 90), (c - 34, c + 8), (c + 8, c + 8), (c - 30, c + 92)], fill=255, width=14, joint="curve"))
    mandala("mandala_aegis", 2, [(8, 3, 0.7, 6, 0), (8, 2, 0.5, 5, tau / 16), (16, 1, 0.94, 4, 0)],
            [(0.97, 9), (0.72, 5), (0.5, 6), (0.26, 8)], [(0.84, 24, 32)], 32)
    mandala("mandala_mirror", 3, [(4, 1, 0.66, 9, 0), (4, 1, 0.66, 9, tau / 8), (4, 1, 0.4, 6, 0), (12, 5, 0.93, 3, 0)],
            [(0.96, 11), (0.68, 7), (0.42, 5), (0.16, 8)], [(0.81, 16, 40)], 24)
    mandala("mandala_soul", 4, [(5, 2, 0.68, 8, -tau / 4), (7, 3, 0.45, 4, tau / 4)],
            [(0.97, 6), (0.93, 6), (0.7, 5), (0.3, 8)], [(0.81, 13, 46), (0.55, 5, 30)])
    def ticks(d, c):
        for i in range(60):
            t = i * tau / 60
            r0 = 0.8 if i % 5 == 0 else 0.86
            d.line([(c + r0 * c * math.cos(t), c + r0 * c * math.sin(t)), (c + 0.9 * c * math.cos(t), c + 0.9 * c * math.sin(t))], fill=255, width=12 if i % 5 == 0 else 5)

    def sun(d, c):
        for i in range(24):
            t = i * tau / 24
            r1 = 0.9 if i % 2 == 0 else 0.72
            w = 0.055
            d.polygon([(c + 0.42 * c * math.cos(t - w), c + 0.42 * c * math.sin(t - w)), (c + r1 * c * math.cos(t), c + r1 * c * math.sin(t)), (c + 0.42 * c * math.cos(t + w), c + 0.42 * c * math.sin(t + w))], outline=255, width=5)

    mandala("mandala_clock", 6, [(12, 5, 0.5, 3, 0)], [(0.97, 9), (0.92, 4), (0.76, 4), (0.5, 5), (0.12, 8)], [(0.64, 12, 40)], extra=ticks)
    mandala("mandala_dawn", 7, [(8, 3, 0.36, 5, 0)], [(0.97, 8), (0.4, 7), (0.16, 8)], [(0.27, 8, 26)], extra=sun)
    mandala("mandala_bone", 5, [(6, 2, 0.66, 9, 0), (9, 4, 0.93, 3, 0)],
            [(0.96, 12), (0.68, 6), (0.34, 9)], [(0.81, 12, 48)], 12)

    def eye(d, c):
        for turn in range(3):
            t = turn * tau / 6
            pts = []
            for k in range(41):
                q = k / 40 * tau
                px, py = 0.52 * math.cos(q), 0.2 * math.sin(q) * abs(math.sin(q)) ** 0.4
                pts.append((c + c * (px * math.cos(t) - py * math.sin(t)), c + c * (px * math.sin(t) + py * math.cos(t))))
            d.line(pts, fill=255, width=6)
        d.ellipse([c - 60, c - 60, c + 60, c + 60], fill=255)

    def petals(d, c):
        for i in range(12):
            t = i * tau / 12
            d.ellipse([c + 0.36 * c * math.cos(t) - 0.2 * c, c + 0.36 * c * math.sin(t) - 0.2 * c, c + 0.36 * c * math.cos(t) + 0.2 * c, c + 0.36 * c * math.sin(t) + 0.2 * c], outline=255, width=6)

    def chevrons(d, c):
        for ring, wide in ((0.3, 0.1), (0.5, 0.13), (0.7, 0.16)):
            for i in range(8):
                t = i * tau / 8 + ring
                tip, back = ring + 0.09, ring - 0.03
                d.line([(c + back * c * math.cos(t - wide / ring), c + back * c * math.sin(t - wide / ring)), (c + tip * c * math.cos(t), c + tip * c * math.sin(t)),
                        (c + back * c * math.cos(t + wide / ring), c + back * c * math.sin(t + wide / ring))], fill=255, width=11, joint="curve")

    mandala("mandala_sanctum", 11, [(7, 3, 0.94, 6, -tau / 4), (7, 2, 0.6, 4, tau / 4)], [(0.97, 12), (0.93, 4), (0.62, 6)], [(0.78, 21, 34)], extra=eye)
    mandala("mandala_truce", 12, [(12, 1, 0.92, 5, 0)], [(0.97, 7), (0.6, 5), (0.12, 7)], [(0.76, 12, 32)], extra=petals)
    mandala("mandala_flip", 13, [], [(0.97, 12), (0.86, 5), (0.12, 14)], [], extra=chevrons)
    mandala("mandala_heart", 14, [(6, 1, 0.7, 7, 0), (6, 2, 0.7, 4, 0)], [(0.95, 9), (0.7, 5), (0.24, 12)], [(0.83, 10, 40)])


def particles():
    x, y, r, a = grid(16)
    for i in range(1):
        save_alpha("spark_0", np.clip(1.15 - r * 1.25, 0, 1) ** 1.6, folder="textures/particle")
    for i in range(3):
        x, y, r, a = grid(32)
        wob = 0.86 + 0.07 * np.sin(a * 2 + i * 2) + 0.05 * np.sin(a * 3 + i)
        save_alpha(f"wisp_{i}", np.clip(1 - np.hypot(x, y - 0.18 * (y < 0) * np.abs(y)) / wob, 0, 1) ** 1.5, folder="textures/particle")
        n = fbm(32, 4, 60 + i)
        t = 170 + 85 * n
        save_alpha(f"smoke_{i}", np.clip((1 - r) * 1.7, 0, 1) * smooth(0.2, 0.7, n + 0.25), np.repeat(t[..., None], 3, 2), folder="textures/particle")
        g = Image.new("L", (128, 128))
        rune(ImageDraw.Draw(g), 64, 64, -math.pi / 2, 74, random.Random(90 + i), 13)
        save_alpha(f"rune_{i}", np.asarray(g.resize((16, 16), Image.LANCZOS), float) / 255 * 1.5, folder="textures/particle")
    shapes = [["........", "..##....", ".####...", "..####..", "...####.", "....##..", "........", "........"],
              ["........", ".##..##.", ".######.", "..####..", "..####..", ".######.", ".##..##.", "........"]]
    for i, rows in enumerate(shapes):
        image = Image.new("RGBA", (8, 8))
        for py, row in enumerate(rows):
            for px, ch in enumerate(row):
                if ch == "#":
                    v = 255 - 14 * py - 10 * ((px + py) % 3)
                    image.putpixel((px, py), (v, v, v, 255))
        image.save(out("textures/particle", f"bone_{i}.png"))
    for i in range(2):
        x, y, r, a = grid(16)
        d = np.abs(x * (1.5 + i * 0.7)) + np.abs(y)
        save_alpha(f"shard_{i}", smooth(1.0, 0.75, d) * (0.65 + 0.35 * (x > 0)), folder="textures/particle")
    x, y, r, a = grid(16)
    save_alpha("streak_0", np.clip(1 - np.abs(x) * 5, 0, 1) * np.clip(1 - np.abs(y), 0, 1) ** 0.7 + np.clip(1 - r * 3, 0, 1), folder="textures/particle")
    for name, count in dict(spark=1, wisp=3, bone=2, rune=3, smoke=3, shard=2, streak=1).items():
        json.dump({"textures": [f"projectmagus:{name}_{i}" for i in range(count)]}, open(out("particles", name + ".json"), "w"), indent="\t")


# ---------------------------------------------------------------- spell icons and items

SPELLS = dict(soul_swarm=0x5CF2D6, ossuary_wall=0xD9E8B0, skybreaker=0x7FB4FF, zenith_aegis=0xFFC94A, rift_strike=0xB45CFF, mirror_ward=0xFF8A3C,
              scarlet_chains=0xFF3048, ember_lash=0xFF6A1F, gale_burst=0xC9FFE9, frost_fangs=0x9BE4FF, void_star=0x7A3CFF, blink=0xE6D8FF, titans_rise=0xD08A3E, meteor_dive=0xFFAE2B, spectral_blades=0xDCE4FF, emerald_fist=0x35E070,
              dawnflare=0xFFF8DC, phantom_double=0x8FA6D8, stasis=0xB8FF3A, wyrmfire=0xFF3D8C,
              reapers_crescent=0xD4143C, sunspear=0xFFE45C, astral_palm=0x9AD0FF, grave_hands=0xA8C090, raven_form=0x8A90C8, borrowed_time=0xE08BFF,
              phoenix_rise=0xFF7A2A, moon_chakram=0xC8D8FF, tidebreaker=0x3F9BFF, will_o_wisps=0x7FFFD0, stone_form=0xB0A898, orbit_wards=0xFFB347, golden_thread=0xFFD75A, trading_places=0xFF6FB5, hush=0xB0B8C8, thorn_circle=0x5FA83C, damocles=0xBFC8E0, thousand_hands=0xFFC9A0, counterspell=0xB58CFF, shadow_swim=0x7A64C8, echo_of_pain=0xE0407A, sympathy=0xFFB05A, upside_down=0x8C6CFF, puppet_strings=0xD9D0FF, sanctuary=0xFFF3C0, shadow_hounds=0x6A5AC0, doorways=0xFF9A30, starfall=0xFFC0F0, unmaking=0xF4FFFF, inner_sanctum=0x9A5CFF,
              worldsplitter=0xFFE27A, wild_hunt=0x8FE8FF, death_knell=0x9CCB8A, colossus=0xFF7B3A, standstill=0xE6C878, heavenfall=0xFFA23C,
              fire_eater=0xFF5A1E, salt_circle=0xF2F0FF, bottled_spell=0x8FE0C8, true_name=0xE8D8A0, last_candle=0xFFC870, wings_of_wax=0xFFE9B8, bad_penny=0xFFCE4A, spilt_ink=0x7A78D8,
              living_flame=0xFF6A2A, lights_out=0x8A6CFF, stolen_hour=0xE6C060, full_deck=0x4FD08A,
              flay=0x9ADCE8, blood_puppet=0xE0202C, black_mass=0xC03A50, devour=0xFF7A2A, last_rites=0xF0E0B0,
              lance_of_dawn=0xFFD86A, hand_of_grace=0xA8F0D8, stand_fast=0xFF9A6A, silent_prayer=0xB8C8FF, open_hands=0xF4F0E6, archangels_sword=0xFFB84A)


def emblem(name, d, s):
    """Draws a spell's symbol in white on an s by s canvas."""
    def p(*xy):
        return [(xy[i] * s, xy[i + 1] * s) for i in range(0, len(xy), 2)]

    w = int(s * 0.07)
    if name == "soul_swarm":
        for cx, cy, k in ((0.36, 0.4, 0.2), (0.68, 0.3, 0.14), (0.68, 0.68, 0.17)):
            d.ellipse(p(cx - k, cy - k, cx + k, cy + k), fill=255)
            d.polygon(p(cx - k, cy, cx + k, cy, cx - k * 0.5, cy + k * 2.1), fill=255)
            for e in (-0.42, 0.42):
                d.ellipse(p(cx + e * k - k * 0.24, cy - k * 0.3, cx + e * k + k * 0.24, cy + k * 0.3), fill=0)
    elif name == "ossuary_wall":
        for cx, cy in ((0.27, 0.32), (0.73, 0.32), (0.5, 0.68)):
            k = 0.2
            d.ellipse(p(cx - k, cy - k, cx + k, cy + k * 0.8), fill=255)
            d.rectangle(p(cx - k * 0.55, cy + k * 0.4, cx + k * 0.55, cy + k * 1.15), fill=255)
            for e in (-0.42, 0.42):
                d.ellipse(p(cx + e * k - k * 0.27, cy - k * 0.25, cx + e * k + k * 0.27, cy + k * 0.35), fill=0)
    elif name == "skybreaker":
        d.polygon(p(0.6, 0.06, 0.26, 0.54, 0.47, 0.54, 0.36, 0.94, 0.76, 0.4, 0.54, 0.4), fill=255)
    elif name == "zenith_aegis":
        d.pieslice(p(0.1, 0.16, 0.9, 0.96), 180, 360, fill=255)
        d.pieslice(p(0.26, 0.36, 0.74, 0.84), 180, 360, fill=0)
        d.rectangle(p(0.46, 0.5, 0.54, 0.92), fill=255)
        d.polygon(p(0.5, 0.04, 0.58, 0.2, 0.42, 0.2), fill=255)
    elif name == "rift_strike":
        d.ellipse(p(0.5, 0.08, 0.92, 0.92), outline=255, width=w)
        d.polygon(p(0.04, 0.36, 0.5, 0.36, 0.5, 0.24, 0.8, 0.5, 0.5, 0.76, 0.5, 0.62, 0.04, 0.62), fill=255)
    elif name == "mirror_ward":
        d.ellipse(p(0.1, 0.1, 0.9, 0.9), outline=255, width=w)
        d.polygon(p(0.5, 0.18, 0.82, 0.5, 0.5, 0.82, 0.18, 0.5), outline=255, width=w)
        d.ellipse(p(0.4, 0.4, 0.6, 0.6), fill=255)
    elif name == "scarlet_chains":
        for k in range(3):
            o = k * 0.23
            d.rounded_rectangle(p(0.1 + o, 0.1 + o, 0.44 + o, 0.44 + o), radius=s * 0.12, outline=255, width=w)
    elif name == "ember_lash":
        d.arc(p(0.08, 0.12, 0.84, 0.98), 170, 330, fill=255, width=int(w * 1.4))
        d.arc(p(0.5, 0.22, 0.94, 0.66), 300, 120, fill=255, width=w)
        d.line(p(0.09, 0.56, 0.2, 0.92), fill=255, width=int(w * 1.8))
    elif name == "gale_burst":
        for y, x1, r in ((0.34, 0.62, 0.13), (0.54, 0.78, 0.13), (0.74, 0.5, 0.1)):
            d.line(p(0.1, y, x1, y), fill=255, width=w)
            d.arc(p(x1 - r, y - 2 * r, x1 + r, y + 0.02), 270, 90, fill=255, width=w)
    elif name == "frost_fangs":
        d.polygon(p(0.08, 0.92, 0.24, 0.36, 0.38, 0.92), fill=255)
        d.polygon(p(0.32, 0.92, 0.54, 0.08, 0.72, 0.92), fill=255)
        d.polygon(p(0.66, 0.92, 0.82, 0.44, 0.94, 0.92), fill=255)
    elif name == "void_star":
        d.ellipse(p(0.32, 0.32, 0.68, 0.68), fill=255)
        d.ellipse(p(0.02, 0.36, 0.98, 0.64), outline=255, width=w)
        d.ellipse(p(0.36, 0.04, 0.64, 0.96), outline=255, width=int(w * 0.7))
    elif name in ("titans_rise", "emerald_fist"):
        up = name == "titans_rise"

        def q(*xy):
            pts = p(*xy)
            return pts if up else [(s - y, x) for x, y in pts]

        def box(x0, y0, x1, y1, fill=255):
            pts = q(x0, y0, x1, y1)
            d.rounded_rectangle([min(pts[0][0], pts[1][0]), min(pts[0][1], pts[1][1]), max(pts[0][0], pts[1][0]), max(pts[0][1], pts[1][1])], radius=s * 0.04, fill=fill)
        box(0.24, 0.3, 0.76, 0.62)
        box(0.33, 0.6, 0.67, 0.86)
        for k in range(4):
            box(0.24 + k * 0.135, 0.1, 0.355 + k * 0.135, 0.36)
        box(0.12, 0.34, 0.24, 0.56)
        if up:
            d.line(p(0.04, 0.92, 0.3, 0.86, 0.5, 0.94, 0.72, 0.86, 0.96, 0.92), fill=255, width=w)
    elif name == "meteor_dive":
        d.ellipse(p(0.5, 0.5, 0.94, 0.94), fill=255)
        for k in (-0.17, 0, 0.17):
            d.polygon(p(0.06 + abs(k) * 0.5, 0.06 + abs(k) * 0.5, 0.62 - k * 0.9, 0.72 + k * 0.9, 0.78 - k, 0.6 + k), fill=int(255 - 500 * abs(k)))
    elif name == "spectral_blades":
        for k in (-1, 0, 1):
            x = 0.5 + k * 0.29
            top = 0.06 + abs(k) * 0.14
            d.polygon(p(x, top, x + 0.075, top + 0.15, x + 0.055, 0.66, x - 0.055, 0.66, x - 0.075, top + 0.15), fill=255)
            d.rectangle(p(x - 0.13, 0.66, x + 0.13, 0.73), fill=255)
            d.rectangle(p(x - 0.03, 0.73, x + 0.03, 0.92), fill=255)
    elif name == "dawnflare":
        d.ellipse(p(0.33, 0.33, 0.67, 0.67), fill=255)
        for k in range(12):
            t = k * math.pi / 6
            r1 = 0.48 if k % 2 == 0 else 0.38
            d.polygon([(s * (0.5 + 0.22 * math.cos(t - 0.16)), s * (0.5 + 0.22 * math.sin(t - 0.16))), (s * (0.5 + r1 * math.cos(t)), s * (0.5 + r1 * math.sin(t))), (s * (0.5 + 0.22 * math.cos(t + 0.16)), s * (0.5 + 0.22 * math.sin(t + 0.16)))], fill=255)
    elif name == "phantom_double":
        for x, f in ((0.66, 110), (0.36, 255)):
            d.ellipse(p(x - 0.14, 0.08, x + 0.14, 0.36), fill=f)
            d.polygon(p(x - 0.24, 0.94, x - 0.18, 0.44, x + 0.18, 0.44, x + 0.24, 0.94), fill=f)
    elif name == "stasis":
        d.polygon(p(0.2, 0.1, 0.8, 0.1, 0.54, 0.5, 0.8, 0.9, 0.2, 0.9, 0.46, 0.5), outline=255, width=w)
        d.polygon(p(0.36, 0.3, 0.64, 0.3, 0.5, 0.5), fill=255)
        d.polygon(p(0.3, 0.86, 0.7, 0.86, 0.5, 0.66), fill=255)
        for y in (0.06, 0.88):
            d.rectangle(p(0.12, y, 0.88, y + 0.07), fill=255)
    elif name == "wyrmfire":
        d.polygon(p(0.96, 0.04, 0.6, 0.18, 0.86, 0.26, 0.5, 0.28, 0.06, 0.42, 0.12, 0.54, 0.4, 0.54, 0.3, 0.72, 0.52, 0.66, 0.72, 0.94, 0.9, 0.6, 0.84, 0.34), fill=255)
        d.polygon(p(0.5, 0.36, 0.64, 0.36, 0.58, 0.46), fill=0)
        for k in range(3):
            d.line(p(0.04 + k * 0.03, 0.62 + k * 0.1, 0.26 + k * 0.04, 0.62 + k * 0.1), fill=255, width=int(w * 0.8))
    elif name == "reapers_crescent":
        d.pieslice(p(0.02, 0.08, 0.98, 1.04), 170, 330, fill=255)
        d.ellipse(p(0.1, 0.28, 1.06, 1.2), fill=0)
        d.line(p(0.24, 0.94, 0.74, 0.3), fill=255, width=int(w * 1.1))
    elif name == "sunspear":
        d.polygon(p(0.98, 0.02, 0.8, 0.34, 0.66, 0.2), fill=255)
        d.line(p(0.08, 0.92, 0.8, 0.2), fill=255, width=int(w * 1.4))
        for k in (0.3, 0.5):
            d.line(p(k - 0.16, 1 - k - 0.02, k + 0.02, 1 - k - 0.06, k + 0.04, 1 - k + 0.16), fill=200, width=int(w * 0.8))
    elif name == "astral_palm":
        d.rounded_rectangle(p(0.26, 0.42, 0.7, 0.9), radius=s * 0.1, fill=255)
        for k, top in enumerate((0.2, 0.08, 0.1, 0.22)):
            d.rounded_rectangle(p(0.26 + k * 0.115, top, 0.35 + k * 0.115, 0.56), radius=s * 0.04, fill=255)
        d.line(p(0.7, 0.72, 0.88, 0.48), fill=255, width=int(w * 1.7))
        d.ellipse(p(0.39, 0.54, 0.57, 0.72), fill=0)
        d.ellipse(p(0.44, 0.59, 0.52, 0.67), fill=255)
    elif name == "grave_hands":
        for x, top in ((0.22, 0.36), (0.5, 0.12), (0.78, 0.36)):
            d.rectangle(p(x - 0.04, top + 0.26, x + 0.04, 0.82), fill=255)
            d.rectangle(p(x - 0.1, top + 0.17, x + 0.1, top + 0.3), fill=255)
            for k in (-1, 0, 1):
                d.line(p(x + k * 0.07, top + 0.2, x + k * 0.11, top), fill=255, width=int(w * 0.75))
        d.pieslice(p(0.02, 0.7, 0.98, 1.2), 180, 360, fill=255)
    elif name == "raven_form":
        d.polygon(p(0.5, 0.34, 0.62, 0.42, 0.98, 0.14, 0.92, 0.42, 0.8, 0.5, 0.82, 0.6, 0.66, 0.62, 0.58, 0.72, 0.64, 0.92, 0.5, 0.84, 0.36, 0.92, 0.42, 0.72, 0.34, 0.62, 0.18, 0.6, 0.2, 0.5, 0.08, 0.42, 0.02, 0.14, 0.38, 0.42), fill=255)
        d.polygon(p(0.42, 0.34, 0.5, 0.12, 0.58, 0.34), fill=255)
    elif name == "borrowed_time":
        d.arc(p(0.12, 0.12, 0.88, 0.88), -60, 230, fill=255, width=int(w * 1.2))
        d.polygon(p(0.5, 0.0, 0.5, 0.32, 0.24, 0.16), fill=255)
        d.line(p(0.5, 0.28, 0.5, 0.52, 0.34, 0.62), fill=255, width=w)
    elif name == "blink":
        for x, k in ((0.22, 0.5), (0.45, 0.75), (0.7, 1.0)):
            d.polygon(p(x - 0.12, 0.5 - 0.36 * k, x + 0.16, 0.5, x - 0.12, 0.5 + 0.36 * k, x - 0.02, 0.5), fill=int(255 * k))
    else:
        emblem_two(name, d, s, p, w)


def emblem_two(name, d, s, p, w):
    """Symbols for the second half of the book."""
    def at(angle, radius, cx=0.5, cy=0.5):
        return cx + radius * math.cos(math.radians(angle)), cy + radius * math.sin(math.radians(angle))

    def ring(cx, cy, k, width=w, fill=255):
        d.ellipse(p(cx - k, cy - k, cx + k, cy + k), outline=fill, width=int(width))

    def dot(cx, cy, k, fill=255):
        d.ellipse(p(cx - k, cy - k, cx + k, cy + k), fill=fill)

    if name == "lance_of_dawn":
        d.polygon(p(0.98, 0.02, 0.66, 0.2, 0.3, 0.6, 0.4, 0.7, 0.8, 0.34), fill=255)
        d.line(p(0.34, 0.66, 0.06, 0.94), fill=255, width=w)
        d.line(p(0.2, 0.56, 0.44, 0.8), fill=255, width=int(w * 1.3))
    elif name == "hand_of_grace":  # an open palm, with light in it
        d.rounded_rectangle(p(0.28, 0.44, 0.72, 0.84), radius=int(w * 1.6), fill=255)
        for x, y in ((0.28, 0.2), (0.4, 0.08), (0.52, 0.08), (0.64, 0.2)):
            d.rounded_rectangle(p(x, y, x + 0.09, 0.6), radius=int(w * 0.6), fill=255)
        d.line(p(0.3, 0.7, 0.13, 0.46), fill=255, width=int(w * 1.3))
        d.polygon(p(0.5, 0.46, 0.55, 0.59, 0.68, 0.64, 0.55, 0.69, 0.5, 0.82, 0.45, 0.69, 0.32, 0.64, 0.45, 0.59), fill=0)
    elif name == "stand_fast":  # a banner
        d.line(p(0.26, 0.04, 0.26, 0.98), fill=255, width=w)
        d.polygon(p(0.3, 0.1, 0.88, 0.1, 0.74, 0.34, 0.88, 0.6, 0.3, 0.6), fill=255)
        d.polygon(p(0.5, 0.18, 0.54, 0.31, 0.67, 0.35, 0.54, 0.39, 0.5, 0.52, 0.46, 0.39, 0.34, 0.35, 0.46, 0.31), fill=0)
    elif name == "silent_prayer":  # two hands, together
        d.polygon(p(0.48, 0.1, 0.48, 0.74, 0.3, 0.9, 0.18, 0.76, 0.3, 0.5), fill=255)
        d.polygon(p(0.52, 0.1, 0.52, 0.74, 0.7, 0.9, 0.82, 0.76, 0.7, 0.5), fill=255)
        for side in (-1, 1):
            d.arc(p(0.5 - 0.48, 0.02, 0.5 + 0.48, 0.98), 200 if side < 0 else 300, 240 if side < 0 else 340, fill=255, width=int(w * 0.7))
    elif name == "open_hands":  # a bird
        d.polygon(p(0.5, 0.42, 0.04, 0.1, 0.14, 0.46, 0.36, 0.66), fill=255)
        d.polygon(p(0.5, 0.42, 0.96, 0.1, 0.86, 0.46, 0.64, 0.66), fill=255)
        d.polygon(p(0.42, 0.4, 0.58, 0.4, 0.6, 0.72, 0.68, 0.94, 0.5, 0.84, 0.32, 0.94, 0.4, 0.72), fill=255)
        dot(0.5, 0.32, 0.1)
    elif name == "archangels_sword":  # point down, and burning
        d.polygon(p(0.42, 0.3, 0.58, 0.3, 0.56, 0.84, 0.5, 0.98, 0.44, 0.84), fill=255)
        d.rectangle(p(0.24, 0.22, 0.76, 0.31), fill=255)
        d.rectangle(p(0.46, 0.04, 0.54, 0.24), fill=255)
        for side in (-1, 1):
            q = lambda *xy: p(*[0.5 + side * v if i % 2 == 0 else v for i, v in enumerate(xy)])
            d.polygon(q(0.1, 0.86, 0.2, 0.6, 0.16, 0.48, 0.3, 0.36, 0.28, 0.54, 0.36, 0.5, 0.26, 0.78), fill=255)
    elif name == "flay":  # one of them coming out of the other
        for cx, k in ((0.32, 255), (0.68, 150)):
            d.ellipse(p(cx - 0.12, 0.1, cx + 0.12, 0.34), fill=k)
            d.polygon(p(cx - 0.17, 0.38, cx + 0.17, 0.38, cx + 0.12, 0.9, cx, 0.78, cx - 0.12, 0.9), fill=k)
        for y in (0.44, 0.56, 0.68):
            d.line(p(0.4, y, 0.62, y - 0.06), fill=255, width=int(w * 0.5))
    elif name == "blood_puppet":  # a hand, and what hangs off it
        d.rounded_rectangle(p(0.24, 0.02, 0.76, 0.24), radius=int(w * 1.4), fill=255)
        for x, y in ((0.3, 0.62), (0.42, 0.5), (0.58, 0.5), (0.7, 0.62)):
            d.line(p(x, 0.22, x, y), fill=255, width=int(w * 0.5))
        dot(0.5, 0.54, 0.1)
        d.polygon(p(0.4, 0.66, 0.6, 0.66, 0.56, 0.84, 0.66, 0.98, 0.55, 0.98, 0.5, 0.88, 0.45, 0.98, 0.34, 0.98, 0.44, 0.84), fill=255)
        d.line(p(0.3, 0.62, 0.42, 0.72, 0.58, 0.72, 0.7, 0.62), fill=255, width=w)
    elif name == "black_mass":  # the wrong way up, in a ring
        ring(0.5, 0.5, 0.46, w)
        d.rectangle(p(0.45, 0.16, 0.55, 0.84), fill=255)
        d.rectangle(p(0.28, 0.58, 0.72, 0.68), fill=255)
    elif name == "devour":  # teeth
        dot(0.5, 0.5, 0.47)
        d.polygon(p(0.1, 0.4, 0.9, 0.4, 0.84, 0.7, 0.5, 0.84, 0.16, 0.7), fill=0)
        for i in range(5):
            x = 0.14 + i * 0.145
            d.polygon(p(x, 0.38, x + 0.14, 0.38, x + 0.07, 0.56), fill=255)
            if 0 < i < 4:
                d.polygon(p(x + 0.0, 0.8, x + 0.14, 0.8, x + 0.07, 0.62), fill=255)
        for x in (0.32, 0.68):
            dot(x, 0.25, 0.055, 0)
    elif name == "last_rites":  # a candle, half gone, and the hour
        d.rectangle(p(0.4, 0.42, 0.6, 0.86), fill=255)
        d.polygon(p(0.6, 0.42, 0.68, 0.6, 0.6, 0.66), fill=255)
        d.polygon(p(0.5, 0.04, 0.6, 0.24, 0.5, 0.36, 0.4, 0.24), fill=255)
        d.rectangle(p(0.2, 0.84, 0.8, 0.93), fill=255)
        for side in (-1, 1):
            d.line(p(0.5 + side * 0.24, 0.3, 0.5 + side * 0.4, 0.22), fill=255, width=int(w * 0.6))
            d.line(p(0.5 + side * 0.26, 0.46, 0.5 + side * 0.44, 0.48), fill=255, width=int(w * 0.6))
    elif name == "living_flame":  # somebody made of it
        dot(0.5, 0.36, 0.13)
        d.polygon(p(0.5, 0.0, 0.64, 0.2, 0.62, 0.3, 0.38, 0.3, 0.36, 0.2), fill=255)
        for side in (-1, 1):
            q = lambda *xy: p(*[0.5 + side * v if i % 2 == 0 else v for i, v in enumerate(xy)])
            d.polygon(q(0.0, 0.5, 0.2, 0.5, 0.34, 0.3, 0.32, 0.46, 0.46, 0.4, 0.34, 0.66, 0.2, 0.68, 0.24, 0.98, 0.1, 0.86, 0.0, 0.98), fill=255)
    elif name == "lights_out":  # two eyes in a circle of nothing
        dot(0.5, 0.5, 0.47)
        dot(0.5, 0.5, 0.4, 0)
        for side in (-1, 1):
            q = lambda *xy: p(*[0.5 + side * v if i % 2 == 0 else v for i, v in enumerate(xy)])
            d.polygon(q(0.06, 0.56, 0.3, 0.38, 0.28, 0.52, 0.16, 0.6), fill=255)
    elif name == "stolen_hour":  # a clock with a bite out of it
        ring(0.5, 0.5, 0.45, w * 1.2)
        d.pieslice(p(0.5 - 0.36, 0.5 - 0.36, 0.5 + 0.36, 0.5 + 0.36), -90, 30, fill=255)
        d.line(p(0.5, 0.5, 0.5, 0.18), fill=255, width=int(w * 0.8))
        d.line(p(0.5, 0.5, 0.3, 0.64), fill=255, width=int(w * 0.8))
        dot(0.5, 0.5, 0.06)
    elif name == "full_deck":
        for turn, cx in ((-24, 0.3), (0, 0.5), (24, 0.7)):
            t = math.radians(turn)
            corners = [(cx + x * math.cos(t) - y * math.sin(t), 0.52 + abs(turn) * 0.003 + x * math.sin(t) + y * math.cos(t)) for x, y in ((-0.17, -0.34), (0.17, -0.34), (0.17, 0.34), (-0.17, 0.34))]
            flat = [v for c in corners for v in c]
            d.polygon(p(*flat), fill=255)
            d.line(p(*flat, *flat[:2]), fill=0, width=int(w * 0.6))
        d.polygon(p(0.5, 0.36, 0.6, 0.52, 0.5, 0.68, 0.4, 0.52), fill=0)
    elif name == "fire_eater":  # a flame with an eye in it, looking hard at something
        d.polygon(p(0.4, 0.02, 0.62, 0.26, 0.58, 0.36, 0.72, 0.28, 0.8, 0.58, 0.68, 0.86, 0.46, 0.98, 0.22, 0.9, 0.08, 0.66, 0.14, 0.4, 0.26, 0.5, 0.26, 0.26), fill=255)
        d.polygon(p(0.4, 0.5, 1.0, 0.42, 1.0, 0.78, 0.4, 0.7), fill=0)
        d.polygon(p(0.42, 0.56, 1.0, 0.5, 1.0, 0.7, 0.42, 0.64), fill=255)
        dot(0.38, 0.6, 0.13, 0)
        dot(0.38, 0.6, 0.075)
    elif name == "salt_circle":
        for k in range(22):
            cx, cy = at(k * 360 / 22, 0.42)
            dot(cx, cy, 0.045 if k % 2 else 0.032)
        dot(0.5, 0.32, 0.09)
        d.polygon(p(0.4, 0.44, 0.6, 0.44, 0.64, 0.76, 0.36, 0.76), fill=255)
    elif name == "bottled_spell":
        d.rounded_rectangle(p(0.2, 0.34, 0.8, 0.96), radius=s * 0.18, outline=255, width=w)
        d.rectangle(p(0.39, 0.1, 0.61, 0.38), outline=255, width=int(w * 0.9))
        d.rectangle(p(0.36, 0.02, 0.64, 0.14), fill=255)
        d.polygon(p(0.56, 0.44, 0.36, 0.68, 0.49, 0.68, 0.43, 0.88, 0.66, 0.62, 0.53, 0.62), fill=255)
    elif name == "true_name":
        d.polygon(p(0.04, 0.5, 0.26, 0.24, 0.96, 0.24, 0.96, 0.76, 0.26, 0.76), fill=255)
        dot(0.24, 0.5, 0.06, 0)
        d.line(p(0.4, 0.42, 0.84, 0.42), fill=0, width=int(w * 0.8))
        d.line(p(0.4, 0.6, 0.7, 0.6), fill=0, width=int(w * 0.8))
    elif name == "last_candle":
        d.rectangle(p(0.35, 0.48, 0.65, 0.9), fill=255)
        d.rectangle(p(0.18, 0.88, 0.82, 0.97), fill=255)
        d.polygon(p(0.5, 0.02, 0.62, 0.24, 0.58, 0.38, 0.42, 0.38, 0.38, 0.24), fill=255)
        dot(0.5, 0.29, 0.045, 0)
        d.line(p(0.58, 0.48, 0.58, 0.62), fill=0, width=int(w * 0.5))
    elif name == "wings_of_wax":
        for side in (-1, 1):
            for k in range(4):
                q = lambda *xy: p(*[0.5 + side * v if i % 2 == 0 else v for i, v in enumerate(xy)])
                d.polygon(q(0.05, 0.2 + k * 0.08, 0.48 - k * 0.07, 0.1 + k * 0.17, 0.42 - k * 0.07, 0.24 + k * 0.17, 0.05, 0.34 + k * 0.1), fill=255)
        d.polygon(p(0.5, 0.98, 0.42, 0.84, 0.5, 0.7, 0.58, 0.84), fill=255)
    elif name == "bad_penny":
        d.line(p(0.02, 0.6, 0.24, 0.94, 0.5, 0.56), fill=255, width=int(w * 0.8), joint="curve")
        dot(0.64, 0.36, 0.32)
        ring(0.64, 0.36, 0.22, w * 0.5, 0)
        d.rectangle(p(0.61, 0.24, 0.67, 0.48), fill=0)
    elif name == "spilt_ink":
        dot(0.46, 0.5, 0.27)
        for t, r, k in ((20, 0.36, 0.1), (75, 0.33, 0.08), (130, 0.35, 0.11), (195, 0.36, 0.09), (250, 0.36, 0.1), (310, 0.4, 0.08), (335, 0.5, 0.045)):
            cx, cy = at(t, r, 0.46, 0.5)
            d.line(p(0.46, 0.5, cx, cy), fill=255, width=int(w * 1.5))
            dot(cx, cy, k)
        dot(0.36, 0.4, 0.06, 0)
    elif name == "phoenix_rise":
        for side in (-1, 1):
            q = lambda *xy: p(*[0.5 + side * v if i % 2 == 0 else v for i, v in enumerate(xy)])
            d.polygon(q(0.04, 0.44, 0.2, 0.2, 0.48, 0.04, 0.44, 0.26, 0.4, 0.32, 0.38, 0.46, 0.3, 0.48, 0.24, 0.6, 0.06, 0.62), fill=255)
        d.polygon(p(0.5, 0.12, 0.6, 0.4, 0.56, 0.66, 0.68, 0.96, 0.5, 0.8, 0.32, 0.96, 0.44, 0.66, 0.4, 0.4), fill=255)
    elif name == "moon_chakram":
        dot(0.5, 0.5, 0.46)
        dot(0.62, 0.42, 0.36, 0)
        ring(0.66, 0.4, 0.17, w * 0.9)
    elif name == "tidebreaker":
        d.pieslice(p(0.02, 0.1, 0.92, 1.1), 180, 338, fill=255)
        d.ellipse(p(0.36, 0.34, 0.86, 0.84), fill=0)
        d.arc(p(0.5, 0.3, 0.84, 0.62), 150, 60, fill=255, width=w)
        d.rectangle(p(0.0, 0.8, 1.0, 0.95), fill=255)
    elif name == "will_o_wisps":
        for cx, cy, k in ((0.28, 0.66, 0.15), (0.72, 0.68, 0.13), (0.5, 0.32, 0.17)):
            dot(cx, cy, k)
            d.polygon(p(cx - k * 0.9, cy - k * 0.4, cx + k * 0.2, cy - k * 2.1, cx + k * 0.95, cy - k * 0.2), fill=255)
            dot(cx, cy + k * 0.1, k * 0.4, 0)
    elif name == "stone_form":
        d.polygon(p(0.26, 0.86, 0.3, 0.42, 0.7, 0.42, 0.74, 0.86), fill=255)
        dot(0.5, 0.26, 0.19)
        d.ellipse(p(0.42, 0.2, 0.58, 0.38), fill=0)
        d.rectangle(p(0.14, 0.86, 0.86, 0.97), fill=255)
        d.line(p(0.34, 0.5, 0.52, 0.6, 0.46, 0.74), fill=0, width=int(w * 0.6))
    elif name == "orbit_wards":
        dot(0.5, 0.5, 0.12)
        for t in (-90, 30, 150):
            cx, cy = at(t, 0.34)
            d.polygon(p(cx - 0.13, cy - 0.13, cx + 0.13, cy - 0.13, cx + 0.11, cy + 0.05, cx, cy + 0.17, cx - 0.11, cy + 0.05), fill=255)
    elif name == "golden_thread":
        d.line(p(0.06, 0.94, 0.3, 0.6, 0.44, 0.7, 0.72, 0.28), fill=255, width=int(w * 0.8), joint="curve")
        d.polygon(p(0.96, 0.04, 0.86, 0.4, 0.6, 0.2), fill=255)
    elif name == "trading_places":
        for flip in (0, 1):
            q = lambda *xy: p(*[1 - v if flip else v for v in xy])
            d.line(q(0.12, 0.32, 0.66, 0.32), fill=255, width=int(w * 1.5))
            d.polygon(q(0.92, 0.32, 0.62, 0.1, 0.62, 0.54), fill=255)
    elif name == "hush":
        d.ellipse(p(0.12, 0.12, 0.88, 0.88), outline=255, width=w)
        d.line(p(0.3, 0.62, 0.7, 0.62), fill=255, width=w)
        for k in range(4):
            d.line(p(0.34 + k * 0.105, 0.52, 0.34 + k * 0.105, 0.72), fill=255, width=int(w * 0.7))
        for e in (0.36, 0.64):
            d.line(p(e - 0.07, 0.36, e + 0.07, 0.36), fill=255, width=w)
    elif name == "thorn_circle":
        ring(0.5, 0.5, 0.32, w * 1.1)
        for k in range(10):
            (x0, y0), (x1, y1), (x2, y2) = at(k * 36 - 9, 0.3), at(k * 36 + 9, 0.3), at(k * 36 + 16, 0.49)
            d.polygon(p(x0, y0, x1, y1, x2, y2), fill=255)
    elif name == "damocles":
        d.line(p(0.5, 0.0, 0.5, 0.2), fill=255, width=int(w * 0.4))
        d.rectangle(p(0.46, 0.14, 0.54, 0.34), fill=255)
        d.rectangle(p(0.28, 0.32, 0.72, 0.4), fill=255)
        d.polygon(p(0.41, 0.4, 0.59, 0.4, 0.57, 0.82, 0.5, 0.98, 0.43, 0.82), fill=255)
    elif name == "thousand_hands":
        for cx, cy, k, f in ((0.24, 0.36, 0.62, 130), (0.76, 0.36, 0.62, 130), (0.5, 0.56, 1.0, 255)):
            d.rounded_rectangle(p(cx - 0.18 * k, cy, cx + 0.18 * k, cy + 0.34 * k), radius=s * 0.07 * k, fill=f)
            for j, top in enumerate((0.24, 0.36, 0.35, 0.22)):
                fx = cx + (-0.135 + j * 0.09) * k
                d.line(p(fx, cy + 0.1 * k, fx, cy - top * k), fill=f, width=int(w * 1.0 * k))
            d.line(p(cx + 0.14 * k, cy + 0.24 * k, cx + 0.32 * k, cy - 0.02 * k), fill=f, width=int(w * 1.1 * k))
    elif name == "counterspell":
        ring(0.5, 0.5, 0.42)
        d.polygon([(x * s, y * s) for x, y in (at(t, 0.3 if i % 2 == 0 else 0.12) for i, t in enumerate(range(-90, 270, 36)))], fill=255)
        d.line(p(0.14, 0.86, 0.86, 0.14), fill=0, width=int(w * 2.4))
        d.line(p(0.14, 0.86, 0.86, 0.14), fill=255, width=int(w * 1.1))
    elif name == "shadow_swim":
        d.ellipse(p(0.04, 0.62, 0.96, 0.94), fill=255)
        dot(0.5, 0.46, 0.2)
        d.rectangle(p(0.3, 0.46, 0.7, 0.72), fill=255)
        for e in (0.42, 0.58):
            d.ellipse(p(e - 0.05, 0.42, e + 0.05, 0.54), fill=0)
        d.arc(p(0.18, 0.68, 0.82, 0.88), 0, 180, fill=0, width=int(w * 0.6))
    elif name == "echo_of_pain":
        for k, f in ((0.46, 110), (0.33, 180), (0.2, 255)):
            ring(0.5, 0.5, k, w * 0.9, f)
        d.polygon(p(0.5, 0.36, 0.6, 0.5, 0.5, 0.64, 0.4, 0.5), fill=255)
    elif name in ("sympathy",):
        for cx, cy, k in ((0.28, 0.32, 0.8), (0.72, 0.62, 0.8)):
            r0 = 0.13 * k
            dot(cx - r0 * 0.9, cy, r0)
            dot(cx + r0 * 0.9, cy, r0)
            d.polygon(p(cx - r0 * 1.85, cy + r0 * 0.3, cx + r0 * 1.85, cy + r0 * 0.3, cx, cy + r0 * 2.7), fill=255)
        d.arc(p(0.12, 0.44, 0.72, 0.98), 60, 200, fill=255, width=int(w * 0.6))
        d.arc(p(0.3, 0.04, 0.9, 0.58), -120, 20, fill=255, width=int(w * 0.6))
    elif name == "upside_down":
        for cx, up in ((0.3, True), (0.7, False)):
            q = lambda *xy: p(*[v if i % 2 == 0 or up else 1 - v for i, v in enumerate(xy)])
            d.polygon(q(cx, 0.06, cx + 0.22, 0.38, cx + 0.09, 0.38, cx + 0.09, 0.94, cx - 0.09, 0.94, cx - 0.09, 0.38, cx - 0.22, 0.38), fill=255)
    elif name == "puppet_strings":
        d.line(p(0.14, 0.14, 0.86, 0.14), fill=255, width=int(w * 1.3))
        d.line(p(0.5, 0.02, 0.5, 0.26), fill=255, width=int(w * 1.3))
        dot(0.5, 0.52, 0.1)
        d.line(p(0.5, 0.58, 0.5, 0.76), fill=255, width=int(w * 1.4))
        d.line(p(0.2, 0.56, 0.5, 0.66, 0.8, 0.56), fill=255, width=w)
        d.line(p(0.34, 0.97, 0.5, 0.76, 0.66, 0.97), fill=255, width=w)
        for x0, x1 in ((0.16, 0.2), (0.84, 0.8)):
            d.line(p(x0, 0.14, x1, 0.56), fill=200, width=int(w * 0.35))
    elif name == "sanctuary":
        for t in range(-150, -29, 30):
            x1, y1 = at(t, 0.52, 0.5, 0.66)
            cx, cy = at(t, 0.28, 0.5, 0.66)
            a0, b0 = at(t + 90, 0.085, cx, cy)
            a1, b1 = at(t - 90, 0.085, cx, cy)
            d.polygon(p(0.5, 0.68, a0, b0, x1, y1, a1, b1), fill=255)
        d.arc(p(0.08, 0.5, 0.92, 0.94), 10, 170, fill=255, width=w)
    elif name == "shadow_hounds":
        d.polygon(p(0.3, 0.42, 0.24, 0.04, 0.46, 0.24, 0.62, 0.02, 0.66, 0.34, 0.96, 0.54, 0.94, 0.66, 0.66, 0.68, 0.9, 0.8, 0.82, 0.9, 0.5, 0.86, 0.22, 0.98, 0.1, 0.7), fill=255)
        d.polygon(p(0.5, 0.42, 0.64, 0.46, 0.52, 0.54), fill=0)
    elif name == "doorways":
        for cx in (0.24, 0.76):
            d.rounded_rectangle(p(cx - 0.2, 0.1, cx + 0.2, 1.2), radius=s * 0.2, outline=255, width=int(w * 1.1))
        d.rectangle(p(0.0, 0.92, 1.0, 1.0), fill=0)
        d.line(p(0.16, 0.56, 0.7, 0.56), fill=255, width=w)
        d.polygon(p(0.88, 0.56, 0.68, 0.42, 0.68, 0.7), fill=255)
    elif name == "starfall":
        for cx, cy, k in ((0.72, 0.72, 0.24), (0.3, 0.52, 0.17), (0.66, 0.24, 0.13)):
            d.polygon(p(cx - k * 0.5, cy - k * 0.2, cx - k * 1.8, cy - k * 2.1, cx + k * 0.1, cy - k * 0.6), fill=120)
            d.polygon([(x * s, y * s) for x, y in (at(t, k if i % 2 == 0 else k * 0.42, cx, cy) for i, t in enumerate(range(-90, 270, 36)))], fill=255)
    elif name == "unmaking":
        d.rectangle(p(0.0, 0.42, 1.0, 0.58), fill=255)
        dot(0.24, 0.5, 0.2)
        dot(0.24, 0.5, 0.1, 0)
        for k in range(5):
            d.rectangle(p(0.5 + k * 0.1, 0.3 - (k % 3) * 0.08, 0.55 + k * 0.1, 0.36 - (k % 3) * 0.08), fill=220)
            d.rectangle(p(0.48 + k * 0.1, 0.66 + (k % 2) * 0.1, 0.53 + k * 0.1, 0.72 + (k % 2) * 0.1), fill=220)
    elif name == "inner_sanctum":
        d.pieslice(p(0.06, 0.08, 0.94, 0.96), 180, 360, outline=255, width=w)
        d.rectangle(p(0.04, 0.5, 0.96, 0.58), fill=255)
        d.pieslice(p(0.06, 0.1, 0.94, 0.98), 0, 180, fill=120)
        d.polygon(p(0.22, 0.4, 0.5, 0.22, 0.78, 0.4, 0.5, 0.54), fill=255)
        dot(0.5, 0.38, 0.08, 0)
    elif name == "worldsplitter":
        d.polygon(p(0.5, 0.0, 0.62, 0.14, 0.58, 0.7, 0.42, 0.7, 0.38, 0.14), fill=255)
        d.rectangle(p(0.26, 0.68, 0.74, 0.75), fill=255)
        d.rectangle(p(0.46, 0.75, 0.54, 0.92), fill=255)
        for side in (-1, 1):
            d.polygon(p(0.5 + side * 0.14, 1.0, 0.5 + side * 0.5, 0.78, 0.5 + side * 0.44, 1.0), fill=170)
    elif name == "wild_hunt":
        d.arc(p(0.02, -0.3, 0.98, 0.82), 20, 165, fill=255, width=int(w * 2.2))
        d.polygon(p(0.78, 0.36, 1.0, 0.18, 0.98, 0.66, 0.84, 0.62), fill=255)
        for k in range(3):
            d.arc(p(0.3 + k * 0.1, 0.02 + k * 0.03, 0.62 + k * 0.1, 0.34 + k * 0.03), -60, 60, fill=200 - k * 40, width=int(w * 0.6))
    elif name == "death_knell":
        d.pieslice(p(0.2, 0.08, 0.8, 0.86), 180, 360, fill=255)
        d.polygon(p(0.2, 0.46, 0.8, 0.46, 0.94, 0.78, 0.06, 0.78), fill=255)
        dot(0.5, 0.86, 0.1)
        d.line(p(0.5, 0.2, 0.42, 0.38, 0.56, 0.52, 0.46, 0.76), fill=0, width=int(w * 0.6))
    elif name == "colossus":
        d.polygon(p(0.18, 0.2, 0.82, 0.2, 0.86, 0.6, 0.66, 0.96, 0.34, 0.96, 0.14, 0.6), fill=255)
        for side in (-1, 1):
            d.polygon(p(0.5 + side * 0.34, 0.26, 0.5 + side * 0.5, 0.0, 0.5 + side * 0.2, 0.2), fill=255)
            d.polygon(p(0.5 + side * 0.08, 0.5, 0.5 + side * 0.28, 0.4, 0.5 + side * 0.26, 0.52), fill=0)
        d.rectangle(p(0.36, 0.74, 0.64, 0.8), fill=0)
        d.line(p(0.5, 0.26, 0.5, 0.64), fill=0, width=int(w * 0.5))
    elif name == "standstill":
        d.rectangle(p(0.16, 0.02, 0.84, 0.13), fill=255)
        d.rectangle(p(0.16, 0.87, 0.84, 0.98), fill=255)
        d.polygon(p(0.24, 0.15, 0.76, 0.15, 0.54, 0.5, 0.76, 0.85, 0.24, 0.85, 0.46, 0.5), outline=255, width=int(w * 0.8))
        d.polygon(p(0.34, 0.8, 0.66, 0.8, 0.5, 0.62), fill=255)
        for y0 in (0.42, 0.5, 0.57):
            dot(0.5, y0, 0.025)
    elif name == "heavenfall":
        # Half a sun, and the other half on its way down.
        d.ellipse(p(0.4, 0.0, 0.98, 0.58), fill=255)
        d.line(p(0.3, 0.14, 0.62, 0.24, 0.6, 0.42, 0.86, 0.66), fill=0, width=int(w * 1.1))
        for x0, y0, k in ((0.34, 0.6, 0.12), (0.6, 0.78, 0.09), (0.14, 0.86, 0.1)):
            d.polygon(p(x0 - k, y0, x0 - k * 0.3, y0 - k, x0 + k, y0 - k * 0.5, x0 + k * 0.8, y0 + k * 0.7, x0 - k * 0.4, y0 + k), fill=255)
            d.line(p(x0 + k * 0.6, y0 - k * 0.9, x0 + k * 1.9, y0 - k * 2.5), fill=255, width=int(w * 0.55))


FORBIDDEN = ("flay", "blood_puppet", "black_mass", "devour", "last_rites")
HALLOWED = ("lance_of_dawn", "hand_of_grace", "stand_fast", "silent_prayer", "open_hands", "archangels_sword")
ULTIMATES = ("living_flame", "lights_out", "stolen_hour", "full_deck")


def icons():
    for name, colour in SPELLS.items():
        s = 256
        shape = Image.new("L", (s, s))
        inner = Image.new("L", (int(s * 0.74),) * 2)
        emblem(name, ImageDraw.Draw(inner), inner.width)
        shape.paste(inner, (int(s * 0.13),) * 2)
        glow = np.asarray(shape.filter(ImageFilter.GaussianBlur(22)), float) / 255
        mask = np.asarray(shape, float) / 255
        _, y, r, _ = grid(s)
        base = np.array(rgb(colour), float)
        back = np.array([20, 14, 32], float)[None, None] * (1.25 - 0.5 * r)[..., None] + base * (0.24 * np.clip(1 - r, 0, 1) + glow * 0.62)[..., None]
        fill = base * 0.55 + 255 * 0.45 - (y * 34)[..., None]
        image = back * (1 - mask[..., None]) + fill * mask[..., None]
        full = np.dstack([np.clip(image, 0, 255), np.full((s, s), 255)]).astype(np.uint8)
        icon = Image.fromarray(full).resize((32, 32), Image.LANCZOS)
        icon.save(out("textures/spell", name + ".png"))

        if name in RELICS or name in ULTIMATES or name in FORBIDDEN or name in HALLOWED:
            continue  # no scroll can hold these

        # Scroll: parchment with the spell's symbol pressed into it.
        scroll = Image.new("RGBA", (16, 16))
        paper, shadow, rod = (236, 219, 176), (189, 160, 110), (96, 60, 34)
        for yy in range(16):
            for xx in range(16):
                if 3 <= xx <= 12 and 3 <= yy <= 12:
                    scroll.putpixel((xx, yy), (*(shadow if xx in (3, 12) else lerp(paper, shadow, ((xx * 7 + yy * 13) % 5) / 14)), 255))
                if yy in (1, 2, 13, 14) and 2 <= xx <= 13:
                    scroll.putpixel((xx, yy), (*(shadow if yy in (2, 14) else paper), 255))
                if yy in (1, 2, 13, 14) and xx in (1, 14):
                    scroll.putpixel((xx, yy), (*rod, 255))
        small = shape.crop((33, 33, 223, 223)).resize((8, 8), Image.LANCZOS)
        ink = shade(rgb(colour), 0.62)
        for yy in range(8):
            for xx in range(8):
                v = small.getpixel((xx, yy)) / 255
                if v > 0.25:
                    under = scroll.getpixel((xx + 4, yy + 4))[:3]
                    scroll.putpixel((xx + 4, yy + 4), (*lerp(under, ink, min(1, v * 1.3)), 255))
        scroll.save(out("textures/item", "scroll_" + name + ".png"))
        item_model("scroll_" + name)

    rows = ["................", "..KKKKKKKKKKK...", ".KPPPPPPPPPPGK..", ".KPDDDDDDDDPGWK.", ".KPDgDDDDgDPGWK.", ".KPDDDCCDDDPGWK.", ".KPDDCLLCDDPGWK.",
            ".KPDCLWWLCDPGWK.", ".KPDCLWWLCDPGWK.", ".KPDDCLLCDDPGWK.", ".KPDDDCCDDDPGWK.", ".KPDgDDDDgDPGWK.", ".KPDDDDDDDDPGWK.", ".KPPPPPPPPPPGK..", "..KKKKKKKKKKK...", "................"]
    colours = dict(K=(26, 14, 34), P=(104, 60, 138), D=(66, 34, 94), G=(214, 166, 78), W=(236, 226, 200), C=(214, 166, 78), L=(120, 240, 222), g=(214, 166, 78))
    book = Image.new("RGBA", (16, 16))
    for yy, row in enumerate(rows):
        for xx, ch in enumerate(row):
            if ch in colours:
                book.putpixel((xx, yy), (*(colours[ch] if not (ch == "W" and 6 <= yy <= 9 and xx < 11) else (240, 255, 250)), 255))
    book.save(out("textures/item", "grimoire.png"))
    item_model("grimoire")
    big = Image.new("RGBA", (128, 128), (18, 12, 30, 255))
    big.alpha_composite(book.resize((112, 112), Image.NEAREST), (8, 8))
    big.save(out("icon.png"))


def schools():
    """The four schools: an emblem each, a set of robes each, and a pack of cards."""
    colours = dict(cinder=0xFF6A2A, shadow=0x8A6CFF, time=0xE6C060, street=0x4FD08A)
    for name, colour in colours.items():
        s = 256
        shape = Image.new("L", (s, s))
        d = ImageDraw.Draw(shape)

        def p(*xy):
            return [v * s for v in xy]

        # A shield, with the sign of the school cut out of it.
        d.polygon(p(0.5, 0.02, 0.92, 0.14, 0.9, 0.56, 0.72, 0.82, 0.5, 0.98, 0.28, 0.82, 0.1, 0.56, 0.08, 0.14), fill=255)
        d.polygon(p(0.5, 0.09, 0.85, 0.19, 0.83, 0.54, 0.67, 0.77, 0.5, 0.9, 0.33, 0.77, 0.17, 0.54, 0.15, 0.19), fill=70)
        if name == "cinder":
            d.polygon(p(0.48, 0.18, 0.64, 0.36, 0.61, 0.43, 0.71, 0.4, 0.73, 0.58, 0.62, 0.74, 0.48, 0.8, 0.33, 0.72, 0.27, 0.56, 0.33, 0.4, 0.4, 0.47, 0.4, 0.32), fill=255)
            d.polygon(p(0.5, 0.5, 0.58, 0.62, 0.55, 0.72, 0.45, 0.72, 0.42, 0.62), fill=70)
        elif name == "shadow":
            d.ellipse(p(0.26, 0.22, 0.74, 0.7), fill=255)
            d.ellipse(p(0.38, 0.16, 0.82, 0.6), fill=70)
            for x in (0.36, 0.5):
                d.ellipse(p(x - 0.03, 0.56, x + 0.03, 0.62), fill=70)
        elif name == "time":
            d.polygon(p(0.3, 0.2, 0.7, 0.2, 0.54, 0.48, 0.7, 0.76, 0.3, 0.76, 0.46, 0.48), fill=255)
            d.polygon(p(0.38, 0.27, 0.62, 0.27, 0.5, 0.42), fill=70)
            d.rectangle(p(0.26, 0.16, 0.74, 0.22), fill=255)
            d.rectangle(p(0.26, 0.74, 0.74, 0.8), fill=255)
        else:
            d.polygon(p(0.5, 0.17, 0.72, 0.46, 0.5, 0.78, 0.28, 0.46), fill=255)
            d.polygon(p(0.5, 0.29, 0.62, 0.46, 0.5, 0.64, 0.38, 0.46), fill=70)
        mask = np.asarray(shape, float) / 255
        glow = np.asarray(shape.filter(ImageFilter.GaussianBlur(14)), float) / 255
        base = np.array(rgb(colour), float)
        yy = np.linspace(0, 1, s)[:, None, None]
        fill = (base * 0.5 + 255 * 0.5 - yy * 60) * mask[..., None] + base * 0.18 * (1 - mask[..., None])
        alpha = np.clip(np.maximum((mask > 0.1) * 255.0, glow * 90), 0, 255)
        Image.fromarray(np.dstack([np.clip(fill, 0, 255), alpha]).astype(np.uint8)).resize((64, 64), Image.LANCZOS).save(out("textures/school", name + ".png"))

    looks = dict(  # cloth, lining, trim
        cinder=((126, 30, 22), (52, 14, 16), (255, 168, 60)),
        shadow=((44, 34, 72), (16, 12, 30), (150, 124, 255)),
        time=((226, 214, 184), (150, 126, 84), (222, 172, 66)),
        street=((104, 78, 50), (54, 40, 30), (92, 196, 128)))
    for name, (cloth, dark, trim) in looks.items():
        image = Image.new("RGBA", (64, 64))
        rng = random.Random(name)

        def box(u, v, w, h, d, painter):
            faces = dict(up=(u + d, v, w, d), down=(u + d + w, v, w, d), right=(u, v + d, d, h), front=(u + d, v + d, w, h), left=(u + d + w, v + d, d, h), back=(u + 2 * d + w, v + d, w, h))
            for face, (x, y, fw, fh) in faces.items():
                for px in range(fw):
                    for py in range(fh):
                        c = painter(face, px, py, fw, fh)
                        if c:
                            image.putpixel((x + px, y + py), (*[int(max(0, min(255, k))) for k in c], 255))

        def cloth_at(face, x, y, w, h):
            fold = 0.84 + 0.16 * math.sin(x * 2.1 + (1.3 if face == "back" else 0)) + rng.random() * 0.08
            return shade(lerp(cloth, dark, min(1, y / max(1, h - 1)) * 0.55), fold)

        def hood(face, x, y, w, h):
            if name in ("time", "street"):
                return None  # hoods are for people with something to hide
            if face == "front":
                if y == 0 or x in (0, 7) and y < 7:
                    return trim
                return None
            if face == "down":
                return None
            edge = x == (7 if face == "right" else 0) and face in ("left", "right")
            return trim if edge else cloth_at(face, x, y + 2, w, h + 4)

        def brim(face, x, y, w, h):  # a high collar, for those without a hood
            return None

        def coat(face, x, y, w, h):
            if face == "down":
                return None
            if face == "up":
                return cloth_at(face, x, 0, w, 12)
            if face == "front":
                if x in (3, 4):  # open down the front
                    if name == "street" and y in (2, 5, 8):
                        return trim
                    return None if y > 0 or name == "street" else trim
                if x in (2, 5):
                    return trim if name != "street" else shade(cloth, 0.7)
            if y in (7, 8):
                return shade(dark, 1.3) if y == 7 else (trim if (x + (face == "back")) % 3 == 0 else dark)
            if face == "back" and 1 <= y <= 6:
                # Their sign, between the shoulders.
                sign = dict(cinder=["...#....", "..##.#..", ".#####..", ".######.", ".##.###.", "..####.."], shadow=["..####..", ".##.....", "##......", "##......", ".##.....", "..####.."],
                            time=[".######.", "..####..", "...##...", "...##...", "..#..#..", ".######."], street=["...##...", "..####..", ".##..##.", ".##..##.", "..####..", "...##..."])[name][y - 1]
                if sign[x] == "#":
                    return trim
            return cloth_at(face, x, y, w, h)

        def arm(face, x, y, w, h):
            if face == "down" or y >= 11:
                return None
            if face == "up":
                return cloth_at(face, x, 0, w, 12)
            if y == 10:
                return trim
            if name == "cinder" and y in (1, 2):
                return trim if y == 2 else shade(cloth, 1.2)
            if name == "time" and y in (4,):
                return trim
            return cloth_at(face, x, y, w, h)

        def tails(face, x, y, w, h):
            if face in ("up", "down"):
                return None
            if face == "front" and x in (1, 2):
                return None if y > 1 else cloth_at(face, x, y, w, h)
            ragged = name == "shadow" and y >= 8 and (x * 5 + y * 3 + (face == "back") * 2) % 4 == 0
            if y > 9 or ragged:
                return None
            if y == 9:
                return trim
            return cloth_at(face, x, y + 3, w, h + 2)

        box(0, 0, 8, 8, 8, hood)
        box(16, 16, 8, 12, 4, coat)
        for u, v in ((40, 16), (32, 48)):
            box(u, v, 4, 12, 4, arm)
        for u, v in ((0, 16), (16, 48)):
            box(u, v, 4, 12, 4, tails)
        image.save(out("textures/entity/robes", name + ".png"))

    # Flames for somebody to be made of. It scrolls, so it has to join up with itself.
    n = 64
    yy, xx = np.mgrid[0:n, 0:n] / n * 2 * math.pi
    heat = sum(np.sin(a * xx + b * yy + c + 1.6 * np.sin(yy * d + c)) / e for a, b, c, d, e in ((1, 1, 0, 1, 1.6), (2, -1, 1.3, 2, 2), (3, 2, 4, 1, 2.6), (5, 3, 2.2, 3, 3.6), (4, -5, 5, 2, 4)))
    heat = np.clip((heat + 0.35) / 1.9, 0, 1)
    burn = np.dstack([np.clip(heat * 330, 0, 255), np.clip(heat ** 1.8 * 230, 0, 255), np.clip(heat ** 4 * 150, 0, 255), np.full((n, n), 255.0)])
    Image.fromarray(burn.astype(np.uint8)).save(out("textures/entity/robes", "burning.png"))

    # One side of a card with a sign on it, and the back that goes with it.
    for side in ("card", "card_back"):
        card = Image.new("RGBA", (24, 32))
        d = ImageDraw.Draw(card)
        d.rounded_rectangle([0, 0, 23, 31], radius=3, fill=(246, 242, 226, 255), outline=(40, 60, 48, 255))
        if side == "card":
            d.polygon([(12, 8), (18, 16), (12, 24), (6, 16)], fill=(196, 40, 52, 255))
            for x, y in ((4, 5), (19, 26)):
                d.polygon([(x, y - 3), (x + 2, y), (x, y + 3), (x - 2, y)], fill=(196, 40, 52, 255))
        else:
            d.rounded_rectangle([2, 2, 21, 29], radius=2, fill=(34, 110, 70, 255))
            for i in range(0, 20, 4):
                for j in range(0, 28, 4):
                    d.point([(3 + i, 3 + j), (4 + i, 4 + j), (5 + i, 5 + j) if i < 16 and j < 24 else (4 + i, 4 + j)], fill=(120, 214, 156, 255))
            d.polygon([(12, 10), (17, 16), (12, 22), (7, 16)], fill=(246, 242, 226, 255))
        card.save(out("textures/fx", side + ".png"))


def object_spells():
    """Salt on the floor, a blot, a pair of feathered wings, and a bottle with something in it."""
    rng = np.random.default_rng(11)
    n = 512
    y, x = np.mgrid[0:n, 0:n] / n * 2 - 1
    r, a = np.hypot(x, y), np.arctan2(y, x)
    # The line wanders a little, the way a poured one does.
    line = 0.917 + 0.012 * np.sin(a * 5) + 0.008 * np.sin(a * 13 + 1)
    chance = np.exp(-((r - line) / 0.03) ** 2) + 0.05 * np.exp(-((r - line) / 0.09) ** 2)
    coarse = np.kron(rng.random((n // 4, n // 4)), np.ones((4, 4)))
    alpha = (coarse < chance * 1.15) * (r < 1)
    tone = 214 + 41 * np.kron(rng.random((n // 4, n // 4)), np.ones((4, 4)))
    Image.fromarray(np.dstack([tone, tone, np.minimum(255, tone + 8), alpha * 255]).astype(np.uint8)).save(out("textures/fx", "salt.png"))

    n = 256
    big = Image.new("L", (n * 2, n * 2))
    d = ImageDraw.Draw(big)
    d.ellipse([n * 0.62, n * 0.62, n * 1.38, n * 1.38], fill=255)
    for k in range(17):
        t, reach = k * math.tau / 17 + rng.random() * 0.25, rng.uniform(0.42, 0.9)
        size = rng.uniform(0.035, 0.1) * n
        cx, cy = n + reach * n * math.cos(t), n + reach * n * math.sin(t)
        d.line([n, n, cx, cy], fill=255, width=int(size * 1.1))
        d.ellipse([cx - size, cy - size, cx + size, cy + size], fill=255)
    soft = np.asarray(big.filter(ImageFilter.GaussianBlur(9)), float) / 255
    alpha = np.clip((soft - 0.42) * 9, 0, 1)
    Image.fromarray(np.dstack([np.full((n * 2, n * 2, 3), 255), alpha * 255]).astype(np.uint8)).resize((n, n), Image.LANCZOS).save(out("textures/fx", "blot.png"))

    # Feathers, longest at the tip, laid over each other from the outside in. The shoulder is bottom left.
    wing = Image.new("RGBA", (64, 64))
    d = ImageDraw.Draw(wing)
    for row, (count, long, tint) in enumerate(((11, 50, (226, 217, 196)), (9, 34, (243, 236, 220)), (7, 20, (255, 251, 240)))):
        for k in range(count):
            q = k / (count - 1)
            angle = math.radians(82 - 88 * q - row * 3)
            sx, sy = 7 + q * 9 * (3 - row), 55 - 34 * math.sin(q * 1.9) * (3 - row) / 3
            size = long * (0.72 + 0.28 * math.sin(q * math.pi * 0.9))
            ex, ey = sx + math.cos(angle) * size * 0.8, sy + math.sin(angle) * size * 0.55 - q * 9
            nx, ny = -math.sin(angle) * 2.6, math.cos(angle) * 2.6
            mx, my = sx * 0.4 + ex * 0.6, sy * 0.4 + ey * 0.6
            shade_ = tuple(int(c * (0.88 + 0.12 * (k % 2))) for c in tint)
            d.polygon([(sx, sy), (mx + nx, my + ny), (ex, ey), (mx - nx, my - ny)], fill=(*shade_, 255), outline=(176, 160, 130, 255))
            d.line([(sx, sy), (ex, ey)], fill=(206, 190, 156, 255))
    d.line([(4, 57), (12, 36), (26, 22), (40, 17)], fill=(240, 190, 84, 255), width=4, joint="curve")  # the wax
    for cx, cy, h in ((12, 38, 6), (21, 27, 9), (33, 20, 5)):
        d.line([(cx, cy), (cx, cy + h)], fill=(250, 206, 104, 255), width=2)
    wing.save(out("textures/fx", "feather_wing.png"))

    rows = ["......KKKK......", "......KBBK......", ".......KK.......", "......KWGK......", "......KWGK......", ".....KWGGGK.....", "....KWGLLGGK....", "...KWGLYYLGGK...",
            "...KGLYWWYLGK...", "...KGLYWWWYLK...", "...KGGLYWYLGK...", "...KGGGLYLGGK...", "....KGGGLGGK....", ".....KKKKKK.....", "................", "................"]
    colours = dict(K=(52, 66, 82), B=(150, 104, 62), W=(255, 255, 255), G=(120, 176, 190), L=(108, 92, 226), Y=(188, 160, 255))
    bottle = Image.new("RGBA", (16, 16))
    for yy, row in enumerate(rows):
        for xx, ch in enumerate(row):
            if ch in colours:
                bottle.putpixel((xx, yy), (*colours[ch], 190 if ch == "G" else 255))
    bottle.save(out("textures/item", "bottled_spell.png"))
    item_model("bottled_spell")


def item_model(name):
    json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"projectmagus:item/{name}"}}, open(out("models/item", name + ".json"), "w"), indent="\t")
    json.dump({"model": {"type": "minecraft:model", "model": f"projectmagus:item/{name}"}}, open(out("items", name + ".json"), "w"), indent="\t")


# ---------------------------------------------------------------- the two duellists' skins

def skins():
    def make(name, cloth, dark, trim, skin, eye, details):
        image = Image.new("RGBA", (64, 64))
        rng = random.Random(name)

        def box(u, v, w, h, d, painter):
            faces = dict(up=(u + d, v, w, d), down=(u + d + w, v, w, d), right=(u, v + d, d, h), front=(u + d, v + d, w, h), left=(u + d + w, v + d, d, h), back=(u + 2 * d + w, v + d, w, h))
            for face, (x, y, fw, fh) in faces.items():
                for px in range(fw):
                    for py in range(fh):
                        c = painter(face, px, py, fw, fh)
                        if c:
                            image.putpixel((x + px, y + py), (*c, 255))

        def robe(amount=1.0):
            def paint(face, x, y, w, h):
                fold = 0.86 + 0.14 * math.sin(x * 2.2 + (1 if face == "back" else 0)) + rng.random() * 0.1
                return shade(lerp(cloth, dark, y / max(1, h - 1) * 0.65), fold * amount)
            return paint

        plain = robe()

        def head(face, x, y, w, h):
            if face == "front":
                if y >= 3:
                    if y in (4,) and x in (1, 2, 5, 6):
                        return eye
                    if y in (3, 5) and x in (1, 2, 5, 6):
                        return shade(skin, 0.45)
                    return details["face"](x, y, skin)
                return shade(skin, 0.4)
            return shade(dark, 0.8)

        def hood(face, x, y, w, h):
            if face == "front":
                if y <= 1 or x in (0, 7) or y == 2 and x in (1, 6):
                    return trim if (y == 1 and 1 <= x <= 6) or (x in (0, 7) and y > 1) else plain(face, x, y, w, h)
                return None
            if face == "down":
                return None
            return trim if face in ("left", "right") and (x == (7 if face == "right" else 0)) else plain(face, x, y, w, h)

        def torso(face, x, y, w, h):
            if face == "front":
                c = details["chest"](x, y, trim)
                if c:
                    return c
            if y == 8:
                return shade(trim, 0.7) if x % 3 else trim
            return plain(face, x, y, w, h)

        def coat(face, x, y, w, h):
            if face in ("up", "down"):
                return None
            if y <= 1:
                return trim if y == 1 else shade(cloth, 1.15)
            if y >= 9 and not (face == "front" and x in (3, 4)):
                return trim if y == 11 else plain(face, x, y, w, h)
            return None

        def sleeve(face, x, y, w, h):
            if y >= 10 or face == "down":
                return shade(skin, 0.95)
            return trim if y == 9 else plain(face, x, y, w, h)

        def cuff(face, x, y, w, h):
            if face in ("up", "down"):
                return None
            return details["arm"](x, y, trim, plain(face, x, y, w, h)) if y <= 3 else (shade(cloth, 1.2) if y in (7, 8) else trim if y == 9 else None)

        def leg(face, x, y, w, h):
            return shade(dark, 0.55 + rng.random() * 0.15) if y >= 8 else plain(face, x, y, w, h)

        def skirt(face, x, y, w, h):
            if face in ("up", "down") or y > 6:
                return None
            return trim if y == 6 else plain(face, x, y, w, h)

        box(0, 0, 8, 8, 8, head)
        box(32, 0, 8, 8, 8, hood)
        box(16, 16, 8, 12, 4, torso)
        box(16, 32, 8, 12, 4, coat)
        for u, v in ((40, 16), (32, 48)):
            box(u, v, 4, 12, 4, sleeve)
        for u, v in ((40, 32), (48, 48)):
            box(u, v, 4, 12, 4, cuff)
        for u, v in ((0, 16), (16, 48)):
            box(u, v, 4, 12, 4, leg)
        for u, v in ((0, 32), (0, 48)):
            box(u, v, 4, 12, 4, skirt)
        image.save(out("textures/entity/mage", name + ".png"))

    bolt = {(4, 2), (3, 3), (3, 4), (4, 4), (4, 5), (3, 6), (4, 3)}
    make("storm_caller", (44, 58, 104), (18, 22, 46), (112, 178, 255), (198, 158, 128), (170, 226, 255), dict(
        face=lambda x, y, s: shade(s, 0.86 if y < 6 else 0.72),
        chest=lambda x, y, t: (214, 238, 255) if (x, y) in bolt else None,
        arm=lambda x, y, t, c: t if (x + y) % 4 == 0 else c))
    ribs = {(x, y) for y in (2, 4, 6) for x in (1, 2, 5, 6)} | {(3, y) for y in range(1, 8)} | {(4, y) for y in range(1, 8)}
    make("bone_warden", (70, 62, 56), (30, 26, 28), (214, 204, 170), (222, 212, 184), (170, 255, 104), dict(
        face=lambda x, y, s: (34, 26, 28) if (y == 6 and x % 2 == 0) or (y == 5 and x in (3, 4)) else shade(s, 1.0 if y < 6 else 0.85),
        chest=lambda x, y, t: shade(t, 0.92) if (x, y) in ribs else None,
        arm=lambda x, y, t, c: t if y in (0, 2) else c))

    flame = {(3, 7), (4, 7), (2, 6), (5, 6), (3, 6), (4, 6), (2, 5), (5, 5), (3, 4), (5, 4), (4, 3), (4, 2)}
    make("ember_adept", (128, 38, 28), (52, 14, 18), (255, 158, 58), (150, 104, 76), (255, 190, 80), dict(
        face=lambda x, y, s: shade(s, 0.9 if y < 6 else 0.7),
        chest=lambda x, y, t: (255, 214, 120) if (x, y) in flame else None,
        arm=lambda x, y, t, c: t if y in (1, 2) and x % 2 == 0 else c))
    wave = {(x, y + (x in (2, 3, 6, 7))) for x in range(8) for y in (2, 5)}
    make("tide_sage", (34, 116, 112), (12, 46, 58), (226, 240, 232), (224, 184, 158), (120, 255, 226), dict(
        face=lambda x, y, s: (232, 238, 234) if y == 7 or (y == 6 and x in (0, 1, 6, 7)) else shade(s, 0.95),
        chest=lambda x, y, t: t if (x, y) in wave else None,
        arm=lambda x, y, t, c: t if y in (0, 4) else c))


def dark_arts():
    """Everything the dark arts need: a star in blood, a black circle, veins, eyes, horns, a knife and a shard."""
    # The circle. Seen from above, eight blocks across, with its points where the candles go.
    n = 512
    at = lambda x, y: ((x + 4) / 8 * n, (y + 4) / 8 * n)
    points = [at(x, y) for x, y in ((0, -3), (3, -1), (2, 2), (-2, 2), (-3, -1))]
    image = Image.new("L", (n, n))
    d = ImageDraw.Draw(image)
    rng = random.Random(66)
    for r, width in ((3.55, 9), (3.3, 4)):
        d.ellipse([*at(-r, -r), *at(r, r)], outline=255, width=width)
    for i in range(5):
        a, b = points[i], points[(i + 2) % 5]
        steps = [(a[0] + (b[0] - a[0]) * k / 14 + rng.uniform(-3, 3), a[1] + (b[1] - a[1]) * k / 14 + rng.uniform(-3, 3)) for k in range(15)]
        d.line(steps, fill=255, width=10, joint="curve")
    for i in range(18):
        a = i * math.pi / 9
        rune(d, *at(3.43 * math.cos(a), 3.43 * math.sin(a)), a, 13, rng, 4)
    for _ in range(70):  # drips
        a, r, k = rng.uniform(0, 6.3), rng.choice((3.5, 3.3, rng.uniform(0.3, 3))), rng.uniform(1.5, 5)
        x, y = at(r * math.cos(a), r * math.sin(a))
        d.ellipse([x - k, y - k, x + k, y + k], fill=255)
    wet = np.asarray(image.filter(ImageFilter.GaussianBlur(1.6)), float) / 255
    wet = smooth(0.28, 0.62, wet * (0.62 + 0.75 * fbm(n, 16, 7)))
    save_alpha("blood_circle", wet * (0.75 + 0.3 * fbm(n, 6, 3)))
    # The Black Mass: rings, spikes pointing in, and the cross the wrong way up.
    image = Image.new("L", (n, n))
    d = ImageDraw.Draw(image)
    c = n / 2
    for r, width in ((0.97, 7), (0.9, 3), (0.66, 5)):
        d.ellipse([c - r * c, c - r * c, c + r * c, c + r * c], outline=255, width=width)
    for i in range(24):
        a = i * math.pi / 12
        tip, wide = 0.69 if i % 2 else 0.74, 0.05
        d.polygon([(c + math.cos(a) * tip * c, c + math.sin(a) * tip * c), (c + math.cos(a - wide) * 0.9 * c, c + math.sin(a - wide) * 0.9 * c), (c + math.cos(a + wide) * 0.9 * c, c + math.sin(a + wide) * 0.9 * c)], fill=255)
    d.rectangle([c - 12, c - 0.6 * c, c + 12, c + 0.6 * c], fill=255)
    d.rectangle([c - 0.34 * c, c + 0.2 * c, c + 0.34 * c, c + 0.2 * c + 24], fill=255)
    sharp = np.asarray(image.resize((256, 256), Image.LANCZOS), float) / 255
    bloom = np.asarray(image.resize((256, 256), Image.LANCZOS).filter(ImageFilter.GaussianBlur(6)), float) / 255
    save_alpha("mandala_infernal", sharp + bloom * 0.7)

    # Veins, by how far gone they are. They start at the hands and climb.
    for stage in (1, 2, 3):
        dark, lit = Image.new("RGBA", (64, 64)), Image.new("RGBA", (64, 64))
        rng = random.Random(13)

        def crawl(x0, y0, w, h, start, count, length):
            for _ in range(count):
                x, y = rng.randrange(w), start
                for step in range(length):
                    px, py = x0 + x % w, y0 + y
                    if 0 <= y < h:
                        dark.putpixel((px, py), (30, 4, 12, 235))
                        if rng.random() < 0.16 + 0.08 * stage:
                            lit.putpixel((px, py), (120 + rng.randrange(70), 12, 18, 255))
                    y -= 1 if rng.random() < 0.72 else 0
                    x += rng.choice((-1, 0, 0, 1))
        for u, v in ((40, 20), (32, 52)):  # arms, all the way round
            crawl(u, v, 16, 12, 11, 2 + stage, 6 + stage * 3)
        if stage >= 2:
            crawl(16, 20, 24, 12, 11, 1 + stage * 2, 7 + stage * 2)
        if stage >= 3:
            crawl(0, 20, 16, 12, 9, 3, 8)
            crawl(16, 52, 16, 12, 9, 3, 8)
            crawl(0, 8, 32, 8, 7, 6, 4)
        if stage >= 2:
            for x in (9, 10, 13, 14):
                lit.putpixel((x, 12), (255, 70 if stage == 2 else 180, 40, 255))
                if stage == 3:
                    lit.putpixel((x, 11), (190, 20, 20, 255))
        dark.save(out("textures/entity/corruption", f"veins_{stage}.png"))
        lit.save(out("textures/entity/corruption", f"glow_{stage}.png"))
    horn = Image.new("RGBA", (32, 32))
    for y in range(32):
        for x in range(32):
            k = 0.7 + 0.3 * ((y // 2) % 2) + rng.uniform(-0.08, 0.08)
            horn.putpixel((x, y), (*shade((74, 50, 48), k), 255))
    horn.save(out("textures/entity/corruption", "horns.png"))

    ink = dict(k=(24, 16, 20), g=(150, 108, 52), G=(214, 170, 84), s=(120, 122, 134), S=(206, 210, 222), r=(150, 14, 24), R=(226, 40, 44), d=(74, 6, 18), h=(255, 126, 90), w=(255, 214, 180))
    rows = dict(
        ritual_knife=["..............SS", ".............SSs", "............SRs.", "...........SRs..", "..........SSr...", ".........SRs....", "........SSr.....", "..g....SSs......",
                      "..Gg..SRs.......", "...GgSSr........", "....GGs.........", "...kkGg.........", "..kRk.Gg........", ".kkk...Gg.......", "kGk.............", "kk.............."],
        hell_shard=["................", ".........w......", "........wh......", ".......whR......", "......whRRr.....", "......hRRrr..w..", ".....whRRrd.wh..", ".....hRRRrd.hR..",
                    ".w...hRRrrdwRr..", ".hw.whRRrrdhRr..", ".Rh.hRRRrdhRrd..", ".rRhhRRrrdRRrd..", "..rRRRRrddRrd...", "..drRRrrdRrdd...", "...ddrrddrdd....", "................"])
    for name, lines in rows.items():
        item = Image.new("RGBA", (16, 16))
        for y, row in enumerate(lines):
            for x, ch in enumerate(row):
                if ch != ".":
                    item.putpixel((x, y), (*ink[ch], 255))
        item.save(out("textures/item", name + ".png"))
        item_model(name)

    # Three bodies with nobody in them.
    def body(name, painter):
        image = Image.new("RGBA", (64, 64))
        rng = random.Random(name)
        for part, u, v, w, h, dd in (("head", 0, 0, 8, 8, 8), ("body", 16, 16, 8, 12, 4), ("arm", 40, 16, 4, 12, 4), ("arm", 32, 48, 4, 12, 4), ("leg", 0, 16, 4, 12, 4), ("leg", 16, 48, 4, 12, 4)):
            for face, (x, y, fw, fh) in dict(up=(u + dd, v, w, dd), down=(u + dd + w, v, w, dd), right=(u, v + dd, dd, h), front=(u + dd, v + dd, w, h), left=(u + dd + w, v + dd, dd, h), back=(u + 2 * dd + w, v + dd, w, h)).items():
                for px in range(fw):
                    for py in range(fh):
                        image.putpixel((x + px, y + py), tuple(int(max(0, min(255, k))) for k in painter(part, face, px, py, fw, fh, rng)))
        image.save(out("textures/entity/mage", name + ".png"))

    def shadow(part, face, x, y, w, h, rng):
        if part == "head" and face == "front" and y == 4 and x in (1, 2, 5, 6):
            return (190, 150, 255, 255)
        k = rng.uniform(4, 16)
        return (k, k * 0.8, k * 1.7, 235)

    def ghost(part, face, x, y, w, h, rng):
        if part == "head" and face == "front" and (y in (3, 4) and x in (1, 2, 5, 6) or y in (6, 7) and x in (3, 4)):
            return (20, 50, 70, 230)
        k = rng.uniform(0.85, 1.05) * (1 - 0.25 * y / h)
        fade = 190 if part != "leg" else 190 - 150 * y / h
        return (150 * k, 220 * k, 236 * k, fade)

    def dead(part, face, x, y, w, h, rng):
        k = rng.uniform(0.75, 1.1)
        if part == "head" and face == "front":
            if y in (3, 4) and x in (1, 2, 5, 6):
                return (255, 60, 40, 255) if y == 4 and x in (2, 5) else (20, 8, 10, 255)
            if y == 6 and 1 <= x <= 6:
                return (220, 206, 180, 255) if x % 2 else (30, 8, 12, 255)
        if part in ("body", "leg") and (y + (x * 5) % 3 < 9):
            return (54 * k, 40 * k, 44 * k, 255) if (x + y) % 7 else (110 * k, 20 * k, 26 * k, 255)
        if (x * 3 + y * 5 + len(face)) % 11 == 0:
            return (120 * k, 24 * k, 28 * k, 255)
        return (136 * k, 132 * k, 112 * k, 255)

    body("second_shadow", shadow)
    body("flayed_soul", ghost)
    body("thrall", dead)


def straw_dummy():
    """The training dummy as something with arms and legs, for the 2D practice stage: sacking, rope and a painted target."""
    image = Image.new("RGBA", (64, 64))
    rng = random.Random("straw_dummy")
    sack, seam, straw, rope, red, white = (198, 164, 110), (140, 106, 66), (228, 196, 96), (112, 78, 46), (190, 58, 48), (236, 226, 204)

    def box(u, v, w, h, d, part):
        faces = dict(up=(u + d, v, w, d), down=(u + d + w, v, w, d), right=(u, v + d, d, h), front=(u + d, v + d, w, h), left=(u + d + w, v + d, d, h), back=(u + 2 * d + w, v + d, w, h))
        for face, (x, y, fw, fh) in faces.items():
            for px in range(fw):
                for py in range(fh):
                    weave = 0.93 + 0.07 * ((px + py) % 2) + rng.random() * 0.08 - 0.12 * py / fh
                    c = shade(sack, weave)
                    side = face not in ("up", "down")
                    if part == "head" and side:
                        if py == fh - 1:
                            c = rope
                        elif face == "front" and ((px, py) in ((1, 2), (2, 3), (1, 4), (2, 2), (1, 3), (2, 4)) and (px + py) % 2 == 1 or (px, py) in ((5, 2), (6, 3), (5, 4), (6, 2), (5, 3), (6, 4)) and (px + py) % 2 == 1):
                            c = (52, 36, 30)
                        elif face == "front" and py == 6 and 1 <= px <= 6:
                            c = (52, 36, 30) if px % 2 else seam
                        elif px == 0 and face in ("left", "right", "back"):
                            c = shade(seam, weave)
                    elif part == "head" and face == "up":
                        c = shade(straw, 0.8 + rng.random() * 0.35) if 2 <= px <= 5 and 2 <= py <= 5 else c
                    elif part == "body" and side:
                        if py in (9,):
                            c = shade(rope, 0.9 + 0.3 * (px % 2))
                        elif face == "front":
                            r = ((px - 3.5) ** 2 + (py - 4) ** 2) ** 0.5
                            c = shade(red if r < 1.2 else white if r < 2.4 else red, weave) if r < 3.6 else c
                        elif face == "back" and px in (3, 4) and py < 9:
                            c = shade(seam, weave) if py % 2 else c
                    elif part == "limb":
                        if side and py in (4, fh - 3):
                            c = shade(rope, 0.9 + 0.3 * (px % 2))
                        elif side and py > fh - 3 or face == "down":
                            c = shade(straw, 0.75 + rng.random() * 0.4)
                    image.putpixel((x + px, y + py), (*[max(0, min(255, int(v))) for v in c[:3]], 255))

    box(0, 0, 8, 8, 8, "head")
    box(16, 16, 8, 12, 4, "body")
    for u, v in ((40, 16), (32, 48), (0, 16), (16, 48)):
        box(u, v, 4, 12, 4, "limb")
    image.save(out("textures/entity/mage", "straw_dummy.png"))


if __name__ == "__main__":
    os.makedirs(BB, exist_ok=True)
    for build in (skull, soul, aegis, ice_fang, chain, light_fist, titan_fist, blade, dragon, grave_hand, raven, hound, statue, huntsman, great_bell, hourglass, training_dummy, colossus, noctharoth, arch_duke, michael, damned, soul_totems, great_eye, corona, black_effigy, sky_shards, relics, stones, ranks, vows, effects, particles, icons, skins, dark_arts, straw_dummy):
        build()
    import gloam_art
    import wear_art
    import crossing_art
    import kiln_art
    kiln_art.build()
    gloam_art.build()
    wear_art.build()
    crossing_art.build()
    import hour_art
    hour_art.build()
    print("art done")
