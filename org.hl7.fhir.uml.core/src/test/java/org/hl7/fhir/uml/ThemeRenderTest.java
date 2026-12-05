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

import org.junit.jupiter.api.Test;

/** {@code !theme} through the public entry point (PRE-09, PRE-10, THM-01..07). */
class ThemeRenderTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static RenderResult render(String source) {
    return R.render(RenderRequest.of(source).sourceName("t.puml"));
  }

  private static String svg(String body) {
    RenderResult r = render("@startuml\n" + body + "\n@enduml\n");
    assertFalse(r.hasErrors(), r.issues().toString());
    return r.images().get(0).svg();
  }

  private static String mindmap(String body) {
    RenderResult r = render("@startmindmap\n" + body + "\n@endmindmap\n");
    assertFalse(r.hasErrors(), r.issues().toString());
    return r.images().get(0).svg();
  }

  @Test
  void anUnknownThemeIsAnErrorAtItsLineAndTheDiagramHasNoImage() {
    RenderResult r = render("@startuml a\n!theme nosuchtheme\nA -> B\n@enduml\n@startuml b\nA -> B\n@enduml\n");
    assertEquals(1, r.images().size(), "only the other diagram renders");
    assertEquals("b.svg", r.images().get(0).name());
    assertEquals(1, r.issues().size(), r.issues().toString());
    Issue i = r.issues().get(0);
    assertTrue(i.isError());
    assertEquals(2, i.line());
    assertEquals("Theme 'nosuchtheme' is unavailable", i.message());
  }

  @Test
  void aThemeFromADirectoryIsNeverLoaded() {
    RenderResult r = render("@startuml\n!theme mine from ./themes\nA -> B\n@enduml\n");
    assertTrue(r.images().isEmpty());
    assertEquals("Theme 'mine' cannot be loaded from ./themes", r.issues().get(0).message());
    assertEquals(2, r.issues().get(0).line());
    // also for a theme that is built in: the directory form is not read
    assertTrue(render("@startmindmap\n!theme plain from ./x\n* a\n@endmindmap\n").images().isEmpty());
  }

  @Test
  void aThemeErrorAppliesToEveryDiagramFamily() {
    assertTrue(render("@startmindmap\n!theme nope\n* a\n@endmindmap\n").hasErrors());
    assertTrue(render("@startuml\n!theme nope\nstart\n:a;\nstop\n@enduml\n").hasErrors());
    assertTrue(render("@startuml\n!theme nope\nclass A\n@enduml\n").hasErrors());
  }

  @Test
  void plainDrawsWhiteShapesWithBlackOutlinesAndVerdana() {
    String s = svg("!theme plain\ntitle T\nparticipant A\nactor B\ndatabase D\nA -> B : x\nnote over A : n");
    assertFalse(s.contains("#E2E2F0") || s.contains("#181818") || s.contains("#FEFFDD"), s);
    assertTrue(s.contains("font-family=\"Verdana\""), s);
    assertTrue(s.contains("font-size=\"22\""), "the title is 22 px: " + s);
  }

  @Test
  void aSkinparamAfterTheThemeWinsAndOneBeforeLoses() {
    String after = svg("!theme plain\nskinparam participantBackgroundColor pink\nparticipant A\nA -> B");
    assertTrue(after.contains("fill=\"#FFC0CB\""), after);
    String before = svg("skinparam participantBackgroundColor pink\n!theme plain\nparticipant A\nA -> B");
    assertFalse(before.contains("#FFC0CB"), before);
  }

  @Test
  void aStyleBlockAfterTheThemeWins() {
    String s = mindmap("!theme plain\n<style>\nnode { BackgroundColor pink }\n</style>\n* R");
    assertTrue(s.contains("fill=\"#FFC0CB\""), s);
    assertTrue(s.contains("stroke:#000;stroke-width:1;"), "the theme's outline is kept: " + s);
  }

  @Test
  void toyPaintsTheCanvasAndConnectors() {
    String s = svg("!theme toy\nA -> B : x");
    assertTrue(s.contains("background:#DDD;"), s);
    assertTrue(s.contains("<rect x=\"0\" y=\"0\"") && s.contains("fill=\"#DDD\""), s);
    assertTrue(s.contains("stroke:#454645"), s);
  }

  @Test
  void vibrantKeepsTheCanvasAndColoursConnectors() {
    String s = svg("!theme vibrant\nparticipant A\nA -> B : x");
    assertFalse(s.contains("background:#DDD"), s);
    assertTrue(s.contains("fill=\"#FF6347\""), s);
  }

  @Test
  void mindmapPlainHasWhiteNodesBlackLinesVerdanaAndFiveMargins() {
    String s = mindmap("!theme plain\n* Root\n** A");
    assertTrue(s.contains("fill=\"#FFF\" style=\"stroke:#000;stroke-width:1;\" rx=\"12.5\""), s);
    assertTrue(s.contains("font-family=\"Verdana\""), s);
    assertTrue(s.contains("<rect x=\"5\" "), "nodes start at the 5 px margin: " + s);
  }

  @Test
  void mindmapSpacelabScalesTheDiagramAndHasNoBackground() {
    String s = mindmap("!theme spacelab\n* Root\n** A");
    assertTrue(s.contains("font-size=\"12.5\""), s);
    assertTrue(s.contains("fill=\"#999\" style=\"stroke:#EEE;stroke-width:1.042;\" rx=\"4.167\""), s);
    assertTrue(s.contains("stroke:#446E9B;stroke-width:3.125;"), s);
    assertFalse(s.contains("background:"), "the canvas is transparent: " + s);
  }

  @Test
  void mindmapSpacelabLinksAreOrange() {
    String s = mindmap("!theme spacelab\n* [[https://example.org Go]]");
    assertTrue(s.contains("fill=\"#FD7E14\""), s);
  }

  @Test
  void aDocumentScaleWinsOverTheThemeScale() {
    String themed = mindmap("!theme spacelab\n* R");
    String own = mindmap("!theme spacelab\nscale 2\n* R");
    assertFalse(themed.equals(own));
    assertTrue(own.contains("font-size=\"24\""), "scale 2 of the 12 px font: " + own);
  }

  @Test
  void activityToyAndPlainFollowTheTheme() {
    String plain = svg("!theme plain\nstart\n:A;\nstop");
    assertFalse(plain.contains("#F1F1F1") || plain.contains("#181818"), plain);
    String toy = svg("!theme toy\nstart\n:A;\nstop");
    assertTrue(toy.contains("background:#DDD;"), toy);
    assertTrue(toy.contains("rx=\"3.5\""), toy);
  }
}
