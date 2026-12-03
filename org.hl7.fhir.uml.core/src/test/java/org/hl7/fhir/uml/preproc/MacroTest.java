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
package org.hl7.fhir.uml.preproc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;

import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.junit.jupiter.api.Test;

/** The macro subset and the bundled library includes (docs/spec/stdlib.md), and their limits. */
class MacroTest {

  private static final String FILE = "m.puml";

  private static PreprocessResult run(String body, Limits limits) {
    BlockSplitter.Result s = BlockSplitter.split(FILE, "@startuml\n" + body + "\n@enduml", limits);
    return new Preprocessor(FILE, IncludeResolver.none(), limits).preprocess(s.blocks().get(0));
  }

  private static PreprocessResult run(String body) {
    return run(body, Limits.defaults());
  }

  private static List<String> texts(PreprocessResult r) {
    return r.lines().stream().map(l -> l.text().strip()).toList();
  }

  private static String error(PreprocessResult r) {
    return r.issues().stream().filter(Issue::isError).map(Issue::message).findFirst().orElse("(no error)");
  }

  // ------------------------------------------------------------------ statements

  @Test
  void aCallTakesTheLineOfTheCallAndTextAfterItIsAppended() {
    PreprocessResult r = run("!procedure P($a)\nrectangle $a\nnote\n!endprocedure\nP(x) : tail");
    assertEquals(List.of("rectangle x", "note : tail"), texts(r));
    assertTrue(r.lines().stream().allMatch(l -> l.file().equals(FILE) && l.line() == 6), r.lines().toString());
  }

  @Test
  void anUnclosedIfIsAcceptedButAnUnclosedIfdefIsNot() {
    assertEquals(List.of("a"), texts(run("!if 1\na")));
    assertEquals(List.of(), texts(run("!if 0\na")));
    assertFalse(run("!ifdef $x\na").issues().isEmpty());
  }

  @Test
  void elseifPicksTheFirstTrueBranchOnly() {
    String src = "!$n = 2\n!if $n == 1\none\n!elseif $n == 2\ntwo\n!elseif $n == 2\ntwo again\n!else\nother\n!endif";
    assertEquals(List.of("two"), texts(run(src)));
    // a branch inside a branch that is not taken stays off whatever its own condition says
    assertEquals(List.of(), texts(run("!if 0\n!if 1\nx\n!else\ny\n!endif\n!endif")));
  }

  @Test
  void errorsNameTheStatementAndTheLine() {
    PreprocessResult arity = run("!procedure Two($a, $b)\nx\n!endprocedure\nTwo(only)");
    assertEquals("Function not found Two", error(arity));
    assertEquals(5, arity.issues().get(0).line());
    assertEquals("!return is only allowed inside a !function", error(run("a\n!return 1")));
    assertTrue(error(run("a\n!endif")).startsWith("!endif without a matching"));
    assertTrue(error(run("!procedure P()\nx")).contains("is never closed with !endprocedure"));
    assertEquals("The preprocessor statement !assert is not supported", error(run("!assert 1 == 2 : bad")));
    assertEquals("The preprocessor statement !foreach is not supported", error(run("!foreach $x in %list()")));
  }

  @Test
  void aStrayEndprocedureIsIgnoredAndOptionOnlyWarns() {
    PreprocessResult r = run("!endprocedure\n!option handwritten %true()\nx");
    assertFalse(r.hasErrors());
    assertEquals(List.of("x"), texts(r));
    assertEquals("!option handwritten is ignored", r.issues().get(0).message());
    assertFalse(r.issues().get(0).isError());
  }

