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
package org.hl7.fhir.uml.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.hl7.fhir.uml.conformance.compare.HostIdentity;
import org.hl7.fhir.uml.data.DataValue;
import org.hl7.fhir.uml.data.JsonReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Reading and validating the font-metrics sidecar, and the probe that measures it (decision 1433). */
class FontMetricsSidecarTest {
  @TempDir Path directory;

  private static final String SVG = """
      <svg><text font-family="sans-serif" font-size="14" textLength="35.5">Alice</text><text font-size="12" font-weight="bold">Bob</text>
      </svg>
      """;

  /** For the probe: a run whose font cannot be read, and a multi-line run with an empty textLength. */
  private static final String PROBE_SVG = SVG.replace("</svg>", "<text font-size=\"huge\">odd</text>"
      + "<text font-size=\"14\" textLength=\"\">multi&#10;line</text></svg>");

  private Path official() {
    return directory.resolve("case").resolve("official");
  }

  @Test
  void aBoundSidecarGivesTheRunsTheJdkMeasuredForTheseBytes() throws Exception {
    Path svg = FontMetricsSidecarFixture.write(official(), "a.svg", SVG, 0, FontMetricsSidecar.thisHostFingerprints());
    FontMetricsSidecar.Binding b = FontMetricsSidecar.bind(svg);
    assertEquals(FontMetricsSidecar.Status.BOUND, b.status());
    assertEquals("", b.unusedReason());
    assertEquals("remeasured", b.sidecar().provenance());
    assertEquals("fixture-host", b.sidecar().host("id"));
    FontSpec alice = new FontSpec("sans-serif", 14, false, false);
    JdkTextMeasurer m = new JdkTextMeasurer();
    FontMetricsSidecar.Run run = b.run(0, "Alice", alice).orElseThrow();
    assertEquals(new FontMetricsSidecar.Metrics(m.width("Alice", alice), m.lineHeight(alice), m.ascent(alice)),
        run.metrics());
    assertTrue(b.run(0, "Alicia", alice).isEmpty(), "another text at the index is not this run");
    assertTrue(b.run(1, "Bob", alice).isEmpty(), "another font at the index is not this run");
    assertTrue(b.run(1, "Bob", new FontSpec("sans-serif", 12, true, false)).isPresent());
    assertEquals(2, b.image().runs().size());
    assertEquals(new FontMetricsSidecar.TextLengthCheck(0.01, 2, 1, 1, 0, 0, 1), b.sidecar().textLengthCheck());
    assertThrows(IllegalArgumentException.class, () -> FontMetricsSidecarFixture.write(official(), "b.svg",
        "<svg><text font-size=\"huge\">odd</text></svg>", 0, FontMetricsSidecar.thisHostFingerprints()),
        "the writer refuses a run whose font cannot be read");
    assertTrue(b.sidecar().sameFontEnvironmentAsThisHost());
  }

  @Test
  void aMissingSidecarIsAbsentAndGivesNoReferences() throws Exception {
    Files.createDirectories(official());
    Path svg = Files.writeString(official().resolve("a.svg"), SVG);
    assertEquals(FontMetricsSidecar.Status.ABSENT, FontMetricsSidecar.bind(svg).status());
    assertTrue(FontMetricsSidecar.bind(svg).run(0, "Alice", FontSpec.of(14)).isEmpty());
    assertTrue(FontMetricsSidecar.References.of(List.of(directory)).isEmpty());
  }

  @Test
  void aSidecarBoundToOtherBytesIsNeverUsed() throws Exception {
    Path svg = FontMetricsSidecarFixture.write(official(), "a.svg", SVG, 0, FontMetricsSidecar.thisHostFingerprints());
    Files.writeString(svg, SVG.replace("Alice", "Alicia"));
    FontMetricsSidecar.Binding b = FontMetricsSidecar.bind(svg);
    assertEquals(FontMetricsSidecar.Status.DIGEST_MISMATCH, b.status());
    assertTrue(b.unusedReason().startsWith("digest-mismatch: SVG SHA-256 "), b.unusedReason());
    assertTrue(b.run(0, "Alice", new FontSpec("sans-serif", 14, false, false)).isEmpty());
    assertTrue(FontMetricsSidecar.References.of(List.of(directory)).isEmpty());
    Files.copy(svg, official().resolve("unlisted.svg"));
    assertEquals(FontMetricsSidecar.Status.NOT_LISTED, FontMetricsSidecar.bind(official().resolve("unlisted.svg")).status());
  }

