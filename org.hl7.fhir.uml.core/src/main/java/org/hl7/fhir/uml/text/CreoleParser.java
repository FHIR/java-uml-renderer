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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.style.Color;

/**
 * Parses the Creole-like and HTML-like markup used in diagram labels into a {@link RichText}.
 *
 * <p>Inline: {@code **bold**}, {@code //italic//}, {@code ""monospace""}, {@code __underline__},
 * {@code --strike--}, {@code ~~wave~~}; tags {@code <b> <i> <u> <s> <w>}, {@code <color:c>},
 * {@code <back:c>}, {@code <size:n>}, {@code <font:name>} and {@code <font color=.. size=..>}
 * with matching close tags; links {@code [[url]]}, {@code [[url label]]},
 * {@code [[url{tip} label]]}; escapes {@code ~x} for a few special characters; {@code <U+XXXX>}
 * and {@code &#NNN;} character references. A marker without a closing partner on the same line is
 * literal text. {@code <<} stays literal (stereotype brackets are the caller's concern).
 *
 * <p>Lines: real newlines and the two-character sequences {@code \n}, {@code \l} and {@code \r}
 * end a line; {@code \l} and {@code \r} also set left and right alignment of that line.
 *
 * <p>Blocks ({@link #parse}): lines starting with {@code |} form tables ({@code |=} header cells,
 * {@code <#colour>} row and cell colours); {@code * item}, {@code ** nested}, {@code # item} are
 * list items; {@code ----}, {@code ====}, {@code ....}, {@code ____} and titled forms such as
 * {@code == title ==} are rules. {@link #parseLabel} reads inline syntax only.
 *
 * <p>Input is untrusted: parsing never throws and is linear in practice.
 */
public final class CreoleParser {

  /** Characters that {@code ~} escapes (evidence: DEF-12/a; others are kept with their tilde). */
  private static final String ESCAPABLE = "*/_-\"<[]|#=&{}";

  private static final String[] MARKS = {"**", "//", "\"\"", "__", "--", "~~"};

  private static final Pattern TAG = Regex.compile("<(/)?([a-zA-Z]+)(?:[: ]([^<>]*))?>");
  private static final Pattern ATTR = Regex.compile("(?<![a-zA-Z])([a-zA-Z]++)\\s*+=\\s*+\"?([^\"\\s>]++)\"?");
  private static final Pattern CHARREF = Regex.compile("&#([xX][0-9a-fA-F]{1,6}|[0-9]{1,7});");
  /** {@code <&name>} or {@code <&name*N>}: the multiplier is digits with an optional point (spec/openiconic.md 2). */
  private static final Pattern ICON = OpenIconic.TOKEN;
  /** The largest icon multiplier kept; a larger one is clamped (decision 1314, untrusted input). */
  private static final double MAX_ICON_SCALE = 1000;
  /**
   * {@code <$name>} with the option forms {@code {scale=2,color=red}} and {@code ,scale=2,color=red}
   * (spec/sprites.md 4.2); the options are checked by {@link #sprite}.
   */
  private static final Pattern SPRITE =
      Regex.compile("<\\$([A-Za-z0-9_-]+)(?:\\{([^{}<>]*)\\}|,([^{}<>]*))?>");
  private static final Pattern SPRITE_SCALE = Regex.compile("\\d++\\.?+\\d*+|\\.\\d++");
  private static final Pattern UNICODE = Regex.compile("<U\\+([0-9a-fA-F]{4,6})>");
  /** Exactly four of one rule character (TXT-08-legend-table-mixed/g): longer or shorter runs are text. */
  private static final Pattern RULE = Regex.compile("^\\s*([-=._])\\1{3}\\s*$");
  private static final Pattern TITLED_RULE = Regex.compile("^\\s*+(==|\\.\\.|--|__)(\\s*+)(?:(.+?)(?<!\\s)\\s*+)?\\1\\s*+$");
  private static final Pattern LIST = Regex.compile("^\\s*+([*#]++)\\s++(.*)$");
  /** A single star with no space after it is a bullet too (corpus gh-dicom-2); doubled stars stay bold. */
  private static final Pattern LIST_TIGHT = Regex.compile("^\\s*\\*([^\\s*].*)$");
  /** A row colour tag sits at the very start of the line (spec/creole-tables.md 3). */
  private static final Pattern ROW_COLOUR = Regex.compile("^<#([^>]+)>\\s*(\\|.*)$", Pattern.DOTALL);
  /** A cell colour tag follows the blanks at the start of the cell; the cell may hold several lines. */
  private static final Pattern CELL_COLOUR = Regex.compile("^ *<#([^>]+)>(.*)$", Pattern.DOTALL);

