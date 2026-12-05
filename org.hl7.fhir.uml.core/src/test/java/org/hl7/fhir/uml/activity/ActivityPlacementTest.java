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
package org.hl7.fhir.uml.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.FontGeometryEvidence;
import org.junit.jupiter.api.Test;

/**
 * The placement model of spec activity section 20 (decision 1377): which diagrams it takes, the compression mapping,
 * and the worked examples of 20.11 against the stored oracle output.
 */
class ActivityPlacementTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  /** The construct that keeps a diagram on the structured layout, or null when the model places it. */
  static String gap(String body) {
    List<SourceLine> lines = new ArrayList<>();
    int n = 1;
    for (String l : body.split("\n", -1)) {
      lines.add(new SourceLine(l, "a.puml", n++));
    }
    ActivityParser.Result pr = ActivityParser.parse(lines, "a.puml", Map.of(), Limits.defaults());
    ActivityDiagram d = pr.diagram().orElseThrow();
    SkinparamStore sp = new SkinparamStore();
    SkinparamReader reader = new SkinparamReader(sp);
    for (SourceLine sl : d.directives()) {
      reader.accept(sl.line(), sl.text());
    }
    reader.finish();
    ActStyle.applyStyleBlocks(d.styleLines(), sp);
    ActStyle as = new ActStyle(StyleResolver.withDefaults(null, sp), d.plainTheme());
    return ActivityPlacement.unsupported(new ActivityLayout(as, new JdkTextMeasurer(), null), d);
  }

  private static String svg(String body) {
    RenderResult r = R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("a.puml"));
    assertFalse(r.hasErrors(), r.issues().toString());
    return r.images().get(0).svg();
  }

  private static double[] text(String svg, String text) {
    Matcher m = Pattern.compile("<text x=\"([0-9.]+)\" y=\"([0-9.]+)\"[^>]*>" + Pattern.quote(text) + "<").matcher(svg);
    assertTrue(m.find(), text + "\n" + svg);
    return new double[] {Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2))};
  }

  @Test
  void theModelTakesTheConstructsOfSection20() {
    assertNull(gap("start\n:A;\nstop"));
    assertNull(gap("start\nif (C?) then (yes)\n:A;\nelse (no)\n:B;\nendif\nstop"));
    assertNull(gap("start\nif (C?) then (yes)\n:A;\nendif\nstop"));
    assertNull(gap("start\nif (C?) then (yes)\n:A;\nelse (no)\nstop\nendif\n:Z;"));
    assertNull(gap("start\nif (C?) then\n:A;\nelseif (D?) then\n:B;\nelse\n:E;\nendif\nstop"));
    assertNull(gap("start\nswitch (S)\ncase (a)\n:A;\ncase (b)\n:B;\nendswitch\nstop"));
    assertNull(gap("start\n:A;\ndetach\n:B;\nend"));
    assertNull(gap("!theme plain\nstart\n:A;\n-[#red]->\n:B;"));
    // round 2 (spec 22.1, 22.5): other font sizes, multi-line conditions and labels, one note per element
    assertNull(gap("skinparam defaultFontSize 14\nstart\nif (C\\nD?) then (y\\nz)\n:A;\nelse\n:B;\nendif"));
    assertNull(gap("start\n:A;\nnote right: n\n:B;\nfloating note left: m\nstop"));
    // spec 22.2, 22.3: closed decisions in fork lanes, fork and split with empty lanes
    assertNull(gap("start\nfork\nif (C?) then\n:A;\nstop\nelse\n:B;\nstop\nendif\nfork again\nend fork\nstop"));
    assertNull(gap("start\nsplit\n:A;\nsplit again\n:B;\nend split\nstop"));
    // spec 22.4: repeat with an action or a diamond first, with or without a condition or a body
    assertNull(gap("start\nrepeat :A;\n:B;\nrepeat while (C?) is (y) not (n)\nstop"));
    assertNull(gap("start\nrepeat\nrepeat while\nstop"));
    // spec 22.8: the deprecation banner of a colour prefix is page furniture, not a row of the model
    assertNull(gap("start\n#pink:A;\nstop"));
    // spec 22.6: titled partitions, empty or nested
    assertNull(gap("start\npartition P {\n:A;\n}\npartition Q {\n}\nstop"));
    // round 3 (spec 23.3-23.5, decision 1385): one action and detach beside the decision, labels, a missing endif,
    // skinparam Padding and centred text
    assertNull(gap("start\nif (C?) then (yes)\n:A;\nelse (no)\n:B;\ndetach\nendif\n:Z;\nstop"));
    assertNull(gap("start\nif (C?) then\n:A;\ndetach\nelse\n:B;\nendif"));
    assertNull(gap("start\nif (C?) then (no)\n:X;\nstop\nelse (yes)\nlabel here\n:B;\nendif\n:Z;\nstop"));
    assertNull(gap("start\nif (C?) then (no)\n:X;\nstop\nelse (yes)\n:B;"));
    assertNull(gap("skinparam Padding 2\nstart\nif (C?) then (yes)\n:A;\nendif\nstop"));
    assertNull(gap("skinparam DefaultTextAlignment center\nstart\n:One\ntwo three;\nstop"));
  }

  @Test
  void aBranchOfOneActionAndDetachIsDrawnBesideTheDecision() {
    // spec 23.3, ACT-11-placement-detach-beside/else-short: canvas 269 x 253
    String s = svg("start\nif (Matched?) then (Yes)\n:A;\nelse (nothing)\n:BBBBBBBBBB;\ndetach\nendif\n:Z;\nstop");
    assertTrue(FontGeometryEvidence.contains(s, "width=\"269px\" height=\"253px\""), s);
    assertEquals(170.207, text(s, "BBBBBBBBBB")[0], 0.002);
    assertEquals(71.535, text(s, "BBBBBBBBBB")[1], 0.002);
    assertEquals(98.817, text(s, "nothing")[0], 0.002);
    assertEquals(179.212, text(s, "Z")[1], 0.002);
  }

  @Test
  void everyOtherConstructKeepsTheStructuredLayout() {
    assertEquals("note on a block, before any element, or a second note on one element",
        gap("start\n:A;\nnote left: n\nnote right: m\nstop"));
    assertEquals("while", gap("start\nwhile (C?)\n:A;\nendwhile\nstop"));
    assertEquals("repeat with a backward action",
        gap("start\nrepeat\n:A;\nbackward :B;\nrepeat while (C?)\nstop"));
    assertEquals("end merge or a labelled end fork", gap("start\nfork\n:A;\nfork again\n:B;\nend merge\nstop"));
    assertEquals("fork in a fork lane",
        gap("start\nfork\nfork\n:A;\nfork again\n:B;\nend fork\nfork again\n:C;\nend fork\nstop"));
    assertEquals("group, package, rectangle, card or an untitled partition", gap("start\ngroup G {\n:A;\n}\nstop"));
    assertEquals("lane", gap("|L1|\nstart\n:A;\n|L2|\nstop"));
    assertEquals("labelled or hidden arrow", gap("start\n-> go;\n:A;"));
    assertEquals("multi-line condition", gap("start\nswitch (C\\nD?)\ncase (a)\n:A;\ncase (b)\n:B;\nendswitch"));
    assertEquals("switch with fewer than two cases", gap("start\nswitch (S)\ncase (a)\n:A;\nendswitch"));
    assertEquals("both branches ending in detach after other elements",
        gap("start\nif (C?) then\n:A;\ndetach\nelse\n:B;\ndetach\nendif"));
    assertEquals("hline, shadowing or a condition style", gap("skinparam conditionEndStyle hline\nstart\n:A;"));
    assertEquals("elseif or switch with a label font other than 11 px",
        gap("skinparam defaultFontSize 14\nstart\nswitch (S)\ncase (a)\n:A;\ncase (b)\n:B;\nendswitch"));
  }

  @Test
  void compressionShrinksWideGapsAndKeepsPointsInAGapNearTheirSide() {
    ActivityPlacement.Axis a = ActivityPlacement.Axis.of(List.of(new double[] {0, 10}, new double[] {40, 50},
        new double[] {55, 60}), 10);
    assertEquals(1, a.gaps());
    assertEquals(0, a.map(0), 1e-9);
    assertEquals(10, a.map(10), 1e-9);
    assertEquals(20, a.map(40), 1e-9);
    assertEquals(35, a.map(55), 1e-9);
    // a bend 4 below the first item stays 4 below it, one 3 above the second stays 3 above it
    assertEquals(14, a.map(14), 1e-9);
    assertEquals(17, a.map(37), 1e-9);
  }

  @Test
  void workedExampleAThen24() {
    // spec 20.11 A, ACT-03-placement-ifelse/then-24: one x cut of 11.142, canvas 293 x 215
    String s = svg("start\nif (C?) then (yes)\n:AAAAAAAAAAAAAAAAAAAAAAAA;\nelse (no)\n:B;\nendif\nstop");
    assertTrue(FontGeometryEvidence.contains(s, "width=\"293px\" height=\"215px\""), s);
    assertEquals(255.111, text(s, "B")[0], 0.002);
    assertEquals(26, text(s, "AAAAAAAAAAAAAAAAAAAAAAAA")[0], 0.001);
    assertTrue(s.contains("<polygon points=\"185.527,55,209.527,55,221.527,67,209.527,79,185.527,79,173.527,67"), s);
    assertTrue(s.contains("<ellipse cx=\"197.527\" cy=\"184.133\" rx=\"11\""), s);
  }

  @Test
  void workedExampleBRowsKeepTheirNominalGaps() {
    // spec 20.11 B, ACT-03-placement-vertical/rows-3: no y gap is wider than 20, canvas 139 x 353
    String s = svg("start\nif (C?) then\n:A1\nA1\nA1;\n:A2;\nelse\n:B;\n:B2;\n:B3;\nendif\nstop");
    assertTrue(FontGeometryEvidence.contains(s, "width=\"139px\" height=\"353px\""), s);
  }

  @Test
  void aBesideStopSitsAtTheLabelGapRightOfTheTip() {
    // ACT-03-placement-beside/then-stop: the ring 28.483 (label 17.483 + 11) right of the tip
    String s = svg("start\nif (C?) then (yes)\nstop\nelse (no)\n:B;\nendif\n:Z;");
    assertTrue(s.contains("width=\"143px\" height=\"211px\""), s);
    assertTrue(FontGeometryEvidence.contains(s, "<ellipse cx=\"112.483\" cy=\"67\" rx=\"11\""), s);
    assertEquals(45.373, text(s, "Z")[0], 0.001);
    assertEquals(179.212, text(s, "Z")[1], 0.002);
  }

  @Test
  void trailingBlanksOfAMultiLineNoteWidenItWithoutBeingDrawn() {
    // corpus HL7/cgm flow: a note line ending in eight blanks makes the note (and here the canvas) wider
    String plain = svg("start\n:A;\nnote right\nlong line\nx\nend note\nstop");
    String padded = svg("start\n:A;\nnote right\nlong line        \nx\nend note\nstop");
    Matcher a = Pattern.compile("width=\"([0-9]+)px\"").matcher(plain);
    Matcher b = Pattern.compile("width=\"([0-9]+)px\"").matcher(padded);
    assertTrue(a.find() && b.find());
    assertTrue(Integer.parseInt(b.group(1)) > Integer.parseInt(a.group(1)) + 20, plain + "\n" + padded);
    assertTrue(padded.contains(">long line<"), padded);
  }

  @Test
  void aBlankNoteLineIsOneNoBreakSpaceWithoutALength() {
    // corpus MII-PRO-Terminologie-Entscheidungsbaum: the blank line between two parts of a note
    String s = svg("start\n:A;\nnote right\n  first\n  \n  second\nend note\nstop");
    assertTrue(Pattern.compile("<text (?![^>]*textLength)[^>]*>\u00A0</text>").matcher(s).find(), s);
  }

  @Test
  void aChainWithoutElseDrawsItsElseLineFourteenRightOfTheLastTip() {
    // ACT-03-elseif-lane-distance/chain-f: the axis is placed by the virtual column, the line drawn at tip + 14
    String s = svg("start\nif (C1?) then (a)\n  :A;\nelseif (C2?) then (b)\n  :B;\nendif\nstop");
    assertTrue(s.contains("width=\"190px\" height=\"227px\""), s);
    assertTrue(s.contains("<ellipse cx=\"108\" cy=\"25\""), s);
    assertTrue(s.contains("<line x1=\"141\" y1=\"67\" x2=\"155\" y2=\"67\""), s);
  }
}
