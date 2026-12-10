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
package org.hl7.fhir.uml.graph.clazz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.graph.clazz.Member.Kind;
import org.hl7.fhir.uml.graph.clazz.Member.Visibility;
import org.hl7.fhir.uml.graph.clazz.Relation.Direction;
import org.hl7.fhir.uml.graph.clazz.Relation.End;
import org.hl7.fhir.uml.graph.clazz.Relation.LabelArrow;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.api.Test;

class ClassParserTest {

  private static ClassParseResult run(String... lines) {
    List<SourceLine> ls = new ArrayList<>();
    int n = 1;
    for (String l : lines) {
      ls.add(new SourceLine(l, "d.puml", n++));
    }
    return ClassParser.parse(ls, "d.puml", Map.of(), Limits.defaults());
  }

  private static ClassDiagram ok(String... lines) {
    ClassParseResult r = run(lines);
    assertEquals(ClassParseResult.Outcome.CLASS, r.outcome(), r.issues().toString());
    return r.diagram().orElseThrow();
  }

  private static Entity entity(ClassDiagram d, String id) {
    return d.entities().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
  }

  private static void errorAt(int line, String... lines) {
    ClassParseResult r = run(lines);
    assertEquals(ClassParseResult.Outcome.ERROR, r.outcome());
    assertEquals(line, r.issues().get(0).line());
    assertEquals("d.puml", r.issues().get(0).file());
  }

  @Test
  void kindsAndNames() {
    ClassDiagram d = ok("class A", "interface I", "abstract class Ab", "abstract Ab2", "enum E", "annotation An",
        "entity En", "exception Ex", "metaclass Mc", "stereotype St", "struct S", "protocol P", "Class B");
    assertEquals(EntityKind.CLASS, entity(d, "A").kind());
    assertEquals(EntityKind.INTERFACE, entity(d, "I").kind());
    assertEquals(EntityKind.ABSTRACT_CLASS, entity(d, "Ab").kind());
    assertEquals("abstract class", entity(d, "Ab").kindWord());
    assertEquals(EntityKind.ABSTRACT_CLASS, entity(d, "Ab2").kind());
    assertEquals(EntityKind.ENUM, entity(d, "E").kind());
    assertEquals(EntityKind.ANNOTATION, entity(d, "An").kind());
    assertEquals(EntityKind.ENTITY, entity(d, "En").kind());
    assertEquals(EntityKind.EXCEPTION, entity(d, "Ex").kind());
    assertEquals(EntityKind.METACLASS, entity(d, "Mc").kind());
    assertEquals(EntityKind.STEREOTYPE, entity(d, "St").kind());
    assertEquals(EntityKind.STRUCT, entity(d, "S").kind());
    assertEquals(EntityKind.PROTOCOL, entity(d, "P").kind());
    assertEquals(EntityKind.CLASS, entity(d, "B").kind());
    assertFalse(entity(d, "A").implicit());
  }

  @Test
  void aliasesAndLongNames() {
    ClassDiagram d = ok("class \"Long Name\" as L", "class M as \"Other Name\"", "class \"Quoted\"");
    assertEquals("Long Name", entity(d, "L").display());
    assertEquals("Other Name", entity(d, "M").display());
    assertEquals("Quoted", entity(d, "Quoted").display());
    errorAt(2, "class A", "class A as B");
  }

  @Test
  void genericsStereotypesColoursLinks() {
    ClassDiagram d = ok("class A<T, U> <<svc>> <<Two>> [[http://e.org/a{tip} label]] #pink",
        "class B << (X,#FF7700) Name >>", "class C <T extends B>", "class D #red/blue", "class E #pink;line:red;text:blue",
        "class F [[page.html]] #pink", "class G ##[dashed]");
    Entity a = entity(d, "A");
    assertEquals("T, U", a.generic());
    assertEquals(2, a.stereotypes().size());
    assertEquals("svc", a.stereotypes().get(0).text());
    assertEquals("#pink", a.colour());
    assertEquals("http://e.org/a{tip} label", a.link().raw());
    Stereotype spot = entity(d, "B").stereotypes().get(0);
    assertTrue(spot.hasSpot());
    assertEquals("X", spot.spotChar());
    assertEquals("#FF7700", spot.spotColor());
    assertEquals("Name", spot.text());
    assertEquals("T extends B", entity(d, "C").generic());
    assertEquals("#red/blue", entity(d, "D").colour());
    assertEquals("#pink;line:red;text:blue", entity(d, "E").colour());
    assertEquals("page.html", entity(d, "F").link().raw());
    assertEquals("#pink", entity(d, "F").colour());
  }

  @Test
  void urlOfSetsTheEntityLink() {
    ClassDiagram d = ok("URL OF A is [[http://e.org/b]]", "class A", "class B", "url of B [[http://e.org/b{tip}]]",
        "url of Nobody is [[http://e.org/x]]");
    assertEquals("http://e.org/b", entity(d, "A").link().raw());
    assertEquals("http://e.org/b{tip}", entity(d, "B").link().raw());
    assertEquals(2, d.entities().size());
    assertEquals("p.C", entity(ok("package p {", "class C", "}", "url of C is [[u]]"), "p.C").id());
    assertEquals("u", entity(ok("package p {", "class C", "}", "url of C is [[u]]"), "p.C").link().raw());
  }

