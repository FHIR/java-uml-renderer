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
package org.hl7.fhir.uml.graph.object;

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
import org.hl7.fhir.uml.graph.QualifiedIds;
import org.hl7.fhir.uml.graph.GraphFail;
import org.hl7.fhir.uml.graph.GraphNote;
import org.hl7.fhir.uml.graph.LineCursor;
import org.hl7.fhir.uml.graph.NoteReader;
import org.hl7.fhir.uml.graph.SharedStatements;
import org.hl7.fhir.uml.graph.clazz.ArrowSyntax;
import org.hl7.fhir.uml.graph.clazz.Group;
import org.hl7.fhir.uml.graph.clazz.GroupKind;
import org.hl7.fhir.uml.graph.clazz.HideShow;
import org.hl7.fhir.uml.graph.clazz.Link;
import org.hl7.fhir.uml.graph.clazz.Member.Visibility;
import org.hl7.fhir.uml.graph.clazz.Note;
import org.hl7.fhir.uml.graph.clazz.Relation;
import org.hl7.fhir.uml.graph.clazz.Relation.End;
import org.hl7.fhir.uml.graph.clazz.Relation.LabelArrow;
import org.hl7.fhir.uml.graph.clazz.Stereotype;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.source.LineSyntax;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.text.OpenIconic;

/**
 * Parses a block as an object diagram (decision 1000): {@code object} and {@code map} declarations with bodies,
 * relations between them (also from a row, {@code m::key --> t}), map rows {@code key => value} and
 * {@code key *-> target}, notes, packages, hide and show, and the shared statements.
 *
 * <p>
 * A diagram is an object diagram when it declares an {@code object} or a {@code map} and no class-family element
 * ({@code class}, {@code interface}, ...); with one it is a class diagram and {@link #parse} answers
 * {@link ObjectParseResult.Outcome#NOT_OBJECT} (the class parser claims it, decision 0600). A diagram of another family
 * is {@code NOT_OBJECT} too. The first problem in an object diagram ends the block with one {@link Issue} (D8). Nothing
 * is thrown.
 */
public final class ObjectParser {

  private static final String NAME = "(?:[\\p{L}\\p{M}\\p{N}_$]++|\\.(?=[\\p{L}\\p{M}\\p{N}_$])|::(?=[\\p{L}\\p{M}\\p{N}_$])"
      + "|-(?=[\\p{L}\\p{M}\\p{N}_$]))++";
  private static final Pattern NAME_AT = Regex.compile(NAME);
  private static final Pattern WORD = Regex.compile("^(\\S+)");
  private static final Pattern OBJECT_START = Regex.compile("^\\s*(?:object|map)\\s+\\S", Pattern.CASE_INSENSITIVE);
  private static final Pattern SEPARATOR_ROW = Regex.compile("^(?:-{2,}|\\.{2}|\\.{4,}|={2,}|_{2,})$");
  private static final Pattern SEPARATOR_TITLED = Regex.compile("^([-.=_])\\1\\s*+((?:.*?(?<!\\s))??)\\s*+\\1\\1$");
  private static final Pattern ANCHOR = Regex.compile("\\*(-++)>");
  private static final Pattern DECL_KEYWORD = Regex.compile("^(object|map|diamond|circle)(?=\\s|$)",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern URL_OF = Regex.compile("^url\\s+(?:of|for)\\s+(\\S+)\\s+(?:is\\s+)?\\[\\[(.*)\\]\\]\\s*$",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern CLASS_KEYWORD = Regex.compile("^(abstract|class|interface|enum|annotation|entity"
      + "|exception|metaclass|stereotype|struct|protocol)(?=\\s|$)", Pattern.CASE_INSENSITIVE);
  private static final Set<String> GROUP_WORDS = Set.of("package", "namespace", "rectangle", "frame", "folder", "node",
      "cloud", "database");
  private static final Set<String> FOREIGN_WORDS = Set.of("component", "usecase", "actor", "artifact", "queue",
      "boundary", "control", "agent", "card", "file", "hexagon", "label", "stack", "storage", "person", "collections",
      "action", "process", "state", "participant", "start", "stop", "end", "repeat", "while", "partition", "swimlane",
      "fork", "split", "mindmap", "wbs", "salt", "json", "yaml", "autonumber", "activate", "deactivate", "box", "alt",
      "opt", "loop", "par", "ref", "return", "robust", "concise", "clock", "binary", "analog", "gantt", "project",
      "chen", "ditaa", "jcckit");
  private static final Set<String> ARCHIMATE_COLOURS = Set.of("business", "application", "motivation", "strategy",
      "technology", "physical", "implementation");
  private static final Set<String> HIDE_FEATURES = Set.of("circle", "stereotype", "members", "fields", "methods",
      "attributes", "description", "unlinked", "footbox", "stereotypes");

  private ObjectParser() {
  }

  /** Parses a preprocessed block. */
  public static ObjectParseResult parse(PreprocessResult pre, Limits limits) {
    return parse(pre.lines(), pre.block().file(), pre.pragmas(), limits);
  }

  /**
   * Parses a preprocessed block until {@code deadline} ({@link System#nanoTime()} scale, read through
   * {@link LayoutClock}): the parse polls it at every statement and, once it has passed, ends with the error "The layout
   * time budget was exceeded" (decision 1406, as the class parser: decision 1374 F3).
   */
  public static ObjectParseResult parse(PreprocessResult pre, Limits limits, long deadline) {
    String file = pre.block().file() == null ? "" : pre.block().file();
    try {
      return parse(pre.lines(), file, pre.pragmas(), limits, deadline);
    } catch (TimedOut | LayoutClock.Expired t) {
      return error(null, file, "The layout time budget was exceeded");
    }
  }

  /**
   * Parses preprocessed lines.
   *
   * @param lines       the lines with their origins
   * @param diagramFile the file the diagram is in (issues are reported against it)
   * @param pragmas     pragmas from the preprocessor, lower-case names
   * @param limits      size limits; {@link Limits#maxElements()} bounds nodes, rows, relations and notes
   */
  public static ObjectParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits) {
    return parse(lines, diagramFile, pragmas, limits, NO_DEADLINE);
  }

  private static final long NO_DEADLINE = Long.MIN_VALUE;

  private static ObjectParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits, long deadline) {
    // every line read, in the multi-line statements too, polls the deadline (decision 1416)
    List<SourceLine> in = LayoutClock.polled(lines == null ? List.of() : lines, deadline);
    boolean mayBeObject = false;
    for (SourceLine l : in) {
      if (Regex.on(OBJECT_START, l.text()).find()) {
        mayBeObject = true;
        break;
      }
    }
    if (!mayBeObject) {
      return notObject();
    }
    Run run = new Run(in, pragmas, limits == null ? Limits.defaults() : limits);
    run.deadline = deadline;
    String file = diagramFile == null ? "" : diagramFile;
    try {
      ObjectDiagram d = run.run();
      if (d == null) {
        return notObject();
      }
      return new ObjectParseResult(ObjectParseResult.Outcome.OBJECT, Optional.of(d), List.of());
    } catch (NotObject n) {
      return notObject();
    } catch (GraphFail f) {
      return error(f.at() != null ? f.at() : run.current, file, f.getMessage());
    } catch (TimedOut | LayoutClock.Expired t) {
      throw t;
    } catch (RuntimeException | StackOverflowError e) {
      return error(run.current, file, "Internal error while reading the diagram");
    }
  }

