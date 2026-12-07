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
 * Renders the object suites (the object feature probes, and the corpus files whose manifest type is
 * {@code object}) through the public {@link UmlRenderer}, writes the {@code ours} side where the comparator expects it
 * and runs the comparator over it. Only stored official output is read; the oracle is never run. Snapshot, comparison
 * and file helpers are shared with {@link SequenceSuite} and {@link TreeSuite}.
 */
public final class ObjectSuite {

  private ObjectSuite() {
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

  private static final java.util.regex.Pattern BLOCK =
      java.util.regex.Pattern.compile("(@startuml ([^\\n]*)\\n.*?@enduml\\n)", java.util.regex.Pattern.DOTALL);

  /**
   * Splits every probe case below suiteRoot into one case per block the oracle drew. A probe that holds a block the
   * oracle rejects has the status {@code error}, and the comparator then checks nothing else; one case per drawn block
   * (source, its official SVG, status {@code ok}) makes every drawn block comparable.
   */
  public static void splitBlocks(Path suiteRoot, Path dst) throws IOException {
    SequenceSuite.deleteTree(dst);
    List<Path> cases;
    try (Stream<Path> s = Files.walk(suiteRoot)) {
      cases = s.filter(p -> p.getFileName().toString().equals("case.puml")).sorted().toList();
    }
    for (Path c : cases) {
      Path dir = c.getParent();
      String src = Files.readString(c, StandardCharsets.UTF_8);
      java.util.regex.Matcher m = BLOCK.matcher(src);
      while (m.find()) {
        String name = m.group(2).strip();
        Path svg = dir.resolve("official").resolve(name + ".svg");
        if (!Files.isRegularFile(svg)) {
          continue;
        }
        Path d = dst.resolve(dir.getFileName() + "__" + name);
        Files.createDirectories(d.resolve("official"));
        Files.writeString(d.resolve("case.puml"), m.group(1), StandardCharsets.UTF_8);
        Files.copy(svg, d.resolve("official").resolve(name + ".svg"));
        String meta = Files.readString(dir.resolve("official").resolve("oracle.json"), StandardCharsets.UTF_8);
        meta = meta.replaceAll("\"status\":\\s*\"[a-z-]+\"", "\"status\": \"ok\"");
        meta = meta.replaceAll("(?s)\"images\":\\s*\\[.*?\\n  \\]", "\"images\": [{\"name\": \"" + name + ".svg\"}]");
        Files.writeString(d.resolve("official").resolve("oracle.json"), meta, StandardCharsets.UTF_8);
      }
    }
  }

  /** The corpus entries (repo/path) whose manifest type is {@code object} and that are not duplicates. */
  static Set<String> objectEntries(Path corpus) throws IOException {
    Set<String> out = new TreeSet<>();
    Path manifest = corpus.resolve("manifest.csv");
    if (!Files.isRegularFile(manifest)) {
      return out;
    }
    for (String line : Files.readAllLines(manifest, StandardCharsets.UTF_8)) {
      String[] f = line.split(",", 14);
      if (f.length >= 13 && f[12].equals("object") && f[11].isEmpty()) {
        out.add(f[1] + "/" + f[4]);
      }
    }
    return out;
  }

  /**
   * Renders the corpus object files. Returns the directory of symlinked official files used as the comparator's
   * official root.
   */
  public static Path renderCorpus(Path corpus, Path work) throws IOException {
    Path official = corpus.resolve("official");
    Path src = corpus.resolve("src");
    Path offDir = work.resolve("official-object");
    Path ours = work.resolve("ours-corpus-object");
    SequenceSuite.deleteTree(offDir);
    SequenceSuite.deleteTree(ours);
    Files.createDirectories(offDir); // an empty corpus still compares (and writes) an empty scorecard
    Files.createDirectories(ours);
    UmlRenderer renderer = SequenceSuite.builder().build();
    Set<String> wanted = objectEntries(corpus);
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

  /** Renders the corpus object files and compares them. */
  static SuiteRunner.Run compareCorpus(Path corpus, Path out) throws IOException {
    Path off = renderCorpus(corpus, out);
    return SequenceSuite.compare("corpus-object", off, out.resolve("ours-corpus-object"), out, true, corpus);
  }

  /** Runs the comparator and returns the run. */
  public static SuiteRunner.Run compare(String suite, Path official, Path ours, Path out, boolean raster)
      throws IOException {
    return SequenceSuite.compare(suite, official, ours, out, raster);
  }

  /** Command line: {@code ObjectSuite OUTDIR [features-object] [cases DIR] [corpus CORPUSDIR] [--no-raster]}. */
  public static void main(String[] args) throws IOException {
    Path out = Path.of(args[0]);
    Path repo = Path.of("").toAbsolutePath();
    while (repo != null && !Files.isDirectory(repo.resolve("testdata").resolve("features"))) {
      repo = repo.getParent();
    }
    boolean raster = true;
    List<String> what = new ArrayList<>();
    Path corpus = null;
    Path cases = null;
    for (int i = 1; i < args.length; i++) {
      switch (args[i]) {
        case "--no-raster" -> raster = false;
        case "corpus" -> {
          what.add("corpus");
          corpus = Path.of(args[++i]);
        }
        case "cases" -> {
          what.add("cases");
          cases = Path.of(args[++i]);
        }
        default -> what.add(args[i]);
      }
    }
    for (String w : what) {
      switch (w) {
        case "features-object" -> {
          String fam = w.substring("features-".length());
          Path root = repo.resolve("testdata/features/" + fam);
          Path ours = out.resolve("ours-" + w);
          SequenceSuite.deleteTree(ours);
          renderCases(root, ours);
          print(w, compare(w, root, ours, out, raster));
        }
        case "cases" -> {
          Path ours = out.resolve("ours-cases");
          SequenceSuite.deleteTree(ours);
          renderCases(cases, ours);
          print("cases", compare("cases", cases, ours, out, raster));
        }
        case "corpus" -> {
          Path cout = FontMetricsMode.corpusOut(out);
          Path off = renderCorpus(corpus, cout);
          print("corpus", SequenceSuite.compare("corpus-object", off, cout.resolve("ours-corpus-object"), cout, raster, corpus));
        }
        default -> throw new IllegalArgumentException(w);
      }
    }
  }

  private static void print(String name, SuiteRunner.Run run) {
    System.out.println(name + ": " + run.scorecard().totals());
  }
}
