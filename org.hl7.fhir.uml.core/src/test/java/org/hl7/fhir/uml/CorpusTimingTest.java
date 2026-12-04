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
package org.hl7.fhir.uml;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.source.SourceText;
import org.junit.jupiter.api.Test;

/**
 * WP-7.1: times the public API over the whole corpus and compares it with the oracle's recorded times. Opt-in, because
 * it renders every corpus file twice: {@code UML_CORPUS_DIR=... ./mvnw verify -pl org.hl7.fhir.uml.core
 * -Dtest=CorpusTimingTest -Dtiming.corpus=true}. Also checks every output of the real corpus against the safety
 * invariants of {@link FuzzInvariants}. The report is printed and written to {@code target/fuzz/timing.txt}.
 *
 * <p>
 * "Supported" files are those our renderer drew without an error (the families that are drawn today); the oracle's
 * total is summed over the same files so the comparison is like for like. The oracle's {@code seconds} is the wall
 * time of its whole run of one file, which includes starting its process; ours is the in-process {@code render} call
 * after the JVM has rendered the first pass (the second pass is the warm figure; the first includes JIT warm-up).
 */
class CorpusTimingTest {

  private static final Pattern SECONDS = Pattern.compile("\"seconds\":\\s*([0-9.]+)");

  private record Sample(String rel, double millis, boolean supported, double oracleSeconds, List<String> violations,
      String family) {
  }

  private static final Pattern DIAGRAM_TYPE = Pattern.compile("data-diagram-type=\"([A-Za-z]+)\"");

  /** The diagram type of the first image, with legacy (old syntax) activity diagrams told apart by their start. */
  private static String family(RenderResult r, String text) {
    if (r.images().isEmpty()) {
      return "(none)";
    }
    Matcher m = DIAGRAM_TYPE.matcher(r.images().get(0).svg());
    String t = m.find() ? m.group(1) : "(other)";
    if (t.equals("ACTIVITY") && text.contains("(*)")) {
      return "ACTIVITY-LEGACY";
    }
    return t;
  }

  private static double oracleSeconds(Path source, String rel) throws IOException {
    Path json = source.getParent().getParent().getParent();
    // source is <corpus>/src/<rel>; the oracle file is <corpus>/official/<rel>/oracle.json
    Path corpus = json;
    while (corpus != null && !corpus.getFileName().toString().equals("src")) {
      corpus = corpus.getParent();
    }
    if (corpus == null) {
      return Double.NaN;
    }
    Path oj = corpus.getParent().resolve("official").resolve(rel).resolve("oracle.json");
    if (!Files.isRegularFile(oj)) {
      return Double.NaN;
    }
    Matcher m = SECONDS.matcher(Files.readString(oj));
    return m.find() ? Double.parseDouble(m.group(1)) : Double.NaN;
  }

  private static List<Sample> pass(List<CorpusSupport.Entry> entries, Path src, boolean checkSafety)
      throws IOException {
    UmlRenderer renderer = UmlRenderer.builder().limits(Limits.defaults()).build();
    IncludeResolver resolver = new DirectoryResolver(src);
    List<Sample> out = new ArrayList<>();
    for (CorpusSupport.Entry e : entries) {
      String text = SourceText.decode(Files.readAllBytes(e.source()));
      long t0 = System.nanoTime();
      RenderResult r = renderer.render(RenderRequest.of(text).sourceName(e.relative()).includeResolver(resolver));
      double ms = (System.nanoTime() - t0) / 1e6;
      boolean supported = !r.images().isEmpty() && !r.hasErrors();
      List<String> v = checkSafety ? FuzzInvariants.check(r) : List.of();
      out.add(new Sample(e.relative(), ms, supported, oracleSeconds(e.source(), e.relative()), v, family(r, text)));
    }
    return out;
  }

  private static double percentile(List<Double> sorted, double p) {
    if (sorted.isEmpty()) {
      return 0;
    }
    int i = (int) Math.min(sorted.size() - 1, Math.ceil(p * sorted.size()) - 1);
    return sorted.get(Math.max(i, 0));
  }

