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
package org.hl7.fhir.uml.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.api.Test;

/** Final-review fixes on the activity family (decision 1390). */
class ReviewFixes1390Test {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static String svg(String body) {
    RenderResult r = R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("a.puml"));
    assertFalse(r.hasErrors(), r.issues().toString());
    return r.images().get(0).svg();
  }

  /** The stroke styles of every edge line, in drawing order. */
  private static List<String> strokes(String svg) {
    List<String> out = new ArrayList<>();
    Matcher m = Pattern.compile("<line [^>]*style=\"([^\"]*)\"").matcher(svg);
    while (m.find()) {
      out.add(m.group(1));
    }
    return out;
  }

  private static ActivityDiagram parse(String body, Limits limits) {
    List<SourceLine> lines = new ArrayList<>();
    int n = 1;
    for (String l : body.split("\n", -1)) {
      lines.add(new SourceLine(l, "a.puml", n++));
    }
    return ActivityParser.parse(lines, "a.puml", Map.of(), limits).diagram().orElse(null);
  }

  // F1: an arrow before a label styles the next drawable edge, as in the structured layout

  @Test
  void anArrowStyleCrossesALabel() {
    for (String arrow : new String[] {"-[#red]->", "-[#blue,dashed]->", "-[bold]->", "-[#green,dotted]->"}) {
      String plain = svg(":A;\n" + arrow + "\n:B;");
      String one = svg(":A;\n" + arrow + "\nlabel next\n:B;");
      String two = svg(":A;\n" + arrow + "\nlabel a\nlabel b\n:B;");
      assertEquals(strokes(plain), strokes(one), arrow);
      assertEquals(strokes(plain), strokes(two), arrow);
      assertFalse(strokes(plain).get(0).contains("#181818;stroke-width:1;\""), arrow);
    }
    assertTrue(strokes(svg(":A;\n-[#red]->\nlabel next\n:B;")).get(0).startsWith("stroke:#F00;"));
    assertTrue(strokes(svg(":A;\n-[#blue,dashed]->\nlabel a\nlabel b\n:B;")).get(0).contains("dasharray"));
    assertTrue(strokes(svg(":A;\n-[bold]->\nlabel next\n:B;")).get(0).contains("stroke-width:2"));
  }

  @Test
  void anArrowStyleCrossesALabelThatOpensABranch() {
    String plain = svg("start\nif (c?) then (y)\n-[#red]->\n:A;\nelse (n)\n:B;\nendif\nstop");
    String labelled = svg("start\nif (c?) then (y)\n-[#red]->\nlabel L\n:A;\nelse (n)\n:B;\nendif\nstop");
    String after = svg("start\nif (c?) then (y)\nlabel L\n-[#red]->\n:A;\nelse (n)\n:B;\nendif\nstop");
    assertEquals(new TreeSet<>(strokes(plain)), new TreeSet<>(strokes(labelled)));
    assertEquals(new TreeSet<>(strokes(plain)), new TreeSet<>(strokes(after)));
    assertTrue(strokes(labelled).stream().anyMatch(s -> s.startsWith("stroke:#F00;")), labelled);
  }

  @Test
  void aLabelledArrowBeforeALabelKeepsItsText() {
    String s = svg(":A;\n-> go on;\nlabel next\n:B;");
    assertTrue(s.contains(">go on<"), s);
  }

  @Test
  void aHiddenArrowCrossesALabelIntoDetach() {
    String plain = svg("start\n:A;\n-[hidden]->\ndetach\n:B;\nstop");
    String labelled = svg("start\n:A;\n-[hidden]->\nlabel L\ndetach\n:B;\nstop");
    assertEquals(strokes(plain), strokes(labelled));
  }

  // F2: the placement model checks its deadline before it returns an image

  /** A measurer that takes {@code ms} on every width of a text holding {@code slowOn}. */
  private static org.hl7.fhir.uml.text.TextMeasurer slowOn(String slowOn, long ms) {
    org.hl7.fhir.uml.text.TextMeasurer jdk = new org.hl7.fhir.uml.text.JdkTextMeasurer();
    return new org.hl7.fhir.uml.text.TextMeasurer() {
      @Override
      public double width(String text, org.hl7.fhir.uml.text.FontSpec font) {
        if (text.contains(slowOn)) {
          try {
            Thread.sleep(ms);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
        }
        return jdk.width(text, font);
      }

      @Override
      public double lineHeight(org.hl7.fhir.uml.text.FontSpec font) {
        return jdk.lineHeight(font);
      }

      @Override
      public double ascent(org.hl7.fhir.uml.text.FontSpec font) {
        return jdk.ascent(font);
      }
    };
  }

  private static ActivityRenderer.Result renderWith(String src, Limits lim, org.hl7.fhir.uml.text.TextMeasurer m) {
    org.hl7.fhir.uml.source.BlockSplitter.Result split = org.hl7.fhir.uml.source.BlockSplitter.split("s.puml", src, lim);
    org.hl7.fhir.uml.preproc.PreprocessResult pre = new org.hl7.fhir.uml.preproc.Preprocessor("s.puml",
        org.hl7.fhir.uml.IncludeResolver.none(), lim).preprocess(split.blocks().get(0));
    return ActivityRenderer.render(pre, lim, m);
  }

  @Test
  void anEdgelessPlacedDiagramChecksItsDeadlineBeforeReturning() {
    String body = ":A;\nnote right: slow note";
    assertNull(ActivityPlacementTest.gap(body), "the model places this diagram");
    Limits lim = Limits.defaults().withLayoutBudget(java.time.Duration.ofMillis(80));
    ActivityRenderer.Result r = renderWith("@startuml\n" + body + "\n@enduml\n", lim, slowOn("slow note", 150));
    assertTrue(r.timedOut(), "an image came back after the deadline: " + r.issues());
    assertTrue(r.pages().isEmpty());
    // the same diagram with a fast measurer draws
    ActivityRenderer.Result ok = renderWith("@startuml\n" + body + "\n@enduml\n", lim, slowOn("slow note", 0));
    assertFalse(ok.timedOut(), ok.issues().toString());
    assertEquals(1, ok.pages().size());
  }

  @Test
  void theStructuredLayoutChecksItsDeadlineBeforeReturning() {
    // a while loop keeps the diagram on the structured layout
    String body = "while (c?)\n:A;\nnote right: slow note\nendwhile";
    assertTrue(ActivityPlacementTest.gap(body) != null, "the structured layout draws this diagram");
    Limits lim = Limits.defaults().withLayoutBudget(java.time.Duration.ofMillis(80));
    ActivityRenderer.Result r = renderWith("@startuml\n" + body + "\n@enduml\n", lim, slowOn("slow note", 150));
    assertTrue(r.timedOut(), "an image came back after the deadline: " + r.issues());
  }

  // F3: the activity parser enforces maxNestingDepth on every frame kind and counts every element

  private static String parseError(String body, Limits limits) {
    List<SourceLine> lines = new ArrayList<>();
    int n = 1;
    for (String l : body.split("\n", -1)) {
      lines.add(new SourceLine(l, "a.puml", n++));
    }
    ActivityParser.Result r = ActivityParser.parse(lines, "a.puml", Map.of(), limits);
    return r.outcome() == ActivityParser.Outcome.ERROR ? r.issues().toString() : null;
  }

  private static final String[][] FRAMES = {
      {"if (c?) then (y)", "endif"},
      {"switch (s)\ncase (a)", "endswitch"},
      {"while (c?)", "endwhile"},
      {"repeat", "repeat while (c?)"},
      {"repeat :R;", "repeat while (c?)"},
      {"fork", "end fork"},
      {"split", "end split"},
      {"partition P {", "}"},
      {"group G", "end group"},
      {"package K {", "}"},
      {"rectangle Q {", "}"},
      {"card C {", "}"},
  };

  @Test
  void everyFrameKindCountsTowardsTheNestingDepth() {
    Limits one = Limits.defaults().withMaxNestingDepth(1);
    for (String[] outer : FRAMES) {
      String flat = "start\n" + outer[0] + "\n:A;\n" + outer[1] + "\nstop";
      assertNull(parseError(flat, one), flat);
      for (String[] inner : FRAMES) {
        String nested = "start\n" + outer[0] + "\n" + inner[0] + "\n:A;\n" + inner[1] + "\n" + outer[1] + "\nstop";
        String err = parseError(nested, one);
        assertTrue(err != null && err.contains("nested too deeply (more than 1 levels)"), nested + "\n" + err);
        // left open at the end of the source as well
        String open = "start\n" + outer[0] + "\n" + inner[0] + "\n:A;";
        err = parseError(open, one);
        assertTrue(err != null && err.contains("nested too deeply"), open + "\n" + err);
      }
    }
    // the default depth (100) still takes 100 levels and refuses 101
    String ok = "start\n" + "if (c) then (y)\n".repeat(100) + ":a;\n" + "endif\n".repeat(100) + "stop";
    assertNull(parseError(ok, Limits.defaults()));
    String deep = "start\n" + "if (c) then (y)\n".repeat(101) + ":a;\n" + "endif\n".repeat(101) + "stop";
    assertTrue(parseError(deep, Limits.defaults()).contains("nested too deeply (more than 100 levels)"));
  }

  @Test
  void deepActivityInputIsRefusedCleanlyAndQuickly() {
    for (String deep : new String[] {
        "start\n" + "if (c) then (y)\n".repeat(20_000) + ":a;\n" + "endif\n".repeat(20_000) + "stop",
        "start\n" + "while (c)\nfork\n".repeat(10_000),
        "start\n" + "partition p {\n".repeat(20_000),
        "start\n" + "repeat\nsplit\n".repeat(10_000)}) {
      long t0 = System.nanoTime();
      RenderResult r = R.render(RenderRequest.of("@startuml\n" + deep + "\n@enduml\n").sourceName("a.puml"));
      long ms = (System.nanoTime() - t0) / 1_000_000;
      assertTrue(r.hasErrors() && r.images().isEmpty(), r.issues().toString());
      assertTrue(r.issues().toString().contains("nested too deeply"), r.issues().toString());
      assertTrue(ms < 5_000, ms + " ms");
    }
  }

  @Test
  void everyClosedFrameCountsAsAnElement() {
    // start is one element, so a limit of 2 takes start and one closed frame, not two
    Limits two = Limits.defaults().withMaxElements(2);
    String[] twos = {
        "partition P {\n}\npartition Q {\n}",
        "partition P {\n}\npartition Q {",
        "group G\nend group\ngroup H\nend group",
        "if (c?) then\nendif\nif (d?) then\nendif",
        "if (c?) then\nendif\nif (d?) then",
        "while (c?)\nendwhile\nwhile (d?)\nendwhile",
        "repeat\nrepeat while (c?)\nrepeat\nrepeat while (d?)",
        "fork\nend fork\nfork\nend fork",
        "split\nend split\nsplit",
        "switch (s)\ncase (a)\nendswitch\nswitch (t)\ncase (b)\nendswitch",
        "repeat :R;\nrepeat while (c?)",
        "while (c?)\nbackward :B;\nendwhile"};
    for (String t : twos) {
      String src = "start\n" + t;
      String err = parseError(src, two);
      assertTrue(err != null && err.contains("Too many elements in the diagram (limit 2)"), src + "\n" + err);
      assertNull(parseError(src, Limits.defaults().withMaxElements(4)), src);
    }
    assertNull(parseError("start\npartition P {\n}", two));
  }
}
