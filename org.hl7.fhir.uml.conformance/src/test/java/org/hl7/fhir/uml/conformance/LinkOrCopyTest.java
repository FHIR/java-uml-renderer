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

package org.hl7.fhir.uml.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Decision 1397: the corpus suites copy official files where the file system refuses symbolic links (Windows). */
class LinkOrCopyTest {

  @TempDir Path tmp;

  @Test
  void aRefusedLinkFallsBackToACopy() throws Exception {
    Path target = tmp.resolve("oracle.json");
    Files.writeString(target, "{\"status\": \"ok\"}");
    Path link = tmp.resolve("copy.json");
    SequenceSuite.linkOrCopy(link, target, (l, t) -> {
      throw new FileSystemException(l.toString(), null, "A required privilege is not held by the client");
    });
    assertFalse(Files.isSymbolicLink(link));
    assertEquals(Files.readString(target), Files.readString(link));
    Path other = tmp.resolve("other.json");
    SequenceSuite.linkOrCopy(other, target, (l, t) -> {
      throw new UnsupportedOperationException("no links here");
    });
    assertTrue(Files.isRegularFile(other));
  }

  @Test
  void anExistingFileIsStillAnError() throws Exception {
    Path target = tmp.resolve("a.svg");
    Files.writeString(target, "<svg/>");
    Path link = tmp.resolve("b.svg");
    Files.writeString(link, "old");
    assertThrows(FileAlreadyExistsException.class, () -> SequenceSuite.linkOrCopy(link, target));
  }
}
