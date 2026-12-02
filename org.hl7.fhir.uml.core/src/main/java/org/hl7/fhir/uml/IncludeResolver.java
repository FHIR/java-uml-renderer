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

import java.util.Objects;

/**
 * Supplied by the caller to say which files a diagram may include. The library never opens a file itself; every
 * {@code !include} goes through here, so the caller decides what is reachable (the publisher confines it to the
 * image-source folders). URLs never reach a resolver: they are refused before it is asked.
 */
@FunctionalInterface
public interface IncludeResolver {

  /**
   * Finds the file a directive names.
   *
   * @param includingFile the name of the file that holds the directive: the diagram's own source name, or the
   *                      {@link Result#name()} of an earlier result
   * @param target        the path exactly as written in the directive, quotes removed; never a URL
   * @return the file, or {@link Result#notFound()} / {@link Result#refused(String)}; must not return null
   */
  Result resolve(String includingFile, String target);

  /** A resolver that finds nothing: every include is reported as not found. */
  static IncludeResolver none() {
    return (from, target) -> Result.notFound();
  }

  /** The answer to one lookup. */
  final class Result {
    private static final Result NOT_FOUND = new Result(null, null, null);

    private final String name;
    private final String text;
    private final String refusal;

    private Result(String name, String text, String refusal) {
      this.name = name;
      this.text = text;
      this.refusal = refusal;
    }

    /**
     * The file was found.
     *
     * @param name a stable identity for the file (a canonical path, say): used to include a file only once, to pass
     *             back as {@code includingFile} for nested includes, and in messages
     * @param text the decoded content
     */
    public static Result found(String name, String text) {
      return new Result(Objects.requireNonNull(name, "name"), Objects.requireNonNull(text, "text"), null);
    }

    /** There is no such file. */
    public static Result notFound() {
      return NOT_FOUND;
    }

    /**
     * The file may not be included. The reason is shown to the author after "Cannot include X: ", for example
     * "the file is outside the image source folders".
     */
    public static Result refused(String reason) {
      return new Result(null, null, Objects.requireNonNull(reason, "reason"));
    }

    public boolean isFound() {
      return text != null;
    }

    public boolean isRefused() {
      return refusal != null;
    }

    /** The file's identity; only for a found result. */
    public String name() {
      return name;
    }

    /** The file's content; only for a found result. */
    public String text() {
      return text;
    }

    /** Why it was refused; only for a refused result. */
    public String refusal() {
      return refusal;
    }
  }
}
