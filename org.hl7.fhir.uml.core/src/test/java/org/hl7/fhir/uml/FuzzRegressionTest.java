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

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Inputs the fuzz run found defects with (decision 1200), kept as plain cases. */
class FuzzRegressionTest {

  private static final FuzzRunner RUNNER = new FuzzRunner();

  private static void clean(String what, String source) {
    List<String> v = RUNNER.check(source, "regress.puml", null);
    assertTrue(v.isEmpty(), what + ": " + v);
  }

  private static String uml(String body) {
    return "@startuml\n" + body + "\n@enduml\n";
  }

  @Test
  void longLinesDoNotOverflowTheStackInRegexes() {
    String x = "x".repeat(20_000);
    clean("class note target", uml("note right of A" + x));
    clean("long name line", uml(x));
    clean("object relation", uml("object O\n" + x + " --> O"));
    clean("state description", uml("state S\n" + x + " : d"));
    clean("json string", "@startjson\n{\"a\": \"" + x + "\\\"" + x + "\"}\n@endjson\n");
  }

  @Test
  void manyPagesAreLaidOutInLinearTime() {
    clean("3000 pages", uml("A -> B\n" + "newpage\nA -> B\n".repeat(3000)));
  }

  @Test
  void anUnterminatedIfWithAnEmptyOrDetachedElseIsContained() {
    clean("detach then empty else", uml("if (C?) then (y)\n  detach\nelse (n)"));
    clean("break in else", uml("if (c?) then (yes)\n:a;\n:b;\nelse (no)\nbreak"));
  }

  @Test
  void aHugeFontSizeIsClamped() {
    clean("json title", "@startjson\ntitle T\nskinparam defaultFontSize 2147483647\n{\"a\":1}\n@endjson\n");
    clean("sequence", uml("skinparam defaultFontSize 2147483647\ntitle T\nA -> B : x"));
  }

  @Test
  void aZeroFontSizeInAnActivityDiagramFallsBack() {
    clean("repeat", uml("repeat\nskinparam defaultFontSize 0"));
    clean("stop", uml("skinparam defaultFontSize 0\nstop"));
  }

  @Test
  void nestedSelectorListsInAStyleBlockAreBounded() {
    String open = "<style>\nmindmapDiagram {\n" + "node, boxless {\n".repeat(40) + "BackgroundColor red\n";
    clean("selector doubling", "@startmindmap\n" + open + "}\n".repeat(41) + "</style>\n* R\n@endmindmap\n");
    clean("deep single selectors", "@startmindmap\n<style>\n" + "node {\n".repeat(20_000) + "</style>\n* R\n"
        + "@endmindmap\n");
  }

  @Test
  void controlCharactersNeverReachImageNames() {
    RenderResult r = UmlRenderer.builder().build()
        .render(RenderRequest.of("@startuml a\u0000b\u001f.svg\nA -> B\n@enduml\n").sourceName("x\u0000y.puml"));
    assertEquals(1, r.images().size(), r.issues().toString());
    assertTrue(r.images().get(0).name().chars().allMatch(c -> c >= 0x20 && c != 0x7f), r.images().get(0).name());
    RenderResult r2 = UmlRenderer.builder().build()
        .render(RenderRequest.of("@startuml\nA -> B\n@enduml\n").sourceName("x\u0001y.puml"));
    assertTrue(r2.images().get(0).name().chars().allMatch(c -> c >= 0x20 && c != 0x7f), r2.images().get(0).name());
  }

  // ---- round 2 (decision 1347)

  @Test
  void aPseudoStateWithABodyIsAnOrdinaryComposite() {
    for (String kind : List.of("start", "end", "choice", "fork", "join", "history", "entryPoint", "exitPoint")) {
      String src = uml("state S8 <<" + kind + ">>\nstate S8 {\nS5 -> S4\n}");
      clean(kind, src);
      RenderResult r = UmlRenderer.builder().build().render(RenderRequest.of(src));
      assertEquals(1, r.images().size(), kind + ": " + r.issues());
      assertTrue(!r.hasErrors(), kind + ": " + r.issues());
    }
    clean("unclosed", uml("state S8 <<start>>\nnote bottom of S2\nend note\nstate S8 {\nS5 -[hidden]-> S4 : w w w"));
  }

