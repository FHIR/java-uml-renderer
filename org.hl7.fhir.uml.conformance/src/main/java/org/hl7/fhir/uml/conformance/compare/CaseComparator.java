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
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.hl7.fhir.uml.conformance.Json;
import org.hl7.fhir.uml.conformance.svg.SvgExtractor;
import org.hl7.fhir.uml.conformance.svg.SvgModel;

/** Compares one case: an official directory (with oracle.json) against our directory. */
public final class CaseComparator {

  private final ModelComparator models;
  private final Tolerances tol;
  private final boolean raster;

  public CaseComparator(Tolerances tol, boolean raster) {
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
    if (!new TreeSet<>(off.images()).equals(new TreeSet<>(ours.images()))) {
      t0.fail("image names: official " + off.images() + ", ours " + ours.images());
    }
    t0.metric("officialStatus", off.status()).metric("oursStatus", ours.status());
    cr.t0 = t0;
    if (!off.status().equals("ok")) {
      return cr;
    }
    for (String name : off.images()) {
      cr.images.add(compareImage(cr, name, officialDir, oursDir.resolve(name), diffDir, allPictures));
    }
    if (!cr.images.isEmpty()) {
      cr.family = cr.images.get(0).family.name();
      cr.diagramType = cr.images.get(0).diagramType;
    }
    return cr;
  }

  private CaseResult.Image compareImage(CaseResult cr, String name, Path officialDir, Path oursSvg, Path diffDir,
      boolean all) throws IOException {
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
      write(cr, im, diffDir, null);
      return im;
    }
    im.t1 = models.content(off, ours);
    im.t2 = models.geometry(im.family, off, ours,
        im.family == Family.GRAPH ? DeclaredDirection.forCase(officialDir, name) : null);
    im.t3 = new TierResult("T3");
    if (raster) {
      try {
        double scale = Raster.scaleFor(off, ours);
        BufferedImage a = Raster.render(offSvg, off, scale);
        BufferedImage b = Raster.render(oursSvg, ours, scale);
        Raster.Score s = Raster.similarity(a, b);
        im.t3Score = s.similarity();
        im.t3.metric("similarity", Math.round(s.similarity() * 10000) / 10000.0)
            .metric("precision", Math.round(s.precision() * 10000) / 10000.0)
            .metric("recall", Math.round(s.recall() * 10000) / 10000.0)
            .metric("scale", Math.round(scale * 1000) / 1000.0);
        if (s.similarity() < tol.t3Pass()) {
          im.t3.fail(String.format(java.util.Locale.ROOT, "similarity %.3f below %.2f", s.similarity(), tol.t3Pass()));
        }
        if (diffDir != null && (all || s.similarity() < 0.9999)) {
          Path png = diffDir.resolve(stem(name) + ".compare.png");
          Files.createDirectories(diffDir);
          ImageIO.write(Raster.sideBySide(a, b, s), "png", png.toFile());
          im.compareImage = png.getFileName().toString();
        }
      } catch (IOException | RuntimeException e) {
        im.t3.fail("rasterisation failed: " + e.getMessage());
        im.t3Score = 0;
      }
    } else {
      im.t3.metric("skipped", true);
    }
    write(cr, im, diffDir, ours);
    return im;
  }

  private void write(CaseResult cr, CaseResult.Image im, Path diffDir, SvgModel ours) throws IOException {
    if (diffDir == null) {
      return;
    }
    Files.createDirectories(diffDir);
    Files.writeString(diffDir.resolve(stem(im.name) + ".diff.json"), Json.write(cr.toDiffJson(im)));
  }

  static String stem(String name) {
    return name.endsWith(".svg") ? name.substring(0, name.length() - 4) : name;
  }
}
