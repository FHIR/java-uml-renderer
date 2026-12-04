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

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * A built-in theme: a named set of style values per diagram family and a scale factor. The values are data (the
 * {@code themes/*.properties} resources, measured from the reference output, docs/spec/themes.md); this class only
 * holds and applies them. Values use the skinparam names of the families (for example
 * {@code participantbackgroundcolor}, {@code nodebordercolor}), so a theme is applied by writing them into the
 * document's skinparam store at the position of the {@code !theme} line (decision 1100).
 *
 * @param name   the lower-case theme name
 * @param scale  the factor every length is multiplied by (1 for all themes but {@code spacelab})
 * @param layers the values by family; {@link Family#ALL} holds those every family takes
 */
public record Theme(String name, double scale, Map<Family, Map<String, String>> layers) {

  /** The diagram families a theme can carry values for. */
  public enum Family {
    /** Values every family takes (fonts, canvas, title). */
    ALL,
    SEQUENCE,
    ACTIVITY,
    CLASS,
    DESCRIPTION,
    STATE,
    /** Mindmaps and WBS (the tree family). */
    MINDMAP
  }

  public Theme {
    Objects.requireNonNull(name, "name");
    EnumMap<Family, Map<String, String>> copy = new EnumMap<>(Family.class);
    for (Map.Entry<Family, Map<String, String>> e : layers.entrySet()) {
      copy.put(e.getKey(), Collections.unmodifiableMap(new LinkedHashMap<>(e.getValue())));
    }
    layers = Collections.unmodifiableMap(copy);
  }

  /** The values a family takes: the {@link Family#ALL} ones, then the family's own on top. */
  public Map<String, String> values(Family family) {
    Map<String, String> out = new LinkedHashMap<>(layers.getOrDefault(Family.ALL, Map.of()));
    if (family != Family.ALL) {
      out.putAll(layers.getOrDefault(family, Map.of()));
    }
    return out;
  }

  /** The family's values as a skinparam layer. */
  public SkinparamStore layer(Family family) {
    SkinparamStore s = new SkinparamStore();
    apply(s, family);
    return s;
  }

  /** Writes the family's values into {@code target}; an earlier value of the same name is replaced. */
  public void apply(SkinparamStore target, Family family) {
    // the values of every family first, then the family's own, so a setting that competes by position
    // (a font role, spec/class.md 11.1) lets the family's value win over the all-family default
    Map<String, String> merged = values(family);
    for (String key : layers.getOrDefault(Family.ALL, Map.of()).keySet()) {
      target.set(key, null, merged.get(key));
    }
    if (family != Family.ALL) {
      for (Map.Entry<String, String> e : layers.getOrDefault(family, Map.of()).entrySet()) {
        target.set(e.getKey(), null, e.getValue());
      }
    }
  }

  /** True when the theme scales the diagram. */
  public boolean scales() {
    return Math.abs(scale - 1) > 1e-9;
  }
}
