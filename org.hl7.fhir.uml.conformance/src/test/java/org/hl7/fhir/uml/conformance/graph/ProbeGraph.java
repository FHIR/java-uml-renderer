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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the small subset of class-diagram syntax that the layout probes use (declarations, packages, relations with
 * hints, hidden, labels and end labels, direction and spacing settings) into a neutral description. It exists only to
 * drive the layout engine from probe sources until the class parser (WP-3.7) is available; a block with anything else
 * is reported unsupported and skipped.
 */
final class ProbeGraph {

  /** A relation: left operand, right operand, rank length (dash count), hint word, labels. */
  record Rel(String from, String to, int length, String hint, boolean hidden, String label, String tailLabel,
      String headLabel) {}

  final String name;
  boolean ltr;
  Double nodeSep;
  Double rankSep;
  /** Declared elements in order: qualified name to cluster name (null at top level). */
  final Map<String, String> nodes = new LinkedHashMap<>();
  /** Clusters in order: qualified name to parent (null at top level). */
  final Map<String, String> clusters = new LinkedHashMap<>();
  final List<Rel> rels = new ArrayList<>();
  /** Notes attached to nodes, in source order: {side, target name, enclosing cluster or null}. */
  final List<String[]> notes = new ArrayList<>();
  private boolean noteBody;
  String unsupported;

  private ProbeGraph(String name) {
    this.name = name;
  }

  private static final Pattern DECL = Pattern.compile(
      "^(?:abstract\\s+class|abstract|class|interface|enum|annotation|entity|struct|exception|protocol)\\s+"
          + "(?:\"[^\"]*\"\\s+as\\s+)?([A-Za-z0-9_]+)\\s*(<<[^>]*>>)?\\s*(#\\w+)?\\s*(\\{)?\\s*(\\})?$");
  private static final Pattern CLUSTER = Pattern.compile(
      "^(?:package|namespace|rectangle|folder|frame|node|cloud|database)\\s+(?:\"[^\"]*\"\\s+as\\s+)?"
          + "(?:([A-Za-z0-9_]+)|\"([^\".]+)\")\\s*(<<[^>]*>>)?\\s*(#\\w+)?\\s*\\{$");
  private static final Pattern REL = Pattern.compile(
      "^([A-Za-z0-9_]+)\\s+(?:\"([^\"]*)\"\\s+)?([^\\s\"]+)\\s+(?:\"([^\"]*)\"\\s+)?([A-Za-z0-9_]+)\\s*"
          + "(?::\\s*(.*))?$");
  private static final Pattern NOTE = Pattern.compile(
      "^note\\s+(left|right|top|bottom)\\s+of\\s+([A-Za-z0-9_]+)\\s*(:.*)?$", Pattern.CASE_INSENSITIVE);
  /** Stack marker for a {@code together} group: no cluster, no effect on layout (graph-layout.md 15). */
  static final String TOGETHER = "\u0000together";
  private static final Pattern WORD = Pattern.compile("[-.]([A-Za-z]+)[-.]");
  private static final Pattern SKIN = Pattern.compile("^skinparam\\s+(nodesep|ranksep)\\s+(\\S+)$",
      Pattern.CASE_INSENSITIVE);

  /** Splits a probe file into blocks and reads each. */
  static List<ProbeGraph> read(String text) {
    List<ProbeGraph> out = new ArrayList<>();
    ProbeGraph cur = null;
    Deque<String> stack = new ArrayDeque<>();
    boolean body = false;
    for (String raw : text.split("\\R")) {
      String line = raw.trim();
      if (line.startsWith("@startuml")) {
        cur = new ProbeGraph(line.substring(9).trim());
        stack.clear();
        body = false;
        continue;
      }
      if (cur == null) {
        continue;
      }
      if (line.startsWith("@enduml")) {
        if (cur.nodes.isEmpty() && cur.rels.isEmpty() && cur.unsupported == null) {
          cur.unsupported = "no classes";
        }
        out.add(cur);
        cur = null;
        continue;
      }
      if (cur.unsupported != null) {
        continue;
      }
      if (body) {
        if (line.equals("}")) {
          body = false;
        }
        continue;
      }
      if (cur.noteBody) {
        if (line.equalsIgnoreCase("end note")) {
          cur.noteBody = false;
        }
        continue;
      }
      cur.line(line, stack);
      body = cur.openBody;
      cur.openBody = false;
    }
    return out;
  }

  private boolean openBody;

