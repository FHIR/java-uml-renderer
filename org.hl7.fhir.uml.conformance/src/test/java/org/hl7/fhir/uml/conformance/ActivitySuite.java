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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.RenderedImage;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.source.SourceText;

/**
 * Renders the activity (new syntax) suites with the public {@link UmlRenderer}: the feature probes and the corpus
 * files the oracle draws as activity diagrams without graph entities (plus the new-syntax files it rejects), writes
 * the {@code ours} side where the comparator expects it and runs the comparator. Only stored official output is
 * read; the oracle is never run. Shares the snapshot and comparison helpers of {@link SequenceSuite}.
 */
public final class ActivitySuite {

  private ActivitySuite() {
  }

  /** Renders every block of one source file and writes {@code *.svg} and {@code result.json} into oursDir. */
  static int renderSource(Path source, String name, Path includeRoot, Path oursDir) throws IOException {
    return renderSource(source, name, includeRoot, oursDir, false);
  }

  /** As above, with the request's built-in font metrics option (the corpus report mode, {@link FontMetricsMode}). */
  static int renderSource(Path source, String name, Path includeRoot, Path oursDir, boolean builtInFontMetrics)
      throws IOException {
    Files.createDirectories(oursDir);
    String text = SourceText.decode(Files.readAllBytes(source));
    UmlRenderer renderer = SequenceSuite.builder().includeResolver(SequenceSuite.resolver(includeRoot)).build();
    RenderResult rr = renderer.render(RenderRequest.of(text).sourceName(name).builtInFontMetrics(builtInFontMetrics));
    List<String> notes = new ArrayList<>();
    rr.issues().forEach(i -> notes.add(i.toString()));
    StringBuilder json = new StringBuilder(
        "{\n  \"status\": \"" + (rr.hasErrors() ? "error" : "ok") + "\",\n  \"images\": [");
    int k = 0;
    for (RenderedImage img : rr.images()) {
      Files.writeString(oursDir.resolve(img.name()), img.svg(), StandardCharsets.UTF_8);
      json.append(k++ == 0 ? "\n" : ",\n").append("    {\"name\": \"").append(img.name()).append("\"}");
    }
    json.append(k == 0 ? "]" : "\n  ]").append(",\n  \"notes\": [");
    for (int i = 0; i < notes.size(); i++) {
      json.append(i == 0 ? "" : ", ").append(org.hl7.fhir.uml.conformance.Json.quote(notes.get(i)));
    }
    json.append("],\n  \"errors\": ").append(SequenceSuite.errorsJson(rr.issues().stream().filter(Issue::isError).toList()))
        .append("\n}\n");
    Files.writeString(oursDir.resolve("result.json"), json.toString(), StandardCharsets.UTF_8);
    return k;
  }

  /** Renders the cases below suiteRoot (each holds case.puml and official/) into oursRoot/case/ours. */
  public static void renderCases(Path suiteRoot, Path oursRoot) throws IOException {
    List<Path> cases;
    try (Stream<Path> s = Files.walk(suiteRoot)) {
      cases = s.filter(p -> p.getFileName().toString().equals("case.puml")).sorted().toList();
    }
    for (Path c : cases) {
      Path dir = c.getParent();
      Path rel = suiteRoot.relativize(dir);
      renderSource(c, "case.puml", dir, oursRoot.resolve(rel).resolve("ours"));
    }
  }

  private static boolean isActivity(Path officialDir) throws IOException {
    List<Path> svgs;
    try (Stream<Path> s = Files.list(officialDir)) {
      svgs = s.filter(x -> x.getFileName().toString().endsWith(".svg")).sorted().toList();
    }
    for (Path p : svgs) {
      String all = Files.readString(p, StandardCharsets.UTF_8);
      return all.contains("data-diagram-type=\"ACTIVITY\"") && !all.contains("class=\"entity\"");
    }
    return false;
  }

