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
package org.hl7.fhir.uml.tree;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.FurnitureComposer;
import org.hl7.fhir.uml.furniture.FurnitureMetrics;
import org.hl7.fhir.uml.furniture.FurnitureResult;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.model.CommonSettings;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.model.CommonCommands;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.style.StyleSheet;
import org.hl7.fhir.uml.style.Themes;
import org.hl7.fhir.uml.svg.SvgDocument;
import org.hl7.fhir.uml.svg.SvgWriter;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Renders one preprocessed {@code @startmindmap} or {@code @startwbs} block: parse, style, layout, drawing,
 * furniture, SVG. Never throws; every problem becomes an {@link Issue}.
 */
public final class TreeRenderer {

  /** The outcome: the SVG (empty on error) and the issues found. */
  public record Result(String svg, List<Issue> issues) {
    public Result {
      issues = List.copyOf(issues);
    }

    /** True when an error issue prevented the image. */
    public boolean hasErrors() {
      return issues.stream().anyMatch(Issue::isError);
    }
  }

  private TreeRenderer() {
  }

  /** Whether the block kind ({@code mindmap}, {@code wbs}) is handled here. */
  public static boolean handles(String blockKind) {
    return "mindmap".equals(blockKind) || "wbs".equals(blockKind);
  }

  /** Renders with the JDK measurer. */
  public static Result render(PreprocessResult pre, Limits limits) {
    return render(pre, limits, new JdkTextMeasurer());
  }

  /** Renders a preprocessed block of kind {@code mindmap} or {@code wbs}. */
  public static Result render(PreprocessResult pre, Limits limits, TextMeasurer measurer) {
    try {
      return renderTree(pre, limits, measurer);
    } catch (Regex.Expired e) {
      String file = pre.block() == null ? "" : pre.block().file();
      int line = pre.block() == null ? 0 : pre.block().startLine();
      return new Result("", List.of(Issue.error(file, line, e.getMessage())));
    }
  }

  private static Result renderTree(PreprocessResult pre, Limits limits, TextMeasurer measurer) {
    String file = pre.block() == null ? "" : pre.block().file();
    TreeDiagram.Kind kind = pre.block() != null && "wbs".equals(pre.block().kind()) ? TreeDiagram.Kind.WBS
        : TreeDiagram.Kind.MINDMAP;
    TreeParser.Result pr = TreeParser.parse(pre, kind, limits);
    if (pr.diagram().isEmpty()) {
      return new Result("", pr.issues());
    }
    List<Issue> issues = new ArrayList<>(pr.issues());
    TreeDiagram d = pr.diagram().get();
    try {
      TreeStyle ts = new TreeStyle(d);
      StyleResolver style = StyleResolver.withDefaults(null, d.skinparams());
      CommonSettings settings = CommonSettings.from(style);
      boolean vertical = d.kind() == TreeDiagram.Kind.MINDMAP && d.direction() == TreeDiagram.Direction.TOP_TO_BOTTOM;
      Body body;
      if (d.kind() == TreeDiagram.Kind.WBS) {
        body = WbsLayout.draw(d, ts, measurer);
      } else {
        TreeLayout.Result lr = new TreeLayout(ts, measurer, vertical).layout(d);
        body = new TreeDrawing(ts, measurer, vertical, "plain".equalsIgnoreCase(d.theme())).draw(lr);
      }
      Paint link = ts.hyperlinkColour();
      if (link != null) {
        body = new Body(TextDrawing.withLinkColour(body.elements(), link), body.canvasWidth(), body.canvasHeight(),
            body.naturalWidth(), body.naturalHeight(), body.bottomSlack());
      }
      var cmd = shiftLines(d.commands().withThemeScale(Themes.find(d.theme()).orElse(null)));
      if (cmd.title() != null || cmd.header() != null || cmd.footer() != null || cmd.caption() != null
          || cmd.legend() != null) {
        // furniture works from the unrounded body size (the frame it centres over is the natural width minus 1)
        body = new Body(body.elements(), body.naturalWidth(), body.naturalHeight(), body.naturalWidth(),
            body.naturalHeight(), body.bottomSlack());
      }
      FurnitureResult fr = FurnitureComposer.compose(d.kind().svgType(), body, cmd, settings, style,
          measurer, treeMetrics(d));
      DisplayList list = withBackgroundRect(fr.list(), ts.rootBackground(), settings);
      SvgDocument doc = SvgWriter.write(list, fr.options(org.hl7.fhir.uml.svg.IdScope.prefix(0)));
      if (doc.text().length() > limits.maxOutputChars()) {
        issues.add(Issue.error(file, 0, "the drawing is too large (more than " + limits.maxOutputChars()
            + " characters)"));
        return new Result("", issues);
      }
      return new Result(doc.text(), issues);
    } catch (RuntimeException e) {
      issues.add(Issue.error(file, 0, "internal error while drawing the diagram: " + e));
      return new Result("", issues);
    }
  }

  /** The oracle numbers the source lines of tree diagrams from the line after the start line (corpus titles). */
  private static CommonCommands shiftLines(CommonCommands c) {
    return new CommonCommands(shift(c.title()), shift(c.header()), shift(c.footer()), shift(c.caption()),
        c.legend() == null ? null
            : new CommonCommands.Legend(c.legend().text(), c.legend().vertical(), c.legend().horizontal(),
                c.legend().sourceLine() - 1),
        c.scale(), c.visibilities());
  }

  private static CommonCommands.FurnitureText shift(CommonCommands.FurnitureText t) {
    return t == null ? null : new CommonCommands.FurnitureText(t.text(), t.align(), t.sourceLine() - 1);
  }

  /** The furniture metrics of trees; {@code <style> legend { Padding n }} sets the legend padding. */
  private static FurnitureMetrics treeMetrics(TreeDiagram d) {
    var pad = d.sheet().get(StyleSheet.Query.of(d.kind().wrapper(), "legend"), "padding");
    if (pad.isPresent()) {
      try {
        double v = Double.parseDouble(Regex.split(pad.get().strip(), "\\s+")[0]);
        if (v >= 0 && v < 1000) {
          return FurnitureMetrics.TREE.withLegendPad(v);
        }
      } catch (NumberFormatException e) {
        // an unreadable value keeps the default
      }
    }
    return FurnitureMetrics.TREE;
  }

  /** A page colour other than white, or a {@code root} style colour, is also a rectangle over the whole canvas. */
  private static DisplayList withBackgroundRect(DisplayList l, Paint root, CommonSettings settings) {
    Paint paint = null;
    if (root != null) {
      paint = root;
    } else if (!settings.backgroundIsDefault() && l.background() != null && !l.background().isNone()) {
      paint = l.background();
    }
    if (paint == null) {
      return l;
    }
    List<Element> els = new ArrayList<>();
    els.add(Rect.of(0, 0, l.width(), l.height(), paint, Stroke.of(Paint.NONE, 0)));
    els.addAll(l.elements());
    return new DisplayList(l.diagramType(), l.width(), l.height(), l.background(), els, l.exactWidth(),
        l.exactHeight());
  }
}
