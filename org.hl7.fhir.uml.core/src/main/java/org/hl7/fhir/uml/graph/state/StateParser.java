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
package org.hl7.fhir.uml.graph.state;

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
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.graph.ArrowSpec;
import org.hl7.fhir.uml.graph.GraphFail;
import org.hl7.fhir.uml.graph.GraphNote;
import org.hl7.fhir.uml.graph.LineCursor;
import org.hl7.fhir.uml.graph.NoteReader;
import org.hl7.fhir.uml.graph.SharedStatements;
import org.hl7.fhir.uml.graph.state.State.StateKind;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.source.LineSyntax;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.text.OpenIconic;

/**
 * Hand-written, line-oriented parser for state diagrams, following {@code docs/spec/state.md} (decision 0900). Input
 * is untrusted: nothing here throws, the first problem becomes one error {@link Issue} (decision D8) on the file and
 * line it is on, and no model is produced.
 *
 * <p>
 * The parser also decides whether the block is a state diagram at all: it is one when it has a {@code state}
 * declaration, a {@code [*]} pseudo state or a {@code [H]} / {@code [H*]} token (spec section 1); otherwise the result
 * is {@link StateParseResult.Outcome#NOT_STATE} and the caller tries another family.
 */
public final class StateParser {

  private static final String NAME_CHARS = "(?:[\\p{L}\\p{M}\\p{N}_$]++|\\.(?=[\\p{L}\\p{M}\\p{N}_$])"
      + "|-(?=[\\p{L}\\p{M}\\p{N}_$]))++";
  private static final Pattern NAME = Regex.compile(NAME_CHARS);
  private static final Pattern DECL = Regex.compile("^state(?=[\\s\"])\\s*+(.*)$", Pattern.CASE_INSENSITIVE);
  private static final Pattern DIVIDER = Regex.compile("^(-{2,}|\\|{2,})$");
  private static final Pattern DESCRIPTION_AT = Regex.compile("^(" + NAME_CHARS + "|\"[^\"]+\")\\s*+:\\s*+(.*)$");
  private static final Pattern HISTORY = Regex.compile("^\\[H(\\*)?\\]");
  private static final Set<String> SHARED_WORDS = Set.of("title", "header", "footer", "caption", "legend",
      "skinparam", "<style>", "sprite", "!theme", "hide", "show", "scale", "mainframe", "skin", "allowmixing",
      "allow_mixing", "left", "right", "center", "top");
  private static final Set<String> PINS = Set.of("inputpin", "outputpin", "expansioninput", "expansionoutput");

  private StateParser() {
  }

  /** Parses a preprocessed block. */
  public static StateParseResult parse(PreprocessResult pre, Limits limits) {
    return parse(pre.lines(), pre.block().file(), pre.pragmas(), limits);
  }

