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
package org.hl7.fhir.uml.text;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The non-Latin text rules of spec/text-nonlatin.md: guillemets, zero-width characters (stored oracle values). */
class NonLatinTextTest {

  private final JdkTextMeasurer m = new JdkTextMeasurer();
  private final FontSpec f = FontSpec.of(13);

  @Test
  void aWrittenPairBecomesGuillemetsWithOneInnerSpaceDropped() {
    assertEquals("\u00ABns\u00BB y", Guillemets.apply("<<ns>> y"));
    assertEquals("\u00ABSpaced\u00BB", Guillemets.apply("<< Spaced >>"));
    assertEquals("\u00AB Two \u00BB", Guillemets.apply("<<  Two  >>"));
    assertEquals("\u00AB \u00BB", Guillemets.apply("<< >>"));
    assertEquals("\u00ABA B\u00BB", Guillemets.apply("<<A B>>"));
  }

  @Test
  void adjacentTripleAndNestedBracketsConvertTheInnermostClosedPair() {
    assertEquals("\u00ABa\u00BB\u00ABb\u00BB", Guillemets.apply("<<a>><<b>>"));
    assertEquals("<\u00ABtri\u00BB>", Guillemets.apply("<<<tri>>>"));
    assertEquals("<<a \u00ABnested\u00BB b>>", Guillemets.apply("<<a <<nested>> b>>"));
  }

  @Test
  void unpairedBracketsAndWrittenGuillemetsStay() {
    assertEquals("<< unclosed", Guillemets.apply("<< unclosed"));
    assertEquals("closing >> only", Guillemets.apply("closing >> only"));
    assertEquals("\u00AB real \u00BB kept", Guillemets.apply("\u00AB real \u00BB kept"));
  }

  @Test
  void zeroWidthCharactersMeasureNothingAndTheKeycapIsTheDigit() {
    double a = m.width("a", f);
    assertEquals(a, m.width("a\uFE0F", f), 1e-9);
    assertEquals(a, m.width("a\u00AD", f), 1e-9);
    assertEquals(a, m.width("a\uDB40\uDD00", f), 1e-9); // U+E0100, a variation selector
    assertEquals(m.width("1", f), m.width("1\uFE0F\u20E3", f), 1e-9);
    assertEquals(0, m.width("\uFE0F", f), 1e-9);
  }

  @Test
  void aRunOfOnlyEnEmOrThinSpacesMeasuresItsFractionOfTheEm() {
    assertEquals(65, m.width("\u2002".repeat(10), f), 1e-9);
    assertEquals(130, m.width("\u2003".repeat(10), f), 1e-9);
    assertEquals(26, m.width("\u2009".repeat(10), f), 1e-9);
  }
}
