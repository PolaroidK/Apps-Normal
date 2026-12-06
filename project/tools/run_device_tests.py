"""Gemeinsamer Baustein für Gerätetests (Prüfstufe 4) aller Bereiche.

Baut App und Test-APK eines Bereichs, startet einen isolierten Emulator ohne
Fenster, installiert beide APKs und führt alle Gerätetests aus
app/src/androidTest aus. Paketkennung, Testpaket und Runner liest das Werkzeug aus
den gebauten APKs beziehungsweise vom Gerät. Ausgenommen ist nur das Paket der
Store-Aufnahmen (<paketkennung>.screenshots), das captureStoreScreenshots bedient.
Besitzt der Bereich Firebase-Emulatoren in firebase.json und installierte
Regeltest-Abhängigkeiten, laufen die Gerätetests innerhalb dieser lokalen
Emulatoren (Projekt demo-<bereich>) mit dem Argument firebaseEmulators=true.
Besitzt firebase/tests/package.json das Skript test:device:prepare, legt es
vor den Gerätetests synthetische Testdaten in diesen Emulatoren an.

Lokal (verbindlicher Handy-Emulator, Port 5582):
    python -B project/tools/run_device_tests.py --area <bereich> --avd Galaxy_S25_Ultra
CI (AVD aus Systemabbild anlegen):
    python3 -B project/tools/run_device_tests.py --area <bereich> --system-image "system-images;android-35;google_apis;x86_64"
"""
import argparse
import json
import os
from pathlib import Path
import re
import shlex
import shutil
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[2]
WINDOWS = os.name == 'nt'
SUFFIX = '.exe' if WINDOWS else ''


def sdk_path():
    value = os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT')
    if not value or not Path(value).is_dir():
        raise RuntimeError('ANDROID_HOME oder ANDROID_SDK_ROOT muss auf ein Android-SDK zeigen.')
    return Path(value)


def run(command, **kwargs):
    kwargs.setdefault('check', True)
    return subprocess.run([str(part) for part in command], **kwargs)


def area_root(area):
    if not re.fullmatch(r'[a-z0-9]+(?:-[a-z0-9]+)*', area) or not (ROOT / 'project' / area / 'app').is_dir():
        raise RuntimeError(f'Unbekannter Android-Bereich: {area}')
    return ROOT / 'project' / area


def firebase_services(area):
    config = area_root(area) / 'firebase.json'
    if not config.exists():
        return []
    emulators = json.loads(config.read_text(encoding='utf-8')).get('emulators') or {}
    return [name for name in ('auth', 'firestore', 'storage') if name in emulators]


def firebase_binary(area):
    path = area_root(area) / 'firebase/tests/node_modules/.bin' / ('firebase.cmd' if WINDOWS else 'firebase')
    return path if path.exists() else None


def prepare_firebase(area):
    """Führt den optionalen Vorbereitungshaken test:device:prepare in den laufenden Emulatoren aus."""
    tests = area_root(area) / 'firebase/tests'
    scripts = json.loads((tests / 'package.json').read_text(encoding='utf-8')).get('scripts') or {}
    if 'test:device:prepare' in scripts:
        npm = ['cmd.exe', '/d', '/c', 'npm'] if WINDOWS else ['npm']
        run([*npm, 'run', 'test:device:prepare'], cwd=tests)


def build_apks(area):
    base = area_root(area)
    gradle = [str(base / 'gradlew.bat')] if WINDOWS else ['bash', str(base / 'gradlew')]
    run([*gradle, '-p', base, '--no-daemon', ':app:assembleDebug', ':app:assembleDebugAndroidTest'], cwd=ROOT)
    outputs = ROOT / 'build' / area / 'app/outputs/apk'
    app, tests = outputs / 'debug/app-debug.apk', outputs / 'androidTest/debug/app-debug-androidTest.apk'
    for path in (app, tests):
        if not path.exists():
            raise RuntimeError(f'APK fehlt: {path.relative_to(ROOT)}')
    return app, tests


def create_avd(sdk, area, image):
    manager = sdk / 'cmdline-tools/latest/bin' / ('avdmanager.bat' if WINDOWS else 'avdmanager')
    name = f'device-check-{area}'
    # avdmanager und Emulator suchen AVDs je nach Version an verschiedenen Orten (~/.android, ~/.config/.android);
    # ein gemeinsamer, ausdrücklicher Ort gilt für beide Kindprozesse. Nur für das hier angelegte AVD.
    home = ROOT / 'build' / area / 'avd'
    home.mkdir(parents=True, exist_ok=True)
    os.environ['ANDROID_AVD_HOME'] = str(home)
    run([manager, 'create', 'avd', '--force', '--name', name, '--package', image, '--device', 'pixel_6'],
        input='no\n', text=True, capture_output=True)
    return name


