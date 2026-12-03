# 1300 Standard library, bundled icons, attribution and the road to 1.0

Date: 2026-12-03. Owner decisions, recorded after the M1–M4 implementation report. They change
D6 and D10, add D13–D16 to [plan §12](../plan.md#12-open-decisions), and replace M6 as the end goal of this
repository.

## Evidence

From `testdata/corpus/baseline/scorecard.json`, which covers 1,629 cases: T0 1,624, T1 1,515, T2 1,376.
The 5 T0 failures are all standard-library includes:

- **`!include <archimate/Archimate>`:** 2 files (`hl7-eu/cancer-common` `overall-process`,
  `RIVO-Noord/zorgviewer-ig` `Functionaliteiten`).
- **`!include <material/…>`:** 3 files (`litlfred/smart-trust` `aggregation`, `business_rule_validation`,
  `verification`).

A further 6 files (the `hl7-eu/xshare-ips-plus` `bdat*` set and WHO `smart-ig-starter-kit` `diagram-arrows`) use
`sprite $x jar:archimate/<name>`. That form names an SVG icon shipped with the reference tool and needs no
macro language. One referenced name, `technology-system-software`, has no file in the upstream checkout listed
below; a spec session records what the oracle does with it. `C4` is used by 1 file.

OpenIconic `<&name>`: 587 uses of 10 distinct icons in 39 files. It is the largest single cause of class/object
T1 misses.

## Decisions

1. **D6 changed: Archimate and material are in 1.0; C4 is not.**
   - **Archimate:** both forms are supported, `!include <archimate/…>` and `sprite … jar:archimate/…`.
   - **Material:** `!include <material/…>` is supported.
   - **C4:** stays an error naming the library, and its one file is an accepted loss under D10.
   - **Macro language:** PRE-12 is built only to the subset these libraries and the corpus need. For
     Archimate that is `!procedure`/`!unquoted procedure` with default parameter values,
     `!function`/`!return`, `!if`/`!else`/`!endif` with `==`, `!global` with `?=`, `!option`, and
     `%true()`, `%false()`, `%n()`, `%version()`. Anything outside the subset is an error issue naming the
     statement (D8).
2. **D13: a third-party library is allowed input when read from its own upstream.** This applies only
   under a licence compatible with this project's MIT licence and its Apache-2.0 consumers. PlantUML's own
   packaged copy (the copy bundled in or with the jar, or the `plantuml-stdlib` packaging of
   material) remains forbidden, as plan §2 says. Allowed upstreams:
   - **Archimate-PlantUML:** `github.com/plantuml-stdlib/Archimate-PlantUML`, MIT, © 2019 Ebby Peter.
     Pinned at commit `12f7a140bdd4d9f82ec730b8ac51f2294e45f53e` (v3.2.3); a local clone sits next to this
     repository. Its `.puml` macros, theme files and `dist/plantuml/src/main/resources/sprites/archimate/*.svg`
     may be read and bundled verbatim.
   - **Material Design Icons:** `github.com/google/material-design-icons`, Apache-2.0, © Google. SVG
     sources only.
   - **Open Iconic:** `github.com/iconic/open-iconic`, MIT for the icons (the font files are SIL OFL and are
     not used). SVG sources only.
3. **Material is regenerated, not copied.** We never read PlantUML's material `.puml` files (compressed
   sprite encoding and macro definitions). Instead a generator in this repository builds our own resources
   from Google's SVGs. The macro interface (`MA_<NAME>(color, scale, alias, shape, label)` and the
   `<material/common>` entry point) comes only from plan §2's allowed inputs: plantuml.com documentation,
   corpus usage, and oracle observation in a spec session. Pixel differences from the reference tool's
   bitmap sprites are expected and measured, not chased.
4. **Bundled icon data comes from a rerunnable utility.** `tools/stdlib/` holds it (Python 3, stdlib only,
   like `tools/corpus/`). It reads pinned upstream checkouts, writes the generated resources into
   `org.hl7.fhir.uml.core/src/main/resources/`, and writes a lock file recording each upstream URL,
   commit, licence and per-file SHA-256. Rerunning it against the same pins gives byte-identical output.
   Generated resources are committed because they ship. Upstream checkouts are not.
5. **Attribution.** `THIRD-PARTY-NOTICES.md` at the repository root lists every bundled third-party work
   with its licence text or reference. The core jar carries it as a resource once anything is bundled.
   A work package that bundles a new source updates it in the same change.
6. **D14: this repository's end goal is a complete pass, not integration.** M6 (core and publisher switch)
   is not done here. It waits until the owners have socialised the result with the other committers. D4b
   (separate artifact or copied source) belongs to that discussion. M7 items that do not depend on M6 stay
   in scope.
7. **D15: target the plan §5 release bar.** If a long-tail cause stalls (repeated rounds with no
   scorecard movement, or a fix that would regress other files), stop that cause and list it for owner
   review rather than iterating further. This is the "report remaining groups" rule of plan §10, applied
   to M5.
8. **D16: gate reviews are deferred.** These stay open until more work is complete:
   - the M1 sequence and M2 activity/JSON exception lists;
   - the M3/M4 visual review;
   - the 2 px → 6 px graph same-rank tolerance;
   - confirmation of D2 and D10.

   Work continues on the provisional answers. Content so far is judged good by the owner's manual review.

## Consequences

- WP-5.3 (OpenIconic and sprites) and WP-5.6 (standard library) are unblocked. WP-5.6 depends on WP-5.3
  for SVG sprites and on a PRE-12 subset.
- Spec sessions must check the Archimate version the oracle bundles (it may differ from 3.2.3) and record any
  visible difference rather than pinning to it.
- The C4 file and the Salt file remain accepted losses (D10).
