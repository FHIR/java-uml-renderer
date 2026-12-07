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
package org.hl7.fhir.uml.cli;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderedImage;
import org.hl7.fhir.uml.UmlRenderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The options of {@code render} that set the library request: built-in font metrics, limits, a fixed clock (1423). */
class MainOptionsTest {

  private record Outcome(int status, String out, String err) {
  }

  private static Outcome run(String... args) {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    ByteArrayOutputStream e = new ByteArrayOutputStream();
    int s = Main.run(args, new PrintStream(o, true, StandardCharsets.UTF_8),
        new PrintStream(e, true, StandardCharsets.UTF_8));
    return new Outcome(s, o.toString(StandardCharsets.UTF_8), e.toString(StandardCharsets.UTF_8));
  }

  private static final String TEXT_HEAVY = "@startuml\nclass Patient {\n  +identifier : Identifier[0..*]\n"
      + "  +name : HumanName[0..*]\n}\nnote right of Patient : Demographics and other administrative information\n"
      + "@enduml\n";

  private static final String DATED = "@startuml\nfooter Generated %date(\"yyyy-MM-dd HH:mm:ss\")\nA -> B : hi\n"
      + "@enduml\n";

  /** The bytes the library gives for the source with this request, the way the CLI names it. */
  private static byte[] library(String source, RenderRequest request) {
    List<RenderedImage> images = UmlRenderer.builder().build().render(request).images();
    assertEquals(1, images.size(), source);
    return images.get(0).bytes();
  }

  private static byte[] renderWith(Path dir, String file, String source, String... options) throws IOException {
    Path src = dir.resolve(file);
    Files.writeString(src, source);
    Path out = Files.createTempDirectory(dir, "out");
    List<String> args = new ArrayList<>(List.of("render", src.toString(), "-o", out.toString()));
    args.addAll(Arrays.asList(options));
    Outcome r = run(args.toArray(String[]::new));
    assertEquals(0, r.status(), r.err());
    assertEquals("", r.err());
    return Files.readAllBytes(out.resolve(file.replaceFirst("\\.[^.]*$", "") + ".svg"));
  }

  /** The request the CLI builds for one file with these arguments after {@code render}. */
  private static RenderRequest parsedRequest(String... args) {
    String[] all = new String[args.length + 1];
    all[0] = "render";
    System.arraycopy(args, 0, all, 1, args.length);
    Main.Parsed parsed = Main.parseRender(all);
    assertNull(parsed.error());
    return parsed.settings().request("text", "name.puml", null);
  }

  @Test
  void withoutOptionsTheRequestIsTheLibraryDefault(@TempDir Path dir) throws IOException {
    byte[] cli = renderWith(dir, "heavy.puml", TEXT_HEAVY);
    assertArrayEquals(library(TEXT_HEAVY, RenderRequest.of(TEXT_HEAVY).sourceName("heavy.puml")), cli);
    RenderRequest request = parsedRequest("x.puml", "-o", "out");
    assertFalse(request.builtInFontMetrics());
    assertNull(request.limits());
    assertNull(request.clock());
    assertNull(request.includeResolver());
  }

  @Test
  void builtInFontMetricsMeasuresWithTheBundledTables(@TempDir Path dir) throws IOException {
    assertTrue(parsedRequest("--built-in-font-metrics", "x.puml").builtInFontMetrics());
    assertTrue(parsedRequest("x.puml", "--built-in-font-metrics").builtInFontMetrics());
    // the bytes are the library's built-in request; whether they differ from the JDK measurement depends on the
    // host's fonts (a JDK whose SansSerif is DejaVu 2.37 measures like the tables), so that is not asserted
    byte[] cli = renderWith(dir, "heavy.puml", TEXT_HEAVY, "--built-in-font-metrics");
    RenderRequest request = RenderRequest.of(TEXT_HEAVY).sourceName("heavy.puml");
    assertArrayEquals(library(TEXT_HEAVY, request.builtInFontMetrics(true)), cli);
  }

