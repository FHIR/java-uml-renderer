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
package org.hl7.fhir.uml.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.sequence.SequenceRenderer;
import org.hl7.fhir.uml.text.FontEvidence;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Renders the sequence suites with the real renderer and runs the comparator over them. The publisher suite must stay
 * at 100% on tiers 0 to 2; the probes may not fall below the floors; the corpus (only when {@code UML_CORPUS_DIR}
 * names a fetched corpus with oracle output) may not drop a tier against the committed baseline.
 */
class SequenceSuiteTest {

  private static final Path OUT = Path.of("target", "conformance");

  private static Path repoRoot() {
    Path p = Path.of("").toAbsolutePath();
    while (p != null && !Files.isDirectory(p.resolve("testdata").resolve("features"))) {
      p = p.getParent();
    }
    assertTrue(p != null, "repository root not found");
    return p;
  }

  private static int total(SuiteRunner.Run run, String key) {
    return ((Number) run.scorecard().totals().get(key)).intValue();
  }

  /** {@code -Dconformance.approve} rewrites the committed {@code ours/} snapshots; otherwise they must match. */
  private static void assertSnapshots(Path suiteRoot, Path oursRoot) throws IOException {
    boolean approve = System.getProperty("conformance.approve") != null;
    List<String> problems = SequenceSuite.snapshots(suiteRoot, oursRoot, approve);
    assertTrue(problems.isEmpty(),
        "ours/ snapshots differ (run ./mvnw verify -Dconformance.approve and review the diff): " + problems);
  }

  @Test
  void comparisonUsesTheCorpusSourceWhenSymlinksFallBackToCopies(@TempDir Path dir) throws IOException {
    String key = "org/repo/diagram.puml";
    Path corpus = dir.resolve("corpus");
    Path source = corpus.resolve("src").resolve(key);
    Files.createDirectories(source.getParent());
    Files.writeString(source, "@startuml\nscale 600 width\nA -> B\n@enduml\n");
    Path original = Files.createDirectories(corpus.resolve("official").resolve(key));
    Path staged = dir.resolve("target/conformance/official-sequence");
    Path copied = Files.createDirectories(staged.resolve(key));
    Path ours = dir.resolve("target/conformance/ours-corpus");
    Path generated = Files.createDirectories(ours.resolve(key));
    Files.writeString(original.resolve("oracle.json"),
        "{\"status\":\"ok\",\"repo\":\"org/repo\",\"source\":\"diagram.puml\"}");
    String svg = """
        <svg xmlns="http://www.w3.org/2000/svg" data-diagram-type="SEQUENCE" width="600" height="80">
          <text font-size="22.520">label</text><line x2="10" stroke="black" stroke-width="1.609"/>
        </svg>
        """;
    Files.writeString(original.resolve("diagram.svg"), svg);
    Files.writeString(generated.resolve("diagram.svg"), svg.replace("22.520", "22.581").replace("1.609", "1.613"));
    for (String name : List.of("oracle.json", "diagram.svg")) {
      SequenceSuite.linkOrCopy(copied.resolve(name), original.resolve(name), (link, target) -> {
        throw new UnsupportedOperationException("symlinks unavailable");
      });
      assertFalse(Files.isSymbolicLink(copied.resolve(name)));
    }
    var withoutSource = SequenceSuite.compare("corpus-copy", staged, ours, dir.resolve("without"), false);
    assertEquals(Boolean.FALSE, withoutSource.scorecard().cases.get(key).get("t1"));
    var withSource = SequenceSuite.compare("corpus-copy", staged, ours, dir.resolve("with"), false, corpus);
    assertEquals(Boolean.TRUE, withSource.scorecard().cases.get(key).get("t1"));

    Files.writeString(source, "@startuml\nleft to right direction\nclass A\n@enduml\n");
    String graph = svg.replace("SEQUENCE", "CLASS");
    Files.writeString(copied.resolve("diagram.svg"), graph);
    Files.writeString(generated.resolve("diagram.svg"), graph);
    var inferred = SequenceSuite.compare("corpus-copy", staged, ours, dir.resolve("inferred"), false);
    var declared = SequenceSuite.compare("corpus-copy", staged, ours, dir.resolve("declared"), false, corpus);
    assertEquals("top to bottom (inferred)", inferred.results().get(0).images.get(0).t2.metrics.get("rankAxis"));
    assertEquals("left to right (declared)", declared.results().get(0).images.get(0).t2.metrics.get("rankAxis"));
  }

