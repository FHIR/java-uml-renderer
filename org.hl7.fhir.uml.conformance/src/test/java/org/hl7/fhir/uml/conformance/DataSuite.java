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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Stream;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.data.DataRenderer;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.ImageNames;
import org.hl7.fhir.uml.source.SourceBlock;
import org.hl7.fhir.uml.source.SourceText;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Renders the JSON and YAML suites (feature probes and the data files of the corpus) with {@link DataRenderer},
 * writes the {@code ours} side where the comparator expects it and runs the comparator over it, reusing the helpers
 * of {@link SequenceSuite}. Only stored official output is read; the oracle is never run.
 */
public final class DataSuite {

  private DataSuite() {
  }

  /** Renders every {@code json} and {@code yaml} block of one source file; writes the SVGs and result.json. */
  static int renderSource(Path source, String name, Path includeRoot, Path oursDir, TextMeasurer measurer)
      throws IOException {
    Files.createDirectories(oursDir);
    String text = SourceText.decode(Files.readAllBytes(source));
    Limits limits = Limits.defaults();
    BlockSplitter.Result split = BlockSplitter.split(name, text, limits);
    Preprocessor pre = new Preprocessor(name, SequenceSuite.resolver(includeRoot), limits, System.nanoTime(),
        SequenceSuite.FIXED_NOW);
    ImageNames.Counter names = new ImageNames.Counter(name);
    LinkedHashSet<String> images = new LinkedHashSet<>();
    List<String> notes = new ArrayList<>();
    List<Issue> errors = new ArrayList<>();
    split.issues().stream().filter(Issue::isError).forEach(errors::add);
    boolean error = !errors.isEmpty();
    for (SourceBlock block : split.blocks()) {
      ImageNames.BlockName blockName = names.next(block);
      PreprocessResult pr = pre.preprocess(block);
      if (pr.hasErrors()) {
        error = true;
        notes.add(pr.issues().get(0).toString());
        errors.add(SequenceSuite.firstError(pr.issues()));
        names.advance(blockName, 0);
        continue;
      }
      if (!block.kind().equals("json") && !block.kind().equals("yaml")) {
        notes.add("not a data diagram: " + block.kind());
        names.advance(blockName, 0);
        continue;
      }
      DataRenderer.Result r = DataRenderer.render(pr, block.kind().equals("yaml"), limits, measurer);
      if (!r.ok()) {
        error = true;
        notes.add(r.issues().isEmpty() ? "error" : r.issues().get(0).toString());
        errors.add(SequenceSuite.firstError(r.issues()));
        names.advance(blockName, 0);
        continue;
      }
      String image = blockName.fileName(0);
      Files.writeString(oursDir.resolve(image), r.svg(), StandardCharsets.UTF_8);
      images.remove(image);
      images.add(image);
      names.advance(blockName, 1);
    }
    StringBuilder json = new StringBuilder("{\n  \"status\": \"" + (error ? "error" : "ok") + "\",\n  \"images\": [");
    int imageIndex = 0;
    for (String image : images) {
      json.append(imageIndex++ == 0 ? "\n" : ",\n").append("    {\"name\": ").append(Json.quote(image)).append("}");
    }
    json.append(images.isEmpty() ? "]" : "\n  ]").append(",\n  \"notes\": [");
    for (int i = 0; i < notes.size(); i++) {
      json.append(i == 0 ? "" : ", ").append(org.hl7.fhir.uml.conformance.Json.quote(notes.get(i)));
    }
    json.append("],\n  \"errors\": ").append(SequenceSuite.errorsJson(errors)).append("\n}\n");
    Files.writeString(oursDir.resolve("result.json"), json.toString(), StandardCharsets.UTF_8);
    return images.size();
  }

  /** Renders the cases below suiteRoot (each holds case.puml and official/) into oursRoot/case/ours. */
  public static void renderCases(Path suiteRoot, Path oursRoot) throws IOException {
    JdkTextMeasurer m = new JdkTextMeasurer();
    List<Path> cases;
    try (Stream<Path> s = Files.walk(suiteRoot)) {
      cases = s.filter(p -> p.getFileName().toString().equals("case.puml")).sorted().toList();
    }
    for (Path c : cases) {
      Path dir = c.getParent();
      renderSource(c, "case.puml", dir, oursRoot.resolve(suiteRoot.relativize(dir)).resolve("ours"), m);
    }
  }

  /** Whether the first official image of a corpus entry is a JSON or YAML diagram. */
  static boolean isData(Path officialDir) throws IOException {
    List<Path> svgs;
    try (Stream<Path> s = Files.list(officialDir)) {
      svgs = s.filter(x -> x.getFileName().toString().endsWith(".svg")).sorted().toList();
    }
    for (Path p : svgs) {
      byte[] head = new byte[600];
      try (var in = Files.newInputStream(p)) {
        int n = in.read(head);
        String h = new String(head, 0, Math.max(0, n), StandardCharsets.UTF_8);
        return h.contains("data-diagram-type=\"JSON\"") || h.contains("data-diagram-type=\"YAML\"");
      }
    }
    return false;
  }

  /**
   * Renders the corpus files whose official output is a JSON or YAML diagram. Returns the directory of symlinked
   * official files used as the comparator's official root (only the data files).
   */
  public static Path renderCorpus(Path corpus, Path work) throws IOException {
    Path official = corpus.resolve("official");
    Path src = corpus.resolve("src");
    Path offData = work.resolve("official-data");
    Path ours = work.resolve("ours-corpus-data");
    SequenceSuite.deleteTree(offData);
    SequenceSuite.deleteTree(ours);
    Files.createDirectories(offData); // an empty corpus still compares (and writes) an empty scorecard
    Files.createDirectories(ours);
    TextMeasurer m = FontMetricsMode.corpusMeasurer();
    List<Path> jsons;
    try (Stream<Path> s = Files.walk(official)) {
      jsons = s.filter(p -> p.getFileName().toString().equals("oracle.json")).sorted().toList();
    }
    for (Path j : jsons) {
      Path dir = j.getParent();
      Path rel = official.relativize(dir);
      Path source = src.resolve(rel);
      if (!Files.isRegularFile(source) || !isData(dir)) {
        continue;
      }
      Path od = offData.resolve(rel);
      Files.createDirectories(od);
      List<Path> files;
      try (Stream<Path> s = Files.list(dir)) {
        files = s.toList();
      }
      for (Path f : files) {
        SequenceSuite.linkOrCopy(od.resolve(f.getFileName().toString()), f.toAbsolutePath());
      }
      try {
        renderSource(source, rel.toString().replace('\\', '/'), src, ours.resolve(rel), m);
      } catch (IOException | RuntimeException e) {
        Files.createDirectories(ours.resolve(rel));
      }
    }
    return offData;
  }

  /** Command line: {@code DataSuite OUTDIR [features] [corpus CORPUSDIR] [--no-raster]}. */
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
          Path root = repo.resolve("testdata/features/json");
          Path ours = out.resolve("ours-features-data");
          SequenceSuite.deleteTree(ours);
          renderCases(root, ours);
          print("features", SequenceSuite.compare("features-data", root, ours, out, raster));
        }
        case "corpus" -> {
          Path cout = FontMetricsMode.corpusOut(out);
          Path off = renderCorpus(corpus, cout);
          print("corpus", SequenceSuite.compare("corpus-data", off, cout.resolve("ours-corpus-data"), cout, raster));
        }
        default -> throw new IllegalArgumentException(w);
      }
    }
  }

  private static void print(String name, SuiteRunner.Run run) {
    System.out.println(name + ": " + run.scorecard().totals());
  }
}
