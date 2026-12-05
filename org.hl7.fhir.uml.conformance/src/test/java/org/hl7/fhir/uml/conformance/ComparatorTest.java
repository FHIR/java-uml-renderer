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

package org.hl7.fhir.uml.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.conformance.compare.CaseComparator;
import org.hl7.fhir.uml.conformance.compare.CaseResult;
import org.hl7.fhir.uml.conformance.compare.Family;
import org.hl7.fhir.uml.conformance.compare.Scorecard;
import org.hl7.fhir.uml.conformance.compare.Tolerances;
import org.hl7.fhir.uml.conformance.svg.SvgExtractor;
import org.hl7.fhir.uml.conformance.svg.SvgModel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Oracle-versus-itself must score everything; deliberately altered SVGs must be caught at the right
 * tier. The fixtures are oracle output for three small probe diagrams written for this repository.
 */
class ComparatorTest {

  @TempDir Path tmp;

  @BeforeAll
  static void headless() {
    System.setProperty("java.awt.headless", "true");
  }

  static Path fixture(String name) throws URISyntaxException {
    return Path.of(ComparatorTest.class.getResource("/fixtures/" + name + "/official").toURI());
  }

  private CaseResult compare(String fixture, Path ours) throws Exception {
    return new CaseComparator(Tolerances.defaults(), true).compare(fixture, fixture(fixture), ours, tmp.resolve("diff"), false);
  }

  /** Copies the fixture's SVG into a fresh ours directory after applying {@code edit}. */
  private Path altered(String fixture, UnaryOperator<String> edit) throws Exception {
    Path off = fixture(fixture);
    Path ours = Files.createTempDirectory(tmp, "ours");
    try (var s = Files.list(off)) {
      for (Path p : (Iterable<Path>) s::iterator) {
        if (p.toString().endsWith(".svg")) {
          Files.writeString(ours.resolve(p.getFileName().toString()), edit.apply(Files.readString(p)));
        }
      }
    }
    return ours;
  }

  private static String shiftX(String svg, double dx) {
    Matcher m = Pattern.compile("(?<=[ <])(x|x1|x2|cx)=\"(-?[0-9.]+)\"").matcher(svg);
    StringBuilder sb = new StringBuilder();
    while (m.find()) {
      m.appendReplacement(sb, m.group(1) + "=\\\"" + (Double.parseDouble(m.group(2)) + dx) + "\\\"");
    }
    m.appendTail(sb);
    return sb.toString();
  }

  @Test
  void oracleVersusItselfPassesEveryTier() throws Exception {
    for (String f : new String[] {"sequence", "class", "mindmap", "broken"}) {
      CaseResult r = compare(f, fixture(f));
      assertTrue(r.t0() && r.t1() && r.t2() && r.t3(), f + " must pass all tiers: " + r.t0.issues);
      assertEquals(3, r.level(), f);
      if (!f.equals("broken")) {
        assertEquals(1.0, r.minT3Score(), 1e-9, f);
      }
    }
  }

  @Test
  void familiesFollowDiagramType() throws Exception {
    assertEquals(Family.RULE, Family.of(SvgExtractor.extract(fixture("sequence").resolve("probe-seq.svg"))));
    assertEquals(Family.GRAPH, Family.of(SvgExtractor.extract(fixture("class").resolve("probe-class.svg"))));
    assertEquals(Family.RULE, Family.of(SvgExtractor.extract(fixture("mindmap").resolve("probe-mind.svg"))));
  }

  @Test
  void extractorFindsStructuralMarkers() throws Exception {
    SvgModel m = SvgExtractor.extract(fixture("sequence").resolve("probe-seq.svg"));
    assertEquals("SEQUENCE", m.diagramType);
    assertTrue(m.objects.stream().anyMatch(o -> o.kind().contains("participant-head") && o.name().equals("C")));
    assertTrue(m.objects.stream().anyMatch(o -> o.kind().equals("message") && !o.end1().isEmpty()));
    assertEquals(1, m.links.size());
    assertEquals("https://example.org/doc", m.links.get(0).href());
    assertTrue(m.texts.stream().anyMatch(t -> t.text().equals("audit entry")));
    assertTrue(m.width > 100 && m.height > 100);
    SvgModel c = SvgExtractor.extract(fixture("class").resolve("probe-class.svg"));
    assertTrue(c.objects.stream().anyMatch(o -> o.kind().equals("cluster") && o.name().equals("Model")));
    assertTrue(c.objects.stream().anyMatch(o -> o.kind().equals("link") && !o.linkType().isEmpty()));
  }

