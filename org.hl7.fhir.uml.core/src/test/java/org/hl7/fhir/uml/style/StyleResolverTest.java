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

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StyleResolverTest {

  private static String col(StyleResolver r, String name, Selector sel) {
    return r.color(name, sel).map(Color::toSvg).orElse("<none>");
  }

  @Test
  void defaultLookMatchesSpec() {
    StyleResolver r = StyleResolver.withDefaults(null, null);
    Selector s = Selector.NONE;
    assertEquals("#FFF", col(r, "backgroundcolor", s));
    assertEquals("#000", col(r, "defaultfontcolor", s));
    assertEquals("#181818", col(r, "participantbordercolor", s));
    assertEquals("#E2E2F0", col(r, "participantbackgroundcolor", s));
    assertEquals("#F1F1F1", col(r, "classbackgroundcolor", s));
    assertEquals("#FEFFDD", col(r, "notebackgroundcolor", s));
    assertEquals("#00F", col(r, "hyperlinkcolor", s));
    assertEquals("#A80036", col(r, "look.destroy.color", s));
    assertFalse(r.bool("shadowing", s, true));
    assertEquals(2.5, r.number("look.radius.participant", s).orElseThrow());
    assertEquals(0.5, r.number("look.stroke.box", s).orElseThrow());
  }

  @Test
  void defaultFontRoles() {
    StyleResolver r = StyleResolver.withDefaults(null, null);
    Selector s = Selector.NONE;
    assertEquals(14, r.font("participant", s).size());
    assertEquals(13, r.font("arrow", s).size());
    assertEquals(13, r.font("note", s).size());
    assertEquals(10, r.font("header", s).size());
    assertEquals("#888", r.font("header", s).color().toSvg());
    assertTrue(r.font("title", s).bold());
    assertTrue(r.font("classstereotype", s).italic());
    assertEquals("sans-serif", r.font("participant", s).name());
  }

  @Test
  void resolutionOrderIsDefaultsThemeSkinparamInline() {
    SkinparamStore theme = new SkinparamStore().set("notebackgroundcolor", "#111111");
    SkinparamStore sk = new SkinparamStore();
    Selector inlineSel = Selector.NONE;
    StyleResolver r = StyleResolver.withDefaults(theme, sk);
    assertEquals("#111", col(r, "notebackgroundcolor", inlineSel)); // theme over default
    sk.set("notebackgroundcolor", "#222222");
    assertEquals("#222", col(r, "notebackgroundcolor", inlineSel)); // skinparam over theme
    SkinparamStore inline = new SkinparamStore().set("notebackgroundcolor", "#333333");
    assertEquals("#333", col(r, "notebackgroundcolor", inlineSel.withInline(inline))); // inline over all
    assertEquals("#FEFFDD", col(StyleResolver.withDefaults(null, null), "notebackgroundcolor", inlineSel));
  }

  @Test
  void stereotypeScopeBeatsUnscopedWithinALayer() {
    SkinparamStore sk = new SkinparamStore();
    sk.set("classbackgroundcolor", "#AAAAAA");
    sk.set("classbackgroundcolor", "Resource", "#BBBBBB");
    StyleResolver r = StyleResolver.withDefaults(null, sk);
    assertEquals("#BBB", col(r, "classbackgroundcolor", Selector.NONE.withStereotypes(List.of("Resource"))));
    assertEquals("#AAA", col(r, "classbackgroundcolor", Selector.NONE.withStereotypes(List.of("Other"))));
    assertEquals("#AAA", col(r, "classbackgroundcolor", Selector.NONE));
    // first matching stereotype in source order wins
    sk.set("classbackgroundcolor", "Profile", "#CCCCCC");
    assertEquals(
        "#CCC",
        col(r, "classbackgroundcolor", Selector.NONE.withStereotypes(List.of("Profile", "Resource"))));
  }

  @Test
  void stereotypeScopedSkinparamBeatsUnscopedInLowerLayer() {
    // A scoped value in the skinparam layer still beats an unscoped one in the inline-free theme.
    SkinparamStore theme = new SkinparamStore().set("classbackgroundcolor", "#111111");
    SkinparamStore sk = new SkinparamStore().set("classbackgroundcolor", "R", "#222222");
    StyleResolver r = StyleResolver.withDefaults(theme, sk);
    assertEquals("#222", col(r, "classbackgroundcolor", Selector.NONE.withStereotypes(List.of("R"))));
    assertEquals("#111", col(r, "classbackgroundcolor", Selector.NONE));
  }

  @Test
  void familyPrefixBeatsGenericName() {
    SkinparamStore sk = new SkinparamStore();
    sk.set("participantbordercolor", "#111111");
    sk.set("sequenceparticipantbordercolor", "#222222");
    StyleResolver r = StyleResolver.withDefaults(null, sk);
    assertEquals("#222", col(r, "participantbordercolor", Selector.of("sequence")));
    assertEquals("#111", col(r, "participantbordercolor", Selector.of("class")));
  }

  @Test
  void defaultFontSizeOverridesRolesButSpecificWins() {
    // spec section 2: defaultFontSize scales all text; ParticipantFontSize / noteFontSize act on top
    SkinparamStore sk = new SkinparamStore().set("defaultfontsize", "20");
    StyleResolver r = StyleResolver.withDefaults(null, sk);
    assertEquals(20, r.font("participant", Selector.NONE).size());
    assertEquals(20, r.font("note", Selector.NONE).size());
    assertEquals(20, r.font("arrow", Selector.NONE).size());
    sk.set("participantfontsize", "10");
    sk.set("notefontsize", "9");
    assertEquals(10, r.font("participant", Selector.NONE).size());
    assertEquals(9, r.font("note", Selector.NONE).size());
    assertEquals(20, r.font("arrow", Selector.NONE).size());
  }

  @Test
  void fontColorAndNameFallBackToDefaults() {
    SkinparamStore sk = new SkinparamStore();
    sk.set("defaultfontcolor", "red");
    sk.set("arrowfontcolor", "blue");
    sk.set("defaultfontname", "Arial");
    StyleResolver r = StyleResolver.withDefaults(null, sk);
    assertEquals("#F00", r.font("note", Selector.NONE).color().toSvg());
    assertEquals("#00F", r.font("arrow", Selector.NONE).color().toSvg());
    assertEquals("Arial", r.font("participant", Selector.NONE).name());
  }

  @Test
  void badValuesFallBack() {
    SkinparamStore sk = new SkinparamStore().set("defaultfontsize", "huge").set("shadowing", "maybe");
    StyleResolver r = StyleResolver.withDefaults(null, sk);
    assertEquals(14, r.font("participant", Selector.NONE).size());
    assertTrue(r.bool("shadowing", Selector.NONE, true));
    assertEquals(Optional.empty(), r.color("nosuchproperty", Selector.NONE));
  }

  @Test
  void shadowingToggles() {
    for (String on : new String[] {"true", "on"}) {
      StyleResolver r = StyleResolver.withDefaults(null, new SkinparamStore().set("shadowing", on));
      assertTrue(r.bool("shadowing", Selector.NONE, false));
    }
    StyleResolver off = StyleResolver.withDefaults(null, new SkinparamStore().set("shadowing", "false"));
    assertFalse(off.bool("shadowing", Selector.NONE, true));
    StyleResolver scoped =
        StyleResolver.withDefaults(null, new SkinparamStore().set("noteshadowing", "true"));
    assertTrue(scoped.bool("noteshadowing", Selector.NONE, false));
    assertFalse(scoped.bool("shadowing", Selector.NONE, false));
  }
}
