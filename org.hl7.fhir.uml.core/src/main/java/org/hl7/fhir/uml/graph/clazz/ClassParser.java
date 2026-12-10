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
package org.hl7.fhir.uml.graph.clazz;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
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
import org.hl7.fhir.uml.graph.DottedTails;
import org.hl7.fhir.uml.graph.NameBudget;
import org.hl7.fhir.uml.graph.NoteHeader;
import org.hl7.fhir.uml.graph.QualifiedIds;
import org.hl7.fhir.uml.graph.clazz.Member.Visibility;
import org.hl7.fhir.uml.graph.clazz.Relation.End;
import org.hl7.fhir.uml.graph.clazz.Relation.LabelArrow;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.text.OpenIconic;

/**
 * Hand-written, line-oriented parser for class diagrams, following {@code docs/spec/class.md}. Input is untrusted:
 * nothing here throws, the first problem becomes one error {@link Issue} (decision D8) reported against the file and
 * line it is on, and no model is produced.
 *
 * <p>
 * The parser also decides whether the block is a class diagram at all: statements of another family before the first
 * class statement give {@link ClassParseResult.Outcome#NOT_CLASS}.
 */
public final class ClassParser {

  private static final String NAME = "(?:[\\p{L}\\p{M}\\p{N}_$]++|\\.(?=[\\p{L}\\p{M}\\p{N}_$])|::(?=[\\p{L}\\p{M}\\p{N}_$])"
      + "|-(?=[\\p{L}\\p{M}\\p{N}_$]))++";
  private static final Pattern GLUED_LINK = Regex.compile(
      "^([\\p{L}\\p{M}\\p{N}_]+)([-.])([\\p{L}\\p{M}\\p{N}_]+)\\s+(#\\S+)$");
  private static final Pattern NAME_AT = Regex.compile(NAME);
  private static final Pattern WORD = Regex.compile("^(\\S+)");
  private static final Pattern SEPARATOR_ROW = Regex.compile("^(?:-{2,}|\\.{2}|\\.{4,}|={2,}|_{2,})$");
  private static final Pattern SEPARATOR_TITLED = Regex.compile("^([-.=_])\\1\\s*+((?:.*?(?<!\\s))??)\\s*+\\1\\1$");
  private static final Pattern END_NOTE = Regex.compile("^end\\s*note$", Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_OF = Regex.compile(
      "^(?:floating\\s+)?(?:note|hnote|rnote)\\s+(left|right|top|bottom)\\s+of\\s+", Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_ON_LINK = Regex.compile(
      "^(?:floating\\s+)?(?:note|hnote|rnote)(?:\\s+(left|right|top|bottom))?\\s+on\\s+link", Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_LAST = Regex.compile("^(?:note|hnote|rnote)\\s+(left|right|top|bottom)",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_FLOAT_TEXT = Regex.compile("^(?:floating\\s+)?(?:note|hnote|rnote)\\s+\"([^\"]*)\"\\s+as\\s+(" + NAME
      + ")(?:\\s+(#\\S+))?$", Pattern.CASE_INSENSITIVE);
  private static final Pattern NOTE_FLOAT_BLOCK = Regex.compile("^(?:floating\\s+)?(?:note|hnote|rnote)\\s+as\\s+(" + NAME
      + ")(?:\\s+(#\\S+))?$", Pattern.CASE_INSENSITIVE);
  private static final Pattern DECL_KEYWORD = Regex.compile("^(abstract\\s+class|abstract\\s+interface|abstract|class|interface|enum|annotation|entity|exception|metaclass"
      + "|stereotype|struct|protocol|object|map|diamond|circle)(?=\\s|$)", Pattern.CASE_INSENSITIVE);
  private static final Set<String> GROUP_WORDS = Set.of("package", "namespace", "rectangle", "frame", "folder", "node",
      "cloud", "database", "together");
  private static final Set<String> FOREIGN_WORDS = Set.of("component", "usecase", "actor", "artifact", "queue",
      "boundary", "control", "agent", "card", "file", "hexagon", "label", "stack", "storage", "person", "collections",
      "action", "process", "rectangle", "frame", "folder", "node", "cloud", "database", "port", "portin", "portout");
  private static final Set<String> NEVER_CLASS_WORDS = Set.of("state", "participant", "start", "stop", "end", "repeat",
      "while", "partition", "swimlane", "fork", "split", "mindmap", "wbs", "salt", "json", "yaml", "autonumber",
      "activate", "deactivate", "box", "alt", "opt", "loop", "par", "ref", "return", "robust", "concise", "clock",
      "binary", "analog", "gantt", "project", "chen", "ditaa", "jcckit");
  /** Colour names of the archimate palette, which the oracle knows by name. */
  private static final Set<String> ARCHIMATE_COLOURS = Set.of("business", "application", "motivation", "strategy",
      "technology", "physical", "implementation");
  private static final Set<String> HIDE_FEATURES = Set.of("circle", "stereotype", "members", "fields", "methods",
      "attributes", "description", "unlinked", "footbox", "stereotypes");
  private static final Set<String> SINGLE_DIRECTIVES = Set.of("scale", "mainframe", "skin", "allowmixing",
      "allow_mixing");
  /** {@code url of X is [[...]]} (TXT-05): the target name and the link text between the brackets. */
  private static final Pattern URL_OF = Regex.compile("^url\\s+(?:of|for)\\s+(\\S+)\\s+(?:is\\s+)?\\[\\[(.*)\\]\\]\\s*$",
      Pattern.CASE_INSENSITIVE);

  private ClassParser() {
  }

  /** Parses a preprocessed block. */
  public static ClassParseResult parse(PreprocessResult pre, Limits limits) {
    return parse(pre.lines(), pre.block().file(), pre.pragmas(), limits);
  }

  /**
   * Parses a preprocessed block until {@code deadline} ({@link System#nanoTime()} scale): the parse polls it at every
   * statement and, once it has passed, ends with the error "The layout time budget was exceeded" (decision 1374 F3).
   */
  public static ClassParseResult parse(PreprocessResult pre, Limits limits, long deadline) {
    String file = pre.block().file() == null ? "" : pre.block().file();
    try {
      return parse(pre.lines(), file, pre.pragmas(), limits, deadline);
    } catch (TimedOut | LayoutClock.Expired t) {
      return new ClassParseResult(ClassParseResult.Outcome.ERROR, Optional.empty(),
          List.of(Issue.budgetExceeded(file, 0)));
    }
  }

  /**
   * Parses preprocessed lines.
   *
   * @param lines       the lines with their origins
   * @param diagramFile the file the diagram is in (issues are reported against it)
   * @param pragmas     pragmas from the preprocessor, lower-case names
   * @param limits      size limits; {@link Limits#maxElements()} bounds entities, members, relations and notes
   */
  public static ClassParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits) {
    return parse(lines, diagramFile, pragmas, limits, NO_DEADLINE);
  }

  private static final long NO_DEADLINE = Long.MIN_VALUE;

  private static ClassParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits, long deadline) {
    // every line read, in the multi-line statements too, polls the deadline (decision 1416); the statements poll it
    // as well, and the dotted-tail index every 4,096 parts (decisions 1406, 1411)
    Run run = new Run(LayoutClock.polled(lines, deadline), pragmas, limits == null ? Limits.defaults() : limits);
    run.deadline = deadline;
    String file = diagramFile == null ? "" : diagramFile;
    try {
      ClassDiagram d = run.run();
      if (d == null) {
        return new ClassParseResult(ClassParseResult.Outcome.NOT_CLASS, Optional.empty(), List.of());
      }
      return new ClassParseResult(ClassParseResult.Outcome.CLASS, Optional.of(d), List.of());
    } catch (Fail f) {
      // Preserve every size-limit error for the caller, even before a class declaration or after a link-scale command.
      if (!f.limit && run.scaleLinkFirst && run.statements > 1 && (f.foreign || !run.classEvidence)
          && run.current != null) {
        // "scale -3" first made this a class diagram (the link scale - 3): the first statement that is not class
        // syntax is the error, whatever family it belongs to (spec scale.md 11)
        String word = Regex.split(run.current.text().strip(), "\\s+")[0].toLowerCase(Locale.ROOT);
        String msg = word.equals("state") ? "Add 'allowmixing' before combining classes with other UML elements"
            : "Syntax Error?";
        return new ClassParseResult(ClassParseResult.Outcome.ERROR, Optional.empty(),
            List.of(run.current.report(Issue.Severity.ERROR, file, msg)));
      }
      if (!f.limit && (f.foreign || !run.classEvidence)) {
        return new ClassParseResult(ClassParseResult.Outcome.NOT_CLASS, Optional.empty(), List.of());
      }
      SourceLine at = f.at != null ? f.at : run.current;
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, f.getMessage())
          : Issue.error(file, 0, f.getMessage());
      return new ClassParseResult(ClassParseResult.Outcome.ERROR, Optional.empty(), List.of(issue), f.limit);
    } catch (TimedOut | LayoutClock.Expired t) {
      throw t;
    } catch (RuntimeException | StackOverflowError e) {
      SourceLine at = run.current;
      String msg = "Internal error while reading the diagram";
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, msg) : Issue.error(file, 0, msg);
      return new ClassParseResult(ClassParseResult.Outcome.ERROR, Optional.empty(), List.of(issue));
    }
  }

