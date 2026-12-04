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
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * One layer of style values: a map from a lower-case property name, optionally scoped to a
 * stereotype ({@code classbackgroundcolor<<Resource>>}), to the raw text value. Used for the
 * default look, a theme, the document's skinparams and an element's inline style.
 */
public final class SkinparamStore {

  private final Map<String, String> values = new HashMap<>();
  /** The write position of each key (the last write of a key counts), for settings that compete by position. */
  private final Map<String, Long> written = new HashMap<>();
  private long writes;

  /** The canonical key for a name and optional stereotype. */
  static String key(String name, String stereotype) {
    String n = name.toLowerCase(Locale.ROOT);
    return stereotype == null || stereotype.isEmpty() ? n : n + "<<" + stereotype + ">>";
  }

  /** Sets a value; later sets replace earlier ones. {@code stereotype} may be null. */
  public SkinparamStore set(String name, String stereotype, String value) {
    String k = key(name, stereotype);
    values.put(k, value);
    written.put(k, ++writes);
    return this;
  }

  public SkinparamStore set(String name, String value) {
    return set(name, null, value);
  }

  /** Exact lookup of a name in one scope (null stereotype = unscoped). */
  public Optional<String> get(String name, String stereotype) {
    return Optional.ofNullable(values.get(key(name, stereotype)));
  }

  /** The position at which the key was last written (higher is later), or -1 when it is not set. */
  public long position(String name, String stereotype) {
    return written.getOrDefault(key(name, stereotype), -1L);
  }

  public Optional<String> get(String name) {
    return get(name, null);
  }

  /** Value for a canonical key as listed by {@link #keys()}. */
  public String raw(String canonicalKey) {
    return values.get(canonicalKey);
  }

  public boolean isEmpty() {
    return values.isEmpty();
  }

  /** All keys, in canonical form. */
  public Set<String> keys() {
    return Collections.unmodifiableSet(values.keySet());
  }
}
