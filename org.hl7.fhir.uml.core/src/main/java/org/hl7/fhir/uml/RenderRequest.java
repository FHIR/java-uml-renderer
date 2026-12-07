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

import java.time.Clock;
import java.util.Objects;

/**
 * What to render: source text and its name. Immutable; the methods that set a value return a changed copy. The
 * resolver and limits are optional and, when present, replace the renderer's own for this request. Every copy keeps
 * the values it does not set, including {@link #builtInFontMetrics()}.
 */
public final class RenderRequest {

  /** The name used when the caller gives none. */
  public static final String DEFAULT_SOURCE_NAME = "diagram.puml";

  private final String source;
  private final String sourceName;
  private final IncludeResolver includeResolver;
  private final Limits limits;
  private final Clock clock;
  private final boolean builtInFontMetrics;
  private final RenderBudget budget;
  private final IdPrefix idPrefix;

  private RenderRequest(String source, String sourceName, IncludeResolver includeResolver, Limits limits, Clock clock,
      boolean builtInFontMetrics, RenderBudget budget, IdPrefix idPrefix) {
    this.source = source;
    this.sourceName = sourceName;
    this.includeResolver = includeResolver;
    this.limits = limits;
    this.clock = clock;
    this.builtInFontMetrics = builtInFontMetrics;
    this.budget = budget;
    this.idPrefix = idPrefix;
  }

  /** A request for this source text (already decoded; see {@code SourceText.decode} for bytes). */
  public static RenderRequest of(String source) {
    return new RenderRequest(Objects.requireNonNull(source, "source"), DEFAULT_SOURCE_NAME, null, null, null, false, null,
        null);
  }

  /**
   * The source file's name: used in issues, passed to the resolver as the including file, and for the image names
   * ({@code flow.plantuml} gives {@code flow.svg}, {@code flow_001.svg}, ...).
   */
  public RenderRequest sourceName(String name) {
    return new RenderRequest(source, Objects.requireNonNull(name, "name"), includeResolver, limits, clock,
        builtInFontMetrics, budget, idPrefix);
  }

  /** Replaces the renderer's include resolver for this request. */
  public RenderRequest includeResolver(IncludeResolver resolver) {
    return new RenderRequest(source, sourceName, Objects.requireNonNull(resolver, "resolver"), limits, clock,
        builtInFontMetrics, budget, idPrefix);
  }

  /** Replaces the renderer's limits for this request. */
  public RenderRequest limits(Limits newLimits) {
    return new RenderRequest(source, sourceName, includeResolver, Objects.requireNonNull(newLimits, "limits"), clock,
        builtInFontMetrics, budget, idPrefix);
  }

  /**
   * Replaces the renderer's clock for this request: the instant {@code %date()} formats, read once at the start of the
   * render and formatted in UTC (decision 1346). Pass {@link Clock#fixed} for reproducible output.
   */
  public RenderRequest clock(Clock newClock) {
    return new RenderRequest(source, sourceName, includeResolver, limits, Objects.requireNonNull(newClock, "clock"),
        builtInFontMetrics, budget, idPrefix);
  }

  /**
   * Measures this request's text with the bundled font tables instead of the host's fonts (WP-7.4,
   * docs/spec/font-metrics.md), so text measurement no longer depends on the host's installed fonts. With {@code true}
   * every block of the request, including included text, is measured with the built-in tables, whatever text measurer
   * the renderer was built with; with {@code false}, the default, the renderer's own measurer is used. The SVG keeps
   * the font names the diagram asks for: a viewer still draws ordinary text with its own fonts.
   *
   * <p>What this guarantees is host-independent font measurement: every text width, line height, ascent and descent
   * comes from the bundled tables. Byte identity of the whole SVG is not guaranteed; it is verified for the tested
   * configurations: separately launched JVMs of one JDK with other locales, time zones and file encodings, and a
   * {@code java.base}-only JVM, each with a fixed {@link #clock(Clock) clock} and the same include resolver inputs and
   * limits (decisions 1402 and 1405). Other inputs remain the running JDK's own. The preprocessor's {@code %upper} and
   * {@code %lower} and the parsers' letter, digit and whitespace classes use its Unicode tables, so a character that one
   * JDK's Unicode version assigns and another's does not (for example U+10597, cased only from Unicode 14, which JDK 21
   * has and JDK 17 does not) can give different output. A few drawing paths use {@code Math.sin}, {@code cos},
   * {@code tan} and {@code atan2}, which may differ in the last bit between hosts and are not yet audited. The layout
   * budget of the {@link Limits} is wall-clock time, so equal limits can still end one run in a timeout and not another.
   */
  public RenderRequest builtInFontMetrics(boolean enabled) {
    return new RenderRequest(source, sourceName, includeResolver, limits, clock, enabled, budget, idPrefix);
  }

  /**
   * A total time budget this request shares with others (decision 1441), replacing the renderer's: the render stops when
   * it runs out, whatever is left of {@link Limits#layoutBudget()}. See {@link RenderBudget}.
   */
  public RenderRequest budget(RenderBudget newBudget) {
    return new RenderRequest(source, sourceName, includeResolver, limits, clock, builtInFontMetrics,
        Objects.requireNonNull(newBudget, "budget"), idPrefix);
  }

  /**
   * How the ids in this request's images are prefixed (decision 1442), replacing the renderer's setting. The default is
   * {@link IdPrefix#off()}: ids as the reference tool writes them, the same in every image.
   */
  public RenderRequest idPrefix(IdPrefix prefix) {
    return new RenderRequest(source, sourceName, includeResolver, limits, clock, builtInFontMetrics, budget,
        Objects.requireNonNull(prefix, "prefix"));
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

  /** The request's own clock, or null to use the renderer's. */
  public Clock clock() {
    return clock;
  }

  /** The request's own total time budget, or null to use the renderer's (which may be none). */
  public RenderBudget budget() {
    return budget;
  }

  /** The request's own id prefix setting, or null to use the renderer's. */
  public IdPrefix idPrefix() {
    return idPrefix;
  }

  /** True when the request is measured with the built-in font tables ({@link #builtInFontMetrics(boolean)}). */
  public boolean builtInFontMetrics() {
    return builtInFontMetrics;
  }
}
