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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.text.MaterialIcons;

/**
 * The libraries that {@code !include <library/file>} can name (docs/spec/stdlib.md section 2). {@code archimate} is
 * bundled as library files, {@code material} as icons ({@link #resolveMaterial}, decisions 1349 and 1355); the other
 * libraries the reference tool ships are recognised so that the error can name them. A library name and a file name
 * are matched without regard to case, the {@code .puml} extension is optional, and sub-directories are allowed (for
 * {@code archimate}).
 *
 * <p>
 * A bundled file is named {@code <library/Path.puml>} with the case of the resource. Nothing here reads the file
 * system: the files are class-path resources written by {@code tools/stdlib/gen_archimate_puml.py} and
 * {@code tools/stdlib/gen_material.py}.
 */
final class StandardLibrary {

  private static final String RESOURCE_ROOT = "/org/hl7/fhir/uml/preproc/stdlib/";
  private static final Set<String> BUNDLED = Set.of("archimate", "material");
  /** The name of the material library file that switches the {@code MA_<ICON>} macros on (every other name is an icon). */
  static final String MATERIAL_COMMON = "common";
  /**
   * The other libraries the reference tool's documentation page lists (plantuml.com/stdlib, read 2026-12-03), and the
   * three of them the oracle was seen to accept (spec stdlib.md section 2). Only the wording of the refusal depends
   * on this list: a library named here "is not supported", any other one is "unknown".
   */
  private static final Set<String> RECOGNISED = Set.of("c4", "tupadr3", "awslib", "aws", "azure", "cloudinsight",
      "cloudogu", "edgy", "elastic", "kubernetes", "logos", "office", "osa", "material");
  private static final Map<String, List<String>> INDEX = new ConcurrentHashMap<>();

  private StandardLibrary() {
  }

  /** True if the include target is written as a library reference, {@code <...>}. */
  static boolean isLibraryTarget(String target) {
    return target.startsWith("<");
  }

  /**
   * True if the target names a library the reference tool ships and we do not bundle (so a diagram written for it
   * may be fine there): the include is reported, but after the errors the rest of the block would give.
   */
  static boolean isUnsupportedLibrary(String target) {
    String t = target.strip();
    int slash = t.indexOf('/');
    if (!isLibraryTarget(t) || slash < 2) {
      return false;
    }
    String lib = t.substring(1, slash).toLowerCase(Locale.ROOT);
    return RECOGNISED.contains(lib) && !BUNDLED.contains(lib);
  }

  /**
   * Finds the file a library include names. {@code includingFile} is the name of a standard library file the caller
   * knows to be one (an earlier result of this method), or null for any other file; it matters only for a relative
   * target, which is looked up in the same library.
   *
   * @return the file, or a refusal whose reason says what is wrong; never not-found
   */
  static IncludeResolver.Result resolve(String includingFile, String target) {
    String t = target.strip();
    if (!isLibraryTarget(t)) {
      return includingFile == null ? IncludeResolver.Result.refused("only standard library files can be included "
          + "from the standard library") : resolveRelative(includingFile, t);
    }
    if (!t.endsWith(">") || t.length() < 3) {
      return IncludeResolver.Result.refused("a standard library file is written <library/file>");
    }
    String inner = t.substring(1, t.length() - 1);
    int slash = inner.indexOf('/');
    if (slash <= 0 || inner.indexOf(' ') >= 0 || inner.indexOf('<') >= 0 || inner.indexOf('>') >= 0
        || inner.indexOf('\\') >= 0) {
      return IncludeResolver.Result.refused("a standard library file is written <library/file>");
    }
    String lib = inner.substring(0, slash);
    String path = inner.substring(slash + 1);
    return lookup(lib.toLowerCase(Locale.ROOT), lib, path);
  }

