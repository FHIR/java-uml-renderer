#!/usr/bin/env python3
"""Generate the built-in font metrics resources from two pinned upstream release archives (WP-7.4).

Sources (decision 1395, docs/spec/font-metrics.md section 5):

  DejaVu Fonts 2.37 TTF release archive: the static Sans and Sans Mono faces, regular, bold, oblique and bold
  oblique. Advance widths, vertical metrics, and the printable ASCII outlines of Sans regular and bold.
  Liberation Fonts 2.1.5 TTF release archive: the static Sans, Serif and Mono faces, regular, bold, italic and bold
  italic. Advance widths and vertical metrics.

Writes one resource directory per upstream, so that every resource file is derived from exactly one upstream and is
under exactly one licence (decision 1402):

  org.hl7.fhir.uml.core/src/main/resources/org/hl7/fhir/uml/text/fontmetrics/set-1/advances.bin       (DejaVu)
  org.hl7.fhir.uml.core/src/main/resources/org/hl7/fhir/uml/text/fontmetrics/set-1/spot-outlines.tsv  (DejaVu)
  org.hl7.fhir.uml.core/src/main/resources/org/hl7/fhir/uml/text/fontmetrics/set-2/advances.bin       (Liberation)
  tools/stdlib/lock/fontmetrics-dejavu.lock.json      (outputs: the set-1 files)
  tools/stdlib/lock/fontmetrics-liberation.lock.json  (outputs: the set-2 file)

The archives are explicit local files (never downloaded by this tool) and are verified against their pinned SHA-256
values, as are their licence files and the font members read, before anything else is parsed. Only the named members
are read, in memory. Output is byte-identical on rerun. Standard library only.
"""
import argparse
import io
import os
import struct
import sys
import tarfile
import zlib

import stdlib_common as C

# ---------------------------------------------------------------- pins

DEJAVU = {
    "name": "DejaVu Fonts",
    "upstream": "https://github.com/dejavu-fonts/dejavu-fonts",
    "tag": "version_2_37",
    "commit": "0eda8a319c08835009849583cd090bb5b141ce25",
    "archive_url": "https://github.com/dejavu-fonts/dejavu-fonts/releases/download/version_2_37/"
                   "dejavu-fonts-ttf-2.37.tar.bz2",
    "archive_sha256": "fa9ca4d13871dd122f61258a80d01751d603b4d3ee14095d65453b4e846e17d7",
    "license_member": "dejavu-fonts-ttf-2.37/LICENSE",
    "license_sha256": "7a083b136e64d064794c3419751e5c7dd10d2f64c108fe5ba161eae5e5958a93",
    "license": "Bitstream Vera and Arev font licences; DejaVu changes in the public domain",
}
LIBERATION = {
    "name": "Liberation Fonts",
    "upstream": "https://github.com/liberationfonts/liberation-fonts",
    "tag": "2.1.5",
    "commit": "4b0192046158094654e865245832c66d2104219e",
    "archive_url": "https://github.com/liberationfonts/liberation-fonts/files/7261482/"
                   "liberation-fonts-ttf-2.1.5.tar.gz",
    "archive_sha256": "7191c669bf38899f73a2094ed00f7b800553364f90e2637010a69c0e268f25d0",
    "license_member": "liberation-fonts-ttf-2.1.5/LICENSE",
    "license_sha256": "93fed46019c38bbe566b479d22148e2e8a1e85ada614accb0211c37b2c61c19b",
    "license": "OFL-1.1",
}

