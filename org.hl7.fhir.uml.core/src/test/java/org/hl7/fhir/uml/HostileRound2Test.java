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

import static org.hl7.fhir.uml.HostileResourceTest.contained;
import static org.hl7.fhir.uml.HostileResourceTest.mustTrip;
import static org.hl7.fhir.uml.HostileResourceTest.repeat;
import static org.hl7.fhir.uml.HostileResourceTest.uml;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Hostile inputs of the second hardening round (decision 1347): the state and the legacy activity renderers, and the
 * features added since round 1 (macros and the bundled library, sprites and icons, Creole tables, note placement, the
 * same-rank engine, wrapping, text that is not Latin). Each ends as an image or an error issue within the time bound
 * of {@link FuzzRunner}, with no internal error and safe output; the cases that must trip a limit say so.
 */
class HostileRound2Test {

  private static final String SVG_SPRITE = "sprite $a <svg viewBox=\"0 0 10 10\"><rect width=\"10\" height=\"10\"/>"
      + "<circle r=\"3\"/><path d=\"M0 0L5 5L10 0Z\"/></svg>\n";

  private static String join(String sep, int n, java.util.function.IntFunction<String> f) {
    return IntStream.range(0, n).mapToObj(f).collect(Collectors.joining(sep));
  }

  // ------------------------------------------------------------------ state

  @Test
  void stateNestingAndRegions() {
    // within the depth cap, with content at every level
    contained("90 nested composites with transitions", uml(join("\n", 90, i -> "state C" + i + " {\n[*] --> I" + i)
        + "\n" + "}\n".repeat(90)), null);
    contained("90 nested composites crossing the borders",
        uml(join("\n", 90, i -> "state C" + i + " {\nstate L" + i) + "\nL89 --> L0\nL45 --> L88\n" + "}\n".repeat(90)), null);
    mustTrip("110 nested", contained("110 nested composites", uml("state C {\n".repeat(110)), null), "nested too deeply");
    contained("2000 regions", uml("state C {\n" + "state A\n--\n".repeat(2_000) + "}"), null);
    contained("2000 side by side regions", uml("state C {\n" + "state A\n||\n".repeat(2_000) + "}"), null);
    contained("nested regions", uml("state C {\n".repeat(50) + "state A\n--\nstate B\n--\nstate D\n" + "}\n".repeat(50)), null);
    contained("1000 composites in a row", uml(repeat("state C%d {\nstate X%d\n}", 1_000)), null);
    contained("3000 composites linked in a chain",
        uml(repeat("state C%d {\n}\nC%d --> C0", 3_000)), null);
    contained("dotted names 90 deep", uml("state " + "a.".repeat(89) + "b {\nstate X\n}"), null);
    contained("1000 dotted siblings", uml(repeat("state a.b.c.s%d", 1_000)), null);
  }

