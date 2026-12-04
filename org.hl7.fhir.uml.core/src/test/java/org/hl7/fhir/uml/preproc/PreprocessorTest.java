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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.SourceBlock;
import org.junit.jupiter.api.Test;

class PreprocessorTest {

  private static final String FILE = "d.puml";

  /** A resolver over an in-memory map of name to text; names starting with "/outside" are refused. */
  private static IncludeResolver files(Map<String, String> m) {
    return (from, target) -> {
      if (target.startsWith("/outside")) {
        return IncludeResolver.Result.refused("it is not in an image source folder");
      }
      String t = m.get(target);
      return t == null ? IncludeResolver.Result.notFound() : IncludeResolver.Result.found(target, t);
    };
  }

  private static PreprocessResult run(String body, IncludeResolver resolver, Limits limits) {
    BlockSplitter.Result s = BlockSplitter.split(FILE, "@startuml\n" + body + "\n@enduml", limits);
    SourceBlock b = s.blocks().get(0);
    return new Preprocessor(FILE, resolver, limits).preprocess(b);
  }

  private static PreprocessResult run(String body) {
    return run(body, IncludeResolver.none(), Limits.defaults());
  }

  private static List<String> texts(PreprocessResult r) {
    return r.lines().stream().map(l -> l.text()).toList();
  }

  private static String firstError(PreprocessResult r) {
    return r.issues().stream().filter(Issue::isError).map(Issue::message).findFirst().orElse(null);
  }

  @Test
  void plainTextPassesThroughWithOrigins() {
    PreprocessResult r = run("a -> b\n\n  indented  ");
    assertEquals(List.of("a -> b", "", "  indented  "), texts(r));
    assertEquals(4, r.lines().get(2).line());
    assertFalse(r.hasErrors());
  }

  @Test
  void commentsDoNotTouchApostrophesInsideText() {
    PreprocessResult r = run("A -> B : it's fine\n  ' indented comment\nnote: '1\n//'x'//");
    assertEquals(List.of("A -> B : it's fine", "note: '1", "//'x'//"), texts(r));
  }

  @Test
  void blockCommentSpanningLinesAndUnclosedOnes() {
    assertEquals(List.of("x"), texts(run("/' a\nb\nc '/\nx")));
    assertEquals(List.of("x1"), texts(run("x1\n/' never closed\ny")));
  }

  @Test
  void urlIncludesAreRefusedInEveryForm() {
    for (String d : List.of("!include https://example.org/a.puml", "!include \"http://example.org/a.puml\"",
        "!includeurl https://example.org/a.puml", "!includeurl a.puml", "!include_many ftp://x/y")) {
      PreprocessResult r = run(d);
      assertTrue(r.hasErrors(), d);
      assertEquals(2, r.issues().get(0).line(), d);
    }
  }

  @Test
  void aUrlIncludeNeverReachesTheResolver() {
    boolean[] asked = { false };
    IncludeResolver spy = (from, target) -> {
      asked[0] = true;
      return IncludeResolver.Result.notFound();
    };
    run("!include https://example.org/a.puml", spy, Limits.defaults());
    assertFalse(asked[0]);
  }

  @Test
  void unsupportedStandardLibraryIncludeIsAnErrorNamingTheLibrary() {
    assertEquals("Cannot include <material/key>: standard library \"material\" is not supported yet",
        firstError(run("!include <material/key>")));
    assertEquals("Cannot include <C4/C4_Container>: standard library \"C4\" is not supported",
        firstError(run("!include <C4/C4_Container>")));
  }

