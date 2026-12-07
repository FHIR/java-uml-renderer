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
import java.nio.file.Path;
import org.hl7.fhir.utilities.filesystem.ManagedFileAccess;

/**
 * The one gate between the command line and the file system (decision 1438): every path is passed through
 * {@link ManagedFileAccess} before any {@link java.nio.file.Files} call or {@link Path#toRealPath} uses it, so the
 * host's file access policy can refuse it. {@code ManagedFilesTest} checks that every such call takes its path from
 * this gate on the same line.
 */
final class ManagedPaths {

  private ManagedPaths() {
  }

  /**
   * The path to use for a file system call, as the file access policy returns it for the absolute, normalized path
   * (so a policy that compares path prefixes sees no {@code ..} and no relative path). Throws if the policy refuses,
   * and turns a policy failure that is not an {@link IOException} (the real class's {@code MANAGED} policy without an
   * accessor throws a {@link NullPointerException}) into one, so every caller reports it as an IO error.
   */
  static Path gate(Path path) throws IOException {
    try {
      return ManagedFileAccess.fromPath(path.toAbsolutePath().normalize()).toPath();
    } catch (RuntimeException e) {
      throw new IOException("Access to files failed under the " + ManagedFileAccess.getAccessPolicy()
          + " file access policy (" + e.getClass().getSimpleName() + ")", e);
    }
  }
}
