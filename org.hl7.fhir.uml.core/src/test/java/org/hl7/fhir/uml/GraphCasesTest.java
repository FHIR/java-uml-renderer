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
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.hl7.fhir.uml.activity.ActivityParser;
import org.hl7.fhir.uml.graph.clazz.ClassParseResult;
import org.hl7.fhir.uml.graph.clazz.ClassParser;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityParseResult;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityParser;
import org.hl7.fhir.uml.graph.state.StateParseResult;
import org.hl7.fhir.uml.graph.state.StateParser;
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
 * T0 agreement of the state and legacy-activity parsers with the stored oracle output (decisions 0900 and 0901): a
 * block the oracle rendered as that kind must parse, a block it rejected must be an error on the same line, and every
 * block must be claimed by exactly one family, following the renderer's order. Only stored output is read; the
 * oracle is never run.
 */
class GraphCasesTest {

  private static final Pattern KIND = Pattern.compile("data-diagram-type=\"([A-Z]+)\"");

  /** The family that claims a block, in the renderer's order. */
  private static String claimedBy(PreprocessResult pr, Limits limits) {
    ActivityParser.Result a = ActivityParser.parse(pr, limits);
    if (a.outcome() != ActivityParser.Outcome.NOT_ACTIVITY) {
      return a.diagram().isPresent() && !a.diagram().get().legacy().isEmpty() ? "PLACEHOLDER" : "ACTIVITY";
    }
    ParseResult sq = SequenceParser.parse(pr, limits);
    if (sq.outcome() == ParseResult.Outcome.SEQUENCE) {
      return "SEQUENCE";
    }
    ClassParseResult c = ClassParser.parse(pr, limits);
    boolean classOk = c.outcome() == ClassParseResult.Outcome.CLASS
        && (sq.outcome() == ParseResult.Outcome.NOT_SEQUENCE || c.diagram().orElseThrow().classSyntax());
    if (c.outcome() == ClassParseResult.Outcome.ERROR || classOk) {
      return "CLASS";
    }
    if (StateParser.parse(pr, limits).outcome() != StateParseResult.Outcome.NOT_STATE) {
      return "STATE";
    }
    if (OldActivityParser.parse(pr, limits).outcome() != OldActivityParseResult.Outcome.NOT_OLD_ACTIVITY) {
      return "OLD_ACTIVITY";
    }
    return "NONE";
  }

  /** True when the claiming family is the one under test. */
  private static boolean mine(String claim, String want) {
    return want.equals("STATE") ? claim.equals("STATE") : claim.equals("OLD_ACTIVITY") || claim.equals("PLACEHOLDER");
  }

  private static String oracleKind(Path svg) throws IOException {
    if (!Files.isRegularFile(svg)) {
      return "";
    }
    Matcher m = KIND.matcher(Files.readString(svg));
    return m.find() ? m.group(1) : "";
  }

  /** Tallies of one run. */
  private static final class Tally {
    int blocks;
    int agreeOk;
    int agreeError;
    final List<String> disagreements = new ArrayList<>();
    final Map<String, Integer> claims = new TreeMap<>();

    @Override
    public String toString() {
      return blocks + " blocks: " + agreeOk + " parse as the oracle rendered, " + agreeError
          + " fail as the oracle failed on the same line, " + disagreements.size() + " disagree; claims " + claims;
    }
  }

  private interface Family {
    /** The outcome name for a block: PARSED, OTHER or ERROR with the line. */
    Verdict parse(PreprocessResult pr, Limits limits);
  }

  private record Verdict(String kind, int line, String message) {
    static final Verdict PARSED = new Verdict("PARSED", 0, "");
    static final Verdict OTHER = new Verdict("OTHER", 0, "");
  }

  private static Verdict state(PreprocessResult pr, Limits limits) {
    StateParseResult r = StateParser.parse(pr, limits);
    return switch (r.outcome()) {
      case STATE -> Verdict.PARSED;
      case NOT_STATE -> Verdict.OTHER;
      case ERROR -> new Verdict("ERROR", r.issues().get(0).line(), r.issues().get(0).message());
    };
  }

  private static Verdict old(PreprocessResult pr, Limits limits) {
    OldActivityParseResult r = OldActivityParser.parse(pr, limits);
    return switch (r.outcome()) {
      case OLD_ACTIVITY -> Verdict.PARSED;
      case NOT_OLD_ACTIVITY -> Verdict.OTHER;
      case ERROR -> new Verdict("ERROR", r.issues().get(0).line(), r.issues().get(0).message());
    };
  }