  /** The oracle has the C4 library, so what it reports after a C4 include is the later error (decision 1332). */
  @Test
  void unsupportedLibraryErrorComesAfterLaterPreprocessorErrors() {
    PreprocessResult r = run("!include <C4/C4_Container>\n!include https://example.org/a.puml");
    assertEquals(2, r.issues().size());
    assertEquals(3, r.issues().get(0).line());
    assertEquals(2, r.issues().get(1).line());
    PreprocessResult only = run("!include <C4/C4_Container>\n!include <C4/C4_Context>\na");
    assertEquals(1, only.issues().size());
    assertEquals(2, only.issues().get(0).line());
    assertEquals("Cannot include <C4/C4_Container>: standard library \"C4\" is not supported",
        firstError(only));
    // an unknown library is an error where it is written
    PreprocessResult unknown = run("!include <nope/x>\n!include https://example.org/a.puml");
    assertEquals(2, unknown.issues().get(0).line());
  }

  @Test
  void missingAndRefusedFiles() {
    IncludeResolver res = files(Map.of());
    assertEquals("Cannot include nope.iuml: no such file", firstError(run("!include nope.iuml", res, Limits.defaults())));
    assertEquals("Cannot include /outside/x.iuml: it is not in an image source folder",
        firstError(run("!include /outside/x.iuml", res, Limits.defaults())));
    assertEquals("Cannot include nope.iuml: no such file",
        firstError(run("!include nope.iuml")));
  }

  @Test
  void aResolverThatThrowsIsAnIssueNotAnException() {
    IncludeResolver bad = (from, target) -> {
      throw new IllegalStateException("boom");
    };
    PreprocessResult r = run("!include a.iuml", bad, Limits.defaults());
    assertTrue(r.hasErrors());
    PreprocessResult n = run("!include a.iuml", (f, t) -> null, Limits.defaults());
    assertTrue(n.hasErrors());
  }

  @Test
  void includedFilesSeeAndChangeTheDefinitions() {
    Map<String, String> m = new HashMap<>();
    m.put("lib.iuml", "!define LIB yes\nuse BASE");
    PreprocessResult r = run("!define BASE b\n!include lib.iuml\nLIB", files(m), Limits.defaults());
    assertEquals(List.of("use b", "yes"), texts(r));
  }

  @Test
  void includeTargetsAreSubstitutedFirst() {
    Map<String, String> m = Map.of("dir/x.iuml", "line");
    PreprocessResult r = run("!define D dir\n!$f = \"x.iuml\"\n!include D/$f", files(m), Limits.defaults());
    assertEquals(List.of("line"), texts(r));
  }

  @Test
  void depthLimitIsConfigurable() {
    Map<String, String> m = Map.of("a.iuml", "!include b.iuml", "b.iuml", "deep");
    assertEquals(List.of("deep"), texts(run("!include a.iuml", files(m), Limits.defaults().withMaxIncludeDepth(2))));
    assertTrue(run("!include a.iuml", files(m), Limits.defaults().withMaxIncludeDepth(1)).hasErrors());
  }

  @Test
  void onceOnlyMemoryIsSharedByTheBlocksOfOneSource() {
    Map<String, String> m = Map.of("s.iuml", "style");
    BlockSplitter.Result s = BlockSplitter.split(FILE,
        "@startuml\n!include s.iuml\n@enduml\n@startuml\n!include s.iuml\n@enduml", Limits.defaults());
    Preprocessor p = new Preprocessor(FILE, files(m), Limits.defaults());
    assertEquals(List.of("style"), texts(p.preprocess(s.blocks().get(0))));
    assertEquals(List.of(), texts(p.preprocess(s.blocks().get(1))));
  }

  @Test
  void definesStartFreshInEveryBlock() {
    BlockSplitter.Result s = BlockSplitter.split(FILE, "@startuml\n!define X 1\nX\n@enduml\n@startuml\nX\n@enduml",
        Limits.defaults());
    Preprocessor p = new Preprocessor(FILE, null, null);
    assertEquals(List.of("1"), texts(p.preprocess(s.blocks().get(0))));
    assertEquals(List.of("X"), texts(p.preprocess(s.blocks().get(1))));
  }

