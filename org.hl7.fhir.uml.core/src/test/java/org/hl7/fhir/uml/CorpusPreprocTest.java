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
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.SourceBlock;
import org.hl7.fhir.uml.source.SourceText;
import org.junit.jupiter.api.Test;

/**
 * Runs the preprocessor over every corpus file the oracle looked at (stored output only; skipped when the corpus has
 * not been fetched). Includes are confined as the publisher confines them: to the nearest enclosing
 * {@code images-source} folder, or the repository when there is none.
 *
 * <ul>
 * <li>It never throws.</li>
 * <li>A file the oracle rendered ({@code ok}) preprocesses without errors, except where it includes the standard
 * library, which is a decided loss (D6).</li>
 * <li>A file the oracle rejected with {@code Cannot open URL} gets an error on the same line.</li>
 * </ul>
 */
class CorpusPreprocTest {

  /** The folder includes are confined to for a corpus file: relative paths below {@code src}. */
  private static Path includeRoot(Path src, Path source) {
    Path rel = src.relativize(source);
    for (Path p = source.getParent(); p != null && p.startsWith(src); p = p.getParent()) {
      if (p.getFileName().toString().equals("images-source")) {
        return p;
      }
    }
    return src.resolve(rel.subpath(0, Math.min(2, rel.getNameCount() - 1)));
  }

  @Test
  void preprocessingAgreesWithTheOracleOnEveryCorpusFile() throws IOException {
    Optional<Path> corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "corpus not fetched");
    Path src = corpus.get().resolve("src");
    List<String> unexpected = new ArrayList<>();
    List<String> urlMisses = new ArrayList<>();
    int files = 0;
    int stdlib = 0;
    int urlErrors = 0;
    int withIncludes = 0;
    for (CorpusSupport.Entry e : CorpusSupport.entries(corpus.get())) {
      if (!List.of("ok", "error", "no-diagram").contains(e.status())) {
        continue;
      }
      Path root = includeRoot(src, e.source());
      String name = root.relativize(e.source()).toString().replace('\\', '/');
      String text = SourceText.decode(Files.readAllBytes(e.source()));
      Limits limits = Limits.defaults();
      BlockSplitter.Result split = BlockSplitter.split(name, text, limits);
      Preprocessor pre = new Preprocessor(name, new DirectoryResolver(root), limits);
      List<Issue> errors = new ArrayList<>();
      for (SourceBlock b : split.blocks()) {
        PreprocessResult r = pre.preprocess(b);
        r.issues().stream().filter(Issue::isError).forEach(errors::add);
      }
      files++;
      if (text.contains("!include")) {
        withIncludes++;
      }
      boolean usesStdlib = errors.stream().anyMatch(i -> i.message().contains("standard library"));
      if (usesStdlib) {
        stdlib++;
      }
      if (e.status().equals("ok") && !errors.isEmpty() && !usesStdlib) {
        unexpected.add(e.relative() + ": " + errors.get(0));
      }
      if (e.errorMessages().stream().anyMatch(m -> m.contains("Cannot open URL"))) {
        Optional<Issue> first = errors.stream().findFirst();
        if (usesStdlib) {
          // the oracle resolves the standard library and fails later, at the URL; we stop at the library
          continue;
        }
        if (first.isEmpty() || !first.get().message().contains("URL")) {
          urlMisses.add(e.relative() + ": expected a URL error, got " + first);
        } else {
          urlErrors++;
          if (!e.errorLines().isEmpty() && e.errorLines().get(0) > 0) {
            assertEquals(e.errorLines().get(0), first.get().line(), e.relative());
          }
        }
      }
    }
    System.out.println("corpus preprocessing: " + files + " files, " + withIncludes + " with includes, " + stdlib
        + " using the standard library, " + urlErrors + " URL includes refused as the oracle refused them");
    assertTrue(files > 1000, "only " + files + " files");
    assertTrue(urlMisses.isEmpty(), urlMisses.toString());
    assertTrue(unexpected.isEmpty(), unexpected.size() + " files the oracle rendered give errors, first: "
        + unexpected.subList(0, Math.min(10, unexpected.size())));
  }
}
