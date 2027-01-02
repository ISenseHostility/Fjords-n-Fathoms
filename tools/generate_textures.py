#!/usr/bin/env python3
"""Draws every texture in the mod. Needs Pillow and numpy.

    python3 tools/generate_textures.py
"""
import math
import random
from pathlib import Path

import numpy as np
from PIL import Image

SRC = Path(__file__).resolve().parent.parent / "src"
MOD = "fjords_and_fathoms"
CLEAR = (0, 0, 0, 0)

FJORD = ["#4d5257", "#5d6368", "#6d7378", "#7d8388", "#8e9498", "#a3a8aa"]
FATHOM = ["#15232b", "#1b2d36", "#233943", "#2d4752", "#395763", "#4a6b77"]
SILVER = dict(o="#33363f", d="#5f6573", m="#8f97a5", l="#bcc4cf", h="#eef2f6", a="#b98a45", b="#7d5a2b", s="#4a3322", S="#7a5836", t="#9b7447")
DEEP = dict(o="#0c2029", d="#14525c", m="#1f8287", l="#3bb9ad", h="#a8f5dc", a="#f0c987", b="#b08648", s="#2c3036", S="#4d565d", t="#6d7980")


def rgba(color):
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def save(image, path, layer="shared"):
    file = SRC / layer / "resources" / path
    file.parent.mkdir(parents=True, exist_ok=True)
    image.save(file)


def save_block(image, name):
    save(image, f"assets/{MOD}/textures/block/{name}.png")


def save_item(image, name):
    save(image, f"assets/{MOD}/textures/item/{name}.png")


def draw(rows, palette):
    """Turns rows of characters into an image. A dot or space is transparent."""
    image = Image.new("RGBA", (len(rows[0]), len(rows)), CLEAR)
    for y, row in enumerate(rows):
        assert len(row) == len(rows[0]), (y, row)
        for x, char in enumerate(row):
            if char not in ". ":
                image.putpixel((x, y), rgba(palette[char]))
    return image


def smooth_noise(seed, cells_x, cells_y=None, size=16):
    """Noise from -1 to 1 that tiles without a seam."""
    cells_y = cells_y or cells_x
    grid = np.random.default_rng(seed).uniform(-1, 1, (cells_y, cells_x))

    def places(cells):
        at = np.arange(size) * cells / size
        low = at.astype(int)
        part = at - low
        return low, (low + 1) % cells, part * part * (3 - 2 * part)
    x0, x1, fx = places(cells_x)
    y0, y1, fy = places(cells_y)
    rows = grid[y0] * (1 - fy)[:, None] + grid[y1] * fy[:, None]
    return rows[:, x0] * (1 - fx) + rows[:, x1] * fx


def shades(values, colors):
    """Maps values from 0 to 1 onto a list of colors."""
    image = Image.new("RGBA", values.shape[::-1])
    for (y, x), value in np.ndenumerate(values):
        image.putpixel((x, y), rgba(colors[int(np.clip(value * len(colors), 0, len(colors) - 1))]))
    return image


def paste(image, rows, palette, left=0, top=0):
    image.alpha_composite(draw(rows, palette), (left, top))
    return image


# --------------------------------------------------------------------------------- blocks

def fjordstone():
    """Gneiss: bands that were folded a long time ago."""
    x, y = np.meshgrid(np.arange(16), np.arange(16))
    bands = np.sin((y + 1.6 * np.sin(x * math.pi / 8 + 0.6)) * math.pi / 4) * 0.5 + np.sin((y + np.sin(x * math.pi / 8)) * math.pi / 8 + 1) * 0.35
    grain = np.random.default_rng(5).uniform(-1, 1, (16, 16))
    return shades(0.52 + 0.2 * bands + 0.14 * smooth_noise(3, 4) + 0.11 * grain, FJORD)


def fathomstone():
    """Basalt: dark, with fine cracks and a few old bubbles."""
    grain = np.random.default_rng(8).uniform(-1, 1, (16, 16))
    values = 0.5 + 0.22 * smooth_noise(12, 5, 3) + 0.14 * grain
    image = shades(values, FATHOM)
    for px, py in ((3, 4), (4, 4), (11, 2), (12, 9), (6, 12), (7, 12), (14, 14)):
        image.putpixel((px, py), rgba("#0f1a21"))
        image.putpixel((px, (py + 1) % 16), rgba(FATHOM[4]))
    return image


