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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.function.LongSupplier;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.junit.jupiter.api.Test;

/**
 * Decision 1411: the class and object parsers bound the parts of their ids before indexing them, and poll the deadline
 * inside one long id; a class size-limit failure is not hidden behind a description diagram's error.
 */
class ClassIndexBound1411Test {

  private static RenderResult render(String body, Limits lim) {
    return UmlRenderer.builder().limits(lim).build()
        .render(RenderRequest.of("@startuml\n" + body + "@enduml\n").sourceName("f.puml"));
  }

  private static String parts(int n) {
    return "a.".repeat(n - 1) + "a";
  }

  /** With {@code maxExpandedChars} 800 the ids may have 100 parts: 100 draw, 101 are the error at the 101st part's line. */
  @Test
  void classIdPartsAreBounded() {
    assertPartsBounded("class");
  }

  @Test
  void objectIdPartsAreBounded() {
    assertPartsBounded("object");
  }

  @Test
  void anOversizedPackageReportsThePartsLimitBeforeAClassDeclaration() {
    String pkg = "package \"" + parts(101) + "\" {\nclass C\n}\n";
    RenderResult ok = render(pkg, Limits.defaults());
    assertEquals(List.of(), ok.issues());
    assertEquals(1, ok.images().size());

    Limits lim = Limits.defaults().withMaxExpandedChars(800);
    for (String prefix : List.of("", "class First\n", "scale -3\n")) {
      RenderResult r = render(prefix + pkg, lim);
      assertTrue(r.images().isEmpty(), "an image came back");
      int packageLine = prefix.isEmpty() ? 2 : 3;
      assertEquals(List.of(Issue.error("f.puml", packageLine,
          "The names in the diagram have more than 100 dot-separated parts")), r.issues(), prefix);
    }
  }

  @Test
  void nestedActivityPackagesPreserveTheElementAndDepthLimits() {
    String activity = "package A {\npackage B {\npackage C {\npackage D {\nstart\n:Work;\nstop\n}\n}\n}\n}\n";
    Limits defaults = Limits.defaults();
    assertEquals(1, render(activity, defaults).images().size());

    RenderResult elements = render(activity, defaults.withMaxElements(3));
    assertTrue(elements.images().isEmpty());
    assertEquals(List.of(Issue.error("f.puml", 5, "The diagram has more than 3 elements")), elements.issues());

    RenderResult depth = render(activity, defaults.withMaxNestingDepth(3));
    assertTrue(depth.images().isEmpty());
    assertEquals(List.of(Issue.error("f.puml", 5, "The diagram is nested too deeply (more than 3 levels)")),
        depth.issues());
  }

  private static void assertPartsBounded(String keyword) {
    Limits lim = Limits.defaults().withMaxExpandedChars(800);
    String first = "set separator none\n" + keyword + " \"" + parts(99) + "\"\n";
    RenderResult ok = render(first + keyword + " B\n", lim);
    assertEquals(List.of(), ok.issues());
    assertEquals(1, ok.images().size());
    RenderResult over = render(first + keyword + " \"b.c\"\n", lim);
    assertTrue(over.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 4, "The names in the diagram have more than 100 dot-separated parts")),
        over.issues());
  }

  /**
   * The worst single id the default limits let through the preprocessor: 4,000,000 dots (with a larger source limit).
   * Before, the parse built a trie of 4 million nodes (204 MB allocated, more than a 128 MB heap); now it stops before
   * indexing it.
   */
  @Test
  void theWorstIdIsRefusedBeforeItIsIndexed() {
    Limits lim = Limits.defaults().withMaxSourceChars(8 << 20);
    for (String keyword : List.of("class", "object")) {
      RenderResult r = render("set separator none\n" + keyword + " \"" + ".".repeat(4_000_000) + "\"\n", lim);
      assertTrue(r.images().isEmpty(), "an image came back");
      assertEquals(List.of(Issue.error("f.puml", 3,
          "The names in the diagram have more than 524288 dot-separated parts")), r.issues(), keyword);
    }
  }

  /**
   * A clock that is past every deadline from the first read made while an id is being indexed (and stays past). Reads
   * made anywhere else see the real time, so only polling inside the insertion can end the parse.
   */
  private static final class PastInsideTheIndex implements LongSupplier {
    private static final StackWalker WALKER = StackWalker.getInstance();
    private boolean past;

    @Override
    public long getAsLong() {
      if (!past) {
        past = WALKER.walk(s -> s.anyMatch(f -> f.getClassName().equals("org.hl7.fhir.uml.graph.DottedTails")));
      }
      return System.nanoTime() + (past ? Duration.ofDays(1).toNanos() : 0);
    }
  }

  /**
   * One id of 12,000 parts is indexed in one statement; the parse polls the deadline every 4,096 parts within it, so a
   * deadline that passes during the insertion is the budget error, at the block's first line, with no image.
   */
  @Test
  void aLongIdPollsTheDeadline() {
    for (String keyword : List.of("class", "object")) {
      PastInsideTheIndex clock = new PastInsideTheIndex();
      RenderResult r = LayoutClock.with(clock, () -> render("set separator none\n" + keyword + " \"" + parts(12_000)
          + "\"\n", Limits.defaults()));
      assertTrue(clock.past, "nothing polled inside the index");
      assertTrue(r.images().isEmpty(), "an image came back");
      assertEquals(List.of(Issue.error("f.puml", 1, "The layout time budget was exceeded")), r.issues(), keyword);
    }
  }

  /**
   * A block the description parser rejects (its last line) and the class parser reads up to its name limit (the
   * interfaces in a long package): the class parser's size-limit failure is reported, at its line, instead of the
   * description's {@code Syntax Error?} at line 11 (decision 1406 open point 3, decided by 1411).
   */
  @Test
  void aClassLimitFailureIsNotHiddenByADescriptionError() {
    StringBuilder b = new StringBuilder("package \"" + "p".repeat(90) + "\" {\n");
    for (int i = 0; i < 7; i++) {
      b.append("interface C").append(i).append('\n');
    }
    b.append("}\nrectangle {{ nonsense\n");
    RenderResult r = render(b.toString(), Limits.defaults().withMaxExpandedChars(512));
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 7, "The names in the diagram add up to more than 512 characters")),
        r.issues());
  }

  /** The description's error still wins over a class syntax error, as before. */
  @Test
  void aDescriptionErrorStillWinsOverAClassSyntaxError() {
    RenderResult r = render("interface C0\ninterface C1\nrectangle {{ nonsense\n", Limits.defaults());
    assertTrue(r.images().isEmpty());
    assertEquals(1, r.issues().size());
    assertEquals("Syntax Error?", r.issues().get(0).message());
    assertFalse(r.issues().get(0).message().contains("names"));
  }

  /** The parts limit survives the activity fallback too (a class body holding {@code |x|}). */
  @Test
  void thePartsLimitSurvivesTheActivityFallback() {
    Limits lim = Limits.defaults().withMaxExpandedChars(800);
    RenderResult r = render("set separator none\nclass \"" + parts(100) + "\"\nclass D {\n|x|\n}\n", lim);
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(Issue.error("f.puml", 4, "The names in the diagram have more than 100 dot-separated parts")),
        r.issues());
  }
}
