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
package org.hl7.fhir.uml.graph;

import org.hl7.fhir.uml.Limits;

/**
 * What the ids a class or object parse adds may cost (decisions 1400, 1411), counted before they are indexed.
 *
 * <ul>
 * <li>Their characters add up to at most {@link Limits#maxExpandedChars()}: an id holds the ids of its packages, so a
 * long package name with many elements in it would otherwise make the ids grow with the square of the text.</li>
 * <li>Their parts, the dot-separated segments ({@code a.b.C} has three, {@code a..b} three, {@code .} two), add up to
 * at most {@link #maxParts(Limits)}: {@code maxExpandedChars / 8}, 512 Ki with the default limits. The indexes keep one
 * entry for each part of each id ({@link QualifiedIds} one for the id, {@link DottedTails} a node and a membership for
 * each dot), so their memory follows the parts, not the characters: millions of one-character parts fit in the
 * character limit. The bound keeps the indexes to a few tens of megabytes whatever the text.</li>
 * </ul>
 *
 * <p>Both counts only grow: an id removed and added again is counted again, so the indexes' nodes, which stay, are
 * bounded too.
 */
public final class NameBudget {

  /** How many characters of the expanded text limit one id part stands for. */
  static final int CHARS_PER_PART = 8;

  private final int maxChars;
  private final int maxParts;
  private long chars;
  private long parts;

  /** A budget of {@code limits}' size. */
  public NameBudget(Limits limits) {
    this.maxChars = limits.maxExpandedChars();
    this.maxParts = maxParts(limits);
  }

  /** The most id parts one diagram's ids may have in all: {@code maxExpandedChars / 8}, at least 1. */
  public static int maxParts(Limits limits) {
    return Math.max(1, limits.maxExpandedChars() / CHARS_PER_PART);
  }

  /** The dot-separated parts of {@code id}: one more than its dots. */
  public static int parts(String id) {
    int n = 1;
    for (int p = id.indexOf('.'); p >= 0; p = id.indexOf('.', p + 1)) {
      n++;
    }
    return n;
  }

  /**
   * Counts a new id, before it is indexed: null when the ids so far are within the budget, else the error message (the
   * caller reports it at the element's line as a size-limit failure).
   */
  public String add(String id) {
    chars += id.length();
    if (chars > maxChars) {
      return "The names in the diagram add up to more than " + maxChars + " characters";
    }
    parts += parts(id);
    if (parts > maxParts) {
      return "The names in the diagram have more than " + maxParts + " dot-separated parts";
    }
    return null;
  }

  /** The parts counted so far. */
  public long parts() {
    return parts;
  }
}
