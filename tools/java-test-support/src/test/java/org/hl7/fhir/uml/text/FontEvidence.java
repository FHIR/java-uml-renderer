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
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import org.hl7.fhir.uml.conformance.compare.HostIdentity;
import org.hl7.fhir.uml.data.DataValue;
import org.hl7.fhir.uml.data.JsonReader;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.opentest4j.AssertionFailedError;
import org.opentest4j.TestAbortedException;

/** Failure-only reporting in the test worker, while Surefire can still capture the test's console output. */
public final class FontEvidence implements BeforeEachCallback, AfterEachCallback {
  private static final int SAMPLE_LIMIT = 12;
  private static final int DETAIL_LIMIT = 3;
  private static final String PREFIX = "FONT-EVIDENCE ";
  private static final Path DIRECTORY = Path.of("target", "font-evidence");
  private static final ExtensionContext.Namespace NAMESPACE = ExtensionContext.Namespace.create(FontEvidence.class);
  private static Path file;

  private record Key(String text, FontSpec font, boolean builtIn) {}

  private record Reading(TextMeasurer measurer, double width) {}

  private static final class Capture implements MeasurementObserver {
    final Map<Key, Reading> widths = new LinkedHashMap<>();
    final Map<Key, Reading> vertical = new LinkedHashMap<>();
    final List<String> expectations = new ArrayList<>();
    final List<String> comparedMeasurements = new ArrayList<>();
    final List<Consumer<Report>> suites = new ArrayList<>();
    final List<Consumer<Report>> comparisons = new ArrayList<>();
    int widthBudget = 256;
    int verticalBudget = 256;

    @Override
    public void measured(TextMeasurer measurer, String text, FontSpec font, double width) {
      if (text == null) {
        if (verticalBudget > 0 && vertical.size() < SAMPLE_LIMIT) {
          verticalBudget--;
          vertical.putIfAbsent(new Key(null, font, measurer instanceof BuiltInTextMeasurer),
              new Reading(measurer, width));
        }
      } else if (widthBudget > 0 && widths.size() < SAMPLE_LIMIT) {
        widthBudget--;
        widths.putIfAbsent(new Key(text.length() <= 320 ? text : text.substring(0, 320), font,
            measurer instanceof BuiltInTextMeasurer),
            new Reading(measurer, width));
      }
    }
  }

  @Override
  public void beforeEach(ExtensionContext context) {
    Capture capture = new Capture();
    context.getStore(NAMESPACE).put(Capture.class, capture);
    MeasurementObserver.CURRENT.set(capture);
  }

  @Override
  public void afterEach(ExtensionContext context) {
    MeasurementObserver.CURRENT.remove();
    context.getExecutionException().filter(failure -> !(failure instanceof TestAbortedException))
        .ifPresent(failure -> reportFailure(context, failure));
  }

  /** Supplies an expectation at a site where JUnit only sees a boolean or an aggregate. */
  public static void expectation(String comparison) {
    if (MeasurementObserver.CURRENT.get() instanceof Capture capture && capture.expectations.size() < SAMPLE_LIMIT) {
      capture.expectations.add(comparison);
    }
  }

  /** Registers details that should be read only if the enclosing test actually fails. */
  public static void suite(Consumer<Report> details) {
    if (MeasurementObserver.CURRENT.get() instanceof Capture capture) {
      capture.suites.add(details);
    }
  }

  /** A test that has a raw expected metric can pair it with the exact reading that failed. */
  public static void comparedMeasurement(String comparison) {
    if (MeasurementObserver.CURRENT.get() instanceof Capture capture
        && capture.comparedMeasurements.size() < SAMPLE_LIMIT) {
      capture.comparedMeasurements.add(comparison);
    }
  }

  /** The comparator details are relevant when the test reaches a floor without a snapshot mismatch. */
  public static void comparison(Consumer<Report> details) {
    if (MeasurementObserver.CURRENT.get() instanceof Capture capture) {
      capture.comparisons.add(details);
    }
  }

  public static boolean atLeast(String metric, int measured, int expected) {
    if (measured < expected) {
      expectation(metric + " expectedMinimum=" + expected + " measured=" + measured);
    }
    return measured >= expected;
  }

  private static void reportFailure(ExtensionContext context, Throwable failure) {
    Capture capture = context.getStore(NAMESPACE).remove(Capture.class, Capture.class);
    if (capture == null || (capture.widths.isEmpty() && capture.vertical.isEmpty()
        && capture.suites.isEmpty() && capture.comparisons.isEmpty() && capture.expectations.isEmpty())) {
      return;
    }
    String test = context.getRequiredTestClass().getSimpleName() + "#" + context.getRequiredTestMethod().getName();
    try {
      write(test, capture, failure);
    } catch (IOException | RuntimeException e) {
      System.out.println(PREFIX + "test=" + test + " diagnosticError=" + e.getClass().getSimpleName());
    }
  }

