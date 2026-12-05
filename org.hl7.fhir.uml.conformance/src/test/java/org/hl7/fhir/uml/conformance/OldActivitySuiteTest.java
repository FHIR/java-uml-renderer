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
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.text.FontEvidence;
import org.junit.jupiter.api.Test;

/**
 * Renders the legacy activity suites (the feature probes and the corpus files of the family) with the real renderer and runs
 * the comparator over them. The probes may not fall below their floors and their {@code ours/} snapshots must match.
 * The corpus is checked only when {@code UML_CORPUS_DIR} names a fetched corpus with oracle output; it may not fall
 * below its floors. The scorecards are written to {@code target/conformance} ({@code scorecard-corpus-oldactivity.json}).
 */
class OldActivitySuiteTest {

  private static final Path OUT = Path.of("target", "conformance");
  private static final GraphFamilySuite FAMILY = GraphFamilySuite.oldActivity();

  /** Accepted corpus results (8 legacy activity files with oracle output). */
  private static final int CORPUS_T0 = 8;
  private static final int CORPUS_T1 = 8;
  private static final int CORPUS_T2 = 7;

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

  @Test
  void featureProbesStayAboveTheirFloors() throws IOException {
    Path root = FAMILY.probeRoot(repoRoot());
    Path ours = OUT.resolve("ours-features-oldactivity");
    SequenceSuite.deleteTree(ours);
    FAMILY.renderCases(root, ours);
    SuiteRunner.Run run = SequenceSuite.compare("features-oldactivity", root, ours, OUT, false);
    boolean approve = System.getProperty("conformance.approve") != null;
    List<String> problems = SequenceSuite.snapshots(root, ours, approve);
    System.out.println("LEGACY ACTIVITY features: " + run.scorecard().totals());
    assertTrue(problems.isEmpty(),
        "ours/ snapshots differ (run ./mvnw verify -Dconformance.approve and review the diff): " + problems);
    assertTrue(total(run, "t0") >= 4, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= 4, "T1 " + run.scorecard().totals());
    assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), 4), "T2 " + run.scorecard().totals());
  }

  @Test
  void corpusFilesStayAboveTheirFloors() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    Path out = FontMetricsMode.corpusOut(OUT);
    SuiteRunner.Run run = FAMILY.compareCorpus(corpus, out);
    if (FontMetricsMode.reportOnly("LEGACY ACTIVITY", run)) {
      return;
    }
    System.out.println("LEGACY ACTIVITY corpus: " + run.scorecard().totals());
    assertTrue(total(run, "t0") >= CORPUS_T0, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= CORPUS_T1, "T1 " + run.scorecard().totals());
    if (SequenceSuite.corpusT2FloorsApply(run)) {
      assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), CORPUS_T2), "T2 " + run.scorecard().totals());
    }
  }
}
