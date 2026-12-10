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
package org.hl7.fhir.uml.activity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.graph.description.ElementKind;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.sequence.ParticipantKind;
import org.hl7.fhir.uml.source.ColouredText;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.style.Themes;
import org.hl7.fhir.uml.text.OpenIconic;

/**
 * Hand-written, line-oriented parser for new-syntax activity diagrams (docs/spec/activity.md sections 1 to 14). The
 * block is an activity diagram when one of its statements is unambiguously one ({@code start}, {@code :text;},
 * {@code if (..)}, ...); otherwise the result is {@link Outcome#NOT_ACTIVITY} and the caller tries another family.
 * Input is untrusted: nothing here throws, the first problem becomes one error issue and no model is produced.
 */
public final class ActivityParser {

  /** What the parser decided. */
  public enum Outcome {
    ACTIVITY, NOT_ACTIVITY, ERROR
  }

  /**
   * The result: a model only for {@link Outcome#ACTIVITY}. {@code timedOut} marks an {@link Outcome#ERROR} that is the
   * deadline of {@link #parse(PreprocessResult, Limits, long)}, not a rejection the parse completed (decision 1416).
   */
  public record Result(Outcome outcome, Optional<ActivityDiagram> diagram, List<Issue> issues, boolean timedOut) {
    public Result {
      issues = List.copyOf(issues);
    }

    public Result(Outcome outcome, Optional<ActivityDiagram> diagram, List<Issue> issues) {
      this(outcome, diagram, issues, false);
    }
  }

