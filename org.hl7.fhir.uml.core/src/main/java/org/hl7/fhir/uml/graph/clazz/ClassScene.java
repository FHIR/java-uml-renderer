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

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.TextDrawing;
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
import org.hl7.fhir.uml.layout.NodeSpec;
import org.hl7.fhir.uml.layout.NoteSpec;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.layout.Side;
import org.hl7.fhir.uml.layout.Size;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.Guillemets;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * One class diagram turned into a drawing: hide/show/remove evaluated, entities, notes and packages sized, the layout
 * graph built (decision 0500's mapping: dashes minus one is the minimum rank distance, hints, hidden edges, packages as
 * clusters, notes as attached nodes, a note on a link as a label of the note's size), laid out, and drawn with the
 * oracle's structural markers (oracle-svg-structure.md: {@code entity}, {@code cluster}, {@code link}, ids numbered in
 * creation order, {@code data-entity-1/2}, {@code data-link-type}).
 */
final class ClassScene {

  private final ClassDiagram d;
  private final ClassLook look;
  private final TextMeasurer m;
  private final Limits limits;
  private final boolean objects;
  private final List<String> problems = new ArrayList<>();
  /** When the layout budget runs out ({@link System#nanoTime()} scale); the steps before the engine check it too. */
  private final long deadline;
  private int tick;

  /** The scene's own work ran past the layout budget (decision 1345): the renderer reports an error and draws nothing. */
  static final class BudgetExceeded extends RuntimeException {
    private static final long serialVersionUID = 1L;

    BudgetExceeded() {
      super("The layout time budget was exceeded", null, false, false);
    }
  }

  /**
   * Throws {@link BudgetExceeded} when the budget is spent, reading the clock now: after the layout, so a layout that ran
   * out of time is the budget error and not a simplified drawing (decision 1394). The renderer reads the deadline again
   * before it returns anything.
   */
  void checkDeadline() {
    if (passed(deadline)) {
      throw new BudgetExceeded();
    }
  }

  /** The deadline of {@code limits}' layout budget counted from now ({@link System#nanoTime()} scale). */
  static long deadlineFrom(Limits limits) {
    return LayoutClock.after(limits == null ? null : limits.layoutBudget());
  }

  /** True when {@code deadline} ({@link System#nanoTime()} scale) has passed. */
  static boolean passed(long deadline) {
    return LayoutClock.passed(deadline);
  }

  /** Throws {@link BudgetExceeded} when the budget is spent; the clock is read every few calls. */
  private void checkTime() {
    if ((++tick & 15) == 0 && LayoutClock.passed(deadline)) {
      throw new BudgetExceeded();
    }
  }

  private final Map<String, Entity> entities = new LinkedHashMap<>();
  private final Map<String, Group> groups = new LinkedHashMap<>();
  private final Set<String> removed = new HashSet<>();
  private final Set<String> hiddenEntities = new HashSet<>();
  private final Map<String, EntityBox.Hidden> hidden = new HashMap<>();

  /** Creation number of each item (the oracle's ent/lnk numbering): keys "e:", "g:", "r:", "n:". */
  private final Map<String, Integer> numbers = new HashMap<>();
  /** For unnamed notes the generated name number (GMNn). */
  private final Map<Integer, Integer> noteNameNumber = new HashMap<>();

  ClassScene(ClassDiagram d, ClassLook look, TextMeasurer m, Limits limits) {
    this(d, look, m, limits, false);
  }

  /** {@code objects}: the diagram came from the object parser, so object and map boxes follow the object spec. */
  ClassScene(ClassDiagram d, ClassLook look, TextMeasurer m, Limits limits, boolean objects) {
    this(d, look, m, limits, objects, deadlineFrom(limits));
  }

  /**
   * {@code deadline}: when the layout budget runs out ({@link System#nanoTime()} scale), the block's one absolute deadline
   * handed down from the renderer, so the time before the scene counts against it (decision 1400).
   */
  ClassScene(ClassDiagram d, ClassLook look, TextMeasurer m, Limits limits, boolean objects, long deadline) {
    this.objects = objects;
    this.d = d;
    this.look = look;
    this.m = m;
    this.limits = limits;
    this.deadline = deadline;
    for (Entity e : d.entities()) {
      entities.put(e.id(), e);
    }
    for (Group g : d.groups()) {
      groups.put(g.id(), g);
    }
  }

  List<Issue> issues(String file) {
    List<Issue> out = new ArrayList<>();
    for (String p : problems) {
      out.add(Issue.warning(file, 0, p));
    }
    return out;
  }

  // ------------------------------------------------------------------ hide / show / remove

  private static final Set<String> KIND_WORDS = Set.of("class", "interface", "enum", "abstract", "annotation",
      "entity", "exception", "metaclass", "stereotype", "struct", "protocol", "object", "map", "circle", "diamond",
      "abstract class");

  private void evaluateVisibility() {
    Map<String, boolean[]> flags = new HashMap<>(); // circle, stereotype, fields, methods, emptyF, emptyM
    for (Entity e : d.entities()) {
      flags.put(e.id(), new boolean[6]);
    }
    for (HideShow h : d.visibility()) {
      boolean on = h.action() != HideShow.Action.SHOW;
      String feature = h.feature();
      String scope = h.scope().strip();
      String lowScope = scope.toLowerCase(Locale.ROOT);
      if (feature.isEmpty()) {
        switch (lowScope) {
          case "attribute", "attributes", "field", "fields" -> {
            feature = "fields";
            scope = "";
          }
          case "method", "methods" -> {
            feature = "methods";
            scope = "";
          }
          case "member", "members" -> {
            feature = "members";
            scope = "";
          }
          default -> {
            // an entity or a kind
          }
        }
      }
      if (feature.equals("unlinked") || feature.equals("description") || feature.equals("footbox")) {
        if (feature.equals("unlinked") && h.action() == HideShow.Action.REMOVE) {
          for (Entity e : d.entities()) {
            if (!linked(e.id())) {
              removed.add(e.id());
            }
          }
        }
        continue;
      }
      checkTime();
      boolean nameScope = isNamedScope(scope);
      for (Entity e : nameScope ? withName(scope) : d.entities()) {
        checkTime();
        if (!nameScope && !matches(e, scope)) {
          continue;
        }
        boolean[] f = flags.get(e.id());
        switch (feature) {
          case "circle" -> f[0] = on;
          case "stereotype", "stereotypes" -> {
            // a name-scoped hide of the stereotype has no effect; the global and the <<x>> forms do (class.md 15.3)
            boolean named = !scope.isEmpty() && !scope.startsWith("<<") && !KIND_WORDS.contains(lowScope);
            if (!named) {
              f[1] = on;
            }
          }
          case "members" -> {
            if (h.empty()) {
              f[4] = on;
              f[5] = on;
            } else {
              f[2] = on;
              f[3] = on;
            }
          }
          case "fields", "attributes" -> {
            if (h.empty()) {
              f[4] = on;
            } else {
              f[2] = on;
            }
          }
          case "methods" -> {
            if (h.empty()) {
              f[5] = on;
            } else {
              f[3] = on;
            }
          }
          case "" -> {
            if (scope.isEmpty()) {
              continue;
            }
            if (h.action() == HideShow.Action.REMOVE) {
              removed.add(e.id());
            } else if (h.action() == HideShow.Action.HIDE) {
              hiddenEntities.add(e.id());
            } else {
              hiddenEntities.remove(e.id());
              removed.remove(e.id());
            }
          }
          default -> {
            // features without an effect on classes
          }
        }
      }
    }
    for (Map.Entry<String, boolean[]> en : flags.entrySet()) {
      boolean[] f = en.getValue();
      hidden.put(en.getKey(), new EntityBox.Hidden(f[0], f[1], f[2], f[3], f[4], f[5]));
    }
  }

