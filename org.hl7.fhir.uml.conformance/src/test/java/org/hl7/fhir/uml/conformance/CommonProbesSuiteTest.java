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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.text.FontEvidence;
import org.junit.jupiter.api.Test;

/**
 * Renders the oracle probes that live in {@code testdata/features/common} (the furniture and scale probes COM-01 to
 * COM-10, and the graph probes LAY-32 to LAY-35, CMP-09-port-label-side-lr and CMP-20-anonymous-group-names that wait
 * there until the engine matches, decisions 1350 and 1352) with the real renderer and runs the comparator over
 * them. The paper cases of the core module ({@code CommonCasesTest}) read only the directories that have an
 * {@code expected.properties}; these are scored against stored official output. The {@code ours/} snapshots must match;
 * a probe that differs from the oracle is a known gap, held by the floors below, never a pass.
 */
class CommonProbesSuiteTest {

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
  void commonProbesStayAboveTheirFloors() throws IOException {
    Path root = repoRoot().resolve("testdata/features/common");
    Path ours = OUT.resolve("ours-features-common");
    SequenceSuite.deleteTree(ours);
    ClassSuite.renderCases(root, ours);
    SuiteRunner.Run run = SequenceSuite.compare("features-common", root, ours, OUT, false);
    boolean approve = System.getProperty("conformance.approve") != null;
    List<String> problems = SequenceSuite.snapshots(root, ours, approve);
    System.out.println("COMMON features: " + run.scorecard().totals());
    assertTrue(problems.isEmpty(),
        "ours/ snapshots differ (run ./mvnw verify -Dconformance.approve and review the diff): " + problems);
    // Decision 1364 rule 7: COM-14 matches the oracle in 47 of its 49 blocks (scale abc/0/bare error at the statement,
    // scale -3 is a link, a line later in state, activity and mindmap blocks); decision 1377: the last two,
    // mind-zero-width and mind-one-width, are an activity diagram of the bullet lines "* a" / "** b" (spec activity 21)
    // and now pass every tier, so COM-14 passes and the floors rose by one each.
    // 24 case files (decision 1363 registered the eight round 3A/3B probes: COM-13 passes every tier; LAY-50
    // fails T0 because ours renders other blocks or errors in one, LAY-51 to LAY-55 pass T0 and T1 and fail T2 on the
    // graph invariants of the oracle's layout), a file passes a tier when all its images do. Known gaps (not passes), decisions 1350, 1352, 1356,
    // 1358: T1 fails for COM-06, COM-08 (not scale related) and COM-09 (the 49 graph blocks whose layout is 1 to 2 px
    // off the oracle's natural width, so the fitted font differs); T2 also for COM-03 and LAY-35 (cluster rank grid) and
    // CMP-09-port-label-side-lr (the label sides match, the rank gaps to the ports and the cluster heights do not)
    assertTrue(total(run, "t0") >= 23, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= 19, "T1 " + run.scorecard().totals());
    assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), 16), "T2 " + run.scorecard().totals());
  }
}
