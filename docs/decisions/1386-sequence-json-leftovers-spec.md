# 1386 The last rule-based T2 failures outside activity: rules from the oracle

Date: 2026-12-04. Spec session (oracle `plantuml` 1.2026.10, `!pragma layout smetana`, SANDBOX; no Maven run, no
Java written). Behaviour is in [docs/spec/sequence.md](../spec/sequence.md) section 24 and
[docs/spec/data.md](../spec/data.md) section 9. This record keeps the decisions, the evidence and what stays open.

## Context

After [decision 1378](1378-sequence-leftovers-implementation.md) the committed scorecard has three rule-based T2
failures outside activity: sequence `payload-comparison` (every lane 438.734 px left of the stored output), the
sequence image `FHIR_Henvisning_Use_Cases` of the mixed file
`medcomdk/dk-medcom-ref-lm/input/plantuml/fhir-henvisning-use-cases-claude.puml` (its description image passes the
graph invariants), and the JSON file `HL7/fhir-pacio-adi/input/images-source/structure.plantuml`. Each was reproduced
with a CLI jar built from `HEAD` f690969b by plain `javac` (sources taken with `git archive`, so the concurrent
activity work in the checkout was not included). The jar reproduced 63 committed `ours/` snapshots byte for byte
before it was used. The conformance comparator was compiled the same way to list the failing items per image.

## Decisions

1. **`payload-comparison` is covered** by two rules (spec 24.2 to 24.4):
   - **R-PAR.** Two lane-to-lane messages on one `&` row whose spans overlap by more than a point and do not share a
     source give a lower bound: the inner message is moved past the outer message's tip, in the outer message's
     direction. The bound is the lane's `x°`, a position from the first solve that leaves out the other messages of
     the same group, raised by the `req` of each group message ending at that lane. The lanes are then solved again.
     Fan-outs from one source, chains that only touch, and disjoint pairs give no bound.
   - **R-PARCHAIN.** For three or more reversed messages into one lane, written with the nearest source first, the
     bound accumulates. Each further message adds the `req` of all earlier messages of its group. A later such group
     starts from `max(K + req(m1), x°(source of m1))`. Horizontal `Padding p` adds `2p` to the `req` of labelled
     messages only.
   - Corpus check: `K = 227.962`, then `227.962 + 116.766 + 24 = 368.728`, then `368.728 + 162.507 = 531.235`.
     The stored value is `x_S = 531.234`. The outgoing arrow, the incoming chain, the warning banner and the note row
     do not move `S`.
2. **The `medcomdk` sequence image is covered** by **R-DIVBAR** (spec 24.6). A divider bar spans `[10, W - 10]` with
   `W` the exact canvas width, in every theme. Under `!theme plain` ours starts it at the content margin 20 instead.
   The label box is centred on the bar, so the three divider labels move 5 px. These labels are the only items the
   comparator lists. When the divider label is the widest item, the canvas is `box + 44`. Ours makes it 10 px wider.
3. **R-BARE** (spec 24.5): `A -> : label` is the same as `A ->] : label`. No corpus file fails on it. It was found
   while varying the outgoing endpoint of `payload-comparison`, as decision 1378 asked.
4. **The JSON file is not covered (D15 stall).** It fails because seven boxes sit on a flat range of the total link
   length (`[-46.047, +92.0]` around the oracle's position). Ours picks a different point (+44.5), and `entry[3]`
   picks a different point in its own range. The oracle's point is neither an end nor the midpoint. Purpose-written
   probes (data.md section 9) show that the choice depends on the whole tree: a chain box sits about 4.5 nearer the
   child than the middle in a symmetric pair, and 15 from the parent row when the root's rows are spread. Decision
   0400 reached the same point. The exact questions are listed below.
5. **Feature cases carry `ours/` snapshots from the HEAD jar**, as in decision 1373 item 4, because this session may
   not run Maven. The sequence cases go to `testdata/features/sequence/`, whose suite checks floors, so their failing
   images do not break the build. The JSON evidence case goes to `testdata/features/data/`, which no suite reads.
   `DataSuiteTest` asserts exactly two passing case folders under `json/`. A failing third folder there would break
   `./mvnw verify`, and changing that test is Java, outside this session.

## Coverage

| file | verdict | rule |
|-|-|-|
| `payload-comparison` | covered | R-PAR, R-PARCHAIN (spec 24.2 to 24.4) |
| `medcomdk` `FHIR_Henvisning_Use_Cases` | covered | R-DIVBAR (spec 24.6) |
| `fhir-pacio-adi` `structure` | not derived | data.md section 9 |

## Open questions

1. A group of three or more reversed messages written farthest source first. The two-message case does not depend on
   the order.
2. Whether the running bound `K` carries across a group of another kind.
3. Groups of three or more that mix the R-PAR patterns. A self message inside an overlapping group: the chains with
   self messages in `nuts-foundation/nl-generic-functions-ig` pass today and must keep passing.
4. The divider label box under `!theme plain` is 0.158 wider than without it. The `->]` canvas is 2 px wider than
   ours. Both are inside tolerance.
5. JSON: which link end points the oracle's objective uses, whether links are weighted alike, and which step picks the
   point inside a flat range. The probes that would settle them are listed in data.md section 9 item 4.

## Implementation order

1. R-DIVBAR (small): the `medcomdk` sequence image; five `SEQ-24-divider-theme-plain` images.
2. R-PAR and R-PARCHAIN (medium; one extra lane solve): `payload-comparison`; 17 `SEQ-40-parallel-shift` images.
   Restrict the rule to overlapping lane-to-lane messages with distinct sources. The passing corpus files with `&`
   chains (`nl-generic-functions-ig`: chains, fan-outs and self messages) must not move.
3. R-BARE (small): three `SEQ-10-outgoing-bare` images.
4. Update `docs/features.md` (SEQ-10, SEQ-24, SEQ-40, JSN-01) with the implementation. This session did not touch it,
   by the scope of its brief.

## Evidence

Feature cases with stored official output and `ours/` snapshots: `sequence/SEQ-40-parallel-shift` (21 images),
`sequence/SEQ-10-outgoing-bare` (5), `sequence/SEQ-24-divider-theme-plain` (11), `data/JSN-01-nested-chain-plateau`
(9). All diagram text was written for this round. No corpus or PlantUML documentation text is copied; corpus files
were only reduced in the scratch slot to find the cause. Clean-room rules (plan §2) were followed: the oracle and
Graphviz `dot` ran as separate processes, and only their SVG output was read.
