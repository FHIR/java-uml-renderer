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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.conformance.graph.GraphInvariants;
import org.hl7.fhir.uml.conformance.svg.SvgModel;

/**
 * The size of one layout unit in a drawing, for the node-gap invariant I10 (decisions 1358, 1368). The oracle multiplies
 * every number of a scaled drawing by the {@code scale} factor, gaps included (scale.md section 1: a gap of 18 is 9.05 to
 * 9.2 at {@code scale 0.5} in the stored output), while "same-rank neighbours are at least nodesep apart" is a statement
 * about the layout (graph-layout.md section 13). The floor of 17 is therefore multiplied by the factor of the image it
 * is measured in.
 *
 * <p>The factor comes from the source's last {@code scale} statement, read as the renderer reads it (scale.md section
 * 2 and section 11): {@code scale N} and {@code scale A/B} give the factor itself (capped at 4); a line such as
 * {@code scale -3} is a link and {@code scale : int} a member, neither a statement. The fitting forms ({@code N width},
 * {@code N height}, {@code W*H}, {@code max ...}) divide by the natural size, which the output does not carry; for those
 * the factor is read from the drawing's edges, whose default stroke width is 1 and is multiplied like every other number
 * (the most common stroke width of the shapes inside link groups). Font sizes are not used: a source with small fonts
 * would read as a smaller scale (decision 1368 item 4). A source without a statement has unit 1.
 */
public final class LayoutUnit {

  /**
   * What the source says that bears on the unit and on the node gap: whether it scales, the factor its statement fixes
   * ({@code NaN} for a fitting form, whose factor depends on the natural size; 1 when there is no statement), and the
   * {@code skinparam nodesep} it declares (0 when it declares none, or a value the oracle ignores).
   */
  public record Hints(boolean scaled, double factor, double nodesep) {
    public static final Hints NONE = new Hints(false, 1, 0);

    public Hints(boolean scaled, double factor) {
      this(scaled, factor, 0);
    }

    /**
     * The node-gap floor of invariant I10 in layout units (decision 1360): the gap the oracle puts between same-rank
     * neighbours is {@code nodesep} (graph-layout.md section 7), so a source that declares a smaller {@code nodesep}
     * than the default 18 has a floor of that value less the 1 of tolerance; no declaration, or 18 and above, keep
     * the constant {@link GraphInvariants#GAP_FLOOR}.
     */
    public double gapFloor() {
      return nodesep >= 1 ? Math.min(GraphInvariants.GAP_FLOOR, nodesep - 1) : GraphInvariants.GAP_FLOOR;
    }
  }

  /** The cap of every scale form (scale.md section 2). */
  static final double CAP = 4;

  private static final String NUMBER = "[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+";
  /** A line that starts with the word {@code scale}; group 1 is the rest. */
  private static final Pattern SCALE = Pattern.compile("^\\s*scale\\s+(.*?)\\s*$", Pattern.CASE_INSENSITIVE);
  /** The statement forms of scale.md section 2: [max] N [width|height | *H | /B]. */
  private static final Pattern SCALE_FORM = Pattern.compile("^(max\\s+)?(" + NUMBER + ")(?:\\s+(width|height)|\\s*[*x]\\s*("
      + NUMBER + ")|\\s*/\\s*(" + NUMBER + "))?$", Pattern.CASE_INSENSITIVE);
  /** {@code skinparam nodesep N}: the oracle accepts a whole number of 1 or more (graph-layout.md section 7). */
  private static final Pattern NODESEP =
      Pattern.compile("^\\s*skinparam\\s+nodesep\\s+(\\d+)\\s*$", Pattern.CASE_INSENSITIVE);

  private LayoutUnit() {}