def bricks(colors, seed, mortar):
    """Two rows of long blocks, like the walls of an old keep."""
    rng = random.Random(seed)
    image = Image.new("RGBA", (16, 16), rgba(mortar))
    for row, starts in enumerate((((0, 9), (9, 7)), ((-4, 8), (4, 8)), ((0, 6), (6, 10)), ((-6, 9), (3, 7)))):
        for start, width in starts:
            tone = rng.choice((0, 0, 1, -1))
            for dx in range(width - 1):
                for dy in range(3):
                    shade = 3 + tone + (1 if dy == 0 else -1 if dy == 2 else 0) + (-1 if dx == width - 2 else 0)
                    if rng.random() < 0.2:
                        shade += rng.choice((-1, 1))
                    image.putpixel(((start + dx) % 16, row * 4 + dy), rgba(colors[max(0, min(len(colors) - 1, shade))]))
    return image


def ore(stone, palette, lumps):
    """Lumps of (left, top, rows) on a stone, each with a dark rim so that they stand out."""
    image = stone.copy()
    for left, top, rows in lumps:
        paste(image, rows, palette, left, top)
    return image


HORN_LUMPS = [
    (1, 2, [".ooo.", "ohlmo", "olmdo", ".oodo", "...o."]),
    (9, 1, ["..oo.", ".ohlo", "ohlmo", "olmo.", ".oo.."]),
    (6, 7, [".oo..", "ohlo.", "olhmo", ".omdo", "..oo."]),
    (11, 10, [".oo.", "ohlo", "olmo", ".oo."]),
    (1, 11, [".ooo", "ohmo", "oldo", ".oo."]),
]
DEEP_LUMPS = [
    (2, 1, [".o..", "oho.", "olmo", "omdo", ".oo."]),
    (10, 2, [".oo.", "ohlo", "olmo", ".odo", "..o."]),
    (6, 6, ["..o..", ".oho.", "ohlmo", ".lmdo", "..oo."]),
    (1, 10, [".oo.", "ohlo", ".omo", "..o."]),
    (11, 10, ["..o.", ".oho", "ohmo", "olmo", ".oo."]),
]


def metal_block(palette, seed, gem):
    """Hornsilver is cast in bars, and fathomite is cut like a gem."""
    image = Image.new("RGBA", (16, 16))
    noise = smooth_noise(seed, 5, 3)
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            if gem:
                lit = x + y < 15
                shine = (x - y) % 16 in (5, 6, 9)
                tone = ("h" if lit else "d", "l" if lit else "m", "d" if lit else "h")[edge] if edge < 3 else "h" if shine else "l" if noise[y, x] > 0.25 else "m"
            elif x in (0, 15) or y in (0, 15):
                tone = "h" if y == 0 or x == 0 and y < 15 else "d"
            else:
                tone = "m" if y % 5 == 0 else "h" if y % 5 == 1 and noise[y, x] > -0.1 else "l"
                if y % 5 == 4 and noise[y, x] < 0.1:
                    tone = "m"
            image.putpixel((x, y), rgba(palette[tone]))
    return image


def runestone(stone):
    image = stone.copy()
    for x in range(16):
        for y in range(16):
            if x in (0, 15) or x in (2, 13) and 1 <= y <= 14:
                r, g, b, a = image.getpixel((x, y))
                image.putpixel((x, y), (int(r * 0.72), int(g * 0.72), int(b * 0.72), a))
    glow = dict(R="#7ff0d6", r="#3aa596")
    paste(image, ["R...R", "RR..R", "R.R.R", "R..RR", "R...R"], glow, 5, 2)
    paste(image, ["..R..", ".R.R.", "R...R", ".R.R.", "R...R", "....."], glow, 5, 9)
    return image


def heather():
    return draw([
        "................",
        "................",
        "....p......P....",
        "...pPp....pPq...",
        "...PpP.p..PpP...",
        "...pPq.Pp.pPp.p.",
        ".p..Pp.pP.Pq..Pp",
        "pPp.gP.Pp.pg.pPq",
        "Pqp.gp.pq.Gg.Pp.",
        "pP..Gg.gP.g..gP.",
        ".gp..g.Gg.g.gG..",
        ".Gg..gG.g.gGg...",
        "..gG.gg.gGg.g...",
        "...gg.gGgg.gG...",
        "....gGggGggg....",
        ".....gggGgg.....",
    ], dict(p="#a65fb0", P="#c88ad0", q="#7f4289", g="#4d6338", G="#6d8449"))


def lanternweed():
    """Taller than a block of water weed would be, with small lights in it."""
    return draw([
        ".......g........",
        "...g...G....g...",
        "..Yg...g....G...",
        "..yG..gGY...g...",
        "...g..G.y..Yg...",
        "...G..g....yG...",
        "...gY.gG....g...",
        "..Ggy..g...gG...",
        "..g...YGg..G....",
        "..Gg..yg...gY...",
        "...G...G..Ggy...",
        "...gg..g..g.....",
        "....G.gG.gG.....",
        "....gg.g.g......",
        ".....GgGgG......",
        "......gGg.......",
    ], dict(g="#1d6e5c", G="#2f9a7c", y="#e0a84a", Y="#fff0a8"))


