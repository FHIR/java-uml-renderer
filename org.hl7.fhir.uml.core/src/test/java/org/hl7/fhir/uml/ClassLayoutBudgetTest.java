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
import java.util.Random;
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

  /** A measurer that takes {@code ms} on every width of a text holding {@code slowOn}. */
  private static TextMeasurer slowOn(String slowOn, long ms) {
    TextMeasurer jdk = new JdkTextMeasurer();
    return new TextMeasurer() {
      @Override
      public double width(String text, FontSpec font) {
        if (text.contains(slowOn)) {
          try {
            Thread.sleep(ms);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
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
    };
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
   * The deadline passes after the layout, while the title is measured: the drawing finished after the deadline is not
   * returned (it was before).
   */
  @Test
  void aClassDrawingFinishedAfterTheDeadlineIsNotReturned() {
    warmUp();
    RenderResult r = render("class A\nclass B\nA --> B\ntitle SLOW\n", budget(100), slowOn("SLOW", 250));
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
  }

  /** Object diagrams share the class scene: the same contract. */
  @Test
  void anObjectDiagramOverItsBudgetFailsTheSameWay() {
    warmUp();
    RenderResult r = render("object A\nobject B\nA --> B\ntitle SLOW\n", budget(100), slowOn("SLOW", 250));
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), r.issues());
  }

  /** The direct path's issue is the fallback's: same severity, file, line and message. */
  @Test
  void theDirectAndTheFallbackBudgetErrorsAreTheSame() {
    warmUp();
    RenderResult direct = render("class C0\nC0 --> B\ntitle SLOW\n", budget(100), slowOn("SLOW", 250));
    // a block the activity parser rejects (a swimlane-like line in a class body) is drawn by the class fallback
    RenderResult fallback = render("class C0 {\n|x|\n}\nC0 --> B\ntitle SLOW\n", budget(100), slowOn("SLOW", 250));
    assertTrue(direct.images().isEmpty() && fallback.images().isEmpty());
    assertEquals(fallback.issues(), direct.issues());
    assertEquals(List.of(Issue.error("f.puml", 1, BUDGET)), direct.issues());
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
    RenderResult r = UmlRenderer.builder().limits(budget(100)).textMeasurer(slowOn("SLOW", 250)).build()
        .render(RenderRequest.of("@startuml\nclass A\n@enduml\n@startuml\nclass B\ntitle SLOW\n@enduml\n")
            .sourceName("f.puml"));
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
