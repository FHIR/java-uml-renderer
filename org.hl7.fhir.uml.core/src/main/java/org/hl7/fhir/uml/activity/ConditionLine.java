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
package org.hl7.fhir.uml.activity;

import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.source.LineSyntax;

/** Finds the first closing parenthesis that allows the rest of an activity condition to parse. */
final class ConditionLine {
  enum Kind {
    IF("if", "then"),
    ELSEIF("else\\s*+if", "then"),
    WHILE("while", ""),
    REPEAT_WHILE("repeat\\s*+while", "not");

    final Pattern prefix;
    final String lastKeyword;

    Kind(String prefix, String lastKeyword) {
      this.prefix = Regex.compile(prefix + "\\s*+", Pattern.CASE_INSENSITIVE);
      this.lastKeyword = lastKeyword;
    }
  }

  record Parts(String condition, String positive, String last) {
  }

  private static final int ABSENT = -1;
  private static final int INVALID = -2;
  private final String text;
  private final Kind kind;
  private final int end;
  private final int[] nonblank;
  private final int[] lineEnd;
  private final int[] lastClosers;
  private final int[] conditionClosers;

  private ConditionLine(String text, int from, Kind kind) {
    this.text = text;
    this.kind = kind;
    int length = text.length();
    nonblank = new int[length + 1];
    lineEnd = new int[length + 1];
    lastClosers = new int[length + 1];
    conditionClosers = new int[length + 1];
    nonblank[length] = lineEnd[length] = length;
    lastClosers[length] = conditionClosers[length] = ABSENT;
    int trailing = length;
    while (trailing > from && LineSyntax.blank(text.charAt(trailing - 1))) {
      trailing--;
    }
    end = trailing;
    for (int i = length - 1; i >= from; i--) {
      char c = text.charAt(i);
      nonblank[i] = LineSyntax.blank(c) ? nonblank[i + 1] : i;
      lineEnd[i] = LineSyntax.lineEnd(c) ? i : lineEnd[i + 1];
      lastClosers[i] = lastClosers[i + 1];
      conditionClosers[i] = conditionClosers[i + 1];
      if (c == ')') {
        boolean lastFits = last(i + 1) != INVALID;
        if (lastFits) {
          lastClosers[i] = i;
        }
        if (lastFits || positiveClose(i + 1) >= 0) {
          conditionClosers[i] = i;
        }
      }
    }
  }

  static Parts parse(String text, Kind kind) {
    var prefix = Regex.on(kind.prefix, text);
    if (!prefix.lookingAt()) {
      return null;
    }
    int from = prefix.end();
    boolean opening = from < text.length() && text.charAt(from) == '(';
    if (!opening && kind != Kind.REPEAT_WHILE) {
      return null;
    }
    return new ConditionLine(text, from, kind).parts(from, opening);
  }

  private Parts parts(int from, boolean opening) {
    String condition = null;
    int at = from;
    if (opening) {
      int close = conditionClosers[at + 1];
      if (close < 0 || close > lineEnd[at + 1]) {
        return null;
      }
      condition = text.substring(at + 1, close);
      at = close + 1;
    }
    String positive = null;
    int close = positiveClose(at);
    if (close >= 0) {
      positive = text.substring(positiveStart(at), close);
      at = close + 1;
    }
    int last = last(at);
    return last == INVALID ? null : new Parts(condition, positive,
        last == ABSENT ? null : text.substring(last, end - 1));
  }

  private int positiveStart(int from) {
    int at = nonblank[from];
    if (keywordAt(at, "is")) {
      at += 2;
    } else if (keywordAt(at, "equals")) {
      at += 6;
    } else {
      return ABSENT;
    }
    at = nonblank[at];
    return at < end && text.charAt(at) == '(' ? at + 1 : ABSENT;
  }

  private int positiveClose(int from) {
    int start = positiveStart(from);
    if (start < 0) {
      return ABSENT;
    }
    int close = lastClosers[start];
    return close >= 0 && close <= lineEnd[start] ? close : ABSENT;
  }

  private int last(int from) {
    int at = nonblank[from];
    if (at >= end) {
      return ABSENT;
    }
    String keyword = kind.lastKeyword;
    if (keyword.isEmpty() || !keywordAt(at, keyword)) {
      return INVALID;
    }
    at = nonblank[at + keyword.length()];
    if (at >= end && kind != Kind.REPEAT_WHILE) {
      return ABSENT;
    }
    return at + 1 < end && text.charAt(at) == '(' && text.charAt(end - 1) == ')' && lineEnd[at + 1] >= end - 1
        ? at + 1 : INVALID;
  }

  private boolean keywordAt(int at, String keyword) {
    if (at + keyword.length() > end) {
      return false;
    }
    for (int i = 0; i < keyword.length(); i++) {
      char c = text.charAt(at + i);
      char lower = keyword.charAt(i);
      if (c != lower && c != lower - ('a' - 'A')) {
        return false;
      }
    }
    return true;
  }
}
