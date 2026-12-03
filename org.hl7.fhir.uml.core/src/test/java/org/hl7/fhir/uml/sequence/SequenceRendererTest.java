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

  private static double height(String svg) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("viewBox=\"0 0 [0-9.]+ ([0-9.]+)\"").matcher(svg);
    assertTrue(m.find());
    return Double.parseDouble(m.group(1));
  }
}
