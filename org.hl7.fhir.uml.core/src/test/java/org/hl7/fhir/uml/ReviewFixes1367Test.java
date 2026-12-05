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

import org.hl7.fhir.uml.model.CommonCommandParser;
import org.junit.jupiter.api.Test;

/**
 * Core review fixes of decision 1367 that show at the renderer: the {@code scale -3} dispatch, sequence bound notes,
 * port drawing and the legacy activity layout. The time bounds are generous: they catch a quadratic algorithm, not a
 * slow machine.
 */
class ReviewFixes1367Test {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static RenderResult render(String body) {
    return R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("r1367.puml"));
  }

  private static String firstError(RenderResult r) {
    return r.issues().stream().filter(Issue::isError).map(Issue::message).findFirst().orElse("(no error)");
  }

  private static String svg(String body) {
    RenderResult r = render(body);
    assertFalse(r.hasErrors(), firstError(r));
    return r.images().get(0).svg();
  }

  /** Runs {@code body} and fails when it takes longer than {@code seconds}. */
  private static <T> T within(int seconds, java.util.function.Supplier<T> body) {
    long t0 = System.nanoTime();
    T v = body.get();
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertTrue(ms < seconds * 1000L, "took " + ms + " ms");
    return v;
  }

  // ------------------------------------------------------------------------------------------- 5: scale -> Bob

  @Test
  void aMessageFromAParticipantCalledScaleStaysASequenceMessage() {
    String s = svg("scale -> Bob\nactivate Bob\nBob --> scale : ok");
    // a sequence diagram: lifelines (dashed) for both participants, no class box
    assertTrue(s.contains(">scale<") && s.contains(">Bob<"), s);
    assertTrue(s.contains("stroke-dasharray"), s);
    assertFalse(CommonCommandParser.isScaleLinkFirst("scale -> Bob"));
    assertFalse(CommonCommandParser.isScaleLinkFirst("scale --> Bob"));
    assertFalse(CommonCommandParser.isScaleLinkFirst("scale -[#red]> Bob"));
    assertTrue(CommonCommandParser.isScaleLinkFirst("scale -3"));
    assertTrue(CommonCommandParser.isScaleLinkFirst("scale - 3"));
  }

  @Test
  void scaleMinusThreeStillMakesTheSequenceBlockAClassDiagram() {
    String s = svg("scale -3\nA -> B : hello");
    assertFalse(s.contains("stroke-dasharray"), s);
  }

  // ------------------------------------------------------------------------------------------- 6: bound notes

  private static final java.util.regex.Pattern NOTE = java.util.regex.Pattern.compile(
      "<path d=\"M([-0-9.]+),([-0-9.]+) L[-0-9.]+,([-0-9.]+) L([-0-9.]+),[-0-9.]+ L[^\"]*\" fill=\"#FEFFDD\"");

  /** The first note's {left, top, bottom, right} in the svg. */
  private static double[] note(String svg) {
    java.util.regex.Matcher m = NOTE.matcher(svg);
    assertTrue(m.find(), svg);
    return new double[] {Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2)),
        Double.parseDouble(m.group(3)), Double.parseDouble(m.group(4))};
  }

  private static double frameTop(String svg, int index) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("<rect x=\"[-0-9.]+\" y=\"([-0-9.]+)\" width=\"[-0-9.]+\" "
        + "height=\"[-0-9.]+\" fill=\"none\"").matcher(svg);
    for (int i = 0; i <= index; i++) {
      assertTrue(m.find(), svg);
    }
    return Double.parseDouble(m.group(1));
  }

  @Test
  void aNoteInALaterGroupIsNotBoundToAnEarlierFrame() {
    // spec 21.6: the note binds to a frame only right after its 'end'; here a group opened in between
    String s = svg("A -> B\nalt x\nA -> B\nend\ngroup g\nnote left: N\nA -> B\nend");
    double altTop = frameTop(s, 0);
    assertTrue(Math.abs(note(s)[1] - (altTop + 5)) > 1, "not beside the alt: " + note(s)[1] + " vs " + altTop);
    // right after the end it still binds: 5 below the frame top
    String b = svg("A -> B\nalt x\nA -> B\nend\nnote left: N");
    assertEquals(frameTop(b, 0) + 5, note(b)[1], 0.01);
  }

  @Test
  void aBoundLeftNoteAfterAnEmptyFrameIsNotCutOff() {
    String s = svg("A -> B\nloop x\nend\nnote left: Text");
    double[] n = note(s);
    assertEquals(18, n[0], 0.01); // spec 21.6: the note's left edge is 18
    assertTrue(n[3] < frameLeft(s) - 5, s);
  }

  private static double frameLeft(String svg) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("<rect x=\"([-0-9.]+)\" y=\"[-0-9.]+\" width=\"[-0-9.]+\" "
        + "height=\"[-0-9.]+\" fill=\"none\"").matcher(svg);
    assertTrue(m.find(), svg);
    return Double.parseDouble(m.group(1));
  }

  @Test
  void aTallBoundNoteKeepsTheLifelinesAndCanvasBelowIt() {
    String s = svg("A -> B\nloop x\nA -> B\nend\nnote right\nl1\nl2\nl3\nl4\nl5\nl6\nend note");
    double bottom = note(s)[2];
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("y2=\"([-0-9.]+)\" style=\"stroke:#181818;stroke-width:0.5;"
        + "stroke-dasharray:5,5;").matcher(s);
    assertTrue(m.find(), s);
    assertTrue(Double.parseDouble(m.group(1)) > bottom, "lifeline below the note: " + m.group(1) + " vs " + bottom);
    java.util.regex.Matcher h = java.util.regex.Pattern.compile("height=\"([0-9]+)px\"").matcher(s);
    assertTrue(h.find());
    assertTrue(Integer.parseInt(h.group(1)) > bottom);
  }

  // ------------------------------------------------------------------------------------------- 7: ports

  @Test
  void twentyThousandPortsAreOrderedAndDrawnInNearLinearTime() {
    StringBuilder b = new StringBuilder("@startuml\nallowmixing\ninterface I\ncomponent \"Srv\" as S {\n");
    for (int i = 0; i < 20_000; i++) {
      b.append("  port p").append(i).append('\n');
    }
    b.append("}\n");
    for (int i = 0; i < 20_000; i += 10) {
      b.append('p').append(i).append(" -- I\n");
    }
    b.append("@enduml\n");
    Limits lim = Limits.defaults().withMaxElements(50_000);
    // a port sorted all its siblings and every port scanned every link: 20 s here before, 2 s after
    RenderResult r = within(10, () -> R.render(RenderRequest.of(b.toString()).limits(lim)));
    assertFalse(r.hasErrors(), firstError(r));
    // every port square (the interface circle shares the fill)
    assertTrue(r.images().get(0).svg().split("fill=\"#F1F1F1\"", -1).length - 1 >= 20_000);
  }

  // ------------------------------------------------------------------------------------------- 8: legacy activity

  private static double textY(String svg, String text) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("<text x=\"[-0-9.]+\" y=\"([-0-9.]+)\"[^>]*>"
        + java.util.regex.Pattern.quote(text) + "<").matcher(svg);
    assertTrue(m.find(), text + " in " + svg);
    return Double.parseDouble(m.group(1));
  }

  @Test
  void aLegacySelfArrowDoesNotCollapseTheRowsAfterIt() {
    String s = svg("\"A\" --> \"B\"\n\"B\" --> \"B\"\n\"B\" --> \"C\"\n\"C\" --> \"D\"");
    // one row per down arrow: the self arrow put C and D back on the first row
    assertTrue(textY(s, "A") < textY(s, "B") && textY(s, "B") < textY(s, "C") && textY(s, "C") < textY(s, "D"), s);
  }

  @Test
  void theLegacyLayoutKeepsToTheRenderBudget() {
    StringBuilder b = new StringBuilder("@startuml\n");
    for (int i = 0; i < 40_000; i++) {
      b.append("\"A\" -right-> \"B").append(i).append("\"\n");
    }
    b.append("@enduml\n");
    Limits lim = Limits.defaults().withMaxElements(100_000).withMaxSourceChars(4 << 20)
        .withLayoutBudget(java.time.Duration.ofMillis(500));
    org.hl7.fhir.uml.source.BlockSplitter.Result split = org.hl7.fhir.uml.source.BlockSplitter.split("l.puml",
        b.toString(), lim);
    org.hl7.fhir.uml.preproc.PreprocessResult pre = new org.hl7.fhir.uml.preproc.Preprocessor("l.puml",
        IncludeResolver.none(), lim).preprocess(split.blocks().get(0));
    // the activity renderer alone: the grid placement of 40,000 boxes in one row polls the render's clock
    org.hl7.fhir.uml.activity.ActivityRenderer.Result r = within(8,
        () -> org.hl7.fhir.uml.activity.ActivityRenderer.render(pre, lim));
    // decision 1374 F2: the layout's own timeout stops the run (not an earlier exit that also says "budget"): the
    // renderer reports it as a timeout, with the layout's message, after the parse succeeded
    assertTrue(r.timedOut(), r.issues().toString());
    assertTrue(r.issues().stream().anyMatch(i -> i.message().equals("layout budget exceeded")), r.issues().toString());
    assertTrue(org.hl7.fhir.uml.activity.ActivityParser.parse(pre, lim).outcome()
        == org.hl7.fhir.uml.activity.ActivityParser.Outcome.ACTIVITY, "the parse itself fits the budget");
  }

  /**
   * Decision 1374 F2: a short legacy activity with a slow text measurer polls the clock fewer than 256 times; the
   * layout still checks the deadline after the ranks and before it returns, so it reports the timeout instead of an
   * image drawn after the deadline.
   */
  @Test
  void aShortLegacyActivityChecksItsDeadlineBeforeReturning() {
    Limits lim = Limits.defaults().withLayoutBudget(java.time.Duration.ofMillis(100));
    String src = "@startuml\n\"A\" -right-> \"B\"\n@enduml\n";
    org.hl7.fhir.uml.source.BlockSplitter.Result split = org.hl7.fhir.uml.source.BlockSplitter.split("s.puml", src, lim);
    org.hl7.fhir.uml.preproc.PreprocessResult pre = new org.hl7.fhir.uml.preproc.Preprocessor("s.puml",
        IncludeResolver.none(), lim).preprocess(split.blocks().get(0));
    org.hl7.fhir.uml.text.TextMeasurer jdk = new org.hl7.fhir.uml.text.JdkTextMeasurer();
    org.hl7.fhir.uml.text.TextMeasurer slow = new org.hl7.fhir.uml.text.TextMeasurer() {
      @Override
      public double width(String text, org.hl7.fhir.uml.text.FontSpec font) {
        try {
          Thread.sleep(80);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        }
        return jdk.width(text, font);
      }

      @Override
      public double lineHeight(org.hl7.fhir.uml.text.FontSpec font) {
        return jdk.lineHeight(font);
      }

      @Override
      public double ascent(org.hl7.fhir.uml.text.FontSpec font) {
        return jdk.ascent(font);
      }
    };
    org.hl7.fhir.uml.activity.ActivityRenderer.Result r = org.hl7.fhir.uml.activity.ActivityRenderer.render(pre, lim,
        slow);
    assertTrue(r.timedOut(), "an image came back after the deadline: " + r.issues());
    assertTrue(r.pages().isEmpty());
  }

  /**
   * Decision 1369 S7: through the public renderer, a legacy activity that runs out of the layout budget reports it and
   * does not start the class fallback on a fresh budget; the whole render stays near the budget.
   */
  @Test
  void theRendererStopsALegacyActivityTimeoutWithoutAFreshFallback() {
    StringBuilder b = new StringBuilder("@startuml\n");
    for (int i = 0; i < 40_000; i++) {
      b.append("\"A\" -right-> \"B").append(i).append("\"\n");
    }
    b.append("@enduml\n");
    Limits lim = Limits.defaults().withMaxElements(100_000).withMaxSourceChars(4 << 20)
        .withLayoutBudget(java.time.Duration.ofMillis(500));
    UmlRenderer r = UmlRenderer.builder().limits(lim).build();
    long t0 = System.nanoTime();
    RenderResult res = r.render(RenderRequest.of(b.toString()).sourceName("l.puml"));
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertTrue(firstError(res).contains("budget"), firstError(res));
    assertTrue(ms < 3_000, "took " + ms + " ms");
  }
}
