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

/**
 * Where an edge asks its target to be placed relative to its source. The words are in the drawing's own frame for a
 * top-to-bottom layout; in a left-to-right layout they turn by a quarter: {@code UP} is an earlier rank (to the left),
 * {@code DOWN} a later rank, {@code LEFT} the same rank above, {@code RIGHT} the same rank below (graph-layout.md 4.2).
 */
public enum Hint {
  /** No hint: the target is {@code minLength} ranks after the source (same rank when it is 0). */
  NONE,
  /** The target is at least {@code max(1, minLength)} ranks before the source. */
  UP,
  /** The target is at least {@code max(1, minLength)} ranks after the source. */
  DOWN,
  /** The target is on the source's rank, immediately before it. */
  LEFT,
  /** The target is on the source's rank, immediately after it. */
  RIGHT,
  /** Keep two items on one rank without forcing them to be adjacent. */
  SAME_RANK
}