  private static final Pattern HEX6 = Regex.compile("#[0-9a-fA-F]{6}");

  private static final int MAX_LINK_DEPTH = 4;

  private CreoleParser() {}

  /** Parses text with block syntax (tables, lists, rules) and inline syntax. */
  public static RichText parse(String source) {
    return parse(source, true);
  }

  /** Bounded fallback for data furniture: keep line breaks and alignments and draw markup literally. */
  public static RichText literal(String source) {
    List<RichText.Block> lines = new ArrayList<>();
    for (Segment segment : split(source)) {
      lines.add(new RichText.Line(List.of(new Run(segment.text(), TextStyle.PLAIN)), segment.align()));
    }
    return new RichText(lines);
  }

  private static final Pattern STYLE_TAG = Regex.compile("<(/?)(b|i|u|s|w|color|size|font)\\b[^>]*>");

  /**
   * Closes the styles one line leaves open, so that they end with the line: the oracle does not carry an unclosed
   * {@code <b>} into the next line of a body or of a {@code \n} broken member.
   */
  public static String closeTags(String line) {
    int lastClose = line.lastIndexOf('>');
    if (lastClose < 0) {
      return line;
    }
    java.util.Deque<String> open = new ArrayDeque<>();
    Matcher mt = Regex.on(STYLE_TAG, line).region(0, lastClose + 1);
    while (mt.find()) {
      if (mt.group(1).isEmpty()) {
        open.push(mt.group(2));
      } else if (!open.isEmpty() && open.peek().equals(mt.group(2))) {
        open.pop();
      }
    }
    if (open.isEmpty()) {
      return line;
    }
    StringBuilder sb = new StringBuilder(line);
    while (!open.isEmpty()) {
      sb.append("</").append(open.pop()).append('>');
    }
    return sb.toString();
  }

  /** Parses a label: inline syntax and line breaks only. */
  public static RichText parseLabel(String source) {
    return parse(source, false);
  }

  /** Parses a label whose background tags recognise only six-digit hex colours (state transitions). */
  public static RichText parseLabelWithHexBackgrounds(String source) {
    return parse(source, false, new Inline(true));
  }

  /** Parses one line of inline markup into runs (no line splitting). */
  public static List<Run> parseInline(String line) {
    return new Inline().line(line, 0);
  }

  /** One line of the source; {@code brk} when it ended with the {@code \n} escape rather than a real line break. */
  private record Segment(String text, Align align, boolean brk) {
    Segment(String text, Align align) {
      this(text, align, false);
    }
  }

  private static RichText parse(String source, boolean blocks) {
    return parse(source, blocks, new Inline());
  }

