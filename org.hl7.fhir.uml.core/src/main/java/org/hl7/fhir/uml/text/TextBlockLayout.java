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

import java.util.ArrayList;
import java.util.List;

/**
 * Lays out a {@link RichText} into lines, tables, lists and rules using a {@link TextMeasurer}.
 * Lines stack with no gap; the line height is the tallest font on the line; baselines of mixed
 * sizes align. Widths are the measured advance of each run (so they match the {@code textLength}
 * a renderer writes). List, table and rule geometry uses the provisional constants in
 * {@link LayoutOptions} until the Creole spec exists.
 */
public final class TextBlockLayout {

  private static final double RULE_GAP = 3;
  private static final double MARKER_GAP = 3;
  private static final int MAX_LEVEL = 32;

  private final TextMeasurer measurer;
  private final LayoutOptions opt;

  private TextBlockLayout(TextMeasurer measurer, LayoutOptions opt) {
    this.measurer = measurer;
    this.opt = opt;
  }

  /** Lays out {@code text}. An empty text yields width 0 and height 0. */
  public static TextLayout layout(RichText text, TextMeasurer measurer, LayoutOptions options) {
    return new TextBlockLayout(measurer, options).run(text);
  }

  // ---- internal row model ----

  private record Piece(String text, TextStyle style, FontSpec font, double width, double ascent, double height) {}

  private static final class VLine {
    final List<Piece> pieces = new ArrayList<>();
    double width;
    double ascent;
    double descent;
    Align align = Align.DEFAULT;
    double indent;
    Piece marker;
    double markerX;
  }

  private sealed interface Row permits TextRow, RuleRow, TableRow {}

  private record TextRow(VLine line) implements Row {}

  private record RuleRow(char kind, VLine title) implements Row {}

  private record TableRow(List<List<VLine>> cells, List<RichText.Cell> src) implements Row {}

  private TextLayout run(RichText text) {
    List<Row> rows = new ArrayList<>();
    int[] counters = new int[MAX_LEVEL + 2];
    for (RichText.Block b : text.blocks()) {
      if (b instanceof RichText.Line l) {
        java.util.Arrays.fill(counters, 0);
        for (VLine v : wrap(l.runs())) {
          v.align = l.align();
          rows.add(new TextRow(v));
        }
      } else if (b instanceof RichText.ListItem li) {
        int level = Math.min(li.level(), MAX_LEVEL);
        counters[level] = li.ordered() ? counters[level] + 1 : 0;
        for (int k = level + 1; k < counters.length; k++) {
          counters[k] = 0;
        }
        String marker = li.ordered() ? counters[level] + "." : (level == 1 ? "•" : "◦");
        List<VLine> vs = wrap(li.runs());
        if (vs.isEmpty()) {
          vs.add(new VLine());
        }
        boolean first = true;
        double markerX = (level - 1) * opt.listIndent();
        Piece mp = piece(marker, TextStyle.PLAIN);
        double textX = markerX + Math.max(opt.listIndent(), mp.width() + MARKER_GAP);
        for (VLine v : vs) {
          v.align = Align.LEFT;
          v.indent = textX;
          if (first) {
            v.marker = mp;
            v.markerX = markerX;
            v.ascent = Math.max(v.ascent, mp.ascent());
            v.descent = Math.max(v.descent, mp.height() - mp.ascent());
            first = false;
          }
          rows.add(new TextRow(v));
        }
      } else if (b instanceof RichText.Rule r) {
        java.util.Arrays.fill(counters, 0);
        VLine title = null;
        if (!r.title().isEmpty()) {
          title = line(r.title());
        }
        rows.add(new RuleRow(r.kind(), title));
      } else if (b instanceof RichText.Table t) {
        java.util.Arrays.fill(counters, 0);
        for (RichText.Row row : t.rows()) {
          List<List<VLine>> cells = new ArrayList<>();
          for (RichText.Cell c : row.cells()) {
            cells.add(List.of(line(c.runs())));
          }
          rows.add(new TableRow(cells, List.copyOf(row.cells())));
        }
      }
    }
    return place(rows, text);
  }

