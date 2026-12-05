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
package org.hl7.fhir.uml.sequence;

import java.util.List;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.Guillemets;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.LayoutOptions;
import org.hl7.fhir.uml.text.RichText;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/** Text helpers of the sequence engine: label, block and plain-text layout on a {@link TextMeasurer}. */
final class SeqText {

  private final TextMeasurer m;

  SeqText(TextMeasurer measurer) {
    this.m = measurer;
  }

  TextMeasurer measurer() {
    return m;
  }

  double lineHeight(FontSpec f) {
    return m.lineHeight(f);
  }

  double width(String s, FontSpec f) {
    return m.width(s, f);
  }

  /** Stand-in for the empty last line of a label; drawn as a single space. */
  static final String BLANK_LINE = "\u200B";

  /** Stand-in for an empty line of a note; drawn as one non-breaking space without a text length. */
  static final String NOTE_BLANK = "\u2063";
  /** A tabs-only note row reserves its text width but draws no text. */
  static final String NOTE_TABS = "\u2063\u2063";

  /** Inline-only layout (labels). */
  TextLayout label(String raw, FontSpec font, Align align, double wrap) {
    String src = raw == null ? "" : Guillemets.apply(raw);
    if (src.endsWith("\\n") && !src.endsWith("\\\\n")) {
      src += BLANK_LINE; // a label ending in a line break keeps its empty last line (written as one space)
    }
    RichText rt = CreoleParser.parseLabel(src);
    return TextBlockLayout.layout(rt, m, LayoutOptions.of(font, align).withWrapWidth(wrap));
  }

  /** Block layout (notes, refs, bodies: lists, tables and rules are interpreted). */
  TextLayout block(String raw, FontSpec font, Align align, double wrap) {
    RichText rt = CreoleParser.parse(raw == null ? "" : Guillemets.apply(raw));
    return TextBlockLayout.layout(rt, m, LayoutOptions.of(font, align).withWrapWidth(wrap));
  }

  TextLayout block(List<String> lines, FontSpec font, Align align, double wrap) {
    return block(String.join("\n", lines), font, align, wrap);
  }

  /** Baseline of the first text, relative to the block top (0 when empty). */
  static double firstBaseline(TextLayout l) {
    double b = Double.NaN;
    for (TextLayout.Text t : l.texts()) {
      if (Double.isNaN(b) || t.baseline() < b) {
        b = t.baseline();
      }
    }
    return Double.isNaN(b) ? 0 : b;
  }

  /** Baseline of the last text, relative to the block top. */
  static double lastBaseline(TextLayout l) {
    double b = 0;
    for (TextLayout.Text t : l.texts()) {
      b = Math.max(b, t.baseline());
    }
    return b;
  }

  /**
   * How far a number written beside a label rises when the label holds a sprite taller than a text line: the number
   * is centred on the taller line (corpus HL7Austria patient_journey_overview).
   */
  static double spriteRise(TextLayout l, double textLineHeight) {
    double tallest = 0;
    for (TextLayout.Text t : l.texts()) {
      if (t.style() != null && t.style().icon() != null && t.style().icon().isSprite()) {
        tallest = Math.max(tallest, t.style().icon().sprite().height() * t.font().size() / 13 * t.style().icon().scale());
      }
    }
    return Math.max(0, tallest - textLineHeight) / 2;
  }
}
