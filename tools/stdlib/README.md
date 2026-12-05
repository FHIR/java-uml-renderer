# tools/stdlib

Rerunnable generators for third-party icon, library and font metrics data that ships inside the core jar
([decision 1300](../../docs/decisions/1300-standard-library-icons-and-scope.md), items 2 to 4). Python 3,
standard library only. Each generator reads a **pinned upstream checkout** (outside this repository, never
committed), writes resources under `org.hl7.fhir.uml.core/src/main/resources/`, and writes a lock file under
`tools/stdlib/lock/`. Generated resources and lock files are committed because they ship.

Clean room: only SVG sources read from the upstream's own repository are used. PlantUML's packaged copies
of any library are never read.

## Open Iconic (WP-5.3)

```sh
python3 tools/stdlib/gen_openiconic.py            # generate (clones the checkout if missing)
python3 tools/stdlib/gen_openiconic.py --check    # read-only: checkout at pin, outputs match, nothing written
python3 tools/stdlib/gen_openiconic.py --checkout /path/to/open-iconic
```

- **Upstream:** https://github.com/iconic/open-iconic, pinned in `gen_openiconic.py` (`PINNED_COMMIT`). Icons are
  MIT (`ICON-LICENSE`); the font files (SIL OFL) are not used. Only `svg/*.svg` is read.
- **Checkout location:** `--checkout`, else `$OPEN_ICONIC_DIR`, else the sibling directory `../open-iconic`.
  If it is missing, generate mode clones it and checks out the pin; `--check` never clones.
- **Refuses to run** unless the checkout's `HEAD` equals the pin and `svg/` and `ICON-LICENSE` have no local
  changes. To move the pin, edit `PINNED_COMMIT`, check out that commit, regenerate, review the diff, and update
  `THIRD-PARTY-NOTICES.md`.
- **Output:** `org/hl7/fhir/uml/text/openiconic/icons.tsv`, `#` comment header, then one line per icon,
  sorted by name: `name<TAB>viewBox<TAB>path data`. Upstream `translate()` transforms are baked into the path
  data; any other transform or unexpected element stops the run. All 223 upstream icons are included.
- **Lock file:** `lock/open-iconic.lock.json`: upstream URL, commit, licence (SPDX, file, SHA-256), SHA-256 of
  every consumed upstream SVG, SHA-256 of each generated resource.
- **Determinism:** sorted order, LF newlines, UTF-8, no timestamps. Running it twice gives identical bytes.

## Archimate sprites (WP-5.3)

```sh
python3 tools/stdlib/gen_archimate_sprites.py            # generate
python3 tools/stdlib/gen_archimate_sprites.py --check    # read-only: checkout at pin, outputs match, nothing written
```

- **Upstream:** https://github.com/plantuml-stdlib/Archimate-PlantUML (MIT), pinned in the generator
  (`PINNED_COMMIT`, v3.2.3). Only `dist/plantuml/src/main/resources/sprites/archimate/*.svg` is read.
- **Checkout location:** `$ARCHIMATE_PLANTUML_DIR`, else the sibling directory `../Archimate-PlantUML`. Generate mode clones it
  when missing (`--check` never does). It refuses a checkout whose `HEAD` is not the pin.
- **Output:** `org/hl7/fhir/uml/text/sprites/archimate.tsv`: one line per sprite, `name<TAB>width<TAB>height<TAB>svg`
  (viewBox, group and path transforms and path data only; presentation attributes are dropped because the renderer
  paints sprites itself), then `@alias<TAB>alias<TAB>target` for the 8 hyphenated alternative names.
- **Lock file:** `lock/archimate-sprites.lock.json`: commit, SHA-256 of each consumed SVG, the alias table, SHA-256
  of the resource. Reruns are byte-identical.

## Archimate library files (WP-5.6)

```sh
python3 tools/stdlib/gen_archimate_puml.py            # generate
python3 tools/stdlib/gen_archimate_puml.py --check    # read-only: checkout at pin, outputs match, nothing written
```

- **Upstream:** the same Archimate-PlantUML checkout and pin as the sprites (MIT). Only
  `dist/plantuml-stdlib/stdlib/archimate/*.puml` and `themes/*.puml` are read, as the pinned commit's blobs. The
  repository's root-level `Archimate.puml` (a stub that includes a URL), the README and `_examples_/` are not used.
