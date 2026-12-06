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
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.model.CommonCommandParser;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.StyleBlockReader;
import org.hl7.fhir.uml.style.StyleWarning;
import org.hl7.fhir.uml.style.Theme;
import org.hl7.fhir.uml.style.Themes;

/**
 * Parses the lines of a {@code @startmindmap} or {@code @startwbs} block (docs/spec/mindmap.md sections 1 and 11):
 * bullets of {@code *}, {@code +} and {@code -}, boxless {@code _}, colour {@code [#c]}, multi line {@code :} ...
 * {@code ;}, indentation nesting, side and direction commands, and the page level commands, which go to the shared
 * readers. Never throws; errors come back as issues and no diagram.
 */
public final class TreeParser {

  /** The outcome of one block. */
  public record Result(Optional<TreeDiagram> diagram, List<Issue> issues) {
    public Result {
      issues = List.copyOf(issues);
    }

    public boolean hasErrors() {
      return issues.stream().anyMatch(Issue::isError);
    }
  }

  /** Deepest nesting accepted; deeper trees are an error rather than a stack overflow. */
  static final int MAX_DEPTH = 1000;

  /** The text of an empty node: one no-break space. */
  static final String EMPTY_TEXT = " ";

  private static final Pattern NODE =
      Regex.compile("^(\\s*)([*+\\-]+)(_)?(?:\\[#([0-9A-Za-z]+)\\])?(_)?(:)?(.*)$", Pattern.DOTALL);
  private static final Pattern SIDE = Regex.compile("^(left|right)\\s+side$", Pattern.CASE_INSENSITIVE);
  private static final Pattern DIRECTION = Regex
      .compile("^(left to right|right to left|top to bottom|bottom to top)\\s+direction$", Pattern.CASE_INSENSITIVE);

  private TreeParser() {
  }

  /** Parses one preprocessed block as the given kind. */
  public static Result parse(PreprocessResult pre, TreeDiagram.Kind kind, Limits limits) {
    return new Run(pre, kind, limits).run();
  }

  /** A parse failure that ends the block. */
  private static final class Fail extends RuntimeException {
    private static final long serialVersionUID = 1L;
    final transient SourceLine at;

    Fail(String message, SourceLine at) {
      super(message, null, false, false);
      this.at = at;
    }
  }

  private static final class Run {
    final PreprocessResult pre;
    final TreeDiagram.Kind kind;
    final Limits limits;
    final List<Issue> issues = new ArrayList<>();
    final List<TreeNode> roots = new ArrayList<>();
    final SkinparamStore skin = new SkinparamStore();
    final SkinparamReader skinReader = new SkinparamReader(skin);
    final CommonCommandParser common = new CommonCommandParser();
    final StyleBlockReader styleReader = new StyleBlockReader();
    TreeDiagram.Direction direction = TreeDiagram.Direction.LEFT_TO_RIGHT;
    String theme;
    TreeNode.Side currentSide = TreeNode.Side.RIGHT;
    int nodes;
    boolean contentSeen;
    boolean indentUsed;
    int indentUnit;
    /** The open path: nodes with the depth they were written at and whether they skipped a level. */
    final List<TreeNode> stack = new ArrayList<>();
    final List<Integer> stackDepth = new ArrayList<>();
    final List<Boolean> stackSkipped = new ArrayList<>();
    int rootDepth;

    Run(PreprocessResult pre, TreeDiagram.Kind kind, Limits limits) {
      this.pre = pre;
      this.kind = kind;
      this.limits = limits;
    }

    Result run() {
      List<SourceLine> lines = pre.lines();
      String file = pre.block() == null ? "" : pre.block().file();
      try {
        for (int i = 0; i < lines.size(); i++) {
          i = line(lines, i);
        }
        styleReader.finish();
        skinReader.finish();
        common.finish();
        for (StyleWarning w : styleReader.errors()) {
          issues.add(Issue.error(file, w.line(), w.message()));
        }
      } catch (Fail f) {
        SourceLine at = f.at;
        issues.add(at == null ? Issue.error(file, 0, f.getMessage()) : at.report(Issue.Severity.ERROR, file,
            f.getMessage()));
        return new Result(Optional.empty(), issues);
      }
      for (StyleWarning w : skinReader.warnings()) {
        issues.add(Issue.warning(file, w.line(), w.message()));
      }
      if (issues.stream().anyMatch(Issue::isError)) {
        return new Result(Optional.empty(), issues);
      }
      TreeDiagram d = new TreeDiagram(kind, roots, direction, skin, styleReader.sheet(), common.build(), theme);
      return new Result(Optional.of(d), issues);
    }

