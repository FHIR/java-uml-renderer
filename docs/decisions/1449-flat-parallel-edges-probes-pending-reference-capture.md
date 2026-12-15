# 1449 Flat parallel links: spec from Windows probes, feature case waits for the reference host

Date: 2026-12-10. Spec work package, with no Java change. The rule is in
[graph-layout.md 16.3.1](../spec/graph-layout.md#1631-how-the-links-of-a-flat-pair-are-drawn-measured-2026-12-10).
The [LAY-12](../features.md) status gives it a line.

## Context

A community class diagram has two side-by-side classes and 11 member-qualified `-r->` / `.r.>` links between them.
The oracle draws a fan of 11 curves; ours, when this record was first written, drew one straight path 11 times. No
spec covered drawing parallel links on one rank: 11.4 and LAY-12/f cover only links between ranks. The spec session ran PlantUML 1.2026.10, the
reference version, as a separate process. It ran on a **Windows** host, because that was the only machine available.

A second spec pass the same day, after two reviews, corrected and widened 16.3.1:

- **Path direction.** The first text said every path runs from the left node to the right one. Committed reference
  output contradicts that (LAY-50 h4-plain-up-class, h5-g-opposing-flat-three, LAY-22 t). Each path runs from the
  link's origin, `data-entity-1`: the left operand, or the right operand for `-l-`/`-left-`/`-u-`/`-up-`. A head at
  the origin pulls back the path's start. The fan's shape does not depend on direction.
- **Node kinds.** The rule holds on each node's layout box, measured for class, object, map, agent, state,
  class-diagram circle, `[*]`, `(*)`, actor and usecase nodes. The circle, start-circle and actor boxes are inferred.
  Probe /v, scope probes a and a2, and LAY-50 h4-right-up-circle are all CLASS. Scope probe a3 is DESCRIPTION and
  pairs a circle with a rectangle.
- **Narrow gap.** With `nodesep 1` the fan holds and the arrowhead pull-back makes the path run backwards.
- **Neighbours only.** A package can put a third node between the pair (block z); the links then route over it and
  the rule does not apply.

Blocks u to z were added to the proposed case for these points.

## Decision

1. **The spec is written from the Windows probes, in box geometry only.** The rule is stated in slot sizes
   (`round(w)`, `round(h)`), slot centres, the link count and declaration order. That holds for both hosts. The
   coordinates quoted in 16.3.1 are labelled as the Windows host's.
2. **No `official/` output and no new case folder are committed from this host.** Any route that commits one breaks
   a test or loses its meaning:
   - **`CommittedFontMetricsSidecarTest`** (core) requires a `font-metrics.json` for every `official/` folder with
     images. Its host block must be the committed baseline host. The baseline must record the output's
     `font_list_hash`. A Windows capture has another host and font list (`249c9ddc...` against `76c0e3e3...`), so the
     test fails on every host. `--font-metrics-only` refuses to write sidecars off the baseline host, and a sidecar
     must never be hand-edited.
   - **Leaving out the sidecar** (`--no-font-metrics`) fails the same test ("no font-metrics.json").
   - **A `case.puml` without `official/`** in `testdata/features/layout/` or `common/` is still rendered by the suites.
     The snapshot check then counts the missing `ours/` as a difference. An `ours/` approved here would hold this
     host's JDK text widths (an empty class is 41.338 wide here and 41.659 on the reference host), so the snapshot
     check would fail on the reference host and in CI. The only case folder without `official/`,
     `source/SRC-02-folder-names`, is read by core's `ImageNamesTest` against a hand-written `expected.txt` and has no
     images to compare. So there is no precedent for a layout case without oracle output.
   - **Adding blocks to `LAY-12-self-loops-multi-edges`** would re-render its whole `official/` folder with Windows
     fonts. That replaces 18 committed reference images.
3. **The probes stay in the scratch slot**, under `scratch/20261209-jct/spec-probes/`. Those are the source and
   Windows output of the proposed case, the throwaway blocks and the analysis scripts `dump.py`, `check_rule.py` and
   `dir_check.py`; the scratch folder is not committed. The proposed case source is reproduced below, so the owners
   do not depend on that slot.
4. **The community diagram is not committed.** It is third-party content: cases hold only sources we write, and
   corpus content is never committed. Its shape is covered by block `n` of the proposed case: 11 member-qualified
   links, 3 of them dotted, nodesep 140, a taller left box.

## What the owners must do (on the macOS reference host)

1. Create `testdata/features/layout/LAY-12-flat-parallel-edges/case.puml` with the source below (SHA-256
   `98a60df0827c996cb442a560069e232ef31ec1816784369a9b83cb96b60d576f`, LF line endings, final newline).
2. Run `./mvnw -q -pl org.hl7.fhir.uml.core test-compile`, then
   `tools/oracle/run testdata/features/layout/LAY-12-flat-parallel-edges` with PlantUML 1.2026.10. Check that
   `oracle.json` says `ok` with 26 images and that a `captured` sidecar was written.
3. Optionally, check the rule against the captured output. Blocks a to q and u to y should agree with 16.3.1 to within 0.36 px; the paths should start at
   `data-entity-1` (16.3.1, path direction), except the backwards stubs of x.
   The slot sizes will differ from the Windows numbers quoted in 16.3.1 because of the text widths. The scratch
   `check_rule.py` does this check, but it is not committed, and adding tooling needs a request.
4. Approve `ours/` with `./mvnw verify -Dconformance.approve` once the engine draws the fan, or at once as a
   known-gap snapshot if the layout suite's floors allow it. Commit the case with `official/` and `ours/`.

The proposed feature case awaits reference-host capture. Committed LAY-50 and OBJ-03 output already shows parts of
the rule, including path direction and the dependency arrowheads on fanned map-row links. Step 2 adds committed
reference output for the full set of proposed probes.

## Proposed case source

```
@startuml a-two-edges
class A
class B
A -r-> B
A -r-> B
@enduml
@startuml b-three-edges
class A
class B
A -r-> B
A -r-> B
A -r-> B
@enduml
@startuml c-four-edges
class A
class B
A -r-> B
A -r-> B
A -r-> B
A -r-> B
@enduml
@startuml d-eleven-edges
class A
class B
A -r-> B
A -r-> B
A -r-> B
A -r-> B
A -r-> B
A -r-> B
A -r-> B
A -r-> B
A -r-> B
A -r-> B
A -r-> B
@enduml
@startuml e-three-edges-nodesep-140
skinparam nodesep 140
class A
class B
A -r-> B
A -r-> B
A -r-> B
@enduml
@startuml f-short-left-tall-right
class A
class B {
a
b
c
d
e
f
}
A -r-> B
A -r-> B
A -r-> B
@enduml
@startuml g-tall-left-short-right
class A {
a
b
c
d
e
f
}
class B
A -r-> B
A -r-> B
A -r-> B
@enduml
@startuml h-left-hint-tall-tail-right
class B {
a
b
c
d
e
f
}
class A
B -l-> A
B -l-> A
B -l-> A
@enduml
@startuml i-mixed-directions
skinparam nodesep 100
class A
class B
A -r-> B
B -l-> A
A <-r- B
@enduml
@startuml j-dotted-and-undirected
skinparam nodesep 100
class A
class B
A -r-> B
A .r.> B
A - B
@enduml
@startuml k-hidden-link-counts
skinparam nodesep 100
class A
class B
A -r-> B
A -r[hidden]-> B
A -r-> B
@enduml
@startuml l-rank-link-absorbed
skinparam nodesep 100
class A
class B
A -r-> B
A --> B
A -r-> B
@enduml
@startuml m-member-ends
skinparam nodesep 100
class A {
f
g
h
}
class B {
x
y
z
}
A::f -r-> B::x
A::g -r-> B::y
A::h .r.> B::z
@enduml
@startuml n-eleven-member-edges-nodesep-140
skinparam nodesep 140
class L {
m01
m02
m03
m04
m05
m06
m07
m08
m09
m10
m11
m12
m13
m14
}
class R {
n01
n02
n03
n04
n05
n06
n07
n08
}
L::m01 -r-> R::n02
L::m02 .r.> R::n03
L::m03 .r.> R::n04
L::m04 -r-> R::n05
L::m05 -r-> R::n06
L::m06 -r-> R::n07
L::m07 -r-> R::n08
L::m08 .r.> R::n01
L::m09 -r-> R::n02
L::m10 -r-> R::n03
L::m11 -r-> R::n04
@enduml
@startuml o-wide-left-nodesep-60
skinparam nodesep 60
class WideWideWideWideWide
class B
WideWideWideWideWide -r-> B
WideWideWideWideWide -r-> B
WideWideWideWideWide -r-> B
@enduml
@startuml p-ltr-three-edges
left to right direction
class A
class B
A -r-> B
A -r-> B
A -r-> B
@enduml
@startuml q-ltr-wide-lower
left to right direction
class B
class WideWideWideWideWide
B -r-> WideWideWideWideWide
B -r-> WideWideWideWideWide
B -r-> WideWideWideWideWide
@enduml
@startuml r-labelled-three
class A
class B
A -r-> B : l1
A -r-> B : l2
A -r-> B : l3
@enduml
@startuml s-one-labelled-of-three
skinparam nodesep 100
class A
class B
A -r-> B
A -r-> B : l2
A -r-> B
@enduml
@startuml t-node-between
skinparam nodesep 60
class A
class B
class C
A -r-> B
B -r-> C
A -r-> C
A -r-> C
@enduml
@startuml u-link-forms-in-one-fan
skinparam nodesep 80
class A
class B
A -r-> B
A -u-> B
A <|-r- B
A -l- B
@enduml
@startuml v-description-circles
circle A
circle B
A -r-> B
A -r-> B
A -r-> B
@enduml
@startuml w-state-start
[*] -r-> A
[*] -r-> A
[*] -r-> A
@enduml
@startuml x-nodesep-1
skinparam nodesep 1
class A
class B
A -r-> B
A -r-> B
@enduml
@startuml y-map-rows
object t1
map m {
a *-> t1
b *-> t1
c *-> t1
}
@enduml
@startuml z-package-between
package P {
class A {
a
b
c
d
e
f
}
class C
}
class B {
a
b
c
d
e
f
}
A -r-> B
A -r-> B
@enduml
```

## Open

- **Labelled flat parallel links** (r, s) and **a pair with a node between** (t, z) are described, not derived.
  They need a further spec session.
- **Left to right** was measured on 3 blocks, all with the origin on top. A `-l-`, `-u-` or head-at-origin link in a
  left-to-right flat pair was not probed; 16.3.1 expects the origin rule to hold there too.
- **Layout boxes of non-rectangular nodes** (class-diagram circle 18 x 24 centred 3 below the circle's centre, `[*]`
  and `(*)` 20 x 24 with the circle at the top, actor 27 x 78) are inferred from link crossings. No spec sets them
  out; a spec session on node slots should confirm them.
- **The legend offset of the community diagram** (ours 100.748, the oracle 100.248, measured with the CLI jar of
  2026-12-09, which predates `7f28d223`) is not a legend or link rule. Both place the legend at
  `x = (canvas - 7 - width) / 2`; the canvas is 629 in ours and 628 in the oracle, and stays so with the links and
  the legend removed. The node term of scale.md 10.1 and 10.2 gives `X = 416 + round(196.256) + 15 = 627`, so the
  canvas should be 628: the 1 px is a canvas-width matter for scale.md, open until it is rechecked against the
  current engine.
