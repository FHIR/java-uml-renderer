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
package org.hl7.fhir.uml.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.junit.jupiter.api.Test;

class BlockSplitterTest {

  private static BlockSplitter.Result split(String text) {
    return BlockSplitter.split("t.puml", text, Limits.defaults());
  }

  @Test
  void onlyTextAfterTheStartTokenCanBeAName() {
    List<String> starts = List.of("@startuml(id=foo)", "@startuml(foo)", "@startuml (id=bar)",
        "@startuml(id=foo) named", "@startuml(id=x)named2", "@startuml-dash", "@startuml_us",
        "@startuml:colon", "@startuml\"q\"", "@startuml\ttabbed", "@startuml(id=foo) \"quoted name\"");
    String source = String.join("\n@enduml\n", starts) + "\n@enduml";
    assertEquals(Arrays.asList(null, null, "(id=bar)", "named", null, null, null, null, null, "tabbed", "quoted name"),
        split(source).blocks().stream().map(SourceBlock::declaredName).toList());
  }

  @Test
  void linesOfABlockKeepTheirOrigin() {
    BlockSplitter.Result r = split("x\n@startuml\na\n\nb\n@enduml\ny");
    assertEquals(1, r.blocks().size());
    SourceBlock b = r.blocks().get(0);
    assertEquals(2, b.startLine());
    assertEquals(6, b.endLine());
    assertEquals(List.of(new SourceLine("a", "t.puml", 3), new SourceLine("", "t.puml", 4),
        new SourceLine("b", "t.puml", 5)), b.lines());
  }

  @Test
  void anyLineStartingWithAtEndClosesTheBlock() {
    BlockSplitter.Result r = split("@startmindmap\n* a\n@endum\n* b\n@endmindmap");
    assertEquals(1, r.blocks().size());
    assertEquals(3, r.blocks().get(0).endLine());
    assertEquals("mindmap", r.blocks().get(0).kind());
  }

  @Test
  void startInsideAnOpenBlockIsIgnored() {
    BlockSplitter.Result r = split("@startuml a\n@startuml b\nx\n@enduml\n@enduml");
    assertEquals(1, r.blocks().size());
    assertEquals("a", r.blocks().get(0).declaredName());
    assertEquals(4, r.blocks().get(0).endLine());
    assertEquals(List.of(new SourceLine("x", "t.puml", 3)), r.blocks().get(0).lines());
  }

  @Test
  void whiteSpaceAndCaseAroundMarkersAreTolerated() {
    BlockSplitter.Result r = split("   @StartUML   padded name  \r\n a\r\n\t@ENDUML");
    assertEquals(1, r.blocks().size());
    assertEquals("padded name", r.blocks().get(0).declaredName());
  }

  @Test
  void optionsInParenthesesAreNotPartOfTheName() {
    assertEquals("n", split("@startuml(id=x) n\na\n@enduml").blocks().get(0).declaredName());
    assertNull(split("@startuml(id=x)\na\n@enduml").blocks().get(0).declaredName());
  }

  @Test
  void textThatMerelyMentionsAMarkerIsNotABlock() {
    assertTrue(split("see @startuml in the docs\n@enduml").blocks().isEmpty());
    assertTrue(split("@start\n@end").blocks().isEmpty());
  }

  @Test
  void emptyAndUnusualInputNeverThrows() {
    assertTrue(split("").blocks().isEmpty());
    assertTrue(split("\r\n\r\n").blocks().isEmpty());
    assertEquals(0, split("@startuml").blocks().size());
    assertEquals(1, split("@startuml\n@enduml").blocks().size());
    assertTrue(split("@startuml\n@enduml").blocks().get(0).lines().isEmpty());
  }

  @Test
  void oversizedSourceIsAnErrorWithoutBlocks() {
    Limits small = Limits.defaults().withMaxSourceChars(10);
    BlockSplitter.Result r = BlockSplitter.split("big.puml", "@startuml\nabc\n@enduml", small);
    assertTrue(r.blocks().isEmpty());
    assertEquals(1, r.issues().size());
    assertEquals(Issue.Severity.ERROR, r.issues().get(0).severity());
    assertEquals("big.puml", r.issues().get(0).file());
  }
}
