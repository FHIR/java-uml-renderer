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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** API-06: the command line runner. */
class MainTest {

  private record Outcome(int status, String out, String err) {
  }

  private static Outcome run(String... args) {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    ByteArrayOutputStream e = new ByteArrayOutputStream();
    int s = Main.run(args, new PrintStream(o, true, StandardCharsets.UTF_8),
        new PrintStream(e, true, StandardCharsets.UTF_8));
    return new Outcome(s, o.toString(StandardCharsets.UTF_8), e.toString(StandardCharsets.UTF_8));
  }

  @Test
  void versionAndUsage() {
    Outcome v = run("--version");
    assertEquals(0, v.status());
    assertTrue(v.out().startsWith("java-uml-renderer "));
    assertEquals(2, run().status());
    assertEquals(2, run("bogus").status());
    assertEquals(2, run("render").status());
    assertEquals(2, run("render", "x.puml", "-o").status());
    assertEquals(2, run("render", "--nope", "x.puml").status());
  }

  @Test
  void rendersFilesToTheOutputDirectory(@TempDir Path dir) throws IOException {
    Path src = dir.resolve("flow.puml");
    Files.writeString(src, "@startuml\nA -> B : hi\n@enduml\n@startuml\nB -> A\n@enduml\n");
    Path out = dir.resolve("out");
    Outcome r = run("render", src.toString(), "-o", out.toString());
    assertEquals(0, r.status(), r.err());
    assertEquals("", r.err());
    assertTrue(Files.readString(out.resolve("flow.svg")).contains("<svg"));
    assertTrue(Files.exists(out.resolve("flow_001.svg")));
  }

  @Test
  void laterFileReplacesAnExactNameAndWarns(@TempDir Path dir) throws IOException {
    Path first = dir.resolve("first.puml");
    Path last = dir.resolve("last.puml");
    Files.writeString(first, "@startuml same\nA -> B : first image\n@enduml\n");
    Files.writeString(last, "@startuml same\nA -> B : last image\n@enduml\n");
    Outcome r = run("render", first.toString(), last.toString(), "-o", dir.toString());
    assertEquals(0, r.status());
    assertEquals(last + ": warning: same.svg replaces the image of the same name from " + first
        + System.lineSeparator(), r.err());
    assertTrue(Files.readString(dir.resolve("same.svg")).contains("last image"));
    assertEquals("", run("render", last.toString(), "-o", dir.toString()).err());
  }

  @Test
  void caseOnlyNamesAcrossFilesWarn(@TempDir Path dir) throws IOException {
    Path first = dir.resolve("first.puml");
    Path last = dir.resolve("last.puml");
    Files.writeString(first, "@startuml Flow\nA -> B : first image\n@enduml\n");
    Files.writeString(last, "@startuml flow\nA -> B : last image\n@enduml\n");
    Outcome r = run("render", first.toString(), last.toString(), "-o", dir.toString());
    assertEquals(0, r.status());
    assertEquals(last + ": warning: flow.svg and Flow.svg from " + first
        + " differ only in case; on a case-insensitive file system the later replaces the earlier"
        + System.lineSeparator(), r.err());
    assertTrue(Files.readString(dir.resolve("flow.svg")).contains("last image"));
  }

  @Test
  void caseOnlyNamesInOneFileOnlyPrintTheLibraryWarning(@TempDir Path dir) throws IOException {
    Path source = dir.resolve("source.puml");
    Files.writeString(source, "@startuml Flow\nA -> B\n@enduml\n@startuml flow\nB -> A\n@enduml\n");
    Outcome r = run("render", source.toString(), "-o", dir.toString());
    assertEquals(0, r.status());
    assertEquals(source + ":4: warning: The image names \"Flow.svg\" and \"flow.svg\" differ only in case;"
        + " on a case-insensitive file system one replaces the other" + System.lineSeparator(), r.err());
  }

  @Test
  void twoSpellingsInOneLaterSourceBothWarnAboutTheEarlierSource(@TempDir Path dir) throws IOException {
    Path first = input(dir, "first.puml", "x");
    Path later = input(dir, "later.puml", "X", "x");
    Outcome r = run("render", first.toString(), later.toString(), "-o", dir.toString());
    assertEquals(0, r.status());
    assertEquals(List.of(caseWarning(later, "X.svg", first, "x.svg"), exactWarning(later, "x.svg", first),
        later + ":4: warning: The image names \"X.svg\" and \"x.svg\" differ only in case;"
            + " on a case-insensitive file system one replaces the other"), r.err().lines().toList());
  }

  @Test
  void exactSpellingTakesPrecedenceOverAMoreRecentCaseMatch(@TempDir Path dir) throws IOException {
    Path first = input(dir, "first.puml", "Flow");
    Path second = input(dir, "second.puml", "flow");
    Path third = input(dir, "third.puml", "Flow");
    Outcome r = run("render", first.toString(), second.toString(), third.toString(), "-o", dir.toString());
    assertEquals(0, r.status());
    assertEquals(List.of(caseWarning(second, "flow.svg", first, "Flow.svg"),
        exactWarning(third, "Flow.svg", first)), r.err().lines().toList());
  }

  @Test
  void caseWarningNamesTheEarliestMatchingSpellingFromAnotherSource(@TempDir Path dir) throws IOException {
    Path first = input(dir, "first.puml", "Flow");
    Path second = input(dir, "second.puml", "flow");
    Path third = input(dir, "third.puml", "FLOW");
    Outcome r = run("render", first.toString(), second.toString(), third.toString(), "-o", dir.toString());
    assertEquals(0, r.status());
    assertEquals(List.of(caseWarning(second, "flow.svg", first, "Flow.svg"),
        caseWarning(third, "FLOW.svg", first, "Flow.svg")), r.err().lines().toList());
  }

