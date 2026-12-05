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
package org.hl7.fhir.uml.conformance.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.hl7.fhir.uml.conformance.svg.Box;
import org.hl7.fhir.uml.conformance.svg.SvgExtractor;
import org.hl7.fhir.uml.conformance.svg.SvgModel;
import org.hl7.fhir.uml.layout.ClusterSpec;
import org.hl7.fhir.uml.layout.Direction;
import org.hl7.fhir.uml.layout.EdgeRoute;
import org.hl7.fhir.uml.layout.EdgeSpec;
import org.hl7.fhir.uml.layout.Hint;
import org.hl7.fhir.uml.layout.LayeredLayoutEngine;
import org.hl7.fhir.uml.layout.LayoutGraph;
import org.hl7.fhir.uml.layout.LayoutOptions;
import org.hl7.fhir.uml.layout.LayoutResult;
import org.hl7.fhir.uml.layout.NodeSpec;
import org.hl7.fhir.uml.layout.Size;
import org.junit.jupiter.api.Test;

/**
 * Fidelity of the layout engine against the stored official output of the layout, class and object probes, judged by
 * the graph invariants of graph-layout.md section 13 the way decision 0003 sets the graph-family T2 bar: our drawing
 * may not break an invariant that the official drawing keeps. Node, label and cluster-title sizes are taken from the
 * official SVG, so only the layout differs. The oracle is never run. A block with a statement the reduced reader does
 * not know (a note on a link among them) is skipped and counted.
 */
class LayoutFidelityTest {

  static Path repoRoot() {
    Path p = Paths.get("").toAbsolutePath();
    while (p != null && !Files.isDirectory(p.resolve("testdata").resolve("features"))) {
      p = p.getParent();
    }
    return p;
  }

  /** One probe block checked: its id and our new violations. */
  record Outcome(String id, List<String> violations) {}

  static List<Outcome> runFolder(Path folder, List<String> skipped) throws IOException {
    List<Outcome> out = new ArrayList<>();
    Path src = folder.resolve("case.puml");
    if (!Files.isRegularFile(src)) {
      return out;
    }
    for (ProbeGraph pg : ProbeGraph.read(Files.readString(src, StandardCharsets.UTF_8))) {
      String id = folder.getFileName() + "/" + pg.name;
      Path svg = folder.resolve("official").resolve(pg.name + ".svg");
      if (pg.unsupported != null || !Files.isRegularFile(svg)) {
        skipped.add(id + ": " + (pg.unsupported != null ? pg.unsupported : "no official svg"));
        continue;
      }
      SvgModel m = SvgExtractor.extract(svg);
      GraphDrawing official = GraphDrawing.fromSvg(m);
      Outcome o = check(id, pg, m, official, skipped);
      if (o != null) {
        out.add(o);
      }
    }
    return out;
  }

