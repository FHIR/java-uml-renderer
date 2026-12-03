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
package org.hl7.fhir.uml.sequence;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Inline SVG sprites ({@code sprite name <svg ...>}) used in labels as {@code <$name>}. A sprite token is replaced by
 * one private-use character before layout; this measurer gives that character the sprite's width, and the drawing
 * turns it back into converted path elements (decision 0130).
 */
final class Sprites implements TextMeasurer {

  private static final char BASE = '\uE100';
  private static final Pattern TOKEN = Pattern.compile("<\\$([A-Za-z0-9_]+)(?:\\{[^}]*})?>");
  private static final Pattern NUM = Pattern.compile("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?");

  /** One sprite: its size and its paths in sprite coordinates, scaled to the declared width and height. */
  record Sprite(String name, double width, double height, List<PathData> paths) {}

  private final TextMeasurer base;
  private final List<Sprite> sprites;
  private final Map<String, Integer> index = new LinkedHashMap<>();

  private Sprites(TextMeasurer base, List<Sprite> sprites) {
    this.base = base;
    this.sprites = sprites;
    for (int i = 0; i < sprites.size(); i++) {
      index.put(sprites.get(i).name().toLowerCase(Locale.ROOT), i);
    }
  }

  /** The measurer to use: {@code base} itself when the diagram defines no usable inline sprite. */
  static TextMeasurer of(List<Directive> directives, TextMeasurer base) {
    List<Sprite> list = new ArrayList<>();
    for (Directive d : directives) {
      if (!d.keyword().equals("sprite")) {
        continue;
      }
      Sprite s = parse(d.text() + "\n" + String.join("\n", d.body()));
      if (s != null) {
        list.add(s);
      }
    }
    return list.isEmpty() ? base : new Sprites(base, list);
  }

  static Sprite parse(String text) {
    Matcher head = Pattern.compile("^\\s*\\$?([A-Za-z0-9_]+)\\s+(<svg\\b[^>]*>)", Pattern.DOTALL).matcher(text);
    if (!head.find()) {
      return null;
    }
    String svg = head.group(2);
    double w = attr(svg, "width", Double.NaN);
    double h = attr(svg, "height", Double.NaN);
    double[] vb = viewBox(svg);
    if (Double.isNaN(w)) {
      w = vb == null ? 16 : vb[2];
    }
    if (Double.isNaN(h)) {
      h = vb == null ? w : vb[3];
    }
    double sx = vb == null || vb[2] <= 0 ? 1 : w / vb[2];
    double sy = vb == null || vb[3] <= 0 ? 1 : h / vb[3];
    List<PathData> paths = new ArrayList<>();
    Matcher pm = Pattern.compile("<path\\b[^>]*?\\sd\\s*=\\s*\"([^\"]*)\"", Pattern.DOTALL).matcher(text);
    while (pm.find()) {
      PathData pd = convert(pm.group(1), sx, sy, vb == null ? 0 : vb[0], vb == null ? 0 : vb[1]);
      if (pd != null && !pd.commands().isEmpty()) {
        paths.add(pd);
      }
    }
    return paths.isEmpty() ? null : new Sprite(head.group(1), w, h, paths);
  }

  private static double attr(String tag, String name, double dflt) {
    Matcher m = Pattern.compile("\\s" + name + "\\s*=\\s*\"\\s*([-+0-9.eE]+)\\s*(?:px)?\\s*\"").matcher(tag);
    if (m.find()) {
      try {
        return Double.parseDouble(m.group(1));
      } catch (NumberFormatException e) {
        return dflt;
      }
    }
    return dflt;
  }

  private static double[] viewBox(String tag) {
    Matcher m = Pattern.compile("viewBox\\s*=\\s*\"([^\"]*)\"").matcher(tag);
    if (!m.find()) {
      return null;
    }
    Matcher n = NUM.matcher(m.group(1));
    double[] v = new double[4];
    for (int i = 0; i < 4; i++) {
      if (!n.find()) {
        return null;
      }
      v[i] = Double.parseDouble(n.group());
    }
    return v;
  }

