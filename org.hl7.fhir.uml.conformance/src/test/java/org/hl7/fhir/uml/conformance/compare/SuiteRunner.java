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

package org.hl7.fhir.uml.conformance.compare;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import org.hl7.fhir.uml.conformance.Json;
import org.hl7.fhir.uml.conformance.compare.CaseComparator.RasterMode;

/** Finds the cases of a suite, compares each, and gathers the scorecard. */
public final class SuiteRunner {

  /** Outcome of a whole run. */
  public record Run(Scorecard scorecard, List<CaseResult> results, List<String> warnings,
      Path officialRoot, Path oursRoot) {}

  private final Tolerances tol;
  private final RasterMode raster;
  private final boolean allPictures;
  private final int threads;
  private boolean builtInFontMetrics;
  private Path corpusSources;

  public SuiteRunner(Tolerances tol, boolean raster, boolean allPictures, int threads) {
    this(tol, raster ? RasterMode.PREVIEW : RasterMode.SKIP, allPictures, threads);
  }

  public SuiteRunner(Tolerances tol, RasterMode raster, boolean allPictures, int threads) {
    this.tol = tol;
    this.raster = raster;
    this.allPictures = allPictures;
    this.threads = Math.max(1, threads);
  }

  /**
   * Records in a measured run's host block that our output was measured with the built-in font metrics (the corpus
   * report mode of decision 1396; {@code fontMetrics: builtin}, decision 1397). The runner does not render; the
   * caller rendered with the matching measurer.
   */
  public SuiteRunner builtInFontMetrics(boolean builtIn) {
    this.builtInFontMetrics = builtIn;
    return this;
  }

  /** The source root for corpus output whose official files may be copies rather than links. */
  public SuiteRunner corpusSources(Path root) {
    this.corpusSources = root.toAbsolutePath().normalize();
    return this;
  }

  /** A case located on disk. */
  record Located(String id, Path official, Path ours) {}

  /**
   * Finds every directory below {@code officialRoot} that holds an oracle.json. For the corpus layout
   * our directory is the same relative path below {@code oursRoot}; for the feature and publisher
   * layout the official directory is named {@code official} and ours is its sibling {@code ours}
   * (relative to {@code oursRoot}).
   */
  static List<Located> discover(Path officialRoot, Path oursRoot, String only) throws IOException {
    List<Located> out = new ArrayList<>();
    try (Stream<Path> s = Files.walk(officialRoot)) {
      for (Path p : (Iterable<Path>) s.filter(x -> x.getFileName().toString().equals("oracle.json") && !x.getParent().getFileName().toString().equals("ours"))::iterator) {
        Path dir = p.getParent();
        Path rel = officialRoot.relativize(dir);
        Located l;
        if (dir.getFileName().toString().equals("official") && rel.getNameCount() > 0 && dir != officialRoot) {
          Path caseRel = rel.getParent() == null ? Path.of("") : rel.getParent();
          l = new Located(unix(caseRel), dir, oursRoot.resolve(caseRel).resolve("ours"));
        } else {
          l = new Located(unix(rel), dir, oursRoot.resolve(rel));
        }
        if (only == null || l.id().contains(only)) {
          out.add(l);
        }
      }
    }
    out.sort(Comparator.comparing(Located::id));
    return out;
  }

  private static String unix(Path p) {
    return p.toString().replace('\\', '/');
  }

  public Run run(String suite, Path officialRoot, Path oursRoot, Path diffRoot, String only) throws IOException {
    try (RasterWorkers workers = raster == RasterMode.MEASURE ? new RasterWorkers(threads) : null) {
      return run(suite, officialRoot, oursRoot, diffRoot, only, workers);
    }
  }

