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
package org.hl7.fhir.uml.furniture;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.layout.Regex;

/**
 * {@code skinparam topurl}: a prefix put in front of every relative link target. Applied to the
 * finished display list, so the writer's link allow-list judges the final target. Absolute
 * references (with a scheme), fragments, query-only and root-relative references are left alone.
 */
public final class TopUrl {

  private static final Pattern SCHEME = Regex.compile("^[A-Za-z][A-Za-z0-9+.-]*:.*");

  private TopUrl() {}

  /** The elements with the prefix applied; the same list when {@code prefix} is empty. */
  public static List<Element> apply(List<Element> elements, String prefix) {
    if (prefix == null || prefix.isEmpty()) {
      return elements;
    }
    List<Element> out = new ArrayList<>(elements.size());
    for (Element e : elements) {
      if (e instanceof Anchor a) {
        String href = target(a.href(), prefix);
        // a tooltip that is just the written target follows it (the oracle shows the final address, MM-08/e)
        String tip = a.tooltip() != null && a.tooltip().equals(a.href()) ? href : a.tooltip();
        out.add(new Anchor(href, tip, a.target(), apply(a.children(), prefix)));
      } else if (e instanceof Group g) {
        out.add(new Group(g.markers(), g.tooltip(), apply(g.children(), prefix)));
      } else {
        out.add(e);
      }
    }
    return out;
  }

  /** One target: prefixed when relative. */
  public static String target(String href, String prefix) {
    if (href == null || href.isEmpty() || Regex.on(SCHEME, href).matches()
        || href.startsWith("#") || href.startsWith("/") || href.startsWith("?")) {
      return href;
    }
    return prefix + href;
  }
}