  @Test
  void anInvalidSidecarIsNeverUsed() throws Exception {
    Path svg = FontMetricsSidecarFixture.write(official(), "a.svg", SVG, 0, FontMetricsSidecar.thisHostFingerprints());
    Path file = official().resolve(FontMetricsSidecar.FILE_NAME);
    String valid = Files.readString(file);
    for (String broken : List.of("{", valid.replace("\"schema\": 1", "\"schema\": 2"),
        valid.replace("\"remeasured\"", "\"guessed\""), valid.replace(", 0, ", ", 7, "),
        valid.replace("\"measurer\": \"jdk\"", "\"measurer\": \"builtin\""),
        valid.replace("\"os\": \"FixtureOS\", ", ""), valid.replace("\"awtFontMetricsHash\"", "\"awt\""),
        valid.replace("\"fontMetrics\": \"jdk\"", "\"fontMetrics\": \"builtin\""),
        valid.replace("\"font_list_hash\": \"fixture-fonts\"", "\"font_list_hash\": \"\""),
        valid.replace("\"checks\"", "\"checked\""), valid.replace("\"agreed\": 1", "\"agreed\": 0"),
        valid.replace("\"noTextLength\": 1", "\"noTextLength\": 2"), valid.replace("\"runs\": 2", "\"runs\": 3"),
        valid.replace(", \"noTextLength\": 1", ""), valid.replace("\"multiLine\": 0", "\"multiLine\": -1"),
        valid.replace("\"checked\": 1, \"agreed\": 1", "\"checked\": 1.5, \"agreed\": 1.5"),
        valid.replace("[\"Alice\", 0, ", "[\"Alice\", null, "), valid.replace("[\"Alice\", 0, ", "[\"Alice\", 0.5, "),
        valid.replace("\"host\": {", "\"host\": [\"corrupt\"], \"was\": {"))) {
      Files.writeString(file, broken);
      assertEquals(FontMetricsSidecar.Status.INVALID, FontMetricsSidecar.bind(svg).status(), broken);
      assertThrows(java.io.IOException.class, () -> FontMetricsSidecar.read(official()));
    }
  }

  @Test
  void theVerdictSeparatesAFontDifferenceFromADefectAndAStaleReference() throws Exception {
    JdkTextMeasurer m = new JdkTextMeasurer();
    List<String> here = FontMetricsSidecar.thisHostFingerprints();
    List<String> other = FontMetricsSidecarFixture.OTHER_HOST;
    record Case(double delta, List<String> host, int unreferenced, boolean raster, FontMetricsSidecar.Verdict verdict,
        int differing, String sameEnvironment) {}
    for (Case c : List.of(
        new Case(1.5, other, 0, false, FontMetricsSidecar.Verdict.FONT_DIFFERENCE, 2, "none"),
        new Case(1.5, other, 4, true, FontMetricsSidecar.Verdict.FONT_DIFFERENCE, 2, "none"),
        new Case(0, other, 0, false, FontMetricsSidecar.Verdict.DEFECT, 0, "none"),
        new Case(0, here, 0, false, FontMetricsSidecar.Verdict.DEFECT, 0, "all"),
        new Case(0, other, 1, false, FontMetricsSidecar.Verdict.INCONCLUSIVE, 0, "none"),
        new Case(0, here, 0, true, FontMetricsSidecar.Verdict.INCONCLUSIVE, 0, "all"),
        new Case(1.5, here, 0, false, FontMetricsSidecar.Verdict.STALE_REFERENCE, 2, "all"),
        new Case(1.5, List.of(here.get(0), "other-awt-metrics"), 0, false,
            FontMetricsSidecar.Verdict.FONT_DIFFERENCE, 2, "none"))) {
      Path root = Files.createTempDirectory(directory, "case");
      FontMetricsSidecarFixture.write(root.resolve("official"), "a.svg", SVG, c.delta(), c.host());
      FontMetricsSidecar.References refs = FontMetricsSidecar.References.of(List.of(root));
      assertEquals(2, refs.all().size());
      FontMetricsSidecar.Comparison comparison = FontMetricsSidecar.Comparison.of(
          FontMetricsSidecar.Comparison.measure(refs.all(), m), c.unreferenced(), c.raster());
      assertEquals(c.verdict(), comparison.verdict(), c.toString());
      assertEquals(c.differing(), comparison.differing());
      assertTrue(comparison.describe().startsWith("fontClassification=" + c.verdict().label() + " measurements="
          + (2 + c.unreferenced()) + " referenced=2 unreferenced=" + c.unreferenced() + " differing=" + c.differing()
          + " sameFontEnvironment=" + c.sameEnvironment() + " referenceHost=fixture-host"), comparison.describe());
      assertEquals(c.differing(), comparison.differences().size());
    }
    assertNull(FontMetricsSidecar.Comparison.of(List.of(), 3, false));
  }

