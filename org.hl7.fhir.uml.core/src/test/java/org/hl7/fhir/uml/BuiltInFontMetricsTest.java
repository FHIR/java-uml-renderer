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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.junit.jupiter.api.Test;

/**
 * The opt-in built-in font metrics through the public API (WP-7.4, docs/spec/font-metrics.md sections 1 and 6): the
 * request flag, measurer precedence, mixed-mode concurrency, repeatable bytes, the pinned digests of the samples, the
 * same bytes in forked JVMs with other locales and time zones, and a {@code java.base}-only JVM, which fails on any
 * {@code java.awt} use.
 */
class BuiltInFontMetricsTest {

  /**
   * The built-in digests of {@link BuiltInSamples}, the same on every host and JDK. A deliberate rendering change
   * updates them: run this test and copy the reported map.
   */
  static final Map<String, String> PINNED = pinned();

  private static Map<String, String> pinned() {
    Map<String, String> m = new TreeMap<>();
    m.put("activity.puml/activity.svg",
        "3a0653caad95024e70deec9bd0bc7d02c884bed9935844c09264bbc0f6355af7");
    m.put("class.puml/class.svg",
        "d508eaad482877c6e45f8d2672e83d81dd7bdff0c4f0abb7c8cefc4fa0583315");
    m.put("data.json/data.svg",
        "0321c5e8d6d9efd7f46588072cde0367a8690f17f97c0224dc0b75c4f445e517");
    m.put("data.yaml/data.svg",
        "dc760a4fde9d16684eeb65525e9747e1577ebc0ac9d88cebc189336d2d7c4b2c");
    m.put("description.puml/description.svg",
        "983cf69a4d83badbdf3d1e03fd9cb5d3d243718815827e7032a4de2f4081a165");
    m.put("legacyactivity.puml/legacyactivity.svg",
        "b1c7cdc123e6e28200a6b7c5cdd392def5087c98cd360428d591bfedd8e92fb7");
    m.put("mindmap.puml/mindmap.svg",
        "e038b0d34299a002af93217c36b133d51a6694546d07bf54caebfd9e1a73ab67");
    m.put("multi.puml/first.svg",
        "8f22d8d073f8e4900bdb6923721125148925b0456c6d071f280b225fd74d9d8b");
    m.put("multi.puml/second.svg",
        "8f31fb837b0f0d2326f1524e84fbcd32f570d45b5c3bab5a3ddaa74f21625161");
    m.put("object.puml/object.svg",
        "b2f97d898c2c27bbdd3d4e434a7c985278ed722cef9c24e6247d9f1e8d7d05af");
    m.put("oldactivity.puml/oldactivity.svg",
        "2c6fb863eb2d77985b5f64ea14c45079fe98a473b11eb4ac4fc3c0b4753defc1");
    m.put("sequence.puml/sequence.svg",
        "7fbebbc7f4245b9474bd22b52ba65247e94bc5711d06b637091db95bca039da2");
    m.put("sequence.puml/sequence_001.svg",
        "3124edfc176050b3d9862c9bbd7cabca4b85929a449ebfa3decb91faf05f3f35");
    m.put("state.puml/state.svg",
        "996ba9804ce8d856997de6b8575ac395cbedc2088fe9d40759f034f9f88bb953");
    m.put("wbs.puml/wbs.svg",
        "f41a8f7c9a8a3060f76d405bc8757f06701d71de89d335862148720620315ad2");
    for (String name : BuiltInSamples.SOURCES.keySet()) {
      m.put(name + "/#issues", "[]");
    }
    return m;
  }

