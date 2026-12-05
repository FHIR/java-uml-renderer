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

import org.hl7.fhir.uml.graph.clazz.ClassParseResult;
import org.hl7.fhir.uml.graph.clazz.ClassParser;
import org.hl7.fhir.uml.graph.object.ObjectParseResult;
import org.hl7.fhir.uml.graph.object.ObjectParser;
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
 * T0 agreement of the class parser with the stored oracle output: a block the oracle rendered must parse as a class
 * diagram, and a block the oracle rejected must be an error, on the same line. Only stored output is read; the oracle
 * is never run. Also counts how many of the blocks the sequence parser hands on ({@code NOT_SEQUENCE}), which is what
 * the renderer's dispatch relies on.
 */
class ClassCasesTest {

  /** Tallies of one run. */
  private static final class Tally {
    int blocks;
    int agreeOk;
    int agreeError;
    int preprocSkipped;
    int networkSkipped;
    int otherKind;
    int handedOn;
    final List<String> disagreements = new ArrayList<>();
    final List<String> lineDisagreements = new ArrayList<>();
    final List<String> notHandedOn = new ArrayList<>();

    @Override
    public String toString() {
      return blocks + " blocks: " + agreeOk + " parse as the oracle rendered, " + otherKind + " are another kind to the oracle, " + agreeError
          + " fail as the oracle failed, " + preprocSkipped + " skipped (preprocessor error), " + networkSkipped
          + " skipped (oracle needed the network), " + disagreements.size() + " disagree, " + lineDisagreements.size()
          + " fail on another line; " + handedOn + " reach the class parser, " + notHandedOn.size()
          + " not";
    }
  }

  /** The kind of diagram the oracle drew for an image ({@code data-diagram-type}), or empty. */
  private static String oracleKind(Path svgDir, String image) throws IOException {
    Path svg = svgDir.resolve(image);
    if (!Files.isRegularFile(svg)) {
      return "";
    }
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("data-diagram-type=\"([A-Z]+)\"")
        .matcher(Files.readString(svg));
    return m.find() ? m.group(1) : "";
  }

