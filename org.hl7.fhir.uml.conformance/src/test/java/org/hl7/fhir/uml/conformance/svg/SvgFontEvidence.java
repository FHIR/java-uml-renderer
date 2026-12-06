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
package org.hl7.fhir.uml.conformance.svg;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import javax.xml.parsers.ParserConfigurationException;
import org.hl7.fhir.uml.conformance.compare.CaseResult;
import org.hl7.fhir.uml.conformance.compare.Scorecard;
import org.hl7.fhir.uml.conformance.compare.SuiteRunner;
import org.hl7.fhir.uml.conformance.Json;
import org.hl7.fhir.uml.text.FontEvidence;
import org.hl7.fhir.uml.text.FontMetricsSidecar;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.SvgTextRuns;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/** Numeric evidence from the two SVGs that were already rendered for a suite. */
public final class SvgFontEvidence {
  private SvgFontEvidence() {}

  public record Pair(String name, Path measured, Path expected) {}

  public static void snapshots(Path oursRoot, List<Pair> differences, TextMeasurer measurer) {
    if (!differences.isEmpty()) {
      String suite = oursRoot.getFileName().toString();
      FontEvidence.suite(report -> report(report, "snapshot suite=" + suite, differences, measurer));
    }
  }

  public static void compare(SuiteRunner.Run run, TextMeasurer measurer) {
    FontEvidence.comparison(report -> {
      List<Pair> images = new ArrayList<>();
      for (CaseResult result : run.results()) {
        for (CaseResult.Image image : result.images) {
          if (image.t2 != null && !image.t2.pass) {
            images.add(pair(run, result, image));
          }
        }
      }
      report(report, "comparison suite=" + run.scorecard().suite + " tier=T2" + host(run), images, measurer);
    });
  }

  private static String host(SuiteRunner.Run run) {
    String id = Scorecard.hostId(run.scorecard().oracle);
    return id == null || id.isEmpty() ? "" : " scorecardHostId=" + id;
  }

  public static List<String> regressions(SuiteRunner.Run run, Path baseline, TextMeasurer measurer) throws IOException {
    List<Scorecard.GeometryDrop> drops = new ArrayList<>();
    List<String> regressions = run.scorecard().regressions(baseline, false, drops::add);
    if (!drops.isEmpty()) {
      FontEvidence.suite(report -> {
        var diagnostics = ratchetImages(run, drops);
        report.details("ratchet suite=" + run.scorecard().suite + host(run) + " droppedImages=" + diagnostics.size(),
            () -> diagnostics.entrySet().stream()
                .map(entry -> entry.getValue() + " " + describe(entry.getKey(), measurer,
                    entry.getValue().startsWith("tier=T3"))).iterator());
      });
    }
    return regressions;
  }

  static Map<Pair, String> ratchetImages(SuiteRunner.Run run, List<Scorecard.GeometryDrop> drops) {
    Map<Pair, String> diagnostics = new LinkedHashMap<>();
    Map<String, CaseResult> cases = new LinkedHashMap<>();
    run.results().forEach(result -> cases.put(result.id, result));
    for (Scorecard.GeometryDrop drop : drops) {
      CaseResult result = cases.get(drop.caseId());
      if (result == null) {
        continue;
      }
      for (int i = 0; i < result.images.size(); i++) {
        CaseResult.Image image = result.images.get(i);
        if (drop.tier() == 2) {
          if (image.t2 == null || !image.t2.pass) {
            diagnostics.putIfAbsent(pair(run, result, image), "tier=T2");
          }
          continue;
        }
        boolean selected = drop.imageName() != null ? drop.imageName().equals(image.name)
            : drop.imageIndex() >= 0 ? drop.imageIndex() == i
                : !result.t0() || !Double.isFinite(image.t3Score) || image.t3Score < drop.floor()
                    || image.t3Score > 1;
        if (selected) {
          diagnostics.put(pair(run, result, image), "tier=T3 rasterScore="
              + rasterScore(image)
              + " rawPassThreshold=" + drop.passThreshold() + " ratchetFloor=" + drop.floor()
              + " baselineScore=" + (drop.baselineScore() == null
                  ? "unavailable(reason: selected baseline row has no recorded raster score)" : drop.baselineScore()));
        }
      }
    }
    return diagnostics;
  }

  private static String rasterScore(CaseResult.Image image) {
    if (Double.isFinite(image.t3Score)) {
      return Double.toString(image.t3Score);
    }
    String reason = image.t3 == null ? "image has no T3 result"
        : !image.t3.issues.isEmpty() ? String.join("; ", image.t3.issues)
            : Boolean.TRUE.equals(image.t3.metrics.get("skipped")) ? "rasterisation was skipped"
                : "T3 result has no score or failure reason";
    return "unavailable(reason: " + FontEvidence.quoted(reason) + ")";
  }

