"""Generates biosplice_chimera:textures/entity/dragon_scale_overlay.png (original art).

256x256 RGBA, painted ONLY inside the Ender Dragon body box's UV faces (box uv(0,0), 24x24x64) so the overlay can
be drawn with the same baked ModelPart as the hull. Transparent texels let the vanilla hull show through.
Face rects (u0, v0, w, h):  top/dorsal (64,0,24,64)  belly (88,0,24,64)  west (0,64,64,24)  east (88,64,64,24)
                            neck end (64,64,24,24)   tail end (152,64,24,24)
"""
import struct, sys, zlib

W = H = 256
px = [[(0, 0, 0, 0)] * W for _ in range(H)]

def hexc(s): s = s.lstrip('#'); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), 255)

PLATE_HI, PLATE, PLATE_LO = hexc('#5E5670'), hexc('#3B3548'), hexc('#2A2533')
SCALE_HI, SCALE_MID, SCALE_CORE = hexc('#4C4659'), hexc('#3A3446'), hexc('#2B2634')
RIDGE, GLINT = hexc('#15121B'), hexc('#8E3AA8')

def put(u, v, c):
    if 0 <= u < W and 0 <= v < H: px[v][u] = c

def glint_hash(u, v):  # deterministic sparse sprinkle
    return ((u * 73856093) ^ (v * 19349663)) % 47 == 0

def scales(u0, v0, w, h, along_u):
    """Offset brick of 4x4 scale outlines. along_u: rows run along the u axis (cells stagger every 4 texels of v)."""
    for dv in range(h):
        for du in range(w):
            a, b = (du, dv) if along_u else (dv, du)   # a = along-length axis, b = across axis
            row = b // 4
            a_off = (a + (2 if row % 2 else 0)) % 4
            b_off = b % 4
            c = None
            if b_off == 0 and a_off in (1, 2): c = SCALE_HI
            elif b_off == 1 and a_off in (0, 3): c = SCALE_MID
            elif b_off == 1 and a_off in (1, 2): c = SCALE_CORE
            if c is not None:
                if c == SCALE_CORE and glint_hash(u0 + du, v0 + dv): c = GLINT
                put(u0 + du, v0 + dv, c)

def belly(u0, v0, w, h):
    """Ventral plates: 6-texel bands down the length (v), 18 texels wide, rounded ends, 1-texel gap."""
    for dv in range(h):
        r = dv % 6
        for du in range(3, w - 3):
            edge = du in (3, w - 4)
            if r == 0: c = None if edge else PLATE_HI
            elif r in (1, 2, 3): c = PLATE
            elif r == 4: c = None if edge else PLATE_LO
            else: c = None
            if c is not None: put(u0 + du, v0 + dv, c)

def dorsal(u0, v0, w, h):
    scales(u0, v0, w, h, along_u=False)
    mid = w // 2
    for dv in range(h):
        for du in (mid - 2, mid - 1, mid, mid + 1):
            put(u0 + du, v0 + dv, RIDGE)
        if dv % 8 == 3:
            put(u0 + mid - 1, v0 + dv, GLINT); put(u0 + mid, v0 + dv, GLINT)

dorsal(64, 0, 24, 64)          # -> player BACK
belly(88, 0, 24, 64)           # -> player FRONT
scales(0, 64, 64, 24, True)    # sides: length runs along u
scales(88, 64, 64, 24, True)
scales(64, 64, 24, 24, True)   # neck end -> top (shoulders)
scales(152, 64, 24, 24, True)  # tail end -> bottom (hips)

raw = b''.join(b'\x00' + b''.join(struct.pack('BBBB', *p) for p in row) for row in px)
def chunk(t, d): return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)
png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', W, H, 8, 6, 0, 0, 0)) \
      + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
open(sys.argv[1], 'wb').write(png)
print('wrote', sys.argv[1], len(png), 'bytes')
