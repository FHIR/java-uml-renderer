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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.graph.ArrowSpec;
import org.hl7.fhir.uml.graph.GraphDraw;
import org.hl7.fhir.uml.graph.GraphLook;
import org.hl7.fhir.uml.graph.GraphNote;
import org.hl7.fhir.uml.graph.NoteShape;
import org.hl7.fhir.uml.layout.Box;
import org.hl7.fhir.uml.layout.ClusterSpec;
import org.hl7.fhir.uml.layout.Coord;
import org.hl7.fhir.uml.layout.Direction;
import org.hl7.fhir.uml.layout.EdgeRoute;
import org.hl7.fhir.uml.layout.EdgeSpec;
import org.hl7.fhir.uml.layout.Hint;
import org.hl7.fhir.uml.layout.LayeredLayoutEngine;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.LayoutGraph;
import org.hl7.fhir.uml.layout.LayoutOptions;
import org.hl7.fhir.uml.layout.LayoutResult;
import org.hl7.fhir.uml.layout.NodeShape;
import org.hl7.fhir.uml.layout.NodeSpec;
import org.hl7.fhir.uml.layout.NoteSpec;
import org.hl7.fhir.uml.layout.Side;
import org.hl7.fhir.uml.layout.Size;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * One state diagram turned into a drawing (decision 0910). The oracle lays a state with a body out as a node whose
 * content was laid out on its own, unless a transition crosses its border (then it is a cluster of the outer graph);
 * the containers a dotted name introduces are always clusters. The scene does the same. Numbers, DOM order and
 * markers follow the oracle (state.md, oracle-svg-structure.md).
 */
final class StateScene {

  private final StateDiagram d;
  private final GraphLook look;
  private final TextMeasurer m;
  private final Limits limits;
  /** The block's absolute deadline ({@link System#nanoTime()} scale, read through {@link LayoutClock}). */
  private final long deadline;
  private int tick;
  private final List<String> problems = new ArrayList<>();
  private final boolean ltr;

  private final Map<String, State> byId = new LinkedHashMap<>();
  private final Map<String, String> canonical = new HashMap<>();
  private final Map<String, StateBox> boxes = new LinkedHashMap<>();
  private final Map<String, Integer> num = new HashMap<>();
  private final Map<Integer, Integer> noteName = new HashMap<>();
  private final Map<Integer, NoteBox> notes = new LinkedHashMap<>();
  private final Set<String> composites = new HashSet<>();
  private final Set<String> clusters = new HashSet<>();
  private final Set<String> groups = new HashSet<>();
  private final List<Transition> transitions = new ArrayList<>();
  private final Set<String> linkedStates = new HashSet<>();
  private final List<Integer> transitionOrder = new ArrayList<>();

  StateScene(StateDiagram d, GraphLook look, TextMeasurer m, Limits limits, long deadline) {
    this.deadline = deadline;
    this.d = d;
    this.look = look;
    this.m = m;
    this.limits = limits;
    this.ltr = d.leftToRight();
    // one start and one end disc per container and region (probe STA-02/b)
    Map<String, String> first = new HashMap<>();
    for (State s : d.states()) {
      byId.put(s.id(), s);
      if (s.kind() == State.StateKind.START || s.kind() == State.StateKind.END) {
        if (s.id().startsWith("[*]")) {
          String key = s.kind() + "|" + s.parent() + "|" + Math.max(0, s.region());
          canonical.put(s.id(), first.computeIfAbsent(key, k -> s.id()));
        }
      }
    }
    for (Transition t : d.transitions()) {
      transitions.add(new Transition(canon(t.from()), canon(t.to()), t.arrow(), t.label(), t.colour(), t.parent(),
          t.source()));
      linkedStates.add(canon(t.from()));
      linkedStates.add(canon(t.to()));
    }
  }

  private String canon(String id) {
    return canonical.getOrDefault(id, id);
  }

  List<Issue> issues(String file) {
    List<Issue> out = new ArrayList<>();
    for (String p : problems) {
      out.add(Issue.warning(file, 0, p));
    }
    return out;
  }

  /** A measured note. */
  private final class NoteBox {
    final StateNote sn;
    final TextLayout text;
    final double width;
    final double height;

    NoteBox(StateNote sn) {
      this.sn = sn;
      this.text = TextBlockLayout.layout(CreoleParser.parse(String.join("\n", sn.note().text())), m,
          org.hl7.fhir.uml.text.LayoutOptions.of(look.noteFont(), Align.LEFT));
      this.width = text.width() + 21;
      this.height = text.height() + 10;
    }

    List<Element> draw(Box b, Box target, boolean floating) {
      List<Element> out = new ArrayList<>();
      Paint fill = look.noteFill(sn.note().colour());
      Stroke st = look.noteStroke();
      out.add(new PathShape(NoteShape.outline(b, target), fill, st));
      Stroke fs = floating ? Stroke.of(st.paint(), 1) : st;
      out.add(new PathShape(NoteShape.fold(b), fill, fs));
      out.addAll(TextDrawing.draw(text, b.x() + 6, b.y() + 5, look.noteFontColour(), m));
      return out;
    }
  }

  // ------------------------------------------------------------------ numbering

  private record Event(int pass, double line, int kind, int seq, String key) {}

  private static int line(org.hl7.fhir.uml.source.SourceLine sl) {
    return sl == null ? Integer.MAX_VALUE : sl.line();
  }

  private static int sourceLine(org.hl7.fhir.uml.source.SourceLine sl) {
    return sl == null ? 0 : Math.max(0, sl.line() - 1);
  }

