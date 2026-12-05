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
package org.hl7.fhir.uml.furniture;

/**
 * Per-family constants of the furniture layout, measured on the oracle (see decision 0013). Two
 * presets exist because the oracle frames sequence diagrams and graph-layout diagrams (class,
 * description, state, activity) differently: sequence diagrams inset header, footer and title by 5
 * and round the width differently.
 *
 * @param inset distance of header and footer from the left and right edge and of the header from
 *     the top (sequence 5, graph 0)
 * @param frameTrim canvas width of a body minus this is its frame width, the width furniture is
 *     centred over (sequence 1, graph 7)
 * @param widthTrail canvas width is {@code floor(frame width + widthTrail)} (sequence 2, graph 7)
 * @param bodyBottomGap distance from the body canvas bottom to the legend (sequence 6.287, graph 6)
 * @param legendAlignHonoured whether {@code legend left/right} moves the legend; the oracle
 *     ignores it on sequence diagrams (the box stays centred) and honours it on graph diagrams
 * @param legendSideMargin distance of a left or right legend from the frame edge when honoured
 * @param legendPad padding between the legend box and its text (5 unless a style sets {@code legend { Padding }})
 * @param bottomTrail the canvas is at least {@code floor(last furniture bottom + bottomTrail)} high (7 sequence and
 *     graph, 24 trees)
 * @param sidePad space kept on each side of a title or caption that is wider than the body (15, JSON and YAML 20)
 * @param legendFrameExtra how much wider than the legend box the frame is when a legend is the widest furniture
 *     (default 4 plus the side padding twice; class-like diagrams 24)
 * @param legendBottomTrail the canvas is at least {@code floor(legend bottom + legendBottomTrail)} high when the
 *     legend is the last furniture (default the usual bottom trail; 19 for class-like, sequence and activity diagrams)
 * @param captionLift a caption with no legend above it sits this much higher than after a legend (class-like
 *     diagrams 25: the caption is 11 below the body, not 36)
 * @param floorCanvas whether the furniture-framed canvas is {@code floor(shift + natural size) + 1} (activity) rather than
 *     the shift plus the body canvas, rounded up
 * @param defaultFontSizeApplies whether {@code skinparam defaultFontSize} sets the size of the title, header,
 *     footer, caption and legend (true except for activity diagrams: the title stays 14, decision 0321)
 * @param titleRaise how much higher than its usual place the title text is drawn, the body staying where it was
 *     (activity diagrams in the plain theme 5: corpus MII-PRO-Terminologie-Entscheidungsbaum, THM-03-activity/plain)
 */
