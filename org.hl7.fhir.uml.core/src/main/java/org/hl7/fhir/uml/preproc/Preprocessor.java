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
package org.hl7.fhir.uml.preproc;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.source.SourceBlock;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.source.SourceText;

/**
 * Stage 2 of the pipeline: turns the lines of a block into the lines the parsers see. It
 * <ul>
 * <li>removes comments ({@code '} line comments and {@code /' ... '/} block comments that begin a line);</li>
 * <li>joins directive lines that end in a backslash with the next line;</li>
 * <li>expands {@code !include}, {@code !include_once}, {@code !include_many} and {@code !includesub} through the
 * {@link IncludeResolver}, by the publisher's rules (see below), and {@code !include <library/file>} from the
 * bundled standard library ({@link StandardLibrary});</li>
 * <li>handles {@code !define}, {@code !definelong}, {@code !undef}, {@code !$variable = value},
 * {@code !ifdef}/{@code !ifndef}/{@code !else}/{@code !endif} and substitutes the results into later lines;</li>
 * <li>runs the macro subset the bundled libraries are written in (docs/spec/stdlib.md section 3, decision 1313):
 * {@code !procedure}, {@code !unquoted procedure}, {@code !function}, {@code !return}, {@code !if}, {@code !elseif},
 * {@code !global}, {@code !option}, the operators of {@link Expr} and the built-ins {@code %true() %false() %n()
 * %version()} and a few more;</li>
 * <li>collects {@code !pragma} settings;</li>
 * <li>leaves {@code !theme} lines in place for the style stage.</li>
 * </ul>
 * Any other {@code !} statement is an error (decision D8), as is an include of a URL or of a library that is not
 * bundled.
 *
 * <p>
 * Every line a procedure call produces takes the file and line of the call. A value that has been substituted is not
 * searched for {@code $names} again; a procedure's parameter default is evaluated when the procedure is defined. Macro
 * code has no loops, but a macro may call itself: the depth of calls, the number of steps and the size of every value
 * and line are bounded by the {@link Limits}.
 *
 * <p>
 * Include rules, reproducing the publisher's {@code ImageSourceRenderer}: only the part between the first
 * {@code @start...} line and the next {@code @end...} line of an included file is used, if it has them; a file is
 * included once per source file, wherever it is included from, unless it is {@code !include_many}; includes may be
 * nested up to {@link Limits#maxIncludeDepth()}; a file the resolver refuses or cannot find is an error. Because the
 * once-only memory lives in this object, use one {@code Preprocessor} per source file and call
 * {@link #preprocess(SourceBlock)} for its blocks in order: later blocks do not see a file that an earlier block
 * included with {@code !include}. Definitions and variables, in contrast, start fresh in every block, and so does the
 * once-only memory for standard library files.
 *
 * <p>
 * Never throws for bad input and does no I/O. Not thread-safe; one instance per source file.
 */
public final class Preprocessor {

  private static final Pattern ASSIGN = Regex
      .compile("^\\$([\\p{L}_][\\p{L}\\p{N}_]*)\\s*(\\?=|=)\\s*(.*)$", Pattern.DOTALL);
  private static final Pattern NAMED_ARG = Regex
      .compile("^\\s*\\$([\\p{L}_][\\p{L}\\p{N}_]*)\\s*=(?!=)\\s*(.*)$", Pattern.DOTALL);
  private static final Pattern HEADER = Regex
      .compile("^(\\$?[\\p{L}_][\\p{L}\\p{N}_]*)\\s*\\((.*)\\)\\s*$", Pattern.DOTALL);
  private static final Pattern CALL = Regex.compile("^(\\$?[\\p{L}_][\\p{L}\\p{N}_]*)\\s*\\(");
  /** The macro of a material icon: {@code MA_} and the upper-case name, the parenthesis right after it. */
  private static final Pattern MATERIAL_CALL = Regex.compile("^MA_([A-Z0-9_]+)\\(");
  private static final Pattern PARAM_NAME = Regex.compile("\\$?([\\p{L}_][\\p{L}\\p{N}_]*)");
  private static final int MAX_SUBSTITUTION_PASSES = 10;
  private static final int MAX_LINE_CHARS = 65_536;
  /** One step is charged for this many characters copied or scanned. */
  private static final int CHARS_PER_STEP = 128;
  /** The clock is read once per this many steps. */
  private static final int CLOCK_EVERY = 1024;
  /** Most nested expressions (parentheses, arguments) open at once. */
  private static final int MAX_EXPRESSION_DEPTH = 64;
  private static final Set<String> KNOWN_PRAGMAS = Set.of("layout", "teoz");

  private final String diagramFile;
  private final IncludeResolver resolver;
  private final Limits limits;
  private final Set<String> includedOnce = new HashSet<>();
  /** The instant {@code %date()} formats. */
  private final java.time.Instant now;
  /** When the layout budget of the source runs out; the macros stop then, too. */
  private final long sourceDeadline;
  /** The macro work done so far for the whole source file, in steps (see {@link Limits#maxMacroSteps()}). */
  private long steps;
  /** The clock is read at the first step of work (so a block that runs macros under a spent budget stops at once). */
  private long nextClock = 1;

  /**
   * A preprocessor whose time budget starts now.
   *
   * @param diagramFile the name of the source file the blocks come from, as passed to the splitter
   * @param resolver    where includes are looked up; null means {@link IncludeResolver#none()}
   * @param limits      resource limits; null means {@link Limits#defaults()}
   */
  public Preprocessor(String diagramFile, IncludeResolver resolver, Limits limits) {
    this(diagramFile, resolver, limits, LayoutClock.nanoTime());
  }

  /**
   * @param startNanos the {@link System#nanoTime()} at which work on the source began: the macros stop when the layout
   *                   budget of the limits, counted from here, is spent
   */
  public Preprocessor(String diagramFile, IncludeResolver resolver, Limits limits, long startNanos) {
    this(diagramFile, resolver, limits, startNanos, java.time.Clock.systemUTC().instant());
  }

