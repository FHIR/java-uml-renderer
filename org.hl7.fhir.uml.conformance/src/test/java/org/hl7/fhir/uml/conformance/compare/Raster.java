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

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.apache.batik.Version;
import org.apache.batik.anim.dom.SAXSVGDocumentFactory;
import org.apache.batik.bridge.UserAgent;
import org.apache.batik.dom.util.DocumentFactory;
import org.apache.batik.gvt.renderer.ImageRenderer;
import org.apache.batik.transcoder.TranscoderException;
import org.apache.batik.transcoder.TranscoderInput;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.batik.transcoder.image.ImageTranscoder;
import org.apache.batik.util.ParsedURL;
import org.apache.batik.util.SVGConstants;
import org.hl7.fhir.uml.conformance.svg.SvgModel;
import org.w3c.dom.DOMImplementation;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.Text;

/** Tier T3: rasterises two SVGs, scores their similarity and draws the side-by-side picture. */
public final class Raster {

  /** Longest side of the raster in pixels; larger diagrams are scaled down. */
  public static final int MAX_SIDE = 1000;

  public static final int SECONDS_PER_IMAGE = 10;

  public static String version() {
    return Version.getVersion();
  }

  private static final int DILATE = 2;
  private static final int INK_DISTANCE = 60;
  private static final int COLOUR_DISTANCE = 24;
  private static final int SIZE_SLACK_PX = 2;
  private static final Pattern CSS_FONT_FACE = Pattern.compile("@font-face\\b", Pattern.CASE_INSENSITIVE);

  private Raster() {}

  /**
   * Renders an SVG at the scale that fits {@link #MAX_SIDE}; {@code model} supplies the canvas size.
   * If Batik cannot read an embedded bitmap, the picture is drawn again without embedded bitmaps.
   */
  public static BufferedImage render(Path svg, SvgModel model, double scale) throws IOException {
    try {
      return render(svg, model, scale, false);
    } catch (IOException e) {
      if (java.nio.file.Files.readString(svg).contains("<image")) {
        return render(svg, model, scale, true);
      }
      throw e;
    }
  }

  /** A rendered canvas with its independently resolved background color. */
  static final class Canvas extends BufferedImage {
    final int background;

    Canvas(int width, int height, int background) {
      super(width, height, TYPE_INT_RGB);
      this.background = background;
    }
  }

  private static BufferedImage render(Path svg, SvgModel model, double scale, boolean dropImages) throws IOException {
    // Batik rejects the SVG 2 value "wavy underline"; draw it as a plain underline for the picture only.
    Path source = svg;
    Path temp = null;
    String text = java.nio.file.Files.readString(svg);
    if (dropImages || text.contains("wavy underline")) {
      temp = java.nio.file.Files.createTempFile("raster", ".svg");
      String fixed = text.replace("wavy underline", "underline");
      if (dropImages) {
        fixed = fixed.replaceAll("<image\\b[^>]*/>", "");
      }
      java.nio.file.Files.writeString(temp, fixed);
      source = temp;
    }
    try {
      return transcode(source, (float) Math.max(1, model.width * scale),
          (float) Math.max(1, model.height * scale), false);
    } finally {
      if (temp != null) {
        Files.deleteIfExists(temp);
      }
    }
  }

  static Canvas transcode(Path source, float width, float height, boolean strict) throws IOException {
    Capture t = new Capture(strict);
    t.setErrorHandler(
        new org.apache.batik.transcoder.ErrorHandler() {
          @Override
          public void error(TranscoderException e) throws TranscoderException {
            throw e;
          }

          @Override
          public void fatalError(TranscoderException e) throws TranscoderException {
            throw e;
          }

          @Override
          public void warning(TranscoderException e) {
            // ignored: Batik warns about SVG features that do not matter for the similarity score
          }
        });
    t.addTranscodingHint(ImageTranscoder.KEY_WIDTH, width);
    t.addTranscodingHint(ImageTranscoder.KEY_HEIGHT, height);
    try {
      t.transcode(new TranscoderInput(source.toUri().toString()), new TranscoderOutput(new ByteArrayOutputStream()));
    } catch (TranscoderException e) {
      throw new IOException(e.getMessage(), e);
    }
    BufferedImage png = t.image;
    if (png == null) {
      throw new IOException("Batik produced no raster");
    }
    Canvas rgb = new Canvas(png.getWidth(), png.getHeight(), t.background.getRGB());
    Graphics2D g = rgb.createGraphics();
    g.setColor(t.matte);
    g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
    g.drawImage(png, 0, 0, null);
    g.dispose();
    return rgb;
  }