  private TextLayout place(List<Row> rows, RichText text) {
    // Column widths for tables: tables are made of consecutive TableRow entries.
    double width = 0;
    for (Row r : rows) {
      if (r instanceof TextRow tr) {
        width = Math.max(width, tr.line().indent + tr.line().width);
      } else if (r instanceof RuleRow rr && rr.title() != null) {
        width = Math.max(width, rr.title().width + 2 * RULE_GAP);
      }
    }
    // Table groups: compute column widths per group of consecutive table rows.
    List<double[]> tableCols = new ArrayList<>();
    int idx = 0;
    while (idx < rows.size()) {
      if (rows.get(idx) instanceof TableRow) {
        int end = idx;
        int cols = 0;
        while (end < rows.size() && rows.get(end) instanceof TableRow tr) {
          cols = Math.max(cols, tr.cells().size());
          end++;
        }
        double[] w = new double[cols];
        for (int k = idx; k < end; k++) {
          TableRow tr = (TableRow) rows.get(k);
          for (int c = 0; c < tr.cells().size(); c++) {
            w[c] = Math.max(w[c], tr.cells().get(c).get(0).width + 2 * opt.cellPadX());
          }
        }
        double total = 0;
        for (double d : w) {
          total += d;
        }
        width = Math.max(width, total);
        for (int k = idx; k < end; k++) {
          tableCols.add(w);
        }
        idx = end;
      } else {
        tableCols.add(null);
        idx++;
      }
    }

    List<TextLayout.Text> texts = new ArrayList<>();
    List<TextLayout.RuleLine> rules = new ArrayList<>();
    List<TextLayout.Box> boxes = new ArrayList<>();
    double y = 0;
    for (int i = 0; i < rows.size(); i++) {
      Row r = rows.get(i);
      if (r instanceof TextRow tr) {
        VLine v = tr.line();
        double h = v.ascent + v.descent;
        double x;
        Align a = v.align == Align.DEFAULT ? opt.align() : v.align;
        double avail = width - v.indent;
        if (a == Align.CENTER) {
          x = v.indent + (avail - v.width) / 2;
        } else if (a == Align.RIGHT) {
          x = v.indent + avail - v.width;
        } else {
          x = v.indent;
        }
        emit(v, x, y + v.ascent, texts);
        if (v.marker != null) {
          texts.add(
              new TextLayout.Text(
                  v.markerX, y + v.ascent, v.marker.text(), v.marker.style(), v.marker.font(), v.marker.width()));
        }
        y += h;
      } else if (r instanceof RuleRow rr) {
        if (rr.title() == null) {
          rules.add(new TextLayout.RuleLine(0, width, y + opt.ruleHeight() / 2, rr.kind()));
          y += opt.ruleHeight();
        } else {
          VLine v = rr.title();
          double h = v.ascent + v.descent;
          double tx = (width - v.width) / 2;
          emit(v, tx, y + v.ascent, texts);
          double mid = y + h / 2;
          if (tx - RULE_GAP > 0) {
            rules.add(new TextLayout.RuleLine(0, tx - RULE_GAP, mid, rr.kind()));
          }
          if (tx + v.width + RULE_GAP < width) {
            rules.add(new TextLayout.RuleLine(tx + v.width + RULE_GAP, width, mid, rr.kind()));
          }
          y += h;
        }
      } else if (r instanceof TableRow tbl) {
        double[] cols = tableCols.get(i);
        double rowH = 0;
        for (List<VLine> c : tbl.cells()) {
          VLine v = c.get(0);
          rowH = Math.max(rowH, v.ascent + v.descent);
        }
        rowH += 2 * opt.cellPadY();
        double x = 0;
        for (int c = 0; c < cols.length; c++) {
          if (c < tbl.cells().size()) {
            VLine v = tbl.cells().get(c).get(0);
            RichText.Cell src = tbl.src().get(c);
            boxes.add(new TextLayout.Box(x, y, cols[c], rowH, src.background()));
            emit(v, x + opt.cellPadX(), y + opt.cellPadY() + v.ascent, texts);
          } else {
            boxes.add(new TextLayout.Box(x, y, cols[c], rowH, null));
          }
          x += cols[c];
        }
        y += rowH;
      }
    }
    return new TextLayout(width, y, texts, rules, boxes);
  }