def start_emulator(sdk, avd, port, logs):
    adb = sdk / 'platform-tools' / ('adb' + SUFFIX)
    serial = f'emulator-{port}'
    if serial in run([adb, 'devices'], capture_output=True, text=True).stdout:
        raise RuntimeError(f'Der Emulator-Port {port} ist bereits belegt.')
    log = (logs / 'emulator.log').open('w', encoding='utf-8')
    process = subprocess.Popen(
        [str(sdk / 'emulator' / ('emulator' + SUFFIX)), '-avd', avd, '-read-only', '-no-window', '-no-audio',
         '-no-snapshot', '-no-boot-anim', '-memory', '4096', '-port', str(port), '-gpu', 'swiftshader_indirect'],
        stdout=log, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW if WINDOWS else 0)
    deadline = time.monotonic() + 420
    while time.monotonic() < deadline:
        if process.poll() is not None:
            log.close()
            # In der CI verschwindet emulator.log mit dem Lauf; das Ende gehört in die Fehlermeldung.
            tail = (logs / 'emulator.log').read_text(encoding='utf-8', errors='replace').splitlines()[-30:]
            raise RuntimeError('Der isolierte Emulator wurde vorzeitig beendet; Ende von emulator.log:\n' + '\n'.join(tail))
        booted = run([adb, '-s', serial, 'shell', 'getprop', 'sys.boot_completed'],
                     capture_output=True, text=True, check=False).stdout.strip()
        if booted == '1':
            for setting in ('window_animation_scale', 'transition_animation_scale', 'animator_duration_scale'):
                run([adb, '-s', serial, 'shell', 'settings', 'put', 'global', setting, '0'], capture_output=True)
            # Nach dem Kaltstart laufen noch Systemdienste an; ohne Pause beendet der
            # Low-Memory-Killer sonst die frisch gestartete App unter Test.
            time.sleep(45)
            return process, serial
        time.sleep(5)
    process.kill()
    raise RuntimeError('Der Emulator hat innerhalb von sieben Minuten nicht gestartet.')


def package_name(sdk, apk):
    """Paketkennung aus der gebauten APK, nicht aus Annahmen über den Bereichsnamen."""
    tools = sorted((sdk / 'build-tools').glob('*/aapt2' + SUFFIX), key=lambda path: [
        int(part) if part.isdigit() else 0 for part in re.split(r'[.-]', path.parent.name)])
    if not tools:
        raise RuntimeError('aapt2 fehlt in den Android-Build-Tools.')
    name = run([tools[-1], 'dump', 'packagename', apk], capture_output=True, text=True).stdout.strip()
    if not re.fullmatch(r'[A-Za-z][\w]*(?:\.[A-Za-z][\w]*)+', name):
        raise RuntimeError(f'Paketkennung von {Path(apk).name} nicht lesbar.')
    return name


def instrumentations(adb, serial, package):
    """Auf dem Gerät angemeldete Instrumentierungen für das Paket als Testpaket/Runner."""
    listing = run([adb, '-s', serial, 'shell', 'pm', 'list', 'instrumentation'],
                  capture_output=True, text=True, check=False).stdout
    return re.findall(r'^instrumentation:(\S+/\S+) \(target=' + re.escape(package) + r'\)\s*$', listing, re.M)


