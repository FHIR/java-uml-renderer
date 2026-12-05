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
package org.hl7.fhir.uml.sequence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.text.FontGeometryEvidence;
import org.junit.jupiter.api.Test;

class SequenceRendererTest {

  private static SequenceRenderer.Result render(String body) {
    String text = "@startuml\n" + body + "\n@enduml\n";
    Limits limits = Limits.defaults();
    BlockSplitter.Result split = BlockSplitter.split("t.puml", text, limits);
    assertEquals(1, split.blocks().size());
    PreprocessResult pr = new Preprocessor("t.puml", (including, target) -> IncludeResolver.Result.notFound(), limits)
        .preprocess(split.blocks().get(0));
    return SequenceRenderer.render(pr, limits);
  }

  private static String svg(String body) {
    SequenceRenderer.Result r = render(body);
    assertEquals(ParseResult.Outcome.SEQUENCE, r.outcome(), r.issues().toString());
    assertEquals(1, r.pages().size());
    return r.pages().get(0).svg();
  }

  @Test
  void aSimpleExchangeIsDrawnWithMarkers() {
    String s = svg("A -> B : hello\nB --> A : back");
    assertTrue(s.contains("data-diagram-type=\"SEQUENCE\""));
    assertTrue(s.contains("class=\"participant participant-head\""));
    assertTrue(s.contains("class=\"participant participant-tail\""));
    assertTrue(s.contains("class=\"participant-lifeline\""));
    assertTrue(s.contains("class=\"message\""));
    assertTrue(s.contains("data-entity-1=\"part1\" data-entity-2=\"part2\""));
    assertTrue(s.contains("stroke-dasharray:2,2"));
  }

  @Test
  void hideFootboxRemovesTheTails() {
    String s = svg("hide footbox\nA -> B : x");
    assertFalse(s.contains("participant-tail"));
  }

  @Test
  void newpageGivesOneImagePerPage() {
    SequenceRenderer.Result r = render("A -> B : one\nnewpage\nB -> A : two\nnewpage\nA -> B : three");
    assertEquals(3, r.pages().size());
  }

  @Test
  void groupsDividersDelaysAndNotesRender() {
    String s = svg("A -> B : go\nalt ok\nB --> A : fine\nelse failed\nB --> A : bad\nend\n== split ==\n...\nnote right of B : n\n"
        + "ref over A, B : r\nactivate B\nB -> B : self\ndeactivate B");
    assertTrue(s.contains("alt"));
    assertTrue(s.contains("split"));
    assertTrue(s.contains("stroke-dasharray:1,4"));
  }

  @Test
  void aStrictUmlDiagramHasNoFootbox() {
    assertFalse(svg("skinparam style strictuml\nA -> B : x").contains("participant-tail"));
  }

  @Test
  void aWrapWidthSplitsTheLabelIntoWords() {
    String s = svg("skinparam maxMessageSize 60\nA -> B : a message label with several words");
    assertTrue(s.contains(">message</text>"));
  }

  @Test
  void anUnnamedSkinparamBlockIsApplied() {
    String s = svg("skinparam {\nParticipantBackgroundColor #123456\n}\nA -> B : x");
    assertTrue(s.contains("fill=\"#123456\""));
  }

  @Test
  void defaultFontSizeReachesNotesAndRefs() {
    String s = svg("skinparam defaultFontSize 20\nA -> B : x\nnote over B : n\nref over A : r");
    assertTrue(s.contains("font-size=\"20\"") && !s.contains("font-size=\"13\""), s);
  }

  @Test
  void roundCornerRoundsGroupFramesAndNotes() {
    String s = svg("skinparam roundCorner 10\nA -> B : x\nopt c\nB -> A : y\nend\nnote over A : n");
    assertTrue(s.contains("rx=\"5\""));
    assertTrue(s.contains("A5,5,0,0,1"), s);
  }

  @Test
  void aGradientNoteFillBecomesALinearGradient() {
    String s = svg("skinparam noteBackgroundColor #e0e5f0-#d1d9e6\nA -> B : x\nnote over A : n");
    assertTrue(s.contains("<linearGradient"), s);
    assertTrue(s.contains("fill=\"url(#"), s);
  }

  @Test
  void aPageColourIsAlsoDrawnAsARectangle() {
    String s = svg("skinparam backgroundColor #f5f5f5\nA -> B : x");
    assertTrue(s.contains("<rect x=\"0\" y=\"0\""), s);
  }

