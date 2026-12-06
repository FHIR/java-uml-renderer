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
package org.hl7.fhir.uml.sequence;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.text.OpenIconic;

/**
 * Hand-written, line-oriented parser for sequence diagrams. Each statement kind has its own recogniser; they are tried
 * in the order {@code docs/spec/sequence.md} section 1 gives. Input is untrusted: nothing here throws, the first
 * problem becomes one error {@link Issue} (decision D8) and no model is produced.
 *
 * <p>
 * The oracle decides the diagram kind from the statements (spec 1.2). The parser reports
 * {@link ParseResult.Outcome#NOT_SEQUENCE} when the first deciding statement belongs to another family, so the caller can
 * hand the block to another parser.
 */
public final class SequenceParser {

  private static final Pattern GROUP = Regex.compile("^(alt|opt|loop|group|par|break|critical)(#\\S++)?(?:\\s++(.*))?$",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE = Regex.compile("^(note|hnote|rnote)\\s++(.*)$", Pattern.CASE_INSENSITIVE);
  private static final Pattern ANCHOR_LABEL = Regex.compile("^\\{(\\w++)\\}\\s*+(.*)$");
  private static final Pattern END_BLOCK = Regex.compile("^end\\s*(\\w+)$", Pattern.CASE_INSENSITIVE);
  private static final Pattern AUTONUMBER_START = Regex.compile("^\\d++(?:\\.\\d++)*+$");
  private static final Set<String> FOREIGN_KEYWORDS = Set.of("class", "interface", "enum", "abstract", "annotation",
      "state", "component", "node", "package", "rectangle", "usecase", "object", "artifact", "cloud", "folder", "frame",
      "storage", "agent", "card", "file", "hexagon", "label", "stack", "together", "namespace", "map", "json", "yaml",
      "mindmap", "wbs", "salt", "start", "stop", "repeat", "while", "partition", "swimlane", "fork", "split");
  private static final Set<String> SHARED_KEYWORDS = Set.of("title", "caption", "header", "footer", "legend",
      "skinparam", "hide", "show", "scale", "mainframe", "skin", "sprite");

  private SequenceParser() {
  }

  /** Parses a preprocessed block; the diagram's own pragmas are carried into the model. */
  public static ParseResult parse(PreprocessResult pre, Limits limits) {
    return parse(pre.lines(), pre.block().file(), pre.pragmas(), limits);
  }

  /**
   * Parses preprocessed lines.
   *
   * @param lines       the lines with their origins
   * @param diagramFile the file the diagram is in (issues are reported against it)
   * @param pragmas     pragmas from the preprocessor, lower-case names
   * @param limits      size limits; {@link Limits#maxElements()} bounds participants plus items
   */
  public static ParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits) {
    return parse(lines, diagramFile, pragmas, limits, LayoutClock.NO_DEADLINE);
  }

  /**
   * Parses a preprocessed block until {@code deadline} ({@link System#nanoTime()} scale, read through
   * {@link LayoutClock}): the parse polls it at every statement and, once it has passed, ends with the error "The layout
   * time budget was exceeded" (decision 1416). The caller reads the deadline again and reports the block's budget error.
   */
  public static ParseResult parse(PreprocessResult pre, Limits limits, long deadline) {
    String file = pre.block() == null || pre.block().file() == null ? "" : pre.block().file();
    try {
      return parse(pre.lines(), file, pre.pragmas(), limits, deadline);
    } catch (LayoutClock.Expired e) {
      return new ParseResult(ParseResult.Outcome.ERROR, Optional.empty(), List.of(Issue.error(file, 0, e.getMessage())));
    }
  }

