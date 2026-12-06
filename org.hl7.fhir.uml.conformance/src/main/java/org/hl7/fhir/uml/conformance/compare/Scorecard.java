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
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.Objects;
import java.util.TreeMap;

/** Per-case tier results of one run, and the ratchet against a committed baseline. */
public final class Scorecard {

  public static final int SCHEMA = 1;
  private static final int T3_SCORE_DECIMALS = 4;
  private static final int T3_MAX_DECIMALS = 12;
  private static final BigDecimal T3_BAND = new BigDecimal("0.001");
  private static final java.util.Set<Path> NOTED_BASELINES = java.util.concurrent.ConcurrentHashMap.newKeySet();
  private static final List<Integer> ALL_TIERS = List.of(0, 1, 2, 3);

  public final String suite;
  public final Map<String, Object> oracle;
  public final Map<String, Map<String, Object>> cases = new TreeMap<>();
  private final double t3Pass;

  /** A comparable T2 or T3 drop, with the baseline row and threshold that decided it. */
  public record GeometryDrop(String caseId, int tier, String imageName, int imageIndex,
      Object baselineScore, double passThreshold, double floor) {}

  public Scorecard(String suite, Map<String, Object> oracle) {
    this(suite, oracle, Tolerances.defaults().t3Pass());
  }

  public Scorecard(String suite, Map<String, Object> oracle, double t3Pass) {
    Tolerances.requireT3Pass(t3Pass);
    this.suite = suite;
    this.oracle = oracle;
    this.t3Pass = t3Pass;
  }

