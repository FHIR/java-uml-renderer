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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.io.StringReader;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.graph.FlatFanSvg;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

/** The description renderer through the public API: typing, numbering and DOM order. */
class DescriptionRendererTest {

  @Test
  void flatDescriptionLinksStartAtTheirMarkedOrigins() throws Exception {
    var fan = new FlatFanSvg(svg("rectangle A", "rectangle B", "A -r-> B", "B -l-> A"));
    fan.assertOppositeHeads(fan.rect("A"), fan.rect("B"), "ent0001", "ent0002");
  }

  @Test
  void mixedCircleAndRectangleKeepTheirSingleLinkEndpointsInEitherOrder() throws Exception {
    for (String left : new String[] {"circle A", "rectangle A"}) {
      boolean circleFirst = left.startsWith("circle");
      String right = circleFirst ? "rectangle B" : "circle B";
      var single = new FlatFanSvg(svg(left, right, "A -r-> B"));
      var parallel = new FlatFanSvg(svg(left, right, "A -r-> B", "A -r-> B", "A -r-> B"));
      var baseline = single.strands().get(0);
      var referenceBox = single.rect(circleFirst ? "B" : "A");
      var box = parallel.rect(circleFirst ? "B" : "A");
      assertEquals(3, parallel.strands().size());
      for (var link : parallel.strands()) {
        assertEquals(referenceBox.centerY(), circleFirst ? baseline.tip().y() : baseline.start().y(), 0.51);
        assertEquals(box.centerY(), circleFirst ? link.tip().y() : link.start().y(), 0.51);
        assertEquals(circleFirst ? box.x() : box.right(), circleFirst ? link.tip().x() : link.start().x(), 0.51);
        Element circle = FlatFanSvg.element(parallel.entity(circleFirst ? "A" : "B"), "ellipse", 0);
        Element referenceCircle = FlatFanSvg.element(single.entity(circleFirst ? "A" : "B"), "ellipse", 0);
        var endpoint = circleFirst ? link.start() : link.tip();
        var reference = circleFirst ? baseline.start() : baseline.tip();
        assertEquals(reference.x() - FlatFanSvg.number(referenceCircle, "cx"),
            endpoint.x() - FlatFanSvg.number(circle, "cx"), 0.001);
        assertEquals(reference.y() - FlatFanSvg.number(referenceCircle, "cy"),
            endpoint.y() - FlatFanSvg.number(circle, "cy"), 0.001);
      }
    }
  }

