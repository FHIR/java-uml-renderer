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
package org.hl7.fhir.uml.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.hl7.fhir.uml.Limits;
import org.junit.jupiter.api.Test;

/** The dotted-tail index's allocation counter and its polling, and the id budget that bounds it (decision 1411). */
class DottedTailsTest {

  /** A node for each new tail and a membership for each id of a tail; a first-only index keeps only the first. */
  @Test
  void entriesCountNodesAndMemberships() {
    DottedTails ordered = DottedTails.ordered();
    ordered.add("a.b.C");
    assertEquals(4, ordered.entries());
    ordered.add("x.b.C");
    assertEquals(6, ordered.entries());
    ordered.add("D");
    assertEquals(6, ordered.entries());
    ordered.remove("a.b.C");
    assertEquals(6, ordered.entries(), "a removal does not lower the count");
    assertEquals("x.b.C", ordered.first("b.C"));
    ordered.add("a.b.C");
    assertEquals(8, ordered.entries(), "the nodes stay, the memberships are added again");

    DottedTails first = DottedTails.firstOnly();
    first.add("a.b.C");
    first.add("x.b.C");
    assertEquals(4, first.entries());
    assertNull(first.only("b.C"));
    assertEquals("a.b.C", first.first("C"));
  }

  /** At most two entries for each dot, empty segments included; a shared tail costs a membership only. */
  @Test
  void entriesAreAtMostTwoPerDot() {
    DottedTails t = DottedTails.ordered();
    String dots = ".".repeat(10_000);
    t.add(dots);
    assertEquals(20_000, t.entries());
    t.add("x" + dots);
    assertEquals(30_000, t.entries(), "the same 10,000 empty tails: memberships only");
    t.add(dots + "y");
    assertEquals(50_000, t.entries(), "a new last segment: new nodes all the way");
  }

  /** The caller's poll runs every 4,096 tails, and an exception from it stops the insertion. */
  @Test
  void aLongIdPollsTheCaller() {
    int[] polls = {0};
    DottedTails t = DottedTails.ordered();
    t.add("a.".repeat(3 * DottedTails.POLL_EVERY + 5) + "C", () -> polls[0]++);
    assertEquals(3, polls[0]);
    DottedTails u = DottedTails.ordered();
    RuntimeException stop = new RuntimeException("stop");
    assertThrows(RuntimeException.class, () -> u.add(".".repeat(100_000), () -> {
      throw stop;
    }));
    assertEquals(2L * (DottedTails.POLL_EVERY - 1), u.entries(), "stopped at the first poll");
  }

  /** Parts are dot-separated segments, empty ones included. */
  @Test
  void partsCountTheSegments() {
    assertEquals(1, NameBudget.parts(""));
    assertEquals(1, NameBudget.parts("A"));
    assertEquals(3, NameBudget.parts("a.b.C"));
    assertEquals(3, NameBudget.parts("a..b"));
    assertEquals(2, NameBudget.parts("."));
    assertEquals(524_288, NameBudget.maxParts(Limits.defaults()));
    assertEquals(100, NameBudget.maxParts(Limits.defaults().withMaxExpandedChars(800)));
    assertEquals(1, NameBudget.maxParts(Limits.defaults().withMaxExpandedChars(7)));
  }

  /** Characters are checked first, then parts; both only grow. */
  @Test
  void theBudgetCountsCharactersThenParts() {
    NameBudget b = new NameBudget(Limits.defaults().withMaxExpandedChars(80));
    assertNull(b.add("a.b.c.d.e.f"));
    assertEquals(6, b.parts());
    assertNull(b.add("x"));
    assertEquals("The names in the diagram have more than 10 dot-separated parts", b.add("p.q.r.s"));
    NameBudget c = new NameBudget(Limits.defaults().withMaxExpandedChars(80));
    assertEquals("The names in the diagram add up to more than 80 characters", c.add(".".repeat(81)));
  }

  /**
   * The worst case the parsers can build within the default limits: ids that share their dotted tails (each tail then
   * holds every id), added through the budget as the parsers add them. The index stops at about a million entries
   * (two per part), however many characters are left; without the parts bound, 20,000 such ids of 196 parts fit in the
   * 4 Mi characters and the index took 3.9 million memberships (about 400 MB allocated).
   */
  @Test
  void theDefaultBudgetBoundsTheWorstIndex() {
    Limits lim = Limits.defaults();
    NameBudget budget = new NameBudget(lim);
    DottedTails tails = DottedTails.ordered();
    QualifiedIds ids = new QualifiedIds();
    String refused = null;
    int added = 0;
    for (int i = 0; i < lim.maxElements() && refused == null; i++) {
      String id = "x" + i + ".".repeat(195);
      refused = budget.add(id);
      if (refused == null) {
        tails.add(id);
        ids.add(id, "");
        added++;
      }
    }
    assertEquals("The names in the diagram have more than 524288 dot-separated parts", refused);
    assertEquals(524_288 / 196, added);
    assertTrue(budget.parts() > NameBudget.maxParts(lim));
    long entries = tails.entries() + added;
    assertTrue(entries <= 2L * NameBudget.maxParts(lim), "entries " + entries);
  }
}
