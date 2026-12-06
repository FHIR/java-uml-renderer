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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import org.junit.jupiter.api.Test;

/** The test clock is confined to the thread and the call that set it (decisions 1406, 1411). */
class LayoutClockTest {

  /** A day ahead of the real clock: a read through it is told apart from {@link System#nanoTime()} by far. */
  private static final long DAY = Duration.ofDays(1).toNanos();
  private static final LongSupplier AHEAD = () -> System.nanoTime() + DAY;

  private static boolean ahead(long t) {
    return t - System.nanoTime() > DAY / 2;
  }

  @Test
  void aClockIsSeenOnlyInsideWith() {
    assertFalse(ahead(LayoutClock.nanoTime()));
    assertTrue(LayoutClock.with(AHEAD, () -> ahead(LayoutClock.nanoTime())));
    assertFalse(ahead(LayoutClock.nanoTime()));
    long deadline = System.nanoTime() + DAY / 2;
    assertTrue(LayoutClock.with(AHEAD, () -> LayoutClock.passed(deadline)));
    assertFalse(LayoutClock.passed(deadline));
  }

  @Test
  void layoutDeadlinesAndSlicesExpireOnTheInjectedClock() {
    AtomicLong time = new AtomicLong();
    LayoutClock.with(time::get, () -> {
      Deadline oneSecond = new Deadline(Duration.ofSeconds(1));
      Deadline cappedByParent = oneSecond.within(Duration.ofSeconds(10));
      Deadline tenSeconds = new Deadline(Duration.ofSeconds(10));
      Deadline oneSecondSlice = tenSeconds.within(Duration.ofSeconds(1));
      assertFalse(oneSecond.expiredNow());
      assertFalse(cappedByParent.expiredNow());
      assertFalse(oneSecondSlice.expiredNow());

      time.set(Duration.ofSeconds(5).toNanos());
      assertTrue(oneSecond.expiredNow());
      assertTrue(cappedByParent.expiredNow());
      for (int i = 0; i < 63; i++) {
        assertFalse(oneSecondSlice.expired());
      }
      assertTrue(oneSecondSlice.expired());
      assertFalse(tenSeconds.expiredNow());
      return null;
    });
  }

  /** Another thread, started inside {@code with}, reads the real clock. */
  @Test
  void aClockDoesNotLeakToAnotherThread() throws Exception {
    AtomicLong other = new AtomicLong();
    boolean mine = LayoutClock.with(AHEAD, () -> {
      Thread t = new Thread(() -> other.set(LayoutClock.nanoTime()));
      t.start();
      try {
        t.join();
      } catch (InterruptedException e) {
        throw new IllegalStateException(e);
      }
      return ahead(LayoutClock.nanoTime());
    });
    assertTrue(mine);
    assertFalse(ahead(other.get()), "the other thread saw this thread's clock");
  }

  /** An exception in the body restores the previous clock: none at the top, the outer one when nested. */
  @Test
  void anExceptionRestoresThePreviousClock() {
    IllegalStateException boom = new IllegalStateException("boom");
    IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> LayoutClock.with(AHEAD, () -> {
      throw boom;
    }));
    assertSame(boom, thrown);
    assertFalse(ahead(LayoutClock.nanoTime()), "the clock outlived the call that set it");

    LongSupplier fixed = () -> 42L;
    long after = LayoutClock.with(fixed, () -> {
      assertThrows(IllegalStateException.class, () -> LayoutClock.with(AHEAD, () -> {
        throw boom;
      }));
      return LayoutClock.nanoTime();
    });
    assertEquals(42L, after, "the outer clock was not restored");
    assertFalse(ahead(LayoutClock.nanoTime()));
  }
}