  private static void checkSource(Path source, Path root, Path svgDir, CorpusSupport.Entry e, String label, Tally t)
      throws IOException {
    String name = root.relativize(source).toString().replace('\\', '/');
    String text = SourceText.decode(Files.readAllBytes(source));
    Limits limits = Limits.defaults();
    BlockSplitter.Result split = BlockSplitter.split(name, text, limits);
    Preprocessor pre = new Preprocessor(name, new DirectoryResolver(root), limits);
    ImageNames.Counter names = new ImageNames.Counter(name);
    for (SourceBlock block : split.blocks()) {
      ImageNames.BlockName blockName = names.next(block);
      // These parser probes have no block after a multipage block.
      names.advance(blockName, 0);
      String image = blockName.fileName(0);
      String id = label + "/" + image.replaceAll("\\.svg$", "");
      boolean oracleOk = e.imageNames().contains(image);
      if (!oracleOk && e.errorMessages().stream().anyMatch(m -> m.contains("Cannot open URL"))) {
        t.networkSkipped++;
        continue;
      }
      PreprocessResult pr = pre.preprocess(block);
      if (pr.hasErrors()) {
        t.preprocSkipped++;
        continue;
      }
      t.blocks++;
      ClassParseResult r = ClassParser.parse(pr, limits);
      switch (r.outcome()) {
      case CLASS -> {
        if (oracleOk) {
          t.agreeOk++;
        } else {
          t.disagreements.add(id + ": parsed, but the oracle failed");
        }
      }
      case NOT_CLASS -> {
        String kind = oracleKind(svgDir, image);
        if (oracleOk && !kind.isEmpty() && !kind.equals("CLASS")) {
          t.otherKind++;
        } else if (oracleOk && ObjectParser.parse(pr, limits).outcome() == ObjectParseResult.Outcome.OBJECT) {
          // the oracle draws object diagrams as CLASS; here the object parser owns them
          t.agreeOk++;
        } else {
          t.disagreements.add(id + ": taken for another kind (oracle " + (oracleOk ? kind : "failed") + ")");
        }
      }
      case ERROR -> {
        Issue first = r.issues().get(0);
        if (oracleOk) {
          t.disagreements.add(id + ": " + first + " but the oracle rendered it");
        } else {
          t.agreeError++;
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
      ParseResult sr = SequenceParser.parse(pr, limits);
      // the renderer's dispatch: NOT_SEQUENCE goes to the class parser, and so does a sequence ERROR when the block
      // really has class syntax
      boolean reached = sr.outcome() == ParseResult.Outcome.NOT_SEQUENCE
          || sr.outcome() == ParseResult.Outcome.ERROR && r.outcome() == ClassParseResult.Outcome.CLASS
              && r.diagram().orElseThrow().classSyntax();
      if (reached) {
        t.handedOn++;
      } else {
        t.notHandedOn.add(id + ": sequence parser says " + sr.outcome());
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

  private static Tally runCaseFolders(Path suite) throws IOException {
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
      checkSource(source, dir, dir.resolve("official"), e, dir.getFileName().toString(), t);
    }
    return t;
  }

  @Test
  void featureProbesAgreeWithTheOracle() throws IOException {
    Path suite = TestPaths.repoRoot().resolve("testdata").resolve("features").resolve("class");
    Tally t = runCaseFolders(suite);
    System.out.println("class feature probes: " + t);
    t.disagreements.forEach(d -> System.out.println("  DISAGREE " + d));
    t.lineDisagreements.forEach(d -> System.out.println("  LINE " + d));
    t.notHandedOn.forEach(d -> System.out.println("  NOT HANDED ON " + d));
    assertTrue(t.blocks > 250, t.toString());
    assertEquals(List.of(), t.disagreements);
    assertEquals(List.of(), t.lineDisagreements);
    assertEquals(14, t.agreeError, "the probes the oracle rejects (three more: CLS-17-hide-target-errors)");
    assertEquals(1, t.otherKind, "CLS-19/v is a description diagram to the oracle");
  }

  /**
   * Every corpus block, by the diagram kind the oracle drew (the {@code data-diagram-type} of its SVG): the class parser
   * must accept what the oracle drew as a class diagram and must not accept what it drew as another kind, except
   * description diagrams that use class syntax (listed below).
   */
  @Test
  void otherFamiliesAreNotTakenForClass() throws IOException {
    Optional<Path> corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "corpus not fetched");
    Path src = corpus.get().resolve("src");
    Path official = corpus.get().resolve("official");
    Limits limits = Limits.defaults();
    java.util.Map<String, int[]> counts = new java.util.TreeMap<>();
    List<String> wrong = new ArrayList<>();
    for (CorpusSupport.Entry e : CorpusSupport.entries(corpus.get())) {
      if (!"ok".equals(e.status())) {
        continue;
      }
      Path root = includeRoot(src, e.source());
      String name = root.relativize(e.source()).toString().replace('\\', '/');
      String text = SourceText.decode(Files.readAllBytes(e.source()));
      BlockSplitter.Result split = BlockSplitter.split(name, text, limits);
      Preprocessor pre = new Preprocessor(name, new DirectoryResolver(root), limits);
      ImageNames.Counter names = new ImageNames.Counter(name);
      for (SourceBlock block : split.blocks()) {
        ImageNames.BlockName blockName = names.next(block);
        // These parser probes have no block after a multipage block.
        names.advance(blockName, 0);
        String image = blockName.fileName(0);
        if (!e.imageNames().contains(image)) {
          continue;
        }
        Path svg = official.resolve(e.relative()).resolve(image);
        if (!Files.isRegularFile(svg)) {
          continue;
        }
        java.util.regex.Matcher tm = java.util.regex.Pattern.compile("data-diagram-type=\"([A-Z]+)\"")
            .matcher(Files.readString(svg));
        String kind = tm.find() ? tm.group(1) : "?";
        if (!block.kind().equals("uml")) {
          continue;
        }
        PreprocessResult pr = pre.preprocess(block);
        if (pr.hasErrors()) {
          continue;
        }
        ParseResult sq = SequenceParser.parse(pr, limits);
        if (sq.outcome() == ParseResult.Outcome.SEQUENCE) {
          continue; // the dispatch never reaches the class parser
        }
        ClassParseResult r = ClassParser.parse(pr, limits);
        int[] c = counts.computeIfAbsent(kind + " -> " + r.outcome(), k -> new int[1]);
        c[0]++;
        boolean classKind = kind.equals("CLASS");
        if (classKind != (r.outcome() == ClassParseResult.Outcome.CLASS) && !(classKind
            && r.outcome() == ClassParseResult.Outcome.NOT_CLASS)) {
          wrong.add(e.relative() + "/" + image + ": oracle " + kind + ", class parser " + r.outcome());
        }
      }
    }
    counts.forEach((k, v) -> System.out.println("  " + k + ": " + v[0]));
    wrong.forEach(w -> System.out.println("  WRONG " + w));
    assertEquals(List.of(), wrong);
  }

  /** Corpus files the manifest classifies as class diagrams. */
  @Test
  void corpusClassFilesAgreeWithTheOracle() throws IOException {
    Optional<Path> corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "corpus not fetched");
    Path src = corpus.get().resolve("src");
    Set<String> cls = new HashSet<>();
    for (String line : Files.readAllLines(TestPaths.repoRoot().resolve("testdata/corpus/manifest.csv"))) {
      String[] c = line.split(",", -1);
      if (c.length > 12 && c[12].equals("class")) {
        cls.add(c[1] + "/" + c[4]);
      }
    }
    Tally t = new Tally();
    int files = 0;
    for (CorpusSupport.Entry e : CorpusSupport.entries(corpus.get())) {
      if (!cls.contains(e.relative()) || !List.of("ok", "error").contains(e.status())) {
        continue;
      }
      files++;
      checkSource(e.source(), includeRoot(src, e.source()), corpus.get().resolve("official").resolve(e.relative()), e,
          e.relative(), t);
    }
    System.out.println("corpus class files: " + files + " files, " + t);
    t.disagreements.forEach(d -> System.out.println("  DISAGREE " + d));
    t.lineDisagreements.forEach(d -> System.out.println("  LINE " + d));
    t.notHandedOn.forEach(d -> System.out.println("  NOT HANDED ON " + d));
    assertEquals(List.of(), t.lineDisagreements);
    assertTrue(files > 340, "only " + files + " class files");
    assertEquals(List.of(), t.disagreements);
  }
}
