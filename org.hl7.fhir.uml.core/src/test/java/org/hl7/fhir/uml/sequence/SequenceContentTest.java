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

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.text.FontEvidence;
import org.junit.jupiter.api.Test;

/**
 * Content behaviours measured on the stored official output (decisions 0020 and 0060): text runs, headings,
 * participant naming, return heads, themes, below-arrow labels, note spacing, title text and escaped brackets.
 */
class SequenceContentTest {

  private static String svg(String body) {
    String text = "@startuml\n" + body + "\n@enduml\n";
    Limits limits = Limits.defaults();
    BlockSplitter.Result split = BlockSplitter.split("t.puml", text, limits);
    PreprocessResult pr = new Preprocessor("t.puml", (including, target) -> IncludeResolver.Result.notFound(), limits)
        .preprocess(split.blocks().get(0));
    SequenceRenderer.Result r = SequenceRenderer.render(pr, limits);
    assertEquals(ParseResult.Outcome.SEQUENCE, r.outcome(), r.issues().toString());
    return r.pages().get(0).svg();
  }

  /** The numbers of attribute {@code attr} of every element named {@code tag}. */
  private static List<Double> attr(String svg, String tag, String attr) {
    List<Double> out = new ArrayList<>();
    Matcher m = Pattern.compile("<" + tag + " [^>]*?" + attr + "=\"([-0-9.]+)\"").matcher(svg);
    while (m.find()) {
      out.add(Double.parseDouble(m.group(1)));
    }
    return out;
  }

  private static double textY(String svg, String content) {
    Matcher m = Pattern.compile("<text [^>]*? y=\"([-0-9.]+)\"[^>]*>" + Pattern.quote(content) + "</text>")
        .matcher(svg);
    assertTrue(m.find(), "no text " + content);
    return Double.parseDouble(m.group(1));
  }

  private static int height(String svg) {
    Matcher m = Pattern.compile(" height=\"([0-9]+)px\"").matcher(svg);
    assertTrue(m.find());
    return Integer.parseInt(m.group(1));
  }

  private static int count(String s, String part) {
    int n = 0;
    for (int i = s.indexOf(part); i >= 0; i = s.indexOf(part, i + 1)) {
      n++;
    }
    return n;
  }

  @Test
  void aReversedResponseHangsBelowItsShaftWhenAskedTo() {
    String s = svg("skinparam responseMessageBelowArrow true\nA -> B : q\nA <-- B : reply");
    double shaft = attr(s, "line", "y1").stream().filter(y -> y > 70 && y < 90).findFirst().orElseThrow();
    assertTrue(textY(s, "reply") > shaft, "the label is below the shaft");
    String plain = svg("A -> B : q\nA <-- B : reply");
    List<Double> shaftPositions = attr(plain, "line", "y1");
    var candidate = shaftPositions.stream().filter(y -> y > 100).findFirst();
    if (candidate.isEmpty()) {
      FontEvidence.expectation("geometry expected shaft y1>100 measured y1=" + shaftPositions);
    }
    double shaft2 = candidate.orElseThrow();
    assertTrue(textY(plain, "reply") < shaft2, "without the option the label is above");
  }

  @Test
  void aShortLeftNoteMovesTheWholeDiagramInsteadOfPushingALane() {
    // `note left:` without `of` starts at 15 and never pushes a lane right of an earlier one (spec sequence 21.6)
    String s = svg("A -> B : x\nB -> C : y\nnote left : a long note text here");
    Matcher m = Pattern.compile("<path d=\"M([-0-9.]+),").matcher(s);
    assertTrue(m.find());
    assertEquals(15, Double.parseDouble(m.group(1)), 0.01);
    List<Double> lines = attr(s, "line", "x1");
    List<Double> plain = attr(svg("A -> B : x\nB -> C : y"), "line", "x1");
    assertEquals(plain.get(1) - plain.get(0), lines.get(1) - lines.get(0), 0.01);
  }

