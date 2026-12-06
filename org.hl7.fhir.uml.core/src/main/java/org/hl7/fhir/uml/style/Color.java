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
package org.hl7.fhir.uml.style;

import java.util.Locale;
import java.util.Optional;

/**
 * An sRGB colour with alpha. Parses the colour spellings found in diagram sources (named
 * colours, {@code #RGB}, {@code #RRGGBB}, {@code #RRGGBBAA}, {@code transparent}) and writes the
 * spelling the reference output uses: the short hex form when every channel pair is doubled
 * ({@code #F00}), the six digit form otherwise. Alpha is carried separately ({@link #opacity()}).
 */
public record Color(int r, int g, int b, int a) {

  /** Fully transparent; written as {@code none}. */
  public static final Color TRANSPARENT = new Color(0, 0, 0, 0);

  public Color {
    if (r < 0 || r > 255 || g < 0 || g > 255 || b < 0 || b > 255 || a < 0 || a > 255) {
      throw new IllegalArgumentException("channel out of range");
    }
  }

  public static Color rgb(int r, int g, int b) {
    return new Color(r, g, b, 255);
  }

  private static final int MAX_NAME_CHARS = 32;
  /** Maximum length of a trimmed colour token, including its optional hash. */
  static final int MAX_TOKEN_CHARS = MAX_NAME_CHARS + 1;

  /**
   * Parses a colour. The leading {@code #} is optional for names and for hex digits. Returns empty
   * for anything that is not a colour (never throws on untrusted input).
   */
  public static Optional<Color> parse(String text) {
    if (text == null) {
      return Optional.empty();
    }
    String s = text.strip();
    if (s.startsWith("#")) {
      s = s.substring(1);
    }
    if (s.isEmpty() || s.length() > MAX_NAME_CHARS) {
      return Optional.empty();
    }
    String lower = s.toLowerCase(Locale.ROOT);
    if (lower.equals("transparent")) {
      return Optional.of(TRANSPARENT);
    }
    Integer named = NamedColors.lookup(lower);
    if (named != null) {
      return Optional.of(rgb((named >> 16) & 255, (named >> 8) & 255, named & 255));
    }
    return parseHex(lower);
  }

  private static Optional<Color> parseHex(String h) {
    for (int i = 0; i < h.length(); i++) {
      if (Character.digit(h.charAt(i), 16) < 0 || h.charAt(i) > 'f') {
        return Optional.empty();
      }
    }
    switch (h.length()) {
      case 3:
        return Optional.of(
            rgb(dbl(h.charAt(0)), dbl(h.charAt(1)), dbl(h.charAt(2))));
      case 6:
        return Optional.of(rgb(pair(h, 0), pair(h, 2), pair(h, 4)));
      case 8:
        return Optional.of(new Color(pair(h, 0), pair(h, 2), pair(h, 4), pair(h, 6)));
      default:
        return Optional.empty();
    }
  }

  private static int dbl(char c) {
    int d = Character.digit(c, 16);
    return d * 17;
  }

  private static int pair(String h, int i) {
    return Integer.parseInt(h.substring(i, i + 2), 16);
  }

  public boolean isTransparent() {
    return a == 0;
  }

  /** Alpha as 0..1. */
  public double opacity() {
    return a / 255.0;
  }

  /** The SVG colour value: {@code none} when transparent, else upper-case hex, short when possible. */
  public String toSvg() {
    if (isTransparent()) {
      return "none";
    }
    if (r % 17 == 0 && g % 17 == 0 && b % 17 == 0) {
      return "#" + hex(r / 17) + hex(g / 17) + hex(b / 17);
    }
    return String.format(Locale.ROOT, "#%02X%02X%02X", r, g, b);
  }

  private static String hex(int d) {
    return Integer.toHexString(d).toUpperCase(Locale.ROOT);
  }

  @Override
  public String toString() {
    return toSvg();
  }
}
