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
package org.hl7.fhir.uml.sequence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.sequence.Item.Group;
import org.hl7.fhir.uml.sequence.Item.Message;
import org.hl7.fhir.uml.sequence.Item.Note;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.api.Test;

class SequenceParserTest {

  private static ParseResult parse(String... lines) {
    List<SourceLine> l = new ArrayList<>();
    for (int i = 0; i < lines.length; i++) {
      l.add(new SourceLine(lines[i], "d.puml", i + 10));
    }
    return SequenceParser.parse(l, "d.puml", Map.of(), Limits.defaults());
  }

  private static SequenceDiagram ok(String... lines) {
    ParseResult r = parse(lines);
    assertEquals(ParseResult.Outcome.SEQUENCE, r.outcome(), r.issues().toString());
    return r.diagram().orElseThrow();
  }

  private static Message msg(SequenceDiagram d, int i) {
    return (Message) d.items().get(i);
  }

  @Test
  void anIncomingQuestionMarkHasItsOwnEndpoint() {
    SequenceDiagram d = ok("?-> A : incoming", "[-> A : border", "A -> : outgoing");
    assertEquals(End.INCOMING, msg(d, 0).fromEnd());
    assertEquals(End.LEFT_BORDER, msg(d, 1).fromEnd());
    assertEquals(End.UNSPECIFIED, msg(d, 2).toEnd());
  }

  @Test
  void aNoteCanNameAParticipantBeforeItsBoxDeclaration() {
    SequenceDiagram d = ok("note over A : note", "box B", "participant A", "end box");
    assertEquals(1, d.participants().size());
    assertEquals(0, d.participants().get(0).boxIndex());
  }

  @Test
  void participantsKeepDeclarationAndImplicitOrderAndOrderKeyword() {
    SequenceDiagram d = ok("participant \"Long Name\" as L <<svc>> order 5 #lightgreen", "actor A", "B -> A : x",
        "participant C order -1");
    List<String> ids = d.participants().stream().map(Participant::id).toList();
    assertEquals(List.of("C", "A", "B", "L"), ids);
    Participant l = d.participants().stream().filter(p -> p.id().equals("L")).findFirst().orElseThrow();
    assertEquals("Long Name", l.display());
    assertEquals("svc", l.stereotype());
    assertEquals("#lightgreen", l.color());
    assertEquals(5, l.order());
    assertEquals("C", d.participants().get(0).id());
    assertEquals("L", d.participants().get(3).id());
    Participant b = d.participants().stream().filter(p -> p.id().equals("B")).findFirst().orElseThrow();
    assertTrue(b.implicit());
    assertEquals(ParticipantKind.ACTOR,
        d.participants().stream().filter(p -> p.id().equals("A")).findFirst().orElseThrow().kind());
  }

  @Test
  void aliasForms() {
    SequenceDiagram d = ok("participant N as O", "participant \"Q\" as P", "participant R as \"Shown\"");
    assertEquals("N", d.participants().get(0).display());
    assertEquals("O", d.participants().get(0).id());
    assertEquals("Q", d.participants().get(1).display());
    assertEquals("P", d.participants().get(1).id());
    assertEquals("R", d.participants().get(2).id());
    assertEquals("Shown", d.participants().get(2).display());
  }

  @Test
  void arrowKindsAndDirections() {
    SequenceDiagram d = ok("A -> B", "B --> A", "A <- B", "A ->> B", "A <-> B", "A ->x B", "A o->o B", "A -[#red]> B",
        "A -[dashed,#red]> B", "A -[hidden]> B", "A -\\ B", "A //-- B");
    Message m0 = msg(d, 0);
    assertEquals("A", m0.from());
    assertEquals("B", m0.to());
    assertEquals(Head.FILLED, m0.toTip().head());
    assertFalse(m0.dotted());
    assertTrue(msg(d, 1).dotted());
    Message rev = msg(d, 2);
    assertEquals("B", rev.from());
    assertEquals("A", rev.to());
    assertTrue(rev.reversed());
    assertEquals(Head.THIN, msg(d, 3).toTip().head());
    assertEquals(Head.FILLED, msg(d, 4).fromTip().head());
    assertEquals(Head.FILLED, msg(d, 4).toTip().head());
    assertEquals(Tip.Marker.CROSS, msg(d, 5).toTip().marker());
    assertEquals(Tip.Marker.CIRCLE, msg(d, 6).fromTip().marker());
    assertEquals(Tip.Marker.CIRCLE, msg(d, 6).toTip().marker());
    assertEquals("#red", msg(d, 7).color());
    assertTrue(msg(d, 8).dotted());
    assertEquals("#red", msg(d, 8).color());
    assertTrue(msg(d, 9).hidden());
    assertEquals(Head.HALF_UPPER, msg(d, 10).toTip().head());
    assertTrue(msg(d, 11).reversed());
    assertEquals(Head.THIN_HALF_UPPER, msg(d, 11).toTip().head());
  }

