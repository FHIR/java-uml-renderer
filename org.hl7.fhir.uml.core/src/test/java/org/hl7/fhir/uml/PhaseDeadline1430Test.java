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
package org.hl7.fhir.uml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.junit.jupiter.api.Test;

class PhaseDeadline1430Test {
  private static final StackWalker STACK = StackWalker.getInstance();
  private static final Limits LIMITS = Limits.defaults().withLayoutBudget(Duration.ofMinutes(1));
  private static final long PAST = Duration.ofMinutes(2).toNanos();
  private static final String FILE = "phase.puml";
  private static final String LONG_TITLE = "title <font =" + "a".repeat(12_000) + "> phase-title";
  private static final String BLOCK_BUDGET = "The layout time budget was exceeded";

  @Test
  void aColdRenderFromAnIncludeResolverUsesItsOwnScope() throws Exception {
    assertEquals(List.of(1, List.of(), 1, List.of(), true), coldRender(false));
  }

  @Test
  void aColdNestedRenderStartsWithTheClockAlreadyAdvanced() throws Exception {
    assertEquals(List.of(0, List.of(Issue.budgetExceeded(FILE, 1).toString()), 1, List.of(), true),
        coldRender(true));
  }

  private Object coldRender(boolean advanceInResolver) throws Exception {
    // The metrics singleton must be unloaded regardless of what other suites have already drawn.
    URL core = UmlRenderer.class.getProtectionDomain().getCodeSource().getLocation();
    URL tests = getClass().getProtectionDomain().getCodeSource().getLocation();
    try (var isolated = new URLClassLoader(new URL[] {core, tests}, ClassLoader.getPlatformClassLoader())) {
      Class<?> test = isolated.loadClass(ColdRender.class.getName());
      return test.getMethod("run", boolean.class).invoke(null, advanceInResolver);
    }
  }

  public static final class ColdRender {
    public static List<Object> run(boolean advanceInResolver) throws ReflectiveOperationException {
      UmlRenderer renderer = UmlRenderer.builder().limits(LIMITS).build();
      var loader = ColdRender.class.getClassLoader();
      var metrics = loader.loadClass("org.hl7.fhir.uml.text.BuiltInTextMeasurer").getDeclaredField("data");
      metrics.setAccessible(true);
      if (metrics.get(null) != null) {
        throw new IllegalStateException("expected a cold metrics cache");
      }
      RenderResult[] nested = new RenderResult[1];
      var spent = new AtomicBoolean();
      RenderRequest request = RenderRequest.of("@startuml\n!include inner\n@enduml\n")
          .sourceName(FILE)
          .includeResolver((from, target) -> {
            if (advanceInResolver) {
              spent.set(true);
            }
            nested[0] = renderer.render(RenderRequest.of("@startuml\nclass Nested\n@enduml\n").builtInFontMetrics(true));
            return IncludeResolver.Result.found(target, "class Outer");
          });
      RenderResult result = LayoutClock.with(() -> {
        if (!advanceInResolver && inside("FontMetricsData", "parseOutlines")) {
          spent.set(true);
        }
        return System.nanoTime() + (spent.get() ? PAST : 0);
      }, () -> renderer.render(request));
      return List.of(result.images().size(), result.issues().stream().map(Issue::toString).toList(),
          nested[0].images().size(), nested[0].issues().stream().map(Issue::toString).toList(), metrics.get(null) != null);
    }
  }

  @Test
  void largeDataBlocksStillPreprocessAfterTheSourceBudgetIsSpent() {
    String json = IntStream.range(0, 2_000).mapToObj(i -> "\"phase-key" + i + "\":" + i)
        .collect(Collectors.joining(",", "{", "}"));
    String yaml = "phase-yaml: " + "x".repeat(5_000);
    String source = "@startuml\nclass First\n@enduml\n@startjson\n" + json + "\n@endjson\n@startyaml\n"
        + yaml + "\n@endyaml\n";
    RenderResult r = expire(() -> inside("ClassRenderer", "render"), RenderRequest.of(source).sourceName(FILE));
    assertEquals(List.of(Issue.budgetExceeded(FILE, 1)), r.issues());
    assertEquals(2, r.images().size());
    assertTrue(r.images().get(0).svg().contains("phase-key1999"));
    assertTrue(r.images().get(1).svg().contains("phase-yaml"));
  }

