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

package org.hl7.fhir.uml.conformance.compare;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.hl7.fhir.uml.conformance.svg.Box;
import org.hl7.fhir.uml.conformance.svg.SvgModel;

/** Tier T1 (content) and T2 (geometry) checks between an official and our normalised model. */
public final class ModelComparator {

  private final Tolerances tol;

  public ModelComparator(Tolerances tol) {
    this.tol = tol;
  }

  // ------------------------------------------------------------------ T1

  public TierResult content(SvgModel off, SvgModel ours) {
    TierResult r = new TierResult("T1");
    if (!off.diagramType.equalsIgnoreCase(ours.diagramType)) {
      r.fail("diagram type: official " + off.diagramType + ", ours " + ours.diagramType);
    }
    if (!off.background.equals(ours.background)) {
      r.fail("background: official " + off.background + ", ours " + ours.background);
    }
    if (tol.requireMarkers() && off.objects.size() > 0 && ours.objects.isEmpty()) {
      r.fail("ours carries no structural markers (g class / data-qualified-name) but the official does");
    }
    diff(r, "text", count(off, ours, true), count(off, ours, false));
    diff(r, "link", linkCounts(off), linkCounts(ours));
    if (tol.requireMarkers()) {
      diff(r, "object", objectCounts(off), objectCounts(ours));
    }
    set(r, "fill colour", palette(off, true), palette(ours, true));
    set(r, "stroke colour", palette(off, false), palette(ours, false));
    set(r, "dash pattern", dashes(off), dashes(ours));
    r.metric("texts", off.texts.size()).metric("links", off.links.size()).metric("objects", off.objects.size());
    return r;
  }

  /**
   * Words with their style. Text is compared word by word, not run by run, because where a long label
   * wraps depends on font metrics and must not decide T1.
   */
  private Map<String, Integer> count(SvgModel off, SvgModel ours, boolean official) {
    Map<String, Integer> m = new TreeMap<>();
    for (SvgModel.Text t : (official ? off : ours).texts) {
      for (String w : t.text().split(" ")) {
        if (!w.isEmpty()) {
          m.merge(textKey(w, t), 1, Integer::sum);
        }
      }
    }
    return m;
  }

  static String textKey(String word, SvgModel.Text t) {
    return word
        + "  [" + t.fill() + ", " + (Math.round(t.size() * 10) / 10.0) + "pt"
        + (t.weight().isEmpty() ? "" : ", " + t.weight())
        + (t.style().isEmpty() ? "" : ", " + t.style())
        + (t.decoration().isEmpty() ? "" : ", " + t.decoration()) + "]";
  }

  private Map<String, Integer> linkCounts(SvgModel m) {
    Map<String, Integer> out = new TreeMap<>();
    for (SvgModel.Link l : m.links) {
      out.merge(l.href() + " | " + l.title() + " | " + l.target() + " | " + l.text(), 1, Integer::sum);
    }
    return out;
  }

  private Map<String, Integer> objectCounts(SvgModel m) {
    Map<String, Integer> out = new TreeMap<>();
    for (int i = 0; i < m.objects.size(); i++) {
      out.merge(objKey(m, i), 1, Integer::sum);
    }
    return out;
  }

  /** Identity of an object independent of ids and source lines: kind, name, ends and its direct text. */
  static String objKey(SvgModel m, int idx) {
    SvgModel.Obj o = m.objects.get(idx);
    StringBuilder sb = new StringBuilder(o.kind());
    if (!o.name().isEmpty()) {
      sb.append(" '").append(o.name()).append('\'');
    }
    if (!o.linkType().isEmpty()) {
      sb.append(" type=").append(o.linkType());
    }
    if (!o.end1().isEmpty() || !o.end2().isEmpty()) {
      sb.append(' ').append(endName(m, o.end1())).append("->").append(endName(m, o.end2()));
    }
    List<String> ts = new ArrayList<>();
    for (SvgModel.Text t : m.texts) {
      if (t.owner() == idx) {
        ts.add(t.text());
      }
    }
    if (!ts.isEmpty()) {
      sb.append(" \"").append(String.join(" ", ts)).append('"');
    }
    return sb.toString();
  }

  /** Name of a link end; generated identifiers (ent0004, GMN12) carry no meaning and are blanked. */
  private static String endName(SvgModel m, String ref) {
    String n = m.nameOfRef(ref);
    return n.matches("(ent|GMN|lnk)\\d+") ? "?" : n;
  }