  private static Pair pair(SuiteRunner.Run run, CaseResult result, CaseResult.Image image) {
    Path casePath = run.officialRoot().resolve(result.id);
    boolean feature = Files.isDirectory(casePath.resolve("official"));
    Path expected = (feature ? casePath.resolve("official") : casePath).resolve(image.name);
    Path rendered = run.oursRoot().resolve(result.id);
    Path measured = (feature ? rendered.resolve("ours") : rendered).resolve(image.name);
    return new Pair(result.id + "/" + image.name, measured, expected);
  }

  private static void report(FontEvidence.Report report, String summary, List<Pair> images, TextMeasurer measurer) {
    // Read one pair at a time. In a fully mismatching publisher run there can be thousands of pairs.
    report.details(summary + " differingImages=" + images.size(),
        () -> images.stream().map(pair -> describe(pair, measurer)).iterator());
  }

  static String describe(Pair pair, TextMeasurer measurer) {
    return describe(pair, measurer, false);
  }

  /** As {@link #describe(Pair, TextMeasurer)}; {@code raster} for a T3 record, whose verdict cannot be {@code defect}. */
  static String describe(Pair pair, TextMeasurer measurer, boolean raster) {
    String id = "image=" + FontEvidence.quoted(pair.name());
    boolean measuredExists = Files.isRegularFile(pair.measured());
    boolean expectedExists = Files.isRegularFile(pair.expected());
    if (!measuredExists || !expectedExists) {
      return id + " measured=" + (measuredExists ? "present" : "missing")
          + " expected=" + (expectedExists ? "present" : "missing");
    }
    try (var now = Files.newInputStream(pair.measured()); var then = Files.newInputStream(pair.expected())) {
      Element actual = SvgExtractor.parse(now).getDocumentElement();
      Element expected = SvgExtractor.parse(then).getDocumentElement();
      boolean snapshot = pair.expected().getParent().getFileName().toString().equals("ours");
      Sidecar sidecar = Sidecar.of(pair.expected(), snapshot);
      return id + " canvas measured " + attributes(actual, List.of("width", "height", "viewBox"))
          + " expected " + attributes(expected, List.of("width", "height", "viewBox"))
          + " firstElement=" + firstElement(actual, expected) + " "
          + firstText(actual, expected, measurer, oracleFontList(pair.expected(), snapshot), snapshot, sidecar)
          + sidecar.classification(measurer, actual, expected, raster);
    } catch (IOException | SAXException | ParserConfigurationException | RuntimeException e) {
      return id + " unreadable=" + e.getClass().getSimpleName();
    }
  }

  private static String firstElement(Element actual, Element expected) {
    if (!actual.getTagName().equals(expected.getTagName()) || !differences(actual, expected).isEmpty()) {
      return element(actual, expected, 0);
    }
    NodeList a = actual.getElementsByTagName("*");
    NodeList b = expected.getElementsByTagName("*");
    int shared = Math.min(a.getLength(), b.getLength());
    for (int i = 0; i < shared; i++) {
      Element x = (Element) a.item(i);
      Element y = (Element) b.item(i);
      if (!x.getTagName().equals(y.getTagName()) || !differences(x, y).isEmpty()
          || (x.getElementsByTagName("*").getLength() == 0 && y.getElementsByTagName("*").getLength() == 0
              && !x.getTextContent().equals(y.getTextContent()))) {
        return element(x, y, i + 1);
      }
    }
    return a.getLength() == b.getLength() ? "none (serialization or hierarchy)"
        : "count measured=" + (a.getLength() + 1) + " expected=" + (b.getLength() + 1);
  }

  private static String element(Element actual, Element expected, int index) {
    Set<String> changed = differences(actual, expected);
    List<String> names = changed.stream().filter(name -> !name.equals("textLength")).limit(4).toList();
    return index + " measured <" + actual.getTagName() + "> " + attributes(actual, names)
        + " expected <" + expected.getTagName() + "> " + attributes(expected, names);
  }

  private static Set<String> differences(Element actual, Element expected) {
    Set<String> names = new TreeSet<>();
    for (Element e : List.of(actual, expected)) {
      for (int i = 0; i < e.getAttributes().getLength(); i++) {
        names.add(e.getAttributes().item(i).getNodeName());
      }
    }
    names.removeIf(name -> actual.hasAttribute(name) == expected.hasAttribute(name)
        && actual.getAttribute(name).equals(expected.getAttribute(name)));
    return names;
  }