def blocks():
    fjord, fathom = fjordstone(), fathomstone()
    save_block(fjord, "fjordstone")
    save_block(fathom, "fathomstone")
    save_block(bricks(FJORD, 11, "#43474c"), "fjordstone_bricks")
    save_block(bricks(FATHOM, 4, "#101b22"), "fathomstone_bricks")
    save_block(ore(fjord, SILVER, HORN_LUMPS), "hornsilver_ore")
    save_block(ore(fathom, DEEP, DEEP_LUMPS), "fathomite_ore")
    save_block(metal_block(SILVER, 2, False), "hornsilver_block")
    save_block(metal_block(DEEP, 6, True), "fathomite_block")
    save_block(runestone(fjord), "runestone")
    save_block(heather(), "heather")
    save_block(lanternweed(), "lanternweed")
    save(fjord, f"assets/{MOD}/textures/gui/advancements/fjordstone.png", "mc/1.x")
    save(fjord, f"assets/{MOD}/textures/gui/advancements/fjordstone.png", "mc/26")


# ---------------------------------------------------------------------------------- items

def materials():
    save_item(draw([
        "................",
        "................",
        "................",
        "......ooo.......",
        ".....ohhlo......",
        "...oohlllmoo....",
        "..ohhlmmlmmlo...",
        "..ohlmaammdlmo..",
        ".oollmbaomdmmo..",
        ".ohlmmdoohlmdo..",
        ".olmddoohllmdo..",
        "..oddo.olmmdo...",
        "...oo..oddoo....",
        "........oo......",
        "................",
        "................",
    ], SILVER), "raw_hornsilver")
    save_item(draw([
        "................",
        "................",
        "................",
        "................",
        "..........ooo...",
        "........oohhlo..",
        "......oohhllmo..",
        "....oohhllmlmdo.",
        "..oohhllmllmmdo.",
        ".ohhllmllmmmddo.",
        ".olmmllmmmddoo..",
        ".odmmmmmddoo....",
        "..oddmddoo......",
        "...oddoo........",
        "....oo..........",
        "................",
    ], SILVER), "hornsilver_ingot")
    save_item(draw([
        "................",
        ".......oo.......",
        "......ohho......",
        "......ohlo......",
        "..o..ohllmo.....",
        ".oho.ohlmmo..o..",
        ".ohlooolmmdoolo.",
        ".olmohllmmdohmo.",
        "..olohlmmdoolmo.",
        "..olmolmmdohmdo.",
        "...omoommdolmo..",
        "...oddommdomdo..",
        "....oddomdodo...",
        ".....ooddodo....",
        ".......oooo.....",
        "................",
    ], DEEP), "fathomite")
    save_item(draw([
        "................",
        "...oooooooooo...",
        "..oprrrrrrrrpo..",
        ".oRopppppppPpoo.",
        ".oroppwwpppppRo.",
        "..oppwwwwpLpppo.",
        "..opppwwpLlLppo.",
        "..oPppppLllLppo.",
        "..oppNpppLLpppo.",
        "..opNxNppppwppo.",
        "..oppNpwppwwwpo.",
        "..oPpppwwpppPpo.",
        "..oopppppppppoo.",
        ".oroPpppppppooRo",
        ".oRroooooooorro.",
        "..ooo......ooo..",
    ], dict(o="#3b2719", p="#e3cda0", P="#cbb182", r="#a57a4c", R="#c99c66", w="#7fa79c", L="#6f7f45", l="#9aa65c", N="#9c3b2c", x="#e9dcb8")), "antique_map")
    save_item(draw([
        "................",
        "......obo.......",
        "......bBb.......",
        ".....osSso......",
        "......oSo..b....",
        "....oolmloob....",
        "...olhhmmmlob...",
        "..olhhmmmmmdob..",
        "..olhmmmmmmdo.b.",
        "..olmmmmmmddo.b.",
        "..olmmmmmmddo.b.",
        "..odmmmmmdddob..",
        "...oddmmdddob...",
        "....oodddoob....",
        "......ooo.......",
        "................",
    ], dict(o="#3d2417", b="#6d4a2c", B="#8d643d", s="#8d8f95", S="#d3d6da", l="#c98f5c", h="#e9bf8b", m="#b3744a", d="#87502f")), "air_bladder")


