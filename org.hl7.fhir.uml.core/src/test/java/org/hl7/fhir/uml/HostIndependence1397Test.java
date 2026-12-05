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

package org.hl7.fhir.uml;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/**
 * Decision 1397: the output does not depend on the JVM's default locale. A locale whose digits are not ASCII
 * (Persian, Egyptian Arabic) must not reach an id, a number or a name in the SVG.
 */
class HostIndependence1397Test {

  private static final List<String> SOURCES = List.of(
      "@startuml\n\"A\" -right-> \"B\"\n\"B\" -down-> \"C\"\n@enduml\n",
      "@startuml\nAlice -> Bob : hello 12.5\n@enduml\n",
      "@startuml\nclass A {\n  +x : int\n}\nA --> B\n@enduml\n",
      "@startuml\nstart\n:step 1;\nif (x?) then (yes)\n  :a;\nelse (no)\n  :b;\nendif\nstop\n@enduml\n");

  private static List<byte[]> render(String src) {
    RenderResult r = UmlRenderer.builder().build().render(RenderRequest.of(src).sourceName("x.puml"));
    assertFalse(r.images().isEmpty(), src);
    return r.images().stream().map(RenderedImage::bytes).toList();
  }

  @Test
  void aLocaleWithOtherDigitsDoesNotChangeTheOutput() {
    Locale saved = Locale.getDefault();
    try {
      for (String src : SOURCES) {
        Locale.setDefault(Locale.ROOT);
        List<byte[]> root = render(src);
        for (String tag : List.of("fa", "ar-EG", "tr-TR", "de-DE")) {
          Locale.setDefault(Locale.forLanguageTag(tag));
          List<byte[]> other = render(src);
          assertEquals(root.size(), other.size(), tag);
          for (int i = 0; i < root.size(); i++) {
            String svg = new String(other.get(i), StandardCharsets.UTF_8);
            assertTrue(svg.chars().noneMatch(c -> c >= 0x0660 && c <= 0x06F9), tag + ": " + src);
            assertArrayEquals(root.get(i), other.get(i), tag + ": " + src);
          }
        }
      }
    } finally {
      Locale.setDefault(saved);
    }
  }

  @Test
  void theLegacyActivityEntityIdsUseAsciiDigitsUnderAPersianLocale() {
    Locale saved = Locale.getDefault();
    try {
      Locale.setDefault(Locale.forLanguageTag("fa"));
      String svg = new String(render(SOURCES.get(0)).get(0), StandardCharsets.UTF_8);
      assertTrue(svg.contains("ent0001"), svg);
    } finally {
      Locale.setDefault(saved);
    }
  }
}
