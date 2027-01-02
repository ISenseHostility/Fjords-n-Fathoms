"""A real server with one of the finished jars, and the real game joined to it."""
import collections
import contextlib
import hashlib
import os
import re
import shutil
import signal
import socket
import subprocess
import threading
import time
import uuid
import zipfile
from pathlib import Path

import world
from prepare import ROOT, WORK, fabric_api, game_version, java, numbers, vulkan

PLAYER = "Tester"
# Java optimises code for programs that run for hours. Without that, everything here starts twice as fast.
FAST_START = ("-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC")
# Every server, game and screen that's running now.
RUNNING = set()
# A test can use the server of another target, but only one at a time.
IN_USE = collections.defaultdict(threading.Lock)
# Minecraft and the loaders complain about these on every start, with or without the mod.
NOISE = re.compile(r"authlib|yggdrasil|Minecraft Services|MinecraftServicesDiscovery|certificat|No key layers|javax\.net\.ssl"
                   r"|sun\.security|java\.net\.|offline|UUID|Ambiguity between|SystemInfoProvider|did not get ID it asked for"
                   r"|missing mods\.toml|DebugFile|kqueue|OSX/BSD|^io\.netty\.channel\.StacklessClosedChannelException", re.I)

# Forge 1.20.1 sometimes throws out a player who is still logging in, with or without the mod: its HandshakeHandler changes
# the same list from two threads at once. Nobody has a UUID yet at that point.
THROWN_OUT = r"GameProfile@\w+\[id=<null>.*lost connection: Internal Exception: java\.util\.ConcurrentModificationException"


class Failure(Exception):
    """The server or the game stopped, or never got ready."""


class Report:
    """The checks of one test, and its log file."""

    def __init__(self, target, test):
        self.target, self.test = target, test
        self.folder = WORK / target.name
        self.folder.mkdir(parents=True, exist_ok=True)
        for old in self.folder.glob(f"{test}[.-]*"):
            old.unlink()
        self.file = open(self.folder / f"{test}.log", "w", buffering=1)
        self.passed, self.failed = 0, []

    def log(self, text):
        self.file.write(text + "\n")

    def check(self, name, good, info=""):
        """Counts a check. What `info` holds goes in the log if it failed."""
        if good:
            self.passed += 1
        else:
            self.failed.append(name)
        self.log(f"{'ok    ' if good else 'FAILED'} {name}{'' if good or info == '' else f': {info}'}")
        return bool(good)


def player_id(name):
    """The same as on a server without accounts, so that a world from there still knows the player."""
    return str(uuid.UUID(bytes=hashlib.md5(f"OfflinePlayer:{name}".encode()).digest(), version=3))