# (family ID, style bitmask, upstream, archive member). Family IDs follow docs/spec/font-metrics.md section 2:
# 0 default sans, 1 generic monospace, 2 Arial-like sans, 3 generic serif, 4 Courier New. Style: bold = 1,
# italic = 2. The archive hash pins every member; the lock files record each member's own hash.
_DV = "dejavu-fonts-ttf-2.37/ttf/"
_LB = "liberation-fonts-ttf-2.1.5/"
FACES = [
    (0, 0, DEJAVU, _DV + "DejaVuSans.ttf"),
    (0, 1, DEJAVU, _DV + "DejaVuSans-Bold.ttf"),
    (0, 2, DEJAVU, _DV + "DejaVuSans-Oblique.ttf"),
    (0, 3, DEJAVU, _DV + "DejaVuSans-BoldOblique.ttf"),
    (1, 0, DEJAVU, _DV + "DejaVuSansMono.ttf"),
    (1, 1, DEJAVU, _DV + "DejaVuSansMono-Bold.ttf"),
    (1, 2, DEJAVU, _DV + "DejaVuSansMono-Oblique.ttf"),
    (1, 3, DEJAVU, _DV + "DejaVuSansMono-BoldOblique.ttf"),
    (2, 0, LIBERATION, _LB + "LiberationSans-Regular.ttf"),
    (2, 1, LIBERATION, _LB + "LiberationSans-Bold.ttf"),
    (2, 2, LIBERATION, _LB + "LiberationSans-Italic.ttf"),
    (2, 3, LIBERATION, _LB + "LiberationSans-BoldItalic.ttf"),
    (3, 0, LIBERATION, _LB + "LiberationSerif-Regular.ttf"),
    (3, 1, LIBERATION, _LB + "LiberationSerif-Bold.ttf"),
    (3, 2, LIBERATION, _LB + "LiberationSerif-Italic.ttf"),
    (3, 3, LIBERATION, _LB + "LiberationSerif-BoldItalic.ttf"),
    (4, 0, LIBERATION, _LB + "LiberationMono-Regular.ttf"),
    (4, 1, LIBERATION, _LB + "LiberationMono-Bold.ttf"),
    (4, 2, LIBERATION, _LB + "LiberationMono-Italic.ttf"),
    (4, 3, LIBERATION, _LB + "LiberationMono-BoldItalic.ttf"),
]

# outlines: style -> member (default sans regular and bold), printable ASCII without the space
OUTLINE_FACES = [(0, _DV + "DejaVuSans.ttf"), (1, _DV + "DejaVuSans-Bold.ttf")]
OUTLINE_FIRST, OUTLINE_LAST = 0x21, 0x7E

FORMAT_VERSION = 1
MAGIC = b"UFMT"
OUTLINE_HEADER = "java-uml-renderer glyph outlines v1"

# size limits (docs/spec/font-metrics.md section 5); compressed is measured with zlib's default level, the level a
# jar entry uses
MAX_UNCOMPRESSED = 512 * 1024
MAX_COMPRESSED = 192 * 1024
MAX_ROWS_PER_FACE = 70000

# one directory per upstream; the names are neutral (no font or reserved names, decision 1402)
RESOURCE_DIR_REL = "org/hl7/fhir/uml/text/fontmetrics"
ADVANCES_1_REL = RESOURCE_DIR_REL + "/set-1/advances.bin"
OUTLINES_REL = RESOURCE_DIR_REL + "/set-1/spot-outlines.tsv"
ADVANCES_2_REL = RESOURCE_DIR_REL + "/set-2/advances.bin"
RESOURCE_RELS = (ADVANCES_1_REL, OUTLINES_REL, ADVANCES_2_REL)
ADVANCES_1_PATH = os.path.join(C.RESOURCES, *ADVANCES_1_REL.split("/"))
OUTLINES_PATH = os.path.join(C.RESOURCES, *OUTLINES_REL.split("/"))
ADVANCES_2_PATH = os.path.join(C.RESOURCES, *ADVANCES_2_REL.split("/"))
RESOURCE_PATHS = (ADVANCES_1_PATH, OUTLINES_PATH, ADVANCES_2_PATH)
# the measurement families each advances resource holds: (path, first family, family count)
ADVANCES_SETS = ((ADVANCES_1_PATH, 0, 2), (ADVANCES_2_PATH, 2, 3))
# resources written by an earlier layout, which --check reports and a write removes
RETIRED_PATHS = (os.path.join(C.RESOURCES, *(RESOURCE_DIR_REL + "/advances.bin").split("/")),
                 os.path.join(C.RESOURCES, *(RESOURCE_DIR_REL + "/spot-outlines.tsv").split("/")))
