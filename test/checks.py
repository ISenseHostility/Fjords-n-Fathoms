"""The tests. Each one gets `start`, which starts a server and the game with the settings it needs.

A check has a name that says what players would notice. Checks wait until something happens, with a generous limit, so a
slow machine can't fail them. In the flat world the ground is at y=-61 and the first free block above it at y=-60.
"""
import json
import math
import re
import subprocess
import time
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image

import prepare
import world
from game import PLAYER, player_id

MOD = "fjords_and_fathoms"
SKERRIES = f"{MOD}:skerries"
SEED = 1
SETS = ("hornsilver", "fathomite")
ARMOR = {"head": "helmet", "chest": "chestplate", "legs": "leggings", "feet": "boots"}
# A block that shows that a landmark has been built, and how far below and above its spot to look for it.
BUILT = {"smoke_signal": ("minecraft:campfire", -3, 9), "runestone": (f"{MOD}:runestone", -3, 9), "wreck": ("minecraft:chest", -3, 9),
         "watchtower": ("minecraft:chest", -4, 20), "sunken_hall": ("minecraft:chest", -4, 12), "horn": (f"{MOD}:hornsilver_ore", -45, 3),
         "maelstrom": ("minecraft:bubble_column", -30, -10)}


def number(text, pattern):
    match = re.search(pattern, text)
    return float(match[1]) if match else math.nan


def count(items, item):
    """How many of an item are in what `data get ... Items` shows. Before 1.20.5 a count looks like 'Count: 3b'."""
    return [int(n) for n in re.findall(r"[Cc]ount: (\d+)", items)] if f'"{item}"' in items else items


def with_data(game, item, old, new):
    """An item with more data, as written before and since 1.20.5."""
    return f"{item}{{{old}}}" if game.minecraft < (1, 20, 5) else f"{item}[{new}]"


def silk_touch(game, tool):
    levels = '{"minecraft:silk_touch":1}'
    return with_data(game, tool, 'Enchantments:[{id:"minecraft:silk_touch",lvl:1}]',
                     f"enchantments={levels if game.new else '{levels:' + levels + '}'}")


def dig(game, x, y, z, tool="minecraft:diamond_pickaxe"):
    """What a block drops, as the items in a chest."""
    game.put(0, -50, 0, "minecraft:air")
    game.put(0, -50, 0, "minecraft:chest")
    game.command(f"loot insert 0 -50 0 mine {x} {y} {z} {tool}")
    return game.command("data get block 0 -50 0 Items")


def attribute(game, name):
    """1.21.2 took 'generic.' out of the names."""
    prefix = "minecraft:" if game.new else "minecraft:generic."
    return number(game.player(f"attribute {{}} {prefix}{name} get"), r"is (-?\d+\.\d+)")


def hold(game, item):
    game.player(f"item replace entity {{}} weapon.mainhand with {item}")


def wear(game, material):
    """A full set of armor, or none."""
    for slot, piece in ARMOR.items():
        game.player(f"item replace entity {{}} armor.{slot} with {material + '_' + piece if material else 'minecraft:air'}")


def health(game):
    return number(game.player("data get entity {} Health"), r"data: ([\d.]+)f")


def height(game):
    return number(game.player("data get entity {} Pos[1]"), r"data: (-?[\d.]+)d")


def has_done(game, advancement):
    return game.test(f"entity @a[advancements={{{MOD}:{advancement}=true}}]")


def pixels(game, name, left, top, right, bottom):
    """A part of the screen, with its corners as shares of the whole."""
    picture = Image.open(game.photo(name)).convert("RGB")
    width, height = picture.size
    return np.asarray(picture.crop((int(left * width), int(top * height), int(right * width), int(bottom * height)))).astype(float)


# ----------------------------------------------------------------------------------- voyage

def places(game):
    """Every landmark near the middle of the Skerries by kind, nearest first, and from where to see each smoke signal."""
    java = prepare.java(game.target.java) / "bin/java"
    text = subprocess.run([java, "-cp", game.jar, Path(__file__).with_name("Landmarks.java"), str(SEED)], capture_output=True, text=True,
                          env=game.environment(), check=True).stdout
    found, views = {}, {}
    for line in text.splitlines():
        what, *rest = line.split()
        if what == "PLACE":
            kind, x, y, z, mark, _ = rest
            found.setdefault(kind, []).append((int(x), int(y), int(z), mark))
        elif what == "VIEW":
            views[rest[0]] = tuple(map(int, rest[1:]))
    for spots in found.values():
        spots.sort(key=lambda spot: math.hypot(spot[0], spot[2]))
    return found, views


def atlas(game):
    # Before 26.1 the atlas is written at once. There, "flush" also waits for every chunk that's still being generated.
    game.command("save-all flush" if game.new else "save-all")
    return world.atlas(game.world, game.minecraft, player_id(PLAYER))


def dimension(game):
    return re.search(r'"([\w:]+)"$', game.player("data get entity {} Dimension"))[1]


