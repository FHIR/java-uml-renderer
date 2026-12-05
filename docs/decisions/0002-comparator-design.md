# 0002 Comparator design

Date: 2026-12-02. Work package: WP-0.4. Spec: `docs/spec/oracle-svg-structure.md`.

## Decisions

- **Module and dependencies.** All code is in `org.hl7.fhir.uml.conformance`. The only
  third-party runtime dependency is Apache Batik `batik-transcoder` 1.19 (T3 rasteriser); it stays out
  of `org.hl7.fhir.uml.core`. XML parsing, JSON, the model and all checks use the JDK only. The module
  has no test-framework dependency beyond JUnit.
- **One extractor** (`svg.SvgExtractor`) produces `svg.SvgModel` (texts with style and box, links,
  shapes with a flattened outline, objects found through `g class` / `data-qualified-name` with
  parent nesting) for both official and our SVG. Path outlines are sampled (curves) so that edge
  routing can be tested; an arc is reduced to its end point; transforms are not applied (none occur
  in oracle output; the model records `hasTransforms`).
- **Cases and layout.** A case is a directory that holds `oracle.json`. Corpus layout:
  `official/<path>/oracle.json` against `<ours>/<path>/`. Feature and publisher layout: `<case>/official/`
  against `<case>/ours/` (detected from the directory name). Our side reads `result.json` (same
  `status` and `images` fields as `oracle.json`), else `oracle.json`, else infers `ok` from the
  presence of SVG files. Cases with status `duplicate` are not cases of their own and are skipped.
- **Tiers.** T0: status and image-name set equal. T1: diagram type, background, text (multiset of
  words with fill, size, weight, style, decoration), links (href, title, target, text), objects
  (kind, name, link type and resolved ends, own text), and the sets of fill colours, stroke colours
  and dash patterns. T2 by family (below). T3: Batik raster of both, F-measure of "ink" pixels matched within
  2 px, side-by-side PNG with overlay. T3 passes at 0.90 but is tracked, not a gate.
- **T2, rule-based** (`SEQUENCE`, new activity, mindmap, WBS, JSON, YAML, SALT): canvas width and
  height within 2%; every matched item (object or text run, matched by name/text and occurrence)
  within 2 px after scaling ours to the official canvas; no pair of items ordered differently on
  either axis (pairs closer than 2 px count as tied); at least half the items must be matchable.
- **T2, graph** (`CLASS`, `DESCRIPTION`, `STATE`, and activity with entities): canvas area ratio in
  0.6 to 1.6; cluster containment identical for the names both sides have; main direction not
  reversed (inferred from the links, only enforced when the official is clearly one way, ratio above
  1.3); node overlaps, edge-through-unrelated-node, and edge-label-on-node are invariants of the
  layout; "same rank in the official stays same rank in ours".
- **Invariants are judged relative to the oracle.** The oracle itself breaks them in 40 of 758 graph
  images (5%; for example an edge crossing a note). A violation fails T2 only if ours has it and the
  official does not. The rest of the plan's "all invariants must hold" stands for ours.
- **Not implemented: per-edge direction hints** (`-up->`, `-left->`). They live in the source, which
  the comparator does not read. The score card records `linkDirectionAgreement` (share of links whose
  dominant direction equals the official's) as an informational metric. A later work package that
  has the parser can add the hint check.
- **Scorecard and ratchet.** `scorecard.json`: schema, suite, oracle version and font hash, tolerances,
  totals, and per case `rendered`, `family`, `diagramType`, `images`, `t0` to `t3` (cumulative: a tier
  fails when T0 fails), `t3Score`, `level`. A case is compared with its baseline entry; dropping any
  tier is a regression (exit status 1) and a baseline case missing from a complete run is one too.
  `--approve` rewrites the baseline (refused with `--only`). A warning is printed when the
  baseline's oracle version or font hash differs.
- **Report.** `report/index.html` (static, no network): summary by family and type, table with
  filters, per-image issue lists and links to `diff/<suite>/<case>/<image>.diff.json` and
  `.compare.png`. The PNG is written when similarity is below 0.9999 or with `--all-pictures`.
- **Batik workarounds.** Batik rejects the SVG 2 value `wavy underline` (37 oracle files) and fails
  on a few embedded PNG `data:` URIs; the raster is then drawn with a plain underline or without the
  bitmap. Only the picture is affected, not T1 or T2.

## Running

The comparator CLI uses the conformance module's test classpath after
[decision 1371](1371-t3-rasterisation.md).

```sh
./mvnw -q -pl org.hl7.fhir.uml.conformance -am test-compile dependency:build-classpath -Dmdep.outputFile=target/cp.txt
java -cp org.hl7.fhir.uml.conformance/target/test-classes:org.hl7.fhir.uml.conformance/target/classes:$(cat org.hl7.fhir.uml.conformance/target/cp.txt) \
  org.hl7.fhir.uml.conformance.ConformanceCli --suite corpus \
  --official testdata/corpus/official --ours target/conformance/ours/corpus \
  --out target/conformance --baseline testdata/corpus/baseline/scorecard.json
```

Options: `--only TEXT`, `--no-raster`, `--all-pictures`, `--tolerances FILE` (properties; keys in
`Tolerances`), `--threads N`, `--approve`. Exit status 0, 1 (ratchet regression), 2 (usage).
Passing the oracle directory as `--ours` is the oracle-versus-itself check.

## Not done here

Wiring into `./mvnw verify -Pcorpus` (needs our renderer's `ours/` output and a committed
`testdata/corpus/baseline/scorecard.json`; the first baseline is the M0 gate item), and the feature and
publisher suite hooks. The unit tests (`ComparatorTest`, `ScorecardAndCliTest`) run in the normal
`verify`, against three small oracle-output fixtures made from probe diagrams written for this
repository (`src/test/resources/fixtures`).

## Consequences

Our renderer should emit the oracle's structural markers (spec, consequence 4) or set
`requireMarkers=false`, which leaves T1 comparing text, links, colours and dashes only.