  static Outcome check(String id, ProbeGraph pg, SvgModel m, GraphDrawing official, List<String> skipped) {
    // implicit nodes
    for (ProbeGraph.Rel r : pg.rels) {
      for (String n : new String[] {r.from(), r.to()}) {
        if (pg.resolve(n) == null && official.nodes.containsKey(n)) {
          pg.nodes.put(n, null);
        }
      }
    }
    LayoutGraph.Builder b = LayoutGraph.builder();
    for (Map.Entry<String, String> c : pg.clusters.entrySet()) {
      Box cb = official.clusters.get(c.getKey());
      if (cb == null) {
        skipped.add(id + ": cluster not drawn " + c.getKey());
        return null;
      }
      double title = titleWidth(m, c.getKey());
      b.cluster(ClusterSpec.of(c.getKey(), c.getValue()).withMinSize(title > 0 ? title + 16 : 0, 0));
    }
    for (Map.Entry<String, String> n : pg.nodes.entrySet()) {
      Box nb = official.nodes.get(n.getKey());
      if (nb == null) {
        skipped.add(id + ": node not drawn " + n.getKey());
        return null;
      }
      b.node(new NodeSpec(n.getKey(), nb.w(), nb.h(), null, n.getValue()));
    }
    // notes: the k-th note of the source is the k-th GMN entity of the official output
    List<String> gmn = new ArrayList<>();
    for (String n : official.nodes.keySet()) {
      if (n.substring(n.lastIndexOf('.') + 1).startsWith("GMN")) {
        gmn.add(n);
      }
    }
    if (gmn.size() != pg.notes.size()) {
      skipped.add(id + ": notes do not match");
      return null;
    }
    for (int i = 0; i < pg.notes.size(); i++) {
      String[] note = pg.notes.get(i);
      String target = pg.resolve(note[1]);
      String q = gmn.get(i);
      Box nb = noteBody(m, q, official.nodes.get(q));
      official.nodes.put(q, nb);
      if (target == null) {
        skipped.add(id + ": note target " + note[1]);
        return null;
      }
      b.node(new NodeSpec(q, nb.w(), nb.h(), null, GraphDrawing.containerOf(q)));
      b.note(new org.hl7.fhir.uml.layout.NoteSpec(q, target,
          org.hl7.fhir.uml.layout.Side.valueOf(note[0].toUpperCase(java.util.Locale.ROOT))));
    }
    List<Constraint> constraints = new ArrayList<>();
    Map<String, Integer> used = new TreeMap<>();
    int k = 0;
    for (ProbeGraph.Rel r : pg.rels) {
      String a = pg.resolve(r.from());
      String c = pg.resolve(r.to());
      if (a == null || c == null) {
        skipped.add(id + ": unknown end in " + r);
        return null;
      }
      Hint hint = r.hint() == null ? Hint.NONE : Hint.valueOf(r.hint().toUpperCase(java.util.Locale.ROOT));
      EdgeSpec e = EdgeSpec.of("e" + k++, a, c).withMinLength(Math.max(0, r.length() - 1)).withHint(hint)
          .withHidden(r.hidden());
      if (!r.hidden()) {
        GraphDrawing.Link link = findLink(official, a, c, used);
        if (link == null) {
          skipped.add(id + ": link not drawn " + a + " -> " + c);
          return null;
        }
        Box[] lb = labelBoxes(m, link, r);
        e = e.withLabel(size(lb[0])).withEndLabels(size(lb[1]), size(lb[2])).withInsets(0, 5);
      }
      b.edge(e);
      if (!a.equals(c)) {
        Constraint.Kind kind;
        if (hint != Hint.NONE) {
          kind = Constraint.Kind.valueOf(hint.name());
        } else {
          kind = r.length() <= 1 ? Constraint.Kind.SAME_RANK : Constraint.Kind.FORWARD;
        }
        constraints.add(new Constraint(a, c, kind, r.length() - 1));
      }
    }
    LayoutOptions opts = LayoutOptions.defaults()
        .withDirection(pg.ltr ? Direction.LEFT_TO_RIGHT : Direction.TOP_TO_BOTTOM);
    if (pg.nodeSep != null) {
      opts = opts.withNodeSep(pg.nodeSep);
    }
    if (pg.rankSep != null) {
      opts = opts.withRankSep(pg.rankSep);
    }
    LayoutGraph g = b.build();
    LayoutResult res = new LayeredLayoutEngine().layout(g, opts);
    GraphDrawing ours = toDrawing(g, res);
    if (System.getProperty("fidelity.debug") != null && id.contains(System.getProperty("fidelity.debug"))) {
      System.out.printf("%s official %.0f x %.0f, ours %.0f x %.0f, ranks official %d ours %d%n", id, official.width,
          official.height, ours.width, ours.height,
          GraphInvariants.ranks(official, pg.ltr).values().stream().mapToInt(i -> i).max().orElse(0),
          GraphInvariants.ranks(ours, pg.ltr).values().stream().mapToInt(i -> i).max().orElse(0));
      official.nodes.forEach((nm, v) -> System.out.println("   " + nm + " off " + v + " ours " + ours.nodes.get(nm)));
    }
    if (System.getProperty("fidelity.ranks") != null) {
      Map<String, Integer> ro = GraphInvariants.ranks(official, pg.ltr);
      Map<String, Integer> ru = GraphInvariants.ranks(ours, pg.ltr);
      boolean same = true;
      for (Map.Entry<String, Integer> en : ro.entrySet()) {
        same &= en.getValue().equals(ru.get(en.getKey()));
      }
      if (!same) {
        System.out.println("RANKDIFF " + id + " official " + ro + " ours " + ru);
        if (System.getProperty("fidelity.ranks").equals("boxes")) {
          official.nodes.forEach((nm, v) -> System.out.println("   " + nm + " off " + v + " ours " + ours.nodes.get(nm)));
        }
      }
    }
    return new Outcome(id, GraphInvariants.newViolations(official, ours, constraints, pg.ltr));
  }

