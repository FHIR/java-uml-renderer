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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hl7.fhir.uml.conformance.svg.SvgModel;

/** Checks whether the same drawing scale explains both font sizes and dash lengths. */
final class ScaledContent {

  // The archived Windows built-in fit ratios reach 1 / 0.854.
  private static final double MAX_RATIO = 1.18;
  // Both SVG writers round to three decimals. Include the half-step at each end, with floating-point slack.
  private static final double HALF_STEP = 0.0005 + 1e-12;

  private ScaledContent() {}

  static boolean variableFit(SvgModel off, SvgModel ours, LayoutUnit.Hints hints) {
    LayoutUnit.Fit fit = hints.fit();
    return fit != null && fit.width() != 0 && fit.height() != 0
        && (Double.isNaN(LayoutUnit.exact(off, hints)) || Double.isNaN(LayoutUnit.exact(ours, hints)));
  }

  static boolean matches(SvgModel off, SvgModel ours, Set<String> offDashes, Set<String> ourDashes) {
    Map<Word, List<Double>> a = sizes(off);
    Map<Word, List<Double>> b = sizes(ours);
    if (!a.keySet().equals(b.keySet())) {
      return false;
    }
    if (a.equals(b) && offDashes.equals(ourDashes)) {
      return true;
    }
    Ratio ratio = strokeRatio(off, ours);
    if (ratio.empty()) {
      return false;
    }
    for (var entry : a.entrySet()) {
      List<Double> left = entry.getValue();
      List<Double> right = b.get(entry.getKey());
      if (left.size() != right.size()) {
        return false;
      }
      for (int i = 0; i < left.size(); i++) {
        ratio = ratio.restrict(left.get(i), right.get(i));
        if (ratio.empty()) {
          return false;
        }
      }
    }

    List<Pattern> left = offDashes.stream().map(Pattern::parse).toList();
    List<Pattern> right = ourDashes.stream().map(Pattern::parse).toList();
    // Dashes are compared as a set. Each pattern needs a counterpart at the same ratio in both directions.
    List<Ratio> ratios = cover(List.of(ratio), left, right, false);
    return !cover(ratios, right, left, true).isEmpty();
  }

  private record Word(String text, String fill, String weight, String style, String decoration) {}

  private static Map<Word, List<Double>> sizes(SvgModel model) {
    Map<Word, List<Double>> sizes = new HashMap<>();
    for (SvgModel.Text text : model.texts) {
      for (String word : text.text().split(" ")) {
        if (!word.isEmpty()) {
          Word key = new Word(word, text.fill(), text.weight(), text.style(), text.decoration());
          sizes.computeIfAbsent(key, k -> new ArrayList<>()).add(text.size());
        }
      }
    }
    // For one word and style, positive scaling preserves the order of its sizes.
    sizes.values().forEach(values -> values.sort(Double::compare));
    return sizes;
  }

  private record Stroke(String owner, String kind, String fill, String paint) {}

  private static Map<Stroke, List<Double>> strokes(SvgModel model) {
    Map<Stroke, List<Double>> widths = new HashMap<>();
    Map<Integer, String> owners = new HashMap<>();
    for (SvgModel.Shape shape : model.shapes) {
      double width = shape.strokeWidth();
      if (width > 0 && Double.isFinite(width) && !shape.stroke().isEmpty()
          && !shape.stroke().equals("none") && !shape.stroke().equals("transparent")) {
        String owner = shape.owner() < 0 ? "" : owners.computeIfAbsent(shape.owner(), i ->
            ModelComparator.objKey(model, i));
        Stroke key = new Stroke(owner, shape.kind(), shape.fill(), shape.stroke());
        widths.computeIfAbsent(key, k -> new ArrayList<>()).add(width);
      }
    }
    return widths;
  }

  private static Ratio strokeRatio(SvgModel off, SvgModel ours) {
    Map<Stroke, List<Double>> a = strokes(off);
    Map<Stroke, List<Double>> b = strokes(ours);
    Ratio ratio = new Ratio(1 / MAX_RATIO, MAX_RATIO);
    boolean found = false;
    for (var entry : a.entrySet()) {
      List<Double> left = entry.getValue();
      List<Double> right = b.get(entry.getKey());
      // Across corresponding groups positive scaling preserves the complete ordered width inventory.
      if (right == null || left.size() != right.size()) {
        continue;
      }
      found = true;
      left.sort(Double::compare);
      right.sort(Double::compare);
      for (int i = 0; i < left.size(); i++) {
        ratio = ratio.restrict(left.get(i), right.get(i));
        if (ratio.empty()) {
          return ratio;
        }
      }
    }
    return found ? ratio : new Ratio(1, 1);
  }

  private record Ratio(double min, double max) {
    private static final Ratio EMPTY = new Ratio(1, 0);

    boolean empty() {
      return min > max;
    }

    Ratio limit(double lo, double hi) {
      return new Ratio(Math.max(min, lo), Math.min(max, hi));
    }

    Ratio restrict(double off, double ours) {
      if (!Double.isFinite(off) || !Double.isFinite(ours) || off < 0 || ours < 0) {
        return Ratio.EMPTY;
      }
      // The two rounded values must have unrounded representatives related by this ratio.
      double lo = (ours - HALF_STEP) / (off + HALF_STEP);
      double hi = off > HALF_STEP ? (ours + HALF_STEP) / (off - HALF_STEP) : Double.POSITIVE_INFINITY;
      return limit(lo, hi);
    }
  }

  private record Pattern(String raw, double[] lengths) {
    static Pattern parse(String raw) {
      try {
        double[] lengths = Arrays.stream(raw.split(",", -1)).mapToDouble(Double::parseDouble).toArray();
        return new Pattern(raw, lengths);
      } catch (NumberFormatException e) {
        return new Pattern(raw, null);
      }
    }

    Ratio restrict(Ratio ratio, Pattern ours) {
      if (lengths == null || ours.lengths == null) {
        return raw.equals(ours.raw) ? ratio : Ratio.EMPTY;
      }
      if (lengths.length != ours.lengths.length) {
        return Ratio.EMPTY;
      }
      for (int i = 0; i < lengths.length && !ratio.empty(); i++) {
        ratio = ratio.restrict(lengths[i], ours.lengths[i]);
      }
      return ratio;
    }
  }

  private static List<Ratio> cover(List<Ratio> ratios, List<Pattern> patterns, List<Pattern> counterparts,
      boolean reverse) {
    for (Pattern pattern : patterns) {
      List<Ratio> matches = new ArrayList<>();
      for (Pattern counterpart : counterparts) {
        for (Ratio ratio : ratios) {
          Ratio match = reverse ? counterpart.restrict(ratio, pattern) : pattern.restrict(ratio, counterpart);
          if (!match.empty()) {
            matches.add(match);
          }
        }
      }
      if (matches.isEmpty()) {
        return List.of();
      }
      // Coalesce overlapping intervals so equivalent candidates do not multiply at every step.
      matches.sort(Comparator.comparingDouble(Ratio::min));
      ratios = new ArrayList<>();
      Ratio current = matches.get(0);
      for (int i = 1; i < matches.size(); i++) {
        Ratio next = matches.get(i);
        if (current.max() < next.min()) {
          ratios.add(current);
          current = next;
        } else {
          current = new Ratio(current.min(), Math.max(current.max(), next.max()));
        }
      }
      ratios.add(current);
    }
    return ratios;
  }
}
