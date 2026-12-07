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
import java.nio.file.Path;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.hl7.fhir.uml.IdPrefix;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.RenderBudget;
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
 * {@code --total-budget <duration>} bounds all files of the run together, {@code --id-prefix off|auto|<prefix>} sets
 * how image ids are prefixed. Without {@code --clock}, a {@code SOURCE_DATE_EPOCH} environment variable (whole seconds
 * since 1970, the reproducible-builds convention) fixes the instant {@code %date()} prints.
 *
 * Issues go to standard error as {@code file:line: severity: message}, with paths under the folder the command started
 * in written relative to it. Exit status: 0 when every file rendered without
 * an error, 1 when any issue is an error or a file could not be read or written, 2 for a usage error. Includes are
 * resolved relative to the including file and confined to the folder of the file given on the command line.
 *
 * Images are written in argument order, and a later image replaces an earlier one with the same name ignoring case
 * and Unicode normalisation, with a warning when it comes from another file ({@link ImageWriter},
 * docs/spec/image-names.md 8.4).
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
    return run(args, out, err, FileOperations.SYSTEM);
  }

  /** {@link #run(String[], PrintStream, PrintStream)} with the image writer's file operations passed in (tests). */
  static int run(String[] args, PrintStream out, PrintStream err, FileOperations fileOperations) {
    return run(args, out, err, fileOperations, System.getenv(), Path.of(""));
  }

  /**
   * {@link #run(String[], PrintStream, PrintStream, FileOperations)} with the environment and the start folder passed in
   * (tests). Diagnostics write paths under {@code start} relative to it (decision 1440).
   */
  static int run(String[] args, PrintStream out, PrintStream rawErr, FileOperations fileOperations,
      Map<String, String> env, Path start) {
    PrintStream err = new RelativePaths(start).around(rawErr);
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
    Parsed parsed = parseRender(args);
    if (parsed.error() != null) {
      err.println(parsed.error());
      return 2;
    }
    if (parsed.files().isEmpty()) {
      err.println("render needs at least one file");
      err.println(USAGE);
      return 2;
    }
    String epoch = parsed.settings().clock == null ? env.get(SOURCE_DATE_EPOCH) : null;
    if (epoch != null) {
      Instant instant = parseEpoch(epoch);
      if (instant == null) {
        err.println(SOURCE_DATE_EPOCH + " needs whole seconds since 1970-01-01T00:00:00Z, up to the year 9999, not '"
            + epoch + "'");
        return 2;
      }
      parsed.settings().clock = Clock.fixed(instant, ZoneOffset.UTC);
    }
    return render(parsed.files(), parsed.outDir(), parsed.settings(), err, fileOperations);
  }

  /** The reproducible-builds variable that fixes the build's time when {@code --clock} is not given (decision 1441). */
  static final String SOURCE_DATE_EPOCH = "SOURCE_DATE_EPOCH";

  /** The instant of a {@code SOURCE_DATE_EPOCH} value: decimal digits, at most {@link #LATEST_CLOCK}; else null. */
  static Instant parseEpoch(String value) {
    String d = digits(value.strip());
    if (d == null || d.length() > 12) {
      return null;
    }
    Instant instant = Instant.ofEpochSecond(Long.parseLong(d));
    return instant.isAfter(LATEST_CLOCK) ? null : instant;
  }

  /** The arguments of {@code render}, or the usage error (then the other components are not to be used). */
  record Parsed(List<InputFile> files, Path outDir, Settings settings, String error) {
  }

  /** Reads the arguments after {@code render} ({@code args[0]}). */
  static Parsed parseRender(String[] args) {
    List<InputFile> files = new ArrayList<>();
    Path outDir = Path.of(".");
    Settings settings = new Settings();
    for (int i = 1; i < args.length; i++) {
      String a = args[i];
      String error = null;
      if (a.equals("-o") || a.equals("--output")) {
        if (i + 1 >= args.length) {
          error = a + " needs a directory";
        } else {
          outDir = Path.of(args[++i]);
        }
      } else if (a.equals("--built-in-font-metrics")) {
        settings.builtInFontMetrics = true;
      } else if (a.equals("--clock") || a.equals("--total-budget") || a.equals("--id-prefix")
          || LIMIT_OPTIONS.containsKey(a)) {
        if (i + 1 >= args.length) {
          error = a + " needs " + valueOf(a);
        } else {
          String value = args[++i];
          if (!settings.set(a, value)) {
            error = a + " needs " + valueOf(a) + ", not '" + value + "'";
          }
        }
      } else if (a.startsWith("-") && a.length() > 1) {
        error = "Unknown option '" + a + "'";
      } else {
        files.add(new InputFile(a, Path.of(a)));
      }
      if (error != null) {
        return new Parsed(List.of(), outDir, settings, error);
      }
    }
    return new Parsed(files, outDir, settings, null);
  }

  private static final String CLOCK_VALUE = "an ISO-8601 instant in the years 1583 to 9999, such as 2026-01-01T00:00:00Z";
  private static final String COUNT_VALUE = "a positive whole number up to 2147483647";
  private static final String ID_PREFIX_VALUE = "off, auto, or a prefix of ASCII letters, digits, _ and - that starts "
      + "with a letter or _";
  private static final String DURATION_VALUE = "a positive duration such as 500ms, 10s, 2m or PT1M30S";

  /**
   * The instants {@code --clock} accepts. {@code %date()} formats with {@code java.text.SimpleDateFormat}, whose
   * calendar is Julian before 15 October 1582 (so an earlier instant prints another day than its ISO-8601 form) and
   * whose {@code java.util.Date} cannot hold an instant past about the year 292,278,994 (the call is then left as
   * text). Years 1583 to 9999 print as the ISO-8601 instant does, with four-digit years.
   */
  static final Instant EARLIEST_CLOCK = Instant.parse("1583-01-01T00:00:00Z");
  static final Instant LATEST_CLOCK = Instant.parse("9999-12-31T23:59:59.999999999Z");

  /** What the value of a valued option is, for its messages. */
  private static String valueOf(String option) {
    if (option.equals("--clock")) {
      return CLOCK_VALUE;
    }
    if (option.equals("--id-prefix")) {
      return ID_PREFIX_VALUE;
    }
    if (option.equals("--total-budget")) {
      return DURATION_VALUE;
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
        count("--max-elements", "diagram elements, including JSON and YAML values", Limits::maxElements,
            Limits::withMaxElements),
        count("--max-nesting-depth", "nesting levels of diagram structures", Limits::maxNestingDepth,
            Limits::withMaxNestingDepth),
        count("--max-macro-depth", "nested procedure and function calls", Limits::maxMacroDepth,
            Limits::withMaxMacroDepth),
        count("--max-macro-steps", "preprocessor work for the whole source", Limits::maxMacroSteps,
            Limits::withMaxMacroSteps),
        count("--max-output-chars", "characters of a complete SVG image", Limits::maxOutputChars,
            Limits::withMaxOutputChars),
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
    /** {@code --total-budget}: one budget for the whole run, started when rendering starts (decision 1441). */
    Duration totalBudget;
    IdPrefix idPrefix;

    /** Sets a valued option; false when the value is not valid for it. */
    boolean set(String option, String value) {
      if (option.equals("--total-budget")) {
        totalBudget = parseDuration(value);
        return totalBudget != null;
      }
      if (option.equals("--id-prefix")) {
        idPrefix = parseIdPrefix(value);
        return idPrefix != null;
      }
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
    RenderRequest request(String text, String name, RenderBudget budget) {
      RenderRequest request = RenderRequest.of(text).sourceName(name);
      if (budget != null) {
        request = request.budget(budget);
      }
      if (idPrefix != null) {
        request = request.idPrefix(idPrefix);
      }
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

  /** {@code off}, {@code auto} or a valid {@link IdPrefix#of prefix}; null otherwise. */
  static IdPrefix parseIdPrefix(String value) {
    if (value.equals("off")) {
      return IdPrefix.off();
    }
    if (value.equals("auto")) {
      return IdPrefix.auto();
    }
    try {
      return IdPrefix.of(value);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  /** The value when it is an ISO-8601 instant from {@link #EARLIEST_CLOCK} to {@link #LATEST_CLOCK}, else null. */
  static Instant parseInstant(String value) {
    try {
      Instant instant = Instant.parse(value);
      return instant.isBefore(EARLIEST_CLOCK) || instant.isAfter(LATEST_CLOCK) ? null : instant;
    } catch (DateTimeException e) {
      return null;
    }
  }

  /** The value without its leading zeros when it is all decimal digits, else null ({@code "000"} gives "0"). */
  private static String digits(String value) {
    if (!value.matches("[0-9]+")) {
      return null;
    }
    String d = value.replaceFirst("^0+", "");
    return d.isEmpty() ? "0" : d;
  }

  /**
   * The value when it is decimal digits only (leading zeros allowed) giving a number from 1 to
   * {@link Integer#MAX_VALUE}, else null.
   */
  static Integer parseCount(String value) {
    String d = digits(value);
    if (d == null || d.length() > 10) {
      return null;
    }
    long n = Long.parseLong(d);
    return n > 0 && n <= Integer.MAX_VALUE ? Integer.valueOf((int) n) : null;
  }

  /**
   * The value when it is a positive duration, else null: decimal digits (leading zeros allowed) followed by
   * {@code ms}, {@code s} or {@code m}, or any text {@link Duration#parse} reads ({@code PT1M30S}, {@code pt90s},
   * {@code +PT1S}). Only a value a {@code Duration} cannot hold is refused for its size: the library caps a long
   * budget itself (decision 1416).
   */
  static Duration parseDuration(String value) {
    try {
      Duration d;
      String unit = value.endsWith("ms") ? "ms" : value.endsWith("s") ? "s" : value.endsWith("m") ? "m" : "";
      String number = unit.isEmpty() ? null : digits(value.substring(0, value.length() - unit.length()));
      if (number != null) {
        if (number.length() > 19) {
          return null;
        }
        long n = Long.parseLong(number);
        d = unit.equals("ms") ? Duration.ofMillis(n) : unit.equals("s") ? Duration.ofSeconds(n) : Duration.ofMinutes(n);
      } else {
        d = Duration.parse(value);
      }
      return d.isNegative() || d.isZero() ? null : d;
    } catch (DateTimeException | ArithmeticException | NumberFormatException e) {
      // a 19-digit number past Long.MAX_VALUE, or minutes past Duration's range
      return null;
    }
  }

  /** A duration as the usage shows it: whole seconds when it is a whole number of them, else ISO-8601. */
  private static String formatDuration(Duration d) {
    return d.getNano() == 0 && d.getSeconds() > 0 ? d.getSeconds() + "s" : d.toString();
  }

  private record InputFile(String argument, Path path) {
  }

  private static int render(List<InputFile> files, Path outDir, Settings settings, PrintStream err,
      FileOperations fileOperations) {
    int status = 0;
    try {
      Files.createDirectories(ManagedPaths.gate(outDir));
    } catch (IOException e) {
      err.println("Cannot create " + outDir + ": " + e.getMessage());
      return 1;
    }
    ImageWriter writer = new ImageWriter(outDir, fileOperations, err);
    RenderBudget budget = settings.totalBudget == null ? null : RenderBudget.startingNow(settings.totalBudget);
    for (InputFile input : files) {
      Path file = input.path();
      String argument = input.argument();
      String text;
      try {
        text = SourceText.decode(Files.readAllBytes(ManagedPaths.gate(file)));
      } catch (IOException e) {
        err.println(argument + ": error: cannot read the file: " + e.getMessage());
        status = 1;
        continue;
      }
      Path root = file.toAbsolutePath().normalize().getParent();
      String name = file.getFileName().toString();
      UmlRenderer renderer = UmlRenderer.builder().includeResolver(new FolderIncludeResolver(root)).build();
      RenderResult result = renderer.render(settings.request(text, name, budget));
      // each image's write error or warnings right after it, then the file's library issues (spec 8.4)
      for (RenderedImage image : result.images()) {
        if (!writer.write(argument, file, image.name(), image.bytes())) {
          status = 1;
        }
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
    option(b, "--clock <instant>", "the instant %date() prints, ISO-8601, years 1583 to 9999, shown in");
    option(b, "", "UTC, e.g. 2026-01-01T00:00:00Z (default: SOURCE_DATE_EPOCH when it is");
    option(b, "", "set, in whole seconds since 1970, else the system clock)");
    option(b, "--total-budget <duration>", "wall-clock time for all files of the run together (default: none)");
    option(b, "--id-prefix <mode>", "off (default), auto (from each image's name) or a prefix for every id");
    b.append("\n");
    b.append("Limits (default in brackets). See the user guide's error model for how each limit applies.\n");
    for (LimitOption o : LIMIT_OPTIONS.values()) {
      option(b, o.name() + (o.withCount() != null ? " <n>" : " <duration>"),
          o.help() + " [" + o.current().apply(Limits.defaults()) + "]");
    }
    b.append("  <n> is decimal digits, 1 to 2147483647; <duration> is decimal digits followed by ms, s or m,\n");
    b.append("  or an ISO-8601 duration such as PT1M30S; it must be positive");
    return b.toString();
  }

  private static void option(StringBuilder b, String name, String help) {
    b.append("  ").append(name).append(" ".repeat(Math.max(1, 30 - name.length()))).append(help).append('\n');
  }
}