  /**
   * The oracle creates the entities of {@code state} declarations (and the region groups a divider opens) first, in
   * source order. Links and their implicit ends come next, with an up or left link taking two numbers. Attached
   * notes follow the transitions, while a note on a link is part of the link itself (STA-10/k, STA-11).
   */
  private void number() {
    List<Event> ev = new ArrayList<>();
    int seq = 0;
    for (State s : d.states()) {
      checkTime();
      if (canonical.containsKey(s.id()) && !canonical.get(s.id()).equals(s.id())) {
        continue;
      }
      boolean pseudo = s.kind() == State.StateKind.START || s.kind() == State.StateKind.END
          || s.kind() == State.StateKind.HISTORY || s.kind() == State.StateKind.DEEP_HISTORY;
      boolean declared = !s.implicit() && (!pseudo || !s.stereotypes().isEmpty());
      double lineAt = line(s.source());
      if (s.implicit() && composites.contains(s.id()) && !groups.contains(s.id())) {
        // the containers of a dotted name come with the leaf, innermost first (probes STA-01/d, STA-01/q)
        for (State leaf : d.states()) {
          if (!leaf.implicit() && leaf.id().startsWith(s.id() + ".")) {
            declared = true;
            lineAt = line(leaf.source()) + 0.001 * (count(leaf.id()) - count(s.id()));
            break;
          }
        }
      }
      ev.add(new Event(declared ? 1 : 2, lineAt, 0, seq++, "s:" + s.id()));
      if (composites.contains(s.id())) {
        for (int k = 1; k <= s.dividers().length(); k++) {
          checkTime();
          double at = Double.NaN;
          double last = line(s.source());
          for (State c : d.states()) {
            if (c.parent().equals(s.id()) && c.source() != null) {
              last = Math.max(last, c.source().line());
              if (c.region() >= k && Double.isNaN(at)) {
                at = c.source().line() - 0.5;
              }
            }
          }
          ev.add(new Event(1, Double.isNaN(at) ? last + 0.5 : at, 0, seq++, "d:" + s.id() + ":" + k));
        }
      }
    }
    for (int i = 0; i < transitions.size(); i++) {
      ev.add(new Event(2, line(transitions.get(i).source()), 1, seq++, "t:" + i));
    }
    for (int i = 0; i < d.notes().size(); i++) {
      StateNote note = d.notes().get(i);
      if (!note.note().onLink()) {
        int pass = note.targetId().isEmpty() ? 2 : 3;
        ev.add(new Event(pass, line(note.note().source()), 2, seq++, "n:" + i));
      }
    }
    ev.sort((a, b) -> a.pass() != b.pass() ? Integer.compare(a.pass(), b.pass())
        : a.line() != b.line() ? Double.compare(a.line(), b.line())
            : a.kind() != b.kind() ? Integer.compare(a.kind(), b.kind()) : Integer.compare(a.seq(), b.seq()));
    int n = 1;
    for (Event e : ev) {
      if (e.key().startsWith("n:")) {
        int idx = Integer.parseInt(e.key().substring(2));
        StateNote sn = d.notes().get(idx);
        if (sn.note().alias().isEmpty()) {
          noteName.put(idx, n++);
        }
        num.put(e.key(), n++);
        if (!sn.targetId().isEmpty()) {
          n++;
        }
      } else if (e.key().startsWith("t:")) {
        if (inverted(transitions.get(Integer.parseInt(e.key().substring(2))))) {
          n++;
        }
        num.put(e.key(), n++);
      } else {
        num.put(e.key(), n++);
      }
    }
    for (Map.Entry<String, String> en : canonical.entrySet()) {
      num.put("s:" + en.getKey(), num.get("s:" + en.getValue()));
    }
  }

  private static int count(String id) {
    int n = 0;
    for (int i = 0; i < id.length(); i++) {
      if (id.charAt(i) == '.') {
        n++;
      }
    }
    return n;
  }

  /** The direction the transition asks for: the written hint, or left for a reversed arrow (probe STA-03/h). */
  private static ArrowSpec.Hint effectiveHint(Transition t) {
    var h = t.arrow().hint();
    if (h.isPresent()) {
      return h.get();
    }
    return t.arrow().reversed() ? ArrowSpec.Hint.LEFT : null;
  }

  private static boolean inverted(Transition t) {
    ArrowSpec.Hint h = effectiveHint(t);
    return h == ArrowSpec.Hint.UP || h == ArrowSpec.Hint.LEFT;
  }

  // ------------------------------------------------------------------ structure

  private boolean inside(String id, String container) {
    State s = byId.get(id);
    while (s != null && !s.parent().isEmpty()) {
      if (s.parent().equals(container)) {
        return true;
      }
      s = byId.get(s.parent());
    }
    return false;
  }

