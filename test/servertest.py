#!/usr/bin/env python3
"""Tests the finished jars on real servers, with the real game joined to them.

    ./gradlew collectJars
    python3 test/servertest.py --accept-eula

It covers every folder in targets/, and the Forge 1.20.1 jar also on NeoForge. test/README.md says what it needs.
"""
import argparse
import fcntl
import os
import signal
import sys
import threading
import time
import traceback
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import checks
import prepare
from game import Failure, Game, Report, kill_everything
from prepare import MOD, ROOT, WORK, Problem

printing = threading.Lock()


def fitting_jobs():
    """How many tests this computer can run at once. A server and a game need 4 GB together, and one core at least."""
    memory = os.sysconf("SC_PAGE_SIZE") * os.sysconf("SC_PHYS_PAGES") / 2 ** 30
    return max(1, min(int(memory / 5), (os.cpu_count() or 2) - 1))


def say(text):
    with printing:
        print(text, flush=True)


def run_test(target, test, jars):
    """Runs one test, and returns the names of the checks that failed."""
    report, began = Report(target, test.__name__.replace("_", "-")), time.time()

    def start(*, sodium=False, last=False, on=target, **options):
        """Starts a server and a game. With `last` they have the jar of the last release, and `on` is another target."""
        jar = on.last_jar if last else on.jar_file(jars, MOD["mod_version"])
        return Game(report, jar, target=on, mods=[prepare.sodium(on)] if sodium else [], **options)
    start.target = target
    try:
        test(start)
    except Failure as error:
        report.check("the test ran to the end", False, error)
    except Exception:
        report.check("the test ran to the end", False, traceback.format_exc())
    result = f"{report.passed} checks passed" if not report.failed else f"FAILED: {'; '.join(report.failed)}"
    say(f"{target.name:16} {report.test:14} {time.time() - began:4.0f} s  {result}")
    report.file.close()
    return [f"{target.name} {report.test}: {name}" for name in report.failed]


def main():
    everything = prepare.targets()
    names = [test.__name__.replace("_", "-") for test in checks.ALL]
    parser = argparse.ArgumentParser(description="Tests the finished jars on real servers, with the real game.")
    parser.add_argument("--accept-eula", action="store_true", help="accept Minecraft's EULA for the servers")
    parser.add_argument("--mc", nargs="+", metavar="VERSION", choices=sorted({t.minecraft for t in everything}),
                        help="only these Minecraft versions")
    parser.add_argument("--loader", nargs="+", choices=sorted({t.loader for t in everything}), help="only these loaders")
    parser.add_argument("--test", nargs="+", choices=names, help="only these tests")
    parser.add_argument("--jars", type=Path, default=ROOT / "build/jars", help="folder with the jars (default: build/jars)")
    parser.add_argument("--jobs", type=int, default=fitting_jobs(),
                        help="how many to run at once. Each takes 4 GB of memory (default here: %(default)s)")
    options = parser.parse_args()
    if not options.accept_eula:
        raise Problem("The servers only start if you accept Minecraft's EULA (https://aka.ms/MinecraftEULA). "
                      "If you do, add --accept-eula.")

    targets = [t for t in everything if (not options.mc or t.minecraft in options.mc)
               and (not options.loader or t.loader in options.loader)]
    plan = [(target, [test for test in checks.tests_for(target, everything[0].minecraft, everything[-1].minecraft)
                      if not options.test or test.__name__.replace("_", "-") in options.test]) for target in targets]
    plan = [(target, tests) for target, tests in plan if tests]
    if not plan:
        raise Problem("There's no test like that for these versions and loaders.")
    missing = [t.jar_file(options.jars, MOD["mod_version"]) for t, _ in plan
               if not t.jar_file(options.jars, MOD["mod_version"]).exists()]
    if missing:
        raise Problem(f"{missing[0]} doesn't exist. Run ./gradlew collectJars first.")

    if any(test in checks.OLD_WORLDS for _, tests in plan for test in tests):
        prepare.check_last_release()

    WORK.mkdir(parents=True, exist_ok=True)
    prepare.check_tools()
    lock = open(WORK / "lock", "w")
    try:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except BlockingIOError:
        raise Problem("Another run is still going, and both would use the same servers.") from None
    needed = [target for target, _ in plan]
    needed += [t for target, tests in plan if checks.moved_world in tests for t in checks.journey(target) if t not in needed]
    for i, target in enumerate(needed, 1):
        say(f"Getting {target.name} ready ({i} of {len(needed)})")
        prepare.install(target)

    say(f"Testing {MOD['mod_name']} {MOD['mod_version']}: {sum(len(tests) for _, tests in plan)} tests, {options.jobs} at once")
    # Tests of the same target share a server, so they run one after the other.
    failed = []
    with ThreadPoolExecutor(options.jobs) as pool:
        for found in pool.map(lambda part: [run_test(part[0], test, options.jars) for test in part[1]], plan):
            failed += [name for names in found for name in names]
    if failed:
        say(f"\n{len(failed)} checks failed:\n" + "\n".join(f"  {name}" for name in failed)
            + f"\nThe log of each test is in {WORK.relative_to(ROOT)}/<loader>-<version>/<test>.log.")
        return 1
    if options.mc or options.loader or options.test:
        say("\nThis part passed. Leave out --mc, --loader and --test to run everything.")
    else:
        say("\nEverything passed.")
    return 0


def stop(*_):
    """Stopping the script also stops the servers and games it started."""
    kill_everything()
    print("\nStopped.", flush=True)
    os._exit(1)


if __name__ == "__main__":
    signal.signal(signal.SIGTERM, stop)
    signal.signal(signal.SIGINT, stop)
    try:
        sys.exit(main())
    except Problem as problem:
        sys.exit(f"Error: {problem}")
