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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.hl7.fhir.uml.conformance.compare.HostIdentity;

/**
 * Writes a font-metrics sidecar in the oracle runner's format for tests (decision 1433): the SVG's runs measured by
 * this host's {@link JdkTextMeasurer}, every width shifted by {@code widthDelta} (the textLength check is recorded
 * as passed, not performed), recorded for a host with the given
 * fingerprints ({@code [fontFamiliesHash, awtFontMetricsHash]}). A zero delta with {@link FontMetricsSidecar#thisHostFingerprints()} is what the runner writes here.
 */
public final class FontMetricsSidecarFixture {
  private FontMetricsSidecarFixture() {}

  /** A host in another font environment: other JDK font families and other AWT font metrics. */
  public static final List<String> OTHER_HOST = List.of("other-families", "other-awt-metrics");

  /** Writes {@code svg} as {@code official/<name>} and its sidecar; returns the SVG's path. */
  public static Path write(Path official, String name, String svg, double widthDelta, List<String> fingerprints)
      throws IOException {
    writeAll(official, Map.of(name, svg), Map.of(name, widthDelta), fingerprints);
    return official.resolve(name);
  }

  /** Writes several SVGs (in iteration order) and one sidecar for all of them, each with its own width delta. */
  public static void writeAll(Path official, Map<String, String> svgs, Map<String, Double> widthDeltas,
      List<String> fingerprints) throws IOException {
    Files.createDirectories(official);
    JdkTextMeasurer m = new JdkTextMeasurer();
    List<FontSpec> fonts = new ArrayList<>();
    List<String> images = new ArrayList<>();
    int total = 0;
    int withTextLength = 0;
    for (Map.Entry<String, String> svg : svgs.entrySet()) {
      Path file = Files.writeString(official.resolve(svg.getKey()), svg.getValue(), StandardCharsets.UTF_8);
      byte[] bytes = Files.readAllBytes(file);
      double widthDelta = widthDeltas.getOrDefault(svg.getKey(), 0.0);
      List<String> runs = new ArrayList<>();
      for (SvgTextRuns.Run run : SvgTextRuns.read(bytes)) {
        if (run.font() == null) {
          throw new IllegalArgumentException("the writer refuses a run whose font cannot be read: " + run);
        }
        total++;
        withTextLength += run.textLength() == null ? 0 : 1;
        if (!fonts.contains(run.font())) {
          fonts.add(run.font());
        }
        runs.add("[" + FontMetricsProbe.json(run.text()) + ", " + fonts.indexOf(run.font()) + ", "
            + (m.width(run.text(), run.font()) + widthDelta) + "]");
      }
      images.add("{\"name\": " + FontMetricsProbe.json(svg.getKey()) + ", \"sha256\": \"" + HostIdentity.sha256(bytes)
          + "\", \"runs\": [" + String.join(", ", runs) + "]}");
    }
    List<String> fontRows = new ArrayList<>();
    for (FontSpec f : fonts) {
      fontRows.add("{\"family\": " + FontMetricsProbe.json(f.family()) + ", \"size\": " + f.size() + ", \"bold\": "
          + f.bold() + ", \"italic\": " + f.italic() + ", \"lineHeight\": " + m.lineHeight(f) + ", \"ascent\": "
          + m.ascent(f) + "}");
    }
    String json = "{\n  \"schema\": 1,\n  \"format\": \"font-metrics-sidecar\",\n  \"provenance\": \"remeasured\",\n"
        + "  \"measurer\": \"jdk\",\n  \"units\": \"px\",\n"
        + "  \"oracle\": {\"version\": \"1.2026.10\", \"os\": \"Darwin 27.2.0 (arm64)\", \"java\": \"21.0.6\", "
        + "\"font_list_hash\": \"fixture-fonts\"},\n"
        + "  \"host\": {\"id\": \"fixture-host\", \"os\": \"FixtureOS\", \"arch\": \"fixture\", "
        + "\"fontFamiliesHash\": " + FontMetricsProbe.json(fingerprints.get(0)) + ", \"fontMetrics\": \"jdk\", "
        + "\"fontMetricsHash\": \"fixture-metrics\", \"awtFontMetricsHash\": " + FontMetricsProbe.json(fingerprints.get(1))
        + "},\n"
        + "  \"checks\": {\"textLength\": {\"tolerance\": 0.01, \"runs\": " + total + ", \"checked\": " + withTextLength
        + ", \"agreed\": " + withTextLength + ", \"multiLine\": 0, \"emFraction\": 0, \"noTextLength\": "
        + (total - withTextLength) + "}},\n"
        + "  \"fonts\": [" + String.join(", ", fontRows) + "],\n"
        + "  \"images\": [" + String.join(", ", images) + "]\n}\n";
    Files.writeString(official.resolve(FontMetricsSidecar.FILE_NAME), json, StandardCharsets.UTF_8);
  }
}
