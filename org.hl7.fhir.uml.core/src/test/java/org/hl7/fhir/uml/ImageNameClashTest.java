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

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.junit.jupiter.api.Test;

class ImageNameClashTest {

  private static RenderResult render(String source) {
    return UmlRenderer.builder().build().render(RenderRequest.of(source).sourceName("case.puml"));
  }

  private static String block(String name, String text) {
    return "@startuml" + (name.isEmpty() ? "" : " " + name) + "\n" + text + "\n@enduml\n";
  }

  private static String message(String name, String text) {
    return block(name, "A -> B : " + text);
  }

  private static List<String> names(RenderResult result) {
    return result.images().stream().map(RenderedImage::name).toList();
  }

  @Test
  void aRepeatMovesTheLastImageToItsOwnPositionAndWarns() {
    RenderResult result = render(message("same", "earliest") + message("middle", "middle")
        + message("same", "second") + message("same", "latest"));
    assertEquals(List.of("middle.svg", "same.svg"), names(result));
    assertTrue(result.images().get(1).svg().contains("latest"));
    assertFalse(result.hasErrors());
    assertEquals(List.of(repeat(7, "same.svg", 1), repeat(10, "same.svg", 7)), result.issues());
  }

  @Test
  void caseOnlyNamesClashAndTheLastSpellingWins() {
    // docs/spec/image-names.md 8.5 example 2
    RenderResult result = render(message("Flow", "first") + message("flow", "second") + message("FLOW", "third"));
    assertEquals(List.of("FLOW.svg"), names(result));
    assertTrue(result.images().get(0).svg().contains("third"));
    assertEquals(List.of(caseWarning(4, "flow.svg", "Flow.svg", 1), caseWarning(7, "FLOW.svg", "flow.svg", 4)),
        result.issues());
    assertFalse(result.hasErrors());
  }

  @Test
  void eachClashNamesTheImageItReplaces() {
    RenderResult result = render(message("Flow", "first") + message("flow", "second") + message("flow", "third")
        + message("Flow", "fourth") + message("FLOW", "fifth"));
    assertEquals(List.of("FLOW.svg"), names(result));
    assertTrue(result.images().get(0).svg().contains("fifth"));
    assertEquals(List.of(caseWarning(4, "flow.svg", "Flow.svg", 1), repeat(7, "flow.svg", 4),
        caseWarning(10, "Flow.svg", "flow.svg", 7), caseWarning(13, "FLOW.svg", "Flow.svg", 10)), result.issues());
  }

  @Test
  void namesDifferingInTheirFolderCoexistAndAnErrorOutcomeIsKept() {
    RenderResult result = render(message("a/x", "first") + message("b/x", "second") + "@startfoo\n@endfoo\n");
    assertEquals(List.of("a_x.svg", "b_x.svg"), names(result));
    assertTrue(result.images().get(0).svg().contains("first"));
    assertTrue(result.images().get(1).svg().contains("second"));
    assertTrue(result.hasErrors());
    assertEquals(List.of(), result.issues().stream().filter(i -> !i.isError()).toList());
  }

  @Test
  void spellingsOfOneFolderPathClashAndWarningsPreserveAnErrorOutcome() {
    RenderResult result = render(message("a/x", "first") + message("a\\x", "second") + "@startfoo\n@endfoo\n");
    assertEquals(List.of("a_x.svg"), names(result));
    assertTrue(result.images().get(0).svg().contains("second"));
    assertTrue(result.hasErrors());
    assertEquals(List.of(repeat(4, "a_x.svg", 1)), result.issues().stream().filter(i -> !i.isError()).toList());
  }

  /** The examples of docs/spec/image-names.md 8.5, by number; mBpP is the message of block B, page P. */
  @Test
  void example4AnExactRepeatAfterACaseClash() {
    assertImages(render(message("Flow", "m1p1") + message("flow", "m2p1") + message("flow", "m3p1")),
        List.of("flow.svg=m3p1"), caseWarning(4, "flow.svg", "Flow.svg", 1), repeat(7, "flow.svg", 4));
  }

  @Test
  void example5APageOfAnEarlierBlockStays() {
    assertImages(render(pages("Flow", 1) + message("flow", "m2p1")), List.of("Flow_001.svg=m1p2", "flow.svg=m2p1"),
        caseWarning(6, "flow.svg", "Flow.svg", 1));
  }

  @Test
  void example7SuffixesDroppedThenCaseCompared() {
    assertImages(render(message("x.svg", "m1p1") + message("X.png", "m2p1")), List.of("X.svg=m2p1"),
        caseWarning(4, "X.svg", "x.svg", 1));
  }

  @Test
  void example8StemAndDeclaredNamesShareOneNameSpace() {
    assertImages(render(message("", "m1p1") + message("CASE", "m2p1")), List.of("CASE.svg=m2p1"),
        caseWarning(4, "CASE.svg", "case.svg", 1));
  }

  @Test
  void example10UnicodeNormalisationIsPartOfTheKey() {
    assertImages(render(message("\u00e9", "m1p1") + message("e\u0301", "m2p1")), List.of("e\u0301.svg=m2p1"),
        caseWarning(4, "e\u0301.svg", "\u00e9.svg", 1));
  }

