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
package org.hl7.fhir.uml.tree;

import java.util.ArrayList;
import java.util.List;

/**
 * One node of a mindmap or WBS tree as the parser read it. Mutable only while parsing; afterwards read only.
 */
public final class TreeNode {

  /** Which side of the root (or which direction for top-to-bottom layouts) a branch is on. */
  public enum Side {
    /** The positive direction: right of the root, or below it in a top-to-bottom layout. */
    RIGHT,
    /** The negative direction: left of the root, or above it. */
    LEFT
  }

  final String text;
  final boolean boxless;
  /** The inline fill from {@code [#colour]} as written (validated by the parser), or null. */
  final String colour;
  final List<String> stereotypes;
  final int level;
  final int line;
  Side side = Side.RIGHT;
  /** For WBS: whether the bullet was {@code -} (placed before the previous siblings). */
  boolean minusBullet;
  TreeNode parent;
  final List<TreeNode> children = new ArrayList<>();

  TreeNode(String text, boolean boxless, String colour, List<String> stereotypes, int level, int line) {
    this.text = text;
    this.boxless = boxless;
    this.colour = colour;
    this.stereotypes = List.copyOf(stereotypes);
    this.level = level;
    this.line = line;
  }

  /** The Creole source of the label, lines separated by a newline. */
  public String text() {
    return text;
  }

  public boolean boxless() {
    return boxless;
  }

  /** The inline colour spec (for example {@code #pink}), or null. */
  public String colour() {
    return colour;
  }

  /** Stereotype names, lower case, in source order. */
  public List<String> stereotypes() {
    return stereotypes;
  }

  /** Depth in the tree: 0 for a root. */
  public int level() {
    return level;
  }

  public int line() {
    return line;
  }

  public Side side() {
    return side;
  }

  public TreeNode parent() {
    return parent;
  }

  public List<TreeNode> children() {
    return children;
  }
}
