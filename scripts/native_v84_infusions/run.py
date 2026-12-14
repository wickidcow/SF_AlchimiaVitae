#!/usr/bin/env python3
"""Exact-core four-boot isolated Paper infusion and post-ack SIGKILL recovery gate."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import sqlite3
import subprocess
import time
import zipfile

FLAT_WORLD_SETTINGS = json.dumps({
    "biome": "minecraft:plains",
    "layers": [
        {"block": "minecraft:bedrock", "height": 1},
        {"block": "minecraft:dirt", "height": 2},
        {"block": "minecraft:grass_block", "height": 1},
    ],
    "features": False,
    "lakes": False,
    "structure_overrides": [],
}, separators=(",", ":"))
EXPECTED_MAP_SHA256 = "b7f8a5c3fc7ff2d1f377c84c4d7792301fbc0dde313dc28da0a93abcdf01972c"


def checked_jar(path, expected_map=False):
    if path.is_symlink() or not path.is_file() or not path.stat().st_size:
        raise AssertionError("Missing or linked native JAR: " + str(path))
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        if len(names) != len(set(names)) or archive.testzip() is not None:
            raise AssertionError("Invalid native JAR structure: " + str(path))
        if "plugin.yml" not in names:
            raise AssertionError("Missing native plugin descriptor")
        if expected_map:
            digest = hashlib.sha256(archive.read("item-models.yml")).hexdigest()
            if digest != EXPECTED_MAP_SHA256:
                raise AssertionError("Wrong bundled 2596-entry v84 model map")
    return hashlib.sha256(path.read_bytes()).hexdigest()


def execute(command, directory, log, timeout):
    with log.open("w") as output:
        process = subprocess.Popen(command, cwd=directory, stdin=subprocess.DEVNULL,
                                   stdout=output, stderr=subprocess.STDOUT)
        try:
            code = process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            process.terminate()
            try:
                process.wait(timeout=20)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait(timeout=20)
            raise RuntimeError("Disposable Paper server exceeded native timeout")
    if code != 0:
        print("\n".join(log.read_text(errors="replace").splitlines()[-100:]))
        raise RuntimeError("Native Paper server exited with status " + str(code))


def ensure_log_clean(log, expected_phase):
    content = log.read_text(encoding="utf-8", errors="replace")
    for line in content.splitlines():
        if ("[ERROR]" in line or "[SEVERE]" in line or
                "Exception thrown" in line or "Watchdog" in line or
                "No key layers in MapLike" in line or "Accessing poi chunk off-main" in line):
            raise AssertionError("Unexpected native Paper error in " + expected_phase + ": " + line[:320])
    if "Stopping server" not in content:
        raise AssertionError("Missing clean Paper shutdown marker in " + expected_phase)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("runtime", "paper-source", "core", "av", "java-home", "kotlin-stdlib", "kotlin-reflect"):
        parser.add_argument("--" + name, type=Path, required=True)
    parser.add_argument("--timeout", type=int, default=240)
    args = parser.parse_args()
    paths = {k: getattr(args, k.replace("-", "_")).resolve() for k in
             ("paper-source", "core", "av", "java-home", "kotlin-stdlib", "kotlin-reflect")}
    root = args.runtime.resolve()
    if root.exists() and any(root.iterdir()):
        parser.error("Native AV fixture requires a fresh empty disposable runtime")
    root.mkdir(parents=True, exist_ok=True)
    for name in ("server.jar", "libraries", "versions", "cache"):
        src = paths["paper-source"] / name
        if src.is_dir():
            shutil.copytree(src, root / name)
        elif src.is_file():
            shutil.copy2(src, root / name)
        elif name == "server.jar":
            parser.error("No checked Paper server cache")
    for name in ("kotlin-stdlib", "kotlin-reflect"):
        dest = root / "libraries/org/jetbrains/kotlin" / name / "2.3.21" / (name + "-2.3.21.jar")
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(paths[name], dest)
    plugins = root / "plugins"
    plugins.mkdir()
    shutil.copy2(paths["core"], plugins / "Slimefun.jar")
    shutil.copy2(paths["av"], plugins / "AlchimiaVitae.jar")
    core_data = plugins / "Slimefun"
    core_data.mkdir()
    (core_data / "configSFLAddons.yml").write_text(
        "resource-pack:\n  enabled: false\n  ownership-mode: external\n")
    (root / "eula.txt").write_text("eula=true\n")
    (root / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nenforce-secure-profile=false\n"
        "level-type=minecraft:flat\n"
        f"generator-settings={FLAT_WORLD_SETTINGS}\n"
        "generate-structures=false\nview-distance=2\nsimulation-distance=2\n"
        "spawn-protection=0\nmax-tick-time=120000\nenable-rcon=false\nenable-query=false\n")
    classes = root / "probe-classes"
    classes.mkdir()
    source = Path(__file__).with_name("NativeAVInfusionProbe.java").resolve()
    cp = list((root / "libraries").rglob("*.jar")) + [
        paths["core"], paths["av"], paths["kotlin-stdlib"]]
    flags = ["--release", "21", "-cp", os.pathsep.join(str(path) for path in cp),
             "-d", str(classes), str(source)]
    argsfile = root / "javac.args"
    argsfile.write_text("\n".join(json.dumps(x) for x in flags))
    subprocess.run([str(paths["java-home"] / "bin/javac"), "@" + str(argsfile)], check=True)
    with zipfile.ZipFile(plugins / "NativeAVInfusionProbe.jar", "w", zipfile.ZIP_DEFLATED) as jar:
        for file in classes.rglob("*.class"):
            jar.write(file, file.relative_to(classes))
        jar.writestr("plugin.yml", "name: NativeAVInfusionProbe\nversion: 1.0\n"
                     "main: verification.NativeAVInfusionProbe\napi-version: '1.21'\n"
                     "depend: [Slimefun, AlchimiaVitae]\n")
    evidence = {name: checked_jar(paths[name], name == "core") for name in ("core", "av")}
    evidence["paper"] = hashlib.sha256((root / "server.jar").read_bytes()).hexdigest()
    evidence["probe_source"] = hashlib.sha256(source.read_bytes()).hexdigest()
    evidence["model_map_sha256"] = EXPECTED_MAP_SHA256
    evidence["phases"] = {}
    for phase in ("seed", "verify", "crash", "recovery"):
        log = root / (phase + ".log")
        results = plugins / "NativeAVInfusionProbe" / ("results-" + phase + ".txt")
        if results.exists():
            raise AssertionError("Refusing stale result before " + phase)
        command = [str(paths["java-home"] / "bin/java"), "-Xms256M", "-Xmx1G",
                   "-XX:ActiveProcessorCount=2", "-Dterminal.jline=false", "-Dterminal.ansi=false",
                   "-Dav.native.probe=disposable", "-Dav.native.phase=" + phase,
                   "-jar", "server.jar", "--nogui"]
        if phase == "crash":
            # Paper is intentionally killed ONLY after the real registered
            # machine has produced its detached output and core inventory save
            # has acknowledged. This does not claim power-loss atomicity before
            # that acknowledgment or during a multi-slot commit.
            ready = plugins / "NativeAVInfusionProbe" / "crash-ready.txt"
            if ready.exists() or ready.is_symlink():
                raise AssertionError("Refusing stale crash acknowledgment")
            with log.open("w") as stream:
                child = subprocess.Popen(command, cwd=root, stdin=subprocess.DEVNULL,
                                         stdout=stream, stderr=subprocess.STDOUT)
                try:
                    deadline = time.monotonic() + args.timeout
                    while time.monotonic() < deadline:
                        if ready.is_file():
                            break
                        if child.poll() is not None:
                            raise RuntimeError("Disposable crash server exited before write acknowledgment")
                        time.sleep(0.025)
                    if not ready.is_file() or ready.is_symlink():
                        raise TimeoutError("Never reached acknowledged immediate-output crash boundary")
                    receipt = ready.read_text()
                    if (receipt.count("PASS crash: immediate paid-for output") != 1
                            or "failures: 0" not in receipt
                            or not (ready.parent / "crash-native.bin").is_file()):
                        raise AssertionError("Invalid crash receipt")
                    child.kill()
                    status = child.wait(timeout=20)
                    if status == 0:
                        raise AssertionError("Disposable native crash JVM returned normal success")
                    evidence["phases"][phase] = receipt
                finally:
                    if child.poll() is None:
                        child.kill()
                        child.wait(timeout=20)
            # Killed processes MUST NOT emit the normal shutdown marker.
            crash_text = log.read_text(encoding="utf-8", errors="replace")
            for line in crash_text.splitlines():
                if any(marker in line for marker in ("[ERROR]", "[SEVERE]", "Exception thrown",
                        "Watchdog", "Accessing poi chunk off-main", "No key layers in MapLike")):
                    raise AssertionError("Unexpected native crash-phase server error: " + line[:320])
            if "Stopping server" in crash_text:
                raise AssertionError("The crash fixture unexpectedly shut down cleanly")
            print(receipt, flush=True)
            continue

        execute(command, root, log, args.timeout)
        ensure_log_clean(log, phase)
        if not results.is_file() or results.is_symlink():
            print("\n".join(log.read_text(errors="replace").splitlines()[-100:]))
            raise AssertionError("No native result for " + phase)
        text = results.read_text()
        if text.count("PASS " + phase + ": native registered AV infusion") != 1 or "failures: 0" not in text:
            raise AssertionError("Invalid native result for " + phase + ": " + text)
        print(text, flush=True)
        evidence["phases"][phase] = text
    database = root / "data-storage/Slimefun/block-storage.db"
    if database.is_file() and not database.is_symlink():
        with sqlite3.connect(database.as_uri() + "?mode=ro", uri=True) as conn:
            conn.execute("PRAGMA query_only=ON")
            if conn.execute("PRAGMA integrity_check").fetchone() != ("ok",):
                raise AssertionError("Post-restart Slimefun database integrity check failed")
            if conn.execute("PRAGMA foreign_key_check").fetchall():
                raise AssertionError("Post-restart Slimefun foreign key check failed")
        evidence["sqlite_integrity"] = "PASS"
    evidence["result"] = "PASS"
    (root / "native-av-evidence.json").write_text(json.dumps(evidence, indent=2) + "\n")
    print("Native exact v84 AV two clean boots and acknowledged post-SIGKILL recovery: PASS", flush=True)


if __name__ == "__main__":
    main()