    /** Handles the line at index {@code i}; returns the index of the last line consumed. */
    int line(List<SourceLine> lines, int i) {
      SourceLine sl = lines.get(i);
      String raw = sl.text();
      String t = raw.strip();
      if (t.isEmpty()) {
        // a blank line inside a legend or title block is part of its text
        common.accept(sl.line(), raw);
        return i;
      }
      if (t.startsWith("'")) {
        return i;
      }
      if (styleReader.accept(sl.line(), raw)) {
        return i;
      }
      if (skinReader.accept(sl.line(), raw)) {
        return i;
      }
      if (common.accept(sl.line(), raw)) {
        return i;
      }
      if (Themes.isThemeLine(t)) {
        // a theme applies here: what it sets replaces earlier skinparams and is replaced by later ones (decision 1100)
        Optional<Theme> th = Themes.apply(t, skin, Theme.Family.MINDMAP);
        theme = th.map(Theme::name).orElse(theme);
        return i;
      }
      if (t.startsWith("!")) {
        return i;
      }
      Matcher dir = Regex.on(DIRECTION, t);
      if (dir.matches()) {
        direction = switch (dir.group(1).toLowerCase(Locale.ROOT)) {
          case "right to left" -> TreeDiagram.Direction.RIGHT_TO_LEFT;
          case "top to bottom" -> TreeDiagram.Direction.TOP_TO_BOTTOM;
          case "bottom to top" -> TreeDiagram.Direction.BOTTOM_TO_TOP;
          default -> TreeDiagram.Direction.LEFT_TO_RIGHT;
        };
        if (direction == TreeDiagram.Direction.RIGHT_TO_LEFT || direction == TreeDiagram.Direction.BOTTOM_TO_TOP) {
          currentSide = TreeNode.Side.LEFT;
        }
        return i;
      }
      Matcher sd = Regex.on(SIDE, t);
      if (sd.matches()) {
        if (kind == TreeDiagram.Kind.WBS) {
          throw new Fail("Syntax Error?", sl);
        }
        currentSide = sd.group(1).equalsIgnoreCase("left") ? TreeNode.Side.LEFT : TreeNode.Side.RIGHT;
        return i;
      }
      Matcher m = Regex.on(NODE, raw);
      if (!m.matches()) {
        throw new Fail("Syntax Error?", sl);
      }
      return node(lines, i, m);
    }

    int node(List<SourceLine> lines, int i, Matcher m) {
      SourceLine sl = lines.get(i);
      String indent = m.group(1);
      String marks = m.group(2);
      boolean boxless = m.group(3) != null || m.group(5) != null;
      String colourWord = m.group(3) != null || m.group(5) == null ? m.group(4) : null;
      boolean multi = m.group(6) != null;
      String rest = m.group(7);
      char bullet = marks.charAt(0);
      int stars = marks.length();
      if (!contentSeen) {
        contentSeen = true;
        styleReader.setActive(false);
      }
      int depth = stars;
      if (!indent.isEmpty() && stars == 1) {
        if (bullet != '*') {
          throw new Fail("Syntax Error?", sl);
        }
        if (kind == TreeDiagram.Kind.WBS) {
          throw new Fail("Syntax Error?", sl);
        }
        int n = indent.length();
        if (indentUnit == 0) {
          indentUnit = n;
        }
        if (n % indentUnit != 0) {
          throw new Fail("Bad indentation", sl);
        }
        depth = n / indentUnit + 1;
        indentUsed = true;
      } else if (stars >= 2 && indentUsed) {
        throw new Fail("Bad indentation", sl);
      }
      if (colourWord != null && Color.parse("#" + colourWord).isEmpty()) {
        throw new Fail("No such color: " + colourWord, sl);
      }
      Position position = resolvePosition(sl, depth);
      String colour = colourWord == null ? null : "#" + colourWord;
      // multi line body
      String text;
      int last = i;
      boolean block = false;
      if (multi) {
        String firstLine = rest;
        if (firstLine.stripTrailing().endsWith(";")) {
          // a one line form is plain text, colon and semicolon included
          text = ":" + rest;
        } else {
          int end = -1;
          for (int j = i + 1; j < lines.size(); j++) {
            if (lines.get(j).text().stripTrailing().endsWith(";")) {
              end = j;
              break;
            }
          }
          if (end < 0) {
            text = ":" + rest;
          } else {
            block = true;
            List<String> parts = new ArrayList<>();
            parts.add(firstLine);
            for (int j = i + 1; j <= end; j++) {
              String l = lines.get(j).text();
              parts.add(j == end ? stripSemicolon(l) : l.strip());
            }
            text = String.join("\n", parts);
            last = end;
          }
        }
      } else {
        text = rest;
      }
      if (!block) {
        // a single trailing space stays: it widens the box by a space but not the drawn text (corpus insuranceplan)
        String stripped = text.strip();
        text = text.endsWith(" ") && !stripped.isEmpty() ? stripped + " " : stripped;
      } else {
        text = text.stripTrailing();
      }
      List<String> stereo = new ArrayList<>();
      text = text.substring(0, trailingStereotypes(text, stereo));
      if (text.isBlank()) {
        text = EMPTY_TEXT;
      } else if (text.length() > 1 && text.charAt(0) == '#' && !Character.isWhitespace(text.charAt(1))
          && text.charAt(1) != '#') {
        // "#pink A" is a numbered list item in a node (MM-06/g), written without the space the list marker needs
        text = "# " + text.substring(1);
      }
      place(sl, depth, bullet, position, new NodeSpec(text, boxless, colour, stereo));
      return last;
    }