  /** A scope that names an element or a package, not a kind, a stereotype or everything. */
  private static boolean isNamedScope(String scope) {
    if (scope.isEmpty() || scope.startsWith("<<") && scope.endsWith(">>")) {
      return false;
    }
    return !KIND_WORDS.contains(scope.toLowerCase(Locale.ROOT));
  }

  /** The entities by every name a hide or show may call them by; built on first use. */
  private Map<String, List<Entity>> byName;

  /**
   * The entities a named scope selects, in declaration order: those whose id, display name or last dotted id segment
   * it is, and those inside a package of that name ({@link #matches} says the same, one entity at a time). One lookup
   * per statement instead of a scan of all entities, so many statements stay cheap (decision 1345).
   */
  private List<Entity> withName(String scope) {
    if (byName == null) {
      byName = new HashMap<>();
      for (Entity e : d.entities()) {
        Set<String> names = new HashSet<>();
        names.add(e.id());
        names.add(e.display());
        names.add(e.id().substring(e.id().lastIndexOf('.') + 1));
        String g = e.group();
        int depth = 0;
        while (g != null && !g.isEmpty() && depth++ <= groups.size()) {
          names.add(g);
          Group gr = groups.get(g);
          g = gr == null ? null : gr.parent();
        }
        for (String n : names) {
          byName.computeIfAbsent(n, k -> new ArrayList<>()).add(e);
        }
      }
    }
    return byName.getOrDefault(scope, List.of());
  }

  private Set<String> linkedIds;

  private boolean linked(String id) {
    if (linkedIds == null) {
      linkedIds = new HashSet<>();
      for (Relation r : d.relations()) {
        linkedIds.add(r.left());
        linkedIds.add(r.right());
      }
    }
    return linkedIds.contains(id);
  }

  private boolean matches(Entity e, String scope) {
    if (scope.isEmpty()) {
      return true;
    }
    String low = scope.toLowerCase(Locale.ROOT);
    if (scope.startsWith("<<") && scope.endsWith(">>")) {
      String st = scope.substring(2, scope.length() - 2).strip();
      return e.stereotypes().stream().anyMatch(s -> s.text().equalsIgnoreCase(st));
    }
    if (KIND_WORDS.contains(low)) {
      return switch (low) {
        case "class" -> e.kind() == EntityKind.CLASS;
        case "interface" -> e.kind() == EntityKind.INTERFACE;
        case "enum" -> e.kind() == EntityKind.ENUM;
        case "abstract", "abstract class" -> e.kind() == EntityKind.ABSTRACT_CLASS;
        case "annotation" -> e.kind() == EntityKind.ANNOTATION;
        case "entity" -> e.kind() == EntityKind.ENTITY;
        case "exception" -> e.kind() == EntityKind.EXCEPTION;
        case "metaclass" -> e.kind() == EntityKind.METACLASS;
        case "stereotype" -> e.kind() == EntityKind.STEREOTYPE;
        case "struct" -> e.kind() == EntityKind.STRUCT;
        case "protocol" -> e.kind() == EntityKind.PROTOCOL;
        case "object" -> e.kind() == EntityKind.OBJECT;
        case "map" -> e.kind() == EntityKind.MAP;
        case "circle" -> e.kind() == EntityKind.CIRCLE;
        default -> e.kind() == EntityKind.DIAMOND;
      };
    }
    if (e.id().equals(scope) || e.display().equals(scope)) {
      return true;
    }
    String last = e.id().contains(".") ? e.id().substring(e.id().lastIndexOf('.') + 1) : e.id();
    if (last.equals(scope)) {
      return true;
    }
    // a package name hides its content
    String g = e.group();
    while (g != null && !g.isEmpty()) {
      if (g.equals(scope)) {
        return true;
      }
      Group gr = groups.get(g);
      g = gr == null ? null : gr.parent();
    }
    return false;
  }

  // ------------------------------------------------------------------ numbering

  private record Event(int line, int kind, int seq, String key) {}

  /**
   * The oracle numbers entities, packages, links and notes with one counter in creation order ({@code ent0001},
   * {@code lnk3}); an unnamed note takes one number for its generated name ({@code GMN2}) and one for itself, and a
   * note attached to something one more for the attachment.
   */
  private void number() {
    List<Event> ev = new ArrayList<>();
    int s = 0;
    for (Group g : d.groups()) {
      if (Regex.on(ANON_TAIL, g.id()).find()) {
        // an unnamed container takes a hidden number first, and is named after it (..N, graph-layout.md 19.6)
        ev.add(new Event(line(g.source()), 0, s++, "h:" + g.id()));
      }
      ev.add(new Event(line(g.source()), 0, s++, "g:" + g.id()));
    }
    for (Entity e : d.entities()) {
      ev.add(new Event(line(e.source()), 1, s++, "e:" + e.id()));
    }
    for (int i = 0; i < d.relations().size(); i++) {
      ev.add(new Event(line(d.relations().get(i).source()), 2, s++, "r:" + i));
    }
    for (int j = 0; j < d.associations().size(); j++) {
      ev.add(new Event(line(d.associations().get(j).source()), 2, s++, "a:" + j));
    }
    for (int i = 0; i < d.notes().size(); i++) {
      // a note on a member is drawn loose and takes no number (corpus cancer-common CancerLogicalModel_LM)
      // a note on a link is drawn inside its link and takes no number (class.md 15.5)
      if (!d.notes().get(i).member().isEmpty() || d.notes().get(i).onLink()) {
        continue;
      }
      ev.add(new Event(line(d.notes().get(i).source()), 3, s++, "n:" + i));
    }
    ev.sort((a, b) -> a.line() != b.line() ? Integer.compare(a.line(), b.line())
        : a.kind() != b.kind() ? Integer.compare(a.kind(), b.kind()) : Integer.compare(a.seq(), b.seq()));
    int n = 1;
    for (Event e : ev) {
      checkTime();
      if (e.key().startsWith("h:")) {
        n++;
      } else if (e.key().startsWith("n:")) {
        int idx = Integer.parseInt(e.key().substring(2));
        Note note = d.notes().get(idx);
        if (note.alias().isEmpty()) {
          noteNameNumber.put(idx, n++);
        }
        numbers.put(e.key(), n++);
        if (!note.target().isEmpty() || note.onLink()) {
          n++;
        }
      } else if (e.key().startsWith("a:")) {
        // an association class: one number unused, then the point, then its three links (corpus frankoemig
        // bloodpressure_cda, medtechlabel notation)
        int j = Integer.parseInt(e.key().substring(2));
        // (one more number when the pair had no link before: class.md 15.1)
        int extra = hangs(j) ? 0 : 1;
        numbers.put(e.key(), n);
        numbers.put("g:" + POINT + j, n + 1);
        numbers.put("r:a1:" + j, n + 2 + extra);
        numbers.put("r:a2:" + j, n + 3 + extra);
        numbers.put("r:a3:" + j, n + 4 + extra);
        n += 5 + extra;
      } else {
        if (e.key().startsWith("r:") && inverted(d.relations().get(Integer.parseInt(e.key().substring(2))))) {
          n++;
        }
        numbers.put(e.key(), n++);
      }
    }
  }

  /**
   * An up or left link is stored the other way round by the oracle: it takes one more number (its id is the
   * second) and its ends are listed swapped (corpus frankoemig base_model, medtechlabel abstractmodel).
   */
  static boolean inverted(Relation r) {
    return r.direction() == Relation.Direction.UP || r.direction() == Relation.Direction.LEFT;
  }

  private static int line(org.hl7.fhir.uml.source.SourceLine sl) {
    return sl == null ? Integer.MAX_VALUE : sl.line();
  }

  private static int sourceLine(org.hl7.fhir.uml.source.SourceLine sl) {
    return sl == null ? 0 : Math.max(0, sl.line() - 1);
  }