  @Test
  void theEnvironmentIsCheckedForEveryReferenceNotOnlyTheFirst() throws Exception {
    JdkTextMeasurer m = new JdkTextMeasurer();
    Path first = Files.createTempDirectory(directory, "a");
    Path second = Files.createTempDirectory(directory, "b");
    FontMetricsSidecarFixture.write(first.resolve("official"), "a.svg", SVG, 0, FontMetricsSidecarFixture.OTHER_HOST);
    FontMetricsSidecarFixture.write(second.resolve("official"), "b.svg", SVG.replace("Alice", "Carol"), 1.5,
        FontMetricsSidecar.thisHostFingerprints());
    FontMetricsSidecar.References refs = FontMetricsSidecar.References.of(List.of(first, second));
    FontMetricsSidecar.Comparison comparison =
        FontMetricsSidecar.Comparison.of(FontMetricsSidecar.Comparison.measure(refs.all(), m), 0, false);
    assertEquals(FontMetricsSidecar.Verdict.STALE_REFERENCE, comparison.verdict(), comparison.describe());
    assertEquals("mixed", comparison.sameEnvironment());
  }

  @Test
  void theAwtFingerprintDoesNotDependOnTheMeasurer() {
    String awt = FontMetricsSidecar.awtFontMetricsHash();
    assertTrue(awt.matches("[0-9a-f]{64}"), awt);
    assertEquals(awt, FontMetricsSidecar.awtFontMetricsHash(), "deterministic");
    assertFalse(awt.equals(HostIdentity.fontMetricsHash(new JdkTextMeasurer())), "not the measurer-based fingerprint");
  }

