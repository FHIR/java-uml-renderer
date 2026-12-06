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
package org.hl7.fhir.uml.text;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.hl7.fhir.uml.layout.Regex;

/**
 * The bundled {@code jar:archimate/<name>} sprites (decision 1315): the 61 SVG sprites of the Archimate-PlantUML
 * upstream plus eight hyphenated aliases, generated into {@code sprites/archimate.tsv} by
 * {@code tools/stdlib/gen_archimate_sprites.py}. Names are exact and case sensitive.
 */
final class SpriteLibrary {

  private static final class Holder {
    /** name to svg; an alias maps to the same svg as its target. */
    static final Map<String, String> SVG = new HashMap<>();
    /** name to the layout size recorded by the generator, for tests. */
    static final Map<String, int[]> SIZE = new HashMap<>();

    static {
      Map<String, String> alias = new HashMap<>();
      try (InputStream in = SpriteLibrary.class.getResourceAsStream("sprites/archimate.tsv")) {
        if (in != null) {
          BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
          String line;
          while ((line = r.readLine()) != null) {
            if (line.isEmpty() || line.charAt(0) == '#') {
              continue;
            }
            String[] f = Regex.split(line, "\t", 4);
            if (f.length == 3 && f[0].equals("@alias")) {
              alias.put(f[1], f[2]);
            } else if (f.length == 4) {
              SVG.put(f[0], f[3]);
              SIZE.put(f[0], new int[] {Integer.parseInt(f[1]), Integer.parseInt(f[2])});
            }
          }
        }
      } catch (IOException | NumberFormatException e) {
        // an unreadable resource leaves the library empty: every name is then unknown
      }
      for (Map.Entry<String, String> a : alias.entrySet()) {
        String svg = SVG.get(a.getValue());
        if (svg != null) {
          SVG.put(a.getKey(), svg);
          SIZE.put(a.getKey(), SIZE.get(a.getValue()));
        }
      }
    }
  }

  private static final Map<String, Sprite> CACHE = new ConcurrentHashMap<>();

  private SpriteLibrary() {}

  /** The library sprite {@code archimate/<name>}, or null when there is none. */
  static Sprite archimate(String name) {
    String svg = Holder.SVG.get(name);
    if (svg == null) {
      return null;
    }
    return CACHE.computeIfAbsent(name, k -> SpriteMarkupReader.parse(k, svg, SpriteSet.Budget.trusted()).sprite());
  }

  /** Whether the library has {@code archimate/<name>} (an ArchiMate element shows its icon, not the stereotype). */
  static boolean hasArchimate(String name) {
    return Holder.SVG.containsKey(name);
  }

  /** Every name (sprites and aliases) in the library, sorted. */
  static java.util.List<String> archimateNames() {
    return Holder.SVG.keySet().stream().sorted().toList();
  }

  /** The number of names (sprites and aliases) in the library. */
  static int archimateCount() {
    return Holder.SVG.size();
  }

  /** The layout size {@code {W, H}} the generator recorded for {@code name}, or null. */
  static int[] archimateSize(String name) {
    return Holder.SIZE.get(name);
  }
}
