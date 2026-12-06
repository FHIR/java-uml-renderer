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
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class DiagramLimits1430Test {
  private static final Limits DEFAULTS = Limits.defaults();
  private static final String FILE = "limits.puml";

  static Stream<Arguments> outputCases() {
    return Stream.of(
        Arguments.of("uml", "start\n:Draw me;\nstop"),
        Arguments.of("mindmap", "* root\n** child"),
        Arguments.of("wbs", "* root\n** child"),
        Arguments.of("json", "{\"key\": \"value\"}"),
        Arguments.of("yaml", "key: value"),
        Arguments.of("json", "[1,]"),
        Arguments.of("yaml", "a: |"));
  }

  @ParameterizedTest
  @MethodSource("outputCases")
  void theSvgFitsAtTheLimitAndIsRefusedOneCharacterOver(String kind, String body) {
    String expected = svg(render(kind, body, DEFAULTS));
    int length = expected.length();
    assertEquals(expected, svg(render(kind, body, DEFAULTS.withMaxOutputChars(length))));
    assertError(render(kind, body, DEFAULTS.withMaxOutputChars(length - 1)), 0,
        "the drawing is too large (more than " + (length - 1) + " characters)");
  }

  static Stream<Arguments> depthCases() {
    return Stream.of(
        Arguments.of("mindmap", "* root\n** child", 3),
        Arguments.of("mindmap", "* root\n  * child", 3),
        Arguments.of("mindmap", "* root\n**** child", 3),
        Arguments.of("wbs", "* root\n** child", 3),
        Arguments.of("json", "{\"items\": [1]}", 1),
        Arguments.of("yaml", "items:\n  - 1", 1),
        Arguments.of("yaml", "items:\n- 1", 1),
        Arguments.of("yaml", "items: [1]", 1),
        Arguments.of("yaml", "- - 1", 1));
  }

  @ParameterizedTest
  @MethodSource("depthCases")
  void twoLevelsFitAtTheLimitAndAreRefusedOneLevelOver(String kind, String body, int errorLine) {
    assertEquals(svg(render(kind, body, DEFAULTS)), svg(render(kind, body, DEFAULTS.withMaxNestingDepth(2))));
    assertError(render(kind, body, DEFAULTS.withMaxNestingDepth(1)), errorLine,
        "The diagram is nested too deeply (more than 1 levels)");
  }

  static Stream<Arguments> elementCases() {
    return Stream.of(
        Arguments.of("json", "{\"items\": [1, 2]}", 4),
        Arguments.of("yaml", "items:\n  - 1\n  - 2", 4),
        Arguments.of("yaml", "items: [1, 2]", 4),
        Arguments.of("yaml", "x: 1\nx: 2", 3));
  }

  @ParameterizedTest
  @MethodSource("elementCases")
  void dataCountsEverySourceValueOnce(String kind, String body, int elements) {
    String expected = svg(render(kind, body, DEFAULTS));
    assertFalse(expected.replace('\u00A0', ' ').contains("does not sound like"));
    assertEquals(expected, svg(render(kind, body, DEFAULTS.withMaxElements(elements))));
    assertError(render(kind, body, DEFAULTS.withMaxElements(elements - 1)), 1,
        "The diagram has more than " + (elements - 1) + " elements");
  }

  static Stream<Arguments> invalidCases() {
    return Stream.of(
        Arguments.of("json", "[1,]", "JSON"),
        Arguments.of("yaml", "a: 1\nb: |", "YAML"));
  }

  @ParameterizedTest
  @MethodSource("invalidCases")
  void invalidDataKeepsTheBannerEvenWhenTheValueBudgetIsUsedUp(String kind, String body, String language) {
    String drawing = svg(render(kind, body, DEFAULTS.withMaxElements(2))).replace('\u00A0', ' ');
    assertTrue(drawing.contains("Your data does not sound like " + language + " data"));
  }

  @Test
  void veryDeepJsonHitsTheNestingLimitBeforeRecursingTooFar() {
    String body = ("[".repeat(100) + "\n").repeat(1_000) + ("]".repeat(100) + "\n").repeat(1_000);
    assertError(render("json", body, DEFAULTS), 1, "The diagram is nested too deeply (more than 100 levels)");
    assertError(render("json", body, DEFAULTS.withMaxNestingDepth(100_000)), 1,
        "The diagram is nested too deeply (more than 201 levels)");
  }

  private static RenderResult render(String kind, String body, Limits limits) {
    return UmlRenderer.builder().build()
        .render(RenderRequest.of("@start" + kind + "\n" + body + "\n@end" + kind + "\n")
            .sourceName(FILE).limits(limits));
  }

  private static String svg(RenderResult result) {
    assertEquals(List.of(), result.issues());
    assertEquals(1, result.images().size());
    return result.images().get(0).svg();
  }

  private static void assertError(RenderResult result, int line, String message) {
    assertEquals(List.of(Issue.error(FILE, line, message)), result.issues());
    assertTrue(result.images().isEmpty());
  }
}
