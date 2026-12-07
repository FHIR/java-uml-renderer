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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.utilities.filesystem.ManagedFileAccess;
import org.hl7.fhir.utilities.filesystem.ManagedFileAccess.FileAccessPolicy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.api.io.TempDir;

/**
 * Every file the command line touches goes through {@link ManagedFileAccess} (decision 1438): under a policy that
 * refuses all access it reads, creates and writes nothing, and its source has no file system call outside the
 * reviewed, gated call sites.
 */
@Isolated("sets the process-wide file access policy")
class ManagedFilesTest {

  private static final String SOURCE = "@startuml\nclass A\n@enduml\n";

  @TempDir
  Path dir;

  private FileAccessPolicy previous;

  @BeforeEach
  void savePolicy() {
    previous = ManagedFileAccess.getAccessPolicy();
  }

  @AfterEach
  void restorePolicy() {
    ManagedFileAccess.setAccessPolicy(previous);
  }

  private record Outcome(int status, String err) {
  }

  private static Outcome run(String... args) {
    ByteArrayOutputStream e = new ByteArrayOutputStream();
    PrintStream err = new PrintStream(e, true, StandardCharsets.UTF_8);
    int status = Main.run(args, err, err);
    return new Outcome(status, e.toString(StandardCharsets.UTF_8));
  }

  @Test
  void directIsTheDefaultAndRenders() throws IOException {
    assertEquals(FileAccessPolicy.DIRECT, ManagedFileAccess.getAccessPolicy());
    Path src = Files.writeString(dir.resolve("a.puml"), SOURCE);
    Path out = dir.resolve("out");
    Outcome o = run("render", src.toString(), "-o", out.toString());
    assertEquals(0, o.status(), o.err());
    assertTrue(Files.isRegularFile(out.resolve("a.svg")));
  }

  @Test
  void prohibitedCreatesNoOutputFolder() throws IOException {
    Path src = Files.writeString(dir.resolve("a.puml"), SOURCE);
    Path out = dir.resolve("out");
    ManagedFileAccess.setAccessPolicy(FileAccessPolicy.PROHIBITED);
    Outcome o = run("render", src.toString(), "-o", out.toString());
    assertEquals(1, o.status());
    assertEquals("Cannot create " + out + ": Access to files is not allowed by local security policy",
        o.err().strip());
    assertFalse(Files.exists(out));
  }

  /**
   * The output folder comes first, so the run stops there and never reads the source or writes an image. Under
   * {@code MANAGED} without an accessor the real class, like the stand-in, throws a {@link NullPointerException}; the
   * gate reports it as an IO error.
   */
  @Test
  void refusingPoliciesStopAnExistingOutputFolder() throws IOException {
    Path src = Files.writeString(dir.resolve("a.puml"), SOURCE);
    Path out = Files.createDirectory(dir.resolve("out"));
    ManagedFileAccess.setAccessPolicy(FileAccessPolicy.MANAGED);
    Outcome managed = run("render", src.toString(), "-o", out.toString());
    ManagedFileAccess.setAccessPolicy(FileAccessPolicy.PROHIBITED);
    Outcome prohibited = run("render", src.toString(), "-o", out.toString());
    assertEquals(new Outcome(1, "Cannot create " + out
        + ": Access to files failed under the MANAGED file access policy (NullPointerException)"),
        new Outcome(managed.status(), managed.err().strip()));
    assertEquals(new Outcome(1, "Cannot create " + out + ": Access to files is not allowed by local security policy"),
        new Outcome(prohibited.status(), prohibited.err().strip()));
    try (Stream<Path> files = Files.list(out)) {
      assertEquals(0, files.count());
    }
  }

  @Test
  void prohibitedStopsTheImageWriter() throws IOException {
    ManagedFileAccess.setAccessPolicy(FileAccessPolicy.PROHIBITED);
    for (Path p : List.of(dir.resolve("x.svg"), dir)) {
      assertThrows(IOException.class, () -> FileOperations.SYSTEM.createNew(p));
      assertThrows(IOException.class, () -> FileOperations.SYSTEM.delete(p));
      assertThrows(IOException.class, () -> FileOperations.SYSTEM.readAttributes(p));
      assertThrows(IOException.class, () -> FileOperations.SYSTEM.openForReading(p));
      assertThrows(IOException.class, () -> FileOperations.SYSTEM.move(p, dir.resolve("y.svg")));
    }
    try (Stream<Path> files = Files.list(dir)) {
      assertEquals(0, files.count());
    }
  }

