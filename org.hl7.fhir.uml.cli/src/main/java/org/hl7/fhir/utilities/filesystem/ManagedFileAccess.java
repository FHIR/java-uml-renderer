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
package org.hl7.fhir.utilities.filesystem;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Stand-in for {@code org.hl7.fhir.utilities.filesystem.ManagedFileAccess} of {@code org.hl7.fhir.core}, the gate the
 * FHIR core library and the IG publisher send local file access through (decision 1438). Same package, same public
 * types and signatures (as of {@code org.hl7.fhir.core} commit {@code f6d3c3062c}), so every file this repository's
 * code touches already goes through the gate, and on integration this class and {@link CSFile} are deleted in favour
 * of the real ones with no change to their callers.
 *
 * <p>Written here from the public API, not copied, and behaving as the real class does through that API:
 * {@link FileAccessPolicy#DIRECT} (the default) opens the path, {@link FileAccessPolicy#PROHIBITED} refuses every
 * call with an {@link IOException}, and {@link FileAccessPolicy#MANAGED} calls the host's {@link IFileAccessor}. The
 * real class has no public way to set that accessor or its list of allowed paths, so here, as there, the list is
 * always empty and {@code MANAGED} fails with a {@link NullPointerException} on the missing accessor. As in the real
 * class, {@link #inStream(File)} and {@link #outStream(File)} do not check the policy: they open a file obtained
 * through this class earlier.
 *
 * <p>The rendering library itself ({@code org.hl7.fhir.uml.core}) never touches a file and does not use this class;
 * only the command line does.
 */
public class ManagedFileAccess {

  /** A host's own file access, used under {@link FileAccessPolicy#MANAGED}. */
  public interface IFileAccessor {
    File file(String pathname) throws IOException;

    FileInputStream inStream(String pathname);

    FileOutputStream outStream(String pathname);

    CSFile csfile(String pathname);

    File[] listFiles(File file) throws IOException;
  }

  /** How file access is controlled. */
  public enum FileAccessPolicy {
    /** Direct access to the local file system. */
    DIRECT,
    /** Access only through the host's {@link IFileAccessor}. */
    MANAGED,
    /** No file access at all. */
    PROHIBITED,
  }

  private static FileAccessPolicy accessPolicy = FileAccessPolicy.DIRECT;
  private static IFileAccessor accessor; // no public setter, as in the real class

  public static FileAccessPolicy getAccessPolicy() {
    return accessPolicy;
  }

  public static void setAccessPolicy(FileAccessPolicy accessPolicy) {
    ManagedFileAccess.accessPolicy = accessPolicy;
  }

  private static IOException prohibited() {
    return new IOException("Access to files is not allowed by local security policy");
  }

  private static IOException internalError() {
    return new IOException("Internal Error");
  }

  private static String join(String path, String filepath) {
    return new File(path, filepath).getPath();
  }

  /** A file, if the policy allows it. */
  public static File file(String pathname) throws IOException {
    switch (accessPolicy) {
      case DIRECT:
        return new File(pathname);
      case MANAGED:
        return accessor.file(pathname);
      case PROHIBITED:
        throw prohibited();
      default:
        throw internalError();
    }
  }

  /** A file in a folder, if the policy allows it. */
  public static File file(String path, String filepath) throws IOException {
    switch (accessPolicy) {
      case DIRECT:
        return new File(path, filepath);
      case MANAGED:
        return accessor.file(join(path, filepath));
      case PROHIBITED:
        throw prohibited();
      default:
        throw internalError();
    }
  }

  /** A file in a folder, if the policy allows it. */
  public static File file(File root, String filepath) throws IOException {
    return file(root.getAbsolutePath(), filepath);
  }

  /** A case-checked file in a folder, if the policy allows it. */
  public static File csfile(String path, String filepath) throws IOException {
    switch (accessPolicy) {
      case DIRECT:
        return new CSFile(path, filepath);
      case MANAGED:
        return accessor.csfile(join(path, filepath));
      case PROHIBITED:
        throw prohibited();
      default:
        throw internalError();
    }
  }

  /** A case-checked file in a folder, if the policy allows it. */
  public static File csfile(File root, String filepath) throws IOException {
    return csfile(root.getAbsolutePath(), filepath);
  }

  /** A case-checked file, if the policy allows it. */
  public static CSFile csfile(String pathname) throws IOException {
    switch (accessPolicy) {
      case DIRECT:
        return new CSFile(pathname);
      case MANAGED:
        return accessor.csfile(pathname);
      case PROHIBITED:
        throw prohibited();
      default:
        throw internalError();
    }
  }

  /** A stream reading the file, if the policy allows it. */
  public static FileInputStream inStream(String pathname) throws IOException {
    switch (accessPolicy) {
      case DIRECT:
        return new FileInputStream(pathname);
      case MANAGED:
        return accessor.inStream(pathname);
      case PROHIBITED:
        throw prohibited();
      default:
        throw internalError();
    }
  }

  /** A stream reading a file obtained through this class earlier; no policy check, as in the real class. */
  public static FileInputStream inStream(File file) throws FileNotFoundException {
    return new FileInputStream(file);
  }

  /** A stream writing the file, if the policy allows it. */
  public static FileOutputStream outStream(String pathname) throws IOException {
    switch (accessPolicy) {
      case DIRECT:
        return new FileOutputStream(pathname);
      case MANAGED:
        return accessor.outStream(pathname);
      case PROHIBITED:
        throw prohibited();
      default:
        throw internalError();
    }
  }

  /** A stream writing a file obtained through this class earlier; no policy check, as in the real class. */
  public static FileOutputStream outStream(File file) throws FileNotFoundException {
    return new FileOutputStream(file);
  }

  /** The file of a path, if the policy allows it. */
  public static File fromPath(Path path) throws IOException {
    switch (accessPolicy) {
      case DIRECT:
        return path.toFile();
      case MANAGED:
        return accessor.file(path.toString());
      case PROHIBITED:
        throw prohibited();
      default:
        throw internalError();
    }
  }

  /** The files in a folder, if the policy allows it. */
  public static File[] listFiles(File f) throws IOException {
    switch (accessPolicy) {
      case DIRECT:
        return f.listFiles();
      case MANAGED:
        return accessor.listFiles(f);
      case PROHIBITED:
        throw prohibited();
      default:
        throw internalError();
    }
  }
}
