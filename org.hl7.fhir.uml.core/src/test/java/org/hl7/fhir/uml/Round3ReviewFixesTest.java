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

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.junit.jupiter.api.Test;

/** Round 3 review fixes (decision 1337): resource bounds of the preprocessor and a few parser and layout slips. */
class Round3ReviewFixesTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static RenderResult render(String body) {
    return R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("r3.puml"));
  }

  private static PreprocessResult pre(String body, IncludeResolver resolver, Limits limits) {
    BlockSplitter.Result s = BlockSplitter.split("r3.puml", "@startuml\n" + body + "\n@enduml", limits);
    return new Preprocessor("r3.puml", resolver, limits).preprocess(s.blocks().get(0));
  }

  private static String firstError(PreprocessResult r) {
    return r.issues().stream().filter(Issue::isError).map(Issue::message).findFirst().orElse("(no error)");
  }

  @Test
  void includedTextIsMeteredBeforeItIsSplitAndSearched() {
    // 32 files of one 256 KiB comment each: skipped line by line they cost one step each, but they are text the
    // preprocessor has to read, so the shared step budget ends the run in the first include
    String comment = "'" + "x".repeat(256 * 1024 - 1);
    Map<String, String> files = new HashMap<>();
    StringBuilder body = new StringBuilder();
    for (int i = 0; i < 32; i++) {
      files.put("f" + i + ".iuml", comment);
      body.append("!include f").append(i).append(".iuml\n");
    }
    IncludeResolver resolver = (from, target) -> files.containsKey(target)
        ? IncludeResolver.Result.found(target, files.get(target))
        : IncludeResolver.Result.notFound();
    Limits limits = Limits.defaults().withMaxMacroSteps(100).withMaxSourceChars(1 << 20);
    PreprocessResult r = pre(body.toString(), resolver, limits);
    assertTrue(firstError(r).startsWith("The macros ran for more than 100 steps"), firstError(r));
    assertEquals(1, r.issues().stream().filter(Issue::isError).count());
  }

  @Test
  void aStatementJoinedFromContinuationLinesStaysInsideTheLimit() {
    String chunk = "x".repeat(30_000) + "\\";
    String src = "!define A " + chunk + "\n" + (chunk + "\n").repeat(8);
    PreprocessResult r = pre(src, IncludeResolver.none(), Limits.defaults());
    assertTrue(firstError(r).startsWith("The statement is longer than"), firstError(r));
  }

  @Test
  void aSpentTimeBudgetReportsAtTheOpeningLineBeforeTheFirstMacro() {
    Limits tiny = Limits.defaults().withLayoutBudget(Duration.ofNanos(1));
    PreprocessResult r = pre("!procedure P()\nrectangle X\n!endprocedure\nP()", IncludeResolver.none(), tiny);
    assertEquals(List.of(Issue.error("r3.puml", 1, "The layout time budget was exceeded")), r.issues());
    // This short text line finishes without reaching a preprocessing poll.
    assertFalse(pre("rectangle X", IncludeResolver.none(), tiny).hasErrors());
  }

  @Test
  void anUnselectedOperandDoesNoArithmetic() {
    PreprocessResult r = pre("!if 1 == 1 || 999999999999999999 + 999999999999999999 > 0\nrectangle X\n!endif",
        IncludeResolver.none(), Limits.defaults());
    assertFalse(r.hasErrors(), firstError(r));
    assertEquals(List.of("rectangle X"), r.lines().stream().map(l -> l.text()).toList());
    // selected, the same operand overflows
    PreprocessResult over = pre("!if 1 == 0 || 999999999999999999 + 999999999999999999 > 0\nrectangle X\n!endif",
        IncludeResolver.none(), Limits.defaults());
    assertTrue(over.hasErrors());
  }

  @Test
  void aBalancedNestedUseCaseNameIsOneToken() {
    RenderResult r = render("(A (b) c) --> (D)");
    assertFalse(r.hasErrors(), r.issues().toString());
    assertTrue(r.images().get(0).svg().contains("A (b) c"), r.images().get(0).svg());
  }

  @Test
  void theKindDecidesTheBlockDiagnosticNotTheBody() {
    for (String body : List.of("A -> B", "!bogus statement", "!include missing.iuml")) {
      RenderResult r = R.render(RenderRequest.of("@startfoo\n" + body + "\n@endfoo\n").sourceName("k.puml"));
      List<Issue> errors = r.issues().stream().filter(Issue::isError).toList();
      assertEquals(1, errors.size(), body + ": " + errors);
      assertEquals(0, errors.get(0).line(), body);
    }
  }

  @Test
  void aTinyFontDoesNotBreakTabs() {
    RenderResult r = render("skinparam sequenceArrowFontSize 0.00001\nA -> B : a\\tb");
    assertFalse(r.hasErrors(), r.issues().toString());
    String svg = r.images().get(0).svg();
    assertFalse(svg.contains("NaN") || svg.contains("Infinity"), svg);
    Matcher vb = Pattern.compile("viewBox=\"0 0 ([0-9.]+) ([0-9.]+)\"").matcher(svg);
    assertTrue(vb.find(), svg);
    assertTrue(Double.parseDouble(vb.group(1)) > 50, vb.group());
  }

  @Test
  void aClassBodyOfManyBlankRowsIsDrawnInLinearTime() {
    StringBuilder sb = new StringBuilder("class A {\n");
    sb.append("\n".repeat(15_000)).append("x : int\n}\n");
    long t0 = System.nanoTime();
    RenderResult r = render(sb.toString());
    assertFalse(r.hasErrors(), r.issues().toString());
    assertTrue(Duration.ofNanos(System.nanoTime() - t0).toSeconds() < 20);
  }

  @Test
  void aFlatEdgeWithALabelAndANoteStaysOnTheCanvas() {
    for (String kind : List.of("class", "component")) {
      RenderResult r = render(kind + " A\n" + kind + " B\nA - B : very long edge label\nnote on link : short");
      assertFalse(r.hasErrors(), r.issues().toString());
      String svg = r.images().get(0).svg();
      assertFalse(Pattern.compile("(?:y|x)=\"-").matcher(svg).find(), kind + ": " + svg);
      assertFalse(Pattern.compile("[ML,] ?-[0-9]").matcher(svg).find(), kind + ": " + svg);
    }
  }
}
