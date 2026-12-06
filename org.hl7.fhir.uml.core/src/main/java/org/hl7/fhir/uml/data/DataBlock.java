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
package org.hl7.fhir.uml.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.model.CommonCommandParser;
import org.hl7.fhir.uml.model.CommonCommands;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.style.SkinparamStore;

/**
 * One preprocessed {@code @startjson} or {@code @startyaml} block taken apart: the data value (absent when the text is
 * not data of the language), the {@code #highlight} paths, the {@code <style>} settings, and the skinparams and common
 * commands (title, header, ...) that were written around the data.
 *
 * @param yaml true for {@code @startyaml}
 * @param value the data, or null when the body is not valid (the diagram then shows a one-line message)
 * @param highlights each {@code #highlight} path as its list of keys
 * @param style the {@code <style>} settings
 * @param skinparams the skinparams that were set
 * @param commands the common commands
 */
public record DataBlock(boolean yaml, DataValue value, List<List<String>> highlights, DataStyle style,
    SkinparamStore skinparams, CommonCommands commands) {

  private static final Pattern HIGHLIGHT = Regex.compile("^\\s*+#\\s*+highlight\\s++(.*)$", Pattern.CASE_INSENSITIVE);
  private static final Pattern QUOTED_TITLE = Regex.compile("^\\s*title\\s+\"[^\"]*\"\\s*$", Pattern.CASE_INSENSITIVE);

  /** Reads a block or throws a data limit error. {@code yaml} says which language the body is. */
  static DataBlock read(PreprocessResult pre, boolean yaml, Limits limits) {
    SkinparamStore sp = new SkinparamStore();
    SkinparamReader reader = new SkinparamReader(sp);
    CommonCommandParser common = new CommonCommandParser();
    List<List<String>> highlights = new ArrayList<>();
    List<String> styleLines = new ArrayList<>();
    List<String> data = new ArrayList<>();
    boolean inStyle = false;
    boolean quotedTitle = false;
    for (SourceLine sl : pre.lines()) {
      String t = sl.text();
      String stripped = t.strip();
      if (inStyle) {
        if (stripped.equalsIgnoreCase("</style>")) {
          inStyle = false;
        } else {
          styleLines.add(t);
        }
        continue;
      }
      if (stripped.equalsIgnoreCase("<style>")) {
        inStyle = true;
        continue;
      }
      // Data reading has no cumulative layout deadline. Still bound an individual directive scan.
      switch (Regex.within(LayoutClock.after(limits.layoutBudget()), () -> directive(sl, highlights, reader, common))) {
        case DATA -> data.add(t);
        case QUOTED_TITLE -> quotedTitle = true;
        case OTHER -> { }
      }
    }
    reader.finish();
    common.finish();
    int maxValues = limits.maxElements();
    int maxDepth = limits.maxNestingDepth();
    Optional<DataValue> v = yaml ? YamlReader.read(data, maxValues, maxDepth)
        : JsonReader.read(String.join("\n", data), maxValues, maxDepth);
    CommonCommands cc = common.build();
    if (quotedTitle && cc.title() != null) {
      // unlike the other diagram types, a data diagram keeps the quotes of a quoted title
      CommonCommands.FurnitureText t = cc.title();
      cc = new CommonCommands(new CommonCommands.FurnitureText("\"" + t.text() + "\"", t.align(), t.sourceLine()),
          cc.header(), cc.footer(), cc.caption(), cc.legend(), cc.scale(), cc.visibilities());
    }
    return new DataBlock(yaml, v.orElse(null), highlights, DataStyle.read(styleLines, yaml), sp, cc);
  }

  private enum LineKind { DATA, OTHER, QUOTED_TITLE }

  private static LineKind directive(SourceLine line, List<List<String>> highlights, SkinparamReader reader,
      CommonCommandParser common) {
    String text = line.text();
    Matcher h = Regex.on(HIGHLIGHT, text);
    if (h.matches()) {
      highlights.add(path(h.group(1)));
      return LineKind.OTHER;
    }
    if (text.stripLeading().startsWith("!")) {
      return LineKind.OTHER;
    }
    if (reader.accept(line.line(), text) || common.accept(line.line(), text)) {
      return Regex.on(QUOTED_TITLE, text).matches() ? LineKind.QUOTED_TITLE : LineKind.OTHER;
    }
    return LineKind.DATA;
  }

  private static List<String> path(String text) {
    List<String> out = new ArrayList<>();
    int start = text.indexOf('"');
    while (start >= 0) {
      int end = start + 1;
      while (end < text.length() && text.charAt(end) != '"') {
        end += text.charAt(end) == '\\' ? 2 : 1;
      }
      if (end >= text.length()) {
        break;
      }
      out.add(text.substring(start + 1, end).replace("\\\"", "\"").replace("\\\\", "\\"));
      start = text.indexOf('"', end + 1);
    }
    return out;
  }
}
