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
import org.junit.jupiter.api.Test;

/**
 * Round 2 review fixes (decision 1326): a taller member of an {@code &} row moves the shafts of the row, and what an
 * earlier member did (a bar, a cross, a created head) moves with its shaft; a frame, divider, delay or reference ends
 * the row.
 */
class SequenceParallelRowTest {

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

  /** The y of every horizontal message shaft (a solid line of the line colour), in drawing order. */
  private static List<Double> shafts(String svg) {
    List<Double> out = new ArrayList<>();
    Matcher m = Pattern.compile("<line x1=\"[0-9.]+\" y1=\"([0-9.]+)\" x2=\"[0-9.]+\" y2=\"([0-9.]+)\" "
        + "style=\"stroke:#181818;stroke-width:1;\"/>").matcher(svg);
    while (m.find()) {
      if (m.group(1).equals(m.group(2))) {
        out.add(Double.parseDouble(m.group(1)));
      }
    }
    return out;
  }

  private static double number(String svg, String regex) {
    Matcher m = Pattern.compile(regex).matcher(svg);
    assertTrue(m.find(), regex + " in " + svg);
    return Double.parseDouble(m.group(1));
  }

  private static double lifeline(String svg, int participant) {
    return number(svg, "(?s)id=\"part" + participant + "-lifeline\"[^>]*>.*?<line x1=\"([0-9.]+)\"");
  }

  @Test
  void nestedParallelMessageStartsAtTheOuterArrowsNaturalEnd() {
    String heads = "participant Aa\nparticipant Bb\nparticipant Cc\nparticipant Dd\n";
    String natural = svg(heads + "Aa -> Dd");
    String parallel = svg(heads + "Aa -> Dd\n& Bb -> Cc : a wide second label");
    assertEquals(lifeline(natural, 1), lifeline(parallel, 1), 0.001);
    assertEquals(lifeline(natural, 4), lifeline(parallel, 2), 0.001);
  }

  @Test
  void laterReverseParallelGroupBuildsOnTheEarlierBound() {
    String s = svg("skinparam Padding 2\nparticipant Aa\nparticipant Bb\nparticipant Cc\nparticipant Dd"
        + "\nBb --> Aa : a label here\n& Cc --> Aa\n& Dd --> Aa"
        + "\nBb -> Aa : a label here\n& Cc -> Aa");
    assertEquals(355.889, lifeline(s, 1), 0.001);
  }

  @Test
  void aBarOpenedByAnEarlierMemberStartsAtTheMovedShaft() {
    String svg = svg("A -> B ++ : first\n& A -> C : second\\nline\nC -> B : follow");
    double shaft = shafts(svg).get(0);
    assertEquals(shaft, shafts(svg).get(1), 1e-9, "both members share the row's shaft");
    assertEquals(shaft, number(svg, "<rect x=\"[0-9.]+\" y=\"([0-9.]+)\" width=\"10\" height=\"[0-9.]+\" fill=\"#FFF\""),
        0.01);
  }

  @Test
  void aCrossOfAnEarlierMemberIsCentredOnTheMovedShaft() {
    String svg = svg("A -> B !! : first\n& A -> C : second\\nline\nC -> A : follow");
    double shaft = shafts(svg).get(0);
    double top = number(svg, "<line x1=\"[0-9.]+\" y1=\"([0-9.]+)\" x2=\"[0-9.]+\" y2=\"[0-9.]+\" style=\"stroke:#A80036;");
    assertEquals(shaft - 9, top, 0.01);
  }

  /** The y of the head that is neither at the top nor at the bottom of the diagram: the created one. */
  private static double createdHeadY(String svg) {
    java.util.TreeSet<Double> ys = new java.util.TreeSet<>();
    Matcher m = Pattern.compile("<rect x=\"[0-9.]+\" y=\"([0-9.]+)\" width=\"[0-9.]+\" height=\"[0-9.]+\" fill=\"#E2E2F0\"")
        .matcher(svg);
    while (m.find()) {
      ys.add(Double.parseDouble(m.group(1)));
    }
    assertEquals(3, ys.size(), ys.toString());
    return ys.higher(ys.first()); // the first is the top row, the last the bottom row
  }

  @Test
  void aCreatedHeadOfAnEarlierMemberFollowsTheMovedShaft() {
    String one = svg("create B\nA -> B : first\nA -> C : other");
    String row = svg("create B\nA -> B : first\n& A -> C : second\\nline");
    // the head sits the same distance above the shaft of its creating message whatever the row's height
    assertEquals(shafts(one).get(0) - createdHeadY(one), shafts(row).get(0) - createdHeadY(row), 0.01);
  }

  @Test
  void aHeadCreatedByTheLastMemberOfTheRowStartsFromTheFinalShaft() {
    String alone = svg("A -> B : first\nA -> C ** : second\\nline");
    String row = svg("A -> B : first\n& A -> C ** : second\\nline");
    // the head sits the same distance above the shaft of its creating message whether or not the message is a member
    assertEquals(shafts(alone).get(1) - createdHeadY(alone), shafts(row).get(1) - createdHeadY(row), 0.01);
  }

  @Test
  void aDividerEndsTheRowAnAmpersandCouldJoin() {
    String with = svg("A -> B : first\n== sep ==\n& A -> C : second\\nline");
    String without = svg("A -> B : first\n== sep ==\nA -> C : second\\nline");
    assertEquals(shafts(without), shafts(with), "the message after the divider stays below it");
  }

  @Test
  void aFrameAndADelayAndAReferenceEndTheRowToo() {
    for (String boundary : List.of("alt x\nA -> B : inner\nend", "...", "ref over A, B : r")) {
      String with = svg("A -> B : first\n" + boundary + "\n& A -> C : second\\nline");
      String without = svg("A -> B : first\n" + boundary + "\nA -> C : second\\nline");
      assertEquals(shafts(without), shafts(with), boundary);
    }
  }
}
