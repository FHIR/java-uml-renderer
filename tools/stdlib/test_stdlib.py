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


class ArchimateSpritesTest(unittest.TestCase):
    SVG = (b'<?xml version="1.0"?><svg width="19.995mm" height="19.928mm" viewBox="0 0 19.995 19.928" '
           b'xmlns="http://www.w3.org/2000/svg"><g transform="translate(-60.011 -120.11)">'
           b'<rect x="60.011" y="120.11" width="19.995" height="19.928" fill="none"/>'
           b'<path d="m73.74 123.61z" stop-color="#000000" stroke-linecap="round"/></g></svg>')

    def test_convert_keeps_only_geometry(self):
        import gen_archimate_sprites as G
        w, h, svg = G.convert(self.SVG)
        self.assertEqual((w, h), (20, 20))
        self.assertEqual(svg, '<svg viewBox="0 0 19.995 19.928"><g transform="translate(-60.011 -120.11)">'
                              '<path d="m73.74 123.61z"/></g></svg>')

    def test_size_is_rounded_up_independently(self):
        import gen_archimate_sprites as G
        w, h, _ = G.convert(self.SVG.replace(b"19.928", b"20.011").replace(b"19.995", b"19.984"))
        self.assertEqual((w, h), (20, 21))

    def test_unsupported_things_stop_the_run(self):
        import gen_archimate_sprites as G
        with self.assertRaises(C.StdlibError):
            G.convert(self.SVG.replace(b"translate(-60.011 -120.11)", b"skewX(3)"))
        with self.assertRaises(C.StdlibError):
            G.convert(self.SVG.replace(b"<path", b"<polygon points='0,0'"))
        with self.assertRaises(C.StdlibError):
            G.convert(self.SVG.replace(b'viewBox="0 0 19.995 19.928"', b'viewBox="1 1 19.995 19.928"'))

    def test_aliases(self):
        import gen_archimate_sprites as G
        self.assertEqual(len(G.ALIASES), 8)
        self.assertEqual(G.ALIASES["technology-system-software"], "technology-systemsoftware")

    def test_checkout_matches_committed_resource(self):
        import gen_archimate_sprites as G
        checkout = os.environ.get(G.ENV_VAR) or G.DEFAULT_CHECKOUT
        if not os.path.isdir(checkout):
            self.skipTest("no Archimate-PlantUML checkout")
        C.verify_checkout(checkout, G.PINNED_COMMIT, [G.SPRITE_DIR, G.LICENSE_FILE])
        resource, lock = G.build(checkout)
        self.assertEqual(resource, C.read_bytes(G.RESOURCE_PATH))
        self.assertEqual(lock, C.read_bytes(G.LOCK_PATH))
        rows = [l.split("\t") for l in resource.decode().splitlines() if not l.startswith("#")]
        self.assertEqual(len([r for r in rows if r[0] != "@alias"]), 61)
        self.assertEqual(len([r for r in rows if r[0] == "@alias"]), 8)


class ArchimatePumlTest(unittest.TestCase):
    def test_file_list_is_closed(self):
        import gen_archimate_puml as G
        self.assertEqual(len(G.EXPECTED), 9)
        self.assertIn("Archimate.puml", G.EXPECTED)
        self.assertIn("themes/shared_style.puml", G.EXPECTED)
        self.assertEqual(sorted(G.EXPECTED), sorted(set(G.EXPECTED)))

    def test_index_lists_sorted_paths_after_a_comment(self):
        import gen_archimate_puml as G
        text = G.index_bytes(["b/x.puml", "A.puml"]).decode()
        lines = text.splitlines()
        self.assertTrue(lines[0].startswith("# "))
        self.assertEqual(lines[1:], ["A.puml", "b/x.puml"])

    def test_checkout_matches_committed_resources(self):
        import gen_archimate_puml as G
        checkout = os.environ.get(G.ENV_VAR) or G.DEFAULT_CHECKOUT
        if not os.path.isdir(checkout):
            self.skipTest("no Archimate-PlantUML checkout")
        C.verify_checkout(checkout, G.PINNED_COMMIT, [G.SOURCE_DIR, G.LICENSE_FILE])
        files, lock = G.build(checkout)
        self.assertEqual(lock, C.read_bytes(G.LOCK_PATH))
        self.assertEqual(G.existing_files(), sorted(files))
        for rel, data in files.items():
            self.assertEqual(data, C.read_bytes(os.path.join(G.RESOURCE_DIR, *rel.split("/"))), rel)
        # verbatim: the library files are the upstream blobs, byte for byte
        for rel in G.EXPECTED:
            self.assertEqual(files[rel], C.blob_bytes(checkout, G.PINNED_COMMIT, G.SOURCE_DIR + "/" + rel))