  @Test
  void stateManyElements() {
    contained("5000 states", uml(repeat("state S%d", 5_000)), null);
    contained("5000 states chained", uml(repeat("S%d --> S0", 5_000)), null);
    contained("star of 4000", uml(repeat("Hub --> L%d", 4_000)), null);
    contained("complete graph of 70", uml(IntStream.range(0, 70).boxed().flatMap(i -> IntStream.range(0, 70)
        .mapToObj(j -> "N" + i + " --> N" + j)).collect(Collectors.joining("\n"))), null);
    contained("5000 parallel transitions", uml("A --> B\n" + repeat("A --> B : t%d", 5_000)), null);
    contained("3000 self loops", uml(repeat("A --> A : s%d", 3_000)), null);
    contained("3000 start and end uses", uml(repeat("[*] --> S%d\nS%d --> [*]", 1_500)), null);
    contained("3000 forks and choices", uml(repeat("state F%d <<fork>>\nstate C%d <<choice>>\nF%d --> C%d", 1_500)), null);
    contained("5000 notes on one state", uml("state A\n" + repeat("note left of A : n%d", 5_000)), null);
    contained("5000 notes on links", uml("A --> B\n" + repeat("note on link : n%d", 5_000)), null);
    contained("3000 floating notes", uml("state A\n" + repeat("note as N%d\nx\nend note\nN%d --> A", 3_000)), null);
    contained("20k description lines", uml("state A\n" + repeat("A : line %d", 20_000)), null);
    contained("500 history, entry and exit", uml("state C {\n" + repeat("state E%d <<entryPoint>>\nstate X%d <<exitPoint>>", 250)
        + "\n[H] --> A\n[H*] --> B\n}"), null);
    contained("all directions", uml(repeat("A -up-> B%d\nA -down-> C%d\nA -left-> D%d\nA -right-> E%d", 500)), null);
    contained("1500 hidden links", uml(repeat("A -[hidden]-> B%d", 1_500)), null);
    contained("hidden cycle", uml(repeat("S%d -[hidden]-> S0", 800) + "\nS0 -[hidden]-> S1\nS1 -[hidden]-> S0"), null);
    contained("1000 'together'-like clusters", uml(repeat("state G%d {\nstate A%d\nstate B%d\nA%d --> B%d\n}", 600)), null);
  }

  @Test
  void stateLongLinksAndSameRank() {
    contained("4000-dash link", uml("A -" + "-".repeat(4_000) + "> B"), null);
    contained("450000-dash link", uml("A -" + "-".repeat(450_000) + "> B\nB -" + "-".repeat(100_000) + "> C"), null);
    contained("many long links", uml(repeat("S%d -" + "-".repeat(2_000) + "> T", 400)), null);
    contained("500 chain with same-rank links", uml(repeat("S%d -> S0", 500) + "\n" + repeat("S%d --> S0", 500)), null);
    contained("500 nodes in a mixed graph",
        uml(IntStream.range(0, 500).mapToObj(i -> "S" + i + " --> S" + ((i * 7 + 3) % 500) + "\nS" + i + " -> S"
            + ((i * 13 + 1) % 500)).collect(Collectors.joining("\n"))), null);
    contained("flat chain of 3000", uml(IntStream.range(0, 3_000).mapToObj(i -> "S" + i + " -> S" + (i + 1))
        .collect(Collectors.joining("\n"))), null);
  }

  @Test
  void stateTextAndStyle() {
    contained("huge scale", uml("scale 1000000000\nstate A\nA --> B"), null);
    contained("tiny scale", uml("scale 0.000000001\nstate A\nA --> B"), null);
    contained("scale width", uml("scale 99999 width\nstate A\nA --> B"), null);
    contained("scale max", uml("scale max 1x1\nstate A\nA --> B"), null);
    contained("huge dpi", uml("skinparam dpi 2147483647\nstate A\nA --> B"), null);
    contained("zero dpi", uml("skinparam dpi 0\nstate A\nA --> B : x"), null);
    contained("wrap width 1", uml("skinparam wrapWidth 1\nstate A : " + "word ".repeat(3_000) + "\nA --> B : " + "w ".repeat(3_000)
        + "\nnote left of A : " + "x y ".repeat(3_000)), null);
    contained("wrap width huge", uml("skinparam wrapWidth 2147483647\nstate A : w\nA --> B : " + "w ".repeat(5_000)), null);
    contained("wrap width negative", uml("skinparam wrapWidth -1\nstate A : w\nA --> B : w w w"), null);
    contained("max message size 1", uml("skinparam maxMessageSize 1\nstate A : w\nA --> B : w w w w"), null);
    contained("font size huge", uml("skinparam defaultFontSize 2147483647\nstate A : w\nA --> B : x"), null);
    contained("font size zero", uml("skinparam defaultFontSize 0\nstate A : w\nA --> B : x"), null);
    contained("size tag", uml("state A : <size:2147483647>x\nA --> B : <size:99999>y"), null);
    contained("roundcorner and padding", uml("skinparam roundCorner 1e308\nskinparam padding 2147483647\nstate A\nA --> B"), null);
    contained("1M-character name", uml("state \"" + "n".repeat(1_000_000 - 100) + "\" as L\nL --> B"), null);
    contained("1M-character label", uml("A --> B : " + "w".repeat(1_000_000 - 100)), null);
    contained("1M-character description", uml("state A : " + "w".repeat(1_000_000 - 100)), null);
    contained("nested creole", uml("A --> B : " + "<b><i><u>".repeat(20_000) + "x"), null);
    contained("emoji and surrogates", uml("A --> B : " + "😀\ud83d".repeat(1_000) + "\nstate \"" + "😀".repeat(300)
        + "\" as E"), null);
    contained("zero-width, RTL and combining", uml("state \"" + "​".repeat(5_000) + "\" as Z\nZ --> B : "
        + "‮".repeat(2_000) + "á".repeat(2_000) + "\nB : " + "مرحبا hello שלום ".repeat(500)), null);
    contained("NBSP runs", uml("state A : " + " ".repeat(5_000) + "\nA : " + " \n".repeat(200)
        + "\nA --> B :    "), null);
    contained("NUL and noncharacters", uml("A --> B : \u0000￾￿\u0085  " + "\u0000".repeat(3_000)), null);
  }