def go(game, x, y, z, look="0 0"):
    game.player(f"execute in {SKERRIES} run tp {{}} {x} {y} {z} {look}")


def take_boat(game, where, x, z):
    """Puts the player in a new boat, and returns whether they sit in it. Takes a few attempts if the place isn't loaded yet."""
    boat = "minecraft:oak_boat" if game.new else "minecraft:boat"

    def seated():
        game.command(f"kill @e[type={boat}]")
        game.player(f"execute in {where} run tp {{}} {x} 63 {z} 180 0")
        game.command(f"execute in {where} run summon {boat} {x} 63 {z} {{Rotation:[180f,0f],Tags:[\"mine\"]}}")
        game.player("ride {} mount @e[tag=mine,limit=1]")
        time.sleep(1)
        return in_boat(game)
    return game.until(seated, 60)


def sail(game, where, x, z, mate=None):
    """Puts the player, and a mate behind them, in a boat 30 blocks south of a fog bank, and rows until the other side is reached.
    Returns whether it was."""
    before = dimension(game)
    game.player(f"execute in {where} run tp {{}} {x + .5} 63 {z + 30.5} 180 0")
    # Nothing may be in the way, like ice or kelp.
    clear = f"execute in {where} run fill {x - 3} 63 {z + 5} {x + 3} 66 {z + 34} minecraft:air"
    game.until(lambda: "not loaded" not in game.command(clear), 60)
    if not take_boat(game, where, x + .5, z + 30.5):
        return False
    if mate:
        game.command(f"execute in {where} run tp {mate} {x + .5} 63 {z + 30.5} 180 0")
        game.command(f"ride {mate} mount @e[tag=mine,limit=1]")
    time.sleep(2)
    return game.key("w", lambda: dimension(game) != before, 30)


def look(x, y, z, at_x, at_y, at_z):
    """Which way to look from a spot where someone stands, as the end of a teleport command."""
    dx, dy, dz = at_x - x, at_y - (y + 1.62), at_z - z
    return f"{math.degrees(math.atan2(-dx, dz)):.1f} {-math.degrees(math.atan2(dy, math.hypot(dx, dz))):.1f}"


def in_boat(game):
    return "boat" in game.player("data get entity {} RootVehicle.Entity.id")


def fog_closes_in(game, x, z):
    """Nothing but pale fog is left of a black wall that stands 60 blocks away."""
    wall = f"fill {x - 40} 63 {z - 60} {x + 40} 95 {z - 60} "
    game.command(wall + "minecraft:black_concrete")
    game.player(f"tp {{}} {x + .5} 66 {z + .5} 180 0")
    seen = []

    def pale():
        part = pixels(game, "fog", .1, .35, .4, .5)
        seen.append((round(part.mean()), round(part.std())))
        return seen[-1][0] > 90 and seen[-1][1] < 14
    game.check_until("the fog bank hides everything", pale, 30, lambda: seen[-3:])
    game.command(wall + "minecraft:air")


def find_bank(game):
    """Uses the map in the Overworld, like a player who has just crafted it."""
    game.calm_world()
    game.player("clear {}")
    game.player(f"give {{}} {MOD}:antique_map")
    time.sleep(1)
    game.click()
    bank = []
    game.check_until("the map finds a fog bank", lambda: bank.append(atlas(game)["bank"]) or bank[-1], 20)
    return bank[-1] or (0, 0)


def open_atlas(game):
    """Opens the atlas and closes it again."""
    if game.server:
        # The player may have picked up something else on the way.
        hold(game, f"{MOD}:antique_map")
        time.sleep(1)
    game.click()
    seen = []

    def parchment():
        red, green, blue = pixels(game, "atlas", .15, .7, .4, .85).mean(axis=(0, 1))
        seen.append((round(red), round(green), round(blue)))
        return red > 180 and red > green > blue and red - blue > 35
    good = game.check_until("the map opens as an atlas", parchment, 15, lambda: seen[-3:])
    time.sleep(1)
    game.photo("atlas")
    game.key("Escape")
    time.sleep(.5)
    return good


