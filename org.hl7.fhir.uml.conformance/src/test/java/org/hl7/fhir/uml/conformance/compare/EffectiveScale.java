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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.conformance.SequenceSuite;
import org.hl7.fhir.uml.graph.NoteReader;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.sequence.SequenceDiagram;
import org.hl7.fhir.uml.sequence.SequenceParser;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.ImageNames;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.source.SourceText;

/** T1 scale declarations, with the suite's include resolver, preprocessing and image naming. */
final class EffectiveScale {
  private static final Pattern NEWPAGE = Pattern.compile("^\\s*newpage(?:\\s.*)?$", Pattern.CASE_INSENSITIVE);

  private static final Pattern FURNITURE = Pattern.compile(
      "^(?:left |right |center )?(title|caption|header|footer)\\s*:?$|^(legend)(?:\\s+(?:top|bottom|left|right|center))*$");
  private static final Pattern NOTE_END = Pattern.compile("^end\\s*(?:[hr]?note|ref)$");
  private static final Pattern QUOTED_NOTE_PARTS = Pattern.compile("\"[^\"]*\"|\\[\\[.*?]]");
  private static final Pattern TEXT_LABEL = Pattern.compile(
      "^(?:actor|agent|artifact|card|cloud|component|database|entity|file|folder|label|node|participant|person|"
          + "rectangle|state|storage|usecase)\\s+.*");
  private static final Pattern LABEL_TOKENS = Pattern.compile("\\[\\[.*?]]|\"[^\"]*\"|\\[.*]|[\"\\[]");

  private EffectiveScale() {}

  static Map<String, LayoutUnit.Hints> read(Path source, Path root) throws IOException {
    if (source == null || !Files.isRegularFile(source)
        || Files.size(source) > DeclaredDirection.MAX_READ_BYTES) {
      return Map.of();
    }
    Path file = source.toAbsolutePath().normalize();
    Path includeRoot = root == null ? file.getParent() : root.toAbsolutePath().normalize();
    String name = includeRoot.relativize(file).toString().replace('\\', '/');
    Limits limits = Limits.defaults();
    var blocks = BlockSplitter.split(name, SourceText.decode(Files.readAllBytes(source)), limits).blocks();
    Preprocessor pre = SequenceSuite.preprocessor(name, includeRoot, limits);
    ImageNames.Counter names = new ImageNames.Counter(name);
    Map<String, LayoutUnit.Hints> result = new HashMap<>();
    for (var block : blocks) {
      ImageNames.BlockName blockName = names.next(block);
      PreprocessResult processed = pre.preprocess(block);
      if (processed.hasErrors()) {
        names.advance(blockName, 0);
        continue;
      }
      SequenceDiagram sequence = null;
      if (block.kind().equals("uml") && processed.lines().stream().anyMatch(line ->
          NEWPAGE.matcher(line.text()).matches() || LayoutUnit.statementFactor(line.text()) != null)) {
        sequence = SequenceParser.parse(processed, limits).diagram().orElse(null);
      }
      int pages = sequence == null ? 1 : sequence.pageCount();
      LayoutUnit.Hints hints = sequence == null ? LayoutUnit.scan(topLevel(processed.lines()))
          : LayoutUnit.scan(sequenceDirectives(sequence));
      for (int i = 0; i < pages; i++) {
        result.put(ImageNames.key(blockName.fileName(i)), hints);
      }
      names.advance(blockName, pages);
    }
    return result;
  }

  /** Sequence parsing already distinguishes page furniture, notes, participant bodies and directives. */
  private static String sequenceDirectives(SequenceDiagram sequence) {
    List<String> lines = new ArrayList<>();
    for (var directive : sequence.directives()) {
      switch (directive.keyword()) {
        case "scale" -> lines.add("scale " + directive.text());
        case "theme" -> lines.add("!theme " + directive.text());
        case "style" -> lines.add("<style>");
        case "skinparam" -> {
          if (directive.option().isEmpty() && !directive.text().isEmpty()) {
            lines.add("skinparam " + directive.text());
          } else {
            lines.add(("skinparam " + directive.option()).strip() + " {");
            lines.addAll(directive.body());
            lines.add("}");
          }
        }
        default -> { }
      }
    }
    return String.join("\n", lines);
  }

  /** Other diagram families share these multiline text forms. Only their enclosing statements are commands. */
  private static String topLevel(List<SourceLine> lines) {
    List<String> commands = new ArrayList<>();
    String end = "";
    for (SourceLine line : lines) {
      String lower = line.text().strip().toLowerCase(Locale.ROOT);
      if (!end.isEmpty()) {
        if (endsBody(lower, end)) {
          end = "";
        }
        continue;
      }
      commands.add(line.text());
      var furniture = FURNITURE.matcher(lower);
      if (furniture.matches()) {
        end = furniture.group(1) == null ? furniture.group(2) : furniture.group(1);
      } else if ((NoteReader.startsNote(lower) || lower.startsWith("ref over "))
          && !QUOTED_NOTE_PARTS.matcher(lower).replaceAll("").contains(":")
          && !lower.matches(".*\"\\s+as\\s+.*")) {
        end = "note";
      } else if (TEXT_LABEL.matcher(lower).matches()) {
        var tokens = LABEL_TOKENS.matcher(lower);
        while (tokens.find()) {
          if (tokens.group().equals("\"")) {
            end = "\"";
          } else if (tokens.group().equals("[")) {
            end = "]";
          }
        }
      }
    }
    return String.join("\n", commands);
  }

  private static boolean endsBody(String line, String end) {
    return switch (end) {
      case "note" -> NOTE_END.matcher(line).matches();
      case "\"", "]" -> line.contains(end);
      default -> line.equals("end" + end) || line.equals("end " + end);
    };
  }
}
