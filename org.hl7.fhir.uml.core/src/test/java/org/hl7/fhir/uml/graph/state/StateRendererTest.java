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
package org.hl7.fhir.uml.graph.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Pattern;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.graph.FlatFanSvg;
import org.hl7.fhir.uml.text.FontGeometryEvidence;
import org.junit.jupiter.api.Test;

/** The state renderer through the public API: numbering, markers and the rules of decision 0910. */
class StateRendererTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static String svg(String... lines) {
    RenderResult r = R.render(RenderRequest.of("@startuml\n" + String.join("\n", lines) + "\n@enduml\n"));
    assertTrue(r.issues().isEmpty(), r.issues().toString());
    assertEquals(1, r.images().size());
    return r.images().get(0).svg();
  }

  private static String link(int from, int to, int id) {
    return String.format("data-entity-1=\"ent%04d\" data-entity-2=\"ent%04d\" data-link-type=\"dependency\" id=\"lnk%d\"", from, to, id);
  }

  @Test
  void statesAndLinksAreNumberedInCreationOrder() {
    String s = svg("state A", "state B", "A --> B");
    assertTrue(s.contains("data-qualified-name=\"A\" id=\"ent0001\""), s);
    assertTrue(s.contains("data-qualified-name=\"B\" id=\"ent0002\""), s);
    assertTrue(s.contains(link(1, 2, 3)), s);
    assertTrue(s.contains("data-diagram-type=\"STATE\""), s);
  }

  @Test
  void flatTransitionsStartAtTheirMarkedOrigins() throws Exception {
    var fan = new FlatFanSvg(svg("state A", "state B", "A -r-> B", "B -l-> A"));
    fan.assertOppositeHeads(fan.rect("A"), fan.rect("B"), "ent0001", "ent0002");
  }

  @Test
  void attachedNotesAreNumberedAfterTransitions() {
    String s = svg("state s <<start>>", "note top of s : start note", "state A",
        "s --> A", "note on link : transition note", "A --> B");
    assertTrue(s.contains(link(1, 2, 3)), s);
    assertTrue(s.contains(link(2, 4, 5)), s);
    assertTrue(s.contains("data-qualified-name=\"GMN6\" id=\"ent0007\""), s);
  }

  @Test
  void transitionLabelBackgroundsFollowThePositionedTextRuns() {
    String s = svg("scale 2", "state A", "state B", "A --> B : <back:#EEEEAE> Revoked </back>",
        "B --> A : <back:#FF7E70> Error </back>", "note on link : reason");
    assertTextBackground(s, "#EEEEAE", "Revoked");
    assertTextBackground(s, "#FF7E70", "Error");
  }

  @Test
  void namedAndThemeBackgroundTagsStayLiteralBesideHexBackgrounds() {
    String s = svg("state A", "state B",
        "A --> B : <back:yellow> Named </back> <back:#EEEEAE> Revoked </back> <back:#TECHNOLOGY> Theme </back>");
    assertTextBackground(s, "#EEEEAE", "Revoked");
    assertTrue(s.contains("&lt;back:yellow&gt; Named &lt;/back&gt;"), s);
    assertTrue(s.contains("&lt;back:#TECHNOLOGY&gt; Theme &lt;/back&gt;"), s);
    assertEquals(1, s.split("filter=\"url\\(#", -1).length - 1, s);
  }

  @Test
  void closingBoldPreservesLiteralBackgroundPairingInsideHexSpan() {
    String s = svg("state A", "state B",
        "A --> B : <back:#EEEEAE><b><back:yellow>one</b> two</back> three</back> tail",
        "B --> A : ~<back:#FF7E70>escaped~</back>");
    assertTextBackground(s, "#EEEEAE", "&lt;back:yellow&gt;one");
    assertTextBackground(s, "#EEEEAE", "two&lt;/back&gt; three");
    assertTrue(Pattern.compile("<text (?![^>]*filter=)[^>]*>tail</text>").matcher(s).find(), s);
    assertTrue(s.contains("&lt;back:#FF7E70&gt;escaped&lt;/back&gt;"), s);
    assertFalse(s.contains("flood-color=\"#FF7E70\""), s);
  }

  private static void assertTextBackground(String svg, String colour, String label) {
    var filter = Pattern.compile("<filter id=\"([^\"]+)\" x=\"0\" y=\"0\" width=\"1\" height=\"1\">"
        + "<feFlood flood-color=\"" + colour + "\" result=\"background\"/>"
        + "<feComposite in=\"SourceGraphic\" in2=\"background\" operator=\"over\"/></filter>").matcher(svg);
    assertTrue(filter.find(), svg);
    assertTrue(Pattern.compile("<text [^>]* filter=\"url\\(#" + Pattern.quote(filter.group(1)) + "\\)\">"
        + label + "</text>").matcher(svg).find(), svg);
  }

  @Test
  void oneStartDiscServesEveryStarUse() {
    String s = svg("[*] --> A", "[*] --> B");
    assertEquals(1, s.split("class=\"start_entity\"", -1).length - 1, s);
  }

  @Test
  void aStateWithABodyIsACompositeGroup() {
    String s = svg("state P {", "state X", "}", "[*] --> P");
    assertTrue(s.contains("data-qualified-name=\"P.X\""), s);
  }

  @Test
  void hiddenEmptyDescriptionSizesAndLeftAlignsTheNameBlock() {
    String s = svg("hide empty description", "state \"Two\\nlines here\" as A");
    assertTrue(FontGeometryEvidence.contains(s, "width=\"76.165\" height=\"42.977\""), s);
    assertEquals(2, s.split("<text x=\"11\"", -1).length - 1, s);
  }

  @Test
  void leftToRightForkStartsItsSlotAndCentresOnTheFan() {
    String s = svg("left to right direction", "skinparam ranksep 30", "state fork <<fork>>",
        "state B", "state C", "fork --> B", "fork --> C");
    assertTrue(s.contains("<rect x=\"6\" y=\"31\" width=\"8\" height=\"80\""), s);
    assertTrue(s.contains("<rect x=\"52\" y=\"12\" width=\"50\" height=\"50\""), s);
  }

  @Test
  void compositeSelfLoopLabelStartsTwentyUnitsAfterTheRoundedSlot() {
    String s = svg("state Box {", "state \"A wider inner state\" as w", "[*] --> w", "w --> w : again", "}");
    assertTrue(FontGeometryEvidence.contains(s, "<text x=\"180\""), s);
    assertTrue(s.contains("width=\"248px\""), s);
  }

  @Test
  void externalStartSharesACompositeRowWithoutOverridingSiblingOrder() {
    String s = svg("state Outer {", "state act", "state hold", "state fin {",
        "state f1", "state f2", "state f3", "}", "state err", "state mid", "state unk", "}",
        "[*] -d-> mid", "[*] -d-> unk", "mid --> act", "mid -r-> err",
        "act -r-> hold", "act --> fin", "fin --> [*]");
    assertTrue(textX(s, "unk") < textX(s, "mid"), s);
    assertTrue(textX(s, "mid") < textX(s, "err"), s);
    assertTrue(textX(s, "f1") < textX(s, "f2"), s);
  }

  @Test
  void depthFirstStateOrderKeepsTheCompositeBranchBesideTheLongEdge() {
    String s = svg("[*] -> Pa", "Pa --> Pb", "Pa --> [*]", "Pb --> Box", "Pb --> [*]",
        "state Box {", "[*] --> in1", "in1 --> in2", "}", "Box --> [*]");
    assertTrue(textX(s, "Box") < textX(s, "Pb"), s);
    assertTrue(textX(s, "Pb") < textX(s, "Pa"), s);
  }

  @Test
  void hiddenAndVisibleNoteDetoursSetTheSameLeftMargin() {
    String visible = svg("left to right direction", "skinparam ranksep 30", "state s1", "state s2",
        "s1 -> s2", "s1 --> A", "s2 --> B", "note top of s2 : a note above the second\\nwith two lines");
    String hidden = svg("left to right direction", "skinparam ranksep 30", "state s1", "state s2",
        "s1 -[hidden]> s2", "s1 --> A", "s2 --> B", "note top of s2 : a note above the second\\nwith two lines");
    String unshifted = svg("left to right direction", "skinparam ranksep 30", "state s1", "state s2",
        "s1 -[hidden]> s2", "s1 --> A", "s2 --> B", "note top of s1 : a note above the second\\nwith two lines");
    assertEquals(textX(visible, "s1"), textX(hidden, "s1"), 0.001);
    assertTrue(textX(hidden, "s1") > textX(unshifted, "s1") + 1, hidden);
  }

  private static double textX(String svg, String text) {
    var m = Pattern.compile("<text x=\"([0-9.]+)\"[^>]*>" + text + "</text>").matcher(svg);
    assertTrue(m.find(), svg);
    return Double.parseDouble(m.group(1));
  }

  @Test
  void forkAndJoinAreDrawnWithoutAGroup() {
    String s = svg("state f <<fork>>", "state A", "f --> A");
    assertFalse(s.contains("data-qualified-name=\"f\""), s);
    assertTrue(s.contains("fill=\"#555\""), s);
  }
}