  /** Stops a parse whose deadline has passed. */
  private static final class TimedOut extends RuntimeException {
    private static final long serialVersionUID = 1L;

    TimedOut() {
      super("The layout time budget was exceeded", null, false, false);
    }
  }

  /** Stops the parse: an error at a line, or "this is not a class diagram". */
  private static final class Fail extends RuntimeException {
    private static final long serialVersionUID = 1L;
    final transient SourceLine at;
    final boolean foreign;
    /** One of the size limits was passed (decision 1406). */
    boolean limit;

    Fail(String message, SourceLine at, boolean foreign) {
      super(message, null, false, false);
      this.at = at;
      this.foreign = foreign;
    }

    static Fail limit(String message, SourceLine at) {
      Fail f = new Fail(message, at, false);
      f.limit = true;
      return f;
    }
  }

  private static Fail syntax() {
    return new Fail("Syntax Error?", null, false);
  }

  /** An entity while it is being built. */
  private static final class EB {
    String id;
    String display;
    EntityKind kind = EntityKind.CLASS;
    String kindWord = "class";
    String generic = "";
    final List<Stereotype> stereotypes = new ArrayList<>();
    String colour = "";
    Link link;
    final List<Member> members = new ArrayList<>();
    String group = "";
    boolean implicit = true;
    boolean hasBody;
    SourceLine source;

    Entity build() {
      return new Entity(id, display, kind, generic, stereotypes, colour, link, members, group, implicit, hasBody,
          kindWord, source);
    }
  }

  /** An open brace. */
  private static final class Frame {
    final char kind; // 'G' group, 'B' class body, 'T' together
    final String groupId;
    final EB entity;
    final List<String> together;
    final SourceLine opened;

    Frame(char kind, String groupId, EB entity, List<String> together, SourceLine opened) {
      this.kind = kind;
      this.groupId = groupId;
      this.entity = entity;
      this.together = together;
      this.opened = opened;
    }
  }

  private static final class Run {
    private final List<SourceLine> lines;
    private final Map<String, String> pragmas;
    private final Limits limits;
    private int i;
    SourceLine current;

    /**
     * Changed only through {@link #putEntity} and {@link #removeEntity}, which keep {@link #entityTails} and
     * {@link #entityIds} in step.
     */
    private final Map<String, EB> entities = new LinkedHashMap<>();
    /**
     * Each entity id under every dotted tail it has ({@code a.b.C} under {@code b.C} and {@code C}), the ids of one tail
     * in the order of {@link #entities}: the first is the first id that ends with {@code "." + tail} (decisions 1394,
     * 1400: a trie of segments, linear in the length of the ids).
     */
    private final DottedTails entityTails = DottedTails.ordered();
    /** The entity ids by group and name, so a lookup does not copy the group's id (decision 1406). */
    private final QualifiedIds entityIds = new QualifiedIds();
    /** Changed only through {@link #putGroup}, which keeps {@link #groupTails} and {@link #groupIds} in step. */
    private final Map<String, Group> groups = new LinkedHashMap<>();
    /** The group ids under each dotted tail: a tail names a group when only one id has it (decisions 1394, 1400). */
    private final DottedTails groupTails = DottedTails.firstOnly();
    /** The group ids by parent and name (decision 1406). */
    private final QualifiedIds groupIds = new QualifiedIds();
    /** The ids at either end of a relation; relations are only added (decision 1394). */
    private final Set<String> relationEnds = new HashSet<>();
    /**
     * Every name a hide/show target may use: the id and last dotted segment of each entity, the id and display of each
     * group. Only added to, so a lookup is constant time however many statements name an element (decision 1345).
     */
    private final Set<String> declaredNames = new HashSet<>();
    private final List<Relation> relations = new ArrayList<>();
    private final List<Note> notes = new ArrayList<>();
    private final List<Association> associations = new ArrayList<>();
    private final List<HideShow> visibility = new ArrayList<>();
    private final List<List<String>> together = new ArrayList<>();
    private final List<Directive> directives = new ArrayList<>();
    /** The {@code url of} lines in source order: enclosing group, target name and link text. */
    private final List<String[]> urlOf = new ArrayList<>();
    private final Set<String> noteAliases = new java.util.HashSet<>();
    private final Deque<Frame> frames = new ArrayDeque<>();
    /** Something that only a class-family diagram has was seen (it makes foreign statements errors). */
    private boolean decided;
    /** {@code allowmixing} was written: component containers and their ports are read here, not by the description parser. */
    private boolean mixing;
    /** A class-family declaration ({@code class}, {@code interface}, ...) was seen. */
    private boolean classSeen;
    /** A class declaration, a member by colon or a class-only arrow was seen. */
    boolean classEvidence;
    /** An {@code object} or {@code map} was seen. */
    private boolean objectSeen;
    /** The entity of the last declaration line without a body, which a lone {@code {} on the next line opens. */
    private EB openable;
    private boolean leftToRight;
    private String separator = ".";
    private String lastEntity = "";
    private int elements;
    /** The characters and parts of every id added (decisions 1400, 1411). */
    private final NameBudget names;
    private SourceLine newpageLine;
    private boolean hideBeforeDeclaration;
    /** The first statement was the link {@code scale - 3}; {@code statements} counts the statements read so far. */
    boolean scaleLinkFirst;
    int statements;

    /** The end of the parse ({@link System#nanoTime()} scale), or {@link #NO_DEADLINE}. */
    long deadline = NO_DEADLINE;

    Run(List<SourceLine> lines, Map<String, String> pragmas, Limits limits) {
      this.lines = lines == null ? List.of() : lines;
      this.pragmas = pragmas == null ? Map.of() : pragmas;
      this.limits = limits;
      this.names = new NameBudget(limits);
    }

    /** Ends the parse when its deadline has passed. */
    private void poll() {
      if (deadline != NO_DEADLINE && LayoutClock.passed(deadline)) {
        throw new TimedOut();
      }
    }

    /** Returns the diagram, or null when the block is another kind. */
    ClassDiagram run() {
      while (i < lines.size()) {
        poll();
        SourceLine sl = lines.get(i++);
        current = sl;
        String t = sl.text().strip();
        Frame top = frames.peek();
        if (top != null && top.kind == 'B') {
          body(top, t, sl);
          continue;
        }
        if (t.isEmpty()) {
          continue;
        }
        if (hideBeforeDeclaration) {
          classEvidence = true;
          throw new Fail("Syntax Error?", sl, false);
        }
        if (statements++ == 0 && org.hl7.fhir.uml.model.CommonCommandParser.isScaleLink(t)) {
          scaleLinkFirst = true;
        }
        statement(t, sl);
      }
      // a diagram of nothing but floating notes is a class diagram too (decision 1314)
      // (so is one of packages joined by links: corpus frankoemig vital-signs-demo)
      boolean nothing = entities.isEmpty() && notes.isEmpty() && groups.isEmpty() && relations.isEmpty()
          && associations.isEmpty();
      // a block whose statements are all configuration is an empty class diagram (errors.md 9)
      if (!nothing && (objectSeen && !classSeen || entities.isEmpty() && notes.isEmpty()
          && (groups.isEmpty() || relations.isEmpty()))) {
        return null;
      }
      if (nothing && objectSeen) {
        return null;
      }
      if (!nothing && newpageLine != null) {
        throw new Fail("Syntax Error?", newpageLine, false);
      }
      // a package or other group left open is accepted; a body left open is an error at its opening line
      for (Frame f : frames) {
        if (f.kind == 'B') {
          throw new Fail("Syntax Error?", f.opened, false);
        }
      }
      for (String[] u : urlOf) {
        // resolved from the group the line was written in, as a relation's end is
        EB target = findFrom(u[0], u[1]);
        if (target != null) {
          target.link = new Link(u[2]);
        }
      }
      List<Entity> es = new ArrayList<>();
      for (EB e : entities.values()) {
        es.add(e.build());
      }
      return new ClassDiagram(es, new ArrayList<>(groups.values()), relations, notes, associations, visibility,
          together, directives, leftToRight, separator, pragmas, classEvidence);
    }