  @Test
  void multiLevelAutonumbersAreCounted() {
    String s = svg("autonumber 1.1.1\nA -> B : a\nautonumber inc A\nA -> B : b\nautonumber inc B\nA -> B : c");
    assertTrue(s.contains(">1.1.1</text>") && s.contains(">2.1.1</text>") && s.contains(">2.2.1</text>"), s);
  }

  @Test
  void aNumberFormatWithoutDigitsShowsThePlainNumberAndColours() {
    String s = svg("autonumber \"<b>\"\nA -> B : a");
    assertTrue(s.contains("font-weight=\"700\"") && s.contains(">1</text>"), s);
    String c = svg("autonumber \"<font color=red><b>00\"\nA -> B : a");
    assertTrue(c.contains("fill=\"#F00\"") && c.contains(">01</text>"), c);
  }

  @Test
  void participantIdsKeepOnlyPlainCharactersInQualifiedNames() {
    String s = svg("participant \"Eigene Gemeinschaft\\nA\"\nparticipant \"Caf\u00e9\"\n\"Eigene Gemeinschaft\\nA\" -> \"Caf\u00e9\" : m");
    assertTrue(s.contains("data-qualified-name=\"Eigene Gemeinschaft.nA\""), s);
    assertTrue(s.contains("data-qualified-name=\"Caf.\""), s);
  }

  @Test
  void actorStylesAwesomeAndHollowDrawTheirFigures() {
    String awe = svg("skinparam actorStyle awesome\nactor A\nA -> B : x");
    assertTrue(awe.contains("rx=\"16\" ry=\"16\""), awe);
    String hol = svg("skinparam actorStyle hollow\nactor A\nA -> B : x");
    assertTrue(hol.contains("rx=\"4.5\" ry=\"4.5\""), hol);
  }

  @Test
  void elseColoursFillTheirBranchesWithTheColourAlpha() {
    String s = svg("A -> B : x\ngroup #0F9ED525 alt: one\nB -> A : y\nelse #E9713235 two\nA -> B : z\nend");
    assertTrue(s.contains("fill=\"#E97132\" fill-opacity=\"0.208\""), s);
    assertTrue(s.contains("fill=\"#0F9ED5\" fill-opacity=\"0.145\""), s);
  }

  @Test
  void aBoxReachesTheLifelineEnd() {
    String s = svg("box \"b\"\nparticipant A\nend box\nA -> A : x\nA -> A : y");
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("<rect [^>]*height=\"([0-9.]+)\" fill=\"#DDD\"").matcher(s);
    assertTrue(m.find());
    assertTrue(Double.parseDouble(m.group(1)) > 100, s);
  }

  @Test
  void anotherDiagramKindIsNotRenderedHere() {
    SequenceRenderer.Result r = render("class A\nclass B");
    assertTrue(r.pages().isEmpty());
  }

  @Test
  void garbageNeverThrows() {
    String[] bits = {"A", "B", "->", "-->", "<-", "->x", "->>", "[->", "->]", ":", "x", "note", "over", "of", "left",
        "right", "alt", "else", "end", "loop", "group", "activate", "deactivate", "destroy", "create", "return",
        "autonumber", "...", "==", "newpage", "ref", "box", "skinparam", "maxMessageSize", "10", "\"q\"", "as", "[[",
        "]]", "{", "}", "\\n", "#red", "<<s>>", "++", "--", "**", "!!", "hide", "footbox", "title", "teoz", "&"};
    Random rnd = new Random(7);
    for (int round = 0; round < 150; round++) {
      StringBuilder b = new StringBuilder();
      int lines = 1 + rnd.nextInt(10);
      for (int i = 0; i < lines; i++) {
        int words = 1 + rnd.nextInt(6);
        for (int w = 0; w < words; w++) {
          b.append(bits[rnd.nextInt(bits.length)]).append(' ');
        }
        b.append('\n');
      }
      SequenceRenderer.Result r = render(b.toString());
      assertTrue(r.outcome() != null);
    }
  }

  @Test
  void aQuotedNameWithoutAliasIsTheQualifiedNameWithDots() {
    String s = svg("participant \"Propre communaut\u00e9\\nA\"\n\"Propre communaut\u00e9\\nA\" -> B : x");
    assertTrue(s.contains("data-qualified-name=\"Propre communaut..nA\""), s);
  }

