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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.hl7.fhir.uml.Issue;
import org.junit.jupiter.api.Test;

class SourceTextTest {

  @Test
  void decodeDropsTheByteOrderMark() {
    byte[] bom = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'a' };
    assertEquals("a", SourceText.decode(bom));
    assertEquals("héllo 日本", SourceText.decode("héllo 日本".getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  void malformedBytesBecomeReplacementCharacters() {
    assertEquals("a�b", SourceText.decode(new byte[] { 'a', (byte) 0xFF, 'b' }));
  }

  @Test
  void linesSplitOnCrLfLfAndCr() {
    assertEquals(List.of("a", "b", "c", "d"), SourceText.lines("a\r\nb\nc\rd"));
    assertEquals(List.of("a", "", "b"), SourceText.lines("a\n\nb\n"));
    assertEquals(List.of(), SourceText.lines(""));
    assertEquals(List.of("x"), SourceText.lines("﻿x"));
  }

  @Test
  void anEnDashIsAHyphenMinusBeforeAnythingReadsIt() {
    assertEquals(List.of("A -> B : a-b", "A --> B"), SourceText.lines("A \u2013> B : a\u2013b\nA \u2013-> B"));
    assertEquals(List.of("&#8211; <U+2013>"), SourceText.lines("&#8211; <U+2013>"));
  }

  @Test
  void issueReportingFollowsThePublishersRule() {
    SourceLine own = new SourceLine("x", "d.puml", 7);
    SourceLine inc = new SourceLine("y", "lib/style.iuml", 3);
    assertEquals(new Issue(Issue.Severity.ERROR, "d.puml", 7, "bad"), own.report(Issue.Severity.ERROR, "d.puml", "bad"));
    assertEquals(new Issue(Issue.Severity.ERROR, "d.puml", 0, "bad (at line 3 of style.iuml)"),
        inc.report(Issue.Severity.ERROR, "d.puml", "bad"));
  }
}