  private static ParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits, long deadline) {
    // every line read, in every loop of the parse, polls the deadline (decision 1416)
    Run run = new Run(LayoutClock.polled(lines, deadline), pragmas, limits == null ? Limits.defaults() : limits);
    String file = diagramFile == null ? "" : diagramFile;
    try {
      SequenceDiagram d = run.run();
      return new ParseResult(ParseResult.Outcome.SEQUENCE, Optional.of(d), List.of());
    } catch (Fail f) {
      if (f.foreign) {
        return new ParseResult(ParseResult.Outcome.NOT_SEQUENCE, Optional.empty(), List.of());
      }
      SourceLine at = f.at != null ? f.at : run.current();
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, f.getMessage())
          : Issue.error(file, 0, f.getMessage());
      return new ParseResult(ParseResult.Outcome.ERROR, Optional.empty(), List.of(issue), f.nestingLimitExceeded);
    } catch (LayoutClock.Expired e) {
      throw e;
    } catch (RuntimeException | StackOverflowError e) {
      SourceLine at = run.current();
      String msg = "Internal error while reading the diagram";
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, msg) : Issue.error(file, 0, msg);
      return new ParseResult(ParseResult.Outcome.ERROR, Optional.empty(), List.of(issue));
    }
  }

  // ---------------------------------------------------------------------------------------------------------------

  /** A participant while it is being built. */
  private static final class PB {
    String id;
    String display;
    ParticipantKind kind = ParticipantKind.PARTICIPANT;
    String stereotype;
    String color;
    String link;
    int order;
    List<String> body = List.of();
    int boxIndex = -1;
    boolean implicit;
    boolean introducedByNote;
    /** Made by an activate, deactivate or destroy before anything declared or used it (decision 0130). */
    boolean byLifecycle;
    boolean created;
    int index;
    SourceLine source;

    Participant build() {
      return new Participant(id, display, kind, stereotype, color, link, order, body, boxIndex, implicit, created,
          index, source);
    }
  }

  /** A group while its branches are being collected. */
  private static final class GB {
    final Item.GroupKind kind;
    final String tab;
    final String label;
    final String color;
    final SourceLine source;
    final List<Item.Branch> done = new ArrayList<>();
    boolean tabColor;
    String condition;
    SourceLine branchSource;
    String branchColor;
    List<Item> items = new ArrayList<>();

    GB(Item.GroupKind kind, String tab, String label, String color, SourceLine source) {
      this.kind = kind;
      this.tab = tab;
      this.label = label;
      this.color = color;
      this.source = source;
      this.branchSource = source;
    }

    Item.Group close() {
      done.add(new Item.Branch(condition, items, branchSource, branchColor));
      return new Item.Group(kind, tab, label, color, tabColor, done, source);
    }
  }

  private static final class Run {
    private final List<SourceLine> lines;
    private final Map<String, String> pragmas;
    private final Limits limits;
    private int i;
    private SourceLine currentLine;

    private final List<PB> parts = new ArrayList<>();
    private final Map<String, PB> byId = new HashMap<>();
    private final Map<String, PB> byDisplay = new HashMap<>();
    private final List<Box> boxes = new ArrayList<>();
    private final Deque<Integer> boxStack = new ArrayDeque<>();
    private final Deque<GB> groups = new ArrayDeque<>();
    private final List<Item> root = new ArrayList<>();
    private final List<Directive> directives = new ArrayList<>();
    private boolean decided;
    /** A statement other than {@code autonumber} made this a sequence diagram. */
    private boolean decidedByStatement;
    private boolean delaySeen;
    private boolean footbox = true;
    private boolean hideUnlinked;
    private SourceLine hideUnlinkedLine;
    private SourceLine afterHideLine;
    private int messages;
    private int notesAndMessages;
    private int pages = 1;
    private int elements;
    private SourceLine pendingCreateLine;
    private String pendingCreateId;
    private boolean messageAdded;
    private String lastMessageTo;
    Run(List<SourceLine> lines, Map<String, String> pragmas, Limits limits) {
      this.lines = lines == null ? List.of() : lines;
      this.pragmas = pragmas == null ? Map.of() : pragmas;
      this.limits = limits;
    }

    SourceLine current() {
      return currentLine;
    }

    SequenceDiagram run() {
      while (i < lines.size()) {
        SourceLine sl = lines.get(i);
        currentLine = sl;
        String t = syntaxBlanks(sl.text()).strip();
        if (t.isEmpty()) {
          i++;
          continue;
        }
        i++;
        String pcId = pendingCreateId;
        SourceLine pcLine = pendingCreateLine;
        pendingCreateId = null;
        pendingCreateLine = null;
        messageAdded = false;
        if (hideUnlinkedLine != null && afterHideLine == null && sl != hideUnlinkedLine) {
          afterHideLine = sl;
        }
        statement(t, sl);
        if (pcId != null && !(messageAdded && pcId.equals(lastMessageTo))) {
          throw missingCreateMessage(pcId, sl);
        }
      }
      if (pendingCreateId != null) {
        throw missingCreateMessage(pendingCreateId, pendingCreateLine);
      }
      if (!decided && delaySeen) {
        throw Fail.foreign();
      }
      // a block with no statement that names a lifeline, a message or a note is not a sequence diagram: it is read
      // as an (empty) class diagram (errors.md 9)
      if (!decidedByStatement && parts.isEmpty()) {
        throw Fail.foreign();
      }
      if (hideUnlinked && notesAndMessages == 0) {
        // the oracle then reads the diagram as a class diagram and stops at the first line that is not one
        throw new Fail("Syntax Error?", afterHideLine != null ? afterHideLine : hideUnlinkedLine, false);
      }
      while (!groups.isEmpty()) {
        Item.Group g = groups.pop().close();
        append(g);
      }
      List<PB> sorted = new ArrayList<>(parts);
      sorted.sort(Comparator.comparingInt(p -> p.order));
      List<Participant> out = new ArrayList<>();
      for (PB p : sorted) {
        out.add(p.build());
      }
      return new SequenceDiagram(out, boxes, root, directives, footbox, hideUnlinked, pragmas, pages);
    }

    // ------------------------------------------------------------------------------------------------ dispatch

    private void statement(String t, SourceLine sl) {
      boolean parallel = false;
      boolean slash = false;
      if (t.startsWith("&")) {
        parallel = true;
        t = t.substring(1).strip();
        if (t.isEmpty()) {
          throw Fail.syntax();
        }
      } else if (t.startsWith("/")) {
        String after = t.substring(1).strip().toLowerCase(Locale.ROOT);
        if (after.startsWith("note ") || after.startsWith("hnote ") || after.startsWith("rnote ")) {
          slash = true;
          parallel = true;
          t = t.substring(1).strip();
        }
      }
      char c = t.charAt(0);
      if (c == '=' && t.length() >= 4 && t.startsWith("==") && t.endsWith("==")) {
        decide();
        divider(t, sl);
        return;
      }
      if (c == '.' && t.startsWith("...")) {
        delay(t, sl);
        return;
      }
      if (c == '|') {
        spacing(t, sl);
        return;
      }
      if (c == '{') {
        if (anchorStatement(t, sl, parallel)) {
          return;
        }
      }
      String anchor = null;
      String body = t;
      if (c == '{' || c == '&') {
        Matcher m = Regex.on(ANCHOR_LABEL, t);
        if (m.matches()) {
          anchor = m.group(1);
          body = m.group(2);
        }
      }
      MessageSyntax.Arrow arrow = MessageSyntax.scan(body);
      if (arrow != null) {
        message(arrow, sl, parallel, anchor);
        return;
      }
      String word = firstWord(t);
      String lw = word.toLowerCase(Locale.ROOT);
      Optional<ParticipantKind> kind = ParticipantKind.fromKeyword(lw);
      if (kind.isPresent() && afterWord(t, word)) {
        participant(kind.get(), t.substring(word.length()), sl, false);
        return;
      }
      switch (lw) {
      case "create" -> {
        create(t.substring(word.length()), sl);
        return;
      }
      case "activate", "deactivate", "destroy" -> {
        lifecycle(lw, t.substring(word.length()), sl);
        return;
      }
      case "return" -> {
        decide();
        if (messages == 0) {
          throw Fail.of("Send a message before using 'return'");
        }
        append(new Item.Return(blankToNull(t.substring(word.length()).strip()), sl));
        return;
      }
      case "autonumber" -> {
        // the one configuration statement that does not make the block a sequence diagram on its own (errors.md 9)
        decided = true;
        autonumber(t.substring(word.length()), sl);
        return;
      }
      case "autoactivate" -> {
        decide();
        String arg = t.substring(word.length()).strip().toLowerCase(Locale.ROOT);
        if (!arg.equals("on") && !arg.equals("off")) {
          throw Fail.syntax();
        }
        append(new Item.AutoActivate(arg.equals("on"), sl));
        return;
      }
      case "box" -> {
        decide();
        box(t.substring(word.length()), sl);
        return;
      }
      case "end", "endbox", "endalt", "endopt", "endloop", "endgroup", "endpar", "endbreak", "endcritical" -> {
        end(t, sl);
        return;
      }
      case "else" -> {
        decide();
        elseBranch(t.substring(word.length()), sl);
        return;
      }
      case "note", "hnote", "rnote" -> {
        if (afterWord(t, word)) {
          note(t, sl, parallel, slash);
          return;
        }
      }
      case "ref" -> {
        if (afterWord(t, word)) {
          ref(t.substring(word.length()), sl);
          return;
        }
      }
      case "newpage" -> {
        // a newpage alone does not make a sequence diagram (errors.md 9)
        pages++;
        append(new Item.NewPage(blankToNull(t.substring(word.length()).strip()), sl));
        return;
      }
      default -> {
        // fall through to the group and shared statements
      }
      }
      Matcher g = Regex.on(GROUP, t);
      if (g.matches()) {
        decide();
        group(g, sl);
        return;
      }
      if (sharedStatement(lw, word, t, sl)) {
        return;
      }
      if (t.startsWith("<style>") || t.equalsIgnoreCase("<style>")) {
        List<String> block = readUntil(sl, s -> s.strip().equalsIgnoreCase("</style>"));
        directives.add(new Directive("style", "", "", block, sl));
        return;
      }
      if (lw.startsWith("!theme")) {
        directives.add(new Directive("theme", "", t.substring(6).strip(), List.of(), sl));
        return;
      }
      if (Regex.matches(t.toLowerCase(Locale.ROOT), "(left to right|top to bottom) direction")) {
        directives.add(new Directive("direction", "", t, List.of(), sl));
        return;
      }
      if (!decided) {
        if (FOREIGN_KEYWORDS.contains(lw) || looksLikeLink(t) && !sequenceShaped(t)) {
          throw Fail.foreign();
        }
      }
      throw Fail.syntax();
    }

    private void decide() {
      decided = true;
      decidedByStatement = true;
    }

    /** A plain name followed by something that is spelled like an arrow: a sequence message that is wrong. */
    private static boolean sequenceShaped(String t) {
      int p;
      char c = t.charAt(0);
      if (c == '"') {
        int q = t.indexOf('"', 1);
        p = q < 0 ? 0 : q + 1;
      } else if (c == '?' || c == '[') {
        p = 1;
      } else {
        p = MessageSyntax.nameEnd(t, 0);
      }
      if (p == 0) {
        return false;
      }
      p = MessageSyntax.skipWs(t, p);
      int e = p;
      while (e < t.length() && !Character.isWhitespace(t.charAt(e))) {
        e++;
      }
      return Regex.matches(t.substring(p, e), "[ox]?(?:[-<>/\\\\?\\]]|\\[[^\\]]*+\\])++[ox]?");
    }

    private static boolean looksLikeLink(String t) {
      if (t.startsWith("[*]") || t.startsWith("(") || t.startsWith(":")) {
        return true;
      }
      // Either form only needs one body character adjacent to an endpoint for this probe.
      for (int i = 1; i < t.length(); i++) {
        char left = t.charAt(i - 1);
        char right = t.charAt(i);
        if ("-.=".indexOf(left) >= 0 && ">]\\/".indexOf(right) >= 0
            || "<[\\/".indexOf(left) >= 0 && "-.=".indexOf(right) >= 0) {
          return true;
        }
      }
      return false;
    }

    private static String firstWord(String t) {
      int e = 0;
      while (e < t.length() && (Character.isLetter(t.charAt(e)) || t.charAt(e) == '!' && e == 0)) {
        e++;
      }
      return t.substring(0, e);
    }

    private static boolean afterWord(String t, String word) {
      return t.length() == word.length() || Character.isWhitespace(t.charAt(word.length()));
    }

    /**
     * A no-break space between the tokens of a statement separates them like a space; the text after the first colon
     * (a label) keeps it (spec/text-nonlatin.md 5.2). A line without a colon is left as written.
     */
    private static String syntaxBlanks(String line) {
      int colon = line.indexOf(':');
      if (colon < 0 || line.lastIndexOf('\u00A0', colon) < 0) {
        return line;
      }
      return line.substring(0, colon).replace('\u00A0', ' ') + line.substring(colon);
    }

    /** The text without spaces and no-break spaces at either end (a one-line label, spec 5.2). */
    private static String trimBlanks(String s) {
      int a = 0;
      int b = s.length();
      while (a < b && (Character.isWhitespace(s.charAt(a)) || s.charAt(a) == '\u00A0')) {
        a++;
      }
      while (b > a && (Character.isWhitespace(s.charAt(b - 1)) || s.charAt(b - 1) == '\u00A0')) {
        b--;
      }
      return s.substring(a, b);
    }

    private static String blankToNull(String s) {
      return s == null || s.isBlank() ? null : s;
    }

    // ------------------------------------------------------------------------------------------- bookkeeping

    private void count() {
      if (++elements > limits.maxElements()) {
        throw Fail.of("Too many elements (limit " + limits.maxElements() + ")");
      }
    }

    private void append(Item item) {
      count();
      if (groups.isEmpty()) {
        root.add(item);
      } else {
        groups.peek().items.add(item);
      }
    }

    private PB resolve(String name, boolean quoted, SourceLine sl) {
      PB p = byId.get(name);
      // a quoted display text does not find a participant declared with an alias: it names a new one (corpus)
      if (p != null) {
        return p;
      }
      PB n = newParticipant(name, name, sl);
      n.implicit = true;
      return n;
    }

    private PB newParticipant(String id, String display, SourceLine sl) {
      count();
      PB p = new PB();
      p.id = id;
      p.display = display;
      p.index = parts.size();
      p.source = sl;
      p.boxIndex = boxStack.isEmpty() ? -1 : boxStack.peek();
      parts.add(p);
      byId.put(id, p);
      byDisplay.putIfAbsent(display, p);
      return p;
    }

    private static boolean validColour(String token) {
      if (token == null || !token.startsWith("#") || token.length() < 2) {
        return false;
      }
      for (String part : Regex.split(token.substring(1), "[/|\\\\]", -1)) {
        if (Color.parse(part).isEmpty()) {
          return false;
        }
      }
      return true;
    }

    private static String colourOrFail(String token) {
      if (!validColour(token)) {
        throw Fail.of("No such color");
      }
      return token;
    }

    private List<String> readUntil(SourceLine start, java.util.function.Predicate<String> isEnd) {
      List<String> out = new ArrayList<>();
      while (i < lines.size()) {
        String text = lines.get(i).text();
        i++;
        if (isEnd.test(text)) {
          return out;
        }
        out.add(text);
      }
      throw new Fail("Syntax Error?", start, false);
    }

    private List<String> readBlock(SourceLine start, String... words) {
      return readUntil(start, s -> {
        String x = Regex.replaceAll(s.strip().toLowerCase(Locale.ROOT), "\\s+", "");
        for (String w : words) {
          if (x.equals("end" + w)) {
            return true;
          }
        }
        return false;
      });
    }

    // ------------------------------------------------------------------------------------------- participants

    /** Reads a quoted or unquoted name at {@code s[p]}; returns {name, end position as string, quoted flag}. */
    private static Object[] readName(String s, int p) {
      if (p < s.length() && s.charAt(p) == '"') {
        int q = s.indexOf('"', p + 1);
        if (q < p + 2) {
          throw Fail.syntax();
        }
        return new Object[] { s.substring(p + 1, q), q + 1, true };
      }
      int q = MessageSyntax.nameEnd(s, p);
      if (q == p) {
        throw Fail.syntax();
      }
      return new Object[] { s.substring(p, q), q, false };
    }

    private void participant(ParticipantKind kind, String rest, SourceLine sl, boolean created) {
      if (kind == ParticipantKind.PARTICIPANT || created) {
        decide();
      }
      String s = rest.strip();
      boolean bodyStart = false;
      if (s.endsWith("{")) {
        throw Fail.foreign();
      }
      String link = null;
      int lk = s.indexOf("[[");
      if (lk > 0 && s.endsWith("]]")) {
        link = s.substring(lk);
        s = s.substring(0, lk).strip();
      }
      if (s.endsWith("[") && !s.endsWith("[[")) {
        bodyStart = true;
        s = s.substring(0, s.length() - 1).strip();
      }
      if (s.isEmpty()) {
        throw Fail.syntax();
      }
      Object[] first = readName(s, 0);
      int p = MessageSyntax.skipWs(s, (Integer) first[1]);
      String id = (String) first[0];
      String display = id;
      boolean hasAlias = false;
      if (p < s.length() && s.regionMatches(true, p, "as", 0, 2) && p + 2 < s.length()
          && Character.isWhitespace(s.charAt(p + 2))) {
        hasAlias = true;
        Object[] second = readName(s, MessageSyntax.skipWs(s, p + 2));
        p = MessageSyntax.skipWs(s, (Integer) second[1]);
        boolean q1 = (Boolean) first[2];
        boolean q2 = (Boolean) second[2];
        if (q2) {
          id = (String) first[0];
          display = (String) second[0];
        } else if (q1) {
          display = (String) first[0];
          id = (String) second[0];
        } else {
          display = (String) first[0];
          id = (String) second[0];
        }
      }
      String stereotype = null;
      String color = null;
      int order = 0;
      while (p < s.length()) {
        if (s.startsWith("<<", p)) {
          int q = OpenIconic.indexOfClose(s, p + 2);
          if (q < 0) {
            throw Fail.syntax();
          }
          stereotype = s.substring(p + 2, q).strip();
          p = MessageSyntax.skipWs(s, q + 2);
        } else if (s.regionMatches(true, p, "order", 0, 5) && p + 5 < s.length()
            && Character.isWhitespace(s.charAt(p + 5))) {
          int q = MessageSyntax.skipWs(s, p + 5);
          int e = q;
          if (e < s.length() && s.charAt(e) == '-') {
            e++;
          }
          int digitsStart = e;
          while (e < s.length() && Character.isDigit(s.charAt(e))) {
            e++;
          }
          if (e == digitsStart || e - digitsStart > 9) {
            throw Fail.syntax();
          }
          order = Integer.parseInt(s.substring(q, e));
          p = MessageSyntax.skipWs(s, e);
        } else if (s.charAt(p) == '#') {
          int e = p;
          while (e < s.length() && !Character.isWhitespace(s.charAt(e))) {
            e++;
          }
          color = colourOrFail(s.substring(p, e));
          p = MessageSyntax.skipWs(s, e);
        } else {
          throw Fail.syntax();
        }
      }
      if (bodyStart && kind == ParticipantKind.DATABASE) {
        throw Fail.foreign();
      }
      if (bodyStart && hasAlias) {
        throw Fail.syntax();
      }
      List<String> body = List.of();
      if (bodyStart) {
        body = new ArrayList<>(readUntil(sl, x -> x.strip().equals("]")).stream().map(x -> x.isBlank() ? "" : x.stripLeading()).toList());
        if (body.isEmpty()) {
          throw new Fail("Internal error: empty participant body", lines.get(i - 1), false);
        }
      }
      PB pb = byId.get(id);
      if (pb != null) {
        if (pb.byLifecycle) {
          // a later declaration of a participant that only an activate has named keeps its plain display but takes
          // the declaration's place in the row (corpus nl-generic-functions GFI-001)
          pb.byLifecycle = false;
          parts.remove(pb);
          parts.add(pb);
          for (int k = 0; k < parts.size(); k++) {
            parts.get(k).index = k;
          }
        }
        if (pb.introducedByNote && pb.boxIndex < 0 && !boxStack.isEmpty()) {
          pb.boxIndex = boxStack.peek();
        }
        return;
      }
      if (pb == null) {
        pb = newParticipant(id, display, sl);
      } else {
        pb.display = display;
        pb.implicit = false;
        byDisplay.putIfAbsent(display, pb);
      }
      pb.kind = kind;
      pb.stereotype = stereotype;
      pb.color = color;
      pb.link = link;
      pb.order = order;
      pb.body = body;
      pb.created = created;
      if (created) {
        pendingCreateId = pb.id;
        pendingCreateLine = sl;
        append(new Item.Lifecycle(LifecycleAction.CREATE, pb.id, null, sl));
      }
    }

    private Fail missingCreateMessage(String id, SourceLine at) {
      return new Fail("Put a message to \"" + id + "\" immediately after its create command", at, false);
    }

    private void create(String rest, SourceLine sl) {
      decide();
      String s = rest.strip();
      if (s.isEmpty()) {
        throw Fail.syntax();
      }
      String w = firstWord(s);
      Optional<ParticipantKind> k = ParticipantKind.fromKeyword(w);
      if (k.isPresent() && afterWord(s, w) && s.length() > w.length()) {
        participant(k.get(), s.substring(w.length()), sl, true);
        // a declaration of an existing participant is ignored by participant(); still require the message
        if (pendingCreateId == null) {
          Object[] n = readName(s.substring(w.length()).strip(), 0);
          pendingCreateId = byId.containsKey((String) n[0]) ? (String) n[0] : null;
          pendingCreateLine = sl;
        }
        return;
      }
      Object[] n = readName(s, 0);
      int p = MessageSyntax.skipWs(s, (Integer) n[1]);
      if (p < s.length()) {
        // create Name as Alias ... : same grammar as a declaration
        participant(ParticipantKind.PARTICIPANT, s, sl, true);
        return;
      }
      PB pb = resolve((String) n[0], (Boolean) n[2], sl);
      pb.created = true;
      pendingCreateId = pb.id;
      pendingCreateLine = sl;
      append(new Item.Lifecycle(LifecycleAction.CREATE, pb.id, null, sl));
    }

    private void lifecycle(String word, String rest, SourceLine sl) {
      decide();
      List<Item> cur = groups.isEmpty() ? root : groups.peek().items;
      if (!cur.isEmpty() && cur.get(cur.size() - 1) instanceof Item.Delay) {
        // decision 1323: an activate, deactivate or destroy straight after a '...' is an error
        throw Fail.of("'" + word + "' cannot immediately follow a delay");
      }
      String s = rest.strip();
      LifecycleAction act = switch (word) {
      case "activate" -> LifecycleAction.ACTIVATE;
      case "deactivate" -> LifecycleAction.DEACTIVATE;
      default -> LifecycleAction.DESTROY;
      };
      if (s.isEmpty()) {
        append(new Item.Lifecycle(act, null, null, sl));
        return;
      }
      Object[] n = readName(s, 0);
      int p = MessageSyntax.skipWs(s, (Integer) n[1]);
      String color = null;
      if (p < s.length()) {
        if (!word.equals("activate") || s.charAt(p) != '#') {
          throw Fail.syntax();
        }
        String tok = s.substring(p).strip();
        if (!Regex.matches(tok, "#\\w+")) {
          throw Fail.syntax();
        }
        color = colourOrFail(tok);
      }
      boolean known = byId.containsKey((String) n[0]);
      PB pb = resolve((String) n[0], (Boolean) n[2], sl);
      pb.byLifecycle |= !known;
      append(new Item.Lifecycle(act, pb.id, color, sl));
    }

    // ---------------------------------------------------------------------------------------------- messages

    private boolean anchorStatement(String t, SourceLine sl, boolean parallel) {
      Matcher m = Regex.on(Regex.compile("^\\{(\\w+)\\}\\s*<->\\s*\\{(\\w+)\\}\\s*(?::(.*))?$"), t);
      if (!m.matches()) {
        return false;
      }
      decide();
      append(new Item.AnchorArrow(m.group(1), m.group(2), m.group(3) == null ? null : blankToNull(m.group(3).strip()),
          sl));
      return true;
    }

    private void message(MessageSyntax.Arrow a, SourceLine sl, boolean parallel, String anchor) {
      boolean dotted = a.dashes() >= 2;
      boolean bold = false;
      boolean hidden = false;
      String color = null;
      boolean classSignal = false;
      for (String tok : a.style()) {
        String lt = tok.toLowerCase(Locale.ROOT);
        if (tok.startsWith("#")) {
          color = colourOrFail(tok);
        } else if (lt.equals("dashed") || lt.equals("dotted")) {
          dotted = true;
          classSignal = true;
        } else if (lt.equals("bold")) {
          bold = true;
        } else if (lt.equals("hidden")) {
          hidden = true;
        } else if (lt.equals("plain") || Regex.matches(lt, "thickness=\\d+")) {
          classSignal = true;
          if (decided) {
            throw Fail.of("No such color");
          }
        } else {
          if (lt.startsWith("thickness=") && !decided) {
            classSignal = true;
          } else {
            throw Fail.syntax();
          }
        }
      }
      if (classSignal && !decided) {
        throw Fail.foreign();
      }
      decide();

      // the head decides the direction: `E <-o C` is a message from C (a marker at the right end does not make it
      // one from E; SEQ-09 g-none)
      boolean forward = !a.rightTip().isNone() && !(a.rightTip().head() == Head.NONE && a.leftTip().head() != Head.NONE);
      MessageSyntax.Endpoint left = a.left();
      MessageSyntax.Endpoint right = a.right();
      PB lp = left.end() == End.PARTICIPANT ? resolve(left.name(), left.quoted(), sl) : null;
      PB rp = right.end() == End.PARTICIPANT ? resolve(right.name(), right.quoted(), sl) : null;
      MessageSyntax.Endpoint fromE = forward ? left : right;
      MessageSyntax.Endpoint toE = forward ? right : left;
      PB from = forward ? lp : rp;
      PB to = forward ? rp : lp;
      Tip fromTip = forward ? a.leftTip() : a.rightTip();
      Tip toTip = forward ? a.rightTip() : a.leftTip();

      String rest = a.rest();
      int colon = rest.indexOf(':');
      String pre = (colon < 0 ? rest : rest.substring(0, colon)).strip();
      String label = colon < 0 ? null : blankToNull(trimBlanks(rest.substring(colon + 1)));
      List<Shortcut> shortcuts = new ArrayList<>();
      int p = 0;
      while (p < pre.length()) {
        char ch = pre.charAt(p);
        if (Character.isWhitespace(ch)) {
          p++;
        } else if (pre.startsWith("++", p)) {
          shortcuts.add(new Shortcut(LifecycleAction.ACTIVATE, to == null ? null : to.id, null));
          p += 2;
        } else if (pre.startsWith("--", p)) {
          shortcuts.add(new Shortcut(LifecycleAction.DEACTIVATE, from == null ? null : from.id, null));
          p += 2;
        } else if (pre.startsWith("**", p)) {
          shortcuts.add(new Shortcut(LifecycleAction.CREATE, to == null ? null : to.id, null));
          if (to != null) {
            to.created = true;
          }
          p += 2;
        } else if (pre.startsWith("!!", p)) {
          shortcuts.add(new Shortcut(LifecycleAction.DESTROY, to == null ? null : to.id, null));
          p += 2;
        } else if (ch == '#' && !shortcuts.isEmpty()
            && shortcuts.get(shortcuts.size() - 1).action() == LifecycleAction.ACTIVATE) {
          int e = p;
          while (e < pre.length() && !Character.isWhitespace(pre.charAt(e))) {
            e++;
          }
          Shortcut last = shortcuts.remove(shortcuts.size() - 1);
          shortcuts.add(new Shortcut(last.action(), last.participant(), colourOrFail(pre.substring(p, e))));
          p = e;
        } else {
          throw Fail.syntax();
        }
      }
      Item.Message m = new Item.Message(from == null ? null : from.id, to == null ? null : to.id, fromE.end(),
          toE.end(), fromTip, toTip, dotted, color, bold, hidden, !forward, label, shortcuts, parallel, anchor, sl);
      append(m);
      messages++;
      notesAndMessages++;
      messageAdded = true;
      lastMessageTo = to == null ? null : to.id;
    }

    // ----------------------------------------------------------------------------------------------- notes, ref

    private void note(String t, SourceLine sl, boolean parallel, boolean slash) {
      Matcher m = Regex.on(NOTE, t);
      if (!m.matches()) {
        throw Fail.syntax();
      }
      decide();
      Item.NoteKind kind = Item.NoteKind.valueOf(m.group(1).toUpperCase(Locale.ROOT));
      String s = m.group(2).strip();
      String pw = firstWord(s);
      Item.NotePosition pos;
      switch (pw.toLowerCase(Locale.ROOT)) {
      case "left" -> pos = Item.NotePosition.LEFT;
      case "right" -> pos = Item.NotePosition.RIGHT;
      case "over" -> pos = Item.NotePosition.OVER;
      case "across" -> pos = Item.NotePosition.ACROSS;
      default -> throw Fail.syntax();
      }
      if (s.length() > pw.length() && !Character.isWhitespace(s.charAt(pw.length())) && s.charAt(pw.length()) != ':') {
        throw Fail.syntax();
      }
      int p = MessageSyntax.skipWs(s, pw.length());
      if (pos != Item.NotePosition.ACROSS && s.regionMatches(true, p, "of", 0, 2)
          && (p + 2 == s.length() || Character.isWhitespace(s.charAt(p + 2)))) {
        p = MessageSyntax.skipWs(s, p + 2);
      }
      List<String> names = new ArrayList<>();
      if (pos != Item.NotePosition.ACROSS) {
        while (p < s.length() && (s.charAt(p) == '"' || MessageSyntax.isNameChar(s.charAt(p)))) {
          Object[] n = readName(s, p);
          String name = (String) n[0];
          PB participant = byId.get(name);
          if (participant == null) {
            participant = resolve(name, (Boolean) n[2], sl);
            participant.introducedByNote = true;
          }
          names.add(participant.id);
          p = MessageSyntax.skipWs(s, (Integer) n[1]);
          if (pos == Item.NotePosition.OVER && p < s.length() && s.charAt(p) == ',') {
            p = MessageSyntax.skipWs(s, p + 1);
            continue;
          }
          break;
        }
        if (pos == Item.NotePosition.OVER && names.isEmpty()) {
          throw Fail.syntax();
        }
      }
      String stereotype = null;
      if (s.startsWith("<<", p)) {
        int q = OpenIconic.indexOfClose(s, p + 2);
        if (q < 0) {
          throw Fail.syntax();
        }
        stereotype = s.substring(p + 2, q).strip();
        p = MessageSyntax.skipWs(s, q + 2);
      }
      String color = null;
      if (p < s.length() && s.charAt(p) == '#') {
        int e = p;
        while (e < s.length() && !Character.isWhitespace(s.charAt(e)) && s.charAt(e) != ':') {
          e++;
        }
        // the oracle accepts any colour word on a note (an unknown one is simply not applied)
        color = s.substring(p, e);
        p = MessageSyntax.skipWs(s, e);
      }
      List<String> text;
      if (p < s.length()) {
        if (s.charAt(p) != ':') {
          throw Fail.syntax();
        }
        text = List.of(trimBlanks(s.substring(p + 1)));
      } else {
        // in a block note a written \n stays text (SEQ-21/p only breaks the one-line form and table rows)
        text = readBlock(sl, "note", "hnote", "rnote").stream()
            .map(x -> x.stripLeading().startsWith("|") ? x : x.replace("\\n", "~\\n")).toList();
      }
      boolean shortForm = names.isEmpty() && pos != Item.NotePosition.ACROSS;
      append(new Item.Note(kind, pos, names, shortForm, color, stereotype, text, parallel, slash, sl));
      notesAndMessages++;
    }

    private void ref(String rest, SourceLine sl) {
      decide();
      String s = rest.strip();
      if (!s.regionMatches(true, 0, "over", 0, 4) || s.length() > 4 && !Character.isWhitespace(s.charAt(4))) {
        throw Fail.syntax();
      }
      int p = MessageSyntax.skipWs(s, 4);
      List<String> names = new ArrayList<>();
      while (p < s.length()) {
        Object[] n = readName(s, p);
        names.add(resolve((String) n[0], (Boolean) n[2], sl).id);
        p = MessageSyntax.skipWs(s, (Integer) n[1]);
        if (p < s.length() && s.charAt(p) == ',') {
          p = MessageSyntax.skipWs(s, p + 1);
        } else {
          break;
        }
      }
      if (names.isEmpty()) {
        throw Fail.syntax();
      }
      List<String> text;
      if (p < s.length()) {
        if (s.charAt(p) != ':') {
          throw Fail.syntax();
        }
        text = List.of(trimBlanks(s.substring(p + 1)));
      } else {
        text = readUntil(sl, x -> Regex.matches(x.strip().toLowerCase(Locale.ROOT), "end\\s*(ref)?"));
      }
      append(new Item.Ref(names, text, sl));
    }

    // ----------------------------------------------------------------------------------------------- structure

    private void divider(String t, SourceLine sl) {
      String raw = t.substring(2, t.length() - 2);
      String inner = raw.strip();
      append(new Item.Divider(blankToNull(inner), !inner.isEmpty() && raw.endsWith(" "), sl));
    }

    private void delay(String t, SourceLine sl) {
      String text;
      if (Regex.matches(t, "^\\.{3,}$")) {
        text = null;
      } else if (t.length() >= 6 && t.endsWith("...")) {
        text = blankToNull(t.substring(3, t.length() - 3).strip());
      } else {
        throw Fail.syntax();
      }
      // a delay decides nothing: a diagram of nothing but delays is a description diagram for the oracle
      delaySeen = true;
      append(new Item.Delay(text, sl));
    }

    private void spacing(String t, SourceLine sl) {
      decide();
      if (t.equals("|||")) {
        append(new Item.Spacing(25, sl));
        return;
      }
      Matcher m = Regex.on(Regex.compile("^\\|\\|(\\d{1,6})\\|\\|$"), t);
      if (!m.matches()) {
        throw Fail.syntax();
      }
      append(new Item.Spacing(Integer.parseInt(m.group(1)), sl));
    }

    private void box(String rest, SourceLine sl) {
      String s = rest.strip();
      if (!rest.isEmpty() && !Character.isWhitespace(rest.charAt(0))) {
        throw Fail.syntax();
      }
      String color = null;
      int sp = s.lastIndexOf(' ');
      String lastTok = s.substring(sp + 1);
      if (lastTok.startsWith("#")) {
        color = colourOrFail(lastTok);
        s = sp < 0 ? "" : s.substring(0, sp).strip();
      }
      String title = s;
      if (title.length() >= 2 && title.startsWith("\"") && title.endsWith("\"")
          && title.indexOf('"', 1) == title.length() - 1) {
        title = title.substring(1, title.length() - 1);
      }
      count();
      if (boxStack.size() >= limits.maxNestingDepth()) {
        // the layout walks the chain of enclosing boxes for every box: thousands of levels took minutes (decision 1347)
        throw Fail.nestingLimit(limits.maxNestingDepth());
      }
      boxes.add(new Box(blankToNull(title), color, boxStack.isEmpty() ? -1 : boxStack.peek(), sl));
      boxStack.push(boxes.size() - 1);
    }

    private void end(String t, SourceLine sl) {
      Matcher m = Regex.on(END_BLOCK, t);
      boolean closesGroup = m.matches()
          && Regex.matches(m.group(1).toLowerCase(Locale.ROOT), "alt|opt|loop|group|par|break|critical");
      if (!closesGroup && Regex.matches(t.toLowerCase(Locale.ROOT), "end\\s*(alt|opt|loop|group|par|break|critical)\\s.*")) {
        closesGroup = true;
      }
      if (t.equalsIgnoreCase("end") || closesGroup) {
        decide();
        if (groups.isEmpty()) {
          throw Fail.of("Cannot create group");
        }
        Item.Group g = groups.pop().close();
        append(g);
        return;
      }
      if (m.matches() && m.group(1).equalsIgnoreCase("box")) {
        decide();
        if (boxStack.isEmpty()) {
          throw Fail.of("Missing starting box");
        }
        boxStack.pop();
        return;
      }
      throw Fail.syntax();
    }

    private void elseBranch(String rest, SourceLine sl) {
      if (!rest.isEmpty() && !Character.isWhitespace(rest.charAt(0))) {
        throw Fail.syntax();
      }
      if (groups.isEmpty()) {
        throw Fail.of("Cannot create group");
      }
      GB g = groups.peek();
      g.done.add(new Item.Branch(g.condition, g.items, g.branchSource, g.branchColor));
      g.items = new ArrayList<>();
      String cond = rest.strip();
      g.branchColor = null;
      if (cond.startsWith("#")) {
        int e = cond.indexOf(' ');
        String tok = e < 0 ? cond : cond.substring(0, e);
        if (validColour(tok)) {
          g.branchColor = tok;
          cond = e < 0 ? "" : cond.substring(e).strip();
        }
      }
      g.condition = blankToNull(cond);
      g.branchSource = sl;
    }

    private void group(Matcher m, SourceLine sl) {
      if (groups.size() >= limits.maxNestingDepth()) {
        throw Fail.nestingLimit(limits.maxNestingDepth());
      }
      Item.GroupKind kind = Item.GroupKind.valueOf(m.group(1).toUpperCase(Locale.ROOT));
      String color = null;
      boolean attachedColor = false;
      if (m.group(2) != null) {
        color = colourOrFail(m.group(2));
        attachedColor = true;
      }
      String title = m.group(3) == null ? "" : m.group(3).strip();
      if (color == null && title.startsWith("#")) {
        int e = title.indexOf(' ');
        String tok = e < 0 ? title : title.substring(0, e);
        if (validColour(tok)) {
          color = tok;
          title = e < 0 ? "" : title.substring(e).strip();
        }
      }
      String tab;
      String label;
      if (kind == Item.GroupKind.GROUP) {
        tab = title;
        label = null;
        int b = title.indexOf('[');
        if (b >= 0 && title.endsWith("]")) {
          tab = title.substring(0, b).strip();
          String inner = title.substring(b);
          if (inner.startsWith("[[") && inner.endsWith("]]")) {
            label = inner;
          } else {
            label = inner.substring(1, inner.length() - 1);
          }
        }
      } else {
        tab = m.group(1).toLowerCase(Locale.ROOT);
        label = blankToNull(title);
      }
      count();
      GB gb = new GB(kind, tab, label, color, sl);
      gb.tabColor = attachedColor;
      groups.push(gb);
    }

    // ------------------------------------------------------------------------------------------ autonumber

    private void autonumber(String rest, SourceLine sl) {
      if (!rest.isEmpty() && !Character.isWhitespace(rest.charAt(0))) {
        throw Fail.syntax();
      }
      List<String> tok = tokens(rest.strip());
      Item.AutoNumberMode mode = Item.AutoNumberMode.START;
      String start = null;
      Integer step = null;
      String format = null;
      String level = null;
      int k = 0;
      if (!tok.isEmpty()) {
        String w = tok.get(0).toLowerCase(Locale.ROOT);
        if (w.equals("stop")) {
          mode = Item.AutoNumberMode.STOP;
          k = 1;
        } else if (w.equals("resume")) {
          mode = Item.AutoNumberMode.RESUME;
          k = 1;
        } else if (w.equals("inc")) {
          mode = Item.AutoNumberMode.INC;
          if (tok.size() != 2 || !Regex.matches(tok.get(1), "[A-Za-z]")) {
            throw Fail.syntax();
          }
          level = tok.get(1).toUpperCase(Locale.ROOT);
          k = 2;
        }
      }
      if (mode == Item.AutoNumberMode.START || mode == Item.AutoNumberMode.RESUME) {
        int nums = 0;
        while (k < tok.size()) {
          String x = tok.get(k);
          if (x.startsWith("\"")) {
            if (format != null || x.length() < 2 || !x.endsWith("\"")) {
              throw Fail.syntax();
            }
            format = x.substring(1, x.length() - 1);
          } else if (Regex.on(AUTONUMBER_START, x).matches() && x.length() < 40 && format == null && nums < 2) {
            if (mode == Item.AutoNumberMode.START && nums == 0) {
              start = x;
            } else {
              if (x.contains(".") || x.length() > 9) {
                throw Fail.syntax();
              }
              step = Integer.parseInt(x);
            }
            nums++;
          } else {
            throw Fail.syntax();
          }
          k++;
        }
        if (mode == Item.AutoNumberMode.START && start != null && start.contains(".") && step != null) {
          throw Fail.syntax();
        }
        if (start != null && !start.contains(".") && start.length() > 9) {
          throw Fail.syntax();
        }
      } else if (k < tok.size()) {
        throw Fail.syntax();
      }
      if (mode == Item.AutoNumberMode.START && start != null && !start.contains(".") && step == null
          && tok.size() > 1 && Regex.matches(tok.get(1), "\\d+")) {
        step = Integer.parseInt(tok.get(1));
      }
      append(new Item.AutoNumber(mode, start, step, format, level, sl));
    }

    /** Splits on white space, keeping a double quoted run (with its quotes) as one token. */
    private static List<String> tokens(String s) {
      List<String> out = new ArrayList<>();
      int p = 0;
      while (p < s.length()) {
        if (Character.isWhitespace(s.charAt(p))) {
          p++;
          continue;
        }
        int e = p;
        if (s.charAt(p) == '"') {
          int q = s.indexOf('"', p + 1);
          e = q < 0 ? s.length() : q + 1;
        } else {
          while (e < s.length() && !Character.isWhitespace(s.charAt(e))) {
            e++;
          }
        }
        out.add(s.substring(p, e));
        p = e;
      }
      return out;
    }

    // ----------------------------------------------------------------------------------- shared statements

    private boolean sharedStatement(String lw, String word, String t, SourceLine sl) {
      String rest = t.substring(word.length());
      if ((lw.equals("left") || lw.equals("right") || lw.equals("center")) && afterWord(t, word)) {
        String r = rest.strip();
        String w2 = firstWord(r).toLowerCase(Locale.ROOT);
        if (w2.equals("header") || w2.equals("footer") || w2.equals("title") || w2.equals("caption")) {
          headerLike(w2, lw, r.substring(w2.length()).strip(), sl);
          return true;
        }
        return false;
      }
      boolean colonForm = rest.startsWith(":") && !lw.equals("hide") && !lw.equals("show");
      if (!SHARED_KEYWORDS.contains(lw) || !afterWord(t, word) && !colonForm) {
        return false;
      }
      String r = rest.strip();
      if (colonForm) {
        r = r.substring(1).strip();
      }
      switch (lw) {
      case "title", "caption", "header", "footer" -> headerLike(lw, "", r, sl);
      case "legend" -> {
        String opt = r.toLowerCase(Locale.ROOT);
        if (!Regex.matches(opt, "((top|bottom)(\\s+(left|right|center))?|(left|right|center)(\\s+(top|bottom))?)?")) {
          throw Fail.syntax();
        }
        List<String> body = readBlock(sl, "legend");
        directives.add(new Directive("legend", opt, "", body, sl));
      }
      case "skinparam" -> skinparam(r, sl);
      case "sprite" -> {
        List<String> body = List.of();
        if (r.contains("<svg") && !r.contains("</svg>")) {
          body = readUntil(sl, x -> x.contains("</svg>"));
        } else if (r.endsWith("{")) {
          body = readUntil(sl, x -> x.strip().equals("}"));
        }
        directives.add(new Directive("sprite", "", r, body, sl));
      }
      case "hide", "show" -> {
        String what = r.toLowerCase(Locale.ROOT);
        if (what.isEmpty()) {
          throw Fail.syntax();
        }
        if (what.equals("footbox")) {
          footbox = lw.equals("show");
        } else if (what.equals("unlinked") && lw.equals("hide")) {
          hideUnlinked = true;
          hideUnlinkedLine = sl;
        }
        directives.add(new Directive(lw, "", r, List.of(), sl));
      }
      case "scale" -> {
        if (!org.hl7.fhir.uml.model.CommonCommandParser.isScaleStatement(t)) {
          if (r.isEmpty() || r.charAt(0) == '-' && r.length() > 1 && !Character.isDigit(r.charAt(1)) || r.charAt(0) == '<') {
            return false; // "scale -> Bob": a message from a participant called scale
          }
          if (org.hl7.fhir.uml.model.CommonCommandParser.isScaleLink(t)) {
            return false; // "scale -3" is the link scale - 3: not a sequence statement (spec scale.md 11)
          }
          String problem = org.hl7.fhir.uml.model.CommonCommandParser.scaleProblem(t);
          throw new Fail(problem == null ? "Syntax Error?" : problem, null, false);
        }
        String zero = org.hl7.fhir.uml.model.CommonCommandParser.scaleProblem(t);
        if (zero != null) {
          throw new Fail(zero, null, false);
        }
        directives.add(new Directive(lw, "", r, List.of(), sl));
      }
      default -> directives.add(new Directive(lw, "", r, List.of(), sl));
      }
      return true;
    }

    /** Drops the leading whitespace every line of a multi-line block shares, counted in characters (spec 17.9). */
    private static List<String> dedent(List<String> body) {
      if (body.size() < 2) {
        return body;
      }
      int common = Integer.MAX_VALUE;
      for (String l : body) {
        int k = 0;
        while (k < l.length() && (l.charAt(k) == '\t' || l.charAt(k) == ' ')) {
          k++;
        }
        common = Math.min(common, k);
      }
      List<String> out = new ArrayList<>();
      for (String l : body) {
        // a real tab is written as the escape the text layer turns into a tab stop
        out.add((common == Integer.MAX_VALUE ? l : l.substring(common)).replace("\t", "\\t"));
      }
      return out;
    }

    private void headerLike(String kw, String align, String text, SourceLine sl) {
      if (text.isEmpty()) {
        List<String> body = dedent(readBlock(sl, kw));
        directives.add(new Directive(kw, align, "", body, sl));
      } else {
        directives.add(new Directive(kw, align, text, List.of(), sl));
      }
    }

    private void skinparam(String r, SourceLine sl) {
      if (r.isEmpty() || SkinparamReader.isNameOnly("skinparam " + r)) {
        throw Fail.syntax();
      }
      int open = r.indexOf('{');
      if (open >= 0 && r.endsWith("{")) {
        String name = r.substring(0, open).strip();
        List<String> body = new ArrayList<>();
        int depth = 1;
        boolean closed = false;
        while (i < lines.size()) {
          String x = lines.get(i).text();
          i++;
          String sx = x.strip();
          if (sx.endsWith("{")) {
            depth++;
          }
          if (sx.equals("}")) {
            depth--;
            if (depth == 0) {
              closed = true;
              break;
            }
          }
          body.add(x);
        }
        if (!closed) {
          throw Fail.syntax();
        }
        directives.add(new Directive("skinparam", name, "", body, sl));
      } else {
        directives.add(new Directive("skinparam", "", r, List.of(), sl));
      }
    }
  }
}
