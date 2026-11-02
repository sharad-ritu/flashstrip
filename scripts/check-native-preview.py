#!/usr/bin/env python3
"""Keep live frames in CameraX; full retro processing belongs to captured photos."""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
source_root = root / 'app/src/main/java'
patterns = (
    r'\bandroid\.opengl\.',
    r'\bandroid\.graphics\.SurfaceTexture\b',
    r'\bandroidx\.camera\.core\.(CameraEffect|SurfaceProcessor|ImageAnalysis)\b',
    r'\bsetEffects\s*\(',
    r'\bsetImageAnalysisAnalyzer\s*\(',
    r'\bCameraController\.IMAGE_ANALYSIS\b',
)
violations = []
for source in sorted(source_root.rglob('*.kt')):
    for number, line in enumerate(source.read_text().splitlines(), start=1):
        if any(re.search(pattern, line.strip()) for pattern in patterns):
            violations.append(f'{source.relative_to(root)}:{number}: {line.strip()}')

if violations:
    raise SystemExit('Custom live-frame processing is disabled:\n' + '\n'.join(violations))

print('Native preview boundary: no custom surface processors, GL contexts, or image analyzers')