  Run run(String suite, Path officialRoot, Path oursRoot, Path diffRoot, String only, RasterWorkers workers)
      throws IOException {
    List<Located> cases = new ArrayList<>();
    int duplicates = 0;
    for (Located l : discover(officialRoot, oursRoot, only)) {
      // A duplicate source is rendered once, under the file it duplicates; it is not a case of its own.
      String st = String.valueOf(Json.parseObject(Files.readString(l.official().resolve("oracle.json"))).get("status"));
      if (st.equals("duplicate")) {
        duplicates++;
      } else {
        cases.add(l);
      }
    }
    List<String> warnings = new ArrayList<>();
    Set<String> versions = new TreeSet<>();
    Set<String> fonts = new TreeSet<>();
    Set<String> engines = new TreeSet<>();
    Set<String> oracleOs = new TreeSet<>();
    Set<String> oracleOsDetail = new TreeSet<>();
    Set<String> oracleJava = new TreeSet<>();
    if (duplicates > 0) {
      warnings.add(duplicates + " duplicate sources skipped (scored under the file they duplicate)");
    }
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    List<CompletableFuture<CaseResult>> fs = new ArrayList<>();
    var retries = new ConcurrentLinkedQueue<CaseComparator.RasterRetry>();
    try {
      var measurement = workers == null ? null : new CaseComparator.Measurement(workers, retries::add);
      for (Located l : cases) {
        fs.add(
            CompletableFuture.supplyAsync(
                () -> {
                  CaseComparator cc = new CaseComparator(tol, raster);
                  Path diff = diffRoot == null ? null : diffRoot.resolve(l.id());
                  try {
                    Path source = corpusSources == null ? null : corpusSources.resolve(l.id()).normalize();
                    if (source != null && !source.startsWith(corpusSources)) {
                      throw new IOException("case source is outside the corpus source root");
                    }
                    return cc.compare(l.id(), l.official(), l.ours(), diff, allPictures, measurement, source,
                        corpusSources);
                  } catch (IOException | RuntimeException e) {
                    CaseResult r = new CaseResult(l.id());
                    r.t0 = new TierResult("T0").fail("comparator error: " + e);
                    return r;
                  }
                }, pool));
      }
      try {
        CompletableFuture.allOf(fs.toArray(CompletableFuture<?>[]::new)).join();
      } catch (CompletionException e) {
        throw new IOException("case comparison failed", e.getCause());
      }
      List<CaseResult> results = fs.stream().map(CompletableFuture::join).toList();
      for (CaseComparator.RasterRetry retry : retries) {
        retry.run();
      }
      for (int i = 0; i < cases.size(); i++) {
        Path oj = cases.get(i).official().resolve("oracle.json");
        Map<String, Object> m = Json.parseObject(Files.readString(oj));
        if (raster == RasterMode.MEASURE && "ok".equals(m.get("status"))) {
          checkCoverage(results.get(i), m.get("images"));
        }
        if (m.get("version") != null) {
          versions.add(String.valueOf(m.get("version")));
        }
        if (m.get("font_list_hash") != null) {
          fonts.add(String.valueOf(m.get("font_list_hash")));
        }
        if (m.get("layout_engine") != null) {
          engines.add(String.valueOf(m.get("layout_engine")));
        }
        if (m.get("os") != null) {
          String os = String.valueOf(m.get("os"));
          oracleOsDetail.add(os);
          oracleOs.add(os.split(" ", 2)[0]);
        }
        if (m.get("java") != null) {
          oracleJava.add(String.valueOf(m.get("java")));
        }
      }
      Map<String, Object> oracle = new LinkedHashMap<>();
      oracle.put("version", String.join(",", versions));
      oracle.put("fontListHash", String.join(",", fonts));
      oracle.put("layoutEngine", String.join(",", engines));
      if (versions.size() > 1) {
        warnings.add("official output was made by several oracle versions: " + versions);
      }
      if (fonts.size() > 1) {
        warnings.add("official output was made with several font sets");
      }
      if (raster == RasterMode.MEASURE) {
        Map<String, Object> host = new LinkedHashMap<>();
        host.put("batikVersion", Raster.version());
        host.put("os", System.getProperty("os.name"));
        host.put("osVersion", System.getProperty("os.version"));
        host.put("arch", System.getProperty("os.arch"));
        host.put("javaVersion", System.getProperty("java.runtime.version"));
        host.put("fontListHash", HostIdentity.fontFamiliesHash());
        host.put("secondsPerImage", Raster.SECONDS_PER_IMAGE);
        oracle.put("t3Host", host);
        // the identity T2 and T3 are ratcheted under (decision 1397)
        oracle.put("host", HostIdentity.describe(String.join(",", versions), String.join(",", oracleOs),
            String.join(",", oracleOsDetail), String.join(",", oracleJava), String.join(",", fonts),
            builtInFontMetrics));
      }
      Scorecard sc = new Scorecard(suite, oracle, tol.t3Pass());
      for (CaseResult r : results) {
        sc.add(r);
      }
      return new Run(sc, results, warnings, officialRoot, oursRoot);
    } finally {
      pool.shutdown();
    }
  }

  private static void checkCoverage(CaseResult result, Object oracleImages) throws IOException {
    Set<String> names = new TreeSet<>();
    if (oracleImages instanceof List<?> images) {
      for (Object image : images) {
        if (image instanceof Map<?, ?> record && record.get("name") instanceof String name) {
          names.add(name);
        }
      }
    }
    if (names.isEmpty() || !names.equals(new TreeSet<>(result.images.stream().map(i -> i.name).toList()))) {
      throw new IOException(result.id + ": missing measured T3 image coverage for " + names);
    }
    for (CaseResult.Image image : result.images) {
      if (image.t3 == null || image.t3.metrics.containsKey("skipped")
          || image.t3.pass && !Double.isFinite(image.t3Score)) {
        throw new IOException(result.id + "#" + image.name + ": missing measured T3 outcome");
      }
    }
  }
}
