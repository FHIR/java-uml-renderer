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

package org.hl7.fhir.uml.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ActivityDetectionTest {

  @ParameterizedTest
  @ValueSource(strings = {
      "|Lane|",
      "|#red|Lane|",
      "rectangle Group {\n|Lane|\n}",
      "note right of \"A:B\" <<Code:Lookup>> #yellow: inline\n|Lane|",
      "ref over \"A:B\": inline\n|Lane|",
      "ref over A\nreference\nend\n|Lane|",
      "participant P [\nlabel\n]\n|Lane|"
  })
  void swimlanesOutsideTextAndMemberBodiesDecideActivity(String source) {
    assertTrue(ActivityParser.decides(lines(source)), source);
  }

  @ParameterizedTest
  @CsvSource(delimiter = ';', textBlock = """
      note right of B; end note
      note right of "A:B"; endnote
      note right of B <<Code:Lookup>>; end note
      note right of B <<Code:Lookup <&clock>>> #yellow; end note
      note across; end note
      / note over A; end note
      & note right of B; end note
      rnote over A; end rnote
      hnote over A; endhnote
      note as N; end note
      note on link; end note
      ref over A; end ref
      ref over "A:B", C; end
      legend right; endlegend
      left header; endheader
      footer; endfooter
      title; endtitle
      caption; endcaption
      participant P [; ]
      participant P [ [[https://example.org]]; ]
      actor "A:B" as A [; ]
      component C[; ]
      [C] [; ]
      class C {; }
      abstract class C {; }
      object O {; }
      map M {; }
      """)
  void oneCellRowsInNoteAndLabelBodiesDoNotDecideActivity(String opener, String closer) {
    assertFalse(ActivityParser.decides(lines(opener + "\n| cell |\n" + closer)), opener);
  }

  @ParameterizedTest
  @ValueSource(strings = {"class C", "object O"})
  void oneCellRowsInSplitMemberBodiesDoNotDecideActivity(String declaration) {
    assertFalse(ActivityParser.decides(lines(declaration + "\n{\n| cell |\n}")));
  }

  @ParameterizedTest
  @CsvSource(delimiter = ';', textBlock = """
      'A -> B\\nnote right of B <<Code:Lookup>>\\n|= cell |\\nend note\\nB -> A : response'; SEQUENCE
      'participant P [\\n| cell |\\n]'; SEQUENCE
      'component C [\\n| cell |\\n]'; CLASS
      """)
  void rendererKeepsOneCellRowsInTheirOriginalDiagramFamily(String source, String family) {
    var result = UmlRenderer.builder().build().render(
        RenderRequest.of("@startuml\n" + source.replace("\\n", "\n") + "\n@enduml\n"));
    assertTrue(result.issues().isEmpty(), result.issues().toString());
    assertEquals(1, result.images().size());
    String svg = result.images().get(0).svg();
    assertTrue(svg.contains("data-diagram-type=\"" + family + "\""), svg);
    assertTrue(svg.contains(">cell</text>"), svg);
  }

  private static List<SourceLine> lines(String source) {
    return source.lines().map(line -> new SourceLine(line, "test.puml", 1)).toList();
  }
}
