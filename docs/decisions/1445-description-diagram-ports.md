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
Regenerated the seven affected snapshots using the existing renderer with the exact font measurements recorded
in the corresponding committed macOS sidecars. The Windows JDK renditions gave the same tier improvements.

Port spacing and link curves remain approximate. A future spec session can probe placement with ports alongside
ordinary children in other container shapes, longer or explicitly directed links, and layouts that use multiple
edges of a container. The bracket shorthand `[C]` in a class-mixed block still gives a syntax error. There is
no stored output establishing what that shorthand should draw in a mixed diagram, so it needs a spec probe.
Any plain description block declaring ports can change in the corpus. The previously measured corpus port
examples use the class scene, which did not need changes here.