  private void classify() {
    Set<String> parents = new HashSet<>();
    for (State s : d.states()) {
      if (!s.parent().isEmpty()) {
        parents.add(s.parent());
      }
    }
    for (State s : d.states()) {
      if (s.composite() && parents.contains(s.id())) {
        composites.add(s.id());
      }
    }
    for (String c : composites) {
      checkTime();
      State cs = byId.get(c);
      boolean cluster = false;
      if (cs.implicit()) {
        for (State s : d.states()) {
          if (!s.implicit() && s.id().startsWith(c + ".") && (composites.contains(s.id()) || s.composite())) {
            cluster = true;
            groups.add(c);
          }
        }
      }
      for (State s : d.states()) {
        if ((s.kind() == State.StateKind.ENTRY_POINT || s.kind() == State.StateKind.EXIT_POINT)
            && s.parent().equals(c)) {
          cluster = true;
        }
      }
      for (Transition t : transitions) {
        if (inside(t.from(), c) != inside(t.to(), c)) {
          cluster = true;
        }
      }
      if (cluster) {
        clusters.add(c);
      }
    }
    // An implicit container inside a cluster is itself a group-type cluster (corpus servicerequeststatus).
    for (State s : d.states()) {
      if (s.implicit() && composites.contains(s.id()) && !groups.contains(s.id())) {
        String p = s.parent();
        while (!p.isEmpty() && !(clusters.contains(p) && (!byId.get(p).implicit() || groups.contains(p)))) {
          p = byId.get(p) == null ? "" : byId.get(p).parent();
        }
        if (!p.isEmpty()) {
          clusters.add(s.id());
          groups.add(s.id());
        }
      }
    }
  }

  /** The nearest enclosing composite that is laid out on its own, or empty. */
  private String owner(State s) {
    String p = s.parent();
    while (!p.isEmpty()) {
      if (composites.contains(p) && !clusters.contains(p)) {
        return p;
      }
      State ps = byId.get(p);
      p = ps == null ? "" : ps.parent();
    }
    return "";
  }

  private String owner(String id) {
    State s = byId.get(id);
    return s == null ? "" : owner(s);
  }

  /** The region of {@code s} inside the container: that of its ancestor which is a direct child of it. */
  private int regionIn(State s, String container) {
    State x = s;
    while (x != null && !x.parent().equals(container)) {
      x = byId.get(x.parent());
    }
    return x == null ? 0 : Math.max(0, x.region());
  }

  // ------------------------------------------------------------------ building

  /** Stops the scene once the deadline has passed; the clock is read every few calls. */
  private void checkTime() {
    if ((++tick & 15) == 0) {
      LayoutClock.check(deadline);
    }
  }

  Body build() {
    // nothing is measured once the deadline has passed (decision 1416)
    LayoutClock.check(deadline);
    classify();
    number();
    boolean hide = d.hideEmptyDescription();
    for (State s : d.states()) {
      checkTime();
      boxes.put(s.id(), new StateBox(withUrl(s), composites.contains(s.id()), groups.contains(s.id()), look, m, ltr, hide));
    }
    for (int i = 0; i < d.notes().size(); i++) {
      notes.put(i, new NoteBox(d.notes().get(i)));
    }
    Level top = level("");
    Region r = top.regions.get(0);
    List<Element> out = new ArrayList<>(drawLevel(top, 0, 0));
    double w = Math.max(1, r.lr.width());
    double h = Math.max(1, r.lr.height());
    // a vertical link through a composite's border widens the written canvas by 5 that the scale statement does not
    // see (spec scale 3.3: the canvas is floor(X) + 6, X is unchanged)
    return new Body(out, w + (crossesBorderVertically() ? BORDER_LINK_CANVAS : 0), h,
        Math.max(1, r.lr.exactWidth()), Math.max(1, r.lr.exactHeight()));
  }

  /** The extra canvas width of a link through a composite's top or bottom border (spec scale 3.3, decision 1356). */
  private static final double BORDER_LINK_CANVAS = 5;

  /**
   * Whether a link joins a state inside a composite to one outside it, leaving or entering through the top or bottom
   * of the composite: a transition across a composite's border that is drawn vertically (no side hint in a diagram that
   * runs top to bottom, a side hint in one that runs left to right). The composite itself as an end does not count (COM-09 st-to-cluster), nor does a link
   * between two inner states (st-inner-link). Which geometries the oracle takes is only known from the probes.
   */
  private boolean crossesBorderVertically() {
    for (Transition t : transitions) {
      // the extra 5 follows the DRAWN direction: a link is vertical when it has no side hint in a top to bottom diagram,
      // or has one in a left to right diagram, where -r-> / -l-> turn the link vertical and -d-> flat (spec scale 11)
      boolean sideHint = t.arrow().hint().filter(h -> h == ArrowSpec.Hint.LEFT || h == ArrowSpec.Hint.RIGHT).isPresent();
      if (t.arrow().hidden() || sideHint != ltr) {
        continue;
      }
      // a cluster that holds one end and not the other, neither end being the cluster: one walk up each end's
      // parents instead of a test per cluster (decision 1367)
      Set<String> af = ancestors(t.from());
      Set<String> at = ancestors(t.to());
      for (String c : af) {
        if (!c.equals(t.to()) && clusters.contains(c) && !at.contains(c)) {
          return true;
        }
      }
      for (String c : at) {
        if (!c.equals(t.from()) && clusters.contains(c) && !af.contains(c)) {
          return true;
        }
      }
    }
    return false;
  }

  /** The states that hold {@code id}, nearest first, as {@link #inside} walks them. */
  private Set<String> ancestors(String id) {
    Set<String> out = new java.util.LinkedHashSet<>();
    State s = byId.get(id);
    while (s != null && !s.parent().isEmpty() && out.add(s.parent())) {
      s = byId.get(s.parent());
    }
    return out;
  }

