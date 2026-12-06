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

  // The reported differences span 0.936 to 1.093 (ours / official). Replaying those cases in every archive
  // also found Windows built-in ratios as low as 0.854, all corroborated by the dominant stroke width.
  private static final double MAX_RATIO_WITHOUT_STROKES = 1.10;
  private static final double MAX_RATIO = 1.18;
  // Both SVG writers round to three decimals. Include the half-step at each end, with floating-point slack.
  private static final double HALF_STEP = 0.0005 + 1e-12;

  private ScaledContent() {}

  static boolean matches(SvgModel off, SvgModel ours, Set<String> offDashes, Set<String> ourDashes,
      LayoutUnit.Hints hints) {
    LayoutUnit.Fit fit = hints.fit();
    boolean variable = fit != null && fit.width() != 0 && fit.height() != 0
        && (Double.isNaN(LayoutUnit.exact(off, hints)) || Double.isNaN(LayoutUnit.exact(ours, hints)));
    Ratio ratio = variable ? new Ratio(1 / MAX_RATIO, MAX_RATIO) : new Ratio(1, 1);

    Map<Word, List<Double>> a = sizes(off);
    Map<Word, List<Double>> b = sizes(ours);
    if (!a.keySet().equals(b.keySet())) {
      return false;
    }
    for (var entry : a.entrySet()) {
      List<Double> left = entry.getValue();
      List<Double> right = b.get(entry.getKey());
      if (left.size() != right.size()) {
        return false;
      }
      // For one word and style, positive scaling preserves the order of its sizes.
      left.sort(Double::compare);
      right.sort(Double::compare);
      for (int i = 0; i < left.size(); i++) {
        ratio = ratio.restrict(left.get(i), right.get(i));
        if (ratio.empty()) {
          return false;
        }
      }
    }

    List<Ratio> candidates = new ArrayList<>();
    Ratio close = ratio.limit(1 / MAX_RATIO_WITHOUT_STROKES, MAX_RATIO_WITHOUT_STROKES);
    if (!close.empty()) {
      candidates.add(close);
    }
    if (variable && (ratio.min() < close.min() || ratio.max() > close.max())) {
      // A larger ratio needs independent evidence. Font sizes alone cannot distinguish such a fit
      // from a uniform size change (for example, 12 to 14).
      double offStroke = dominantStrokeWidth(off);
      double ourStroke = dominantStrokeWidth(ours);
      if (offStroke > 0 && ourStroke > 0) {
        Ratio supported = ratio.restrict(offStroke, ourStroke);
        if (!supported.empty()) {
          candidates.add(supported);
        }
      }
    }

    List<Pattern> left = offDashes.stream().map(Pattern::parse).toList();
    List<Pattern> right = ourDashes.stream().map(Pattern::parse).toList();
    // Dashes are compared as a set. Each pattern needs a counterpart at the same ratio in both directions.
    List<Ratio> ratios = cover(candidates, left, right, false);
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
    return sizes;
  }

  private static double dominantStrokeWidth(SvgModel model) {
    Map<Double, Integer> counts = new HashMap<>();
    for (SvgModel.Shape shape : model.shapes) {
      double width = shape.strokeWidth();
      if (width > 0 && Double.isFinite(width) && !shape.stroke().isEmpty()
          && !shape.stroke().equals("none") && !shape.stroke().equals("transparent")) {
        counts.merge(width, 1, Integer::sum);
      }
    }
    return counts.entrySet().stream()
        .max(Map.Entry.<Double, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
        .map(Map.Entry::getKey).orElse(0.0);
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
