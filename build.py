"""Offline build for the installed TWR 0.6.14 Forge runtime (Windows/Linux).

Usage: python build.py [--instance PATH] [--java-home PATH]
Only writes to TWRBot/build and TWRBot/dist; never installs or modifies mods.
"""
import argparse
import hashlib
import json
from pathlib import Path
import os
import shutil
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parent


def require(path):
    if not path.is_file():
        raise SystemExit(f"Missing required file: {path}")
    return path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--instance", type=Path,
                        default=ROOT.parent / "versions" / "The Winter Rescue")
    parser.add_argument("--java-home", type=Path)
    args = parser.parse_args()
    instance = args.instance.resolve()
    libraries = instance.parent.parent / "libraries"
    forge = libraries / "net/minecraftforge/forge/1.20.1-47.4.0"
    mc = libraries / "net/minecraft/client/1.20.1-20230612.114412"
    build = ROOT / "build"
    classes = build / "classes"
    tests = build / "tests"
    dist = ROOT / "dist"
    for d in (build, classes, tests, dist):
        d.mkdir(exist_ok=True)
    mods = instance / "mods"
    fh = require(mods / "frostedheart-1.20.1-0.6.14.jar")
    baritone_ui = require(mods / "baritoneui_1.20.1_Forge.jar")
    with zipfile.ZipFile(baritone_ui) as archive:
        nested_name = "META-INF/jarjar/baritone-standalone-forge-1.10.5.jar"
        nested = build / "baritone-standalone-forge-1.10.5.jar"
        nested.write_bytes(archive.read(nested_name))
    if hashlib.sha256(nested.read_bytes()).hexdigest() != "f3d8106b7a1db1deb1b03ed8c13e620dfa2096b5c4ed11eeac01a00dd1022f0d":
        raise SystemExit("Baritone standalone build differs from the verified obfuscated runtime")
    # The patched Forge jar MUST precede the base SRG client.
    cp = [
        require(forge / "forge-1.20.1-47.4.0-client.jar"),
        require(forge / "forge-1.20.1-47.4.0-universal.jar"),
        require(mc / "client-1.20.1-20230612.114412-srg.jar"),
        fh, nested, require(mods / "TreeChop-1.20.1-forge-0.19.0-fixed.jar"),
    ]
    launch = json.loads(require(instance / (instance.name + ".json")).read_text(encoding="utf-8-sig"))
    for spec in launch["libraries"]:
        path = spec.get("downloads", {}).get("artifact", {}).get("path")
        if path:
            p = libraries / path
            if p.is_file() and p not in cp:
                cp.append(p)
    for directory in ("javafmllanguage", "fmlcore", "fmlloader"):
        name = f"{directory}-1.20.1-47.4.0.jar"
        p = libraries / "net/minecraftforge" / directory / "1.20.1-47.4.0" / name
        if p.is_file() and p not in cp:
            cp.append(p)
    suffix = ".exe" if os.name == "nt" else ""
    java_home = args.java_home
    def jdk(command):
        if java_home:
            return str(require(java_home / "bin" / (command + suffix)))
        executable = shutil.which(command)
        if not executable:
            raise SystemExit(f"{command} not found; install JDK 17+ or pass --java-home")
        return executable
    def quote(value):
        return '"' + str(value).replace("\\", "/").replace('"', '\\"') + '"'
    source = sorted((ROOT / "src/main/java").rglob("*.java"))
    argfile = build / "javac.args"
    argfile.write_text("\n".join(
        ["--release", "17", "-encoding", "UTF-8", "-proc:none", "-classpath",
         quote(os.pathsep.join(p.as_posix() for p in cp)), "-d", quote(classes)]
        + [quote(p) for p in source]), encoding="utf-8")
    subprocess.run([jdk("javac"), "@" + str(argfile)], check=True)
    test_cp = os.pathsep.join([str(classes), *map(str, cp)])
    test_args = build / "test-javac.args"
    test_args.write_text("\n".join(["--release", "17", "-encoding", "UTF-8", "-proc:none",
                                  "-classpath", quote(test_cp), "-d", quote(tests)]
        + [quote(p) for p in sorted((ROOT / "src/test/java").rglob("*.java"))]), encoding="utf-8")
    subprocess.run([jdk("javac"), "@" + str(test_args)], check=True)
    run_args = build / "test-java.args"
    for test in ("dev.twrbot.PolicyTest", "dev.twrbot.RuntimeShapeTest", "dev.twrbot.DatabaseTest", "dev.twrbot.SortPlannerTest", "dev.twrbot.MenuNetworkTest", "dev.twrbot.SpawnPositionTest", "dev.twrbot.TaskQueueTest", "dev.twrbot.ItemGroupsTest", "dev.twrbot.GatherTest"):
        run_args.write_text("\n".join(["-cp", quote(str(tests) + os.pathsep + test_cp), test]), encoding="utf-8")
        subprocess.run([jdk("java"), "@" + str(run_args)], check=True)
    jar = dist / "twrbot-0.10.0.jar"
    with zipfile.ZipFile(jar, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\n\r\n")
        z.write(ROOT / "LICENSE", "META-INF/LICENSE")
        for base in (classes, ROOT / "src/main/resources"):
            for p in sorted(base.rglob("*")):
                if p.is_file():
                    z.write(p, p.relative_to(base).as_posix())
    with zipfile.ZipFile(jar) as z:
        if z.testzip() is not None or "dev/twrbot/TwrBot.class" not in z.namelist():
            raise SystemExit("Invalid output jar")
    print(f"Built {jar} ({jar.stat().st_size} bytes). No game files changed.")


if __name__ == "__main__":
    main()