def voyage(start):
    """From the map in the Overworld through the fog, to every kind of landmark in the Skerries, and home again."""
    with start(world="normal", seed=SEED, view=8) as game:
        c, player, check, check_until = game.command, game.player, game.check, game.check_until
        spots, views = places(game)
        x, z = find_bank(game)
        check("using the map is the first advancement", has_done(game, "root"))
        player("gamemode spectator {}")
        player(f"tp {{}} {x} 80 {z} 180 20")
        time.sleep(6)
        check("the fog bank lies on the sea", game.block(x, 62, z, "minecraft:water"), (x, z))
        fog_closes_in(game, x, z)

        # Without the map the fog is just fog.
        player("gamemode survival {}")
        player("clear {}")
        check("the fog leads nowhere without the map", not sail_past(game, x, z))
        player(f"give {{}} {MOD}:antique_map")
        if not check("a boat sails through the fog bank to the Skerries", sail(game, "minecraft:overworld", x, z)
                     and dimension(game) == SKERRIES, dimension(game)):
            return
        check_until("the player is still in the boat", lambda: in_boat(game), 40, lambda: player("data get entity {} RootVehicle"))
        check_until("the crossing is an advancement", lambda: has_done(game, "crossing"), 5)
        check_until("the atlas starts to fill", lambda: atlas(game)["seen"] > 50, 40, lambda: atlas(game))
        check("the sea is deep", c(f"execute in {SKERRIES} if block 0 -60 0 minecraft:water") and
              "passed" in c(f"execute in {SKERRIES} if block 0 -30 0 minecraft:water"))
        player("ride {} dismount")

        # From far away a smoke signal is marked as unexplored. Going there explores it.
        player("gamemode spectator {}")
        smoke = next(spot for spot in spots["smoke_signal"] if spot[3] in views)
        view = views[smoke[3]]
        go(game, *view, look(*view, *smoke[:3]))
        check_until("a smoke signal far away is marked as unexplored", lambda: atlas(game)["marks"].get(smoke[3]) == 1, 15,
                    lambda: (smoke, atlas(game)["marks"]))
        game.photo("sighted")
        check_until("seeing it is an advancement", lambda: has_done(game, "sighting"), 5)
        for kind, (block, below, above) in BUILT.items():
            place = smoke if kind == "smoke_signal" else spots[kind][0]
            px, py, pz, mark = place
            go(game, px + .5, py + 2, pz + 6.5, "180 15")
            check_until(f"a visit explores the {kind}", lambda: atlas(game)["marks"].get(mark) == 2, 20, lambda: (place, atlas(game)["marks"]))
            time.sleep(2)
            game.photo(kind)
            if kind == "runestone":
                read_runes(game, px, py, pz)
            else:
                check_until(f"visiting the {kind} is an advancement", lambda: has_done(game, kind), 5)
            built = c(f"execute in {SKERRIES} run fill {px - 10} {py + below} {pz - 10} {px + 10} {py + above} {pz + 10} "
                      f"minecraft:air replace {block}")
            check(f"the {kind} is really there", re.search(r"filled \d", built), (place, built))

        # Ore on the sea floor, near the hall.
        px, py, pz, _ = spots["sunken_hall"][0]
        ore = [c(f"execute in {SKERRIES} run fill {px + dx} {py - 25} {pz + dz} {px + dx + 30} {py + 5} {pz + dz + 30} minecraft:air "
                 f"replace {MOD}:fathomite_ore") for dx in (-31, 0) for dz in (-31, 0)]
        check("there is fathomite on the sea floor", any(re.search(r"filled \d", text) for text in ore), ore)

        player("gamemode creative {}")
        go(game, 0.5, 63, 40.5, "180 0")
        time.sleep(3)
        open_atlas(game)

        # Home, on the side where the player came from.
        player("gamemode survival {}")
        check("a boat sails home", sail(game, SKERRIES, 0, 0) and dimension(game) == "minecraft:overworld", dimension(game))
        there = [number(player(f"data get entity {{}} Pos[{i}]"), r"data: (-?[\d.]+)d") for i in (0, 2)]
        check("home is where the fog bank was", math.hypot(there[0] - x, there[1] - z) < 60 and there[1] > z, (there, x, z))
        check_until("the player is in the boat at home", lambda: in_boat(game), 40)
        game.check_logs()


def crew(start):
    """Two players in one boat cross over together, and the one without a map finds the way home alone."""
    mate = "Mate"
    with start(world="normal", seed=SEED, view=6) as game:
        screen = game.join(mate)
        x, z = find_bank(game)
        game.check("a boat with two players sails to the Skerries", sail(game, "minecraft:overworld", x, z, mate) and
                   dimension(game) == SKERRIES, dimension(game))

        def boats():
            return re.findall(r"\[I;[^\]]+\]", game.command("execute as @a on vehicle run data get entity @s UUID"))
        game.check_until("both are back in the same boat", lambda: len(boats()) == 2 and len(set(boats())) == 1, 40, boats)
        game.check("the captain still steers", "passed" in game.command(
            f"execute as {game.name} on vehicle on controller if entity @s[name={game.name}]"))
        game.check("both get the advancement", len(re.findall("passed", game.command(
            f"execute as @a[advancements={{{MOD}:crossing=true}}] if entity @s"))) == 2)

        def both_at_home():
            return game.command("execute as @a at @s if dimension minecraft:overworld run data get entity @s Dimension").count("overworld") == 2
        sail(game, SKERRIES, 0, 0, mate)
        game.check_until("both sail home", both_at_home, 10)
        time.sleep(6)
        game.check("both stay at home", both_at_home() and len(boats()) == 2)

        # From here on the mate is on their own.
        game.player("ride {} dismount")
        game.player("gamemode spectator {}")
        game.name, game.display = mate, screen
        game.player("ride {} dismount")
        go(game, 0.5, 63, 40.5)
        game.check("a boat sails home without a map", sail(game, SKERRIES, 0, 0) and dimension(game) == "minecraft:overworld", dimension(game))
        there = [number(game.player(f"data get entity {{}} Pos[{i}]"), r"data: (-?[\d.]+)d") for i in (0, 2)]
        game.check("home is the fog bank that both came through", math.hypot(there[0] - x, there[1] - z) < 60, (there, x, z))
        game.check_logs()


