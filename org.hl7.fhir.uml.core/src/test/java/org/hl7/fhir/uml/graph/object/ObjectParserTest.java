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
package org.hl7.fhir.uml.graph.object;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.graph.clazz.Member.Visibility;
import org.hl7.fhir.uml.graph.clazz.Relation.End;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.api.Test;

class ObjectParserTest {

  private static ObjectParseResult run(String... lines) {
    List<SourceLine> ls = new ArrayList<>();
    int n = 1;
    for (String l : lines) {
      ls.add(new SourceLine(l, "d.puml", n++));
    }
    return ObjectParser.parse(ls, "d.puml", Map.of(), Limits.defaults());
  }

  private static ObjectDiagram ok(String... lines) {
    ObjectParseResult r = run(lines);
    assertEquals(ObjectParseResult.Outcome.OBJECT, r.outcome(), r.issues().toString());
    return r.diagram().orElseThrow();
  }

  private static ObjectNode node(ObjectDiagram d, String id) {
    return d.nodes().stream().filter(n -> n.id().equals(id)).findFirst().orElseThrow();
  }

  @Test
  void otherFamiliesAreNotObjects() {
    assertEquals(ObjectParseResult.Outcome.NOT_OBJECT, run("A --> B").outcome());
    assertEquals(ObjectParseResult.Outcome.NOT_OBJECT, run().outcome());
    // a class-family declaration: the class parser's diagram
    assertEquals(ObjectParseResult.Outcome.NOT_OBJECT, run("class C", "object o", "o --> C").outcome());
    // a name made by a colon member is a class, so there is no object at all
    assertEquals(ObjectParseResult.Outcome.NOT_OBJECT, run("o1 : x = 1").outcome());
    // description elements
    assertEquals(ObjectParseResult.Outcome.NOT_OBJECT, run("object o", "component c").outcome());
    // a line that only looks like a declaration inside a body is text
    assertEquals(1, ok("object o {", "class x", "}").nodes().size());
  }

  @Test
  void objectFieldsAndColon() {
    ObjectDiagram d = ok("object \"Long Name\" as o #pink <<svc>> [[http://x]]", "o : name = \"x\"", "o : plain",
        "object p {", "+pub = 1", "-- ", "a = b = c", "", "..", "}");
    ObjectNode o = node(d, "o");
    assertEquals("Long Name", o.display());
    assertEquals(ObjectNode.Kind.OBJECT, o.kind());
    assertEquals("#pink", o.colour());
    assertEquals("svc", o.stereotypes().get(0).text());
    assertEquals("http://x", o.link().raw());
    assertEquals(2, o.fields().size());
    assertEquals("name", o.fields().get(0).name());
    assertEquals("\"x\"", o.fields().get(0).value());
    assertFalse(o.fields().get(1).hasValue());
    ObjectNode p = node(d, "p");
    assertEquals(Visibility.PUBLIC, p.fields().get(0).visibility());
    assertEquals("pub = 1", p.fields().get(0).text());
    assertEquals(ObjectField.Kind.SEPARATOR, p.fields().get(1).kind());
    assertEquals("a", p.fields().get(2).name());
    assertEquals("b = c", p.fields().get(2).value());
    assertEquals(ObjectField.Kind.BLANK, p.fields().get(3).kind());
    assertEquals('.', p.fields().get(4).separator());
    assertEquals(2, p.rowIndex("a"));
  }

