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
package org.hl7.fhir.uml.style;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.Regex;

/**
 * Reads {@code skinparam} statements, one source line at a time, into a {@link SkinparamStore}.
 *
 * <p>Forms handled: the flat form "skinparam name value"; the block form (a line
 * "skinparam group" ending in an opening brace, one "name value" per line, a closing brace on its
 * own line); names scoped to a stereotype (BackgroundColor with a double-angle stereotype
 * suffix), also on the block header. In a block the stored name is the group name followed by the
 * entry name, so group "class" with entry "BackgroundColor red" equals the flat
 * "skinparam classBackgroundColor red".
 *
 * <p>Unknown names are stored (so a later resolver ignores or uses them as it sees fit),
 * recorded in {@link #unknownNames()} and reported as warnings; nothing here fails (decision D8).
 */
public final class SkinparamReader {

  private static final Pattern STATEMENT = Regex.compile("^\\s*+skinparam\\s++((?:.*(?<!\\s))?)\\s*+$",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern SCOPED = Regex.compile(
      "^(?=[^\\x{85}\\x{2028}\\x{2029}]*>>\\z)(.*?)<<\\s*+((?:.*?(?<!\\s))??)\\s*+>>$");

  private static final Pattern NAME_ONLY = Regex.compile("^skinparam\\s+[^\\s{}]+$", Pattern.CASE_INSENSITIVE);

  /**
   * True for a flat {@code skinparam} statement that names a parameter or a group and nothing else
   * ({@code skinparam handwritten}). The reference tool rejects such a line in every diagram family, at its own
   * line (decision 1332); a block opener (a trailing {@code {}) and a name with a value are not this.
   *
   * @param statement the statement, one line
   */
  public static boolean isNameOnly(String statement) {
    return Regex.on(NAME_ONLY, statement.strip()).matches();
  }

  private final SkinparamStore target;
  private final List<StyleWarning> warnings = new ArrayList<>();
  private final Set<String> unknown = new LinkedHashSet<>();

  private boolean inBlock;
  private int blockLine;
  private String blockGroup = "";
  private String blockStereotype;

  public SkinparamReader(SkinparamStore target) {
    this.target = target;
  }

  /**
   * Offers one line. Returns true when the line belongs to a skinparam statement (and was
   * consumed), false when the caller should handle it as something else.
   */
  public boolean accept(int lineNo, String line) {
    if (inBlock) {
      acceptBlockLine(lineNo, line);
      return true;
    }
    Matcher m = Regex.on(STATEMENT, line);
    if (!m.matches()) {
      return false;
    }
    String rest = m.group(1);
    if (rest.endsWith("{")) {
      String header = rest.substring(0, rest.length() - 1).strip();
      inBlock = true;
      blockLine = lineNo;
      blockStereotype = null;
      Matcher sc = Regex.on(SCOPED, header);
      if (sc.matches()) {
        blockGroup = sc.group(1).strip().toLowerCase(Locale.ROOT);
        blockStereotype = sc.group(2);
      } else {
        blockGroup = header.toLowerCase(Locale.ROOT);
      }
      return true;
    }
    if (rest.isEmpty()) {
      warnings.add(new StyleWarning(lineNo, "skinparam without a name ignored"));
      return true;
    }
    setEntry(lineNo, "", null, rest);
    return true;
  }

  private void acceptBlockLine(int lineNo, String line) {
    String t = line.strip();
    if (t.isEmpty() || t.startsWith("'")) {
      return;
    }
    if (t.equals("}")) {
      inBlock = false;
      return;
    }
    setEntry(lineNo, blockGroup, blockStereotype, t);
  }

  /** Splits "name value" and stores it. */
  private void setEntry(int lineNo, String group, String defaultStereotype, String text) {
    int sp = indexOfWhitespace(text);
    String nameToken = sp < 0 ? text : text.substring(0, sp);
    String value = sp < 0 ? "" : text.substring(sp).strip();
    String stereotype = defaultStereotype;
    Matcher sc = Regex.on(SCOPED, nameToken);
    if (sc.matches()) {
      nameToken = sc.group(1);
      stereotype = sc.group(2);
    }
    String name = (group + nameToken).toLowerCase(Locale.ROOT);
    if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
      value = value.substring(1, value.length() - 1);
    }
    if (nameToken.isEmpty()) {
      warnings.add(new StyleWarning(lineNo, "skinparam entry without a name ignored"));
      return;
    }
    if (value.isEmpty()) {
      warnings.add(new StyleWarning(lineNo, "skinparam '" + name + "' has no value; ignored"));
      return;
    }
    target.set(name, stereotype, value);
    if (!KnownSkinparams.isKnown(name)) {
      unknown.add(name);
      warnings.add(new StyleWarning(lineNo, "unknown skinparam '" + name + "' ignored"));
    }
  }

  private static int indexOfWhitespace(String s) {
    for (int i = 0; i < s.length(); i++) {
      if (Character.isWhitespace(s.charAt(i))) {
        return i;
      }
    }
    return -1;
  }

  /** Call at the end of input; reports an unterminated block. */
  public void finish() {
    if (inBlock) {
      warnings.add(new StyleWarning(blockLine, "skinparam block is not closed"));
      inBlock = false;
    }
  }

  public List<StyleWarning> warnings() {
    return Collections.unmodifiableList(warnings);
  }

  /** Names recorded but not recognised, in first-seen order. */
  public Set<String> unknownNames() {
    return Collections.unmodifiableSet(unknown);
  }
}