  /**
   * @param now the instant {@code %date()} formats (in UTC); the caller reads its clock once per render (decision 1346)
   */
  public Preprocessor(String diagramFile, IncludeResolver resolver, Limits limits, long startNanos,
      java.time.Instant now) {
    this.now = Objects.requireNonNull(now, "now");
    this.diagramFile = Objects.requireNonNull(diagramFile, "diagramFile");
    this.resolver = resolver == null ? IncludeResolver.none() : resolver;
    this.limits = limits == null ? Limits.defaults() : limits;
    this.sourceDeadline = startNanos + LayoutClock.nanos(this.limits.layoutBudget());
  }

  /** Preprocesses one block. Syntax, resource limits and deadline expiry are reported in the result's issues. */
  public PreprocessResult preprocess(SourceBlock block) {
    // Data blocks get their own time allowance and still share the source-wide step and include limits.
    boolean data = block.kind().equals("json") || block.kind().equals("yaml");
    long deadline = data ? LayoutClock.after(limits.layoutBudget()) : sourceDeadline;
    Run run = new Run(deadline);
    try {
      Regex.within(deadline, () -> run.process(block.lines(), 0));
    } catch (Stop stop) {
      // the issue is already recorded
    } catch (Regex.Expired | LayoutClock.Expired e) {
      run.issues.add(Issue.error(block.file(), block.startLine(), e.getMessage()));
    } catch (StackOverflowError e) {
      run.issues.add(run.current.report(Issue.Severity.ERROR, diagramFile,
          "The macros are nested too deeply to be run"));
    } catch (RuntimeException e) {
      run.issues.add(Issue.error(diagramFile, 0, "Internal error while preprocessing: " + e));
    }
    if (run.unsupportedLibrary != null) {
      // reported after the errors found past it (decision 1332): the reference tool has the library, so its first
      // error is the later one
      run.issues.add(run.unsupportedLibrary);
    }
    return new PreprocessResult(block, run.out, run.pragmas, run.issues);
  }

  /** Thrown to abandon the block after the first error. */
  private static final class Stop extends RuntimeException {
    private static final long serialVersionUID = 1L;

    Stop() {
      super(null, null, false, false);
    }
  }

  /** One open {@code !if}, {@code !ifdef} or {@code !ifndef}. */
  private static final class Cond {
    final boolean parentActive;
    /** An {@code !ifdef} must be closed; a missing {@code !endif} of an {@code !if} is accepted. */
    final boolean strict;
    boolean current;
    boolean taken;
    boolean inElse;

    Cond(boolean parentActive, boolean strict, boolean first) {
      this.parentActive = parentActive;
      this.strict = strict;
      this.current = first;
      this.taken = first;
    }

    boolean active() {
      return parentActive && current;
    }
  }

  /** One parameter of a procedure or function; a null default means it must be given. */
  private record Param(String name, boolean dollar, String defaultValue) {
  }

  /** A {@code !procedure}, {@code !unquoted procedure} or {@code !function}. */
  private record Macro(String name, boolean unquoted, boolean function, List<Param> params,
      List<SourceLine> body, String file) {
    int required() {
      int n = 0;
      for (Param p : params) {
        if (p.defaultValue() == null) {
          n++;
        }
      }
      return n;
    }
  }

  /** A function-like {@code !define NAME(params)} or {@code !definelong}: called only as {@code NAME(args)}. */
  private record FnDefine(List<String> params, String body) {
  }

  /** The local variables of one procedure or function call. */
  private static final class Frame {
    final boolean function;
    /** Parameters written with a {@code $}, and variables assigned in the body. */
    final Map<String, String> vars = new HashMap<>();
    /** Parameters written without a {@code $}: replaced wherever they appear as a whole word. */
    final Map<String, String> bare = new HashMap<>();
    boolean returned;
    String result = "";

    Frame(boolean function) {
      this.function = function;
    }
  }

  /** The state of preprocessing one block. */
  private final class Run implements Expr.Env {
    final long deadline;
    final List<SourceLine> out = new ArrayList<>();
    final List<Issue> issues = new ArrayList<>();
    final Map<String, String> pragmas = new LinkedHashMap<>();
    final Map<String, String> defines = new HashMap<>();
    /** Function-like definitions: expanded only by {@code NAME(args)} with exactly their arity (spec stdlib.md 12). */
    final Map<String, FnDefine> fnDefines = new HashMap<>();
    final Map<String, String> vars = new HashMap<>();
    final Map<String, List<Macro>> procedures = new HashMap<>();
    final Map<String, List<Macro>> functions = new HashMap<>();
    final Set<String> libraryFiles = new HashSet<>();
    /** {@code <material/common>} was included: the {@code MA_<ICON>} macros of the icons included are on. */
    boolean materialCommon;
    /** The icons ({@code key_variant}) whose {@code <material/...>} file was included in this block. */
    final Set<String> materialIcons = new HashSet<>();
    /** The first include of a library we do not bundle but the reference tool has: it expands to nothing. */
    Issue unsupportedLibrary;
    Frame frame;
    int callDepth;
    int expressionDepth;
    /** The characters of every line emitted so far. */
    long expandedChars;
    /** The file the running statement was written in, when that is not the file of its line (a macro body). */
    String lexical;
    SourceLine current = new SourceLine("", diagramFile, 0);

    Run(long deadline) {
      this.deadline = deadline;
    }

    Stop fail(SourceLine at, String message) {
      issues.add(at.report(Issue.Severity.ERROR, diagramFile, message));
      return new Stop();
    }

    void emit(SourceLine line) {
      if (out.size() >= limits.maxExpandedLines()) {
        throw fail(line, "The diagram is longer than " + limits.maxExpandedLines() + " lines after includes");
      }
      grow(line, line.text().length() + 1L);
      out.add(line);
    }

    /** Counts characters added to the output against the limit and the budget, before they are kept. */
    void grow(SourceLine at, long chars) {
      expandedChars += chars;
      if (expandedChars > limits.maxExpandedChars()) {
        throw fail(at, "The diagram is longer than " + limits.maxExpandedChars()
            + " characters after includes and macros");
      }
      charge(chars);
    }

    /** The file a statement was written in, which decides how a relative include is read. */
    String where(SourceLine at) {
      return lexical != null ? lexical : at.file();
    }

    /** The {@code )} that closes the {@code (} at {@code open} in {@code s}, or -1; the scan is charged. */
    int matchParen(String s, int open) {
      int close = Expr.matchParen(s, open);
      charge((close < 0 ? s.length() : close + 1) - open);
      return close;
    }

