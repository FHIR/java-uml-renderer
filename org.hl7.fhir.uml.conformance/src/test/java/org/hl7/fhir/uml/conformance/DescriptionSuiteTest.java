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

import static org.junit.jupiter.api.Assertions.assertFalse;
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
   * (spec 16.9). The preproc floors are three lower on every tier (35, 31, 34 became 32, 28, 31) since T0 includes the
   * first error line (decision 1353): PRE-06-define (the oracle fails at the line of a {@code !definelong} call, we one
   * line later) and PRE-11-error-material-macro-case and PRE-11-error-material-no-common (the unsupported material
   * library is reported at the include, the oracle fails two lines later); the last two end with the material
   * resources (decision 1348 section 1).
   */
  @ParameterizedTest
  @CsvSource({ "description, 18, 16, 17", "preproc, 32, 28, 31" })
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

  /**
   * The probes that stay open on purpose (decision 1342, features.md CMP-09 and CMP-16): they are recorded as gaps, so
   * a change that closes one fails here and asks for the floors above and the features row to be tightened, and a change
   * that makes the supported part worse fails too.
   */
  @Test
  void deferredDescriptionBlocksStayRecordedGaps() throws IOException {
    Path root = repoRoot().resolve("testdata/features/description");
    Path ours = OUT.resolve("ours-features-description-gaps");
    SequenceSuite.deleteTree(ours);
    DescriptionSuite.renderCases(root, ours);
    SuiteRunner.Run run = SequenceSuite.compare("features-description-gaps", root, ours, OUT, false);
    boolean seen = false;
    for (var r : run.results()) {
      if (r.id.equals("CMP-09-port-class-mixing")) {
        // ports of a class-mixed component are not drawn: no tier passes
        seen = true;
        assertFalse(r.t0() || r.t1() || r.t2(), "CMP-09 class-mixing now passes a tier: update the floors and features.md");
      }
      if (r.id.equals("CMP-16-archimate-library")) {
        // the library probe: T0 and T2 pass, T1 fails on CMP-16/i, a grouping nested in a library group (decision 1342)
        assertTrue(r.t0(), "CMP-16 library T0");
        assertTrue(r.t2(), "CMP-16 library T2");
        assertFalse(r.t1(), "CMP-16 library now passes T1: update the floors and features.md");
      }
    }
    assertTrue(seen, "CMP-09-port-class-mixing not found");
  }
}
