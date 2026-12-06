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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.ByteBuffer;
import java.nio.channels.WritableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Shared helpers of the command line's image-writing tests (docs/spec/image-names.md 8.4 and 8.6). */
final class CliFiles {

  static final String TEMPORARY = ".uml-render-<random>.tmp";

  private CliFiles() {
  }

  record Outcome(int status, List<String> lines) {
  }

  /** Runs {@code render <files> -o out} with the given file operations; diagnostics with {@link #shorten} applied. */
  static Outcome render(Path dir, FileOperations ops, Path out, Path... files) {
    List<String> args = new ArrayList<>(List.of("render"));
    for (Path f : files) {
      args.add(f.toString());
    }
    args.add("-o");
    args.add(out.toString());
    ByteArrayOutputStream e = new ByteArrayOutputStream();
    PrintStream err = new PrintStream(e, true, StandardCharsets.UTF_8);
    int status = Main.run(args.toArray(String[]::new), err, err, ops);
    return new Outcome(status, e.toString(StandardCharsets.UTF_8).lines().map(l -> shorten(dir, l)).toList());
  }

  /** A diagnostic with the test folder dropped, {@code /} as the separator and temporary names as {@link #TEMPORARY}. */
  static String shorten(Path dir, String line) {
    return line.replace(dir + File.separator, "").replace(File.separatorChar, '/')
        .replaceAll("\\.uml-render-[0-9a-f]{16}\\.tmp", TEMPORARY);
  }

  /** A source with one block per name; each block's message is {@code image of <stem> <n>} (n from 1). */
  static Path source(Path dir, String file, String... names) throws IOException {
    String base = Path.of(file).getFileName().toString();
    String stem = base.substring(0, base.indexOf('.'));
    StringBuilder text = new StringBuilder();
    for (int i = 0; i < names.length; i++) {
      text.append("@startuml").append(names[i].isEmpty() ? "" : " " + names[i]).append("\nA -> B : image of ")
          .append(stem).append(' ').append(i + 1).append("\n@enduml\n");
    }
    Path path = dir.resolve(file);
    Files.createDirectories(path.getParent());
    return Files.writeString(path, text, StandardCharsets.UTF_8);
  }

  /** The names in the folder, sorted, with temporary names as {@link #TEMPORARY}. */
  static List<String> listing(Path folder) throws IOException {
    try (Stream<Path> s = Files.list(folder)) {
      return s.map(p -> p.getFileName().toString().replaceAll("^\\.uml-render-[0-9a-f]{16}\\.tmp$", TEMPORARY))
          .sorted().toList();
    }
  }

  /** The temporary files in the folder. */
  static List<Path> temporaryFiles(Path folder) throws IOException {
    try (Stream<Path> s = Files.list(folder)) {
      return s.filter(p -> p.getFileName().toString().startsWith(ImageWriter.TEMPORARY_PREFIX)).sorted().toList();
    }
  }

  /** The {@code image of <stem> <n>} messages in the file, joined with {@code +}. */
  static String images(Path file) throws IOException {
    String svg = Files.readString(file, StandardCharsets.UTF_8);
    List<String> found = new ArrayList<>();
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("image of [a-z]+ [0-9]+").matcher(svg);
    while (m.find()) {
      found.add(m.group());
    }
    return String.join("+", found);
  }

  /**
   * Whether the folder's file system ignores case, probed by creating a file and looking it up under another case
   * (not by the OS name).
   */
  static boolean ignoresCase(Path folder) throws IOException {
    Path probe = Files.createTempFile(folder, "case-probe-", ".tmp");
    try {
      String n = probe.getFileName().toString();
      return Files.exists(folder.resolve(n.toUpperCase(Locale.ROOT)));
    } finally {
      Files.delete(probe);
    }
  }

  /**
   * File operations that record every call and run the test's hooks before and after it; with {@code noFileKeys}
   * the attributes report no file key (as on Windows).
   */
  static final class Ops implements FileOperations {

    /** One call: the operation and its paths ({@code b} is null except for a move). */
    record Call(String op, Path a, Path b) {

      /** Whether the call is {@code op} on files of these names; {@code "T"} is any temporary file, null any file. */
      boolean is(String operation, String aName, String bName) {
        return op.equals(operation) && matches(a, aName) && (bName == null || b != null && matches(b, bName));
      }

      private static boolean matches(Path p, String name) {
        if (name == null) {
          return true;
        }
        String n = p.getFileName().toString();
        return name.equals("T") ? n.startsWith(ImageWriter.TEMPORARY_PREFIX) : n.equals(name);
      }
    }

    interface Hook {
      void run(Call call) throws IOException;
    }

    private interface Action<T> {
      T run() throws IOException;
    }

    final List<Call> calls = new ArrayList<>();
    Hook before = c -> {
    };
    Hook after = c -> {
    };
    boolean noFileKeys;

    /** How many calls so far are {@code op} on files of these names. */
    long count(String op, String aName, String bName) {
      return calls.stream().filter(c -> c.is(op, aName, bName)).count();
    }

    private <T> T call(String op, Path a, Path b, Action<T> action) throws IOException {
      Call c = new Call(op, a, b);
      calls.add(c);
      before.run(c);
      T result = action.run();
      after.run(c);
      return result;
    }

    /** The channel records its writes and its close as calls {@code write} and {@code close} on the file. */
    @Override
    public WritableByteChannel createNew(Path path) throws IOException {
      WritableByteChannel channel = call("createNew", path, null, () -> SYSTEM.createNew(path));
      return new WritableByteChannel() {
        @Override
        public int write(ByteBuffer src) throws IOException {
          return call("write", path, null, () -> channel.write(src));
        }

        @Override
        public boolean isOpen() {
          return channel.isOpen();
        }

        @Override
        public void close() throws IOException {
          call("close", path, null, () -> {
            channel.close();
            return null;
          });
        }
      };
    }

    @Override
    public void move(Path source, Path target, CopyOption... options) throws IOException {
      call("move", source, target, () -> {
        SYSTEM.move(source, target, options);
        return null;
      });
    }

    @Override
    public void delete(Path path) throws IOException {
      call("delete", path, null, () -> {
        SYSTEM.delete(path);
        return null;
      });
    }

    @Override
    public BasicFileAttributes readAttributes(Path path) throws IOException {
      BasicFileAttributes a = call("readAttributes", path, null, () -> SYSTEM.readAttributes(path));
      return noFileKeys ? new WithoutKey(a) : a;
    }

    @Override
    public InputStream openForReading(Path path) throws IOException {
      return call("openForReading", path, null, () -> SYSTEM.openForReading(path));
    }
  }

  /** Attributes that report no file key. */
  private record WithoutKey(BasicFileAttributes a) implements BasicFileAttributes {
    @Override
    public FileTime lastModifiedTime() {
      return a.lastModifiedTime();
    }

    @Override
    public FileTime lastAccessTime() {
      return a.lastAccessTime();
    }

    @Override
    public FileTime creationTime() {
      return a.creationTime();
    }

    @Override
    public boolean isRegularFile() {
      return a.isRegularFile();
    }

    @Override
    public boolean isDirectory() {
      return a.isDirectory();
    }

    @Override
    public boolean isSymbolicLink() {
      return a.isSymbolicLink();
    }

    @Override
    public boolean isOther() {
      return a.isOther();
    }

    @Override
    public long size() {
      return a.size();
    }

    @Override
    public Object fileKey() {
      return null;
    }
  }
}