  /** Decision 1446: a {@code url of} line resolves its name from the package it is written in, as a relation does. */
  @Test
  void urlOfIsScopedLikeARelation() {
    // inside Q, after the declaration: Q.A, as "B --> A" in Q resolves
    ClassDiagram d = ok("package P {", "class A", "}", "package Q {", "class A", "class B", "url of A is [[q]]",
        "B --> A", "}");
    assertEquals(null, entity(d, "P.A").link());
    assertEquals("q", entity(d, "Q.A").link().raw());
    assertEquals("Q.A", d.relations().get(0).right());
    // inside Q, before Q's declaration
    d = ok("package P {", "class A", "}", "package Q {", "url of A is [[q]]", "class A", "}");
    assertEquals(null, entity(d, "P.A").link());
    assertEquals("q", entity(d, "Q.A").link().raw());
    // inside P, both orders
    d = ok("package P {", "url of A is [[p]]", "class A", "}", "package Q {", "class A", "}");
    assertEquals("p", entity(d, "P.A").link().raw());
    assertEquals(null, entity(d, "Q.A").link());
    d = ok("package P {", "class A", "}", "package Q {", "class A", "}", "package P {", "url of A is [[p]]", "}");
    assertEquals("p", entity(d, "P.A").link().raw());
    assertEquals(null, entity(d, "Q.A").link());
    // outside both, before and after: the first declared, as a relation's end; a qualified name picks its package
    d = ok("url of A is [[r]]", "package P {", "class A", "}", "package Q {", "class A", "}", "url of Q.A is [[qa]]");
    assertEquals("r", entity(d, "P.A").link().raw());
    assertEquals("qa", entity(d, "Q.A").link().raw());
  }

  @Test
  void membersAndModifiers() {
    ClassDiagram d = ok("class A {", "+pub : int", "-priv()", "#prot : int", "~pkg", "{static} +s : int",
        "{abstract} am()", "+ {static} t", "{field} +fm()", "{method} mf : int", "{other} o", "+x", "plain", "", "}");
    List<Member> m = entity(d, "A").members();
    assertEquals(Visibility.PUBLIC, m.get(0).visibility());
    assertEquals("pub : int", m.get(0).text());
    assertEquals(Kind.FIELD, m.get(0).kind());
    assertEquals(Kind.METHOD, m.get(1).kind());
    assertEquals(Visibility.PRIVATE, m.get(1).visibility());
    assertEquals(Visibility.PROTECTED, m.get(2).visibility());
    assertEquals(Visibility.PACKAGE, m.get(3).visibility());
    assertTrue(m.get(4).isStatic());
    assertEquals("s : int", m.get(4).text());
    assertTrue(m.get(5).isAbstract());
    assertEquals(Kind.METHOD, m.get(5).kind());
    assertTrue(m.get(6).isStatic());
    assertEquals("t", m.get(6).text());
    assertEquals(Kind.FIELD, m.get(7).kind(), "{field} forces a field");
    assertEquals(Kind.METHOD, m.get(8).kind(), "{method} forces a method");
    assertEquals("{other} o", m.get(9).text());
    assertEquals("+x", m.get(10).text(), "a single character keeps its marker");
    assertEquals(Visibility.NONE, m.get(10).visibility());
    assertEquals("plain", m.get(11).text());
    assertEquals(Kind.BLANK, m.get(12).kind());
    assertTrue(entity(d, "A").hasBody());
  }

  @Test
  void separators() {
    ClassDiagram d = ok("class A {", "+f1", "--", "+m1", "..", "==", "__", "-- Group --", ".. <color:red>Red</color> ..",
        "-----", "}");
    List<Member> m = entity(d, "A").members();
    assertEquals(Kind.SEPARATOR, m.get(1).kind());
    assertEquals('-', m.get(1).separator());
    assertEquals('.', m.get(3).separator());
    assertEquals('=', m.get(4).separator());
    assertEquals('_', m.get(5).separator());
    assertEquals("Group", m.get(6).text());
    assertEquals("<color:red>Red</color>", m.get(7).text());
    assertEquals('.', m.get(7).separator());
    assertEquals(Kind.SEPARATOR, m.get(8).kind());
  }

  @Test
  void membersByColon() {
    ClassDiagram d = ok("class A", "A : +f : int", "A : {static} s", "B : +g()", "A   :   +h");
    assertEquals(3, entity(d, "A").members().size());
    assertEquals("f : int", entity(d, "A").members().get(0).text());
    assertTrue(entity(d, "A").members().get(1).isStatic());
    assertTrue(entity(d, "B").implicit());
    assertEquals(Kind.METHOD, entity(d, "B").members().get(0).kind());
    errorAt(2, "class A", "A:+f:int");
  }

  @Test
  void bodyOnNextLineAndOneLine() {
    ClassDiagram d = ok("class A", "{", "+x : int", "}", "class B {}");
    assertEquals(1, entity(d, "A").members().size());
    assertTrue(entity(d, "B").hasBody());
  }

  /** The oracle rejects a body written on the opening line, and one never closed, at the opening line (decision 1332). */
  @Test
  void bodyOnTheOpeningLineOrNeverClosedIsAnErrorAtTheOpeningLine() {
    errorAt(2, "class A", "class C { +y }");
    errorAt(1, "class A {", "+x");
    errorAt(4, "class A {", "}", "class B", "enum E {", "A");
    ok("package p {", "class A", "}", "package q {", "class B");
  }