  /** Every block of one source, against the oracle's result for it; {@code want} is the oracle kind of the family. */
  private static void check(Path source, Path root, Path svgDir, CorpusSupport.Entry e, String label, String want,
      Family family, Tally t, boolean legacyOnly) throws IOException {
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
        continue;
      }
      PreprocessResult pr = pre.preprocess(block);
      if (pr.hasErrors()) {
        continue;
      }
      String kind = oracleOk ? oracleKind(svgDir.resolve(image)) : "";
      if (legacyOnly && oracleOk) {
        ActivityParser.Result a = ActivityParser.parse(pr, limits);
        boolean newSyntax = a.outcome() == ActivityParser.Outcome.ACTIVITY && a.diagram().orElseThrow().legacy()
            .isEmpty();
        if (newSyntax) {
          continue;
        }
      }
      t.blocks++;
      String claim = claimedBy(pr, limits);
      t.claims.merge((oracleOk ? kind : "ERROR") + " -> " + claim, 1, Integer::sum);
      Verdict v = family.parse(pr, limits);
      if (oracleOk && kind.equals(want)) {
        if (v.kind().equals("PARSED")) {
          t.agreeOk++;
        } else {
          t.disagreements.add(id + ": oracle drew " + want + ", parser says " + v.kind() + " " + v.message()
              + (v.line() > 0 ? " at line " + v.line() : ""));
        }
        if (!mine(claim, want)) {
          t.disagreements.add(id + ": claimed by " + claim);
        }
      } else if (oracleOk) {
        // another kind: this family must not take it unless an earlier family does
        if (mine(claim, want)) {
          t.disagreements.add(id + ": oracle drew " + kind + ", but this family claims it");
        }
      } else {
        // the oracle failed: when this family claims the block it must fail on the same line
        if (!mine(claim, want)) {
          continue;
        }
        if (v.kind().equals("ERROR")) {
          List<Integer> wantLines = new ArrayList<>();
          for (int l : e.errorLines()) {
            if (l >= block.startLine() && l <= block.endLine()) {
              wantLines.add(l);
            }
          }
          if (!wantLines.isEmpty() && !wantLines.contains(v.line())) {
            t.disagreements.add(id + ": error at line " + v.line() + " (" + v.message() + "), oracle " + wantLines);
          } else {
            t.agreeError++;
          }
        } else {
          t.disagreements.add(id + ": parsed, but the oracle failed");
        }
      }
    }
  }

  private static Tally probes(String suite, String want, Family family) throws IOException {
    Path dirRoot = TestPaths.repoRoot().resolve("testdata").resolve("features").resolve(suite);
    Tally t = new Tally();
    List<Path> dirs;
    try (Stream<Path> s = Files.walk(dirRoot)) {
      dirs = s.filter(p -> Files.isRegularFile(p.resolve("case.puml"))
          && Files.isRegularFile(p.resolve("official").resolve("oracle.json"))).sorted().toList();
    }
    for (Path dir : dirs) {
      Path source = dir.resolve("case.puml");
      CorpusSupport.Entry e = CorpusSupport.read(source, dir.getFileName().toString(),
          dir.resolve("official").resolve("oracle.json"));
      check(source, dir, dir.resolve("official"), e, dir.getFileName().toString(), want, family, t, false);
    }
    return t;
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

  private static Tally corpus(Path corpus, String want, Family family, boolean legacyOnly) throws IOException {
    Path src = corpus.resolve("src");
    Tally t = new Tally();
    for (CorpusSupport.Entry e : CorpusSupport.entries(corpus)) {
      if (!List.of("ok", "error").contains(e.status())) {
        continue;
      }
      check(e.source(), includeRoot(src, e.source()), corpus.resolve("official").resolve(e.relative()), e,
          e.relative(), want, family, t, legacyOnly);
    }
    return t;
  }

  @Test
  void stateProbesAgreeWithTheOracle() throws IOException {
    Tally t = probes("state", "STATE", GraphCasesTest::state);
    System.out.println("state probes: " + t);
    t.disagreements.forEach(d -> System.out.println("  DISAGREE " + d));
    assertEquals(List.of(), t.disagreements);
    assertTrue(t.agreeOk >= 95, t.toString());
    assertEquals(6, t.agreeError, "the probes the oracle rejects");
  }

  @Test
  void legacyActivityProbesAgreeWithTheOracle() throws IOException {
    Tally t = probes("activity-legacy", "ACTIVITY", GraphCasesTest::old);
    System.out.println("legacy activity probes: " + t);
    t.disagreements.forEach(d -> System.out.println("  DISAGREE " + d));
    assertEquals(List.of(), t.disagreements);
    assertTrue(t.agreeOk >= 40, t.toString());
    assertEquals(1, t.agreeError, "the probe the oracle rejects");
  }

  @Test
  void corpusStateFilesAgreeWithTheOracle() throws IOException {
    Optional<Path> corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "corpus not fetched");
    Tally t = corpus(corpus.get(), "STATE", GraphCasesTest::state, false);
    System.out.println("corpus, state: " + t);
    t.disagreements.forEach(d -> System.out.println("  DISAGREE " + d));
    assertEquals(List.of(), t.disagreements);
    assertTrue(t.agreeOk >= 15, t.toString());
  }

  @Test
  void corpusLegacyActivityFilesAgreeWithTheOracle() throws IOException {
    Optional<Path> corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "corpus not fetched");
    Tally t = corpus(corpus.get(), "ACTIVITY", GraphCasesTest::old, true);
    System.out.println("corpus, legacy activity: " + t);
    t.disagreements.forEach(d -> System.out.println("  DISAGREE " + d));
    assertEquals(List.of(), t.disagreements);
    assertTrue(t.agreeOk >= 10, t.toString());
  }
}
