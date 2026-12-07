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
package org.hl7.fhir.uml.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/** The thread's cap over every deadline (decision 1441). */
class LayoutClockCapTest {

  private static final long BASE = 1_000_000_000L;

  private static <T> T at(AtomicLong now, java.util.function.Supplier<T> body) {
    return LayoutClock.with(now::get, body);
  }

  @Test
  void aCapBoundsEveryDeadlineHandedOutOrRead() {
    AtomicLong now = new AtomicLong(BASE);
    at(now, () -> LayoutClock.capped(BASE + 100, () -> {
      assertEquals(BASE + 100, LayoutClock.cap());
      assertEquals(BASE + 100, LayoutClock.after(Duration.ofSeconds(30)), "after() is at most the cap");
      assertEquals(BASE + 50, LayoutClock.after(Duration.ofNanos(50)), "an earlier deadline stays");
      assertEquals(BASE + 100, LayoutClock.clamp(LayoutClock.NO_DEADLINE), "no deadline becomes the cap");
      assertEquals(Duration.ofNanos(100), LayoutClock.left(LayoutClock.NO_DEADLINE));
      LayoutClock.check(LayoutClock.NO_DEADLINE);
      now.set(BASE + 101);
      assertThrows(LayoutClock.Expired.class, () -> LayoutClock.check(LayoutClock.NO_DEADLINE));
      assertThrows(LayoutClock.Expired.class, () -> LayoutClock.check(BASE + 1_000));
      assertEquals(true, LayoutClock.passed(BASE + 1_000));
      List<String> lines = LayoutClock.polled(List.of("a"), LayoutClock.NO_DEADLINE);
      assertThrows(LayoutClock.Expired.class, () -> lines.get(0));
      return null;
    }));
    assertEquals(LayoutClock.NO_DEADLINE, LayoutClock.cap(), "the cap ends with its scope");
  }

  @Test
  void aRegexPhaseWithoutADeadlineStopsAtTheCap() {
    AtomicLong now = new AtomicLong(BASE);
    String text = "a".repeat(100_000);
    at(now, () -> LayoutClock.capped(BASE + 100, () -> {
      now.set(BASE + 200);
      assertThrows(Regex.Expired.class, () -> Regex.within(LayoutClock.NO_DEADLINE,
          () -> Regex.matches(text, "a*c")));
      return null;
    }));
  }

  @Test
  void anInnerCapNeverExtendsAnOuterOneAndUncappedClearsIt() {
    AtomicLong now = new AtomicLong(BASE);
    at(now, () -> LayoutClock.capped(BASE + 100, () -> {
      LayoutClock.capped(BASE + 500, () -> {
        assertEquals(BASE + 100, LayoutClock.cap());
        return null;
      });
      LayoutClock.capped(BASE + 40, () -> {
        assertEquals(BASE + 40, LayoutClock.cap());
        return null;
      });
      LayoutClock.capped(LayoutClock.NO_DEADLINE, () -> {
        assertEquals(BASE + 100, LayoutClock.cap());
        return null;
      });
      LayoutClock.uncapped(() -> {
        assertEquals(LayoutClock.NO_DEADLINE, LayoutClock.cap());
        assertEquals(LayoutClock.NO_DEADLINE, LayoutClock.clamp(LayoutClock.NO_DEADLINE));
        return null;
      });
      assertEquals(BASE + 100, LayoutClock.cap(), "restored after uncapped");
      return null;
    }));
  }

  @Test
  void withoutACapNothingChanges() {
    assertEquals(LayoutClock.NO_DEADLINE, LayoutClock.clamp(LayoutClock.NO_DEADLINE));
    assertEquals(42L, LayoutClock.clamp(42L));
    LayoutClock.check(LayoutClock.NO_DEADLINE);
    List<String> lines = List.of("a");
    assertSame(lines, LayoutClock.polled(lines, LayoutClock.NO_DEADLINE));
  }

  @Test
  void softenedLiftsOnlyTheCapsThatAreNotHard() {
    AtomicLong now = new AtomicLong(BASE);
    at(now, () -> LayoutClock.hardCapped(BASE + 100, () -> LayoutClock.capped(BASE + 40, () -> {
      assertEquals(BASE + 40, LayoutClock.cap());
      LayoutClock.softened(() -> {
        assertEquals(BASE + 100, LayoutClock.cap(), "the hard cap stays");
        return null;
      });
      assertEquals(BASE + 40, LayoutClock.cap(), "restored after softened");
      return null;
    })));
    at(now, () -> LayoutClock.capped(BASE + 40, () -> {
      LayoutClock.softened(() -> {
        assertEquals(LayoutClock.NO_DEADLINE, LayoutClock.cap(), "no hard cap: none");
        return null;
      });
      assertEquals(BASE + 40, LayoutClock.cap());
      return null;
    }));
  }
}
