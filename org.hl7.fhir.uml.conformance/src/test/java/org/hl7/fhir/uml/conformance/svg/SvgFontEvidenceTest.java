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
package org.hl7.fhir.uml.conformance.svg;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SvgFontEvidenceTest {
  @TempDir Path directory;

  @Test
  void comparesTheFirstChangedElementAndTextEvenWhenCanvasIsIdentical() throws Exception {
    String svg = """
        <svg width="99px" height="45px">
          <rect width="%s" height="17"/>
          <text x="12" y="%s" font-family="sans-serif" font-size="14" font-style="italic"
                textLength="%s">Alice</text>
        </svg>
        """;
    Path measured = Files.writeString(directory.resolve("measured.svg"), svg.formatted(40, 29, 34));
    Path expected = Files.writeString(directory.resolve("expected.svg"), svg.formatted(39, 30, 33));
    String evidence = SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", measured, expected),
        BuiltInTextMeasurer.instance());
    assertTrue(evidence.contains("firstElement=1 measured <rect> width=\"40\" expected <rect> width=\"39\""), evidence);
    assertTrue(evidence.contains("firstText=0 text=\"Alice\" family=\"sans-serif\" style=italic size=14.0"), evidence);
    assertTrue(evidence.contains("measured width=34 height=") && evidence.contains(" ascent="), evidence);
    assertTrue(evidence.contains("width=\"33\" height=unrecorded ascent=unrecorded"), evidence);
  }

  @Test
  void aMissingImageIsReportedAlongsideTheExistingSide() throws Exception {
    Path measured = Files.writeString(directory.resolve("measured.svg"), "<svg/>");
    String evidence = SvgFontEvidence.describe(new SvgFontEvidence.Pair("a.svg", measured,
        directory.resolve("absent.svg")), BuiltInTextMeasurer.instance());
    assertTrue(evidence.contains("measured=present expected=missing"), evidence);
  }
}
