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
package org.hl7.fhir.uml.graph.clazz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.junit.jupiter.api.Test;

/** The {@code <style>} rules of a class diagram (class.md 11.1, 15.7; decision 1342): the page furniture selectors. */
class ClassStyleBlocksTest {

  private static SkinparamStore apply(String... lines) {
    SkinparamStore s = new SkinparamStore();
    ClassStyleBlocks.apply(List.of(lines), s);
    return s;
  }

  @Test
  void theFurnitureSelectorsTakeTheirOwnPrefix() {
    SkinparamStore s = apply("title {", "FontColor red", "FontSize 20", "}", "header {", "FontSize 9", "}",
        "footer { FontColor blue }", "caption { FontName Courier }", "legend { BackgroundColor yellow }");
    assertEquals("red", s.get("titlefontcolor").orElse(""));
    assertEquals("20", s.get("titlefontsize").orElse(""));
    assertEquals("9", s.get("headerfontsize").orElse(""));
    assertEquals("blue", s.get("footerfontcolor").orElse(""));
    assertEquals("Courier", s.get("captionfontname").orElse(""));
    assertEquals("yellow", s.get("legendbackgroundcolor").orElse(""));
  }

  @Test
  void aHeaderRuleSizeAlsoSetsTheNameLineOfClassesAndObjects() {
    SkinparamStore s = apply("header {", "FontSize 9", "}");
    assertEquals("9", s.get("classfontsize").orElse(""));
    assertEquals("9", s.get("objectheaderfontsize").orElse(""));
    // a footer rule does not
    SkinparamStore f = apply("footer {", "FontSize 9", "}");
    assertFalse(f.get("classfontsize").isPresent());
  }

  @Test
  void aClassRuleReachesTheNameTheStereotypeAndTheMembers() {
    SkinparamStore s = apply("class {", "FontColor green", "}");
    assertEquals("green", s.get("classfontcolor").orElse(""));
    assertEquals("green", s.get("classattributefontcolor").orElse(""));
    assertEquals("green", s.get("classstereotypefontcolor").orElse(""));
  }

  @Test
  void classdiagramWrapperAndStereotypeSelectorsAreRead() {
    SkinparamStore s = apply("classDiagram {", "title {", "FontSize 30", "}", ".warn {", "BackgroundColor pink", "}", "}");
    assertEquals("30", s.get("titlefontsize").orElse(""));
    assertEquals("pink", s.get("classbackgroundcolor", "warn").orElse(""));
  }

  @Test
  void anElementOfAnotherFamilyOrAnUnknownPropertyIsIgnored() {
    SkinparamStore s = apply("sequence {", "FontColor red", "}", "title {", "Shadowing true", "}");
    assertTrue(s.get("titlefontcolor").isEmpty());
    assertTrue(s.get("titleshadowing").isEmpty());
  }
}