  /** Transcoder that keeps the bitmap in memory instead of encoding a file. */
  private static final class Capture extends ImageTranscoder {
    private final boolean strict;
    BufferedImage image;
    Color matte;
    Color background;

    Capture(boolean strict) {
      this.strict = strict;
    }

    @Override
    protected UserAgent createUserAgent() {
      return new SVGAbstractTranscoderUserAgent() {
        @Override
        public void displayError(String message) {
          if (strict) {
            throw new IllegalArgumentException(message);
          }
          super.displayError(message);
        }

        @Override
        public void displayError(Exception error) {
          if (strict) {
            throw new IllegalArgumentException(error.getMessage(), error);
          }
          super.displayError(error);
        }

        @Override
        public void checkLoadExternalResource(ParsedURL resource, ParsedURL document) {
          if (!strict) {
            super.checkLoadExternalResource(resource, document);
          } else if (!"data".equals(resource.getProtocol()) && (document == null || !resource.sameFile(document))) {
            throw new SecurityException("external SVG resource blocked");
          }
        }
      };
    }

    @Override
    protected DocumentFactory createDocumentFactory(DOMImplementation impl, String parser) {
      return new SAXSVGDocumentFactory(parser) {
        @Override
        public DOMImplementation getDOMImplementation(String version) {
          return "1.2".equals(version) ? super.getDOMImplementation(version) : RasterBackground.DOM;
        }
      };
    }

    @Override
    protected void transcode(Document document, String uri, TranscoderOutput output) throws TranscoderException {
      normalizeTextLengthLabels(document);
      super.transcode(document, uri, output);
    }

    @Override
    protected ImageRenderer createRenderer() {
      matte = RasterBackground.matte(ctx.getDocument().getDocumentElement());
      background = RasterBackground.behindInk(root, curTxf, Math.round(width), Math.round(height), matte);
      return super.createRenderer();
    }

    @Override
    public BufferedImage createImage(int w, int h) {
      return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    @Override
    public void writeImage(BufferedImage img, TranscoderOutput output) {
      this.image = img;
    }
  }

  // Batik can lay out visible glyphs differently when a textLength label ends in a break
  // opportunity. An embedded font or alternate glyph can make that character visible.
  static void normalizeTextLengthLabels(Document document) {
    String svg = SVGConstants.SVG_NAMESPACE_URI;
    var labels = document.getElementsByTagNameNS(svg, "text");
    if (labels.getLength() == 0 || hasGlyphDefinitions(document)) {
      return;
    }
    for (int i = 0; i < labels.getLength(); i++) {
      Element label = (Element) labels.item(i);
      if (label.hasAttribute("textLength")) {
        stripTrailingBreaks(label);
        flattenPlainLabel(label);
      }
    }
  }

  private static boolean hasGlyphDefinitions(Document document) {
    String svg = SVGConstants.SVG_NAMESPACE_URI;
    for (String name : List.of("font", "font-face", "glyph", "missing-glyph", "altGlyph", "altGlyphDef")) {
      if (document.getElementsByTagNameNS(svg, name).getLength() > 0) {
        return true;
      }
    }
    var styles = document.getElementsByTagNameNS(svg, "style");
    for (int i = 0; i < styles.getLength(); i++) {
      if (CSS_FONT_FACE.matcher(styles.item(i).getTextContent()).find()) {
        return true;
      }
    }
    return false;
  }