- **Output:** `org/hl7/fhir/uml/preproc/stdlib/archimate/`: the 9 library files **byte for byte** (so
  `!include <archimate/Archimate>` runs the upstream macros through the preprocessor's macro subset), plus
  `index.txt`, the sorted list of those files that `StandardLibrary` reads because a class path cannot be listed.
  The directory is replaced as a whole; a file that is not in the generator's list fails the run.
- **Lock file:** `lock/archimate-puml.lock.json`: commit, SHA-256 of each source and output, the index.
- `ArchimateVersion()` therefore says `3.2.1` (the constant inside the v3.2.3 file); the oracle's own copy says `3.2.2`
  ([decision 1313](../../docs/decisions/1313-stdlib-spec.md) item 5).

## Material icons (WP-5.6 step 3)

```sh
python3 tools/stdlib/gen_material.py            # generate
python3 tools/stdlib/gen_material.py --check    # read-only: both checkouts at their pins, outputs match, nothing written
python3 tools/stdlib/gen_material.py --checkout /path/to/MaterialDesign-SVG --google-checkout /path/to/material-design-icons
```

- **Upstreams** ([decisions 1348, 1349](../../docs/decisions/1349-material-spec.md), [spec](../../docs/spec/material.md)):
  - community `Templarian/MaterialDesign-SVG`, tag `v2.1.19` (commit `78b94a6f95896c0f618b888f95d5cfd6b3e94b5e`, MIT):
    `svg/*.svg`. Its 2,119 names (hyphen written as underscore) are the valid `<material/name>` names, the reference
    tool's list.
  - Google `google/material-design-icons` at commit `10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7` (Apache-2.0):
    `src/*/*/materialicons/24px.svg`, read only for the 355 names the community set also has. Names only Google has are
    not valid (the reference tool rejects them) and are not read.
- **Checkout locations:** community `--checkout`, else `$MATERIAL_COMMUNITY_DIR`, else the sibling `../MaterialDesign-SVG`
  (generate mode clones it when missing; the checkout must be at the tag's commit: `git -C ../MaterialDesign-SVG checkout v2.1.19`);
  Google `--google-checkout`, else `$MATERIAL_GOOGLE_DIR`, else `../material-design-icons` (never cloned by the tool; the
  error message prints a sparse-clone recipe, about 2,170 small files). It **refuses** either checkout that is not at its
  pin or has local changes under the files read, and reads the pinned commit's blobs, not the working tree.
- **Output:** `org/hl7/fhir/uml/text/material/icons.tsv`, `#` header, then one line per icon sorted by name:
  `name<TAB>source<TAB>path data`, `source` being `google` (355) or `community` (1,764): the record of where each icon
  came from. All icons are on the 24-unit grid.
- **Conversion:** community: the one `<path>`. Google: `path`, `rect`, `circle`, `polygon` to path data; shapes with
  `fill="none"` (the invisible frame, the 0.1-opacity helper shapes) dropped; a `matrix()` transform on a `rect` (`gavel`,
  `percent`) applied to its corners. Anything else stops the run: a shared name must convert exactly and never falls back to the community
  drawing.
- **Lock files:** one per upstream, `lock/material-community.lock.json` and `lock/material-google.lock.json`: URL, tag, commit,
  licence (SPDX, file, SHA-256), SHA-256 of each consumed SVG, the names drawn from that upstream, the SHA-256 of the resource.
  The community lock also carries the SHA-256 of the full name list; the Google lock counts the files not read.
- **Brand logos:** the community set contains third-party brand logos (`twitter`, `facebook`, `github_circle`, ...). They are
  bundled for parity with the reference tool ([decision 1355](../../docs/decisions/1355-material-implementation.md)).

## Built-in font metrics (WP-7.4)

```sh
python3 tools/stdlib/gen_fontmetrics.py --dejavu-archive DIR/dejavu-fonts-ttf-2.37.tar.bz2 \
    --liberation-archive DIR/liberation-fonts-ttf-2.1.5.tar.gz            # generate
python3 tools/stdlib/gen_fontmetrics.py --check --dejavu-archive ... --liberation-archive ...   # read-only
```

- **Upstreams** ([decision 1395](../../docs/decisions/1395-font-metrics-design.md), [spec](../../docs/spec/font-metrics.md)
  section 5): the DejaVu Fonts 2.37 and Liberation Fonts 2.1.5 TTF **release archives**, pinned in the generator by
  tag, commit, archive URL and SHA-256, and licence file SHA-256. The generator **never downloads**: it reads explicit
  local copies, which live outside this repository (never committed). Fetch exactly the two archive URLs printed by
  `--help` into a new empty directory and pass their paths.
- **Verification before parsing:** the archive SHA-256, then the archived `LICENSE` SHA-256. Only the named tar members
  are read, in memory, nothing is extracted to disk. Allowlist: DejaVu Sans and Sans Mono, regular, bold, oblique and
  bold oblique; Liberation Sans, Serif and Mono, regular, bold, italic and bold italic. The archive's Math face is not
  read.
- **Tables read:** `head`, `hhea`, `maxp`, `hmtx`, `cmap` (format 4 or 12 from the first of (3,10), (0,4), (3,1),
  (0,3)), and `loca`/`glyf` simple glyphs for the outlines. Glyph 0 and surrogate code points are dropped. An
  unsupported format, a composite outline glyph or a malformed table stops the run.
- **Output:** one resource directory per upstream, so that every file is derived from one upstream and is under one
  licence ([decision 1402](../../docs/decisions/1402-font-metrics-review-fixes.md)).
  `org/hl7/fhir/uml/text/fontmetrics/set-1/` holds the DejaVu-derived `advances.bin` (families 0 and 1, 8 faces) and
  `spot-outlines.tsv` (printable ASCII outlines of the default sans regular and bold, 188 rows, coordinates doubled so
  implied midpoints stay integers); `set-2/` holds the Liberation-derived `advances.bin` (families 2 to 4, 12 faces).
  Together 20 faces and 62,210 rows of advance widths and `hhea` vertical metrics, big-endian, format in the spec.
  Neutral directory names and numeric family IDs; no font names, hinting programs or font files. A run removes the
  retired single-file layout (`fontmetrics/advances.bin`, `fontmetrics/spot-outlines.tsv`), which `--check` reports.
  Size limits are enforced over the three resources: 512 KiB uncompressed and 192 KiB deflated, currently 428,275 bytes
  uncompressed. The generator measures the compressed size with Python's `zlib.compress` at the default level:
  126,517 bytes, which includes each file's 2-byte zlib header and 4-byte checksum. The core test
  `BuiltInTextMeasurerTest` measures raw deflate data with Java's `Deflater` at the same level, as a jar entry stores
  it: 126,499 bytes, the figure in decision 1402. The 18 bytes between them are those three headers and checksums.
- **Lock files:** `lock/fontmetrics-dejavu.lock.json` and `lock/fontmetrics-liberation.lock.json`: upstream URL, tag,
  commit, archive URL and SHA-256, licence member and SHA-256, the SHA-256 of each font member read, the row count of
  each face, and the SHA-256 of that upstream's own resources only (`set-1/` and `set-2/` respectively).
- **Notices:** both archived licences are reproduced verbatim in `THIRD-PARTY-NOTICES.md`; the pinned-archive test
  checks that.

## Tests

```sh
cd tools/stdlib && python3 -m unittest
```

Unit tests need no checkout; the all-icons, all-sprites and material checks run when the Open Iconic, Archimate-PlantUML and material checkouts are present.
The font metrics archive check runs when `FONTMETRICS_DEJAVU_ARCHIVE` and `FONTMETRICS_LIBERATION_ARCHIVE` name the two
local release archives.

## Adding a generator

Add `gen_<name>.py` next to `gen_openiconic.py`. Reuse `stdlib_common.py`: `make_parser`/`run_main` (the
`--check` and `--checkout` conventions), `ensure_checkout`/`verify_checkout` (pin enforcement),
`svg_to_icon` (SVG shapes to path data), `tsv_bytes`/`lock_bytes` (deterministic output), `sha256_*`. Pin the
upstream in the generator, write one lock file per upstream, and update `THIRD-PARTY-NOTICES.md` in the same
change.