  private static RichText parse(String source, boolean blocks, Inline inline) {
    List<Segment> segs = split(source == null ? "" : source);
    boolean[] closeAhead = new boolean[segs.size() + 1];
    int[] rowEnds = blocks ? new int[segs.size() + 1] : null;
    for (int k = segs.size() - 1; k >= 0; k--) {
      Segment segment = segs.get(k);
      closeAhead[k] = closeAhead[k + 1] || segment.text().contains("]]");
      if (rowEnds != null) {
        rowEnds[k] = segment.text().stripTrailing().endsWith("|") ? k + 1
            : segment.brk() ? rowEnds[k + 1] : 0;
      }
    }
    List<RichText.Block> out = new ArrayList<>();
    int i = 0;
    while (i < segs.size()) {
      String text = segs.get(i).text();
      Align align = segs.get(i).align();
      inline.laterClose = closeAhead[i + 1];
      if (blocks) {
        if (text.stripLeading().startsWith("|_")) {
          out.add(new RichText.Tree(inline.line(text.stripLeading().substring(2), 0)));
          i++;
          continue;
        }
        int rowEnd = tableRowEnd(segs, rowEnds, i);
        if (rowEnd > i) {
          List<RichText.Row> rows = new ArrayList<>();
          while (rowEnd > i) {
            StringBuilder sb = new StringBuilder(segs.get(i).text());
            for (int k = i + 1; k < rowEnd; k++) {
              // a cell broken with the \n escape: its further lines belong to the row
              sb.append('\n').append(segs.get(k).text());
            }
            rows.add(tableRow(sb.toString(), inline));
            i = rowEnd;
            rowEnd = tableRowEnd(segs, rowEnds, i);
          }
          out.add(new RichText.Table(rows));
          continue;
        }
        Matcher lm = Regex.on(LIST, text);
        // a blank before doubled stars makes them bold markers, not a nested bullet (corpus usecase-dispense)
        if (lm.matches() && !(Character.isWhitespace(text.charAt(0)) && lm.group(1).length() > 1
            && lm.group(1).charAt(0) == '*')) {
          String marks = lm.group(1);
          out.add(
              new RichText.ListItem(
                  marks.length(), marks.charAt(0) == '#', inline.line(lm.group(2), 0)));
          i++;
          continue;
        }
        Matcher tight = Regex.on(LIST_TIGHT, text);
        if (tight.matches()) {
          out.add(new RichText.ListItem(1, false, inline.line(tight.group(1), 0)));
          i++;
          continue;
        }
        if (text.length() > 1 && text.charAt(0) == '=' && text.charAt(1) != '=' && !text.substring(1).isBlank()) {
          // a heading: bold, four larger than the base (participant bodies; spec/sequence 2.4)
          Inline h = new Inline();
          h.cur = TextStyle.PLAIN.withBold(true).withSize(-4.0);
          out.add(new RichText.Line(h.line(text.substring(1).strip(), 0), align));
          i++;
          continue;
        }
        Matcher rm = Regex.on(RULE, text);
        if (rm.matches()) {
          out.add(new RichText.Rule(rm.group(1).charAt(0), List.of()));
          i++;
          continue;
        }
        Matcher tm = Regex.on(TITLED_RULE, text);
        // a "title" made of the rule's own character is a run of it: "-----" is a struck "-"
        String title = tm.matches() ? ruleTitle(tm) : null;
        if (title != null && !title.chars().allMatch(ch -> ch == tm.group(1).charAt(0))) {
          out.add(new RichText.Rule(tm.group(1).charAt(0), inline.line(title, 0)));
          i++;
          continue;
        }
        if (text.startsWith("== ") && !text.substring(3).isBlank()) {
          // a second-level heading with no closing marks: bold, two larger than the base
          // (TXT-14-icon-creole/b-list-heading: a 15 px bold line in a 13 px note)
          Inline h = new Inline();
          h.cur = TextStyle.PLAIN.withBold(true).withSize(-2.0);
          out.add(new RichText.Line(h.line(text.substring(3).strip(), 0), align));
          i++;
          continue;
        }
      }
      out.add(new RichText.Line(inline.line(text, 0), align));
      i++;
    }
    return new RichText(out);
  }

  private static String ruleTitle(Matcher rule) {
    if (rule.group(3) != null) {
      return rule.group(3);
    }
    // An all-blank title originally borrowed the last blank that could match dot.
    String blanks = rule.group(2);
    for (int i = blanks.length() - 1; i >= 0; i--) {
      char c = blanks.charAt(i);
      if (c != '\r' && c != '\n') {
        return Character.toString(c);
      }
    }
    return null;
  }

  /**
   * The index after the last source line of the table row that starts at {@code from}, or {@code from} when the
   * line is not a table row. A row starts with a bar (or a colour tag and a bar) and ends with a bar; a real line
   * break ends it, only the {@code \n} escape lets a cell run on (spec/creole-tables.md 1).
   */
  private static int tableRowEnd(List<Segment> segs, int[] rowEnds, int from) {
    return rowEnds[from] > from && isTableStart(segs.get(from).text()) ? rowEnds[from] : from;
  }

