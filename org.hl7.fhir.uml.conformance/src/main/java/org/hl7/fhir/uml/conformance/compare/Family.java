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

import org.hl7.fhir.uml.conformance.svg.SvgModel;

/** Layout family of a diagram, which decides the T2 bar (plan section 5). */
public enum Family {
  /** Positions follow rules: sequence, new activity, mindmap, WBS, JSON/YAML, salt. */
  RULE,
  /** Positions come from a graph layout: class, object, component, deployment, use case, state, old activity. */
  GRAPH;

  /** Decides from the oracle's diagram type and, for activity, whether it has graph entities. */
  public static Family of(SvgModel official) {
    String t = official.diagramType.toUpperCase(java.util.Locale.ROOT);
    switch (t) {
      case "CLASS", "DESCRIPTION", "STATE", "OBJECT", "USECASE", "COMPONENT", "DEPLOYMENT" -> {
        return GRAPH;
      }
      case "ACTIVITY" -> {
        boolean entities =
            official.objects.stream().anyMatch(o -> o.kind().equals("entity") || o.kind().equals("link"));
        return entities ? GRAPH : RULE;
      }
      default -> {
        return RULE;
      }
    }
  }
}
