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
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.Theme;
import org.hl7.fhir.uml.style.Themes;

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
 * {@code N height}, {@code W*H}, {@code max ...}) divide by the natural size, which the output does not carry: every
 * number of the drawing is multiplied, and the root is the factor times an integer canvas the output does not state
 * (scale.md sections 3 and 4). Nothing in one drawing measures the factor without depending on styling (a stroke width
 * moves with {@code ArrowThickness} and {@code thickness=}, a font size with the font parameters; decision 1368 item 4,
 * decision 1369 S5), so a fitting form is resolved only where it is exact:
 *
 * <ul>
 *   <li>a {@code max} form whose drawing is smaller than the (floored) target on every axis it names was not reduced:
 *       its factor is 1 (times {@code dpi / 96}, which multiplies after the scale, scale.md section 3.2; {@code dpi} is
 *       read as the skinparam reader reads it, flat, in a block, from a theme or an include; decision 1374 F9);
 *   <li>a source that declares nothing able to change a link's stroke width (no {@code thickness} of any kind, no
 *       {@code bold} style, no inline {@code #line} style, no thick {@code ==>} arrow, no {@code <style>} block, no
 *       {@code !theme}, no {@code !include}, no {@code handwritten}) draws its links at the default width 1, multiplied
 *       by the factor like every number: there the most common stroke width of the shapes inside link groups is the
 *       factor;
 *   <li>when one drawing's unit is known so, the other's is that unit times the ratio of the two drawings' most common
 *       link stroke width, provided the exact drawing draws the stroke the source declares (1 unstyled, {@code N} for a
 *       lone {@code skinparam ArrowThickness N}): only then do both drawings style their links alike, so that the
 *       styling cancels in the ratio (decision 1374 F8); a styling whose natural stroke is not known cannot be checked;
 *   <li>otherwise the unit is 1 (not guessed), and the comparison metrics say so ({@code layoutUnitBasis}).
 * </ul>
 *
 * <p>A source without a statement has unit 1, and a declared factor is itself the unit; both are multiplied by the
 * {@code dpi} multiplier, as the exact form is (decision 1390 F4).
 */
public final class LayoutUnit {

