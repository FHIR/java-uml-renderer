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
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The {@code <style>} block reader and the cascade (docs/spec/style-blocks.md). */
class StyleSheetTest {

  private static StyleSheet read(String... lines) {
    StyleBlockReader r = new StyleBlockReader();
    int n = 1;
    for (String l : lines) {
      r.accept(n++, l);
    }
    r.finish();
    assertTrue(r.errors().isEmpty(), r.errors().toString());
    return r.sheet();
  }

  private static final StyleSheet.Query NODE = StyleSheet.Query.of("mindmapdiagram", "node");

  @Test
  void nestedBlocksResolveByWrapper() {
    StyleSheet s = read("<style>", "mindmapDiagram {", "  node {", "    BackgroundColor red", "  }", "}", "</style>");
    assertEquals(Optional.of("red"), s.get(NODE, "backgroundcolor"));
    assertEquals(Optional.empty(), s.get(StyleSheet.Query.of("wbsdiagram", "node"), "backgroundcolor"));
  }

  @Test
  void aClassBeatsAnElementSelectorWhateverTheOrder() {
    StyleSheet s = read("<style>", "node {", "  LineColor blue", "}", ".big {", "  LineColor green", "}",
        "node {", "  LineColor black", "}", "</style>");
    StyleSheet.Query q = new StyleSheet.Query("mindmapdiagram", java.util.List.of("node"), Set.of("big"), -1);
    assertEquals(Optional.of("green"), s.get(q, "linecolor"));
    assertEquals(Optional.of("black"), s.get(NODE, "linecolor"));
  }

  @Test
  void depthSelectorsMatchOnlyTheirLevel() {
    StyleSheet s = read("<style>", ":depth(1) {", "  FontSize 20", "}", "</style>");
    assertEquals(Optional.of("20"), s.get(new StyleSheet.Query("", java.util.List.of("node"), Set.of(), 1), "fontsize"));
    assertEquals(Optional.empty(), s.get(new StyleSheet.Query("", java.util.List.of("node"), Set.of(), 2), "fontsize"));
  }

  @Test
  void anUnclosedBlockIsReported() {
    StyleBlockReader r = new StyleBlockReader();
    r.accept(1, "<style>");
    r.accept(2, "node {");
    r.finish();
    assertEquals(1, r.errors().size());
  }

  @Test
  void aBlockAfterTheContentIsIgnoredWhenInactive() {
    StyleBlockReader r = new StyleBlockReader();
    r.setActive(false);
    r.accept(1, "<style>");
    r.accept(2, "node {");
    r.accept(3, "  LineColor red");
    r.accept(4, "}");
    r.accept(5, "</style>");
    assertTrue(r.sheet().isEmpty());
  }
}
