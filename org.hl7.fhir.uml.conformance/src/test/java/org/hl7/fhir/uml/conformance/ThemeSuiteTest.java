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
import org.hl7.fhir.uml.conformance.compare.CaseResult;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.junit.jupiter.api.Test;

/**
 * Renders the theme probes (WP-5.1) with the real renderer, checks the {@code ours/} snapshots of the families that
 * have a renderer and holds the per-image tier floors: the mindmap probes pass every tier under every theme, the
 * sequence probes pass T1 under all themes but {@code spacelab}, the error cases match the oracle.
 */
class ThemeSuiteTest {

  private static final Path OUT = Path.of("target", "conformance");

  private static Path repoRoot() {
    Path p = Path.of("").toAbsolutePath();
    while (p != null && !Files.isDirectory(p.resolve("testdata").resolve("features"))) {
      p = p.getParent();
    }
    assertTrue(p != null, "repository root not found");
    return p;
  }

  private static int passing(SuiteRunner.Run run, String caseId, int tier) {
    int n = 0;
    for (CaseResult r : run.results()) {
      if (!r.id.equals(caseId)) {
        continue;
      }
      for (CaseResult.Image img : r.images) {
        var t = tier == 1 ? img.t1 : img.t2;
        if (t != null && t.pass) {
          n++;
        }
      }
    }
    return n;
  }

  @Test
  void themeProbesKeepTheirSnapshotsAndFloors() throws IOException {
    Path root = repoRoot().resolve("testdata/features/themes");
    SuiteRunner.Run run = ThemeSuite.run(root, OUT, false);
    System.out.println("THEMES features: " + run.scorecard().totals());
    boolean approve = System.getProperty("conformance.approve") != null;
    List<String> problems = ThemeSuite.snapshots(root, OUT, approve);
    assertTrue(problems.isEmpty(),
        "ours/ snapshots differ (run ./mvnw verify -Dconformance.approve and review the diff): " + problems);
    // mindmap: default, plain, spacelab, toy and vibrant all pass T1 and T2
    assertTrue(passing(run, "THM-06-mindmap", 1) >= 5, "mindmap T1");
    assertTrue(passing(run, "THM-06-mindmap", 2) >= 5, "mindmap T2");
    // sequence: default, plain, toy, vibrant pass T1 (spacelab lacks the gradient group frame and title box);
    // T2 holds for default, toy and vibrant (plain: Verdana line heights of messages are not fitted)
    assertTrue(passing(run, "THM-01-sequence", 1) >= 4, "sequence T1");
    assertTrue(passing(run, "THM-01-sequence", 2) >= 3, "sequence T2");
    // decision 1364 rule 5: in plain a stick figure takes no margin and a padding of 0.5, a participant box 10 on
    // each side; all fifteen THM-12 images (default and plain, actors and participants) pass T1 and T2
    assertTrue(passing(run, "THM-12-plain-actor-heads", 1) >= 15, "plain actor heads T1");
    assertTrue(passing(run, "THM-12-plain-actor-heads", 2) >= 15, "plain actor heads T2");
    // class (and object) diagrams take the theme through DirectiveReplay: all five looks pass T2 and T1 but spacelab,
    // whose title frame gradient (furniture, as in the sequence probe) is not drawn
    assertTrue(passing(run, "THM-02-class", 1) >= 4, "class T1");
    assertTrue(passing(run, "THM-02-class", 2) >= 5, "class T2");
    // the error cases are the oracle's: no image for the file theme and the unknown theme
    for (CaseResult r : run.results()) {
      if (r.id.equals("THM-07-file-and-errors")) {
        assertTrue(r.t0(), "THM-07 T0 " + r.t0.issues);
      }
    }
  }
}
