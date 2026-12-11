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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Rect;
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
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.layout.Side;
import org.hl7.fhir.uml.layout.Size;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Lays out and draws a legacy activity diagram (WP-4.7, decision 0911): one level of nodes, partitions as clusters,
 * links and notes, numbered the way the oracle numbers its entities (docs/spec/activity-legacy.md).
 */
final class OldActivityScene {

  private static final double START_R = 10;
  private static final double END_R = 11;
  private static final double SHIELD = 24;
  private static final double BAR_LONG = 80;
  private static final double BAR_SHORT = 8;
  private static final double TAB_HEIGHT = 6;

  private final OldActivityDiagram d;
  private final GraphLook look;
  private final TextMeasurer m;
  private final Limits limits;
  /** The block's absolute deadline ({@link System#nanoTime()} scale, read through {@link LayoutClock}). */
  private final long deadline;
  private int tick;
  private final boolean ltr;
  private final Map<String, OldActivityDiagram.Node> byId = new HashMap<>();
  private final Map<String, OldActivityDiagram.Partition> parts = new HashMap<>();
  private final Map<String, Integer> nodeNum = new HashMap<>();
  private final Map<String, Integer> partNum = new HashMap<>();
  private final Map<Integer, Integer> linkNum = new HashMap<>();
  private final Map<Integer, Integer> noteNum = new HashMap<>();
  private final Map<String, TextLayout> texts = new HashMap<>();
  private final Map<String, TextLayout> titles = new HashMap<>();
  private final Map<Integer, TextLayout> noteTexts = new HashMap<>();
  private final List<String> problems = new ArrayList<>();

  OldActivityScene(OldActivityDiagram d, GraphLook look, TextMeasurer m, Limits limits, long deadline) {
    this.deadline = deadline;
    this.d = d;
    this.look = look;
    this.m = m;
    this.limits = limits;
    this.ltr = d.leftToRight();
    for (OldActivityDiagram.Node n : d.nodes()) {
      byId.put(n.id(), n);
    }
    for (OldActivityDiagram.Partition p : d.partitions()) {
      parts.put(p.id(), p);
    }
  }

  List<org.hl7.fhir.uml.Issue> issues(String file) {
    List<org.hl7.fhir.uml.Issue> out = new ArrayList<>();
    for (String p : problems) {
      out.add(org.hl7.fhir.uml.Issue.warning(file, 0, p));
    }
    return out;
  }

  // ------------------------------------------------------------------ numbering

  private record Event(int line, int kind, int idx) {}

  private static int line(org.hl7.fhir.uml.source.SourceLine sl) {
    return sl == null ? Integer.MAX_VALUE : sl.line();
  }

  private static int sourceLine(org.hl7.fhir.uml.source.SourceLine sl) {
    return sl == null ? 0 : Math.max(0, sl.line() - 1);
  }

  private static ArrowSpec.Hint hintOf(OldActivityDiagram.Link l) {
    ArrowSpec a = l.arrow();
    return a.hint().orElse(null);
  }

  private static boolean inverted(OldActivityDiagram.Link l) {
    ArrowSpec.Hint h = hintOf(l);
    return h == ArrowSpec.Hint.UP || h == ArrowSpec.Hint.LEFT;
  }

  /** Entities and links take one number each in source order; a decision, a note and an up or left link two or more. */
  private void number() {
    List<Event> ev = new ArrayList<>();
    for (int i = 0; i < d.partitions().size(); i++) {
      ev.add(new Event(line(d.partitions().get(i).source()), 0, i));
    }
    for (int i = 0; i < d.links().size(); i++) {
      ev.add(new Event(line(d.links().get(i).source()), 1, i));
    }
    for (int i = 0; i < d.notes().size(); i++) {
      ev.add(new Event(line(d.notes().get(i).note().source()), 2, i));
    }
    ev.sort((a, b) -> a.line() != b.line() ? Integer.compare(a.line(), b.line())
        : a.kind() != b.kind() ? Integer.compare(a.kind(), b.kind()) : Integer.compare(a.idx(), b.idx()));
    int[] n = {1};
    for (Event e : ev) {
      switch (e.kind()) {
        case 0 -> partNum.put(d.partitions().get(e.idx()).id(), n[0]++);
        case 1 -> {
          OldActivityDiagram.Link l = d.links().get(e.idx());
          alloc(l.from(), n);
          alloc(l.to(), n);
          if (inverted(l)) {
            linkNum.put(e.idx(), n[0] + 1);
            n[0] += 2;
          } else {
            linkNum.put(e.idx(), n[0]++);
          }
        }
        default -> {
          noteNum.put(e.idx(), n[0]);
          n[0] += 3;
        }
      }
    }
    for (OldActivityDiagram.Node nd : d.nodes()) {
      alloc(nd.id(), n);
    }
  }