  /** A state inside a state with a link is linked to the same target (probe STA-04/o). */
  private State withUrl(State s) {
    if (!s.url().isEmpty() || s.parent().isEmpty()) {
      return s;
    }
    State p = byId.get(s.parent());
    while (p != null && p.url().isEmpty()) {
      p = p.parent().isEmpty() ? null : byId.get(p.parent());
    }
    if (p == null || s.kind() != State.StateKind.STATE) {
      return s;
    }
    return new State(s.id(), s.name(), s.kind(), s.stereotypes(), s.colour(), p.url(), s.description(), s.parent(),
        s.composite(), s.region(), s.dividers(), s.implicit(), s.source());
  }

  private LayoutOptions options(boolean topLevel) {
    LayoutOptions opt = LayoutOptions.defaults().forStateDiagram(topLevel).withLabelledRankGaps().withDirection(ltr ? Direction.LEFT_TO_RIGHT
        : Direction.TOP_TO_BOTTOM).withUnlinkedRanked(true).withLongestPair(true);
    double nodesep = look.resolver().number("nodesep", Selector.NONE).orElse(-1);
    if (nodesep >= 1) {
      opt = opt.withNodeSep(nodesep);
    }
    double ranksep = look.resolver().number("ranksep", Selector.NONE).orElse(-1);
    if (ranksep >= 1) {
      opt = opt.withRankSep(ranksep);
    }
    if (limits != null) {
      opt = opt.withBudget(LayoutClock.left(deadline));
    }
    return opt;
  }

  /** A link label: Creole with hex-only background tags (spec/state.md §9a). */
  private TextLayout labelText(String text) {
    return TextBlockLayout.layout(CreoleParser.parseLabelWithHexBackgrounds(text.replace("\\n", "\n")), m,
        org.hl7.fhir.uml.text.LayoutOptions.of(look.arrowFont(13), Align.CENTER));
  }

  private static Hint hint(Transition t) {
    ArrowSpec.Hint h = effectiveHint(t);
    if (h == null) {
      return Hint.NONE;
    }
    return switch (h) {
      case UP -> Hint.UP;
      case DOWN -> Hint.DOWN;
      case LEFT -> Hint.LEFT;
      case RIGHT -> Hint.RIGHT;
    };
  }

  private EdgeSpec edge(int i, Transition t, String from, String to, NoteBox linkNote) {
    ArrowSpec a0 = t.arrow();
    Size label = null;
    if (!t.label().isEmpty()) {
      TextLayout tl = labelText(t.label());
      label = new Size(tl.width(), tl.height());
    }
    if (linkNote != null) {
      double nw = Math.floor(linkNote.width) + (a0.length() <= 1 || d.leftToRight() ? 6.1 : 2);
      label = new Size(Math.max(label == null ? 0 : label.width(), nw),
          (label == null ? 0 : label.height() + 1.7) + linkNote.height + 6);
    }
    ArrowSpec a = t.arrow();
    return new EdgeSpec("t" + i, from, to, Math.max(0, a.length() - 1), hint(t), a.hidden(), label, null, null, 0, 5)
        .withNoteLabel(linkNote != null);
  }

  private NoteBox linkNote(int transition) {
    for (NoteBox nb : notes.values()) {
      StateNote sn = nb.sn;
      if (sn.note().onLink() && sn.transition() == transition) {
        return nb;
      }
    }
    return null;
  }

  private static Side side(GraphNote n) {
    return switch (n.position()) {
      case LEFT -> Side.LEFT;
      case TOP -> Side.TOP;
      case BOTTOM -> Side.BOTTOM;
      default -> Side.RIGHT;
    };
  }

  private String noteQn(int idx) {
    StateNote sn = d.notes().get(idx);
    String prefix = sn.parent().isEmpty() ? "" : qnPath(sn.parent()) + ".";
    if (!sn.note().alias().isEmpty()) {
      return prefix + sn.note().alias();
    }
    Integer k = noteName.get(idx);
    return prefix + "GMN" + (k == null ? idx : k);
  }

  /** The oracle's qualified name of a state. */
  private String stateQn(State s) {
    String parent = s.parent();
    boolean pseudo = s.id().startsWith("[*]");
    if (pseudo && (s.kind() == State.StateKind.START || s.kind() == State.StateKind.END)) {
      String word = s.kind() == State.StateKind.START ? ".start." : ".end.";
      if (parent.isEmpty()) {
        return word;
      }
      String base = regionBase(parent, s.region());
      return base + "." + word + base.substring(base.lastIndexOf('.') + 1);
    }
    String n = switch (s.kind()) {
      case HISTORY, DEEP_HISTORY -> s.name();
      default -> s.id().contains(".") && !s.id().startsWith("[*]") ? s.id().substring(s.id().lastIndexOf('.') + 1)
          : s.id();
    };
    if (parent.isEmpty()) {
      return qn(n);
    }
    return regionBase(parent, s.region()) + "." + qn(n);
  }

  private String regionBase(String parent, int region) {
    String p = qnPath(parent);
    return region <= 0 ? p : p + ".CONC" + region;
  }

  private String qnPath(String id) {
    State s = byId.get(id);
    if (s == null || s.parent().isEmpty()) {
      return qn(id);
    }
    String last = id.substring(id.lastIndexOf('.') + 1);
    return regionBase(s.parent(), s.region()) + "." + qn(last);
  }

  static String qn(String id) {
    StringBuilder b = new StringBuilder();
    id.codePoints().forEach(c -> b.append(c < 128 && (Character.isLetterOrDigit(c) || "_ .-".indexOf(c) >= 0)
        ? (char) c : '.'));
    return b.toString();
  }