  @Test
  void relationEnds() {
    ClassDiagram d = ok("class A", "A <|-- B", "A *-- C", "A o-- D", "A --> E", "A ..> F", "A ..|> G", "A --+ H",
        "A --x I", "A --# J", "A --0 K", "A }o--o{ L", "A ||--|{ M", "A }|..|| N", "A |o--o| O", "A <|--|> P",
        "A --^ Q", "A -(0)- R", "A <<-- S", "A -->> T");
    List<Relation> r = d.relations();
    assertEquals(End.EXTENDS, r.get(0).leftEnd());
    assertEquals(End.NONE, r.get(0).rightEnd());
    assertEquals(2, r.get(0).length());
    assertEquals(End.COMPOSITION, r.get(1).leftEnd());
    assertEquals(End.AGGREGATION, r.get(2).leftEnd());
    assertEquals(End.ARROW, r.get(3).rightEnd());
    assertTrue(r.get(4).dotted());
    assertEquals(End.EXTENDS, r.get(5).rightEnd());
    assertEquals(End.NESTED, r.get(6).rightEnd());
    assertEquals(End.CROSS, r.get(7).rightEnd());
    assertEquals(End.SQUARE, r.get(8).rightEnd());
    assertEquals(End.CIRCLE, r.get(9).rightEnd());
    assertEquals(End.CROW_ZERO_MANY, r.get(10).leftEnd());
    assertEquals(End.CROW_ZERO_MANY, r.get(10).rightEnd());
    assertEquals(End.CROW_ONE, r.get(11).leftEnd());
    assertEquals(End.CROW_ONE_MANY, r.get(11).rightEnd());
    assertEquals(End.CROW_ONE_MANY, r.get(12).leftEnd());
    assertEquals(End.CROW_ONE, r.get(12).rightEnd());
    assertEquals(End.CROW_ZERO_ONE, r.get(13).leftEnd());
    assertEquals(End.CROW_ZERO_ONE, r.get(13).rightEnd());
    assertEquals(End.EXTENDS, r.get(14).leftEnd());
    assertEquals(End.EXTENDS, r.get(14).rightEnd());
    assertEquals(End.EXTENDS, r.get(15).rightEnd());
    assertEquals(End.LOLLIPOP, r.get(16).leftEnd());
    assertEquals(End.OPEN_ARROW, r.get(17).leftEnd());
    assertEquals(End.OPEN_ARROW, r.get(18).rightEnd());
    errorAt(2, "class A", "A |>-- B");
  }

  @Test
  void relationOperandsStaySourceOrder() {
    ClassDiagram d = ok("class A", "class B", "A <-- B");
    Relation r = d.relations().get(0);
    assertEquals("A", r.left());
    assertEquals("B", r.right());
    assertEquals(End.ARROW, r.leftEnd());
  }

  @Test
  void relationLengthHintsHiddenAndStyle() {
    ClassDiagram d = ok("class A", "A -> B", "A ---> C", "A -up-> D", "A -right[#red]-> E", "A -[#green]down-> F",
        "A --up-- G", "A -[hidden]-> H", "A -[norank]-> I", "A -[#red,dashed,thickness=2]-> J", "A .[#blue].> K",
        "A -left-|> L", "A -[bold]-> M", "A -d- N");
    List<Relation> r = d.relations();
    assertEquals(1, r.get(0).length());
    assertEquals(3, r.get(1).length());
    assertEquals(Direction.UP, r.get(2).direction());
    assertEquals(2, r.get(2).length(), "both sides of the word count");
    assertEquals(Direction.RIGHT, r.get(3).direction());
    assertEquals("#red", r.get(3).style().colour());
    assertEquals(Direction.DOWN, r.get(4).direction());
    assertEquals("#green", r.get(4).style().colour());
    assertEquals(4, r.get(5).length());
    assertTrue(r.get(6).hidden());
    assertEquals(2, r.get(6).length());
    assertTrue(r.get(7).norank());
    assertTrue(r.get(8).style().dashed());
    assertEquals(2.0, r.get(8).style().thickness());
    assertTrue(r.get(9).dotted());
    assertEquals("#blue", r.get(9).style().colour());
    assertEquals(Direction.LEFT, r.get(10).direction());
    assertEquals(End.EXTENDS, r.get(10).rightEnd());
    assertTrue(r.get(11).style().bold());
    assertEquals(Direction.DOWN, r.get(12).direction());
    errorAt(2, "class A", "A -[#red;#blue]-> B");
  }

