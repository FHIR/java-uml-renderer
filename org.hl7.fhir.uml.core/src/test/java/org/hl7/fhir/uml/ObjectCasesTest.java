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
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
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
 * T0 agreement of the object parser with the stored oracle output (decision 1000). The renderer's order is replayed:
 * a block the sequence parser or the class parser claims never reaches the object parser. Only stored output is read;
 * the oracle is never run.
 */
class ObjectCasesTest {

  /** Tallies of one run. */
  private static final class Tally {
    int blocks;
    int object;
    int classParser;
    int agreeError;
    int skipped;
    final List<String> disagreements = new ArrayList<>();
    final List<String> lineDisagreements = new ArrayList<>();

    @Override
    public String toString() {
      return blocks + " blocks: " + object + " object, " + classParser + " claimed first by the class parser, "
          + agreeError + " fail as the oracle failed, " + skipped + " skipped, " + disagreements.size() + " disagree, "
          + lineDisagreements.size() + " fail on another line";
    }
  }

  private static void checkSource(Path source, Path root, CorpusSupport.Entry e, String label, Tally t,
      boolean expectObject) throws IOException {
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
        t.skipped++;
        continue;
      }
      PreprocessResult pr = pre.preprocess(block);
      if (pr.hasErrors()) {
        t.skipped++;
        continue;
      }
      t.blocks++;
      ObjectParseResult r = ObjectParser.parse(pr, limits);
      ClassParseResult c = ClassParser.parse(pr, limits);
      switch (r.outcome()) {
      case OBJECT -> {
        if (oracleOk && c.outcome() == ClassParseResult.Outcome.NOT_CLASS) {
          t.object++;
        } else {
          t.disagreements.add(id + ": parsed as an object diagram, oracle " + (oracleOk ? "drew it" : "failed")
              + ", class parser " + c.outcome());
        }
      }
      case NOT_OBJECT -> {
        if (oracleOk && c.outcome() == ClassParseResult.Outcome.CLASS) {
          t.classParser++;
        } else if (expectObject || c.outcome() != ClassParseResult.Outcome.NOT_CLASS) {
          t.disagreements.add(id + ": not an object diagram (class parser " + c.outcome() + ")");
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

  @Test
  void featureProbesAgreeWithTheOracle() throws IOException {
    Path suite = TestPaths.repoRoot().resolve("testdata").resolve("features").resolve("object");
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
      checkSource(source, dir, e, dir.getFileName().toString(), t, false);
    }
    System.out.println("object feature probes: " + t);
    t.disagreements.forEach(d -> System.out.println("  DISAGREE " + d));
    t.lineDisagreements.forEach(d -> System.out.println("  LINE " + d));
    assertEquals(List.of(), t.disagreements);
    assertEquals(List.of(), t.lineDisagreements);
    assertTrue(t.blocks > 90, t.toString());
  }

  /** Corpus files the manifest classifies as object diagrams. */
  @Test
  void corpusObjectFilesAgreeWithTheOracle() throws IOException {
    Optional<Path> corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "corpus not fetched");
    Path src = corpus.get().resolve("src");
    Set<String> obj = new HashSet<>();
    for (String line : Files.readAllLines(TestPaths.repoRoot().resolve("testdata/corpus/manifest.csv"))) {
      String[] c = line.split(",", -1);
      if (c.length > 12 && c[12].equals("object")) {
        obj.add(c[1] + "/" + c[4]);
      }
    }
    Tally t = new Tally();
    int files = 0;
    for (CorpusSupport.Entry e : CorpusSupport.entries(corpus.get())) {
      if (!obj.contains(e.relative()) || !List.of("ok", "error").contains(e.status())) {
        continue;
      }
      files++;
      checkSource(e.source(), includeRoot(src, e.source()), e, e.relative(), t, true);
    }
    System.out.println("corpus object files: " + files + " files, " + t);
    t.disagreements.forEach(d -> System.out.println("  DISAGREE " + d));
    t.lineDisagreements.forEach(d -> System.out.println("  LINE " + d));
    assertEquals(List.of(), t.lineDisagreements);
    assertTrue(files > 70, "only " + files + " object files");
    assertEquals(List.of(), t.disagreements);
  }

  /**
   * Every corpus block the oracle drew that the sequence and class parsers leave: the object parser must claim only
   * blocks the oracle drew as a class diagram (it labels object diagrams so) and none of another kind. The manifest
   * types a few object diagrams as use case or component (they use {@code allowmixing}); they are counted apart.
   */
  @Test
  void otherFamiliesAreNotTakenForObjects() throws IOException {
    Optional<Path> corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "corpus not fetched");
    Path src = corpus.get().resolve("src");
    Set<String> obj = new HashSet<>();
    for (String line : Files.readAllLines(TestPaths.repoRoot().resolve("testdata/corpus/manifest.csv"))) {
      String[] c = line.split(",", -1);
      if (c.length > 12 && c[12].equals("object")) {
        obj.add(c[1] + "/" + c[4]);
      }
    }
    Limits limits = Limits.defaults();
    Map<String, int[]> counts = new TreeMap<>();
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
        if (!e.imageNames().contains(image) || !block.kind().equals("uml")) {
          continue;
        }
        PreprocessResult pr = pre.preprocess(block);
        if (pr.hasErrors()) {
          continue;
        }
        if (SequenceParser.parse(pr, limits).outcome() == ParseResult.Outcome.SEQUENCE
            || ClassParser.parse(pr, limits).outcome() == ClassParseResult.Outcome.CLASS) {
          continue;
        }
        ObjectParseResult r = ObjectParser.parse(pr, limits);
        boolean isObjectFile = obj.contains(e.relative());
        Path svg = corpus.get().resolve("official").resolve(e.relative()).resolve(image);
        java.util.regex.Matcher km = java.util.regex.Pattern.compile("data-diagram-type=\"([A-Z]+)\"")
            .matcher(Files.isRegularFile(svg) ? Files.readString(svg) : "");
        String kind = km.find() ? km.group(1) : "?";
        counts.computeIfAbsent((isObjectFile ? "object file" : "other file, oracle " + kind) + " -> " + r.outcome(),
            k -> new int[1])[0]++;
        if (r.outcome() == ObjectParseResult.Outcome.OBJECT && !isObjectFile && !kind.equals("CLASS")) {
          wrong.add(e.relative() + "/" + image + ": taken for an object diagram, oracle " + kind);
        }
      }
    }
    counts.forEach((k, v) -> System.out.println("  " + k + ": " + v[0]));
    wrong.forEach(w -> System.out.println("  WRONG " + w));
    assertEquals(List.of(), wrong);
  }

  /**
   * The manifest's object files the oracle produced no image for (a file extension the runner skipped, or no diagram in
   * the file): there is nothing to compare with, but the parser must still read them as object diagrams.
   */
  @Test
  void objectFilesWithoutOracleOutputStillParse() throws IOException {
    Optional<Path> corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "corpus not fetched");
    Path src = corpus.get().resolve("src");
    List<String> bad = new ArrayList<>();
    int parsed = 0;
    for (String line : Files.readAllLines(TestPaths.repoRoot().resolve("testdata/corpus/manifest.csv"))) {
      String[] c = line.split(",", -1);
      if (c.length <= 12 || !c[12].equals("object")) {
        continue;
      }
      String rel = c[1] + "/" + c[4];
      Path oracle = corpus.get().resolve("official").resolve(rel).resolve("oracle.json");
      Path source = src.resolve(rel);
      if (!Files.isRegularFile(source) || Files.isRegularFile(oracle)
          && CorpusSupport.read(source, rel, oracle).status().equals("ok")) {
        continue;
      }
      Path root = includeRoot(src, source);
      String name = root.relativize(source).toString().replace('\\', '/');
      Limits limits = Limits.defaults();
      BlockSplitter.Result split = BlockSplitter.split(name, SourceText.decode(Files.readAllBytes(source)), limits);
      Preprocessor pre = new Preprocessor(name, new DirectoryResolver(root), limits);
      for (SourceBlock block : split.blocks()) {
        PreprocessResult pr = pre.preprocess(block);
        if (pr.hasErrors()) {
          continue;
        }
        parsed++;
        ObjectParseResult r = ObjectParser.parse(pr, limits);
        if (r.outcome() != ObjectParseResult.Outcome.OBJECT) {
          bad.add(rel + ": " + r.outcome() + " " + r.issues());
        }
      }
    }
    System.out.println("object files without oracle output: " + parsed + " blocks, " + bad.size() + " not read");
    bad.forEach(b -> System.out.println("  NOT OBJECT " + b));
    assertEquals(List.of(), bad);
  }
}