    // ---------------------------------------------------------------- Expr.Env

    @Override
    public String variable(String name) {
      if (frame != null) {
        String v = frame.vars.get(name);
        if (v != null) {
          return v;
        }
      }
      return vars.get(name);
    }

    @Override
    public String word(String word) {
      if (frame != null) {
        String v = frame.bare.get(word);
        if (v != null) {
          return v;
        }
      }
      return defines.get(word);
    }

    @Override
    public boolean isFunction(String name) {
      return functions.containsKey(name);
    }

    @Override
    public String call(String name, List<String> args) {
      return callFunction(current, name, args);
    }

    @Override
    public void tick() {
      spend(1);
    }

    @Override
    public void charge(long chars) {
      if (chars >= CHARS_PER_STEP) {
        spend(chars / CHARS_PER_STEP);
      }
    }

    /** Spends steps of the source's budget; also reads the clock now and then. */
    void spend(long n) {
      steps += n;
      if (steps > limits.maxMacroSteps()) {
        throw fail(current, "The macros ran for more than " + limits.maxMacroSteps() + " steps");
      }
      if (steps >= nextClock) {
        nextClock = steps + CLOCK_EVERY;
        LayoutClock.check(deadline);
      }
    }

    @Override
    public Stop macroTimeout() {
      return macroTimeout(current);
    }

    private Stop macroTimeout(SourceLine at) {
      return fail(at, "The macros ran for longer than the time budget of " + limits.layoutBudget());
    }

    @Override
    public void enter() {
      if (++expressionDepth > MAX_EXPRESSION_DEPTH) {
        throw fail(current, "Expressions are nested more than " + MAX_EXPRESSION_DEPTH + " deep");
      }
    }

    @Override
    public void leave() {
      expressionDepth--;
    }

    @Override
    public java.time.Instant now() {
      return now;
    }

    @Override
    public int maxChars() {
      return MAX_LINE_CHARS;
    }

    @Override
    public RuntimeException error(String message) {
      return fail(current, message);
    }

    // ---------------------------------------------------------------- the line loop

    void process(List<SourceLine> lines, int depth) {
      process(lines, depth, null);
    }

    /**
     * Runs lines. A macro body is run {@code as} the line of its call: every line it produces and every issue it
     * causes takes that file and line.
     */
    void process(List<SourceLine> lines, int depth, SourceLine as) {
      Deque<Cond> conds = new ArrayDeque<>();
      boolean inComment = false;
      int i = 0;
      while (i < lines.size()) {
        if (frame != null && frame.returned) {
          return;
        }
        SourceLine sl = lines.get(i++);
        if (as != null) {
          sl = new SourceLine(sl.text(), as.file(), as.line());
        }
        current = sl;
        // plain lines of the diagram itself cost nothing: they are bounded by the source size; everything run
        // inside a macro or an include is metered, comments included
        boolean metered = frame != null || depth > 0;
        String text = sl.text();
        if (metered) {
          // a comment or a long line costs by its length, too, not one step
          tick();
          charge(text.length());
        }
        if (inComment) {
          int e = text.indexOf("'/");
          if (e < 0) {
            continue;
          }
          inComment = false;
          text = text.substring(e + 2);
          if (text.isBlank()) {
            continue;
          }
          sl = sl.withText(text);
        } else {
          String lead = text.stripLeading();
          if (lead.startsWith("/'")) {
            int e = lead.indexOf("'/", 2);
            if (e < 0) {
              inComment = true;
              continue;
            }
            text = lead.substring(e + 2);
            if (text.isBlank()) {
              continue;
            }
            sl = sl.withText(text);
          }
        }
        String t = sl.text().strip();
        if (t.startsWith("'")) {
          continue;
        }
        boolean active = conds.isEmpty() || conds.peek().active();
        if (!t.startsWith("!")) {
          if (active && (frame == null || !frame.function)) {
            textLine(sl, depth);
          }
          continue;
        }
        if (!metered) {
          tick();
        }
        String keyword = keyword(t);
        String rest = t.substring(1 + keyword.length()).strip();
        // conditionals are tracked even in inactive regions, so nesting balances
        switch (keyword) {
        case "ifdef", "ifndef" -> {
          String name = rest;
          boolean known = name.startsWith("$") ? variable(name.substring(1)) != null : defines.containsKey(name) || fnDefines.containsKey(name);
          conds.push(new Cond(active, true, active && keyword.equals("ifdef") == known));
          continue;
        }
        case "if" -> {
          conds.push(new Cond(active, false, active && condition(sl, rest)));
          continue;
        }
        case "elseif" -> {
          Cond top = conds.peek();
          if (top == null || top.inElse) {
            throw fail(sl, "!elseif without a matching !if");
          }
          top.current = top.parentActive && !top.taken && condition(sl, rest);
          top.taken |= top.current;
          continue;
        }
        case "else" -> {
          if (conds.isEmpty() || conds.peek().inElse) {
            throw fail(sl, "!else without a matching !if, !ifdef or !ifndef");
          }
          Cond top = conds.peek();
          top.inElse = true;
          top.current = !top.taken;
          top.taken = true;
          continue;
        }
        case "endif" -> {
          if (conds.isEmpty()) {
            throw fail(sl, "!endif without a matching !if, !ifdef or !ifndef");
          }
          conds.pop();
          continue;
        }
        case "procedure", "function", "unquoted" -> {
          i = defineMacro(sl, keyword, rest, lines, i, active);
          continue;
        }
        default -> {
        }
        }
        if (!active) {
          continue;
        }
        // a directive may continue on the next line with a trailing backslash
        while (t.endsWith("\\") && i < lines.size()) {
          String more = lines.get(i).text();
          // the statement stays inside the limit while it is joined, not only when it is done
          if ((long) t.length() + more.length() > MAX_LINE_CHARS) {
            throw fail(sl, "The statement is longer than " + MAX_LINE_CHARS + " characters");
          }
          charge(more.length());
          t = t.substring(0, t.length() - 1).stripTrailing() + " " + lines.get(i++).text().strip();
          rest = t.substring(1 + keyword.length()).strip();
        }
        if (t.length() > MAX_LINE_CHARS) {
          throw fail(sl, "The statement is longer than " + MAX_LINE_CHARS + " characters");
        }
        if (t.startsWith("!$")) {
          assign(sl, t.substring(1), false);
          continue;
        }
        switch (keyword) {
        case "define" -> define(sl, rest);
        case "definelong" -> {
          String name = firstWord(rest);
          if (name.isEmpty()) {
            throw fail(sl, "!definelong needs a name");
          }
          List<String> params = name.length() < rest.length() && rest.charAt(name.length()) == '('
              ? defineParams(sl, rest, name.length()) : List.of();
          List<String> body = new ArrayList<>();
          boolean closed = false;
          while (i < lines.size()) {
            String raw = lines.get(i++).text();
            tick();
            charge(raw.length());
            if (closes(raw.strip(), "!enddefinelong")) {
              closed = true;
              break;
            }
            // the body's size is bounded by the source limits and charged above; what a call produces is held to
            // the line limit while it is built (applyDefine), so a long template that its arguments shrink, or one
            // never called, is accepted (decision 1369 S2)
            body.add(raw);
          }
          if (!closed) {
            throw fail(sl, "!definelong " + name + " is never closed with !enddefinelong");
          }
          // without parameters the macro is function-like all the same: called as NAME(), never as the bare name
          defines.remove(name);
          fnDefines.put(name, new FnDefine(params, String.join("\n", body)));
        }
        case "undef" -> {
          defines.remove(firstWord(rest));
          fnDefines.remove(firstWord(rest));
        }
        case "global" -> assign(sl, rest, true);
        case "return" -> {
          if (frame == null || !frame.function) {
            throw fail(sl, "!return is only allowed inside a !function");
          }
          frame.result = evalValue(rest);
          frame.returned = true;
          return;
        }
        case "option" -> issues.add(sl.report(Issue.Severity.WARNING, diagramFile,
            "!option " + firstWord(rest) + " is ignored"));
        case "endprocedure", "endfunction" -> {
          // a closing statement without its opening one is ignored
        }
        case "include", "include_once", "include_many", "includesub", "includeurl" -> {
          try {
            include(sl, keyword, expand(sl, rest), depth);
          } catch (Regex.Expired | LayoutClock.Expired e) {
            throw macroTimeout();
          }
        }
        case "pragma" -> pragma(sl, expand(sl, rest));
        case "theme" -> emit(sl.withText(expand(sl, sl.text())));
        case "startsub", "endsub" -> {
          // markers for !includesub; meaningless when the file is used whole
        }
        default -> throw fail(sl, "The preprocessor statement !" + keyword + " is not supported");
        }
      }
      for (Cond c : conds) {
        if (c.strict) {
          SourceLine last = lines.isEmpty() ? new SourceLine("", diagramFile, 0) : lines.get(lines.size() - 1);
          throw fail(last, "!ifdef or !ifndef is never closed with !endif");
        }
      }
    }

