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
  void caseOnlyClashesKeepAllThreeImagesAndNameTheFirst() {
    RenderResult result = render(message("Flow", "first") + message("flow", "second") + message("FLOW", "third"));
    assertEquals(List.of("Flow.svg", "flow.svg", "FLOW.svg"), names(result));
    assertEquals(List.of(caseWarning(4, "Flow.svg", "flow.svg"), caseWarning(7, "Flow.svg", "FLOW.svg")),
        result.issues());
    assertFalse(result.hasErrors());
  }

  @Test
  void exactRepeatWinsOverCaseWarningAndUpdatesTheFirstKeptSpelling() {
    RenderResult result = render(message("Flow", "first") + message("flow", "second") + message("flow", "third")
        + message("Flow", "fourth") + message("FLOW", "fifth"));
    assertEquals(List.of("flow.svg", "Flow.svg", "FLOW.svg"), names(result));
    assertEquals(List.of(caseWarning(4, "Flow.svg", "flow.svg"), repeat(7, "flow.svg", 4),
        repeat(10, "Flow.svg", 1), caseWarning(13, "flow.svg", "FLOW.svg")), result.issues());
  }

  @Test
  void flattenedNamesClashAndWarningsPreserveAnErrorOutcome() {
    RenderResult result = render(message("a/x", "first") + message("b/x", "second") + "@startfoo\n@endfoo\n");
    assertEquals(List.of("x.svg"), names(result));
    assertTrue(result.images().get(0).svg().contains("second"));
    assertTrue(result.hasErrors());
    assertEquals(List.of(repeat(4, "x.svg", 1)), result.issues().stream().filter(i -> !i.isError()).toList());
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
    return Issue.warning("case.puml", line, "The image name \"" + name
        + "\" is used again; the image from the block at line " + earlierLine + " is replaced");
  }

  private static Issue caseWarning(int line, String earlier, String later) {
    return Issue.warning("case.puml", line, "The image names \"" + earlier + "\" and \"" + later
        + "\" differ only in case; on a case-insensitive file system one replaces the other");
  }
}
