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
package org.hl7.fhir.uml.conformance.compare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** T0 includes the first error line when the oracle rejects a source at a line (decision 1353). */
class FirstErrorLineTest {

  @TempDir Path tmp;

  private CaseResult compare(String officialJson, String oursJson) throws Exception {
    Path off = Files.createDirectories(tmp.resolve("official"));
    Path ours = Files.createDirectories(tmp.resolve("ours"));
    Files.writeString(off.resolve("oracle.json"), officialJson);
    if (oursJson != null) {
      Files.writeString(ours.resolve("result.json"), oursJson);
    }
    return new CaseComparator(Tolerances.defaults(), false).compare("case", off, ours, null, false);
  }

  private static String oracle(String errors) {
    return "{\"status\": \"error\", \"images\": [], \"errors\": " + errors + "}";
  }

  private static String ours(String errors) {
    return "{\"status\": \"error\", \"images\": []" + (errors == null ? "" : ", \"errors\": " + errors) + "}";
  }

  @Test
  void theSameFirstLinePasses() throws Exception {
    CaseResult r = compare(oracle("[{\"line\": 4, \"message\": \"Syntax Error?\"}]"),
        ours("[{\"line\": 4, \"message\": \"our wording\"}, {\"line\": 9, \"message\": \"later\"}]"));
    assertTrue(r.t0(), r.t0.issues.toString());
    assertEquals(4, r.t0.metrics.get("oursFirstErrorLine"));
  }

  @Test
  void aDifferentFirstLineFailsAndSaysWhy() throws Exception {
    CaseResult r = compare(oracle("[{\"line\": 4, \"message\": \"Syntax Error?\"}]"),
        ours("[{\"line\": 6, \"message\": \"unexpected\"}]"));
    assertFalse(r.t0());
    assertTrue(r.t0.issues.get(0).startsWith("first error line: official 4 (Syntax Error?), ours 6 (unexpected)"),
        r.t0.issues.toString());
    assertFalse(r.t1() || r.t2() || r.t3());
    Scorecard sc = new Scorecard("t", java.util.Map.of());
    sc.add(r);
    assertEquals(r.t0.issues.get(0), sc.cases.get("case").get("t0Reason"));
  }

  @Test
  void onlyTheFirstOfTheOraclesErrorsCounts() throws Exception {
    CaseResult r = compare(oracle("[{\"line\": 7, \"message\": \"a\"}, {\"line\": 2, \"message\": \"b\"}]"),
        ours("[{\"line\": 7, \"message\": \"a\"}]"));
    assertTrue(r.t0(), r.t0.issues.toString());
  }

  /** Decision 1369 S6: a malformed later entry does not hide a well-formed first error line. */
  @Test
  void aMalformedLaterEntryDoesNotHideTheFirstLine() throws Exception {
    CaseResult r = compare(oracle("[{\"line\": 7}, null]"), ours("[{\"line\": 8}]"));
    assertFalse(r.t0());
    assertTrue(r.t0.issues.get(0).startsWith("first error line: official 7"), r.t0.issues.toString());
    assertTrue(compare(oracle("[{\"line\": 7}, null]"), ours("[{\"line\": 7}, \"junk\"]")).t0());
    // the first entry unusable on the oracle side: no line to check
    assertTrue(compare(oracle("[null, {\"line\": 7}]"), ours("[{\"line\": 8}]")).t0());
    // the first entry unusable on our side: fails
    assertFalse(compare(oracle("[{\"line\": 7}]"), ours("[null, {\"line\": 7}]")).t0());
  }

  @Test
  void anErrorWithNoLineIsReported() throws Exception {
    CaseResult r = compare(oracle("[{\"line\": 3, \"message\": \"m\"}]"), ours("[]"));
    assertFalse(r.t0());
    assertTrue(r.t0.issues.get(0).contains("ours reports no error line"), r.t0.issues.toString());
  }

  @Test
  void noCheckWhenTheOracleNamesNoLine() throws Exception {
    // line 0: the oracle names no line, so none is required of us
    assertTrue(compare(oracle("[{\"line\": 0, \"message\": \"generic\"}]"),
        ours("[{\"line\": 5, \"message\": \"m\"}]")).t0());
    // no errors in the oracle file at all
    assertTrue(compare("{\"status\": \"error\", \"images\": []}", ours("[{\"line\": 1, \"message\": \"m\"}]")).t0());
    // nor does a missing list on our side matter then
    assertTrue(compare(oracle("[{\"line\": 0, \"message\": \"generic\"}]"), ours(null)).t0());
  }

  /** Decision 1368 item 5: a missing or malformed errors list cannot pass where the oracle names a line. */
  @Test
  void missingOrMalformedErrorMetadataFailsWhenTheOracleNamesALine() throws Exception {
    CaseResult none = compare(oracle("[{\"line\": 3, \"message\": \"m\"}]"), ours(null));
    assertFalse(none.t0());
    assertTrue(none.t0.issues.get(0).contains("records no errors list"), none.t0.issues.toString());
    assertFalse(compare(oracle("[{\"line\": 3, \"message\": \"m\"}]"), ours("[\"line 3\"]")).t0());
    assertFalse(compare(oracle("[{\"line\": 3, \"message\": \"m\"}]"),
        ours("[{\"line\": \"3\", \"message\": \"m\"}]")).t0());
    assertFalse(compare(oracle("[{\"line\": 3, \"message\": \"m\"}]"), ours("{\"line\": 3}")).t0());
  }

  @Test
  void aStatusMismatchStillFailsWithoutALineMessage() throws Exception {
    CaseResult r = compare(oracle("[{\"line\": 3, \"message\": \"m\"}]"), "{\"status\": \"ok\", \"images\": []}");
    assertFalse(r.t0());
    assertTrue(r.t0.issues.get(0).startsWith("outcome:"), r.t0.issues.toString());
  }
}
