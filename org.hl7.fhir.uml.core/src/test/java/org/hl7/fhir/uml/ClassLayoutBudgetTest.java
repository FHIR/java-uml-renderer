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

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.hl7.fhir.uml.graph.clazz.ClassParseResult;
import org.hl7.fhir.uml.graph.clazz.ClassParser;
import org.hl7.fhir.uml.graph.clazz.ClassRenderer;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.junit.jupiter.api.Test;

/**
 * A class or object diagram drawn directly that exceeds its layout budget fails with the class fallback's budget error and
 * no image (owner decision 1392 item 3, decision 1394); within the budget nothing changes.
 */
class ClassLayoutBudgetTest {

  private static final String BUDGET = "The layout time budget was exceeded";

  /**
   * A measurer that, on the first width of a text holding {@code slowOn}, records that it was reached and waits: for
   * {@code ms}, or until the instant set by {@link #wakeAt} ({@link System#nanoTime()} scale); then, when {@code fail},
   * it throws. Every other width is the JDK measurer's.
   */
  private static final class Gate implements TextMeasurer {
    private final TextMeasurer jdk = new JdkTextMeasurer();
    private final String slowOn;
    private final long ms;
    private final boolean fail;
    private long wakeAt;
    private volatile boolean reached;

    Gate(String slowOn, long ms, boolean fail) {
      this.slowOn = slowOn;
      this.ms = ms;
      this.fail = fail;
    }

    /** Waits until {@code nanos} instead of for a fixed time. */
    Gate wakeAt(long nanos) {
      this.wakeAt = nanos;
      return this;
    }

    boolean reached() {
      return reached;
    }

    @Override
    public double width(String text, FontSpec font) {
      if (text.contains(slowOn) && !reached) {
        reached = true;
        long until = wakeAt != 0 ? wakeAt : System.nanoTime() + ms * 1_000_000;
        for (long left = until - System.nanoTime(); left > 0; left = until - System.nanoTime()) {
          try {
            Thread.sleep(Math.max(1, left / 1_000_000));
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            break;
          }
        }
        if (fail) {
          throw new IllegalStateException("the measurer gave up");
        }
      }
      return jdk.width(text, font);
    }

    @Override
    public double lineHeight(FontSpec font) {
      return jdk.lineHeight(font);
    }

    @Override
    public double ascent(FontSpec font) {
      return jdk.ascent(font);
    }
  }

  /** A gate that waits {@code ms} on the first text holding {@code slowOn}. */
  private static Gate slowOn(String slowOn, long ms) {
    return new Gate(slowOn, ms, false);
  }

  /** A fast measurer of fixed advance, so a large diagram's boxes are measured in no time and its layout is the cost. */
  private static final TextMeasurer FIXED = new TextMeasurer() {
    @Override
    public double width(String text, FontSpec font) {
      return text.length() * font.size() * 0.6;
    }

    @Override
    public double lineHeight(FontSpec font) {
      return font.size() * 1.2;
    }

    @Override
    public double ascent(FontSpec font) {
      return font.size();
    }
  };

  private static RenderResult render(String body, Limits lim, TextMeasurer m) {
    return UmlRenderer.builder().limits(lim).textMeasurer(m).build()
        .render(RenderRequest.of("@startuml\n" + body + "@enduml\n").sourceName("f.puml"));
  }

  private static Limits budget(long ms) {
    return Limits.defaults().withLayoutBudget(Duration.ofMillis(ms));
  }

  /** Loads the classes and fonts first, so a 100 ms budget is spent where the test means it to be. */
  private static void warmUp() {
    for (String body : List.of("class A\nA --> B\ntitle T\n", "object A\nobject B\nA --> B\ntitle T\n",
        "class C0 {\n|x|\n}\nC0 --> B\ntitle T\n")) {
      render(body, budget(10_000), new JdkTextMeasurer());
    }
  }

  /**
   * A large diagram whose layout cannot finish in 150 ms: the budget error at the block's first line, and nothing else
   * (the drawing's own warnings go with the drawing). Before, the error was at line 0 when the scene's polling caught
   * the deadline, and a layout that ran out of time was drawn simplified when nothing polled after it.
   */
  @Test
  void aDirectClassDiagramWhoseLayoutRunsOutOfTimeFailsWithNoImage() {
    Random rnd = new Random(1394);
    StringBuilder b = new StringBuilder();
    int n = 2_000;
    for (int i = 0; i < n; i++) {
      b.append("class C").append(i).append('\n');
    }
    for (int i = 0; i < 3 * n; i++) {
      b.append('C').append(rnd.nextInt(n)).append(" --> C").append(rnd.nextInt(n)).append('\n');
    }
    long t0 = System.nanoTime();
    RenderResult r = render(b.toString(), budget(150), FIXED);
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
    assertTrue(ms < 10_000, "took " + ms + " ms");
  }