  // ------------------------------------------------------------------ building

  private final Map<String, EntityBox> boxes = new LinkedHashMap<>();
  private final Map<Integer, NoteBox> noteBoxes = new LinkedHashMap<>();
  private final Map<String, Integer> noteByAlias = new HashMap<>();
  private final Set<String> clusters = new HashSet<>();
  private final Map<String, TextLayout> clusterTitles = new HashMap<>();

  Body build() {
    // nothing is measured once the deadline has passed (decision 1406)
    checkDeadline();
    evaluateVisibility();
    number();
    double minW = look.resolver().number("minclasswidth", Selector.NONE).orElse(0);
    for (Entity e : d.entities()) {
      if (removed.contains(e.id())) {
        continue;
      }
      checkTime();
      EntityBox box = new EntityBox(e, look, m, hidden.get(e.id()), minW, objects);
      if (e.kind() == EntityKind.PORT) {
        // a port is laid out as a node of 12 on the rank axis; across it the square has 6 (left to right) or 2 (top to
        // bottom) to each side, which gives the 42 and 34 steps of the oracle (description.md 15.5)
        // and as wide as its label on the rank axis, so that a long label stays clear of its neighbours
        double lw = portLabel(e).width();
        box.width = d.leftToRight() ? Math.max(12, lw) : Math.max(16, lw);
        box.height = d.leftToRight() ? 24 : 12;
      }
      boxes.put(e.id(), box);
    }
    for (int i = 0; i < d.notes().size(); i++) {
      Note n = d.notes().get(i);
      if (!n.target().isEmpty() && removed.contains(n.target())) {
        continue;
      }
      noteBoxes.put(i, new NoteBox(n, look, m));
      if (!n.alias().isEmpty()) {
        noteByAlias.put(n.alias(), i);
      }
    }
    // packages that hold something become clusters
    for (Entity e : d.entities()) {
      if (boxes.containsKey(e.id())) {
        markClusters(e.group());
      }
    }
    for (Map.Entry<Integer, NoteBox> en : noteBoxes.entrySet()) {
      String g = noteGroup(d.notes().get(en.getKey()));
      if (g != null) {
        markClusters(g);
      }
    }
    LayoutGraph.Builder gb = LayoutGraph.builder();
    Set<String> attachmentItems = new HashSet<>();
    boolean topToBottomClass = !objects && !d.leftToRight();
    // declaration order: packages and entities interleaved by creation number
    List<String> order = new ArrayList<>(numbers.keySet());
    order.removeIf(k -> !k.startsWith("g:") && !k.startsWith("e:") && !k.startsWith("n:"));
    order.sort((a, b) -> Integer.compare(numbers.get(a), numbers.get(b)));
    orderPorts(order);
    for (String k : order) {
      if (k.startsWith("g:")) {
        Group g = groups.get(k.substring(2));
        if (g == null) {
          continue;
        }
        if (clusters.contains(g.id())) {
          TextLayout t = title(g);
          clusterTitles.put(g.id(), t);
          double tab = Math.max(t.height(), 16.488) + 6;
          String parent = g.parent().isEmpty() || !clusters.contains(g.parent()) ? null : "g:" + g.parent();
          if (g.kind() == GroupKind.COMPONENT) {
            gb.cluster(componentSpec(g, t, parent));
            continue;
          }
          // an unnamed container has no title row: 16 above its content like on the other sides (CMP-20)
          boolean untitled = Regex.on(ANON_TAIL, g.id()).find() && g.display().isBlank();
          gb.cluster(new ClusterSpec("g:" + g.id(), parent, untitled ? 16 : tab + 20.5, 16, 16, 16,
              untitled ? 0 : t.width() + 24, 0));
          if (topToBottomClass && g.kind() == GroupKind.PACKAGE) {
            attachmentItems.add(k);
          }
        } else if (!g.hasBody()) {
          // a package without braces is a node of its own
          gb.node(new NodeSpec("g:" + g.id(), 50.5, 39.5, null, clusterOf(g.parent())).withFlatFanBox(null));
        } else if (g.hasBody()) {
          // a package with empty braces, linked or not, is a leaf node of its own: its title in a tab, 20 wider than
          // the title (class.md 15.2; corpus frankoemig vital-signs-demo)
          TextLayout t = title(g);
          clusterTitles.put(g.id(), t);
          gb.node(new NodeSpec("g:" + g.id(), t.width() + 20, 52.977, null, clusterOf(g.parent())).withFlatFanBox(null));
        }
      } else if (k.startsWith("e:")) {
        String id = k.substring(2);
        EntityBox b = boxes.get(id);
        if (b == null) {
          continue;
        }
        Entity e = entities.get(id);
        NodeSpec spec = new NodeSpec("e:" + id, b.width, b.height,
            e.kind() == EntityKind.PORT ? org.hl7.fhir.uml.layout.NodeShape.PORT : b.shape(), clusterOf(e.group()));
        gb.node(switch (e.kind()) {
          // The circle is at (width / 2, 8). Its label is outside the measured slot.
          case CIRCLE -> spec.withFlatFanBox(topToBottomClass ? new Box(b.width / 2 - 9, -1, 18, 24) : null);
          case LOLLIPOP, DIAMOND, OTHER, PORT -> spec.withFlatFanBox(null);
          default -> spec;
        });
        if (topToBottomClass && entities.get(id).kind() == EntityKind.CLASS) {
          attachmentItems.add(k);
        }
      } else {
        int idx = Integer.parseInt(k.substring(2));
        NoteBox nb = noteBoxes.get(idx);
        Note n = d.notes().get(idx);
        if (nb == null || n.onLink()) {
          continue;
        }
        gb.node(new NodeSpec(noteNode(idx), nb.width, nb.height, null, clusterOf(noteGroup(n))).withFlatFanBox(null));
      }
    }
    // a note on a member takes no number but is still placed beside its class (drawn loose, outside any group)
    for (Map.Entry<Integer, NoteBox> en : noteBoxes.entrySet()) {
      Note n = d.notes().get(en.getKey());
      if (!n.member().isEmpty() && !n.onLink() && boxes.containsKey(n.target())) {
        NoteBox nb = en.getValue();
        gb.node(new NodeSpec(noteNode(en.getKey()), nb.width, nb.height, null,
            clusterOf(entities.get(n.target()).group())).withFlatFanBox(null));
      }
    }
    // relations
    List<String> drawn = new ArrayList<>();
    Map<Integer, Integer> linkNote = new HashMap<>();
    for (int i = 0; i < d.notes().size(); i++) {
      Note n = d.notes().get(i);
      if (n.onLink() && noteBoxes.containsKey(i)) {
        int rel = relationBefore(n);
        if (rel >= 0) {
          linkNote.put(rel, i);
        }
      }
    }
    for (Relation r : d.relations()) {
      for (String id : List.of(r.left(), r.right())) {
        String nn = node(id);
        if (nn != null && nn.startsWith("n:")) {
          noteLinkCount.merge(nn, 1, Integer::sum);
        }
      }
    }
    Map<Integer, Integer> replaced = associationTargets();
    // association classes whose pair was not linked before: the point and its three links stand where the statement
    // was written (class.md 15.1)
    List<Integer> standalone = new ArrayList<>();
    for (int j = 0; j < d.associations().size(); j++) {
      if (!hangs(j)) {
        standalone.add(j);
      }
    }
    int nextStandalone = 0;
    for (int i = 0; i < d.relations().size(); i++) {
      checkTime();
      while (nextStandalone < standalone.size()
          && line(d.associations().get(standalone.get(nextStandalone)).source()) < line(d.relations().get(i).source())) {
        addAssociation(gb, standalone.get(nextStandalone++), null, drawn);
      }
      Integer j = replaced.get(i);
      if (j == null) {
        addEdge(gb, String.valueOf(i), d.relations().get(i), linkNote.get(i), drawn);
        continue;
      }
      // the link of an association class is drawn through a point that the class hangs from
      addAssociation(gb, j, d.relations().get(i), drawn);
    }
    while (nextStandalone < standalone.size()) {
      addAssociation(gb, standalone.get(nextStandalone++), null, drawn);
    }
    // attached notes
    for (Map.Entry<Integer, NoteBox> en : noteBoxes.entrySet()) {
      Note n = d.notes().get(en.getKey());
      if (n.onLink() || n.target().isEmpty()) {
        continue;
      }
      String t = target(n.target());
      if (t == null) {
        continue;
      }
      Side side = switch (n.placement()) {
        case LEFT -> Side.LEFT;
        case TOP -> Side.TOP;
        case BOTTOM -> Side.BOTTOM;
        default -> Side.RIGHT;
      };
      gb.note(new NoteSpec(noteNode(en.getKey()), t, side));
    }
    LayoutGraph graph = gb.build();
    problems.addAll(graph.issues());
    LayoutOptions opt = LayoutOptions.defaults()
        .withDirection(d.leftToRight() ? Direction.LEFT_TO_RIGHT : Direction.TOP_TO_BOTTOM);
    if (!objects) {
      opt = opt.withLabelledRankGaps().withClassMemberRanking();
    }
    double nodesep = look.resolver().number("nodesep", Selector.NONE).orElse(-1);
    if (nodesep >= 1) {
      opt = opt.withNodeSep(nodesep);
    }
    double ranksep = look.resolver().number("ranksep", Selector.NONE).orElse(-1);
    if (ranksep >= 1) {
      opt = opt.withRankSep(ranksep);
    }
    if (limits != null) {
      long left = deadline - LayoutClock.nanoTime();
      if (left <= 0) {
        throw new BudgetExceeded();
      }
      opt = opt.withBudget(java.time.Duration.ofNanos(left));
    }
    LayoutResult lr = new LayeredLayoutEngine().layout(graph, opt, attachmentItems);
    // a layout that ran out of time is the budget error with no image, as on the class fallback (decision 1394); what
    // degrades within the budget (a size cap, a step's own time slice, a step that failed) is still drawn simply and
    // warned about
    checkDeadline();
    if (lr.degraded()) {
      problems.add("a step of the layout reached its limit; a simpler layout was used");
    }
    return draw(lr, drawn, linkNote);
  }

