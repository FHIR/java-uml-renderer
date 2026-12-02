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
import org.hl7.fhir.uml.source.SourceBlock;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.source.SourceText;

/**
 * Stage 2 of the pipeline: turns the lines of a block into the lines the parsers see. It
 * <ul>
 * <li>removes comments ({@code '} line comments and {@code /' ... '/} block comments that begin a line);</li>
 * <li>joins directive lines that end in a backslash with the next line;</li>
 * <li>expands {@code !include}, {@code !include_once}, {@code !include_many} and {@code !includesub} through the
 * {@link IncludeResolver}, by the publisher's rules (see below);</li>
 * <li>handles {@code !define}, {@code !definelong}, {@code !undef}, {@code !$variable = value},
 * {@code !ifdef}/{@code !ifndef}/{@code !else}/{@code !endif} and substitutes the results into later lines;</li>
 * <li>collects {@code !pragma} settings;</li>
 * <li>leaves {@code !theme} lines in place for the style stage.</li>
 * </ul>
 * Any other {@code !} statement is an error (decision D8), as is an include of a URL or of the standard library
 * ({@code !include <lib/file>}, decision D6).
 *
 * <p>
 * Include rules, reproducing the publisher's {@code ImageSourceRenderer}: only the part between the first
 * {@code @start...} line and the next {@code @end...} line of an included file is used, if it has them; a file is
 * included once per source file, wherever it is included from, unless it is {@code !include_many}; includes may be
 * nested up to {@link Limits#maxIncludeDepth()}; a file the resolver refuses or cannot find is an error. Because the
 * once-only memory lives in this object, use one {@code Preprocessor} per source file and call
 * {@link #preprocess(SourceBlock)} for its blocks in order: later blocks do not see a file that an earlier block
 * included with {@code !include}. Definitions and variables, in contrast, start fresh in every block.
 *
 * <p>
 * Never throws for bad input and does no I/O. Not thread-safe; one instance per source file.
 */
public final class Preprocessor {

  private static final Pattern VAR_ASSIGN = Pattern
      .compile("^!\\$([\\p{L}_][\\p{L}\\p{N}_]*)\\s*(\\?=|=)\\s*(.*)$");
  private static final int MAX_SUBSTITUTION_PASSES = 10;
  private static final int MAX_LINE_CHARS = 65_536;
  private static final Set<String> KNOWN_PRAGMAS = Set.of("layout", "teoz");

  private final String diagramFile;
  private final IncludeResolver resolver;
  private final Limits limits;
  private final Set<String> includedOnce = new HashSet<>();

  /**
   * @param diagramFile the name of the source file the blocks come from, as passed to the splitter
   * @param resolver    where includes are looked up; null means {@link IncludeResolver#none()}
   * @param limits      resource limits; null means {@link Limits#defaults()}
   */
  public Preprocessor(String diagramFile, IncludeResolver resolver, Limits limits) {
    this.diagramFile = Objects.requireNonNull(diagramFile, "diagramFile");
    this.resolver = resolver == null ? IncludeResolver.none() : resolver;
    this.limits = limits == null ? Limits.defaults() : limits;
  }

