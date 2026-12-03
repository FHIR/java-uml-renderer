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
package org.hl7.fhir.uml.text;

import java.util.List;
import org.hl7.fhir.uml.style.Color;

/** Parsed marked-up text: a sequence of blocks. */
public record RichText(List<Block> blocks) {

  public RichText {
    blocks = List.copyOf(blocks);
  }

  /** One block-level element. */
  public sealed interface Block permits Line, ListItem, Table, Rule, Tree {}

  /** A line of text; {@code align} comes from the terminator ({@code \l}, {@code \r}, {@code \n}). */
  public record Line(List<Run> runs, Align align) implements Block {
    public Line {
      runs = List.copyOf(runs);
    }
  }

  /** A list item; {@code level} starts at 1; ordered items come from {@code #}. */
  public record ListItem(int level, boolean ordered, List<Run> runs) implements Block {
    public ListItem {
      runs = List.copyOf(runs);
    }
  }

  /**
   * A tree item, written {@code |_ text}: drawn with a small square and a connector at the left. {@code runs} keeps
   * the white space after the {@code |_}.
   */
  public record Tree(List<Run> runs) implements Block {
    public Tree {
      runs = List.copyOf(runs);
    }
  }

  /** A Creole table. */
  public record Table(List<Row> rows) implements Block {
    public Table {
      rows = List.copyOf(rows);
    }
  }

  /** A table row; {@code background} may be null. */
  public record Row(Color background, List<Cell> cells) {
    public Row {
      cells = List.copyOf(cells);
    }
  }

  /**
   * A table cell; header cells ({@code |=}) already carry bold runs. {@code more} holds the further lines of a cell
   * broken with {@code \n}.
   */
  public record Cell(List<Run> runs, boolean header, Color background, List<List<Run>> more) {
    public Cell {
      runs = List.copyOf(runs);
      more = List.copyOf(more);
    }

    public Cell(List<Run> runs, boolean header, Color background) {
      this(runs, header, background, List.of());
    }
  }

  /**
   * A horizontal rule. {@code kind} is one of {@code - = . _}; {@code title} is empty for a plain
   * rule.
   */
  public record Rule(char kind, List<Run> title) implements Block {
    public Rule {
      title = List.copyOf(title);
    }
  }

  /** The text without any markup, blocks joined by newlines, cells by tabs. */
  public String plainText() {
    StringBuilder sb = new StringBuilder();
    for (Block b : blocks) {
      if (sb.length() > 0) {
        sb.append('\n');
      }
      if (b instanceof Line l) {
        appendRuns(sb, l.runs());
      } else if (b instanceof ListItem li) {
        appendRuns(sb, li.runs());
      } else if (b instanceof Tree tr) {
        appendRuns(sb, tr.runs());
      } else if (b instanceof Rule r) {
        appendRuns(sb, r.title());
      } else if (b instanceof Table t) {
        boolean firstRow = true;
        for (Row row : t.rows()) {
          if (!firstRow) {
            sb.append('\n');
          }
          firstRow = false;
          boolean firstCell = true;
          for (Cell c : row.cells()) {
            if (!firstCell) {
              sb.append('\t');
            }
            firstCell = false;
            appendRuns(sb, c.runs());
            for (List<Run> extra : c.more()) {
              sb.append('\n');
              appendRuns(sb, extra);
            }
          }
        }
      }
    }
    return sb.toString();
  }

  private static void appendRuns(StringBuilder sb, List<Run> runs) {
    for (Run r : runs) {
      sb.append(r.text());
    }
  }
}
