"""The little pictures on the grimoire's tabs. Twelve by twelve, one letter a pixel."""
from PIL import Image
from art import out

GOLD, PALE, DIM, DARK = (240, 213, 154), (255, 246, 222), (176, 140, 92), (92, 66, 50)
INKS = {"g": GOLD, "p": PALE, "d": DIM, "k": DARK,
        "v": (176, 140, 255), "w": (122, 88, 210), "b": (134, 196, 255), "c": (72, 120, 210), "e": (127, 224, 176), "f": (62, 150, 112),
        "r": (255, 106, 92), "s": (160, 34, 40), "o": (255, 170, 82), "t": (206, 208, 226), "u": (136, 138, 168), "x": (36, 26, 52)}

TABS = dict(
    spells=["............", ".wwwww.wwww.", "wvvvvwwvvvvw", "wvppvwwvppvw", "wvvvvwwvvvvw", "wvppvwwvppvw", "wvvvvwwvvvvw", "wvppvwwvppvw", "wvvvvwwvvvvw", ".wwwwwwwwww.", "......w.....", "............"],
    frames=["............", "............", ".oooo.......", ".oooo.......", "............", ".....rrr....", ".....rrr....", "............", "........bbb.", "........bbb.", ".uuuuuuuuuu.", "............"],
    sets=["............", "..uuuuu.....", "..uxxxu.....", "..uxwwwww...", "..uxwxxxw...", "..uuwxgggggg", "....wxgpppog", "....wwgpoppg", "......goppog", "......gpopog", "......gggggg", "............"],
    skills=["............", ".....ee.....", "....eppe....", ".....ee.....", "....f..f....", "...f....f...", "..ee....ee..", ".eppe..eppe.", "..ee....ee..", "...f....f...", "..f......f..", "............"],
    school=["............", ".....ww.....", "....wvvw....", "....wvvw....", "...wvvvw....", "...wvvvvw...", "..wvvvvvw...", "..ggggggg...", ".wvvvvvvvw..", "wvvvvvvvvvww", ".wwwwwwwwww.", "............"],
    ranks=["............", "............", ".g...gg...g.", ".gg.gppg.gg.", ".gpggppggpg.", ".gppppppppg.", ".gprppbppeg.", ".gppppppppg.", ".dddddddddd.", "..gggggggg..", "............", "............"],
    pages=["............", "..ppppppp...", "..pppppppd..", "..pkkkkppdd.", "..pppppppppd", "..pkkkkkkpp.", "..ppppppppp.", "..pkkkkkkpp.", "..ppppppppp.", "..pkkkkpppp.", "..pdpppdppp.", "............"],
    gear=["............", ".tt......tt.", "tttt....tttt", "tttttttttttt", "tuttttttttut", "..tttuuttt..", "..ttuttutt..", "..ttuttutt..", "..tttuuttt..", "..tttttttt..", "...uuuuuu...", "............"],
    vows=["............", "...gggggg...", "..g......g..", "...gggggg...", "............", "pp........pp", "ppp..pp..ppp", ".pppppppppp.", "..pppppppp..", "...pppppp...", "....p..p....", "............"],
    sins=["s..........s", "ss........ss", "srs......srs", ".srssssssrs.", "..srrrrrrs..", "..rrrrrrrr..", "..rxxrrxxr..", "..rxorrxor..", "..rrrrrrrr..", "...rxrrxr...", "...rrrrrr...", "....s..s...."],
)


def main():
    for name, rows in TABS.items():
        assert len(rows) == 12 and all(len(row) == 12 for row in rows), name
        im = Image.new("RGBA", (12, 12))
        for y, row in enumerate(rows):
            for x, ink in enumerate(row):
                if ink != ".":
                    im.putpixel((x, y), (*INKS[ink], 255))
        im.save(out("textures/gui/tab", name + ".png"))


if __name__ == "__main__":
    main()