  @Test
  void skippedSequenceBlocksEachCountAsOneImage(@TempDir Path dir) throws IOException {
    Path source = Files.writeString(dir.resolve("case.puml"), """
        @startuml
        A -> B
        newpage
        B -> A
        @enduml
        @startuml
        class Entity
        @enduml
        @startuml
        !include missing.puml
        @enduml
        @startuml
        A -> B : renderer throws
        @enduml
        @startuml
        A -> B
        nonsense ->->
        @enduml
        @startuml
        A -> B : last
        @enduml
        """);
    Path out = dir.resolve("out");
    var measurer = new JdkTextMeasurer();
    int count = SequenceSuite.renderSource(source, "case.puml", dir, out, (pre, limits) -> {
      if (pre.lines().stream().anyMatch(line -> line.text().equals("A -> B : renderer throws"))) {
        throw new IllegalStateException("test render failure");
      }
      return SequenceRenderer.render(pre, limits, measurer);
    });

    assertEquals(3, count);
    try (var files = Files.list(out)) {
      assertEquals(List.of("case.svg", "case_001.svg", "case_006.svg", "result.json"),
          files.map(path -> path.getFileName().toString()).sorted().toList());
    }
    var result = Json.parseObject(Files.readString(out.resolve("result.json")));
    assertEquals("error", result.get("status"));
    String notes = result.get("notes").toString();
    for (String expected : List.of("not a sequence diagram", "missing.puml", "test render failure", "Syntax Error?")) {
      assertTrue(notes.contains(expected), notes);
    }
  }

  @Test
  void publisherSuitePassesTiersZeroToTwo() throws IOException {
    Path root = repoRoot().resolve("testdata/publisher");
    Path ours = OUT.resolve("ours-publisher");
    SequenceSuite.deleteTree(ours);
    SequenceSuite.renderCases(root, ours);
    SuiteRunner.Run run = SequenceSuite.compare("publisher", root, ours, OUT, false);
    assertSnapshots(root, ours);
    int cases = total(run, "cases");
    assertTrue(cases > 0);
    assertEquals(cases, total(run, "t0"));
    assertEquals(cases, total(run, "t1"));
    assertEquals(cases, total(run, "t2"));
  }

  @Test
  void featureProbesStayAboveTheirFloors() throws IOException {
    Path root = repoRoot().resolve("testdata/features/sequence");
    Path ours = OUT.resolve("ours-features");
    SequenceSuite.deleteTree(ours);
    SequenceSuite.renderCases(root, ours);
    SuiteRunner.Run run = SequenceSuite.compare("features-sequence", root, ours, OUT, false);
    assertSnapshots(root, ours);
    assertTrue(total(run, "t0") >= 116, "T0 " + run.scorecard().totals());
    // 110 since decision 1434: SEQ-16-create-head-offset, SEQ-22-note-variants, SEQ-33-padding and
    // SEQ-33-participant-padding-lane draw the oracle's banners in our own words (decision 1427 item 6)
    assertTrue(total(run, "t1") >= 110, "T1 " + run.scorecard().totals());
    assertTrue(FontEvidence.atLeast("T2", total(run, "t2"), 108), "T2 " + run.scorecard().totals());
    assertEquals(true, run.scorecard().cases.get("SEQ-10-outgoing-bare").get("t2"));
    assertEquals(true, run.scorecard().cases.get("SEQ-24-divider-theme-plain").get("t2"));
    assertEquals(true, run.scorecard().cases.get("SEQ-40-parallel-shift").get("t2"));
  }

  @Test
  void corpusSequenceFilesDoNotDropATier() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    Path out = FontMetricsMode.corpusOut(OUT);
    Path official = SequenceSuite.renderCorpus(corpus, out);
    SuiteRunner.Run run = SequenceSuite.compare(
        "corpus", official, out.resolve("ours-corpus"), out, true, corpus);
    if (FontMetricsMode.reportOnly("SEQUENCE", run)) {
      return;
    }
    Path baselineFile = repoRoot().resolve("testdata/corpus/baseline/scorecard.json");
    assumeTrue(Files.isRegularFile(baselineFile), "no baseline committed");
    List<String> regressions = SequenceSuite.regressions(run, baselineFile);
    assertTrue(regressions.isEmpty(), "regressions: " + regressions);
  }
}
