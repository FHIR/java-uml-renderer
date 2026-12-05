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
import org.hl7.fhir.uml.graph.description.DescriptionParser;
import org.hl7.fhir.uml.graph.description.DescriptionRenderer;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityParser;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityRenderer;
import org.hl7.fhir.uml.graph.state.StateParser;
import org.hl7.fhir.uml.graph.state.StateRenderer;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.junit.jupiter.api.Test;

/**
 * Decision 1416 (owner decision 1414 item 1): description, state and legacy activity diagrams drawn directly fail with
 * the budget error, at the block's {@code @start} line and with no image, as class diagrams do; their parsers, and the
 * activity, sequence and description probes that run before the class parse, poll the block's one deadline. Within the
 * budget nothing changes.
 */
class GraphBudget1416Test {

  private static final String BUDGET = "The layout time budget was exceeded";
  private static final Issue BUDGET_AT_1 = Issue.error("f.puml", 1, BUDGET);

  /** Long enough that the machine's speed never decides a test: expiry comes from the test clocks. */
  private static final long BUDGET_MS = 60_000;
  private static final long BUDGET_NS = BUDGET_MS * 1_000_000;

  private static final String DESCRIPTION = "component A\ncomponent B\nA --> B\n";
  private static final String STATE = "[*] --> S1\nS1 --> S2\nS2 --> [*]\n";
  private static final String LEGACY = "(*) --> \"First\"\n\"First\" --> \"Second\"\n\"Second\" --> (*)\n";

  /** {@link System#nanoTime()} plus an offset that {@link #advance} moves. */
  private static final class TestClock implements LongSupplier {
    private long offset;

    void advance(long nanos) {
      offset += nanos;
    }

    @Override
    public long getAsLong() {
      return System.nanoTime() + offset;
    }
  }

  /**
   * A clock that is past every deadline from the first read made while every one of {@code frames} is on the stack
   * (and stays past). A frame is a binary class name, or {@code class#method}. Reads made anywhere else see the real
   * time, so only polling inside those frames can end the render.
   */
  private static final class PastInside implements LongSupplier {
    private static final StackWalker WALKER = StackWalker.getInstance();
    private final List<String> frames;
    private boolean past;

    PastInside(Class<?> type) {
      this(type.getName());
    }

    PastInside(String... frames) {
      this.frames = List.of(frames);
    }

    private static boolean matches(StackWalker.StackFrame f, String frame) {
      int hash = frame.indexOf('#');
      return hash < 0 ? f.getClassName().equals(frame)
          : f.getClassName().equals(frame.substring(0, hash)) && f.getMethodName().equals(frame.substring(hash + 1));
    }

    @Override
    public long getAsLong() {
      if (!past) {
        past = WALKER.walk(s -> {
          List<StackWalker.StackFrame> st = s.toList();
          return frames.stream().allMatch(fr -> st.stream().anyMatch(f -> matches(f, fr)));
        });
      }
      return System.nanoTime() + (past ? Duration.ofDays(1).toNanos() : 0);
    }
  }

  /** A measurer that moves the test clock past the whole budget on the first width of a text holding {@code SLOW}. */
  private static final class Gate implements TextMeasurer {
    private final TextMeasurer jdk = new JdkTextMeasurer();
    private final TestClock clock;
    private boolean reached;

    Gate(TestClock clock) {
      this.clock = clock;
    }