  /**
   * What the source says that bears on the unit and on the node gap: whether it scales, the factor its statement fixes
   * ({@code NaN} for a fitting form, whose factor depends on the natural size; 1 when there is no statement), and the
   * {@code skinparam nodesep} it declares (0 when it declares none, or a value the oracle ignores).
   */
  public record Hints(boolean scaled, double factor, double nodesep, Fit fit, double dpi, boolean strokesStyled,
      double naturalStroke) {
    public static final Hints NONE = new Hints(false, 1, 0);

    public Hints(boolean scaled, double factor) {
      this(scaled, factor, 0);
    }

    public Hints(boolean scaled, double factor, double nodesep) {
      this(scaled, factor, nodesep, null, 1, false);
    }

    /** {@code naturalStroke}: 1 for an unstyled source, unknown ({@code NaN}) for a styled one. */
    public Hints(boolean scaled, double factor, double nodesep, Fit fit, double dpi, boolean strokesStyled) {
      this(scaled, factor, nodesep, fit, dpi, strokesStyled, strokesStyled ? Double.NaN : 1);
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

  /**
   * The target of a fitting form: {@code max} or not, and the width and height it fits to ({@code NaN} for an axis it
   * does not name; {@code W*H} names both).
   */
  public record Fit(boolean max, double width, double height) {}

  /** The cap of every scale form (scale.md section 2). */
  static final double CAP = 4;

  private static final String NUMBER = "[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+";
  /** A line that starts with the word {@code scale}; group 1 is the rest. */
  private static final Pattern SCALE = Pattern.compile("^\\s*scale\\s+(.*?)\\s*$", Pattern.CASE_INSENSITIVE);
  /** The statement forms of scale.md section 2: [max] N [width|height | *H | /B]. */
  private static final Pattern SCALE_FORM = Pattern.compile("^(max\\s+)?(" + NUMBER + ")(?:\\s+(width|height)|\\s*[*x]\\s*("
      + NUMBER + ")|\\s*/\\s*(" + NUMBER + "))?$", Pattern.CASE_INSENSITIVE);
  /** The largest {@code dpi} the renderer applies; a larger one is ignored like a malformed one. */
  private static final double MAX_DPI = 2400;
  /**
   * A declaration that can change the stroke width of a link (see the class comment): {@code thickness} of any kind
   * (skinparam, block, inline), {@code bold} in an arrow's brackets or an inline style ({@code #line.bold},
   * {@code #red;line.bold}), any inline {@code #line} style, a thick arrow ({@code ==>}, {@code <==}), a style block,
   * a theme, an include, the handwritten look (decision 1374 F8).
   */
  private static final Pattern STROKE_STYLE = Pattern.compile("thickness|\\[[^\\]]*\\bbold\\b|[#;.]\\s*(?:line\\.)?bold\\b"
      + "|#line\\b|={2,}>|<={2,}|<style|!theme|!include|handwritten", Pattern.CASE_INSENSITIVE);
  /** {@code skinparam ArrowThickness N} on its own line: the one styling whose natural link stroke is known. */
  private static final Pattern ARROW_THICKNESS = Pattern.compile(
      "^\\s*skinparam\\s+arrowThickness\\s+([0-9]+(?:\\.[0-9]+)?)\\s*$", Pattern.CASE_INSENSITIVE);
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

  /** The target of a fitting {@code scale} line, or null when the line is not a fitting statement. */
  static Fit fitOf(String line) {
    Matcher m = SCALE.matcher(line);
    if (!m.matches()) {
      return null;
    }
    Matcher f = SCALE_FORM.matcher(m.group(1));
    if (!f.matches() || f.group(1) == null && f.group(3) == null && f.group(4) == null) {
      return null;
    }
    double n = Double.parseDouble(f.group(2));
    boolean max = f.group(1) != null;
    if (f.group(4) != null) {
      return new Fit(max, n, Double.parseDouble(f.group(4)));
    }
    if (f.group(3) == null) {
      return null; // max N alone: not one of the probed forms
    }
    boolean width = f.group(3).equalsIgnoreCase("width");
    return new Fit(max, width ? n : Double.NaN, width ? Double.NaN : n);
  }

  /** The hints in one block text: comment lines and {@code /' '/} blocks are skipped, the last statement wins. */
  static Hints scan(String text) {
    return scan(text, null, null);
  }

  /**
   * As {@link #scan(String)}, reading the skinparams of the files a relative {@code !include} names inside {@code root}
   * (looked up from {@code includeDir}; null follows none) for {@code dpi}.
   */
  static Hints scan(String text, Path includeDir, Path root) {
    boolean scaled = false;
    double factor = 1;
    double nodesep = 0;
    Fit fit = null;
    boolean styled = false;
    boolean otherStyle = false;
    double arrowThickness = 0;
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
        fit = Double.isNaN(f) ? fitOf(line) : null;
      }
      if (STROKE_STYLE.matcher(line).find()) {
        styled = true;
        Matcher at = ARROW_THICKNESS.matcher(line);
        if (at.matches()) {
          arrowThickness = Double.parseDouble(at.group(1));
        } else {
          otherStyle = true;
        }
      }
      Matcher ns = NODESEP.matcher(line);
      if (ns.matches()) {
        double v = Double.parseDouble(ns.group(1));
        nodesep = v >= 1 ? v : nodesep;
      }
    }
    double natural = !styled ? 1 : !otherStyle && arrowThickness > 0 ? arrowThickness : Double.NaN;
    return new Hints(scaled, scaled ? factor : 1, nodesep, fit, dpi(text, includeDir, root), styled, natural);
  }