  @Test
  void selfFoundLostAndBorders() {
    SequenceDiagram d = ok("participant A", "A -> A : self", "[-> A : in", "A ->] : out", "A ->", "A ->? : x");
    assertTrue(msg(d, 0).isSelf());
    assertEquals(End.LEFT_BORDER, msg(d, 1).fromEnd());
    assertNull(msg(d, 1).from());
    assertEquals(End.RIGHT_BORDER, msg(d, 2).toEnd());
    assertEquals(End.UNSPECIFIED, msg(d, 3).toEnd());
    assertEquals(End.LOST, msg(d, 4).toEnd());
    assertEquals("out", msg(d, 2).label());
  }

  @Test
  void labelStartsAfterFirstColon() {
    SequenceDiagram d = ok("A -> B : x : y", "A -> B :", "A -> B");
    assertEquals("x : y", msg(d, 0).label());
    assertNull(msg(d, 1).label());
    assertNull(msg(d, 2).label());
  }

  @Test
  void shortcutsApplyToTheRightParticipant() {
    SequenceDiagram d = ok("A -> B ++ #red : x", "B --> A -- : y", "A -> C ** : z", "A -> D !!", "A -> B --++ : w");
    assertEquals(List.of(new Shortcut(LifecycleAction.ACTIVATE, "B", "#red")), msg(d, 0).shortcuts());
    assertEquals(List.of(new Shortcut(LifecycleAction.DEACTIVATE, "B", null)), msg(d, 1).shortcuts());
    assertEquals(LifecycleAction.CREATE, msg(d, 2).shortcuts().get(0).action());
    assertEquals(LifecycleAction.DESTROY, msg(d, 3).shortcuts().get(0).action());
    assertEquals(2, msg(d, 4).shortcuts().size());
    assertTrue(d.participants().stream().filter(p -> p.id().equals("C")).findFirst().orElseThrow().created());
  }

  @Test
  void groupsNestAndKeepBranches() {
    SequenceDiagram d = ok("alt cond", "A -> B", "else other", "A -> C", "loop #lightblue 3 times", "A -> B", "end",
        "end", "group Order [[#n{tip} details]]", "end", "group Title [secondary]", "end", "ALT x", "END");
    Group alt = (Group) d.items().get(0);
    assertEquals(Item.GroupKind.ALT, alt.kind());
    assertEquals("alt", alt.tabText());
    assertEquals("cond", alt.label());
    assertEquals(2, alt.branches().size());
    assertEquals("other", alt.branches().get(1).condition());
    Group loop = (Group) alt.branches().get(1).items().get(1);
    assertEquals("#lightblue", loop.color());
    assertEquals("3 times", loop.label());
    Group g = (Group) d.items().get(1);
    assertEquals("Order", g.tabText());
    assertEquals("[[#n{tip} details]]", g.label());
    Group g2 = (Group) d.items().get(2);
    assertEquals("Title", g2.tabText());
    assertEquals("secondary", g2.label());
  }

  @Test
  void unclosedGroupIsKeptButStrayEndIsAnError() {
    SequenceDiagram d = ok("alt x", "A -> B");
    assertEquals(1, d.items().size());
    ParseResult r = parse("A -> B", "end");
    assertTrue(r.isError());
    assertEquals("Cannot create group", r.issues().get(0).message());
    assertEquals(11, r.issues().get(0).line());
    assertTrue(parse("A -> B", "else").isError());
  }

  @Test
  void notes() {
    SequenceDiagram d = ok("A -> B", "note left of A #lightblue : hi\\nthere", "note over A, B", "line 1", "", "line 3",
        "end note", "note right : short", "/ note right of B : same", "hnote over A : h", "note across : all",
        "note left: tight");
    Note n0 = (Note) d.items().get(1);
    assertEquals(Item.NotePosition.LEFT, n0.position());
    assertEquals(List.of("A"), n0.participants());
    assertEquals("#lightblue", n0.color());
    assertEquals(List.of("hi\\nthere"), n0.text());
    Note n1 = (Note) d.items().get(2);
    assertEquals(List.of("A", "B"), n1.participants());
    assertEquals(List.of("line 1", "", "line 3"), n1.text());
    assertTrue(((Note) d.items().get(3)).shortForm());
    Note slash = (Note) d.items().get(4);
    assertTrue(slash.sameRow() && slash.legacySlash());
    assertEquals(Item.NoteKind.HNOTE, ((Note) d.items().get(5)).kind());
    assertEquals(Item.NotePosition.ACROSS, ((Note) d.items().get(6)).position());
    assertEquals(List.of("tight"), ((Note) d.items().get(7)).text());
  }

