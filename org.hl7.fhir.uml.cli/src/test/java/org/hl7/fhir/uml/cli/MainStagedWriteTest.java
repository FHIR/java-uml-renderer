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

import static org.hl7.fhir.uml.cli.CliFiles.TEMPORARY;
import static org.hl7.fhir.uml.cli.CliFiles.ignoresCase;
import static org.hl7.fhir.uml.cli.CliFiles.images;
import static org.hl7.fhir.uml.cli.CliFiles.listing;
import static org.hl7.fhir.uml.cli.CliFiles.source;
import static org.hl7.fhir.uml.cli.CliFiles.temporaryFiles;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.hl7.fhir.uml.cli.CliFiles.Ops;
import org.hl7.fhir.uml.cli.CliFiles.Outcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The staged write of the command line through the file-operations seam (docs/spec/image-names.md 8.4 and 8.6):
 * every failure path, with the files on disk (temporary files included), the diagnostics in order, the exit status,
 * and the run's entry for the key as a following write to the same key sees it.
 *
 * <p>
 * Most tests render {@code one.puml} ({@code Flow}), {@code two.puml} ({@code flow}) and {@code three.puml}
 * ({@code flow} or {@code FLOW}) into {@code out}, and make {@code two.puml}'s write fail at a chosen call.
 */
class MainStagedWriteTest {

  private static final String INJECTED = "injected";
  private static final String REPLACES_FLOW = "replaces Flow.svg from one.puml;"
      + " the names differ only in case or Unicode normalisation";

  @TempDir
  Path dir;
  private Path out;
  private Path one;
  private Path two;
  private final Ops ops = new Ops();
  /** The bytes {@code one.puml}'s commit wrote to {@code Flow.svg}. */
  private final AtomicReference<byte[]> oneBytes = new AtomicReference<>();
  /** The placeholder of the latest set-aside of {@code Flow.svg} or {@code flow.svg}. */
  private final AtomicReference<Path> placeholder = new AtomicReference<>();
  /** The bytes of {@code Flow.svg} when three's write starts (see {@link #snapshotBeforeThree}). */
  private final AtomicReference<byte[]> flowBeforeThree = new AtomicReference<>();

  @BeforeEach
  void sources() throws IOException {
    out = dir.resolve("out");
    one = source(dir, "one.puml", "Flow");
    two = source(dir, "two.puml", "flow");
  }

  private Outcome render(Path... files) {
    return CliFiles.render(dir, ops, out, files);
  }

  /** Records what one's commit wrote and each set-aside's placeholder, then runs the test's own hook. */
  private void after(Ops.Hook hook) {
    ops.after = c -> {
      if (c.is("move", "T", "Flow.svg") && oneBytes.get() == null) {
        oneBytes.set(Files.readAllBytes(c.b()));
      }
      if (c.is("move", "Flow.svg", "T") || c.is("move", "flow.svg", "T")) {
        placeholder.set(c.b());
      }
      hook.run(c);
    };
  }

  private static IOException injected() {
    return new IOException(INJECTED);
  }

  /** {@code Flow.svg} still holds one's image, byte for byte. */
  private void assertFlowIntact() throws IOException {
    assertArrayEquals(oneBytes.get(), Files.readAllBytes(out.resolve("Flow.svg")));
  }

  /** {@code three.puml} ({@code flow}) sets {@code Flow.svg} aside and names it: the entry is still one's. */
  private void assertEntryStillOnes(Outcome r, int threeLine) throws IOException {
    assertEquals("three.puml: warning: flow.svg " + REPLACES_FLOW, r.lines().get(threeLine));
    assertEquals(1, ops.count("move", "Flow.svg", "T"), ops.calls.toString());
    assertEquals(List.of("flow.svg"), listing(out));
    assertEquals("image of three 1", images(out.resolve("flow.svg")));
  }