  @Test
  void mapRowsAndAnchors() {
    ObjectDiagram d = ok("object t1", "map m <<s>> {", "a=>1", " => x", "k *-> t1", "e =>", "}", "m::a --> t1 : lbl",
        "t1 --> m");
    ObjectNode m = node(d, "m");
    assertEquals(ObjectNode.Kind.MAP, m.kind());
    assertEquals(4, m.rows().size());
    assertEquals("a", m.rows().get(0).key());
    assertEquals("1", m.rows().get(0).value());
    assertEquals("", m.rows().get(1).key());
    assertTrue(m.rows().get(2).anchored());
    assertEquals("t1", m.rows().get(2).target());
    assertEquals(1, m.rows().get(2).arrowLength());
    assertEquals("", m.rows().get(3).value());
    assertEquals(3, d.relations().size());
    ObjectRelation inBody = d.relations().get(0);
    assertTrue(inBody.inBody());
    assertEquals("m", inBody.relation().left());
    assertEquals("k", inBody.leftRow());
    assertEquals(End.COMPOSITION, inBody.relation().leftEnd());
    ObjectRelation outside = d.relations().get(1);
    assertFalse(outside.inBody());
    assertEquals("m", outside.relation().left());
    assertEquals("a", outside.leftRow());
    assertEquals("lbl", outside.relation().label());
    assertEquals(0, m.rowIndex("a"));
    assertEquals(-1, m.rowIndex("zz"));
  }

  @Test
  void longerInBodyArrowsAreAnchoredToo() {
    ObjectDiagram d = ok("object t1", "map m {", "a *--> t1", "}");
    assertEquals(2, d.relations().get(0).relation().length());
  }

  @Test
  void mapErrorsAreReportedAtTheClosingBrace() {
    // the oracle's "Map definition should contains key => value", at the line that closes the map
    for (String bad : new String[] { "a *-right-> t1", "a -> t1", "--" }) {
      ObjectParseResult r = run("object t1", "map m {", "a => 1", bad, "b => 2", "}");
      assertEquals(ObjectParseResult.Outcome.ERROR, r.outcome(), bad);
      assertEquals(6, r.issues().get(0).line(), bad);
    }
    ObjectParseResult u = run("map m {", "a *-> undeclared", "}");
    assertEquals(ObjectParseResult.Outcome.ERROR, u.outcome());
    assertEquals(3, u.issues().get(0).line());
    assertTrue(u.issues().get(0).message().contains("undeclared"));
    // never closed: reported at the row
    assertEquals(2, run("map m {", "a -> b").issues().get(0).line());
  }

  @Test
  void colours() {
    assertEquals(ObjectParseResult.Outcome.ERROR, run("object q #pink;line:red").outcome());
    assertEquals("#back:Gold;header:Red", ok("map \"x\" as m #back:Gold;header:Red {", "}").nodes().get(0).colour());
    assertEquals(ObjectParseResult.Outcome.ERROR, run("object q #nonsensecolour").outcome());
    assertEquals("#FFAA00", ok("object p #FFAA00").nodes().get(0).colour());
  }

  @Test
  void implicitClassesPackagesNotesAndHiding() {
    ObjectDiagram d = ok("hide empty members", "hide @unlinked", "title T", "skinparam nodesep 10",
        "left to right direction", "package P {", "object a", "object b", "}", "a --> b", "a --> Z", "note right of a : n",
        "note \"floating\" as N1", "N1 .. a", "diamond D", "a --> D", "url of a [[http://u]]");
    assertEquals("P.a", d.nodes().get(0).id());
    assertEquals(ObjectNode.Kind.CLASS, node(d, "Z").kind());
    assertTrue(node(d, "Z").implicit());
    assertEquals(ObjectNode.Kind.DIAMOND, node(d, "D").kind());
    assertEquals("P.b", d.relations().get(0).relation().right());
    assertEquals("P.a", d.notes().get(0).target());
    assertEquals("N1", d.notes().get(1).alias());
    assertEquals(2, d.visibility().size());
    assertTrue(d.visibility().get(0).empty());
    assertEquals("unlinked", d.visibility().get(1).feature());
    assertEquals(2, d.directives().size());
    assertTrue(d.leftToRight());
    assertEquals("http://u", node(d, "P.a").link().raw());
    assertEquals(1, d.groups().size());
  }

