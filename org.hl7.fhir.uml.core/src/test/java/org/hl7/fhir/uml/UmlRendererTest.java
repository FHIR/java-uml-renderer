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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.hl7.fhir.uml.text.FontEvidence;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** API-01..06 and ERR-01..04 through the public entry point. */
class UmlRendererTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static RenderResult render(String source) {
    return R.render(RenderRequest.of(source).sourceName("flow.plantuml"));
  }

  private static String uml(String body) {
    return "@startuml\n" + body + "\n@enduml\n";
  }

  @Test
  void aSourceBecomesNamedImages() {
    RenderResult r = render(uml("A -> B : hi") + uml("B -> A : back") + "@startuml named.svg\nA -> B\n@enduml\n");
    assertFalse(r.hasErrors(), r.issues().toString());
    List<String> names = r.images().stream().map(RenderedImage::name).toList();
    assertEquals(List.of("flow.svg", "flow_001.svg", "named.svg"), names);
    RenderedImage first = r.images().get(0);
    assertTrue(first.svg().startsWith("<?xml") || first.svg().startsWith("<svg"), first.svg().substring(0, 20));
    assertEquals(first.svg(), new String(first.bytes(), StandardCharsets.UTF_8));
  }

  @Test
  void newpageGivesSeveralImagesWithCounters() {
    RenderResult r = render(uml("A -> B\nnewpage\nB -> A"));
    assertEquals(List.of("flow.svg", "flow_001.svg"), r.images().stream().map(RenderedImage::name).toList());
  }

  @Test
  void requestsAreImmutable() {
    RenderRequest a = RenderRequest.of("x");
    RenderRequest b = a.sourceName("y.puml");
    assertEquals(RenderRequest.DEFAULT_SOURCE_NAME, a.sourceName());
    assertEquals("y.puml", b.sourceName());
    RenderResult r = R.render(RenderRequest.of(uml("A -> B")));
    assertEquals("diagram.svg", r.images().get(0).name());
  }

  /** The line of the first error, as the oracle reports it (docs/spec/errors.md, decision 1332). */
  private static int errorLine(String source) {
    return render(source).issues().stream().filter(Issue::isError).findFirst().orElseThrow().line();
  }

  @Test
  void errorsAreReportedAtTheOraclesLine() {
    assertEquals(2, errorLine("@startuml\nclass A {\n+x\n@enduml\n"));
    assertEquals(2, errorLine("@startuml\nclass A { +x }\nclass B\n@enduml\n"));
    assertEquals(2, errorLine("@startuml\nskinparam handwritten\na -> b\n@enduml\n"));
    assertEquals(2, errorLine("@startuml\nskinparam shadowing\nclass A\n@enduml\n"));
    assertEquals(3, errorLine("@startuml\nusecase U\n(A -> (B)\n@enduml\n"));
    assertEquals(2, errorLine("@startuml\n(A -> (B)\nclass C\n@enduml\n"));
    assertEquals(3, errorLine("@startuml\n!include <C4/C4_Container>\n!include https://example.com/x.puml\n@enduml\n"));
    assertEquals(0, errorLine("@startfoo\na\n@endfoo\n"));
    // a start line inside an open block is ignored
    assertFalse(render("@startuml\n@startuml\na -> b\n@enduml\n").hasErrors());
    // an unclosed package is accepted
    assertFalse(render("@startuml\npackage p {\nclass A\n@enduml\n").hasErrors());
  }

  @Test
  void resultsAreImmutable() {
    RenderResult r = render(uml("A -> B"));
    assertThrows(UnsupportedOperationException.class, () -> r.images().add(new RenderedImage("x", "y")));
    assertThrows(UnsupportedOperationException.class, () -> r.issues().add(Issue.error("", 0, "x")));
  }

  @Test
  void includesGoThroughTheRendererResolverAndARequestResolverOverridesIt() {
    List<String> asked = new ArrayList<>();
    UmlRenderer withResolver = UmlRenderer.builder().includeResolver((from, target) -> {
      asked.add(from + "|" + target);
      return IncludeResolver.Result.found("common.puml", "A -> B : included");
    }).build();
    RenderResult r = withResolver.render(RenderRequest.of(uml("!include common.puml")).sourceName("main.puml"));
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(List.of("main.puml|common.puml"), asked);
    assertTrue(r.images().get(0).svg().contains("included"));

    RenderResult r2 = withResolver.render(RenderRequest.of(uml("!include common.puml"))
        .includeResolver((from, target) -> IncludeResolver.Result.refused("not allowed here")));
    assertTrue(r2.hasErrors());
    assertTrue(r2.issues().get(0).message().contains("not allowed here"), r2.issues().toString());
    assertTrue(r2.images().isEmpty());
  }

  @Test
  void aSyntaxErrorHasFileAndLineAndNoImage() {
    RenderResult r = render(uml("A -> B\nthis is nonsense ->->"));
    assertTrue(r.hasErrors());
    assertTrue(r.images().isEmpty());
    Issue i = r.issues().stream().filter(Issue::isError).findFirst().orElseThrow();
    assertEquals("flow.plantuml", i.file());
    assertEquals(3, i.line());
  }

  @Test
  void anErrorInOneBlockDoesNotStopTheOthers() {
    RenderResult r = render(uml("A -> B") + uml("A -> B\nthis is nonsense ->->") + uml("C -> D"));
    assertEquals(2, r.images().size());
    assertEquals(List.of("flow.svg", "flow_002.svg"), r.images().stream().map(RenderedImage::name).toList());
    assertEquals(1, r.issues().stream().filter(Issue::isError).count());
  }

  @Test
  void errorsInIncludedFilesAreReportedOnTheDiagram() {
    UmlRenderer withResolver = UmlRenderer.builder()
        .includeResolver((from, target) -> IncludeResolver.Result.found("inc.puml", "A -> B\n!bogus directive"))
        .build();
    RenderResult r = withResolver.render(RenderRequest.of(uml("A -> B\n!include inc.puml")).sourceName("main.puml"));
    assertTrue(r.hasErrors());
    assertTrue(r.images().isEmpty());
    Issue i = r.issues().get(0);
    assertEquals("main.puml", i.file());
    assertTrue(i.message().contains("inc.puml"), i.toString());
  }

  @Test
  void otherDiagramKindsAreAnErrorIssueWithTheLineAndNoImage() {
    RenderResult r = render("\n\n@startgantt\n[Task] lasts 3 days\n@endgantt\n");
    assertTrue(r.images().isEmpty());
    assertEquals(1, r.issues().size());
    Issue i = r.issues().get(0);
    assertTrue(i.isError());
    assertEquals(3, i.line());
    assertTrue(i.message().contains("not yet supported"), i.message());

  }

  @Test
  void classDiagramsRenderToOneMarkedImage() {
    RenderResult c = render(uml("class Foo {\n  +bar()\n}\nFoo --> Baz"));
    assertFalse(c.hasErrors(), c.issues().toString());
    assertEquals(1, c.images().size());
    String svg = c.images().get(0).svg();
    assertTrue(svg.contains("data-diagram-type=\"CLASS\""), svg);
    assertTrue(svg.contains("data-qualified-name=\"Foo\""), svg);
    assertTrue(svg.contains("data-qualified-name=\"Baz\""), svg);
    assertTrue(svg.contains("class=\"link\""), svg);
  }

  @Test
  void anUnclosedBlockAndEmptyInputAreQuiet() {
    assertTrue(render("").images().isEmpty());
    assertTrue(render("").issues().isEmpty());
    assertTrue(render("@startuml\nA -> B\n").issues().isEmpty());
  }

  @Test
  void internalFailuresBecomeIssues() {
    UmlRenderer broken = UmlRenderer.builder().textMeasurer(new org.hl7.fhir.uml.text.TextMeasurer() {
      @Override
      public double width(String text, org.hl7.fhir.uml.text.FontSpec font) {
        throw new IllegalStateException("boom");
      }

      @Override
      public double lineHeight(org.hl7.fhir.uml.text.FontSpec font) {
        return 10;
      }

      @Override
      public double ascent(org.hl7.fhir.uml.text.FontSpec font) {
        return 8;
      }
    }).build();
    RenderResult r = broken.render(RenderRequest.of(uml("A -> B : x") + uml("C -> D")));
    assertTrue(r.hasErrors());
    assertTrue(r.images().isEmpty());
    assertTrue(r.issues().get(0).message().contains("boom"), r.issues().toString());

    UmlRenderer badResolver = UmlRenderer.builder().includeResolver((f, t) -> {
      throw new IllegalArgumentException("resolver blew up");
    }).build();
    RenderResult r2 = badResolver.render(RenderRequest.of(uml("!include x.puml\nA -> B")));
    assertTrue(r2.hasErrors());
    assertNotNull(r2.issues().get(0).message());

    UmlRenderer deepError = UmlRenderer.builder().includeResolver((f, t) -> {
      throw new StackOverflowError();
    }).build();
    assertTrue(deepError.render(RenderRequest.of(uml("!include x.puml\nA -> B"))).hasErrors());
  }

  @Test
  void nothingIsWrittenToStdoutOrStderr() {
    PrintStream out = System.out;
    PrintStream err = System.err;
    ByteArrayOutputStream bo = new ByteArrayOutputStream();
    ByteArrayOutputStream be = new ByteArrayOutputStream();
    try {
      System.setOut(new PrintStream(bo, true, StandardCharsets.UTF_8));
      System.setErr(new PrintStream(be, true, StandardCharsets.UTF_8));
      render(uml("A -> B : ok\nnewpage\nB -> A"));
      render(uml("A -> B\nbad ->->"));
      render("@startmindmap\n* x\n@endmindmap");
      render(uml("!include https://example.com/x.puml\nA -> B"));
      render("@startuml\n" + "alt\n".repeat(50_000));
      R.render(RenderRequest.of("x".repeat(3_000_000)));
    } finally {
      System.setOut(out);
      System.setErr(err);
    }
    assertEquals("", bo.toString(StandardCharsets.UTF_8));
    assertEquals("", be.toString(StandardCharsets.UTF_8));
  }

  @Test
  void noSystemPropertiesAreSet() {
    java.util.Properties before = (java.util.Properties) System.getProperties().clone();
    render(uml("A -> B : x"));
    assertEquals(before, System.getProperties());
  }

  private record ParallelMismatch(int source, FontEvidence.Sample<RenderResult> worker,
      List<String> workerMeasurements) {}

  @Test
  @Timeout(120)
  void parallelRendersAreDeterministic() throws Exception {
    String[] sources = { uml("A -> B : hello\nB --> A : back"),
        uml("participant X\nactor Y\nX -> Y : m\nactivate Y\nY -> Y : self\ndeactivate Y\nnote over X, Y : n"),
        uml("title T\nloop 3 times\nA -> B\nalt ok\nB -> C\nelse bad\nB -> A\nend\nend\nnewpage\nC -> A"),
        uml("A -> B\nbad ->->") };
    List<FontEvidence.Sample<RenderResult>> expected = new ArrayList<>();
    for (String s : sources) {
      expected.add(FontEvidence.sample(() -> render(s)));
    }
    ExecutorService pool = Executors.newFixedThreadPool(8);
    try {
      List<Future<ParallelMismatch>> fs = new ArrayList<>();
      for (int t = 0; t < 64; t++) {
        final int k = t;
        fs.add(pool.submit(() -> {
          for (int n = 0; n < 5; n++) {
            int idx = (k + n) % sources.length;
            var actual = FontEvidence.sample(() -> render(sources[idx]));
            if (!actual.result().equals(expected.get(idx).result())) {
              return new ParallelMismatch(idx, actual, actual.measurementsAgainst(expected.get(idx), false));
            }
          }
          return null;
        }));
      }
      for (Future<ParallelMismatch> f : fs) {
        ParallelMismatch mismatch = f.get();
        if (mismatch != null) {
          mismatch.workerMeasurements().forEach(line -> FontEvidence.comparedMeasurement("side=worker " + line));
          expected.get(mismatch.source()).measurementsAgainst(mismatch.worker(), true)
              .forEach(line -> FontEvidence.comparedMeasurement("side=reference " + line));
        }
        assertTrue(mismatch == null, "a parallel render differed from the single-threaded one");
      }
    } finally {
      pool.shutdownNow();
    }
  }

  // ------------------------------------------------------------------------------ SEC-01 / SEC-02

  @Test
  @Timeout(30)
  void urlIncludesAreRefusedBeforeTheResolverIsAsked() {
    AtomicInteger calls = new AtomicInteger();
    UmlRenderer r = UmlRenderer.builder().includeResolver((f, t) -> {
      calls.incrementAndGet();
      return IncludeResolver.Result.notFound();
    }).build();
    for (String url : new String[] { "https://example.com/a.puml", "http://example.com/a.puml",
        "file:///etc/passwd", "ftp://example.com/a" }) {
      RenderResult res = r.render(RenderRequest.of(uml("!include " + url + "\nA -> B")));
      assertTrue(res.hasErrors(), url);
      assertTrue(res.images().isEmpty(), url);
    }
    RenderResult sub = r.render(RenderRequest.of(uml("!includesub https://example.com/a.puml!X\nA -> B")));
    assertTrue(sub.hasErrors());
    assertEquals(0, calls.get(), "a URL reached the resolver");
  }

  @Test
  @Timeout(30)
  void aHugeSourceIsRefusedQuickly() {
    long t0 = System.nanoTime();
    RenderResult r = R.render(RenderRequest.of(uml("A -> B\n".repeat(400_000))));
    assertTrue(r.hasErrors());
    assertTrue(r.images().isEmpty());
    assertTrue(r.issues().get(0).message().contains("limit"), r.issues().toString());
    assertTrue(Duration.ofNanos(System.nanoTime() - t0).toSeconds() < 10);
  }

  @Test
  @Timeout(30)
  void tooManyExpandedLinesIsAnError() {
    UmlRenderer r = UmlRenderer.builder().limits(Limits.defaults().withMaxExpandedLines(500)).build();
    RenderResult res = r.render(RenderRequest.of(uml("A -> B\n".repeat(1000))));
    assertTrue(res.hasErrors());
    assertTrue(res.images().isEmpty());
  }

  @Test
  @Timeout(30)
  void tooManyElementsIsAnError() {
    UmlRenderer r = UmlRenderer.builder().limits(Limits.defaults().withMaxElements(100)).build();
    RenderResult res = r.render(RenderRequest.of(uml("A -> B\n".repeat(1000))));
    assertTrue(res.hasErrors());
    assertTrue(res.images().isEmpty());
  }

  @Test
  @Timeout(30)
  void aRequestCanTightenTheLimits() {
    RenderResult res = R.render(RenderRequest.of(uml("A -> B\n".repeat(50))).limits(Limits.defaults().withMaxElements(10)));
    assertTrue(res.hasErrors());
  }

  @Test
  @Timeout(30)
  void recursiveIncludesStopAtTheDepthLimit() {
    AtomicInteger calls = new AtomicInteger();
    UmlRenderer r = UmlRenderer.builder().includeResolver((from, target) -> {
      int n = calls.incrementAndGet();
      return IncludeResolver.Result.found("f" + n + ".puml", "!include_many again.puml\nA -> B");
    }).build();
    long t0 = System.nanoTime();
    RenderResult res = r.render(RenderRequest.of(uml("!include_many again.puml")));
    assertTrue(res.hasErrors());
    assertTrue(res.images().isEmpty());
    assertTrue(calls.get() <= Limits.defaults().maxIncludeDepth() + 1, "resolver calls: " + calls.get());
    assertTrue(Duration.ofNanos(System.nanoTime() - t0).toSeconds() < 10);
  }

  @Test
  @Timeout(30)
  void anIncludeBombIsStoppedByTheLineLimit() {
    // each file includes the next one twice: 2^20 lines if nothing stopped it
    UmlRenderer r = UmlRenderer.builder().includeResolver((from, target) -> {
      int n = Integer.parseInt(target);
      String body = n >= 30 ? "A -> B" : "!include_many " + (n + 1) + "\n!include_many " + (n + 1);
      return IncludeResolver.Result.found("f" + n + ".puml", body);
    }).build();
    long t0 = System.nanoTime();
    RenderResult res = r.render(RenderRequest.of(uml("!include_many 0")));
    assertTrue(res.hasErrors());
    assertTrue(Duration.ofNanos(System.nanoTime() - t0).toSeconds() < 20);
  }

  @Test
  @Timeout(60)
  void pathologicalNestingIsAnIssueNotACrash() {
    long t0 = System.nanoTime();
    RenderResult res = render(uml("alt x\n".repeat(15_000) + "A -> B\n" + "end\n".repeat(15_000)));
    assertTrue(res.hasErrors(), "the default element limit refuses it");
    assertTrue(res.images().isEmpty());
    assertTrue(Duration.ofNanos(System.nanoTime() - t0).toSeconds() < 30);
    // with the limits lifted, the recursion itself is the hazard: it must end as an issue, not an Error
    UmlRenderer lifted = UmlRenderer.builder()
        .limits(Limits.defaults().withMaxElements(10_000_000).withMaxExpandedLines(10_000_000)).build();
    RenderResult deep = lifted
        .render(RenderRequest.of(uml("alt x\n".repeat(90_000) + "A -> B\n" + "end\n".repeat(90_000))));
    assertTrue(deep.hasErrors());
    assertTrue(deep.images().isEmpty());
    RenderResult unclosed = render(uml("alt x\n".repeat(15_000) + "A -> B\n"));
    assertTrue(unclosed.hasErrors());
  }

  @Test
  @Timeout(60)
  void theLayoutBudgetIsEnforced() {
    UmlRenderer r = UmlRenderer.builder().limits(Limits.defaults().withLayoutBudget(Duration.ofNanos(1))).build();
    long t0 = System.nanoTime();
    RenderResult res = r.render(RenderRequest.of(uml("A -> B\n".repeat(5000))));
    assertTrue(res.hasErrors());
    assertTrue(res.images().isEmpty());
    assertTrue(res.issues().stream().anyMatch(i -> i.message().toLowerCase().contains("budget")), res.issues().toString());
    assertTrue(Duration.ofNanos(System.nanoTime() - t0).toSeconds() < 10);
  }

  @Test
  @Timeout(60)
  void aLargeButLegalDiagramRendersInReasonableTime() {
    long t0 = System.nanoTime();
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < 2000; i++) {
      sb.append("P").append(i % 12).append(" -> P").append((i + 1) % 12).append(" : message ").append(i).append('\n');
    }
    RenderResult res = render(uml(sb.toString()));
    assertFalse(res.hasErrors(), res.issues().toString());
    assertEquals(1, res.images().size());
    assertTrue(Duration.ofNanos(System.nanoTime() - t0).toSeconds() < 30);
  }

  @Test
  @Timeout(60)
  void hostileTextDoesNotEscapeTheSvg() {
    RenderResult res = render(uml("A -> B : <script>alert(1)</script> \"&\n[[javascript:alert(1) click]]\nnote over A : <&>"));
    for (RenderedImage i : res.images()) {
      assertFalse(i.svg().contains("<script"), "script element in svg");
      assertFalse(i.svg().contains("javascript:"), "javascript: link in svg");
    }
  }
}
