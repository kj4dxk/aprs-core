#!/usr/bin/env python3
"""Generate native PNG derivatives or verify the shared APRS artwork (stdlib check)."""
import argparse
import hashlib
import json
from pathlib import Path
import struct

ROOT = Path(__file__).resolve().parents[1] / 'assets' / 'aprs-symbols'
SIZE = 96  # 32 pt at 3x; desktop/Android continue rendering the original SVGs.

def digest(data):
    return hashlib.sha256(data).hexdigest()

def run(generate=False):
    expected = {f'{table}/{code:x}.svg' for table in ('primary', 'alternate') for code in range(33, 127)}
    actual = {str(p.relative_to(ROOT)).replace('\\', '/') for table in ('primary', 'alternate') for p in (ROOT / table).glob('*.svg')}
    if actual != expected:
        raise ValueError('The two complete 94-symbol SVG tables are required')
    manifest = {}
    if generate:
        import cairosvg  # Tools-only dependency: pip install CairoSVG==2.8.2
    for name in sorted(expected):
        svg = (ROOT / name).read_bytes().replace(b'\r\n', b'\n')
        png_path = ROOT / 'png' / name.replace('.svg', '.png')
        if generate:
            png_path.parent.mkdir(parents=True, exist_ok=True)
            png_path.write_bytes(cairosvg.svg2png(bytestring=svg, output_width=SIZE, output_height=SIZE))
        png = png_path.read_bytes()
        if png[:8] != b'\x89PNG\r\n\x1a\n' or struct.unpack('>II', png[16:24]) != (SIZE, SIZE):
            raise ValueError(f'Invalid PNG derivative: {name}')
        manifest[name] = {'svg_sha256': digest(svg), 'png_sha256': digest(png)}
    actual_png = {str(p.relative_to(ROOT / 'png')).replace('\\', '/').replace('.png', '.svg') for p in (ROOT / 'png').rglob('*.png')}
    if actual_png != expected:
        raise ValueError('PNG derivatives do not match the SVG tables')
    target = ROOT / 'manifest.json'
    content = {'schema': 1, 'png_pixels': SIZE, 'symbols': manifest}
    if generate:
        target.write_text(json.dumps(content, indent=2, sort_keys=True) + '\n', encoding='utf-8')
    elif json.loads(target.read_text(encoding='utf-8')) != content:
        raise ValueError('Artwork changed: regenerate the PNG derivatives and manifest')
    print(f'Verified {len(manifest)} SVGs and {len(manifest)} PNG derivatives')

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--generate', action='store_true')
    run(parser.parse_args().generate)
