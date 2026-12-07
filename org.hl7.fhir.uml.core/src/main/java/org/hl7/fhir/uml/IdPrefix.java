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
import java.util.Locale;
import java.util.Objects;

/**
 * How the ids an image defines, and every reference to them, are prefixed (decision 1442). An SVG inlined into a page
 * shares the page's id space, so two images with the same ids (the gradients {@code g1}, the filters {@code f1} and
 * {@code text-bg-1}, the entities {@code ent0002}, ...) can take each other's gradients and filters. Three settings:
 *
 * <ul>
 * <li>{@link #off()}, the default: no prefix, the ids the reference tool writes;
 * <li>{@link #auto()}: a prefix made from the image's file name, so images with different names do not share an id
 * (short of a 32-bit hash collision). It depends only on the name, so the same image gets the same ids on every run and host;
 * <li>{@link #of(String)}: the caller's prefix.
 * </ul>
 *
 * <p>The prefix goes before every {@code id}, every {@code url(#...)} that names one, and the {@code data-entity-uid},
 * {@code data-entity-1} and {@code data-entity-2} attributes, which name entities. Links the diagram author writes
 * ({@code href}) are not changed. Immutable.
 */
public final class IdPrefix {

  /** The three settings. */
  public enum Mode {
    /** No prefix. */
    OFF,
    /** A prefix made from each image's file name. */
    AUTO,
    /** The caller's prefix. */
    VALUE
  }

  private static final IdPrefix OFF = new IdPrefix(Mode.OFF, "");
  private static final IdPrefix AUTO = new IdPrefix(Mode.AUTO, "");

  private final Mode mode;
  private final String value;

  private IdPrefix(Mode mode, String value) {
    this.mode = mode;
    this.value = value;
  }

  /** No prefix: the default. */
  public static IdPrefix off() {
    return OFF;
  }

  /**
   * A prefix made from each image's file name: the name without {@code .svg}, with each character other than an ASCII
   * letter, digit, {@code _} or {@code -} replaced by {@code _}, then {@code -}. When a character was replaced, or the
   * name does not start with a letter or {@code _} (the prefix then starts with {@code _}), a hash of the whole name is
   * added before the {@code -}, so names that differ only in those characters still differ. For example {@code flow.svg}
   * gives {@code flow-}, {@code flow_001.svg} gives {@code flow_001-} and {@code UseCase 1.svg} gives
   * {@code UseCase_1_9f063c4b-}.
   */
  public static IdPrefix auto() {
    return AUTO;
  }

  /**
   * The caller's prefix: ASCII letters, digits, {@code _} and {@code -}, starting with a letter or {@code _}. When one
   * request produces several images, the first has exactly this prefix and the n-th (n from 2) has the prefix followed
   * by n and {@code -}, so the images of one request never share an id.
   *
   * @throws IllegalArgumentException when the value is empty or has another character
   */
  public static IdPrefix of(String value) {
    Objects.requireNonNull(value, "value");
    if (value.isEmpty() || !startChar(value.charAt(0))) {
      throw new IllegalArgumentException("an id prefix must start with an ASCII letter or _");
    }
    for (int i = 0; i < value.length(); i++) {
      if (!idChar(value.charAt(i))) {
        throw new IllegalArgumentException("an id prefix may hold only ASCII letters, digits, _ and -");
      }
    }
    return new IdPrefix(Mode.VALUE, value);
  }

  public Mode mode() {
    return mode;
  }

  /** The caller's prefix for {@link Mode#VALUE}; empty otherwise. */
  public String value() {
    return value;
  }

  /**
   * The prefix of one image.
   *
   * @param imageName the image's file name, such as {@code flow_001.svg}
   * @param ordinal   the image's 0-based position among the images the request has produced so far
   */
  String forImage(String imageName, int ordinal) {
    return switch (mode) {
      case OFF -> "";
      case VALUE -> ordinal == 0 ? value : value + (ordinal + 1) + "-";
      case AUTO -> auto(imageName);
    };
  }

  /** The {@link #auto()} prefix of a file name. */
  static String auto(String imageName) {
    String base = imageName.endsWith(".svg") ? imageName.substring(0, imageName.length() - 4) : imageName;
    StringBuilder sb = new StringBuilder(base.length() + 12);
    boolean replaced = false;
    for (int i = 0; i < base.length(); i++) {
      char c = base.charAt(i);
      if (idChar(c)) {
        sb.append(c);
      } else {
        replaced = true;
        // one _ for a whole surrogate pair, as for one character
        if (Character.isHighSurrogate(c) && i + 1 < base.length() && Character.isLowSurrogate(base.charAt(i + 1))) {
          i++;
        }
        sb.append('_');
      }
    }
    // a name that needs a _ in front is changed too: 1 and _1 must not both give _1-
    if (replaced || sb.length() == 0 || !startChar(sb.charAt(0))) {
      if (sb.length() > 0) {
        sb.append('_');
      }
      sb.append(String.format(Locale.ROOT, "%08x", fnv1a(base)));
    }
    if (!startChar(sb.charAt(0))) {
      sb.insert(0, '_');
    }
    return sb.append('-').toString();
  }

  /** 32-bit FNV-1a of the name's UTF-8 bytes: stable on every host and JDK. */
  private static int fnv1a(String s) {
    int h = 0x811c9dc5;
    for (byte b : s.getBytes(StandardCharsets.UTF_8)) {
      h ^= b & 0xff;
      h *= 0x01000193;
    }
    return h;
  }

  private static boolean startChar(char c) {
    return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_';
  }

  private static boolean idChar(char c) {
    return startChar(c) || c >= '0' && c <= '9' || c == '-';
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof IdPrefix p && p.mode == mode && p.value.equals(value);
  }

  @Override
  public int hashCode() {
    return mode.hashCode() * 31 + value.hashCode();
  }

  @Override
  public String toString() {
    return mode == Mode.VALUE ? "IdPrefix[" + value + "]" : "IdPrefix[" + mode + "]";
  }
}
