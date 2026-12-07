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
package org.hl7.fhir.uml.conformance.compare;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The oracle image names mapped to the names the renderer writes (decision 1440). */
class PortableNameTest {

  @Test
  void charactersAreReplacedAndNamesKeptOtherwise() {
    assertEquals("flow.svg", CaseComparator.portable("flow.svg"));
    assertEquals("flow_001.svg", CaseComparator.portable("flow_001.svg"));
    assertEquals("UseCase 1_ ePRO.svg", CaseComparator.portable("UseCase 1: ePRO.svg"));
  }

  @Test
  void aNumberedDeviceNameKeepsItsNumberAfterThePortableBase() {
    assertEquals("con_.svg", CaseComparator.portable("con.svg"));
    assertEquals("con__001.svg", CaseComparator.portable("con_001.svg"));
    assertEquals("CON__002.svg", CaseComparator.portable("CON_002.svg"));
  }
}
