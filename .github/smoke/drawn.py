"""Reads a raw screen capture and fails when the middle of the screen is almost all black."""
import struct
import sys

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
sys.exit(share < 2)
