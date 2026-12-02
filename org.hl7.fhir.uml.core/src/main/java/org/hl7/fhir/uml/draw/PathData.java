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
package org.hl7.fhir.uml.draw;

import java.util.ArrayList;
import java.util.List;

/**
 * Path geometry built from absolute commands {@code M L C Q A Z}, the set the reference output uses.
 * Only numbers and command letters can enter, so the {@code d} attribute is safe by construction.
 */
public final class PathData {

  /** One command: a letter and its numeric operands. */
  public record Command(char letter, double[] args) {}

  private final List<Command> commands = new ArrayList<>();

  /** Starts a new sub-path. */
  public PathData moveTo(double x, double y) {
    return add('M', x, y);
  }

  /** Straight segment. */
  public PathData lineTo(double x, double y) {
    return add('L', x, y);
  }

  /** Cubic Bezier. */
  public PathData cubicTo(double x1, double y1, double x2, double y2, double x, double y) {
    return add('C', x1, y1, x2, y2, x, y);
  }

  /** Quadratic Bezier. */
  public PathData quadTo(double x1, double y1, double x, double y) {
    return add('Q', x1, y1, x, y);
  }

  /** Elliptical arc; flags are written as 0 or 1. */
  public PathData arcTo(double rx, double ry, double rotation, boolean largeArc, boolean sweep,
      double x, double y) {
    return add('A', rx, ry, rotation, largeArc ? 1 : 0, sweep ? 1 : 0, x, y);
  }

  /** Closes the sub-path. */
  public PathData close() {
    return add('Z');
  }

  private PathData add(char letter, double... args) {
    commands.add(new Command(letter, args));
    return this;
  }

  /** The commands in order. */
  public List<Command> commands() {
    return List.copyOf(commands);
  }
}
