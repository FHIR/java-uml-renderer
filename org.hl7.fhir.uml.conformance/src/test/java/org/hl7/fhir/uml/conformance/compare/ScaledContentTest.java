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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.hl7.fhir.uml.conformance.svg.SvgExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScaledContentTest {

  private static final String FIT = "scale 320 width";
  private static final String OFF = text("12.049", "label") + text("8", "label") + dash("0.609,1.219") + stroke("1");
  private static final String OURS = text("12.073", "label") + text("8.016", "label") + dash("0.611,1.221") + stroke("1.002");
  private final ModelComparator comparator = new ModelComparator(Tolerances.defaults());

  @TempDir Path tmp;

  @Test
  void fitsShareOneRatioWithinSvgRounding() throws IOException {
    assertTrue(compare(OFF, OURS, FIT).pass);
    assertTrue(compare(OURS, OFF, FIT).pass);
    for (String form : List.of("scale max 320 width", "scale 10 height", "scale 320*10")) {
      assertTrue(compare(OFF, OURS, form).pass, form);
    }
  }

  @Test
  void aChangedSizeOrDashCannotEstablishItsOwnRatio() throws IOException {
    assertFalse(compare(text("12", "label"), text("14", "label"), FIT).pass);
    assertFalse(compare(text("12", "label"), text("13", "label"), FIT).pass);
    assertFalse(compare(dash("2,4"), dash("2.1,4.2"), FIT).pass);
    assertTrue(compare(dash("2,4"), dash("2.001,4"), FIT).pass);
  }

  @Test
  void correspondingStrokesConstrainEvenSmallChanges() throws IOException {
    String off = text("12", "label") + stroke("1");
    assertFalse(compare(off, text("13", "label") + stroke("1"), FIT).pass);
    assertFalse(compare(OFF, OURS.replace("stroke-width='1.002'", "stroke-width='1'"), FIT).pass);
    assertTrue(compare(off, text("13", "label") + stroke("1.083"), FIT).pass);
    assertTrue(compare(off, text("12", "label") + stroke("1.083"), FIT).pass);
  }

  @Test
  void changingTheModeOfAnUnchangedStrokeInventoryCannotExplainAScale() throws IOException {
    assertFalse(compare(text("12", "label") + stroke("6") + stroke("6") + stroke("7"),
        text("14", "label") + stroke("6") + stroke("7") + stroke("7"), FIT).pass);
  }

  @Test
  void largerFitChangeRequiresCorroboratingStrokesAndStaysBounded() throws IOException {
    String off = text("14", "label") + stroke("0.93");
    String ours = text("11.952", "label") + stroke("0.794");
    assertTrue(compare(off, ours, FIT).pass);
    assertTrue(compare(ours, off, FIT).pass);
    assertFalse(compare(off, ours.replace("0.794", "0.93"), FIT).pass);
    assertFalse(compare(off, text("11.2", "label") + stroke("0.744"), FIT).pass);
  }

  @Test
  void checksRelativeFontSizesAndWordMultiplicity() throws IOException {
    assertFalse(compare(OFF, OURS.replace("8.016", "8.1"), FIT).pass);
    assertFalse(compare(OFF, OURS + text("8.016", "label"), FIT).pass);
    // Both values still round to the same tenth, but only the first word's size changed.
    String off = text("12", "first") + text("8", "second");
    String ours = text("12.01", "first") + text("8", "second");
    assertEquals(List.of("font sizes and dash patterns do not agree at one drawing scale"),
        compare(off, ours, FIT).issues);
    assertTrue(compare(off, ours, "").pass);
  }

  @Test
  void checksDashLengthsAgainstTextAndEachOther() throws IOException {
    assertFalse(compare(OFF, OURS.replace("0.611,1.221", "0.611,1.225"), FIT).pass);
    assertFalse(compare(OFF, OURS.replace("0.611,1.221", "0.609,1.219"), FIT).pass);
    assertFalse(compare(OFF, OURS + dash("6,3"), FIT).pass);
    assertFalse(compare(OFF, OURS.replace("0.611,1.221", "0.611"), FIT).pass);
  }

  @Test
  void stillRequiresExactWordsAndStyle() throws IOException {
    assertFalse(compare(OFF, OURS.replace("label", "other"), FIT).pass);
    for (String style : List.of("fill='#FF0000'", "font-weight='bold'", "font-style='italic'",
        "text-decoration='underline'")) {
      assertFalse(compare(OFF, OURS.replaceFirst("<text", "<text " + style), FIT).pass, style);
    }
  }

  @Test
  void fixedAndUnreducedScalesKeepTheUnscaledRule() throws IOException {
    for (String form : List.of("scale 1.5", "scale 2/3", "scale max 400 width", "scale 0 width")) {
      assertTrue(compare(text("12.01", "label"), text("12.04", "label"), form).pass, form);
      assertEquals(compare(OFF, OURS, "").issues, compare(OFF, OURS, form).issues, form);
      assertFalse(compare(dash("1.2,3"), dash("1.201,3"), form).pass, form);
    }
  }

  @Test
  void unscaledDiagnosticsKeepTheOriginalPrecisionAndOrdering() throws IOException {
    assertEquals(List.of(
        "text missing (x1): label  [#000000, 12.0pt]",
        "text unexpected (x1): label  [#000000, 12.1pt]",
        "dash pattern missing: 0.609,1.219",
        "dash pattern unexpected: 0.611,1.221"), compare(OFF, OURS, "' " + FIT).issues);
  }

  @Test
  void caseComparatorReadsFitHintsForRuleDiagrams() throws IOException {
    Path official = Files.createDirectory(tmp.resolve("official"));
    Path ours = Files.createDirectory(tmp.resolve("ours"));
    Files.writeString(official.resolve("diagram.svg"), svg(OFF));
    Files.writeString(ours.resolve("diagram.svg"), svg(OURS));
    Path source = tmp.resolve("case.puml");
    Files.writeString(tmp.resolve("fit.puml"), "!define WIDTH 320\nscale WIDTH width\n");
    CaseComparator cases = new CaseComparator(Tolerances.defaults(), false);
    String start = "@startuml diagram\n";
    String end = "A -> B\n@enduml\n";
    Files.writeString(source, start + "!if 0\n" + FIT + "\n!include fit.puml\n!endif\n" + end);
    assertFalse(cases.compare("diagram", official, ours, null, false).t1());
    Files.writeString(source, start + "!include fit.puml\n" + end);
    assertTrue(cases.compare("diagram", official, ours, null, false).t1());
  }

  private TierResult compare(String off, String ours, String source) throws IOException {
    return comparator.content(SvgExtractor.extract(svg(off)), SvgExtractor.extract(svg(ours)), LayoutUnit.scan(source));
  }

  private static String svg(String content) {
    return "<svg xmlns='http://www.w3.org/2000/svg' data-diagram-type='SEQUENCE' width='320' height='10'>"
        + content + "</svg>";
  }

  private static String text(String size, String word) {
    return "<text font-size='" + size + "'>" + word + "</text>";
  }

  private static String stroke(String width) {
    return "<line x2='10' stroke='black' stroke-width='" + width + "'/>";
  }

  private static String dash(String lengths) {
    return "<line x2='10' stroke='none' stroke-dasharray='" + lengths + "'/>";
  }
}
