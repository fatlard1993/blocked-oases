#!/usr/bin/env python3
"""Generate Blocked Oases's mod menu icon: a palm leaning out over a pond
on desert sand, a pair of cocoa pods under its crown.

Drawn on a 32 pixel grid at four screen pixels to a grid pixel, every grid
pixel cut from a vanilla texture (sand, water, jungle log and leaves, cocoa)
at the same place in its tile, tinted as the game tints water and jungle
leaves, never smoothed. A dark rim keeps the silhouette at 32px.

Pure stdlib PNG reader and writer (zlib + struct) so it runs without Pillow.
Deterministic: re-running produces identical bytes. Source pixels are read
straight out of the vanilla Minecraft jar.

Usage: python3 generate_icon.py [path/to/minecraft.jar]
"""

import glob
import math
import os
import struct
import sys
import zipfile
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "src/main/resources/assets/blocked-oases-justfatlard/icon.png")

_JAR = None
def minecraft_version():
    """The version this mod targets, so the icon is cut from the same jar the
    mod is built against rather than whatever happens to be cached."""
    path = os.path.join(HERE, "gradle.properties")
    if not os.path.exists(path):
        return None
    for line in open(path):
        key, sep, value = line.partition("=")
        if sep and key.strip() == "minecraft_version":
            return value.strip()
    return None


def find_jar():
    """Loom caches the remapped Minecraft jars after a build; that is where the
    vanilla art comes from. Override with an argument or $MINECRAFT_JAR."""
    global _JAR
    if _JAR:
        return _JAR
    if len(sys.argv) > 1:
        _JAR = sys.argv[1]
        return _JAR
    if os.environ.get("MINECRAFT_JAR"):
        _JAR = os.environ["MINECRAFT_JAR"]
        return _JAR
    cache = os.path.expanduser("~/.gradle/caches/fabric-loom")
    names = ("minecraft-merged.jar", "minecraft-client.jar")
    found = []
    version = minecraft_version()
    if version:
        for name in names:
            found += glob.glob(os.path.join(cache, version, name))
    if not found:
        for name in names:
            found += glob.glob(os.path.join(cache, "*", name))
    if not found:
        sys.exit("no cached Minecraft jar found: build the mod once, "
                 "or pass a jar path as the first argument")
    _JAR = max(found, key=os.path.getmtime)
    return _JAR


def vanilla(name):
    """Read assets/minecraft/textures/<name> out of the vanilla jar."""
    with zipfile.ZipFile(find_jar()) as jar:
        return decode_png(jar.read("assets/minecraft/textures/" + name))