  @Test
  void stateUnclosedConstructs() {
    contained("5000 unclosed composites", uml("state C {\n".repeat(5_000)), null);
    contained("unclosed note blocks", uml("state A\n" + "note left of A\nx\n".repeat(2_000)), null);
    contained("5000 note openers", uml("state A\n" + "note left of A\n".repeat(5_000)), null);
    contained("5000 legends", uml("legend\n".repeat(5_000)), null);
    contained("unclosed style", uml("<style>\n".repeat(2_000) + "state A"), null);
    contained("unclosed link brackets", uml("A -[ B\n".repeat(2_000) + "A -[#red B\n".repeat(2_000)), null);
    contained("5000 open brackets", uml("A --> B : " + "[[".repeat(5_000) + "(".repeat(5_000) + "<<".repeat(5_000)), null);
    contained("unclosed stereotype and url", uml("state A <<" + "x".repeat(10_000) + "\nstate B [[" + "u".repeat(10_000)), null);
    contained("unclosed if and procedure", uml("!if (1)\n".repeat(2_000) + "!procedure $p()\n".repeat(2_000) + "state A"), null);
    contained("unclosed quote", uml("state \"" + "a".repeat(10_000) + "\nA --> \"" + "b".repeat(10_000)), null);
    contained("no end", "@startuml\n" + repeat("state S%d", 5_000), null);
    contained("5000 starts", "@startuml\n".repeat(5_000), null);
  }

  // ------------------------------------------------------------------ legacy activity

  @Test
  void legacyNesting() {
    contained("90 nested ifs with else",
        uml("(*) --> \"A\"\n" + "if \"c\" then\n-->[yes] \"Y\"\n".repeat(90) + "--> \"Z\"\n" + "else\n-->[no] \"N\"\nendif\n".repeat(90)), null);
    contained("90 nested ifs one-armed",
        uml("(*) --> \"A\"\n" + "if \"c\" then\n-->[yes] \"Y\"\n".repeat(90) + "endif\n".repeat(90)), null);
    mustTrip("110 nested ifs", contained("110 nested ifs", uml("(*) --> \"A\"\n" + "if \"c\" then\n".repeat(110)), null), "nested too deeply");
    contained("90 nested partitions", uml("(*) --> \"A\"\n" + "partition P {\n".repeat(90) + "\"A\" --> \"B\"\n" + "}\n".repeat(90)), null);
    contained("partitions with ifs inside",
        uml("(*) --> \"A\"\n" + "partition P {\nif \"c\" then\n-->[y] \"Y\"\n".repeat(40) + "endif\n}\n".repeat(40)), null);
    contained("3000 sequential ifs", uml("(*) --> \"A\"\n" + repeat("if \"c%d\" then\n-->[y] \"Y%d\"\nelse\n-->[n] \"N%d\"\nendif", 3_000)), null);
    contained("2000 else-ifs", uml("(*) --> \"A\"\nif \"c\" then\n-->[y] \"Y\"\n" + repeat("else if \"c%d\" then\n-->[y] \"Y%d\"", 2_000)
        + "\nendif".repeat(2_000)), null);
    contained("1000 partitions in a row", uml("(*) --> \"A\"\n" + repeat("partition P%d {\n\"A%d\" --> \"B%d\"\n}", 1_000)), null);
    contained("unclosed constructs", uml("(*) --> \"A\"\n" + "if \"c\" then\npartition p {\n".repeat(2_000)), null);
  }

