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

import java.util.List;

/**
 * What a style lookup is for: the diagram family prefix ({@code "sequence"}, or null), the
 * element's stereotypes in source order, and an optional inline layer holding values set on the
 * element itself (looked up by the exact requested name, highest precedence).
 */
public record Selector(String family, List<String> stereotypes, SkinparamStore inline) {

  public static final Selector NONE = new Selector(null, List.of(), null);

  public Selector {
    stereotypes = stereotypes == null ? List.of() : List.copyOf(stereotypes);
  }

  public static Selector of(String family) {
    return new Selector(family, List.of(), null);
  }

  public Selector withStereotypes(List<String> st) {
    return new Selector(family, st, inline);
  }

  public Selector withInline(SkinparamStore store) {
    return new Selector(family, stereotypes, store);
  }
}
