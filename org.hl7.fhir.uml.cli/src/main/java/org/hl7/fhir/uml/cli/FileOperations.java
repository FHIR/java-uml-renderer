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
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;

/**
 * The file operations the command line's image writer performs (docs/spec/image-names.md 8.4, test seam). The
 * default, {@link #SYSTEM}, calls {@link Files}; tests wrap it to fail a chosen call, or to change a file at a chosen
 * call, so every failure path of the staged write is deterministic on every host.
 */
interface FileOperations {

  /** Creates an empty file that must not exist yet ({@code CREATE_NEW}), with the default mode. */
  void createNew(Path path) throws IOException;

  /** Writes the bytes to an existing file, replacing its content, without following a link. */
  void write(Path path, byte[] bytes) throws IOException;

  /** Moves a file, as {@link Files#move} does with these options. */
  void move(Path source, Path target, CopyOption... options) throws IOException;

  /** Deletes a file. */
  void delete(Path path) throws IOException;

  /** The file's basic attributes, read without following a link. */
  BasicFileAttributes readAttributes(Path path) throws IOException;

  /** Opens the file for reading, without following a link. */
  InputStream openForReading(Path path) throws IOException;

  /** The operations of {@link Files}. */
  FileOperations SYSTEM = new FileOperations() {
    @Override
    public void createNew(Path path) throws IOException {
      Files.newByteChannel(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).close();
    }

    @Override
    public void write(Path path, byte[] bytes) throws IOException {
      Files.write(path, bytes, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING,
          LinkOption.NOFOLLOW_LINKS);
    }

    @Override
    public void move(Path source, Path target, CopyOption... options) throws IOException {
      Files.move(source, target, options);
    }

    @Override
    public void delete(Path path) throws IOException {
      Files.delete(path);
    }

    @Override
    public BasicFileAttributes readAttributes(Path path) throws IOException {
      return Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    }

    @Override
    public InputStream openForReading(Path path) throws IOException {
      return Files.newInputStream(path, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
    }
  };
}
