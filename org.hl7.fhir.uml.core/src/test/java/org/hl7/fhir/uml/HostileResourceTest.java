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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Hostile-resource inputs (WP-7.2): every one must end as an image or as an error issue within the time bound of
 * {@link FuzzRunner}, with no internal error and no unsafe output. The cases that must trip a limit also assert that
 * an error issue says so. Memory is whatever the test JVM has: an out-of-memory would be contained and reported as
 * an internal error, which fails the case.
 */
class HostileResourceTest {

  private static final FuzzRunner RUNNER = new FuzzRunner();

  static String uml(String body) {
    return "@startuml\n" + body + "\n@enduml\n";
  }

  static String repeat(String pattern, int n) {
    return IntStream.range(0, n).mapToObj(i -> pattern.replace("%d", Integer.toString(i)))
        .collect(Collectors.joining("\n"));
  }

  static RenderResult render(String source, IncludeResolver resolver) {
    RenderRequest req = RenderRequest.of(source).sourceName("hostile.puml").limits(FuzzRunner.limits());
    if (resolver != null) {
      req = req.includeResolver(resolver);
    }
    return UmlRenderer.builder().build().render(req);
  }

  /** Contained and safe; returns the result so a case can check what the issues say. */
  static RenderResult contained(String what, String source, IncludeResolver resolver) {
    long t0 = System.nanoTime();
    List<String> v = RUNNER.check(source, "hostile.puml", resolver);
    long ms = (System.nanoTime() - t0) / 1_000_000;
    if (ms > 700) {
      // a check renders twice; the figure feeds the timing table of decision 1347
      System.out.println("slow hostile case (" + ms + " ms, two renders): " + what);
    }
    assertTrue(v.isEmpty(), what + ": " + v);
    return render(source, resolver);
  }

  static void mustTrip(String what, RenderResult r, String... words) {
    assertTrue(r.hasErrors(), what + ": no error issue; images " + r.images().size());
    String all = r.issues().toString().toLowerCase();
    for (String w : words) {
      if (all.contains(w)) {
        return;
      }
    }
    assertTrue(false, what + ": issues do not name a limit: " + FuzzInvariants.clip(all));
  }

  @Test
  void hundredThousandParticipantsTripTheElementLimit() {
    RenderResult r = contained("100k participants", uml(repeat("participant P%d", 100_000)), null);
    mustTrip("100k participants", r, "element", "limit", "too many", "exceed");
  }

  @Test
  void manyParticipantsWithinTheLimitStayInTime() {
    contained("15k participants", uml(repeat("participant P%d", 15_000)), null);
    contained("3k messages between 300 participants",
        uml(repeat("participant P%d", 300) + "\n" + repeat("P0 -> P1 : hello %d", 3_000)), null);
  }

  @Test
  void aHundredThousandLineSourceIsRefusedOrRendered() {
    RenderResult r = contained("150k lines", uml(repeat("A -> B : m%d", 150_000)), null);
    mustTrip("150k lines", r, "line", "limit", "element", "exceed", "budget");
    contained("100k comment lines", uml(repeat("' c%d", 100_000)), null);
    contained("100k lines in a mindmap", "@startmindmap\n" + repeat("** n%d", 100_000) + "\n@endmindmap\n", null);
    contained("100k activity actions", uml(repeat(":a%d;", 100_000)), null);
  }

  @Test
  void aSourceOverTheSizeLimitIsRefused() {
    String big = uml("A -> B : " + "x".repeat(2_000_000));
    RenderResult r = contained("2M chars", big, null);
    mustTrip("2M chars", r, "size", "long", "limit", "characters", "exceed");
  }

