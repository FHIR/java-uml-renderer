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
package org.hl7.fhir.uml.text;

import org.hl7.fhir.uml.draw.PathData;

/**
 * {@link TextMeasurer} backed by bundled font tables instead of the host's fonts, so text measurement is the same on
 * every host and JDK (WP-7.4, decision 1395, docs/spec/font-metrics.md). That is all it guarantees; what whole-SVG
 * byte identity is verified for, and its known limits, are listed on {@code RenderRequest.builtInFontMetrics(boolean)}. It is selected per request with
 * {@code RenderRequest.builtInFontMetrics(true)}. Widths are additive sums of table advances with fixed rules for tabs,
 * invisible characters, a few spaces and unmapped scalars; there is no shaping, kerning or fallback to another face.
 * It never touches {@code java.awt}, also for the outlines of class spot letters and activity connector names
 * ({@link #outline}).
 *
 * <p>Stateless apart from the shared, immutable decoded resources, so the one {@link #instance()} is safe to use from
 * any number of threads.
 */
public final class BuiltInTextMeasurer implements TextMeasurer {

  /** The most code points drawn as an outline; a longer name is drawn as text (spec section 4). */
  public static final int MAX_OUTLINE_CODE_POINTS = 64;

  private static final BuiltInTextMeasurer INSTANCE = new BuiltInTextMeasurer();
  private static final Object LOCK = new Object();
  private static volatile FontMetricsData data;
  private static volatile String failure;

  private BuiltInTextMeasurer() {
  }

  /**
   * The measurer. Its resources are decoded on first use; a missing or invalid resource makes every use throw an
   * {@link IllegalStateException} (the renderer reports it as an internal error of the request).
   */
  public static BuiltInTextMeasurer instance() {
    data();
    return INSTANCE;
  }

  private static FontMetricsData data() {
    FontMetricsData d = data;
    if (d != null) {
      return d;
    }
    synchronized (LOCK) {
      if (data == null) {
        if (failure != null) {
          throw new IllegalStateException(failure);
        }
        try {
          data = FontMetricsData.load();
        } catch (IllegalStateException e) {
          failure = e.getMessage();
          throw e;
        }
      }
      return data;
    }
  }

  // ------------------------------------------------------------------------------------------------ measurement

  @Override
  public double width(String text, FontSpec font) {
    return MeasurementObserver.width(this, text, font, measureWidth(text, font));
  }

  private double measureWidth(String text, FontSpec font) {
    if (text.isEmpty()) {
      return 0;
    }
    FontMetricsData.Face face = face(font);
    return (designTenths(text, face) / (10.0 * face.unitsPerEm)) * font.size();
  }

  @Override
  public double lineHeight(FontSpec font) {
    FontMetricsData.Face f = face(font);
    return MeasurementObserver.vertical(this, font, MeasurementObserver.Metric.HEIGHT,
        scale(f.ascent - f.descender + Math.max(0, f.lineGap), f, font));
  }

  @Override
  public double ascent(FontSpec font) {
    FontMetricsData.Face f = face(font);
    return MeasurementObserver.vertical(this, font, MeasurementObserver.Metric.ASCENT, scale(f.ascent, f, font));
  }

  @Override
  public double descent(FontSpec font) {
    FontMetricsData.Face f = face(font);
    return scale(-f.descender, f, font);
  }

  private static double scale(int units, FontMetricsData.Face f, FontSpec font) {
    return ((double) units / f.unitsPerEm) * font.size();
  }

  /** The advance of a run in tenths of design units (spec section 3, rules 1 to 4 in order). */
  static long designTenths(String text, FontMetricsData.Face face) {
    long em = 10L * face.unitsPerEm;
    long total = 0;
    int n = text.length();
    for (int i = 0; i < n; i++) {
      char c = text.charAt(i);
      int cp;
      if (Character.isHighSurrogate(c) && i + 1 < n && Character.isLowSurrogate(text.charAt(i + 1))) {
        cp = Character.toCodePoint(c, text.charAt(++i));
      } else if (Character.isSurrogate(c)) {
        total += em; // a lone surrogate
        continue;
      } else {
        cp = c;
      }
      total += tenths(cp, face, em);
    }
    return total;
  }