  private Set<String> palette(SvgModel m, boolean fill) {
    Set<String> s = new TreeSet<>();
    for (SvgModel.Shape sh : m.shapes) {
      String c = fill ? sh.fill() : sh.stroke();
      if (!c.isEmpty() && !c.equals("none") && !c.equals("transparent")) {
        s.add(c);
      }
    }
    return s;
  }

  private Set<String> dashes(SvgModel m) {
    Set<String> s = new TreeSet<>();
    for (SvgModel.Shape sh : m.shapes) {
      if (!sh.dash().isEmpty()) {
        s.add(sh.dash());
      }
    }
    return s;
  }

  private void diff(TierResult r, String what, Map<String, Integer> a, Map<String, Integer> b) {
    int missing = 0;
    int extra = 0;
    Set<String> keys = new LinkedHashSet<>(a.keySet());
    keys.addAll(b.keySet());
    for (String k : keys) {
      int x = a.getOrDefault(k, 0);
      int y = b.getOrDefault(k, 0);
      if (y < x) {
        missing += x - y;
        r.fail(what + " missing (x" + (x - y) + "): " + k);
      } else if (y > x) {
        extra += y - x;
        r.fail(what + " unexpected (x" + (y - x) + "): " + k);
      }
    }
    r.metric(what + "Missing", missing).metric(what + "Extra", extra);
  }

  private void set(TierResult r, String what, Set<String> a, Set<String> b) {
    for (String s : a) {
      if (!b.contains(s)) {
        r.fail(what + " missing: " + s);
      }
    }
    for (String s : b) {
      if (!a.contains(s)) {
        r.fail(what + " unexpected: " + s);
      }
    }
  }

  // ------------------------------------------------------------------ T2

  public TierResult geometry(Family family, SvgModel off, SvgModel ours) {
    return family == Family.RULE ? ruleGeometry(off, ours) : graphGeometry(off, ours);
  }

  private record Item(String key, Box box) {}

  private List<Item> items(SvgModel m) {
    List<Item> out = new ArrayList<>();
    Map<String, Integer> seen = new HashMap<>();
    for (int i = 0; i < m.objects.size(); i++) {
      String k = "o|" + objKey(m, i);
      int n = seen.merge(k, 1, Integer::sum);
      out.add(new Item(k + "#" + n, m.objects.get(i).box()));
    }
    for (SvgModel.Text t : m.texts) {
      String k = "t|" + t.text();
      int n = seen.merge(k, 1, Integer::sum);
      out.add(new Item(k + "#" + n, t.box()));
    }
    return out;
  }

  TierResult ruleGeometry(SvgModel off, SvgModel ours) {
    TierResult r = new TierResult("T2");
    double dw = rel(ours.width, off.width);
    double dh = rel(ours.height, off.height);
    r.metric("canvasWidthDelta", dw).metric("canvasHeightDelta", dh);
    if (dw > tol.canvasRule()) {
      r.fail(String.format(Locale.ROOT, "canvas width differs by %.1f%% (official %.0f, ours %.0f)", dw * 100, off.width, ours.width));
    }
    if (dh > tol.canvasRule()) {
      r.fail(String.format(Locale.ROOT, "canvas height differs by %.1f%% (official %.0f, ours %.0f)", dh * 100, off.height, ours.height));
    }
    double sx = ours.width > 0 ? off.width / ours.width : 1;
    double sy = ours.height > 0 ? off.height / ours.height : 1;
    Map<String, Box> theirs = new HashMap<>();
    for (Item it : items(ours)) {
      theirs.put(it.key(), it.box().scaled(sx, sy));
    }
    List<String> keys = new ArrayList<>();
    List<Box> a = new ArrayList<>();
    List<Box> b = new ArrayList<>();
    for (Item it : items(off)) {
      Box o = theirs.get(it.key());
      if (o != null) {
        keys.add(it.key());
        a.add(it.box());
        b.add(o);
      }
    }
    int n = keys.size();
    int posBad = 0;
    double max = 0;
    for (int i = 0; i < n; i++) {
      double d = Math.max(Math.abs(a.get(i).x() - b.get(i).x()), Math.abs(a.get(i).y() - b.get(i).y()));
      max = Math.max(max, d);
      if (d > tol.positionPx()) {
        posBad++;
        if (posBad <= 15) {
          r.fail(String.format(Locale.ROOT, "position off by %.1f px: %s", d, shorten(keys.get(i))));
        }
      }
    }
    int ordBad = 0;
    for (int i = 0; i < n; i++) {
      for (int j = i + 1; j < n; j++) {
        if (orderViolated(a.get(i).cx(), a.get(j).cx(), b.get(i).cx(), b.get(j).cx())
            || orderViolated(a.get(i).cy(), a.get(j).cy(), b.get(i).cy(), b.get(j).cy())) {
          ordBad++;
          if (ordBad <= 10) {
            r.fail("order differs: " + shorten(keys.get(i)) + " vs " + shorten(keys.get(j)));
          }
        }
      }
    }
    if (posBad > 15) {
      r.fail("... " + (posBad - 15) + " further position differences");
    }
    int total = items(off).size();
    r.metric("matchedFraction", total == 0 ? 1.0 : n / (double) total);
    if (total > 0 && n < 0.5 * total) {
      r.fail("only " + n + " of " + total + " elements could be matched by name or text");
    }
    r.metric("matchedItems", n).metric("positionViolations", posBad).metric("orderViolations", ordBad);
    r.metric("maxPositionDelta", Math.round(max * 100) / 100.0);
    r.metric("positionViolationRate", n == 0 ? 0.0 : posBad / (double) n);
    return r;
  }

