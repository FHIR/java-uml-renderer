# 1336 Provenance of the `@start<kind>` list (review round 3, finding 2)

Date: 2026-12-03. Status: spec done; the Java list is updated by an implementation session. Amends point 8 of
[decision 1332](1332-error-parity-implementation.md).

## Problem

`UmlRenderer.KNOWN_KINDS` says it lists the kinds "the reference tool's public documentation lists", but no spec or decision named the
pages or probes, and several entries (`def`, `flow`, `project`, `wire`, `hcl`, `eer`, `network`, `jcckit`, `chronology`) matched no
documentation page a reviewer could find. A list with no checkable source is a clean-room provenance risk (plan section 2).

## Decision

1. Every entry has an allowed source, recorded per entry in [spec/errors.md](../spec/errors.md) section 3, "Provenance of the kind
   list": a plantuml.com page (URL) or a black-box oracle probe (committed case `ERR-12-*`). The list is not a copy of anything the
   reference tool carries.
2. What the list encodes is **what the oracle does**, not what is documented: a kind belongs on it when the oracle reports a line
   or renders; a kind that fails with no line is treated like an unknown kind (line 0), documented or not. By that rule `chronology`,
   `jcckit` (both documented, both line 0 in oracle 1.2026.10), `eer` and `network` (neither documented) are **removed**, and `chart`
   (documented, renders) is **added**. Seven entries have no documentation page (`board`, `flow`, `git`, `hcl`, `def`, `project`,
   `wire`); they stay because the oracle's observable result for each is committed as a case. If the owners prefer documentation only,
   dropping them changes only the line number in an error we report for diagrams we cannot draw.
3. New cases `ERR-12-*` (18): unknown kind (alone, before or after a good block, unclosed), the four removed kinds, one recognised kind
   rejected at the start line (`flow`), one rejected at a body line (`dot`), and eight recognised kinds that render (`ebnf`, `chart`,
   `board`, `git`, `hcl`, `def`, `project`, `wire`). Their `oracle.json` for line-0 errors carries the host's generic Java
   start-up notice in the message; the line (0) is what is compared.
4. The final list (25): `uml` (dispatched before the list), `salt gantt mindmap wbs json yaml ditaa dot latex math ebnf regex files
   chart chen creole nwdiag board flow git hcl def project wire`.

## Consequences for the implementation session

- Replace the set in `UmlRenderer` with the list in point 4 and fix its comment to point at the spec subsection.
- Nine of the new cases differ from ours by design (eight `*-renders`: oracle ok, ours "not yet supported"; `kind-dot-body-error`: oracle line 2,
  ours the start line): list them in the `ErrorSuite` floors and the first-line test exclusions, with the reason. The other nine agree once
  the list is updated.
- No library behaviour for known kinds changes; unknown kinds were already line 0.

## Method note

Probes ran `plantuml` as a separate process on tiny files (spec session; no jar, source or packaged file was opened). One run of the
tool's documented command-line keyword listing was seen while probing; no entry is sourced from it, and each is backed by a
documentation page or a case. Documentation pages were read on 2026-12-03; two of them (gantt, mindmap) were summarised by the
fetch tool, which is why those two rest on the probe as well.