  @Test
  void smallAndLargeBlocksStartWithTheSameErrorAfterTheBudgetIsSpent() {
    String source = "@startuml\nclass First\n@enduml\n@startuml\nclass Small\n@enduml\n@startuml\n"
        + "note \"" + "x".repeat(10_000) + "\" as Note\n@enduml\n";
    RenderResult r = expire(() -> inside("ClassRenderer", "render"), RenderRequest.of(source).sourceName(FILE));
    assertTrue(r.images().isEmpty());
    assertEquals(List.of(Issue.budgetExceeded(FILE, 1), Issue.budgetExceeded(FILE, 4),
        Issue.budgetExceeded(FILE, 7)), r.issues());
  }

  @Test
  void sequenceDrawingCanOutliveTheBlockDeadline() {
    var offset = new AtomicLong();
    var entered = new AtomicBoolean();
    JdkTextMeasurer base = new JdkTextMeasurer();
    TextMeasurer measurer = new TextMeasurer() {
      @Override
      public double width(String text, FontSpec font) {
        if (text.equals("phase-trigger")) {
          entered.set(true);
          offset.set(Duration.ofSeconds(61).toNanos());
        }
        return base.width(text, font);
      }

      @Override
      public double lineHeight(FontSpec font) {
        return base.lineHeight(font);
      }

      @Override
      public double ascent(FontSpec font) {
        return base.ascent(font);
      }
    };
    RenderResult r = LayoutClock.with(() -> {
      if (inside("SequenceLayout", "deadlineFor")) {
        offset.set(Duration.ofSeconds(45).toNanos());
      }
      return System.nanoTime() + offset.get();
    }, () -> UmlRenderer.builder().limits(LIMITS).textMeasurer(measurer).build().render(request("uml",
        "Alice -> Bob : phase-trigger\n" + LONG_TITLE)));
    assertTrue(entered.get());
    assertImage(r, "phase-title");
  }

  @Test
  void expiredRegexesDuringActivityAndSequenceDrawingUseTheirOwnDiagnostics() {
    for (String body : List.of("start\n:Action;\nstop", "Alice -> Bob : hi")) {
      RenderResult r = expire(() -> inside("FurnitureComposer", "compose") && inRegex(),
          request("uml", body + "\n" + LONG_TITLE));
      assertTrue(r.images().isEmpty());
      assertEquals(List.of(body.startsWith("start")
          ? Issue.error(Issue.Code.TIME_BUDGET_EXCEEDED, FILE, 0, "layout budget exceeded")
          : Issue.budgetExceeded(FILE, 2)), r.issues());
    }
  }

  @Test
  void dataPlacementAndFurnitureSimplifyAfterTheirDeadline() {
    for (String kind : List.of("json", "yaml")) {
      String body = kind.equals("json") ? "{\"phase-key\":{\"child\":7},\"other\":{}}"
          : "phase-key:\n  child: 7\nother: {}";
      RenderResult r = expire(() -> inside("LinkLengthSolver", "cancelCycles"), request(kind, LONG_TITLE + "\n" + body));
      assertImage(r, "phase-key");
      assertTrue(r.images().get(0).svg().contains("&lt;font ="), "the title should fall back to literal text");

      RenderResult cells = expire(() -> inside("DataLayout", "cell") && inRegex(), request(kind,
          kind.equals("json") ? "{\"phase-key\":\"" + LONG_TITLE.substring(6) + "\"}"
              : "phase-key: '" + LONG_TITLE.substring(6) + "'"));
      assertImage(cells, "phase-title");
    }
  }

