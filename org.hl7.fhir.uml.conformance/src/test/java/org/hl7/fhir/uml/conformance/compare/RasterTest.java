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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.hl7.fhir.uml.conformance.svg.SvgExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RasterTest {

  @TempDir Path tmp;

  private static final String INK = "<rect x='40' y='40' width='20' height='20' fill='%s'/>";

  private BufferedImage render(int side, String attrs, String content) throws Exception {
    Path path = Files.createTempFile(tmp, "drawing", ".svg");
    Files.writeString(path, """
        <svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d" %s>%s</svg>
        """.formatted(side, side, attrs, content));
    return Raster.render(path, SvgExtractor.extract(path), 1);
  }

  @Test
  void concurrentImagesQueueRatherThanRejectAtTheWorkerLimit() throws Exception {
    Path path = tmp.resolve("concurrent.svg");
    Files.writeString(path, """
        <svg xmlns="http://www.w3.org/2000/svg" width="100" height="100">%s</svg>
        """.formatted(INK.formatted("black").repeat(500)));
    var model = SvgExtractor.extract(path);
    int callers = 12;
    var barrier = new CyclicBarrier(callers);
    var pool = Executors.newFixedThreadPool(callers);
    try (var workers = new RasterWorkers(4)) {
      var results = new ArrayList<Future<BufferedImage>>();
      for (int i = 0; i < callers; i++) {
        results.add(pool.submit(() -> {
          barrier.await();
          return workers.measure(path, model, 1);
        }));
      }
      for (var result : results) {
        assertEquals(100, result.get().getWidth());
      }
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void timedOutProcessDiesAndOnlyTimedOutImagesAreRetriedAfterTheParallelPass() throws Exception {
    Path official = tmp.resolve("oracle");
    Path ours = tmp.resolve("ours");
    for (String id : List.of("permanent", "recoverable", "healthy")) {
      Path off = Files.createDirectories(official.resolve(id));
      Path out = Files.createDirectories(ours.resolve(id));
      Files.writeString(off.resolve("oracle.json"), """
          {"status":"ok","images":[{"name":"drawing.svg"}]}
          """);
      String svg = """
          <svg xmlns="http://www.w3.org/2000/svg" width="100" height="100">%s</svg>
          """.formatted(INK.formatted("black"));
      Files.writeString(off.resolve("drawing.svg"), svg);
      Files.writeString(out.resolve("drawing.svg"), svg);
    }

    var runner = new SuiteRunner(Tolerances.defaults(), CaseComparator.RasterMode.MEASURE, false, 4);
    SuiteRunner.Run run;
    try (var workers = new RasterWorkers(1, Duration.ofSeconds(1), RasterWorkers.javaCommand(StallingRasteriser.class))) {
      run = runner.run("corpus-test", official, ours, tmp.resolve("diff"), null, workers);
    }
    var cases = run.scorecard().cases;
    assertTrue((Boolean) cases.get("healthy").get("t3"));
    assertFalse(cases.get("healthy").containsKey("t3InitialTimeouts"));
    assertTrue((Boolean) cases.get("recoverable").get("t3"));
    assertTrue(cases.get("recoverable").containsKey("t3InitialTimeouts"));
    assertFalse((Boolean) cases.get("permanent").get("t3"));
    assertEquals("raster-error", cases.get("permanent").get("t3Status"));
    assertTrue(cases.get("permanent").get("t3Errors").toString().contains("timed out"));
    for (String id : List.of("permanent", "recoverable", "healthy")) {
      assertEquals(id.equals("healthy") ? 1 : 2, Files.readAllLines(tmp.resolve(id + ".calls")).size());
    }
    List<String> pids = Files.readAllLines(tmp.resolve("stalled-pids"));
    assertEquals(3, pids.size());
    for (String pid : pids) {
      assertFalse(ProcessHandle.of(Long.parseLong(pid)).map(ProcessHandle::isAlive).orElse(false), pid);
    }
  }

  @Test
  void theCorpusSuiteRejectsAMissingOracleImageBeforeHostComparison() throws Exception {
    Path official = Files.createDirectory(tmp.resolve("oracle"));
    Path ours = Files.createDirectory(tmp.resolve("ours"));
    Files.writeString(official.resolve("oracle.json"), """
        {"status":"ok","images":[{"name":"missing.svg"}]}
        """);
    var runner = new SuiteRunner(Tolerances.defaults(), CaseComparator.RasterMode.MEASURE, false, 1);
    var failure = assertThrows(IOException.class, () -> runner.run("corpus-test", official, ours, null, null));
    assertTrue(failure.getMessage().contains("missing measured T3 image coverage"), failure.getMessage());
  }

  /** A process that stalls without reading another request or cooperating with interruption. */
  public static final class StallingRasteriser {
    public static void main(String[] args) throws Exception {
      var in = new DataInputStream(System.in);
      var out = new DataOutputStream(System.out);
      while (true) {
        Path path;
        try {
          path = Path.of(in.readUTF());
        } catch (EOFException end) {
          return;
        }
        in.readFloat();
        in.readFloat();
        Path parent = path.getParent();
        String id = parent.getFileName().toString();
        Path root = parent.getParent().getParent();
        boolean official = parent.getParent().getFileName().toString().equals("oracle");
        if (official) {
          Path marker = root.resolve(id + ".calls");
          boolean retry = Files.exists(marker);
          Files.writeString(marker, "request\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
          if (id.equals("permanent") || id.equals("recoverable") && !retry) {
            Files.writeString(root.resolve("stalled-pids"), ProcessHandle.current().pid() + "\n",
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            Thread.currentThread().join();
          }
          if (id.equals("recoverable") && !Files.exists(root.resolve("healthy.calls"))) {
            throw new IllegalStateException("retry ran before the parallel pass completed");
          }
        }
        out.writeBoolean(true);
        out.writeInt(1);
        out.writeInt(1);
        out.writeInt(Color.WHITE.getRGB());
        out.writeInt(Color.BLACK.getRGB());
        out.flush();
      }
    }
  }

  @Test
  void cornerPixelDoesNotInvertTheInkMask() throws Exception {
    BufferedImage clean = render(100, "", INK.formatted("black"));
    BufferedImage stray = render(100, "", INK.formatted("black")
        + "<rect width='1' height='1' fill='black'/>");
    // Both have 400 matching pixels and the stray drawing has one extra pixel.
    assertEquals(800.0 / 801, Raster.similarity(clean, stray).similarity(), 1e-12);
  }

  @Test
  void cssBackgroundsCompositeLikeAFullCanvasRectangle() throws Exception {
    String ink = INK.formatted("white");
    BufferedImage rect = render(100, "", "<rect width='100%' height='100%' fill='#202020'/>" + ink);
    for (BufferedImage css : new BufferedImage[] {
        render(100, "style='background: #202020'", ink),
        render(100, "id='drawing'", "<style>#drawing { background-color: rgb(32,32,32) }</style>" + ink),
        render(100, "style='background-color: #202020'", ink)}) {
      assertEquals(new Color(32, 32, 32).getRGB(), css.getRGB(0, 0));
      Raster.Score score = Raster.similarity(rect, css);
      assertTrue(score.officialInk()[50 * score.w() + 50]);
      assertTrue(score.oursInk()[50 * score.w() + 50]);
      assertEquals(1.0, score.similarity());
    }
  }

  @Test
  void identicalRastersReachOneInEachComponent() throws Exception {
    BufferedImage original = render(100, "", INK.formatted("black"));
    Raster.Score same = Raster.similarity(original, render(100, "", INK.formatted("black")));
    assertEquals(1.0, same.similarity());
    assertEquals(1.0, same.inkSimilarity());
    assertEquals(1.0, same.canvasSimilarity());
    assertEquals(1.0, same.colourSimilarity());
  }

  @Test
  void extraBlankSpaceChangesOnlyTheCanvasScore() throws Exception {
    BufferedImage original = render(100, "", INK.formatted("black"));
    Raster.Score larger = Raster.similarity(original, render(200, "", INK.formatted("black")));
    assertEquals(1.0, larger.inkSimilarity());
    assertEquals(1.0, larger.colourSimilarity());
    assertEquals(0.51, larger.canvasSimilarity());
    assertEquals(larger.canvasSimilarity(), larger.similarity());
  }

  @Test
  void canvasAllowanceAndPassThresholdApplyToEitherAxis() {
    BufferedImage original = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
    assertEquals(1.0, Raster.similarity(original, new BufferedImage(98, 100, original.getType())).similarity());
    assertEquals(Tolerances.defaults().t3Pass(),
        Raster.similarity(original, new BufferedImage(88, 100, original.getType())).similarity());
    assertEquals(0.89, Raster.similarity(new BufferedImage(100, 87, original.getType()), original).similarity());
  }

  @Test
  void recolouringAndPaleFillAreVisibleWithAnIdenticalInkMask() throws Exception {
    BufferedImage original = render(100, "", INK.formatted("black"));
    Raster.Score red = Raster.similarity(original, render(100, "", INK.formatted("red")));
    assertEquals(1.0, red.inkSimilarity());
    assertEquals(1.0, red.canvasSimilarity());
    assertEquals(0.0, red.similarity());
    Raster.Score pale = Raster.similarity(original, render(100, "", INK.formatted("black")
        + "<rect x='10' y='10' width='10' height='10' fill='#f0f0f0'/>"));
    assertEquals(1.0, pale.inkSimilarity());
    assertEquals(800.0 / 900, pale.colourSimilarity());
    assertEquals(pale.colourSimilarity(), pale.similarity());
  }

  @Test
  void foregroundColourToleranceIsInclusiveWithinTheSpatialNeighbourhood() throws Exception {
    BufferedImage original = render(100, "", INK.formatted("black"));
    BufferedImage inTolerance = render(100, "",
        "<rect x='42' y='40' width='20' height='20' fill='#180000'/>");
    assertEquals(1.0, Raster.similarity(original, inTolerance).similarity());
    assertEquals(0.0, Raster.similarity(original, render(100, "", INK.formatted("#190000"))).similarity());
  }

  @Test
  void blankCanvasesStillCompareBackgroundColour() throws Exception {
    BufferedImage white = render(100, "", "");
    Raster.Score near = Raster.similarity(white, render(100, "style='background: #e6ffff'", ""));
    Raster.Score far = Raster.similarity(white, render(100, "style='background: #e5ffff'", ""));
    assertEquals(1.0, far.inkSimilarity());
    assertTrue(near.similarity() >= Tolerances.defaults().t3Pass());
    assertTrue(far.similarity() < Tolerances.defaults().t3Pass());
  }
}