  @Test
  void noteIndentationIsRemovedAndTreeItemsAreDrawn() {
    String s = svg("A -> A : x\nnote left\n\t\t**t**\n\t\t|_ a = 1\nend note");
    assertFalse(s.contains(">\t"), s);
    assertTrue(s.contains("<rect") && s.contains("width=\"2\" height=\"2\""), s);
  }

  @Test
  void aLongNoteBesideAMessagePushesTheNextOneDown() {
    String one = svg("A -> A : x\nnote left : short\nA -> A : y");
    String tall = svg("A -> A : x\nnote left\na\nb\nc\nd\ne\nend note\nA -> A : y");
    assertTrue(height(tall) > height(one) + 40);
  }

  private static double width(String svg) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("viewBox=\"0 0 ([0-9.]+) [0-9.]+\"").matcher(svg);
    assertTrue(m.find());
    return Double.parseDouble(m.group(1));
  }

  @Test
  void aReversedSelfMessageIsDrawnLeftOfTheLifeline() {
    // evidence: SEQ-08/f (lifeline 104.425: loop 62.425 to 103.425, tip at 102.425, label right edge at x - 7)
    String s = svg("A <- A : reversed self\nA -> B");
    assertTrue(FontGeometryEvidence.contains(s, "x1=\"62.425\" y1=\"70.799\" x2=\"103.425\""), s);
    assertTrue(s.contains("points=\"92.425,79.799,102.425,83.799"), s);
    assertTrue(s.contains("<text x=\"17\" y=\"66.057\""), s);
  }

  @Test
  void aReversedSelfMessageOnTheLastParticipantDoesNotWidenTheCanvas() {
    String forward = svg("A -> B : x\nB -> B : a long self message label here");
    String reversed = svg("A -> B : x\nB <- B : a long self message label here");
    assertTrue(width(reversed) < width(forward));
  }

  @Test
  void aSourceBarOnARightToLeftMessageAddsFiveEvenWhenTheTargetIsActivatedLater() {
    String plain = svg("A -> B : x\nactivate B\nB -> A : a fairly long label\nactivate A\ndeactivate B");
    String direct = svg("A -> B : x\nactivate B\nB -> A ++ : a fairly long label\ndeactivate B");
    assertEquals(width(direct), width(plain), 0.01);
  }

  @Test
  void aBarOpenedRightAfterASelfMessageWidensItLikeTheShortcut() {
    String later = svg("A -> B : x\nA -> A : self\nactivate A\nA -> B : y");
    String shortcut = svg("A -> B : x\nA -> A ++ : self\nA -> B : y");
    assertEquals(width(shortcut), width(later), 0.01);
  }

  private static double textX(String svg, String text) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("<text x=\"([0-9.]+)\"[^>]*>" + text + "</text>")
        .matcher(svg);
    assertTrue(m.find(), svg);
    return Double.parseDouble(m.group(1));
  }

  @Test
  void aBarOpenedOnTheSenderAtTheMessageRowShiftsTheLabelAndShaft() {
    // evidence: corpus HL7/fhir-saner transaction-1-seq (activate "A" after "A" -> "B": shaft from the bar edge)
    String plain = svg("A -> B : hello");
    String active = svg("A -> B : hello\nactivate A");
    assertEquals(textX(plain, "hello") + 5, textX(active, "hello"), 0.01);
  }

  private static double frameX(String svg) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("<rect x=\"([0-9.]+)\"[^>]*fill=\"none\"[^>]*stroke:#000;stroke-width:1.5")
        .matcher(svg);
    assertTrue(m.find(), svg);
    return Double.parseDouble(m.group(1));
  }

  @Test
  void aBarOpenedBeforeAFrameDoesNotMoveTheFrameEdge() {
    // evidence: corpus WorldHealthOrganization/smart-trust-phw generate-use-vhl (frame 16 left of the lifeline)
    String plain = svg("participant \"A rather long name\" as B\nparticipant A\nA -> B : x\nloop\nA -> B : y\nend");
    String barred = svg("participant \"A rather long name\" as B\nparticipant A\nactivate B\nA -> B : x\nloop\nA -> B : y\nend");
    assertEquals(frameX(plain), frameX(barred), 0.01);
  }

  @Test
  void aBarOnAnUninvolvedParticipantStartsEightBelowTheLastRow() {
    // evidence: same file (bar at 155.219 after a message at 147.219)
    String s = svg("A -> B : x\nactivate C");
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("y=\"([0-9.]+)\" width=\"10\"").matcher(s);
    assertTrue(m.find(), s);
    double barY = Double.parseDouble(m.group(1));
    java.util.regex.Matcher msg = java.util.regex.Pattern.compile("<line x1=\"[0-9.]+\" y1=\"([0-9.]+)\"[^>]*stroke-width:1;")
        .matcher(s);
    assertTrue(msg.find(), s);
    assertEquals(Double.parseDouble(msg.group(1)) + 8, barY, 0.01);
  }

  @Test
  void aTrailingNewlineInAParticipantNameAddsALineToTheHead() {
    // evidence: corpus HL7/fhircast-docs EventNotificationSequence (head 46.977 high for "Driving App\n")
    double plain = height(svg("participant \"Driving App\" as A\nA -> A : x"));
    double blank = height(svg("participant \"Driving App\\n\" as A\nA -> A : x"));
    assertEquals(plain + 2 * 16.489, blank, 0.05);
  }

  @Test
  void aBoxStartsAtSixteenCentresItsHeadsAndPutsTheTitleAtTheTop() {
    // evidence: SEQ-27/a (box 16, 106.198 wide, heads at 41.243 and 74.902, title baseline 23.568, C at 138.198)
    String s = svg("box \"Group One\"\nparticipant A\nparticipant B\nend box\nparticipant C\nA -> C : x");
    assertTrue(FontGeometryEvidence.contains(s, "<rect x=\"16\" y=\"11\" width=\"106.198\" height=\"135.598\""), s);
    assertTrue(s.contains("<rect x=\"41.243\" y=\"30.311\""), s);
    assertTrue(s.contains("<rect x=\"138.198\" y=\"30.311\""), s);
    assertTrue(s.contains("y=\"23.568\""), s);
    assertEquals(172, width(s), 0.5);
    assertEquals(161, height(s), 0.5);
  }

  @Test
  void aBoxWithoutATitleLowersTheHeadsByFive() {
    // evidence: SEQ-27/d (heads at x 20 and y 15)
    String s = svg("box\nparticipant A\nparticipant B\nend box\nA -> B : x");
    assertTrue(s.contains("<rect x=\"20\" y=\"15\""), s);
  }

  private static String polygonPoints(String svg) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("<polygon points=\"([^\"]*)\"").matcher(svg);
    assertTrue(m.find(), svg);
    return m.group(1);
  }

  @Test
  void aBarClosedRightAfterASelfMessageEndsTheReturnLineAtTheLifeline() {
    // evidence: corpus jembi/botswana-hie-fhir-ig labResults (return line ends at the lifeline x)
    String later = svg("activate A\nA -> A : s\ndeactivate A");
    String shortcut = svg("activate A\nA -> A -- : s");
    assertEquals(polygonPoints(shortcut), polygonPoints(later));
  }

  @Test
  void aTopLegendSitsSeventeenBelowTheTitleBand() {
    // evidence: corpus medcomdk/ehmiTransitionsModel k4 (one-line title, legend rect at y 54.488)
    String s = svg("title T\nlegend top\nx\nendlegend\nA -> B : m");
    assertTrue(s.contains("<rect x=\"") && FontGeometryEvidence.contains(s, "y=\"54.488\""), s);
  }

  @Test
  void aCaptionAfterADatabaseTailCountsTheCylinderAsTwentyHigh() {
    // evidence: corpus HL7/smp-ig uc2-seq (caption baseline 98.51 below the lifeline end, cylinder tail of 2 lines)
    String s = svg("database \"A\\nB\" as D\nD -> D : x\ncaption cap");
    assertTrue(FontGeometryEvidence.contains(s, "y=\"247.822\""), s);
  }

  @Test
  void skinparamPaddingGrowsHeadsAndMessageRows() {
    // evidence: corpus HL7/fhir-subscription-backport-ig unstandardized-query (Padding 2: head 34.488 high, label
    // baseline 2 and shaft 4 further down, rows 4 further apart)
    String plain = svg("participant A\nparticipant B\nA -> B : x\nB -> A : y");
    String padded = svg("skinparam Padding 2\nparticipant A\nparticipant B\nA -> B : x\nB -> A : y");
    assertTrue(FontGeometryEvidence.contains(padded, "height=\"34.488\""), padded);
    assertEquals(height(plain) + 4 + 4 + 4 + 4, height(padded), 1.0);
  }

  private static double height(String svg) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("viewBox=\"0 0 [0-9.]+ ([0-9.]+)\"").matcher(svg);
    assertTrue(m.find());
    return Double.parseDouble(m.group(1));
  }
}
