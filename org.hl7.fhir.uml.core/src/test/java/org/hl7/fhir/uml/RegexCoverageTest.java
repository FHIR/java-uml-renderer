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
package org.hl7.fhir.uml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.source.tree.ImportTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.tools.ToolProvider;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;
import org.junit.jupiter.api.Test;

class RegexCoverageTest {
  @Test
  void replacementsAndSplitsShareTheDeadlineAndLeaveUnscopedCallsUsable() {
    String text = "a".repeat(8_000);
    long past = System.nanoTime() - 1;
    assertThrows(Regex.Expired.class, () -> Regex.within(past, () -> Regex.replaceAll(text, "a+", "b")));
    assertThrows(Regex.Expired.class, () -> Regex.within(past, () -> Regex.split(text, "a+")));
    assertEquals("b", Regex.replaceAll(text, "a+", "b"));
  }

  @Test
  void expiryInsideAnActualRegexReportsTheBlockBudgetError() {
    String source = "\n@startuml\nparticipant A\nnote over A : " + "a".repeat(16_000) + "\n@enduml\n";
    assertBlockDeadline(source, Regex.class.getName() + "$Checked");
  }

  @Test
  void themedBlocksPollBeforeParsingTheThemeReference() {
    assertBlockDeadline("\n@startuml\n!theme plain from " + "a".repeat(8_000) + "\nclass A\n@enduml\n", "themeError");
  }

  private static void assertBlockDeadline(String source, String frame) {
    StackWalker walker = StackWalker.getInstance();
    AtomicBoolean expired = new AtomicBoolean();
    RenderResult result = LayoutClock.with(() -> {
      if (!expired.get() && walker.walk(frames -> frames.anyMatch(f ->
          f.getClassName().equals(frame) || f.getMethodName().equals(frame)))) {
        expired.set(true);
      }
      return System.nanoTime() + (expired.get() ? Duration.ofMinutes(1).toNanos() : 0);
    }, () -> UmlRenderer.builder().build().render(RenderRequest.of(source).sourceName("regex.puml")));
    assertTrue(expired.get());
    assertTrue(result.images().isEmpty());
    assertEquals(List.of(Issue.error("regex.puml", 2, "The layout time budget was exceeded")), result.issues());
  }

  @Test
  void coreRegexesEnterThroughTheDeadlineGuard() throws Exception {
    Path root = Path.of("src/main/java");
    if (!Files.isDirectory(root)) {
      root = Path.of("org.hl7.fhir.uml.core").resolve(root);
    }
    Path helper = root.resolve("org/hl7/fhir/uml/layout/Regex.java").toAbsolutePath().normalize();
    List<String> bypasses = new ArrayList<>();
    var compiler = ToolProvider.getSystemJavaCompiler();
    try (var files = Files.walk(root); var manager = compiler.getStandardFileManager(null, null, null)) {
      var sources = files.filter(path -> path.toString().endsWith(".java"))
          .filter(path -> !path.toAbsolutePath().normalize().equals(helper)).toList();
      assertTrue(sources.size() > 200);
      var task = (JavacTask) compiler.getTask(null, manager, null, List.of("-proc:none"), null,
          manager.getJavaFileObjectsFromPaths(sources));
      var positions = Trees.instance(task).getSourcePositions();
      for (var unit : task.parse()) {
        new TreeScanner<Void, Void>() {
          private void report(com.sun.source.tree.Tree node) {
            long offset = positions.getStartPosition(unit, node);
            bypasses.add(unit.getSourceFile().getName() + ":" + unit.getLineMap().getLineNumber(offset)
                + " " + node);
          }

          @Override
          public Void visitImport(ImportTree tree, Void unused) {
            if (tree.isStatic() && tree.getQualifiedIdentifier().toString().startsWith("java.util.regex.")) {
              report(tree);
            }
            return super.visitImport(tree, unused);
          }

          @Override
          public Void visitMethodInvocation(MethodInvocationTree tree, Void unused) {
            if (tree.getMethodSelect() instanceof MemberSelectTree select) {
              String receiver = select.getExpression().toString();
              int arity = tree.getArguments().size();
              if (bypasses(receiver, select.getIdentifier().toString(), arity)) {
                report(tree);
              }
            }
            return super.visitMethodInvocation(tree, unused);
          }

          @Override
          public Void visitMemberReference(MemberReferenceTree tree, Void unused) {
            if (bypasses(tree.getQualifierExpression().toString(), tree.getName().toString(), -1)) {
              report(tree);
            }
            return super.visitMemberReference(tree, unused);
          }
        }.scan(unit, null);
      }
    }
    assertTrue(bypasses.isEmpty(), () -> "Use the guarded regex helper:\n" + String.join("\n", bypasses));
  }

  private static boolean bypasses(String receiver, String method, int arity) {
    if (receiver.equals("Regex") || receiver.equals("org.hl7.fhir.uml.layout.Regex")) {
      return false;
    }
    return switch (method) {
      case "compile", "matcher", "asPredicate", "asMatchPredicate", "splitAsStream", "replaceAll", "replaceFirst" -> true;
      // Zero-argument matches/reset keep the matcher's existing guarded input.
      case "matches", "reset" -> arity != 0;
      // Zero-argument split is an activity model accessor; the three-argument BlockSplitter is a source parser.
      case "split" -> arity != 0 && !(arity == 3 && receiver.equals("BlockSplitter"));
      default -> false;
    };
  }
}