  @Test
  void includeBombsTerminate() {
    // every file includes the next level twice under fresh names: 2^depth leaves
    IncludeResolver bomb = (from, target) -> {
      int level = target.startsWith("f") ? Integer.parseInt(target.substring(1, target.indexOf('_'))) : 0;
      String text = "!include f" + (level + 1) + "_a.iuml\n!include f" + (level + 1) + "_b.iuml\nA -> B : l" + level
          + "\n";
      return IncludeResolver.Result.found(target, text);
    };
    RenderResult r = contained("binary include tree", uml("!include f0_a.iuml"), bomb);
    mustTrip("binary include tree", r, "include", "depth", "limit", "line", "element", "exceed");
    // wide: one file listing thousands of includes of fresh names
    IncludeResolver wide = (from, target) -> target.equals("w.iuml")
        ? IncludeResolver.Result.found(target, repeat("!include leaf%d.iuml", 50_000))
        : IncludeResolver.Result.found(target, "A -> B : leaf\n");
    contained("50k includes", uml("!include w.iuml"), wide);
    // a file that includes itself, with and without _many
    IncludeResolver self = (from, target) -> IncludeResolver.Result.found("self.iuml",
        "!include self.iuml\n!include_many self.iuml\nA -> B\n");
    contained("self include", uml("!include self.iuml"), self);
    contained("throwing resolver", uml("!include x.iuml"), (from, target) -> {
      throw new IllegalStateException("boom");
    });
    contained("huge include", uml("!include h.iuml"),
        (from, target) -> IncludeResolver.Result.found("h.iuml", "A -> B : " + "y".repeat(3_000_000)));
  }

  @Test
  void exponentialMacrosAreStopped() {
    StringBuilder d = new StringBuilder("!define Z0 x x\n");
    for (int i = 1; i < 60; i++) {
      d.append("!define Z").append(i).append(" Z").append(i - 1).append(' ').append("Z").append(i - 1).append('\n');
    }
    contained("define doubling", uml(d + "A -> B : Z59"), null);
    StringBuilder v = new StringBuilder("!$s = \"ab\"\n");
    for (int i = 0; i < 60; i++) {
      v.append("!$s = $s + $s\n");
    }
    contained("string doubling", uml(v + "A -> B : $s"), null);
    contained("recursive function", uml("!function $f($a)\n!return $f($a + 1)\n!endfunction\nA -> B : $f(1)"), null);
    contained("recursive procedure", uml("!procedure $p()\n$p()\n$p()\n!endprocedure\n$p()\nA -> B"), null);
    contained("endless while", uml("!$i = 0\n!while $i >= 0\n!$i = $i + 1\nnote over A : n\n!endwhile\nA -> B"), null);
    contained("macro that expands to itself", uml("!define A A A\nA -> B"), null);
    contained("function call in a loop", uml("!function $f($a)\n!return $a + $a\n!endfunction\n!$x = 1\n"
        + "!while $x < 100000000\n!$x = $f($x)\n!endwhile\nA -> B"), null);
  }

  @Test
  void pathologicalTextWrappingStaysInTime() {
    String longWord = "w".repeat(1_000_000 - 100);
    contained("1M word in a message", uml("A -> B : " + longWord), null);
    contained("1M word in a note", uml("note over A : " + longWord + "\nA -> B"), null);
    contained("wrap width 1", uml("skinparam maxMessageSize 1\nskinparam wrapWidth 1\nA -> B : "
        + "word ".repeat(20_000) + "\nnote left of A : " + "x y ".repeat(20_000)), null);
    contained("wrap width 1 in a mindmap", "@startmindmap\nskinparam wrapWidth 1\n* " + "ab ".repeat(30_000)
        + "\n@endmindmap\n", null);
    contained("creole nesting", uml("A -> B : " + "<b><i><u>".repeat(30_000) + "x"), null);
    contained("creole tables", uml("note over A\n" + repeat("| a | b | c |", 20_000) + "\nend note\nA -> B"),
        null);
    contained("20k-line note", uml("note over A\n" + repeat("line %d", 20_000) + "\nend note\nA -> B"), null);
    contained("emoji and surrogates", uml("A -> B : " + "😀\ud83d".repeat(1_000)), null);
  }

