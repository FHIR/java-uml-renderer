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
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.sequence.ParseResult;
import org.hl7.fhir.uml.sequence.SequenceParser;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.ImageNames;
import org.hl7.fhir.uml.source.SourceBlock;
import org.hl7.fhir.uml.source.SourceText;
import org.junit.jupiter.api.Test;

/**
 * T0 agreement of the sequence parser with the stored oracle output: a block the oracle rendered must parse (as a
 * sequence diagram, or be recognised as another kind where the oracle drew another kind), and a block the oracle
 * rejected must be an error, on the same line. Only stored output is read; the oracle is never run.
 */
class SequenceCasesTest {

  /** Blocks the oracle draws as another diagram kind, which the parser must report as NOT_SEQUENCE. */
  private static final Set<String> FOREIGN = Set.of("SEQ-04-implicit-participants/d-with-colon-names",
      "SEQ-04-implicit-participants/h-hyphen-names", "SEQ-04-implicit-participants/r-hyphen-only",
      "SEQ-06-participant-multiline-body/d-kind-body",
      "SEQ-11-arrow-colour-style/c-dashed-dotted-undeclared-is-class",
      "SEQ-11-arrow-colour-style/e-thickness-undeclared-is-class", "SEQ-25-delays/k-delay-only");

  /** Tallies of one run. */
  private static final class Tally {
    int blocks;
    int agreeOk;
    int agreeError;
    int foreign;
    int preprocSkipped;
    int themeSkipped;
    final List<String> disagreements = new ArrayList<>();
    final List<String> lineDisagreements = new ArrayList<>();
    final List<String> foreignIds = new ArrayList<>();

    @Override
    public String toString() {
      return blocks + " blocks: " + agreeOk + " parse as the oracle rendered, " + agreeError
          + " fail as the oracle failed, " + foreign + " recognised as another kind, " + preprocSkipped
          + " skipped (preprocessor error), " + themeSkipped + " skipped (oracle could not load a theme), " + disagreements.size() + " disagree, " + lineDisagreements.size()
          + " fail on another line";
    }
  }

  private static void checkSource(Path source, Path root, CorpusSupport.Entry e, String label, Tally t,
      Set<String> foreignOk) throws IOException {
    String name = root.relativize(source).toString().replace('\\', '/');
    String text = SourceText.decode(Files.readAllBytes(source));
    Limits limits = Limits.defaults();
    BlockSplitter.Result split = BlockSplitter.split(name, text, limits);
    Preprocessor pre = new Preprocessor(name, new DirectoryResolver(root), limits);
    ImageNames.Counter names = new ImageNames.Counter(name);
    for (SourceBlock block : split.blocks()) {
      ImageNames.BlockName blockName = names.next(block);
      String image = blockName.fileName(0);
      String id = label + "/" + image.replaceAll("\\.svg$", "");
      boolean oracleOk = e.imageNames().contains(image);
      if (!oracleOk && e.errorMessages().stream().anyMatch(m -> m.contains("Cannot load theme"))) {
        // themes are resolved by the style stage, not here
        names.advance(blockName, 0);
        t.themeSkipped++;
        continue;
      }
      PreprocessResult pr = pre.preprocess(block);
      if (pr.hasErrors()) {
        names.advance(blockName, 0);
        t.preprocSkipped++;
        continue;
      }
      t.blocks++;
      ParseResult r = SequenceParser.parse(pr, limits);
      names.advance(blockName, r.diagram().map(d -> d.pageCount()).orElse(0));
      switch (r.outcome()) {
      case SEQUENCE -> {
        if (oracleOk) {
          t.agreeOk++;
        } else {
          t.disagreements.add(id + ": parsed, but the oracle failed");
        }
      }
      case NOT_SEQUENCE -> {
        if (oracleOk) {
          t.foreign++;
          t.foreignIds.add(id);
          if (foreignOk != null && !foreignOk.contains(id)) {
            t.disagreements.add(id + ": taken for another kind, expected a sequence diagram");
          }
        } else {
          t.disagreements.add(id + ": taken for another kind, but the oracle failed");
        }
      }
      case ERROR -> {
        if (oracleOk) {
          t.disagreements.add(id + ": " + r.issues().get(0) + " but the oracle rendered it");
        } else {
          t.agreeError++;
          Issue first = r.issues().get(0);
          List<Integer> want = new ArrayList<>();
          for (int l : e.errorLines()) {
            if (l >= block.startLine() && l <= block.endLine()) {
              want.add(l);
            }
          }
          if (!want.isEmpty() && !want.contains(first.line())) {
            t.lineDisagreements.add(id + ": error at line " + first.line() + " (" + first.message() + "), oracle "
                + want);
          }
        }
      }
      default -> throw new IllegalStateException();
      }
    }
  }

