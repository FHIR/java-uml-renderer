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
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import org.hl7.fhir.uml.source.SourceText;
import org.junit.jupiter.api.Test;

/**
 * Fuzzing of the public API (WP-7.2): mutated feature cases, mutated corpus files and generated input, each checked
 * with the invariants of {@link FuzzRunner}. The default run is a small fixed-seed budget; a long run is
 * {@code ./mvnw verify -pl org.hl7.fhir.uml.core -Dtest=RenderFuzzTest -Dfuzz.iterations=5000 -Dfuzz.seed=7}
 * (the iteration count applies to each test). The corpus test needs {@code UML_CORPUS_DIR}. A failing input is
 * shrunk and written below {@code target/fuzz/failures}.
 */
class RenderFuzzTest {

  private static final int DEFAULT_ITERATIONS = 120;

  /** Seed files below a root, with root-relative names. */
  record Seeds(Path root, List<Path> files) {
    static Seeds find(Path root) throws IOException {
      List<Path> out = new ArrayList<>();
      try (Stream<Path> s = Files.walk(root)) {
        s.filter(Files::isRegularFile).filter(p -> {
          String n = p.getFileName().toString();
          return n.endsWith(".puml") || n.endsWith(".plantuml") || n.endsWith(".iuml") || n.endsWith(".pu");
        }).filter(p -> p.toFile().length() < 60_000).sorted().forEach(out::add);
      }
      return new Seeds(root, out);
    }

    String text(Path p) {
      try {
        return SourceText.decode(Files.readAllBytes(p));
      } catch (IOException e) {
        return "";
      }
    }

    String name(Path p) {
      return root.relativize(p).toString().replace('\\', '/');
    }
  }

  private static FuzzRunner.Source mutated(Seeds seeds, IncludeResolver resolver) {
    return new FuzzRunner.Source() {
      private final ConcurrentHashMap<Integer, Path> chosen = new ConcurrentHashMap<>();

      @Override
      public String make(Random r, int i) {
        Path p = seeds.files().get(r.nextInt(seeds.files().size()));
        chosen.put(i, p);
        return FuzzInputs.mutate(r, seeds.text(p), 4);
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

  @Test
  void mutatedFeatureCasesStayContained() throws IOException {
    Path features = TestPaths.repoRoot().resolve("testdata").resolve("features");
    Seeds seeds = Seeds.find(features);
    assertTrue(!seeds.files().isEmpty());
    FuzzRunner.Report rep = new FuzzRunner().run("features", FuzzRunner.iterations(DEFAULT_ITERATIONS),
        mutated(seeds, new DirectoryResolver(features)));
    System.out.println(rep.summary());
    assertTrue(rep.distinct().isEmpty(), FuzzRunner.describe(rep));
  }

  @Test
  void mutatedCorpusFilesStayContained() throws IOException {
    var corpus = TestPaths.corpusDir();
    assumeTrue(corpus.isPresent(), "UML_CORPUS_DIR not set or corpus not fetched");
    Path src = corpus.get().resolve("src");
    Seeds seeds = Seeds.find(src);
    FuzzRunner.Report rep = new FuzzRunner().run("corpus", FuzzRunner.iterations(DEFAULT_ITERATIONS),
        mutated(seeds, new DirectoryResolver(src)));
    System.out.println(rep.summary());
    assertTrue(rep.distinct().isEmpty(), FuzzRunner.describe(rep));
  }

  @Test
  void generatedInputStaysContained() {
    FuzzRunner.Report rep = new FuzzRunner().run("generated", FuzzRunner.iterations(DEFAULT_ITERATIONS * 2),
        FuzzRunner.of((r, i) -> r.nextInt(3) == 0 ? FuzzInputs.mutate(r, FuzzInputs.generate(r), 3)
            : FuzzInputs.generate(r)));
    System.out.println(rep.summary());
    assertTrue(rep.distinct().isEmpty(), FuzzRunner.describe(rep));
  }
}
