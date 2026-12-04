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
package org.hl7.fhir.uml.conformance.compare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.hl7.fhir.uml.conformance.svg.SvgExtractor;
import org.hl7.fhir.uml.conformance.svg.SvgModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The node-gap floor of I10 is a layout quantity, measured in the image's own scale (decision 1358). */
class LayoutUnitTest {

  @TempDir Path tmp;

  @Test
  void aScaleStatementIsRecognised() {
    assertTrue(LayoutUnit.scan("scale 0.5\nA -> B\n").scaled());
    assertTrue(LayoutUnit.scan("  scale 1024 width\n").scaled());
    assertTrue(LayoutUnit.scan("SCALE max 800 width\n").scaled());
    assertFalse(LayoutUnit.scan("A -> B\n").scaled());
    // not statements: a comment, a block comment, a word that merely starts with scale, a member text
    assertFalse(LayoutUnit.scan("' scale 2\nA -> B\n").scaled());
    assertFalse(LayoutUnit.scan("/' scale 2\n'/\nA -> B\n").scaled());
    assertFalse(LayoutUnit.scan("scaled : int\n").scaled());
    assertFalse(LayoutUnit.scan("skinparam scale 2\n").scaled());
  }

  @Test
  void theFactorIsTheDeclaredOneAndNotTheFonts() {
    assertEquals(0.5, LayoutUnit.scan("scale 0.5\nA -> B\n").factor(), 1e-9);
    assertEquals(1.5, LayoutUnit.scan("scale 3/2\n").factor(), 1e-9);
    assertEquals(4, LayoutUnit.scan("scale 5\n").factor(), 1e-9);
    // the last statement wins; a fitting form has no fixed factor
    assertEquals(2, LayoutUnit.scan("scale 100 width\nscale 2\n").factor(), 1e-9);
    assertTrue(Double.isNaN(LayoutUnit.scan("scale 2\nscale max 800 width\n").factor()));
    assertTrue(Double.isNaN(LayoutUnit.scan("scale 300*200\n").factor()));
    // no statement: unit 1, whatever font size the source sets
    assertEquals(1, LayoutUnit.scan("skinparam defaultFontSize 7\n").factor(), 1e-9);
  }

  /** Decision 1368 item 4: a link {@code scale -3} and a member {@code scale : int} are not scale statements. */
  @Test
  void aScaleLinkOrAMemberIsNotAStatement() {
    assertFalse(LayoutUnit.scan("scale -3\n").scaled());
    assertFalse(LayoutUnit.scan("scale - 3\n").scaled());
    assertFalse(LayoutUnit.scan("class A {\n  scale : int\n}\n").scaled());
    assertFalse(LayoutUnit.scan("scale abc\n").scaled());
    assertFalse(LayoutUnit.scan("scale 0\n").scaled());
    assertNull(LayoutUnit.statementFactor("scale -> Bob"));
  }

  private static String entity(String id, String name, double x, double y, double size) {
    return "<g class=\"entity\" data-qualified-name=\"" + name + "\" id=\"" + id + "\"><rect x=\"" + x + "\" y=\"" + y
        + "\" width=\"30\" height=\"15\" fill=\"#F1F1F1\" style=\"stroke:#181818;stroke-width:0.25;\"/><text x=\""
        + (x + 3) + "\" y=\"" + (y + 10) + "\" fill=\"#000\" font-size=\"" + size + "\" textLength=\"10\">" + name
        + "</text></g>";
  }

  /** Two boxes on one rank, {@code gap} apart; the font size is that of a diagram drawn at {@code size / 14}. */
  private SvgModel pair(double gap, double size) throws Exception {
    String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" data-diagram-type=\"CLASS\" width=\"200px\" height=\"100px\""
        + " viewBox=\"0 0 200 100\" style=\"width:200px;height:100px;background:#FFFFFF;\"><g>"
        + entity("ent0001", "A", 10, 10, size) + entity("ent0002", "B", 40 + gap, 10, size) + "</g></svg>";
    Path f = Files.createTempFile(tmp, "g", ".svg");
    Files.writeString(f, svg);
    return SvgExtractor.extract(f);
  }

  @Test
  void theUnitIsTheDeclaredFactorOnlyForAScaledSource() throws Exception {
    SvgModel half = pair(9, 7);
    assertEquals(0.5, LayoutUnit.of(half, LayoutUnit.scan("scale 0.5\n")), 1e-9);
    // no scale statement: the fonts say nothing about the gaps
    assertEquals(1, LayoutUnit.of(half, LayoutUnit.Hints.NONE), 1e-9);
    assertEquals(1, LayoutUnit.of(half, LayoutUnit.scan("skinparam defaultFontSize 12\n")), 1e-9);
  }

  /**
   * Decision 1368 item 4: {@code scale 0.5} with labels set to 7 pt (drawn at 3.5) and the default 14 is a unit of
   * 0.5, not 0.25 as the font statistics gave.
   */
  @Test
  void smallFontsUnderHalfScaleAreNotReadAsAQuarterScale() throws Exception {
    SvgModel half = pair(9, 3.5);
    LayoutUnit.Hints h = LayoutUnit.scan("skinparam classFontSize 7\nscale 0.5\nA -> B\n");
    assertEquals(0.5, LayoutUnit.of(half, h), 1e-9);
  }