  @Test
  void legacyManyElements() {
    contained("5000 activities chained", uml("(*) --> \"A0\"\n" + repeat("\"A%d\" --> \"A0\"", 5_000)), null);
    contained("a line of 5000 continuations", uml("(*) --> \"A\"\n" + repeat("--> \"B%d\"", 5_000)), null);
    contained("fan-out of 3000", uml("(*) --> \"Hub\"\n" + repeat("\"Hub\" --> \"L%d\"", 3_000)), null);
    contained("complete graph of 60", uml("(*) --> \"N0\"\n" + IntStream.range(0, 60).boxed().flatMap(i -> IntStream.range(0, 60)
        .mapToObj(j -> "\"N" + i + "\" --> \"N" + j + "\"")).collect(Collectors.joining("\n"))), null);
    contained("3000 bars", uml("(*) --> \"A\"\n" + repeat("\"A\" --> ===B%d===\n===B%d=== --> \"C%d\"", 1_500)), null);
    contained("one bar, 3000 links", uml("(*) --> ===B===\n" + repeat("===B=== --> \"C%d\"", 3_000)), null);
    contained("5000 notes", uml("(*) --> \"A\"\n" + repeat("note right: n%d", 5_000)), null);
    contained("3000 note blocks", uml("(*) --> \"A\"\n" + repeat("note left of \"A\"\nn%d\nend note", 3_000)), null);
    contained("3000 start discs", uml(repeat("(*) --> \"A%d\"", 3_000)), null);
    contained("3000 end rings", uml("(*) --> \"A\"\n" + repeat("\"A\" --> (*)", 3_000)), null);
    contained("labels 3000", uml("(*) --> \"A\"\n" + repeat("\"A\" -->[label %d] \"B%d\"", 3_000)), null);
    contained("all directions", uml("(*) --> \"A\"\n" + repeat("\"A\" -up-> \"B%d\"\n\"A\" -left-> \"C%d\"\n\"A\" -right-> \"D%d\"\n\"A\" -down-> \"E%d\"", 500)), null);
    contained("hidden links", uml("(*) --> \"A\"\n" + repeat("\"A\" -[hidden]-> \"B%d\"", 1_500)), null);
    contained("4000-dash link", uml("(*) -" + "-".repeat(4_000) + "> \"A\""), null);
    contained("450000-dash link", uml("(*) -" + "-".repeat(450_000) + "> \"A\"\n\"A\" -" + "-".repeat(100_000) + "> \"B\""), null);
    contained("many long links", uml("(*) --> \"A\"\n" + repeat("\"A\" -" + "-".repeat(2_000) + "> \"T%d\"", 400)), null);
    contained("500-node mixed graph", uml("(*) --> \"A0\"\n" + IntStream.range(0, 500).mapToObj(i -> "\"A" + i + "\" --> \"A"
        + ((i * 7 + 3) % 500) + "\"\n\"A" + i + "\" -up-> \"A" + ((i * 13 + 1) % 500) + "\"").collect(Collectors.joining("\n"))), null);
  }

