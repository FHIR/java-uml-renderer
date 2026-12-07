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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.junit.jupiter.api.Test;

/**
 * The first external review's findings (decisions 1440 to 1443): issue codes, portable image names, the total time
 * budget, out-of-memory errors and id prefixes.
 */
class ExternalReviewTest {

  private static final UmlRenderer R = UmlRenderer.builder().textMeasurer(BuiltInTextMeasurer.instance()).build();

  private static final String SHADOWED = "skinparam shadowing true\nstart\n:A;\nstop\n";
  private static final String GRADIENT = ":D; <<#pink|lightblue>>\n";
  private static final String CLASSES = "class A\nclass B\nA --> B\n";

  private static String uml(String name, String body) {
    return "@startuml" + (name == null ? "" : " " + name) + "\n" + body + "@enduml\n";
  }

  private static RenderResult render(RenderRequest request) {
    return R.render(request);
  }

  private static RenderRequest request(String source) {
    return RenderRequest.of(source).sourceName("flow.puml");
  }

  private static List<Issue.Code> codes(RenderResult r) {
    return r.issues().stream().map(Issue::code).toList();
  }

  // Issue codes and image names (decision 1440)

  @Test
  void anImageGeneratedTwiceIsReportedWithItsCode() {
    RenderResult r = render(request(uml("same", "A -> B\n") + uml("same", "B -> A\n")));
    assertEquals(1, r.images().size());
    assertEquals(List.of(Issue.Code.IMAGE_NAME_REUSED), codes(r));
    assertEquals(Issue.Severity.WARNING, r.issues().get(0).severity());
  }

  @Test
  void charactersNotAllowedInFileNamesBecomeUnderscoresWithAWarning() {
    RenderResult r = render(request(uml("\"UseCase 1: ePRO\"", "A -> B\n") + uml("con", "A -> B\n")
        + uml("plain", "A -> B\n")));
    assertEquals(List.of("UseCase 1_ ePRO.svg", "con_.svg", "plain.svg"),
        r.images().stream().map(RenderedImage::name).toList());
    assertEquals(List.of(Issue.Code.IMAGE_NAME_CHANGED, Issue.Code.IMAGE_NAME_CHANGED), codes(r));
    assertEquals(new Issue(Issue.Severity.WARNING, "flow.puml", 1, "The image name \"UseCase 1: ePRO\" is not "
        + "allowed as a file name on every platform; the image is named "
        + "\"UseCase 1_ ePRO.svg\"", Issue.Code.IMAGE_NAME_CHANGED), r.issues().get(0));
  }

  @Test
  void aChangedSourceStemIsReportedOnce() {
    RenderResult r = R.render(RenderRequest.of(uml(null, "A -> B\n") + uml(null, "B -> A\n")).sourceName("a|b.puml"));
    assertEquals(List.of("a_b.svg", "a_b_001.svg"), r.images().stream().map(RenderedImage::name).toList());
    assertEquals(List.of(Issue.Code.IMAGE_NAME_CHANGED), codes(r));
    assertEquals(0, r.issues().get(0).line());
  }

  @Test
  void aDeviceNameStemIsNumberedAfterItsUnderscore() {
    RenderResult r = R.render(RenderRequest.of(uml(null, "A -> B\n") + uml(null, "B -> A\n")).sourceName("con.puml"));
    assertEquals(List.of("con_.svg", "con__001.svg"), r.images().stream().map(RenderedImage::name).toList());
  }

  @Test
  void aNameTooLongForAFileNameIsAnErrorWithoutAnImage() {
    String longName = "n".repeat(252);
    RenderResult r = render(request(uml(longName, "A -> B\n") + uml("n".repeat(251), "A -> B\n")));
    assertEquals(List.of("n".repeat(251) + ".svg"), r.images().stream().map(RenderedImage::name).toList());
    assertEquals(List.of(Issue.Code.IMAGE_NAME_TOO_LONG), codes(r));
    assertTrue(r.issues().get(0).isError());
    assertEquals(1, r.issues().get(0).line());
  }

  @Test
  void aBlockWithoutAnImageTakesNoPrefixNumber() {
    RenderResult r = render(request(uml("n".repeat(252), "A -> B\n") + uml("ok", SHADOWED)).idPrefix(IdPrefix.of("p_")));
    assertEquals(List.of("ok.svg"), r.images().stream().map(RenderedImage::name).toList());
    String svg = r.images().get(0).svg();
    assertFalse(all(ID, svg).isEmpty(), svg);
    assertTrue(all(ID, svg).stream().allMatch(id -> id.startsWith("p_") && !id.startsWith("p_2-")), svg);
  }

