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

  /** A drawing {@code w} wide with two boxes and one link whose shaft has stroke width {@code stroke}. */
  private SvgModel linked(double w, double stroke) throws Exception {
    String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" data-diagram-type=\"CLASS\" width=\"" + w + "px\""
        + " height=\"100px\" viewBox=\"0 0 " + (int) w + " 100\"><g>" + entity("ent0001", "A", 10, 10, 3.0)
        + entity("ent0002", "B", 60, 10, 3.0)
        + "<g class=\"link\" data-entity-1=\"ent0001\" data-entity-2=\"ent0002\" id=\"lnk3\">"
        + "<path d=\"M40,17 L60,17\" fill=\"none\" style=\"stroke:#181818;stroke-width:" + stroke + ";\"/>"
        + "<polygon points=\"60,17,56,15,56,19,60,17\" style=\"stroke:#181818;stroke-width:0.414;\"/></g></g></svg>";
    Path f = Files.createTempFile(tmp, "fit", ".svg");
    Files.writeString(f, svg);
    return SvgExtractor.extract(f);
  }

  /**
   * Decision 1369 S5: a fitting form is read from a drawing's strokes only when the source declares nothing that can
   * restyle them. A {@code max} drawing under its target was not reduced (unit 1, times dpi / 96); with nothing exact
   * and a styled source the unit is 1 and the basis says so.
   */
  @Test
  void aFittingFormIsExactOrOne() throws Exception {
    LayoutUnit.Hints max = LayoutUnit.scan("scale max 1100 width\n");
    assertEquals(new LayoutUnit.Fit(true, 1100, Double.NaN), max.fit());
    assertEquals(new LayoutUnit.Fit(false, 300, 200), LayoutUnit.scan("scale 300*200\n").fit());
    assertEquals(new LayoutUnit.Fit(false, Double.NaN, 320), LayoutUnit.scan("scale 320 height\n").fit());
    // reduced (as wide as the target), no link styling: the default stroke 1 times the factor
    double[] u = LayoutUnit.units(linked(1100.476, 0.828), linked(1101.6, 0.817), max);
    assertEquals(0.828, u[0], 1e-9);
    assertEquals(0.817, u[1], 1e-9);
    assertEquals("the default link stroke (the source declares no link styling)", LayoutUnit.basis(u[2]));
    // the same with anything that can restyle a link stroke: not read, unit 1
    for (String style : new String[] {"skinparam ArrowThickness 2", "skinparam BorderThickness 1", "A -[bold]-> B",
        "A -[thickness=3]-> B", "!theme toy", "!include common.iuml", "<style>"}) {
      LayoutUnit.Hints styled = LayoutUnit.scan(style + "\nscale max 1100 width\n");
      u = LayoutUnit.units(linked(1100.476, 0.828), linked(1101.6, 0.817), styled);
      assertEquals(1, u[0], 1e-9, style);
      assertEquals(1, u[1], 1e-9, style);
      assertEquals("unknown for a fitting form: unit 1", LayoutUnit.basis(u[2]), style);
    }
    // below the target: exactly 1; with dpi 192, exactly 2
    assertEquals(1, LayoutUnit.of(linked(730, 1), max), 1e-9);
    assertEquals(2, LayoutUnit.of(linked(1460, 2), LayoutUnit.scan("skinparam dpi 192\nscale max 1100 width\n")), 1e-9);
    // not a max form: never exact; unstyled, the stroke; styled, 1
    assertEquals(0.5, LayoutUnit.of(linked(200, 0.5), LayoutUnit.scan("scale 600 width\n")), 1e-9);
    assertEquals(1, LayoutUnit.of(linked(200, 0.5), LayoutUnit.scan("!theme toy\nscale 600 width\n")), 1e-9);
    // no edge to read: unit 1
    assertEquals(1, LayoutUnit.of(pair(9, 7), LayoutUnit.scan("scale 600 width\n")), 1e-9);
  }

  /**
   * Decision 1369 S5 (the review's case): {@code skinparam ArrowThickness 2} under a fitting form that halves the
   * official drawing gives shafts of width 1 there, which the stroke reading took for unit 1. Our drawing is below the
   * target, so its unit is exactly 1 with shafts of width 2; the official unit is 1 x 1 / 2 = 0.5, whatever thickness
   * the source sets.
   */
  @Test
  void arrowThicknessUnderHalfScaleIsNotReadAsUnitOne() throws Exception {
    LayoutUnit.Hints h = LayoutUnit.scan("skinparam ArrowThickness 2\nscale max 300 width\nA -> B\n");
    SvgModel off = linked(300.5, 1.0);
    SvgModel ours = linked(280, 2.0);
    double[] u = LayoutUnit.units(off, ours, h);
    assertEquals(0.5, u[0], 1e-9);
    assertEquals(1, u[1], 1e-9);
    assertEquals("one exact, the other by the ratio of the link strokes", LayoutUnit.basis(u[2]));
    TierResult r = new ModelComparator(Tolerances.defaults()).geometry(Family.GRAPH, off, ours, Boolean.FALSE, h);
    assertEquals("0.500", r.metrics.get("layoutUnitOfficial"));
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

  /**
   * Decision 1374 F8 (a): inline link styles and thick arrows restyle a link's stroke, so a fitting form under them is not
   * read from the default stroke (a component diagram with such a link at scale 0.563 read unit 1.127 before).
   */
  @Test
  void inlineLinkStylesAndThickArrowsAreLinkStyling() throws Exception {
    for (String style : new String[] {"A ==> B", "A <== B", "A --> B #line.bold", "A --> B #line:red;line.bold",
        "[A] --> [B] #line.dashed", "class A #line.bold", "A -[#red,bold]-> B", "A --> B #red;line.bold",
        "skinparam arrow {\n  thickness 2\n}", "skinparam {\n  ArrowThickness 2\n}"}) {
      LayoutUnit.Hints h = LayoutUnit.scan(style + "\nscale max 300 width\n");
      assertTrue(h.strokesStyled(), style);
      double[] u = LayoutUnit.units(linked(300.4, 1.127), linked(300.2, 1.127), h);
      assertEquals("unknown for a fitting form: unit 1", LayoutUnit.basis(u[2]), style);
    }
    // plain links, a bold font and a separator line of a note are not link styling
    for (String plain : new String[] {"A --> B", "A -[#red]-> B", "skinparam classFontStyle bold", "note \"== x ==\" as N"}) {
      assertFalse(LayoutUnit.scan(plain + "\nscale max 300 width\n").strokesStyled(), plain);
    }
  }

  /**
   * Decision 1374 F8 (b): the stroke ratio assumes both drawings style their links alike. The source sets
   * {@code ArrowThickness 2}; the official drawing is halved (shafts 2 x 0.5 = 1), ours is below the target (unit 1)
   * but ignored the thickness (shafts 1). The ratio would give the official unit 1; our exact side does not draw the
   * declared stroke, so the ratio is not trusted and the unit is unknown.
   */
  @Test
  void theStrokeRatioNeedsBothDrawingsToStyleAlike() throws Exception {
    LayoutUnit.Hints h = LayoutUnit.scan("skinparam ArrowThickness 2\nscale max 300 width\nA -> B\n");
    double[] u = LayoutUnit.units(linked(300.5, 1.0), linked(280, 1.0), h);
    assertEquals("unknown for a fitting form: unit 1", LayoutUnit.basis(u[2]));
    // a styling whose natural stroke is not known (here a style block) cannot be checked either
    LayoutUnit.Hints block = LayoutUnit.scan("<style>\narrow { LineThickness 2 }\n</style>\nscale max 300 width\n");
    assertEquals("unknown for a fitting form: unit 1",
        LayoutUnit.basis(LayoutUnit.units(linked(300.5, 1.0), linked(280, 2.0), block)[2]));
  }

  /**
   * Decision 1374 F9: {@code dpi} is read as the skinparam reader reads it, in a block as well as flat and through an
   * include; a {@code max} drawing at {@code dpi 48} below its target has unit 0.5, not 1.
   */
  @Test
  void dpiIsReadInEveryForm() throws Exception {
    SvgModel at48 = linked(140, 0.5);
    assertEquals(0.5, LayoutUnit.of(at48, LayoutUnit.scan("skinparam {\n  dpi 48\n}\nscale max 300 width\n")), 1e-9);
    assertEquals(0.5, LayoutUnit.of(at48, LayoutUnit.scan("skinparam dpi 48\nscale max 300 width\n")), 1e-9);
    Path caseDir = Files.createDirectories(tmp.resolve("dpi"));
    Files.writeString(caseDir.resolve("common.iuml"), "skinparam {\n  dpi 48\n}\n");
    Files.writeString(caseDir.resolve("case.puml"), "@startuml\n!include common.iuml\nscale max 300 width\nA -> B\n@enduml\n");
    Path official = Files.createDirectories(caseDir.resolve("official"));
    LayoutUnit.Hints h = LayoutUnit.forCase(official, "case.svg");
    assertEquals(0.5, h.dpi(), 1e-9);
    assertEquals(0.5, LayoutUnit.of(at48, h), 1e-9);
  }

  /** Decision 1374 F9 (nit): a fractional target; a reduced drawing as wide as the floored target is not "below" it. */
  @Test
  void aFractionalTargetIsFloored() throws Exception {
    LayoutUnit.Hints h = LayoutUnit.scan("scale max 100.5 width\n");
    assertTrue(Double.isNaN(LayoutUnit.exact(linked(100, 0.995), h)));
    assertEquals(1, LayoutUnit.exact(linked(90, 1), h), 1e-9);
  }

  /**
   * Decision 1390 F4: {@code dpi} multiplies the unscaled and the declared units too. With {@code dpi 192} a default
   * stroke is drawn 2 wide and the unit is 2; with {@code scale 0.5} as well, the stroke is 1 and the unit 1.
   */
  @Test
  void dpiMultipliesTheUnscaledAndTheDeclaredUnits() throws Exception {
    double[] u = LayoutUnit.units(linked(400, 2), linked(400, 2), LayoutUnit.scan("skinparam dpi 192\nA -> B\n"));
    assertEquals(2, u[0], 1e-9);
    assertEquals(2, u[1], 1e-9);
    assertEquals(0, u[2], 1e-9);
    u = LayoutUnit.units(linked(200, 1), linked(200, 1), LayoutUnit.scan("skinparam dpi 192\nscale 0.5\nA -> B\n"));
    assertEquals(1, u[0], 1e-9);
    assertEquals(1, u[1], 1e-9);
    assertEquals(1, LayoutUnit.of(linked(200, 1), LayoutUnit.scan("skinparam {\n  dpi 192\n}\nscale 1/2\n")), 1e-9);
    assertEquals(0.25, LayoutUnit.of(linked(50, 0.25), LayoutUnit.scan("skinparam dpi 48\nscale 0.5\n")), 1e-9);
    // a dpi the renderer does not apply leaves the unit alone
    assertEquals(0.5, LayoutUnit.of(linked(100, 0.5), LayoutUnit.scan("skinparam dpi 9999\nscale 0.5\n")), 1e-9);
    assertEquals(1, LayoutUnit.of(linked(100, 1), LayoutUnit.scan("A -> B\n")), 1e-9);
  }
}
