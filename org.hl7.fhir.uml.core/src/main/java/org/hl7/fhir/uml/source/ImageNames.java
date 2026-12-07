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

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.hl7.fhir.uml.layout.Regex;

/**
 * Output file names follow the command line's image-count rule. Unnamed blocks share the source stem and a
 * counter. Named blocks start their own numbering at zero and advance the shared counter by their extra pages.
 * A declared name's folder segments are kept, joined with {@code _}, and a trailing {@code .svg} or {@code .png} is
 * stripped (docs/spec/image-names.md 8.1). A character that is not allowed in a file name on every platform becomes
 * {@code _}, and a Windows device name ({@code CON}, {@code NUL}, ...) gets a {@code _} after it ({@link #portable},
 * decision 1440). Names are compared by their {@link #key}.
 */
public final class ImageNames {

  /**
   * The base name, first image number and whether the block has a usable declared name; {@code original} is the base as
   * declared (or the source stem) before characters not allowed in file names were replaced, or null when nothing was
   * replaced.
   */
  public record BlockName(String base, int firstIndex, boolean named, String original) {

    public BlockName(String base, int firstIndex, boolean named) {
      this(base, firstIndex, named, null);
    }

    /** True when characters of the declared name, or of the source stem, were replaced. */
    public boolean changed() {
      return original != null;
    }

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
    private final String rawStem;
    private int unnamed;

    public Counter(String sourceFile) {
      stem = stem(sourceFile);
      String raw = rawStem(sourceFile);
      rawStem = raw.equals(stem) ? null : raw;
    }

