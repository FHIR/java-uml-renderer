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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Renders the JSON and YAML suites with the real renderer and runs the comparator over them. The probes
 * (features/json) must stay at 100% on tiers 0 to 2 and their {@code ours/} snapshots must match; the corpus data
 * files (only when {@code UML_CORPUS_DIR} names a fetched corpus with oracle output) may not fall below the accepted
 * result: T0 100%, T1 at least 99%, T2 at least 80% (the one nested FHIR resource example is placed 45 px off, see
 * decision 0400).
 */
class DataSuiteTest {

  private static final Path OUT = Path.of("target", "conformance");

  private static Path repoRoot() {
    Path p = Path.of("").toAbsolutePath();
    while (p != null && !Files.isDirectory(p.resolve("testdata").resolve("features"))) {
      p = p.getParent();
    }
    assertTrue(p != null, "repository root not found");
    return p;
  }

  private static int total(SuiteRunner.Run run, String key) {
    return ((Number) run.scorecard().totals().get(key)).intValue();
  }

  /** {@code -Dconformance.approve} rewrites the committed {@code ours/} snapshots; otherwise they must match. */
  private static void assertSnapshots(Path suiteRoot, Path oursRoot) throws IOException {
    boolean approve = System.getProperty("conformance.approve") != null;
    List<String> problems = SequenceSuite.snapshots(suiteRoot, oursRoot, approve);
    assertTrue(problems.isEmpty(),
        "ours/ snapshots differ (run ./mvnw verify -Dconformance.approve and review the diff): " + problems);
  }

  @Test
  void skippedDataBlocksEachCountAsOneImage(@TempDir Path dir) throws IOException {
    Path source = Files.writeString(dir.resolve("case.puml"), """
        @startjson
        {"first": 1}
        @endjson
        @startuml
        A -> B
        @enduml
        @startjson
        !include missing.puml
        @endjson
        @startjson
        {"explode": 2}
        @endjson
        @startjson
        {"last": 3}
        @endjson
        """);
    Path out = dir.resolve("out");
    var delegate = new JdkTextMeasurer();
    TextMeasurer measurer = new TextMeasurer() {
      @Override
      public double width(String text, FontSpec font) {
        if (text.contains("explode")) {
          throw new IllegalStateException("test data layout failure");
        }
        return delegate.width(text, font);
      }

      @Override
      public double lineHeight(FontSpec font) {
        return delegate.lineHeight(font);
      }

      @Override
      public double ascent(FontSpec font) {
        return delegate.ascent(font);
      }
    };
    assertEquals(2, DataSuite.renderSource(source, "case.puml", dir, out, measurer));

    try (var files = Files.list(out)) {
      assertEquals(List.of("case.svg", "case_004.svg", "result.json"),
          files.map(path -> path.getFileName().toString()).sorted().toList());
    }
    var result = Json.parseObject(Files.readString(out.resolve("result.json")));
    assertEquals("error", result.get("status"));
    String notes = result.get("notes").toString();
    for (String expected : List.of("not a data diagram", "missing.puml", "test data layout failure")) {
      assertTrue(notes.contains(expected), notes);
    }
  }

  @Test
  void featureProbesPassTiersZeroToTwo() throws IOException {
    Path root = repoRoot().resolve("testdata/features/json");
    Path ours = OUT.resolve("ours-features-data");
    SequenceSuite.deleteTree(ours);
    DataSuite.renderCases(root, ours);
    SuiteRunner.Run run = SequenceSuite.compare("features-data", root, ours, OUT, false);
    assertSnapshots(root, ours);
    int cases = total(run, "cases");
    assertEquals(2, cases);
    assertEquals(cases, total(run, "t0"), run.scorecard().totals().toString());
    // every image passes T1 and T2 except the invalid-data notices, which say the oracle's message in our own words
    // (decision 1434, decision 1427 item 6): the one text differs, so T1 fails and T2 has no element to match
    int images = 0;
    Set<String> noticesSeen = new HashSet<>();
    for (String c : List.of("JSN-01-json", "JSN-02-yaml")) {
      for (Object o : (List<?>) run.scorecard().cases.get(c).get("perImage")) {
        Map<?, ?> image = (Map<?, ?>) o;
        String name = c + "/" + image.get("name");
        boolean reworded = REWORDED_NOTICES.contains(name);
        if (reworded) {
          noticesSeen.add(name);
        }
        assertEquals(!reworded, image.get("t1"), c + " " + image);
        assertEquals(!reworded, image.get("t2"), c + " " + image);
        images++;
      }
    }
    assertEquals(FEATURE_IMAGES, images, "images of JSN-01 and JSN-02");
    assertEquals(REWORDED_NOTICES, noticesSeen);
  }

  /** The images of JSN-01-json (26) and JSN-02-yaml (20): a new probe image changes this count on purpose. */
  private static final int FEATURE_IMAGES = 46;

  /** The feature images that draw the invalid-data notice (decision 1434). */
  private static final Set<String> REWORDED_NOTICES = Set.of("JSN-01-json/j.svg", "JSN-01-json/y.svg",
      "JSN-02-yaml/h.svg", "JSN-02-yaml/r.svg");

  @Test
  void corpusDataFilesStayAtTheirFloors() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    Path out = FontMetricsMode.corpusOut(OUT);
    Path official = DataSuite.renderCorpus(corpus, out);
    SuiteRunner.Run run = SequenceSuite.compare(
        "corpus-data", official, out.resolve("ours-corpus-data"), out, true, corpus);
    if (FontMetricsMode.reportOnly("DATA", run)) {
      return;
    }
    int cases = total(run, "cases");
    assertTrue(cases >= 5, run.scorecard().totals().toString());
    assertEquals(cases, total(run, "t0"), run.scorecard().totals().toString());
    assertTrue(total(run, "t1") * 100 >= cases * 99, run.scorecard().totals().toString());
    if (SequenceSuite.corpusT2FloorsApply(run)) {
      assertTrue(total(run, "t2") * 100 >= cases * 80, run.scorecard().totals().toString());
    }
  }
}
