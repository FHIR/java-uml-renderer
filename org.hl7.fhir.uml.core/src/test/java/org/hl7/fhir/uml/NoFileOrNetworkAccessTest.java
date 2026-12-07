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
package org.hl7.fhir.uml;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * The library never opens a file, a network connection or a process itself (decision 1438): its main source names no
 * file system, network, process or external-loading API, in code or in comments (a false alarm in a comment is
 * cheaper than a missed call). Files reach it only through the caller's {@link IncludeResolver}, so the caller's file
 * access policy ({@code ManagedFileAccess} in the FHIR core library) governs them; its own resources are read from its
 * jar with {@code Class.getResourceAsStream}. Not covered, because it is the JDK's own doing: the font files AWT reads
 * when text is measured with the host's fonts (decision 1438).
 */
class NoFileOrNetworkAccessTest {

  private static final Pattern FORBIDDEN = Pattern.compile("\\bjava\\.(net|nio\\.file|nio\\.channels|rmi)\\b"
      + "|\\bjava\\.io\\.(File|RandomAccessFile)\\w*|\\bjavax\\.(net|naming|imageio|xml|script|management)\\b"
      + "|\\bnew (File|FileInputStream|FileOutputStream|FileReader|FileWriter|RandomAccessFile|URL|Socket)\\("
      + "|\\bProcessBuilder\\b|\\bProcessHandle\\b|\\bRuntime\\.getRuntime\\(|\\bURLClassLoader\\b"
      + "|\\bClass\\.forName\\(|\\bSystem\\.(load|loadLibrary|getenv)\\(|\\bManagedFileAccess\\b");

  @Test
  void mainSourceNamesNoFileNetworkOrProcessApi() throws IOException {
    Path main = Path.of("src", "main", "java");
    List<String> found = new ArrayList<>();
    int checked = 0;
    try (Stream<Path> files = Files.walk(main)) {
      for (Path f : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
        checked++;
        List<String> lines = Files.readAllLines(f, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
          if (FORBIDDEN.matcher(lines.get(i)).find()) {
            found.add(main.relativize(f) + ":" + (i + 1) + ": " + lines.get(i).strip());
          }
        }
      }
    }
    assertTrue(checked > 100, "found only " + checked + " source files under " + main.toAbsolutePath());
    assertEquals(List.of(), found);
  }
}
