"""Repositoryeigene Zusatzprüfung von Apps-Normal zur gemeinsamen Stammprüfung.

Prüft den in repository_rules („Gemeinsame Quellen“) benannten Vertrag: Die gemeinsamen
Android-Plattformwerte in project/gradle/android.versions.toml legen minSdk 35 fest.
Wird von project/tools/check_repository.py geladen, das Finding bereitstellt.
"""
import re

ANDROID_VERSIONS = 'project/gradle/android.versions.toml'
MINIMUM_SDK = '35'


def local_findings(repo):
    if ANDROID_VERSIONS not in repo.file_set:
        return [Finding(('file_catalog', 'project_level'), ANDROID_VERSIONS, f'{ANDROID_VERSIONS} fehlt')]
    values = re.findall(r'(?m)^minSdk\s*=\s*"?([0-9]+)', repo.text(ANDROID_VERSIONS))
    if values != [MINIMUM_SDK]:
        return [Finding(('file_catalog', 'project_level'), ANDROID_VERSIONS, f'{ANDROID_VERSIONS} muss genau minSdk {MINIMUM_SDK} festlegen')]
    return []
