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
  void aFunctionLikeDefineIsCalledOnlyWithItsParenthesis() {
    // spec stdlib.md 12: !define N() and !definelong N are called as N(), never as the bare name
    assertEquals(List.of("A -> B"), texts(run("!define B2() A -> B\nB2()")));
    assertEquals(List.of("B2"), texts(run("!define B2() A -> B\nB2")));
    assertEquals(List.of("A -> B"), texts(run("!definelong BANNER\nA -> B\n!enddefinelong\nBANNER()")));
    assertEquals(List.of("BANNER"), texts(run("!definelong BANNER\nA -> B\n!enddefinelong\nBANNER")));
    assertEquals(List.of("X : BANNER and A -> B ok"),
        texts(run("!definelong BANNER\nA -> B\n!enddefinelong\nX : BANNER and BANNER() ok")));
    // parameters are whole words; a space before the parenthesis is no call
    assertEquals(List.of("A -> C"), texts(run("!define B2(x) A -> x\nB2(C)")));
    assertEquals(List.of("B2 (D)"), texts(run("!define B2(x) A -> x\nB2 (D)")));
    assertEquals(List.of("a-1-b-2"), texts(run("!define J(p, q) a-p-b-q\nJ(1, 2)")));
    // an object-like define has no call form: the name expands and the parentheses stay
    assertEquals(List.of("value() value"), texts(run("!define V value\nV() V")));
  }

  @Test
  void aFunctionLikeDefineChecksItsArity() {
    PreprocessResult r = run("!definelong BANNER\nA -> B\n!enddefinelong\nBANNER(1)");
    assertEquals("No matching function for BANNER", error(r));
    assertEquals(5, r.issues().get(0).line());
    assertEquals(List.of("F()"), texts(run("!define F(a) a\n!undef F\nF()")));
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
    assertEquals("No matching function for Two", error(arity));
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

  // ------------------------------------------------------------------ budgets across blocks, time and volume

  private static String callTree(int levels) {
    StringBuilder sb = new StringBuilder("!procedure P0()\n!endprocedure\n");
    for (int i = 1; i <= levels; i++) {
      sb.append("!procedure P").append(i).append("()\nP").append(i - 1).append("()\nP").append(i - 1)
          .append("()\n!endprocedure\n");
    }
    return sb.append("P").append(levels).append("()").toString();
  }

  private static String repeat(String s, int n) {
    return s.repeat(n);
  }

  @Test
  void theStepBudgetIsForTheWholeSourceNotForEachBlock() {
    // one block costs about 17,000 steps; three of them do not fit in a budget of 40,000
    String block = "@startuml\n" + callTree(12) + "\n@enduml\n";
    Limits limits = Limits.defaults().withMaxMacroSteps(40_000);
    BlockSplitter.Result s = BlockSplitter.split(FILE, repeat(block, 30), limits);
    Preprocessor p = new Preprocessor(FILE, IncludeResolver.none(), limits);
    int failed = 0;
    int firstFailure = -1;
    for (int i = 0; i < s.blocks().size(); i++) {
      PreprocessResult r = p.preprocess(s.blocks().get(i));
      if (r.hasErrors()) {
        failed++;
        firstFailure = firstFailure < 0 ? i : firstFailure;
        assertTrue(error(r).startsWith("The macros ran for more than 40000 steps"), error(r));
      }
    }
    assertTrue(firstFailure >= 1 && firstFailure <= 4, "first failure at block " + firstFailure);
    assertEquals(30 - firstFailure, failed, "every block after the budget is spent fails at once");
  }

  @Test
  void manyBlocksOfAHeavyMacroAreStoppedQuickly() {
    String heavy = "@startuml\n!function f($d)\n!if $d < 17\n!$a = f($d + 1)\n!$b = f($d + 1)\n!endif\n!return \"x\"\n"
        + "!endfunction\n!$z = f(0)\nA -> B\n@enduml\n";
    Limits limits = Limits.defaults();
    BlockSplitter.Result s = BlockSplitter.split(FILE, repeat(heavy, 100), limits);
    Preprocessor p = new Preprocessor(FILE, IncludeResolver.none(), limits);
    long start = System.nanoTime();
    int failed = 0;
    for (var b : s.blocks()) {
      failed += p.preprocess(b).hasErrors() ? 1 : 0;
    }
    assertTrue(failed >= 95, "failed " + failed);
    assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 20);
  }

  @Test
  void copyingBigValuesIsChargedByTheirSize() {
    // each call assigns a 60,000 character value four times: the copies, not only the calls, use up the budget
    String big = "x".repeat(60_000);
    String src = "!function f($d)\n!if $d < 16\n!$a = f($d + 1)\n!$b = f($d + 1)\n!endif\n"
        + "!$c1 = \"" + big + "\"\n!$c2 = \"" + big + "\"\n!$c3 = \"" + big + "\"\n!$c4 = \"" + big + "\"\n"
        + "!return \"x\"\n!endfunction\n!$z = f(0)";
    long start = System.nanoTime();
    PreprocessResult r = run(src);
    assertTrue(error(r).startsWith("The macros ran for more than"), error(r));
    assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 8);
  }

  @Test
  void theTimeBudgetStopsTheMacros() {
    Limits limits = Limits.defaults().withMaxMacroDepth(100).withMaxMacroSteps(Integer.MAX_VALUE)
        .withLayoutBudget(Duration.ofMillis(200));
    BlockSplitter.Result s = BlockSplitter.split(FILE, "@startuml\n" + callTree(60) + "\n@enduml", limits);
    long start = System.nanoTime();
    PreprocessResult r = new Preprocessor(FILE, IncludeResolver.none(), limits).preprocess(s.blocks().get(0));
    assertTrue(error(r).startsWith("The macros ran for longer than the time budget"), error(r));
    assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 5);
    // a budget that began long ago is spent already: the first definition fails at the block's start
    Limits tiny = Limits.defaults().withLayoutBudget(Duration.ofMillis(1));
    PreprocessResult late = new Preprocessor(FILE, IncludeResolver.none(), tiny, System.nanoTime() - 1_000_000_000L)
        .preprocess(BlockSplitter.split(FILE, "@startuml\n" + callTree(12) + "\n@enduml", tiny).blocks().get(0));
    assertEquals(List.of(Issue.error(FILE, 1, "The layout time budget was exceeded")), late.issues());
  }

  @Test
  void theCharactersOfAllEmittedLinesAreBounded() {
    String src = "!$s = \"" + "a".repeat(10_000) + "\"\n!procedure P()\n$s\n!endprocedure\n" + repeat("P()\n", 40);
    PreprocessResult r = run(src, Limits.defaults().withMaxExpandedChars(200_000));
    assertTrue(error(r).startsWith("The diagram is longer than 200000 characters after includes and macros"), error(r));
    assertFalse(run(src).hasErrors());
    // a procedure that emits a long line from a branching call tree cannot fill the heap either
    String tree = "!$s = \"" + "b".repeat(60_000) + "\"\n!procedure t($d)\n!if $d < 20\nt($d + 1)\nt($d + 1)\n!else\n"
        + "note \"$s\" as N\n!endif\n!endprocedure\nt(0)";
    long start = System.nanoTime();
    PreprocessResult big = run(tree);
    assertTrue(big.hasErrors());
    assertTrue(big.lines().stream().mapToLong(l -> l.text().length() + 1L).sum() <= Limits.defaults().maxExpandedChars());
    assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 20);
  }

  @Test
  void aCallSuffixCannotPushALineOverTheLimit() {
    String src = "!$s = \"" + "a".repeat(65_000) + "\"\n!procedure P()\n$s\n!endprocedure\nP()" + "b".repeat(1_000);
    PreprocessResult r = run(src);
    assertTrue(error(r).startsWith("A line is longer than 65536 characters"), error(r));
    assertTrue(r.lines().stream().allMatch(l -> l.text().length() <= 65_536));
  }

  @Test
  void aSubstitutionIsCheckedBeforeItIsBuilt() {
    // the define would make a line of 40,000 x 9 characters: refused without building it
    String src = "!define LONG " + "w".repeat(40_000) + "\nLONG LONG LONG LONG";
    PreprocessResult r = run(src);
    assertTrue(error(r).startsWith("A definition expands to more than 65536 characters"), error(r));
  }

  @Test
  void unmatchedCallsInALongLineAreChargedNotQuadratic() {
    String src = "!function f($a)\n!return $a\n!endfunction\n" + "f(".repeat(32_000) + "x";
    long start = System.nanoTime();
    PreprocessResult r = run(src);
    assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 8);
    assertFalse(r.issues().stream().anyMatch(x -> x.message().startsWith("Internal error")), error(r));
    // %name( too
    String pct = "%upper(".repeat(9_000) + "x";
    long start2 = System.nanoTime();
    run(pct);
    assertTrue(Duration.ofNanos(System.nanoTime() - start2).toSeconds() < 8);
  }

  @Test
  void deeplyNestedExpressionsAreALimitErrorNotAStackOverflow() throws Exception {
    String parens = "!$x = " + "(".repeat(20_000) + "1" + ")".repeat(20_000);
    String calls = "!function f($a)\n!return $a\n!endfunction\n!$x = " + "f(".repeat(15_000) + "1" + ")".repeat(15_000);
    String pct = "!$x = " + "%upper(".repeat(8_000) + "1" + ")".repeat(8_000);
    for (String src : List.of(parens, calls, pct)) {
      PreprocessResult[] out = new PreprocessResult[1];
      // a small stack: the limit must come before the JVM's
      Thread t = new Thread(null, () -> out[0] = run(src), "small-stack", 512 * 1024);
      t.start();
      t.join();
      assertTrue(error(out[0]).startsWith("Expressions are nested more than"), error(out[0]));
    }
  }

  @Test
  void aRecursionWithExpressionsAtEveryLevelStillFitsTheStack() throws Exception {
    // 60 nested calls, each evaluating a few nested expressions: a limit error or a result, never an internal error
    String src = "!function f($n)\n!if $n == 0\n!return 0\n!endif\n!return (($n + (1 + (2 + 3)))) + f($n + -1)\n!endfunction\n"
        + "!$x = f(60)\n$x";
    PreprocessResult[] out = new PreprocessResult[1];
    Thread t = new Thread(null, () -> out[0] = run(src), "small-stack", 512 * 1024);
    t.start();
    t.join();
    assertFalse(out[0].issues().stream().anyMatch(x -> x.message().startsWith("Internal error")), error(out[0]));
  }

  // ------------------------------------------------------------------ expression details

  @Test
  void signedNumbersAddAndAnUnsetVariableIsNotEqualToAnything() {
    assertEquals(List.of("1", "-5", "3"), texts(run("!$a = -2+3\n$a\n!$b = -2 + -3\n$b\n!$c = 5 + -2\n$c")));
    assertEquals(List.of("no", "yes", "no", "yes"), texts(run("!if $u == $u\nyes\n!else\nno\n!endif\n"
        + "!if $u != $u\nyes\n!endif\n!if $u == \"$u\"\nyes\n!else\nno\n!endif\n!if $u != 0\nyes\n!endif")));
    // a number of more than 18 digits is a limit error, not text and not a wrapped value
    String big = "999999999999999999";
    assertEquals(List.of(big), texts(run("!$a = " + big + " + 0\n$a")));
    assertEquals("A number is longer than 18 digits", error(run("!$a = " + big + " + 1")));
    assertEquals(List.of("ab"), texts(run("!$a = \"" + big + "9\" + 1\n!$b = \"a\" + \"b\"\n$b")));
  }

  @Test
  void theRightSideOfAndAndOrIsNotEvaluatedWhenTheLeftSideDecides() {
    String defs = "!global $n = 0\n!function f()\n!global $n = $n + 1\n!return 1\n!endfunction\n";
    assertEquals(List.of("0"), texts(run(defs + "!if %false() && f()\nyes\n!endif\n$n")));
    assertEquals(List.of("yes", "0"), texts(run(defs + "!if %true() || f()\nyes\n!endif\n$n")));
    assertEquals(List.of("yes", "1"), texts(run(defs + "!if %true() && f()\nyes\n!endif\n$n")));
    assertEquals(List.of("yes", "1"), texts(run(defs + "!if %false() || f()\nyes\n!endif\n$n")));
    assertEquals(List.of("0"), texts(run(defs + "!if %false() && (f() == 1 && f())\nyes\n!endif\n$n")));
  }

  @Test
  void aStrayEndStatementWithMoreLettersDoesNotCloseABody() {
    assertTrue(error(run("!procedure P()\nx\n!endprocedurex\nP()")).contains("is never closed"));
    assertEquals(List.of("x"), texts(run("!procedure P()\nx\n!endprocedure\nP()")));
  }

  @Test
  void anIncludeInsideAProcedureIsReadFromTheFileThatDefinedIt() {
    List<String> asked = new java.util.ArrayList<>();
    IncludeResolver resolver = (from, target) -> {
      asked.add(from + " -> " + target);
      return target.equals("lib.puml")
          ? IncludeResolver.Result.found("sub/lib.puml", "!procedure P()\n!include other.puml\n!endprocedure")
          : IncludeResolver.Result.found("sub/other.puml", "inner");
    };
    Limits limits = Limits.defaults();
    BlockSplitter.Result s = BlockSplitter.split(FILE, "@startuml\n!include lib.puml\nP()\n@enduml", limits);
    PreprocessResult r = new Preprocessor(FILE, resolver, limits).preprocess(s.blocks().get(0));
    assertEquals(List.of("inner"), texts(r));
    assertEquals(List.of(FILE + " -> lib.puml", "sub/lib.puml -> other.puml"), asked);
  }

  @Test
  void aSourceNamedLikeALibraryFileIsNotTreatedAsOne() {
    for (String name : List.of("<stdin>", "<archimate/Archimate.puml>", "<x>")) {
      IncludeResolver resolver = (from, target) -> IncludeResolver.Result.found("inc.puml", "included");
      Limits limits = Limits.defaults();
      BlockSplitter.Result s = BlockSplitter.split(name, "@startuml\n!include inc.puml\n@enduml", limits);
      PreprocessResult r = new Preprocessor(name, resolver, limits).preprocess(s.blocks().get(0));
      assertFalse(r.hasErrors(), name + " " + error(r));
      assertEquals(List.of("included"), texts(r), name);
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
    assertEquals("Cannot include <material/key-variant>: no file \"key-variant\" in standard library \"material\"",
        error(run("!include <material/key-variant>")));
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
    assertEquals("No matching function for Business_Event", error(r));
    assertEquals(3, r.issues().get(0).line());
    // a name the library does not define is plain text for the later stages to reject
    assertEquals(List.of("Business_Evnt(a, \"x\")"), texts(run("Business_Evnt(a, \"x\")")));
  }

  // ------------------------------------------------------------------ expansion bounds (decision 1367)

  /** Bytes the current thread allocated so far, or -1 where the JVM does not tell. */
  private static long allocated() {
    java.lang.management.ThreadMXBean b = java.lang.management.ManagementFactory.getThreadMXBean();
    if (b instanceof com.sun.management.ThreadMXBean sb && sb.isThreadAllocatedMemorySupported()) {
      return sb.getThreadAllocatedBytes(Thread.currentThread().getId());
    }
    return -1;
  }

  @Test
  void aShortBodyRepeatingALongArgumentStopsAtTheLineLimitWhileItIsBuilt() {
    String body = "a ".repeat(32_000).strip();
    String arg = "x".repeat(30_000);
    long before = allocated();
    long start = System.nanoTime();
    PreprocessResult r = run("!define F(a) " + body + "\nF(" + arg + ")");
    long used = allocated() - before;
    assertTrue(error(r).contains("expands to more than 65536"), error(r));
    assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 5);
    // the unbounded expansion built ~1 GB; bounded, it is the input and a couple of line-sized buffers
    assertTrue(before < 0 || used < 64L << 20, "allocated " + used);
  }

  @Test
  void aDefinelongBodyIsBoundedAsItIsReadAndAsItIsExpanded() {
    String line = "y".repeat(1_000);
    String longBody = (line + "\n").repeat(70);
    // decision 1369 S2: the limit is on what a call produces, not on the template; an unused long body is accepted
    assertEquals(List.of("A"), texts(run("!definelong L()\n" + longBody + "!enddefinelong\nA")));
    assertTrue(error(run("!definelong L()\n" + longBody + "!enddefinelong\nL()")).contains("expands to more than 65536"));
    String body = ("a " + "a ".repeat(400) + "\n").repeat(40);
    long before = allocated();
    PreprocessResult r = run("!definelong G(a)\n" + body + "!enddefinelong\nG(" + "z".repeat(20_000) + ")");
    long used = allocated() - before;
    assertTrue(error(r).contains("expands to more than 65536"), error(r));
    assertTrue(before < 0 || used < 64L << 20, "allocated " + used);
  }

  /** Decision 1369 S2: the result of a substitution is bounded, not its template against the room left up front. */
  @Test
  void aTemplateLongerThanTheRoomLeftExpandsWhenItsResultFits() {
    String prefix = "y".repeat(65_530) + " ";
    PreprocessResult r = run("!define F(parameter) parameter\n" + prefix + "F(x)");
    assertEquals(List.of(prefix + "x"), texts(r), error(r));
    // the same call with a result over the limit is refused
    assertTrue(error(run("!define F(parameter) parameter\n" + prefix + "F(xxxxxx)")).contains("expands to more than 65536"));
    // a !definelong template over the limit whose parameter shrinks it below the limit
    String p = "pppppppppp";
    String body = ((p + " ").repeat(90).strip() + "\n").repeat(70);
    assertTrue(body.length() > 65_536);
    PreprocessResult d = run("!definelong S(" + p + ")\n" + body + "!enddefinelong\nS(x)");
    List<String> lines = texts(d);
    assertEquals(70, lines.size(), error(d));
    assertEquals(("x ").repeat(90).strip(), lines.get(0));
  }

  @Test
  void aFunctionLikeDefineInsideTheLimitStillExpands() {
    assertEquals(List.of("rectangle \"ab\" as ab"), texts(run("!define R(n) rectangle \"n\" as n\nR(ab)")));
    String arg = "q".repeat(20_000);
    assertEquals(List.of(arg + " " + arg + " " + arg), texts(run("!define T(a) a a a\nT(" + arg + ")")));
  }

  /**
   * Decision 1374 F10: a literal word of a called {@code !definelong} body longer than the line limit is refused before
   * it is copied: neither the parameter lookup nor the result takes a copy of it. The extra allocation of the call
   * (against the same source calling a short macro instead) stays far below the 1.8 MB two copies of the 900,000
   * characters took.
   */
  @Test
  void aLongLiteralWordIsRefusedBeforeItIsCopied() {
    Limits lim = Limits.defaults().withMaxSourceChars(4 << 20);
    String head = "!define H(a) a\n!definelong G(a)\nx " + "q".repeat(900_000) + " a\n!enddefinelong\n";
    long called = 0;
    long other = 0;
    for (int rep = 0; rep < 3; rep++) {
      long before = allocated();
      PreprocessResult r = run(head + "G(1)", lim);
      called = allocated() - before;
      assertTrue(error(r).contains("expands to more than 65536"), error(r));
      before = allocated();
      PreprocessResult o = run(head + "H(1)", lim);
      other = allocated() - before;
      assertEquals("(no error)", error(o));
    }
    org.junit.jupiter.api.Assumptions.assumeTrue(allocated() >= 0, "no allocation counter");
    assertTrue(called - other < 512L << 10, "the call allocated " + (called - other) + " bytes more");
  }
}