    boolean condition(SourceLine at, String text) {
      try {
        return Expr.eval(text, this).truthy();
      } catch (Expr.NotExpression e) {
        throw fail(at, "Cannot read the condition: " + text);
      }
    }

    // ---------------------------------------------------------------- text, defines, variables

    void textLine(SourceLine sl, int depth) {
      if (!materialCommon && procedures.isEmpty()) {
        emitText(sl);
        return;
      }
      String lead = sl.text().stripLeading();
      if (materialCommon && lead.startsWith("MA_") && materialCall(sl, lead)) {
        return;
      }
      Matcher m = Regex.on(CALL, lead);
      if (m.find() && procedures.containsKey(m.group(1))) {
        try {
          int open = m.end() - 1;
          int close = matchParen(lead, open);
          if (close >= 0) {
            int before = out.size();
            callProcedure(sl, m.group(1), Expr.splitArgs(lead.substring(open + 1, close)), depth);
            String after = lead.substring(close + 1);
            if (!after.isBlank() && out.size() > before) {
              SourceLine last = out.get(out.size() - 1);
              // the joined line must stay inside the limits: check before building it
              if ((long) last.text().length() + after.length() > MAX_LINE_CHARS) {
                throw fail(sl, "A line is longer than " + MAX_LINE_CHARS + " characters after substitution");
              }
              grow(sl, after.length());
              out.set(out.size() - 1, last.withText(last.text() + after));
            }
            return;
          }
        } catch (Regex.Expired | LayoutClock.Expired e) {
          throw macroTimeout(sl);
        }
      }
      emitText(sl);
    }

    /**
     * {@code MA_<ICON>(color, scale, alias, shape, label)} for an icon included with {@code <material/common>}
     * (docs/spec/material.md section 5). Three to five arguments make the element: the shape keyword, a label of the
     * icon sprite, tinted and scaled, and then the label text left-aligned after one blank (the reference tool's
     * left-aligned block, the first label line indented one space), the alias and the stereotype {@code MA <ICON>}. One
     * or two arguments, a named argument or text after the closing parenthesis make no call: the line stays text.
     * Nothing, or more than five arguments, is reported as a missing function overload.
     *
     * @return true when the line was a call and has been expanded
     */
    boolean materialCall(SourceLine sl, String lead) {
      Matcher m = Regex.on(MATERIAL_CALL, lead);
      if (!m.find() || !materialIcons.contains(m.group(1).toLowerCase(Locale.ROOT))) {
        return false;
      }
      try {
        return expandMaterialCall(sl, lead, m);
      } catch (Regex.Expired | LayoutClock.Expired e) {
        throw macroTimeout(sl);
      }
    }

    private boolean expandMaterialCall(SourceLine sl, String lead, Matcher m) {
      int open = m.end() - 1;
      int close = matchParen(lead, open);
      if (close < 0 || !lead.substring(close + 1).isBlank()) {
        return false;
      }
      current = sl;
      String icon = m.group(1).toLowerCase(Locale.ROOT);
      List<String> args = Expr.splitArgs(expand(sl, lead.substring(open + 1, close)));
      if (args.isEmpty() || args.size() > 5) {
        throw fail(sl, "No matching function for MA_" + m.group(1));
      }
      if (args.size() < 3) {
        return false;
      }
      for (String a : args) {
        if (Regex.on(NAMED_ARG, a).matches()) {
          return false;
        }
      }
      String colour = materialColour(unquoteArgument(args.get(0)));
      String scale = unquoteArgument(args.get(1));
      String alias = unquoteArgument(args.get(2));
      String shape = args.size() > 3 ? unquoteArgument(args.get(3)) : "rectangle";
      String label = args.size() > 4 ? "\\l " + unquoteArgument(args.get(4)) : "";
      emit(sl.withText(shape + " \"<color:" + colour + "><$ma_" + icon + "{scale=" + scale + "}></color>" + label
          + "\" as " + alias + " <<MA " + m.group(1) + ">>"));
      return true;
    }

