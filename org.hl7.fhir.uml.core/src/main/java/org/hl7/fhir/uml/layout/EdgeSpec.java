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
package org.hl7.fhir.uml.layout;

import java.util.Objects;

/**
 * An edge from {@code from} to {@code to}. Either end may name a node or a cluster.
 *
 * <ul>
 *   <li>{@code minLength}: ranks between source and target; 0 asks for the same rank with the target immediately
 *       after the source (a one-dash arrow), 1 the next rank (two dashes), and so on (graph-layout.md section 3).
 *       Values below 0 read as 0.
 *   <li>{@code hint}: a direction hint (section 4); {@code LEFT}/{@code RIGHT} ignore {@code minLength}.
 *   <li>{@code hidden}: the edge constrains the layout like a visible one but gets no path (section 5).
 *   <li>{@code label}, {@code tailLabel}, {@code headLabel}: label sizes, or {@code null} for none. The middle label
 *       widens the rank gap; end labels do not.
 *   <li>{@code noteLabel}: the middle label is a note sitting on the link: its box may reach beyond the top margin
 *       and the canvas keeps only 7 units to its right (graph-layout.md 17.7).
 *   <li>{@code tailInset}, {@code headInset}: how far the path stops short of the outline at each end, to leave room
 *       for an arrowhead or decoration; the outline points themselves are reported separately.
 *   <li>{@code flatFanInsets}: optional tail and head insets (width and height) for flat parallel links.
 * </ul>
 */
public record EdgeSpec(
    String id,
    String from,
    String to,
    int minLength,
    Hint hint,
    boolean hidden,
    Size label,
    Size tailLabel,
    Size headLabel,
    double tailInset,
    double headInset,
    boolean noteLabel,
    Size flatFanInsets) {

  public EdgeSpec(String id, String from, String to, int minLength, Hint hint, boolean hidden, Size label,
      Size tailLabel, Size headLabel, double tailInset, double headInset, boolean noteLabel) {
    this(id, from, to, minLength, hint, hidden, label, tailLabel, headLabel, tailInset, headInset, noteLabel, null);
  }

  public EdgeSpec(String id, String from, String to, int minLength, Hint hint, boolean hidden, Size label,
      Size tailLabel, Size headLabel, double tailInset, double headInset) {
    this(id, from, to, minLength, hint, hidden, label, tailLabel, headLabel, tailInset, headInset, false);
  }

  public EdgeSpec {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(from, "from");
    Objects.requireNonNull(to, "to");
    minLength = Math.max(0, minLength);
    hint = hint == null ? Hint.NONE : hint;
    tailInset = Size.clean(tailInset);
    headInset = Size.clean(headInset);
  }

  /** A visible edge to the next rank, without labels or hint. */
  public static EdgeSpec of(String id, String from, String to) {
    return new EdgeSpec(id, from, to, 1, Hint.NONE, false, null, null, null, 0, 0);
  }

  public EdgeSpec withMinLength(int n) {
    return new EdgeSpec(id, from, to, n, hint, hidden, label, tailLabel, headLabel, tailInset, headInset, noteLabel,
        flatFanInsets);
  }

  public EdgeSpec withHint(Hint h) {
    return new EdgeSpec(id, from, to, minLength, h, hidden, label, tailLabel, headLabel, tailInset, headInset, noteLabel,
        flatFanInsets);
  }

  public EdgeSpec withHidden(boolean h) {
    return new EdgeSpec(id, from, to, minLength, hint, h, label, tailLabel, headLabel, tailInset, headInset, noteLabel,
        flatFanInsets);
  }

  public EdgeSpec withLabel(Size s) {
    return new EdgeSpec(id, from, to, minLength, hint, hidden, s, tailLabel, headLabel, tailInset, headInset, noteLabel,
        flatFanInsets);
  }

  public EdgeSpec withEndLabels(Size tail, Size head) {
    return new EdgeSpec(id, from, to, minLength, hint, hidden, label, tail, head, tailInset, headInset, noteLabel,
        flatFanInsets);
  }

  public EdgeSpec withInsets(double tail, double head) {
    return new EdgeSpec(id, from, to, minLength, hint, hidden, label, tailLabel, headLabel, tail, head, noteLabel,
        flatFanInsets);
  }

  public EdgeSpec withNoteLabel(boolean v) {
    return new EdgeSpec(id, from, to, minLength, hint, hidden, label, tailLabel, headLabel, tailInset, headInset, v,
        flatFanInsets);
  }

  public EdgeSpec withFlatFanInsets(double tail, double head) {
    return new EdgeSpec(id, from, to, minLength, hint, hidden, label, tailLabel, headLabel, tailInset, headInset,
        noteLabel, new Size(tail, head));
  }
}
