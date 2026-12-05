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
import java.util.List;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.junit.jupiter.api.Test;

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
    assertEquals(cases, total(run, "t1"), run.scorecard().totals().toString());
    assertEquals(cases, total(run, "t2"), run.scorecard().totals().toString());
  }

  @Test
  void corpusDataFilesStayAtTheirFloors() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    Path out = FontMetricsMode.corpusOut(OUT);
    Path official = DataSuite.renderCorpus(corpus, out);
    SuiteRunner.Run run = SequenceSuite.compare("corpus-data", official, out.resolve("ours-corpus-data"), out, true);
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
