"""Writes the empty 30x10x20 stone-floored arena the game tests run in. Run from the project root: python tools/test_arena.py"""
import gzip, os, struct

SIZE = (30, 10, 20)


def name(text):
    raw = text.encode()
    return struct.pack(">H", len(raw)) + raw


def tag(kind, key, payload):
    return bytes([kind]) + name(key) + payload


def int_list(values):
    return bytes([3]) + struct.pack(">i", len(values)) + b"".join(struct.pack(">i", v) for v in values)


def compound_list(items):
    return bytes([10]) + struct.pack(">i", len(items)) + b"".join(items) if items else bytes([0]) + struct.pack(">i", 0)


blocks = [tag(9, "pos", int_list((x, y, z))) + tag(3, "state", struct.pack(">i", 1 if y == 0 else 0)) + b"\0"
          for x in range(SIZE[0]) for y in range(SIZE[1]) for z in range(SIZE[2])]
palette = [tag(8, "Name", name("minecraft:air")) + b"\0", tag(8, "Name", name("minecraft:smooth_stone")) + b"\0"]
root = (bytes([10]) + name("") + tag(3, "DataVersion", struct.pack(">i", 5023)) + tag(9, "size", int_list(SIZE))
        + tag(9, "palette", compound_list(palette)) + tag(9, "blocks", compound_list(blocks)) + tag(9, "entities", compound_list([])) + b"\0")
path = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src/gametest/resources/data/projectmagus-test/structure/arena.nbt")
os.makedirs(os.path.dirname(path), exist_ok=True)
with gzip.open(path, "wb") as f:
    f.write(root)
