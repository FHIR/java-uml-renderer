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

import java.time.Duration;

/**
 * The rank model of the layered engine for callers that place boxes on a grid themselves (the legacy activity
 * arrows): constraints {@code tail -> head} of a minimum length, one depth-first search over all of them to break the
 * cycles (graph-layout.md 20.1, R-D1), then the least total length (16.1).
 */
public final class LinkRanks {

  private LinkRanks() {
  }

  /**
   * Ranks {@code n} items, numbered in creation order, under the constraints in statement order. Parallel constraints
   * collapse to the longest. Returns a rank per item (not normalised).
   */
  public static int[] rank(int n, int[] tail, int[] head, int[] length) {
    return rank(n, tail, head, length, Duration.ofSeconds(5));
  }

  /**
   * As {@link #rank(int, int[], int[], int[])}, within {@code budget} (the caller's remaining layout time; decision
   * 1367). When the budget runs out the ranks are feasible but may not be the least total length.
   */
  public static int[] rank(int n, int[] tail, int[] head, int[] length, Duration budget) {
    return Ranking.compute(n, tail, head, length, new Deadline(budget == null ? Duration.ofSeconds(5) : budget)).rank;
  }
}
