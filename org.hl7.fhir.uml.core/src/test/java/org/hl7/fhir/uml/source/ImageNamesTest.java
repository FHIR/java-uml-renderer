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
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

class ImageNamesTest {

  private static SourceBlock block(String name) {
    return new SourceBlock("uml", name, "f.puml", 1, 2, List.of());
  }

  @Test
  void unnamedBlocksUseTheStemAndACounter() {
    List<ImageNames.BlockName> n = ImageNames.assign("dir/seq.plantuml",
        List.of(block(null), block("x"), block(null), block(null)));
    assertEquals("seq.svg", n.get(0).fileName(0));
    assertEquals("x.svg", n.get(1).fileName(0));
    assertEquals("seq_001.svg", n.get(2).fileName(0));
    assertEquals("seq_002.svg", n.get(3).fileName(0));
    assertEquals("seq_002.svg", n.get(2).fileName(1));
  }

  @Test
  void declaredNamesAreReducedToAFileName() {
    assertEquals("a", ImageNames.fromDeclared("a"));
    assertEquals("a", ImageNames.fromDeclared("a.SVG"));
    assertEquals("a", ImageNames.fromDeclared("a.png"));
    assertEquals("a.txt", ImageNames.fromDeclared("a.txt"));
    assertEquals("a b", ImageNames.fromDeclared(" x\\y/a b "));
    assertNull(ImageNames.fromDeclared("x/"));
    assertNull(ImageNames.fromDeclared(""));
    assertNull(ImageNames.fromDeclared(".."));
    assertNull(ImageNames.fromDeclared(".svg"));
    assertNull(ImageNames.fromDeclared(null));
  }

  @Test
  void stem() {
    assertEquals("a.b", ImageNames.stem("a.b.puml"));
    assertEquals("noext", ImageNames.stem("x/noext"));
    assertEquals("c", ImageNames.stem("a\\b\\c.plantuml"));
    assertEquals("flow_001.svg", ImageNames.fileName("flow", 1));
    assertEquals("flow_123.svg", ImageNames.fileName("flow", 123));
  }
}
