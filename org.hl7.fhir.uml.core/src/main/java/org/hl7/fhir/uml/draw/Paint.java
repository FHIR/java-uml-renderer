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
package org.hl7.fhir.uml.draw;

import java.util.Locale;

/**
 * A colour or "no paint". Only {@code none} and {@code #rgb} / {@code #rrggbb} are representable, so a
 * value can never carry markup, a {@code url(...)} reference or a style-attribute injection.
 */
public final class Paint {

  /** No paint ({@code none}). */
  public static final Paint NONE = new Paint("none");
  /** Black, {@code #000}. */
  public static final Paint BLACK = new Paint("#000");
  /** White, {@code #FFF}. */
  public static final Paint WHITE = new Paint("#FFF");

  private final String text;
  private final Paint to;
  private final char direction;
  private final double opacity;

  private Paint(String text) {
    this.text = text;
    this.to = null;
    this.direction = 0;
    this.opacity = 1;
  }

  private Paint(Paint from, Paint to, char direction) {
    this.text = from.text;
    this.to = to;
    this.direction = direction;
    this.opacity = from.opacity;
  }

  private Paint(Paint plain, double opacity) {
    this.text = plain.text;
    this.to = null;
    this.direction = 0;
    this.opacity = opacity;
  }

  /** The same colour with an alpha (0 to 1) that fills write as {@code fill-opacity}; 1 or more gives the colour. */
  public Paint withOpacity(double alpha) {
    if (isNone() || isGradient() || alpha >= 1) {
      return this;
    }
    return new Paint(this, Math.max(0, alpha));
  }

  /**
   * This colour as a stroke colour that carries its alpha as an eighth hex digit pair ({@code #RRGGBBAA}), the way the
   * oracle writes a translucent outline; the colour itself when opaque or not a plain {@code #rrggbb}.
   */
  public Paint withAlphaInText() {
    if (opacity >= 1 || isNone() || isGradient() || text.length() != 7 && text.length() != 4) {
      return this;
    }
    String full = text.length() == 4
        ? "#" + text.charAt(1) + text.charAt(1) + text.charAt(2) + text.charAt(2) + text.charAt(3) + text.charAt(3)
        : text;
    return new Paint(full + String.format(Locale.ROOT, "%02X", Math.round(opacity * 255)));
  }

  /** Alpha of a fill in this paint, 1 when opaque. */
  public double opacity() {
    return opacity;
  }

  /**
   * A two-colour linear gradient. {@code direction} is the author's separator: {@code -} top to bottom, {@code |}
   * left to right, {@code /} bottom-left to top-right, backslash top-left to bottom-right. Where a plain colour is
   * needed ({@link #text()}) a gradient reads as its first colour; only fills draw the gradient.
   */
  public static Paint gradient(Paint from, Paint to, char direction) {
    if (from == null || to == null || from.isNone() || to.isNone() || from.isGradient() || to.isGradient()) {
      throw new IllegalArgumentException("a gradient needs two plain colours");
    }
    return new Paint(from, to, direction);
  }

  /** True for a gradient paint. */
  public boolean isGradient() {
    return to != null;
  }

  /** The second colour of a gradient, else null. */
  public Paint gradientTo() {
    return to;
  }

  /** The gradient direction character, or 0. */
  public char gradientDirection() {
    return direction;
  }

  /**
   * Parses {@code none}, {@code #rgb} or {@code #rrggbb} (any case). The result is upper-case, and the
   * six digit form is shortened when each pair repeats ({@code #FFAA00} gives {@code #FA0}).
   *
   * @throws IllegalArgumentException if the text is anything else
   */
  public static Paint of(String value) {
    Paint p = parse(value);
    if (p == null) {
      throw new IllegalArgumentException("not a supported colour");
    }
    return p;
  }

  /** As {@link #of}, but returns {@code fallback} instead of throwing. */
  public static Paint orElse(String value, Paint fallback) {
    Paint p = parse(value);
    return p == null ? fallback : p;
  }

  private static Paint parse(String value) {
    if (value == null) {
      return null;
    }
    String v = value.trim().toLowerCase(Locale.ROOT);
    if (v.equals("none")) {
      return NONE;
    }
    if (v.length() != 4 && v.length() != 7 || v.charAt(0) != '#') {
      return null;
    }
    for (int i = 1; i < v.length(); i++) {
      char c = v.charAt(i);
      if (!(c >= '0' && c <= '9' || c >= 'a' && c <= 'f')) {
        return null;
      }
    }
    if (v.length() == 7 && v.charAt(1) == v.charAt(2) && v.charAt(3) == v.charAt(4)
        && v.charAt(5) == v.charAt(6)) {
      v = "#" + v.charAt(1) + v.charAt(3) + v.charAt(5);
    }
    return new Paint(v.toUpperCase(Locale.ROOT));
  }

  /** True for {@link #NONE}. */
  public boolean isNone() {
    return text.equals("none");
  }

  /** The SVG text of the paint. */
  public String text() {
    return text;
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof Paint p && p.text.equals(text) && java.util.Objects.equals(p.to, to)
        && p.direction == direction && p.opacity == opacity;
  }

  @Override
  public int hashCode() {
    return text.hashCode() * 31 + (to == null ? 0 : to.hashCode());
  }

  @Override
  public String toString() {
    return text;
  }
}