    /** The name and first image number for the next block, before its image count is known. */
    public BlockName next(SourceBlock block) {
      String declared = fromDeclared(block.declaredName());
      if (declared == null) {
        return new BlockName(stem, unnamed, false, rawStem);
      }
      String raw = flat(block.declaredName(), false);
      return new BlockName(declared, 0, true, raw.equals(declared) ? null : raw);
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

  /** The longest file name, in UTF-8 bytes, that every common file system stores (decision 1440). */
  public static final int MAX_FILE_NAME_BYTES = 255;

  /**
   * The source's last path segment without its extension; the whole segment if it has no extension. Characters not
   * allowed in file names become {@code _} ({@link #portable}).
   */
  public static String stem(String sourceFile) {
    return portable(rawStem(sourceFile));
  }

  private static String rawStem(String sourceFile) {
    String n = sourceFile.replace('\\', '/');
    n = n.substring(n.lastIndexOf('/') + 1);
    int dot = n.lastIndexOf('.');
    return dot > 0 ? n.substring(0, dot) : n;
  }

  /**
   * {@code name} with every character that some common platform does not allow in a file name replaced by {@code _}:
   * control characters (U+0000 to U+001F, U+007F, NUL included), {@code < > : " / \ | ? *}, and an unpaired surrogate.
   * A name whose part before its first dot, without trailing spaces, is a Windows device name ({@code CON}, {@code PRN},
   * {@code AUX}, {@code NUL}, {@code COM0}-{@code COM9}, {@code LPT0}-{@code LPT9}, with superscript digits too, and
   * {@code CONIN$}, {@code CONOUT$}) gets {@code _} after that part. The same name always gives the same result.
   */
  public static String portable(String name) {
    StringBuilder b = null;
    for (int i = 0; i < name.length(); i++) {
      char c = name.charAt(i);
      boolean bad = c < 0x20 || c == 0x7f || FORBIDDEN.indexOf(c) >= 0;
      if (Character.isHighSurrogate(c)) {
        if (i + 1 < name.length() && Character.isLowSurrogate(name.charAt(i + 1))) {
          i++;
          continue;
        }
        bad = true;
      } else if (Character.isLowSurrogate(c)) {
        bad = true;
      }
      if (bad) {
        if (b == null) {
          b = new StringBuilder(name);
        }
        b.setCharAt(i, '_');
      }
    }
    String out = b == null ? name : b.toString();
    int device = deviceEnd(out);
    return device < 0 ? out : out.substring(0, device) + "_" + out.substring(device);
  }

  /** The characters Windows forbids in a file name, with both separators. */
  private static final String FORBIDDEN = "<>:\"/\\|?*";

  private static final java.util.Set<String> DEVICES = devices();

  private static java.util.Set<String> devices() {
    List<String> names = new ArrayList<>(List.of("CON", "PRN", "AUX", "NUL", "CONIN$", "CONOUT$"));
    for (String port : List.of("COM", "LPT")) {
      for (char d = '0'; d <= '9'; d++) {
        names.add(port + d);
      }
      for (String superscript : List.of("\u00b9", "\u00b2", "\u00b3")) {
        names.add(port + superscript);
      }
    }
    return java.util.Set.copyOf(names);
  }

  /**
   * Where the device name ends when the part of {@code n} before its first dot, without trailing spaces, is a Windows
   * device name (ASCII letters compared ignoring case); -1 otherwise.
   */
  private static int deviceEnd(String n) {
    int dot = n.indexOf('.');
    int end = dot < 0 ? n.length() : dot;
    while (end > 0 && n.charAt(end - 1) == ' ') {
      end--;
    }
    if (end < 3 || end > 7) {
      return -1;
    }
    StringBuilder upper = new StringBuilder(end);
    for (int i = 0; i < end; i++) {
      char c = n.charAt(i);
      upper.append(c >= 'a' && c <= 'z' ? (char) (c - ('a' - 'A')) : c);
    }
    return DEVICES.contains(upper.toString()) ? end : -1;
  }

  /** Whether {@code fileName} is longer than {@link #MAX_FILE_NAME_BYTES} in UTF-8. */
  public static boolean tooLong(String fileName) {
    return fileName.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_FILE_NAME_BYTES;
  }

  /**
   * The flat name of what follows {@code @startuml}, or null if the block is unnamed and takes the source stem
   * (docs/spec/image-names.md 8.1). The name is read as a relative path: {@code \} equals {@code /}, a name ending
   * in a separator or whose file part is empty, {@code .} or {@code ..} names only a folder, one {@code .svg} or
   * {@code .png} is dropped from the file part, a leading drive, empty and {@code .} folder segments are dropped and
   * {@code ..} removes the folder segment before it. The kept segments are joined with {@code _}, and the result
   * made {@link #portable} (decision 1440).
   */
  static String fromDeclared(String s) {
    return flat(s, true);
  }

  /** The flat name; with {@code portable} false, before {@link #portable} (to tell whether it changed anything). */
  private static String flat(String s, boolean portable) {
    if (s == null) {
      return null;
    }
    s = s.trim().replace('\\', '/');
    if (s.isEmpty() || s.endsWith("/")) {
      return null;
    }
    String[] segments = Regex.split(s, "/", -1);
    String file = segments[segments.length - 1];
    // the publisher's code strips only .svg, but the command line it stands in for (and so the stored oracle output)
    // also replaces .png, which one corpus file uses
    if (endsWithAsciiIgnoringCase(file, ".svg") || endsWithAsciiIgnoringCase(file, ".png")) {
      file = file.substring(0, file.length() - 4);
    }
    if (file.isEmpty() || file.equals(".") || file.equals("..")) {
      return null;
    }
    List<String> folders = new ArrayList<>();
    for (int i = 0; i < segments.length - 1; i++) {
      String segment = segments[i];
      if (i == 0 && isDrive(segment)) {
        continue;
      }
      if (segment.isEmpty() || segment.equals(".")) {
        continue;
      }
      if (segment.equals("..")) {
        if (!folders.isEmpty()) {
          folders.remove(folders.size() - 1);
        }
        continue;
      }
      folders.add(segment);
    }
    folders.add(file);
    String joined = String.join("_", folders);
    return portable ? portable(joined) : joined;
  }

  /** One ASCII letter and a colon, as in {@code C:}. */
  private static boolean isDrive(String segment) {
    if (segment.length() != 2 || segment.charAt(1) != ':') {
      return false;
    }
    char c = segment.charAt(0);
    return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z');
  }

  /** Whether {@code s} ends with the lower-case ASCII {@code suffix}, comparing ASCII letters ignoring case only. */
  private static boolean endsWithAsciiIgnoringCase(String s, String suffix) {
    int start = s.length() - suffix.length();
    if (start < 0) {
      return false;
    }
    for (int i = 0; i < suffix.length(); i++) {
      char c = s.charAt(start + i);
      if (c >= 'A' && c <= 'Z') {
        c = (char) (c + ('a' - 'A'));
      }
      if (c != suffix.charAt(i)) {
        return false;
      }
    }
    return true;
  }

  /**
   * The name key of a written name (docs/spec/image-names.md 8.2): {@code NFC(lower(NFC(name)))}, with {@code lower}
   * the {@link Locale#ROOT} lower case. Two images with equal keys have the same name; written names keep their own
   * spelling.
   */
  public static String key(String name) {
    String lower = Normalizer.normalize(name, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
    return Normalizer.normalize(lower, Normalizer.Form.NFC);
  }
}
