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

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.RenderedImage;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.Version;
import org.hl7.fhir.uml.source.SourceText;

/**
 * Command line entry point.
 *
 * <pre>
 * render &lt;file...&gt; [-o dir]   render each file's diagrams to SVG files in dir (default: the current directory)
 * --version                    print the version
 * </pre>
 *
 * Issues go to standard error as {@code file:line: severity: message}. Exit status: 0 when every file rendered without
 * an error, 1 when any issue is an error or a file could not be read or written, 2 for a usage error. Includes are
 * resolved relative to the including file and confined to the folder of the file given on the command line.
 */
public final class Main {

  private Main() {
  }

  public static void main(String[] args) {
    // the library never sets this; a launcher that owns the process does
    if (System.getProperty("java.awt.headless") == null) {
      System.setProperty("java.awt.headless", "true");
    }
    System.exit(run(args, System.out, System.err));
  }

  /** The whole program, with its streams passed in so it can be tested. Returns the exit status. */
  public static int run(String[] args, PrintStream out, PrintStream err) {
    if (args.length == 0 || args[0].equals("-h") || args[0].equals("--help") || args[0].equals("help")) {
      (args.length == 0 ? err : out).println(USAGE);
      return args.length == 0 ? 2 : 0;
    }
    if (args[0].equals("--version") || args[0].equals("version")) {
      out.println("java-uml-renderer " + Version.get());
      return 0;
    }
    if (!args[0].equals("render")) {
      err.println("Unknown command '" + args[0] + "'");
      err.println(USAGE);
      return 2;
    }
    List<InputFile> files = new ArrayList<>();
    Path outDir = Path.of(".");
    for (int i = 1; i < args.length; i++) {
      String a = args[i];
      if (a.equals("-o") || a.equals("--output")) {
        if (i + 1 >= args.length) {
          err.println(a + " needs a directory");
          return 2;
        }
        outDir = Path.of(args[++i]);
      } else if (a.startsWith("-") && a.length() > 1) {
        err.println("Unknown option '" + a + "'");
        return 2;
      } else {
        files.add(new InputFile(a, Path.of(a)));
      }
    }
    if (files.isEmpty()) {
      err.println("render needs at least one file");
      err.println(USAGE);
      return 2;
    }
    return render(files, outDir, err);
  }

  /**
   * Writes one image; returns null, or why it could not be written. A name the file system cannot hold (Windows
   * refuses {@code :}, {@code *}, {@code ?} and others in a file name) is reported like any other write failure and
   * does not stop the run (decision 1397).
   */
  static String write(Path outDir, String name, byte[] bytes) {
    try {
      Files.write(outDir.resolve(name), bytes);
      return null;
    } catch (IOException | InvalidPathException e) {
      return e.getMessage();
    }
  }

  private record InputFile(String argument, Path path) {
  }

  private record WrittenImage(String name, String argument, Path source) {
  }

  private static int render(List<InputFile> files, Path outDir, PrintStream err) {
    int status = 0;
    try {
      Files.createDirectories(outDir);
    } catch (IOException e) {
      err.println("Cannot create " + outDir + ": " + e.getMessage());
      return 1;
    }
    Map<String, LinkedHashMap<String, WrittenImage>> written = new HashMap<>();
    for (InputFile input : files) {
      Path file = input.path();
      String argument = input.argument();
      String text;
      try {
        text = SourceText.decode(Files.readAllBytes(file));
      } catch (IOException e) {
        err.println(argument + ": error: cannot read the file: " + e.getMessage());
        status = 1;
        continue;
      }
      Path source = file.toAbsolutePath().normalize();
      Path root = source.getParent();
      String name = file.getFileName().toString();
      UmlRenderer renderer = UmlRenderer.builder().includeResolver(new FolderIncludeResolver(root)).build();
      RenderResult result = renderer.render(RenderRequest.of(text).sourceName(name));
      for (RenderedImage image : result.images()) {
        String problem = write(outDir, image.name(), image.bytes());
        if (problem != null) {
          err.println(argument + ": error: cannot write " + image.name() + ": " + problem);
          status = 1;
          continue;
        }
        String key = image.name().toLowerCase(Locale.ROOT);
        Map<String, WrittenImage> spellings = written.computeIfAbsent(key, ignored -> new LinkedHashMap<>());
        WrittenImage earlier = previousWrite(spellings, image.name(), source);
        if (earlier != null) {
          Issue warning = Issue.warning(argument, 0, replacementWarning(image.name(), earlier));
          err.println(format(argument, name, warning));
        }
        // Keep the latest write for each exact spelling, in write order.
        spellings.remove(image.name());
        spellings.put(image.name(), new WrittenImage(image.name(), argument, source));
      }
      for (Issue issue : result.issues()) {
        err.println(format(argument, name, issue));
        if (issue.isError()) {
          status = 1;
        }
      }
    }
    return status;
  }

  private static WrittenImage previousWrite(Map<String, WrittenImage> spellings, String name, Path source) {
    WrittenImage exact = spellings.get(name);
    if (exact != null && !exact.source().equals(source)) {
      return exact;
    }
    for (WrittenImage earlier : spellings.values()) {
      if (!earlier.source().equals(source)) {
        return earlier;
      }
    }
    return null;
  }

  private static String replacementWarning(String name, WrittenImage earlier) {
    if (name.equals(earlier.name())) {
      return name + " replaces the image of the same name from " + earlier.argument();
    }
    return name + " and " + earlier.name() + " from " + earlier.argument()
        + " differ only in case; on a case-insensitive file system the later replaces the earlier";
  }

  private static String format(String argument, String name, Issue i) {
    String where = i.file().isEmpty() || i.file().equals(name) ? argument : i.file();
    return where + (i.line() > 0 ? ":" + i.line() : "") + ": "
        + (i.isError() ? "error" : "warning") + ": " + i.message();
  }

  private static final String USAGE = "Usage: render <file...> [-o dir]\n" + "       --version";
}