class Game:
    """Starts with `with Game(...) as game:`, and stops the server and the game at the end."""

    def __init__(self, report, jar, *, target=None, client=True, keep=False, old_world=None, view=6, size=(854, 480), options="",
                 mods=(), world="flat", seed=1):
        """
        :param target: the loader and Minecraft version, if it's not the one that is tested
        :param client: whether the game joins the server
        :param keep: whether the world of the last server stays
        :param old_world: the folder of a world to go on with. It stays as it is, because the server gets a copy
        :param options: more lines for the game's options.txt
        :param mods: jars of other mods for the player
        :param world: the type of the Overworld, and its seed
        """
        self.report, self.target, self.size = report, target or report.target, size
        # Whose turn it is: the player that commands, keys and the mouse are for.
        self.name = PLAYER
        self.minecraft = numbers(self.target.minecraft)
        # 26.1 renamed the game rules and attributes, and changed how equipment is saved.
        self.new = self.minecraft >= (26,)
        self.server_folder = self.target.server
        self.game_folder = WORK / "games" / self.target.name
        self.jar, self.mods, self.keep, self.old_world = jar, mods, keep, old_world
        self.with_client = client
        self.lines, self.processes = [], []
        self.server = self.game = self.display = None
        self.game_log = report.folder / f"{report.test}-game.log"
        self.port = free_port()
        self.world = self.server_folder / "world"
        self.settings = f"renderDistance:{view}", options
        self.properties = [f"level-type=minecraft\\:{world}", f"level-seed={seed}", f"view-distance={view}",
                           f"simulation-distance={min(view, 6)}"]

    def set_up(self):
        """Fills the folders of the server and the game."""
        for folder in (self.server_folder, self.game_folder):
            shutil.rmtree(folder / "mods", ignore_errors=True)
            for name in ("mods", "config"):
                (folder / name).mkdir(parents=True, exist_ok=True)
            shutil.copy(self.jar, folder / "mods")
            if self.target.loader == "fabric":
                shutil.copy(fabric_api(self.target), folder / "mods")
        for mod in self.mods:
            shutil.copy(mod, self.game_folder / "mods")
        if self.target.loader == "neoforge":
            (self.game_folder / "config/fml.toml").write_text("earlyWindowControl = false\n")
        if not self.keep:
            shutil.rmtree(self.world, ignore_errors=True)
        if self.old_world:
            world.copy(self.old_world, self.world)
        (self.server_folder / "eula.txt").write_text("eula=true\n")
        (self.server_folder / "server.properties").write_text("\n".join([
            "online-mode=false", "enforce-secure-profile=false", "white-list=false", "enforce-whitelist=false",
            f"server-port={self.port}", "server-ip=127.0.0.1", *self.properties, "generate-structures=false", "spawn-protection=0",
            "difficulty=normal", "gamemode=survival", "max-tick-time=-1", "sync-chunk-writes=false",
            "pause-when-empty-seconds=-1", ""]))
        (self.game_folder / "options.txt").write_text("\n".join([
            "pauseOnLostFocus:false", "skipMultiplayerWarning:true", "onboardAccessibility:false", "tutorialStep:none",
            "joinedFirstServer:true", self.settings[0], "simulationDistance:5", "guiScale:2", "narrator:0", "maxFps:10",
            "enableVsync:false", "soundCategory_master:0.0", "gamma:0.5", "fov:0.0", "bobView:false", "graphicsMode:1",
            'renderClouds:"true"', "toggleSprint:false", self.settings[1], ""]))

    # ------------------------------------------------------------------------- start and stop

    def launch(self, command, **options):
        process = subprocess.Popen([str(part) for part in command], start_new_session=True, **options)
        self.processes.append(process)
        RUNNING.add(process)
        return process

    def __enter__(self):
        IN_USE[self.target.name].acquire()
        try:
            began = time.time()
            self.set_up()
            self.start_server()
            if self.with_client:
                self.join_server()
            self.report.log(f"       ready after {time.time() - began:.0f} s")
        except BaseException:
            self.__exit__()
            raise
        return self

    def __exit__(self, *_):
        try:
            self.stop()
        finally:
            IN_USE[self.target.name].release()

    def environment(self):
        """Java's settings for downloads would only slow the game down."""
        return {k: v for k, v in os.environ.items() if k not in ("_JAVA_OPTIONS", "JAVA_TOOL_OPTIONS")}

    def start_server(self):
        folder = self.server_folder
        arguments = sorted(folder.glob("libraries/**/unix_args.txt"))
        if self.target.loader == "fabric":
            jar = ["-jar", "server.jar"]
        elif arguments:
            jar = [f"@{arguments[0].relative_to(folder)}"]
        else:
            jar = ["-jar", next(file.name for file in folder.glob("*.jar") if "shim" in file.name or "forge" in file.name)]
        self.server = self.launch(
            [java(self.target.java) / "bin/java", "-Xmx1400m", *FAST_START, *jar, "nogui"], cwd=folder,
            env=self.environment(), text=True, errors="replace", bufsize=1,
            stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        threading.Thread(target=self.read_server, args=(self.server,), daemon=True).start()
        self.wait(r"Done \(", 300)

    def read_server(self, server):
        with open(self.report.folder / f"{self.report.test}-server.log", "a", buffering=1) as log:
            for line in server.stdout:
                self.lines.append(line.rstrip("\n"))
                log.write(line)

    def start_game(self, *where, name=PLAYER):
        """Opens the game on a screen of its own that nobody sees."""
        ready, tell = os.pipe()
        width, height = self.size
        self.launch(["Xvfb", "-displayfd", tell, "-screen", "0", f"{width}x{height}x24", "-nolisten", "tcp"],
                    pass_fds=[tell], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        os.close(tell)
        with os.fdopen(ready) as answer:
            self.display = f":{answer.readline().strip()}"
        environment = {**self.environment(), "DISPLAY": self.display, "LIBGL_ALWAYS_SOFTWARE": "1", "LP_NUM_THREADS": "4",
                       "XDG_RUNTIME_DIR": str(WORK)}
        options = ["-Xmx2000m", *FAST_START, "-Dfml.earlyprogresswindow=false"]
        if self.minecraft >= (26, 3):
            environment["VK_ICD_FILENAMES"] = vulkan()
            options.append("-Drenderpearl.vulkan.allowcpudevice=1")
        command = ["portablemc", "--main-dir", WORK / "minecraft", "start", "--mc-dir", self.game_folder,
                   "--jvm", java(self.target.java) / "bin/java", f"--jvm-arg={','.join(options)}", "-u", name, "-i", player_id(name),
                   "--resolution", f"{width}x{height}", *where, game_version(self.target)]
        with open(self.game_log, "a") as log:
            self.game = self.launch(command, cwd=self.game_folder, env=environment, stdout=log, stderr=subprocess.STDOUT)

    def join_server(self):
        """Joins, and again if Forge throws the player out at the door."""
        for _ in range(4):
            start = len(self.lines)
            self.start_game("--join-server", "127.0.0.1", "--join-server-port", str(self.port))
            self.wait(rf"{PLAYER} joined the game|{THROWN_OUT}", 400, start)
            if not any(re.search(THROWN_OUT, line) for line in self.lines[start:]):
                time.sleep(4)
                return
            self.report.log("       Forge lost the player during the login, who joins again")
            self.end(self.game)
        raise Failure("Forge lost the player during the login each time")

    def join(self, name):
        """Lets another player join, and returns the screen of their game."""
        own = self.game_folder, self.game, self.display
        folder = WORK / "games" / f"{self.target.name}-{name.lower()}"
        shutil.rmtree(folder, ignore_errors=True)
        for part in ("mods", "config"):
            shutil.copytree(self.game_folder / part, folder / part)
        shutil.copy(self.game_folder / "options.txt", folder)
        self.game_folder = folder
        try:
            self.start_game("--join-server", "127.0.0.1", "--join-server-port", str(self.port), name=name)
            self.wait(rf"{name} joined the game", 400)
            time.sleep(4)
            return self.display
        finally:
            self.game_folder, self.game, self.display = own

    def stop_server(self):
        """Stops the server the normal way, which saves the world."""
        self.server.stdin.write("stop\n")
        self.server.stdin.flush()
        self.server.wait(180)

    def stop(self):
        if self.server and self.server.poll() is None:
            with contextlib.suppress(OSError, subprocess.TimeoutExpired):
                self.stop_server()
        for process in reversed(self.processes):
            self.end(process)
        self.processes.clear()

    @staticmethod
    def end(process):
        """Stops a program, and everything that it has started itself."""
        # The game is started by another program, and saves its world after that one has stopped.
        for how, seconds in ((signal.SIGTERM, 45), (signal.SIGKILL, 10)):
            end = time.time() + seconds
            if group(process.pid):
                with contextlib.suppress(OSError):
                    os.killpg(process.pid, how)
            while group(process.pid) and time.time() < end:
                process.poll()
                time.sleep(.1)
        process.poll()
        RUNNING.discard(process)

    def wait(self, pattern, seconds, seen=0):
        """Waits for a line from the server, from a certain one on."""
        end = time.time() + seconds
        while time.time() < end:
            count = len(self.lines)
            if any(re.search(pattern, line) for line in self.lines[seen:count]):
                return
            seen = count
            self.alive()
            time.sleep(.1)
        raise Failure(f"nothing like '{pattern}' after {seconds} s")

    def alive(self):
        if self.server and self.server.poll() is not None:
            raise Failure("the server stopped:\n" + "\n".join(self.lines[-25:]))
        if self.game and self.game.poll() is not None:
            raise Failure("the game stopped:\n" + self.game_text()[-3000:])

    # --------------------------------------------------------------------------------- playing

    def command(self, command):
        """Sends a command and returns what the server printed for it."""
        self.alive()
        start = len(self.lines)
        # The second command always fails, and its answer shows that the first one is done.
        self.server.stdin.write(f"{command}\nexecute if entity @e[tag=never]\n")
        self.server.stdin.flush()
        testing = command.startswith("execute if")
        end = time.time() + 20
        while time.time() < end:
            answer = self.lines[start:]
            fails = [i for i, line in enumerate(answer) if "Test failed" in line]
            needed = 2 if testing and fails and "passed" not in "".join(answer[:fails[0] + 1]) else 1
            if len(fails) >= needed:
                return "\n".join(re.sub(r"^.*?\]:? (?=[^\[])", "", line) for line in answer[:fails[needed - 1]])
            time.sleep(.03)
        self.alive()
        return "\n".join(self.lines[start:])

    def test(self, condition):
        return "passed" in self.command(f"execute if {condition}")

    def block(self, x, y, z, state):
        """Whether a block is there. Names without a namespace are Minecraft's."""
        return self.test(f"block {x} {y} {z} {state}")

    def put(self, x, y, z, state):
        self.command(f"setblock {x} {y} {z} {state}")

    def rule(self, old, new, value):
        """Sets a game rule by its names before and since 26.1."""
        self.command(f"gamerule {new if self.new else old} {value}")

    def calm_world(self, time_of_day=6000):
        """Nothing changes by itself any more: no time, no mobs, no weather."""
        self.rule("doDaylightCycle", "minecraft:advance_time", "false")
        self.rule("doMobSpawning", "minecraft:spawn_mobs", "false")
        # Slimes that are there already would push the player around, or even win. This makes them leave.
        self.command("difficulty peaceful")
        time.sleep(1)
        self.command("difficulty normal")
        self.command(f"time set {time_of_day}")
        self.command("weather clear")

    def player(self, command):
        """Runs a command that has the player in it, like `gamemode creative {}`."""
        return self.command(command.replace("{}", self.name))

    def until(self, condition, seconds):
        """Waits until something is true, and returns whether that happened in time."""
        end = time.time() + seconds
        while True:
            if condition():
                return True
            if time.time() > end:
                return False
            time.sleep(.4)

    def check(self, name, good, info=""):
        return self.report.check(name, good, info)

    def check_until(self, name, condition, seconds, info=lambda: ""):
        good = self.until(condition, seconds)
        return self.check(name, good, "" if good else info())

    # ----------------------------------------------------------------------- screen and mouse

    def photo(self, name):
        """Saves what's on the player's screen as <test>-<name>.png."""
        self.alive()
        file = self.report.folder / f"{self.report.test}-{name}.png"
        subprocess.run(["import", "-display", self.display, "-window", "root", str(file)], check=True, timeout=60)
        return file

    def click(self, button=3):
        """Clicks in the middle of the screen. Button 3 is the right one."""
        from Xlib import X, display
        from Xlib.ext import xtest
        screen = display.Display(self.display)
        for event in (X.ButtonPress, X.ButtonRelease):
            xtest.fake_input(screen, event, button)
            screen.sync()
            time.sleep(.05)
        screen.close()

    def key(self, name, until=None, seconds=0.05):
        """Presses a key, and holds it until something is true or the time is over. Returns whether that happened."""
        return self.hold("Key", name, until, seconds)

    def hold_mouse(self, button, until=None, seconds=0.05):
        return self.hold("Button", button, until, seconds)

    def hold(self, kind, what, until, seconds):
        from Xlib import X, XK, display
        from Xlib.ext import xtest
        screen = display.Display(self.display)
        code = screen.keysym_to_keycode(XK.string_to_keysym(what)) if kind == "Key" else what
        try:
            xtest.fake_input(screen, getattr(X, f"{kind}Press"), code)
            screen.sync()
            if until:
                return self.until(until, seconds)
            time.sleep(seconds)
            return True
        finally:
            xtest.fake_input(screen, getattr(X, f"{kind}Release"), code)
            screen.sync()
            screen.close()

    def centre_mouse(self):
        from Xlib import X, display
        from Xlib.ext import xtest
        screen = display.Display(self.display)
        xtest.fake_input(screen, X.MotionNotify, x=self.size[0] // 2, y=self.size[1] // 2)
        screen.sync()
        screen.close()
        time.sleep(.3)

    # ------------------------------------------------------------------------------------ logs

    def game_text(self):
        return self.game_log.read_text(errors="replace") if self.game_log.exists() else ""

    def check_logs(self, harmless=None):
        """No errors from the server, and nothing from the game that has to do with the mod. Lines like `harmless` don't count."""
        def without_paths(lines):
            # The folder of this clone has the name of the mod in it too.
            return [line.replace(str(ROOT), "") for line in lines]
        bad = [line for line in without_paths(self.lines) if re.search(
            r"\bERROR\b|\bFATAL\b|Exception|Couldn.t (parse|load)|Parsing error|[Uu]nknown (block|item|registry)"
            r"|fjords_and_fathoms.*WARN|WARN.*fjords_and_fathoms", line) and ("fjords_and_fathoms" in line or not NOISE.search(line))
               and not re.search(THROWN_OUT, line)
               and not (harmless and re.search(harmless, line))]
        self.check("the server's log is clean", not bad, "\n" + "\n".join(line[:300] for line in bad[:12]))
        if self.game:
            bad = [line for line in without_paths(self.game_text().splitlines()) if re.search(r"fjords_and_fathoms|mixin", line, re.I)
                   and re.search(r"\bERROR\b|\bWARN\b|\bFATAL\b|Exception|[Mm]issing|Unable|Failed", line)
                   # Sodium says on NeoForge that it leaves out a part of its own that's only for Fabric.
                   and "Mixin config sodium-frapi.mixins.json" not in line]
            self.check("the game's log is clean", not bad, "\n" + "\n".join(line[:300] for line in bad[:12]))

    # ------------------------------------------------------------------------- what's in the jar

    def files(self, pattern):
        """The names in the jar that match, by what's in the first group."""
        with zipfile.ZipFile(self.jar) as jar:
            return sorted(match[1] for match in map(re.compile(pattern).fullmatch, jar.namelist()) if match)

    def blocks(self):
        return self.files(r"assets/fjords_and_fathoms/blockstates/(\w+)\.json")

    def items(self):
        """Every item, also those of blocks."""
        return self.files(rf"assets/fjords_and_fathoms/{'items' if self.new else 'models/item'}/(\w+)\.json")

    def recipes(self):
        return self.files(r"data/fjords_and_fathoms/recipes?/(\w+)\.json")

    def drops(self):
        return self.files(r"data/fjords_and_fathoms/loot_tables?/blocks/(\w+)\.json")


def group(leader):
    """The processes in a group that are still running."""
    found = []
    for file in Path("/proc").glob("[0-9]*/stat"):
        with contextlib.suppress(OSError):
            state, _, number = file.read_text().rsplit(")", 1)[1].split()[:3]
            if int(number) == leader and state != "Z":
                found.append(int(file.parent.name))
    return found


def kill_everything():
    for process in list(RUNNING):
        with contextlib.suppress(OSError):
            os.killpg(process.pid, signal.SIGKILL)


def free_port():
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        return probe.getsockname()[1]