  @Test
  void deepNestingIsContained() {
    contained("90k alt groups", uml("A -> B\n" + "alt x\n".repeat(90_000)), null);
    contained("10k balanced alt groups",
        uml("A -> B\n" + "alt x\n".repeat(10_000) + "A -> B\n" + "end\n".repeat(10_000)), null);
    contained("mindmap 5k deep", "@startmindmap\n" + IntStream.range(1, 5_000).mapToObj(i -> "*".repeat(i) + " n")
        .collect(Collectors.joining("\n")) + "\n@endmindmap\n", null);
    contained("wbs 3k deep", "@startwbs\n" + IntStream.range(1, 3_000).mapToObj(i -> "+".repeat(i) + " n")
        .collect(Collectors.joining("\n")) + "\n@endwbs\n", null);
    contained("json 50k deep", "@startjson\n" + "[".repeat(50_000) + "]".repeat(50_000) + "\n@endjson\n", null);
    contained("json objects 20k deep", "@startjson\n" + "{\"a\":".repeat(20_000) + "1" + "}".repeat(20_000)
        + "\n@endjson\n", null);
    contained("yaml 5k deep", "@startyaml\n" + IntStream.range(0, 5_000).mapToObj(i -> " ".repeat(i) + "k:")
        .collect(Collectors.joining("\n")) + "\n@endyaml\n", null);
    contained("activity 20k nested if", uml("start\n" + "if (c) then (y)\n".repeat(20_000) + ":a;\n"
        + "endif\n".repeat(20_000) + "stop"), null);
    contained("activity 10k nested while and fork", uml("start\n" + "while (c)\nfork\n".repeat(10_000)), null);
    contained("class 20k nested packages", uml("package p {\n".repeat(20_000)), null);
    contained("state 20k nested", uml("state s {\n".repeat(20_000)), null);
    contained("legacy 20k nested partitions", uml("(*) --> \"A\"\n" + "partition p {\n".repeat(20_000)), null);
    contained("legacy 20k nested ifs", uml("(*) --> \"A\"\n" + "if \"c\" then\n".repeat(20_000)), null);
    contained("paren and bracket runs", uml("A -> B : " + "(".repeat(100_000) + "[[".repeat(50_000)), null);
  }

  @Test
  void deepNestingIsRefusedInTheGraphFamilies() {
    for (String[] c : new String[][] {{"class package", "package p {"}, {"class namespace", "namespace n {\nclass A"},
        {"description rectangle", "rectangle r {"}, {"description package", "package p {"},
        {"description node", "node n {"}, {"object together", "together {\nobject O"}, {"state", "state s {"},
        {"state with content", "state s {\n[*] --> a"}}) {
      RenderResult r = contained(c[0] + " 20k deep", uml((c[1] + "\n").repeat(20_000)), null);
      mustTrip(c[0] + " 20k deep", r, "nested too deeply");
    }
    contained("class 50 nested packages", uml("package p {\n".repeat(50) + "class A\n" + "}\n".repeat(50)), null);
    contained("class dotted name 5k", uml("class " + "a.".repeat(5_000) + "b"), null);
    contained("description 90 nested rectangles",
        uml("rectangle r {\n".repeat(90) + "[c]\n" + "}\n".repeat(90)), null);
  }

  @Test
  void bigGraphDiagramsAreContained() {
    // class
    contained("class 5k chain", uml(repeat("class C%d\nC%d --> C0", 5_000)), null);
    contained("class 3k classes with relations", uml(repeat("C%d --> C0\nC%d <|-- C1", 3_000)), null);
    contained("class star 5k", uml(repeat("Hub --> L%d", 5_000)), null);
    contained("class complete 80", uml(IntStream.range(0, 80).boxed().flatMap(i -> IntStream.range(0, 80)
        .mapToObj(j -> "N" + i + " --> N" + j)).collect(Collectors.joining("\n"))), null);
    contained("class 20k members", uml("class K {\n" + repeat("+f%d : int", 20_000) + "\n}"), null);
    contained("class long labels", uml("class A\nclass B\nA --> B : " + "label ".repeat(100_000) + "\nclass \""
        + "n".repeat(200_000) + "\" as L"), null);
    contained("class 2k packages", uml(repeat("package p%d {\nclass K%d\n}", 2_000)), null);
    contained("class 100 packages with cross links",
        uml(repeat("package p%d {\nclass K%d\n}", 100) + "\n" + repeat("K%d --> K0", 100)), null);
    contained("class notes 5k", uml("class A\n" + repeat("note left of A : n%d", 5_000)), null);
    // object
    contained("object 5k", uml(repeat("object O%d", 5_000)), null);
    contained("object 5k links", uml("object A\nobject B\n" + repeat("A --> B", 5_000)), null);
    contained("object 20k fields", uml("object A {\n" + repeat("f%d = 1", 20_000) + "\n}"), null);
    contained("object long values", uml("object A {\nk = " + "v".repeat(300_000) + "\n}\nobject \""
        + "n".repeat(200_000) + "\" as L"), null);
    contained("map 10k rows", uml("map M {\n" + repeat("k%d => v", 10_000) + "\n}"), null);
    // description
    contained("description 5k components", uml(repeat("component C%d", 5_000)), null);
    contained("description 5k links", uml("[A]\n[B]\n" + repeat("[A] --> [B]", 5_000)), null);
    contained("description 3k use cases chained", uml(repeat("(U%d) --> (U0)", 3_000)), null);
    contained("description 1k rectangles", uml(repeat("rectangle R%d {\n[c%d]\n}", 1_000)), null);
    contained("description long labels", uml("[A] --> [B] : " + "label ".repeat(100_000)
        + "\ncomponent \"" + "n".repeat(200_000) + "\" as L"), null);
    contained("description 5k interfaces", uml(repeat("interface I%d\nI%d - [C]", 2_500)), null);
    // state (parsed; drawing is not implemented yet)
    contained("state 5k transitions", uml(repeat("S%d --> S0", 5_000)), null);
    contained("state 20k states in a state", uml("state s {\n" + repeat("state S%d", 20_000) + "\n}"), null);
    contained("legacy 5k transitions", uml("(*) --> \"A0\"\n" + repeat("\"A%d\" --> \"A0\"", 5_000)), null);
    contained("legacy long labels", uml("(*) -->[" + "label ".repeat(100_000) + "] \"A\""), null);
    contained("state long labels", uml("S1 --> S2 : " + "label ".repeat(100_000)), null);
  }

