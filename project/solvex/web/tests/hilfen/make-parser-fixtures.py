"""Erzeugt kleine, nicht installierbare Parser-Prüfdateien aus aktuellen Debug-APKs."""
import argparse
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

ROOT = Path(__file__).resolve().parents[5]


def create(source: Path, destination: Path, required: set) -> None:
    if not source.is_file():
        raise FileNotFoundError(f'Debug-APK fehlt: {source}')
    with ZipFile(source) as apk, ZipFile(destination, 'x', compression=ZIP_DEFLATED) as fixture:
        included = set()
        for info in apk.infolist():
            name = info.filename
            if name in {'AndroidManifest.xml', 'resources.arsc'} or name.startswith(('res/', 'assets/')):
                if name in included:
                    raise ValueError(f'Doppelter APK-Eintrag: {name}')
                fixture.writestr(name, apk.read(info))
                included.add(name)
        if not required <= included:
            raise ValueError('Die Debug-APK enthält nicht alle benötigten Parser-Eingaben.')


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output-dir', type=Path, required=True, help='Neues isoliertes Prüfverzeichnis')
    args = parser.parse_args()
    output = args.output_dir.resolve()
    output.mkdir(parents=True, exist_ok=False)
    # Nur die Handy-App trägt Store-Inhalte; Uhr-APKs haben keinen Changelog.
    base = {'AndroidManifest.xml', 'resources.arsc'}
    for name, module, apk, required in [('App', 'app', 'app-debug.apk', base | {'assets/changelog.txt'}), ('Watch', 'wear', 'wear-debug.apk', base)]:
        create(ROOT / 'build' / 'solvex' / module / 'outputs' / 'apk' / 'debug' / apk, output / f'{name}.apk', required)
    print('Nicht installierbare Parser-Fixtures aus aktuellen Debug-APKs erstellt.')


if __name__ == '__main__':
    main()
