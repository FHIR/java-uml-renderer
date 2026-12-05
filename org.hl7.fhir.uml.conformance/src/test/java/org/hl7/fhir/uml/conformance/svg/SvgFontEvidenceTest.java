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
    assertTrue(evidence.contains("height=16.488 expected(derived: defaults.md"), evidence);
    assertTrue(evidence.contains("ascent=13.535 expected(derived: sequence participant baseline"), evidence);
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
    assertTrue(evidence.contains("height=unavailable(reason: oracle metadata lacks"), evidence);
    assertTrue(evidence.contains("ascent=unavailable(reason: oracle metadata lacks"), evidence);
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
    var retained = rasterCase("retained", 0.898);
    scorecard.add(failed);
    scorecard.add(retained);
    var run = new SuiteRunner.Run(scorecard, List.of(failed, retained), List.of(), directory, directory);
    List<Scorecard.GeometryDrop> drops = new ArrayList<>();
    assertTrue(failed.t2());
    assertEquals(List.of("dropped: dropped T3"), scorecard.regressions(baselineFile, false, drops::add));
    var evidence = SvgFontEvidence.ratchetImages(run, drops);
    assertEquals(1, evidence.size());
    assertEquals("dropped/a.svg", evidence.keySet().iterator().next().name());
    assertEquals("tier=T3 rasterScore=0.88 rawPassThreshold=0.9 ratchetFloor=0.965 baselineScore=0.97",
        evidence.values().iterator().next());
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
