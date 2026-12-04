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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SkinparamReaderTest {

  private static SkinparamReader read(SkinparamStore store, String... lines) {
    SkinparamReader r = new SkinparamReader(store);
    for (int i = 0; i < lines.length; i++) {
      r.accept(i + 1, lines[i]);
    }
    r.finish();
    return r;
  }

  @Test
  void aStatementWithOnlyANameIsNameOnly() {
    assertTrue(SkinparamReader.isNameOnly("skinparam handwritten"));
    assertTrue(SkinparamReader.isNameOnly("  SKINPARAM sequence "));
    assertFalse(SkinparamReader.isNameOnly("skinparam"));
    assertFalse(SkinparamReader.isNameOnly("skinparam sequence {"));
    assertFalse(SkinparamReader.isNameOnly("skinparam sequence{"));
    assertFalse(SkinparamReader.isNameOnly("skinparam handwritten true"));
  }

  @Test
  void flatForm() {
    SkinparamStore s = new SkinparamStore();
    SkinparamReader r = read(s, "skinparam classBackgroundColor #ABCDEF", "SKINPARAM defaultFontName \"Arial\"");
    assertEquals(Optional.of("#ABCDEF"), s.get("classbackgroundcolor"));
    assertEquals(Optional.of("Arial"), s.get("defaultfontname"));
    assertTrue(r.warnings().isEmpty());
  }

  @Test
  void blockFormEqualsFlatForm() {
    SkinparamStore block = new SkinparamStore();
    read(block, "skinparam class {", "  BackgroundColor #123456", "  ' a comment", "", "  BorderColor red", "}");
    SkinparamStore flat = new SkinparamStore();
    read(flat, "skinparam classBackgroundColor #123456", "skinparam classBorderColor red");
    assertEquals(flat.keys(), block.keys());
    assertEquals(Optional.of("#123456"), block.get("classbackgroundcolor"));
    assertEquals(Optional.of("red"), block.get("classbordercolor"));
  }

  @Test
  void stereotypeScopedFlatAndBlock() {
    SkinparamStore s = new SkinparamStore();
    SkinparamReader r =
        read(
            s,
            "skinparam classBackgroundColor<<Resource>> #AAAAAA",
            "skinparam class {",
            "  BackgroundColor<<Profile>> #BBBBBB",
            "}",
            "skinparam class<<Ext>> {",
            "  BackgroundColor #CCCCCC",
            "}");
    assertEquals(Optional.of("#AAAAAA"), s.get("classbackgroundcolor", "Resource"));
    assertEquals(Optional.of("#BBBBBB"), s.get("classbackgroundcolor", "Profile"));
    assertEquals(Optional.of("#CCCCCC"), s.get("classbackgroundcolor", "Ext"));
    assertEquals(Optional.empty(), s.get("classbackgroundcolor"));
    assertTrue(r.warnings().isEmpty(), r.warnings().toString());
  }

  @Test
  void unknownNamesAreRecordedNotFatal() {
    SkinparamStore s = new SkinparamStore();
    SkinparamReader r = read(s, "skinparam sequenceMessageFontSize 20", "skinparam shadowing false", "skinparam fooBarBaz 1");
    assertEquals(List.of("sequencemessagefontsize", "foobarbaz"), List.copyOf(r.unknownNames()));
    assertEquals(2, r.warnings().size());
    assertEquals(1, r.warnings().get(0).line());
    // still stored so a layer can look at it
    assertEquals(Optional.of("20"), s.get("sequencemessagefontsize"));
    assertTrue(KnownSkinparams.isKnown("shadowing"));
  }

  @Test
  void malformedInputWarnsAndNeverThrows() {
    SkinparamStore s = new SkinparamStore();
    SkinparamReader r = read(s, "skinparam", "skinparam shadowing", "skinparam class {", "BackgroundColor");
    assertFalse(r.warnings().isEmpty());
    assertTrue(s.isEmpty());
  }

  @Test
  void nonSkinparamLinesAreNotConsumed() {
    SkinparamReader r = new SkinparamReader(new SkinparamStore());
    assertFalse(r.accept(1, "Alice -> Bob : skinparam"));
    assertFalse(r.accept(2, "participant Alice"));
  }
}
