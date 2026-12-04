# 1348 Owner answers after the first M5 run

Date: 2026-12-04. Owner answers to the questions raised at the end of the first M5 orchestration (decisions 1300–1347).
They amend decision 1300 (D13) and settle open points of 1313, 1316, 1320, 1345 and 1346.

## Decisions

1. **Material: official icons first, community icons as a supplement.**
   - **Lookup order:** `<material/<icon>>` and `MA_<ICON>` resolve first against Google's
     `google/material-design-icons` SVGs (Apache-2.0). Only when no such icon exists do they fall back to the
     community Material Design Icons SVGs (Templarian/Pictogrammers `MaterialDesign-SVG`). The owner states the
     community licence is MIT.
   - **Licence check:** the generator's spec session confirms the licence text of the pinned community release before
     bundling. If it is not MIT or Apache-2.0, stop and report.
   - **Generator:** both sets are built by the rerunnable generator in `tools/stdlib/`, with one lock file per upstream.
     Each generated icon records which upstream it came from.
   - **Attribution:** `THIRD-PARTY-NOTICES.md` lists both sets.
   - **Names:** follow the oracle (decision 1313 section 7): community names, hyphens written as underscores. A Google
     icon is used for a name only when Google has an icon with the same name. Names are not mapped between the sets
     (for example `key` is not mapped to `vpn_key`).
   - **Expected difference:** the oracle draws the community glyphs. Where both sets have a name, our glyph may differ
     from the oracle's. The spec session measures this for the corpus icons and records it. If a difference changes a
     tier result, report it to the owner rather than switching sources silently.
2. **Graph T2 may have listed exceptions.**
   - **Where they are recorded:** each one goes in `testdata/corpus/baseline/exceptions.md` with the file, the tier, and
     the cause (linked to its decision or spec section).
   - **Review viewer:** gets a filter to show only failing files, only files with exceptions, or both.
3. **Is the 95% rule-based T2 bar applied across all rule-based files or per family?** Undecided. Decide once the other
   work here is done and the numbers are known; until then report both.
4. **The 6 px same-rank tolerance is accepted** (decision 1320). It is no longer provisional.
5. **The comparator's layout direction:** use the diagram's declared direction (`left to right direction`, `top to
   bottom direction`, and so on) when there is one. Infer it from link geometry only when there is none.
6. **T0 includes the first error line.** For a file the oracle rejects, our first error line must equal the oracle's.
   This is now part of the T0 gate.
7. **T1 residue:**
   - **Fix:** the font sizes that follow the layout width under `scale N width` (7 files).
   - **Valid exceptions:** generated note ids (3 files) and `%date()` output (`tewhatuora/fhir-sdhr`), each listed in
     `exceptions.md`.
   - **`%date()` clock confirmed:** an injectable clock, in UTC, read once per render (decision 1346).
8. **Clean-room disclosures accepted** (decision 1336, the `StandardLibrary` names, `SvgPath`/`SpriteSvg`). No action
   beyond the owners' manual analysis (WP-7.5).
