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

package org.hl7.fhir.uml.conformance.report;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.hl7.fhir.uml.conformance.compare.CaseResult;
import org.hl7.fhir.uml.conformance.compare.Scorecard;

/** Writes the browsable gallery: summary by family and type, and a filterable table of cases. */
public final class HtmlReport {

  private HtmlReport() {}

  /**
   * Writes {@code index.html} into {@code reportDir}. Picture and diff links are relative to it and
   * assume diffs live in {@code ../diff/<suite>/<case id>/}.
   */
  public static void write(Path reportDir, String suite, Scorecard sc, List<CaseResult> results, List<String> warnings)
      throws IOException {
    Files.createDirectories(reportDir);
    StringBuilder h = new StringBuilder(64 * 1024);
    h.append("<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">")
        .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
        .append("<title>Conformance report: ").append(esc(suite)).append("</title><style>")
        .append("body{font:14px/1.4 system-ui,sans-serif;margin:16px;color:#1b1b1b;background:#fff}")
        .append("table{border-collapse:collapse;margin:8px 0}td,th{border:1px solid #ccc;padding:3px 8px;text-align:left}")
        .append("th{background:#f0f0f0}.ok{background:#d9f2d9}.bad{background:#f7d4d4}.na{background:#eee;color:#777}")
        .append("td.n{text-align:right}details{margin:0}summary{cursor:pointer}pre{white-space:pre-wrap;margin:4px 0;font-size:12px}")
        .append("#filters{margin:8px 0}#filters label{margin-right:12px}img{max-width:100%}")
        .append("@media (prefers-color-scheme: dark){body{background:#161616;color:#e6e6e6}th{background:#2a2a2a}")
        .append("td,th{border-color:#444}.ok{background:#1f4a1f}.bad{background:#5a2222}.na{background:#2a2a2a;color:#aaa}}")
        .append("</style></head><body>");
    h.append("<h1>Conformance report: ").append(esc(suite)).append("</h1>");
    Map<String, Object> o = sc.oracle;
    h.append("<p>Oracle ").append(esc(String.valueOf(o.get("version")))).append(", layout engine ")
        .append(esc(String.valueOf(o.get("layoutEngine")))).append(", font set ")
        .append(esc(String.valueOf(o.get("fontListHash")).substring(0, Math.min(12, String.valueOf(o.get("fontListHash")).length()))))
        .append("</p>");
    for (String w : warnings) {
      h.append("<p class=\"bad\">Warning: ").append(esc(w)).append("</p>");
    }
    summary(h, results);
    h.append("<div id=\"filters\"><label>Family <select id=\"f-fam\"><option value=\"\">all</option>");
    for (String f : new String[] {"RULE", "GRAPH"}) {
      h.append("<option>").append(f).append("</option>");
    }
    h.append("</select></label><label>Type <select id=\"f-type\"><option value=\"\">all</option>");
    Map<String, Integer> types = new TreeMap<>();
    for (CaseResult r : results) {
      types.merge(r.diagramType, 1, Integer::sum);
    }
    for (String t : types.keySet()) {
      h.append("<option>").append(esc(t)).append("</option>");
    }
    h.append("</select></label><label>Result <select id=\"f-res\"><option value=\"\">all</option>")
        .append("<option value=\"fail\">any tier failing</option><option value=\"t0\">fails T0</option>")
        .append("<option value=\"t1\">fails T1</option><option value=\"t2\">fails T2</option>")
        .append("<option value=\"t3\">fails T3</option><option value=\"pass\">all pass</option></select></label>")
        .append("<label>Search <input id=\"f-q\" type=\"search\"></label> <span id=\"count\"></span></div>");
    h.append("<table id=\"cases\"><thead><tr><th>Case</th><th>Family</th><th>Type</th><th>T0</th><th>T1</th><th>T2</th><th>T3</th>")
        .append("<th>Similarity</th><th>Details</th></tr></thead><tbody>");
    for (CaseResult r : results) {
      row(h, suite, r);
    }
    h.append("</tbody></table><script>")
        .append("const rows=[...document.querySelectorAll('#cases tbody tr')];")
        .append("function ap(){const fam=f('f-fam'),ty=f('f-type'),res=f('f-res'),q=f('f-q').toLowerCase();let n=0;")
        .append("rows.forEach(r=>{const d=r.dataset;let ok=(!fam||d.fam===fam)&&(!ty||d.type===ty)&&(!q||d.id.toLowerCase().includes(q));")
        .append("if(res==='fail')ok=ok&&d.fail.length>0;else if(res==='pass')ok=ok&&d.fail.length===0;")
        .append("else if(res)ok=ok&&d.fail.split(' ').includes(res);r.hidden=!ok;if(ok)n++;});")
        .append("document.getElementById('count').textContent=n+' of '+rows.length+' shown';}")
        .append("function f(i){return document.getElementById(i).value}")
        .append("['f-fam','f-type','f-res','f-q'].forEach(i=>document.getElementById(i).addEventListener('input',ap));ap();")
        .append("</script></body></html>\n");
    Files.writeString(reportDir.resolve("index.html"), h.toString());
  }

  private static void summary(StringBuilder h, List<CaseResult> results) {
    h.append("<h2>Summary</h2><table><thead><tr><th>Group</th><th>Cases</th><th>Rendered by oracle</th><th>T0</th><th>T1</th><th>T2</th><th>T3</th></tr></thead><tbody>");
    Map<String, int[]> g = new TreeMap<>();
    for (CaseResult r : results) {
      for (String key : new String[] {"all", r.rendered() ? "family " + r.family : "not rendered by oracle", r.rendered() ? "type " + r.diagramType : null}) {
        if (key == null) {
          continue;
        }
        int[] a = g.computeIfAbsent(key, k -> new int[6]);
        a[0]++;
        a[1] += r.rendered() ? 1 : 0;
        a[2] += r.t0() ? 1 : 0;
        a[3] += r.t1() ? 1 : 0;
        a[4] += r.t2() ? 1 : 0;
        a[5] += r.t3() ? 1 : 0;
      }
    }
    for (Map.Entry<String, int[]> e : g.entrySet()) {
      int[] a = e.getValue();
      h.append("<tr><td>").append(esc(e.getKey())).append("</td>");
      for (int i = 0; i < 6; i++) {
        h.append("<td class=\"n\">").append(a[i]);
        if (i >= 2 && a[0] > 0) {
          h.append(String.format(Locale.ROOT, " (%.1f%%)", 100.0 * a[i] / a[0]));
        }
        h.append("</td>");
      }
      h.append("</tr>");
    }
    h.append("</tbody></table>");
  }

  private static void row(StringBuilder h, String suite, CaseResult r) {
    StringBuilder fail = new StringBuilder();
    boolean[] t = {r.t0(), r.t1(), r.t2(), r.t3()};
    for (int i = 0; i < 4; i++) {
      if (!t[i]) {
        fail.append(fail.length() > 0 ? " " : "").append('t').append(i);
      }
    }
    h.append("<tr data-id=\"").append(esc(r.id)).append("\" data-fam=\"").append(esc(r.family))
        .append("\" data-type=\"").append(esc(r.diagramType)).append("\" data-fail=\"").append(fail).append("\"><td>")
        .append(esc(r.id)).append("</td><td>").append(esc(r.family)).append("</td><td>").append(esc(r.diagramType)).append("</td>");
    for (int i = 0; i < 4; i++) {
      boolean na = i > 0 && !r.rendered();
      h.append("<td class=\"").append(na ? "na" : t[i] ? "ok" : "bad").append("\">")
          .append(na ? "n/a" : t[i] ? "pass" : "FAIL").append("</td>");
    }
    double s = r.minT3Score();
    h.append("<td class=\"n\">").append(Double.isNaN(s) ? "" : String.format(Locale.ROOT, "%.3f", s)).append("</td><td>");
    if (fail.length() > 0 || !r.images.isEmpty()) {
      h.append("<details><summary>").append(fail.length() > 0 ? "issues" : "images").append("</summary>");
      if (r.t0 != null && !r.t0.pass) {
        h.append("<pre>").append(esc(String.join("\n", r.t0.issues))).append("</pre>");
      }
      for (CaseResult.Image im : r.images) {
        h.append("<div><b>").append(esc(im.name)).append("</b> ");
        String base = "../diff/" + suite + "/" + r.id + "/" + im.name.replaceAll("\\.svg$", "");
        h.append("<a href=\"").append(esc(base)).append(".diff.json\">diff.json</a>");
        for (var tr : new org.hl7.fhir.uml.conformance.compare.TierResult[] {im.t1, im.t2, im.t3}) {
          if (tr != null && !tr.pass) {
            h.append("<pre>").append(esc(tr.tier + ": " + String.join("\n" + tr.tier + ": ", tr.issues))).append("</pre>");
          }
        }
        if (im.compareImage != null) {
          h.append("<br><a href=\"").append(esc(base)).append(".compare.png\"><img loading=\"lazy\" src=\"")
              .append(esc(base)).append(".compare.png\" alt=\"official, ours and overlay\"></a>");
        }
        h.append("</div>");
      }
      h.append("</details>");
    }
    h.append("</td></tr>");
  }

  private static String esc(String s) {
    return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
  }
}
