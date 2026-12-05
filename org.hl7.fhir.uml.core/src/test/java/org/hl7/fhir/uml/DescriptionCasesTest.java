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
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.hl7.fhir.uml.activity.ActivityParser;
import org.hl7.fhir.uml.graph.clazz.ClassParseResult;
import org.hl7.fhir.uml.graph.clazz.ClassParser;
import org.hl7.fhir.uml.graph.description.DescriptionParseResult;
import org.hl7.fhir.uml.graph.description.DescriptionParser;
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
 * T0 agreement of the description parser with the stored oracle output (decision 0800). The oracle is never run. Every
 * block goes through the renderer's dispatch order (activity, sequence, class, description); the test records who
 * claims it and compares with the diagram kind the oracle drew (its {@code data-diagram-type}) or the error it gave.
 */
class DescriptionCasesTest {

  /** Blocks whose oracle result is a quirk we do not reproduce; each is explained in decision 0800. */
  static final Map<String, String> KNOWN_QUIRKS = Map.of(
      "CMP-02-rectangle/h-colon-description-error",
      "the oracle draws an ACTIVITY-typed image with an error banner (\"Missing '{'\") for rectangle C : text",
      "HL7/us-safr/archive/images-source/usfr-2.plantuml/usfr-2",
      "the oracle accepts the first one-line package { node ... } and fails on the second (line 9); not understood",
      "IHE/RO.SMRT/input/images-source/ActorsAndTransactions.plantuml/ActorsAndTransactions",
      "the oracle fails to load a theme from ./themes (a runner artefact, not a diagram error)");

  private static final Pattern KIND = Pattern.compile("data-diagram-type=\"([A-Z]+)\"");

  /** Who claims a block, in the renderer's order. */
  record Claim(String who, DescriptionParseResult description, Issue first) {
  }

  static Claim claim(PreprocessResult pr, Limits limits) {
    if (ActivityParser.parse(pr, limits).outcome() != ActivityParser.Outcome.NOT_ACTIVITY) {
      return new Claim("ACTIVITY", null, null);
    }
    ParseResult sq = SequenceParser.parse(pr, limits);
    if (sq.outcome() == ParseResult.Outcome.SEQUENCE) {
      return new Claim("SEQUENCE", null, null);
    }
    DescriptionParseResult d = DescriptionParser.parse(pr, limits);
    if (d.outcome() != DescriptionParseResult.Outcome.NOT_DESCRIPTION) {
      return new Claim(d.outcome() == DescriptionParseResult.Outcome.ERROR ? "DESCRIPTION-ERROR" : "DESCRIPTION", d,
          d.issues().isEmpty() ? null : d.issues().get(0));
    }
    ClassParseResult c = ClassParser.parse(pr, limits);
    boolean classClaims = c.outcome() == ClassParseResult.Outcome.ERROR || c.outcome() == ClassParseResult.Outcome.CLASS
        && (sq.outcome() == ParseResult.Outcome.NOT_SEQUENCE || c.diagram().orElseThrow().classSyntax());
    if (classClaims) {
      return new Claim("CLASS", null, c.issues().isEmpty() ? null : c.issues().get(0));
    }
    return new Claim("NONE(" + sq.outcome() + ")", d, null);
  }

  private static String oracleKind(Path svg) throws IOException {
    if (!Files.isRegularFile(svg)) {
      return "";
    }
    Matcher m = KIND.matcher(Files.readString(svg));
    return m.find() ? m.group(1) : "";
  }

  /** Tallies of one run. */
  static final class Tally {
    int blocks;
    final Map<String, Integer> matrix = new TreeMap<>();
    final List<String> wrong = new ArrayList<>();
    final List<String> lineWrong = new ArrayList<>();
    int errorsAgreed;
    int quirks;
    final List<String> both = new ArrayList<>();

    void count(String oracle, String who) {
      matrix.merge(oracle + " -> " + who, 1, Integer::sum);
    }
  }

