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

import java.time.Duration;
import java.util.Objects;

/**
 * Settings for one layout. Immutable; the {@code with...} methods return changed copies. Defaults are the measured
 * values of graph-layout.md (section 7 spacing, section 9 margins).
 */
public final class LayoutOptions {

  private static final LayoutOptions DEFAULTS = new LayoutOptions(Direction.TOP_TO_BOTTOM, 18, 36,
      Duration.ofSeconds(30), new double[] {6, 12, 16, 16}, new double[] {14, 4, 8, 24}, false, false, false, StatePlacement.NONE, false);

  private final Direction direction;
  private final double nodeSep;
  private final double rankSep;
  private final Duration budget;
  private final double[] nodeMargins;
  private final double[] clusterMargins;
  private final boolean unlinkedRanked;
  private final boolean longestPair;
  private final boolean labelledRankGaps;
  private enum StatePlacement { NONE, TOP_LEVEL, COMPOSITE }
  private final StatePlacement statePlacement;
  private final boolean rankClassMembers;

  private LayoutOptions(Direction direction, double nodeSep, double rankSep, Duration budget, double[] nodeMargins,
      double[] clusterMargins, boolean unlinkedRanked, boolean longestPair, boolean labelledRankGaps,
      StatePlacement statePlacement, boolean rankClassMembers) {
    this.direction = direction;
    this.nodeSep = nodeSep;
    this.rankSep = rankSep;
    this.budget = budget;
    this.nodeMargins = nodeMargins;
    this.clusterMargins = clusterMargins;
    this.unlinkedRanked = unlinkedRanked;
    this.longestPair = longestPair;
    this.labelledRankGaps = labelledRankGaps;
    this.statePlacement = statePlacement;
    this.rankClassMembers = rankClassMembers;
  }

  public static LayoutOptions defaults() {
    return DEFAULTS;
  }

  public Direction direction() {
    return direction;
  }

  /** Clear gap between neighbours on one rank (skinparam {@code nodesep}). Default 18. */
  public double nodeSep() {
    return nodeSep;
  }

  /**
   * Requested gap between ranks (skinparam {@code ranksep}). Default 36. The gap used is {@code max(rankSep, 8)}
   * (graph-layout.md section 7).
   */
  public double rankSep() {
    return rankSep;
  }

  /** Wall-clock budget; when spent, the remaining steps use cheaper fallbacks and the result reports it. */
  public Duration budget() {
    return budget;
  }

  /** Canvas margins around nodes, labels and edges: left, top, right, bottom. Default 6, 12, 16, 16. */
  public double[] nodeMargins() {
    return nodeMargins.clone();
  }

  /** Canvas margins around clusters: left, top, right, bottom. Default 14, 4, 8, 24. */
  public double[] clusterMargins() {
    return clusterMargins.clone();
  }

  public LayoutOptions withDirection(Direction d) {
    return new LayoutOptions(Objects.requireNonNull(d, "direction"), nodeSep, rankSep, budget, nodeMargins,
        clusterMargins, unlinkedRanked, longestPair, labelledRankGaps, statePlacement, rankClassMembers);
  }

  /** Non-finite or negative values are ignored (the current value is kept). */
  public LayoutOptions withNodeSep(double v) {
    return Double.isFinite(v) && v >= 0 && v <= 100_000
        ? new LayoutOptions(direction, v, rankSep, budget, nodeMargins, clusterMargins, unlinkedRanked, longestPair, labelledRankGaps, statePlacement, rankClassMembers)
        : this;
  }

  /** Non-finite or negative values are ignored (the current value is kept). */
  public LayoutOptions withRankSep(double v) {
    return Double.isFinite(v) && v >= 0 && v <= 100_000
        ? new LayoutOptions(direction, nodeSep, v, budget, nodeMargins, clusterMargins, unlinkedRanked, longestPair, labelledRankGaps, statePlacement, rankClassMembers)
        : this;
  }