  @Test
  void legacyTextAndStyle() {
    String head = "(*) --> \"A\"\n";
    contained("huge scale", uml("scale 1000000000\n" + head + "\"A\" --> \"B\""), null);
    contained("tiny scale", uml("scale 0.000000001\n" + head + "\"A\" --> \"B\""), null);
    contained("scale width", uml("scale 99999 width\n" + head + "\"A\" --> \"B\""), null);
    contained("huge dpi", uml("skinparam dpi 2147483647\n" + head + "\"A\" --> \"B\""), null);
    contained("zero dpi", uml("skinparam dpi 0\n" + head + "\"A\" --> \"B\""), null);
    contained("wrap width 1", uml("skinparam wrapWidth 1\n" + head + "\"A\" -->[" + "w ".repeat(3_000) + "] \"" + "word ".repeat(3_000)
        + "\"\nnote left: " + "x y ".repeat(3_000)), null);
    contained("wrap width huge", uml("skinparam wrapWidth 2147483647\n" + head + "\"A\" --> \"" + "w ".repeat(5_000) + "\""), null);
    contained("wrap width negative", uml("skinparam wrapWidth -1\n" + head + "\"A\" --> \"w w w\""), null);
    contained("font size huge", uml("skinparam defaultFontSize 2147483647\n" + head + "\"A\" --> \"B\" "), null);
    contained("font size zero", uml("skinparam defaultFontSize 0\nskinparam ArrowFontSize 0\n" + head + "\"A\" -->[x] \"B\""), null);
    contained("1M-character activity", uml(head + "\"A\" --> \"" + "w".repeat(1_000_000 - 100) + "\""), null);
    contained("1M-character label", uml(head + "\"A\" -->[" + "w".repeat(1_000_000 - 100) + "] \"B\""), null);
    contained("nested creole", uml(head + "\"A\" --> \"" + "<b><i><u>".repeat(20_000) + "x\""), null);
    contained("emoji and surrogates", uml(head + "\"A\" --> \"" + "😀\ud83d".repeat(1_000) + "\""), null);
    contained("zero-width, RTL, combining", uml(head + "\"A\" --> \"" + "​".repeat(5_000) + "\"\n\"A\" -->[" + "‮".repeat(2_000)
        + "á".repeat(2_000) + "] \"" + "مرحبا hello שלום ".repeat(500) + "\""), null);
    contained("NBSP runs", uml(head + "\"A\" --> \"" + " ".repeat(5_000) + "\"\n\"A\" -->[  ] \" \""), null);
    contained("NUL and noncharacters", uml(head + "\"A\" --> \"\u0000￾￿\u0085  " + "\u0000".repeat(3_000) + "\""), null);
    contained("unclosed quotes and brackets", uml(head + "\"A\" --> \"" + "b".repeat(10_000) + "\n\"A\" -->[" + "l".repeat(10_000)
        + "\n--> \"" + "[[".repeat(5_000)), null);
    contained("5000 open note blocks", uml(head + "note left of \"A\"\n".repeat(5_000)), null);
    contained("no end", "@startuml\n" + head + repeat("\"A%d\" --> \"B\"", 5_000), null);
  }

  // ------------------------------------------------------------------ features added since round 1