  @Test
  void relationLabelsAndMultiplicities() {
    ClassDiagram d = ok("class A", "A \"1\" --> \"0..*\" B : has", "A --> C : a : b", "A-->D:x", "A --> E : label >",
        "A --> F : < label", "A --> G : < label >", "A --> H : label>", "A \"x\" -- I", "A -- \"n\" J",
        "A [key] -- K");
    List<Relation> r = d.relations();
    assertEquals("1", r.get(0).leftLabel());
    assertEquals("0..*", r.get(0).rightLabel());
    assertEquals("has", r.get(0).label());
    assertEquals("a : b", r.get(1).label());
    assertEquals("x", r.get(2).label());
    assertEquals("D", r.get(2).right());
    assertEquals("label", r.get(3).label());
    assertEquals(LabelArrow.RIGHT, r.get(3).labelArrow());
    assertEquals("label", r.get(4).label());
    assertEquals(LabelArrow.LEFT, r.get(4).labelArrow());
    assertEquals("label >", r.get(5).label(), "only the first marker is removed");
    assertEquals("label>", r.get(6).label());
    assertEquals(LabelArrow.NONE, r.get(6).labelArrow());
    assertEquals("x", r.get(7).leftLabel());
    assertEquals("n", r.get(8).rightLabel());
    assertEquals("key", r.get(9).leftQualifier() == null ? r.get(9).rightQualifier() : r.get(9).leftQualifier());
    errorAt(3, "class A", "class B", "A --> B :");
  }

  @Test
  void lollipopNeedsADeclaredOtherEnd() {
    ok("class A", "interface I", "A ()- I");
    ok("class A", "A -( I");
    errorAt(2, "class A", "A ()- I");
    errorAt(2, "class A", "I -() A");
  }

  @Test
  void associationClassAndDiamonds() {
    ClassDiagram d = ok("class A", "class B", "class C", "(A, B) .. C : label", "diamond D", "circle \"Name\" as Ci",
        "<> E", "() Lp", "() \"I\" as ii");
    assertEquals(1, d.associations().size());
    assertEquals("C", d.associations().get(0).via());
    assertTrue(d.associations().get(0).dotted());
    assertEquals(EntityKind.DIAMOND, entity(d, "D").kind());
    assertEquals(EntityKind.CIRCLE, entity(d, "Ci").kind());
    assertEquals("Name", entity(d, "Ci").display());
    assertEquals(EntityKind.DIAMOND, entity(d, "E").kind());
    assertEquals(EntityKind.LOLLIPOP, entity(d, "Lp").kind());
    assertEquals(EntityKind.LOLLIPOP, entity(d, "ii").kind());
  }

  @Test
  void extendsAndImplementsMakeRelations() {
    ClassDiagram d = ok("class A", "class B extends A", "class C implements I, J", "class D extends X, Y");
    assertEquals(5, d.relations().size());
    Relation r = d.relations().get(0);
    assertTrue(r.generated());
    assertEquals("A", r.left());
    assertEquals("B", r.right());
    assertEquals(End.EXTENDS, r.leftEnd());
    assertFalse(r.dotted());
    assertTrue(d.relations().get(1).dotted());
    assertEquals("I", d.relations().get(1).left());
    assertTrue(entity(d, "I").implicit());
    errorAt(2, "class A<T>", "class B<T> extends A<T>");
  }

  @Test
  void packagesAndNamespaces() {
    ClassDiagram d = ok("package P <<Frame>> #pink {", "class A", "package I {", "class B", "}", "}", "class a.b.C",
        "namespace N {", "class X", "}", "package \"My Package\" as mp {", "class Y", "}", "P.A --> N.X",
        "package Q", "rectangle R {", "class Z", "}");
    assertEquals("P.A", entity(d, "P.A").id());
    assertEquals("P.I.B", entity(d, "P.I.B").id());
    assertEquals("P.I", entity(d, "P.I.B").group());
    Group p = d.groups().stream().filter(g -> g.id().equals("P")).findFirst().orElseThrow();
    assertEquals("Frame", p.stereotypes().get(0).text());
    assertEquals("#pink", p.colour());
    assertTrue(d.groups().stream().anyMatch(g -> g.id().equals("a.b") && g.implicit()));
    assertEquals("a.b.C", entity(d, "a.b.C").id());
    assertTrue(d.groups().stream().anyMatch(g -> g.id().equals("N") && g.kind() == GroupKind.NAMESPACE));
    assertEquals("mp.Y", entity(d, "mp.Y").id());
    assertEquals("My Package", d.groups().stream().filter(g -> g.id().equals("mp")).findFirst().orElseThrow().display());
    assertFalse(d.groups().stream().filter(g -> g.id().equals("Q")).findFirst().orElseThrow().hasBody());
    assertEquals(GroupKind.RECTANGLE, d.groups().stream().filter(g -> g.id().equals("R")).findFirst().orElseThrow().kind());
    assertEquals("P.A", d.relations().get(0).left(), "a qualified reference finds the entity");
    assertEquals("N.X", d.relations().get(0).right());
  }

  @Test
  void referenceToShortNameFindsTheEntityInAPackage() {
    ClassDiagram d = ok("package P {", "class A", "}", "class B", "A --> B");
    assertEquals("P.A", d.relations().get(0).left());
    assertEquals(2, d.entities().size());
  }

  @Test
  void separatorSetting() {
    ClassDiagram d = ok("set separator ::", "class a::b::C", "class a::b::D");
    assertEquals("::", d.separator());
    assertEquals(0, d.groups().size() - 2);
    ClassDiagram none = ok("set namespaceSeparator none", "class a.b.C");
    assertEquals("", none.separator());
    assertEquals(0, none.groups().size());
    assertEquals("a.b.C", none.entities().get(0).id());
  }

