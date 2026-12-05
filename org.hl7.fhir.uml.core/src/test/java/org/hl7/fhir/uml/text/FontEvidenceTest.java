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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.TestAbortedException;
import org.junit.jupiter.api.Test;

class FontEvidenceTest {
  @TempDir Path directory;
  private final FontSpec font = FontSpec.of(13);

  @Test
  void passingAndAbortedTestsAreQuiet() {
    Path artifact = directory.resolve("unused");
    FontEvidence extension = extension(artifact);
    String log = console(() -> {
      for (ExtensionContext context : List.of(context(null), context(new TestAbortedException("skip")))) {
        extension.beforeEach(context);
        new JdkTextMeasurer().width("hello", font);
        extension.afterEach(context);
      }
    });
    assertEquals("", log);
    assertFalse(Files.exists(artifact));
  }

  @Test
  void capsConsoleDetailsAndKeepsTheFullFile() throws Exception {
    FontEvidence extension = extension(directory);
    String log = console(() -> {
      ExtensionContext context = context(new AssertionError("original"));
      for (int i = 0; i < 2; i++) {
        extension.beforeEach(context);
        FontEvidence.suite(report -> report.details("suite=example", List.of("image=1", "image=2", "image=3", "image=4")));
        extension.afterEach(context);
      }
    });
    assertEquals(6, log.lines().filter(line -> line.contains(" image=")).count());
    assertEquals(1, log.lines().filter(line -> line.contains(" host id=fixture")).count());
    assertTrue(log.contains("hostRef=fixture"));
    assertTrue(log.contains("invocation="));
    assertFalse(log.contains("image=4"));
    try (var files = Files.list(directory)) {
      String artifact = Files.readString(files.findFirst().orElseThrow());
      assertEquals(8, artifact.lines().filter(line -> line.contains(" image=")).count());
    }
  }

  @Test
  void reportsMeasurementsWhenBothTheArtifactAndHostProbeFail() throws Exception {
    Path blocked = Files.writeString(directory.resolve("font-evidence"), "regular file");
    FontEvidence extension = new FontEvidence(blocked, mode -> {
      throw new ExceptionInInitializerError("host probe unavailable");
    });
    String log = console(() -> {
      ExtensionContext context = context(new AssertionError("original"));
      extension.beforeEach(context);
      new JdkTextMeasurer().width("hello", font);
      extension.afterEach(context);
    });
    assertTrue(log.contains("evidence=unavailable diagnosticError=FileAlreadyExistsException stage=file-open"), log);
    assertTrue(log.contains("diagnosticError=ExceptionInInitializerError stage=host"), log);
    assertTrue(log.contains("text=\"hello\"") && log.contains("measured width="), log);
    assertEquals("regular file", Files.readString(blocked));
  }

  @Test
  void reportsTheObservedHeightRatherThanTheProbeReading() {
    FontEvidence extension = extension(directory);
    var measurer = new JdkTextMeasurer();
    var failure = assertThrows(org.opentest4j.AssertionFailedError.class, () -> assertEquals(16.0, 99.0));
    String log = console(() -> {
      ExtensionContext context = context(failure);
      extension.beforeEach(context);
      MeasurementObserver.vertical(measurer, font, MeasurementObserver.Metric.HEIGHT, 99.0);
      extension.afterEach(context);
    });
    assertTrue(log.contains("width=notMeasured(reason: test measured vertical metrics only)"), log);
    assertTrue(log.contains("height=99.0 (observed)"), log);
    assertTrue(log.contains("ascent=" + measurer.ascent(font) + " (remeasured)"), log);
  }

  @Test
  void retainsDistinctObservedAscentAndHeightValuesAlongsideWidths() {
    FontEvidence extension = extension(directory);
    var measurer = new JdkTextMeasurer();
    String log = console(() -> {
      ExtensionContext context = context(new AssertionError("original"));
      extension.beforeEach(context);
      measurer.width("hello", font);
      MeasurementObserver.vertical(measurer, font, MeasurementObserver.Metric.HEIGHT, 99);
      MeasurementObserver.vertical(measurer, font, MeasurementObserver.Metric.ASCENT, 61);
      MeasurementObserver.vertical(measurer, font, MeasurementObserver.Metric.HEIGHT, 98);
      extension.afterEach(context);
    });
    assertTrue(log.contains("height=[99.0, 98.0] (observed) ascent=61.0 (observed)"), log);
  }

