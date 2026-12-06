/*
 * MIT License
 *
 * Copyright (c) 2026 java-uml-renderer contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package org.hl7.fhir.uml.conformance.svg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.hl7.fhir.uml.conformance.compare.CaseResult;
import org.hl7.fhir.uml.conformance.compare.Scorecard;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.conformance.compare.TierResult;
import org.hl7.fhir.uml.conformance.compare.Tolerances;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.hl7.fhir.uml.text.FontMetricsSidecarFixture;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SvgFontEvidenceTest {
  @TempDir Path directory;

  @Test
  void comparesTheFirstChangedElementAndTextEvenWhenCanvasIsIdentical() throws Exception {
    String svg = """
        <svg width="99px" height="45px">
          <rect width="%s" height="17"/>
          <text x="12" y="%s" font-family="sans-serif" font-size="14" font-style="italic"
                textLength="%s">Alice</text>
        </svg>
        """;
    Path measured = Files.writeString(directory.resolve("measured.svg"), svg.formatted(40, 29, 34));
    Path expected = Files.writeString(directory.resolve("expected.svg"), svg.formatted(39, 30, 33));
    Files.copy(Path.of("../testdata/features/activity/ACT-01-actions/official/oracle.json"),
        directory.resolve("oracle.json"));
    String evidence = SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", measured, expected),
        BuiltInTextMeasurer.instance());
    assertTrue(evidence.contains("firstElement=1 measured <rect> width=\"40\" expected <rect> width=\"39\""), evidence);
    assertTrue(evidence.contains("firstText=0 text=\"Alice\" family=\"sans-serif\" style=italic size=14.0"), evidence);
    assertTrue(evidence.contains("measured width=34 height=") && evidence.contains(" ascent="), evidence);
    assertTrue(evidence.contains("width=\"33\" expected(derived: SVG textLength)"), evidence);
    assertTrue(evidence.contains("nominalHeight=16.488 nominalReference(spec: defaults.md"), evidence);
    assertTrue(evidence.contains("nominalAscent=13.535 nominalReference(spec: sequence participant baseline"), evidence);
  }

  @Test
  void officialMetadataDoesNotDescribeTheVerticalMetricsOfAnOursSnapshot() throws Exception {
    Path official = Files.createDirectory(directory.resolve("official"));
    Path ours = Files.createDirectory(directory.resolve("ours"));
    Files.copy(Path.of("../testdata/features/activity/ACT-01-actions/official/oracle.json"),
        official.resolve("oracle.json"));
    Path snapshot = Files.writeString(ours.resolve("case.svg"), """
        <svg><rect height="16.296875"/><text font-family="sans-serif" font-size="14"
            y="12.9951171875" textLength="33">Alice</text></svg>
        """);
    Path actual = Files.writeString(directory.resolve("actual.svg"), """
        <svg><rect height="17"/><text font-family="sans-serif" font-size="14" y="14" textLength="34">Alice</text></svg>
        """);
    String evidence = SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", actual, snapshot),
        BuiltInTextMeasurer.instance());
    assertTrue(evidence.contains("height=\"16.296875\"") && evidence.contains("y=\"12.9951171875\""), evidence);
    assertTrue(evidence.contains("height=unavailable(reason: snapshot SVG does not record its measured line height)"), evidence);
    assertTrue(evidence.contains("ascent=unavailable(reason: snapshot SVG does not record its measured ascent)"), evidence);
    assertTrue(evidence.contains("nominalHeight=16.488 nominalReference(spec:") &&
        evidence.contains("nominalAscent=13.535 nominalReference(spec:"), evidence);
    assertTrue(!evidence.contains("height=16.488 expected") && !evidence.contains("ascent=13.535 expected"), evidence);
  }

  private static final String NO_TEXT_LENGTH = """
      <svg><text x="1" y="%s" font-family="sans-serif" font-size="14">Alice</text></svg>
      """;

  private String officialEvidence(double widthDelta, java.util.List<String> host, boolean tamper) throws Exception {
    Path official = directory.resolve("case").resolve("official");
    Path expected = FontMetricsSidecarFixture.write(official, "a.svg", NO_TEXT_LENGTH.formatted(13), widthDelta, host);
    if (tamper) {
      Files.writeString(expected, NO_TEXT_LENGTH.formatted(12));
    }
    Path actual = Files.writeString(directory.resolve("actual.svg"), NO_TEXT_LENGTH.formatted(14));
    return SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", actual, expected), new JdkTextMeasurer());
  }

  @Test
  void aBoundSidecarRecoversTheAdvanceAndClassifiesTheImage() throws Exception {
    String evidence = officialEvidence(1.5, FontMetricsSidecarFixture.OTHER_HOST, false);
    JdkTextMeasurer m = new JdkTextMeasurer();
    FontSpec font = new FontSpec("sans-serif", 14, false, false);
    String source = "sidecar(provenance=remeasured host=fixture-host)";
    assertTrue(evidence.contains("expected text=\"Alice\" family=\"sans-serif\" style=plain size=14.0 width="
        + (m.width("Alice", font) + 1.5) + " expected(reference: " + source + ") height=" + m.lineHeight(font)
        + " expected(reference: " + source + ") ascent=" + m.ascent(font) + " expected(reference: " + source + ")"),
        evidence);
    assertFalse(evidence.contains("advance not recovered"), evidence);
    assertTrue(evidence.contains(" fontClassification=font-difference measurements=1 referenced=1 unreferenced=0 "
        + "differing=1 sameFontEnvironment=none referenceHost=fixture-host"), evidence);
  }

  @Test
  void aMatchingImageIsADefectOnlyWhenEveryRunHasAReferenceAndNoRasterTierFailed() throws Exception {
    Path official = directory.resolve("case").resolve("official");
    Path expected = FontMetricsSidecarFixture.write(official, "a.svg", NO_TEXT_LENGTH.formatted(13), 0,
        FontMetricsSidecarFixture.OTHER_HOST);
    Path actual = Files.writeString(directory.resolve("actual.svg"), NO_TEXT_LENGTH.formatted(14));
    SvgFontEvidence.Pair pair = new SvgFontEvidence.Pair("a.svg", actual, expected);
    String evidence = SvgFontEvidence.describe(pair, new JdkTextMeasurer());
    assertTrue(evidence.contains(" fontClassification=defect measurements=1 referenced=1 unreferenced=0 differing=0"),
        evidence);
    evidence = SvgFontEvidence.describe(pair, new JdkTextMeasurer(), true);
    assertTrue(evidence.contains(" fontClassification=inconclusive measurements=1 referenced=1 unreferenced=0 "), evidence);
    assertTrue(evidence.contains("raster scores also depend on glyph shapes"), evidence);
    Files.writeString(actual, NO_TEXT_LENGTH.formatted(14).replace("</svg>", "<text font-size=\"14\">Zed</text></svg>"));
    evidence = SvgFontEvidence.describe(pair, new JdkTextMeasurer());
    assertTrue(evidence.contains(" fontClassification=inconclusive measurements=2 referenced=1 unreferenced=1 "),
        evidence);
  }

  @Test
  void aSidecarOfOtherBytesIsReportedUnusedAndTheEvidenceReadsAsBefore() throws Exception {
    String evidence = officialEvidence(1.5, FontMetricsSidecarFixture.OTHER_HOST, true);
    assertTrue(evidence.contains("width=unavailable(reason: SVG omits textLength; advance not recovered)"), evidence);
    assertTrue(evidence.contains("height=unavailable(reason: stored SVG does not record its measured line height)"),
        evidence);
    assertTrue(evidence.contains(" sidecar=unused(reason: \"digest-mismatch: SVG SHA-256 "), evidence);
    assertFalse(evidence.contains("fontClassification") || evidence.contains("expected(reference:"), evidence);
  }

  @Test
  void aSnapshotGetsTheOfficialReferenceBesideItsOwnFields() throws Exception {
    Path official = directory.resolve("official");
    FontMetricsSidecarFixture.write(official, "a.svg", NO_TEXT_LENGTH.formatted(13), 1.5,
        FontMetricsSidecarFixture.OTHER_HOST);
    Path ours = Files.createDirectory(directory.resolve("ours"));
    Path snapshot = Files.writeString(ours.resolve("a.svg"), NO_TEXT_LENGTH.formatted(13));
    Path actual = Files.writeString(directory.resolve("actual.svg"), NO_TEXT_LENGTH.formatted(14));
    String evidence = SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", actual, snapshot),
        new JdkTextMeasurer());
    assertTrue(evidence.contains("height=unavailable(reason: snapshot SVG does not record its measured line height)"),
        evidence);
    assertTrue(evidence.contains(" reference width=") && evidence.contains("referenceRun(official image \"a.svg\", "
        + "same text and font)"), evidence);
    assertTrue(evidence.contains(" fontClassification=font-difference"), evidence);
  }

  @Test
  void aSnapshotIsClassifiedByItsOwnOfficialImageNotTheWholeFolder() throws Exception {
    // b.svg's label differs on this host, but the snapshot a.svg only shares a.svg's text, which measures alike
    Path official = directory.resolve("official");
    java.util.Map<String, String> svgs = new java.util.LinkedHashMap<>();
    svgs.put("a.svg", NO_TEXT_LENGTH.formatted(13));
    svgs.put("b.svg", NO_TEXT_LENGTH.formatted(13).replace("Alice", "Carol"));
    FontMetricsSidecarFixture.writeAll(official, svgs, java.util.Map.of("b.svg", 1.5),
        FontMetricsSidecarFixture.OTHER_HOST);
    Path ours = Files.createDirectory(directory.resolve("ours"));
    Path snapshot = Files.writeString(ours.resolve("a.svg"), NO_TEXT_LENGTH.formatted(13));
    Path actual = Files.writeString(directory.resolve("actual.svg"), NO_TEXT_LENGTH.formatted(14));
    String evidence = SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", actual, snapshot),
        new JdkTextMeasurer());
    assertTrue(evidence.contains(" fontClassification=defect measurements=1 referenced=1 unreferenced=0 differing=0"),
        evidence);
    assertFalse(evidence.contains("Carol"), evidence);
  }

  @Test
  void aSnapshotComparisonCountsTheRunsOfBothComparedSvgsAndOnlyThose() throws Exception {
    Path official = directory.resolve("official");
    FontMetricsSidecarFixture.write(official, "a.svg", NO_TEXT_LENGTH.formatted(13), 0,
        FontMetricsSidecarFixture.OTHER_HOST);
    Path ours = Files.createDirectory(directory.resolve("ours"));
    // a label only the snapshot has (the current render lost it) is a measurement without a reference
    Path snapshot = Files.writeString(ours.resolve("a.svg"),
        NO_TEXT_LENGTH.formatted(13).replace("</svg>", "<text font-size=\"14\">Zed</text></svg>"));
    Path actual = Files.writeString(directory.resolve("actual.svg"), NO_TEXT_LENGTH.formatted(14));
    String evidence = SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", actual, snapshot),
        new JdkTextMeasurer());
    assertTrue(evidence.contains(" fontClassification=inconclusive measurements=2 referenced=1 unreferenced=1 "),
        evidence);

    // labels only the same-name official image has decide nothing when neither compared SVG contains them
    Path other = directory.resolve("other");
    Path otherOfficial = other.resolve("official");
    FontMetricsSidecarFixture.write(otherOfficial, "a.svg", NO_TEXT_LENGTH.formatted(13), 1.5,
        FontMetricsSidecarFixture.OTHER_HOST);
    Path otherOurs = Files.createDirectory(other.resolve("ours"));
    String carol = NO_TEXT_LENGTH.formatted(13).replace("Alice", "Carol");
    snapshot = Files.writeString(otherOurs.resolve("a.svg"), carol);
    actual = Files.writeString(directory.resolve("actual2.svg"), carol.replace("y=\"13\"", "y=\"14\""));
    evidence = SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", actual, snapshot), new JdkTextMeasurer());
    assertFalse(evidence.contains("fontClassification"), evidence);
  }

  @Test
  void withoutASidecarTheEvidenceReadsAsBefore() throws Exception {
    Path expected = Files.writeString(directory.resolve("expected.svg"), NO_TEXT_LENGTH.formatted(13));
    Path actual = Files.writeString(directory.resolve("actual.svg"), NO_TEXT_LENGTH.formatted(14));
    String evidence = SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", actual, expected),
        new JdkTextMeasurer());
    assertTrue(evidence.contains("width=unavailable(reason: SVG omits textLength; advance not recovered)"), evidence);
    // the expected side and the image verdict read as before; the measured side may cite a committed feature sidecar
    String expectedSide = evidence.substring(evidence.indexOf(" expected text="));
    assertFalse(expectedSide.contains("sidecar") || evidence.contains("fontClassification")
        || evidence.contains("expected(reference:"), evidence);
  }

  @Test
  void quotedFontFamilyListsUseTheSameFirstFamilyAsPlainNames() throws Exception {
    Files.copy(Path.of("../testdata/features/activity/ACT-01-actions/official/oracle.json"),
        directory.resolve("oracle.json"));
    String plain = familyEvidence("Verdana");
    assertTrue(plain.contains("family=\"Verdana\"") && plain.contains("nominalReference(spec: activity.md"), plain);
    assertEquals(plain, familyEvidence("'Verdana'"));
    assertEquals(plain, familyEvidence("&quot;Verdana&quot;, sans-serif"));
  }

  private String familyEvidence(String family) throws Exception {
    String svg = "<svg><text font-family=\"%s\" font-size=\"14\" y=\"%d\">Alice</text></svg>";
    Path actual = Files.writeString(directory.resolve("actual.svg"), svg.formatted(family, 14));
    Path expected = Files.writeString(directory.resolve("expected.svg"), svg.formatted(family, 13));
    return SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", actual, expected), BuiltInTextMeasurer.instance());
  }

  @Test
  void aMissingImageIsReportedAlongsideTheExistingSide() throws Exception {
    Path measured = Files.writeString(directory.resolve("measured.svg"), "<svg/>");
    String evidence = SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", measured,
        directory.resolve("absent.svg")), BuiltInTextMeasurer.instance());
    assertTrue(evidence.contains("measured=present expected=missing"), evidence);
  }

  @Test
  void explainsMissingWidthAndReferenceVerticalMetricsIndividually() throws Exception {
    Path actual = Files.writeString(directory.resolve("actual.svg"), "<svg><text font-size=\"14\">A</text></svg>");
    Path expected = Files.writeString(directory.resolve("expected.svg"), "<svg><text font-size=\"13\">A</text></svg>");
    String evidence = SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", actual, expected),
        BuiltInTextMeasurer.instance());
    assertTrue(evidence.contains("width=unavailable(reason: SVG omits textLength"), evidence);
    assertTrue(evidence.contains("nominalReference=unavailable(reason: oracle metadata lacks"), evidence);
    assertTrue(evidence.contains("ascent=unavailable(reason: stored SVG does not record its measured ascent"), evidence);
  }

  @Test
  void reportsTheT3RatchetDropEvenWhenT2PassesAndOmitsRetainedImages() throws Exception {
    var baseline = new Scorecard("corpus", Map.of());
    baseline.add(rasterCase("dropped", 0.97));
    baseline.add(rasterCase("retained", 0.90));
    Path baselineFile = directory.resolve("baseline.json");
    baseline.write(baselineFile, Tolerances.defaults());
    var scorecard = new Scorecard("corpus", Map.of());
    var failed = rasterCase("dropped", 0.88);
    var retained = rasterCase("retained", 0.899);
    scorecard.add(failed);
    scorecard.add(retained);
    var run = new SuiteRunner.Run(scorecard, List.of(failed, retained), List.of(), directory, directory);
    List<Scorecard.GeometryDrop> drops = new ArrayList<>();
    assertTrue(failed.t2());
    assertEquals(List.of("dropped: dropped T3"), scorecard.regressions(baselineFile, false, drops::add));
    var evidence = SvgFontEvidence.ratchetImages(run, drops);
    assertEquals(1, evidence.size());
    assertEquals("dropped/a.svg", evidence.keySet().iterator().next().name());
    assertEquals("tier=T3 rasterScore=0.88 rawPassThreshold=0.9 ratchetFloor=0.969 baselineScore=0.97",
        evidence.values().iterator().next());
  }

  @Test
  void reportsTheRecordedRasterFailureAndWhyTheBaselineScoreIsAbsent() {
    var failed = rasterCase("timeout", Double.NaN);
    failed.images.get(0).t3.fail("ours rasterisation failed: timed out after 10 seconds");
    var scorecard = new Scorecard("corpus", Map.of());
    var run = new SuiteRunner.Run(scorecard, List.of(failed), List.of(), directory, directory);
    var drop = new Scorecard.GeometryDrop("timeout", 3, "a.svg", 0, null, 0.9, 0.895);
    String evidence = SvgFontEvidence.ratchetImages(run, List.of(drop)).values().iterator().next();
    assertTrue(evidence.contains("rasterScore=unavailable(reason: \"ours rasterisation failed: timed out after 10 seconds\")"),
        evidence);
    assertTrue(evidence.contains("baselineScore=unavailable(reason: selected baseline row has no recorded raster score)"),
        evidence);
  }

  private static CaseResult rasterCase(String id, double score) {
    var result = new CaseResult(id);
    result.officialStatus = "ok";
    result.t0 = new TierResult("T0");
    var image = new CaseResult.Image();
    image.name = "a.svg";
    image.t1 = new TierResult("T1");
    image.t2 = new TierResult("T2");
    image.t3 = new TierResult("T3");
    image.t3.pass = score >= 0.9;
    image.t3Score = score;
    result.images.add(image);
    return result;
  }
}
