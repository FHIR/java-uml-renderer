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
package org.hl7.fhir.uml.cli;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.ByteBuffer;
import java.nio.channels.WritableByteChannel;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.hl7.fhir.uml.source.ImageNames;

/**
 * Writes the images of one command-line run into the output folder (docs/spec/image-names.md 8.4).
 *
 * <p>
 * The run keeps one entry per name key ({@link ImageNames#key}): the latest successful write of that key. A write is
 * staged in a temporary file and committed by an atomic move under exactly its name. An earlier spelling of the same
 * key that this run wrote, and still owns, is first moved onto a placeholder and deleted after the commit, or put back
 * if the commit fails. So the folder holds one file per name key for the files the run writes, under the winner's
 * spelling. The writer never follows a link at a target, never replaces a directory, never writes outside the folder
 * and never moves or deletes a file it did not write (as far as it can tell). Diagnostics go to the error stream as
 * {@code file: severity: message}.
 */
final class ImageWriter {

  /** How many temporary names are drawn before a write gives up. */
  static final int TEMPORARY_ATTEMPTS = 10;

  static final String TEMPORARY_PREFIX = ".uml-render-";
  static final String TEMPORARY_SUFFIX = ".tmp";

  private static final Set<String> DEVICES = devices();

  private final Path out;
  private final Path outAbs;
  private final FileOperations files;
  private final PrintStream err;
  private final SecureRandom random = new SecureRandom();
  private final Map<String, Entry> entries = new HashMap<>();

  /**
   * The latest successful write of one name key: its spelling, the argument and path of its source, the SHA-256 of
   * its bytes, the file key read after its commit (null when the platform gives none or the read failed) and, after a
   * failed restore, the placeholder that keeps the image ({@code aside}; null while the file is at its name).
   */
  private record Entry(String spelling, String argument, Path source, byte[] sha256, Object fileKey, Path aside) {
  }

  /** A write error: the reason after {@code cannot write <name>: }. */
  private static final class Refused extends Exception {
    private static final long serialVersionUID = 1L;

    Refused(String reason) {
      super(reason, null, false, false);
    }
  }

  ImageWriter(Path out, FileOperations files, PrintStream err) {
    this.out = out;
    this.outAbs = out.toAbsolutePath().normalize();
    this.files = files;
    this.err = err;
  }

  /**
   * Writes one image and prints its write error or warnings. Returns false after a write error, which sets the run's
   * exit status to 1; warnings never do.
   *
   * @param argument the source file as given on the command line, for diagnostics
   * @param source   the source file's path, to tell whether an earlier write came from another source
   */
  boolean write(String argument, Path source, String name, byte[] bytes) {
    return new Attempt(argument, source, name, bytes).run();
  }

  /**
   * Why {@code n} is refused as a name in the output folder, or null: it must parse as exactly one name element with
   * no root, resolve to a direct child of the folder with the same name (up to canonical Unicode equivalence) and
   * not be a Windows device name, on any host.
   */
  static String checkName(Path out, String n) {
    Path element;
    try {
      element = out.getFileSystem().getPath(n);
    } catch (InvalidPathException e) {
      return e.getMessage();
    }
    Path outAbs = out.toAbsolutePath().normalize();
    Path p = outAbs.resolve(element);
    Path fileName = p.getFileName();
    if (element.getRoot() != null || element.getNameCount() != 1 || n.equals(".") || n.equals("..")
        || !outAbs.equals(p.getParent()) || fileName == null || !nfc(fileName.toString()).equals(nfc(n))) {
      return out.resolve(element) + " is not a plain file name in " + out;
    }
    if (isDevice(n)) {
      return n + " is a device name on Windows";
    }
    return null;
  }

  /** Whether the part of {@code n} before its first dot, without trailing spaces, is a Windows device name. */
  static boolean isDevice(String n) {
    int dot = n.indexOf('.');
    String base = dot < 0 ? n : n.substring(0, dot);
    int end = base.length();
    while (end > 0 && base.charAt(end - 1) == ' ') {
      end--;
    }
    StringBuilder upper = new StringBuilder(end);
    for (int i = 0; i < end; i++) {
      char c = base.charAt(i);
      upper.append(c >= 'a' && c <= 'z' ? (char) (c - ('a' - 'A')) : c);
    }
    return DEVICES.contains(upper.toString());
  }