  @Test
  void dynamicFailureReportingKeepsDiagnosticReadsOutOfTheOuterCapture() {
    FontEvidence extension = extension(directory);
    var measurer = new JdkTextMeasurer();
    var outerReads = new java.util.concurrent.atomic.AtomicInteger();
    MeasurementObserver previous = MeasurementObserver.CURRENT.get();
    MeasurementObserver outer = (m, text, f, metric, value) -> outerReads.incrementAndGet();
    MeasurementObserver.CURRENT.set(outer);
    try {
      String log = console(() -> assertThrows(AssertionError.class,
          () -> extension.interceptDynamicTest(() -> {
            measurer.width("hello", font);
            throw new AssertionError("original");
          }, null, context(null, true))));
      assertTrue(log.contains(" (remeasured)"), log);
      assertEquals(0, outerReads.get());
      assertSame(outer, MeasurementObserver.CURRENT.get());
    } finally {
      MeasurementObserver.CURRENT.set(previous);
    }
  }

  @Test
  void dynamicTestRethrowsTheExactFailureAndReportsItsGeometry() {
    FontEvidence extension = extension(directory);
    AssertionError original = new AssertionError("original");
    String log = console(() -> {
      AssertionError raised = assertThrows(AssertionError.class,
          () -> extension.interceptDynamicTest(() -> {
            new JdkTextMeasurer().width("hello", font);
            assertFalse(FontGeometryEvidence.contains("<svg><rect x=\"41\"/><rect x=\"5\"/></svg>",
                "<rect x=\"40\""));
            assertFalse(FontEvidence.atLeast("T2", 188, 189));
            assertTrue(FontEvidence.atLeast("T2", 189, 189));
            throw original;
          }, null, context(null, true)));
      assertSame(original, raised);
    });
    assertTrue(log.contains("test=FontEvidenceTest#factory invocation=\"#1\" display=\"geometry example\""), log);
    assertTrue(log.contains("measured candidate=\"<rect x=\\\"41\\\">\""), log);
    assertTrue(log.contains("T2 expectedMinimum=189 measured=188"), log);
    assertFalse(log.contains("measured=189"));
  }

  @Test
  void returnsTheMeasurementFromTheThreadThatSampledIt() throws Exception {
    var font = FontSpec.of(13);
    var reference = FontEvidence.sample(() -> MeasurementObserver.width(new JdkTextMeasurer(), "hello", font, 30.8));
    var task = new java.util.concurrent.FutureTask<>(() -> {
      var sampled = FontEvidence.sample(() -> MeasurementObserver.width(new JdkTextMeasurer(), "hello", font, 110.8));
      assertTrue(sampled.measurementsAgainst(reference, false).get(0).contains("measured width=110.8"));
      return sampled;
    });
    new Thread(task).start();
    assertTrue(reference.measurementsAgainst(task.get(), true).get(0).contains("expected width=30.8"));
  }

  private static FontEvidence extension(Path path) {
    return new FontEvidence(path, mode -> "host id=fixture fontMetrics=jdk");
  }

  private static ExtensionContext context(Throwable failure) {
    return context(failure, false);
  }

  private static ExtensionContext context(Throwable failure, boolean dynamic) {
    return (ExtensionContext) Proxy.newProxyInstance(ExtensionContext.class.getClassLoader(),
        new Class<?>[] {ExtensionContext.class}, (proxy, method, args) -> switch (method.getName()) {
          case "getTestClass" -> dynamic ? Optional.empty() : Optional.of(FontEvidenceTest.class);
          case "getTestMethod" -> dynamic ? Optional.empty()
              : Optional.of(FontEvidenceTest.class.getDeclaredMethod("passingAndAbortedTestsAreQuiet"));
          case "getUniqueId" -> dynamic
              ? "[engine:junit-jupiter]/[class:org.hl7.fhir.uml.text.FontEvidenceTest]/[test-factory:factory()]/[dynamic-test:#1]"
              : "[engine:junit-jupiter]/[test-template-invocation:#2]";
          case "getExecutionException" -> Optional.ofNullable(failure);
          case "getDisplayName" -> "geometry example";
          default -> throw new UnsupportedOperationException(method.getName());
        });
  }

  private static String console(Runnable action) {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    PrintStream previous = System.out;
    try (PrintStream capture = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
      System.setOut(capture);
      action.run();
    } finally {
      System.setOut(previous);
    }
    return bytes.toString(StandardCharsets.UTF_8);
  }

  @Test
  void keepsUnpairedSurrogatesAndNewlinesFromBreakingTheEvidenceFile() {
    String label = "line 1\nline 2 \uD800 \uD83D\uDE00";
    String quoted = FontEvidence.quoted(label);
    assertEquals("\"line 1 line 2 \uFFFD \uD83D\uDE00\"", quoted);
    assertEquals(quoted, new String(quoted.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8));
  }
}
