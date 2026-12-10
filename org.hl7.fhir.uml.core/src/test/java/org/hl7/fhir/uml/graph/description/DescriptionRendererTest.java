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
package org.hl7.fhir.uml.graph.description;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

/** The description renderer through the public API: typing, numbering and DOM order. */
class DescriptionRendererTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static String svg(String... lines) {
    RenderResult r = R.render(RenderRequest.of("@startuml\n" + String.join("\n", lines) + "\n@enduml\n"));
    assertTrue(r.issues().isEmpty(), r.issues().toString());
    assertEquals(1, r.images().size());
    return r.images().get(0).svg();
  }

  @Test
  void componentDiagramIsTypedDescriptionAndNumbered() {
    String s = svg("component A", "component B", "A --> B : uses");
    assertTrue(s.contains("data-diagram-type=\"DESCRIPTION\""), s);
    assertTrue(s.contains("id=\"ent0001\""), s);
    assertTrue(s.contains("id=\"ent0002\""), s);
    assertTrue(s.contains("id=\"lnk"), s);
    assertTrue(s.contains(">uses<"), s);
  }

  @Test
  void containerIsDrawnBeforeItsMembers() {
    String s = svg("node N {", "  agent X", "}");
    assertTrue(s.indexOf("class=\"cluster\"") < s.indexOf("class=\"entity\""), s);
  }

  @Test
  void componentPortsShareTheBottomBorderAndKeepTheirLinkEnds() throws Exception {
    Document svg = parse(svg("component C {", "  port p", "  portin \"Input\" as pi", "  portout po", "}",
        "[Client]", "[Client] --> pi", "po --> [Client]"));
    Element cluster = group(svg, "C");
    Element outline = (Element) cluster.getElementsByTagName("rect").item(0);
    double bottom = number(outline, "y") + number(outline, "height");
    double previousX = Double.POSITIVE_INFINITY;
    for (String name : new String[] {"C.p", "C.pi", "C.po"}) {
      Element port = group(svg, name);
      Element square = (Element) port.getElementsByTagName("rect").item(0);
      assertEquals(12, number(square, "width"));
      assertEquals(12, number(square, "height"));
      assertEquals(bottom, number(square, "y") + 6, 0.002);
      assertTrue(number(square, "x") < previousX);
      previousX = number(square, "x");
    }
    assertEquals("Input", group(svg, "C.pi").getElementsByTagName("text").item(0).getTextContent());
    String client = group(svg, "Client").getAttribute("id");
    String input = group(svg, "C.pi").getAttribute("id");
    String output = group(svg, "C.po").getAttribute("id");
    var links = svg.getElementsByTagName("polygon");
    assertEquals(2, links.getLength());
    Element incoming = (Element) links.item(0).getParentNode();
    Element outgoing = (Element) links.item(1).getParentNode();
    assertEquals(client, incoming.getAttribute("data-entity-1"));
    assertEquals(input, incoming.getAttribute("data-entity-2"));
    assertEquals(output, outgoing.getAttribute("data-entity-1"));
    assertEquals(client, outgoing.getAttribute("data-entity-2"));
    Element square = (Element) group(svg, "C.pi").getElementsByTagName("rect").item(0);
    assertEquals(number(square, "y"), Double.parseDouble(((Element) links.item(0)).getAttribute("points")
        .split(" ")[0].split(",")[1]), 0.002);
  }

  @Test
  void deploymentNodePortSitsOnTheRightBorderBesideItsChild() throws Exception {
    Document svg = parse(svg("node N {", "  port p", "  component X", "}"));
    Element outline = (Element) group(svg, "N").getElementsByTagName("polygon").item(0);
    String[] points = outline.getAttribute("points").split("[,\\s]+");
    double right = Double.NEGATIVE_INFINITY;
    for (int i = 0; i < points.length; i += 2) {
      right = Math.max(right, Double.parseDouble(points[i]));
    }
    Element square = (Element) group(svg, "N.p").getElementsByTagName("rect").item(0);
    Element child = (Element) group(svg, "N.X").getElementsByTagName("rect").item(0);
    assertEquals(right, number(square, "x") + 6, 0.002);
    assertTrue(number(child, "x") + number(child, "width") < number(square, "x"));
  }

  private static Document parse(String svg) throws Exception {
    return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(svg)));
  }

  private static Element group(Document svg, String name) {
    var groups = svg.getElementsByTagName("g");
    for (int i = 0; i < groups.getLength(); i++) {
      Element element = (Element) groups.item(i);
      if (name.equals(element.getAttribute("data-qualified-name"))) {
        return element;
      }
    }
    throw new AssertionError("Missing group " + name);
  }

  private static double number(Element element, String attribute) {
    return Double.parseDouble(element.getAttribute(attribute));
  }

  @Test
  void aNoteIsInsideAContainerOnlyWhenWrittenInsideItsBlock() { // graph-layout.md 20.4, R-N1 (LAY-53)
    String outside = svg("package P {", "  component A", "}", "note left of A", "  text", "end note");
    assertTrue(outside.contains("data-qualified-name=\"GMN"), outside);
    assertTrue(!outside.contains("data-qualified-name=\"P.GMN"), outside);
    String inside = svg("package P {", "  component A", "  note left of A", "    text", "  end note", "}");
    assertTrue(inside.contains("data-qualified-name=\"P.GMN"), inside);
  }

  @Test
  void aRepairedRouteCanStayWithinTheWidthReservedForTheNodes() {
    // Reduced from the fan-out shape in the stored gfe_coordination case (decision 1379).
    String s = svg("left to right direction", "scale 256 width", "agent requestBundle",
        "Base <|-- Derived", "requestBundle --> pctpractitioner: uses role",
        "requestBundle --> uscorepractitionerrole: uses role",
        "requestBundle --> pctmedicationrequest: provides information",
        "requestBundle --> pctdevicerequest: provides information",
        "requestBundle --> nutritionOrder: provides information",
        "requestBundle --> visionprescription: provides information",
        "requestBundle --> documentreference: returns document");
    var rootWidth = Pattern.compile("^<svg[^>]* width=\"([\\d.]+)px\"").matcher(s);
    assertTrue(rootWidth.find(), s);
    double width = Double.parseDouble(rootWidth.group(1));
    assertTrue(width >= 256 && width < 258, "scaled width was " + width);
  }
}
