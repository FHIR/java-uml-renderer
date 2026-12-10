# 1445 Draw ports in plain description diagrams

Date: 2026-12-09.

The [description parser](../spec/description.md#6-ports-cmp-09) already recognised `port`, `portin` and `portout`
as elements within a container and resolved the corresponding link endpoints. `DescriptionScene` discarded ports
before numbering and building the graph. A container with only ports therefore became a leaf, and every edge
that named a port had a missing endpoint. The class scene drew ports independently (decision 1358).

Keep ports as description elements and lay out their squares on a common border rank. The layered engine moves a
border node to its cluster edge after sizing the cluster and before routing. Existing port geometry clips links
to the 12 × 12 square. The three syntax forms share a shape and accept names or aliases. The component probes
place ports in reverse declaration order along the bottom. When the same outside element sends to one port and
receives from another, the links agree on its rank and keep their arrow directions (CMP-09/c). The deployment
probe places a single port beside the node's component on the outer right edge. Left-to-right description components
place the port rank on the left and divide labels by vertical position as in the class-mixed probes.

## Stored comparison

The standard case result for `CMP-09-port` stays green for T0/T1/T2. The intentional root-port error in block e
causes the suite to skip per-image comparisons for this case, so the case result does not measure the fix.
The repository's SVG extractor and model comparator give these results for the five images, comparing the
previous and regenerated snapshots against `official/`.

| Image | T1 before → after | T2 before → after |
|-|-|-|
| a, two ports | fail → pass | fail → pass |
| b, input and output ports | fail → pass | fail → pass |
| c, incoming and outgoing links | fail → pass | fail → pass |
| d, labels and aliases | fail → pass | fail → pass |
| f, port beside a deployment component | fail → pass | pass → pass |

`CMP-09-port-class-mixing` gains T1 for blocks c and d (plain description), and the case now passes T0 and T1.
The unlinked mixed block e still fails T2 on canvas size. The case tiers for `CMP-09-port-label-side-lr` stay
at pass/pass/fail. The feature and publisher fixture search found no other cases that declare ports.
The initial pass regenerated seven snapshots using the committed macOS font-metrics sidecars. The Windows JDK
renditions gave the same tier improvements.

## Follow-up to 4118e645

Ranked siblings could share a coordinate along the border, so projecting them onto that border could stack their
squares. The layered engine now checks the projected row for overlap and spaces the row before it routes links.
Bottom rows with wide labels reserve the label widths so neighbouring ports have room for their links.
Containers with ordinary children retain their padding, including on the port side. CMP-09/f already shows a gap
between the port and the inner component. The tests also check bottom and left borders.

The router keeps an existing path when it approaches the port from the required half of the square and stays on
the required side of the container. For an outside endpoint or a sibling on the same border, it looks for a path
outside. For a descendant, it looks for a path inside and checks that the path does not re-enter the linked child.
The stored CMP-09/c and CMP-09/d links run through the container to the inner half of the port. Going around the
container in those cases is an intentional difference; the rank order of the endpoints is preserved.

The bounded search uses rectangular container bounds and the router's nearby-node limit. A crowded or nested
diagram can still use the original route if the search cannot find a clear path or runs out of time. The search
does not avoid unrelated container outlines or the drawn port labels, or coordinate routes across different links.
An approach from below can overlap the label beneath a bottom port. Self-links and links
to a port's own container or an ancestor use the existing routing. A future spec session can probe those cases,
explicitly directed links, and ports in other container shapes. The bracket shorthand `[C]` in a class-mixed
block still gives a syntax error and needs a spec probe.

### Reproducing the sidecar-based snapshots

On the macOS reference host, the ordinary approval command is `./mvnw verify -Dconformance.approve`. For the
Windows reconstruction used in both passes, build the core and its test support with
`./mvnw -q -pl org.hl7.fhir.uml.core test-compile`. Use a scratch Java driver with the core's
`target/classes` and `target/test-classes` on its classpath:

1. For each CMP-09 case, load `FontMetricsSidecar.read(caseDir.resolve("official"))`. For each image in that
   sidecar, call `FontMetricsSidecar.bind(official.resolve(image.name()), sidecar)` and require a bound result.
2. Read the runs into a width map keyed by the exact `(text, FontSpec)` pair and a vertical metrics map keyed
   by `FontSpec`. Supply those maps through a `TextMeasurer` using `run.metrics().width()`,
   `lineHeight()` and `ascent()`. Return zero for an empty string. The driver had a `JdkTextMeasurer` fallback
   and recorded every missing key. None was used for the CMP-09 renders in this round.
3. Render each entire `case.puml` with `UmlRenderer.builder().textMeasurer(measurer).build()` and
   `RenderRequest.of(Files.readString(source))`. Write each returned `RenderedImage.svg()` as UTF-8 in a
   scratch directory under its image name. Compare the two revisions' output, review the diff and copy the
   changed images to that case's `ours/`.

The three affected snapshots at 4118e645 reproduced byte for byte under this procedure. The updated snapshots
use only metrics in the macOS sidecars. Byte equality with a run of the ordinary approval command on the
macOS reference host still needs confirmation there.

### Follow-up comparison

All 622 feature cases and 12 publisher cases were rendered on Windows at both revisions, using a fixed clock
and the conformance resolver's local include rules. Of 5,832 SVGs, only CMP-09/c, d and f changed. The issue
lists and image names stayed identical.

| Case | T0 | T1 | T2 |
|-|-|-|-|
| CMP-09-port | Pass | Pass | Pass |
| CMP-09-port-class-mixing | Pass | Pass | Fail |
| CMP-09-port-label-side-lr | Pass | Pass | Fail |

The verdicts are the same at both revisions. CMP-09-port's case result checks image names and the first error
line, so the five rendered images were also compared directly. All five pass T1 and T2, including the three
changed snapshots. The unlinked class-mixed and left-to-right images retain their canvas-size differences.

Any plain description block declaring ports can change in the corpus. The previously measured corpus port
examples use the class scene, which did not need changes here.
