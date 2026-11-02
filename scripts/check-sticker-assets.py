#!/usr/bin/env python3
"""Verify bundled sticker pixels with the production cutout code on the host JVM."""
from pathlib import Path
import argparse
import os
import re
import subprocess

root = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--preview', help='Optional PNG contact sheet, rendered without Android')
args = parser.parse_args()
version = re.search(r'id\("org.jetbrains.kotlin.android"\) version "([^"]+)"',
                    (root / 'build.gradle.kts').read_text()).group(1)
cache = Path(os.environ.get('GRADLE_USER_HOME', str(Path.home() / '.gradle')))
stdlib = next((cache / 'caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib' / version).glob('*/*.jar'))
classes = root / 'app/build/tmp/kotlin-classes/debug'
if not classes.is_dir():
    raise SystemExit('Compile the app sources first with ./gradlew compileDebugKotlin')
command = ['java', '-Djava.awt.headless=true', '--class-path', os.pathsep.join((str(classes), str(stdlib))),
           str(root / 'scripts/CheckStickerAssets.java'), str(root / 'app/src/main/assets')]
if args.preview:
    command.append(str((root / args.preview).resolve()))
subprocess.run(command, check=True)
