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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class ColorTest {

  private static String svg(String in) {
    return Color.parse(in).map(Color::toSvg).orElse("<none>");
  }

  @Test
  void namedColoursUseTheOracleSpellings() {
    // spec section 4.1: pink, lightblue, red, lightgreen, aqua, lightyellow
    assertEquals("#FFC0CB", svg("#pink"));
    assertEquals("#ADD8E6", svg("#lightblue"));
    assertEquals("#F00", svg("#red"));
    assertEquals("#90EE90", svg("#lightgreen"));
    assertEquals("#0FF", svg("#aqua"));
    assertEquals("#FFFFE0", svg("#lightyellow"));
    assertEquals("#FF0", svg("yellow"));
    assertEquals("#FFF", svg("White"));
  }

  @Test
  void hexForms() {
    assertEquals("#ABC", svg("#aabbcc"));
    assertEquals("#AB1234", svg("#AB1234"));
    assertEquals("#F00", svg("#f00"));
    assertEquals("#E2E2F0", svg("#e2e2f0"));
    assertEquals("#FEFFDD", svg("FEFFDD"));
  }

  @Test
  void alphaIsKeptSeparately() {
    Color c = Color.parse("#FF000080").orElseThrow();
    assertEquals("#F00", c.toSvg());
    assertEquals(128 / 255.0, c.opacity(), 1e-9);
  }

  @Test
  void transparent() {
    Color c = Color.parse("transparent").orElseThrow();
    assertTrue(c.isTransparent());
    assertEquals("none", c.toSvg());
  }

  @Test
  void garbageIsNotAColour() {
    for (String s : new String[] {"", "#", "#12", "#12345", "#GGGGGG", "notacolour", null, "#1234567890123456789012345678901234567890"}) {
      assertEquals(Optional.empty(), Color.parse(s), String.valueOf(s));
    }
  }

  @Test
  void colourTableIsComplete() {
    assertTrue(NamedColors.size() >= 147);
  }
}