  @Test
  void aBudgetErrorHasItsCode() {
    TextMeasurer slow = slowOn("SLOW", null);
    RenderResult r = UmlRenderer.builder().textMeasurer(slow).limits(Limits.defaults()
        .withLayoutBudget(Duration.ofMillis(50))).build().render(request(uml(null, "A -> B : SLOW\n")
        + uml(null, CLASSES)));
    assertTrue(codes(r).contains(Issue.Code.TIME_BUDGET_EXCEEDED), r.issues().toString());
    assertFalse(codes(r).contains(Issue.Code.TOTAL_TIME_BUDGET_EXCEEDED));
  }

  // Out of memory (decision 1441)

  @Test
  void anOutOfMemoryErrorIsNotTurnedIntoAnIssue() {
    TextMeasurer failing = measurer(text -> {
      throw new OutOfMemoryError("test");
    });
    UmlRenderer r = UmlRenderer.builder().textMeasurer(failing).build();
    assertThrows(OutOfMemoryError.class, () -> r.render(request(uml(null, "A -> B : x\n"))));
  }

  @Test
  void anotherInternalFailureIsStillAnIssueWithItsCode() {
    TextMeasurer failing = measurer(text -> {
      throw new IllegalStateException("test");
    });
    RenderResult r = UmlRenderer.builder().textMeasurer(failing).build().render(request(uml(null, "A -> B : x\n")));
    assertTrue(r.images().isEmpty());
    assertEquals(List.of(Issue.Code.INTERNAL_ERROR), codes(r), r.issues().toString());
  }

  // The total time budget (decision 1441)

  @Test
  void aRenderAfterTheTotalBudgetRanOutDrawsNothing() {
    AtomicLong now = new AtomicLong(System.nanoTime());
    RenderResult r = LayoutClock.with(now::get, () -> {
      RenderBudget budget = RenderBudget.startingNow(Duration.ofSeconds(1));
      now.addAndGet(Duration.ofSeconds(2).toNanos());
      assertTrue(budget.exhausted());
      assertEquals(Duration.ZERO, budget.remaining());
      return render(request(uml(null, "A -> B\n")).budget(budget));
    });
    assertTrue(r.images().isEmpty());
    assertEquals(List.of(Issue.error(Issue.Code.TOTAL_TIME_BUDGET_EXCEEDED, "flow.puml", 0,
        "The total time budget was exceeded")), r.issues());
  }

  @Test
  void theTotalBudgetStopsTheBlocksAfterItRunsOut() {
    AtomicLong now = new AtomicLong(System.nanoTime());
    TextMeasurer jump = slowOn("JUMP", now);
    RenderResult r = LayoutClock.with(now::get, () -> {
      RenderBudget budget = RenderBudget.startingNow(Duration.ofSeconds(10));
      UmlRenderer renderer = UmlRenderer.builder().textMeasurer(jump).budget(budget).build();
      return renderer.render(request(uml("first", "A -> B\n") + uml("second", "A -> B : JUMP\n")
          + uml("third", CLASSES) + "@startjson\n{\"a\": 1}\n@endjson\n"));
    });
    assertEquals(List.of("first.svg"), r.images().stream().map(RenderedImage::name).toList(), r.issues().toString());
    assertFalse(r.issues().isEmpty());
    for (Issue i : r.issues()) {
      assertEquals(Issue.Code.TOTAL_TIME_BUDGET_EXCEEDED, i.code(), r.issues().toString());
    }
    assertEquals(List.of(7, 12), r.issues().stream().map(Issue::line).filter(l -> l > 4).toList());
  }

  @Test
  void aBlockThatFinishesAfterTheTotalBudgetHasNoImage() {
    AtomicLong now = new AtomicLong(System.nanoTime());
    TextMeasurer jump = slowOn("JUMP", now);
    RenderResult r = LayoutClock.with(now::get, () -> {
      RenderBudget budget = RenderBudget.startingNow(Duration.ofSeconds(10));
      UmlRenderer renderer = UmlRenderer.builder().textMeasurer(jump).budget(budget)
          .limits(Limits.defaults().withLayoutBudget(Duration.ofMinutes(10))).build();
      return renderer.render(request(uml("first", "A -> B : JUMP\n")));
    });
    assertTrue(r.images().isEmpty(), r.issues().toString());
    assertEquals(List.of(Issue.Code.TOTAL_TIME_BUDGET_EXCEEDED), codes(r), r.issues().toString());
    assertEquals(1, r.issues().get(0).line());
  }