  @Test
  void readingTheTargetsAttributesFails() throws IOException {
    AtomicBoolean failed = new AtomicBoolean();
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("readAttributes", "flow.svg", null) && !failed.getAndSet(true)) {
        throw injected();
      }
    };
    Path three = source(dir, "three.puml", "flow");
    Outcome r = render(one, two, three);
    assertEquals("two.puml: error: cannot write flow.svg: cannot read the attributes of out/flow.svg: injected",
        r.lines().get(0));
    assertEquals(1, r.status());
    assertEquals(3, ops.count("createNew", "T", null), "one's T, then three's T and placeholder: none for two");
    assertEntryStillOnes(r, 1);
    assertEquals(2, r.lines().size(), r.lines().toString());
  }

  @Test
  void hashingTheEarlierSpellingFails() throws IOException {
    AtomicBoolean failed = new AtomicBoolean();
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("openForReading", "Flow.svg", null) && !failed.getAndSet(true)) {
        throw injected();
      }
    };
    Path three = source(dir, "three.puml", "flow");
    Outcome r = render(one, two, three);
    assertEquals("two.puml: error: cannot write flow.svg: cannot read out/Flow.svg: injected", r.lines().get(0));
    assertEquals(1, r.status());
    assertEquals(3, ops.count("createNew", "T", null), "one's T, then three's T and placeholder: none for two");
    assertEntryStillOnes(r, 1);
  }

  /** Fails two's write at a step-3 call, then checks nothing is left and the entry is unchanged. */
  private void stepThreeFails(Ops.Hook before, String reason) throws IOException {
    after(c -> {
    });
    ops.before = before;
    Path three = source(dir, "three.puml", "flow");
    List<String> afterTwo = new ArrayList<>();
    AtomicBoolean seen = new AtomicBoolean();
    Ops.Hook inner = ops.before;
    ops.before = c -> {
      if (c.is("readAttributes", "flow.svg", null) && seen.get() && afterTwo.isEmpty()) {
        afterTwo.addAll(listing(out));
      }
      if (c.is("readAttributes", "flow.svg", null)) {
        seen.set(true);
      }
      inner.run(c);
    };
    Outcome r = render(one, two, three);
    assertEquals("two.puml: error: cannot write flow.svg: " + reason, r.lines().get(0));
    assertEquals(1, r.status());
    assertEquals(List.of("Flow.svg"), afterTwo, "no temporary file is left after two's write");
    assertEntryStillOnes(r, 1);
    assertEquals(2, r.lines().size(), r.lines().toString());
  }

  @Test
  void creatingTheTemporaryFileFails() throws IOException {
    AtomicBoolean failed = new AtomicBoolean();
    stepThreeFails(c -> {
      if (c.is("createNew", "T", null) && oneBytes.get() != null && !failed.getAndSet(true)) {
        throw injected();
      }
    }, "cannot create out/" + TEMPORARY + ": injected");
  }

  @Test
  void writingTheTemporaryFileFails() throws IOException {
    AtomicBoolean failed = new AtomicBoolean();
    stepThreeFails(c -> {
      if (c.is("write", "T", null) && oneBytes.get() != null && !failed.getAndSet(true)) {
        throw injected();
      }
    }, "cannot write out/" + TEMPORARY + ": injected");
    assertEquals(2, ops.count("delete", "T", null), "two's T, then three's placeholder, and nothing else");
  }

  @Test
  void everyTemporaryNameIsTaken() throws IOException {
    int[] collisions = {0};
    stepThreeFails(c -> {
      if (c.is("createNew", "T", null) && oneBytes.get() != null && collisions[0] < ImageWriter.TEMPORARY_ATTEMPTS) {
        collisions[0]++;
        throw new FileAlreadyExistsException(c.a().toString());
      }
    }, "cannot create a temporary file in out: 10 random names were all taken");
    assertEquals(10, collisions[0]);
  }

  @Test
  void creatingThePlaceholderFails() throws IOException {
    after(c -> {
    });
    ops.before = c -> {
      // createNew 1 is one's T, 2 is two's T, 3 is two's placeholder
      if (c.is("createNew", "T", null) && ops.count("createNew", "T", null) == 3) {
        throw injected();
      }
    };
    Path three = source(dir, "three.puml", "flow");
    List<String> afterTwo = snapshotBeforeThree(three);
    Outcome r = render(one, two, three);
    assertEquals("two.puml: error: cannot write flow.svg: cannot create out/" + TEMPORARY + ": injected",
        r.lines().get(0));
    assertEquals(1, r.status());
    assertEquals(List.of("Flow.svg"), afterTwo, "T is deleted");
    assertArrayEquals(oneBytes.get(), flowBeforeThree.get(), "Flow.svg is intact");
    assertEntryStillOnes(r, 1);
  }

  /** Records the listing of {@code out} when three's write starts (its first call is reading flow.svg's attributes). */
  private List<String> snapshotBeforeThree(Path three) {
    List<String> listing = new ArrayList<>();
    Ops.Hook inner = ops.before;
    int[] flowReads = {0};
    ops.before = c -> {
      // two's write reads flow.svg once before it fails; three's first call is the second read
      if (c.is("readAttributes", "flow.svg", null) && ++flowReads[0] == 2) {
        listing.addAll(listing(out));
        flowBeforeThree.set(Files.readAllBytes(out.resolve("Flow.svg")));
      }
      inner.run(c);
    };
    return listing;
  }

  @Test
  void theEarlierSpellingChangesBeforeTheSetAside() throws IOException {
    after(c -> {
      if (c.is("createNew", "T", null) && ops.count("createNew", "T", null) == 3) {
        Files.write(out.resolve("Flow.svg"), new byte[] {'!'}, StandardOpenOption.APPEND);
      }
    });
    Path three = source(dir, "three.puml", "flow");
    Outcome r = render(one, two, three);
    assertEquals(List.of("two.puml: error: cannot write flow.svg: out/Flow.svg was changed after this run wrote it",
        "three.puml: error: cannot write flow.svg: out/Flow.svg was changed after this run wrote it"), r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of("Flow.svg"), listing(out), "T and the placeholder are deleted");
    byte[] changed = Files.readAllBytes(out.resolve("Flow.svg"));
    assertEquals('!', changed[changed.length - 1]);
  }

  @Test
  void thePlaceholderChangesBeforeTheSetAside() throws IOException {
    AtomicReference<Path> grown = new AtomicReference<>();
    after(c -> {
      if (c.is("createNew", "T", null) && ops.count("createNew", "T", null) == 3) {
        Files.write(c.a(), new byte[] {'!'});
        grown.set(c.a());
      }
    });
    Path three = source(dir, "three.puml", "flow");
    Outcome r = render(one, two, three);
    String b = "out/" + grown.get().getFileName();
    assertEquals("two.puml: error: cannot write flow.svg: " + CliFiles.shorten(dir, grown.get().toString())
        + " is no longer the placeholder this run created", r.lines().get(0));
    assertEquals("two.puml: warning: " + CliFiles.shorten(dir, grown.get().toString())
        + " is no longer the empty placeholder; it is left in place", r.lines().get(1));
    assertEquals("three.puml: warning: flow.svg " + REPLACES_FLOW, r.lines().get(2));
    assertEquals(3, r.lines().size(), r.lines().toString());
    assertEquals(1, r.status());
    assertEquals(List.of(TEMPORARY, "flow.svg"), listing(out));
    assertArrayEquals(new byte[] {'!'}, Files.readAllBytes(dir.resolve(b)));
    assertEquals("image of three 1", images(out.resolve("flow.svg")));
  }

  @Test
  void theSetAsideMoveFails() throws IOException {
    AtomicBoolean failed = new AtomicBoolean();
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("move", "Flow.svg", "T") && !failed.getAndSet(true)) {
        throw injected();
      }
    };
    Path three = source(dir, "three.puml", "flow");
    List<String> afterTwo = snapshotBeforeThree(three);
    Outcome r = render(one, two, three);
    assertEquals("two.puml: error: cannot write flow.svg: cannot move out/Flow.svg to out/" + TEMPORARY
        + ": injected", r.lines().get(0));
    assertEquals(1, r.status());
    assertEquals(List.of("Flow.svg"), afterTwo, "the placeholder and T are deleted");
    assertArrayEquals(oneBytes.get(), flowBeforeThree.get(), "Flow.svg is intact");
    // three's write then sets Flow.svg aside: the entry is unchanged
    assertEquals("three.puml: warning: flow.svg " + REPLACES_FLOW, r.lines().get(1));
    assertEquals(List.of("flow.svg"), listing(out));
  }

  @Test
  void aFailedCommitIsUndoneAndTheEntryStays() throws IOException {
    // C13
    List<String> afterTwo = new ArrayList<>();
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("move", "T", "flow.svg")) {
        assertArrayEquals(oneBytes.get(), Files.readAllBytes(placeholder.get()), "the placeholder holds one's image");
        throw injected();
      }
      if (c.is("readAttributes", "FLOW.svg", null) && afterTwo.isEmpty()) {
        afterTwo.addAll(listing(out));
        assertFlowIntact();
      }
    };
    Path three = source(dir, "three.puml", "FLOW");
    Outcome r = render(one, two, three);
    assertEquals(List.of("two.puml: error: cannot write flow.svg: cannot move out/" + TEMPORARY
        + " to out/flow.svg: injected", "three.puml: warning: FLOW.svg " + REPLACES_FLOW), r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of("Flow.svg"), afterTwo, "Flow.svg is back and no temporary file is left");
    assertEquals(List.of("FLOW.svg"), listing(out));
    assertEquals("image of three 1", images(out.resolve("FLOW.svg")));
  }

  @Test
  void aFailedCleanupDoesNotSkipTheRestore() throws IOException {
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("move", "T", "flow.svg")) {
        throw injected();
      }
      if (c.is("delete", "T", null) && !c.a().equals(placeholder.get())) {
        throw new IOException("delete " + INJECTED);
      }
    };
    Outcome r = render(one, two);
    assertEquals(List.of("two.puml: error: cannot write flow.svg: cannot move out/" + TEMPORARY
        + " to out/flow.svg: injected",
        "two.puml: warning: cannot remove the temporary file out/" + TEMPORARY + ": delete injected"), r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of(TEMPORARY, "Flow.svg"), listing(out));
    assertFlowIntact();
    Path staged = temporaryFiles(out).get(0);
    assertTrue(images(staged).equals("image of two 1"), "T, with two's image, is left");
  }

  @Test
  void aFailedRestoreKeepsTheEarlierImageInThePlaceholder() throws IOException {
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("move", "T", "flow.svg") && !c.a().equals(placeholder.get()) && ops.count("move", "T", "flow.svg") == 1) {
        Files.writeString(out.resolve("Flow.svg"), "intruder");
        throw injected();
      }
    };
    Path three = source(dir, "three.puml", "flow");
    AtomicReference<List<String>> afterTwo = new AtomicReference<>();
    AtomicReference<String> intruderAtThree = new AtomicReference<>();
    Ops.Hook inner = ops.before;
    int[] flowReads = {0};
    ops.before = c -> {
      if (c.is("readAttributes", "flow.svg", null) && ++flowReads[0] == 2) {
        afterTwo.set(listing(out));
        // the restore did not replace the file that appeared at Q, also where the volume ignores case
        intruderAtThree.set(Files.readString(out.resolve("Flow.svg")));
      }
      inner.run(c);
    };
    Outcome r = render(one, two, three);
    Path b = placeholder.get();
    String shortB = CliFiles.shorten(dir, b.toString());
    assertEquals(List.of("two.puml: error: cannot write flow.svg: cannot move out/" + TEMPORARY
        + " to out/flow.svg: injected",
        "two.puml: error: the earlier image Flow.svg is kept in " + shortB + ": cannot move " + shortB
            + " to out/Flow.svg: the file already exists",
        "three.puml: warning: flow.svg " + REPLACES_FLOW), r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of(TEMPORARY, "Flow.svg"), afterTwo.get());
    assertEquals("intruder", intruderAtThree.get());
    assertArrayEquals(oneBytes.get(), Files.readAllBytes(b), "the placeholder keeps one's image");
    // three's write sets nothing aside and leaves the placeholder alone
    assertEquals(1, ops.count("move", "Flow.svg", "T"));
    List<Ops.Call> afterRestore = ops.calls.subList(restoreIndex() + 1, ops.calls.size());
    assertFalse(afterRestore.stream().anyMatch(c -> c.a().equals(b) || b.equals(c.b())), afterRestore.toString());
    assertArrayEquals(oneBytes.get(), Files.readAllBytes(b));
    List<String> files = listing(out);
    if (ignoresCase(out)) {
      // the commit lands on the intruder's name, which the file system treats as flow.svg (rule 5)
      assertEquals(2, files.size(), files.toString());
      String flow = files.stream().filter(f -> f.equalsIgnoreCase("flow.svg")).findFirst().orElseThrow();
      assertEquals("image of three 1", images(out.resolve(flow)));
    } else {
      assertEquals(List.of(TEMPORARY, "Flow.svg", "flow.svg"), files);
      assertEquals("intruder", Files.readString(out.resolve("Flow.svg")));
      assertEquals("image of three 1", images(out.resolve("flow.svg")));
    }
  }

  private int restoreIndex() {
    for (int i = 0; i < ops.calls.size(); i++) {
      if (ops.calls.get(i).is("move", "T", "Flow.svg") && ops.calls.get(i).a().equals(placeholder.get())) {
        return i;
      }
    }
    throw new AssertionError("no restore in " + ops.calls);
  }

  @Test
  void noAttributeReadFollowsARestore() throws IOException {
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("move", "T", "flow.svg")) {
        throw injected();
      }
    };
    Outcome r = render(one, two);
    assertEquals(1, r.lines().size(), r.lines().toString());
    assertEquals(1, r.status());
    int restore = restoreIndex();
    assertEquals(List.of(), ops.calls.subList(restore + 1, ops.calls.size()).stream()
        .filter(c -> c.op().equals("readAttributes")).toList());
    assertEquals(List.of("Flow.svg"), listing(out));
    assertFlowIntact();
  }

  @Test
  void aFailedKeyReadAfterTheCommitIsAWarning() throws IOException {
    AtomicBoolean committed = new AtomicBoolean();
    after(c -> {
      if (c.is("move", "T", "flow.svg")) {
        committed.set(true);
      }
    });
    ops.before = c -> {
      if (c.is("readAttributes", "flow.svg", null) && committed.getAndSet(false)) {
        throw injected();
      }
    };
    Path three = source(dir, "three.puml", "FLOW");
    Outcome r = render(one, two, three);
    assertEquals(List.of("two.puml: warning: cannot read the file key of out/flow.svg: injected",
        "two.puml: warning: flow.svg " + REPLACES_FLOW,
        "three.puml: warning: FLOW.svg replaces flow.svg from two.puml;"
            + " the names differ only in case or Unicode normalisation"), r.lines());
    assertEquals(0, r.status());
    // two's placeholder was deleted, and three set flow.svg aside on the SHA-256 alone
    assertEquals(1, ops.count("move", "flow.svg", "T"));
    assertEquals(List.of("FLOW.svg"), listing(out));
    assertEquals("image of three 1", images(out.resolve("FLOW.svg")));
  }

  @Test
  void aFailedDeleteOfThePlaceholderIsAWarning() throws IOException {
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("delete", "T", null) && c.a().equals(placeholder.get())) {
        throw injected();
      }
    };
    Outcome r = render(one, two);
    String b = CliFiles.shorten(dir, placeholder.get().toString());
    assertEquals(List.of("two.puml: warning: cannot remove the temporary file " + b + ": injected",
        "two.puml: warning: flow.svg " + REPLACES_FLOW), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of(TEMPORARY, "flow.svg"), listing(out));
    assertEquals("image of two 1", images(out.resolve("flow.svg")));
    assertArrayEquals(oneBytes.get(), Files.readAllBytes(placeholder.get()));
  }

  @Test
  void anIoErrorWhileCheckingThePlaceholderLeavesIt() throws IOException {
    AtomicBoolean failed = new AtomicBoolean();
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("openForReading", "T", null) && c.a().equals(placeholder.get()) && !failed.getAndSet(true)) {
        throw injected();
      }
    };
    Path three = source(dir, "three.puml", "FLOW");
    Outcome r = render(one, two, three);
    List<String> lines = r.lines();
    assertEquals("two.puml: warning: cannot check the temporary file out/" + TEMPORARY
        + ": injected; it is left in place", lines.get(0));
    assertEquals("two.puml: warning: flow.svg " + REPLACES_FLOW, lines.get(1));
    // the new entry is two's: three sets flow.svg aside and names it
    assertEquals("three.puml: warning: FLOW.svg replaces flow.svg from two.puml;"
        + " the names differ only in case or Unicode normalisation", lines.get(2));
    assertEquals(0, r.status());
    assertTrue(listing(out).contains("FLOW.svg"));
    assertTrue(listing(out).contains(TEMPORARY), "two's placeholder, with one's image, is left");
  }

  @Test
  void aPlaceholderThatChangedAfterTheSetAsideIsLeft() throws IOException {
    after(c -> {
      if (c.is("move", "T", "flow.svg") && placeholder.get() != null) {
        Files.write(placeholder.get(), new byte[] {'!'}, StandardOpenOption.APPEND);
      }
    });
    Path three = source(dir, "three.puml", "FLOW");
    Outcome r = render(one, two, three);
    Path kept = ops.calls.stream().filter(c -> c.is("move", "Flow.svg", "T")).findFirst().orElseThrow().b();
    String b = CliFiles.shorten(dir, kept.toString());
    assertEquals("two.puml: warning: " + b + " changed while this run held it; it is left in place", r.lines().get(0));
    assertEquals("two.puml: warning: flow.svg " + REPLACES_FLOW, r.lines().get(1));
    assertEquals(0, r.status());
    byte[] bytes = Files.readAllBytes(kept);
    assertEquals('!', bytes[bytes.length - 1]);
    assertFalse(ops.calls.stream().anyMatch(c -> c.op().equals("move") && c.a().equals(kept)),
        "nothing is moved back to Flow.svg");
    // the new entry is two's
    assertEquals("three.puml: warning: FLOW.svg replaces flow.svg from two.puml;"
        + " the names differ only in case or Unicode normalisation", r.lines().get(2));
    assertTrue(Files.exists(kept), "three's write leaves two's changed placeholder alone");
  }

  @Test
  void aSameByteSwapWithoutFileKeysIsMovedAndDeleted() throws IOException {
    ops.noFileKeys = true;
    after(c -> {
    });
    ops.before = c -> {
      // before step 4 of two's write: replace Flow.svg by another file with the same bytes
      if (c.is("createNew", "T", null) && ops.count("createNew", "T", null) == 3) {
        Path flow = out.resolve("Flow.svg");
        byte[] bytes = Files.readAllBytes(flow);
        Files.delete(flow);
        Files.write(flow, bytes);
      }
    };
    Outcome r = render(one, two);
    assertEquals(List.of("two.puml: warning: flow.svg " + REPLACES_FLOW), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("flow.svg"), listing(out));
    assertEquals("image of two 1", images(out.resolve("flow.svg")));
  }

  @Test
  void anEarlierSpellingChangedBetweenTwoWritesIsNotTouched() throws IOException {
    // C12
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("readAttributes", "flow.svg", null)) {
        Files.write(out.resolve("Flow.svg"), new byte[] {'!'}, StandardOpenOption.APPEND);
      }
    };
    Outcome r = render(one, two);
    assertEquals(List.of("two.puml: error: cannot write flow.svg: out/Flow.svg was changed after this run wrote it"),
        r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of("Flow.svg"), listing(out), "no flow.svg and no temporary file");
    byte[] changed = Files.readAllBytes(out.resolve("Flow.svg"));
    assertEquals('!', changed[changed.length - 1]);
    assertEquals(0, ops.count("createNew", "T", null) - 1, "two's write created no temporary file");
  }

  @Test
  void aFileThatWasThereUnderTheExactNameIsReplacedByTheCommit() throws IOException {
    // C18
    Files.createDirectories(out);
    Files.writeString(out.resolve("flow.svg"), "old flow");
    boolean ignoresCase = ignoresCase(out);
    List<String> afterOne = new ArrayList<>();
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("readAttributes", "flow.svg", null) && afterOne.isEmpty()) {
        afterOne.addAll(listing(out));
      }
    };
    Outcome r = render(one, two);
    assertEquals(List.of("two.puml: warning: flow.svg " + REPLACES_FLOW), r.lines());
    assertEquals(0, r.status());
    List<String> files = listing(out);
    if (ignoresCase) {
      // one's commit replaced the old file (rule 5); then two's write set one's file aside
      assertEquals(1, afterOne.size(), afterOne.toString());
      assertEquals(1, files.size(), files.toString());
      assertTrue(files.get(0).equalsIgnoreCase("flow.svg"), files.toString());
      assertEquals("image of two 1", images(out.resolve(files.get(0))));
    } else {
      assertEquals(List.of("Flow.svg", "flow.svg"), afterOne);
      assertEquals(List.of("flow.svg"), files);
      assertEquals("image of two 1", images(out.resolve("flow.svg")));
    }
    assertNotNull(oneBytes.get());
  }

  @Test
  void closingTheTemporaryFileFails() throws IOException {
    AtomicBoolean failed = new AtomicBoolean();
    after(c -> {
      // the channel is closed; only the report of the close fails
      if (c.is("close", "T", null) && oneBytes.get() != null && !failed.getAndSet(true)) {
        throw injected();
      }
    });
    Path three = source(dir, "three.puml", "flow");
    List<String> afterTwo = snapshotBeforeThree(three);
    Outcome r = render(one, two, three);
    assertEquals("two.puml: error: cannot write flow.svg: cannot close out/" + TEMPORARY + ": injected",
        r.lines().get(0));
    assertEquals(1, r.status());
    assertEquals(List.of("Flow.svg"), afterTwo, "T is deleted");
    assertArrayEquals(oneBytes.get(), flowBeforeThree.get(), "Flow.svg is intact");
    assertEntryStillOnes(r, 1);
    assertEquals(2, r.lines().size(), r.lines().toString());
  }

  @Test
  void closingThePlaceholderFails() throws IOException {
    AtomicReference<Path> created = new AtomicReference<>();
    after(c -> {
      if (c.is("createNew", "T", null) && ops.count("createNew", "T", null) == 3) {
        created.set(c.a());
      }
      if (c.is("close", "T", null) && c.a().equals(created.get())) {
        throw injected();
      }
    });
    Path three = source(dir, "three.puml", "flow");
    List<String> afterTwo = snapshotBeforeThree(three);
    Outcome r = render(one, two, three);
    assertEquals("two.puml: error: cannot write flow.svg: cannot close out/" + TEMPORARY + ": injected",
        r.lines().get(0));
    assertEquals(1, r.status());
    assertEquals(List.of("Flow.svg"), afterTwo, "T and the placeholder are deleted");
    assertArrayEquals(oneBytes.get(), flowBeforeThree.get(), "Flow.svg is intact");
    assertEntryStillOnes(r, 1);
    assertEquals(2, r.lines().size(), r.lines().toString());
  }

  @Test
  void aTemporaryFileWhoseModeForbidsWritingIsStillWritten() throws IOException {
    // as under umask 0222: the staged file is written through the channel that created it, never reopened
    assumeTrue(Files.getFileStore(dir).supportsFileAttributeView(PosixFileAttributeView.class), "no POSIX modes");
    after(c -> {
      if (c.is("createNew", "T", null)) {
        Files.setPosixFilePermissions(c.a(), PosixFilePermissions.fromString("r--r--r--"));
      }
    });
    Outcome r = render(one, two);
    assertEquals(List.of("two.puml: warning: flow.svg " + REPLACES_FLOW), r.lines());
    assertEquals(0, r.status());
    assertEquals(List.of("flow.svg"), listing(out));
    assertEquals("image of two 1", images(out.resolve("flow.svg")));
    assertEquals(PosixFilePermissions.fromString("r--r--r--"), Files.getPosixFilePermissions(out.resolve("flow.svg")));
  }

  @Test
  void aFailedCommitWithNothingSetAsideKeepsTheFileThatWasThere() throws IOException {
    Files.createDirectories(out);
    Files.writeString(out.resolve("same.svg"), "old same");
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("move", "T", "same.svg")) {
        throw injected();
      }
    };
    Outcome r = render(source(dir, "one.puml", "same"));
    assertEquals(List.of("one.puml: error: cannot write same.svg: cannot move out/" + TEMPORARY
        + " to out/same.svg: injected"), r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of("same.svg"), listing(out), "T is deleted");
    assertEquals("old same", Files.readString(out.resolve("same.svg")));
  }

  @Test
  void aStepThreeFailureWhoseTemporaryFileCannotBeDeletedWarns() throws IOException {
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("write", "T", null) && oneBytes.get() != null) {
        throw injected();
      }
      if (c.is("delete", "T", null)) {
        throw new IOException("delete " + INJECTED);
      }
    };
    Outcome r = render(one, two);
    assertEquals(List.of("two.puml: error: cannot write flow.svg: cannot write out/" + TEMPORARY + ": injected",
        "two.puml: warning: cannot remove the temporary file out/" + TEMPORARY + ": delete injected"), r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of(TEMPORARY, "Flow.svg"), listing(out));
    assertFlowIntact();
  }

  @Test
  void readingThePlaceholdersKeyFails() throws IOException {
    AtomicReference<Path> created = new AtomicReference<>();
    AtomicBoolean failed = new AtomicBoolean();
    after(c -> {
      if (c.is("createNew", "T", null) && ops.count("createNew", "T", null) == 3) {
        created.set(c.a());
      }
    });
    ops.before = c -> {
      if (c.is("readAttributes", "T", null) && c.a().equals(created.get()) && !failed.getAndSet(true)) {
        throw injected();
      }
    };
    Path three = source(dir, "three.puml", "flow");
    List<String> afterTwo = snapshotBeforeThree(three);
    Outcome r = render(one, two, three);
    assertEquals("two.puml: error: cannot write flow.svg: cannot read the attributes of out/" + TEMPORARY
        + ": injected", r.lines().get(0));
    assertEquals(1, r.status());
    boolean keys = Files.readAttributes(dir, BasicFileAttributes.class).fileKey() != null;
    if (keys) {
      // a key that was never recorded cannot be matched, so the placeholder is left, without saying it changed
      assertEquals("two.puml: warning: cannot check the temporary file out/" + TEMPORARY
          + ": its file key could not be read; it is left in place", r.lines().get(1));
      assertEquals(List.of(TEMPORARY, "Flow.svg"), afterTwo);
      assertEquals(0, Files.size(created.get()));
    } else {
      assertEquals(List.of("Flow.svg"), afterTwo);
    }
    assertArrayEquals(oneBytes.get(), flowBeforeThree.get(), "Flow.svg is intact");
    if (keys) {
      // three sets Flow.svg aside (the entry is still one's) and leaves two's placeholder alone
      assertEquals("three.puml: warning: flow.svg " + REPLACES_FLOW, r.lines().get(2));
      assertEquals(1, ops.count("move", "Flow.svg", "T"));
      assertEquals(List.of(TEMPORARY, "flow.svg"), listing(out));
      assertTrue(Files.exists(created.get()));
      assertEquals("image of three 1", images(out.resolve("flow.svg")));
    } else {
      assertEntryStillOnes(r, 1);
    }
  }

  @Test
  void anUnexpectedRuntimeFailureStillCleansUp() throws IOException {
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("write", "T", null) && oneBytes.get() != null) {
        throw new IllegalStateException("boom");
      }
    };
    Outcome r = render(one, two);
    assertEquals(List.of("two.puml: error: cannot write flow.svg: unexpected error:"
        + " java.lang.IllegalStateException: boom"), r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of("Flow.svg"), listing(out), "T is deleted");
    assertFlowIntact();
  }

  @Test
  void aRuntimeFailureDeletingTDoesNotSkipTheRestore() throws IOException {
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("move", "T", "flow.svg")) {
        throw injected();
      }
      if (c.is("delete", "T", null) && !c.a().equals(placeholder.get())) {
        throw new SecurityException("no delete");
      }
    };
    Outcome r = render(one, two);
    assertEquals(List.of("two.puml: error: cannot write flow.svg: cannot move out/" + TEMPORARY
        + " to out/flow.svg: injected", "two.puml: warning: cannot remove the temporary file out/" + TEMPORARY
        + ": java.lang.SecurityException: no delete"), r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of(TEMPORARY, "Flow.svg"), listing(out));
    assertFlowIntact();
  }

  @Test
  void aRuntimeFailureOfTheRestoreKeepsTheImageInThePlaceholder() throws IOException {
    after(c -> {
    });
    ops.before = c -> {
      if (c.is("move", "T", "flow.svg") && ops.count("move", "T", "flow.svg") == 1) {
        throw injected();
      }
      if (c.is("move", "T", "Flow.svg") && c.a().equals(placeholder.get())) {
        throw new SecurityException("no restore");
      }
    };
    Path three = source(dir, "three.puml", "flow");
    Outcome r = render(one, two, three);
    Path b = placeholder.get();
    String shortB = CliFiles.shorten(dir, b.toString());
    assertEquals(List.of("two.puml: error: cannot write flow.svg: cannot move out/" + TEMPORARY
        + " to out/flow.svg: injected",
        "two.puml: error: the earlier image Flow.svg is kept in " + shortB + ": cannot move " + shortB
            + " to out/Flow.svg: java.lang.SecurityException: no restore",
        "three.puml: warning: flow.svg " + REPLACES_FLOW), r.lines());
    assertEquals(1, r.status());
    // the entry is kept aside: three sets nothing aside and leaves the placeholder alone
    assertEquals(1, ops.count("move", "Flow.svg", "T"));
    assertArrayEquals(oneBytes.get(), Files.readAllBytes(b));
    assertEquals(List.of(TEMPORARY, "flow.svg"), listing(out));
    assertEquals("image of three 1", images(out.resolve("flow.svg")));
  }

  @Test
  void aRuntimeFailureReadingTheKeyAfterTheCommitIsAWarning() throws IOException {
    AtomicBoolean committed = new AtomicBoolean();
    after(c -> {
      if (c.is("move", "T", "flow.svg")) {
        committed.set(true);
      }
    });
    ops.before = c -> {
      if (c.is("readAttributes", "flow.svg", null) && committed.getAndSet(false)) {
        throw new SecurityException(INJECTED);
      }
    };
    Path three = source(dir, "three.puml", "FLOW");
    Outcome r = render(one, two, three);
    assertEquals(List.of("two.puml: warning: cannot read the file key of out/flow.svg:"
        + " java.lang.SecurityException: injected", "two.puml: warning: flow.svg " + REPLACES_FLOW,
        "three.puml: warning: FLOW.svg replaces flow.svg from two.puml;"
            + " the names differ only in case or Unicode normalisation"), r.lines());
    assertEquals(0, r.status());
    // step 6 ran (two's placeholder deleted) and the entry is two's, recorded without a key
    assertEquals(1, ops.count("move", "flow.svg", "T"));
    assertEquals(List.of("FLOW.svg"), listing(out));
    assertEquals("image of three 1", images(out.resolve("FLOW.svg")));
  }

  /** Fails the given reads (1-based) of two's placeholder's attributes. */
  private Outcome placeholderReadsFail(int... reads) throws IOException {
    AtomicReference<Path> created = new AtomicReference<>();
    int[] count = {0};
    after(c -> {
      if (c.is("createNew", "T", null) && ops.count("createNew", "T", null) == 3) {
        created.set(c.a());
      }
    });
    ops.before = c -> {
      if (c.is("readAttributes", "T", null) && c.a().equals(created.get())) {
        int n = ++count[0];
        for (int read : reads) {
          if (n == read) {
            throw injected();
          }
        }
      }
    };
    return render(one, two);
  }

  @Test
  void theRecheckOfThePlaceholderFailsWithAnIoError() throws IOException {
    // read 1 is the key, right after creating B; read 2 is the re-check before the move; read 3 is recovery's
    Outcome r = placeholderReadsFail(2);
    assertEquals(List.of("two.puml: error: cannot write flow.svg: cannot read the attributes of out/" + TEMPORARY
        + ": injected"), r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of("Flow.svg"), listing(out), "recovery found the empty placeholder and deleted it");
    assertFlowIntact();
  }

  @Test
  void aPlaceholderRecoveryCannotCheckIsLeftWithTheCause() throws IOException {
    Outcome r = placeholderReadsFail(2, 3);
    assertEquals(List.of("two.puml: error: cannot write flow.svg: cannot read the attributes of out/" + TEMPORARY
        + ": injected", "two.puml: warning: cannot check the temporary file out/" + TEMPORARY
        + ": injected; it is left in place"), r.lines());
    assertEquals(1, r.status());
    assertEquals(List.of(TEMPORARY, "Flow.svg"), listing(out));
    assertFlowIntact();
  }

  @Test
  void aRuntimeFailureCheckingThePlaceholderInRecoveryLeavesIt() throws IOException {
    // read 1 is B's key, read 2 the re-check before the move (an I/O error: step 4 fails), read 3 recovery's check
    AtomicReference<Path> created = new AtomicReference<>();
    int[] reads = {0};
    after(c -> {
      if (c.is("createNew", "T", null) && ops.count("createNew", "T", null) == 3) {
        created.set(c.a());
      }
    });
    ops.before = c -> {
      if (c.is("readAttributes", "T", null) && c.a().equals(created.get())) {
        int n = ++reads[0];
        if (n == 2) {
          throw injected();
        }
        if (n == 3) {
          throw new SecurityException("no check");
        }
      }
    };
    Path three = source(dir, "three.puml", "flow");
    Outcome r = render(one, two, three);
    assertEquals(List.of("two.puml: error: cannot write flow.svg: cannot read the attributes of out/" + TEMPORARY
        + ": injected", "two.puml: warning: cannot check the temporary file out/" + TEMPORARY
        + ": java.lang.SecurityException: no check; it is left in place",
        "three.puml: warning: flow.svg " + REPLACES_FLOW), r.lines());
    assertEquals(1, r.status());
    // the entry is still one's: three sets Flow.svg aside, and two's empty placeholder is left
    assertEquals(1, ops.count("move", "Flow.svg", "T"));
    assertEquals(List.of(TEMPORARY, "flow.svg"), listing(out));
    assertEquals(0, Files.size(created.get()));
    assertEquals("image of three 1", images(out.resolve("flow.svg")));
  }

  @Test
  void aRuntimeFailureCheckingThePlaceholderAfterTheCommitLeavesIt() throws IOException {
    AtomicBoolean committed = new AtomicBoolean();
    after(c -> {
      if (c.is("move", "T", "flow.svg")) {
        committed.set(true);
      }
    });
    ops.before = c -> {
      if (c.is("readAttributes", "T", null) && c.a().equals(placeholder.get()) && committed.getAndSet(false)) {
        throw new SecurityException("no check");
      }
    };
    Path three = source(dir, "three.puml", "FLOW");
    Outcome r = render(one, two, three);
    Path b = ops.calls.stream().filter(c -> c.is("move", "Flow.svg", "T")).findFirst().orElseThrow().b();
    String shortB = CliFiles.shorten(dir, b.toString());
    assertEquals(List.of("two.puml: warning: cannot check the temporary file " + shortB
        + ": java.lang.SecurityException: no check; it is left in place",
        "two.puml: warning: flow.svg " + REPLACES_FLOW,
        "three.puml: warning: FLOW.svg replaces flow.svg from two.puml;"
            + " the names differ only in case or Unicode normalisation"), r.lines());
    assertEquals(0, r.status());
    // two's placeholder, holding one's image, is left; the entry is two's, so three sets flow.svg aside
    assertArrayEquals(oneBytes.get(), Files.readAllBytes(b));
    assertEquals(1, ops.count("move", "flow.svg", "T"));
    assertEquals(List.of(TEMPORARY, "FLOW.svg"), listing(out));
    assertEquals("image of three 1", images(out.resolve("FLOW.svg")));
  }
}
