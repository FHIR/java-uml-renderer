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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.SourceBlock;
import org.hl7.fhir.uml.source.SourceText;
import org.junit.jupiter.api.Test;

/** SRC-08: the case file has a byte-order mark, CRLF endings, no final newline and non-ASCII text. */
class EncodingCaseTest {

  @Test
  void bomCrlfAndNonAsciiTextSurvive() throws IOException {
    byte[] bytes = Files.readAllBytes(TestPaths.repoRoot().resolve("testdata/features/source/"
        + "SRC-08-encoding-and-line-endings/case.puml"));
    assertEquals(0xEF, bytes[0] & 0xFF, "the case file must keep its byte-order mark");
    String text = SourceText.decode(bytes);
    BlockSplitter.Result r = BlockSplitter.split("case.puml", text, Limits.defaults());
    assertEquals(1, r.blocks().size());
    SourceBlock b = r.blocks().get(0);
    assertEquals(List.of("Alice -> Bob : héllo wörld 日本語", "Bob -> Alice"),
        b.lines().stream().map(l -> l.text()).toList());
    assertEquals(2, b.lines().get(0).line());
  }
}
