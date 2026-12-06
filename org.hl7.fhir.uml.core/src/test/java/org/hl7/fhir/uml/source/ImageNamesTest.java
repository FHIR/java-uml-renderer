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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
  void declaredNamesWithoutAFolderKeepTheirFileName() {
    assertEquals("a", ImageNames.fromDeclared("a"));
    assertEquals("a", ImageNames.fromDeclared("a.SVG"));
    assertEquals("a", ImageNames.fromDeclared("a.png"));
    assertEquals("a.txt", ImageNames.fromDeclared("a.txt"));
    assertEquals("a.svg", ImageNames.fromDeclared("a.svg.svg"), "only one suffix is dropped");
    assertEquals("UseCase 1: ePRO", ImageNames.fromDeclared("UseCase 1: ePRO"));
    assertEquals("con", ImageNames.fromDeclared("con"), "the library refuses no name");
    assertNull(ImageNames.fromDeclared(""));
    assertNull(ImageNames.fromDeclared("  "));
    assertNull(ImageNames.fromDeclared(".."));
    assertNull(ImageNames.fromDeclared("."));
    assertNull(ImageNames.fromDeclared(".svg"));
    assertNull(ImageNames.fromDeclared(null));
  }

  /** docs/spec/image-names.md 8.1, with the flat names of examples 11 to 34 and SRC-02-folder-names. */
  @Test
  void folderSegmentsAreKeptJoinedWithUnderscores() {
    assertEquals("a_x", ImageNames.fromDeclared("a/x"));
    assertEquals("b_x", ImageNames.fromDeclared("b/x"));
    assertEquals("x", ImageNames.fromDeclared("x"));
    assertEquals("a_x", ImageNames.fromDeclared("a\\x"), "step 1: a backslash is a separator");
    assertEquals("x_a b", ImageNames.fromDeclared(" x\\y/../a b "), "step 1: trimmed");
    assertEquals("A_X", ImageNames.fromDeclared("A/X"));
    assertEquals("a_b_x", ImageNames.fromDeclared("a_b/x"));
    assertEquals("a_b_x", ImageNames.fromDeclared("a/b/x"));
    assertEquals("a_x_001", ImageNames.fromDeclared("a/x_001"));
    assertEquals("sub_folder_picture", ImageNames.fromDeclared("sub/folder/picture.svg"));
    assertEquals("a.svg_x", ImageNames.fromDeclared("a.svg/x"), "step 4: the suffix only of the file part");
    assertEquals("a_b_x", ImageNames.fromDeclared("a/./b//x.png"), "steps 4 and 5");
  }

  @Test
  void theFolderPartIsNormalised() {
    assertEquals("a_x", ImageNames.fromDeclared("./a//x"));
    assertEquals("x", ImageNames.fromDeclared("./x"));
    assertEquals("x", ImageNames.fromDeclared("/x"));
    assertEquals("x", ImageNames.fromDeclared("../x"), "a .. with nothing before it is dropped");
    assertEquals("x", ImageNames.fromDeclared("a/../x"));
    assertEquals("a_x", ImageNames.fromDeclared("a/b/c/../../x"));
    assertEquals("b_x", ImageNames.fromDeclared("../../a/../b/x"));
    assertEquals("server_x", ImageNames.fromDeclared("\\\\server\\x"));
  }

  @Test
  void aDriveIsDroppedOnlyAsTheFirstFolderSegment() {
    assertEquals("d_x", ImageNames.fromDeclared("C:\\d\\x"));
    assertEquals("x", ImageNames.fromDeclared("C:\\x"));
    assertEquals("diagrams_flow", ImageNames.fromDeclared("c:/diagrams/flow"));
    assertEquals("C:x", ImageNames.fromDeclared("C:x"), "a bare drive with a name is the file part");
    assertEquals("C:", ImageNames.fromDeclared("C:"));
    assertEquals("C:", ImageNames.fromDeclared("C:.svg"));
    assertEquals("C:_x", ImageNames.fromDeclared("/C:/x"), "not at the very start of the name");
    assertEquals("a_C:_x", ImageNames.fromDeclared("a/C:/x"));
    assertEquals("CD:_x", ImageNames.fromDeclared("CD:/x"), "two letters are not a drive");
    assertEquals("1:_x", ImageNames.fromDeclared("1:/x"), "a digit is not a drive");
  }

  @Test
  void folderOnlyNamesHaveNoName() {
    assertNull(ImageNames.fromDeclared("x/"));
    assertNull(ImageNames.fromDeclared("some/folder/"));
    assertNull(ImageNames.fromDeclared("a//"));
    assertNull(ImageNames.fromDeclared("a\\"));
    assertNull(ImageNames.fromDeclared("./"));
    assertNull(ImageNames.fromDeclared("a/."), "step 4: checked before the folder part is normalised");
    assertNull(ImageNames.fromDeclared("a/.."));
    assertNull(ImageNames.fromDeclared("a/.svg"));
    assertNull(ImageNames.fromDeclared("a/..PNG"));
  }

  @Test
  void controlCharactersBecomeUnderscoresInEverySegment() {
    assertEquals("a_x_y", ImageNames.fromDeclared("a/x\u0001y"));
    assertEquals("a_b_x", ImageNames.fromDeclared("a\u0000b/x"));
    assertEquals("x", ImageNames.fromDeclared("x\u0001"), "step 1 trims a control character at the end");
  }

  @Test
  void suffixesAreComparedIgnoringAsciiCaseOnly() {
    // U+017F (long s) upper-cases to S, and U+0130 lower-cases to two characters; neither is ASCII
    assertEquals("x.\u017fvg", ImageNames.fromDeclared("x.\u017fvg"));
    assertEquals("\u0130", ImageNames.fromDeclared("\u0130.SVG"));
  }

  @Test
  void theNameKeyIgnoresCaseAndUnicodeNormalisation() {
    assertEquals(ImageNames.key("\u0130.svg"), ImageNames.key("I\u0307.svg"));
    assertEquals("i\u0307.svg", ImageNames.key("\u0130.svg"));
    assertEquals(ImageNames.key("\u00e9.svg"), ImageNames.key("e\u0301.svg"));
    assertEquals(ImageNames.key("\u00c9.svg"), ImageNames.key("e\u0301.SVG"));
    assertEquals("\u00e9.svg", ImageNames.key("E\u0301.svg"), "the key is in NFC");
    assertEquals(ImageNames.key("Flow.svg"), ImageNames.key("FLOW.svg"));
    assertNotEquals(ImageNames.key("\u0131.svg"), ImageNames.key("I.svg"), "the dotless i is a known limitation");
    assertNotEquals(ImageNames.key("a_x.svg"), ImageNames.key("a x.svg"));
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
