#!/usr/bin/env python3
"""Writes the mod's biomes, dimension, models, recipes, loot tables, advancements and tags into src/.

The same content is needed in several formats because Minecraft changed its data files between
versions. Edit this file and run it again instead of editing the generated files by hand:

    python3 tools/generate_data.py
"""
import json
import shutil
from pathlib import Path

SRC = Path(__file__).resolve().parent.parent / "src"
MOD = "fjords_and_fathoms"
BRICKS = ("fjordstone", "fathomstone")
SETS = {"hornsilver": "hornsilver_ingot", "fathomite": "fathomite"}
TOOLS = {"sword": ["#", "#", "/"], "pickaxe": ["###", " / ", " / "], "axe": ["##", "#/", " /"],
         "shovel": ["#", "/", "/"], "hoe": ["##", " /", " /"]}
# The base game has spears since 26.1.
SPEAR = ["  #", " / ", "/  "]
ARMOR = {"helmet": ["###", "# #"], "chestplate": ["# #", "###", "###"], "leggings": ["###", "# #", "# #"], "boots": ["# #", "# #"]}
GEAR = [f"{kit}_{piece}" for kit in SETS for piece in (*TOOLS, *ARMOR)]
CUBES = ("fjordstone", "fjordstone_bricks", "fathomstone", "fathomstone_bricks", "hornsilver_ore", "hornsilver_block",
         "fathomite_ore", "fathomite_block")
FLAT_ITEMS = ("antique_map", "air_bladder", "raw_hornsilver", "hornsilver_ingot", "fathomite")


def mod(name):
    return f"{MOD}:{name}"


def mc(name):
    return f"minecraft:{name}"


def write(layer, path, data):
    file = SRC / layer / "resources" / path
    file.parent.mkdir(parents=True, exist_ok=True)
    file.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n")


# --------------------------------------------------------------------------------- models

def block_model(name, parent, **textures):
    write("shared", f"assets/{MOD}/models/block/{name}.json",
          {"parent": parent, "textures": {k: mod(f"block/{v}") for k, v in textures.items()}})


def blockstate(name, variants=None, multipart=None):
    write("shared", f"assets/{MOD}/blockstates/{name}.json",
          {"multipart": multipart} if multipart else {"variants": variants})


def variant(model, **options):
    return {"model": mod(f"block/{model}"), **options}


def item_definition(model):
    return {"model": {"type": "minecraft:model", "model": mod(model)}}


