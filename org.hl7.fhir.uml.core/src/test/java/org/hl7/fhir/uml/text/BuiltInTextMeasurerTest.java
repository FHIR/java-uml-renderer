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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.zip.Deflater;
import org.hl7.fhir.uml.draw.PathData;
import org.junit.jupiter.api.Test;

/** The built-in measurer and its resources (docs/spec/font-metrics.md sections 2 to 5). */
class BuiltInTextMeasurerTest {

  private static final BuiltInTextMeasurer M = BuiltInTextMeasurer.instance();
  private static final double EPS = 1e-9;

  private static FontSpec f(String family, double size, boolean bold, boolean italic) {
    return new FontSpec(family, size, bold, italic);
  }

  private static double em(int units, double size) {
    return (units * 10L / (10.0 * 2048)) * size;
  }

  @Test
  void advancesForEveryFamilyAndStyle() {
    // U+0041 'A' in design units of the pinned faces (all have 2048 units per em)
    String[][] cases = {
        {"sans-serif", "1401", "1585", "1401", "1585"},
        {"monospace", "1233", "1233", "1233", "1233"},
        {"Arial", "1366", "1479", "1366", "1479"},
        {"serif", "1479", "1479", "1251", "1366"},
        {"Courier New", "1229", "1229", "1229", "1229"},
    };
    for (String[] c : cases) {
      for (int style = 0; style < 4; style++) {
        FontSpec font = f(c[0], 13, (style & 1) != 0, (style & 2) != 0);
        assertEquals(em(Integer.parseInt(c[1 + style]), 13), M.width("A", font), EPS, c[0] + " style " + style);
      }
    }
    // spaces: default sans 651, mono 1233, Arial-like 569
    assertEquals(em(651, 14), M.width(" ", FontSpec.of(14)), EPS);
    assertEquals(em(1233, 14), M.width(" ", f("mono", 14, false, false)), EPS);
    assertEquals(em(569, 14), M.width(" ", f("Helvetica", 14, false, false)), EPS);
  }

  @Test
  void runsAreAdditiveAndComputedOnce() {
    FontSpec font = FontSpec.of(14);
    String s = "Alice";
    long tenths = BuiltInTextMeasurer.designTenths(s, face(0, 0));
    assertEquals((tenths / (10.0 * 2048)) * 14, M.width(s, font), 0);
    double sum = 0;
    for (char c : s.toCharArray()) {
      sum += M.width(String.valueOf(c), font);
    }
    assertEquals(sum, M.width(s, font), 1e-9);
    assertEquals(0, M.width("", font));
  }

