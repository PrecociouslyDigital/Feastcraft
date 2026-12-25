"""Reads the parts of a Java class file that say which fields its methods use and what they call."""
import struct
from dataclasses import dataclass, field

# Operand bytes that follow each opcode. The switches and `wide` have their own lengths.
OPERANDS = [0] * 256
for opcodes, size in [
    ([0x10, 0x12, 0xBC, 0xA9, *range(0x15, 0x1A), *range(0x36, 0x3B)], 1),
    ([0x11, 0x13, 0x14, 0x84, *range(0x99, 0xA9), *range(0xB2, 0xB9), 0xBB, 0xBD, 0xC0, 0xC1, 0xC6, 0xC7], 2),
    ([0xC5], 3),
    ([0xB9, 0xBA, 0xC8, 0xC9], 4),
]:
    for opcode in opcodes:
        OPERANDS[opcode] = size
TABLESWITCH, LOOKUPSWITCH, WIDE, IINC = 0xAA, 0xAB, 0xC4, 0x84
GETSTATIC, PUTSTATIC, GETFIELD, PUTFIELD = 0xB2, 0xB3, 0xB4, 0xB5
INVOKES = {0xB6, 0xB7, 0xB8, 0xB9}
INVOKEDYNAMIC = 0xBA
ARRAY_STORES = set(range(0x4F, 0x57))

STATIC, FINAL = 0x0008, 0x0010


@dataclass
class Method:
    name: str
    descriptor: str
    access: int
    code: bytes


@dataclass
class ClassFile:
    name: str
    parent: str
    interfaces: list
    fields: dict = field(default_factory=dict)  # name -> (access, descriptor)
    methods: dict = field(default_factory=dict)  # (name, descriptor) -> Method
    pool: list = field(default_factory=list)
    bootstraps: list = field(default_factory=list)

    def member(self, index):
        """The (owner, name, descriptor) a field or method constant refers to."""
        _, owner, name_type = self.pool[index]
        _, name, descriptor = self.pool[name_type]
        return self.class_name(owner), self.pool[name][1], self.pool[descriptor][1]

    def class_name(self, index):
        return self.pool[self.pool[index][1]][1]

    def instructions(self, method):
        """Yields (opcode, member or None). A lambda or method reference counts as a call to its body."""
        code, at = method.code, 0
        while at < len(code):
            op = code[at]
            if op in INVOKES or GETSTATIC <= op <= PUTFIELD:
                yield op, self.member(struct.unpack_from(">H", code, at + 1)[0])
            elif op == INVOKEDYNAMIC:
                bootstrap = self.pool[struct.unpack_from(">H", code, at + 1)[0]][1]
                for argument in self.bootstraps[bootstrap]:
                    if self.pool[argument][0] == 15:
                        yield op, self.member(self.pool[argument][2])
            else:
                yield op, None
            if op == TABLESWITCH:
                base = (at + 4) & ~3
                low, high = struct.unpack_from(">ii", code, base + 4)
                at = base + 12 + 4 * (high - low + 1)
            elif op == LOOKUPSWITCH:
                base = (at + 4) & ~3
                at = base + 8 + 8 * struct.unpack_from(">i", code, base + 4)[0]
            elif op == WIDE:
                at += 6 if code[at + 1] == IINC else 4
            else:
                at += 1 + OPERANDS[op]


def parse(data):
    count = struct.unpack_from(">H", data, 8)[0]
    pool, at, index = [None] * count, 10, 1
    while index < count:
        tag = data[at]
        if tag == 1:
            size = struct.unpack_from(">H", data, at + 1)[0]
            pool[index] = (1, data[at + 3:at + 3 + size].decode("utf-8", "replace"))
            at += 3 + size
        elif tag in (3, 4):
            at += 5
        elif tag in (5, 6):
            at += 9
            index += 1
        elif tag in (7, 8, 16, 19, 20):
            pool[index] = (tag, struct.unpack_from(">H", data, at + 1)[0])
            at += 3
        elif tag == 15:
            pool[index] = (15, *struct.unpack_from(">BH", data, at + 1))
            at += 4
        else:
            pool[index] = (tag, *struct.unpack_from(">HH", data, at + 1))
            at += 5
        index += 1

    def u2():
        nonlocal at
        at += 2
        return struct.unpack_from(">H", data, at - 2)[0]

    def attributes():
        nonlocal at
        for _ in range(u2()):
            name = pool[u2()][1]
            size = struct.unpack_from(">I", data, at)[0]
            start = at + 4
            at = start + size
            yield name, start

    u2()
    this, parent = u2(), u2()
    result = ClassFile("", "", [], pool=pool)
    result.name = result.class_name(this)
    result.parent = result.class_name(parent) if parent else ""
    result.interfaces = [result.class_name(u2()) for _ in range(u2())]
    for _ in range(u2()):
        access, name, descriptor = u2(), pool[u2()][1], pool[u2()][1]
        result.fields[name] = (access, descriptor)
        for _ in attributes():
            pass
    for _ in range(u2()):
        access, name, descriptor = u2(), pool[u2()][1], pool[u2()][1]
        code = b""
        for attribute, start in attributes():
            if attribute == "Code":
                size = struct.unpack_from(">I", data, start + 4)[0]
                code = data[start + 8:start + 8 + size]
        result.methods[name, descriptor] = Method(name, descriptor, access, code)
    for attribute, start in attributes():
        if attribute == "BootstrapMethods":
            position = start + 2
            for _ in range(struct.unpack_from(">H", data, start)[0]):
                arguments = struct.unpack_from(">H", data, position + 2)[0]
                result.bootstraps.append(struct.unpack_from(f">{arguments}H", data, position + 4))
                position += 4 + 2 * arguments
    return result