  private static Path includeRoot(Path src, Path source) {
    Path rel = src.relativize(source);
    for (Path p = source.getParent(); p != null && p.startsWith(src); p = p.getParent()) {
      if (p.getFileName().toString().equals("images-source")) {
        return p;
      }
    }
    return src.resolve(rel.subpath(0, Math.min(2, rel.getNameCount() - 1)));
  }

  private static Tally runCaseFolders(Path suite, Set<String> foreignOk) throws IOException {
    Tally t = new Tally();
    List<Path> dirs;
    try (Stream<Path> s = Files.walk(suite)) {
      dirs = s.filter(p -> Files.isRegularFile(p.resolve("case.puml"))
          && Files.isRegularFile(p.resolve("official").resolve("oracle.json"))).sorted().toList();
    }
    for (Path dir : dirs) {
      Path source = dir.resolve("case.puml");
      CorpusSupport.Entry e = CorpusSupport.read(source, dir.getFileName().toString(),
          dir.resolve("official").resolve("oracle.json"));
      checkSource(source, dir, e, dir.getFileName().toString(), t, foreignOk);
    }
    return t;
  }

  @Test
  void featureProbesAgreeWithTheOracle() throws IOException {
    Path suite = TestPaths.repoRoot().resolve("testdata").resolve("features").resolve("sequence");
    Tally t = runCaseFolders(suite, FOREIGN);
    System.out.println("sequence feature probes: " + t);
    assertTrue(t.blocks > 300, t.toString());
    assertEquals(List.of(), t.disagreements);
    assertEquals(List.of(), t.lineDisagreements);
    assertEquals(FOREIGN.size(), t.foreign);
  }

  @Test
  void publisherCasesParse() throws IOException {
    Path suite = TestPaths.repoRoot().resolve("testdata").resolve("publisher");
    Tally t = runCaseFolders(suite, Set.of());
    System.out.println("publisher cases: " + t);
    assertTrue(t.blocks >= 10, t.toString());
    assertEquals(List.of(), t.disagreements);
    assertEquals(0, t.foreign);
  }

  /** Corpus files the manifest classifies as sequence diagrams. */
  @Test
  void corpusSequenceFilesAgreeWithTheOracle() throws IOException {
    Optional<Path> corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "corpus not fetched");
    Path src = corpus.get().resolve("src");
    Set<String> seq = new HashSet<>();
    for (String line : Files.readAllLines(TestPaths.repoRoot().resolve("testdata/corpus/manifest.csv"))) {
      String[] c = line.split(",", -1);
      if (c.length > 12 && c[12].equals("seq")) {
        seq.add(c[1] + "/" + c[4]);
      }
    }
    Tally t = new Tally();
    int files = 0;
    for (CorpusSupport.Entry e : CorpusSupport.entries(corpus.get())) {
      if (!seq.contains(e.relative()) || !List.of("ok", "error").contains(e.status())) {
        continue;
      }
      files++;
      checkSource(e.source(), includeRoot(src, e.source()), e, e.relative(), t, null);
    }
    System.out.println("corpus sequence files: " + files + " files, " + t);
    t.disagreements.forEach(d -> System.out.println("  DISAGREE " + d));
    t.lineDisagreements.forEach(d -> System.out.println("  LINE " + d));
    t.foreignIds.forEach(d -> System.out.println("  FOREIGN " + d));
    assertEquals(List.of(), t.lineDisagreements);
    assertTrue(files > 700, "only " + files + " sequence files");
    assertEquals(List.of(), t.disagreements);
  }
}
