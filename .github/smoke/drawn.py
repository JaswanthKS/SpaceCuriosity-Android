"""Reads a raw screen capture, prints it small as a PNG and fails when the middle is almost all black."""
import base64
import struct
import sys
import zlib

data = sys.stdin.buffer.read()
width, height = struct.unpack("<II", data[:8])
pixels = data[len(data) - width * height * 4:]
lit = total = 0
for y in range(height // 4, height * 3 // 4, 6):
    for x in range(0, width, 6):
        at = (y * width + x) * 4
        lit += max(pixels[at:at + 3]) > 40
        total += 1
share = 100 * lit / total
print(f"drawn in the middle of the screen: {share:.1f}%")


def chunk(kind, body):
    return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))


# A quarter of the size, in fewer colors, so it fits in the log.
columns, lines = range(0, width, 4), range(0, height, 4)
rows = []
for y in lines:
    row = y * width * 4
    rows.append(b"\0" + b"".join(bytes(v & 0xF0 for v in pixels[row + x * 4:row + x * 4 + 3]) for x in columns))
header = struct.pack(">IIBBBBB", len(columns), len(lines), 8, 2, 0, 0, 0)
png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(b"".join(rows), 9)) + chunk(b"IEND", b"")
print("picture:" + base64.b64encode(png).decode())
sys.exit(share < 2)