  /** Preprocesses one block. Never throws; problems are in the result's issues. */
  public PreprocessResult preprocess(SourceBlock block) {
    Run run = new Run();
    try {
      run.process(block.lines(), 0);
    } catch (Stop stop) {
      // the issue is already recorded
    } catch (RuntimeException | StackOverflowError e) {
      run.issues.add(Issue.error(diagramFile, 0, "Internal error while preprocessing: " + e));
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

  /** One open {@code !ifdef}. */
  private static final class Cond {
    final boolean parentActive;
    final boolean condition;
    boolean inElse;

    Cond(boolean parentActive, boolean condition) {
      this.parentActive = parentActive;
      this.condition = condition;
    }

    boolean active() {
      return parentActive && (inElse ? !condition : condition);
    }
  }

  /** The state of preprocessing one block. */
  private final class Run {
    final List<SourceLine> out = new ArrayList<>();
    final List<Issue> issues = new ArrayList<>();
    final Map<String, String> pragmas = new LinkedHashMap<>();
    final Map<String, String> defines = new HashMap<>();
    final Map<String, String> vars = new HashMap<>();

    Stop fail(SourceLine at, String message) {
      issues.add(at.report(Issue.Severity.ERROR, diagramFile, message));
      return new Stop();
    }

    void emit(SourceLine line) {
      if (out.size() >= limits.maxExpandedLines()) {
        throw fail(line, "The diagram is longer than " + limits.maxExpandedLines() + " lines after includes");
      }
      out.add(line);
    }

    void process(List<SourceLine> lines, int depth) {
      Deque<Cond> conds = new ArrayDeque<>();
      boolean inComment = false;
      int i = 0;
      while (i < lines.size()) {
        SourceLine sl = lines.get(i++);
        String text = sl.text();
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
          if (active) {
            emitText(sl);
          }
          continue;
        }
        String keyword = keyword(t);
        // conditionals are tracked even in inactive regions, so nesting balances
        switch (keyword) {
        case "ifdef", "ifndef" -> {
          String name = t.substring(1 + keyword.length()).strip();
          boolean known = name.startsWith("$") ? vars.containsKey(name.substring(1)) : defines.containsKey(name);
          conds.push(new Cond(active, keyword.equals("ifdef") == known));
          continue;
        }
        case "else" -> {
          if (conds.isEmpty() || conds.peek().inElse) {
            throw fail(sl, "!else without a matching !ifdef or !ifndef");
          }
          conds.peek().inElse = true;
          continue;
        }
        case "endif" -> {
          if (conds.isEmpty()) {
            throw fail(sl, "!endif without a matching !ifdef or !ifndef");
          }
          conds.pop();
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
          t = t.substring(0, t.length() - 1).stripTrailing() + " " + lines.get(i++).text().strip();
        }
        if (t.length() > MAX_LINE_CHARS) {
          throw fail(sl, "The statement is longer than " + MAX_LINE_CHARS + " characters");
        }
        if (t.startsWith("!$")) {
          assign(sl, t);
          continue;
        }
        String rest = t.substring(1 + keyword.length()).strip();
        switch (keyword) {
        case "define" -> define(sl, rest);
        case "definelong" -> {
          String name = firstWord(rest);
          if (name.isEmpty() || name.length() < rest.length() && rest.charAt(name.length()) == '(') {
            throw fail(sl, "!definelong takes a plain name; macros with arguments are not supported");
          }
          List<String> body = new ArrayList<>();
          boolean closed = false;
          while (i < lines.size()) {
            String raw = lines.get(i++).text();
            if (raw.strip().startsWith("!enddefinelong")) {
              closed = true;
              break;
            }
            body.add(raw);
          }
          if (!closed) {
            throw fail(sl, "!definelong " + name + " is never closed with !enddefinelong");
          }
          defines.put(name, String.join("\n", body));
        }
        case "undef" -> defines.remove(firstWord(rest));
        case "include", "include_once", "include_many", "includesub", "includeurl" ->
          include(sl, keyword, subst(sl, rest), depth);
        case "pragma" -> pragma(sl, subst(sl, rest));
        case "theme" -> emit(sl.withText(subst(sl, sl.text())));
        case "startsub", "endsub" -> {
          // markers for !includesub; meaningless when the file is used whole
        }
        default -> throw fail(sl, "The preprocessor statement !" + keyword + " is not supported");
        }
      }
      if (!conds.isEmpty()) {
        SourceLine last = lines.isEmpty() ? new SourceLine("", diagramFile, 0) : lines.get(lines.size() - 1);
        throw fail(last, "!ifdef or !ifndef is never closed with !endif");
      }
    }

    void emitText(SourceLine sl) {
      String text = sl.text();
      if (!defines.isEmpty() || !vars.isEmpty()) {
        text = subst(sl, text);
      }
      if (text.indexOf('\n') < 0) {
        emit(text == sl.text() ? sl : sl.withText(text));
      } else {
        for (String part : text.split("\n", -1)) {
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
        throw fail(sl, "!define " + name + "(...): macros with arguments are not supported");
      }
      defines.put(name, rest.substring(name.length()).strip());
    }

    void assign(SourceLine sl, String t) {
      Matcher m = VAR_ASSIGN.matcher(t);
      if (!m.matches()) {
        throw fail(sl, "Cannot read the variable assignment: " + t);
      }
      String name = m.group(1);
      if (m.group(2).equals("?=") && vars.containsKey(name)) {
        return;
      }
      String value = subst(sl, m.group(3).strip());
      if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
        value = value.substring(1, value.length() - 1);
      }
      vars.put(name, value);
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

    void include(SourceLine at, String keyword, String arg, int depth) {
      String target = unquote(arg.strip());
      if (target.isEmpty()) {
        throw fail(at, "!" + keyword + " needs a file name");
      }
      if (keyword.equals("includeurl") || target.contains("://")) {
        throw fail(at, "Cannot include " + target + ": includes of URLs are not allowed");
      }
      if (target.startsWith("<")) {
        throw fail(at, "Cannot include " + target + ": the standard library is not supported");
      }
      String sub = null;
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
      IncludeResolver.Result res;
      try {
        res = resolver.resolve(at.file(), target);
      } catch (RuntimeException e) {
        throw fail(at, "Cannot include " + target + ": " + e);
      }
      if (res == null || (!res.isFound() && !res.isRefused())) {
        throw fail(at, "Cannot include " + target + ": no such file");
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
      if (sub == null && !includedOnce.add(res.name()) && !keyword.equals("include_many")) {
        return;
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
      process(inc, depth + 1);
    }

    /** Replaces defined names and {@code $variables} in a line, repeatedly, up to a bound. */
    String subst(SourceLine at, String s) {
      if (defines.isEmpty() && vars.isEmpty()) {
        return s;
      }
      for (int pass = 0; pass < MAX_SUBSTITUTION_PASSES; pass++) {
        StringBuilder sb = null;
        int n = s.length();
        int i = 0;
        int copied = 0;
        while (i < n) {
          char c = s.charAt(i);
          boolean isVar = c == '$' && i + 1 < n && isNameChar(s.charAt(i + 1));
          if (isVar || isNameChar(c)) {
            int from = isVar ? i + 1 : i;
            int j = from;
            while (j < n && isNameChar(s.charAt(j))) {
              j++;
            }
            String word = s.substring(from, j);
            String value = isVar ? vars.get(word) : defines.get(word);
            if (value != null) {
              if (sb == null) {
                sb = new StringBuilder(n + 16);
              }
              sb.append(s, copied, i).append(value);
              copied = j;
            }
            i = j;
          } else {
            i++;
          }
        }
        if (sb == null) {
          return s;
        }
        sb.append(s, copied, n);
        s = sb.toString();
        if (s.length() > MAX_LINE_CHARS) {
          throw fail(at, "A definition expands to more than " + MAX_LINE_CHARS + " characters");
        }
      }
      return s;
    }
  }

  private static boolean isNameChar(char c) {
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