  private static synchronized void write(String test, Capture capture, Throwable failure) throws IOException {
    if (file == null) {
      Files.createDirectories(DIRECTORY);
      file = Files.createTempFile(DIRECTORY, "run-", ".log");
    }
    try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(file, StandardOpenOption.APPEND))) {
      Report report = new Report(test, writer);
      report.line("failure=" + failure.getClass().getSimpleName() + " evidence=" + file);
      boolean builtin = capture.widths.keySet().stream().anyMatch(Key::builtIn)
          || capture.vertical.keySet().stream().anyMatch(Key::builtIn);
      boolean jdk = capture.widths.keySet().stream().anyMatch(key -> !key.builtIn())
          || capture.vertical.keySet().stream().anyMatch(key -> !key.builtIn());
      if (jdk || !builtin) {
        report.line(JdkHost.DESCRIPTION);
      }
      if (builtin) {
        report.line(BuiltInHost.DESCRIPTION);
      }
      if (failure instanceof AssertionFailedError assertion && assertion.isExpectedDefined()
          && assertion.isActualDefined() && (assertion.getExpected().getValue() instanceof Number
              || assertion.getExpected().getStringRepresentation().matches("[0-9]+x[0-9]+"))) {
        report.line("asserted expected=" + quoted(assertion.getExpected().getStringRepresentation())
            + " measured=" + quoted(assertion.getActual().getStringRepresentation()));
      }
      for (String expectation : capture.expectations) {
        report.line(expectation);
      }
      for (String comparison : capture.comparedMeasurements) {
        report.line(comparison);
      }
      for (Consumer<Report> suite : capture.suites.isEmpty() ? capture.comparisons : capture.suites) {
        suite.accept(report);
      }
      if (!report.hasDetails() && capture.comparedMeasurements.isEmpty()) {
        Map<Key, Reading> readings = capture.widths.isEmpty() ? capture.vertical : capture.widths;
        for (var entry : readings.entrySet()) {
          Key key = entry.getKey();
          Reading value = entry.getValue();
          report.line(measurement(key.text(), key.font(), value.measurer(),
              key.text() == null ? "unasserted" : Double.toString(value.width())));
        }
      }
      if (writer.checkError()) {
        throw new IOException("font evidence write failed");
      }
    }
  }

  /** One suite summary and the first few details on the console; all supplied details in the module log. */
  public static final class Report {
    private final String prefix;
    private final PrintWriter writer;
    private boolean hasDetails;

    private Report(String test, PrintWriter writer) {
      prefix = PREFIX + "test=" + test + " ";
      this.writer = writer;
    }

    private void line(String value) {
      writer.println(prefix + value);
      System.out.println(prefix + value);
    }

    public void details(String summary, Iterable<String> values) {
      line(summary);
      int count = 0;
      for (String value : values) {
        writer.println(prefix + value);
        if (count++ < DETAIL_LIMIT) {
          System.out.println(prefix + value);
        }
      }
      hasDetails |= count > 0;
    }

    private boolean hasDetails() {
      return hasDetails;
    }
  }

  public static String font(FontSpec font) {
    String style = font.bold() ? (font.italic() ? "bold-italic" : "bold") : (font.italic() ? "italic" : "plain");
    return "family=" + quoted(font.family()) + " style=" + style + " size=" + font.size();
  }

  public static String measurement(String text, FontSpec font, TextMeasurer measurer, String width) {
    return "text=" + (text == null ? "unasserted" : quoted(text)) + " " + font(font)
        + " measured width=" + width + " height=" + measurer.lineHeight(font) + " ascent=" + measurer.ascent(font);
  }

  /** Keep a record on one bounded line, even for markup, control characters or a source with long labels. */
  public static String quoted(String value) {
    int end = value.offsetByCodePoints(0, Math.min(160, value.codePointCount(0, value.length())));
    return "\"" + value.substring(0, end).replace("\\", "\\\\").replace("\"", "\\\"")
        .replaceAll("[\\p{Cs}]", "\uFFFD").replaceAll("[\\p{Cc}\\p{Zl}\\p{Zp}]", " ") + (end < value.length() ? "…" : "") + "\"";
  }

  private static final class JdkHost {
    static final String DESCRIPTION = Host.describe(false);
  }

  private static final class BuiltInHost {
    static final String DESCRIPTION = Host.describe(true);
  }

  private static final class Host {
    // The legacy corpus baseline has no oracleOs. Use the recorded feature reference's oracle tuple (1397).
    // Corpus suites can additionally print the exact recorded scorecard id for their own reference outputs.
    private static final DataValue REFERENCE = readReference();

    private static String describe(boolean builtin) {
      String osDetail = field("os");
      String oracleOs = osDetail.split(" ", 2)[0];
      Map<String, Object> host = HostIdentity.describe(field("version"), oracleOs, osDetail, field("java"),
          field("font_list_hash"), builtin);
      String jdkHash = builtin ? HostIdentity.fontMetricsHash(new JdkTextMeasurer())
          : host.get("fontMetricsHash").toString();
      return "host id=" + host.get("id") + " os=" + quoted(host.get("os").toString())
          + " osVersion=" + host.get("osVersion") + " arch=" + host.get("arch")
          + " javaVendor=" + quoted(host.get("javaVendor").toString()) + " javaVersion=" + host.get("javaVersion")
          + " fontFamiliesHash=" + host.get("fontFamiliesHash") + " fontMetrics=" + host.get("fontMetrics")
          + " fontMetricsHash=" + host.get("fontMetricsHash") + " jdkFontMetricsHash=" + jdkHash
          + " locale=" + Locale.getDefault().toLanguageTag() + " timezone=" + ZoneId.systemDefault()
          + " oracleVersion=" + host.get("oracleVersion") + " oracleOs=" + oracleOs
          + " oracleFontListHash=" + host.get("oracleFontListHash");
    }

    private static DataValue readReference() {
      Path fixture = Path.of("../testdata/features/activity/ACT-01-actions/official/oracle.json");
      try {
        return JsonReader.read(Files.readString(fixture), 1000).orElse(null);
      } catch (IOException e) {
        return null;
      }
    }

    private static String field(String key) {
      if (REFERENCE instanceof DataValue.Obj obj) {
        for (DataValue.Member member : obj.members()) {
          if (key.equals(member.key()) && member.value() instanceof DataValue.Scalar scalar) {
            return scalar.text();
          }
        }
      }
      return "";
    }
  }
}
