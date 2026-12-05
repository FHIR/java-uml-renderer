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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.hl7.fhir.uml.conformance.svg.SvgExtractor;
import org.hl7.fhir.uml.conformance.svg.SvgModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The declared layout direction (decision 1353) and its use as the graph T2 rank axis. */
class DeclaredDirectionTest {

  @TempDir Path tmp;

  @Test
  void readsBothDeclarations() {
    assertEquals(Boolean.TRUE, DeclaredDirection.ofText("A -> B\nleft to right direction\n", null));
    assertEquals(Boolean.FALSE, DeclaredDirection.ofText("top to bottom direction\nA -> B\n", null));
    assertEquals(Boolean.TRUE, DeclaredDirection.ofText("   LEFT  TO  RIGHT   Direction  \n", null));
    assertNull(DeclaredDirection.ofText("A -> B\n", null));
  }

  @Test
  void lastDeclarationWins() {
    assertEquals(Boolean.FALSE, DeclaredDirection.ofText("left to right direction\ntop to bottom direction\n", null));
    assertEquals(Boolean.TRUE, DeclaredDirection.ofText("top to bottom direction\nleft to right direction\n", null));
  }

  @Test
  void commentsAndOtherControlsDeclareNothing() {
    assertNull(DeclaredDirection.ofText("' left to right direction\nA -> B\n", null));
    assertNull(DeclaredDirection.ofText("/' left to right direction\n'/\nA -> B\n", null));
    assertNull(DeclaredDirection.ofText("/'\nleft to right direction\n'/\n", null));
    // no effect in the oracle (graph-layout.md section 2), so not a direction
    assertNull(DeclaredDirection.ofText("skinparam rankdir LR\nA -> B\n", null));
    // the text must be the whole statement
    assertNull(DeclaredDirection.ofText("A : left to right direction\n", null));
  }

  @Test
  void anIncludeNextToTheSourceCanDeclareIt() throws Exception {
    Files.writeString(tmp.resolve("common.iuml"), "skinparam shadowing false\nleft to right direction\n");
    assertEquals(Boolean.TRUE, DeclaredDirection.ofText("!include common.iuml\nA -> B\n", tmp));
    assertEquals(Boolean.TRUE, DeclaredDirection.ofText("!include common.iuml!1\nA -> B\n", tmp));
    // a later declaration in the source still wins
    assertEquals(Boolean.FALSE,
        DeclaredDirection.ofText("!include common.iuml\ntop to bottom direction\n", tmp));
    assertNull(DeclaredDirection.ofText("!include missing.iuml\n", tmp));
    assertNull(DeclaredDirection.ofText("!include common.iuml\n", null));
    assertNull(DeclaredDirection.ofText("!include https://example.org/common.iuml\n", tmp));
  }

  /**
   * Decision 1368 item 8: an include is read only inside the source root, as the suites' include resolver has it: not
   * by an absolute path elsewhere, not through {@code ..}, not through a symbolic link that leaves the root; and no
   * file over the byte cap is read.
   */
  @Test
  void includesStayInsideTheSourceRoot() throws Exception {
    Path root = Files.createDirectories(tmp.resolve("root"));
    Path dir = Files.createDirectories(root.resolve("repo/images"));
    Path outside = Files.createDirectories(tmp.resolve("outside"));
    Files.writeString(outside.resolve("secret.iuml"), "left to right direction\n");
    Files.writeString(root.resolve("repo/shared.iuml"), "left to right direction\n");
    String abs = outside.resolve("secret.iuml").toAbsolutePath().toString();
    assertNull(DeclaredDirection.ofText("!include " + abs + "\n", dir, root));
    assertNull(DeclaredDirection.ofText("!include ../../../outside/secret.iuml\n", dir, root));
    // inside the root, a parent folder is fine
    assertEquals(Boolean.TRUE, DeclaredDirection.ofText("!include ../shared.iuml\n", dir, root));
    // the two-argument form keeps the include next to the source
    assertNull(DeclaredDirection.ofText("!include ../shared.iuml\n", dir));
    try {
      Files.createSymbolicLink(dir.resolve("link.iuml"), outside.resolve("secret.iuml"));
      assertNull(DeclaredDirection.ofText("!include link.iuml\n", dir, root));
    } catch (UnsupportedOperationException | java.io.IOException e) {
      // no symbolic links on this file system
    }
    Path big = dir.resolve("big.iuml");
    Files.write(big, new byte[(int) DeclaredDirection.MAX_READ_BYTES + 1]);
    assertNull(DeclaredDirection.readCapped(big));
    assertNull(DeclaredDirection.ofText("!include big.iuml\n", dir, root));
  }

