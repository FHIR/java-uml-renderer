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
package org.hl7.fhir.uml.preproc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.text.MaterialIcons;
import org.junit.jupiter.api.Test;

/** The {@code material} library: includes, the {@code MA_<ICON>} macro and the bundled icon set (docs/spec/material.md). */
class MaterialTest {

  private static final String FILE = "m.puml";
  private static final String HEAD = "!include <material/common>\n!include <material/key>\n";

  private static PreprocessResult run(String body) {
    Limits limits = Limits.defaults();
    BlockSplitter.Result s = BlockSplitter.split(FILE, "@startuml\n" + body + "\n@enduml", limits);
    return new Preprocessor(FILE, IncludeResolver.none(), limits).preprocess(s.blocks().get(0));
  }

  private static List<String> texts(PreprocessResult r) {
    return r.lines().stream().map(l -> l.text().strip()).toList();
  }

  private static String error(PreprocessResult r) {
    return r.issues().stream().filter(Issue::isError).map(Issue::message).findFirst().orElse("(no error)");
  }

  @Test
  void anIncludeDefinesTheSpriteAndNothingElse() {
    assertEquals(List.of("sprite $ma_key jar:material/key"), texts(run("!include <material/key>")));
    assertEquals(List.of(), texts(run("!include <material/common>")));
    // a file name is case-insensitive and its extension optional; the sprite has the bundled spelling
    assertEquals(List.of("sprite $ma_key_variant jar:material/key_variant"), texts(run("!include <MATERIAL/Key_Variant.puml>")));
    // a second include of the same file, or of common, changes nothing
    assertEquals(List.of("sprite $ma_key jar:material/key"),
        texts(run("!include <material/key>\n!include <material/key>\n!include <material/common>\n!include <material/common>")));
  }

  @Test
  void unknownNamesAreRefusedAtTheIncludeLine() {
    for (String name : List.of("key-variant", "vpn_key", "qr_code", "straighten", "cog", "nope", "")) {
      PreprocessResult r = run("!include <material/" + name + ">");
      assertTrue(r.hasErrors(), name);
      assertEquals(2, r.issues().get(0).line(), name);
      assertTrue(error(r).startsWith("Cannot include <material/" + name + ">"), name + ": " + error(r));
    }
  }

  @Test
  void theMacroNeedsBothCommonAndTheIconFile() {
    assertEquals(List.of("sprite $ma_key jar:material/key", "MA_KEY(Black,1,a,rectangle,\"L\")"),
        texts(run("!include <material/key>\nMA_KEY(Black,1,a,rectangle,\"L\")")));
    assertEquals(List.of("MA_KEY(Black,1,a,rectangle,\"L\")"),
        texts(run("!include <material/common>\nMA_KEY(Black,1,a,rectangle,\"L\")")));
    // the order of the two includes does not matter; the macro name is case-sensitive
    assertEquals(2, texts(run("!include <material/key>\n!include <material/common>\nMA_KEY(Black,1,a)")).size());
    assertEquals(List.of("sprite $ma_key jar:material/key", "ma_key(Black,1,a,rectangle,\"L\")"),
        texts(run(HEAD + "ma_key(Black,1,a,rectangle,\"L\")")));
  }

  @Test
  void aCallExpandsToOneElementLine() {
    assertEquals("rectangle \"<color:#000><$ma_key{scale=1}></color>\\l Public Key\" as pk1 <<MA KEY>>",
        texts(run(HEAD + "MA_KEY(Black,1,pk1,rectangle,\"Public Key\")")).get(1));
    // three arguments: a rectangle without a label; four: no label; unquoted label; quoted colour and scale
    assertEquals("rectangle \"<color:#000><$ma_key{scale=1}></color>\" as f1 <<MA KEY>>",
        texts(run(HEAD + "MA_KEY(Black,1,f1)")).get(1));
    assertEquals("agent \"<color:#000><$ma_key{scale=1}></color>\" as f2 <<MA KEY>>",
        texts(run(HEAD + "MA_KEY(Black,1,f2,agent)")).get(1));
    assertEquals("rectangle \"<color:#F00><$ma_key{scale=2}></color>\\l Unquoted label\" as f3 <<MA KEY>>",
        texts(run(HEAD + "MA_KEY(\"red\",\"2\",f3,rectangle,Unquoted label)")).get(1));
    // an empty label is one blank label line
    assertEquals("rectangle \"<color:#000><$ma_key{scale=1}></color>\\l \" as f4 <<MA KEY>>",
        texts(run(HEAD + "MA_KEY(Black,1,f4,rectangle,\"\")")).get(1));
    // a comma inside a quoted label does not split it; the stereotype is the upper-cased name with its underscores
    assertEquals("rectangle \"<color:#000><$ma_key_variant{scale=1}></color>\\l a, b\" as k <<MA KEY_VARIANT>>",
        texts(run("!include <material/common>\n!include <material/key_variant>\nMA_KEY_VARIANT(Black,1,k,rectangle,\"a, b\")"))
            .get(1));
  }