  /**
   * The point of association class {@code j} and its three links: the first two halves are the link the pair had before
   * ({@code before}), or plain associations when it had none; the third joins the class and is dotted as written.
   */
  private void addAssociation(LayoutGraph.Builder gb, int j, Relation before, List<String> drawn) {
    Association as = d.associations().get(j);
    String pt = POINT + j;
    gb.node(new NodeSpec("p:" + j, 4, 4, null, null).withFlatFanBox(null));
    Relation r = before != null ? before
        : new Relation(as.left(), as.right(), Relation.End.NONE, Relation.End.NONE, false, 2, null, false, false,
            Relation.Style.NONE, null, null, null, null, null, Relation.LabelArrow.NONE, false, as.source());
    Relation a1 = new Relation(r.left(), pt, r.leftEnd(), Relation.End.NONE, r.dotted(), r.length(),
        r.direction(), false, r.norank(), r.style(), r.leftLabel(), null, r.leftQualifier(), null, r.label(),
        r.labelArrow(), false, r.source());
    Relation a2 = new Relation(pt, r.right(), Relation.End.NONE, r.rightEnd(), r.dotted(), r.length(),
        r.direction(), false, r.norank(), r.style(), null, r.rightLabel(), null, r.rightQualifier(), null,
        Relation.LabelArrow.NONE, false, r.source());
    Relation a3 = new Relation(pt, as.via(), Relation.End.NONE, Relation.End.NONE, as.dotted(), 1, null, false,
        false, Relation.Style.NONE, null, null, null, null, as.label(), Relation.LabelArrow.NONE, false,
        as.source());
    addEdge(gb, "a1:" + j, a1, null, drawn);
    addEdge(gb, "a2:" + j, a2, null, drawn);
    addEdge(gb, "a3:" + j, a3, null, drawn);
  }

  private void markClusters(String g) {
    while (g != null && !g.isEmpty()) {
      Group gr = groups.get(g);
      if (gr == null || !gr.hasBody() && !gr.implicit()) {
        return;
      }
      clusters.add(g);
      g = gr.parent();
    }
  }

  private String clusterOf(String g) {
    return g == null || g.isEmpty() || !clusters.contains(g) ? null : "g:" + g;
  }

  /**
   * The package a note belongs to: the one whose block it was written in. A note written outside the block, even
   * one that names a member, stays outside (graph-layout.md 17.9); a note on a package sits beside it.
   */
  private String noteGroup(Note n) {
    if (!n.group().isEmpty()) {
      return n.group();
    }
    Group g = n.target().isEmpty() ? null : groups.get(n.target());
    if (g != null) {
      return g.parent().isEmpty() ? null : g.parent();
    }
    return null;
  }

  private String noteNode(int idx) {
    return "n:" + idx;
  }

  /** The layout node of a relation end: an entity, a floating note by alias, or a package node. */
  private String node(String id) {
    if (id.startsWith(POINT)) {
      return "p:" + id.substring(POINT.length());
    }
    if (boxes.containsKey(id)) {
      return "e:" + id;
    }
    Integer n = noteByAlias.get(id);
    if (n != null && noteBoxes.containsKey(n)) {
      return noteNode(n);
    }
    if (groups.containsKey(id)) {
      return "g:" + id;
    }
    return null;
  }

  private String target(String id) {
    if (boxes.containsKey(id)) {
      return "e:" + id;
    }
    if (groups.containsKey(id)) {
      return "g:" + id;
    }
    Integer n = noteByAlias.get(id);
    return n == null ? null : noteNode(n);
  }

  /** The relation a {@code note on link} belongs to: the last one written before it. */
  private int relationBefore(Note n) {
    int best = -1;
    int line = line(n.source());
    for (int i = 0; i < d.relations().size(); i++) {
      Relation r = d.relations().get(i);
      if (r.generated()) {
        continue;
      }
      if (line(r.source()) <= line) {
        best = i;
      }
    }
    return best;
  }

  // ------------------------------------------------------------------ components with ports (description.md 15.5)

  /** The ports of each component group, in declaration order. */
  private Map<String, List<Entity>> portsByGroup;

  private List<Entity> portsOf(String group) {
    if (portsByGroup == null) {
      portsByGroup = new HashMap<>();
      for (Entity e : d.entities()) {
        if (e.kind() == EntityKind.PORT && boxes.containsKey(e.id())) {
          portsByGroup.computeIfAbsent(e.group(), k -> new ArrayList<>()).add(e);
        }
      }
    }
    return portsByGroup.getOrDefault(group, List.of());
  }

  /**
   * The padding of a component cluster. With ports the cluster is as wide as its title plus 9 and the ports line the
   * first rank (left to right) or the last (top to bottom) of it; the outline is then drawn 3 (left to right) or 6
   * (top to bottom) inside the nodes' edge (see {@link #drawComponent}). Without ports it is a plain container.
   */
  private ClusterSpec componentSpec(Group g, TextLayout t, String parent) {
    double th = Math.max(t.height(), 16.488);
    String key = "g:" + g.id();
    if (portsOf(g.id()).isEmpty()) {
      return new ClusterSpec(key, parent, 26.5 + th, 16, 16, 16, Math.floor(t.width()) + 16, 0);
    }
    double w = Math.ceil(t.width() + 9);
    // a single port: the component is 67 high, the port 12 above its bottom edge and the title above it (graph-layout.md
    // 20.3: 67 for one port, 42 (n - 1) + 36 for n >= 2, which the 24 high ports 18 apart plus the padding give)
    return d.leftToRight() ? new ClusterSpec(key, parent, portsOf(g.id()).size() == 1 ? 37 : 6, 0, 0, 6, w + 3, 0)
        : new ClusterSpec(key, parent, 26.5 + th, 10, 10, 0, w, 0);
  }

