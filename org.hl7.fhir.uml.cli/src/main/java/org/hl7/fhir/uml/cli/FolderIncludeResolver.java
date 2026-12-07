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
import java.nio.file.Files;
import java.nio.file.Path;
import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.source.SourceText;

/**
 * Resolves includes against the file system, relative to the including file and confined to one root folder (symbolic
 * links are followed before the check). A target outside the folder by its name alone is refused before the file
 * system is asked anything. Every path goes through the file access policy first ({@link ManagedPaths}, decision
 * 1438); a path the policy refuses is reported as refused. This is the caller's policy; the library itself never
 * opens a file.
 */
final class FolderIncludeResolver implements IncludeResolver {

  private static final String OUTSIDE = "the file is outside the folder of the diagram";

  private final Path root;

  FolderIncludeResolver(Path root) {
    this.root = root.toAbsolutePath().normalize();
  }

  @Override
  public Result resolve(String includingFile, String target) {
    try {
      Path from = root.resolve(includingFile).normalize();
      Path dir = from.getParent() == null ? root : from.getParent();
      Path p = (Path.of(target).isAbsolute() ? Path.of(target) : dir.resolve(target)).normalize();
      // refused before any probe, so a target such as a network share is never looked up
      if (!p.startsWith(root)) {
        return Result.refused(OUTSIDE);
      }
      Path realRoot = gate(root).toRealPath();
      if (!Files.isRegularFile(gate(p))) {
        return Result.notFound();
      }
      Path real = gate(p).toRealPath();
      if (!real.startsWith(realRoot)) {
        return Result.refused(OUTSIDE);
      }
      return Result.found(realRoot.relativize(real).toString().replace('\\', '/'),
          SourceText.decode(Files.readAllBytes(gate(real))));
    } catch (PolicyRefusal e) {
      return Result.refused(e.getMessage());
    } catch (IOException | RuntimeException e) {
      return Result.notFound();
    }
  }

  /** The path as the file access policy returns it; a refusal is reported to the author, not as "not found". */
  private static Path gate(Path path) throws PolicyRefusal {
    try {
      return ManagedPaths.gate(path);
    } catch (IOException e) {
      throw new PolicyRefusal(e.getMessage());
    }
  }

  private static final class PolicyRefusal extends Exception {
    private static final long serialVersionUID = 1L;

    PolicyRefusal(String message) {
      super(message, null, false, false);
    }
  }
}
