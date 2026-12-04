"""Echte Aufnahmen in einem ausdrücklich gebundenen Emulator; niemals ein persönliches Telefon."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
from PIL import Image

NAMES = ["01_start.webp", "02_downloads.webp", "03_player.webp", "04_foto.webp"]


def ui_fingerprint(repository):
    main = repository / "app/src/main"
    paths = [main / "java/de/solvex/instasave/MainActivity.java"]
    # Path-Sortierung berücksichtigt unter Windows die Großschreibung anders als unter Linux.
    # Ein gemeinsamer Schlüssel erhält den bestehenden Bildbezug auf beiden Systemen.
    order = lambda path: tuple(part.casefold() for part in path.relative_to(repository).parts)
    paths += sorted((main / "java/de/solvex/instasave/ui").glob("*.java"), key=order)
    paths += sorted((p for p in (main / "res").rglob("*") if p.is_file()), key=order)
    digest = hashlib.sha256()
    for path in paths:
        digest.update(("project/" + path.relative_to(repository).as_posix()).encode())
        digest.update(path.read_bytes().replace(b"\r\n", b"\n") if path.suffix in {".java", ".xml"} else path.read_bytes())
    return digest.hexdigest()


def validate(directory):
    files = sorted(directory.glob("*.webp"))
    if [p.name for p in files] != NAMES:
        raise ValueError("Der Aufnahmesatz ist unvollständig oder enthält unerwartete Bilder.")
    for path in files:
        with Image.open(path) as image:
            image.load()
            if image.format != "WEBP" or image.width < 720 or image.height <= image.width:
                raise ValueError("Ungültige Aufnahme: " + path.name)
    return files


def promote(candidate, destination, record):
    from send2trash import send2trash
    files = validate(candidate)
    destination.mkdir(parents=True, exist_ok=True)
    old = [*destination.glob("*.webp")]
    if any(p.is_symlink() or p.parent.resolve() != destination.resolve() for p in old):
        raise ValueError("Verknüpfte oder fremde Aufnahmequelle wird nicht ersetzt.")
    if old:
        send2trash([str(p.resolve()) for p in old])
    targets = [(path, destination / path.name) for path in files] + [(candidate / "capture.json", record)]
    for path, target in targets:
        shutil.copy2(path, target)
        if path.read_bytes() != target.read_bytes():
            raise ValueError("Übernahme der Aufnahme fehlgeschlagen.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repository", type=Path, required=True)
    parser.add_argument("--app-apk", type=Path)
    parser.add_argument("--test-apk", type=Path)
    parser.add_argument("--accept", type=Path, help="Bereits visuell geprüften Kandidatensatz übernehmen.")
    parser.add_argument("--review-only", action="store_true")
    args = parser.parse_args()
    root = args.repository.resolve()
    if args.accept:
        candidate = args.accept.resolve()
        if not candidate.is_relative_to(root.parents[1] / "build/instasave"):
            raise ValueError("Kandidatensatz muss im eigenen Build-Verzeichnis liegen.")
        promote(candidate, root / "docs/screenshots/store", root / "contracts/store-screenshots.json")
        print("BESTANDEN: Visuell geprüfter Aufnahmesatz übernommen.")
        return
    serial = os.environ.get("ANDROID_SERIAL", "")
    if not re.fullmatch(r"emulator-\d+", serial):
        raise ValueError("ANDROID_SERIAL muss ausdrücklich auf einen isolierten Emulator zeigen.")
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not sdk:
        raise ValueError("ANDROID_HOME fehlt.")
    adb = Path(sdk) / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb")

    def run(*command, timeout=120):
        process = subprocess.run([str(adb), "-s", serial, *map(str, command)], check=True,
                                 capture_output=True, text=True, encoding="utf-8", timeout=timeout)
        return process.stdout.strip()
    if run("shell", "getprop", "ro.kernel.qemu") != "1":
        raise ValueError("Das ausgewählte Ziel ist kein Emulator.")
    if run("shell", "getprop", "sys.boot_completed") != "1":
        raise ValueError("Der Emulator ist noch nicht vollständig gestartet.")
    if int(run("shell", "getprop", "ro.build.version.sdk")) < 35:
        raise ValueError("Die Aufnahme-Instrumentierung benötigt API 35 oder neuer.")
    if not args.app_apk or not args.test_apk:
        raise ValueError("App- und Test-APK fehlen.")
    package = "de.solvex.instasave.screenshots"
    run("install", "--user", "0", "-r", "-t", args.app_apk)
    run("install", "--user", "0", "-r", "-t", args.test_apk)
    run("shell", "pm", "clear", "--user", "0", package)
    for setting in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        run("shell", "settings", "put", "global", setting, "0")
    run("shell", "settings", "put", "system", "font_scale", "1.0")
    run("shell", "settings", "put", "system", "time_12_24", "24")
    run("shell", "settings", "put", "global", "sysui_demo_allowed", "1")
    run("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "clock",
        "-e", "hhmm", "0941")
    run("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "notifications",
        "-e", "visible", "false")
    report = run("shell", "am", "instrument", "--user", "0", "-w",
                 "de.solvex.instasave.storetest/de.solvex.instasave.testing.StoreScreenshotTest", timeout=240)
    print(report)
    if "store_status=passed" not in report or "INSTRUMENTATION_CODE: -1" not in report:
        raise ValueError("Die App-Instrumentierung ist fehlgeschlagen.")
    work = root.parents[1] / "build/instasave/work/store-capture"
    work.mkdir(parents=True, exist_ok=True)
    candidate = Path(tempfile.mkdtemp(prefix="candidate-", dir=work))
    remote = "/sdcard/Android/data/" + package + "/files/store-capture/"
    for name in NAMES:
        run("pull", remote + name, candidate / name)
    files = validate(candidate)
    metadata = {
        "format": "WEBP_LOSSY", "quality": 90, "synthetic_media": True,
        "emulator_api": run("shell", "getprop", "ro.build.version.sdk"),
        "emulator_image": run("shell", "getprop", "ro.build.fingerprint"),
        "ui_sha256": ui_fingerprint(root),
        "files": {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in files},
    }
    (candidate / "capture.json").write_text(json.dumps(metadata, ensure_ascii=False, indent=2) + "\n",
                                           encoding="utf-8", newline="\n")
    print("Kandidatensatz: " + str(candidate))
    if args.review_only or os.environ.get("STORE_SCREENSHOT_REVIEW_ONLY") == "1":
        print("Aufnahmen vor der Übernahme visuell prüfen; danach --accept verwenden.")
    else:
        promote(candidate, root / "docs/screenshots/store", root / "contracts/store-screenshots.json")
        print("BESTANDEN: Vier echte Emulator-WEBPs mit Qualität 90 übernommen.")


if __name__ == "__main__":
    main()