    /** An argument without its blanks and one pair of enclosing quotes. */
    private String unquoteArgument(String raw) {
      String r = raw.strip();
      return r.length() >= 2 && r.startsWith("\"") && r.endsWith("\"") ? r.substring(1, r.length() - 1) : r;
    }

    /**
     * The colour of an icon as {@code #rgb} / {@code #rrggbb}: a name, {@code #rgb}, {@code #rrggbb} or
     * {@code rrggbb}; anything else, including a colour with an alpha, is black (spec/material.md section 5).
     */
    private String materialColour(String text) {
      return org.hl7.fhir.uml.style.Color.parse(text).filter(c -> c.a() == 255)
          .map(org.hl7.fhir.uml.style.Color::toSvg).orElse("#000");
    }

    void emitText(SourceLine sl) {
      current = sl;
      String text = expand(sl, sl.text());
      if (text.indexOf('\n') < 0) {
        emit(text.equals(sl.text()) ? sl : sl.withText(text));
      } else {
        for (String part : Regex.split(text, "\n", -1)) {
          emit(sl.withText(part));
        }
      }
    }

    void define(SourceLine sl, String rest) {
      String name = firstWord(rest);
      if (name.isEmpty()) {
        throw fail(sl, "!define needs a name");
      }
      if (name.length() < rest.length() && rest.charAt(name.length()) == '(') {
        int close = Expr.matchParen(rest, name.length());
        List<String> params = defineParams(sl, rest, name.length());
        defines.remove(name);
        fnDefines.put(name, new FnDefine(params, rest.substring(close + 1).strip()));
        return;
      }
      fnDefines.remove(name);
      defines.put(name, rest.substring(name.length()).strip());
    }

    /** The parameter names of {@code NAME(a, b)}: the parenthesis opens at {@code open} in {@code rest}. */
    List<String> defineParams(SourceLine sl, String rest, int open) {
      int close = Expr.matchParen(rest, open);
      if (close < 0) {
        throw fail(sl, "The parameter list of " + rest.substring(0, open) + " is not closed");
      }
      List<String> params = new ArrayList<>();
      for (String a : Expr.splitArgs(rest.substring(open + 1, close))) {
        String p = a.strip();
        if (p.isEmpty() || !p.chars().allMatch(c -> isNameChar((char) c))) {
          throw fail(sl, "Cannot read the parameter '" + p + "' of " + rest.substring(0, open));
        }
        params.add(p);
      }
      return params;
    }

    /**
     * The body of a function-like definition with the arguments put in for the parameters (whole words only). The
     * result, not the template, is bounded, and while it is built: as soon as it would pass {@code limit} characters
     * (the room the line has left) the expansion stops with the same error the finished line would give, so a short
     * body repeating a long argument never builds more than {@code limit} plus one argument, and a template longer
     * than the room whose parameters shrink it still expands (decision 1369 S2).
     */
    private String applyDefine(SourceLine at, FnDefine fn, List<String> args, long limit) {
      String body = fn.body();
      if (fn.params().isEmpty()) {
        if (body.length() > limit) {
          throw fail(at, "A definition expands to more than " + MAX_LINE_CHARS + " characters");
        }
        return body;
      }
      charge(body.length());
      List<String> values = new ArrayList<>(args.size());
      for (String a : args) {
        values.add(a.strip());
      }
      // the room is checked before anything is appended, and a word longer than every parameter name is not looked up
      // (no copy of it is taken): a long literal word is refused before it is copied (decision 1374 F10)
      int longestParam = 0;
      for (String p : fn.params()) {
        longestParam = Math.max(longestParam, p.length());
      }
      StringBuilder sb = new StringBuilder((int) Math.min(body.length() + 16L, limit + 16L));
      int n = body.length();
      int i = 0;
      while (i < n) {
        char c = body.charAt(i);
        if (isNameChar(c)) {
          int j = i;
          while (j < n && isNameChar(body.charAt(j))) {
            j++;
          }
          int k = j - i <= longestParam ? paramIndex(fn.params(), body, i, j) : -1;
          String v = k >= 0 ? values.get(k) : null;
          if ((long) sb.length() + (v != null ? v.length() : j - i) > limit) {
            throw fail(at, "A definition expands to more than " + MAX_LINE_CHARS + " characters");
          }
          if (v != null) {
            sb.append(v);
          } else {
            sb.append(body, i, j);
          }
          i = j;
        } else {
          if (sb.length() + 1L > limit) {
            throw fail(at, "A definition expands to more than " + MAX_LINE_CHARS + " characters");
          }
          sb.append(c);
          i++;
        }
      }
      return sb.toString();
    }

    /** The index of the parameter named by {@code body[i, j)}, or -1; compares in place, without a copy. */
    private static int paramIndex(List<String> params, String body, int i, int j) {
      for (int k = 0; k < params.size(); k++) {
        String p = params.get(k);
        if (p.length() == j - i && body.regionMatches(i, p, 0, p.length())) {
          return k;
        }
      }
      return -1;
    }

    /** {@code $name = value}, {@code $name ?= value}; {@code global} for {@code !global}. */
    void assign(SourceLine sl, String text, boolean global) {
      Matcher m = Regex.on(ASSIGN, text);
      if (!m.matches()) {
        throw fail(sl, "Cannot read the variable assignment: " + text);
      }
      String name = m.group(1);
      if (m.group(2).equals("?=") && variable(name) != null) {
        return;
      }
      String value = evalValue(m.group(3).strip());
      if (value.length() > MAX_LINE_CHARS) {
        throw fail(sl, "A value is longer than " + MAX_LINE_CHARS + " characters");
      }
      (frame != null && !global ? frame.vars : vars).put(name, value);
    }

