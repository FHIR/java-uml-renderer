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
package org.hl7.fhir.uml.text;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.hl7.fhir.uml.conformance.compare.HostIdentity;
import org.hl7.fhir.uml.data.DataValue;
import org.hl7.fhir.uml.data.JsonReader;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * The committed font-metrics sidecars of the feature and publisher official output (decision 1433). On every host:
 * every folder with images has a sidecar and no other folder has one; each stored SVG's bytes, its {@code oracle.json}
 * digest and its sidecar digest agree; the sidecar's oracle block is {@code oracle.json}'s; and its host block is the
 * committed corpus baseline host (read from {@code testdata/corpus/baseline/scorecard.json}, never from the sidecars)
 * that records this output's oracle font list. On a host with the baseline host's OS, architecture and JDK font
 * families, every recorded value must be what this JDK measures and the AWT font metrics must be the sidecars'; a
 * difference fails, so a changed measurer or JDK is never mistaken for another font environment. Elsewhere the value
 * test is skipped. Regenerate with {@code tools/oracle/run features --font-metrics-only} (and {@code publisher}).
 */
class CommittedFontMetricsSidecarTest {
  private static final List<Path> ROOTS = List.of(Path.of("..", "testdata", "features"),
      Path.of("..", "testdata", "publisher"));
  private static final Path BASELINE = Path.of("..", "testdata", "corpus", "baseline", "scorecard.json");
  private static final String REGENERATE = "regenerate with `tools/oracle/run features --font-metrics-only --force` "
      + "and `tools/oracle/run publisher --font-metrics-only --force` on the reference host, after "
      + "`./mvnw -q -pl org.hl7.fhir.uml.core test-compile`";
  /** The baseline host fields a sidecar's host block must repeat. */
  private static final List<String> BASELINE_FIELDS = List.of("os", "arch", "fontFamiliesHash", "fontMetrics",
      "fontMetricsHash");

  /** What {@code oracle.json} says: status, font list, the oracle block fields and each image's SHA-256. */
  private record Oracle(String status, Map<String, String> fields, Map<String, String> images) {
    boolean hasImages() {
      return (status.equals("ok") || status.equals("error")) && !images.isEmpty();
    }
  }

  private static List<Path> officialFolders() throws IOException {
    List<Path> out = new ArrayList<>();
    for (Path root : ROOTS) {
      try (Stream<Path> s = Files.walk(root)) {
        s.filter(p -> p.getFileName().toString().equals("official") && Files.isDirectory(p)).sorted()
            .forEach(out::add);
      }
    }
    return out;
  }

  private static DataValue json(Path file) throws IOException {
    return JsonReader.read(Files.readString(file, StandardCharsets.UTF_8), 1_000_000)
        .orElseThrow(() -> new IOException(file + " is not one JSON value"));
  }

  private static Map<String, DataValue> members(DataValue v) {
    Map<String, DataValue> out = new LinkedHashMap<>();
    if (v instanceof DataValue.Obj obj) {
      obj.members().forEach(m -> out.putIfAbsent(m.key(), m.value()));
    }
    return out;
  }

  private static String text(Map<String, DataValue> m, String key) {
    return m.get(key) instanceof DataValue.Scalar s && s.kind() != DataValue.Kind.NULL ? s.text() : "";
  }

  private static Oracle oracle(Path official) throws IOException {
    Map<String, DataValue> meta = members(json(official.resolve("oracle.json")));
    Map<String, String> fields = new LinkedHashMap<>();
    for (String k : List.of("version", "os", "java", "font_list_hash")) {
      fields.put(k, text(meta, k));
    }
    Map<String, String> images = new LinkedHashMap<>();
    if (meta.get("images") instanceof DataValue.Arr arr) {
      for (DataValue image : arr.items()) {
        Map<String, DataValue> m = members(image);
        images.put(text(m, "name"), text(m, "sha256"));
      }
    }
    return new Oracle(text(meta, "status"), fields, images);
  }

  /** The committed baseline's oracle host block, independent of the sidecars. */
  private static Map<String, String> baselineHost() throws IOException {
    Map<String, String> out = new LinkedHashMap<>();
    members(members(members(json(BASELINE)).get("oracle")).get("host")).forEach((k, v) -> {
      if (v instanceof DataValue.Scalar s && s.kind() != DataValue.Kind.NULL) {
        out.put(k, s.text());
      }
    });
    for (String field : BASELINE_FIELDS) {
      assertTrue(!out.getOrDefault(field, "").isEmpty(), BASELINE + " oracle.host lacks " + field);
    }
    return out;
  }

