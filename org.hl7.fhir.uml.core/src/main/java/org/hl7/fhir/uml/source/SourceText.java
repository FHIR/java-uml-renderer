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

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Turns raw file content into lines: UTF-8 with or without a byte-order mark, any of CRLF, LF or CR. */
public final class SourceText {

  private SourceText() {
  }

  /**
   * Decodes UTF-8 bytes. A leading byte-order mark is dropped; malformed sequences become U+FFFD rather than an
   * error, so a stray byte never prevents rendering.
   */
  public static String decode(byte[] bytes) {
    int off = 0;
    if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF) {
      off = 3;
    }
    try {
      return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPLACE)
          .onUnmappableCharacter(CodingErrorAction.REPLACE).decode(ByteBuffer.wrap(bytes, off, bytes.length - off))
          .toString();
    } catch (CharacterCodingException e) {
      return new String(bytes, off, bytes.length - off, StandardCharsets.UTF_8);
    }
  }

  /**
   * Splits text at CRLF, LF or CR. A leading U+FEFF is dropped (text that was decoded elsewhere), and a final
   * terminator does not produce an empty last line. An en dash becomes a hyphen-minus.
   */
  public static List<String> lines(String text) {
    // an en dash in the source is a hyphen-minus before anything reads it: `A –> B` is an arrow, names, URLs, notes and
    // titles follow (spec/text-nonlatin.md 5.1); `&#8211;` and `<U+2013>` are decoded later and stay
    text = text.indexOf('\u2013') >= 0 ? text.replace('\u2013', '-') : text;
    List<String> out = new ArrayList<>();
    int n = text.length();
    int start = n > 0 && text.charAt(0) == '﻿' ? 1 : 0;
    int i = start;
    while (i < n) {
      char c = text.charAt(i);
      if (c == '\n' || c == '\r') {
        out.add(text.substring(start, i));
        if (c == '\r' && i + 1 < n && text.charAt(i + 1) == '\n') {
          i++;
        }
        start = i + 1;
      }
      i++;
    }
    if (start < n) {
      out.add(text.substring(start));
    }
    return out;
  }
}
