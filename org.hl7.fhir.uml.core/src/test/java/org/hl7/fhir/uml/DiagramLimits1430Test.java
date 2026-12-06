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
import java.util.Map;
import java.util.stream.Stream;
import org.hl7.fhir.uml.activity.ActivityParser;
import org.hl7.fhir.uml.data.JsonReader;
import org.hl7.fhir.uml.data.YamlReader;
import org.hl7.fhir.uml.source.SourceLine;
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
        Arguments.of("uml", "participant A\ngroup outer\nopt inner\nA -> B\nend\nend", 4),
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
        Arguments.of("json", "[1,]", "JSON", 2),
        Arguments.of("json", "[truex]", "JSON", 1),
        Arguments.of("json", "[01]", "JSON", 1),
        Arguments.of("yaml", "a: 1\nb: |", "YAML", 2));
  }

  @ParameterizedTest
  @MethodSource("invalidCases")
  void invalidDataKeepsTheBannerEvenWhenTheValueBudgetIsUsedUp(String kind, String body, String language, int elements) {
    String drawing = svg(render(kind, body, DEFAULTS.withMaxElements(elements))).replace('\u00A0', ' ');
    assertTrue(drawing.contains("Your data does not sound like " + language + " data"));
  }

  @Test
  void treeDepthAndStereotypesAreSafeOnLongLines() {
    String body = "* root\n** child " + "<<s>>".repeat(13_000);
    for (String kind : List.of("mindmap", "wbs")) {
      assertError(render(kind, body, DEFAULTS.withMaxNestingDepth(1)), 3,
          "The diagram is nested too deeply (more than 1 levels)");
      assertTrue(svg(render(kind, body, DEFAULTS.withMaxNestingDepth(2))).contains(">child"));
    }
  }

  @Test
  void treeStereotypesCanEndBeforeANel() {
    String body = "* root\n** leaf <<first>>";
    for (String kind : List.of("mindmap", "wbs")) {
      assertEquals(svg(render(kind, body, DEFAULTS)), svg(render(kind, body + '\u0085', DEFAULTS)));
    }
  }

  @Test
  void treeColourErrorsPrecedeHierarchyErrors() {
    assertError(render("wbs", "* a\n*[#nope] b", DEFAULTS), 3, "No such color: nope");
  }

  @Test
  void invalidYamlIndentationIsFoundBeforeTheValueLimit() {
    String drawing = svg(render("yaml", "a: 1\nb: 2\n\tbad", DEFAULTS.withMaxElements(2))).replace('\u00A0', ' ');
    assertTrue(drawing.contains("Your data does not sound like YAML data"));
  }

  @Test
  void dataHighlightPathsAreSafeWithManyEscapes() {
    String highlight = "#highlight \"" + "\\\\".repeat(32_500) + "\"\n";
    assertTrue(svg(render("json", highlight + "{\"a\": 1}", DEFAULTS)).contains(">a<"));
    assertTrue(svg(render("yaml", highlight + "a: 1", DEFAULTS)).contains(">a<"));
  }

  @Test
  void theActivityProbeRecognisesTextBlocksWithManyAlignmentWords() {
    for (String opener : List.of("left ".repeat(13_000) + "title", "title" + " left".repeat(13_000))) {
      var lines = List.of(new SourceLine(opener, FILE, 2), new SourceLine("* title bullet", FILE, 3),
          new SourceLine("end title", FILE, 4));
      var parsed = ActivityParser.parse(lines, FILE, Map.of(), DEFAULTS);
      assertEquals(ActivityParser.Outcome.NOT_ACTIVITY, parsed.outcome());
      assertEquals(List.of(), parsed.issues());
    }
  }

  @Test
  void raisedDataDepthLimitsReachTheirSafetyCeilings() {
    Limits raised = DEFAULTS.withMaxNestingDepth(100_000);
    String json = "[".repeat(JsonReader.MAX_DEPTH) + "\"bottom\"" + "]".repeat(JsonReader.MAX_DEPTH);
    assertTrue(svg(render("json", json, raised)).contains("bottom"));
    assertError(render("json", "[" + json + "]", raised), 1, nestingError(JsonReader.MAX_DEPTH));
    String yaml = "- ".repeat(YamlReader.MAX_DEPTH) + "bottom";
    assertTrue(svg(render("yaml", yaml, raised)).contains("bottom"));
    assertError(render("yaml", "- " + yaml, raised), 1, nestingError(YamlReader.MAX_DEPTH));
  }

  @Test
  void raisedActivityDepthLimitsStillBoundRecursivePlacement() {
    int ceiling = ActivityParser.MAX_DEPTH;
    Limits raised = DEFAULTS.withMaxNestingDepth(100_000);
    String nested = "partition titled {\n".repeat(ceiling) + ":bottom;\n" + "}\n".repeat(ceiling);
    assertTrue(svg(render("uml", "start\n" + nested + "stop", raised)).contains("bottom"));
    assertError(render("uml", "start\npartition outer {\n" + nested + "}\nstop", raised), ceiling + 3,
        nestingError(ceiling));
  }

  @Test
  void sequenceWalksThousandsOfFragmentsWhenTheLimitIsRaised() {
    int depth = 3_000;
    String body = "participant A\n" + "group nested\n".repeat(depth) + "A -> B : bottom\n" + "end\n".repeat(depth);
    assertTrue(svg(render("uml", body, DEFAULTS.withMaxNestingDepth(depth))).contains("bottom"));
    assertError(render("uml", body, DEFAULTS.withMaxNestingDepth(depth - 1)), depth + 2,
        nestingError(depth - 1));
  }

  @Test
  void theDataReaderStopsAtTheFirstValueOverTheLimit() {
    assertError(render("json", "[1,2,3,]", DEFAULTS.withMaxElements(2)), 1, "The diagram has more than 2 elements");
  }

  @Test
  void veryDeepJsonHitsTheNestingLimitBeforeRecursingTooFar() {
    String body = ("[".repeat(100) + "\n").repeat(1_000) + ("]".repeat(100) + "\n").repeat(1_000);
    assertError(render("json", body, DEFAULTS), 1, nestingError(DEFAULTS.maxNestingDepth()));
    assertError(render("json", body, DEFAULTS.withMaxNestingDepth(100_000)), 1,
        nestingError(JsonReader.MAX_DEPTH));
  }

  private static String nestingError(int limit) {
    return "The diagram is nested too deeply (more than " + limit + " levels)";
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
