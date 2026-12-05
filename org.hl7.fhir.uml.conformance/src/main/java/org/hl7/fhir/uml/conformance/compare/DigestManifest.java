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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.hl7.fhir.uml.conformance.Json;

/**
 * The output digest manifest of a corpus run (decision 1397): the SHA-256 of every SVG our renderer wrote, keyed by
 * corpus file and image name, so two hosts' outputs can be compared byte for byte without moving the SVGs
 * ({@code tools/corpus/compare_hosts.py}). Written next to the scorecard as {@code digests-<suite>.json}; never part
 * of the committed baseline.
 *
 * <p>{@code fontMetrics} names the text measurement of the run: {@code jdk} for a default run, {@code builtin} for the
 * opt-in corpus report mode ({@code -Dconformance.builtInFontMetrics=true}, decisions 1396 and 1402), which writes its
 * manifests to its own folder, {@code target/conformance/built-in-font-metrics/}. With the JDK's font system the
 * bytes differ between hosts whose fonts differ; two {@code builtin} runs must be byte-identical on every host
 * (the WP-7.4 cross-host gate).
 */
public final class DigestManifest {

  public static final int SCHEMA = 1;

  private DigestManifest() {
  }

  /**
   * The manifest of the given cases: for each case id, the digest of every {@code *.svg} in
   * {@code oursRoot/<id>/}, by file name (sorted). A case with no image has an empty map.
   */
  public static Map<String, Object> build(String suite, Map<String, Object> host, Path oursRoot, List<String> ids)
      throws IOException {
    Map<String, Object> images = new TreeMap<>();
    for (String id : ids) {
      Map<String, Object> perCase = new TreeMap<>();
      Path dir = oursRoot.resolve(id);
      if (Files.isDirectory(dir)) {
        List<Path> svgs;
        try (Stream<Path> s = Files.list(dir)) {
          svgs = s.filter(p -> p.getFileName().toString().endsWith(".svg") && Files.isRegularFile(p)).toList();
        }
        for (Path p : svgs) {
          perCase.put(p.getFileName().toString(), HostIdentity.sha256(Files.readAllBytes(p)));
        }
      }
      images.put(id, perCase);
    }
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("schema", SCHEMA);
    m.put("suite", suite);
    m.put("algorithm", "sha256");
    Object mode = host == null ? null : host.get("fontMetrics");
    m.put("fontMetrics", mode == null ? HostIdentity.FONT_METRICS_JDK : mode);
    m.put("hostId", host == null ? null : host.get("id"));
    m.put("images", images);
    return m;
  }

  /** Writes {@link #build} to {@code file}. */
  public static void write(Path file, String suite, Map<String, Object> host, Path oursRoot, List<String> ids)
      throws IOException {
    Files.createDirectories(file.toAbsolutePath().getParent());
    Files.writeString(file, Json.write(build(suite, host, oursRoot, ids)));
  }
}