  /**
   * The factor a {@code scale} line fixes: the value for {@code scale N} and {@code scale A/B} (capped at 4), {@code
   * NaN} for a fitting form, and null when the line is not a statement at all (no {@code scale} word, the link {@code
   * scale -3}, a member {@code scale : int}, a stray word, {@code scale 0}).
   */
  static Double statementFactor(String line) {
    Matcher m = SCALE.matcher(line);
    if (!m.matches()) {
      return null;
    }
    Matcher f = SCALE_FORM.matcher(m.group(1));
    if (!f.matches()) {
      return null; // a link (scale -3), a member (scale : int) or a syntax error: no statement
    }
    if (f.group(1) != null || f.group(3) != null || f.group(4) != null) {
      return Double.NaN; // max, width, height, W*H: divided by the natural size
    }
    double v = Double.parseDouble(f.group(2));
    if (f.group(5) != null) {
      double b = Double.parseDouble(f.group(5));
      if (b <= 0) {
        return null;
      }
      v /= b;
    }
    return v > 0 ? Math.min(CAP, v) : null; // scale 0 is an error in the oracle
  }

  /** The hints in one block text: comment lines and {@code /' '/} blocks are skipped, the last statement wins. */
  static Hints scan(String text) {
    boolean scaled = false;
    double factor = 1;
    double nodesep = 0;
    boolean inBlock = false;
    for (String line : text.split("\r\n|\r|\n", -1)) {
      String t = line.strip();
      if (inBlock) {
        inBlock = !t.contains("'/");
        continue;
      }
      if (t.startsWith("/'")) {
        inBlock = !t.contains("'/");
        continue;
      }
      if (t.startsWith("'")) {
        continue;
      }
      Double f = statementFactor(line);
      if (f != null) {
        scaled = true;
        factor = f;
      }
      Matcher ns = NODESEP.matcher(line);
      if (ns.matches()) {
        double v = Double.parseDouble(ns.group(1));
        nodesep = v >= 1 ? v : nodesep;
      }
    }
    return new Hints(scaled, scaled ? factor : 1, nodesep);
  }

  /** The hints of one image of the case in {@code officialDir}; {@link Hints#NONE} when the source is not found. */
  public static Hints forCase(Path officialDir, String imageName) {
    Path src = DeclaredDirection.locate(officialDir);
    if (src == null) {
      return Hints.NONE;
    }
    try {
      String text = DeclaredDirection.readCapped(src);
      DeclaredDirection.Block b = text == null ? null : DeclaredDirection.blockFor(text, imageName);
      return b == null ? Hints.NONE : scan(b.text());
    } catch (IOException e) {
      return Hints.NONE;
    }
  }

  /**
   * The unit of a drawing: 1 unless the source scales it; the declared factor for {@code scale N} and {@code A/B}; for
   * a fitting form the most common stroke width of the edges (default 1, multiplied by the factor), or 1 when the
   * drawing has no edge to read.
   */
  public static double of(SvgModel m, Hints h) {
    if (h == null || !h.scaled()) {
      return 1;
    }
    if (!Double.isNaN(h.factor())) {
      return h.factor() > 0 ? h.factor() : 1;
    }
    double w = edgeStroke(m);
    return w > 0 ? Math.max(0.05, Math.min(CAP, w)) : 1;
  }

  /** The most common stroke width of the shapes inside link groups (0 when there is none); a tie takes the larger. */
  static double edgeStroke(SvgModel m) {
    Map<Double, Integer> count = new HashMap<>();
    for (SvgModel.Shape s : m.shapes) {
      if (s.owner() < 0 || s.owner() >= m.objects.size() || s.strokeWidth() <= 0
          || !m.objects.get(s.owner()).kind().split(" ")[0].equals("link")) {
        continue;
      }
      if (!s.kind().equals("path") && !s.kind().equals("line")) {
        continue; // the arrow heads are polygons, often with a thinner or no stroke
      }
      count.merge(Math.round(s.strokeWidth() * 1000) / 1000.0, 1, Integer::sum);
    }
    double mode = 0;
    int best = 0;
    for (Map.Entry<Double, Integer> e : count.entrySet()) {
      if (e.getValue() > best || e.getValue() == best && e.getKey() > mode) {
        best = e.getValue();
        mode = e.getKey();
      }
    }
    return mode;
  }

  /** For the log of the measures: a short text of the unit. */
  static String describe(double unit) {
    return String.format(Locale.ROOT, "%.3f", unit);
  }
}
