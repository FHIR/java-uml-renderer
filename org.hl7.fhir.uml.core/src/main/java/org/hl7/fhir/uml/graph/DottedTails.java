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
package org.hl7.fhir.uml.graph;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;

/**
 * Ids under every dotted tail they have, for the parsers' "which id ends with {@code "." + name}" lookups (decisions
 * 1394, 1400). A tail of an id is the text after one of its dots: {@code a.b.C} has the tails {@code b.C} and {@code C},
 * and {@code id.endsWith("." + name)} holds exactly when {@code name} is one of them.
 *
 * <p>The index is a trie of the ids' dot-separated segments read from the end: {@code a.b.C} lies on the path
 * {@code C -> b}, and the node at depth j stands for the tail of the last j segments. A node refers to its segment inside
 * the text of the id that created it, so no tail is copied: adding an id costs time proportional to its length and
 * memory proportional to its number of dots, and a lookup costs time proportional to the length of the name. (Indexing
 * each tail as its own string was quadratic in one id of many dots.)
 *
 * <p>An ordered index keeps every id of a tail in the order added and can remove them; a first-only index keeps the first
 * id of each tail and whether there were several, and cannot remove.
 *
 * <p>The index does not bound itself: each dot of an added id costs at most one node and one membership, and the
 * parsers count every id's parts against {@link NameBudget} before adding it (decision 1411). {@link #entries()} counts
 * what was allocated.
 */
public final class DottedTails {

  private final boolean ordered;
  private final Node root = new Node("", 0, 0);
  /** Nodes created and memberships added so far; removals do not lower it. */
  private long entries;

  private DottedTails(boolean ordered) {
    this.ordered = ordered;
  }

  /** An index that keeps all ids of each tail in the order added, so {@link #remove} hands the tail to the next one. */
  public static DottedTails ordered() {
    return new DottedTails(true);
  }

  /** An index that keeps the first id of each tail and whether several had it; ids cannot be removed. */
  public static DottedTails firstOnly() {
    return new DottedTails(false);
  }

  /** Indexes {@code id} under each of its tails, after the ids already there. The caller adds an id once. */
  public void add(String id) {
    add(id, () -> { });
  }

  /**
   * {@link #add(String)}, running {@code poll} after every {@value #POLL_EVERY} tails, so a caller with a deadline can
   * stop inside one long id (by throwing from {@code poll}; the index is then unusable, as the parse that owns it ends).
   */
  public void add(String id, Runnable poll) {
    Node n = root;
    int end = id.length();
    int k = 0;
    for (int p = id.lastIndexOf('.'); p >= 0; p = id.lastIndexOf('.', p - 1)) {
      if (++k % POLL_EVERY == 0) {
        poll.run();
      }
      Node probe = new Node(id, p + 1, end);
      n = n.child(probe, true);
      if (n == probe) {
        entries++;
      }
      if (n.add(id, ordered)) {
        entries++;
      }
      end = p;
    }
  }

  /** How many tails {@link #add(String, Runnable)} indexes between two polls. */
  static final int POLL_EVERY = 4096;

  /**
   * The nodes created and the memberships added so far (a first-only index adds a membership only for the first id of
   * a tail). Removing an id does not lower it. At most two for each dot of the ids added.
   */
  public long entries() {
    return entries;
  }

  /** Takes {@code id} out of each of its tails (an ordered index only); the next id of a tail becomes its first. */
  public void remove(String id) {
    if (!ordered) {
      throw new UnsupportedOperationException("a first-only index cannot remove");
    }
    Node n = root;
    int end = id.length();
    for (int p = id.lastIndexOf('.'); p >= 0 && n != null; p = id.lastIndexOf('.', p - 1)) {
      n = n.child(new Node(id, p + 1, end), false);
      if (n != null) {
        n.remove(id);
      }
      end = p;
    }
  }

  /** The first id added (and not removed) that ends with {@code "." + tail}, or null. */
  public String first(String tail) {
    Node n = find(tail);
    return n == null ? null : n.first();
  }

  /** The id that ends with {@code "." + tail} when exactly one does, else null. */
  public String only(String tail) {
    Node n = find(tail);
    if (n == null || n.ids == null) {
      return null;
    }
    if (n.ids instanceof String s) {
      return n.several ? null : s;
    }
    LinkedHashSet<?> set = (LinkedHashSet<?>) n.ids;
    return set.size() == 1 ? (String) set.iterator().next() : null;
  }

  /** The node of {@code tail}: its segments, empty ones included, walked from the last. */
  private Node find(String tail) {
    Node n = root;
    int end = tail.length();
    int p;
    do {
      p = tail.lastIndexOf('.', end - 1);
      n = n.child(new Node(tail, p + 1, end), false);
      if (n == null) {
        return null;
      }
      end = p;
    } while (p >= 0);
    return n;
  }

  /**
   * One segment, {@code text[from, to)}, with the children and ids of its tail. It is also the probe of a lookup, so the
   * map keys are of one comparable class (a map bin of colliding hashes is then a tree).
   */
  private static final class Node implements Comparable<Node> {
    private final String text;
    private final int from;
    private final int to;
    private final int hash;
    /** The one child, until a second one makes {@link #kids} a map. */
    private Node only;
    private Map<Node, Node> kids;
    /** Null, the one id (or the first, in a first-only index), or the ordered set of ids. */
    private Object ids;
    /** A first-only index: more than one id has the tail. */
    private boolean several;

    Node(String text, int from, int to) {
      this.text = text;
      this.from = from;
      this.to = to;
      int h = 0;
      for (int k = from; k < to; k++) {
        h = 31 * h + text.charAt(k);
      }
      this.hash = h;
    }

    Node child(Node probe, boolean create) {
      if (only != null && only.equals(probe)) {
        return only;
      }
      if (kids != null) {
        Node c = kids.get(probe);
        if (c != null) {
          return c;
        }
      }
      if (!create) {
        return null;
      }
      if (only == null && kids == null) {
        only = probe;
      } else {
        if (kids == null) {
          kids = new HashMap<>();
          kids.put(only, only);
          only = null;
        }
        kids.put(probe, probe);
      }
      return probe;
    }

    /** Adds {@code id} to the tail's ids; true when it took a new membership. */
    @SuppressWarnings("unchecked")
    boolean add(String id, boolean ordered) {
      if (ids == null) {
        ids = id;
      } else if (!ordered) {
        several = true;
        return false;
      } else if (ids instanceof String s) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        set.add(s);
        set.add(id);
        ids = set;
      } else {
        ((LinkedHashSet<String>) ids).add(id);
      }
      return true;
    }

    void remove(String id) {
      if (id.equals(ids)) {
        ids = null;
      } else if (ids instanceof LinkedHashSet<?> set && set.remove(id) && set.isEmpty()) {
        ids = null;
      }
    }

    String first() {
      if (ids == null || ids instanceof String) {
        return (String) ids;
      }
      return (String) ((LinkedHashSet<?>) ids).iterator().next();
    }

    @Override
    public int hashCode() {
      return hash;
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Node n && hash == n.hash && to - from == n.to - n.from
          && text.regionMatches(from, n.text, n.from, to - from);
    }

    @Override
    public int compareTo(Node n) {
      int len = Math.min(to - from, n.to - n.from);
      for (int k = 0; k < len; k++) {
        int c = text.charAt(from + k) - n.text.charAt(n.from + k);
        if (c != 0) {
          return c;
        }
      }
      return (to - from) - (n.to - n.from);
    }
  }
}