    /** The value of a right-hand side: the expression's value, or the text itself with substitutions. */
    String evalValue(String text) {
      try {
        return Expr.eval(text, this).text();
      } catch (Expr.NotExpression e) {
        return expand(current, text.strip());
      }
    }

    void pragma(SourceLine sl, String rest) {
      int c = rest.indexOf(" '");
      if (c >= 0) {
        rest = rest.substring(0, c).strip();
      }
      if (rest.isEmpty()) {
        issues.add(sl.report(Issue.Severity.WARNING, diagramFile, "!pragma without a name is ignored"));
        return;
      }
      String name = firstWord(rest);
      String value = rest.substring(name.length()).strip();
      name = name.toLowerCase(Locale.ROOT);
      pragmas.put(name, value);
      if (!KNOWN_PRAGMAS.contains(name)) {
        issues.add(sl.report(Issue.Severity.WARNING, diagramFile, "!pragma " + name + " is ignored"));
      }
    }

    // ---------------------------------------------------------------- procedures and functions

    /** Reads a definition; returns the index of the line after its end statement. */
    int defineMacro(SourceLine sl, String keyword, String rest, List<SourceLine> lines, int next, boolean active) {
      boolean unquoted = keyword.equals("unquoted");
      String kind = keyword;
      if (unquoted) {
        kind = firstWord(rest);
        rest = rest.substring(kind.length()).strip();
        if (!kind.equals("procedure") && !kind.equals("function")) {
          throw fail(sl, "!unquoted must be followed by procedure or function");
        }
      }
      boolean function = kind.equals("function");
      String end = function ? "!endfunction" : "!endprocedure";
      List<SourceLine> body = new ArrayList<>();
      boolean closed = false;
      int i = next;
      while (i < lines.size()) {
        SourceLine b = lines.get(i++);
        tick();
        charge(b.text().length());
        if (closes(b.text().strip(), end)) {
          closed = true;
          break;
        }
        body.add(b);
      }
      if (!closed) {
        throw fail(sl, "!" + kind + " " + firstWord(rest) + " is never closed with " + end);
      }
      if (!active) {
        return i;
      }
      Matcher h = Regex.on(HEADER, rest);
      if (!h.matches()) {
        throw fail(sl, "Cannot read the header of !" + kind + ": " + rest);
      }
      List<Param> params = new ArrayList<>();
      Set<String> seen = new HashSet<>();
      for (String raw : Expr.splitArgs(h.group(2))) {
        int eq = raw.indexOf('=');
        String name = (eq < 0 ? raw : raw.substring(0, eq)).strip();
        Matcher pm = Regex.on(PARAM_NAME, name);
        if (!pm.matches() || !seen.add(pm.group(1))) {
          throw fail(sl, "Cannot read the parameter \"" + name + "\" of " + h.group(1));
        }
        String def = eq < 0 ? null : evalValue(raw.substring(eq + 1).strip());
        params.add(new Param(pm.group(1), name.startsWith("$"), def));
      }
      // where the macro was written: a relative include in its body is read from there, not from the caller's file
      Macro m = new Macro(h.group(1), unquoted, function, List.copyOf(params), List.copyOf(body), where(sl));
      List<Macro> defs = (function ? functions : procedures).computeIfAbsent(m.name(), k -> new ArrayList<>());
      defs.removeIf(d -> d.params().size() == m.params().size());
      defs.add(m);
      return i;
    }

    /** The definition a call with this many arguments uses, or null. */
    Macro pick(List<Macro> defs, int args) {
      Macro fallback = null;
      for (Macro m : defs) {
        if (m.params().size() == args) {
          return m;
        }
        if (args >= m.required() && args <= m.params().size()) {
          fallback = m;
        }
      }
      return fallback;
    }

    void callProcedure(SourceLine at, String name, List<String> args, int depth) {
      Macro m = pick(procedures.get(name), args.size());
      if (m == null) {
        throw fail(at, "No matching function for " + name);
      }
      run(at, m, args, false, depth);
    }

    String callFunction(SourceLine at, String name, List<String> values) {
      Macro m = pick(functions.get(name), values.size());
      if (m == null) {
        throw fail(at, "No matching function for " + name);
      }
      return run(at, m, values, true, 0).result;
    }

    Frame run(SourceLine at, Macro m, List<String> args, boolean evaluated, int depth) {
      Frame saved = frame;
      SourceLine savedCurrent = current;
      String savedLexical = lexical;
      int savedDepth = callDepth;
      try {
        Frame f = bind(at, m, args, evaluated);
        if (callDepth >= limits.maxMacroDepth()) {
          throw fail(at, "Macros are nested more than " + limits.maxMacroDepth() + " deep (" + m.name() + ")");
        }
        tick();
        frame = f;
        lexical = m.file();
        callDepth++;
        process(m.body(), depth, at);
        return f;
      } catch (Regex.Expired | LayoutClock.Expired e) {
        // Report the actual call line before unwinding its source context.
        throw macroTimeout();
      } finally {
        frame = saved;
        current = savedCurrent;
        lexical = savedLexical;
        callDepth = savedDepth;
      }
    }

    /** Evaluates the arguments in the caller's scope and fills the parameters of the new call. */
    Frame bind(SourceLine at, Macro m, List<String> args, boolean evaluated) {
      List<Param> params = m.params();
      String[] values = new String[params.size()];
      int pos = 0;
      for (String raw : args) {
        Matcher named = evaluated ? null : Regex.on(NAMED_ARG, raw);
        int index = -1;
        String text = raw;
        if (named != null && named.matches() && indexOf(params, named.group(1)) >= 0) {
          index = indexOf(params, named.group(1));
          text = named.group(2);
        } else {
          while (pos < values.length && values[pos] != null) {
            pos++;
          }
          if (pos >= values.length) {
            throw fail(at, "No matching function for " + m.name());
          }
          index = pos++;
        }
        values[index] = evaluated ? text : argument(at, m, text);
      }
      Frame f = new Frame(m.function());
      for (int k = 0; k < values.length; k++) {
        Param p = params.get(k);
        String v = values[k] != null ? values[k] : p.defaultValue();
        if (v == null) {
          throw fail(at, "No matching function for " + m.name());
        }
        (p.dollar() ? f.vars : f.bare).put(p.name(), v);
      }
      return f;
    }

