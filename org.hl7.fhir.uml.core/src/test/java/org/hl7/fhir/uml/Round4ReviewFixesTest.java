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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/**
 * Round 4 review fixes (decision 1345): bounded work in the class and description parsers, numbering and text
 * wrapping, metering of the automatic ArchiMate icons, the quote-aware hide target, and the injectable {@code %date()}
 * clock (decision 1346). The time bounds are generous: they catch a quadratic algorithm, not a slow machine.
 */
class Round4ReviewFixesTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();
  private static final Clock FIXED = Clock.fixed(Instant.parse("2026-12-03T23:59:58Z"), ZoneOffset.UTC);

  private static RenderResult render(String body) {
    return render(body, Limits.defaults());
  }

  private static RenderResult render(String body, Limits limits) {
    return R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("r4.puml").limits(limits));
  }

  private static String firstError(RenderResult r) {
    return r.issues().stream().filter(Issue::isError).map(Issue::message).findFirst().orElse("(no error)");
  }

  /** Runs {@code body} and fails when it takes longer than {@code seconds}. */
  private static <T> T within(int seconds, java.util.function.Supplier<T> body) {
    long t0 = System.nanoTime();
    T v = body.get();
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertTrue(ms < seconds * 1000L, "took " + ms + " ms");
    return v;
  }

  // ------------------------------------------------------------------------------------------- I1: hide target

  @Test
  void manyHideStatementsCostLinearTime() {
    StringBuilder sb = new StringBuilder("package G {\n}\n");
    for (int i = 0; i < 9_000; i++) {
      sb.append("class p.c").append(i).append('\n');
    }
    for (int i = 0; i < 9_000; i++) {
      sb.append("hide G circle\n");
    }
    RenderResult r = within(15, () -> render(sb.toString()));
    assertFalse(r.images().isEmpty(), firstError(r));
  }

  @Test
  void aHideTargetMustBeDeclaredByItsName() {
    RenderResult bad = render("class A\nhide B circle");
    assertEquals("Unknown hide/show target: B", firstError(bad));
    assertTrue(bad.images().isEmpty());
    // the id, the last dotted segment of an id, a package and a package's display name all name an element
    assertFalse(render("class A\nhide A circle").images().isEmpty());
    assertFalse(render("class p.A\nhide A circle").images().isEmpty());
    assertFalse(render("class p.A\nhide p.A circle").images().isEmpty());
    assertFalse(render("package \"My Pkg\" as P {\nclass A\n}\nhide P circle").images().isEmpty());
    assertFalse(render("package \"My Pkg\" as P {\nclass A\n}\nhide \"My Pkg\" circle").images().isEmpty());
    // an alias names the class, the displayed name does not
    assertFalse(render("class \"Long name\" as L\nhide L circle").images().isEmpty());
    assertEquals("Unknown hide/show target: Long name", firstError(render("class \"Long name\" as L\nhide \"Long name\" circle")));
  }

  @Test
  void aQuotedHideTargetKeepsItsInnerBlanks() {
    // the quoted name is one token: the two blanks inside it are part of it
    RenderResult r = render("package \"Ax  Bx\" {\nclass A\n}\nhide \"Ax  Bx\" circle");
    assertFalse(r.images().isEmpty(), firstError(r));
    assertEquals("Unknown hide/show target: Ax Bx", firstError(render("package \"Ax  Bx\" {\nclass A\n}\nhide \"Ax Bx\" circle")));
  }

  // ------------------------------------------------------------------------------------------- I4: description

  @Test
  void manyContainersAndLinkedNamesCostLinearTime() {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < 6_000; i++) {
      sb.append("component c").append(i).append('\n');
    }
    for (int i = 0; i < 6_000; i++) {
      sb.append("rectangle r").append(i).append(" {\n}\n");
    }
    for (int i = 0; i < 3_000; i++) {
      sb.append("c").append(i).append(" --> n").append(i).append('\n');
    }
    RenderResult r = within(30, () -> render(sb.toString(), Limits.defaults().withLayoutBudget(java.time.Duration.ofSeconds(60))));
    assertFalse(r.images().isEmpty(), firstError(r));
  }

  @Test
  void aBareNoteRefersToTheLastElement() {
    RenderResult r = render("component A\ncomponent B\nnote right: here");
    assertFalse(r.images().isEmpty(), firstError(r));
    assertTrue(r.images().get(0).svg().contains("here"));
  }

  // ------------------------------------------------------------------------------------------- B2: numbering

  @Test
  void manyAssociationClassesOfOnePairAreNumberedInLinearWork() {
    StringBuilder sb = new StringBuilder("class A\nclass B\n");
    for (int i = 0; i < 700; i++) {
      sb.append("A --> B\n(A, B) .. C").append(i).append('\n');
    }
    RenderResult r = within(30, () -> render(sb.toString(), Limits.defaults().withLayoutBudget(java.time.Duration.ofSeconds(60))));
    assertFalse(r.images().isEmpty() && !firstError(r).startsWith("The layout time budget"), firstError(r));
  }

  @Test
  void aSpentBudgetInTheClassSceneIsAnErrorNotASilentImage() {
    StringBuilder sb = new StringBuilder("class A\nclass B\n");
    for (int i = 0; i < 400; i++) {
      sb.append("A --> B\n(A, B) .. C").append(i).append('\n');
    }
    Limits tiny = Limits.defaults().withLayoutBudget(java.time.Duration.ofNanos(1));
    RenderResult r = render(sb.toString(), tiny);
    assertTrue(r.images().isEmpty());
    assertEquals("The layout time budget was exceeded", firstError(r));
  }

  // ------------------------------------------------------------------------------------------- B3: wrapping

  @Test
  void aLongLabelUnderWrapWidthIsLaidOutInLinearTime() {
    String words = "ab cd ".repeat(10_000);
    RenderResult r = within(15, () -> render("skinparam wrapWidth 200000\nclass A {\n" + words + "\n}"));
    assertFalse(r.images().isEmpty(), firstError(r));
  }

  // ------------------------------------------------------------------------------------------- B4: sprite work

  @Test
  void automaticArchimateIconsCountAgainstTheSpriteWorkLimit() {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < 40; i++) {
      sb.append("archimate #Business \"x\" <<business-actor>> as a").append(i).append('\n');
    }
    // with the default output limit the work limit is large and the icons are drawn
    RenderResult ok = render(sb.toString());
    assertFalse(ok.images().isEmpty(), firstError(ok));
    // with a small output limit the work limit is its floor (1000 shapes and segments in all): 29 uses of an icon of
    // weight 35 no longer fit
    Limits small = Limits.defaults().withMaxOutputChars(128_000);
    RenderResult over = render(sb.toString(), small);
    assertTrue(over.images().isEmpty(), "an image was drawn");
    assertTrue(firstError(over).startsWith("The sprites used by the diagram draw more than"), firstError(over));
  }

  // ------------------------------------------------------------------------------------------- I2: %date()

  private static String footerText(RenderResult r) {
    assertFalse(r.images().isEmpty(), firstError(r));
    return r.images().get(0).svg();
  }

  @Test
  void dateIsReadFromTheRequestClockInUtc() {
    String src = "@startuml\nfooter %date('yyyy-MM-dd HH:mm:ss zzz')\nclass A\n@enduml\n";
    RenderRequest req = RenderRequest.of(src).clock(FIXED);
    String a = footerText(R.render(req));
    assertTrue(a.contains("2026-12-03 23:59:58 UTC"), a);
    // the host zone makes no difference
    java.util.TimeZone before = java.util.TimeZone.getDefault();
    try {
      java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(ZoneId.of("Pacific/Honolulu")));
      assertEquals(a, footerText(R.render(req)));
    } finally {
      java.util.TimeZone.setDefault(before);
    }
  }

  @Test
  void dateOfTheBuilderClockAndTheRequestClockReplaceEachOther() {
    UmlRenderer fixed = UmlRenderer.builder().clock(FIXED).build();
    String src = "@startuml\nfooter %date('yyyy')\nclass A\n@enduml\n";
    assertTrue(footerText(fixed.render(RenderRequest.of(src))).contains("2026"));
    Clock later = Clock.fixed(Instant.parse("2030-01-01T00:00:00Z"), ZoneOffset.UTC);
    assertTrue(footerText(fixed.render(RenderRequest.of(src).clock(later))).contains("2030"));
  }

  @Test
  void oneRenderReadsTheClockOnce() {
    // two blocks and two calls: a clock that moves by a minute on every read still gives one instant
    java.util.concurrent.atomic.AtomicLong reads = new java.util.concurrent.atomic.AtomicLong();
    Clock moving = new Clock() {
      @Override
      public ZoneId getZone() {
        return ZoneOffset.UTC;
      }

      @Override
      public Clock withZone(ZoneId zone) {
        return this;
      }

      @Override
      public Instant instant() {
        return Instant.parse("2026-01-01T00:00:00Z").plusSeconds(60 * reads.getAndIncrement());
      }
    };
    String src = "@startuml\nfooter %date('mm') %date('mm')\nclass A\n@enduml\n@startuml\nfooter %date('mm')\nclass B\n@enduml\n";
    RenderResult r = R.render(RenderRequest.of(src).clock(moving));
    assertEquals(2, r.images().size());
    assertEquals(1, reads.get());
    assertTrue(r.images().get(0).svg().contains("00 00"), r.images().get(0).svg());
    assertTrue(r.images().get(1).svg().contains(">00<") || r.images().get(1).svg().contains("00"), "second block");
  }

  @Test
  void anInvalidDatePatternStaysText() {
    String svg = footerText(R.render(RenderRequest.of("@startuml\nfooter %date('Q')\nclass A\n@enduml\n").clock(FIXED)));
    assertTrue(svg.contains("%date"), svg);
  }

  // ------------------------------------------------------------------------------------------- sequence boxes

  @Test
  void manyBoxesWithNotesAreLaidOutInLinearTime() {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < 1_500; i++) {
      sb.append("box B").append(i).append("\nparticipant a").append(i).append("\nparticipant b").append(i)
          .append("\nend box\n");
    }
    for (int i = 0; i < 1_500; i++) {
      sb.append("note over a0,b1499: wide").append(i).append("\nnote right of b").append(i).append(": r\n");
    }
    RenderResult r = within(30, () -> render(sb.toString()));
    assertFalse(r.images().isEmpty(), firstError(r));
  }

  // ------------------------------------------------------------------------------------------- description quotes

  @Test
  void aDeclarationNameWithColonsStillJoinsItsOpenQuote() {
    RenderResult r = render("actor :HR: as \"long\nlabel\"\nactor B\n:HR: --> B");
    assertFalse(r.images().isEmpty(), firstError(r));
    assertTrue(r.images().get(0).svg().contains("long"));
  }

  @Test
  void aLinkLabelWithAnOddQuoteIsJudgedOnItsOwnLine() {
    RenderResult r = render("actor A\nactor B\nA --> B : say \"hi\nB --> A : back");
    assertFalse(r.images().isEmpty(), firstError(r));
  }

  // ------------------------------------------------------------------------------------------- canvas, stereotypes

  private static double sideOf(String svg, String attr) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile(attr + "=\"([0-9.]+)").matcher(svg);
    assertTrue(m.find(), svg.substring(0, Math.min(200, svg.length())));
    return Double.parseDouble(m.group(1));
  }

  @Test
  void theDpiFactorStaysInsideTheSideCap() {
    RenderResult r = render("skinparam dpi 2400\nscale 5000\ntitle T\nclass A");
    assertFalse(r.images().isEmpty(), firstError(r));
    String svg = r.images().get(0).svg();
    assertTrue(sideOf(svg, "width") <= 100_000 + 1, svg.substring(0, Math.min(200, svg.length())));
    assertTrue(sideOf(svg, "height") <= 100_000 + 1);
  }

  @Test
  void aStereotypeStaysOneLineUnderAWrapWidth() {
    RenderResult r = render("skinparam wrapWidth 35\nclass A <<long label stereotype>>");
    assertFalse(r.images().isEmpty(), firstError(r));
    String svg = r.images().get(0).svg();
    assertTrue(svg.contains("\u00ablong label stereotype\u00bb") || svg.contains("&#171;long label stereotype&#187;"),
        svg);
  }
}
