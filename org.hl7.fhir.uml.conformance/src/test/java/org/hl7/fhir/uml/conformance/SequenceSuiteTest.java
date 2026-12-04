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
import org.hl7.fhir.uml.conformance.compare.Scorecard;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.junit.jupiter.api.Test;

/**
 * Renders the sequence suites with the real renderer and runs the comparator over them. The publisher suite must stay
 * at 100% on tiers 0 to 2; the probes may not fall below the floors; the corpus (only when {@code UML_CORPUS_DIR}
 * names a fetched corpus with oracle output) may not drop a tier against the committed baseline.
 */
class SequenceSuiteTest {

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
  void publisherSuitePassesTiersZeroToTwo() throws IOException {
    Path root = repoRoot().resolve("testdata/publisher");
    Path ours = OUT.resolve("ours-publisher");
    SequenceSuite.deleteTree(ours);
    SequenceSuite.renderCases(root, ours);
    SuiteRunner.Run run = SequenceSuite.compare("publisher", root, ours, OUT, false);
    assertSnapshots(root, ours);
    int cases = total(run, "cases");
    assertTrue(cases > 0);
    assertEquals(cases, total(run, "t0"));
    assertEquals(cases, total(run, "t1"));
    assertEquals(cases, total(run, "t2"));
  }

  @Test
  void featureProbesStayAboveTheirFloors() throws IOException {
    Path root = repoRoot().resolve("testdata/features/sequence");
    Path ours = OUT.resolve("ours-features");
    SequenceSuite.deleteTree(ours);
    SequenceSuite.renderCases(root, ours);
    SuiteRunner.Run run = SequenceSuite.compare("features-sequence", root, ours, OUT, false);
    assertSnapshots(root, ours);
    // floors are the accepted result (case files, a file passes when all its images do), 99 case files; T0 and T1 stop short
    // of 99 because the oracle draws some SEQ-04/06/11/25 probes as class, state or description diagrams (decision 0090);
    // decision 1357 (rules 1 to 6 of 1351 / spec sequence 21) moved the probes to 95 / 94 / 87
    assertTrue(total(run, "t0") >= 95, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= 94, "T1 " + run.scorecard().totals());
    assertTrue(total(run, "t2") >= 87, "T2 " + run.scorecard().totals());
  }

  @Test
  void corpusSequenceFilesDoNotDropATier() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    Path official = SequenceSuite.renderCorpus(corpus, OUT);
    SuiteRunner.Run run = SequenceSuite.compare("corpus", official, OUT.resolve("ours-corpus"), OUT, false);
    Path baselineFile = repoRoot().resolve("testdata/corpus/baseline/scorecard.json");
    assumeTrue(Files.isRegularFile(baselineFile), "no baseline committed");
    // raster results depend on the machine's fonts, so tier 3 is left to the scorecard report
    List<String> regressions = run.scorecard().regressions(Scorecard.read(baselineFile), false).stream()
        .filter(r -> !r.endsWith("dropped T3")).toList();
    assertTrue(regressions.isEmpty(), "regressions: " + regressions);
  }
}
