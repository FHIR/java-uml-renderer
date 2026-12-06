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
package org.hl7.fhir.uml;

import java.util.List;

/**
 * The outcome of one {@link UmlRenderer#render} call: the images that were produced and every issue found. A block
 * with an error produces no image, so a source can have both images and error issues.
 *
 * @param images the images in source order; in results from the renderer no two names are equal ignoring case and
 *               Unicode normalisation (the name key, {@code ImageNames.key})
 * @param issues errors and warnings, in the order found
 */
public record RenderResult(List<RenderedImage> images, List<Issue> issues) {

  public RenderResult {
    images = List.copyOf(images);
    issues = List.copyOf(issues);
  }

  /** True if any issue is an error. */
  public boolean hasErrors() {
    return issues.stream().anyMatch(Issue::isError);
  }
}
