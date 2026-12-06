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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hl7.fhir.uml.conformance.compare.Scorecard;
import org.hl7.fhir.uml.conformance.compare.Tolerances;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScorecardAndCliTest {

  @TempDir Path tmp;

  @Test
  void jsonRoundTrip() {
    Map<String, Object> m = Json.parseObject("{\"a\": [1, 2.5, true, null, \"x\\n\\u0041\"], \"b\": {}}");
    assertEquals(List.of(1.0, 2.5, true, "x\nA").size() + 1, ((List<?>) m.get("a")).size());
    assertEquals(m, Json.parseObject(Json.write(m)));
  }

  private static Scorecard card(Object... kv) {
    Scorecard s = new Scorecard("t", Map.of());
    for (int i = 0; i < kv.length; i += 2) {
      boolean[] t = (boolean[]) kv[i + 1];
      s.cases.put(
          (String) kv[i],
          new java.util.LinkedHashMap<>(Map.of("t0", t[0], "t1", t[1], "t2", t[2], "t3", t[3])));
    }
    return s;
  }

  @Test
  void ratchetReportsDroppedTiersAndMissingCases() {
    Scorecard base = card("a", new boolean[] {true, true, true, false}, "b", new boolean[] {true, false, false, false});
    Scorecard better = card("a", new boolean[] {true, true, true, true}, "b", new boolean[] {true, true, false, false});
    assertTrue(better.regressions(base, true).isEmpty(), "improvements are not regressions");
    Scorecard worse = card("a", new boolean[] {true, false, false, false});
    List<String> r = worse.regressions(base, true);
    assertEquals(3, r.size(), r.toString());
    assertTrue(r.stream().anyMatch(x -> x.contains("a") && x.contains("T1")));
    assertTrue(r.stream().anyMatch(x -> x.startsWith("b") && x.contains("missing")));
    assertEquals(2, worse.regressions(base, false).size(), "partial runs ignore absent cases");
  }

  @Test
  void measuredT2AndT3AreOnlyRatchetedOnTheBaselineHost() {
    Map<String, Object> host = Map.of("os", "macOS", "osVersion", "1", "arch", "aarch64",
        "javaVersion", "21", "batikVersion", "1.19", "fontListHash", "first");
    Scorecard baseline = new Scorecard("corpus", Map.of("t3Host", host));
    baseline.cases.put("a", Map.of("t0", true, "t1", true, "t2", true, "t3", true));
    var foreignHost = new java.util.LinkedHashMap<>(host);
    foreignHost.put("fontListHash", "second");
    Scorecard run = new Scorecard("corpus", Map.of("t3Host", foreignHost));
    run.cases.put("a", Map.of("t0", true, "t1", true, "t2", false, "t3", false));
    // another font environment is another host: T2 is not compared either (decision 1397)
    assertEquals(List.of(), run.regressions(baseline, false));
    foreignHost.put("fontListHash", "first");
    assertEquals(List.of("a: dropped T2", "a: dropped T3"), run.regressions(baseline, false));
  }

  @Test
  void t3RatchetToleratesNearMissesButStillReportsOtherDrops() {
    Scorecard baseline = card("a", new boolean[] {true, true, true, true});
    Scorecard run = card("a", new boolean[] {true, true, false, false});
    baseline.cases.get("a").put("t3Score", 0.9);
    Map<String, Object> now = run.cases.get("a");
    now.put("t3Status", "scored");
    now.put("t3Score", 0.8999);
    assertEquals(List.of("a: dropped T2"), run.regressions(baseline, false));
    // 0.001 below the stored score, no more (decision 1428)
    now.put("t3Score", 0.899);
    assertEquals(List.of("a: dropped T2"), run.regressions(baseline, false));
    now.put("t3Score", 0.89899);
    assertEquals(List.of("a: dropped T2", "a: dropped T3"), run.regressions(baseline, false));
    now.put("t3Score", 0.895);
    assertEquals(List.of("a: dropped T2", "a: dropped T3"), run.regressions(baseline, false));
    now.put("t3Score", 0.8999);
    now.put("t3Status", "raster-error");
    assertEquals(List.of("a: dropped T2", "a: dropped T3"), run.regressions(baseline, false));
    now.put("t3Status", "scored");
    now.put("t0", false);
    assertTrue(run.regressions(baseline, false).contains("a: dropped T3"));
  }

  @Test
  void t3RatchetRejectsDropsMoreThanTheBandBelowTheStoredPass() throws Exception {
    Scorecard baseline = card("a", new boolean[] {true, true, true, true});
    Scorecard run = card("a", new boolean[] {true, true, true, false});
    Map<String, Object> before = baseline.cases.get("a");
    Map<String, Object> now = run.cases.get("a");
    now.put("t3Status", "scored");
    before.put("t3Score", 0.9);
    now.put("t3Score", 0.8999);
    assertEquals(List.of(), run.regressions(baseline, false));
    now.put("t3Score", 0.8989);
    assertEquals(List.of("a: dropped T3"), run.regressions(baseline, false));
    // decision 1428: a pass stored above the threshold keeps scores down to 0.001 below it (0.898 was kept at 0.005)
    before.put("t3Score", 0.9003);
    now.put("t3Score", 0.8993);
    assertEquals(List.of(), run.regressions(baseline, false));
    now.put("t3Score", 0.8992);
    assertEquals(List.of("a: dropped T3"), run.regressions(baseline, false));
    before.put("t3Score", 0.903);
    now.put("t3Score", 0.898);
    assertEquals(List.of("a: dropped T3"), run.regressions(baseline, false));
    now.put("t3Score", 0.8999);
    assertEquals(List.of("a: dropped T3"), run.regressions(baseline, false));
    Path path = tmp.resolve("explicitly-replaced.json");
    run.write(path, Tolerances.defaults());
    now.put("t3Score", 0.2);
    assertEquals(List.of("a: dropped T3"), run.regressions(baseline, false));
    assertEquals(List.of(), run.regressions(Scorecard.read(path), false));

    before.put("t3Score", 0.99);
    now.put("t3Score", 0.8995);
    assertEquals(List.of("a: dropped T3"), run.regressions(baseline, false));
    now.put("t3", true);
    for (double rawPass : new double[] {0.9889, 0.95, 0.90}) {
      now.put("t3Score", rawPass);
      assertEquals(List.of(), run.regressions(baseline, false));
    }
  }

  @Test
  @SuppressWarnings("unchecked")
  void theNearMissBandIsAFixedThousandthAndAgreesWithTheMerge() throws Exception {
    // decision 1428; the same fixture drives tools/corpus/test_merge_scorecards.py
    Path fixture = Path.of(getClass().getResource("/t3-near-miss-band.json").toURI());
    for (Object entry : (List<Object>) Json.parseObject(Files.readString(fixture)).get("cases")) {
      Map<String, Object> c = (Map<String, Object>) entry;
      double threshold = ((Number) c.get("threshold")).doubleValue();
      Scorecard baseline = new Scorecard("corpus", Map.of(), threshold);
      Map<String, Object> before = new LinkedHashMap<>(Map.of("t0", true, "t1", true, "t2", true, "t3", true));
      if (c.get("stored") instanceof Number stored) {
        before.put("t3Status", "scored");
        before.put("t3Score", stored.doubleValue());
      }
      baseline.cases.put("a", before);
      Scorecard run = new Scorecard("corpus", Map.of(), threshold);
      double score = ((Number) c.get("score")).doubleValue();
      run.cases.put("a", new LinkedHashMap<>(Map.of("t0", true, "t1", true, "t2", true, "t3", score >= threshold,
          "t3Status", "scored", "t3Score", score)));
      assertEquals(Boolean.TRUE.equals(c.get("retained")) ? List.of() : List.of("a: dropped T3"),
          run.regressions(baseline, false), c.toString());
    }
    assertEquals(new java.math.BigDecimal("0.001"), Scorecard.t3Band());
    // a baseline stored with more decimals than a run writes: a live score just above the floor and its written,
    // rounded-down value (the floor itself) are both retained, as in the merge (review of decision 1428)
    assertRoundTripKeepsTheNearMiss(0.90, 0.90015, 0.89915, 0.8991, 0.89909);
    assertRoundTripKeepsTheNearMiss(0.90005, 0.900057, 0.899051, 0.89905, 0.899049);
  }

  private void assertRoundTripKeepsTheNearMiss(double threshold, double storedScore, double liveScore,
      double writtenScore, double droppedScore) throws Exception {
    Scorecard baseline = new Scorecard("corpus", Map.of(), threshold);
    baseline.cases.put("a", new LinkedHashMap<>(Map.of("t0", true, "t1", true, "t2", true, "t3", true,
        "t3Status", "scored", "t3Score", storedScore)));
    Scorecard live = new Scorecard("corpus", Map.of(), threshold);
    live.cases.put("a", new LinkedHashMap<>(Map.of("t0", true, "t1", true, "t2", true, "t3", false,
        "t3Status", "scored", "t3Score", liveScore)));
    assertEquals(List.of(), live.regressions(baseline, false));
    Path properties = tmp.resolve("near-miss-band-" + threshold + ".properties");
    Files.writeString(properties, "t3Pass=" + threshold + "\n");
    Path written = tmp.resolve("near-miss-band-written-" + threshold + ".json");
    live.write(written, Tolerances.load(properties));
    Scorecard stored = Scorecard.read(written);
    assertEquals(writtenScore, stored.cases.get("a").get("t3Score"));
    assertEquals(List.of(), stored.regressions(baseline, false));
    live.cases.get("a").put("t3Score", droppedScore);
    assertEquals(List.of("a: dropped T3"), live.regressions(baseline, false));
  }

  @Test
  void t3RatchetUsesTheMatchedImageScoreEvenInsideAFailingFile() {
    Scorecard baseline = card("a", new boolean[] {true, true, true, false});
    Scorecard run = card("a", new boolean[] {true, true, true, false});
    Map<String, Object> high = Map.of("name", "high.svg", "t3Status", "scored", "t3", true, "t3Score", 0.99);
    Map<String, Object> bad = Map.of("name", "bad.svg", "t3Status", "scored", "t3", false, "t3Score", 0.2);
    baseline.cases.get("a").put("perImage", List.of(high, bad));
    var image = new LinkedHashMap<>(high);
    run.cases.get("a").put("perImage", List.of(bad, image));
    image.put("t3Score", 0.9047);
    assertEquals(List.of(), run.regressions(baseline, false));
    image.put("t3", false);
    image.put("t3Score", 0.8995);
    assertEquals(List.of("a: dropped T3 on image high.svg"), run.regressions(baseline, false));
  }

  @Test
  void t3RatchetReportsPositionalMatchesAcrossUnnamedSingletonAndMultiImageInventories() {
    String positionalDrop = "a: dropped T3 on image 0 (matched by position)";
    var singlePass = card("a", new boolean[] {true, true, true, true});
    singlePass.cases.get("a").putAll(Map.of("images", 1.0, "t3Status", "scored", "t3Score", 0.99));
    var singleFail = card("a", new boolean[] {true, true, true, false});
    singleFail.cases.get("a").putAll(Map.of("images", 1.0, "t3Status", "scored", "t3Score", 0.8995));
    var multi = card("a", new boolean[] {true, true, true, false});
    Map<String, Object> pass = Map.of("name", "first.svg", "t3", true, "t3Score", 0.99, "t3Status", "scored");
    Map<String, Object> fail = Map.of("name", "first.svg", "t3", false, "t3Score", 0.8995, "t3Status", "scored");
    Map<String, Object> other = Map.of("name", "other.svg", "t3", false, "t3Score", 0.2, "t3Status", "scored");
    multi.cases.get("a").put("perImage", List.of(pass, other));
    assertEquals(List.of(positionalDrop), singleFail.regressions(multi, false));
    multi.cases.get("a").put("perImage", List.of(fail, other));
    assertEquals(List.of("a: dropped T3", positionalDrop), multi.regressions(singlePass, false));
  }

  @Test
  void t3RatchetRejectsRawFlagsFromADifferentStoredThreshold() throws Exception {
    var baseline = card("a", new boolean[] {true, true, true, true});
    baseline.cases.get("a").put("t3Score", 0.95);
    Path properties = tmp.resolve("tolerances.properties");
    Files.writeString(properties, "t3Pass=0.85\n");
    Tolerances lower = Tolerances.load(properties);
    var run = new Scorecard("t", Map.of(), lower.t3Pass());
    run.cases.put("a", Map.of("t0", true, "t1", true, "t2", true, "t3", true, "t3Score", 0.85));
    assertEquals(List.of("t: T3 pass threshold differs from baseline"), run.regressions(baseline, true));
    assertEquals(List.of("t: T3 pass threshold differs from run"), run.regressions(baseline, true, 0.90));
    assertThrows(IllegalArgumentException.class, () -> run.toJson(Tolerances.defaults()));

    Path runPath = tmp.resolve("run.json");
    run.write(runPath, lower);
    assertEquals(List.of(), Scorecard.read(runPath).regressions(run, true));
  }

  @Test
  void aT3PassThresholdOutsideZeroToOneIsRefusedAsInTheMerge() throws Exception {
    // decision 1428: a threshold is a similarity, a finite number in (0, 1] (require_t3_pass in the merge)
    for (double good : new double[] {1.0, 0.9, 1E-28, Double.MIN_VALUE}) {
      assertEquals(good, Tolerances.requireT3Pass(good));
      new Scorecard("corpus", Map.of(), good);
    }
    for (double bad : new double[] {0.0, -0.0, -0.5, 1.0000001, 1.5, 1E30, Double.NaN, Double.POSITIVE_INFINITY,
        Double.NEGATIVE_INFINITY}) {
      var refusal = assertThrows(IllegalArgumentException.class, () -> new Scorecard("corpus", Map.of(), bad),
          String.valueOf(bad));
      assertTrue(refusal.getMessage().contains("must be a finite number in (0, 1]"), refusal.getMessage());
      assertThrows(IllegalArgumentException.class, () -> Tolerances.requireT3Pass(bad));
    }
    Path properties = tmp.resolve("invalid-threshold.properties");
    Files.writeString(properties, "t3Pass=1.5\n");
    assertThrows(IllegalArgumentException.class, () -> Tolerances.load(properties));
  }

  @Test
  @SuppressWarnings("unchecked")
  void t3ThresholdBindingAgreesWithThePythonMergeFixtures() throws Exception {
    Path fixture = Path.of(getClass().getResource("/t3-threshold-scorecards.json").toURI());
    var data = Json.parseObject(Files.readString(fixture));
    var thresholds = (Map<String, Object>) data.get("tolerances");
    var card = new LinkedHashMap<>((Map<String, Object>) data.get("scorecard"));
    var cases = (Map<String, Map<String, Object>>) card.get("cases");
    var result = cases.get("a");
    Object runScore = result.get("t3Score");
    Path path = tmp.resolve("scorecard-corpus-class.json");
    card.put("tolerances", thresholds.get("default"));
    result.put("t3Score", data.get("baselineScore"));
    Files.writeString(path, Json.write(card));
    Scorecard baseline = Scorecard.read(path);
    for (var entry : thresholds.entrySet()) {
      card.put("tolerances", entry.getValue());
      result.put("t3Score", entry.getKey().equals("default") ? data.get("baselineScore") : runScore);
      Files.writeString(path, Json.write(card));
      switch (entry.getKey()) {
        case "default" -> assertEquals(List.of(), Scorecard.read(path).regressions(baseline, true));
        case "lower" -> {
          Scorecard run = Scorecard.read(path);
          assertEquals(List.of("corpus-class: T3 pass threshold differs from baseline"),
              run.regressions(baseline, true));
          assertEquals(List.of("corpus-class: T3 pass threshold differs from run"),
              run.regressions(baseline, true, 0.90));
          assertEquals(List.of(), run.regressions(run, true));
        }
        default -> {
          var failure = assertThrows(IOException.class, () -> Scorecard.read(path), entry.getKey());
          assertTrue(failure.getMessage().contains("tolerances.t3Pass"));
        }
      }
    }
  }

  @Test
  void t3QuantizationKeepsBothThresholdsAndRequiresAllImagesToBeMeasured() throws Exception {
    Scorecard baseline = card("a", new boolean[] {true, true, true, true});
    Scorecard run = card("a", new boolean[] {true, true, true, false});
    Map<String, Object> now = run.cases.get("a");
    Map<String, Object> near = Map.of("name", "near.svg", "t3Status", "scored", "t3", false, "t3Score", 0.899999);
    Map<String, Object> error = Map.of("name", "error.svg", "t3Status", "raster-error", "t3", false);
    now.put("t3Score", 0.899999);
    now.put("perImage", List.of(near, error));
    assertEquals(List.of("a: dropped T3"), run.regressions(baseline, false));

    Path path = tmp.resolve("quantized.json");
    now.put("perImage", List.of(near, Map.of("name", "pass.svg", "t3Status", "scored", "t3", true, "t3Score", 0.900049)));
    run.write(path, Tolerances.defaults());
    Scorecard stored = Scorecard.read(path);
    Map<String, Object> entry = stored.cases.get("a");
    assertEquals(0.8999, entry.get("t3Score"));
    List<?> images = (List<?>) entry.get("perImage");
    assertEquals(0.8999, ((Map<?, ?>) images.get(0)).get("t3Score"));
    assertEquals(0.9, ((Map<?, ?>) images.get(1)).get("t3Score"));
    assertEquals(Boolean.FALSE, entry.get("t3"));
    assertTrue(stored.regressions(baseline, false).isEmpty());

    now.put("t3Score", 0.894999);
    now.put("perImage", List.of(Map.of("name", "low.svg", "t3Status", "scored", "t3", false, "t3Score", 0.894999)));
    run.write(path, Tolerances.defaults());
    assertEquals(List.of("a: dropped T3"), Scorecard.read(path).regressions(baseline, false));
  }

  @Test
  void cliWritesScorecardReportAndEnforcesRatchet() throws Exception {
    // Feature-suite layout: <case>/official and <case>/ours; here ours is a copy of the official output.
    Path src = Path.of(getClass().getResource("/fixtures").toURI());
    Path fixtures = tmp.resolve("suite");
    try (var walk = Files.walk(src)) {
      for (Path p : (Iterable<Path>) walk::iterator) {
        Path rel = src.relativize(p);
        if (Files.isDirectory(p) || !rel.toString().contains("official")) {
          continue;
        }
        for (String side : new String[] {"official", "ours"}) {
          if (side.equals("ours") && p.getFileName().toString().equals("oracle.json")) {
            // our renderer writes result.json instead
            Path r = fixtures.resolve(rel.toString().replace("official/oracle.json", "ours/result.json"));
            Files.createDirectories(r.getParent());
            Files.copy(p, r);
            continue;
          }
          Path to = fixtures.resolve(rel.toString().replace("official", side));
          Files.createDirectories(to.getParent());
          Files.copy(p, to);
        }
      }
    }
    Path out = tmp.resolve("out");
    Path baseline = tmp.resolve("baseline.json");
    String[] common = {"--suite", "features", "--official", fixtures.toString(), "--ours", fixtures.toString(), "--out", out.toString(), "--baseline", baseline.toString()};
    assertEquals(0, ConformanceCli.run(concat(common, "--approve")));
    Scorecard sc = Scorecard.read(baseline);
    assertEquals(4, sc.cases.size());
    assertEquals(Boolean.TRUE, sc.cases.get("sequence").get("t3"));
    assertTrue(Files.exists(out.resolve("report/index.html")));
    assertTrue(Files.readString(out.resolve("report/index.html")).contains("sequence"));
    assertEquals(0, ConformanceCli.run(common), "unchanged run keeps the ratchet");
    Path properties = tmp.resolve("lower.properties");
    Files.writeString(properties, "t3Pass=0.85\n");
    assertEquals(1, ConformanceCli.run(concat(common, "--tolerances", properties.toString())));
    String[] custom = concat(common, "--baseline", tmp.resolve("custom-baseline.json").toString(),
        "--tolerances", properties.toString());
    assertEquals(0, ConformanceCli.run(concat(custom, "--approve")));
    assertEquals(0, ConformanceCli.run(custom));

    // A baseline that expects a case we do not have: regression.
    Scorecard bigger = Scorecard.read(baseline);
    bigger.cases.put("ghost", new java.util.LinkedHashMap<>(Map.of("t0", true, "t1", true, "t2", true, "t3", true)));
    bigger.write(baseline, org.hl7.fhir.uml.conformance.compare.Tolerances.defaults());
    assertEquals(1, ConformanceCli.run(common));
  }

  private static String[] concat(String[] a, String... b) {
    String[] r = java.util.Arrays.copyOf(a, a.length + b.length);
    System.arraycopy(b, 0, r, a.length, b.length);
    return r;
  }
}