  private static Set<String> devices() {
    List<String> names = new ArrayList<>(List.of("CON", "PRN", "AUX", "NUL", "CONIN$", "CONOUT$"));
    for (String port : List.of("COM", "LPT")) {
      for (char d = '0'; d <= '9'; d++) {
        names.add(port + d);
      }
      for (String superscript : List.of("¹", "²", "³")) {
        names.add(port + superscript);
      }
    }
    return Set.copyOf(names);
  }

  private static String nfc(String s) {
    return Normalizer.normalize(s, Normalizer.Form.NFC);
  }

  /**
   * The cause of a failed file operation, for a message that already names the paths. A runtime exception (a
   * {@code SecurityException}, for example) is given as it prints.
   */
  static String detail(Exception x) {
    if (!(x instanceof IOException e)) {
      return x.toString();
    }
    if (e instanceof FileSystemException f && f.getReason() != null) {
      return f.getReason();
    }
    if (e instanceof FileAlreadyExistsException) {
      return "the file already exists";
    }
    if (e instanceof NoSuchFileException) {
      return "no such file";
    }
    if (e instanceof AccessDeniedException) {
      return "access denied";
    }
    if (e instanceof DirectoryNotEmptyException) {
      return "the directory is not empty";
    }
    if (e instanceof NotDirectoryException) {
      return "not a directory";
    }
    String m = e.getMessage();
    return m == null || m.isEmpty() ? e.getClass().getSimpleName() : m;
  }

  private static boolean sameSource(Path a, Path b) {
    try {
      return Files.isSameFile(ManagedPaths.gate(a), ManagedPaths.gate(b));
    } catch (IOException | SecurityException e) {
      return a.toAbsolutePath().normalize().equals(b.toAbsolutePath().normalize());
    }
  }

  private static byte[] sha256(byte[] bytes) {
    return digest().digest(bytes);
  }

