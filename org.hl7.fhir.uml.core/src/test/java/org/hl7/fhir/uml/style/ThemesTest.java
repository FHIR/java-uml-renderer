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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The built-in themes and the {@code !theme} line (PRE-09, PRE-10; docs/spec/themes.md). */
class ThemesTest {

  @Test
  void everyBuiltInThemeLoadsWithValuesForEveryImplementedFamily() {
    for (String name : Themes.NAMES) {
      Theme t = Themes.find(name).orElseThrow();
      assertEquals(name, t.name());
      for (Theme.Family f : new Theme.Family[] {Theme.Family.SEQUENCE, Theme.Family.ACTIVITY, Theme.Family.MINDMAP}) {
        assertFalse(t.values(f).isEmpty(), name + " " + f);
      }
    }
  }

  @Test
  void onlySpacelabScales() {
    assertEquals(25.0 / 24, Themes.find("spacelab").orElseThrow().scale(), 1e-9);
    for (String n : new String[] {"plain", "toy", "vibrant"}) {
      assertFalse(Themes.find(n).orElseThrow().scales(), n);
    }
  }

  @Test
  void aThemeLineIsReadWithOrWithoutItsKeyword() {
    assertEquals(new Themes.Ref("plain", null), Themes.parse("!theme plain").orElseThrow());
    assertEquals(new Themes.Ref("plain", null), Themes.parse("  !THEME   plain  ").orElseThrow());
    assertEquals(new Themes.Ref("plain", null), Themes.parse("plain").orElseThrow());
    assertEquals(new Themes.Ref("ihe-ro", "./themes"), Themes.parse("!theme ihe-ro from ./themes").orElseThrow());
    assertTrue(Themes.isThemeLine("!theme x"));
    assertFalse(Themes.isThemeLine("!themes x"));
    assertFalse(Themes.isThemeLine("skinparam x"));
  }

  @Test
  void anUnknownThemeAndAnyFromFormCannotBeLoaded() {
    assertEquals("Theme 'nosuchtheme' is unavailable",
        Themes.problem(Themes.parse("!theme nosuchtheme").orElseThrow()).orElseThrow());
    assertEquals("Theme 'mine' cannot be loaded from ./themes",
        Themes.problem(Themes.parse("!theme mine from ./themes").orElseThrow()).orElseThrow());
    // a built-in name does not make the file form loadable: nothing is read from a directory
    assertTrue(Themes.problem(Themes.parse("!theme plain from ./x").orElseThrow()).isPresent());
    assertTrue(Themes.problem(Themes.parse("!theme plain").orElseThrow()).isEmpty());
  }

  @Test
  void aThemeReplacesEarlierSkinparamsAndLaterOnesReplaceTheTheme() {
    SkinparamStore s = new SkinparamStore();
    s.set("participantbackgroundcolor", "pink");
    Themes.apply("!theme plain", s, Theme.Family.SEQUENCE);
    assertEquals("#FFFFFF", s.get("participantbackgroundcolor").orElseThrow());
    s.set("participantbackgroundcolor", "pink");
    assertEquals("pink", s.get("participantbackgroundcolor").orElseThrow());
  }

  @Test
  void applyingAnUnknownThemeChangesNothing() {
    SkinparamStore s = new SkinparamStore();
    assertTrue(Themes.apply("!theme nope", s, Theme.Family.SEQUENCE).isEmpty());
    assertTrue(s.isEmpty());
  }

  @Test
  void aFamilyTakesTheCommonValuesAndItsOwn() {
    Theme toy = Themes.find("toy").orElseThrow();
    assertEquals("#DDDDDD", toy.values(Theme.Family.MINDMAP).get("backgroundcolor"));
    assertEquals("#454645", toy.values(Theme.Family.MINDMAP).get("arrowcolor"));
    assertEquals("7", toy.values(Theme.Family.SEQUENCE).get("roundcorner"));
    assertEquals("Verdana", Themes.find("plain").orElseThrow().values(Theme.Family.ACTIVITY).get("defaultfontname"));
  }
}
