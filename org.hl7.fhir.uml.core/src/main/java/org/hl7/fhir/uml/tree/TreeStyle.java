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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.StyleSheet;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.FontSpec;

/**
 * Resolves the look of one node or connector from, highest first: the inline colour, the style blocks, the
 * skinparams ({@code NodeBackgroundColor} and friends, {@code roundCorner}, {@code defaultFont...}), the built-in
 * default (docs/spec/mindmap.md sections 2, 5, 9 and 11).
 */
final class TreeStyle {

  /** The resolved look of a node. Padding and margin are top, right, bottom, left. */
  record Look(Paint fill, Paint line, double lineWidth, double dash, FontSpec font, Paint fontColor,
      double[] padding, double[] margin, double rx, double maxWidth, Align align, boolean boxless) {

    Stroke stroke() {
      Paint p = line == null ? Paint.NONE : line;
      return dash > 0 ? Stroke.dashed(p, lineWidth, dash, dash) : Stroke.of(p, lineWidth);
    }
  }

  private final TreeDiagram.Kind kind;
  private final StyleSheet sheet;
  private final SkinparamStore skin;
  private final boolean wbs;

  TreeStyle(TreeDiagram d) {
    this.kind = d.kind();
    this.sheet = d.sheet();
    this.skin = d.skinparams();
    this.wbs = kind == TreeDiagram.Kind.WBS;
  }

  private StyleSheet.Query query(TreeNode n) {
    List<String> els = new ArrayList<>();
    els.add("node");
    if (n.parent() == null) {
      els.add("rootnode");
    }
    if (n.children().isEmpty()) {
      els.add("leafnode");
    }
    if (n.boxless()) {
      els.add("boxless");
    }
    Set<String> classes = new HashSet<>(n.stereotypes());
    return new StyleSheet.Query(kind.wrapper(), els, classes, n.level());
  }

  private Optional<String> skin(String... names) {
    for (String name : names) {
      Optional<String> v = skin.get(name);
      if (v.isPresent()) {
        return v;
      }
    }
    return Optional.empty();
  }

  /** The look of a node. */
  Look node(TreeNode n) {
    StyleSheet.Query q = query(n);
    boolean boxless = n.boxless();
    Paint fill;
    if (n.colour() != null) {
      fill = paint(n.colour());
    } else {
      Optional<String> v = sheet.get(q, "backgroundcolor");
      if (v.isEmpty()) {
        v = skin("nodebackgroundcolor");
      }
      fill = v.isPresent() ? styleColour(v.get()) : Paint.of("#F1F1F1");
    }
    Paint line;
    Optional<String> lc = sheet.get(q, "linecolor");
    if (lc.isEmpty()) {
      lc = skin("nodebordercolor");
    }
    line = lc.isPresent() ? styleColour(lc.get()) : Paint.of("#181818");
    double width = number(sheet.get(q, "linethickness").or(() -> skin("nodeborderthickness")), 1.5);
    double dash = number(sheet.get(q, "linestyle"), 0);
    double size = number(sheet.get(q, "fontsize").or(() -> skin("nodefontsize", "defaultfontsize")),
        wbs ? 12 : 14);
    if (!(size > 0) || size > 1000) {
      size = wbs ? 12 : 14;
    }
    String family = sheet.get(q, "fontname").or(() -> skin("nodefontname", "defaultfontname"))
        .map(String::strip).filter(s -> !s.isEmpty()).orElse(FontSpec.DEFAULT_FAMILY);
    String style = sheet.get(q, "fontstyle").or(() -> skin("nodefontstyle", "defaultfontstyle")).orElse("")
        .toLowerCase(Locale.ROOT);
    Paint fontColor = sheet.get(q, "fontcolor").or(() -> skin("nodefontcolor", "defaultfontcolor"))
        .map(this::styleColour).orElse(Paint.BLACK);
    FontSpec font = new FontSpec(family, size, style.contains("bold"), style.contains("italic"));
    double[] padding = boxless ? new double[] {1, 0, 1, 3} : new double[] {10, 10, 10, 10};
    double[] margin = boxless ? new double[] {0, 10, 0, 10} : new double[] {10, 10, 10, 10};
    if (wbs) {
      padding = boxless ? new double[] {1, 3, 1, 0} : new double[] {10, 10, 10, 10};
      margin = new double[] {0, 0, 0, 0};
    }
    if (!boxless) {
      // a theme that pads boxes (spacelab: 15) sets it as a theme-only value; a style block still wins below
      double tp = number(skin("themenodepadding"), 0);
      if (tp > 0) {
        padding = new double[] {tp, tp, tp, tp};
      }
      double tm = number(skin("themenodemargin"), -1);
      if (tm >= 0 && !wbs) {
        margin = new double[] {tm, tm, tm, tm};
      }
    }
    if (!boxless) {
      Optional<String> pv = sheet.get(q, "padding");
      if (pv.isPresent()) {
        padding = box(pv.get(), padding, true);
      }
      Optional<String> mv = sheet.get(q, "margin");
      if (mv.isPresent()) {
        margin = box(mv.get(), margin, false);
      }
    }
    double rx = wbs ? 0 : 12.5;
    Optional<String> rc = sheet.get(q, "roundcorner").or(() -> skin("roundcorner"));
    if (rc.isPresent()) {
      rx = Math.max(0, number(rc, rx * 2) / 2);
    }
    double maxWidth = number(sheet.get(q, "maximumwidth"), 0);
    Align align = Align.LEFT;
    Optional<String> ha = sheet.get(q, "horizontalalignment");
    if (ha.isPresent()) {
      switch (ha.get().strip().toLowerCase(Locale.ROOT)) {
        case "center" -> align = Align.CENTER;
        case "right" -> align = Align.RIGHT;
        default -> align = Align.LEFT;
      }
    }
    if (boxless) {
      fill = Paint.NONE;
      line = Paint.NONE;
    }
    return new Look(fill, line, width, dash, font, fontColor, padding, margin, rx, maxWidth, align, boxless);
  }

