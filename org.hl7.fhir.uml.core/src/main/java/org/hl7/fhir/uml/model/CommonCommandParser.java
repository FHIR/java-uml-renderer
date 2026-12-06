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
package org.hl7.fhir.uml.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.model.CommonCommands.FurnitureText;
import org.hl7.fhir.uml.model.CommonCommands.HAlign;
import org.hl7.fhir.uml.model.CommonCommands.Legend;
import org.hl7.fhir.uml.model.CommonCommands.VAlign;
import org.hl7.fhir.uml.model.CommonCommands.Visibility;

/**
 * Recognises the common commands one expanded line at a time (the dispatcher offers every line
 * here, as it does to the skinparam reader). {@link #accept} returns true when it consumed the
 * line, including every line of a block such as {@code legend ... end legend}. Later statements of
 * the same kind replace earlier ones. {@code skinparam} lines are not handled here; the
 * {@code style} package reads them.
 */
public final class CommonCommandParser {

  private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
  // A payload ends before its trailing blanks. Only try a trailing blank run once, at its beginning.
  private static final String TEXT = "((?:.*(?<!\\s))?)";
  private static final Pattern TITLE = Regex.compile("^\\s*+title(?:(?:\\s*+:\\s*+|\\s++)" + TEXT + ")?\\s*+$", FLAGS);
  private static final Pattern CAPTION = Regex.compile("^\\s*+caption(?:\\s++" + TEXT + ")?\\s*+$", FLAGS);
  private static final Pattern HEADER_FOOTER = Regex
      .compile("^\\s*+(?:(left|right|center)\\s++)?(header|footer)(?:\\s++" + TEXT + ")?\\s*+$", FLAGS);
  private static final Pattern LEGEND = Regex.compile(
      "^\\s*+legend(?:\\s++(top|bottom))?(?:\\s++(left|right|center))?\\s*+$", FLAGS);
  private static final Pattern SCALE = Regex.compile("^\\s*+scale\\s++" + TEXT + "\\s*+$", FLAGS);
  private static final Pattern HIDE_SHOW = Regex.compile("^\\s*+(hide|show)\\s++" + TEXT + "\\s*+$", FLAGS);
  private static final Pattern NUMBER = Regex.compile("[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+");
  private static final Pattern SCALE_FORM = Regex.compile(
      "^(max\\s+)?(" + NUMBER.pattern() + ")(?:\\s+(width|height)|\\s*[*x]\\s*(" + NUMBER.pattern()
          + ")|\\s*/\\s*(" + NUMBER.pattern() + "))?$", FLAGS);

  /** A warning about a command that could not be used. */
  public record CommandWarning(int line, String message) {}

  private FurnitureText title;
  private FurnitureText header;
  private FurnitureText footer;
  private FurnitureText caption;
  private Legend legend;
  private ScaleSpec scale;
  private final List<Visibility> visibilities = new ArrayList<>();
  private final List<CommandWarning> warnings = new ArrayList<>();

  // open block
  private String blockKind;
  private int blockLine;
  private HAlign blockAlign;
  private VAlign blockVertical;
  private final List<String> blockLines = new ArrayList<>();

  /** Offers one line; true when it belongs to a common command. */
  public boolean accept(int lineNo, String line) {
    if (blockKind != null) {
      if (isBlockEnd(line)) {
        closeBlock();
      } else {
        // a title line keeps its trailing blanks: they count for the width, not for the drawing (decision 0090)
        // a legend keeps its indentation relative to its least indented line (decision 0322)
        blockLines.add("title".equals(blockKind) ? line.stripLeading()
            : "legend".equals(blockKind) ? line.stripTrailing() : line.strip());
      }
      return true;
    }
    Matcher m = Regex.on(TITLE, line);
    if (m.matches()) {
      single("title", lineNo, null, null, m.group(1));
      return true;
    }
    m = Regex.on(CAPTION, line);
    if (m.matches()) {
      single("caption", lineNo, null, null, m.group(1));
      return true;
    }
    m = Regex.on(HEADER_FOOTER, line);
    if (m.matches()) {
      single(m.group(2).toLowerCase(Locale.ROOT), lineNo, align(m.group(1)), null, m.group(3));
      return true;
    }
    m = Regex.on(LEGEND, line);
    if (m.matches()) {
      open("legend", lineNo, align(m.group(2)), vertical(m.group(1)));
      return true;
    }
    m = Regex.on(SCALE, line);
    if (m.matches() && parseScale(lineNo, m.group(1))) {
      return true;
    }
    m = Regex.on(HIDE_SHOW, line);
    if (m.matches()) {
      String target = m.group(2);
      if (target.isEmpty()) {
        // The old required payload could borrow one dot-matching blank after the required separator.
        int first = m.end(1) + 1;
        while (first < line.length() && (line.charAt(first) == '\r' || line.charAt(first) == '\n')) {
          first++;
        }
        if (first == line.length()) {
          return false;
        }
        target = " ";
      }
      visibilities.add(new Visibility(m.group(1).equalsIgnoreCase("show"),
          Regex.replaceAll(target.toLowerCase(Locale.ROOT), "\\s+", " ")));
      return true;
    }
    return false;
  }

