"""Builds every player animation. Run from the project root: python tools/animations.py

Written in ticks (20 a second) so they line up with the timings in Spell.java.
How the numbers behave, for all limbs:
  arm/leg x: negative swings it forwards and up, positive swings it back
  arm z:     positive lifts the right arm sideways, negative lifts the left
  body x:    positive leans the whole player forwards, negative leans back
  body pos:  [right, up, back] in pixels, so a negative last number moves forwards
  bend:      elbows and knees, in degrees
"""
import json, os, importlib.util

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src/main/resources/assets/projectmagus/player_animations/magus.json")

BONES = dict(b="body", t="torso", h="head", ra="right_arm", la="left_arm", rl="right_leg", ll="left_leg")
ANIMS = {}


def anim(name, length, keys, loop=None, hold=False):
    """keys: list of (tick, easing, {bone: [x, y, z] or dict(r=rotation, p=position, b=bend, s=scale)})"""
    bones = {}
    for tick, ease, pose in keys:
        time = str(round(tick / 20, 4))
        for short, value in pose.items():
            if not isinstance(value, dict):
                value = dict(r=value)
            if short in ("ra", "la") and "r" in value:
                # Minecraft's arms barely clear the head, so lift the shoulder when they go overhead.
                x, y, z = value["r"]
                raised = min(1, max(0, (-x - 120) / 40))
                side = 1 if short == "ra" else -1
                value = dict(value, r=[x, y, side * max(side * z, 24 * raised) if raised else z], p=[0, 3.5 * raised, 0])
            bone = bones.setdefault(BONES[short], {})
            for channel, key in (("rotation", "r"), ("position", "p"), ("scale", "s")):
                if key in value:
                    bone.setdefault(channel, {})[time] = dict(vector=[float(v) for v in value[key]], easing="ease" + ease if ease != "linear" else ease)
            if "b" in value:
                bone.setdefault("bend", {})[time] = dict(value=float(value["b"]), easing="ease" + ease if ease != "linear" else ease)
    entry = dict(animation_length=length / 20, bones=bones)
    if loop is not None:
        entry["loop"] = True
        entry["loopTick"] = loop / 20
    elif hold:
        entry["loop"] = "hold_on_last_frame"
    ANIMS[name] = entry


REST = dict(b=dict(r=[0, 0, 0], p=[0, 0, 0]), t=dict(r=[0, 0, 0], b=0), h=[0, 0, 0], ra=dict(r=[0, 0, 0], b=0), la=dict(r=[0, 0, 0], b=0),
            rl=dict(r=[0, 0, 0], p=[0, 0, 0], b=0), ll=dict(r=[0, 0, 0], p=[0, 0, 0], b=0))


def legs(crouch, spread=0, lead=0):
    """A planted stance: knees bend by `crouch` degrees and the feet stay on the floor."""
    return dict(rl=dict(r=[-crouch + lead, 0, spread], b=crouch * 1.6), ll=dict(r=[-crouch - lead, 0, -spread], b=crouch * 1.6))


# Side-on duelling stance, breathing.
anim("stance", 60, [
    (0, "outquad", dict(b=dict(r=[0, 0, 0], p=[0, 0, 0]), ra=dict(r=[0, 0, 0], b=0), la=dict(r=[0, 0, 0], b=0), **legs(0))),
    (6, "outback", dict(b=dict(r=[6, 24, 0], p=[0, -1.4, 0]), h=[-4, -24, 0], ra=dict(r=[-62, -18, 8], b=-52), la=dict(r=[-34, 26, -22], b=-64), **legs(17, 7, 9))),
    (24, "inoutsine", dict(b=dict(r=[7, 24, 0], p=[0, -1.9, 0]), h=[-4, -24, 0], ra=dict(r=[-58, -18, 9], b=-56), la=dict(r=[-31, 26, -24], b=-68), **legs(20, 7, 9))),
    (42, "inoutsine", dict(b=dict(r=[6, 24, 0], p=[0, -1.4, 0]), h=[-4, -24, 0], ra=dict(r=[-62, -18, 8], b=-52), la=dict(r=[-34, 26, -22], b=-64), **legs(17, 7, 9))),
    (60, "inoutsine", dict(b=dict(r=[7, 24, 0], p=[0, -1.9, 0]), h=[-4, -24, 0], ra=dict(r=[-58, -18, 9], b=-56), la=dict(r=[-31, 26, -24], b=-68), **legs(20, 7, 9))),
], loop=24)

# Scoop the dead up out of the ground, hold them overhead, hurl them forwards.
anim("soul_swarm", 46, [
    (0, "linear", REST),
    (5, "outcubic", dict(b=dict(r=[30, 0, 0], p=[0, -3.5, 0]), h=[-8, 0, 0], ra=dict(r=[-22, 0, 24], b=-20), la=dict(r=[-22, 0, -24], b=-20), **legs(34, 9))),
    (16, "inoutcubic", dict(b=dict(r=[-13, 0, 0], p=[0, 1.6, 0]), h=[-24, 0, 0], ra=dict(r=[-22, 0, 142], b=-34), la=dict(r=[-22, 0, -142], b=-34), **legs(3, 7))),
    (19, "outsine", dict(b=dict(r=[-19, 0, 0], p=[0, 2.0, 0]), h=[-26, 0, 0], ra=dict(r=[-10, 0, 158], b=-48), la=dict(r=[-10, 0, -158], b=-48), **legs(2, 7))),
    (22, "outexpo", dict(b=dict(r=[21, 0, 0], p=[0, -2.2, -3]), h=[-19, 0, 0], ra=dict(r=[-88, -12, 6], b=0), la=dict(r=[-88, 12, -6], b=0), **legs(24, 6, 24))),
    (27, "inoutsine", dict(ra=dict(r=[-96, -22, 6], b=-8), la=dict(r=[-80, 22, -6], b=-8))),
    (32, "inoutsine", dict(ra=dict(r=[-82, -14, 6], b=0), la=dict(r=[-96, 14, -6], b=0))),
    (37, "inoutsine", dict(b=dict(r=[19, 0, 0], p=[0, -2, -3]), h=[-17, 0, 0], ra=dict(r=[-90, -18, 6], b=-6), la=dict(r=[-88, 18, -6], b=-6), **legs(22, 6, 22))),
    (46, "inoutquad", REST),
])

# Both fists drive into the floor and the skulls answer.
anim("ossuary_wall", 30, [
    (0, "linear", REST),
    (1.5, "outquad", dict(b=dict(r=[-10, 0, 0], p=[0, 1, 0]), ra=dict(r=[-172, 0, 10], b=-7), la=dict(r=[-172, 0, -10], b=-7), **legs(6, 5))),
    (3.5, "inexpo", dict(b=dict(r=[44, 0, 0], p=[0, -6.5, -2]), h=[-32, 0, 0], ra=dict(r=[-66, -10, 12], b=0), la=dict(r=[-66, 10, -12], b=0), **legs(58, 12, 14))),
    (12, "inoutsine", dict(b=dict(r=[38, 0, 0], p=[0, -5.6, -2]), h=[-30, 0, 0], ra=dict(r=[-74, -10, 14], b=-12), la=dict(r=[-74, 10, -14], b=-12), **legs(52, 12, 14))),
    (17, "outback", dict(b=dict(r=[8, 0, 0], p=[0, -2, 0]), h=[-6, 0, 0], ra=dict(r=[-88, 14, 0], b=-20), la=dict(r=[-88, -14, 0], b=-20), **legs(22, 9, 8))),
    (23, "inoutsine", dict(b=dict(r=[9, 0, 0], p=[0, -2.2, 0]), ra=dict(r=[-84, 14, 0], b=-26), la=dict(r=[-84, -14, 0], b=-26))),
    (30, "inoutquad", REST),
])

# Coil, spring, hang in the sky with both arms full of lightning, then tear it down.
anim("skybreaker", 58, [
    (0, "linear", REST),
    (7, "outcubic", dict(b=dict(r=[32, 0, 0], p=[0, -6, 0]), h=[-26, 0, 0], ra=dict(r=[52, 0, 18], b=-14), la=dict(r=[52, 0, -18], b=-14), **legs(56, 8))),
    (10, "outexpo", dict(b=dict(r=[-6, 0, 0], p=[0, 2, 0]), h=[-30, 0, 0], ra=dict(r=[-178, 0, 6], b=0), la=dict(r=[18, 0, -26], b=-10), rl=dict(r=[14, 0, 3], b=18), ll=dict(r=[-34, 0, -3], b=78))),
    (19, "inoutquad", dict(b=dict(r=[-12, 0, 0], p=[0, 2, 0]), h=[-22, 0, 0], ra=dict(r=[-150, 0, 34], b=-6), la=dict(r=[-150, 0, -34], b=-6), rl=dict(r=[12, 0, 5], b=34), ll=dict(r=[-22, 0, -5], b=62))),
    (28, "inoutsine", dict(b=dict(r=[-16, 0, 0], p=[0, 3, 0]), h=[-12, 0, 0], ra=dict(r=[-164, 0, 22], b=-3), la=dict(r=[-164, 0, -22], b=-3), rl=dict(r=[18, 0, 5], b=42), ll=dict(r=[-16, 0, -5], b=54))),
    (34, "outsine", dict(b=dict(r=[-26, 0, 0], p=[0, 3.5, 1]), h=[0, 0, 0], ra=dict(r=[-196, 0, 14], b=-7), la=dict(r=[-196, 0, -14], b=-7), rl=dict(r=[30, 0, 5], b=62), ll=dict(r=[6, 0, -5], b=74))),
    (37, "outexpo", dict(b=dict(r=[34, 0, 0], p=[0, 1, -2]), h=[-10, 0, 0], ra=dict(r=[-38, 0, 14], b=0), la=dict(r=[-38, 0, -14], b=0), rl=dict(r=[-30, 0, 5], b=54), ll=dict(r=[-54, 0, -5], b=84))),
    (48, "inoutsine", dict(b=dict(r=[22, 0, 0], p=[0, 1, -1]), h=[-8, 0, 0], ra=dict(r=[-24, 0, 34], b=-20), la=dict(r=[-24, 0, -34], b=-20), rl=dict(r=[-14, 0, 5], b=34), ll=dict(r=[-30, 0, -5], b=48))),
    (58, "inoutquad", REST),
])

# Shield up: the whole body braces underneath it.
anim("zenith_aegis", 44, [
    (0, "linear", REST),
    (3, "outback", dict(b=dict(r=[-6, 0, 0], p=[0, -2.6, 0]), h=[-34, 0, 0], ra=dict(r=[-172, 0, 16], b=-6), la=dict(r=[-172, 0, -16], b=-6), **legs(26, 14, 10))),
    (12, "inoutsine", dict(b=dict(r=[-5, 0, 0], p=[0, -3.0, 0]), h=[-32, 0, 0], ra=dict(r=[-170, 0, 17], b=-7), la=dict(r=[-170, 0, -17], b=-7), **legs(29, 14, 10))),
    (22, "inoutsine", dict(b=dict(r=[-6, 0, 0], p=[0, -2.6, 0]), h=[-34, 0, 0], ra=dict(r=[-172, 0, 16], b=-6), la=dict(r=[-172, 0, -16], b=-6), **legs(26, 14, 10))),
    (36, "inoutsine", dict(b=dict(r=[-5, 0, 0], p=[0, -3.0, 0]), h=[-32, 0, 0], ra=dict(r=[-170, 0, 17], b=-7), la=dict(r=[-170, 0, -17], b=-7), **legs(29, 14, 10))),
    (44, "inoutquad", REST),
])

# The bolt lands on the shield and drives them to one knee.
anim("aegis_brace", 30, [
    (0, "linear", dict(b=dict(r=[-6, 0, 0], p=[0, -2.6, 0]), h=[-34, 0, 0], ra=dict(r=[-172, 0, 16], b=-6), la=dict(r=[-172, 0, -16], b=-6), **legs(26, 14, 10))),
    (2, "outexpo", dict(b=dict(r=[14, 0, 0], p=[0, -7, 0]), h=[-26, 0, 0], ra=dict(r=[-172, 0, 20], b=-26), la=dict(r=[-172, 0, -20], b=-26), rl=dict(r=[-14, 0, 8], b=104), ll=dict(r=[-82, 0, -8], b=96))),
    (6, "inoutsine", dict(b=dict(r=[12, 3, 0], p=[0.5, -6.6, 0]), ra=dict(r=[-176, 0, 23], b=-15), la=dict(r=[-176, 0, -23], b=-15))),
    (10, "inoutsine", dict(b=dict(r=[13, -3, 0], p=[-0.5, -6.8, 0]), ra=dict(r=[-172, 0, 20], b=-26), la=dict(r=[-172, 0, -20], b=-26))),
    (20, "outback", dict(b=dict(r=[-10, 0, 0], p=[0, -1.4, 0]), h=[-30, 0, 0], ra=dict(r=[-174, 0, 14], b=-10), la=dict(r=[-174, 0, -14], b=-10), **legs(18, 14, 12))),
    (30, "inoutquad", REST),
])

# Slice the air open, fold through it, and arrive feet first.
anim("rift_strike", 42, [
    (0, "linear", REST),
    (4, "outback", dict(b=dict(r=[-4, -34, 0], p=[0, 0, 0]), h=[0, 30, 0], ra=dict(r=[-150, 0, 40], b=-30), la=dict(r=[-10, 0, -20], b=-30), **legs(10, 6))),
    (7, "inexpo", dict(b=dict(r=[14, 38, 0], p=[0, -1, 0]), h=[0, -30, 0], ra=dict(r=[-40, -40, -10], b=0), la=dict(r=[24, 0, -30], b=-20), **legs(18, 6, 10))),
    (11.5, "inquad", dict(b=dict(r=[60, 60, 0], p=[0, 0, -4], s=[0.55, 0.55, 0.55]), ra=dict(r=[-60, 0, 0], b=-90), la=dict(r=[-60, 0, 0], b=-90), rl=dict(r=[-90, 0, 0], b=110), ll=dict(r=[-90, 0, 0], b=110))),
    (12, "linear", dict(b=dict(r=[-62, 0, 0], p=[0, 4, 0], s=[1, 1, 1]), h=[44, 0, 0], ra=dict(r=[40, 0, 50], b=-30), la=dict(r=[40, 0, -50], b=-30), rl=dict(r=[-74, 0, 2], b=112), ll=dict(r=[-74, 0, -2], b=112))),
    (14, "outexpo", dict(b=dict(r=[-84, 0, 0], p=[0, 5, -4]), h=[52, 0, 0], ra=dict(r=[28, 0, 74], b=0), la=dict(r=[28, 0, -74], b=0), rl=dict(r=[-7, 0, 2], b=0), ll=dict(r=[-7, 0, -2], b=0))),
    (18, "outquad", dict(b=dict(r=[-88, 0, 0], p=[0, 5, -3]), h=[46, 0, 0], ra=dict(r=[14, 0, 88], b=0), la=dict(r=[14, 0, -88], b=0), rl=dict(r=[-3, 0, 2], b=4), ll=dict(r=[-3, 0, -2], b=4))),
    (24, "inquad", dict(b=dict(r=[-205, 0, 0], p=[0, 6, 0]), h=[20, 0, 0], ra=dict(r=[-50, 0, 30], b=-70), la=dict(r=[-50, 0, -30], b=-70), rl=dict(r=[-104, 0, 0], b=118), ll=dict(r=[-104, 0, 0], b=118))),
    (30, "outquad", dict(b=dict(r=[-332, 0, 0], p=[0, -5, 0]), h=[-26, 0, 0], ra=dict(r=[-20, 0, 60], b=-10), la=dict(r=[-60, 0, -30], b=-30), **legs(60, 12, 16))),
    (34, "inoutsine", dict(b=dict(r=[-330, 0, 0], p=[0, -5.4, 0]), h=[-28, 0, 0], ra=dict(r=[22, 0, 56], b=-8), la=dict(r=[-54, 0, -24], b=-40), **legs(60, 12, 16))),
    (42, "inoutquad", dict(b=dict(r=[-360, 0, 0], p=[0, 0, 0]), h=[0, 0, 0], ra=dict(r=[0, 0, 0], b=0), la=dict(r=[0, 0, 0], b=0), rl=dict(r=[0, 0, 0], b=0), ll=dict(r=[0, 0, 0], b=0))),
])

# Palm out, weight back.
anim("mirror_ward", 20, [
    (0, "linear", REST),
    (2, "outexpo", dict(b=dict(r=[-4, 26, 0], p=[0, -1.6, 0]), h=[0, -26, 0], ra=dict(r=[-94, -24, 0], b=0), la=dict(r=[-66, 40, 0], b=-78), **legs(20, 6, 16))),
    (10, "inoutsine", dict(b=dict(r=[-6, 28, 0], p=[0, -2, 1]), ra=dict(r=[-90, -26, 0], b=-10), la=dict(r=[-64, 40, 0], b=-82), **legs(22, 6, 16))),
    (20, "inoutquad", REST),
])

# The turned blow: a full-body sweep that throws it back.
anim("parry", 18, [
    (0, "linear", dict(b=dict(r=[-4, 26, 0], p=[0, -1.6, 0]), h=[0, -26, 0], ra=dict(r=[-94, -24, 0], b=0), la=dict(r=[-66, 40, 0], b=-78), **legs(20, 6, 16))),
    (1.5, "outquad", dict(b=dict(r=[-10, 34, 0], p=[0, -2, 2]), ra=dict(r=[-86, -40, 0], b=-46))),
    (5, "outexpo", dict(b=dict(r=[10, -30, 0], p=[0, -2, -2]), h=[0, 26, 0], ra=dict(r=[-92, 62, 20], b=0), la=dict(r=[16, 0, -46], b=-20), **legs(28, 8, 24))),
    (10, "inoutsine", dict(b=dict(r=[9, -28, 0], p=[0, -2, -2]), ra=dict(r=[-88, 58, 22], b=-6))),
    (18, "inoutquad", REST),
])

# A long overarm throw, then both hands haul on the chain.
anim("scarlet_chains", 30, [
    (0, "linear", REST),
    (9, "inoutcubic", dict(b=dict(r=[-12, -44, 0], p=[0, 0, 1]), h=[4, 40, 0], ra=dict(r=[-128, 0, 74], b=-72), la=dict(r=[-84, 24, 0], b=0), **legs(14, 7, -14))),
    (13, "outsine", dict(b=dict(r=[-15, -48, 0], p=[0, 0, 1.5]), h=[4, 44, 0], ra=dict(r=[-134, 0, 80], b=-84), la=dict(r=[-88, 24, 0], b=0))),
    (15.5, "outexpo", dict(b=dict(r=[22, 28, 0], p=[0, -2, -3]), h=[-14, -24, 0], ra=dict(r=[-84, -18, 0], b=0), la=dict(r=[24, 0, -34], b=-24), **legs(26, 6, 24))),
    (21, "outback", dict(b=dict(r=[-8, 12, 0], p=[0, -3, 2]), h=[0, -10, 0], ra=dict(r=[-70, -14, 0], b=-54), la=dict(r=[-70, 22, 0], b=-44), **legs(32, 9, 14))),
    (30, "inoutquad", REST),
])

# Whip crack: over the shoulder, across the body.
anim("ember_lash", 22, [
    (0, "linear", REST),
    (6, "outcubic", dict(b=dict(r=[-8, -40, 0], p=[0, 0, 0]), h=[0, 34, 0], ra=dict(r=[-158, 0, 46], b=-88), la=dict(r=[-40, 20, -10], b=-30), **legs(14, 6, -10))),
    (7.5, "linear", dict(b=dict(r=[-10, -44, 0], p=[0, 0, 0]), ra=dict(r=[-164, 0, 50], b=-96))),
    (10.5, "outexpo", dict(b=dict(r=[16, 46, 0], p=[0, -2, -2]), h=[-6, -36, 0], ra=dict(r=[-74, -58, 0], b=0), la=dict(r=[30, 0, -40], b=-20), **legs(26, 7, 22))),
    (15, "outsine", dict(b=dict(r=[14, 50, 0], p=[0, -2, -2]), ra=dict(r=[-58, -66, 0], b=-10))),
    (22, "inoutquad", REST),
])

