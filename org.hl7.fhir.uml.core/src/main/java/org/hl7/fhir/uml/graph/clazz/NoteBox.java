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
import org.hl7.fhir.uml.graph.NoteShape;
import org.hl7.fhir.uml.layout.Box;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.Guillemets;
import org.hl7.fhir.uml.text.LayoutOptions;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * A note (class.md section 6, graph-layout.md section 12): a folded-corner outline 21 wider and 10 taller than its
 * text, with a pointer notch towards the element it is attached to.
 */
public final class NoteBox {

  /** The two characters backslash and n that stand for a line break in a note line. */
  private static final java.util.regex.Pattern LITERAL_NEWLINE = Regex.compile("\\\\n");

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
    // the reference drops the indentation of every line of a note block (spec/openiconic.md, TXT-14-icon-furniture/c)
    // a blank line of the note is a line of its own holding one no-break space (class.md 15.6)
    String raw = lines.stream().map(String::stripLeading).flatMap(l -> java.util.Arrays.stream(Regex.split(LITERAL_NEWLINE, l, -1)))
        .map(l -> l.isBlank() ? "\u00A0" : l)
        .collect(java.util.stream.Collectors.joining("\n"));
    this.text = TextBlockLayout.layout(CreoleParser.parse(Guillemets.apply(raw)), m, LayoutOptions.of(look.noteFont(), Align.LEFT));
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

  private static PathData fold(Box b) {
    return NoteShape.fold(b);
  }

  private static PathData outline(Box b, Box t) {
    return NoteShape.outline(b, t);
  }
}
