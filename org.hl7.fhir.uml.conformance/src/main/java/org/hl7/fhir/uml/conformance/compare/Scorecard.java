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
import java.util.Map;
import java.util.TreeMap;

/** Per-case tier results of one run, and the ratchet against a committed baseline. */
public final class Scorecard {

  public static final int SCHEMA = 1;
  private static final int T3_SCORE_DECIMALS = 4;
  private static final BigDecimal T3_RATCHET_EPSILON = new BigDecimal("0.005");

  public final String suite;
  public final Map<String, Object> oracle;
  public final Map<String, Map<String, Object>> cases = new TreeMap<>();
  private final double t3Pass;

  public Scorecard(String suite, Map<String, Object> oracle) {
    this(suite, oracle, Tolerances.defaults().t3Pass());
  }

  public Scorecard(String suite, Map<String, Object> oracle, double t3Pass) {
    if (!Double.isFinite(t3Pass)) {
      throw new IllegalArgumentException("T3 pass threshold must be finite");
    }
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
    int decimals = Math.max(T3_SCORE_DECIMALS, BigDecimal.valueOf(t3Pass).scale());
    Map<String, Object> storedCases = new LinkedHashMap<>();
    cases.forEach((key, record) -> storedCases.put(key, quantizeT3(record, decimals)));
    m.put("cases", storedCases);
    return m;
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
        || !(tolerances.get("t3Pass") instanceof Number saved) || !Double.isFinite(saved.doubleValue())) {
      throw new IOException(file + ": tolerances.t3Pass must be a finite number");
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
   * (the run covered the whole suite). Measured T3 passes allow small raster variation.
   */
  public List<String> regressions(Scorecard baseline, boolean complete) {
    return regressions(baseline, complete, t3Pass);
  }

  public List<String> regressions(Scorecard baseline, boolean complete, double threshold) {
    if (threshold != t3Pass) {
      return List.of(suite + ": T3 pass threshold differs from run");
    }
    if (t3Pass != baseline.t3Pass) {
      return List.of(suite + ": T3 pass threshold differs from baseline");
    }
    List<String> out = new ArrayList<>();
    Object baselineHost = baseline.oracle.get("t3Host");
    Object runHost = oracle.get("t3Host");
    boolean comparable = baselineHost == null && runHost == null || comparableT3Hosts(baselineHost, runHost);
    if (!comparable) {
      System.out.println("T3 NON-COMPARABLE — raster host differs or is unknown"
          + "\n  baseline host: " + baselineHost + "\n  run host:      " + runHost);
    }
    for (Map.Entry<String, Map<String, Object>> e : baseline.cases.entrySet()) {
      Map<String, Object> now = cases.get(e.getKey());
      if (now == null) {
        if (complete) {
          out.add(e.getKey() + ": in baseline, missing from this run");
        }
        continue;
      }
      for (int i = 0; i < 4; i++) {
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
          String drop = e.getKey() + ": dropped " + k.toUpperCase();
          reportDrop(out, drop, i != 3 || comparable);
        }
      }
      if (Boolean.TRUE.equals(e.getValue().get("t0"))) {
        checkT3Images(out, e.getKey(), e.getValue(), now, t3Pass, comparable);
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
      double threshold, boolean comparable) {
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
    double anchor = threshold;
    if (baseline.get("t3Score") instanceof Number score && score.doubleValue() >= threshold
        && score.doubleValue() <= 1) {
      anchor = score.doubleValue();
    }
    double floor = BigDecimal.valueOf(anchor).subtract(T3_RATCHET_EPSILON).doubleValue();
    if (record.get("perImage") instanceof List<?> images && !images.isEmpty()) {
      return images.stream().allMatch(image -> measuredAtLeast((Map<?, ?>) image, floor));
    }
    return measuredAtLeast(record, floor);
  }

  private static boolean measuredAtLeast(Map<?, ?> image, double floor) {
    return "scored".equals(image.get("t3Status")) && image.get("t3Score") instanceof Number score
        && score.doubleValue() >= floor && score.doubleValue() <= 1;
  }

  private static boolean comparableT3Hosts(Object baseline, Object run) {
    if (!(baseline instanceof Map<?, ?> oldHost) || !(run instanceof Map<?, ?> newHost)) {
      return false;
    }
    for (String key : List.of("batikVersion", "os", "osVersion", "arch", "javaVersion", "fontListHash")) {
      if (!(oldHost.get(key) instanceof String value) || value.isEmpty() || !value.equals(newHost.get(key))) {
        return false;
      }
    }
    return true;
  }
}