# Gather at the hip, both palms out.
anim("gale_burst", 20, [
    (0, "linear", REST),
    (5, "outcubic", dict(b=dict(r=[6, -46, 0], p=[0, -3, 1]), h=[0, 42, 0], ra=dict(r=[-14, 0, 14], b=-84), la=dict(r=[-34, 44, 0], b=-70), **legs(32, 9, -8))),
    (7.5, "outexpo", dict(b=dict(r=[20, 0, 0], p=[0, -3, -4]), h=[-18, 0, 0], ra=dict(r=[-90, -10, 0], b=0), la=dict(r=[-90, 10, 0], b=0), **legs(30, 6, 30))),
    (13, "inoutsine", dict(b=dict(r=[17, 0, 0], p=[0, -3, -4]), ra=dict(r=[-94, -14, 4], b=-6), la=dict(r=[-94, 14, -4], b=-6))),
    (20, "inoutquad", REST),
])

# Knee up, stomp, and the arm drags the ice out of the ground.
anim("frost_fangs", 28, [
    (0, "linear", REST),
    (8, "outcubic", dict(b=dict(r=[-14, -14, 0], p=[0, 1, 0]), h=[0, 12, 0], ra=dict(r=[-20, 0, 40], b=-60), la=dict(r=[-60, 0, -60], b=-20), rl=dict(r=[-104, 0, 4], b=96), ll=dict(r=[0, 0, -4], b=4))),
    (10, "linear", dict(b=dict(r=[-17, -16, 0], p=[0, 1.6, 0]), rl=dict(r=[-112, 0, 4], b=100))),
    (12, "inexpo", dict(b=dict(r=[30, 10, 0], p=[0, -4, -3]), h=[-24, -8, 0], ra=dict(r=[-26, 0, 10], b=0), la=dict(r=[30, 0, -50], b=-10), rl=dict(r=[-58, 0, 6], b=54), ll=dict(r=[24, 0, -6], b=38))),
    (16, "outback", dict(b=dict(r=[2, 14, 0], p=[0, -2.4, -2]), h=[-8, -12, 0], ra=dict(r=[-128, -8, 6], b=-16), la=dict(r=[24, 0, -44], b=-20), rl=dict(r=[-40, 0, 6], b=40), ll=dict(r=[18, 0, -6], b=24))),
    (21, "inoutsine", dict(ra=dict(r=[-122, -8, 8], b=-22))),
    (28, "inoutquad", REST),
])

# Roll a star between the hands, then let it go gently.
anim("void_star", 32, [
    (0, "linear", REST),
    (5, "outcubic", dict(b=dict(r=[6, 0, 0], p=[0, -1, 0]), h=[8, 0, 0], ra=dict(r=[-96, -34, 0], b=-60), la=dict(r=[-48, 34, 0], b=-60), **legs(16, 7, 6))),
    (9, "inoutsine", dict(ra=dict(r=[-52, -36, 0], b=-60), la=dict(r=[-98, 36, 0], b=-60), b=dict(r=[2, 8, 0], p=[0, -0.6, 0]))),
    (13, "inoutsine", dict(ra=dict(r=[-104, -34, 0], b=-54), la=dict(r=[-56, 34, 0], b=-54), b=dict(r=[-6, -8, 0], p=[0, 0.4, 0]))),
    (15, "inoutsine", dict(ra=dict(r=[-70, -30, 0], b=-86), la=dict(r=[-70, 30, 0], b=-86), b=dict(r=[-10, 0, 0], p=[0, 0, 1]))),
    (19, "outcubic", dict(b=dict(r=[14, 0, 0], p=[0, -1.6, -2]), h=[-8, 0, 0], ra=dict(r=[-88, -6, 6], b=0), la=dict(r=[-88, 6, -6], b=0), **legs(20, 6, 18))),
    (25, "inoutsine", dict(ra=dict(r=[-84, 14, 18], b=-6), la=dict(r=[-84, -14, -18], b=-6))),
    (32, "inoutquad", REST),
])

# A low, fast lean with the arms streaming behind.
anim("blink", 12, [
    (0, "linear", dict(b=dict(r=[38, 0, 0], p=[0, -3, 0]), h=[-30, 0, 0], ra=dict(r=[60, 0, 16], b=0), la=dict(r=[60, 0, -16], b=0), rl=dict(r=[-54, 0, 0], b=60), ll=dict(r=[34, 0, 0], b=30))),
    (4, "outquad", dict(b=dict(r=[26, 0, 0], p=[0, -3, 0]), h=[-20, 0, 0], ra=dict(r=[40, 0, 24], b=-10), la=dict(r=[40, 0, -24], b=-10), rl=dict(r=[-40, 0, 0], b=50), ll=dict(r=[24, 0, 0], b=30))),
    (12, "outquad", REST),
])

# Rocked back on the heels.
anim("stagger", 18, [
    (0, "linear", REST),
    (3, "outexpo", dict(b=dict(r=[-24, 14, 0], p=[0, -1, 3]), h=[-26, -10, 0], ra=dict(r=[-34, 0, 62], b=-30), la=dict(r=[-54, 0, -48], b=-30), rl=dict(r=[-34, 0, 4], b=24), ll=dict(r=[16, 0, -4], b=30))),
    (9, "outquad", dict(b=dict(r=[18, -8, 0], p=[0, -3, 1]), h=[24, 0, 0], ra=dict(r=[-14, 0, 16], b=-26), la=dict(r=[-22, 0, -14], b=-34), **legs(28, 6, 8))),
    (18, "inoutquad", REST),
])

# Out cold: knocked clean off the feet and flat on the back, and staying there.
anim("knockout", 40, [
    (0, "linear", REST),
    (3, "outexpo", dict(b=dict(r=[-30, 0, 0], p=[0, 2, 2]), h=[34, 0, 0], ra=dict(r=[-60, 0, 50], b=-20), la=dict(r=[-60, 0, -50], b=-20), rl=dict(r=[-40, 0, 6], b=30), ll=dict(r=[-20, 0, -6], b=40))),
    (11, "inquad", dict(b=dict(r=[-90, 0, 0], p=[0, -9.6, 6]), h=[-14, 0, 0], ra=dict(r=[-20, 0, 100], b=-10), la=dict(r=[-10, 0, -110], b=-14), rl=dict(r=[-30, 0, 10], b=20), ll=dict(r=[-50, 0, -8], b=60))),
    (15, "outquad", dict(b=dict(r=[-86, 0, 0], p=[0, -8, 6]), h=[20, 0, 0], rl=dict(r=[-16, 0, 10], b=10), ll=dict(r=[-30, 0, -8], b=50))),
    (19, "inquad", dict(b=dict(r=[-90, 0, 0], p=[0, -9.8, 6]), h=[0, 16, 0], ra=dict(r=[-6, 0, 108], b=-20), la=dict(r=[-4, 0, -118], b=-30), rl=dict(r=[-3, 0, 12], b=6), ll=dict(r=[-26, 0, -8], b=52))),
    (40, "linear", dict(b=dict(r=[-90, 0, 0], p=[0, -9.8, 6]), h=[0, 16, 0], ra=dict(r=[-6, 0, 108], b=-20), la=dict(r=[-4, 0, -118], b=-30), rl=dict(r=[-3, 0, 12], b=6), ll=dict(r=[-26, 0, -8], b=52))),
], hold=True)

# Still standing, but nobody's home: arms hanging, swaying from the ankles.
DAZED = dict(h=[26, 0, 16], ra=dict(r=[-16, 0, 6], b=-12), la=dict(r=[-12, 0, -6], b=-16), **legs(16, 8, 6))
anim("dazed", 44, [
    (0, "outquad", dict(b=dict(r=[12, 0, 0], p=[0, -1.4, 0]), **DAZED)),
    (11, "inoutsine", dict(b=dict(r=[16, 6, 9], p=[0, -2, 0]), **dict(DAZED, h=[30, 14, 20]))),
    (22, "inoutsine", dict(b=dict(r=[4, 0, 0], p=[0, -1.2, 0]), **dict(DAZED, h=[10, 0, 0], ra=dict(r=[-4, 0, 8], b=-10)))),
    (33, "inoutsine", dict(b=dict(r=[14, -6, -9], p=[0, -2, 0]), **dict(DAZED, h=[28, -14, -20]))),
    (44, "inoutsine", dict(b=dict(r=[12, 0, 0], p=[0, -1.4, 0]), **DAZED)),
], loop=0)

# Kicked off the feet from behind: arched, a full forward tumble, face down, and slowly back up.
anim("launched", 62, [
    (0, "linear", REST),
    (2, "outexpo", dict(b=dict(r=[-26, 0, 0], p=[0, 2, 0]), h=[-44, 0, 0], ra=dict(r=[70, 0, 44], b=-20), la=dict(r=[70, 0, -44], b=-20), rl=dict(r=[36, 0, 6], b=46), ll=dict(r=[22, 0, -6], b=30))),
    (9, "linear", dict(b=dict(r=[150, 0, 0], p=[0, 4, 0]), h=[10, 0, 0], ra=dict(r=[-150, 0, 40], b=-10), la=dict(r=[-120, 0, -50], b=-20), rl=dict(r=[-60, 0, 8], b=70), ll=dict(r=[-20, 0, -8], b=50))),
    (16, "outquad", dict(b=dict(r=[446, 0, 0], p=[0, -9.6, 0]), h=[-26, 0, 0], ra=dict(r=[-164, 0, 18], b=-14), la=dict(r=[-150, 0, -30], b=-40), rl=dict(r=[6, 0, 8], b=6), ll=dict(r=[2, 0, -8], b=24))),
    (18, "outquad", dict(b=dict(r=[442, 0, 0], p=[0, -8, 0]))),
    (21, "inquad", dict(b=dict(r=[450, 0, 0], p=[0, -10, 0]))),
    (36, "linear", dict(b=dict(r=[450, 0, 0], p=[0, -10, 0]), h=[-10, 0, 0], ra=dict(r=[-164, 0, 18], b=-14), la=dict(r=[-150, 0, -30], b=-40), rl=dict(r=[4, 0, 8], b=6), ll=dict(r=[2, 0, -8], b=24))),
    (46, "inoutquad", dict(b=dict(r=[404, 0, 0], p=[0, -7, 0]), h=[-20, 0, 0], ra=dict(r=[-70, 0, 10], b=0), la=dict(r=[-66, 0, -10], b=-10), rl=dict(r=[-20, 0, 6], b=110), ll=dict(r=[-96, 0, -6], b=100))),
    (62, "inoutquad", dict(b=dict(r=[360, 0, 0], p=[0, 0, 0]), h=[0, 0, 0], ra=dict(r=[0, 0, 0], b=0), la=dict(r=[0, 0, 0], b=0), rl=dict(r=[0, 0, 0], b=0), ll=dict(r=[0, 0, 0], b=0))),
])

# Dust off, then a slow, smug point.
anim("victory", 60, [
    (0, "linear", REST),
    (8, "outback", dict(b=dict(r=[-4, 20, 0], p=[0, -0.6, 0]), h=[6, -18, 0], ra=dict(r=[-46, -40, 0], b=-86), la=dict(r=[-52, 36, 0], b=-84), **legs(8, 7, 6))),
    (26, "inoutsine", dict(b=dict(r=[-6, 20, 0], p=[0, -0.4, 0]), h=[2, -18, 0], ra=dict(r=[-48, -40, 0], b=-88), la=dict(r=[-54, 36, 0], b=-86))),
    (34, "outback", dict(b=dict(r=[-6, -22, 0], p=[0, -0.6, 0]), h=[4, 20, 0], ra=dict(r=[-92, 20, 0], b=0), la=dict(r=[-10, 0, -34], b=-90))),
    (52, "inoutsine", dict(b=dict(r=[-7, -22, 0], p=[0, -0.4, 0]), ra=dict(r=[-94, 20, 0], b=0))),
    (60, "inoutquad", REST),
])


# Haul the ground up by its roots.
anim("titans_rise", 26, [
    (0, "linear", REST),
    (9, "outcubic", dict(b=dict(r=[36, 0, 0], p=[0, -5, 0]), h=[-28, 0, 0], ra=dict(r=[-34, 0, 20], b=0), la=dict(r=[-34, 0, -20], b=0), **legs(50, 11))),
    (11.5, "insine", dict(b=dict(r=[39, 0, 0], p=[0, -5.6, 0]))),
    (14, "outexpo", dict(b=dict(r=[-14, 0, 0], p=[0, 1, 0]), h=[-18, 0, 0], ra=dict(r=[-158, 0, 20], b=-10), la=dict(r=[-158, 0, -20], b=-10), **legs(6, 9))),
    (19, "inoutsine", dict(b=dict(r=[-12, 0, 0], p=[0, 0.5, 0]), ra=dict(r=[-152, 0, 24], b=-12), la=dict(r=[-152, 0, -24], b=-12))),
    (26, "inoutquad", REST),
])

# Up, over, and down fist-first.
anim("meteor_dive", 34, [
    (0, "linear", REST),
    (4, "outcubic", dict(b=dict(r=[-20, 0, 0], p=[0, 1, 0]), h=[-10, 0, 0], ra=dict(r=[-150, 0, 30], b=-20), la=dict(r=[30, 0, -40], b=-20), rl=dict(r=[-70, 0, 4], b=90), ll=dict(r=[10, 0, -4], b=40))),
    (7.5, "outexpo", dict(b=dict(r=[74, 0, 0], p=[0, 2, 0]), h=[-52, 0, 0], ra=dict(r=[-172, 0, 4], b=0), la=dict(r=[34, 0, -30], b=-20), rl=dict(r=[10, 0, 4], b=14), ll=dict(r=[-28, 0, -4], b=74))),
    (20, "linear", dict(b=dict(r=[82, 0, 0], p=[0, 2, 0]), h=[-56, 0, 0], ra=dict(r=[-176, 0, 2], b=0), la=dict(r=[42, 0, -26], b=-14), rl=dict(r=[14, 0, 4], b=10), ll=dict(r=[-24, 0, -4], b=66))),
    (34, "inoutquad", REST),
])

# One knee, one fist in the floor, one arm thrown back. You know the pose.
anim("dive_land", 26, [
    (0, "linear", dict(b=dict(r=[48, 0, 0], p=[0, -5, 0]), h=[-20, 0, 0], ra=dict(r=[-70, 0, 6], b=0), la=dict(r=[70, 0, -40], b=0), rl=dict(r=[-94, 0, 14], b=104), ll=dict(r=[8, 0, -10], b=82))),
    (3, "outexpo", dict(b=dict(r=[46, 12, 0], p=[0, -7, 0]), h=[-8, 0, 0], ra=dict(r=[-58, 0, 6], b=0), la=dict(r=[88, 0, -46], b=0), rl=dict(r=[-96, 0, 14], b=108), ll=dict(r=[6, 0, -10], b=84))),
    (12, "inoutsine", dict(b=dict(r=[40, 12, 0], p=[0, -6.6, 0]), h=[-44, 0, 0], ra=dict(r=[-54, 0, 6], b=0), la=dict(r=[78, 0, -44], b=-6))),
    (26, "inoutquad", REST),
])

# Arms open like a conductor, then one sharp flick for each sword.
anim("spectral_blades", 34, [
    (0, "linear", REST),
    (8, "outback", dict(b=dict(r=[-8, 0, 0], p=[0, 0.6, 0]), h=[4, 0, 0], ra=dict(r=[-40, 0, 96], b=-24), la=dict(r=[-40, 0, -96], b=-24), **legs(8, 8))),
    (12, "outexpo", dict(b=dict(r=[10, 24, 0], p=[0, -1, -1]), h=[-4, -20, 0], ra=dict(r=[-92, -10, 0], b=0), la=dict(r=[-40, 0, -84], b=-40), **legs(16, 7, 12))),
    (15, "outexpo", dict(b=dict(r=[10, -24, 0], p=[0, -1, -1]), h=[-4, 20, 0], ra=dict(r=[-50, 0, 80], b=-50), la=dict(r=[-92, 10, 0], b=0))),
    (18, "outexpo", dict(b=dict(r=[10, 24, 0], p=[0, -1, -1]), h=[-4, -20, 0], ra=dict(r=[-92, -10, 0], b=0), la=dict(r=[-40, 0, -84], b=-40))),
    (21, "outexpo", dict(b=dict(r=[10, -24, 0], p=[0, -1, -1]), h=[-4, 20, 0], ra=dict(r=[-50, 0, 80], b=-50), la=dict(r=[-92, 10, 0], b=0))),
    (24, "outexpo", dict(b=dict(r=[18, 0, 0], p=[0, -1.6, -3]), h=[-14, 0, 0], ra=dict(r=[-92, -8, 4], b=0), la=dict(r=[-92, 8, -4], b=0), **legs(22, 7, 20))),
    (34, "inoutquad", REST),
])

# Chamber the punch at the hip, then put everything behind it.
anim("emerald_fist", 32, [
    (0, "linear", REST),
    (9, "outcubic", dict(b=dict(r=[4, -52, 0], p=[0, -3, 1]), h=[0, 48, 0], ra=dict(r=[40, 0, 20], b=-112), la=dict(r=[-86, 34, 0], b=0), **legs(30, 9, -10))),
    (13, "outsine", dict(b=dict(r=[2, -58, 0], p=[0, -3.4, 2]), h=[0, 52, 0], ra=dict(r=[50, 0, 22], b=-118), la=dict(r=[-90, 40, 0], b=0))),
    (15.5, "outexpo", dict(b=dict(r=[22, 44, 0], p=[0, -3, -5]), h=[-16, -38, 0], ra=dict(r=[-92, -30, 0], b=0), la=dict(r=[40, 0, -20], b=-96), **legs(34, 7, 34))),
    (22, "inoutsine", dict(b=dict(r=[20, 42, 0], p=[0, -3, -5]), ra=dict(r=[-90, -30, 0], b=-4))),
    (32, "inoutquad", REST),
])

# Staff to the stone. None shall pass.
anim("dawnflare", 32, [
    (0, "linear", REST),
    (2.5, "outquad", dict(b=dict(r=[-14, 0, 0], p=[0, 2, 0]), h=[-16, 0, 0], ra=dict(r=[-170, 0, 8], b=-6), la=dict(r=[-170, 0, -8], b=-6), **legs(2, 6))),
    (4.5, "inexpo", dict(b=dict(r=[14, 0, 0], p=[0, -3, 0]), h=[-10, 0, 0], ra=dict(r=[-54, -20, 0], b=-26), la=dict(r=[-54, 20, 0], b=-26), **legs(30, 13))),
    (9, "outback", dict(b=dict(r=[-4, 0, 0], p=[0, -1.6, 0]), h=[-14, 0, 0], ra=dict(r=[-40, 0, 88], b=-6), la=dict(r=[-40, 0, -88], b=-6), **legs(18, 14))),
    (20, "inoutsine", dict(b=dict(r=[-6, 0, 0], p=[0, -1.2, 0]), ra=dict(r=[-34, 0, 96], b=-8), la=dict(r=[-34, 0, -96], b=-8))),
    (32, "inoutquad", REST),
])