  private boolean orderViolated(double oa, double ob, double ta, double tb) {
    double d = ob - oa;
    if (Math.abs(d) <= tol.orderPx()) {
      return false;
    }
    double e = tb - ta;
    return d > 0 ? e < -tol.orderPx() : e > tol.orderPx();
  }

  private static double rel(double a, double b) {
    return b == 0 ? (a == 0 ? 0 : 1) : Math.abs(a - b) / b;
  }

  private static String shorten(String s) {
    return s.length() > 90 ? s.substring(0, 90) + "..." : s;
  }

  // ---- graph family

  private static boolean isNode(SvgModel.Obj o) {
    return o.kind().equals("entity") || o.kind().equals("start_entity") || o.kind().equals("end_entity");
  }

  private static String nodeName(SvgModel.Obj o) {
    return !o.name().isEmpty() ? o.name() : (!o.uid().isEmpty() ? o.uid() : o.id());
  }

  TierResult graphGeometry(SvgModel off, SvgModel ours) {
    TierResult r = new TierResult("T2");
    double ratio = off.width * off.height == 0 ? 1 : (ours.width * ours.height) / (off.width * off.height);
    r.metric("areaRatio", Math.round(ratio * 1000) / 1000.0);
    if (ratio < tol.areaMin() || ratio > tol.areaMax()) {
      r.fail(String.format(Locale.ROOT, "canvas area ratio %.2f outside %.2f..%.2f", ratio, tol.areaMin(), tol.areaMax()));
    }
    boolean offLR = leftToRight(off);
    boolean oursLR = leftToRight(ours);
    // The direction is inferred from the drawing (the source is not available here), so it is only
    // enforced when the official layout is clearly one way and ours is clearly the other way.
    double offBias = bias(off);
    double oursBias = bias(ours);
    r.metric("directionBiasOfficial", Math.round(offBias * 100) / 100.0).metric("directionBiasOurs", Math.round(oursBias * 100) / 100.0);
    if ((offBias > DIRECTION_MARGIN && oursBias < 1 / DIRECTION_MARGIN) || (offBias < 1 / DIRECTION_MARGIN && oursBias > DIRECTION_MARGIN)) {
      r.fail("main direction: official " + (offLR ? "left-to-right" : "top-to-bottom") + ", ours " + (oursLR ? "left-to-right" : "top-to-bottom"));
    }
    // containment
    Set<String> offC = containment(off);
    Set<String> oursC = containment(ours);
    Set<String> names = nodeNames(ours);
    for (String c : offC) {
      String[] p = c.split(" > ", 2);
      if (names.contains(p[0]) && names.contains(p[1]) && !oursC.contains(c)) {
        r.fail("containment lost: " + c);
      }
    }
    for (String c : oursC) {
      String[] p = c.split(" > ", 2);
      if (nodeNames(off).contains(p[0]) && nodeNames(off).contains(p[1]) && !offC.contains(c)) {
        r.fail("containment added: " + c);
      }
    }
    // invariants that must hold in ours unless the oracle breaks them too
    Set<String> offV = violations(off, offLR);
    Set<String> oursV = violations(ours, oursLR);
    int newViolations = 0;
    for (String v : oursV) {
      if (!offV.contains(v)) {
        newViolations++;
        r.fail("invariant broken: " + v);
      }
    }
    // same rank
    int rankBad = 0;
    Map<String, SvgModel.Obj> oursNodes = nodesByName(ours);
    Map<String, SvgModel.Obj> offNodes = nodesByName(off);
    for (SvgModel.Obj l : off.objects) {
      if (!l.kind().equals("link")) {
        continue;
      }
      SvgModel.Obj a = off.find(l.end1());
      SvgModel.Obj b = off.find(l.end2());
      if (a == null || b == null || !isNode(a) || !isNode(b)) {
        continue;
      }
      double od = offLR ? Math.abs(a.box().cx() - b.box().cx()) : Math.abs(a.box().cy() - b.box().cy());
      SvgModel.Obj oa = oursNodes.get(nodeName(a));
      SvgModel.Obj ob = oursNodes.get(nodeName(b));
      if (od <= 1.0 && oa != null && ob != null) {
        double td =
            oursLR ? Math.abs(oa.box().cx() - ob.box().cx()) : Math.abs(oa.box().cy() - ob.box().cy());
        if (td > tol.rankPx()) {
          rankBad++;
          r.fail("same rank in official, not in ours: " + nodeName(a) + " / " + nodeName(b));
        }
      }
    }
    // informational: direction agreement of links
    int agree = 0;
    int total = 0;
    for (SvgModel.Obj l : off.objects) {
      if (!l.kind().equals("link")) {
        continue;
      }
      SvgModel.Obj a = off.find(l.end1());
      SvgModel.Obj b = off.find(l.end2());
      SvgModel.Obj oa = a == null ? null : oursNodes.get(nodeName(a));
      SvgModel.Obj ob = b == null ? null : oursNodes.get(nodeName(b));
      if (a == null || b == null || oa == null || ob == null || !isNode(a) || !isNode(b)) {
        continue;
      }
      total++;
      if (dir(a.box(), b.box()).equals(dir(oa.box(), ob.box()))) {
        agree++;
      }
    }
    r.metric("sameRankViolations", rankBad)
        .metric("newInvariantViolations", newViolations)
        .metric("officialInvariantViolations", offV.size())
        .metric("officialViolationExamples", new ArrayList<>(offV).subList(0, Math.min(3, offV.size())))
        .metric("linkDirectionAgreement", total == 0 ? 1.0 : agree / (double) total);
    if (offNodes.isEmpty() && ours.objects.isEmpty()) {
      r.metric("note", "no entities in official");
    }
    return r;
  }

