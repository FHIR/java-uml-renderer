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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Repository-owned diagrams for the built-in font metrics checks (docs/spec/font-metrics.md section 6): every family the
 * dispatcher draws, a multi-page block, links, wrapping, a table, sprites, custom font names, non-Latin text, both
 * outline sites (with a fallback spot letter), an include and {@code %date()}. Used in process and, through
 * {@link #main}, from forked JVMs with other locales, time zones and module sets, so it touches only {@code java.base}
 * besides the library.
 */
public final class BuiltInSamples {

  /** The instant {@code %date()} formats. */
  public static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC);

  /** Generous limits, so a slow or loaded host cannot turn a byte comparison into a timeout. */
  public static final Limits LIMITS = Limits.defaults().withLayoutBudget(Duration.ofMinutes(2));

  /** The one includable file. */
  public static final IncludeResolver RESOLVER = (from, target) -> target.equals("parts/common.iuml")
      ? IncludeResolver.Result.found("parts/common.iuml", "component \"Included part\" as INC\nnote right of INC : from an include\n")
      : IncludeResolver.Result.notFound();

  /** Source name to source text, in a fixed order. */
  public static final Map<String, String> SOURCES = sources();

  private BuiltInSamples() {
  }

  private static Map<String, String> sources() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("sequence.puml", String.join("\n",
        "@startuml",
        "skinparam maxMessageSize 80",
        "title Generated %date(\"yyyy-MM-dd'T'HH:mm\") ünïcödé",
        "participant \"Alice αβγ 中文\" as A",
        "participant Bob as B",
        "A -> B : [[http://example.org/x link text]] a long message that has to wrap across several lines here",
        "B --> A : ok\\tdone​zero",
        "note over A, B",
        "|= Col |= Other |",
        "| 1 | Привет |",
        "end note",
        "newpage Second page",
        "A -> B : emoji 😀 and combining é and ﬁ",
        "@enduml",
        ""));
    m.put("class.puml", String.join("\n",
        "@startuml",
        "skinparam defaultFontName Arial",
        "class Foo <<(X,#FF7700) custom>> {",
        "  +field : String",
        "  -method(a : int) : void",
        "}",
        "interface Bar",
        "abstract class Baz",
        "enum Qux {",
        "  ONE",
        "  TWO",
        "}",
        "annotation Ann",
        "class \"Ünï €\" as U <<(é,red)>>",
        "class \"<font:Courier New>mono name</font>\" as M",
        "Foo --> Bar : uses >",
        "Baz <|-- Foo",
        "U ..> Qux",
        "@enduml",
        ""));
    m.put("activity.puml", String.join("\n",
        "@startuml",
        "|Lane one|",
        "start",
        ":Hello **world** with <font:monospace>mono</font>;",
        "(A)",
        "if (ready?) then (yes)",
        "  :Times <font:serif>serif</font>;",
        "else (no)",
        "  :<b>bold</b> and <i>italic</i>;",
        "endif",
        "|Lane two|",
        "(Long)",
        ":done;",
        "stop",
        "@enduml",
        ""));
    m.put("object.puml", String.join("\n",
        "@startuml",
        "object order {",
        "  id = 42",
        "  name = \"Ωmega\"",
        "}",
        "object customer",
        "order --> customer",
        "@enduml",
        ""));
    m.put("description.puml", String.join("\n",
        "@startuml",
        "!include parts/common.iuml",
        "sprite $box <svg viewBox=\"0 0 10 10\"><rect x=\"0\" y=\"0\" width=\"10\" height=\"10\"/></svg>",
        "actor User",
        "agent \"<$box> sprite label\" as S",
        "node \"Node with a fairly long label\" as N",
        "User --> INC : uses",
        "INC --> S",
        "S --> N : <&check> icon",
        "@enduml",
        ""));
    m.put("state.puml", String.join("\n",
        "@startuml",
        "[*] --> Idle",
        "state Idle : waiting",
        "state Busy {",
        "  [*] --> Working",
        "  Working --> [*]",
        "}",
        "Idle --> Busy : start / run",
        "Busy --> [*]",
        "@enduml",
        ""));
    m.put("oldactivity.puml", String.join("\n",
        "@startuml",
        "(*) --> \"First step\"",
        "\"First step\" --> \"Second\\nstep\"",
        "\"Second\\nstep\" --> (*)",
        "@enduml",
        ""));
    m.put("legacyactivity.puml", String.join("\n",
        "@startuml",
        "\"First\" --> \"Second step\"",
        "\"Second step\" --> \"Third\"",
        "@enduml",
        ""));
    m.put("mindmap.puml", String.join("\n",
        "@startmindmap",
        "* Root",
        "** Child one",
        "*** Grand child with Ελληνικά",
        "** Child two",
        "@endmindmap",
        ""));
    m.put("wbs.puml", String.join("\n",
        "@startwbs",
        "* Project",
        "** Phase 1",
        "*** Task",
        "** Phase 2",
        "@endwbs",
        ""));
    m.put("data.json", String.join("\n",
        "@startjson",
        "{\"name\": \"Ünïcode\", \"list\": [1, 2.5, true, null], \"nested\": {\"k\": \"v\"}}",
        "@endjson",
        ""));
    m.put("data.yaml", String.join("\n",
        "@startyaml",
        "name: value",
        "items:",
        "  - one",
        "  - two",
        "@endyaml",
        ""));
    m.put("multi.puml", String.join("\n",
        "@startuml first",
        "Alice -> Bob : hi",
        "@enduml",
        "@startuml second",
        "class Second",
        "@enduml",
        ""));
    return m;
  }

  /** The request for one sample. */
  public static RenderRequest request(String name, boolean builtIn) {
    return RenderRequest.of(SOURCES.get(name)).sourceName(name).includeResolver(RESOLVER).limits(LIMITS)
        .clock(CLOCK).builtInFontMetrics(builtIn);
  }

  /**
   * {@code source/image} to the SHA-256 of the image bytes for every sample, plus one {@code source/#issues} entry per
   * source holding its issues, so a dropped image or a new internal error changes the map.
   */
  public static Map<String, String> digests(UmlRenderer renderer, boolean builtIn) {
    Map<String, String> out = new TreeMap<>();
    for (String name : SOURCES.keySet()) {
      RenderResult r = renderer.render(request(name, builtIn));
      for (RenderedImage img : r.images()) {
        out.put(name + "/" + img.name(), sha256(img.bytes()));
      }
      out.put(name + "/#issues", r.issues().toString());
    }
    return out;
  }

  public static String sha256(byte[] data) {
    try {
      byte[] d = MessageDigest.getInstance("SHA-256").digest(data);
      StringBuilder sb = new StringBuilder();
      for (byte b : d) {
        sb.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
      }
      return sb.toString();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Prints the built-in digests, one {@code key<TAB>value} line each, as UTF-8 (forked-JVM entry point). */
  public static void main(String[] args) {
    Map<String, String> d = digests(UmlRenderer.builder().build(), true);
    StringBuilder sb = new StringBuilder();
    for (Map.Entry<String, String> e : d.entrySet()) {
      sb.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
    }
    System.out.write(sb.toString().getBytes(StandardCharsets.UTF_8), 0, sb.toString().getBytes(StandardCharsets.UTF_8).length);
    System.out.flush();
  }
}