SWORDS = {
    "hornsilver": [
        ".............ooo",
        "............ohho",
        "...........ohhlo",
        "..........ohhlmo",
        ".........ohhlmo.",
        "........ohhlmo..",
        ".......ohhlmo...",
        "..oo..ohhlmo....",
        ".oaaoohhlmo.....",
        ".obaaolhmo......",
        "..obaaomo.......",
        "...osbaao.......",
        "..oSsobaao......",
        "oooso.obbo......",
        "oaao...oo.......",
        "ooo.............",
    ],
    "fathomite": [
        ".............oo.",
        "............ohho",
        "...........ohhlo",
        ".........oohhlo.",
        "........ohhhlmo.",
        ".......ohhhlmo..",
        ".......olhlmo...",
        "..oo.oohhlmdo...",
        ".ohlooohhlmo....",
        ".olmlolhlmo.....",
        "..odmlolmo......",
        "...osdmloo......",
        "..oSsodmlo......",
        ".oSso..odlo.....",
        "oaso....oo......",
        "ooo.............",
    ],
}
PICKAXES = {
    "hornsilver": [
        "................",
        ".....oooooo.....",
        "....ohhhhllo....",
        "....oollllmlos..",
        "......oooommSso.",
        "..........oSaoo.",
        ".........osSoho.",
        "........osSoolo.",
        ".......osSo.olmo",
        "......osSo..olmo",
        ".....osSo...olmo",
        "....osSo....omdo",
        "...osSo......oo.",
        "..osSo..........",
        ".osSo...........",
        "..oo............",
    ],
    "fathomite": [
        "................",
        "...o.ooooo......",
        "..oloohhhloo....",
        "...olhhlllmlos..",
        "....ooooommmSso.",
        "..........oSmoo.",
        ".........osSomo.",
        "........osSoolmo",
        ".......osSo.olho",
        "......osSo..olho",
        ".....osSo...ohlo",
        "....osSo...olmo.",
        "...osSo.....odo.",
        "..osSo.......o..",
        ".osSo...........",
        "..oo............",
    ],
}
SPEARS = {
    "hornsilver": [
        ".............ooo",
        "...........oohho",
        "..........ohhhlo",
        ".........ohhhlmo",
        ".........ohhllo.",
        "........ohhllmo.",
        "........ohllmo..",
        ".......oahlmo...",
        "......oSaaoo....",
        ".....oSsobo.....",
        "....oSso.oo.....",
        "...oSso.........",
        "..oSso..........",
        ".oSso...........",
        "obao............",
        "ooo.............",
    ],
    "fathomite": [
        ".............ooo",
        "...........oohho",
        "..........ohhhlo",
        "......oo.ohhhlmo",
        ".....ohlohhhlmo.",
        ".....olhhhhlmo..",
        "......olhhllmoo.",
        ".......olllmmmlo",
        "......oSaloodmo.",
        ".....oSso..ooo..",
        "....oSso........",
        "...oSso.........",
        "..oSso..........",
        ".oSso...........",
        "oaao............",
        "ooo.............",
    ],
}
TOOLS = {
    "axe": [
        "................",
        "........ooo.....",
        ".......ohhlo....",
        "......ohhlmloo..",
        ".....ohhllmsSo..",
        ".....ohllmsSao..",
        ".....olllsSmmo..",
        ".....ommosSolo..",
        "......ooosSoo...",
        ".......osSo.....",
        "......osSo......",
        ".....osSo.......",
        "....osSo........",
        "...osSo.........",
        "..osSo..........",
        "...oo...........",
    ],
    "shovel": [
        "................",
        "...........ooo..",
        "..........ohhlo.",
        ".........ohhlmlo",
        ".........ohllmmo",
        ".........olmmmdo",
        "..........osmdo.",
        ".........osSoo..",
        "........osSo....",
        ".......osSo.....",
        "......osSo......",
        ".....osSo.......",
        "...oosSo........",
        "..otSso.........",
        "..otto..........",
        "...oo...........",
    ],
    "hoe": [
        "................",
        "......ooooo.....",
        ".....ohhllloo...",
        ".....ollmmmlSo..",
        "......ooooosSmo.",
        ".........osSomo.",
        "........osSo.o..",
        ".......osSo.....",
        "......osSo......",
        ".....osSo.......",
        "....osSo........",
        "...osSo.........",
        "..osSo..........",
        ".osSo...........",
        "..oo............",
        "................",
    ],
}
HELMETS = {
    "hornsilver": [
        "................",
        "................",
        "......oooo......",
        "....oohlaloo....",
        "...ohhllalmmo...",
        "...ohllmammmdo..",
        "..ohllmmammmdo..",
        "..oaaaaaaaaabo..",
        "..olmooamoomdo..",
        "..olmo.ao.omdo..",
        "..olmo.bo.omdo..",
        "..ommo....omdo..",
        "..oddo....oddo..",
        "...oo......oo...",
        "................",
        "................",
    ],
    "fathomite": [
        "................",
        ".......oo.......",
        "......ohlo......",
        "....oohhlmoo....",
        "...ohhohlommo...",
        "..ohhlohlolmmo..",
        "..ohllohlolmmo..",
        "..ohlmmhlmmmdo..",
        "..olmoooooomdo..",
        "..oloaaooaaoo...",
        ".oolmoo..oomdoo.",
        ".olmmo....omddo.",
        "..oddo....oddo..",
        "...oo......oo...",
        "................",
        "................",
    ],
}
ARMOR = {
    "chestplate": [
        "................",
        "..oooo....oooo..",
        ".ohhllo..ollmmo.",
        ".ohllmlooolmmdo.",
        ".ohlmmhllllmmdo.",
        ".olmoohhalmoodo.",
        ".oloo.ohalmo.oo.",
        "..o..ohhallmo...",
        ".....ohlalmmo...",
        ".....obaaaabo...",
        ".....ohlalmdo...",
        ".....olmammdo...",
        ".....olmmmddo...",
        "......oddddo....",
        ".......oooo.....",
        "................",
    ],
    "leggings": [
        "................",
        "...oooooooooo...",
        "...obaaaaaabo...",
        "...ohhlaalmmo...",
        "...ohlloolmdo...",
        "...ohlmoolmdo...",
        "...ohlo..omdo...",
        "...ollo..omdo...",
        "...olmo..omdo...",
        "...oaao..oabo...",
        "...olmo..omdo...",
        "...olmo..omdo...",
        "...ommo..oddo...",
        "....oo....oo....",
        "................",
        "................",
    ],
    "boots": [
        "................",
        "................",
        "................",
        "...ooo....ooo...",
        "..ohhlo..olmmo..",
        "..ohllo..olmdo..",
        "..oaaao..oaabo..",
        "..ohllo..olmdo..",
        "..ohllo..olmdo..",
        ".oohllo..olmdoo.",
        "ohhllmo..olmmmdo",
        "olllmmo..olmmddo",
        "ommmddo..omdddoo",
        ".ooooo....ooooo.",
        "................",
        "................",
    ],
}


