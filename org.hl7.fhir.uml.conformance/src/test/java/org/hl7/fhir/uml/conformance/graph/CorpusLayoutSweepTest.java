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

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.hl7.fhir.uml.conformance.svg.Box;
import org.hl7.fhir.uml.conformance.svg.SvgExtractor;
import org.hl7.fhir.uml.conformance.svg.SvgModel;
import org.hl7.fhir.uml.layout.ClusterSpec;
import org.hl7.fhir.uml.layout.Direction;
import org.hl7.fhir.uml.layout.EdgeSpec;
import org.hl7.fhir.uml.layout.Hint;
import org.hl7.fhir.uml.layout.LayeredLayoutEngine;
import org.hl7.fhir.uml.layout.LayoutGraph;
import org.hl7.fhir.uml.layout.LayoutOptions;
import org.hl7.fhir.uml.layout.LayoutResult;
import org.hl7.fhir.uml.layout.NodeSpec;
import org.junit.jupiter.api.Test;

/**
 * Opt-in sweep over the official corpus output of graph-family diagrams ({@code -Dcorpus.official=<dir>}): each SVG is
 * turned into a layout graph (entities with their official sizes, clusters by qualified name, links with the rank
 * distance and direction the official drawing shows, as graph-layout.md section 3 says constraints must be derived),
 * laid out by our engine, and judged with {@link GraphInvariants}. Labels are left out (end and middle labels cannot
 * be told apart from the SVG alone). The sweep reports counts; it fails only on a crash or fallback layout.
 */
class CorpusLayoutSweepTest {

  /** The nearest enclosing cluster that exists in the drawing, by qualified name. */
  static String ancestor(String name, GraphDrawing d) {
    String c = GraphDrawing.containerOf(name);
    while (c != null && !d.clusters.containsKey(c)) {
      c = GraphDrawing.containerOf(c);
    }
    return c;
  }