  private void emit(VLine v, double x0, double baseline, List<TextLayout.Text> out) {
    double x = x0;
    for (Piece p : v.pieces) {
      out.add(new TextLayout.Text(x, baseline, p.text(), p.style(), p.font(), p.width()));
      x += p.width();
    }
  }

  // ---- lines and wrapping ----

  private Piece piece(String text, TextStyle style) {
    FontSpec f = style.apply(opt.base());
    return new Piece(text, style, f, measurer.width(text, f), measurer.ascent(f), measurer.lineHeight(f));
  }

  private VLine finish(VLine v) {
    if (v.pieces.isEmpty()) {
      FontSpec f = opt.base();
      v.ascent = measurer.ascent(f);
      v.descent = measurer.lineHeight(f) - v.ascent;
      return v;
    }
    for (Piece p : v.pieces) {
      v.width += p.width();
      v.ascent = Math.max(v.ascent, p.ascent());
      v.descent = Math.max(v.descent, p.height() - p.ascent());
    }
    return v;
  }

  /** One unwrapped visual line. */
  private VLine line(List<Run> runs) {
    VLine v = new VLine();
    for (Run r : runs) {
      if (!r.text().isEmpty()) {
        v.pieces.add(piece(r.text(), r.style()));
      }
    }
    return finish(v);
  }

  /** Visual lines for one logical line, wrapped when a wrap width is set. */
  private List<VLine> wrap(List<Run> runs) {
    List<VLine> out = new ArrayList<>();
    double max = opt.wrapWidth();
    if (max <= 0) {
      out.add(line(runs));
      return out;
    }
    List<Piece> cur = new ArrayList<>();
    double curW = 0;
    for (Run r : runs) {
      String t = r.text();
      int i = 0;
      while (i < t.length()) {
        int j = i;
        while (j < t.length() && t.charAt(j) != ' ') {
          j++;
        }
        int k = j;
        while (k < t.length() && t.charAt(k) == ' ') {
          k++;
        }
        String token = t.substring(i, k);
        String trimmed = t.substring(i, j);
        double trimmedW = piece(trimmed, r.style()).width();
        if (!cur.isEmpty() && !trimmed.isEmpty() && curW + trimmedW > max) {
          out.add(close(cur));
          cur = new ArrayList<>();
          curW = 0;
        }
        Piece p = piece(token, r.style());
        cur.add(p);
        curW += p.width();
        i = k;
      }
    }
    out.add(close(cur));
    return out;
  }

  /** Merges adjacent same-style pieces, drops trailing spaces of the line and measures it. */
  private VLine close(List<Piece> pieces) {
    List<Piece> merged = new ArrayList<>();
    for (Piece p : pieces) {
      if (!merged.isEmpty() && merged.get(merged.size() - 1).style().equals(p.style())) {
        Piece prev = merged.remove(merged.size() - 1);
        merged.add(piece(prev.text() + p.text(), p.style()));
      } else {
        merged.add(p);
      }
    }
    if (!merged.isEmpty()) {
      Piece last = merged.remove(merged.size() - 1);
      String stripped = stripTrailingSpaces(last.text());
      if (!stripped.isEmpty()) {
        merged.add(stripped.length() == last.text().length() ? last : piece(stripped, last.style()));
      }
    }
    VLine v = new VLine();
    v.pieces.addAll(merged);
    return finish(v);
  }

  private static String stripTrailingSpaces(String s) {
    int e = s.length();
    while (e > 0 && s.charAt(e - 1) == ' ') {
      e--;
    }
    return s.substring(0, e);
  }
}