# A magician's turn: cloak across the face, and gone.
anim("phantom_double", 16, [
    (0, "linear", REST),
    (3, "outexpo", dict(b=dict(r=[16, 60, 0], p=[0, -3, 0]), h=[20, -20, 0], ra=dict(r=[-104, -64, 0], b=-60), la=dict(r=[30, 0, -30], b=-20), **legs(34, 6, 10))),
    (8, "inoutsine", dict(b=dict(r=[20, 90, 0], p=[0, -4, 0]), ra=dict(r=[-100, -60, 0], b=-70))),
    (16, "inoutquad", REST),
])

# Both hands take hold of a clock face and stop it.
anim("stasis", 24, [
    (0, "linear", REST),
    (4, "outcubic", dict(b=dict(r=[-4, 0, 0], p=[0, 0, 0]), ra=dict(r=[-124, -30, 0], b=-40), la=dict(r=[-52, 30, 0], b=-40), **legs(12, 8))),
    (9, "outexpo", dict(b=dict(r=[8, 0, 0], p=[0, -1.6, -1]), h=[-6, 0, 0], ra=dict(r=[-54, -30, 0], b=-30), la=dict(r=[-126, 30, 0], b=-30), **legs(20, 9, 10))),
    (16, "inoutsine", dict(b=dict(r=[7, 0, 0], p=[0, -1.6, -1]), ra=dict(r=[-88, -4, 10], b=0), la=dict(r=[-88, 4, -10], b=0))),
    (24, "inoutquad", REST),
])

# Breathe in until the ribs creak, then roar.
anim("wyrmfire", 54, [
    (0, "linear", REST),
    (12, "outsine", dict(b=dict(r=[-24, 0, 0], p=[0, 1, 2]), h=[-24, 0, 0], ra=dict(r=[24, 0, 58], b=-70), la=dict(r=[24, 0, -58], b=-70), **legs(10, 11))),
    (15, "outexpo", dict(b=dict(r=[26, 0, 0], p=[0, -4, -3]), h=[-26, 0, 0], ra=dict(r=[-70, 0, 46], b=-30), la=dict(r=[-70, 0, -46], b=-30), **legs(38, 13, 16))),
    (22, "inoutsine", dict(b=dict(r=[23, 4, 0], p=[0, -4, -3]), h=[-23, -4, 0], ra=dict(r=[-74, 0, 50], b=-36), la=dict(r=[-66, 0, -44], b=-26))),
    (29, "inoutsine", dict(b=dict(r=[26, -4, 0], p=[0, -4.3, -3]), h=[-26, 4, 0], ra=dict(r=[-66, 0, 44], b=-26), la=dict(r=[-74, 0, -50], b=-36))),
    (36, "inoutsine", dict(b=dict(r=[23, 4, 0], p=[0, -4, -3]), h=[-23, -4, 0], ra=dict(r=[-74, 0, 50], b=-36), la=dict(r=[-66, 0, -44], b=-26))),
    (44, "inoutsine", dict(b=dict(r=[24, 0, 0], p=[0, -4, -3]), h=[-24, 0, 0], ra=dict(r=[-68, 0, 46], b=-30), la=dict(r=[-68, 0, -46], b=-30))),
    (54, "inoutquad", REST),
])

# Coil the whole body round the haft, then unwind.
anim("reapers_crescent", 24, [
    (0, "linear", REST),
    (8, "outcubic", dict(b=dict(r=[14, 74, 0], p=[0, -4, 0]), h=[-6, -58, 0], ra=dict(r=[-58, 50, 40], b=-20), la=dict(r=[-62, 78, 0], b=-30), **legs(38, 12, -8))),
    (10, "insine", dict(b=dict(r=[15, 80, 0], p=[0, -4.4, 0]), ra=dict(r=[-56, 56, 44], b=-20))),
    (13, "outexpo", dict(b=dict(r=[14, -84, 0], p=[0, -4, -3]), h=[-8, 60, 0], ra=dict(r=[-84, -44, 0], b=0), la=dict(r=[-70, -40, -40], b=-20), **legs(36, 14, 22))),
    (18, "inoutsine", dict(b=dict(r=[13, -92, 0], p=[0, -4, -3]), ra=dict(r=[-78, -54, 0], b=-4))),
    (24, "inoutquad", REST),
])

# Javelin.
anim("sunspear", 22, [
    (0, "linear", REST),
    (7, "outcubic", dict(b=dict(r=[-22, 48, 0], p=[0, 0.4, 3]), h=[4, -44, 0], ra=dict(r=[-148, 30, 36], b=-52), la=dict(r=[-94, -14, 0], b=0), rl=dict(r=[14, 0, 6], b=34), ll=dict(r=[-34, 0, -6], b=20))),
    (10, "outexpo", dict(b=dict(r=[30, -38, 0], p=[0, -2, -5]), h=[-22, 34, 0], ra=dict(r=[-72, -26, 0], b=0), la=dict(r=[40, 0, -30], b=-30), rl=dict(r=[-46, 0, 6], b=40), ll=dict(r=[34, 0, -6], b=18))),
    (14, "inoutsine", dict(b=dict(r=[33, -44, 0], p=[0, -2.4, -5]), ra=dict(r=[-40, -30, 0], b=-6))),
    (22, "inoutquad", REST),
])

# Draw the palm back to the ribs, one long step, and strike with the heel of the hand.
anim("astral_palm", 26, [
    (0, "linear", REST),
    (6, "outcubic", dict(b=dict(r=[-4, -44, 0], p=[0, -2, 2]), h=[0, 40, 0], ra=dict(r=[34, 0, 14], b=-124), la=dict(r=[-92, 26, 0], b=-10), **legs(26, 6, -14))),
    (9, "outexpo", dict(b=dict(r=[16, 34, 0], p=[0, -4, -6]), h=[-12, -30, 0], ra=dict(r=[-90, -24, 0], b=0), la=dict(r=[20, 0, -40], b=-90), **legs(40, 5, 36))),
    (17, "inoutsine", dict(b=dict(r=[15, 32, 0], p=[0, -4, -6]), ra=dict(r=[-88, -24, 0], b=-4))),
    (26, "inoutquad", REST),
])

# What is left of someone whose soul has just been knocked out of them.
anim("astral", 32, [
    (0, "linear", REST),
    (2, "outexpo", dict(b=dict(r=[-26, 0, 0], p=[0, 1, 2]), h=[44, 0, 0], ra=dict(r=[-46, 0, 40], b=-10), la=dict(r=[-46, 0, -40], b=-10), rl=dict(r=[-10, 0, 4], b=24), ll=dict(r=[-10, 0, -4], b=24))),
    (12, "inoutsine", dict(b=dict(r=[-18, 6, 4], p=[0, 1.6, 2]), h=[50, 0, 8], ra=dict(r=[-20, 0, 26], b=-6), la=dict(r=[-14, 0, -30], b=-6), rl=dict(r=[-4, 0, 4], b=30), ll=dict(r=[-16, 0, -4], b=36))),
    (24, "inoutsine", dict(b=dict(r=[-14, -6, -4], p=[0, 1.2, 2]), h=[42, 0, -8], ra=dict(r=[-26, 0, 30], b=-8), la=dict(r=[-20, 0, -24], b=-8))),
    (32, "outexpo", REST),
])

# Call them up: a slow lift with clawed hands.
anim("grave_hands", 18, [
    (0, "linear", REST),
    (4, "outcubic", dict(b=dict(r=[30, 0, 0], p=[0, -3, 0]), h=[-26, 0, 0], ra=dict(r=[-30, 0, 30], b=-30), la=dict(r=[-30, 0, -30], b=-30), **legs(34, 10))),
    (9, "outback", dict(b=dict(r=[-4, 0, 0], p=[0, -1, 0]), h=[-4, 0, 0], ra=dict(r=[-92, -10, 26], b=-54), la=dict(r=[-92, 10, -26], b=-54), **legs(18, 10))),
    (13, "inoutsine", dict(b=dict(r=[-2, 0, 0], p=[0, -1, 0]), ra=dict(r=[-88, -16, 20], b=-70), la=dict(r=[-88, 16, -20], b=-70))),
    (18, "inoutquad", REST),
])

# Arms wide, and gone.
anim("raven_form", 18, [
    (0, "linear", dict(b=dict(r=[-10, 0, 0], p=[0, 1, 0]), h=[-10, 0, 0], ra=dict(r=[-10, 0, 100], b=0), la=dict(r=[-10, 0, -100], b=0), **legs(10, 5))),
    (13, "linear", dict(b=dict(r=[30, 0, 0], p=[0, 0, 0]), h=[-26, 0, 0], ra=dict(r=[30, 0, 84], b=0), la=dict(r=[30, 0, -84], b=0), **legs(30, 8))),
    (18, "outback", REST),
])

# Two fingers to the temple, and the world runs the other way.
anim("borrowed_time", 14, [
    (0, "linear", REST),
    (3, "outexpo", dict(b=dict(r=[-6, 14, 0], p=[0, 0, 0]), h=[16, 0, 0], ra=dict(r=[-122, -34, 0], b=-76), la=dict(r=[-20, 0, -62], b=-30), **legs(10, 8))),
    (7, "inoutsine", dict(b=dict(r=[6, -10, 0], p=[0, -1, 0]), h=[-8, 0, 0], ra=dict(r=[-70, 0, 50], b=-10), la=dict(r=[-60, 0, -50], b=-10), **legs(18, 9))),
    (14, "inoutquad", REST),
])

# Leaning back against the weight on the other end.
anim("chain_hold", 44, [
    (0, "linear", dict(b=dict(r=[10, 20, 0], p=[0, -2, -2]), ra=dict(r=[-86, -16, 0], b=0), la=dict(r=[-60, 20, 0], b=-40), h=[0, -16, 0], **legs(20, 7, 14))),
    (4, "outback", dict(b=dict(r=[-14, 10, 0], p=[0, -3, 3]), h=[8, -10, 0], ra=dict(r=[-84, -10, 0], b=-20), la=dict(r=[-78, 22, 0], b=-16), **legs(30, 10, 18))),
    (24, "inoutsine", dict(b=dict(r=[-16, 8, 0], p=[0, -3.4, 3.4]), h=[9, -8, 0], ra=dict(r=[-88, -10, 0], b=-30), la=dict(r=[-74, 22, 0], b=-26), **legs(33, 10, 18))),
    (44, "inoutsine", dict(b=dict(r=[-14, 10, 0], p=[0, -3, 3]), h=[8, -10, 0], ra=dict(r=[-84, -10, 0], b=-20), la=dict(r=[-78, 22, 0], b=-16), **legs(30, 10, 18))),
], loop=4)

# A hammer-thrower's swing.
anim("chain_hurl", 22, [
    (0, "linear", dict(b=dict(r=[-14, 10, 0], p=[0, -3, 3]), ra=dict(r=[-84, -10, 0], b=-20), la=dict(r=[-78, 22, 0], b=-16), h=[8, -10, 0], **legs(30, 10, 18))),
    (2, "outquad", dict(b=dict(r=[-10, -60, 0], p=[0, -3, 2]), h=[0, 50, 0], ra=dict(r=[-70, 40, 40], b=-10), la=dict(r=[-80, 60, 0], b=-10))),
    (6, "outexpo", dict(b=dict(r=[18, 56, 0], p=[0, -2, -3]), h=[-8, -46, 0], ra=dict(r=[-108, -44, 0], b=0), la=dict(r=[-96, -20, 0], b=0), **legs(28, 8, 26))),
    (12, "inoutsine", dict(b=dict(r=[16, 60, 0], p=[0, -2, -3]), ra=dict(r=[-96, -50, 0], b=-6), la=dict(r=[-84, -24, 0], b=-6))),
    (22, "inoutquad", REST),
])

# Popped into the air, limp and spinning.
anim("juggled", 34, [
    (0, "linear", REST),
    (3, "outexpo", dict(b=dict(r=[-34, 0, 0], p=[0, 2, 0]), h=[30, 0, 0], ra=dict(r=[-40, 0, 70], b=-20), la=dict(r=[-40, 0, -70], b=-20), rl=dict(r=[-60, 0, 8], b=50), ll=dict(r=[-40, 0, -8], b=30))),
    (14, "inoutsine", dict(b=dict(r=[-86, 20, 0], p=[0, 3, 0]), h=[34, 0, 0], ra=dict(r=[-20, 0, 98], b=-16), la=dict(r=[-10, 0, -104], b=-20), rl=dict(r=[-26, 0, 10], b=40), ll=dict(r=[-48, 0, -6], b=54))),
    (24, "inoutsine", dict(b=dict(r=[-60, 10, 0], p=[0, 1, 0]), h=[20, 0, 0], ra=dict(r=[-36, 0, 70], b=-30), la=dict(r=[-30, 0, -80], b=-26))),
    (34, "inoutquad", REST),
])


# ---------------------------------------------------------------- the second half of the book

# Coil down with the arms swept back, then straight up with one fist leading and the other arm trailing like a wing.
anim("phoenix_rise", 27, [
    (0, "linear", REST),
    (4, "outcubic", dict(b=dict(r=[28, 20, 0], p=[0, -5, 0]), h=[-24, -16, 0], ra=dict(r=[52, 0, 34], b=-30), la=dict(r=[48, 0, -44], b=-20), **legs(46, 8))),
    (7, "outexpo", dict(b=dict(r=[-14, -34, 0], p=[0, 3, -1]), h=[-20, 26, 0], ra=dict(r=[-172, 0, 6], b=0), la=dict(r=[20, 0, -96], b=-8), rl=dict(r=[-66, 0, 4], b=84), ll=dict(r=[14, 0, -4], b=10))),
    (15, "inoutsine", dict(b=dict(r=[-18, -200, 0], p=[0, 3, 0]), h=[-10, 10, 0], ra=dict(r=[-160, 0, 20], b=-10), la=dict(r=[10, 0, -108], b=-4), rl=dict(r=[-40, 0, 6], b=60), ll=dict(r=[-6, 0, -6], b=34))),
    (22, "inoutquad", dict(b=dict(r=[16, -360, 0], p=[0, -1, 0]), h=[-8, 0, 0], ra=dict(r=[-20, 0, 70], b=-20), la=dict(r=[-20, 0, -70], b=-20), **legs(28, 9))),
    (27, "outquad", dict(REST, b=dict(r=[0, -360, 0], p=[0, 0, 0]))),
])

# A discus thrower: one full turn, and let go backhand.
anim("moon_chakram", 18, [
    (0, "linear", REST),
    (4, "outquad", dict(b=dict(r=[10, 96, 0], p=[0, -3, 0]), h=[0, -70, 0], ra=dict(r=[-70, 40, 0], b=-40), la=dict(r=[-10, 0, -50], b=-20), **legs(28, 8, -10))),
    (8, "outexpo", dict(b=dict(r=[8, -48, 0], p=[0, -2, -3]), h=[-4, 40, 0], ra=dict(r=[-88, -20, 58], b=0), la=dict(r=[30, 0, -46], b=-30), **legs(26, 10, 24))),
    (12, "inoutsine", dict(b=dict(r=[6, -56, 0], p=[0, -2, -3]), ra=dict(r=[-80, -20, 74], b=0))),
    (18, "inoutquad", REST),
])

# Draw the water back, and shove.
anim("tidebreaker", 22, [
    (0, "linear", REST),
    (7, "inoutsine", dict(b=dict(r=[-14, -22, 0], p=[0, -3, 4]), h=[6, 18, 0], ra=dict(r=[-40, 20, 30], b=-96), la=dict(r=[-60, 30, 0], b=-80), **legs(36, 10, -18))),
    (11, "outexpo", dict(b=dict(r=[22, 6, 0], p=[0, -4, -4]), h=[-20, -4, 0], ra=dict(r=[-88, -8, 0], b=0), la=dict(r=[-88, 8, 0], b=0), **legs(40, 9, 26))),
    (16, "inoutsine", dict(b=dict(r=[24, 8, 0], p=[0, -4, -4]), ra=dict(r=[-74, 0, 26], b=0), la=dict(r=[-74, 0, -26], b=0))),
    (22, "inoutquad", REST),
])

# Scatter seeds underarm.
anim("will_o_wisps", 15, [
    (0, "linear", REST),
    (4, "outquad", dict(b=dict(r=[8, 34, 0], p=[0, -1, 0]), h=[0, -28, 0], ra=dict(r=[-30, 60, 0], b=-90), la=dict(r=[10, 0, -20], b=-20), **legs(14, 7))),
    (8, "outexpo", dict(b=dict(r=[4, -30, 0], p=[0, -1, -1]), h=[0, 24, 0], ra=dict(r=[-66, -10, 64], b=-6), la=dict(r=[-10, 0, -34], b=-30))),
    (15, "inoutquad", REST),
])

# Arms crossed on the chest, chin down, perfectly still. The statue covers the rest.
anim("stone_form", 46, [
    (0, "linear", REST),
    (2, "outexpo", dict(b=dict(r=[0, 0, 0], p=[0, 0, 0]), h=[18, 0, 0], ra=dict(r=[-46, -34, 0], b=-104), la=dict(r=[-50, 34, 0], b=-104), **legs(0, 4))),
    (38, "linear", dict(h=[18, 0, 0], ra=dict(r=[-46, -34, 0], b=-104), la=dict(r=[-50, 34, 0], b=-104))),
    (46, "outback", REST),
])

# Wind them up like plates on sticks.
anim("orbit_wards", 14, [
    (0, "linear", REST),
    (4, "outcubic", dict(b=dict(r=[-4, 26, 0], p=[0, -1, 0]), h=[-6, -20, 0], ra=dict(r=[-150, 0, 20], b=-40), la=dict(r=[-20, 0, -30], b=-40), **legs(12, 8))),
    (8, "outback", dict(b=dict(r=[2, -14, 0], p=[0, -1, 0]), h=[0, 10, 0], ra=dict(r=[-60, 0, 74], b=-20), la=dict(r=[-60, 0, -74], b=-20))),
    (14, "inoutquad", REST),
])

# Throw the line, then hang from it.
anim("golden_thread", 22, [
    (0, "linear", dict(ra=dict(r=[-40, 0, 20], b=-80))),
    (3, "outexpo", dict(b=dict(r=[14, -26, 0], p=[0, 0, -2]), h=[-14, 22, 0], ra=dict(r=[-104, -12, 0], b=0), la=dict(r=[36, 0, -30], b=-20), rl=dict(r=[-20, 0, 4], b=20), ll=dict(r=[24, 0, -4], b=20))),
    (7, "outquad", dict(b=dict(r=[52, -10, 0], p=[0, 1, -3]), h=[-46, 8, 0], ra=dict(r=[-150, -6, 0], b=0), la=dict(r=[44, 0, -26], b=-10), rl=dict(r=[34, 0, 4], b=20), ll=dict(r=[12, 0, -4], b=50))),
    (16, "inoutsine", dict(b=dict(r=[44, 10, 0], p=[0, 1, -3]), h=[-40, -8, 0], ra=dict(r=[-146, 0, 0], b=-10), rl=dict(r=[14, 0, 4], b=50), ll=dict(r=[36, 0, -4], b=20))),
    (22, "inoutquad", REST),
])

# Wide open, then one clap.
anim("trading_places", 13, [
    (0, "linear", REST),
    (3, "outquad", dict(b=dict(r=[-10, 0, 0], p=[0, 0, 1]), h=[4, 0, 0], ra=dict(r=[-70, 46, 0], b=-10), la=dict(r=[-70, -46, 0], b=-10), **legs(8, 7))),
    (5, "inexpo", dict(b=dict(r=[10, 0, 0], p=[0, -1, -1]), h=[-6, 0, 0], ra=dict(r=[-84, -28, 0], b=-16), la=dict(r=[-84, 28, 0], b=-16), **legs(14, 7))),
    (8, "outquad", dict(ra=dict(r=[-84, -20, 0], b=-20), la=dict(r=[-84, 20, 0], b=-20))),
    (13, "inoutquad", REST),
])

