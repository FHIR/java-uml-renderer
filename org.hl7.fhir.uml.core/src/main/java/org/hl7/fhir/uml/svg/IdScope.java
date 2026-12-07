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
package org.hl7.fhir.uml.svg;

import java.util.function.IntFunction;
import java.util.function.Supplier;

/**
 * The id prefix of each page the current block draws (decision 1442). The renderer sets it around a block; the family
 * renderers read it when they write a page ({@code SvgWriter.write(list, fr.options(IdScope.prefix(page)))}). Outside a
 * scope every prefix is empty. Thread-confined, like the other drawing contexts.
 *
 * @apiNote Internal: not part of the supported API, which is the package {@code org.hl7.fhir.uml} (decision 1411).
 */
public final class IdScope {

  private static final ThreadLocal<IntFunction<String>> CURRENT = new ThreadLocal<>();

  private IdScope() {
  }

  /** Runs {@code body} with {@code prefixOfPage} giving the prefix of each 0-based page; restores the previous scope. */
  public static <T> T within(IntFunction<String> prefixOfPage, Supplier<T> body) {
    IntFunction<String> previous = CURRENT.get();
    CURRENT.set(prefixOfPage);
    try {
      return body.get();
    } finally {
      if (previous == null) {
        CURRENT.remove();
      } else {
        CURRENT.set(previous);
      }
    }
  }

  /** The prefix of the 0-based page {@code page} of the current block; empty outside a scope. */
  public static String prefix(int page) {
    IntFunction<String> f = CURRENT.get();
    if (f == null) {
      return "";
    }
    String p = f.apply(page);
    return p == null ? "" : p;
  }
}