LOCK_DEJAVU = os.path.join(C.LOCK_DIR, "fontmetrics-dejavu.lock.json")
LOCK_LIBERATION = os.path.join(C.LOCK_DIR, "fontmetrics-liberation.lock.json")

# the Unicode cmap subtables accepted, in order of preference (platform, encoding)
CMAP_PREFERENCE = [(3, 10), (0, 4), (3, 1), (0, 3)]


# ---------------------------------------------------------------- archives

def read_archive(path, pin, members):
    """Verify the archive and its licence against the pin; return {member: bytes} for `members` plus the licence."""
    if not os.path.isfile(path):
        raise C.StdlibError("no %s archive at %s (download %s)" % (pin["name"], path, pin["archive_url"]))
    data = C.read_bytes(path)
    got = C.sha256_bytes(data)
    if got != pin["archive_sha256"]:
        raise C.StdlibError("%s: SHA-256 %s, but the pin is %s" % (path, got, pin["archive_sha256"]))
    wanted = set(members) | {pin["license_member"]}
    out = {}
    with tarfile.open(fileobj=io.BytesIO(data), mode="r:*") as tar:
        for info in tar:
            if info.name in wanted:
                if not info.isfile():
                    raise C.StdlibError("%s: %s is not a regular file" % (path, info.name))
                if info.name in out:
                    raise C.StdlibError("%s: %s appears twice" % (path, info.name))
                f = tar.extractfile(info)
                if f is None:
                    raise C.StdlibError("%s: cannot read %s" % (path, info.name))
                out[info.name] = f.read()
    missing = sorted(wanted - set(out))
    if missing:
        raise C.StdlibError("%s: missing members %s" % (path, ", ".join(missing)))
    lic = C.sha256_bytes(out[pin["license_member"]])
    if lic != pin["license_sha256"]:
        raise C.StdlibError("%s: licence SHA-256 %s, but the pin is %s" % (path, lic, pin["license_sha256"]))
    return out


# ---------------------------------------------------------------- TrueType tables

