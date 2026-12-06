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
 * Renders the activity (new syntax) suites with the real renderer and runs the comparator over them. The probes may
 * not fall below their floors and their {@code ours/} snapshots must match; the corpus (only when
 * {@code UML_CORPUS_DIR} names a fetched corpus with oracle output) may not drop a tier against the committed
 * baseline.
 */
class ActivitySuiteTest {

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

  @Test
  void featureProbesStayAboveTheirFloors() throws IOException {
    Path root = repoRoot().resolve("testdata/features/activity");
    Path ours = OUT.resolve("ours-features-activity");
    SequenceSuite.deleteTree(ours);
    ActivitySuite.renderCases(root, ours);
    SuiteRunner.Run run = SequenceSuite.compare("features-activity", root, ours, OUT, false);
    boolean approve = System.getProperty("conformance.approve") != null;
    List<String> problems = SequenceSuite.snapshots(root, ours, approve);
    System.out.println("ACTIVITY features: " + run.scorecard().totals());
    assertTrue(problems.isEmpty(),
        "ours/ snapshots differ (run ./mvnw verify -Dconformance.approve and review the diff): " + problems);
    assertTrue(total(run, "t0") >= FLOOR_T0, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= FLOOR_T1, "T1 " + run.scorecard().totals());
    assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), FLOOR_T2), "T2 " + run.scorecard().totals());
  }

  /**
   * Accepted results of the probe case files (43 since decision 1385; a file passes a tier when all its images do). ACT-04 fails every
   * tier: its image i (a switch without a case) is a crash dump in the oracle and an error without an image here.
   * Decision 1377 (placement model, bullet actions) raised them from 15 / 14 / 8 to the achieved 29 / 29 / 20,
   * decision 1383 (placement round 2: fonts, notes, fork, repeat, partitions) to the achieved 34 / 34 / 27, decision
   * 1385 (placement round 3, eight more probe case files: 43 in all) to the achieved 42 / 42 / 36. Decision 1434 (the
   * drawn warning banners in our own words, decision 1427 item 6) lowers T1 to 39: ACT-03-if (u), ACT-08-placement-lanes
   * (banner) and ACT-09-partition-group (c, m) draw the oracle's banners with other words, at the same size.
   */
  private static final int FLOOR_T0 = 42;
  private static final int FLOOR_T1 = 39;
  private static final int FLOOR_T2 = 36;

  @Test
  void corpusActivityFilesDoNotDropATier() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    Path out = FontMetricsMode.corpusOut(OUT);
    SuiteRunner.Run run = ActivitySuite.compareCorpus(corpus, out);
    if (FontMetricsMode.reportOnly("ACTIVITY", run)) {
      return;
    }
    System.out.println("ACTIVITY corpus: " + run.scorecard().totals());
    Path baselineFile = repoRoot().resolve("testdata/corpus/baseline/scorecard.json");
    assumeTrue(Files.isRegularFile(baselineFile), "no baseline committed");
    // the committed baseline holds the sequence files only; an activity file must not drop below its own entry
    List<String> regressions = SequenceSuite.regressions(run, baselineFile).stream()
        .filter(r -> !r.contains("missing")).toList();
    assertTrue(regressions.isEmpty(), "regressions: " + regressions);
  }
}