  @Test
  void aTableHeaderIsKeptInsideTheNote() {
    SequenceDiagram d = ok("A -> B", "note right of B", "|= A |= B |", "|= Total |", "end note", "B -> A");
    assertEquals(List.of("|= A |= B |", "|= Total |"), ((Note) d.items().get(1)).text());
    assertTrue(d.items().get(2) instanceof Message);
  }

  @Test
  void structuralStatements() {
    SequenceDiagram d = ok("A -> B", "== Part ==", "====", "...", "... later ...", "|||", "||45||", "ref over A, B : see",
        "ref over A", "body", "end ref", "newpage Next", "autoactivate on", "return back");
    assertEquals("Part", ((Item.Divider) d.items().get(1)).text());
    assertNull(((Item.Divider) d.items().get(2)).text());
    assertNull(((Item.Delay) d.items().get(3)).text());
    assertEquals("later", ((Item.Delay) d.items().get(4)).text());
    assertEquals(25, ((Item.Spacing) d.items().get(5)).pixels());
    assertEquals(45, ((Item.Spacing) d.items().get(6)).pixels());
    assertEquals(List.of("A", "B"), ((Item.Ref) d.items().get(7)).participants());
    assertEquals(List.of("body"), ((Item.Ref) d.items().get(8)).text());
    assertEquals("Next", ((Item.NewPage) d.items().get(9)).title());
    assertEquals(2, d.pageCount());
    assertTrue(((Item.AutoActivate) d.items().get(10)).on());
    assertEquals("back", ((Item.Return) d.items().get(11)).label());
  }

  @Test
  void autonumberForms() {
    SequenceDiagram d = ok("autonumber", "autonumber 10", "autonumber 10 5", "autonumber \"<b>000\"",
        "autonumber 5 \"(#)\"", "autonumber stop", "autonumber resume", "autonumber resume \"x\"", "autonumber 1.1.1",
        "autonumber inc A", "A -> B");
    Item.AutoNumber a2 = (Item.AutoNumber) d.items().get(2);
    assertEquals("10", a2.start());
    assertEquals(5, a2.step());
    assertEquals("<b>000", ((Item.AutoNumber) d.items().get(3)).format());
    Item.AutoNumber a4 = (Item.AutoNumber) d.items().get(4);
    assertEquals("5", a4.start());
    assertEquals("(#)", a4.format());
    assertEquals(Item.AutoNumberMode.STOP, ((Item.AutoNumber) d.items().get(5)).mode());
    assertEquals(Item.AutoNumberMode.RESUME, ((Item.AutoNumber) d.items().get(6)).mode());
    assertEquals("x", ((Item.AutoNumber) d.items().get(7)).format());
    assertEquals("1.1.1", ((Item.AutoNumber) d.items().get(8)).start());
    assertEquals("A", ((Item.AutoNumber) d.items().get(9)).level());
    assertTrue(parse("A -> B", "autonumber abc").isError());
  }

  @Test
  void boxesAndParticipantBodies() {
    SequenceDiagram d = ok("box \"Group\" #pink", "participant A", "box inner", "participant B", "end box", "end box",
        "participant C", "participant D [", "=Title", "line two", "]");
    assertEquals(2, d.boxes().size());
    assertEquals("Group", d.boxes().get(0).title());
    assertEquals("#pink", d.boxes().get(0).color());
    assertEquals(0, d.boxes().get(1).parent());
    assertEquals(1, d.participants().get(1).boxIndex());
    assertEquals(-1, d.participants().get(2).boxIndex());
    assertEquals(List.of("=Title", "line two"), d.participants().get(3).body());
    ParseResult r = parse("participant A", "end box");
    assertEquals("Missing starting box", r.issues().get(0).message());
  }

  @Test
  void sharedStatementsBecomeDirectives() {
    SequenceDiagram d = ok("title My title", "header", "left", "end header", "legend right", "text", "end legend",
        "skinparam sequence {", "ArrowColor red", "}", "skinparam maxMessageSize 100", "hide footbox", "A -> B");
    assertEquals("title", d.directives().get(0).keyword());
    assertEquals("My title", d.directives().get(0).text());
    assertEquals(List.of("left"), d.directives().get(1).body());
    assertEquals("right", d.directives().get(2).option());
    assertEquals("sequence", d.directives().get(3).option());
    assertEquals(List.of("ArrowColor red"), d.directives().get(3).body());
    assertEquals("maxMessageSize 100", d.directives().get(4).text());
    assertFalse(d.footbox());
  }

