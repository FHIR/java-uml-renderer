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
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.ImageNames;
import org.hl7.fhir.uml.source.SourceBlock;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.source.SourceText;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Runs every case under {@code testdata/features/source} and {@code testdata/features/preproc}. A case folder holds
 * {@code case.puml}, read byte-exact, and hand-written expectations (no oracle is involved; these stages are about
 * what the source says, not how it is drawn). Includes resolve inside the case folder.
 *
 * <p>
 * {@code expected.txt} describes the source stage, one item per line:
 *
 * <pre>
 * block KIND START-END IMAGE     a complete block, the lines of its markers, and the name of its (first) image
 * issue SEVERITY FILE:LINE | MESSAGE
 * </pre>
 *
 * {@code expected-preproc.txt} (optional) describes the preprocessing stage: for each block, the same
 * {@code block} line, then
 *
 * <pre>
 * out FILE:LINE | TEXT           an expanded line and where it came from (included files are named relative to the case)
 * pragma NAME=VALUE              a !pragma setting, sorted by name
 * issue SEVERITY FILE:LINE | MESSAGE
 * </pre>
 *
 * {@code expected-lines.txt} (optional) is the expansion without origins: the text of every expanded line with leading
 * white space removed, one per line, for the blocks of the case in order (a library's expansion, checked against the
 * oracle's rendering, is recorded this way).
 *
 * Lines that start with {@code #} and blank lines are ignored; trailing white space is not significant.
 */
class FeatureCaseTest {

  private static final List<String> SUITES = List.of("source", "preproc");

  @TestFactory
  Stream<DynamicTest> cases() throws IOException {
    Path features = TestPaths.repoRoot().resolve("testdata").resolve("features");
    List<Path> dirs = new ArrayList<>();
    for (String suite : SUITES) {
      Path suiteDir = features.resolve(suite);
      if (!Files.isDirectory(suiteDir)) {
        continue;
      }
      try (Stream<Path> s = Files.list(suiteDir)) {
        s.filter(d -> Files.isRegularFile(d.resolve("case.puml"))).sorted().forEach(dirs::add);
      }
    }
    assertFalse(dirs.isEmpty(), "no cases found under " + features);
    return dirs.stream().map(d -> DynamicTest.dynamicTest(d.getParent().getFileName() + "/" + d.getFileName(),
        () -> check(d)));
  }

  private static void check(Path dir) throws IOException {
    Path expected = dir.resolve("expected.txt");
    if (Files.exists(expected)) {
      assertEquals(normalise(Files.readAllLines(expected)), normalise(describeSource(dir)),
          "source stage of " + dir.getFileName());
    }
    Path pre = dir.resolve("expected-preproc.txt");
    if (Files.exists(pre)) {
      assertEquals(normalise(Files.readAllLines(pre)), normalise(describePreproc(dir)),
          "preprocessing of " + dir.getFileName());
    }
    Path lines = dir.resolve("expected-lines.txt");
    if (Files.exists(lines)) {
      assertEquals(normalise(Files.readAllLines(lines)), expandedTexts(dir), "expanded lines of " + dir.getFileName());
    }
  }

  /** The text of every expanded line of the case, without origins, leading white space or blank lines. */
  static List<String> expandedTexts(Path dir) throws IOException {
    List<String> out = new ArrayList<>();
    for (String l : describePreproc(dir)) {
      if (l.startsWith("out ")) {
        out.add(l.substring(l.indexOf(" | ") + 3).strip());
      } else if (l.startsWith("issue ")) {
        out.add(l);
      }
    }
    return normalise(out);
  }

  /** What preprocessing makes of every block of the case, in order. */
  static List<String> describePreproc(Path dir) throws IOException {
    String text = SourceText.decode(Files.readAllBytes(dir.resolve(FILE)));
    Limits limits = Limits.defaults();
    BlockSplitter.Result split = BlockSplitter.split(FILE, text, limits);
    ImageNames.Counter names = new ImageNames.Counter(FILE);
    Preprocessor pre = new Preprocessor(FILE, new DirectoryResolver(dir), limits);
    List<String> out = new ArrayList<>();
    for (SourceBlock block : split.blocks()) {
      ImageNames.BlockName blockName = names.next(block);
      // These stage fixtures have no block after a multipage block.
      names.advance(blockName, 0);
      out.add(blockHeader(block, blockName));
      PreprocessResult r = pre.preprocess(block);
      for (SourceLine l : r.lines()) {
        out.add("out " + l.file() + ":" + l.line() + " | " + l.text());
      }
      new TreeMap<>(r.pragmas()).forEach((k, v) -> out.add("pragma " + k + "=" + v));
      r.issues().forEach(i -> out.add(issue(i)));
    }
    return out;
  }

  static List<String> normalise(List<String> lines) {
    return lines.stream().map(String::stripTrailing).filter(l -> !l.isEmpty() && !l.startsWith("#"))
        .collect(Collectors.toList());
  }

  static final String FILE = "case.puml";

  static String blockHeader(SourceBlock b, ImageNames.BlockName n) {
    return "block " + b.kind() + " " + b.startLine() + "-" + b.endLine() + " " + n.fileName(0);
  }

  /** What the source stage makes of the case. */
  static List<String> describeSource(Path dir) throws IOException {
    String text = SourceText.decode(Files.readAllBytes(dir.resolve(FILE)));
    List<String> out = new ArrayList<>();
    BlockSplitter.Result split = BlockSplitter.split(FILE, text, Limits.defaults());
    split.issues().forEach(i -> out.add(issue(i)));
    ImageNames.Counter names = new ImageNames.Counter(FILE);
    for (SourceBlock block : split.blocks()) {
      ImageNames.BlockName blockName = names.next(block);
      // These stage fixtures have no block after a multipage block.
      names.advance(blockName, 0);
      out.add(blockHeader(block, blockName));
    }
    return out;
  }

  static String issue(Issue i) {
    return "issue " + i.severity().name().toLowerCase(java.util.Locale.ROOT) + " " + i.file() + ":" + i.line() + " | " + i.message();
  }
}