  /** The note's body: the outline's bounding box without the pointer's apex (the point farthest from the rest). */
  static Box noteBody(SvgModel m, String name, Box fallback) {
    for (int i = 0; i < m.objects.size(); i++) {
      if (!m.objects.get(i).name().equals(name)) {
        continue;
      }
      for (SvgModel.Shape sh : m.shapes) {
        if (sh.owner() != i || !sh.kind().equals("path") || sh.poly().length < 8) {
          continue;
        }
        double[] p = sh.poly();
        int n = p.length / 2;
        double cx = 0;
        double cy = 0;
        for (int k = 0; k < n; k++) {
          cx += p[2 * k] / n;
          cy += p[2 * k + 1] / n;
        }
        int far = 0;
        double best = -1;
        for (int k = 0; k < n; k++) {
          double d = Math.hypot(p[2 * k] - cx, p[2 * k + 1] - cy);
          if (d > best) {
            best = d;
            far = k;
          }
        }
        double x0 = Double.MAX_VALUE;
        double y0 = Double.MAX_VALUE;
        double x1 = -Double.MAX_VALUE;
        double y1 = -Double.MAX_VALUE;
        for (int k = 0; k < n; k++) {
          if (k == far) {
            continue;
          }
          x0 = Math.min(x0, p[2 * k]);
          y0 = Math.min(y0, p[2 * k + 1]);
          x1 = Math.max(x1, p[2 * k]);
          y1 = Math.max(y1, p[2 * k + 1]);
        }
        return new Box(x0, y0, x1 - x0, y1 - y0);
      }
    }
    return fallback;
  }

  static Size size(Box b) {
    return b == null ? null : new Size(b.w(), b.h());
  }

  static double titleWidth(SvgModel m, String cluster) {
    for (int i = 0; i < m.objects.size(); i++) {
      SvgModel.Obj o = m.objects.get(i);
      if (o.kind().equals("cluster") && o.name().equals(cluster)) {
        double w = 0;
        for (SvgModel.Text t : m.texts) {
          if (t.owner() == i) {
            w = Math.max(w, t.box().w());
          }
        }
        return w;
      }
    }
    return 0;
  }

  static GraphDrawing.Link findLink(GraphDrawing d, String a, String b, Map<String, Integer> used) {
    String key = a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    int skip = used.getOrDefault(key, 0);
    for (GraphDrawing.Link l : d.links) {
      boolean match = (l.from().equals(a) && l.to().equals(b)) || (l.from().equals(b) && l.to().equals(a));
      if (match && skip-- == 0) {
        used.merge(key, 1, Integer::sum);
        return l;
      }
    }
    return null;
  }

