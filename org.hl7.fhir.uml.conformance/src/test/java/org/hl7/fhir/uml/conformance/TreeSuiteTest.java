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
 * Renders the mindmap and WBS suites with the real renderer and runs the comparator over them. The probes may not
 * fall below their floors; the corpus (only when {@code UML_CORPUS_DIR} names a fetched corpus with oracle output)
 * may not fall below the accepted tier counts. The scorecards are written below {@code target} only.
 */
class TreeSuiteTest {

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

  private static SuiteRunner.Run featureRun(String family) throws IOException {
    Path root = repoRoot().resolve("testdata/features/" + family);
    Path ours = OUT.resolve("ours-features-" + family);
    SequenceSuite.deleteTree(ours);
    TreeSuite.renderCases(root, ours);
    boolean approve = System.getProperty("conformance.approve") != null;
    List<String> problems = SequenceSuite.snapshots(root, ours, approve);
    assertTrue(problems.isEmpty(),
        "ours/ snapshots differ (run ./mvnw verify -Dconformance.approve and review the diff): " + problems);
    return TreeSuite.compare("features-" + family, root, ours, OUT, false);
  }

  @Test
  void mindmapProbesStayAboveTheirFloors() throws IOException {
    SuiteRunner.Run run = featureRun("mindmap");
    assertTrue(total(run, "t0") >= 10, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= 6, "T1 " + run.scorecard().totals());
    assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), 6), "T2 " + run.scorecard().totals());
  }

  @Test
  void wbsProbesStayAboveTheirFloors() throws IOException {
    SuiteRunner.Run run = featureRun("wbs");
    assertTrue(total(run, "t0") >= 1, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= 1, "T1 " + run.scorecard().totals());
    assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), 1), "T2 " + run.scorecard().totals());
  }

  @Test
  void corpusTreeFilesStayAboveTheirFloors() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    Path out = FontMetricsMode.corpusOut(OUT);
    Path official = TreeSuite.renderCorpus(corpus, out);
    SuiteRunner.Run run = SequenceSuite.compare(
        "corpus-tree", official, out.resolve("ours-corpus-tree"), out, true, corpus);
    if (FontMetricsMode.reportOnly("TREE", run)) {
      return;
    }
    // the accepted result: 92 mindmap and WBS files, T1 for all (the plain and spacelab themes, decision 1100)
    assertTrue(total(run, "t0") >= 92, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= 92, "T1 " + run.scorecard().totals());
    if (SequenceSuite.corpusT2FloorsApply(run)) {
      assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), 91), "T2 " + run.scorecard().totals());
    }
  }
}