public record FurnitureMetrics(double inset, double frameTrim, double widthTrail,
    double bodyBottomGap, boolean legendAlignHonoured, double legendSideMargin, double legendPad,
    double bottomTrail, double sidePad, boolean defaultFontSizeApplies, boolean floorCanvas,
    double legendFrameExtra, double legendBottomTrail, double captionLift, double titleRaise) {

  /** The fourteen-argument form: the title sits where the inset puts it. */
  public FurnitureMetrics(double inset, double frameTrim, double widthTrail, double bodyBottomGap,
      boolean legendAlignHonoured, double legendSideMargin, double legendPad, double bottomTrail, double sidePad,
      boolean defaultFontSizeApplies, boolean floorCanvas, double legendFrameExtra, double legendBottomTrail,
      double captionLift) {
    this(inset, frameTrim, widthTrail, bodyBottomGap, legendAlignHonoured, legendSideMargin, legendPad, bottomTrail,
        sidePad, defaultFontSizeApplies, floorCanvas, legendFrameExtra, legendBottomTrail, captionLift, 0);
  }

  /**
   * Whether a legend at the top sits 17 below the body top and the body 8 below it even when there is no title or
   * header (sequence diagrams, whose furniture inset is 5; SEQ-41-legend-canvas, decision 1323).
   */
  public boolean legendTopLikeTitled() {
    return inset == 5;
  }

  /**
   * Whether {@code legend right} puts the legend 17 from the right edge of the frame although {@code legend left} is
   * ignored (sequence diagrams: TXT-08-legend-table-families e-sequence; decision 1323).
   */
  public boolean legendRightHonoured() {
    return inset == 5;
  }

  /**
   * Eleven-argument form: a legend widens the frame by its box plus 4 plus the side padding twice, and a canvas whose
   * last element is the legend reaches the usual bottom trail beyond it.
   */
  public FurnitureMetrics(double inset, double frameTrim, double widthTrail, double bodyBottomGap,
      boolean legendAlignHonoured, double legendSideMargin, double legendPad, double bottomTrail, double sidePad,
      boolean defaultFontSizeApplies, boolean floorCanvas) {
    this(inset, frameTrim, widthTrail, bodyBottomGap, legendAlignHonoured, legendSideMargin, legendPad, bottomTrail,
        sidePad, defaultFontSizeApplies, floorCanvas, 4 + 2 * sidePad, bottomTrail, 0);
  }

  /** Ten-argument form: the canvas is rounded up from the body canvas. */
  public FurnitureMetrics(double inset, double frameTrim, double widthTrail, double bodyBottomGap,
      boolean legendAlignHonoured, double legendSideMargin, double legendPad, double bottomTrail, double sidePad,
      boolean defaultFontSizeApplies) {
    this(inset, frameTrim, widthTrail, bodyBottomGap, legendAlignHonoured, legendSideMargin, legendPad, bottomTrail,
        sidePad, defaultFontSizeApplies, false);
  }

  /** Nine-argument form: {@code defaultFontSize} applies. */
  public FurnitureMetrics(double inset, double frameTrim, double widthTrail, double bodyBottomGap,
      boolean legendAlignHonoured, double legendSideMargin, double legendPad, double bottomTrail, double sidePad) {
    this(inset, frameTrim, widthTrail, bodyBottomGap, legendAlignHonoured, legendSideMargin, legendPad, bottomTrail,
        sidePad, true);
  }

  /** The usual side padding of 15. */
  public FurnitureMetrics(double inset, double frameTrim, double widthTrail, double bodyBottomGap,
      boolean legendAlignHonoured, double legendSideMargin, double legendPad, double bottomTrail) {
    this(inset, frameTrim, widthTrail, bodyBottomGap, legendAlignHonoured, legendSideMargin, legendPad, bottomTrail, 15,
        true);
  }

  /** The same metrics with another legend padding. */
  public FurnitureMetrics withLegendPad(double pad) {
    return new FurnitureMetrics(inset, frameTrim, widthTrail, bodyBottomGap, legendAlignHonoured, legendSideMargin, pad,
        bottomTrail, sidePad, defaultFontSizeApplies, floorCanvas, legendFrameExtra, legendBottomTrail, captionLift,
        titleRaise);
  }

  /** The same metrics with a caption that is lifted when no legend sits above it. */
  public FurnitureMetrics withCaptionLift(double lift) {
    return new FurnitureMetrics(inset, frameTrim, widthTrail, bodyBottomGap, legendAlignHonoured, legendSideMargin,
        legendPad, bottomTrail, sidePad, defaultFontSizeApplies, floorCanvas, legendFrameExtra, legendBottomTrail, lift,
        titleRaise);
  }

  /** The same metrics with another legend frame width and trail below a last legend. */
  public FurnitureMetrics withLegendFrame(double frameExtra, double bottomTrailBelowLegend) {
    return new FurnitureMetrics(inset, frameTrim, widthTrail, bodyBottomGap, legendAlignHonoured, legendSideMargin,
        legendPad, bottomTrail, sidePad, defaultFontSizeApplies, floorCanvas, frameExtra, bottomTrailBelowLegend,
        captionLift, titleRaise);
  }

  /** The same metrics with the title drawn {@code raise} higher and the body where it was. */
  public FurnitureMetrics withTitleRaise(double raise) {
    return new FurnitureMetrics(inset, frameTrim, widthTrail, bodyBottomGap, legendAlignHonoured, legendSideMargin,
        legendPad, bottomTrail, sidePad, defaultFontSizeApplies, floorCanvas, legendFrameExtra, legendBottomTrail,
        captionLift, raise);
  }

  /** Sequence diagrams (DEF-08 a, b; DEF-19 h). */
  public static final FurnitureMetrics SEQUENCE =
      new FurnitureMetrics(5, 1, 2, 6.287, false, 0, 5, 7).withLegendFrame(34, 19);

  /** Class, description, state and activity diagrams (DEF-08 c; corpus legends). */
  public static final FurnitureMetrics GRAPH =
      new FurnitureMetrics(0, 7, 7, 6, true, 12, 5, 7, 15, false).withLegendFrame(24, 19).withCaptionLift(25);

  /**
   * Activity diagrams (decision 0330): like {@link #GRAPH} but the title, header and footer are inset 10 (title baseline
   * 33.5, not 23.5), a left or right legend is 22 from the frame edge, furniture is centred over the canvas minus 1 and a title wider than the body pads 20 each side
   * (ACT-16/a, i; the corpus titles).
   */
  public static final FurnitureMetrics ACTIVITY =
      new FurnitureMetrics(10, 1, 2, 6, true, 22, 5, 7, 20, false, true).withLegendFrame(44, 19);

  /** JSON and YAML diagrams (JSN-01/n, JSN-02/k): title at x = 20 over a frame 40 wider than it, body shifted 37.488. */
  public static final FurnitureMetrics DATA = new FurnitureMetrics(10, 1, 2, 6, false, 0, 5, 7, 20);

  /**
   * Mindmap and WBS diagrams (corpus titles: the title is 20 below the top, the frame is the unrounded body width minus
   * 1 and the canvas is {@code ceil(frame) + 1}).
   */
  public static final FurnitureMetrics TREE = new FurnitureMetrics(10, 1, 2, 2, true, 22, 5, 24);
}
