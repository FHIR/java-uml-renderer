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
package org.hl7.fhir.uml.graph.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.graph.GraphNote;
import org.hl7.fhir.uml.graph.state.State.StateKind;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.api.Test;

class StateParserTest {

  private static StateParseResult run(String... lines) {
    List<SourceLine> ls = new ArrayList<>();
    int n = 1;
    for (String l : lines) {
      ls.add(new SourceLine(l, "d.puml", n++));
    }
    return StateParser.parse(ls, "d.puml", Map.of(), Limits.defaults());
  }

  private static StateDiagram ok(String... lines) {
    StateParseResult r = run(lines);
    assertEquals(StateParseResult.Outcome.STATE, r.outcome(), r.issues().toString());
    return r.diagram().orElseThrow();
  }

  @Test
  void otherFamiliesAreNotState() {
    assertEquals(StateParseResult.Outcome.NOT_STATE, run("A --> B").outcome());
    assertEquals(StateParseResult.Outcome.NOT_STATE, run("class A", "A --> B").outcome());
    assertEquals(StateParseResult.Outcome.NOT_STATE, run().outcome());
    assertEquals(StateParseResult.Outcome.NOT_STATE, run("(*) --> \"A\"").outcome());
    // a note's text is not a statement
    assertEquals(StateParseResult.Outcome.NOT_STATE,
        run("class A", "note right of A", "state of the art [*]", "end note").outcome());
  }

  @Test
  void startEndAndTransitions() {
    StateDiagram d = ok("[*] --> A : go", "A -[#red,bold]-> B", "B <-- A", "B --> [*]");
    assertEquals(4, d.states().size()); // start, A, B, end
    assertEquals(4, d.transitions().size());
    Transition t0 = d.transitions().get(0);
    assertEquals("go", t0.label());
    assertEquals(StateKind.START, d.state(t0.from()).kind());
    Transition t1 = d.transitions().get(1);
    assertEquals("#red", t1.arrow().colour());
    assertTrue(t1.arrow().bold());
    Transition t2 = d.transitions().get(2);
    assertEquals("A", t2.from());
    assertEquals("B", t2.to());
    assertEquals(StateKind.END, d.state(d.transitions().get(3).to()).kind());
  }

  @Test
  void declarationsAndDescriptions() {
    StateDiagram d = ok("state \"Long name\" as L <<svc>> #pink", "state ua as \"Alias First\"", "L : one", "L : two",
        "state C <<choice>>", "state S [[http://x.org]]");
    State l = d.state("L");
    assertEquals("Long name", l.name());
    assertEquals(List.of("svc"), l.stereotypes());
    assertEquals("#pink", l.colour());
    assertEquals(List.of("one", "two"), l.description());
    assertEquals("Alias First", d.state("ua").name());
    assertEquals(StateKind.CHOICE, d.state("C").kind());
    assertEquals("[[http://x.org]]", d.state("S").url());
  }

  @Test
  void compositesNestAndRegionsDivide() {
    StateDiagram d = ok("state O {", "  state I {", "    state A", "  }", "  --", "  state B", "}", "state E <<end>>",
        "X --> A");
    assertEquals("O.I.A", d.state("O.I.A").id());
    assertTrue(d.state("O").composite());
    assertEquals("-", d.state("O").dividers());
    assertEquals(1, d.state("O.B").region());
    assertEquals(0, d.state("O.I").region());
    assertEquals(StateKind.END, d.state("E").kind());
    assertEquals("O.I.A", d.transitions().get(0).to());
  }

  @Test
  void dottedNamesNestAndOnlyDeclaredPrefixesMayBeUsed() {
    StateDiagram d = ok("state A.b.c", "A.b.c --> X");
    assertTrue(d.state("A").composite());
    assertTrue(d.state("A.b").composite());
    assertEquals("c", d.state("A.b.c").name());
    StateParseResult bad = run("[*] --> P.q.r");
    assertEquals(StateParseResult.Outcome.ERROR, bad.outcome());
    assertEquals(1, bad.issues().get(0).line());

    StateParseResult missingPrefix = run("state P.q", "state X", "P.q --> X.y");
    assertEquals(StateParseResult.Outcome.ERROR, missingPrefix.outcome());
    assertEquals("Declare a dotted state under 'X' to reference 'X.y'", missingPrefix.issues().get(0).message());
    assertEquals(3, missingPrefix.issues().get(0).line());
    assertEquals("X.y", ok("state P.q", "state X", "P.q --> X.y", "state X.z").transitions().get(0).to());
  }

  @Test
  void historyAndNotes() {
    StateDiagram d = ok("state C {", "  state A", "}", "[*] --> C[H]", "X --> C[H*]", "state X", "note right of A : hi",
        "note on link : l", "note \"free\" as N");
    assertEquals(StateKind.HISTORY, d.state("C.[H]").kind());
    assertEquals(StateKind.DEEP_HISTORY, d.state("C.[H*]").kind());
    assertEquals(3, d.notes().size());
    assertEquals("C.A", d.notes().get(0).targetId());
    assertEquals(GraphNote.Position.RIGHT, d.notes().get(0).note().position());
    assertEquals(d.transitions().size() - 1, d.notes().get(1).transition());
    assertEquals("N", d.notes().get(2).note().alias());
  }

  @Test
  void sharedStatements() {
    StateDiagram d = ok("left to right direction", "hide empty description", "skinparam state {", "  BackgroundColor red",
        "}", "title T", "state A");
    assertTrue(d.leftToRight());
    assertTrue(d.hideEmptyDescription());
    assertEquals(2, d.directives().size());
  }

  @Test
  void errorsAreReportedOnTheLine() {
    assertError(2, "state A", "state \"\"");
    assertError(1, "state A [", "x", "]");
    assertError(2, "[*] --> A", "A --> [*] #red");
    assertError(1, "state p <<inputPin>>");
    assertError(2, "state A", "garbage here !!");
  }

  private static void assertError(int line, String... src) {
    StateParseResult r = run(src);
    assertEquals(StateParseResult.Outcome.ERROR, r.outcome(), r.toString());
    assertEquals(line, r.issues().get(0).line());
  }

  @Test
  void hostileInputNeverThrows() {
    Random rnd = new Random(42);
    String[] bits = { "state", "[*]", "-->", "{", "}", "--", "||", "<<", ">>", "#", "\"", "note", "end note", "A", "B",
        ":", "[[", "]]", "[H*]", "as", " ", ".", "-[#red]->", "<-", "skinparam", "legend" };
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
      StateParseResult r = run(lines);
      assertNotNull(r.outcome());
      assertFalse(r.outcome() == StateParseResult.Outcome.ERROR && r.issues().isEmpty());
    }
  }

  @Test
  void longLinesAreLinear() {
    String big = "state " + "a".repeat(200_000);
    long t0 = System.nanoTime();
    run(big, "[*] --> " + "-".repeat(100_000) + ">" + "b".repeat(100_000));
    run("[*] --> A " + ":".repeat(100_000), "A : " + "x ".repeat(100_000));
    assertTrue((System.nanoTime() - t0) / 1_000_000 < 5_000);
  }

  @Test
  void elementLimitIsAnError() {
    Limits small = Limits.defaults().withMaxElements(5);
    List<SourceLine> ls = new ArrayList<>();
    for (int i = 0; i < 20; i++) {
      ls.add(new SourceLine("state S" + i, "d.puml", i + 1));
    }
    StateParseResult r = StateParser.parse(ls, "d.puml", Map.of(), small);
    assertEquals(StateParseResult.Outcome.ERROR, r.outcome());
  }
}
