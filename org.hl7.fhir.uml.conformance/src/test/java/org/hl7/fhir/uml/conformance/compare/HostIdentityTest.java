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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hl7.fhir.uml.conformance.Json;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Decision 1397: the host identity, the host-aware T2/T3 ratchet with per-host baselines, the digest manifest. */
class HostIdentityTest {

  @TempDir Path tmp;

  @BeforeAll
  static void headless() {
    System.setProperty("java.awt.headless", "true");
  }

  private static Map<String, Object> fields() {
    Map<String, Object> h = new LinkedHashMap<>();
    h.put("os", "Linux");
    h.put("osVersion", "6.8");
    h.put("arch", "amd64");
    h.put("javaVendor", "Eclipse Adoptium");
    h.put("javaVersion", "17.0.12+7");
    h.put("fontFamiliesHash", "families");
    h.put("fontMetrics", "jdk");
    h.put("fontMetricsHash", "metrics");
    h.put("oracleVersion", "1.2026.10");
    h.put("oracleOs", "Linux");
    h.put("oracleOsDetail", "Linux 6.8 (x86_64)");
    h.put("oracleJava", "17.0.12");
    h.put("oracleFontListHash", "oracle-fonts");
    return h;
  }

  @Test
  void theIdIsReadableAndCoversOnlyTheIdentityFields() {
    Map<String, Object> h = fields();
    String id = HostIdentity.id(h);
    assertTrue(id.matches("linux-amd64-[0-9a-f]{12}"), id);
    assertEquals(id, HostIdentity.id(new LinkedHashMap<>(h)), "deterministic");
    // decision 1410: the OS, JDK and vendor versions are recorded but do not decide the T2 host
    for (String unrelated : List.of("osVersion", "javaVendor", "javaVersion", "oracleOsDetail", "oracleJava")) {
      Map<String, Object> other = new LinkedHashMap<>(h);
      other.put(unrelated, "changed");
      assertEquals(id, HostIdentity.id(other), unrelated);
    }
    for (String field : HostIdentity.ID_FIELDS) {
      Map<String, Object> other = new LinkedHashMap<>(h);
      other.put(field, "changed");
      assertNotEquals(id, HostIdentity.id(other), field);
    }
    assertEquals("macosx", HostIdentity.slug("Mac OS X"));
    assertEquals("windows11", HostIdentity.slug("Windows 11"));
    assertEquals("unknown", HostIdentity.slug("—"));
  }

  @Test
  void thisJvmDescribesItselfTheSameWayTwice() {
    Map<String, Object> a = HostIdentity.describe("v", "Darwin", "Darwin 1 (arm64)", "21", "f");
    Map<String, Object> b = HostIdentity.describe("v", "Darwin", "Darwin 1 (arm64)", "21", "f");
    assertEquals(a, b);
    assertEquals("jdk", a.get("fontMetrics"));
    assertEquals(HostIdentity.id(a), a.get("id"));
    assertEquals(64, ((String) a.get("fontMetricsHash")).length());
    assertEquals(HostIdentity.fontMetricsHash(new JdkTextMeasurer()), a.get("fontMetricsHash"));
  }