  private static boolean isTableStart(String text) {
    return text.stripLeading().startsWith("|") || Regex.on(ROW_COLOUR, text).matches();
  }

  /** The colour named by a tag body; only the first of a comma list counts (spec/creole-tables.md 3). */
  private static Optional<Color> tagColour(String spec) {
    int comma = spec.indexOf(',');
    return Color.parse(comma < 0 ? spec : spec.substring(0, comma));
  }

  private static RichText.Row tableRow(String text, Inline inline) {
    Color rowColor = null;
    Matcher rc = Regex.on(ROW_COLOUR, text);
    String body = text.stripLeading();
    if (rc.matches()) {
      rowColor = tagColour(rc.group(1)).orElse(null);
      body = rc.group(2);
    }
    body = body.stripTrailing();
    // body starts and ends with '|'; cells are separated by '|' (a '~|' is a literal bar)
    List<String> cells = new ArrayList<>();
    StringBuilder cur = new StringBuilder();
    for (int k = 1; k < body.length(); k++) {
      char c = body.charAt(k);
      if (c == '~' && k + 1 < body.length() && body.charAt(k + 1) == '|') {
        cur.append("~|");
        k++;
      } else if (c == '|') {
        cells.add(cur.toString());
        cur.setLength(0);
      } else {
        cur.append(c);
      }
    }
    if (cur.length() > 0) {
      cells.add(cur.toString());
    }
    List<RichText.Cell> out = new ArrayList<>();
    for (String raw : cells) {
      if (raw.isEmpty()) {
        continue; // nothing between two bars: no cell
      }
      // the cell keeps its blanks: they are content (spec/creole-tables.md 2)
      String t = raw;
      boolean header = false;
      if (t.startsWith("=")) {
        header = true;
        t = t.substring(1);
      }
      Color bg = null;
      Matcher cc = Regex.on(CELL_COLOUR, t);
      if (cc.matches()) {
        Optional<Color> c = tagColour(cc.group(1));
        if (c.isPresent()) {
          bg = c.get();
          t = cc.group(2); // the tag and the blanks before it go, the rest stays
          if (t.isEmpty()) {
            t = " ";
          }
        }
      }
      String[] lines = Regex.split(t, "\n", -1);
      List<Run> runs = inline.line(lines[0], 0);
      List<List<Run>> more = new ArrayList<>();
      for (int k = 1; k < lines.length; k++) {
        // a continuation line with nothing on it still holds one blank (spec/creole-tables.md 4)
        more.add(inline.line(lines[k].isEmpty() ? " " : lines[k], 0));
      }
      if (header) {
        List<Run> bold = new ArrayList<>();
        for (Run r : runs) {
          bold.add(new Run(r.text(), r.style().withBold(true)));
        }
        runs = bold;
        List<List<Run>> boldMore = new ArrayList<>();
        for (List<Run> extra : more) {
          List<Run> b = new ArrayList<>();
          for (Run r : extra) {
            b.add(new Run(r.text(), r.style().withBold(true)));
          }
          boldMore.add(b);
        }
        more = boldMore;
      }
      out.add(new RichText.Cell(runs, header, bg, more));
    }
    return new RichText.Row(rowColor, out);
  }

  /** Splits into lines at real newlines and at the sequences \n, \l, \r (unless tilde-escaped). */
  private static List<Segment> split(String s) {
    List<Segment> out = new ArrayList<>();
    StringBuilder cur = new StringBuilder();
    int n = s.length();
    boolean terminated = false;
    for (int i = 0; i < n; i++) {
      char c = s.charAt(i);
      terminated = false;
      if (c == '\r' && i + 1 < n && s.charAt(i + 1) == '\n') {
        continue;
      }
      if (c == '\n' || c == '\r') {
        out.add(new Segment(cur.toString(), Align.DEFAULT));
        cur.setLength(0);
        terminated = true;
        continue;
      }
      if (c == '~' && i + 2 < n && s.charAt(i + 1) == '\\' && "nlr".indexOf(s.charAt(i + 2)) >= 0) {
        cur.append('\\').append(s.charAt(i + 2));
        i += 2;
        continue;
      }
      if (c == '\\' && i + 1 < n && s.charAt(i + 1) == 't') {
        cur.append(TextMeasurer.TAB);
        i++;
        continue;
      }
      if (c == '\\' && i + 1 < n && "nlr".indexOf(s.charAt(i + 1)) >= 0) {
        char k = s.charAt(i + 1);
        out.add(new Segment(cur.toString(), k == 'l' ? Align.LEFT : k == 'r' ? Align.RIGHT : Align.DEFAULT, k == 'n'));
        cur.setLength(0);
        i++;
        terminated = true;
        continue;
      }
      cur.append(c);
    }
    if (cur.length() > 0 || !terminated) {
      out.add(new Segment(cur.toString(), Align.DEFAULT));
    }
    if (out.size() == 1 && out.get(0).text().isEmpty() && s.isEmpty()) {
      return new ArrayList<>();
    }
    return out;
  }

