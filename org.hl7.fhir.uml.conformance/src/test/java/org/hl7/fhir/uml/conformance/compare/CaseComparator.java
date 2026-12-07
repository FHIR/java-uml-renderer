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

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.hl7.fhir.uml.conformance.Json;
import org.hl7.fhir.uml.conformance.svg.SvgExtractor;
import org.hl7.fhir.uml.conformance.svg.SvgModel;
import org.hl7.fhir.uml.source.ImageNames;

/** Compares one case: an official directory (with oracle.json) against our directory. */
public final class CaseComparator {

  private final ModelComparator models;
  private final Tolerances tol;
  private final RasterMode raster;

  public enum RasterMode { SKIP, PREVIEW, MEASURE }

  public CaseComparator(Tolerances tol, boolean raster) {
    this(tol, raster ? RasterMode.PREVIEW : RasterMode.SKIP);
  }

  public CaseComparator(Tolerances tol, RasterMode raster) {
    this.tol = tol;
    this.models = new ModelComparator(tol);
    this.raster = raster;
  }

  /** Status and image names of one side of a case. */
  record Side(String status, List<String> images, Map<String, Object> meta) {}

  static Side read(Path dir, String resultFile) throws IOException {
    List<String> svgs = new ArrayList<>();
    if (Files.isDirectory(dir)) {
      try (Stream<Path> s = Files.list(dir)) {
        s.filter(p -> p.getFileName().toString().endsWith(".svg"))
            .forEach(p -> svgs.add(p.getFileName().toString()));
      }
    }
    java.util.Collections.sort(svgs);
    for (String f : new String[] {resultFile, "oracle.json"}) {
      Path p = dir.resolve(f);
      if (Files.isRegularFile(p)) {
        Map<String, Object> m = Json.parseObject(Files.readString(p));
        String status = String.valueOf(m.getOrDefault("status", svgs.isEmpty() ? "error" : "ok"));
        return new Side(status, svgs, m);
      }
    }
    if (!Files.isDirectory(dir)) {
      return new Side("missing", svgs, Map.of());
    }
    return new Side(svgs.isEmpty() ? "error" : "ok", svgs, Map.of());
  }

  /**
   * Compares a case. {@code officialDir} holds oracle.json and the official SVGs; {@code oursDir} holds
   * our SVGs and an optional result.json. When {@code diffDir} is non-null, diff JSON and pictures are
   * written there.
   */
  public CaseResult compare(String id, Path officialDir, Path oursDir, Path diffDir, boolean allPictures)
      throws IOException {
    if (raster != RasterMode.MEASURE) {
      return compare(id, officialDir, oursDir, diffDir, allPictures, null, null, null);
    }
    try (RasterWorkers workers = new RasterWorkers(1)) {
      List<RasterRetry> retries = new ArrayList<>();
      CaseResult result = compare(id, officialDir, oursDir, diffDir, allPictures,
          new Measurement(workers, retries::add), null, null);
      for (RasterRetry retry : retries) {
        retry.run();
      }
      return result;
    }
  }

  @FunctionalInterface
  interface RasterRetry {
    void run() throws IOException;
  }

  record Measurement(RasterWorkers workers, Consumer<RasterRetry> retryLater) {}

