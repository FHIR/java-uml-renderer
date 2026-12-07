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
package org.hl7.fhir.uml.graph;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.FurnitureComposer;
import org.hl7.fhir.uml.furniture.FurnitureMetrics;
import org.hl7.fhir.uml.furniture.FurnitureResult;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.model.CommonCommandParser;
import org.hl7.fhir.uml.model.CommonCommands;
import org.hl7.fhir.uml.model.CommonSettings;
import org.hl7.fhir.uml.style.SkinparamReader;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.style.Theme;
import org.hl7.fhir.uml.svg.SvgDocument;
import org.hl7.fhir.uml.svg.SvgWriter;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * The part of drawing a graph-family diagram that does not depend on the family: replay of the directives into one
 * style resolver and the common commands, and, after the family has built its body, the furniture, the page
 * background and the SVG (the steps ClassRenderer performs for class diagrams).
 */
public final class GraphFrame {

  private final StyleResolver style;
  private final CommonCommands commands;
  private final CommonSettings settings;
  private final SkinparamStore skinparams;

  private GraphFrame(StyleResolver style, CommonCommands commands, CommonSettings settings,
      SkinparamStore skinparams) {
    this.style = style;
    this.commands = commands;
    this.settings = settings;
    this.skinparams = skinparams;
  }

  /**
   * Replays the directives through {@link DirectiveReplay} (the theme hook): a {@code !theme} line applies its theme for
   * {@code family} at its position, {@code <style>} blocks are not read by these families, skinparam lines go to the
   * skinparam reader and the rest to the common command parser.
   */
  public static GraphFrame of(List<Directive> directives, Theme.Family family) {
    SkinparamStore sp = new SkinparamStore();
    SkinparamReader reader = new SkinparamReader(sp);
    CommonCommandParser common = new CommonCommandParser();
    List<DirectiveReplay.Item> items = new ArrayList<>();
    for (Directive dv : directives) {
      items.add(new DirectiveReplay.Item(dv.keyword(), dv.lines(), dv.source() == null ? 0 : dv.source().line()));
    }
    DirectiveReplay.Result replay = DirectiveReplay.replay(items, family, sp, reader, common);
    reader.finish();
    common.finish();
    StyleResolver style = StyleResolver.withDefaults(null, sp);
    return new GraphFrame(style, common.build().withThemeScale(replay.theme()), CommonSettings.from(style), sp);
  }

  /** The style resolver (defaults, then the diagram's skinparams). */
  public StyleResolver style() {
    return style;
  }

  /** The skinparams the diagram set. */
  public SkinparamStore skinparams() {
    return skinparams;
  }

  /** The look over the style. */
  public GraphLook look() {
    return new GraphLook(style);
  }

  /** The text of the user's skinparam, or empty. */
  public String param(String name) {
    return skinparams.get(name).map(String::strip).orElse("");
  }

  /**
   * Composes the furniture around the body and writes the SVG. A drawing longer than {@code limits.maxOutputChars()}
   * is refused: an error issue ("the drawing is too large") is added and the result is empty (decision 1210).
   */
  public String finish(String diagramType, Body body, TextMeasurer measurer, List<Issue> issues, String file,
      Limits limits) {
    return finish(diagramType, body, measurer, issues, file, limits, LayoutClock.NO_DEADLINE);
  }

  /**
   * {@link #finish(String, Body, TextMeasurer, List, String, Limits)} within the block's absolute {@code deadline}
   * ({@link System#nanoTime()} scale, read through {@link LayoutClock}): it is read before the furniture, after it and
   * after the SVG is written, and throws {@link LayoutClock.Expired} once it has passed (decision 1416).
   */
  public String finish(String diagramType, Body body, TextMeasurer measurer, List<Issue> issues, String file,
      Limits limits, long deadline) {
    LayoutClock.check(deadline);
    FurnitureResult fr = FurnitureComposer.compose(diagramType, body, commands, settings, style, measurer,
        FurnitureMetrics.GRAPH);
    LayoutClock.check(deadline);
    DisplayList list = withBackgroundRect(fr.list());
    SvgDocument doc = SvgWriter.write(list, fr.options(org.hl7.fhir.uml.svg.IdScope.prefix(0)));
    // nothing finished after the deadline is returned, an image or the size error
    LayoutClock.check(deadline);
    if (limits != null && doc.text().length() > limits.maxOutputChars()) {
      issues.add(Issue.error(file, 0, "the drawing is too large (more than " + limits.maxOutputChars()
          + " characters)"));
      return "";
    }
    return doc.text();
  }

  /** A page colour other than the default white is also drawn as a rectangle over the whole canvas. */
  private DisplayList withBackgroundRect(DisplayList l) {
    if (settings.backgroundIsDefault() || l.background() == null || l.background().isNone()) {
      return l;
    }
    List<Element> els = new ArrayList<>();
    els.add(Rect.of(0, 0, l.width(), l.height(), l.background(), Stroke.of(Paint.NONE, 0)));
    els.addAll(l.elements());
    return new DisplayList(l.diagramType(), l.width(), l.height(), l.background(), els, l.exactWidth(),
        l.exactHeight());
  }
}