  /** Decision 1369 S8: a corpus source named case.puml keeps the corpus include root. */
  @Test
  void aCorpusSourceNamedCasePumlIncludesFromTheCorpusRoot() throws Exception {
    Path corpus = Files.createDirectories(tmp.resolve("corpus8"));
    Path realOff = Files.createDirectories(corpus.resolve("official/owner/repo/diagrams/case.puml"));
    Files.writeString(realOff.resolve("oracle.json"),
        "{\"repo\": \"owner/repo\", \"source\": \"diagrams/case.puml\", \"status\": \"ok\", \"images\": []}");
    Path src = Files.createDirectories(corpus.resolve("src/owner/repo/diagrams"));
    Files.writeString(src.resolve("case.puml"), "@startuml\n!include ../common.puml\nA -> B\n@enduml\n");
    Files.writeString(corpus.resolve("src/owner/repo/common.puml"), "left to right direction\n");
    Path work = Files.createDirectories(tmp.resolve("work8/owner/repo/diagrams/case.puml"));
    Files.createSymbolicLink(work.resolve("oracle.json"), realOff.resolve("oracle.json"));
    assertEquals(corpus.resolve("src").toRealPath(),
        DeclaredDirection.rootOf(work, DeclaredDirection.locate(work)).toRealPath());
    assertEquals(Boolean.TRUE, DeclaredDirection.forCase(work, "case.svg"));
  }

  @Test
  void anImageTakesTheDirectionOfItsBlock() {
    String src = "@startuml first\nA -> B\n@enduml\n"
        + "@startuml second\nleft to right direction\nA -> B\n@enduml\n"
        + "@startuml\ntop to bottom direction\nA -> B\n@enduml\n";
    assertNull(DeclaredDirection.forImage(src, "first.svg", null));
    assertEquals(Boolean.TRUE, DeclaredDirection.forImage(src, "second.svg", null));
    // the unnamed third block is image index 2 of the file
    assertEquals(Boolean.FALSE, DeclaredDirection.forImage(src, "file_002.svg", null));
    assertNull(DeclaredDirection.forImage(src, "file_007.svg", null));
    // a single image without a matching name is the first block
    assertEquals(Boolean.TRUE, DeclaredDirection.forImage(
        "@startuml\nleft to right direction\n@enduml\n", "whatever.svg", null));
    assertNull(DeclaredDirection.forImage("no blocks here", "x.svg", null));
  }

  @Test
  void locatesTheSourceOfAFeatureCaseAndOfACorpusEntry() throws Exception {
    Path caseDir = Files.createDirectories(tmp.resolve("case"));
    Files.writeString(caseDir.resolve("case.puml"), "@startuml a\nleft to right direction\n@enduml\n");
    Path official = Files.createDirectories(caseDir.resolve("official"));
    assertEquals(caseDir.resolve("case.puml"), DeclaredDirection.locate(official));
    assertEquals(Boolean.TRUE, DeclaredDirection.forCase(official, "a.svg"));

    // corpus layout, official files symlinked into a work directory as the suites do
    Path corpus = Files.createDirectories(tmp.resolve("corpus"));
    Path realOff = Files.createDirectories(corpus.resolve("official/org/repo/in/d.puml"));
    Files.writeString(realOff.resolve("oracle.json"),
        "{\"repo\": \"org/repo\", \"source\": \"in/d.puml\", \"status\": \"ok\", \"images\": []}");
    Path src = Files.createDirectories(corpus.resolve("src/org/repo/in"));
    Files.writeString(src.resolve("d.puml"), "@startuml\nleft to right direction\nA -> B\n@enduml\n");
    Path work = Files.createDirectories(tmp.resolve("work/org/repo/in/d.puml"));
    Files.createSymbolicLink(work.resolve("oracle.json"), realOff.resolve("oracle.json"));
    assertEquals(src.resolve("d.puml").toRealPath(), DeclaredDirection.locate(work).toRealPath());
    assertEquals(Boolean.TRUE, DeclaredDirection.forCase(work, "d.svg"));
    // a directory with no recognisable source declares nothing
    assertNull(DeclaredDirection.locate(Files.createDirectories(tmp.resolve("nothing"))));
  }

  private static String entity(String id, String name, double x, double y) {
    return "<g class=\"entity\" data-qualified-name=\"" + name + "\" id=\"" + id + "\"><rect x=\"" + x + "\" y=\"" + y
        + "\" width=\"60\" height=\"30\" fill=\"#F1F1F1\" style=\"stroke:#181818;stroke-width:0.5;\"/></g>";
  }

