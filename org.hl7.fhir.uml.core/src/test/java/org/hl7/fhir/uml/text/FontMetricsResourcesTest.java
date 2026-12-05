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
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The font metrics resources on the classpath are exactly the three files of the per-licence layout (decisions 1402
 * and 1405). Maven's resources step never deletes old output, so a build over a {@code target/} directory made before
 * the split still holds the retired {@code fontmetrics/advances.bin}, which mixed DejaVu and Liberation data under two
 * licences. The core POM keeps the retired paths out of the jar; this test fails on them, or on any other file, in the
 * classes directory or jar the core classes come from, so a stale build is noticed instead of shipped.
 */
class FontMetricsResourcesTest {

  /** The files under {@code org/hl7/fhir/uml/text/fontmetrics/}, one directory per upstream and licence. */
  private static final List<String> EXPECTED = List.of("set-1/advances.bin", "set-1/spot-outlines.tsv", "set-2/advances.bin");

  private static final String ROOT = "org/hl7/fhir/uml/text/fontmetrics/";

  @Test
  void onlyThePerLicenceFilesAreOnTheClasspath() throws Exception {
    assertEquals(EXPECTED, entries(location(BuiltInTextMeasurer.class)),
        "the files under " + ROOT + " (a retired file left by an older build: run ./mvnw clean)");
    assertNotNull(BuiltInTextMeasurer.class.getResource("/META-INF/THIRD-PARTY-NOTICES.md"), "the notices");
  }

  private static Path location(Class<?> c) throws URISyntaxException {
    return Path.of(c.getProtectionDomain().getCodeSource().getLocation().toURI());
  }

  /** The sorted files under {@link #ROOT}, relative to it, in a classes directory or a jar. */
  private static List<String> entries(Path location) throws IOException {
    List<String> out = new ArrayList<>();
    if (Files.isDirectory(location)) {
      Path root = location.resolve(ROOT);
      try (Stream<Path> files = Files.walk(root)) {
        files.filter(Files::isRegularFile).forEach(f -> out.add(root.relativize(f).toString().replace('\\', '/')));
      }
    } else {
      try (JarFile jar = new JarFile(location.toFile())) {
        for (Enumeration<JarEntry> e = jar.entries(); e.hasMoreElements();) {
          JarEntry j = e.nextElement();
          if (!j.isDirectory() && j.getName().startsWith(ROOT)) {
            out.add(j.getName().substring(ROOT.length()));
          }
        }
      }
    }
    out.sort(null);
    return out;
  }
}