    private void count() {
      if (frames.size() > limits.maxNestingDepth()) {
        throw Fail.limit("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", current);
      }
      if (++elements > limits.maxElements()) {
        throw Fail.limit("The diagram has more than " + limits.maxElements() + " elements", current);
      }
    }

    // ------------------------------------------------------------------------------------------------ dispatch

    private void statement(String t, SourceLine sl) {
      EB wasOpenable = openable;
      openable = null;
      if (t.equals("{") && wasOpenable != null) {
        wasOpenable.hasBody = true;
        frames.push(new Frame('B', "", wasOpenable, null, sl));
        return;
      }
      String lw = t.toLowerCase(Locale.ROOT);
      Matcher wm = Regex.on(WORD, lw);
      String word = wm.find() ? wm.group(1) : "";
      int colon = word.indexOf(':');
      String bare = colon > 0 ? word.substring(0, colon) : word;
      boolean directiveWord = switch (bare) {
        case "title", "header", "footer", "caption", "legend", "skinparam", "hide", "show", "remove", "set",
            "note", "hnote", "rnote", "floating", "scale", "mainframe", "skin" -> true;
        default -> false;
      };
      if (word.equals("autonumber")) {
        // the one configuration-looking statement the class family rejects (errors.md 9)
        classEvidence = true;
        throw new Fail("Syntax Error?", sl, false);
      }
      if (lw.equals("newpage")) {
        // accepted only in a block with nothing else in it (errors.md 9); checked at the end
        if (newpageLine == null) {
          newpageLine = sl;
        }
        return;
      }
      if (t.equals("}")) {
        close(sl);
        return;
      }
      if (!(directiveWord && !word.equals(bare)) && tryRelation(t, sl, directiveWord)) {
        return;
      }
      if (directive(t, lw, bare, sl)) {
        return;
      }
      if (tryDeclaration(t, lw, sl)) {
        return;
      }
      if (tryColonMember(t, sl)) {
        return;
      }
      if (tryAssociation(t, sl)) {
        return;
      }
      if (!decided && foreignStart(t, bare)) {
        throw new Fail("", sl, true);
      }
      throw syntax();
    }

    private boolean foreignStart(String t, String word) {
      char c = t.charAt(0);
      return FOREIGN_WORDS.contains(word) || NEVER_CLASS_WORDS.contains(word) || c == '[' || c == ':' || c == '('
          || c == '"' || c == '@' || c == '|' || c == '=' || c == '*' || c == '+' || c == '-' || c == '.';
    }

    // ------------------------------------------------------------------------------------------------ frames

    private void close(SourceLine sl) {
      frames.poll(); // a closing brace with nothing open is ignored, as by the oracle
    }

    private String currentGroup() {
      for (Frame f : frames) {
        if (f.kind == 'G') {
          return f.groupId;
        }
      }
      return "";
    }

    // ------------------------------------------------------------------------------------------------ directives