  @Test
  void leftToRightDescriptionCirclesAndActorsKeepOrdinaryRoutes() throws Exception {
    for (String kind : new String[] {"circle", "actor"}) {
      var drawing = new FlatFanSvg(svg("left to right direction", "rectangle Anchor",
          kind + " A", kind + " B", "A -r-> B", "A -r-> B", "A -r-> B"));
      var links = drawing.strands();
      assertEquals(3, links.size(), kind);
      assertTrue(Math.abs(links.get(0).start().y() - links.get(0).tip().y()) > 1, kind);
      assertEquals(links.get(0), links.get(1), kind);
      assertEquals(links.get(1), links.get(2), kind);
    }
  }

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
    assertEquals(number(square, "y") + 12, Double.parseDouble(((Element) links.item(0)).getAttribute("points")
        .split(" ")[0].split(",")[1]), 0.002);
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void linkedSiblingPortsKeepSeparateSquaresOnTheSameBorder(boolean ltr) throws Exception {
    Document svg = parse(svg(ltr ? "left to right direction" : "", "component C {", "  port p", "  port q", "}",
        "p --> q"));
    Rectangle2D edge = rect(svg, "C");
    Rectangle2D p = rect(svg, "C.p");
    Rectangle2D q = rect(svg, "C.q");
    assertFalse(p.intersects(q));
    assertEquals(ltr ? edge.getMinX() : edge.getMaxY(), ltr ? p.getCenterX() : p.getCenterY(), 0.002);
    assertEquals(ltr ? edge.getMinX() : edge.getMaxY(), ltr ? q.getCenterX() : q.getCenterY(), 0.002);
    assertTrue(ltr ? p.getMaxY() < q.getMinY() : q.getMaxX() < p.getMinX());
    assertRouteClearOf(svg, edge);
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void childKeepsNormalPaddingAndStaysClearOfThePorts(boolean ltr) throws Exception {
    Document svg = parse(svg(ltr ? "left to right direction" : "", "component C {", "  port p", "  port q",
        "  component X", "}"));
    Rectangle2D parent = rect(svg, "C");
    Rectangle2D child = rect(svg, "C.X");
    assertTrue(child.getMinX() > parent.getMinX() && child.getMaxX() < parent.getMaxX());
    assertTrue(child.getMinY() > parent.getMinY() && child.getMaxY() < parent.getMaxY());
    for (String port : new String[] {"C.p", "C.q"}) {
      Rectangle2D square = rect(svg, port);
      assertTrue(ltr ? child.getMinX() > square.getMaxX() : child.getMaxY() < square.getMinY());
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"[Y] --> p", "D -> p", "left to right direction\n[Y] --> p"})
  void externalLinkReachesPortWithoutCrossingItsContainer(String link) throws Exception {
    boolean ltr = link.startsWith("left");
    Document svg = parse(svg(ltr ? "left to right direction" : "", "component C {", "  port p", "  component X",
        "}", link.substring(link.indexOf('\n') + 1)));
    Rectangle2D p = rect(svg, "C.p");
    double[] tip = point(((Element) svg.getElementsByTagName("polygon").item(0)).getAttribute("points").split(" ")[0]);
    assertEquals(ltr ? p.getMinX() : p.getMaxY(), tip[ltr ? 0 : 1], 0.002);
    assertRouteClearOf(svg, rect(svg, "C"));
  }

  @Test
  void longBottomPortLabelLeavesRoomToApproachItsNeighbour() throws Exception {
    Document svg = parse(svg("component C {", "  portin \"In Port\" as pi", "  portout \"Out Port long\" as po",
        "  port \"Mid\" as pm", "}", "[Other] --> pi"));
    Element label = (Element) group(svg, "C.po").getElementsByTagName("text").item(0);
    assertTrue(number(label, "x") + number(label, "textLength") < rect(svg, "C.pi").getMinX());
    assertRouteClearOf(svg, rect(svg, "C"));
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void portLinkToChildStaysInsideAndEntersTheNearSide(boolean ltr) throws Exception {
    Document svg = parse(svg(ltr ? "left to right direction" : "", "component C {", "  port p", "  component X",
        "}", "p --> X"));
    Rectangle2D child = rect(svg, "C.X");
    Rectangle2D p = rect(svg, "C.p");
    Path2D.Double route = route(svg);
    assertTrue(rect(svg, "C").contains(route.getBounds2D()));
    PathIterator path = route.getPathIterator(null);
    double[] start = new double[6];
    path.currentSegment(start);
    assertEquals(ltr ? p.getMaxX() : p.getMinY(), start[ltr ? 0 : 1], 0.002);
    double[] tip = point(((Element) svg.getElementsByTagName("polygon").item(0)).getAttribute("points").split(" ")[0]);
    assertEquals(ltr ? child.getMinX() : child.getMaxY(), tip[ltr ? 0 : 1], 0.002);
    assertRouteClearOf(svg, child);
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

  private static Rectangle2D rect(Document svg, String name) {
    Element rectangle = (Element) group(svg, name).getElementsByTagName("rect").item(0);
    return new Rectangle2D.Double(number(rectangle, "x"), number(rectangle, "y"), number(rectangle, "width"),
        number(rectangle, "height"));
  }

  private static double[] point(String coordinates) {
    String[] pair = coordinates.split(",");
    return new double[] {Double.parseDouble(pair[0]), Double.parseDouble(pair[1])};
  }

  private static Path2D.Double route(Document svg) {
    Element edge = (Element) svg.getElementsByTagName("path").item(0);
    String[] coords = edge.getAttribute("d").substring(1).split("[MC,\\s]+");
    assertEquals(0, (coords.length - 2) % 6, edge.getAttribute("d"));
    Path2D.Double path = new Path2D.Double();
    path.moveTo(Double.parseDouble(coords[0]), Double.parseDouble(coords[1]));
    for (int i = 2; i < coords.length; i += 6) {
      path.curveTo(Double.parseDouble(coords[i]), Double.parseDouble(coords[i + 1]), Double.parseDouble(coords[i + 2]),
          Double.parseDouble(coords[i + 3]), Double.parseDouble(coords[i + 4]), Double.parseDouble(coords[i + 5]));
    }
    return path;
  }

  private static void assertRouteClearOf(Document svg, Rectangle2D box) {
    Rectangle2D inside = new Rectangle2D.Double(box.getX() + 0.002, box.getY() + 0.002,
        box.getWidth() - 0.004, box.getHeight() - 0.004);
    double[] last = new double[2];
    double[] next = new double[2];
    for (var path = route(svg).getPathIterator(null, 0.01); !path.isDone(); path.next()) {
      if (path.currentSegment(next) == PathIterator.SEG_LINETO) {
        assertFalse(inside.intersectsLine(last[0], last[1], next[0], next[1]));
      }
      last[0] = next[0];
      last[1] = next[1];
    }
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