  private static long tenths(int cp, FontMetricsData.Face face, long em) {
    if (cp == TAB || cp == '\t') {
      return 8 * 10L * face.advance(' ');
    }
    if (zeroAdvance(cp)) {
      return 0;
    }
    switch (cp) {
      case 0x2002:
        return em / 2;
      case 0x2003:
      case 0x3000:
        return em;
      case 0x2009:
        return em / 5;
      default:
        break;
    }
    int advance = face.advance(cp);
    if (advance >= 0) {
      return 10L * advance;
    }
    return combiningBlock(cp) ? 0 : em;
  }

  /** Rule 2: invisible and control characters, measured as zero whatever the face maps. */
  static boolean zeroAdvance(int cp) {
    return cp <= 0x1F
        || cp >= 0x7F && cp <= 0x9F
        || cp == 0x00AD
        || cp == 0x034F
        || cp == 0x180E
        || cp >= 0x200B && cp <= 0x200F
        || cp >= 0x202A && cp <= 0x202E
        || cp >= 0x2060 && cp <= 0x2069
        || cp == 0x20E3
        || cp >= 0xFE00 && cp <= 0xFE0F
        || cp == 0xFEFF
        || cp >= 0xE0100 && cp <= 0xE01EF;
  }

  /** Rule 4: the standard combining mark blocks; an unmapped scalar there has zero advance. */
  static boolean combiningBlock(int cp) {
    return cp >= 0x0300 && cp <= 0x036F
        || cp >= 0x1AB0 && cp <= 0x1AFF
        || cp >= 0x1DC0 && cp <= 0x1DFF
        || cp >= 0x20D0 && cp <= 0x20FF
        || cp >= 0xFE20 && cp <= 0xFE2F;
  }

  // ------------------------------------------------------------------------------------------------ face selection

  private static FontMetricsData.Face face(FontSpec font) {
    int style = (font.bold() ? 1 : 0) | (font.italic() ? 2 : 0);
    return data().face(family(font.family()), style);
  }

  /**
   * The longest family value that is scanned, in UTF-16 code units; a longer value is the default sans without being
   * read (spec section 2, decision 1405). It bounds the work per measurement whatever the (untrusted) name holds.
   */
  static final int MAX_FAMILY_CHARS = 1024;

  /**
   * The measurement family of a family name (spec section 2, decisions 1402 and 1405). A value longer than
   * {@link #MAX_FAMILY_CHARS} is the default sans. Otherwise the value is trimmed of ASCII whitespace; when one matching
   * pair of single or double quotes encloses all of it (a quoted list such as {@code 'Arial, serif, Unknown'}), the
   * tokens inside it are scanned first, so such a list keeps the meaning it had before decision 1402. Scanning splits at
   * commas; each token is trimmed, loses one matching quote pair around all of it, is trimmed again and is matched
   * without ASCII case; the first recognised token wins. When that finds nothing, the tokens of the whole value are
   * scanned the same way, so {@code "Foo", "Arial"} is Arial. Anything else is the default sans.
   *
   * <p>The scan works on index ranges of the given value and allocates nothing; it reads each of at most
   * {@link #MAX_FAMILY_CHARS} characters a bounded number of times.
   */
  static int family(CharSequence name) {
    if (name == null || name.length() > MAX_FAMILY_CHARS || FontSpec.DEFAULT_FAMILY.contentEquals(name)) {
      return FontMetricsData.DEFAULT_SANS;
    }
    int a = 0;
    int b = name.length();
    while (a < b && asciiSpace(name.charAt(a))) {
      a++;
    }
    while (b > a && asciiSpace(name.charAt(b - 1))) {
      b--;
    }
    int known = -1;
    if (b - a >= 2 && quote(name.charAt(a)) && name.charAt(b - 1) == name.charAt(a)) {
      known = list(name, a + 1, b - 1);
    }
    if (known < 0) {
      known = list(name, a, b);
    }
    return known < 0 ? FontMetricsData.DEFAULT_SANS : known;
  }

