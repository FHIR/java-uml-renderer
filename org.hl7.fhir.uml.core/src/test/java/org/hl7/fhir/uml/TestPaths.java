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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Finds the repository's test data from wherever surefire runs the tests. */
final class TestPaths {

  private TestPaths() {
  }

  /** The repository root: the nearest parent of the working directory that holds {@code testdata/features}. */
  static Path repoRoot() {
    Path p = Path.of("").toAbsolutePath();
    while (p != null && !Files.isDirectory(p.resolve("testdata").resolve("features"))) {
      p = p.getParent();
    }
    if (p == null) {
      throw new IllegalStateException("testdata/features not found above " + Path.of("").toAbsolutePath());
    }
    return p;
  }

  /**
   * The fetched corpus sources ({@code testdata/corpus/src}), or empty if they are not there. The directory can be
   * given with the system property or environment variable {@code UML_CORPUS_DIR} (the directory that holds
   * {@code src} and {@code official}), which lets a git worktree use the main checkout's corpus.
   */
  static Optional<Path> corpusDir() {
    String dir = System.getProperty("UML_CORPUS_DIR", System.getenv("UML_CORPUS_DIR"));
    Path c = dir != null && !dir.isBlank() ? Path.of(dir) : repoRoot().resolve("testdata").resolve("corpus");
    return Files.isDirectory(c.resolve("src")) && Files.isDirectory(c.resolve("official")) ? Optional.of(c)
        : Optional.empty();
  }
}