  // ---- path conversion

  /** Converts an SVG path to absolute {@code M L C Q A} commands scaled by (sx, sy); {@code Z} is dropped. */
  static PathData convert(String d, double sx, double sy, double ox, double oy) {
    PathData out = new PathData();
    int[] pos = {0};
    double cx = 0;
    double cy = 0;
    double startX = 0;
    double startY = 0;
    double lastCx = 0; // last cubic or quad control point, for S and T
    double lastCy = 0;
    char prev = ' ';
    char cmd = ' ';
    int n = d.length();
    while (true) {
      skipSep(d, pos);
      if (pos[0] >= n) {
        break;
      }
      char c = d.charAt(pos[0]);
      if (Character.isLetter(c)) {
        cmd = c;
        pos[0]++;
        if (cmd == 'z' || cmd == 'Z') {
          cx = startX;
          cy = startY;
          prev = 'Z';
          continue;
        }
      } else if (cmd == ' ' || cmd == 'z' || cmd == 'Z') {
        return null;
      }
      boolean rel = Character.isLowerCase(cmd);
      char up = Character.toUpperCase(cmd);
      double[] a;
      switch (up) {
        case 'M', 'L', 'T' -> a = nums(d, pos, 2);
        case 'H', 'V' -> a = nums(d, pos, 1);
        case 'C' -> a = nums(d, pos, 6);
        case 'S', 'Q' -> a = nums(d, pos, 4);
        case 'A' -> a = arc(d, pos);
        default -> {
          return null;
        }
      }
      if (a == null) {
        return null;
      }
      double bx = rel ? cx : 0;
      double by = rel ? cy : 0;
      switch (up) {
        case 'M' -> {
          cx = bx + a[0];
          cy = by + a[1];
          startX = cx;
          startY = cy;
          out.moveTo(px(cx, sx, ox), px(cy, sy, oy));
          cmd = rel ? 'l' : 'L';
        }
        case 'L' -> {
          cx = bx + a[0];
          cy = by + a[1];
          out.lineTo(px(cx, sx, ox), px(cy, sy, oy));
        }
        case 'H' -> {
          cx = bx + a[0];
          out.lineTo(px(cx, sx, ox), px(cy, sy, oy));
        }
        case 'V' -> {
          cy = by + a[0];
          out.lineTo(px(cx, sx, ox), px(cy, sy, oy));
        }
        case 'C' -> {
          out.cubicTo(px(bx + a[0], sx, ox), px(by + a[1], sy, oy), px(bx + a[2], sx, ox), px(by + a[3], sy, oy),
              px(bx + a[4], sx, ox), px(by + a[5], sy, oy));
          lastCx = bx + a[2];
          lastCy = by + a[3];
          cx = bx + a[4];
          cy = by + a[5];
        }
        case 'S' -> {
          double x1 = prev == 'C' || prev == 'S' ? 2 * cx - lastCx : cx;
          double y1 = prev == 'C' || prev == 'S' ? 2 * cy - lastCy : cy;
          out.cubicTo(px(x1, sx, ox), px(y1, sy, oy), px(bx + a[0], sx, ox), px(by + a[1], sy, oy),
              px(bx + a[2], sx, ox), px(by + a[3], sy, oy));
          lastCx = bx + a[0];
          lastCy = by + a[1];
          cx = bx + a[2];
          cy = by + a[3];
        }
        case 'Q' -> {
          out.quadTo(px(bx + a[0], sx, ox), px(by + a[1], sy, oy), px(bx + a[2], sx, ox), px(by + a[3], sy, oy));
          lastCx = bx + a[0];
          lastCy = by + a[1];
          cx = bx + a[2];
          cy = by + a[3];
        }
        case 'T' -> {
          double x1 = prev == 'Q' || prev == 'T' ? 2 * cx - lastCx : cx;
          double y1 = prev == 'Q' || prev == 'T' ? 2 * cy - lastCy : cy;
          out.quadTo(px(x1, sx, ox), px(y1, sy, oy), px(bx + a[0], sx, ox), px(by + a[1], sy, oy));
          lastCx = x1;
          lastCy = y1;
          cx = bx + a[0];
          cy = by + a[1];
        }
        default -> { // A
          out.arcTo(Math.abs(a[0] * sx), Math.abs(a[1] * sy), a[2], a[3] != 0, a[4] != 0,
              px(bx + a[5], sx, ox), px(by + a[6], sy, oy));
          cx = bx + a[5];
          cy = by + a[6];
        }
      }
      prev = up;
    }
    return out;
  }

