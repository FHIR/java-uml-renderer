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
package org.hl7.fhir.uml;

import java.time.Duration;
import java.util.Objects;

/**
 * Resource limits that bound the work done for untrusted input. Exceeding a limit is an error issue, never an
 * exception or an unbounded computation. Immutable; use the {@code with...} methods to change a value.
 */
public final class Limits {

  private static final Limits DEFAULTS = new Limits(1 << 20, 100_000, 20, 20_000, Duration.ofSeconds(30), 100,
      32 << 20, 64, 1_000_000, 4 << 20, 4 << 20);

  private final int maxSourceChars;
  private final int maxExpandedLines;
  private final int maxIncludeDepth;
  private final int maxElements;
  private final Duration layoutBudget;
  private final int maxNestingDepth;
  private final int maxOutputChars;
  private final int maxMacroDepth;
  private final int maxMacroSteps;
  private final int maxExpandedChars;
  private final int maxIdChars;

  private Limits(int maxSourceChars, int maxExpandedLines, int maxIncludeDepth, int maxElements,
      Duration layoutBudget, int maxNestingDepth, int maxOutputChars, int maxMacroDepth, int maxMacroSteps,
      int maxExpandedChars, int maxIdChars) {
    this.maxSourceChars = positive(maxSourceChars, "maxSourceChars");
    this.maxExpandedLines = positive(maxExpandedLines, "maxExpandedLines");
    this.maxIncludeDepth = positive(maxIncludeDepth, "maxIncludeDepth");
    this.maxElements = positive(maxElements, "maxElements");
    this.layoutBudget = Objects.requireNonNull(layoutBudget, "layoutBudget");
    this.maxNestingDepth = positive(maxNestingDepth, "maxNestingDepth");
    this.maxOutputChars = positive(maxOutputChars, "maxOutputChars");
    this.maxMacroDepth = positive(maxMacroDepth, "maxMacroDepth");
    this.maxMacroSteps = positive(maxMacroSteps, "maxMacroSteps");
    this.maxExpandedChars = positive(maxExpandedChars, "maxExpandedChars");
    this.maxIdChars = positive(maxIdChars, "maxIdChars");
    if (layoutBudget.isNegative() || layoutBudget.isZero()) {
      throw new IllegalArgumentException("layoutBudget must be positive");
    }
  }

  private static int positive(int v, String name) {
    if (v <= 0) {
      throw new IllegalArgumentException(name + " must be positive");
    }
    return v;
  }

  /**
   * The defaults: 1 Mi characters of source, 100,000 expanded lines, includes nested at most 20 deep (the publisher's
   * limit), 20,000 diagram elements, 30 seconds of layout, 4 Mi characters of a block after includes and macros, and
   * 4 Mi characters of class and object ids in one diagram.
   */
  public static Limits defaults() {
    return DEFAULTS;
  }

  /** Longest source text accepted, in characters (the diagram file and each included file). */
  public int maxSourceChars() {
    return maxSourceChars;
  }

  /** Most lines a diagram may have after includes are expanded. */
  public int maxExpandedLines() {
    return maxExpandedLines;
  }

  /** How many files may be nested: an include at this depth or deeper is refused. */
  public int maxIncludeDepth() {
    return maxIncludeDepth;
  }

  /** Most elements in one diagram. In JSON and YAML this counts each source value, including the root. */
  public int maxElements() {
    return maxElements;
  }

  /** Wall-clock budget for laying out one diagram. */
  public Duration layoutBudget() {
    return layoutBudget;
  }

  /**
   * Deepest nesting of diagram structures. Mindmap and WBS roots and top-level JSON and YAML collections count
   * as level one, and data scalars add no level. Data readers also have lower stack-safety ceilings when this
   * setting is raised above them.
   */
  public int maxNestingDepth() {
    return maxNestingDepth;
  }

  /** Most characters in one complete SVG image, including furniture and banners. */
  public int maxOutputChars() {
    return maxOutputChars;
  }

  /**
   * How many procedure and function calls may be nested (a macro that calls itself without end stops here with an
   * error).
   */
  public int maxMacroDepth() {
    return maxMacroDepth;
  }