  private static String summarize(String label, List<Sample> samples) {
    List<Sample> sup = samples.stream().filter(Sample::supported).toList();
    List<Double> ms = new ArrayList<>(sup.stream().map(Sample::millis).sorted().toList());
    double total = ms.stream().mapToDouble(Double::doubleValue).sum();
    double oracle = sup.stream().filter(s -> !Double.isNaN(s.oracleSeconds())).mapToDouble(Sample::oracleSeconds)
        .sum();
    long withOracle = sup.stream().filter(s -> !Double.isNaN(s.oracleSeconds())).count();
    StringBuilder b = new StringBuilder();
    b.append(String.format("%s: %d files rendered, %d drawn without error%n", label, samples.size(), sup.size()));
    b.append(String.format("  ours (drawn files): total %.1f s, p50 %.1f ms, p95 %.1f ms, max %.1f ms%n", total / 1000,
        percentile(ms, 0.5), percentile(ms, 0.95), ms.isEmpty() ? 0 : ms.get(ms.size() - 1)));
    b.append(String.format("  oracle (same %d files, per-file process wall time): total %.1f s, mean %.0f ms%n",
        withOracle, oracle, withOracle == 0 ? 0 : oracle * 1000 / withOracle));
    if (!samples.isEmpty()) {
      b.append(String.format("  first render in the JVM (class loading, fonts): %.1f ms  %s%n", samples.get(0).millis(),
          samples.get(0).rel()));
    }
    b.append(String.format("  all files incl. errors: total %.1f s%n",
        samples.stream().mapToDouble(Sample::millis).sum() / 1000));
    sup.stream().sorted(Comparator.comparingDouble(Sample::millis).reversed()).limit(10)
        .forEach(s -> b.append(String.format("  slowest: %8.1f ms  %s  [%s]%n", s.millis(), s.rel(), s.family())));
    b.append("  per family (drawn files): count, total ms, max ms, oracle total s over the same files\n");
    sup.stream().map(Sample::family).distinct().sorted().forEach(f -> {
      List<Sample> in = sup.stream().filter(s -> s.family().equals(f)).toList();
      double sum = in.stream().mapToDouble(Sample::millis).sum();
      double max = in.stream().mapToDouble(Sample::millis).max().orElse(0);
      double orc = in.stream().filter(s -> !Double.isNaN(s.oracleSeconds())).mapToDouble(Sample::oracleSeconds).sum();
      b.append(String.format("    %-16s %5d  %9.1f  %8.1f  %9.1f%n", f, in.size(), sum, max, orc));
    });
    return b.toString();
  }

  @Test
  void timeTheWholeCorpus() throws IOException {
    assumeTrue(Boolean.getBoolean("timing.corpus"), "opt-in: -Dtiming.corpus=true");
    var corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "UML_CORPUS_DIR not set or corpus not fetched");
    Path src = corpus.get().resolve("src");
    List<CorpusSupport.Entry> entries = CorpusSupport.entries(corpus.get());
    List<Sample> cold = pass(entries, src, true);
    List<Sample> warm = pass(entries, src, false);
    String report = summarize("first pass (includes JIT warm-up)", cold) + summarize("second pass (warm)", warm);
    long budgetMs = Limits.defaults().layoutBudget().toMillis();
    List<Sample> over = warm.stream().filter(s -> s.millis() > budgetMs / 10).toList();
    StringBuilder b = new StringBuilder(report);
    b.append(String.format("layout budget %d ms; files over a tenth of it (warm): %d%n", budgetMs, over.size()));
    over.forEach(s -> b.append(String.format("  %.1f ms  %s%n", s.millis(), s.rel())));
    List<String> bad = new ArrayList<>();
    for (Sample s : cold) {
      if (!s.violations().isEmpty()) {
        bad.add(s.rel() + ": " + s.violations());
      }
      if (s.millis() > budgetMs) {
        bad.add(s.rel() + ": over the layout budget: " + s.millis() + " ms");
      }
    }
    b.append("safety/time violations: ").append(bad.size()).append('\n');
    bad.forEach(x -> b.append("  ").append(x).append('\n'));
    System.out.println(b);
    Path dir = Path.of("target", "fuzz");
    Files.createDirectories(dir);
    Files.writeString(dir.resolve("timing.txt"), b.toString(), StandardCharsets.UTF_8);
    assertTrue(bad.isEmpty(), bad.toString());
  }
}
