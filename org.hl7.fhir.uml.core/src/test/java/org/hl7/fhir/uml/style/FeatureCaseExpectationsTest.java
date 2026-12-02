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
package org.hl7.fhir.uml.style;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Drives the hand-written style feature cases under testdata/features/style: each case's
 * {@code case.puml} skinparam lines are read and compared with the case's expectation file.
 */
class FeatureCaseExpectationsTest {

  private static final Path ROOT = Path.of("..", "testdata", "features", "style");

  private static Path dir(String prefix) throws IOException {
    Assumptions.assumeTrue(Files.isDirectory(ROOT), "testdata/features/style not present");
    try (var s = Files.list(ROOT)) {
      return s.filter(p -> p.getFileName().toString().startsWith(prefix)).findFirst().orElseThrow();
    }
  }

  private static SkinparamReader readCase(Path dir, SkinparamStore store) throws IOException {
    SkinparamReader r = new SkinparamReader(store);
    List<String> lines = Files.readAllLines(dir.resolve("case.puml"), StandardCharsets.UTF_8);
    for (int i = 0; i < lines.size(); i++) {
      r.accept(i + 1, lines.get(i));
    }
    r.finish();
    return r;
  }

  private static Map<String, String> expectedProperties(Path dir) throws IOException {
    Map<String, String> m = new TreeMap<>();
    for (String line : Files.readAllLines(dir.resolve("expected.properties"), StandardCharsets.UTF_8)) {
      if (line.isBlank() || line.startsWith("#")) {
        continue;
      }
      int eq = line.indexOf('=');
      m.put(line.substring(0, eq).toLowerCase(java.util.Locale.ROOT), line.substring(eq + 1));
    }
    return m;
  }

  private static Map<String, String> actual(SkinparamStore s) {
    Map<String, String> m = new TreeMap<>();
    for (String k : s.keys()) {
      m.put(k.toLowerCase(java.util.Locale.ROOT), s.raw(k));
    }
    return m;
  }

  private static void checkStore(String prefix) throws IOException {
    Path d = dir(prefix);
    SkinparamStore store = new SkinparamStore();
    readCase(d, store);
    assertEquals(expectedProperties(d), actual(store), d.getFileName().toString());
  }

  @Test
  void sty01Colours() throws IOException {
    Path d = dir("STY-01");
    int n = 0;
    for (String line : Files.readAllLines(d.resolve("expected.tsv"), StandardCharsets.UTF_8)) {
      String[] f = line.split("\t");
      assertEquals(f[1], Color.parse(f[0]).orElseThrow().toSvg(), f[0]);
      n++;
    }
    assertTrue(n >= 10);
  }

  @Test
  void sty04FlatSkinparams() throws IOException {
    checkStore("STY-04");
  }

  @Test
  void sty05BlockSkinparams() throws IOException {
    checkStore("STY-05");
  }

  @Test
  void sty09UnknownSkinparamIsWarningOnly() throws IOException {
    Path d = dir("STY-09");
    SkinparamStore store = new SkinparamStore();
    SkinparamReader r = readCase(d, store);
    assertEquals(expectedProperties(d), actual(store));
    assertEquals(
        List.of("sequencemessagefontsize", "thisisnotaparameter"), new ArrayList<>(r.unknownNames()));
    assertEquals(2, r.warnings().size());
  }

  @Test
  void sty13Shadowing() throws IOException {
    checkStore("STY-13");
    Path d = dir("STY-13");
    SkinparamStore store = new SkinparamStore();
    readCase(d, store);
    StyleResolver r = StyleResolver.withDefaults(null, store);
    assertTrue(r.bool("shadowing", Selector.NONE, false));
    assertEquals(false, r.bool("noteshadowing", Selector.NONE, true));
  }

  @Test
  void sty08DefaultLook() throws IOException {
    Path d = dir("STY-08");
    StyleResolver r = StyleResolver.withDefaults(null, null);
    for (String line : Files.readAllLines(d.resolve("expected.tsv"), StandardCharsets.UTF_8)) {
      String[] f = line.split("\t");
      assertEquals(f[1], r.color(f[0], Selector.NONE).orElseThrow().toSvg(), f[0]);
    }
  }
}