  @Test
  void quotedAndUnquotedArgumentsAreReadDifferently() {
    String defs = "!procedure Q($t)\nQ:$t\n!endprocedure\n!unquoted procedure U($t)\nU:$t\n!endprocedure\n!$v = \"V\"\n";
    assertEquals(List.of("Q:3", "U:1+2"), texts(run(defs + "Q(1+2)\nU(1+2)")));
    assertEquals(List.of("Q:a $v b", "U:a V b"), texts(run(defs + "Q(\"a $v b\")\nU(\"a $v b\")")));
    assertEquals(List.of("Q:a, b", "U:a, b"), texts(run(defs + "Q(\"a, b\")\nU(\"a, b\")")));
    assertEquals("unquoted function/procedure cannot use expression", error(run(defs + "U(\"a \"\"q\"\" b\")")));
  }

  @Test
  void aProcedureMayBeNamedWithADollarAsTheSequenceSupportDoes() {
    String src = "!procedure $one($t, $id=\"\")\n!if ($id==\"\")\n!$id = $t\n!endif\nparticipant \"$t\" as $id\n!endprocedure\n"
        + "!procedure $two($t)\n$one(\"T\", \"\")\n!endprocedure\n$two(\"x\")";
    assertEquals(List.of("participant \"T\" as T"), texts(run(src)));
  }

  @Test
  void aBareParameterNameIsReplacedAsAWholeWord() {
    String src = "!unquoted procedure Lay(e_from, e_to)\ne_from -[hidden]R- e_to e_from_x\n!endprocedure\nLay(a, b)";
    assertEquals(List.of("a -[hidden]R- b e_from_x"), texts(run(src)));
  }

  @Test
  void aVariableAssignedInAProcedureIsLocalButGlobalIsNot() {
    String src = "!$x = \"outer\"\n!procedure P()\n!$x = \"inner\"\n!global $g = \"set\"\n$x\n!endprocedure\nP()\n$x $g";
    assertEquals(List.of("inner", "outer set"), texts(run(src)));
  }

  @Test
  void builtinsAndOperators() {
    assertEquals(List.of("1 0 \\n 1.2026.10"), texts(run("%true() %false() %n() %version()")));
    assertEquals(List.of("ab", "3", "ab1"), texts(run("!$a = \"a\" + \"b\"\n$a\n!$n = 1 + 2\n$n\n!$m = $a + 1\n$m")));
    assertEquals(List.of("yes"), texts(run("!if (\"10\" > \"9\" && \"abc\" < \"abd\")\nyes\n!endif")));
    assertEquals(List.of("%TRUE() %unknown()"), texts(run("%TRUE() %unknown()")));
  }

  @Test
  void aDefaultIsReadWhenDefinedAndAVariableWhenCalled() {
    String src = "!$d = \"early\"\n!procedure P($a = $d)\n$a $d\n!endprocedure\n!$d = \"late\"\nP()";
    assertEquals(List.of("early late"), texts(run(src)));
  }

  @Test
  void aSubstitutedValueIsNotSearchedAgain() {
    assertEquals(List.of("a $b c"), texts(run("!$b = \"BEE\"\n!$x = \"a $b c\"\n$x")));
  }

  // ------------------------------------------------------------------ limits

  @Test
  void aProcedureThatCallsItselfStopsAtTheDepthLimit() {
    PreprocessResult r = run("!procedure A()\nA()\n!endprocedure\nA()");
    assertTrue(r.hasErrors());
    assertTrue(error(r).startsWith("Macros are nested more than 64 deep"), error(r));
    PreprocessResult shallow = run("!procedure A()\nA()\n!endprocedure\nA()", Limits.defaults().withMaxMacroDepth(3));
    assertTrue(error(shallow).startsWith("Macros are nested more than 3 deep"), error(shallow));
  }

  @Test
  void mutualRecursionAndFunctionRecursionAreBoundedToo() {
    assertTrue(error(run("!procedure A()\nB()\n!endprocedure\n!procedure B()\nA()\n!endprocedure\nA()"))
        .startsWith("Macros are nested more than"));
    assertTrue(error(run("!function F($a)\n!return F($a)\n!endfunction\n!$x = F(1)"))
        .startsWith("Macros are nested more than"));
    assertTrue(error(run("!function F($a)\n!return \"x\" + F($a)\n!endfunction\nF(1)"))
        .startsWith("Macros are nested more than"));
  }