  @Test
  void spritesAndIconsInStateAndLegacy() {
    String s = SVG_SPRITE;
    contained("20k sprite uses in a state label", uml(s + "state A : " + "<$a>".repeat(20_000)), null);
    contained("20k sprite uses in a link label", uml(s + "A --> B : " + "<$a,scale=3>".repeat(20_000)), null);
    contained("sprite uses across 3000 states", uml(s + repeat("state S%d : <$a><$a>", 3_000)), null);
    contained("sprite uses across 3000 legacy activities", uml(s + "(*) --> \"A\"\n" + repeat("\"A\" --> \"<$a> B%d\"", 3_000)), null);
    contained("sprite as stereotype", uml(s + repeat("state S%d <<$a>>", 2_000)), null);
    contained("4000 sprite definitions", uml(repeat("sprite $s%d <svg viewBox=\"0 0 10 10\"><rect width=\"10\" height=\"10\"/></svg>", 4_000) + "\nstate A : <$s1>"), null);
    contained("sprite with 3000 segments, used 3000 times", uml("sprite $a <svg viewBox=\"0 0 10 10\"><path d=\"" + "M0 0L1 1".repeat(3_000)
        + "\"/></svg>\nstate A : " + "<$a>".repeat(3_000)), null);
    contained("sprite nesting", uml("sprite $a <svg viewBox=\"0 0 10 10\">" + "<g>".repeat(200) + "<rect/>" + "</g>".repeat(200)
        + "</svg>\nstate A : <$a>"), null);
    contained("huge sprite scale", uml(s + "state A : <$a,scale=1e308>\nB : <$a,scale=99999999>\nC : <$a,scale=0>\nD : <$a,scale=-5>"), null);
    contained("30k icons in a label", uml("state A : " + "<&star>".repeat(30_000)), null);
    contained("icons across 3000 states", uml(repeat("state S%d : <&star,scale=9999><&heart>", 3_000)), null);
    contained("icons in legacy labels", uml("(*) --> \"A\"\n" + repeat("\"A\" -->[<&star><&star>] \"<&heart> B%d\"", 2_000)), null);
    contained("unknown and malformed icons", uml("state A : <&nope><&><&" + "x".repeat(20_000) + "><&star,scale=><&star,color=\u0000>"), null);
    contained("unknown sprite", uml("state A : <$nope>".repeat(1) + "\nA : " + "<$nope>".repeat(10_000)), null);
  }

  @Test
  void macrosAndTheBundledLibrary() {
    contained("procedure making 20k states", uml("!procedure $p($n)\nstate $n\n!endprocedure\n" + repeat("$p(\"S%d\")", 20_000)), null);
    contained("procedure calling itself", uml("!procedure $p()\n$p()\nstate A\n!endprocedure\n$p()"), null);
    contained("mutually recursive procedures", uml("!procedure $p()\n$q()\n!endprocedure\n!procedure $q()\n$p()\n!endprocedure\n$p()"), null);
    contained("function that doubles a string", uml("!function $f($s)\n!return $s + $s\n!endfunction\n!$x = \"ab\"\n"
        + repeat("!$x = $f($x)", 60) + "\nstate A : $x"), null);
    contained("define chain doubling", uml("!define Z0 x x\n" + join("\n", 58, i -> "!define Z" + (i + 1) + " Z" + i + " Z" + i)
        + "\nstate A : Z58"), null);
    contained("deep call nesting", uml("!function $f($a)\n!return $a\n!endfunction\nstate A : " + "$f(".repeat(2_000) + "1" + ")".repeat(2_000)), null);
    contained("call arguments", uml("!function $f($a)\n!return $a\n!endfunction\nstate A : $f(" + "1,".repeat(50_000) + "1)"), null);
    contained("20k conditionals", uml(repeat("!if (%strlen(\"x\") == 1)\nstate S%d\n!endif", 20_000)), null);
    contained("date format bombs", uml("state A : %date(\"" + "yyyy".repeat(10_000) + "\")\nB : %date(\"'" + "x".repeat(10_000) + "\")\nC : %date(\"\u0000\")"), null);
    contained("20k date calls", uml("state A : " + "%date(\"HH:mm:ss.SSS\")".repeat(20_000)), null);
    contained("string built-ins", uml("state A : %substr(\"abc\", -99999999999, 99999999999)%upper(%lower(%string(99999999999999999999)))"
        + "%strlen(\"\ud83d\")%mod(1, 0)%intval(\"1" + "0".repeat(1_000) + "\")"), null);
    String lib = "!include <archimate/Archimate>\n";
    contained("library included 2000 times", uml(lib.repeat(2_000) + "state A"), null);
    contained("library included in a legacy diagram", uml(lib + "(*) --> \"A\""), null);
    contained("many library names", uml(repeat("!include <archimate/Nope%d>", 3_000)), null);
    contained("malformed library names", uml("!include <" + "a".repeat(100_000) + ">\n!include <archimate/" + "b".repeat(100_000) + ">\n!include <" + "/".repeat(5_000) + ">"), null);
    contained("library with 500 elements and links", uml(lib + repeat("Business_Actor(a%d, \"A%d\")", 500) + "\n" + repeat("Rel_Flow(a%d, a0, \"f\")", 500)), null);
    contained("library elements, 3000", uml(lib + repeat("Business_Actor(a%d, \"A%d\")", 3_000)), null);
    contained("library elements with many icons", uml(lib + repeat("Business_Actor(a%d, \"<&star><&star>\")", 1_500)), null);
  }

