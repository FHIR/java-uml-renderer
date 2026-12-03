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
package org.hl7.fhir.uml.sequence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.junit.jupiter.api.Test;

/** Geometry of burn-down round 5, lane K (decision 0120). */
class SequenceRound5KTest {

  private static String svg(String body) {
    String text = "@startuml\n" + body + "\n@enduml\n";
    Limits limits = Limits.defaults();
    BlockSplitter.Result split = BlockSplitter.split("t.puml", text, limits);
    PreprocessResult pr = new Preprocessor("t.puml", (including, target) -> IncludeResolver.Result.notFound(), limits)
        .preprocess(split.blocks().get(0));
    SequenceRenderer.Result r = SequenceRenderer.render(pr, limits);
    assertEquals(ParseResult.Outcome.SEQUENCE, r.outcome(), r.issues().toString());
    return r.pages().get(0).svg();
  }

  /** Left and right x of the first note body path. */
  private static double[] notePath(String svg) {
    Matcher m = Pattern.compile("<path d=\"M([-0-9.]+),[-0-9.]+ L[-0-9.]+,[-0-9.]+ L([-0-9.]+),").matcher(svg);
    assertTrue(m.find(), "note path");
    return new double[] {Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2))};
  }

  @Test
  void noteOverTwoFarApartParticipantsSpansTheHeadsLessTen() {
    String s = svg("participant \"A fairly long head name\" as A\nparticipant \"Another quite long head\" as B\n"
        + "A -> B : a pretty wide label on the arrow that keeps them apart\nnote over A, B : short");
    double[] n = notePath(s);
    assertTrue(n[0] < 20, "starts near the left head: " + n[0]);
    assertTrue(n[1] - n[0] > 200, "much wider than its text: " + (n[1] - n[0]));
  }

  @Test
  void noteOverTwoParticipantsWiderThanTheSpanKeepsTheTextWidth() {
    String s = svg("A -> B : x\nnote over A, B : a note whose text is wider than the span between them");
    double[] n = notePath(s);
    assertTrue(n[1] - n[0] < 400);
  }
}
