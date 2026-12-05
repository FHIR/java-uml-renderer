#!/usr/bin/env python3
"""Tests for gen_fontmetrics (python3 -m unittest in tools/stdlib). The unit tests build small synthetic fonts and
archives; the archive check runs when FONTMETRICS_DEJAVU_ARCHIVE and FONTMETRICS_LIBERATION_ARCHIVE name local copies
of the two pinned release archives."""
import hashlib
import io
import os
import struct
import tarfile
import unittest

import gen_fontmetrics as G
import stdlib_common as C


# ---------------------------------------------------------------- a minimal TrueType writer

def cmap4(mapping):
    """A format 4 subtable mapping each code point to its glyph, one segment per code point plus the 0xFFFF end."""
    cps = sorted(mapping) + [0xFFFF]
    seg = len(cps)
    ends = cps
    starts = cps
    deltas = [((mapping.get(cp, 1) - cp) & 0xFFFF) if cp != 0xFFFF else 1 for cp in cps]
    body = struct.pack(">HHHHHHH", 4, 0, 0, 2 * seg, 0, 0, 0)
    body += struct.pack(">%dH" % seg, *ends) + b"\0\0" + struct.pack(">%dH" % seg, *starts)
    body += struct.pack(">%dH" % seg, *deltas) + struct.pack(">%dH" % seg, *([0] * seg))
    return body[:2] + struct.pack(">H", len(body)) + body[4:]


def cmap12(groups):
    body = struct.pack(">HHIII", 12, 0, 16 + 12 * len(groups), 0, len(groups))
    for first, last, glyph in groups:
        body += struct.pack(">III", first, last, glyph)
    return body


def cmap_table(subtables):
    """subtables: [((platform, encoding), bytes)]."""
    out = struct.pack(">HH", 0, len(subtables))
    offset = 4 + 8 * len(subtables)
    data = b""
    for (platform, encoding), sub in subtables:
        out += struct.pack(">HHI", platform, encoding, offset + len(data))
        data += sub
    return out + data


def simple_glyph(bounds, contours, instructions=b""):
    """contours: lists of (x, y, on); coordinates written as plain 16-bit deltas, flags without repeats."""
    ends, flags, xs, ys = [], [], [], []
    n, px, py = 0, 0, 0
    for contour in contours:
        for x, y, on in contour:
            flags.append(1 if on else 0)
            xs.append(x - px)
            ys.append(y - py)
            px, py = x, y
            n += 1
        ends.append(n - 1)
    out = struct.pack(">hhhhh", len(contours), *bounds)
    out += struct.pack(">%dH" % len(ends), *ends) + struct.pack(">H", len(instructions)) + instructions
    out += bytes(flags) + struct.pack(">%dh" % len(xs), *xs) + struct.pack(">%dh" % len(ys), *ys)
    return out


def font(advances, num_glyphs, cmap, glyphs=None, units=1000, ascent=800, descender=-200, gap=10):
    glyphs = glyphs or [b""] * num_glyphs
    glyf, offsets = b"", []
    for g in glyphs:
        offsets.append(len(glyf))
        glyf += g + (b"\0" if len(g) % 2 else b"")
    offsets.append(len(glyf))
    tables = {
        "head": struct.pack(">IIIIHH16xhhhhHHhhh", 0x10000, 0, 0, 0x5F0F3CF5, 0, units, 0, 0, 0, 0, 0, 0, 0, 1, 0),
        "hhea": struct.pack(">Ihhh", 0x10000, ascent, descender, gap) + b"\0" * 24 + struct.pack(">H", len(advances)),
        "maxp": struct.pack(">IH", 0x5000, num_glyphs),
        "hmtx": b"".join(struct.pack(">Hh", a, 0) for a in advances) + b"\0\0" * (num_glyphs - len(advances)),
        "cmap": cmap,
        "loca": b"".join(struct.pack(">I", o) for o in offsets),
        "glyf": glyf,
    }
    head = struct.pack(">IHHHH", 0x10000, len(tables), 0, 0, 0)
    offset = 12 + 16 * len(tables)
    body = b""
    for tag in sorted(tables):
        data = tables[tag]
        head += struct.pack(">4sIII", tag.encode(), 0, offset + len(body), len(data))
        body += data + b"\0" * (-len(data) % 4)
    return head + body


