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
 * What to render: source text and its name. Immutable; the methods that set a value return a changed copy. The
 * resolver and limits are optional and, when present, replace the renderer's own for this request.
 */
public final class RenderRequest {

  /** The name used when the caller gives none. */
  public static final String DEFAULT_SOURCE_NAME = "diagram.puml";

  private final String source;
  private final String sourceName;
  private final IncludeResolver includeResolver;
  private final Limits limits;

  private RenderRequest(String source, String sourceName, IncludeResolver includeResolver, Limits limits) {
    this.source = source;
    this.sourceName = sourceName;
    this.includeResolver = includeResolver;
    this.limits = limits;
  }

  /** A request for this source text (already decoded; see {@code SourceText.decode} for bytes). */
  public static RenderRequest of(String source) {
    return new RenderRequest(Objects.requireNonNull(source, "source"), DEFAULT_SOURCE_NAME, null, null);
  }

  /**
   * The source file's name: used in issues, passed to the resolver as the including file, and for the image names
   * ({@code flow.plantuml} gives {@code flow.svg}, {@code flow_001.svg}, ...).
   */
  public RenderRequest sourceName(String name) {
    return new RenderRequest(source, Objects.requireNonNull(name, "name"), includeResolver, limits);
  }

  /** Replaces the renderer's include resolver for this request. */
  public RenderRequest includeResolver(IncludeResolver resolver) {
    return new RenderRequest(source, sourceName, Objects.requireNonNull(resolver, "resolver"), limits);
  }

  /** Replaces the renderer's limits for this request. */
  public RenderRequest limits(Limits newLimits) {
    return new RenderRequest(source, sourceName, includeResolver, Objects.requireNonNull(newLimits, "limits"));
  }

  public String source() {
    return source;
  }

  public String sourceName() {
    return sourceName;
  }

  /** The request's own resolver, or null to use the renderer's. */
  public IncludeResolver includeResolver() {
    return includeResolver;
  }

  /** The request's own limits, or null to use the renderer's. */
  public Limits limits() {
    return limits;
  }
}