  /** Inline parser; keeps open tags across lines of one parse. */
  private static final class Inline {
    private static final String LITERAL_BACK = "literal-back";

    private final boolean hexBackgroundsOnly;
    private TextStyle cur = TextStyle.PLAIN;
    private final Deque<Object[]> tags = new ArrayDeque<>();
    /** Whether a later line of the text holds a {@code ]]}; a link may then run over several lines. */
    boolean laterClose;
    /** The style to restore when a link that spans lines closes; null when no such link is open. */
    private TextStyle openLinkSaved;

    Inline() {
      this(false);
    }

    Inline(boolean hexBackgroundsOnly) {
      this.hexBackgroundsOnly = hexBackgroundsOnly;
    }

    List<Run> line(String s, int depth) {
      List<Run> out = new ArrayList<>();
      if (openLinkSaved != null && depth == 0) {
        int e = linkClose(s, 0);
        out.addAll(line(e < 0 ? s : s.substring(0, e), depth + 1));
        if (e >= 0) {
          cur = openLinkSaved;
          openLinkSaved = null;
          out.addAll(line(s.substring(e + 2), 0));
        }
        return merge(out);
      }
      if (depth == 0 && cur.color() != null) {
        cur = cur.withColor(null); // a colour tag does not span lines (decision 0060)
      }
      StringBuilder buf = new StringBuilder();
      boolean[] active = new boolean[MARKS.length];
      int[] openAt = new int[MARKS.length];
      int nextLinkClose = 0;
      int nextLinkOpen = 0;
      int n = s.length();
      int i = 0;
      while (i < n) {
        char c = s.charAt(i);
        // a tilde does not escape an icon: it is dropped and the icon is drawn
        if (c == '~' && i + 2 < n && s.charAt(i + 1) == '<' && s.charAt(i + 2) == '&'
            && Regex.on(ICON, s).region(i + 1, n).lookingAt()) {
          i++;
          continue;
        }
        // escapes
        if (c == '~' && i + 1 < n && ESCAPABLE.indexOf(s.charAt(i + 1)) >= 0) {
          buf.append(s.charAt(i + 1));
          i += 2;
          continue;
        }
        // character references
        if (c == '&' && i + 1 < n && s.charAt(i + 1) == '#') {
          Matcher m = Regex.on(CHARREF, s).region(i, n);
          if (m.lookingAt()) {
            int cp = codePoint(m.group(1));
            if (cp > 0) {
              buf.appendCodePoint(cp);
              i = m.end();
              continue;
            }
          }
        }
        // markers
        int mk = marker(s, i);
        if (mk >= 0) {
          if (active[mk] && i == openAt[mk]) {
            // a marked run holds at least one character: "-----" is a struck "-" (TXT-08-legend-table-mixed/g)
            buf.append(c);
            i++;
            continue;
          }
          if (active[mk]) {
            flush(out, buf);
            cur = toggle(cur, mk, false);
            active[mk] = false;
            i += 2;
            continue;
          }
          if (s.indexOf(MARKS[mk], i + 3) > 0) {
            flush(out, buf);
            cur = toggle(cur, mk, true);
            active[mk] = true;
            i += 2;
            openAt[mk] = i;
            continue;
          }
          buf.append(MARKS[mk]);
          i += 2;
          continue;
        }
        if (c == '<') {
          if (i + 1 < n && s.charAt(i + 1) == '<') {
            buf.append("<<");
            i += 2;
            continue;
          }
          Matcher im = Regex.on(ICON, s).region(i, n);
          if (im.lookingAt()) {
            icon(im, out, buf);
            i = im.end();
            continue;
          }
          Matcher sm = Regex.on(SPRITE, s).region(i, n);
          if (sm.lookingAt() && sprite(sm, out, buf)) {
            i = sm.end();
            continue;
          }
          Matcher um = Regex.on(UNICODE, s).region(i, n);
          if (um.lookingAt()) {
            int cp = codePoint("x" + um.group(1));
            if (cp > 0) {
              buf.appendCodePoint(cp);
              i = um.end();
              continue;
            }
          }
          Matcher tm = Regex.on(TAG, s).region(i, n);
          if (tm.lookingAt() && applyTag(tm, out, buf)) {
            i = tm.end();
            continue;
          }
        }
        if (c == '[' && i + 1 < n && s.charAt(i + 1) == '[' && depth < MAX_LINK_DEPTH) {
          int from = i + 2;
          if (nextLinkClose >= 0 && nextLinkClose < from) {
            nextLinkClose = linkClose(s, from);
          }
          if (nextLinkOpen >= 0 && nextLinkOpen < from) {
            nextLinkOpen = s.indexOf("[[", from);
          }
          if (nextLinkClose >= 0 && (nextLinkOpen < 0 || nextLinkOpen > nextLinkClose)
              && link(s.substring(from, nextLinkClose), out, buf, depth)) {
            i = nextLinkClose + 2;
            continue;
          }
          if (nextLinkClose < 0 && nextLinkOpen < 0 && depth == 0 && laterClose && openLink(s.substring(from), out, buf)) {
            i = n;
            continue;
          }
        }
        buf.append(c);
        i++;
      }
      flush(out, buf);
      return merge(out);
    }