  /** Corpus entries (repo/path) whose manifest diagram type is the given one. */
  private static Set<String> entriesOfType(Path corpus, String type) throws IOException {
    Set<String> out = new HashSet<>();
    Path manifest = corpus.resolve("manifest.csv");
    if (!Files.isRegularFile(manifest)) {
      return out;
    }
    for (String line : Files.readAllLines(manifest, StandardCharsets.UTF_8)) {
      String[] f = line.split(",", 14);
      if (f.length >= 13 && f[12].equals(type)) {
        out.add(f[1] + "/" + f[4]);
      }
    }
    return out;
  }

  /**
   * Renders the corpus files whose official output is an activity diagram (or that are new-syntax activity files the
   * oracle rejects). Returns the directory of symlinked official files used as the comparator's official root.
   */
  public static Path renderCorpus(Path corpus, Path work) throws IOException {
    Path official = corpus.resolve("official");
    Path src = corpus.resolve("src");
    Path offAct = work.resolve("official-activity");
    Path ours = work.resolve("ours-activity-corpus");
    SequenceSuite.deleteTree(offAct);
    SequenceSuite.deleteTree(ours);
    Files.createDirectories(offAct); // an empty corpus still compares (and writes) an empty scorecard
    Files.createDirectories(ours);
    Set<String> newact = entriesOfType(corpus, "newact");
    Set<String> oldact = entriesOfType(corpus, "oldact");
    List<Path> jsons;
    try (Stream<Path> s = Files.walk(official)) {
      jsons = s.filter(p -> p.getFileName().toString().equals("oracle.json")).sorted().toList();
    }
    for (Path j : jsons) {
      Path dir = j.getParent();
      Path rel = official.relativize(dir);
      Path source = src.resolve(rel);
      if (!Files.isRegularFile(source)) {
        continue;
      }
      String key = rel.toString().replace('\\', '/');
      if (oldact.contains(key)) {
        continue; // the legacy syntax belongs to the graph family
      }
      boolean take = isActivity(dir);
      if (!take && newact.contains(key)) {
        String oj = Files.readString(j, StandardCharsets.UTF_8);
        take = oj.contains("\"status\": \"error\"");
      }
      if (!take) {
        continue;
      }
      Path od = offAct.resolve(rel);
      Files.createDirectories(od);
      List<Path> files;
      try (Stream<Path> s = Files.list(dir)) {
        files = s.toList();
      }
      for (Path f : files) {
        SequenceSuite.linkOrCopy(od.resolve(f.getFileName().toString()), f.toAbsolutePath());
      }
      try {
        renderSource(source, key, src, ours.resolve(rel), FontMetricsMode.builtIn());
      } catch (IOException | RuntimeException e) {
        Files.createDirectories(ours.resolve(rel));
      }
    }
    return offAct;
  }

  /** Command line: {@code ActivitySuite OUTDIR [features] [corpus CORPUSDIR] [--no-raster]}. */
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
        case "features" -> {
          Path root = repo.resolve("testdata/features/activity");
          Path ours = out.resolve("ours-features-activity");
          SequenceSuite.deleteTree(ours);
          renderCases(root, ours);
          System.out.println("features: "
              + SequenceSuite.compare("features-activity", root, ours, out, raster).scorecard().totals());
        }
        case "corpus" -> {
          Path cout = FontMetricsMode.corpusOut(out);
          Path off = renderCorpus(corpus, cout);
          System.out.println("corpus: " + SequenceSuite
              .compare("corpus-activity", off, cout.resolve("ours-activity-corpus"), cout, raster, corpus)
              .scorecard().totals());
        }
        default -> {
          if (w.startsWith("src:")) {
            Path f = Path.of(w.substring(4)).toAbsolutePath();
            renderSource(f, f.getFileName().toString(), f.getParent(), out.resolve("ours-src"));
          } else {
            throw new IllegalArgumentException(w);
          }
        }
      }
    }
  }

  /** Used by the test class: runs the comparator over the corpus selection. */
  static SuiteRunner.Run compareCorpus(Path corpus, Path out) throws IOException {
    Path off = renderCorpus(corpus, out);
    return SequenceSuite.compare("corpus-activity", off, out.resolve("ours-activity-corpus"), out, true, corpus);
  }
}