class FaceTest(unittest.TestCase):
    def test_head_hhea_and_long_metric_rule(self):
        cmap = cmap_table([((3, 1), cmap4({0x41: 1, 0x42: 2, 0x43: 3}))])
        f = G.Face(font([500, 600], 4, cmap), "t")
        self.assertEqual((f.units_per_em, f.ascent, f.descender, f.line_gap), (1000, 800, -200, 10))
        self.assertEqual(f.cmap, {0x41: 1, 0x42: 2, 0x43: 3})
        # glyphs 2 and 3 are past the long metrics: they take the last long advance
        self.assertEqual([f.advance(g) for g in range(4)], [500, 600, 600, 600])

    def test_cmap_preference_glyph_zero_and_surrogates(self):
        bmp = cmap4({0x41: 1, 0x42: 0})
        full = cmap12([(0x41, 0x41, 2), (0xD800, 0xD801, 1), (0x1F600, 0x1F601, 1)])
        f = G.Face(font([500], 3, cmap_table([((3, 1), bmp), ((3, 10), full)])), "t")
        # (3,10) wins over (3,1); surrogate code points are dropped
        self.assertEqual(f.cmap, {0x41: 2, 0x1F600: 1, 0x1F601: 2})
        f = G.Face(font([500], 3, cmap_table([((3, 1), bmp)])), "t")
        self.assertEqual(f.cmap, {0x41: 1})  # glyph 0 means absent
        f = G.Face(font([500], 3, cmap_table([((1, 0), bmp), ((0, 3), cmap4({0x43: 2}))])), "t")
        self.assertEqual(f.cmap, {0x43: 2})

    def test_rejects_unsupported(self):
        with self.assertRaises(C.StdlibError):
            G.Face(font([500], 2, cmap_table([((1, 0), cmap4({0x41: 1}))])), "t")
        with self.assertRaises(C.StdlibError):
            G.Face(font([500], 2, cmap_table([((3, 1), struct.pack(">HHH", 6, 6, 0))])), "t")
        with self.assertRaises(C.StdlibError):
            G.Face(font([500], 2, cmap_table([((3, 1), cmap4({0x41: 7}))])), "t")
        with self.assertRaises(C.StdlibError):
            G.Face(b"OTTO" + b"\0" * 20, "t")


class GlyphTest(unittest.TestCase):
    def test_simple_glyph_round_trip(self):
        contours = [[(0, 0, True), (100, 0, True), (100, 100, False)], [(10, 10, False), (20, 30, False)]]
        bounds, got = G.parse_simple_glyph(simple_glyph((0, 0, 100, 100), contours, b"\1\2"), "g")
        self.assertEqual(bounds, (0, 0, 100, 100))
        self.assertEqual(got, contours)

    def test_repeated_flags_and_short_coordinates(self):
        # three on-curve points: flag 0x01|0x02|0x04|0x10|0x20 (x and y short positive) repeated twice more
        flags = bytes([0x3F, 2])
        g = struct.pack(">hhhhh", 1, 0, 0, 9, 9) + struct.pack(">HH", 2, 0) + flags + bytes([1, 3, 5]) + bytes([2, 2, 2])
        _, contours = G.parse_simple_glyph(g, "g")
        self.assertEqual(contours, [[(1, 2, True), (4, 4, True), (9, 6, True)]])

    def test_composite_and_truncation_rejected(self):
        with self.assertRaises(C.StdlibError):
            G.parse_simple_glyph(struct.pack(">hhhhh", -1, 0, 0, 1, 1) + b"\0" * 8, "g")
        with self.assertRaises(C.StdlibError):
            G.parse_simple_glyph(struct.pack(">hhhhh", 1, 0, 0, 1, 1) + struct.pack(">HH", 3, 0) + b"\1", "g")

    def test_contour_paths(self):
        self.assertEqual(" ".join(G.contour_path([(0, 0, True), (10, 0, True), (10, 10, True)])),
                         "M 0 0 L 20 0 L 20 20 L 0 0 Z")
        # an off-curve run gets implied on-curve midpoints, the closing curve returns to the start
        self.assertEqual(" ".join(G.contour_path([(0, 0, True), (10, 0, False), (10, 10, False)])),
                         "M 0 0 Q 20 0 20 10 Q 20 20 0 0 Z")
        # starting off curve: start at the last on-curve point
        self.assertEqual(" ".join(G.contour_path([(10, 0, False), (10, 10, True), (0, 0, True)])),
                         "M 0 0 Q 20 0 20 20 L 0 0 Z")
        # only off-curve points: start at the implied midpoint of the last and first
        self.assertEqual(" ".join(G.contour_path([(0, 0, False), (10, 0, False), (10, 10, False), (0, 10, False)])),
                         "M 0 10 Q 0 0 10 0 Q 20 0 20 10 Q 20 20 10 20 Q 0 20 0 10 Z")

    def test_face_outline_rows(self):
        cps = {cp: 1 for cp in range(G.OUTLINE_FIRST, G.OUTLINE_LAST + 1)}
        glyph = simple_glyph((0, 0, 10, 20), [[(0, 0, True), (10, 0, True), (5, 20, True)]])
        f = G.Face(font([500, 600], 2, cmap_table([((3, 1), cmap4(cps))]), [b"", glyph]), "t")
        rows = G.outline_rows(1, f)
        self.assertEqual(len(rows), 94)
        self.assertEqual(rows[0], ["1", "33", "0", "0", "20", "40", "M 0 0 L 20 0 L 10 40 L 0 0 Z"])
        f = G.Face(font([500], 2, cmap_table([((3, 1), cmap4(cps))])), "t")
        with self.assertRaises(C.StdlibError):
            G.outline_rows(0, f)  # an empty glyph has no outline


