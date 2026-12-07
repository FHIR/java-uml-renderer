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
 * Renders the class suites (the class and layout feature probes, and the corpus files the oracle drew as class
 * diagrams, see {@link #classEntries}) through the public {@link UmlRenderer}, writes the {@code ours} side where the
 * comparator expects it and runs the comparator over it. Only stored official output is read; the oracle is never run. Snapshot, comparison
 * and file helpers are shared with {@link SequenceSuite} and {@link TreeSuite}.
 */
public final class ClassSuite {

  private ClassSuite() {
  }

  /** Renders the cases below suiteRoot (each holds case.puml and official/) into oursRoot/case/ours. */
  public static void renderCases(Path suiteRoot, Path oursRoot) throws IOException {
    TreeSuite.renderCases(suiteRoot, oursRoot);
  }

  /**
   * Renders one source as {@link TreeSuite#renderSource} does; a source with no diagram block at all (no
   * {@code @startuml}) is recorded as {@code no-diagram}, the oracle's status for it.
   */
  static void renderSource(Path source, String name, Path includeRoot, Path oursDir, UmlRenderer renderer)
      throws IOException {
    renderSource(source, name, includeRoot, oursDir, renderer, false);
  }

  /** As above, with the request's built-in font metrics option (the corpus report mode, {@link FontMetricsMode}). */
  static void renderSource(Path source, String name, Path includeRoot, Path oursDir, UmlRenderer renderer,
      boolean builtInFontMetrics) throws IOException {
    int n = TreeSuite.renderSource(source, name, includeRoot, oursDir, renderer, builtInFontMetrics);
    Path rj = oursDir.resolve("result.json");
    String json = Files.readString(rj, StandardCharsets.UTF_8);
    if (n == 0 && json.contains("\"status\": \"ok\"")) {
      Files.writeString(rj, json.replace("\"status\": \"ok\"", "\"status\": \"no-diagram\""),
          StandardCharsets.UTF_8);
    }
  }

  /**
   * The corpus entries (repo/path), not duplicates, that this suite scores: those whose manifest type is {@code class}
   * and those the oracle drew as a class diagram (its {@code data-diagram-type} is {@code CLASS}) whatever the survey
   * type says (component, seq and usecase files), except manifest {@code object} files, which {@link ObjectSuite}
   * scores. A file is therefore in exactly one suite.
   */
  static Set<String> classEntries(Path corpus) throws IOException {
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
      if (f[12].equals("class")
          || (!f[12].equals("object") && "CLASS".equals(officialFamily(corpus.resolve("official").resolve(key))))) {
        out.add(key);
      }
    }
    return out;
  }

  /**
   * The {@code data-diagram-type} of the first official image of a corpus entry, or null when there is no image (the
   * oracle failed or drew nothing) or the attribute is absent.
   */
  static String officialFamily(Path officialDir) throws IOException {
    if (!Files.isDirectory(officialDir)) {
      return null;
    }
    List<Path> svgs;
    try (Stream<Path> s = Files.list(officialDir)) {
      svgs = s.filter(x -> x.getFileName().toString().endsWith(".svg")).sorted().toList();
    }
    for (Path p : svgs) {
      byte[] head = new byte[600];
      try (var in = Files.newInputStream(p)) {
        int n = in.read(head);
        String h = new String(head, 0, Math.max(0, n), StandardCharsets.UTF_8);
        int i = h.indexOf("data-diagram-type=\"");
        int j = i < 0 ? -1 : h.indexOf('"', i + 19);
        return j < 0 ? null : h.substring(i + 19, j);
      }
    }
    return null;
  }

  /**
   * Renders the corpus class files. Returns the directory of symlinked official files used as the comparator's
   * official root.
   */
  public static Path renderCorpus(Path corpus, Path work) throws IOException {
    Path official = corpus.resolve("official");
    Path src = corpus.resolve("src");
    Path offDir = work.resolve("official-class");
    Path ours = work.resolve("ours-corpus-class");
    SequenceSuite.deleteTree(offDir);
    SequenceSuite.deleteTree(ours);
    Files.createDirectories(offDir); // an empty corpus still compares (and writes) an empty scorecard
    Files.createDirectories(ours);
    UmlRenderer renderer = SequenceSuite.builder().build();
    Set<String> wanted = classEntries(corpus);
    for (String key : wanted) {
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
        renderSource(source, key, src, ours.resolve(key), renderer, FontMetricsMode.builtIn());
      } catch (IOException | RuntimeException e) {
        Files.createDirectories(ours.resolve(key));
      }
    }
    return offDir;
  }

  /** Renders the corpus class files and compares them. */
  static SuiteRunner.Run compareCorpus(Path corpus, Path out) throws IOException {
    Path off = renderCorpus(corpus, out);
    return SequenceSuite.compare("corpus-class", off, out.resolve("ours-corpus-class"), out, true, corpus);
  }

  /** Runs the comparator and returns the run. */
  public static SuiteRunner.Run compare(String suite, Path official, Path ours, Path out, boolean raster)
      throws IOException {
    return SequenceSuite.compare(suite, official, ours, out, raster);
  }

  /** Command line: {@code ClassSuite OUTDIR [features-class] [features-layout] [corpus CORPUSDIR] [--no-raster]}. */
  public static void main(String[] args) throws IOException {
    Path out = Path.of(args[0]);
    Path repo = Path.of("").toAbsolutePath();
    while (repo != null && !Files.isDirectory(repo.resolve("testdata").resolve("features"))) {
      repo = repo.getParent();
    }
    boolean raster = true;
    List<String> what = new ArrayList<>();
    Path corpus = null;
    for (int i = 1; i < args.length; i++) {
      switch (args[i]) {
        case "--no-raster" -> raster = false;
        case "corpus" -> {
          what.add("corpus");
          corpus = Path.of(args[++i]);
        }
        default -> what.add(args[i]);
      }
    }
    for (String w : what) {
      switch (w) {
        case "features-class", "features-layout" -> {
          String fam = w.substring("features-".length());
          Path root = repo.resolve("testdata/features/" + fam);
          Path ours = out.resolve("ours-" + w);
          SequenceSuite.deleteTree(ours);
          renderCases(root, ours);
          print(w, compare(w, root, ours, out, raster));
        }
        case "corpus" -> {
          Path cout = FontMetricsMode.corpusOut(out);
          Path off = renderCorpus(corpus, cout);
          print("corpus", SequenceSuite.compare("corpus-class", off, cout.resolve("ours-corpus-class"), cout, raster, corpus));
        }
        default -> throw new IllegalArgumentException(w);
      }
    }
  }

  private static void print(String name, SuiteRunner.Run run) {
    System.out.println(name + ": " + run.scorecard().totals());
  }
}
