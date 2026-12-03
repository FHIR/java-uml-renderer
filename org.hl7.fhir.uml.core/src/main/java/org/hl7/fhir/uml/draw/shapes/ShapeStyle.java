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

import java.util.Objects;

import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Stroke;

/**
 * What the style stage decides about one shape (colours, corner radius, the component and actor styles).
 *
 * @param fill       the body fill
 * @param line       the outline (colour, width, dash)
 * @param rx         the corner radius of rounded rectangles ({@code roundCorner} / 2; the oracle's default is 2.5)
 * @param component  how a {@link ShapeKind#COMPONENT} looks
 * @param actor      how a {@link ShapeKind#ACTOR} looks
 * @param business   the business variant ({@code actor/}): a bar across the head
 * @param stereotyped the label block holds stereotype lines: the shape is 2 wider and the text 1 further right
 */
public record ShapeStyle(Paint fill, Stroke line, double rx, ComponentStyle component, ActorStyle actor,
    boolean business, boolean stereotyped) {

  /** The three looks of a component ({@code skinparam componentStyle}). */
  public enum ComponentStyle {
    UML2, UML1, RECTANGLE
  }

  /** The three looks of an actor ({@code skinparam actorStyle}). */
  public enum ActorStyle {
    STICK, AWESOME, HOLLOW
  }

  public ShapeStyle {
    Objects.requireNonNull(fill, "fill");
    Objects.requireNonNull(line, "line");
    Objects.requireNonNull(component, "component");
    Objects.requireNonNull(actor, "actor");
  }

  /** The oracle's defaults: fill {@code #F1F1F1}, outline {@code #181818} 0.5 wide, corners 2.5, UML2 and stick. */
  public static ShapeStyle defaults() {
    return new ShapeStyle(Paint.of("#F1F1F1"), Stroke.of(Paint.of("#181818"), 0.5), 2.5, ComponentStyle.UML2,
        ActorStyle.STICK, false, false);
  }

  public ShapeStyle withFill(Paint newFill) {
    return new ShapeStyle(newFill, line, rx, component, actor, business, stereotyped);
  }

  public ShapeStyle withLine(Stroke newLine) {
    return new ShapeStyle(fill, newLine, rx, component, actor, business, stereotyped);
  }

  public ShapeStyle withRx(double newRx) {
    return new ShapeStyle(fill, line, newRx, component, actor, business, stereotyped);
  }

  public ShapeStyle withComponent(ComponentStyle style) {
    return new ShapeStyle(fill, line, rx, style, actor, business, stereotyped);
  }

  public ShapeStyle withActor(ActorStyle style) {
    return new ShapeStyle(fill, line, rx, component, style, business, stereotyped);
  }

  public ShapeStyle withBusiness(boolean b) {
    return new ShapeStyle(fill, line, rx, component, actor, b, stereotyped);
  }

  public ShapeStyle withStereotyped(boolean s) {
    return new ShapeStyle(fill, line, rx, component, actor, business, s);
  }
}
