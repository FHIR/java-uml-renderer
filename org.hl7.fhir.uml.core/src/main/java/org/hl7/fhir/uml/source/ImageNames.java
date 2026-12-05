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

import java.util.Locale;

/**
 * Output file names follow the command line's image-count rule. Unnamed blocks share the source stem and a
 * counter. Named blocks start their own numbering at zero and advance the shared counter by their extra pages.
 * Directory segments and trailing {@code .svg} or {@code .png} are stripped from declared names.
 */
public final class ImageNames {

  /** The base name, first image number and whether the block has a usable declared name. */
  public record BlockName(String base, int firstIndex, boolean named) {

    /** The file name of the block's {@code i}-th image (0-based; blocks with {@code newpage} have several). */
    public String fileName(int i) {
      return ImageNames.fileName(base, firstIndex + i);
    }
  }

  private ImageNames() {
  }

  /** The shared image counter for one source. Call {@link #advance} after processing each complete block. */
  public static final class Counter {

    private final String stem;
    private int unnamed;

    public Counter(String sourceFile) {
      stem = stem(sourceFile);
    }

    /** The name and first image number for the next block, before its image count is known. */
    public BlockName next(SourceBlock block) {
      String declared = fromDeclared(block.declaredName());
      return declared == null ? new BlockName(stem, unnamed, false) : new BlockName(declared, 0, true);
    }

    /** Count the block's images before resolving clashes. A block with no images still counts as one. */
    public void advance(BlockName block, int imagesProduced) {
      unnamed += Math.max(1, imagesProduced) - (block.named() ? 1 : 0);
    }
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