  private Markers markers(State s, boolean cluster) {
    Markers mk = Markers.of(cluster ? "cluster" : switch (s.kind()) {
      case START -> "start_entity";
      case END -> "end_entity";
      default -> "entity";
    }).qualifiedName(stateQn(s)).id(GraphDraw.ent(num.get("s:" + s.id())));
    boolean omit = s.kind() == State.StateKind.CHOICE || groups.contains(s.id());
    if (!omit && s.source() != null) {
      mk.sourceLine(sourceLine(s.source()));
    }
    return mk;
  }

  // ------------------------------------------------------------------ links

  private org.hl7.fhir.uml.draw.Group link(int i, Transition t, EdgeRoute route, NoteBox note) {
    String e1 = GraphDraw.ent(num.get("s:" + t.from()));
    String e2 = GraphDraw.ent(num.get("s:" + t.to()));
    boolean originAtHead = route.flatFan() ? t.arrow().originAtHead() : inverted(t);
    Markers mk = (originAtHead ? Markers.of("link").ends(e2, e1) : Markers.of("link").ends(e1, e2))
        .id("lnk" + num.get("t:" + i)).linkType("dependency");
    ArrowSpec a = t.arrow();
    Paint colour = look.arrowColour();
    String spec = !a.colour().isEmpty() ? a.colour() : t.colour();
    if (!spec.isEmpty()) {
      Paint p = GraphLook.parsePaint(spec);
      if (p != null) {
        colour = p.isGradient() ? Paint.of(p.text()) : p;
      }
    }
    double width = look.arrowThickness();
    if (a.bold()) {
      width = 2;
    }
    double[] dash = null;
    if (a.dotted() || a.dashed()) {
      dash = new double[] {7, 7};
    }
    if (a.dotStyle()) {
      dash = new double[] {1, 3};
    }
    List<Element> els = new ArrayList<>();
    List<Coord> path = route.path();
    if (route.headPoint() != null) {
      Coord end = path.get(path.size() - 1);
      double dx = route.headPoint().x() - end.x();
      double dy = route.headPoint().y() - end.y();
      double len = Math.hypot(dx, dy);
      if (len < 1e-6) {
        dx = 0;
        dy = 1;
        len = 1;
      }
      els.add(GraphDraw.arrowHead(route.headPoint(), dx / len, dy / len, colour, 1));
    }
    els.add(new PathShape(GraphDraw.path(route.drawingPath(originAtHead)), Paint.NONE,
        new Stroke(colour, width, dash, false)));
    if (note != null && route.label() != null) {
      // the note on the link sits in the rank gap with the transition's own label centred above it (17.7)
      Box lb = route.label();
      boolean above = t.arrow().length() <= 1 || d.leftToRight();
      double nw = Math.floor(note.width);
      double nx = above ? Math.round(lb.centerX() - nw / 2) : Math.round(lb.x() + 3);
      double ny = above ? Math.round(lb.y() + 2.3) : Math.round(lb.bottom() - 3 - note.height);
      if (!t.label().isEmpty()) {
        TextLayout tl = labelText(t.label());
        els.addAll(TextDrawing.draw(tl, nx + (note.width - tl.width()) / 2, lb.y(),
            look.arrowFontColour(), m));
      }
      els.addAll(note.draw(new Box(nx, ny, nw, Math.floor(note.height)), null, false));
    } else if (!t.label().isEmpty() && route.label() != null) {
      TextLayout tl = labelText(t.label());
      els.addAll(TextDrawing.draw(tl, route.label().x(), route.label().y(),
          look.arrowFontColour(), m));
    }
    return new org.hl7.fhir.uml.draw.Group(mk, null, els);
  }

  // ------------------------------------------------------------------ levels

  /** One region of a container laid out on its own. */
  private record Region(LayoutResult lr, double minX, double minY, double maxX, double maxY,
      Map<Integer, EdgeRoute> routes, List<State> members) {
    double width() {
      return Math.max(0, maxX - minX);
    }

    double height() {
      return Math.max(0, maxY - minY);
    }
  }

  /** A container: its regions and, for a composite, its size. */
  private final class Level {
    final String container;
    final List<Region> regions = new ArrayList<>();
    double width;
    double height;
    /** True when the regions sit side by side ({@code ||}). */
    boolean sideBySide;

    Level(String c) {
      this.container = c;
    }
  }

  private final Map<String, Level> levels = new HashMap<>();

  private Level level(String container) {
    Level cached = levels.get(container);
    if (cached != null) {
      return cached;
    }
    Level lv = new Level(container);
    levels.put(container, lv);
    int regions = container.isEmpty() ? 1 : byId.get(container).dividers().length() + 1;
    lv.sideBySide = !container.isEmpty() && byId.get(container).dividers().indexOf('|') == 0;
    for (int k = 0; k < regions; k++) {
      lv.regions.add(layoutRegion(container, k));
    }
    if (!container.isEmpty()) {
      StateBox cb = boxes.get(container);
      double descW = cb.desc == null ? 0 : cb.desc.width();
      double minW = Math.max(descW + 25, cb.name.width() + 20);
      if (regions == 1) {
        Region r = lv.regions.get(0);
        lv.width = Math.max(minW, r.width() + 25);
        lv.height = cb.header + cb.descBlock() + 11 + r.height() + 15;
      } else if (lv.sideBySide) {
        double w = 0;
        double h = 0;
        for (Region r : lv.regions) {
          w += r.width();
          h = Math.max(h, r.height());
        }
        lv.width = Math.max(minW, 12 + w + 17 * (regions - 1) + 25);
        lv.height = cb.header + cb.descBlock() + 17 + h + 29;
      } else {
        double w = 0;
        double h = 0;
        for (Region r : lv.regions) {
          w = Math.max(w, r.width());
          h += r.height();
        }
        lv.width = Math.max(minW, 12 + w + 33);
        lv.height = cb.header + cb.descBlock() + 17 + h + 28 * (regions - 1) + 21;
      }
    }
    return lv;
  }