def sail_past(game, x, z):
    """Whether someone without a map is taken anywhere from the very middle of the bank."""
    if not take_boat(game, "minecraft:overworld", x + .5, z + .5):
        return True
    time.sleep(3)
    gone = dimension(game) != "minecraft:overworld"
    game.player("ride {} dismount")
    game.command("kill @e[tag=mine]")
    return gone


def find_rune(game, x, y, z):
    """The height of the stone with the runes. The ground decides how far it is above or below the spot of the landmark."""
    return next((y + up for up in range(-2, 8) if "passed" in game.command(
        f"execute in {SKERRIES} if block {x} {y + up} {z} {MOD}:runestone")), y)


def read_runes(game, x, y, z):
    before, top = atlas(game), find_rune(game, x, y, z)
    game.player("gamemode creative {}")
    game.command(f"execute in {SKERRIES} run fill {x} {top} {z + 1} {x} {top + 1} {z + 2} minecraft:air")
    game.command(f"execute in {SKERRIES} run setblock {x} {top - 1} {z + 2} minecraft:stone")
    go(game, x + .5, top, z + 2.5, look(x + .5, top, z + 2.5, x + .5, top + .5, z + .5))
    time.sleep(1.5)
    game.click()
    game.check_until("the runes tell what else is on the island", lambda: has_done(game, "runes"), 8)
    after = atlas(game)
    game.check("the runes draw the island", after["seen"] > before["seen"], (before, after))
    game.key("Escape")
    game.key("Escape")
    game.player("gamemode spectator {}")


# ------------------------------------------------------------------------------------- gear

def gear(start):
    """Every drop and recipe, the way to diamonds, and what the two sets can do."""
    with start() as game:
        c, player, put, check, check_until = game.command, game.player, game.put, game.check, game.check_until
        game.calm_world()
        c("difficulty peaceful")
        game.rule("naturalRegeneration", "minecraft:natural_health_regeneration", "false")
        player("gamemode creative {}")
        player("tp {} 0.5 -60 0.5 0 20")
        drops(game)
        for recipe in game.recipes():
            player(f"recipe take {{}} {MOD}:{recipe}")
            answer = player(f"recipe give {{}} {MOD}:{recipe}")
            check(f"the recipe {recipe} works", "Unlocked 1" in answer, answer)
        for table in game.files(rf"data/{MOD}/loot_tables?/chests/(\w+)\.json"):
            put(0, -50, 0, "minecraft:air")
            put(0, -50, 0, "minecraft:chest")
            c(f"loot insert 0 -50 0 loot {MOD}:chests/{table}")
            found = c("data get block 0 -50 0 Items")
            check(f"there is something in the chests of the {table}", "id:" in found, found)
        texts(game)
        same_as_diamond(game)

        player("gamemode survival {}")
        diamonds(game)
        durability(game)
        if game.new:
            spears(game)
        falling(game)
        climbing(game)
        diving(game)
        game.check_logs()


def drops(game):
    check, put = game.check, game.put
    blocks = game.blocks()
    check("every block but the runestone has a loot table", blocks and set(blocks) - {"runestone"} == set(game.drops()) - {"runestone"},
          (blocks, game.drops()))
    special = {"hornsilver_ore": "raw_hornsilver", "fathomite_ore": "fathomite"}
    put(0, -52, 4, "minecraft:dirt")
    for name in blocks:
        if name == "runestone":
            continue
        # Lanternweed only grows under water.
        put(0, -51, 4, f"{MOD}:{name}")
        wanted = special.get(name, name)
        found = dig(game, 0, -51, 4)
        numbers = count(found, f"{MOD}:{wanted}")
        check(f"{name} drops {wanted}", isinstance(numbers, list) and len(numbers) == 1 and 1 <= numbers[0] <= 4, found)
        if name in special:
            found = dig(game, 0, -51, 4, silk_touch(game, "minecraft:diamond_pickaxe"))
            check(f"{name} drops itself with Silk Touch", count(found, f"{MOD}:{name}") == [1], found)
    put(0, -51, 4, f"{MOD}:fjordstone_brick_slab[type=double]")
    found = dig(game, 0, -51, 4)
    check("a double slab drops 2 slabs", count(found, f"{MOD}:fjordstone_brick_slab") == [2], found)
    put(0, -51, 4, "minecraft:air")


