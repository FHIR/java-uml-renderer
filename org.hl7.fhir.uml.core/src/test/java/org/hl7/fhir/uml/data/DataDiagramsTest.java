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
package org.hl7.fhir.uml.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.text.FontGeometryEvidence;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** WP-2.7: the JSON and YAML readers and the data diagrams through the public entry point. */
class DataDiagramsTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static RenderResult render(String source) {
    return R.render(RenderRequest.of(source).sourceName("d.puml"));
  }

  private static Optional<DataValue> json(String s) {
    return JsonReader.read(s, 10_000);
  }

  private static Optional<DataValue> yaml(String... lines) {
    return YamlReader.read(List.of(lines), 10_000);
  }

  private static DataValue.Scalar scalar(DataValue v) {
    return (DataValue.Scalar) v;
  }

  // ---- JSON reader ----

  @Test
  void jsonReadsEveryValueKind() {
    DataValue.Obj o = (DataValue.Obj) json(
        "{\"s\":\"a\\n\\\"b\\\"\\u00e9\\ud83d\\ude00\",\"n\":-1.5e+3,\"t\":true,\"f\":false,\"z\":null,\"a\":[1,[]],\"o\":{}}")
            .orElseThrow();
    assertEquals(7, o.members().size());
    assertEquals("a\n\"b\"\u00e9\uD83D\uDE00", scalar(o.members().get(0).value()).text());
    assertEquals("-1.5e+3", scalar(o.members().get(1).value()).text());
    assertEquals(DataValue.Kind.TRUE, scalar(o.members().get(2).value()).kind());
    assertEquals(DataValue.Kind.NULL, scalar(o.members().get(4).value()).kind());
    assertTrue(o.members().get(5).value() instanceof DataValue.Arr);
  }

  @Test
  void jsonKeepsDuplicateKeysInOrder() {
    DataValue.Obj o = (DataValue.Obj) json("{\"a\":1,\"a\":2}").orElseThrow();
    assertEquals(2, o.members().size());
  }

  @Test
  void jsonRefusesWhatIsNotOneValue() {
    for (String bad : new String[] {"", "{\"a\":1,", "{\"a\":1}{\"b\":2}", "{'a':1}", "[1,]", "01", "1.", "\"\\x\"",
        "\"tab\there\"", "{\"a\" 1}", "nul", "[1 2]", "{\"a\":1,}", "\"\\u12\""}) {
      assertTrue(json(bad).isEmpty(), bad);
    }
  }

  @Test
  void jsonNestingIsBounded() {
    String ok = "[".repeat(JsonReader.MAX_DEPTH) + "]".repeat(JsonReader.MAX_DEPTH);
    assertTrue(json(ok).isPresent());
    String deep = "[".repeat(100_000) + "]".repeat(100_000);
    assertTrue(json(deep).isEmpty());
  }

  @Test
  void jsonValueCountIsBounded() {
    assertTrue(JsonReader.read("[1,2,3,4,5]", 3).isEmpty());
    assertTrue(JsonReader.read("[1,2,3,4,5]", 6).isPresent());
  }

  // ---- YAML reader ----

  @Test
  void yamlReadsMappingsSequencesAndScalars() {
    DataValue.Obj o = (DataValue.Obj) yaml("a: b", "n:", "  - x: 1", "    y: 2", "  - z", "l: [p, \"q r\", 's']",
        "f: {k: v}", "e:", "u: ~").orElseThrow();
    assertEquals(6, o.members().size());
    assertEquals("b", scalar(o.members().get(0).value()).text());
    DataValue.Arr seq = (DataValue.Arr) o.members().get(1).value();
    assertEquals(2, seq.items().size());
    assertTrue(seq.items().get(0) instanceof DataValue.Obj);
    assertEquals("z", scalar(seq.items().get(1)).text());
    DataValue.Arr inline = (DataValue.Arr) o.members().get(2).value();
    assertEquals("q r", scalar(inline.items().get(1)).text());
    assertEquals("s", scalar(inline.items().get(2)).text());
    assertEquals("{k: v}", scalar(o.members().get(3).value()).text());
    assertEquals("", scalar(o.members().get(4).value()).text());
    assertEquals("~", scalar(o.members().get(5).value()).text());
  }

  @Test
  void yamlCommentsAndDuplicateKeys() {
    DataValue.Obj o = (DataValue.Obj) yaml("# note", "a: 1 # trailing", "a: 2", "u: \"x # y\"").orElseThrow();
    assertEquals(2, o.members().size());
    assertEquals("2", scalar(o.members().get(0).value()).text());
    assertEquals("x # y", scalar(o.members().get(1).value()).text());
  }

  @Test
  void yamlOutsideTheSubsetGivesNothing() {
    assertTrue(yaml("---", "a: 1").isEmpty());
    assertTrue(yaml("a: |", "  literal").isEmpty());
    assertTrue(yaml("a: >", "  folded").isEmpty());
    assertTrue(yaml("\ta: 1").isEmpty());
    assertTrue(yaml().isEmpty());
    assertTrue(yaml("a: 1", "    stray: 2").isEmpty());
  }

  @Test
  void yamlSequenceUnderAKeyAtTheSameIndent() {
    DataValue.Obj o = (DataValue.Obj) yaml("a:", "- 1", "- 2", "b: 3").orElseThrow();
    assertEquals(2, o.members().size());
    assertEquals(2, ((DataValue.Arr) o.members().get(0).value()).items().size());
  }

  @Test
  void yamlNestingIsBounded() {
    String[] lines = new String[5000];
    for (int i = 0; i < lines.length; i++) {
      lines[i] = " ".repeat(i) + "k:";
    }
    assertTrue(yaml(lines).isEmpty());
  }

  // ---- diagrams ----

  @Test
  void aJsonBlockBecomesAnImage() {
    RenderResult r = render("@startjson\n{\"name\": \"Alice\", \"age\": 30, \"ok\": true, \"none\": null}\n@endjson\n");
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(1, r.images().size());
    assertEquals("d.svg", r.images().get(0).name());
    String svg = r.images().get(0).svg();
    assertTrue(svg.contains("data-diagram-type=\"JSON\""), svg);
    assertTrue(svg.contains(">Alice</text>") && svg.contains("\u2611 true") && svg.contains("\u2400"), svg);
    assertTrue(FontGeometryEvidence.contains(svg, "width=\"124px\" height=\"103px\""), svg.substring(0, 300));
  }

  @Test
  void aYamlBlockBecomesAnImage() {
    RenderResult r = render("@startyaml\na:\n  b: c\n@endyaml\n");
    assertFalse(r.hasErrors(), r.issues().toString());
    String svg = r.images().get(0).svg();
    assertTrue(svg.contains("data-diagram-type=\"YAML\""), svg);
    assertTrue(svg.contains("stroke-dasharray:3,3"), "a nested mapping is joined by a dashed link");
  }

  @Test
  void invalidDataIsAMessageNotAnError() {
    RenderResult j = render("@startjson\n{ \"a\": 1,\n@endjson\n");
    assertFalse(j.hasErrors(), j.issues().toString());
    assertTrue(j.images().get(0).svg().contains("The\u00A0block\u00A0cannot\u00A0be\u00A0parsed\u00A0as\u00A0JSON\u00A0data"));
    RenderResult y = render("@startyaml\n---\na: 1\n@endyaml\n");
    assertFalse(y.hasErrors());
    assertTrue(y.images().get(0).svg().contains("YAML\u00A0data"));
  }

  @Test
  void titleHighlightAndStyle() {
    RenderResult r = render("@startjson\ntitle My Title\n#highlight \"a\" / \"b\"\n<style>\njsonDiagram {\n  node {\n"
        + "    BackgroundColor lightblue\n  }\n}\n</style>\n{\"a\": {\"b\": 1}}\n@endjson\n");
    assertFalse(r.hasErrors(), r.issues().toString());
    String svg = r.images().get(0).svg();
    assertTrue(svg.contains("class=\"title\"") && svg.contains("My Title"), svg);
    assertTrue(svg.contains("#CCFF02"), svg);
    assertTrue(svg.contains("#ADD8E6"), svg);
  }

  @Test
  void aQuotedTitleKeepsItsQuotes() {
    RenderResult r = render("@startyaml\ntitle \"Quoted\"\na: 1\n@endyaml\n");
    assertTrue(r.images().get(0).svg().contains("&quot;Quoted&quot;") || r.images().get(0).svg().contains("\"Quoted\""));
  }

  @Test
  void sequenceDiagramsAreUnaffected() {
    RenderResult r = render("@startuml\nA -> B : hi\n@enduml\n@startjson\n[1]\n@endjson\n");
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(2, r.images().size());
    assertTrue(r.images().get(0).svg().contains("SEQUENCE"));
    assertTrue(r.images().get(1).svg().contains("JSON"));
  }

  @Test
  void theElementLimitIsAnErrorNotACrash() {
    RenderResult r = R.render(RenderRequest.of("@startjson\n[[1],[2],[3],[4],[5],[6]]\n@endjson\n")
        .sourceName("d.puml").limits(Limits.defaults().withMaxElements(4)));
    assertEquals(List.of(Issue.error("d.puml", 1, "The diagram has more than 4 elements")), r.issues());
    assertTrue(r.images().isEmpty());
  }

  @Test
  @Timeout(30)
  void hostileInputsNeverThrow() {
    StringBuilder wide = new StringBuilder("[");
    for (int i = 0; i < 3000; i++) {
      wide.append(i == 0 ? "" : ",").append("{\"k\":[").append(i).append("]}");
    }
    wide.append(']');
    RenderResult r = render("@startjson\n" + wide + "\n@endjson\n");
    assertEquals(List.of(), r.issues());
    assertEquals(1, r.images().size());
    assertTrue(r.images().get(0).svg().contains(">2999<"));
    StringBuilder chain = new StringBuilder();
    for (int i = 0; i < 100; i++) {
      chain.append("{\"k\":");
    }
    chain.append('1').append("}".repeat(100));
    assertFalse(render("@startjson\n" + chain + "\n@endjson\n").images().isEmpty());
    RenderResult deepYaml = render("@startyaml\n" + "- ".repeat(300) + "x\n@endyaml\n");
    assertTrue(deepYaml.images().isEmpty());
    assertEquals(List.of(Issue.error("d.puml", 1, "The diagram is nested too deeply (more than 100 levels)")),
        deepYaml.issues());
  }

  @Test
  @Timeout(60)
  void aMediumTreeIsLaidOutQuickly() {
    StringBuilder b = new StringBuilder("{");
    for (int i = 0; i < 120; i++) {
      b.append(i == 0 ? "" : ",").append("\"k").append(i).append("\":{\"x\":").append(i).append(",\"y\":[1,2]}");
    }
    b.append('}');
    long t = System.nanoTime();
    RenderResult r = render("@startjson\n" + b + "\n@endjson\n");
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(1, r.images().size());
    assertTrue((System.nanoTime() - t) / 1_000_000_000L < 30);
  }
}