    private boolean directive(String t, String lw, String word, SourceLine sl) {
      switch (word) {
        case "title", "header", "footer", "caption" -> {
          return textDirective(t, lw, word, sl);
        }
        case "left", "right", "center" -> {
          Matcher m = Regex.on(Regex.compile("^(left|right|center)\\s+(header|footer)\\b.*$"), lw);
          if (m.matches()) {
            return textDirective(t, lw, m.group(2), sl, true);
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
          blockDirective("legend", t, sl, "^end\\s*legend$");
          return true;
        }
        case "skinparam" -> {
          if (!lw.startsWith("skinparam") || lw.length() > 9 && !Character.isWhitespace(lw.charAt(9))) {
            return false;
          }
          if (SkinparamReader.isNameOnly(t)) {
            throw new Fail("Syntax Error?", sl, false);
          }
          if (t.endsWith("{")) {
            blockDirective("skinparam", t, sl, "^}$");
          } else {
            directives.add(new Directive("skinparam", List.of(t), sl));
          }
          return true;
        }
        case "<style>" -> {
          blockDirective("style", t, sl, "^</style>$");
          return true;
        }
        case "sprite" -> {
          if (t.endsWith("{")) {
            blockDirective("sprite", t, sl, "^}$");
          } else if (lw.contains("<svg") && !lw.contains("</svg>")) {
            blockDirective("sprite", t, sl, ".*</svg>.*");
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
          return hideShow(t, word, sl);
        }
        case "url" -> {
          Matcher um = Regex.on(URL_OF, t);
          if (um.matches()) {
            directives.add(new Directive("url", List.of(t), sl));
            // the link of the whole entity, as class X [[url]] (TXT-04, TXT-05 official output); applied when the
            // block ends so the line may come before or after the declaration, from the group it is written in; a
            // name that is no entity is ignored
            urlOf.add(new String[] {currentGroup(), um.group(1), um.group(2)});
            return true;
          }
          return false;
        }
        case "set" -> {
          return setStatement(t, sl);
        }
        case "note", "hnote", "rnote", "floating" -> {
          return note(t, sl);
        }
        default -> {
          if (SINGLE_DIRECTIVES.contains(word) && (lw.length() == word.length()
              || Character.isWhitespace(lw.charAt(word.length())))) {
            if (word.equals("scale")) {
              String problem = org.hl7.fhir.uml.model.CommonCommandParser.scaleProblem(t);
              if (problem != null) {
                throw new Fail(problem, sl, false);
              }
            }
            if (word.equals("scale") || word.equals("mainframe") || word.equals("skin")) {
              directives.add(new Directive(word, List.of(t), sl));
            } else if (word.equals("allowmixing") || word.equals("allow_mixing")) {
              mixing = true;
            }
            return true;
          }
          return false;
        }
      }
    }

    private boolean textDirective(String t, String lw, String word, SourceLine sl) {
      return textDirective(t, lw, word, sl, false);
    }

    private boolean textDirective(String t, String lw, String word, SourceLine sl, boolean aligned) {
      String after;
      if (aligned) {
        after = Regex.replaceFirst(t, "(?i)^(left|right|center)\\s+(header|footer)", "");
      } else {
        after = t.substring(word.length());
        if (after.startsWith(":")) {
          after = after.substring(1);
          directives.add(new Directive(word, List.of(word + " " + after.strip()), sl));
          return true;
        }
      }
      if (!after.isEmpty() && !Character.isWhitespace(after.charAt(0))) {
        return false;
      }
      if (after.strip().startsWith(":")) {
        return false; // "Title : x" is a member of an entity called Title
      }
      if (after.strip().isEmpty()) {
        blockDirective(word, t, sl, "^end\\s*" + word + "$");
      } else {
        directives.add(new Directive(word, List.of(t), sl));
      }
      return true;
    }

    /** Reads lines up to the one that matches {@code endRegex} and keeps them all as one directive. */
    private void blockDirective(String keyword, String first, SourceLine sl, String endRegex) {
      Pattern end = Regex.compile(endRegex, Pattern.CASE_INSENSITIVE);
      List<String> out = new ArrayList<>();
      out.add(first);
      boolean sameLineEnd = !endRegex.startsWith("^") && Regex.on(end, first).matches();
      if (sameLineEnd) {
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

    /** A quoted name (kept whole, with its inner blanks) or a run of non-blank characters. */
    private static final Pattern HIDE_TOKEN = Regex.compile("\"[^\"]*\"|\\S+");

    private boolean hideShow(String t, String word, SourceLine sl) {
      String rest = t.substring(word.length()).strip();
      if (rest.isEmpty()) {
        throw syntax();
      }
      List<String> toks = new ArrayList<>();
      Matcher tm = Regex.on(HIDE_TOKEN, rest);
      while (tm.find()) {
        toks.add(tm.group());
      }
      boolean empty = false;
      for (int k = 0; k < toks.size(); k++) {
        if (toks.get(k).equalsIgnoreCase("empty")) {
          empty = true;
          toks.remove(k);
          break;
        }
      }
      String feature = "";
      if (!toks.isEmpty()) {
        String last = toks.get(toks.size() - 1).toLowerCase(Locale.ROOT);
        if (last.startsWith("@")) {
          last = last.substring(1);
        }
        if (HIDE_FEATURES.contains(last)) {
          feature = last;
          toks.remove(toks.size() - 1);
        }
      }
      String scope = String.join(" ", toks);
      HideShow.Action action = word.equals("hide") ? HideShow.Action.HIDE
          : word.equals("show") ? HideShow.Action.SHOW : HideShow.Action.REMOVE;
      scope = unquote(scope);
      checkHideTarget(scope, feature, sl);
      visibility.add(new HideShow(action, scope, feature, empty, rest, sl));
      return true;
    }

    private static final Set<String> HIDE_SCOPE_WORDS = Set.of("class", "interface", "enum", "abstract", "annotation",
        "entity", "exception", "metaclass", "stereotype", "struct", "protocol", "object", "map", "circle", "diamond",
        "abstract class", "spot", "attribute", "attributes", "field", "fields", "method", "methods", "member", "members");

    /**
     * A hide or show that names one element needs that element declared by the name it has (the alias when it has
     * one), before the statement: otherwise the oracle reports an unknown element, or, when nothing is declared yet,
     * reads the diagram as another kind (class.md 15.3).
     */
    private void checkHideTarget(String scope, String feature, SourceLine sl) {
      String low = scope.toLowerCase(Locale.ROOT);
      // only the circle form is evidenced (CLS-17-hide-show/y hides the methods of a class declared later and draws)
      if (scope.isEmpty() || scope.startsWith("<<") || HIDE_SCOPE_WORDS.contains(low) || !feature.equals("circle")) {
        return;
      }
      if (declaredNames.contains(scope)) {
        return;
      }
      if (entities.isEmpty() && groups.isEmpty()) {
        // nothing declared yet: the oracle has taken the block for a sequence diagram and fails at the next statement
        hideBeforeDeclaration = true;
        return;
      }
      classEvidence = true;
      throw new Fail("Unknown hide/show target: " + scope, sl, false);
    }

    private boolean setStatement(String t, SourceLine sl) {
      Matcher m = Regex.on(Regex.compile("^set\\s+(separator|namespaceseparator)\\s+(\\S+)\\s*$", Pattern.CASE_INSENSITIVE), t);
      if (!m.matches()) {
        return false;
      }
      String v = m.group(2);
      separator = v.equalsIgnoreCase("none") ? "" : v;
      return true;
    }

    // ------------------------------------------------------------------------------------------------ names

    private static String unquote(String s) {
      return s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"") ? s.substring(1, s.length() - 1) : s;
    }

    /** A reference token at {@code p}: quoted text or a name. Returns the end index or -1. */
    private static int refEnd(String t, int p) {
      if (p >= t.length()) {
        return -1;
      }
      if (t.charAt(p) == '"') {
        int q = t.indexOf('"', p + 1);
        return q < 0 ? -1 : q + 1;
      }
      Matcher m = Regex.on(NAME_AT, t);
      m.region(p, t.length());
      return m.lookingAt() ? m.end() : -1;
    }

    private String prefix(String group) {
      return group.isEmpty() ? "" : group + ".";
    }

    /** The entity whose id is {@code prefix(g) + name}, or null; the id is not built (decision 1406). */
    private EB entityAt(String g, String name) {
      String id = entityIds.find(g, name);
      return id == null ? null : entities.get(id);
    }

    /** The id of the group {@code prefix(g) + name}, or null; the id is not built (decision 1406). */
    private String groupAt(String g, String name) {
      return groupIds.find(g, name);
    }

    /** {@code prefix(g) + name}: the id of the group or entity that has it, so nothing is copied, else a new string. */
    private String qualified(String g, String name) {
      String id = groupIds.find(g, name);
      if (id == null) {
        id = entityIds.find(g, name);
      }
      return id != null ? id : prefix(g) + name;
    }

    /**
     * Counts a new id's characters and parts against the {@link NameBudget} before it is indexed (decisions 1400,
     * 1411): passing it is a size-limit failure at the element's line.
     */
    private void countName(String id) {
      String over = names.add(id);
      if (over != null) {
        throw Fail.limit(over, current);
      }
    }

    /** Adds or replaces an entity; a new id is indexed under its tails, a replaced one keeps its place. */
    private void putEntity(EB e) {
      if (entities.put(e.id, e) == null) {
        countName(e.id);
        entityTails.add(e.id, this::poll);
        entityIds.add(e.id, e.group);
      }
    }

    private void removeEntity(String id) {
      if (entities.remove(id) != null) {
        entityTails.remove(id);
        entityIds.remove(id);
      }
    }

    /** The first entity, in declaration order, whose id ends with {@code "." + name}, or null. */
    private EB firstEndingWith(String name) {
      String id = entityTails.first(name);
      return id == null ? null : entities.get(id);
    }

    /** Adds or replaces a group; a new id is indexed under its tails. */
    private void putGroup(Group g) {
      if (groups.put(g.id(), g) == null) {
        countName(g.id());
        groupTails.add(g.id(), this::poll);
        groupIds.add(g.id(), g.parent());
      }
    }

    /** Finds the entity a reference names, or null. */
    private EB find(String name) {
      return findFrom(currentGroup(), name);
    }

    /** Finds the entity a reference written in group {@code g} names, or null: as {@link #find}, from that group. */
    private EB findFrom(String g, String name) {
      while (true) {
        EB e = entityAt(g, name);
        if (e != null) {
          return e;
        }
        if (g.isEmpty()) {
          break;
        }
        Group gr = groups.get(g);
        g = gr == null ? "" : gr.parent();
      }
      // the first entity whose id ends with "." + name, from the index rather than a scan (decision 1394)
      return firstEndingWith(name);
    }

    /** Resolves a reference, creating an implicit class if it is new. */
    private EB entityFor(String text) {
      String name = text;
      EB e = find(name);
      if (e != null) {
        return e;
      }
      if (!separator.equals("::") && name.contains("::")) {
        // a port: A::member refers to A
        EB base = find(name.substring(0, name.indexOf("::")));
        if (base != null) {
          return base;
        }
      }
      return create(name, name, true);
    }

    /** Creates an entity under {@code local}, which may be dotted (then its containers are created too). */
    private EB create(String local, String display, boolean splitDots) {
      count();
      String g = currentGroup();
      String name = local;
      if (splitDots && !separator.isEmpty() && name.contains(separator) && !name.startsWith(separator)) {
        String[] parts = Regex.split(name, Pattern.quote(separator), -1);
        if (parts.length + frames.size() > limits.maxNestingDepth()) {
          throw Fail.limit("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", current);
        }
        boolean ok = true;
        for (String p : parts) {
          if (p.isEmpty()) {
            ok = false;
          }
        }
        if (ok) {
          for (int k = 0; k < parts.length - 1; k++) {
            g = ensureGroup(g, parts[k]);
          }
          name = parts[parts.length - 1];
        }
      }
      EB e = new EB();
      e.id = qualified(g, name);
      e.display = display.equals(local) ? name : display;
      e.group = g;
      e.source = current;
      putEntity(e);
      declaredNames.add(e.id);
      declaredNames.add(e.id.substring(e.id.lastIndexOf('.') + 1));
      for (Frame f : frames) {
        if (f.kind == 'T') {
          f.together.add(e.id);
        }
      }
      lastEntity = e.id;
      return e;
    }

    private String ensureGroup(String parent, String name) {
      String id = groupAt(parent, name);
      if (id == null) {
        id = qualified(parent, name);
        putGroup(new Group(id, name, GroupKind.PACKAGE, parent, List.of(), "", null, true, true, current));
        declaredNames.add(id);
        declaredNames.add(name);
      }
      return id;
    }

    // ------------------------------------------------------------------------------------------------ relations

    private boolean tryRelation(String t, SourceLine sl, boolean directiveWord) {
      Matcher gl = Regex.on(GLUED_LINK, t);
      if (gl.matches()) {
        // "Foo-Bar #fff" and "foo.bar #fff" are the one-dash and one-dot links, not names (spec description.md 16.1)
        t = gl.group(1) + " " + gl.group(2) + " " + gl.group(3) + " " + gl.group(4);
      }
      char c0 = t.charAt(0);
      int p = 0;
      int le = refEnd(t, p);
      if (c0 == '(' || c0 == '[' || c0 == ':' || le < 0) {
        return false;
      }
      String leftText = unquote(t.substring(0, le));
      boolean leftQuoted = t.charAt(0) == '"';
      p = skipWs(t, le);
      String leftLabel = null;
      String leftQualifier = null;
      if (p < t.length() && t.charAt(p) == '"') {
        int q = t.indexOf('"', p + 1);
        if (q < 0) {
          return false;
        }
        leftLabel = t.substring(p + 1, q);
        p = skipWs(t, q + 1);
      }
      if (p < t.length() && t.charAt(p) == '[' && !t.startsWith("[[", p)) {
        int q = t.indexOf(']', p);
        if (q < 0) {
          return false;
        }
        leftQualifier = t.substring(p + 1, q);
        p = skipWs(t, q + 1);
      }
      Optional<ArrowSyntax.Scan> so = ArrowSyntax.scan(t, p);
      if (so.isEmpty()) {
        return false;
      }
      ArrowSyntax.Scan s = so.get();
      if (directiveWord && s.length() == 1 && t.substring(0, le).equals(t.substring(0, le).toLowerCase(Locale.ROOT))
          && !org.hl7.fhir.uml.model.CommonCommandParser.isScaleLink(t)) {
        return false; // "scale 0.5", "title - x": a lower-case command word, not an entity ("scale -3" is a link)
      }
      boolean glued = s.end() < t.length() && t.charAt(s.end()) == '[';
      p = skipWs(t, s.end());
      String rightQualifier = null;
      if (p < t.length() && t.charAt(p) == '[' && !t.startsWith("[[", p)) {
        if (glued) {
          return false; // ->[label] is the legacy activity syntax, not a qualifier
        }
        int q = t.indexOf(']', p);
        if (q < 0) {
          return false;
        }
        rightQualifier = t.substring(p + 1, q);
        p = skipWs(t, q + 1);
      }
      String rightLabel = null;
      String rightText;
      int re;
      if (p < t.length() && t.charAt(p) == '"') {
        int q = t.indexOf('"', p + 1);
        if (q < 0) {
          return false;
        }
        int after = skipWs(t, q + 1);
        int r2 = after < t.length() && t.charAt(after) != ':' ? refEnd(t, after) : -1;
        if (r2 > 0) {
          rightLabel = t.substring(p + 1, q);
          rightText = unquote(t.substring(after, r2));
          re = r2;
        } else {
          rightText = t.substring(p + 1, q);
          re = q + 1;
        }
      } else {
        re = refEnd(t, p);
        if (re < 0) {
          return false;
        }
        rightText = t.substring(p, re);
      }
      int q = skipWs(t, re);
      boolean trailingColour = false;
      if (q < t.length() && t.charAt(q) == '#') {
        // a colour after the target ("Foo-Bar #fff", "A --> B #red;line.dashed") joins the arrow style
        int c = q;
        while (c < t.length() && !Character.isWhitespace(t.charAt(c))) {
          c++;
        }
        s = withColour(s, t.substring(q + 1, c));
        q = skipWs(t, c);
        trailingColour = true;
      }
      String label = null;
      if (q < t.length()) {
        if (t.charAt(q) != ':') {
          return false;
        }
        label = t.substring(q + 1).strip();
        if (label.isEmpty()) {
          throw new Fail("Syntax Error?", sl, false);
        }
      }
      if (s.error() != null) {
        throw new Fail(s.error(), sl, false);
      }
      // from here the line is a relation
      decided = true;
      if (trailingColour) {
        classEvidence = true; // a sequence message takes no colour after its target
      }
      if (s.leftEnd() == End.EXTENDS || s.rightEnd() == End.EXTENDS || s.leftEnd() == End.COMPOSITION
          || s.rightEnd() == End.COMPOSITION || s.leftEnd() == End.AGGREGATION || s.rightEnd() == End.AGGREGATION) {
        classEvidence = true;
      }
      if (s.leftLollipop() && find(rightText) == null && !noteAliases.contains(rightText)) {
        throw new Fail("No class " + rightText, sl, false);
      }
      if (s.rightLollipop() && find(leftText) == null && !noteAliases.contains(leftText)) {
        throw new Fail("No class " + leftText, sl, false);
      }
      String left = refId(leftText);
      String right = refId(rightText);
      LabelArrow arrow = LabelArrow.NONE;
      if (label != null) {
        // a label broken with \n keeps its arrow character as text (corpus medtechlabel framework3)
        String[] r = label.contains("\\n") ? new String[] {label, ""} : labelArrow(label);
        label = r[0];
        arrow = r[1].equals(">") ? LabelArrow.RIGHT : r[1].equals("<") ? LabelArrow.LEFT : LabelArrow.NONE;
        // a label written in quotes shows without them (corpus EEHRxF dispense: ': "0..1"' shows 0..1)
        if (label.length() >= 2 && label.startsWith("\"") && label.endsWith("\"")
            && label.indexOf('"', 1) == label.length() - 1) {
          label = label.substring(1, label.length() - 1);
        }
      }
      count();
      addRelation(new Relation(left, right, s.leftEnd(), s.rightEnd(), s.dotted(), s.length(), s.direction(),
          s.hidden(), s.norank(), s.style(), leftLabel, rightLabel, leftQualifier, rightQualifier, label, arrow,
          false, sl));
      return true;
    }

    /** A colour spec after the target joins the arrow style: {@code #red}, {@code #line.dashed;line:blue}. */
    private static ArrowSyntax.Scan withColour(ArrowSyntax.Scan a, String spec) {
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
      Relation.Style st = new Relation.Style(colour, dashed, dotted, bold, a.style().thickness());
      return new ArrowSyntax.Scan(a.end(), a.leftEnd(), a.rightEnd(), a.dotted(), a.length(), a.direction(), a.hidden(),
          a.norank(), st, a.leftLollipop(), a.rightLollipop(), a.error());
    }

    /** The entity written with exactly {@code name} in the current group or one enclosing it, or null. */
    private EB findExact(String name) {
      String g = currentGroup();
      while (true) {
        EB e = entityAt(g, name);
        if (e != null) {
          return e;
        }
        if (g.isEmpty()) {
          return null;
        }
        Group gr = groups.get(g);
        g = gr == null ? "" : gr.parent();
      }
    }

    private boolean hasRelation(String id) {
      return relationEnds.contains(id);
    }

    private void addRelation(Relation r) {
      relations.add(r);
      relationEnds.add(r.left());
      relationEnds.add(r.right());
    }

    private String refId(String text) {
      if (noteAliases.contains(text)) {
        return text;
      }
      // a group of exactly that name comes before an entity that only ends with it (corpus medcomdk
      // ehmi-henvisning-lm: a class named like its package, written inside it)
      if (findExact(text) == null) {
        String g = currentGroup();
        while (true) {
          String gid = groupAt(g, text);
          if (gid != null) {
            return gid;
          }
          if (g.isEmpty()) {
            break;
          }
          Group gr = groups.get(g);
          g = gr == null ? "" : gr.parent();
        }
      }
      if (find(text) == null) {
        // a link may end at a package already declared (corpus frankoemig base_model: "s ... orc")
        String g = currentGroup();
        while (true) {
          String gid = groupAt(g, text);
          if (gid != null) {
            return gid;
          }
          if (g.isEmpty()) {
            break;
          }
          Group gr = groups.get(g);
          g = gr == null ? "" : gr.parent();
        }
        // or a nested package named by its last segment, when only one has it (corpus dicom-sr dicom_sr_device)
        String found = groupTails.only(text);
        if (found != null) {
          return found;
        }
      }
      return entityFor(text).id;
    }

    /**
     * Splits a direction marker off a label: {@code label >} and {@code < label} lose it; {@code label>} and
     * {@code label >>} keep theirs. Only the first marker is removed ({@code < label >} gives {@code label >}).
     */
    private static String[] labelArrow(String label) {
      String l = label;
      if (l.length() >= 2 && (l.charAt(0) == '<' || l.charAt(0) == '>') && Character.isWhitespace(l.charAt(1))) {
        return new String[] { l.substring(1).strip(), String.valueOf(l.charAt(0)) };
      }
      int n = l.length();
      if (n >= 2 && (l.charAt(n - 1) == '<' || l.charAt(n - 1) == '>') && Character.isWhitespace(l.charAt(n - 2))) {
        return new String[] { l.substring(0, n - 1).strip(), String.valueOf(l.charAt(n - 1)) };
      }
      return new String[] { l, "" };
    }

    private static int skipWs(String t, int p) {
      int q = p;
      while (q < t.length() && Character.isWhitespace(t.charAt(q))) {
        q++;
      }
      return q;
    }

    private boolean tryAssociation(String t, SourceLine sl) {
      Matcher m = Regex.on(Regex.compile("^\\(\\s*(" + "\"[^\"]*\"|" + NAME + ")\\s*,\\s*(" + "\"[^\"]*\"|" + NAME
          + ")\\s*+\\)\\s*+(-++|\\.++)\\s*+(" + "\"[^\"]*\"|" + NAME + ")\\s*+(?::\\s*+(.+))?$"), t);
      if (!m.matches()) {
        return false;
      }
      decided = true;
      String a = entityFor(unquote(m.group(1))).id;
      String b = entityFor(unquote(m.group(2))).id;
      String c = entityFor(unquote(m.group(4))).id;
      count();
      associations.add(new Association(a, b, c, m.group(3).charAt(0) == '.', m.group(5), sl));
      return true;
    }

    // ------------------------------------------------------------------------------------------------ declarations

    private boolean tryDeclaration(String t, String lw, SourceLine sl) {
      Matcher m = Regex.on(DECL_KEYWORD, t);
      int p;
      String kw;
      if (m.find()) {
        kw = Regex.replaceAll(m.group(1).toLowerCase(Locale.ROOT), "\\s+", " ");
        p = m.end();
      } else {
        Matcher gm = Regex.on(WORD, lw);
        String w = gm.find() ? gm.group(1) : "";
        if (GROUP_WORDS.contains(w) && (t.length() == w.length() || Character.isWhitespace(t.charAt(w.length())))) {
          return group(t, w, sl);
        }
        if (FOREIGN_WORDS.contains(w) && (t.length() == w.length() || Character.isWhitespace(t.charAt(w.length())))) {
          if (!decided && !(mixing && (w.startsWith("port")
              || w.equals("component") && t.stripTrailing().endsWith("{")))) {
            throw new Fail("", sl, true);
          }
          if (w.equals("component") && t.stripTrailing().endsWith("{") && (decided || mixing)) {
            // a component with a body is a cluster that holds ports (description.md 15.5); under allowmixing it makes
            // the diagram a class diagram by itself (CMP-09-port-label-side-lr u2, u3)
            classEvidence = true;
            return group(t, w, sl);
          }
          if (w.startsWith("port")) {
            // a port of the component being written (no class evidence: the diagram is already mixed)
            return entity(t, w.length(), w, sl);
          }
          kw = w;
          p = w.length();
        } else if (w.equals("<>") || w.equals("()")) {
          return shortcut(t, w, sl);
        } else {
          return false;
        }
      }
      if (kw.equals("object") || kw.equals("map")) {
        objectSeen = true;
      } else {
        classEvidence = true;
        if (!kw.equals("diamond") && !kw.equals("circle")) {
          classSeen = true;
        }
      }
      return entity(t, p, kw, sl);
    }

    private boolean shortcut(String t, String w, SourceLine sl) {
      decided = true;
      return entity(t, w.length(), w.equals("<>") ? "diamond" : "()", sl);
    }

    private static EntityKind kindOf(String kw) {
      return switch (kw) {
        case "class" -> EntityKind.CLASS;
        case "abstract", "abstract class" -> EntityKind.ABSTRACT_CLASS;
        case "interface", "abstract interface" -> EntityKind.INTERFACE;
        case "enum" -> EntityKind.ENUM;
        case "annotation" -> EntityKind.ANNOTATION;
        case "entity" -> EntityKind.ENTITY;
        case "exception" -> EntityKind.EXCEPTION;
        case "metaclass" -> EntityKind.METACLASS;
        case "stereotype" -> EntityKind.STEREOTYPE;
        case "struct" -> EntityKind.STRUCT;
        case "protocol" -> EntityKind.PROTOCOL;
        case "object" -> EntityKind.OBJECT;
        case "map" -> EntityKind.MAP;
        case "diamond" -> EntityKind.DIAMOND;
        case "circle" -> EntityKind.CIRCLE;
        case "()" -> EntityKind.LOLLIPOP;
        case "port", "portin", "portout" -> EntityKind.PORT;
        default -> EntityKind.OTHER;
      };
    }

    /** The tail of a declaration, shared by entities and containers. */
    private static final class Tail {
      String name;
      boolean nameQuoted;
      String alias;
      boolean aliasQuoted;
      String generic = "";
      final List<Stereotype> stereotypes = new ArrayList<>();
      String colour = "";
      Link link;
      boolean open;
      String inline = "";
      final List<String> extendsNames = new ArrayList<>();
      final List<String> implementsNames = new ArrayList<>();
    }

    private Tail tail(String t, int from, boolean nameRequired, SourceLine sl) {
      Tail d = new Tail();
      int p = skipWs(t, from);
      if (p >= t.length() || t.charAt(p) == '{') {
        if (nameRequired) {
          throw syntax();
        }
      } else {
        int e = refEnd(t, p);
        if (e < 0) {
          throw syntax();
        }
        d.nameQuoted = t.charAt(p) == '"';
        d.name = unquote(t.substring(p, e));
        p = e;
        if (p < t.length() && t.charAt(p) == '<' && !t.startsWith("<<", p)) {
          p = generic(t, p, d);
        }
      }
      while (true) {
        p = skipWs(t, p);
        if (p >= t.length()) {
          break;
        }
        char c = t.charAt(p);
        if (t.startsWith("<<", p)) {
          int e = OpenIconic.indexOfClose(t, p + 2);
          if (e < 0) {
            throw syntax();
          }
          d.stereotypes.add(Stereotype.parse(t.substring(p + 2, e)));
          p = e + 2;
        } else if (c == '<' && d.generic.isEmpty()) {
          p = generic(t, p, d);
        } else if (c == '#') {
          int e = p;
          while (e < t.length() && !Character.isWhitespace(t.charAt(e)) && t.charAt(e) != '{') {
            e++;
          }
          String token = t.substring(p, e);
          if (token.startsWith("##")) {
            // a line style: ##[dashed] or ##colour
            d.colour = d.colour.isEmpty() ? token : d.colour + " " + token;
          } else {
            d.colour = d.colour.isEmpty() ? token : d.colour + " " + token;
            checkColour(token);
            if (t.startsWith("[[", skipWs(t, e))) {
              throw new Fail("Syntax Error?", sl, false);
            }
          }
          p = e;
        } else if (t.startsWith("[[", p)) {
          int e = t.indexOf("]]", p + 2);
          if (e < 0) {
            throw syntax();
          }
          d.link = new Link(t.substring(p + 2, e));
          p = e + 2;
        } else if (c == '{') {
          d.open = true;
          d.inline = t.substring(p + 1).strip();
          p = t.length();
        } else {
          Matcher wm = Regex.on(Regex.compile("^(as|extends|implements)(?=\\s)", Pattern.CASE_INSENSITIVE), t.substring(p));
          if (!wm.find()) {
            throw syntax();
          }
          String w = wm.group(1).toLowerCase(Locale.ROOT);
          p = skipWs(t, p + w.length());
          if (w.equals("as")) {
            int e = refEnd(t, p);
            if (e < 0 || d.name == null) {
              throw syntax();
            }
            d.aliasQuoted = t.charAt(p) == '"';
            d.alias = unquote(t.substring(p, e));
            p = e;
          } else {
            while (true) {
              int e = refEnd(t, p);
              if (e < 0) {
                throw syntax();
              }
              String n = unquote(t.substring(p, e));
              p = e;
              if (p < t.length() && t.charAt(p) == '<') {
                throw syntax();
              }
              (w.equals("extends") ? d.extendsNames : d.implementsNames).add(n);
              int q = skipWs(t, p);
              if (q < t.length() && t.charAt(q) == ',') {
                p = skipWs(t, q + 1);
              } else {
                break;
              }
            }
          }
        }
      }
      return d;
    }

    private int generic(String t, int p, Tail d) {
      int depth = 0;
      int e = p;
      while (e < t.length()) {
        char c = t.charAt(e);
        if (c == '<') {
          depth++;
        } else if (c == '>') {
          depth--;
          if (depth == 0) {
            break;
          }
        }
        e++;
      }
      if (e >= t.length()) {
        throw syntax();
      }
      d.generic = t.substring(p + 1, e).strip();
      return e + 1;
    }

    private void checkColour(String spec) {
      String first = spec.substring(1);
      int cut = first.length();
      for (char sep : new char[] { ';', '/', '|', '\\', '-' }) {
        int k = first.indexOf(sep);
        if (k >= 0 && k < cut) {
          cut = k;
        }
      }
      String name = first.substring(0, cut);
      if (name.startsWith("#")) {
        name = name.substring(1);
      }
      if (!name.isEmpty() && Color.parse(name).isEmpty() && !name.contains(":") && !name.contains(".")
          && !ARCHIMATE_COLOURS.contains(name.toLowerCase(Locale.ROOT))) {
        throw new Fail("No such color", current, false);
      }
    }

    private boolean entity(String t, int from, String kw, SourceLine sl) {
      Tail d = tail(t, from, true, sl);
      if (d.alias != null && !d.nameQuoted && !d.aliasQuoted) {
        throw syntax(); // "class A as B": one of the two must be a quoted long name
      }
      decided = true;
      String local;
      String display;
      boolean bareId;
      if (d.alias == null) {
        local = d.name;
        display = d.name;
        // a quoted name without alias is split at the separator too (corpus HL7-cz img: the four such names all
        // become package + class in the oracle's output)
        bareId = true;
      } else if (d.aliasQuoted && !d.nameQuoted) {
        local = d.name;
        display = d.alias;
        bareId = true;
      } else {
        local = d.alias;
        display = d.name;
        bareId = !d.aliasQuoted;
      }
      EB e = lookup(local, !bareId);
      boolean created = e == null;
      if (created) {
        e = create(local, display, bareId);
      }
      if (created || e.implicit) {
        e.kind = kindOf(kw);
        e.kindWord = kw;
        if (!display.equals(local)) {
          e.display = display;
        }
      }
      e.implicit = false;
      if (!d.generic.isEmpty()) {
        e.generic = d.generic;
      }
      for (Stereotype st : d.stereotypes) {
        // a redeclaration repeating a stereotype does not show it twice (corpus idea4rc GeneticTestExpression-map)
        if (e.stereotypes.stream().noneMatch(x -> x.text().equals(st.text()))) {
          e.stereotypes.add(st);
        }
      }
      if (!d.colour.isEmpty()) {
        e.colour = d.colour;
      }
      if (d.link != null) {
        e.link = d.link;
      }
      lastEntity = e.id;
      for (String n : d.extendsNames) {
        generated(n, e, false, sl);
      }
      for (String n : d.implementsNames) {
        generated(n, e, true, sl);
      }
      if (d.open) {
        e.hasBody = true;
        String in = d.inline;
        if (in.equals("}")) {
          return true;
        }
        if (!in.isEmpty()) {
          // a body written on the opening line is not accepted (decision 1332)
          throw new Fail("Syntax Error?", sl, false);
        }
        frames.push(new Frame('B', "", e, null, sl));
      } else {
        openable = e;
      }
      return true;
    }

    private EB lookup(String local, boolean quoted) {
      String g = currentGroup();
      if (!quoted && !separator.isEmpty() && local.contains(separator)) {
        String[] parts = Regex.split(local, Pattern.quote(separator), -1);
        if (parts.length + frames.size() > limits.maxNestingDepth()) {
          throw Fail.limit("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", current);
        }
        return entityAt(g, QualifiedIds.joined(g, parts));
      }
      return entityAt(g, local);
    }

    private void generated(String target, EB e, boolean dotted, SourceLine sl) {
      EB other = entityFor(target);
      count();
      addRelation(new Relation(other.id, e.id, End.EXTENDS, End.NONE, dotted, 2, null, false, false,
          Relation.Style.NONE, null, null, null, null, null, LabelArrow.NONE, true, sl));
    }

    // ------------------------------------------------------------------------------------------------ groups

    private boolean group(String t, String word, SourceLine sl) {
      if (word.equals("together")) {
        String rest = t.substring(word.length()).strip();
        if (!rest.equals("{")) {
          throw syntax();
        }
        List<String> ids = new ArrayList<>();
        count();
        together.add(ids);
        frames.push(new Frame('T', "", null, ids, sl));
        return true;
      }
      Tail d = tail(t, word.length(), false, sl);
      boolean needsBody = !word.equals("package") && !word.equals("namespace");
      if (!d.open && needsBody) {
        if (!decided) {
          throw new Fail("", sl, true);
        }
        // a description-diagram element without a body: an ordinary node
        if (d.name == null) {
          throw syntax();
        }
        EB e = lookup(d.alias != null ? d.alias : d.name, false);
        if (e == null) {
          e = create(d.alias != null ? d.alias : d.name, d.name, true);
        }
        e.implicit = false;
        e.kind = EntityKind.OTHER;
        e.kindWord = word;
        return true;
      }
      String parent = currentGroup();
      boolean anonymous = d.name == null;
      if (anonymous) {
        d.name = "#" + groups.size() + "#"; // the scene turns it into ..N (ClassScene.qname)
        d.nameQuoted = true;
      }
      String local = d.alias != null ? d.alias : d.name;
      String id = qualified(parent, local);
      String display = d.alias == null ? d.name : d.aliasQuoted && !d.nameQuoted ? d.alias : d.name;
      if (anonymous && d.alias == null) {
        // an unnamed container shows no title (corpus HL7 data-access-policies using-rules)
        display = "";
      }
      if (d.alias != null && d.aliasQuoted && !d.nameQuoted) {
        local = d.name;
        id = qualified(parent, local);
      }
      if (word.equals("namespace") && !d.nameQuoted && !separator.isEmpty() && local.contains(separator)) {
        String[] parts = Regex.split(local, Pattern.quote(separator), -1);
        if (parts.length + frames.size() > limits.maxNestingDepth()) {
          throw Fail.limit("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", current);
        }
        String g = parent;
        for (int k = 0; k < parts.length - 1; k++) {
          g = ensureGroup(g, parts[k]);
        }
        parent = g;
        local = parts[parts.length - 1];
        id = qualified(parent, local);
      }
      GroupKind kind = switch (word) {
        case "namespace" -> GroupKind.NAMESPACE;
        case "rectangle" -> GroupKind.RECTANGLE;
        case "frame" -> GroupKind.FRAME;
        case "folder" -> GroupKind.FOLDER;
        case "node" -> GroupKind.NODE;
        case "cloud" -> GroupKind.CLOUD;
        case "database" -> GroupKind.DATABASE;
        case "component" -> GroupKind.COMPONENT;
        default -> GroupKind.PACKAGE;
      };
      count();
      Group g = new Group(id, display, kind, parent, d.stereotypes,
          d.colour, d.link, d.open, false, sl);
      Group old = groups.get(id);
      if (old == null || old.implicit()) {
        putGroup(g);
        declaredNames.add(id);
        declaredNames.add(display);
        // a class written before a package of its name is the package (corpus medcomdk ehmi-henvisning-meddelelse-lm)
        EB same = entities.get(id);
        if (same != null && same.members.isEmpty() && same.group.equals(parent) && !hasRelation(id)) {
          removeEntity(id);
        }
      }
      if (d.open) {
        frames.push(new Frame('G', id, null, null, sl));
        if (!d.inline.isEmpty()) {
          throw syntax();
        }
      }
      return true;
    }

    // ------------------------------------------------------------------------------------------------ members

    private boolean tryColonMember(String t, SourceLine sl) {
      int e = refEnd(t, 0);
      if (e < 0 || t.charAt(0) == '[') {
        return false;
      }
      int p = skipWs(t, e);
      if (p >= t.length() || t.charAt(p) != ':') {
        return false;
      }
      String text = t.substring(p + 1).strip();
      if (p == e && p + 1 < t.length() && "+-#~".indexOf(t.charAt(p + 1)) >= 0) {
        throw new Fail("Syntax Error?", sl, false);
      }
      decided = true;
      classEvidence = true;
      EB en = entityFor(unquote(t.substring(0, e)));
      if (!text.isEmpty()) {
        addMember(en, text, sl);
      }
      return true;
    }

    private void body(Frame f, String t, SourceLine sl) {
      if (t.equals("}")) {
        frames.poll();
        return;
      }
      if (t.isEmpty()) {
        addRow(f.entity, new Member(Member.Kind.BLANK, "", "", Visibility.NONE, false, false, '\0', sl));
        return;
      }
      addMember(f.entity, t, sl);
    }

    private void addRow(EB e, Member m) {
      count();
      e.members.add(m);
    }

    private void addMember(EB e, String t, SourceLine sl) {
      if (Regex.on(SEPARATOR_ROW, t).matches()) {
        addRow(e, new Member(Member.Kind.SEPARATOR, "", t, Visibility.NONE, false, false, t.charAt(0), sl));
        return;
      }
      Matcher st = Regex.on(SEPARATOR_TITLED, t);
      if (st.matches() && !st.group(2).isEmpty()) {
        addRow(e, new Member(Member.Kind.SEPARATOR, st.group(2), t, Visibility.NONE, false, false, t.charAt(0), sl));
        return;
      }
      String rest = t;
      boolean isStatic = false;
      boolean isAbstract = false;
      Boolean forcedMethod = null;
      Visibility vis = Visibility.NONE;
      boolean markerTried = false;
      while (true) {
        rest = rest.strip();
        if (rest.startsWith("{")) {
          int q = rest.indexOf('}');
          if (q > 0) {
            String w = rest.substring(1, q).toLowerCase(Locale.ROOT);
            boolean known = true;
            switch (w) {
              case "static", "classifier" -> isStatic = true;
              case "abstract" -> isAbstract = true;
              case "field" -> forcedMethod = Boolean.FALSE;
              case "method" -> forcedMethod = Boolean.TRUE;
              default -> known = false;
            }
            if (known) {
              rest = rest.substring(q + 1);
              continue;
            }
          }
        }
        // a doubled marker is text (corpus imaging-r4 example-structured-base: "-- entry: Ultrasound")
        if (!markerTried && !rest.isEmpty() && "+-#~".indexOf(rest.charAt(0)) >= 0
            && !(rest.length() > 1 && rest.charAt(1) == rest.charAt(0))) {
          markerTried = true;
          String after = rest.substring(1).strip();
          if (after.length() > 1) {
            vis = switch (rest.charAt(0)) {
              case '+' -> Visibility.PUBLIC;
              case '-' -> Visibility.PRIVATE;
              case '#' -> Visibility.PROTECTED;
              default -> Visibility.PACKAGE;
            };
            rest = after;
            continue;
          }
        }
        break;
      }
      boolean method = forcedMethod != null ? forcedMethod : rest.indexOf('(') >= 0;
      addRow(e, new Member(method ? Member.Kind.METHOD : Member.Kind.FIELD, rest, t, vis, isStatic, isAbstract, '\0',
          sl));
    }

    // ------------------------------------------------------------------------------------------------ notes

    private boolean note(String t, SourceLine sl) {
      Matcher m = Regex.on(NOTE_OF, t);
      NoteHeader.Target note = m.lookingAt() ? NoteHeader.target(t, m.end(), false) : null;
      if (note != null) {
        decided = true;
        String target = noteTarget(unquote(note.name()), sl);
        finishNote(Note.Placement.valueOf(m.group(1).toUpperCase(Locale.ROOT)), target, false, "", note.tail().extras(),
            note.tail().text(), sl);
        return true;
      }
      m = Regex.on(NOTE_ON_LINK, t);
      NoteHeader.Tail tail = m.lookingAt() ? NoteHeader.tail(t, m.end()) : null;
      if (tail != null) {
        decided = true;
        Note.Placement pl = m.group(1) == null ? Note.Placement.NONE
            : Note.Placement.valueOf(m.group(1).toUpperCase(Locale.ROOT));
        finishNote(pl, "", true, "", tail.extras(), tail.text(), sl);
        return true;
      }
      m = Regex.on(NOTE_FLOAT_TEXT, t);
      if (m.matches()) {
        decided = true;
        noteAliases.add(m.group(2));
        count();
        notes.add(new Note(Note.Placement.NONE, "", false, m.group(2), m.group(3) == null ? "" : m.group(3), null,
            List.of(m.group(1)), currentGroup(), "", sl));
        return true;
      }
      m = Regex.on(NOTE_FLOAT_BLOCK, t);
      if (m.matches()) {
        decided = true;
        noteAliases.add(m.group(1));
        finishNote(Note.Placement.NONE, "", false, m.group(1), m.group(2), null, sl);
        return true;
      }
      m = Regex.on(NOTE_LAST, t);
      tail = m.lookingAt() ? NoteHeader.tail(t, m.end()) : null;
      if (tail != null) {
        decided = true;
        finishNote(Note.Placement.valueOf(m.group(1).toUpperCase(Locale.ROOT)), lastEntity, false, "", tail.extras(),
            tail.text(), sl);
        return true;
      }
      return false;
    }

    /** The member named by the last {@link #noteTarget} call, taken by the next note. */
    private String noteMember = "";

    private String noteTarget(String ref, SourceLine sl) {
      noteMember = "";
      EB e = find(ref);
      if (e != null) {
        return e.id;
      }
      String gid = groupAt(currentGroup(), ref);
      Group g = gid == null ? null : groups.get(gid);
      if (g == null) {
        g = groups.get(ref);
      }
      if (g != null) {
        return g.id();
      }
      if (noteAliases.contains(ref)) {
        return ref;
      }
      int k = ref.indexOf("::");
      if (k > 0 && !separator.equals("::")) {
        EB base = find(ref.substring(0, k));
        if (base != null) {
          String member = ref.substring(k + 2).toLowerCase(Locale.ROOT);
          for (Member mm : base.members) {
            if (mm.kind() == Member.Kind.FIELD && mm.text().toLowerCase(Locale.ROOT).startsWith(member)) {
              noteMember = ref.substring(k + 2);
              return base.id;
            }
          }
          throw new Fail("Not known: " + ref, sl, false);
        }
      }
      // unknown name: the oracle creates nothing; keep the text so a later stage can decide
      return ref;
    }

    private void finishNote(Note.Placement pl, String target, boolean onLink, String alias, String extra, String text,
        SourceLine sl) {
      String colour = "";
      Link link = null;
      if (extra != null) {
        Matcher em = Regex.on(Regex.compile("#\\S+|\\[\\[(.*?)\\]\\]"), extra);
        while (em.find()) {
          if (em.group().startsWith("#")) {
            colour = em.group();
          } else {
            link = new Link(em.group(1));
          }
        }
      }
      List<String> out = new ArrayList<>();
      if (text != null && !text.isEmpty()) {
        out.add(text);
      } else {
        boolean closed = false;
        while (i < lines.size()) {
          SourceLine l = lines.get(i++);
          current = l;
          if (Regex.on(END_NOTE, l.text().strip()).matches()) {
            closed = true;
            break;
          }
          out.add(l.text());
        }
        if (!closed) {
          throw new Fail("Syntax Error?", sl, false);
        }
      }
      if (!colour.isEmpty()) {
        checkColour(colour);
      }
      count();
      notes.add(new Note(pl, target, onLink, alias, colour, link, out, currentGroup(), noteMember, sl));
      noteMember = "";
    }
  }
}