class Face:
    """The tables of one TrueType font that the resources need."""

    def __init__(self, data, name="font"):
        self.name = name
        self.data = data
        self.tables = self._directory()
        head = self._table("head", 54)
        self.units_per_em = struct.unpack_from(">H", head, 18)[0]
        self.index_to_loc_format = struct.unpack_from(">h", head, 50)[0]
        if not 16 <= self.units_per_em <= 16384:
            raise C.StdlibError("%s: unitsPerEm %d out of range" % (name, self.units_per_em))
        hhea = self._table("hhea", 36)
        self.ascent, self.descender, self.line_gap = struct.unpack_from(">hhh", hhea, 4)
        self.number_of_hmetrics = struct.unpack_from(">H", hhea, 34)[0]
        maxp = self._table("maxp", 6)
        self.num_glyphs = struct.unpack_from(">H", maxp, 4)[0]
        if not 1 <= self.number_of_hmetrics <= self.num_glyphs:
            raise C.StdlibError("%s: numberOfHMetrics %d, numGlyphs %d" % (name, self.number_of_hmetrics,
                                                                          self.num_glyphs))
        hmtx = self._table("hmtx", 4 * self.number_of_hmetrics)
        self.advances = [struct.unpack_from(">H", hmtx, 4 * i)[0] for i in range(self.number_of_hmetrics)]
        self.cmap = self._cmap()

    def _directory(self):
        d = self.data
        if len(d) < 12:
            raise C.StdlibError("%s: too short for a font" % self.name)
        version, count = struct.unpack_from(">IH", d, 0)
        if version != 0x00010000:
            raise C.StdlibError("%s: not a TrueType font (version 0x%08x)" % (self.name, version))
        if len(d) < 12 + 16 * count:
            raise C.StdlibError("%s: truncated table directory" % self.name)
        tables = {}
        for i in range(count):
            tag, _checksum, offset, length = struct.unpack_from(">4sIII", d, 12 + 16 * i)
            if offset + length > len(d):
                raise C.StdlibError("%s: table %r outside the file" % (self.name, tag))
            tables[tag.decode("latin-1")] = (offset, length)
        return tables

    def _table(self, tag, min_length=0):
        if tag not in self.tables:
            raise C.StdlibError("%s: no %s table" % (self.name, tag))
        offset, length = self.tables[tag]
        if length < min_length:
            raise C.StdlibError("%s: %s table too short" % (self.name, tag))
        return self.data[offset:offset + length]

    def advance(self, glyph):
        """The advance of a glyph: past the long metrics, the last long metric (OpenType hmtx)."""
        return self.advances[min(glyph, self.number_of_hmetrics - 1)]

    def _cmap(self):
        cmap = self._table("cmap", 4)
        _version, count = struct.unpack_from(">HH", cmap, 0)
        subtables = {}
        for i in range(count):
            if 4 + 8 * i + 8 > len(cmap):
                raise C.StdlibError("%s: truncated cmap" % self.name)
            platform, encoding, offset = struct.unpack_from(">HHI", cmap, 4 + 8 * i)
            subtables.setdefault((platform, encoding), offset)
        for key in CMAP_PREFERENCE:
            if key in subtables:
                return self._cmap_subtable(cmap, subtables[key])
        raise C.StdlibError("%s: no Unicode cmap subtable" % self.name)

    def _cmap_subtable(self, cmap, offset):
        if offset + 2 > len(cmap):
            raise C.StdlibError("%s: cmap subtable outside the table" % self.name)
        fmt = struct.unpack_from(">H", cmap, offset)[0]
        if fmt == 4:
            mapping = parse_cmap4(cmap, offset, self.name)
        elif fmt == 12:
            mapping = parse_cmap12(cmap, offset, self.name)
        else:
            raise C.StdlibError("%s: unsupported cmap format %d" % (self.name, fmt))
        out = {}
        for cp, glyph in mapping.items():
            if glyph == 0 or 0xD800 <= cp <= 0xDFFF or cp > 0x10FFFF:
                continue
            if glyph >= self.num_glyphs:
                raise C.StdlibError("%s: U+%04X maps to glyph %d of %d" % (self.name, cp, glyph, self.num_glyphs))
            out[cp] = glyph
        return out

    def glyph_points(self, glyph):
        """(bounds, contours) of a simple glyph; bounds is (xMin, yMin, xMax, yMax), contours lists of (x, y, on)."""
        head_loca = self._table("loca")
        glyf = self._table("glyf")
        if self.index_to_loc_format == 0:
            if len(head_loca) < 2 * (glyph + 2):
                raise C.StdlibError("%s: truncated loca" % self.name)
            start, end = (2 * v for v in struct.unpack_from(">HH", head_loca, 2 * glyph))
        elif self.index_to_loc_format == 1:
            if len(head_loca) < 4 * (glyph + 2):
                raise C.StdlibError("%s: truncated loca" % self.name)
            start, end = struct.unpack_from(">II", head_loca, 4 * glyph)
        else:
            raise C.StdlibError("%s: unsupported indexToLocFormat %d" % (self.name, self.index_to_loc_format))
        if start == end:
            return None, []
        if not start < end <= len(glyf):
            raise C.StdlibError("%s: glyph %d outside glyf" % (self.name, glyph))
        return parse_simple_glyph(glyf[start:end], "%s glyph %d" % (self.name, glyph))


def parse_cmap4(cmap, offset, name):
    _fmt, length = struct.unpack_from(">HH", cmap, offset)
    seg_x2 = struct.unpack_from(">H", cmap, offset + 6)[0]
    if seg_x2 % 2 or offset + 16 + 4 * seg_x2 > len(cmap):
        raise C.StdlibError("%s: bad cmap format 4 header" % name)
    segs = seg_x2 // 2
    ends_at = offset + 14
    starts_at = ends_at + seg_x2 + 2
    deltas_at = starts_at + seg_x2
    ranges_at = deltas_at + seg_x2
    out = {}
    for s in range(segs):
        end = struct.unpack_from(">H", cmap, ends_at + 2 * s)[0]
        start = struct.unpack_from(">H", cmap, starts_at + 2 * s)[0]
        delta = struct.unpack_from(">h", cmap, deltas_at + 2 * s)[0]
        range_offset = struct.unpack_from(">H", cmap, ranges_at + 2 * s)[0]
        if start > end:
            raise C.StdlibError("%s: cmap format 4 segment %d is reversed" % (name, s))
        for cp in range(start, end + 1):
            if cp == 0xFFFF:
                continue
            if range_offset == 0:
                glyph = (cp + delta) & 0xFFFF
            else:
                at = ranges_at + 2 * s + range_offset + 2 * (cp - start)
                if at + 2 > len(cmap):
                    raise C.StdlibError("%s: cmap format 4 glyph index outside the table" % name)
                glyph = struct.unpack_from(">H", cmap, at)[0]
                if glyph != 0:
                    glyph = (glyph + delta) & 0xFFFF
            out[cp] = glyph
    return out