  @Test
  void notes() {
    ClassDiagram d = ok("class A", "class B", "A --> B", "note left of A : left", "note right of A #pink", "line 1",
        "line 2", "end note", "note \"floating\" as N", "N .. A", "note as M", "text", "end note", "note on link : x",
        "note top on link", "t", "end note", "note left : implicit", "note top of B [[http://e.org/x]] #pink",
        "text", "end note");
    List<Note> n = d.notes();
    assertEquals(Note.Placement.LEFT, n.get(0).placement());
    assertEquals("A", n.get(0).target());
    assertEquals(List.of("left"), n.get(0).lines());
    assertEquals("#pink", n.get(1).colour());
    assertEquals(List.of("line 1", "line 2"), n.get(1).lines());
    assertEquals("N", n.get(2).alias());
    assertEquals("M", n.get(3).alias());
    assertTrue(n.get(4).onLink());
    assertTrue(n.get(5).onLink());
    assertEquals(Note.Placement.TOP, n.get(5).placement());
    assertEquals("B", n.get(6).target(), "the last entity");
    assertEquals("http://e.org/x", n.get(7).link().raw());
    assertEquals("N", d.relations().get(1).left());
    errorAt(4, "class A {", "+g()", "}", "note right of A::g : m");
    ClassDiagram fieldPort = ok("class A {", "+g : int", "}", "note right of A::g : m");
    assertEquals("A", fieldPort.notes().get(0).target());
  }

  @Test
  void hideShowRemove() {
    ClassDiagram d = ok("hide circle", "hide empty members", "hide <<svc>> stereotype", "hide interface methods", "class A",
        "class B", "hide A", "remove B", "show A members", "hide @unlinked");
    List<HideShow> v = d.visibility();
    assertEquals("circle", v.get(0).feature());
    assertEquals("", v.get(0).scope());
    assertTrue(v.get(1).empty());
    assertEquals("members", v.get(1).feature());
    assertEquals("<<svc>>", v.get(2).scope());
    assertEquals("stereotype", v.get(2).feature());
    assertEquals("interface", v.get(3).scope());
    assertEquals("A", v.get(4).scope());
    assertEquals("", v.get(4).feature());
    assertEquals(HideShow.Action.REMOVE, v.get(5).action());
    assertEquals(HideShow.Action.SHOW, v.get(6).action());
    assertEquals("unlinked", v.get(7).feature());
  }

  @Test
  void sharedDirectivesAreKeptRaw() {
    ClassDiagram d = ok("title My title", "skinparam classBackgroundColor red", "skinparam class {",
        "BackgroundColor blue", "}", "legend right", "text", "end legend", "<style>", "classDiagram {", "}", "</style>",
        "header", "h", "end header", "left to right direction", "class A", "scale 2");
    assertEquals(List.of("title", "skinparam", "skinparam", "legend", "style", "header", "scale"),
        d.directives().stream().map(Directive::keyword).toList());
    assertEquals(3, d.directives().get(2).lines().size());
    assertTrue(d.leftToRight());
  }

  @Test
  void headingsAndKeywordsAsNames() {
    ClassDiagram d = ok("class Header", "Header --> Patient: \"1..1\"", "title: T", "Title : +x");
    assertEquals("1..1", d.relations().get(0).label().replace("\"", ""));
    assertTrue(entity(d, "Title").members().size() == 1);
  }

  @Test
  void anotherFamilyIsNotClass() {
    assertEquals(ClassParseResult.Outcome.NOT_CLASS, run("component A", "A --> B").outcome());
    assertEquals(ClassParseResult.Outcome.NOT_CLASS, run("object O", "O : x").outcome());
    assertEquals(ClassParseResult.Outcome.NOT_CLASS, run("package P").outcome());
    assertEquals(ClassParseResult.Outcome.NOT_CLASS, run("state S").outcome());
    // a block of nothing but configuration is an empty class diagram (errors.md 9)
    assertEquals(ClassParseResult.Outcome.CLASS, run("", "title only").outcome());
    // objects next to classes are one diagram
    assertEquals(ClassParseResult.Outcome.CLASS, run("class A", "object O", "O --> A").outcome());
  }

  @Test
  void errorsBeforeAnyClassEvidenceAreNotOurs() {
    assertEquals(ClassParseResult.Outcome.NOT_CLASS, run("what is this").outcome());
    assertEquals(ClassParseResult.Outcome.ERROR, run("class A", "what is this").outcome());
  }

  @Test
  void colourBeforeLinkIsTheOraclesError() {
    errorAt(1, "class A <<S>> #pink [[http://e.org/x{t}]]");
  }

  @Test
  void errorsReportTheOriginalFileAndLine() {
    List<SourceLine> ls = List.of(new SourceLine("class A", "main.puml", 3), new SourceLine("class A as B", "inc.iuml", 7));
    ClassParseResult r = ClassParser.parse(ls, "main.puml", Map.of(), Limits.defaults());
    assertEquals(ClassParseResult.Outcome.ERROR, r.outcome());
    assertEquals(0, r.issues().get(0).line());
    assertTrue(r.issues().get(0).message().contains("line 7 of inc.iuml"));
  }

