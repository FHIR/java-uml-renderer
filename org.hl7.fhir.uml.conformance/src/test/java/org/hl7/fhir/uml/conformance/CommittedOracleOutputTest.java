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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * No committed official image may carry a Java stack frame, so no stored crash report names the reference tool's
 * internal classes (decision 1414 item 13, decision 1418).
 */
class CommittedOracleOutputTest {

  /** A stack frame as a crash report prints it: a qualified method followed by {@code (Name.java:123)}. */
  private static final Pattern FRAME = Pattern.compile("[A-Za-z_$][\\w$]*(?:[./][\\w$]+)+\\(\\w+\\.java:\\d+\\)");

  /** The reference tool's package prefix, assembled so this file itself names no internal class. */
  private static final String TOOL_PREFIX = "net.sourceforge." + "plantuml";

  private static Path repoRoot() {
    Path p = Path.of("").toAbsolutePath();
    while (p != null && !Files.isDirectory(p.resolve("testdata").resolve("features"))) {
      p = p.getParent();
    }
    assertTrue(p != null, "repository root not found");
    return p;
  }

  @Test
  void noOfficialImageCarriesAStackTrace() throws IOException {
    Path root = repoRoot();
    List<String> found = new ArrayList<>();
    int images = 0;
    int records = 0;
    for (Path dir : List.of(root.resolve("testdata/features"), root.resolve("testdata/publisher"),
        root.resolve("org.hl7.fhir.uml.conformance/src/test/resources/fixtures"))) {
      if (!Files.isDirectory(dir)) {
        continue;
      }
      List<Path> svgs;
      try (Stream<Path> s = Files.walk(dir)) {
        svgs = s.filter(p -> p.getFileName().toString().endsWith(".svg")
            && p.getParent().getFileName().toString().equals("official")).sorted().toList();
      }
      for (Path svg : svgs) {
        images++;
        String text = Files.readString(svg, StandardCharsets.ISO_8859_1);
        if (FRAME.matcher(text).find() || text.contains(TOOL_PREFIX)) {
          found.add(root.relativize(svg).toString());
        }
      }
      // every oracle.json of an official folder, also the ones without an image (error cases, probes)
      List<Path> metadata;
      try (Stream<Path> s = Files.walk(dir)) {
        metadata = s.filter(p -> p.getFileName().toString().equals("oracle.json")
            && p.getParent().getFileName().toString().equals("official")).sorted().toList();
      }
      for (Path meta : metadata) {
        records++;
        String text = Files.readString(meta, StandardCharsets.UTF_8);
        if (FRAME.matcher(text).find() || text.contains(TOOL_PREFIX)) {
          found.add(root.relativize(meta).toString());
        }
      }
    }
    assertTrue(images > 1000, "official images found: " + images);
    assertTrue(records > 500, "official oracle.json files found: " + records);
    assertTrue(found.isEmpty(), "official output holding stack frames or the reference tool's package name: " + found);
  }
}
