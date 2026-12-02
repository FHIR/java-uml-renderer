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
package org.hl7.fhir.uml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.hl7.fhir.uml.source.SourceText;

/**
 * A test-only {@link IncludeResolver} over a directory, the way the publisher confines includes to its image-source
 * folders: a path is resolved against the including file's folder and must stay inside the root. File names are
 * root-relative with forward slashes.
 */
final class DirectoryResolver implements IncludeResolver {

  private final Path root;

  DirectoryResolver(Path root) {
    this.root = root.toAbsolutePath().normalize();
  }

  @Override
  public Result resolve(String includingFile, String target) {
    try {
      Path from = root.resolve(includingFile).normalize();
      Path dir = from.getParent() == null ? root : from.getParent();
      Path p = (Path.of(target).isAbsolute() ? Path.of(target) : dir.resolve(target)).normalize();
      if (!Files.exists(p)) {
        return Result.notFound();
      }
      Path real = p.toRealPath();
      if (!real.startsWith(root.toRealPath())) {
        return Result.refused("the file is not inside the image source folders");
      }
      if (!Files.isRegularFile(real)) {
        return Result.notFound();
      }
      String name = root.toRealPath().relativize(real).toString().replace('\\', '/');
      return Result.found(name, SourceText.decode(Files.readAllBytes(real)));
    } catch (IOException | RuntimeException e) {
      return Result.notFound();
    }
  }
}