  /**
   * Parses preprocessed lines.
   *
   * @param lines       the lines with their origins
   * @param diagramFile the file the diagram is in (issues are reported against it)
   * @param pragmas     pragmas from the preprocessor, lower-case names
   * @param limits      size limits; {@link Limits#maxElements()} bounds states, transitions and notes
   */
  public static StateParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits) {
    return parse(lines, diagramFile, pragmas, limits, LayoutClock.NO_DEADLINE);
  }

  /**
   * Parses a preprocessed block until {@code deadline} ({@link System#nanoTime()} scale, read through
   * {@link LayoutClock}): the parse polls it at every statement and, once it has passed, ends with the error "The layout
   * time budget was exceeded" (decision 1416). The caller reads the deadline again and reports the block's budget error.
   */
  public static StateParseResult parse(PreprocessResult pre, Limits limits, long deadline) {
    String file = pre.block().file() == null ? "" : pre.block().file();
    try {
      return parse(pre.lines(), file, pre.pragmas(), limits, deadline);
    } catch (LayoutClock.Expired e) {
      return new StateParseResult(StateParseResult.Outcome.ERROR, Optional.empty(), List.of(Issue.error(file, 0, e.getMessage())));
    }
  }

  private static StateParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits, long deadline) {
    String file = diagramFile == null ? "" : diagramFile;
    // every line read, through the cursor and the shared statement readers too, polls the deadline (decision 1416)
    Run run = new Run(LayoutClock.polled(lines, deadline), pragmas, limits == null ? Limits.defaults() : limits);
    try {
      StateDiagram d = run.run();
      if (d == null) {
        return new StateParseResult(StateParseResult.Outcome.NOT_STATE, Optional.empty(), List.of());
      }
      return new StateParseResult(StateParseResult.Outcome.STATE, Optional.of(d), List.of());
    } catch (GraphFail f) {
      SourceLine at = f.at() != null ? f.at() : run.cur.current();
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, f.getMessage())
          : Issue.error(file, 0, f.getMessage());
      return new StateParseResult(StateParseResult.Outcome.ERROR, Optional.empty(), List.of(issue));
    } catch (LayoutClock.Expired e) {
      throw e;
    } catch (RuntimeException | StackOverflowError e) {
      SourceLine at = run.cur.current();
      String msg = "Internal error while reading the diagram";
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, msg) : Issue.error(file, 0, msg);
      return new StateParseResult(StateParseResult.Outcome.ERROR, Optional.empty(), List.of(issue));
    }
  }

  /** A state while it is being built. */
  private static final class SB {
    String id;
    String name;
    StateKind kind = StateKind.STATE;
    final List<String> stereotypes = new ArrayList<>();
    String colour = "";
    String url = "";
    final List<String> description = new ArrayList<>();
    String parent = "";
    boolean composite;
    int region;
    final StringBuilder dividers = new StringBuilder();
    boolean implicit = true;
    SourceLine source;

    State build() {
      // a pseudo state (start, end, choice, fork, history, port) that is given a body is an ordinary composite: the
      // drawing needs a title, which only a plain or SDL state has (round 2 fuzzing, decision 1347)
      StateKind k = composite && kind != StateKind.STATE && kind != StateKind.SDL ? StateKind.STATE : kind;
      return new State(id, name, k, stereotypes, colour, url, description, parent, composite, region,
          dividers.toString(), implicit, source);
    }
  }

  /** An open composite body. */
  private static final class Frame {
    final SB comp;

    Frame(SB comp) {
      this.comp = comp;
    }
  }

  /** An operand of a transition. */
  private record Op(char kind, String text, boolean deep, boolean history, int end) {
    static final char STAR = '*';
    static final char HIST = 'H';
    static final char NAMED = 'N';
  }

  private static final class Run {
    private final List<SourceLine> lines;
    private final Map<String, String> pragmas;
    private final Limits limits;
    final LineCursor cur;
    private final SharedStatements shared = new SharedStatements();
    private final Map<String, SB> states = new LinkedHashMap<>();
    private final List<Transition> transitions = new ArrayList<>();
    private final List<StateNote> notes = new ArrayList<>();
    private final Deque<Frame> frames = new ArrayDeque<>();
    /** The first segments of dotted names that a declaration or description line introduces anywhere. */
    private final Set<String> introduced = new HashSet<>();
    private SB openable;
    private int pseudo;
    private int elements;

    Run(List<SourceLine> lines, Map<String, String> pragmas, Limits limits) {
      this.lines = lines == null ? List.of() : lines;
      this.pragmas = pragmas == null ? Map.of() : pragmas;
      this.limits = limits;
      this.cur = new LineCursor(this.lines);
    }

    StateDiagram run() {
      if (!scan()) {
        return null;
      }
      while (cur.hasNext()) {
        SourceLine sl = cur.take();
        String t = sl.text().strip();
        if (t.isEmpty()) {
          continue;
        }
        statement(t, sl);
      }
      // an unclosed brace is tolerated, as the class parser does
      List<State> out = new ArrayList<>();
      for (SB b : states.values()) {
        out.add(b.build());
      }
      return new StateDiagram(out, transitions, notes, shared.directives(), shared.visibility(),
          shared.leftToRight(), pragmas);
    }

    /** Looks for state evidence and collects the dotted prefixes that declarations and descriptions introduce. */
    private boolean scan() {
      boolean evidence = false;
      String endsWith = null;
      for (SourceLine sl : lines) {
        String t = sl.text().strip();
        if (endsWith != null) {
          if (Regex.replaceAll(t.toLowerCase(Locale.ROOT), "\\s+", "").equals(endsWith)) {
            endsWith = null;
          }
          continue;
        }
        String lw = t.toLowerCase(Locale.ROOT);
        if (lw.equals("legend") || lw.startsWith("legend ")) {
          endsWith = "endlegend";
          continue;
        }
        if (NoteReader.startsNote(t) && !t.contains(":") && !Regex.matches(t, "(?i).*\"\\s+as\\s+.*")) {
          endsWith = "endnote";
          continue;
        }
        Matcher d = Regex.on(DECL, t);
        if (d.matches()) {
          evidence = true;
          Matcher n = Regex.on(NAME, d.group(1));
          if (n.lookingAt()) {
            addIntroduced(n.group());
          }
          continue;
        }
        if (t.contains("[*]") || hasHistoryArrow(t)) {
          evidence = true;
        }
        Matcher m = Regex.on(DESCRIPTION_AT, t);
        if (m.matches() && !SHARED_WORDS.contains(Regex.split(t.toLowerCase(Locale.ROOT), "[\\s:]")[0])) {
          addIntroduced(m.group(1));
        }
      }
      return evidence;
    }

    private static boolean hasHistoryArrow(String t) {
      if ((!t.contains("[H]") && !t.contains("[H*]")) || LineSyntax.firstLineEnd(t, 0) != t.length()) {
        return false;
      }
      return t.contains("->") || t.contains(".>") || t.contains("<-") || t.contains("<.");
    }

    private void addIntroduced(String name) {
      int dot = name.indexOf('.');
      if (dot > 0) {
        introduced.add(name.substring(0, dot));
      }
    }

    private void count() {
      if (frames.size() > limits.maxNestingDepth()) {
        throw new GraphFail("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", cur.current());
      }
      if (++elements > limits.maxElements()) {
        throw new GraphFail("The diagram has more than " + limits.maxElements() + " elements", cur.current());
      }
    }

    // ------------------------------------------------------------------------------------------------ dispatch

    private void statement(String t, SourceLine sl) {
      SB wasOpenable = openable;
      openable = null;
      if (t.equals("{") && wasOpenable != null) {
        count();
        frames.push(new Frame(wasOpenable));
        wasOpenable.composite = true;
        return;
      }
      if (t.equals("}")) {
        frames.poll(); // a closing brace with nothing open is ignored
        return;
      }
      if (Regex.on(DIVIDER, t).matches()) {
        Frame f = frames.peek();
        if (f == null) {
          throw GraphFail.syntax(sl);
        }
        f.comp.dividers.append(t.charAt(0) == '-' ? '-' : '|');
        regionOf.put(f.comp.id, f.comp.dividers.length());
        return;
      }
      String first = Regex.split(t.toLowerCase(Locale.ROOT), "[\\s:]", 2)[0];
      if (NoteReader.startsNote(t)) {
        GraphNote n = NoteReader.read(t, sl, cur);
        if (n == null) {
          throw GraphFail.syntax(sl);
        }
        note(n);
        return;
      }
      if (SHARED_WORDS.contains(first) && shared.accept(t, sl, cur)) {
        return;
      }
      Matcher d = Regex.on(DECL, t);
      if (d.matches()) {
        declaration(d.group(1).strip(), sl);
        return;
      }
      if (transition(t, sl)) {
        return;
      }
      if (description(t, sl)) {
        return;
      }
      throw GraphFail.syntax(sl);
    }

    /** The current region index of each composite that has been divided. */
    private final Map<String, Integer> regionOf = new LinkedHashMap<>();

    private String scope() {
      Frame f = frames.peek();
      return f == null ? "" : f.comp.id;
    }

    private int region() {
      Frame f = frames.peek();
      return f == null ? 0 : regionOf.getOrDefault(f.comp.id, 0);
    }

    // ------------------------------------------------------------------------------------------------ states

    private static String prefix(String id) {
      return id.isEmpty() ? "" : id + ".";
    }

    private SB lookup(String name) {
      for (Frame f : frames) {
        SB e = states.get(prefix(f.comp.id) + name);
        if (e != null) {
          return e;
        }
      }
      SB e = states.get(name);
      if (e != null) {
        return e;
      }
      String suffix = "." + name;
      for (Map.Entry<String, SB> en : states.entrySet()) {
        if (en.getKey().endsWith(suffix) && en.getValue().kind == StateKind.STATE) {
          return en.getValue();
        }
      }
      return null;
    }

    private SB add(String id, String name, String parent) {
      count();
      SB b = new SB();
      b.id = id;
      b.name = name;
      b.parent = parent;
      b.region = parent.isEmpty() ? 0 : regionOf.getOrDefault(parent, 0);
      b.source = cur.current();
      states.put(id, b);
      return b;
    }

    /** Creates {@code name}, which may be dotted (then the containers are made too), under the current scope. */
    private SB create(String name) {
      String parent = scope();
      if (name.indexOf('.') > 0) {
        String[] parts = Regex.split(name, "\\.");
        if (parts.length + frames.size() > limits.maxNestingDepth()) {
          throw new GraphFail("The diagram is nested too deeply (more than " + limits.maxNestingDepth()
              + " levels)", cur.current());
        }
        for (int k = 0; k < parts.length - 1; k++) {
          String id = prefix(parent) + parts[k];
          SB c = states.get(id);
          if (c == null) {
            c = add(id, parts[k], parent);
          }
          c.composite = true;
          parent = id;
        }
        name = parts[parts.length - 1];
      }
      String id = prefix(parent) + name;
      SB e = states.get(id);
      return e != null ? e : add(id, name, parent);
    }

    /** Finds or implies a state by its name in a transition or a description. */
    private SB reference(String name, boolean fromTransition) {
      SB e = lookup(name);
      if (e != null) {
        return e;
      }
      int dot = name.indexOf('.');
      if (dot > 0 && fromTransition && !introduced.contains(name.substring(0, dot))) {
        throw new GraphFail("Declare a dotted state under '" + name.substring(0, dot)
            + "' to reference '" + name + "'", cur.current());
      }
      return create(name);
    }

    private void declaration(String rest, SourceLine sl) {
      if (rest.isEmpty()) {
        throw GraphFail.syntax(sl);
      }
      int p;
      String text;
      boolean quoted = rest.charAt(0) == '"';
      if (quoted) {
        int q = rest.indexOf('"', 1);
        if (q < 0) {
          throw GraphFail.syntax(sl);
        }
        text = rest.substring(1, q);
        if (text.isEmpty()) {
          throw GraphFail.syntax(sl);
        }
        p = q + 1;
      } else {
        Matcher m = Regex.on(NAME, rest);
        if (!m.lookingAt()) {
          throw GraphFail.syntax(sl);
        }
        text = m.group();
        p = m.end();
      }
      String id = text;
      String display = null;
      List<String> stereos = new ArrayList<>();
      String colour = "";
      String url = "";
      String description = null;
      boolean open = false;
      while (true) {
        while (p < rest.length() && Character.isWhitespace(rest.charAt(p))) {
          p++;
        }
        if (p >= rest.length()) {
          break;
        }
        char c = rest.charAt(p);
        if (rest.regionMatches(true, p, "as", 0, 2) && p + 2 < rest.length()
            && Character.isWhitespace(rest.charAt(p + 2))) {
          p += 2;
          while (p < rest.length() && Character.isWhitespace(rest.charAt(p))) {
            p++;
          }
          if (p < rest.length() && rest.charAt(p) == '"') {
            int q = rest.indexOf('"', p + 1);
            if (q < 0 || q == p + 1) {
              throw GraphFail.syntax(sl);
            }
            display = rest.substring(p + 1, q);
            p = q + 1;
          } else {
            Matcher m = Regex.on(NAME, rest);
            m.region(p, rest.length());
            if (!m.lookingAt()) {
              throw GraphFail.syntax(sl);
            }
            display = text;
            id = m.group();
            p = m.end();
          }
        } else if (rest.startsWith("<<", p)) {
          int q = OpenIconic.indexOfClose(rest, p + 2);
          if (q < 0) {
            throw GraphFail.syntax(sl);
          }
          stereos.add(rest.substring(p + 2, q).strip());
          p = q + 2;
        } else if (c == '#') {
          int q = p;
          while (q < rest.length() && !Character.isWhitespace(rest.charAt(q))) {
            q++;
          }
          String tok = rest.substring(p, q);
          if (tok.length() > 1 && tok.endsWith("{")) {
            tok = tok.substring(0, tok.length() - 1);
            open = true;
          }
          colour = tok;
          p = q;
        } else if (rest.startsWith("[[", p)) {
          int q = rest.indexOf("]]", p + 2);
          if (q < 0) {
            throw GraphFail.syntax(sl);
          }
          url = rest.substring(p, q + 2);
          p = q + 2;
        } else if (c == '{') {
          open = true;
          p++;
        } else if (c == ':') {
          description = rest.substring(p + 1).strip();
          p = rest.length();
        } else {
          throw GraphFail.syntax(sl);
        }
      }
      StateKind kind = StateKind.STATE;
      for (String s : stereos) {
        String ls = s.toLowerCase(Locale.ROOT);
        if (PINS.contains(ls)) {
          throw GraphFail.syntax(sl);
        }
        StateKind k = kindOf(ls);
        if (k != StateKind.STATE) {
          kind = k;
        }
      }
      SB b = declared(id, display, quoted || display != null);
      b.implicit = false;
      b.kind = kind != StateKind.STATE ? kind : b.kind;
      b.stereotypes.addAll(stereos);
      if (!colour.isEmpty()) {
        b.colour = colour;
      }
      if (!url.isEmpty()) {
        b.url = url;
      }
      if (description != null) {
        b.description.add(description);
      }
      if (open) {
        b.composite = true;
        frames.push(new Frame(b));
      } else if (description == null) {
        openable = b;
      }
    }

    /**
     * The state a declaration names: an existing one in the current scope is reused, else it is created. A quoted
     * text or an alias is an id as written (not split at dots); a bare dotted name makes its containers too.
     */
    private SB declared(String id, String display, boolean literal) {
      String full = prefix(scope()) + id;
      SB b = states.get(full);
      if (b != null) {
        if (display != null) {
          b.name = display;
        }
        return b;
      }
      if (literal) {
        return add(full, display != null ? display : id, scope());
      }
      return create(id);
    }

    private static StateKind kindOf(String lowerStereotype) {
      return switch (lowerStereotype) {
        case "choice" -> StateKind.CHOICE;
        case "fork" -> StateKind.FORK;
        case "join" -> StateKind.JOIN;
        case "start" -> StateKind.START;
        case "end" -> StateKind.END;
        case "entrypoint" -> StateKind.ENTRY_POINT;
        case "exitpoint" -> StateKind.EXIT_POINT;
        case "history" -> StateKind.HISTORY;
        default -> lowerStereotype.startsWith("sdl") ? StateKind.SDL : StateKind.STATE;
      };
    }

    // ------------------------------------------------------------------------------------------------ transitions

    private static int skipWs(String t, int p) {
      while (p < t.length() && Character.isWhitespace(t.charAt(p))) {
        p++;
      }
      return p;
    }

    /** Reads an operand at {@code p}, or returns null. */
    private static Op operand(String t, int p) {
      if (p >= t.length()) {
        return null;
      }
      if (t.startsWith("[*]", p)) {
        return new Op(Op.STAR, "[*]", false, false, p + 3);
      }
      Matcher h = Regex.on(HISTORY, t.substring(p));
      if (h.find()) {
        return new Op(Op.HIST, h.group(), h.group(1) != null, true, p + h.end());
      }
      if (t.charAt(p) == '"') {
        int q = t.indexOf('"', p + 1);
        if (q <= p + 1) {
          return null;
        }
        return new Op(Op.NAMED, t.substring(p + 1, q), false, false, q + 1);
      }
      Matcher m = Regex.on(NAME, t);
      m.region(p, t.length());
      if (!m.lookingAt()) {
        return null;
      }
      int e = m.end();
      Matcher hs = Regex.on(HISTORY, t.substring(e));
      if (hs.find()) {
        return new Op(Op.NAMED, m.group(), hs.group(1) != null, true, e + hs.end());
      }
      return new Op(Op.NAMED, m.group(), false, false, e);
    }

    private boolean transition(String t, SourceLine sl) {
      Op left = operand(t, 0);
      if (left == null) {
        return false;
      }
      int p = skipWs(t, left.end());
      if (p >= t.length() || "-.<".indexOf(t.charAt(p)) < 0) {
        return false;
      }
      int bestEnd = -1;
      ArrowSpec arrow = null;
      int limit = Math.min(t.length(), p + 120);
      for (int e = p + 1; e <= limit; e++) {
        if (Character.isWhitespace(t.charAt(e - 1))) {
          break;
        }
        Optional<ArrowSpec> a = ArrowSpec.parse(t.substring(p, e));
        if (a.isPresent()) {
          bestEnd = e;
          arrow = a.get();
        }
      }
      if (arrow == null) {
        return false;
      }
      p = skipWs(t, bestEnd);
      Op right = operand(t, p);
      if (right == null) {
        throw GraphFail.syntax(sl);
      }
      int q = skipWs(t, right.end());
      String colour = "";
      if (q < t.length() && t.charAt(q) == '#') {
        int e = q;
        while (e < t.length() && !Character.isWhitespace(t.charAt(e)) && t.charAt(e) != ':') {
          e++;
        }
        colour = t.substring(q, e);
        q = skipWs(t, e);
      }
      String label = "";
      if (q < t.length()) {
        if (t.charAt(q) != ':') {
          throw GraphFail.syntax(sl);
        }
        label = t.substring(q + 1).strip();
      }
      Op src = arrow.reversed() ? right : left;
      Op dst = arrow.reversed() ? left : right;
      if (dst.kind() == Op.STAR && !colour.isEmpty() || right.kind() == Op.STAR && !colour.isEmpty()) {
        throw GraphFail.syntax(sl);
      }
      count();
      SB from = resolve(src, true);
      SB to = resolve(dst, false);
      transitions.add(new Transition(from.id, to.id, arrow, label, colour, scope(), sl));
      return true;
    }

    private SB resolve(Op op, boolean source) {
      switch (op.kind()) {
        case Op.STAR -> {
          String parent = scope();
          SB b = add((source ? "[*]start" : "[*]end") + (++pseudo) + (parent.isEmpty() ? "" : "@" + parent),
              source ? "start" : "end", parent);
          b.kind = source ? StateKind.START : StateKind.END;
          b.implicit = false;
          return b;
        }
        case Op.HIST -> {
          return history(scope(), op.deep());
        }
        default -> {
          SB e = reference(op.text(), true);
          return op.history() ? history(e.id, op.deep()) : e;
        }
      }
    }

    /** The history pseudo state of a composite (or of the top level), made on first use. */
    private SB history(String owner, boolean deep) {
      String id = prefix(owner) + (deep ? "[H*]" : "[H]");
      SB b = states.get(id);
      if (b == null) {
        b = add(id, deep ? "H*" : "H", owner);
        b.kind = deep ? StateKind.DEEP_HISTORY : StateKind.HISTORY;
        b.implicit = false;
        SB o = states.get(owner);
        if (o != null) {
          o.composite = true;
        }
      }
      return b;
    }

    private boolean description(String t, SourceLine sl) {
      Matcher m = Regex.on(DESCRIPTION_AT, t);
      if (!m.matches()) {
        return false;
      }
      String name = m.group(1);
      if (name.startsWith("\"")) {
        name = name.substring(1, name.length() - 1);
      }
      SB b = reference(name, false);
      b.description.add(m.group(2).strip());
      return true;
    }

    private void note(GraphNote n) {
      count();
      String target = "";
      int link = -1;
      if (n.onLink()) {
        link = transitions.size() - 1;
      } else if (!n.target().isEmpty()) {
        SB b = lookup(n.target());
        target = b == null ? "" : b.id;
      }
      notes.add(new StateNote(n, target, link, scope()));
    }
  }
}
