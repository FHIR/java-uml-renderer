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
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.xml.parsers.DocumentBuilderFactory;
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
  void textLengthLabelsRasterizeWithoutTrailingZeroWidthSpaces() throws Exception {
    String label = "<text x='10' y='30' font-family='Arial' font-size='13' textLength='151'>%s</text>";
    String text = "POST $groupidentifier-create";
    var expected = render(180, "", label.formatted(text));
    for (String encoded : List.of(
        text + "\u200B&#x200B;",
        "<!-- before -->" + text + "\u200B",
        text + "<!-- split -->\u200B<!-- after -->",
        text + "<![CDATA[\u200B]]>",
        text + "\u200B \t<![CDATA[\u200B]]><!-- after -->\n")) {
      var withBreaks = render(180, "", label.formatted(encoded));
      assertEquals(1, Raster.similarity(expected, withBreaks).similarity(), encoded);
      assertEquals(1, Raster.similarity(withBreaks, expected).similarity(), encoded);
    }
  }

  @Test
  void trailingBreaksAreRemovedInsideStyledSpansWithoutFlatteningTheSpans() throws Exception {
    String label = "<text x='10' y='30' font-family='Arial' font-size='13' textLength='151'>POST %s</text>";
    String span = "<tspan fill='red'>$groupidentifier-<tspan font-weight='bold'>create%s</tspan></tspan>";
    var expected = render(180, "", label.formatted(span.formatted("")));
    var withBreaks = render(180, "", label.formatted(span.formatted("<![CDATA[\u200B]]>") + "<!-- end --> "));
    assertEquals(1, Raster.similarity(expected, withBreaks).similarity());
    assertEquals(1, Raster.similarity(withBreaks, expected).similarity());
    assertTrue(Raster.similarity(expected,
        render(180, "", label.formatted("$groupidentifier-create"))).similarity() < 1);
  }

  @Test
  void embeddedZeroWidthSpaceGlyphDifferencesRemainVisible() throws Exception {
    String svg = """
        <defs><font id='embedded' horiz-adv-x='1000'>
          <font-face font-family='Embedded' units-per-em='1000' ascent='800' descent='200'/>
          <glyph unicode='A' d='M0 0H600V700H0Z'/>
          <glyph unicode='&#x200B;' d='%s'/>
        </font></defs>
        <text x='10' y='65' font-family='Embedded' font-size='35' textLength='100'>A&#x200B;</text>
        """;
    var square = render(140, "", svg.formatted("M0 0H650V650H0Z"));
    var triangle = render(140, "", svg.formatted("M0 0H650L0 650Z"));
    assertTrue(Raster.similarity(square, triangle).similarity() < 1);
  }

  @Test
  void normalizationPreservesMidLabelBreaksAndBreaksWithoutTextLength() throws Exception {
    String svg = """
        <text textLength='90'>foo\u200B<tspan>bar</tspan></text>
        <text>foo\u200B</text>
        <text textLength='90' xml:space='preserve'>foo\u200B \t<![CDATA[\u200B]]><!-- after --> </text>
        """;
    assertEquals(List.of("foo\u200Bbar", "foo\u200B", "foo \t "), normalizedLabels(svg));
  }

  @Test
  void cssFontFaceDeclarationsProtectTrailingBreaks() throws Exception {
    assertEquals(List.of("foo\u200B"), normalizedLabels("""
        <style><![CDATA[@FONT-FACE {font-family: Custom; src: url(data:font/woff;base64,AA==)}]]></style>
        <text textLength='90'>foo\u200B</text>
        """));
  }

  private static List<String> normalizedLabels(String content) throws Exception {
    String svg = "<svg xmlns='http://www.w3.org/2000/svg'>" + content + "</svg>";
    var builder = DocumentBuilderFactory.newNSInstance().newDocumentBuilder();
    var document = builder.parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
    Raster.normalizeTextLengthLabels(document);
    var labels = document.getElementsByTagNameNS("http://www.w3.org/2000/svg", "text");
    List<String> normalized = new ArrayList<>();
    for (int i = 0; i < labels.getLength(); i++) {
      normalized.add(labels.item(i).getTextContent());
    }
    return normalized;
  }

  @Test
  void theWorkerRastersAlikeWhateverTheDefaultLocaleOfItsJvm() throws Exception {
    // decision 1422: a Turkish default locale moved ten corpus T3 scores (italic Arial labels) by up to 0.0005 while
    // both SVGs stayed byte-identical. The worker pins its locale; a locale given before its own options, as
    // JAVA_TOOL_OPTIONS is, must not change the raster.
    Path path = tmp.resolve("italic.svg");
    StringBuilder labels = new StringBuilder();
    String[] families = {"Arial", "'Arial'", "sans-serif", "Helvetica"};
    for (int i = 0; i < 16; i++) {
      labels.append("<text x=\"4\" y=\"%d\" font-family=\"%s\" font-size=\"14\" font-style=\"%s\" font-weight=\"%s\">"
          .formatted(18 + 18 * i, families[i % 4], i % 2 == 0 ? "italic" : "normal", i % 3 == 0 ? "700" : "400"))
          .append("Interaction Information Item II ii 1-I</text>");
    }
    Files.writeString(path, """
        <svg xmlns="http://www.w3.org/2000/svg" width="320" height="310">
        <rect width="320" height="310" fill="#ffffff"/>%s</svg>
        """.formatted(labels));
    var model = SvgExtractor.extract(path);
    BufferedImage plain;
    try (var workers = new RasterWorkers(1)) {
      plain = workers.measure(path, model, 1);
    }
    // ahead of the worker's own options (as JAVA_TOOL_OPTIONS is), and after them (_JAVA_OPTIONS, review of 1422)
    List<String> turkish = new ArrayList<>(RasterWorkers.javaCommand(RasterWorkers.class));
    turkish.addAll(1, List.of("-Duser.language=tr", "-Duser.country=TR"));
    String tr = "-Duser.language=tr -Duser.country=TR -Duser.language.format=tr -Duser.country.format=TR";
    Duration timeout = Duration.ofSeconds(Raster.SECONDS_PER_IMAGE);
    List<String> plainCommand = RasterWorkers.javaCommand(RasterWorkers.class);
    for (var workers : List.of(new RasterWorkers(1, timeout, turkish),
        new RasterWorkers(1, timeout, plainCommand, Map.of("JAVA_TOOL_OPTIONS", tr)),
        new RasterWorkers(1, timeout, plainCommand, Map.of("_JAVA_OPTIONS", tr)))) {
      try (workers) {
        assertSamePixels(plain, workers.measure(path, model, 1));
      }
    }
  }

  private static void assertSamePixels(BufferedImage plain, BufferedImage localised) {
    assertEquals(plain.getWidth(), localised.getWidth());
    assertEquals(plain.getHeight(), localised.getHeight());
    int w = plain.getWidth();
    int h = plain.getHeight();
    int[] a = plain.getRGB(0, 0, w, h, null, 0, w);
    int[] b = localised.getRGB(0, 0, w, h, null, 0, w);
    int changed = 0;
    for (int i = 0; i < a.length; i++) {
      changed += a[i] == b[i] ? 0 : 1;
    }
    assertEquals(0, changed, "pixels changed by the worker JVM's default locale");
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
  void equivalentPaintWithDifferentResolvedBackgroundsScoresOne() throws Exception {
    var single = (Raster.Canvas) render(100, "", "<rect width='100' height='100' fill='#f0f0f0'/>");
    var split = (Raster.Canvas) render(100, "", """
        <rect width='50' height='100' fill='#f0f0f0'/>
        <rect x='50' width='50' height='100' fill='#f0f0f0'/>
        """);
    assertEquals(0xfff0f0f0, single.background);
    assertEquals(0xffffffff, split.background);
    assertEquals(1.0, Raster.similarity(single, split).similarity());
    assertEquals(1.0, Raster.similarity(split, single).similarity());
  }

  @Test
  void oneDifferingPixelHasTheSameScoreWithSingleOrSplitCanvasPaint() throws Exception {
    for (String colour : List.of("#c0c0c0", "#202020")) {
      String fill = "<rect width='100' height='100' fill='%s'/>".formatted(colour);
      String ink = INK.formatted("white");
      String stray = "<rect width='1' height='1' fill='red'/>";
      var single = (Raster.Canvas) render(100, "", fill + ink);
      double expected = Raster.similarity(single, render(100, "", fill + ink + stray)).similarity();
      assertEquals(800.0 / 801, expected, 1e-12);
      for (String split : List.of("""
          <rect width='50' height='100' fill='%1$s'/>
          <rect x='50' width='50' height='100' fill='%1$s'/>
          """, """
          <rect width='100' height='50' fill='%1$s'/>
          <rect y='50' width='100' height='50' fill='%1$s'/>
          """)) {
        var tiled = (Raster.Canvas) render(100, "", split.formatted(colour) + ink + stray);
        assertEquals(0xffffffff, tiled.background);
        Raster.Score score = Raster.similarity(single, tiled);
        assertEquals(expected, score.similarity());
        assertEquals(expected, Raster.similarity(tiled, single).similarity());
        assertFalse(score.officialInk()[0]);
        assertTrue(score.oursInk()[0]);
        assertFalse(score.oursInk()[1]);
      }
    }
  }

  @Test
  void aSharedFrameCannotHideRecolouredCssBackgrounds() throws Exception {
    String frame = frame("#180000");
    BufferedImage a = render(100, "style='background: #000000'", frame);
    BufferedImage b = render(100, "style='background: #300000'", frame);
    assertEquals(207.0 / 255, Raster.similarity(a, b).similarity());
    assertEquals(207.0 / 255, Raster.similarity(b, a).similarity());
  }

  @Test
  void aSharedFramePreservesTheResolvedCanvasComparison() throws Exception {
    String frame = frame("white");
    BufferedImage white = render(100, "style='background: white'", frame);
    BufferedImage grey = render(100, "style='background: #f6f6f6'", frame);
    assertEquals(246.0 / 255, Raster.similarity(white, grey).similarity());

    frame = frame("black");
    white = render(100, "style='background: white'", frame);
    grey = render(100, "style='background: #f6f6f6'", frame);
    assertEquals(246.0 / 255, Raster.similarity(white, grey).similarity());
    grey = render(100, "style='background: #c0c0c0'", frame);
    assertEquals(192.0 / 255, Raster.similarity(white, grey).similarity());
  }

  @Test
  void aSharedFrameDoesNotCollapseAScoreForOneDifferingPixel() throws Exception {
    String drawing = "<rect x='1' y='1' width='98' height='98' fill='#eeeeee'/>" + frame("white");
    BufferedImage a = render(100, "style='background: #f8f8f8'", drawing);
    BufferedImage b = render(100, "style='background: #f1f8f8'", drawing
        + "<rect x='20' y='20' width='1' height='1' fill='#eaeaea'/>");
    assertEquals(248.0 / 255, Raster.similarity(a, b).similarity());
    assertEquals(248.0 / 255, Raster.similarity(b, a).similarity());
  }

  @Test
  void aNoisyBorderWithoutASharedMajorityKeepsIndependentBackgrounds() throws Exception {
    String ink = INK.formatted("white");
    String fill = "<rect width='100' height='100' fill='#202020'/>";
    String split = """
        <rect width='50' height='100' fill='#202020'/>
        <rect x='50' width='50' height='100' fill='#202020'/>
        """;
    // The overpaint covers most of one border and leaves the two resolved backgrounds different.
    var a = (Raster.Canvas) render(100, "", fill + ink);
    var b = (Raster.Canvas) render(100, "", split + frame("red") + ink);
    assertEquals(0xff202020, a.background);
    assertEquals(0xffffffff, b.background);
    Raster.Score score = Raster.similarity(a, b);
    assertEquals(32.0 / 255, score.colourSimilarity());
    assertEquals(198.0 / 5675, score.similarity(), 1e-12);
    assertEquals(score.similarity(), Raster.similarity(b, a).similarity());
  }

  private static String frame(String colour) {
    return """
        <rect x='.5' y='.5' width='99' height='99' fill='none' stroke='%s'/>
        """.formatted(colour);
  }

  @Test
  void exactInkBoundaryPassesWithDifferentPrecisionAndRecall() throws Exception {
    String shared = "<rect x='10' y='10' width='8' height='8'/>";
    BufferedImage official = render(100, "", shared
        + "<rect x='18' y='10' width='1' height='8'/><rect x='30' y='30' width='7' height='1'/>");
    BufferedImage ours = render(100, "", shared + "<rect x='60' y='60' width='8' height='1'/>");
    Raster.Score score = Raster.similarity(official, ours);
    assertEquals(64.0 / 72, score.precision());
    assertEquals(72.0 / 79, score.recall());
    assertEquals(Tolerances.defaults().t3Pass(), score.inkSimilarity());
    assertTrue(score.similarity() >= Tolerances.defaults().t3Pass());
  }

  @Test
  void exactColourBoundaryPasses() throws Exception {
    String shared = "<rect x='10' y='10' width='9' height='1' fill='#f0f0f0'/>";
    BufferedImage official = render(100, "", shared
        + "<rect x='30' y='30' width='2' height='1' fill='#f0f0f0'/>");
    BufferedImage ours = render(100, "", shared);
    Raster.Score score = Raster.similarity(official, ours);
    assertEquals(1.0, score.inkSimilarity());
    assertEquals(Tolerances.defaults().t3Pass(), score.colourSimilarity());
    assertTrue(score.similarity() >= Tolerances.defaults().t3Pass());
  }

  @Test
  void colourSamplesCanMatchPixelsBelowTheOtherSamplingCutoff() throws Exception {
    String smallFill = "<rect x='10' y='10' width='30' height='30' fill='%s'/>";
    String backgroundFill = "<rect width='100' height='100' fill='%s'/>";
    for (String fill : List.of(smallFill, backgroundFill)) {
      BufferedImage pale = render(100, "", fill.formatted("#f8f8f8") + INK.formatted("black"));
      BufferedImage darker = render(100, "", fill.formatted("#f6f6f6") + INK.formatted("black"));
      Raster.Score score = Raster.similarity(pale, darker);
      assertEquals(fill.equals(smallFill) ? 1.0 : 253.0 / 255, score.colourSimilarity());
      assertEquals(score.similarity(), Raster.similarity(darker, pale).similarity());
    }
    // A local fill can also match pixels classified as the other raster's background.
    BufferedImage almostFull = render(100, "", "<rect width='99' height='100' fill='#f6f6f6'/>"
        + INK.formatted("black"));
    var full = (Raster.Canvas) render(100, "", backgroundFill.formatted("#f8f8f8") + INK.formatted("black"));
    assertEquals(0xfff8f8f8, full.background);
    assertEquals(248.0 / 255, Raster.similarity(full, almostFull).colourSimilarity());
  }

  @Test
  void inkCutoffStillDistinguishesNearBackgroundPixels() throws Exception {
    String drawing = "<rect x='5' y='5' width='30' height='30' fill='%s'/>" + INK.formatted("black");
    Raster.Score score = Raster.similarity(render(100, "", drawing.formatted("#f0f0f0")),
        render(100, "", drawing.formatted("#e8e8e8")));
    assertEquals(1.0, score.colourSimilarity());
    assertEquals(800.0 / 1700, score.inkSimilarity());
  }

  @Test
  void transparentPixelsAreCompositedOverWhite() throws Exception {
    var argb = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
    argb.setRGB(0, 0, 0x00ff0000);
    argb.setRGB(10, 10, 0x80000000);
    BufferedImage opaque = render(100, "", "<rect x='10' y='10' width='1' height='1' fill='#7f7f7f'/>");
    Raster.Score score = Raster.similarity(argb, opaque);
    assertEquals(1.0, score.similarity());
    assertFalse(score.officialInk()[0]);
    assertTrue(score.officialInk()[1010]);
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
  void aThreePixelOffsetFallsOutsideTheMatchingNeighbourhood() throws Exception {
    BufferedImage original = render(100, "", "<rect x='10' y='10' width='1' height='10'/>");
    BufferedImage shifted = render(100, "", "<rect x='13' y='10' width='1' height='10'/>");
    Raster.Score score = Raster.similarity(original, shifted);
    assertEquals(0.0, score.inkSimilarity());
    assertEquals(0.0, score.colourSimilarity());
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