  /** Two classes joined by a link; B is at {@code bx}, 90 below A (A is at x 10). */
  private SvgModel drawing(double bx) throws Exception {
    String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" data-diagram-type=\"CLASS\" width=\"200px\" height=\"200px\""
        + " viewBox=\"0 0 200 200\" style=\"width:200px;height:200px;background:#FFFFFF;\"><g>"
        + entity("ent0001", "A", 10, 10) + entity("ent0002", "B", bx, 100)
        + "<g class=\"link\" data-entity-1=\"ent0001\" data-entity-2=\"ent0002\" id=\"lnk3\">"
        + "<path d=\"M40,40 L" + (bx + 30) + ",100\" style=\"stroke:#181818;stroke-width:1;\" fill=\"none\"/></g></g></svg>";
    Path f = Files.createTempFile(tmp, "g", ".svg");
    Files.writeString(f, svg);
    return SvgExtractor.extract(f);
  }

  /**
   * The official draws B straight under A. Read as a top-to-bottom diagram that is the main direction and says
   * nothing about the sideways offset of ours; read as a left-to-right diagram (declared) A and B are on one rank and
   * ours, with B 50 to the right, has left that rank.
   */
  @Test
  void theDeclaredDirectionSetsTheRankAxis() throws Exception {
    SvgModel off = drawing(10);
    SvgModel ours = drawing(60);
    ModelComparator mc = new ModelComparator(Tolerances.defaults());
    TierResult inferred = mc.geometry(Family.GRAPH, off, ours);
    assertTrue(inferred.pass, inferred.issues.toString());
    assertTrue(String.valueOf(inferred.metrics.get("rankAxis")).contains("top to bottom (inferred)"));
    TierResult topDown = mc.geometry(Family.GRAPH, off, ours, Boolean.FALSE);
    assertTrue(topDown.pass, topDown.issues.toString());
    assertTrue(String.valueOf(topDown.metrics.get("rankAxis")).contains("top to bottom (declared)"));
    TierResult leftRight = mc.geometry(Family.GRAPH, off, ours, Boolean.TRUE);
    assertFalse(leftRight.pass);
    assertTrue(leftRight.issues.stream().anyMatch(s -> s.startsWith("same rank in official, not in ours")),
        leftRight.issues.toString());
    assertTrue(String.valueOf(leftRight.metrics.get("rankAxis")).contains("left to right (declared)"));
    var evidence = (Map<?, ?>) inferred.metrics.get("direction");
    assertEquals("inferred", evidence.get("source"));
    assertEquals(1, evidence.get("linkCount"));
    assertEquals(0.0, evidence.get("horizontalSpan"));
    assertEquals("TB", evidence.get("axis"));
    assertEquals("LR", evidence.get("alternativeAxis"));
    assertEquals(leftRight.pass, evidence.get("t2UnderAlternative"));
    assertEquals(1L, evidence.get("sameRankViolationsUnderAlternative"));
    var declared = (Map<?, ?>) leftRight.metrics.get("direction");
    assertEquals("left to right direction", declared.get("declaration"));
    assertEquals(topDown.pass, declared.get("t2UnderAlternative"));
    assertEquals(1, declared.get("sameRankViolations"));
  }

  /** With nothing declared the axis still comes from the links, as before. */
  @Test
  void withoutADeclarationTheLinksDecide() throws Exception {
    // official: B beside A (a mostly horizontal link) reads left to right
    SvgModel off = drawingSideways(40);
    ModelComparator mc = new ModelComparator(Tolerances.defaults());
    TierResult r = mc.geometry(Family.GRAPH, off, off);
    assertTrue(r.pass, r.issues.toString());
    assertTrue(String.valueOf(r.metrics.get("rankAxis")).contains("left to right (inferred)"));
    // a declaration overrides what the geometry suggests
    TierResult d = mc.geometry(Family.GRAPH, off, off, Boolean.FALSE);
    assertTrue(String.valueOf(d.metrics.get("rankAxis")).contains("top to bottom (declared)"));
  }

  private SvgModel drawingSideways(double by) throws Exception {
    String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" data-diagram-type=\"CLASS\" width=\"200px\" height=\"200px\""
        + " viewBox=\"0 0 200 200\" style=\"width:200px;height:200px;background:#FFFFFF;\"><g>"
        + entity("ent0001", "A", 10, 10) + entity("ent0002", "B", 110, by)
        + "<g class=\"link\" data-entity-1=\"ent0001\" data-entity-2=\"ent0002\" id=\"lnk3\">"
        + "<path d=\"M70,25 L110," + (by + 15) + "\" style=\"stroke:#181818;stroke-width:1;\" fill=\"none\"/></g></g></svg>";
    Path f = Files.createTempFile(tmp, "g", ".svg");
    Files.writeString(f, svg);
    return SvgExtractor.extract(f);
  }
}
