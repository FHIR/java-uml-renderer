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
package org.hl7.fhir.uml.graph;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.model.CommonCommandParser;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.Theme;
import org.hl7.fhir.uml.style.Themes;

/**
 * The source-order replay of a graph diagram's shared statements (decision 1010; the theme hook of decision 1100):
 * a {@code !theme} line applies its theme for the diagram's family into the skinparam store at its position, so a
 * skinparam before it is replaced and one after it wins; {@code <style>} blocks are collected for the family's own
 * style reader; every other line goes to the skinparam reader, then the common-command parser. Any graph renderer
 * (class, object, description, state) calls {@link #replay} instead of writing its own loop.
 */
public final class DirectiveReplay {

  private DirectiveReplay() {
  }

  /**
   * One shared statement.
   *
   * @param keyword the lower-case keyword ({@code theme}, {@code style}, {@code skinparam} ...)
   * @param lines   every line of the statement
   * @param line    the source line of the first one, 0 when unknown
   */
  public record Item(String keyword, List<String> lines, int line) {
  }

  /**
   * The outcome: the theme applied last (null when none) and the lines of every {@code <style>} block.
   *
   * @param theme      the last built-in theme applied, or null
   * @param styleLines the lines of the {@code <style>} blocks in order
   */
  public record Result(Theme theme, List<String> styleLines) {
  }

  /** Replays the statements in order; the caller then calls {@code finish()} on the reader and the parser. */
  public static Result replay(List<Item> items, Theme.Family family, SkinparamStore store, SkinparamReader reader,
      CommonCommandParser common) {
    Theme theme = null;
    List<String> styleLines = new ArrayList<>();
    for (Item it : items) {
      if (it.keyword().equals("theme")) {
        for (String l : it.lines()) {
          theme = Themes.apply(l, store, family).orElse(theme);
        }
        continue;
      }
      if (it.keyword().equals("style")) {
        styleLines.addAll(it.lines());
        continue;
      }
      for (int i = 0; i < it.lines().size(); i++) {
        String l = it.lines().get(i);
        if (!reader.accept(it.line() + i, l)) {
          common.accept(it.line() + i, l);
        }
      }
    }
    return new Result(theme, styleLines);
  }
}