def models():
    for name in CUBES:
        block_model(name, "minecraft:block/cube_all", all=name)
    for name in CUBES:
        if name in BRICKS:
            # Turned at random, like vanilla stone, so that cliffs do not show a grid.
            blockstate(name, {"": [variant(name, **({"y": y} if y else {})) for y in (0, 90, 180, 270)]})
        else:
            blockstate(name, {"": variant(name)})
    block_model("runestone", "minecraft:block/cube_column", side="runestone", end="fjordstone")
    blockstate("runestone", {"": variant("runestone")})
    # Forge and NeoForge read render_type before 26.1. Fabric sets it in code, and 26.1 works it out by itself.
    for name, parent, texture in (("heather", "cross", "cross"), ("lanternweed", "template_seagrass", "texture")):
        write("shared", f"assets/{MOD}/models/block/{name}.json",
              {"parent": f"minecraft:block/{parent}", "render_type": "minecraft:cutout", "textures": {texture: mod(f"block/{name}")}})
        blockstate(name, {"": variant(name)})

    shown_as = {}
    for stone in BRICKS:
        base = f"{stone}_brick"
        sides = dict(bottom=f"{base}s", top=f"{base}s", side=f"{base}s")
        for suffix, parent in (("stairs", "stairs"), ("stairs_inner", "inner_stairs"), ("stairs_outer", "outer_stairs"),
                               ("slab", "slab"), ("slab_top", "slab_top")):
            block_model(f"{base}_{suffix}", f"minecraft:block/{parent}", **sides)
        for suffix, parent in (("post", "template_wall_post"), ("side", "template_wall_side"),
                               ("side_tall", "template_wall_side_tall"), ("inventory", "wall_inventory")):
            block_model(f"{base}_wall_{suffix}", f"minecraft:block/{parent}", wall=f"{base}s")
        blockstate(f"{base}_stairs", stairs_variants(f"{base}_stairs"))
        blockstate(f"{base}_slab", {"type=bottom": variant(f"{base}_slab"), "type=double": variant(f"{base}s"),
                                    "type=top": variant(f"{base}_slab_top")})
        parts = [{"when": {"up": "true"}, "apply": variant(f"{base}_wall_post")}]
        for height, model in (("low", f"{base}_wall_side"), ("tall", f"{base}_wall_side_tall")):
            for y, side in enumerate(("north", "east", "south", "west")):
                parts.append({"when": {side: height}, "apply": variant(model, uvlock=True, **({"y": y * 90} if y else {}))})
        blockstate(f"{base}_wall", multipart=parts)
        shown_as[f"{base}_wall"] = f"{base}_wall_inventory"
        shown_as[f"{base}_stairs"] = f"{base}_stairs"
        shown_as[f"{base}_slab"] = f"{base}_slab"

    for name in (*CUBES, "runestone", *shown_as):
        model = f"block/{shown_as.get(name, name)}"
        write("mc/1.x", f"assets/{MOD}/models/item/{name}.json", {"parent": mod(model)})
        write("mc/26", f"assets/{MOD}/items/{name}.json", item_definition(model))
    for name in ("heather", "lanternweed"):
        write("shared", f"assets/{MOD}/models/item/{name}.json",
              {"parent": "minecraft:item/generated", "textures": {"layer0": mod(f"block/{name}")}})
        write("mc/26", f"assets/{MOD}/items/{name}.json", item_definition(f"item/{name}"))
    for name in (*FLAT_ITEMS, *GEAR):
        handheld = name.rsplit("_", 1)[-1] in TOOLS
        write("shared", f"assets/{MOD}/models/item/{name}.json",
              {"parent": f"minecraft:item/{'handheld' if handheld else 'generated'}", "textures": {"layer0": mod(f"item/{name}")}})
        write("mc/26", f"assets/{MOD}/items/{name}.json", item_definition(f"item/{name}"))
    for kit in SETS:
        flat, held = f"{kit}_spear", f"{kit}_spear_in_hand"
        for name, parent in ((flat, "generated"), (held, "spear_in_hand")):
            write("mc/26", f"assets/{MOD}/models/item/{name}.json",
                  {"parent": f"minecraft:item/{parent}", "textures": {"layer0": mod(f"item/{name}")}})
        # Long in someone's hand, and short everywhere else, like the spears of the base game.
        write("mc/26", f"assets/{MOD}/items/{flat}.json", {"model": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": ["gui", "ground", "fixed", "on_shelf"], **item_definition(f"item/{flat}")}],
            "fallback": item_definition(f"item/{held}")["model"],
        }, "swap_animation_scale": 1.95})
        layer = [{"texture": mod(kit)}]
        write("mc/26", f"assets/{MOD}/equipment/{kit}.json",
              {"layers": {"humanoid": layer, "humanoid_leggings": layer, "humanoid_baby": layer}})


def stairs_variants(name):
    """Same rotations as every vanilla stair."""
    variants = {}
    for facing, base in {"east": 0, "south": 90, "west": 180, "north": 270}.items():
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                y = base
                if half == "bottom" and shape.endswith("left"):
                    y -= 90
                if half == "top" and shape.endswith("right"):
                    y += 90
                y %= 360
                options = {**({"x": 180} if half == "top" else {}), **({"y": y} if y else {})}
                if options:
                    options["uvlock"] = True
                model = name + {"s": "", "i": "_inner", "o": "_outer"}[shape[0]]
                variants[f"facing={facing},half={half},shape={shape}"] = variant(model, **options)
    return variants


# ----------------------------------------------------------------- recipes and advancements