    /** An icon run; a name that is not in the bundled set draws nothing (spec/openiconic.md 6). */
    private void icon(Matcher m, List<Run> out, StringBuilder buf) {
      String name = m.group(1);
      double scale = 1;
      if (m.group(2) != null) {
        try {
          scale = Math.min(Double.parseDouble(m.group(2)), MAX_ICON_SCALE);
        } catch (NumberFormatException e) {
          return;
        }
      }
      // an unknown name keeps its (empty) run: it draws nothing and takes no room, but it splits the text around it
      // into two runs as the reference output does
      flush(out, buf);
      out.add(new Run("", cur.withIcon(new TextStyle.Icon(name, scale))));
    }

    /**
     * A sprite run. A well-formed token with an undefined name draws nothing and is dropped; a token whose options
     * are not understood (an unknown key, a negative or non-numeric scale) is not a token and stays literal text:
     * false is returned then (spec/sprites.md 4.2).
     */
    private boolean sprite(Matcher m, List<Run> out, StringBuilder buf) {
      double scale = 1;
      String color = null;
      String opts = m.group(2) != null ? m.group(2) : m.group(3);
      if (opts != null) {
        for (String opt : Regex.split(opts, ",", -1)) {
          int eq = opt.indexOf('=');
          if (eq <= 0) {
            return false;
          }
          String key = opt.substring(0, eq).strip();
          String val = opt.substring(eq + 1).strip();
          if (key.equals("scale") && Regex.on(SPRITE_SCALE, val).matches()) {
            scale = Math.min(Double.parseDouble(val), MAX_ICON_SCALE);
          } else if (key.equals("color") && !val.isEmpty()) {
            color = Sprite.colourOption(val);
          } else {
            return false;
          }
        }
      }
      Sprite sp = SpriteSet.current().find(m.group(1));
      if (sp != null) {
        flush(out, buf);
        out.add(new Run("", cur.withIcon(new TextStyle.Icon(m.group(1), scale, sp, color))));
      }
      return true;
    }

    /** The index of the {@code ]]} that closes a link, skipping a bracket escaped with a tilde; -1 when none. */
    private static int linkClose(String s, int from) {
      int e = s.indexOf("]]", from);
      while (e > 0 && s.charAt(e - 1) == '~') {
        e = s.indexOf("]]", e + 1);
      }
      return e;
    }

