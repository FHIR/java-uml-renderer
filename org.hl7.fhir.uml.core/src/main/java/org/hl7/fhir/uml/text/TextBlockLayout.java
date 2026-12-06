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
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.style.Color;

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
  /** A single blank, or a run of non-blanks: the pieces word-by-word text is written in. */
  private static final java.util.regex.Pattern WORD_PARTS = Regex.compile(" |[^ ]+");

  private final TextMeasurer measurer;
  private final LayoutOptions opt;

  private TextBlockLayout(TextMeasurer measurer, LayoutOptions opt) {
    this.measurer = measurer;
    this.opt = opt;
  }

  /** Lays out {@code text}. An empty text yields width 0 and height 0. */
  public static TextLayout layout(RichText text, TextMeasurer measurer, LayoutOptions options) {
    TextLayout l = new TextBlockLayout(measurer, options).run(text);
    return options.wordByWord() ? wordByWord(l, measurer) : l;
  }

  /**
   * Splits every text run of a layout into its words and the single blanks between them (defaults.md 10); a
   * stereotype line stays one text.
   */
  private static TextLayout wordByWord(TextLayout l, TextMeasurer m) {
    List<TextLayout.Text> out = new ArrayList<>();
    int[] start = new int[l.texts().size() + 1];
    int i = 0;
    for (TextLayout.Text t : l.texts()) {
      start[i++] = out.size();
      String s = t.text();
      if (t.style().icon() != null || s.indexOf(' ') < 0 || s.isBlank() || t.cellBlank()
          || s.startsWith("\u00AB") && s.endsWith("\u00BB")) {
        out.add(t);
        continue;
      }
      double x = t.x();
      java.util.regex.Matcher mt = Regex.on(WORD_PARTS, s);
      while (mt.find()) {
        String w = mt.group();
        double wd = m.width(w, t.font());
        out.add(new TextLayout.Text(x, t.baseline(), w, t.style(), t.font(), wd));
        x += wd;
      }
    }
    start[i] = out.size();
    if (out.size() == l.texts().size()) {
      return l;
    }
    // rules, boxes and grid lines name the number of texts drawn before them: count the new texts in
    List<TextLayout.RuleLine> rules = new ArrayList<>();
    for (TextLayout.RuleLine r : l.rules()) {
      rules.add(new TextLayout.RuleLine(r.x1(), r.x2(), r.y(), r.kind(), start[Math.min(r.before(), i)]));
    }
    List<TextLayout.Box> boxes = new ArrayList<>();
    for (TextLayout.Box b : l.boxes()) {
      boxes.add(new TextLayout.Box(b.x(), b.y(), b.width(), b.height(), b.fill(), start[Math.min(b.before(), i)]));
    }
    List<TextLayout.GridLine> grid = new ArrayList<>();
    for (TextLayout.GridLine g : l.grid()) {
      grid.add(new TextLayout.GridLine(g.x1(), g.y1(), g.x2(), g.y2(), start[Math.min(g.before(), i)]));
    }
    return new TextLayout(l.width(), l.height(), out, rules, boxes, l.trees(), l.bullets(), grid);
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
    boolean bullet;
    /** The bullet is the square of a nested level. */
    boolean squareBullet;
    double markerX;
    double refSize;
    /** The font of the tallest text run of the line (null when there is none). */
    FontSpec refFont;
    /** The line holds a sprite: every text run on it sits on the bottom edge (TXT-15 e-size-markup). */
    boolean sprites;
    /** Space added after a line taller than its text because of a sprite, when another line follows. */
    double gapAfter;
    /** The line holds icons and no text at all: each icon's top is the line's top. */
    boolean iconOnly;
    /** Height added below the text by {@link LayoutOptions#minLineHeight()}; part of {@code descent}. */
    double extra;
  }

  private sealed interface Row permits TextRow, RuleRow, TableRow, TreeRow {}

  private record TreeRow(VLine line) implements Row {}

  private static final double TREE_GAP = 2;
  private static final double TREE_INDENT = 18;

  private record TextRow(VLine line) implements Row {}

  private record RuleRow(char kind, VLine title) implements Row {}

  /** One table row; {@code first} and {@code last} mark the ends of its table. */
  private record TableRow(List<List<VLine>> cells, List<RichText.Cell> src, Color background, boolean first,
      boolean last) implements Row {}

  /** Space above and below a table block (spec/creole-tables.md 6). */
  private static final double TABLE_MARGIN = 2;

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
        boolean bullet = !li.ordered();
        double textX = markerX + Math.max(opt.listIndent(), mp.width() + MARKER_GAP);
        if (bullet && level >= 2) {
          // a nested bullet is a square 7 left of its text, and the text of level n starts 8 n after the left edge of the
          // item's unit: 16, 24, 32 ... (spec creole-tables 10b)
          markerX = 0;
          textX = 8 * level;
        }
        if (li.ordered()) {
          // a numbered item's text starts 4/3 of its number's width after the number; a nested level starts one
          // such unit of a plain "1." per level in (corpus Zorgviewer-seq, presc-use-case)
          double unit = piece("1.", TextStyle.PLAIN).width() * 4 / 3;
          markerX = (level - 1) * unit;
          textX = markerX + mp.width() * 4 / 3;
        }
        for (VLine v : vs) {
          // a list in a centred block (a participant head) centres each item as a unit, marker to text end (spec
          // creole-tables 10b); elsewhere the items start at the left
          v.align = opt.align() == Align.CENTER && bullet ? Align.CENTER : Align.LEFT;
          v.indent = textX;
          if (first) {
            v.marker = mp;
            v.bullet = bullet;
            v.squareBullet = bullet && level >= 2;
            v.markerX = markerX;
            v.ascent = Math.max(v.ascent, mp.ascent());
            v.descent = Math.max(v.descent, mp.height() - mp.ascent());
            first = false;
          }
          rows.add(new TextRow(v));
        }
      } else if (b instanceof RichText.Tree t) {
        java.util.Arrays.fill(counters, 0);
        rows.add(new TreeRow(line(t.runs())));
      } else if (b instanceof RichText.Rule r) {
        java.util.Arrays.fill(counters, 0);
        VLine title = null;
        if (!r.title().isEmpty()) {
          title = line(r.title());
        }
        rows.add(new RuleRow(r.kind(), title));
      } else if (b instanceof RichText.Table t) {
        java.util.Arrays.fill(counters, 0);
        for (int ri = 0; ri < t.rows().size(); ri++) {
          RichText.Row row = t.rows().get(ri);
          List<List<VLine>> cells = new ArrayList<>();
          for (RichText.Cell c : row.cells()) {
            List<VLine> lines = new ArrayList<>();
            lines.add(line(c.runs()));
            for (List<Run> extra : c.more()) {
              lines.add(line(extra));
            }
            cells.add(lines);
          }
          rows.add(new TableRow(cells, List.copyOf(row.cells()), row.background(), ri == 0,
              ri == t.rows().size() - 1));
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
      } else if (r instanceof TreeRow tr) {
        width = Math.max(width, TREE_INDENT + tr.line().width);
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
          if (tr.last()) {
            break;
          }
        }
        double[] w = new double[cols];
        for (int k = idx; k < end; k++) {
          TableRow tr = (TableRow) rows.get(k);
          for (int c = 0; c < tr.cells().size(); c++) {
            for (VLine cl : tr.cells().get(c)) {
              w[c] = Math.max(w[c], cl.width);
            }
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
    List<TextLayout.TreeMark> trees = new ArrayList<>();
    List<TextLayout.Bullet> bullets = new ArrayList<>();
    List<TextLayout.GridLine> grid = new ArrayList<>();
    List<Double> rowYs = new ArrayList<>();
    double tableTop = 0;
    double y = 0;
    double gaps = 0; // leading after sprite lines: moves the next lines down, not the block's end
    double lastCy = 0;
    // the lines of a block that is one link sit at its left edge; a linked line among plain ones is centred
    // (corpus smart-trust-phw heads "[[url Holder]]\n(as VHL Holder)"; decision 0120)
    boolean blockAllLinked = true;
    double linkRunX = Double.NaN; // where the previous line started when it was a linked one
    TextStyle.Link linkRunLink = null; // and the link it belonged to
    for (Row r0 : rows) {
      if (r0 instanceof TextRow t0 && !allLinked(t0.line()) && !isBlankLine(t0.line())) {
        blockAllLinked = false;
        break;
      }
    }
    for (int i = 0; i < rows.size(); i++) {
      Row r = rows.get(i);
      if (r instanceof TextRow tr) {
        VLine v = tr.line();
        double h = v.ascent + v.descent;
        double x;
        Align a = v.align == Align.DEFAULT ? opt.align() : v.align;
        double avail = width - v.indent;
        if (a == Align.CENTER && blockAllLinked && allLinked(v)) {
          // evidence: the oracle draws the lines of a link at the block's left edge, not centred
          x = v.indent;
        } else if (a == Align.CENTER && allLinked(v) && !Double.isNaN(linkRunX) && linkOf(v) != null
            && linkOf(v).equals(linkRunLink) && linkRunX + v.width <= width + 1e-6) {
          // the lines of a link after its first start where the first started, a leading blank counting as part of
          // the line (SEQ-38-link-multiline-blanks d; decision 1335)
          x = linkRunX;
        } else if (a == Align.CENTER) {
          x = v.indent + (avail - v.width) / 2;
        } else if (a == Align.RIGHT) {
          x = v.indent + avail - v.width;
        } else {
          x = v.indent;
        }
        if (v.marker != null && !v.bullet) {
          // the number is written before its item text (corpus Zorgviewer-seq, presc-use-case)
          texts.add(
              new TextLayout.Text(
                  v.markerX, y + v.ascent, v.marker.text(), v.marker.style(), v.marker.font(), v.marker.width()));
        }
        linkRunX = allLinked(v) ? x : Double.NaN;
        linkRunLink = allLinked(v) ? linkOf(v) : null;
        emit(v, x, y + v.ascent, texts);
        if (v.marker != null && v.bullet) {
          // evidence (corpus notes with `* item`): a round dot 5.5 into the item, centred 4.758 above the baseline
          if (v.squareBullet) {
            // top = baseline - 7.26 for 13 px text, 0.21 less per px more (spec creole-tables 10b)
            double top = y + v.ascent - (7.26 - 0.21 * (v.marker.font().size() - 13));
            bullets.add(new TextLayout.Bullet(x - 7 + 1.75, top + 1.75, true));
          } else {
            // 0.21 less per px of text size above 13 (spec creole-tables 10b: 4.76 at 13 px, 4.55 at 14 px)
            bullets.add(new TextLayout.Bullet(x - v.indent + v.markerX + 5.5,
                y + v.ascent - (4.758 - 0.212 * (v.marker.font().size() - 13))));
          }
        }
        y += h;
        if (v.gapAfter > 0 && i + 1 < rows.size()) {
          y += v.gapAfter;
          gaps += v.gapAfter;
        }
      } else if (r instanceof TreeRow tr) {
        VLine v = tr.line();
        boolean first = i == 0 || !(rows.get(i - 1) instanceof TreeRow);
        boolean last = i + 1 >= rows.size() || !(rows.get(i + 1) instanceof TreeRow);
        if (first) {
          y += TREE_GAP;
        }
        double base = y + v.ascent;
        double cy = base - 4.913;
        trees.add(new TextLayout.TreeMark(0, cy, first ? y : lastCy));
        emit(v, TREE_INDENT, base, texts);
        lastCy = cy;
        y += v.ascent + v.descent;
        if (last) {
          y += TREE_GAP;
        }
      } else if (r instanceof RuleRow rr) {
        if (rr.title() == null) {
          rules.add(new TextLayout.RuleLine(0, width, y + opt.ruleHeight() / 2, rr.kind(), texts.size()));
          y += opt.ruleHeight();
        } else {
          VLine v = rr.title();
          double h = v.ascent + v.descent;
          double tx = (width - v.width) / 2;
          emit(v, tx, y + v.ascent, texts);
          double mid = y + h / 2;
          if (tx - RULE_GAP > 0) {
            rules.add(new TextLayout.RuleLine(0, tx - RULE_GAP, mid, rr.kind(), texts.size()));
          }
          if (tx + v.width + RULE_GAP < width) {
            rules.add(new TextLayout.RuleLine(tx + v.width + RULE_GAP, width, mid, rr.kind(), texts.size()));
          }
          y += h;
        }
      } else if (r instanceof TableRow tbl) {
        double[] cols = tableCols.get(i);
        if (tbl.first()) {
          y += TABLE_MARGIN;
          tableTop = y;
          rowYs.clear();
        }
        rowYs.add(y);
        double rowH = 0;
        for (List<VLine> c : tbl.cells()) {
          double h = 0;
          for (VLine v : c) {
            h += v.ascent + v.descent;
          }
          rowH = Math.max(rowH, h);
        }
        double tableW = 0;
        for (double d : cols) {
          tableW += d;
        }
        if (tbl.background() != null && !tbl.background().isTransparent()) {
          boxes.add(new TextLayout.Box(0, y, tableW, rowH, tbl.background(), texts.size()));
        }
        double x = 0;
        for (int c = 0; c < tbl.cells().size(); c++) {
          RichText.Cell src = tbl.src().get(c);
          if (src.background() != null && !src.background().isTransparent()) {
            boxes.add(new TextLayout.Box(x, y, cols[c], rowH, src.background(), texts.size()));
          }
          double ly = y;
          for (VLine v : tbl.cells().get(c)) {
            emit(v, x, ly + v.ascent, texts, true);
            ly += v.ascent + v.descent;
          }
          x += cols[c];
        }
        y += rowH;
        if (tbl.last()) {
          // the frame is drawn after the texts of the table: the row lines, then the column lines
          rowYs.add(y);
          for (double ry : rowYs) {
            grid.add(new TextLayout.GridLine(0, ry, tableW, ry, texts.size()));
          }
          double cx = 0;
          for (int c = 0; c <= cols.length; c++) {
            grid.add(new TextLayout.GridLine(cx, tableTop, cx, y, texts.size()));
            if (c < cols.length) {
              cx += cols[c];
            }
          }
          y += TABLE_MARGIN;
        }
      }
    }
    return new TextLayout(width, y - gaps, texts, rules, boxes, trees, bullets, grid);
  }

  private static boolean isBlankLine(VLine v) {
    for (Piece p : v.pieces) {
      if (!p.text().isBlank()) {
        return false;
      }
    }
    return true;
  }

  /** The link of the line's first linked piece, or null. */
  private static TextStyle.Link linkOf(VLine v) {
    for (Piece p : v.pieces) {
      if (p.style().link() != null) {
        return p.style().link();
      }
    }
    return null;
  }

  private static boolean allLinked(VLine v) {
    if (v.pieces.isEmpty()) {
      return false;
    }
    for (Piece p : v.pieces) {
      if (p.style().link() == null && !p.text().isBlank()) {
        return false;
      }
    }
    return true;
  }

  /** Where a sprite's bottom is below the baseline: the font descent of the line's text (no leading). */
  private double spriteDescent(VLine v) {
    return v.refFont != null ? measurer.descent(v.refFont) : v.descent;
  }

  private void emit(VLine v, double x0, double lineBaseline, List<TextLayout.Text> out) {
    emit(v, x0, lineBaseline, out, false);
  }

  /** As above; in a table cell a run of blanks only is marked, the oracle writes it as no-break spaces. */
  private void emit(VLine v, double x0, double lineBaseline, List<TextLayout.Text> out, boolean cell) {
    double x = x0;
    for (Piece p : v.pieces) {
      if (p.style().icon() != null && !p.style().icon().known()) {
        continue;
      }
      if (p.style().icon() != null && p.style().icon().isSprite()) {
        // a sprite's box sits with its bottom on the bottom of the line and takes no margin (spec/sprites.md 4.4)
        out.add(new TextLayout.Text(x, lineBaseline, "", p.style(), p.font(), p.width(),
            lineBaseline + spriteDescent(v) - spriteHeight(p)));
        x += p.width();
        continue;
      }
      if (p.style().icon() != null) {
        // an icon's Text holds its box's left edge and top; it is never merged or measured
        double size = iconSize(p);
        double top = v.iconOnly ? lineBaseline - v.ascent : lineBaseline + v.descent - iconGap(p) - size;
        out.add(new TextLayout.Text(x + 1, lineBaseline, "", p.style(), p.font(), size, top));
        x += p.width();
        continue;
      }
      // runs of the line's size sit on the bottom edge; other sizes share the baseline
      double baseline = p.font().size() == v.refSize || v.sprites || cell
          ? (v.sprites ? lineBaseline + spriteDescent(v) - measurer.descent(p.font())
              : lineBaseline + v.descent - v.extra - (p.height() - p.ascent()))
          : lineBaseline;
      if (p.text().indexOf(TextMeasurer.TAB) < 0) {
        out.add(new TextLayout.Text(x, baseline, p.text(), p.style(), p.font(), p.width(),
            cell && p.text().chars().allMatch(c -> c == ' ')));
        x += p.width();
        continue;
      }
      // a tab only advances the pen to the next tab stop; it is never written
      x = x0 + tabbed(x - x0, p, out, new double[] {x0, baseline});
    }
  }

  /**
   * The distance between two tab stops: eight spaces of the run's font. That reproduces both measurements (spec
   * sequence 17.9): 32.906 for a plain 13 px run and 36.914 for a bold 14 px one. Other sizes and families follow
   * the same rule by derivation; they were not measured.
   */
  private double tabStop(FontSpec f) {
    double w = measurer.width(" ", f);
    double stop = Math.round(8000 * w) / 1000.0; // the measurements have three decimals
    if (stop > 0 && Double.isFinite(stop)) {
      return stop;
    }
    // a tiny font (or a measurer with no advance for a space) must not make the stop zero: the pen would divide by it
    return w > 0 && Double.isFinite(w) ? 8 * w : 8;
  }

  /** The pen position after a piece that starts at {@code x}: tabs move it to a stop, not by their width. */
  private double advance(double x, Piece p) {
    return p.text().indexOf(TextMeasurer.TAB) < 0 ? x + p.width() : tabbed(x, p, null, null);
  }

  /**
   * Advances {@code x} (relative to the line start) over a piece holding tabs; with {@code out} the text parts are
   * written at {@code at = {line x0, baseline}}.
   */
  private double tabbed(double x, Piece p, List<TextLayout.Text> out, double[] at) {
    String[] parts = Regex.split(p.text(), String.valueOf(TextMeasurer.TAB), -1);
    double stop = tabStop(p.font());
    for (int k = 0; k < parts.length; k++) {
      String part = parts[k];
      if (!part.isEmpty()) {
        double w = measurer.width(part, p.font());
        if (out != null) {
          out.add(new TextLayout.Text(at[0] + x, at[1], part, p.style(), p.font(), w));
        }
        x += w;
      }
      if (k < parts.length - 1) {
        x = (Math.floor(x / stop + 1e-9) + 1) * stop;
      }
    }
    return x;
  }

  // ---- lines and wrapping ----

  private Piece piece(String text, TextStyle style) {
    FontSpec f = style.apply(opt.base());
    if (style.icon() != null && style.icon().isSprite()) {
      return new Piece("", style, f, style.icon().sprite().width() * spriteScale(f, style.icon()), 0, 0);
    }
    if (style.icon() != null) {
      // an icon advances its 8s box plus a 1 px margin on each side; an unknown name takes no room
      return new Piece("", style, f, style.icon().known() ? iconSize(new Piece("", style, f, 0, 0, 0)) + 2 : 0, 0,
          0);
    }
    return new Piece(text, style, f, measurer.width(text, f), measurer.ascent(text, f),
        measurer.lineHeight(text, f));
  }

  private VLine finish(VLine v) {
    if (v.pieces.isEmpty()) {
      FontSpec f = opt.base();
      v.ascent = measurer.ascent(f);
      v.descent = measurer.lineHeight(f) - v.ascent;
      return v;
    }
    // evidence (SEQ notes with monospace runs): the line is as tall as its tallest run and the runs sit on the
    // bottom edge, each by its own descent
    double height = 0;
    boolean text = false;
    boolean icons = false;
    for (Piece p : v.pieces) {
      v.sprites |= p.style().icon() != null && p.style().icon().isSprite();
      v.width = advance(v.width, p);
      if (p.style().icon() != null) {
        icons |= p.style().icon().known();
        continue;
      }
      text = true;
      v.ascent = Math.max(v.ascent, p.ascent());
      if (p.height() > height) {
        height = p.height();
        v.refSize = p.font().size();
        v.refFont = p.font();
      }
    }
    if (text && opt.minLineHeight() > height) {
      v.extra = opt.minLineHeight() - height; // the extra is below the text; its baseline does not move
      height = opt.minLineHeight();
    }
    if (!icons) {
      if (!text) { // only unknown icons: a line as high as an empty one
        FontSpec f = opt.base();
        v.ascent = measurer.ascent(f);
        v.descent = measurer.lineHeight(f) - v.ascent;
        return v;
      }
      v.descent = height - v.ascent;
      return v;
    }
    if (text) {
      // icons (spec/openiconic.md 3.1): the line is as tall as its text, or as an icon plus its bottom gap when
      // that is more; the extra height goes above the baseline
      v.descent = height - v.ascent;
      // the font's leading: taken from the text before any sprite changes the descent, so that the order of the
      // sprites on the line does not matter
      double lead = v.refFont == null ? 0 : v.descent - measurer.descent(v.refFont);
      for (Piece p : v.pieces) {
        if (p.style().icon() != null && p.style().icon().known()) {
          if (p.style().icon().isSprite() && v.refFont != null && boxHeight(p) > v.ascent + v.descent) {
            // a sprite taller than the text: the line is the sprite's box, the baseline a font descent above its bottom
            double pure = measurer.descent(v.refFont);
            v.gapAfter = lead; // kept below the line only when another line follows
            v.descent = pure;
            v.ascent = boxHeight(p) - pure;
          }
          v.ascent = Math.max(v.ascent, boxHeight(p) + iconGap(p) - v.descent);
        }
      }
    } else {
      // only icons: the line is as high as the tallest one
      v.iconOnly = true;
      for (Piece p : v.pieces) {
        if (p.style().icon() != null && p.style().icon().known()) {
          v.ascent = Math.max(v.ascent, boxHeight(p));
        }
      }
      v.descent = 0;
    }
    return v;
  }

  /** The scale of a sprite: the font size over 13 times the {@code scale} option (spec/sprites.md 4.4). */
  private static double spriteScale(FontSpec f, TextStyle.Icon icon) {
    return f.size() / 13 * icon.scale();
  }

  /** The height of a sprite piece's box. */
  private static double spriteHeight(Piece p) {
    return p.style().icon().sprite().height() * spriteScale(p.font(), p.style().icon());
  }

  /** The height of an icon or sprite piece's box. */
  private static double boxHeight(Piece p) {
    return p.style().icon().isSprite() ? spriteHeight(p) : iconSize(p);
  }

  /** The icon piece's box size {@code 8s}, with {@code s = fontSize / 12 * multiplier}. */
  private static double iconSize(Piece p) {
    return OpenIconic.SIZE * p.font().size() / 12 * p.style().icon().scale();
  }

  /** The gap between an icon's bottom and the bottom of a line that also holds text: multiplier times size / 4. */
  private static double iconGap(Piece p) {
    if (p.style().icon().isSprite()) {
      return 0;
    }
    return p.style().icon().scale() * p.font().size() / 4;
  }

  /** One unwrapped visual line. */
  private VLine line(List<Run> runs) {
    VLine v = new VLine();
    for (Run r : runs) {
      if (!r.text().isEmpty() || r.style().icon() != null) {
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
      if (r.style().icon() != null) {
        Piece ip = piece("", r.style());
        if (r.style().icon().isSprite() && !cur.isEmpty() && curW + ip.width() > max) {
          // a sprite counts its width in the line like a word does (spec/sprites.md 6)
          out.add(close(cur));
          cur = new ArrayList<>();
          curW = 0;
        }
        cur.add(ip);
        curW += ip.width();
        continue;
      }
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
        double trimmedEnd = advance(curW, piece(trimmed, r.style()));
        if (!cur.isEmpty() && !trimmed.isEmpty() && trimmedEnd > max) {
          out.add(close(cur));
          cur = new ArrayList<>();
          curW = 0;
        }
        Piece p = piece(token, r.style());
        cur.add(p);
        curW = advance(curW, p);
        i = k;
      }
    }
    out.add(close(cur));
    return out;
  }

  /** Merges adjacent same-style pieces, drops trailing spaces of the line and measures it. */
  private VLine close(List<Piece> pieces) {
    // adjacent same-style pieces become one; the text of a run is gathered once and measured once, so a long line of
    // many words costs linear time (decision 1345)
    List<Piece> merged = new ArrayList<>();
    int n = pieces.size();
    int a = 0;
    while (a < n) {
      Piece first = pieces.get(a);
      int b = a + 1;
      if (first.style().icon() == null) {
        while (b < n && pieces.get(b).style().icon() == null && pieces.get(b).style().equals(first.style())) {
          b++;
        }
      }
      if (b - a == 1) {
        merged.add(first);
      } else {
        StringBuilder text = new StringBuilder();
        for (int k = a; k < b; k++) {
          text.append(pieces.get(k).text());
        }
        merged.add(piece(text.toString(), first.style()));
      }
      a = b;
    }
    if (!merged.isEmpty() && merged.get(merged.size() - 1).style().icon() == null) {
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