  private Region layoutRegion(String container, int region) {
    LayoutGraph.Builder gb = LayoutGraph.builder();
    List<State> members = new ArrayList<>();
    for (State s : d.states()) {
      if (canonical.containsKey(s.id()) && !canonical.get(s.id()).equals(s.id())) {
        continue;
      }
      if (owner(s).equals(container) && (container.isEmpty() || regionIn(s, container) == region)) {
        members.add(s);
      }
    }
    if (!container.isEmpty()) {
      members.sort((a, b) -> Integer.compare(num.get("s:" + a.id()), num.get("s:" + b.id())));
    }
    // C1 / O2: reverse each composite's members while preserving the top-level order and SVG node IDs.
    Set<String> rankedComposites = new HashSet<>();
    for (State s : members) {
      if (composites.contains(s.parent()) && linkedStates.contains(s.id())) {
        rankedComposites.add(s.parent());
      }
    }
    Map<String, ArrayDeque<State>> nested = new HashMap<>();
    for (State s : members) {
      if (rankedComposites.contains(s.parent())) {
        nested.computeIfAbsent(s.parent(), key -> new ArrayDeque<>()).addFirst(s);
      }
    }
    for (int i = 0; i < members.size(); i++) {
      ArrayDeque<State> siblings = nested.get(members.get(i).parent());
      if (siblings != null) {
        members.set(i, siblings.removeFirst());
      }
    }
    Set<String> ids = new HashSet<>();
    for (State s : members) {
      ids.add(s.id());
    }
    for (State s : members) {
      StateBox sb = boxes.get(s.id());
      String parent = s.parent().isEmpty() || !clusters.contains(s.parent()) || !ids.contains(s.parent()) ? null
          : "s:" + s.parent();
      if (clusters.contains(s.id())) {
        gb.cluster(new ClusterSpec("s:" + s.id(), parent, sb.name.height() + 5 + 16.5, 16, 16, 16,
            Math.max(sb.name.width() + 20, 0), 0));
        continue;
      }
      double w = sb.width;
      double h = sb.height;
      if (composites.contains(s.id())) {
        Level lv = level(s.id());
        w = lv.width;
        h = lv.height;
      }
      NodeShape shape = composites.contains(s.id()) ? NodeShape.COMPOSITE_STATE : sb.shape;
      NodeSpec spec = new NodeSpec("s:" + s.id(), w, h, shape, parent);
      gb.node(switch (s.kind()) {
        case STATE -> spec;
        case START, END -> spec.withFlatFanBox(d.leftToRight() ? null : new Box((w - 20) / 2, 0, 20, 24));
        default -> spec.withFlatFanBox(null);
      });
    }
    List<Integer> noteIdx = new ArrayList<>();
    for (int i = 0; i < d.notes().size(); i++) {
      StateNote sn = d.notes().get(i);
      if (sn.note().onLink()) {
        continue;
      }
      String where = noteOwner(sn);
      State anchor = sn.targetId().isEmpty() ? null : byId.get(canon(sn.targetId()));
      boolean here;
      if (anchor != null) {
        here = ids.contains(anchor.id());
      } else {
        here = where.equals(container) && region == 0;
      }
      if (!here) {
        continue;
      }
      NoteBox nb = notes.get(i);
      String parent = anchor != null && !anchor.parent().isEmpty() && clusters.contains(anchor.parent())
          ? "s:" + anchor.parent() : null;
      if (anchor == null && !where.isEmpty() && clusters.contains(where)) {
        parent = "s:" + where;
      }
      gb.node(new NodeSpec("n:" + i, nb.width, nb.height, null, parent).withFlatFanBox(null));
      noteIdx.add(i);
    }
    List<Integer> trs = new ArrayList<>();
    Set<Integer> linkNoteTransitions = new HashSet<>();
    for (int i = 0; i < transitions.size(); i++) {
      Transition t = transitions.get(i);
      if (!ids.contains(t.from()) || !ids.contains(t.to())) {
        continue;
      }
      NoteBox linkNote = linkNote(i);
      gb.edge(edge(i, t, "s:" + t.from(), "s:" + t.to(), linkNote));
      if (linkNote != null) {
        linkNoteTransitions.add(i);
      }
      trs.add(i);
    }
    tieExternalStartTargets(gb, trs);
    for (int i : noteIdx) {
      StateNote sn = d.notes().get(i);
      if (!sn.targetId().isEmpty() && ids.contains(canon(sn.targetId()))) {
        gb.note(new NoteSpec("n:" + i, "s:" + canon(sn.targetId()), side(sn.note())));
      }
    }
    LayoutGraph graph = gb.build();
    problems.addAll(graph.issues());
    LayoutResult lr = new LayeredLayoutEngine().layout(graph, options(container.isEmpty()));
    // a layout that ran out of time is the budget error with no image, as for class diagrams (decision 1416); what
    // degrades within the budget (a size cap, a step's own time slice, a step that failed) is still drawn simply and
    // warned about
    LayoutClock.check(deadline);
    if (lr.degraded()) {
      problems.add("a step of the layout reached its limit; a simpler layout was used");
    }
    Map<Integer, EdgeRoute> routes = new LinkedHashMap<>();
    for (int ti : trs) {
      EdgeRoute route = lr.edges().get("t" + ti);
      if (route != null && !route.hidden()) {
        routes.put(ti, route);
      }
    }
    if (container.isEmpty()) {
      return new Region(lr, 0, 0, lr.width(), lr.height(), routes, members);
    }
    double minX = Double.MAX_VALUE;
    double minY = Double.MAX_VALUE;
    double maxX = -Double.MAX_VALUE;
    double maxY = -Double.MAX_VALUE;
    List<Box> all = new ArrayList<>(lr.nodes().values());
    all.addAll(lr.clusters().values());
    for (Box b : all) {
      minX = Math.min(minX, b.x());
      minY = Math.min(minY, b.y());
      maxX = Math.max(maxX, b.right());
      maxY = Math.max(maxY, b.bottom());
    }
    boolean alignLoopLabels = !ltr && byId.get(container).dividers().isEmpty();
    Map<String, Integer> loopCounts = new HashMap<>();
    for (Map.Entry<Integer, EdgeRoute> entry : routes.entrySet()) {
      EdgeRoute r = entry.getValue();
      Transition t = transitions.get(entry.getKey());
      Box label = r.label();
      Box node = alignLoopLabels && t.from().equals(t.to()) ? lr.nodes().get("s:" + t.from()) : null;
      boolean slotLabel = false;
      if (node != null) {
        int loop = loopCounts.merge(t.from(), 1, Integer::sum) - 1;
        if (label != null && !linkNoteTransitions.contains(entry.getKey())) {
          double x = node.x() + Math.rint(node.width()) + 20 + 8 * loop;
          label = new Box(x, label.y(), label.width(), label.height());
          entry.setValue(new EdgeRoute(r.id(), false, r.path(), r.tailPoint(), r.headPoint(), label,
              r.tailLabel(), r.headLabel(), r.flatFan()));
          slotLabel = true;
        }
      }
      for (Coord c : r.path()) {
        minX = Math.min(minX, c.x());
        maxX = Math.max(maxX, c.x());
        minY = Math.min(minY, c.y());
        maxY = Math.max(maxY, c.y());
      }
      if (label != null) {
        minX = Math.min(minX, label.x());
        // The frame adds 19 to its rightmost content. A loop label requires 17 of that padding.
        maxX = Math.max(maxX, label.right() - (slotLabel ? 2 : 0));
        minY = Math.min(minY, label.y());
        maxY = Math.max(maxY, label.bottom());
      }
    }
    if (minX == Double.MAX_VALUE) {
      return new Region(lr, 0, 0, 0, 0, routes, members);
    }
    return new Region(lr, minX, minY, maxX, maxY, routes, members);
  }

