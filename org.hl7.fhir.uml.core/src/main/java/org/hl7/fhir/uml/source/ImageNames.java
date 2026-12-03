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
package org.hl7.fhir.uml.source;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Output file names, by the rule the publisher has always used (it is what the PlantUML command line gave the
 * templates): the name after {@code @startuml} if there is one, otherwise the source file's name without its
 * extension; the second and later unnamed images of one source get {@code _001}, {@code _002}, ... A name is only
 * ever a file name: directories in it are dropped and a trailing {@code .svg} or {@code .png} is ignored.
 */
public final class ImageNames {

  /**
   * The names for the images of one block.
   *
   * @param base       the name without {@code .svg} and without a counter
   * @param firstIndex the counter of the block's first image: 0 for a named block, otherwise the number of unnamed
   *                   blocks before it
   */
  public record BlockName(String base, int firstIndex) {

    /** The file name of the block's {@code i}-th image (0-based; blocks with {@code newpage} have several). */
    public String fileName(int i) {
      return ImageNames.fileName(base, firstIndex + i);
    }
  }

  private ImageNames() {
  }

  /** The names for every block of a source, in order. */
  public static List<BlockName> assign(String sourceFile, List<SourceBlock> blocks) {
    String stem = stem(sourceFile);
    List<BlockName> out = new ArrayList<>();
    int unnamed = 0;
    for (SourceBlock b : blocks) {
      String declared = fromDeclared(b.declaredName());
      if (declared != null) {
        out.add(new BlockName(declared, 0));
      } else {
        out.add(new BlockName(stem, unnamed));
        unnamed++;
      }
    }
    return out;
  }

  /** {@code base.svg} for counter 0, otherwise {@code base_NNN.svg}. */
  public static String fileName(String base, int counter) {
    return counter == 0 ? base + ".svg" : base + "_" + String.format(Locale.ROOT, "%03d", counter) + ".svg";
  }

  /** The source's last path segment without its extension; the whole segment if it has no extension. */
  public static String stem(String sourceFile) {
    String n = sourceFile.replace('\\', '/');
    n = n.substring(n.lastIndexOf('/') + 1);
    int dot = n.lastIndexOf('.');
    return clean(dot > 0 ? n.substring(0, dot) : n);
  }

  /** Control characters (NUL included) cannot be in a file name; they become underscores. */
  private static String clean(String s) {
    StringBuilder b = null;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c < 0x20 || c == 0x7f) {
        if (b == null) {
          b = new StringBuilder(s);
        }
        b.setCharAt(i, '_');
      }
    }
    return b == null ? s : b.toString();
  }

  /** The usable name in what follows {@code @startuml}, or null if the source file's name is to be used. */
  static String fromDeclared(String s) {
    if (s == null) {
      return null;
    }
    s = s.trim().replace('\\', '/');
    if (s.isEmpty() || s.endsWith("/")) {
      return null;
    }
    s = s.substring(s.lastIndexOf('/') + 1);
    // the publisher's code strips only .svg, but the command line it stands in for (and so the stored oracle output)
    // also replaces .png, which one corpus file uses
    String lower = s.toLowerCase(Locale.ROOT);
    if (lower.endsWith(".svg") || lower.endsWith(".png")) {
      s = s.substring(0, s.length() - 4);
    }
    return s.isEmpty() || s.equals(".") || s.equals("..") ? null : clean(s);
  }
}
