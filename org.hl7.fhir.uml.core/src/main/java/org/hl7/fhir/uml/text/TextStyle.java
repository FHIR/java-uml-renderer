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

import org.hl7.fhir.uml.style.Color;

/**
 * Character-level formatting of a run. Null fields mean "inherit from the surrounding font".
 *
 * @param color text colour, or null for the role's colour
 * @param background {@code <back:...>} colour, or null
 * @param size absolute font size in px from {@code <size:n>}, a negative value for "base size plus its magnitude"
 *     (headings), or null
 * @param family font family from {@code <font:name>}; monospace text sets {@code mono} instead
 * @param link hyperlink target, or null
 */
public record TextStyle(
    boolean bold,
    boolean italic,
    boolean underline,
    boolean strike,
    boolean wave,
    boolean mono,
    Color color,
    Color background,
    Double size,
    String family,
    Link link,
    Icon icon) {

  public static final TextStyle PLAIN =
      new TextStyle(false, false, false, false, false, false, null, null, null, null, null, null);

  /** A hyperlink: {@code [[url{tooltip} label]]}. Tooltip is null when absent. */
  public record Link(String url, String tooltip) {}

  /**
   * An inline picture: an Open Iconic icon written {@code <&name>} or {@code <&name*N>} ({@code scale} is the
   * multiplier N, {@code sprite} null), or a sprite written {@code <$name>} with its options ({@code sprite} is the
   * defined sprite, {@code scale} its {@code scale} option, {@code color} the resolved colour option or null). A run
   * whose style holds an icon has empty text and draws the icon (decisions 1314, 1315).
   */
  public record Icon(String name, double scale, Sprite sprite, String color) {
    public Icon(String name, double scale) {
      this(name, scale, null, null);
    }

    /** Whether this is a sprite rather than an Open Iconic icon. */
    public boolean isSprite() {
      return sprite != null;
    }

    /** Whether it can be drawn: a sprite always, an icon when its name is one of the bundled icons. */
    public boolean known() {
      return sprite != null || OpenIconic.has(name);
    }
  }

  public TextStyle withBold(boolean v) {
    return new TextStyle(v, italic, underline, strike, wave, mono, color, background, size, family, link, icon);
  }

  public TextStyle withItalic(boolean v) {
    return new TextStyle(bold, v, underline, strike, wave, mono, color, background, size, family, link, icon);
  }

  public TextStyle withUnderline(boolean v) {
    return new TextStyle(bold, italic, v, strike, wave, mono, color, background, size, family, link, icon);
  }

  public TextStyle withStrike(boolean v) {
    return new TextStyle(bold, italic, underline, v, wave, mono, color, background, size, family, link, icon);
  }

  public TextStyle withWave(boolean v) {
    return new TextStyle(bold, italic, underline, strike, v, mono, color, background, size, family, link, icon);
  }

  public TextStyle withMono(boolean v) {
    return new TextStyle(bold, italic, underline, strike, wave, v, color, background, size, family, link, icon);
  }

  public TextStyle withColor(Color v) {
    return new TextStyle(bold, italic, underline, strike, wave, mono, v, background, size, family, link, icon);
  }

  public TextStyle withBackground(Color v) {
    return new TextStyle(bold, italic, underline, strike, wave, mono, color, v, size, family, link, icon);
  }

  public TextStyle withSize(Double v) {
    return new TextStyle(bold, italic, underline, strike, wave, mono, color, background, v, family, link, icon);
  }

  public TextStyle withFamily(String v) {
    return new TextStyle(bold, italic, underline, strike, wave, mono, color, background, size, v, link, icon);
  }

  public TextStyle withLink(Link v) {
    return new TextStyle(bold, italic, underline, strike, wave, mono, color, background, size, family, v, icon);
  }

  public TextStyle withIcon(Icon v) {
    return new TextStyle(bold, italic, underline, strike, wave, mono, color, background, size, family, link, v);
  }

  /** The font to measure and draw this run with, given the role's base font. */
  public FontSpec apply(FontSpec base) {
    FontSpec f = base;
    if (mono) {
      f = f.withFamily("monospace");
    } else if (family != null) {
      f = f.withFamily(family);
    }
    if (size != null && size > 0 && size <= 10000) {
      f = f.withSize(size);
    } else if (size != null && size < 0 && size >= -100) {
      f = f.withSize(base.size() - size); // a heading: the base size plus the magnitude
    }
    if (bold) {
      f = f.withBold(true);
    }
    if (italic) {
      f = f.withItalic(true);
    }
    return f;
  }
}
