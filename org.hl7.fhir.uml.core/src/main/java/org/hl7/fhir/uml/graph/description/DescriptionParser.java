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
package org.hl7.fhir.uml.graph.description;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.graph.NoteHeader;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.text.OpenIconic;

/**
 * Hand-written, line-oriented parser for description diagrams (component, deployment, use case), following
 * {@code docs/spec/description.md}. Input is untrusted: nothing here throws, the first problem becomes one error
 * {@link Issue} (decision D8) reported against the file and line it is on, and no model is produced.
 *
 * <p>
 * The parser also decides whether the block is a description diagram at all (spec section 1): a block with no
 * statement that only description diagrams have, or whose first deciding statement is class, state, activity or
 * sequence syntax, is {@link DescriptionParseResult.Outcome#NOT_DESCRIPTION}.
 */
public final class DescriptionParser {

  private static final String NAME_CHAR = "[\\p{L}\\p{M}\\p{N}_$.]";
  private static final Pattern NAME_AT = Regex.compile(NAME_CHAR + "++(?:::" + NAME_CHAR + "++)*+");
  private static final Pattern BARE_ELEMENT = Regex.compile(
      "^(\"[^\"]+\"|[\\p{L}\\p{M}\\p{N}_]+)((?:\\s++<<[^<>]*+>>)*+(?:\\s++\\$[\\p{L}\\p{N}_]++)*+(?:\\s+#\\S+)?)$");
  private static final Pattern NAME_CHAR_RE = Regex.compile("[\\p{L}\\p{N}_]");
  private static final Pattern WORD = Regex.compile("^(\\S+)");
  private static final Pattern END_NOTE = Regex.compile("^end\\s*note$", Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_OF = Regex.compile(
      "^(?:floating\\s+)?(?:note|hnote|rnote)\\s+(left|right|top|bottom)\\s+of\\s+", Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_ON_LINK = Regex.compile(
      "^(?:floating\\s+)?(?:note|hnote|rnote)(?:\\s+(left|right|top|bottom))?\\s+on\\s+link", Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_LAST = Regex.compile("^(?:note|hnote|rnote)\\s+(left|right|top|bottom)",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_FLOAT_TEXT = Regex.compile("^(?:floating\\s+)?(?:note|hnote|rnote)\\s+\"([^\"]*)\"\\s+as\\s+(" + NAME_CHAR + "+)"
      + "((?:\\s+#\\S+)?)$", Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_FLOAT_BLOCK = Regex.compile("^(?:floating\\s+)?(?:note|hnote|rnote)\\s+as\\s+(" + NAME_CHAR + "+)"
      + "((?:\\s+#\\S+)?)$", Pattern.CASE_INSENSITIVE);

  private static final Map<String, ElementKind> KEYWORDS = new LinkedHashMap<>();
  static {
    for (ElementKind k : ElementKind.values()) {
      if (k != ElementKind.PORT) {
        KEYWORDS.put(k.name().toLowerCase(Locale.ROOT), k);
      }
    }
    KEYWORDS.put("port", ElementKind.PORT);
    KEYWORDS.put("portin", ElementKind.PORT);
    KEYWORDS.put("portout", ElementKind.PORT);
  }

  /** Keywords that sequence or class diagrams also have: they alone do not make a description diagram. */
  private static final Set<ElementKind> AMBIGUOUS = Set.of(ElementKind.ACTOR, ElementKind.BOUNDARY,
      ElementKind.CONTROL, ElementKind.ENTITY, ElementKind.DATABASE, ElementKind.COLLECTIONS, ElementKind.QUEUE,
      ElementKind.INTERFACE, ElementKind.CIRCLE);
  /** Of those, the ones that make a later class declaration an error (spec 1.1) rather than a class diagram. */
  private static final Set<ElementKind> NOT_CLASSLIKE = Set.of(ElementKind.ACTOR, ElementKind.BOUNDARY,
      ElementKind.CONTROL, ElementKind.COLLECTIONS, ElementKind.QUEUE, ElementKind.DATABASE);
  private static final Set<String> HIDDEN_ARCHIMATE = Set.of("business", "application", "motivation", "strategy",
      "technology", "physical", "implementation");
  private static final Set<String> CLASS_WORDS = Set.of("class", "abstract", "enum", "annotation", "object", "map",
      "struct", "exception", "metaclass", "protocol", "stereotype", "diamond", "namespace");
  private static final Set<String> OTHER_FAMILY_WORDS = Set.of("state", "participant", "start", "stop", "end",
      "repeat", "while", "partition", "swimlane", "fork", "split", "mindmap", "wbs", "salt", "json", "yaml",
      "autonumber", "activate", "deactivate", "box", "alt", "opt", "loop", "par", "ref", "return", "robust",
      "concise", "clock", "binary", "analog", "gantt", "project", "chen", "ditaa", "jcckit");

  private DescriptionParser() {
  }

  /** Parses a preprocessed block. */
  public static DescriptionParseResult parse(PreprocessResult pre, Limits limits) {
    return parse(pre.lines(), pre.block().file(), pre.pragmas(), limits);
  }

  /**
   * Parses preprocessed lines.
   *
   * @param lines       the lines with their origins
   * @param diagramFile the file the diagram is in (issues are reported against it)
   * @param pragmas     pragmas from the preprocessor, lower-case names
   * @param limits      size limits; {@link Limits#maxElements()} bounds elements, links and notes
   */
  public static DescriptionParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits) {
    return parse(lines, diagramFile, pragmas, limits, LayoutClock.NO_DEADLINE);
  }

  /**
   * Parses a preprocessed block until {@code deadline} ({@link System#nanoTime()} scale, read through
   * {@link LayoutClock}): the parse polls it at every statement and, once it has passed, ends with the error "The layout
   * time budget was exceeded" (decision 1416). The caller reads the deadline again and reports the block's budget error.
   */
  public static DescriptionParseResult parse(PreprocessResult pre, Limits limits, long deadline) {
    String file = pre.block().file() == null ? "" : pre.block().file();
    try {
      return parse(pre.lines(), file, pre.pragmas(), limits, deadline);
    } catch (LayoutClock.Expired e) {
      return new DescriptionParseResult(DescriptionParseResult.Outcome.ERROR, Optional.empty(),
          List.of(Issue.error(file, 0, e.getMessage())));
    }
  }

  private static DescriptionParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits, long deadline) {
    // every line read, in every loop of the parse, polls the deadline (decision 1416)
    Run run = new Run(LayoutClock.polled(lines, deadline), pragmas, limits == null ? Limits.defaults() : limits);
    String file = diagramFile == null ? "" : diagramFile;
    try {
      DescriptionDiagram d = run.run();
      if (d == null) {
        return new DescriptionParseResult(DescriptionParseResult.Outcome.NOT_DESCRIPTION, Optional.empty(), List.of());
      }
      return new DescriptionParseResult(DescriptionParseResult.Outcome.DESCRIPTION, Optional.of(d), List.of());
    } catch (Fail f) {
      if (f.foreign) {
        return new DescriptionParseResult(DescriptionParseResult.Outcome.NOT_DESCRIPTION, Optional.empty(), List.of());
      }
      SourceLine at = f.at != null ? f.at : run.current;
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, f.getMessage())
          : Issue.error(file, 0, f.getMessage());
      return new DescriptionParseResult(DescriptionParseResult.Outcome.ERROR, Optional.empty(), List.of(issue));
    } catch (LayoutClock.Expired e) {
      throw e;
    } catch (RuntimeException | StackOverflowError e) {
      SourceLine at = run.current;
      String msg = "Internal error while reading the diagram";
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, msg) : Issue.error(file, 0, msg);
      return new DescriptionParseResult(DescriptionParseResult.Outcome.ERROR, Optional.empty(), List.of(issue));
    }
  }

  /** Stops the parse: an error at a line, or "this is not a description diagram". */
  private static final class Fail extends RuntimeException {
    private static final long serialVersionUID = 1L;
    final transient SourceLine at;
    final boolean foreign;

    Fail(String message, SourceLine at, boolean foreign) {
      super(message, null, false, false);
      this.at = at;
      this.foreign = foreign;
    }
  }

  private static Fail syntax() {
    return new Fail("Syntax Error?", null, false);
  }

  /** An element while it is being built. */
  private static final class EB {
    String id;
    String display;
    ElementKind kind;
    String kindWord = "";
    Shorthand shorthand = Shorthand.NONE;
    boolean business;
    final List<String> stereotypes = new ArrayList<>();
    String colour = "";
    String url = "";
    List<String> body = List.of();
    boolean bracketBody;
    String parent = "";
    boolean container;
    boolean implicit;
    /** A container written without a name; its id is generated and never belongs to an explicit alias. */
    boolean anonymous;
    SourceLine source;

    Element build() {
      return new Element(id, display, kind, kindWord, shorthand, business, stereotypes, colour, url, body, bracketBody,
          parent, container, implicit, source);
    }
  }

  /** The form of a name token. */
  private enum Form {
    QUOTED, NAME, BRACKET, PAREN, COLON
  }

  /** A name token: the text and how it was written, and the index after it. */
  private record Tok(String text, Form form, int end) {
  }

  /** An open brace: a container (by element id) or a {@code together} group. */
  private record Frame(String container, List<String> together) {
  }

  /** A link operand as parsed, before it is resolved. */
  private record Operand(String text, Form form) {
  }

  private static final class Run {
    private final List<SourceLine> lines;
    private final Map<String, String> pragmas;
    private final Limits limits;
    private int i;
    SourceLine current;

    private final Map<String, EB> elements = new LinkedHashMap<>();
    /** The elements by the last dotted segment of their id, so a suffix lookup does not scan them all (decision 1345). */
    private final Map<String, List<EB>> byLastSegment = new HashMap<>();
    /** The id of the element added last (what a bare {@code note} refers to). */
    private String lastElementId = "";
    private final List<Link> links = new ArrayList<>();
    private final List<Note> notes = new ArrayList<>();
    private final List<Directive> directives = new ArrayList<>();
    private final List<List<String>> together = new ArrayList<>();
    private final Set<String> noteAliases = new java.util.HashSet<>();
    private final Deque<Frame> frames = new ArrayDeque<>();
    /** A statement that only description diagrams have was seen. */
    private boolean evidence;
    /** An element that sequence or class diagrams also have was seen. */
    private boolean ambiguous;
    /** An ambiguous element that rules out a class diagram was seen. */
    private boolean notClasslike;
    /** A container or a bodyless {@code package} was seen (a diagram of only these is still a description). */
    private boolean containerSeen;
    /** A link was seen. */
    private boolean linkSeen;
    /** A container other than a package was seen. */
    private boolean otherContainer;
    private boolean leftToRight;
    private boolean archimate;
    /** A class-family declaration came before any description statement: the block is a class diagram. */
    private boolean classSeen;
    /** The depth of braces opened by class-family declarations. */
    private int classBody;
    private int count;

    Run(List<SourceLine> lines, Map<String, String> pragmas, Limits limits) {
      this.lines = lines == null ? List.of() : lines;
      this.pragmas = pragmas == null ? Map.of() : pragmas;
      this.limits = limits;
    }

    /** Returns the diagram, or null when the block is another kind. */
    DescriptionDiagram run() {
      while (i < lines.size()) {
        SourceLine sl = lines.get(i++);
        current = sl;
        String t = sl.text().strip();
        if (t.isEmpty()) {
          continue;
        }
        if (openQuote(t)) {
          t = joinQuoted(t);
        }
        statement(t, sl);
      }
      // packages joined by links and nothing else are a class diagram (corpus frankoemig vital-signs-demo; rectangles
      // joined so stay a description here: hl7ch ch-vacd chvacd-chips-document-relations)
      if (classSeen || !evidence && (!containerSeen || linkSeen && !otherContainer)) {
        return null;
      }
      List<Element> es = new ArrayList<>();
      boolean leaf = false;
      for (EB e : elements.values()) {
        es.add(e.build());
        leaf |= !e.container && !e.bracketBody;
      }
      return new DescriptionDiagram(es, links, notes, directives, together, leftToRight, pragmas, archimate, !leaf);
    }

    /** True for a declaration with an odd number of double quotes: the text goes on in the next lines. */
    private static boolean openQuote(String t) {
      int n = 0;
      for (int k = 0; k < t.length(); k++) {
        if (t.charAt(k) == '"') {
          n++;
        }
      }
      char c = t.charAt(0);
      String lw = t.toLowerCase(Locale.ROOT);
      if ((n & 1) == 1 && quoteInLabel(t)) {
        return false; // a link label is judged on its own line (description.md 15.4)
      }
      return (n & 1) == 1 && (Character.isLetter(c) || c == '"') && !lw.startsWith("note") && !lw.startsWith("title")
          && !lw.startsWith("legend") && !lw.startsWith("header") && !lw.startsWith("footer");
    }

    /**
     * True when the statement is a link and its first colon outside a quoted pair is followed by a double quote: the
     * quote is in the label. A declaration whose name holds colons ({@code actor :HR: as "long}) is not a link: only
     * the text before the colon, quoted pairs left out, with an arrow in it makes one (decision 1345).
     */
    private static boolean quoteInLabel(String t) {
      boolean in = false;
      StringBuilder before = new StringBuilder();
      for (int k = 0; k < t.length(); k++) {
        char c = t.charAt(k);
        if (c == '"') {
          in = !in;
        } else if (c == ':' && !in) {
          return t.indexOf('"', k) >= 0 && Regex.on(LINK_ARROW, before).find();
        } else if (!in) {
          before.append(c);
        }
      }
      return false;
    }

    /** The shapes of a link's arrow: a run of dashes, two dots or two equal signs. */
    private static final Pattern LINK_ARROW = Regex.compile("-|\\.\\.|==");

    /** A quoted name that spans lines: the line breaks become the two characters backslash and n, as the oracle shows them. */
    private String joinQuoted(String first) {
      StringBuilder b = new StringBuilder(first);
      int save = i;
      while (i < lines.size()) {
        SourceLine l = lines.get(i++);
        b.append("\\n").append(l.text().strip());
        if (l.text().indexOf('"') >= 0) {
          return b.toString();
        }
      }
      i = save; // never closed: leave the line alone
      return first;
    }

    private void count() {
      if (frames.size() > limits.maxNestingDepth()) {
        throw new Fail("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", current, false);
      }
      if (++count > limits.maxElements()) {
        throw new Fail("The diagram has more than " + limits.maxElements() + " elements", current, false);
      }
    }

    private Fail foreign() {
      return new Fail("", null, true);
    }

    // ------------------------------------------------------------------------------------------------ dispatch

    private void statement(String t, SourceLine sl) {
      if (classBody > 0) {
        // the members of a class declared before any description statement: not ours
        if (t.equals("}")) {
          classBody--;
        } else if (t.endsWith("{")) {
          classBody++;
        }
        return;
      }
      if (t.equals("}")) {
        frames.poll(); // a closing brace with nothing open is ignored
        return;
      }
      if (t.startsWith("(") && !t.startsWith("()") && parenClose(t, 0) < 0) {
        // an unclosed use-case form can start no statement of any family: an error here, before a family is decided
        throw new Fail("Syntax Error?", sl, false);
      }
      String lw = t.toLowerCase(Locale.ROOT);
      Matcher wm = Regex.on(WORD, lw);
      String word = wm.find() ? wm.group(1) : "";
      if (Regex.matches(lw, "^allow_?mixing$")) {
        throw foreign(); // the oracle draws mixed diagrams with the class engine (spec 12.1)
      }
      if (directive(t, lw, word, sl)) {
        return;
      }
      if (Regex.matches(lw, "^together\\s*\\{$")) {
        count();
        frames.push(new Frame(null, new ArrayList<>()));
        return;
      }
      if (classSeen) {
        classDiagramStatement(t, lw, sl);
        return;
      }
      if (tryLink(t, sl)) {
        return;
      }
      if (tryKeywordDeclaration(t, lw, sl)) {
        return;
      }
      if (tryShorthandDeclaration(t, sl)) {
        return;
      }
      if (tryBareElement(t, sl)) {
        return;
      }
      unknown(t, lw, word);
    }

    private void unknown(String t, String lw, String word) {
      String bare = word.endsWith(":") ? word.substring(0, word.length() - 1) : word;
      boolean classWord = CLASS_WORDS.contains(bare) || bare.equals("interface");
      if (evidence || notClasslike && classWord) {
        throw syntax();
      }
      if (classWord) {
        // a class diagram unless a description statement follows (then it is the oracle's mixing error)
        classSeen = true;
        if (t.endsWith("{")) {
          classBody = 1;
        }
        return;
      }
      throw foreign();
    }

    /** After a class declaration: a description keyword is the oracle's "Use 'allowmixing'" error; the rest is class. */
    private void classDiagramStatement(String t, String lw, SourceLine sl) {
      try {
        if (!tryKeywordDeclaration(t, lw, sl)) {
          String bare = Regex.on(WORD, lw).find() ? Regex.split(lw, "\\s+")[0] : "";
          if (CLASS_WORDS.contains(bare) && t.endsWith("{")) {
            classBody = 1;
          }
          return;
        }
      } catch (Fail f) {
        if (f.foreign) {
          throw f;
        }
        return;
      }
      if (evidence) {
        throw new Fail("Add 'allowmixing' before combining classes with other UML elements", sl, false);
      }
    }

    // ------------------------------------------------------------------------------------------------ directives

    private boolean directive(String t, String lw, String word, SourceLine sl) {
      String bare = word;
      int colon = bare.indexOf(':');
      if (colon > 0) {
        bare = bare.substring(0, colon);
      }
      switch (bare) {
        case "title", "header", "footer", "caption" -> {
          String after = t.substring(bare.length());
          if (after.startsWith(":")) {
            directives.add(new Directive(bare, List.of(bare + " " + after.substring(1).strip()), sl));
            return true;
          }
          if (!after.isEmpty() && !Character.isWhitespace(after.charAt(0))) {
            return false;
          }
          if (after.strip().isEmpty()) {
            block(bare, t, sl, "^end\\s*" + bare + "$");
          } else {
            directives.add(new Directive(bare, List.of(t), sl));
          }
          return true;
        }
        case "left", "right", "center" -> {
          Matcher m = Regex.on(Regex.compile("^(left|right|center)\\s+(header|footer)\\b.*$"), lw);
          if (m.matches()) {
            directives.add(new Directive(m.group(2), List.of(t), sl));
            return true;
          }
          if (Regex.matches(lw, "^left\\s+to\\s+right\\s+direction$")) {
            leftToRight = true;
            return true;
          }
          return false;
        }
        case "top" -> {
          if (Regex.matches(lw, "^top\\s+to\\s+bottom\\s+direction$")) {
            leftToRight = false;
            return true;
          }
          return false;
        }
        case "legend" -> {
          if (!Regex.matches(lw, "^legend(\\s+(top|bottom))?(\\s+(left|right|center))?$")) {
            return false;
          }
          block("legend", t, sl, "^end\\s*legend$");
          return true;
        }
        case "skinparam" -> {
          if (lw.length() > 9 && !Character.isWhitespace(lw.charAt(9))) {
            return false;
          }
          if (SkinparamReader.isNameOnly(t)) {
            throw new Fail("Syntax Error?", sl, false);
          }
          if (t.endsWith("{")) {
            block("skinparam", t, sl, "^}$");
          } else {
            directives.add(new Directive("skinparam", List.of(t), sl));
          }
          return true;
        }
        case "<style>" -> {
          block("style", t, sl, "^</style>$");
          return true;
        }
        case "sprite" -> {
          checkSprite(t, sl);
          if (t.endsWith("{")) {
            block("sprite", t, sl, "^}$");
          } else if (lw.contains("<svg") && !lw.contains("</svg>")) {
            block("sprite", t, sl, ".*</svg>.*");
          } else {
            directives.add(new Directive("sprite", List.of(t), sl));
          }
          return true;
        }
        case "!theme" -> {
          directives.add(new Directive("theme", List.of(t), sl));
          return true;
        }
        case "hide", "show", "remove" -> {
          if (lw.length() == bare.length()) {
            throw syntax();
          }
          directives.add(new Directive(bare, List.of(t), sl));
          return true;
        }
        case "url" -> {
          if (Regex.matches(lw, "^url\\s+(of|for)\\s+\\S+\\s+(is\\s+)?\\[\\[.*\\]\\]\\s*$")) {
            directives.add(new Directive("url", List.of(t), sl));
            return true;
          }
          return false;
        }
        case "scale", "mainframe", "skin" -> {
          if (bare.equals("scale")) {
            if (org.hl7.fhir.uml.model.CommonCommandParser.isScaleLink(t)) {
              return false;
            }
            String problem = org.hl7.fhir.uml.model.CommonCommandParser.scaleProblem(t);
            if (problem != null) {
              throw new Fail(problem, sl, false);
            }
          }
          directives.add(new Directive(bare, List.of(t), sl));
          return true;
        }
        case "note", "hnote", "rnote", "floating" -> {
          return note(t, sl);
        }
        default -> {
          return false;
        }
      }
    }

    /**
     * A bitmap sprite on one line must be readable (spec section 11: {@code Cannot read: [8x4/16z] ...}). The
     * uncompressed form carries its rows on the following lines, so data after the size is an error; the compressed
     * form is checked by decoding it as base64 and inflating it, which is an unverified heuristic (decision 0800).
     */
    private void checkSprite(String t, SourceLine sl) {
      Matcher m = Regex.on(Regex.compile("^sprite\\s+\\S+\\s+(\\[\\d+x\\d+/\\w+?(z?)\\])\\s*(\\S.*)$", Pattern.CASE_INSENSITIVE), t);
      if (!m.matches() || m.group(3).equals("{")) {
        return;
      }
      boolean ok = false;
      if (!m.group(2).isEmpty()) {
        try {
          byte[] raw = java.util.Base64.getDecoder().decode(m.group(3).strip());
          java.util.zip.Inflater inf = new java.util.zip.Inflater();
          try {
            inf.setInput(raw);
            byte[] out = new byte[1024];
            inf.inflate(out);
            ok = inf.getTotalIn() > 0;
          } finally {
            inf.end();
          }
        } catch (IllegalArgumentException | java.util.zip.DataFormatException e) {
          ok = false;
        }
      }
      if (!ok) {
        throw new Fail("Invalid bitmap sprite data: " + m.group(1) + " " + m.group(3), sl, false);
      }
    }

    /** Reads lines up to the one that matches {@code endRegex} and keeps them all as one directive. */
    private void block(String keyword, String first, SourceLine sl, String endRegex) {
      Pattern end = Regex.compile(endRegex, Pattern.CASE_INSENSITIVE);
      List<String> out = new ArrayList<>();
      out.add(first);
      if (!endRegex.startsWith("^") && Regex.on(end, first).matches()) {
        directives.add(new Directive(keyword, out, sl));
        return;
      }
      while (i < lines.size()) {
        SourceLine l = lines.get(i++);
        current = l;
        out.add(l.text());
        if (Regex.on(end, l.text().strip()).matches()) {
          directives.add(new Directive(keyword, out, sl));
          return;
        }
      }
      throw new Fail("Syntax Error?", sl, false);
    }

    // ------------------------------------------------------------------------------------------------ names

    private String currentContainer() {
      for (Frame f : frames) {
        if (f.container() != null) {
          return f.container();
        }
      }
      return "";
    }

    private static String prefix(String parent) {
      return parent.isEmpty() ? "" : parent + ".";
    }

    private void putElement(EB e) {
      EB prev = elements.put(e.id, e);
      lastElementId = e.id;
      List<EB> same = byLastSegment.computeIfAbsent(lastSegment(e.id), k -> new ArrayList<>(1));
      if (prev != null) {
        same.remove(prev);
      }
      same.add(e);
    }

    private static String lastSegment(String id) {
      return id.substring(id.lastIndexOf('.') + 1);
    }

    /** The elements that share the last segment of {@code name}; the caller checks the full {@code "." + name} suffix. */
    private List<EB> sameLastSegment(String name) {
      List<EB> cand = byLastSegment.get(lastSegment(name));
      return cand == null ? List.of() : cand;
    }

    /** Finds the element a reference names, or null. */
    private EB find(String name) {
      String g = currentContainer();
      while (true) {
        EB e = elements.get(prefix(g) + name);
        if (e != null) {
          return e;
        }
        if (g.isEmpty()) {
          break;
        }
        EB p = elements.get(g);
        g = p == null ? "" : p.parent;
      }
      EB found = null;
      String suffix = "." + name;
      for (EB c : sameLastSegment(name)) {
        if (c.id.endsWith(suffix)) {
          if (found != null) {
            return null; // not unique
          }
          found = c;
        }
      }
      return found;
    }

    /** A token at {@code p}: quoted text, a name, or one of the {@code [x]}, {@code (x)}, {@code :x:} forms. */
    private static Tok token(String t, int p) {
      if (p >= t.length()) {
        return null;
      }
      char c = t.charAt(p);
      if (c == '"') {
        int q = t.indexOf('"', p + 1);
        return q < 0 ? null : new Tok(t.substring(p + 1, q), Form.QUOTED, q + 1);
      }
      if (c == '[' && !t.startsWith("[[", p)) {
        int q = t.indexOf(']', p + 1);
        return q <= p + 1 ? null : new Tok(t.substring(p + 1, q), Form.BRACKET, q + 1);
      }
      if (c == '(' && !t.startsWith("()", p)) {
        int q = parenClose(t, p);
        return q <= p + 1 ? null : new Tok(t.substring(p + 1, q), Form.PAREN, q + 1);
      }
      if (c == ':') {
        int q = t.indexOf(':', p + 1);
        return q <= p + 1 ? null : new Tok(t.substring(p + 1, q), Form.COLON, q + 1);
      }
      Matcher m = Regex.on(NAME_AT, t);
      m.region(p, t.length());
      return m.lookingAt() ? new Tok(m.group(), Form.NAME, m.end()) : null;
    }

    /** The index of the {@code )} that closes the {@code (} at {@code p}, counting nested pairs (decision 1332); -1 if none. */
    private static int parenClose(String t, int p) {
      int depth = 0;
      for (int k = p; k < t.length(); k++) {
        char c = t.charAt(k);
        if (c == '(') {
          depth++;
        } else if (c == ')' && --depth == 0) {
          return k;
        }
      }
      return -1;
    }

    private static int skipBlank(String t, int p) {
      while (p < t.length() && Character.isWhitespace(t.charAt(p))) {
        p++;
      }
      return p;
    }

    // ------------------------------------------------------------------------------------------------ links

    private record ParsedLink(Operand left, Operand right, Arrows.Scan arrow, String fromLabel, String toLabel,
        String label) {
    }

    private boolean tryLink(String t, SourceLine sl) {
      Tok first = token(t, 0);
      if (first == null) {
        return false;
      }
      int p = skipBlank(t, first.end());
      String fromLabel = "";
      if (p < t.length() && t.charAt(p) == '"') {
        int q = t.indexOf('"', p + 1);
        if (q > 0) {
          fromLabel = t.substring(p + 1, q);
          p = skipBlank(t, q + 1);
        }
      }
      if (p >= t.length()) {
        return false;
      }
      Optional<Arrows.Scan> arrow = Arrows.scan(t, p);
      if (arrow.isEmpty()) {
        return false;
      }
      Arrows.Scan a = arrow.get();
      p = skipBlank(t, a.end());
      String toLabel = "";
      Tok second = token(t, p);
      if (second == null) {
        return false;
      }
      if (second.form() == Form.QUOTED) {
        int after = skipBlank(t, second.end());
        if (after < t.length() && t.charAt(after) != ':') {
          Tok next = token(t, after);
          if (next != null) {
            toLabel = second.text();
            second = next;
          }
        }
      }
      p = skipBlank(t, second.end());
      String label = "";
      String colourSpec = "";
      if (p < t.length() && t.charAt(p) == '#') {
        int q = p;
        while (q < t.length() && !Character.isWhitespace(t.charAt(q))) {
          q++;
        }
        colourSpec = t.substring(p + 1, q);
        p = skipBlank(t, q);
      }
      if (p < t.length()) {
        if (t.charAt(p) != ':') {
          return false;
        }
        label = t.substring(p + 1).strip();
      }
      if (a.error() != null) {
        throw new Fail(a.error().startsWith("No such") ? a.error() : "Syntax Error?", sl, false);
      }
      if (!colourSpec.isEmpty()) {
        a = withColour(a, colourSpec);
      }
      ParsedLink pl = new ParsedLink(new Operand(first.text(), first.form()), new Operand(second.text(), second.form()),
          a, fromLabel, toLabel, label);
      addLink(pl, sl);
      return true;
    }

    /** A colour after the right operand ({@code A --> B #red}, {@code #line.dashed;line:blue}) joins the arrow style. */
    private static Arrows.Scan withColour(Arrows.Scan a, String spec) {
      String colour = a.style().colour();
      boolean dashed = a.style().dashed();
      boolean dotted = a.style().dotted();
      boolean bold = a.style().bold();
      for (String part : Regex.split(spec, ";")) {
        String lp = part.toLowerCase(Locale.ROOT);
        if (lp.equals("line.dashed")) {
          dashed = true;
        } else if (lp.equals("line.dotted")) {
          dotted = true;
        } else if (lp.equals("line.bold")) {
          bold = true;
        } else {
          String v = lp.startsWith("line:") ? part.substring(5) : part;
          if (Color.parse(v).isEmpty()) {
            throw new Fail("No such color", null, false);
          }
          colour = "#" + v;
        }
      }
      LinkStyle s = new LinkStyle(colour, dashed, dotted, bold, a.style().thickness());
      return new Arrows.Scan(a.end(), a.leftEnd(), a.rightEnd(), a.dotted(), a.length(), a.direction(), a.hidden(),
          a.norank(), s, a.error());
    }

    /** {@code [*]}, {@code [H]}, {@code (*)}: state and legacy activity markers, not elements. */
    private static boolean stateMarker(Form f, String text) {
      return (f == Form.BRACKET || f == Form.PAREN) && (text.startsWith("*") || text.equals("H") || text.equals("H*"));
    }

    private String resolveOperand(Operand o, SourceLine sl) {
      if (stateMarker(o.form(), o.text())) {
        throw foreign();
      }
      if (noteAliases.contains(o.text())) {
        return o.text();
      }
      EB e = find(o.text());
      if (e != null) {
        if (o.form() != Form.NAME && o.form() != Form.QUOTED) {
          evidence = true;
        }
        return e.id;
      }
      ElementKind kind;
      Shorthand sh = Shorthand.NONE;
      switch (o.form()) {
        case BRACKET -> {
          kind = ElementKind.COMPONENT;
          sh = Shorthand.BRACKET;
          evidence = true;
        }
        case PAREN -> {
          kind = ElementKind.USECASE;
          sh = Shorthand.PAREN;
          evidence = true;
        }
        case COLON -> {
          kind = ElementKind.ACTOR;
          sh = Shorthand.COLON;
          evidence = true;
        }
        default -> {
          if (elements.isEmpty()) {
            throw foreign(); // bare names in a link with nothing declared: a sequence diagram
          }
          kind = ElementKind.CIRCLE;
        }
      }
      count();
      EB n = new EB();
      n.parent = currentContainer();
      n.id = prefix(n.parent) + o.text();
      n.display = o.text();
      n.kind = kind;
      n.shorthand = sh;
      n.implicit = true;
      n.source = sl;
      putElement(n);
      addToTogether(n.id);
      return n.id;
    }

    private void addLink(ParsedLink pl, SourceLine sl) {
      count();
      String from = resolveOperand(pl.left(), sl);
      String to = resolveOperand(pl.right(), sl);
      Arrows.Scan a = pl.arrow();
      linkSeen = true;
      links.add(new Link(from, to, a.leftEnd(), a.rightEnd(), a.dotted(), a.length(), a.direction(), a.hidden(),
          a.norank(), a.style(), pl.label(), pl.fromLabel(), pl.toLabel(), sl));
    }

    // ------------------------------------------------------------------------------------------------ declarations

    private boolean tryKeywordDeclaration(String t, String lw, SourceLine sl) {
      Matcher wm = Regex.on(Regex.compile("^([a-z]+)(/)?(?=\\s|$)"), lw);
      if (!wm.find()) {
        return false;
      }
      ElementKind kind = KEYWORDS.get(wm.group(1));
      if (kind == null) {
        return false;
      }
      declare(kind, wm.group(1), wm.group(2) != null, t.substring(wm.end()).strip(), sl);
      return true;
    }

    private boolean tryShorthandDeclaration(String t, SourceLine sl) {
      char c = t.charAt(0);
      if (c == '(' && t.startsWith("()")) {
        String rest = t.substring(2).strip();
        if (rest.isEmpty()) {
          return false;
        }
        Tok first = token(rest, 0);
        if (first == null) {
          throw syntax();
        }
        NameAlias na = nameAndAlias(first, rest.substring(first.end()));
        EB e = build(ElementKind.INTERFACE, "", false, na.display(), na.alias(), na.after(), sl);
        e.shorthand = Shorthand.LOLLIPOP;
        ambiguous = true;
        register(e, sl, false);
        return true;
      }
      if (c != '[' && c != '(' && c != ':' && c != '"') {
        return false;
      }
      Tok first = token(t, 0);
      if (first == null) {
        return false;
      }
      if (stateMarker(first.form(), first.text())) {
        throw foreign();
      }
      if (first.form() == Form.QUOTED) {
        // "Label" as (alias)
        Matcher am = Regex.on(Regex.compile("^\\s+as\\s+", Pattern.CASE_INSENSITIVE), t.substring(first.end()));
        if (!am.find()) {
          return false;
        }
        Tok alias = token(t, first.end() + am.end());
        if (alias != null && alias.form() == Form.NAME) {
          // "Long name" as id: a plain 16 x 16 circle element, like a name only used in a link
          if (first.text().isEmpty()) {
            throw syntax();
          }
          EB e = build(ElementKind.CIRCLE, "", false, first.text(), alias.text(), t.substring(alias.end()).strip(), sl);
          ambiguous = true;
          register(e, sl, false);
          return true;
        }
        if (alias == null || alias.form() == Form.QUOTED) {
          return false;
        }
        EB e = build(kindOf(alias.form()), "", false, first.text(), alias.text(), t.substring(alias.end()).strip(), sl);
        e.shorthand = shorthand(alias.form());
        evidence = true;
        register(e, sl, false);
        return true;
      }
      int p = first.end();
      boolean business = false;
      if (p < t.length() && t.charAt(p) == '/') {
        business = true;
        p++;
      }
      NameAlias na = nameAndAlias(first, t.substring(p));
      EB e = build(kindOf(first.form()), "", business, na.display(), na.alias(), na.after(), sl);
      e.shorthand = shorthand(first.form());
      evidence = true;
      register(e, sl, false);
      return true;
    }

    /**
     * A name with decorations and no keyword is an actor (spec description.md 16.1): {@code Foo #fff},
     * {@code Foo $tag #fff}, {@code Foo <<s>>}. The order is stereotype, tags, colour; a bare name alone is no element.
     */
    private boolean tryBareElement(String t, SourceLine sl) {
      Matcher m = Regex.on(BARE_ELEMENT, t);
      if (!m.matches() || m.group(2).isEmpty()) {
        return false;
      }
      declare(ElementKind.ACTOR, "actor", false, t, sl);
      evidence = true;
      return true;
    }

    private static ElementKind kindOf(Form f) {
      return f == Form.PAREN ? ElementKind.USECASE : f == Form.BRACKET ? ElementKind.COMPONENT : ElementKind.ACTOR;
    }

    private static Shorthand shorthand(Form f) {
      return switch (f) {
        case PAREN -> Shorthand.PAREN;
        case BRACKET -> Shorthand.BRACKET;
        case COLON -> Shorthand.COLON;
        default -> Shorthand.NONE;
      };
    }

    /** The name part of a declaration: display text, alias (or null) and what follows. */
    private record NameAlias(String display, String alias, String after) {
    }

    private static NameAlias nameAndAlias(Tok first, String tail) {
      if (first.form() == Form.QUOTED && first.text().isEmpty()) {
        throw syntax();
      }
      Matcher am = Regex.on(Regex.compile("^\\s+as\\s+", Pattern.CASE_INSENSITIVE), tail);
      if (!am.find()) {
        return new NameAlias(first.text(), null, tail.strip());
      }
      Tok a = token(tail, am.end());
      if (a == null) {
        throw syntax();
      }
      String after = tail.substring(a.end()).strip();
      if (first.form() == Form.QUOTED || a.form() != Form.QUOTED) {
        return new NameAlias(first.text(), a.text(), after);
      }
      return new NameAlias(a.text(), first.text(), after);
    }

    /** {@code keyword rest}: name, alias, stereotypes, colour, url, body. */
    private void declare(ElementKind kind, String word, boolean business, String rest, SourceLine sl) {
      if (kind == ElementKind.PORT && currentContainer().isEmpty()) {
        throw new Fail("Declare the port within an element body", sl, false);
      }
      if (rest.isEmpty()) {
        throw syntax();
      }
      String archColour = "";
      if (kind == ElementKind.ARCHIMATE) {
        archimate = true;
      }
      if (rest.startsWith("#")) {
        // a colour before the name: agent #pink "Name" as n
        int q = 0;
        while (q < rest.length() && !Character.isWhitespace(rest.charAt(q)) && rest.charAt(q) != '"'
            && rest.charAt(q) != '{') {
          q++;
        }
        archColour = rest.substring(1, q);
        rest = rest.substring(q).strip();
        checkColour(archColour);
        if (rest.isEmpty()) {
          throw syntax();
        }
      }
      if (rest.equals("{") && kind.canContain() && !kindIsClassLike(kind)) {
        // a container without a name (cloud { ... }): it takes the name ..N, N counting the elements made so far
        String parentPrefix = prefix(currentContainer());
        int n = elements.size() + 1;
        while (elements.containsKey(parentPrefix + ".." + n)) {
          n++; // an alias written as ..N is not the anonymous container
        }
        EB e = build(kind, word, business, "", "..".concat(Integer.toString(n)), "{", sl);
        e.anonymous = true;
        if (!archColour.isEmpty()) {
          e.colour = archColour;
        }
        containerSeen = true;
        otherContainer = true;
        register(e, sl, true);
        return;
      }
      Tok first = token(rest, 0);
      if (first == null) {
        throw syntax();
      }
      String tail = rest.substring(first.end());
      String pre = "";
      // stereotypes may come before the alias: "Name" <<s>> as id (for archimate they must)
      Matcher sm = Regex.on(Regex.compile("^(?:\\s*+<<[^>]*+>>)++(?=\\s+as\\s)", Pattern.CASE_INSENSITIVE), tail);
      if (sm.find()) {
        pre = sm.group();
        tail = tail.substring(sm.end());
      }
      NameAlias na = nameAndAlias(first, tail);
      if (kind == ElementKind.ARCHIMATE && !na.after().isEmpty()) {
        throw syntax();
      }
      EB e = build(kind, word, business, na.display(), na.alias(), pre + " " + na.after(), sl);
      if (!archColour.isEmpty()) {
        e.colour = archColour;
      }
      boolean opensBody = e.container;
      if (opensBody && (!kind.canContain() || kindIsClassLike(kind))) {
        if (kindIsClassLike(kind) && !evidence) {
          throw foreign();
        }
        throw syntax();
      }
      if (!opensBody) {
        noteKind(kind);
      }
      if (kind == ElementKind.PACKAGE || opensBody) {
        containerSeen = true;
        otherContainer |= kind != ElementKind.PACKAGE;
      }
      register(e, sl, opensBody);
    }

    private static boolean kindIsClassLike(ElementKind k) {
      return k == ElementKind.INTERFACE || k == ElementKind.ENTITY || k == ElementKind.CIRCLE;
    }

    private void noteKind(ElementKind kind) {
      if (AMBIGUOUS.contains(kind)) {
        ambiguous = true;
        if (NOT_CLASSLIKE.contains(kind)) {
          notClasslike = true;
        }
      } else if (kind != ElementKind.PACKAGE) {
        evidence = true;
      }
    }

    /** Reads the part after the name: stereotypes, colour, url, an opening brace or a bracket body. */
    private EB build(ElementKind kind, String word, boolean business, String display, String alias, String tail,
        SourceLine sl) {
      EB e = new EB();
      e.kind = kind;
      e.kindWord = word;
      e.business = business;
      e.display = display;
      e.source = sl;
      e.parent = currentContainer();
      String id = alias != null ? alias : display;
      e.id = prefix(e.parent) + id;
      int p = 0;
      String s = tail;
      while (true) {
        p = skipBlank(s, p);
        if (p >= s.length()) {
          break;
        }
        char c = s.charAt(p);
        if (s.startsWith("<<", p)) {
          int q = OpenIconic.indexOfClose(s, p + 2);
          if (q < 0) {
            throw syntax();
          }
          e.stereotypes.add(s.substring(p + 2, q).strip());
          p = q + 2;
        } else if (c == '$' && p + 1 < s.length() && Regex.on(NAME_CHAR_RE, s.substring(p + 1, p + 2)).matches()) {
          // a tag ($name): it adds nothing visible
          int q = p + 1;
          while (q < s.length() && !Character.isWhitespace(s.charAt(q))) {
            q++;
          }
          p = q;
        } else if (c == '#') {
          int q = p;
          while (q < s.length() && !Character.isWhitespace(s.charAt(q)) && s.charAt(q) != '{') {
            q++;
          }
          String col = s.substring(p + 1, q);
          checkColour(col);
          e.colour = col;
          p = q;
        } else if (s.startsWith("[[", p)) {
          int q = s.indexOf("]]", p + 2);
          if (q < 0) {
            throw syntax();
          }
          e.url = s.substring(p + 2, q);
          p = q + 2;
        } else if (c == '{') {
          if (!s.substring(p + 1).isBlank()) {
            throw syntax();
          }
          e.container = true;
          p = s.length();
        } else if (c == '[' && s.substring(p + 1).isBlank()) {
          e.body = readBody();
          e.bracketBody = true;
          p = s.length();
        } else {
          throw syntax();
        }
      }
      return e;
    }

    private List<String> readBody() {
      List<String> out = new ArrayList<>();
      while (i < lines.size()) {
        SourceLine l = lines.get(i++);
        current = l;
        if (l.text().strip().equals("]")) {
          return out;
        }
        out.add(l.text());
      }
      throw new Fail("Syntax Error?", current, false);
    }

    /** Validates a colour spec ({@code pink}, {@code a/b}, {@code line:red;back:blue}, {@code line.dashed}). */
    private static void checkColour(String spec) {
      if (spec.isEmpty()) {
        throw syntax();
      }
      for (String part : Regex.split(spec, ";")) {
        String v = part;
        String lp = part.toLowerCase(Locale.ROOT);
        if (lp.startsWith("line.") || lp.equals("line")) {
          continue;
        }
        int colon = part.indexOf(':');
        if (colon > 0) {
          v = part.substring(colon + 1);
        }
        for (String c : Regex.split(v, "/")) {
          if (c.isEmpty() || Color.parse(c).isEmpty() && !HIDDEN_ARCHIMATE.contains(c.toLowerCase(Locale.ROOT))) {
            throw new Fail("No such color", null, false);
          }
        }
      }
    }

    /** Adds a built element, or merges it with the one of the same identity. */
    private void register(EB e, SourceLine sl, boolean opensBody) {
      EB old = elements.get(e.id);
      boolean elsewhere = false;
      if (old == null && opensBody && e.container && !e.anonymous) {
        // a link named it first inside another container: the container takes that element over, keeping its title
        // (corpus fhir-saner ActorsAndTransactions: Actors.MeasureComputer)
        String local = e.id.substring(prefix(currentContainer()).length());
        EB found = null;
        String suffix = "." + local;
        for (EB c : sameLastSegment(local)) {
          if (c.id.endsWith(suffix) && c.implicit && !c.container) {
            if (found != null) {
              found = null;
              break;
            }
            found = c;
          }
        }
        if (found != null) {
          old = found;
          elsewhere = true;
        }
      }
      if (old != null) {
        if (old.anonymous != e.anonymous) {
          throw new Fail("Duplicate element declaration for '" + e.display + "'", sl, false);
        }
        if (!old.implicit && old.kind != e.kind) {
          throw new Fail("Duplicate element declaration for '" + e.display + "'", sl, false);
        }
        if (old.implicit) {
          // a link named it first; the declaration replaces it in place
          if (!elsewhere) {
            old.display = e.display;
          }
          old.kind = e.kind;
          old.kindWord = e.kindWord;
          old.shorthand = e.shorthand;
          old.business = e.business;
          old.stereotypes.clear();
          old.stereotypes.addAll(e.stereotypes);
          old.colour = e.colour;
          old.url = e.url;
          old.body = e.body;
          old.bracketBody = e.bracketBody;
          old.implicit = false;
          old.source = sl;
        }
        old.container |= e.container;
        e = old;
      } else {
        count();
        putElement(e);
        addToTogether(e.id);
      }
      if (opensBody) {
        frames.push(new Frame(e.id, null));
      }
    }

    private void addToTogether(String id) {
      Frame top = frames.peek();
      if (top != null && top.together() != null) {
        top.together().add(id);
      }
    }

    // ------------------------------------------------------------------------------------------------ notes

    private boolean note(String t, SourceLine sl) {
      Matcher m = Regex.on(NOTE_OF, t);
      NoteHeader.Target note = m.lookingAt() ? NoteHeader.target(t, m.end(), true) : null;
      if (note != null) {
        addNote(m.group(1).toLowerCase(Locale.ROOT), target(note.name()), false, "", note.tail().extras(),
            note.tail().text(), sl, -1);
        return true;
      }
      m = Regex.on(NOTE_ON_LINK, t);
      NoteHeader.Tail tail = m.lookingAt() ? NoteHeader.singleColour(t, m.end()) : null;
      if (tail != null) {
        addNote(m.group(1) == null ? "" : m.group(1).toLowerCase(Locale.ROOT), "", true, "", tail.extras(), tail.text(),
            sl, links.size() - 1);
        return true;
      }
      m = Regex.on(NOTE_FLOAT_TEXT, t);
      if (m.matches()) {
        noteAliases.add(m.group(2));
        addNote("", "", false, m.group(2), m.group(3), m.group(1), sl, -1);
        return true;
      }
      m = Regex.on(NOTE_FLOAT_BLOCK, t);
      if (m.matches()) {
        noteAliases.add(m.group(1));
        addNote("", "", false, m.group(1), m.group(2), null, sl, -1);
        return true;
      }
      m = Regex.on(NOTE_LAST, t);
      tail = m.lookingAt() ? NoteHeader.singleColour(t, m.end()) : null;
      if (tail != null) {
        String last = lastElementId;
        addNote(m.group(1).toLowerCase(Locale.ROOT), last, false, "", tail.extras(), tail.text(), sl, -1);
        return true;
      }
      return false;
    }

    private String target(String ref) {
      boolean wrapped = ref.length() >= 2 && (ref.startsWith("\"") && ref.endsWith("\"")
          || ref.startsWith("(") && ref.endsWith(")") || ref.startsWith("[") && ref.endsWith("]"));
      String name = wrapped ? ref.substring(1, ref.length() - 1) : ref;
      EB e = find(name);
      if (e == null) {
        int dc = name.indexOf("::");
        if (dc > 0) {
          e = find(name.substring(0, dc));
        }
      }
      return e != null ? e.id : name;
    }

    private void addNote(String side, String target, boolean onLink, String alias, String colour, String text,
        SourceLine sl, int linkIndex) {
      count();
      evidence |= false;
      List<String> body = new ArrayList<>();
      if (text != null) {
        body.add(text.strip());
      } else {
        boolean closed = false;
        while (i < lines.size()) {
          SourceLine l = lines.get(i++);
          current = l;
          if (Regex.on(END_NOTE, l.text().strip()).matches()) {
            closed = true;
            break;
          }
          body.add(l.text());
        }
        if (!closed) {
          throw new Fail("Syntax Error?", sl, false);
        }
      }
      notes.add(new Note(side, target, onLink, alias, body, colour == null ? "" : colour.strip(), linkIndex, sl,
          currentContainer()));
    }
  }
}