def texts(game):
    """Everything in the jar has a name, and so does every landmark and advancement."""
    with zipfile.ZipFile(game.jar) as jar:
        english = json.loads(jar.read(f"assets/{MOD}/lang/en_us.json"))
        wanted = {match for name in jar.namelist() if re.match(rf"data/{MOD}/advancements?/(?!recipes)", name) and name.endswith(".json")
                  for match in re.findall(r'"translate": ?"([^"]+)"', jar.read(name).decode())}
    wanted |= {f"block.{MOD}.{name}" for name in game.blocks()}
    wanted |= {f"item.{MOD}.{name}" for name in game.files(rf"assets/{MOD}/models/item/(\w+)\.json")
               if name not in game.blocks() and not re.search(r"_(inventory|in_hand)$", name)}
    wanted |= {f"landmark.{MOD}.{kind}{state}" for kind in (*BUILT, "fog_bank") for state in ("", ".unexplored")}
    missing = sorted(key for key in wanted if not english.get(key, "").strip())
    game.check("everything has a name", not missing, missing)


def same_as_diamond(game):
    """The two sets are as strong as diamond."""
    names = ("attack_damage", "attack_speed", "armor", "armor_toughness")

    def strength(material):
        wear(game, material)
        found = []
        for tool in ("sword", "axe", "pickaxe", "shovel", "hoe", *(["spear"] if game.new else [])):
            hold(game, f"{material}_{tool}")
            time.sleep(.3)
            found.append([attribute(game, name) for name in names])
        return found
    diamond = strength("minecraft:diamond")
    for material in SETS:
        found = strength(f"{MOD}:{material}")
        game.check(f"{material} is as strong as diamond", found == diamond, (found, diamond))
    wear(game, None)


def mine(game, block, item, seconds=20):
    """Mines a block that's 3 blocks away the way a player does, and returns whether it's gone."""
    game.command("kill @e[type=minecraft:item]")
    hold(game, item)
    game.player("tp {} 0.5 -60 0.5 " + look(.5, -60, .5, .5, -58.5, 3.5))
    game.put(0, -59, 3, block)
    time.sleep(.5)
    gone = game.hold_mouse(1, lambda: game.block(0, -59, 3, "minecraft:air"), seconds)
    time.sleep(.3)
    return gone


def diamonds(game):
    """Diamond ore needs a pickaxe from the Skerries."""
    def dropped():
        return 'minecraft:diamond"' in game.command("execute as @e[type=minecraft:item] run data get entity @s Item.id")
    for ore in ("diamond_ore", "deepslate_diamond_ore"):
        check = game.check
        check(f"an iron pickaxe breaks {ore}", mine(game, f"minecraft:{ore}", "minecraft:iron_pickaxe", 30))
        check(f"an iron pickaxe gets nothing from {ore}", not dropped())
        for material in (*(f"{MOD}:{name}" for name in SETS), "minecraft:diamond"):
            check(f"a pickaxe of {material} gets diamonds from {ore}", mine(game, f"minecraft:{ore}", f"{material}_pickaxe") and dropped())
    for ore, tool, item in (("hornsilver_ore", "iron", "raw_hornsilver"), ("fathomite_ore", "iron", "fathomite")):
        game.check(f"an iron pickaxe is enough for {ore}", mine(game, f"{MOD}:{ore}", f"minecraft:{tool}_pickaxe", 30) and
                   item in game.command("execute as @e[type=minecraft:item] run data get entity @s Item.id"))
    game.command("kill @e[type=minecraft:item]")


def durability(game):
    """780 uses, and 1561 for diamond."""
    for material in SETS:
        item = f"{MOD}:{material}_pickaxe"
        hold_text = with_data(game, item, "Damage:778", "damage=778")

        def held():
            return material in game.player("data get entity {} SelectedItem")
        mine(game, "minecraft:stone", hold_text)
        good = held()
        game.put(0, -59, 3, "minecraft:stone")
        time.sleep(.5)
        game.hold_mouse(1, lambda: game.block(0, -59, 3, "minecraft:air"), 20)
        game.check_until(f"{material} lasts half as long as diamond", lambda: good and not held(), 3, lambda: (good, held()))


def spears(game):
    """The spears do what every spear does. The base game has them since 26.1."""
    c, player = game.command, game.player
    # With this much health it can take every hit.
    target = "@e[tag=target,limit=1]"
    c('summon minecraft:pig 0.5 -60 12.5 {NoAI:1b,Silent:1b,Tags:["target"],attributes:[{id:"minecraft:max_health",base:1000}],Health:1000f}')

    def target_health():
        return number(c(f"data get entity {target} Health"), r"data: ([\d.]+)f")

    def charge(item):
        """Runs at the pig with the spear held out. Returns whether it got hurt."""
        # An item that doesn't exist would leave the last spear in the player's hand.
        hold(game, "minecraft:air")
        hold(game, item)

        def run():
            before = target_health()
            player("tp {} 0.5 -60 0.5 0 15")
            time.sleep(.6)
            # A spear only hurts at a run.
            return game.hold_mouse(3, lambda: game.key("Control_L", lambda: game.key("w", lambda: target_health() < before, 4), 1), 1)
        return game.until(run, 40)
    game.check("a diamond spear hurts whatever its owner runs into", charge("minecraft:diamond_spear"), target_health())
    for material in SETS:
        item = f"{MOD}:{material}_spear"
        game.check(f"a {material} spear does so too", charge(item), target_health())
        game.photo(f"{material}-spear")
        game.check(f"a {material} spear lasts half as long as diamond", "passed" in player(
            f"execute if items entity {{}} weapon.mainhand {item}[max_damage=780]"))
        hold(game, "minecraft:air")
        hold(game, item)
        answer = player("enchant {} minecraft:lunge 1")
        game.check(f"a {material} spear takes Lunge", "Applied" in answer, answer)
    c(f"kill {target}")


