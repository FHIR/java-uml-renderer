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

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.LineMetrics;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.hl7.fhir.uml.layout.Regex;

/**
 * {@link TextMeasurer} backed by {@code java.awt.Font} in headless mode, with fractional metrics
 * and no hinting influence, so widths are linear in font size and additive over characters.
 * Logical names map as the reference output does: {@code sans-serif} to the JDK's SansSerif,
 * {@code monospace}/{@code monospaced} to Monospaced, {@code serif} to Serif. Any other name is
 * passed to the JDK, which substitutes its default face when the font is not installed (the
 * reference output measures an unknown name like the default font).
 */
public final class JdkTextMeasurer implements TextMeasurer {

  /** A tab advances the pen by this many spaces (oracle output: 32.906 px at 13 px, a space being 4.113). */
  public static final int TAB_SPACES = 8;

  private static final FontRenderContext FRC = new FontRenderContext(null, true, true);

  private final Map<FontSpec, Font> fonts = new ConcurrentHashMap<>();
  private final Map<FontSpec, double[]> vertical = new ConcurrentHashMap<>();

  /**
   * Does not touch system properties (API-04). Font measurement needs no display; a launcher that wants to be sure
   * AWT never starts a UI toolkit sets {@code java.awt.headless} itself, as the command line does.
   */
  public JdkTextMeasurer() {
  }

  @Override
  public double width(String text, FontSpec font) {
    return MeasurementObserver.width(this, text, font, measureWidth(text, font));
  }

  private double measureWidth(String text, FontSpec font) {
    if (text.isEmpty()) {
      return 0;
    }
    // The JDK takes about a millisecond for each unpaired surrogate it lays out, so a line of them would run for
    // minutes outside every deadline (decision 1347). Each one is measured as one em, the advance the JDK gives it, and
    // taken out of the string.
    int lone = loneSurrogates(text);
    if (lone > 0) {
      return lone * font.size() + measureWidth(withoutLoneSurrogates(text), font);
    }
    String measured = withoutZeroWidth(text);
    if (measured.isEmpty()) {
      return 0;
    }
    if (measured != text) {
      text = measured;
    } else {
      double sole = soleEmFractions(text);
      if (sole >= 0) {
        return sole * font.size();
      }
    }
    if (text.indexOf(TAB) >= 0) {
      double w = 0;
      for (String part : Regex.split(text, String.valueOf(TAB), -1)) {
        w += part.isEmpty() ? 0 : awt(font).getStringBounds(part, FRC).getWidth();
      }
      return w + TAB_SPACES * awt(font).getStringBounds(" ", FRC).getWidth()
          * (text.length() - text.replace(String.valueOf(TAB), "").length());
    }
    return awt(font).getStringBounds(text, FRC).getWidth();
  }

  /** The number of surrogate chars that are not half of a valid pair. */
  static int loneSurrogates(String text) {
    int n = 0;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (Character.isHighSurrogate(c) && i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
        i++;
      } else if (Character.isSurrogate(c)) {
        n++;
      }
    }
    return n;
  }

  /** The text without its unpaired surrogates. */
  static String withoutLoneSurrogates(String text) {
    StringBuilder sb = new StringBuilder(text.length());
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (Character.isHighSurrogate(c) && i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
        sb.append(c).append(text.charAt(++i));
      } else if (!Character.isSurrogate(c)) {
        sb.append(c);
      }
    }
    return sb.toString();
  }

  /**
   * The text without the characters the oracle measures as zero (spec/text-nonlatin.md 3.2): the variation selectors,
   * the soft hyphen, the Mongolian vowel separator, the invisible operators and isolates, and the combining keycap.
   * The same string when there are none.
   */
  static String withoutZeroWidth(String text) {
    int i = 0;
    int n = text.length();
    while (i < n && !zeroWidth(text.codePointAt(i))) {
      i += Character.charCount(text.codePointAt(i));
    }
    if (i == n) {
      return text;
    }
    StringBuilder sb = new StringBuilder(n);
    sb.append(text, 0, i);
    while (i < n) {
      int cp = text.codePointAt(i);
      if (!zeroWidth(cp)) {
        sb.appendCodePoint(cp);
      }
      i += Character.charCount(cp);
    }
    return sb.toString();
  }

  private static boolean zeroWidth(int cp) {
    return cp >= 0xFE00 && cp <= 0xFE0F
        || cp == 0x00AD
        || cp == 0x180E
        || cp >= 0x2061 && cp <= 0x2069
        || cp == 0x20E3
        || cp >= 0xE0100 && cp <= 0xE01EF;
  }

  /**
   * The width in em of a run made only of en, em or thin spaces (U+2002, U+2003, U+2009), which the oracle measures
   * as 1/2, 1 and 1/5 em where the JDK gives 0; -1 for any other text.
   */
  private static double soleEmFractions(String text) {
    double w = 0;
    for (int i = 0; i < text.length(); i++) {
      switch (text.charAt(i)) {
        case '\u2002' -> w += 0.5;
        case '\u2003' -> w += 1;
        case '\u2009' -> w += 0.2;
        default -> {
          return -1;
        }
      }
    }
    return w;
  }

  @Override
  public double lineHeight(FontSpec font) {
    return MeasurementObserver.vertical(this, font, MeasurementObserver.Metric.HEIGHT, metrics(font)[0]);
  }

  @Override
  public double ascent(FontSpec font) {
    return MeasurementObserver.vertical(this, font, MeasurementObserver.Metric.ASCENT, metrics(font)[1]);
  }

  @Override
  public double descent(FontSpec font) {
    return metrics(font)[2];
  }

  private double[] metrics(FontSpec font) {
    return vertical.computeIfAbsent(
        font,
        f -> {
          LineMetrics lm = awt(f).getLineMetrics("Ag", FRC);
          return new double[] {lm.getHeight(), lm.getAscent(), lm.getDescent()};
        });
  }

  private Font awt(FontSpec spec) {
    if (fonts.size() > 512) { // input is untrusted: bound the cache
      fonts.clear();
      vertical.clear();
    }
    return fonts.computeIfAbsent(
        spec,
        s -> {
          int style = (s.bold() ? Font.BOLD : 0) | (s.italic() ? Font.ITALIC : 0);
          return new Font(logicalName(s.family()), style, 1).deriveFont((float) s.size());
        });
  }

  static String logicalName(String family) {
    switch (family.strip().toLowerCase(Locale.ROOT)) {
      case "sans-serif":
      case "sansserif":
      case "sans":
        return Font.SANS_SERIF;
      case "monospace":
      case "monospaced":
      case "mono":
        return Font.MONOSPACED;
      case "serif":
        return Font.SERIF;
      default:
        return family.strip();
    }
  }
}
