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
package org.hl7.fhir.uml.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.hl7.fhir.uml.layout.Box;
import org.hl7.fhir.uml.layout.Coord;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

/** SVG measurements shared by public-renderer tests of the flat fan. */
public final class FlatFanSvg {
  private final Document svg;

  public FlatFanSvg(String source) throws Exception {
    svg = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(source)));
  }

  public record Strand(String origin, String target, Coord start, Coord end, Coord tip, Coord notch) {}

  public List<Strand> strands() {
    List<Strand> result = new ArrayList<>();
    var groups = svg.getElementsByTagName("g");
    for (int i = 0; i < groups.getLength(); i++) {
      Element group = (Element) groups.item(i);
      if (!"link".equals(group.getAttribute("class"))) {
        continue;
      }
      String[] path = element(group, "path", 0).getAttribute("d").substring(1).split("[A-Z,\\s]+");
      String[] polygon = element(group, "polygon", 0).getAttribute("points").split("[,\\s]+");
      result.add(new Strand(group.getAttribute("data-entity-1"), group.getAttribute("data-entity-2"),
          coordinates(path, 0), coordinates(path, path.length - 2), coordinates(polygon, 0), coordinates(polygon, 4)));
    }
    return result;
  }

  public Element entity(String name) {
    var groups = svg.getElementsByTagName("g");
    for (int i = 0; i < groups.getLength(); i++) {
      Element group = (Element) groups.item(i);
      if (name.equals(group.getAttribute("data-qualified-name"))) {
        return group;
      }
    }
    throw new AssertionError("Missing entity " + name);
  }

  public Box rect(String name) {
    return rect(element(entity(name), "rect", 0));
  }

  public Box rect(int index) {
    return rect(element(svg.getDocumentElement(), "rect", index));
  }

  private static Box rect(Element shape) {
    return new Box(number(shape, "x"), number(shape, "y"), number(shape, "width"), number(shape, "height"));
  }

  public static Element element(Element root, String tag, int index) {
    return (Element) root.getElementsByTagName(tag).item(index);
  }

  public static double number(Element element, String attribute) {
    return Double.parseDouble(element.getAttribute(attribute));
  }

  private static Coord coordinates(String[] xy, int index) {
    return new Coord(Double.parseDouble(xy[index]), Double.parseDouble(xy[index + 1]));
  }

  /** The first link heads right. The second is written with a left hint and starts at its head. */
  public void assertOppositeHeads(Box left, Box right, String leftId, String rightId) {
    List<Strand> paths = strands().stream().filter(path ->
        path.origin().equals(leftId) && path.target().equals(rightId)
            || path.origin().equals(rightId) && path.target().equals(leftId)).toList();
    assertEquals(2, paths.size());
    Strand lower = paths.get(0);
    Strand upper = paths.get(1);
    for (Strand path : paths) {
      assertEquals(leftId, path.origin());
      assertEquals(rightId, path.target());
      assertTrue(path.start().x() < path.end().x(), path.toString());
    }
    assertEquals(left.right(), lower.start().x(), 0.51);
    assertTrue(lower.start().y() > left.centerY() + 1, lower.toString());
    assertEquals(right.x(), lower.tip().x(), 0.51);
    assertTrue(lower.tip().y() > right.centerY() + 1, lower.toString());
    assertEquals(left.right(), upper.tip().x(), 0.51);
    assertTrue(upper.tip().y() < left.centerY() - 1, upper.toString());
    assertEquals(right.x(), upper.end().x(), 0.51);
    assertTrue(upper.end().y() < right.centerY() - 1, upper.toString());
    assertEquals(5, distance(lower.tip(), lower.end()), 0.002);
    assertEquals(5, distance(upper.tip(), upper.start()), 0.002);
  }

  public static double distance(Coord a, Coord b) {
    return Math.hypot(a.x() - b.x(), a.y() - b.y());
  }
}
