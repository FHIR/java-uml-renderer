# 1395. Use DejaVu and Liberation metrics for opt-in SVG reproducibility

Accepted design, 2026-12-05. Implements the design portion of WP-7.4 under
[D7](../plan.md#12-open-decisions). The implementation records its evidence in decision 1396.

## Decision

Use DejaVu Sans and DejaVu Sans Mono 2.37 for the generic sans-serif and monospaced faces.
Use Liberation Sans, Serif and Mono 2.1.5 for the corresponding Arial-like, generic serif and
Courier New aliases. Extract four styles per family and the printable ASCII outlines needed for
class and object spots and activity connectors. The core jar carries compact derived data and complete
licence notices. The request API is `RenderRequest.builtInFontMetrics(true)`. The existing JDK
measurer stays the renderer default. Use a full-em advance for unknown scalars after applying the
fixed controls, spaces and combining-mark rules. Use measured SVG text for unsupported outline labels.
[The specification](../spec/font-metrics.md) defines the aliases, binary format, placement rules and gate.

The two source licences are **compatible with bundling this data beside MIT code**. Treat all extracted
widths, vertical metrics and paths as modified font data under their respective licences. The WP-7.4
gate is identical SVG bytes across hosts with equivalent inputs. Oracle comparison in this mode measures
the layout and appearance cost.

## Evidence from the oracle and corpus

Black-box SVG probes used PlantUML 1.2026.10 on macOS arm64. Sequence labels at 11, 13, 14 and 20 px,
in regular, bold, italic and bold italic, emitted generic `sans-serif` and `monospace` names.
The sans widths matched the host JVM's logical SansSerif to the SVG's three-decimal precision.
Matching ASCII signatures across installed physical families identified Lucida Grande regular and bold
and their JDK-derived italic variants. Monospace matched Menlo regular, bold, italic and bold italic.
These names identify the primary faces for the tested text. Fallback scripts can use other faces.
At 13 px, the JDK's ascent/descent/leading were 12.568/2.742/0 px for sans and 12.067/3.066/0 px for
mono across the four styles. In plain text at 14 px, the oracle gave “Alice” 32.724 px. The
13 px “Case 13 plain” mixed Latin/Greek/Cyrillic probe gave 234.165 px with default and unknown
family names, 220.384 px with Arial and 221.673 px with Helvetica. An explicit Courier selected
Menlo-like advances here. Courier New and Times New Roman selected different metrics, with
Liberation Mono and Serif matching their test-string widths to the SVG rounding precision.

The width comparison scanned 1,682 stored official SVGs. It retained positive `textLength` runs with a
font size and deduplicated tuples of inherited family, bold, italic, size, decoded text and width.
There were 23,621 such labels. For each candidate, the probe summed advances directly from the pinned
TTF tables and compared them with `textLength`. Its missing-glyph proxy used one em, zero for missing
Unicode marks, and the measured special-space and invisible-character rules. Mean and maximum below are
absolute relative errors. Percentages near zero include the oracle's three-decimal rounding.

| Oracle labels | Candidate | Labels | Mean | Maximum | Mean absolute |
|---|---|---:|---:|---:|---:|
| Default sans, all styles | DejaVu Sans | 20,354 | 4.69% | 53.75% | 6.93 px |
| Default sans, all styles | Go Regular/Bold/Italic/Bold Italic | 20,354 | 6.98% | 66.09% | 11.04 px |
| Default sans, all styles | Liberation Sans | 20,354 | 8.21% | 66.09% | 13.10 px |
| Default sans, regular only | DejaVu Sans | 17,401 | 3.88% | 39.04% | 5.59 px |
| Default sans, bold only | DejaVu Sans | 2,577 | 10.16% | 53.75% | 16.16 px |
| Generic monospace | DejaVu Sans Mono | 301 | 0.001% | 0.009% | 0.001 px |
| Generic monospace | Liberation Mono (Go Mono also has a 1,229/2,048 em cell) | 301 | 0.32% | 0.33% | 0.75 px |
| Explicit Arial/Helvetica, including quoted names and the corpus family list | Liberation Sans | 1,688 | 0.0004% | 0.0065% | 0.0004 px |
| All labels with the selected aliases | DejaVu + Liberation | 23,621 | 4.26% | 53.75% | 6.27 px |

DejaVu Sans had the lowest mean error over the corpus default labels and a wider cmap than the other
measured sans candidates. Its bold face costs more than Go Bold on this host (10.16% vs 7.03% mean).
Use one family across the default styles. The monospace cell matches Menlo at
1,233/2,048 em. The plain DejaVu Sans line box at 13 px is 12.067 px ascent plus 3.066 px descent, about
1.2% shorter overall than the host default. In contrast, this small height difference does not capture
the effect of changed line wrapping. Unknown requested families use default sans, which can be a poor
match for particular fonts such as Roboto Condensed.

In the width probe 17,528 labels exceeded 2 px absolute width error. A paired geometry and raster probe
used the renderer and Batik comparator built from `ab3d64a5`, the same stored oracle files, and the
same host. It took 12 single-image oracle-ok sources per family, ordered by SHA-256 of the corpus-relative
source path. The oracle's `ACTIVITY`, `SEQUENCE` and `CLASS` image type labels determined the strata.
Both modes ran through `UmlRenderer`, with a corpus-rooted resolver and the conformance fixed clock.
The scratch table adapter changed advances and line metrics only. The SVG glyph-outline call sites
still used the JDK. All 36 cases passed T0 and T1 in both modes.

| Oracle image type | T2 passes, JDK → tables | T3 passes at 0.90, JDK → tables | Mean T3, JDK → tables |
|---|---:|---:|---:|
| Activity | 12 → 4 | 9 → 4 | 0.831 → 0.739 |
| Sequence | 12 → 0 | 12 → 7 | 1.000 → 0.895 |
| Class | 11 → 11 | 4 → 3 | 0.741 → 0.710 |
| Total passes | 35 → 15 | 25 → 14 | |

Expect lower rule-based T2 where changed widths alter the canvas, participants, arrows or wrapping.
Graph T2 checks broader invariants. T3 similarity falls when text and shapes move ink across pixels.
The test measures the local cost of metrics substitution and gives no full-corpus or cross-host pass
count for the completed mode. The normal JDK-mode run remains the oracle conformance path.

## Upstream pins and notices

No matching release checkouts or installed faces for the selected families were found in the sibling
checkouts, local project directory inventory or host font inventory. Arial and Courier New were present
on the host and served only as host comparison context. The feasibility measurements used read-only
downloads of the exact, licence-compatible upstream releases into ignored scratch. This is the same
upstream-only provenance as [decision 1300](1300-standard-library-icons-and-scope.md) and the Material
resource work ([1348](1348-owner-answers-after-m5.md), [1355](1355-material-implementation.md)).
Nothing was installed. The implementation generator reads explicit local copies of these archives and
runs offline. Acquisition elsewhere uses these exact public sources.

| Source | Pin and archive SHA-256 | Upstream licence |
|---|---|---|
| [DejaVu Fonts 2.37 release](https://github.com/dejavu-fonts/dejavu-fonts/releases/tag/version_2_37) | `version_2_37`, `0eda8a319c08835009849583cd090bb5b141ce25`. [TTF archive](https://github.com/dejavu-fonts/dejavu-fonts/releases/download/version_2_37/dejavu-fonts-ttf-2.37.tar.bz2), `fa9ca4d13871dd122f61258a80d01751d603b4d3ee14095d65453b4e846e17d7` | [DejaVu licence](https://dejavu-fonts.github.io/License.html), archived `LICENSE` SHA-256 `7a083b136e64d064794c3419751e5c7dd10d2f64c108fe5ba161eae5e5958a93`. Bitstream Vera, Arev terms and DejaVu public-domain changes. |
| [Liberation Fonts 2.1.5 release](https://github.com/liberationfonts/liberation-fonts/releases/tag/2.1.5) | `2.1.5`, `4b0192046158094654e865245832c66d2104219e`. [TTF archive](https://github.com/liberationfonts/liberation-fonts/files/7261482/liberation-fonts-ttf-2.1.5.tar.gz), `7191c669bf38899f73a2094ed00f7b800553364f90e2637010a69c0e268f25d0` | [Pinned SIL Open Font License 1.1](https://github.com/liberationfonts/liberation-fonts/blob/4b0192046158094654e865245832c66d2104219e/LICENSE), archived `LICENSE` SHA-256 `93fed46019c38bbe566b479d22148e2e8a1e85ada614accb0211c37b2c61c19b`, verified byte-for-byte against that commit. |

For comparison, the [Go fonts](https://go.dev/blog/go-fonts) came from the official
`golang/image` mirror at v0.24.0, commit `45df02f8a1c234d7257a619ebae89037d8aaf9f1`,
with [BSD-3-Clause terms](https://github.com/golang/image/blob/45df02f8a1c234d7257a619ebae89037d8aaf9f1/LICENSE).
[Noto Sans, Noto Sans Mono and Noto Serif](https://github.com/notofonts/latin-greek-cyrillic)
were screened by licence and family. They are available under OFL-1.1 from their own upstream.

Add one row and one full notice section per selected upstream to `THIRD-PARTY-NOTICES.md`, already packaged
by core as `META-INF/THIRD-PARTY-NOTICES.md`. Use the following descriptions in the notice sections.

- **DejaVu Fonts 2.37**. The bundled advance widths, vertical metrics and printable ASCII
  outlines are derived from DejaVu Sans and DejaVu Sans Mono. Cite the release, tag and commit,
  resource paths, generator and lock. Include the archived `LICENSE` verbatim, including Bitstream
  copyright and trademark, Arev copyright, the public-domain statement for DejaVu changes,
  redistribution conditions and disclaimers. The archive also includes terms for a separate Math face
  outside the generator's allowlist. The licence permits publication of the derived data in a larger
  package. Resource IDs and paths avoid the restricted Bitstream, Vera, Tavmjong Bah and Arev names.
  Distribute the data as part of the renderer and retain the upstream limits on standalone sale and endorsement.
- **Liberation Fonts 2.1.5**. The bundled advance widths and vertical metrics are derived from
  Liberation Sans, Serif and Mono. Cite the release, tag and commit, resource paths, generator and lock
  and state that the derived data is redistributed under OFL-1.1. Include the archived `LICENSE`
  verbatim, including the 2010 Google and 2012 Red Hat notices, all reserved names, the full OFL terms
  and disclaimer. Use neutral numeric resource identifiers for the derived data. Use the upstream font
  names for factual attribution and to recognise requested SVG families. Do not use them to name the
  derived data or imply endorsement. OFL permits bundling the derived data, with its licence intact,
  with separately licensed software and prohibits sale of the font data by itself.
  [SIL OFL FAQ](https://openfontlicense.org/ofl-faq/)

## Implementation packages

| Package | Owned paths and completion |
|---|---|
| Generate and license data | `tools/stdlib/gen_fontmetrics.py`, the two `tools/stdlib/lock/fontmetrics-*.lock.json` files, `tools/stdlib/README.md`, scoped generator tests, core `src/main/resources/org/hl7/fhir/uml/text/fontmetrics/`, `THIRD-PARTY-NOTICES.md`. Verify both pins, repeatable output and compressed and uncompressed size limits. |
| Select and consume data | Core `RenderRequest.java`, `UmlRenderer.java`, `text/`, `furniture/TextDrawing.java`, `graph/clazz/EntityBox.java`, `activity/ActivityLayout.java` and focused core tests. Implement measurements, outline handling and API precedence. Preserve normal dispatch behavior in JDK mode. Own any additional core files only when a reproducible platform drift is traced to them. |
| Measure and close the gate | Conformance suite code and tests, existing CI workflow if needed for the cross-platform run, and decision 1396. Add the corpus report mode, record the measured T2/T3 deltas and compare raw SVG digests. Check Java 17 with differing font sets, locale, timezone and platform. Run the JDK-mode regression checks with the existing baseline. |

The initial design assumes Java API use, fixed request clocks for time-dependent sources, and the same resolver
inputs across hosts. The generator and acceptance tests use no oracle execution during implementation.

## Owner questions

- Is the library API sufficient for the first release? The design leaves CLI and downstream integration
  out of this work package.
- Do opt-in users need parity for a particular named font or script beyond the measured corpus? The design
  uses generic aliases and fixed fallbacks for the first release. A measured need can drive another pinned face.
- Should the opt-in scorecard get a long-term oracle-parity target after the first full run? WP-7.4 can
  close on byte identity and a published diagnostic scorecard under the current plan.