    private static String stripSemicolon(String l) {
      String s = l.stripTrailing();
      s = s.substring(0, s.length() - 1);
      return s.strip();
    }

    /** Finds a suffix of stereotypes without recursing on the number of tags. */
    private static int trailingStereotypes(String text, List<String> names) {
      int start = text.length();
      int end = start;
      // A trailing line terminator was also an end position for the suffix regex's dollar anchor.
      if (end > 0 && "\n\r\u0085\u2028\u2029".indexOf(text.charAt(end - 1)) >= 0) {
        end--;
        if (text.charAt(end) == '\n' && end > 0 && text.charAt(end - 1) == '\r') {
          end--;
        }
      }
      while (end > 0) {
        // Preserve the ASCII whitespace accepted between tags in the written syntax.
        while (end > 0 && " \t\n\u000B\f\r".indexOf(text.charAt(end - 1)) >= 0) {
          end--;
        }
        if (end < 4 || text.charAt(end - 1) != '>' || text.charAt(end - 2) != '>') {
          break;
        }
        int open = end - 3;
        while (open >= 0 && text.charAt(open) != '<' && text.charAt(open) != '>') {
          open--;
        }
        if (open < 1 || text.charAt(open) != '<' || text.charAt(open - 1) != '<') {
          break;
        }
        String name = text.substring(open + 1, end - 2).strip().toLowerCase(Locale.ROOT);
        if (!name.isEmpty()) {
          names.add(name);
        }
        start = open - 1;
        end = start;
      }
      Collections.reverse(names);
      return start;
    }

    record NodeSpec(String text, boolean boxless, String colour, List<String> stereotypes) {
    }

    record Position(TreeNode parent, int level, boolean skipped) {
    }

    Position resolvePosition(SourceLine sl, int depth) {
      if (++nodes > limits.maxElements()) {
        throw new Fail("Too many elements (limit " + limits.maxElements() + ")", sl);
      }
      if (depth > MAX_DEPTH) {
        throw new Fail("The tree is nested too deeply", sl);
      }
      boolean wbs = kind == TreeDiagram.Kind.WBS;
      TreeNode parent = null;
      boolean skipped = false;
      if (stack.isEmpty()) {
        rootDepth = depth;
      } else {
        int top = stackDepth.get(stackDepth.size() - 1);
        if (stack.size() == 1 && rootDepth > 1 && depth == rootDepth) {
          parent = stack.get(0);
        } else if (depth <= top) {
          int idx = stackDepth.indexOf(depth);
          if (idx < 0) {
            throw new Fail(wbs ? "Bad tree structure" : "Bad indentation", sl);
          }
          if (idx == 0) {
            if (wbs) {
              throw new Fail("A WBS diagram must have a single root", sl);
            }
          } else {
            parent = stack.get(idx - 1);
            while (stack.size() > idx) {
              pop();
            }
          }
        } else if (depth == top + 1) {
          if (stackSkipped.get(stackSkipped.size() - 1)) {
            throw new Fail(wbs ? "Bad tree structure" : "Bad indentation", sl);
          }
          parent = stack.get(stack.size() - 1);
        } else {
          if (wbs) {
            throw new Fail("Bad tree structure", sl);
          }
          if (stack.size() != 1) {
            throw new Fail("error42L", sl);
          }
          parent = stack.get(0);
          skipped = true;
        }
      }
      if (parent == null) {
        stack.clear();
        stackDepth.clear();
        stackSkipped.clear();
      }
      int level = parent == null ? 0 : parent.level + 1;
      if (level >= limits.maxNestingDepth()) {
        throw new Fail("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", sl);
      }
      return new Position(parent, level, skipped);
    }

    void place(SourceLine sl, int depth, char bullet, Position position, NodeSpec spec) {
      TreeNode parent = position.parent();
      int level = position.level();
      TreeNode n = new TreeNode(spec.text(), spec.boxless(), spec.colour(), spec.stereotypes(), level, sl.line());
      if (parent == null) {
        roots.add(n);
      } else {
        n.parent = parent;
        if (level == 1) {
          if (bullet == '+') {
            n.side = TreeNode.Side.RIGHT;
          } else if (bullet == '-') {
            n.side = TreeNode.Side.LEFT;
          } else {
            n.side = currentSide;
          }
        } else {
          n.side = parent.side;
        }
        n.minusBullet = bullet == '-' && kind == TreeDiagram.Kind.WBS;
        parent.children.add(n);
      }
      stack.add(n);
      stackDepth.add(depth);
      stackSkipped.add(position.skipped());
    }

    void pop() {
      int k = stack.size() - 1;
      stack.remove(k);
      stackDepth.remove(k);
      stackSkipped.remove(k);
    }
  }
}
