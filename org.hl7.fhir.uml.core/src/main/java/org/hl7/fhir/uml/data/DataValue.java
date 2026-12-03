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
package org.hl7.fhir.uml.data;

import java.util.List;

/** A value of a JSON or YAML document: an object, an array or a scalar. Immutable. */
public sealed interface DataValue {

  /** One member of an object; duplicate keys are kept in source order. */
  record Member(String key, DataValue value) {
  }

  /** An object (JSON) or mapping (YAML). */
  record Obj(List<Member> members) implements DataValue {
    public Obj {
      members = List.copyOf(members);
    }
  }

  /** An array (JSON) or sequence (YAML). */
  record Arr(List<DataValue> items) implements DataValue {
    public Arr {
      items = List.copyOf(items);
    }
  }

  /** What a scalar was written as; YAML reads every scalar as {@link #TEXT}. */
  enum Kind {
    STRING, NUMBER, TRUE, FALSE, NULL, TEXT
  }

  /** A scalar; {@code text} is the decoded string or the number as written. */
  record Scalar(Kind kind, String text) implements DataValue {
  }
}
