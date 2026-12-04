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
 * The size of one layout unit in a drawing, for the node-gap invariant I10 (decision 1358). The oracle multiplies every
 * number of a scaled drawing by the {@code scale} factor, gaps included (scale.md section 1: a gap of 18 is 9.05 to 9.2
 * at {@code scale 0.5} in the stored output), while "same-rank neighbours are at least nodesep apart" is a statement
 * about the layout (graph-layout.md section 13). The floor of 17 is therefore multiplied by the factor of the image it
 * is measured in.
 *
 * <p>The factor is not in the SVG. When the source has a {@code scale} statement it is estimated from the text: the most
 * common font size over the base size (14, or the {@code defaultFontSize} the source sets), because the font size is
 * multiplied like everything else. A source without {@code scale} has unit 1, whatever its fonts: a {@code defaultFontSize}
 * does not move the gaps.
 */
public final class LayoutUnit {

  /**
   * What the source says that bears on the unit and on the node gap: whether it scales, the base font, and the
   * {@code skinparam nodesep} it declares (0 when it declares none, or a value the oracle ignores).
   */
  public record Hints(boolean scaled, double baseFont, double nodesep) {
    public static final Hints NONE = new Hints(false, 14, 0);

    public Hints(boolean scaled, double baseFont) {
      this(scaled, baseFont, 0);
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

  private static final Pattern SCALE = Pattern.compile("^\\s*scale\\s+\\S.*$", Pattern.CASE_INSENSITIVE);
  /** {@code skinparam nodesep N}: the oracle accepts a whole number of 1 or more (graph-layout.md section 7). */
  private static final Pattern NODESEP =
      Pattern.compile("^\\s*skinparam\\s+nodesep\\s+(\\d+)\\s*$", Pattern.CASE_INSENSITIVE);
  private static final Pattern FONT_SIZE =
      Pattern.compile("^\\s*(?:skinparam\\s+)?defaultFontSize\\s+(\\d+(?:\\.\\d+)?)\\s*$", Pattern.CASE_INSENSITIVE);

  private LayoutUnit() {}

  /** The hints in one block text: comment lines and {@code /' '/} blocks are skipped, the last font size wins. */
  static Hints scan(String text) {
    boolean scaled = false;
    double base = 14;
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
      if (SCALE.matcher(line).matches()) {
        scaled = true;
      }
      Matcher ns = NODESEP.matcher(line);
      if (ns.matches()) {
        double v = Double.parseDouble(ns.group(1));
        nodesep = v >= 1 ? v : nodesep;
      }
      Matcher f = FONT_SIZE.matcher(line);
      if (f.matches()) {
        base = Double.parseDouble(f.group(1));
      }
    }
    return new Hints(scaled, base, nodesep);
  }

  /** The hints of one image of the case in {@code officialDir}; {@link Hints#NONE} when the source is not found. */
  public static Hints forCase(Path officialDir, String imageName) {
    Path src = DeclaredDirection.locate(officialDir);
    if (src == null) {
      return Hints.NONE;
    }
    try {
      DeclaredDirection.Block b =
          DeclaredDirection.blockFor(new String(Files.readAllBytes(src), StandardCharsets.UTF_8), imageName);
      return b == null ? Hints.NONE : scan(b.text());
    } catch (IOException e) {
      return Hints.NONE;
    }
  }

  /** The unit of a drawing: 1 unless the source scales it, else the most common font size over the base size. */
  public static double of(SvgModel m, Hints h) {
    if (h == null || !h.scaled() || h.baseFont() <= 0) {
      return 1;
    }
    Map<Double, Integer> count = new HashMap<>();
    for (SvgModel.Text t : m.texts) {
      if (t.size() > 0) {
        count.merge(Math.round(t.size() * 100) / 100.0, 1, Integer::sum);
      }
    }
    double mode = 0;
    int best = 0;
    for (Map.Entry<Double, Integer> e : count.entrySet()) {
      if (e.getValue() > best || e.getValue() == best && e.getKey() > mode) {
        best = e.getValue();
        mode = e.getKey();
      }
    }
    if (mode <= 0) {
      return 1;
    }
    return Math.max(0.05, Math.min(4, mode / h.baseFont()));
  }

  /** For the log of the measures: a short text of the unit. */
  static String describe(double unit) {
    return String.format(Locale.ROOT, "%.3f", unit);
  }
}