  @Test
  void example16CaseFoldingAppliesToDerivedNames() {
    assertImages(render(message("a/x", "m1p1") + message("A/X", "m2p1")), List.of("A_X.svg=m2p1"),
        caseWarning(4, "A_X.svg", "a_x.svg", 1));
  }

  @Test
  void example17ALiteralNameEqualToADerivedOneClashes() {
    assertImages(render(message("a_x", "m1p1") + message("a/x", "m2p1")), List.of("a_x.svg=m2p1"),
        repeat(4, "a_x.svg", 1));
  }

  @Test
  void example19TwoDerivedNamesWithEqualFlatNamesClash() {
    assertImages(render(message("a_b/x", "m1p1") + message("a/b/x", "m2p1")), List.of("a_b_x.svg=m2p1"),
        repeat(4, "a_b_x.svg", 1));
  }

  @Test
  void example20AGeneratedPageNameEqualToALiteralOneClashes() {
    assertImages(render(pages("a/x", 1) + message("a_x_001", "m2p1")), List.of("a_x.svg=m1p1", "a_x_001.svg=m2p1"),
        repeat(6, "a_x_001.svg", 1));
  }

  @Test
  void example21AGeneratedPageNameEqualToADerivedOneClashes() {
    assertImages(render(pages("a_x", 1) + message("a/x_001", "m2p1")), List.of("a_x.svg=m1p1", "a_x_001.svg=m2p1"),
        repeat(6, "a_x_001.svg", 1));
  }

  @Test
  void example22AFolderDerivedNameIsANamedBlockForTheCounter() {
    assertImages(render(pages("a/x", 1) + message("", "m2p1") + message("", "m3p1")),
        List.of("a_x.svg=m1p1", "a_x_001.svg=m1p2", "case_001.svg=m2p1", "case_002.svg=m3p1"));
  }

  /** A two-page block {@code b} (five lines) with messages {@code mBp1} and {@code mBp2}. */
  private static String pages(String name, int b) {
    return block(name, "A -> B : m" + b + "p1\nnewpage\nA -> B : m" + b + "p2");
  }

  /** Each expected image is {@code name=message}; the image's SVG holds that message and no other block's. */
  private static void assertImages(RenderResult result, List<String> expected, Issue... warnings) {
    List<String> actual = result.images().stream().map(i -> i.name() + "=" + messagesIn(i.svg())).toList();
    assertEquals(expected, actual);
    assertEquals(List.of(warnings), result.issues());
  }

  private static final Pattern MESSAGE = Pattern.compile("m[0-9]p[0-9]");

  private static String messagesIn(String svg) {
    Matcher m = MESSAGE.matcher(svg);
    Set<String> found = new TreeSet<>();
    while (m.find()) {
      found.add(m.group());
    }
    return String.join("+", found);
  }

  @Test
  void folderOnlyAndEmptyBlocksUseTheUnnamedCounter() {
    RenderResult result = render(message("some/folder/", "first") + "@startuml\n@enduml\n" + message("", "third"));
    assertEquals(List.of("case.svg", "case_001.svg", "case_002.svg"), names(result));
    assertEquals(List.of(), result.issues());
  }

  @Test
  void aNamedBlockMovesTheUnnamedCounterByItsExtraPages() {
    RenderResult result = render(message("", "first") + block("flow", "A -> B : second\nnewpage\nA -> B : third")
        + message("", "fourth"));
    assertEquals(List.of("case.svg", "flow.svg", "flow_001.svg", "case_002.svg"), names(result));
    assertEquals(List.of(), result.issues());
  }

  @Test
  void anInternalFailureCountsAsOneAfterAnEarlierMultipageBlock() {
    TextMeasurer delegate = new JdkTextMeasurer();
    UmlRenderer renderer = UmlRenderer.builder().textMeasurer(new TextMeasurer() {
      @Override
      public double width(String text, FontSpec font) {
        if (text.equals("failed image")) {
          throw new LinkageError("failed image");
        }
        return delegate.width(text, font);
      }

      @Override
      public double lineHeight(FontSpec font) {
        return delegate.lineHeight(font);
      }

      @Override
      public double ascent(FontSpec font) {
        return delegate.ascent(font);
      }
    }).build();

    String source = block("", "A -> B : page one\nnewpage\nA -> B : page two")
        + message("", "failed image") + message("", "last image");
    RenderResult result = renderer.render(RenderRequest.of(source).sourceName("case.puml"));
    assertEquals(List.of("case.svg", "case_001.svg", "case_003.svg"), names(result));
    assertEquals(1, result.issues().size());
    Issue issue = result.issues().get(0);
    assertTrue(issue.isError());
    assertEquals(6, issue.line(), issue.toString());
    assertTrue(issue.message().contains("failed image"));
  }

  private static Issue repeat(int line, String name, int earlierLine) {
    return Issue.warning(Issue.Code.IMAGE_NAME_REUSED, "case.puml", line, "The image name \"" + name
        + "\" is used again; the image from the block at line " + earlierLine + " is replaced");
  }

  private static Issue caseWarning(int line, String name, String earlier, int earlierLine) {
    return Issue.warning(Issue.Code.IMAGE_NAME_REUSED, "case.puml", line, "The image name \"" + name + "\" equals \"" + earlier
        + "\" ignoring case and Unicode normalisation; the image from the block at line " + earlierLine
        + " is replaced");
  }
}
