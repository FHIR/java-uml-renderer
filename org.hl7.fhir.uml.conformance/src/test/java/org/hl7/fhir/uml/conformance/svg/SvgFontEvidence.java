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
package org.hl7.fhir.uml.conformance.svg;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.xml.parsers.ParserConfigurationException;
import org.hl7.fhir.uml.conformance.compare.CaseResult;
import org.hl7.fhir.uml.conformance.compare.Scorecard;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.hl7.fhir.uml.text.FontEvidence;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/** Numeric evidence from the two SVGs that were already rendered for a suite. */
public final class SvgFontEvidence {
  private SvgFontEvidence() {}

  public record Pair(String name, Path measured, Path expected) {}

  public static void snapshots(Path oursRoot, List<Pair> differences) {
    if (!differences.isEmpty()) {
      String suite = oursRoot.getFileName().toString();
      FontEvidence.suite(report -> report(report, "snapshot suite=" + suite, differences, new JdkTextMeasurer()));
    }
  }

  public static void compare(String suite, Path official, Path ours, SuiteRunner.Run run, boolean builtIn) {
    FontEvidence.comparison(report -> {
      List<Pair> images = new ArrayList<>();
      for (CaseResult result : run.results()) {
        for (CaseResult.Image image : result.images) {
          if (image.t2 == null || image.t2.pass) {
            continue;
          }
          Path casePath = official.resolve(result.id);
          boolean feature = Files.isDirectory(casePath.resolve("official"));
          Path expected = (feature ? casePath.resolve("official") : casePath).resolve(image.name);
          Path rendered = ours.resolve(result.id);
          Path measured = (feature ? rendered.resolve("ours") : rendered).resolve(image.name);
          images.add(new Pair(result.id + "/" + image.name, measured, expected));
        }
      }
      String hostId = Scorecard.hostId(run.scorecard().oracle);
      String summary = "comparison suite=" + suite + " tier=T2"
          + (hostId == null || hostId.isEmpty() ? "" : " scorecardHostId=" + hostId);
      report(report, summary, images, builtIn ? BuiltInTextMeasurer.instance() : new JdkTextMeasurer());
    });
  }

  private static void report(FontEvidence.Report report, String summary, List<Pair> images, TextMeasurer measurer) {
    // Read one pair at a time. In a fully mismatching publisher run there can be thousands of pairs.
    report.details(summary + " differingImages=" + images.size(),
        () -> images.stream().map(pair -> describe(pair, measurer)).iterator());
  }

  static String describe(Pair pair, TextMeasurer measurer) {
    String id = "image=" + FontEvidence.quoted(pair.name());
    boolean measuredExists = Files.isRegularFile(pair.measured());
    boolean expectedExists = Files.isRegularFile(pair.expected());
    if (!measuredExists || !expectedExists) {
      return id + " measured=" + (measuredExists ? "present" : "missing")
          + " expected=" + (expectedExists ? "present" : "missing");
    }
    try (var now = Files.newInputStream(pair.measured()); var then = Files.newInputStream(pair.expected())) {
      Element actual = SvgExtractor.parse(now).getDocumentElement();
      Element expected = SvgExtractor.parse(then).getDocumentElement();
      return id + " canvas measured " + attributes(actual, List.of("width", "height", "viewBox"))
          + " expected " + attributes(expected, List.of("width", "height", "viewBox"))
          + " firstElement=" + firstElement(actual, expected) + " " + firstText(actual, expected, measurer);
    } catch (IOException | SAXException | ParserConfigurationException | RuntimeException e) {
      return id + " unreadable=" + e.getClass().getSimpleName();
    }
  }