  @Test
  void changedTextIsCaughtAtT1() throws Exception {
    CaseResult r = compare("sequence", altered("sequence", s -> s.replace(">response<", ">responsX<")));
    assertTrue(r.t0());
    assertFalse(r.t1());
    assertEquals(0, r.level());
  }

  @Test
  void changedLinkTargetIsCaughtAtT1() throws Exception {
    CaseResult r = compare("sequence", altered("sequence", s -> s.replace("https://example.org/doc", "https://example.org/other")));
    assertFalse(r.t1());
    assertTrue(r.images.get(0).t1.issues.stream().anyMatch(i -> i.contains("link")));
  }

  @Test
  void changedColourIsCaughtAtT1() throws Exception {
    CaseResult r = compare("class", altered("class", s -> s.replace("#E0F0FF", "#E0F0FE")));
    assertFalse(r.t1());
    assertTrue(r.images.get(0).t1.issues.stream().anyMatch(i -> i.contains("colour")));
  }

  @Test
  void removedConnectionIsCaughtAtT1() throws Exception {
    CaseResult r =
        compare("class", altered("class", s -> s.replaceFirst("<g class=\"link\"[^>]*data-link-type=\"dependency\".*?</g>", "")));
    assertFalse(r.t1());
  }

  @Test
  void smallShiftPassesAndLargeShiftFailsT2() throws Exception {
    CaseResult small = compare("sequence", altered("sequence", s -> shiftX(s, 1.0)));
    assertTrue(small.t1(), String.valueOf(small.images.get(0).t1.issues));
    assertTrue(small.t2(), String.valueOf(small.images.get(0).t2.issues));
    CaseResult large = compare("sequence", altered("sequence", s -> shiftX(s, 6.0)));
    assertTrue(large.t1());
    assertFalse(large.t2());
    assertEquals(1, large.level());
  }

  @Test
  void swappedElementOrderFailsT2() throws Exception {
    // Move the first participant head (Client) to the right of the second one: same content, other order.
    CaseResult r =
        compare(
            "sequence",
            altered(
                "sequence",
                s -> {
                  Matcher m = Pattern.compile("<g class=\"participant participant-head\"[^>]*>.*?</g>").matcher(s);
                  assertTrue(m.find());
                  return s.substring(0, m.start()) + shiftX(m.group(), 400) + s.substring(m.end());
                }));
    assertTrue(r.t1(), String.valueOf(r.images.get(0).t1.issues));
    assertFalse(r.t2());
    assertTrue(((Number) r.images.get(0).t2.metrics.get("orderViolations")).intValue() > 0);
  }

  @Test
  void canvasSizeIsCheckedPerFamily() throws Exception {
    // Rule-based: 5% wider canvas fails the 2% bar.
    CaseResult seq =
        compare("sequence", altered("sequence", s -> s.replaceFirst("width=\"(\\d+)px\"", "width=\"2000px\"")));
    assertFalse(seq.t2());
    // Graph: canvas three times as large in each direction (9x area) fails the area band.
    CaseResult cls = compare("class", altered("class", s -> s.replaceFirst(" width=\"(\\d+)px\"", " width=\"3000px\"").replaceFirst(" height=\"(\\d+)px\"", " height=\"3000px\"")));
    assertFalse(cls.t2());
    assertTrue(cls.images.get(0).t2.issues.stream().anyMatch(i -> i.contains("area")));
  }

  @Test
  void overlappingNodesBreakAnInvariantOnlyWhenOursIntroducesThem() throws Exception {
    SvgModel off = SvgExtractor.extract(fixture("class").resolve("probe-class.svg"));
    assertTrue(off.objects.stream().filter(o -> o.kind().equals("entity")).count() >= 3);
    // Pull the Provider box on top of Patient by rewriting its rect position and its texts.
    CaseResult r =
        compare(
            "class",
            altered(
                "class",
                s -> {
                  Matcher p = Pattern.compile("<g class=\"entity\" data-qualified-name=\"Model.Patient\".*?<rect x=\"([0-9.]+)\" y=\"([0-9.]+)\"", Pattern.DOTALL).matcher(s);
                  Matcher q = Pattern.compile("(<g class=\"entity\" data-qualified-name=\"Provider\".*?<rect x=\")([0-9.]+)(\" y=\")([0-9.]+)\"", Pattern.DOTALL).matcher(s);
                  assertTrue(p.find() && q.find());
                  return s.substring(0, q.start()) + q.group(1) + p.group(1) + q.group(3) + p.group(2) + "\"" + s.substring(q.end());
                }));
    assertFalse(r.t2());
    assertTrue(r.images.get(0).t2.issues.stream().anyMatch(i -> i.contains("overlap") || i.contains("containment")));
  }