    private boolean link(String body, List<Run> out, StringBuilder buf, int depth) {
      String[] h = linkHead(body);
      if (h == null) {
        return false;
      }
      flush(out, buf);
      TextStyle saved = cur;
      cur = cur.withLink(new TextStyle.Link(h[0], h[1]));
      out.addAll(line(h[2], depth + 1));
      cur = saved;
      return true;
    }

    /** Starts a link whose closing brackets are on a later line; the rest of this line is its label. */
    private boolean openLink(String body, List<Run> out, StringBuilder buf) {
      String[] h = linkHead(body);
      if (h == null) {
        return false;
      }
      flush(out, buf);
      openLinkSaved = cur;
      cur = cur.withLink(new TextStyle.Link(h[0], h[1]));
      out.addAll(line(h[2], 1));
      return true;
    }

    /** Splits link text into url, tooltip (or null) and label; null when it is not a link. */
    private static String[] linkHead(String body) {
      // the label keeps its trailing space (it widens the node, corpus HL7-cz img-order)
      String t = body.stripLeading();
      int k = 0;
      while (k < t.length() && !Character.isWhitespace(t.charAt(k)) && t.charAt(k) != '{') {
        k++;
      }
      if (k == 0) {
        return null;
      }
      String url = t.substring(0, k);
      String tip = null;
      String rest = t.substring(k);
      if (rest.startsWith("{")) {
        int close = rest.indexOf('}');
        if (close < 0) {
          return null;
        }
        tip = rest.substring(1, close);
        rest = rest.substring(close + 1);
      }
      String label = rest.stripLeading();
      if (label.isBlank()) {
        label = url;
      }
      return new String[] {url, tip, label};
    }

    private boolean applyTag(Matcher m, List<Run> out, StringBuilder buf) {
      boolean closing = m.group(1) != null;
      String name = m.group(2).toLowerCase(Locale.ROOT);
      String arg = m.group(3);
      if (closing) {
        if (arg != null || !isTagName(name)) {
          return false;
        }
        Object[] found = null;
        for (Object[] t : tags) {
          if (t[0].equals(name) || name.equals("back") && LITERAL_BACK.equals(t[0])) {
            found = t;
            break;
          }
        }
        if (found == null) {
          return false;
        }
        if (LITERAL_BACK.equals(found[0])) {
          // This close belongs to a literal opening tag, even inside a coloured span.
          tags.remove(found);
          buf.append(m.group());
          return true;
        }
        flush(out, buf);
        for (var entries = tags.iterator(); entries.hasNext();) {
          Object[] top = entries.next();
          if (LITERAL_BACK.equals(top[0])) {
            // Literal background pairs do not participate in style unwinding.
            continue;
          }
          entries.remove();
          if (top == found) {
            cur = (TextStyle) top[1];
            break;
          }
        }
        return true;
      }
      if (name.equals("img") && arg != null) {
        // no image files are read: the reference draws a monospace placeholder for an image it cannot decode
        flush(out, buf);
        out.add(new Run("(Cannot decode)", cur.withMono(true)));
        return true;
      }
      TextStyle next;
      switch (name) {
        case "b":
          next = arg == null ? cur.withBold(true) : null;
          break;
        case "i":
          next = arg == null ? cur.withItalic(true) : null;
          break;
        case "u":
          next = arg == null ? cur.withUnderline(true) : null;
          break;
        case "s":
          next = arg == null ? cur.withStrike(true) : null;
          break;
        case "w":
          next = arg == null ? cur.withWave(true) : null;
          break;
        case "color":
          next = arg == null ? null : colorOf(arg).map(cur::withColor).orElse(null);
          break;
        case "back":
          if (hexBackgroundsOnly && (arg == null || !Regex.on(HEX6, arg.strip()).matches())) {
            if (tags.size() < 256) {
              tags.push(new Object[] {LITERAL_BACK, cur});
            }
            buf.append(m.group());
            return true;
          }
          next = arg == null ? null : backColourOf(arg).map(cur::withBackground).orElse(null);
          break;
        case "size":
          next = arg == null ? null : sizeOf(arg).map(cur::withSize).orElse(null);
          break;
        case "font":
          next = arg == null ? null : fontOf(arg);
          break;
        default:
          next = null;
      }
      if (next == null) {
        return false;
      }
      flush(out, buf);
      if (tags.size() < 256) {
        tags.push(new Object[] {name, cur});
      }
      cur = next;
      return true;
    }