  /** The connector stroke for the link to a node. */
  Stroke arrow(TreeNode n) {
    // the classes of the parent apply to the connector leaving it (corpus ansforge: .archive { LineColor }; MM-09/h)
    Set<String> classes = n.parent() == null ? Set.of() : new HashSet<>(n.parent().stereotypes());
    StyleSheet.Query q = new StyleSheet.Query(kind.wrapper(), List.of("arrow"), classes, n.level());
    Optional<String> lc = sheet.get(q, "linecolor");
    if (lc.isEmpty()) {
      lc = skin("arrowcolor");
    }
    Paint p = lc.isPresent() ? styleColour(lc.get()) : Paint.of("#181818");
    double w = number(sheet.get(q, "linethickness").or(() -> skin("arrowthickness")), wbs ? 1.5 : 1);
    double dash = number(sheet.get(q, "linestyle"), 0);
    return dash > 0 ? Stroke.dashed(p, w, dash, dash) : Stroke.of(p, w);
  }

  /**
   * The margin around the whole diagram: 10, or the margin of the nodes a theme sets (plain: 5), which the canvas
   * edge follows (THM-06/plain).
   */
  double canvasMargin() {
    double tm = number(skin("themenodemargin"), -1);
    return tm >= 0 && !wbs ? tm : 10;
  }

  /** The colour links are drawn in when the document or a theme sets {@code hyperlinkColor}, else null. */
  Paint hyperlinkColour() {
    return skin("hyperlinkcolor").map(this::styleColour).orElse(null);
  }

  /** The colour of the canvas from a {@code root} rule, or null when none sets it. */
  Paint rootBackground() {
    return sheet.get(StyleSheet.Query.of(kind.wrapper()), "backgroundcolor").map(this::styleColour).orElse(null);
  }

  /** A style value as a colour: an invalid one is white, as in the reference output (STY-07/h). */
  Paint styleColour(String v) {
    return paint(v.strip());
  }

  private static Paint paint(String v) {
    Optional<Color> c = Color.parse(v);
    if (c.isEmpty()) {
      return Paint.WHITE;
    }
    if (c.get().isTransparent()) {
      return Paint.NONE;
    }
    return Paint.orElse(c.get().toSvg(), Paint.WHITE).withOpacity(c.get().opacity());
  }

  private static double number(Optional<String> v, double dflt) {
    if (v.isEmpty()) {
      return dflt;
    }
    try {
      double d = Double.parseDouble(v.get().strip());
      return Double.isFinite(d) ? d : dflt;
    } catch (NumberFormatException e) {
      return dflt;
    }
  }

  /**
   * Parses one to four numbers as top, right, bottom, left. For padding the right value of a four number list is
   * dropped, as the reference output does (MM-09/u).
   */
  private static double[] box(String v, double[] dflt, boolean padding) {
    String[] parts = Regex.split(v.strip(), "[\\s,]+");
    double[] nums = new double[parts.length];
    for (int i = 0; i < parts.length; i++) {
      try {
        nums[i] = Double.parseDouble(parts[i]);
      } catch (NumberFormatException e) {
        return dflt;
      }
      if (!Double.isFinite(nums[i]) || nums[i] < 0) {
        return dflt;
      }
    }
    switch (nums.length) {
      case 1:
        return new double[] {nums[0], nums[0], nums[0], nums[0]};
      case 2:
        return new double[] {nums[0], nums[1], nums[0], nums[1]};
      case 4:
        return new double[] {nums[0], padding ? 0 : nums[1], nums[2], nums[3]};
      default:
        return dflt;
    }
  }
}
