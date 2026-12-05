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
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.LinkedHashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The id index that finds {@code prefix(group) + name} without building it (decision 1406). */
class QualifiedIdsTest {

  private static String prefix(String g) {
    return g.isEmpty() ? "" : g + ".";
  }

  /** The id found is the one added (the same string), whatever group it was added with. */
  @Test
  void findsTheIdEqualToTheJoinedText() {
    QualifiedIds ids = new QualifiedIds();
    String p = "P";
    String pa = "P.A";
    ids.add(pa, p);
    String literal = "P.a.b";
    ids.add(literal, "");
    assertSame(pa, ids.find(p, "A"));
    assertSame(pa, ids.find(new String("P"), "A"));
    assertSame(pa, ids.find("", "P.A"));
    assertSame(literal, ids.find("P.a", "b"));
    assertSame(literal, ids.find("P", "a.b"));
    assertNull(ids.find("P", "B"));
    assertNull(ids.find("", "A"));
    assertNull(ids.find("P.", "A"));
    ids.remove("P.A");
    assertNull(ids.find(p, "A"));
  }

  /** A group that is not the id's prefix is ignored: the id is kept whole. */
  @Test
  void aWrongGroupIsIgnored() {
    QualifiedIds ids = new QualifiedIds();
    ids.add("Q.A", "P");
    ids.add("PA", "P");
    assertEquals("Q.A", ids.find("Q", "A"));
    assertEquals("PA", ids.find("", "PA"));
    assertNull(ids.find("P", "A"));
  }

  /**
   * Random groups and names over a small alphabet with dots and the colliding pair {@code Aa}/{@code BB}: the index
   * answers as a set of the joined strings does, also with many equal hashes in one bin.
   */
  @Test
  void answersAsTheJoinedStringsDo() {
    String[] parts = {"", "A", "Aa", "BB", "a.b", ".", "x", "AaBB", "BBAa"};
    Random rnd = new Random(1406);
    for (int round = 0; round < 200; round++) {
      QualifiedIds ids = new QualifiedIds();
      Set<String> all = new LinkedHashSet<>();
      for (int k = 0; k < 60; k++) {
        String g = word(rnd, parts);
        String n = word(rnd, parts);
        String id = prefix(g) + n;
        if (rnd.nextInt(5) == 0 && all.contains(id)) {
          ids.remove(id);
          all.remove(id);
          continue;
        }
        ids.add(id, rnd.nextBoolean() ? g : "");
        all.add(id);
      }
      for (int k = 0; k < 300; k++) {
        String g = word(rnd, parts);
        String n = word(rnd, parts);
        String want = prefix(g) + n;
        assertEquals(all.contains(want) ? want : null, ids.find(new String(g), n), g + " / " + n);
      }
    }
  }

  private static String word(Random rnd, String[] parts) {
    StringBuilder b = new StringBuilder();
    int n = rnd.nextInt(3);
    for (int i = 0; i < n; i++) {
      if (i > 0) {
        b.append('.');
      }
      b.append(parts[rnd.nextInt(parts.length)]);
    }
    return b.toString();
  }

  /** A dotted reference walked part by part: a part with nothing before it adds no dot. */
  @Test
  void joinedFollowsThePrefixChain() {
    String[][] cases = {{"", "", "A"}, {"P", "", "A"}, {"", "a", "", "b"}, {"", "", "", "x"}, {"G", "a", "b"}};
    for (String[] c : cases) {
      String g = c[0];
      String[] ps = java.util.Arrays.copyOfRange(c, 1, c.length);
      String gg = g;
      for (int k = 0; k < ps.length - 1; k++) {
        gg = prefix(gg) + ps[k];
      }
      String want = prefix(gg) + ps[ps.length - 1];
      assertEquals(want, prefix(g) + QualifiedIds.joined(g, ps), String.join("|", c));
    }
  }
}
