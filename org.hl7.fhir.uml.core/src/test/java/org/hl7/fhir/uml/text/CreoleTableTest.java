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
package org.hl7.fhir.uml.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.UmlRenderer;
import org.junit.jupiter.api.Test;

/** The Creole table rules of docs/spec/creole-tables.md (TXT-08-legend-table-*). */
class CreoleTableTest {

  private static String text(List<Run> runs) {
    StringBuilder sb = new StringBuilder();
    for (Run r : runs) {
      sb.append(r.text());
    }
    return sb.toString();
  }

  private static RichText.Table table(String src) {
    return (RichText.Table) CreoleParser.parse(src).blocks().get(0);
  }

  private static String svg(String body) {
    var result = UmlRenderer.builder().build().render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n"));
    assertTrue(result.issues().isEmpty(), result.issues().toString());
    assertEquals(1, result.images().size());
    return result.images().get(0).svg();
  }

  private static void assertHeader(String svg, String label) {
    assertTrue(Pattern.compile("<text [^>]*font-weight=\"700\"[^>]*>" + label + "</text>").matcher(svg).find(), svg);
  }

  @Test
  void tableHeadersRenderInsideNotes() {
    String rows = "\n|= Code |= Meaning |\n|= Total |\n| value |\nend note";
    String sequence = svg("A -> B : request\nnote right of B" + rows + "\nB -> A : response");
    assertTrue(sequence.contains("data-diagram-type=\"SEQUENCE\""), sequence);
    assertTrue(sequence.contains("stroke-width:0.5;"), sequence);
    assertTrue(sequence.contains(">response</text>"), sequence);
    for (String diagram : List.of(sequence,
        svg("A -> B\nnote right of \"A:B\"" + rows),
        svg("class A\nnote as N" + rows),
        svg("object A\nnote right of A" + rows),
        svg("component A\nnote right of A" + rows),
        svg("state A\nnote right of A" + rows),
        svg("start\n:step;\nnote right" + rows + "\nstop"))) {
      assertHeader(diagram, "Code");
      assertHeader(diagram, "Meaning");
      assertHeader(diagram, "Total");
      assertTrue(diagram.contains(">value</text>"), diagram);
    }
  }

  @Test
  void inlineBackgroundsCoverTheTextBoundsIncludingBlankRuns() {
    String output = svg("""
        A -> B : <back:yellow>highlight</back> plain
        note right of B
        <back:#FFFF00>same</back>
        |<back:#87e887>   </back>| green |
        end note
        """);
    assertTrue(output.contains("<filter id=\"text-bg-1\" x=\"0\" y=\"0\" width=\"1\" height=\"1\">"
        + "<feFlood flood-color=\"#FF0\" result=\"background\"/>"
        + "<feComposite in=\"SourceGraphic\" in2=\"background\" operator=\"over\"/></filter>"), output);
    assertTrue(output.contains("filter=\"url(#text-bg-1)\">highlight</text>"), output);
    assertTrue(output.contains("filter=\"url(#text-bg-1)\">same</text>"), output);
    assertFalse(Pattern.compile("<text [^>]*filter=[^>]*>plain</text>").matcher(output).find(), output);
    assertTrue(output.contains("<feFlood flood-color=\"#87E887\""), output);
    assertTrue(output.contains("filter=\"url(#text-bg-2)\">\u00A0\u00A0\u00A0</text>"), output);
  }

  @Test
  void sequenceHighlightsSurviveWrappingAndLinkRestyling() {
    String output = svg("""
        skinparam maxMessageSize 90
        skinparam hyperlinkUnderline false
        skinparam hyperlinkColor blue
        A -> B : <back:yellow>first second third fourth</back>
        B -> A : <back:yellow>[[https://example.org linked]]</back>
        """);
    for (String label : List.of("first", "second", "third", "fourth", "linked")) {
      assertTrue(output.contains("filter=\"url(#text-bg-1)\">" + label + "</text>"), output);
    }
    assertTrue(Pattern.compile("<text [^>]*fill=\"#00F\"[^>]*filter=\"url\\(#text-bg-1\\)\">linked</text>")
        .matcher(output).find(), output);
  }

  @Test
  void aRealLineBreakEndsTheRowAndNoClosingBarMakesPlainText() {
    RichText rt = CreoleParser.parse("| a | b\nc |");
    assertEquals(2, rt.blocks().size());
    assertTrue(rt.blocks().get(0) instanceof RichText.Line);
    assertTrue(rt.blocks().get(1) instanceof RichText.Line);
  }

  @Test
  void anEmptyCellIsDroppedAndABlankCellIsKept() {
    RichText.Row row = table("| a || b |  |").rows().get(0);
    assertEquals(3, row.cells().size());
    assertEquals(" a ", text(row.cells().get(0).runs()));
    assertEquals("  ", text(row.cells().get(2).runs()));
  }

  @Test
  void aColourOnlyCellCountsAsOneBlank() {
    RichText.Cell c = table("|<#red>|").rows().get(0).cells().get(0);
    assertEquals(" ", text(c.runs()));
    assertNotNull(c.background());
  }

  @Test
  void aCellColourTagWorksOnACellWithSeveralLines() {
    RichText.Cell c = table("| <#red>a\\nb |").rows().get(0).cells().get(0);
    assertNotNull(c.background());
    assertEquals("a", text(c.runs()));
    assertEquals("b ", text(c.more().get(0)));
  }

  @Test
  void anEmptyContinuationLineHoldsOneBlank() {
    RichText.Cell c = table("| a\\n|").rows().get(0).cells().get(0);
    assertEquals(" ", text(c.more().get(0)));
  }

  @Test
  void onlyExactlyFourDashesAreARule() {
    assertTrue(CreoleParser.parse("----").blocks().get(0) instanceof RichText.Rule);
    assertTrue(CreoleParser.parse("====").blocks().get(0) instanceof RichText.Rule);
    for (String s : List.of("--", "---", "-----", "---------")) {
      assertFalse(CreoleParser.parse(s).blocks().get(0) instanceof RichText.Rule, s);
    }
  }

  @Test
  void fiveDashesAreAStruckDash() {
    RichText.Line l = (RichText.Line) CreoleParser.parse("-----").blocks().get(0);
    assertEquals("-", text(l.runs()));
    assertTrue(l.runs().get(0).style().strike());
  }

  @Test
  void nineDashesAreAStruckDashAndFourPlainOnes() {
    RichText.Line l = (RichText.Line) CreoleParser.parse("---------").blocks().get(0);
    assertEquals(2, l.runs().size());
    assertEquals("-", l.runs().get(0).text());
    assertTrue(l.runs().get(0).style().strike());
    assertEquals("----", l.runs().get(1).text());
    assertFalse(l.runs().get(1).style().strike());
  }

  @Test
  void backColourNeedsANameOrSixHexDigits() {
    assertNotNull(CreoleParser.parseInline("<back:yellow>x</back>").get(0).style().background());
    assertNotNull(CreoleParser.parseInline("<back:#ffff00>x</back>").get(0).style().background());
    for (String s : List.of("<back:#GhostWhite>x</back>", "<back:#ff0>x</back>", "<back:#Orange>x</back>")) {
      List<Run> runs = CreoleParser.parseInline(s);
      assertEquals(s, text(runs));
      assertNull(runs.get(0).style().background(), s);
    }
  }

  @Test
  void mediumPurpleIsTheOraclesColour() {
    assertEquals("#9370D8", org.hl7.fhir.uml.style.Color.parse("MediumPurple").orElseThrow().toSvg());
  }
}
