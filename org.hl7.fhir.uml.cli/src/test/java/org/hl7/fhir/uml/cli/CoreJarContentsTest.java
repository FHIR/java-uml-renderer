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
package org.hl7.fhir.uml.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;
import org.hl7.fhir.uml.UmlRenderer;
import org.junit.jupiter.api.Test;

/**
 * The packaged core jar holds exactly the three font metrics files of the per-licence layout and the notices
 * (decisions 1402 and 1405). In a reactor build after {@code package} the core classes come from that jar, so this
 * checks what is shipped, including the POM's exclusion of the retired mixed-licence files that a stale
 * {@code target/classes} still holds; otherwise it checks the core classes directory.
 */
class CoreJarContentsTest {

  private static final String ROOT = "org/hl7/fhir/uml/text/fontmetrics/";

  @Test
  void coreShipsOnlyThePerLicenceFontMetricsFiles() throws Exception {
    Path location = Path.of(UmlRenderer.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    List<String> out = new ArrayList<>();
    if (Files.isDirectory(location)) {
      Path root = location.resolve(ROOT);
      try (Stream<Path> files = Files.walk(root)) {
        files.filter(Files::isRegularFile).forEach(f -> out.add(root.relativize(f).toString().replace('\\', '/')));
      }
      assertNotNull(UmlRenderer.class.getResource("/META-INF/THIRD-PARTY-NOTICES.md"), "the notices");
    } else {
      try (JarFile jar = new JarFile(location.toFile())) {
        for (Enumeration<JarEntry> e = jar.entries(); e.hasMoreElements();) {
          JarEntry j = e.nextElement();
          if (!j.isDirectory() && j.getName().startsWith(ROOT)) {
            out.add(j.getName().substring(ROOT.length()));
          }
        }
        assertNotNull(jar.getEntry("META-INF/THIRD-PARTY-NOTICES.md"), "the notices in " + location);
      }
    }
    out.sort(null);
    assertEquals(List.of("set-1/advances.bin", "set-1/spot-outlines.tsv", "set-2/advances.bin"), out,
        "the files under " + ROOT + " in " + location);
  }
}