  /** Middle label box (union of the texts that are not end labels), tail and head label boxes. */
  static Box[] labelBoxes(SvgModel m, GraphDrawing.Link link, ProbeGraph.Rel r) {
    Box mid = null;
    Box tail = null;
    Box head = null;
    int li = link.object();
    for (SvgModel.Text t : m.texts) {
      if (t.owner() != li) {
        continue;
      }
      String s = t.text().trim();
      if (r.tailLabel() != null && tail == null && s.equals(r.tailLabel().trim())) {
        tail = t.box();
      } else if (r.headLabel() != null && head == null && s.equals(r.headLabel().trim())) {
        head = t.box();
      } else if (r.label() != null) {
        mid = mid == null ? t.box() : mid.union(t.box());
      }
    }
    return new Box[] {mid, tail, head};
  }

  static GraphDrawing toDrawing(LayoutGraph g, LayoutResult r) {
    GraphDrawing d = new GraphDrawing();
    d.width = r.width();
    d.height = r.height();
    r.nodes().forEach((k, v) -> d.nodes.put(k, box(v)));
    r.clusters().forEach((k, v) -> d.clusters.put(k, box(v)));
    for (EdgeSpec e : g.edges()) {
      EdgeRoute route = r.edges().get(e.id());
      if (route.hidden()) {
        continue;
      }
      List<Box> labels = new ArrayList<>();
      for (org.hl7.fhir.uml.layout.Box lb : new org.hl7.fhir.uml.layout.Box[] {route.label(), route.tailLabel(),
          route.headLabel()}) {
        if (lb != null) {
          labels.add(box(lb));
        }
      }
      d.links.add(new GraphDrawing.Link(e.from(), e.to(), route.sampled(8), labels, -1));
    }
    return d;
  }

  static Box box(org.hl7.fhir.uml.layout.Box b) {
    return new Box(b.x(), b.y(), b.width(), b.height());
  }

  @Test
  void probesKeepTheOfficialInvariants() throws IOException {
    Path root = repoRoot();
    assertTrue(root != null, "repository root not found");
    List<Outcome> all = new ArrayList<>();
    List<String> skipped = new ArrayList<>();
    for (String family : new String[] {"layout", "class", "object"}) {
      Path dir = root.resolve("testdata/features").resolve(family);
      if (!Files.isDirectory(dir)) {
        continue;
      }
      try (Stream<Path> s = Files.list(dir)) {
        for (Path f : s.sorted().toList()) {
          all.addAll(runFolder(f, skipped));
        }
      }
    }
    Map<String, Integer> byInvariant = new TreeMap<>();
    for (Outcome o : all) {
      for (String v : o.violations()) {
        byInvariant.merge(v.substring(0, v.indexOf(' ')), 1, Integer::sum);
      }
    }
    List<String> failures = judge(all, PENDING);
    long clean = all.stream().filter(o -> o.violations().isEmpty()).count();
    System.out.printf("layout fidelity: %d probe blocks checked, %d clean, %d skipped; new violations by invariant %s%n",
        all.size(), clean, skipped.size(), byInvariant);
    // the reduced probe reader has no statement for a note on a link (its size and place come from the renderer's own
    // note box), so those blocks are not judged here: the renderer-level checks of the LAY-26 feature cases and the
    // unit tests of decision 1337 cover them; the count is printed so the skipped part stays visible (round 3 review)
    long noteOnLink = skipped.stream().filter(x -> x.startsWith("LAY-26-note-on-link/")).count();
    System.out.printf("  of the skipped blocks, %d are note-on-link blocks (LAY-26)%n", noteOnLink);
    failures.forEach(f -> System.out.println("  " + f));
    if (System.getProperty("fidelity.pending") != null) {
      long pending = all.stream().filter(o -> PENDING.containsKey(o.id())).count();
      long pendingClean = all.stream()
          .filter(o -> PENDING.containsKey(o.id()) && o.violations().isEmpty()).count();
      System.out.printf("pending probe blocks: %d, clean %d%n", pending, pendingClean);
      all.stream().filter(o -> PENDING.containsKey(o.id()))
          .forEach(o -> System.out.println("  PENDING " + o.id() + ": " + o.violations()));
    }
    if (System.getProperty("fidelity.skipped") != null) {
      skipped.forEach(f -> System.out.println("  skipped " + f));
    }
    assertTrue(all.size() >= 150, "too few probe blocks checked: " + all.size());
    assertTrue(failures.isEmpty(), failures.size() + " new violations, first: " + failures.subList(0,
        Math.min(5, failures.size())));
  }