class ResourceTest(unittest.TestCase):
    def test_advances_layout(self):
        cmap = cmap_table([((3, 10), cmap12([(0x20, 0x21, 1), (0x10000, 0x10000, 2)]))])
        f = G.Face(font([300, 400, 500], 3, cmap, units=2048, ascent=1900, descender=-480, gap=67), "t")
        data = G.advances_bytes([(0, 0, f), (0, 1, f)])
        self.assertEqual(data[:8], b"UFMT\0\1\0\2")
        self.assertEqual(struct.unpack_from(">BBHhhhI", data, 8), (0, 0, 2048, 1900, -480, 67, 3))
        rows = [struct.unpack_from(">IH", data, 22 + 6 * i) for i in range(3)]
        self.assertEqual(rows, [(0x20, 400), (0x21, 500), (0x10000, 500)])
        self.assertEqual(struct.unpack_from(">BB", data, 22 + 18), (0, 1))
        with self.assertRaises(C.StdlibError):
            G.advances_bytes([(0, 1, f), (0, 0, f)])
        with self.assertRaisesRegex(C.StdlibError, "consecutive families"):
            G.advances_bytes([(2, 0, f), (2, 1, f), (2, 2, f), (2, 3, f), (4, 0, f)])
        later = G.advances_bytes([(2, s, f) for s in range(4)])
        self.assertEqual(struct.unpack_from(">BB", later, 8), (2, 0))

    def test_each_resource_comes_from_one_upstream(self):
        # decision 1402: every resource file is derived from exactly one upstream, so it is under one licence
        covered = []
        for path, first, count in G.ADVANCES_SETS:
            upstreams = {pin["name"] for f, _s, pin, _m in G.FACES if first <= f < first + count}
            self.assertEqual(len(upstreams), 1, path)
            covered += range(first, first + count)
        self.assertEqual(covered, sorted({f for f, _s, _p, _m in G.FACES}))
        self.assertEqual({G.DEJAVU["name"]}, {pin["name"] for f, _s, pin, m in G.FACES
                                              if m in dict((m2, s2) for s2, m2 in G.OUTLINE_FACES)})
        self.assertEqual(sorted(G.RESOURCE_PATHS), sorted({p for p, _f, _c in G.ADVANCES_SETS} | {G.OUTLINES_PATH}))

    def test_size_limits(self):
        self.assertEqual(G.check_size([b"a" * 10])[0], 10)
        with self.assertRaises(C.StdlibError):
            G.check_size([b"\0" * (G.MAX_UNCOMPRESSED + 1)])
        with self.assertRaises(C.StdlibError):
            G.check_size([os.urandom(G.MAX_COMPRESSED + 1024)])


class ArchiveTest(unittest.TestCase):
    def archive(self, members):
        buf = io.BytesIO()
        with tarfile.open(fileobj=buf, mode="w:gz") as tar:
            for name, data in members.items():
                info = tarfile.TarInfo(name)
                info.size = len(data)
                info.mtime = 0
                tar.addfile(info, io.BytesIO(data))
        return buf.getvalue()

    def pin(self, archive, licence):
        return {"name": "Test", "archive_url": "x", "archive_sha256": hashlib.sha256(archive).hexdigest(),
                "license_member": "t/LICENSE", "license_sha256": hashlib.sha256(licence).hexdigest()}

    def write(self, data):
        import tempfile
        d = tempfile.mkdtemp()
        path = os.path.join(d, "a.tar.gz")
        with open(path, "wb") as f:
            f.write(data)
        self.addCleanup(lambda: (os.remove(path), os.rmdir(d)))
        return path

    def test_reads_only_named_members_after_verifying(self):
        data = self.archive({"t/LICENSE": b"licence", "t/a.ttf": b"A", "t/b.ttf": b"B"})
        path = self.write(data)
        pin = self.pin(data, b"licence")
        self.assertEqual(G.read_archive(path, pin, ["t/a.ttf"]), {"t/LICENSE": b"licence", "t/a.ttf": b"A"})
        with self.assertRaisesRegex(C.StdlibError, "missing members t/c.ttf"):
            G.read_archive(path, pin, ["t/c.ttf"])
        with self.assertRaisesRegex(C.StdlibError, "but the pin is"):
            G.read_archive(path, dict(pin, archive_sha256="0" * 64), ["t/a.ttf"])
        with self.assertRaisesRegex(C.StdlibError, "licence SHA-256"):
            G.read_archive(path, dict(pin, license_sha256="0" * 64), ["t/a.ttf"])
        with self.assertRaisesRegex(C.StdlibError, "no Test archive"):
            G.read_archive(path + ".missing", pin, ["t/a.ttf"])


