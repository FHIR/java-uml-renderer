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

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.hl7.fhir.uml.conformance.compare.Scorecard;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Renders the description suites (the component, deployment and use case probes, and the corpus description files) with the real renderer
 * and runs the comparator over them. The probes may not fall below their floors and their {@code ours/} snapshots
 * must match. The corpus is checked only when {@code UML_CORPUS_DIR} names a fetched corpus with oracle output; it
 * may not fall below its floors, nor drop a tier against the committed baseline.
 */
class DescriptionSuiteTest {

  private static final Path OUT = Path.of("target", "conformance");

  /** Accepted corpus results (description files with oracle output). */
  private static final int CORPUS_T0 = 245;
  private static final int CORPUS_T1 = 216;
  private static final int CORPUS_T2 = 204;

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

  /**
   * Accepted results per probe family (a file passes a tier when all its images do). The preproc T2 floor is 34, not 35:
   * PRE-12 draws {@code a -[hidden]R- b} beside two directed edges between the same pair, and the oracle keeps the nodes on
   * two ranks where the same-rank model (decision 1325, spec 16.3: any flat edge makes the pair flat) puts them on one
   * (spec 16.9).
   */
  @ParameterizedTest
  @CsvSource({ "description, 16, 15, 14", "preproc, 35, 27, 34" })
  void featureProbesStayAboveTheirFloors(String family, int t0, int t1, int t2) throws IOException {
    Path root = repoRoot().resolve("testdata/features/" + family);
    Path ours = OUT.resolve("ours-features-" + family);
    SequenceSuite.deleteTree(ours);
    DescriptionSuite.renderCases(root, ours);
    SuiteRunner.Run run = SequenceSuite.compare("features-" + family, root, ours, OUT, false);
    boolean approve = System.getProperty("conformance.approve") != null;
    List<String> problems = SequenceSuite.snapshots(root, ours, approve);
    System.out.println("DESCRIPTION features-" + family + ": " + run.scorecard().totals());
    assertTrue(problems.isEmpty(),
        "ours/ snapshots differ (run ./mvnw verify -Dconformance.approve and review the diff): " + problems);
    assertTrue(total(run, "t0") >= t0, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= t1, "T1 " + run.scorecard().totals());
    assertTrue(total(run, "t2") >= t2, "T2 " + run.scorecard().totals());
  }

  @Test
  void corpusDescriptionFilesDoNotDropATier() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    SuiteRunner.Run run = DescriptionSuite.compareCorpus(corpus, OUT);
    System.out.println("DESCRIPTION corpus: " + run.scorecard().totals());
    assertTrue(total(run, "t0") >= CORPUS_T0, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= CORPUS_T1, "T1 " + run.scorecard().totals());
    assertTrue(total(run, "t2") >= CORPUS_T2, "T2 " + run.scorecard().totals());
    Path baselineFile = repoRoot().resolve("testdata/corpus/baseline/scorecard.json");
    assumeTrue(Files.isRegularFile(baselineFile), "no baseline committed");
    // a class file must not drop below its own baseline entry; files the baseline does not hold yet are not checked
    List<String> regressions = run.scorecard().regressions(Scorecard.read(baselineFile), false).stream()
        .filter(r -> !r.endsWith("dropped T3")).filter(r -> !r.contains("missing")).toList();
    assertTrue(regressions.isEmpty(), "regressions: " + regressions);
  }
}