  private void alloc(String id, int[] n) {
    if (nodeNum.containsKey(id)) {
      return;
    }
    OldActivityDiagram.Node nd = byId.get(id);
    nodeNum.put(id, n[0]);
    n[0] += unnamedDecision(nd) ? 2 : 1;
  }

  /** A decision without an alias takes a name number and then its entity number (probes ACO-02/a, g). */
  private static boolean unnamedDecision(OldActivityDiagram.Node nd) {
    return nd != null && nd.kind() == OldActivityDiagram.Kind.DECISION && Regex.matches(nd.id(), "if\\d+");
  }

  /** The number in the entity id: a decision has a name number and then its entity number. */
  private int ent(String id) {
    OldActivityDiagram.Node nd = byId.get(id);
    int n = nodeNum.getOrDefault(id, 0);
    return unnamedDecision(nd) ? n + 1 : n;
  }

  // ------------------------------------------------------------------ sizes

  private TextLayout text(OldActivityDiagram.Node n) {
    return texts.computeIfAbsent(n.id(), k -> TextBlockLayout.layout(CreoleParser.parse(n.text().replace("\\n", "\n")),
        m, org.hl7.fhir.uml.text.LayoutOptions.of(look.font("activity", List.of(), 12), Align.LEFT)));
  }

  private TextLayout title(OldActivityDiagram.Partition p) {
    return titles.computeIfAbsent(p.id(), k -> TextBlockLayout.layout(CreoleParser.parseLabel(p.name()), m,
        org.hl7.fhir.uml.text.LayoutOptions.of(look.font("partition", List.of(), 14).withBold(true), Align.LEFT)));
  }

  private TextLayout noteText(int i) {
    return noteTexts.computeIfAbsent(i, k -> TextBlockLayout.layout(CreoleParser.parse(String.join("\n",
        d.notes().get(i).note().text())), m, org.hl7.fhir.uml.text.LayoutOptions.of(look.noteFont(), Align.LEFT)));
  }

  private Size sizeOf(OldActivityDiagram.Node n) {
    return switch (n.kind()) {
      case START -> new Size(ltr ? SHIELD : 2 * START_R, ltr ? 2 * START_R : SHIELD);
      case END -> new Size(ltr ? SHIELD : 2 * END_R, ltr ? 2 * END_R : SHIELD);
      case BAR -> new Size(ltr ? SHIELD : BAR_LONG, ltr ? BAR_LONG : SHIELD);
      case DECISION -> new Size(24, 24);
      default -> {
        TextLayout t = text(n);
        yield new Size(t.width() + 20, t.height() + 20);
      }
    };
  }

  // ------------------------------------------------------------------ layout