  @Test
  void elementLimit() {
    List<String> lines = new ArrayList<>();
    for (int i = 0; i < 50; i++) {
      lines.add("class C" + i);
    }
    List<SourceLine> ls = new ArrayList<>();
    for (int i = 0; i < lines.size(); i++) {
      ls.add(new SourceLine(lines.get(i), "d.puml", i + 1));
    }
    ClassParseResult r = ClassParser.parse(ls, "d.puml", Map.of(), Limits.defaults().withMaxElements(10));
    assertEquals(ClassParseResult.Outcome.ERROR, r.outcome());
    assertEquals(11, r.issues().get(0).line());
  }

  @Test
  void neverThrows() {
    Random rnd = new Random(42);
    String alphabet = "ab AB_.:{}[]()<>|*#+-~=\"'\\/;,!@$%^&?0123\n\t classnotepackage hide skinparam";
    for (int i = 0; i < 3000; i++) {
      int n = 1 + rnd.nextInt(40);
      StringBuilder sb = new StringBuilder();
      for (int k = 0; k < n; k++) {
        sb.append(alphabet.charAt(rnd.nextInt(alphabet.length())));
      }
      String[] ls = sb.toString().split("\n", -1);
      ClassParseResult r = run(ls);
      assertNotNull(r.outcome());
    }
    String[] fragments = { "class A {", "A --> B", "note left of A", "}", "end note", "package P {", "A : +f",
        "A <|-- B : x", "hide members", "skinparam x {", "<style>", "legend", "\"", "[[", "<<", "-[", "(A, B) .. C" };
    for (int i = 0; i < 3000; i++) {
      int n = 1 + rnd.nextInt(8);
      String[] ls = new String[n];
      for (int k = 0; k < n; k++) {
        ls[k] = fragments[rnd.nextInt(fragments.length)] + (rnd.nextBoolean() ? " " + rnd.nextInt(9) : "");
      }
      assertNotNull(run(ls).outcome());
    }
  }

  @Test
  void longHostileLinesAreHandledQuickly() {
    String[] lines = { "A " + "-".repeat(100_000) + " B", "A " + "-[".repeat(50_000) + " B",
        "note left of A " + "#a ".repeat(30_000) + "x", "note left of A " + "[[a]] ".repeat(30_000) + ":",
        "class " + "A".repeat(100_000), "class A " + "<<".repeat(50_000), "A " + "\"".repeat(100_000) + " --> B",
        "A " + "o".repeat(100_000), "A " + "-o".repeat(50_000) + " B", "A : " + "{".repeat(100_000),
        "class A " + "#x ".repeat(30_000), "A ".repeat(50_000) + "--> B", "(" + "A,".repeat(30_000) + ") .. B",
        "A " + "-up".repeat(30_000) + "-> B", "A -" + "[hidden]".repeat(10_000) + "-> B", "hide " + "x ".repeat(50_000) };
    long start = System.nanoTime();
    for (String l : lines) {
      assertNotNull(run("class A", l).outcome());
    }
    assertTrue((System.nanoTime() - start) / 1_000_000 < 20_000, "took too long");
  }

  @Test
  void deeplyNestedBracesDoNotOverflow() {
    String[] ls = new String[20000];
    for (int i = 0; i < ls.length; i++) {
      ls[i] = i % 2 == 0 ? "package P" + i + " {" : "class C" + i;
    }
    assertNotNull(run(ls).outcome());
  }

  // ------------------------------------------------------------------------------------------- decision 1394: lookups

  private static ClassParseResult runWith(Limits limits, List<String> lines) {
    List<SourceLine> ls = new ArrayList<>();
    int n = 1;
    for (String l : lines) {
      ls.add(new SourceLine(l, "d.puml", n++));
    }
    return ClassParser.parse(ls, "d.puml", Map.of(), limits);
  }

  /**
   * Every link names a new class, which the parser looked for by a scan of every entity (a quadratic parse: about
   * 25 s for these 40,000 links before decision 1394). The suffix index makes each lookup constant time.
   */
  @Test
  void manyNewNamesAreResolvedInLinearTime() {
    List<String> ls = new ArrayList<>();
    for (int i = 0; i < 40_000; i++) {
      ls.add("\"A\" -right-> \"B" + i + "\"");
    }
    Limits lim = Limits.defaults().withMaxElements(1_000_000);
    long t0 = System.nanoTime();
    ClassParseResult r = runWith(lim, ls);
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertEquals(ClassParseResult.Outcome.CLASS, r.outcome(), r.issues().toString());
    assertEquals(40_001, r.diagram().orElseThrow().entities().size());
    assertTrue(ms < 3_000, "took " + ms + " ms");
  }

  /** Unresolved names against many nested packages: the package suffix match is an index as well (decision 1394). */
  @Test
  void manyNamesAgainstManyPackagesAreResolvedInLinearTime() {
    List<String> ls = new ArrayList<>();
    for (int i = 0; i < 20_000; i++) {
      ls.add("package q.P" + i + " {");
      ls.add("}");
    }
    for (int i = 0; i < 20_000; i++) {
      ls.add("A --> N" + i);
    }
    Limits lim = Limits.defaults().withMaxElements(1_000_000);
    long t0 = System.nanoTime();
    ClassParseResult r = runWith(lim, ls);
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertEquals(ClassParseResult.Outcome.CLASS, r.outcome(), r.issues().toString());
    assertTrue(ms < 3_000, "took " + ms + " ms");
  }