  @Test
  void creoleTablesAndNotes() {
    contained("5000-row table in a state note", uml("state A\nnote left of A\n" + repeat("| a | b | c |", 5_000) + "\nend note"), null);
    contained("50-column, 2000-row table", uml("state A\nnote left of A\n" + ("| a ".repeat(50) + "|\n").repeat(2_000) + "end note"), null);
    contained("a 100000-cell row", uml("state A\nnote left of A\n" + "| a ".repeat(100_000) + "|\nend note"), null);
    contained("tables in 1000 notes", uml("state A\n" + repeat("note left of A\n| a | b |\n| c | d |\nend note", 1_000)), null);
    contained("table with colours and sizes", uml("state A\nnote left of A\n" + repeat("<#red>| <size:99999>x |<#blue,#green> y |= h |", 2_000) + "\nend note"), null);
    contained("table with nested creole", uml("state A\nnote left of A\n" + "| " + "<b><i><u>".repeat(10_000) + " |\nend note"), null);
    contained("ragged tables", uml("state A\nnote left of A\n" + join("\n", 3_000, i -> "|" + " a |".repeat(i % 40)) + "\nend note"), null);
    contained("table with icons and sprites", uml(SVG_SPRITE + "state A\nnote left of A\n" + repeat("| <$a> | <&star> |", 3_000) + "\nend note"), null);
    contained("table in a legacy note", uml("(*) --> \"A\"\nnote left of \"A\"\n" + repeat("| a | b | c |", 5_000) + "\nend note"), null);
    contained("table in a link label", uml("A --> B : " + "| a ".repeat(10_000) + "|"), null);
    contained("lists and rules", uml("state A\nnote left of A\n" + repeat("* a\n** b\n*** c\n# d\n----\n====", 2_000) + "\nend note"), null);
    contained("20k-line note", uml("state A\nnote left of A\n" + repeat("line %d", 20_000) + "\nend note"), null);
    contained("20k blank rows", uml("state A\nnote left of A\n" + "\n".repeat(20_000) + "x\nend note"), null);
  }

