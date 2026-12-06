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

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.hl7.fhir.uml.style.Color;
import org.hl7.fhir.uml.style.Fill;
import org.hl7.fhir.uml.style.Themes;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.RichText;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class LongParseLines1430Test {
  private static final String PACKAGE = "org.hl7.fhir.uml.";
  private static final String SOURCE_NAME = "long-lines.puml";
  private static final Pattern PATTERN_WORD = Pattern.compile("(?<![\\\\\\w-])!?[a-z][a-z-]{2,}(?![\\w-])");
  private static final Pattern GUARD = Pattern.compile(
      "(?:\\.startsWith|\\.equalsIgnoreCase|\\.equals)\\(\\s*\"([!a-z][a-z -]{1,35})");
  private static final Pattern SWITCH = Pattern.compile("\\bcase\\s+((?:\"[!a-z][a-z -]*\"\\s*,?\\s*)++)(?:->|:)");
  private static final Pattern QUOTED = Pattern.compile("\"([^\"]+)\"");
  private static final Pattern INLINE_PATTERN = Pattern.compile(
      "(?:\\.compile\\(|Regex\\.matches\\([^,\\n]+,)\\s*\"((?:[^\"\\\\]++|\\\\.)*+)\"");
  private static final String[] FILLS = {" ", "-", ":", "#", "*", "="};
  private static final String[] EXTRA_FILLS = {
      "a", "[", "<", "(", ".", "|", "\t", "....", ") then (", ") is (", "*->", "<font =", "<b ", "<b>", "[["
  };
  private static final char[] TERMINATORS = {'\u0085', '\u2028', '\u2029', '\r'};
  private static final UmlRenderer RENDERER = UmlRenderer.builder().build();

  private record Family(String name, String kind, String before, String after, List<String> parsers, List<String> probes) {
    Family(String name, String kind, String before, String after, String parser, String... probes) {
      this(name, kind, before, after, List.of(parser), List.of(probes));
    }

    String source(String statement) {
      return "@start" + kind + "\n" + before + statement + "\n" + after + "\n@end" + kind + "\n";
    }
  }

  @TestFactory
  Stream<DynamicTest> defaultLimitsHandleLongLinesInEveryFamily() {
    return Stream.of(
        new Family("sequence", "uml", "!pragma teoz true\nparticipant A\nA -> B\n", "",
            "sequence.SequenceParser", "{x}", "note over A :", "A -", "end group", "group#red"),
        new Family("class", "uml", "class A\nclass B\nclass C\n", "",
            "graph.clazz.ClassParser", "(A, B) .. C :", "note top of A", "A -", "class A <<("),
        new Family("class members", "uml", "class A {\n", "}", "graph.clazz.ClassParser", "--x", "==x", "x :"),
        new Family("object", "uml", "object A\nobject B\n", "",
            "graph.object.ObjectParser", "A *-", "url of A is [[", "object A <<("),
        new Family("object members", "uml", "object A {\n", "}", "graph.object.ObjectParser", "--x", "==x"),
        new Family("map body", "uml", "object Target\nmap A {\n", "}", "graph.object.ObjectParser", "key *->"),
        new Family("state", "uml", "state A\n[*] --> A\n", "", "graph.state.StateParser", "A :", "note top of A"),
        new Family("component", "uml", "component A\ncomponent B\nA --> B\n", "",
            "graph.description.DescriptionParser", "note left of A", "note on link", "A -->"),
        new Family("use case", "uml", "actor A\nusecase B\nA --> B\n", "",
            "graph.description.DescriptionParser", "note left of B", "url of B is [["),
        new Family("deployment", "uml", "node A\nartifact B\nA --> B\n", "",
            "graph.description.DescriptionParser", "note left of A", "note on link"),
        new Family("activity", "uml", "start\n", "stop",
            "activity.ActivityParser", "if (a) then", "repeat while", "else if", "|", "-", "note left"),
        new Family("quoted activity", "uml", "\"A\" --> \"B\"\n", "",
            "activity.LegacyActivity", "\"A\" "),
        new Family("legacy activity", "uml", "(*) --> \"A\"\n", "",
            "graph.oldactivity.OldActivityParser", "(*) ", "note left of A"),
        new Family("mindmap", "mindmap", "* root\n", "", "tree.TreeParser", "** child", "left side"),
        new Family("wbs", "wbs", "* root\n", "", "tree.TreeParser", "** child"),
        new Family("JSON", "json", "{}\n", "", "data.DataBlock", "#highlight", "# highlight"),
        new Family("YAML", "yaml", "a: b\n", "", "data.DataBlock", "#highlight", "# highlight", "x:"),
        new Family("salt", "salt", "{\n", "}", "UmlRenderer", "{", "[", "salt"),
        new Family("common commands", "mindmap", "* root\n", "", "model.CommonCommandParser", "left header", "title :"),
        new Family("skinparams", "mindmap", "* root\n", "", "style.SkinparamReader", "skinparam", "skinparam A<<"),
        new Family("style blocks", "uml", "class A\n<style>\n", "</style>", "style.StyleBlockReader", "root {", "fontSize"),
        new Family("themes", "uml", "class A\n", "", "style.Themes", "!theme plain from"),
        new Family("preprocessor", "uml", "class A\n", "", "preproc.Preprocessor", "$a =", "!define X", "!if"),
        new Family("Creole note", "uml", "class A\nnote top of A\n", "end note",
            "text.CreoleParser", "*", "#", "--x", "==x", "|", "<#"),
        new Family("Creole multi-line note", "uml", "class A\nnote top of A\n", "end note",
            "text.CreoleParser", "*"))
        .map(family -> DynamicTest.dynamicTest(family.name(), () -> check(family)));
  }

  private static void check(Family family) throws Exception {
    Set<String> statements = new LinkedHashSet<>(family.probes());
    boolean multiLine = family.name().equals("Creole multi-line note");
    if (!multiLine) {
      for (String parser : family.parsers()) {
        statements.addAll(keywords(parser));
      }
    }
    assertFalse(statements.isEmpty());
    try (var executor = new TestThread()) {
      executor.render(family, "short label", "warmup");
      int sample = family.name().length();
      for (String statement : statements) {
        for (int variant = 0; variant < FILLS.length; variant++) {
          boolean word = Character.isLetterOrDigit(statement.charAt(statement.length() - 1));
          String line = statement + (variant != 0 && word ? " " : "") + FILLS[variant].repeat(65_000)
              + TERMINATORS[variant % TERMINATORS.length] + "x";
          assertTrue(line.length() <= 65_536);
          String payload = multiLine ? (line + "\n").repeat(15) : line;
          executor.render(family, payload, statement + " with repeated " + (variant == 0 ? "blanks" : FILLS[variant]));
        }
        // Include each terminator with a blank run, keeping the punctuation matrix small.
        for (int i = 1; i < TERMINATORS.length; i++) {
          String line = statement + " ".repeat(65_000) + TERMINATORS[i] + "x";
          executor.render(family, line, statement + " with blanks before U+" + Integer.toHexString(TERMINATORS[i]));
        }
        // Cover the wider alphabet without multiplying every source-declared keyword by every probe.
        if (!multiLine) {
          String fill = EXTRA_FILLS[sample % EXTRA_FILLS.length];
          char end = TERMINATORS[sample++ % TERMINATORS.length];
          String line = statement + " " + fill.repeat(65_000 / fill.length()) + end + ">";
          executor.render(family, line, statement + " with sampled " + fill + " and a > tail");
        }
      }
    }
  }

  @Test
  void themeAndMapTargetsReachTheirSuffixScans() throws Exception {
    try (var worker = new TestThread()) {
      String path = "a".repeat(65_000);
      var theme = worker.quickly(() -> Themes.parse("!theme plain from " + path + "\u0085x"));
      assertEquals(new Themes.Ref("plain", path + "\u0085"), theme.orElseThrow());
      assertTrue(worker.quickly(() -> Themes.parse("!theme plain from " + path + "\u0085x\u2028y")).isEmpty());
      RenderResult themed = worker.renderBody("!theme plain from " + path + "\u0085x");
      assertTrue(themed.images().isEmpty());
      assertEquals(List.of(Issue.error(SOURCE_NAME, 2,
          "Theme 'plain' cannot be loaded from " + path + "\u0085")), themed.issues());
      String source = "@startuml\nobject Target\nmap A {\n" + "*->".repeat(21_000) + "\u0085x\n}\n@enduml\n";
      RenderResult map = worker.quickly(() -> RENDERER.render(RenderRequest.of(source)));
      assertTrue(map.issues().stream().anyMatch(issue -> issue.message().equals("Unknown map target: \u0085x")),
          () -> map.issues().toString());
    }
  }

  @Test
  void styleAndLinkScansAcceptLongLiteralRuns() throws Exception {
    try (var worker = new TestThread()) {
      String tags = "<b ".repeat(21_000) + "x";
      assertEquals(tags, worker.quickly(() -> CreoleParser.closeTags(tags)));
      assertEquals("<b>b</b>", CreoleParser.closeTags("<b>b"));
      assertRenderedMarker(worker.renderBody("class A {\n" + tags + "\\nclosing-marker\n}"));
      for (String literal : List.of("<font =" + "a".repeat(64_000) + ">", "[[".repeat(32_000))) {
        assertEquals(literal, worker.quickly(() -> CreoleParser.parseInline(literal).stream()
            .map(run -> run.text()).collect(java.util.stream.Collectors.joining())));
        assertRenderedMarker(worker.renderBody("class A\nnote left of A\n" + literal + " closing-marker\nend note"));
      }
    }
  }

  private static void assertRenderedMarker(RenderResult result) {
    assertEquals(List.of(), result.issues());
    assertEquals(1, result.images().size());
    assertTrue(result.images().get(0).svg().contains("closing-marker"));
  }

  @Test
  void historyEvidenceRequiresAnArrowAndOneLogicalLine() throws Exception {
    var run = Class.forName(PACKAGE + "graph.state.StateParser$Run");
    var evidence = run.getDeclaredMethod("hasHistoryArrow", String.class);
    evidence.setAccessible(true);
    try (var worker = new TestThread()) {
      String histories = "[H]".repeat(21_000);
      assertEquals(true, worker.quickly(() -> evidence.invoke(null, histories + " --> A")));
      assertEquals(false, worker.quickly(() -> evidence.invoke(null, histories + " \u0085--> A")));
      RenderResult result = worker.renderBody(("[H]".repeat(5_300) + "\u0085x\n").repeat(15) + "state A");
      assertTrue(result.images().isEmpty());
      assertEquals(List.of(Issue.error(SOURCE_NAME, 2, "Syntax Error?")), result.issues());
    }
  }

  @Test
  void longColourSeparatorsKeepTheValidGradientAndRejectInvalidColours() throws Exception {
    try (var worker = new TestThread()) {
      String slashes = "\\".repeat(65_000);
      assertTrue(worker.quickly(() -> Fill.parse("##" + slashes)).isEmpty());
      assertEquals(new Fill.Gradient(Color.rgb(255, 0, 0), Color.rgb(0, 0, 255), Fill.Direction.DIAGONAL_DOWN),
          worker.quickly(() -> Fill.parse("red " + slashes + " blue")).orElseThrow());
    }
  }

  @Test
  void longAutonumberFormatsAndActionStereotypeTailsRender() throws Exception {
    try (var worker = new TestThread()) {
      RenderResult number = worker.renderBody("autonumber \"<b>00</b>" + "<".repeat(64_000)
          + "\"\nAlice -> Bob : closing-marker");
      assertRenderedMarker(number);
      assertTrue(number.images().get(0).svg().contains("01&lt;&lt;"));
      assertRenderedMarker(worker.renderBody("start\n:closing-marker;" + "<<tag>>".repeat(9_000) + "\nstop"));
    }
  }

  @Test
  void escapedTableRowsFindACloserOnlyInTheSameLogicalLine() throws Exception {
    try (var worker = new TestThread()) {
      String prefixes = "|x\\n".repeat(16_000);
      var unfinished = worker.quickly(() -> CreoleParser.parse(prefixes + "tail"));
      assertEquals(16_001, unfinished.blocks().size());
      assertTrue(unfinished.blocks().stream().allMatch(RichText.Line.class::isInstance));
      var closed = worker.quickly(() -> CreoleParser.parse(prefixes + "tail|"));
      assertEquals(1, closed.blocks().size());
      assertTrue(closed.blocks().get(0) instanceof RichText.Table);
    }
  }

  private static Set<String> keywords(String parser) throws Exception {
    Set<String> result = new LinkedHashSet<>();
    Class<?> type = Class.forName(PACKAGE + parser);
    for (var field : type.getDeclaredFields()) {
      if (Modifier.isStatic(field.getModifiers()) && field.getType() == Pattern.class) {
        field.setAccessible(true);
        var words = PATTERN_WORD.matcher(((Pattern) field.get(null)).pattern());
        while (words.find()) {
          result.add(words.group());
        }
      }
    }
    // Non-regex dispatch lives next to the patterns. Read its literal switch labels and keyword guards too.
    Path source = Path.of("src/main/java", (PACKAGE + parser).replace('.', '/') + ".java");
    if (!Files.isRegularFile(source)) {
      source = Path.of("org.hl7.fhir.uml.core").resolve(source);
    }
    String code = Files.readString(source);
    GUARD.matcher(code).results().forEach(m -> result.add(m.group(1)));
    SWITCH.matcher(code).results().forEach(m ->
        QUOTED.matcher(m.group(1)).results().forEach(word -> result.add(word.group(1))));
    INLINE_PATTERN.matcher(code).results().forEach(m ->
        PATTERN_WORD.matcher(m.group(1).replace("\\\\", "\\")).results().forEach(word -> result.add(word.group())));
    return result;
  }

  private static final class TestThread implements AutoCloseable {
    private final java.util.concurrent.ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(null, task, "long-parse-check", 1 << 20);
      thread.setDaemon(true);
      return thread;
    });

    void render(Family family, String statement, String label) throws Exception {
      try {
        RenderResult result = quickly(() -> RENDERER.render(
            RenderRequest.of(family.source(statement)).builtInFontMetrics(true)));
        List<String> internal = new ArrayList<>();
        for (Issue issue : result.issues()) {
          if (issue.message().toLowerCase(Locale.ROOT).startsWith("internal error")) {
            internal.add(issue.message());
          }
        }
        assertTrue(internal.isEmpty(), () -> family.name() + " / " + label + ": " + internal);
      } catch (TimeoutException e) {
        throw new AssertionError(family.name() + " / " + label + " exceeded 750 ms", e);
      } catch (ExecutionException e) {
        throw new AssertionError(family.name() + " / " + label, e.getCause());
      }
    }

    <T> T quickly(Callable<T> task) throws Exception {
      return worker.submit(task).get(750, TimeUnit.MILLISECONDS);
    }

    RenderResult renderBody(String body) throws Exception {
      return quickly(() -> RENDERER.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n")
          .sourceName(SOURCE_NAME).builtInFontMetrics(true)));
    }

    @Override
    public void close() {
      worker.shutdownNow();
    }
  }
}