  private static IncludeResolver.Result resolveRelative(String includingFile, String target) {
    // "<archimate/Archimate.puml>" includes "themes/shared_style.puml" from the same library
    int slash = includingFile.indexOf('/');
    if (slash < 0 || target.isEmpty() || target.startsWith("/")) {
      return IncludeResolver.Result.refused("only standard library files can be included from the standard library");
    }
    String lib = includingFile.substring(1, slash);
    String dir = includingFile.substring(slash + 1, includingFile.length() - 1);
    int last = dir.lastIndexOf('/');
    dir = last < 0 ? "" : dir.substring(0, last + 1);
    List<String> parts = new ArrayList<>();
    for (String p : Regex.split((dir + target), "/", -1)) {
      if (p.equals("..")) {
        if (parts.isEmpty()) {
          return IncludeResolver.Result.refused("the file is outside the standard library");
        }
        parts.remove(parts.size() - 1);
      } else if (!p.equals(".") && !p.isEmpty()) {
        parts.add(p);
      }
    }
    return lookup(lib.toLowerCase(Locale.ROOT), lib, String.join("/", parts));
  }

  private static IncludeResolver.Result lookup(String libKey, String libWritten, String path) {
    if (libKey.equals("material")) {
      return resolveMaterial(libWritten, path);
    }
    if (!BUNDLED.contains(libKey)) {
      return IncludeResolver.Result.refused(RECOGNISED.contains(libKey)
          ? "standard library \"" + libWritten + "\" is not supported"
          : "unknown standard library \"" + libWritten + "\"");
    }
    String want = stripExtension(path).toLowerCase(Locale.ROOT);
    for (String entry : index(libKey)) {
      if (stripExtension(entry).toLowerCase(Locale.ROOT).equals(want)) {
        String text = read(libKey, entry);
        if (text == null) {
          break;
        }
        return IncludeResolver.Result.found("<" + libKey + "/" + entry + ">", text);
      }
    }
    return IncludeResolver.Result.refused("no file \"" + path + "\" in standard library \"" + libWritten + "\"");
  }

  /**
   * {@code <material/common>} or {@code <material/<icon>>}: the file's name is {@code <material/common>} or
   * {@code <material/name>} with the bundled spelling of the icon (an include is case-insensitive); its text is the
   * sprite definition of the icon ({@code ma_<name>}), or nothing for {@code common}. The macros themselves are
   * built into the preprocessor ({@link Preprocessor}). A name the library does not have, in particular one with a
   * hyphen or one that only Google's set has, is refused (docs/spec/material.md section 4).
   */
  private static IncludeResolver.Result resolveMaterial(String libWritten, String path) {
    String name = stripExtension(path).toLowerCase(Locale.ROOT);
    if (name.equals(MATERIAL_COMMON)) {
      return IncludeResolver.Result.found("<material/" + MATERIAL_COMMON + ">", "");
    }
    if (MaterialIcons.has(name)) {
      return IncludeResolver.Result.found("<material/" + name + ">", "sprite $ma_" + name + " jar:material/" + name);
    }
    return IncludeResolver.Result.refused("no file \"" + path + "\" in standard library \"" + libWritten + "\"");
  }

  private static String stripExtension(String path) {
    return path.regionMatches(true, path.length() - 5, ".puml", 0, 5) ? path.substring(0, path.length() - 5) : path;
  }

  private static List<String> index(String lib) {
    return INDEX.computeIfAbsent(lib, l -> {
      String text = read(l, "index.txt");
      List<String> out = new ArrayList<>();
      if (text != null) {
        for (String line : Regex.split(text, "\n")) {
          if (!line.isBlank() && !line.startsWith("#")) {
            out.add(line.strip());
          }
        }
      }
      return List.copyOf(out);
    });
  }

  private static String read(String lib, String entry) {
    try (InputStream in = StandardLibrary.class.getResourceAsStream(RESOURCE_ROOT + lib + "/" + entry)) {
      return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      return null;
    }
  }
}
