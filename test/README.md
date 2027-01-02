# Tests

`servertest.py` tests the finished jars the way players use them: on a real server, with the real game joined to it.

```bash
./gradlew collectJars
python3 test/servertest.py --accept-eula
```

`--accept-eula` means that you accept [Minecraft's EULA](https://aka.ms/MinecraftEULA) for the test servers.

A full run covers every folder in `targets/`, and the Forge 1.20.1 jar also on NeoForge. It ends with "Everything passed.",
or with a list of the checks that failed and exit code 1. With 4 cores and 16 GB of memory it takes about 75 to 100 minutes.
For a part of it, use for example `--mc 26.4.1 --loader fabric --test voyage`.

| Test | What it checks |
| --- | --- |
| `voyage` | The whole trip: the map finds a fog bank, a boat sails through it, every kind of landmark is spotted and explored, the atlas opens, and the boat sails home |
| `gear` | Every drop and recipe in the jar, the stats and durability of both sets, the spears of 26.x, what mines diamond ore, climbing, falling, diving and the Air Bladder |
| `crew` | Two players in one boat cross over together, and the one without a map gets home alone. On the oldest and newest version |
| `sodium` | The fog bank and the atlas with Sodium, on the versions and loaders it's made for |
| `singleplayer` | A world without a server opens without a warning, and the atlas from before is still there |
| `old-world` | A world that was played with the last release keeps its atlas, fog bank, runestone, chests and worn gear |
| `moved-world` | So does a world from 1.20.1 that moves to 1.21.1 and the newest version, or there at once, or that moved before. Only on the newest version, for each loader |

The last two need the jars of the last release, in `build/last`. [`releases.json`](../releases.json) says which commit that is:

```bash
git worktree add build/last <commit>
(cd build/last && ./gradlew collectJars)
```

The tests also fail when the mod causes an error in a log. The logs and photos are in `build/servertest/<loader>-<version>`.
Look at the photos after a change to how things look: the checks only measure the color of the fog and of the atlas.

`Landmarks.java` asks the mod itself where the landmarks of the test world are, so the tests keep working when the terrain
changes. New blocks and recipes are tested by themselves. Anything else that's new needs a check in `checks.py`.

## What it needs

- Linux, with 5 GB of memory and a processor core for each test that runs at the same time. It runs as many as fit, unless
  you set `--jobs`
- JDK 17, 21 and 25
- `Xvfb`, and Mesa's software drivers for OpenGL and Vulkan
- `pip install portablemc python-xlib pillow numpy`
