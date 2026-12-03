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
/**
 * The graph layout engine: a layered (Sugiyama-style) layout of nodes, edges and nested clusters.
 *
 * <p>The package knows nothing about UML. A caller describes a graph with {@link LayoutGraph} (node sizes, edges with
 * rank distances, direction hints, labels and hidden flags, clusters, notes attached to nodes), chooses
 * {@link LayoutOptions} and asks a {@link LayoutEngine} for a {@link LayoutResult}: node boxes, cluster boxes, cubic
 * Bezier edge paths clipped to the node outlines, and label boxes, all in canvas coordinates.
 *
 * <p>The implementation, {@link LayeredLayoutEngine}, follows the published literature only (plan section 6.5):
 * depth-first cycle removal, network-simplex ranking with minimum lengths, barycentric crossing reduction with a
 * transposition pass, Brandes-Köpf-style coordinate assignment, and clusters laid out bottom-up as boxes. Behaviour
 * (gaps, margins, label positions) follows {@code docs/spec/graph-layout.md}. Decision records 0500 and later explain
 * the design and the deviations from the spec.
 *
 * <p>Guarantees: deterministic output for the same input (no dependence on hash iteration order, time or random
 * numbers, as long as the time budget is not exhausted); bounded running time through a cooperative deadline; never
 * throws for any input.
 */
package org.hl7.fhir.uml.layout;
