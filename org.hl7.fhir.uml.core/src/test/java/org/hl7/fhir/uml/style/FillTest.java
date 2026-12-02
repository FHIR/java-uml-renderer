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

import org.junit.jupiter.api.Test;

class FillTest {

  @Test
  void solid() {
    Fill f = Fill.parse("#lightblue").orElseThrow();
    assertEquals("#ADD8E6", f.primary().toSvg());
    assertTrue(f instanceof Fill.Solid);
  }

  @Test
  void gradientSeparators() {
    check("#red/#blue", Fill.Direction.DIAGONAL_UP);
    check("#red|#blue", Fill.Direction.HORIZONTAL);
    check("#red-#blue", Fill.Direction.VERTICAL);
    check("#red\\#blue", Fill.Direction.DIAGONAL_DOWN);
    check("#red\\\\#blue", Fill.Direction.DIAGONAL_DOWN);
    check("red/blue", Fill.Direction.DIAGONAL_UP);
    check("#FF0000-#0000FF", Fill.Direction.VERTICAL);
  }

  private static void check(String in, Fill.Direction d) {
    Fill.Gradient g = (Fill.Gradient) Fill.parse(in).orElseThrow(() -> new AssertionError(in));
    assertEquals(d, g.direction(), in);
    assertEquals("#F00", g.from().toSvg(), in);
    assertEquals("#00F", g.to().toSvg(), in);
  }

  @Test
  void notAFill() {
    assertTrue(Fill.parse("#red/").isEmpty());
    assertTrue(Fill.parse("/#red").isEmpty());
    assertTrue(Fill.parse("hello").isEmpty());
    assertTrue(Fill.parse(null).isEmpty());
  }
}