  /**
   * Two equal-length descending links from the same external start give the sibling targets a common row.
   * Preserve their normal order on that row. The original links still cross the frame and are routed individually.
   */
  private void tieExternalStartTargets(LayoutGraph.Builder graph, List<Integer> transitionIds) {
    record Branch(String from, String parent, int length) {}
    Map<Branch, String> first = new HashMap<>();
    for (int i : transitionIds) {
      Transition t = transitions.get(i);
      State from = byId.get(t.from());
      State to = byId.get(t.to());
      Hint direction = hint(t);
      if (from.kind() != State.StateKind.START || from.parent().equals(to.parent())
          || !clusters.contains(to.parent()) || t.arrow().hidden()
          || (direction != Hint.DOWN && (direction != Hint.NONE || t.arrow().length() < 2))) {
        continue;
      }
      Branch branch = new Branch(from.id(), to.parent(), Math.max(1, t.arrow().length() - 1));
      String peer = first.putIfAbsent(branch, to.id());
      if (peer != null && !peer.equals(to.id())) {
        graph.edge(EdgeSpec.of("start-row:" + i, "s:" + peer, "s:" + to.id())
            .withHint(Hint.SAME_RANK).withHidden(true));
      }
    }
  }

  private String noteOwner(StateNote sn) {
    if (!sn.targetId().isEmpty()) {
      State t = byId.get(canon(sn.targetId()));
      return t == null ? "" : t.parent();
    }
    return sn.parent();
  }

  private record Item(int key, int num, List<Element> elements) {}

  /** Sort key group: the position of the cluster the item sits in, 0 for the container itself. */
  private int group(String parent, Level lv) {
    if (parent.isEmpty() || !clusters.contains(parent)) {
      return 0;
    }
    int i = 1;
    for (State s : d.states()) {
      if (s.id().equals(parent)) {
        return i;
      }
      i++;
    }
    return 0;
  }