  @Test
  void anOutputOverTheLimitIsRefused() {
    String src = uml(repeat("class C%d", 200));
    RenderRequest req = RenderRequest.of(src).limits(FuzzRunner.limits().withMaxOutputChars(10_000));
    RenderResult r = UmlRenderer.builder().build().render(req);
    mustTrip("output limit", r, "too large");
    mustTrip("output limit state", UmlRenderer.builder().build().render(RenderRequest.of(uml(repeat("state S%d", 200)))
        .limits(FuzzRunner.limits().withMaxOutputChars(10_000))), "too large");
    mustTrip("output limit legacy activity", UmlRenderer.builder().build().render(RenderRequest.of(
        uml("(*) --> \"A0\"\n" + repeat("\"A%d\" --> \"A0\"", 200)))
        .limits(FuzzRunner.limits().withMaxOutputChars(10_000))), "too large");
  }

  @Test
  void hugeCountsPerFamilyAreContained() {
    contained("json 300k items", "@startjson\n[" + IntStream.range(0, 300_000).mapToObj(Integer::toString)
        .collect(Collectors.joining(",")) + "]\n@endjson\n", null);
    contained("json 100k keys", "@startjson\n{" + IntStream.range(0, 100_000).mapToObj(i -> "\"k" + i + "\":" + i)
        .collect(Collectors.joining(",")) + "}\n@endjson\n", null);
    contained("yaml 100k keys", "@startyaml\n" + repeat("k%d: v", 100_000) + "\n@endyaml\n", null);
    contained("newpage 50k", uml("A -> B\n" + "newpage\nA -> B\n".repeat(50_000)), null);
    contained("100k notes", uml(repeat("note over A : n%d", 100_000)), null);
    contained("50k activations", uml("A -> B\n" + "activate B\n".repeat(50_000)), null);
    contained("100k classes", uml(repeat("class C%d", 100_000)), null);
    contained("100k relations", uml("class A\nclass B\n" + repeat("A --> B", 100_000)), null);
    contained("100k states", uml(repeat("state S%d", 100_000)), null);
    contained("20k blocks", repeat("@startuml\nA -> B\n@enduml", 20_000), null);
    contained("skinparam 100k", uml(repeat("skinparam k%d v", 100_000) + "\nA -> B"), null);
  }

  @Test
  void hugeNumbersDoNotBreakGeometry() {
    contained("scale", uml("scale 1000000000\nA -> B"), null);
    contained("scale tiny", uml("scale 0.000000001\nA -> B"), null);
    contained("dpi", uml("skinparam dpi 2147483647\nA -> B"), null);
    contained("font size", uml("skinparam defaultFontSize 2147483647\nA -> B : x"), null);
    contained("font size tiny", uml("skinparam defaultFontSize 0.000000001\nA -> B : x"), null);
    contained("size tag", uml("A -> B : <size:2147483647>x"), null);
    contained("padding", uml("skinparam padding 2147483647\nskinparam participantpadding -2147483648\nA -> B"), null);
    contained("round corner", uml("skinparam roundCorner 1e308\nA -> B"), null);
    contained("divider delay", uml("||2147483647||\n...\nA -> B"), null);
    contained("autonumber", uml("autonumber 2147483647 2147483647\nA -> B\nA -> B"), null);
    contained("max width", uml("skinparam maxMessageSize 1e308\nA -> B : x y z"), null);
  }
}