  private static final Pattern ELSE = Regex.compile("^else\\s*+(?:\\((.*)\\))?\\s*+$", Pattern.CASE_INSENSITIVE);
  private static final Pattern ENDIF = Regex.compile("^end\\s*+if$", Pattern.CASE_INSENSITIVE);
  private static final Pattern ENDWHILE = Regex.compile("^end\\s*+while\\s*+(?:\\((.*)\\))?\\s*+$",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern SWITCH = Regex.compile("^switch\\s*+\\((.*)\\)\\s*+$", Pattern.CASE_INSENSITIVE);
  private static final Pattern CASE = Regex.compile("^case\\s*+\\((.*)\\)\\s*+$", Pattern.CASE_INSENSITIVE);
  private static final Pattern END_FORK = Regex.compile("^end\\s*+(fork|merge|split)\\s*+(?:\\{(\\w+)\\})?\\s*+$",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern PARTITION = Regex.compile(
      "^(partition|group|package|rectangle|card)\\b\\s*+((?:.*?(?<!\\s))??)\\s*+(\\{)?\\s*+$", Pattern.CASE_INSENSITIVE);
  private static final Pattern LANE = Regex.compile("^\\|(?:(#[^|]*+)\\|)?\\s*+((?:[^|]*?(?<!\\s))??)\\s*+\\|$");
  private static final Pattern NOTE = Regex.compile("^(floating\\s++)?note\\s*+(left|right)?", Pattern.CASE_INSENSITIVE);
  private static final Pattern ARROW = Regex.compile("^-++(?:\\[([^\\]]*+)\\])?-*+>(.*)$");
  private static final Pattern DEPRECATED_COLOR = Regex.compile("^#([^:;\\s]+)(:.*)$");
  private static final Pattern ACTOR_SHORTHAND = Regex
      .compile("^:[^:;]+:/?(?:\\s+(?:as\\s|<<|#|[-.<*+^]).*)?$");
  private static final Pattern CONNECTOR = Regex.compile("^\\(([^*()\\s][^()]*)\\)$");
  private static final Pattern STEREO = Regex.compile("<<(.*?)>>");
  private static final Pattern LANE_NUMERIC = Regex.compile("^(?:\\|{2,}+|\\|++(?:\\s++\\d*+|\\d++)\\s*+\\|++)$");

  /** Bounds the recursive layout even if the caller raises the configured nesting limit. */
  public static final int MAX_DEPTH = 128;

  private ActivityParser() {
  }

  /** Parses a preprocessed block. */
  public static Result parse(PreprocessResult pre, Limits limits) {
    String file = pre.block() == null ? "" : pre.block().file();
    return parse(pre.lines(), file, pre.pragmas(), limits);
  }

  /** Parses preprocessed lines. */
  public static Result parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas, Limits limits) {
    return parse(lines, diagramFile, pragmas, limits, LayoutClock.NO_DEADLINE);
  }

  /**
   * Parses a preprocessed block until {@code deadline} ({@link System#nanoTime()} scale, read through
   * {@link LayoutClock}): the probe that decides whether the block is an activity diagram, and the parse, poll it at
   * every line and, once it has passed, end with the error "The layout time budget was exceeded" (decision 1416). The
   * caller reads the deadline again and reports the block's budget error.
   */
  public static Result parse(PreprocessResult pre, Limits limits, long deadline) {
    String file = pre.block() == null || pre.block().file() == null ? "" : pre.block().file();
    try {
      return parse(pre.lines(), file, pre.pragmas(), limits, deadline);
    } catch (LayoutClock.Expired e) {
      return new Result(Outcome.ERROR, Optional.empty(), List.of(Issue.error(file, 0, e.getMessage())), true);
    }
  }

  private static Result parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas, Limits limits,
      long deadline) {
    String file = diagramFile == null ? "" : diagramFile;
    // every line read below, in the probe's passes and in every loop of the parse, polls the deadline (decision 1416)
    lines = LayoutClock.polled(lines, deadline);
    if (usesStartToken(lines)) {
      // the old syntax with (*) belongs to the legacy parser (package graph.oldactivity, decision 0901)
      return new Result(Outcome.NOT_ACTIVITY, Optional.empty(), List.of());
    }
    boolean decided = decides(lines);
    boolean legacy = !decided && LegacyActivity.detect(lines);
    if (!legacy && !decided) {
      return new Result(Outcome.NOT_ACTIVITY, Optional.empty(), List.of());
    }
    Run run = new Run(lines, pragmas, limits == null ? Limits.defaults() : limits);
    run.legacy = legacy;
    try {
      return new Result(Outcome.ACTIVITY, Optional.of(run.run()), List.of());
    } catch (Fail f) {
      SourceLine at = f.at != null ? f.at : run.current;
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, f.getMessage())
          : Issue.error(file, 0, f.getMessage());
      return new Result(Outcome.ERROR, Optional.empty(), List.of(issue));
    } catch (LayoutClock.Expired e) {
      throw e;
    } catch (RuntimeException | StackOverflowError e) {
      SourceLine at = run.current;
      String msg = "Internal error while reading the diagram";
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, msg) : Issue.error(file, 0, msg);
      return new Result(Outcome.ERROR, Optional.empty(), List.of(issue));
    }
  }

  private static final Pattern START_TOKEN_STATEMENT = Regex.compile(
      "^(?:\\(\\*(?:top)?\\)\\s*[-.<].*|.*[-.>]\\s*\\(\\*(?:top)?\\)\\s*)$", Pattern.CASE_INSENSITIVE);

  /** True when some statement is an arrow from or to the old syntax's {@code (*)} token. */
  private static boolean usesStartToken(List<SourceLine> lines) {
    for (SourceLine sl : lines) {
      String t = sl.text().strip();
      if (t.indexOf("(*") >= 0 && Regex.on(START_TOKEN_STATEMENT, t).matches()) {
        return true;
      }
    }
    return false;
  }

  /** True when some statement is one only an activity diagram has. */
  static boolean decides(List<SourceLine> lines) {
    boolean actionEnd = false;
    for (SourceLine sl : lines) {
      if (sl.text().strip().endsWith(";")) {
        actionEnd = true;
        break;
      }
    }
    for (SourceLine sl : lines) {
      String t = sl.text().strip();
      if (t.isEmpty()) {
        continue;
      }
      if (deciding(t, actionEnd)) {
        return true;
      }
    }
    return laneOrBulletStatement(lines);
  }

  /** A bullet action: {@code * a}, {@code ** b} (spec activity 21); not an arrow such as {@code *-->}. */
  private static final Pattern BULLET = Regex.compile("^\\*+\\s*[^\\s*\\-.<>].*$");

  private static final Pattern TEXT_BLOCK_OPEN = Regex.compile(
      "^(?:(?:left|right|center|centered|top|bottom)\\s++)*+(?:legend|header|footer|title|caption)"
          + "(?:\\s++(?:left|right|center|top|bottom))*+$", Pattern.CASE_INSENSITIVE);
  private static final Pattern TEXT_BLOCK_CLOSE = Regex.compile(
      "^end\\s*(?:legend|header|footer|title|caption)$", Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_OR_REF = Regex.compile(
      "^(?:[&/]\\s*+)?([rh]?note|ref)\\b", Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_CLOSE = Regex.compile("^end\\s*[rh]?note$", Pattern.CASE_INSENSITIVE);
  private static final Pattern REF_CLOSE = Regex.compile("^end(?:\\s*ref)?$", Pattern.CASE_INSENSITIVE);
  private static final Pattern BRACKET_DECLARATION = Regex.compile(
      Stream.concat(Arrays.stream(ParticipantKind.values()), Arrays.stream(ElementKind.values()))
          .map(Enum::name).distinct().collect(Collectors.joining("|", "^(?:", "|portin|portout)/?\\s")),
      Pattern.CASE_INSENSITIVE);
  private static final Pattern BRACKET_CLOSE = Regex.compile("^\\]$");
  private static final Pattern MEMBER_DECLARATION = Regex.compile(
      "^(?:abstract|class|interface|enum|annotation|entity|exception|metaclass|stereotype|struct|protocol"
          + "|object|map|diamond|circle)\\s", Pattern.CASE_INSENSITIVE);
  private static final Pattern MEMBER_CLOSE = Regex.compile("^}$");

  /**
   * Text and member bodies can contain pipe rows and list items. A braced activity partition, by contrast,
   * contains statements and can still contain a swimlane.
   */
  private static boolean laneOrBulletStatement(List<SourceLine> lines) {
    Pattern bodyEnd = null;
    boolean memberDeclaration = false;
    int depth = 0;
    for (SourceLine sl : lines) {
      String t = sl.text().strip();
      if (t.isEmpty()) {
        continue;
      }
      if (bodyEnd != null) {
        if (Regex.on(bodyEnd, t).matches()) {
          bodyEnd = null;
        }
        continue;
      }
      boolean opensMemberBody = memberDeclaration && t.equals("{");
      memberDeclaration = Regex.on(MEMBER_DECLARATION, t).lookingAt();
      bodyEnd = opensMemberBody || memberDeclaration && t.endsWith("{") ? MEMBER_CLOSE : textBodyEnd(t);
      if (bodyEnd != null) {
        memberDeclaration = false;
        continue;
      }
      if (t.startsWith("}")) {
        depth = Math.max(0, depth - 1);
        continue;
      }
      if (t.endsWith("{")) {
        depth++;
        continue;
      }
      if (t.charAt(0) == '|' && !Regex.on(LANE_NUMERIC, t).matches() && Regex.on(LANE, t).matches()
          || depth == 0 && Regex.on(BULLET, t).matches()) {
        return true;
      }
    }
    return false;
  }

  private static Pattern textBodyEnd(String t) {
    if (Regex.on(TEXT_BLOCK_OPEN, t).matches()) {
      return TEXT_BLOCK_CLOSE;
    }
    Matcher note = Regex.on(NOTE_OR_REF, t);
    if (note.lookingAt()) {
      boolean ref = note.group(1).equalsIgnoreCase("ref");
      return blockNoteOrRef(t, note.end(), ref) ? (ref ? REF_CLOSE : NOTE_CLOSE) : null;
    }
    if (t.endsWith("[")) {
      return !t.endsWith("[[")
          && ("[(:\"".indexOf(t.charAt(0)) >= 0 || Regex.on(BRACKET_DECLARATION, t).lookingAt())
          ? BRACKET_CLOSE : null;
    }
    // A sequence participant can have a trailing link after the opening bracket.
    if (t.endsWith("]]") && Regex.on(BRACKET_DECLARATION, t).lookingAt()) {
      int link = t.indexOf("[[");
      if (link >= 0) {
        String declaration = t.substring(0, link).stripTrailing();
        if (declaration.endsWith("[") && !declaration.endsWith("[[")) {
          return BRACKET_CLOSE;
        }
      }
    }
    return null;
  }

  /** The inline separator follows any quoted names and, for a note, its {@code <<stereotype>>}. */
  private static boolean blockNoteOrRef(String text, int from, boolean ref) {
    for (int i = from; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == ':') {
        return false;
      }
      if (c == '"') {
        i = text.indexOf('"', i + 1);
        if (i < 0) {
          return false;
        }
      } else if (!ref && text.startsWith("<<", i)) {
        int close = OpenIconic.indexOfClose(text, i + 2);
        if (close < 0) {
          return false;
        }
        i = close + 1;
      } else if (!ref && c == '#') {
        // The sequence parser reads a colour token up to whitespace or the inline colon.
        while (i + 1 < text.length() && !Character.isWhitespace(text.charAt(i + 1)) && text.charAt(i + 1) != ':') {
          i++;
        }
      }
    }
    return true;
  }

  private static boolean deciding(String t, boolean actionEnd) {
    char c = t.charAt(0);
    if (c == ':') {
      // ":Name:" with an alias, a stereotype, a colour or an arrow is a use case actor when no line ends an action
      // with ';' (decision 0800)
      return actionEnd || t.indexOf(';') >= 0 || !Regex.on(ACTOR_SHORTHAND, t).matches();
    }
    String l = t.toLowerCase(Locale.ROOT);
    if (l.equals("start") || l.equals("stop") || l.equals("detach") || l.equals("kill")
        || l.equals("fork") || l.equals("split") || l.equals("repeat") || l.startsWith("repeat ")
        || l.equals("fork again") || l.equals("split again") || l.equals("endwhile") || l.equals("endif")
        || l.equals("endswitch") || l.equals("end fork") || l.equals("end split")) {
      return true;
    }
    if ((l.startsWith("if (") || l.startsWith("if(")) && ConditionLine.parse(t, ConditionLine.Kind.IF) != null) {
      return true;
    }
    if ((l.startsWith("while (") || l.startsWith("while("))
        && ConditionLine.parse(t, ConditionLine.Kind.WHILE) != null) {
      return true;
    }
    if ((l.startsWith("switch (") || l.startsWith("switch(")) && Regex.on(SWITCH, t).matches()) {
      return true;
    }
    if (l.startsWith("partition ") || l.startsWith("floating note")) {
      return true;
    }
    if (c == '#' && Regex.on(DEPRECATED_COLOR, t).matches()) {
      return t.indexOf(':') > 0 && t.endsWith(";") || t.indexOf(":") > 0 && t.contains(";");
    }
    return false;
  }

  // ---------------------------------------------------------------------------------------------------------------

  /** Internal control flow: a statement that cannot be accepted. */
  private static final class Fail extends RuntimeException {
    private static final long serialVersionUID = 1L;
    final transient SourceLine at;

    Fail(String message, SourceLine at) {
      super(message, null, false, false);
      this.at = at;
    }
  }

  private abstract static class Frame {
    List<Node> items = new ArrayList<>();
    SourceLine source;
  }

  private static final class RootFrame extends Frame {
  }

  private static final class IfFrame extends Frame {
    final List<Node.Branch> done = new ArrayList<>();
    String condition;
    String label;
    boolean hasElse;
  }

  private static final class WhileFrame extends Frame {
    String condition;
    String label;
    List<Node> backward = List.of();
  }

  private static final class RepeatFrame extends Frame {
    Node.Action first;
    List<Node> backward = List.of();
  }

  private static final class SwitchFrame extends Frame {
    String condition;
    final List<Node.Case> done = new ArrayList<>();
    String label;
    boolean inCase;
  }

  private static final class ForkFrame extends Frame {
    boolean split;
    final List<List<Node>> done = new ArrayList<>();
  }

  private static final class PartFrame extends Frame {
    String kind;
    String title;
    String color;
    boolean braced;
  }

  private static final class Run {
    private final List<SourceLine> lines;
    private final Map<String, String> pragmas;
    private final Limits limits;
    private int i;
    SourceLine current;
    private final Deque<Frame> stack = new ArrayDeque<>();
    private final List<SourceLine> directives = new ArrayList<>();
    private final List<String> styleLines = new ArrayList<>();
    private final List<String> banner = new ArrayList<>();
    private int elements;
    boolean legacy;
    private boolean plain;
    /** Set when the frames still open at the end of the source are closed. */
    private boolean atEnd;
    private final List<LegacyActivity.Link> links = new ArrayList<>();

    Run(List<SourceLine> lines, Map<String, String> pragmas, Limits limits) {
      this.lines = lines == null ? List.of() : lines;
      this.pragmas = pragmas == null ? Map.of() : pragmas;
      this.limits = limits;
      stack.push(new RootFrame());
    }

    ActivityDiagram run() {
      while (i < lines.size()) {
        SourceLine sl = lines.get(i);
        current = sl;
        String t = sl.text().strip();
        i++;
        if (t.isEmpty()) {
          continue;
        }
        if (directive(t, sl)) {
          continue;
        }
        if (legacy) {
          LegacyActivity.Link link = LegacyActivity.parse(sl);
          if (link == null) {
            throw syntax();
          }
          links.add(link);
          continue;
        }
        statement(t, sl);
      }
      atEnd = true;
      while (stack.size() > 1) {
        close();
      }
      return new ActivityDiagram(stack.peek().items, directives, styleLines, banner, pragmas, links, plain);
    }

    // -------------------------------------------------------------------------------------------- helpers

    private List<Node> flow() {
      return stack.peek().items;
    }

    /**
     * Adds {@code n} to the open flow, counting it against {@code maxElements}. Every node of the diagram, a closed
     * frame included, goes through here (decision 1390 F3).
     */
    private void add(Node n) {
      count();
      flow().add(n);
    }

    /** Counts one element against {@code maxElements}. */
    private void count() {
      if (++elements > limits.maxElements()) {
        throw new Fail("Too many elements in the diagram (limit " + limits.maxElements() + ")", current);
      }
    }

    /**
     * Opens {@code f}, refusing more than {@code maxNestingDepth} open frames of any kind (if, switch, while, repeat,
     * fork, split, partition and its aliases; decision 1390 F3).
     */
    private void push(Frame f) {
      int maxDepth = Math.min(limits.maxNestingDepth(), MAX_DEPTH);
      if (stack.size() > maxDepth) {
        throw new Fail("The diagram is nested too deeply (more than " + maxDepth + " levels)", current);
      }
      stack.push(f);
    }

    private static Fail syntax() {
      return new Fail("Syntax Error?", null);
    }

    private static String clean(String s) {
      return s == null ? null : s.strip();
    }

    private static void checkColor(String c) {
      String name = c.strip();
      if (!name.startsWith("#")) {
        name = "#" + name;
      }
      if (Color.parse(name).isEmpty()) {
        throw new Fail("No such color " + Regex.replaceFirst(c.strip(), "^#", ""), null);
      }
    }

    // -------------------------------------------------------------------------------------------- directives

    private boolean directive(String t, SourceLine sl) {
      String l = t.toLowerCase(Locale.ROOT);
      if (l.startsWith("<style>") || l.equals("<style>")) {
        String rest = t.substring(7).strip();
        if (!rest.isEmpty() && rest.toLowerCase(Locale.ROOT).endsWith("</style>")) {
          styleLines.add(rest.substring(0, rest.length() - 8));
          return true;
        }
        if (!rest.isEmpty()) {
          styleLines.add(rest);
        }
        while (i < lines.size()) {
          String x = lines.get(i).text();
          i++;
          int end = x.toLowerCase(Locale.ROOT).indexOf("</style>");
          if (end >= 0) {
            styleLines.add(x.substring(0, end));
            break;
          }
          styleLines.add(x);
        }
        return true;
      }
      if (l.startsWith("!theme") || l.startsWith("!pragma") || l.startsWith("!")) {
        if (Themes.isThemeLine(t)) {
          // replayed with the skinparams in source order, so the theme sits at its position (decision 1100)
          directives.add(sl);
          plain = Themes.parse(t).flatMap(Themes::resolve).map(th -> th.name().equals("plain")).orElse(plain);
        }
        return true;
      }
      String word = firstWord(l);
      switch (word) {
        case "title", "header", "footer", "caption", "legend", "centered", "center", "left", "right", "top",
            "bottom" -> {
          return blockDirective(t, sl, word);
        }
        case "skinparam" -> {
          if (SkinparamReader.isNameOnly(t)) {
            throw syntax();
          }
          directives.add(sl);
          if (t.endsWith("{") || l.equals("skinparam")) {
            while (i < lines.size()) {
              SourceLine x = lines.get(i);
              i++;
              directives.add(x);
              if (x.text().strip().startsWith("}")) {
                break;
              }
            }
          }
          return true;
        }
        case "hide", "show", "scale", "mainframe", "skin" -> {
          if (l.equals("scale") || l.startsWith("scale ")) {
            if (org.hl7.fhir.uml.model.CommonCommandParser.isScaleLink(t)) {
              return false;
            }
            String problem = org.hl7.fhir.uml.model.CommonCommandParser.scaleProblem(t);
            if (problem != null) {
              throw new Fail(problem, sl);
            }
          }
          directives.add(sl);
          return true;
        }
        default -> {
          if (l.equals("left to right direction") || l.equals("top to bottom direction")) {
            directives.add(sl);
            return true;
          }
          return false;
        }
      }
    }

    private boolean blockDirective(String t, SourceLine sl, String word) {
      String l = t.toLowerCase(Locale.ROOT);
      String kw = word;
      String[] ws = Regex.split(l, "\\s+");
      int k = 0;
      // header/footer/legend/title may be preceded by alignment words ("left header", "center footer")
      if (word.equals("left") || word.equals("right") || word.equals("center") || word.equals("centered")
          || word.equals("top") || word.equals("bottom")) {
        while (k < ws.length && (ws[k].equals("left") || ws[k].equals("right") || ws[k].equals("center")
            || ws[k].equals("centered") || ws[k].equals("top") || ws[k].equals("bottom"))) {
          k++;
        }
        if (k >= ws.length) {
          return false;
        }
        kw = ws[k];
        if (!(kw.equals("header") || kw.equals("footer") || kw.equals("legend") || kw.equals("title")
            || kw.equals("caption"))) {
          return false;
        }
      }
      directives.add(sl);
      boolean singleLine = ws.length > k + 1 && !kw.equals("legend");
      if (singleLine && !(ws.length == k + 1)) {
        return true;
      }
      // block form: until "end <kw>" or "end<kw>"
      while (i < lines.size()) {
        SourceLine x = lines.get(i);
        i++;
        directives.add(x);
        String xl = Regex.replaceAll(x.text().strip().toLowerCase(Locale.ROOT), "\\s+", "");
        if (xl.equals("end" + kw) || xl.equals("end" + kw.replace("centered", "center"))) {
          break;
        }
      }
      return true;
    }

    private static String firstWord(String l) {
      int e = 0;
      while (e < l.length() && (Character.isLetterOrDigit(l.charAt(e)) || l.charAt(e) == '_')) {
        e++;
      }
      return l.substring(0, e);
    }

    // -------------------------------------------------------------------------------------------- statements

    private void statement(String t, SourceLine sl) {
      char c = t.charAt(0);
      String l = t.toLowerCase(Locale.ROOT);
      if (c == ':') {
        action(t, sl, null);
        return;
      }
      if (c == '*' && Regex.on(BULLET, t).matches()) {
        // a bullet action: the line minus its first star; the stars left over are a Creole list item (spec activity 21)
        add(new Node.Action(t.substring(1).strip(), null, sl));
        return;
      }
      if (c == '#') {
        Matcher m = Regex.on(DEPRECATED_COLOR, t);
        if (!m.matches()) {
          throw syntax();
        }
        String prefix = "#" + m.group(1);
        action(m.group(2), sl, prefix);
        return;
      }
      if (c == '-') {
        Matcher m = Regex.on(ARROW, t);
        if (m.matches()) {
          arrow(m, sl);
          return;
        }
        throw syntax();
      }
      if (c == '|') {
        Matcher m = Regex.on(LANE, t);
        if (m.matches()) {
          add(new Node.Lane(m.group(2), m.group(1) == null ? null : m.group(1).strip(), sl));
          return;
        }
        throw syntax();
      }
      if (c == '(') {
        Matcher m = Regex.on(CONNECTOR, t);
        if (m.matches()) {
          add(new Node.Connector(m.group(1).strip(), sl));
          return;
        }
        throw syntax();
      }
      if (c == '}') {
        closePartition(sl);
        return;
      }
      switch (l) {
        case "start" -> {
          add(new Node.Start(sl));
          return;
        }
        case "stop", "end" -> {
          add(new Node.Stop(l.equals("end"), sl));
          return;
        }
        case "detach", "kill" -> {
          add(new Node.Detach(sl));
          return;
        }
        case "break" -> {
          add(new Node.Break(sl));
          return;
        }
        case "endif", "end if" -> {
          end(IfFrame.class, "if");
          return;
        }
        case "endwhile" -> {
          endWhile(null);
          return;
        }
        case "endswitch", "end switch" -> {
          end(SwitchFrame.class, "switch");
          return;
        }
        case "fork", "split" -> {
          ForkFrame f = new ForkFrame();
          f.split = l.equals("split");
          f.source = sl;
          push(f);
          return;
        }
        case "fork again", "split again" -> {
          again(l.startsWith("split"));
          return;
        }
        case "repeat" -> {
          RepeatFrame f = new RepeatFrame();
          f.source = sl;
          push(f);
          return;
        }
        default -> {
          // fall through to the pattern based statements
        }
      }
      Matcher m;
      if ((m = Regex.on(ENDWHILE, t)).matches()) {
        endWhile(m.group(1));
        return;
      }
      if (Regex.on(ENDIF, t).matches()) {
        end(IfFrame.class, "if");
        return;
      }
      if ((m = Regex.on(END_FORK, t)).matches()) {
        endFork(m.group(1).toLowerCase(Locale.ROOT), m.group(2), sl);
        return;
      }
      if (l.startsWith("end ")) {
        String w = l.substring(4).strip();
        if (w.equals("group") || w.equals("partition") || w.equals("package") || w.equals("rectangle")
            || w.equals("card")) {
          closePartition(sl);
          return;
        }
        if (w.equals("note")) {
          throw syntax();
        }
        throw syntax();
      }
      ConditionLine.Parts condition;
      if (l.startsWith("elseif") && (condition = ConditionLine.parse(t, ConditionLine.Kind.ELSEIF)) != null) {
        elseif(condition);
        return;
      }
      if (l.startsWith("else") && (m = Regex.on(ELSE, t)).matches()) {
        elseBranch(m.group(1), sl);
        return;
      }
      if (l.startsWith("if") && (condition = ConditionLine.parse(t, ConditionLine.Kind.IF)) != null) {
        IfFrame f = new IfFrame();
        f.source = sl;
        f.condition = clean(condition.condition());
        f.label = firstNonNull(condition.last(), condition.positive());
        push(f);
        return;
      }
      if (l.startsWith("while") && (condition = ConditionLine.parse(t, ConditionLine.Kind.WHILE)) != null) {
        WhileFrame f = new WhileFrame();
        f.source = sl;
        f.condition = clean(condition.condition());
        f.label = clean(condition.positive());
        push(f);
        return;
      }
      if (l.startsWith("repeat")) {
        if ((condition = ConditionLine.parse(t, ConditionLine.Kind.REPEAT_WHILE)) != null) {
          repeatEnd(condition);
          return;
        }
        String rest = t.substring(6).strip();
        if (rest.startsWith(":")) {
          RepeatFrame f = new RepeatFrame();
          f.source = sl;
          push(f);
          Node.Action a = (Node.Action) action(rest, sl, null, false);
          f.first = a;
          return;
        }
        throw syntax();
      }
      if (l.startsWith("backward")) {
        String rest = t.substring(8).strip();
        if (rest.startsWith(":")) {
          Frame top = stack.peek();
          Node.Action a = (Node.Action) action(rest, sl, null, false);
          if (top instanceof WhileFrame w) {
            w.backward = List.of(a);
          } else if (top instanceof RepeatFrame r) {
            r.backward = List.of(a);
          } else {
            throw syntax();
          }
          return;
        }
        throw syntax();
      }
      if (l.startsWith("switch") && (m = Regex.on(SWITCH, t)).matches()) {
        SwitchFrame f = new SwitchFrame();
        f.source = sl;
        f.condition = clean(m.group(1));
        push(f);
        return;
      }
      if (l.startsWith("case") && (m = Regex.on(CASE, t)).matches()) {
        caseBranch(clean(m.group(1)));
        return;
      }
      if (l.startsWith("label ") || l.startsWith("goto ")) {
        String name = t.substring(l.startsWith("label") ? 5 : 4).strip();
        add(l.startsWith("label") ? new Node.Label(name, sl) : new Node.Goto(name, sl));
        return;
      }
      if ((l.startsWith("note") || l.startsWith("floating")) && (m = Regex.on(NOTE, t)).lookingAt()) {
        ColouredText tail = ColouredText.attached(t, m.end());
        if (tail != null) {
          note(m, tail, sl);
          return;
        }
      }
      if ((m = Regex.on(PARTITION, t)).matches() && (m.group(3) != null || l.startsWith("group")
          || l.startsWith("partition"))) {
        partition(m, sl);
        return;
      }
      throw syntax();
    }

    private static String firstNonNull(String a, String b) {
      String x = a != null ? a : b;
      return x == null ? null : x.strip();
    }

    // ---- actions

    private void action(String text, SourceLine sl, String deprecatedPrefix) {
      action(text, sl, deprecatedPrefix, true);
    }

    private Node action(String text, SourceLine sl, String deprecatedPrefix, boolean addIt) {
      StringBuilder sb = new StringBuilder(text);
      // the action ends with a line whose last character (before an optional stereotype) is ';'; after
      // "repeat" or "backward" (addIt false) it has to end on the same line
      List<String> raws = new ArrayList<>();
      while (!endsAction(sb)) {
        if (!addIt || i >= lines.size()) {
          throw syntax();
        }
        SourceLine x = lines.get(i);
        i++;
        raws.add(x.text());
        sb.append('\n').append(x.text().stripLeading());
      }
      if (!raws.isEmpty()) {
        // continuation lines keep only the indentation beyond the least indented line of the statement (decision 0330)
        int base = sl.text().length() - sl.text().stripLeading().length();
        for (String r : raws) {
          if (!r.isBlank()) {
            base = Math.min(base, r.length() - r.stripLeading().length());
          }
        }
        StringBuilder rebuilt = new StringBuilder(text);
        for (String r : raws) {
          int lead = r.length() - r.stripLeading().length();
          rebuilt.append('\n').append(" ".repeat(Math.max(0, lead - base))).append(r.stripLeading());
        }
        sb = rebuilt;
      }
      String all = sb.toString();
      int semi = actionEnd(all);
      String body = all.substring(1, semi);
      String tail = all.substring(semi + 1);
      String stereo = null;
      Matcher sm = Regex.on(STEREO, tail);
      while (sm.find()) {
        if (stereo == null) {
          stereo = sm.group(1);
        }
      }
      if (stereo != null) {
        checkStereotype(stereo);
      }
      if (deprecatedPrefix != null) {
        String shown = Regex.split(body, "\n", -1)[0];
        if (body.indexOf('\n') >= 0) {
          addBanner("Old colour prefix on a multiline action: remove it and put <<" + deprecatedPrefix
              + ">> after the last ';'");
        } else {
          addBanner("Colour not drawn: '" + deprecatedPrefix + ":" + shown
              + ";' is an old form. To colour this action, write it as ':" + shown + "; <<" + deprecatedPrefix + ">>'");
        }
      }
      if (body.indexOf('\n') >= 0) {
        // an action written over several source lines keeps a written \n as it is (decision 0321)
        body = Regex.replaceAll(body, "(?<!~)\\\\([nlr])", "~\\\\$1");
      }
      Node.Action a = new Node.Action(body, stereo, sl);
      if (addIt) {
        add(a);
      } else {
        // the first action of a repeat and a backward action are elements as well (decision 1390 F3)
        count();
      }
      return a;
    }

    /** The same notice is drawn once however often the statement repeats (decision 0321). */
    private void addBanner(String text) {
      if (!banner.contains(text)) {
        banner.add(text);
      }
    }

    private static boolean endsAction(StringBuilder sb) {
      return actionEnd(sb.toString()) >= 0;
    }

    /** Index of the {@code ;} that ends the action (the last one before an optional stereotype tail), or -1. */
    private static int actionEnd(String all) {
    int end = all.length();
    while (end > 0) {
      int cp = all.codePointBefore(end);
      if (Character.isWhitespace(cp)) {
        end -= Character.charCount(cp);
      } else if (cp == ';') {
        return end - 1;
      } else if (end >= 2 && all.startsWith(">>", end - 2)) {
        end = all.lastIndexOf("<<", end - 2);
      } else {
        break;
        }
      }
      return -1;
    }

    private void checkStereotype(String st) {
      String s = st.strip();
      if (s.startsWith("#")) {
        for (String part : Regex.split(s, ";")) {
          String p = part.strip();
          if (p.isEmpty()) {
            continue;
          }
          if (p.startsWith("#")) {
            for (String cpart : Regex.split(p, "[|/\\\\-]")) {
              if (!cpart.isBlank()) {
                checkColor(cpart.startsWith("#") ? cpart : "#" + cpart);
              }
            }
          } else if (p.toLowerCase(Locale.ROOT).startsWith("line:") || p.toLowerCase(Locale.ROOT).startsWith("text:")) {
            checkColor(p.substring(5));
          }
        }
      }
    }

    // ---- arrows

    private void arrow(Matcher m, SourceLine sl) {
      String spec = m.group(1);
      String rest = m.group(2);
      String color = null;
      boolean bold = false;
      boolean dashed = false;
      boolean dotted = false;
      boolean hidden = false;
      if (spec != null) {
        for (String tok : Regex.split(spec, ",")) {
          String x = tok.strip();
          String lx = x.toLowerCase(Locale.ROOT);
          if (x.isEmpty()) {
            continue;
          }
          switch (lx) {
            case "bold" -> bold = true;
            case "dashed" -> dashed = true;
            case "dotted" -> dotted = true;
            case "hidden" -> hidden = true;
            default -> {
              if (x.startsWith("#")) {
                checkColor(x);
                color = x;
              } else {
                throw new Fail("No such color " + x, sl);
              }
            }
          }
        }
      }
      String label = null;
      String r = rest.strip();
      if (!r.isEmpty()) {
        StringBuilder sb = new StringBuilder(rest);
        while (!sb.toString().stripTrailing().endsWith(";")) {
          if (i >= lines.size()) {
            throw syntax();
          }
          sb.append('\n').append(lines.get(i).text());
          i++;
        }
        String all = sb.toString().stripTrailing();
        label = all.substring(0, all.length() - 1).strip();
        if (label.isEmpty()) {
          label = null;
        }
      }
      add(new Node.Arrow(label, new Node.EdgeStyle(color, bold, dashed, dotted, hidden), sl));
    }

    // ---- notes

    private void note(Matcher m, ColouredText tail, SourceLine sl) {
      boolean floating = m.group(1) != null;
      String side = m.group(2) == null ? "right" : m.group(2).toLowerCase(Locale.ROOT);
      String color = tail.extra().isEmpty() ? null : tail.extra();
      if (color != null) {
        checkColor(color);
      }
      String text = tail.text();
      String padded;
      if (text == null) {
        StringBuilder sb = new StringBuilder();
        List<String> raw = new ArrayList<>();
        boolean closed = false;
        while (i < lines.size()) {
          SourceLine x = lines.get(i);
          i++;
          String xt = Regex.replaceAll(x.text().strip().toLowerCase(Locale.ROOT), "\\s+", "");
          if (xt.equals("endnote")) {
            closed = true;
            break;
          }
          if (sb.length() > 0) {
            sb.append('\n');
          }
          sb.append(x.text().strip());
          raw.add(x.text());
        }
        if (!closed) {
          throw syntax();
        }
        text = sb.toString();
        // the lines keep their trailing blanks and what they are indented beyond the note's common indentation
        // (spec 23.2: ACT-12-placement-notes-tall/indented-lines; corpus MII-PRO, whose uniformly indented lines are
        // drawn without an offset)
        int common = Integer.MAX_VALUE;
        for (String r : raw) {
          if (!r.isBlank()) {
            common = Math.min(common, r.length() - r.stripLeading().length());
          }
        }
        List<String> kept = new ArrayList<>();
        for (String r : raw) {
          kept.add(r.isBlank() ? "" : r.substring(common));
        }
        padded = String.join("\n", kept);
      } else {
        text = text.strip();
        padded = text;
      }
      add(new Node.Note(side, floating, color, text, m.group(2) == null, padded, sl));
    }

    // ---- structures

    private void closeTop() {
      Frame f = stack.pop();
      Node n = build(f);
      if (n != null) {
        add(n);
      }
    }

    private void close() {
      closeTop();
    }

    private Node build(Frame f) {
      if (f instanceof IfFrame x) {
        List<Node.Branch> bs = new ArrayList<>(x.done);
        bs.add(branch(x.hasElse ? null : x.condition, x.label, x.items));
        return new Node.If(bs, x.hasElse, x.source, atEnd);
      }
      if (f instanceof WhileFrame x) {
        return new Node.While(x.condition, x.label, null, x.items, x.backward, x.source);
      }
      if (f instanceof RepeatFrame x) {
        return new Node.Repeat(x.first, x.items, x.backward, null, null, null, false, x.source);
      }
      if (f instanceof SwitchFrame x) {
        List<Node.Case> cs = new ArrayList<>(x.done);
        if (x.inCase) {
          cs.add(new Node.Case(x.label, x.items));
        }
        if (cs.isEmpty()) {
          // the oracle crashes on a switch without a case (ACT-04/i); we report it instead of drawing half a switch
          throw new Fail("A switch needs at least one case", x.source);
        }
        return new Node.Switch(x.condition, cs, x.source);
      }
      if (f instanceof ForkFrame x) {
        List<List<Node>> bs = new ArrayList<>(x.done);
        bs.add(x.items);
        return new Node.Fork(x.split, bs, x.split ? "split" : "fork", x.source);
      }
      if (f instanceof PartFrame x) {
        return new Node.Partition(x.kind, x.title, x.color, x.items, x.source);
      }
      return null;
    }

    private <T extends Frame> void end(Class<T> type, String what) {
      // close inner open frames of other kinds only when the wanted one is below them
      boolean found = false;
      for (Frame f : stack) {
        if (type.isInstance(f)) {
          found = true;
          break;
        }
        if (f instanceof RootFrame) {
          break;
        }
      }
      if (!found) {
        throw new Fail("Cannot find " + what, null);
      }
      while (!type.isInstance(stack.peek())) {
        closeTop();
      }
      closeTop();
    }

    private void endWhile(String exit) {
      boolean found = stack.stream().anyMatch(f -> f instanceof WhileFrame);
      if (!found) {
        throw new Fail("Cannot find while", null);
      }
      while (!(stack.peek() instanceof WhileFrame)) {
        closeTop();
      }
      WhileFrame f = (WhileFrame) stack.pop();
      add(new Node.While(f.condition, f.label, clean(exit), f.items, f.backward, f.source));
    }

    private void repeatEnd(ConditionLine.Parts condition) {
      boolean found = stack.stream().anyMatch(f -> f instanceof RepeatFrame);
      if (!found) {
        throw new Fail("Cannot find repeat", null);
      }
      while (!(stack.peek() instanceof RepeatFrame)) {
        closeTop();
      }
      RepeatFrame f = (RepeatFrame) stack.pop();
      add(new Node.Repeat(f.first, f.items, f.backward, clean(condition.condition()), clean(condition.positive()),
          clean(condition.last()), condition.condition() != null, f.source));
    }

    /**
     * A labelled arrow statement opening a branch before an element labels the branch's first edge, which is where the
     * guard label sits: its label replaces the guard label (ACT-10/l). Its style stays on the edge. An arrow that is the
     * whole branch labels the edge leaving it and keeps the guard label (corpus fhir-patient-correction/workflow-basic).
     */
    private static Node.Branch branch(String condition, String label, List<Node> items) {
      if (items.size() > 1 && items.get(0) instanceof Node.Arrow a && a.label() != null
          && !(items.get(1) instanceof Node.Arrow)) {
        List<Node> rest = new ArrayList<>(items);
        rest.set(0, new Node.Arrow(null, a.style(), a.source()));
        return new Node.Branch(condition, a.label(), rest);
      }
      return new Node.Branch(condition, label, items);
    }

    private void elseif(ConditionLine.Parts condition) {
      Frame top = stack.peek();
      if (!(top instanceof IfFrame f) || f.hasElse) {
        throw new Fail("Cannot find if", null);
      }
      f.done.add(branch(f.condition, f.label, f.items));
      f.items = new ArrayList<>();
      f.condition = clean(condition.condition());
      f.label = firstNonNull(condition.last(), condition.positive());
    }

    private void elseBranch(String label, SourceLine sl) {
      Frame top = stack.peek();
      if (!(top instanceof IfFrame f) || f.hasElse) {
        throw new Fail("Cannot find if", null);
      }
      f.done.add(branch(f.condition, f.label, f.items));
      f.items = new ArrayList<>();
      f.hasElse = true;
      f.condition = null;
      f.label = clean(label);
    }

    private void caseBranch(String label) {
      Frame top = stack.peek();
      if (!(top instanceof SwitchFrame f)) {
        throw new Fail("Cannot find switch", null);
      }
      if (f.inCase) {
        f.done.add(new Node.Case(f.label, f.items));
      }
      f.items = new ArrayList<>();
      f.inCase = true;
      f.label = label;
    }

    private void again(boolean split) {
      Frame top = stack.peek();
      if (!(top instanceof ForkFrame f) || f.split != split) {
        throw new Fail("Cannot find " + (split ? "split" : "fork"), null);
      }
      f.done.add(f.items);
      f.items = new ArrayList<>();
    }

    private void endFork(String word, String label, SourceLine sl) {
      boolean wantSplit = word.equals("split");
      boolean found = false;
      for (Frame f : stack) {
        if (f instanceof ForkFrame x && (word.equals("merge") ? !x.split : x.split == wantSplit)) {
          found = true;
          break;
        }
        if (f instanceof RootFrame) {
          break;
        }
      }
      if (!found) {
        throw new Fail("Cannot find fork", null);
      }
      while (!(stack.peek() instanceof ForkFrame)) {
        closeTop();
      }
      ForkFrame f = (ForkFrame) stack.pop();
      List<List<Node>> bs = new ArrayList<>(f.done);
      bs.add(f.items);
      String end = word.equals("merge") ? "merge" : label != null ? label.toLowerCase(Locale.ROOT) : word;
      add(new Node.Fork(f.split, bs, end, f.source));
    }

    private void partition(Matcher m, SourceLine sl) {
      String kind = m.group(1).toLowerCase(Locale.ROOT);
      String rest = m.group(2).strip();
      String color = null;
      Matcher cm = Regex.on(Regex.compile("(?:^|\\s)(#[^\\s{]+)"), rest);
      if (cm.find()) {
        color = cm.group(1);
        rest = (rest.substring(0, cm.start()) + " " + rest.substring(cm.end())).strip();
        String cname = Regex.split(color, ";")[0];
        checkColor(cname.contains("|") ? Regex.split(cname, "\\|")[0] : cname);
      }
      String title = rest;
      String shownTitle = rest;
      if (title.length() >= 2 && title.startsWith("\"") && title.endsWith("\"")) {
        title = title.substring(1, title.length() - 1);
      }
      PartFrame f = new PartFrame();
      f.source = sl;
      f.kind = kind;
      f.title = title;
      f.color = color;
      f.braced = m.group(3) != null;
      if (!f.braced) {
        banner.add("A '{' after '" + kind + " " + shownTitle + "' and a closing '}' are required");
        banner.add("A '}' now ends a " + kind + "; the 'end " + kind + "' line is an old form");
      }
      push(f);
    }

    private void closePartition(SourceLine sl) {
      boolean found = stack.stream().anyMatch(f -> f instanceof PartFrame);
      if (!found) {
        throw syntax();
      }
      while (!(stack.peek() instanceof PartFrame)) {
        closeTop();
      }
      closeTop();
    }
  }
}
