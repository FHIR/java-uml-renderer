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

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.layout.Box;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.LayoutOptions;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * A note (class.md section 6, graph-layout.md section 12): a folded-corner outline 21 wider and 10 taller than its
 * text, with a pointer notch towards the element it is attached to.
 */
public final class NoteBox {

  private static final double FOLD = 10;

  private final String colour;
  private final String linkRaw;
  private final ClassLook look;
  private final TextMeasurer m;
  private final TextLayout text;
  /** The box width. */
  public final double width;
  /** The box height. */
  public final double height;

  NoteBox(Note note, ClassLook look, TextMeasurer m) {
    this(note.lines(), note.colour(), note.link() == null ? null : note.link().raw(), look, m);
  }

  /** A note of the given text lines, inline colour (or empty) and {@code [[url]]} text (or null). */
  public NoteBox(List<String> lines, String colour, String linkRaw, ClassLook look, TextMeasurer m) {
    this.colour = colour;
    this.linkRaw = linkRaw;
    this.look = look;
    this.m = m;
    String raw = String.join("\n", lines);
    this.text = TextBlockLayout.layout(CreoleParser.parse(raw), m, LayoutOptions.of(look.noteFont(), Align.LEFT));
    this.width = text.width() + 21;
    this.height = text.height() + 10;
  }

  /** The note at {@code b} with a pointer to {@code target} (or none), in its marked group. */
  public Group draw(Box b, Box target, Markers markers) {
    List<Element> out = new ArrayList<>();
    Paint fill = look.noteFill(colour);
    Stroke st = look.noteStroke();
    out.add(new PathShape(outline(b, target), fill, st));
    out.add(new PathShape(fold(b), fill, st));
    out.addAll(TextDrawing.draw(text, b.x() + 6, b.y() + 5, look.noteFontColour(), m));
    List<Element> children = out;
    if (linkRaw != null) {
      EntityBox.LinkSpec ls = EntityBox.LinkSpec.parse(linkRaw);
      if (ls != null) {
        children = List.of(new Anchor(ls.url(), ls.tooltip(), "_top", out));
      }
    }
    return new Group(markers, null, children);
  }

  /** The note with a pointer to {@code target} but without a group (a note on a member, corpus cancer-common). */
  public List<Element> drawLoose(Box b, Box target) {
    List<Element> out = new ArrayList<>();
    Paint fill = look.noteFill(colour);
    Stroke st = look.noteStroke();
    out.add(new PathShape(outline(b, target), fill, st));
    out.add(new PathShape(fold(b), fill, st));
    out.addAll(TextDrawing.draw(text, b.x() + 6, b.y() + 5, look.noteFontColour(), m));
    return out;
  }

  /** The note without a pointer and without a group (a note on a link). */
  public List<Element> drawPlain(Box b) {
    List<Element> out = new ArrayList<>();
    Paint fill = look.noteFill(colour);
    Stroke st = look.noteStroke();
    out.add(new PathShape(outline(b, null), fill, st));
    out.add(new PathShape(fold(b), fill, st));
    out.addAll(TextDrawing.draw(text, b.x() + 6, b.y() + 5, look.noteFontColour(), m));
    return out;
  }

  private static double clamp(double v, double lo, double hi) {
    return Math.max(lo, Math.min(hi, v));
  }

  private static PathData fold(Box b) {
    double r = b.right();
    PathData d = new PathData();
    d.moveTo(r - FOLD, b.y()).lineTo(r - FOLD, b.y() + FOLD).lineTo(r, b.y() + FOLD).lineTo(r - FOLD, b.y());
    return d;
  }

  private static PathData outline(Box b, Box t) {
    double x = b.x();
    double y = b.y();
    double r = b.right();
    double btm = b.bottom();
    char side = 0;
    double tipX = 0;
    double tipY = 0;
    double at = 0;
    if (t != null) {
      if (t.x() >= r - 1) {
        side = 'R';
        at = clamp(t.centerY(), y + FOLD + 4, btm - 4);
        tipX = t.x();
        tipY = clamp(at, t.y(), t.bottom());
      } else if (t.right() <= x + 1) {
        side = 'L';
        at = clamp(t.centerY(), y + 4, btm - 4);
        tipX = t.right();
        tipY = clamp(at, t.y(), t.bottom());
      } else if (t.y() >= btm - 1) {
        side = 'B';
        at = clamp(t.centerX(), x + 4, r - 4);
        tipY = t.y();
        tipX = clamp(at, t.x(), t.right());
      } else if (t.bottom() <= y + 1) {
        side = 'T';
        at = clamp(t.centerX(), x + 4, r - FOLD - 4);
        tipY = t.bottom();
        tipX = clamp(at, t.x(), t.right());
      }
    }
    PathData d = new PathData();
    d.moveTo(x, y);
    if (side == 'L') {
      d.lineTo(x, at - 4).lineTo(tipX, tipY).lineTo(x, at + 4);
    }
    d.lineTo(x, btm);
    if (side == 'B') {
      d.lineTo(at - 4, btm).lineTo(tipX, tipY).lineTo(at + 4, btm);
    }
    d.lineTo(r, btm);
    if (side == 'R') {
      d.lineTo(r, at + 4).lineTo(tipX, tipY).lineTo(r, at - 4);
    }
    d.lineTo(r, y + FOLD).lineTo(r - FOLD, y);
    if (side == 'T') {
      d.lineTo(at + 4, y).lineTo(tipX, tipY).lineTo(at - 4, y);
    }
    d.lineTo(x, y);
    return d;
  }
}