  /** A short name resolves to the first entity, in declaration order, whose id ends with it. */
  @Test
  void aShortNameResolvesToTheFirstDeclaredMatch() {
    ClassDiagram d = ok("class a.X", "class b.X", "class c.b.X", "Y --> X", "Z --> b.X");
    Relation r1 = d.relations().get(0);
    Relation r2 = d.relations().get(1);
    assertEquals("a.X", r1.right());
    assertEquals("b.X", r2.right());
  }

  /** A class removed for a package of its name is no longer a suffix match. */
  @Test
  void aClassReplacedByItsPackageIsNoLongerFound() {
    ClassDiagram d = ok("package r {", "class Q", "package Q {", "}", "}", "class s.Q", "Y --> Q");
    assertTrue(d.entities().stream().noneMatch(x -> x.id().equals("r.Q")));
    assertEquals("s.Q", d.relations().get(0).right());
  }

  /** A name holding a dot under {@code set separator none} is matched by its dotted tail too. */
  @Test
  void aDottedNameWithoutSeparatorIsMatchedByItsTail() {
    ClassDiagram d = ok("set separator none", "class a.b.C", "package P {", "Y --> b.C", "}");
    assertEquals("a.b.C", d.relations().get(0).right());
  }

  /** An alias is the id a reference resolves to, inside or outside its package. */
  @Test
  void anAliasIsFoundByItsSuffix() {
    ClassDiagram d = ok("package P {", "class \"Long name\" as L", "}", "Y --> L");
    assertEquals("P.L", d.relations().get(0).right());
  }

  /** When the first match of a tail is replaced by its package, the next one in declaration order takes the tail. */
  @Test
  void theNextMatchTakesOverWhenTheFirstIsReplacedByItsPackage() {
    ClassDiagram d = ok("package r {", "class Q", "}", "class s.Q", "class t.Q", "package r {", "package Q {", "}", "}",
        "Y --> Q");
    assertTrue(d.entities().stream().noneMatch(x -> x.id().equals("r.Q")));
    assertEquals("s.Q", d.relations().get(0).right());
  }

  // -------------------------------------------------------------------------------- decision 1400: linear index memory

  /** Bytes this thread has allocated so far, or -1 where the JVM cannot tell. */
  static long allocated() {
    java.lang.management.ThreadMXBean b = java.lang.management.ManagementFactory.getThreadMXBean();
    if (b instanceof com.sun.management.ThreadMXBean sb && sb.isThreadAllocatedMemorySupported()
        && sb.isThreadAllocatedMemoryEnabled()) {
      return sb.getThreadAllocatedBytes(Thread.currentThread().getId());
    }
    return -1;
  }

  /** {@code x.x.x...x.y} of at least {@code chars} characters: one dot in every two. */
  static String dotted(int chars) {
    StringBuilder b = new StringBuilder(chars + 2);
    while (b.length() < chars) {
      b.append("x.");
    }
    return b.append('y').toString();
  }

  /**
   * One literal id of 400,000 characters and 200,000 dots (a quoted name under {@code set separator none}, which the
   * nesting limit does not see). The 1394 index copied every tail of it, tens of GB for this one line (3.9 GB and out of
   * memory at 200,000 characters); the segment trie refers to the id's own text: about 30 MB allocated by the whole parse.
   */
  @Test
  void oneIdOfManyDotsIsIndexedInLinearMemory() {
    String id = dotted(400_000);
    List<String> ls = List.of("set separator none", "class \"" + id + "\"", "Y --> x.y", "Z --> q.y");
    long a0 = allocated();
    long t0 = System.nanoTime();
    ClassParseResult r = runWith(Limits.defaults().withMaxSourceChars(8 << 20), ls);
    long ms = (System.nanoTime() - t0) / 1_000_000;
    long mb = a0 < 0 ? -1 : (allocated() - a0) >> 20;
    assertEquals(ClassParseResult.Outcome.CLASS, r.outcome(), r.issues().toString());
    // the tail x.y is the long id's; q.y is a tail it does not have, so a new class
    assertEquals(id, r.diagram().orElseThrow().relations().get(0).right());
    assertEquals("q.y", r.diagram().orElseThrow().relations().get(1).right());
    assertTrue(ms < 10_000, "took " + ms + " ms");
    assertTrue(mb < 400, "allocated " + mb + " MB");
  }

  /**
   * 50 ids sharing one tail of 20,000 characters: each id walks the shared path of the trie once, segment by segment
   * (4.9 GB allocated by the 1394 index, which copied every tail of every id; about 100 MB now, the parse included).
   */
  @Test
  void idsSharingALongTailAreIndexedInLinearMemory() {
    String tail = dotted(20_000);
    List<String> ls = new ArrayList<>();
    ls.add("set separator none");
    for (int i = 0; i < 50; i++) {
      ls.add("class \"A" + i + "." + tail + "\"");
    }
    ls.add("Y --> " + tail);
    long a0 = allocated();
    long t0 = System.nanoTime();
    ClassParseResult r = runWith(Limits.defaults().withMaxSourceChars(8 << 20), ls);
    long ms = (System.nanoTime() - t0) / 1_000_000;
    long mb = a0 < 0 ? -1 : (allocated() - a0) >> 20;
    assertEquals(ClassParseResult.Outcome.CLASS, r.outcome(), r.issues().toString());
    assertEquals("A0." + tail, r.diagram().orElseThrow().relations().get(0).right());
    assertTrue(ms < 10_000, "took " + ms + " ms");
    assertTrue(mb < 1_000, "allocated " + mb + " MB");
  }

