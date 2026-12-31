#!/usr/bin/env python3
"""Uploads the jars in build/jars to CurseForge. The publish-curseforge workflow runs this.

    python3 tools/publish_curseforge.py check     checks the token and the settings, before a long build
    python3 tools/publish_curseforge.py upload    uploads the jars

What to upload comes from the environment variables that the workflow sets:

    CURSEFORGE_TOKEN          API token of the CurseForge account
    CURSEFORGE_PROJECT_ID     the project's number, if gradle.properties doesn't have it
    MINECRAFT                 a Minecraft version, or "all"
    FABRIC, FORGE, NEOFORGE   "true" or "false"
    RELEASE_TYPE              release, beta or alpha
    DRY_RUN                   "true" to check everything and upload nothing

It needs only Python itself, so nobody else's code gets to see the token.
"""
import json
import os
import re
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
API = "https://minecraft.curseforge.com/api"
LOADERS = {"fabric": "Fabric", "forge": "Forge", "neoforge": "NeoForge"}
# Mods that a loader's jar can't run without, by their CurseForge address.
REQUIRES = {"fabric": ["fabric-api"]}
# Jars that run on more loaders than the one they are built for.
ALSO_RUNS_ON = {"forge-1.20.1": ["neoforge"]}


class Problem(Exception):
    """Something the person running this has to fix."""


def properties(path):
    lines = (line.strip() for line in path.read_text(encoding="utf-8").splitlines())
    pairs = (line.split("=", 1) for line in lines if line and not line.startswith("#") and "=" in line)
    return {key.strip(): value.strip() for key, value in pairs}


def flag(name, default):
    return os.environ.get(name, default).strip().lower() == "true"


def changelog(version):
    """The part of CHANGELOG.md about this version, without its heading."""
    text = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")
    match = re.search(rf"^## {re.escape(version)}\s*\n(.*?)(?=^## |\Z)", text, re.M | re.S)
    if not match or not match[1].strip():
        raise Problem(f"CHANGELOG.md has nothing about {version}. Add a section '## {version}' first.")
    return match[1].strip()


def picked_targets():
    """The folders in targets/ that match what was picked, newest Minecraft version last."""
    minecraft = os.environ.get("MINECRAFT", "all").strip() or "all"
    loaders = [loader for loader in LOADERS if flag(loader.upper(), "true")]
    targets = []
    for path in (ROOT / "targets").glob("*/gradle.properties"):
        target = properties(path)
        target["name"] = path.parent.name
        target["loaders"] = [target["loader"]] + ALSO_RUNS_ON.get(path.parent.name, [])
        if minecraft in ("all", target["minecraft_version"]) and set(target["loaders"]) & set(loaders):
            targets.append(target)
    if not targets:
        raise Problem(f"No jar matches Minecraft {minecraft} with the loaders {', '.join(loaders) or '(none)'}.")
    return sorted(targets, key=lambda t: ([int(n) for n in t["minecraft_version"].split(".")], t["loader"]))


def request(path, token, body=None, content_type=None):
    headers = {"X-Api-Token": token, "User-Agent": "publish-curseforge", "Accept": "application/json"}
    if content_type:
        headers["Content-Type"] = content_type
    try:
        with urllib.request.urlopen(urllib.request.Request(API + path, body, headers), timeout=180) as answer:
            return json.load(answer)
    except urllib.error.HTTPError as error:
        text = error.read().decode("utf-8", "replace")
        try:
            text = json.loads(text)["errorMessage"]
        except (ValueError, KeyError, TypeError):
            text = re.sub(r"\s+", " ", re.sub(r"<[^>]+>", " ", text)).strip()[:300]
        hint = " Is CURSEFORGE_TOKEN right?" if error.code in (401, 403) else ""
        raise Problem(f"CurseForge answered {error.code}: {text}{hint}") from None


def version_ids(token):
    """CurseForge's number for each (kind, name), where kind is minecraft, modloader, java or environment."""
    kinds = {}
    for kind in request("/game/version-types", token):
        slug = kind["slug"]
        if slug in ("modloader", "java", "environment"):
            kinds[kind["id"]] = slug
        elif re.fullmatch(r"minecraft-\d+-\d+", slug):
            kinds[kind["id"]] = "minecraft"
    return {(kinds[v["gameVersionTypeID"]], v["name"]): v["id"]
            for v in request("/game/versions", token) if v["gameVersionTypeID"] in kinds}


def multipart(metadata, jar):
    """The body of an upload: the description of the file, then the file."""
    edge = uuid.uuid4().hex
    parts = [
        f'--{edge}\r\nContent-Disposition: form-data; name="metadata"\r\n'
        "Content-Type: application/json; charset=utf-8\r\n\r\n".encode(),
        json.dumps(metadata).encode(), b"\r\n",
        f'--{edge}\r\nContent-Disposition: form-data; name="file"; filename="{jar.name}"\r\n'
        "Content-Type: application/java-archive\r\n\r\n".encode(),
        jar.read_bytes(), f"\r\n--{edge}--\r\n".encode(),
    ]
    return b"".join(parts), f"multipart/form-data; boundary={edge}"