  private static ObjectParseResult notObject() {
    return new ObjectParseResult(ObjectParseResult.Outcome.NOT_OBJECT, Optional.empty(), List.of());
  }

  private static ObjectParseResult error(SourceLine at, String file, String message) {
    Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, message) : Issue.error(file, 0, message);
    return new ObjectParseResult(ObjectParseResult.Outcome.ERROR, Optional.empty(), List.of(issue));
  }

  /** Stops a parse whose deadline has passed. */
  private static final class TimedOut extends RuntimeException {
    private static final long serialVersionUID = 1L;

    TimedOut() {
      super("The layout time budget was exceeded", null, false, false);
    }
  }

  /** The block is of another family (or a class diagram): not an error here. */
  private static final class NotObject extends RuntimeException {
    private static final long serialVersionUID = 1L;

    NotObject() {
      super(null, null, false, false);
    }
  }

  /** A node while it is being built. */
  private static final class NB {
    String id;
    String display;
    ObjectNode.Kind kind = ObjectNode.Kind.CLASS;
    final List<Stereotype> stereotypes = new ArrayList<>();
    String colour = "";
    Link link;
    final List<ObjectField> fields = new ArrayList<>();
    final List<MapRow> rows = new ArrayList<>();
    String group = "";
    boolean implicit = true;
    boolean hasBody;
    SourceLine source;
    /** A map row the oracle rejects: it reports it at the line that closes the map, not at the row. */
    String pendingMessage;
    SourceLine pendingAt;

    ObjectNode build() {
      return new ObjectNode(id, display, kind, stereotypes, colour, link, fields, rows, group, implicit, hasBody,
          source);
    }
  }

  /** An open brace: {@code G} package, {@code B} node body, {@code T} together. */
  private record Frame(char kind, String groupId, NB node, List<String> together, SourceLine opened) {
  }

  /** What a declaration line carries after its keyword. */
  private static final class Tail {
    String name;
    boolean nameQuoted;
    String alias;
    boolean aliasQuoted;
    final List<Stereotype> stereotypes = new ArrayList<>();
    String colour = "";
    Link link;
    boolean open;
    String inline = "";
  }

  /** A relation operand: the node and the row after {@code ::}, if any. */
  private record Ref(String id, String row) {
  }

  private static final class Run {
    private final List<SourceLine> lines;
    private final Map<String, String> pragmas;
    private final Limits limits;
    private final LineCursor cur;
    private final SharedStatements shared = new SharedStatements();
    SourceLine current;

    /** Changed only through {@link #putNode}; nodes are never removed. */
    private final Map<String, NB> nodes = new LinkedHashMap<>();
    /** The first node id, in declaration order, under each of its dotted tails (decisions 1394, 1400). */
    private final DottedTails nodeTails = DottedTails.firstOnly();
    /** The node ids by group and name, so a lookup does not copy the group's id (decision 1406). */
    private final QualifiedIds nodeIds = new QualifiedIds();
    /** Changed only through {@link #putGroup}; groups are never removed. */
    private final Map<String, Group> groups = new LinkedHashMap<>();
    /** The group ids under each dotted tail: a tail names a group when only one id has it (decisions 1394, 1400). */
    private final DottedTails groupTails = DottedTails.firstOnly();
    /** The group ids by parent and name (decision 1406). */
    private final QualifiedIds groupIds = new QualifiedIds();
    private final List<ObjectRelation> relations = new ArrayList<>();
    /** The {@code url of} lines in source order: enclosing group, target name and link text. */
    private final List<String[]> urlOf = new ArrayList<>();
    private final List<Note> notes = new ArrayList<>();
    private final List<HideShow> visibility = new ArrayList<>();
    private final List<List<String>> together = new ArrayList<>();
    private final Set<String> noteAliases = new HashSet<>();
    private final Deque<Frame> frames = new ArrayDeque<>();
    private boolean objectDeclared;
    private NB openable;
    private String separator = ".";
    private String lastNode = "";
    private int elements;
    /** The characters and parts of every id added (decisions 1400, 1411). */
    private final NameBudget names;
    /** The end of the parse ({@link System#nanoTime()} scale), or {@link #NO_DEADLINE}. */
    long deadline = NO_DEADLINE;

    Run(List<SourceLine> lines, Map<String, String> pragmas, Limits limits) {
      this.lines = lines;
      this.pragmas = pragmas == null ? Map.of() : pragmas;
      this.limits = limits;
      this.names = new NameBudget(limits);
      this.cur = new LineCursor(lines);
    }

    /** Ends the parse when its deadline has passed. */
    private void poll() {
      if (deadline != NO_DEADLINE && LayoutClock.passed(deadline)) {
        throw new TimedOut();
      }
    }

    /** Returns the diagram, or null when the block is another kind. */
    ObjectDiagram run() {
      while (cur.hasNext()) {
        poll();
        SourceLine sl = cur.take();
        current = sl;
        String t = sl.text().strip();
        Frame top = frames.peek();
        if (top != null && top.kind() == 'B') {
          body(top, t, sl);
          continue;
        }
        if (t.isEmpty()) {
          continue;
        }
        statement(t, sl);
      }
      for (Frame f : frames) {
        if (f.kind() == 'B' && f.node().pendingMessage != null) {
          throw new GraphFail(f.node().pendingMessage, f.node().pendingAt);
        }
      }
      // a package or other group left open is accepted; a body left open is an error at its opening line
      if (!objectDeclared) {
        return null;
      }
      for (Frame f : frames) {
        if (f.kind() == 'B') {
          throw GraphFail.syntax(f.opened());
        }
      }
      for (String[] u : urlOf) {
        // resolved from the group the line was written in, as a relation's end is (decision 1446)
        NB target = findFrom(u[0], u[1]);
        if (target != null) {
          target.link = new Link(u[2]);
        }
      }
      List<ObjectNode> out = new ArrayList<>();
      for (NB n : nodes.values()) {
        out.add(n.build());
      }
      return new ObjectDiagram(out, new ArrayList<>(groups.values()), relations, notes, visibility, together,
          shared.directives(), shared.leftToRight(), separator, pragmas);
    }

    private void count() {
      if (frames.size() > limits.maxNestingDepth()) {
        throw new GraphFail("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", current);
      }
      if (++elements > limits.maxElements()) {
        throw new GraphFail("The diagram has more than " + limits.maxElements() + " elements", current);
      }
    }

    // ------------------------------------------------------------------------------------------------ dispatch

    private void statement(String t, SourceLine sl) {
      NB wasOpenable = openable;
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
        case "title", "header", "footer", "caption", "legend", "skinparam", "hide", "show", "remove", "set", "note",
            "hnote", "rnote", "floating", "scale", "mainframe", "skin" -> true;
        default -> false;
      };
      if (t.equals("}")) {
        frames.poll(); // a closing brace with nothing open is ignored, as by the oracle
        return;
      }
      if (!(directiveWord && !word.equals(bare)) && tryRelation(t, sl, directiveWord)) {
        return;
      }
      if (bare.equals("hide") || bare.equals("show")) {
        hideShow(t, bare, sl);
        return;
      }
      if (bare.equals("set") && setStatement(t)) {
        return;
      }
      if ((bare.equals("note") || bare.equals("hnote") || bare.equals("rnote") || bare.equals("floating"))
          && NoteReader.startsNote(t)) {
        GraphNote g = NoteReader.read(t, sl, cur);
        if (g != null) {
          note(g, sl);
          return;
        }
      }
      if (shared.accept(t, sl, cur)) {
        return;
      }
      if (declaration(t, lw, sl)) {
        return;
      }
      if (colonMember(t, sl)) {
        return;
      }
      if (FOREIGN_WORDS.contains(bare) || foreignStart(t)) {
        throw new NotObject();
      }
      throw GraphFail.syntax(sl);
    }

    private static boolean foreignStart(String t) {
      char c = t.charAt(0);
      return c == '[' || c == ':' || c == '(' || c == '@' || c == '|' || c == '=' || c == '*' || c == '+' || c == '-'
          || c == '.';
    }

    private String currentGroup() {
      for (Frame f : frames) {
        if (f.kind() == 'G') {
          return f.groupId();
        }
      }
      return "";
    }

    private boolean setStatement(String t) {
      Matcher m = Regex.on(Regex.compile("^set\\s+(separator|namespaceseparator)\\s+(\\S+)\\s*$", Pattern.CASE_INSENSITIVE), t);
      if (!m.matches()) {
        return false;
      }
      String v = m.group(2);
      separator = v.equalsIgnoreCase("none") ? "" : v;
      return true;
    }

    private void hideShow(String t, String word, SourceLine sl) {
      String rest = t.substring(word.length()).strip();
      if (rest.isEmpty()) {
        throw GraphFail.syntax(sl);
      }
      List<String> toks = new ArrayList<>(List.of(Regex.split(rest, "\\s+")));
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
      visibility.add(new HideShow(word.equals("hide") ? HideShow.Action.HIDE : HideShow.Action.SHOW,
          String.join(" ", toks), feature, empty, rest, sl));
    }

    // ------------------------------------------------------------------------------------------------ names

    private static String prefix(String group) {
      return group.isEmpty() ? "" : group + ".";
    }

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

    private static int skipWs(String t, int p) {
      int q = p;
      while (q < t.length() && Character.isWhitespace(t.charAt(q))) {
        q++;
      }
      return q;
    }

    /** The node whose id is {@code prefix(g) + name}, or null; the id is not built (decision 1406). */
    private NB nodeAt(String g, String name) {
      String id = nodeIds.find(g, name);
      return id == null ? null : nodes.get(id);
    }

    /** The id of the group {@code prefix(g) + name}, or null; the id is not built (decision 1406). */
    private String groupAt(String g, String name) {
      return groupIds.find(g, name);
    }

    /** {@code prefix(g) + name}: the id of the group or node that has it, so nothing is copied, else a new string. */
    private String qualified(String g, String name) {
      String id = groupIds.find(g, name);
      if (id == null) {
        id = nodeIds.find(g, name);
      }
      return id != null ? id : prefix(g) + name;
    }

    /**
     * Counts a new id's characters and parts against the {@link NameBudget} before it is indexed (decisions 1400,
     * 1411): passing it is an error at the element's line.
     */
    private void countName(String id) {
      String over = names.add(id);
      if (over != null) {
        throw new GraphFail(over, current);
      }
    }

    /** Adds or replaces a node; a new id is indexed under its tails, a replaced one keeps its place. */
    private void putNode(NB e) {
      if (nodes.put(e.id, e) == null) {
        countName(e.id);
        nodeTails.add(e.id, this::poll);
        nodeIds.add(e.id, e.group);
      }
    }

    /** Adds or replaces a group; a new id is indexed under its tails. */
    private void putGroup(Group g) {
      if (groups.put(g.id(), g) == null) {
        countName(g.id());
        groupTails.add(g.id(), this::poll);
        groupIds.add(g.id(), g.parent());
      }
    }

    /** Finds the node a name refers to, or null: this package and its parents, then a unique last segment. */
    private NB find(String name) {
      return findFrom(currentGroup(), name);
    }

    /** Finds the node a name written in group {@code g} refers to, or null: as {@link #find}, from that group. */
    private NB findFrom(String g, String name) {
      while (true) {
        NB e = nodeAt(g, name);
        if (e != null) {
          return e;
        }
        if (g.isEmpty()) {
          break;
        }
        Group gr = groups.get(g);
        g = gr == null ? "" : gr.parent();
      }
      // the first node whose id ends with "." + name, from the index rather than a scan (decision 1394)
      String id = nodeTails.first(name);
      return id == null ? null : nodes.get(id);
    }

    /** Resolves an operand, creating an implicit class for a new name. A {@code node::row} names a row of a node. */
    private Ref ref(String text) {
      if (noteAliases.contains(text)) {
        return new Ref(text, "");
      }
      NB e = find(text);
      if (e != null) {
        return new Ref(e.id, "");
      }
      String pg = findGroup(text);
      if (pg != null) {
        return new Ref(pg, "");
      }
      int k = separator.equals("::") ? -1 : text.indexOf("::");
      if (k > 0 && k + 2 < text.length()) {
        String base = text.substring(0, k);
        NB b = find(base);
        if (b == null) {
          b = create(base, base, true);
        }
        return new Ref(b.id, text.substring(k + 2));
      }
      return new Ref(create(text, text, true).id, "");
    }

    /**
     * A package already declared that {@code name} names: in this package or a parent, else a nested one named by its
     * last segment when only one has it (as the class parser: corpus dicom-sr, frankoemig). Null when there is none.
     */
    private String findGroup(String name) {
      String g = currentGroup();
      while (true) {
        String gid = groupAt(g, name);
        if (gid != null) {
          return gid;
        }
        if (g.isEmpty()) {
          break;
        }
        Group gr = groups.get(g);
        g = gr == null ? "" : gr.parent();
      }
      return groupTails.only(name);
    }

    /** Creates a node under {@code local}, which may be dotted (then its containers are created too). */
    private NB create(String local, String display, boolean splitDots) {
      count();
      String g = currentGroup();
      String name = local;
      if (splitDots && !separator.isEmpty() && name.contains(separator) && !name.startsWith(separator)) {
        String[] parts = Regex.split(name, Pattern.quote(separator), -1);
        if (parts.length + frames.size() > limits.maxNestingDepth()) {
          throw new GraphFail("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", current);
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
      NB e = new NB();
      e.id = qualified(g, name);
      e.display = display.equals(local) ? name : display;
      e.group = g;
      e.source = current;
      putNode(e);
      for (Frame f : frames) {
        if (f.kind() == 'T') {
          f.together().add(e.id);
        }
      }
      lastNode = e.id;
      return e;
    }

    private NB lookup(String local, boolean quoted) {
      String g = currentGroup();
      if (!quoted && !separator.isEmpty() && local.contains(separator)) {
        String[] parts = Regex.split(local, Pattern.quote(separator), -1);
        if (parts.length + frames.size() > limits.maxNestingDepth()) {
          throw new GraphFail("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", current);
        }
        return nodeAt(g, QualifiedIds.joined(g, parts));
      }
      return nodeAt(g, local);
    }

    private String ensureGroup(String parent, String name) {
      String id = groupAt(parent, name);
      if (id == null) {
        id = qualified(parent, name);
        putGroup(new Group(id, name, GroupKind.PACKAGE, parent, List.of(), "", null, true, true, current));
      }
      return id;
    }

    // ------------------------------------------------------------------------------------------------ relations

    private boolean tryRelation(String t, SourceLine sl, boolean directiveWord) {
      char c0 = t.charAt(0);
      int le = refEnd(t, 0);
      if (c0 == '(' || c0 == '[' || c0 == ':' || le < 0) {
        return false;
      }
      String leftText = unquote(t.substring(0, le));
      int p = skipWs(t, le);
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
        return false; // "scale 0.5", "title - x": a lower-case command word, not a node ("scale -3" is a link)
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
      String label = null;
      if (q < t.length()) {
        if (t.charAt(q) != ':') {
          return false;
        }
        label = t.substring(q + 1).strip();
        if (label.isEmpty()) {
          throw GraphFail.syntax(sl);
        }
      }
      if (s.error() != null) {
        throw new GraphFail(s.error(), sl);
      }
      if (s.leftLollipop() && find(rightText) == null && !noteAliases.contains(rightText)) {
        throw new GraphFail("No class " + rightText, sl);
      }
      if (s.rightLollipop() && find(leftText) == null && !noteAliases.contains(leftText)) {
        throw new GraphFail("No class " + leftText, sl);
      }
      Ref left = ref(leftText);
      Ref right = ref(rightText);
      LabelArrow arrow = LabelArrow.NONE;
      if (label != null) {
        // a label broken with \n keeps its arrow character as text (as the class parser, decision 0701)
        String[] r = label.contains("\\n") ? new String[] {label, ""} : labelArrow(label);
        label = r[0];
        arrow = r[1].equals(">") ? LabelArrow.RIGHT : r[1].equals("<") ? LabelArrow.LEFT : LabelArrow.NONE;
        // a label written in quotes shows without them (corpus radiation-dose-summary: ': "subject"')
        if (label.length() >= 2 && label.startsWith("\"") && label.endsWith("\"")
            && label.indexOf('"', 1) == label.length() - 1) {
          label = label.substring(1, label.length() - 1);
        }
      }
      count();
      relations.add(new ObjectRelation(new Relation(left.id(), right.id(), s.leftEnd(), s.rightEnd(), s.dotted(),
          s.length(), s.direction(), s.hidden(), s.norank(), s.style(), leftLabel, rightLabel, leftQualifier,
          rightQualifier, label, arrow, false, sl), left.row(), right.row(), false));
      return true;
    }

    /** Splits a direction marker off a label: {@code label >} and {@code < label} lose it. */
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

    // ------------------------------------------------------------------------------------------------ declarations

    private boolean declaration(String t, String lw, SourceLine sl) {
      Matcher m = Regex.on(DECL_KEYWORD, t);
      if (m.find()) {
        return node(t, m.end(), m.group(1).toLowerCase(Locale.ROOT), sl);
      }
      if (lw.equals("<>") || lw.startsWith("<> ")) {
        return node(t, 2, "diamond", sl);
      }
      if (Regex.on(CLASS_KEYWORD, t).find() || lw.startsWith("() ")) {
        throw new NotObject(); // a class diagram: the class parser's
      }
      Matcher um = Regex.on(URL_OF, t);
      if (um.matches()) {
        // applied when the block ends, as in the class parser: before or after the declaration (decision 1446)
        urlOf.add(new String[] {currentGroup(), um.group(1), um.group(2)});
        return true;
      }
      Matcher gm = Regex.on(WORD, lw);
      String w = gm.find() ? gm.group(1) : "";
      boolean wordOnly = t.length() == w.length() || Character.isWhitespace(t.charAt(w.length()));
      if (w.equals("together") && wordOnly) {
        if (!t.substring(w.length()).strip().equals("{")) {
          throw GraphFail.syntax(sl);
        }
        List<String> ids = new ArrayList<>();
        count();
        together.add(ids);
        frames.push(new Frame('T', "", null, ids, sl));
        return true;
      }
      if (GROUP_WORDS.contains(w) && wordOnly) {
        return group(t, w, sl);
      }
      return false;
    }

    private boolean node(String t, int from, String kw, SourceLine sl) {
      Tail d = tail(t, from, true, sl);
      if (d.alias != null && !d.nameQuoted && !d.aliasQuoted) {
        throw GraphFail.syntax(sl); // "object A as B": one of the two must be a quoted long name
      }
      String local;
      String display;
      boolean bareId;
      if (d.alias == null) {
        local = d.name;
        display = d.name;
        bareId = !d.nameQuoted;
      } else if (d.aliasQuoted && !d.nameQuoted) {
        local = d.name;
        display = d.alias;
        bareId = true;
      } else {
        local = d.alias;
        display = d.name;
        bareId = !d.aliasQuoted;
      }
      if (kw.equals("object") || kw.equals("map")) {
        objectDeclared = true;
      }
      NB e = lookup(local, !bareId);
      boolean created = e == null;
      if (created) {
        e = create(local, display, bareId);
      }
      if (created || e.implicit) {
        e.kind = switch (kw) {
          case "map" -> ObjectNode.Kind.MAP;
          case "diamond" -> ObjectNode.Kind.DIAMOND;
          case "circle" -> ObjectNode.Kind.CIRCLE;
          default -> ObjectNode.Kind.OBJECT;
        };
        e.display = display;
      }
      e.implicit = false;
      e.stereotypes.addAll(d.stereotypes);
      if (!d.colour.isEmpty()) {
        e.colour = d.colour;
      }
      if (d.link != null) {
        e.link = d.link;
      }
      lastNode = e.id;
      if (d.open) {
        e.hasBody = true;
        String in = d.inline;
        if (in.equals("}")) {
          return true;
        }
        if (in.endsWith("}")) {
          String inner = in.substring(0, in.length() - 1).strip();
          if (!inner.isEmpty()) {
            addRow(e, inner, sl);
          }
          if (e.pendingMessage != null) {
            throw new GraphFail(e.pendingMessage, sl);
          }
          return true;
        }
        if (!in.isEmpty()) {
          addRow(e, in, sl);
        }
        frames.push(new Frame('B', "", e, null, sl));
      } else {
        openable = e;
      }
      return true;
    }

    private Tail tail(String t, int from, boolean nameRequired, SourceLine sl) {
      Tail d = new Tail();
      int p = skipWs(t, from);
      if (p >= t.length() || t.charAt(p) == '{') {
        if (nameRequired) {
          throw GraphFail.syntax(sl);
        }
      } else {
        int e = refEnd(t, p);
        if (e < 0) {
          throw GraphFail.syntax(sl);
        }
        d.nameQuoted = t.charAt(p) == '"';
        d.name = unquote(t.substring(p, e));
        p = e;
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
            throw GraphFail.syntax(sl);
          }
          d.stereotypes.add(Stereotype.parse(t.substring(p + 2, e)));
          p = e + 2;
        } else if (c == '#') {
          int e = p;
          while (e < t.length() && !Character.isWhitespace(t.charAt(e)) && t.charAt(e) != '{') {
            e++;
          }
          String token = t.substring(p, e);
          d.colour = d.colour.isEmpty() ? token : d.colour + " " + token;
          if (!token.startsWith("##")) {
            checkColour(token, sl);
          }
          p = e;
        } else if (t.startsWith("[[", p)) {
          int e = t.indexOf("]]", p + 2);
          if (e < 0) {
            throw GraphFail.syntax(sl);
          }
          d.link = new Link(t.substring(p + 2, e));
          p = e + 2;
        } else if (c == '{') {
          d.open = true;
          d.inline = t.substring(p + 1).strip();
          p = t.length();
        } else {
          Matcher wm = Regex.on(Regex.compile("^as(?=\\s)", Pattern.CASE_INSENSITIVE), t.substring(p));
          if (!wm.find() || d.name == null) {
            throw GraphFail.syntax(sl);
          }
          p = skipWs(t, p + 2);
          int e = refEnd(t, p);
          if (e < 0) {
            throw GraphFail.syntax(sl);
          }
          d.aliasQuoted = t.charAt(p) == '"';
          d.alias = unquote(t.substring(p, e));
          p = e;
        }
      }
      return d;
    }

    /** A colour on an object or map: no inline {@code ;line:} style (the oracle's "No such color"), a known name. */
    private static void checkColour(String spec, SourceLine sl) {
      String first = spec.substring(1);
      int semi = first.indexOf(';');
      if (semi >= 0) {
        // "#back:Gold;header:Red" is a styled colour; "#pink;line:red" is a colour followed by a style, which the
        // oracle rejects on an object (decision 1000)
        if (first.substring(0, semi).indexOf(':') < 0) {
          throw new GraphFail("No such color", sl);
        }
        return;
      }
      int cut = first.length();
      for (char sep : new char[] { '/', '|', '\\', '-' }) {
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
        throw new GraphFail("No such color", sl);
      }
    }

    private boolean group(String t, String word, SourceLine sl) {
      Tail d = tail(t, word.length(), false, sl);
      boolean needsBody = !word.equals("package") && !word.equals("namespace");
      if (!d.open && needsBody) {
        throw new NotObject(); // a description-diagram element
      }
      String parent = currentGroup();
      if (d.name == null) {
        d.name = "#" + groups.size();
        d.nameQuoted = true;
      }
      String local = d.alias != null ? d.alias : d.name;
      String display = d.alias == null ? d.name : d.aliasQuoted && !d.nameQuoted ? d.alias : d.name;
      if (d.alias != null && d.aliasQuoted && !d.nameQuoted) {
        local = d.name;
      }
      String id = qualified(parent, local);
      if (word.equals("namespace") && !d.nameQuoted && !separator.isEmpty() && local.contains(separator)) {
        String[] parts = Regex.split(local, Pattern.quote(separator), -1);
        if (parts.length + frames.size() > limits.maxNestingDepth()) {
          throw new GraphFail("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", current);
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
        default -> GroupKind.PACKAGE;
      };
      count();
      Group g = new Group(id, display, kind, parent, d.stereotypes, d.colour, d.link, d.open, false, sl);
      Group old = groups.get(id);
      if (old == null || old.implicit()) {
        putGroup(g);
      }
      if (d.open) {
        frames.push(new Frame('G', id, null, null, sl));
        if (!d.inline.isEmpty()) {
          throw GraphFail.syntax(sl);
        }
      }
      return true;
    }

    // ------------------------------------------------------------------------------------------------ rows

    /** {@code Name : text}: a row of a node; a name never declared becomes a class (the oracle's rule). */
    private boolean colonMember(String t, SourceLine sl) {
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
        throw GraphFail.syntax(sl);
      }
      String name = unquote(t.substring(0, e));
      NB n = find(name);
      if (n == null) {
        n = create(name, name, true);
      }
      if (!text.isEmpty()) {
        addRow(n, text, sl);
      }
      return true;
    }

    private void body(Frame f, String t, SourceLine sl) {
      NB n = f.node();
      if (t.equals("}")) {
        frames.poll();
        if (n.pendingMessage != null) {
          throw new GraphFail(n.pendingMessage, sl);
        }
        return;
      }
      if (n.kind == ObjectNode.Kind.MAP) {
        if (!t.isEmpty()) {
          mapRow(n, t, sl);
        }
        return;
      }
      if (t.isEmpty()) {
        count();
        n.fields.add(new ObjectField(ObjectField.Kind.BLANK, "", "", Visibility.NONE, '\0', "", "", false, sl));
        return;
      }
      addField(n, t, sl);
    }

    private void addRow(NB n, String t, SourceLine sl) {
      if (n.kind == ObjectNode.Kind.MAP) {
        mapRow(n, t, sl);
      } else {
        addField(n, t, sl);
      }
    }

    private void mapRow(NB n, String t, SourceLine sl) {
      if (n.pendingMessage != null) {
        return;
      }
      count();
      int k = t.indexOf("=>");
      if (k >= 0) {
        n.rows.add(new MapRow(t.substring(0, k).strip(), t.substring(k + 2).strip(), "", 0, sl));
        return;
      }
      MapAnchor anchor = mapAnchor(t);
      if (anchor == null) {
        n.pendingMessage = "A map row needs a key followed by '=>' and a value";
        n.pendingAt = sl;
        return;
      }
      String targetText = unquote(anchor.target());
      NB target = find(targetText);
      if (target == null) {
        n.pendingMessage = "Unknown map target: " + targetText;
        n.pendingAt = sl;
        return;
      }
      String key = anchor.key();
      int length = anchor.length();
      n.rows.add(new MapRow(key, "", target.id, length, sl));
      count();
      relations.add(new ObjectRelation(new Relation(n.id, target.id, End.COMPOSITION, End.ARROW, false, length, null,
          false, false, Relation.Style.NONE, null, null, null, null, null, LabelArrow.NONE, false, sl), key, "",
          true));
    }

    private record MapAnchor(String key, int length, String target) {
    }

    private static MapAnchor mapAnchor(String text) {
      int end = text.length();
      while (end > 0 && LineSyntax.blank(text.charAt(end - 1))) {
        end--;
      }
      int lastBreak = end - 1;
      while (lastBreak >= 0 && !LineSyntax.lineEnd(text.charAt(lastBreak))) {
        lastBreak--;
      }
      int firstBreak = LineSyntax.firstLineEnd(text, 0);
      int keyLimit = LineSyntax.skipBlanks(text, firstBreak);
      Matcher arrow = Regex.on(ANCHOR, text);
      while (arrow.find() && arrow.start() <= keyLimit) {
        int target = LineSyntax.skipBlanks(text, arrow.end());
        // The target's first \S may itself be a Unicode line separator; its remaining dots cannot cross one.
        if (target < end && target >= lastBreak) {
          return new MapAnchor(text.substring(0, arrow.start()).strip(), arrow.end(1) - arrow.start(1),
              text.substring(target, end));
        }
      }
      return null;
    }

    private void addField(NB n, String t, SourceLine sl) {
      count();
      if (Regex.on(SEPARATOR_ROW, t).matches()) {
        n.fields.add(new ObjectField(ObjectField.Kind.SEPARATOR, "", t, Visibility.NONE, t.charAt(0), "", "", false,
            sl));
        return;
      }
      Matcher st = Regex.on(SEPARATOR_TITLED, t);
      if (st.matches() && !st.group(2).isEmpty()) {
        n.fields.add(new ObjectField(ObjectField.Kind.SEPARATOR, st.group(2), t, Visibility.NONE, t.charAt(0), "", "",
            false, sl));
        return;
      }
      String rest = t;
      Visibility vis = Visibility.NONE;
      if (!rest.isEmpty() && "+-#~".indexOf(rest.charAt(0)) >= 0) {
        String after = rest.substring(1).strip();
        if (after.length() > 1) {
          vis = switch (rest.charAt(0)) {
            case '+' -> Visibility.PUBLIC;
            case '-' -> Visibility.PRIVATE;
            case '#' -> Visibility.PROTECTED;
            default -> Visibility.PACKAGE;
          };
          rest = after;
        }
      }
      int eq = rest.indexOf('=');
      boolean has = eq > 0;
      n.fields.add(new ObjectField(ObjectField.Kind.TEXT, rest, t, vis, '\0', has ? rest.substring(0, eq).strip() : "",
          has ? rest.substring(eq + 1).strip() : "", has, sl));
    }

    // ------------------------------------------------------------------------------------------------ notes

    private void note(GraphNote g, SourceLine sl) {
      String target = "";
      if (!g.target().isEmpty()) {
        target = noteTarget(g.target());
      } else if (!g.onLink() && g.alias().isEmpty() && g.position() != GraphNote.Position.NONE) {
        target = lastNode;
      }
      if (!g.alias().isEmpty()) {
        noteAliases.add(g.alias());
      }
      Link link = null;
      String url = g.url();
      if (!url.isEmpty()) {
        link = new Link(url.startsWith("[[") && url.endsWith("]]") ? url.substring(2, url.length() - 2) : url);
      }
      count();
      notes.add(new Note(Note.Placement.valueOf(g.position().name()), target, g.onLink(), g.alias(), g.colour(), link,
          g.text(), sl));
    }

    private String noteTarget(String ref) {
      NB e = find(ref);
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
        NB base = find(ref.substring(0, k));
        if (base != null) {
          return base.id;
        }
      }
      return ref; // unknown name: nothing is created, the text is kept for a later stage
    }
  }
}