  /** The first recognised comma-separated token of {@code s[from, to)}, or -1. */
  private static int list(CharSequence s, int from, int to) {
    int start = from;
    for (int i = from; i <= to; i++) {
      if (i == to || s.charAt(i) == ',') {
        int known = token(s, start, i);
        if (known >= 0) {
          return known;
        }
        start = i + 1;
      }
    }
    return -1;
  }

  /** The family of one token {@code s[from, to)}: trimmed, one enclosing quote pair removed, trimmed again; or -1. */
  private static int token(CharSequence s, int from, int to) {
    int a = from;
    int b = to;
    while (a < b && asciiSpace(s.charAt(a))) {
      a++;
    }
    while (b > a && asciiSpace(s.charAt(b - 1))) {
      b--;
    }
    if (b - a >= 2 && quote(s.charAt(a)) && s.charAt(b - 1) == s.charAt(a)) {
      a++;
      b--;
      while (a < b && asciiSpace(s.charAt(a))) {
        a++;
      }
      while (b > a && asciiSpace(s.charAt(b - 1))) {
        b--;
      }
    }
    for (int k = 0; k < NAMES.length; k++) {
      if (asciiEqualsIgnoreCase(s, a, b, NAMES[k])) {
        return NAME_FAMILIES[k];
      }
    }
    return -1;
  }

  /** The recognised names, in lower case, and their families (spec section 2). */
  private static final String[] NAMES = {
    "sans-serif", "sansserif", "sans", "dejavu sans",
    "monospace", "monospaced", "mono", "courier", "menlo", "dejavu sans mono",
    "arial", "helvetica", "helvetica neue", "liberation sans",
    "serif", "times", "times new roman", "liberation serif",
    "courier new", "liberation mono",
  };
  private static final int[] NAME_FAMILIES = {
    FontMetricsData.DEFAULT_SANS, FontMetricsData.DEFAULT_SANS, FontMetricsData.DEFAULT_SANS,
    FontMetricsData.DEFAULT_SANS,
    FontMetricsData.MONOSPACE, FontMetricsData.MONOSPACE, FontMetricsData.MONOSPACE, FontMetricsData.MONOSPACE,
    FontMetricsData.MONOSPACE, FontMetricsData.MONOSPACE,
    FontMetricsData.ARIAL_LIKE, FontMetricsData.ARIAL_LIKE, FontMetricsData.ARIAL_LIKE, FontMetricsData.ARIAL_LIKE,
    FontMetricsData.SERIF, FontMetricsData.SERIF, FontMetricsData.SERIF, FontMetricsData.SERIF,
    FontMetricsData.COURIER_NEW, FontMetricsData.COURIER_NEW,
  };

  /** True when {@code s[from, to)} equals the lower-case {@code lower}, folding only {@code A}-{@code Z}. */
  private static boolean asciiEqualsIgnoreCase(CharSequence s, int from, int to, String lower) {
    if (to - from != lower.length()) {
      return false;
    }
    for (int i = from; i < to; i++) {
      char c = s.charAt(i);
      if (c >= 'A' && c <= 'Z') {
        c = (char) (c + ('a' - 'A'));
      }
      if (c != lower.charAt(i - from)) {
        return false;
      }
    }
    return true;
  }

  private static boolean quote(char c) {
    return c == '"' || c == '\'';
  }

  private static boolean asciiSpace(char c) {
    return c == ' ' || c == '\t' || c == '\n' || c == '\f' || c == '\r';
  }

  // ------------------------------------------------------------------------------------------------ outlines

