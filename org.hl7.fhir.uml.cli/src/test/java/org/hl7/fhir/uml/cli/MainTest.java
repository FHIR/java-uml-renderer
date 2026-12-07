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

import static org.hl7.fhir.uml.cli.CliFiles.ignoresCase;
import static org.hl7.fhir.uml.cli.CliFiles.images;
import static org.hl7.fhir.uml.cli.CliFiles.listing;
import static org.hl7.fhir.uml.cli.CliFiles.source;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.source.ImageNames;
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
    // docs/spec/image-names.md 8.5 C1
    Path out = dir.resolve("out");
    CliFiles.Outcome r = render(dir, out, source(dir, "one.puml", "Flow"), source(dir, "two.puml", "flow"));
    assertEquals(List.of("two.puml: warning: flow.svg replaces Flow.svg from one.puml;"
        + " the names differ only in case or Unicode normalisation"), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("flow.svg"), listing(out));
    assertEquals("image of two 1", images(out.resolve("flow.svg")));
  }

  @Test
  void caseOnlyNamesInOneFileOnlyPrintTheLibraryWarning(@TempDir Path dir) throws IOException {
    // C7
    Path out = dir.resolve("out");
    CliFiles.Outcome r = render(dir, out, source(dir, "one.puml", "Flow", "flow"));
    assertEquals(List.of("one.puml:4: warning: The image name \"flow.svg\" equals \"Flow.svg\" ignoring case and"
        + " Unicode normalisation; the image from the block at line 1 is replaced"), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("flow.svg"), listing(out));
    assertEquals("image of one 2", images(out.resolve("flow.svg")));
  }

  @Test
  void aLaterSourceWithTwoSpellingsWarnsOnceForItsSurvivingImage(@TempDir Path dir) throws IOException {
    Path out = dir.resolve("out");
    CliFiles.Outcome r = render(dir, out, source(dir, "first.puml", "x"), source(dir, "later.puml", "X", "x"));
    // the CLI's warning for the write comes before the file's library issues
    assertEquals(List.of("later.puml: warning: x.svg replaces the image of the same name from first.puml",
        "later.puml:4: warning: The image name \"x.svg\" equals \"X.svg\" ignoring case and Unicode normalisation;"
            + " the image from the block at line 1 is replaced"), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("x.svg"), listing(out));
    assertEquals("image of later 2", images(out.resolve("x.svg")));
  }

  @Test
  void eachWarningNamesThePrecedingWriteAndTheLastSpellingIsLeft(@TempDir Path dir) throws IOException {
    Path out = dir.resolve("out");
    CliFiles.Outcome r = render(dir, out, source(dir, "first.puml", "Flow"), source(dir, "second.puml", "flow"),
        source(dir, "third.puml", "Flow"));
    assertEquals(List.of(caseWarning("second.puml", "flow.svg", "first.puml", "Flow.svg"),
        caseWarning("third.puml", "Flow.svg", "second.puml", "flow.svg")), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("Flow.svg"), listing(out));
    assertEquals("image of third 1", images(out.resolve("Flow.svg")));
  }

  @Test
  void threeSpellingsLeaveExactlyTheLastOne(@TempDir Path dir) throws IOException {
    // C2
    Path out = dir.resolve("out");
    CliFiles.Outcome r = render(dir, out, source(dir, "first.puml", "Flow"), source(dir, "second.puml", "flow"),
        source(dir, "third.puml", "FLOW"));
    assertEquals(List.of(caseWarning("second.puml", "flow.svg", "first.puml", "Flow.svg"),
        caseWarning("third.puml", "FLOW.svg", "second.puml", "flow.svg")), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("FLOW.svg"), listing(out), "exactly one file, and no temporary file");
    assertEquals("image of third 1", images(out.resolve("FLOW.svg")));
  }

  @Test
  void namesDifferingInTheirFolderCoexistAcrossFiles(@TempDir Path dir) throws IOException {
    // C4 and C5
    Path out = dir.resolve("out");
    CliFiles.Outcome r = render(dir, out, source(dir, "one.puml", "a/x"), source(dir, "two.puml", "b/x"),
        source(dir, "three.puml", "x"));
    assertEquals(List.of(), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("a_x.svg", "b_x.svg", "x.svg"), listing(out));
    assertEquals("image of one 1", images(out.resolve("a_x.svg")));
    assertEquals("image of two 1", images(out.resolve("b_x.svg")));
    assertEquals("image of three 1", images(out.resolve("x.svg")));
  }

  @Test
  void aDerivedNameEqualToALiteralOneReplacesItAcrossFiles(@TempDir Path dir) throws IOException {
    // C6
    Path out = dir.resolve("out");
    CliFiles.Outcome r = render(dir, out, source(dir, "one.puml", "a_x"), source(dir, "two.puml", "a/x"));
    assertEquals(List.of("two.puml: warning: a_x.svg replaces the image of the same name from one.puml"), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("a_x.svg"), listing(out));
    assertEquals("image of two 1", images(out.resolve("a_x.svg")));
  }

  @Test
  void sourceFoldersAreNotPartOfNames(@TempDir Path dir) throws IOException {
    // C8
    Path out = dir.resolve("out");
    Path a = source(dir, "a/case.puml", "");
    Files.createDirectories(dir.resolve("b"));
    Path b = Files.writeString(dir.resolve("b/case.puml"), "@startuml\nA -> B : image of bee 1\n@enduml\n");
    CliFiles.Outcome r = render(dir, out, a, b);
    assertEquals(List.of("b/case.puml: warning: case.svg replaces the image of the same name from a/case.puml"),
        r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("case.svg"), listing(out));
    assertEquals("image of bee 1", images(out.resolve("case.svg")));
  }

  @Test
  void namesInAnotherUnicodeFormAreOneName(@TempDir Path dir) throws IOException {
    // C17
    assumeTrue(encodable("\u00e9e\u0301"), "the host cannot hold these characters in a file name");
    Path out = dir.resolve("out");
    CliFiles.Outcome r = render(dir, out, source(dir, "one.puml", "\u00e9"), source(dir, "two.puml", "e\u0301"));
    assertEquals(List.of("two.puml: warning: e\u0301.svg replaces \u00e9.svg from one.puml;"
        + " the names differ only in case or Unicode normalisation"), r.lines());
    assertEquals(0, r.status());
    List<String> files = listing(out);
    assertEquals(1, files.size(), files.toString());
    // the file system may store either form; the key decides
    assertEquals(ImageNames.key("\u00e9.svg"), ImageNames.key(files.get(0)));
    assertEquals("image of two 1", images(out.resolve(files.get(0))));
  }

  @Test
  void aFileThatWasThereBeforeTheRunIsReplacedOnlyUnderItsExactName(@TempDir Path dir) throws IOException {
    // C9 and C10
    Path out = Files.createDirectories(dir.resolve("out"));
    Files.writeString(out.resolve("Flow.svg"), "old Flow");
    Files.writeString(out.resolve("same.svg"), "old same");
    Files.writeString(out.resolve("other.txt"), "untouched");
    CliFiles.Outcome r = render(dir, out, source(dir, "one.puml", "flow", "same"));
    assertEquals(List.of(), r.lines());
    assertEquals(0, r.status());
    assertEquals("image of one 2", images(out.resolve("same.svg")));
    assertEquals("untouched", Files.readString(out.resolve("other.txt")));
    List<String> files = listing(out);
    if (ignoresCase(out)) {
      // one file whose spelling is up to the file system (rule 5)
      assertEquals(3, files.size(), files.toString());
      String flow = files.stream().filter(f -> f.equalsIgnoreCase("flow.svg")).findFirst().orElseThrow();
      assertEquals("image of one 1", images(out.resolve(flow)));
    } else {
      assertEquals(List.of("Flow.svg", "flow.svg", "other.txt", "same.svg"), files);
      assertEquals("old Flow", Files.readString(out.resolve("Flow.svg")));
      assertEquals("image of one 1", images(out.resolve("flow.svg")));
    }
  }

  @Test
  void oneFileGivenUnderTwoCaseSpellingsIsOneSource(@TempDir Path dir) throws IOException {
    // C16, only where the folder ignores case
    assumeTrue(ignoresCase(dir), "the test folder is case-sensitive");
    Path out = dir.resolve("out");
    Path first = source(dir, "first.puml", "");
    CliFiles.Outcome r = render(dir, out, first, dir.resolve("FIRST.puml"));
    assertEquals(List.of(), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("FIRST.svg"), listing(out));
  }

  @Test
  void aSymbolicLinkAtTheTargetIsReplacedNotFollowed(@TempDir Path dir) throws IOException {
    // C11
    Path out = Files.createDirectories(dir.resolve("out"));
    Path keep = Files.writeString(dir.resolve("keep.svg"), "kept");
    try {
      Files.createSymbolicLink(out.resolve("same.svg"), Path.of("..", "keep.svg"));
    } catch (IOException | UnsupportedOperationException | SecurityException e) {
      assumeTrue(false, "symbolic links cannot be made here: " + e);
    }
    CliFiles.Outcome r = render(dir, out, source(dir, "one.puml", "same"));
    assertEquals(List.of(), r.lines());
    assertEquals(0, r.status());
    assertTrue(Files.isRegularFile(out.resolve("same.svg"), LinkOption.NOFOLLOW_LINKS));
    assertEquals("image of one 1", images(out.resolve("same.svg")));
    assertEquals("kept", Files.readString(keep));
    assertEquals(List.of("same.svg"), listing(out));
  }

  @Test
  void aDeviceNameIsRenamedOnEveryHost(@TempDir Path dir) throws IOException {
    // C14; the library makes the name portable since decision 1440, and the writer's own check stays (below)
    Path out = dir.resolve("out");
    CliFiles.Outcome r = render(dir, out, source(dir, "one.puml", "con"));
    assertEquals(List.of("one.puml:1: warning: The image name \"con\" is not allowed as a file name on every "
        + "platform; the image is named \"con_.svg\""), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("con_.svg"), listing(out));
    assertEquals("con.svg is a device name on Windows", ImageWriter.checkName(out, "con.svg"));
  }

  @Test
  void aDirectoryAtTheTargetIsRefused(@TempDir Path dir) throws IOException {
    // C15
    Path out = Files.createDirectories(dir.resolve("out"));
    Files.createDirectory(out.resolve("same.svg"));
    CliFiles.Outcome r = render(dir, out, source(dir, "one.puml", "same"));
    assertEquals(List.of("one.puml: error: cannot write same.svg: out/same.svg is a directory"), r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of("same.svg"), listing(out));
    assertTrue(Files.isDirectory(out.resolve("same.svg")));
  }

  @Test
  void theNameCheck(@TempDir Path dir) {
    boolean windows = dir.getFileSystem().getSeparator().equals("\\");
    for (String n : List.of("a/b.svg", "../x.svg", "con.svg", "Con .txt.svg", "com\u00b9.svg", "COM0.svg",
        "lpt0.svg", "conin$.svg", "CONOUT$.svg", "lpt\u00b3.svg", "aux", "NUL.tar.gz.svg", ".", "..", "")) {
      assertNotNull(ImageWriter.checkName(dir, n), n);
    }
    assertEquals("con.svg is a device name on Windows", ImageWriter.checkName(dir, "con.svg"));
    assertEquals(dir.resolve("a/b.svg") + " is not a plain file name in " + dir, ImageWriter.checkName(dir, "a/b.svg"));
    for (String n : List.of("C:x.svg", "C:_x.svg", "UseCase 1: ePRO.svg")) {
      assertEquals(windows, ImageWriter.checkName(dir, n) != null, n);
    }
    List<String> pass = new ArrayList<>(List.of("x.svg", "name with spaces.svg", "a.b.svg", "console.svg",
        "com10.svg", "lpt.svg", "conin.svg", ".uml-render-0123456789abcdef.tmp"));
    if (encodable("e\u0301")) {
      pass.add("e\u0301.svg");
    }
    for (String n : pass) {
      assertNull(ImageWriter.checkName(dir, n), n);
    }
  }

  /** Whether the host can hold these characters in a file name (its file-name encoding). */
  private static boolean encodable(String s) {
    String encoding = System.getProperty("sun.jnu.encoding");
    try {
      return encoding == null || Charset.forName(encoding).newEncoder().canEncode(s);
    } catch (IllegalArgumentException e) {
      return true;
    }
  }

  private static CliFiles.Outcome render(Path dir, Path out, Path... files) {
    return CliFiles.render(dir, FileOperations.SYSTEM, out, files);
  }

  private static String caseWarning(String file, String name, String earlier, String earlierName) {
    return file + ": warning: " + name + " replaces " + earlierName + " from " + earlier
        + "; the names differ only in case or Unicode normalisation";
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
    // a NUL is refused everywhere (name check 1); on Windows a ':' or '*' in an @startuml name is refused the same way
    ByteArrayOutputStream e = new ByteArrayOutputStream();
    PrintStream err = new PrintStream(e, true, StandardCharsets.UTF_8);
    ImageWriter writer = new ImageWriter(dir, FileOperations.SYSTEM, err);
    assertFalse(writer.write("one.puml", dir.resolve("one.puml"), "bad\0name.svg", new byte[] {1}));
    List<String> lines = e.toString(StandardCharsets.UTF_8).lines().toList();
    assertEquals(1, lines.size(), lines.toString());
    assertTrue(lines.get(0).startsWith("one.puml: error: cannot write bad\0name.svg: ")
        && lines.get(0).length() > "one.puml: error: cannot write bad\0name.svg: ".length(), lines.get(0));
    assertTrue(writer.write("one.puml", dir.resolve("one.puml"), "good.svg", new byte[] {1}));
    assertEquals(List.of("good.svg"), listing(dir));
    assertArrayEquals(new byte[] {1}, Files.readAllBytes(dir.resolve("good.svg")));
  }
}
