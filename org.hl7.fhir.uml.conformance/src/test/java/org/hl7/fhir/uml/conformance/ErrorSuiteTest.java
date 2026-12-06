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
package org.hl7.fhir.uml.conformance;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.source.SourceText;
import org.junit.jupiter.api.Test;

/**
 * The error-parity suite (WP-5.7, decisions 1328 and 1332): the {@code ERR-*} feature cases may not fall below their
 * floor, the corpus error and no-diagram files no other suite selects may not fall below theirs nor drop a tier against
 * the committed baseline, and our first error line equals the oracle's on every file and case the oracle rejects at a
 * line. Since decision 1353 the comparator's T0 includes that line too (owner answer 1348 section 6); the two line tests
 * below stay as the direct check, and name the cases that differ on purpose.
 */
class ErrorSuiteTest {

  private static final Path OUT = Path.of("target", "conformance");

  /** Accepted corpus results: the 18 error and no-diagram files no other suite selects (T0 only; tiers are vacuous). */
  private static final int CORPUS_CASES = 18;
  private static final int CORPUS_T0 = 18;

  /**
   * Feature-case floors after the image-name case and folder rules (decisions 1431 and 1432): 122 cases with at least
   * 112 passing T0.
   * The ten known differences are the C4 include, eight undrawn kinds, and the first error line of the DOT case
   * (decision 1332 and docs/spec/errors.md section 3).
   */
  private static final int CASES_T0 = 112;
  private static final int CASES = 122;

  /** Cases whose status or first line differs from the oracle's on purpose (listed in docs/spec/errors.md and decision 1332). */
  private static final Set<String> KNOWN_DIFFERENT = Set.of("ERR-07-c4-include-only",
      // the oracle reads the body of a dot block and fails at its line 2; we do not draw the kind, so we report the
      // start line (docs/spec/errors.md section 3, decision 1336)
      "ERR-12-kind-dot-body-error");

