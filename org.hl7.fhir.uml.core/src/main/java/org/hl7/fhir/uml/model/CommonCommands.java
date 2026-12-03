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
package org.hl7.fhir.uml.model;

import java.util.List;
import java.util.Locale;

/**
 * The commands every diagram family accepts: {@code title}, {@code header}, {@code footer},
 * {@code caption}, {@code legend}, {@code scale} and {@code hide}/{@code show}. Immutable; built by
 * {@link CommonCommandParser}. Each furniture field is null when the diagram does not set it.
 */
public record CommonCommands(
    FurnitureText title,
    FurnitureText header,
    FurnitureText footer,
    FurnitureText caption,
    Legend legend,
    ScaleSpec scale,
    List<Visibility> visibilities) {

  /** No commands at all. */
  public static final CommonCommands NONE =
      new CommonCommands(null, null, null, null, null, null, List.of());

  public CommonCommands {
    visibilities = List.copyOf(visibilities);
  }

  /**
   * These commands with the scale of a theme added when the document sets none: a theme that scales ({@code spacelab})
   * is a {@code scale} of its factor written at the top of the diagram (decision 1100).
   */
  public CommonCommands withThemeScale(org.hl7.fhir.uml.style.Theme theme) {
    if (theme == null || !theme.scales() || scale != null) {
      return this;
    }
    return new CommonCommands(title, header, footer, caption, legend,
        new ScaleSpec(ScaleSpec.Kind.FACTOR, false, theme.scale(), 0), visibilities);
  }

  /** Horizontal placement of furniture. */
  public enum HAlign {
    LEFT,
    CENTER,
    RIGHT
  }

  /** Vertical placement of the legend. */
  public enum VAlign {
    TOP,
    BOTTOM
  }

  /**
   * A furniture text. {@code text} holds Creole source, lines separated by a real newline (a block
   * form) or containing the two characters backslash-n (a one-line form); {@code align} is null for
   * "the default for this kind"; {@code sourceLine} is the expanded-line number of the statement.
   */
  public record FurnitureText(String text, HAlign align, int sourceLine) {}

  /** The legend: its text, vertical and horizontal placement (defaults bottom, centre). */
  public record Legend(String text, VAlign vertical, HAlign horizontal, int sourceLine) {}

  /** One {@code hide}/{@code show} statement; {@code target} is lower-case with single spaces. */
  public record Visibility(boolean shown, String target) {}

  /**
   * True when the last statement naming {@code target} was {@code hide}. {@code target} is matched
   * case-insensitively, as written after the keyword (for example {@code footbox} or
   * {@code empty members}).
   */
  public boolean isHidden(String target) {
    String t = target.toLowerCase(Locale.ROOT).strip();
    boolean hidden = false;
    for (Visibility v : visibilities) {
      if (v.target().equals(t)) {
        hidden = !v.shown();
      }
    }
    return hidden;
  }

  /** True when the last statement naming {@code target} was {@code show}. */
  public boolean isExplicitlyShown(String target) {
    String t = target.toLowerCase(Locale.ROOT).strip();
    boolean shown = false;
    for (Visibility v : visibilities) {
      if (v.target().equals(t)) {
        shown = v.shown();
      }
    }
    return shown;
  }
}