  /** Zero or negative durations are ignored. */
  public LayoutOptions withBudget(Duration d) {
    return d != null && !d.isNegative() && !d.isZero()
        ? new LayoutOptions(direction, nodeSep, rankSep, d, nodeMargins, clusterMargins, unlinkedRanked, longestPair, labelledRankGaps, statePlacement, rankClassMembers)
        : this;
  }

  /**
   * True when nodes without an edge are ranked as components of their own (one row, vertically centred, the way
   * the state and legacy activity diagrams of the oracle place them) instead of going to the grid of unlinked nodes
   * the class diagrams use (graph-layout.md section 6). Default false.
   */
  public boolean unlinkedRanked() {
    return unlinkedRanked;
  }

  /** Selects ranking of unlinked nodes (see {@link #unlinkedRanked()}). */
  public LayoutOptions withUnlinkedRanked(boolean v) {
    return new LayoutOptions(direction, nodeSep, rankSep, budget, nodeMargins, clusterMargins, v, longestPair, labelledRankGaps, statePlacement, rankClassMembers);
  }

  /**
   * True when parallel links of one pair collapse to the longest one (description and state diagrams, graph-layout.md
   * 20.1 R-D2); false when any flat link makes the whole pair flat (the class family, 16.3). Default false.
   */
  public boolean longestPair() {
    return longestPair;
  }

  /** Selects the parallel-link rule (see {@link #longestPair()}). */
  public LayoutOptions withLongestPair(boolean v) {
    return new LayoutOptions(direction, nodeSep, rankSep, budget, nodeMargins, clusterMargins, unlinkedRanked, v, labelledRankGaps, statePlacement, rankClassMembers);
  }

  /** Reduces parallel class member links by their original endpoints in top-to-bottom layouts. */
  public LayoutOptions withClassMemberRanking() {
    return new LayoutOptions(direction, nodeSep, rankSep, budget, nodeMargins, clusterMargins, unlinkedRanked,
        longestPair, labelledRankGaps, statePlacement, true);
  }

  boolean rankClassMembers() {
    return rankClassMembers;
  }

  /** Applies the labelled rank grid measured in the state, description and class probes (width-fit.md G1). */
  public LayoutOptions withLabelledRankGaps() {
    return new LayoutOptions(direction, nodeSep, rankSep, budget, nodeMargins, clusterMargins, unlinkedRanked,
        longestPair, true, statePlacement, rankClassMembers);
  }

  boolean labelledRankGaps() {
    return labelledRankGaps;
  }

  /** Selects the midpoint label slots verified for state diagrams (width-fit.md L1). */
  public LayoutOptions forStateDiagram(boolean topLevel) {
    return new LayoutOptions(direction, nodeSep, rankSep, budget, nodeMargins, clusterMargins, unlinkedRanked,
        longestPair, labelledRankGaps, topLevel ? StatePlacement.TOP_LEVEL : StatePlacement.COMPOSITE,
        rankClassMembers);
  }

  boolean stateLayout() {
    return statePlacement != StatePlacement.NONE;
  }

  boolean stateTopLevel() {
    return statePlacement == StatePlacement.TOP_LEVEL;
  }

  public LayoutOptions withNodeMargins(double left, double top, double right, double bottom) {
    return new LayoutOptions(direction, nodeSep, rankSep, budget, margins(left, top, right, bottom), clusterMargins, unlinkedRanked, longestPair, labelledRankGaps, statePlacement, rankClassMembers);
  }

  public LayoutOptions withClusterMargins(double left, double top, double right, double bottom) {
    return new LayoutOptions(direction, nodeSep, rankSep, budget, nodeMargins, margins(left, top, right, bottom), unlinkedRanked, longestPair, labelledRankGaps, statePlacement, rankClassMembers);
  }

  private static double[] margins(double l, double t, double r, double b) {
    return new double[] {Size.clean(l), Size.clean(t), Size.clean(r), Size.clean(b)};
  }

  double nodeMargin(int i) {
    return nodeMargins[i];
  }

  double clusterMargin(int i) {
    return clusterMargins[i];
  }
}
