"""Gets everything the tests need: Java, the servers and the game itself.

Everything is kept in build/servertest, so only the first run downloads it.
"""
import glob
import json
import os
import re
import shutil
import subprocess
import sys
import time
import urllib.request
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
WORK = ROOT / "build/servertest"
# The source of the last release, and its jars in build/jars. The tests open worlds that were played with those.
LAST = ROOT / "build/last"
FABRIC_INSTALLER = "2.0.1"
# Jars that also run somewhere else than their folder in targets/ says: folder, loader, Minecraft, version of the loader.
ALSO_RUNS_ON = [("forge-1.20.1", "neoforge", "1.20.1", "47.1.106")]
# Sodium replaces how the game draws the land. There's none for Forge, and none for NeoForge on 1.20.1.
SODIUM = {"1.20.1": "0.5.13", "1.21.1": "0.8.15", "26.1.2": "0.9.4", "26.2": "0.9.4", "26.3": "0.9.4", "26.4.1": "0.9.4"}
# What Sodium calls a Minecraft version, if it's something else.
SODIUM_NAMES = {"26.4.1": "26.4"}
# Seconds to wait before each new attempt at a download.
PAUSES = (10, 60, 180)


class Problem(Exception):
    """Something that keeps the tests from starting."""


def properties(text):
    lines = (line.strip() for line in text.splitlines())
    return dict((part.strip() for part in line.split("=", 1)) for line in lines if "=" in line and line[0] != "#")


def numbers(version):
    """1.21.1 as (1, 21, 1), to compare versions with."""
    return tuple(int(n) for n in version.split("."))


MOD = properties((ROOT / "gradle.properties").read_text())
RELEASES = json.loads((ROOT / "releases.json").read_text())
LAST_VERSION = max((version for version, release in RELEASES.items() if release["status"] == "published"), key=numbers)


@dataclass
class Target:
    """A loader and Minecraft version to test on."""
    loader: str
    minecraft: str
    java: int
    version: str
    """Version of the loader."""
    jar: str
    """The loader in the name of the mod's jar."""
    fabric_api: str = ""

    @property
    def name(self):
        return f"{self.loader}-{self.minecraft}"

    @property
    def server(self):
        """Where its server is installed. Another version of the loader gets a new folder."""
        return WORK / "servers" / f"{self.name}-{self.version}"

    def jar_file(self, folder, version):
        return Path(folder) / f"{MOD['mod_id']}-{self.jar}-{version}+mc{self.minecraft}.jar"

    @property
    def last_jar(self):
        """The jar of the last release, or None if it had none for this loader and Minecraft version."""
        released = f"{self.jar}-{self.minecraft}" in RELEASES[LAST_VERSION]["files"]
        return self.jar_file(LAST / "build/jars", LAST_VERSION) if released else None


def targets():
    """Every folder in targets/, and what else its jar runs on. Newest Minecraft version last."""
    found = {}
    for path in (ROOT / "targets").glob("*/gradle.properties"):
        p = properties(path.read_text())
        loader = p["loader"]
        version = MOD["fabric_loader_version"] if loader == "fabric" else p[f"{loader}_version"]
        found[path.parent.name] = Target(loader, p["minecraft_version"], int(p["java_version"]), version, loader,
                                         p.get("fabric_api_version", ""))
    more = [Target(loader, minecraft, found[folder].java, version, found[folder].jar)
            for folder, loader, minecraft, version in ALSO_RUNS_ON]
    return sorted([*found.values(), *more], key=lambda t: (numbers(t.minecraft), t.loader))


# ----------------------------------------------------------------------------------- java

def java(major):
    """The folder of an installed JDK."""
    places = [os.environ.get("JAVA_HOME", "")]
    for pattern in ("/usr/lib/jvm/*", "/opt/jdks/*", "~/.gradle/jdks/*", "~/.sdkman/candidates/java/*"):
        places += sorted(glob.glob(os.path.expanduser(pattern)))
    for place in places:
        release = Path(place) / "release"
        if place and release.is_file() and (Path(place) / "bin/java").exists():
            version = re.search(r'JAVA_VERSION="(\d+)', release.read_text())
            if version and int(version[1]) == major:
                return Path(place)
    raise Problem(f"Java {major} is missing. Install it with: apt-get install -y openjdk-{major}-jdk-headless")


def vulkan():
    """The file that lets Vulkan draw on the processor. The game needs it from 26.3 on."""
    for path in ("/opt/lavapipe/lvp_icd.json", *glob.glob("/usr/share/vulkan/icd.d/lvp_icd*.json")):
        if os.path.exists(path):
            return path
    raise Problem("Vulkan can't draw without a graphics card. Install it with: apt-get install -y mesa-vulkan-drivers")


def check_tools():
    for tool, package in {"Xvfb": "xvfb", "import": "imagemagick"}.items():
        if not shutil.which(tool):
            raise Problem(f"{tool} is missing. Install it with: apt-get install -y {package}")
    try:
        import numpy, PIL, Xlib  # noqa: F401, E401
    except ImportError as error:
        raise Problem(f"{error}. Install what's missing with: pip install portablemc python-xlib pillow numpy") from None
    if not shutil.which("portablemc"):
        raise Problem("portablemc is missing. Install it with: pip install portablemc")