  /**
   * The ports of a component are not linked to each other, so the engine places them by declaration (reversed left to
   * right) whatever their outside neighbours are. The oracle ranks the whole graph and keeps the ports in the order of
   * what they are linked to; the same is done here: a port goes before another when its neighbours were declared
   * earlier (ties keep the declaration order), and the slots in {@code order} are refilled to suit the engine.
   */
  private void orderPorts(List<String> order) {
    Map<String, List<Integer>> slots = new LinkedHashMap<>();
    for (int i = 0; i < order.size(); i++) {
      String k = order.get(i);
      if (k.startsWith("e:") && entities.get(k.substring(2)) != null
          && entities.get(k.substring(2)).kind() == EntityKind.PORT && boxes.containsKey(k.substring(2))) {
        slots.computeIfAbsent(entities.get(k.substring(2)).group(), x -> new ArrayList<>()).add(i);
      }
    }
    if (slots.values().stream().noneMatch(at -> at.size() > 1)) {
      return;
    }
    // the neighbours' numbers of every port, in one pass over the links (decision 1367: not one pass per port)
    Set<String> portIds = new HashSet<>();
    for (List<Integer> at : slots.values()) {
      for (int i : at) {
        portIds.add(order.get(i).substring(2));
      }
    }
    Map<String, double[]> sums = new HashMap<>();
    for (Relation r : d.relations()) {
      checkTime();
      for (int side = 0; side < 2; side++) {
        String id = side == 0 ? r.left() : r.right();
        String other = side == 0 ? r.right() : r.left();
        if (!portIds.contains(id) || side == 1 && r.left().equals(r.right())) {
          continue;
        }
        Integer num = endNumber(other);
        if (num != null) {
          double[] sc = sums.computeIfAbsent(id, x -> new double[2]);
          sc[0] += num;
          sc[1]++;
        }
      }
    }
    for (List<Integer> at : slots.values()) {
      if (at.size() < 2) {
        continue;
      }
      List<String> ports = new ArrayList<>();
      for (int i : at) {
        ports.add(order.get(i));
      }
      Map<String, Double> key = new HashMap<>();
      for (String pk : ports) {
        double[] sc = sums.get(pk.substring(2));
        key.put(pk, sc == null || sc[1] == 0 ? numbers.get(pk) : sc[0] / sc[1]);
      }
      List<String> sorted = new ArrayList<>(ports);
      sorted.sort((a, b) -> Double.compare(key.get(a), key.get(b)));
      if (d.leftToRight()) {
        java.util.Collections.reverse(sorted);
      }
      for (int j = 0; j < at.size(); j++) {
        order.set(at.get(j), sorted.get(j));
      }
    }
  }

  /** The laid-out boxes of the ports, by id (set before the clusters are drawn). */
  private final Map<String, Box> portBoxes = new HashMap<>();

  private org.hl7.fhir.uml.draw.Group drawComponent(Group g, Box b, TextLayout title, Markers markers) {
    double x = b.x();
    double y = b.y();
    double w = b.width();
    double h = b.height();
    List<Entity> ports = portsOf(g.id());
    if (!ports.isEmpty()) {
      if (d.leftToRight()) {
        // the outline is as wide as its title needs, whatever the labels need: the ports sit 3 inside its left edge,
        // or 16 when a label is wider than the title (two measured regimes, not one formula: description.md 15.5)
        double widest = 0;
        for (Entity e : ports) {
          widest = Math.max(widest, portLabel(e).width());
        }
        Box first = null;
        for (Entity e : ports) {
          first = portBoxes.get(e.id());
          if (first != null) {
            break;
          }
        }
        w = Math.ceil(title.width() + 9);
        if (first != null) {
          x = first.centerX() - (widest > title.width() ? 16 : 3);
        } else {
          x += 3;
        }
      } else {
        h -= 6;
      }
    }
    org.hl7.fhir.uml.draw.shapes.ContainerShapes.Outline o = org.hl7.fhir.uml.draw.shapes.ContainerShapes.outline(
        org.hl7.fhir.uml.draw.shapes.ContainerShapes.ContainerKind.COMPONENT, w, h, title.width(),
        look.componentFill(g), look.componentStroke(g), look.roundCorner());
    List<Element> els = new ArrayList<>(org.hl7.fhir.uml.draw.DisplayTransform.translate(o.elements(), x, y));
    els.addAll(TextDrawing.draw(title, x + (w - title.width()) / 2, y + o.titleBaseline() - 13.535,
        look.componentFontColour(g), m));
    return new org.hl7.fhir.uml.draw.Group(markers, null, els);
  }

  /**
   * A port: its label, then the 12 x 12 square. Left to right the first ceil(n / 2) labels of a component with n ports
   * are above the square and the rest below (a single port: below); top to bottom all are below (graph-layout.md 19.7).
   */
  private TextLayout portLabel(Entity e) {
    return TextBlockLayout.layout(CreoleParser.parseLabel(Guillemets.apply(e.display())), m,
        org.hl7.fhir.uml.text.LayoutOptions.of(look.nameFont(e), Align.CENTER));
  }

  /** Each port's {index along the border, sibling count}, sorted once per component (decision 1367). */
  private Map<String, int[]> portPlaces;

  /** Where port {@code e} sits among the ports of its component, top to bottom (ties keep declaration order). */
  private int[] portPlace(Entity e) {
    if (portPlaces == null) {
      portPlaces = new HashMap<>();
      for (Entity p : d.entities()) {
        if (p.kind() != EntityKind.PORT || portPlaces.containsKey(p.id())) {
          continue;
        }
        List<Entity> siblings = new ArrayList<>(portsOf(p.group()));
        siblings.sort((a, c) -> Double.compare(portBoxes.containsKey(a.id()) ? portBoxes.get(a.id()).y() : 0,
            portBoxes.containsKey(c.id()) ? portBoxes.get(c.id()).y() : 0));
        for (int i = 0; i < siblings.size(); i++) {
          checkTime();
          portPlaces.putIfAbsent(siblings.get(i).id(), new int[] {i, siblings.size()});
        }
        portPlaces.putIfAbsent(p.id(), new int[] {-1, siblings.size()});
      }
    }
    return portPlaces.getOrDefault(e.id(), new int[] {-1, 0});
  }

  private org.hl7.fhir.uml.draw.Group drawPort(Entity e, Box b, Markers markers) {
    double sx = b.x() + (b.width() - 12) / 2;
    double sy = d.leftToRight() ? b.y() + 6 : b.y();
    // above or below is decided by the place along the border (top to bottom), not the declaration order (ELGA
    // e-Medikation declares p4, p3, p2, p1 and the oracle puts the labels of the top two above)
    int[] place = portPlace(e);
    int index = place[0];
    int n = place[1];
    boolean above = d.leftToRight() && n > 1 && index < (n + 1) / 2;
    TextLayout t = portLabel(e);
    double ty = above ? sy - 12 - t.height() : sy + 12;
    List<Element> els = new ArrayList<>(TextDrawing.draw(t, sx + 6 - t.width() / 2, ty, look.nameColour(e, null), m));
    els.add(org.hl7.fhir.uml.draw.Rect.of(sx, sy, 12, 12, Paint.of("#F1F1F1"),
        Stroke.of(Paint.of("#181818"), 1.5)));
    return new org.hl7.fhir.uml.draw.Group(markers, null, els);
  }

