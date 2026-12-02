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

import java.util.Optional;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.Fill;
import org.hl7.fhir.uml.style.StyleResolver;

/**
 * The document-level skinparams every family honours, resolved once.
 *
 * @param fixedDimensions false for {@code skinparam svgDimensionStyle false}: the root then carries
 *     only a {@code viewBox}
 * @param topUrl prefix for relative link targets ({@code skinparam topurl}), empty when unset
 * @param background the page background; {@link Paint#NONE} for {@code transparent}; a gradient
 *     background is flattened to its first colour
 * @param backgroundIsDefault true when the background is the default white (the writer then omits
 *     it in responsive mode, as the oracle does)
 */
public record CommonSettings(boolean fixedDimensions, String topUrl, Paint background,
    boolean backgroundIsDefault) {

  /** Reads the settings from a resolver that includes the default look. */
  public static CommonSettings from(StyleResolver style) {
    boolean fixed = style.bool("svgdimensionstyle", org.hl7.fhir.uml.style.Selector.NONE, true);
    String top = style.string("topurl").map(String::strip).orElse("");
    Optional<String> raw = style.string("backgroundcolor");
    Paint bg = Paint.WHITE;
    boolean dflt = true;
    if (raw.isPresent()) {
      Optional<Color> c = Fill.parse(raw.get()).map(Fill::primary);
      if (c.isPresent()) {
        bg = c.get().isTransparent() ? Paint.NONE : Paint.orElse(c.get().toSvg(), Paint.WHITE);
        dflt = bg.equals(Paint.WHITE);
      }
    }
    return new CommonSettings(fixed, top, bg, dflt);
  }

  /** Settings with no skinparams set. */
  public static CommonSettings defaults() {
    return new CommonSettings(true, "", Paint.WHITE, true);
  }
}
