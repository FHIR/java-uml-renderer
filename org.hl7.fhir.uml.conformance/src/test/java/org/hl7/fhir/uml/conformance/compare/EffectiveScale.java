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
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.conformance.SequenceSuite;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.sequence.SequenceParser;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.ImageNames;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.source.SourceText;

/** T1 scale declarations, with the suite's include resolver, preprocessing and image naming. */
final class EffectiveScale {
  private static final Pattern NEWPAGE = Pattern.compile("^\\s*newpage(?:\\s.*)?$", Pattern.CASE_INSENSITIVE);

  private EffectiveScale() {}

  static Map<String, LayoutUnit.Hints> read(Path source, Path root) throws IOException {
    if (source == null || !Files.isRegularFile(source)
        || Files.size(source) > DeclaredDirection.MAX_READ_BYTES) {
      return Map.of();
    }
    Path file = source.toAbsolutePath().normalize();
    Path includeRoot = root == null ? file.getParent() : root.toAbsolutePath().normalize();
    String name = includeRoot.relativize(file).toString().replace('\\', '/');
    Limits limits = Limits.defaults();
    var blocks = BlockSplitter.split(name, SourceText.decode(Files.readAllBytes(source)), limits).blocks();
    Preprocessor pre = SequenceSuite.preprocessor(name, includeRoot, limits);
    ImageNames.Counter names = new ImageNames.Counter(name);
    Map<String, LayoutUnit.Hints> result = new HashMap<>();
    for (var block : blocks) {
      ImageNames.BlockName blockName = names.next(block);
      PreprocessResult processed = pre.preprocess(block);
      if (processed.hasErrors()) {
        names.advance(blockName, 0);
        continue;
      }
      int pages = 1;
      if (block.kind().equals("uml")
          && processed.lines().stream().anyMatch(line -> NEWPAGE.matcher(line.text()).matches())) {
        pages = SequenceParser.parse(processed, limits).diagram().map(diagram -> diagram.pageCount()).orElse(1);
      }
      LayoutUnit.Hints hints = LayoutUnit.scan(
          processed.lines().stream().map(SourceLine::text).collect(Collectors.joining("\n")));
      for (int i = 0; i < pages; i++) {
        result.put(ImageNames.key(blockName.fileName(i)), hints);
      }
      names.advance(blockName, pages);
    }
    return result;
  }
}