  @Test
  void aCallTreeThatBranchesTwiceAtEveryLevelIsStoppedByTheStepBudget() {
    StringBuilder sb = new StringBuilder("!procedure P0()\n!endprocedure\n");
    for (int i = 1; i <= 40; i++) {
      sb.append("!procedure P").append(i).append("()\nP").append(i - 1).append("()\nP").append(i - 1)
          .append("()\n!endprocedure\n");
    }
    sb.append("P40()");
    long start = System.nanoTime();
    PreprocessResult r = run(sb.toString(), Limits.defaults().withMaxMacroDepth(100));
    assertTrue(error(r).startsWith("The macros ran for more than"), error(r));
    assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 20);
  }

  @Test
  void aValueThatDoublesAtEveryLevelIsStoppedBySizeLimits() {
    StringBuilder sb = new StringBuilder("!$s = \"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\"\n");
    for (int i = 0; i < 40; i++) {
      sb.append("!$s = $s + $s\n");
    }
    PreprocessResult r = run(sb.toString());
    assertTrue(error(r).contains("longer than"), error(r));
    // and through a function that returns its argument twice
    PreprocessResult f = run("!function D($a)\n!return $a + $a\n!endfunction\n!$s = D(D(D(D(D(D(D(D(D(D(D(D(D(D(D(D(D(D(D(D("
        + "\"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\")))))))))))))))))))");
    assertTrue(error(f).contains("longer than"), error(f));
  }

  @Test
  void expansionOutputIsBoundedByTheLineLimit() {
    PreprocessResult r = run("!procedure P()\na\nb\nc\n!endprocedure\nP()\nP()\nP()", Limits.defaults().withMaxExpandedLines(7));
    assertTrue(error(r).startsWith("The diagram is longer than 7 lines"), error(r));
  }

  @Test
  void hostileMacroTextNeverThrows() {
    String[] bits = { "!procedure P($a=", "!endprocedure", "!function F(", "!return", "!if (", "!elseif", "!else", "!endif",
        "P(", "F(", ")", "\"", "$a", "%n()", "%substr(", ",", "!global $x ?= ", "!unquoted procedure U(a,b)", "U(1,2)" };
    java.util.Random rnd = new java.util.Random(11);
    for (int i = 0; i < 400; i++) {
      StringBuilder sb = new StringBuilder();
      for (int k = 0; k < 12; k++) {
        sb.append(bits[rnd.nextInt(bits.length)]);
        sb.append(rnd.nextBoolean() ? "\n" : " ");
      }
      PreprocessResult r = run(sb.toString(), Limits.defaults().withMaxMacroSteps(5000));
      assertFalse(r.issues().stream().anyMatch(x -> x.message().startsWith("Internal error")), sb.toString());
    }
  }

  // ------------------------------------------------------------------ the standard library

  private static PreprocessResult include(String directive) {
    return run(directive + "\nBusiness_Event(e, \"Evidence\")");
  }

  @Test
  void archimateIncludeFormsAreAccepted() {
    for (String d : List.of("!include <archimate/Archimate>", "!include <archimate/Archimate.puml>",
        "!include <ARCHIMATE/archimate>", "!include_once <archimate/Archimate>", "!include_many <archimate/Archimate>",
        "!includeurl <archimate/Archimate>", "!include    <archimate/Archimate>   ",
        "!include <archimate/Archimate>\n!include <archimate/Archimate>")) {
      PreprocessResult r = include(d);
      assertFalse(r.hasErrors(), d + " -> " + error(r));
      assertEquals("archimate #BUSINESS \"Evidence\" <<business-event>> as e", texts(r).get(texts(r).size() - 1), d);
    }
  }

  @Test
  void aLibraryFileIsReadOncePerBlockNotOncePerSourceFile() {
    String src = "@startuml\n!include <archimate/Archimate>\nBusiness_Event(a, \"A\")\n@enduml\n"
        + "@startuml\n!include <archimate/Archimate>\nBusiness_Event(b, \"B\")\n@enduml";
    BlockSplitter.Result s = BlockSplitter.split(FILE, src, Limits.defaults());
    Preprocessor p = new Preprocessor(FILE, IncludeResolver.none(), Limits.defaults());
    for (int i = 0; i < 2; i++) {
      PreprocessResult r = p.preprocess(s.blocks().get(i));
      assertFalse(r.hasErrors(), error(r));
      assertTrue(texts(r).get(texts(r).size() - 1).contains("<<business-event>>"));
    }
  }

  @Test
  void themesAndSubdirectoriesAreIncludable() {
    for (String t : List.of("<archimate/themes/shared_style>", "<archimate/themes/puml-theme-archimate-standard>",
        "<archimate/ArchimateSequenceDiagramSupport>", "<archimate/ArchimateSprites>")) {
      assertFalse(run("!include " + t).hasErrors(), t + " " + error(run("!include " + t)));
    }
  }

  @Test
  void libraryLinesKeepTheirOwnFileAndLine() {
    PreprocessResult r = run("!include <archimate/themes/shared_style>");
    assertEquals("<archimate/themes/shared_style.puml>", r.lines().get(0).file());
    assertTrue(r.lines().get(0).line() > 0);
  }

  @Test
  void theArchimateColourVariablesCanBeOverriddenBeforeTheInclude() {
    PreprocessResult r = run("!$ARCH_SPECIAL_SHAPES = %true()\n!include <archimate/Archimate>\nBusiness_Actor(a, \"A\")\n"
        + "Business_Actor(b, \"B\", $nest=%true())");
    List<String> t = texts(r);
    assertEquals("actor \"A\" as a #BUSINESS", t.get(t.size() - 2));
    assertEquals("archimate #BUSINESS \"B\" <<business-actor>> as b", t.get(t.size() - 1));
  }

  @Test
  void libraryIncludeErrorsNameTheTargetAndTheLibrary() {
    assertEquals("Cannot include <archimate/Nope>: no file \"Nope\" in standard library \"archimate\"",
        error(run("!include <archimate/Nope>")));
    assertTrue(error(run("!include <archimate/>")).startsWith("Cannot include <archimate/>"));
    assertTrue(error(run("!include <archimate/themes>")).startsWith("Cannot include <archimate/themes>"));
    assertEquals("Cannot include <nolib/x>: unknown standard library \"nolib\"", error(run("!include <nolib/x>")));
    assertEquals("Cannot include <C4/C4_Container>: standard library \"C4\" is not supported",
        error(run("!include <C4/C4_Container>")));
    assertEquals("Cannot include <material/key>: standard library \"material\" is not supported yet",
        error(run("!include <material/key>")));
    for (String bad : List.of("<archimate>", "<>", "< archimate/Archimate >", "<archimate\\Archimate>",
        "<archimate/Archimate>!X", "\"<archimate/Archimate>\"")) {
      PreprocessResult r = run("!include " + bad);
      assertTrue(r.hasErrors(), bad);
      assertTrue(error(r).startsWith("Cannot include "), bad + " -> " + error(r));
      assertEquals(2, r.issues().get(0).line(), bad);
    }
    assertTrue(error(run("!includesub <archimate/Archimate>!X")).startsWith("Cannot include "));
  }

  @Test
  void aMacroErrorInsideTheLibraryIsReportedAtTheCall() {
    PreprocessResult r = run("!include <archimate/Archimate>\nBusiness_Event(only)");
    assertEquals("Function not found Business_Event", error(r));
    assertEquals(3, r.issues().get(0).line());
    // a name the library does not define is plain text for the later stages to reject
    assertEquals(List.of("Business_Evnt(a, \"x\")"), texts(run("Business_Evnt(a, \"x\")")));
  }
}