def summary(lines):
    """Prints a table, and puts it on the page of the workflow run as well."""
    text = "\n".join(lines) + "\n"
    print(text)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as page:
            page.write(text)


def main(action):
    if action not in ("check", "upload"):
        raise Problem("Say what to do: check or upload.")
    mod = properties(ROOT / "gradle.properties")
    version, dry_run = mod["mod_version"], flag("DRY_RUN", "false")
    release_type = os.environ.get("RELEASE_TYPE", "release")
    if release_type not in ("release", "beta", "alpha"):
        raise Problem(f"Release type {release_type!r} should be release, beta or alpha.")
    notes, targets = changelog(version), picked_targets()

    # A dry run goes on without the token or the project ID, and says that they are missing.
    token = os.environ.get("CURSEFORGE_TOKEN", "").strip()
    project = mod.get("curseforge_project_id", "") or os.environ.get("CURSEFORGE_PROJECT_ID", "").strip()
    missing = []
    if not token:
        missing.append("The secret CURSEFORGE_TOKEN is missing. Add it on GitHub under Settings > Secrets and "
                       "variables > Actions.")
    if not project.isdigit():
        missing.append("The project ID is missing. It's the Project ID on the mod's CurseForge page, a number. Put it in "
                       "curseforge_project_id in gradle.properties or in the repository variable CURSEFORGE_PROJECT_ID.")
    if missing and not dry_run:
        raise Problem(" ".join(missing))
    for line in missing:
        print("::warning::" + line)

    # Everything is looked up before the first upload, so a mistake can't leave the release half done.
    ids = version_ids(token) if token else {}
    uploads = []
    for target in targets:
        names = [("minecraft", target["minecraft_version"]), ("java", "Java " + target["java_version"])]
        names += [("modloader", LOADERS[loader]) for loader in target["loaders"]]
        names += [("environment", side) for side in mod["curseforge_environments"].split(",")]
        unknown = [name for name in names if token and name not in ids]
        if unknown:
            raise Problem(f"CurseForge doesn't know {', '.join(name for _, name in unknown)}, needed for {target['name']}.")
        jar = ROOT / f"build/jars/{mod['mod_id']}-{target['loader']}-{version}+mc{target['minecraft_version']}.jar"
        if action == "upload" and not jar.is_file():
            raise Problem(f"{jar.relative_to(ROOT)} doesn't exist. Run ./gradlew collectJars first.")
        metadata = {
            "changelog": notes,
            "changelogType": "markdown",
            "displayName": f"{mod['mod_name']} v{version} {LOADERS[target['loader']]} {target['minecraft_version']}",
            "gameVersions": [ids.get(name) for name in names],
            "releaseType": release_type,
        }
        if target["loader"] in REQUIRES:
            metadata["relations"] = {"projects": [
                {"slug": slug, "type": "requiredDependency"} for slug in REQUIRES[target["loader"]]]}
        uploads.append((jar, metadata, ", ".join(name for _, name in names)))

    if action == "check":
        print(f"Ready to publish {mod['mod_name']} {version} as {release_type}: {len(uploads)} jars.")
        return

    failed = []
    heading = "Dry run, nothing was uploaded" if dry_run else "Uploaded to CurseForge"
    rows = [f"## {mod['mod_name']} {version}: {heading}", "", "| File | Marked as | Result |", "| --- | --- | --- |"]
    for jar, metadata, names in uploads:
        if dry_run:
            result = f"Would upload as {release_type}"
        else:
            try:
                answer = request(f"/projects/{project}/upload-file", token, *multipart(metadata, jar))
                result = f"File ID {answer['id']}"
            except Problem as problem:
                result = f"**Failed:** {problem}"
            except (OSError, ValueError, KeyError) as error:
                # The answer got lost, so the file may have arrived all the same.
                result = f"**Unclear:** {error}. Look at your files on CurseForge before you try again."
            if result.startswith("**"):
                failed.append(jar.name)
        print(f"{metadata['displayName']}: {result}", flush=True)
        rows.append(f"| {jar.name} | {names} | {result} |")
    summary(["", *rows])
    if failed:
        raise Problem(f"{len(failed)} of {len(uploads)} files failed: {', '.join(failed)}. Don't use 'Re-run jobs', which "
                      "would upload the others again. Start a new run and pick only the version and loader that failed.")


if __name__ == "__main__":
    try:
        main(sys.argv[1] if len(sys.argv) > 1 else "")
    except Problem as error:
        sys.exit(f"::error::{error}" if os.environ.get("GITHUB_ACTIONS") else f"Error: {error}")