# A finger to the lips, then the flat of the hand.
anim("hush", 22, [
    (0, "linear", REST),
    (4, "outcubic", dict(b=dict(r=[-4, 18, 0], p=[0, 0, 0]), h=[8, -10, 0], ra=dict(r=[-100, -36, 0], b=-92), la=dict(r=[8, 0, -14], b=-20), **legs(6, 5))),
    (9, "inoutsine", dict(h=[10, -10, 0], ra=dict(r=[-102, -38, 0], b=-96))),
    (12, "outexpo", dict(b=dict(r=[10, -24, 0], p=[0, -1, -3]), h=[-8, 20, 0], ra=dict(r=[-90, -10, 0], b=0), la=dict(r=[24, 0, -30], b=-40), **legs(20, 6, 20))),
    (17, "inoutsine", dict(ra=dict(r=[-88, 14, 0], b=0))),
    (22, "inoutquad", REST),
])

# Press a palm to the ground and twist the roots out of it.
anim("thorn_circle", 17, [
    (0, "linear", REST),
    (5, "outcubic", dict(b=dict(r=[48, 20, 0], p=[0, -8, -2]), h=[-40, -14, 0], ra=dict(r=[-70, 0, 6], b=0), la=dict(r=[24, 0, -40], b=-40), rl=dict(r=[-84, 0, 6], b=100), ll=dict(r=[-20, 0, -6], b=86))),
    (8, "linear", dict(b=dict(r=[50, 14, 0], p=[0, -8.4, -2]), ra=dict(r=[-72, 24, 6], b=0))),
    (10, "outback", dict(b=dict(r=[10, -12, 0], p=[0, -3, 0]), h=[-12, 8, 0], ra=dict(r=[-120, 0, 24], b=-60), la=dict(r=[-40, 0, -40], b=-40), **legs(28, 9))),
    (17, "inoutquad", REST),
])

# Two fingers draw the hair, hold it high, and let go.
anim("damocles", 20, [
    (0, "linear", REST),
    (6, "outcubic", dict(b=dict(r=[-10, 16, 0], p=[0, 0, 1]), h=[-20, -12, 0], ra=dict(r=[-168, 0, 10], b=-10), la=dict(r=[10, 0, -24], b=-30), **legs(6, 7))),
    (10, "inoutsine", dict(h=[-22, -12, 0], ra=dict(r=[-172, 0, 12], b=0))),
    (12, "outexpo", dict(b=dict(r=[12, -16, 0], p=[0, -1, -2]), h=[-8, 14, 0], ra=dict(r=[-84, -14, 0], b=0), **legs(16, 6, 14))),
    (20, "inoutquad", REST),
])


def _hands():
    keys = [(0, "linear", REST),
            (7, "outcubic", dict(b=dict(r=[14, 0, 0], p=[0, -5, 1]), h=[-12, 0, 0], ra=dict(r=[30, 0, 16], b=-126), la=dict(r=[30, 0, -16], b=-126), **legs(46, 14)))]
    for i in range(7):
        lead, back = dict(r=[-92, -10 if i % 2 == 0 else 10, 0], b=0), dict(r=[22, 0, 14 if i % 2 else -14], b=-120)
        side = 1 if i % 2 == 0 else -1
        keys.append((10 + i * 3, "outquad", dict(b=dict(r=[16, -26 * side, 0], p=[0, -5, -2]), h=[-12, 24 * side, 0], ra=lead if side > 0 else back, la=back if side > 0 else lead)))
    keys += [(31, "outquad", dict(b=dict(r=[6, 0, 0], p=[0, -5, 2]), h=[-4, 0, 0], ra=dict(r=[34, 0, 12], b=-126), la=dict(r=[34, 0, -12], b=-126))),
             (33, "outexpo", dict(b=dict(r=[24, 0, 0], p=[0, -4, -5]), h=[-20, 0, 0], ra=dict(r=[-88, -8, 0], b=0), la=dict(r=[-88, 8, 0], b=0), **legs(42, 10, 26))),
             (39, "inoutsine", dict(ra=dict(r=[-86, -8, 0], b=-6), la=dict(r=[-86, 8, 0], b=-6))),
             (45, "inoutquad", REST)]
    return keys


anim("thousand_hands", 45, _hands())

# A dismissive flick.
anim("counterspell", 16, [
    (0, "linear", dict(ra=dict(r=[-80, -40, 0], b=-80))),
    (2, "outexpo", dict(b=dict(r=[-4, -24, 0], p=[0, 0, 0]), h=[2, 22, 0], ra=dict(r=[-92, 10, 40], b=0), la=dict(r=[14, 0, -20], b=-60), **legs(8, 6, 8))),
    (8, "inoutsine", dict(ra=dict(r=[-88, 14, 46], b=-8))),
    (16, "inoutquad", REST),
])

# Straight down through the floor, and back up fist first.
anim("shadow_swim", 34, [
    (0, "linear", REST),
    (2, "inexpo", dict(b=dict(r=[30, 0, 0], p=[0, -12, 0]), h=[-20, 0, 0], ra=dict(r=[-150, 0, 10], b=0), la=dict(r=[-150, 0, -10], b=0), **legs(60, 8))),
    (28, "linear", dict(b=dict(r=[30, 0, 0], p=[0, -12, 0]), ra=dict(r=[-150, 0, 10], b=0), la=dict(r=[-150, 0, -10], b=0), **legs(60, 8))),
    (30, "outback", dict(b=dict(r=[-10, -20, 0], p=[0, 2, 0]), h=[-16, 14, 0], ra=dict(r=[-166, 0, 8], b=0), la=dict(r=[16, 0, -40], b=-20), **legs(8, 6))),
    (34, "inoutquad", REST),
])

# Press a thumb to their forehead from across the room.
anim("echo_of_pain", 18, [
    (0, "linear", REST),
    (6, "outcubic", dict(b=dict(r=[0, 40, 0], p=[0, -1, 1]), h=[0, -36, 0], ra=dict(r=[-60, 30, 30], b=-110), la=dict(r=[-90, 0, 0], b=-20), **legs(12, 7, -8))),
    (9, "outexpo", dict(b=dict(r=[12, -28, 0], p=[0, -2, -3]), h=[-10, 26, 0], ra=dict(r=[-92, -10, 0], b=0), la=dict(r=[20, 0, -30], b=-60), **legs(22, 6, 22))),
    (12, "outquad", dict(ra=dict(r=[-92, -10, 40], b=0))),
    (18, "inoutquad", REST),
])

# Hand on heart, then held out.
anim("sympathy", 20, [
    (0, "linear", REST),
    (6, "outcubic", dict(b=dict(r=[14, 10, 0], p=[0, -1, 0]), h=[16, -6, 0], ra=dict(r=[-50, -44, 0], b=-98), la=dict(r=[-10, 0, -16], b=-20), **legs(10, 6))),
    (11, "outexpo", dict(b=dict(r=[-6, -16, 0], p=[0, 0, -2]), h=[-6, 14, 0], ra=dict(r=[-86, 6, 0], b=-6), la=dict(r=[-46, 40, 0], b=-94), **legs(14, 6, 14))),
    (15, "inoutsine", dict(ra=dict(r=[-80, 0, 8], b=-20))),
    (20, "inoutquad", REST),
])

# Take hold of the ground and turn it over.
anim("upside_down", 18, [
    (0, "linear", REST),
    (5, "outcubic", dict(b=dict(r=[24, 0, 0], p=[0, -4, 0]), h=[-18, 0, 0], ra=dict(r=[-60, -10, 40], b=-20), la=dict(r=[-60, 10, -40], b=-20), **legs(34, 11))),
    (10, "outexpo", dict(b=dict(r=[-16, 0, 0], p=[0, 1, 2]), h=[-14, 0, 0], ra=dict(r=[-150, 0, 34], b=-20), la=dict(r=[-150, 0, -34], b=-20), **legs(4, 9))),
    (18, "inoutquad", REST),
])

# A puppeteer: hands high, then alternately lifting while the strings hold.
anim("puppet_strings", 66, [
    (0, "linear", REST),
    (8, "outcubic", dict(b=dict(r=[-6, 0, 0], p=[0, 0, 1]), h=[10, 0, 0], ra=dict(r=[-112, -14, 0], b=-40), la=dict(r=[-112, 14, 0], b=-40), **legs(8, 7))),
    (12, "outback", dict(h=[14, 0, 0], ra=dict(r=[-78, -6, 0], b=-30), la=dict(r=[-124, 6, 0], b=-40))),
    (22, "inoutsine", dict(ra=dict(r=[-118, -6, 0], b=-40), la=dict(r=[-80, 6, 0], b=-30))),
    (32, "inoutsine", dict(ra=dict(r=[-80, -10, 0], b=-30), la=dict(r=[-116, 10, 0], b=-46))),
    (42, "inoutsine", dict(ra=dict(r=[-116, -6, 0], b=-46), la=dict(r=[-82, 6, 0], b=-30))),
    (54, "inoutsine", dict(ra=dict(r=[-86, -6, 0], b=-36), la=dict(r=[-108, 6, 0], b=-40))),
    (66, "inoutquad", REST),
])
anim("puppet", 56, [
    (0, "linear", REST),
    (3, "outback", dict(b=dict(r=[6, 0, 6], p=[0, 1, 0]), h=[34, 0, 14], ra=dict(r=[-20, 0, 92], b=-70), la=dict(r=[-10, 0, -78], b=-90), rl=dict(r=[-10, 0, 10], b=14), ll=dict(r=[6, 0, -8], b=20))),
    (14, "inoutsine", dict(b=dict(r=[4, 0, -8], p=[0, 1, 0]), h=[30, 0, -16], ra=dict(r=[-16, 0, 70], b=-94), la=dict(r=[-20, 0, -96], b=-60), rl=dict(r=[8, 0, 8], b=20), ll=dict(r=[-14, 0, -10], b=14))),
    (26, "inoutsine", dict(b=dict(r=[6, 0, 6], p=[0, 1, 0]), h=[34, 0, 14], ra=dict(r=[-20, 0, 96], b=-60), la=dict(r=[-10, 0, -70], b=-96), rl=dict(r=[-14, 0, 10], b=14), ll=dict(r=[8, 0, -8], b=20))),
    (40, "inoutsine", dict(b=dict(r=[4, 0, -8], p=[0, 1, 0]), h=[30, 0, -16], ra=dict(r=[-16, 0, 72], b=-90), la=dict(r=[-20, 0, -92], b=-64))),
    (56, "inoutquad", REST),
])

# Down on one knee with open hands.
anim("sanctuary", 26, [
    (0, "linear", REST),
    (6, "outcubic", dict(b=dict(r=[10, 0, 0], p=[0, -6.5, 0]), h=[14, 0, 0], ra=dict(r=[-54, 0, 24], b=-30), la=dict(r=[-54, 0, -24], b=-30), rl=dict(r=[-88, 0, 5], b=92), ll=dict(r=[2, 0, -5], b=88))),
    (18, "inoutsine", dict(b=dict(r=[-4, 0, 0], p=[0, -6.5, 0]), h=[-16, 0, 0], ra=dict(r=[-60, 0, 44], b=-20), la=dict(r=[-60, 0, -44], b=-20), rl=dict(r=[-88, 0, 5], b=92), ll=dict(r=[2, 0, -5], b=88))),
    (26, "inoutquad", REST),
])

# Hands locked into a dog's head, thrown at the floor.
anim("shadow_hounds", 21, [
    (0, "linear", REST),
    (5, "outcubic", dict(b=dict(r=[4, 0, 0], p=[0, -2, 0]), h=[8, 0, 0], ra=dict(r=[-78, -30, 0], b=-46), la=dict(r=[-78, 30, 0], b=-46), **legs(22, 10))),
    (9, "linear", dict(h=[10, 0, 0], ra=dict(r=[-82, -32, 0], b=-48), la=dict(r=[-82, 32, 0], b=-48))),
    (12, "outexpo", dict(b=dict(r=[34, 0, 0], p=[0, -5, -3]), h=[-30, 0, 0], ra=dict(r=[-60, -24, 0], b=0), la=dict(r=[-60, 24, 0], b=0), **legs(42, 11, 14))),
    (21, "inoutquad", REST),
])

# One arm holds the place, the other draws the circle.
anim("doorways", 14, [
    (0, "linear", REST),
    (2, "outquad", dict(b=dict(r=[0, 12, 0], p=[0, -1, 0]), h=[0, -8, 0], la=dict(r=[-90, 0, 0], b=0), ra=dict(r=[-130, 0, 30], b=-10), **legs(12, 7, 10))),
    (4, "linear", dict(ra=dict(r=[-90, 0, 60], b=-10))),
    (6, "linear", dict(ra=dict(r=[-50, -20, 10], b=-10))),
    (8, "linear", dict(ra=dict(r=[-100, -40, 0], b=-10))),
    (14, "inoutquad", REST),
])

# Reach up, take a fistful of sky, and pull.
anim("starfall", 25, [
    (0, "linear", REST),
    (9, "outcubic", dict(b=dict(r=[-22, 0, 0], p=[0, 1, 2]), h=[-34, 0, 0], ra=dict(r=[-168, 0, 26], b=0), la=dict(r=[-168, 0, -26], b=0), **legs(4, 8))),
    (12, "inoutsine", dict(ra=dict(r=[-172, 0, 14], b=-26), la=dict(r=[-172, 0, -14], b=-26))),
    (14, "outexpo", dict(b=dict(r=[30, 0, 0], p=[0, -4, -2]), h=[-24, 0, 0], ra=dict(r=[-50, 0, 24], b=-10), la=dict(r=[-50, 0, -24], b=-10), **legs(36, 11))),
    (25, "inoutquad", REST),
])

# Sight along one arm. The other hand gathers it all in, and then there is a great deal of recoil.
anim("unmaking", 44, [
    (0, "linear", REST),
    (8, "outcubic", dict(b=dict(r=[2, 58, 0], p=[0, -2, 1]), h=[0, -54, 0], la=dict(r=[-90, -50, 0], b=0), ra=dict(r=[-86, 40, 10], b=-110), **legs(24, 9, -12))),
    (19, "inoutsine", dict(b=dict(r=[0, 64, 0], p=[0, -3, 2]), h=[2, -60, 0], la=dict(r=[-90, -56, 0], b=0), ra=dict(r=[-84, 60, 16], b=-122), **legs(30, 9, -14))),
    (24, "inexpo", dict(b=dict(r=[6, 40, 0], p=[0, -3, 0]), ra=dict(r=[-92, -20, 0], b=-10))),
    (26, "outexpo", dict(b=dict(r=[-26, 30, 0], p=[0, -2, 6]), h=[14, -26, 0], ra=dict(r=[-120, -14, 0], b=0), la=dict(r=[-110, -20, 0], b=-20), **legs(28, 9, -30))),
    (34, "inoutsine", dict(b=dict(r=[-18, 26, 0], p=[0, -2, 5]), ra=dict(r=[-100, -10, 0], b=-20))),
    (44, "inoutquad", REST),
])

# Fingers woven in front of the chest, then thrown open like doors.
anim("inner_sanctum", 30, [
    (0, "linear", REST),
    (6, "outcubic", dict(b=dict(r=[6, 0, 0], p=[0, -1, 0]), h=[14, 0, 0], ra=dict(r=[-66, -36, 0], b=-76), la=dict(r=[-66, 36, 0], b=-76), **legs(12, 7))),
    (17, "inoutsine", dict(b=dict(r=[10, 0, 0], p=[0, -2, 0]), h=[18, 0, 0], ra=dict(r=[-72, -38, 0], b=-82), la=dict(r=[-72, 38, 0], b=-82), **legs(18, 8))),
    (20, "outexpo", dict(b=dict(r=[-14, 0, 0], p=[0, 0, 1]), h=[-14, 0, 0], ra=dict(r=[-70, 0, 88], b=0), la=dict(r=[-70, 0, -88], b=0), **legs(8, 11))),
    (30, "inoutquad", REST),
])


# ---------------------------------------------------------------- Mythics: each holds its relic in the right hand

# Both hands on the hilt, all the way up, and all the way down.
anim("worldsplitter", 58, [
    (0, "linear", REST),
    (9, "outcubic", dict(b=dict(r=[-6, 0, 0], p=[0, -1, 1]), h=[-12, 0, 0], ra=dict(r=[-110, -24, 0], b=-30), la=dict(r=[-110, 24, 0], b=-30), **legs(20, 10, 10))),
    (22, "inoutsine", dict(b=dict(r=[-20, 0, 0], p=[0, 1, 3]), h=[-26, 0, 0], ra=dict(r=[-176, -20, 0], b=-16), la=dict(r=[-176, 20, 0], b=-16), **legs(10, 11, 16))),
    (30, "inoutsine", dict(b=dict(r=[-26, 0, 0], p=[0, 1.5, 4]), h=[-22, 0, 0], ra=dict(r=[-190, -18, 0], b=-22), la=dict(r=[-190, 18, 0], b=-22))),
    (34, "inexpo", dict(b=dict(r=[52, 0, 0], p=[0, -7, -6]), h=[-40, 0, 0], ra=dict(r=[-62, -22, 0], b=0), la=dict(r=[-62, 22, 0], b=0), **legs(56, 12, 34))),
    (46, "inoutsine", dict(b=dict(r=[48, 0, 0], p=[0, -7, -6]), h=[-34, 0, 0], ra=dict(r=[-58, -22, 0], b=-6), la=dict(r=[-58, 22, 0], b=-6))),
    (58, "inoutquad", REST),
])

# A lungful, the horn to the lips, and an arm flung forward.
anim("wild_hunt", 38, [
    (0, "linear", REST),
    (6, "outcubic", dict(b=dict(r=[-10, 10, 0], p=[0, 0, 1]), h=[-14, -6, 0], ra=dict(r=[-96, -30, 0], b=-88), la=dict(r=[10, 0, -20], b=-20), **legs(8, 8))),
    (14, "inoutsine", dict(b=dict(r=[-24, 6, 0], p=[0, 1, 2]), h=[-34, -4, 0], ra=dict(r=[-126, -30, 0], b=-80), la=dict(r=[20, 0, -44], b=-10), **legs(4, 9))),
    (22, "inoutsine", dict(b=dict(r=[-20, 0, 0], p=[0, 1, 2]), h=[-30, 0, 0], ra=dict(r=[-122, -30, 0], b=-82), la=dict(r=[16, 0, -50], b=-10))),
    (25, "outexpo", dict(b=dict(r=[18, 30, 0], p=[0, -2, -4]), h=[-14, -26, 0], ra=dict(r=[20, 0, 40], b=-40), la=dict(r=[-96, 8, 0], b=0), **legs(30, 8, 26))),
    (38, "inoutquad", REST),
])

# One slow swing of a handbell, held out at arm's length.
anim("death_knell", 30, [
    (0, "linear", REST),
    (7, "outcubic", dict(b=dict(r=[4, 0, 0], p=[0, 0, 0]), h=[26, 0, 0], ra=dict(r=[-118, 0, 14], b=-14), la=dict(r=[-40, 40, 0], b=-94), **legs(4, 4))),
    (13, "inoutsine", dict(ra=dict(r=[-124, 0, 46], b=-10), h=[28, 0, 0])),
    (20, "inoutsine", dict(ra=dict(r=[-112, 0, -22], b=-10), h=[-8, 0, 0])),
    (25, "inoutsine", dict(ra=dict(r=[-112, 0, 16], b=-10))),
    (30, "inoutquad", REST),
])