  private static void check(Path source, Path root, Path svgDir, CorpusSupport.Entry e, String label, Tally t,
      boolean probe) throws IOException {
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
      if (!block.kind().equals("uml")) {
        continue;
      }
      String image = blockName.fileName(0);
      boolean oracleOk = e.imageNames().contains(image);
      if (!oracleOk && e.errorMessages().stream().anyMatch(m -> m.contains("Cannot open URL"))) {
        continue;
      }
      PreprocessResult pr = pre.preprocess(block);
      if (pr.hasErrors()) {
        continue;
      }
      t.blocks++;
      String id = label + "/" + image.replaceAll("\\.svg$", "");
      String kind = oracleOk ? oracleKind(svgDir.resolve(image)) : "ERROR";
      Claim c = claim(pr, limits);
      t.count(kind, c.who());
      if (c.who().equals("DESCRIPTION")
          && ClassParser.parse(pr, limits).outcome() == ClassParseResult.Outcome.CLASS) {
        t.both.add(id + ": both the description parser and the class parser accept it");
      }
      if (KNOWN_QUIRKS.containsKey(id)) {
        t.quirks++;
        continue;
      }
      if (!oracleOk && (probe || c.who().startsWith("DESCRIPTION"))) {
        // an error probe in the description folder: the description parser must fail on the same line
        if (!c.who().equals("DESCRIPTION-ERROR")) {
          t.wrong.add(id + ": oracle failed, claimed by " + c.who());
        } else {
          t.errorsAgreed++;
          List<Integer> want = new ArrayList<>();
          for (int l : e.errorLines()) {
            if (l >= block.startLine() && l <= block.endLine()) {
              want.add(l);
            }
          }
          if (!want.isEmpty() && !want.contains(c.first().line())) {
            t.lineWrong.add(id + ": error at line " + c.first().line() + " (" + c.first().message() + "), oracle " + want);
          }
        }
        continue;
      }
      boolean claimed = c.who().equals("DESCRIPTION");
      // the oracle draws description syntax with its class engine when no element is a plain leaf (decision 0800)
      String predicted = claimed ? (c.description().diagram().orElseThrow().classEngine() ? "CLASS" : "DESCRIPTION")
          : c.who();
      if (kind.equals("DESCRIPTION") || kind.equals("CLASS") && claimed) {
        if (!predicted.equals(kind)) {
          t.wrong.add(id + ": oracle " + kind + ", claimed by " + c.who() + " as " + predicted
              + (c.first() != null ? " " + c.first().message() + " @" + c.first().line() : ""));
        }
      } else if (c.who().startsWith("DESCRIPTION")) {
        t.wrong.add(id + ": oracle " + kind + ", description parser " + c.who());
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
    Path suite = TestPaths.repoRoot().resolve("testdata").resolve("features").resolve("description");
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
      check(source, dir, dir.resolve("official"), e, dir.getFileName().toString(), t, true);
    }
    System.out.println("description probes: " + t.blocks + " blocks, " + t.errorsAgreed + " errors agreed");
    t.matrix.forEach((k, v) -> System.out.println("  " + k + ": " + v));
    t.wrong.forEach(w -> System.out.println("  WRONG " + w));
    t.lineWrong.forEach(w -> System.out.println("  LINE " + w));
    t.both.forEach(w -> System.out.println("  BOTH " + w));
    // the class parser also accepts interface-first and container-only blocks, and a component with ports next to
    // interfaces (CMP-09-port-class-mixing c and d); the dispatch offers description first
    assertEquals(5, t.both.size(), "blocks both parsers accept (the dispatch order decides)");
    assertTrue(t.blocks > 200, "only " + t.blocks);
    assertTrue(t.wrong.isEmpty(), t.wrong.size() + " disagreements");
    assertTrue(t.lineWrong.isEmpty(), t.lineWrong.size() + " line disagreements");
  }

  @Test
  void corpusAgreesWithTheOracle() throws IOException {
    Optional<Path> corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "corpus not fetched");
    Path src = corpus.get().resolve("src");
    Tally t = new Tally();
    int files = 0;
    for (CorpusSupport.Entry e : CorpusSupport.entries(corpus.get())) {
      if (!List.of("ok", "error").contains(e.status())) {
        continue;
      }
      files++;
      check(e.source(), includeRoot(src, e.source()), corpus.get().resolve("official").resolve(e.relative()), e,
          e.relative(), t, false);
    }
    System.out.println("corpus: " + files + " files, " + t.blocks + " blocks, " + t.quirks + " quirks");
    t.both.forEach(w -> System.out.println("  BOTH " + w));
    // the class parser takes containers joined by links alone too (decision 1339: frankoemig vital-signs-demo); the
    // rectangle ones (smart-ig-starter-kit diagram-arrows, ch-vacd chips-document-relations) stay descriptions
    assertEquals(2, t.both.size(), "blocks both parsers accept (the dispatch order decides)");
    t.matrix.forEach((k, v) -> System.out.println("  " + k + ": " + v));
    t.wrong.forEach(w -> System.out.println("  WRONG " + w));
    assertTrue(t.wrong.isEmpty(), t.wrong.size() + " disagreements");
  }
}
