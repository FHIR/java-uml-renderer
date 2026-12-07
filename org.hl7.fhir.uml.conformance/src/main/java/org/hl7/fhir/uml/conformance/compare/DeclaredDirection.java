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
package org.hl7.fhir.uml.conformance.compare;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.conformance.Json;

/**
 * The layout direction a diagram source declares (decision 1353, owner answer 1348 section 5): {@code left to right
 * direction} or {@code top to bottom direction}. The graph T2 check uses it for the rank axis when the source has one,
 * and infers the axis from the links only when it has none. Nothing else sets the direction: {@code skinparam rankdir}
 * has no effect in the oracle (graph-layout.md section 2) and the other directions are mindmap and WBS keywords.
 *
 * <p>The scan is textual, over one {@code @start} to {@code @end} block: comment lines (a leading {@code '} and
 * {@code /' ... '/} blocks) are ignored, the last declaration of a block wins, and a relative {@code !include} of a
 * file next to the source is followed (depth 3) because the corpus has one diagram whose direction lives in its
 * include. Preprocessor conditionals and library includes are not evaluated. An include is read only when its real path
 * (symbolic links resolved) is inside the source root the suites give the renderer (the case folder of a feature case,
 * the corpus {@code src/} folder), as the suites' include resolver does, and no file larger than the renderer's
 * source limit is read (decision 1368 item 8).
 */
public final class DeclaredDirection {

  private static final Pattern DIRECTION =
      Pattern.compile("^\\s*(left\\s+to\\s+right|top\\s+to\\s+bottom)\\s+direction\\s*$", Pattern.CASE_INSENSITIVE);
  private static final Pattern START = Pattern.compile("^\\s*@start(\\w+)\\b(.*)$", Pattern.CASE_INSENSITIVE);
  private static final Pattern END = Pattern.compile("^\\s*@end\\w+\\b", Pattern.CASE_INSENSITIVE);
  static final Pattern INCLUDE =
      Pattern.compile("^\\s*!include(?:_once)?\\s+([^\\s<>\"]+)\\s*$", Pattern.CASE_INSENSITIVE);
  private static final Pattern IMAGE_INDEX = Pattern.compile("^(.*)_(\\d{3})$");
  static final int MAX_INCLUDE_DEPTH = 3;
  /**
   * The longest file read, in bytes: the renderer's source limit in characters, four bytes each (the longest UTF-8
   * character), so that no file the renderer accepts is cut.
   */
  static final long MAX_READ_BYTES = 4L * org.hl7.fhir.uml.Limits.defaults().maxSourceChars();

  private DeclaredDirection() {}

  /** One diagram block of a source: its declared name (empty when none) and its text. */
  record Block(String name, String text) {}

  /** The blocks of a source text, in order. Text outside a block is ignored. */
  static List<Block> blocks(String source) {
    List<Block> out = new ArrayList<>();
    String name = null;
    StringBuilder text = null;
    for (String line : source.split("\r\n|\r|\n", -1)) {
      if (text == null) {
        Matcher m = START.matcher(line);
        if (m.matches()) {
          name = firstToken(m.group(2));
          text = new StringBuilder();
        }
      } else if (END.matcher(line).find()) {
        out.add(new Block(name, text.toString()));
        text = null;
      } else {
        text.append(line).append('\n');
      }
    }
    if (text != null) {
      out.add(new Block(name, text.toString()));
    }
    return out;
  }

  private static String firstToken(String rest) {
    String s = rest.strip();
    if (s.startsWith("(")) {
      return "";
    }
    if (s.startsWith("\"")) {
      int j = s.indexOf('"', 1);
      return j < 0 ? s.substring(1) : s.substring(1, j);
    }
    int j = 0;
    while (j < s.length() && !Character.isWhitespace(s.charAt(j))) {
      j++;
    }
    return s.substring(0, j);
  }

  /**
   * The direction declared in a block text: {@code TRUE} left to right, {@code FALSE} top to bottom, {@code null}
   * when the block declares none. {@code includeDir} (nullable) is where a relative {@code !include} is looked up; an
   * include is followed only inside {@code includeDir} itself (see {@link #ofText(String, Path, Path)}).
   */
  static Boolean ofText(String text, Path includeDir) {
    return scan(text, includeDir, includeDir, 0);
  }

  /** As {@link #ofText(String, Path)}, following only includes whose real path is inside {@code root}. */
  static Boolean ofText(String text, Path includeDir, Path root) {
    return scan(text, includeDir, root, 0);
  }

  /**
   * The text of a file, or null when it is larger than {@link #MAX_READ_BYTES} or not a regular file.
   */
  static String readCapped(Path file) throws IOException {
    if (!Files.isRegularFile(file) || Files.size(file) > MAX_READ_BYTES) {
      return null;
    }
    return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
  }

  /** The real path of an include target when it is a regular file inside {@code root}, else null. */
  static Path contained(Path root, Path includeDir, String target) {
    try {
      if (root == null || target.contains("://")) {
        return null;
      }
      Path p = Path.of(target);
      Path file = (p.isAbsolute() ? p : includeDir.resolve(p)).normalize();
      if (!Files.isRegularFile(file)) {
        return null;
      }
      Path real = file.toRealPath();
      return real.startsWith(root.toRealPath()) ? real : null;
    } catch (IOException | RuntimeException e) {
      return null; // an invalid path or an unreadable root
    }
  }