# ------------------------------------------------------------------------------ downloads

def again(what, action):
    """Does something that needs the internet, and tries again if it fails."""
    for pause in (*PAUSES, None):
        try:
            return action()
        except (OSError, subprocess.SubprocessError) as error:
            if pause is None:
                raise Problem(f"{what} failed {len(PAUSES) + 1} times: {error}") from None
            print(f"  {what} failed, trying again in {pause} s: {error}", flush=True)
            time.sleep(pause)


def download(url):
    file = WORK / "downloads" / url.rsplit("/", 1)[1]
    if "meta.fabricmc.net" in url:
        file = file.with_name("fabric-server-" + "-".join(url.split("/")[6:9]) + ".jar")

    def fetch():
        request = urllib.request.Request(url, headers={"User-Agent": "servertest"})
        with urllib.request.urlopen(request, timeout=120) as answer:
            data = answer.read()
        part = file.with_suffix(".part")
        part.write_bytes(data)
        part.rename(file)
    if not file.exists():
        file.parent.mkdir(parents=True, exist_ok=True)
        again(f"Downloading {file.name}", fetch)
    return file


def run(command, folder, log, **options):
    with open(log, "w") as out:
        done = subprocess.run([str(part) for part in command], cwd=folder, stdout=out, stderr=subprocess.STDOUT, **options)
    if done.returncode:
        raise subprocess.SubprocessError(f"exit code {done.returncode}, see {log}")


def install_server(target):
    folder, done = target.server, target.server / "installed.txt"
    if done.exists():
        return
    shutil.rmtree(folder, ignore_errors=True)
    folder.mkdir(parents=True)
    program = java(target.java) / "bin/java"
    log = WORK / "downloads" / f"server-{target.name}.log"
    if target.loader == "fabric":
        jar = download(f"https://meta.fabricmc.net/v2/versions/loader/{target.minecraft}/{target.version}/"
                       f"{FABRIC_INSTALLER}/server/jar")
        shutil.copy(jar, folder / "server.jar")
        # The first start downloads Minecraft, and then stops because nobody has accepted the EULA yet.
        again(f"Installing the {target.name} server",
              lambda: run([program, "-jar", "server.jar", "nogui"], folder, log, timeout=900))
    else:
        if target.loader == "forge":
            name = f"forge/{target.minecraft}-{target.version}/forge-{target.minecraft}-{target.version}"
            jar = download(f"https://maven.minecraftforge.net/net/minecraftforge/{name}-installer.jar")
        elif target.minecraft == "1.20.1":
            name = f"forge/1.20.1-{target.version}/forge-1.20.1-{target.version}"
            jar = download(f"https://maven.neoforged.net/releases/net/neoforged/{name}-installer.jar")
        else:
            name = f"neoforge/{target.version}/neoforge-{target.version}"
            jar = download(f"https://maven.neoforged.net/releases/net/neoforged/{name}-installer.jar")
        again(f"Installing the {target.name} server",
              lambda: run([program, "-jar", jar, "--installServer", folder], folder, log, timeout=1800))
    done.write_text("This server is complete.\n")


def game_version(target):
    """What portablemc calls this version of the game."""
    if target.loader == "fabric":
        return f"fabric:{target.minecraft}:{target.version}"
    if target.loader == "forge" or target.minecraft == "1.20.1":
        return f"{target.loader}::{target.minecraft}-{target.version}"
    return f"neoforge::{target.version}"


def install_game(target):
    done = WORK / "downloads" / f"game-{target.name}-{target.version}.txt"
    if done.exists():
        return
    command = ["portablemc", "--main-dir", WORK / "minecraft", "start", "--dry", "--jvm", java(target.java) / "bin/java",
               game_version(target)]
    log = WORK / "downloads" / f"game-{target.name}.log"
    again(f"Installing the game for {target.name}", lambda: run(command, WORK, log, timeout=1800))
    done.write_text("This version of the game is complete.\n")


def fabric_api(target):
    version = target.fabric_api
    return download(f"https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{version}/fabric-api-{version}.jar")


def has_sodium(target):
    return target.loader == "fabric" or target.loader == "neoforge" and target.minecraft != "1.20.1"


def check_last_release():
    """The tests with old worlds need the jars of the last release."""
    missing = [t.last_jar for t in targets() if t.last_jar and not t.last_jar.exists()]
    if missing:
        raise Problem(f"{missing[0].relative_to(ROOT)} doesn't exist. Build the last release with: git worktree add build/last "
                      f"{RELEASES[LAST_VERSION]['commit']} && (cd build/last && ./gradlew collectJars)")


def sodium(target):
    minecraft = SODIUM_NAMES.get(target.minecraft, target.minecraft)
    version = f"mc{minecraft}-{SODIUM[target.minecraft]}-{target.loader}"
    return download(f"https://api.modrinth.com/maven/maven/modrinth/sodium/{version}/sodium-{version}.jar")


def install(target):
    install_server(target)
    install_game(target)
    if target.loader == "fabric":
        fabric_api(target)
    if has_sodium(target):
        sodium(target)
