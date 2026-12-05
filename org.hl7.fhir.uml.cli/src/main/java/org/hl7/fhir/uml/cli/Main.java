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
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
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
 * render [options] &lt;file...&gt;   render each file's diagrams to SVG files
 * --version                    print the version
 * --help                       print the usage, with every option
 * </pre>
 *
 * The options of {@code render} set the library's request (decision 1423): {@code -o dir} (default: the current
 * directory), {@code --built-in-font-metrics}, {@code --clock <instant>} (the instant {@code %date()} prints) and one
 * option for each {@link Limits} setting, named after it ({@code --max-id-chars <n>}, {@code --layout-budget
 * <duration>}, ...). Without them each file gets the library's default request.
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
    Settings settings = new Settings();
    for (int i = 1; i < args.length; i++) {
      String a = args[i];
      if (a.equals("-o") || a.equals("--output")) {
        if (i + 1 >= args.length) {
          err.println(a + " needs a directory");
          return 2;
        }
        outDir = Path.of(args[++i]);
      } else if (a.equals("--built-in-font-metrics")) {
        settings.builtInFontMetrics = true;
      } else if (a.equals("--clock") || LIMIT_OPTIONS.containsKey(a)) {
        if (i + 1 >= args.length) {
          err.println(a + " needs " + valueOf(a));
          return 2;
        }
        String value = args[++i];
        if (!settings.set(a, value)) {
          err.println(a + " needs " + valueOf(a) + ", not '" + value + "'");
          return 2;
        }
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
    return render(files, outDir, settings, err);
  }

  private static final String CLOCK_VALUE = "an ISO-8601 instant such as 2026-01-01T00:00:00Z";
  private static final String COUNT_VALUE = "a positive whole number";
  private static final String DURATION_VALUE = "a positive duration such as 500ms, 10s, 2m or PT1M30S";

  /** What the value of a valued option is, for its messages. */
  private static String valueOf(String option) {
    if (option.equals("--clock")) {
      return CLOCK_VALUE;
    }
    return LIMIT_OPTIONS.get(option).withCount() != null ? COUNT_VALUE : DURATION_VALUE;
  }

  /**
   * One option per {@link Limits} setting, named after the setting ({@code maxIdChars} is {@code --max-id-chars}).
   * Exactly one of {@code withCount} and {@code withDuration} is set.
   */
  private record LimitOption(String name, String help, Function<Limits, Object> current,
      BiFunction<Limits, Integer, Limits> withCount, BiFunction<Limits, Duration, Limits> withDuration) {
  }

  /** The limit options, in the order the usage lists them. */
  private static final Map<String, LimitOption> LIMIT_OPTIONS = new LinkedHashMap<>();

  static {
    for (LimitOption o : List.of(
        count("--max-source-chars", "characters in the source and in each included file", Limits::maxSourceChars,
            Limits::withMaxSourceChars),
        count("--max-expanded-lines", "lines of a diagram after includes", Limits::maxExpandedLines,
            Limits::withMaxExpandedLines),
        count("--max-expanded-chars", "characters of a block after includes and macros", Limits::maxExpandedChars,
            Limits::withMaxExpandedChars),
        count("--max-id-chars", "characters of the class and object ids of a block", Limits::maxIdChars,
            Limits::withMaxIdChars),
        count("--max-include-depth", "nesting of includes", Limits::maxIncludeDepth, Limits::withMaxIncludeDepth),
        count("--max-elements", "participants, classes, messages and the like", Limits::maxElements,
            Limits::withMaxElements),
        count("--max-nesting-depth", "nested packages, groups, composite states", Limits::maxNestingDepth,
            Limits::withMaxNestingDepth),
        count("--max-macro-depth", "nested procedure and function calls", Limits::maxMacroDepth,
            Limits::withMaxMacroDepth),
        count("--max-macro-steps", "preprocessor work for the whole source", Limits::maxMacroSteps,
            Limits::withMaxMacroSteps),
        count("--max-output-chars", "characters of one SVG", Limits::maxOutputChars, Limits::withMaxOutputChars),
        new LimitOption("--layout-budget", "wall-clock time for the whole source",
            l -> formatDuration(l.layoutBudget()), null, Limits::withLayoutBudget))) {
      LIMIT_OPTIONS.put(o.name(), o);
    }
  }

  private static LimitOption count(String name, String help, Function<Limits, Object> current,
      BiFunction<Limits, Integer, Limits> with) {
    return new LimitOption(name, help, current, with, null);
  }

  /** What the options of {@code render} set in the library's request; null and false keep the library's defaults. */
  static final class Settings {
    boolean builtInFontMetrics;
    Clock clock;
    Limits limits;

    /** Sets a valued option; false when the value is not valid for it. */
    boolean set(String option, String value) {
      if (option.equals("--clock")) {
        Instant instant = parseInstant(value);
        if (instant != null) {
          clock = Clock.fixed(instant, ZoneOffset.UTC);
        }
        return instant != null;
      }
      LimitOption o = LIMIT_OPTIONS.get(option);
      Limits base = limits == null ? Limits.defaults() : limits;
      if (o.withCount() != null) {
        Integer n = parseCount(value);
        if (n != null) {
          limits = o.withCount().apply(base, n);
        }
        return n != null;
      }
      Duration d = parseDuration(value);
      if (d != null) {
        limits = o.withDuration().apply(base, d);
      }
      return d != null;
    }

    /** The library request for one file: the default request when no option was given. */
    RenderRequest request(String text, String name) {
      RenderRequest request = RenderRequest.of(text).sourceName(name);
      if (limits != null) {
        request = request.limits(limits);
      }
      if (clock != null) {
        request = request.clock(clock);
      }
      if (builtInFontMetrics) {
        request = request.builtInFontMetrics(true);
      }
      return request;
    }
  }

  private static Instant parseInstant(String value) {
    try {
      return Instant.parse(value);
    } catch (DateTimeException e) {
      return null;
    }
  }

  /** The value when it is a positive whole number that fits an {@code int}, else null. */
  static Integer parseCount(String value) {
    if (!value.matches("[0-9]{1,10}")) {
      return null;
    }
    long n = Long.parseLong(value);
    return n > 0 && n <= Integer.MAX_VALUE ? Integer.valueOf((int) n) : null;
  }

  /**
   * The value when it is a positive duration, else null: a whole number followed by {@code ms}, {@code s} or
   * {@code m}, or an ISO-8601 duration ({@code PT1M30S}, as {@link Duration#parse} reads it).
   */
  static Duration parseDuration(String value) {
    try {
      Duration d;
      if (value.matches("[0-9]{1,18}ms")) {
        d = Duration.ofMillis(Long.parseLong(value.substring(0, value.length() - 2)));
      } else if (value.matches("[0-9]{1,18}s")) {
        d = Duration.ofSeconds(Long.parseLong(value.substring(0, value.length() - 1)));
      } else if (value.matches("[0-9]{1,18}m")) {
        d = Duration.ofMinutes(Long.parseLong(value.substring(0, value.length() - 1)));
      } else if (value.matches("[Pp].+")) {
        d = Duration.parse(value);
      } else {
        return null;
      }
      return d.isNegative() || d.isZero() ? null : d;
    } catch (DateTimeException | ArithmeticException e) {
      return null;
    }
  }

  /** A duration as the usage shows it: whole seconds when it is a whole number of them, else ISO-8601. */
  private static String formatDuration(Duration d) {
    return d.getNano() == 0 && d.getSeconds() > 0 ? d.getSeconds() + "s" : d.toString();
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

  private static int render(List<InputFile> files, Path outDir, Settings settings, PrintStream err) {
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
      RenderResult result = renderer.render(settings.request(text, name));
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

  private static final String USAGE = usage();

  private static String usage() {
    StringBuilder b = new StringBuilder();
    b.append("Usage: render [options] <file...>\n");
    b.append("       --version\n");
    b.append("       --help\n");
    b.append("\n");
    b.append("Options of render (anywhere after 'render'; a repeated option keeps its last value):\n");
    option(b, "-o, --output <dir>", "write the SVG files to dir (default: the current directory)");
    option(b, "--built-in-font-metrics", "measure text with the bundled font tables, not the host's fonts");
    option(b, "--clock <instant>", "the instant %date() prints, ISO-8601, shown in UTC,");
    option(b, "", "e.g. 2026-01-01T00:00:00Z (default: the system clock)");
    b.append("\n");
    b.append("Limits (exceeding one is an error and no image; default in brackets):\n");
    for (LimitOption o : LIMIT_OPTIONS.values()) {
      option(b, o.name() + (o.withCount() != null ? " <n>" : " <duration>"),
          o.help() + " [" + o.current().apply(Limits.defaults()) + "]");
    }
    b.append("  <n> is a positive whole number; <duration> is a whole number followed by ms, s or m,\n");
    b.append("  or an ISO-8601 duration such as PT1M30S");
    return b.toString();
  }

  private static void option(StringBuilder b, String name, String help) {
    b.append("  ").append(name).append(" ".repeat(Math.max(1, 30 - name.length()))).append(help).append('\n');
  }
}
