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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.hl7.fhir.uml.graph.LineCursor;
import org.hl7.fhir.uml.graph.NoteHeader;
import org.hl7.fhir.uml.graph.NoteReader;
import org.hl7.fhir.uml.graph.clazz.ClassParser;
import org.hl7.fhir.uml.graph.description.DescriptionParser;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityParser;
import org.hl7.fhir.uml.sequence.SequenceParser;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.api.Test;

class GraphLineLimits1430Test {
  private static final Limits LIMITS = Limits.defaults();
  private static final String FILE = "lines.puml";
  private static final String ID = "a::".repeat(21_000) + "b";
  private static final String REF = "note top of " + ID + " : x";
  private static final String COLOURS = "note top of A" + " #red".repeat(12_900) + " : x";

  @Test
  void descriptionParsesALongQualifiedName() {
    assertDescription("component " + ID);
  }

  @Test
  void descriptionParsesALongStereotypeSuffixOnABareElement() {
    assertDescription("A" + " <<s>>".repeat(10_700));
  }

  @Test
  void descriptionParsesManyStereotypesBeforeAnAlias() {
    assertDescription("component A" + " <<s>>".repeat(10_700) + " as B");
  }

  @Test
  void descriptionParsesALongNoteTarget() {
    assertDescription("component A", REF);
  }

  @Test
  void classParsesALongNoteTarget() {
    assertClass("class A", REF);
  }

  @Test
  void sharedGraphNotesParseALongNoteTarget() {
    var note = NoteReader.read(REF, line(REF, 2), new LineCursor(List.of()));
    assertNotNull(note);
    assertEquals(ID, note.target());
    assertEquals(List.of("x"), note.text());
  }

  @Test
  void classParsesManyNoteColours() {
    assertClass("class A", COLOURS);
  }

  @Test
  void sharedGraphNotesParseManyNoteColours() {
    var note = NoteReader.read(COLOURS, line(COLOURS, 2), new LineCursor(List.of()));
    assertNotNull(note);
    assertEquals("#red", note.colour());
    assertEquals(List.of("x"), note.text());
  }

  @Test
  void colourAndTargetCanEndAtAnInlineNoteColon() {
    assertClass("class A", "note top of A #red: text");
    var note = NoteReader.read("note top of A #red: text", line("", 2), new LineCursor(List.of()));
    assertNotNull(note);
    assertEquals("#red", note.colour());
    assertEquals(List.of("text"), note.text());
    assertClass("class A", "note top of Unknown:: text");
    assertDescription("component A", "note top of Unknown:: text");
    var trailingPair = NoteReader.read("note top of Unknown:: text", line("", 2), new LineCursor(List.of()));
    assertNotNull(trailingPair);
    assertEquals("Unknown", trailingPair.target());
    assertEquals(List.of(": text"), trailingPair.text());
    var innerPair = NoteReader.read("note top of Unknown::[a]\"b\"", line("", 2), new LineCursor(List.of()));
    assertNotNull(innerPair);
    assertEquals("Unknown", innerPair.target());
    assertEquals(List.of(":[a]\"b\""), innerPair.text());
  }

  @Test
  void aLinkCanCloseLaterWhenItsFirstCloseLeavesAnInvalidSuffix() {
    assertEquals(new NoteHeader.Tail(" [[a]]b]] #red", "text"),
        NoteHeader.tail(" [[a]]b]] #red: text", 0));
  }

  @Test
  void oldActivityParsesALongDottedName() {
    var result = OldActivityParser.parse(lines("(*) --> " + "a.".repeat(32_000) + "b"), FILE, Map.of(), LIMITS);
    assertEquals(List.of(), result.issues());
    assertTrue(result.diagram().isPresent());
  }

  @Test
  void classRejectsAnArrowWithManyStyleRunsAsSyntax() {
    String arrow = "A -" + "[#red]".repeat(10_000) + "> B";
    var result = ClassParser.parse(lines("class A", "class B", arrow + " :"), FILE, Map.of(), LIMITS);
    assertEquals(List.of(Issue.error(FILE, 4, "Syntax Error?")), result.issues());
    assertTrue(result.diagram().isEmpty());
    var facade = UmlRenderer.builder().build()
        .render(RenderRequest.of("@startuml\n" + arrow + "\n@enduml\n").sourceName(FILE));
    assertEquals(List.of(Issue.error(FILE, 2, "Syntax Error?")), facade.issues());
    assertTrue(facade.images().isEmpty());
  }

  @Test
  void sequenceLinkProbeHandlesALongBodyWithoutAnEndpoint() {
    var result = SequenceParser.parse(lines("A " + "-.=".repeat(21_000) + " B"), FILE, Map.of(), LIMITS);
    assertEquals(List.of(Issue.error(FILE, 2, "Syntax Error?")), result.issues());
  }

  private static void assertDescription(String... input) {
    var result = DescriptionParser.parse(lines(input), FILE, Map.of(), LIMITS);
    assertEquals(List.of(), result.issues());
    assertTrue(result.diagram().isPresent());
  }

  private static void assertClass(String... input) {
    var result = ClassParser.parse(lines(input), FILE, Map.of(), LIMITS);
    assertEquals(List.of(), result.issues());
    assertTrue(result.diagram().isPresent());
  }

  private static List<SourceLine> lines(String... input) {
    return IntStream.range(0, input.length).mapToObj(i -> line(input[i], i + 2)).toList();
  }

  private static SourceLine line(String text, int number) {
    assertTrue(text.length() <= 65_536);
    return new SourceLine(text, FILE, number);
  }
}
