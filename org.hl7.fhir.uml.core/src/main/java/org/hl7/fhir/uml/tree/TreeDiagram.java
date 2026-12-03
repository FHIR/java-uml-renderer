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
package org.hl7.fhir.uml.tree;

import java.util.List;
import org.hl7.fhir.uml.model.CommonCommands;
import org.hl7.fhir.uml.style.SkinparamStore;
import org.hl7.fhir.uml.style.StyleSheet;

/**
 * A parsed mindmap or WBS diagram: the trees, the layout direction, and the page level settings read from the same
 * source (skinparams, style blocks, title and the other common commands).
 *
 * @param kind mindmap or WBS
 * @param roots the trees, in source order; each root has level 0
 * @param direction the layout direction
 * @param skinparams the document's skinparams
 * @param sheet the rules of the style blocks
 * @param commands title, header, footer, caption, legend, scale
 * @param theme the name given to {@code !theme}, or null
 */
public record TreeDiagram(Kind kind, List<TreeNode> roots, Direction direction, SkinparamStore skinparams,
    StyleSheet sheet, CommonCommands commands, String theme) {

  /** The diagram kinds this family renders. */
  public enum Kind {
    MINDMAP("MINDMAP", "mindmapdiagram"), WBS("WBS", "wbsdiagram");

    private final String svgType;
    private final String wrapper;

    Kind(String svgType, String wrapper) {
      this.svgType = svgType;
      this.wrapper = wrapper;
    }

    /** The value of {@code data-diagram-type}. */
    public String svgType() {
      return svgType;
    }

    /** The style wrapper selector, lower case. */
    public String wrapper() {
      return wrapper;
    }
  }

  /** Layout direction of a mindmap. */
  public enum Direction {
    LEFT_TO_RIGHT, RIGHT_TO_LEFT, TOP_TO_BOTTOM, BOTTOM_TO_TOP
  }
}
