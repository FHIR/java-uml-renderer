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
package org.hl7.fhir.uml.graph.clazz;

import java.awt.Font;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.hl7.fhir.uml.draw.PathData;

/**
 * The letter drawn in the circle of a class header (C, I, A, E, a custom spot letter), as a filled vector outline
 * centred on the circle, the way the reference output draws it (a {@code path} filled black, class.md section 1). The
 * outline comes from the JDK's bold sans-serif face, so its exact points are machine dependent; only its presence and
 * colour are part of the content comparison.
 */
final class SpotGlyph {

  private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
  /** Outline points per letter, relative to the letter's centre; bounded cache (letters come from the source). */
  private static final Map<Integer, List<double[]>> CACHE = new ConcurrentHashMap<>();

  private SpotGlyph() {
  }

  /** The outline of {@code letter} centred at (cx, cy); null when the letter has no outline. */
  static PathData at(int letter, double cx, double cy) {
    List<double[]> cmds = outline(letter);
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

  private static List<double[]> outline(int letter) {
    if (CACHE.size() > 256) {
      CACHE.clear();
    }
    return CACHE.computeIfAbsent(letter, SpotGlyph::compute);
  }

  private static List<double[]> compute(int letter) {
    try {
      Font f = new Font(Font.SANS_SERIF, Font.BOLD, 1).deriveFont(17f);
      GlyphVector gv = f.createGlyphVector(FRC, new String(Character.toChars(letter)));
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
