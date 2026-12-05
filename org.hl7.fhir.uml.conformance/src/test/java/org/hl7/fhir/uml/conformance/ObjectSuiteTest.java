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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Renders the object suite (the object feature probes and the corpus object files) with the real renderer
 * and runs the comparator over them. The probes may not fall below their floors and their {@code ours/} snapshots
 * must match. The corpus is checked only when {@code UML_CORPUS_DIR} names a fetched corpus with oracle output; it
 * may not fall below its floors, nor drop a tier against the committed baseline.
 */
class ObjectSuiteTest {

  private static final Path OUT = Path.of("target", "conformance");

  /** Accepted corpus results (79 object files with oracle output). */
  private static final int CORPUS_T0 = 83;
  private static final int CORPUS_T1 = 52;
  private static final int CORPUS_T2 = 75;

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

  /** Accepted results per probe family (a file passes a tier when all its images do). */
  @ParameterizedTest
  @CsvSource({ "object, 5, 3, 4" })
  void featureProbesStayAboveTheirFloors(String family, int t0, int t1, int t2) throws IOException {
    Path root = repoRoot().resolve("testdata/features/" + family);
    Path ours = OUT.resolve("ours-features-" + family);
    SequenceSuite.deleteTree(ours);
    ObjectSuite.renderCases(root, ours);
    SuiteRunner.Run run = SequenceSuite.compare("features-" + family, root, ours, OUT, false);
    boolean approve = System.getProperty("conformance.approve") != null;
    List<String> problems = SequenceSuite.snapshots(root, ours, approve);
    System.out.println("OBJECT features-" + family + ": " + run.scorecard().totals());
    assertTrue(problems.isEmpty(),
        "ours/ snapshots differ (run ./mvnw verify -Dconformance.approve and review the diff): " + problems);
    assertTrue(total(run, "t0") >= t0, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= t1, "T1 " + run.scorecard().totals());
    assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), t2), "T2 " + run.scorecard().totals());
  }

  /**
   * The probes whose oracle run had a rejected block compare nothing in the whole-case run above, so every block the
   * oracle drew is compared on its own (87 blocks).
   */
  @ParameterizedTest
  @CsvSource({ "87, 76, 76" })
  void everyDrawnProbeBlockStaysAboveItsFloor(int t0, int t1, int t2) throws IOException {
    Path blocks = OUT.resolve("blocks-object");
    ObjectSuite.splitBlocks(repoRoot().resolve("testdata/features/object"), blocks);
    Path ours = OUT.resolve("ours-blocks-object");
    SequenceSuite.deleteTree(ours);
    ObjectSuite.renderCases(blocks, ours);
    SuiteRunner.Run run = SequenceSuite.compare("blocks-object", blocks, ours, OUT, false);
    System.out.println("OBJECT blocks: " + run.scorecard().totals());
    assertTrue(total(run, "cases") >= 87, "blocks " + run.scorecard().totals());
    assertTrue(total(run, "t0") >= t0, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= t1, "T1 " + run.scorecard().totals());
    assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), t2), "T2 " + run.scorecard().totals());
  }

  @Test
  void corpusObjectFilesDoNotDropATier() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    Path out = FontMetricsMode.corpusOut(OUT);
    SuiteRunner.Run run = ObjectSuite.compareCorpus(corpus, out);
    if (FontMetricsMode.reportOnly("OBJECT", run)) {
      return;
    }
    System.out.println("OBJECT corpus: " + run.scorecard().totals());
    assertTrue(total(run, "t0") >= CORPUS_T0, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= CORPUS_T1, "T1 " + run.scorecard().totals());
    if (SequenceSuite.corpusT2FloorsApply(run)) {
      assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), CORPUS_T2), "T2 " + run.scorecard().totals());
    }
    Path baselineFile = repoRoot().resolve("testdata/corpus/baseline/scorecard.json");
    assumeTrue(Files.isRegularFile(baselineFile), "no baseline committed");
    // an object file must not drop below its own baseline entry; files the baseline does not hold yet are not checked
    List<String> regressions = run.scorecard().regressions(baselineFile, false).stream()
        .filter(r -> !r.contains("missing")).toList();
    assertTrue(regressions.isEmpty(), "regressions: " + regressions);
  }
}