  @Test
  void aFixedClockMakesTheDateReproducible(@TempDir Path dir) throws IOException {
    byte[] first = renderWith(dir, "dated.puml", DATED, "--clock", "2026-01-02T03:04:05Z");
    byte[] again = renderWith(dir, "dated.puml", DATED, "--clock", "2026-01-02T03:04:05Z");
    assertArrayEquals(first, again);
    assertTrue(new String(first, StandardCharsets.UTF_8).contains("Generated 2026-01-02 03:04:05"));
    Clock fixed = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC);
    assertArrayEquals(library(DATED, RenderRequest.of(DATED).sourceName("dated.puml").clock(fixed)), first);
    // an instant with an offset is the same instant, shown in UTC
    assertArrayEquals(first, renderWith(dir, "dated.puml", DATED, "--clock", "2026-01-02T04:04:05+01:00"));
    byte[] later = renderWith(dir, "dated.puml", DATED, "--clock", "2027-06-30T23:59:59Z");
    assertTrue(new String(later, StandardCharsets.UTF_8).contains("Generated 2027-06-30 23:59:59"));
    assertEquals(fixed, parsedRequest("--clock", "2026-01-02T03:04:05Z", "x.puml").clock());
  }

  @Test
  void theClockAcceptsTheYears1583To9999(@TempDir Path dir) throws IOException {
    byte[] first = renderWith(dir, "dated.puml", DATED, "--clock", "1583-01-01T00:00:00Z");
    assertTrue(new String(first, StandardCharsets.UTF_8).contains("Generated 1583-01-01 00:00:00"));
    byte[] last = renderWith(dir, "dated.puml", DATED, "--clock", "9999-12-31T23:59:59.999999999Z");
    assertTrue(new String(last, StandardCharsets.UTF_8).contains("Generated 9999-12-31 23:59:59"));
    Path src = dir.resolve("dated.puml");
    // before 1583 the formatter's calendar is Julian (0001-01-01 would print 0001-01-03); past 9999 the years
    // grow a digit, and far past it the formatter leaves the call as text
    for (String bad : List.of("1582-12-31T23:59:59.999999999Z", "0001-01-01T00:00:00Z", "+10000-01-01T00:00:00Z",
        "+300000000-01-01T00:00:00Z", "-000001-01-01T00:00:00Z")) {
      Path out = dir.resolve("refused");
      Outcome r = run("render", src.toString(), "--clock", bad, "-o", out.toString());
      assertEquals(2, r.status(), bad);
      assertEquals("--clock needs an ISO-8601 instant in the years 1583 to 9999, such as 2026-01-01T00:00:00Z, not '"
          + bad + "'" + System.lineSeparator(), r.err());
      assertFalse(Files.exists(out), bad);
    }
  }

  @Test
  void jsonAndYamlOverTheElementLimitFailWithoutWritingSvg(@TempDir Path dir) throws IOException {
    Path json = Files.writeString(dir.resolve("j.puml"), "@startjson\n{\"a\": 1}\n@endjson\n");
    Path yaml = Files.writeString(dir.resolve("y.puml"), "@startyaml\na: 1\n@endyaml\n");
    Path out = dir.resolve("out");
    Outcome r = run("render", json.toString(), yaml.toString(), "--max-elements", "1", "-o", out.toString());
    assertEquals(1, r.status(), r.err());
    for (String name : List.of("j", "y")) {
      assertTrue(r.err().contains(name + ".puml:1: error: The diagram has more than 1 elements"), r.err());
      assertFalse(Files.exists(out.resolve(name + ".svg")));
    }
  }

  @Test
  void jsonAndYamlBlocksStopAtTheirOwnLayoutBudget(@TempDir Path dir) throws IOException {
    // decision 1441: a data block has a budget of its own from its start, and it is now a hard limit
    for (String source : List.of("@startjson\n{\"a\": 1}\n@endjson\n", "@startyaml\na: 1\n@endyaml\n")) {
      Path file = Files.writeString(dir.resolve("data.puml"), source);
      Path out = dir.resolve("out");
      Outcome r = run("render", file.toString(), "--layout-budget", "PT0.000000001S", "-o", out.toString());
      assertEquals(1, r.status(), r.err());
      assertTrue(r.err().contains("data.puml:1: error: The layout time budget was exceeded"), r.err());
      assertFalse(Files.exists(out.resolve("data.svg")));
    }
  }

  @Test
  void aLayoutBudgetPastTheLibraryCapStillRenders(@TempDir Path dir) throws IOException {
    for (String source : List.of("@startuml\nA -> B\n@enduml\n", "@startuml\nclass A\nclass B\nA --> B\n@enduml\n",
        "@startuml\nstart\n:a;\nstop\n@enduml\n", "@startmindmap\n* a\n** b\n@endmindmap\n",
        "@startjson\n{\"a\": 1}\n@endjson\n")) {
      assertTrue(renderWith(dir, "d.puml", source, "--layout-budget", "1000000000000000000ms").length > 0, source);
    }
  }

  /** One case per limit option: the option, a low value, a source within the defaults, and the error it gives. */
  static Stream<Arguments> limits() {
    return Stream.of(
        Arguments.of("--max-source-chars", "10", "@startuml\nA -> B\n@enduml\n",
            "The source is 25 characters long; the limit is 10"),
        Arguments.of("--max-expanded-lines", "2", "@startuml\nA -> B\nB -> A\nA -> B\n@enduml\n",
            "The diagram is longer than 2 lines after includes"),
        Arguments.of("--max-expanded-chars", "10", "@startuml\nA -> B : a longer message\n@enduml\n",
            "The diagram is longer than 10 characters after includes and macros"),
        Arguments.of("--max-id-chars", "8", "@startuml\nclass AVeryLongClassName\n@enduml\n",
            "The names in the diagram add up to more than 8 characters"),
        Arguments.of("--max-include-depth", "1", "@startuml\n!include part.iuml\n@enduml\n",
            "Includes are nested more than 1 deep"),
        Arguments.of("--max-elements", "1", "@startuml\nA -> B\n@enduml\n", "The diagram has more than 1 elements"),
        Arguments.of("--max-nesting-depth", "1", "@startuml\npackage a {\npackage b {\nclass C\n}\n}\n@enduml\n",
            "The diagram is nested too deeply (more than 1 levels)"),
        Arguments.of("--max-macro-depth", "1", "@startuml\n!procedure $inner()\nA -> B\n!endprocedure\n"
            + "!procedure $outer()\n$inner()\n!endprocedure\n$outer()\n@enduml\n", "Macros are nested more than 1 deep"),
        Arguments.of("--max-macro-steps", "3", "@startuml\n!$a = 1\n!$b = 2\n!$c = 3\n!$d = 4\nA -> B\n@enduml\n",
            "The macros ran for more than 3 steps"),
        Arguments.of("--max-output-chars", "100", "@startuml\nA -> B\n@enduml\n",
            "the drawing is too large (more than 100 characters)"),
        Arguments.of("--layout-budget", "PT0.000000001S", "@startuml\nA -> B\n@enduml\n",
            "The layout time budget was exceeded"));
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("limits")
  void eachLimitOptionSetsItsLimit(String option, String value, String source, String message, @TempDir Path dir)
      throws IOException {
    Path src = dir.resolve("d.puml");
    Files.writeString(src, source);
    Files.writeString(dir.resolve("part.iuml"), "!include part2.iuml\n");
    Files.writeString(dir.resolve("part2.iuml"), "B -> A\n");
    Path within = dir.resolve("within");
    Outcome ok = run("render", src.toString(), "-o", within.toString());
    assertEquals(0, ok.status(), ok.err());
    assertTrue(Files.exists(within.resolve("d.svg")));
    Path out = dir.resolve("out");
    Outcome r = run("render", src.toString(), option, value, "-o", out.toString());
    assertEquals(1, r.status(), r.err());
    assertTrue(r.err().contains(": error: " + message), r.err());
    assertFalse(Files.exists(out.resolve("d.svg")));
  }

  @Test
  void everyLimitsSettingHasAnOptionThatSetsExactlyIt() {
    // the limit options cover every with... method of Limits; each one changes its own setting only
    long withers = Arrays.stream(Limits.class.getMethods()).filter(m -> m.getName().startsWith("with")).count();
    assertEquals(withers, limits().count());
    Main.Settings s = new Main.Settings();
    assertTrue(s.set("--max-id-chars", "123"));
    assertEquals(Limits.defaults().withMaxIdChars(123).maxIdChars(), s.limits.maxIdChars());
    assertEquals(Limits.defaults().maxElements(), s.limits.maxElements());
    assertTrue(s.set("--max-elements", "7"));
    assertTrue(s.set("--layout-budget", "1500ms"));
    assertEquals(123, s.limits.maxIdChars(), "a later limit option keeps the earlier ones");
    assertEquals(7, s.limits.maxElements());
    assertEquals(Duration.ofMillis(1500), s.limits.layoutBudget());
    assertEquals(Limits.defaults().maxSourceChars(), s.limits.maxSourceChars());
  }

  @Test
  void durationsAndCountsParse() {
    assertEquals(Duration.ofMillis(500), Main.parseDuration("500ms"));
    assertEquals(Duration.ofSeconds(10), Main.parseDuration("10s"));
    assertEquals(Duration.ofMinutes(2), Main.parseDuration("2m"));
    assertEquals(Duration.ofSeconds(90), Main.parseDuration("PT1M30S"));
    assertEquals(Duration.ofSeconds(90), Main.parseDuration("pt1m30s"));
    assertEquals(Duration.ofSeconds(10), Main.parseDuration("0010s"));
    assertEquals(Duration.ofSeconds(1), Main.parseDuration("+PT1S"));
    assertEquals(Duration.ofSeconds(1), Main.parseDuration("-PT-1S"), "the parsed value is what must be positive");
    assertEquals(Duration.ofMillis(1_000_000_000_000_000_000L), Main.parseDuration("1000000000000000000ms"));
    assertEquals(Duration.ofSeconds(Long.MAX_VALUE), Main.parseDuration("9223372036854775807s"));
    assertEquals(Duration.ofSeconds(Long.MAX_VALUE), Main.parseDuration("0009223372036854775807s"));
    assertEquals(Duration.ofMinutes(Long.MAX_VALUE / 60), Main.parseDuration("153722867280912930m"));
    for (String bad : List.of("", "10", "0s", "0000ms", "PT0S", "PT-1S", "-PT1S", "1h", "1.5s", "s", "ms", "P", "Px",
        "+10s", "10 s", " 10s", "9223372036854775808s", "153722867280912931m", "99999999999999999999ms")) {
      assertNull(Main.parseDuration(bad), bad);
    }
    assertEquals(Integer.valueOf(1), Main.parseCount("1"));
    assertEquals(Integer.valueOf(1), Main.parseCount("0000000001"));
    assertEquals(Integer.valueOf(1), Main.parseCount("00000000001"));
    assertEquals(Integer.valueOf(Integer.MAX_VALUE), Main.parseCount("2147483647"));
    assertEquals(Integer.valueOf(Integer.MAX_VALUE), Main.parseCount("0002147483647"));
    for (String bad : List.of("", "0", "0000", "-1", "+1", "2147483648", "00002147483648", "99999999999", "1.0",
        "1e3", "ten", " 1", "1_000")) {
      assertNull(Main.parseCount(bad), bad);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"--max-source-chars", "--max-expanded-lines", "--max-expanded-chars", "--max-id-chars",
      "--max-include-depth", "--max-elements", "--max-nesting-depth", "--max-macro-depth", "--max-macro-steps",
      "--max-output-chars"})
  void invalidCountsAreUsageErrors(String option, @TempDir Path dir) throws IOException {
    Path src = Files.writeString(dir.resolve("d.puml"), "@startuml\nA -> B\n@enduml\n");
    for (String bad : List.of("0", "-5", "abc", "2147483648")) {
      Outcome r = run("render", src.toString(), "-o", dir.toString(), option, bad);
      assertEquals(2, r.status(), option + " " + bad);
      assertEquals(option + " needs a positive whole number up to 2147483647, not '" + bad + "'"
          + System.lineSeparator(), r.err());
    }
    Outcome missing = run("render", src.toString(), option);
    assertEquals(2, missing.status());
    assertEquals(option + " needs a positive whole number up to 2147483647" + System.lineSeparator(), missing.err());
    assertFalse(Files.exists(dir.resolve("d.svg")), "a usage error renders nothing");
  }

  @Test
  void invalidDurationsAndInstantsAreUsageErrors(@TempDir Path dir) throws IOException {
    Path src = Files.writeString(dir.resolve("d.puml"), "@startuml\nA -> B\n@enduml\n");
    Outcome budget = run("render", src.toString(), "-o", dir.toString(), "--layout-budget", "0s");
    assertEquals(2, budget.status());
    assertEquals("--layout-budget needs a positive duration such as 500ms, 10s, 2m or PT1M30S, not '0s'"
        + System.lineSeparator(), budget.err());
    for (String bad : List.of("2026-01-01", "2026-01-01T00:00:00", "yesterday", "")) {
      Outcome r = run("render", src.toString(), "-o", dir.toString(), "--clock", bad);
      assertEquals(2, r.status(), bad);
      assertEquals("--clock needs an ISO-8601 instant in the years 1583 to 9999, such as 2026-01-01T00:00:00Z, not '"
          + bad + "'" + System.lineSeparator(), r.err());
    }
    Outcome missing = run("render", src.toString(), "--clock");
    assertEquals(2, missing.status());
    assertEquals("--clock needs an ISO-8601 instant in the years 1583 to 9999, such as 2026-01-01T00:00:00Z"
        + System.lineSeparator(), missing.err());
    assertEquals(2, run("render", src.toString(), "--layout-budget").status());
    assertEquals(2, run("render", src.toString(), "--built-in-font-metrics=true").status());
    assertFalse(Files.exists(dir.resolve("d.svg")), "a usage error renders nothing");
  }

  @Test
  void optionsCombineAndApplyToEveryFile(@TempDir Path dir) throws IOException {
    Path dated = Files.writeString(dir.resolve("dated.puml"), DATED);
    Path heavy = Files.writeString(dir.resolve("heavy.puml"), TEXT_HEAVY);
    Path out = dir.resolve("out");
    Outcome r = run("render", "--clock", "2026-01-02T03:04:05Z", dated.toString(), "--built-in-font-metrics",
        heavy.toString(), "--max-elements", "100", "--layout-budget", "1m", "-o", out.toString());
    assertEquals(0, r.status(), r.err());
    Clock fixed = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC);
    Limits limits = Limits.defaults().withMaxElements(100).withLayoutBudget(Duration.ofMinutes(1));
    for (Path file : List.of(dated, heavy)) {
      String name = file.getFileName().toString();
      String text = Files.readString(file);
      RenderRequest request = RenderRequest.of(text).sourceName(name).clock(fixed).limits(limits)
          .builtInFontMetrics(true);
      assertArrayEquals(library(text, request), Files.readAllBytes(out.resolve(name.replace(".puml", ".svg"))),
          name);
    }
    // the same options with a low element limit fail the file with more elements, and render the other
    Path tiny = Files.writeString(dir.resolve("tiny.puml"), "@startuml\nA -> A\n@enduml\n");
    Path out2 = dir.resolve("out2");
    Outcome low = run("render", tiny.toString(), dated.toString(), "--max-elements", "2", "--clock",
        "2026-01-02T03:04:05Z", "--built-in-font-metrics", "-o", out2.toString());
    assertEquals(1, low.status());
    assertTrue(low.err().contains("dated.puml:3: error: The diagram has more than 2 elements"), low.err());
    assertTrue(Files.exists(out2.resolve("tiny.svg")));
    assertFalse(Files.exists(out2.resolve("dated.svg")));
  }

  @Test
  void aRepeatedOptionKeepsItsLastValue(@TempDir Path dir) throws IOException {
    byte[] last = renderWith(dir, "dated.puml", DATED, "--clock", "2020-01-01T00:00:00Z", "--clock",
        "2026-01-02T03:04:05Z");
    assertArrayEquals(renderWith(dir, "dated.puml", DATED, "--clock", "2026-01-02T03:04:05Z"), last);
  }

  @Test
  void helpListsEveryOptionWithItsDefault() {
    Outcome h = run("--help");
    assertEquals(0, h.status());
    for (String option : List.of("-o, --output <dir>", "--built-in-font-metrics", "--clock <instant>",
        "--max-source-chars <n>", "--max-expanded-lines <n>", "--max-expanded-chars <n>", "--max-id-chars <n>",
        "--max-include-depth <n>", "--max-elements <n>", "--max-nesting-depth <n>", "--max-macro-depth <n>",
        "--max-macro-steps <n>", "--max-output-chars <n>", "--layout-budget <duration>", "--version")) {
      assertTrue(h.out().contains(option), option + " in\n" + h.out());
    }
    assertTrue(h.out().contains("[" + Limits.defaults().maxIdChars() + "]"), h.out());
    assertTrue(h.out().contains("[30s]"), h.out());
    assertNotEquals("", run().err());
  }
}