  /** Call at the end of input; reports an unterminated block and keeps what it collected. */
  public void finish() {
    if (blockKind != null) {
      warnings.add(new CommandWarning(blockLine, blockKind + " block is not closed"));
      closeBlock();
    }
  }

  /** The commands collected so far. */
  public CommonCommands build() {
    return new CommonCommands(title, header, footer, caption, legend, scale, visibilities);
  }

  public List<CommandWarning> warnings() {
    return List.copyOf(warnings);
  }

  private void single(String kind, int lineNo, HAlign align, VAlign vertical, String text) {
    if (text == null || text.isEmpty()) {
      open(kind, lineNo, align, vertical);
    } else {
      store(kind, new FurnitureText(text, align, lineNo));
    }
  }

  private void open(String kind, int lineNo, HAlign align, VAlign vertical) {
    blockKind = kind;
    blockLine = lineNo;
    blockAlign = align;
    blockVertical = vertical;
    blockLines.clear();
  }

  private boolean isBlockEnd(String line) {
    String t = Regex.replaceAll(line.strip().toLowerCase(Locale.ROOT), "\\s+", " ");
    return t.equals("end " + blockKind) || t.equals("end" + blockKind);
  }

  private void closeBlock() {
    int from = 0;
    int to = blockLines.size();
    while (from < to && blockLines.get(from).isBlank()) {
      from++;
    }
    while (to > from && blockLines.get(to - 1).isBlank()) {
      to--;
    }
    List<String> kept = blockLines.subList(from, to);
    if (blockKind.equals("legend")) {
      kept = dedent(kept);
    }
    String text = String.join("\n", kept);
    if ((blockKind.equals("title") || blockKind.equals("legend")) && to < blockLines.size() && to > from) {
      text += "\n"; // a blank last line of a title or legend still takes a line (decision 0060, corpus HL7-cz)
    }
    if (blockKind.equals("legend")) {
      legend = new Legend(text, blockVertical == null ? VAlign.BOTTOM : blockVertical,
          blockAlign == null ? HAlign.CENTER : blockAlign, blockLine);
    } else {
      store(blockKind, new FurnitureText(text, blockAlign, blockLine));
    }
    blockKind = null;
    blockLines.clear();
  }

  private static List<String> dedent(List<String> lines) {
    int common = Integer.MAX_VALUE;
    for (String l : lines) {
      if (!l.isBlank()) {
        common = Math.min(common, l.length() - l.stripLeading().length());
      }
    }
    List<String> out = new ArrayList<>();
    for (String l : lines) {
      out.add(l.isBlank() || common == Integer.MAX_VALUE ? l.strip() : l.substring(common));
    }
    return out;
  }

  private void store(String kind, FurnitureText t) {
    switch (kind) {
      case "title":
        title = new FurnitureText(titleText(t.text()), t.align(), t.sourceLine());
        break;
      case "header":
        header = new FurnitureText(unquoteText(t.text()), t.align(), t.sourceLine());
        break;
      case "footer":
        footer = new FurnitureText(unquoteText(t.text()), t.align(), t.sourceLine());
        break;
      default:
        caption = new FurnitureText(unquoteText(t.text()), t.align(), t.sourceLine());
        break;
    }
  }

  /**
   * A title as the oracle shows it (corpus evidence): one pair of quotes around the whole text is dropped and an en
   * dash is written as a hyphen.
   */
  static String titleText(String text) {
    return unquoteText(text).replace('\u2013', '-');
  }

  /** One pair of double quotes round the whole text is dropped; an unclosed or inner quote stays (class.md 15.6). */
  static String unquoteText(String text) {
    String t = text;
    if (t.length() >= 2 && t.startsWith("\"") && t.endsWith("\"") && t.indexOf('"', 1) == t.length() - 1) {
      t = t.substring(1, t.length() - 1);
    }
    return t;
  }

  /**
   * Whether a line that starts with the word {@code scale} is one of the statement's forms. A bare {@code scale} is
   * not (nothing follows the word), and neither is a stray word, {@code 100width}, {@code 1e2} or a minus sign: the
   * oracle rejects the whole block for those (COM-10 err-*), so the family parsers report the line as a syntax
   * error instead of keeping it as a directive.
   */
  public static boolean isScaleStatement(String line) {
    Matcher m = Regex.on(SCALE, line);
    return m.matches() && Regex.on(SCALE_FORM, m.group(1)).matches();
  }