  /**
   * The font-metrics sidecar evidence for one expected SVG (decision 1433): for an official SVG, its own sidecar runs
   * when the sidecar is bound to the SVG's bytes; for an {@code ours/} snapshot, the runs of the official image with
   * the same name, looked up by text and font. No sidecar adds nothing to the evidence.
   */
  record Sidecar(FontMetricsSidecar.Binding binding, boolean snapshot) {
    static Sidecar of(Path expected, boolean snapshot) {
      if (snapshot) {
        Path official = expected.toAbsolutePath().getParent().resolveSibling("official").resolve(expected.getFileName());
        return new Sidecar(Files.isRegularFile(official) ? FontMetricsSidecar.bind(official)
            : new FontMetricsSidecar.Binding(FontMetricsSidecar.Status.ABSENT, "no official image", null, null), true);
      }
      return new Sidecar(FontMetricsSidecar.bind(expected), false);
    }

    Optional<FontMetricsSidecar.References.Reference> run(int index, String text, FontSpec font) {
      Optional<FontMetricsSidecar.Run> run = snapshot ? binding.find(text, font) : binding.run(index, text, font);
      return run.map(r -> FontMetricsSidecar.References.Reference.of(r, binding));
    }

    /** One run of a compared SVG: its text and font (null when unreadable). */
    private record RunKey(String text, FontSpec font) {}

    /**
     * The verdict over the runs of the two compared SVGs, or why the sidecar is not used; empty without a sidecar.
     * Each text and font that occurs in the measured or the expected SVG is one measurement, compared with the bound
     * image's run of the same text and font when there is one (for a snapshot, the official image of the same name)
     * and counted as a measurement without a reference otherwise, as is a run without a readable font. Runs of the
     * official image that neither compared SVG contains are not used.
     */
    String classification(TextMeasurer measurer, Element actual, Element expected, boolean raster) {
      if (!binding.bound()) {
        return binding.status() == FontMetricsSidecar.Status.ABSENT || snapshot ? ""
            : " sidecar=unused(reason: " + FontEvidence.quoted(binding.unusedReason()) + ")";
      }
      if (!(measurer instanceof JdkTextMeasurer jdk)) {
        return "";
      }
      List<FontMetricsSidecar.References.Reference> refs = new ArrayList<>();
      int unreferenced = 0;
      Set<RunKey> seen = new java.util.HashSet<>();
      for (Element side : List.of(expected, actual)) {
        for (SvgTextRuns.Run r : SvgTextRuns.read(side)) {
          if (!seen.add(new RunKey(r.text(), r.font()))) {
            continue;
          }
          Optional<FontMetricsSidecar.Run> run = r.font() == null ? Optional.empty() : binding.find(r.text(), r.font());
          if (run.isPresent()) {
            refs.add(FontMetricsSidecar.References.Reference.of(run.get(), binding));
          } else {
            unreferenced++;
          }
        }
      }
      FontMetricsSidecar.Comparison c = FontMetricsSidecar.Comparison.of(
          FontMetricsSidecar.Comparison.measure(refs, jdk), unreferenced, raster);
      return c == null ? "" : " " + c.describe();
    }
  }

  private static String firstText(Element actual, Element expected, TextMeasurer measurer, String referenceHash,
      boolean snapshot, Sidecar sidecar) {
    List<Element> a = SvgTextRuns.textElements(actual); // the sidecar's run indexes
    List<Element> b = SvgTextRuns.textElements(expected);
    List<String> geometry = List.of("x", "y", "font-size");
    int count = Math.max(a.size(), b.size());
    for (int i = 0; i < count; i++) {
      Element x = i < a.size() ? a.get(i) : null;
      Element y = i < b.size() ? b.get(i) : null;
      if (x == null) {
        return "firstText=" + i + " measured=missing expected "
            + textAttributes(y, i, geometry, referenceHash, snapshot, sidecar);
      }
      if (y == null || !x.getTextContent().equals(y.getTextContent()) || !differences(x, y).isEmpty()) {
        return "firstText=" + i + " " + textComparison(x, y, i, geometry, measurer, referenceHash, snapshot, sidecar);
      }
    }
    return count == 0 ? "firstText=none(reason: SVG has no text elements)"
        : "firstText=unchanged " + textComparison(a.get(0), b.get(0), 0, geometry, measurer,
            referenceHash, snapshot, sidecar);
  }

  private static String textComparison(Element actual, Element expected, int index, List<String> geometry,
      TextMeasurer measurer, String referenceHash, boolean snapshot, Sidecar sidecar) {
    FontSpec font = font(actual);
    String width = actual.hasAttribute("textLength") ? actual.getAttribute("textLength")
        : Double.toString(measurer.width(actual.getTextContent(), font)) + " (remeasured)";
    return FontEvidence.measurement(actual.getTextContent(), font, measurer, width) + " " + attributes(actual, geometry)
        + " expected " + (expected == null ? "missing"
            : textAttributes(expected, index, geometry, referenceHash, snapshot, sidecar));
  }

