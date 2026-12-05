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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The corpus report mode switch of {@link FontMetricsMode}: off by default, a separate output directory when on, also
 * for every standalone suite entry point, so a built-in run never overwrites the JDK-mode scorecards that
 * {@code merge_scorecards.py} reads (decision 1402).
 */
class FontMetricsModeTest {

  @Test
  void selectsOutputAndMeasurer() {
    String before = System.getProperty(FontMetricsMode.PROPERTY);
    Path out = Path.of("target", "conformance");
    try {
      System.clearProperty(FontMetricsMode.PROPERTY);
      assertFalse(FontMetricsMode.builtIn());
      assertEquals(out, FontMetricsMode.corpusOut(out));
      assertTrue(FontMetricsMode.corpusMeasurer() instanceof JdkTextMeasurer);
      System.setProperty(FontMetricsMode.PROPERTY, "true");
      assertTrue(FontMetricsMode.builtIn());
      // a subdirectory: merge_scorecards.py reads target/conformance/scorecard-corpus*.json without recursing
      assertEquals(out.resolve("built-in-font-metrics"), FontMetricsMode.corpusOut(out));
      assertSame(BuiltInTextMeasurer.instance(), FontMetricsMode.corpusMeasurer());
    } finally {
      if (before == null) {
        System.clearProperty(FontMetricsMode.PROPERTY);
      } else {
        System.setProperty(FontMetricsMode.PROPERTY, before);
      }
    }
  }

  /** A standalone corpus run of a suite: its {@code main} with these arguments. */
  private interface Main {
    void run(String[] args) throws IOException;
  }

  @Test
  void everyStandaloneCorpusRunIsIsolated(@TempDir Path tmp) throws Exception {
    Path corpus = tmp.resolve("corpus");
    Files.createDirectories(corpus.resolve("official"));
    Files.createDirectories(corpus.resolve("src"));
    Files.writeString(corpus.resolve("manifest.csv"), "");
    String c = corpus.toString();
    List<Object[]> suites = List.of(
        new Object[] {"activity", (Main) ActivitySuite::main, new String[] {"corpus", c, "--no-raster"}},
        new Object[] {"class", (Main) ClassSuite::main, new String[] {"corpus", c, "--no-raster"}},
        new Object[] {"data", (Main) DataSuite::main, new String[] {"corpus", c, "--no-raster"}},
        new Object[] {"description", (Main) DescriptionSuite::main, new String[] {"corpus", c, "--no-raster"}},
        new Object[] {"errors", (Main) ErrorSuite::main, new String[] {"corpus", c}},
        new Object[] {"object", (Main) ObjectSuite::main, new String[] {"corpus", c, "--no-raster"}},
        new Object[] {"sequence", (Main) SequenceSuite::main, new String[] {"corpus", c, "--no-raster"}},
        new Object[] {"tree", (Main) TreeSuite::main, new String[] {"corpus", c, "--no-raster"}},
        new Object[] {"state", (Main) a -> GraphFamilySuite.main(prepend("state", a)), new String[] {"corpus", c}},
        new Object[] {"oldactivity", (Main) a -> GraphFamilySuite.main(prepend("oldactivity", a)),
            new String[] {"corpus", c}});
    String before = System.getProperty(FontMetricsMode.PROPERTY);
    try {
      for (boolean builtIn : new boolean[] {false, true}) {
        System.setProperty(FontMetricsMode.PROPERTY, Boolean.toString(builtIn));
        for (Object[] suite : suites) {
          Path out = tmp.resolve((builtIn ? "builtin-" : "jdk-") + suite[0]);
          String[] rest = (String[]) suite[2];
          ((Main) suite[1]).run(prepend(out.toString(), rest));
          List<Path> top = scorecards(out);
          List<Path> nested = scorecards(out.resolve(FontMetricsMode.DIRECTORY));
          if (builtIn) {
            assertEquals(List.of(), top, suite[0] + ": a built-in run writes no top-level corpus scorecard");
            assertEquals(1, nested.size(), suite[0] + ": " + nested);
          } else {
            assertEquals(1, top.size(), suite[0] + ": " + top);
            assertEquals(List.of(), nested, String.valueOf(suite[0]));
          }
        }
      }
    } finally {
      if (before == null) {
        System.clearProperty(FontMetricsMode.PROPERTY);
      } else {
        System.setProperty(FontMetricsMode.PROPERTY, before);
      }
    }
  }

  private static String[] prepend(String first, String[] rest) {
    String[] all = new String[rest.length + 1];
    all[0] = first;
    System.arraycopy(rest, 0, all, 1, rest.length);
    return all;
  }

  /** The {@code scorecard-corpus*.json} files directly in {@code dir}, the files the default merge reads. */
  private static List<Path> scorecards(Path dir) throws IOException {
    if (!Files.isDirectory(dir)) {
      return List.of();
    }
    try (Stream<Path> s = Files.list(dir)) {
      return s.filter(p -> {
        String n = p.getFileName().toString();
        return n.startsWith("scorecard-corpus") && n.endsWith(".json");
      }).sorted().toList();
    }
  }
}
