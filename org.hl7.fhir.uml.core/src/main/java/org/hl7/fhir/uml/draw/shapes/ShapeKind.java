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
package org.hl7.fhir.uml.draw.shapes;

/** The element shapes of description diagrams (spec description.md section 4). */
public enum ShapeKind {
  /** {@code agent} and {@code rectangle}: a plain rounded rectangle. */
  RECTANGLE,
  /** {@code card}: a thin rectangle. */
  CARD,
  /** {@code storage}: a rectangle with half-circle ends. */
  STORAGE,
  /** {@code file}: a page with a folded corner. */
  FILE,
  /** {@code artifact}: a rectangle with a page icon. */
  ARTIFACT,
  /** {@code database}: a cylinder. */
  DATABASE,
  /** {@code queue}: a horizontal tube. */
  QUEUE,
  /** {@code stack}: a rectangle with two side brackets. */
  STACK,
  /** {@code collections}: two overlaid rectangles. */
  COLLECTIONS,
  /** {@code folder}: a tabbed folder. */
  FOLDER,
  /** {@code node}: a 3-D box. */
  NODE,
  /** {@code frame}: a rectangle with a corner tab. */
  FRAME,
  /** {@code component}: a rectangle with a plug (see {@link ShapeStyle.ComponentStyle}). */
  COMPONENT,
  /** {@code action}: a pentagon. */
  ACTION,
  /** {@code process}: a notched pentagon. */
  PROCESS,
  /** {@code person}: a head over a rounded body. */
  PERSON,
  /** {@code cloud}: an irregular cloud outline (approximate, see decision 0801). */
  CLOUD,
  /** {@code usecase} and {@code (x)}: an ellipse around the label. */
  USECASE,
  /** {@code actor} and {@code :x:}: a figure with the label below (see {@link ShapeStyle.ActorStyle}). */
  ACTOR,
  /** {@code interface}, {@code circle}, {@code ()} and an undeclared name: a 16 x 16 circle, label below. */
  INTERFACE,
  /** {@code boundary}. */
  BOUNDARY,
  /** {@code control}. */
  CONTROL,
  /** {@code entity}. */
  ENTITY,
  /** {@code hexagon} and {@code label}: the oracle draws no outline, only the text. */
  LABEL
}