  private TextLayout title(Group g) {
    String text = g.display() == null ? g.id() : g.display().strip();
    FontSpec f = g.kind() == GroupKind.COMPONENT ? look.componentFont(g) : look.packageFont(g.stereotypes());
    // a stereotype that selects no outline is written above the title in italics (corpus HL7-cz hdr composition)
    StringBuilder st = new StringBuilder();
    for (Stereotype s : g.stereotypes()) {
      if (!ClusterShape.isStyle(s.text().toLowerCase(java.util.Locale.ROOT)) && !s.text().isBlank()) {
        st.append("<i>\u00AB").append(s.text().strip()).append("\u00BB</i>\n");
      }
    }
    if (st.length() > 0) {
      String body = f.bold() ? "<b>" + Guillemets.apply(text) + "</b>" : Guillemets.apply(text);
      return TextBlockLayout.layout(CreoleParser.parseLabel(st + body), m,
          org.hl7.fhir.uml.text.LayoutOptions.of(f.withBold(false), Align.CENTER));
    }
    return TextBlockLayout.layout(CreoleParser.parseLabel(Guillemets.apply(text)), m,
        org.hl7.fhir.uml.text.LayoutOptions.of(f, Align.CENTER));
  }

  private TextLayout label(String text) {
    return LinkDrawing.labelLayout(text, look, m);
  }

  private List<Element> drawLabel(TextLayout t, double x, double y, Paint colour) {
    return LinkDrawing.drawLabel(t, x, y, colour, m);
  }

  private static Size size(TextLayout t) {
    return new Size(t.width(), t.height());
  }

  // ------------------------------------------------------------------ drawing

  private Body draw(LayoutResult lr, List<String> drawn, Map<Integer, Integer> linkNote) {
    List<Element> out = new ArrayList<>();
    for (Entity e : d.entities()) {
      Box pb = e.kind() == EntityKind.PORT ? lr.nodes().get("e:" + e.id()) : null;
      if (pb != null) {
        portBoxes.put(e.id(), pb);
      }
    }
    // clusters, outermost first (groups are listed parents first)
    for (Group g : d.groups()) {
      Box b = lr.clusters().get("g:" + g.id());
      if (b == null || !clusters.contains(g.id())) {
        continue;
      }
      Markers cm = Markers.of("cluster").qualifiedName(qname(g.id())).id(ent(numbers.get("g:" + g.id())))
          .sourceLine(sourceLine(g.source()));
      out.add(g.kind() == GroupKind.COMPONENT ? drawComponent(g, b, clusterTitles.get(g.id()), cm)
          : ClusterShape.draw(g, b, clusterTitles.get(g.id()), look, m, cm));
    }
    // nodes: those outside any package first, then package by package, each in creation order
    List<Drawn> nodes = new ArrayList<>();
    // package nodes (no braces)
    for (Group g : d.groups()) {
      Box b = lr.nodes().get("g:" + g.id());
      if (b == null || clusters.contains(g.id())) {
        continue;
      }
      // a braced package that a link ends at is drawn bare, with no entity group (corpus vital-signs-demo)
      Markers mk = g.hasBody() && g.stereotypes().stream().noneMatch(t -> ClusterShape.isStyle(t.text().toLowerCase(java.util.Locale.ROOT)))
          ? Markers.none()
          : Markers.of("entity").qualifiedName(qname(g.id()))
          .id(ent(numbers.get("g:" + g.id()))).sourceLine(sourceLine(g.source()));
      nodes.add(new Drawn(groupOrder(g.parent()), numbers.get("g:" + g.id()), ClusterShape.draw(g, b, title(g), look,
          m, mk, g.hasBody())));
    }
    // notes
    List<Element> loose = new ArrayList<>();
    for (Map.Entry<Integer, NoteBox> en : noteBoxes.entrySet()) {
      Note n = d.notes().get(en.getKey());
      if (n.onLink()) {
        continue;
      }
      if (!n.member().isEmpty()) {
        Box b = lr.nodes().get(noteNode(en.getKey()));
        Box eb = lr.nodes().get("e:" + n.target());
        EntityBox box = boxes.get(n.target());
        if (b != null && eb != null && box != null) {
          double cy = box.memberCentre(n.member());
          Box tip = null;
          if (cy >= 0) {
            double tx = b.right() <= eb.x() + 1 ? eb.x() + 5 : eb.right() - 5;
            tip = new Box(tx, eb.y() + cy, 0, 0);
          }
          loose.addAll(en.getValue().drawLoose(b, tip));
        }
        continue;
      }
      Box b = lr.nodes().get(noteNode(en.getKey()));
      if (b == null) {
        continue;
      }
      Box target = null;
      if (!n.target().isEmpty()) {
        String t = target(n.target());
        if (t != null && !t.startsWith("g:")) {
          target = lr.nodes().get(t);
        }
      } else if (!n.alias().isEmpty()) {
        target = linkedTarget(n.alias(), lr);
      }
      String name = noteName(en.getKey());
      Integer num = numbers.get("n:" + en.getKey());
      String ng = noteGroup(n);
      nodes.add(new Drawn(groupOrder(ng == null || !clusters.contains(ng) ? "" : ng), num == null ? 0 : num,
          en.getValue().draw(b, target, Markers.of("entity").qualifiedName(qname(name)).id(ent(num))
              .sourceLine(sourceLine(n.source())))));
    }
    // entities
    for (Entity e : d.entities()) {
      EntityBox eb = boxes.get(e.id());
      Box b = lr.nodes().get("e:" + e.id());
      if (eb == null || b == null || hiddenEntities.contains(e.id())) {
        continue;
      }
      checkTime();
      Integer num = numbers.get("e:" + e.id());
      Markers em = Markers.of("entity").qualifiedName(qname(e.id())).id(ent(num)).sourceLine(sourceLine(e.source()));
      nodes.add(new Drawn(groupOrder(e.group()), num == null ? 0 : num,
          e.kind() == EntityKind.PORT ? drawPort(e, b, em) : eb.draw(b.x(), b.y(), em)));
    }
    // the dot of an association class: a small filled circle in the arrow colour, listed among the entities by its number
    for (int j = 0; j < d.associations().size(); j++) {
      Box b = lr.nodes().get("p:" + j);
      Integer num = numbers.get("g:" + POINT + j);
      if (b != null && num != null) {
        Paint ac = look.arrowColour(List.of());
        nodes.add(new Drawn(-1, num, new org.hl7.fhir.uml.draw.Ellipse(b.centerX(), b.centerY(), 2, 2, ac,
            Stroke.of(ac, 1))));
      }
    }
    nodes.sort((p, q) -> p.group() != q.group() ? Integer.compare(p.group(), q.group())
        : Integer.compare(p.num(), q.num()));
    for (Drawn dn : nodes) {
      out.add(dn.element());
    }
    out.addAll(loose);
    // links
    for (String key : drawn) {
      checkTime();
      Relation r = relByKey.get(key);
      EdgeRoute route = lr.edges().get("r" + key);
      if (route == null || route.hidden() || route.path().isEmpty()) {
        continue;
      }
      Integer ln = key.indexOf(':') < 0 ? linkNote.get(Integer.parseInt(key)) : null;
      out.add(link(r, key, route, ln == null ? null : noteBoxes.get(ln)));
    }
    // notes attached to packages are joined by a dashed link
    for (Map.Entry<Integer, NoteBox> en : noteBoxes.entrySet()) {
      Note n = d.notes().get(en.getKey());
      if (n.onLink() || n.target().isEmpty() || !groups.containsKey(n.target()) || entities.containsKey(n.target())) {
        continue;
      }
      Box nb = lr.nodes().get(noteNode(en.getKey()));
      Box cb = lr.clusters().get("g:" + n.target());
      if (nb == null || cb == null) {
        continue;
      }
      int num = numbers.get("n:" + en.getKey()) + 1;
      PathData p = new PathData();
      Coord a = border(cb, nb);
      Coord b = border(nb, cb);
      p.moveTo(a.x(), a.y()).cubicTo((2 * a.x() + b.x()) / 3, (2 * a.y() + b.y()) / 3, (a.x() + 2 * b.x()) / 3,
          (a.y() + 2 * b.y()) / 3, b.x(), b.y());
      Markers mk = Markers.of("link").ends(ent(numbers.get("g:" + n.target())), ent(numbers.get("n:" + en.getKey())))
          .id("lnk" + num).linkType("association");
      out.add(new org.hl7.fhir.uml.draw.Group(mk, null, List.of(new PathShape(p, Paint.NONE,
          Stroke.dashed(look.arrowColour(List.of()), look.arrowThickness(), 7, 7)))));
    }
    boolean emptyDiagram = d.entities().isEmpty() && d.relations().isEmpty() && d.groups().isEmpty()
        && d.notes().isEmpty() && d.associations().isEmpty();
    // a diagram with nothing in it is a 10 x 10 canvas (errors.md 9)
    double w = emptyDiagram ? 10 : Math.max(1, lr.width());
    double h = emptyDiagram ? 10 : Math.max(1, lr.height());
    // scale N width divides by the unrounded size (spec scale 3.1)
    return new Body(out, w, h, emptyDiagram ? 10 : Math.max(1, lr.exactWidth()),
        emptyDiagram ? 10 : Math.max(1, lr.exactHeight()));
  }