  @Test
  void aTitleDropsItsQuotesAndWritesAnEnDashAsAHyphen() {
    String s = svg("title \"A – B\"\nA -> B : x");
    assertTrue(s.contains(">A - B</text>"));
    assertFalse(s.contains("&quot;"));
  }

  @Test
  void anEscapedBracketInsideALinkIsPlainText() {
    String s = svg("A -> B : [[http://x.org{tip} see ~]more]]");
    assertTrue(s.contains(">see ]more</text>"));
    assertTrue(s.contains("href=\"http://x.org\""));
  }

  @Test
  void aNoBreakSpaceSeparatesTokensAndIsTrimmedFromALabel() {
    String s = svg("A -> B : x\nA\u00A0->\u00A0B : \u00A0\u00A0lead\u00A0");
    assertEquals(2, count(s, ">lead</text>") + count(s, ">x</text>"), s);
    assertFalse(s.contains("\u00A0lead"), "the label is trimmed of no-break spaces");
  }

  @Test
  void aBlankRunBetweenStyledRunsIsATextOfItsOwn() {
    String s = svg("A -> B : \"\"mono\"\" **bold**");
    assertTrue(s.contains(">\u00A0</text>"), "the space between the runs is written");
  }

  @Test
  void aLabelEndingInALineBreakKeepsAnEmptyLastLine() {
    String ended = svg("A -> B : one\\n");
    String plain = svg("A -> B : one");
    assertTrue(height(ended) > height(plain), "the empty last line takes a line");
    assertTrue(ended.contains(">\u00A0</text>"));
  }

  @Test
  void anEmptyLineInsideALabelIsWrittenAsASpace() {
    String s = svg("A -> B : one\\n\\ntwo");
    assertEquals(1, count(s, ">\u00A0</text>"));
  }

  @Test
  void aBlankLastLineOfATitleTakesALine() {
    String with = svg("title\nHello\n\t\nend title\nA -> B : x");
    String without = svg("title Hello\nA -> B : x");
    assertTrue(attr(with, "line", "y1").get(0) > attr(without, "line", "y1").get(0));
  }

  @Test
  void anEqualsHeadingInAParticipantBodyIsBoldAndLarger() {
    String s = svg("participant X [\n  =Title\n  ----\n  small\n]\nX -> X : go");
    assertTrue(Pattern.compile("font-size=\"18\"[^>]*font-weight=\"700\">Title</text>").matcher(s).find());
    assertTrue(s.contains("stroke:#181818;stroke-width:1;"), "the rule has the line colour");
  }

  @Test
  void aStereotypedNoteStyleReachesTheNote() {
    String s = svg("skinparam Note<<big>> {\n FontSize 20\n}\nA -> B : x\nnote right of B <<big>>\ntext\nend note");
    assertTrue(s.contains("font-size=\"20\""));
  }

  @Test
  void aWrittenLineBreakInABlockNoteStaysText() {
    String block = svg("A -> B : x\nnote right of B\none\\ntwo\nend note");
    assertTrue(block.contains("one\\ntwo"));
    String line = svg("A -> B : x\nnote right of B : one\\ntwo");
    assertTrue(line.contains(">one</text>") && line.contains(">two</text>"));
  }

  @Test
  void aQuotedNameFindsOnlyAnAliasNotADisplayText() {
    String s = svg("participant \"Data Consumer\" as Client\n\"Data Consumer\" -> B : x");
    assertEquals(3, count(s, "class=\"participant participant-head\""));
  }

  @Test
  void aLaterDeclarationOfAnImplicitParticipantIsIgnored() {
    String s = svg("activate issuer\nparticipant issuer as \"Issuer/Holder\"\nA -> issuer : x");
    assertFalse(s.contains("Issuer/Holder"));
  }

  @Test
  void qualifiedNamesKeepOnlyPlainCharacters() {
    String s = svg("participant \"p(ePI)\" as P\nparticipant \"x'y:z\"\nP -> \"x'y:z\" : go");
    assertTrue(s.contains("data-qualified-name=\"P\""));
    assertTrue(s.contains("data-qualified-name=\"x.y.z\""));
  }

