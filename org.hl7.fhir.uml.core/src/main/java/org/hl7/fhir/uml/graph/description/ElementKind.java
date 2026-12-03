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
package org.hl7.fhir.uml.graph.description;

/**
 * The kind of a description-diagram element (spec description.md section 2.1). The keyword actually written is kept
 * in {@link Element#kindWord()}.
 */
public enum ElementKind {
  AGENT, RECTANGLE, COMPONENT, NODE, CLOUD, FOLDER, FRAME, DATABASE, CARD, STORAGE, ARTIFACT, FILE, COLLECTIONS,
  QUEUE, STACK, ACTOR, USECASE, INTERFACE, CIRCLE, PACKAGE, PERSON, HEXAGON, LABEL, BOUNDARY, CONTROL, ENTITY,
  ACTION, PROCESS, ARCHIMATE,
  /** {@code port}, {@code portin}, {@code portout}: a small square on the border of its container. */
  PORT;

  /** True for the kinds that may be written with a {@code { }} body and then become a cluster (spec section 5.1). */
  public boolean canContain() {
    return switch (this) {
      case RECTANGLE, PACKAGE, NODE, CLOUD, FOLDER, FRAME, DATABASE, CARD, STORAGE, ARTIFACT, FILE, QUEUE, STACK,
          HEXAGON, COMPONENT, ACTION, PROCESS -> true;
      default -> false;
    };
  }
}
