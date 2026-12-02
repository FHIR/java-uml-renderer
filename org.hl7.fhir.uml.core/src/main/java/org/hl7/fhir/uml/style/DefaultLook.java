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

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * The default look of the reference output, loaded from the data file
 * {@code default-look.properties} (transcribed from docs/spec/defaults.md). Keys are skinparam
 * names plus {@code look.*} fixed numbers.
 */
public final class DefaultLook {

  private static final String RESOURCE = "default-look.properties";
  private static volatile SkinparamStore cached;

  private DefaultLook() {}

  /** The shared default layer. Treat it as read-only. */
  public static SkinparamStore layer() {
    SkinparamStore s = cached;
    if (s == null) {
      synchronized (DefaultLook.class) {
        s = cached;
        if (s == null) {
          s = load();
          cached = s;
        }
      }
    }
    return s;
  }

  private static SkinparamStore load() {
    Properties p = new Properties();
    try (InputStream in = DefaultLook.class.getResourceAsStream(RESOURCE)) {
      if (in == null) {
        throw new IllegalStateException("missing resource " + RESOURCE);
      }
      try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
        p.load(r);
      }
    } catch (IOException e) {
      throw new IllegalStateException("cannot read " + RESOURCE, e);
    }
    SkinparamStore store = new SkinparamStore();
    for (String name : p.stringPropertyNames()) {
      store.set(name, null, p.getProperty(name).strip());
    }
    return store;
  }
}