  /**
   * Whether a line starting with the word {@code scale} is, in the oracle's reading, the link {@code scale - 3} (a
   * name, a minus sign, a name) and no statement at all (spec scale.md 11). Class, object, description and sequence
   * blocks then draw two elements and a link; state, activity and mindmap blocks fail on the next line.
   */
  public static boolean isScaleLink(String line) {
    String t = line.strip();
    return t.length() > 5 && t.regionMatches(true, 0, "scale", 0, 5) && Character.isWhitespace(t.charAt(5))
        && t.substring(6).strip().startsWith("-") && !isScaleStatement(t);
  }

  /**
   * Whether a line is the link {@code scale - 3} as the first statement that decides the diagram family: a {@link
   * #isScaleLink scale link} whose minus sign is followed (after spaces) by a name, as in the probes ({@code scale -3},
   * spec scale.md 11). {@code scale -> Bob}, {@code scale --> Bob} or {@code scale -[#red]> Bob} is an arrow from an
   * element called {@code scale}, which in a sequence block is a message; the probes do not decide those, so they are
   * left to the family parsers (decision 1367).
   */
  public static boolean isScaleLinkFirst(String line) {
    if (!isScaleLink(line)) {
      return false;
    }
    String t = line.strip();
    String after = t.substring(t.indexOf('-', 5) + 1).stripLeading();
    if (after.isEmpty()) {
      return false;
    }
    char c = after.charAt(0);
    return Character.isLetterOrDigit(c) || c == '_' || c == '"';
  }

  /**
   * What the oracle says about a line that starts with the word {@code scale} and is not a link: null when the
   * statement is fine, {@code "Syntax Error?"} for a bare {@code scale}, a stray word, {@code scale 2 x} and the like,
   * {@code "Use a nonzero scale factor"} for {@code scale 0} (a plain factor; {@code scale 0 width} is accepted). The error
   * is at the statement's own line in every family (spec scale.md 11, errors.md 10).
   */
  public static String scaleProblem(String line) {
    String t = line.strip();
    if (t.equalsIgnoreCase("scale")) {
      return "Syntax Error?";
    }
    if (isScaleLink(t)) {
      return null;
    }
    Matcher m = Regex.on(SCALE, t);
    if (!m.matches()) {
      return null; // not a scale statement at all ("scalefoo")
    }
    Matcher f = Regex.on(SCALE_FORM, m.group(1));
    if (!f.matches()) {
      return "Syntax Error?";
    }
    boolean plain = f.group(3) == null && f.group(4) == null && f.group(5) == null;
    return plain && Double.parseDouble(f.group(2)) == 0 ? "Use a nonzero scale factor" : null;
  }

  /**
   * Reads the body of a scale statement. False when it is not one of the forms (a stray word, {@code 100width},
   * {@code 1e2}, a minus sign): the oracle rejects the whole block there (COM-10 err-*), so the line is left to the
   * family parser, which reports it as it does any unknown line.
   */
  private boolean parseScale(int lineNo, String body) {
    Matcher m = Regex.on(SCALE_FORM, body);
    if (!m.matches()) {
      return false;
    }
    boolean max = m.group(1) != null;
    double a = Double.parseDouble(m.group(2));
    ScaleSpec.Kind kind;
    double b = 0;
    if (m.group(3) != null) {
      kind = m.group(3).equalsIgnoreCase("width") ? ScaleSpec.Kind.WIDTH : ScaleSpec.Kind.HEIGHT;
    } else if (m.group(4) != null) {
      kind = ScaleSpec.Kind.BOX;
      b = Double.parseDouble(m.group(4));
    } else if (m.group(5) != null) {
      // a ratio, scale 2/3: the factor is the quotient (corpus journeymap)
      kind = ScaleSpec.Kind.FACTOR;
      double den = Double.parseDouble(m.group(5));
      a = den > 0 ? a / den : 0;
    } else {
      kind = ScaleSpec.Kind.FACTOR;
    }
    if (!(a > 0) || kind == ScaleSpec.Kind.BOX && !(b > 0)) {
      warnings.add(new CommandWarning(lineNo, "scale must be positive; ignored: " + body));
      return true;
    }
    scale = new ScaleSpec(kind, max, a, b);
    return true;
  }

  private static HAlign align(String s) {
    return s == null ? null : HAlign.valueOf(s.toUpperCase(Locale.ROOT));
  }

  private static VAlign vertical(String s) {
    return s == null ? null : VAlign.valueOf(s.toUpperCase(Locale.ROOT));
  }
}