  /**
   * The failures of a set of probe outcomes: a violation of a block that is neither known nor pending, and a pending
   * block whose violations are not exactly its recorded set (a new one is a regression; a missing one, or a clean
   * block, means the entry is stale), or that is no longer among the probes (decision 1390 F5).
   */
  static List<String> judge(List<Outcome> all, Map<String, Set<String>> pending) {
    List<String> failures = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (Outcome o : all) {
      Set<String> expected = pending.get(o.id());
      if (expected == null) {
        if (!KNOWN.containsKey(o.id())) {
          o.violations().forEach(v -> failures.add(o.id() + ": " + v));
        }
        continue;
      }
      seen.add(o.id());
      Set<String> actual = violationKeys(o.violations());
      if (!actual.equals(expected)) {
        failures.add(o.id() + ": pending block shows " + actual + ", recorded " + expected
            + (actual.isEmpty() ? " (now clean: remove it from PENDING)" : ""));
      }
    }
    for (String id : pending.keySet()) {
      if (!seen.contains(id)) {
        failures.add(id + ": pending block not found among the probes (remove it from PENDING)");
      }
    }
    return failures;
  }

  @Test
  void pendingBlocksMustShowExactlyTheirRecordedViolations() {
    Map<String, Set<String>> pending = Map.of("P/a", Set.of("I2 hint right A -> B", "I1 main direction"));
    List<String> recorded = List.of("I2 hint right A -> B", "I1 main direction (bias official 1.47, ours 0.10)");
    // as recorded, the measured figures aside: accepted
    assertTrue(judge(List.of(new Outcome("P/a", recorded), new Outcome("Q/b", List.of())), pending).isEmpty());
    assertTrue(judge(List.of(new Outcome("P/a", List.of("I2 hint right A -> B", "I1 main direction (bias 9)"))),
        pending).isEmpty());
    // a new, unrelated violation on the pending block fails (the prefix rule let it pass)
    List<String> more = new ArrayList<>(recorded);
    more.add("I4 forward C -> D");
    assertEquals(1, judge(List.of(new Outcome("P/a", more)), pending).size());
    // a pending block that is now clean fails until its entry is removed, and so does one that lost a violation
    assertTrue(judge(List.of(new Outcome("P/a", List.of())), pending).get(0).contains("now clean"));
    assertEquals(1, judge(List.of(new Outcome("P/a", List.of("I1 main direction (x)"))), pending).size());
    // an entry whose block is gone fails; a block id that only starts like an entry is not pending
    assertEquals(1, judge(List.of(), pending).size());
    assertEquals(2, judge(List.of(new Outcome("P/a-other", List.of("I3 same rank X -> Y"))), pending).size());
    // every PENDING entry records at least one violation
    PENDING.forEach((id, set) -> assertFalse(set.isEmpty(), id));
  }