def gear():
    for kit, palette in (("hornsilver", SILVER), ("fathomite", DEEP)):
        for name, rows in dict(sword=SWORDS[kit], pickaxe=PICKAXES[kit], helmet=HELMETS[kit], **TOOLS, **ARMOR).items():
            save_item(draw(rows, palette), f"{kit}_{name}")
        save_item(draw(SPEARS[kit], palette), f"{kit}_spear")
        save_item(draw(held_spear(SPEARS[kit]), palette), f"{kit}_spear_in_hand")


def held_spear(rows):
    """The long spear in someone's hand: the one from the inventory the other way around, with a longer shaft."""
    head = 9
    long = [row[::-1] + "." * 16 for row in rows[:head]]
    for y in range(head, 32):
        row = ["."] * 32
        # A grip in the middle, and metal at the end.
        light, dark = "ab" if 17 <= y < 23 and y % 2 else "lm" if y > 28 else "Ss"
        for x, char in zip(range(y - 2, y + 2), ("o", dark, light, "o")):
            if x < 32:
                row[x] = char
        long.append("".join(row))
    # What the head has on both sides of the shaft.
    for y in range(head, 11):
        extra = rows[y][::-1]
        long[y] = "".join(new if old == "." else old for old, new in zip(long[y], extra + "." * 16))
    return long