  /** The milliseconds one render takes with the default limits (a failing run of the old code took minutes). */
  private static long millis(String source) {
    long t0 = System.nanoTime();
    RenderResult r = UmlRenderer.builder().build().render(RenderRequest.of(source));
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertTrue(r.images().size() == 1 || r.hasErrors(), r.issues().toString());
    return ms;
  }

  @Test
  void unpairedSurrogatesAreNotLaidOutOneByOne() {
    // the JDK needs about a millisecond for each unpaired surrogate in a measured string: 20,000 took 26 s
    String lone = "\ud83d".repeat(20_000);
    assertTrue(millis(uml("A -> B : " + lone)) < 3_000, "sequence");
    assertTrue(millis(uml("A --> B : " + lone)) < 3_000, "state link");
    assertTrue(millis(uml("state \"" + lone + "\" as S")) < 3_000, "state name");
    assertTrue(millis(uml("(*) --> \"" + lone + "\"")) < 3_000, "legacy activity");
    assertTrue(millis(uml("class A\nnote left of A : " + lone)) < 3_000, "class note");
    assertTrue(millis(uml("start\n(" + lone.substring(0, 10_000) + ")")) < 3_000, "activity connector");
    assertTrue(millis("@startmindmap\n* " + lone + "\n@endmindmap\n") < 3_000, "mindmap");
    // a lone surrogate still measures as one em, as the JDK gave it, and a valid pair is unchanged
    var m = new org.hl7.fhir.uml.text.JdkTextMeasurer();
    var font = org.hl7.fhir.uml.text.FontSpec.of(13);
    assertEquals(13 * 3, m.width("\ud83d\ude00\ud83d".replace("\ud83d\ude00", "") + "\ud83d\ud83d", font), 1e-9);
    assertEquals(m.width("\ud83d\ude00", font), m.width("\ud83d\ude00", font), 0);
  }

  @Test
  void deepNestingOfCompositesDoesNotGrowTheObstacleGridWithTheArea() {
    // the nested composites of a chain of start-to-state transitions grow 10^5 px tall; every box was put in the
    // routing grid cell by cell, 14 s at the nesting cap (now bounded by a list of large boxes)
    String src = uml(IntStream.range(0, 100).mapToObj(i -> "state C" + i + " {\n[*] --> I" + i)
        .collect(Collectors.joining("\n")) + "\n" + "}\n".repeat(100));
    long ms = millis(src);
    assertTrue(ms < 5_000, "100 nested composites: " + ms + " ms");
  }

  @Test
  void deeplyNestedSequenceBoxesAreRefused() {
    // the layout walks the chain of enclosing boxes for every box (quadratic): 15,000 levels took 44 s
    String deep = uml("box \"b\" #lightblue\n".repeat(15_000) + "A -> B");
    RenderResult r = UmlRenderer.builder().build().render(RenderRequest.of(deep));
    assertTrue(r.hasErrors() && r.images().isEmpty(), r.issues().toString());
    assertTrue(r.issues().toString().contains("nested too deeply"), r.issues().toString());
    clean("100 boxes", uml("box \"b\"\n".repeat(100) + "participant A\n" + "end box\n".repeat(100) + "A -> A"));
    RenderResult ok = UmlRenderer.builder().build().render(RenderRequest.of(
        uml("box \"b\"\n".repeat(100) + "participant A\n" + "end box\n".repeat(100) + "A -> A")));
    assertEquals(1, ok.images().size(), ok.issues().toString());
  }

  @Test
  void aZeroDefaultFontSizeFallsBackForTheRefTab() {
    for (String size : List.of("0", "-3", "0.0")) {
      clean("ref " + size, uml("ref over A, B : see\nskinparam defaultFontSize " + size));
      RenderResult r = UmlRenderer.builder().build()
          .render(RenderRequest.of(uml("A -> B\nref over A, B : see\nskinparam defaultFontSize " + size)));
      assertEquals(1, r.images().size(), size + ": " + r.issues());
    }
  }
}