  private static String textAttributes(Element text, int index, List<String> geometry, String referenceHash,
      boolean snapshot, Sidecar sidecar) {
    FontSpec font = font(text);
    Optional<FontMetricsSidecar.References.Reference> ref = sidecar.run(index, text.getTextContent(), font);
    // An official SVG's own sidecar run is the JDK's measurement of that run on the oracle host. A snapshot's
    // reference comes from an official run with the same text and font, so it is reported beside the snapshot's
    // fields rather than as them.
    Optional<FontMetricsSidecar.References.Reference> own = snapshot ? Optional.empty() : ref;
    String width = text.hasAttribute("textLength")
        ? "width=" + value(text, "textLength") + " expected(derived: SVG textLength)"
        : own.map(r -> "width=" + r.metrics().width() + " expected(reference: " + r.sidecar().label() + ")")
            .orElse("width=unavailable(reason: SVG omits textLength; advance not recovered)");
    String source = snapshot ? "snapshot SVG" : "stored SVG";
    String vertical = own.map(r -> " height=" + r.metrics().lineHeight() + " expected(reference: "
            + r.sidecar().label() + ") ascent=" + r.metrics().ascent() + " expected(reference: " + r.sidecar().label()
            + ")")
        .orElse(" height=unavailable(reason: " + source + " does not record its measured line height)"
            + " ascent=unavailable(reason: " + source + " does not record its measured ascent)");
    String beside = ref.filter(r -> snapshot || text.hasAttribute("textLength"))
        .map(r -> " " + FontMetricsSidecar.referenceFields(r, true)
            + (snapshot ? " referenceRun(official image " + FontEvidence.quoted(r.image()) + ", same text and font)" : ""))
        .orElse("");
    return "text=" + FontEvidence.quoted(text.getTextContent()) + " " + FontEvidence.font(font) + " " + width
        + vertical + beside + " " + attributes(text, geometry) + " " + nominalVertical(font, referenceHash);
  }

  private record ReferenceMetrics(double heightPerPx, double ascentPerPx, String source) {}

  private static final String ACTIVITY_SPEC = "activity.md section 22.1";
  private static final Map<String, ReferenceMetrics> REFERENCE = Map.of(
      "sans-serif", new ReferenceMetrics(1.17775, 0.96683, ACTIVITY_SPEC),
      "monospace", new ReferenceMetrics(15.133 / 13, 12.067 / 13, "decision 1395, Menlo logical monospace"),
      "arial", new ReferenceMetrics(1.14993, 0.93800, ACTIVITY_SPEC),
      "verdana", new ReferenceMetrics(1.21533, 1.00533, ACTIVITY_SPEC));

  private static String nominalVertical(FontSpec font, String hash) {
    if (!FontEvidence.isReferenceFontList(hash)) {
      return "nominalReference=unavailable(reason: oracle metadata lacks the documented reference font fingerprint)";
    }
    String family = font.family().toLowerCase(Locale.ROOT);
    ReferenceMetrics metrics = REFERENCE.get(family);
    if (metrics == null || ((family.equals("arial") || family.equals("verdana")) && (font.bold() || font.italic()))) {
      return "nominalReference=unavailable(reason: no nominal spec metrics for this font family/style)";
    }
    if (family.equals("sans-serif") && font.size() == 14) {
      return "nominalHeight=16.488 nominalReference(spec: defaults.md section 2) "
          + "nominalAscent=13.535 nominalReference(spec: sequence participant baseline 20.535 minus 7 px padding)";
    }
    return String.format(Locale.ROOT, "nominalHeight=%.3f nominalReference(spec: %s) nominalAscent=%.3f nominalReference(spec: %s)",
        font.size() * metrics.heightPerPx(), metrics.source(), font.size() * metrics.ascentPerPx(), metrics.source());
  }

  /** The oracle's metadata can qualify a nominal reference, regardless of who rendered the compared SVG. */
  private static String oracleFontList(Path svg, boolean snapshot) {
    Path dir = snapshot ? svg.getParent().resolveSibling("official") : svg.getParent();
    try {
      Object hash = Json.parseObject(Files.readString(dir.resolve("oracle.json"))).get("font_list_hash");
      return hash instanceof String value ? value : "";
    } catch (IOException | RuntimeException e) {
      return "";
    }
  }

  private static FontSpec font(Element text) {
    return SvgTextRuns.font(text);
  }

  private static String attributes(Element e, List<String> names) {
    return String.join(" ", names.stream().map(name -> name + "=" + value(e, name)).toList());
  }

  private static String value(Element e, String name) {
    return e.hasAttribute(name) ? FontEvidence.quoted(e.getAttribute(name)) : "unrecorded";
  }
}