def worn_armor(kit, palette):
    """Three sheets: the outer layer, the inner one for leggings, and the one for children."""
    def plate(image, left, top, width, height, depth, start=0, end=None, gap=None, trim=None, seed=1):
        """
        One box of the model. start and end are the rows of its sides that have armor.

        gap(x, y) says which places on the front stay open, and trim which rows are edged with the accent color.
        """
        rng = random.Random(seed)
        end = height if end is None else end
        around = 2 * (width + depth)
        for x in range(around):
            front = depth <= x < depth + width
            for y in range(start, end):
                if front and gap and gap(x - depth, y):
                    continue
                corner = x in (0, depth, depth + width, 2 * depth + width)
                tone = 2 + (1 if corner else 0) - (1 if y == start else 0) + (1 if y >= end - 2 else 0)
                tone += rng.choice((0, 0, 0, 1)) - (1 if front and x - depth == width // 2 - 1 else 0)
                color = "hlmd"[max(0, min(3, tone))]
                if trim and y in trim:
                    color = "a" if x % 4 else "b"
                image.putpixel((left + x, top + depth + y), rgba(palette[color]))
        if start == 0:
            for x in range(width):
                for y in range(depth):
                    edge = x in (0, width - 1) or y in (0, depth - 1)
                    image.putpixel((left + depth + x, top + y), rgba(palette["m" if edge else "l"]))

    outer = Image.new("RGBA", (64, 32), CLEAR)
    if kit == "hornsilver":
        # Open around the eyes, with a guard over the nose.
        plate(outer, 0, 0, 8, 8, 8, trim=(3,), gap=lambda x, y: y > 3 and 1 <= x <= 6 and x not in (3, 4) or y > 5 and x in (3, 4))
        for x in range(8):
            outer.putpixel((8 + x, 3), rgba(palette["a"]))
            outer.putpixel((8 + x, 4), rgba(palette["b"]))
    else:
        # A diver's helmet with a crest from front to back.
        plate(outer, 0, 0, 8, 8, 8, trim=(6,), gap=lambda x, y: 3 <= y <= 5 and 1 <= x <= 6)
        for y in range(8):
            outer.putpixel((11, y), rgba(palette["h"]))
            outer.putpixel((12, y), rgba(palette["h" if y % 2 else "a"]))
    plate(outer, 16, 16, 8, 12, 4, 0, 11, trim=(7,), seed=2)
    plate(outer, 40, 16, 4, 12, 4, 0, 5, trim=(4,), seed=3)
    plate(outer, 0, 16, 4, 12, 4, 7, 12, trim=(7,), seed=4)
    inner = Image.new("RGBA", (64, 32), CLEAR)
    plate(inner, 0, 16, 4, 12, 4, 0, 9, trim=(5,), seed=5)
    plate(inner, 16, 16, 8, 12, 4, 7, 12, trim=(8,), seed=6)
    child = Image.new("RGBA", (64, 64), CLEAR)
    plate(child, 0, 0, 9, 8, 8, trim=(3,), gap=lambda x, y: y > 3 and 1 <= x <= 7)
    plate(child, 0, 17, 6, 5, 3, trim=(3,), seed=2)
    plate(child, 30, 17, 2, 5, 3, 0, 3, seed=3)
    plate(child, 30, 25, 2, 5, 3, 0, 3, seed=3)
    plate(child, 0, 25, 3, 4, 3, seed=4)
    plate(child, 12, 25, 3, 4, 3, seed=4)

    save(outer, f"assets/minecraft/textures/models/armor/{MOD}_{kit}_layer_1.png", "mc/1.20.1")
    save(inner, f"assets/minecraft/textures/models/armor/{MOD}_{kit}_layer_2.png", "mc/1.20.1")
    save(outer, f"assets/{MOD}/textures/models/armor/{kit}_layer_1.png", "mc/1.21.1")
    save(inner, f"assets/{MOD}/textures/models/armor/{kit}_layer_2.png", "mc/1.21.1")
    for folder, image in (("humanoid", outer), ("humanoid_leggings", inner), ("humanoid_baby", child)):
        save(image, f"assets/{MOD}/textures/entity/equipment/{folder}/{kit}.png", "mc/26")


# ---------------------------------------------------------------------------------- atlas

INK = "#3b2719"


def parchment():
    values = 0.5 + 0.17 * smooth_noise(4, 4, size=128) + 0.13 * smooth_noise(9, 16, size=128) + 0.05 * np.random.default_rng(3).uniform(-1, 1, (128, 128))
    # The middle color is the one that the torn edges of the map fade into.
    image = shades(values, ["#cdb387", "#d3ba8e", "#d9c299", "#dec9a2", "#e3d0ab"])
    rng = random.Random(6)
    for _ in range(26):
        # Fibers and specks.
        x, y, length = rng.randrange(128), rng.randrange(128), rng.choice((1, 1, 2, 3, 4))
        for i in range(length):
            image.putpixel(((x + i) % 128, (y + i // 3) % 128), rgba("#c2a679"))
    return image


def frame():
    """Nine pieces of 32 by 32: dark leather with brass corners, and a line of ink around the map."""
    size, width = 96, 12
    image = Image.new("RGBA", (128, 128), CLEAR)
    grain = smooth_noise(7, 24, size=96)
    leather = ["#3a2416", "#472d1c", "#543723", "#61412b"]
    for y in range(size):
        for x in range(size):
            edge = min(x, y, size - 1 - x, size - 1 - y)
            if edge >= width:
                color = "#d9c299"
            elif edge == 0:
                color = "#1f120a"
            elif edge == width - 1:
                color = INK
            elif edge == width - 2:
                color = "#a98a5a"
            elif edge == width - 3:
                color = "#24150c"
            else:
                light = 0.55 + 0.35 * grain[y, x] + (0.2 if edge == 1 and x + y < size else 0)
                color = leather[int(np.clip(light * 4, 0, 3))]
                # Stitches.
                if edge == 5 and (x if min(y, size - 1 - y) == edge else y) % 8 in (1, 2, 3, 4):
                    color = "#c39a63"
            image.putpixel((x, y), rgba(color))
    corner = [
        "ooooooooooooooo.",
        "oYyyyyyyyyyyyyo.",
        "oyYYyyyyyyyybo..",
        "oyYyyooooyybo...",
        "oyyyoRRoyybo....",
        "oyyooRRoybo.....",
        "oyyoRoooyo......",
        "oyyoooooo.......",
        "oyyyyyybo.......",
        "oyyyyybo........",
        "oyyyybo.........",
        "oyyybo..........",
        "oyybo...........",
        "oybo............",
        "ooo.............",
        "................",
    ]
    brass = draw(corner, dict(o="#2a190d", Y="#f6dc8c", y="#cf9f4a", b="#93682b", R="#7f9f96"))
    for flip_x in (False, True):
        for flip_y in (False, True):
            piece = brass
            if flip_x:
                piece = piece.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
            if flip_y:
                piece = piece.transpose(Image.Transpose.FLIP_TOP_BOTTOM)
            image.alpha_composite(piece, (size - 16 if flip_x else 0, size - 16 if flip_y else 0))
    return image


# In the order of LandmarkKind. 1 to 4 are colors from dark to light, a and b are accents.
ICONS = {
    "fog_bank": (["............", "...3333.....", "..344443.33.", ".34444443443", "344444444444", "233344433332", "............",
                  ".33333..333.", "............", "...3333333..", "............", "............"],
                 {"2": "#8a9aa0", "3": "#b9c6c9", "4": "#e8eeee"}),
    "smoke_signal": (["......34....", ".....344....", "....344.....", "....334.....", ".....334....", "......33....", ".....33.....", ".....a......",
                      "....abb.....", "...abbba....", "..2211122...", "..12222221.."],
                     {"1": "#4a2e1b", "2": "#7a5233", "3": "#9aa0a2", "4": "#d5d9da", "a": "#d9592b", "b": "#ffc04d"}),
    "runestone": (["............", "....2233....", "...223333...", "...2a3a33...", "...2aa333...", "...2a3a33...", "...223333...", "...2aaa33...",
                   "...223a33...", "..2222333g..", ".gg222233gg.", "..gggggggg.."],
                  {"2": "#5a6166", "3": "#8b9296", "a": "#59e0c4", "g": "#6f8745"}),
    "wreck": (["......1.....", "......13333.", "..2...1a3a3.", ".22...13333.", ".2....1a3a..", ".2....133.2.", ".22...1...22", "..222222222.",
               "...2122122..", "....22222...", "............", "............"],
              {"1": "#3f2718", "2": "#8a5a34", "3": "#e6dcc2", "a": "#b23a2b"}),
    "watchtower": (["...2.22.2...", "...222333...", "...222333...", "....2233....", "....2a33....", "....2a33....", "....2233....", "....2233....",
                    "....22a3....", "...222a33...", "...222333...", "..gggggggg.."],
                   {"2": "#5a6166", "3": "#969da0", "a": "#2b2320", "g": "#6f8745"}),
    "maelstrom": (["............", "...333333...", "..3.....333.", ".3..2222..33", ".3.2....2.33", "33.2.11.2.3.", "33.2..1.2.3.", "33.22..2..3.",
                   ".33..22..3..", "..33....3...", "...33333....", "............"],
                  {"1": "#123c4d", "2": "#2b7a8c", "3": "#58b0b8"}),
    "sunken_hall": (["............", ".....33.....", "....3223....", "..33222233..", ".3333333333.", "..2.3223.2..", "..2.3113.2..", "..2.3113.2..",
                     "..2.3113.2..", ".2222222222.", "222222222222", "............"],
                    {"1": "#e8c766", "2": "#2a6f78", "3": "#5fb5ae"}),
    "horn": (["............", ".....4......", "....443.....", "....4432....", "...444322...", "...443322...", "..43333222..", "..3333.221..",
              ".33333222111", ".3333222211.", "333322222111", "............"],
             {"1": "#4d4a48", "2": "#6f6d6b", "3": "#a19d96", "4": "#f4f0e4"}),
}


def outlined(image, color):
    """Adds a line around everything that is drawn."""
    result = Image.new("RGBA", image.size, CLEAR)
    width, height = image.size
    for y in range(height):
        for x in range(width):
            if image.getpixel((x, y))[3]:
                result.putpixel((x, y), image.getpixel((x, y)))
            elif any(0 <= x + dx < width and 0 <= y + dy < height and image.getpixel((x + dx, y + dy))[3] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                result.putpixel((x, y), rgba(color))
    return result


def icons():
    """Two rows of landmarks, explored and not, then sixteen arrows for the player, then the compass rose."""
    sheet = Image.new("RGBA", (128, 128), CLEAR)
    for index, (rows, palette) in enumerate(ICONS.values()):
        icon = Image.new("RGBA", (16, 16), CLEAR)
        paste(icon, rows, palette, 2, 2)
        # A light rim keeps the marks apart from the land below them.
        sheet.alpha_composite(outlined(outlined(icon, "#2a1a10"), "#f6e9c8"), (index * 16, 0))
        # Not explored yet: only sketched in ink, with a question mark.
        sketch = icon.copy()
        for y in range(16):
            for x in range(16):
                r, g, b, a = icon.getpixel((x, y))
                if a:
                    light = (r * 3 + g * 4 + b) / 8
                    sketch.putpixel((x, y), rgba("#6b4d34" if light < 90 else "#a98c63" if light < 160 else "#e9d9b3"))
        sketch = outlined(outlined(sketch, "#5a3f2a"), "#f6e9c8")
        mark = [".oooo.", "oaaaao", "oaooao", ".ooao.", ".oaoo.", ".oooo.", ".oao..", ".ooo.."]
        paste(sketch, mark, dict(o="#5e1d14", a="#ffe9c0"), 10, 0)
        sheet.alpha_composite(sketch, (index * 16, 16))
    for step in range(16):
        angle = math.tau * step / 16
        arrow = Image.new("RGBA", (16, 16), CLEAR)
        # Points in turned coordinates: forward is up.
        for y in range(16):
            for x in range(16):
                hits = 0
                for sx in (0.25, 0.75):
                    for sy in (0.25, 0.75):
                        dx, dy = x + sx - 8, y + sy - 8
                        side = dx * math.cos(angle) + dy * math.sin(angle)
                        ahead = dx * math.sin(angle) - dy * math.cos(angle)
                        hits += -4 <= ahead <= 5.6 and abs(side) <= (5.6 - ahead) * 0.42 and not (ahead < -1.6 and abs(side) < (-1.6 - ahead) * 1.1)
                if hits >= 2:
                    dx, dy = x + 0.5 - 8, y + 0.5 - 8
                    arrow.putpixel((x, y), rgba("#e8573f" if dx * math.cos(angle) + dy * math.sin(angle) < 0 else "#b02f22"))
        sheet.alpha_composite(outlined(arrow, "#fff1cf"), (step % 8 * 16, 32 + step // 8 * 16))
    rose = Image.new("RGBA", (32, 32), CLEAR)
    for y in range(32):
        for x in range(32):
            dx, dy = x - 15.5, y - 15.5 - 1
            distance, turn = math.hypot(dx, dy), math.atan2(dx, -dy)
            for length, width, offset in ((8.5, 2.6, math.pi / 4), (13.5, 3.2, 0)):
                spoke = round((turn - offset) / (math.pi / 2)) * math.pi / 2 + offset
                ahead = distance * math.cos(turn - spoke)
                side = distance * math.sin(turn - spoke)
                if 0 <= ahead <= length and abs(side) <= width * (1 - ahead / length) + 0.25:
                    rose.putpixel((x, y), rgba("#4a3222" if side > 0 else ("#c8472f" if abs(spoke) < 0.1 else "#efe0bb") if offset == 0 else "#a98c63"))
            if 10.2 < distance < 11.1 and not rose.getpixel((x, y))[3]:
                rose.putpixel((x, y), rgba("#6b4d34"))
    sheet.alpha_composite(outlined(rose, "#4a3222"), (0, 64))
    return sheet


def fog_puffs():
    for number in range(3):
        rng = np.random.default_rng(20 + number)
        blobs = [(rng.uniform(9, 23), rng.uniform(11, 21), rng.uniform(5, 9)) for _ in range(7)]
        image = Image.new("RGBA", (32, 32), CLEAR)
        for y in range(32):
            for x in range(32):
                thick = sum(max(0, 1 - math.hypot(x + 0.5 - bx, (y + 0.5 - by) * 1.25) / r) for bx, by, r in blobs)
                edge = max(0, 1 - (math.hypot(x - 15.5, y - 15.5) / 15.5) ** 4)
                alpha = min(1, thick * 1.15) * edge
                # A few steps, so that it looks like pixel art up close.
                step = math.floor(alpha * 6 + 0.35) / 6
                if step > 0:
                    light = 255 if y < 15 or alpha > 0.8 else 238
                    image.putpixel((x, y), (light, light, 255, int(min(1, step) * 235)))
        save(image, f"assets/{MOD}/textures/particle/fog_puff_{number}.png")


def main():
    blocks()
    materials()
    gear()
    worn_armor("hornsilver", SILVER)
    worn_armor("fathomite", DEEP)
    save(parchment(), f"assets/{MOD}/textures/gui/atlas/parchment.png")
    save(frame(), f"assets/{MOD}/textures/gui/atlas/frame.png")
    save(icons(), f"assets/{MOD}/textures/gui/atlas/icons.png")
    fog_puffs()


if __name__ == "__main__":
    main()
