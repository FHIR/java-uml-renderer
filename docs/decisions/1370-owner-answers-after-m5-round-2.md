# 1370 Owner answers after the second M5 run

Date: 2026-12-04. Owner answers to the questions at the end of the second M5 orchestration (decisions 1349–1369).

## Decisions

1. **T3 is rasterised with Apache Batik (Apache-2.0), at test scope, in the conformance module only.** The shipped
   library (`org.hl7.fhir.uml.core`) keeps no dependencies beyond the JDK. The PlantUML enforcer ban and the
   dependency convergence checks still apply. Batik and its transitive dependencies are listed in
   `THIRD-PARTY-NOTICES.md` as test-only tooling, not bundled. Corpus T3 becomes a measured result, not a skip.
2. **Community material icons that name Google as their original author stay as they are** (decision 1355).
   Google's Apache-2.0 text in `THIRD-PARTY-NOTICES.md` covers their attribution.
3. **Direction-issue files get their own review page.** The comparator uses the declared direction literally and
   infers it from link geometry otherwise (decision 1348 §5). The run's choices are accepted:
   - community names are the valid material names;
   - Google supplies the glyph where both sets have the name;
   - the community set is pinned at `v2.1.19`;
   - brand logos are kept.

   For owner review, a separate viewer list collects:
   - every graph file whose T2 result depends on the direction axis, meaning its result changes between the
     declared/inferred axis and the alternative (the 23 gained and 12 lost under "undeclared is top-to-bottom");
   - any file that fails the same-rank invariant.

   Each entry shows the direction the comparator used and whether it was declared or inferred.
4. **The `scale N width` files get their own review page.** The 6 T1 files (`flow`, `sample`, `order-statuses`,
   `microbiology-workflow`, `concept-mappings`, `gfe_coordination`) and `tewhatuora/fhir-sdhr` stay failing, not
   excepted. They are real layout and routing defects. A separate viewer list lets the owner review them in
   isolation.
5. **SVG `data:` URIs for icons are documented** in [docs/integration-notes.md](../integration-notes.md) for the
   socialisation round.
6. **The 95% rule-based scope stays undecided** until activity has had a dedicated round. Its 17 T2 failures (nested-if
   lanes, `elseif`, split lanes) need a placement model, not single rules.