  private static String firstElement(Element actual, Element expected) {
    if (!actual.getTagName().equals(expected.getTagName()) || !differences(actual, expected).isEmpty()) {
      return element(actual, expected, 0);
    }
    NodeList a = actual.getElementsByTagName("*");
    NodeList b = expected.getElementsByTagName("*");
    int shared = Math.min(a.getLength(), b.getLength());
    for (int i = 0; i < shared; i++) {
      Element x = (Element) a.item(i);
      Element y = (Element) b.item(i);
      if (!x.getTagName().equals(y.getTagName()) || !differences(x, y).isEmpty()
          || (x.getElementsByTagName("*").getLength() == 0 && y.getElementsByTagName("*").getLength() == 0
              && !x.getTextContent().equals(y.getTextContent()))) {
        return element(x, y, i + 1);
      }
    }
    return a.getLength() == b.getLength() ? "none (serialization or hierarchy)"
        : "count measured=" + (a.getLength() + 1) + " expected=" + (b.getLength() + 1);
  }

  private static String element(Element actual, Element expected, int index) {
    Set<String> changed = differences(actual, expected);
    List<String> names = changed.stream().limit(4).toList();
    return index + " measured <" + actual.getTagName() + "> " + attributes(actual, names)
        + " expected <" + expected.getTagName() + "> " + attributes(expected, names);
  }

  private static Set<String> differences(Element actual, Element expected) {
    Set<String> names = new TreeSet<>();
    for (Element e : List.of(actual, expected)) {
      for (int i = 0; i < e.getAttributes().getLength(); i++) {
        names.add(e.getAttributes().item(i).getNodeName());
      }
    }
    names.removeIf(name -> actual.hasAttribute(name) == expected.hasAttribute(name)
        && actual.getAttribute(name).equals(expected.getAttribute(name)));
    return names;
  }

  private static String firstText(Element actual, Element expected, TextMeasurer measurer) {
    NodeList a = actual.getElementsByTagName("text");
    NodeList b = expected.getElementsByTagName("text");
    List<String> geometry = List.of("x", "y", "textLength", "font-size");
    int count = Math.max(a.getLength(), b.getLength());
    for (int i = 0; i < count; i++) {
      Element x = (Element) a.item(i);
      Element y = (Element) b.item(i);
      if (x == null) {
        return "firstText=" + i + " measured=missing expected " + textAttributes(y, geometry);
      }
      if (y == null || !x.getTextContent().equals(y.getTextContent()) || !differences(x, y).isEmpty()) {
        return "firstText=" + i + " " + textComparison(x, y, geometry, measurer);
      }
    }
    return count == 0 ? "firstText=none"
        : "firstText=unchanged " + textComparison((Element) a.item(0), (Element) b.item(0), geometry, measurer);
  }

  private static String textComparison(Element actual, Element expected, List<String> geometry, TextMeasurer measurer) {
    FontSpec font = font(actual);
    String width = actual.hasAttribute("textLength") ? actual.getAttribute("textLength")
        : Double.toString(measurer.width(actual.getTextContent(), font)) + " (remeasured)";
    return FontEvidence.measurement(actual.getTextContent(), font, measurer, width) + " " + attributes(actual, geometry)
        + " expected " + (expected == null ? "missing" : textAttributes(expected, geometry));
  }

  private static String textAttributes(Element text, List<String> geometry) {
    return "text=" + FontEvidence.quoted(text.getTextContent()) + " " + FontEvidence.font(font(text))
        + " width=" + value(text, "textLength") + " height=unrecorded ascent=unrecorded " + attributes(text, geometry);
  }

  private static FontSpec font(Element text) {
    String family = text.getAttribute("font-family");
    String size = text.getAttribute("font-size").replaceFirst("px$", "");
    return new FontSpec(family.isEmpty() ? "sans-serif" : family, size.isEmpty() ? 13 : Double.parseDouble(size),
        Set.of("bold", "700").contains(text.getAttribute("font-weight")),
        text.getAttribute("font-style").equals("italic"));
  }

  private static String attributes(Element e, List<String> names) {
    return String.join(" ", names.stream().map(name -> name + "=" + value(e, name)).toList());
  }

  private static String value(Element e, String name) {
    return e.hasAttribute(name) ? FontEvidence.quoted(e.getAttribute(name)) : "unrecorded";
  }
}
