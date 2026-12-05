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
import java.util.stream.Stream;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.text.FontEvidence;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Renders the text feature probes that have an implementation (the {@code TXT-14-icon-*} OpenIconic cases, which
 * span every diagram family, the wrap and furniture-quote probes TXT-18 and TXT-19 and the two style probes of the
 * ArchiMate colour names and the class furniture selectors) with the real renderer and compares them with the stored oracle output. The probes may
 * not fall below their floors and their {@code ours/} snapshots must match. A probe holds several blocks and the
 * oracle rejected some of them, which would compare nothing in a whole-case run, so every block the oracle drew is
 * also compared on its own.
 */
class TextSuiteTest {

  private static final Path OUT = Path.of("target", "conformance");
  /** Text probe folders (name prefixes) this suite owns; add the prefix of each new text probe family. */
  private static final List<String> PREFIXES = List.of("TXT-08-legend-table-", "TXT-09-list-levels", "TXT-13-", "TXT-14-icon-", "TXT-15-",
      "TXT-18-wrap-width-graph", "TXT-19-furniture-quotes");
  /** Style probe folders (under testdata/features/style) that the class renderer draws and this suite snapshots too. */
  private static final List<String> STYLE_CASES = List.of("STY-01-colours-archimate-names",
      "STY-07-style-blocks-class-furniture");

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
   * A work copy of the owned probe folders (source, official output and the committed ours/ snapshot), so the shared
   * suite helpers, which do not follow links, see only those. {@link #saveSnapshots} copies approved snapshots back.
   */
  private static Path ownedCases() throws IOException {
    Path text = repoRoot().resolve("testdata/features/text");
    Path root = OUT.resolve("cases-text");
    SequenceSuite.deleteTree(root);
    Files.createDirectories(root);
    try (Stream<Path> s = Files.list(text)) {
      for (Path d : s.filter(Files::isDirectory).sorted().toList()) {
        String n = d.getFileName().toString();
        if (PREFIXES.stream().anyMatch(n::startsWith) && Files.isRegularFile(d.resolve("case.puml"))) {
          copyTree(d, root.resolve(n));
        }
      }
    }
    for (String n : STYLE_CASES) {
      Path d = repoRoot().resolve("testdata/features/style").resolve(n);
      assertTrue(Files.isRegularFile(d.resolve("case.puml")), "missing style case " + n);
      copyTree(d, root.resolve(n));
    }
    return root;
  }

  private static void copyTree(Path from, Path to) throws IOException {
    try (Stream<Path> s = Files.walk(from)) {
      for (Path p : s.toList()) {
        Path dst = to.resolve(from.relativize(p).toString());
        if (Files.isDirectory(p)) {
          Files.createDirectories(dst);
        } else {
          Files.copy(p, dst, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
      }
    }
  }

  /** After an approved run, the work copy's ours/ folders replace the committed ones. */
  private static void saveSnapshots(Path cases) throws IOException {
    Path text = repoRoot().resolve("testdata/features/text");
    Path style = repoRoot().resolve("testdata/features/style");
    try (Stream<Path> s = Files.list(cases)) {
      for (Path d : s.filter(Files::isDirectory).sorted().toList()) {
        String n = d.getFileName().toString();
        Path real = (STYLE_CASES.contains(n) ? style : text).resolve(n).resolve("ours");
        SequenceSuite.deleteTree(real);
        if (Files.isDirectory(d.resolve("ours"))) {
          copyTree(d.resolve("ours"), real);
        }
      }
    }
  }

  @ParameterizedTest
  @CsvSource({ "196, 193, 189" })
  void everyDrawnBlockStaysAboveItsFloor(int t0, int t1, int t2) throws IOException {
    Path cases = ownedCases();
    Path blocks = OUT.resolve("blocks-text");
    ObjectSuite.splitBlocks(cases, blocks);
    Path ours = OUT.resolve("ours-blocks-text");
    SequenceSuite.deleteTree(ours);
    ObjectSuite.renderCases(blocks, ours);
    SuiteRunner.Run run = SequenceSuite.compare("blocks-text", blocks, ours, OUT, false);
    System.out.println("TEXT blocks: " + run.scorecard().totals());
    assertTrue(total(run, "t0") >= t0, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= t1, "T1 " + run.scorecard().totals());
    assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), t2), "T2 " + run.scorecard().totals());
  }

  @ParameterizedTest
  @CsvSource({ "59, 52, 50" })
  void featureProbeSnapshotsMatch(int t0, int t1, int t2) throws IOException {
    Path cases = ownedCases();
    Path ours = OUT.resolve("ours-features-text");
    SequenceSuite.deleteTree(ours);
    ObjectSuite.renderCases(cases, ours);
    SuiteRunner.Run run = SequenceSuite.compare("features-text", cases, ours, OUT, false);
    boolean approve = System.getProperty("conformance.approve") != null;
    List<String> problems = SequenceSuite.snapshots(cases, ours, approve);
    System.out.println("TEXT features: " + run.scorecard().totals());
    if (approve) {
      saveSnapshots(cases);
    }
    assertTrue(problems.isEmpty(),
        "ours/ snapshots differ (run ./mvnw verify -Dconformance.approve and review the diff): " + problems);
    // the snapshots may be approved after a change; the score of the probes still may not fall (decision 1317)
    assertTrue(total(run, "t0") >= t0, "T0 " + run.scorecard().totals());
    assertTrue(total(run, "t1") >= t1, "T1 " + run.scorecard().totals());
    assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), t2), "T2 " + run.scorecard().totals());
  }
}