  /** Decision 1446: {@code url of} and {@code url for}, before or after the declaration, scoped like a relation. */
  @Test
  void urlOfFormsOrderAndScope() {
    ObjectDiagram d = ok("url of a is [[http://a]]", "object a", "object b", "url for b [[http://b]]",
        "url of Nobody is [[http://x]]");
    assertEquals("http://a", node(d, "a").link().raw());
    assertEquals("http://b", node(d, "b").link().raw());
    assertEquals(2, d.nodes().size());
    // the same short name in two packages: a line inside a package names that package's node, before or after it
    ObjectDiagram s = ok("package P {", "object a", "}", "package Q {", "url of a is [[http://q-before]]", "object a",
        "}", "package Q {", "url of a is [[http://q-after]]", "}");
    assertEquals(null, node(s, "P.a").link());
    assertEquals("http://q-after", node(s, "Q.a").link().raw());
    ObjectDiagram s2 = ok("package P {", "url of a is [[http://p]]", "object a", "}", "package Q {", "object a", "}");
    assertEquals("http://p", node(s2, "P.a").link().raw());
    assertEquals(null, node(s2, "Q.a").link());
    // outside both packages a short name resolves as a relation's end does: the first declared
    ObjectDiagram s3 = ok("package P {", "object a", "}", "package Q {", "object a", "}", "url of a is [[http://r]]",
        "url of Q.a is [[http://qa]]");
    assertEquals("http://r", node(s3, "P.a").link().raw());
    assertEquals("http://qa", node(s3, "Q.a").link().raw());
  }

  @Test
  void portsNameARowOfAKnownNode() {
    ObjectDiagram d = ok("map m {", "a => 1", "}", "map \"x\" as n {", "}", "m::a --> n", "n --> m::a");
    assertEquals("m", d.relations().get(0).relation().left());
    assertEquals("a", d.relations().get(0).leftRow());
    assertEquals("a", d.relations().get(1).rightRow());
  }

  @Test
  void relationsKeepClassArrowGrammar() {
    ObjectDiagram d = ok("object a", "object b", "a -right-> b", "a -[hidden]-> b", "a \"1\" --> \"*\" b : x >",
        "a <|-- b", "a ..> b");
    assertEquals(Integer.valueOf(5), d.relations().size());
    assertEquals("1", d.relations().get(2).relation().leftLabel());
    assertEquals("x", d.relations().get(2).relation().label());
    assertTrue(d.relations().get(1).relation().hidden());
    assertTrue(d.relations().get(4).relation().dotted());
  }

