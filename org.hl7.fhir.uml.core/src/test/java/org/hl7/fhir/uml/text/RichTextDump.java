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
package org.hl7.fhir.uml.text;

import java.util.List;

/**
 * Compact text rendering of a {@link RichText} for expectation files. One block per line:
 *
 * <pre>
 * line [align] "text"{flags} "text"{flags}
 * item level=N ordered=B "text"...
 * rule K "title"...
 * table (then) row [bg] / cell [header] [bg] "text"...
 * </pre>
 *
 * Flags: b i u s w m, c=#colour, bg=#colour, sz=N, f=family, link=url|tip.
 */
final class RichTextDump {

  private RichTextDump() {}

  static String dump(RichText t) {
    StringBuilder sb = new StringBuilder();
    for (RichText.Block b : t.blocks()) {
      if (b instanceof RichText.Line l) {
        sb.append("line ").append(l.align().name().toLowerCase(java.util.Locale.ROOT)).append(runs(l.runs()));
      } else if (b instanceof RichText.ListItem li) {
        sb.append("item level=").append(li.level()).append(" ordered=").append(li.ordered()).append(runs(li.runs()));
      } else if (b instanceof RichText.Rule r) {
        sb.append("rule ").append(r.kind()).append(runs(r.title()));
      } else if (b instanceof RichText.Table tb) {
        sb.append("table");
        for (RichText.Row row : tb.rows()) {
          sb.append("\n  row");
          if (row.background() != null) {
            sb.append(" bg=").append(row.background().toSvg());
          }
          for (RichText.Cell c : row.cells()) {
            sb.append("\n    cell");
            if (c.header()) {
              sb.append(" header");
            }
            if (c.background() != null) {
              sb.append(" bg=").append(c.background().toSvg());
            }
            sb.append(runs(c.runs()));
          }
        }
      }
      sb.append('\n');
    }
    return sb.toString();
  }

  private static String runs(List<Run> runs) {
    StringBuilder sb = new StringBuilder();
    for (Run r : runs) {
      sb.append(" \"").append(r.text().replace("\"", "\\\"")).append('"').append(flags(r.style()));
    }
    return sb.toString();
  }

  private static String flags(TextStyle s) {
    StringBuilder sb = new StringBuilder();
    add(sb, s.bold(), "b");
    add(sb, s.italic(), "i");
    add(sb, s.underline(), "u");
    add(sb, s.strike(), "s");
    add(sb, s.wave(), "w");
    add(sb, s.mono(), "m");
    if (s.color() != null) {
      sb.append(sb.length() == 0 ? "" : ",").append("c=").append(s.color().toSvg());
    }
    if (s.background() != null) {
      sb.append(sb.length() == 0 ? "" : ",").append("bg=").append(s.background().toSvg());
    }
    if (s.size() != null) {
      sb.append(sb.length() == 0 ? "" : ",").append("sz=").append(trim(s.size()));
    }
    if (s.family() != null) {
      sb.append(sb.length() == 0 ? "" : ",").append("f=").append(s.family());
    }
    if (s.link() != null) {
      sb.append(sb.length() == 0 ? "" : ",")
          .append("link=")
          .append(s.link().url())
          .append('|')
          .append(s.link().tooltip() == null ? "" : s.link().tooltip());
    }
    return sb.length() == 0 ? "" : "{" + sb + "}";
  }

  private static void add(StringBuilder sb, boolean on, String f) {
    if (on) {
      sb.append(sb.length() == 0 ? "" : ",").append(f);
    }
  }

  private static String trim(double d) {
    return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
  }
}