  @Test
  void equivalentArgumentPathsIdentifyTheSameSourceAndDiagnosticsKeepTheirSpelling(@TempDir Path dir)
      throws IOException {
    Path first = input(dir, "first.puml", "same");
    String alias = dir + File.separator + "." + File.separator.repeat(2) + "first.puml";
    Path later = input(dir, "later.puml", "same");
    Outcome r = run("render", first.toString(), alias, later.toString(), "-o", dir.toString());
    assertEquals(0, r.status());
    assertEquals(List.of(later + ": warning: same.svg replaces the image of the same name from " + alias),
        r.err().lines().toList());
  }

  @Test
  void aFailedWriteDoesNotWarnThatItReplacedAnImage(@TempDir Path dir) throws IOException {
    Path first = input(dir, "first.puml", "same", "same");
    Path second = input(dir, "second.puml", "same");
    Path output = dir.resolve("same.svg");
    ByteArrayOutputStream diagnostics = new ByteArrayOutputStream();
    try (PrintStream err = new PrintStream(diagnostics, true, StandardCharsets.UTF_8) {
      @Override
      public void println(String line) {
        super.println(line);
        if (line.startsWith(first + ":4: warning:")) {
          // The first write has finished by the time the renderer's warning is printed.
          try {
            Files.delete(output);
            Files.createDirectory(output);
          } catch (IOException e) {
            throw new UncheckedIOException(e);
          }
        }
      }
    }) {
      assertEquals(1, Main.run(new String[] {"render", first.toString(), second.toString(), "-o", dir.toString()},
          err, err));
    }
    List<String> lines = diagnostics.toString(StandardCharsets.UTF_8).lines().toList();
    assertEquals(2, lines.size(), lines.toString());
    assertTrue(lines.get(1).startsWith(second + ": error: cannot write same.svg:"), lines.toString());
  }

  private static Path input(Path dir, String file, String... names) throws IOException {
    StringBuilder source = new StringBuilder();
    for (String name : names) {
      source.append("@startuml ").append(name).append("\nA -> B\n@enduml\n");
    }
    return Files.writeString(dir.resolve(file), source);
  }

  private static String exactWarning(Path file, String name, Path earlier) {
    return file + ": warning: " + name + " replaces the image of the same name from " + earlier;
  }

  private static String caseWarning(Path file, String name, Path earlier, String earlierName) {
    return file + ": warning: " + name + " and " + earlierName + " from " + earlier
        + " differ only in case; on a case-insensitive file system the later replaces the earlier";
  }

  @Test
  void includesAreResolvedInsideTheFolderOnly(@TempDir Path dir) throws IOException {
    Files.createDirectories(dir.resolve("sub"));
    Files.writeString(dir.resolve("sub/common.puml"), "A -> B : shared\n");
    Files.writeString(dir.resolve("ok.puml"), "@startuml\n!include sub/common.puml\n@enduml\n");
    Files.createDirectories(dir.resolve("inner"));
    Files.writeString(dir.resolve("secret.txt"), "A -> B\n");
    Files.writeString(dir.resolve("inner/bad.puml"), "@startuml\n!include ../secret.txt\n@enduml\n");
    Path out = dir.resolve("out");
    assertEquals(0, run("render", dir.resolve("ok.puml").toString(), "-o", out.toString()).status());
    assertTrue(Files.readString(out.resolve("ok.svg")).contains("shared"));
    // ../secret.txt is outside inner/, the folder of the file named on the command line
    Outcome bad = run("render", dir.resolve("inner/bad.puml").toString(), "-o", out.toString());
    assertEquals(1, bad.status());
    assertTrue(bad.err().contains("bad.puml:2: error:"), bad.err());
    assertFalse(Files.exists(out.resolve("bad.svg")));
  }

  @Test
  void issuesGoToStderrAndSetTheExitStatus(@TempDir Path dir) throws IOException {
    Path good = dir.resolve("good.puml");
    Path bad = dir.resolve("bad.puml");
    Files.writeString(good, "@startuml\nA -> B\n@enduml\n");
    Files.writeString(bad, "@startuml\nA -> B\nnonsense ->->\n@enduml\n");
    Outcome r = run("render", bad.toString(), good.toString(), dir.resolve("missing.puml").toString(), "-o",
        dir.toString());
    assertEquals(1, r.status());
    assertEquals("", r.out());
    assertTrue(r.err().contains("bad.puml:3: error:"), r.err());
    assertTrue(r.err().contains("missing.puml: error: cannot read"), r.err());
    assertTrue(Files.exists(dir.resolve("good.svg")), "later files are still rendered");
    assertFalse(Files.exists(dir.resolve("bad.svg")));
  }

  @Test
  void anUnsupportedDiagramKindIsAnError(@TempDir Path dir) throws IOException {
    Path src = dir.resolve("m.puml");
    Files.writeString(src, "@startgantt\n[a] lasts 1 day\n@endgantt\n");
    Outcome r = run("render", src.toString(), "-o", dir.toString());
    assertEquals(1, r.status());
    assertTrue(r.err().contains("m.puml:1: error:") && r.err().contains("not yet supported"), r.err());
  }

  @Test
  void anImageNameTheFileSystemRefusesIsAnErrorNotACrash(@TempDir Path dir) throws IOException {
    // a NUL is refused everywhere; on Windows a ':' or '*' in an @startuml name is refused the same way
    String problem = Main.write(dir, "bad\0name.svg", new byte[] {1});
    assertTrue(problem != null && !problem.isEmpty(), String.valueOf(problem));
    assertEquals(null, Main.write(dir, "good.svg", new byte[] {1}));
    assertTrue(Files.exists(dir.resolve("good.svg")));
  }
}
