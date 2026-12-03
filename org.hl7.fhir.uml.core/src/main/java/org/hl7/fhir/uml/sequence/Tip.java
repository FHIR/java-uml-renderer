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

import java.util.Objects;

/** What is drawn at one end of a message: a head and an optional marker ({@code x} lost, {@code o} circle). */
public record Tip(Head head, Marker marker) {

  /** The marker at an end. */
  public enum Marker {
    NONE, CROSS, CIRCLE
  }

  /** Nothing at all. */
  public static final Tip NONE = new Tip(Head.NONE, Marker.NONE);

  public Tip {
    Objects.requireNonNull(head, "head");
    Objects.requireNonNull(marker, "marker");
  }

  /** True if there is neither a head nor a marker. */
  public boolean isNone() {
    return head == Head.NONE && marker == Marker.NONE;
  }
}
