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
import java.util.function.LongSupplier;
import org.hl7.fhir.uml.graph.clazz.ClassParseResult;
import org.hl7.fhir.uml.graph.clazz.ClassParser;
import org.hl7.fhir.uml.graph.clazz.ClassRenderer;
import org.hl7.fhir.uml.graph.object.ObjectParseResult;
import org.hl7.fhir.uml.graph.object.ObjectParser;
import org.hl7.fhir.uml.graph.object.ObjectRenderer;
import org.hl7.fhir.uml.layout.LayoutClock;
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

  /** Long enough that the machine's speed never decides a test: expiry comes from the {@link TestClock}. */
  private static final long BUDGET_MS = 60_000;
  private static final long BUDGET_NS = BUDGET_MS * 1_000_000;

  /**
   * The layout clock of a test ({@link LayoutClock}): {@link System#nanoTime()} plus an offset the test controls. The
   * offset grows by {@code onFirstRead} at the first read, by {@code step} after every read, and by {@link #advance}.
   */
  private static final class TestClock implements LongSupplier {
    private final long onFirstRead;
    private final long step;
    private long offset;
    private int reads;

    TestClock(long onFirstRead, long step) {
      this.onFirstRead = onFirstRead;
      this.step = step;
    }

    /** A clock that moves only when advanced. */
    static TestClock still() {
      return new TestClock(0, 0);
    }

    void advance(long nanos) {
      offset += nanos;
    }

    int reads() {
      return reads;
    }

    @Override
    public long getAsLong() {
      if (reads++ == 0) {
        offset += onFirstRead;
      }
      long now = System.nanoTime() + offset;
      offset += step;
      return now;
    }
  }

  /**
   * A measurer that, on the first width of a text holding {@code slowOn}, records that it was reached and moves the
   * test clock on by {@code advance} (the time the measuring "took"); then, when {@code fail}, it throws. Every other
   * width is the JDK measurer's. It never sleeps.
   */
  private static final class Gate implements TextMeasurer {
    private final TextMeasurer jdk = new JdkTextMeasurer();
    private final String slowOn;
    private final TestClock clock;
    private final long advance;
    private final boolean fail;
    private boolean reached;

    Gate(String slowOn, TestClock clock, long advance, boolean fail) {
      this.slowOn = slowOn;
      this.clock = clock;
      this.advance = advance;
      this.fail = fail;
    }

    boolean reached() {
      return reached;
    }

    @Override
    public double width(String text, FontSpec font) {
      if (text.contains(slowOn) && !reached) {
        reached = true;
        if (clock != null) {
          clock.advance(advance);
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

  /** A gate on {@code SLOW} that moves {@code clock} past the whole budget when reached. */
  private static Gate pastTheBudget(TestClock clock, boolean fail) {
    return new Gate("SLOW", clock, 2 * BUDGET_NS, fail);
  }

  /** Counts the measurer calls. */
  private static final class Counting implements TextMeasurer {
    private final TextMeasurer jdk = new JdkTextMeasurer();
    private int calls;

    @Override
    public double width(String text, FontSpec font) {
      calls++;
      return jdk.width(text, font);
    }

    @Override
    public double lineHeight(FontSpec font) {
      calls++;
      return jdk.lineHeight(font);
    }

    @Override
    public double ascent(FontSpec font) {
      calls++;
      return jdk.ascent(font);
    }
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

  /** {@link #render} with {@code clock} as the layout clock and the long test budget. */
  private static RenderResult render(String body, TestClock clock, TextMeasurer m) {
    return LayoutClock.with(clock, () -> render(body, budget(BUDGET_MS), m));
  }

  private static Limits budget(long ms) {
    return Limits.defaults().withLayoutBudget(Duration.ofMillis(ms));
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
   * The deadline passes after the layout, while the title is measured (the gate moves the clock past the budget): the
   * drawing finished after the deadline is not returned.
   */
  @Test
  void aClassDrawingFinishedAfterTheDeadlineIsNotReturned() {
    TestClock clock = TestClock.still();
    Gate m = pastTheBudget(clock, false);
    RenderResult r = render("class A\nclass B\nA --> B\ntitle SLOW\n", clock, m);
    assertTrue(m.reached(), "the title was not measured: the budget ran out earlier");
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
  }

  /** Object diagrams share the class scene: the same contract. */
  @Test
  void anObjectDiagramOverItsBudgetFailsTheSameWay() {
    TestClock clock = TestClock.still();
    Gate m = pastTheBudget(clock, false);
    RenderResult r = render("object A\nobject B\nA --> B\ntitle SLOW\n", clock, m);
    assertTrue(m.reached(), "the title was not measured: the budget ran out earlier");
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
  }

  /** The direct path's issue is the fallback's: same severity, file, line and message. */
  @Test
  void theDirectAndTheFallbackBudgetErrorsAreTheSame() {
    TestClock dc = TestClock.still();
    Gate dm = pastTheBudget(dc, false);
    RenderResult direct = render("class C0\nC0 --> B\ntitle SLOW\n", dc, dm);
    // a block the activity parser rejects (a swimlane-like line in a class body) is drawn by the class fallback
    TestClock fc = TestClock.still();
    Gate fm = pastTheBudget(fc, false);
    RenderResult fallback = render("class C0 {\n|x|\n}\nC0 --> B\ntitle SLOW\n", fc, fm);
    assertTrue(dm.reached() && fm.reached(), "the title was not measured: the budget ran out earlier");
    assertTrue(direct.images().isEmpty() && fallback.images().isEmpty());
    assertEquals(fallback.issues(), direct.issues());
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), direct.issues());
  }

  /**
   * The direct path ends at the block's absolute deadline, as the fallback does: the time spent before the scene starts
   * counts. The clock moves 0.6 of the budget at its first read (in the class parse) and another 0.6 while the title is
   * measured: together past the deadline, so no image. With 0.3 for the title the drawing is in time and returned.
   */
  @Test
  void theTimeBeforeTheSceneCountsAgainstTheBudget() {
    long part = BUDGET_NS * 6 / 10;
    TestClock clock = new TestClock(part, 0);
    Gate m = new Gate("SLOW", clock, part, false);
    RenderResult r = render("class A\nclass B\nA --> B\ntitle SLOW\n", clock, m);
    assertTrue(m.reached(), "the title was not measured: the budget ran out earlier " + r.issues());
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
    TestClock inTime = new TestClock(part, 0);
    Gate quick = new Gate("SLOW", inTime, BUDGET_NS * 3 / 10, false);
    RenderResult ok = render("class A\nclass B\nA --> B\ntitle SLOW\n", inTime, quick);
    assertTrue(quick.reached());
    assertEquals(1, ok.images().size(), ok.issues().toString());
  }

  /**
   * A failure once the deadline has passed (a measurer that gives up after the clock passed it) is the budget error on
   * both paths; the direct path reported an internal error before decision 1400.
   */
  @Test
  void aFailureAfterTheDeadlineIsTheBudgetError() {
    TestClock dc = TestClock.still();
    Gate dm = pastTheBudget(dc, true);
    RenderResult direct = render("class C0\nC0 --> B\ntitle SLOW\n", dc, dm);
    TestClock fc = TestClock.still();
    Gate fm = pastTheBudget(fc, true);
    RenderResult fallback = render("class C0 {\n|x|\n}\nC0 --> B\ntitle SLOW\n", fc, fm);
    TestClock oc = TestClock.still();
    Gate om = pastTheBudget(oc, true);
    RenderResult object = render("object A\nobject B\nA --> B\ntitle SLOW\n", oc, om);
    assertTrue(dm.reached() && fm.reached() && om.reached(), "the title was not measured: the budget ran out earlier");
    for (RenderResult r : List.of(direct, fallback, object)) {
      assertTrue(r.images().isEmpty(), "an image came back");
      assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
    }
  }

  /** Within the budget a measurer failure is still the internal error it was. */
  @Test
  void aFailureWithinTheBudgetIsStillAnInternalError() {
    RenderResult r = render("class C0\nC0 --> B\ntitle SLOW\n", TestClock.still(),
        new Gate("SLOW", null, 0, true));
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
   * A deadline already passed starts no drawing work: the class and object renderers return the budget error without
   * a single measurer call (the class renderer measured three texts first before decision 1406), and so does the
   * public path when the clock is past the block's deadline from its first read. The activity probe polls the deadline
   * since decision 1416, so the block with a rejected activity stops there too, with the budget error alone; before, the
   * probe ran to its {@code Syntax Error?} and the fallback was skipped with that error before the budget error
   * (decision 1374 F3, still the case when the deadline passes after the activity parse: GraphBudget1416Test).
   */
  @Test
  void anExpiredDeadlineMeasuresNothing() {
    ClassParseResult c = ClassParser.parse(List.of(new SourceLine("class A", "f.puml", 1),
        new SourceLine("title T", "f.puml", 2)), "f.puml", Map.of(), Limits.defaults());
    Counting cm = new Counting();
    ClassRenderer.Result r = ClassRenderer.render(c.diagram().orElseThrow(), null, budget(60_000), cm,
        System.nanoTime() - 1);
    assertEquals(List.of(Issue.error("", 0, BUDGET)), r.issues());
    assertEquals(0, cm.calls);
    ObjectParseResult o = ObjectParser.parse(List.of(new SourceLine("object A", "f.puml", 1)), "f.puml", Map.of(),
        Limits.defaults());
    Counting om = new Counting();
    ClassRenderer.Result or = ObjectRenderer.render(o.diagram().orElseThrow(), null, budget(60_000), om,
        System.nanoTime() - 1);
    assertEquals(List.of(Issue.error("", 0, BUDGET)), or.issues());
    assertEquals(0, om.calls);
    Issue budgetError = Issue.error("f.puml", 1, BUDGET);
    for (String body : List.of("class A\ntitle T\n", "object A\ntitle T\n", "class C0 {\n|x|\n}\ntitle T\n")) {
      Counting pm = new Counting();
      RenderResult pr = render(body, new TestClock(2 * BUDGET_NS, 0), pm);
      assertTrue(pr.images().isEmpty(), body);
      assertEquals(List.of(budgetError), pr.issues(), body);
      assertEquals(0, pm.calls, body);
    }
  }

  /**
   * Issues reported before the renderer runs stay with the budget error, on both paths: here the preprocessor's
   * warning for an unknown pragma. The renderer's own warnings go with the drawing.
   */
  @Test
  void issuesFromBeforeTheRendererStayWithTheBudgetError() {
    TestClock dc = TestClock.still();
    Gate dm = pastTheBudget(dc, false);
    RenderResult direct = render("!pragma zzz\nclass C0\nC0 --> B\ntitle SLOW\n", dc, dm);
    TestClock fc = TestClock.still();
    Gate fm = pastTheBudget(fc, false);
    RenderResult fallback = render("!pragma zzz\nclass C0 {\n|x|\n}\nC0 --> B\ntitle SLOW\n", fc, fm);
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
      RenderResult r = render(body, TestClock.still(), new Gate("SLOW", null, 0, false));
      assertEquals(1, r.images().size(), body);
      assertTrue(r.issues().stream().noneMatch(Issue::isError), r.issues().toString());
    }
  }

  /** The second block of a source gets what the first left (the budget is for the whole source): its error is at its own line. */
  @Test
  void aLaterBlockReportsAtItsOwnFirstLine() {
    TestClock clock = TestClock.still();
    Gate m = pastTheBudget(clock, false);
    RenderResult r = LayoutClock.with(clock, () -> UmlRenderer.builder().limits(budget(BUDGET_MS)).textMeasurer(m)
        .build().render(RenderRequest.of("@startuml\nclass A\n@enduml\n@startuml\nclass B\ntitle SLOW\n@enduml\n")
            .sourceName("f.puml")));
    assertTrue(m.reached(), "the title was not measured: the budget ran out earlier");
    assertEquals(1, r.images().size());
    assertEquals(List.of(Issue.error("f.puml", 4, BUDGET)), r.issues());
  }

  /**
   * The direct class parse polls the block's deadline (decision 1406). A package of a long name, two classes and 5,000
   * links between them; the clock moves 60 ms at every read, so it passes the 60 s budget at about the 1,000th read.
   * The parse reads it once per statement and stops at the first read past it: the budget error, at the block's first
   * line, no image, and no more reads than that. Before, the parse read no clock: it ran to the end (26 s for the
   * reviewers' 200,000-character name and 19,000 links), and the scene's few reads then drew the image.
   */
  @Test
  void aDirectClassParseStopsAtTheDeadline() {
    assertParseStopsAtTheDeadline("class");
  }

  /** The direct object parse polls the block's deadline the same way (decision 1406). */
  @Test
  void aDirectObjectParseStopsAtTheDeadline() {
    assertParseStopsAtTheDeadline("object");
  }

  private static void assertParseStopsAtTheDeadline(String keyword) {
    StringBuilder b = new StringBuilder("package \"" + "x".repeat(2_000) + "\" {\n");
    b.append(keyword).append(" A\n").append(keyword).append(" B\n");
    int links = 5_000;
    for (int i = 0; i < links; i++) {
      b.append("A --> B\n");
    }
    b.append("}\n");
    long step = 60_000_000L;
    TestClock clock = new TestClock(0, step);
    Counting m = new Counting();
    RenderResult r = render(b.toString(), clock, m);
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
    assertEquals(0, m.calls, "the drawing started");
    // the reads before the deadline, less the few the real time since the start took away
    long expiry = BUDGET_NS / step;
    assertTrue(clock.reads() >= expiry - 50 && clock.reads() <= expiry + 3, "read the clock " + clock.reads()
        + " times for an expiry at read " + expiry);
  }

  /**
   * A class diagram that passes a size limit reports it whichever family reads the block first (decision 1406): with a
   * class body holding {@code |x|} the activity parser rejects the block, and its fallback used to drop the class
   * parser's limit error and report the activity's {@code Syntax Error?} at line 2. Now both blocks report the limit at
   * the line where the class parser found it, with no image.
   */
  @Test
  void aClassLimitFailureIsNotHiddenByTheActivityFallback() {
    StringBuilder direct = new StringBuilder("package \"" + "p".repeat(90) + "\" {\n");
    for (int i = 0; i < 7; i++) {
      direct.append("class C").append(i).append('\n');
    }
    direct.append("}\n");
    String fallback = direct.toString().replace("class C6\n", "class C6\nclass D {\n|x|\n}\n");
    Limits lim = Limits.defaults().withMaxIdChars(512);
    String msg = "The names in the diagram add up to more than 512 characters";
    RenderResult d = render(direct.toString(), lim, FIXED);
    assertTrue(d.images().isEmpty());
    assertEquals(List.of(Issue.error("f.puml", 7, msg)), d.issues());
    RenderResult f = render(fallback, lim, FIXED);
    assertTrue(f.images().isEmpty());
    assertEquals(List.of(Issue.error("f.puml", 7, msg)), f.issues());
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
