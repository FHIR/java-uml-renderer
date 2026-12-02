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
package org.hl7.fhir.uml.draw;

/**
 * Structural markers of a group, compatible with the reference output (see
 * {@code docs/spec/oracle-svg-structure.md}): what kind of object the group is and what it is called.
 * Every field is optional (null). Values are escaped by the writer.
 */
public final class Markers {

  private String cssClass;
  private String qualifiedName;
  private String entityUid;
  private String entity1;
  private String entity2;
  private String linkType;
  private String visibilityModifier;
  private String id;
  private Integer sourceLine;

  /** An empty set of markers. */
  public static Markers none() {
    return new Markers();
  }

  /** Markers with a class, such as {@code entity} or {@code message}. */
  public static Markers of(String cssClass) {
    return new Markers().cssClass(cssClass);
  }

  /** Sets {@code class}. */
  public Markers cssClass(String v) {
    cssClass = v;
    return this;
  }

  /** Sets {@code data-qualified-name}. */
  public Markers qualifiedName(String v) {
    qualifiedName = v;
    return this;
  }

  /** Sets {@code data-entity-uid}. */
  public Markers entityUid(String v) {
    entityUid = v;
    return this;
  }

  /** Sets {@code data-entity-1} and {@code data-entity-2}, the ends of a link or message. */
  public Markers ends(String first, String second) {
    entity1 = first;
    entity2 = second;
    return this;
  }

  /** Sets {@code data-link-type}. */
  public Markers linkType(String v) {
    linkType = v;
    return this;
  }

  /** Sets {@code data-visibility-modifier}. */
  public Markers visibilityModifier(String v) {
    visibilityModifier = v;
    return this;
  }

  /** Sets {@code id} (the writer may prefix it, see {@code SvgOptions}). */
  public Markers id(String v) {
    id = v;
    return this;
  }

  /** Sets {@code data-source-line}. */
  public Markers sourceLine(int v) {
    sourceLine = v;
    return this;
  }

  /** Value of {@code class}, or null. */
  public String cssClass() {
    return cssClass;
  }

  /** Value of {@code data-qualified-name}, or null. */
  public String qualifiedName() {
    return qualifiedName;
  }

  /** Value of {@code data-entity-uid}, or null. */
  public String entityUid() {
    return entityUid;
  }

  /** Value of {@code data-entity-1}, or null. */
  public String entity1() {
    return entity1;
  }

  /** Value of {@code data-entity-2}, or null. */
  public String entity2() {
    return entity2;
  }

  /** Value of {@code data-link-type}, or null. */
  public String linkType() {
    return linkType;
  }

  /** Value of {@code data-visibility-modifier}, or null. */
  public String visibilityModifier() {
    return visibilityModifier;
  }

  /** Value of {@code id}, or null. */
  public String id() {
    return id;
  }

  /** Value of {@code data-source-line}, or null. */
  public Integer sourceLine() {
    return sourceLine;
  }
}