  @Test
  void prohibitedRefusesIncludes() throws IOException {
    Files.writeString(dir.resolve("inc.iuml"), "class B\n");
    FolderIncludeResolver resolver = new FolderIncludeResolver(dir);
    assertTrue(resolver.resolve("a.puml", "inc.iuml").isFound());
    ManagedFileAccess.setAccessPolicy(FileAccessPolicy.PROHIBITED);
    IncludeResolver.Result r = resolver.resolve("a.puml", "inc.iuml");
    assertTrue(r.isRefused());
    assertEquals("Access to files is not allowed by local security policy", r.refusal());
  }

  @Test
  void includesOutsideTheFolderAreRefusedBeforeAnyLookup() throws IOException {
    Path sub = Files.createDirectory(dir.resolve("sub"));
    FolderIncludeResolver resolver = new FolderIncludeResolver(sub);
    ManagedFileAccess.setAccessPolicy(FileAccessPolicy.PROHIBITED);
    for (String target : List.of("../missing.iuml", dir.resolve("missing.iuml").toString(), "x/../../missing.iuml")) {
      IncludeResolver.Result r = resolver.resolve("a.puml", target);
      assertTrue(r.isRefused(), target);
      assertEquals("the file is outside the folder of the diagram", r.refusal(), target);
    }
  }

  /**
   * File system calls in the command line's main source: each listed one was reviewed to take a path that went
   * through {@link ManagedPaths#gate} on the same line (decision 1438). A new call fails this test; gate it, then list it.
   */
  private static final List<String> REVIEWED_CALLS = List.of(
      "FileOperations.java: return Files.newByteChannel(ManagedPaths.gate(path), StandardOpenOption.CREATE_NEW, "
          + "StandardOpenOption.WRITE);",
      "FileOperations.java: Files.move(ManagedPaths.gate(source), ManagedPaths.gate(target), options);",
      "FileOperations.java: Files.delete(ManagedPaths.gate(path));",
      "FileOperations.java: return Files.readAttributes(ManagedPaths.gate(path), BasicFileAttributes.class, "
          + "LinkOption.NOFOLLOW_LINKS);",
      "FileOperations.java: return Files.newInputStream(ManagedPaths.gate(path), StandardOpenOption.READ, "
          + "LinkOption.NOFOLLOW_LINKS);",
      "FolderIncludeResolver.java: Path realRoot = gate(root).toRealPath();",
      "FolderIncludeResolver.java: if (!Files.isRegularFile(gate(p))) {",
      "FolderIncludeResolver.java: Path real = gate(p).toRealPath();",
      "FolderIncludeResolver.java: SourceText.decode(Files.readAllBytes(gate(real))));",
      "ImageWriter.java: return Files.isSameFile(ManagedPaths.gate(a), ManagedPaths.gate(b));",
      "Main.java: Files.createDirectories(ManagedPaths.gate(outDir));",
      "Main.java: text = SourceText.decode(Files.readAllBytes(ManagedPaths.gate(file)));");

  /**
   * A call that reaches the file system, the network or a process, by its name; comments and ordinary imports are
   * skipped, and a static import of a file API counts as a call.
   */
  private static final Pattern FILE_SYSTEM_CALL = Pattern.compile("\\bFiles\\s*(\\.|::)|\\.toRealPath\\("
      + "|\\.toFile\\(|\\.toUri\\(|\\.register\\(|\\bFileSystems?\\b|\\bFileChannel\\b"
      + "|\\bnew (File|FileInputStream|FileOutputStream|FileReader|FileWriter|RandomAccessFile|PrintWriter)\\("
      + "|\\bgetResource|\\bClassLoader\\b|\\bjava\\.net\\.|\\bURL\\b|\\bURI\\b|\\bSocket\\b"
      + "|\\bProcessBuilder\\b|\\bProcessHandle\\b|\\bRuntime\\.getRuntime\\(");

  private static final Pattern STATIC_FILE_IMPORT = Pattern.compile("^import static java\\.(nio|io|net)\\.");

  @Test
  void everyFileSystemCallIsGated() throws IOException {
    Path main = Path.of("src", "main", "java", "org", "hl7", "fhir", "uml");
    List<String> found = new ArrayList<>();
    try (Stream<Path> files = Files.walk(main)) {
      for (Path f : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
        for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
          String code = line.strip();
          if (STATIC_FILE_IMPORT.matcher(code).find()) {
            found.add(f.getFileName() + ": " + code);
            continue;
          }
          if (code.startsWith("*") || code.startsWith("/*") || code.startsWith("//") || code.startsWith("import ")) {
            continue;
          }
          Matcher m = FILE_SYSTEM_CALL.matcher(code);
          if (m.find()) {
            found.add(f.getFileName() + ": " + code);
          }
        }
      }
    }
    assertEquals(REVIEWED_CALLS, found);
    for (String call : found) {
      assertTrue(call.contains("gate("), "not gated on its own line: " + call);
    }
  }
}
