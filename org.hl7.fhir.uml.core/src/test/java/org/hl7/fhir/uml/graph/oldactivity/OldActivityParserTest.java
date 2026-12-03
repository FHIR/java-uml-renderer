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
package org.hl7.fhir.uml.graph.oldactivity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.graph.ArrowSpec.Hint;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityDiagram.Kind;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.api.Test;

class OldActivityParserTest {

  private static OldActivityParseResult run(String... lines) {
    List<SourceLine> ls = new ArrayList<>();
    int n = 1;
    for (String l : lines) {
      ls.add(new SourceLine(l, "d.puml", n++));
    }
    return OldActivityParser.parse(ls, "d.puml", Map.of(), Limits.defaults());
  }

  private static OldActivityDiagram ok(String... lines) {
    OldActivityParseResult r = run(lines);
    assertEquals(OldActivityParseResult.Outcome.OLD_ACTIVITY, r.outcome(), r.issues().toString());
    return r.diagram().orElseThrow();
  }

  @Test
  void otherFamiliesAreNotLegacyActivity() {
    assertEquals(OldActivityParseResult.Outcome.NOT_OLD_ACTIVITY, run("A --> B").outcome());
    assertEquals(OldActivityParseResult.Outcome.NOT_OLD_ACTIVITY, run("\"A\" -> \"B\" : hi").outcome());
    assertEquals(OldActivityParseResult.Outcome.NOT_OLD_ACTIVITY, run("state A", "[*] --> A").outcome());
    assertEquals(OldActivityParseResult.Outcome.NOT_OLD_ACTIVITY, run().outcome());
  }

  @Test
  void startActivitiesAliasesAndColours() {
    OldActivityDiagram d = ok("(*) --> \"First step\" as s1 #pink", "s1 -down->[to end] (*)");
    assertEquals(3, d.nodes().size());
    assertEquals(Kind.START, d.nodes().get(0).kind());
    assertEquals("s1", d.nodes().get(1).id());
    assertEquals("First step", d.nodes().get(1).text());
    assertEquals("#pink", d.nodes().get(1).colour());
    assertEquals(Kind.END, d.nodes().get(2).kind());
    OldActivityDiagram.Link l = d.links().get(1);
    assertEquals("to end", l.label());
    assertEquals(Hint.DOWN, l.arrow().hint().orElseThrow());
  }

  @Test
  void labelsBeforeAndAfterTheArrowAndStyles() {
    OldActivityDiagram d = ok("\"A\" -[#red]r->[label] \"B\"", "(*) -d-> [Multi\\nline] new", "new ..> \"A\"");
    assertEquals("label", d.links().get(0).label());
    assertEquals("#red", d.links().get(0).arrow().colour());
    assertEquals("Multi\\nline", d.links().get(1).label());
    assertTrue(d.links().get(2).arrow().dotted());
  }

  @Test
  void branchesContinueFromTheDecision() {
    OldActivityDiagram d = ok("(*) --> \"S\"", "if \"c?\" then", "  -->[yes] \"Y\"", "  --> (*)", "else",
        "  -->[no] \"N\"", "endif", "--> \"T\"");
    assertEquals(Kind.DECISION, d.nodes().stream().filter(n -> n.text().equals("c?")).findFirst().orElseThrow().kind());
    String dec = d.nodes().stream().filter(n -> n.kind() == Kind.DECISION).findFirst().orElseThrow().id();
    assertTrue(d.links().stream().anyMatch(l -> l.generated() && l.from().equals("S") && l.to().equals(dec)));
    assertTrue(d.links().stream().anyMatch(l -> l.from().equals(dec) && l.to().equals("Y") && l.label().equals("yes")));
    assertTrue(d.links().stream().anyMatch(l -> l.from().equals(dec) && l.to().equals("N")));
    // after endif the arrow continues from the end of the branch that did not end in (*)
    OldActivityDiagram.Link last = d.links().get(d.links().size() - 1);
    assertEquals("N", last.from());
    assertEquals("T", last.to());
  }

  @Test
  void barsAndPartitions() {
    OldActivityDiagram d = ok("partition \"Long Part\" #lightblue {", "  (*) --> ===B1===", "  partition In {",
        "    ===B1=== --> \"A\"", "  }", "}", "\"A\" --> (*)");
    assertEquals(2, d.partitions().size());
    assertEquals("Long Part.In", d.partitions().get(1).id());
    assertEquals("#lightblue", d.partitions().get(0).colour());
    assertEquals(Kind.BAR, d.nodes().stream().filter(n -> n.id().equals("B1")).findFirst().orElseThrow().kind());
    assertEquals("Long Part.start", d.nodes().get(0).id());
    assertEquals("end", d.nodes().get(d.nodes().size() - 1).id());
  }

  @Test
  void notesAttachToTheLastActivity() {
    OldActivityDiagram d = ok("(*) --> \"A\"", "note right", "  a note", "end note", "note left: on A");
    assertEquals(2, d.notes().size());
    assertEquals("A", d.notes().get(0).targetId());
    assertEquals(List.of("a note"), d.notes().get(0).note().text());
    assertEquals("A", d.notes().get(1).targetId());
  }

  @Test
  void errorsAreReportedOnTheLine() {
    // the oracle reads a lone declaration as a component statement and fails on the next line
    assertError(2, "\"Declared\" as d", "(*) --> d");
    assertError(2, "(*) --> \"A\"", "--> ");
    assertError(1, "--> \"A\"", "(*) --> \"B\"");
    assertError(2, "(*) --> \"A\"", "else");
  }

  private static void assertError(int line, String... src) {
    OldActivityParseResult r = run(src);
    assertEquals(OldActivityParseResult.Outcome.ERROR, r.outcome(), r.toString());
    assertEquals(line, r.issues().get(0).line());
  }

  @Test
  void hostileInputNeverThrows() {
    Random rnd = new Random(7);
    String[] bits = { "(*)", "(*top)", "-->", "->", "..>", "\"", "A", "B", "if", "then", "else", "endif", "partition",
        "{", "}", "===", "[", "]", "#red", "as", "note", "end note", ":", " ", "-[#red]r->", "-up->", "<-" };
    for (int k = 0; k < 3000; k++) {
      int n = 1 + rnd.nextInt(8);
      String[] lines = new String[n];
      for (int i = 0; i < n; i++) {
        StringBuilder sb = new StringBuilder();
        for (int j = rnd.nextInt(7); j >= 0; j--) {
          sb.append(bits[rnd.nextInt(bits.length)]);
          if (rnd.nextBoolean()) {
            sb.append(' ');
          }
        }
        lines[i] = sb.toString();
      }
      OldActivityParseResult r = run(lines);
      assertNotNull(r.outcome());
      assertFalse(r.outcome() == OldActivityParseResult.Outcome.ERROR && r.issues().isEmpty());
    }
  }

  @Test
  void longLinesAreLinear() {
    long t0 = System.nanoTime();
    run("(*) --> \"" + "a".repeat(200_000) + "\"", "(*) " + "-".repeat(100_000) + "> " + "[".repeat(50_000));
    run("(*) --> " + "x".repeat(300_000));
    assertTrue((System.nanoTime() - t0) / 1_000_000 < 5_000);
  }
}
