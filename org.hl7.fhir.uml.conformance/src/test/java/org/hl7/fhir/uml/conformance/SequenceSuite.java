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
import java.util.function.BiFunction;
import java.util.stream.Stream;
import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.conformance.compare.CaseComparator.RasterMode;
import org.hl7.fhir.uml.conformance.compare.DigestManifest;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.conformance.compare.Tolerances;
import org.hl7.fhir.uml.conformance.report.HtmlReport;
import org.hl7.fhir.uml.conformance.svg.SvgFontEvidence;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.sequence.ParseResult;
import org.hl7.fhir.uml.sequence.SequenceRenderer;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.ImageNames;
import org.hl7.fhir.uml.source.SourceBlock;
import org.hl7.fhir.uml.source.SourceText;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Renders the sequence suites (feature probes, publisher cases, the sequence files of the corpus) with
 * {@link SequenceRenderer}, writes the {@code ours} side where the comparator expects it and runs the comparator
 * over it. Only stored official output is read; the oracle is never run.
 */
public final class SequenceSuite {

  private SequenceSuite() {
  }

  /**
   * The instant every suite pins {@code %date()} to (UTC, decision 1346): the oracle output was recorded in 2026, so
   * a snapshot does not change with the day the suite runs.
   */
  public static final java.time.Instant FIXED_NOW = java.time.Instant.parse("2026-12-03T12:00:00Z");

  /** A renderer builder whose clock is {@link #FIXED_NOW}. */
  public static UmlRenderer.Builder builder() {
    return UmlRenderer.builder().clock(java.time.Clock.fixed(FIXED_NOW, java.time.ZoneOffset.UTC));
  }

  /** Renders every block of one source file and writes {@code *.svg} and {@code result.json} into oursDir. */
  static int renderSource(Path source, String name, Path includeRoot, Path oursDir, TextMeasurer measurer)
      throws IOException {
    return renderSource(source, name, includeRoot, oursDir, (pre, limits) ->
        SequenceRenderer.render(pre, limits, measurer));
  }