  @Test
  void errorsAreReportedAtTheOffendingLine() {
    assertError("Syntax Error?", 11, "A -> B", "A");
    assertError("No such color", 10, "participant A #notacolor");
    assertError("Send a message before using 'return'", 10, "return x");
    assertError("Syntax Error?", 10, "participant my-svc");
    assertError("Syntax Error?", 11, "participant A", "A - > B");
    assertError("Put a message to \"C\" immediately after its create command", 12, "participant B", "create C",
        "B -> B");
    assertError("Put a message to \"B\" immediately after its create command", 11, "create B", "title Setup", "A -> B");
  }

  private static void assertError(String message, int line, String... src) {
    ParseResult r = parse(src);
    assertTrue(r.isError(), "expected an error for " + List.of(src));
    assertTrue(r.diagram().isEmpty());
    assertEquals(message, r.issues().get(0).message());
    assertEquals(line, r.issues().get(0).line());
  }

  @Test
  void otherDiagramKindsAreRecognised() {
    assertEquals(ParseResult.Outcome.NOT_SEQUENCE, parse("class Foo {", "}").outcome());
    assertEquals(ParseResult.Outcome.NOT_SEQUENCE, parse("my-a -> my-b : x").outcome());
    assertEquals(ParseResult.Outcome.NOT_SEQUENCE, parse("A -[dashed]> B : x").outcome());
    assertEquals(ParseResult.Outcome.NOT_SEQUENCE, parse("...").outcome());
    assertEquals(ParseResult.Outcome.SEQUENCE, parse("participant A", "A -[dashed]> B : x").outcome());
  }

  @Test
  void errorsInIncludedFilesAreReportedAgainstTheDiagram() {
    List<SourceLine> l = List.of(new SourceLine("A -> B", "d.puml", 1), new SourceLine("bogus words", "inc.puml", 7));
    ParseResult r = SequenceParser.parse(l, "d.puml", Map.of(), Limits.defaults());
    assertTrue(r.isError());
    assertEquals(0, r.issues().get(0).line());
    assertTrue(r.issues().get(0).message().contains("at line 7 of inc.puml"));
  }

  @Test
  void elementLimitIsAnError() {
    List<SourceLine> l = new ArrayList<>();
    for (int i = 0; i < 50; i++) {
      l.add(new SourceLine("A -> B", "d.puml", i + 1));
    }
    ParseResult r = SequenceParser.parse(l, "d.puml", Map.of(), Limits.defaults().withMaxElements(10));
    assertTrue(r.isError());
  }

  @Test
  void neverThrowsOnGarbage() {
    String[] bits = { "A", "->", "-->", "[", "]", "\"", "note", "over", "left", "of", ":", ",", "#", "#red", "alt",
        "end", "else", "participant", "as", "<<", ">>", "order", "box", "autonumber", "ref", "...", "==", "|||",
        "skinparam", "{", "}", "\\n", "x", "o", "++", "--", "create", "return", "<style>", "legend", "title", "&", "/",
        "?", "{a}", "!!", "**", "-[", "]>" };
    Random rnd = new Random(42);
    for (int i = 0; i < 4000; i++) {
      int n = 1 + rnd.nextInt(5);
      List<SourceLine> l = new ArrayList<>();
      for (int j = 0; j < n; j++) {
        StringBuilder sb = new StringBuilder();
        int k = 1 + rnd.nextInt(6);
        for (int q = 0; q < k; q++) {
          sb.append(bits[rnd.nextInt(bits.length)]);
          if (rnd.nextBoolean()) {
            sb.append(' ');
          }
        }
        l.add(new SourceLine(sb.toString(), "d.puml", j + 1));
      }
      ParseResult r = SequenceParser.parse(l, "d.puml", Map.of(), Limits.defaults());
      assertTrue(r.isError() == r.diagram().isEmpty() || r.outcome() == ParseResult.Outcome.NOT_SEQUENCE);
    }
  }

  @Test
  void deepNestingDoesNotOverflow() {
    List<SourceLine> l = new ArrayList<>();
    for (int i = 0; i < 5000; i++) {
      l.add(new SourceLine("alt x", "d.puml", i + 1));
    }
    ParseResult r = SequenceParser.parse(l, "d.puml", Map.of(), Limits.defaults());
    assertTrue(r.outcome() == ParseResult.Outcome.SEQUENCE || r.isError());
  }
}
