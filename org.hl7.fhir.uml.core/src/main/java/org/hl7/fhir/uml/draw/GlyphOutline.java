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
package org.hl7.fhir.uml.draw;

import java.awt.Font;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.hl7.fhir.uml.layout.Regex;

/**
 * Text drawn as a filled vector outline centred on a point, the way the reference output draws the letter of a class
 * header's circle (C, I, A, E, a custom spot letter: bold 17, class.md section 1) and the name of an activity connector
 * ({@code (A)}: plain 14, activity.md section 13). The outline comes from the JDK's sans-serif face, so its exact points
 * are machine dependent; only its presence and colour are part of the content comparison. Drawing code reaches it only
 * through {@code furniture.TextDrawing.centredGlyph}, which uses the bundled outlines instead for a request with
 * built-in font metrics (docs/spec/font-metrics.md section 4).
 */
public final class GlyphOutline {

  private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
  /** Outline points per text and face, relative to the outline's centre; bounded cache (text comes from the source). */
  private static final Map<String, List<double[]>> CACHE = new ConcurrentHashMap<>();

  private GlyphOutline() {
  }

  /** The bold 17 outline of one letter centred at (cx, cy); null when the letter has no outline. */
  public static PathData spot(int letter, double cx, double cy) {
    return at(new String(Character.toChars(letter)), true, 17f, cx, cy);
  }

  /** The outline of {@code text} in sans-serif of {@code size}, centred at (cx, cy); null when it has no outline. */
  public static PathData at(String text, boolean bold, float size, double cx, double cy) {
    List<double[]> cmds = outline(text, bold, size);
    if (cmds.isEmpty()) {
      return null;
    }
    PathData d = new PathData();
    for (double[] c : cmds) {
      switch ((int) c[0]) {
        case PathIterator.SEG_MOVETO -> d.moveTo(r(cx + c[1]), r(cy + c[2]));
        case PathIterator.SEG_LINETO -> d.lineTo(r(cx + c[1]), r(cy + c[2]));
        case PathIterator.SEG_QUADTO -> d.quadTo(r(cx + c[1]), r(cy + c[2]), r(cx + c[3]), r(cy + c[4]));
        case PathIterator.SEG_CUBICTO -> d.cubicTo(r(cx + c[1]), r(cy + c[2]), r(cx + c[3]), r(cy + c[4]),
            r(cx + c[5]), r(cy + c[6]));
        default -> d.close();
      }
    }
    return d;
  }

  private static double r(double v) {
    return Math.round(v * 1000) / 1000.0;
  }

  private static List<double[]> outline(String text, boolean bold, float size) {
    if (CACHE.size() > 256) {
      CACHE.clear();
    }
    return CACHE.computeIfAbsent((bold ? "b" : "p") + size + ":" + text, k -> compute(text, bold, size));
  }

  private static List<double[]> compute(String text, boolean bold, float size) {
    try {
      // an unpaired surrogate costs the JDK about a millisecond to lay out (decision 1347)
      text = Regex.replaceAll(text, "[\\ud800-\\udbff](?![\\udc00-\\udfff])|(?<![\\ud800-\\udbff])[\\udc00-\\udfff]", "\ufffd");
      Font f = new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, 1).deriveFont(size);
      GlyphVector gv = f.createGlyphVector(FRC, text);
      Shape s = gv.getOutline();
      Rectangle2D b = s.getBounds2D();
      if (b.isEmpty()) {
        return List.of();
      }
      double ox = b.getCenterX();
      double oy = b.getCenterY();
      java.util.ArrayList<double[]> out = new java.util.ArrayList<>();
      double[] p = new double[6];
      for (PathIterator it = s.getPathIterator(null); !it.isDone(); it.next()) {
        int t = it.currentSegment(p);
        switch (t) {
          case PathIterator.SEG_MOVETO, PathIterator.SEG_LINETO -> out.add(new double[] {t, p[0] - ox, p[1] - oy});
          case PathIterator.SEG_QUADTO -> out.add(new double[] {t, p[0] - ox, p[1] - oy, p[2] - ox, p[3] - oy});
          case PathIterator.SEG_CUBICTO -> out.add(new double[] {t, p[0] - ox, p[1] - oy, p[2] - ox, p[3] - oy,
              p[4] - ox, p[5] - oy});
          default -> out.add(new double[] {PathIterator.SEG_CLOSE});
        }
      }
      return List.copyOf(out);
    } catch (RuntimeException | LinkageError e) {
      return List.of();
    }
  }
}