  @Test
  void requestFlagDefaultsToOffAndSurvivesEveryCopy() {
    RenderRequest r = RenderRequest.of("x");
    assertFalse(r.builtInFontMetrics());
    RenderRequest on = r.builtInFontMetrics(true);
    assertTrue(on.builtInFontMetrics());
    assertFalse(r.builtInFontMetrics(), "immutable");
    IncludeResolver res = IncludeResolver.none();
    Clock c = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);
    RenderRequest all = on.sourceName("a.puml").includeResolver(res).limits(Limits.defaults()).clock(c);
    assertTrue(all.builtInFontMetrics());
    RenderRequest off = all.builtInFontMetrics(false);
    assertFalse(off.builtInFontMetrics());
    assertEquals("a.puml", off.sourceName());
    assertSame(res, off.includeResolver());
    assertSame(c, off.clock());
    assertEquals(Limits.defaults().layoutBudget(), off.limits().layoutBudget());
    assertEquals("x", off.source());
  }

  @Test
  void builtInRendersEveryFamilyRepeatably() {
    UmlRenderer renderer = UmlRenderer.builder().build();
    Map<String, String> first = BuiltInSamples.digests(renderer, true);
    assertEquals(first, BuiltInSamples.digests(renderer, true));
    assertEquals(first, BuiltInSamples.digests(UmlRenderer.builder().build(), true), "a second renderer");
    for (String name : BuiltInSamples.SOURCES.keySet()) {
      assertTrue(first.keySet().stream().anyMatch(k -> k.startsWith(name + "/") && k.endsWith(".svg")),
          name + " has an image: " + first.get(name + "/#issues"));
      assertFalse(first.get(name + "/#issues").contains("ERROR"), name + ": " + first.get(name + "/#issues"));
    }
    assertTrue(first.containsKey("sequence.puml/sequence_001.svg"), "the newpage block has two images: " + first);
    assertEquals(PINNED, first, "pinned built-in digests (update PINNED after a deliberate rendering change)");
  }

  @Test
  void builtInDiffersFromTheConfiguredMeasurerAndLeavesItUntouched() {
    AtomicInteger calls = new AtomicInteger();
    TextMeasurer counting = new FixedMeasurer(calls);
    UmlRenderer renderer = UmlRenderer.builder().textMeasurer(counting).build();
    Map<String, String> builtIn = BuiltInSamples.digests(renderer, true);
    assertEquals(0, calls.get(), "a built-in request never asks the builder's measurer");
    assertEquals(PINNED.isEmpty() ? builtIn : PINNED, builtIn, "the builder's measurer does not change built-in output");
    Map<String, String> custom = BuiltInSamples.digests(renderer, false);
    assertTrue(calls.get() > 0, "a normal request uses the builder's measurer");
    assertNotEquals(builtIn, custom);
  }

  @Test
  void simultaneousMixedModeRequestsMatchSequentialOnes() throws Exception {
    UmlRenderer renderer = UmlRenderer.builder().build();
    Map<String, String> builtIn = BuiltInSamples.digests(renderer, true);
    Map<String, String> jdk = BuiltInSamples.digests(renderer, false);
    ExecutorService pool = Executors.newFixedThreadPool(8);
    try {
      List<Future<Boolean>> results = new ArrayList<>();
      for (int i = 0; i < 16; i++) {
        boolean on = i % 2 == 0;
        results.add(pool.submit(() -> BuiltInSamples.digests(renderer, on).equals(on ? builtIn : jdk)));
      }
      for (Future<Boolean> f : results) {
        assertTrue(f.get(5, TimeUnit.MINUTES));
      }
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void forkedJvmsWithOtherLocalesAndTimeZonesGiveTheSameBytes() throws Exception {
    Map<String, String> expected = BuiltInSamples.digests(UmlRenderer.builder().build(), true);
    List<List<String>> settings = List.of(
        List.of("-Duser.language=de", "-Duser.country=DE", "-Duser.timezone=America/Los_Angeles"),
        List.of("-Duser.language=tr", "-Duser.country=TR", "-Duser.timezone=Asia/Kolkata"),
        List.of("-Duser.language=th", "-Duser.country=TH", "-Duser.variant=TH", "-Duser.timezone=Pacific/Kiritimati"),
        List.of("-Duser.language=ar", "-Duser.country=SA", "-Duser.timezone=Asia/Riyadh"),
        List.of("-Duser.language=ja", "-Duser.country=JP", "-Dfile.encoding=ISO-8859-1"));
    for (List<String> s : settings) {
      assertEquals(expected, fork(s), String.valueOf(s));
    }
  }

  @Test
  void javaBaseOnlyJvmGivesTheSameBytes() throws Exception {
    // without java.desktop any java.awt use is a linkage error, which the renderer reports as an internal error
    Map<String, String> expected = BuiltInSamples.digests(UmlRenderer.builder().build(), true);
    assertEquals(expected, fork(List.of("--limit-modules", "java.base")));
  }

  @Test
  void activityConnectorFallbackLabelsStayInsideTheCanvas() {
    // decision 1402: a connector name drawn as built-in text (not printable ASCII) is wider than the connector; the
    // layout reserves its width, so the run neither starts left of the viewBox nor ends right of it, and stays centred
    UmlRenderer renderer = UmlRenderer.builder().build();
    String[] bodies = {"start\n(中文中文)", "start\n(中文中文)\nstop", "(中文中文)\nstop", ":x;\n(中文中文)",
        "!theme plain\nstart\n(中文中文)", "start\n(中文中文中文中文中文)\n:abc;",
        "start\nif (a) then\n(中文中文中文中文中文中文)\nelse\n:b;\nendif\nstop", "start\n(中文中文中文)\nnote right: n\nstop",
        // decision 1405: a switch case drawn in another lane than the one its column was sized in
        "|A|\nswitch (s)\ncase (1)\n:x;\ncase (2)\n|B|\n(中文中文)\nendswitch"};
    java.util.regex.Pattern border = java.util.regex.Pattern.compile(
        "<line x1=\"([0-9.]+)\" y1=\"[0-9.]+\" x2=\"\\1\" y2=\"[0-9.]+\" style=\"stroke:#000;stroke-width:1.5;\"/>");
    java.util.regex.Pattern view = java.util.regex.Pattern.compile("viewBox=\"0 0 ([0-9.]+) ([0-9.]+)\"");
    java.util.regex.Pattern text = java.util.regex.Pattern.compile(
        "<text x=\"([-0-9.]+)\" y=\"[-0-9.]+\" fill=\"#000\" font-size=\"14\" textLength=\"([0-9.]+)\">([^<]+)</text>");
    java.util.regex.Pattern disc = java.util.regex.Pattern.compile(
        "<ellipse cx=\"([-0-9.]+)\" cy=\"[-0-9.]+\" rx=\"10\" ry=\"10\" fill=\"[^\"]+\" style=\"stroke:[^;]+;stroke-width:0.5;");
    for (String body : bodies) {
      RenderResult r = renderer.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").builtInFontMetrics(true));
      assertEquals(1, r.images().size(), body + ": " + r.issues());
      String svg = new String(r.images().get(0).bytes(), StandardCharsets.UTF_8);
      java.util.regex.Matcher v = view.matcher(svg);
      assertTrue(v.find(), body);
      double width = Double.parseDouble(v.group(1));
      java.util.regex.Matcher t = text.matcher(svg);
      java.util.regex.Matcher d = disc.matcher(svg);
      assertTrue(t.find(), body + ": " + svg);
      assertTrue(d.find(), body + ": " + svg);
      double x = Double.parseDouble(t.group(1));
      double len = Double.parseDouble(t.group(2));
      assertTrue(x >= 0, body + ": label starts at " + x);
      assertTrue(x + len <= width, body + ": label ends at " + (x + len) + " in a canvas " + width + " wide");
      assertEquals(Double.parseDouble(d.group(1)), x + len / 2, 0.002, body + ": centred on the connector");
      if (body.startsWith("|")) {
        // the run lies between two lane borders
        List<Double> lines = new ArrayList<>();
        java.util.regex.Matcher b = border.matcher(svg);
        while (b.find()) {
          lines.add(Double.parseDouble(b.group(1)));
        }
        assertTrue(lines.size() >= 3, body + ": " + svg);
        assertTrue(lines.stream().anyMatch(l -> l <= x) && lines.stream().anyMatch(l -> l >= x + len)
            && lines.stream().noneMatch(l -> l > x && l < x + len), body + ": label crosses a lane border " + lines);
      }
    }
  }

  @Test
  void activityConnectorOutlinesStayInsideTheCanvas() {
    // decision 1412: a printable ASCII connector name drawn as a bundled outline wider than the connector used to get
    // only the radius 10, so "Continue here" reached x = -22.863; every drawn coordinate now lies inside the viewBox
    UmlRenderer renderer = UmlRenderer.builder().build();
    String[] bodies = {"(Continue here)\nstop", "start\n(Continue here)\nstop", "start\n(Continue here)\nnote left: n\nstop",
        "start\n(Continue here)\nnote right: n\nstop", "start\n(" + "W".repeat(64) + ")\n:abc;",
        "start\n(WMWMWMWM)\n:x;", "start\nif (a) then\n(Continue here)\nelse\n:b;\nendif\nstop",
        "|A|\nstart\n(Continue here)\n|B|\n:x;\nstop", "|A|\n:a;\n|B|\n(Continue here)\n|A|\n:c;",
        "|A|\nswitch (s)\ncase (1)\n:x;\ncase (2)\n|B|\n(Continue here)\nendswitch",
        "|A|\nstart\n(中文中文中文)\n|B|\n:x;\nstop"};
    java.util.regex.Pattern view = java.util.regex.Pattern.compile("viewBox=\"0 0 ([0-9.]+) ([0-9.]+)\"");
    java.util.regex.Pattern path = java.util.regex.Pattern.compile("<path d=\"([^\"]+)\" fill=\"([^\"]+)\"");
    java.util.regex.Pattern text = java.util.regex.Pattern.compile("<text x=\"([-0-9.]+)\"[^>]* textLength=\"([0-9.]+)\"");
    java.util.regex.Pattern disc = java.util.regex.Pattern.compile(
        "<ellipse cx=\"([-0-9.]+)\" cy=\"[-0-9.]+\" rx=\"10\" ry=\"10\" fill=\"#F1F1F1\"");
    java.util.regex.Pattern border = java.util.regex.Pattern.compile(
        "<line x1=\"([0-9.]+)\" y1=\"[0-9.]+\" x2=\"\\1\" y2=\"[0-9.]+\" style=\"stroke:#000;stroke-width:1.5;\"/>");
    for (String body : bodies) {
      RenderResult r = renderer.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").builtInFontMetrics(true));
      assertEquals(1, r.images().size(), body + ": " + r.issues());
      String svg = new String(r.images().get(0).bytes(), StandardCharsets.UTF_8);
      java.util.regex.Matcher v = view.matcher(svg);
      assertTrue(v.find(), body);
      double width = Double.parseDouble(v.group(1));
      java.util.regex.Matcher d = disc.matcher(svg);
      assertTrue(d.find(), body + ": " + svg);
      double axis = Double.parseDouble(d.group(1));
      // the label: the connector name's outline (fill #000) or its fallback text run
      double labelLo = Double.NaN;
      double labelHi = Double.NaN;
      double noteLo = Double.MAX_VALUE;
      double noteHi = -Double.MAX_VALUE;
      java.util.regex.Matcher p = path.matcher(svg);
      while (p.find()) {
        assertTrue(p.group(1).matches("[MLQCAZ0-9., -]+"), body + ": unexpected path command in " + p.group(1));
        double lo = Double.MAX_VALUE;
        double hi = -Double.MAX_VALUE;
        java.util.regex.Matcher seg = java.util.regex.Pattern.compile("([MLQCAZ])([^MLQCAZ]*)").matcher(p.group(1));
        while (seg.find()) {
          String args = seg.group(2).trim();
          String[] nums = args.isEmpty() ? new String[0] : args.split("[ ,]+");
          // absolute commands only: x is every second number, or the sixth of an arc's seven
          boolean arc = seg.group(1).equals("A");
          for (int i = arc ? 5 : 0; i < nums.length; i += arc ? 7 : 2) {
            double x = Double.parseDouble(nums[i]);
            lo = Math.min(lo, x);
            hi = Math.max(hi, x);
          }
        }
        assertTrue(lo >= 0 && hi <= width, body + ": path from " + lo + " to " + hi + " in a canvas " + width + " wide");
        if (p.group(2).equals("#000")) {
          labelLo = lo;
          labelHi = hi;
        } else if (p.group(2).equals("#FEFFDD")) {
          noteLo = Math.min(noteLo, lo);
          noteHi = Math.max(noteHi, hi);
        }
      }
      java.util.regex.Matcher t = text.matcher(svg);
      while (t.find()) {
        double x = Double.parseDouble(t.group(1));
        double len = Double.parseDouble(t.group(2));
        assertTrue(x >= 0 && x + len <= width, body + ": text from " + x + " to " + (x + len) + " in " + width);
        if (Double.isNaN(labelLo) && Math.abs(x + len / 2 - axis) < 0.002 && len > 20) {
          labelLo = x;
          labelHi = x + len;
        }
      }
      assertFalse(Double.isNaN(labelLo), body + ": no label in " + svg);
      assertEquals(axis, (labelLo + labelHi) / 2, 0.002, body + ": centred on the connector");
      assertTrue(labelHi - labelLo > 20, body + ": wider than the connector");
      if (body.contains("note left")) {
        assertTrue(noteHi <= labelLo, body + ": note ends at " + noteHi + ", label starts at " + labelLo);
      } else if (body.contains("note right")) {
        assertTrue(noteLo >= labelHi, body + ": note starts at " + noteLo + ", label ends at " + labelHi);
      }
      if (body.startsWith("|")) {
        List<Double> lines = new ArrayList<>();
        java.util.regex.Matcher b = border.matcher(svg);
        while (b.find()) {
          lines.add(Double.parseDouble(b.group(1)));
        }
        double lo = labelLo;
        double hi = labelHi;
        assertTrue(lines.size() >= 3, body + ": " + svg);
        assertTrue(lines.stream().noneMatch(l -> l > lo && l < hi), body + ": label crosses a lane border " + lines);
      }
    }
  }

  private static final long FORK_TIMEOUT_MINUTES = 5;

  /** Runs {@link BuiltInSamples#main} in a new JVM with these options and returns its digests. */
  private static Map<String, String> fork(List<String> options) throws Exception {
    String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    String cp = location(UmlRenderer.class) + java.io.File.pathSeparator + location(BuiltInSamples.class);
    List<String> cmd = new ArrayList<>();
    cmd.add(javaBin);
    cmd.addAll(options);
    cmd.addAll(List.of("-cp", cp, BuiltInSamples.class.getName()));
    Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
    // drain the output on another thread, so the timed wait below bounds the child even when it hangs without exiting
    CompletableFuture<byte[]> output = CompletableFuture.supplyAsync(() -> {
      try (InputStream in = p.getInputStream()) {
        return readAll(in);
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    });
    if (!p.waitFor(FORK_TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
      p.destroyForcibly().waitFor(30, TimeUnit.SECONDS);
      fail("forked JVM timed out after " + FORK_TIMEOUT_MINUTES + " minutes and was destroyed: " + options);
    }
    byte[] out = output.get(1, TimeUnit.MINUTES);
    String text = new String(out, StandardCharsets.UTF_8);
    assertEquals(0, p.exitValue(), text);
    Map<String, String> m = new LinkedHashMap<>();
    for (String line : text.split("\n")) {
      int tab = line.indexOf('\t');
      if (tab > 0) {
        m.put(line.substring(0, tab), line.substring(tab + 1));
      }
    }
    return new TreeMap<>(m);
  }

  private static byte[] readAll(InputStream in) throws IOException {
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    in.transferTo(b);
    return b.toByteArray();
  }

  private static String location(Class<?> c) throws Exception {
    return Path.of(c.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
  }

  /** A deterministic measurer that counts its uses: every character is 0.6 em wide. */
  private record FixedMeasurer(AtomicInteger calls) implements TextMeasurer {
    @Override
    public double width(String text, FontSpec font) {
      calls.incrementAndGet();
      return text.codePointCount(0, text.length()) * 0.6 * font.size();
    }

    @Override
    public double lineHeight(FontSpec font) {
      calls.incrementAndGet();
      return 1.2 * font.size();
    }

    @Override
    public double ascent(FontSpec font) {
      calls.incrementAndGet();
      return 0.9 * font.size();
    }
  }
}
