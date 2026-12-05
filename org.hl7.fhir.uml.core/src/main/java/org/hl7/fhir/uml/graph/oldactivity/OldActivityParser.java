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
package org.hl7.fhir.uml.graph.oldactivity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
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
import org.hl7.fhir.uml.graph.oldactivity.OldActivityDiagram.Kind;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityDiagram.Link;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityDiagram.Node;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityDiagram.Partition;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * Hand-written, line-oriented parser for legacy activity diagrams: the old syntax built on {@code (*)} start and end
 * tokens, quoted activity names, arrows, {@code if "cond" then}, partitions and synchronisation bars (spec
 * {@code docs/spec/activity-legacy.md}, decision 0901). Input is untrusted: nothing here throws, the first problem
 * becomes one error {@link Issue} on the file and line it is on, and no model is produced.
 *
 * <p>
 * The block is a legacy activity diagram when it uses {@code (*)} or {@code (*top)}, a synchronisation bar as an arrow
 * operand, {@code if "..." then}, or an arrow between quoted names that carries a hint, a style or a label (a plain
 * {@code "A" --> "B"} is left to the sequence parser); otherwise the result is
 * {@link OldActivityParseResult.Outcome#NOT_OLD_ACTIVITY}.
 */
public final class OldActivityParser {

  private static final Pattern START_TOKEN = Pattern.compile("^\\(\\*(top)?\\)", Pattern.CASE_INSENSITIVE);
  private static final Pattern BAR = Pattern.compile("^===(.+?)===");
  private static final Pattern BARE = Pattern.compile("[\\p{L}\\p{M}\\p{N}_$]+(?:[.-][\\p{L}\\p{M}\\p{N}_$]+)*");
  private static final Pattern IF = Pattern.compile("^if\\s+\"([^\"]*)\"(?:\\s+as\\s+([\\p{L}\\p{N}_$]+))?\\s+then$",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern ELSE = Pattern.compile("^else$", Pattern.CASE_INSENSITIVE);
  private static final Pattern ENDIF = Pattern.compile("^end\\s*if$", Pattern.CASE_INSENSITIVE);
  private static final Pattern PARTITION = Pattern.compile(
      "^partition\\s+(?:\"([^\"]*)\"|([^\\s{#\"]+))(?:\\s+(#[^\\s{]+))?\\s*\\{$", Pattern.CASE_INSENSITIVE);
  private static final Pattern DECLARATION = Pattern.compile("^\"[^\"]*\"\\s+as\\s+\\S+$");
  private static final Pattern ALIAS = Pattern.compile("^\\s+as\\s+([\\p{L}\\p{M}\\p{N}_$]+)");
  private static final java.util.Set<String> SHARED_WORDS = java.util.Set.of("title", "header", "footer", "caption",
      "legend", "skinparam", "<style>", "sprite", "!theme", "hide", "show", "scale", "mainframe", "skin", "left",
      "right", "center", "top");

  private OldActivityParser() {
  }

  /** Parses a preprocessed block. */
  public static OldActivityParseResult parse(PreprocessResult pre, Limits limits) {
    return parse(pre.lines(), pre.block().file(), pre.pragmas(), limits);
  }

  /**
   * Parses preprocessed lines.
   *
   * @param lines       the lines with their origins
   * @param diagramFile the file the diagram is in (issues are reported against it)
   * @param pragmas     pragmas from the preprocessor, lower-case names
   * @param limits      size limits; {@link Limits#maxElements()} bounds nodes, links and notes
   */
  public static OldActivityParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits) {
    return parse(lines, diagramFile, pragmas, limits, LayoutClock.NO_DEADLINE);
  }

  /**
   * Parses a preprocessed block until {@code deadline} ({@link System#nanoTime()} scale, read through
   * {@link LayoutClock}): the parse polls it at every statement and, once it has passed, ends with the error "The layout
   * time budget was exceeded" (decision 1416). The caller reads the deadline again and reports the block's budget error.
   */
  public static OldActivityParseResult parse(PreprocessResult pre, Limits limits, long deadline) {
    String file = pre.block().file() == null ? "" : pre.block().file();
    try {
      return parse(pre.lines(), file, pre.pragmas(), limits, deadline);
    } catch (LayoutClock.Expired e) {
      return new OldActivityParseResult(OldActivityParseResult.Outcome.ERROR, Optional.empty(), List.of(Issue.error(file, 0, e.getMessage())));
    }
  }

  private static OldActivityParseResult parse(List<SourceLine> lines, String diagramFile, Map<String, String> pragmas,
      Limits limits, long deadline) {
    String file = diagramFile == null ? "" : diagramFile;
    Run run = new Run(lines, pragmas, limits == null ? Limits.defaults() : limits);
    run.deadline = deadline;
    try {
      OldActivityDiagram d = run.run();
      if (d == null) {
        return new OldActivityParseResult(OldActivityParseResult.Outcome.NOT_OLD_ACTIVITY, Optional.empty(),
            List.of());
      }
      return new OldActivityParseResult(OldActivityParseResult.Outcome.OLD_ACTIVITY, Optional.of(d), List.of());
    } catch (GraphFail f) {
      SourceLine at = f.at() != null ? f.at() : run.cur.current();
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, f.getMessage())
          : Issue.error(file, 0, f.getMessage());
      return new OldActivityParseResult(OldActivityParseResult.Outcome.ERROR, Optional.empty(), List.of(issue));
    } catch (LayoutClock.Expired e) {
      throw e;
    } catch (RuntimeException | StackOverflowError e) {
      SourceLine at = run.cur.current();
      String msg = "Internal error while reading the diagram";
      Issue issue = at != null ? at.report(Issue.Severity.ERROR, file, msg) : Issue.error(file, 0, msg);
      return new OldActivityParseResult(OldActivityParseResult.Outcome.ERROR, Optional.empty(), List.of(issue));
    }
  }

  // ------------------------------------------------------------------------------------------------ statements

  /** What a link statement is made of. */
  private record Parsed(Op left, ArrowSpec arrow, String label, Op right, String colour) {
  }

  /** An operand: {@code (*)}, a quoted text (maybe with an alias and a colour), a bare word, or a bar. */
  private record Op(char kind, String text, String alias, String colour, boolean top, int end) {
    static final char TOKEN = '*';
    static final char QUOTED = 'Q';
    static final char BARE = 'W';
    static final char BAR = '=';
  }

  private static int skipWs(String t, int p) {
    while (p < t.length() && Character.isWhitespace(t.charAt(p))) {
      p++;
    }
    return p;
  }

  private static Op operand(String t, int p) {
    if (p >= t.length()) {
      return null;
    }
    Matcher tok = START_TOKEN.matcher(t.substring(p));
    if (tok.find()) {
      return new Op(Op.TOKEN, "(*)", "", "", tok.group(1) != null, p + tok.end());
    }
    Matcher bar = BAR.matcher(t.substring(p));
    if (bar.find()) {
      return new Op(Op.BAR, bar.group(1), "", "", false, p + bar.end());
    }
    if (t.charAt(p) == '"') {
      int q = t.indexOf('"', p + 1);
      if (q < 0) {
        return null;
      }
      String text = t.substring(p + 1, q);
      int e = q + 1;
      String alias = "";
      Matcher a = ALIAS.matcher(t.substring(e));
      if (a.find()) {
        alias = a.group(1);
        e += a.end();
      }
      return new Op(Op.QUOTED, text, alias, "", false, e);
    }
    Matcher m = BARE.matcher(t);
    m.region(p, t.length());
    if (!m.lookingAt()) {
      return null;
    }
    return new Op(Op.BARE, m.group(), "", "", false, m.end());
  }

  /**
   * Splits a statement into {@code [left] arrow [[label]] right [#colour]}; null when it is not one.
   *
   * @throws GraphFail when the statement starts like a link but is malformed
   */
  private static Parsed split(String t, SourceLine sl) {
    char c = t.isEmpty() ? ' ' : t.charAt(0);
    Op left = null;
    int p = 0;
    if ("-.<".indexOf(c) < 0) {
      left = operand(t, 0);
      if (left == null) {
        return null;
      }
      p = skipWs(t, left.end());
      if (p >= t.length() || "-.<".indexOf(t.charAt(p)) < 0) {
        return null;
      }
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
      return null;
    }
    p = skipWs(t, bestEnd);
    String label = "";
    if (p < t.length() && t.charAt(p) == '[') {
      int q = t.indexOf(']', p + 1);
      if (q < 0) {
        throw GraphFail.syntax(sl);
      }
      label = t.substring(p + 1, q);
      p = skipWs(t, q + 1);
    }
    Op right = operand(t, p);
    if (right == null) {
      throw GraphFail.syntax(sl);
    }
    int q = skipWs(t, right.end());
    String colour = "";
    if (q < t.length() && t.charAt(q) == '#') {
      int e = q;
      while (e < t.length() && !Character.isWhitespace(t.charAt(e))) {
        e++;
      }
      colour = t.substring(q, e);
      q = skipWs(t, e);
    }
    if (q < t.length()) {
      throw GraphFail.syntax(sl);
    }
    return new Parsed(left, arrow, label, right, colour);
  }

  // ------------------------------------------------------------------------------------------------ the run

  /** An open {@code if}. */
  private static final class IfFrame {
    final String decision;
    List<String> thenEnds = List.of();
    boolean hasElse;

    IfFrame(String decision) {
      this.decision = decision;
    }
  }

  private static final class Run {
    private final List<SourceLine> lines;
    private final Map<String, String> pragmas;
    private final Limits limits;
    final LineCursor cur;
    /** The end of the parse ({@link System#nanoTime()} scale), or {@link LayoutClock#NO_DEADLINE}. */
    long deadline = LayoutClock.NO_DEADLINE;
    private final SharedStatements shared = new SharedStatements();
    private final Map<String, Node> nodes = new LinkedHashMap<>();
    private final Map<String, String> aliases = new HashMap<>();
    private final List<Link> links = new ArrayList<>();
    private final Map<String, Partition> partitions = new LinkedHashMap<>();
    private final List<OldActivityDiagram.Note> notes = new ArrayList<>();
    private final Deque<String> partitionStack = new ArrayDeque<>();
    private final Deque<IfFrame> ifs = new ArrayDeque<>();
    /** The nodes an arrow without a source continues from. */
    private List<String> open = new ArrayList<>();
    /** True right after an {@code endif}: the ends it left open are not carried into an enclosing branch end. */
    private boolean justClosed;
    private String last = "";
    private int decisions;
    /** A {@code "Text" as alias} line of its own, which this syntax does not have. */
    private SourceLine declaration;
    private int elements;

    Run(List<SourceLine> lines, Map<String, String> pragmas, Limits limits) {
      this.lines = lines == null ? List.of() : lines;
      this.pragmas = pragmas == null ? Map.of() : pragmas;
      this.limits = limits;
      this.cur = new LineCursor(this.lines);
    }

    OldActivityDiagram run() {
      if (!evidence()) {
        return null;
      }
      while (cur.hasNext()) {
        LayoutClock.check(deadline);
        SourceLine sl = cur.take();
        String t = sl.text().strip();
        if (t.isEmpty()) {
          continue;
        }
        statement(t, sl);
      }
      if (declaration != null) {
        throw GraphFail.syntax(declaration);
      }
      // unclosed if and partition are tolerated, as the oracle does (corpus: an if with no endif)
      return new OldActivityDiagram(new ArrayList<>(nodes.values()), links, new ArrayList<>(partitions.values()),
          notes, shared.directives(), shared.visibility(), shared.leftToRight(), pragmas);
    }

    /** True when some statement is legacy activity syntax that no other family has. */
    private boolean evidence() {
      String endsWith = null;
      for (SourceLine sl : lines) {
        LayoutClock.check(deadline);
        String t = sl.text().strip();
        if (endsWith != null) {
          if (t.toLowerCase(Locale.ROOT).replaceAll("\\s+", "").equals(endsWith)) {
            endsWith = null;
          }
          continue;
        }
        String lw = t.toLowerCase(Locale.ROOT);
        if (lw.equals("legend") || lw.startsWith("legend ")) {
          endsWith = "endlegend";
          continue;
        }
        if (NoteReader.startsNote(t) && !t.contains(":") && !t.matches("(?i).*\"\\s+as\\s+.*")) {
          endsWith = "endnote";
          continue;
        }
        if (IF.matcher(t).matches() || t.contains("(*)") || lw.contains("(*top)")) {
          return true;
        }
        try {
          Parsed p = split(t, sl);
          if (p == null) {
            continue;
          }
          if (p.left() != null && p.left().kind() == Op.BAR || p.right().kind() == Op.BAR) {
            return true;
          }
          boolean quotedBoth = p.left() != null && p.left().kind() == Op.QUOTED && p.right().kind() == Op.QUOTED;
          ArrowSpec a = p.arrow();
          if (quotedBoth && (a.hint().isPresent() || !a.style().isEmpty() || !p.label().isEmpty())) {
            return true;
          }
        } catch (GraphFail e) {
          // not a link after all, or a malformed one: the run reports it if it claims the block
        }
      }
      return false;
    }

    private void count() {
      if (Math.max(partitionStack.size(), ifs.size()) > limits.maxNestingDepth()) {
        throw new GraphFail("The diagram is nested too deeply (more than " + limits.maxNestingDepth() + " levels)", cur.current());
      }
      if (++elements > limits.maxElements()) {
        throw new GraphFail("The diagram has more than " + limits.maxElements() + " elements", cur.current());
      }
    }

    private String partition() {
      return partitionStack.isEmpty() ? "" : partitionStack.peek();
    }

    private void statement(String t, SourceLine sl) {
      if (declaration != null) {
        // the oracle read the declaration as a component diagram's statement and fails on what follows
        throw GraphFail.syntax(sl);
      }
      if (t.equals("}")) {
        if (!partitionStack.isEmpty()) {
          partitionStack.pop();
        }
        return;
      }
      String first = t.toLowerCase(Locale.ROOT).split("[\\s:]", 2)[0];
      if (NoteReader.startsNote(t)) {
        GraphNote n = NoteReader.read(t, sl, cur);
        if (n == null) {
          throw GraphFail.syntax(sl);
        }
        count();
        String target = n.target().isEmpty() ? last : aliases.getOrDefault(n.target(), n.target());
        if (!target.isEmpty() && !nodes.containsKey(target)) {
          target = last;
        }
        notes.add(new OldActivityDiagram.Note(n, target));
        return;
      }
      if (SHARED_WORDS.contains(first) && shared.accept(t, sl, cur)) {
        return;
      }
      Matcher m = PARTITION.matcher(t);
      if (m.matches()) {
        partitionStart(m);
        return;
      }
      m = IF.matcher(t);
      if (m.matches()) {
        decision(m.group(1), m.group(2), sl);
        return;
      }
      if (ELSE.matcher(t).matches()) {
        IfFrame f = ifs.peek();
        if (f == null || f.hasElse) {
          throw GraphFail.syntax(sl);
        }
        f.hasElse = true;
        f.thenEnds = justClosed ? new ArrayList<>() : open;
        justClosed = false;
        open = new ArrayList<>(List.of(f.decision));
        return;
      }
      if (ENDIF.matcher(t).matches()) {
        IfFrame f = ifs.poll();
        if (f == null) {
          throw GraphFail.syntax(sl);
        }
        List<String> ends = new ArrayList<>(f.hasElse ? f.thenEnds : List.of());
        // a branch that ends in a closed nested if has no open end (probe ACO-02/e)
        for (String o : justClosed ? List.<String>of() : open) {
          if (!ends.contains(o)) {
            ends.add(o);
          }
        }
        justClosed = true;
        // a decision that is still the only open end has no branch that continues: keep it
        open = ends;
        return;
      }
      Parsed p = split(t, sl);
      if (p == null) {
        if (DECLARATION.matcher(t).matches()) {
          declaration = sl;
          return;
        }
        throw GraphFail.syntax(sl);
      }
      link(p, sl);
    }

    private void partitionStart(Matcher m) {
      String name = m.group(1) != null ? m.group(1) : m.group(2);
      String parent = partition();
      String id = parent.isEmpty() ? name : parent + "." + name;
      count();
      if (!partitions.containsKey(id)) {
        partitions.put(id, new Partition(id, name, m.group(3) == null ? "" : m.group(3), parent, cur.current()));
      }
      partitionStack.push(id);
    }

    private void decision(String text, String alias, SourceLine sl) {
      count();
      justClosed = false;
      String id = alias != null ? alias : "if" + (++decisions);
      Node n = new Node(id, text, Kind.DECISION, "", partition(), false, sl);
      nodes.put(id, n);
      for (String from : open) {
        links.add(new Link(from, id, ArrowSpec.parse("-->").orElseThrow(), "", true, sl));
      }
      ifs.push(new IfFrame(id));
      open = new ArrayList<>(List.of(id));
      last = id;
    }

    private void link(Parsed p, SourceLine sl) {
      count();
      justClosed = false;
      boolean reversed = p.arrow().reversed();
      Op srcOp = reversed ? p.right() : p.left();
      Op dstOp = reversed ? p.left() : p.right();
      if (dstOp == null) {
        throw GraphFail.syntax(sl);
      }
      List<String> froms;
      if (srcOp == null) {
        if (open.isEmpty()) {
          throw GraphFail.syntax(sl);
        }
        froms = new ArrayList<>(open);
      } else {
        froms = List.of(node(srcOp, true, "", sl).id());
      }
      Node to = node(dstOp, false, reversed ? "" : p.colour(), sl);
      for (String from : froms) {
        links.add(new Link(from, to.id(), p.arrow(), p.label(), false, sl));
      }
      open = to.kind() == Kind.END ? new ArrayList<>() : new ArrayList<>(List.of(to.id()));
      last = to.id();
    }

    /** Finds or makes the node an operand names. */
    private Node node(Op op, boolean source, String colour, SourceLine sl) {
      switch (op.kind()) {
        case Op.TOKEN -> {
          String part = partition();
          String id = (part.isEmpty() ? "" : part + ".") + (source ? "start" : "end");
          Node n = nodes.get(id);
          if (n == null) {
            n = new Node(id, "", source ? Kind.START : Kind.END, "", part, op.top(), sl);
            nodes.put(id, n);
          }
          return n;
        }
        case Op.BAR -> {
          Node n = nodes.get(op.text());
          if (n == null) {
            n = new Node(op.text(), "", Kind.BAR, "", partition(), false, sl);
            nodes.put(op.text(), n);
          }
          return n;
        }
        default -> {
          String key = op.kind() == Op.QUOTED
              ? (op.alias().isEmpty() ? op.text() : op.alias())
              : aliases.getOrDefault(op.text(), op.text());
          if (op.kind() == Op.QUOTED && !op.alias().isEmpty()) {
            aliases.put(op.alias(), op.alias());
            aliases.put(op.text(), op.alias());
          }
          if (op.kind() == Op.QUOTED && op.alias().isEmpty() && aliases.containsKey(op.text())) {
            key = aliases.get(op.text());
          }
          Node n = nodes.get(key);
          if (n == null) {
            n = new Node(key, op.text(), Kind.ACTIVITY, colour, partition(), false, sl);
            nodes.put(key, n);
          } else if (!colour.isEmpty() && n.colour().isEmpty()) {
            n = new Node(n.id(), n.text(), n.kind(), colour, n.partition(), n.top(), n.source());
            nodes.put(key, n);
          }
          return n;
        }
      }
    }
  }
}