  /**
   * The {@code dpi} multiplier ({@code dpi / 96}) of a block, read by the library's skinparam reader as the renderer
   * reads it: {@code skinparam dpi N}, a {@code skinparam} block, a {@code !theme}, and the files a relative
   * {@code !include} names inside {@code root} (decision 1374 F9). 1 when none is declared, or the value is not
   * applied (not above 0, above 2400).
   */
  static double dpi(String text, Path includeDir, Path root) {
    SkinparamStore store = new SkinparamStore();
    SkinparamReader reader = new SkinparamReader(store);
    readSkinparams(text, reader, store, includeDir, root, 0);
    reader.finish();
    try {
      double v = Double.parseDouble(store.get("dpi").orElse("").strip());
      return v > 0 && v <= MAX_DPI ? v / 96 : 1;
    } catch (NumberFormatException e) {
      return 1;
    }
  }

  private static void readSkinparams(String text, SkinparamReader reader, SkinparamStore store, Path includeDir,
      Path root, int depth) {
    boolean inBlock = false;
    int n = 0;
    for (String line : text.split("\r\n|\r|\n", -1)) {
      n++;
      String t = line.strip();
      if (inBlock) {
        inBlock = !t.contains("'/");
        continue;
      }
      if (t.startsWith("/'")) {
        inBlock = !t.contains("'/");
        continue;
      }
      if (t.startsWith("'") || reader.accept(n, line)) {
        continue;
      }
      if (Themes.isThemeLine(t)) {
        Themes.apply(t, store, Theme.Family.ALL);
        continue;
      }
      Matcher inc = DeclaredDirection.INCLUDE.matcher(line);
      if (inc.matches() && includeDir != null && depth < DeclaredDirection.MAX_INCLUDE_DEPTH) {
        String target = inc.group(1);
        int bang = target.indexOf('!');
        Path file = DeclaredDirection.contained(root, includeDir, bang < 0 ? target : target.substring(0, bang));
        if (file != null) {
          try {
            String included = DeclaredDirection.readCapped(file);
            if (included != null) {
              readSkinparams(included, reader, store, file.getParent(), root, depth + 1);
            }
          } catch (IOException e) {
            // an unreadable include declares nothing
          }
        }
      }
    }
  }

  /** The hints of one image of the case in {@code officialDir}; {@link Hints#NONE} when the source is not found. */
  public static Hints forCase(Path officialDir, String imageName) {
    Path src = DeclaredDirection.locate(officialDir);
    return forSource(src, DeclaredDirection.rootOf(officialDir, src), imageName);
  }

  static Hints forSource(Path src, Path root, String imageName) {
    if (src == null) {
      return Hints.NONE;
    }
    try {
      String text = DeclaredDirection.readCapped(src);
      DeclaredDirection.Block b = text == null ? null : DeclaredDirection.blockFor(text, imageName);
      return b == null ? Hints.NONE : scan(b.text(), src.getParent(), root);
    } catch (IOException e) {
      return Hints.NONE;
    }
  }

  /**
   * The unit of a drawing on its own: 1 unless the source scales it; the declared factor for {@code scale N} and
   * {@code A/B}; for a fitting form the exact factor where {@link #exact} has one, else 1. The unscaled and declared
   * units are multiplied by the {@code dpi} multiplier (decision 1390 F4).
   */
  public static double of(SvgModel m, Hints h) {
    double[] u = units(m, null, h);
    return u[0];
  }