# The mask goes on. The shoulders go back. They are no longer quite the same size.
anim("colossus", 32, [
    (0, "linear", REST),
    (7, "outcubic", dict(b=dict(r=[30, 0, 0], p=[0, -4, 0]), h=[30, 0, 0], ra=dict(r=[-112, -34, 0], b=-96), la=dict(r=[-112, 34, 0], b=-96), **legs(30, 9))),
    (15, "linear", dict(b=dict(r=[34, 0, 0], p=[0, -5, 0]), h=[34, 0, 0], ra=dict(r=[-116, -36, 0], b=-98), la=dict(r=[-116, 36, 0], b=-98))),
    (20, "outexpo", dict(b=dict(r=[-22, 0, 0], p=[0, 2, 2]), h=[-34, 0, 0], ra=dict(r=[-30, 0, 78], b=-70), la=dict(r=[-30, 0, -78], b=-70), **legs(18, 16))),
    (26, "inoutsine", dict(b=dict(r=[-18, 0, 0], p=[0, 1, 2]), ra=dict(r=[-24, 0, 70], b=-84), la=dict(r=[-24, 0, -70], b=-84))),
    (32, "inoutquad", REST),
])

# Hold it up, look at it, turn it over.
anim("standstill", 28, [
    (0, "linear", REST),
    (7, "outcubic", dict(b=dict(r=[-4, 14, 0], p=[0, 0, 0]), h=[-16, -10, 0], ra=dict(r=[-122, -14, 0], b=-26), la=dict(r=[20, 0, -10], b=-70), **legs(6, 5))),
    (17, "inoutsine", dict(b=dict(r=[-6, 10, 0], p=[0, 0, 1]), h=[-24, -8, 0], ra=dict(r=[-140, -10, 0], b=-10))),
    (23, "inoutexpo", dict(b=dict(r=[0, -10, 0], p=[0, -1, -1]), h=[-6, 8, 0], ra=dict(r=[-96, 0, 30], b=0), **legs(12, 6, 8))),
    (28, "inoutquad", REST),
])


# Reach for it, close the fist on it, haul it down out of the sky, and stay down with the weight of it.
anim("heavenfall", 52, [
    (0, "linear", REST),
    (9, "outcubic", dict(b=dict(r=[-10, 26, 0], p=[0, 0, 1]), h=[-40, -18, 0], ra=dict(r=[-164, 4, 8], b=0), la=dict(r=[16, 0, -30], b=-30), **legs(8, 10, 8))),
    (15, "outexpo", dict(b=dict(r=[-14, 28, 0], p=[0, -1, 2]), h=[-42, -20, 0], ra=dict(r=[-156, 4, 12], b=-34), la=dict(r=[-20, 0, -40], b=-80), **legs(18, 12, 10))),
    (19, "inoutsine", dict(ra=dict(r=[-159, 1, 14], b=-38), b=dict(r=[-15, 30, 2], p=[0, -1.2, 2]))),
    (23, "inoutsine", dict(ra=dict(r=[-153, 6, 10], b=-42), b=dict(r=[-17, 30, -2], p=[0, -1.4, 2]))),
    (27, "inoutsine", dict(ra=dict(r=[-160, 1, 14], b=-46), b=dict(r=[-19, 32, 2], p=[0, -1.8, 3]), h=[-44, -22, 0], **legs(26, 13, 12))),
    (33, "outexpo", dict(b=dict(r=[46, -38, 0], p=[0, -5, -4]), h=[-34, 30, 0], ra=dict(r=[-34, -46, 0], b=-10), la=dict(r=[58, 0, -40], b=-20), **legs(56, 13, 26))),
    (43, "outsine", dict(b=dict(r=[42, -34, 0], p=[0, -4.8, -4]), h=[-38, 28, 0], ra=dict(r=[-28, -40, 0], b=-16), **legs(54, 13, 24))),
    (52, "inoutquad", REST),
])


def _chant():
    """Arms spread over the stones, rising a little with every breath, for as long as it takes."""
    keys = [(0, "linear", REST), (14, "outcubic", dict(b=dict(r=[10, 0, 0], p=[0, -1, 0]), h=[18, 0, 0], ra=dict(r=[-50, 0, 40], b=-20), la=dict(r=[-50, 0, -40], b=-20), **legs(12, 8)))]
    for k in range(9):
        up = k * 6 + (10 if k % 2 == 0 else 0)
        keys.append((36 + k * 24, "inoutsine", dict(b=dict(r=[6 - k, 4 if k % 2 else -4, 0], p=[0, -1, 0]), h=[16 - k * 4, 0, 0], ra=dict(r=[-56 - up, 0, 40 - k], b=-24), la=dict(r=[-56 - up, 0, -40 + k], b=-24))))
    return keys + [(262, "inoutquad", REST)]


anim("ritual", 262, _chant())
# Leaning into it with everything, both palms out, shaking.
anim("ritual_bind", 82, [
    (0, "linear", REST),
    (6, "outexpo", dict(b=dict(r=[26, 0, 0], p=[0, -3, -4]), h=[-16, 0, 0], ra=dict(r=[-92, -12, 0], b=-14), la=dict(r=[-92, 12, 0], b=-14), **legs(34, 9, 26)))]
    + [(6 + k * 4, "inoutsine", dict(b=dict(r=[27 + k * 0.4, 2 if k % 2 else -2, 0], p=[0, -3 - k * 0.1, -4]), h=[-16, -2 if k % 2 else 2, 0], ra=dict(r=[-92, -12 + (3 if k % 2 else -3), 0], b=-14 - k), la=dict(r=[-92, 12 + (3 if k % 2 else -3), 0], b=-14 - k))) for k in range(1, 17)]
    + [(74, "outexpo", dict(b=dict(r=[-20, 0, 0], p=[0, 1, 3]), h=[-24, 0, 0], ra=dict(r=[-150, 0, 40], b=0), la=dict(r=[-150, 0, -40], b=0), **legs(4, 9))), (82, "inoutquad", REST)])


def write_rig():
    """A player rig with every animation on it, to open in Blockbench."""
    spec = importlib.util.spec_from_file_location("art", os.path.join(ROOT, "tools/art.py"))
    art = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(art)
    from PIL import Image
    m = art.Model("magus_player", 64, 64)
    m.layers["base"] = Image.open(os.path.join(ROOT, "src/main/resources/assets/projectmagus/textures/entity/mage/storm_caller.png"))
    parts = dict(head=((0, 24, 0), (-4, 24, -4), (8, 8, 8), (0, 0)), torso=((0, 24, 0), (-4, 12, -2), (8, 12, 4), (16, 16)),
                 right_arm=((-5, 22, 0), (-8, 12, -2), (4, 12, 4), (40, 16)), left_arm=((5, 22, 0), (4, 12, -2), (4, 12, 4), (32, 48)),
                 right_leg=((-1.9, 12, 0), (-3.9, 0, -2), (4, 12, 4), (0, 16)), left_leg=((1.9, 12, 0), (-0.1, 0, -2), (4, 12, 4), (16, 48)))
    m.bone("body", (0, 12, 0))
    for name, (pivot, origin, size, uv) in parts.items():
        m.bone(name, pivot, "body")
        m.cube(name, origin, size, None, same_uv=uv)
    animations = []
    for name, data in ANIMS.items():
        animators = {}
        for bone, channels in data["bones"].items():
            frames = []
            for channel, keys in channels.items():
                for time, key in keys.items():
                    vector = key.get("vector", [key.get("value", 0), 0, 0])
                    frames.append(dict(channel=channel, data_points=[dict(zip("xyz", map(str, vector)))], uuid=art.uid(name + bone + channel + time),
                                       time=float(time), color=-1, interpolation="linear", easing=key["easing"]))
            animators[art.uid("magus_player" + bone)] = dict(name=bone, type="bone", keyframes=frames)
        animations.append(dict(uuid=art.uid("anim" + name), name=name, loop="loop" if data.get("loop") is True else "once", override=False,
                               length=data["animation_length"], snapping=20, selected=False, animators=animators))
    json.dump(m.bbmodel(animations), open(os.path.join(ROOT, "blockbench/magus_player.bbmodel"), "w"), indent="\t")


