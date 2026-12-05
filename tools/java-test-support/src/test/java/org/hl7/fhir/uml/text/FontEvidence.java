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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import org.hl7.fhir.uml.conformance.compare.HostIdentity;
import org.hl7.fhir.uml.data.DataValue;
import org.hl7.fhir.uml.data.JsonReader;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.DynamicTestInvocationContext;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.platform.engine.UniqueId;
import org.opentest4j.AssertionFailedError;
import org.opentest4j.TestAbortedException;

/** Failure-only reporting in the test worker, while Surefire can still capture the test's console output. */
public final class FontEvidence implements BeforeEachCallback, AfterEachCallback, InvocationInterceptor {
  private static final int SAMPLE_LIMIT = 12;
  private static final int DETAIL_LIMIT = 3;
  private static final String PREFIX = "FONT-EVIDENCE ";
  private static final Output DEFAULT_OUTPUT = new Output(Path.of("target", "font-evidence"), Host::describe);
  private final Output output;

  public FontEvidence() {
    output = DEFAULT_OUTPUT;
  }

  FontEvidence(Path directory, Function<Boolean, String> hostProbe) {
    output = new Output(directory, hostProbe);
  }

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
    MeasurementObserver.CURRENT.set(new Capture());
  }

  @Override
  public void afterEach(ExtensionContext context) {
    MeasurementObserver observer = MeasurementObserver.CURRENT.get();
    MeasurementObserver.CURRENT.remove();
    if (observer instanceof Capture capture) {
      context.getExecutionException().ifPresent(failure -> reportFailure(context, capture, failure));
    }
  }

  @Override
  public void interceptDynamicTest(Invocation<Void> invocation, DynamicTestInvocationContext dynamic,
      ExtensionContext context) throws Throwable {
    Capture capture = new Capture();
    MeasurementObserver previous = MeasurementObserver.CURRENT.get();
    MeasurementObserver.CURRENT.set(capture);
    try {
      invocation.proceed();
    } catch (Throwable failure) {
      restore(previous);
      reportFailure(context, capture, failure);
      throw failure;
    } finally {
      restore(previous);
    }
  }

  private static void restore(MeasurementObserver previous) {
    if (previous == null) {
      MeasurementObserver.CURRENT.remove();
    } else {
      MeasurementObserver.CURRENT.set(previous);
    }
  }

  /** Take a bounded sample on the thread that performs an explicitly submitted rendering. */
  public static <T> Sample<T> sample(Supplier<T> render) {
    Capture capture = new Capture();
    MeasurementObserver previous = MeasurementObserver.CURRENT.get();
    MeasurementObserver.CURRENT.set(capture);
    try {
      return new Sample<>(render.get(), capture);
    } finally {
      restore(previous);
    }
  }

  public static final class Sample<T> {
    private final T result;
    private final Capture capture;

    private Sample(T result, Capture capture) {
      this.result = result;
      this.capture = capture;
    }

    public T result() {
      return result;
    }

    /** Format on the rendering thread, before returning the diagnostic to the assertion. */
    public List<String> measurementsAgainst(Sample<?> other, boolean expected) {
      try {
        return capture.widths.entrySet().stream()
            .sorted(Comparator.comparing(entry -> sameWidth(entry, other)))
            .limit(SAMPLE_LIMIT / 2)
            .map(entry -> reading(entry.getKey(), entry.getValue(), expected)).toList();
      } catch (Throwable problem) {
        return List.of(diagnostic("sample", problem));
      }
    }

    private static boolean sameWidth(Map.Entry<Key, Reading> entry, Sample<?> other) {
      Reading match = other.capture.widths.get(entry.getKey());
      return match != null && Double.compare(entry.getValue().width(), match.width()) == 0;
    }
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

  private void reportFailure(ExtensionContext context, Capture capture, Throwable failure) {
    if (failure instanceof TestAbortedException || (capture.widths.isEmpty() && capture.vertical.isEmpty()
        && capture.suites.isEmpty() && capture.comparisons.isEmpty() && capture.expectations.isEmpty()
        && capture.comparedMeasurements.isEmpty())) {
      return;
    }
    String test = "unknown";
    try {
      test = testLabel(context);
      output.write(test, capture, failure);
    } catch (Throwable problem) {
      System.out.println(PREFIX + "test=" + test + " " + diagnostic("report", problem));
    }
  }

  private static String testLabel(ExtensionContext context) {
    UniqueId id = UniqueId.parse(context.getUniqueId());
    String name = context.getTestClass().map(Class::getSimpleName).orElseGet(() -> {
      // Jupiter's dynamic leaf context omits the method and class; the factory's descriptor is in its id.
      String qualified = id.getSegments().stream()
          .filter(segment -> segment.getType().equals("class") || segment.getType().equals("nested-class"))
          .map(UniqueId.Segment::getValue).reduce((first, last) -> last).orElse("unknown");
      return qualified.substring(qualified.lastIndexOf('.') + 1);
    });
    String method = context.getTestMethod().map(java.lang.reflect.Method::getName).orElseGet(() ->
        id.getSegments().stream().filter(segment -> segment.getType().equals("test-factory"))
            .map(segment -> segment.getValue().split("\\(", 2)[0]).findFirst().orElse("dynamic"));
    var invocation = id.getLastSegment();
    return name + "#" + method
        + (invocation.getType().equals("test-template-invocation") || invocation.getType().equals("dynamic-test")
            ? " invocation=" + quoted(invocation.getValue()) : "");
  }

  private static String diagnostic(String stage, Throwable problem) {
    if (problem instanceof VirtualMachineError fatal) {
      throw fatal;
    }
    return "diagnosticError=" + problem.getClass().getSimpleName() + " stage=" + stage;
  }

  private static String reading(Key key, Reading value, boolean expected) {
    return measurement(key.text(), key.font(), value.measurer(),
        key.text() == null ? "unasserted" : Double.toString(value.width()), expected ? "expected" : "measured");
  }

  private static final class Output {
    final Path directory;
    final Function<Boolean, String> hostProbe;
    final Map<Boolean, String> hostReferences = new LinkedHashMap<>();
    Path file;

    Output(Path directory, Function<Boolean, String> hostProbe) {
      this.directory = directory;
      this.hostProbe = hostProbe;
    }

    synchronized void write(String test, Capture capture, Throwable failure) {
      PrintWriter writer = null;
      String fileStatus;
      try {
        if (file == null) {
          Files.createDirectories(directory);
          file = Files.createTempFile(directory, "run-", ".log");
        }
        writer = new PrintWriter(Files.newBufferedWriter(file, StandardOpenOption.APPEND));
        fileStatus = "evidence=" + file;
      } catch (Throwable problem) {
        fileStatus = "evidence=unavailable " + diagnostic("file-open", problem);
      }
      try (PrintWriter close = writer) {
        Report report = new Report(test, writer);
        report.line("failure=" + failure.getClass().getSimpleName() + " " + fileStatus);
        boolean builtin = capture.widths.keySet().stream().anyMatch(Key::builtIn)
            || capture.vertical.keySet().stream().anyMatch(Key::builtIn);
        boolean jdk = capture.widths.keySet().stream().anyMatch(key -> !key.builtIn())
            || capture.vertical.keySet().stream().anyMatch(key -> !key.builtIn());
        if (jdk || !builtin) {
          host(report, false);
        }
        if (builtin) {
          host(report, true);
        }
        if (failure instanceof AssertionFailedError assertion && assertion.isExpectedDefined()
            && assertion.isActualDefined() && (assertion.getExpected().getValue() instanceof Number
                || assertion.getExpected().getStringRepresentation().matches("[0-9]+x[0-9]+"))) {
          report.line("asserted expected=" + quoted(assertion.getExpected().getStringRepresentation())
              + " measured=" + quoted(assertion.getActual().getStringRepresentation()));
        }
        capture.expectations.forEach(report::line);
        capture.comparedMeasurements.forEach(report::line);
        for (Consumer<Report> suite : capture.suites.isEmpty() ? capture.comparisons : capture.suites) {
          try {
            suite.accept(report);
          } catch (Throwable problem) {
            report.line(diagnostic("suite", problem));
          }
        }
        if (!report.hasDetails && capture.comparedMeasurements.isEmpty()) {
          Map<Key, Reading> readings = capture.widths.isEmpty() ? capture.vertical : capture.widths;
          for (var entry : readings.entrySet()) {
            try {
              report.line(reading(entry.getKey(), entry.getValue(), false));
            } catch (Throwable problem) {
              report.line(diagnostic("measurement", problem));
            }
          }
        }
        if (writer != null && writer.checkError()) {
          report.console("evidence=incomplete diagnosticError=IOException stage=file-write");
        }
      }
    }

    private void host(Report report, boolean builtin) {
      String ref = hostReferences.get(builtin);
      if (ref != null) {
        report.line(ref);
        return;
      }
      try {
        String description = hostProbe.apply(builtin);
        report.line(description);
        hostReferences.put(builtin, description.split(" ", 3)[1].replace("id=", "hostRef="));
      } catch (Throwable problem) {
        report.line(diagnostic("host", problem));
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

    private void console(String value) {
      System.out.println(prefix + value);
    }

    private void file(String value) {
      if (writer != null) {
        writer.println(prefix + value);
      }
    }

    private void line(String value) {
      file(value);
      console(value);
    }

    public void details(String summary, Iterable<String> values) {
      line(summary);
      var entries = values.iterator();
      int count = 0;
      while ((writer != null || count < DETAIL_LIMIT) && entries.hasNext()) {
        String value = entries.next();
        file(value);
        if (count++ < DETAIL_LIMIT) {
          console(value);
        }
      }
      hasDetails |= count > 0;
    }
  }

  public static String font(FontSpec font) {
    String style = font.bold() ? (font.italic() ? "bold-italic" : "bold") : (font.italic() ? "italic" : "plain");
    return "family=" + quoted(font.family()) + " style=" + style + " size=" + font.size();
  }

  public static String measurement(String text, FontSpec font, TextMeasurer measurer, String width) {
    return measurement(text, font, measurer, width, "measured");
  }

  private static String measurement(String text, FontSpec font, TextMeasurer measurer, String width, String side) {
    return "text=" + (text == null ? "unasserted" : quoted(text)) + " " + font(font)
        + " " + side + " width=" + width + " height=" + measurer.lineHeight(font) + " ascent=" + measurer.ascent(font);
  }

  /** Keep a record on one bounded line, even for markup, control characters or a source with long labels. */
  public static String quoted(String value) {
    int end = value.offsetByCodePoints(0, Math.min(160, value.codePointCount(0, value.length())));
    return "\"" + value.substring(0, end).replace("\\", "\\\\").replace("\"", "\\\"")
        .replaceAll("[\\p{Cs}]", "\uFFFD").replaceAll("[\\p{Cc}\\p{Zl}\\p{Zp}]", " ") + (end < value.length() ? "…" : "") + "\"";
  }

  /** Whether a stored SVG carries the reference font environment used by the nominal metric spec. */
  public static boolean isReferenceFontList(String hash) {
    return !hash.isEmpty() && hash.equals(Host.field("font_list_hash"));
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
