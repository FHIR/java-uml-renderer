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
package org.hl7.fhir.uml.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The command line's part of the first external review (decisions 1440 to 1442). */
class ExternalReviewCliTest {

  private record Outcome(int status, String err) {
  }

  private static Outcome run(Map<String, String> env, Path start, String... args) {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    ByteArrayOutputStream e = new ByteArrayOutputStream();
    int s = Main.run(args, new PrintStream(o, true, StandardCharsets.UTF_8),
        new PrintStream(e, true, StandardCharsets.UTF_8), FileOperations.SYSTEM, env, start);
    return new Outcome(s, e.toString(StandardCharsets.UTF_8));
  }

  private static final String DATED = "@startuml\nfooter %date(\"yyyy-MM-dd HH:mm:ss\")\nA -> B : hi\n@enduml\n";

  // Paths relative to the start folder (decision 1440)

  @Test
  void pathsUnderTheStartFolderAreWrittenRelativeToIt() {
    Path start = Path.of("/work/ig").toAbsolutePath();
    RelativePaths r = new RelativePaths(start);
    String abs = start.toString();
    String sep = start.getFileSystem().getSeparator();
    assertEquals("input" + sep + "a.puml: error: x", r.rewrite(abs + sep + "input" + sep + "a.puml: error: x"));
    assertEquals("Cannot create .: denied", r.rewrite("Cannot create " + abs + ": denied"));
    assertEquals(abs + "2" + sep + "a.puml", r.rewrite(abs + "2" + sep + "a.puml"), "another folder is kept");
    Path outside = start.getParent().resolve("other");
    assertEquals(outside + sep + "a.puml", r.rewrite(outside + sep + "a.puml"), "outside the folder");
    assertEquals("a b c", r.rewrite("a b c"));
    String longer = sep + "data" + abs + sep + "a.puml";
    assertEquals("Cannot include " + longer + ": denied", r.rewrite("Cannot include " + longer + ": denied"),
        "the folder's name inside a longer path is kept");
    String up = abs + sep + ".." + sep + "other" + sep + "a.puml";
    assertEquals(up, r.rewrite(up), "a path that leaves the folder is kept");
    assertEquals("..x" + sep + "a.puml", r.rewrite(abs + sep + "..x" + sep + "a.puml"), "a name starting with ..");
    assertEquals("'a.puml'", r.rewrite("'" + abs + sep + "a.puml'"));
  }

  @Test
  void aRootStartFolderRewritesNothing() {
    Path root = Path.of("").toAbsolutePath().getRoot();
    RelativePaths r = new RelativePaths(root);
    String p = root.resolve("x").resolve("a.puml").toString();
    assertEquals(p, r.rewrite(p));
  }

  @Test
  void diagnosticsForAbsoluteArgumentsDoNotShowTheStartFolder(@TempDir Path dir) throws IOException {
    Path src = Files.writeString(dir.resolve("bad.puml"), "@startuml\nthis is not a diagram ->\n@enduml\n");
    Path out = dir.resolve("out");
    Outcome r = run(Map.of(), dir, "render", src.toAbsolutePath().toString(), "-o", out.toAbsolutePath().toString());
    assertEquals(1, r.status(), r.err());
    assertFalse(r.err().contains(dir.toAbsolutePath().toString()), r.err());
    assertTrue(r.err().startsWith("bad.puml:"), r.err());
  }

  // SOURCE_DATE_EPOCH (decision 1441)

  private static String svgWith(Path dir, Map<String, String> env, String... options) throws IOException {
    Path src = Files.writeString(dir.resolve("dated.puml"), DATED);
    Path out = Files.createTempDirectory(dir, "out");
    String[] args = new String[3 + options.length + 2];
    args[0] = "render";
    args[1] = src.toString();
    System.arraycopy(options, 0, args, 2, options.length);
    args[2 + options.length] = "-o";
    args[3 + options.length] = out.toString();
    args = java.util.Arrays.copyOf(args, 4 + options.length);
    Outcome r = run(env, dir, args);
    assertEquals(0, r.status(), r.err());
    return Files.readString(out.resolve("dated.svg"));
  }

  @Test
  void sourceDateEpochFixesTheDateWhenNoClockIsGiven(@TempDir Path dir) throws IOException {
    String svg = svgWith(dir, Map.of("SOURCE_DATE_EPOCH", "1767225600"));
    assertTrue(svg.contains("2026-01-01 00:00:00"), svg);
    String clock = svgWith(dir, Map.of("SOURCE_DATE_EPOCH", "1767225600"), "--clock", "2030-05-06T07:08:09Z");
    assertTrue(clock.contains("2030-05-06 07:08:09"), "--clock wins");
  }

  @Test
  void anInvalidSourceDateEpochIsAUsageError(@TempDir Path dir) throws IOException {
    Path src = Files.writeString(dir.resolve("dated.puml"), DATED);
    for (String bad : new String[] {"", "-1", "1.5", "abc", "999999999999"}) {
      Outcome r = run(Map.of("SOURCE_DATE_EPOCH", bad), dir, "render", src.toString(), "-o",
          dir.resolve("out").toString());
      assertEquals(2, r.status(), bad);
      assertTrue(r.err().startsWith("SOURCE_DATE_EPOCH needs whole seconds"), r.err());
    }
    assertEquals(java.time.Instant.EPOCH, Main.parseEpoch("0"));
  }

  // --id-prefix and --total-budget (decisions 1441, 1442)

  @Test
  void idPrefixOptions(@TempDir Path dir) throws IOException {
    Path src = Files.writeString(dir.resolve("c.puml"), "@startuml\nclass A\nclass B\nA --> B\n@enduml\n");
    for (String[] c : new String[][] {{"auto", "id=\"c-ent0001\""}, {"p_", "id=\"p_ent0001\""},
        {"off", "id=\"ent0001\""}}) {
      Path out = Files.createTempDirectory(dir, "out");
      Outcome r = run(Map.of(), dir, "render", src.toString(), "--id-prefix", c[0], "-o", out.toString());
      assertEquals(0, r.status(), r.err());
      assertTrue(Files.readString(out.resolve("c.svg")).contains(c[1]), c[0]);
    }
    Outcome bad = run(Map.of(), dir, "render", src.toString(), "--id-prefix", "1x");
    assertEquals(2, bad.status());
    assertTrue(bad.err().startsWith("--id-prefix needs off, auto, or a prefix"), bad.err());
  }

  @Test
  void aSpentTotalBudgetStopsEveryFile(@TempDir Path dir) throws IOException {
    Path a = Files.writeString(dir.resolve("a.puml"), "@startuml\nA -> B\n@enduml\n");
    Path b = Files.writeString(dir.resolve("b.puml"), "@startuml\nA -> B\n@enduml\n");
    Path out = dir.resolve("out");
    Outcome r = run(Map.of(), dir, "render", a.toString(), b.toString(), "--total-budget", "PT0.000000001S", "-o",
        out.toString());
    assertEquals(1, r.status(), r.err());
    assertEquals("a.puml: error: The total time budget was exceeded\nb.puml: error: The total time budget was "
        + "exceeded\n", r.err().replace("\r\n", "\n"));
    assertFalse(Files.exists(out.resolve("a.svg")));
    Outcome ok = run(Map.of(), dir, "render", a.toString(), "--total-budget", "10m", "-o", out.toString());
    assertEquals(0, ok.status(), ok.err());
  }
}
