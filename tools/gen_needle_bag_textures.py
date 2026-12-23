"""Generates 16x16 item textures (original art) for the Graft Needle and the Portable Bio Bag.

  textures/item/graft_needle.png                syringe: steel needle, glass barrel, plunger (diagonal, tip top-right)
  textures/item/filled_graft_needle_fluid.png   greyscale fluid inside the barrel only; tinted per genome via the
                                                item model's custom_model_data tint (layer1 over graft_needle.png)
  textures/item/bio_bag.png                     leather satchel with an insulated frost-blue band and buckle

Usage: python tools/gen_needle_bag_textures.py [output_dir]
       (default: src/main/resources/assets/biosplice_chimera/textures/item)
       --preview writes 8x-scaled copies next to each file as *_preview.png (not for committing).
"""
import os
import struct
import sys
import zlib

N = 16
CLEAR = (0, 0, 0, 0)


def hexc(s, a=255):
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def write_png(path, px, scale=1):
    h = len(px) * scale
    w = len(px[0]) * scale
    raw = bytearray()
    for row in px:
        line = bytearray([0])
        for p in row:
            line.extend(bytes(p) * scale)
        for _ in range(scale):
            raw.extend(line)
    def chunk(tag, data):
        c = struct.pack(">I", len(data)) + tag + data
        return c + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def blank():
    return [[CLEAR] * N for _ in range(N)]


def axis(x, y):
    """Coordinates along / across the bottom-left -> top-right diagonal (x right, y down)."""
    a = (x + (15 - y)) / 2.0
    d = (x - (15 - y)) / 2.0
    return a, d


def needle():
    px = blank()
    steel_hi = hexc("e8eef4")
    steel = hexc("a9b4c0")
    steel_dk = hexc("6b7785")
    glass_edge = hexc("cfeaf2", 235)
    glass = hexc("bfe3ee", 90)
    glass_hi = hexc("ffffff", 170)
    for y in range(N):
        for x in range(N):
            a, d = axis(x, y)
            ad = abs(d)
            if 12.0 <= a <= 15.0 and ad < 0.6:
                px[y][x] = steel_hi if a >= 14.5 else steel                    # needle shaft + tip glint
            elif 11.0 <= a < 12.0 and ad <= 1.0:
                px[y][x] = steel_dk                                            # hub
            elif 4.0 <= a < 11.0 and ad <= 1.5:
                edge = ad > 1.0 or a < 5.0 or a >= 10.5
                px[y][x] = glass_edge if edge else glass                       # barrel
                if not edge and d < 0 and 6.0 <= a <= 8.0:
                    px[y][x] = glass_hi                                        # highlight
            elif 2.0 <= a < 4.0 and ad < 0.6:
                px[y][x] = steel                                               # plunger rod
            elif 1.0 <= a < 2.0 and ad <= 1.5:
                px[y][x] = steel_dk                                            # thumb plate
    return px


def needle_fluid():
    px = blank()
    for y in range(N):
        for x in range(N):
            a, d = axis(x, y)
            if 5.0 <= a < 10.5 and abs(d) <= 1.0:
                shade = 255 if d >= 0 else 215                                 # lighter lower edge for depth
                px[y][x] = (shade, shade, shade, 225)
    return px


def bio_bag():
    px = blank()
    outline = hexc("3a2414")
    leather = hexc("8a5a34")
    leather_hi = hexc("a8743f")
    leather_dk = hexc("6b4426")
    frost = hexc("7fd3ff")
    frost_hi = hexc("d6f3ff")
    buckle = hexc("d9dee4")
    strap = hexc("5a3a20")
    # carry strap arc
    for x in range(4, 12):
        px[1][x] = strap
    for y in range(2, 5):
        px[y][3] = strap
        px[y][12] = strap
    # body (rounded rectangle rows 4..14, cols 1..14)
    for y in range(4, 15):
        for x in range(1, 15):
            corner = (y in (4, 14)) and (x in (1, 14))
            if corner:
                continue
            border = y in (4, 14) or x in (1, 14) or ((y in (5, 13)) and (x in (1, 14)))
            px[y][x] = outline if border else leather
    for x in range(2, 14):
        px[5][x] = leather_hi                                                  # top light
        px[13][x] = leather_dk                                                 # bottom shade
    # flap seam
    for x in range(2, 14):
        px[7][x] = leather_dk
    # insulated frost band
    for y in (9, 10):
        for x in range(2, 14):
            px[y][x] = frost
    for x in range(2, 14, 3):
        px[9][x] = frost_hi
    # buckle
    for y in range(8, 12):
        px[y][7] = buckle
        px[y][8] = buckle
    px[9][7] = outline
    px[10][8] = outline
    return px


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    preview = "--preview" in sys.argv
    out = args[0] if args else os.path.join("src", "main", "resources", "assets", "biosplice_chimera", "textures", "item")
    os.makedirs(out, exist_ok=True)
    for name, img in (("graft_needle", needle()), ("filled_graft_needle_fluid", needle_fluid()), ("bio_bag", bio_bag())):
        write_png(os.path.join(out, name + ".png"), img)
        if preview:
            write_png(os.path.join(out, name + "_preview.png"), img, scale=8)
        print("wrote", name)


if __name__ == "__main__":
    main()