  private LayoutOptions options() {
    LayoutOptions opt = LayoutOptions.defaults().withDirection(ltr ? Direction.LEFT_TO_RIGHT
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

  private TextLayout labelText(String text) {
    return TextBlockLayout.layout(CreoleParser.parseLabel(text.replace("\\n", "\n")), m,
        org.hl7.fhir.uml.text.LayoutOptions.of(arrowFont(), Align.CENTER));
  }

  /** Link labels are 11 px unless the user sets an arrow font size. */
  private FontSpec arrowFont() {
    FontSpec f = look.arrowFont(11);
    return look.resolver().userSets("arrowfontsize", Selector.NONE) ? f : f.withSize(11);
  }

  private static Hint hint(OldActivityDiagram.Link l) {
    ArrowSpec.Hint h = hintOf(l);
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

  private static Side side(GraphNote n) {
    return switch (n.position()) {
      case LEFT -> Side.LEFT;
      case TOP -> Side.TOP;
      case BOTTOM -> Side.BOTTOM;
      default -> Side.RIGHT;
    };
  }

  private record Item(int key, int num, List<Element> elements) {}

  /** Stops the scene once the deadline has passed; the clock is read every few calls. */
  private void checkTime() {
    if ((++tick & 15) == 0) {
      LayoutClock.check(deadline);
    }
  }

  Body build() {
    // nothing is measured once the deadline has passed (decision 1416)
    LayoutClock.check(deadline);
    number();
    LayoutGraph.Builder gb = LayoutGraph.builder();
    for (OldActivityDiagram.Partition p : d.partitions()) {
      TextLayout t = title(p);
      gb.cluster(new ClusterSpec("p:" + p.id(), p.parent().isEmpty() ? null : "p:" + p.parent(), 43, 16, 16, 16,
          t.width() + 15, 0));
    }
    List<OldActivityDiagram.Node> nodes = new ArrayList<>(d.nodes());
    nodes.sort((a, b) -> Integer.compare(nodeNum.getOrDefault(a.id(), 0), nodeNum.getOrDefault(b.id(), 0)));
    for (OldActivityDiagram.Node n : nodes) {
      checkTime();
      Size s = sizeOf(n);
      String parent = n.partition().isEmpty() || !parts.containsKey(n.partition()) ? null : "p:" + n.partition();
      NodeShape shape = n.kind() == OldActivityDiagram.Kind.DECISION ? NodeShape.DIAMOND : NodeShape.RECTANGLE;
      NodeSpec spec = new NodeSpec("n:" + n.id(), s.width(), s.height(), shape, parent);
      gb.node(switch (n.kind()) {
        case ACTIVITY -> spec;
        case START, END -> spec.withFlatFanBox(ltr ? null : new Box((s.width() - 20) / 2, 0, 20, SHIELD));
        default -> spec.withFlatFanBox(null);
      });
    }
    List<Integer> noteIdx = new ArrayList<>();
    for (int i = 0; i < d.notes().size(); i++) {
      OldActivityDiagram.Note nt = d.notes().get(i);
      TextLayout t = noteText(i);
      OldActivityDiagram.Node target = byId.get(nt.targetId());
      String parent = target == null || target.partition().isEmpty() ? null : "p:" + target.partition();
      gb.node(new NodeSpec("q:" + i, t.width() + 21, t.height() + 10, null, parent).withFlatFanBox(null));
      noteIdx.add(i);
    }
    for (int i = 0; i < d.links().size(); i++) {
      OldActivityDiagram.Link l = d.links().get(i);
      ArrowSpec a = l.arrow();
      Size label = null;
      if (!l.label().isEmpty()) {
        TextLayout tl = labelText(l.label());
        label = new Size(tl.width(), tl.height());
      }
      gb.edge(new EdgeSpec("t" + i, "n:" + l.from(), "n:" + l.to(), Math.max(0, a.length() - 1), hint(l), a.hidden(),
          label, null, null, 0, 5));
    }
    for (int i : noteIdx) {
      OldActivityDiagram.Note nt = d.notes().get(i);
      if (byId.containsKey(nt.targetId())) {
        gb.note(new NoteSpec("q:" + i, "n:" + nt.targetId(), side(nt.note())));
      }
    }
    LayoutGraph graph = gb.build();
    problems.addAll(graph.issues());
    LayoutResult lr = new LayeredLayoutEngine().layout(graph, options());
    // a layout that ran out of time is the budget error with no image, as for class diagrams (decision 1416); what
    // degrades within the budget (a size cap, a step's own time slice, a step that failed) is still drawn simply and
    // warned about
    LayoutClock.check(deadline);
    if (lr.degraded()) {
      problems.add("a step of the layout reached its limit; a simpler layout was used");
    }
    return draw(lr);
  }

  // ------------------------------------------------------------------ drawing

  private int group(String partition) {
    if (partition.isEmpty() || !parts.containsKey(partition)) {
      return 0;
    }
    int i = 1;
    for (OldActivityDiagram.Partition p : d.partitions()) {
      if (p.id().equals(partition)) {
        return i;
      }
      i++;
    }
    return 0;
  }

  private Body draw(LayoutResult lr) {
    List<Element> frames = new ArrayList<>();
    List<Item> items = new ArrayList<>();
    List<Item> links = new ArrayList<>();
    for (OldActivityDiagram.Partition p : d.partitions()) {
      Box b = lr.clusters().get("p:" + p.id());
      if (b != null) {
        frames.add(frame(p, b));
      }
    }
    for (OldActivityDiagram.Node n : d.nodes()) {
      Box b = lr.nodes().get("n:" + n.id());
      if (b != null) {
        items.add(new Item(group(n.partition()), nodeNum.getOrDefault(n.id(), 0), node(n, b)));
      }
    }
    for (int i = 0; i < d.notes().size(); i++) {
      Box b = lr.nodes().get("q:" + i);
      if (b != null) {
        OldActivityDiagram.Note nt = d.notes().get(i);
        Box target = lr.nodes().get("n:" + nt.targetId());
        OldActivityDiagram.Node tn = byId.get(nt.targetId());
        items.add(new Item(tn == null ? 0 : group(tn.partition()), noteNum.get(i), note(i, b, target)));
      }
    }
    for (int i = 0; i < d.links().size(); i++) {
      EdgeRoute r = lr.edges().get("t" + i);
      if (r == null || r.hidden() || r.path().isEmpty()) {
        continue;
      }
      links.add(new Item(0, linkNum.getOrDefault(i, 0), List.of(link(i, d.links().get(i), r))));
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
    double w = Math.max(1, lr.width());
    double h = Math.max(1, lr.height());
    return new Body(out, w, h, Math.max(1, lr.exactWidth()), Math.max(1, lr.exactHeight()));
  }

  private Element frame(OldActivityDiagram.Partition p, Box b) {
    TextLayout t = title(p);
    double x = b.x();
    double y = b.y();
    double tab = t.height() + TAB_HEIGHT;
    Paint fill = p.colour().isEmpty() ? Paint.NONE : orNone(GraphLook.parsePaint(p.colour()));
    Stroke st = Stroke.of(Paint.of("#000"), 1.5);
    List<Element> els = new ArrayList<>();
    els.add(GraphDraw.poly(fill, st.mitred(), x, y, x + t.width() + 6, y, x + t.width() + 13, y + tab, x + b.width(),
        y + tab, x + b.width(), y + b.height(), x, y + b.height()));
    els.add(new Line(x, y + tab, x + t.width() + 13, y + tab, st));
    els.addAll(TextDrawing.draw(t, x + 4, y + 2, look.fontColour("partition", List.of()), m));
    Markers mk = Markers.of("cluster").qualifiedName(p.id()).id(GraphDraw.ent(partNum.get(p.id())))
        .sourceLine(sourceLine(p.source()));
    return new Group(mk, null, els);
  }

  private static Paint orNone(Paint p) {
    return p == null ? Paint.NONE : p;
  }

  private Paint fill(OldActivityDiagram.Node n) {
    Paint dflt = look.fill("activity", List.of(), Paint.of("#F1F1F1"));
    if (!n.colour().isEmpty()) {
      Paint p = GraphLook.parsePaint(n.colour());
      if (p != null) {
        return p.isGradient() ? Paint.of(p.text()) : p;
      }
    }
    return dflt;
  }

  private Stroke stroke() {
    return Stroke.of(look.border("activity", List.of()), look.borderWidth("activity", List.of()));
  }

  private List<Element> node(OldActivityDiagram.Node n, Box b) {
    double x = b.x();
    double y = b.y();
    double w = b.width();
    double h = b.height();
    switch (n.kind()) {
      case START -> {
        double cx = ltr ? x + START_R : x + w / 2;
        double cy = ltr ? y + h / 2 : y + START_R;
        Paint own = look.colourOf("activitystartcolor", Selector.NONE);
        Paint c = own == null ? Paint.of("#222") : own;
        return List.of(new Group(markers(n, "start_entity", true), null, List.of(new Ellipse(cx, cy, START_R,
            START_R, c, Stroke.of(Paint.of("#222"), 1)))));
      }
      case END -> {
        double cx = ltr ? x + END_R : x + w / 2;
        double cy = ltr ? y + h / 2 : y + END_R;
        Paint c = Paint.of("#222");
        Paint ring = look.resolver().userSets("activitybordercolor", Selector.NONE) ? look.border("activity",
            List.of()) : c;
        List<Element> els = new ArrayList<>();
        els.add(new Ellipse(cx, cy, END_R, END_R, Paint.NONE, Stroke.of(ring, 1.5)));
        els.add(new Ellipse(cx, cy, 6, 6, c, Stroke.of(c, 1)));
        return List.of(new Group(markers(n, "end_entity", true), null, els));
      }
      case BAR -> {
        Paint c = look.colourOf("activitybarcolor", Selector.NONE);
        Paint f = c == null ? Paint.of("#555") : c;
        double bw = ltr ? BAR_SHORT : BAR_LONG;
        double bh = ltr ? BAR_LONG : BAR_SHORT;
        return List.of(Rect.of(x + (w - bw) / 2, y + (ltr ? (h - bh) / 2 : 0), bw, bh, f, Stroke.of(Paint.NONE, 0)));
      }
      case DECISION -> {
        double cx = x + w / 2;
        Markers mk = Markers.of("entity").qualifiedName(unnamedDecision(n) ? "." + nodeNum.get(n.id()) : n.id())
            .id(GraphDraw.ent(ent(n.id())));
        return List.of(new Group(mk, null, List.of(GraphDraw.poly(fill(n), stroke().mitred(), cx, y, cx + 12, y + 12,
            cx, y + 24, cx - 12, y + 12))));
      }
      default -> {
        double rx = look.roundCorner();
        TextLayout t = text(n);
        List<Element> els = new ArrayList<>();
        els.add(rx == 0 ? Rect.of(x, y, w, h, fill(n), stroke()) : Rect.rounded(x, y, w, h, rx, rx, fill(n),
            stroke()));
        els.addAll(TextDrawing.draw(t, x + 10, y + 10, look.fontColour("activity", List.of()), m));
        return els;
      }
    }
  }

  private Markers markers(OldActivityDiagram.Node n, String cls, boolean withSource) {
    String qn = n.id();
    Markers mk = Markers.of(cls).qualifiedName(qn).id(GraphDraw.ent(ent(n.id())));
    if (withSource && n.source() != null) {
      mk.sourceLine(sourceLine(n.source()));
    }
    return mk;
  }

  private List<Element> note(int i, Box b, Box target) {
    OldActivityDiagram.Note nt = d.notes().get(i);
    TextLayout t = noteText(i);
    Paint f = look.noteFill(nt.note().colour());
    Stroke st = look.noteStroke();
    List<Element> els = new ArrayList<>();
    els.add(new PathShape(NoteShape.outline(b, target), f, st));
    els.add(new PathShape(NoteShape.fold(b), f, st));
    els.addAll(TextDrawing.draw(t, b.x() + 6, b.y() + 5, look.noteFontColour(), m));
    int name = noteNum.get(i);
    boolean inline = nt.note().source() != null && nt.note().source().text().contains(":");
    String qn = (inline ? "GN" : "GMN") + name;
    Markers mk = Markers.of("entity").qualifiedName(qn).id(GraphDraw.ent(name + 1))
        .sourceLine(sourceLine(nt.note().source()));
    return List.of(new Group(mk, null, els));
  }

  private Group link(int i, OldActivityDiagram.Link l, EdgeRoute route) {
    String e1 = GraphDraw.ent(ent(l.from()));
    String e2 = GraphDraw.ent(ent(l.to()));
    boolean originAtHead = route.flatFan() ? l.arrow().originAtHead() : inverted(l);
    Markers mk = (originAtHead ? Markers.of("link").ends(e2, e1) : Markers.of("link").ends(e1, e2))
        .id("lnk" + linkNum.get(i)).linkType("dependency");
    ArrowSpec a = l.arrow();
    Paint colour = look.arrowColour();
    if (!a.colour().isEmpty()) {
      Paint p = GraphLook.parsePaint(a.colour());
      if (p != null) {
        colour = p.isGradient() ? Paint.of(p.text()) : p;
      }
    }
    double width = a.bold() ? 2 : look.arrowThickness();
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
    if (!l.label().isEmpty() && route.label() != null) {
      TextLayout tl = labelText(l.label());
      els.addAll(TextDrawing.draw(tl, route.label().x(), route.label().y(), look.arrowFontColour(), m));
    }
    OldActivityDiagram.Node to = byId.get(l.to());
    if (to != null && to.kind() == OldActivityDiagram.Kind.DECISION && !to.text().isEmpty()) {
      // the condition is drawn left of the shaft, its right edge on the shaft (spec section 5)
      TextLayout tl = labelText(to.text());
      Coord last = path.get(path.size() - 1);
      els.addAll(TextDrawing.draw(tl, last.x() - tl.width(), last.y() - 8.0, look.arrowFontColour(), m));
    }
    return new Group(mk, null, els);
  }
}
