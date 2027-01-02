"""Reads what the mod saved in a world: everyone's atlas."""
import gzip
import shutil
import struct
from pathlib import Path


def nbt(data):
    """Reads Minecraft's own file format into dicts, lists and numbers."""
    at = 0

    def take(kind, size, amount=1):
        nonlocal at
        values = struct.unpack_from(f">{amount}{kind}", data, at)
        at += size * amount
        return values

    def text():
        nonlocal at
        size = take("H", 2)[0]
        at += size
        return data[at - size:at].decode("utf-8", "replace")

    def value(tag):
        nonlocal at
        if tag in (1, 2, 3, 4, 5, 6):
            return take(*(("b", 1), ("h", 2), ("i", 4), ("q", 8), ("f", 4), ("d", 8))[tag - 1])[0]
        if tag == 7:
            size = take("i", 4)[0]
            at += size
            return data[at - size:at]
        if tag == 8:
            return text()
        if tag == 9:
            tag = take("b", 1)[0]
            return [value(tag) for _ in range(take("i", 4)[0])]
        if tag == 10:
            found = {}
            while tag := take("b", 1)[0]:
                name = text()
                found[name] = value(tag)
            return found
        if tag == 11:
            return take("i", 4, take("i", 4)[0])
        if tag == 12:
            return take("Q", 8, take("i", 4)[0])
        raise ValueError(f"unknown tag {tag}")
    tag = take("b", 1)[0]
    text()
    return value(tag)


def logbook(world, minecraft):
    """Where a Minecraft version, like (1, 21, 1), keeps the atlas. 26.1 has a new place for it."""
    return Path(world) / ("dimensions/minecraft/overworld/data/fjords_and_fathoms/logbook.dat" if minecraft >= (26,)
                          else "data/fjords_and_fathoms_logbook.dat")


def atlas(world, minecraft, player=None):
    """The fog bank and the marks in a world, of one player by their UUID or of everyone together:
    {"bank": (x, z), "marks": {id: state}, "regions": {id: bits}, "seen": chunks}."""
    found = {"bank": None, "marks": {}, "regions": {}, "seen": 0}
    try:
        values = nbt(gzip.decompress(logbook(world, minecraft).read_bytes()))["data"]
    except (OSError, EOFError, struct.error):
        return found  # There is none yet, or it's being written right now.
    for key, value in values.items():
        owner, *what = key.split("/")
        if player and owner != player:
            continue
        if what == ["bank"]:
            x, z, _ = value.split(",")
            found["bank"] = int(x), int(z)
        elif what[0] == "mark":
            found["marks"][what[1]] = int(value)
        elif what[0] == "seen":
            found["regions"][what[1]] = int(value, 16)
            found["seen"] += int(value, 16).bit_count()
    return found


def lend(world, minecraft, player, friend):
    """Gives a friend the same atlas as a player, as if both had sailed together."""
    file = logbook(world, minecraft)
    saved = nbt(gzip.decompress(file.read_bytes()))
    for key, value in list(saved["data"].items()):
        if key.startswith(player):
            saved["data"][key.replace(player, friend)] = value

    def text(value):
        return struct.pack(">H", len(value)) + value.encode()
    # Everything in it is plain text.
    entries = b"".join(b"\x08" + text(key) + text(value) for key, value in saved["data"].items())
    file.write_bytes(gzip.compress(b"\x0a" + text("") + b"\x0a" + text("data") + entries + b"\0"
                                   + b"\x03" + text("DataVersion") + struct.pack(">i", saved["DataVersion"]) + b"\0"))


def copy(world, folder):
    shutil.rmtree(folder, ignore_errors=True)
    shutil.copytree(world, folder, ignore=shutil.ignore_patterns("session.lock"))
