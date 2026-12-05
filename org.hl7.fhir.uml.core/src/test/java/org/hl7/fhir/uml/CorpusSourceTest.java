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

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.ImageNames;
import org.hl7.fhir.uml.source.SourceBlock;
import org.hl7.fhir.uml.source.SourceText;
import org.junit.jupiter.api.Test;

/**
 * Checks block splitting and image naming against what the oracle produced for every corpus file (stored output
 * only; skipped when the corpus has not been fetched, see {@code testdata/corpus/README.md}). Files that use
 * {@code newpage} are left out: their extra images are named by the diagram stage.
 */
class CorpusSourceTest {

  @Test
  void imageNamesMatchTheOraclesForEveryRenderedFile() throws IOException {
    Optional<Path> corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "corpus not fetched");
    List<String> mismatches = new ArrayList<>();
    int checked = 0;
    for (CorpusSupport.Entry e : CorpusSupport.entries(corpus.get())) {
      boolean ok = e.status().equals("ok");
      boolean none = e.status().equals("no-diagram");
      if (!ok && !none) {
        continue;
      }
      String text = SourceText.decode(Files.readAllBytes(e.source()));
      if (text.lines().anyMatch(l -> l.strip().toLowerCase().startsWith("newpage"))) {
        continue;
      }
      String file = e.source().getFileName().toString();
      BlockSplitter.Result r = BlockSplitter.split(file, text, Limits.defaults());
      List<String> got = new ArrayList<>();
      ImageNames.Counter names = new ImageNames.Counter(file);
      for (SourceBlock block : r.blocks()) {
        ImageNames.BlockName name = names.next(block);
        // This source-stage check skips files with newpage.
        names.advance(name, 0);
        got.add(name.fileName(0));
      }
      List<String> want = e.imageNames().stream().sorted().toList();
      if (!got.stream().sorted().toList().equals(want)) {
        mismatches.add(e.relative() + ": expected " + want + " but got " + got);
      }
      checked++;
    }
    assertTrue(checked > 1000, "only " + checked + " files checked");
    assertTrue(mismatches.isEmpty(), mismatches.size() + " mismatches, first: "
        + mismatches.subList(0, Math.min(10, mismatches.size())));
  }
}