  private static MessageDigest digest() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("every Java platform has SHA-256", e);
    }
  }

  private enum PlaceholderState { EMPTY, CHANGED, KEY_UNKNOWN }

  private static void closeQuietly(WritableByteChannel channel) {
    try {
      channel.close();
    } catch (IOException | RuntimeException e) {
      // the write has already failed; recovery deletes the file
    }
  }

  /** One image's write: the steps of the staged write and its recovery. */
  private final class Attempt {
    private final String argument;
    private final Path source;
    private final String name;
    private final Path target;
    private final byte[] bytes;
    private final String key;
    /** Diagnostics after the write error, or the warnings of a successful write, in the order they occurred. */
    private final List<String> later = new ArrayList<>();
    private Entry earlier;
    /** The owned earlier spelling to set aside ({@code Q}), or null. */
    private Path spelling;
    /** The staged image ({@code T}), once created. */
    private Path staged;
    /** The placeholder ({@code B}), once created, and its file key as read after creating it. */
    private Path placeholder;
    private Object placeholderKey;
    private boolean placeholderKeyKnown;
    private boolean setAside;

    Attempt(String argument, Path source, String name, byte[] bytes) {
      this.argument = argument;
      this.source = source;
      this.name = name;
      this.bytes = bytes;
      this.key = ImageNames.key(name);
      Path p;
      try {
        p = out.resolve(name);
      } catch (InvalidPathException e) {
        p = null;
      }
      this.target = p;
    }

    boolean run() {
      try {
        checkTarget();
        checkEarlierSpelling();
        stage();
        if (spelling != null) {
          setAside();
        }
      } catch (Refused r) {
        recoverBeforeCommit();
        report(r.getMessage());
        return false;
      } catch (RuntimeException e) {
        // not a failure the protocol expects; clean up as for any failure before the commit, and report it
        recoverBeforeCommit();
        report("unexpected error: " + e);
        return false;
      }
      try {
        files.move(staged, target, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException | RuntimeException e) {
        String reason = "cannot move " + staged + " to " + target + ": " + detail(e);
        deleteTemporary(staged);
        if (setAside) {
          restore();
        }
        report(reason);
        return false;
      }
      finish();
      return true;
    }

    /** After a failure before the commit: {@code T} deleted, {@code B} deleted only while it is the empty placeholder. */
    private void recoverBeforeCommit() {
      if (staged != null) {
        deleteTemporary(staged);
      }
      if (placeholder == null) {
        return;
      }
      try {
        switch (placeholderState()) {
          case EMPTY -> deleteTemporary(placeholder);
          case CHANGED -> warn(placeholder + " is no longer the empty placeholder; it is left in place");
          case KEY_UNKNOWN -> warn("cannot check the temporary file " + placeholder
              + ": its file key could not be read; it is left in place");
        }
      } catch (IOException | RuntimeException e) {
        warn("cannot check the temporary file " + placeholder + ": " + detail(e) + "; it is left in place");
      }
    }

    /** Step 1: the name check, and no directory or other non-file at the target. */
    private void checkTarget() throws Refused {
      String problem = checkName(out, name);
      if (problem != null) {
        throw new Refused(problem);
      }
      BasicFileAttributes a = attributesOrNull(target);
      if (a != null && a.isDirectory()) {
        throw new Refused(target + " is a directory");
      }
      if (a != null && !a.isRegularFile() && !a.isSymbolicLink()) {
        throw new Refused(target + " is not a regular file");
      }
    }

    /** Step 2: an earlier spelling of the key, written by this run, must still be the run's to set aside. */
    private void checkEarlierSpelling() throws Refused {
      earlier = entries.get(key);
      if (earlier == null || earlier.aside() != null || earlier.spelling().equals(name)) {
        return;
      }
      String problem = checkName(out, earlier.spelling());
      if (problem != null) {
        throw new Refused(problem);
      }
      Path q = out.resolve(earlier.spelling());
      BasicFileAttributes a = attributesOrNull(q);
      if (a == null) {
        return;
      }
      boolean owned;
      try {
        owned = owned(q, earlier, a);
      } catch (IOException e) {
        throw new Refused("cannot read " + q + ": " + detail(e));
      }
      if (!owned) {
        throw new Refused(q + " was changed after this run wrote it");
      }
      spelling = q;
    }

    /** Step 3: the bytes in a new temporary file, written through the channel that created it. */
    private void stage() throws Refused {
      WritableByteChannel channel = createTemporary(false);
      try {
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        while (buffer.hasRemaining()) {
          channel.write(buffer);
        }
      } catch (IOException e) {
        closeQuietly(channel);
        throw new Refused("cannot write " + staged + ": " + detail(e));
      } catch (RuntimeException e) {
        closeQuietly(channel);
        throw e;
      }
      try {
        channel.close();
      } catch (IOException e) {
        throw new Refused("cannot close " + staged + ": " + detail(e));
      }
    }

    /** Step 4: the owned earlier spelling moved onto a new placeholder. */
    private void setAside() throws Refused {
      WritableByteChannel channel = createTemporary(true);
      // the key is read while the placeholder is open, so a failed close still leaves a placeholder recovery knows
      try {
        placeholderKey = files.readAttributes(placeholder).fileKey();
        placeholderKeyKnown = true;
      } catch (IOException e) {
        closeQuietly(channel);
        throw new Refused("cannot read the attributes of " + placeholder + ": " + detail(e));
      } catch (RuntimeException e) {
        closeQuietly(channel);
        throw e;
      }
      try {
        channel.close();
      } catch (IOException e) {
        throw new Refused("cannot close " + placeholder + ": " + detail(e));
      }
      boolean owned;
      try {
        owned = owned(spelling, earlier, files.readAttributes(spelling));
      } catch (NoSuchFileException e) {
        owned = false;
      } catch (IOException e) {
        throw new Refused("cannot read " + spelling + ": " + detail(e));
      }
      if (!owned) {
        throw new Refused(spelling + " was changed after this run wrote it");
      }
      PlaceholderState state;
      try {
        state = placeholderState();
      } catch (IOException e) {
        throw new Refused("cannot read the attributes of " + placeholder + ": " + detail(e));
      }
      if (state != PlaceholderState.EMPTY) {
        throw new Refused(placeholder + " is no longer the placeholder this run created");
      }
      try {
        files.move(spelling, placeholder, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException e) {
        throw new Refused("cannot move " + spelling + " to " + placeholder + ": " + detail(e));
      }
      setAside = true;
    }

    /** After a failed commit: the earlier spelling back under its name, never replacing a file that appeared there. */
    private void restore() {
      try {
        files.move(placeholder, spelling);
      } catch (IOException | RuntimeException e) {
        later.add(argument + ": error: the earlier image " + earlier.spelling() + " is kept in " + placeholder
            + ": cannot move " + placeholder + " to " + spelling + ": " + detail(e));
        entries.put(key, new Entry(earlier.spelling(), earlier.argument(), earlier.source(), earlier.sha256(),
            earlier.fileKey(), placeholder));
      }
    }

    /** Steps 5 (after the move) and 6: the file key, the placeholder, the entry and the replacement warning. */
    private void finish() {
      Object fileKey = null;
      try {
        fileKey = files.readAttributes(target).fileKey();
      } catch (IOException | RuntimeException e) {
        warn("cannot read the file key of " + target + ": " + detail(e));
      }
      if (setAside) {
        try {
          if (owned(placeholder, earlier, files.readAttributes(placeholder))) {
            deleteTemporary(placeholder);
          } else {
            warn(placeholder + " changed while this run held it; it is left in place");
          }
        } catch (IOException | RuntimeException e) {
          warn("cannot check the temporary file " + placeholder + ": " + detail(e) + "; it is left in place");
        }
      }
      entries.put(key, new Entry(name, argument, source, sha256(bytes), fileKey, null));
      if (earlier != null && !sameSource(earlier.source(), source)) {
        warn(earlier.spelling().equals(name)
            ? name + " replaces the image of the same name from " + earlier.argument()
            : name + " replaces " + earlier.spelling() + " from " + earlier.argument()
                + "; the names differ only in case or Unicode normalisation");
      }
      later.forEach(err::println);
    }

    /**
     * A new temporary file in the folder, under up to {@link #TEMPORARY_ATTEMPTS} random names, recorded as {@code T}
     * or {@code B} as soon as it exists, so that recovery knows it whatever fails next. Returns its open channel.
     */
    private WritableByteChannel createTemporary(boolean isPlaceholder) throws Refused {
      for (int i = 0; i < TEMPORARY_ATTEMPTS; i++) {
        String n = TEMPORARY_PREFIX + String.format(Locale.ROOT, "%016x", random.nextLong()) + TEMPORARY_SUFFIX;
        String problem = checkName(out, n);
        if (problem != null) {
          throw new Refused(problem);
        }
        Path candidate = out.resolve(n);
        WritableByteChannel channel;
        try {
          channel = files.createNew(candidate);
        } catch (FileAlreadyExistsException e) {
          continue;
        } catch (IOException e) {
          throw new Refused("cannot create " + candidate + ": " + detail(e));
        }
        if (isPlaceholder) {
          placeholder = candidate;
        } else {
          staged = candidate;
        }
        return channel;
      }
      throw new Refused("cannot create a temporary file in " + out + ": " + TEMPORARY_ATTEMPTS
          + " random names were all taken");
    }

    /**
     * Whether the placeholder is still the empty file this run created: a regular file of size 0 with the recorded
     * file key where the platform gives one ({@code KEY_UNKNOWN} when it gives one but none was recorded).
     */
    private PlaceholderState placeholderState() throws IOException {
      BasicFileAttributes a = files.readAttributes(placeholder);
      if (!a.isRegularFile() || a.size() != 0) {
        return PlaceholderState.CHANGED;
      }
      Object k = a.fileKey();
      if (k == null) {
        return PlaceholderState.EMPTY;
      }
      if (!placeholderKeyKnown) {
        return PlaceholderState.KEY_UNKNOWN;
      }
      return k.equals(placeholderKey) ? PlaceholderState.EMPTY : PlaceholderState.CHANGED;
    }

    private void deleteTemporary(Path path) {
      try {
        files.delete(path);
      } catch (IOException | RuntimeException e) {
        warn("cannot remove the temporary file " + path + ": " + detail(e));
      }
    }

    /** The path's attributes, or null when nothing is there; another I/O error is a write error. */
    private BasicFileAttributes attributesOrNull(Path path) throws Refused {
      try {
        return files.readAttributes(path);
      } catch (NoSuchFileException e) {
        return null;
      } catch (IOException e) {
        throw new Refused("cannot read the attributes of " + path + ": " + detail(e));
      }
    }

    /** Whether the path is a regular file with the entry's SHA-256 and, where both are known, its file key. */
    private boolean owned(Path path, Entry entry, BasicFileAttributes a) throws IOException {
      if (!a.isRegularFile()) {
        return false;
      }
      Object k = a.fileKey();
      if (entry.fileKey() != null && k != null && !entry.fileKey().equals(k)) {
        return false;
      }
      MessageDigest d = digest();
      try (InputStream in = files.openForReading(path)) {
        byte[] buffer = new byte[8192];
        for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
          d.update(buffer, 0, n);
        }
      }
      return Arrays.equals(d.digest(), entry.sha256());
    }

    private void warn(String message) {
      later.add(argument + ": warning: " + message);
    }

    private void report(String reason) {
      err.println(argument + ": error: cannot write " + name + ": " + reason);
      later.forEach(err::println);
    }
  }
}