  CaseResult compare(String id, Path officialDir, Path oursDir, Path diffDir, boolean allPictures,
      Measurement measurement, Path source, Path includeRoot) throws IOException {
    CaseResult cr = new CaseResult(id);
    Side off = read(officialDir, "oracle.json");
    Side ours = read(oursDir, "result.json");
    cr.officialStatus = off.status();
    cr.oursStatus = ours.status();
    TierResult t0 = new TierResult("T0");
    if (ours.status().equals("missing")) {
      t0.fail("no output for this case in the ours directory");
    } else if (!off.status().equals(ours.status())) {
      t0.fail("outcome: official " + off.status() + ", ours " + ours.status());
    }
    // our names are the oracle's made portable (decision 1440): "a: b.svg" is ours "a_ b.svg"
    Map<String, String> official = new java.util.LinkedHashMap<>();
    for (String name : off.images()) {
      String earlier = official.put(portable(name), name);
      if (earlier != null) {
        t0.fail("official images " + earlier + " and " + name + " have the same portable name " + portable(name));
      }
    }
    if (!new TreeSet<>(official.keySet()).equals(new TreeSet<>(ours.images()))) {
      t0.fail("image names: official " + off.images() + ", ours " + ours.images());
    }
    t0.metric("officialStatus", off.status()).metric("oursStatus", ours.status());
    firstErrorLine(t0, off, ours);
    cr.t0 = t0;
    if (!off.status().equals("ok")) {
      return cr;
    }
    Path src = source == null ? DeclaredDirection.locate(officialDir) : source;
    Path root = source == null ? DeclaredDirection.rootOf(officialDir, src) : includeRoot;
    Map<String, LayoutUnit.Hints> fits = EffectiveScale.read(src, root);
    for (Map.Entry<String, String> e : official.entrySet()) {
      cr.images.add(compareImage(cr, e.getValue(), officialDir, oursDir.resolve(e.getKey()), diffDir, allPictures,
          measurement, fits.getOrDefault(ImageNames.key(e.getKey()), LayoutUnit.Hints.NONE), src, root));
    }
    if (!cr.images.isEmpty()) {
      cr.family = cr.images.get(0).family.name();
      cr.diagramType = cr.images.get(0).diagramType;
    }
    return cr;
  }

  /** One reported error: its line (0 when it names none) and message. */
  record Error(int line, String message) {}

  /**
   * The well-formed leading errors of a side in the order reported, or null when the side records no {@code errors}
   * list or its first entry is malformed (not an object, or a {@code line} present but not a number). Reading stops at
   * the first malformed entry: only the first error is compared, so a malformed later entry must not hide it (decision
   * 1369 S6).
   */
  @SuppressWarnings("unchecked")
  static List<Error> errors(Side side) {
    Object o = side.meta().get("errors");
    if (!(o instanceof List<?> list)) {
      return null;
    }
    List<Error> out = new ArrayList<>();
    for (Object e : list) {
      Object line = e instanceof Map<?, ?> m ? ((Map<String, Object>) m).get("line") : null;
      if (!(e instanceof Map<?, ?>) || line != null && !(line instanceof Number)) {
        return out.isEmpty() ? null : out;
      }
      Object msg = ((Map<String, Object>) e).get("message");
      out.add(new Error(line instanceof Number n ? n.intValue() : 0, msg == null ? "" : String.valueOf(msg)));
    }
    return out;
  }

  /**
   * T0 includes the first error line (decision 1353, owner answer 1348 section 6): where the oracle rejects a source
   * at a line (a line above 0; 0 means it names none) and we reject it too, our first error must be at the same line.
   * When the oracle names a line and our result records no {@code errors} list, an empty one or a malformed one, T0
   * fails: the line cannot be checked, and a missing record must not pass (decision 1368 item 5). Not checked when the
   * oracle records no line, or the statuses differ (that already fails T0).
   */
  private static void firstErrorLine(TierResult t0, Side off, Side ours) {
    if (!off.status().equals("error") || !ours.status().equals("error")) {
      return;
    }
    List<Error> eo = errors(off);
    List<Error> eu = errors(ours);
    if (eo == null || eo.isEmpty() || eo.get(0).line() <= 0) {
      return;
    }
    Error want = eo.get(0);
    t0.metric("officialFirstErrorLine", want.line());
    if (eu == null) {
      t0.fail("first error line: official " + want.line() + " (" + shorten(want.message())
          + "), ours records no errors list (or a malformed one)");
      return;
    }
    if (eu.isEmpty()) {
      t0.fail("first error line: official " + want.line() + " (" + shorten(want.message()) + "), ours reports no error line");
      return;
    }
    Error got = eu.get(0);
    t0.metric("oursFirstErrorLine", got.line());
    if (got.line() != want.line()) {
      t0.fail("first error line: official " + want.line() + " (" + shorten(want.message()) + "), ours " + got.line()
          + " (" + shorten(got.message()) + ")");
    }
  }

