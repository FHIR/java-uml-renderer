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
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;

/**
 * Renders the error-parity suite (decision 1328 step A): the {@code testdata/features/errors} cases and the corpus
 * files whose stored oracle status is {@code error} or {@code no-diagram} that no other suite selects (the others
 * select by manifest type or by the oracle's image family, which an error file has none of). Only stored official
 * output is read; the oracle is never run. Scored at T0 like every suite: the status and the image names.
 */
public final class ErrorSuite {

  private static final Pattern STATUS = Pattern.compile("\"status\"\\s*:\\s*\"([a-z-]+)\"");
  private static final Set<String> OTHER_SUITES = Set.of("class", "object", "newact", "state", "oldact");

  private ErrorSuite() {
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
      ClassSuite.renderSource(c, "case.puml", dir, oursRoot.resolve(suiteRoot.relativize(dir)).resolve("ours"),
          renderer);
    }
  }

  /** The stored oracle status of a corpus entry directory, or null. */
  static String oracleStatus(Path officialDir) throws IOException {
    Path j = officialDir.resolve("oracle.json");
    if (!Files.isRegularFile(j)) {
      return null;
    }
    Matcher m = STATUS.matcher(Files.readString(j, StandardCharsets.UTF_8));
    return m.find() ? m.group(1) : null;
  }

  /**
   * The corpus entries (repo/path), not duplicates, whose oracle status is {@code error} or {@code no-diagram} and
   * whose manifest type is not one a class, object, activity or state suite selects (those score their own error
   * files). A file is therefore in exactly one suite.
   */
  static Set<String> errorEntries(Path corpus) throws IOException {
    Set<String> out = new TreeSet<>();
    Path manifest = corpus.resolve("manifest.csv");
    if (!Files.isRegularFile(manifest)) {
      return out;
    }
    for (String line : Files.readAllLines(manifest, StandardCharsets.UTF_8)) {
      String[] f = line.split(",", 14);
      if (f.length < 13 || !f[11].isEmpty() || f[1].equals("repo") || OTHER_SUITES.contains(f[12])) {
        continue;
      }
      String key = f[1] + "/" + f[4];
      String status = oracleStatus(corpus.resolve("official").resolve(key));
      if ("error".equals(status) || "no-diagram".equals(status)) {
        out.add(key);
      }
    }
    return out;
  }

  /** Renders the corpus error files. Returns the directory of symlinked official files used as the official root. */
  public static Path renderCorpus(Path corpus, Path work) throws IOException {
    Path official = corpus.resolve("official");
    Path src = corpus.resolve("src");
    Path offDir = work.resolve("official-errors");
    Path ours = work.resolve("ours-corpus-errors");
    SequenceSuite.deleteTree(offDir);
    SequenceSuite.deleteTree(ours);
    Files.createDirectories(offDir); // an empty corpus still compares (and writes) an empty scorecard
    Files.createDirectories(ours);
    UmlRenderer renderer = SequenceSuite.builder().build();
    for (String key : errorEntries(corpus)) {
      Path dir = official.resolve(key);
      Path source = src.resolve(key);
      if (!Files.isRegularFile(source)) {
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

  /** Renders the corpus error files and compares them. */
  static SuiteRunner.Run compareCorpus(Path corpus, Path out) throws IOException {
    Path off = renderCorpus(corpus, out);
    return SequenceSuite.compare("corpus-errors", off, out.resolve("ours-corpus-errors"), out, true, corpus);
  }

  /** Renders the feature cases and compares them (no raster tier). */
  static SuiteRunner.Run compareCases(Path casesRoot, Path out) throws IOException {
    Path ours = out.resolve("ours-features-errors");
    SequenceSuite.deleteTree(ours);
    renderCases(casesRoot, ours);
    return SequenceSuite.compare("features-errors", casesRoot, ours, out, false);
  }

  /** Command line: {@code ErrorSuite OUTDIR [features] [corpus CORPUSDIR]}. */
  public static void main(String[] args) throws IOException {
    Path out = Path.of(args[0]);
    Path repo = Path.of("").toAbsolutePath();
    while (repo != null && !Files.isDirectory(repo.resolve("testdata").resolve("features"))) {
      repo = repo.getParent();
    }
    for (int i = 1; i < args.length; i++) {
      switch (args[i]) {
        case "features" -> System.out.println("errors features: "
            + compareCases(repo.resolve("testdata/features/errors"), out).scorecard().totals());
        case "corpus" -> System.out.println(
            "errors corpus: " + compareCorpus(Path.of(args[++i]), FontMetricsMode.corpusOut(out)).scorecard().totals());
        default -> throw new IllegalArgumentException(args[i]);
      }
    }
  }
}