  private static final Pattern LINE = Pattern.compile("\"errors\"\\s*:\\s*\\[\\s*\\{\\s*\"line\"\\s*:\\s*(\\d+)");
  private static final int SHARED_WORDS = 5;
  private static final Pattern QUOTED_IDENTIFIER = Pattern.compile(
      "\"[^\"\\r\\n]+\"|(?<!\\p{L})'[\\p{L}\\p{N}_.: -]+'(?!\\p{L})|\\([\\p{L}\\p{N}_.: -]+\\)");
  private static final Pattern QUALIFIED_IDENTIFIER = Pattern.compile(
      "\\b[\\p{L}_][\\p{L}\\p{N}_]*(?:(?:\\.|::)[\\p{L}_][\\p{L}\\p{N}_]*)+\\b");
  private static final Pattern BARE_IDENTIFIER = Pattern.compile(
      "^(function not found|no such element|no such entity|no such internal sprite:) .+$");
  private static final Pattern THEME_FROM = Pattern.compile("^cannot load theme .+? in .+$");
  private static final Pattern THEME_NAME = Pattern.compile("^cannot load theme .+$");
  private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}_]+");

  private static Path repoRoot() {
    Path p = Path.of("").toAbsolutePath();
    while (p != null && !Files.isDirectory(p.resolve("testdata").resolve("features"))) {
      p = p.getParent();
    }
    assertTrue(p != null, "repository root not found");
    return p;
  }

  private static int total(SuiteRunner.Run run, String key) {
    return ((Number) run.scorecard().totals().get(key)).intValue();
  }

  /** Our first error line of a source (0 when the first error names no line), or -1 when we report no error. */
  private static int ourFirstErrorLine(Path source, Path includeRoot, UmlRenderer renderer) throws IOException {
    RenderResult r = renderer.render(RenderRequest.of(SourceText.decode(Files.readAllBytes(source)))
        .sourceName(source.getFileName().toString()).includeResolver(SequenceSuite.resolver(includeRoot)));
    for (Issue i : r.issues()) {
      if (i.isError()) {
        return i.line();
      }
    }
    return -1;
  }

  /** The oracle's first error line from a stored oracle.json, or -1 when it has no error. */
  private static int oracleFirstErrorLine(Path oracleJson) throws IOException {
    Matcher m = LINE.matcher(Files.readString(oracleJson, StandardCharsets.UTF_8));
    return m.find() ? Integer.parseInt(m.group(1)) : -1;
  }

  @Test
  void errorCasesStayAboveTheirFloor() throws IOException {
    SuiteRunner.Run run = ErrorSuite.compareCases(repoRoot().resolve("testdata/features/errors"), OUT);
    System.out.println("ERRORS features: " + run.scorecard().totals());
    assertTrue(total(run, "cases") >= CASES, "cases " + run.scorecard().totals());
    assertTrue(total(run, "t0") >= CASES_T0, "T0 " + run.scorecard().totals());
  }

  /** Every ERR case the oracle rejects at a line is rejected by us at the same first line (the listed ones aside). */
  @Test
  void errorCasesReportTheOraclesFirstLine() throws IOException {
    Path root = repoRoot().resolve("testdata/features/errors");
    UmlRenderer renderer = SequenceSuite.builder().build();
    List<String> differ = new ArrayList<>();
    List<Path> cases;
    try (Stream<Path> s = Files.list(root)) {
      cases = s.filter(Files::isDirectory).sorted().toList();
    }
    for (Path dir : cases) {
      String id = dir.getFileName().toString();
      int want = oracleFirstErrorLine(dir.resolve("official/oracle.json"));
      if (want <= 0 || KNOWN_DIFFERENT.contains(id)) {
        continue;
      }
      int got = ourFirstErrorLine(dir.resolve("case.puml"), dir, renderer);
      if (got != want) {
        differ.add(id + " oracle " + want + " ours " + got);
      }
    }
    assertTrue(differ.isEmpty(), "first error line differs from the oracle's: " + differ);
  }

  /** Decision 1424: use the stored feature outputs as the list of observable oracle wording. */
  @Test
  void longerDiagnosticsUseOurOwnWording() throws IOException {
    Path root = repoRoot().resolve("testdata/features");
    List<Path> oracleFiles;
    try (Stream<Path> files = Files.walk(root)) {
      oracleFiles = files.filter(p -> p.endsWith("official/oracle.json")).sorted().toList();
    }
    Set<String> oracleMessages = new HashSet<>();
    Set<String> oracleWordRuns = new HashSet<>();
    List<Path> rejectedCases = new ArrayList<>();
    for (Path file : oracleFiles) {
      Map<String, Object> output = Json.parseObject(Files.readString(file));
      if (!(output.get("errors") instanceof List<?> errors) || errors.isEmpty()) {
        continue;
      }
      rejectedCases.add(file.getParent().getParent());
      for (Object entry : errors) {
        if (entry instanceof Map<?, ?> error && error.get("message") instanceof String message) {
          String wording = diagnosticWording(message);
          if (!runnerDiagnostic(wording) && !shortIdentifierLabel(wording)
              && wording.split("\\s+").length > 3) {
            oracleMessages.add(wording);
            oracleWordRuns.addAll(wordRuns(wording));
          }
        }
      }
    }

    assertFalse(oracleMessages.isEmpty(), "stored long oracle diagnostics are missing");
    UmlRenderer renderer = SequenceSuite.builder().build();
    List<String> matches = new ArrayList<>();
    for (Path dir : rejectedCases) {
      Path source = dir.resolve("case.puml");
      RenderResult result = renderer.render(RenderRequest.of(SourceText.decode(Files.readAllBytes(source)))
          .sourceName("case.puml").includeResolver(SequenceSuite.resolver(dir)));
      for (Issue issue : result.issues()) {
        String wording = diagnosticWording(issue.message());
        if (!shortIdentifierLabel(wording) && (oracleMessages.contains(wording)
            || wordRuns(wording).stream().anyMatch(oracleWordRuns::contains))) {
          matches.add(root.relativize(dir) + ": " + issue.message());
        }
      }
    }
    assertTrue(matches.isEmpty(), () -> "long diagnostics share oracle wording:\n" + String.join("\n", matches));
  }

  private static String diagnosticWording(String message) {
    String wording = message.replaceFirst("^PlantUML: ", "")
        .replaceFirst(" \\(Assumed diagram type: [^)]+\\)", "")
        .replaceFirst(" \\(at line \\d+ of [^)]+\\)$", "")
        .replaceFirst("\\.$", "")
        .toLowerCase(Locale.ROOT);
    wording = QUOTED_IDENTIFIER.matcher(wording).replaceAll("<identifier>");
    wording = QUALIFIED_IDENTIFIER.matcher(wording).replaceAll("<identifier>");
    if (THEME_FROM.matcher(wording).matches()) {
      return "cannot load theme <identifier> in <identifier>";
    }
    wording = THEME_NAME.matcher(wording).replaceFirst("cannot load theme <identifier>");
    return BARE_IDENTIFIER.matcher(wording).replaceFirst("$1 <identifier>");
  }

  private static boolean shortIdentifierLabel(String wording) {
    // The entire argument is one identifier, even when it contains spaces.
    return wording.startsWith("no class ") || wording.startsWith("not known: ");
  }

  private static boolean runnerDiagnostic(String wording) {
    // oracle_common.py supplies these two labels itself.
    return wording.startsWith("plantuml exited with code ")
        || wording.startsWith("includes are nested more than ") && wording.endsWith("the diagram hasn't been rendered");
  }

  private static List<String> wordRuns(String wording) {
    List<String> words = WORD.matcher(wording).results().map(MatchResult::group).toList();
    List<String> runs = new ArrayList<>();
    for (int i = 0; i + SHARED_WORDS <= words.size(); i++) {
      runs.add(String.join(" ", words.subList(i, i + SHARED_WORDS)));
    }
    return runs;
  }

  /**
   * Every corpus file the oracle rejects at a line is rejected by us at that line: 23 files have a comparable first
   * line in the stored results (decision 1332 gives the count; a file whose error has no line, or whose source is not
   * fetched, is not compared). Plan section 8 WP-5.7: "a line number that matches".
   */
  @Test
  void corpusErrorFilesReportTheOraclesFirstLine() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    assumeFalse(FontMetricsMode.builtIn(), "the first-line check runs in the JDK-mode corpus run only");
    UmlRenderer renderer = SequenceSuite.builder().build();
    Path official = corpus.resolve("official");
    List<String> differ = new ArrayList<>();
    int checked = 0;
    for (String line : Files.readAllLines(corpus.resolve("manifest.csv"), StandardCharsets.UTF_8)) {
      String[] f = line.split(",", 14);
      if (f.length < 13 || !f[11].isEmpty() || f[1].equals("repo")) {
        continue;
      }
      String key = f[1] + "/" + f[4];
      Path dir = official.resolve(key);
      if (!"error".equals(ErrorSuite.oracleStatus(dir))) {
        continue;
      }
      int want = oracleFirstErrorLine(dir.resolve("oracle.json"));
      Path source = corpus.resolve("src").resolve(key);
      if (want <= 0 || !Files.isRegularFile(source)) {
        continue;
      }
      checked++;
      int got = ourFirstErrorLine(source, corpus.resolve("src"), renderer);
      if (got != want) {
        differ.add(key + " oracle " + want + " ours " + got);
      }
    }
    System.out.println("ERRORS first-line check: " + checked + " files, " + differ.size() + " differ");
    assertTrue(checked >= 23, "checked " + checked);
    assertTrue(differ.isEmpty(), "first error line differs from the oracle's: " + differ);
  }

  @Test
  void corpusErrorFilesDoNotDropATier() throws IOException {
    String env = System.getenv("UML_CORPUS_DIR");
    assumeTrue(env != null && !env.isBlank(), "UML_CORPUS_DIR not set");
    Path corpus = Path.of(env);
    assumeTrue(Files.isDirectory(corpus.resolve("official")) && Files.isDirectory(corpus.resolve("src")),
        "corpus not fetched");
    Path out = FontMetricsMode.corpusOut(OUT);
    SuiteRunner.Run run = ErrorSuite.compareCorpus(corpus, out);
    if (FontMetricsMode.reportOnly("ERRORS", run)) {
      return;
    }
    System.out.println("ERRORS corpus: " + run.scorecard().totals());
    assertTrue(total(run, "cases") >= CORPUS_CASES, "cases " + run.scorecard().totals());
    assertTrue(total(run, "t0") >= CORPUS_T0, "T0 " + run.scorecard().totals());
    Path baselineFile = repoRoot().resolve("testdata/corpus/baseline/scorecard.json");
    assumeTrue(Files.isRegularFile(baselineFile), "no baseline committed");
    List<String> regressions = SequenceSuite.regressions(run, baselineFile).stream()
        .filter(r -> !r.contains("missing")).toList();
    assertTrue(regressions.isEmpty(), "regressions: " + regressions);
  }
}