  private record Drawn(int group, int num, Element element) {}

  /** Position of a package in declaration order; -1 for the top level. */
  private int groupOrder(String id) {
    if (id == null || id.isEmpty()) {
      return -1;
    }
    for (int i = 0; i < d.groups().size(); i++) {
      if (d.groups().get(i).id().equals(id)) {
        return i;
      }
    }
    return -1;
  }

  /** Prefix of the id of an association class's point. */
  private static final String POINT = "\u0001point:";

  /** Effective relations by key: the written ones by index, and the three links of each association class. */
  private final Map<String, Relation> relByKey = new HashMap<>();

  /**
   * For each association class (by index), the relation it hangs from: the last one written before it between the
   * same two classes, in either direction. Relation index to association index.
   */
  private Map<Integer, Integer> associationTargets() {
    if (assocTargets != null) {
      return assocTargets;
    }
    // the relations of each pair of classes (either direction), in written order: each association class looks only at
    // the relations of its own pair, and the answer is kept, not recomputed per association (decision 1345)
    Map<Pair, List<Integer>> byPair = new HashMap<>();
    for (int i = 0; d.associations().size() > 0 && i < d.relations().size(); i++) {
      checkTime();
      Relation r = d.relations().get(i);
      byPair.computeIfAbsent(new Pair(r.left(), r.right()), k -> new ArrayList<>()).add(i);
    }
    Map<Integer, Integer> out = new HashMap<>();
    Set<Integer> hanging = new HashSet<>();
    for (int j = 0; j < d.associations().size(); j++) {
      checkTime();
      Association as = d.associations().get(j);
      List<Integer> candidates = byPair.get(new Pair(as.left(), as.right()));
      if (candidates == null) {
        continue;
      }
      int at = line(as.source());
      int best = -1;
      for (int c = candidates.size() - 1; c >= 0; c--) {
        int i = candidates.get(c);
        if (!out.containsKey(i) && line(d.relations().get(i).source()) <= at) {
          best = i;
          break;
        }
      }
      if (best >= 0) {
        out.put(best, j);
        hanging.add(j);
      }
    }
    assocHanging = hanging;
    assocTargets = out;
    return out;
  }

  private Map<Integer, Integer> assocTargets;
  private Set<Integer> assocHanging;

  /** True when association class {@code j} hangs from a link the pair had before. */
  private boolean hangs(int j) {
    associationTargets();
    return assocHanging.contains(j);
  }

  /**
   * One key for a pair of classes, whichever end is written first. No text is built per relation (decision 1406: the
   * ids of classes in a package of a long name are long, and a joined key copied them for every link).
   */
  private record Pair(String a, String b) implements Comparable<Pair> {
    @Override
    public boolean equals(Object o) {
      return o instanceof Pair p && (a.equals(p.a) && b.equals(p.b) || a.equals(p.b) && b.equals(p.a));
    }

    @Override
    public int hashCode() {
      return a.hashCode() + b.hashCode();
    }

    /** The order of the pairs' (smaller, larger) ends, consistent with {@link #equals}; for colliding hashes only. */
    @Override
    public int compareTo(Pair p) {
      String lo = a.compareTo(b) <= 0 ? a : b;
      String hi = lo == a ? b : a;
      String plo = p.a.compareTo(p.b) <= 0 ? p.a : p.b;
      String phi = plo == p.a ? p.b : p.a;
      int c = lo.compareTo(plo);
      return c != 0 ? c : hi.compareTo(phi);
    }
  }

  /** A one-dash link (or a left/right hint) keeps its ends on one rank. */
  private static boolean isFlat(Relation r) {
    return r.direction() == Relation.Direction.LEFT || r.direction() == Relation.Direction.RIGHT
        || r.direction() == null && r.length() <= 1;
  }

  private void addEdge(LayoutGraph.Builder gb, String key, Relation r, Integer noteIdx, List<String> drawn) {
    checkTime();
    relByKey.put(key, r);
    String a = node(r.left());
    String b = node(r.right());
    if (a == null || b == null) {
      return;
    }
    Size label = null;
    if (r.label() != null && !r.label().isEmpty()) {
      TextLayout t = label(r.label());
      label = new Size(t.width(), t.height());
    }
    if (noteIdx != null) {
      // a note on the link sits in the rank gap with the edge's own label above it (graph-layout.md 17.7); its drawn
      // box is whole pixels wide and high
      NoteBox nb = noteBoxes.get(noteIdx);
      double nw = Math.floor(nb.width) + (isFlat(r) || d.leftToRight() ? 6.1 : 2);
      label = new Size(Math.max(label == null ? 0 : label.width(), nw),
          (label == null ? 0 : label.height() + 1.7) + nb.height + 6);
    }
    Size tail = r.leftLabel() == null || r.leftLabel().isEmpty() ? null : size(label(r.leftLabel()));
    Size head = r.rightLabel() == null || r.rightLabel().isEmpty() ? null : size(label(r.rightLabel()));
    Hint hint = r.direction() == null ? Hint.NONE : switch (r.direction()) {
      case UP -> Hint.UP;
      case DOWN -> Hint.DOWN;
      case LEFT -> Hint.LEFT;
      case RIGHT -> Hint.RIGHT;
    };
    // a floating note linked once points at its partner; linked more often, its links are drawn as such
    // (features CLS-21 f/g against LAY-14 q, corpus dicom-sr dicom_sr_device)
    boolean noteEnd = pointerNote(a) || pointerNote(b);
    if (noteEnd) {
      gb.pointer(new NoteSpec(pointerNote(a) ? a : b, pointerNote(a) ? b : a, Side.RIGHT));
    }
    gb.edge(new EdgeSpec("r" + key, a, b, Math.max(0, r.length() - 1), hint, r.hidden(), noteEnd ? null : label,
        noteEnd ? null : tail, noteEnd ? null : head, LinkDrawing.inset(r.leftEnd()),
        LinkDrawing.inset(r.rightEnd())).withNoteLabel(noteIdx != null)
        // Map-row links have the shaft of an ordinary dependency in a flat fan (OBJ-03/n).
        .withFlatFanInsets(LinkDrawing.flatFanInset(r.leftEnd()),
            LinkDrawing.flatFanInset(objects && r.generated() ? Relation.End.ARROW : r.rightEnd())));
    if (!r.hidden() && !noteEnd && !hiddenEntities.contains(r.left()) && !hiddenEntities.contains(r.right())) {
      drawn.add(key);
    }
  }