  @Test
  void familyNames() {
    assertEquals(FontMetricsData.ARIAL_LIKE, BuiltInTextMeasurer.family("'Arial'"));
    assertEquals(FontMetricsData.ARIAL_LIKE, BuiltInTextMeasurer.family(" \"ARIAL\" "));
    assertEquals(FontMetricsData.ARIAL_LIKE, BuiltInTextMeasurer.family("Helvetica Neue"));
    assertEquals(FontMetricsData.SERIF, BuiltInTextMeasurer.family("\"Times New Roman\""));
    assertEquals(FontMetricsData.COURIER_NEW, BuiltInTextMeasurer.family("\tcourier new\n"));
    assertEquals(FontMetricsData.MONOSPACE, BuiltInTextMeasurer.family("Courier"));
    assertEquals(FontMetricsData.MONOSPACE, BuiltInTextMeasurer.family("Menlo"));
    assertEquals(FontMetricsData.ARIAL_LIKE, BuiltInTextMeasurer.family("Roboto, 'Helvetica', serif"));
    assertEquals(FontMetricsData.SERIF, BuiltInTextMeasurer.family("Unknown,  \"serif\" "));
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family("Roboto Condensed"));
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family("Foo, Bar"));
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family(""));
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family("'"));
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family("İrial")); // not ASCII case folding
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family("'Arial\""));
    assertEquals(M.width("Hello", f("arial", 12, false, false)), M.width("Hello", f("'Arial'", 12, false, false)));
  }

  @Test
  void quotedFamilyListsTakeTheFirstRecognisedToken() {
    // decision 1402: quotes are removed per token, so a list of quoted names no longer falls to the default sans
    assertEquals(FontMetricsData.ARIAL_LIKE, BuiltInTextMeasurer.family("\"Arial\", \"serif\""));
    assertEquals(FontMetricsData.ARIAL_LIKE, BuiltInTextMeasurer.family("\"Foo\", \"Arial\""));
    assertEquals(FontMetricsData.ARIAL_LIKE, BuiltInTextMeasurer.family("'Foo' , ' Arial ' ,serif"));
    assertEquals(FontMetricsData.SERIF, BuiltInTextMeasurer.family("\"Times New Roman\", Arial"));
    assertEquals(FontMetricsData.COURIER_NEW, BuiltInTextMeasurer.family(",, , 'courier new'"));
    assertEquals(FontMetricsData.MONOSPACE, BuiltInTextMeasurer.family("\"Foo\",'mono'"));
    // a quoted list as a whole
    assertEquals(FontMetricsData.ARIAL_LIKE, BuiltInTextMeasurer.family("'Arial, serif'"));
    assertEquals(FontMetricsData.SERIF, BuiltInTextMeasurer.family(" \"Foo, 'serif'\" "));
    assertEquals(FontMetricsData.ARIAL_LIKE, BuiltInTextMeasurer.family("\"Arial, 'serif\""));
    // unmatched or unrecognised
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family("\"Foo, Bar\""));
    assertEquals(FontMetricsData.SERIF, BuiltInTextMeasurer.family("\"Arial', serif")); // mismatched pair skipped
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family("\"Arial', 'Helvetica\""));
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family(","));
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family("\"\""));
    // the reported case: Hello in "Arial", "serif" measures as Arial (29.625 px at 13 px), not the default sans
    FontSpec list = f("\"Arial\", \"serif\"", 13, false, false);
    assertEquals(M.width("Hello", f("Arial", 13, false, false)), M.width("Hello", list), 0);
    assertEquals(29.62451171875, M.width("Hello", list), 0); // 29.625 in the SVG
    // a list up to the scanned length is scanned in order, the first recognised token winning
    String longList = "x,".repeat((BuiltInTextMeasurer.MAX_FAMILY_CHARS - 20) / 2) + "'courier new', serif";
    assertTrue(longList.length() <= BuiltInTextMeasurer.MAX_FAMILY_CHARS);
    assertEquals(FontMetricsData.COURIER_NEW, BuiltInTextMeasurer.family(longList));
  }

  @Test
  void quotedListsKeepTheirMeaningFromBeforeDecision1402() {
    // decision 1405: every input the original scan recognised keeps its family; the per-token quotes of decision 1402
    // only add recognitions where the original scan fell back to the default sans
    String[][] cases = {
        {"'Arial, serif, Unknown'", "ARIAL_LIKE"}, {"\"Arial, serif, Unknown\"", "ARIAL_LIKE"},
        {"'Unknown, serif, Arial'", "SERIF"}, {"'Arial, serif'", "ARIAL_LIKE"}, {" ' Arial , mono ' ", "ARIAL_LIKE"},
        {"\"Arial\", \"serif\"", "ARIAL_LIKE"}, {"\"Foo\", \"Arial\"", "ARIAL_LIKE"}, {"\"'Arial'\"", "ARIAL_LIKE"},
        {"'\"Times\", Arial'", "SERIF"}, {"'Arial'", "ARIAL_LIKE"}, {"Arial, serif", "ARIAL_LIKE"},
        {"Unknown, serif, Arial", "SERIF"}, {"\"Foo, 'serif'\"", "SERIF"}, {"\"Arial, 'serif\"", "ARIAL_LIKE"},
        {"'Arial", "DEFAULT_SANS"}, {"Arial'", "DEFAULT_SANS"}, {"'Arial\"", "DEFAULT_SANS"},
        {"'Arial, serif", "SERIF"}, {"Arial, serif'", "ARIAL_LIKE"}, {"\"Arial', serif", "SERIF"},
        {"'Arial\", serif", "SERIF"}, {"\"Arial', 'Helvetica\"", "DEFAULT_SANS"}, {"\"Foo, Bar\"", "DEFAULT_SANS"},
        {"''", "DEFAULT_SANS"}, {"'", "DEFAULT_SANS"}, {",", "DEFAULT_SANS"}, {"", "DEFAULT_SANS"},
        {"sans-serif", "DEFAULT_SANS"}, {"'monospace, Arial'", "MONOSPACE"},
    };
    for (String[] c : cases) {
      int expected = familyIndex(c[1]);
      int now = BuiltInTextMeasurer.family(c[0]);
      assertEquals(expected, now, c[0]);
      int before = originalFamily(c[0]);
      if (before >= 0) {
        assertEquals(before, now, c[0] + ": recognised before decision 1402");
      }
    }
  }

  private static int familyIndex(String name) {
    switch (name) {
      case "DEFAULT_SANS":
        return FontMetricsData.DEFAULT_SANS;
      case "MONOSPACE":
        return FontMetricsData.MONOSPACE;
      case "ARIAL_LIKE":
        return FontMetricsData.ARIAL_LIKE;
      case "SERIF":
        return FontMetricsData.SERIF;
      case "COURIER_NEW":
        return FontMetricsData.COURIER_NEW;
      default:
        throw new IllegalArgumentException(name);
    }
  }

  /**
   * The family scan of decision 1396, as a reference: trim, remove one quote pair around the whole value, then take the
   * whole value or the first recognised comma-separated token (each trimmed and unquoted); -1 when nothing is
   * recognised.
   */
  private static int originalFamily(String name) {
    String v = originalUnquote(name.strip());
    int known = originalKnown(v);
    if (known < 0 && v.indexOf(',') >= 0) {
      for (String token : v.split(",", -1)) {
        known = originalKnown(originalUnquote(token.strip()));
        if (known >= 0) {
          break;
        }
      }
    }
    return known;
  }

  private static String originalUnquote(String s) {
    if (s.length() >= 2 && (s.charAt(0) == '"' || s.charAt(0) == '\'') && s.charAt(s.length() - 1) == s.charAt(0)) {
      return s.substring(1, s.length() - 1).strip();
    }
    return s;
  }

  /** The names of spec section 2 and their families, as the original scan matched them (lower case). */
  private static int originalKnown(String s) {
    switch (s.toLowerCase(java.util.Locale.ROOT)) {
      case "sans-serif": case "sansserif": case "sans": case "dejavu sans":
        return FontMetricsData.DEFAULT_SANS;
      case "monospace": case "monospaced": case "mono": case "courier": case "menlo": case "dejavu sans mono":
        return FontMetricsData.MONOSPACE;
      case "arial": case "helvetica": case "helvetica neue": case "liberation sans":
        return FontMetricsData.ARIAL_LIKE;
      case "serif": case "times": case "times new roman": case "liberation serif":
        return FontMetricsData.SERIF;
      case "courier new": case "liberation mono":
        return FontMetricsData.COURIER_NEW;
      default:
        return -1;
    }
  }

  @Test
  void familyScanIsBoundedWhateverTheValueHolds() {
    // decision 1405: a value longer than the scanned length is the default sans without a character being read, and a
    // value up to it is read a bounded number of times per character, so a measurement costs the same whatever the
    // (untrusted) name holds; counted reads, not wall clock
    int cap = BuiltInTextMeasurer.MAX_FAMILY_CHARS;
    CountingChars huge = new CountingChars("Arial," + "x".repeat(1_000_000));
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family(huge));
    assertEquals(0, huge.reads);
    CountingChars over = new CountingChars("Arial," + "x".repeat(cap - 5));
    assertEquals(cap + 1, over.length());
    assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family(over));
    assertEquals(0, over.reads);
    CountingChars at = new CountingChars("Arial," + "x".repeat(cap - 6));
    assertEquals(FontMetricsData.ARIAL_LIKE, BuiltInTextMeasurer.family(at));
    // the worst cases read every character of both scans: a quoted list of short unrecognised tokens
    for (String worst : new String[] {"'" + "x,".repeat((cap - 2) / 2) + "'", "'" + " ".repeat(cap - 2) + "'",
        "'" + "\"x\",".repeat((cap - 2) / 4) + "'"}) {
      CountingChars w = new CountingChars(worst);
      assertTrue(w.length() <= cap);
      assertEquals(FontMetricsData.DEFAULT_SANS, BuiltInTextMeasurer.family(w));
      assertTrue(w.reads <= 8L * cap, worst.substring(0, 8) + ": " + w.reads + " reads");
    }
    // a long family on a measurement is the default sans, never an error
    FontSpec long1 = f("Arial," + "x".repeat(1_000_000), 13, false, false);
    assertEquals(M.width("Hello", FontSpec.of(13)), M.width("Hello", long1), 0);
  }

  /** A character sequence that counts its {@code charAt} reads. */
  private static final class CountingChars implements CharSequence {
    private final String s;
    long reads;

    CountingChars(String s) {
      this.s = s;
    }

    @Override
    public int length() {
      return s.length();
    }

    @Override
    public char charAt(int index) {
      reads++;
      return s.charAt(index);
    }

    @Override
    public CharSequence subSequence(int start, int end) {
      throw new UnsupportedOperationException("the scan must not copy");
    }

    @Override
    public String toString() {
      throw new UnsupportedOperationException("the scan must not copy");
    }
  }

  @Test
  void fixedRules() {
    FontSpec font = FontSpec.of(10);
    double space = em(651, 10);
    double emWidth = 10;
    assertEquals(8 * space, M.width(String.valueOf(TextMeasurer.TAB), font), EPS);
    assertEquals(8 * space, M.width("\t", font), EPS);
    for (int cp : new int[] {0x00AD, 0x034F, 0x180E, 0x200B, 0x200F, 0x202A, 0x2060, 0x2069, 0x20E3, 0xFE00, 0xFEFF,
        0xE0100, 0x0000, 0x001F, 0x007F, 0x0085, 0x009F}) {
      assertEquals(0, M.width(new String(Character.toChars(cp)), font), "U+" + Integer.toHexString(cp));
    }
    assertEquals(emWidth / 2, M.width(" ", font), EPS);
    assertEquals(emWidth, M.width(" ", font), EPS);
    assertEquals(emWidth / 5, M.width(" ", font), EPS);
    assertEquals(emWidth, M.width("　", font), EPS);
    assertEquals(M.width("ab", font) + emWidth, M.width("a b", font), EPS);
    // U+00A0 looks up its own advance
    assertEquals(em(face(0, 0).advance(0xA0), 10), M.width(" ", font), EPS);
    // CJK, an unmapped emoji (one pair, one em) and lone surrogates: one em each
    assertEquals(emWidth, M.width("中", font), EPS);
    assertTrue(face(0, 0).advance(0x1F9FF) < 0);
    assertEquals(emWidth, M.width("🧿", font), EPS);
    assertEquals(emWidth, M.width("\uDC00", font), EPS);
    assertEquals(emWidth + M.width("a", font), M.width("\uD800a", font), EPS);
    assertEquals(2 * emWidth, M.width("\uDC00\uD800", font), EPS); // a reversed pair is two lone surrogates
    // a mapped combining mark keeps its table advance; an unmapped one in a combining block is zero
    assertEquals(em(face(0, 0).advance(0x0301), 10), M.width("́", font), EPS);
    FontMetricsData.Face mono = face(4, 0);
    int unmappedMark = -1;
    for (int cp = 0x1AB0; cp <= 0x1AFF && unmappedMark < 0; cp++) {
      if (mono.advance(cp) < 0) {
        unmappedMark = cp;
      }
    }
    assertTrue(unmappedMark > 0);
    assertEquals(0, M.width(new String(Character.toChars(unmappedMark)), f("Courier New", 10, false, false)));
    // zero-advance rules apply even where a face maps the scalar
    assertTrue(face(0, 0).advance(0x00AD) >= 0);
  }

  @Test
  void sizes() {
    assertEquals(em(1401, 13.5), M.width("A", FontSpec.of(13.5)), EPS);
    assertEquals(em(1401, FontSpec.MAX_SIZE), M.width("A", FontSpec.of(1e9)), EPS);
  }

  @Test
  void verticalMetrics() {
    FontSpec sans = FontSpec.of(13);
    assertEquals(1901.0 / 2048 * 13, M.ascent(sans), EPS);
    assertEquals(483.0 / 2048 * 13, M.descent(sans), EPS);
    assertEquals((1901.0 + 483) / 2048 * 13, M.lineHeight(sans), EPS);
    FontSpec arial = f("Arial", 13, true, true);
    assertEquals(1854.0 / 2048 * 13, M.ascent(arial), EPS);
    assertEquals(434.0 / 2048 * 13, M.descent(arial), EPS, "descent excludes the line gap");
    assertEquals((1854.0 + 434 + 67) / 2048 * 13, M.lineHeight(arial), EPS);
    assertEquals(M.ascent(sans), M.ascent("中文 text", sans));
  }

  @Test
  void outlines() {
    assertTrue(BuiltInTextMeasurer.outlinable("C"));
    assertTrue(BuiltInTextMeasurer.outlinable("a b"));
    assertFalse(BuiltInTextMeasurer.outlinable("é"));
    assertFalse(BuiltInTextMeasurer.outlinable("a\tb"));
    assertFalse(BuiltInTextMeasurer.outlinable("x".repeat(65)));
    assertTrue(BuiltInTextMeasurer.outlinable("x".repeat(64)));
    assertNull(M.outline("", true, 17, 0, 0));
    assertNull(M.outline("   ", true, 17, 0, 0));
    assertThrows(IllegalArgumentException.class, () -> M.outline("é", true, 17, 0, 0));
    for (String s : new String[] {"C", "I", "AB", " x ", "(Long)"}) {
      PathData d = M.outline(s, s.length() == 1, 17, 50, 40);
      double[] box = box(d);
      assertEquals(50, (box[0] + box[2]) / 2, 0.0011, s);
      assertEquals(40, (box[1] + box[3]) / 2, 0.0011, s);
      long moves = d.commands().stream().filter(c -> c.letter() == 'M').count();
      long closes = d.commands().stream().filter(c -> c.letter() == 'Z').count();
      assertEquals(moves, closes, "every contour is closed");
    }
    // bold "C" at 17 px: its glyph box from the table, scaled, centred
    FontMetricsData.Glyph c = data().outline(1, 'C');
    double[] box = box(M.outline("C", true, 17, 0, 0));
    assertEquals((c.xMax - c.xMin) * 17 / 4096.0, box[2] - box[0], 0.002);
    assertEquals((c.yMax - c.yMin) * 17 / 4096.0, box[3] - box[1], 0.002);
    // y is flipped: the top of the letter has the smallest y
    assertTrue(box[1] < 0 && box[3] > 0);
  }

  private static double[] box(PathData d) {
    double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
    for (PathData.Command c : d.commands()) {
      double[] a = c.args();
      for (int i = 0; i + 1 < a.length; i += 2) {
        b[0] = Math.min(b[0], a[i]);
        b[1] = Math.min(b[1], a[i + 1]);
        b[2] = Math.max(b[2], a[i]);
        b[3] = Math.max(b[3], a[i + 1]);
      }
    }
    return b;
  }

  @Test
  void threadSafeAndShared() throws Exception {
    Random rnd = new Random(1395);
    List<String> texts = new ArrayList<>();
    for (int i = 0; i < 400; i++) {
      StringBuilder sb = new StringBuilder();
      for (int k = rnd.nextInt(30); k > 0; k--) {
        sb.appendCodePoint(rnd.nextInt(4) == 0 ? rnd.nextInt(0x30000) : 0x20 + rnd.nextInt(0x5F));
      }
      texts.add(sb.toString());
    }
    String[] families = {"sans-serif", "monospace", "Arial", "serif", "Courier New", "x"};
    double[] expected = new double[texts.size()];
    for (int i = 0; i < texts.size(); i++) {
      expected[i] = M.width(texts.get(i), f(families[i % 6], 11 + i % 5, i % 2 == 0, i % 3 == 0));
    }
    ExecutorService pool = Executors.newFixedThreadPool(8);
    try {
      List<Future<Boolean>> results = new ArrayList<>();
      for (int t = 0; t < 8; t++) {
        results.add(pool.submit(() -> {
          BuiltInTextMeasurer m = BuiltInTextMeasurer.instance();
          for (int i = 0; i < texts.size(); i++) {
            if (m.width(texts.get(i), f(families[i % 6], 11 + i % 5, i % 2 == 0, i % 3 == 0)) != expected[i]) {
              return false;
            }
          }
          return true;
        }));
      }
      for (Future<Boolean> r : results) {
        assertTrue(r.get(1, TimeUnit.MINUTES));
      }
    } finally {
      pool.shutdownNow();
    }
    assertSame(M, BuiltInTextMeasurer.instance());
  }

  @Test
  void decodedDataIsImmutable() {
    for (Class<?> c : new Class<?>[] {BuiltInTextMeasurer.class, FontMetricsData.class, FontMetricsData.Face.class,
        FontMetricsData.Glyph.class}) {
      for (Field fl : c.getDeclaredFields()) {
        int mod = fl.getModifiers();
        boolean lazyHolder = c == BuiltInTextMeasurer.class && Modifier.isVolatile(mod) && Modifier.isPrivate(mod);
        assertTrue(Modifier.isFinal(mod) || lazyHolder, c.getSimpleName() + "." + fl.getName());
        if (fl.getType().isArray()) {
          assertTrue(Modifier.isPrivate(mod), "arrays stay private: " + c.getSimpleName() + "." + fl.getName());
        }
      }
    }
  }

  // ------------------------------------------------------------------------------------------------ resources

  @Test
  void resourcesMatchTheirOwnLockFilesAndSizeBudget() throws Exception {
    byte[] adv1 = resource(FontMetricsData.ADVANCES_1);
    byte[] adv2 = resource(FontMetricsData.ADVANCES_2);
    byte[] out = resource(FontMetricsData.OUTLINES);
    int total = adv1.length + adv2.length + out.length;
    int packed = deflated(adv1) + deflated(adv2) + deflated(out);
    assertTrue(total <= 512 * 1024, "uncompressed " + total);
    assertTrue(packed <= 192 * 1024, "compressed " + packed);
    // decision 1402: each resource is derived from one upstream and its hash is recorded in that upstream's lock only
    String first = lock("fontmetrics-dejavu.lock.json");
    String second = lock("fontmetrics-liberation.lock.json");
    for (byte[] own : List.of(adv1, out)) {
      assertTrue(first.contains("\"" + sha(own) + "\""), "set-1 hash is in its own lock");
      assertFalse(second.contains("\"" + sha(own) + "\""), "set-1 hash is not in the other lock");
    }
    assertTrue(second.contains("\"" + sha(adv2) + "\""), "set-2 hash is in its own lock");
    assertFalse(first.contains("\"" + sha(adv2) + "\""), "set-2 hash is not in the other lock");
    assertTrue(first.contains("/fontmetrics/set-1/advances.bin\"") && first.contains("/fontmetrics/set-1/spot-outlines.tsv\""));
    assertTrue(second.contains("/fontmetrics/set-2/advances.bin\"") && !second.contains("/set-1/"));
  }

  private static String lock(String name) throws IOException {
    return Files.readString(Path.of("..", "tools", "stdlib", "lock", name), StandardCharsets.UTF_8);
  }

  @Test
  void invalidResourcesAreRejected() throws Exception {
    byte[] adv = resource(FontMetricsData.ADVANCES_1);
    byte[] adv2 = resource(FontMetricsData.ADVANCES_2);
    byte[] out = resource(FontMetricsData.OUTLINES);
    FontMetricsData.parse(adv, adv2, out);
    assertInvalid(set(adv, 0, (byte) 'X'), out);
    assertInvalid(set(adv, 5, (byte) 2), out); // version
    assertInvalid(set(adv, 7, (byte) 19), out); // face count
    assertInvalid(set(adv, 8, (byte) 1), out); // first face is not family 0
    assertInvalid(java.util.Arrays.copyOf(adv, adv.length + 1), out); // trailing byte
    assertInvalid(java.util.Arrays.copyOf(adv, adv.length - 1), out); // truncated
    // the two sets swapped, or one set twice
    assertThrows(IllegalStateException.class, () -> FontMetricsData.parse(adv2, adv, out));
    assertThrows(IllegalStateException.class, () -> FontMetricsData.parse(adv, adv, out));
    assertThrows(IllegalStateException.class, () -> FontMetricsData.parse(adv, set(adv2, 8, (byte) 0), out));
    // rows out of order: swap the first two scalars of face 0
    byte[] swapped = adv.clone();
    ByteBuffer b = ByteBuffer.wrap(swapped);
    int first = b.getInt(22);
    int second = b.getInt(28);
    b.putInt(22, second).putInt(28, first);
    assertInvalid(swapped, out);
    String tsv = new String(out, StandardCharsets.US_ASCII);
    assertInvalid(adv, tsv.replace("glyph outlines v1", "glyph outlines v2").getBytes(StandardCharsets.US_ASCII));
    assertInvalid(adv, tsv.substring(0, tsv.lastIndexOf('\n', tsv.length() - 2) + 1).getBytes(StandardCharsets.US_ASCII));
    assertInvalid(adv, tsv.replaceFirst(" Z\n", "\n").getBytes(StandardCharsets.US_ASCII));
    assertInvalid(adv, tsv.replaceFirst(" L ", " C ").getBytes(StandardCharsets.US_ASCII));
    assertInvalid(adv, tsv.replaceFirst("\t33\t", "\t34\t").getBytes(StandardCharsets.US_ASCII));
    assertInvalid(adv, tsv.replace("\n", "\r\n").getBytes(StandardCharsets.US_ASCII));
  }

  @Test
  void outlineFacesMustMapEveryPrintableAsciiLetter() {
    byte[] adv = resource(FontMetricsData.ADVANCES_1);
    byte[] adv2 = resource(FontMetricsData.ADVANCES_2);
    byte[] out = resource(FontMetricsData.OUTLINES);
    // family 0 regular and bold (the outline faces) lose 'A'; italic losing it is allowed
    for (int face = 0; face < 3; face++) {
      byte[] corrupt = withoutScalar(adv, face, 'A');
      if (face < 2) {
        IllegalStateException e = assertThrows(IllegalStateException.class,
            () -> FontMetricsData.parse(corrupt, adv2, out), "face " + face);
        assertTrue(e.getMessage().contains("does not map U+0041"), e.getMessage());
      } else {
        assertEquals(-1, FontMetricsData.parse(corrupt, adv2, out).face(0, face).advance('A'));
      }
    }
    // the scalar is named in upper-case hex
    byte[] noTilde = withoutScalar(adv, 0, '~');
    IllegalStateException e = assertThrows(IllegalStateException.class, () -> FontMetricsData.parse(noTilde, adv2, out));
    assertTrue(e.getMessage().contains("does not map U+007E"), e.getMessage());
    assertEquals("0041", FontMetricsData.hex4('A'));
    assertEquals("10597", FontMetricsData.hex4(0x10597));
  }

  /** The advances resource with one row of one face (in file order) removed and that face's row count reduced. */
  private static byte[] withoutScalar(byte[] adv, int faceIndex, int cp) {
    ByteBuffer b = ByteBuffer.wrap(adv);
    int at = 8;
    for (int i = 0; i < faceIndex; i++) {
      at += 14 + 6 * b.getInt(at + 10);
    }
    int rows = b.getInt(at + 10);
    int row = at + 14;
    while (b.getInt(row) != cp) {
      row += 6;
    }
    assertTrue(row < at + 14 + 6 * rows);
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    o.write(adv, 0, row);
    o.write(adv, row + 6, adv.length - row - 6);
    byte[] c = o.toByteArray();
    ByteBuffer.wrap(c).putInt(at + 10, rows - 1);
    return c;
  }

  private static void assertInvalid(byte[] adv, byte[] out) {
    byte[] adv2 = resource(FontMetricsData.ADVANCES_2);
    assertThrows(IllegalStateException.class, () -> FontMetricsData.parse(adv, adv2, out));
  }

  private static byte[] set(byte[] data, int at, byte v) {
    byte[] c = data.clone();
    c[at] = v;
    return c;
  }

  private static FontMetricsData data() {
    return FontMetricsData.parse(resource(FontMetricsData.ADVANCES_1), resource(FontMetricsData.ADVANCES_2),
        resource(FontMetricsData.OUTLINES));
  }

  private static FontMetricsData.Face face(int family, int style) {
    return data().face(family, style);
  }

  static byte[] resource(String name) {
    try (InputStream in = FontMetricsData.class.getResourceAsStream(name)) {
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      in.transferTo(b);
      return b.toByteArray();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private static int deflated(byte[] data) {
    Deflater d = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
    d.setInput(data);
    d.finish();
    byte[] buf = new byte[65536];
    int n = 0;
    while (!d.finished()) {
      n += d.deflate(buf);
    }
    d.end();
    return n;
  }

  private static String sha(byte[] data) throws Exception {
    return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
  }
}
