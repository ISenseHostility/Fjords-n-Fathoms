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


def atlas(world):
    """The fog bank and the marks of the one player in a world: {"bank": (x, z), "marks": {id: state}, "seen": chunks}."""
    found = {"bank": None, "marks": {}, "seen": 0}
    for file in Path(world).glob("**/data/**/*.dat"):
        if "logbook" not in file.name:
            continue
        try:
            values = nbt(gzip.decompress(file.read_bytes()))["data"]
        except (OSError, EOFError, struct.error):
            continue  # It's being written right now.
        for key, value in values.items():
            what = key.split("/")[1:]
            if what == ["bank"]:
                x, z, _ = value.split(",")
                found["bank"] = int(x), int(z)
            elif what[0] == "mark":
                found["marks"][what[1]] = int(value)
            elif what[0] == "seen":
                found["seen"] += int(value, 16).bit_count()
    return found


def copy(world, folder):
    shutil.rmtree(folder, ignore_errors=True)
    shutil.copytree(world, folder, ignore=shutil.ignore_patterns("session.lock"))
