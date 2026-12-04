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
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * The second fuzz round (WP-7.2, decision 1347): the state and the legacy activity renderers first, then a sample of
 * every family, mutated with the statements of {@link FuzzInputs2} (which also cover the macro language, the bundled
 * library, sprites and icons, Creole tables, notes, wrapping and the same-rank links). The corpus tests need
 * {@code UML_CORPUS_DIR}; each takes {@code fuzz.iterations} inputs (default 300) at {@code fuzz.seed}.
 */
class RenderFuzzRound2Test {

  private static final int DEFAULT_ITERATIONS = 300;
  private static final Pattern TYPE = Pattern.compile("data-diagram-type=\"([A-Za-z]+)\"");

  /** The family of a corpus file, from the first image of a plain render ("(none)" when it draws nothing). */
  private static String family(UmlRenderer renderer, String text, String name, IncludeResolver resolver) {
    RenderResult r = renderer.render(RenderRequest.of(text).sourceName(name).includeResolver(resolver));
    if (r.images().isEmpty()) {
      return "(none)";
    }
    Matcher m = TYPE.matcher(r.images().get(0).svg());
    String t = m.find() ? m.group(1) : "(other)";
    return t.equals("ACTIVITY") && text.contains("(*)") ? "ACTIVITY-LEGACY" : t;
  }

  /** Seed files grouped by family. */
  private static Map<String, List<Path>> byFamily(RenderFuzzTest.Seeds seeds, IncludeResolver resolver) {
    UmlRenderer renderer = UmlRenderer.builder().limits(FuzzRunner.limits()).build();
    Map<String, List<Path>> out = new TreeMap<>();
    for (Path p : seeds.files()) {
      out.computeIfAbsent(family(renderer, seeds.text(p), seeds.name(p), resolver), k -> new ArrayList<>()).add(p);
    }
    return out;
  }

  private static FuzzRunner.Source mutated(RenderFuzzTest.Seeds seeds, IncludeResolver resolver) {
    return new FuzzRunner.Source() {
      private final ConcurrentHashMap<Integer, Path> chosen = new ConcurrentHashMap<>();

      @Override
      public String make(Random r, int i) {
        Path p = seeds.files().get(r.nextInt(seeds.files().size()));
        chosen.put(i, p);
        return FuzzInputs2.mutate(r, seeds.text(p));
      }

      @Override
      public String name(int i) {
        Path p = chosen.get(i);
        return p == null ? "fuzz.puml" : seeds.name(p);
      }

      @Override
      public IncludeResolver resolver(int i) {
        return resolver;
      }
    };
  }

  private static void corpusRun(String label, List<String> families) throws IOException {
    var corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "UML_CORPUS_DIR not set or corpus not fetched");
    Path src = corpus.get().resolve("src");
    RenderFuzzTest.Seeds all = RenderFuzzTest.Seeds.find(src);
    IncludeResolver resolver = new DirectoryResolver(src);
    Map<String, List<Path>> groups = byFamily(all, resolver);
    List<Path> files = new ArrayList<>();
    for (String f : families.isEmpty() ? new ArrayList<>(groups.keySet()) : families) {
      files.addAll(groups.getOrDefault(f, List.of()));
    }
    assertTrue(!files.isEmpty(), "no corpus files for " + families + "; families: " + groups.keySet());
    FuzzRunner.Report rep = new FuzzRunner().run(label, FuzzRunner.iterations(DEFAULT_ITERATIONS),
        mutated(new RenderFuzzTest.Seeds(src, files), resolver));
    System.out.println(rep.summary() + " (" + files.size() + " seed files)");
    assertTrue(rep.distinct().isEmpty(), FuzzRunner.describe(rep));
  }

  @Test
  void mutatedStateCorpusFilesStayContained() throws IOException {
    corpusRun("round2 state corpus", List.of("STATE"));
  }

  @Test
  void mutatedLegacyActivityCorpusFilesStayContained() throws IOException {
    corpusRun("round2 legacy corpus", List.of("ACTIVITY-LEGACY"));
  }

  @Test
  void mutatedGraphFamiliesStayContained() throws IOException {
    corpusRun("round2 graph families", List.of("CLASS", "DESCRIPTION", "STATE", "ACTIVITY-LEGACY"));
  }

  @Test
  void mutatedOtherFamiliesStayContained() throws IOException {
    corpusRun("round2 other families", List.of("SEQUENCE", "ACTIVITY", "MINDMAP", "WBS", "JSON", "YAML", "(none)"));
  }

  @Test
  void mutatedFeatureCasesStayContained() throws IOException {
    Path features = TestPaths.repoRoot().resolve("testdata").resolve("features");
    RenderFuzzTest.Seeds seeds = RenderFuzzTest.Seeds.find(features);
    assertTrue(!seeds.files().isEmpty());
    FuzzRunner.Report rep = new FuzzRunner().run("round2 features", FuzzRunner.iterations(DEFAULT_ITERATIONS),
        mutated(seeds, new DirectoryResolver(features)));
    System.out.println(rep.summary());
    assertTrue(rep.distinct().isEmpty(), FuzzRunner.describe(rep));
  }

  @Test
  void generatedStateDiagramsStayContained() {
    FuzzRunner.Report rep = new FuzzRunner().run("round2 generated state", FuzzRunner.iterations(DEFAULT_ITERATIONS * 2),
        FuzzRunner.of((r, i) -> r.nextInt(4) == 0 ? FuzzInputs2.mutate(r, FuzzInputs2.generateState(r))
            : FuzzInputs2.generateState(r)));
    System.out.println(rep.summary());
    assertTrue(rep.distinct().isEmpty(), FuzzRunner.describe(rep));
  }

  @Test
  void generatedLegacyActivityDiagramsStayContained() {
    FuzzRunner.Report rep = new FuzzRunner().run("round2 generated legacy", FuzzRunner.iterations(DEFAULT_ITERATIONS * 2),
        FuzzRunner.of((r, i) -> r.nextInt(4) == 0 ? FuzzInputs2.mutate(r, FuzzInputs2.generateLegacy(r))
            : FuzzInputs2.generateLegacy(r)));
    System.out.println(rep.summary());
    assertTrue(rep.distinct().isEmpty(), FuzzRunner.describe(rep));
  }

  @Test
  void generatedFeatureMixesStayContained() {
    FuzzRunner.Report rep = new FuzzRunner().run("round2 generated features", FuzzRunner.iterations(DEFAULT_ITERATIONS * 2),
        FuzzRunner.of((r, i) -> FuzzInputs2.generateFeatures(r)));
    System.out.println(rep.summary());
    assertTrue(rep.distinct().isEmpty(), FuzzRunner.describe(rep));
  }
}
