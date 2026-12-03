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
}