# ---------------------------------------------------------------- fists
# Quick and snappy: each lands on the tick Strikes.java says it does, and settles into a guard the next can start from.
GUARD_UP = dict(b=dict(r=[8, 18, 0], p=[0, -1.8, 0]), h=[-4, -18, 0], ra=dict(r=[-66, -20, 6], b=-70), la=dict(r=[-72, 22, -8], b=-72), **legs(18, 7, 9))
anim("strike_jab", 11, [
    (0, "linear", dict(la=dict(r=[-60, 24, -10], b=-86))),
    (3, "outexpo", dict(b=dict(r=[12, -30, 0], p=[0, -1.6, -3]), h=[-8, 28, 0], la=dict(r=[-92, -8, 0], b=0), ra=dict(r=[-54, -24, 8], b=-88), **legs(20, 6, 16))),
    (6, "outquad", dict(la=dict(r=[-84, 6, -4], b=-22))),
    (11, "inoutquad", GUARD_UP),
])
anim("strike_cross", 11, [
    (0, "linear", dict(ra=dict(r=[-56, -26, 10], b=-88))),
    (3, "outexpo", dict(b=dict(r=[15, 42, 0], p=[0, -2, -4]), h=[-8, -38, 0], ra=dict(r=[-94, 6, 0], b=0), la=dict(r=[-50, 26, -10], b=-90), **legs(24, 7, 22))),
    (6, "outquad", dict(ra=dict(r=[-86, -8, 4], b=-22))),
    (11, "inoutquad", GUARD_UP),
])
# Both palms, with everything behind them.
anim("strike_heavy", 18, [
    (0, "linear", dict(ra=dict(r=[-30, -20, 24], b=-96), la=dict(r=[-30, 20, -24], b=-96))),
    (2, "outquad", dict(b=dict(r=[-10, 0, 0], p=[0, -1, 1]), ra=dict(r=[-20, -16, 28], b=-110), la=dict(r=[-20, 16, -28], b=-110), **legs(16, 7))),
    (4, "outexpo", dict(b=dict(r=[26, 0, 0], p=[0, -3, -5]), h=[-20, 0, 0], ra=dict(r=[-96, -12, 0], b=0), la=dict(r=[-96, 12, 0], b=0), **legs(34, 8, 26))),
    (9, "outquad", dict(ra=dict(r=[-90, -14, 4], b=-10), la=dict(r=[-90, 14, -4], b=-10))),
    (18, "inoutquad", REST),
])
# Down, then up through the chin.
anim("strike_launcher", 18, [
    (0, "linear", dict(ra=dict(r=[-10, 0, 14], b=-50))),
    (2, "outquad", dict(b=dict(r=[26, 24, 0], p=[0, -5, -1]), h=[-22, -20, 0], ra=dict(r=[24, 0, 16], b=-60), la=dict(r=[-60, 24, -8], b=-80), **legs(46, 8, 8))),
    (4, "outexpo", dict(b=dict(r=[-16, -26, 0], p=[0, 2.4, -3]), h=[-18, 22, 0], ra=dict(r=[-172, 0, 4], b=-18), la=dict(r=[10, 0, -30], b=-40), rl=dict(r=[10, 0, 4], b=6), ll=dict(r=[-40, 0, -4], b=64))),
    (10, "inoutsine", dict(b=dict(r=[-10, -20, 0], p=[0, 1, -2]), ra=dict(r=[-160, 0, 10], b=-26))),
    (18, "inoutquad", REST),
])
# Drop low and scythe a leg round.
anim("strike_sweep", 21, [
    (0, "linear", REST),
    (5, "outquad", dict(b=dict(r=[24, 60, 0], p=[0, -7, 0]), h=[-16, -50, 0], ra=dict(r=[-20, 0, 40], b=-30), la=dict(r=[-40, 0, -40], b=-30), rl=dict(r=[-70, 0, 14], b=110), ll=dict(r=[-74, 0, -10], b=116))),
    (8, "outexpo", dict(b=dict(r=[14, -80, 0], p=[0, -8, -2]), h=[-10, 60, 0], ra=dict(r=[30, 0, 40], b=-10), la=dict(r=[-60, 0, -50], b=-20), rl=dict(r=[-84, -20, 30], b=0), ll=dict(r=[-76, 0, -10], b=122))),
    (13, "outquad", dict(b=dict(r=[14, -110, 0], p=[0, -7, -2]), rl=dict(r=[-70, -20, 34], b=16))),
    (21, "inoutquad", REST),
])
# A side kick, hip first.
anim("strike_shove", 18, [
    (0, "linear", REST),
    (2, "outquad", dict(b=dict(r=[0, 50, 0], p=[0, 0, 0]), h=[0, -44, 0], rl=dict(r=[-96, 0, 10], b=110), ll=dict(r=[-8, 0, -4], b=14), ra=dict(r=[-50, 0, 20], b=-80), la=dict(r=[-60, 0, -20], b=-80))),
    (4, "outexpo", dict(b=dict(r=[-26, 62, 0], p=[0, 0, -4]), h=[18, -54, 0], rl=dict(r=[-104, 0, 22], b=0), ll=dict(r=[10, 0, -4], b=10), ra=dict(r=[10, 0, 34], b=-40), la=dict(r=[-70, 0, -30], b=-60))),
    (9, "outquad", dict(rl=dict(r=[-92, 0, 20], b=20))),
    (18, "inoutquad", REST),
])
anim("guard", 12, [
    (0, "linear", dict(ra=dict(r=[-90, -34, 0], b=-100), la=dict(r=[-90, 34, 0], b=-100))),
    (2, "outexpo", dict(b=dict(r=[-10, 0, 0], p=[0, -2.4, 3]), h=[10, 0, 0], ra=dict(r=[-104, -38, 0], b=-104), la=dict(r=[-104, 38, 0], b=-104), **legs(24, 8, -8))),
    (12, "inoutquad", REST),
])
# A quick kick at the shins from a crouch.
anim("strike_poke", 13, [
    (0, "linear", REST),
    (2, "outquad", dict(b=dict(r=[14, 20, 0], p=[0, -5, 1]), h=[-10, -18, 0], ra=dict(r=[-50, -20, 10], b=-90), la=dict(r=[-50, 24, -12], b=-90), rl=dict(r=[-66, 0, 8], b=110), ll=dict(r=[-62, 0, -8], b=104))),
    (5, "outexpo", dict(b=dict(r=[-8, 30, 0], p=[0, -6, -1]), h=[8, -28, 0], ra=dict(r=[-40, -20, 14], b=-96), la=dict(r=[10, 0, -34], b=-30), rl=dict(r=[-74, 0, 4], b=0), ll=dict(r=[-70, 0, -10], b=118))),
    (8, "outquad", dict(rl=dict(r=[-66, 0, 6], b=26))),
    (13, "inoutquad", REST),
])
# Right down, then everything into the chin, off the floor with it.
anim("strike_uppercut", 22, [
    (0, "linear", REST),
    (4, "outquad", dict(b=dict(r=[34, 30, 0], p=[0, -7, 0]), h=[-28, -24, 0], ra=dict(r=[34, 0, 18], b=-70), la=dict(r=[-64, 24, -8], b=-84), **legs(60, 9, 6))),
    (6, "outexpo", dict(b=dict(r=[-22, -34, 0], p=[0, 4, -3]), h=[-24, 28, 0], ra=dict(r=[-178, 0, 2], b=-8), la=dict(r=[24, 0, -34], b=-30), rl=dict(r=[14, 0, 4], b=8), ll=dict(r=[-54, 0, -4], b=84))),
    (14, "inoutsine", dict(b=dict(r=[-14, -26, 0], p=[0, 1.5, -2]), ra=dict(r=[-166, 0, 8], b=-18), rl=dict(r=[6, 0, 4], b=10), ll=dict(r=[-26, 0, -4], b=40))),
    (22, "inoutquad", REST),
])
# Both hands up, long enough to see, then straight down.
anim("strike_overhead", 21, [
    (0, "linear", REST),
    (6, "outquad", dict(b=dict(r=[-20, 0, 0], p=[0, 1.6, 2]), h=[8, 0, 0], ra=dict(r=[-176, -8, 6], b=-34), la=dict(r=[-176, 8, -6], b=-34), **legs(8, 7, 8))),
    (9, "outexpo", dict(b=dict(r=[38, 0, 0], p=[0, -4, -5]), h=[-26, 0, 0], ra=dict(r=[-52, -16, 0], b=0), la=dict(r=[-52, 16, 0], b=0), **legs(40, 8, 26))),
    (14, "outquad", dict(b=dict(r=[34, 0, 0], p=[0, -3.6, -4]), ra=dict(r=[-46, -16, 2], b=-6), la=dict(r=[-46, 16, -2], b=-6))),
    (21, "inoutquad", REST),
])
# A heel dropped on them out of a jump.
anim("strike_jump", 11, [
    (0, "linear", dict(rl=dict(r=[-60, 0, 6], b=90))),
    (3, "outexpo", dict(b=dict(r=[-14, 24, 0], p=[0, 0, -2]), h=[20, -20, 0], ra=dict(r=[-30, 0, 60], b=-40), la=dict(r=[-60, 0, -50], b=-50), rl=dict(r=[-58, 0, 6], b=0), ll=dict(r=[-40, 0, -6], b=100))),
    (7, "outquad", dict(rl=dict(r=[-50, 0, 6], b=10))),
    (11, "inoutquad", REST),
])
# Knee up, and then the sole of the foot, straight out.
anim("strike_kick", 13, [
    (0, "linear", REST),
    (3, "outquad", dict(b=dict(r=[-4, 14, 0], p=[0, 0.4, 1]), h=[2, -12, 0], rl=dict(r=[-98, 0, 4], b=104), ll=dict(r=[-10, 0, -4], b=16), ra=dict(r=[-60, -18, 14], b=-88), la=dict(r=[-66, 22, -12], b=-84))),
    (5, "outexpo", dict(b=dict(r=[-20, 20, 0], p=[0, 0.4, -4]), h=[14, -18, 0], rl=dict(r=[-94, 0, 4], b=0), ll=dict(r=[8, 0, -4], b=12), ra=dict(r=[-10, 0, 30], b=-60), la=dict(r=[-70, 20, -20], b=-76))),
    (8, "outquad", dict(rl=dict(r=[-86, 0, 4], b=24))),
    (13, "inoutquad", GUARD_UP),
])
# Turns right round on one foot, and the other one arrives at head height.
anim("strike_roundhouse", 19, [
    (0, "linear", REST),
    (4, "outquad", dict(b=dict(r=[0, 70, 0], p=[0, 0, 1]), h=[0, -56, 0], rl=dict(r=[-70, 0, 24], b=100), ll=dict(r=[-6, 0, -4], b=14), ra=dict(r=[-50, 0, 30], b=-80), la=dict(r=[-70, 0, -30], b=-70))),
    (7, "outexpo", dict(b=dict(r=[-18, -50, 18], p=[0, 0.6, -3]), h=[10, 36, -14], rl=dict(r=[-124, -10, 20], b=0), ll=dict(r=[6, 0, -6], b=8), ra=dict(r=[34, 0, 44], b=-24), la=dict(r=[-80, 0, -50], b=-50))),
    (11, "outquad", dict(b=dict(r=[-10, -96, 12], p=[0, 0, -2]), h=[6, 60, -8], rl=dict(r=[-96, -10, 26], b=30))),
    (19, "inoutquad", REST),
])
# Short, and into the ribs.
anim("strike_body_blow", 12, [
    (0, "linear", dict(ra=dict(r=[-20, 0, 16], b=-96))),
    (2, "outquad", dict(b=dict(r=[26, 26, 0], p=[0, -6, 0]), h=[-20, -22, 0], ra=dict(r=[10, 0, 18], b=-112), la=dict(r=[-64, 24, -10], b=-90), **legs(58, 9, 8))),
    (4, "outexpo", dict(b=dict(r=[28, -28, 0], p=[0, -6, -4]), h=[-22, 24, 0], ra=dict(r=[-74, -10, 0], b=-6), la=dict(r=[-50, 26, -12], b=-96), **legs(60, 9, 22))),
    (7, "outquad", dict(ra=dict(r=[-66, -12, 4], b=-40))),
    (12, "inoutquad", REST),
])
# All of them, behind one foot.
anim("strike_flying_kick", 13, [
    (0, "linear", dict(rl=dict(r=[-80, 0, 4], b=100), ll=dict(r=[-50, 0, -4], b=90))),
    (4, "outexpo", dict(b=dict(r=[-38, 30, 0], p=[0, 1, -5]), h=[30, -26, 0], rl=dict(r=[-72, 0, 4], b=0), ll=dict(r=[-44, 0, -8], b=118), ra=dict(r=[20, 0, 44], b=-40), la=dict(r=[-66, 0, -40], b=-60))),
    (9, "outquad", dict(rl=dict(r=[-66, 0, 4], b=8))),
    (13, "inoutquad", REST),
])
# Reach, take hold, turn, and send them on their way.
anim("strike_throw", 24, [
    (0, "linear", REST),
    (3, "outquad", dict(b=dict(r=[-4, 0, 0], p=[0, -1, 1]), ra=dict(r=[-60, 24, 30], b=-70), la=dict(r=[-60, -24, -30], b=-70), **legs(14, 7))),
    (6, "outexpo", dict(b=dict(r=[16, 0, 0], p=[0, -2, -5]), h=[-10, 0, 0], ra=dict(r=[-92, 8, 0], b=-10), la=dict(r=[-92, -8, 0], b=-10), **legs(26, 8, 24))),
    (12, "inoutsine", dict(b=dict(r=[-8, 34, 0], p=[0, -3, 0]), h=[4, -26, 0], ra=dict(r=[-84, 10, 8], b=-70), la=dict(r=[-84, -10, -8], b=-70), **legs(30, 9))),
    (15, "outexpo", dict(b=dict(r=[24, -40, 0], p=[0, -2, -4]), h=[-14, 30, 0], ra=dict(r=[-104, -20, 10], b=0), la=dict(r=[-104, 20, -10], b=0), **legs(30, 8, 26))),
    (24, "inoutquad", REST),
])
# Caught by the collar.
anim("grabbed", 14, [
    (0, "linear", REST),
    (2, "outexpo", dict(b=dict(r=[-14, 0, 0], p=[0, 1.4, 0]), h=[-18, 0, 0], ra=dict(r=[-70, 20, 20], b=-60), la=dict(r=[-70, -20, -20], b=-60), rl=dict(r=[-10, 0, 8], b=20), ll=dict(r=[10, 0, -8], b=30))),
    (7, "inoutsine", dict(b=dict(r=[-10, 10, 0], p=[0, 1.8, 0]), rl=dict(r=[12, 0, 8], b=30), ll=dict(r=[-12, 0, -8], b=20))),
    (14, "inoutsine", dict(b=dict(r=[-14, -8, 0], p=[0, 1.4, 0]))),
])
# Forearms up in front of the face, and held there.
BLOCKING = dict(b=dict(r=[4, 0, 0], p=[0, -1.6, 1]), h=[8, 0, 0], ra=dict(r=[-96, -36, 0], b=-96), la=dict(r=[-96, 36, 0], b=-96), **legs(20, 8, 8))
anim("block", 10, [(0, "linear", {}), (3, "outquad", BLOCKING), (10, "linear", BLOCKING)], hold=True)
# The same from down on the haunches, with the hands over the shins.
BLOCKING_LOW = dict(b=dict(r=[18, 0, 0], p=[0, -5, 1]), h=[-10, 0, 0], ra=dict(r=[-58, -30, 0], b=-70), la=dict(r=[-58, 30, 0], b=-70), **legs(58, 9, 6))
anim("block_low", 10, [(0, "linear", {}), (3, "outquad", BLOCKING_LOW), (10, "linear", BLOCKING_LOW)], hold=True)
anim("guard_low", 12, [
    (0, "linear", BLOCKING_LOW),
    (2, "outexpo", dict(b=dict(r=[4, 0, 0], p=[0, -6, 4]), h=[0, 0, 0], ra=dict(r=[-66, -36, 0], b=-86), la=dict(r=[-66, 36, 0], b=-86), **legs(66, 9, 6))),
    (12, "inoutquad", BLOCKING_LOW),
])
# ---- 2D: off the feet, on the floor, and up again.
LAID_OUT = dict(b=dict(r=[-90, 0, 0], p=[0, -9.8, 6]), h=[0, 16, 0], ra=dict(r=[-6, 0, 104], b=-20), la=dict(r=[-4, 0, -112], b=-30), rl=dict(r=[-3, 0, 12], b=6), ll=dict(r=[-26, 0, -8], b=52))
# Feet swept up in front, back to the ground, arms flung out. Holds until they land, however far that is.
anim("tumble", 16, [
    (0, "linear", dict(b=dict(r=[-20, 0, 0], p=[0, 1, 0]), rl=dict(r=[-30, 0, 6], b=30), ll=dict(r=[-10, 0, -6], b=20))),
    (4, "outexpo", dict(b=dict(r=[-58, 0, 0], p=[0, 0, 2]), h=[38, 0, 0], ra=dict(r=[-70, 0, 60], b=-24), la=dict(r=[-70, 0, -60], b=-24), rl=dict(r=[-52, 0, 8], b=44), ll=dict(r=[-30, 0, -8], b=30))),
    (16, "outquad", dict(b=dict(r=[-84, 0, 0], p=[0, -2, 4]), h=[30, 0, 0], ra=dict(r=[-36, 0, 96], b=-16), la=dict(r=[-30, 0, -100], b=-20), rl=dict(r=[-38, 0, 10], b=36), ll=dict(r=[-58, 0, -8], b=56))),
], hold=True)
# Lands flat on the back, bounces once, and lies there.
anim("floored", 12, [
    (0, "linear", dict(b=dict(r=[-88, 0, 0], p=[0, -9, 6]), h=[-20, 0, 0], ra=dict(r=[-30, 0, 96], b=-10), la=dict(r=[-26, 0, -100], b=-14), rl=dict(r=[-40, 0, 10], b=16), ll=dict(r=[-54, 0, -8], b=40))),
    (3, "outquad", dict(b=dict(r=[-82, 0, 0], p=[0, -6.4, 6]), h=[22, 0, 0], rl=dict(r=[-20, 0, 10], b=16), ll=dict(r=[-44, 0, -8], b=54))),
    (7, "inquad", LAID_OUT),
    (12, "linear", LAID_OUT),
], hold=True)
# Knees to the chest, rock forwards, and up into the stance.
anim("get_up", 10, [
    (0, "linear", LAID_OUT),
    (3, "outquad", dict(b=dict(r=[-74, 0, 0], p=[0, -8.6, 5]), h=[34, 0, 0], ra=dict(r=[-10, 0, 40], b=-30), la=dict(r=[-10, 0, -40], b=-30), rl=dict(r=[-104, 0, 8], b=110), ll=dict(r=[-96, 0, -8], b=104))),
    (6, "inoutquad", dict(b=dict(r=[24, 0, 0], p=[0, -6.4, 0]), h=[-18, 0, 0], ra=dict(r=[-40, 0, 14], b=-30), la=dict(r=[-40, 0, -14], b=-30), **legs(64, 8, 8))),
    (10, "outquad", dict(b=dict(r=[6, 24, 0], p=[0, -1.4, 0]), h=[-4, -24, 0], ra=dict(r=[-62, -18, 8], b=-52), la=dict(r=[-34, 26, -22], b=-64), **legs(17, 7, 9))),
])
# A backwards roll over one shoulder, coming up crouched.
anim("tech_roll", 12, [
    (0, "linear", dict(b=dict(r=[-60, 0, 0], p=[0, -7, 3]), h=[40, 0, 0], ra=dict(r=[-60, 0, 20], b=-90), la=dict(r=[-60, 0, -20], b=-90), rl=dict(r=[-100, 0, 6], b=110), ll=dict(r=[-100, 0, -6], b=110))),
    (4, "linear", dict(b=dict(r=[-190, 0, 0], p=[0, -3, 0]))),
    (8, "linear", dict(b=dict(r=[-330, 0, 0], p=[0, -6, 0]), h=[10, 0, 0], ra=dict(r=[-50, 0, 14], b=-60), la=dict(r=[-50, 0, -14], b=-60), rl=dict(r=[-84, 0, 8], b=110), ll=dict(r=[-70, 0, -8], b=100))),
    (12, "outquad", dict(b=dict(r=[-360, 0, 0], p=[0, -1.4, 0]), h=[-4, 0, 0], ra=dict(r=[-62, -18, 8], b=-52), la=dict(r=[-34, 26, -22], b=-64), **legs(17, 7, 9))),
])
anim("dash", 8, [
    (0, "linear", REST),
    (2, "outexpo", dict(b=dict(r=[30, 0, 0], p=[0, -3, 0]), h=[-26, 0, 0], ra=dict(r=[50, 0, 14], b=-50), la=dict(r=[40, 0, -14], b=-50), rl=dict(r=[-58, 0, 4], b=50), ll=dict(r=[40, 0, -4], b=40))),
    (5, "linear", dict(b=dict(r=[26, 0, 0], p=[0, -2.6, 0]))),
    (8, "inoutquad", REST),
])
anim("backdash", 9, [
    (0, "linear", REST),
    (2, "outexpo", dict(b=dict(r=[-14, 0, 0], p=[0, 1.6, 0]), h=[16, 0, 0], ra=dict(r=[-70, -20, 10], b=-70), la=dict(r=[-70, 20, -10], b=-70), rl=dict(r=[-46, 0, 6], b=30), ll=dict(r=[-20, 0, -6], b=50))),
    (6, "outquad", dict(b=dict(r=[8, 0, 0], p=[0, -3, 0]), **legs(36, 8, 8))),
    (9, "inoutquad", REST),
])
# Something heavy, up over the head and gone.
anim("heave", 16, [
    (0, "linear", REST),
    (5, "outquad", dict(b=dict(r=[-14, 0, 0], p=[0, 0, 1]), h=[-20, 0, 0], ra=dict(r=[-172, 0, 8], b=-14), la=dict(r=[-172, 0, -8], b=-14), **legs(16, 9, 8))),
    (8, "outexpo", dict(b=dict(r=[34, 0, 0], p=[0, -3, -4]), h=[-24, 0, 0], ra=dict(r=[-70, -6, 4], b=0), la=dict(r=[-70, 6, -4], b=0), **legs(34, 8, 26))),
    (16, "inoutquad", REST),
])
# Off the wall and right over in one somersault.
anim("wall_spring", 16, [
    (0, "linear", dict(b=dict(r=[-20, 0, 0], p=[0, -2, 0]), **legs(50, 8))),
    (3, "outquad", dict(b=dict(r=[20, 0, 0], p=[0, 2, 0]), ra=dict(r=[-150, 0, 20], b=-20), la=dict(r=[-150, 0, -20], b=-20), rl=dict(r=[20, 0, 6], b=10), ll=dict(r=[10, 0, -6], b=20))),
    (7, "linear", dict(b=dict(r=[190, 0, 0], p=[0, 4, 0]), h=[30, 0, 0], ra=dict(r=[-60, 0, 14], b=-90), la=dict(r=[-60, 0, -14], b=-90), rl=dict(r=[-90, 0, 6], b=110), ll=dict(r=[-90, 0, -6], b=110))),
    (12, "outquad", dict(b=dict(r=[352, 0, 0], p=[0, 0, 0]), h=[0, 0, 0], rl=dict(r=[-30, 0, 6], b=30), ll=dict(r=[-10, 0, -6], b=20))),
    (16, "outquad", dict(b=dict(r=[360, 0, 0], p=[0, 0, 0]), ra=dict(r=[0, 0, 0], b=0), la=dict(r=[0, 0, 0], b=0), rl=dict(r=[0, 0, 0], b=0), ll=dict(r=[0, 0, 0], b=0))),
])
# The super: gather, lunge, and leave a palm out there for them.
anim("super", 38, [
    (0, "linear", REST),
    (5, "outexpo", dict(b=dict(r=[-8, 44, 0], p=[0, -4, 2]), h=[4, -40, 0], ra=dict(r=[30, 0, 40], b=-100), la=dict(r=[-80, 20, -8], b=-30), **legs(40, 10, 10))),
    (9, "outexpo", dict(b=dict(r=[22, -36, 0], p=[0, -3, -6]), h=[-16, 32, 0], ra=dict(r=[-94, -6, 0], b=0), la=dict(r=[40, 0, -30], b=-60), **legs(34, 8, 34))),
    (20, "outquad", dict(b=dict(r=[18, -30, 0], p=[0, -2.6, -5]))),
    (38, "inoutquad", REST),
])
# Palm in the chest, fist up through the jaw, then spin and put a heel through them.
anim("super_scene", 58, [
    (0, "linear", dict(b=dict(r=[22, -36, 0], p=[0, -3, -6]), h=[-16, 32, 0], ra=dict(r=[-94, -6, 0], b=0), la=dict(r=[40, 0, -30], b=-60), **legs(34, 8, 34))),
    (5, "outquad", dict(b=dict(r=[-4, 40, 0], p=[0, -3, 1]), h=[2, -36, 0], ra=dict(r=[20, 0, 30], b=-110), la=dict(r=[-70, 10, 0], b=-50), **legs(36, 9, 8))),
    (8, "outexpo", dict(b=dict(r=[20, -40, 0], p=[0, -2, -6]), h=[-14, 36, 0], ra=dict(r=[-92, -4, 0], b=0), la=dict(r=[36, 0, -26], b=-70), **legs(30, 8, 30))),
    (13, "outquad", dict(b=dict(r=[17, -36, 0], p=[0, -2, -5]))),
    (18, "outquad", dict(b=dict(r=[30, -30, 0], p=[0, -7, -1]), h=[-22, 26, 0], la=dict(r=[40, 0, -16], b=-80), ra=dict(r=[-60, -10, 8], b=-90), **legs(62, 9, 8))),
    (22, "outexpo", dict(b=dict(r=[-18, 30, 0], p=[0, 3, -4]), h=[-24, -24, 0], la=dict(r=[-176, 0, -4], b=-8), ra=dict(r=[30, 0, 30], b=-40), rl=dict(r=[-40, 0, 4], b=70), ll=dict(r=[10, 0, -4], b=6))),
    (29, "outquad", dict(b=dict(r=[-12, 24, 0], p=[0, 1, -3]))),
    (35, "inquad", dict(b=dict(r=[10, 200, 0], p=[0, -3, 0]), h=[0, 0, 0], ra=dict(r=[-40, 0, 40], b=-60), la=dict(r=[-40, 0, -40], b=-60), **legs(30, 6))),
    (40, "outexpo", dict(b=dict(r=[-30, 360, 0], p=[0, 1, -2]), h=[24, 0, 0], ra=dict(r=[20, 0, 50], b=-30), la=dict(r=[-30, 0, -60], b=-30), rl=dict(r=[-112, 0, 4], b=0), ll=dict(r=[14, 0, -4], b=16))),
    (48, "outquad", dict(b=dict(r=[-26, 360, 0], p=[0, 0.6, -2]), rl=dict(r=[-100, 0, 4], b=10))),
    (58, "inoutquad", dict(b=dict(r=[0, 360, 0], p=[0, 0, 0]), h=[0, 0, 0], ra=dict(r=[0, 0, 0], b=0), la=dict(r=[0, 0, 0], b=0), rl=dict(r=[0, 0, 0], p=[0, 0, 0], b=0), ll=dict(r=[0, 0, 0], p=[0, 0, 0], b=0))),
])
anim("super_struck", 58, [
    (0, "linear", REST),
    (3, "outexpo", dict(b=dict(r=[10, 0, 0], p=[0, -1, 2]), h=[24, 0, 0], ra=dict(r=[-40, 0, 24], b=-30), la=dict(r=[-40, 0, -24], b=-30), **legs(18, 7))),
    (8, "linear", dict(b=dict(r=[12, 0, 0]))),
    (10, "outexpo", dict(b=dict(r=[42, 0, 0], p=[0, -2, 8]), h=[-34, 0, 0], ra=dict(r=[-100, 0, 14], b=0), la=dict(r=[-100, 0, -14], b=0), **legs(26, 7, -14))),
    (20, "inoutquad", dict(b=dict(r=[30, 0, 0], p=[0, -2, 5]), h=[20, 0, 0], ra=dict(r=[-20, 0, 10], b=-20), la=dict(r=[-20, 0, -10], b=-20))),
    (24, "outexpo", dict(b=dict(r=[-34, 0, 0], p=[0, 4, 4]), h=[-50, 0, 0], ra=dict(r=[-30, 0, 70], b=-10), la=dict(r=[-30, 0, -70], b=-10), rl=dict(r=[-14, 0, 8], b=20), ll=dict(r=[10, 0, -8], b=30))),
    (36, "inoutquad", dict(b=dict(r=[-10, 0, 8], p=[0, -2, 2]), h=[30, 0, 14], ra=dict(r=[-8, 0, 10], b=-14), la=dict(r=[-8, 0, -10], b=-14), **legs(24, 8))),
    (58, "linear", dict(b=dict(r=[-10, 0, 8], p=[0, -2, 2]), h=[30, 0, 14])),
], hold=True)
# Curl up tight and throw everything outwards.
anim("breaker", 20, [
    (0, "linear", dict(b=dict(r=[34, 0, 0], p=[0, -4, 0]), h=[26, 0, 0], ra=dict(r=[-70, -40, 0], b=-120), la=dict(r=[-70, 40, 0], b=-120), **legs(50, 4))),
    (3, "outexpo", dict(b=dict(r=[-20, 0, 0], p=[0, 2.4, 0]), h=[-26, 0, 0], ra=dict(r=[-30, 0, 104], b=0), la=dict(r=[-30, 0, -104], b=0), rl=dict(r=[-6, 0, 16], b=16), ll=dict(r=[-6, 0, -16], b=16))),
    (11, "inoutsine", dict(b=dict(r=[-14, 0, 0], p=[0, 1, 0]), ra=dict(r=[-26, 0, 92], b=-10), la=dict(r=[-26, 0, -92], b=-10))),
    (20, "inoutquad", REST),
])


# ---- spells that use something up. Whatever it is goes in the left hand.