  @Test
  void aCallTakesTheLineOfTheCall() {
    PreprocessResult r = run(HEAD + "\nMA_KEY(Black,1,a)");
    assertEquals(5, r.lines().get(r.lines().size() - 1).line());
  }

  @Test
  void colours() {
    String[][] cases = {{"Black", "#000"}, {"red", "#F00"}, {"#0A0", "#0A0"}, {"00AA00", "#0A0"}, {"#00AA01", "#00AA01"},
        {"nocolour", "#000"}, {"#80FF0000", "#000"}, {"\"Blue\"", "#00F"}};
    for (String[] c : cases) {
      String line = texts(run(HEAD + "MA_KEY(" + c[0] + ",1,a)")).get(1);
      assertTrue(line.contains("<color:" + c[1] + ">"), c[0] + " -> " + line);
    }
  }

  @Test
  void argumentCountsOtherThanThreeToFiveAreNotCalls() {
    // one or two arguments, named arguments, and text after the call: plain text for the later stages to reject
    for (String call : List.of("MA_KEY(Black)", "MA_KEY(Black,2)", "MA_KEY($color=Black,1,a)", "MA_KEY(Black,1,a) tail")) {
      PreprocessResult r = run(HEAD + call);
      assertFalse(r.hasErrors(), call);
      assertEquals(call, texts(r).get(1));
    }
    // none or more than five: the macro is known, so no definition fits
    for (String call : List.of("MA_KEY()", "MA_KEY(Black,1,a,rectangle,x,extra)")) {
      PreprocessResult r = run(HEAD + call);
      assertEquals("No matching function for MA_KEY", error(r), call);
      assertEquals(4, r.issues().get(0).line(), call);
    }
  }

  @Test
  void definesAreSubstitutedInTheArguments() {
    assertEquals("rectangle \"<color:#F00><$ma_key{scale=1}></color>\\l Hi\" as x <<MA KEY>>",
        texts(run("!define C red\n" + HEAD + "MA_KEY(C,1,x,rectangle,Hi)")).get(1));
  }

  @Test
  void theBundledSetHasTheCommunityNamesAndTheRightSources() {
    assertEquals(2119, MaterialIcons.count());
    for (String name : List.of("key", "key_variant", "qrcode", "ruler", "home", "brightness_1", "battery_charging_100")) {
      assertTrue(MaterialIcons.has(name), name);
    }
    // Google's drawing where both sets have the name, the community's elsewhere
    assertEquals("google", MaterialIcons.source("key"));
    assertEquals("community", MaterialIcons.source("key_variant"));
    assertEquals("community", MaterialIcons.source("qrcode"));
    assertEquals("community", MaterialIcons.source("ruler"));
    // names only Google has, a later community name, and a hyphen are not icons
    for (String name : List.of("vpn_key", "qr_code", "straighten", "cog", "key-variant", "KEY", "")) {
      assertFalse(MaterialIcons.has(name), name);
      assertNull(MaterialIcons.path(name));
    }
    assertNotNull(MaterialIcons.path("key"));
    assertTrue(MaterialIcons.path("key").startsWith("M"));
  }

  private static String svgOf(String body) {
    var r = org.hl7.fhir.uml.UmlRenderer.builder().build()
        .render(org.hl7.fhir.uml.RenderRequest.of("@startuml\nhide stereotype\n" + body + "\n@enduml"));
    assertFalse(r.hasErrors(), r.issues().toString());
    return r.images().get(0).svg();
  }

