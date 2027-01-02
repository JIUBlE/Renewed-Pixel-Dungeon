#!/usr/bin/env python3
"""Verify classic source cells and the active item index/crop contract (no dependencies)."""
from pathlib import Path
import csv
import hashlib
import re
import struct
import zlib

ROOT = Path(__file__).resolve().parents[2]
PNG = ROOT / "core/src/main/assets/sprites/items.png"
JAVA = ROOT / "core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/sprites/ItemSpriteSheet.java"
MANIFEST = Path(__file__).with_name("manifest.tsv")


def read_rgba_png(path):
    # The game atlas is a 256x512, noninterlaced 8-bit RGBA PNG.
    data = path.read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", "not a PNG"
    chunks = []
    at = 8
    size = None
    while at < len(data):
        n = struct.unpack_from(">I", data, at)[0]
        kind, value = data[at+4:at+8], data[at+8:at+8+n]
        if kind == b"IHDR":
            size = struct.unpack(">IIBBBBB", value)
        if kind == b"IDAT":
            chunks.append(value)
        at += n + 12
    assert size == (256, 512, 8, 6, 0, 0, 0), "expected RGBA8 256x512 PNG"
    raw = zlib.decompress(b"".join(chunks))
    pitch = 256 * 4
    assert len(raw) == (pitch+1)*512
    rows = []
    previous = bytearray(pitch)
    for y in range(512):
        start = y*(pitch+1)
        mode = raw[start]
        current = bytearray(raw[start+1:start+1+pitch])
        assert mode <= 4
        for x in range(pitch):
            a = current[x-4] if x >= 4 else 0
            b = previous[x]
            c = previous[x-4] if x >= 4 else 0
            if mode == 1:
                p = a
            elif mode == 2:
                p = b
            elif mode == 3:
                p = (a+b)//2
            elif mode == 4:
                pa, pb, pc = abs(b-c), abs(a-c), abs(a+b-2*c)
                p = a if pa <= pb and pa <= pc else b if pb <= pc else c
            else:
                p = 0
            current[x] = (current[x]+p) & 255
        rows.append(current)
        previous = current
    return rows


def active_frames():
    main = JAVA.read_text().split("public static class Icons", 1)[0]
    slots = {}
    for name, expr in re.findall(r"\b(?:public|private)\s+static\s+final\s+int\s+(\w+)\s*=\s*([^;]+);", main):
        xy = re.fullmatch(r"xy\(\s*(\d+)\s*,\s*(\d+)\s*\)", expr)
        offset = re.fullmatch(r"(\w+)\s*\+\s*(\d+)", expr)
        if xy:
            slots[name] = (int(xy[2])-1)*16 + int(xy[1])-1
        elif offset and offset[1] in slots:
            slots[name] = slots[offset[1]] + int(offset[2])
    frames = {}
    pattern = r"for\s*\(int i = (\w+); i < \1\s*\+\s*(\d+); i\+\+\)\s*\n\s*assignItemRect\(i,\s*(\d+),\s*(\d+)\);|assignItemRect\(\s*(\w+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\);"
    for m in re.finditer(pattern, main):
        if m[1] in slots:
            for slot in range(slots[m[1]], slots[m[1]] + int(m[2])):
                frames[slot] = (int(m[3]), int(m[4]))
        elif m[5] in slots:
            frames[slots[m[5]]] = (int(m[6]), int(m[7]))
    return slots, frames


def main():
    rows = read_rgba_png(PNG)
    slots, frames = active_frames()
    manifest = csv.DictReader((line for line in MANIFEST.read_text().splitlines() if not line.startswith("#")), delimiter="\t")
    seen = set()
    for m in manifest:
        name, slot = m["item"], int(m["current_slot"])
        w, h = int(m["width"]), int(m["height"])
        assert slot not in seen and slots[name] == slot, f"{name}: item index changed"
        seen.add(slot)
        assert frames[slot] == (w, h), f"{name}: incorrect crop"
        x, y = slot%16*16, slot//16*16
        tile = b"".join(row[x*4:(x+16)*4] for row in rows[y:y+16])
        assert hashlib.sha256(tile).hexdigest() == m["rgba_sha256"], f"{name}: classic sprite mismatch"
        visible = [(j%16, j//16) for j in range(256) if tile[j*4+3]]
        assert visible and all(px<w and py<h for px, py in visible), f"{name}: sprite clipping"
    assert len(seen) == 124, "manifest coverage changed; update intentionally"
    print(f"CLASSIC_ART_PASS mapped={len(seen)} exact_rgba=true index_unchanged=true crop_valid=true")


if __name__ == "__main__":
    main()