  /**
   * The deadline passes after the layout, while the title is measured (the gate is reached, then waits past the 300 ms
   * budget): the drawing finished after the deadline is not returned (it was before).
   */
  @Test
  void aClassDrawingFinishedAfterTheDeadlineIsNotReturned() {
    warmUp();
    Gate m = slowOn("SLOW", 400);
    RenderResult r = render("class A\nclass B\nA --> B\ntitle SLOW\n", budget(300), m);
    assertTrue(m.reached(), "the title was not measured: the budget ran out earlier");
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
  }

  /** Object diagrams share the class scene: the same contract. */
  @Test
  void anObjectDiagramOverItsBudgetFailsTheSameWay() {
    warmUp();
    Gate m = slowOn("SLOW", 400);
    RenderResult r = render("object A\nobject B\nA --> B\ntitle SLOW\n", budget(300), m);
    assertTrue(m.reached(), "the title was not measured: the budget ran out earlier");
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
  }

  /** The direct path's issue is the fallback's: same severity, file, line and message. */
  @Test
  void theDirectAndTheFallbackBudgetErrorsAreTheSame() {
    warmUp();
    Gate dm = slowOn("SLOW", 400);
    RenderResult direct = render("class C0\nC0 --> B\ntitle SLOW\n", budget(300), dm);
    // a block the activity parser rejects (a swimlane-like line in a class body) is drawn by the class fallback
    Gate fm = slowOn("SLOW", 400);
    RenderResult fallback = render("class C0 {\n|x|\n}\nC0 --> B\ntitle SLOW\n", budget(300), fm);
    assertTrue(dm.reached() && fm.reached(), "the title was not measured: the budget ran out earlier");
    assertTrue(direct.images().isEmpty() && fallback.images().isEmpty());
    assertEquals(fallback.issues(), direct.issues());
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), direct.issues());
  }

  /**
   * The direct path ends at the block's absolute deadline, as the fallback does: the time spent before the scene starts
   * (here the probes and the replay of 60,000 skinparam lines) counts. The title is measured inside the budget and
   * finishes 20 ms after the block's end; before, the scene counted the budget afresh from its own start and returned
   * the image.
   */
  @Test
  void theTimeBeforeTheSceneCountsAgainstTheBudget() {
    warmUp();
    StringBuilder b = new StringBuilder("class A\nclass B\nA --> B\ntitle SLOW\n");
    for (int i = 0; i < 60_000; i++) {
      b.append("skinparam classFontSize 12\n");
    }
    long ms = 2_000;
    long t0 = System.nanoTime();
    // the block starts after t0, so its deadline is no earlier than t0 + budget
    Gate m = slowOn("SLOW", 0).wakeAt(t0 + (ms + 20) * 1_000_000);
    RenderResult r = render(b.toString(), budget(ms).withMaxSourceChars(4 << 20), m);
    assertTrue(m.reached(), "the title was not measured: the budget ran out earlier " + r.issues());
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
  }

  /**
   * A failure once the deadline has passed (a measurer that gives up after waiting past it) is the budget error on both
   * paths; the direct path reported an internal error before.
   */
  @Test
  void aFailureAfterTheDeadlineIsTheBudgetError() {
    warmUp();
    Gate dm = new Gate("SLOW", 400, true);
    RenderResult direct = render("class C0\nC0 --> B\ntitle SLOW\n", budget(300), dm);
    Gate fm = new Gate("SLOW", 400, true);
    RenderResult fallback = render("class C0 {\n|x|\n}\nC0 --> B\ntitle SLOW\n", budget(300), fm);
    Gate om = new Gate("SLOW", 400, true);
    RenderResult object = render("object A\nobject B\nA --> B\ntitle SLOW\n", budget(300), om);
    assertTrue(dm.reached() && fm.reached() && om.reached(), "the title was not measured: the budget ran out earlier");
    for (RenderResult r : List.of(direct, fallback, object)) {
      assertTrue(r.images().isEmpty(), "an image came back");
      assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
    }
  }

  /** Within the budget a measurer failure is still the internal error it was. */
  @Test
  void aFailureWithinTheBudgetIsStillAnInternalError() {
    RenderResult r = render("class C0\nC0 --> B\ntitle SLOW\n", budget(10_000), new Gate("SLOW", 0, true));
    assertTrue(r.images().isEmpty());
    assertEquals(1, r.issues().size(), r.issues().toString());
    assertTrue(r.issues().get(0).message().startsWith("internal error while drawing the class diagram"),
        r.issues().toString());
  }

  /**
   * The renderer draws within the deadline it is given, not a budget counted from its own start: a deadline already
   * passed is the budget error even with a large budget in the limits.
   */
  @Test
  void theRendererKeepsTheDeadlineItIsGiven() {
    ClassParseResult c = ClassParser.parse(List.of(new SourceLine("class A", "f.puml", 1)), "f.puml", Map.of(),
        Limits.defaults());
    ClassRenderer.Result r = ClassRenderer.render(c.diagram().orElseThrow(), null, budget(60_000), FIXED,
        System.nanoTime() - 1);
    assertEquals("", r.svg());
    assertEquals(List.of(Issue.error("", 0, BUDGET)), r.issues());
    ClassRenderer.Result ok = ClassRenderer.render(c.diagram().orElseThrow(), null, budget(60_000), FIXED,
        System.nanoTime() + 60_000_000_000L);
    assertTrue(ok.svg().startsWith("<"), ok.issues().toString());
  }

  /**
   * Issues reported before the renderer runs stay with the budget error, on both paths: here the preprocessor's
   * warning for an unknown pragma. The renderer's own warnings go with the drawing.
   */
  @Test
  void issuesFromBeforeTheRendererStayWithTheBudgetError() {
    warmUp();
    Gate dm = slowOn("SLOW", 400);
    RenderResult direct = render("!pragma zzz\nclass C0\nC0 --> B\ntitle SLOW\n", budget(300), dm);
    Gate fm = slowOn("SLOW", 400);
    RenderResult fallback = render("!pragma zzz\nclass C0 {\n|x|\n}\nC0 --> B\ntitle SLOW\n", budget(300), fm);
    assertTrue(dm.reached() && fm.reached(), "the title was not measured: the budget ran out earlier");
    List<Issue> expected = List.of(Issue.warning("f.puml", 2, "!pragma zzz is ignored"),
        Issue.error("f.puml", 1, BUDGET));
    assertEquals(expected, direct.issues());
    assertEquals(expected, fallback.issues());
  }

  /** Within the budget the same diagrams draw as before: one image and no error. */
  @Test
  void withinTheBudgetTheDiagramsStillDraw() {
    for (String body : List.of("class A\nclass B\nA --> B\ntitle SLOW\n", "object A\nobject B\nA --> B\ntitle SLOW\n",
        "class C0 {\n|x|\n}\nC0 --> B\ntitle SLOW\n")) {
      RenderResult r = render(body, budget(5_000), slowOn("SLOW", 1));
      assertEquals(1, r.images().size(), body);
      assertTrue(r.issues().stream().noneMatch(Issue::isError), r.issues().toString());
    }
  }

  /** The second block of a source gets what the first left (the budget is for the whole source): its error is at its own line. */
  @Test
  void aLaterBlockReportsAtItsOwnFirstLine() {
    warmUp();
    Gate m = slowOn("SLOW", 400);
    RenderResult r = UmlRenderer.builder().limits(budget(300)).textMeasurer(m).build()
        .render(RenderRequest.of("@startuml\nclass A\n@enduml\n@startuml\nclass B\ntitle SLOW\n@enduml\n")
            .sourceName("f.puml"));
    assertTrue(m.reached(), "the title was not measured: the budget ran out earlier");
    assertEquals(1, r.images().size());
    assertEquals(List.of(Issue.error("f.puml", 4, BUDGET)), r.issues());
  }

  /**
   * 40,000 flat links from one class: with the parse linear the layout is reached, and the nesting levels of the flat arcs
   * (quadratic, unpolled) took 31 s whatever the budget. They poll the deadline now, so the render stops near its budget.
   */
  @Test
  void manyFlatLinksStopNearTheBudget() {
    StringBuilder b = new StringBuilder("class A\n");
    for (int i = 0; i < 40_000; i++) {
      b.append("A -right-> B").append(i).append('\n');
    }
    // a budget the ranking fits in, so the deadline passes inside the flat-arc levels (a shorter one stops earlier)
    Limits lim = budget(3_000).withMaxElements(1_000_000).withMaxSourceChars(8 << 20);
    long t0 = System.nanoTime();
    RenderResult r = render(b.toString(), lim, FIXED);
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
    assertTrue(ms < 12_000, "took " + ms + " ms");
  }
}
