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

/**
 * Writer options.
 *
 * @param fixedDimensions true (the default, {@code svgDimensionStyle true}) writes {@code width},
 *     {@code height} and a matching {@code style}; false writes only the {@code viewBox}, so the page
 *     can size the image
 * @param idPrefix prefix for every written {@code id} (letters, digits, underscore, hyphen; anything
 *     else is dropped), so several images inlined in one page never share an id (OUT-02)
 */
public record SvgOptions(boolean fixedDimensions, String idPrefix) {

  /** Canonical constructor: cleans the prefix. */
  public SvgOptions {
    StringBuilder sb = new StringBuilder();
    String raw = idPrefix == null ? "" : idPrefix;
    for (char c : raw.toCharArray()) {
      if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_'
          || c == '-') {
        sb.append(c);
      }
    }
    idPrefix = sb.toString();
  }

  /** Fixed dimensions, no id prefix. */
  public static SvgOptions defaults() {
    return new SvgOptions(true, "");
  }

  /** The same options with the given dimension mode. */
  public SvgOptions withFixedDimensions(boolean fixed) {
    return new SvgOptions(fixed, idPrefix);
  }

  /** The same options with the given id prefix. */
  public SvgOptions withIdPrefix(String prefix) {
    return new SvgOptions(fixedDimensions, prefix);
  }
}