  /**
   * Most steps (directives run, expressions evaluated, macro calls made, and one for every 128 characters copied or
   * scanned) the preprocessor takes for one whole source file, all its diagram blocks together: the bound on run time
   * of macro code, which has no loops but can call itself many times. The layout budget is checked while the macros
   * run, too.
   */
  public int maxMacroSteps() {
    return maxMacroSteps;
  }

  /**
   * Most characters one diagram block may have in all, after includes and macros are expanded (the lines are bounded
   * separately, so many long lines cannot add up to more memory than this).
   */
  public int maxExpandedChars() {
    return maxExpandedChars;
  }

  /**
   * Most characters the class and object ids of one diagram may have in all. An id holds the ids of its packages, so a
   * long package name with many elements in it makes the ids grow faster than the text; the ids' dot-separated parts
   * are bounded too, at one for every 8 of these characters (decisions 1400, 1411, 1416).
   */
  public int maxIdChars() {
    return maxIdChars;
  }

  public Limits withMaxSourceChars(int v) {
    return new Limits(v, maxExpandedLines, maxIncludeDepth, maxElements, layoutBudget, maxNestingDepth,
        maxOutputChars, maxMacroDepth, maxMacroSteps, maxExpandedChars, maxIdChars);
  }

  public Limits withMaxExpandedLines(int v) {
    return new Limits(maxSourceChars, v, maxIncludeDepth, maxElements, layoutBudget, maxNestingDepth,
        maxOutputChars, maxMacroDepth, maxMacroSteps, maxExpandedChars, maxIdChars);
  }

  public Limits withMaxIncludeDepth(int v) {
    return new Limits(maxSourceChars, maxExpandedLines, v, maxElements, layoutBudget, maxNestingDepth,
        maxOutputChars, maxMacroDepth, maxMacroSteps, maxExpandedChars, maxIdChars);
  }

  public Limits withMaxElements(int v) {
    return new Limits(maxSourceChars, maxExpandedLines, maxIncludeDepth, v, layoutBudget, maxNestingDepth,
        maxOutputChars, maxMacroDepth, maxMacroSteps, maxExpandedChars, maxIdChars);
  }

  public Limits withLayoutBudget(Duration v) {
    return new Limits(maxSourceChars, maxExpandedLines, maxIncludeDepth, maxElements, v, maxNestingDepth,
        maxOutputChars, maxMacroDepth, maxMacroSteps, maxExpandedChars, maxIdChars);
  }

  public Limits withMaxNestingDepth(int v) {
    return new Limits(maxSourceChars, maxExpandedLines, maxIncludeDepth, maxElements, layoutBudget, v,
        maxOutputChars, maxMacroDepth, maxMacroSteps, maxExpandedChars, maxIdChars);
  }

  public Limits withMaxOutputChars(int v) {
    return new Limits(maxSourceChars, maxExpandedLines, maxIncludeDepth, maxElements, layoutBudget,
        maxNestingDepth, v, maxMacroDepth, maxMacroSteps, maxExpandedChars, maxIdChars);
  }

  public Limits withMaxMacroDepth(int v) {
    return new Limits(maxSourceChars, maxExpandedLines, maxIncludeDepth, maxElements, layoutBudget, maxNestingDepth,
        maxOutputChars, v, maxMacroSteps, maxExpandedChars, maxIdChars);
  }

  public Limits withMaxMacroSteps(int v) {
    return new Limits(maxSourceChars, maxExpandedLines, maxIncludeDepth, maxElements, layoutBudget, maxNestingDepth,
        maxOutputChars, maxMacroDepth, v, maxExpandedChars, maxIdChars);
  }

  public Limits withMaxExpandedChars(int v) {
    return new Limits(maxSourceChars, maxExpandedLines, maxIncludeDepth, maxElements, layoutBudget, maxNestingDepth,
        maxOutputChars, maxMacroDepth, maxMacroSteps, v, maxIdChars);
  }

  public Limits withMaxIdChars(int v) {
    return new Limits(maxSourceChars, maxExpandedLines, maxIncludeDepth, maxElements, layoutBudget, maxNestingDepth,
        maxOutputChars, maxMacroDepth, maxMacroSteps, maxExpandedChars, v);
  }
}
