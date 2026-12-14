#!/usr/bin/env python3
"""Exact-artifact disposable Paper native AV crafter probe.

No installed player worlds, offline profiles, shop data or production credentials
are used. An instantiated real BlockMenu is NOT persisted ownership evidence.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import time
import zipfile

HERE = Path(__file__).resolve().parent
MARKER = "AV_NATIVE_CRAFTER_PASS"
BAD = re.compile(
    r"(?m)^\[[^\r\n]*(?: ERROR| SEVERE| FATAL)\]:|"
    r"Accessing poi chunk off-main|"
    r"NoClassDefFoundError|NoSuchMethodError|UnsupportedClassVersionError|"
    r"Thread failed main thread check|Cannot access entity state asynchronously|"
    r"AV_NATIVE_CRAFTER_FAIL|Watchdog Thread|java\.lang\.VerifyError"
)
CORE_SHA = "ec48267d9911fbfe3c67f17cb861f9ca3ea03f5befbba5453e89ad01dd781469"
AV_SOURCE = "2cc315f1c19035d422b677d520cffca2b69c8d11"


def require(condition: bool, message: str) -> None:
    if not condition:
        raise RuntimeError(message)


def sha256(path: Path) -> str:
    require(path.is_file() and not path.is_symlink(), "Missing or unsafe fixture file: " + str(path))
    return hashlib.sha256(path.read_bytes()).hexdigest()


def boot(root: Path, java: Path, label: str, run_probe: bool) -> None:
    path = root / ("console-" + label + ".log")
    with path.open("w", encoding="utf-8") as logfile:
        proc = subprocess.Popen(
            [str(java), "-Xms256M", "-Xmx1536M", "-Dterminal.jline=false",
             "-Dterminal.ansi=false", "-DcentralRepository=https://repo.maven.apache.org/maven2/",
             "-jar", "server.jar", "--nogui"],
            cwd=root, stdin=subprocess.PIPE, stdout=logfile, stderr=subprocess.STDOUT, text=True)
        try:
            for _ in range(760):
                require(proc.poll() is None, "Paper exited before plugin startup on " + label)
                if "Done (" in path.read_text(encoding="utf-8", errors="replace"):
                    break
                time.sleep(0.25)
            else:
                raise TimeoutError("Paper did not start on " + label)
            time.sleep(1.5)
            require(proc.stdin is not None, "Server console not writable")
            if run_probe:
                proc.stdin.write("avnativeprobe\n")
                proc.stdin.flush()
                proof = root / "plugins/AVCrafterNativeProbe"
                for _ in range(600):
                    if (proof / "fail.txt").exists():
                        raise RuntimeError("Native AV plugin rejected case: "
                                           + (proof / "fail.txt").read_text(encoding="utf-8"))
                    if (proof / "pass.txt").exists():
                        break
                    require(proc.poll() is None, "Paper exited before native PASS")
                    time.sleep(0.25)
                else:
                    raise TimeoutError("Native AV probe never produced PASS")
            proc.stdin.write("stop\n")
            proc.stdin.flush()
            proc.wait(timeout=85)
            require(proc.returncode == 0, "Paper stop exit nonzero on " + label)
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait(timeout=15)
    text = path.read_text(encoding="utf-8", errors="replace")
    require(BAD.search(text) is None, "Completed native log contains a fatal/POI error: " + label)
    for name in ("Slimefun", "AlchimiaVitae", "AVCrafterNativeProbe"):
        require(text.count("Enabling " + name + " v") == 1,
                "Wrong native plugin enable count for " + name + ": " + label)
        require(text.count("Disabling " + name + " v") == 1,
                "Wrong native plugin disable count for " + name + ": " + label)
    require(text.count("AV_NATIVE_CRAFTER_ENABLED") == 1
            and text.count("AV_NATIVE_CRAFTER_DISABLED") == 1,
            "Probe lifecycle not exactly once per native boot: " + label)
    require(text.count(MARKER) == (1 if run_probe else 0),
            "Wrong successful outcome marker count: " + label)
    require("Stopping server" in text, "Native server did not log clean stop: " + label)


def compile_probe(root: Path, javac: Path, jar: Path, core: Path, addon: Path) -> Path:
    classes = root / "probe-classes"
    classes.mkdir()
    libraries = sorted((root / "libraries").rglob("*.jar"))
    require(bool(libraries), "Paper --version did not provision native compilation dependencies")
    sources = HERE / "AVCrafterNativeProbe.java"
    compiler = [str(javac), "--release", "21", "-encoding", "UTF-8",
                "-cp", ":".join([str(core.resolve()), str(addon.resolve()), *map(str, libraries)]),
                "-d", str(classes), str(sources)]
    with (root / "probe-compile.log").open("w", encoding="utf-8") as stream:
        result = subprocess.run(compiler, stdout=stream, stderr=subprocess.STDOUT, timeout=120)
    require(result.returncode == 0, "Actual native AV probe Java compilation failed")
    shutil.copyfile(HERE / "plugin.yml", classes / "plugin.yml")
    plugin_dir = root / "plugins"
    plugin_dir.mkdir()
    target = plugin_dir / "AVCrafterNativeProbe.jar"
    subprocess.run([str(jar), "cf", str(target), "-C", str(classes), "."], check=True, timeout=30)
    with zipfile.ZipFile(target) as arc:
        require(arc.testzip() is None, "Probe JAR CRC failed")
        require(arc.read("plugin.yml") == (HERE / "plugin.yml").read_bytes(),
                "Packaged descriptor changed")
        require("me/apeiros/alchimiavitae/probe/AVCrafterNativeProbe.class" in arc.namelist(),
                "Probe JAR missing actual registered class")
    return target


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__)
    for arg in ("server-jar", "core", "addon", "java-home", "work-dir"):
        p.add_argument("--" + arg, type=Path, required=True)
    p.add_argument("--server-sha256", required=True)
    p.add_argument("--source-commit", required=True)
    a = p.parse_args()

    require(a.source_commit == AV_SOURCE, "Unreviewed addon source for this native receipt")
    require(sha256(a.server_jar) == a.server_sha256, "Paper binary digest mismatch")
    require(sha256(a.core) == CORE_SHA, "Core JAR is not exact v84 runtime qualified binary")
    core_hash = sha256(a.core)
    addon_hash = sha256(a.addon)
    source_hash = sha256(HERE / "AVCrafterNativeProbe.java")
    with zipfile.ZipFile(a.addon) as arc:
        require(arc.testzip() is None and "plugin.yml" in arc.namelist(),
                "AV addon JAR failed integrity or descriptor check")
        descriptor = arc.read("plugin.yml").decode("utf-8")
        require("name: AlchimiaVitae" in descriptor and "version: 1.0.8" in descriptor,
                "Not the expected candidate AV plugin descriptor")

    root = a.work_dir.resolve()
    root.mkdir(parents=True, exist_ok=False)
    shutil.copyfile(a.server_jar, root / "server.jar")
    java = a.java_home.resolve() / "bin/java"
    javac = a.java_home.resolve() / "bin/javac"
    jar = a.java_home.resolve() / "bin/jar"
    require(all(x.is_file() for x in (java, javac, jar)), "Native JDK 25 tools missing")
    with (root / "bootstrap.log").open("w", encoding="utf-8") as stdout:
        subprocess.run([str(java), "-jar", "server.jar", "--version"],
                       cwd=root, stdout=stdout, stderr=subprocess.STDOUT,
                       timeout=240, check=True)
    probe = compile_probe(root, javac, jar, a.core, a.addon)
    shutil.copyfile(a.core, root / "plugins/Slimefun-Legacy.jar")
    shutil.copyfile(a.addon, root / "plugins/SF_AlchimiaVitae.jar")
    (root / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (root / "server.properties").write_text(
        "online-mode=false\nserver-ip=127.0.0.1\nserver-port=0\n"
        "level-name=av-native-disposable\nlevel-type=minecraft:flat\n"
        "generate-structures=false\nview-distance=2\nsimulation-distance=2\n"
        "spawn-protection=0\npause-when-empty-seconds=-1\nmax-players=1\n"
        "allow-nether=false\ngenerator-settings="
        + json.dumps({"biome": "minecraft:plains", "features": False, "lakes": False,
                      "layers": [{"block": "minecraft:bedrock", "height": 1},
                                 {"block": "minecraft:dirt", "height": 2},
                                 {"block": "minecraft:grass_block", "height": 1}]},
                     separators=(",", ":")) + "\n",
        encoding="utf-8")
    metrics = root / "plugins/bStats"
    metrics.mkdir(parents=True, exist_ok=True)
    (metrics / "config.yml").write_text("enabled: false\n", encoding="utf-8")
    (root / "bukkit.yml").write_text("settings:\n  allow-end: false\n", encoding="utf-8")

    boot(root, java, "craft", True)
    proof_file = root / "plugins/AVCrafterNativeProbe/pass.txt"
    proof = proof_file.read_text(encoding="utf-8")
    required = {
        "status=PASS", "scope=synthetic_native_loaded_menu_no_persistence",
        "core=4.1.84", "addon=1.0.8", "canonical=COMPRESSED_CARBON",
        "invalid_recipe_consumed=0", "normal_result=1", "fallback_result=1",
        "canonical_outputs=5", "COMPRESSED_CARBON=1", "STEEL_INGOT=8", "DAMASCUS_STEEL_INGOT=8",
        "HARDENED_METAL_INGOT=2", "REINFORCED_ALLOY_INGOT=2"
    }
    require(required.issubset(set(proof.splitlines())), "Native plugin receipt missing exact conservation markers")
    require(re.fullmatch(r"checks=[1-9]\d*", proof.splitlines()[-1]) is not None,
            "Native assertion counter absent")
    boot(root, java, "restart", False)
    require(sha256(probe) == sha256(root / "plugins/AVCrafterNativeProbe.jar")
            and sha256(a.core) == core_hash and sha256(a.addon) == addon_hash
            and sha256(HERE / "AVCrafterNativeProbe.java") == source_hash,
            "Inputs or compiled probe changed during native execution")
    result = {
        "schema": 1, "status": "PASS", "source_commit": AV_SOURCE,
        "core_sha256": core_hash, "addon_sha256": addon_hash,
        "paper_sha256": a.server_sha256, "probe_sha256": sha256(probe),
        "probe_source_sha256": source_hash,
        "scope": "registered_divine_altar_synthetic_loaded_blockmenu_two_clean_boots",
        "persistence_qualified": False,
        "quickshop_qualified": False, "production_qualified": False,
        "native_cases": ["invalid_recipe_no_consume", "compressed_carbon_1",
                         "steel_ingot_8", "damascus_steel_ingot_8",
                         "hardened_metal_ingot_2", "reinforced_alloy_ingot_2",
                         "no_second_output", "full_output_fallback", "two_clean_boots"],
        "assertions": int(proof.splitlines()[-1].split("=")[1]),
        "log_sha256": {label: sha256(root / ("console-" + label + ".log"))
                       for label in ("craft", "restart")}
    }
    (root / "verification.json").write_text(json.dumps(result, sort_keys=True, indent=2) + "\n",
                                             encoding="utf-8")
    print(json.dumps(result, sort_keys=True))


if __name__ == "__main__":
    main()
