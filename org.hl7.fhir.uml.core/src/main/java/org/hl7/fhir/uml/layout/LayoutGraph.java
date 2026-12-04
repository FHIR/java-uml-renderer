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
package org.hl7.fhir.uml.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * An immutable graph to lay out, built with {@link #builder()}. Declaration order (nodes and clusters share one
 * sequence) and edge order matter: they break ties in ranking and ordering, as in graph-layout.md section 10.
 *
 * <p>Building never throws for bad content: unknown references, duplicate ids and cluster cycles are repaired (the
 * offending item is dropped or moved to the top level) and reported in {@link #issues()}.
 */
public final class LayoutGraph {

  private final List<NodeSpec> nodes;
  /** Deepest cluster nesting kept; a cluster nested deeper (or in a cycle) goes to the top level. */
  static final int MAX_CLUSTER_DEPTH = 1000;

  private final List<ClusterSpec> clusters;
  private final List<EdgeSpec> edges;
  private final List<NoteSpec> notes;
  private final List<NoteSpec> pointers;
  /** Declaration sequence number of each node, then of each cluster. */
  private final int[] nodeSeq;
  private final int[] clusterSeq;
  private final List<String> issues;

  private LayoutGraph(List<NodeSpec> nodes, List<ClusterSpec> clusters, List<EdgeSpec> edges, List<NoteSpec> notes,
      List<NoteSpec> pointers, int[] nodeSeq, int[] clusterSeq, List<String> issues) {
    this.nodes = Collections.unmodifiableList(nodes);
    this.clusters = Collections.unmodifiableList(clusters);
    this.edges = Collections.unmodifiableList(edges);
    this.notes = Collections.unmodifiableList(notes);
    this.pointers = Collections.unmodifiableList(pointers);
    this.nodeSeq = nodeSeq;
    this.clusterSeq = clusterSeq;
    this.issues = Collections.unmodifiableList(issues);
  }

  public static Builder builder() {
    return new Builder();
  }

  public List<NodeSpec> nodes() {
    return nodes;
  }

  public List<ClusterSpec> clusters() {
    return clusters;
  }

  public List<EdgeSpec> edges() {
    return edges;
  }

  public List<NoteSpec> notes() {
    return notes;
  }

  /**
   * Notes drawn with a pointer to a node they are not placed by (a floating note joined to one partner): they do not
   * move anything in the layout; the router treats the note with its pointer as the box to keep clear of.
   */
  public List<NoteSpec> pointers() {
    return pointers;
  }

  /** Problems found while building, in the order found. */
  public List<String> issues() {
    return issues;
  }

  int nodeSeq(int i) {
    return nodeSeq[i];
  }

  int clusterSeq(int i) {
    return clusterSeq[i];
  }

  /** Collects nodes, clusters, edges and notes in declaration order. */
  public static final class Builder {
    private final List<Object> declared = new ArrayList<>();
    private final List<EdgeSpec> edges = new ArrayList<>();
    private final List<NoteSpec> notes = new ArrayList<>();
    private final List<NoteSpec> pointers = new ArrayList<>();

    private Builder() {}

    /** A note with a pointer that does not place it (see {@link LayoutGraph#pointers()}). */
    public Builder pointer(NoteSpec n) {
      if (n != null) {
        pointers.add(n);
      }
      return this;
    }

    public Builder node(NodeSpec n) {
      if (n != null) {
        declared.add(n);
      }
      return this;
    }

    /** A rectangular top-level node. */
    public Builder node(String id, double width, double height) {
      return node(NodeSpec.of(id, width, height));
    }

    public Builder cluster(ClusterSpec c) {
      if (c != null) {
        declared.add(c);
      }
      return this;
    }

    public Builder edge(EdgeSpec e) {
      if (e != null) {
        edges.add(e);
      }
      return this;
    }

    public Builder note(NoteSpec n) {
      if (n != null) {
        notes.add(n);
      }
      return this;
    }

    public LayoutGraph build() {
      List<String> issues = new ArrayList<>();
      Map<String, Integer> ids = new TreeMap<>();
      List<NodeSpec> nodes = new ArrayList<>();
      List<ClusterSpec> clusters = new ArrayList<>();
      List<Integer> nseq = new ArrayList<>();
      List<Integer> cseq = new ArrayList<>();
      int seq = 0;
      for (Object o : declared) {
        String id = o instanceof NodeSpec n ? n.id() : ((ClusterSpec) o).id();
        if (ids.containsKey(id)) {
          issues.add("duplicate id ignored: " + id);
          continue;
        }
        ids.put(id, seq);
        if (o instanceof NodeSpec n) {
          nodes.add(n);
          nseq.add(seq);
        } else {
          clusters.add((ClusterSpec) o);
          cseq.add(seq);
        }
        seq++;
      }
      Map<String, Integer> clusterIndex = new TreeMap<>();
      for (int i = 0; i < clusters.size(); i++) {
        clusterIndex.put(clusters.get(i).id(), i);
      }
      // clusters: unknown parents and cycles go to the top level
      for (int i = 0; i < clusters.size(); i++) {
        ClusterSpec c = clusters.get(i);
        if (c.parent() != null && !clusterIndex.containsKey(c.parent())) {
          issues.add("cluster " + c.id() + ": unknown parent " + c.parent() + ", placed at the top level");
          clusters.set(i, reparent(c, null));
        }
      }
      for (int i = 0; i < clusters.size(); i++) {
        int steps = 0;
        String p = clusters.get(i).parent();
        while (p != null && steps <= Math.min(clusters.size(), MAX_CLUSTER_DEPTH)) {
          if (p.equals(clusters.get(i).id())) {
            break;
          }
          p = clusters.get(clusterIndex.get(p)).parent();
          steps++;
        }
        if (p != null) {
          issues.add("cluster " + clusters.get(i).id() + ": parent cycle or nesting deeper than " + MAX_CLUSTER_DEPTH
              + ", placed at the top level");
          clusters.set(i, reparent(clusters.get(i), null));
        }
      }
      for (int i = 0; i < nodes.size(); i++) {
        NodeSpec n = nodes.get(i);
        if (n.cluster() != null && !clusterIndex.containsKey(n.cluster())) {
          issues.add("node " + n.id() + ": unknown cluster " + n.cluster() + ", placed at the top level");
          nodes.set(i, n.inCluster(null));
        }
      }
      List<EdgeSpec> es = new ArrayList<>();
      Map<String, Boolean> edgeIds = new TreeMap<>();
      for (EdgeSpec e : edges) {
        if (!ids.containsKey(e.from()) || !ids.containsKey(e.to())) {
          issues.add("edge " + e.id() + ": unknown end " + (ids.containsKey(e.from()) ? e.to() : e.from())
              + ", ignored");
          continue;
        }
        if (edgeIds.put(e.id(), Boolean.TRUE) != null) {
          issues.add("duplicate edge id ignored: " + e.id());
          continue;
        }
        es.add(e);
      }
      Map<String, Boolean> nodeIds = new TreeMap<>();
      for (NodeSpec n : nodes) {
        nodeIds.put(n.id(), Boolean.TRUE);
      }
      List<NoteSpec> ns = new ArrayList<>();
      Map<String, Boolean> usedNotes = new TreeMap<>();
      for (NoteSpec n : notes) {
        if (!nodeIds.containsKey(n.note()) || !ids.containsKey(n.target()) || n.note().equals(n.target())) {
          issues.add("note " + n.note() + ": unknown note or target " + n.target() + ", ignored");
          continue;
        }
        if (usedNotes.put(n.note(), Boolean.TRUE) != null) {
          issues.add("note " + n.note() + " attached twice, later attachment ignored");
          continue;
        }
        ns.add(n);
      }
      List<NoteSpec> ps = new ArrayList<>();
      for (NoteSpec n : pointers) {
        if (nodeIds.containsKey(n.note()) && ids.containsKey(n.target()) && !n.note().equals(n.target())) {
          ps.add(n);
        }
      }
      return new LayoutGraph(nodes, clusters, es, ns, ps, toArray(nseq), toArray(cseq), issues);
    }

    private static ClusterSpec reparent(ClusterSpec c, String parent) {
      return new ClusterSpec(c.id(), parent, c.padTop(), c.padLeft(), c.padRight(), c.padBottom(), c.minWidth(),
          c.minHeight());
    }

    private static int[] toArray(List<Integer> l) {
      int[] a = new int[l.size()];
      for (int i = 0; i < a.length; i++) {
        a[i] = l.get(i);
      }
      return a;
    }
  }
}