    @Override
    public double width(String text, FontSpec font) {
      if (text.contains("SLOW") && !reached) {
        reached = true;
        if (clock != null) {
          clock.advance(2 * BUDGET_NS);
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

  private static Limits budget(long ms) {
    return Limits.defaults().withLayoutBudget(Duration.ofMillis(ms));
  }

  private static RenderResult render(String source, Limits lim, TextMeasurer m) {
    return UmlRenderer.builder().limits(lim).textMeasurer(m).build()
        .render(RenderRequest.of(source).sourceName("f.puml"));
  }

  private static RenderResult render(String body, LongSupplier clock, TextMeasurer m) {
    return LayoutClock.with(clock, () -> render("@startuml\n" + body + "@enduml\n", budget(BUDGET_MS), m));
  }

  private static void assertBudgetError(RenderResult r, String what) {
    assertTrue(r.images().isEmpty(), what + ": an image came back");
    assertEquals(List.of(BUDGET_AT_1), r.issues(), what);
  }

  /**
   * The deadline passes after the layout, while the title is measured: the drawing finished after it is not returned,
   * for each of the three families. Before, the image came back (nothing read the clock after the layout).
   */
  @Test
  void aDrawingFinishedAfterTheDeadlineIsNotReturned() {
    for (String body : List.of(DESCRIPTION, STATE, LEGACY)) {
      TestClock clock = new TestClock();
      Gate m = new Gate(clock);
      RenderResult r = render(body + "title SLOW\n", clock, m);
      assertTrue(m.reached, "the title was not measured: the budget ran out earlier " + body);
      assertBudgetError(r, body);
    }
  }

  /** Within the budget the same diagrams draw as before: one image and no error. */
  @Test
  void withinTheBudgetTheDiagramsStillDraw() {
    for (String body : List.of(DESCRIPTION, STATE, LEGACY)) {
      RenderResult r = render(body + "title SLOW\n", new TestClock(), new Gate(null));
      assertEquals(1, r.images().size(), body);
      assertTrue(r.issues().stream().noneMatch(Issue::isError), r.issues().toString());
    }
  }

  /**
   * Every probe and parser on the way to the three families polls the block's deadline: a clock that is past it from
   * the first read made inside one of them ends the render with the budget error, before anything is measured. Before,
   * none of these read the clock, and the diagram was drawn.
   */
  @Test
  void theProbesAndParsersPollTheDeadline() {
    record Case(Class<?> type, String body) {
    }
    for (Case c : List.of(new Case(org.hl7.fhir.uml.activity.ActivityParser.class, DESCRIPTION),
        new Case(org.hl7.fhir.uml.sequence.SequenceParser.class, DESCRIPTION),
        new Case(DescriptionParser.class, DESCRIPTION),
        new Case(DescriptionParser.class, STATE),
        new Case(StateParser.class, STATE),
        new Case(OldActivityParser.class, LEGACY),
        new Case(org.hl7.fhir.uml.activity.ActivityParser.class, LEGACY))) {
      PastInside clock = new PastInside(c.type());
      Counting m = new Counting();
      RenderResult r = render(c.body(), clock, m);
      String what = c.type().getSimpleName() + " on " + c.body();
      assertTrue(clock.past, what + ": nothing read the clock inside it");
      assertBudgetError(r, what);
      assertEquals(0, m.calls, what + ": the drawing started");
    }
  }

  /** The scenes poll the deadline too: past it from their first read, the render is the budget error. */
  @Test
  void theScenesPollTheDeadline() {
    record Case(String scene, String body) {
    }
    for (Case c : List.of(new Case("org.hl7.fhir.uml.graph.description.DescriptionScene", DESCRIPTION),
        new Case("org.hl7.fhir.uml.graph.state.StateScene", STATE),
        new Case("org.hl7.fhir.uml.graph.oldactivity.OldActivityScene", LEGACY))) {
      PastInside clock;
      try {
        clock = new PastInside(Class.forName(c.scene()));
      } catch (ClassNotFoundException e) {
        throw new AssertionError(e);
      }
      RenderResult r = render(c.body(), clock, FIXED);
      assertTrue(clock.past, c.scene() + ": nothing read the clock inside it");
      assertBudgetError(r, c.scene());
    }
  }

  /**
   * A parse that polls: 5,000 links, and a clock that moves 60 ms at every read made inside the family's own parser (and
   * not at all elsewhere), so it passes the 60 s budget at about that parser's 1,000th read. The earlier probes see the
   * real time; the family's parser stops at its first read past the deadline.
   */
  @Test
  void aLongDiagramStopsNearTheDeadline() {
    record Case(Class<?> parser, String head, String link) {
    }
    for (Case c : List.of(new Case(DescriptionParser.class, "component A\ncomponent B\n", "A --> B\n"),
        new Case(StateParser.class, "state A\nstate B\n", "A --> B\n"),
        new Case(OldActivityParser.class, "(*) --> \"A\"\n", "\"A\" --> \"B\"\n"))) {
      String body = c.head() + c.link().repeat(5_000);
      long step = 60_000_000L;
      StackWalker walker = StackWalker.getInstance();
      String name = c.parser().getName();
      int[] reads = {0};
      long[] offset = {0};
      LongSupplier clock = () -> {
        long now = System.nanoTime() + offset[0];
        if (walker.walk(st -> st.anyMatch(f -> f.getClassName().startsWith(name)))) {
          reads[0]++;
          offset[0] += step;
        }
        return now;
      };
      Counting m = new Counting();
      RenderResult r = render(body, clock, m);
      String what = c.parser().getSimpleName();
      assertBudgetError(r, what);
      assertEquals(0, m.calls, what + ": the drawing started");
      long expiry = BUDGET_NS / step;
      assertTrue(reads[0] >= expiry - 50 && reads[0] <= expiry + 3, what + ": read the clock " + reads[0]
          + " times inside the parser for an expiry at read " + expiry);
    }
  }

  /**
   * Large diagrams whose layout cannot finish in 150 ms: the budget error at the block's first line and nothing else.
   * Before, the layout fell back to straight lines and the image came with the warning "the layout time budget ran out;
   * a simpler layout was used".
   */
  @Test
  void aLayoutThatRunsOutOfTimeFailsWithNoImage() {
    Random rnd = new Random(1416);
    int n = 2_000;
    StringBuilder desc = new StringBuilder();
    StringBuilder state = new StringBuilder();
    for (int i = 0; i < n; i++) {
      desc.append("component C").append(i).append('\n');
      state.append("state S").append(i).append('\n');
    }
    for (int i = 0; i < 3 * n; i++) {
      int a = rnd.nextInt(n);
      int z = rnd.nextInt(n);
      desc.append('C').append(a).append(" --> C").append(z).append('\n');
      state.append('S').append(a).append(" --> S").append(z).append('\n');
    }
    for (StringBuilder b : List.of(desc, state)) {
      long t0 = System.nanoTime();
      RenderResult r = render("@startuml\n" + b + "@enduml\n", budget(150), FIXED);
      long ms = (System.nanoTime() - t0) / 1_000_000;
      assertBudgetError(r, b.substring(0, 12));
      assertTrue(ms < 10_000, "took " + ms + " ms");
    }
  }

  /** The second block of a source gets what the first left: its budget error is at its own {@code @start} line. */
  @Test
  void aLaterBlockReportsAtItsOwnFirstLine() {
    for (String body : List.of(DESCRIPTION, STATE, LEGACY)) {
      TestClock clock = new TestClock();
      Gate m = new Gate(clock);
      String source = "@startuml\n" + body + "@enduml\n@startuml\n" + body + "title SLOW\n@enduml\n";
      int second = 3 + (int) body.chars().filter(ch -> ch == '\n').count();
      RenderResult r = LayoutClock.with(clock, () -> render(source, budget(BUDGET_MS), m));
      assertTrue(m.reached, body);
      assertEquals(1, r.images().size(), body);
      assertEquals(List.of(Issue.error("f.puml", second, BUDGET)), r.issues(), body);
    }
  }

  /**
   * The renderers draw within the deadline they are given: one already passed is the budget error without a single
   * measurer call, and a far one draws.
   */
  @Test
  void theRenderersKeepTheDeadlineTheyAreGiven() {
    Limits lim = budget(BUDGET_MS);
    long past = System.nanoTime() - 1;
    long far = System.nanoTime() + BUDGET_NS;
    var d = DescriptionParser.parse(lines(DESCRIPTION), "f.puml", Map.of(), lim).diagram().orElseThrow();
    var s = StateParser.parse(lines(STATE), "f.puml", Map.of(), lim).diagram().orElseThrow();
    var o = OldActivityParser.parse(lines(LEGACY), "f.puml", Map.of(), lim).diagram().orElseThrow();
    Counting m = new Counting();
    assertEquals(List.of(Issue.error("", 0, BUDGET)), DescriptionRenderer.render(d, null, lim, m, past).issues());
    assertEquals(List.of(Issue.error("", 0, BUDGET)), StateRenderer.render(s, null, lim, m, past).issues());
    assertEquals(List.of(Issue.error("", 0, BUDGET)), OldActivityRenderer.render(o, null, lim, m, past).issues());
    assertEquals(0, m.calls);
    assertTrue(DescriptionRenderer.render(d, null, lim, FIXED, far).svg().startsWith("<"));
    assertTrue(StateRenderer.render(s, null, lim, FIXED, far).svg().startsWith("<"));
    assertTrue(OldActivityRenderer.render(o, null, lim, FIXED, far).svg().startsWith("<"));
  }

  /**
   * The activity fallback keeps decision 1374 F3 when the activity parse ends in time and the deadline passes before the
   * class fallback starts: the activity's error, then the budget error. The clock is past from the first read made by
   * the renderer itself outside every parser.
   */
  @Test
  void aRejectedActivityWhoseFallbackHasNoTimeKeepsItsError() {
    StackWalker walker = StackWalker.getInstance();
    boolean[] past = {false};
    LongSupplier clock = () -> {
      if (!past[0]) {
        past[0] = walker.walk(st -> st.skip(2).findFirst()
            .map(f -> f.getClassName().equals(UmlRenderer.class.getName())).orElse(false));
      }
      return System.nanoTime() + (past[0] ? Duration.ofDays(1).toNanos() : 0);
    };
    RenderResult r = render("class C0 {\n|x|\n}\nC0 --> B\n", clock, FIXED);
    assertTrue(past[0]);
    assertTrue(r.images().isEmpty());
    assertEquals(List.of(Issue.error("f.puml", 2, "Syntax Error?"), BUDGET_AT_1), r.issues());
  }

  /**
   * The deadline passes once a multi-line statement has been entered: every line its reader takes polls it (review of
   * decision 1416). Before, the readers of continuation lines, blocks, bodies and notes read no clock, so an action of
   * 82,000 lines ran to its end after the deadline. Each block draws within the budget.
   */
  @Test
  void aDeadlineInsideAMultiLineStatementStopsTheParse() {
    String act = "org.hl7.fhir.uml.activity.ActivityParser$Run";
    String seq = "org.hl7.fhir.uml.sequence.SequenceParser$Run";
    String desc = "org.hl7.fhir.uml.graph.description.DescriptionParser$Run";
    String shared = "org.hl7.fhir.uml.graph.SharedStatements#block";
    String note = "org.hl7.fhir.uml.graph.NoteReader#block";
    String state = "org.hl7.fhir.uml.graph.state.StateParser$Run";
    String legacy = "org.hl7.fhir.uml.graph.oldactivity.OldActivityParser$Run";
    String cls = "org.hl7.fhir.uml.graph.clazz.ClassParser$Run";
    String obj = "org.hl7.fhir.uml.graph.object.ObjectParser$Run";
    String text = "more text\n".repeat(20);
    record Case(String body, String... frames) {
    }
    for (Case c : List.of(
        new Case("start\n:first line\n" + text + "last line;\nstop\n", act + "#action"),
        new Case("Alice -> Bob : hi\nref over Alice, Bob\n" + text + "end ref\n", seq + "#readUntil"),
        new Case("skinparam sequence {\n" + "ArrowColor red\n".repeat(20) + "}\nAlice -> Bob : hi\n", seq + "#skinparam"),
        new Case(DESCRIPTION + "legend\n" + text + "end legend\n", desc + "#block"),
        new Case("component A [\n" + text + "]\ncomponent B\nA --> B\n", desc + "#readBody"),
        new Case(DESCRIPTION + "note right of A\n" + text + "end note\n", desc + "#addNote"),
        new Case(STATE + "legend\n" + text + "end legend\n", state, shared),
        new Case(STATE + "note right of S1\n" + text + "end note\n", state, note),
        new Case(LEGACY + "legend\n" + text + "end legend\n", legacy, shared),
        new Case("class A\nclass B\nA --> B\nlegend\n" + text + "end legend\n", cls + "#blockDirective"),
        new Case("object A\nobject B\nA --> B\nlegend\n" + text + "end legend\n", obj, shared))) {
      String what = String.join(" + ", c.frames());
      RenderResult ok = render(c.body(), new TestClock(), FIXED);
      assertEquals(1, ok.images().size(), what + " " + ok.issues());
      assertTrue(ok.issues().stream().noneMatch(Issue::isError), what + " " + ok.issues());
      PastInside clock = new PastInside(c.frames());
      RenderResult r = render(c.body(), clock, FIXED);
      assertTrue(clock.past, what + ": nothing read the clock inside it");
      assertBudgetError(r, what);
    }
  }

  /**
   * Decision 1374 F3 for both timings of the deadline right after a rejected activity parse. Past at the first read
   * after the parser returns, the fallback does not start, and the activity's error comes before the budget error
   * (before the first review round that read was the activity renderer's, and the error was dropped). Past at the
   * second read, the fallback has started: one read decides whether it starts, so the second read is already the class
   * parser's, and a fallback that runs out of time is the budget error alone, as in decision 1374. Before the second
   * review round the second read was a separate check at the start of the fallback, which dropped the activity's error
   * although the class parser never ran.
   */
  @Test
  void aRejectedActivityKeepsItsErrorWhenTheDeadlinePassesRightAfterItsParse() {
    StackWalker walker = StackWalker.getInstance();
    String activity = org.hl7.fhir.uml.activity.ActivityParser.class.getName();
    String clazz = org.hl7.fhir.uml.graph.clazz.ClassParser.class.getName();
    for (int n = 1; n <= 2; n++) {
      int expiry = n;
      boolean[] parsed = {false};
      boolean[] past = {false};
      boolean[] inClassParser = {false};
      int[] after = {0};
      LongSupplier clock = () -> {
        if (!past[0]) {
          boolean inside = walker.walk(st -> st.anyMatch(f -> f.getClassName().startsWith(activity)));
          if (inside) {
            parsed[0] = true;
          } else if (parsed[0] && ++after[0] == expiry) {
            past[0] = true;
            inClassParser[0] = walker.walk(st -> st.anyMatch(f -> f.getClassName().startsWith(clazz)));
          }
        }
        return System.nanoTime() + (past[0] ? Duration.ofDays(1).toNanos() : 0);
      };
      RenderResult r = render("class C0 {\n|x|\n}\nC0 --> B\n", clock, FIXED);
      assertTrue(past[0], "read " + n);
      assertTrue(r.images().isEmpty(), "read " + n);
      assertEquals(n == 2, inClassParser[0], "read " + n + " is the class parser's only from the second read on");
      assertEquals(inClassParser[0] ? List.of(BUDGET_AT_1)
          : List.of(Issue.error("f.puml", 2, "Syntax Error?"), BUDGET_AT_1), r.issues(), "read " + n);
    }
  }

  /**
   * A layout budget too long for a {@code long} of nanoseconds is still a valid limit: the direct renderers and the
   * public path draw as they do with the default (decision 1416 review; the description, state and legacy activity
   * overloads threw an ArithmeticException, and the public path reported an internal error before decision 1416 too).
   */
  @Test
  void aHugeBudgetStillDraws() {
    Limits huge = Limits.defaults().withLayoutBudget(Duration.ofDays(200_000));
    var d = DescriptionParser.parse(lines(DESCRIPTION), "f.puml", Map.of(), huge).diagram().orElseThrow();
    var s = StateParser.parse(lines(STATE), "f.puml", Map.of(), huge).diagram().orElseThrow();
    var o = OldActivityParser.parse(lines(LEGACY), "f.puml", Map.of(), huge).diagram().orElseThrow();
    var c = org.hl7.fhir.uml.graph.clazz.ClassParser.parse(lines("class A\n"), "f.puml", Map.of(), huge).diagram()
        .orElseThrow();
    assertTrue(DescriptionRenderer.render(d, null, huge, FIXED).svg().startsWith("<"));
    assertTrue(StateRenderer.render(s, null, huge, FIXED).svg().startsWith("<"));
    assertTrue(OldActivityRenderer.render(o, null, huge, FIXED).svg().startsWith("<"));
    assertTrue(org.hl7.fhir.uml.graph.clazz.ClassRenderer.render(c, null, huge, FIXED).svg().startsWith("<"));
    for (String body : List.of(DESCRIPTION, STATE, LEGACY, "class A\n", "object A\n", "Alice -> Bob : hi\n",
        "start\n:a;\nstop\n")) {
      RenderResult r = render("@startuml\n" + body + "@enduml\n", huge, FIXED);
      assertEquals(List.of(), r.issues(), body);
      assertEquals(1, r.images().size(), body);
    }
    for (String source : List.of("@startmindmap\n* a\n** b\n@endmindmap\n", "@startjson\n{\"a\": 1}\n@endjson\n")) {
      RenderResult r = render(source, huge, FIXED);
      assertEquals(List.of(), r.issues(), source);
      assertEquals(1, r.images().size(), source);
    }
  }

  /**
   * {@link LayoutClock#left} agrees with {@link LayoutClock#check}: a deadline that is now has not passed yet, and it
   * leaves one nanosecond, never zero, because a zero layout budget means the default one.
   */
  @Test
  void theTimeLeftAgreesWithTheCheck() {
    LayoutClock.with(() -> 1_000L, () -> {
      LayoutClock.check(1_000L);
      assertEquals(Duration.ofNanos(1), LayoutClock.left(1_000L), "a deadline that is now still leaves a step");
      assertEquals(Duration.ofNanos(5), LayoutClock.left(1_005L));
      boolean threw = false;
      try {
        LayoutClock.left(999L);
      } catch (LayoutClock.Expired e) {
        threw = true;
      }
      assertTrue(threw, "a passed deadline has no time left");
      return null;
    });
  }

  /**
   * What the activity and sequence families do with the block deadline, as the documentation states it: their layouts
   * keep their own budgets, so a drawing that finishes after the block's deadline (here the clock passes it while the
   * title is measured) is still returned with its image. Their layouts' own deadlines are set after the block's, so
   * a sequence layout that runs out is always past the block's deadline too, and the block's budget error at its
   * {@code @start} line replaces the sequence message; an activity layout that runs out keeps its own message.
   */
  @Test
  void theActivityAndSequenceLayoutsKeepTheirOwnBudgets() {
    for (String body : List.of("start\n:a;\nstop\ntitle SLOW\n", "Alice -> Bob : hi\ntitle SLOW\n")) {
      TestClock clock = new TestClock();
      Gate m = new Gate(clock);
      RenderResult r = render(body, clock, m);
      assertTrue(m.reached, body);
      assertEquals(1, r.images().size(), body);
      assertEquals(List.of(), r.issues(), body);
    }
    // the sequence layout keeps its own deadline on the real clock, set after the block's: a measurer that takes 5 ms a
    // call makes it run out, and the block's deadline has passed by then
    TextMeasurer slow = new TextMeasurer() {
      @Override
      public double width(String text, FontSpec font) {
        try {
          Thread.sleep(5);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        }
        return FIXED.width(text, font);
      }

      @Override
      public double lineHeight(FontSpec font) {
        return FIXED.lineHeight(font);
      }

      @Override
      public double ascent(FontSpec font) {
        return FIXED.ascent(font);
      }
    };
    RenderResult r = render("@startuml\n" + "Alice -> Bob : hi\n".repeat(200) + "@enduml\n", budget(50), slow);
    assertBudgetError(r, "sequence");
    // an activity layout that runs out of its own budget keeps its own message, at line 0
    RenderResult a = render("@startuml\nstart\n" + ":a;\n".repeat(200) + "stop\n@enduml\n", budget(50), slow);
    assertTrue(a.images().isEmpty(), "activity: an image came back");
    assertEquals(List.of(Issue.error("f.puml", 0, "layout budget exceeded")), a.issues(), "activity");
  }

  /**
   * A clock frozen at the deadline leaves the layout one nanosecond, not the default 30 s: the layouts of the three
   * families run out at once and draw the simpler layout, with the warning (decision 1416, second review round).
   * Before, the time left was zero, which the layout options read as no budget given.
   */
  @Test
  void aFrozenClockAtTheDeadlineLeavesTheLayoutNoTime() {
    StringBuilder desc = new StringBuilder();
    StringBuilder state = new StringBuilder("[*] --> S0\n");
    StringBuilder legacy = new StringBuilder("(*) --> \"N0\"\n");
    for (int i = 0; i < 40; i++) {
      desc.append("component C").append(i).append(" \nC").append(i).append(" --> C").append((i * 7 + 3) % 40)
          .append('\n');
      state.append("S").append(i).append(" --> S").append((i * 7 + 3) % 40).append('\n');
      legacy.append("\"N").append(i).append("\" --> \"N").append((i * 7 + 3) % 40).append("\"\n");
    }
    Limits lim = Limits.defaults();
    var d = DescriptionParser.parse(lines(desc.toString()), "f.puml", Map.of(), lim).diagram().orElseThrow();
    var st = StateParser.parse(lines(state.toString()), "f.puml", Map.of(), lim).diagram().orElseThrow();
    var o = OldActivityParser.parse(lines(legacy.toString()), "f.puml", Map.of(), lim).diagram().orElseThrow();
    long frozen = 1_000_000L;
    List<List<Issue>> results = LayoutClock.with(() -> frozen, () -> List.of(
        DescriptionRenderer.render(d, null, lim, FIXED, frozen).issues(),
        StateRenderer.render(st, null, lim, FIXED, frozen).issues(),
        OldActivityRenderer.render(o, null, lim, FIXED, frozen).issues()));
    for (List<Issue> issues : results) {
      assertTrue(issues.stream().noneMatch(Issue::isError), issues.toString());
      assertTrue(issues.stream().anyMatch(i -> i.message().contains("a simpler layout was used")), issues.toString());
    }
  }

  /**
   * JSON and YAML blocks do not read the whole-source budget, as the error model states it: a first JSON block whose
   * title takes 300 ms of a 100 ms budget is still drawn, and so is a second one; an {@code @startuml} block after them
   * finds no budget left and is the budget error at its first line (decision 1416, second review round).
   */
  @Test
  void dataBlocksDoNotReadTheWholeSourceBudget() {
    TextMeasurer slowTitle = new TextMeasurer() {
      @Override
      public double width(String text, FontSpec font) {
        if (text.equals("SLOW")) {
          try {
            Thread.sleep(300);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
        }
        return FIXED.width(text, font);
      }

      @Override
      public double lineHeight(FontSpec font) {
        return FIXED.lineHeight(font);
      }

      @Override
      public double ascent(FontSpec font) {
        return FIXED.ascent(font);
      }
    };
    String source = "@startjson\ntitle SLOW\n{\"a\": 1}\n@endjson\n" + "@startyaml\na: 1\n@endyaml\n"
        + "@startjson\n{\"b\": 2}\n@endjson\n" + "@startuml\nclass A\n@enduml\n";
    RenderResult r = render(source, budget(100), slowTitle);
    assertEquals(3, r.images().size(), r.issues().toString());
    assertEquals(List.of(Issue.error("f.puml", 11, "The layout time budget was exceeded")), r.issues());
  }

  /**
   * The known bound of decision 1416 (second review round): an activity or sequence parse that accepts the block inside
   * the budget, with the clock past the deadline from the end of the parse on, is drawn under the family's own layout
   * budget and returned with its image: nothing reads the block's deadline between that parse and the result (the one
   * read counted is the test's own, after the render). Owner confirmation is possible.
   */
  @Test
  void anActivityOrSequenceParsedInTimeIsDrawnAfterTheDeadline() {
    StackWalker walker = StackWalker.getInstance();
    record Case(String parser, String body) {
    }
    for (Case c : List.of(new Case("org.hl7.fhir.uml.activity.ActivityParser", "start\n:a;\nstop\n"),
        new Case("org.hl7.fhir.uml.sequence.SequenceParser", "Alice -> Bob : hi\n"))) {
      boolean[] parsed = {false};
      boolean[] past = {false};
      int[] readsAfter = {0};
      LongSupplier clock = () -> {
        boolean inside = walker.walk(st -> st.anyMatch(f -> f.getClassName().startsWith(c.parser())));
        if (inside) {
          parsed[0] = true;
        } else if (parsed[0]) {
          past[0] = true;
          readsAfter[0]++;
        }
        return System.nanoTime() + (past[0] ? Duration.ofDays(1).toNanos() : 0);
      };
      long before = System.nanoTime();
      long[] after = {0};
      RenderResult r = LayoutClock.with(clock, () -> {
        RenderResult res = render("@startuml\n" + c.body() + "@enduml\n", budget(BUDGET_MS), FIXED);
        after[0] = LayoutClock.nanoTime();
        return res;
      });
      assertTrue(parsed[0], c.parser());
      // the clock is past the deadline from the end of the parse on: nothing in the render reads it there
      assertEquals(1, readsAfter[0], c.parser() + ": the clock was read between the parse and the result");
      assertTrue(after[0] - before > BUDGET_NS, c.parser());
      assertEquals(1, r.images().size(), c.parser() + " " + r.issues());
      assertEquals(List.of(), r.issues(), c.parser());
    }
  }

  private static List<SourceLine> lines(String body) {
    String[] ls = body.split("\n");
    SourceLine[] out = new SourceLine[ls.length];
    for (int i = 0; i < ls.length; i++) {
      out[i] = new SourceLine(ls[i], "f.puml", i + 2);
    }
    return List.of(out);
  }
}
