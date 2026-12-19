"""Compile a horizontal voxel traversal for each sub-block origin. Run with Python 3."""
from math import pi, sin, cos, inf
from pathlib import Path


def path(cell, ray):
    x, z = (cell % 8 + .5) / 8, (cell // 8 + .5) / 8
    angle = ray * 2 * pi / 152
    dx, dz = sin(angle), -cos(angle)
    sx = 1 / abs(dx) if abs(dx) > 1e-10 else inf
    sz = 1 / abs(dz) if abs(dz) > 1e-10 else inf
    tx = (1-x if dx > 0 else x) * sx
    tz = (1-z if dz > 0 else z) * sz
    steps = []
    while min(tx, tz) <= 8:

        if tx < tz:
            steps.append((round(tx * 6) << 2) | int(dx < 0))
            tx += sx
        else:
            steps.append((round(tz * 6) << 2) | 2 | int(dz < 0))
            tz += sz
    assert 0 < len(steps) <= 16
    packed = sum(step << (8 * i) for i, step in enumerate(steps))
    return f'{len(steps)}, 0x{packed & ((1 << 64)-1):016x}L, 0x{packed >> 64:016x}L'


def generate():
    yield 'package com.zerovisual.lidar;'
    yield 'final class RayProgram {'
    yield '    static final int DIRECTIONS = 152;'
    yield '    static final int GRID = 8;'
    yield '    static final int RADIUS = 8;'
    yield '    static final int UNITS = 6;'
    yield '    private RayProgram() {}'
    yield '    static void run(TerrainScan scan, double x, double z) {'
    yield '        int column = (int)((x - Math.floor(x)) * GRID);'
    yield '        int row = (int)((z - Math.floor(z)) * GRID);'
    yield '        int cell = Math.min(column, GRID - 1) + GRID * Math.min(row, GRID - 1);'
    yield '        switch (cell) {'
    for cell in range(64):
        yield f'            case {cell}: origin{cell}(scan); return;'
    yield '            default: throw new IllegalArgumentException("Invalid origin");'
    yield '        }'
    yield '    }'
    for cell in range(64):
        yield f'    private static void origin{cell}(TerrainScan scan) {{'
        for ray in range(152):
            yield f'        scan.trace({ray}, {path(cell, ray)});'
        yield '        scan.finish();'
        yield '    }'
    yield '}'


if __name__ == '__main__':
    lines = list(generate())
    assert len(lines) == 10000
    target = Path(__file__).parent / 'java/com/zerovisual/lidar/RayProgram.java'
    target.write_bytes(('\n'.join(lines) + '\n').encode())
