"""Says what keeps the objects of a class in memory: leaks.py <dump of the memory> <class> [how many ways]

It prints the shortest way from something that always stays to such an object, without weak references.
"""
import mmap
import struct
import sys
from collections import Counter, deque

# The types of values and their sizes, and what else comes with each kind of root
SIZE = {2: 4, 4: 1, 5: 2, 6: 4, 7: 8, 8: 1, 9: 2, 10: 4, 11: 8}
ROOTS = {0xFF: 0, 1: 4, 2: 8, 3: 8, 4: 4, 5: 0, 6: 4, 7: 0, 8: 8, 0x89: 0, 0x8A: 0, 0x8B: 0, 0x8C: 0, 0x8D: 0, 0x8E: 8, 0x90: 0}
NOT_HOLDING = (0x89, 0x8C, 0x90)
OBJECT = 2
u4 = struct.Struct('>I').unpack_from
u2 = struct.Struct('>H').unpack_from


class Dump:
    def __init__(self, path):
        with open(path, 'rb') as file:
            self.data = mmap.mmap(file.fileno(), 0, access=mmap.ACCESS_READ)
        self.strings, self.names, self.classes, self.objects, self.roots = {}, {}, {}, {}, {}
        self.fields, self.weak = {}, {}
        at = self.data.find(b'\0') + 13
        while at < len(self.data):
            tag, _, size = struct.unpack_from('>BII', self.data, at)
            at += 9
            if tag == 1:
                self.strings[u4(self.data, at)[0]] = (at + 4, size - 4)
            elif tag == 2:
                _, cls, _, name = struct.unpack_from('>IIII', self.data, at)
                self.names[cls] = name
            elif tag in (0xC, 0x1C):
                self.read_heap(at, at + size)
            at += size

    def read_heap(self, at, end):
        data = self.data
        while at < end:
            tag = data[at]
            at += 1
            if tag == 0x21:
                obj, _, cls, size = struct.unpack_from('>IIII', data, at)
                self.objects[obj] = ('object', cls, at + 16)
                at += 16 + size
            elif tag == 0x22:
                obj, _, count, cls = struct.unpack_from('>IIII', data, at)
                self.objects[obj] = ('array', cls, at + 16, count)
                at += 16 + 4 * count
            elif tag == 0x23:
                count = u4(data, at + 8)[0]
                at += 13 + count * SIZE[data[at + 12]]
            elif tag == 0x20:
                at = self.read_class(at)
            elif tag == 0xFE:
                at += 8
            elif tag == 0xC3:
                at += 13
            else:
                if tag not in NOT_HOLDING:
                    self.roots.setdefault(u4(data, at)[0], tag)
                at += 4 + ROOTS[tag]

    def read_class(self, at):
        data = self.data
        cls, _, parent = struct.unpack_from('>III', data, at)
        at += 38
        for _ in range(u2(data, at - 2)[0]):
            at += 3 + SIZE[data[at + 2]]
        statics, fields = [], []
        at += 2
        for _ in range(u2(data, at - 2)[0]):
            if data[at + 4] == OBJECT:
                statics.append((u4(data, at)[0], u4(data, at + 5)[0]))
            at += 5 + SIZE[data[at + 4]]
        at += 2
        for _ in range(u2(data, at - 2)[0]):
            fields.append((u4(data, at)[0], data[at + 4]))
            at += 5
        self.classes[cls] = (parent, statics, fields)
        self.objects[cls] = ('class', cls)
        return at

    def text(self, key):
        at, size = self.strings[key]
        return self.data[at:at + size].decode('utf8', 'replace')

    def class_name(self, cls):
        return self.text(self.names[cls]).replace('/', '.') if cls in self.names else '?'

    def parents(self, cls):
        while cls in self.classes:
            yield cls
            cls = self.classes[cls][0]

    def get_fields(self, cls):
        """The names of all fields with objects, and where they are."""
        if cls not in self.fields:
            found, at = [], 0
            for part in self.parents(cls):
                for name, kind in self.classes[part][2]:
                    if kind == OBJECT:
                        found.append((name, at))
                    at += SIZE[kind]
            self.fields[cls] = found
            self.weak[cls] = any(self.class_name(part) == 'java.lang.ref.Reference' for part in self.parents(cls))
        return self.fields[cls]

    def references(self, obj):
        kind, cls, *place = self.objects[obj]
        if kind == 'object':
            for name, offset in self.get_fields(cls):
                other = u4(self.data, place[0] + offset)[0]
                if other and not (self.weak[cls] and self.text(name) == 'referent'):
                    yield other, name
        elif kind == 'array':
            for other in struct.unpack_from('>%dI' % place[1], self.data, place[0]):
                yield other, None
        else:
            for name, other in self.classes[cls][1]:
                yield other, name

    def find_ways(self):
        """From each object that is held, the one that holds it and the name of the field."""
        ways = {root: (None, None) for root in self.roots if root in self.objects}
        queue = deque(ways)
        while queue:
            obj = queue.popleft()
            for other, name in self.references(obj):
                if other not in ways and other in self.objects:
                    ways[other] = (obj, name)
                    queue.append(other)
        return ways

    def describe(self, obj, ways):
        parts = []
        while obj is not None:
            holder, name = ways[obj]
            kind, cls = self.objects[obj][:2]
            label = self.text(name) if name else '[]' if holder is not None else 'always there'
            parts.append(f'    {label}: {"class " if kind == "class" else ""}{self.class_name(cls)}')
            obj = holder
        return '\n'.join(reversed(parts))


dump = Dump(sys.argv[1])
wanted = [obj for obj, (kind, cls, *_) in dump.objects.items() if kind == 'object' and dump.class_name(cls) == sys.argv[2]]
ways = dump.find_ways()
held = Counter(dump.describe(obj, ways) for obj in wanted if obj in ways)
print(f'{sum(held.values())} of {len(wanted)} {sys.argv[2]} are held')
for way, count in held.most_common(int(sys.argv[3]) if len(sys.argv) > 3 else 6):
    print(f'{count} times:\n{way}')
