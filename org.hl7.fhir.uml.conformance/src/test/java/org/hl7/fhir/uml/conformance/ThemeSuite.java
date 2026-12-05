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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.conformance.svg.SvgFontEvidence;

/**
 * Renders the theme probes (testdata/features/themes: one case per family, each holding the same diagram under the
 * default look and under each built-in theme) with the public renderer and compares them with the stored official
 * output. Only stored output is read; the oracle is never run.
 */
public final class ThemeSuite {

  /**
   * The probe cases whose family has a renderer on this branch; the others (state, description) are rendered and
   * compared too but are not snapshotted until their renderers take the theme layer (decision 1100).
   */
  public static final List<String> IMPLEMENTED = List.of("THM-01-sequence", "THM-02-class", "THM-03-activity",
      "THM-03-activity-plain-margins", "THM-06-mindmap", "THM-07-file-and-errors", "THM-11-legend-frame",
      "THM-12-plain-actor-heads");

  private ThemeSuite() {
  }

  /** The {@code ours/} snapshots of the implemented cases (or, with approve, rewrites them); returns the differences. */
  public static List<String> snapshots(Path themesRoot, Path out, boolean approve) throws IOException {
    List<String> problems = new ArrayList<>();
    List<SvgFontEvidence.Pair> differences = new ArrayList<>();
    Path oursRoot = out.resolve("ours-features-themes");
    for (String c : IMPLEMENTED) {
      problems.addAll(SequenceSuite.snapshots(themesRoot.resolve(c), oursRoot.resolve(c), approve, differences));
    }
    SvgFontEvidence.snapshots(oursRoot, differences, FontMetricsMode.featureMeasurer());
    return problems;
  }

  /** Renders every case below the root into outRoot and runs the comparator over them. */
  public static SuiteRunner.Run run(Path themesRoot, Path out, boolean raster) throws IOException {
    Path ours = out.resolve("ours-features-themes");
    SequenceSuite.deleteTree(ours);
    TreeSuite.renderCases(themesRoot, ours);
    return SequenceSuite.compare("features-themes", themesRoot, ours, out, raster);
  }

  /** Command line: {@code ThemeSuite OUTDIR}. */
  public static void main(String[] args) throws IOException {
    Path repo = Path.of("").toAbsolutePath();
    while (repo != null && !Files.isDirectory(repo.resolve("testdata").resolve("features"))) {
      repo = repo.getParent();
    }
    SuiteRunner.Run run = run(repo.resolve("testdata/features/themes"), Path.of(args[0]), false);
    System.out.println("themes: " + run.scorecard().totals());
  }
}