  /** The elements of a container whose top-left corner is at (ox, oy) (the canvas origin for the top level). */
  private List<Element> drawLevel(Level lv, double ox, double oy) {
    List<Item> items = new ArrayList<>();
    List<Item> links = new ArrayList<>();
    List<Element> frames = new ArrayList<>();
    int regions = lv.regions.size();
    double along = 0;
    for (int k = 0; k < regions; k++) {
      Region r = lv.regions.get(k);
      double ax = ox;
      double ay = oy;
      if (!lv.container.isEmpty()) {
        StateBox cb = boxes.get(lv.container);
        double top = cb.header + cb.descBlock();
        if (regions == 1) {
          ax = ox + 6 - r.minX;
          ay = oy + top + 11 - r.minY;
        } else if (lv.sideBySide) {
          double hc = lv.height - top - 17 - 29;
          ax = ox + 12 + along - r.minX;
          ay = oy + top + 17 + (hc - r.height()) / 2 - r.minY;
          along += r.width() + 17;
          if (k > 0) {
            addSeparator(items, lv, k, ax - 0 + r.minX - 7, oy + top + 5, ax + r.minX - 7, oy + lv.height - 5, true,
                ox);
          }
        } else {
          double wc = lv.width - 12 - 33;
          ax = ox + 12 + (wc - r.width()) / 2 - r.minX;
          ay = oy + top + 17 + along - r.minY;
          if (k > 0) {
            double sy = oy + top + 17 + along - 12;
            addSeparator(items, lv, k, ox + 5, sy, ox + lv.width - 15, sy, false, ox);
          }
          along += r.height() + 28;
        }
      }
      for (Map.Entry<String, Box> en : r.lr.clusters().entrySet()) {
        State s = byId.get(en.getKey().substring(2));
        Box b = en.getValue().translate(ax, ay);
        StateBox sb = boxes.get(s.id());
        frames.add(sb.wrap(markers(s, true), sb.compositeFrame(b.x(), b.y(), b.width(), b.height(), 0, true)));
      }
      for (Map.Entry<String, Box> en : r.lr.nodes().entrySet()) {
        Box b = en.getValue().translate(ax, ay);
        String key = en.getKey();
        if (key.startsWith("s:")) {
          State s = byId.get(key.substring(2));
          StateBox sb = boxes.get(s.id());
          int grp = group(s.parent(), lv);
          if (composites.contains(s.id())) {
            Level child = level(s.id());
            List<Element> kids = new ArrayList<>(sb.anchored(sb.compositeFrame(b.x(), b.y(), b.width(), b.height(),
                sb.descBlock(), false)));
            kids.addAll(drawLevel(child, b.x(), b.y()));
            items.add(new Item(grp, num.get("s:" + s.id()), List.of(new org.hl7.fhir.uml.draw.Group(markers(s,
                false), null, kids))));
          } else {
            items.add(new Item(grp, num.get("s:" + s.id()), sb.draw(b.x(), b.y(), b.width(), b.height(),
                markers(s, false))));
          }
        } else {
          int idx = Integer.parseInt(key.substring(2));
          items.add(noteItem(idx, b, r.lr, ax, ay));
        }
      }
      for (Map.Entry<Integer, EdgeRoute> entry : r.routes.entrySet()) {
        int ti = entry.getKey();
        EdgeRoute route = entry.getValue();
        if (route.path().isEmpty()) {
          continue;
        }
        links.add(new Item(0, num.get("t:" + ti), List.of(link(ti, transitions.get(ti), shift(route, ax, ay),
            linkNote(ti)))));
      }
    }
    items.sort((p, q) -> p.key() != q.key() ? Integer.compare(p.key(), q.key()) : Integer.compare(p.num(), q.num()));
    links.sort((p, q) -> Integer.compare(p.num(), q.num()));
    List<Element> out = new ArrayList<>(frames);
    for (Item it : items) {
      out.addAll(it.elements());
    }
    for (Item it : links) {
      out.addAll(it.elements());
    }
    return out;
  }

  private void addSeparator(List<Item> items, Level lv, int k, double x1, double y1, double x2, double y2,
      boolean vertical, double ox) {
    Integer n = num.get("d:" + lv.container + ":" + k);
    Stroke st = new Stroke(Paint.of("#181818"), 1.5, new double[] {8, 10}, false);
    items.add(new Item(0, n == null ? 0 : n, List.of(new Line(x1, y1, x2, y2, st))));
  }

  private Item noteItem(int idx, Box b, LayoutResult lr, double ax, double ay) {
    NoteBox nb = notes.get(idx);
    StateNote sn = d.notes().get(idx);
    Box target = null;
    if (!sn.targetId().isEmpty()) {
      Box tb = lr.nodes().get("s:" + canon(sn.targetId()));
      if (tb == null) {
        tb = lr.clusters().get("s:" + canon(sn.targetId()));
      }
      target = tb == null ? null : tb.translate(ax, ay);
    }
    boolean floating = !sn.note().alias().isEmpty() && sn.targetId().isEmpty();
    List<Element> els = nb.draw(b, target, floating);
    Markers mk = Markers.of("entity").qualifiedName(noteQn(idx)).id(GraphDraw.ent(num.get("n:" + idx)))
        .sourceLine(sourceLine(sn.note().source()));
    String owner = noteOwner(sn);
    return new Item(group(owner, null), num.get("n:" + idx), List.of(new org.hl7.fhir.uml.draw.Group(mk, null,
        els)));
  }

  private static EdgeRoute shift(EdgeRoute r, double dx, double dy) {
    if (dx == 0 && dy == 0) {
      return r;
    }
    List<Coord> p = new ArrayList<>();
    for (Coord c : r.path()) {
      p.add(new Coord(c.x() + dx, c.y() + dy));
    }
    return new EdgeRoute(r.id(), r.hidden(), p, move(r.tailPoint(), dx, dy), move(r.headPoint(), dx, dy),
        move(r.label(), dx, dy), move(r.tailLabel(), dx, dy), move(r.headLabel(), dx, dy), r.flatFan());
  }

  private static Coord move(Coord c, double dx, double dy) {
    return c == null ? null : new Coord(c.x() + dx, c.y() + dy);
  }

  private static Box move(Box b, double dx, double dy) {
    return b == null ? null : b.translate(dx, dy);
  }
}