  @Test
  void anEarlierBlocksOwnBudgetErrorKeepsItsCodeWhenTheTotalRunsOutLater() {
    AtomicLong now = new AtomicLong(System.nanoTime());
    TextMeasurer jump = slowOn("JUMP", now);
    RenderResult r = LayoutClock.with(now::get, () -> {
      RenderBudget budget = RenderBudget.startingNow(Duration.ofSeconds(30));
      UmlRenderer renderer = UmlRenderer.builder().textMeasurer(jump).budget(budget)
          .limits(Limits.defaults().withLayoutBudget(Duration.ofSeconds(5))).build();
      return renderer.render(request(uml("first", "A -> B : JUMP\n") + "@startjson\n{\"a\": \"JUMP\"}\n@endjson\n"));
    });
    assertTrue(r.images().isEmpty(), r.issues().toString());
    assertEquals(List.of(Issue.Code.TIME_BUDGET_EXCEEDED, Issue.Code.TOTAL_TIME_BUDGET_EXCEEDED), codes(r),
        r.issues().toString());
  }

  @Test
  void aRequestBudgetReplacesTheRenderersAndBudgetsAreChecked() {
    AtomicLong now = new AtomicLong(System.nanoTime());
    RenderResult r = LayoutClock.with(now::get, () -> {
      RenderBudget spent = RenderBudget.startingNow(Duration.ofSeconds(1));
      RenderBudget plenty = RenderBudget.startingNow(Duration.ofMinutes(10));
      now.addAndGet(Duration.ofSeconds(2).toNanos());
      assertTrue(spent.exhausted());
      assertFalse(plenty.exhausted());
      assertEquals(Duration.ofMinutes(10), plenty.total());
      UmlRenderer renderer = UmlRenderer.builder().budget(spent).build();
      assertTrue(renderer.render(request(uml(null, "A -> B\n"))).images().isEmpty(), "the renderer's budget is spent");
      return renderer.render(request(uml(null, "A -> B\n")).budget(plenty));
    });
    assertEquals(1, r.images().size(), r.issues().toString());
    assertThrows(IllegalArgumentException.class, () -> RenderBudget.startingNow(Duration.ZERO));
    assertThrows(IllegalArgumentException.class, () -> RenderBudget.startingNow(Duration.ofSeconds(-1)));
  }

  // Id prefixes (decision 1442)

  private static final Pattern ID = Pattern.compile(" id=\"([^\"]*)\"");
  private static final Pattern REF = Pattern.compile("url\\(#([^)]*)\\)|data-entity-(?:uid|1|2)=\"([^\"]*)\"");

  private static List<String> all(Pattern p, String svg) {
    List<String> out = new ArrayList<>();
    Matcher m = p.matcher(svg);
    while (m.find()) {
      out.add(m.group(1) != null ? m.group(1) : m.group(2));
    }
    return out;
  }

  private static String source() {
    return uml("shadow", SHADOWED) + uml("grad", GRADIENT) + uml("classes", CLASSES);
  }

  @Test
  void offIsTheDefaultAndLeavesIdsAsTheyWere() {
    RenderResult plain = render(request(source()));
    RenderResult off = render(request(source()).idPrefix(IdPrefix.off()));
    assertEquals(plain.images(), off.images());
    String svg = plain.images().get(0).svg();
    assertTrue(svg.contains(" id=\"f1\"") && svg.contains("url(#f1)"), svg);
  }

  @Test
  void autoPrefixesEveryIdAndEveryReferenceWithTheImageName() {
    RenderResult r = render(request(source()).idPrefix(IdPrefix.auto()));
    assertEquals(3, r.images().size(), r.issues().toString());
    Set<String> seen = new HashSet<>();
    int refs = 0;
    for (RenderedImage image : r.images()) {
      String prefix = image.name().replace(".svg", "") + "-";
      List<String> ids = all(ID, image.svg());
      assertFalse(ids.isEmpty(), image.name());
      for (String id : ids) {
        assertTrue(id.startsWith(prefix), image.name() + ": " + id);
        assertTrue(seen.add(id), "id " + id + " is in two images");
      }
      for (String ref : all(REF, image.svg())) {
        assertTrue(ref.startsWith(prefix), image.name() + ": " + ref);
        refs++;
      }
    }
    assertTrue(refs >= 4, "a filter, a gradient and two link ends are referenced");
    assertTrue(r.images().get(0).svg().contains("filter=\"url(#shadow-f1)\""));
    assertTrue(r.images().get(1).svg().contains("url(#grad-g1)"));
  }

