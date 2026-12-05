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
   * A clock that is past every deadline from the first read made while a method of {@code className} is on the stack
   * (and stays past). Reads made anywhere else see the real time, so only polling inside that class can end the render.
   */
  private static final class PastInside implements LongSupplier {
    private static final StackWalker WALKER = StackWalker.getInstance();
    private final String className;
    private boolean past;

    PastInside(Class<?> type) {
      this.className = type.getName();
    }

    @Override
    public long getAsLong() {
      if (!past) {
        past = WALKER.walk(s -> s.anyMatch(f -> f.getClassName().equals(className)));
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
   * A parse that polls: 5,000 links, and a clock that moves 60 ms at every read, so it passes the 60 s budget at about
   * the 1,000th read. The render reads it about once per line and stops at the first read past it.
   */
  @Test
  void aLongDiagramStopsNearTheDeadline() {
    for (String head : List.of("component A\ncomponent B\n", "state A\nstate B\n", "(*) --> \"A\"\n")) {
      StringBuilder b = new StringBuilder(head);
      String link = head.startsWith("(*)") ? "\"A\" --> \"B\"\n" : "A --> B\n";
      b.append(link.repeat(5_000));
      long step = 60_000_000L;
      int[] reads = {0};
      long[] offset = {0};
      LongSupplier clock = () -> {
        reads[0]++;
        long now = System.nanoTime() + offset[0];
        offset[0] += step;
        return now;
      };
      Counting m = new Counting();
      RenderResult r = render(b.toString(), clock, m);
      assertBudgetError(r, head);
      assertEquals(0, m.calls, head + ": the drawing started");
      long expiry = BUDGET_NS / step;
      assertTrue(reads[0] >= expiry - 50 && reads[0] <= expiry + 3, head + ": read the clock " + reads[0]
          + " times for an expiry at read " + expiry);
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

  private static List<SourceLine> lines(String body) {
    String[] ls = body.split("\n");
    SourceLine[] out = new SourceLine[ls.length];
    for (int i = 0; i < ls.length; i++) {
      out[i] = new SourceLine(ls[i], "f.puml", i + 2);
    }
    return List.of(out);
  }
}