  private static String decodedIcon(String svg, int index) {
    var m = java.util.regex.Pattern.compile("xlink:href=\"data:image/svg\\+xml;base64,([A-Za-z0-9+/=]+)\"").matcher(svg);
    for (int i = 0; i <= index; i++) {
      assertTrue(m.find(), "image " + i);
    }
    return new String(java.util.Base64.getDecoder().decode(m.group(1)), java.nio.charset.StandardCharsets.UTF_8);
  }

  @Test
  void theIconIsAnImageOfTheRoundedSizeInTheColourOfTheCall() {
    String svg = svgOf(HEAD + "MA_KEY(red,1,a,rectangle,\"x\")\nMA_KEY(Black,2,b,rectangle,\"y\")\nMA_KEY(Black,0.01,c)\n"
        + "MA_KEY(Black,-1,d,rectangle,\"neg\")");
    // 51.692 x scale, rounded: 52, 103, 1; a negative scale draws no icon and leaves the text
    assertTrue(svg.contains("<image width=\"52\" height=\"52\""), svg);
    assertTrue(svg.contains("<image width=\"103\" height=\"103\""), svg);
    assertTrue(svg.contains("<image width=\"1\" height=\"1\""), svg);
    assertEquals(3, svg.split("<image ", -1).length - 1, svg);
    assertTrue(svg.contains("&lt;$ma_key{scale=-1}&gt;") || svg.contains("$ma_key{scale=-1}"), svg);
    String icon = decodedIcon(svg, 0);
    assertTrue(icon.startsWith("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\" width=\"24\" height=\"24\" fill=\"#ff0000\"><path d=\"M"),
        icon);
    assertTrue(decodedIcon(svg, 1).contains("fill=\"#000000\""));
  }

  @Test
  void aSpriteInALabelFollowsTheTextColour() {
    String svg = svgOf("!include <material/ruler>\nrectangle \"<color:#00AA00><$ma_ruler{scale=2}></color> x\" as r");
    assertTrue(svg.contains("<image width=\"103\" height=\"103\""), svg);
    assertTrue(decodedIcon(svg, 0).contains("fill=\"#00aa00\""));
    // the sprite name is case-sensitive: no icon for $MA_RULER
    assertFalse(svgOf("!include <material/ruler>\nrectangle \"<$MA_RULER> x\" as r").contains("<image"));
  }

  @Test
  void eachIconUseIsChargedTheOutputItWritesSoTheWorkLimitBoundsTheImage() {
    // one icon writes its whole base64 href: the use costs that, not a flat two units (decision 1367)
    StringBuilder b = new StringBuilder("!include <material/key>\n");
    String uses = "<$ma_key>".repeat(1_000);
    for (int i = 0; i < 120; i++) {
      b.append("rectangle \"").append(uses).append("\" as r").append(i).append('\n');
    }
    org.hl7.fhir.uml.Limits lim = org.hl7.fhir.uml.Limits.defaults().withMaxSourceChars(4 << 20);
    long start = System.nanoTime();
    var r = org.hl7.fhir.uml.UmlRenderer.builder().limits(lim).build()
        .render(org.hl7.fhir.uml.RenderRequest.of("@startuml\n" + b + "@enduml"));
    long ms = (System.nanoTime() - start) / 1_000_000;
    assertTrue(r.hasErrors(), "120,000 icon uses must be refused by the work limit");
    assertTrue(r.issues().stream().anyMatch(i -> i.message().contains("sprites used by the diagram")), r.issues().toString());
    assertTrue(r.images().isEmpty());
    assertTrue(ms < 20_000, ms + " ms");
  }

  @Test
  void aFewIconsStillDrawWithinTheLimit() {
    StringBuilder b = new StringBuilder("!include <material/key>\n");
    for (int i = 0; i < 20; i++) {
      b.append("rectangle \"").append("<$ma_key>".repeat(50)).append("\" as r").append(i).append('\n');
    }
    String svg = svgOf(b.toString());
    assertEquals(1000, svg.split("<image ", -1).length - 1);
  }
}