  private final Map<String, Integer> noteLinkCount = new HashMap<>();

  private boolean pointerNote(String node) {
    return node.startsWith("n:") && noteLinkCount.getOrDefault(node, 0) == 1;
  }

  /** The node a floating note is joined to by a relation, for its pointer. */
  private Box linkedTarget(String alias, LayoutResult lr) {
    Integer idx = noteByAlias.get(alias);
    if (idx == null || !pointerNote(noteNode(idx))) {
      return null;
    }
    for (Relation r : d.relations()) {
      String other = r.left().equals(alias) ? r.right() : r.right().equals(alias) ? r.left() : null;
      if (other != null) {
        String t = node(other);
        if (t != null) {
          return lr.nodes().get(t);
        }
      }
    }
    return null;
  }

  private String noteName(int idx) {
    Note n = d.notes().get(idx);
    // the name is qualified by the package block the note is written in, not by its target's package (corpus
    // pharm-mm dependencies: a note on a class of EU written after the blocks is plain GMN16)
    String g = n.group();
    String prefix = g.isEmpty() ? "" : g + ".";
    if (!n.alias().isEmpty()) {
      return prefix + n.alias();
    }
    Integer k = noteNameNumber.get(idx);
    return prefix + "GMN" + (k == null ? idx : k);
  }

  private static String ent(Integer n) {
    return String.format(Locale.ROOT, "ent%04d", n == null ? 0 : n);
  }

  /** The point on {@code from}'s outline facing {@code to}. */
  private static Coord border(Box from, Box to) {
    double cx = to.centerX();
    double cy = to.centerY();
    if (to.x() >= from.right()) {
      return new Coord(from.right(), clamp(cy, from.y(), from.bottom()));
    }
    if (to.right() <= from.x()) {
      return new Coord(from.x(), clamp(cy, from.y(), from.bottom()));
    }
    if (to.y() >= from.bottom()) {
      return new Coord(clamp(cx, from.x(), from.right()), from.bottom());
    }
    return new Coord(clamp(cx, from.x(), from.right()), from.y());
  }

  static double clamp(double v, double lo, double hi) {
    return Math.max(lo, Math.min(hi, v));
  }

  private org.hl7.fhir.uml.draw.Group link(Relation r, String i, EdgeRoute route, NoteBox note) {
    String e1 = ent(endNumber(r.left()));
    String e2 = ent(endNumber(r.right()));
    Markers mk = (inverted(r) ? Markers.of("link").ends(e2, e1) : Markers.of("link").ends(e1, e2))
        .id("lnk" + numbers.get("r:" + i));
    String type = objects && r.generated() ? "dependency" : LinkDrawing.linkType(r.leftEnd(), r.rightEnd());
    if (type != null) {
      mk.linkType(type);
    }
    Relation.Style st = r.style();
    Paint colour = look.arrowColour(List.of());
    if (!st.colour().isEmpty()) {
      Paint p = ClassLook.parsePaint(st.colour());
      if (p != null) {
        colour = p.isGradient() ? Paint.of(p.text()) : p;
      }
    }
    double width = look.arrowThickness();
    if (st.bold()) {
      width = 2;
    }
    if (st.thickness() > 0) {
      width = st.thickness();
    }
    double[] dash = null;
    if (r.dotted() || st.dashed()) {
      dash = new double[] {7, 7};
    }
    if (st.dotted()) {
      dash = new double[] {1, 3};
    }
    Relation.End rightGlyph = route.flatFan() && objects && r.generated() ? Relation.End.ARROW : r.rightEnd();
    List<Element> els = new ArrayList<>(LinkDrawing.drawRoute(r.leftEnd(), rightGlyph, route, colour, width, dash,
        inverted(r)));
    Paint fc = look.arrowFontColour();
    if (note != null && route.label() != null) {
      Box lb = route.label();
      boolean above = isFlat(r) || d.leftToRight();
      double nw = Math.floor(note.width);
      double nh = Math.floor(note.height);
      double nx = above ? Math.round(lb.centerX() - nw / 2) : Math.round(lb.x() + 3);
      double ny = above ? Math.round(lb.y() + 2.3) : Math.round(lb.bottom() - 3 - note.height);
      if (r.label() != null && !r.label().isEmpty()) {
        // the edge's own label is centred above the note
        TextLayout t = label(r.label());
        els.addAll(drawLabel(t, nx + (note.width - t.width()) / 2, lb.y(), fc));
      }
      els.addAll(note.drawPlain(new Box(nx, ny, nw, nh)));
    } else if (r.label() != null && !r.label().isEmpty() && route.label() != null) {
      els.addAll(drawLabel(label(r.label()), route.label().x(), route.label().y(), fc));
    }
    List<Element> head = new ArrayList<>();
    List<Element> tail = new ArrayList<>();
    if (r.rightLabel() != null && !r.rightLabel().isEmpty() && route.headLabel() != null) {
      head = drawLabel(label(r.rightLabel()), route.headLabel().x(), route.headLabel().y(), fc);
    }
    if (r.leftLabel() != null && !r.leftLabel().isEmpty() && route.tailLabel() != null) {
      tail = drawLabel(label(r.leftLabel()), route.tailLabel().x(), route.tailLabel().y(), fc);
    }
    // the oracle lists the label at its own head end first; an inverted link has the written left end there
    // (corpus nuts-foundation authorization-model-nictiz)
    els.addAll(inverted(r) ? tail : head);
    els.addAll(inverted(r) ? head : tail);
    return new org.hl7.fhir.uml.draw.Group(mk, null, els);
  }

  /** The creation numbers of link ends by id, each looked up once (see {@link #endNumber}). */
  private final Map<String, Integer> endNumbers = new HashMap<>();

  /**
   * The creation number of the entity, note or group {@code id} at a link end, or null. Kept per id: the key of
   * {@link #numbers} is built from the id, and the ids of a package of a long name are long, so building it for every
   * link copied them each time (decision 1406). Read only after {@link #number()}.
   */
  private Integer endNumber(String id) {
    if (endNumbers.containsKey(id)) {
      return endNumbers.get(id);
    }
    Integer n = numbers.get(numberKey(id));
    endNumbers.put(id, n);
    return n;
  }

  private String numberKey(String id) {
    if (entities.containsKey(id)) {
      return "e:" + id;
    }
    Integer n = noteByAlias.get(id);
    if (n != null) {
      return "n:" + n;
    }
    return "g:" + id;
  }

  /** An unnamed container's id segment as the parser writes it: {@code #k#}. */
  private static final Pattern ANON_SEGMENT = Regex.compile("#\\d+#");
  private static final Pattern ANON_TAIL = Regex.compile("#\\d+#$");

  /**
   * The qualified name of an id: every unnamed container segment becomes {@code ..N}, N the hidden number taken just
   * before the container's own (nested: {@code ..1...4}), then {@link #qn}.
   */
  private String qname(String id) {
    Matcher m = Regex.on(ANON_SEGMENT, id);
    StringBuilder b = new StringBuilder();
    int last = 0;
    while (m.find()) {
      Integer num = numbers.get("g:" + id.substring(0, m.end()));
      b.append(id, last, m.start()).append("..").append(num == null ? 0 : num - 1);
      last = m.end();
    }
    return qn(b.append(id, last, id.length()).toString());
  }

  /** The oracle's qualified name: letters, digits, underscore, space, dot and hyphen stay; anything else is a dot. */
  static String qn(String id) {
    StringBuilder b = new StringBuilder();
    id.codePoints().forEach(c -> b.append(c < 128 && (Character.isLetterOrDigit(c) || "_ .-".indexOf(c) >= 0)
        ? (char) c : '.'));
    return b.toString();
  }
}
