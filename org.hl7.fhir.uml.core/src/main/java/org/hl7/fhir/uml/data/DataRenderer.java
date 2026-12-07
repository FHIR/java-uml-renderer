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
package org.hl7.fhir.uml.data;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.TextRun;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.FurnitureComposer;
import org.hl7.fhir.uml.furniture.FurnitureMetrics;
import org.hl7.fhir.uml.furniture.FurnitureResult;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.model.CommonSettings;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.style.StyleResolver;
import org.hl7.fhir.uml.svg.SvgDocument;
import org.hl7.fhir.uml.svg.SvgWriter;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * Renders one preprocessed {@code @startjson} or {@code @startyaml} block: read the data, build and place the boxes,
 * draw, add furniture, write SVG. Never throws; failures are {@link Issue}s. Invalid data within the limits is drawn
 * as a one-line message.
 */
public final class DataRenderer {

  /** The outcome: the SVG (null on error) and the issues found. */
  public record Result(String svg, List<Issue> issues) {
    public Result {
      issues = List.copyOf(issues);
    }

    /** True when an image was produced. */
    public boolean ok() {
      return svg != null;
    }
  }

  private static final double MESSAGE_X = 15;
  private static final double MESSAGE_BASELINE = 24.995;
  private static final double MESSAGE_HEIGHT = 40;

  private DataRenderer() {
  }

  /** Renders with the JDK measurer. */
  public static Result render(PreprocessResult pre, boolean yaml, Limits limits) {
    return render(pre, yaml, limits, new JdkTextMeasurer());
  }

  /** Renders a preprocessed block of kind {@code json} or {@code yaml}. */
  public static Result render(PreprocessResult pre, boolean yaml, Limits limits, TextMeasurer measurer) {
    String file = pre.block() == null ? "" : pre.block().file();
    int line = pre.block() == null ? 0 : pre.block().startLine();
    try {
      DataBlock block = DataBlock.read(pre, yaml, limits);
      long deadline = LayoutClock.after(limits.layoutBudget());
      return Regex.within(deadline, () -> draw(block, yaml, limits, measurer, file, deadline));
    } catch (Regex.Expired | DataReadBudget.Exceeded e) {
      return new Result(null, List.of(Issue.error(file, line, e.getMessage())));
    } catch (DataLayout.TooLarge e) {
      return new Result(null, List.of(Issue.error(file, line,
          "The diagram has more than " + limits.maxElements() + " elements")));
    } catch (RuntimeException | StackOverflowError e) {
      return new Result(null, List.of(Issue.error(file, 0, e instanceof StackOverflowError
          ? "The data is nested too deeply to draw" : "Internal error while drawing the data diagram: " + e)));
    }
  }

  private static Result draw(DataBlock block, boolean yaml, Limits limits, TextMeasurer measurer, String file,
      long deadline) {
    String type = yaml ? "YAML" : "JSON";
    List<Element> elements = new ArrayList<>();
    double naturalW;
    double naturalH;
    if (block.value() == null) {
      String msg = "The block cannot be parsed as " + type + " data";
      String nb = msg.replace(' ', ' ');
      double w = measurer.width(nb, new FontSpec("monospace", 14, false, false));
      elements.add(new TextRun(MESSAGE_X, MESSAGE_BASELINE, nb, "monospace", 14,
          org.hl7.fhir.uml.draw.Paint.BLACK, false, false, org.hl7.fhir.uml.draw.Decoration.NONE, w));
      naturalW = MESSAGE_X + w + MESSAGE_X;
      naturalH = MESSAGE_HEIGHT;
    } else {
      DataLayout layout = new DataLayout(block.value(), yaml, block.highlights(), measurer,
          limits.maxElements(), deadline);
      elements.addAll(DataDrawing.draw(layout, block.style(), measurer));
      naturalW = layout.maxRight + DataLayout.MARGIN;
      naturalH = layout.maxBottom + DataLayout.MARGIN;
    }
    StyleResolver style = StyleResolver.withDefaults(null, block.skinparams());
    Body body = new Body(elements, naturalW + 1, naturalH + 1, naturalW, naturalH);
    FurnitureResult fr;
    try {
      fr = FurnitureComposer.compose(type, body, block.commands(), CommonSettings.defaults(), style,
          measurer, FurnitureMetrics.DATA);
    } catch (Regex.Expired e) {
      // past the block's own deadline, still within the total budget's hard cap (decision 1441)
      fr = LayoutClock.softened(() -> Regex.within(LayoutClock.NO_DEADLINE,
          () -> FurnitureComposer.composePlainData(type, body, block.commands(), style, measurer)));
    }
    DisplayList l = fr.list();
    // without furniture the composer hands the body size back unrounded: the canvas is the next whole number above natural + 1
    DisplayList whole = new DisplayList(l.diagramType(), Math.ceil(l.width() - 1e-6),
        Math.ceil(l.height() - 1e-6), l.background(), l.elements(), l.exactWidth(), l.exactHeight());
    SvgDocument doc = SvgWriter.write(whole, fr.options(org.hl7.fhir.uml.svg.IdScope.prefix(0)));
    if (doc.text().length() > limits.maxOutputChars()) {
      return new Result(null, List.of(Issue.error(file, 0,
          "the drawing is too large (more than " + limits.maxOutputChars() + " characters)")));
    }
    return new Result(doc.text(), List.of());
  }
}
