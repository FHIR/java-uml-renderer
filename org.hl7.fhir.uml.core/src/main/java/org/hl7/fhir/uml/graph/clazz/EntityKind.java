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
package org.hl7.fhir.uml.graph.clazz;

/** What an entity was declared as. */
public enum EntityKind {
  CLASS, ABSTRACT_CLASS, INTERFACE, ENUM, ANNOTATION, ENTITY, EXCEPTION, METACLASS, STEREOTYPE, STRUCT, PROTOCOL,
  /** {@code diamond} or {@code <>}. */
  DIAMOND,
  /** {@code circle}. */
  CIRCLE,
  /** {@code () name}. */
  LOLLIPOP,
  /** {@code object}, only after the diagram is a class diagram. */
  OBJECT,
  /** {@code map}, only after the diagram is a class diagram. */
  MAP,
  /** A description-diagram element mixed into a class diagram. */
  OTHER,
  /** {@code port}, {@code portin} or {@code portout} inside a {@code component} body (description.md 15.5). */
  PORT
}