  /** A fitting form reads the factor from the edges' stroke width (default 1), not from the fonts. */
  @Test
  void aFittingFormReadsTheEdgeStroke() throws Exception {
    String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" data-diagram-type=\"CLASS\" width=\"200px\" height=\"100px\""
        + " viewBox=\"0 0 200 100\"><g>" + entity("ent0001", "A", 10, 10, 3.0) + entity("ent0002", "B", 60, 10, 3.0)
        + "<g class=\"link\" data-entity-1=\"ent0001\" data-entity-2=\"ent0002\" id=\"lnk3\">"
        + "<path d=\"M40,17 L60,17\" fill=\"none\" style=\"stroke:#181818;stroke-width:0.828;\"/>"
        + "<polygon points=\"60,17,56,15,56,19,60,17\" style=\"stroke:#181818;stroke-width:0.414;\"/></g></g></svg>";
    Path f = Files.createTempFile(tmp, "fit", ".svg");
    Files.writeString(f, svg);
    SvgModel m = SvgExtractor.extract(f);
    assertEquals(0.828, LayoutUnit.of(m, LayoutUnit.scan("scale max 1100 width\n")), 1e-9);
    // no edge to read: unit 1
    assertEquals(1, LayoutUnit.of(pair(9, 7), LayoutUnit.scan("scale 600 width\n")), 1e-9);
  }

  /**
   * The official drawing is at scale 0.5 with a gap of 9 (18 x 0.5, as the stored oracle output has it); so is ours.
   * The floor of 17 read in the image's pixels fires for ours and not for the official (which has no pair that close
   * in its own other rank here); read in layout units neither is a violation.
   */
  @Test
  void aScaledImageIsMeasuredInItsOwnUnits() throws Exception {
    // official: the two boxes are far apart; ours: 9 apart, both drawn at half size
    SvgModel off = pair(60, 7);
    SvgModel ours = pair(9, 7);
    ModelComparator mc = new ModelComparator(Tolerances.defaults());
    TierResult pixels = mc.geometry(Family.GRAPH, off, ours, Boolean.FALSE);
    assertTrue(pixels.issues.stream().anyMatch(s -> s.contains("I10 gap")), pixels.issues.toString());
    TierResult units = mc.geometry(Family.GRAPH, off, ours, Boolean.FALSE, new LayoutUnit.Hints(true, 0.5));
    assertFalse(units.issues.stream().anyMatch(s -> s.contains("I10 gap")), units.issues.toString());
    assertEquals("0.500", units.metrics.get("layoutUnitOurs"));
    // a real violation in layout units is still one: 5 at half size is a gap of 10 in layout units
    TierResult tooClose = mc.geometry(Family.GRAPH, off, pair(5, 7), Boolean.FALSE, new LayoutUnit.Hints(true, 0.5));
    assertTrue(tooClose.issues.stream().anyMatch(s -> s.contains("I10 gap")), tooClose.issues.toString());
  }

  @Test
  void theHintsOfACaseComeFromItsBlock() throws Exception {
    Path caseDir = Files.createDirectories(tmp.resolve("case"));
    Files.writeString(caseDir.resolve("case.puml"),
        "@startuml plain\nA -> B\n@enduml\n@startuml scaled\nskinparam defaultFontSize 12\nscale 0.8\nA -> B\n@enduml\n");
    Path official = Files.createDirectories(caseDir.resolve("official"));
    assertFalse(LayoutUnit.forCase(official, "plain.svg").scaled());
    LayoutUnit.Hints h = LayoutUnit.forCase(official, "scaled.svg");
    assertTrue(h.scaled());
    assertEquals(0.8, h.factor(), 1e-9);
    assertEquals(LayoutUnit.Hints.NONE, LayoutUnit.forCase(Files.createDirectories(tmp.resolve("none")), "x.svg"));
  }

  @Test
  void aDeclaredNodesepLowersTheGapFloor() throws Exception {
    assertEquals(5, LayoutUnit.scan("skinparam nodesep 5\nA -> B\n").nodesep());
    // a value the oracle ignores, a comment, a member text and a later declaration
    assertEquals(0, LayoutUnit.scan("skinparam nodesep 0\n").nodesep());
    assertEquals(0, LayoutUnit.scan("skinparam nodesep 7.5\n").nodesep());
    assertEquals(0, LayoutUnit.scan("' skinparam nodesep 5\n").nodesep());
    assertEquals(9, LayoutUnit.scan("skinparam nodesep 5\nskinparam nodesep 9\n").nodesep());
    assertEquals(4, new LayoutUnit.Hints(false, 1, 5).gapFloor(), 1e-9);
    assertEquals(17, new LayoutUnit.Hints(false, 1, 18).gapFloor(), 1e-9);
    assertEquals(17, new LayoutUnit.Hints(false, 1, 40).gapFloor(), 1e-9);
    assertEquals(17, LayoutUnit.Hints.NONE.gapFloor(), 1e-9);
    // official and ours 60 and 10 apart: with nodesep 5 declared a gap of 10 is a gap the source asked for
    SvgModel off = pair(60, 14);
    SvgModel ours = pair(10, 14);
    ModelComparator mc = new ModelComparator(Tolerances.defaults());
    assertTrue(mc.geometry(Family.GRAPH, off, ours, Boolean.FALSE, LayoutUnit.Hints.NONE).issues.stream()
        .anyMatch(s -> s.contains("I10 gap")));
    assertFalse(mc.geometry(Family.GRAPH, off, ours, Boolean.FALSE, new LayoutUnit.Hints(false, 1, 5)).issues.stream()
        .anyMatch(s -> s.contains("I10 gap")));
    // below the declared nodesep is still a violation
    assertTrue(mc.geometry(Family.GRAPH, off, pair(3, 14), Boolean.FALSE, new LayoutUnit.Hints(false, 1, 5)).issues
        .stream().anyMatch(s -> s.contains("I10 gap")));
  }
}