  /** Walk the label suffix in rendering order, preserving whitespace and styled runs. */
  private static boolean stripTrailingBreaks(Element label) {
    for (Node child = label.getLastChild(); child != null; child = child.getPreviousSibling()) {
      if (child instanceof Text text) {
        String data = text.getData();
        int start = data.length();
        while (start > 0 && " \t\r\n\u200B".indexOf(data.charAt(start - 1)) >= 0) {
          start--;
        }
        String suffix = data.substring(start);
        if (suffix.indexOf('\u200B') >= 0) {
          text.setData(data.substring(0, start) + suffix.replace("\u200B", ""));
        }
        if (start > 0) {
          return false;
        }
      } else if (child instanceof Element element) {
        if (!SVGConstants.SVG_NAMESPACE_URI.equals(element.getNamespaceURI())) {
          return false;
        }
        switch (element.getLocalName()) {
          case "title", "desc", "metadata" -> { }
          case "a", "tspan", "textPath" -> {
            if (!stripTrailingBreaks(element)) {
              return false;
            }
          }
          default -> {
            return false;
          }
        }
      }
    }
    return true;
  }

  private static void flattenPlainLabel(Element label) {
    int textNodes = 0;
    boolean hasCdata = false;
    for (Node child = label.getFirstChild(); child != null; child = child.getNextSibling()) {
      switch (child.getNodeType()) {
        case Node.TEXT_NODE -> textNodes++;
        case Node.CDATA_SECTION_NODE -> hasCdata = true;
        case Node.COMMENT_NODE, Node.PROCESSING_INSTRUCTION_NODE -> { }
        default -> {
          return;
        }
      }
    }
    if (hasCdata || textNodes > 1) {
      label.setTextContent(label.getTextContent());
    }
  }

  public static double scaleFor(SvgModel a, SvgModel b) {
    double side = Math.max(Math.max(a.width, a.height), Math.max(b.width, b.height));
    return side <= MAX_SIDE || side == 0 ? 1.0 : MAX_SIDE / side;
  }

  /** Outcome of the similarity measure. */
  public record Score(double similarity, double inkSimilarity, double canvasSimilarity, double colourSimilarity,
                      double precision, double recall, boolean[] officialInk, boolean[] oursInk, int w, int h) {}

  /**
   * Similarity of two rasters: the lowest of ink, canvas size and colour similarity. The rasters
   * are aligned at their top-left corners for ink and colour matching. Transparent input pixels
   * are composited over white, the default background for images supplied by callers.
   */
  public static Score similarity(BufferedImage official, BufferedImage ours) {
    int w = Math.max(official.getWidth(), ours.getWidth());
    int h = Math.max(official.getHeight(), ours.getHeight());
    int[] pixelsA = opaquePixels(official, w, h);
    int[] pixelsB = opaquePixels(ours, w, h);
    int bgA = background(official);
    int bgB = background(ours);
    // Tiled canvas paint can evade SVG background detection. A shared border colour is evidence
    // of canvas paint only when it matches a resolved background and also dominates both interiors.
    if (bgA != bgB) {
      int border = majorityBorder(pixelsA, w, official.getWidth(), official.getHeight());
      if ((border == bgA || border == bgB)
          && border == majorityBorder(pixelsB, w, ours.getWidth(), ours.getHeight())
          && dominatesInterior(pixelsA, w, official.getWidth(), official.getHeight(), border)
          && dominatesInterior(pixelsB, w, ours.getWidth(), ours.getHeight(), border)) {
        bgA = border;
        bgB = border;
      }
    }
    if (official.getWidth() == ours.getWidth() && official.getHeight() == ours.getHeight()
        && Arrays.equals(pixelsA, pixelsB)) {
      boolean[] ink = inkMask(pixelsA, bgA == bgB ? bgA : Color.WHITE.getRGB());
      return new Score(1, 1, 1, 1, 1, 1, ink, ink.clone(), w, h);
    }
    boolean[] a = inkMask(pixelsA, bgA);
    boolean[] b = inkMask(pixelsB, bgB);
    boolean[] da = dilate(a, w, h);
    boolean[] db = dilate(b, w, h);
    long ia = 0;
    long ib = 0;
    long ma = 0;
    long mb = 0;
    for (int i = 0; i < a.length; i++) {
      if (a[i]) {
        ia++;
        if (db[i]) {
          ma++;
        }
      }
      if (b[i]) {
        ib++;
        if (da[i]) {
          mb++;
        }
      }
    }
    boolean noInk = ia == 0 && ib == 0;
    double precision = noInk ? 1 : ib == 0 ? 0 : mb / (double) ib;
    double recall = noInk ? 1 : ia == 0 ? 0 : ma / (double) ia;
    // Use the integer counts to avoid rounding precision and recall before taking their harmonic mean.
    long matched = ma * ib + mb * ia;
    double ink = noInk ? 1 : matched == 0 ? 0 : (2 * ma * mb) / (double) matched;
    double canvas = Math.min(sizeSimilarity(official.getWidth(), ours.getWidth()),
        sizeSimilarity(official.getHeight(), ours.getHeight()));
    double colour = Math.min(foregroundSimilarity(pixelsA, pixelsB, bgA, bgB, w, h),
        (255 - maxChannelDistance(bgA, bgB)) / 255.0);
    return new Score(Math.min(ink, Math.min(canvas, colour)), ink, canvas, colour, precision, recall, a, b, w, h);
  }

