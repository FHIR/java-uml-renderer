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

import java.util.Random;
import org.junit.jupiter.api.Test;

class NumbersTest {

  @Test
  void formatsLikeTheReferenceOutput() {
    assertEquals("0", Numbers.format(0));
    assertEquals("0", Numbers.format(-0.0));
    assertEquals("0", Numbers.format(-0.0004));
    assertEquals("1", Numbers.format(1.0));
    assertEquals("-1", Numbers.format(-1));
    assertEquals("0.5", Numbers.format(0.5));
    assertEquals("30.488", Numbers.format(30.488));
    assertEquals("30.488", Numbers.format(30.4879999));
    assertEquals("0.3", Numbers.format(0.1 + 0.2));
    assertEquals("2.05", Numbers.format(2.05));
    assertEquals("100", Numbers.format(99.9996));
    assertEquals("0.001", Numbers.format(0.001));
    assertEquals("0.01", Numbers.format(0.01));
    assertEquals("123456", Numbers.format(123456));
  }

  @Test
  void nonFiniteAndHugeValuesAreSafe() {
    assertEquals("0", Numbers.format(Double.NaN));
    assertEquals("0", Numbers.format(Double.POSITIVE_INFINITY));
    assertEquals("0", Numbers.format(Double.NEGATIVE_INFINITY));
    assertEquals("10000000", Numbers.format(1e300));
    assertEquals("-10000000", Numbers.format(-1e300));
  }

  @Test
  void neverExponentNeverMoreThanThreeDecimals() {
    Random r = new Random(1);
    for (int i = 0; i < 20000; i++) {
      double v = (r.nextDouble() - 0.5) * Math.pow(10, r.nextInt(12) - 4);
      String s = Numbers.format(v);
      assertFalse(s.contains("e") || s.contains("E"), s);
      assertFalse(s.equals("-0"), s);
      int dot = s.indexOf('.');
      if (dot >= 0) {
        assertFalse(s.endsWith("0"), s);
        assertFalse(s.length() - dot - 1 > 3, s);
      }
      assertEquals(s, Numbers.format(Double.parseDouble(s)), "idempotent for " + v);
    }
  }
}