# Reach down, bring the fire up and swallow it. The head goes right back, everything goes quiet, and then it comes down.
FE_FIRE = dict(b=dict(r=[16, 0, 0], p=[0, -4.6, -2]), h=[-14, 0, 0], ra=dict(r=[34, 0, 34], b=-26), la=dict(r=[34, 0, -34], b=-26), rl=dict(r=[-46, 0, 9], b=62), ll=dict(r=[30, 0, -9], b=26))
anim("fire_eater", 84, [
    (0, "linear", REST),
    (6, "outcubic", dict(b=dict(r=[34, 16, 0], p=[0, -5, 0]), h=[6, 8, 0], la=dict(r=[-52, -18, -6], b=-6), ra=dict(r=[26, 0, 20], b=-30), **legs(46, 8, 10))),
    (12, "inoutsine", dict(b=dict(r=[8, 6, 0], p=[0, -1.4, 0]), h=[18, 4, 0], la=dict(r=[-66, 24, 0], b=-62), ra=dict(r=[8, 0, 14], b=-24), **legs(16, 7, 5))),
    (15, "inoutsine", dict(la=dict(r=[-70, 26, 0], b=-70), h=[14, 4, 0])),
    (19, "inoutcubic", dict(b=dict(r=[-2, 0, 0], p=[0, 0, 0]), h=[-12, 0, 0], la=dict(r=[-112, 38, 0], b=-104), ra=dict(r=[6, 0, 16], b=-20), **legs(8, 7, 3))),
    (22, "outquad", dict(h=[8, 0, 0], b=dict(r=[6, 0, 0], p=[0, -1, 0]), la=dict(r=[-96, 34, 0], b=-110))),
    (31, "inoutcubic", dict(b=dict(r=[-15, 0, 0], p=[0, -0.6, 1]), h=[-56, 0, 0], la=dict(r=[30, 0, -46], b=-34), ra=dict(r=[30, 0, 46], b=-34), **legs(18, 11, 4))),
    (35, "inoutsine", dict(b=dict(r=[-18, 0, 1.4], p=[0, -0.8, 1.4]), h=[-62, 0, 2], la=dict(r=[36, 0, -52], b=-42), ra=dict(r=[36, 0, 52], b=-42))),
    (39, "inoutsine", dict(b=dict(r=[-20, 0, -1.4], p=[0, -1, 1.8]), h=[-64, 0, -2], la=dict(r=[40, 0, -56], b=-46), ra=dict(r=[40, 0, 56], b=-46))),
    (42, "inexpo", FE_FIRE),
    (43, "outexpo", dict(b=dict(r=[10, 0, 0], p=[0, -4.2, 2.4]), h=[-9, 0, 0])),
    (47, "outquad", dict(b=dict(r=[17, 0, 0], p=[0, -4.6, -1.4]), h=[-15, 0, 0])),
    (52, "inoutsine", dict(b=dict(r=[15, 0, 1], p=[0, -4.4, -1]), h=[-13, 0, 1.5], la=dict(r=[38, 0, -38], b=-30), ra=dict(r=[30, 0, 32], b=-22))),
    (58, "inoutsine", dict(b=dict(r=[17, 0, -1], p=[0, -4.7, -1.4]), h=[-15, 0, -1.5], la=dict(r=[31, 0, -32], b=-22), ra=dict(r=[38, 0, 38], b=-30))),
    (64, "inoutsine", dict(b=dict(r=[15, 0, 1], p=[0, -4.4, -1]), h=[-13, 0, 1.5], la=dict(r=[38, 0, -38], b=-30), ra=dict(r=[30, 0, 32], b=-22))),
    (70, "inoutsine", FE_FIRE),
    (75, "outquad", dict(b=dict(r=[24, 0, 0], p=[0, -5, -2]), h=[16, 0, 0], la=dict(r=[-10, 0, -10], b=-30), ra=dict(r=[-10, 0, 10], b=-30))),
    (84, "inoutquad", REST),
])
# The same again, for people whose beam goes on for longer. Everything up to the end of it is identical.
def _burning(extra):
    start = [
        (0, "linear", REST),
        (6, "outcubic", dict(b=dict(r=[34, 16, 0], p=[0, -5, 0]), h=[6, 8, 0], la=dict(r=[-52, -18, -6], b=-6), ra=dict(r=[26, 0, 20], b=-30), **legs(46, 8, 10))),
        (12, "inoutsine", dict(b=dict(r=[8, 6, 0], p=[0, -1.4, 0]), h=[18, 4, 0], la=dict(r=[-66, 24, 0], b=-62), ra=dict(r=[8, 0, 14], b=-24), **legs(16, 7, 5))),
        (15, "inoutsine", dict(la=dict(r=[-70, 26, 0], b=-70), h=[14, 4, 0])),
        (19, "inoutcubic", dict(b=dict(r=[-2, 0, 0], p=[0, 0, 0]), h=[-12, 0, 0], la=dict(r=[-112, 38, 0], b=-104), ra=dict(r=[6, 0, 16], b=-20), **legs(8, 7, 3))),
        (22, "outquad", dict(h=[8, 0, 0], b=dict(r=[6, 0, 0], p=[0, -1, 0]), la=dict(r=[-96, 34, 0], b=-110))),
        (31, "inoutcubic", dict(b=dict(r=[-15, 0, 0], p=[0, -0.6, 1]), h=[-56, 0, 0], la=dict(r=[30, 0, -46], b=-34), ra=dict(r=[30, 0, 46], b=-34), **legs(18, 11, 4))),
        (35, "inoutsine", dict(b=dict(r=[-18, 0, 1.4], p=[0, -0.8, 1.4]), h=[-62, 0, 2], la=dict(r=[36, 0, -52], b=-42), ra=dict(r=[36, 0, 52], b=-42))),
        (39, "inoutsine", dict(b=dict(r=[-20, 0, -1.4], p=[0, -1, 1.8]), h=[-64, 0, -2], la=dict(r=[40, 0, -56], b=-46), ra=dict(r=[40, 0, 56], b=-46))),
        (42, "inexpo", FE_FIRE),
        (43, "outexpo", dict(b=dict(r=[10, 0, 0], p=[0, -4.2, 2.4]), h=[-9, 0, 0])),
        (47, "outquad", dict(b=dict(r=[17, 0, 0], p=[0, -4.6, -1.4]), h=[-15, 0, 0])),
        (52, "inoutsine", dict(b=dict(r=[15, 0, 1], p=[0, -4.4, -1]), h=[-13, 0, 1.5], la=dict(r=[38, 0, -38], b=-30), ra=dict(r=[30, 0, 32], b=-22))),
        (58, "inoutsine", dict(b=dict(r=[17, 0, -1], p=[0, -4.7, -1.4]), h=[-15, 0, -1.5], la=dict(r=[31, 0, -32], b=-22), ra=dict(r=[38, 0, 38], b=-30))),
        (64, "inoutsine", dict(b=dict(r=[15, 0, 1], p=[0, -4.4, -1]), h=[-13, 0, 1.5], la=dict(r=[38, 0, -38], b=-30), ra=dict(r=[30, 0, 32], b=-22))),
        (70, "inoutsine", FE_FIRE),
    ]
    shake = [(76 + 6 * i, "inoutsine", dict(b=dict(r=[15 + 2 * (i % 2), 0, 1.4 if i % 2 else -1.4], p=[0, -4.5, -1.2]), h=[-14, 0, 1.6 if i % 2 else -1.6])) for i in range(extra // 6)]
    return start + shake + [
        (70 + extra, "inoutsine", FE_FIRE) if extra % 6 else (71 + extra, "inoutsine", FE_FIRE),
        (75 + extra, "outquad", dict(b=dict(r=[24, 0, 0], p=[0, -5, -2]), h=[16, 0, 0], la=dict(r=[-10, 0, -10], b=-30), ra=dict(r=[-10, 0, 10], b=-30))),
        (84 + extra, "inoutquad", REST)]


anim("fire_eater_long", 98, _burning(14))
anim("fire_eater_longest", 112, _burning(28))
# Drawn back like a hook, driven in to the wrist, and wrenched out.
anim("flay", 29, [
    (0, "linear", REST),
    (9, "outcubic", dict(b=dict(r=[-6, 46, 0], p=[0, -1, 2]), h=[4, -42, 0], ra=dict(r=[-70, 40, 20], b=-104), la=dict(r=[-74, -10, 0], b=-10), **legs(20, 10, -10))),
    (13, "inoutsine", dict(b=dict(r=[-8, 50, 0], p=[0, -1.4, 2.4]))),
    (15, "outexpo", dict(b=dict(r=[22, -40, 0], p=[0, -3, -5]), h=[-14, 34, 0], ra=dict(r=[-92, -26, 0], b=0), la=dict(r=[34, 0, -26], b=-50), **legs(40, 9, 26))),
    (18, "inoutsine", dict(ra=dict(r=[-94, -24, 6], b=-4))),
    (21, "outexpo", dict(b=dict(r=[-16, 44, 0], p=[0, -1, 3]), h=[2, -40, 0], ra=dict(r=[-60, 60, 30], b=-96), la=dict(r=[-50, -16, 0], b=-20), **legs(26, 11, -14))),
    (29, "inoutquad", REST),
])
# Both hands hooked, hauling something up on short strings.
anim("blood_puppet", 26, [
    (0, "linear", REST),
    (7, "outcubic", dict(b=dict(r=[14, 0, 0], p=[0, -2, -1]), h=[-8, 0, 0], ra=dict(r=[-58, -8, 14], b=-20), la=dict(r=[-58, 8, -14], b=-20), **legs(26, 11))),
    (14, "inoutsine", dict(b=dict(r=[18, 0, 0], p=[0, -2.6, -1]), ra=dict(r=[-50, -6, 16], b=-34), la=dict(r=[-50, 6, -16], b=-34))),
    (17, "outexpo", dict(b=dict(r=[-14, 0, 0], p=[0, 0, 1]), h=[-6, 0, 0], ra=dict(r=[-128, -10, 20], b=-64), la=dict(r=[-128, 10, -20], b=-64), **legs(8, 10))),
    (20, "inoutsine", dict(ra=dict(r=[-120, -18, 10], b=-78), la=dict(r=[-134, 4, -26], b=-54))),
    (26, "inoutquad", REST),
])
# Up to whatever is up there, then all the way down to whatever isn't.
anim("black_mass", 28, [
    (0, "linear", REST),
    (9, "outcubic", dict(b=dict(r=[-14, 0, 0], p=[0, 0, 1]), h=[-36, 0, 0], ra=dict(r=[-164, 0, 26], b=-8), la=dict(r=[-164, 0, -26], b=-8), **legs(6, 9))),
    (16, "inoutsine", dict(b=dict(r=[-17, 0, 0], p=[0, 0.4, 1.4]), h=[-40, 0, 0])),
    (20, "outexpo", dict(b=dict(r=[58, 0, 0], p=[0, -8, -3]), h=[-10, 0, 0], ra=dict(r=[-22, 0, 14], b=0), la=dict(r=[-22, 0, -14], b=0), rl=dict(r=[-92, 0, 8], b=96), ll=dict(r=[14, 0, -8], b=80))),
    (24, "inoutsine", dict(b=dict(r=[56, 0, 0], p=[0, -7.8, -3]))),
    (28, "inoutquad", REST),
])
# Head back, jaw open, arms wide, and then it shuts.
anim("devour", 29, [
    (0, "linear", REST),
    (3, "outexpo", dict(b=dict(r=[26, 0, 0], p=[0, -4, -3]), h=[-46, 0, 0], ra=dict(r=[40, 0, 50], b=-50), la=dict(r=[40, 0, -50], b=-50), **legs(44, 12, 14))),
    (9, "inoutsine", dict(b=dict(r=[29, 0, 2], p=[0, -4.4, -3.4]), h=[-50, 0, 3])),
    (15, "inoutsine", dict(b=dict(r=[27, 0, -2], p=[0, -4.2, -3]), h=[-48, 0, -3])),
    (19, "outexpo", dict(b=dict(r=[34, 0, 0], p=[0, -4.6, -4]), h=[14, 0, 0], ra=dict(r=[-40, -30, 0], b=-90), la=dict(r=[-40, 30, 0], b=-90))),
    (29, "inoutquad", REST),
])
# Palms together, head down. Then open them.
anim("last_rites", 40, [
    (0, "linear", REST),
    (8, "outcubic", dict(b=dict(r=[4, 0, 0], p=[0, -0.6, 0]), h=[26, 0, 0], ra=dict(r=[-74, -34, 0], b=-60), la=dict(r=[-74, 34, 0], b=-60), **legs(8, 4))),
    (18, "inoutsine", dict(b=dict(r=[7, 0, 0], p=[0, -1, 0]), h=[30, 0, 0])),
    (26, "inoutsine", dict(b=dict(r=[3, 0, 0], p=[0, -0.4, 0]), h=[22, 0, 0], ra=dict(r=[-84, -34, 0], b=-60), la=dict(r=[-84, 34, 0], b=-60))),
    (29, "outexpo", dict(b=dict(r=[-6, 0, 0], p=[0, 0, 1]), h=[-10, 0, 0], ra=dict(r=[-64, 26, 40], b=-6), la=dict(r=[-64, -26, -40], b=-6))),
    (40, "inoutquad", REST),
])
# Up off the floor, one joint at a time.
anim("rise_dead", 26, [
    (0, "linear", dict(b=dict(r=[88, 0, 0], p=[0, -20, 0]), h=[-10, 30, 0], ra=dict(r=[-150, 0, 20], b=-40), la=dict(r=[-20, 0, -60], b=-80), **legs(0, 10))),
    (8, "inoutsine", dict(b=dict(r=[70, 14, 0], p=[0, -13, 2]), h=[-30, -20, 20], ra=dict(r=[-60, 0, 20], b=-10), la=dict(r=[-70, 0, -20], b=-30), rl=dict(r=[-96, 0, 8], b=100), ll=dict(r=[10, 0, -10], b=60))),
    (16, "outback", dict(b=dict(r=[30, -12, 8], p=[0, -5, 0]), h=[20, 24, -24], ra=dict(r=[-10, 0, 14], b=-10), la=dict(r=[10, 0, -20], b=-40), **legs(36, 9, 12))),
    (26, "inoutquad", REST),
])
# One turn on the heel with the hand out, pouring.
anim("salt_circle", 12, [
    (0, "linear", REST),
    (2, "outquad", dict(b=dict(r=[14, -60, 0], p=[0, -3, 0]), h=[10, 20, 0], la=dict(r=[-70, -30, -20], b=0), ra=dict(r=[20, 0, 40], b=-40), **legs(28, 8))),
    (7, "linear", dict(b=dict(r=[14, 300, 0], p=[0, -3, 0]), h=[10, 10, 0])),
    (12, "outquad", dict(b=dict(r=[0, 360, 0], p=[0, 0, 0]), h=[0, 0, 0], la=dict(r=[0, 0, 0], b=0), ra=dict(r=[0, 0, 0], b=0), rl=dict(r=[0, 0, 0], p=[0, 0, 0], b=0), ll=dict(r=[0, 0, 0], p=[0, 0, 0], b=0))),
])
# The bottle held out at arm's length with a thumb over the top, and the face turned away.
anim("bottled_spell", 26, [
    (0, "linear", REST),
    (2, "outexpo", dict(b=dict(r=[-4, -34, 0], p=[0, -2, 1]), h=[2, 46, 0], la=dict(r=[-94, 34, 0], b=0), ra=dict(r=[-40, -20, 20], b=-96), **legs(24, 9, 14))),
    (15, "inoutsine", dict(b=dict(r=[-8, -36, 0], p=[0, -2.4, 2]), la=dict(r=[-90, 36, 0], b=-6))),
    (19, "outquad", dict(h=[-6, 20, 0], la=dict(r=[-112, 30, 0], b=-58))),
    (26, "inoutquad", REST),
])
# Reads it off the tag, looks up, and says it.
anim("true_name", 28, [
    (0, "linear", REST),
    (5, "outcubic", dict(b=dict(r=[4, 0, 0], p=[0, -0.6, 0]), h=[26, 0, 0], la=dict(r=[-74, 26, 0], b=-60), ra=dict(r=[-10, 0, 8], b=-20), **legs(10, 7, -5))),
    (12, "inoutsine", dict(h=[22, 6, 0], la=dict(r=[-78, 26, 0], b=-66))),
    (15, "inoutquad", dict(b=dict(r=[-8, 20, 0], p=[0, 0, 1]), h=[-6, -18, 0], ra=dict(r=[-110, 20, 30], b=-90))),
    (18, "outexpo", dict(b=dict(r=[18, -24, 0], p=[0, -3, -4]), h=[-14, 22, 0], ra=dict(r=[-84, -18, 0], b=0), la=dict(r=[18, 0, -26], b=-40), **legs(30, 8, 26))),
    (22, "inoutsine", dict(ra=dict(r=[-70, -18, 0], b=0))),
    (28, "inoutquad", REST),
])
# What happens to whoever it belonged to.
anim("kneel", 26, [
    (0, "linear", REST),
    (4, "outquad", dict(b=dict(r=[26, 0, 0], p=[0, -8, 0]), h=[34, 0, 0], ra=dict(r=[-26, 0, 6], b=0), la=dict(r=[-26, 0, -6], b=0), rl=dict(r=[-12, 0, 6], b=108), ll=dict(r=[-74, 0, -6], b=86))),
    (12, "inoutsine", dict(b=dict(r=[30, 0, 3], p=[0, -8.4, 0]), h=[20, 0, -6])),
    (19, "inoutsine", dict(b=dict(r=[24, 0, -3], p=[0, -8, 0]), h=[38, 0, 6])),
    (26, "inoutquad", REST),
])
anim("kneel_long", 44, [
    (0, "linear", REST),
    (4, "outquad", dict(b=dict(r=[26, 0, 0], p=[0, -8, 0]), h=[34, 0, 0], ra=dict(r=[-26, 0, 6], b=0), la=dict(r=[-26, 0, -6], b=0), rl=dict(r=[-12, 0, 6], b=108), ll=dict(r=[-74, 0, -6], b=86))),
    (13, "inoutsine", dict(b=dict(r=[30, 0, 3], p=[0, -8.4, 0]), h=[20, 0, -6])),
    (22, "inoutsine", dict(b=dict(r=[23, 0, -3], p=[0, -8, 0]), h=[4, 0, 8])),
    (30, "inoutsine", dict(b=dict(r=[31, 0, 2], p=[0, -8.4, 0]), h=[36, 0, -5])),
    (38, "inoutsine", dict(b=dict(r=[24, 0, -2], p=[0, -8, 0]), h=[30, 0, 5])),
    (44, "inoutquad", REST),
])
# Lights it, shields it with the other hand, and sets it down.
anim("last_candle", 15, [
    (0, "linear", REST),
    (4, "outcubic", dict(b=dict(r=[8, 0, 0], p=[0, -1, 0]), h=[18, 0, 0], la=dict(r=[-74, 22, 0], b=-44), ra=dict(r=[-78, -26, 0], b=-64), **legs(14, 7, 6))),
    (9, "outexpo", dict(b=dict(r=[28, 12, 0], p=[0, -5, -2]), h=[-6, -8, 0], la=dict(r=[-66, 6, 0], b=0), ra=dict(r=[10, 0, 24], b=-30), **legs(46, 8, 20))),
    (15, "inoutquad", REST),
])
# Arms crossed over, then flung out as the wings catch.
anim("wings_of_wax", 16, [
    (0, "linear", REST),
    (4, "outcubic", dict(b=dict(r=[20, 0, 0], p=[0, -5, 0]), h=[4, 0, 0], ra=dict(r=[-60, -40, 0], b=-90), la=dict(r=[-60, 40, 0], b=-90), **legs(52, 6))),
    (6, "outexpo", dict(b=dict(r=[-12, 0, 0], p=[0, 2, 0]), h=[-24, 0, 0], ra=dict(r=[-10, 0, 112], b=0), la=dict(r=[-10, 0, -112], b=0), rl=dict(r=[10, 0, 4], b=6), ll=dict(r=[18, 0, -4], b=14))),
    (11, "inoutsine", dict(b=dict(r=[24, 0, 0], p=[0, 1, 0]), h=[-30, 0, 0], ra=dict(r=[24, 0, 66], b=-10), la=dict(r=[24, 0, -66], b=-10), rl=dict(r=[24, 0, 4], b=20), ll=dict(r=[14, 0, -4], b=30))),
    (16, "inoutquad", REST),
])
# Up off the thumb, down, and flicked.
anim("bad_penny", 15, [
    (0, "linear", REST),
    (2, "outquad", dict(b=dict(r=[-3, 14, 0], p=[0, -0.6, 0]), h=[-14, -10, 0], la=dict(r=[-70, 10, 0], b=-50), ra=dict(r=[6, 0, 8], b=-14), **legs(10, 7, -6))),
    (5, "inoutquad", dict(h=[-26, -10, 0], la=dict(r=[-56, 10, 0], b=-60))),
    (7, "outexpo", dict(b=dict(r=[8, 30, 0], p=[0, -1.6, -2]), h=[-6, -28, 0], la=dict(r=[-92, 22, 0], b=0), ra=dict(r=[24, 0, 20], b=-50), **legs(20, 8, -20))),
    (15, "inoutquad", REST),
])
# Bursts it in the fist and slings the lot across in front.
anim("spilt_ink", 17, [
    (0, "linear", REST),
    (5, "outcubic", dict(b=dict(r=[-6, -48, 0], p=[0, -2, 2]), h=[2, 42, 0], la=dict(r=[-30, 66, -30], b=-70), ra=dict(r=[-50, -10, 10], b=-30), **legs(24, 9, 12))),
    (8, "outexpo", dict(b=dict(r=[16, 44, 0], p=[0, -3, -4]), h=[-12, -38, 0], la=dict(r=[-88, -46, -10], b=0), ra=dict(r=[30, 0, 40], b=-40), **legs(30, 9, -26))),
    (17, "inoutquad", REST),
])

# Curl up tight round it, then throw the whole body open.
anim("living_flame", 26, [
    (0, "linear", REST),
    (6, "outcubic", dict(b=dict(r=[38, 0, 0], p=[0, -8, 0]), h=[34, 0, 0], ra=dict(r=[-74, -46, 0], b=-116), la=dict(r=[-74, 46, 0], b=-116), **legs(74, 5))),
    (15, "inoutsine", dict(b=dict(r=[43, 0, 0], p=[0, -9, 0]), h=[38, 0, 0])),
    (18, "outexpo", dict(b=dict(r=[-22, 0, 0], p=[0, 3, 0]), h=[-34, 0, 0], ra=dict(r=[-24, 0, 116], b=0), la=dict(r=[-24, 0, -116], b=0), rl=dict(r=[-8, 0, 15], b=14), ll=dict(r=[-8, 0, -15], b=14))),
    (22, "inoutsine", dict(b=dict(r=[-16, 0, 0], p=[0, 1.4, 0]), ra=dict(r=[-20, 0, 98], b=-14), la=dict(r=[-20, 0, -98], b=-14))),
    (26, "inoutquad", REST),
])
# Reach up, take hold of the light, and close the hand.
anim("lights_out", 24, [
    (0, "linear", REST),
    (7, "outcubic", dict(b=dict(r=[-10, 14, 0], p=[0, 1, 0]), h=[-30, -10, 0], ra=dict(r=[-174, 0, 8], b=0), la=dict(r=[14, 0, -16], b=-20), **legs(6, 7, 5))),
    (14, "inoutsine", dict(b=dict(r=[-12, 14, 0], p=[0, 1.4, 0]), ra=dict(r=[-178, 0, 8], b=-4))),
    (18, "outexpo", dict(b=dict(r=[26, -10, 0], p=[0, -6, 0]), h=[24, 6, 0], ra=dict(r=[-46, -20, 0], b=-100), la=dict(r=[20, 0, -30], b=-40), **legs(54, 8, 12))),
    (24, "inoutquad", REST),
])
# Wind back the hands of something as big as they are.
anim("stolen_hour", 24, [
    (0, "linear", REST),
    (4, "outcubic", dict(b=dict(r=[4, -30, 0], p=[0, -1, 0]), h=[-8, 28, 0], ra=dict(r=[-160, 0, 30], b=0), la=dict(r=[-40, 20, 0], b=-40), **legs(16, 9, -6))),
    (10, "inoutquad", dict(b=dict(r=[8, 10, 0], p=[0, -2, 0]), h=[-6, -8, 0], ra=dict(r=[-90, -56, 0], b=0))),
    (15, "inoutquad", dict(b=dict(r=[14, 40, 0], p=[0, -4, 0]), h=[4, -34, 0], ra=dict(r=[-26, -50, 0], b=-10), **legs(34, 9, 10))),
    (18, "outexpo", dict(b=dict(r=[-8, 0, 0], p=[0, 1, 0]), h=[-14, 0, 0], ra=dict(r=[-96, 24, 26], b=-14), la=dict(r=[-96, -24, -26], b=-14), **legs(8, 9))),
    (24, "inoutquad", REST),
])
# Riffle them from one hand to the other, then let the lot go.
anim("full_deck", 22, [
    (0, "linear", REST),
    (4, "outcubic", dict(b=dict(r=[6, 0, 0], p=[0, -0.6, 0]), h=[16, 0, 0], ra=dict(r=[-68, -24, 0], b=-54), la=dict(r=[-68, 24, 0], b=-54), **legs(10, 7, 5))),
    (8, "inoutsine", dict(ra=dict(r=[-128, -14, 12], b=-60), la=dict(r=[-54, 26, 0], b=-60), h=[-2, 0, 0])),
    (12, "inoutsine", dict(ra=dict(r=[-60, -28, 0], b=-60), la=dict(r=[-66, 28, 0], b=-60), h=[14, 0, 0])),
    (16, "outexpo", dict(b=dict(r=[-8, 0, 0], p=[0, 0.6, 0]), h=[-12, 0, 0], ra=dict(r=[-60, 34, 60], b=0), la=dict(r=[-60, -34, -60], b=0), **legs(6, 9))),
    (22, "inoutquad", REST),
])
# Both palms out against something that is pushing back. The feet slide.
anim("clash", 20, [
    (0, "linear", dict(b=dict(r=[10, 0, 0], p=[0, -3, 0]), h=[-8, 0, 0], ra=dict(r=[-70, -14, 0], b=-50), la=dict(r=[-70, 14, 0], b=-50), rl=dict(r=[-40, 0, 9], b=54), ll=dict(r=[32, 0, -9], b=24))),
    (4, "outexpo", dict(b=dict(r=[24, 0, 0], p=[0, -5, -2]), h=[-20, 0, 0], ra=dict(r=[-108, -12, 0], b=-4), la=dict(r=[-108, 12, 0], b=-4), rl=dict(r=[-60, 0, 10], b=74), ll=dict(r=[42, 0, -10], b=16))),
    (8, "inoutsine", dict(b=dict(r=[27, 1.5, 1.2], p=[0, -5.5, -3]), h=[-23, 0, 2], ra=dict(r=[-112, -13, 0], b=-9), la=dict(r=[-110, 11, 0], b=-2))),
    (12, "inoutsine", dict(b=dict(r=[22, -1.5, -1.2], p=[0, -4.8, -1.2]), h=[-18, 0, -2], ra=dict(r=[-105, -11, 0], b=-2), la=dict(r=[-108, 13, 0], b=-10))),
    (16, "inoutsine", dict(b=dict(r=[27, 1, 1], p=[0, -5.4, -2.8]), h=[-24, 0, 1], ra=dict(r=[-111, -13, 0], b=-10), la=dict(r=[-109, 12, 0], b=-4))),
    (20, "inoutsine", dict(b=dict(r=[24, 0, 0], p=[0, -5, -2]), h=[-20, 0, 0], ra=dict(r=[-108, -12, 0], b=-4), la=dict(r=[-108, 12, 0], b=-4))),
], loop=4)
# And straight through.
anim("clash_win", 20, [
    (0, "linear", dict(b=dict(r=[24, 0, 0], p=[0, -5, -2]), h=[-20, 0, 0], ra=dict(r=[-108, -12, 0], b=-4), la=dict(r=[-108, 12, 0], b=-4), rl=dict(r=[-60, 0, 10], b=74), ll=dict(r=[42, 0, -10], b=16))),
    (3, "outexpo", dict(b=dict(r=[38, 0, 0], p=[0, -6, -7]), h=[-34, 0, 0], ra=dict(r=[-126, -6, 14], b=0), la=dict(r=[-126, 6, -14], b=0), rl=dict(r=[-82, 0, 8], b=84), ll=dict(r=[52, 0, -8], b=6))),
    (11, "inoutsine", dict(b=dict(r=[30, 0, 0], p=[0, -5, -5]), h=[-26, 0, 0], ra=dict(r=[-80, -6, 20], b=-10), la=dict(r=[-80, 6, -20], b=-10))),
    (20, "inoutquad", REST),
])

# Held by everything below the neck, and not going quietly.
def _thrash(side, up):
    s = side
    return dict(b=dict(r=[10 * up, 16 * s, 9 * s], p=[1.2 * s, 1.5 * up, 0]), h=[-26, 30 * s, 12 * s], ra=dict(r=[-150 if s > 0 else -40, 10, 46 if s > 0 else 78], b=-20 if s > 0 else -74), la=dict(r=[-40 if s > 0 else -150, -10, -78 if s > 0 else -46], b=-74 if s > 0 else -20),
                rl=dict(r=[-52 if s > 0 else 24, 0, 8], b=70 if s > 0 else 20), ll=dict(r=[24 if s > 0 else -52, 0, -8], b=20 if s > 0 else 70))


anim("dragged", 40, [
    (0, "linear", REST),
    (4, "outexpo", dict(b=dict(r=[-14, 0, 0], p=[0, -1, 2]), h=[-20, 0, 0], ra=dict(r=[-70, 20, 60], b=-40), la=dict(r=[-70, -20, -60], b=-40), rl=dict(r=[-16, 0, 12], b=30), ll=dict(r=[-16, 0, -12], b=30))),
    (10, "outback", _thrash(1, 1)),
    (16, "inoutquad", _thrash(-1, -0.4)),
    (21, "outback", _thrash(1, 0.6)),
    (28, "inoutquad", _thrash(-1, 1)),
    (34, "outback", _thrash(1, -0.5)),
    (40, "inoutquad", _thrash(1, 1)),
], loop=10)
# At the forge.
anim("hammer_fall", 11, [
    (0, "linear", dict(ra=dict(r=[-150, 0, 18], b=-60), b=dict(r=[-8, 14, 0], p=[0, 0, 0]), h=[10, -8, 0])),
    (2, "inquad", dict(ra=dict(r=[-48, -8, 0], b=-4), b=dict(r=[18, -6, 0], p=[0, -1, 0]), h=[16, 4, 0])),
    (11, "inoutquad", REST),
])
anim("pump", 16, [
    (0, "linear", REST),
    (4, "outquad", dict(ra=dict(r=[-104, -12, 0], b=-20), la=dict(r=[-104, 12, 0], b=-20), b=dict(r=[-3, 0, 0], p=[0, 0, 0]))),
    (10, "inoutsine", dict(ra=dict(r=[-38, -12, 0], b=-34), la=dict(r=[-38, 12, 0], b=-34), b=dict(r=[24, 0, 0], p=[0, -2, 0]), h=[10, 0, 0], rl=dict(r=[-14, 0, 3], b=26), ll=dict(r=[-14, 0, -3], b=26))),
    (16, "inoutquad", REST),
])
# Up, by nothing in particular, with the arms coming away from the sides by themselves.
anim("ascend", 90, [
    (0, "linear", REST),
    (14, "inoutsine", dict(b=dict(r=[-4, 0, 0], p=[0, 0, 0]), h=[-30, 0, 0], ra=dict(r=[-10, 0, 26], b=-10), la=dict(r=[-10, 0, -26], b=-10))),
    (44, "inoutsine", dict(b=dict(r=[-12, 0, 0], p=[0, 0, 0]), h=[-44, 0, 0], ra=dict(r=[-14, 0, 64], b=-16), la=dict(r=[-14, 0, -64], b=-16), rl=dict(r=[6, 0, 3], b=14), ll=dict(r=[14, 0, -3], b=34))),
    (90, "inoutsine", dict(b=dict(r=[-16, 0, 0], p=[0, 0, 0]), h=[-52, 0, 0], ra=dict(r=[-18, 0, 82], b=-14), la=dict(r=[-18, 0, -82], b=-14), rl=dict(r=[10, 0, 3], b=18), ll=dict(r=[18, 0, -3], b=44))),
], hold=True)
# One arm is the last of them to go.
anim("dragged_under", 50, [
    (0, "linear", _thrash(1, 1)),
    (7, "outexpo", dict(b=dict(r=[-6, -8, 0], p=[0, 0, 0]), h=[-54, 0, 0], ra=dict(r=[-182, 0, 8], b=0), la=dict(r=[-30, -10, -20], b=-60), rl=dict(r=[14, 0, 4], b=20), ll=dict(r=[24, 0, -4], b=34))),
    (13, "inoutsine", dict(b=dict(r=[-6, 6, 5], p=[0, 0, 0]), ra=dict(r=[-172, 0, 20], b=-16), la=dict(r=[-24, -10, -20], b=-60))),
    (19, "inoutsine", dict(b=dict(r=[-4, -6, -5], p=[0, 0, 0]), ra=dict(r=[-190, 0, 2], b=-4), la=dict(r=[-24, 0, -14], b=-20))),
    (26, "inoutsine", dict(ra=dict(r=[-176, 0, 14], b=-10))),
    (34, "inoutsine", dict(ra=dict(r=[-184, 0, 6], b=0))),
], hold=True)

# The shoulder is under by then, so nobody can see that it has come up further than a shoulder does.
for _time, _key in ANIMS["dragged_under"]["bones"]["right_arm"]["position"].items():
    if float(_time) > 0.5:
        _key["vector"][1] += 5.5


# ---------------------------------------------------------------- the light

# Shoulder behind it, and go.
anim("lance_of_dawn", 32, [
    (0, "linear", REST),
    (6, "outcubic", dict(b=dict(r=[-8, 52, 0], p=[0, -2, 4]), h=[6, -48, 0], ra=dict(r=[30, 20, 26], b=-96), la=dict(r=[-72, -20, 0], b=-16), **legs(30, 9, -14))),
    (9, "outexpo", dict(b=dict(r=[34, -20, 0], p=[0, -3, -6]), h=[-26, 18, 0], ra=dict(r=[-86, -12, 0], b=-4), la=dict(r=[-58, 26, 0], b=-70), rl=dict(r=[38, 0, 2], b=18), ll=dict(r=[-54, 0, -2], b=62))),
    (13, "inoutsine", dict(rl=dict(r=[-54, 0, 2], b=62), ll=dict(r=[38, 0, -2], b=18))),
    (17, "inoutsine", dict(b=dict(r=[30, -22, 0], p=[0, -3, -5]), rl=dict(r=[38, 0, 2], b=18), ll=dict(r=[-54, 0, -2], b=62))),
    (22, "outback", dict(b=dict(r=[10, -10, 0], p=[0, -2, -1]), h=[-8, 8, 0], ra=dict(r=[-70, -10, 0], b=-20), la=dict(r=[-20, 0, -20], b=-40), **legs(26, 10, 18))),
    (32, "inoutquad", REST),
])
# One open hand, out and then home.
anim("hand_of_grace", 22, [
    (0, "linear", REST),
    (5, "outcubic", dict(b=dict(r=[-4, 24, 0], p=[0, 0, 1]), h=[2, -22, 0], ra=dict(r=[-46, 30, 20], b=-80), la=dict(r=[10, 0, -10], b=-20))),
    (7, "outexpo", dict(b=dict(r=[10, -22, 0], p=[0, -1, -2]), h=[-4, 20, 0], ra=dict(r=[-92, -18, 0], b=0), la=dict(r=[22, 0, -18], b=-26), **legs(14, 7, 16))),
    (14, "inoutback", dict(b=dict(r=[-10, 20, 0], p=[0, 0, 2]), h=[6, -18, 0], ra=dict(r=[-58, 34, 8], b=-98))),
    (22, "inoutquad", REST),
])
# Lifted in both hands, and driven into the ground.
anim("stand_fast", 20, [
    (0, "linear", REST),
    (3, "outcubic", dict(b=dict(r=[-14, 0, 0], p=[0, 1.5, 1]), h=[-18, 0, 0], ra=dict(r=[-156, -14, 6], b=-24), la=dict(r=[-156, 14, -6], b=-24), **legs(4, 6))),
    (5, "outexpo", dict(b=dict(r=[24, 0, 0], p=[0, -4, -2]), h=[-14, 0, 0], ra=dict(r=[-66, -22, 0], b=-34), la=dict(r=[-66, 22, 0], b=-34), **legs(42, 12, 12))),
    (12, "inoutsine", dict(b=dict(r=[18, 0, 0], p=[0, -3.4, -1.6]), h=[-20, 0, 0])),
    (20, "inoutquad", REST),
])
# Hands together, head down. Everything else stops.
anim("silent_prayer", 24, [
    (0, "linear", REST),
    (4, "outexpo", dict(b=dict(r=[6, 0, 0], p=[0, -1, 0]), h=[26, 0, 0], ra=dict(r=[-62, -38, 0], b=-88), la=dict(r=[-62, 38, 0], b=-88), **legs(8, 2))),
    (16, "inoutsine", dict(h=[30, 0, 0], b=dict(r=[8, 0, 0], p=[0, -1.4, 0]))),
    (24, "inoutquad", REST),
])
# Arms wide, chest open, nothing held back.
anim("open_hands", 30, [
    (0, "linear", REST),
    (8, "outcubic", dict(b=dict(r=[14, 0, 0], p=[0, -2, 0]), h=[18, 0, 0], ra=dict(r=[-60, -50, 0], b=-100), la=dict(r=[-60, 50, 0], b=-100), **legs(18, 4))),
    (12, "outexpo", dict(b=dict(r=[-18, 0, 0], p=[0, 1, 2]), h=[-28, 0, 0], ra=dict(r=[-40, 0, 92], b=-8), la=dict(r=[-40, 0, -92], b=-8), **legs(4, 8))),
    (22, "inoutsine", dict(b=dict(r=[-14, 0, 0], p=[0, 0.6, 1.6]), ra=dict(r=[-36, 0, 86], b=-14), la=dict(r=[-36, 0, -86], b=-14))),
    (30, "inoutquad", REST),
])
# All the way round, from behind the shoulder, low.
anim("archangels_sword", 44, [
    (0, "linear", REST),
    (12, "outcubic", dict(b=dict(r=[-4, 78, 0], p=[0, -2, 2]), h=[6, -70, 0], ra=dict(r=[-66, 58, 30], b=-46), la=dict(r=[-84, 44, 0], b=-50), **legs(30, 12, -16))),
    (17, "inoutsine", dict(b=dict(r=[-8, 88, 0], p=[0, -3, 3]), h=[6, -74, 0])),
    (20, "outexpo", dict(b=dict(r=[22, -96, 0], p=[0, -5, -3]), h=[-16, 74, 0], ra=dict(r=[-70, -34, 24], b=-6), la=dict(r=[-74, -20, -10], b=-16), **legs(46, 14, 26))),
    (27, "outcubic", dict(b=dict(r=[14, -112, 0], p=[0, -4, -1]), ra=dict(r=[-52, -50, 30], b=-16))),
    (34, "inoutsine", dict(b=dict(r=[8, -60, 0], p=[0, -2, 0]), h=[-6, 44, 0])),
    (44, "inoutquad", REST),
])
# Down on one knee, for as long as it takes.
_KNEEL = dict(b=dict(r=[10, 0, 0], p=[0, -7.4, 0]), h=[22, 0, 0], ra=dict(r=[-58, -36, 0], b=-92), la=dict(r=[-58, 36, 0], b=-92), rl=dict(r=[6, 0, 4], p=[0, 0, 0], b=96), ll=dict(r=[-88, 0, -4], p=[0, 0, 0], b=92))
anim("kneel", 130, [
    (0, "linear", REST), (10, "inoutquad", _KNEEL), (60, "inoutsine", dict(h=[28, 0, 0], b=dict(r=[13, 0, 0], p=[0, -7.6, 0]))), (112, "inoutsine", dict(h=[-24, 0, 0], b=dict(r=[2, 0, 0], p=[0, -7.2, 0]))), (130, "inoutquad", REST)])


if __name__ == "__main__":
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    json.dump({"format_version": "1.8.0", "animations": ANIMS}, open(OUT, "w"), indent="\t")
    write_rig()
    print(len(ANIMS), "animations")