  @Test
  void autoIsStableAndUniquePerPage() {
    String paged = uml(null, "A -> B\nnewpage\nB -> A\n");
    RenderResult a = R.render(RenderRequest.of(paged).sourceName("seq.puml").idPrefix(IdPrefix.auto()));
    RenderResult b = R.render(RenderRequest.of(paged).sourceName("seq.puml").idPrefix(IdPrefix.auto()));
    assertEquals(a.images(), b.images(), "the same name gives the same ids");
    assertEquals(List.of("seq.svg", "seq_001.svg"), a.images().stream().map(RenderedImage::name).toList());
    for (RenderedImage image : a.images()) {
      String prefix = image.name().replace(".svg", "") + "-";
      all(ID, image.svg()).forEach(id -> assertTrue(id.startsWith(prefix), image.name() + ": " + id));
    }
  }

  @Test
  void aValuePrefixIsUsedAsGivenAndNumberedForLaterImages() {
    RenderResult r = render(request(source()).idPrefix(IdPrefix.of("p_")));
    List<String> prefixes = List.of("p_", "p_2-", "p_3-");
    for (int k = 0; k < 3; k++) {
      String svg = r.images().get(k).svg();
      String prefix = prefixes.get(k);
      List<String> names = new ArrayList<>(all(ID, svg));
      names.addAll(all(REF, svg));
      assertFalse(names.isEmpty(), svg);
      for (String name : names) {
        assertTrue(name.startsWith(prefix) && (k > 0 || !name.matches("p_[23]-.*")), prefix + " " + name);
      }
    }
    UmlRenderer viaBuilder = UmlRenderer.builder().textMeasurer(BuiltInTextMeasurer.instance())
        .idPrefix(IdPrefix.of("q")).build();
    assertTrue(viaBuilder.render(request(uml(null, SHADOWED))).images().get(0).svg().contains("url(#qf1)"));
  }

  @Test
  void autoPrefixesAreValidIdsForAnyName() {
    assertEquals("flow-", IdPrefix.auto("flow.svg"));
    assertEquals("flow_001-", IdPrefix.auto("flow_001.svg"));
    String spaced = IdPrefix.auto("UseCase 1.svg");
    assertTrue(spaced.matches("UseCase_1_[0-9a-f]{8}-"), spaced);
    assertFalse(spaced.equals(IdPrefix.auto("UseCase_1.svg")), "a replaced character changes the prefix");
    assertTrue(IdPrefix.auto("001.svg").matches("_001_[0-9a-f]{8}-"), IdPrefix.auto("001.svg"));
    assertEquals("UseCase_1_9f063c4b-", spaced, "the hash in the javadoc example");
    assertNotEquals(IdPrefix.auto("1.svg"), IdPrefix.auto("_1.svg"), "a _ in front changes the prefix");
    assertNotEquals(IdPrefix.auto("-a.svg"), IdPrefix.auto("_-a.svg"));
    assertTrue(IdPrefix.auto("\u56fe.svg").matches("__[0-9a-f]{8}-"), IdPrefix.auto("\u56fe.svg"));
    for (String bad : List.of("", "1a", "-a", "a b", "a\"", "a.b")) {
      assertThrows(IllegalArgumentException.class, () -> IdPrefix.of(bad), bad);
    }
    assertEquals(IdPrefix.Mode.VALUE, IdPrefix.of("ok_1-").mode());
    assertEquals("ok_1-", IdPrefix.of("ok_1-").value());
  }

  // helpers

  private interface Width {
    double width(String text);
  }

  private static TextMeasurer measurer(Width width) {
    TextMeasurer base = BuiltInTextMeasurer.instance();
    return new TextMeasurer() {
      @Override
      public double width(String text, FontSpec font) {
        width.width(text);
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
  }

  /** Measuring {@code trigger} sleeps 200 ms, or, with a clock, moves it 20 s forward. */
  private static TextMeasurer slowOn(String trigger, AtomicLong clock) {
    return measurer(text -> {
      if (text.equals(trigger)) {
        if (clock != null) {
          clock.addAndGet(Duration.ofSeconds(20).toNanos());
        } else {
          try {
            Thread.sleep(200);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
        }
      }
      return 0;
    });
  }
}
