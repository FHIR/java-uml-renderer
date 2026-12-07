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

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.conformance.compare.ScaledContent.Ratio;
import org.hl7.fhir.uml.conformance.graph.GraphDrawing;
import org.hl7.fhir.uml.conformance.svg.Box;
import org.hl7.fhir.uml.conformance.svg.SvgModel;
import org.hl7.fhir.uml.layout.LayoutOptions;

/** The fitted viewport independently limits which relative scales the content comparison may accept. */
final class FitRoot {
  private static final double SVG_ROUNDING = 0.0005 + 1e-12;
  private static final double STATE_BORDER_PADDING = 5;
  private static final double LINK_LABEL_FIT_MARGIN = 7;
  private static final double LINK_LABEL_CANVAS_MARGIN = LayoutOptions.defaults().nodeMargins()[2];

  private FitRoot() {}

  static boolean supports(SvgModel off, SvgModel ours, LayoutUnit.Hints hints, Ratio ratio) {
    List<Ratio> left = factors(off, hints, true);
    List<Ratio> right = factors(ours, hints, false);
    for (Ratio a : left) {
      for (Ratio b : right) {
        if (!ratio.limit(b.min() / a.max(), b.max() / a.min()).empty()) {
          return true;
        }
      }
    }
    return false;
  }

  private static List<Ratio> factors(SvgModel model, LayoutUnit.Hints hints, boolean official) {
    LayoutUnit.Fit fit = hints.fit();
    double dpi = hints.dpi() > 0 && Double.isFinite(hints.dpi()) ? hints.dpi() : 1;
    Ratio permitted = new Ratio(Double.MIN_NORMAL, fit.max() ? 1 : LayoutUnit.CAP);
    double naturalStroke = hints.naturalStroke();
    if (naturalStroke > 0 && Double.isFinite(naturalStroke)) {
      double stroke = LayoutUnit.edgeStroke(model);
      if (stroke > 0 && Double.isFinite(stroke)) {
        permitted = permitted.limit((stroke - SVG_ROUNDING) / (dpi * naturalStroke),
            (stroke + SVG_ROUNDING) / (dpi * naturalStroke));
      }
    }
    if (permitted.empty()) {
      return List.of();
    }

    Axis width = Axis.of(model.width, model.widthFromViewBox, fit.width(), dpi);
    Axis height = Axis.of(model.height, model.heightFromViewBox, fit.height(), dpi);
    if (!width.valid() || !height.valid()) {
      return List.of();
    }
    List<Ratio> supported = new ArrayList<>();
    addFits(supported, permitted, width, height, 0, fit.max());

    if (width.named() && model.diagramType.equalsIgnoreCase("STATE")) {
      GraphDrawing graph = GraphDrawing.fromSvg(model);
      boolean border = crossesHorizontalBorder(graph);
      if (border) {
        addFits(supported, permitted, width, height, STATE_BORDER_PADDING, fit.max());
      }
      if (!official) {
        // Our state layout reserves the regular right margin for a link label in the canvas,
        // while its fitted extent uses the smaller label margin (scale.md sections 10 and 12).
        double label = model.texts.stream().filter(t -> t.owner() >= 0 && t.length() >= 0
            && model.objects.get(t.owner()).kind().equals("link")).mapToDouble(t -> t.x() + t.length())
            .max().orElse(Double.NaN) / dpi;
        if (Double.isFinite(label)) {
          addLabelFit(supported, permitted, width, height, label, 0, dpi);
          if (border) {
            addLabelFit(supported, permitted, width, height, label, STATE_BORDER_PADDING, dpi);
          }
        }
      }
    }
    return supported;
  }

  private static void addFits(List<Ratio> supported, Ratio permitted, Axis width, Axis height, double padding,
      boolean max) {
    Ratio within = width.within(height.within(permitted, 0), padding);
    if (within.empty()) {
      return;
    }
    if (height.reachesTarget() || (padding == 0 && width.reachesTarget())) {
      supported.add(within);
    } else if (width.reachesTarget()) {
      Ratio atWidth = within.limit(within.min(), (width.high() - width.target()) / padding);
      if (!atWidth.empty()) {
        supported.add(atWidth);
      }
    }
    // An unreduced max has factor 1. The other drawing may still reach the target and have a smaller factor.
    if (max && within.contains(1)) {
      supported.add(new Ratio(1, 1));
    }
  }

  private static void addLabelFit(List<Ratio> supported, Ratio permitted, Axis width, Axis height, double label,
      double border, double dpi) {
    double rounding = SVG_ROUNDING * 3 / dpi; // root, text x, and textLength are rounded independently
    double fitGap = width.target() - label;
    double canvasMargin = LINK_LABEL_CANVAS_MARGIN + border;
    Ratio byLabel = permitted.limit((fitGap - rounding) / LINK_LABEL_FIT_MARGIN,
        (fitGap + rounding) / LINK_LABEL_FIT_MARGIN);
    byLabel = byLabel.limit((width.low() - label - rounding) / (canvasMargin + 1),
        (width.high() - label + rounding) / canvasMargin);
    Ratio within = height.within(byLabel, 0);
    if (!within.empty()) {
      supported.add(within);
    }
  }

  private record Axis(double low, double high, double target) {
    static Axis of(double value, boolean fromViewBox, double target, double dpi) {
      // A dimension omitted from the SVG root is stored as a floored viewBox side.
      return new Axis((value - (fromViewBox ? 0 : SVG_ROUNDING)) / dpi,
          (value + (fromViewBox ? 1 : SVG_ROUNDING)) / dpi, target);
    }

    boolean named() {
      return !Double.isNaN(target);
    }

    boolean valid() {
      return !named() || Double.isFinite(low) && Double.isFinite(high) && high > 0
          && Double.isFinite(target) && target > 0;
    }

    boolean reachesTarget() {
      return named() && high >= target;
    }

    Ratio within(Ratio permitted, double padding) {
      return named() ? permitted.limit((low - target) / (1 + padding), permitted.max()) : permitted;
    }
  }

  private static boolean crossesHorizontalBorder(GraphDrawing graph) {
    for (var cluster : graph.clusters.entrySet()) {
      String prefix = cluster.getKey() + ".";
      for (GraphDrawing.Link link : graph.links) {
        if (link.from().equals(cluster.getKey()) || link.to().equals(cluster.getKey())
            || link.from().startsWith(prefix) == link.to().startsWith(prefix)) {
          continue;
        }
        Box box = cluster.getValue();
        double[] path = link.poly();
        for (int i = 2; i < path.length; i += 2) {
          if (crosses(path, i, box, box.y()) || crosses(path, i, box, box.bottom())) {
            return true;
          }
        }
      }
    }
    return false;
  }

  private static boolean crosses(double[] path, int i, Box box, double border) {
    double y0 = path[i - 1], y1 = path[i + 1];
    if (y0 == y1 || border < Math.min(y0, y1) || border > Math.max(y0, y1)) {
      return false;
    }
    double x = path[i - 2] + (path[i] - path[i - 2]) * (border - y0) / (y1 - y0);
    return box.x() <= x && x <= box.right();
  }
}