    int indexOf(List<Param> params, String name) {
      for (int k = 0; k < params.size(); k++) {
        if (params.get(k).name().equals(name)) {
          return k;
        }
      }
      return -1;
    }

    /** The value of one argument: an expression for a procedure, text with {@code $names} filled in if unquoted. */
    String argument(SourceLine at, Macro m, String raw) {
      if (!m.unquoted()) {
        return Expr.evalLoose(raw, this).text();
      }
      String r = raw.strip();
      if (r.length() >= 2 && r.startsWith("\"") && r.endsWith("\"")) {
        String inner = r.substring(1, r.length() - 1);
        if (inner.indexOf('"') >= 0) {
          throw fail(at, "unquoted function/procedure cannot use expression");
        }
        return expandValues(at, inner);
      }
      return expandValues(at, r);
    }

    // ---------------------------------------------------------------- includes

    void include(SourceLine at, String keyword, String arg, int depth) {
      String written = arg.strip();
      String target = unquote(written);
      if (target.isEmpty()) {
        throw fail(at, "!" + keyword + " needs a file name");
      }
      // the file the statement was written in: only a file this run took from the standard library is one
      String from = where(at);
      boolean fromLibrary = libraryFiles.contains(from);
      boolean library = StandardLibrary.isLibraryTarget(target) || fromLibrary && !target.contains("://");
      if (!library && (keyword.equals("includeurl") || target.contains("://"))) {
        throw fail(at, "Cannot include " + target + ": includes of URLs are not allowed");
      }
      if (library && StandardLibrary.isLibraryTarget(target) && !target.equals(written)) {
        throw fail(at, "Cannot include " + target + ": a standard library file is not written in quotes");
      }
      String sub = null;
      IncludeResolver.Result res;
      if (library) {
        res = StandardLibrary.resolve(fromLibrary ? from : null, target);
      } else {
        if (keyword.equals("includesub")) {
          int bang = target.lastIndexOf('!');
          if (bang <= 0 || bang == target.length() - 1) {
            throw fail(at, "!includesub needs file!NAME");
          }
          sub = target.substring(bang + 1);
          target = target.substring(0, bang);
        } else if (target.indexOf('!') >= 0) {
          throw fail(at, "Cannot include " + target + ": including a part of a file with ! is not supported");
        }
        try {
          res = resolver.resolve(from, target);
        } catch (RuntimeException e) {
          throw fail(at, "Cannot include " + target + ": " + e);
        }
      }
      if (res == null || (!res.isFound() && !res.isRefused())) {
        throw fail(at, "Cannot include " + target + ": no such file");
      }
      if (res.isRefused() && library && StandardLibrary.isUnsupportedLibrary(target)) {
        if (unsupportedLibrary == null) {
          unsupportedLibrary = at.report(Issue.Severity.ERROR, diagramFile,
              "Cannot include " + target + ": " + res.refusal());
        }
        return;
      }
      if (res.isRefused()) {
        throw fail(at, "Cannot include " + target + ": " + res.refusal());
      }
      if (depth >= limits.maxIncludeDepth()) {
        throw fail(at, "Includes are nested more than " + limits.maxIncludeDepth() + " deep");
      }
      if (res.text().length() > limits.maxSourceChars()) {
        throw fail(at, "The included file " + target + " is longer than " + limits.maxSourceChars() + " characters");
      }
      // a library file is included once per block; a file of the author's once per source file
      Set<String> once = library ? libraryFiles : includedOnce;
      if (sub == null && !once.add(res.name()) && !keyword.equals("include_many")) {
        return;
      }
      if (library && res.name().startsWith("<material/")) {
        String icon = res.name().substring(10, res.name().length() - 1);
        if (icon.equals(StandardLibrary.MATERIAL_COMMON)) {
          materialCommon = true;
        } else {
          materialIcons.add(icon);
        }
      }
      if (!library) {
        // the file is split and searched whole: that work is spent from the source's budget before it is done
        current = at;
        tick();
        charge(res.text().length());
      }
      List<String> raw = SourceText.lines(res.text());
      int start = 0;
      int end = raw.size();
      if (sub != null) {
        start = -1;
        for (int k = 0; k < raw.size(); k++) {
          String lt = raw.get(k).strip();
          if (start < 0) {
            if (lt.startsWith("!startsub") && lt.substring(9).strip().equals(sub)) {
              start = k + 1;
            }
          } else if (lt.startsWith("!endsub")) {
            end = k;
            break;
          }
        }
        if (start < 0) {
          throw fail(at, "Cannot include " + target + "!" + sub + ": no such !startsub");
        }
      } else {
        int s = -1;
        for (int k = 0; k < raw.size(); k++) {
          String lt = raw.get(k).strip();
          if (s < 0 && lt.regionMatches(true, 0, "@start", 0, 6)) {
            s = k + 1;
          } else if (s >= 0 && lt.regionMatches(true, 0, "@end", 0, 4)) {
            end = k;
            break;
          }
        }
        start = Math.max(s, 0);
      }
      List<SourceLine> inc = new ArrayList<>(Math.max(end - start, 0));
      for (int k = start; k < end; k++) {
        inc.add(new SourceLine(raw.get(k), res.name(), k + 1));
      }
      String savedLexical = lexical;
      lexical = res.name();
      try {
        process(inc, depth + 1);
      } finally {
        lexical = savedLexical;
      }
    }

    // ---------------------------------------------------------------- substitution

    /**
     * Fills in a text line: {@code !define} names (and again, up to a bound, for what they produced), then
     * {@code $variables}, user functions, built-in functions and parameters, once: a value that has been put in is not
     * searched again.
     */
    String expand(SourceLine at, String s) {
      return expandValues(at, expandDefines(at, s));
    }