  @Test
  void neverThrowsOnHostileInput() {
    Random rnd = new Random(7);
    String[] pieces = { "object", "map", "{", "}", "=>", "*->", "::", "\"", "<<", ">>", "#", ";", "[[", "]]", " ", "a",
        "note", "end note", "package", "--", "o", "--->", "(", ")", "\\n" };
    for (int i = 0; i < 400; i++) {
      List<String> ls = new ArrayList<>();
      for (int l = 0; l < 6; l++) {
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < 6; k++) {
          sb.append(pieces[rnd.nextInt(pieces.length)]).append(rnd.nextBoolean() ? " " : "");
        }
        ls.add(sb.toString());
      }
      run(ls.toArray(new String[0])); // any outcome, but no exception
    }
    run("object " + "a".repeat(100_000) + " {" + " ".repeat(10), "map m { " + "=>".repeat(50_000));
    // deep nesting does not recurse
    String[] deep = new String[20_000];
    java.util.Arrays.fill(deep, "package P {");
    run(deep);
  }

  @Test
  void rendererDrawsObjectsAndReportsErrors() {
    UmlRenderer r = UmlRenderer.builder().build();
    RenderResult ok = r.render(RenderRequest.of("@startuml\nobject o {\nx = 1\n}\n@enduml\n").sourceName("o.puml"));
    assertEquals(1, ok.images().size(), ok.issues().toString());
    assertTrue(ok.images().get(0).svg().contains("data-qualified-name=\"o\""));
    RenderResult bad = r.render(RenderRequest.of("@startuml\nobject q #pink;line:red\n@enduml\n").sourceName("o.puml"));
    assertEquals(2, bad.issues().get(0).line());
    assertTrue(bad.issues().get(0).message().contains("No such color"));
  }

  @Test
  void mapRowsAndAnchoredLinksAreDrawn() {
    UmlRenderer r = UmlRenderer.builder().build();
    RenderResult m = r.render(RenderRequest.of(
        "@startuml\nobject t1\nmap m {\na *-> t1\nb => 2\nb => 3\n}\n@enduml\n").sourceName("m.puml"));
    String svg = m.images().get(0).svg();
    assertTrue(svg.contains("data-link-type=\"dependency\""), svg);
    assertTrue(svg.contains(">3</text>") && !svg.contains(">2</text>"), "a repeated key keeps the later value");
  }

  @Test
  void themeAppliesToObjectDiagrams() {
    UmlRenderer r = UmlRenderer.builder().build();
    RenderResult t = r.render(RenderRequest.of("@startuml\n!theme plain\nobject o\n@enduml\n").sourceName("t.puml"));
    assertTrue(t.images().get(0).svg().contains("stroke:#000;stroke-width:1;"), t.images().get(0).svg());
  }

  // ------------------------------------------------------------------------------------------- decision 1394: lookups

  /**
   * Every link names a new node, which the parser looked for by a scan of every node and every package (quadratic
   * before decision 1394). The tail indexes make each lookup constant time.
   */
  @Test
  void manyNewNamesAreResolvedInLinearTime() {
    List<SourceLine> ls = new ArrayList<>();
    ls.add(new SourceLine("object A", "d.puml", 1));
    for (int i = 0; i < 20_000; i++) {
      ls.add(new SourceLine("package q.P" + i + " {", "d.puml", ls.size() + 1));
      ls.add(new SourceLine("}", "d.puml", ls.size() + 1));
    }
    for (int i = 0; i < 40_000; i++) {
      ls.add(new SourceLine("A --> B" + i, "d.puml", ls.size() + 1));
    }
    long t0 = System.nanoTime();
    ObjectParseResult r = ObjectParser.parse(ls, "d.puml", Map.of(), Limits.defaults().withMaxElements(1_000_000));
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertEquals(ObjectParseResult.Outcome.OBJECT, r.outcome(), r.issues().toString());
    assertEquals(40_001, r.diagram().orElseThrow().nodes().size());
    assertTrue(ms < 3_000, "took " + ms + " ms");
  }

  /** A short name resolves to the first node, in declaration order, whose id ends with it. */
  @Test
  void aShortNameResolvesToTheFirstDeclaredMatch() {
    ObjectDiagram d = ok("object a.X", "object b.X", "object c.b.X", "Y --> X", "Z --> b.X");
    assertEquals("a.X", d.relations().get(0).relation().right());
    assertEquals("b.X", d.relations().get(1).relation().right());
  }

  // -------------------------------------------------------------------------------- decision 1400: linear index memory

  /** Bytes this thread has allocated so far, or -1 where the JVM cannot tell. */
  private static long allocated() {
    java.lang.management.ThreadMXBean b = java.lang.management.ManagementFactory.getThreadMXBean();
    if (b instanceof com.sun.management.ThreadMXBean sb && sb.isThreadAllocatedMemorySupported()
        && sb.isThreadAllocatedMemoryEnabled()) {
      return sb.getThreadAllocatedBytes(Thread.currentThread().getId());
    }
    return -1;
  }

  private static ObjectParseResult parseAll(List<String> lines) {
    List<SourceLine> ls = new ArrayList<>();
    for (String l : lines) {
      ls.add(new SourceLine(l, "d.puml", ls.size() + 1));
    }
    return ObjectParser.parse(ls, "d.puml", Map.of(), Limits.defaults().withMaxSourceChars(8 << 20));
  }

  /** {@code x.x.x...x.y} of at least {@code chars} characters: one dot in every two. */
  private static String dotted(int chars) {
    StringBuilder b = new StringBuilder(chars + 2);
    while (b.length() < chars) {
      b.append("x.");
    }
    return b.append('y').toString();
  }

  /**
   * One literal object id of 400,000 characters and 200,000 dots: the 1394 index copied every tail of it (3.9 GB and out
   * of memory at 200,000 characters); the segment trie refers to the id's own text.
   */
  @Test
  void oneIdOfManyDotsIsIndexedInLinearMemory() {
    String id = dotted(400_000);
    long a0 = allocated();
    long t0 = System.nanoTime();
    ObjectParseResult r = parseAll(List.of("set separator none", "object \"" + id + "\"", "Y --> x.y"));
    long ms = (System.nanoTime() - t0) / 1_000_000;
    long mb = a0 < 0 ? -1 : (allocated() - a0) >> 20;
    assertEquals(ObjectParseResult.Outcome.OBJECT, r.outcome(), r.issues().toString());
    assertEquals(id, r.diagram().orElseThrow().relations().get(0).relation().right());
    assertTrue(ms < 10_000, "took " + ms + " ms");
    assertTrue(mb < 400, "allocated " + mb + " MB");
  }

  /** 50 object ids sharing one tail of 20,000 characters: linear in the length of the ids. */
  @Test
  void idsSharingALongTailAreIndexedInLinearMemory() {
    String tail = dotted(20_000);
    List<String> ls = new ArrayList<>();
    ls.add("set separator none");
    for (int i = 0; i < 50; i++) {
      ls.add("object \"A" + i + "." + tail + "\"");
    }
    ls.add("Y --> " + tail);
    long a0 = allocated();
    ObjectParseResult r = parseAll(ls);
    long mb = a0 < 0 ? -1 : (allocated() - a0) >> 20;
    assertEquals(ObjectParseResult.Outcome.OBJECT, r.outcome(), r.issues().toString());
    assertEquals("A0." + tail, r.diagram().orElseThrow().relations().get(0).relation().right());
    assertTrue(mb < 1_000, "allocated " + mb + " MB");
  }

  /**
   * Object ids count against the expanded text limit too: a long package name with many objects in it stops there. A
   * dotted name of the same length stops at the parts bound (decision 1411), at the fifth object.
   */
  @Test
  void aLongPackageNameWithManyObjectsStopsAtTheNameLimit() {
    List<String> dottedLines = new ArrayList<>();
    dottedLines.add("package \"" + dotted(200_000) + "\" {");
    for (int i = 0; i < 2_000; i++) {
      dottedLines.add("object C" + i);
    }
    dottedLines.add("}");
    assertEquals(List.of(org.hl7.fhir.uml.Issue.error("d.puml", 6,
        "The names in the diagram have more than 524288 dot-separated parts")), parseAll(dottedLines).issues());
    List<String> ls = new ArrayList<>();
    ls.add("package \"" + "x".repeat(200_000) + "\" {");
    for (int i = 0; i < 2_000; i++) {
      ls.add("object C" + i);
    }
    ls.add("}");
    ObjectParseResult r = parseAll(ls);
    assertEquals(ObjectParseResult.Outcome.ERROR, r.outcome());
    assertEquals(List.of(org.hl7.fhir.uml.Issue.error("d.puml", 21,
        "The names in the diagram add up to more than 4194304 characters")), r.issues());
  }

  /**
   * 2,000 links between two objects in a package of a 20,000-character name: the lookups copied the package's id each
   * time (157 MB allocated); the id index finds them by group and name (about 4 MB, decision 1406).
   */
  @Test
  void referencesInALongPackageDoNotCopyItsName() {
    List<String> ls = new ArrayList<>();
    String p = "x".repeat(20_000);
    ls.add("package \"" + p + "\" {");
    ls.add("object A");
    ls.add("object B");
    for (int i = 0; i < 2_000; i++) {
      ls.add("A --> B");
    }
    ls.add("}");
    long a0 = allocated();
    ObjectParseResult r = parseAll(ls);
    long mb = a0 < 0 ? -1 : (allocated() - a0) >> 20;
    assertEquals(ObjectParseResult.Outcome.OBJECT, r.outcome(), r.issues().toString());
    assertEquals(2, r.diagram().orElseThrow().nodes().size());
    assertEquals(p + ".B", r.diagram().orElseThrow().relations().get(1_999).relation().right());
    assertTrue(mb < 40, "allocated " + mb + " MB");
  }
}