  @Test
  void everyStoredImageIsBoundToItsSidecarWithTheSameRunsAndTheBaselineHost() throws Exception {
    Map<String, String> baseline = baselineHost();
    List<String> fontLists = Arrays.asList(baseline.getOrDefault("oracleFontListHash", "").split(","));
    List<String> problems = new ArrayList<>();
    Set<String> awt = new TreeSet<>();
    int images = 0;
    int folders = 0;
    for (Path official : officialFolders()) {
      Path file = official.resolve(FontMetricsSidecar.FILE_NAME);
      if (!Files.isRegularFile(official.resolve("oracle.json"))) {
        if (Files.exists(file)) {
          problems.add(official + ": a sidecar without oracle.json");
        }
        continue;
      }
      Oracle oracle = oracle(official);
      if (!oracle.hasImages()) {
        if (Files.exists(file)) {
          problems.add(official + ": a sidecar for output without images (status " + oracle.status() + ")");
        }
        continue;
      }
      folders++;
      FontMetricsSidecar sidecar;
      try {
        sidecar = FontMetricsSidecar.read(official).orElse(null);
      } catch (IOException e) {
        problems.add(e.getMessage());
        continue;
      }
      if (sidecar == null) {
        problems.add(official + ": no " + FontMetricsSidecar.FILE_NAME);
        continue;
      }
      problems.addAll(provenance(official, sidecar, oracle, baseline, fontLists));
      awt.add(sidecar.host("awtFontMetricsHash"));
      Set<String> listed = new LinkedHashSet<>();
      sidecar.images().forEach(i -> listed.add(i.name()));
      if (!listed.equals(oracle.images().keySet())) {
        problems.add(official + ": sidecar lists " + listed + ", oracle.json " + oracle.images().keySet());
      }
      int[] textLengths = new int[2]; // runs, runs with a textLength attribute
      for (Map.Entry<String, String> entry : oracle.images().entrySet()) {
        images++;
        Path svg = official.resolve(entry.getKey());
        byte[] bytes;
        try {
          bytes = Files.readAllBytes(svg);
        } catch (IOException e) {
          problems.add(svg + ": cannot read: " + e.getMessage());
          continue;
        }
        String actual = HostIdentity.sha256(bytes);
        String recorded = sidecar.image(entry.getKey()).map(FontMetricsSidecar.Image::sha256).orElse("");
        if (!actual.equals(entry.getValue()) || !actual.equals(recorded)) {
          problems.add(svg + ": SVG SHA-256 " + actual + ", oracle.json " + entry.getValue() + ", sidecar " + recorded);
          continue;
        }
        FontMetricsSidecar.Binding b = FontMetricsSidecar.bind(svg, sidecar);
        if (!b.bound()) {
          problems.add(svg + ": " + b.unusedReason());
          continue;
        }
        problems.addAll(runs(svg, bytes, b.image(), textLengths));
      }
      FontMetricsSidecar.TextLengthCheck check = sidecar.textLengthCheck();
      if (check.runs() != textLengths[0] || check.checked() != textLengths[1]) {
        problems.add(official + ": textLength check counts " + check + ", the SVGs hold " + textLengths[0]
            + " runs, " + textLengths[1] + " with a textLength");
      }
    }
    if (awt.size() > 1) {
      problems.add("sidecars record " + awt.size() + " AWT font metrics fingerprints: " + awt);
    }
    assertTrue(problems.isEmpty(), problems.size() + " problems (" + REGENERATE + "):\n"
        + String.join("\n", problems.subList(0, Math.min(20, problems.size()))));
    assertTrue(folders > 400, "official folders with images checked: " + folders);
    assertTrue(images > 5000, "stored images checked: " + images);
  }

  private static List<String> provenance(Path official, FontMetricsSidecar sidecar, Oracle oracle,
      Map<String, String> baseline, List<String> fontLists) {
    List<String> problems = new ArrayList<>();
    oracle.fields().forEach((k, v) -> {
      if (v.isEmpty() || !v.equals(sidecar.oracle(k))) {
        problems.add(official + ": sidecar oracle " + k + " " + sidecar.oracle(k) + ", oracle.json " + v);
      }
    });
    if (!fontLists.contains(oracle.fields().get("font_list_hash"))) {
      problems.add(official + ": the baseline host does not record the oracle font list "
          + oracle.fields().get("font_list_hash"));
    }
    for (String field : BASELINE_FIELDS) {
      if (!baseline.get(field).equals(sidecar.host(field))) {
        problems.add(official + ": sidecar host " + field + " " + sidecar.host(field) + ", baseline host "
            + baseline.get(field));
      }
    }
    FontMetricsSidecar.TextLengthCheck check = sidecar.textLengthCheck();
    if (check.tolerance() != 0.01 || check.agreed() != check.checked()) {
      problems.add(official + ": textLength check " + check);
    }
    return problems;
  }