  @Test
  void theHostBlockCarriesTheFullPlatformAndNothingUserSpecific() {
    // decisions 1414 item 6 and 1421: OS name and version, architecture, Java vendor and version, oracle, host id.
    // Provenance, not text matching (review of 1422): each value is a named system property, a hash, or one of the
    // sentinels passed in, so no value can come from the user name, home directory or machine name.
    Map<String, Object> h = HostIdentity.describe("sentinel-oracle-version", "sentinel-oracle-os",
        "sentinel-oracle-os-detail", "sentinel-oracle-java", "sentinel-oracle-fonts");
    List<String> written = new ArrayList<>(List.of("id"));
    written.addAll(HostIdentity.ID_FIELDS);
    written.addAll(HostIdentity.RECORDED_FIELDS);
    assertEquals(Set.copyOf(written), h.keySet());
    assertTrue(written.containsAll(HostIdentity.PLATFORM_FIELDS));
    for (String field : HostIdentity.PLATFORM_FIELDS) {
      assertTrue(h.get(field) instanceof String value && !value.isBlank(), field);
    }
    Map<String, Object> expected = new LinkedHashMap<>();
    expected.put("os", System.getProperty("os.name"));
    expected.put("osVersion", System.getProperty("os.version"));
    expected.put("arch", System.getProperty("os.arch"));
    expected.put("javaVendor", System.getProperty("java.vendor"));
    expected.put("javaVersion", System.getProperty("java.runtime.version"));
    expected.put("fontMetrics", "jdk");
    expected.put("oracleVersion", "sentinel-oracle-version");
    expected.put("oracleOs", "sentinel-oracle-os");
    expected.put("oracleOsDetail", "sentinel-oracle-os-detail");
    expected.put("oracleJava", "sentinel-oracle-java");
    expected.put("oracleFontListHash", "sentinel-oracle-fonts");
    expected.forEach((field, value) -> assertEquals(value, h.get(field), field));
    assertTrue(((String) h.get("fontFamiliesHash")).matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"));
    assertTrue(((String) h.get("fontMetricsHash")).matches("[0-9a-f]{64}"));
    assertEquals(HostIdentity.id(h), h.get("id"));
    // and no value holds the home directory (the property values above cannot, unless the JVM was started oddly)
    String home = System.getProperty("user.home");
    for (Map.Entry<String, Object> e : h.entrySet()) {
      assertFalse(home.length() > 1 && String.valueOf(e.getValue()).contains(home), e.getKey());
    }
  }

  @Test
  void aBaselineWithoutPlatformInformationLoadsWithANoteAndOneWithItIsMatchedById() throws Exception {
    // decision 1421: older baselines still load and are matched the legacy way, with a clear note
    Map<String, Object> legacy = legacyBaselineOracle();
    assertEquals("BASELINE-WITHOUT-PLATFORM: the committed baseline records no host id or platform information; it"
        + " is matched by its T3 raster host, oracle version and oracle fonts (decisions 1397, 1410). A same-host"
        + " --approve records them (decision 1421)", Scorecard.legacyBaselineNote(legacy));
    Map<String, Object> host = macHost("21.0.6+7-LTS", "metrics");
    Map<String, Object> run = runOracle(raster("21.0.6+7-LTS", "27.2.1", "1.19", "families"), host);
    Path legacyFile = tmp.resolve("legacy/scorecard.json");
    card(legacy, true, true, true).write(legacyFile, Tolerances.defaults());
    PrintStream original = System.out;
    ByteArrayOutputStream printed = new ByteArrayOutputStream();
    System.setOut(new PrintStream(printed, true, StandardCharsets.UTF_8));
    try {
      assertEquals(List.of("a: dropped T2", "a: dropped T3"),
          card(run, true, false, false).regressions(legacyFile, false));
    } finally {
      System.setOut(original);
    }
    assertTrue(printed.toString(StandardCharsets.UTF_8).contains("BASELINE-WITHOUT-PLATFORM"), printed::toString);
    // once per run: a second suite against the same baseline file prints nothing more
    ByteArrayOutputStream again = new ByteArrayOutputStream();
    System.setOut(new PrintStream(again, true, StandardCharsets.UTF_8));
    try {
      card(run, true, true, true).regressions(legacyFile, false);
    } finally {
      System.setOut(original);
    }
    assertFalse(again.toString(StandardCharsets.UTF_8).contains("BASELINE-WITHOUT-PLATFORM"), again::toString);
    // approved with the platform: the id decides, before the raster host and the oracle facts
    assertEquals(null, Scorecard.legacyBaselineNote(run));
    Map<String, Object> sameFactsOtherId = new LinkedHashMap<>(run);
    sameFactsOtherId.put("host", Map.of("id", "macosx-aarch64-000000000009"));
    assertTrue(Scorecard.sameHost(legacy, sameFactsOtherId), "legacy: the raster host and oracle decide");
    assertFalse(Scorecard.sameHost(run, sameFactsOtherId), "with platform information the id decides");
  }

  @Test
  void aJavaVendorChangeIsAnotherRasterHostOnlyWhenBothSidesRecordThePlatform() throws Exception {
    // review of 1422: the same JDK version string from another vendor makes T3 non-comparable; T2 stays ratcheted
    Map<String, Object> raster = raster("21.0.6+7-LTS", "27.2.1", "1.19", "families");
    Map<String, Object> before = runOracle(raster, macHost("21.0.6+7-LTS", "metrics"));
    Map<String, Object> vendor = macHost("21.0.6+7-LTS", "metrics");
    vendor.put("javaVendor", "Another vendor");
    Map<String, Object> after = runOracle(raster, vendor);
    assertTrue(Scorecard.sameHost(before, after), "the vendor is no T2 determinant");
    Path baseline = tmp.resolve("vendor/scorecard.json");
    card(before, true, true, true).write(baseline, Tolerances.defaults());
    assertEquals(List.of("a: dropped T2"), card(after, true, false, false).regressions(baseline, false));
    assertEquals(List.of("a: dropped T2", "a: dropped T3"),
        card(runOracle(raster, macHost("21.0.6+7-LTS", "metrics")), true, false, false).regressions(baseline, false));
    assertTrue(Scorecard.hostDifferences(before, after)
        .contains("raster host (T3 only) differs: javaVendor: baseline Eclipse Adoptium, run Another vendor"));
    // a legacy baseline records no vendor: it stays comparable on its raster host
    Path legacy = tmp.resolve("vendor-legacy/scorecard.json");
    card(legacyBaselineOracle(), true, true, true).write(legacy, Tolerances.defaults());
    assertEquals(List.of("a: dropped T2", "a: dropped T3"), card(after, true, false, false).regressions(legacy, false));
  }

  @Test
  void theBuiltInCorpusReportModeRecordsItsOwnFontMetrics() {
    Map<String, Object> jdk = HostIdentity.describe("v", "Darwin", "Darwin 1 (arm64)", "21", "f", false);
    Map<String, Object> builtIn = HostIdentity.describe("v", "Darwin", "Darwin 1 (arm64)", "21", "f", true);
    assertEquals(HostIdentity.describe("v", "Darwin", "Darwin 1 (arm64)", "21", "f"), jdk, "jdk is the default");
    assertEquals("builtin", builtIn.get("fontMetrics"));
    assertEquals(HostIdentity.fontMetricsHash(BuiltInTextMeasurer.instance()), builtIn.get("fontMetricsHash"));
    // the built-in tables measure alike on every host: this value is the same on macOS, Linux and Windows
    assertEquals(BUILTIN_METRICS_HASH, builtIn.get("fontMetricsHash"));
    assertNotEquals(jdk.get("id"), builtIn.get("id"), "a built-in run never shares a JDK run's baseline");
    assertEquals(jdk.get("fontFamiliesHash"), builtIn.get("fontFamiliesHash"));
  }

  private static final String BUILTIN_METRICS_HASH =
      "d44db347fbc05ff0d80a30f812bc653fbf71a9b762c45eb8a50fc3fd78af23ef";

  private static Map<String, Object> oracle(String id) {
    Map<String, Object> o = new LinkedHashMap<>();
    o.put("host", Map.of("id", id));
    return o;
  }

  private static Scorecard card(Map<String, Object> oracle, boolean t1, boolean t2, boolean t3) {
    Scorecard s = new Scorecard("corpus", oracle);
    s.cases.put("a", new LinkedHashMap<>(Map.of("t0", true, "t1", t1, "t2", t2, "t3", t3)));
    return s;
  }

  @Test
  void hostsWithIdsAreCompared_byIdLegacyBaselinesByRasterHostAndOracle() {
    assertTrue(Scorecard.sameHost(oracle("x-y-000000000001"), oracle("x-y-000000000001")));
    assertFalse(Scorecard.sameHost(oracle("x-y-000000000001"), oracle("x-y-000000000002")));
    assertFalse(Scorecard.sameHost(oracle("x-y-000000000001"), Map.of()));
    assertTrue(Scorecard.sameHost(Map.of(), Map.of()), "feature suites record no host");
    Map<String, Object> t3 = Map.of("os", "macOS", "osVersion", "1", "arch", "aarch64", "javaVersion", "21",
        "batikVersion", "1.19", "fontListHash", "f");
    Map<String, Object> legacy = Map.of("t3Host", t3, "version", "1.2026.10", "fontListHash", "o");
    Map<String, Object> run = new LinkedHashMap<>(legacy);
    run.put("host", Map.of("id", "macosx-aarch64-000000000001"));
    assertTrue(Scorecard.sameHost(legacy, run), "the committed baseline before its first approval with a host id");
    run.put("fontListHash", "other oracle fonts");
    assertFalse(Scorecard.sameHost(legacy, run));
  }

  private static Map<String, Object> raster(String javaVersion, String osVersion, String batik, String families) {
    return Map.of("os", "Mac OS X", "osVersion", osVersion, "arch", "aarch64", "javaVersion", javaVersion,
        "batikVersion", batik, "fontListHash", families, "secondsPerImage", 10);
  }

  private static Map<String, Object> legacyBaselineOracle() {
    return Map.of("t3Host", raster("21.0.6+7-LTS", "27.2.1", "1.19", "families"), "version", "1.2026.10",
        "fontListHash", "oracle-fonts");
  }

  private static Map<String, Object> runOracle(Map<String, Object> raster, Map<String, Object> host) {
    Map<String, Object> o = new LinkedHashMap<>(Map.of("t3Host", raster, "version", "1.2026.10",
        "fontListHash", "oracle-fonts"));
    Map<String, Object> h = new LinkedHashMap<>(host);
    h.put("id", HostIdentity.id(h));
    o.put("host", h);
    return o;
  }

  private static Map<String, Object> macHost(String javaVersion, String metrics) {
    Map<String, Object> h = fields();
    h.put("os", "Mac OS X");
    h.put("arch", "aarch64");
    h.put("osVersion", "27.2.1");
    h.put("javaVersion", javaVersion);
    h.put("fontFamiliesHash", "families");
    h.put("fontMetricsHash", metrics);
    h.put("oracleOs", "Darwin");
    h.put("oracleFontListHash", "oracle-fonts");
    return h;
  }

  @Test
  void aJdkPatchUpdateKeepsTheT2HostAndAFontMetricsChangeDoesNot() throws Exception {
    // decision 1410: a JDK patch update (21.0.6 -> 21.0.7) that leaves the metrics alone keeps the id
    Map<String, Object> before = macHost("21.0.6+7-LTS", "metrics");
    Map<String, Object> patched = macHost("21.0.7+6-LTS", "metrics");
    patched.put("osVersion", "27.2.2");
    patched.put("javaVendor", "Another vendor");
    assertEquals(HostIdentity.id(before), HostIdentity.id(patched));
    Map<String, Object> baselineOracle = runOracle(raster("21.0.6+7-LTS", "27.2.1", "1.19", "families"), before);
    Map<String, Object> patchedOracle = runOracle(raster("21.0.7+6-LTS", "27.2.2", "1.19", "families"), patched);
    assertTrue(Scorecard.sameHost(baselineOracle, patchedOracle));
    // a font metrics change is another host, and so is another set of font families
    Map<String, Object> remeasured = macHost("21.0.7+6-LTS", "other metrics");
    assertNotEquals(HostIdentity.id(before), HostIdentity.id(remeasured));
    assertFalse(Scorecard.sameHost(baselineOracle,
        runOracle(raster("21.0.7+6-LTS", "27.2.2", "1.19", "families"), remeasured)));
    // on the T2 host after the update: T2 is ratcheted, T3 stays non-comparable on the changed raster host (1391)
    Path baseline = tmp.resolve("baseline/scorecard.json");
    card(baselineOracle, true, true, true).write(baseline, Tolerances.defaults());
    Scorecard run = card(patchedOracle, true, false, false);
    assertTrue(run.sameHostAs(baseline), "the absolute corpus T2 floors keep applying");
    assertEquals(List.of("a: dropped T2"), run.regressions(baseline, false));
  }

  @Test
  void theLegacyBaselineIsMatchedOnItsT2DeterminantsAndT3StaysStrict() throws Exception {
    // the committed baseline has no host id: OS name, architecture, JDK font families and oracle decide T2
    Map<String, Object> legacy = legacyBaselineOracle();
    Map<String, Object> same = runOracle(raster("21.0.6+7-LTS", "27.2.1", "1.19", "families"),
        macHost("21.0.6+7-LTS", "metrics"));
    assertTrue(Scorecard.sameHost(legacy, same));
    Map<String, Object> updated = runOracle(raster("21.0.7+6-LTS", "27.3", "1.19", "families"),
        macHost("21.0.7+6-LTS", "metrics"));
    assertTrue(Scorecard.sameHost(legacy, updated), "an OS or JDK update keeps the legacy T2 host");
    Map<String, Object> otherFamilies = runOracle(raster("21.0.6+7-LTS", "27.2.1", "1.19", "other families"),
        macHost("21.0.6+7-LTS", "metrics"));
    assertFalse(Scorecard.sameHost(legacy, otherFamilies));
    Map<String, Object> builtIn = macHost("21.0.6+7-LTS", BUILTIN_METRICS_HASH);
    builtIn.put("fontMetrics", "builtin");
    assertFalse(Scorecard.sameHost(legacy, runOracle(raster("21.0.6+7-LTS", "27.2.1", "1.19", "families"), builtIn)),
        "a built-in run is never on a JDK baseline's host");
    Map<String, Object> otherOracle = new LinkedHashMap<>(same);
    otherOracle.put("version", "1.2026.11");
    assertFalse(Scorecard.sameHost(legacy, otherOracle));

    Path baseline = tmp.resolve("legacy/scorecard.json");
    card(legacy, true, true, true).write(baseline, Tolerances.defaults());
    // the same raster host: every tier as before
    assertEquals(List.of("a: dropped T2", "a: dropped T3"), card(same, true, false, false).regressions(baseline, false));
    // a JDK update: T2 ratcheted, T3 non-comparable (the raster host compares the JDK, OS and Batik versions)
    assertEquals(List.of("a: dropped T2"), card(updated, true, false, false).regressions(baseline, false));
    Map<String, Object> newBatik = runOracle(raster("21.0.6+7-LTS", "27.2.1", "1.20", "families"),
        macHost("21.0.6+7-LTS", "metrics"));
    assertEquals(List.of("a: dropped T2"), card(newBatik, true, false, false).regressions(baseline, false));
  }

  @Test
  void aRunWithNoPerHostBaselineNamesTheDeterminantsThatDiffer() {
    Map<String, Object> linux = fields();
    linux.put("fontFamiliesHash", "linux families");
    List<String> lines = Scorecard.hostDifferences(legacyBaselineOracle(),
        runOracle(raster("17.0.12+7", "6.8", "1.19", "linux families"), linux));
    assertTrue(lines.contains("determinant differs: os: baseline Mac OS X, run Linux"), lines.toString());
    assertTrue(lines.contains("determinant differs: fontFamiliesHash: baseline families, run linux families"),
        lines.toString());
    assertTrue(lines.contains("determinant not recorded by the baseline: fontMetricsHash (run metrics)"),
        lines.toString());
    assertTrue(lines.contains("raster host (T3 only) differs: javaVersion: baseline 21.0.6+7-LTS, run 17.0.12+7"),
        lines.toString());
    assertTrue(lines.contains("determinant not recorded by the baseline: oracleOs (run Linux)"), lines.toString());
    assertFalse(lines.stream().anyMatch(l -> l.contains("oracleVersion")), lines.toString());
    Map<String, Object> mac = macHost("21.0.6+7-LTS", "metrics");
    List<String> metricsOnly = Scorecard.hostDifferences(
        runOracle(raster("21.0.6+7-LTS", "27.2.1", "1.19", "families"), mac),
        runOracle(raster("21.0.7+6-LTS", "27.2.1", "1.19", "families"), macHost("21.0.7+6-LTS", "new metrics")));
    assertEquals(List.of("determinant differs: fontMetricsHash: baseline metrics, run new metrics",
        "raster host (T3 only) differs: javaVersion: baseline 21.0.6+7-LTS, run 21.0.7+6-LTS"), metricsOnly);
  }

  private static Scorecard thresholdCard(Map<String, Object> oracle, double t3Pass) {
    Scorecard s = new Scorecard("corpus", oracle, t3Pass);
    s.cases.put("a", new LinkedHashMap<>(Map.of("t0", true, "t1", true, "t2", true, "t3", true)));
    return s;
  }

  private static Tolerances tolerances(Path dir, double t3Pass) throws Exception {
    Files.createDirectories(dir);
    Path properties = dir.resolve("tolerances-" + t3Pass + ".properties");
    Files.writeString(properties, "t3Pass=" + t3Pass + "\n");
    return Tolerances.load(properties);
  }

  @Test
  void aThresholdMismatchOnAnotherHostIsOneFindingNeverACrash() throws Exception {
    // decision 1410: the primary threshold check used to return an immutable list the per-host path added to
    String linux = "linux-amd64-00000000000a";
    for (double[] t : new double[][] {{0.91, 0.90, 0.90}, {0.90, 0.91, 0.91}, {0.90, 0.90, 0.91}}) {
      Path dir = tmp.resolve("thresholds-" + t[0] + "-" + t[1] + "-" + t[2]);
      Path baseline = dir.resolve("scorecard.json");
      thresholdCard(oracle("macosx-aarch64-000000000001"), t[0]).write(baseline, tolerances(dir, t[0]));
      Scorecard run = thresholdCard(oracle(linux), t[1]);
      thresholdCard(oracle(linux), t[2]).write(run.hostBaseline(baseline), tolerances(dir, t[2]));
      List<String> found = run.regressions(baseline, false);
      assertEquals(List.of("corpus: T3 pass threshold differs from baseline"), found, java.util.Arrays.toString(t));
      found.add("still mutable");
      // on the committed baseline's own host the same single finding
      if (t[0] != t[1]) {
        assertEquals(List.of("corpus: T3 pass threshold differs from baseline"),
            thresholdCard(oracle("macosx-aarch64-000000000001"), t[1]).regressions(baseline, false));
      }
    }
  }

  @Test
  void onAnotherHostT0AndT1AreHeldAndT2AndT3UseThePerHostBaseline() throws Exception {
    Path baseline = tmp.resolve("baseline/scorecard.json");
    card(oracle("macosx-aarch64-000000000001"), true, true, true).write(baseline, Tolerances.defaults());
    Scorecard run = card(oracle("linux-amd64-00000000000a"), true, false, false);
    // no per-host baseline: T2 and T3 are not compared
    assertEquals(List.of(), run.regressions(baseline, false));
    assertEquals(baseline.getParent().resolve("hosts/linux-amd64-00000000000a.json"), run.hostBaseline(baseline));
    assertFalse(run.sameHostAs(baseline));
    // T1 is compared with the committed baseline on every host
    Scorecard t1 = card(oracle("linux-amd64-00000000000a"), false, true, true);
    assertEquals(List.of("a: dropped T1"), t1.regressions(baseline, false));
    // a committed per-host baseline makes T2 and T3 drops count again
    card(oracle("linux-amd64-00000000000a"), true, true, true).write(run.hostBaseline(baseline), Tolerances.defaults());
    assertEquals(List.of("a: dropped T2", "a: dropped T3"), run.regressions(baseline, false));
    // on the committed baseline's own host nothing changes
    Scorecard home = card(oracle("macosx-aarch64-000000000001"), true, false, true);
    assertTrue(home.sameHostAs(baseline));
    assertEquals(List.of("a: dropped T2"), home.regressions(baseline, false));
  }

  private static Scorecard scored(Map<String, Object> oracle, double score) {
    Scorecard s = new Scorecard("corpus", oracle);
    s.cases.put("a", new LinkedHashMap<>(Map.of("t0", true, "t1", true, "t2", true, "t3", score >= 0.9,
        "name", "a.svg", "images", 1, "t3Status", "scored", "t3Score", score)));
    return s;
  }

  @Test
  void thePerHostT3RatchetKeepsTheNearMissBandAndTheThresholdCheck() throws Exception {
    Path baseline = tmp.resolve("baseline/scorecard.json");
    scored(oracle("macosx-aarch64-000000000001"), 0.9).write(baseline, Tolerances.defaults());
    Scorecard near = scored(oracle("linux-amd64-00000000000a"), 0.8999);
    scored(oracle("linux-amd64-00000000000a"), 0.9).write(near.hostBaseline(baseline), Tolerances.defaults());
    // one stored decimal below the per-host baseline's score: retained (decisions 1403, 1422)
    assertEquals(List.of(), near.regressions(baseline, false));
    assertEquals(List.of("a: dropped T3"),
        scored(oracle("linux-amd64-00000000000a"), 0.8998).regressions(baseline, false));
    // a per-host baseline stored under another T3 pass threshold is refused, as the committed one is
    Path properties = tmp.resolve("tolerances.properties");
    Files.writeString(properties, "t3Pass=0.85\n");
    Scorecard otherThreshold = new Scorecard("corpus", oracle("linux-amd64-00000000000a"), 0.85);
    otherThreshold.cases.put("a", new LinkedHashMap<>(Map.of("t0", true, "t1", true, "t2", true, "t3", true,
        "name", "a.svg", "images", 1, "t3Status", "scored", "t3Score", 0.9)));
    otherThreshold.write(near.hostBaseline(baseline), Tolerances.load(properties));
    assertEquals(List.of("corpus: T3 pass threshold differs from baseline"), near.regressions(baseline, false));
    // the same rules on the committed baseline's own host
    assertEquals(List.of(), scored(oracle("macosx-aarch64-000000000001"), 0.8999).regressions(baseline, false));
    assertEquals(List.of("a: dropped T3"),
        scored(oracle("macosx-aarch64-000000000001"), 0.8998).regressions(baseline, false));
  }

  @Test
  void aHostIdThatIsNoSafeFileNameHasNoPerHostBaseline() {
    Scorecard odd = card(oracle("../../etc/passwd"), true, true, true);
    assertEquals(null, odd.hostBaseline(tmp.resolve("scorecard.json")));
  }

  @Test
  void theDigestManifestHasOneSha256PerImageAndTheFontMetricsMode() throws Exception {
    Path ours = tmp.resolve("ours");
    Files.createDirectories(ours.resolve("repo/a.puml"));
    Files.writeString(ours.resolve("repo/a.puml/A.svg"), "<svg/>", StandardCharsets.UTF_8);
    Files.writeString(ours.resolve("repo/a.puml/result.json"), "{}", StandardCharsets.UTF_8);
    Path file = tmp.resolve("digests-corpus.json");
    DigestManifest.write(file, "corpus", Map.of("id", "h-1-000000000000", "fontMetrics", "jdk"), ours,
        List.of("repo/a.puml", "repo/missing.puml"));
    Map<String, Object> m = Json.parseObject(Files.readString(file));
    assertEquals("jdk", m.get("fontMetrics"));
    assertEquals("h-1-000000000000", m.get("hostId"));
    assertEquals("sha256", m.get("algorithm"));
    @SuppressWarnings("unchecked")
    Map<String, Map<String, Object>> images = (Map<String, Map<String, Object>>) m.get("images");
    // sha256("<svg/>")
    assertEquals(Map.of("A.svg", HostIdentity.sha256("<svg/>".getBytes(StandardCharsets.UTF_8))),
        images.get("repo/a.puml"));
    assertEquals(Map.of(), images.get("repo/missing.puml"));
    DigestManifest.write(file, "corpus", Map.of("id", "h-1-000000000001", "fontMetrics", "builtin"), ours,
        List.of("repo/a.puml"));
    assertEquals("builtin", Json.parseObject(Files.readString(file)).get("fontMetrics"));
  }
}
