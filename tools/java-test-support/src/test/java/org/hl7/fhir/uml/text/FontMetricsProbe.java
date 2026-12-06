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

import java.io.BufferedReader;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hl7.fhir.uml.conformance.compare.HostIdentity;
import org.hl7.fhir.uml.data.DataValue;
import org.hl7.fhir.uml.data.JsonReader;

/**
 * The measuring half of the font-metrics sidecar writer (decision 1433), run by the oracle runner
 * ({@code tools/oracle/font_metrics.py}) as a separate JVM on the oracle host. It reads stored SVGs, never PlantUML.
 *
 * <p>Protocol: one JSON object per line on standard input and output, UTF-8. On start it writes
 * {@code {"ready": true, "protocol": 2}}. Each request {@code {"svg": path, "sha256": hex, "oracle": {"version",
 * "os", "java", "font_list_hash"}}} gets one answer: {@code {"ok": true, "sha256": hex, "host": {...}, "runs":
 * [[text, family, size, bold, italic, width, lineHeight, ascent, textLength, widthWithoutLineBreaks], ...]}} with the
 * {@link HostIdentity} block for that oracle plus {@code awtFontMetricsHash}
 * ({@link FontMetricsSidecar#awtFontMetricsHash()}), and the runs of {@link SvgTextRuns} measured by
 * {@link JdkTextMeasurer}. For the writer's cross-check each run also carries the SVG's {@code textLength} attribute
 * as written (null only when absent) and, for a run with a line break, the width of its text without line breaks
 * (null otherwise). A run without a readable font has nulls between its text and its {@code textLength}; an SVG that
 * is not well-formed XML has {@code "runs": null} and an {@code "unreadable"} message. A failed request gets
 * {@code {"ok": false, "error": message}}. The SHA-256 is of the bytes that were measured;
 * an answer is refused when it is not the requested one.
 */
public final class FontMetricsProbe {
  /** The protocol version written in the ready line. */
  public static final int PROTOCOL = 2;

  private final JdkTextMeasurer measurer = new JdkTextMeasurer();
  private final Map<List<String>, Map<String, Object>> hosts = new HashMap<>();

  public static void main(String[] args) throws IOException {
    PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
    System.setOut(System.err); // nothing else may write to the protocol stream
    FontMetricsProbe probe = new FontMetricsProbe();
    out.println("{\"ready\": true, \"protocol\": " + PROTOCOL + "}");
    BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
    for (String line = in.readLine(); line != null; line = in.readLine()) {
      if (!line.isBlank()) {
        out.println(probe.answer(line));
      }
    }
  }

  /** The answer line to one request line. */
  public String answer(String request) {
    try {
      DataValue v = JsonReader.read(request, 1000).orElseThrow(() -> new IllegalArgumentException("request is not JSON"));
      Map<String, String> fields = new HashMap<>();
      Map<String, String> oracle = new HashMap<>();
      if (!(v instanceof DataValue.Obj obj)) {
        throw new IllegalArgumentException("request is not an object");
      }
      for (DataValue.Member m : obj.members()) {
        if (m.value() instanceof DataValue.Scalar s) {
          fields.put(m.key(), s.text());
        } else if (m.key().equals("oracle") && m.value() instanceof DataValue.Obj o) {
          for (DataValue.Member om : o.members()) {
            if (om.value() instanceof DataValue.Scalar s) {
              oracle.put(om.key(), s.text());
            }
          }
        }
      }
      return measure(Path.of(fields.getOrDefault("svg", "")), fields.getOrDefault("sha256", ""), oracle);
    } catch (IOException | RuntimeException e) {
      return "{\"ok\": false, \"error\": " + json(e.getClass().getSimpleName() + ": " + e.getMessage()) + "}";
    }
  }

  private String measure(Path svg, String expectedSha, Map<String, String> oracle) throws IOException {
    byte[] bytes = Files.readAllBytes(svg);
    String sha = HostIdentity.sha256(bytes);
    if (!sha.equals(expectedSha)) {
      return "{\"ok\": false, \"error\": " + json("SHA-256 of " + svg.getFileName() + " is " + sha
          + ", not the requested " + expectedSha) + "}";
    }
    StringBuilder b = new StringBuilder("{\"ok\": true, \"sha256\": ").append(json(sha)).append(", \"host\": {");
    boolean first = true;
    for (Map.Entry<String, Object> e : host(oracle).entrySet()) {
      b.append(first ? "" : ", ").append(json(e.getKey())).append(": ").append(json(String.valueOf(e.getValue())));
      first = false;
    }
    List<SvgTextRuns.Run> runs;
    try {
      runs = SvgTextRuns.read(bytes);
    } catch (IOException unreadable) {
      return b.append("}, \"runs\": null, \"unreadable\": ").append(json(String.valueOf(unreadable.getMessage())))
          .append('}').toString();
    }
    b.append("}, \"runs\": [");
    first = true;
    for (SvgTextRuns.Run run : runs) {
      b.append(first ? "" : ", ").append('[').append(json(run.text()));
      first = false;
      FontSpec f = run.font();
      String textLength = run.textLength() == null ? "null" : json(run.textLength());
      if (f == null) {
        b.append(", null, null, null, null, null, null, null, ").append(textLength).append(", null]");
        continue;
      }
      String joined = SvgTextRuns.multiLine(run.text())
          ? String.valueOf(measurer.width(SvgTextRuns.withoutLineBreaks(run.text()), f)) : "null";
      b.append(", ").append(json(f.family())).append(", ").append(f.size()).append(", ").append(f.bold())
          .append(", ").append(f.italic()).append(", ").append(measurer.width(run.text(), f))
          .append(", ").append(measurer.lineHeight(f)).append(", ").append(measurer.ascent(f))
          .append(", ").append(textLength).append(", ").append(joined).append(']');
    }
    return b.append("]}").toString();
  }

  private Map<String, Object> host(Map<String, String> oracle) {
    String osDetail = oracle.getOrDefault("os", "");
    List<String> key = List.of(oracle.getOrDefault("version", ""), osDetail, oracle.getOrDefault("java", ""),
        oracle.getOrDefault("font_list_hash", ""));
    return hosts.computeIfAbsent(key, k -> {
      Map<String, Object> h = new java.util.LinkedHashMap<>(HostIdentity.describe(k.get(0), osDetail.split(" ", 2)[0],
          osDetail, k.get(2), k.get(3)));
      h.put("awtFontMetricsHash", FontMetricsSidecar.awtFontMetricsHash());
      return h;
    });
  }

  /** A JSON string literal; control characters and lone surrogates are escaped. */
  static String json(String s) {
    StringBuilder b = new StringBuilder(s.length() + 2).append('"');
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      boolean paired = Character.isHighSurrogate(c) && i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))
          || Character.isLowSurrogate(c) && i > 0 && Character.isHighSurrogate(s.charAt(i - 1));
      if (c == '"' || c == '\\') {
        b.append('\\').append(c);
      } else if (c < 0x20 || c == 0x2028 || c == 0x2029 || Character.isSurrogate(c) && !paired) {
        b.append(String.format("\\u%04x", (int) c));
      } else {
        b.append(c);
      }
    }
    return b.append('"').toString();
  }
}