def decode_png(data):
    """Minimal PNG reader: no interlacing, every colour type and bit depth
    vanilla actually ships. Returns rows of RGBA tuples."""
    pos = 8
    idat = b""
    width = height = depth = ctype = None
    palette = trns = None
    while pos < len(data):
        (length,) = struct.unpack(">I", data[pos:pos + 4])
        tag = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if tag == b"IHDR":
            width, height, depth, ctype, _, _, interlace = struct.unpack(">IIBBBBB", body)
            assert interlace == 0, "interlaced PNG not supported"
        elif tag == b"PLTE":
            palette = body
        elif tag == b"tRNS":
            trns = body
        elif tag == b"IDAT":
            idat += body
        elif tag == b"IEND":
            break

    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    stride = (width * channels * depth + 7) // 8
    step = max(1, (channels * depth) // 8)
    raw = zlib.decompress(idat)
    out = bytearray(stride * height)
    prev = bytearray(stride)
    p = 0
    for y in range(height):
        filt = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if filt == 1:
            for i in range(step, stride):
                line[i] = (line[i] + line[i - step]) & 0xFF
        elif filt == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif filt == 3:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 0xFF
        elif filt == 4:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                b = prev[i]
                c = prev[i - step] if i >= step else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        out[y * stride:(y + 1) * stride] = line
        prev = line

    pixels = []
    if depth < 8:
        per = 8 // depth
        mask = (1 << depth) - 1
        for y in range(height):
            base = y * stride
            row = []
            for x in range(width):
                i = x * channels
                value = (out[base + i // per] >> (8 - depth * (i % per + 1))) & mask
                if ctype == 3:
                    r, g, b = palette[value * 3:value * 3 + 3]
                    a = trns[value] if trns and value < len(trns) else 255
                    row.append((r, g, b, a))
                else:
                    v = value * 255 // mask
                    row.append((v, v, v, 255))
            pixels.append(row)
        return pixels

    for y in range(height):
        base = y * stride
        row = []
        for x in range(width):
            i = base + x * channels
            if ctype == 6:
                row.append(tuple(out[i:i + 4]))
            elif ctype == 2:
                row.append((out[i], out[i + 1], out[i + 2], 255))
            elif ctype == 4:
                row.append((out[i], out[i], out[i], out[i + 1]))
            elif ctype == 0:
                row.append((out[i], out[i], out[i], 255))
            else:
                r, g, b = palette[out[i] * 3:out[i] * 3 + 3]
                a = trns[out[i]] if trns and out[i] < len(trns) else 255
                row.append((r, g, b, a))
        pixels.append(row)
    return pixels


def write_png(path, pixels):
    """pixels: rows of RGBA tuples."""
    height = len(pixels)
    width = len(pixels[0])
    raw = b"".join(b"\x00" + b"".join(bytes(px) for px in row) for row in pixels)

    def chunk(tag, body):
        c = tag + body
        return struct.pack(">I", len(body)) + c + struct.pack(">I", zlib.crc32(c))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)
    print("wrote %s (%dx%d)" % (path, width, height))


def tint(px, c):
    return (px[0] * c[0] // 255, px[1] * c[1] // 255, px[2] * c[2] // 255, px[3])


GRID = 32
SCALE = 4
WATER = (0x3F, 0x76, 0xE4, 255)
JUNGLE = (0x30, 0xBB, 0x0B, 255)
RIM = (40, 28, 12, 255)


def build_icon():
    sand = vanilla("block/sand.png")
    water = vanilla("block/water_still.png")
    log = vanilla("block/jungle_log.png")
    leaves = vanilla("block/jungle_leaves.png")
    cocoa = vanilla("block/cocoa_stage2.png")

    grid = [[None] * GRID for _ in range(GRID)]

    def put(x, y, px):
        if 0 <= x < GRID and 0 <= y < GRID and px[3] > 0:
            grid[y][x] = (px[0], px[1], px[2], 255)

    # The ground: sand in the bottom rows, a pond cut into it.
    for y in range(23, GRID):
        for x in range(GRID):
            put(x, y, sand[y % 16][x % 16])
    for y in range(24, 30):
        for x in range(GRID):
            dx, dy = (x - 12.5) / 10.5, (y - 25.5) / 4.0
            if dx * dx + dy * dy < 1:
                put(x, y, tint(water[y % 16][x % 16], WATER))

    # The trunk: two wide, from the shore leaning back over the pond.
    top = (15.0, 8.0)
    foot = (24.0, 26.0)
    trunk = []
    for i in range(0, 41):
        t = i / 40
        x = foot[0] + (top[0] - foot[0]) * t + math.sin(t * math.pi) * 2.5
        y = foot[1] + (top[1] - foot[1]) * t
        trunk.append((x, y))
    for x, y in trunk:
        for k in (0, 1):
            gx, gy = int(round(x)) + k, int(round(y))
            put(gx, gy, log[gy % 16][(gx * 3) % 16])

    # The crown: fronds arching out from the top and drooping at their ends.
    cx, cy = int(round(trunk[-1][0])), int(round(trunk[-1][1]))
    for angle, length in ((-170, 11), (-140, 9), (-100, 6), (-60, 9), (-15, 11), (25, 7), (160, 7)):
        a = math.radians(angle)
        for i in range(length + 1):
            t = i / length
            x = cx + math.cos(a) * i
            y = cy + math.sin(a) * i + (t * t) * length * 0.55
            for w in range(-1, 1 if t > 0.6 else 2):
                gx, gy = int(round(x)), int(round(y)) + w
                put(gx, gy, tint(leaves[gy % 16][gx % 16], JUNGLE))
    # Cocoa under the crown.
    for i, (px, py) in enumerate(((cx - 2, cy + 2), (cx + 3, cy + 2))):
        for dx in (0, 1):
            for dy in (0, 1, 2):
                put(px + dx, py + dy, cocoa[5 + dy][6 + dx])

    # A dark rim round whatever is drawn, so it holds against any background.
    rimmed = [row[:] for row in grid]
    for y in range(GRID):
        for x in range(GRID):
            if grid[y][x] is None and any(
                    0 <= x + dx < GRID and 0 <= y + dy < GRID and grid[y + dy][x + dx] is not None
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                rimmed[y][x] = RIM

    pixels = []
    for y in range(GRID * SCALE):
        row = []
        for x in range(GRID * SCALE):
            px = rimmed[y // SCALE][x // SCALE]
            row.append(px if px else (0, 0, 0, 0))
        pixels.append(row)
    write_png(OUT, pixels)


if __name__ == "__main__":
    build_icon()
