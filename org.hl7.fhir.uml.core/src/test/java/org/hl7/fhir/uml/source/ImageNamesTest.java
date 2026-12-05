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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ImageNamesTest {

  private static SourceBlock block(String name) {
    return new SourceBlock("uml", name, "f.puml", 1, 2, List.of());
  }

  private record BlockImages(String name, int count) {
  }

  private static List<String> numbered(BlockImages... blocks) {
    ImageNames.Counter names = new ImageNames.Counter("dir/case.plantuml");
    List<String> images = new ArrayList<>();
    for (BlockImages block : blocks) {
      ImageNames.BlockName name = names.next(block(block.name()));
      for (int i = 0; i < block.count(); i++) {
        images.add(name.fileName(i));
      }
      names.advance(name, block.count());
    }
    return images;
  }

  @Test
  void unnamedBlocksCountAllPages() {
    BlockImages single = new BlockImages(null, 1);
    BlockImages twoPages = new BlockImages(null, 2);
    // E01 and F05 (a leading newpage still produces two images)
    assertEquals(List.of("case.svg", "case_001.svg", "case_002.svg"), numbered(twoPages, single));
    // E03
    assertEquals(List.of("case.svg", "case_001.svg", "case_002.svg", "case_003.svg"),
        numbered(single, twoPages, single));
  }

  @Test
  void namedBlocksHaveTheirOwnSuffixesAndAdvanceByTheirExtraPages() {
    BlockImages single = new BlockImages(null, 1);
    BlockImages flow = new BlockImages("flow", 3);
    // G01
    assertEquals(List.of("case.svg", "flow.svg", "flow_001.svg", "flow_002.svg", "case_003.svg",
        "other.svg", "other_001.svg", "case_005.svg"),
        numbered(single, flow, single, new BlockImages("other", 2), single));
    // G02
    assertEquals(List.of("flow.svg", "flow_001.svg", "flow_002.svg", "case_002.svg", "case_003.svg"),
        numbered(flow, single, single));
  }

  @Test
  void blocksWithoutImagesCountAsOne() {
    BlockImages single = new BlockImages(null, 1);
    // F01 and G03
    assertEquals(List.of("case.svg", "case_002.svg"), numbered(single, new BlockImages(null, 0), single));
    assertEquals(List.of("case.svg", "case_001.svg"), numbered(single, new BlockImages("broken", 0), single));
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