  /**
   * Probe blocks written for M5 (decision 1320) that the engine does not match yet; decision 1325 lists the rest. The note
   * probes of decision 1331 (LAY-23 to LAY-31) left this list in decision 1334. The
   * LAY-18 q, y, z and zc blocks put the second hub on the first hub's rank for a reason the probes do not explain (spec
   * 16.9); k puts a right hint 0.1 px off after positioning. CLS-30 b and g are the nested-frame ranking probes of
   * decisions 1381 and 1384 (rule R-D1 of docs/spec/width-fit.md: the oracle stops following the cycle-breaking rule when a
   * class sits inside a nested frame; stalled under D15, the same cause as the fhir-sdhr-resource-model width-fit failure).
   * CLS-31 b to g are the frame-ranking probes of decision 1387 (same cause, spec 21 of docs/spec/width-fit.md).
   * Each entry maps a block id to the exact set of violations the block shows today, each as its invariant and the
   * elements it names (the measured figures in parentheses dropped, see {@link #violationKeys}). The test fails when a
   * pending block shows a violation outside its set, loses one of them (update the set; a clean block is removed), or
   * is no longer among the probes (decision 1390 F5).
   */
  static final Map<String, Set<String>> PENDING = Map.ofEntries(
      Map.entry("LAY-18-same-rank-conflicts/k-hub-right-hint-partners", Set.of("I2 hint right H -> C2")),
      Map.entry("LAY-18-same-rank-conflicts/q-three-hubs-one-chain", Set.of("I3 same rank H2 -> H1")),
      Map.entry("LAY-18-same-rank-conflicts/y-q-reversed-edge-order", Set.of("I3 same rank H2 -> H1")),
      Map.entry("LAY-18-same-rank-conflicts/z-q-hub-edge-first", Set.of("I3 same rank H2 -> H1")),
      Map.entry("LAY-18-same-rank-conflicts/zc-q-long-arrow", Set.of("I3 same rank H2 -> H1")),
      Map.entry("CLS-30-nested-cluster-rank/b-nested-three-edges",
          Set.of("I2 hint right F.x1 -> F.x2", "I1 main direction")),
      Map.entry("CLS-30-nested-cluster-rank/g-nested-visible", Set.of("I2 hint right F.x1 -> F.x2")),
      Map.entry("CLS-31-frame-rank-probes/b-sibling-down-and-up", Set.of("I2 hint up F.x2 -> G.p")),
      Map.entry("CLS-31-frame-rank-probes/c-sibling-three-links", Set.of("I1 main direction")),
      Map.entry("CLS-31-frame-rank-probes/d-nested-three-links-reversed-statements",
          Set.of("I2 hint right F.x1 -> F.x2", "I1 main direction")),
      Map.entry("CLS-31-frame-rank-probes/e-nested-three-links-up-first",
          Set.of("I2 hint right F.x1 -> F.x2", "I1 main direction")),
      Map.entry("CLS-31-frame-rank-probes/f-nested-three-links-visible-down", Set.of("I2 hint right F.x1 -> F.x2")),
      Map.entry("CLS-31-frame-rank-probes/g-nested-three-links-short-up",
          Set.of("I2 hint right F.x1 -> F.x2", "I1 main direction")));

  /**
   * A violation as {@link #PENDING} records it: its text without a trailing measured part in parentheses ({@code I1
   * main direction (bias official 1.47, ours 0.10)} is {@code I1 main direction}), so a figure that moves with an
   * unrelated change does not count as a different violation.
   */
  static Set<String> violationKeys(java.util.Collection<String> violations) {
    Set<String> keys = new TreeSet<>();
    for (String v : violations) {
      keys.add(v.replaceFirst("\\s*\\([^()]*\\)$", "").strip());
    }
    return keys;
  }

  /** Probe blocks with accepted differences, each with the reason (see decision 0500). */
  static final Map<String, String> KNOWN = new TreeMap<>(Map.of(
      "LAY-03-direction-hints/z-conflict-order-swapped",
      "a cycle of right hints: the oracle drops the second statement, we drop the one that closes the cycle"
          + " (graph-layout.md 4.2 and 15: the oracle's choice is not understood)",
      "LAY-17-scale/random-200",
      "cycle removal reverses a different set of edges in a random 200-node graph (38 ranks against 32), so"
          + " some forward edges point up and the canvas is 1.8 times the area; decision 0500",
      "CLS-28-skinparam-class/r-handwritten",
      "handwritten style draws jittered outlines; the probe reader takes node sizes from them (not a layout issue)"));
}
