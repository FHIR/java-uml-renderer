# 1391 Correct T3 raster measurement and scorecard checks

Date 2026-12-04. Implementation from dev `28cf2bfb` using stored SVGs and the final Sol 6.2 and Opus 5.5
findings. Amends [1371](1371-t3-rasterisation.md) and the image and waiver checks in
[1374](1374-review-fixes-round-d.md).

## Measurement and ratchet

- **T1, timeouts.** The old interrupt-only worker pool rejected additional work under concurrent load.
  The suites now queue for reusable Batik subprocesses, with at most one SVG per subprocess and at
  most eight live raster workers per suite. The ten-second budget starts when a worker takes a request.
  The watchdog kills a timed-out process and the caller reaps it before releasing the slot. Each
  affected image pair is retried once after all parallel comparisons finish. The outcome keeps the
  initial timeout side and reason. A failed retry is a T3 failure with a recorded raster error. The
  process test stalls the only worker, checks that the unrelated case passes, verifies retry after
  the parallel pass, and checks that all three stalled process IDs are gone.
- **T2, host identity.** The merge tool and per-suite ratchets compare raster OS and version,
  architecture, JDK runtime version, Batik version and the Java font-family fingerprint against
  the baseline. Differences print both hosts and mark T3 drops `NON-COMPARABLE`. T0 through T2
  and coverage still gate the run. Run scorecards must also agree with each other on all recorded
  raster host fields. Approval on a different host requires `--approve --allow-t3-host-change`.
  The per-image timeout budget is recorded separately from host identity.
- **T3, background.** Batik computes the solid root `background-color` from CSS, including the
  colour component of `background` and declarations in a style attribute. The raster is
  composited onto that colour, with white as the default matte. A leading solid rectangle that
  covers the canvas also supplies its resolved fill as the ink reference. Each raster carries its
  own background into the comparison. The top-left pixel can contain foreground without changing
  the reference for the rest of the drawing. The regression probe with 400 matching ink pixels
  and one extra corner pixel moves from 0.0348933 to the expected 800/801. Equivalent dark CSS
  and rectangle backgrounds with white foreground score 1.000. The 0.90 pass threshold and
  two-pixel ink neighbourhood still apply.
- **T4, image identity.** Match image records by name. Use positional comparison only between
  legacy unnamed records. Report added and removed names when both inventories are known. A
  removed baseline image fails the ratchet. A matched image can drop T2 or T3 even if its file
  already failed the tier or changes image count.
- **T5, waiver grammar.** An emphasised or code-formatted tier token, or a tier clause after
  paths joined with a slash or comma, cannot fall through to a file-level waiver. The committed
  exceptions still parse. The link from [1384](1384-width-fit-rules-implementation.md) resolves
  to [1381](1381-width-fit-spec-probes.md).

Implementation commits `beac2361` (Java) and `b4c97152` (merge tool).

## Corpus results

The comparison is against the committed baseline at `28cf2bfb` on the same raster host.
T0, T1 and T2 held at 1699, 1696 and 1658 of 1699 cases, with every case retaining its tier
results at T0 through T2. All 1,681 oracle images had outcomes. The one raster error remains the
unsupported `wavy underline` in `fhir-sdhr-resource-model.svg`. There were zero corpus timeouts.

| T3 row | Before | After | Files |
|-|-:|-:|-:|
| Rendered cases | 1172 | 1171 | 1658 |
| Graph | 272 | 271 | 758 |
| Graph class and object | 203 | 203 | 484 |
| Graph description | 67 | 66 | 248 |
| Graph state | 2 | 2 | 15 |
| Graph legacy activity | 0 | 0 | 11 |
| Rule-based | 901 | 901 | 901 |
| Rule-based sequence | 762 | 762 | 762 |
| Rule-based activity | 42 | 42 | 42 |
| JSON, mindmap, WBS, YAML | 4, 91, 1, 1 | 4, 91, 1, 1 | 4, 91, 1, 1 |

Exactly two images changed T3 value or pass status.

| Source and image | Before | After | Outcome |
|-|-:|-:|:-|
| `HL7/fhir-gender-harmony/input/images-source/2023genderharmony.plantuml` · `2023genderharmony.svg` | 0.9257744056242309 | 0.9349435277314557 | Pass to pass |
| `HL7/phrsfm-ig/input/images-source/relationships.plantuml` · `relationships.svg` | 0.9336911979678401 | 0.7722712881984197 | Pass to fail |

Both `2023genderharmony` SVGs specify `#ddd` in their root CSS and draw a gray backing
rectangle. Applying the CSS matte also fills pixels outside the rectangle's raster coverage.

For `relationships`, both SVG roots declare white and both raster corners are `#dde2dd` at
the common scale 0.072928821470. On the same pixels, using the two corner colours reproduces
the old score exactly. It marks 18,523 official pixels and 22,248 renderer pixels as ink
and gives recall 1.000. Using the declared white yields 8,852 and 8,798 ink pixels, precision
0.759718117754035 and recall 0.785246272028920. The drawing spans 12,000 user units in the
official SVG and 13,712 in ours. The new score reflects the displaced ink in the two white
canvases. It falls below 0.90 and needs an owner-approved metric rebaseline.

## Owner decision

Decide whether to add a separate canvas-size or colour comparison to T3. The controlled probes
all score 1.000 when a 100 by 100 canvas grows to 200 by 200 with the same black mark, when a
black mark changes to red, and when a `#f0f0f0` patch is added to white. The first two changes
preserve the position and membership of the ink mask. The pale patch has RGB distance 45 from
white, below the 60 threshold. The human gallery still supplies the appearance gate.

AGENTS.md can describe comparable-host T3 ratchets, the reapproval flag, named-image checks
and the serial retry of explicit timeouts in its corpus verification instructions.

## Validation

The focused Java suites passed. The full reactor and corpus command ran with JDK 21.0.6
(target 17), Maven 3.9.11 and Batik 1.19 on macOS 27.2.1 arm64. Maven reported the single
`relationships` T3 regression in the description suite. The read-only merge reported the
same case and the resulting graph and description row drops. Both used the committed baseline.
The Python corpus, review and stdlib suites passed (51, 39 and 25 tests respectively, with
four stdlib tests skipped because their optional upstream checkouts were absent).

Local evidence under `target/final-review-t3/` includes the failing regression tests,
full corpus and merge logs, the two-image score delta and the same-raster background audit.
