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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

class LongParseLines1430Test {
  private static final String PACKAGE = "org.hl7.fhir.uml.";
  private static final Pattern PATTERN_WORD = Pattern.compile("(?<![\\\\\\w-])!?[a-z][a-z-]{2,}(?![\\w-])");
  private static final Pattern GUARD = Pattern.compile(
      "(?:\\.startsWith|\\.equalsIgnoreCase|\\.equals)\\(\\s*\"([!a-z][a-z -]{1,35})");
  private static final Pattern SWITCH = Pattern.compile("\\bcase\\s+((?:\"[!a-z][a-z -]*\"\\s*,?\\s*)++)(?:->|:)");
  private static final Pattern QUOTED = Pattern.compile("\"([^\"]+)\"");
  private static final Pattern INLINE_PATTERN = Pattern.compile(
      "(?:\\.compile|\\.matches)\\(\\s*\"((?:[^\"\\\\]++|\\\\.)*+)\"");
  private static final String[] FILLS = {" ", "-", ":", "#", "*", "="};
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
    if (!family.name().equals("Creole multi-line note")) {
      for (String parser : family.parsers()) {
        statements.addAll(keywords(parser));
      }
    }
    assertFalse(statements.isEmpty());
    try (var executor = new TestThread()) {
      executor.render(family, "short label", "warmup");
      for (String statement : statements) {
        for (int variant = 0; variant < FILLS.length; variant++) {
          boolean word = Character.isLetterOrDigit(statement.charAt(statement.length() - 1));
          String line = statement + (variant != 0 && word ? " " : "") + FILLS[variant].repeat(65_000)
              + TERMINATORS[variant % TERMINATORS.length] + "x";
          assertTrue(line.length() <= 65_536);
          String payload = family.name().equals("Creole multi-line note") ? (line + "\n").repeat(15) : line;
          executor.render(family, payload, statement + " with repeated " + (variant == 0 ? "blanks" : FILLS[variant]));
        }
        // Include each terminator with a blank run, keeping the punctuation matrix small.
        for (int i = 1; i < TERMINATORS.length; i++) {
          String line = statement + " ".repeat(65_000) + TERMINATORS[i] + "x";
          executor.render(family, line, statement + " with blanks before U+" + Integer.toHexString(TERMINATORS[i]));
        }
      }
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
        RenderResult result = worker.submit(() -> RENDERER.render(
            RenderRequest.of(family.source(statement)).builtInFontMetrics(true))).get(750, TimeUnit.MILLISECONDS);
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

    @Override
    public void close() {
      worker.shutdownNow();
    }
  }
}