  @Test
  void sweep() throws Exception {
    String dir = System.getProperty("corpus.official");
    assumeTrue(dir != null && Files.isDirectory(Paths.get(dir)), "set -Dcorpus.official to run");
    List<Path> files;
    try (Stream<Path> s = Files.walk(Paths.get(dir))) {
      files = s.filter(p -> p.toString().endsWith(".svg")).sorted().toList();
    }
    int checked = 0;
    int clean = 0;
    int failed = 0;
    long maxMs = 0;
    Map<String, Integer> byInvariant = new TreeMap<>();
    Map<String, Integer> filesByInvariant = new TreeMap<>();
    List<String> examples = new ArrayList<>();
    for (Path f : files) {
      String head = Files.readString(f).substring(0, Math.min(600, (int) Files.size(f)));
      if (!head.matches("(?s).*data-diagram-type=\"(CLASS|DESCRIPTION|STATE)\".*")) {
        continue;
      }
      SvgModel m = SvgExtractor.extract(f);
      GraphDrawing off = GraphDrawing.fromSvg(m);
      if (off.nodes.isEmpty()) {
        continue;
      }
      boolean ltr = GraphInvariants.bias(off) > 1.3;
      Map<String, Integer> ranks = GraphInvariants.ranks(off, ltr);
      LayoutGraph.Builder b = LayoutGraph.builder();
      for (String c : off.clusters.keySet()) {
        b.cluster(ClusterSpec.of(c, ancestor(c, off)));
      }
      for (Map.Entry<String, Box> n : off.nodes.entrySet()) {
        b.node(new NodeSpec(n.getKey(), n.getValue().w(), n.getValue().h(), null, ancestor(n.getKey(), off)));
      }
      List<Constraint> cs = new ArrayList<>();
      int k = 0;
      for (GraphDrawing.Link l : off.links) {
        boolean fromKnown = off.nodes.containsKey(l.from()) || off.clusters.containsKey(l.from());
        boolean toKnown = off.nodes.containsKey(l.to()) || off.clusters.containsKey(l.to());
        if (!fromKnown || !toKnown) {
          continue;
        }
        Integer ra = ranks.get(l.from());
        Integer rb = ranks.get(l.to());
        EdgeSpec e = EdgeSpec.of("e" + k++, l.from(), l.to());
        Box lb = null;
        for (Box t : l.labels()) {
          lb = lb == null ? t : lb.union(t);
        }
        if (lb != null) {
          e = e.withLabel(new org.hl7.fhir.uml.layout.Size(lb.w(), lb.h()));
        }
        if (ra == null || rb == null) {
          b.edge(e);
          continue;
        }
        if (ra.equals(rb)) {
          b.edge(e.withMinLength(0));
          cs.add(new Constraint(l.from(), l.to(), Constraint.Kind.SAME_RANK, 0));
        } else if (rb > ra) {
          b.edge(e.withMinLength(Math.min(rb - ra, 3)));
          cs.add(new Constraint(l.from(), l.to(), Constraint.Kind.FORWARD, 1));
        } else {
          b.edge(e.withHint(Hint.UP).withMinLength(Math.min(ra - rb, 3)));
          cs.add(new Constraint(l.from(), l.to(), Constraint.Kind.UP, 1));
        }
      }
      long t0 = System.nanoTime();
      LayoutResult r = new LayeredLayoutEngine().layout(b.build(),
          LayoutOptions.defaults().withDirection(ltr ? Direction.LEFT_TO_RIGHT : Direction.TOP_TO_BOTTOM));
      maxMs = Math.max(maxMs, (System.nanoTime() - t0) / 1_000_000);
      if (r.issues().stream().anyMatch(s -> s.startsWith("layout failed"))) {
        failed++;
        examples.add(f.getFileName() + ": " + r.issues());
        continue;
      }
      GraphDrawing ours = new GraphDrawing();
      ours.width = r.width();
      ours.height = r.height();
      r.nodes().forEach((key, v) -> ours.nodes.put(key, new Box(v.x(), v.y(), v.width(), v.height())));
      r.clusters().forEach((key, v) -> ours.clusters.put(key, new Box(v.x(), v.y(), v.width(), v.height())));
      k = 0;
      for (GraphDrawing.Link l : off.links) {
        var route = r.edges().get("e" + k);
        if (route != null && (off.nodes.containsKey(l.from()) || off.clusters.containsKey(l.from()))
            && (off.nodes.containsKey(l.to()) || off.clusters.containsKey(l.to()))) {
          ours.links.add(new GraphDrawing.Link(l.from(), l.to(), route.sampled(8), List.of(), -1));
          k++;
        }
      }
      GraphDrawing offNoLabels = new GraphDrawing();
      offNoLabels.width = off.width;
      offNoLabels.height = off.height;
      offNoLabels.nodes.putAll(off.nodes);
      offNoLabels.clusters.putAll(off.clusters);
      for (GraphDrawing.Link l : off.links) {
        offNoLabels.links.add(new GraphDrawing.Link(l.from(), l.to(), l.poly(), List.of(), l.object()));
      }
      // I1 is left out: without the source the main direction can only be guessed from the drawing
      List<String> v = GraphInvariants.newViolations(offNoLabels, ours, cs, ltr).stream()
          .filter(x -> !x.startsWith("I1 ")).toList();
      checked++;
      if (v.isEmpty()) {
        clean++;
      }
      java.util.Set<String> kinds = new java.util.TreeSet<>();
      for (String s : v) {
        String kind = s.substring(0, s.indexOf(' '));
        byInvariant.merge(kind, 1, Integer::sum);
        kinds.add(kind);
      }
      kinds.forEach(kind -> filesByInvariant.merge(kind, 1, Integer::sum));
      if (!v.isEmpty() && examples.size() < 25) {
        examples.add(f.getFileName() + ": " + v.subList(0, Math.min(3, v.size())));
      }
    }
    System.out.printf("corpus sweep: %d files, %d clean, %d fallback, slowest %d ms%n  violations %s%n  files %s%n",
        checked, clean, failed, maxMs, byInvariant, filesByInvariant);
    examples.forEach(e -> System.out.println("  " + e));
    assertTrue(failed == 0, "fallback layouts: " + failed);
  }
}