  static int renderSource(Path source, String name, Path includeRoot, Path oursDir,
      BiFunction<PreprocessResult, Limits, SequenceRenderer.Result> renderBlock) throws IOException {
    Files.createDirectories(oursDir);
    String text = SourceText.decode(Files.readAllBytes(source));
    Limits limits = Limits.defaults();
    BlockSplitter.Result split = BlockSplitter.split(name, text, limits);
    Preprocessor pre = preprocessor(name, includeRoot, limits);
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
        errors.add(firstError(pr.issues()));
        names.advance(blockName, 0);
        continue;
      }
      SequenceRenderer.Result r;
      try {
        r = renderBlock.apply(pr, limits);
      } catch (RuntimeException e) {
        error = true;
        notes.add("exception " + e);
        errors.add(Issue.error(name, 0, "exception " + e));
        names.advance(blockName, 0);
        continue;
      }
      if (r.outcome() == ParseResult.Outcome.ERROR) {
        error = true;
        notes.add(r.issues().isEmpty() ? "error" : r.issues().get(0).toString());
        errors.add(firstError(r.issues()));
        names.advance(blockName, 0);
      } else if (r.outcome() == ParseResult.Outcome.SEQUENCE) {
        for (SequenceRenderer.Page pg : r.pages()) {
          String image = blockName.fileName(pg.index());
          Files.writeString(oursDir.resolve(image), pg.svg(), StandardCharsets.UTF_8);
          images.remove(image);
          images.add(image);
        }
        names.advance(blockName, r.pages().size());
      } else {
        notes.add("not a sequence diagram: " + block.declaredName());
        names.advance(blockName, 0);
      }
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
    json.append("],\n  \"errors\": ").append(errorsJson(errors)).append("\n}\n");
    Files.writeString(oursDir.resolve("result.json"), json.toString(), StandardCharsets.UTF_8);
    return images.size();
  }

  /** The first error of a list of issues, or a generic error without a line when none is an error. */
  static Issue firstError(List<Issue> issues) {
    // a warning is never reported as the error (decision 1368 item 5)
    return issues.stream().filter(Issue::isError).findFirst().orElse(Issue.error("", 0, "error"));
  }

  /** The {@code errors} array of a {@code result.json}: line and message of each error in the order reported. */
  static String errorsJson(java.util.List<Issue> errors) {
    StringBuilder b = new StringBuilder("[");
    for (int i = 0; i < errors.size(); i++) {
      Issue e = errors.get(i);
      b.append(i == 0 ? "\n    " : ",\n    ").append("{\"line\": ").append(e.line()).append(", \"message\": ")
          .append(org.hl7.fhir.uml.conformance.Json.quote(e.message())).append("}");
    }
    return b.append(errors.isEmpty() ? "]" : "\n  ]").toString();
  }

  /** Preprocesses conformance sources with the same resolver and clock as the suite render. */
  public static Preprocessor preprocessor(String name, Path root, Limits limits) {
    return new Preprocessor(name, resolver(root), limits, System.nanoTime(), FIXED_NOW);
  }

  static IncludeResolver resolver(Path root) {
    Path r = root.toAbsolutePath().normalize();
    return (including, target) -> {
      try {
        Path from = r.resolve(including).normalize();
        Path dir = from.getParent() == null ? r : from.getParent();
        Path p = (Path.of(target).isAbsolute() ? Path.of(target) : dir.resolve(target)).normalize();
        if (!Files.isRegularFile(p)) {
          return IncludeResolver.Result.notFound();
        }
        Path real = p.toRealPath();
        if (!real.startsWith(r.toRealPath())) {
          return IncludeResolver.Result.refused("outside the source folders");
        }
        return IncludeResolver.Result.found(r.toRealPath().relativize(real).toString().replace('\\', '/'),
            SourceText.decode(Files.readAllBytes(real)));
      } catch (IOException | RuntimeException e) {
        return IncludeResolver.Result.notFound();
      }
    };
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
      Path rel = suiteRoot.relativize(dir);
      renderSource(c, "case.puml", dir, oursRoot.resolve(rel).resolve("ours"), m);
    }
  }

  /**
   * The {@code ours/} snapshots of plan section 4: the rendered images of every case are committed next to the
   * case, so a rendering change shows up in the diff. With {@code approve} the snapshots are rewritten from
   * {@code oursRoot}; otherwise they are compared and every difference is returned (a missing snapshot counts).
   * Only the images are kept, not {@code result.json}.
   */
  public static List<String> snapshots(Path suiteRoot, Path oursRoot, boolean approve) throws IOException {
    List<SvgFontEvidence.Pair> differences = new ArrayList<>();
    List<String> problems = snapshots(suiteRoot, oursRoot, approve, differences);
    SvgFontEvidence.snapshots(oursRoot, differences, FontMetricsMode.featureMeasurer());
    return problems;
  }

  static List<String> snapshots(Path suiteRoot, Path oursRoot, boolean approve, List<SvgFontEvidence.Pair> differences)
      throws IOException {
    List<String> problems = new ArrayList<>();
    List<Path> cases;
    try (Stream<Path> s = Files.walk(suiteRoot)) {
      cases = s.filter(p -> p.getFileName().toString().equals("case.puml")).sorted().toList();
    }
    for (Path c : cases) {
      Path rel = suiteRoot.relativize(c.getParent());
      Path fresh = oursRoot.resolve(rel).resolve("ours");
      Path kept = c.getParent().resolve("ours");
      java.util.Map<String, String> now = images(fresh);
      if (approve) {
        deleteTree(kept);
        if (!now.isEmpty()) {
          Files.createDirectories(kept);
          for (java.util.Map.Entry<String, String> e : now.entrySet()) {
            Files.writeString(kept.resolve(e.getKey()), e.getValue(), StandardCharsets.UTF_8);
          }
        }
        continue;
      }
      java.util.Map<String, String> then = images(kept);
      if (!now.equals(then)) {
        List<String> names = new ArrayList<>(now.keySet());
        for (String n : then.keySet()) {
          if (!now.containsKey(n)) {
            names.add(n);
          }
        }
        names.removeIf(n -> java.util.Objects.equals(now.get(n), then.get(n)));
        problems.add(rel + ": " + names);
        Path casePath = rel.toString().isEmpty() ? suiteRoot.getFileName() : rel;
        for (String name : names) {
          differences.add(new SvgFontEvidence.Pair(casePath.resolve(name).toString().replace('\\', '/'),
              fresh.resolve(name), kept.resolve(name)));
        }
      }
    }
    return problems;
  }

  private static java.util.Map<String, String> images(Path dir) throws IOException {
    java.util.Map<String, String> out = new java.util.TreeMap<>();
    if (!Files.isDirectory(dir)) {
      return out;
    }
    try (Stream<Path> s = Files.list(dir)) {
      for (Path p : s.filter(x -> x.getFileName().toString().endsWith(".svg")).toList()) {
        out.put(p.getFileName().toString(), Files.readString(p, StandardCharsets.UTF_8));
      }
    }
    return out;
  }

  /** Whether the first official image of a corpus entry is a sequence diagram. */
  static boolean isSequence(Path officialDir) throws IOException {
    List<Path> svgs;
    try (Stream<Path> s = Files.list(officialDir)) {
      svgs = s.filter(x -> x.getFileName().toString().endsWith(".svg")).sorted().toList();
    }
    for (Path p : svgs) {
      byte[] head = new byte[600];
      try (var in = Files.newInputStream(p)) {
        int n = in.read(head);
        return new String(head, 0, Math.max(0, n), StandardCharsets.UTF_8).contains("data-diagram-type=\"SEQUENCE\"");
      }
    }
    return false;
  }

  /**
   * Renders the corpus files whose official output is a sequence diagram. Returns the directory of symlinked
   * official files used as the comparator's official root (only the sequence files).
   */
  public static Path renderCorpus(Path corpus, Path work) throws IOException {
    Path official = corpus.resolve("official");
    Path src = corpus.resolve("src");
    Path offSeq = work.resolve("official-seq");
    Path ours = work.resolve("ours-corpus");
    deleteTree(offSeq);
    deleteTree(ours);
    Files.createDirectories(offSeq); // an empty corpus still compares (and writes) an empty scorecard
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
      if (!Files.isRegularFile(source) || !isSequence(dir)) {
        continue;
      }
      Path od = offSeq.resolve(rel);
      Files.createDirectories(od);
      List<Path> files;
      try (Stream<Path> s = Files.list(dir)) {
        files = s.toList();
      }
      for (Path f : files) {
        linkOrCopy(od.resolve(f.getFileName().toString()), f.toAbsolutePath());
      }
      try {
        renderSource(source, rel.toString().replace('\\', '/'), src, ours.resolve(rel), m);
      } catch (IOException | RuntimeException e) {
        Files.createDirectories(ours.resolve(rel));
      }
    }
    return offSeq;
  }

  /**
   * Whether a corpus run's absolute T2 floors apply: they were set on the committed baseline's host, and T2 depends on
   * the fonts, so on another host only T0 and T1 are held to their floors (decision 1397).
   */
  static boolean corpusT2FloorsApply(SuiteRunner.Run run) throws IOException {
    Path p = Path.of("").toAbsolutePath();
    while (p != null && !Files.isDirectory(p.resolve("testdata").resolve("features"))) {
      p = p.getParent();
    }
    if (p == null) {
      return true;
    }
    boolean same = run.scorecard().sameHostAs(p.resolve("testdata/corpus/baseline/scorecard.json"));
    if (!same) {
      System.out.println(run.scorecard().suite + ": T2 floors not applied, the baseline was recorded on another host"
          + " (decision 1397)");
    }
    return same;
  }

  /** Creates a link, given a file and the path a link to it is to be made at. */
  @FunctionalInterface
  interface Linker {
    void link(Path link, Path target) throws IOException;
  }

  /**
   * Makes {@code link} show {@code target}: a symbolic link where the file system allows one, else a copy. Windows
   * refuses symbolic links to accounts without the privilege (no Developer Mode), so the corpus suites copy there
   * (decision 1397).
   */
  static void linkOrCopy(Path link, Path target) throws IOException {
    linkOrCopy(link, target, (l, t) -> Files.createSymbolicLink(l, t));
  }

  static void linkOrCopy(Path link, Path target, Linker linker) throws IOException {
    try {
      linker.link(link, target);
    } catch (java.nio.file.FileAlreadyExistsException e) {
      throw e;
    } catch (UnsupportedOperationException | java.nio.file.FileSystemException e) {
      Files.copy(target, link);
    }
  }

  static void deleteTree(Path p) throws IOException {
    if (!Files.exists(p)) {
      return;
    }
    List<Path> all;
    try (Stream<Path> s = Files.walk(p)) {
      all = s.sorted(java.util.Comparator.reverseOrder()).toList();
    }
    for (Path x : all) {
      Files.delete(x);
    }
  }

  /** Runs the comparator and returns the run. */
  public static SuiteRunner.Run compare(String suite, Path official, Path ours, Path out, boolean raster)
      throws IOException {
    return compare(suite, official, ours, out, raster, null);
  }

  static SuiteRunner.Run compare(String suite, Path official, Path ours, Path out, boolean raster, Path corpus)
      throws IOException {
    System.setProperty("java.awt.headless", "true");
    var mode = !raster ? RasterMode.SKIP
        : suite.equals("corpus") || suite.startsWith("corpus-")
            ? RasterMode.MEASURE
            : RasterMode.PREVIEW;
    SuiteRunner runner = new SuiteRunner(Tolerances.defaults(), mode, false, 4)
        .builtInFontMetrics(mode == RasterMode.MEASURE && FontMetricsMode.builtIn());
    if (corpus != null) {
      runner.corpusSources(corpus.resolve("src"));
    }
    SuiteRunner.Run run = runner.run(suite, official, ours, out.resolve("diff").resolve(suite), null);
    run.scorecard().write(out.resolve("scorecard-" + suite + ".json"), Tolerances.defaults());
    if (mode == RasterMode.MEASURE) {
      // the per-image output digests a cross-host comparison reads (decision 1397); in the built-in font metrics
      // mode they go with the scorecard to FontMetricsMode.corpusOut, fontMetrics: builtin
      @SuppressWarnings("unchecked")
      java.util.Map<String, Object> host = (java.util.Map<String, Object>) run.scorecard().oracle.get("host");
      DigestManifest.write(out.resolve("digests-" + suite + ".json"), suite, host, ours,
          List.copyOf(run.scorecard().cases.keySet()));
    }
    HtmlReport.write(out.resolve("report-" + suite), suite, run.scorecard(), run.results(), run.warnings());
    SvgFontEvidence.compare(run, mode == RasterMode.MEASURE
        ? FontMetricsMode.corpusMeasurer() : FontMetricsMode.featureMeasurer());
    return run;
  }

  static List<String> regressions(SuiteRunner.Run run, Path baselineFile) throws IOException {
    return SvgFontEvidence.regressions(run, baselineFile, FontMetricsMode.corpusMeasurer());
  }

  /** Command line: {@code SequenceSuite OUTDIR [features] [publisher] [corpus CORPUSDIR] [--no-raster]}. */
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
          Path root = repo.resolve("testdata/features/sequence");
          Path ours = out.resolve("ours-features");
          deleteTree(ours);
          renderCases(root, ours);
          print("features", compare("features-sequence", root, ours, out, raster));
        }
        case "publisher" -> {
          Path root = repo.resolve("testdata/publisher");
          Path ours = out.resolve("ours-publisher");
          deleteTree(ours);
          renderCases(root, ours);
          print("publisher", compare("publisher", root, ours, out, raster));
        }
        case "corpus" -> {
          Path cout = FontMetricsMode.corpusOut(out);
          Path off = renderCorpus(corpus, cout);
          print("corpus", SequenceSuite.compare("corpus", off, cout.resolve("ours-corpus"), cout, raster, corpus));
        }
        default -> {
          if (w.startsWith("src:")) {
            Path f = Path.of(w.substring(4)).toAbsolutePath();
            renderSource(f, f.getFileName().toString(), f.getParent(), out.resolve("ours-src"), new JdkTextMeasurer());
          } else {
            throw new IllegalArgumentException(w);
          }
        }
      }
    }
  }

  private static void print(String name, SuiteRunner.Run run) {
    System.out.println(name + ": " + run.scorecard().totals());
  }
}