class Format:
    """How one range of Minecraft versions writes its data files."""

    def __init__(self, layer, plural=False, plain_ingredients=False, new_loot=False):
        self.layer = layer
        self.plural = plural
        self.plain_ingredients = plain_ingredients
        self.new_loot = new_loot

    def folder(self, name):
        return f"data/{MOD}/{name}{'s' if self.plural else ''}"

    # recipes
    def ingredient(self, item):
        if self.plain_ingredients:
            return item
        return {"tag": item[1:]} if item.startswith("#") else {"item": item}

    def result(self, item, count):
        return {"item" if self.plural else "id": item, "count": count}

    def items(self, item):
        """An item in an advancement condition."""
        if self.plural and item.startswith("#"):
            return {"tag": item[1:]}
        return {"items": [item] if self.plural else item}

    def recipe(self, name, tab, unlocked_by, data):
        write(self.layer, f"{self.folder('recipe')}/{name}.json", data)
        # 26.3 renamed the field that names the recipe.
        recipe_key = "recipes" if self.new_loot else "recipe"
        write(self.layer, f"{self.folder('advancement')}/recipes/{tab}/{name}.json", {
            "parent": "minecraft:recipes/root",
            "criteria": {
                "has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {recipe_key: mod(name)}},
                "has_ingredient": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [self.items(unlocked_by)]}},
            },
            "requirements": [["has_the_recipe", "has_ingredient"]],
            "rewards": {"recipes": [mod(name)]},
        })

    def shaped(self, name, tab, unlocked_by, category, pattern, key, result, count=1):
        self.recipe(name, tab, unlocked_by, {
            "type": "minecraft:crafting_shaped", "category": category, "pattern": pattern,
            "key": {k: self.ingredient(v) for k, v in key.items()}, "result": self.result(result, count),
        })

    def shapeless(self, name, tab, unlocked_by, category, ingredients, result, count=1):
        self.recipe(name, tab, unlocked_by, {
            "type": "minecraft:crafting_shapeless", "category": category,
            "ingredients": [self.ingredient(i) for i in ingredients], "result": self.result(result, count),
        })

    def stonecutting(self, ingredient, result, count=1):
        name = f"{result.split(':')[1]}_from_{ingredient.split(':')[1]}_stonecutting"
        data = {"type": "minecraft:stonecutting", "ingredient": self.ingredient(ingredient)}
        data.update({"result": result, "count": count} if self.plural else {"result": self.result(result, count)})
        self.recipe(name, "building_blocks", ingredient, data)

    def cooking(self, kind, ingredient, result, experience, time):
        name = f"{result.split(':')[1]}_from_{kind}_{ingredient.split(':')[1]}"
        self.recipe(name, "misc", ingredient, {
            "type": f"minecraft:{kind}", "category": "misc", "ingredient": self.ingredient(ingredient),
            "result": result if self.plural else {"id": result}, "experience": experience, "cookingtime": time,
        })

    # loot tables
    def when(self, condition):
        return {"condition": condition} if self.new_loot else {"conditions": [condition]}

    def survives_explosion(self):
        return self.when({"type" if self.new_loot else "condition": "minecraft:survives_explosion"})

    def chance(self, chance):
        return self.when({"type" if self.new_loot else "condition": "minecraft:random_chance", "chance": chance})

    def double_slab(self, block):
        if self.new_loot:
            return self.when({"type": "minecraft:match_block", "blocks": block, "state": {"type": "double"}})
        return self.when({"condition": "minecraft:block_state_property", "block": block, "properties": {"type": "double"}})

    def silk_touch(self):
        if self.new_loot:
            return self.when("minecraft:tool/can_silk_touch")
        if self.plural:
            predicate = {"enchantments": [{"enchantment": "minecraft:silk_touch", "levels": {"min": 1}}]}
        else:
            predicate = {"predicates": {"minecraft:enchantments": [
                {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}
        return self.when({"condition": "minecraft:match_tool", "predicate": predicate})

    def modify(self, *functions):
        if self.new_loot:
            changed = [{("type" if k == "function" else k): v for k, v in f.items()} for f in functions]
            return {"modifier": changed[0] if len(changed) == 1 else changed}
        return {"functions": list(functions)}

    def loot(self, path, pools, kind="block"):
        write(self.layer, f"{self.folder('loot_table')}/{path}.json",
              {"type": f"minecraft:{kind}", "pools": pools, "random_sequence": mod(path)})

    def drops(self, block, *entries):
        """What a block drops."""
        self.loot(f"blocks/{block}", [{"rolls": 1, "entries": list(entries)}])

    @staticmethod
    def item(name, *parts, **options):
        entry = {"type": "minecraft:item", "name": name, **options}
        for part in parts:
            entry.update(part)
        return entry

    @staticmethod
    def first_of(*children):
        return {"type": "minecraft:alternatives", "children": list(children)}


def recipes(f):
    f.shaped("antique_map", "tools", mc("compass"), "equipment", ["LPL", "PCP", "LIL"],
             {"L": mc("leather"), "P": mc("paper"), "C": mc("compass"), "I": mc("ink_sac")}, mod("antique_map"))
    f.shaped("air_bladder", "tools", mod("antique_map"), "equipment", [" S ", "LBL", " L "],
             {"S": mc("string"), "L": mc("leather"), "B": mc("glass_bottle")}, mod("air_bladder"))

    for ingredient in ("raw_hornsilver", "hornsilver_ore"):
        f.cooking("smelting", mod(ingredient), mod("hornsilver_ingot"), 1.0, 200)
        f.cooking("blasting", mod(ingredient), mod("hornsilver_ingot"), 1.0, 100)
    for kind, time in (("smelting", 200), ("blasting", 100)):
        f.cooking(kind, mod("fathomite_ore"), mod("fathomite"), 1.0, time)
    for kit, item in SETS.items():
        material, block, tag = mod(item), mod(f"{kit}_block"), f"#{MOD}:{kit}_materials"
        f.shaped(f"{kit}_block", "building_blocks", material, "building", ["###"] * 3, {"#": material}, block)
        f.shapeless(f"{item}_from_{kit}_block", "misc", block, "misc", [block], material, 9)
        for tool, pattern in TOOLS.items():
            f.shaped(f"{kit}_{tool}", "combat" if tool == "sword" else "tools", material, "equipment", pattern,
                     {"#": tag, "/": mc("stick")}, mod(f"{kit}_{tool}"))
        if f.plain_ingredients:
            f.shaped(f"{kit}_spear", "combat", material, "equipment", SPEAR, {"#": tag, "/": mc("stick")}, mod(f"{kit}_spear"))
        for piece, pattern in ARMOR.items():
            f.shaped(f"{kit}_{piece}", "combat", material, "equipment", pattern, {"#": tag}, mod(f"{kit}_{piece}"))

    for stone in BRICKS:
        raw, bricks = mod(stone), mod(f"{stone}_bricks")
        stairs, slab, wall = (mod(f"{stone}_brick_{shape}") for shape in ("stairs", "slab", "wall"))
        f.shaped(f"{stone}_bricks", "building_blocks", raw, "building", ["##", "##"], {"#": raw}, bricks, 4)
        f.shaped(f"{stone}_brick_stairs", "building_blocks", bricks, "building", ["#  ", "## ", "###"], {"#": bricks}, stairs, 4)
        f.shaped(f"{stone}_brick_slab", "building_blocks", bricks, "building", ["###"], {"#": bricks}, slab, 6)
        f.shaped(f"{stone}_brick_wall", "decorations", bricks, "building", ["###", "###"], {"#": bricks}, wall, 6)
        for source in (raw, bricks):
            f.stonecutting(source, stairs)
            f.stonecutting(source, slab, 2)
            f.stonecutting(source, wall)
        f.stonecutting(raw, bricks)


# (name, icon, parent, frame, how it is earned). None means that the mod grants it, a name means getting that item.
ADVANCEMENTS = (
    ("root", mod("antique_map"), None, "task", mod("antique_map")),
    ("crossing", mc("oak_boat"), "root", "goal", None),
    ("sighting", mc("spyglass"), "crossing", "task", None),
    ("smoke_signal", mc("campfire"), "sighting", "task", None),
    ("watchtower", mod("fjordstone_bricks"), "smoke_signal", "task", None),
    ("wreck", mc("spruce_boat"), "smoke_signal", "task", None),
    ("runes", mod("runestone"), "sighting", "task", None),
    ("horn", mod("hornsilver_ore"), "crossing", "goal", None),
    ("hornsilver", mod("hornsilver_ingot"), "horn", "task", mod("hornsilver_ingot")),
    ("maelstrom", mod("air_bladder"), "crossing", "task", None),
    ("sunken_hall", mc("prismarine_bricks"), "maelstrom", "goal", None),
    ("fathomite", mod("fathomite"), "maelstrom", "task", mod("fathomite")),
    ("diamond_way", mc("diamond"), "crossing", "goal", (mod("hornsilver_pickaxe"), mod("fathomite_pickaxe"))),
    ("both_worlds", mod("hornsilver_chestplate"), "diamond_way", "challenge", (mod("hornsilver_chestplate"), mod("fathomite_chestplate"))),
)


def advancements(f):
    old_background = not f.plain_ingredients
    for name, icon, parent, frame, earned in ADVANCEMENTS:
        display = {
            "icon": {"item" if f.plural else "id": icon},
            "title": {"translate": f"advancement.{MOD}.{name}"},
            "description": {"translate": f"advancement.{MOD}.{name}.description"},
            "frame": frame,
        }
        if parent is None:
            display["background"] = f"{MOD}:textures/gui/advancements/fjordstone.png" if old_background else mod("gui/advancements/fjordstone")
            display["announce_to_chat"] = False
        data = {} if parent is None else {"parent": mod(parent)}
        data["display"] = display
        wanted = (earned,) if isinstance(earned, str) else earned
        if wanted is None:
            data["criteria"] = {"done": {"trigger": "minecraft:impossible"}}
        else:
            names = ["done", "other"][:len(wanted)]
            data["criteria"] = {n: {"trigger": "minecraft:inventory_changed", "conditions": {"items": [f.items(item)]}}
                                for n, item in zip(names, wanted)}
            if name == "diamond_way":
                data["requirements"] = [names]
        write(f.layer, f"{f.folder('advancement')}/{name}.json", data)


# ------------------------------------------------------------------------------------ loot

def loot_tables(f):
    simple = [name for name in CUBES if not name.endswith("_ore")]
    simple += [f"{stone}_brick_{shape}" for stone in BRICKS for shape in ("stairs", "wall")] + ["heather", "lanternweed"]
    for name in simple:
        f.drops(name, f.item(mod(name), f.survives_explosion()))
    for stone in BRICKS:
        slab = f"{stone}_brick_slab"
        double = f.item(mod(slab), f.modify({"function": "minecraft:set_count", "count": 2}), f.double_slab(mod(slab)))
        f.drops(slab, f.first_of(double, f.item(mod(slab), f.survives_explosion())))
    for ore, gem in (("hornsilver_ore", "raw_hornsilver"), ("fathomite_ore", "fathomite")):
        fortune = {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"}
        f.drops(ore, f.first_of(f.item(mod(ore), f.silk_touch()),
                                f.item(mod(gem), f.modify(fortune, {"function": "minecraft:explosion_decay"}))))
    chests(f)


def chests(f):
    """There are no diamonds in any of these, because the way to diamonds is the point of the trip."""
    def entry(item, weight=1, low=1, high=1):
        extra = () if high == 1 else (f.modify({"function": "minecraft:set_count", "count": between(low, high)}),)
        return f.item(item if ":" in item else mc(item), *extra, weight=weight)

    def between(low, high):
        return {"type": "minecraft:uniform", "min": low, "max": high}

    def pool(low, high, *entries, **when):
        return {"rolls": between(low, high) if high > low else low, "entries": [entry(*e) for e in entries], **when}

    f.loot("chests/smoke_signal", [
        pool(2, 4, ("bread", 20, 1, 3), ("cooked_cod", 15, 1, 3), ("coal", 15, 2, 6), ("torch", 15, 3, 9), ("leather", 10, 1, 3),
             ("string", 10, 1, 4), ("paper", 10, 1, 4), ("iron_nugget", 10, 3, 9), ("lantern", 5)),
        pool(1, 1, (mod("air_bladder"),), **f.chance(0.3)),
    ], "chest")
    f.loot("chests/wreck", [
        pool(3, 5, ("iron_ingot", 25, 1, 4), ("gold_ingot", 12, 1, 3), ("emerald", 10, 1, 3), ("lead", 10, 1, 2), ("ink_sac", 10, 1, 3),
             ("experience_bottle", 6, 1, 3), ("spyglass", 5), ("compass", 5), ("saddle", 4)),
        pool(1, 1, (mod("raw_hornsilver"), 3, 1, 3), (mod("air_bladder"), 2)),
    ], "chest")
    f.loot("chests/watchtower", [
        pool(2, 4, ("arrow", 20, 4, 12), ("iron_ingot", 18, 1, 4), ("bread", 15, 2, 4), ("bow", 8), ("spyglass", 8), ("crossbow", 6),
             ("golden_apple", 5), ("experience_bottle", 6, 1, 3)),
        pool(1, 1, (mod("hornsilver_ingot"), 1, 1, 3)),
    ], "chest")
    f.loot("chests/sunken_hall", [
        pool(3, 5, ("gold_ingot", 18, 2, 5), ("prismarine_crystals", 15, 2, 6), ("prismarine_shard", 15, 2, 6), ("emerald", 12, 1, 4),
             ("experience_bottle", 12, 2, 5), ("golden_apple", 8), ("nautilus_shell", 6), ("sponge", 5), ("heart_of_the_sea", 1)),
        pool(1, 1, (mod("fathomite"), 1, 2, 4)),
    ], "chest")


# ------------------------------------------------------------------------------------ tags

def tag(layer, plural, kind, name, *values):
    namespace, path = name.split(":")
    write(layer, f"data/{namespace}/tags/{kind}{'s' if plural else ''}/{path}.json", {"values": list(values)})


def tags(layer, plural):
    def blocks(name, *values):
        tag(layer, plural, "block", name, *values)

    def items(name, *values):
        tag(layer, plural, "item", name, *values)

    shapes = {shape: [mod(f"{stone}_brick_{shape}") for stone in BRICKS] for shape in ("stairs", "slab", "wall")}
    blocks("minecraft:mineable/pickaxe", *map(mod, CUBES), *(b for shape in shapes.values() for b in shape))
    blocks("minecraft:needs_iron_tool", *(mod(n) for n in ("hornsilver_ore", "hornsilver_block", "fathomite_ore", "fathomite_block")))
    # The gate: an iron pickaxe no longer gets diamonds out of the ground. Pickaxes of both sets do.
    blocks("minecraft:needs_diamond_tool", mc("diamond_ore"), mc("deepslate_diamond_ore"))
    for shape, names in shapes.items():
        plural_shape = shape if shape == "stairs" else shape + "s"
        blocks(f"minecraft:{plural_shape}", *names)
        items(f"minecraft:{plural_shape}", *names)
    blocks("minecraft:stone_bricks", *(mod(f"{stone}_bricks") for stone in BRICKS))
    blocks("minecraft:goats_spawnable_on", mod("fjordstone"), mc("andesite"), mc("tuff"), mc("calcite"), mc("moss_block"))
    blocks("minecraft:beacon_base_blocks", mod("hornsilver_block"), mod("fathomite_block"))
    blocks("minecraft:small_flowers", mod("heather"))
    items("minecraft:small_flowers", mod("heather"))
    items("minecraft:beacon_payment_items", *map(mod, SETS.values()))
    items("minecraft:stone_crafting_materials", *map(mod, BRICKS))
    items("minecraft:stone_tool_materials", *map(mod, BRICKS))
    for kit, item in SETS.items():
        items(mod(f"{kit}_materials"), mod(item))
    for tool in TOOLS:
        items(f"minecraft:{tool}s", *(mod(f"{kit}_{tool}") for kit in SETS))
    if layer == "mc/26":
        items("minecraft:spears", *(mod(f"{kit}_spear") for kit in SETS))
    if not plural:
        for slot, piece in (("head", "helmet"), ("chest", "chestplate"), ("leg", "leggings"), ("foot", "boots")):
            items(f"minecraft:{slot}_armor", *(mod(f"{kit}_{piece}") for kit in SETS))
        items("c:ingots", mod("hornsilver_ingot"))
        items("c:gems", mod("fathomite"))
        items("c:raw_materials", mod("raw_hornsilver"))
        for kind in (blocks, items):
            kind("c:ores", mod("hornsilver_ore"), mod("fathomite_ore"))
    tag(layer, False, "worldgen/biome", mod("skerries"), *(mod(name) for name in BIOMES))


def solidity_tags(layer):
    """From 26.3 on, these tags decide what is solid. Stairs, slabs and walls are in them already."""
    tag(layer, False, "block", "minecraft:blocks_motion_no_leaves", *map(mod, (*CUBES, "runestone")))
    tag(layer, False, "block", "minecraft:washed_away_by_fluids", mod("heather"))


# -------------------------------------------------------------------------------- dimension

def spawn(mob, weight, low, high=None):
    return mob, weight, low, high or low


NIGHT = [spawn("zombie", 60, 1, 3), spawn("skeleton", 70, 1, 3), spawn("creeper", 60, 1, 2), spawn("spider", 60, 1, 2), spawn("enderman", 6, 1)]
OPEN_SEA = {
    "monster": [spawn("drowned", 10, 1, 2)],
    "water_creature": [spawn("squid", 4, 1, 3), spawn("dolphin", 3, 1, 3)],
    "underground_water_creature": [spawn("glow_squid", 10, 3, 6)],
    "water_ambient": [spawn("cod", 15, 3, 7), spawn("salmon", 12, 2, 5)],
}
# In the order of the kinds of ground in the terrain code, which is also the order in the dimension file.
BIOMES = {
    "abyss": dict(sky="#8fb4cc", fog="#b4c8d4", water="#1b4358", water_fog="#04121a", grass="#6fa04c", temperature=0.4, spawns={
        **OPEN_SEA, "monster": [spawn("drowned", 30, 1, 3), spawn("guardian", 3, 1)],
        "underground_water_creature": [spawn("glow_squid", 14, 4, 8)]}),
    "fathoms": dict(sky="#8fb4cc", fog="#b9cbd6", water="#235268", water_fog="#0a2430", grass="#6fa04c", temperature=0.4, spawns=OPEN_SEA),
    "shallows": dict(sky="#92b8d0", fog="#bccfd9", water="#2f7382", water_fog="#123c46", grass="#6fa04c", temperature=0.45, spawns={
        **OPEN_SEA, "water_ambient": [spawn("cod", 20, 3, 7), spawn("salmon", 15, 2, 5), spawn("pufferfish", 2, 1)]}),
    "meadow": dict(sky="#92b8d0", fog="#bccfd9", water="#2f7382", water_fog="#123c46", grass="#6fa04c", temperature=0.45, spawns={
        "creature": [spawn("sheep", 12, 3, 5), spawn("rabbit", 5, 2, 3), spawn("goat", 3, 1, 2)], "monster": NIGHT}),
    "heath": dict(sky="#8fb4cc", fog="#b9cbd6", water="#2f7382", water_fog="#123c46", grass="#8c9a52", temperature=0.35, spawns={
        "creature": [spawn("sheep", 8, 2, 4), spawn("goat", 8, 1, 3), spawn("fox", 4, 1, 2)], "monster": NIGHT}),
    "horns": dict(sky="#8ab0cb", fog="#c3d2dc", water="#2f7382", water_fog="#123c46", grass="#83955a", temperature=0.05, spawns={
        "creature": [spawn("goat", 12, 2, 4)], "monster": [spawn("stray", 80, 1, 3), spawn("skeleton", 20, 1, 2), spawn("spider", 40, 1, 2)]}),
}
CATEGORIES = ("monster", "creature", "ambient", "axolotls", "underground_water_creature", "water_creature", "water_ambient", "misc")


def number(color):
    return int(color[1:], 16)


def biomes(layer, form):
    """form is "old" up to 1.21.1, "attributes" for 26.1 and 26.2, and "new" from 26.3 on."""
    for name, look in BIOMES.items():
        data = {"has_precipitation": True, "temperature": look["temperature"], "downfall": 0.6}
        if form == "old":
            data["effects"] = {
                "sky_color": number(look["sky"]), "fog_color": number(look["fog"]), "water_color": number(look["water"]),
                "water_fog_color": number(look["water_fog"]), "grass_color": number(look["grass"]), "foliage_color": number(look["grass"]),
                "mood_sound": {"sound": "minecraft:ambient.cave", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0},
            }
            data["carvers"] = {}
        else:
            data["attributes"] = {
                "minecraft:visual/sky_color": look["sky"], "minecraft:visual/fog_color": look["fog"],
                "minecraft:visual/water_fog_color": look["water_fog"],
            }
            data["effects"] = {"water_color": look["water"], "grass_color": look["grass"], "foliage_color": look["grass"]}
            data["carvers"] = []
        data["features"] = []
        if form == "new":
            def count(low, high):
                return low if low == high else {"type": "minecraft:uniform", "min_inclusive": low, "max_inclusive": high}
            data["attributes"]["minecraft:gameplay/natural_mob_spawns"] = {"modifier": "overlay", "argument": {
                "spawn_costs": {},
                "spawns_by_category": {category: [{"type": mc(m), "weight": w, "count": count(low, high)} for m, w, low, high in mobs]
                                       for category, mobs in look["spawns"].items()}}}
        else:
            data["spawners"] = {category: [{"type": mc(m), "weight": w, "minCount": low, "maxCount": high}
                                           for m, w, low, high in look["spawns"].get(category, ())] for category in CATEGORIES}
            data["spawn_costs"] = {}
        write(layer, f"data/{MOD}/worldgen/biome/{name}.json", data)


def dimension_type(layer, version):
    data = {
        "ambient_light": 0.0, "coordinate_scale": 1.0, "has_ceiling": False, "has_skylight": True,
        "min_y": -192, "height": 512, "logical_height": 512, "infiniburn": "#minecraft:infiniburn_overworld",
        "monster_spawn_block_light_limit": 0,
    }
    light = {"min_inclusive": 0, "max_inclusive": 7}
    data["monster_spawn_light_level"] = {"type": "minecraft:uniform", **({"value": light} if version == "1.20" else light)}
    if version in ("1.20", "1.21"):
        data.update({"effects": "minecraft:overworld", "natural": True, "bed_works": True, "has_raids": False,
                     "piglin_safe": False, "respawn_anchor_works": False, "ultrawarm": False})
    else:
        music = {"min_delay": 12000, "max_delay": 24000}
        data.update({"has_ender_dragon_fight": False, "default_clock": "minecraft:overworld", "timelines": "#minecraft:in_overworld"})
        data["attributes"] = {
            "minecraft:audio/ambient_sounds": {"mood": {"block_search_extent": 8, "offset": 2.0, "sound": "minecraft:ambient.cave", "tick_delay": 6000}},
            "minecraft:audio/background_music": {"creative": {**music, "sound": "minecraft:music.creative"}, "default": {**music, "sound": "minecraft:music.game"},
                                                 "underwater": {**music, "sound": "minecraft:music.under_water"}},
            "minecraft:gameplay/bed_rule": {"can_set_spawn": "always", "can_sleep": "when_dark", "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
            "minecraft:gameplay/respawn_anchor_works": False,
            "minecraft:visual/ambient_light_color": "#0a0a0a", "minecraft:visual/cloud_color": "#ccffffff", "minecraft:visual/cloud_height": 192.33,
            "minecraft:visual/fog_color": "#b9cbd6", "minecraft:visual/sky_color": "#8fb4cc",
        }
    write(layer, f"data/{MOD}/dimension_type/skerries.json", data)


def dimension():
    write("shared", f"data/{MOD}/dimension/skerries.json", {
        "type": mod("skerries"),
        "generator": {"type": mod("skerries"), "biome_source": {"type": mod("skerries"), "biomes": [mod(name) for name in BIOMES]}},
    })


def main():
    for old in SRC.glob("**/resources/data"):
        shutil.rmtree(old)
    for old in SRC.glob(f"**/resources/assets/{MOD}"):
        for folder in ("models", "blockstates", "items", "equipment"):
            shutil.rmtree(old / folder, ignore_errors=True)
    models()
    for layer, options in {
        "mc/1.20.1": dict(plural=True),
        "mc/1.21.1": dict(),
        "mc/26.1-26.2": dict(plain_ingredients=True),
        "mc/26.3-26.4": dict(plain_ingredients=True, new_loot=True),
    }.items():
        f = Format(layer, **options)
        recipes(f)
        advancements(f)
        loot_tables(f)
    tags("mc/1.20.1", True)
    tags("mc/1.21.1", False)
    tags("mc/26", False)
    solidity_tags("mc/26.3-26.4")

    dimension()
    biomes("mc/1.x", "old")
    biomes("mc/26.1-26.2", "attributes")
    biomes("mc/26.3-26.4", "new")
    dimension_type("mc/1.20.1", "1.20")
    dimension_type("mc/1.21.1", "1.21")
    dimension_type("mc/26", "26")


if __name__ == "__main__":
    main()
