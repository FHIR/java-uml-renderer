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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Reads the stored oracle results of the corpus. Only {@code oracle.json} is read, never PlantUML itself. The
 * JSON is the runner's own fixed layout, so a few regular expressions are enough (the library has no JSON parser and
 * the test dependencies are JUnit only).
 */
final class CorpusSupport {

  /** One corpus file the oracle looked at. */
  record Entry(Path source, String relative, String status, List<String> imageNames, List<Integer> errorLines,
      List<String> errorMessages) {
  }

  private static final Pattern STATUS = Pattern.compile("\"status\":\\s*\"([^\"]*)\"");
  private static final Pattern IMAGE_NAME = Pattern.compile("\"name\":\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
  private static final Pattern ERROR_LINE = Pattern.compile("\"line\":\\s*(\\d+)");
  private static final Pattern ERROR_MESSAGE = Pattern.compile("\"message\":\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

  private CorpusSupport() {
  }

  /** Every entry whose source file exists, in path order. */
  static List<Entry> entries(Path corpus) throws IOException {
    Path official = corpus.resolve("official");
    Path src = corpus.resolve("src");
    List<Entry> out = new ArrayList<>();
    try (Stream<Path> s = Files.walk(official)) {
      List<Path> jsons = s.filter(p -> p.getFileName().toString().equals("oracle.json")).sorted().toList();
      for (Path j : jsons) {
        String rel = official.relativize(j.getParent()).toString().replace('\\', '/');
        Path source = src.resolve(rel);
        if (!Files.isRegularFile(source)) {
          continue;
        }
        out.add(read(source, rel, j));
      }
    }
    return out;
  }

  /** Reads one {@code oracle.json}. */
  static Entry read(Path source, String rel, Path oracleJson) throws IOException {
    String json = Files.readString(oracleJson);
    Matcher st = STATUS.matcher(json);
    String status = st.find() ? st.group(1) : "?";
    List<String> names = new ArrayList<>();
    List<Integer> lines = new ArrayList<>();
    List<String> messages = new ArrayList<>();
    int imagesAt = json.indexOf("\"images\"");
    int errorsAt = json.indexOf("\"errors\"");
    if (imagesAt >= 0) {
      String part = json.substring(imagesAt, errorsAt > imagesAt ? errorsAt : json.length());
      Matcher m = IMAGE_NAME.matcher(part);
      while (m.find()) {
        names.add(m.group(1));
      }
    }
    if (errorsAt >= 0) {
      String part = json.substring(errorsAt);
      Matcher l = ERROR_LINE.matcher(part);
      while (l.find()) {
        lines.add(Integer.parseInt(l.group(1)));
      }
      Matcher m = ERROR_MESSAGE.matcher(part);
      while (m.find()) {
        messages.add(m.group(1));
      }
    }
    return new Entry(source, rel, status, names, lines, messages);
  }
}
