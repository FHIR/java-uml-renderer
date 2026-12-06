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

import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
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
    var compiler = ToolProvider.getSystemJavaCompiler();
    try (var files = Files.walk(root); var manager = compiler.getStandardFileManager(null, null, null)) {
      var sources = files.filter(path -> path.toString().endsWith(".java")).toList();
      assertTrue(sources.size() > 200);
      var diagnostics = new DiagnosticCollector<JavaFileObject>();
      var task = (JavacTask) compiler.getTask(null, manager, diagnostics, List.of("-proc:none", "--release", "17"), null,
          manager.getJavaFileObjectsFromPaths(sources));
      List<String> bypasses = findBypasses(task, helper);
      assertTrue(diagnostics.getDiagnostics().stream().noneMatch(d -> d.getKind() == Diagnostic.Kind.ERROR),
          () -> diagnostics.getDiagnostics().toString());
      assertTrue(bypasses.isEmpty(), () -> "Use the guarded regex helper:\n" + String.join("\n", bypasses));
    }
  }

  @Test
  void theAuditResolvesRegexTypesAndOtherJdkEntryPoints() throws Exception {
    var sample = new SimpleJavaFileObject(URI.create("string:///Bypasses.java"), JavaFileObject.Kind.SOURCE) {
      @Override
      public CharSequence getCharContent(boolean ignoreEncodingErrors) {
        return """
            import java.nio.file.FileSystem;
            import java.util.Scanner;
            import java.util.function.Predicate;
            import java.util.regex.Pattern;
            class Bypasses {
              void bypass(Pattern Regex, String input, FileSystem files) {
                Regex.matcher(input);
                new Scanner(input).useDelimiter("a+");
                files.getPathMatcher("regex:a+");
                Predicate<String> matches = input::matches;
              }
            }
            """;
      }
    };
    var compiler = ToolProvider.getSystemJavaCompiler();
    var task = (JavacTask) compiler.getTask(null, null, null, List.of("-proc:none"), null, List.of(sample));
    List<String> bypasses = findBypasses(task, null);
    for (String syntax : List.of("Regex.matcher(input)", "new Scanner(input)", ".useDelimiter(", ".getPathMatcher(",
        "input::matches")) {
      assertTrue(bypasses.stream().anyMatch(b -> b.contains(syntax)),
          () -> syntax + " missing from " + bypasses);
    }
    assertEquals(5, bypasses.size());
  }

  private static List<String> findBypasses(JavacTask task, Path helper) throws Exception {
    List<String> bypasses = new ArrayList<>();
    var units = task.parse();
    task.analyze();
    var trees = Trees.instance(task);
    var positions = trees.getSourcePositions();
    for (var unit : units) {
      if (helper != null && Path.of(unit.getSourceFile().toUri()).toAbsolutePath().normalize().equals(helper)) {
        continue;
      }
      new TreePathScanner<Void, Void>() {
        private void check(Tree node, TreePath path) {
          if (trees.getElement(path) instanceof ExecutableElement method
              && method.getEnclosingElement() instanceof TypeElement owner && bypasses(owner, method)) {
            long offset = positions.getStartPosition(unit, node);
            if (offset >= 0) {
              bypasses.add(unit.getSourceFile().getName() + ":" + unit.getLineMap().getLineNumber(offset)
                  + " " + node);
            }
          }
        }

        @Override
        public Void visitMethodInvocation(MethodInvocationTree tree, Void unused) {
          check(tree, new TreePath(getCurrentPath(), tree.getMethodSelect()));
          return super.visitMethodInvocation(tree, unused);
        }

        @Override
        public Void visitMemberReference(MemberReferenceTree tree, Void unused) {
          check(tree, getCurrentPath());
          return super.visitMemberReference(tree, unused);
        }

        @Override
        public Void visitNewClass(NewClassTree tree, Void unused) {
          check(tree, getCurrentPath());
          return super.visitNewClass(tree, unused);
        }
      }.scan(unit, null);
    }
    return bypasses;
  }

  private static boolean bypasses(TypeElement type, ExecutableElement method) {
    String owner = type.getQualifiedName().toString();
    String name = method.getSimpleName().toString();
    return switch (owner) {
      case "java.util.regex.Pattern" -> !List.of("quote", "pattern", "flags", "toString").contains(name);
      case "java.util.regex.Matcher" -> name.equals("replaceAll") || name.equals("replaceFirst")
          || name.equals("reset") && !method.getParameters().isEmpty();
      case "java.lang.String" -> List.of("matches", "replaceAll", "replaceFirst", "split", "splitWithDelimiters")
          .contains(name);
      case "java.util.Scanner" -> true;
      // Both glob and regex path matchers execute a JDK pattern.
      case "java.nio.file.FileSystem" -> name.equals("getPathMatcher");
      default -> false;
    };
  }
}