def parse_cmap12(cmap, offset, name):
    if offset + 16 > len(cmap):
        raise C.StdlibError("%s: bad cmap format 12 header" % name)
    groups = struct.unpack_from(">I", cmap, offset + 12)[0]
    if offset + 16 + 12 * groups > len(cmap):
        raise C.StdlibError("%s: truncated cmap format 12" % name)
    out = {}
    for g in range(groups):
        first, last, glyph = struct.unpack_from(">III", cmap, offset + 16 + 12 * g)
        if first > last or last > 0x10FFFF:
            raise C.StdlibError("%s: bad cmap format 12 group %d" % (name, g))
        for cp in range(first, last + 1):
            out[cp] = glyph + (cp - first)
    return out


def parse_simple_glyph(g, name):
    if len(g) < 10:
        raise C.StdlibError("%s: truncated glyph header" % name)
    contours, x_min, y_min, x_max, y_max = struct.unpack_from(">hhhhh", g, 0)
    if contours < 0:
        raise C.StdlibError("%s: composite glyphs are not supported" % name)
    pos = 10
    if len(g) < pos + 2 * contours + 2:
        raise C.StdlibError("%s: truncated contour ends" % name)
    ends = list(struct.unpack_from(">%dH" % contours, g, pos))
    pos += 2 * contours
    for a, b in zip(ends, ends[1:]):
        if b <= a:
            raise C.StdlibError("%s: contour ends not increasing" % name)
    points = ends[-1] + 1 if ends else 0
    instructions = struct.unpack_from(">H", g, pos)[0]
    pos += 2 + instructions
    flags = []
    while len(flags) < points:
        if pos >= len(g):
            raise C.StdlibError("%s: truncated flags" % name)
        f = g[pos]
        pos += 1
        flags.append(f)
        if f & 0x08:
            if pos >= len(g):
                raise C.StdlibError("%s: truncated flag repeat" % name)
            flags.extend([f] * g[pos])
            pos += 1
    if len(flags) != points:
        raise C.StdlibError("%s: flag repeat runs past the last point" % name)

    def coords(short_bit, same_bit):
        nonlocal pos
        out, v = [], 0
        for f in flags:
            if f & short_bit:
                if pos >= len(g):
                    raise C.StdlibError("%s: truncated coordinates" % name)
                d = g[pos]
                pos += 1
                v += d if f & same_bit else -d
            elif not f & same_bit:
                if pos + 2 > len(g):
                    raise C.StdlibError("%s: truncated coordinates" % name)
                v += struct.unpack_from(">h", g, pos)[0]
                pos += 2
            out.append(v)
        return out

    xs = coords(0x02, 0x10)
    ys = coords(0x04, 0x20)
    result, first = [], 0
    for end in ends:
        result.append([(xs[i], ys[i], bool(flags[i] & 0x01)) for i in range(first, end + 1)])
        first = end + 1
    return (x_min, y_min, x_max, y_max), result