def instrument(sdk, area, serial, apks, logs, firebase, test_cases=None):
    adb = sdk / 'platform-tools' / ('adb' + SUFFIX)
    package = package_name(sdk, apks[0])
    # Der Emulator läuft mit -read-only; vorhandene Stände (etwa ein älterer Build mit
    # höherem versionCode) werden deshalb gefahrlos entfernt, statt die Installation zu blockieren.
    for installed in [package, *(entry.split('/')[0] for entry in instrumentations(adb, serial, package))]:
        run([adb, '-s', serial, 'uninstall', installed], capture_output=True, check=False)
    # -g erteilt die erklärten Laufzeitberechtigungen, etwa ACCESS_LOCAL_NETWORK, ohne die
    # Apps ab Android 17 die lokalen Firebase-Emulatoren unter 10.0.2.2 nicht erreichen.
    for apk in apks:
        result = run([adb, '-s', serial, 'install', '-r', '-t', '-g', apk], capture_output=True, text=True, check=False)
        if result.returncode:
            raise RuntimeError(f'Installation von {Path(apk).name} fehlgeschlagen: {(result.stdout + result.stderr).strip()}')
    runners = instrumentations(adb, serial, package)
    if len(runners) != 1:
        raise RuntimeError(f'Für {package} ist nicht genau eine Instrumentierung installiert: {runners}')
    run([adb, '-s', serial, 'logcat', '-c'], capture_output=True, check=False)
    command = [adb, '-s', serial, 'shell', 'am', 'instrument', '-w', '-r',
               '-e', 'notPackage', f'{package}.screenshots']
    if firebase:
        command += ['-e', 'firebaseEmulators', 'true']
    if test_cases:
        command += ['-e', 'class', test_cases]
    result = run([*command, runners[0]],
                 capture_output=True, text=True, encoding='utf-8', errors='replace', timeout=1800, check=False)
    (logs / 'instrumentation.log').write_text(result.stdout + result.stderr, encoding='utf-8')
    logcat = run([adb, '-s', serial, 'logcat', '-d'], capture_output=True, text=True, encoding='utf-8',
                 errors='replace', check=False)
    (logs / 'logcat.log').write_text(logcat.stdout, encoding='utf-8')
    print(result.stdout[-4000:])
    if result.returncode:
        raise RuntimeError(f'Gerätetestprozess endete mit Code {result.returncode}: {result.stderr[-2000:]}\nGeräteausgabe: {result.stdout[-4000:]}\nLogcat-Ende: {logcat.stdout[-4000:]}')
    # am instrument endet auch bei fehlgeschlagenen Tests mit 0; maßgeblich ist der Bericht.
    result_count = re.search(r'OK \(([1-9][0-9]*) tests?\)', result.stdout)
    expected = len(test_cases.split(',')) if test_cases and all('#' in case for case in test_cases.split(',')) else None
    if not result_count or (expected is not None and int(result_count.group(1)) != expected) or 'INSTRUMENTATION_CODE: -1' not in result.stdout or re.search(
            r'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_STATUS_CODE: -2|Process crashed', result.stdout):
        raise RuntimeError('Gerätetests fehlgeschlagen; siehe instrumentation.log und logcat.log.')


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--area', required=True)
    parser.add_argument('--test-cases', help='kurze Abnahmefälle als kommagetrennte Klassen oder Klassenmethoden')
    source = parser.add_mutually_exclusive_group(required=True)
    source.add_argument('--avd', help='vorhandenes AVD (lokal)')
    source.add_argument('--system-image', help='Systemabbild, aus dem ein AVD angelegt wird (CI)')
    # 5582 ist der feste Port des verbindlichen Handy-Emulators Galaxy_S25_Ultra.
    parser.add_argument('--port', type=int, default=5582)
    parser.add_argument('--inside-firebase', action='store_true', help=argparse.SUPPRESS)
    args = parser.parse_args()
    if args.test_cases and not all(re.fullmatch(r'[A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)+(?:#[A-Za-z_$][\w$]*)?', case) for case in args.test_cases.split(',')):
        raise RuntimeError('Ungültiger Name eines Geräteabnahmefalls.')
    if args.port % 2 or not 5554 <= args.port <= 5682:
        raise RuntimeError('Der Emulator-Port muss gerade sein und zwischen 5554 und 5682 liegen.')

    services, binary = firebase_services(args.area), firebase_binary(args.area)
    if args.test_cases and not services and (area_root(args.area) / 'app/google-services.json').exists():
        raise RuntimeError('Für die Geräteabnahme ohne Firebase-Emulatoren muss ein Checkout ohne persönliche Firebase-Konfiguration verwendet werden.')
    if services and not args.inside_firebase:
        if binary is None:
            raise RuntimeError(f'Firebase-Emulatoren benötigt: zuerst npm ci --engine-strict in project/{args.area}/firebase/tests.')
        # Sich selbst innerhalb der lokalen Firebase-Emulatoren erneut starten.
        # emulators:exec übergibt den Befehl der Shell; Systemabbilder enthalten „;“ und brauchen deren Quoting.
        command = [sys.executable, '-B', __file__, *sys.argv[1:], '--inside-firebase']
        inner = subprocess.list2cmdline(command) if WINDOWS else shlex.join(command)
        environment = dict(os.environ)
        if environment.get('JAVA_HOME'):
            # Die Firebase-Emulatoren brauchen das JDK aus JAVA_HOME, nicht ein älteres Java im PATH.
            environment['PATH'] = str(Path(environment['JAVA_HOME']) / 'bin') + os.pathsep + environment['PATH']
        result = run([binary, 'emulators:exec', '--config', area_root(args.area) / 'firebase.json',
                      '--only', ','.join(services), '--project', f'demo-{args.area}', inner],
                     cwd=area_root(args.area) / 'firebase/tests', env=environment, check=False)
        return result.returncode

    if services:
        prepare_firebase(args.area)
    sdk = sdk_path()
    logs = ROOT / 'build' / args.area / 'device-tests'
    logs.mkdir(parents=True, exist_ok=True)
    apks = build_apks(args.area)
    avd = args.avd or create_avd(sdk, args.area, args.system_image)
    process, serial = start_emulator(sdk, avd, args.port, logs)
    try:
        instrument(sdk, args.area, serial, apks, logs, bool(services), args.test_cases)
    finally:
        run([sdk / 'platform-tools' / ('adb' + SUFFIX), '-s', serial, 'emu', 'kill'], check=False,
            capture_output=True)
        try:
            process.wait(timeout=60)
        except subprocess.TimeoutExpired:
            process.kill()
    print(f'Gerätetests {args.area}: bestanden.')
    return 0


if __name__ == '__main__':
    try:
        sys.exit(main())
    except (RuntimeError, subprocess.CalledProcessError) as error:
        print(f'FEHLER: {error}', file=sys.stderr)
        sys.exit(1)