  @Test
  void macroExpiryAtEitherPollReportsTheMacroLineAndKeepsWarnings() {
    record Case(String body, String poll, int line, boolean regex) {}
    String call = "!procedure bench($arg)\n!endprocedure\nbench($arg=" + "a".repeat(12_000) + ")";
    var cases = List.of(new Case(call, "bind", 6, true),
        new Case("!include source", "spend", 4, false));
    for (Case c : cases) {
      var req = request("uml", "!pragma unknown value\n" + c.body + "\nclass A");
      if (!c.regex()) {
        req = req.includeResolver((from, target) -> IncludeResolver.Result.found("source",
            ("'".repeat(60_000) + "\n").repeat(3)));
      }
      RenderResult r = expire(() -> inside("Preprocessor$Run", c.poll())
          && (c.regex() ? inRegex() : inside("Preprocessor$Run", "include")), req);
      assertTrue(r.images().isEmpty());
      assertEquals(List.of(Issue.warning(FILE, 3, "!pragma unknown is ignored"),
          Issue.error(Issue.Code.TIME_BUDGET_EXCEEDED, FILE, c.line(), "The macros ran for longer than the time budget of PT1M")), r.issues());
    }
  }

  @Test
  void expiryWhileFindingTheArgumentListEndReportsTheProcedureCallLine() {
    // The emitted lines charge steps without reaching the next clock poll. The long argument crosses it.
    String body = "!pragma unknown value\n!procedure bench($arg)\n!endprocedure\n"
        + "note " + "x".repeat(60_000) + "\nnote " + "x".repeat(40_000)
        + "\nbench(" + "a".repeat(40_000) + ")";
    RenderResult r = expire(() -> inside("Preprocessor$Run", "matchParen"), request("uml", body));
    assertTrue(r.images().isEmpty());
    assertEquals(List.of(Issue.warning(FILE, 3, "!pragma unknown is ignored"),
        Issue.error(Issue.Code.TIME_BUDGET_EXCEEDED, FILE, 8, "The macros ran for longer than the time budget of PT1M")), r.issues());
  }

  @Test
  void topLevelPreprocessingExpiryReportsTheOpeningLineAndKeepsWarnings() {
    String body = "!pragma unknown value\n!procedure bench(" + "a".repeat(12_000)
        + ")\n!endprocedure\nclass A";
    RenderResult r = expire(() -> inside("Preprocessor$Run", "defineMacro") && inRegex(), request("uml", body));
    assertTrue(r.images().isEmpty());
    assertEquals(List.of(Issue.warning(FILE, 3, "!pragma unknown is ignored"), Issue.budgetExceeded(FILE, 2)),
        r.issues());
  }

  @Test
  void treeExpiryKeepsTheOpeningLineAndPreprocessingWarnings() {
    for (String kind : List.of("mindmap", "wbs")) {
      RenderResult r = expire(() -> inside("TreeRenderer", "render") && inRegex(),
          request(kind, "!pragma unknown value\n* root\n" + LONG_TITLE));
      assertTrue(r.images().isEmpty());
      assertEquals(List.of(Issue.warning(FILE, 3, "!pragma unknown is ignored"), Issue.budgetExceeded(FILE, 2)),
          r.issues());
    }
  }

  private static boolean inside(String type, String method) {
    return STACK.walk(frames -> frames.anyMatch(f -> f.getClassName().endsWith("." + type)
        && f.getMethodName().equals(method)));
  }

  private static boolean inRegex() {
    return inside("Regex$Checked", "charAt");
  }

  private static RenderRequest request(String kind, String body) {
    return RenderRequest.of("\n@start" + kind + "\n" + body + "\n@end" + kind + "\n").sourceName(FILE);
  }

  private static RenderResult expire(BooleanSupplier trigger, RenderRequest request) {
    var expired = new AtomicBoolean();
    RenderResult result = LayoutClock.with(() -> {
      if (!expired.get() && trigger.getAsBoolean()) {
        expired.set(true);
      }
      return System.nanoTime() + (expired.get() ? PAST : 0);
    }, () -> UmlRenderer.builder().limits(LIMITS).build().render(request));
    assertTrue(expired.get(), "the requested phase never checked the clock");
    return result;
  }

  private static void assertImage(RenderResult result, String text) {
    assertEquals(List.of(), result.issues());
    assertEquals(1, result.images().size());
    assertTrue(result.images().get(0).svg().contains(text));
  }
}
