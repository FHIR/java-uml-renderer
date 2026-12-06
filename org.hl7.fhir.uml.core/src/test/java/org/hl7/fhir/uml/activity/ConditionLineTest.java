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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.api.Test;

class ConditionLineTest {
  @Test
  void repeatedClauseDelimitersKeepTheirCapturesAndRejectAnUnclosedTail() throws Exception {
    for (ConditionLine.Kind kind : List.of(ConditionLine.Kind.IF, ConditionLine.Kind.WHILE,
        ConditionLine.Kind.REPEAT_WHILE)) {
      boolean isIf = kind == ConditionLine.Kind.IF;
      String word = isIf ? "if" : kind == ConditionLine.Kind.WHILE ? "while" : "repeat while";
      String delimiter = isIf ? ") then (" : ") is (";
      String payload = "y" + delimiter.repeat(7_999) + "z";
      String open = word + " (x" + delimiter + payload;
      var parsed = quickly(() -> ConditionLine.parse(open + ")", kind));
      assertEquals("x", parsed.condition(), kind.toString());
      assertEquals(payload, isIf ? parsed.last() : parsed.positive(), kind.toString());
      assertNull(quickly(() -> ConditionLine.parse(open, kind)), kind.toString());
    }
  }

  @Test
  void dottedNamesGiveBackTheLastViableDotToTheArrow() throws Exception {
    String name = "A" + ".".repeat(64_000);
    var link = quickly(() -> LegacyActivity.parse(new SourceLine(name + ">B", "notes.puml", 2)));
    assertNotNull(link);
    assertEquals(name.substring(0, name.length() - 1), link.from());
    assertEquals("B", link.to());
    assertNull(quickly(() -> LegacyActivity.parse(new SourceLine(name + " B >", "notes.puml", 2))));
    var direction = LegacyActivity.parse(new SourceLine("A.up> B", "notes.puml", 2));
    assertEquals("A", direction.from());
    assertEquals('u', direction.dir());
  }

  private static <T> T quickly(Supplier<T> action) throws Exception {
    var task = new FutureTask<>(action::get);
    Thread thread = new Thread(null, task, "activity-long-condition", 1 << 20);
    thread.setDaemon(true);
    thread.start();
    return task.get(750, TimeUnit.MILLISECONDS);
  }

}