  private static String shorten(String s) {
    String one = s.replace('\n', ' ').strip();
    return one.length() > 100 ? one.substring(0, 100) + "..." : one;
  }

  private CaseResult.Image compareImage(CaseResult cr, String name, Path officialDir, Path oursSvg, Path diffDir,
      boolean all, Measurement measurement, LayoutUnit.Hints fit, Path source, Path includeRoot) throws IOException {
    Path offSvg = officialDir.resolve(name);
    CaseResult.Image im = new CaseResult.Image();
    im.name = name;
    SvgModel off;
    try {
      off = SvgExtractor.extract(offSvg);
    } catch (IOException e) {
      im.t1 = new TierResult("T1").fail("official SVG unreadable: " + e.getMessage());
      im.t2 = new TierResult("T2").fail("official SVG unreadable");
      im.t3 = new TierResult("T3").fail("official SVG unreadable");
      return im;
    }
    im.diagramType = off.diagramType;
    im.family = Family.of(off);
    SvgModel ours = null;
    if (Files.isRegularFile(oursSvg)) {
      try {
        ours = SvgExtractor.extract(oursSvg);
      } catch (IOException e) {
        im.t1 = new TierResult("T1").fail("our SVG unreadable: " + e.getMessage());
      }
    } else {
      im.t1 = new TierResult("T1").fail("our SVG missing: " + name);
    }
    if (ours == null) {
      im.t2 = new TierResult("T2").fail("no SVG to compare");
      im.t3 = new TierResult("T3").fail("no SVG to compare");
      write(cr, im, diffDir);
      return im;
    }
    im.t1 = models.content(off, ours, fit);
    if (im.family == Family.GRAPH) {
      im.t2 = models.geometry(im.family, off, ours, DeclaredDirection.forSource(source, includeRoot, name),
          LayoutUnit.forSource(source, includeRoot, name));
    } else {
      im.t2 = models.geometry(im.family, off, ours);
    }
    im.t3 = new TierResult("T3");
    if (raster == RasterMode.MEASURE) {
      SvgModel ourModel = ours;
      Map<String, String> timeouts = measureT3(im, offSvg, off, oursSvg, ourModel, measurement.workers());
      if (!timeouts.isEmpty()) {
        measurement.retryLater().accept(() -> {
          im.t3 = new TierResult("T3").metric("initialRasterTimeouts", timeouts);
          measureT3(im, offSvg, off, oursSvg, ourModel, measurement.workers());
          write(cr, im, diffDir);
        });
      }
    } else if (raster == RasterMode.PREVIEW) {
      try {
        double scale = Raster.scaleFor(off, ours);
        BufferedImage a = Raster.render(offSvg, off, scale);
        BufferedImage b = Raster.render(oursSvg, ours, scale);
        Raster.Score s = Raster.similarity(a, b);
        recordT3(im, a, b, scale, s);
        if (diffDir != null && (all || s.similarity() < 0.9999)) {
          Path png = diffDir.resolve(stem(name) + ".compare.png");
          Files.createDirectories(diffDir);
          ImageIO.write(Raster.sideBySide(a, b, s), "png", png.toFile());
          im.compareImage = png.getFileName().toString();
        }
      } catch (IOException | RuntimeException e) {
        im.t3.fail("rasterisation failed: " + e.getMessage());
      }
    } else {
      im.t3.metric("skipped", true);
    }
    write(cr, im, diffDir);
    return im;
  }