  private static List<String> runs(Path svg, byte[] bytes, FontMetricsSidecar.Image image, int[] textLengths) {
    List<SvgTextRuns.Run> runs;
    try {
      runs = SvgTextRuns.read(bytes);
    } catch (IOException unreadable) {
      return image.unreadable().isEmpty() ? List.of(svg + ": unreadable SVG not recorded as unreadable") : List.of();
    }
    if (!image.unreadable().isEmpty()) {
      return List.of(svg + ": readable SVG recorded as unreadable");
    }
    List<FontMetricsSidecar.Run> recorded = image.runs();
    textLengths[0] += runs.size();
    textLengths[1] += (int) runs.stream().filter(r -> r.textLength() != null).count();
    if (runs.size() != recorded.size()) {
      return List.of(svg + ": " + runs.size() + " text runs, sidecar " + recorded.size());
    }
    for (int i = 0; i < runs.size(); i++) {
      if (!runs.get(i).text().equals(recorded.get(i).text())
          || !java.util.Objects.equals(runs.get(i).font(), recorded.get(i).font())) {
        return List.of(svg + " run " + i + ": " + runs.get(i) + " is recorded as " + recorded.get(i));
      }
    }
    return List.of();
  }

  @Test
  void onTheBaselineHostsFontsEveryRecordedValueIsWhatThisJdkMeasures() throws Exception {
    Map<String, String> baseline = baselineHost();
    Map<String, Object> here = HostIdentity.describe("", "", "", "", "");
    boolean referenceFonts = baseline.get("os").equals(here.get("os")) && baseline.get("arch").equals(here.get("arch"))
        && baseline.get("fontFamiliesHash").equals(here.get("fontFamiliesHash"));
    Assumptions.assumeTrue(referenceFonts, "this host (" + here.get("os") + " " + here.get("arch") + ", font families "
        + here.get("fontFamiliesHash") + ") is not the baseline host's font environment (" + baseline.get("id")
        + "); the recorded values are checked there only");
    JdkTextMeasurer m = new JdkTextMeasurer();
    String awt = FontMetricsSidecar.awtFontMetricsHash();
    List<String> stale = new ArrayList<>();
    Set<String> otherAwt = new TreeSet<>();
    int checked = 0;
    for (Path official : officialFolders()) {
      FontMetricsSidecar sidecar = FontMetricsSidecar.read(official).orElse(null);
      if (sidecar == null) {
        continue;
      }
      if (!sidecar.host("awtFontMetricsHash").equals(awt)) {
        otherAwt.add(sidecar.host("awtFontMetricsHash"));
      }
      for (FontMetricsSidecar.Image image : sidecar.images()) {
        for (FontMetricsSidecar.Run run : image.runs()) {
          if (run.metrics() == null) {
            continue;
          }
          checked++;
          FontMetricsSidecar.Metrics measured = new FontMetricsSidecar.Metrics(m.width(run.text(), run.font()),
              m.lineHeight(run.font()), m.ascent(run.font()));
          if (!measured.sameAs(run.metrics())) {
            stale.add(official.resolve(image.name()) + " run " + run.index() + " " + FontEvidence.quoted(run.text())
                + " " + FontEvidence.font(run.font()) + " recorded " + run.metrics() + " measured " + measured);
          }
        }
      }
    }
    assertTrue(checked > 10_000, "recorded runs checked: " + checked);
    String measurer = HostIdentity.fontMetricsHash(m).equals(baseline.get("fontMetricsHash")) ? ""
        : " JdkTextMeasurer's fingerprint " + HostIdentity.fontMetricsHash(m) + " is not the baseline host's "
            + baseline.get("fontMetricsHash") + ": the measurer changed, so re-approve the corpus baseline first.";
    if (!stale.isEmpty() || !otherAwt.isEmpty()) {
      fail("on the baseline host's OS, architecture and font families, " + stale.size() + " of " + checked
          + " recorded runs are stale" + (otherAwt.isEmpty() ? "" : " and the sidecars record the AWT font metrics "
          + otherAwt + ", not this JDK's " + awt) + "." + measurer + " (" + REGENERATE + "):\n"
          + String.join("\n", stale.subList(0, Math.min(20, stale.size()))));
    }
  }
}