  @Test
  void notePlacementAndSameRank() {
    contained("notes on every side, 1000 states", uml(repeat("state S%d\nnote left of S%d : a\nnote right of S%d : b\nnote top of S%d : c\nnote bottom of S%d : d", 1_000)), null);
    contained("notes and links, class", uml("class A\nclass B\nA --> B\n" + repeat("note on link : n%d", 3_000)), null);
    contained("class: 3000 notes on 300 classes", uml(repeat("class C%d\nnote left of C%d : n\nnote right of C%d : n", 300)
        + "\n" + repeat("C%d --> C0", 300)), null);
    contained("description: notes on links", uml("[A] --> [B]\n" + repeat("note on link : n%d", 3_000)), null);
    contained("description: floating notes to many targets", uml("note as N\nx\nend note\n" + repeat("N .. [C%d]", 3_000)), null);
    contained("class: 500 nodes, 750 edges", uml(IntStream.range(0, 500).mapToObj(i -> "class C" + i + "\nC" + i + " --> C" + ((i * 7 + 3) % 500)
        + "\nC" + i + " - C" + ((i * 13 + 1) % 500)).collect(Collectors.joining("\n"))), null);
    contained("description: 500 nodes, same rank", uml(IntStream.range(0, 500).mapToObj(i -> "[C" + i + "] --> [C" + ((i * 7 + 3) % 500)
        + "]\n[C" + i + "] - [C" + ((i * 13 + 1) % 500) + "]").collect(Collectors.joining("\n"))), null);
    contained("class: a flat chain of 3000", uml(IntStream.range(0, 3_000).mapToObj(i -> "C" + i + " - C" + (i + 1)).collect(Collectors.joining("\n"))), null);
    contained("class: one flat hub of 2000", uml(repeat("Hub - L%d", 2_000)), null);
    contained("class: flat cycle of 1000", uml(IntStream.range(0, 1_000).mapToObj(i -> "C" + i + " - C" + ((i + 1) % 1_000)).collect(Collectors.joining("\n"))), null);
    contained("object: flat chain of 1500", uml(IntStream.range(0, 1_500).mapToObj(i -> "object O" + i + "\nO" + i + " - O" + (i + 1))
        .collect(Collectors.joining("\n"))), null);
  }

  @Test
  void wrappingAndErrors() {
    contained("wrap width 1 in classes", uml("skinparam wrapWidth 1\nclass A {\n" + repeat("+f%d : " + "word ".repeat(10), 2_000) + "\n}"), null);
    contained("wrap width 1 on 20k-word label", uml("skinparam wrapWidth 1\n[A] --> [B] : " + "word ".repeat(20_000)), null);
    contained("wrap width 5 in a sequence note", uml("skinparam wrapWidth 5\nA -> B\nnote over A : " + "ab cd ".repeat(20_000)), null);
    contained("error parity: 5000 bad lines", uml(repeat("@@@ bad %d", 5_000)), null);
    contained("error parity: bad directives", uml(repeat("!bogus%d x", 3_000) + "\nA -> B"), null);
    contained("error parity: 3000 diagrams with an error",
        repeat("@startuml\nA -> \n@enduml", 3_000), null);
    contained("error parity: unknown block kinds", repeat("@startfoo%d\nx\n@endfoo%d", 3_000), null);
    contained("20k blocks, state", repeat("@startuml\nstate A\nA --> B\n@enduml", 20_000), null);
    contained("20k blocks, legacy", repeat("@startuml\n(*) --> \"A\"\n@enduml", 20_000), null);
  }

  @Test
  void outputIsSafeForHostileStateAndLegacyText() {
    String hostile = "<script>alert(1)</script><img src=x onerror=alert(1)>\" onload=\"x\" ]]> &#0; &#x110000; javascript:alert(1)";
    RenderResult r = contained("hostile state text", uml("state \"" + hostile.replace("\"", "'") + "\" as A\nA : " + hostile
        + "\nA --> B : " + hostile + "\nnote left of A\n" + hostile + "\nend note\nstate C [[javascript:alert(1)]]\nA --> C : [[javascript:alert(1) x]]"), null);
    assertTrue(!r.images().isEmpty() || r.hasErrors(), "no outcome");
    contained("hostile legacy text", uml("(*) --> \"" + hostile.replace("\"", "'") + "\"\n\"x\" -->[" + hostile.replace("]", ")")
        + "] \"y\"\nnote right: " + hostile + "\n\"x\" --> \"z\" [[javascript:alert(1)]]"), null);
    contained("hostile names", uml("state \"" + "\u0000\u0001\u001f\ud800".repeat(100) + "\" as A\nA --> A"), null);
    contained("hostile url", uml("state A [[http://x.example/?a=1&b=<>\"' tip]]\nstate B [[//evil.example/x]]\nstate C [[file:///etc/passwd]]\nstate D [[ java\tscript:x()]]"), null);
  }
}
