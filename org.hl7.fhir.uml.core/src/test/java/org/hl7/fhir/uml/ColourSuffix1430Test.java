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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.hl7.fhir.uml.activity.ActivityParser;
import org.hl7.fhir.uml.graph.LineCursor;
import org.hl7.fhir.uml.graph.NoteReader;
import org.hl7.fhir.uml.graph.description.DescriptionParser;
import org.hl7.fhir.uml.sequence.SequenceParser;
import org.hl7.fhir.uml.source.ColouredText;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ColourSuffix1430Test {
  private static final String FILE = "colours.puml";
  private static final Limits LIMITS = Limits.defaults();
  private static final String COLOUR_AND_NEL = "#" + ":".repeat(65_000) + " \u0085x";

  static Stream<Arguments> malformedHeaders() {
    Function<String, List<Issue>> description = text ->
        DescriptionParser.parse(lines("component A", text), FILE, Map.of(), LIMITS).issues();
    Function<String, List<Issue>> activity = text ->
        ActivityParser.parse(lines("start", text), FILE, Map.of(), LIMITS).issues();
    Function<String, List<Issue>> sequence = text ->
        SequenceParser.parse(lines("participant A", text), FILE, Map.of(), LIMITS).issues();
    return Stream.of(
        Arguments.of("description note of", "note left of a " + COLOUR_AND_NEL, description),
        Arguments.of("description note on link", "note on link " + COLOUR_AND_NEL, description),
        Arguments.of("description note last", "note left " + COLOUR_AND_NEL, description),
        Arguments.of("activity note", "note left " + COLOUR_AND_NEL, activity),
        Arguments.of("sequence group with colons", "group" + COLOUR_AND_NEL, sequence),
        Arguments.of("sequence group with blanks", "group#red" + " ".repeat(65_000) + "\u0085x", sequence));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("malformedHeaders")
  void malformedHeadersFailInUnderHalfASecond(String site, String header, Function<String, List<Issue>> parser)
      throws Exception {
    assertTrue(header.length() <= 65_536);
    assertEquals(List.of(Issue.error(FILE, 3, "Syntax Error?")), timed(site, () -> parser.apply(header)));
  }

  @Test
  void sharedNoteRejectsALongInlineBlankRun() throws Exception {
    String text = "note left of a :" + " ".repeat(65_000) + "\u0085x";
    assertNull(timed("shared graph inline blanks",
        () -> NoteReader.read(text, new SourceLine(text, FILE, 1), new LineCursor(List.of()))));
  }

  @Test
  void theColourScansKeepThePreviousCaptures() {
    Pattern graph = Pattern.compile("((?:\\s+#\\S+)?)\\s*(?::\\s*(.*))?$");
    Pattern activity = Pattern.compile("\\s*(#\\S+)?\\s*(?::(.*))?$");
    for (String leading : List.of("", " ", " \t ", "\n")) {
      for (String token : List.of("", "#", "#red", "#red:", "#red::", "#red:blue", "#:", "#\u0085red", "#red\u2028",
          "word")) {
        for (String space : List.of("", " ", " \t ", "\n")) {
          for (String text : List.of("", ":", ":x", ":  x", ": \n x", ": \u0085x", "\u0085x", " :\u0085",
              "x\u2028z")) {
            String suffix = leading + token + space + text;
            var g = graph.matcher(suffix);
            var expectedGraph = g.matches() ? new ColouredText(g.group(1), g.group(2)) : null;
            assertEquals(expectedGraph, ColouredText.separated(suffix, 0), () -> "graph " + suffix);
            var a = activity.matcher(suffix);
            var expectedActivity = a.matches() ? new ColouredText(a.group(1) == null ? "" : a.group(1), a.group(2))
                : null;
            assertEquals(expectedActivity, ColouredText.attached(suffix, 0), () -> "activity " + suffix);
          }
        }
      }
    }
  }

  private static <T> T timed(String site, Supplier<T> parser) throws Exception {
    var work = new FutureTask<>(() -> {
      long start = System.nanoTime();
      T result = parser.get();
      System.out.printf(Locale.ROOT, "COLOUR-SUFFIX %s %.3f ms%n", site, (System.nanoTime() - start) / 1_000_000.0);
      return result;
    });
    Thread thread = new Thread(null, work, "colour-suffix-check", 1 << 20);
    thread.setDaemon(true);
    thread.start();
    return work.get(500, TimeUnit.MILLISECONDS);
  }

  private static List<SourceLine> lines(String first, String second) {
    return List.of(new SourceLine(first, FILE, 2), new SourceLine(second, FILE, 3));
  }
}
