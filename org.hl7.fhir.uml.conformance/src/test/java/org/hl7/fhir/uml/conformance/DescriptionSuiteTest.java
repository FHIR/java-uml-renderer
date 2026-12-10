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
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.text.FontEvidence;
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
   * Accepted results per probe family (a file passes a tier when all its images do). The preproc floors are 49, 44 and 48
   * of 52 cases. Three cases fail every tier and are not about the standard library: PRE-06-define (the oracle fails at
   * the line of a {@code !definelong} call, we one line later: T0 includes the first error line, decision 1353),
   * PRE-07-variables (a {@code BackgroundColor} line the description parser rejects) and PRE-11-archimate-relations (arrow
   * words, decision 1324). T1 also fails for the ArchiMate icon cases (decision 1324) and PRE-12-body-blocks. PRE-12-local-library
   * ({@code a -[hidden]R- b} beside two directed edges between the same pair) passes T2 since decision 1363: a pair
   * collapses to its longest link in description diagrams (spec 20.1 R-D2). The two {@code PRE-11-error-material-*} cases decision 1353 had lowered the floors for
   * (macro-case, no-common) pass now that the material library exists (decisions 1349, 1355), and so do all the material
   * probes, three tiers each. Decision 1363 registered PRE-06-definelong-call-forms, PRE-07-bare-element-lines and
   * PRE-11-archimate-arrow-words as known gaps (rules 8 to 10 of decision 1362: the function-like call forms, bare
   * element lines and the ArchiMate arrow words are not implemented, so the image sets differ and they fail every tier).
   * Decision 1364 rule 10 implemented the arrow words (the {@code ~} body, the {@code @} end and the two-backslash half arrow): PRE-11-archimate-arrow-words and
   * PRE-11-archimate-relations pass every tier. Rule 9 (a bare element line is an actor) makes PRE-07-variables and
   * PRE-07-bare-element-lines pass (floors 53, 48, 53 of 55).
   * Rule 8 (a function-like define is called only as NAME(args); {@code !definelong NAME} is function-like) makes PRE-06-define and
   * PRE-06-definelong-call-forms pass: floors 55, 50, 55 of 55 (T1 fails for the ArchiMate icon cases and PRE-12-body-blocks only). A case with several images is compared by image names and first error
   * line only (the scorecard has no per-image rows for it), so these passes say the right blocks error and the right images exist.
   */
  @ParameterizedTest
  @CsvSource({ "description, 19, 17, 17", "preproc, 55, 50, 55" })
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
    assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), t2), "T2 " + run.scorecard().totals());
  }

  @Test
  void corpusDescriptionFilesDoNotDropATier() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    Path out = FontMetricsMode.corpusOut(OUT);
    SuiteRunner.Run run = DescriptionSuite.compareCorpus(corpus, out);
    if (FontMetricsMode.reportOnly("DESCRIPTION", run)) {
      return;
    }
    System.out.println("DESCRIPTION corpus: " + run.scorecard().totals());
    assertTrue(total(run, "t0") >= CORPUS_T0, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= CORPUS_T1, "T1 " + run.scorecard().totals());
    if (SequenceSuite.corpusT2FloorsApply(run)) {
      assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), CORPUS_T2), "T2 " + run.scorecard().totals());
    }
    Path baselineFile = repoRoot().resolve("testdata/corpus/baseline/scorecard.json");
    assumeTrue(Files.isRegularFile(baselineFile), "no baseline committed");
    // a class file must not drop below its own baseline entry; files the baseline does not hold yet are not checked
    List<String> regressions = SequenceSuite.regressions(run, baselineFile).stream()
        .filter(r -> !r.contains("missing")).toList();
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
        // Class-mixed ports were drawn in decision 1358; decision 1445 adds the plain description blocks.
        // Content now passes for the whole case. The unlinked mixed block still has a canvas-size gap.
        seen = true;
        assertTrue(r.t0(), "CMP-09 class-mixing T0");
        assertTrue(r.t1(), "CMP-09 class-mixing T1");
        assertFalse(r.t2(), "CMP-09 class-mixing now passes T2: update the floors and features.md");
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