  @Test
  void theProbeMeasuresTheRequestedBytesOnly() throws Exception {
    Files.createDirectories(official());
    Path svg = Files.writeString(official().resolve("a.svg"), PROBE_SVG);
    String sha = HostIdentity.sha256(Files.readAllBytes(svg));
    FontMetricsProbe probe = new FontMetricsProbe();
    String request = "{\"svg\": " + FontMetricsProbe.json(svg.toString()) + ", \"sha256\": \"%s\", \"oracle\": "
        + "{\"version\": \"1.2026.10\", \"os\": \"Darwin 27.2.0 (arm64)\", \"java\": \"21\", \"font_list_hash\": \"f\"}}";
    DataValue.Obj answer = (DataValue.Obj) JsonReader.read(probe.answer(request.formatted(sha)), 10_000).orElseThrow();
    assertEquals("TRUE", kind(answer, "ok"));
    DataValue.Obj host = (DataValue.Obj) member(answer, "host");
    assertEquals(FontMetricsSidecar.thisHostFingerprints().get(1), text(host, "awtFontMetricsHash"));
    assertEquals(HostIdentity.fontMetricsHash(new JdkTextMeasurer()), text(host, "fontMetricsHash"));
    for (String field : FontMetricsSidecar.REQUIRED_HOST_FIELDS) {
      assertFalse(text(host, field).isEmpty(), field);
    }
    assertEquals("f", text(host, "oracleFontListHash"));
    List<DataValue> runs = ((DataValue.Arr) member(answer, "runs")).items();
    assertEquals(4, runs.size());
    List<DataValue> alice = ((DataValue.Arr) runs.get(0)).items();
    FontSpec font = new FontSpec("sans-serif", 14, false, false);
    JdkTextMeasurer m = new JdkTextMeasurer();
    assertEquals(m.width("Alice", font), Double.parseDouble(((DataValue.Scalar) alice.get(5)).text()));
    assertEquals(m.lineHeight(font), Double.parseDouble(((DataValue.Scalar) alice.get(6)).text()));
    assertEquals(m.ascent(font), Double.parseDouble(((DataValue.Scalar) alice.get(7)).text()));
    assertEquals("35.5", ((DataValue.Scalar) alice.get(8)).text());
    assertEquals(DataValue.Kind.NULL, ((DataValue.Scalar) alice.get(9)).kind(), "no line break");
    for (DataValue run : runs) {
      assertEquals(10, ((DataValue.Arr) run).items().size());
    }
    assertEquals(DataValue.Kind.NULL, ((DataValue.Scalar) ((DataValue.Arr) runs.get(1)).items().get(8)).kind(),
        "no textLength attribute");
    List<DataValue> odd = ((DataValue.Arr) runs.get(2)).items();
    assertEquals(DataValue.Kind.NULL, ((DataValue.Scalar) odd.get(1)).kind(), "unreadable font");
    List<DataValue> multi = ((DataValue.Arr) runs.get(3)).items();
    assertEquals(DataValue.Kind.STRING, ((DataValue.Scalar) multi.get(8)).kind(), "an empty textLength is not absent");
    assertEquals("", ((DataValue.Scalar) multi.get(8)).text());
    assertEquals(m.width("multiline", font), Double.parseDouble(((DataValue.Scalar) multi.get(9)).text()),
        "the width without the line break");

    DataValue.Obj refused = (DataValue.Obj) JsonReader.read(probe.answer(request.formatted("0".repeat(64))), 100)
        .orElseThrow();
    assertEquals("FALSE", kind(refused, "ok"));
    assertTrue(text(refused, "error").contains("not the requested"), text(refused, "error"));

    Files.writeString(svg, "<svg>]]></svg>");
    String broken = HostIdentity.sha256(Files.readAllBytes(svg));
    DataValue.Obj unreadable = (DataValue.Obj) JsonReader.read(probe.answer(request.formatted(broken)), 100)
        .orElseThrow();
    assertEquals("TRUE", kind(unreadable, "ok"));
    assertEquals("NULL", kind(unreadable, "runs"));
    assertTrue(text(unreadable, "unreadable").startsWith("cannot parse SVG"));
    assertFalse(probe.answer("not json").contains("\"ok\": true"));
  }

  @Test
  void textRunsAreSvgTextElementsWithOrWithoutAPrefix() throws Exception {
    String svg = "<s:svg xmlns:s=\"http://www.w3.org/2000/svg\"><s:g><s:text textLength=\"bad\">x</s:text></s:g>"
        + "<o:text xmlns:o=\"urn:other\">foreign</o:text><text textLength=\"\">plain</text>"
        + "<s:text>a<s:tspan>b</s:tspan></s:text></s:svg>";
    List<SvgTextRuns.Run> runs = SvgTextRuns.read(svg.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    assertEquals(List.of("x", "plain", "ab"), runs.stream().map(SvgTextRuns.Run::text).toList());
    assertEquals("bad", runs.get(0).textLength(), "a prefixed SVG text element is a run, so its textLength is checked");
    assertEquals("", runs.get(1).textLength());
    assertNull(runs.get(2).textLength());
    assertEquals(1, runs.get(1).index(), "a text element of another namespace is not a run");
  }

  @Test
  void jsonStringsStayValidWithControlCharactersAndLoneSurrogates() {
    String value = "a\"b\\c\n\u0001\ud800😀";
    String json = FontMetricsProbe.json(value);
    assertEquals("\"a\\\"b\\\\c\\u000a\\u0001\\ud800😀\"", json);
    assertEquals(value, ((DataValue.Scalar) JsonReader.read(json, 10).orElseThrow()).text());
  }

  private static DataValue member(DataValue.Obj obj, String key) {
    return obj.members().stream().filter(m -> m.key().equals(key)).findFirst().orElseThrow().value();
  }

  private static String kind(DataValue.Obj obj, String key) {
    return ((DataValue.Scalar) member(obj, key)).kind().name();
  }

  private static String text(DataValue.Obj obj, String key) {
    return ((DataValue.Scalar) member(obj, key)).text();
  }
}