  private static double sizeSimilarity(int a, int b) {
    return Math.min(1, (Math.min(a, b) + (double) SIZE_SLACK_PX) / Math.max(a, b));
  }

  private static int background(BufferedImage img) {
    return img instanceof Canvas canvas ? canvas.background : Color.WHITE.getRGB();
  }

  private static int majorityBorder(int[] pixels, int stride, int width, int height) {
    Map<Integer, Integer> counts = new HashMap<>();
    int borderSize = width == 1 || height == 1 ? width * height : 2 * (width + height - 2);
    for (int y = 0; y < height; y++) {
      int step = y == 0 || y == height - 1 ? 1 : Math.max(1, width - 1);
      for (int x = 0; x < width; x += step) {
        int pixel = pixels[y * stride + x];
        if (counts.merge(pixel, 1, Integer::sum) > borderSize / 2) {
          return pixel;
        }
      }
    }
    return 0;
  }

  private static boolean dominatesInterior(int[] pixels, int stride, int width, int height, int colour) {
    int required = Math.max(0, width - 2) * Math.max(0, height - 2) / 2 + 1;
    for (int y = 1; y < height - 1; y++) {
      for (int x = 1; x < width - 1; x++) {
        if (pixels[y * stride + x] == colour && --required == 0) {
          return true;
        }
      }
    }
    return false;
  }

  private static int[] opaquePixels(BufferedImage img, int w, int h) {
    int[] pixels = new int[w * h];
    img.getRGB(0, 0, img.getWidth(), img.getHeight(), pixels, 0, w);
    if (img.getColorModel().hasAlpha()) {
      for (int y = 0; y < img.getHeight(); y++) {
        for (int x = 0; x < img.getWidth(); x++) {
          int i = y * w + x;
          int pixel = pixels[i];
          int alpha = pixel >>> 24;
          if (alpha != 255) {
            pixels[i] = 0xff000000 | whiteComposite(pixel, alpha, 16) << 16
                | whiteComposite(pixel, alpha, 8) << 8 | whiteComposite(pixel, alpha, 0);
          }
        }
      }
    }
    // The opaque high byte distinguishes actual pixels (including black) from padding.
    return pixels;
  }

  private static int whiteComposite(int pixel, int alpha, int shift) {
    int channel = (pixel >>> shift) & 255;
    return 255 - ((255 - channel) * alpha + 127) / 255;
  }

  private static boolean[] inkMask(int[] pixels, int background) {
    boolean[] ink = new boolean[pixels.length];
    for (int i = 0; i < pixels.length; i++) {
      ink[i] = pixels[i] != 0 && rgbDistance(pixels[i], background) > INK_DISTANCE;
    }
    return ink;
  }

