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

package org.hl7.fhir.uml.conformance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.hl7.fhir.uml.conformance.compare.CaseResult;
import org.hl7.fhir.uml.conformance.compare.Scorecard;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.conformance.compare.Tolerances;
import org.hl7.fhir.uml.conformance.report.HtmlReport;

/**
 * Command line entry of the comparator.
 *
 * <pre>
 * ConformanceCli --suite corpus --official DIR --ours DIR [--out DIR] [--baseline FILE]
 *                [--approve] [--only TEXT] [--no-raster] [--all-pictures]
 *                [--tolerances FILE] [--threads N]
 * </pre>
 *
 * Exit status: 0 success, 1 ratchet regression, 2 usage or I/O error.
 */
public final class ConformanceCli {

  private ConformanceCli() {}

  public static void main(String[] args) {
    int code;
    try {
      code = run(args);
    } catch (IllegalArgumentException e) {
      System.err.println("error: " + e.getMessage());
      System.err.println(usage());
      code = 2;
    } catch (IOException e) {
      System.err.println("error: " + e);
      code = 2;
    }
    System.exit(code);
  }

  static String usage() {
    return "usage: ConformanceCli --suite NAME --official DIR --ours DIR [--out DIR] [--baseline FILE] [--approve]"
        + " [--only TEXT] [--no-raster] [--all-pictures] [--tolerances FILE] [--threads N]";
  }

  /** Runs the comparator; returns the process exit status. */
  public static int run(String[] args) throws IOException {
    String suite = null;
    Path official = null;
    Path ours = null;
    Path out = Path.of("target", "conformance");
    Path baseline = null;
    Path tolFile = null;
    String only = null;
    boolean approve = false;
    boolean raster = true;
    boolean all = false;
    int threads = Math.min(8, Runtime.getRuntime().availableProcessors());
    for (int i = 0; i < args.length; i++) {
      switch (args[i]) {
        case "--suite" -> suite = value(args, ++i);
        case "--official" -> official = Path.of(value(args, ++i));
        case "--ours" -> ours = Path.of(value(args, ++i));
        case "--out" -> out = Path.of(value(args, ++i));
        case "--baseline" -> baseline = Path.of(value(args, ++i));
        case "--tolerances" -> tolFile = Path.of(value(args, ++i));
        case "--only" -> only = value(args, ++i);
        case "--threads" -> threads = Integer.parseInt(value(args, ++i));
        case "--approve" -> approve = true;
        case "--no-raster" -> raster = false;
        case "--all-pictures" -> all = true;
        default -> throw new IllegalArgumentException("unknown option " + args[i]);
      }
    }
    if (suite == null || official == null || ours == null) {
      throw new IllegalArgumentException("--suite, --official and --ours are required");
    }
    if (!Files.isDirectory(official)) {
      throw new IllegalArgumentException("official directory not found: " + official);
    }
    System.setProperty("java.awt.headless", "true");
    Tolerances tol = tolFile == null ? Tolerances.defaults() : Tolerances.load(tolFile);
    SuiteRunner runner = new SuiteRunner(tol, raster, all, threads);
    SuiteRunner.Run run = runner.run(suite, official, ours, out.resolve("diff").resolve(suite), only);
    Scorecard sc = run.scorecard();
    sc.write(out.resolve("scorecard.json"), tol);
    HtmlReport.write(out.resolve("report"), suite, sc, run.results(), run.warnings());
    for (String w : run.warnings()) {
      System.out.println("warning: " + w);
    }
    System.out.println(summary(sc));
    System.out.println("scorecard: " + out.resolve("scorecard.json"));
    System.out.println("report:    " + out.resolve("report").resolve("index.html"));
    if (baseline == null) {
      return 0;
    }
    if (approve) {
      if (only != null) {
        throw new IllegalArgumentException("--approve needs a complete run; remove --only");
      }
      sc.write(baseline, tol);
      System.out.println("baseline rewritten: " + baseline);
      return 0;
    }
    if (!Files.isRegularFile(baseline)) {
      System.out.println("no baseline at " + baseline + " (use --approve to create it)");
      return 0;
    }
    Scorecard base = Scorecard.read(baseline);
    if (!String.valueOf(base.oracle.get("version")).equals(String.valueOf(sc.oracle.get("version")))
        || !String.valueOf(base.oracle.get("fontListHash")).equals(String.valueOf(sc.oracle.get("fontListHash")))) {
      System.out.println("warning: baseline was scored against a different oracle version or font set");
    }
    List<String> reg = sc.regressions(base, only == null, tol.t3Pass());
    for (String r : reg) {
      System.out.println("REGRESSION " + r);
    }
    System.out.println(reg.isEmpty() ? "ratchet: ok" : "ratchet: " + reg.size() + " regression(s); fix them or run with --approve and say why");
    return reg.isEmpty() ? 0 : 1;
  }

  private static String value(String[] a, int i) {
    if (i >= a.length) {
      throw new IllegalArgumentException("missing value for " + a[i - 1]);
    }
    return a[i];
  }

  static String summary(Scorecard sc) {
    var t = sc.totals();
    return String.format(
        Locale.ROOT, "cases %s, rendered by oracle %s; pass T0 %s, T1 %s, T2 %s, T3 %s",
        t.get("cases"), t.get("rendered"), t.get("t0"), t.get("t1"), t.get("t2"), t.get("t3"));
  }

  /** Unused marker so unit tests can reference a result type without extra imports. */
  static int count(List<CaseResult> r) {
    return r.size();
  }
}