  private static double px(double v, double scale, double origin) {
    return (v - origin) * scale;
  }

  private static void skipSep(String d, int[] pos) {
    while (pos[0] < d.length() && (Character.isWhitespace(d.charAt(pos[0])) || d.charAt(pos[0]) == ',')) {
      pos[0]++;
    }
  }

  private static double[] nums(String d, int[] pos, int count) {
    double[] v = new double[count];
    for (int i = 0; i < count; i++) {
      Double x = number(d, pos);
      if (x == null) {
        return null;
      }
      v[i] = x;
    }
    return v;
  }

  private static Double number(String d, int[] pos) {
    skipSep(d, pos);
    Matcher m = NUM.matcher(d);
    m.region(pos[0], d.length());
    if (!m.lookingAt()) {
      return null;
    }
    pos[0] = m.end();
    return Double.parseDouble(m.group());
  }

  /** Arc operands: rx ry rotation large-arc sweep x y, where the two flags may be written without separators. */
  private static double[] arc(String d, int[] pos) {
    double[] v = new double[7];
    for (int i = 0; i < 7; i++) {
      if (i == 3 || i == 4) {
        skipSep(d, pos);
        if (pos[0] >= d.length() || d.charAt(pos[0]) != '0' && d.charAt(pos[0]) != '1') {
          return null;
        }
        v[i] = d.charAt(pos[0]) - '0';
        pos[0]++;
      } else {
        Double x = number(d, pos);
        if (x == null) {
          return null;
        }
        v[i] = x;
      }
    }
    return v;
  }

  // ---- marking and measuring

  /** Replaces every known {@code <$name>} in {@code s} by its marker character. */
  String mark(String s) {
    if (s == null || s.indexOf("<$") < 0) {
      return s;
    }
    Matcher m = TOKEN.matcher(s);
    StringBuilder sb = new StringBuilder();
    while (m.find()) {
      Integer i = index.get(m.group(1).toLowerCase(Locale.ROOT));
      m.appendReplacement(sb, i == null ? Matcher.quoteReplacement(m.group()) : String.valueOf((char) (BASE + i)));
    }
    m.appendTail(sb);
    return sb.toString();
  }

  static boolean isMarker(char c) {
    return c >= BASE && c < BASE + 0x100;
  }

  Sprite sprite(char marker) {
    int i = marker - BASE;
    return i >= 0 && i < sprites.size() ? sprites.get(i) : null;
  }

  @Override
  public double width(String text, FontSpec font) {
    if (text == null || text.isEmpty()) {
      return 0;
    }
    double w = 0;
    int from = 0;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (isMarker(c) && sprite(c) != null) {
        w += base.width(text.substring(from, i), font) + sprite(c).width();
        from = i + 1;
      }
    }
    return w + base.width(text.substring(from), font);
  }

  @Override
  public double lineHeight(FontSpec font) {
    return base.lineHeight(font);
  }

  @Override
  public double ascent(FontSpec font) {
    return base.ascent(font);
  }

  /** A sprite sits {@link #RISE} above the baseline of 13 px text, which can lift the line's ascent. */
  static final double RISE = 13.245;

  private double raise(String text, FontSpec font) {
    if (text == null || text.chars().noneMatch(c -> isMarker((char) c))) {
      return 0;
    }
    return Math.max(0, RISE * font.size() / 13 - base.ascent(font));
  }

  @Override
  public double ascent(String text, FontSpec font) {
    return base.ascent(font) + raise(text, font);
  }

  @Override
  public double lineHeight(String text, FontSpec font) {
    return base.lineHeight(font) + raise(text, font);
  }
}