class MaterialTest(unittest.TestCase):
    GOOGLE = (b'<svg xmlns="http://www.w3.org/2000/svg" enable-background="new 0 0 24 24" height="24" '
              b'viewBox="0 0 24 24" width="24"><g><rect fill="none" height="24" width="24"/></g>'
              b'<g><path d="M0 0h24v24H0z" fill="none" opacity=".1"/><rect height="2" width="12" x="1" y="21"/>'
              b'<circle cx="12" cy="12" r="2"/><circle cx="3" cy="3" r="1" fill="none"/>'
              b'<polygon points="1,1 3,1 3,3"/></g></svg>')

    def test_google_keeps_only_drawn_shapes(self):
        import gen_material as G
        self.assertEqual(G.google_svg_to_path(self.GOOGLE),
                         "M1 21H13V23H1z M14 12A2 2 0 1 0 10 12A2 2 0 1 0 14 12z M1 1L3 1L3 3z")

    def test_google_matrix_on_a_rect(self):
        import gen_material as G
        svg = (b'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><rect height="2" width="4" x="1" y="2" '
               b'transform="matrix(0 1 -1 0 10 0)"/></svg>')
        # a quarter turn: (x, y) -> (-y + 10, x)
        self.assertEqual(G.google_svg_to_path(svg), "M8 1L8 5L6 5L6 1z")

    def test_google_unhandled_things_stop_the_run(self):
        import gen_material as G
        base = b'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">%s</svg>'
        for bad in (b'<path d="M0 0h1v1z" opacity=".5"/>', b'<path d="M0 0h1v1z" style="x:y"/>',
                    b'<ellipse cx="1" cy="1" rx="1" ry="2"/>', b'<path d="M0 0h1v1z" transform="rotate(5)"/>',
                    b'<g transform="translate(1 1)"><path d="M0 0h1v1z"/></g>', b'<path d="M0 0h1v1z" fill="red"/>',
                    b'<rect fill="none" width="1" height="1"/>'):
            with self.assertRaises(C.StdlibError, msg=bad):
                G.google_svg_to_path(base % bad)
        with self.assertRaises(C.StdlibError):
            G.google_svg_to_path(b'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 20 20"><path d="M0 0z"/></svg>')

    def test_community_path_and_names(self):
        import gen_material as G
        svg = (b'<?xml version="1.0" encoding="UTF-8"?><!DOCTYPE svg PUBLIC "-//W3C//DTD SVG 1.1//EN" '
               b'"http://www.w3.org/Graphics/SVG/1.1/DTD/svg11.dtd"><svg xmlns="http://www.w3.org/2000/svg" '
               b'version="1.1" width="24" height="24" viewBox="0 0 24 24"><path d="M22,18V22H18z" /></svg>')
        self.assertEqual(G.community_svg_to_path(svg), "M22,18V22H18z")
        self.assertEqual(G.community_name("key-variant.svg"), "key_variant")
        self.assertEqual(G.community_name("brightness-1.svg"), "brightness_1")
        with self.assertRaises(C.StdlibError):
            G.community_name("3d-rotation.svg")

    def test_community_authors(self):
        import gen_material as G
        meta = b'[{"name": "a-b", "author": "Google"}, {"name": "c", "author": "Austin Andrews"}]'
        got = G.community_authors(meta, ["a_b", "c", "d"])
        self.assertEqual(got["google"], ["a_b"])
        self.assertEqual(got["counts"], {"(not in meta.json)": 1, "Austin Andrews": 1, "Google": 1})
        with self.assertRaises(C.StdlibError):
            G.community_authors(b"{", [])

    def test_checkouts_match_committed_resources(self):
        import gen_material as G
        com = os.environ.get(G.COMMUNITY_ENV) or G.COMMUNITY_DEFAULT
        goo = os.environ.get(G.GOOGLE_ENV) or G.GOOGLE_DEFAULT
        if not os.path.isdir(com) or not os.path.isdir(goo):
            self.skipTest("no material checkouts")
        C.verify_checkout(com, G.COMMUNITY_COMMIT, ["svg", G.LICENSE_FILE])
        C.verify_checkout(goo, G.GOOGLE_COMMIT, ["src", G.LICENSE_FILE])
        resource, com_lock, google_lock = G.build(com, goo)
        self.assertEqual(resource, C.read_bytes(G.RESOURCE_PATH))
        self.assertEqual(com_lock, C.read_bytes(G.LOCK_COMMUNITY))
        self.assertEqual(google_lock, C.read_bytes(G.LOCK_GOOGLE))
        rows = [l.split("\t") for l in resource.decode().splitlines() if not l.startswith("#")]
        self.assertEqual(len(rows), 2119)
        self.assertEqual(len([r for r in rows if r[1] == "google"]), 355)
        self.assertEqual(len([r for r in rows if r[1] == "community"]), 1764)
        names = {r[0] for r in rows}
        self.assertTrue({"key", "key_variant", "qrcode", "ruler"} <= names)
        self.assertFalse({"vpn_key", "qr_code", "straighten", "cog", "key-variant"} & names)
        self.assertEqual(dict((r[0], r[1]) for r in rows)["key"], "google")
        self.assertEqual(dict((r[0], r[1]) for r in rows)["key_variant"], "community")


class BlobTest(unittest.TestCase):
    """Generators read the pinned commit's blobs, so a working tree that git status does not show cannot leak in."""

    def test_blobs_ignore_a_hidden_working_tree_change(self):
        import subprocess
        import tempfile
        with tempfile.TemporaryDirectory() as repo:
            def git(*a):
                subprocess.run(["git", "-C", repo, "-c", "user.name=t", "-c", "user.email=t@example.invalid"] + list(a),
                               check=True, capture_output=True)
            git("init", "--quiet")
            os.makedirs(os.path.join(repo, "svg"))
            with open(os.path.join(repo, "svg", "a.svg"), "wb") as f:
                f.write(b"committed")
            with open(os.path.join(repo, "svg", "b.txt"), "wb") as f:
                f.write(b"other")
            git("add", ".")
            git("commit", "--quiet", "-m", "x")
            commit = subprocess.run(["git", "-C", repo, "rev-parse", "HEAD"], capture_output=True,
                                    text=True).stdout.strip()
            git("update-index", "--assume-unchanged", "svg/a.svg")
            with open(os.path.join(repo, "svg", "a.svg"), "wb") as f:
                f.write(b"edited")
            self.assertEqual(C.list_blobs(repo, commit, "svg", ".svg"), ["svg/a.svg"])
            self.assertEqual(C.blob_bytes(repo, commit, "svg/a.svg"), b"committed")
            with self.assertRaises(C.StdlibError):
                C.blob_bytes(repo, commit, "svg/missing.svg")


if __name__ == "__main__":
    unittest.main()
