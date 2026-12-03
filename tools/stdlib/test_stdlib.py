#!/usr/bin/env python3
"""Self-tests for stdlib_common (python3 -m unittest in tools/stdlib). Needs no upstream checkout,
except the optional all-icons check, which runs when the Open Iconic checkout is present."""
import os
import unittest
from decimal import Decimal

import stdlib_common as C


def absolute_points(d):
    """Independent reference: every coordinate pair of `d` as absolute (x, y), arcs by endpoint."""
    pts, cx, cy, sx, sy = [], Decimal(0), Decimal(0), Decimal(0), Decimal(0)
    for cmd, chunks in C._tokenize_path(d):
        up, rel = cmd.upper(), cmd.islower()
        if up == "Z":
            cx, cy = sx, sy
            continue
        for k, ch in enumerate(chunks):
            v = [Decimal(x) for x in ch]
            if up == "H":
                cx = cx + v[0] if rel else v[0]
            elif up == "V":
                cy = cy + v[0] if rel else v[0]
            else:
                ox, oy = cx, cy
                for i in range(0, len(v), 2) if up != "A" else (5,):
                    px, py = v[i], v[i + 1]
                    if rel:
                        px, py = ox + px, oy + py
                    pts.append((px, py))
                cx, cy = pts[-1]
                if up == "M" and k == 0:
                    sx, sy = cx, cy
                continue
            pts.append((cx, cy))
    return pts


class TranslateTest(unittest.TestCase):
    def check(self, d, tx, ty):
        t = C.translate_path(d, tx, ty)
        a, b = absolute_points(d), absolute_points(t)
        self.assertEqual(len(a), len(b), t)
        for (x1, y1), (x2, y2) in zip(a, b):
            self.assertEqual((x1 + Decimal(tx), y1 + Decimal(ty)), (x2, y2), t)
        return t

    def test_mixed(self):
        self.check("M0 0h5v3H1l2 2c1 1 2 1 3 0S9 1 10 1zm1 1a1 1 0 011 1z", "1", "2")
        self.check("m1 1l2 2-1 1z", "0", "1")
        self.check("M1 1L2 2 3 3Q4 4 5 5T6 6A2 2 0 1 1 7 7", "-1", "0.5")

    def test_exact(self):
        self.assertEqual(C.translate_path("M.55 0", "1", "0"), "M1.55 0")

    def test_zero_args(self):
        with self.assertRaises(C.StdlibError):
            C.translate_path("M1", "0", "0")


class SvgTest(unittest.TestCase):
    def icon(self, body, attrs=""):
        return C.svg_to_icon(('<svg xmlns="http://www.w3.org/2000/svg" width="8" height="8" %s>%s</svg>'
                              % (attrs, body)).encode())

    def test_path_translate(self):
        vb, d = self.icon('<path d="M0 0h1v1z" transform="translate(1 2)"/>', 'viewBox="0 0 8 8"')
        self.assertEqual((vb, d), ("0 0 8 8", "M1 2h1v1z"))

    def test_negative_translate_dropped_on_request(self):
        body = '<path d="M1 1h1v1z" transform="translate(-1 2)"/>'
        self.assertEqual(self.icon(body)[1], "M0 3h1v1z")
        self.assertEqual(self.icon(body.replace("-1 2", "-1"), "")[1], "M0 1h1v1z")
        args = ('<svg xmlns="http://www.w3.org/2000/svg" width="8" height="8">%s</svg>' % body).encode()
        self.assertEqual(C.svg_to_icon(args, drop_negative_translate=True)[1], "M1 3h1v1z")

    def test_viewbox_fallback_and_shapes(self):
        vb, d = self.icon('<rect width="2" height="3"/><circle cx="1" cy="1" r="1"/>')
        self.assertEqual(vb, "0 0 8 8")
        self.assertTrue(d.startswith("M0 0H2V3H0z M2 1A1 1"))

    def test_polygon(self):
        self.assertEqual(self.icon('<polygon points="0,0 4,0 4,4"/>')[1], "M0 0L4 0L4 4z")

    def test_group_translate(self):
        self.assertEqual(self.icon('<g transform="translate(1 1)"><path d="M0 0h1z"/></g>')[1], "M1 1h1z")

    def test_unsupported(self):
        with self.assertRaises(C.StdlibError):
            self.icon('<path d="M0 0" transform="rotate(5)"/>')
        with self.assertRaises(C.StdlibError):
            self.icon('<text>x</text>')


class OpenIconicTest(unittest.TestCase):
    def test_all_icons_translate_exactly(self):
        import xml.etree.ElementTree as ET
        import gen_openiconic as G
        svgdir = os.path.join(os.environ.get(G.ENV_VAR) or G.DEFAULT_CHECKOUT, "svg")
        if not os.path.isdir(svgdir):
            self.skipTest("no Open Iconic checkout")
        for fn in sorted(os.listdir(svgdir)):
            el = ET.fromstring(C.read_bytes(os.path.join(svgdir, fn)))
            _, d = C.svg_to_icon(C.read_bytes(os.path.join(svgdir, fn)), drop_negative_translate=True)
            orig = [c for c in el if C._local(c.tag) == "path"]
            self.assertEqual(len(orig), 1, fn)
            t = orig[0].get("transform")
            tx, ty = C._parse_translate(t) if t else (Decimal(0), Decimal(0))
            tx, ty = max(tx, Decimal(0)), max(ty, Decimal(0))  # spec/openiconic.md 1.1: negative parts dropped
            exp = [(x + tx, y + ty) for x, y in absolute_points(orig[0].get("d"))]
            self.assertEqual(exp, absolute_points(d), fn)


if __name__ == "__main__":
    unittest.main()