  /**
   * 50,000 ids with the same last segment, then 50,000 references that end with it and match none: each miss is found
   * at the second segment of the trie, not by a look at every id that ends with {@code .C}.
   */
  @Test
  void manyIdsWithOneLastSegmentAndManyMissesAreLinear() {
    List<String> ls = new ArrayList<>();
    ls.add("set separator none");
    for (int i = 0; i < 50_000; i++) {
      ls.add("class \"P" + i + ".C\"");
    }
    for (int i = 0; i < 50_000; i++) {
      ls.add("A --> Q" + i + ".C");
    }
    long t0 = System.nanoTime();
    ClassParseResult r = runWith(Limits.defaults().withMaxElements(1_000_000).withMaxSourceChars(8 << 20), ls);
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertEquals(ClassParseResult.Outcome.CLASS, r.outcome(), r.issues().toString());
    assertEquals(100_001, r.diagram().orElseThrow().entities().size());
    assertTrue(ms < 5_000, "took " + ms + " ms");
  }

  /**
   * Every id holds the id of its package, so a package name of 200,000 characters with 2,000 classes in it made 400 MB of
   * ids (and, indexed, much more). The ids count against the expanded text limit: the parse stops at the class that
   * passes it, with an error at that line. A dotted name of the same length stops earlier, at the parts bound
   * (decision 1411): 100,001 parts per id, so the package and four classes fit.
   */
  @Test
  void aLongPackageNameWithManyClassesStopsAtTheNameLimit() {
    List<String> dottedLines = new ArrayList<>();
    dottedLines.add("package \"" + dotted(200_000) + "\" {");
    for (int i = 0; i < 2_000; i++) {
      dottedLines.add("class C" + i);
    }
    dottedLines.add("}");
    ClassParseResult d = runWith(Limits.defaults(), dottedLines);
    assertEquals(List.of(org.hl7.fhir.uml.Issue.error("d.puml", 6,
        "The names in the diagram have more than 524288 dot-separated parts")), d.issues());
    assertTrue(d.limitExceeded());
    List<String> ls = new ArrayList<>();
    ls.add("package \"" + "x".repeat(200_000) + "\" {");
    for (int i = 0; i < 2_000; i++) {
      ls.add("class C" + i);
    }
    ls.add("}");
    long a0 = allocated();
    ClassParseResult r = runWith(Limits.defaults(), ls);
    long mb = a0 < 0 ? -1 : (allocated() - a0) >> 20;
    assertEquals(ClassParseResult.Outcome.ERROR, r.outcome());
    // 4 << 20 characters: the package and 19 classes fit (200,001 characters each, with the package's own id)
    assertEquals(List.of(org.hl7.fhir.uml.Issue.error("d.puml", 21,
        "The names in the diagram add up to more than 4194304 characters")), r.issues());
    assertTrue(mb < 1_000, "allocated " + mb + " MB");
  }

  // ---------------------------------------------------------------------- decision 1406: lookups copy no group id

  /**
   * 2,000 links between two classes in a package of a 20,000-character name. Each reference was looked up as
   * {@code prefix(group) + name}, a copy of the package's id per lookup (464 MB allocated, quadratic in the links); the
   * id index finds it by group and name (about 6 MB, the parse included).
   */
  @Test
  void referencesInALongPackageDoNotCopyItsName() {
    List<String> ls = new ArrayList<>();
    String p = "x".repeat(20_000);
    ls.add("package \"" + p + "\" {");
    ls.add("class A");
    ls.add("class B");
    for (int i = 0; i < 2_000; i++) {
      ls.add("A --> B");
    }
    ls.add("}");
    long a0 = allocated();
    ClassParseResult r = runWith(Limits.defaults(), ls);
    long mb = a0 < 0 ? -1 : (allocated() - a0) >> 20;
    assertEquals(ClassParseResult.Outcome.CLASS, r.outcome(), r.issues().toString());
    ClassDiagram d = r.diagram().orElseThrow();
    assertEquals(2, d.entities().size());
    assertEquals(2_000, d.relations().size());
    assertEquals(p + ".A", d.relations().get(1_999).left());
    assertEquals(p + ".B", d.relations().get(1_999).right());
    assertTrue(mb < 60, "allocated " + mb + " MB");
  }

  /** A size limit is a typed failure, so family dispatch can keep it (decision 1406); a syntax error is not one. */
  @Test
  void aLimitFailureIsMarkedAsOne() {
    ClassParseResult names = runWith(Limits.defaults().withMaxIdChars(64),
        List.of("package \"" + "p".repeat(40) + "\" {", "class A", "class B"));
    assertEquals(ClassParseResult.Outcome.ERROR, names.outcome());
    assertTrue(names.limitExceeded());
    ClassParseResult elements = runWith(Limits.defaults().withMaxElements(2), List.of("class A", "class B", "class C"));
    assertEquals(ClassParseResult.Outcome.ERROR, elements.outcome());
    assertTrue(elements.limitExceeded());
    ClassParseResult syntax = runWith(Limits.defaults(), List.of("class A", "class A {", "}", "}"));
    assertFalse(syntax.limitExceeded(), syntax.toString());
  }
}