def falling(game):
    def fall():
        """How much health a fall of 15 blocks costs. In armor that doesn't matter, it's 12."""
        game.player("effect give {} minecraft:instant_health 1 5 true")
        time.sleep(1)
        before = health(game)
        game.player("tp {} 8.5 -45 8.5")
        game.until(lambda: height(game) < -59.9, 15)
        time.sleep(1)
        return before - health(game)
    wear(game, "minecraft:diamond")
    normal = fall()
    wear(game, f"{MOD}:hornsilver")
    soft = fall()
    game.check("hornsilver takes away 60% of a fall", normal >= 11 and 4 <= soft <= 5.5, (normal, soft))


def climbing(game):
    game.command("fill -2 -60 -5 2 -48 -5 minecraft:stone")

    def climb(material):
        wear(game, material)
        game.player("tp {} 0.5 -60 -3.5 180 0")
        time.sleep(1)
        # It takes a jump to get off the ground.
        return game.key("w", lambda: game.key("space", seconds=.2) and height(game) > -55, 8)
    game.check("nobody climbs walls in fathomite", not climb(f"{MOD}:fathomite"))
    game.check("a full set of hornsilver climbs walls", climb(f"{MOD}:hornsilver"), height(game))
    game.command("fill -2 -60 -5 2 -48 -5 minecraft:air")


def diving(game):
    c, player = game.command, game.player
    c("fill 11 -61 -4 19 -48 4 minecraft:glass")
    c("fill 12 -60 -3 18 -48 3 minecraft:water")

    def air():
        return number(player("data get entity {} Air"), r"data: (-?\d+)s")

    def dive(material):
        """How much air four seconds under water cost."""
        wear(game, material)
        player("tp {} 8.5 -60 8.5 0 0")
        game.until(lambda: air() >= 300, 15)
        player("tp {} 15.5 -60 0.5 0 0")
        game.until(lambda: air() < 299, 10)
        before, began = air(), time.time()
        time.sleep(4)
        return (before - air()) / (time.time() - began)
    normal = dive(None)
    game.check_until("the air runs out", lambda: air() < 120, 20, air)
    hold(game, f"{MOD}:air_bladder")
    time.sleep(.5)
    before = air()
    game.click()
    game.check_until("an air bladder gives air", lambda: air() > before + 100, 5, lambda: (before, air()))
    game.check("an air bladder gets used up", re.search(r"[Dd]amage\"?: ?1", player("data get entity {} SelectedItem")),
               player("data get entity {} SelectedItem"))
    saving = dive(f"{MOD}:fathomite")
    game.check("a breath lasts about five times as long in fathomite", saving < normal * .4, (normal, saving))
    effects = player("data get entity {} active_effects" if game.minecraft >= (1, 20, 2) else "data get entity {} ActiveEffects")
    game.check("a full set of fathomite swims and sees well", re.search(r"dolphins_grace|Id: 30\b", effects)
               and re.search(r"night_vision|Id: 16\b", effects), effects)
    player("tp {} 8.5 -60 8.5 0 0")
    game.check_until("that stops out of the water", lambda: not re.search(r"dolphins_grace|Id: 30\b", player("data get entity {}")), 15)
    wear(game, None)


# ------------------------------------------------------------------------- other ways to play

def singleplayer(start):
    """The atlas is saved, and works in a world without a server."""
    with start(world="normal", seed=SEED, view=6) as game:
        spots, _ = places(game)
        find_bank(game)
        x, y, z, mark = spots["runestone"][0]
        game.player("gamemode creative {}")
        go(game, x + .5, y + 1, z + 4.5, "180 0")
        game.check_until("the runestone is marked", lambda: atlas(game)["marks"].get(mark) == 2, 15)
        hold(game, f"{MOD}:antique_map")
        time.sleep(2)
        game.stop()
        before = world.atlas(game.world, game.minecraft, player_id(PLAYER))
        saves = game.game_folder / "saves"
        world.copy(game.world, saves / "test")
        game.server = None
        game.start_game("--join-world", "test")
        if not game.until(lambda: re.search(r"joined the game|logged in with entity id", game.game_text()), 180):
            # Minecraft's warning about experimental worlds would be on this photo.
            game.photo("world")
            game.check("the world opens without a question", False)
            return
        time.sleep(15)
        open_atlas(game)
        game.check_logs()
        game.stop()
        after = world.atlas(saves / "test", game.minecraft, player_id(PLAYER))
        game.check("the atlas is still the same", before["marks"].items() <= after["marks"].items() and after["seen"] >= before["seen"]
                   and after["bank"] == before["bank"], (before, after))