  /**
   * True when {@code text} can be drawn by {@link #outline}: at most {@link #MAX_OUTLINE_CODE_POINTS} code points, all
   * printable ASCII (U+0020 to U+007E). Other text is drawn as ordinary centred text (spec section 4).
   */
  public static boolean outlinable(String text) {
    if (text.length() > MAX_OUTLINE_CODE_POINTS) {
      return false;
    }
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c < 0x20 || c > 0x7E) {
        return false;
      }
    }
    return true;
  }

  /**
   * The filled outline of {@code text} in the default sans regular or bold of {@code size}, its glyph box centred on
   * (cx, cy); null for an empty name or one of spaces only. Glyphs sit on an unkerned pen with the table advances; the
   * coordinates are rounded to three decimals, as the JDK outline path does. Requires {@link #outlinable}.
   */
  public PathData outline(String text, boolean bold, double size, double cx, double cy) {
    if (!outlinable(text)) {
      throw new IllegalArgumentException("not drawable as an outline: " + text.length() + " chars");
    }
    FontMetricsData d = data();
    int style = bold ? 1 : 0;
    FontMetricsData.Face face = d.face(FontMetricsData.DEFAULT_SANS, style);
    long[] pens = new long[text.length()];
    long[] box = glyphBox(text, style, pens);
    if (box == null) {
      return null;
    }
    double s = size / (2.0 * face.unitsPerEm);
    double ux = (box[0] + box[2]) / 2.0;
    double uy = (box[1] + box[3]) / 2.0;
    PathData out = new PathData();
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == ' ') {
        continue;
      }
      FontMetricsData.Glyph g = d.outline(style, c);
      long px = pens[i];
      int k = 0;
      for (int j = 0; j < g.commandCount(); j++) {
        switch (g.op(j)) {
          case 'M' -> {
            out.moveTo(x(g.coord(k), px, ux, s, cx), y(g.coord(k + 1), uy, s, cy));
            k += 2;
          }
          case 'L' -> {
            out.lineTo(x(g.coord(k), px, ux, s, cx), y(g.coord(k + 1), uy, s, cy));
            k += 2;
          }
          case 'Q' -> {
            out.quadTo(x(g.coord(k), px, ux, s, cx), y(g.coord(k + 1), uy, s, cy),
                x(g.coord(k + 2), px, ux, s, cx), y(g.coord(k + 3), uy, s, cy));
            k += 4;
          }
          default -> out.close();
        }
      }
    }
    return out;
  }

  /**
   * The width of the glyph box {@link #outline} centres for these arguments: every point of the outline lies within
   * half of it either side of the centre, up to the three-decimal rounding (decision 1412). 0 for an empty name or one
   * of spaces only. Requires {@link #outlinable}.
   */
  public double outlineWidth(String text, boolean bold, double size) {
    if (!outlinable(text)) {
      throw new IllegalArgumentException("not drawable as an outline: " + text.length() + " chars");
    }
    int style = bold ? 1 : 0;
    long[] box = glyphBox(text, style, new long[text.length()]);
    if (box == null) {
      return 0;
    }
    return (box[2] - box[0]) * size / (2.0 * data().face(FontMetricsData.DEFAULT_SANS, style).unitsPerEm);
  }

  /**
   * The union of the glyph boxes of {@code text} on an unkerned pen, in outline units, as {xMin, yMin, xMax, yMax};
   * null when no character has a glyph (spaces only). Writes each character's pen position into {@code pens}.
   */
  private long[] glyphBox(String text, int style, long[] pens) {
    FontMetricsData d = data();
    FontMetricsData.Face face = d.face(FontMetricsData.DEFAULT_SANS, style);
    long pen = 0;
    long x0 = Long.MAX_VALUE;
    long y0 = Long.MAX_VALUE;
    long x1 = Long.MIN_VALUE;
    long y1 = Long.MIN_VALUE;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      pens[i] = pen;
      if (c != ' ') {
        FontMetricsData.Glyph g = d.outline(style, c);
        x0 = Math.min(x0, pen + g.xMin);
        y0 = Math.min(y0, g.yMin);
        x1 = Math.max(x1, pen + g.xMax);
        y1 = Math.max(y1, g.yMax);
      }
      pen += 2L * face.advance(c); // outline units are doubled design units
    }
    return x0 == Long.MAX_VALUE ? null : new long[] {x0, y0, x1, y1};
  }

  private static double x(int v, long pen, double ux, double s, double cx) {
    return round(cx + ((pen + v) - ux) * s);
  }

  private static double y(int v, double uy, double s, double cy) {
    return round(cy - (v - uy) * s);
  }

  private static double round(double v) {
    return Math.round(v * 1000) / 1000.0;
  }
}
