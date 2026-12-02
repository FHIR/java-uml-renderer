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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Runs the hand-written text feature cases under testdata/features/text. {@code expected.txt}
 * holds sections {@code == parse}, {@code == label} or {@code == wrap <width> <size>}, then the
 * input, a line {@code ----expected----} and the expected dump (see {@link RichTextDump}) or, for
 * wrap, the expected visual lines. {@code expected.tsv} (TXT-01) lists
 * {@code family, size, plain|bold|italic, text, width}.
 */
class FeatureCaseExpectationsTest {

  private static final Path ROOT = Path.of("..", "testdata", "features", "text");
  private static final String SEP = "----expected----";

  private final TextMeasurer measurer = new JdkTextMeasurer();

  private static List<Path> cases() throws IOException {
    Assumptions.assumeTrue(Files.isDirectory(ROOT), "testdata/features/text not present");
    try (Stream<Path> s = Files.list(ROOT)) {
      return s.filter(Files::isDirectory).sorted().toList();
    }
  }

  private record Section(String header, String input, String expected) {}

  private static List<Section> sections(Path file) throws IOException {
    List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
    List<Section> out = new ArrayList<>();
    int i = 0;
    while (i < lines.size()) {
      assertTrue(lines.get(i).startsWith("== "), file + ": expected section header at line " + (i + 1));
      String header = lines.get(i).substring(3);
      i++;
      List<String> in = new ArrayList<>();
      while (!lines.get(i).equals(SEP)) {
        in.add(lines.get(i++));
      }
      i++;
      List<String> exp = new ArrayList<>();
      while (i < lines.size() && !lines.get(i).startsWith("== ")) {
        exp.add(lines.get(i++));
      }
      out.add(new Section(header, String.join("\n", in), String.join("\n", exp) + "\n"));
    }
    return out;
  }

  @Test
  void parseCases() throws IOException {
    int n = 0;
    for (Path dir : cases()) {
      Path f = dir.resolve("expected.txt");
      if (!Files.exists(f)) {
        continue;
      }
      for (Section s : sections(f)) {
        String where = dir.getFileName() + " [" + s.header() + "] " + s.input();
        if (s.header().equals("parse")) {
          assertEquals(s.expected(), RichTextDump.dump(CreoleParser.parse(s.input())), where);
        } else if (s.header().equals("label")) {
          assertEquals(s.expected(), RichTextDump.dump(CreoleParser.parseLabel(s.input())), where);
        } else if (s.header().startsWith("wrap ")) {
          String[] h = s.header().split(" ");
          LayoutOptions o =
              LayoutOptions.of(FontSpec.of(Double.parseDouble(h[2])), Align.LEFT)
                  .withWrapWidth(Double.parseDouble(h[1]));
          TextLayout tl = TextBlockLayout.layout(CreoleParser.parseLabel(s.input()), measurer, o);
          assertEquals(s.expected(), lines(tl), where);
        } else {
          throw new AssertionError("unknown section " + s.header());
        }
        n++;
      }
    }
    assertTrue(n >= 25, "ran " + n + " sections");
  }

  static String lines(TextLayout tl) {
    TreeMap<Double, StringBuilder> byBaseline = new TreeMap<>();
    for (TextLayout.Text t : tl.texts()) {
      byBaseline.computeIfAbsent(t.baseline(), k -> new StringBuilder()).append(t.text());
    }
    StringBuilder sb = new StringBuilder();
    for (StringBuilder b : byBaseline.values()) {
      sb.append(b).append('\n');
    }
    return sb.toString();
  }

  @Test
  void txt01Measurement() throws IOException {
    Path f = ROOT.resolve("TXT-01-measurement").resolve("expected.tsv");
    Assumptions.assumeTrue(Files.exists(f));
    int n = 0;
    for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
      String[] c = line.split("\t");
      FontSpec font = new FontSpec(c[0], Double.parseDouble(c[1]), c[2].equals("bold"), c[2].equals("italic"));
      assertEquals(Double.parseDouble(c[4]), measurer.width(c[3], font), 0.5, line);
      n++;
    }
    assertTrue(n >= 10);
  }
}