  private static Boolean scan(String text, Path includeDir, Path root, int depth) {
    Boolean found = null;
    boolean inBlockComment = false;
    for (String line : text.split("\r\n|\r|\n", -1)) {
      String t = line.strip();
      if (inBlockComment) {
        if (t.contains("'/")) {
          inBlockComment = false;
        }
        continue;
      }
      if (t.startsWith("/'")) {
        inBlockComment = !t.contains("'/");
        continue;
      }
      if (t.startsWith("'")) {
        continue;
      }
      Matcher d = DIRECTION.matcher(line);
      if (d.matches()) {
        found = d.group(1).toLowerCase(java.util.Locale.ROOT).startsWith("left");
        continue;
      }
      Matcher inc = INCLUDE.matcher(line);
      if (inc.matches() && includeDir != null && depth < MAX_INCLUDE_DEPTH) {
        String target = inc.group(1);
        int bang = target.indexOf('!');
        Path file = contained(root, includeDir, bang < 0 ? target : target.substring(0, bang));
        if (file != null) {
          try {
            String included = readCapped(file);
            Boolean viaInclude = included == null ? null : scan(included, file.getParent(), root, depth + 1);
            if (viaInclude != null) {
              found = viaInclude;
            }
          } catch (IOException e) {
            // an unreadable include declares nothing
          }
        }
      }
    }
    return found;
  }

  /**
   * The direction declared for one image of a source: the block whose name is the image stem, else the block at the
   * index the stem's {@code _NNN} suffix gives (none: the first). {@code null} when that block declares none or the
   * image matches no block.
   */
  public static Boolean forImage(String source, String imageName, Path includeDir) {
    return forImage(source, imageName, includeDir, includeDir);
  }

  /** As {@link #forImage(String, String, Path)}, following only includes inside {@code root}. */
  public static Boolean forImage(String source, String imageName, Path includeDir, Path root) {
    Block pick = blockFor(source, imageName);
    return pick == null ? null : ofText(pick.text(), includeDir, root);
  }

  /** The block of a source that one image came from (see {@link #forImage}), or null. */
  static Block blockFor(String source, String imageName) {
    List<Block> blocks = blocks(source);
    if (blocks.isEmpty()) {
      return null;
    }
    String stem = imageName.endsWith(".svg") ? imageName.substring(0, imageName.length() - 4) : imageName;
    Block pick = null;
    for (Block b : blocks) {
      if (b.name() != null && !b.name().isEmpty() && b.name().equals(stem)) {
        pick = b;
        break;
      }
    }
    if (pick == null) {
      int index = 0;
      Matcher m = IMAGE_INDEX.matcher(stem);
      if (m.matches()) {
        index = Integer.parseInt(m.group(2));
      }
      if (index >= blocks.size()) {
        return null;
      }
      pick = blocks.get(index);
    }
    return pick;
  }

  /**
   * The source file of a case, or null when it cannot be found (then no direction is declared and the comparator infers
   * it). Two layouts: a feature or publisher case ({@code official/} next to {@code case.puml}), and a corpus entry
   * whose {@code oracle.json} names {@code repo} and {@code source} ({@code corpus/official/<repo>/<source>/} with the
   * file at {@code corpus/src/<repo>/<source>}); the suites symlink the official files, so the link is resolved.
   */
  public static Path locate(Path officialDir) {
    try {
      Path oracle = officialDir.resolve("oracle.json");
      if (officialDir.getFileName() != null && officialDir.getFileName().toString().equals("official")) {
        Path c = officialDir.resolveSibling("case.puml");
        if (Files.isRegularFile(c)) {
          return c;
        }
      }
      if (!Files.isRegularFile(oracle)) {
        return null;
      }
      Map<String, Object> m = Json.parseObject(Files.readString(oracle));
      Object repo = m.get("repo");
      Object source = m.get("source");
      if (repo == null || source == null) {
        return null;
      }
      Path real = oracle.toRealPath().getParent();
      String key = repo + "/" + source;
      Path keyPath = Path.of(key);
      if (real == null || !real.endsWith(keyPath)) {
        return null;
      }
      Path root = real;
      for (int i = 0; i < keyPath.getNameCount(); i++) {
        root = root.getParent();
      }
      Path src = root == null || root.getParent() == null ? null : root.getParent().resolve("src").resolve(key);
      return src != null && Files.isRegularFile(src) ? src : null;
    } catch (IOException | RuntimeException e) {
      return null;
    }
  }

  /**
   * The folder includes of a located source may come from, as the suites' include resolver has it: the case folder of
   * a feature or publisher case, the corpus {@code src/} folder of a corpus file. Null when {@code src} is null. The
   * layout is told by where the source lives (next to an {@code official/} folder, as {@link #locate} finds a feature
   * case), not by its name: a corpus file may be called {@code case.puml} too (decision 1369 S8).
   */
  static Path rootOf(Path officialDir, Path src) {
    if (src == null) {
      return null;
    }
    Path name = officialDir.getFileName();
    if (name != null && name.toString().equals("official") && src.equals(officialDir.resolveSibling("case.puml"))) {
      return src.getParent();
    }
    // corpus: <corpus>/src/<repo>/<source>; the oracle.json names repo and source
    try {
      Map<String, Object> m = Json.parseObject(Files.readString(officialDir.resolve("oracle.json")));
      Path key = Path.of(m.get("repo") + "/" + m.get("source"));
      Path root = src;
      for (int i = 0; i < key.getNameCount(); i++) {
        root = root.getParent();
      }
      return root;
    } catch (IOException | RuntimeException e) {
      return src.getParent();
    }
  }

  /** The declared direction of one image of the case in {@code officialDir}, or null (see {@link #locate}). */
  public static Boolean forCase(Path officialDir, String imageName) {
    Path src = locate(officialDir);
    return forSource(src, rootOf(officialDir, src), imageName);
  }

  static Boolean forSource(Path src, Path root, String imageName) {
    if (src == null) {
      return null;
    }
    try {
      String text = readCapped(src);
      return text == null ? null : forImage(text, imageName, src.getParent(), root);
    } catch (IOException e) {
      return null;
    }
  }
}