  private void line(String line, Deque<String> stack) {
    if (line.isEmpty() || line.startsWith("'") || line.startsWith("hide ") || line.startsWith("show ")
        || line.startsWith("!pragma")) {
      return;
    }
    String low = line.toLowerCase(Locale.ROOT);
    if (low.equals("left to right direction")) {
      ltr = true;
      return;
    }
    if (low.equals("top to bottom direction")) {
      ltr = false;
      return;
    }
    if (low.startsWith("skinparam")) {
      Matcher m = SKIN.matcher(line);
      if (m.matches()) {
        try {
          double v = Double.parseDouble(m.group(2));
          if (m.group(1).equalsIgnoreCase("nodesep") && v >= 1 && v == Math.floor(v)) {
            nodeSep = v;
          } else if (m.group(1).equalsIgnoreCase("ranksep") && v >= 1) {
            rankSep = v;
          }
        } catch (NumberFormatException e) {
          // ignored, as the reference does
        }
        return;
      }
      if (line.endsWith("{")) {
        unsupported = line;
      }
      return; // other settings change sizes only (taken from the official output) or nothing (rankdir)
    }
    Matcher nt = NOTE.matcher(line);
    if (nt.matches()) {
      notes.add(new String[] {nt.group(1).toLowerCase(Locale.ROOT), nt.group(2), parent(stack)});
      noteBody = nt.group(3) == null;
      return;
    }
    if (low.equals("together {")) {
      stack.push(TOGETHER);
      return;
    }
    if (line.equals("}")) {
      if (stack.isEmpty()) {
        unsupported = "unbalanced }";
      } else {
        stack.pop();
      }
      return;
    }
    Matcher c = CLUSTER.matcher(line);
    if (c.matches()) {
      String parent = parent(stack);
      String nm = c.group(1) != null ? c.group(1) : c.group(2);
      String q = parent == null ? nm : parent + "." + nm;
      clusters.put(q, parent);
      stack.push(q);
      return;
    }
    Matcher d = DECL.matcher(line);
    if (d.matches()) {
      String parent = parent(stack);
      String q = parent == null ? d.group(1) : parent + "." + d.group(1);
      nodes.put(q, parent);
      openBody = d.group(4) != null && d.group(5) == null;
      return;
    }
    Matcher r = REL.matcher(line);
    if (r.matches() && (r.group(3).contains("-") || r.group(3).contains(".")) && !r.group(3).contains("(")) {
      String arrow = r.group(3);
      boolean hidden = arrow.toLowerCase(Locale.ROOT).contains("[hidden]");
      String plain = arrow.replaceAll("\\[[^\\]]*\\]", "");
      String hint = null;
      Matcher w = WORD.matcher(plain);
      if (w.find()) {
        hint = switch (w.group(1).toLowerCase(Locale.ROOT)) {
          case "up", "u" -> "up";
          case "down", "d" -> "down";
          case "left", "l" -> "left";
          case "right", "r" -> "right";
          default -> null;
        };
        if (hint == null) {
          unsupported = line;
          return;
        }
        plain = plain.substring(0, w.start(1)) + plain.substring(w.end(1));
      }
      int length = 0;
      for (char ch : plain.toCharArray()) {
        if (ch == '-' || ch == '.') {
          length++;
        }
      }
      String label = r.group(6) == null ? null : stripMarker(r.group(6).trim());
      rels.add(new Rel(r.group(1), r.group(5), length, hint, hidden, label, r.group(2), r.group(4)));
      return;
    }
    if (line.matches("^[A-Za-z0-9_]+\\s*:.*")) {
      return; // a member added to a class: size only
    }
    unsupported = line;
  }

  /** The innermost cluster on the stack, skipping together groups. */
  private static String parent(Deque<String> stack) {
    for (String x : stack) {
      if (!x.equals(TOGETHER)) {
        return x;
      }
    }
    return null;
  }

  /** graph-layout.md 11.1: one leading or trailing direction marker is removed from a label. */
  static String stripMarker(String s) {
    if (s.startsWith("< ") || s.startsWith("> ")) {
      return s.substring(2).trim();
    }
    if (s.endsWith(" >") || s.endsWith(" <")) {
      return s.substring(0, s.length() - 2).trim();
    }
    return s;
  }

  /** The qualified name for a name used in a relation: a declared node with that last segment. */
  String resolve(String simple) {
    if (nodes.containsKey(simple)) {
      return simple;
    }
    for (String q : nodes.keySet()) {
      if (q.endsWith("." + simple)) {
        return q;
      }
    }
    return null;
  }
}