  /**
   * The units of the official and our drawing (index 0 and 1; {@code ours} may be null) and, at index 2, how a fitting
   * form was resolved: 0 declared or unscaled, 1 exact on both, 2 one exact and the other by the stroke ratio, 3
   * unknown (unit 1), 4 the default link stroke of an unstyled source.
   */
  static double[] units(SvgModel off, SvgModel ours, Hints h) {
    // dpi multiplies every number after the scale (scale.md section 3.2), in the unscaled and the declared forms as in
    // the exact one (decision 1390 F4)
    double dpi = h != null && h.dpi() > 0 ? h.dpi() : 1;
    if (h == null || !h.scaled()) {
      return new double[] {dpi, dpi, 0};
    }
    if (!Double.isNaN(h.factor())) {
      double f = (h.factor() > 0 ? h.factor() : 1) * dpi;
      return new double[] {f, f, 0};
    }
    double a = off == null ? Double.NaN : exact(off, h);
    double b = ours == null ? Double.NaN : exact(ours, h);
    if (!Double.isNaN(a) && (ours == null || !Double.isNaN(b))) {
      return new double[] {a, ours == null ? 1 : b, 1};
    }
    if (Double.isNaN(a) && Double.isNaN(b) && !h.strokesStyled()) {
      double sa = edgeStroke(off);
      double sb = edgeStroke(ours);
      return new double[] {sa > 0 ? clamp(sa) : 1, sb > 0 ? clamp(sb) : 1, sa > 0 || sb > 0 ? 4 : 3};
    }
    if (!Double.isNaN(a) || !Double.isNaN(b)) {
      double sa = edgeStroke(off);
      double sb = edgeStroke(ours);
      // the ratio holds only when both drawings style their links alike: the exact one must draw the natural stroke
      // the source declares (decision 1374 F8); a styling whose natural stroke is unknown cannot be checked
      double se = Double.isNaN(a) ? sb : sa;
      double ue = Double.isNaN(a) ? b : a;
      double natural = h.naturalStroke();
      boolean trusted = !Double.isNaN(natural) && natural > 0 && se > 0
          && Math.abs(se / ue - natural) <= 0.01 * natural;
      if (sa > 0 && sb > 0 && trusted) {
        return Double.isNaN(a) ? new double[] {clamp(b * sa / sb), b, 2} : new double[] {a, clamp(a * sb / sa), 2};
      }
      return new double[] {Double.isNaN(a) ? 1 : a, Double.isNaN(b) ? 1 : b, 3};
    }
    return new double[] {1, 1, 3};
  }

  private static double clamp(double u) {
    return Math.max(0.05, Math.min(CAP * 8, u));
  }

  /**
   * The factor of a fitting form where the drawing alone fixes it, else {@code NaN}: a {@code max} form whose drawing,
   * with {@code dpi} taken out, is smaller than the target on every axis the form names was not reduced (a reduced one
   * is exactly as large as the target on one of them, scale.md section 1 item 3 and section 4), so its factor is 1,
   * times the {@code dpi} multiplier.
   */
  static double exact(SvgModel m, Hints h) {
    Fit fit = h.fit();
    if (fit == null || !fit.max() || m.width <= 0 || m.height <= 0) {
      return Double.NaN;
    }
    double dpi = h.dpi() > 0 ? h.dpi() : 1;
    // a reduced drawing is at least as large as the floored target (a fractional target: decision 1374 F9)
    boolean underW = Double.isNaN(fit.width()) || m.width / dpi < Math.floor(fit.width());
    boolean underH = Double.isNaN(fit.height()) || m.height / dpi < Math.floor(fit.height());
    return underW && underH ? dpi : Double.NaN;
  }

  /** The most common stroke width of the shapes inside link groups (0 when there is none); a tie takes the larger. */
  static double edgeStroke(SvgModel m) {
    if (m == null) {
      return 0;
    }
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

  /** For the log of the measures: how a fitting form's units were found (see {@link #units}). */
  static String basis(double code) {
    return switch ((int) code) {
      case 1 -> "exact (max form below its target)";
      case 2 -> "one exact, the other by the ratio of the link strokes";
      case 3 -> "unknown for a fitting form: unit 1";
      case 4 -> "the default link stroke (the source declares no link styling)";
      default -> "declared";
    };
  }

  /** For the log of the measures: a short text of the unit. */
  static String describe(double unit) {
    return String.format(Locale.ROOT, "%.3f", unit);
  }
}