  @Test
  void appearanceOnlyChangeIsCaughtAtT3() throws Exception {
    CaseResult r = compare("sequence", altered("sequence", s -> s.replace("stroke-dasharray:5,5;", "stroke-dasharray:5,5;opacity:0;")));
    assertTrue(r.t1() && r.t2(), "model is unchanged");
    assertTrue(r.minT3Score() < 0.999, "score " + r.minT3Score());
    assertNotNull(r.images.get(0).compareImage);
    assertTrue(Files.exists(tmp.resolve("diff").resolve("probe-seq.compare.png")));
  }

  @Test
  void measuredT3ScoresCanvasDifferencesAndReportsUnsupportedSvgOnEitherSide() throws Exception {
    Path oracle = Files.createDirectory(tmp.resolve("oracle"));
    Path ours = Files.createDirectory(tmp.resolve("ours"));
    String svg = """
        <svg xmlns="http://www.w3.org/2000/svg" width="%d" height="100">
          <rect x="15" y="15" width="60" height="60" fill="black"/>
        </svg>
        """;
    Path offSvg = oracle.resolve("drawing.svg");
    Path ourSvg = ours.resolve("drawing.svg");
    Files.writeString(offSvg, svg.formatted(100));
    Files.writeString(ourSvg, svg.formatted(120));
    CaseComparator measured = new CaseComparator(Tolerances.defaults(), CaseComparator.RasterMode.MEASURE);
    CaseResult resized = measured.compare("x", oracle, ours, null, false);
    assertFalse(resized.t3());
    assertEquals(0.85, resized.minT3Score());
    var metrics = resized.images.get(0).t3.metrics;
    assertEquals(1.0, metrics.get("inkSimilarity"));
    assertEquals(1.0, metrics.get("colourSimilarity"));
    assertEquals(100, metrics.get("oracleWidth"));
    assertEquals(120, metrics.get("oursWidth"));

    String unsupported = """
        <svg xmlns="http://www.w3.org/2000/svg" width="100" height="100">
          <text x="10" y="10" text-decoration="wavy underline">text</text>
        </svg>
        """;
    Files.writeString(offSvg, unsupported);
    Files.writeString(ourSvg, unsupported);
    CaseResult failed = measured.compare("x", oracle, ours, null, false);
    assertFalse(failed.t3());
    assertTrue(Double.isNaN(failed.minT3Score()));
    var card = new Scorecard("test", Map.of());
    card.add(failed);
    var entry = card.cases.get("x");
    assertEquals("raster-error", entry.get("t3Status"));
    var errors = (Map<?, ?>) entry.get("t3Errors");
    assertTrue(errors.get("oracle").toString().contains("wavy"));
    assertTrue(errors.get("ours").toString().contains("wavy"));
    assertFalse(entry.containsKey("t3Score"));
  }

  @Test
  void outcomeAndImageNamesAreCheckedAtT0() throws Exception {
    // Missing image.
    Path empty = Files.createTempDirectory(tmp, "empty");
    CaseResult r = compare("sequence", empty);
    assertFalse(r.t0());
    assertEquals(-1, r.level());
    // The oracle fails and so do we: pass. The oracle fails and we draw something: fail.
    Path errors = Files.createTempDirectory(tmp, "errors");
    Files.writeString(errors.resolve("result.json"),
        "{\"status\": \"error\", \"images\": [], \"errors\": [{\"line\": 2, \"message\": \"m\"}]}");
    assertTrue(compare("broken", errors).t0());
    // the oracle names line 2 and we record no errors list: T0 fails (decision 1368 item 5)
    Path noList = Files.createTempDirectory(tmp, "nolist");
    Files.writeString(noList.resolve("result.json"), "{\"status\": \"error\", \"images\": []}");
    assertFalse(compare("broken", noList).t0());
    Path drew = Files.createTempDirectory(tmp, "drew");
    Files.writeString(drew.resolve("x.svg"), "<svg xmlns=\"http://www.w3.org/2000/svg\"/>");
    assertFalse(compare("broken", drew).t0());
    // Renamed image.
    Path renamed = Files.createTempDirectory(tmp, "renamed");
    Files.copy(fixture("sequence").resolve("probe-seq.svg"), renamed.resolve("other.svg"));
    assertFalse(compare("sequence", renamed).t0());
  }

  @Test
  void toleranceFileOverridesDefaults() throws IOException {
    Path f = tmp.resolve("tol.properties");
    Files.writeString(f, "positionPx=5\nt3Pass=0.5\n");
    Tolerances t = Tolerances.load(f);
    assertEquals(5.0, t.positionPx());
    assertEquals(0.5, t.t3Pass());
    assertEquals(0.02, t.canvasRule());
  }
}