    private TextStyle fontOf(String arg) {
      if (arg.indexOf('=') < 0) {
        String f = arg.strip();
        return f.isEmpty() ? null : cur.withFamily(f);
      }
      TextStyle s = cur;
      boolean any = false;
      Matcher am = Regex.on(ATTR, arg);
      while (am.find()) {
        String key = am.group(1).toLowerCase(Locale.ROOT);
        String val = am.group(2);
        if (key.equals("color")) {
          Optional<Color> c = colorOf(val);
          if (c.isPresent()) {
            s = s.withColor(c.get());
            any = true;
          }
        } else if (key.equals("size")) {
          Optional<Double> d = sizeOf(val);
          if (d.isPresent()) {
            s = s.withSize(d.get());
            any = true;
          }
        } else if (key.equals("face")) {
          s = s.withFamily(val);
          any = true;
        }
      }
      return any ? s : null;
    }

    private static Optional<Color> colorOf(String arg) {
      return Color.parse(arg.strip());
    }

    /**
     * The colour of a {@code <back:...>} tag: a name or {@code #RRGGBB}. A {@code #} followed by a name or by three
     * hex digits is not recognised and the tag stays text (spec/creole-tables.md 7).
     */
    private static Optional<Color> backColourOf(String arg) {
      String a = arg.strip();
      if (a.startsWith("#") && !Regex.on(HEX6, a).matches()) {
        return Optional.empty();
      }
      return Color.parse(a);
    }

    private static Optional<Double> sizeOf(String arg) {
      try {
        double d = Double.parseDouble(arg.strip());
        return d > 0 && d <= 1000 ? Optional.of(d) : Optional.empty();
      } catch (NumberFormatException e) {
        return Optional.empty();
      }
    }

    private static boolean isTagName(String n) {
      switch (n) {
        case "b":
        case "i":
        case "u":
        case "s":
        case "w":
        case "color":
        case "back":
        case "size":
        case "font":
          return true;
        default:
          return false;
      }
    }

    private static int marker(String s, int i) {
      if (i + 1 >= s.length()) {
        return -1;
      }
      char c = s.charAt(i);
      if (s.charAt(i + 1) != c) {
        return -1;
      }
      for (int k = 0; k < MARKS.length; k++) {
        if (MARKS[k].charAt(0) == c) {
          return k;
        }
      }
      return -1;
    }

    private static TextStyle toggle(TextStyle st, int mark, boolean on) {
      switch (mark) {
        case 0:
          return st.withBold(on);
        case 1:
          return st.withItalic(on);
        case 2:
          return st.withMono(on);
        case 3:
          return st.withUnderline(on);
        case 4:
          return st.withStrike(on);
        default:
          return st.withWave(on);
      }
    }

    private void flush(List<Run> out, StringBuilder buf) {
      if (buf.length() > 0) {
        out.add(new Run(buf.toString(), cur));
        buf.setLength(0);
      }
    }

    private static List<Run> merge(List<Run> runs) {
      List<Run> out = new ArrayList<>();
      for (Run r : runs) {
        if (!out.isEmpty() && r.style().icon() == null && out.get(out.size() - 1).style().equals(r.style())) {
          Run prev = out.remove(out.size() - 1);
          out.add(new Run(prev.text() + r.text(), prev.style()));
        } else {
          out.add(r);
        }
      }
      return out;
    }

    private static int codePoint(String ref) {
      try {
        int cp =
            ref.startsWith("x") || ref.startsWith("X")
                ? Integer.parseInt(ref.substring(1), 16)
                : Integer.parseInt(ref);
        if (cp <= 0 || cp > 0x10FFFF || (cp >= 0xD800 && cp <= 0xDFFF)) {
          return -1;
        }
        return cp;
      } catch (NumberFormatException e) {
        return -1;
      }
    }
  }
}