  private static String dir(Box a, Box b) {
    double dx = b.cx() - a.cx();
    double dy = b.cy() - a.cy();
    if (Math.abs(dx) > Math.abs(dy)) {
      return dx > 0 ? "right" : "left";
    }
    return dy > 0 ? "down" : "up";
  }

  private Map<String, SvgModel.Obj> nodesByName(SvgModel m) {
    Map<String, SvgModel.Obj> map = new HashMap<>();
    for (SvgModel.Obj o : m.objects) {
      if (isNode(o)) {
        map.putIfAbsent(nodeName(o), o);
      }
    }
    return map;
  }

  private Set<String> nodeNames(SvgModel m) {
    Set<String> s = new TreeSet<>(nodesByName(m).keySet());
    for (SvgModel.Obj o : m.objects) {
      if (o.kind().equals("cluster")) {
        s.add(nodeName(o));
      }
    }
    return s;
  }

  private static final double DIRECTION_MARGIN = 1.3;

  private boolean leftToRight(SvgModel m) {
    return bias(m) > 1;
  }

  /** Total horizontal over total vertical extent of the links: above 1 reads left to right. */
  private double bias(SvgModel m) {
    double sx = 0;
    double sy = 0;
    for (SvgModel.Obj l : m.objects) {
      if (!l.kind().equals("link")) {
        continue;
      }
      SvgModel.Obj a = m.find(l.end1());
      SvgModel.Obj b = m.find(l.end2());
      if (a == null || b == null) {
        continue;
      }
      sx += Math.abs(a.box().cx() - b.box().cx());
      sy += Math.abs(a.box().cy() - b.box().cy());
    }
    return sy == 0 ? (sx == 0 ? 1 : 100) : sx / sy;
  }