  public void add(CaseResult r) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("rendered", r.rendered());
    m.put("family", r.family);
    m.put("diagramType", r.diagramType);
    m.put("images", r.images.size());
    m.put("t0", r.t0());
    if (!r.t0() && r.t0 != null && !r.t0.issues.isEmpty()) {
      m.put("t0Reason", r.t0.issues.get(0));
    }
    m.put("t1", r.t1());
    m.put("t2", r.t2());
    m.put("t3", r.t3());
    if (r.t3Skipped()) {
      m.put("t3Skipped", true);
    }
    if (r.images.size() == 1) {
      m.put("name", r.images.get(0).name);
      putT3Outcome(m, r.images.get(0));
    }
    if (r.images.size() > 1) {
      // per image, so that a report can count each image in its own family (decision 1368 item 1)
      List<Map<String, Object>> per = new ArrayList<>();
      for (CaseResult.Image im : r.images) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("name", im.name);
        p.put("family", im.family.name());
        p.put("diagramType", im.diagramType);
        p.put("t1", r.t0() && im.t1 != null && im.t1.pass);
        p.put("t2", r.t0() && im.t2 != null && im.t2.pass);
        p.put("t3", r.t0() && im.t3 != null && im.t3.pass);
        putT3Outcome(p, im);
        per.add(p);
      }
      m.put("perImage", per);
    }
    double s = r.minT3Score();
    if (!Double.isNaN(s)) {
      m.put("t3Score", BigDecimal.valueOf(s));
    }
    m.put("level", r.level());
    if (suite.startsWith("corpus")) {
      Map<String, Object> review = new LinkedHashMap<>();
      for (CaseResult.Image im : r.images) {
        Map<String, Object> diagnostics = reviewDiagnostics(im);
        if (!diagnostics.isEmpty()) {
          review.put(im.name, diagnostics);
        }
      }
      if (!review.isEmpty()) {
        m.put("review", review);
      }
    }
    cases.put(r.id, m);
  }

  private static Map<String, Object> reviewDiagnostics(CaseResult.Image image) {
    Map<String, Object> out = new LinkedHashMap<>();
    if (image.t2 != null && image.t2.metrics.containsKey("direction")) {
      out.put("direction", image.t2.metrics.get("direction"));
    }
    if (image.t1 != null && !image.t1.pass) {
      out.put("t1Issues", image.t1.issues.stream().limit(6).toList());
      if (image.t2 != null) {
        out.put("t2Issues", image.t2.issues.stream().limit(6).toList());
        for (String key : List.of("layoutUnitOfficial", "layoutUnitOurs", "layoutUnitBasis",
            "canvasWidthDelta", "canvasHeightDelta", "positionViolations")) {
          if (image.t2.metrics.containsKey(key)) {
            out.put(key, image.t2.metrics.get(key));
          }
        }
      }
    }
    return out;
  }

  private static void putT3Outcome(Map<String, Object> out, CaseResult.Image image) {
    if (image.t3 == null) {
      return;
    }
    if (image.t3.metrics.containsKey("initialRasterTimeouts")) {
      out.put("t3InitialTimeouts", image.t3.metrics.get("initialRasterTimeouts"));
    }
    Map<String, Object> errors = new LinkedHashMap<>();
    for (String side : List.of("oracle", "ours")) {
      Object error = image.t3.metrics.get(side + "RasterError");
      if (error != null) {
        errors.put(side, error);
      }
    }
    if (!errors.isEmpty()) {
      out.put("t3Status", "raster-error");
      out.put("t3Errors", errors);
    } else if (Double.isFinite(image.t3Score)) {
      out.put("t3Status", "scored");
      out.put("t3Score", BigDecimal.valueOf(image.t3Score));
    } else if (Boolean.TRUE.equals(image.t3.metrics.get("skipped"))) {
      out.put("t3Status", "skipped");
    } else {
      out.put("t3Status", "unavailable");
      out.put("t3Reason", String.join("; ", image.t3.issues));
    }
  }

  public Map<String, Object> totals() {
    Map<String, Object> t = new LinkedHashMap<>();
    t.put("cases", cases.size());
    int rendered = 0;
    int t3Skipped = 0;
    int[] pass = new int[4];
    for (Map<String, Object> c : cases.values()) {
      if (Boolean.TRUE.equals(c.get("rendered"))) {
        rendered++;
      }
      if (Boolean.TRUE.equals(c.get("t3Skipped"))) {
        t3Skipped++;
      }
      for (int i = 0; i < 4; i++) {
        if (Boolean.TRUE.equals(c.get("t" + i))) {
          pass[i]++;
        }
      }
    }
    t.put("rendered", rendered);
    for (int i = 0; i < 4; i++) {
      t.put("t" + i, pass[i]);
    }
    // of the T3 passes, the cases where no image was rasterised: T3 is "passed (not rasterised)" for them
    t.put("t3Skipped", t3Skipped);
    return t;
  }

  public Map<String, Object> toJson(Tolerances tol) {
    if (tol.t3Pass() != t3Pass) {
      throw new IllegalArgumentException("T3 pass threshold differs from scorecard");
    }
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("schema", SCHEMA);
    m.put("suite", suite);
    m.put("oracle", oracle);
    Map<String, Object> t = new LinkedHashMap<>();
    t.put("canvasRule", tol.canvasRule());
    t.put("positionPx", tol.positionPx());
    t.put("orderPx", tol.orderPx());
    t.put("areaMin", tol.areaMin());
    t.put("areaMax", tol.areaMax());
    t.put("t3Pass", BigDecimal.valueOf(t3Pass));
    m.put("tolerances", t);
    m.put("totals", totals());
    // Round down to keep scores on the original side of both thresholds after serialization.
    int decimals = t3Decimals(t3Pass);
    Map<String, Object> storedCases = new LinkedHashMap<>();
    cases.forEach((key, record) -> storedCases.put(key, quantizeT3(record, decimals)));
    m.put("cases", storedCases);
    return m;
  }

  /**
   * The decimal places a T3 score is stored with under a pass threshold: four, or more if the threshold has more
   * significant decimals. Trailing zeros do not count, so {@code 1.0E-4}, {@code 0.0001} and {@code 0.00010} give the
   * same places (review of decision 1422). At most twelve (decision 1428): beyond that {@code Double.toString} and
   * Python's {@code repr} can disagree on the digits of a threshold, so both tools cap the grid identically
   * ({@code t3_decimals} in {@code merge_scorecards.py}).
   */
  private static int t3Decimals(double threshold) {
    Tolerances.requireT3Pass(threshold);
    return Math.min(T3_MAX_DECIMALS,
        Math.max(T3_SCORE_DECIMALS, BigDecimal.valueOf(threshold).stripTrailingZeros().scale()));
  }

  /**
   * The T3 near-miss band (decision 1428, owner decision 1427 item 13): a fixed 0.001, whatever the pass threshold.
   * A baseline T3 pass is kept by a below-threshold score that reaches its stored score (or the threshold, without
   * one) minus the band. The floor is computed in decimal from {@code Double.toString} of the stored score (shortest
   * for the stored scores, also on JDK 17), so it is exact ({@code 0.9 - 0.001} is {@code 0.899}, not the binary
   * difference). The anchor is first rounded down to the stored-decimal grid, so the floor lies on the grid a run's
   * scores are written with: a live score and its rounded-down stored value fall on the same side of it, and the
   * merge agrees with this ratchet (a baseline score of 0.90015 anchors at 0.9001). {@code t3_band} in
   * {@code merge_scorecards.py}.
   */
  public static BigDecimal t3Band() {
    return T3_BAND;
  }

  private static Map<?, ?> quantizeT3(Map<?, ?> record, int decimals) {
    Map<Object, Object> stored = new LinkedHashMap<>(record);
    if (record.get("t3Score") instanceof Number score) {
      stored.put("t3Score", BigDecimal.valueOf(score.doubleValue()).setScale(decimals, RoundingMode.DOWN));
    }
    if (record.get("perImage") instanceof List<?> images) {
      stored.put("perImage", images.stream().map(image -> quantizeT3((Map<?, ?>) image, decimals)).toList());
    }
    return stored;
  }

  public void write(Path file, Tolerances tol) throws IOException {
    Files.createDirectories(file.toAbsolutePath().getParent());
    Files.writeString(file, org.hl7.fhir.uml.conformance.Json.write(toJson(tol)));
  }

  @SuppressWarnings("unchecked")
  public static Scorecard read(Path file) throws IOException {
    Map<String, Object> m = org.hl7.fhir.uml.conformance.Json.parseObject(Files.readString(file));
    if (!(m.get("tolerances") instanceof Map<?, ?> tolerances)
        || !(tolerances.get("t3Pass") instanceof Number saved) || !Tolerances.validT3Pass(saved.doubleValue())) {
      Object value = m.get("tolerances") instanceof Map<?, ?> given ? given.get("t3Pass") : null;
      throw new IOException(file + ": tolerances.t3Pass must be a finite number in (0, 1]: " + value);
    }
    Scorecard s = new Scorecard(String.valueOf(m.get("suite")), (Map<String, Object>) m.getOrDefault("oracle", Map.of()),
        saved.doubleValue());
    Map<String, Object> cs = (Map<String, Object>) m.getOrDefault("cases", Map.of());
    for (Map.Entry<String, Object> e : cs.entrySet()) {
      s.cases.put(e.getKey(), (Map<String, Object>) e.getValue());
    }
    return s;
  }

  /**
   * Ratchet: every case present in both must not drop a tier it passed in the baseline. A case that is
   * in the baseline but absent from this run counts as a regression only when {@code complete} is true
   * (the run covered the whole suite). A measured T3 pass is kept by a score down to 0.001 below the threshold or its
   * stored score (decision 1428), reported as a retained near-miss by the merge.
   *
   * <p>T0 and T1 do not depend on the host and are always compared. T2 and T3 are compared only when the baseline
   * was recorded on the same host ({@link #sameHost}, decision 1397), T3 also only on a comparable raster host
   * (decision 1391); otherwise their drops are printed as {@code NON-COMPARABLE} and not returned. A T3 pass
   * threshold that differs from the baseline's is a regression on every host.
   */
  public List<String> regressions(Scorecard baseline, boolean complete) {
    return regressions(baseline, complete, t3Pass);
  }

  public List<String> regressions(Scorecard baseline, boolean complete, double threshold) {
    if (threshold != t3Pass) {
      return new ArrayList<>(List.of(suite + ": T3 pass threshold differs from run"));
    }
    return regressions(baseline, complete, threshold, ALL_TIERS, drop -> {});
  }

  private List<String> regressions(Scorecard baseline, boolean complete, double t3Pass, List<Integer> tiers,
      Consumer<GeometryDrop> evidence) {
    if (t3Pass != baseline.t3Pass) {
      return new ArrayList<>(List.of(suite + ": T3 pass threshold differs from baseline"));
    }
    List<String> out = new ArrayList<>();
    boolean sameHost = sameHost(baseline.oracle, oracle);
    Object baselineHost = baseline.oracle.get("t3Host");
    Object runHost = oracle.get("t3Host");
    boolean comparable = sameHost
        && (baselineHost == null && runHost == null || comparableRaster(baseline.oracle, oracle));
    if (!sameHost && tiers.contains(2)) {
      System.out.println("T2 NON-COMPARABLE — host differs (decision 1397)"
          + "\n  baseline host: " + hostLabel(baseline.oracle) + "\n  run host:      " + hostLabel(oracle));
    }
    if (!comparable && tiers.contains(3)) {
      List<Object> vendors = javaVendors(baseline.oracle, oracle);
      System.out.println("T3 NON-COMPARABLE — raster host differs or is unknown"
          + "\n  baseline host: " + baselineHost + "\n  run host:      " + runHost
          + (vendors != null && !Objects.equals(vendors.get(0), vendors.get(1))
              ? "\n  Java vendor:   baseline " + vendors.get(0) + ", run " + vendors.get(1) : ""));
    }
    for (Map.Entry<String, Map<String, Object>> e : baseline.cases.entrySet()) {
      Map<String, Object> now = cases.get(e.getKey());
      if (now == null) {
        if (complete) {
          out.add(e.getKey() + ": in baseline, missing from this run");
        }
        continue;
      }
      for (int i : tiers) {
        String k = "t" + i;
        // The pre-measurement corpus baseline gave every skipped image a placeholder T3 pass.
        if (i == 3 && skippedT3(e.getValue())) {
          continue;
        }
        boolean passes = Boolean.TRUE.equals(now.get(k));
        if (i == 3 && Boolean.TRUE.equals(e.getValue().get(k))) {
          passes = Boolean.TRUE.equals(now.get("t0")) && retainsT3(e.getValue(), now, t3Pass);
        }
        if (Boolean.TRUE.equals(e.getValue().get(k)) && !passes) {
          String drop = e.getKey() + ": dropped " + k.toUpperCase(Locale.ROOT);
          reportDrop(out, drop, i < 2 || i == 2 && sameHost || i == 3 && comparable);
          if (i == 2 && sameHost || i == 3 && comparable) {
            evidence.accept(new GeometryDrop(e.getKey(), i, null, -1, e.getValue().get("t3Score"),
                t3Pass, i == 3 ? t3Floor(e.getValue(), t3Pass) : Double.NaN));
          }
        }
      }
      if (tiers.contains(3) && Boolean.TRUE.equals(e.getValue().get("t0"))) {
        checkT3Images(out, e.getKey(), e.getValue(), now, t3Pass, comparable, evidence);
      }
    }
    return out;
  }

  private static void reportDrop(List<String> out, String drop, boolean comparable) {
    if (comparable) {
      out.add(drop);
    } else {
      System.out.println("NON-COMPARABLE " + drop);
    }
  }

  private static void checkT3Images(List<String> out, String key, Map<?, ?> baseline, Map<?, ?> record,
      double threshold, boolean comparable, Consumer<GeometryDrop> evidence) {
    List<?> before = imageRecords(baseline);
    List<?> after = imageRecords(record);
    // The case check already covers a singleton. Multi-image files also protect each matched pass.
    if (before.size() <= 1 && after.size() <= 1) {
      return;
    }
    Map<Object, Map<?, ?>> byName = new LinkedHashMap<>();
    for (Object entry : after) {
      Map<?, ?> image = (Map<?, ?>) entry;
      if (hasImageName(image)) {
        byName.put(image.get("name"), image);
      }
    }
    boolean matchByName = !byName.isEmpty() && before.stream().anyMatch(entry -> hasImageName((Map<?, ?>) entry));
    for (int i = 0; i < before.size(); i++) {
      Map<?, ?> oldImage = (Map<?, ?>) before.get(i);
      if (!rawT3Pass(oldImage)) {
        continue;
      }
      Object name = oldImage.get("name");
      Map<?, ?> newImage = matchByName ? byName.get(name) : i < after.size() ? (Map<?, ?>) after.get(i) : null;
      if (newImage != null && (!Boolean.TRUE.equals(record.get("t0"))
          || !retainsT3(oldImage, newImage, threshold))) {
        reportDrop(out, key + ": dropped T3 on image " + (matchByName ? name : i + " (matched by position)"),
            comparable);
        if (comparable) {
          evidence.accept(new GeometryDrop(key, 3, matchByName ? (String) name : null, i,
              oldImage.get("t3Score"), threshold, t3Floor(oldImage, threshold)));
        }
      }
    }
  }

  private static List<?> imageRecords(Map<?, ?> record) {
    if (record.get("perImage") instanceof List<?> images && !images.isEmpty()) {
      return images;
    }
    return hasImageName(record) || record.get("images") instanceof Number count && count.doubleValue() == 1
        ? List.of(record) : List.of();
  }

  private static boolean hasImageName(Map<?, ?> image) {
    return image.get("name") instanceof String name && !name.isEmpty();
  }

  private static boolean rawT3Pass(Map<?, ?> record) {
    return Boolean.TRUE.equals(record.get("t3")) && !skippedT3(record);
  }

  private static boolean skippedT3(Map<?, ?> record) {
    return Boolean.TRUE.equals(record.get("t3Skipped")) || "skipped".equals(record.get("t3Status"));
  }

  private static boolean retainsT3(Map<?, ?> baseline, Map<?, ?> record, double threshold) {
    if (rawT3Pass(record)) {
      return true;
    }
    if (skippedT3(record)) {
      return false;
    }
    double floor = t3Floor(baseline, threshold);
    if (record.get("perImage") instanceof List<?> images && !images.isEmpty()) {
      return images.stream().allMatch(image -> measuredAtLeast((Map<?, ?>) image, floor));
    }
    return measuredAtLeast(record, floor);
  }

  private static double t3Floor(Map<?, ?> baseline, double threshold) {
    Tolerances.requireT3Pass(threshold);
    double anchor = threshold;
    if (baseline.get("t3Score") instanceof Number score && score.doubleValue() >= threshold
        && score.doubleValue() <= 1) {
      anchor = score.doubleValue();
    }
    return BigDecimal.valueOf(anchor).setScale(t3Decimals(threshold), RoundingMode.DOWN).subtract(t3Band())
        .doubleValue();
  }

  private static boolean measuredAtLeast(Map<?, ?> image, double floor) {
    return "scored".equals(image.get("t3Status")) && image.get("t3Score") instanceof Number score
        && score.doubleValue() >= floor && score.doubleValue() <= 1;
  }

  /**
   * The ratchet against the committed corpus baseline file and, on another host, the per-host baseline next to it
   * ({@code hosts/<host id>.json}, decision 1397): T0 and T1 against the committed baseline always; T2 and T3 against
   * the committed baseline on its own host, else against the per-host baseline when one is committed, else not at
   * all ({@code NO-BASELINE-FOR-HOST} is printed with the T2 determinants that differ, decision 1410). A T3 pass
   * threshold that differs from the committed baseline's is the only finding, on every host.
   */
  public List<String> regressions(Path baselineFile, boolean complete) throws IOException {
    return regressions(baselineFile, complete, drop -> {});
  }

  public List<String> regressions(Path baselineFile, boolean complete, Consumer<GeometryDrop> evidence)
      throws IOException {
    Scorecard primary = read(baselineFile);
    String note = legacyBaselineNote(primary.oracle);
    if (note != null && jdkMetrics(oracle) && NOTED_BASELINES.add(baselineFile.toAbsolutePath().normalize())) {
      System.out.println(note);  // once per baseline file and JVM, not once per suite (review of decision 1422)
    }
    if (t3Pass != primary.t3Pass) {
      return new ArrayList<>(List.of(suite + ": T3 pass threshold differs from baseline"));
    }
    if (sameHost(primary.oracle, oracle)) {
      return regressions(primary, complete, t3Pass, ALL_TIERS, evidence);
    }
    List<String> out = new ArrayList<>(regressions(primary, complete, t3Pass, List.of(0, 1), evidence));
    Path perHost = hostBaseline(baselineFile);
    if (perHost != null && Files.isRegularFile(perHost)) {
      Scorecard host = read(perHost);
      out.addAll(regressions(host, false, t3Pass, List.of(2, 3), evidence));
    } else {
      System.out.println("NO-BASELINE-FOR-HOST " + hostId(oracle) + ": T2 and T3 are reported, not ratcheted"
          + " (no hosts/" + hostId(oracle) + ".json; decisions 1397, 1410)");
      for (String difference : hostDifferences(primary.oracle, oracle)) {
        System.out.println("  " + difference);
      }
    }
    return out;
  }

  /**
   * The line printed when the committed baseline records no platform information (decision 1421), or null: it was
   * approved before decision 1397 and is matched the legacy way ({@link #sameHost}). The same line as
   * {@code legacy_baseline_note} in {@code tools/corpus/merge_scorecards.py}.
   */
  public static String legacyBaselineNote(Map<String, Object> baselineOracle) {
    if (hostId(baselineOracle) != null) {
      return null;
    }
    return "BASELINE-WITHOUT-PLATFORM: the committed baseline records no host id or platform information; it is"
        + " matched by its T3 raster host, oracle version and oracle fonts (decisions 1397, 1410). A same-host"
        + " --approve records them (decision 1421)";
  }

  /** Where the per-host baseline of this run's host lives, next to the committed baseline; null without a host id. */
  public Path hostBaseline(Path baselineFile) {
    String id = hostId(oracle);
    if (id == null || !id.matches("[a-z0-9]+-[a-z0-9]+-[0-9a-f]{12}")) {
      return null;
    }
    return baselineFile.toAbsolutePath().getParent().resolve("hosts").resolve(id + ".json");
  }

  /** Whether this run is on the host the committed baseline file was recorded on (corpus floors apply there). */
  public boolean sameHostAs(Path baselineFile) throws IOException {
    return !Files.isRegularFile(baselineFile) || sameHost(read(baselineFile).oracle, oracle);
  }

  /** The host id recorded in an {@code oracle} block, or null. */
  @SuppressWarnings("unchecked")
  public static String hostId(Map<String, Object> oracle) {
    return oracle.get("host") instanceof Map<?, ?> h && h.get("id") instanceof String id ? id : null;
  }

  private static String hostLabel(Map<String, Object> oracle) {
    String id = hostId(oracle);
    return id != null ? id : "legacy " + oracle.get("t3Host") + ", oracle " + oracle.get("version") + " fonts "
        + oracle.get("fontListHash");
  }

  /**
   * Whether two scorecards were recorded on the same host for T2 (decisions 1397, 1410). When both carry a host block
   * with an id, the ids decide; the id is computed from the T2 determinants only, so an OS or JDK update that leaves
   * the font metrics alone keeps it. A baseline without one (before its first approval under decision 1397) is
   * compared the legacy way: the same OS name, architecture and JDK font families in the T3 raster host, the same
   * oracle version and font fingerprint, and a run measured with the JDK. The OS, JDK and Batik versions are not
   * compared here; the T3 raster host check (decision 1391) still compares them for T3. Two scorecards with no host
   * information at all (feature suites) are on the same host.
   */
  public static boolean sameHost(Map<String, Object> baseline, Map<String, Object> run) {
    String a = hostId(baseline);
    String b = hostId(run);
    if (a != null && b != null) {
      return a.equals(b);
    }
    if (a != null) {
      return false;
    }
    Object bt = baseline.get("t3Host");
    Object rt = run.get("t3Host");
    if (bt == null && rt == null && baseline.get("host") == null && run.get("host") == null) {
      return true;
    }
    return jdkMetrics(run) && sameLegacyT2Host(bt, rt) && Objects.equals(baseline.get("version"), run.get("version"))
        && Objects.equals(baseline.get("fontListHash"), run.get("fontListHash"));
  }

  /** The raster host fields a baseline without a host id is matched on for T2 (decision 1410). */
  private static final List<String> LEGACY_T2_HOST_FIELDS = List.of("os", "arch", "fontListHash");

  private static boolean sameLegacyT2Host(Object baseline, Object run) {
    if (!(baseline instanceof Map<?, ?> oldHost) || !(run instanceof Map<?, ?> newHost)) {
      return false;
    }
    for (String key : LEGACY_T2_HOST_FIELDS) {
      if (!(oldHost.get(key) instanceof String value) || value.isEmpty() || !value.equals(newHost.get(key))) {
        return false;
      }
    }
    return true;
  }

  private static boolean jdkMetrics(Map<String, Object> oracle) {
    return !(oracle.get("host") instanceof Map<?, ?> h) || h.get("fontMetrics") == null
        || HostIdentity.FONT_METRICS_JDK.equals(h.get("fontMetrics"));
  }

  /**
   * The T2 determinants of an {@code oracle} block ({@link HostIdentity#ID_FIELDS}): from its host block, or for a
   * scorecard without one from its T3 raster host and oracle facts, with null for what such a scorecard does not
   * record ({@code fontMetricsHash}, {@code oracleOs}).
   */
  static Map<String, Object> determinants(Map<String, Object> oracle) {
    Map<String, Object> d = new LinkedHashMap<>();
    if (oracle.get("host") instanceof Map<?, ?> h && h.get("os") != null) {
      for (String key : HostIdentity.ID_FIELDS) {
        d.put(key, h.get(key));
      }
      return d;
    }
    Map<?, ?> t3 = oracle.get("t3Host") instanceof Map<?, ?> m ? m : Map.of();
    d.put("os", t3.get("os"));
    d.put("arch", t3.get("arch"));
    d.put("fontFamiliesHash", t3.get("fontListHash"));
    d.put("fontMetrics", HostIdentity.FONT_METRICS_JDK);
    d.put("fontMetricsHash", null);
    d.put("oracleVersion", oracle.get("version"));
    d.put("oracleOs", null);
    d.put("oracleFontListHash", oracle.get("fontListHash"));
    return d;
  }

  /**
   * What differs between a baseline's host and a run's (decision 1410), one line each: the T2 determinants that
   * differ or that the baseline does not record, then the T3 raster host fields that differ (they do not decide the
   * T2 host). A run on another host with no per-host baseline prints these, so a metrics-neutral update can be told
   * from a real font change.
   */
  public static List<String> hostDifferences(Map<String, Object> baseline, Map<String, Object> run) {
    List<String> out = new ArrayList<>();
    Map<String, Object> a = determinants(baseline);
    Map<String, Object> b = determinants(run);
    for (String key : HostIdentity.ID_FIELDS) {
      Object before = a.get(key);
      Object after = b.get(key);
      if (before == null && after != null) {
        out.add("determinant not recorded by the baseline: " + key + " (run " + after + ")");
      } else if (!Objects.equals(before, after)) {
        out.add("determinant differs: " + key + ": baseline " + before + ", run " + after);
      }
    }
    Map<?, ?> oldRaster = baseline.get("t3Host") instanceof Map<?, ?> m ? m : Map.of();
    Map<?, ?> newRaster = run.get("t3Host") instanceof Map<?, ?> m ? m : Map.of();
    for (String key : T3_HOST_FIELDS) {
      if (!Objects.equals(oldRaster.get(key), newRaster.get(key))) {
        out.add("raster host (T3 only) differs: " + key + ": baseline " + oldRaster.get(key) + ", run "
            + newRaster.get(key));
      }
    }
    List<Object> vendors = javaVendors(baseline, run);
    if (vendors != null && !Objects.equals(vendors.get(0), vendors.get(1))) {
      out.add("raster host (T3 only) differs: javaVendor: baseline " + vendors.get(0) + ", run " + vendors.get(1));
    }
    return out;
  }

  /** The T3 raster host fields (decision 1391): T3 is compared only when all of them are equal. */
  private static final List<String> T3_HOST_FIELDS =
      List.of("batikVersion", "os", "osVersion", "arch", "javaVersion", "fontListHash");

  /**
   * The (baseline, run) Java vendor when both oracle blocks carry a host block (decision 1397), else null: a legacy
   * baseline records no vendor and stays comparable on its raster host (review of decision 1422).
   */
  private static List<Object> javaVendors(Map<String, Object> baseline, Map<String, Object> run) {
    if (baseline.get("host") instanceof Map<?, ?> a && run.get("host") instanceof Map<?, ?> b) {
      return java.util.Arrays.asList(a.get("javaVendor"), b.get("javaVendor"));
    }
    return null;
  }

  /**
   * Whether T3 is comparable (decision 1391; {@code comparable_raster} in the merge): the same raster host fields
   * and, when both sides record it, the same Java vendor. A JDK of another vendor with the same version string can
   * rasterise differently enough to cross the near-miss band (review of decision 1422).
   */
  private static boolean comparableRaster(Map<String, Object> baseline, Map<String, Object> run) {
    List<Object> vendors = javaVendors(baseline, run);
    return comparableT3Hosts(baseline.get("t3Host"), run.get("t3Host")) && (vendors == null
        || vendors.get(0) instanceof String vendor && !vendor.isEmpty() && vendor.equals(vendors.get(1)));
  }

  private static boolean comparableT3Hosts(Object baseline, Object run) {
    if (!(baseline instanceof Map<?, ?> oldHost) || !(run instanceof Map<?, ?> newHost)) {
      return false;
    }
    for (String key : T3_HOST_FIELDS) {
      if (!(oldHost.get(key) instanceof String value) || value.isEmpty() || !value.equals(newHost.get(key))) {
        return false;
      }
    }
    return true;
  }
}