  @Test
  void doubleAngleBracketsInANameBecomeGuillemets() {
    String s = svg("participant \"<<Source>>\\nEPIC\" as S\nS -> S : go");
    assertTrue(s.contains(">«Source»</text>"));
  }

  @Test
  void aReturnAnswersWithTheOpenHeadOfItsCall() {
    String s = svg("A ->> B : call\nreturn done");
    assertFalse(s.contains("<polygon"), "no filled head anywhere");
    String filled = svg("A -> B : call\nreturn done");
    assertEquals(2, count(filled, "<polygon"));
  }

  @Test
  void anExplicitDeactivationEndsTheCallSoAReturnSkipsIt() {
    String s = svg("A -> B++ : one\nB -> C++ : two\nB <-- C-- : back\nreturn out");
    Matcher m = Pattern.compile("data-entity-1=\"(part\\d)\" data-entity-2=\"(part\\d)\" id=\"msg4\"").matcher(s);
    assertTrue(m.find());
    assertEquals("part2", m.group(1));
    assertEquals("part1", m.group(2));
  }

  @Test
  void aUsecaseArrowColourColoursTheArrowsAheadOfTheDefault() {
    String s = svg("skinparam usecase {\nArrowColor Blue\n}\nA -> B : x");
    assertTrue(s.contains("fill=\"#00F\"") || s.contains("fill=\"#0000FF\""));
    assertFalse(s.contains("fill=\"#181818\" style=\"stroke:#181818;stroke-width:1;stroke-linejoin"));
  }

  @Test
  void theDatabaseNameKeepsTheDefaultColourDespiteTheParticipantFontColour() {
    String s = svg("skinparam sequence {\nParticipantFontColor #FF0000\n}\ndatabase D\nparticipant P\nP -> D : x");
    Matcher m = Pattern.compile("fill=\"([^\"]*)\"[^>]*>D</text>").matcher(s);
    assertTrue(m.find());
    assertEquals("#000", m.group(1));
  }

  @Test
  void theMiddleSectionOfAColouredGroupIsAnOutlinedRectangle() {
    String s = svg("A -> B : x\nalt #0F9ED525 one\nA -> B : a\nelse #34738D4E two\nA -> B : b\nelse #E9713235 three\n"
        + "A -> B : c\nend");
    assertTrue(s.contains("stroke:#34738D4E;"));
    assertTrue(s.contains("fill-opacity=\"0.306\""));
  }

  @Test
  void neighbouringSectionsOfOneColourAreOneShape() {
    String s = svg("A -> B : x\nalt #0F9ED525 one\nA -> B : a\nelse #0F9ED525 two\nA -> B : b\nelse #E9713235 three\n"
        + "A -> B : c\nend");
    assertEquals(2, count(s, "fill-opacity=\"0."), "two shapes: the merged sections and the last one");
  }

  @Test
  void theThemePlainDrawsBlackOutlinesOnWhiteShapes() {
    String s = svg("!theme plain\nA -> B : x\nnote right of B : n");
    assertTrue(s.contains("fill=\"#FFF\" style=\"stroke:#000;stroke-width:1;\" rx="));
    assertFalse(s.contains("#E2E2F0"));
    assertFalse(s.contains("#FEFFDD"));
  }

  @Test
  void aLabelBetweenTwoDotsSitsBetweenShortDottedRules() {
    String s = svg("A -> B : ..later on..");
    assertEquals(2, count(s, "stroke-dasharray:1,2;"));
    assertTrue(s.contains(">later on</text>"));
  }

  @Test
  void aParallelMessageSharesTheRowOfThePreviousOne() {
    String s = svg("!pragma teoz true\nA -> B : one\n& B -> C : two\nA -> B : three");
    assertEquals(textY(s, "one"), textY(s, "two"), 1.0);
    assertTrue(textY(s, "three") > textY(s, "one"));
  }

  @Test
  void aParallelNoteNeverBreaksTheCanvas() {
    String s = svg("A -> B : one\n& note right of B : n\nA -> B : two");
    assertFalse(s.contains("NaN"));
    assertTrue(textY(s, "two") > textY(s, "one"));
  }
}