class PinnedArchivesTest(unittest.TestCase):
    """The committed resources and locks are what the pinned archives produce, and a rerun is byte-identical."""

    def test_archives_match_committed_outputs(self):
        dv = os.environ.get("FONTMETRICS_DEJAVU_ARCHIVE")
        lb = os.environ.get("FONTMETRICS_LIBERATION_ARCHIVE")
        if not dv or not lb:
            self.skipTest("FONTMETRICS_DEJAVU_ARCHIVE and FONTMETRICS_LIBERATION_ARCHIVE not set")
        first = G.generate(dv, lb)
        self.assertEqual(first, G.generate(dv, lb))
        for path, data in first.items():
            self.assertEqual(C.read_bytes(path), data, path)
        self.assertEqual(sorted(first), sorted(G.RESOURCE_PATHS + (G.LOCK_DEJAVU, G.LOCK_LIBERATION)))
        for path in G.RETIRED_PATHS:
            self.assertFalse(os.path.exists(path), path)
        total, packed = G.check_size([first[p] for p in G.RESOURCE_PATHS])
        self.assertLessEqual(total, G.MAX_UNCOMPRESSED)
        self.assertLessEqual(packed, G.MAX_COMPRESSED)
        # both archived licences are reproduced verbatim in the notices
        notices = C.read_bytes(os.path.join(C.ROOT, "THIRD-PARTY-NOTICES.md")).decode("utf-8")
        for archive, pin in ((dv, G.DEJAVU), (lb, G.LIBERATION)):
            licence = G.read_archive(archive, pin, [])[pin["license_member"]].decode("utf-8")
            self.assertIn("```\n" + licence + "```\n", notices, pin["name"])


class NoticesTest(unittest.TestCase):
    def test_notices_name_the_pins_resources_and_locks(self):
        notices = C.read_bytes(os.path.join(C.ROOT, "THIRD-PARTY-NOTICES.md")).decode("utf-8")
        for pin in (G.DEJAVU, G.LIBERATION):
            for value in (pin["commit"], pin["archive_sha256"], pin["license_sha256"]):
                self.assertIn(value, notices)
        for path in G.RESOURCE_RELS + ("tools/stdlib/lock/fontmetrics-dejavu.lock.json",
                                       "tools/stdlib/lock/fontmetrics-liberation.lock.json"):
            self.assertIn(path, notices)

    def test_each_notice_section_names_only_its_own_resources(self):
        notices = C.read_bytes(os.path.join(C.ROOT, "THIRD-PARTY-NOTICES.md")).decode("utf-8")
        own = {"DejaVu Fonts": (G.ADVANCES_1_REL, G.OUTLINES_REL), "Liberation Fonts": (G.ADVANCES_2_REL,)}
        for heading, rels in own.items():
            section = notices.split("\n## " + heading + "\n", 1)[1].split("\n```\n", 1)[0]
            for rel in G.RESOURCE_RELS:
                if rel in rels:
                    self.assertIn(rel, section, heading)
                else:
                    self.assertNotIn(rel.rsplit("/", 2)[1] + "/", section, heading)

    def test_resource_paths_avoid_restricted_names(self):
        restricted = ("bitstream", "vera", "tavmjong", "arev", "liberation", "arimo", "tinos", "cousine", "dejavu")
        for rel in G.RESOURCE_RELS:
            for name in restricted:
                self.assertNotIn(name, rel.lower())
        header = C.read_bytes(G.OUTLINES_PATH).split(b"\n", 1)[0].decode("ascii").lower()
        for name in restricted:
            self.assertNotIn(name, header)


if __name__ == "__main__":
    unittest.main()
