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

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import org.apache.batik.anim.dom.SVGDOMImplementation;
import org.apache.batik.bridge.CSSUtilities;
import org.apache.batik.bridge.PaintServer;
import org.apache.batik.css.engine.CSSEngine;
import org.apache.batik.css.engine.CSSStylableElement;
import org.apache.batik.css.engine.StyleMap;
import org.apache.batik.css.engine.value.ShorthandManager;
import org.apache.batik.css.engine.value.StringValue;
import org.apache.batik.css.engine.value.Value;
import org.apache.batik.css.engine.value.svg.SVGColorManager;
import org.apache.batik.css.parser.CSSLexicalUnit;
import org.apache.batik.gvt.CanvasGraphicsNode;
import org.apache.batik.gvt.CompositeGraphicsNode;
import org.apache.batik.gvt.CompositeShapePainter;
import org.apache.batik.gvt.FillShapePainter;
import org.apache.batik.gvt.GraphicsNode;
import org.apache.batik.gvt.ShapeNode;
import org.apache.batik.gvt.ShapePainter;
import org.w3c.css.sac.LexicalUnit;
import org.w3c.dom.DOMException;
import org.w3c.dom.Element;
import org.w3c.dom.css.CSSPrimitiveValue;

/** Resolves the flat canvas paint independently of any foreground pixels. */
final class RasterBackground {
  private static final String PROPERTY = "background-color";
  private static final Value TRANSPARENT = new StringValue(CSSPrimitiveValue.CSS_IDENT, "transparent");
  private static final SVGColorManager COLOR = new SVGColorManager(PROPERTY, TRANSPARENT) {
    @Override
    public Value createValue(LexicalUnit value, CSSEngine engine) {
      if (value.getLexicalUnitType() == LexicalUnit.SAC_IDENT && value.getStringValue().equalsIgnoreCase("transparent")) {
        return TRANSPARENT;
      }
      return super.createValue(value, engine);
    }

    @Override
    public Value computeValue(CSSStylableElement element, String pseudo, CSSEngine engine, int index, StyleMap map,
        Value value) {
      return value == TRANSPARENT ? value : super.computeValue(element, pseudo, engine, index, map, value);
    }
  };

  // Batik does not normally paint the CSS background of the outer SVG. Its own selector and cascade machinery
  // can resolve the solid color consistently for a stylesheet or a style attribute.
  static final SVGDOMImplementation DOM = new SVGDOMImplementation();

  static {
    DOM.registerCustomCSSValueManager(COLOR);
    DOM.registerCustomCSSShorthandManager(new ShorthandManager() {
      @Override
      public String getPropertyName() {
        return "background";
      }

      @Override
      public boolean isAnimatableProperty() {
        return false;
      }

      @Override
      public boolean isAdditiveProperty() {
        return false;
      }

      @Override
      public void setValues(CSSEngine engine, PropertyHandler handler, LexicalUnit value, boolean important) {
        LexicalUnit color = CSSLexicalUnit.createString(LexicalUnit.SAC_IDENT, "transparent", null);
        for (LexicalUnit part = value; part != null; part = part.getNextLexicalUnit()) {
          try {
            COLOR.createValue(part, engine);
            color = part;
          } catch (DOMException ignored) {
            // Image, positioning and repeat components do not supply a solid color.
          }
        }
        handler.property(PROPERTY, color, important);
      }
    });
  }

  private RasterBackground() {}

  static Color matte(Element svg) {
    CSSEngine engine = CSSUtilities.getCSSEngine(svg);
    int property = engine.getPropertyIndex(PROPERTY);
    Value value = property < 0 ? TRANSPARENT : CSSUtilities.getComputedStyle(svg, property);
    return value.getPrimitiveType() == CSSPrimitiveValue.CSS_RGBCOLOR
        ? PaintServer.convertColor(value, 1) : Color.WHITE;
  }

  static Color behindInk(GraphicsNode root, AffineTransform renderTransform, int width, int height, Color matte) {
    // A solid leading rectangle is a background when it covers the output canvas. Use the rendered
    // GVT geometry and paint so percentages, transforms, and the stylesheet cascade are respected.
    if (!(firstLeaf(root) instanceof ShapeNode shape) || !(shape.getShape() instanceof Rectangle2D rectangle)) {
      return matte;
    }
    AffineTransform transform = new AffineTransform(renderTransform);
    transform.concatenate(shape.getGlobalTransform());
    var interior = new Rectangle2D.Double(0.25, 0.25, Math.max(0.5, width - 0.5), Math.max(0.5, height - 0.5));
    if (!transform.createTransformedShape(rectangle).contains(interior)) {
      return matte;
    }
    Color fill = fillColor(shape.getShapePainter());
    if (fill == null) {
      return matte;
    }
    float opacity = fill.getAlpha() / 255f;
    for (GraphicsNode node = shape; node != null; node = node.getParent()) {
      if (node.getMask() != null || node.getFilter() != null
          || node.getClip() != null && !(node instanceof CanvasGraphicsNode)) {
        return matte;
      }
      if (node.getComposite() instanceof AlphaComposite alpha) {
        if (alpha.getRule() != AlphaComposite.SRC_OVER) {
          return matte;
        }
        opacity *= alpha.getAlpha();
      }
    }
    return new Color(blend(fill.getRed(), matte.getRed(), opacity), blend(fill.getGreen(), matte.getGreen(), opacity),
        blend(fill.getBlue(), matte.getBlue(), opacity));
  }

  private static int blend(int foreground, int background, float opacity) {
    return Math.round(foreground * opacity + background * (1 - opacity));
  }

  private static GraphicsNode firstLeaf(GraphicsNode node) {
    if (!node.isVisible()) {
      return null;
    }
    if (node instanceof CompositeGraphicsNode group) {
      for (Object child : group.getChildren()) {
        GraphicsNode leaf = firstLeaf((GraphicsNode) child);
        if (leaf != null) {
          return leaf;
        }
      }
      return null;
    }
    return node.getPrimitiveBounds() == null ? null : node;
  }

  private static Color fillColor(ShapePainter painter) {
    if (painter instanceof FillShapePainter fill && fill.getPaint() instanceof Color color) {
      return color;
    }
    if (painter instanceof CompositeShapePainter composite) {
      for (int i = 0; i < composite.getShapePainterCount(); i++) {
        Color color = fillColor(composite.getShapePainter(i));
        if (color != null) {
          return color;
        }
      }
    }
    return null;
  }
}
