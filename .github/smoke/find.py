"""Prints the centre of the first element whose text or description starts with the argument; exit 1 when absent."""
import re
import sys
import xml.etree.ElementTree as ET

try:
    root = ET.fromstring(sys.stdin.read())
except ET.ParseError:
    sys.exit(1)
nodes = [n for n in root.iter("node")]
for match in (lambda value: value == sys.argv[1], lambda value: value.startswith(sys.argv[1])):
    for node in nodes:
        if match(node.get("text", "")) or match(node.get("content-desc", "")):
            left, top, right, bottom = map(int, re.findall(r"-?\d+", node.get("bounds")))
            if right > left and bottom > top:
                print((left + right) // 2, (top + bottom) // 2)
                sys.exit(0)
sys.exit(1)