  private static double foregroundSimilarity(int[] a, int[] b, int bgA, int bgB, int w, int h) {
    long samples = 0;
    long matched = 0;
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        int i = y * w + x;
        if (a[i] != 0 && rgbDistance(a[i], bgA) > COLOUR_DISTANCE) {
          samples++;
          if (hasMatchingColour(a[i], b, w, h, x, y)) {
            matched++;
          }
        }
        if (b[i] != 0 && rgbDistance(b[i], bgB) > COLOUR_DISTANCE) {
          samples++;
          if (hasMatchingColour(b[i], a, w, h, x, y)) {
            matched++;
          }
        }
      }
    }
    return samples == 0 ? 1 : matched / (double) samples;
  }

  private static boolean hasMatchingColour(int pixel, int[] other, int w, int h, int x, int y) {
    if (coloursMatch(pixel, other[y * w + x])) {
      return true;
    }
    int left = Math.max(0, x - DILATE);
    int right = Math.min(w - 1, x + DILATE);
    for (int row = Math.max(0, y - DILATE); row <= Math.min(h - 1, y + DILATE); row++) {
      for (int col = left; col <= right; col++) {
        if (coloursMatch(pixel, other[row * w + col])) {
          return true;
        }
      }
    }
    return false;
  }

  private static boolean coloursMatch(int pixel, int candidate) {
    return candidate != 0 && rgbDistance(pixel, candidate) <= COLOUR_DISTANCE;
  }

  private static int rgbDistance(int a, int b) {
    return channelDistance(a, b, 16) + channelDistance(a, b, 8) + channelDistance(a, b, 0);
  }

  private static int maxChannelDistance(int a, int b) {
    return Math.max(channelDistance(a, b, 16), Math.max(channelDistance(a, b, 8), channelDistance(a, b, 0)));
  }

  private static int channelDistance(int a, int b, int shift) {
    return Math.abs(((a >> shift) & 255) - ((b >> shift) & 255));
  }

  private static boolean[] dilate(boolean[] in, int w, int h) {
    boolean[] tmp = new boolean[in.length];
    boolean[] out = new boolean[in.length];
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        if (in[y * w + x]) {
          for (int k = Math.max(0, x - DILATE); k <= Math.min(w - 1, x + DILATE); k++) {
            tmp[y * w + k] = true;
          }
        }
      }
    }
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        if (tmp[y * w + x]) {
          for (int k = Math.max(0, y - DILATE); k <= Math.min(h - 1, y + DILATE); k++) {
            out[k * w + x] = true;
          }
        }
      }
    }
    return out;
  }

  /** Three panels: official, ours, and an overlay (red = only official ink, blue = only ours, grey = both). */
  public static BufferedImage sideBySide(BufferedImage official, BufferedImage ours, Score s) {
    int w = s.w();
    int h = s.h();
    int pad = 8;
    int head = 20;
    BufferedImage out = new BufferedImage(3 * w + 4 * pad, h + head + 2 * pad, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = out.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setColor(Color.WHITE);
    g.fillRect(0, 0, out.getWidth(), out.getHeight());
    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
    String[] labels = {"official", "ours", String.format("overlay (similarity %.3f)", s.similarity())};
    BufferedImage overlay = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        boolean a = s.officialInk()[y * w + x];
        boolean b = s.oursInk()[y * w + x];
        overlay.setRGB(x, y, a && b ? 0x808080 : a ? 0xd03030 : b ? 0x3050e0 : 0xffffff);
      }
    }
    BufferedImage[] panels = {official, ours, overlay};
    for (int i = 0; i < 3; i++) {
      int x = pad + i * (w + pad);
      g.setColor(Color.DARK_GRAY);
      g.drawString(labels[i], x, head - 5 + pad / 2);
      g.drawImage(panels[i], x, head + pad, null);
      g.setColor(Color.LIGHT_GRAY);
      g.drawRect(x - 1, head + pad - 1, w + 1, h + 1);
    }
    g.dispose();
    return out;
  }
}