    String expandDefines(SourceLine at, String s) {
      if (defines.isEmpty() && fnDefines.isEmpty()) {
        return s;
      }
      for (int pass = 0; pass < MAX_SUBSTITUTION_PASSES; pass++) {
        StringBuilder sb = null;
        int n = s.length();
        charge(n);
        int i = 0;
        int copied = 0;
        while (i < n) {
          char c = s.charAt(i);
          boolean isVar = c == '$' && i + 1 < n && isNameChar(s.charAt(i + 1));
          if (isVar || isNameChar(c)) {
            int j = isVar ? i + 1 : i;
            while (j < n && isNameChar(s.charAt(j))) {
              j++;
            }
            String word = isVar || i > 0 && s.charAt(i - 1) == '%' ? null : s.substring(i, j);
            String value = word == null ? null : defines.get(word);
            int callEnd = j;
            FnDefine fn = word == null || value != null ? null : fnDefines.get(word);
            if (fn != null) {
              // a function-like macro is called as NAME(args), the parenthesis right after the name
              try {
                int close = j < n && s.charAt(j) == '(' ? matchParen(s, j) : -1;
                if (close >= 0) {
                  List<String> args = Expr.splitArgs(s.substring(j + 1, close));
                  if (args.size() != fn.params().size()) {
                    throw fail(at, "No matching function for " + word);
                  }
                  // what is already built plus the text before the call: the macro may use only the rest
                  long room = MAX_LINE_CHARS - (sb == null ? 0 : sb.length()) - (long) (i - copied);
                  value = applyDefine(at, fn, args, Math.max(0, room));
                  callEnd = close + 1;
                }
              } catch (Regex.Expired | LayoutClock.Expired e) {
                throw macroTimeout(at);
              }
            }
            if (value != null) {
              if (sb == null) {
                sb = new StringBuilder(Math.min(n + 16, 2 * MAX_LINE_CHARS));
              }
              // the line stays inside the limit while it is built, not only when it is done
              if ((long) sb.length() + (i - copied) + value.length() > MAX_LINE_CHARS) {
                throw fail(at, "A definition expands to more than " + MAX_LINE_CHARS + " characters");
              }
              sb.append(s, copied, i).append(value);
              copied = callEnd;
              j = callEnd;
            }
            i = j;
          } else {
            i++;
          }
        }
        if (sb == null) {
          return s;
        }
        if ((long) sb.length() + (n - copied) > MAX_LINE_CHARS) {
          throw fail(at, "A definition expands to more than " + MAX_LINE_CHARS + " characters");
        }
        sb.append(s, copied, n);
        s = sb.toString();
      }
      return s;
    }

    String expandValues(SourceLine at, String s) {
      boolean bare = frame != null && !frame.bare.isEmpty();
      if (s.indexOf('$') < 0 && s.indexOf('%') < 0 && functions.isEmpty() && !bare) {
        return s;
      }
      StringBuilder sb = new StringBuilder(Math.min(s.length() + 16, 2 * MAX_LINE_CHARS));
      int n = s.length();
      charge(n);
      int i = 0;
      while (i < n) {
        char c = s.charAt(i);
        if (c == '$' && i + 1 < n && isNameChar(s.charAt(i + 1))) {
          int j = i + 1;
          while (j < n && isNameChar(s.charAt(j))) {
            j++;
          }
          String v = variable(s.substring(i + 1, j));
          append(at, sb, v != null ? v : s.substring(i, j));
          i = j;
        } else if (c == '%' && i + 1 < n && Character.isLetter(s.charAt(i + 1))) {
          int j = i + 1;
          while (j < n && Character.isLetter(s.charAt(j))) {
            j++;
          }
          int close = j < n && s.charAt(j) == '(' ? matchParen(s, j) : -1;
          String v = close < 0 ? null : Expr.builtin(s.substring(i + 1, j), argumentValues(s.substring(j + 1, close)), now);
          if (v != null) {
            append(at, sb, v);
            i = close + 1;
          } else {
            sb.append(c);
            i++;
          }
        } else if (isNameChar(c)) {
          int j = i;
          while (j < n && isNameChar(s.charAt(j))) {
            j++;
          }
          String w = s.substring(i, j);
          if (j < n && s.charAt(j) == '(' && functions.containsKey(w)) {
            try {
              int close = matchParen(s, j);
              if (close >= 0) {
                append(at, sb, callFunction(at, w, argumentValues(s.substring(j + 1, close))));
                i = close + 1;
                continue;
              }
            } catch (Regex.Expired | LayoutClock.Expired e) {
              throw macroTimeout(at);
            }
          }
          String bv = bare ? frame.bare.get(w) : null;
          append(at, sb, bv != null ? bv : w);
          i = j;
        } else {
          sb.append(c);
          i++;
        }
        if (sb.length() > MAX_LINE_CHARS) {
          throw fail(at, "A line is longer than " + MAX_LINE_CHARS + " characters after substitution");
        }
      }
      return sb.toString();
    }

    /** Appends a value to a line being built, after checking that the line stays inside the limit. */
    void append(SourceLine at, StringBuilder sb, String value) {
      if ((long) sb.length() + value.length() > MAX_LINE_CHARS) {
        throw fail(at, "A line is longer than " + MAX_LINE_CHARS + " characters after substitution");
      }
      charge(value.length());
      sb.append(value);
    }

    List<String> argumentValues(String inner) {
      List<String> out = new ArrayList<>();
      charge(inner.length());
      enter();
      try {
        for (String a : Expr.splitArgs(inner)) {
          out.add(Expr.evalLoose(a, this).text());
        }
      } finally {
        leave();
      }
      return out;
    }
  }

  /** True if the line is the end statement {@code end} (for example {@code !endprocedure}) and nothing longer. */
  private static boolean closes(String line, String end) {
    return line.startsWith(end) && (line.length() == end.length() || !isNameChar(line.charAt(end.length())));
  }

  static boolean isNameChar(char c) {
    return c == '_' || Character.isLetterOrDigit(c);
  }

  /** The letters after the leading {@code !}, lower case. */
  private static String keyword(String t) {
    int i = 1;
    while (i < t.length() && (Character.isLetter(t.charAt(i)) || t.charAt(i) == '_')) {
      i++;
    }
    return t.substring(1, i).toLowerCase(Locale.ROOT);
  }

  private static String firstWord(String s) {
    int i = 0;
    while (i < s.length() && isNameChar(s.charAt(i))) {
      i++;
    }
    return s.substring(0, i);
  }

  private static String unquote(String s) {
    if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
      return s.substring(1, s.length() - 1);
    }
    return s;
  }
}
