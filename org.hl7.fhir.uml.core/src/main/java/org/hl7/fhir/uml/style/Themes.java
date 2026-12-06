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
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.source.LineSyntax;

/**
 * The built-in themes ({@code plain}, {@code spacelab}, {@code toy}, {@code vibrant}) and the {@code !theme} line.
 *
 * <p>A theme applies at the position of its {@code !theme} line: {@link #apply} writes the theme's values for the
 * diagram's family into the skinparam store being filled, so a {@code skinparam} written before the line is replaced
 * and one written after it wins (docs/spec/themes.md section 2). A theme name that is not built in, and every
 * {@code !theme name from dir} form, is an error for the diagram ({@link #problem}); nothing is ever read from a
 * directory (spec section 7, decision 1101).
 */
public final class Themes {

  /** The built-in theme names, in the order of the spec. */
  public static final List<String> NAMES = List.of("plain", "spacelab", "toy", "vibrant");

  private static final Pattern NAME = Regex.compile("^!theme\\s++(\\S++)", Pattern.CASE_INSENSITIVE);
  private static final Pattern FROM = Regex.compile("\\s++from\\s++", Pattern.CASE_INSENSITIVE);

  private static final Map<String, Theme> CACHE = new ConcurrentHashMap<>();

  private Themes() {
  }

  /**
   * A parsed {@code !theme} line.
   *
   * @param name the theme name as written
   * @param from the directory of the {@code from} form, or null
   */
  public record Ref(String name, String from) {
  }

  /** True when the line (as written, leading blanks allowed) is a {@code !theme} line. */
  public static boolean isThemeLine(String text) {
    return text != null && text.strip().regionMatches(true, 0, "!theme", 0, 6)
        && (text.strip().length() == 6 || Character.isWhitespace(text.strip().charAt(6)));
  }

  /**
   * Reads a {@code !theme} line; {@code text} may omit the leading {@code !theme} (the sequence parser keeps only the
   * rest).
   */
  public static Optional<Ref> parse(String text) {
    if (text == null) {
      return Optional.empty();
    }
    String t = text.strip();
    if (!isThemeLine(t)) {
      t = "!theme " + t;
    }
    Matcher m = Regex.on(NAME, t);
    if (!m.lookingAt()) {
      return Optional.empty();
    }
    int nameEnd = m.end();
    String name = m.group(1);
    if (name.length() > 1 && name.startsWith("\"") && name.endsWith("\"")) {
      name = name.substring(1, name.length() - 1);
    }
    Matcher from = Regex.on(FROM, t).region(nameEnd, t.length());
    if (from.lookingAt()) {
      int start = from.end();
      int end = LineSyntax.firstLineEnd(t, start);
      if (end == t.length()) {
        while (end > start && LineSyntax.blank(t.charAt(end - 1))) {
          end--;
        }
        if (end > start) {
          return Optional.of(new Ref(name, t.substring(start, end)));
        }
      } else if (!LineSyntax.blank(t.charAt(end)) && LineSyntax.firstLineEnd(t, end + 1) == t.length()) {
        // A Unicode line terminator can match the last \S, but neither adjacent dot can cross it.
        return Optional.of(new Ref(name, t.substring(start, end + 1)));
      }
    }
    return LineSyntax.firstLineEnd(t, nameEnd) == t.length() ? Optional.of(new Ref(name, null)) : Optional.empty();
  }

  /** The built-in theme of that name (case-insensitive), if there is one. */
  public static Optional<Theme> find(String name) {
    if (name == null) {
      return Optional.empty();
    }
    String n = name.strip().toLowerCase(Locale.ROOT);
    if (!NAMES.contains(n)) {
      return Optional.empty();
    }
    return Optional.of(CACHE.computeIfAbsent(n, Themes::load));
  }

  /**
   * The theme a reference selects, empty for an unknown name and for every {@code from} form (which cannot be loaded).
   */
  public static Optional<Theme> resolve(Ref ref) {
    return ref.from() == null ? find(ref.name()) : Optional.empty();
  }

  /** The error message of a reference that cannot be loaded, empty when it can. */
  public static Optional<String> problem(Ref ref) {
    if (resolve(ref).isPresent()) {
      return Optional.empty();
    }
    return Optional.of("Theme '" + ref.name() + "'"
        + (ref.from() == null ? " is unavailable" : " cannot be loaded from " + ref.from()));
  }

  /**
   * Applies the theme a {@code !theme} line names to {@code target} for {@code family}. Returns the theme, or empty
   * when the line is not a theme line or names a theme that cannot be loaded (nothing is changed then).
   */
  public static Optional<Theme> apply(String text, SkinparamStore target, Theme.Family family) {
    Optional<Theme> t = parse(text).flatMap(Themes::resolve);
    t.ifPresent(theme -> theme.apply(target, family));
    return t;
  }

  private static Theme load(String name) {
    String resource = "themes/" + name + ".properties";
    // the settings are applied in the order the file writes them: a later one can win over an earlier one that competes
    // by position (spec/class.md 11.1), so the order a Properties table keeps (none) would not do
    Map<String, String> ordered = new LinkedHashMap<>();
    Properties p = new Properties() {
      private static final long serialVersionUID = 1L;

      @Override
      public synchronized Object put(Object key, Object value) {
        // a repeated key moves to the position of its last write (the later declaration wins by position)
        ordered.remove((String) key);
        ordered.put((String) key, (String) value);
        return super.put(key, value);
      }
    };
    try (InputStream in = Themes.class.getResourceAsStream(resource)) {
      if (in == null) {
        throw new IllegalStateException("missing resource " + resource);
      }
      try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
        p.load(r);
      }
    } catch (IOException e) {
      throw new IllegalStateException("cannot read " + resource, e);
    }
    double scale = 1;
    Map<Theme.Family, Map<String, String>> layers = new EnumMap<>(Theme.Family.class);
    for (Map.Entry<String, String> entry : ordered.entrySet()) {
      String key = entry.getKey();
      String value = entry.getValue().strip();
      if (key.equals("scale")) {
        scale = number(value);
        continue;
      }
      int dot = key.indexOf('.');
      if (dot < 0) {
        throw new IllegalStateException(resource + ": key without a family: " + key);
      }
      Theme.Family family = Theme.Family.valueOf(key.substring(0, dot).toUpperCase(Locale.ROOT));
      layers.computeIfAbsent(family, f -> new LinkedHashMap<>()).put(key.substring(dot + 1), value);
    }
    return new Theme(name, scale, layers);
  }

  /** A number or a ratio {@code a/b}. */
  private static double number(String v) {
    int slash = v.indexOf('/');
    if (slash > 0) {
      return Double.parseDouble(v.substring(0, slash).strip()) / Double.parseDouble(v.substring(slash + 1).strip());
    }
    return Double.parseDouble(v);
  }
}
