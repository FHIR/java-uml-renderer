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
import java.util.stream.Stream;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.RenderedImage;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.source.SourceText;

/**
 * Renders the tree suites (mindmap and WBS: feature probes and the corpus files whose official output is a mindmap or
 * a WBS) through the public {@link UmlRenderer}, writes the {@code ours} side where the comparator expects it and
 * runs the comparator over it. Snapshots, comparison and file helpers are shared with {@link SequenceSuite}. Only
 * stored official output is read; the oracle is never run.
 */
public final class TreeSuite {

  private static final List<String> TYPES = List.of("data-diagram-type=\"MINDMAP\"", "data-diagram-type=\"WBS\"");

  private TreeSuite() {
  }

  /** Renders every block of one source file and writes {@code *.svg} and {@code result.json} into oursDir. */
  static int renderSource(Path source, String name, Path includeRoot, Path oursDir, UmlRenderer renderer)
      throws IOException {
    return renderSource(source, name, includeRoot, oursDir, renderer, false);
  }

  /** As above, with the request's built-in font metrics option (the corpus report mode, {@link FontMetricsMode}). */
  static int renderSource(Path source, String name, Path includeRoot, Path oursDir, UmlRenderer renderer,
      boolean builtInFontMetrics) throws IOException {
    Files.createDirectories(oursDir);
    String text = SourceText.decode(Files.readAllBytes(source));
    RenderResult r = renderer.render(RenderRequest.of(text).sourceName(name)
        .includeResolver(SequenceSuite.resolver(includeRoot)).builtInFontMetrics(builtInFontMetrics));
    List<String> notes = new ArrayList<>();
    for (Issue i : r.issues()) {
      if (i.isError()) {
        notes.add(i.toString());
      }
    }
    boolean error = r.hasErrors();
    StringBuilder json = new StringBuilder(
        "{\n  \"status\": \"" + (error ? "error" : "ok") + "\",\n  \"images\": [");
    int n = 0;
    for (RenderedImage img : r.images()) {
      Files.writeString(oursDir.resolve(img.name()), img.svg(), StandardCharsets.UTF_8);
      json.append(n++ == 0 ? "\n" : ",\n").append("    {\"name\": \"").append(img.name()).append("\"}");
    }
    json.append(n == 0 ? "]" : "\n  ]").append(",\n  \"notes\": [");
    for (int i = 0; i < notes.size(); i++) {
      json.append(i == 0 ? "" : ", ").append(org.hl7.fhir.uml.conformance.Json.quote(notes.get(i)));
    }
    json.append("],\n  \"errors\": ").append(SequenceSuite.errorsJson(r.issues().stream().filter(Issue::isError).toList()))
        .append("\n}\n");
    Files.writeString(oursDir.resolve("result.json"), json.toString(), StandardCharsets.UTF_8);
    return n;
  }

  /** Renders the cases below suiteRoot (each holds case.puml and official/) into oursRoot/case/ours. */
  public static void renderCases(Path suiteRoot, Path oursRoot) throws IOException {
    UmlRenderer renderer = SequenceSuite.builder().build();
    List<Path> cases;
    try (Stream<Path> s = Files.walk(suiteRoot)) {
      cases = s.filter(p -> p.getFileName().toString().equals("case.puml")).sorted().toList();
    }
    for (Path c : cases) {
      Path dir = c.getParent();
      Path rel = suiteRoot.relativize(dir);
      renderSource(c, "case.puml", dir, oursRoot.resolve(rel).resolve("ours"), renderer);
    }
  }

  /** Whether the first official image of a corpus entry is a mindmap or WBS diagram. */
  static boolean isTree(Path officialDir) throws IOException {
    List<Path> svgs;
    try (Stream<Path> s = Files.list(officialDir)) {
      svgs = s.filter(x -> x.getFileName().toString().endsWith(".svg")).sorted().toList();
    }
    for (Path p : svgs) {
      byte[] head = new byte[600];
      try (var in = Files.newInputStream(p)) {
        int n = in.read(head);
        String h = new String(head, 0, Math.max(0, n), StandardCharsets.UTF_8);
        return TYPES.stream().anyMatch(h::contains);
      }
    }
    return false;
  }

  /**
   * Renders the corpus files whose official output is a mindmap or WBS diagram. Returns the directory of symlinked
   * official files used as the comparator's official root.
   */
  public static Path renderCorpus(Path corpus, Path work) throws IOException {
    Path official = corpus.resolve("official");
    Path src = corpus.resolve("src");
    Path offTree = work.resolve("official-tree");
    Path ours = work.resolve("ours-corpus-tree");
    SequenceSuite.deleteTree(offTree);
    SequenceSuite.deleteTree(ours);
    Files.createDirectories(offTree); // an empty corpus still compares (and writes) an empty scorecard
    Files.createDirectories(ours);
    UmlRenderer renderer = SequenceSuite.builder().build();
    List<Path> jsons;
    try (Stream<Path> s = Files.walk(official)) {
      jsons = s.filter(p -> p.getFileName().toString().equals("oracle.json")).sorted().toList();
    }
    for (Path j : jsons) {
      Path dir = j.getParent();
      Path rel = official.relativize(dir);
      Path source = src.resolve(rel);
      if (!Files.isRegularFile(source) || !isTree(dir)) {
        continue;
      }
      Path od = offTree.resolve(rel);
      Files.createDirectories(od);
      List<Path> files;
      try (Stream<Path> s = Files.list(dir)) {
        files = s.toList();
      }
      for (Path f : files) {
        SequenceSuite.linkOrCopy(od.resolve(f.getFileName().toString()), f.toAbsolutePath());
      }
      try {
        renderSource(source, rel.toString().replace('\\', '/'), src, ours.resolve(rel), renderer,
            FontMetricsMode.builtIn());
      } catch (IOException | RuntimeException e) {
        Files.createDirectories(ours.resolve(rel));
      }
    }
    return offTree;
  }

  /** Runs the comparator and returns the run. */
  public static SuiteRunner.Run compare(String suite, Path official, Path ours, Path out, boolean raster)
      throws IOException {
    return SequenceSuite.compare(suite, official, ours, out, raster);
  }

  /** Command line: {@code TreeSuite OUTDIR [features-mindmap] [features-wbs] [corpus CORPUSDIR] [--no-raster]}. */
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
        case "features-mindmap", "features-wbs" -> {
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
          print("corpus", SequenceSuite.compare("corpus-tree", off, cout.resolve("ours-corpus-tree"), cout, raster, corpus));
        }
        default -> throw new IllegalArgumentException(w);
      }
    }
  }

  private static void print(String name, SuiteRunner.Run run) {
    System.out.println(name + ": " + run.scorecard().totals());
  }
}
