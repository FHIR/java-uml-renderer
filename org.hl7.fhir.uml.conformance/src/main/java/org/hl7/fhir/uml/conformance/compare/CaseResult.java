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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything the comparator found for one case (one source file, with one or more images). */
public final class CaseResult {

  /** Result for one image of a case. */
  public static final class Image {
    public String name;
    public String diagramType = "";
    public Family family = Family.RULE;
    public TierResult t1;
    public TierResult t2;
    public TierResult t3;
    public double t3Score = Double.NaN;
    public String compareImage;
  }

  public final String id;
  public String officialStatus = "";
  public String oursStatus = "";
  public TierResult t0;
  public final List<Image> images = new ArrayList<>();
  public String family = "";
  public String diagramType = "";

  public CaseResult(String id) {
    this.id = id;
  }

  /** True when the oracle produced images, so T1 to T3 are meaningful. */
  public boolean rendered() {
    return officialStatus.equals("ok");
  }

  public boolean t0() {
    return t0 != null && t0.pass;
  }

  public boolean t1() {
    return tier(1);
  }

  public boolean t2() {
    return tier(2);
  }

  public boolean t3() {
    return tier(3);
  }

  private boolean tier(int n) {
    if (!t0()) {
      return false;
    }
    for (Image i : images) {
      TierResult t = n == 1 ? i.t1 : n == 2 ? i.t2 : i.t3;
      if (t == null || !t.pass) {
        return false;
      }
    }
    return true;
  }

  /** Highest tier reached with every lower tier passing: -1 (none) to 3. */
  public int level() {
    if (!t0()) {
      return -1;
    }
    if (!t1()) {
      return 0;
    }
    if (!t2()) {
      return 1;
    }
    return t3() ? 3 : 2;
  }

  /**
   * True when the case passes T3 only because nothing was rasterised: it has images and the T3 of every one of them
   * was skipped (the suites run without the raster tier). Reports print such a pass as not measured (decision 1368
   * item 10).
   */
  public boolean t3Skipped() {
    if (!t3() || images.isEmpty()) {
      return false;
    }
    for (Image i : images) {
      if (i.t3 == null || !Boolean.TRUE.equals(i.t3.metrics.get("skipped"))) {
        return false;
      }
    }
    return true;
  }

  public double minT3Score() {
    double m = Double.NaN;
    for (Image i : images) {
      if (!Double.isNaN(i.t3Score)) {
        m = Double.isNaN(m) ? i.t3Score : Math.min(m, i.t3Score);
      }
    }
    return m;
  }

  public Map<String, Object> toDiffJson(Image i) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("case", id);
    m.put("image", i.name);
    m.put("family", i.family.name());
    m.put("diagramType", i.diagramType);
    m.put("t0", t0.toJson());
    m.put("t1", i.t1 == null ? null : i.t1.toJson());
    m.put("t2", i.t2 == null ? null : i.t2.toJson());
    m.put("t3", i.t3 == null ? null : i.t3.toJson());
    return m;
  }
}