  private Map<String, String> measureT3(CaseResult.Image im, Path offSvg, SvgModel off, Path oursSvg, SvgModel ours,
      RasterWorkers workers) {
    Map<String, String> timeouts = new LinkedHashMap<>();
    double scale = Raster.scaleFor(off, ours);
    Raster.Canvas a = measureSide(im.t3, "oracle", offSvg, off, scale, workers, timeouts);
    Raster.Canvas b = measureSide(im.t3, "ours", oursSvg, ours, scale, workers, timeouts);
    if (a == null || b == null) {
      return timeouts;
    }
    im.t3.metric("oracleBackground", String.format("#%06x", a.background & 0xffffff))
        .metric("oursBackground", String.format("#%06x", b.background & 0xffffff));
    recordT3(im, a, b, scale, Raster.similarity(a, b));
    return timeouts;
  }

  private void recordT3(CaseResult.Image im, BufferedImage official, BufferedImage ours, double scale,
      Raster.Score score) {
    im.t3Score = score.similarity();
    im.t3.metric("similarity", score.similarity())
        .metric("inkSimilarity", score.inkSimilarity()).metric("canvasSimilarity", score.canvasSimilarity())
        .metric("colourSimilarity", score.colourSimilarity()).metric("precision", score.precision())
        .metric("recall", score.recall()).metric("scale", scale)
        .metric("width", score.w()).metric("height", score.h())
        .metric("oracleWidth", official.getWidth()).metric("oracleHeight", official.getHeight())
        .metric("oursWidth", ours.getWidth()).metric("oursHeight", ours.getHeight());
    if (score.similarity() < tol.t3Pass()) {
      im.t3.fail("similarity " + score.similarity() + " below " + tol.t3Pass());
    }
  }

  private static Raster.Canvas measureSide(TierResult tier, String side, Path svg, SvgModel model, double scale,
      RasterWorkers workers, Map<String, String> timeouts) {
    try {
      return workers.measure(svg, model, scale);
    } catch (IOException | RuntimeException e) {
      String message = String.valueOf(e.getMessage()).replace(svg.toUri().toString(), svg.getFileName().toString())
          .replace(svg.toAbsolutePath().toString(), svg.getFileName().toString());
      // Batik sometimes supplies a local file URI in the first line and the actual cause on subsequent lines.
      message = message.lines().map(String::strip)
          .filter(line -> !line.equals("null") && !line.equals("Enclosed Exception:") && !line.startsWith("file:"))
          .collect(java.util.stream.Collectors.joining(" "));
      if (message.isBlank()) {
        message = e instanceof java.io.EOFException ? "raster worker exited before returning an outcome" : e.toString();
      }
      if (e instanceof RasterWorkers.Timeout) {
        timeouts.put(side, message);
      }
      tier.metric(side + "RasterError", message).fail(side + " rasterisation failed: " + message);
      return null;
    }
  }

  private void write(CaseResult cr, CaseResult.Image im, Path diffDir) throws IOException {
    if (diffDir == null) {
      return;
    }
    Files.createDirectories(diffDir);
    Files.writeString(diffDir.resolve(stem(im.name) + ".diff.json"), Json.write(cr.toDiffJson(im)));
  }

  /**
   * The name we write for an oracle image name: its stem made {@link ImageNames#portable portable}. A numbered name
   * ({@code base_NNN}) whose base changes (a device name, {@code con_001}) keeps its number after the portable base, as
   * the renderer numbers after making the base portable ({@code con__001}); a block named {@code con_001} itself would
   * be mapped the same way, a case no corpus file has.
   */
  static String portable(String name) {
    String stem = stem(name);
    java.util.regex.Matcher m = NUMBERED.matcher(stem);
    if (m.matches() && !ImageNames.portable(m.group(1)).equals(m.group(1))) {
      return ImageNames.portable(m.group(1)) + "_" + m.group(2) + ".svg";
    }
    return ImageNames.portable(stem) + ".svg";
  }

  private static final java.util.regex.Pattern NUMBERED = java.util.regex.Pattern.compile("(.+)_(\\d{3,})");

  static String stem(String name) {
    return name.endsWith(".svg") ? name.substring(0, name.length() - 4) : name;
  }
}
