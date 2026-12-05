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
package org.hl7.fhir.uml.source;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;

/**
 * Splits a source file into its {@code @startxxx ... @endxxx} blocks. Everything outside a block is ignored.
 *
 * <p>
 * Rules, all taken from what the publisher's reference output does:
 * <ul>
 * <li>A start line is {@code @start} plus a keyword, after optional white space. A block comment opener
 * {@code /'} before it is tolerated (two corpus files comment out the opening line yet still render).</li>
 * <li>A block ends at the first later line that starts with {@code @end}, whatever follows (a corpus file ends its
 * block with {@code @endum} and still renders). A further start line inside an open block is ignored (it is not
 * content and does not open another block).</li>
 * <li>A block that is never closed produces nothing, and no issue: the publisher shows neither an image nor an
 * error for it.</li>
 * <li>Blocks are found before comments are interpreted, so a file whose blocks sit inside a block comment still
 * yields them.</li>
 * </ul>
 */
public final class BlockSplitter {

  /** The outcome of splitting: the complete blocks in source order, and any issues. */
  public record Result(List<SourceBlock> blocks, List<Issue> issues) {
    public Result {
      blocks = List.copyOf(blocks);
      issues = List.copyOf(issues);
    }
  }

  private BlockSplitter() {
  }

  /**
   * Splits the text. Never throws for bad input; a source longer than {@link Limits#maxSourceChars()} yields an
   * error issue and no blocks.
   *
   * @param file the source file's name, recorded in every {@link SourceLine} and issue
   */
  public static Result split(String file, String text, Limits limits) {
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(text, "text");
    Objects.requireNonNull(limits, "limits");
    List<SourceBlock> blocks = new ArrayList<>();
    List<Issue> issues = new ArrayList<>();
    if (text.length() > limits.maxSourceChars()) {
      issues.add(Issue.error(file, 0,
          "The source is " + text.length() + " characters long; the limit is " + limits.maxSourceChars()));
      return new Result(blocks, issues);
    }
    List<String> lines = SourceText.lines(text);
    String kind = null;
    String name = null;
    int startLine = 0;
    List<SourceLine> body = new ArrayList<>();
    for (int i = 0; i < lines.size(); i++) {
      String line = lines.get(i);
      String t = line.trim();
      if (kind == null) {
        Start s = parseStart(t);
        if (s != null) {
          kind = s.kind;
          name = s.name;
          startLine = i + 1;
          body = new ArrayList<>();
        }
      } else if (isEnd(t)) {
        blocks.add(new SourceBlock(kind, name, file, startLine, i + 1, body));
        kind = null;
      } else if (parseStart(t) != null) {
        // a start line inside an open block is ignored (decision 1332)
        continue;
      } else {
        body.add(new SourceLine(line, file, i + 1));
      }
    }
    return new Result(blocks, issues);
  }

  private record Start(String kind, String name) {
  }

  private static Start parseStart(String t) {
    if (t.startsWith("/'")) {
      t = t.substring(2).trim();
    }
    if (t.length() < 7 || !t.regionMatches(true, 0, "@start", 0, 6)) {
      return null;
    }
    int i = 6;
    while (i < t.length() && isAsciiLetter(t.charAt(i))) {
      i++;
    }
    if (i == 6) {
      return null;
    }
    String kind = t.substring(6, i).toLowerCase(Locale.ROOT);
    // Anything attached to the keyword is part of the start token.
    while (i < t.length() && t.charAt(i) != ' ' && t.charAt(i) != '\t') {
      i++;
    }
    String rest = t.substring(i).trim();
    if (rest.length() >= 2 && rest.startsWith("\"") && rest.endsWith("\"")) {
      rest = rest.substring(1, rest.length() - 1).trim();
    }
    return new Start(kind, rest.isEmpty() ? null : rest);
  }

  private static boolean isEnd(String t) {
    return t.regionMatches(true, 0, "@end", 0, 4);
  }

  private static boolean isAsciiLetter(char c) {
    return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
  }
}