  private Set<String> containment(SvgModel m) {
    Set<String> out = new TreeSet<>();
    List<SvgModel.Obj> boxes = new ArrayList<>();
    for (SvgModel.Obj o : m.objects) {
      if (isNode(o) || o.kind().equals("cluster")) {
        boxes.add(o);
      }
    }
    for (SvgModel.Obj c : boxes) {
      if (!c.kind().equals("cluster")) {
        continue;
      }
      for (SvgModel.Obj e : boxes) {
        if (e != c && c.box().contains(e.box(), 0.5) && !(e.kind().equals("cluster") && c.box().contains(e.box(), 0.5) && e.box().contains(c.box(), 0.5))) {
          out.add(nodeName(c) + " > " + nodeName(e));
        }
      }
    }
    return out;
  }

  private Set<String> violations(SvgModel m, boolean lr) {
    Set<String> v = new TreeSet<>();
    List<SvgModel.Obj> nodes = new ArrayList<>();
    for (SvgModel.Obj o : m.objects) {
      if (isNode(o)) {
        nodes.add(o);
      }
    }
    for (int i = 0; i < nodes.size(); i++) {
      for (int j = i + 1; j < nodes.size(); j++) {
        if (nodes.get(i).box().overlaps(nodes.get(j).box(), tol.overlapPx())) {
          String a = nodeName(nodes.get(i));
          String b = nodeName(nodes.get(j));
          v.add("node overlap " + (a.compareTo(b) < 0 ? a + " / " + b : b + " / " + a));
        }
      }
    }
    int li = 0;
    for (int oi = 0; oi < m.objects.size(); oi++) {
      SvgModel.Obj l = m.objects.get(oi);
      if (!l.kind().equals("link")) {
        continue;
      }
      li++;
      SvgModel.Obj ea = m.find(l.end1());
      SvgModel.Obj eb = m.find(l.end2());
      for (SvgModel.Obj n : nodes) {
        if (n == ea || n == eb) {
          continue;
        }
        Box inner = new Box(n.box().x() + 2, n.box().y() + 2, n.box().w() - 4, n.box().h() - 4);
        if (inner.w() <= 0 || inner.h() <= 0) {
          continue;
        }
        for (SvgModel.Shape s : m.shapes) {
          if (s.owner() == oi && (s.kind().equals("path") || s.kind().equals("line")) && crosses(s.poly(), inner)) {
            v.add("edge " + m.nameOfRef(l.end1()) + " -> " + m.nameOfRef(l.end2()) + " passes through " + nodeName(n));
            break;
          }
        }
        for (SvgModel.Text t : m.texts) {
          if (t.owner() == oi && t.box().overlaps(inner, 1.0)) {
            v.add("label of " + m.nameOfRef(l.end1()) + " -> " + m.nameOfRef(l.end2()) + " overlaps " + nodeName(n));
            break;
          }
        }
      }
    }
    return v;
  }

  /** True when any segment of the polyline passes through the interior of the box. */
  static boolean crosses(double[] p, Box b) {
    for (int i = 0; i + 3 < p.length; i += 2) {
      if (segmentHits(p[i], p[i + 1], p[i + 2], p[i + 3], b)) {
        return true;
      }
    }
    return false;
  }

  private static boolean segmentHits(double x0, double y0, double x1, double y1, Box b) {
    // Liang-Barsky clipping
    double t0 = 0;
    double t1 = 1;
    double dx = x1 - x0;
    double dy = y1 - y0;
    double[] pp = {-dx, dx, -dy, dy};
    double[] qq = {x0 - b.x(), b.right() - x0, y0 - b.y(), b.bottom() - y0};
    for (int i = 0; i < 4; i++) {
      if (pp[i] == 0) {
        if (qq[i] < 0) {
          return false;
        }
      } else {
        double t = qq[i] / pp[i];
        if (pp[i] < 0) {
          t0 = Math.max(t0, t);
        } else {
          t1 = Math.min(t1, t);
        }
        if (t0 > t1) {
          return false;
        }
      }
    }
    return true;
  }
}
