#!/usr/bin/env python3
"""Reads screens that "uiautomator dump" saved, and lists what somebody with a screen reader or shaky hands can't use.
  ultimate/test/access.py <density> <file.xml>...
It finds buttons without a name and buttons that are smaller than 48 dp in one direction."""
import re
import sys
import xml.etree.ElementTree as Tree

SMALLEST = 48

# In pixels, on the screen of the emulator
HEADER = 330


def name_of(node):
    own = node.get('content-desc') or node.get('text') or node.get('hint') or ''
    if own.strip():
        return own.strip()
    # A screen reader reads what is inside, as far as it can't be reached itself
    parts = [name_of(child) for child in node if child.get('clickable') != 'true' and child.get('focusable') != 'true']
    return ' '.join(part for part in parts if part)


def edges_of(node):
    return list(map(int, re.findall(r'-?\d+', node.get('bounds'))))


def is_cut_off(edges, area):
    """Whether it ends where the list around it ends, or behind the title above it."""
    left, top, right, bottom = edges
    return top <= max(area[1], HEADER) or bottom >= area[3] or left <= area[0] or right >= area[2]


def check(node, density, screen, found, area=(-1, 0, 100000, 2250)):
    """The [area] is the list that the node is in."""
    if node.get('scrollable') == 'true':
        edges = edges_of(node)
        # A row that is as wide as the list isn't cut off on the sides
        area = (edges[0] - 1, edges[1], edges[2] + 1, min(edges[3], area[3]))
        if node.get('class') == 'android.widget.HorizontalScrollView':
            area = (edges[0], edges[1] - 1, edges[2], edges[3] + 1)
    if node.get('clickable') == 'true' or node.get('long-clickable') == 'true':
        left, top, right, bottom = edges = edges_of(node)
        name = name_of(node)
        place = f"{node.get('class').split('.')[-1]} {node.get('resource-id').split('/')[-1]} {node.get('bounds')}"
        width, height = (round(size * 160 / density) for size in (right - left, bottom - top))
        if not name and not is_cut_off(edges, area):
            found.append(f'{screen}: NO NAME {place}')
        if min(width, height) < SMALLEST and not is_cut_off(edges, area):
            found.append(f'{screen}: SMALL {width}x{height} dp "{name[:40]}" {place}')
    for child in node:
        check(child, density, screen, found, area)


def main():
    density, files = int(sys.argv[1]), sys.argv[2:]
    found = []
    for file in files:
        screen = file.split('/')[-1].removesuffix('.xml')
        try:
            root = Tree.parse(file).getroot()
        except (Tree.ParseError, OSError) as error:
            found.append(f'{screen}: CANNOT READ {error}')
            continue
        for node in root:
            check(node, density, screen, found)
    print('\n'.join(sorted(set(found))) or 'OK: everything has a name and is large enough')
    sys.exit(1 if found else 0)


main()