def sodium(start):
    """The fog bank and the atlas with Sodium, which draws the world in its own way."""
    with start(world="normal", seed=SEED, view=8, sodium=True) as game:
        game.check("Sodium is running", "Loaded configuration file for Sodium" in game.game_text())
        x, z = find_bank(game)
        game.player("gamemode spectator {}")
        game.player(f"tp {{}} {x} 80 {z} 180 20")
        time.sleep(6)
        fog_closes_in(game, x, z)
        game.player("gamemode creative {}")
        go(game, 0.5, 70, 100.5, "180 0")
        time.sleep(8)
        game.photo("bank")
        open_atlas(game)
        go(game, 0.5, -20, 0.5, "0 20")
        time.sleep(3)
        deep = pixels(game, "deep", .1, .1, .6, .5).mean()
        game.check("the deep sea is dark", deep < 60, deep)
        game.check_logs()


# ------------------------------------------------------------------------ old worlds

# What the logs say about any world that moves to a newer version. The first two are about the Skerries and how NeoForge 1.20.1
# calls the mod's data, and change nothing. The others are names that Minecraft and Forge had themselves, and have no more.
MOVING = ("Not recognizing key fjords_and_fathoms:skerries|Missing data pack mod:fjords_and_fathoms|[Uu]nidentified mapping"
          r"|Failed to decode value '\[.*\"forge:(step_height|entity_gravity)")
WORN = 50


def settle(game):
    """Plays a little of everything that a world has to keep, next to a runestone. Returns what there is to keep."""
    bank = find_bank(game)
    x, y, z, mark = places(game)[0]["runestone"][0]
    game.player("gamemode spectator {}")
    go(game, x + .5, y + 2, z + 6.5, "180 15")
    game.check_until("the runestone is on the map", lambda: atlas(game)["marks"].get(mark) == 2, 20, lambda: atlas(game)["marks"])
    read_runes(game, x, y, z)
    game.player("gamemode creative {}")
    top = find_rune(game, x, y, z)
    items, chests = game.items(), []
    for start in range(0, len(items), 27):
        chest = f"{x + 2 + len(chests) * 2} {top + 3} {z}"
        game.command(f"execute in {SKERRIES} run setblock {chest} minecraft:chest")
        for slot, item in enumerate(items[start:start + 27]):
            game.command(f"execute in {SKERRIES} run item replace block {chest} container.{slot} with {MOD}:{item}")
        chests.append(chest)
    for slot, (set_name, piece) in zip(ARMOR, zip(SETS * 2, ARMOR.values())):
        worn = with_data(game, f"{MOD}:{set_name}_{piece}", f"Damage:{WORN}", f"damage={WORN}")
        game.player(f"item replace entity {{}} armor.{slot} with {worn}")
    time.sleep(1)
    found = {"bank": bank, "atlas": atlas(game), "stone": (x, top, z), "items": items, "chests": chests}
    game.check("everything is ready to be saved", kept(game, found) == [], kept(game, found))
    return found


def kept(game, old):
    """What is gone of what `settle` left, except for the atlas."""
    lost = []
    if "passed" not in game.command("execute in {} if block {} {} {} {}:runestone".format(SKERRIES, *old["stone"], MOD)):
        lost.append("runestone")
    there = "".join(game.command(f"execute in {SKERRIES} run data get block {chest} Items") for chest in old["chests"])
    lost += [item for item in old["items"] if f'"{MOD}:{item}"' not in there]
    for number, (slot, set_name, piece) in enumerate(zip(ARMOR, SETS * 2, ARMOR.values())):
        # 1.21.5 moved what someone wears to a place of its own.
        where = f"equipment.{slot}" if game.new else f"Inventory[{{Slot:{103 - number}b}}]"
        worn = game.player(f"data get entity {{}} {where}")
        if f'"{MOD}:{set_name}_{piece}"' not in worn or not re.search(rf'[Dd]amage"?: ?{WORN}\b', worn):
            lost.append(f"worn {piece}: {worn}")
    return lost


def has_all(now, *before):
    """Whether an atlas has everything that others had, and lets no explored mark go back to unexplored."""
    return all(now["marks"].get(mark, 0) >= state for old in before for mark, state in old["marks"].items()) and all(
        now["regions"].get(region, 0) & bits == bits for old in before for region, bits in old["regions"].items())


def still_there(game, old, *atlases, bank=None):
    """Everything from `settle` is still in the world, and the map still shows each of the atlases."""
    bank = bank or old["bank"]
    if not has_all(atlas(game), *atlases):
        # It gets saved again when the player sees something new, or right away if the mod had to move it.
        game.until(lambda: has_all(atlas(game), *atlases), 20)
    now = atlas(game)
    game.check("the atlas is still complete", has_all(now, *atlases), (now["marks"], [a["marks"] for a in atlases], now["seen"]))
    game.check("the map still points to the same fog bank", now["bank"] == bank, (now["bank"], bank))
    game.check_until("the runestone, the chests and the worn gear are still there", lambda: kept(game, old) == [], 30, lambda: kept(game, old))
    x, top, z = old["stone"]
    go(game, x + .5, top + 6, z + 10.5, "180 -60")
    open_atlas(game)


