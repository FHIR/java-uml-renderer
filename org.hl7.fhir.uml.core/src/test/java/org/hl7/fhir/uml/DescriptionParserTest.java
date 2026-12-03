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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.hl7.fhir.uml.graph.description.DescriptionDiagram;
import org.hl7.fhir.uml.graph.description.DescriptionParseResult;
import org.hl7.fhir.uml.graph.description.DescriptionParseResult.Outcome;
import org.hl7.fhir.uml.graph.description.DescriptionParser;
import org.hl7.fhir.uml.graph.description.Element;
import org.hl7.fhir.uml.graph.description.ElementKind;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.SourceBlock;
import org.junit.jupiter.api.Test;

/** Unit tests of the description parser and model on small hand-written diagrams (decision 0800). */
class DescriptionParserTest {

  private static DescriptionParseResult parse(String body) {
    Limits limits = Limits.defaults();
    String text = "@startuml\n" + body + "\n@enduml\n";
    BlockSplitter.Result split = BlockSplitter.split("t.puml", text, limits);
    SourceBlock block = split.blocks().get(0);
    Preprocessor pre = new Preprocessor("t.puml", IncludeResolver.none(), limits);
    PreprocessResult pr = pre.preprocess(block);
    return DescriptionParser.parse(pr, limits);
  }

  private static DescriptionDiagram ok(String body) {
    DescriptionParseResult r = parse(body);
    assertEquals(Outcome.DESCRIPTION, r.outcome(), r.issues().toString());
    return r.diagram().orElseThrow();
  }

  @Test
  void shorthandsDeclareElements() {
    DescriptionDiagram d = ok("[Web] --> (Login)\n:User: --> (Login)\n() Api\nWeb -> Api");
    assertEquals(ElementKind.COMPONENT, d.element("Web").kind());
    assertEquals(ElementKind.USECASE, d.element("Login").kind());
    assertEquals(ElementKind.ACTOR, d.element("User").kind());
    assertEquals(ElementKind.INTERFACE, d.element("Api").kind());
    assertEquals(3, d.links().size());
  }

  @Test
  void anAnonymousContainerNeverTakesTheIdentityOfAnAliasWrittenLikeItsName() {
    // the anonymous cloud is named ..N after the elements made so far; an alias with that text is another element
    DescriptionDiagram first = ok("rectangle R as ..2\ncloud {\n[X]\n}");
    assertTrue(first.element("..2") != null && first.element("..2").kind() == ElementKind.RECTANGLE);
    assertEquals(3, first.elements().size(), "the rectangle, the anonymous cloud and X");
    assertEquals(1, first.elements().stream().filter(e -> e.container()).count());
    // an alias written after the anonymous container does not merge into it, either
    DescriptionParseResult late = parse("cloud {\n[X]\n}\nrectangle R as ..1");
    assertTrue(late.issues().stream().anyMatch(Issue::isError), late.issues().toString());
    assertTrue(late.issues().get(0).message().contains("already defined"), late.issues().toString());
  }

  @Test
  void containersNestToAnyDepth() {
    DescriptionDiagram d = ok("node A {\n package B {\n  cloud C {\n   [X]\n  }\n }\n}\nA -> X");
    assertEquals("A.B.C", d.element("A.B.C.X").parent());
    assertEquals("A.B", d.element("A.B.C").parent());
    assertEquals("A", d.element("A.B").parent());
    assertTrue(d.element("A").container());
    assertEquals(1, d.children("A.B.C").size());
  }

  @Test
  void linksCarryHintsLabelsAndCardinality() {
    DescriptionDiagram d = ok("rectangle a\nrectangle b\na \"1\" -down-> \"*\" b : uses");
    var l = d.links().get(0);
    assertEquals("a", l.from());
    assertEquals("b", l.to());
    assertEquals("1", l.fromLabel());
    assertEquals("*", l.toLabel());
    assertEquals("uses", l.label().trim());
    assertEquals("down", l.direction().name().toLowerCase());
  }

  @Test
  void hiddenLinksAndNotes() {
    DescriptionDiagram d = ok("[A]\n[B]\nA -[hidden]-> B\nnote right of A : hello");
    assertTrue(d.links().get(0).hidden());
    assertEquals(1, d.notes().size());
  }

  @Test
  void aliasesAndStereotypes() {
    DescriptionDiagram d = ok("component \"Long name\" as L <<svc>> #red\n[L]");
    Element e = d.element("L");
    assertEquals("Long name", e.display());
    assertEquals(List.of("svc"), e.stereotypes());
    assertEquals("red", e.colour());
  }

  @Test
  void portsAreElements() {
    DescriptionDiagram d = ok("component C {\n portin p1\n portout p2\n}");
    assertEquals(ElementKind.PORT, d.element("C.p1").kind());
    assertEquals(ElementKind.PORT, d.element("C.p2").kind());
    assertEquals("C", d.element("C.p1").parent());
  }

  @Test
  void otherFamiliesAreNotDescriptions() {
    assertEquals(Outcome.NOT_DESCRIPTION, parse("Alice -> Bob : hi").outcome());
    assertEquals(Outcome.NOT_DESCRIPTION, parse("class A {\n}\nA --> B").outcome());
    assertEquals(Outcome.NOT_DESCRIPTION, parse("[*] --> S1").outcome());
  }

  @Test
  void errorsReportTheLine() {
    DescriptionParseResult r = parse("[A]\n[B]\nA --> B\nrectangle {{ nonsense");
    assertEquals(Outcome.ERROR, r.outcome());
    assertEquals(1, r.issues().size());
    assertEquals(5, r.issues().get(0).line());
    assertTrue(r.issues().get(0).isError());
  }

  @Test
  void hostileInputNeverThrows() {
    StringBuilder deep = new StringBuilder();
    for (int i = 0; i < 3000; i++) {
      deep.append("package p").append(i).append(" {\n");
    }
    for (String s : List.of(deep.toString(), "[" + "x".repeat(200_000) + "]", "(".repeat(50_000),
        "a " + "-".repeat(100_000) + "> b", "\"".repeat(10_000), "}\n".repeat(1000), ":" + "u".repeat(100_000) + ":",
        "[A] -" + "[".repeat(5000) + "-> [B]")) {
      DescriptionParseResult r = parse(s);
      assertFalse(r.outcome() == null);
    }
  }
}