  @Test
  void conditionals() {
    String body = "!define A 1\n!ifdef A\nyes\n!else\nno\n!endif\n!ifndef A\nno2\n!else\nyes2\n!endif\n"
        + "!ifdef B\n!ifdef A\nnever\n!endif\n!endif\n!$v = 1\n!ifdef $v\nvar\n!endif";
    assertEquals(List.of("yes", "yes2", "var"), texts(run(body)));
    assertTrue(run("!ifdef A\nx").hasErrors());
    assertTrue(run("!endif").hasErrors());
    assertTrue(run("!else").hasErrors());
  }

  @Test
  void unsupportedStatementsAreErrorsWithTheirLine() {
    for (String d : List.of("!function $f()", "!procedure $p()", "!assert 1 == 2", "!while true", "!import x",
        "!define M(a) a", "!unknown", "!")) {
      PreprocessResult r = run("a\n" + d);
      assertTrue(r.hasErrors(), d);
      assertEquals(3, r.issues().get(0).line(), d);
    }
  }

  @Test
  void themeLinesArePassedOnAndPragmasCollected() {
    PreprocessResult r = run("!theme plain\n!THEME x from ./themes\n!pragma TEOZ true\n!pragma layout smetana");
    assertEquals(List.of("!theme plain", "!THEME x from ./themes"), texts(r));
    assertEquals(Map.of("teoz", "true", "layout", "smetana"), r.pragmas());
    assertTrue(r.issues().isEmpty());
  }

  @Test
  void includesubTakesTheNamedPart() {
    Map<String, String> m = Map.of("l.iuml", "x\n!startsub A\nin a\n!endsub\n!startsub B\nin b\n!endsub");
    assertEquals(List.of("in b"), texts(run("!includesub l.iuml!B", files(m), Limits.defaults())));
    assertTrue(run("!includesub l.iuml!C", files(m), Limits.defaults()).hasErrors());
    assertTrue(run("!include l.iuml!B", files(m), Limits.defaults()).hasErrors());
  }

  @Test
  void aBackslashContinuesADirective() {
    assertEquals(List.of("v = a b"), texts(run("!define V a \\\n  b\nv = V")));
  }

  @Test
  void blowUpIsBounded() {
    PreprocessResult r = run("!define A AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA\n"
        + "!define B A A A A A A A A A A\n!define C B B B B B B B B B B\n!define D C C C C C C C C C C\n"
        + "!define E D D D D D D D D D D\nE");
    assertTrue(r.hasErrors());
  }

  @Test
  void expandedLineLimit() {
    Limits small = Limits.defaults().withMaxExpandedLines(3);
    assertFalse(run("a\nb\nc", IncludeResolver.none(), small).hasErrors());
    assertTrue(run("a\nb\nc\nd", IncludeResolver.none(), small).hasErrors());
  }

  @Test
  void largeIncludedFileIsRefused() {
    Map<String, String> m = Map.of("big.iuml", "x".repeat(50));
    assertTrue(run("!include big.iuml", files(m), Limits.defaults().withMaxSourceChars(40)).hasErrors());
  }

  @Test
  void garbageNeverThrows() {
    String[] bits = { "!", "!$", "!$x", "!$x =", "!define", "!definelong", "!definelong A", "/'", "'/", "!ifdef",
        "!include", "!include \"", "!includesub", "!includesub !", "!pragma", "$", "$$", "!undef", "\\", "!define A(",
        "!enddefinelong", "!endif", "@startuml", "!theme", "!include_many <", "!$a = $a $a" };
    java.util.Random rnd = new java.util.Random(42);
    for (int i = 0; i < 500; i++) {
      StringBuilder sb = new StringBuilder();
      for (int k = 0; k < 6; k++) {
        sb.append(bits[rnd.nextInt(bits.length)]).append(rnd.nextBoolean() ? " " : "").append(bits[rnd.nextInt(bits.length)])
            .append('\n');
      }
      run(sb.toString(), files(Map.of("x", "!include x")), Limits.defaults());
    }
  }
}