def new_items(old):
    """Forge saves a number for every item with the world. One that the last release didn't have gets a new number, and says so.
    Those that are in the world already have to keep theirs."""
    return rf"did not get ID it asked for\. Name: {MOD}:(?!({'|'.join(old['items'])}) )"


def check_moved(game, old):
    """The logs of a world from an older version."""
    game.check_logs(f"{MOVING}|{new_items(old)}")
    # Forge lists what it doesn't know any more, one name in each line.
    unknown = [line for line in game.lines if re.match(rf"\s+{MOD}:\w+: \d+", line)]
    game.check("the new version knows everything from the mod", not unknown, unknown)


def save_as(game, name):
    """Stops the server and keeps a copy of its world. Returns the folder."""
    # Minecraft 1.21.1 can hang while it stops, with or without the mod, if someone has just left places that were still being
    # made. Everything is saved before that.
    game.command("save-all flush")
    game.stop()
    folder = prepare.WORK / "worlds" / game.report.target.name / name
    folder.parent.mkdir(parents=True, exist_ok=True)
    world.copy(game.world, folder)
    return folder


NORMAL = dict(world="normal", seed=SEED, view=6)


def old_world(start):
    """A world that was played with the last release, in the same version of Minecraft."""
    with start(last=True, **NORMAL) as game:
        old = settle(game)
        saved = save_as(game, "last")
    with start(old_world=saved, **NORMAL) as game:
        still_there(game, old, old["atlas"])
        game.check_logs(new_items(old))


def journey(target):
    """The oldest version, the one in the middle and the newest that a loader has."""
    by_loader = [t for t in prepare.targets() if t.loader == target.loader]
    return [by_loader[0], next(t for t in by_loader if t.minecraft == "1.21.1"), by_loader[-1]]


def moved_world(start):
    """A world from 1.20.1 that moves to newer versions of Minecraft: step by step, at once, and one that moved before."""
    oldest, middle, newest = journey(start.target)
    friend = player_id("Friend")
    with start(last=True, on=oldest, **NORMAL) as game:
        old = settle(game)
        saved = save_as(game, "oldest")
    # Someone who sailed along, and hasn't been back since the world moved.
    world.lend(saved, game.minecraft, player_id(PLAYER), friend)

    with start(old_world=saved, on=middle, **NORMAL) as game:
        still_there(game, old, old["atlas"])
        check_moved(game, old)
        between = save_as(game, "middle")
    for name, folder in (("step by step", between), ("at once", saved)):
        with start(old_world=folder, on=newest, **NORMAL) as game:
            game.report.log(f"       moved {name}")
            still_there(game, old, old["atlas"])
            theirs = world.atlas(game.world, game.minecraft, friend)
            game.check(f"someone who isn't there keeps their atlas too, moved {name}", has_all(theirs, old["atlas"]) and theirs["bank"] == old["bank"],
                       (theirs["bank"], theirs["marks"]))
            check_moved(game, old)

    # 0.1.0 forgot the atlas when it moved. What was found since then has to stay as well.
    with start(last=True, old_world=saved, on=newest, **NORMAL) as game:
        x, y, z, mark = places(game)[0]["wreck"][0]
        game.player("gamemode spectator {}")
        go(game, x + .5, y + 2, z + 6.5, "180 15")
        game.check_until("the wreck is marked after the move", lambda: atlas(game)["marks"].get(mark) == 2, 20, lambda: atlas(game)["marks"])
        game.player("gamemode creative {}")
        # A sea far away from the first bank.
        for far in (9000, -9000, 12000, -12000):
            game.player(f"execute in minecraft:overworld run tp {{}} {far} 200 {far} 0 -60")
            hold(game, f"{MOD}:antique_map")
            time.sleep(1)
            game.click()
            if game.until(lambda: atlas(game)["bank"], 10):
                break
        since = atlas(game)
        game.check("the map found another fog bank after the move", since["bank"] and since["bank"] != old["bank"], (since["bank"], old["bank"]))
        both = save_as(game, "moved")
    with start(old_world=both, on=newest, **NORMAL) as game:
        go(game, *old["stone"])
        still_there(game, old, old["atlas"], since, bank=since["bank"])
        check_moved(game, old)


# Which tests run where. The others would only repeat what a test above already shows.
EVERYWHERE = (voyage, gear)
OLD_WORLDS = (old_world, moved_world)
ALL = (*EVERYWHERE, crew, singleplayer, sodium, *OLD_WORLDS)


def tests_for(target, oldest, newest):
    tests = list(EVERYWHERE)
    if target.loader == "fabric":
        tests.append(singleplayer)
        if target.minecraft in (oldest, newest):
            tests.append(crew)
    if prepare.has_sodium(target):
        tests.append(sodium)
    if target.last_jar:
        tests.append(old_world)
    if target.minecraft == newest:
        tests.append(moved_world)
    return tests
