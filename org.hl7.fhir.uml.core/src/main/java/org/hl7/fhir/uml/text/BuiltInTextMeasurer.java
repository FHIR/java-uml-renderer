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
 * {@link TextMeasurer} backed by bundled font tables instead of the host's fonts, so the same request gives the same
 * SVG bytes on every host (WP-7.4, decision 1395, docs/spec/font-metrics.md). It is selected per request with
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
    if (text.isEmpty()) {
      return 0;
    }
    FontMetricsData.Face face = face(font);
    return (designTenths(text, face) / (10.0 * face.unitsPerEm)) * font.size();
  }

  @Override
  public double lineHeight(FontSpec font) {
    FontMetricsData.Face f = face(font);
    return scale(f.ascent - f.descender + Math.max(0, f.lineGap), f, font);
  }

  @Override
  public double ascent(FontSpec font) {
    FontMetricsData.Face f = face(font);
    return scale(f.ascent, f, font);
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
   * The measurement family of a family name (spec section 2): ASCII whitespace trimmed, one enclosing quote pair
   * removed, matched without ASCII case; for a comma-separated list, the first recognised name. Anything else is the
   * default sans.
   */
  static int family(String name) {
    if (name == null || name.equals(FontSpec.DEFAULT_FAMILY)) {
      return FontMetricsData.DEFAULT_SANS;
    }
    String v = unquote(trim(name));
    int known = known(v);
    if (known >= 0) {
      return known;
    }
    if (v.indexOf(',') >= 0) {
      for (String token : v.split(",", -1)) {
        known = known(unquote(trim(token)));
        if (known >= 0) {
          return known;
        }
      }
    }
    return FontMetricsData.DEFAULT_SANS;
  }

  private static int known(String name) {
    switch (asciiLower(name)) {
      case "sans-serif":
      case "sansserif":
      case "sans":
      case "dejavu sans":
        return FontMetricsData.DEFAULT_SANS;
      case "monospace":
      case "monospaced":
      case "mono":
      case "courier":
      case "menlo":
      case "dejavu sans mono":
        return FontMetricsData.MONOSPACE;
      case "arial":
      case "helvetica":
      case "helvetica neue":
      case "liberation sans":
        return FontMetricsData.ARIAL_LIKE;
      case "serif":
      case "times":
      case "times new roman":
      case "liberation serif":
        return FontMetricsData.SERIF;
      case "courier new":
      case "liberation mono":
        return FontMetricsData.COURIER_NEW;
      default:
        return -1;
    }
  }

  private static boolean asciiSpace(char c) {
    return c == ' ' || c == '\t' || c == '\n' || c == '\f' || c == '\r';
  }

  private static String trim(String s) {
    int a = 0;
    int b = s.length();
    while (a < b && asciiSpace(s.charAt(a))) {
      a++;
    }
    while (b > a && asciiSpace(s.charAt(b - 1))) {
      b--;
    }
    return s.substring(a, b);
  }

  /** The value without one matching pair of single or double quotes around all of it, then trimmed again. */
  private static String unquote(String s) {
    if (s.length() >= 2) {
      char q = s.charAt(0);
      if ((q == '"' || q == '\'') && s.charAt(s.length() - 1) == q) {
        return trim(s.substring(1, s.length() - 1));
      }
    }
    return s;
  }

  private static String asciiLower(String s) {
    char[] c = null;
    for (int i = 0; i < s.length(); i++) {
      char ch = s.charAt(i);
      if (ch >= 'A' && ch <= 'Z') {
        if (c == null) {
          c = s.toCharArray();
        }
        c[i] = (char) (ch + ('a' - 'A'));
      }
    }
    return c == null ? s : new String(c);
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
    if (x0 == Long.MAX_VALUE) {
      return null;
    }
    double s = size / (2.0 * face.unitsPerEm);
    double ux = (x0 + x1) / 2.0;
    double uy = (y0 + y1) / 2.0;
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
