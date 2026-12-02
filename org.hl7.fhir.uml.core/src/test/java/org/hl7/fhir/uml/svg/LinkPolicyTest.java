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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class LinkPolicyTest {

  @ParameterizedTest
  @ValueSource(strings = {
    "http://example.org", "https://example.org/a?b=c#d", "HTTPS://EXAMPLE.ORG", "mailto:a@b.example",
    "Patient.html", "../a/b.html", "./x", "/abs/path.html", "a/b:c", "?q=1", "#top", "#", "my page.html",
    "  https://example.org  "})
  void allowed(String href) {
    assertTrue(LinkPolicy.isAllowed(href), href);
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "javascript:alert(1)", "JavaScript:alert(1)", " javascript:alert(1)", "java\tscript:alert(1)",
    "java\nscript:alert(1)", "java\rscript:x", "\u0001javascript:x", "javascript&colon;alert(1)x:y",
    "data:text/html,x", "vbscript:x", "file:///etc/passwd", "ftp://h/f", "blob:http://x/y",
    "tel:123", "view-source:http://x", "//evil.example/x", "\\\\evil\\x", "/\\evil", "x:y", "1http:x",
    "ht tp://x", "", "   ", "http://x/\u0085y"})
  void refused(String href) {
    assertNull(LinkPolicy.sanitize(href), href);
  }

  @Test
  void nullAndOversizedAreRefused() {
    assertFalse(LinkPolicy.isAllowed(null));
    assertFalse(LinkPolicy.isAllowed("a".repeat(5000)));
  }

  @Test
  void sanitizeTrims() {
    assertEquals("https://example.org", LinkPolicy.sanitize("  https://example.org "));
  }
}