def contour_path(points):
    """Path tokens of one closed TrueType contour, coordinates doubled so implied midpoints are integers."""
    pts = [(2 * x, 2 * y, on) for x, y, on in points]
    n = len(pts)
    if n == 0:
        return []
    if n == 1:
        x, y, _on = pts[0]
        return ["M", str(x), str(y), "Z"]
    # start on an on-curve point: the first one, else the last one, else the implied midpoint of last and first
    if pts[0][2]:
        start = pts[0]
        rest = pts[1:] + [pts[0]]
    elif pts[-1][2]:
        start = pts[-1]
        rest = pts[:]
    else:
        start = ((pts[-1][0] + pts[0][0]) // 2, (pts[-1][1] + pts[0][1]) // 2, True)
        rest = pts + [start]
    out = ["M", str(start[0]), str(start[1])]
    control = None
    for x, y, on in rest:
        if on:
            if control is None:
                out += ["L", str(x), str(y)]
            else:
                out += ["Q", str(control[0]), str(control[1]), str(x), str(y)]
                control = None
        else:
            if control is not None:
                mx, my = (control[0] + x) // 2, (control[1] + y) // 2
                out += ["Q", str(control[0]), str(control[1]), str(mx), str(my)]
            control = (x, y)
    if control is not None:
        out += ["Q", str(control[0]), str(control[1]), str(start[0]), str(start[1])]
    out.append("Z")
    return out


# ---------------------------------------------------------------- resources

def advances_bytes(faces):
    """One advances.bin from [(family, style, Face)] in family then style order, without gaps."""
    if [(f, s) for f, s, _ in faces] != sorted((f, s) for f, s, _ in faces):
        raise C.StdlibError("faces are not in family and style order")
    if faces and [(f, s) for f, s, _ in faces] != [(faces[0][0] + i // 4, i % 4) for i in range(len(faces))]:
        raise C.StdlibError("faces do not cover four styles of consecutive families")
    out = bytearray(MAGIC)
    out += struct.pack(">HH", FORMAT_VERSION, len(faces))
    for family, style, face in faces:
        rows = sorted(face.cmap.items())
        if len(rows) > MAX_ROWS_PER_FACE:
            raise C.StdlibError("%s: %d cmap rows, more than %d" % (face.name, len(rows), MAX_ROWS_PER_FACE))
        out += struct.pack(">BBHhhhI", family, style, face.units_per_em, face.ascent, face.descender,
                           face.line_gap, len(rows))
        for cp, glyph in rows:
            out += struct.pack(">IH", cp, face.advance(glyph))
    return bytes(out)


def outline_rows(style, face):
    rows = []
    for cp in range(OUTLINE_FIRST, OUTLINE_LAST + 1):
        glyph = face.cmap.get(cp)
        if glyph is None:
            raise C.StdlibError("%s: no glyph for U+%04X" % (face.name, cp))
        bounds, contours = face.glyph_points(glyph)
        if bounds is None or not contours:
            raise C.StdlibError("%s: U+%04X has no outline" % (face.name, cp))
        tokens = []
        for contour in contours:
            tokens += contour_path(contour)
        rows.append([str(style), str(cp)] + [str(2 * v) for v in bounds] + [" ".join(tokens)])
    return rows


def outlines_bytes(outline_faces):
    rows = []
    for style, face in outline_faces:
        rows += outline_rows(style, face)
    return C.tsv_bytes([OUTLINE_HEADER], rows)


def check_size(resources):
    total = sum(len(b) for b in resources)
    packed = sum(len(zlib.compress(b)) for b in resources)
    if total > MAX_UNCOMPRESSED:
        raise C.StdlibError("resources are %d bytes, more than %d" % (total, MAX_UNCOMPRESSED))
    if packed > MAX_COMPRESSED:
        raise C.StdlibError("resources compress to %d bytes, more than %d" % (packed, MAX_COMPRESSED))
    return total, packed


def _lock(pin, members, files, row_counts, outputs):
    return {
        "generator": "tools/stdlib/gen_fontmetrics.py",
        "upstream": pin["upstream"],
        "tag": pin["tag"],
        "commit": pin["commit"],
        "archive": {"url": pin["archive_url"], "sha256": pin["archive_sha256"]},
        "license": {"name": pin["license"], "file": pin["license_member"], "sha256": pin["license_sha256"]},
        "members": {m: C.sha256_bytes(files[m]) for m in sorted(members)},
        "rows": row_counts,
        "outputs": outputs,
    }


def generate(dejavu_archive, liberation_archive):
    """Return {path: bytes} for the three resources and the two lock files."""
    dv_members = sorted({m for _, _, p, m in FACES if p is DEJAVU})
    lb_members = sorted({m for _, _, p, m in FACES if p is LIBERATION})
    dv = read_archive(dejavu_archive, DEJAVU, dv_members)
    lb = read_archive(liberation_archive, LIBERATION, lb_members)
    files = dict(dv)
    files.update(lb)
    parsed = {}
    faces = []
    for family, style, pin, member in FACES:
        face = parsed.setdefault(member, Face(files[member], member.rsplit("/", 1)[1]))
        faces.append((family, style, face))
    resources = {}
    for path, first, count in ADVANCES_SETS:
        chosen = [(f, s, face) for f, s, face in faces if first <= f < first + count]
        upstreams = {pin["name"] for f, s, pin, _m in FACES if first <= f < first + count}
        if len(upstreams) != 1:
            raise C.StdlibError("%s would mix upstreams %s" % (C.rel_to_root(path), sorted(upstreams)))
        resources[path] = advances_bytes(chosen)
    resources[OUTLINES_PATH] = outlines_bytes([(style, parsed[member]) for style, member in OUTLINE_FACES])
    check_size(list(resources.values()))
    dv_outputs = {C.rel_to_root(p): C.sha256_bytes(resources[p]) for p in (ADVANCES_1_PATH, OUTLINES_PATH)}
    lb_outputs = {C.rel_to_root(ADVANCES_2_PATH): C.sha256_bytes(resources[ADVANCES_2_PATH])}
    rows = {}
    for family, style, pin, member in FACES:
        rows.setdefault(pin["name"], {})["%d/%d %s" % (family, style, member.rsplit("/", 1)[1])] = \
            len(parsed[member].cmap)
    dv_lock = _lock(DEJAVU, dv_members, files, rows[DEJAVU["name"]], dv_outputs)
    dv_lock["outline_rows"] = 2 * (OUTLINE_LAST - OUTLINE_FIRST + 1)
    lb_lock = _lock(LIBERATION, lb_members, files, rows[LIBERATION["name"]], lb_outputs)
    out = dict(resources)
    out[LOCK_DEJAVU] = C.lock_bytes(dv_lock)
    out[LOCK_LIBERATION] = C.lock_bytes(lb_lock)
    return out


def main(argv=None):
    p = argparse.ArgumentParser(description="Generate the built-in font metrics resources from the two pinned "
                                            "release archives (local files; nothing is downloaded)")
    p.add_argument("--dejavu-archive", required=True, help="local copy of " + DEJAVU["archive_url"])
    p.add_argument("--liberation-archive", required=True, help="local copy of " + LIBERATION["archive_url"])
    p.add_argument("--check", action="store_true",
                   help="read-only: verify the archives and that the committed resources and lock files match "
                        "what the generator produces; write nothing")
    args = p.parse_args(argv)
    out = generate(os.path.abspath(args.dejavu_archive), os.path.abspath(args.liberation_archive))
    if args.check:
        stale = [C.rel_to_root(path) for path, data in sorted(out.items())
                 if not os.path.isfile(path) or C.read_bytes(path) != data]
        stale += ["%s (retired, remove it)" % C.rel_to_root(path) for path in RETIRED_PATHS if os.path.exists(path)]
        if stale:
            raise C.StdlibError("out of date (rerun without --check): " + ", ".join(stale))
        print("ok: archives at pins %s and %s; resources and locks match" % (DEJAVU["tag"], LIBERATION["tag"]))
        return 0
    for path, data in sorted(out.items()):
        C.write_bytes(path, data)
        print("wrote %s (%d bytes)" % (C.rel_to_root(path), len(data)))
    for path in RETIRED_PATHS:
        if os.path.isfile(path):
            os.remove(path)
            print("removed %s (retired layout)" % C.rel_to_root(path))
    total, packed = check_size([out[p] for p in RESOURCE_PATHS])
    print("resources: %d bytes, %d compressed" % (total, packed))
    return 0


if __name__ == "__main__":
    sys.exit(C.run_main(main))
