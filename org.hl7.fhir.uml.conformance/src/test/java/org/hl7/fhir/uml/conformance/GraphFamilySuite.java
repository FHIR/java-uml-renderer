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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;

/**
 * Renders one graph family (the state or the legacy activity feature probes, and the corpus files whose manifest type
 * is {@code state} or {@code oldact}) through the public {@link UmlRenderer}, writes the {@code ours} side where the
 * comparator expects it and runs the comparator over it. Only stored official output is read; the oracle is never
 * run. The helpers are those of {@link ClassSuite}.
 */
public final class GraphFamilySuite {

  private final String name;
  private final String manifestType;
  private final String probeDir;
  private final String oracleFamily;

  /**
   * A family.
   *
   * @param name         the suite name ({@code state}, {@code oldactivity})
   * @param manifestType the type column of the corpus manifest ({@code state}, {@code oldact})
   * @param probeDir     the folder below {@code testdata/features}
   * @param oracleFamily the {@code data-diagram-type} of the official image that also selects a corpus file whatever
   *                     its manifest type (null: manifest type only)
   */
  public GraphFamilySuite(String name, String manifestType, String probeDir, String oracleFamily) {
    this.name = name;
    this.manifestType = manifestType;
    this.probeDir = probeDir;
    this.oracleFamily = oracleFamily;
  }

  /** The state family. */
  public static GraphFamilySuite state() {
    return new GraphFamilySuite("state", "state", "state", "STATE");
  }

  /** The legacy activity family. */
  public static GraphFamilySuite oldActivity() {
    return new GraphFamilySuite("oldactivity", "oldact", "activity-legacy", null);
  }

  /** The probe folder of the family below the repository root. */
  public Path probeRoot(Path repo) {
    return repo.resolve("testdata/features/" + probeDir);
  }

  /**
   * The corpus entries (repo/path) of the family that are not duplicates: those of its manifest type and, when the
   * family names an oracle family, those the oracle drew as that family (a state diagram surveyed as {@code seq}).
   */
  Set<String> entries(Path corpus) throws IOException {
    Set<String> out = new TreeSet<>();
    Path manifest = corpus.resolve("manifest.csv");
    if (!Files.isRegularFile(manifest)) {
      return out;
    }
    for (String line : Files.readAllLines(manifest, StandardCharsets.UTF_8)) {
      String[] f = line.split(",", 14);
      if (f.length < 13 || !f[11].isEmpty()) {
        continue;
      }
      String key = f[1] + "/" + f[4];
      if (f[12].equals(manifestType)
          || (oracleFamily != null
              && oracleFamily.equals(ClassSuite.officialFamily(corpus.resolve("official").resolve(key))))) {
        out.add(key);
      }
    }
    return out;
  }

  /** Renders the probe cases below {@code suiteRoot} into {@code oursRoot/case/ours}. */
  public void renderCases(Path suiteRoot, Path oursRoot) throws IOException {
    TreeSuite.renderCases(suiteRoot, oursRoot);
  }

  /** Renders the corpus files of the family; returns the directory of symlinked official files. */
  public Path renderCorpus(Path corpus, Path work) throws IOException {
    Path official = corpus.resolve("official");
    Path src = corpus.resolve("src");
    Path offDir = work.resolve("official-" + name);
    Path ours = work.resolve("ours-corpus-" + name);
    SequenceSuite.deleteTree(offDir);
    SequenceSuite.deleteTree(ours);
    Files.createDirectories(offDir); // an empty corpus still compares (and writes) an empty scorecard
    Files.createDirectories(ours);
    UmlRenderer renderer = SequenceSuite.builder().build();
    for (String key : entries(corpus)) {
      Path dir = official.resolve(key);
      Path source = src.resolve(key);
      if (!Files.isRegularFile(dir.resolve("oracle.json")) || !Files.isRegularFile(source)) {
        continue;
      }
      Path od = offDir.resolve(key);
      Files.createDirectories(od);
      List<Path> files;
      try (Stream<Path> s = Files.list(dir)) {
        files = s.toList();
      }
      for (Path f : files) {
        SequenceSuite.linkOrCopy(od.resolve(f.getFileName().toString()), f.toAbsolutePath());
      }
      try {
        ClassSuite.renderSource(source, key, src, ours.resolve(key), renderer, FontMetricsMode.builtIn());
      } catch (IOException | RuntimeException e) {
        Files.createDirectories(ours.resolve(key));
      }
    }
    return offDir;
  }

  /** Renders the corpus files and compares them. */
  public SuiteRunner.Run compareCorpus(Path corpus, Path out) throws IOException {
    Path off = renderCorpus(corpus, out);
    return SequenceSuite.compare("corpus-" + name, off, out.resolve("ours-corpus-" + name), out, true, corpus);
  }

  /** Command line: {@code GraphFamilySuite state|oldactivity OUTDIR [probes] [corpus CORPUSDIR]}. */
  public static void main(String[] args) throws IOException {
    GraphFamilySuite fam = args[0].equals("state") ? state() : oldActivity();
    Path out = Path.of(args[1]);
    Path repo = Path.of("").toAbsolutePath();
    while (repo != null && !Files.isDirectory(repo.resolve("testdata").resolve("features"))) {
      repo = repo.getParent();
    }
    List<String> what = new ArrayList<>();
    Path corpus = null;
    for (int i = 2; i < args.length; i++) {
      if (args[i].equals("corpus")) {
        what.add("corpus");
        corpus = Path.of(args[++i]);
      } else {
        what.add(args[i]);
      }
    }
    for (String w : what) {
      if (w.equals("probes")) {
        Path root = fam.probeRoot(repo);
        Path ours = out.resolve("ours-features-" + fam.name);
        SequenceSuite.deleteTree(ours);
        fam.renderCases(root, ours);
        System.out.println("probes: " + SequenceSuite.compare("features-" + fam.name, root, ours, out, false)
            .scorecard().totals());
      } else {
        System.out.println("corpus: " + fam.compareCorpus(corpus, FontMetricsMode.corpusOut(out)).scorecard().totals());
      }
    }
  }
}
