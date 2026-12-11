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
package org.hl7.fhir.uml.graph.description;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.draw.DisplayTransform;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.shapes.ContainerShapes;
import org.hl7.fhir.uml.draw.shapes.Shape;
import org.hl7.fhir.uml.draw.shapes.ShapeKind;
import org.hl7.fhir.uml.draw.shapes.ShapeStyle;
import org.hl7.fhir.uml.draw.shapes.Shapes;
import org.hl7.fhir.uml.furniture.Body;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.graph.clazz.ClassLook;
import org.hl7.fhir.uml.graph.clazz.LinkDrawing;
import org.hl7.fhir.uml.graph.clazz.NoteBox;
import org.hl7.fhir.uml.graph.clazz.Relation;
import org.hl7.fhir.uml.layout.Box;
import org.hl7.fhir.uml.layout.ClusterSpec;
import org.hl7.fhir.uml.layout.Coord;
import org.hl7.fhir.uml.layout.EdgeRoute;
import org.hl7.fhir.uml.layout.EdgeSpec;
import org.hl7.fhir.uml.layout.Hint;
import org.hl7.fhir.uml.layout.LayeredLayoutEngine;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.LayoutGraph;
import org.hl7.fhir.uml.layout.LayoutOptions;
import org.hl7.fhir.uml.layout.LayoutResult;
import org.hl7.fhir.uml.layout.NodeShape;
import org.hl7.fhir.uml.layout.NodeSpec;
import org.hl7.fhir.uml.layout.NoteSpec;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.layout.Side;
import org.hl7.fhir.uml.layout.Size;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.Guillemets;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * One description diagram turned into a drawing (decision 0810): shapes and clusters sized from the shape library,
 * the layout graph built like the class scene's (decision 0500 mapping), laid out, and drawn with the oracle's
 * structural markers (oracle-svg-structure.md) and creation-order numbering.
 */
final class DescriptionScene {

  private final DescriptionDiagram d;
  private final DescriptionLook look;
  private final ClassLook cl;
  private final TextMeasurer m;
  private final Limits limits;
  /** The block's absolute deadline ({@link System#nanoTime()} scale, read through {@link LayoutClock}). */
  private final long deadline;
  private int tick;
  private final List<String> problems = new ArrayList<>();

  private final Map<String, Element> byId = new LinkedHashMap<>();
  private final List<Element> elements = new ArrayList<>();
  private final Set<String> clusters = new HashSet<>();
  private final Map<String, Leaf> leaves = new HashMap<>();
  private final Map<String, List<Element>> ports = new LinkedHashMap<>();
  private final Set<String> containersWithContents = new HashSet<>();
  private final Map<String, TextLayout> portLabels = new HashMap<>();
  private final Map<String, ClusterInfo> clusterInfo = new HashMap<>();
  private final Map<Integer, NoteBox> noteBoxes = new LinkedHashMap<>();
  private final Map<String, Integer> noteByAlias = new HashMap<>();
  private final Map<String, Integer> noteLinkCount = new HashMap<>();
  private final Map<String, Integer> numbers = new HashMap<>();
  private final Map<Integer, Integer> noteNameNumber = new HashMap<>();
  private boolean hideStereotype;
  /** Elements whose stereotype block is a sprite: their shape is not widened as for stereotype lines. */
  private final java.util.Set<String> spriteStereotype = new HashSet<>();
  /** Elements whose stereotype row is laid out but not drawn: an ArchiMate icon stands for it. */
  private final java.util.Set<String> hiddenStereotype = new HashSet<>();
  /** Elements whose stereotype row is an ArchiMate icon. */
  private final java.util.Set<String> archimateIcon = new HashSet<>();
  /** {@code url of X is [[...]]} lines: the link text by element name. */
  private final Map<String, String> urls = new HashMap<>();

  /** A shaped leaf element: the shape and its label. */
  private record Leaf(Element element, Shape shape, Label label, double width, double height) {
  }

  /** The label block of an element: stereotype lines over the name lines. */
  private record Label(TextLayout stereo, TextLayout name, double width, double height) {
  }

  /** A container drawn as a cluster. */
  private record ClusterInfo(TextLayout title, TextLayout stereo, ContainerShapes.ContainerKind kind) {
  }

  private record PortNeighbour(String container, String neighbour) {
  }

  DescriptionScene(DescriptionDiagram d, DescriptionLook look, TextMeasurer m, Limits limits, long deadline) {
    this.deadline = deadline;
    this.d = d;
    this.look = look;
    this.cl = look.base();
    this.m = m;
    this.limits = limits;
    for (Element e : d.elements()) {
      elements.add(e);
      byId.put(e.id(), e);
      if (e.kind() == ElementKind.PORT) {
        ports.computeIfAbsent(e.parent(), k -> new ArrayList<>()).add(e);
      } else if (!e.parent().isEmpty()) {
        containersWithContents.add(e.parent());
      }
    }
    for (Directive dv : d.directives()) {
      if (dv.keyword().equals("url")) {
        for (String l : dv.lines()) {
          java.util.regex.Matcher um = Regex.on(Regex
              .compile("(?i)^url\\s+(?:of|for)\\s+(\\S+)\\s+(?:is\\s+)?\\[\\[(.*)\\]\\]\\s*$"), l.strip());
          if (um.matches()) {
            urls.put(um.group(1), um.group(2));
          }
        }
      }
      if (dv.keyword().equals("hide") || dv.keyword().equals("show")) {
        for (String l : dv.lines()) {
          if (Regex.matches(l.strip().toLowerCase(Locale.ROOT), "(hide|show)\\s+(<<.*>>\\s+)?stereotypes?")) {
            hideStereotype = l.strip().toLowerCase(Locale.ROOT).startsWith("hide");
          }
        }
      }
    }
  }

  List<Issue> issues(String file) {
    List<Issue> out = new ArrayList<>();
    for (String p : problems) {
      out.add(Issue.warning(file, 0, p));
    }
    return out;
  }

  // ------------------------------------------------------------------ numbering

  private record Event(int line, int kind, int seq, String key) {
  }

  private static int line(org.hl7.fhir.uml.source.SourceLine sl) {
    return sl == null ? Integer.MAX_VALUE : sl.line();
  }

  private static int sourceLine(org.hl7.fhir.uml.source.SourceLine sl) {
    return sl == null ? 0 : Math.max(0, sl.line() - 1);
  }

  /** The oracle numbers elements, containers, links and notes with one counter in creation order (class scene). */
  private static final java.util.regex.Pattern ANONYMOUS_ID = Regex.compile("\\.\\.\\d+$");

  private void number() {
    List<Event> ev = new ArrayList<>();
    int s = 0;
    for (Element e : elements) {
      ev.add(new Event(line(e.source()), clusters.contains(e.id()) ? 0 : 1, s++, "e:" + e.id()));
    }
    for (int i = 0; i < d.links().size(); i++) {
      ev.add(new Event(line(d.links().get(i).source()), 2, s++, "r:" + i));
    }
    for (int i = 0; i < d.notes().size(); i++) {
      ev.add(new Event(line(d.notes().get(i).source()), 3, s++, "n:" + i));
    }
    ev.sort((a, b) -> a.line() != b.line() ? Integer.compare(a.line(), b.line())
        : a.kind() != b.kind() ? Integer.compare(a.kind(), b.kind()) : Integer.compare(a.seq(), b.seq()));
    int n = 1;
    for (Event e : ev) {
      if (e.key().startsWith("n:")) {
        int idx = Integer.parseInt(e.key().substring(2));
        Note note = d.notes().get(idx);
        if (note.alias().isEmpty()) {
          noteNameNumber.put(idx, n++);
        }
        numbers.put(e.key(), n++);
        if (!note.target().isEmpty() || note.onLink()) {
          n++;
        }
      } else {
        if (e.key().startsWith("r:") && inverted(d.links().get(Integer.parseInt(e.key().substring(2))))) {
          n++;
        }
        if (e.key().startsWith("e:") && Regex.on(ANONYMOUS_ID, e.key()).find()) {
          // a container without a name is first made under its generated name: one number is left unused (corpus
          // RIVO-Noord Functionaliteiten, using-rules; PRE-11)
          n++;
        }
        numbers.put(e.key(), n++);
      }
    }
  }

  /** An up or left link is stored the other way round by the oracle: one more number, ends swapped. */
  private static boolean inverted(Link l) {
    return l.direction() == Direction.UP || l.direction() == Direction.LEFT;
  }

  // ------------------------------------------------------------------ labels and shapes

  private static String norm0(String s) {
    return s == null ? "" : Guillemets.apply(s);
  }

  private static final String NBSP = "\u00A0";

  /**
   * The text of a name: {@code \n}, {@code \l} and {@code \r} break lines. In a text of several lines an empty line
   * draws a no-break space of its own and a line of spaces draws as many no-break spaces (spec/text-nonlatin.md
   * section 10); a label of spaces only draws nothing (see {@link #label}).
   */
  private static String text(String s) {
    if (s == null) {
      return "";
    }
    String[] lines = Regex.split(s, "\\\\[nlr]|\n", -1);
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < lines.length; i++) {
      String l = lines[i];
      if (lines.length > 1 && l.chars().allMatch(c -> c == ' ')) {
        l = l.isEmpty() ? NBSP : NBSP.repeat(l.length());
      }
      sb.append(i > 0 ? "\n" : "").append(l);
    }
    return sb.toString();
  }

  /**
   * Text drawn: a blank run on a line without ink (a line of spaces only) draws nothing, one beside ink is drawn
   * (as no-break spaces by the writer). A link's text counts as ink.
   */
  private List<org.hl7.fhir.uml.draw.Element> drawText(TextLayout t, double x, double y, Paint fill) {
    return drawText(t, x, y, fill, true);
  }

  /** As above; {@code words} writes Verdana text word by word ({@link TextDrawing#verdanaWords}). */
  private List<org.hl7.fhir.uml.draw.Element> drawText(TextLayout t, double x, double y, Paint fill, boolean words) {
    return drawText(t, x, y, fill, words, false);
  }

  /** As above; {@code keepBlank} keeps every blank run (a blank line draws a no-break space). */
  private List<org.hl7.fhir.uml.draw.Element> drawText(TextLayout t, double x, double y, Paint fill, boolean words,
      boolean keepBlank) {
    List<org.hl7.fhir.uml.draw.Element> els = TextDrawing.draw(t, x, y, fill, m);
    if (words) {
      els = TextDrawing.verdanaWords(els, m);
    }
    java.util.Set<Double> inked = new HashSet<>();
    for (org.hl7.fhir.uml.draw.Element e : els) {
      if (e instanceof org.hl7.fhir.uml.draw.TextRun r && !r.text().isBlank()) {
        inked.add(r.y());
      } else if (e instanceof org.hl7.fhir.uml.draw.Anchor a) {
        for (org.hl7.fhir.uml.draw.Element k : a.children()) {
          if (k instanceof org.hl7.fhir.uml.draw.TextRun r && !r.text().isBlank()) {
            inked.add(r.y());
          }
        }
      }
    }
    List<org.hl7.fhir.uml.draw.Element> out = new ArrayList<>();
    for (org.hl7.fhir.uml.draw.Element e : els) {
      if (!keepBlank && e instanceof org.hl7.fhir.uml.draw.TextRun r && r.text().isBlank()
          && !inked.contains(r.y())) {
        continue;
      }
      out.add(e);
    }
    return out;
  }

  /** Closes the styles a body line leaves open: the oracle ends them with the line. */
  private static String closeTags(String line) {
    return CreoleParser.closeTags(line);
  }

  /** {@code $name} or {@code $name{scale=N}} as a stereotype: a sprite (spec/sprites.md 5). */
  /** The scale option inside the braces of a sprite stereotype (possessive: a long digit run is read once). */
  private static final java.util.regex.Pattern SPRITE_SCALE_OPTION =
      Regex.compile("(?:^|,)\\s*+scale=(\\d++\\.?+\\d*+|\\.\\d++)\\s*+(?:,|$)");
  private static final java.util.regex.Pattern SPRITE_STEREOTYPE =
      Regex.compile("\\$([A-Za-z0-9_-]+)(?:\\{([^{}]*)\\}|,[^{}]*)?");

  /**
   * The stereotype block of an element, or null when there is none to show: the lines {@code «name»}, or, when a
   * stereotype is a sprite, only the last sprite stereotype drawn at its natural size (scaled by its {@code scale}
   * option), in black, in a row of its own. A sprite stereotype is shown even under {@code hide stereotype}, and one
   * with an undefined name shows nothing.
   */
  private TextLayout stereotypeLayout(Element e) {
    if (e.stereotypes().isEmpty()) {
      return null;
    }
    String spriteName = null;
    double scale = 1;
    boolean sprite = false;
    for (String st : e.stereotypes()) {
      java.util.regex.Matcher sm = Regex.on(SPRITE_STEREOTYPE, st);
      if (!sm.matches()) {
        continue;
      }
      double n = 1;
      if (sm.group(2) != null) {
        // only the scale option is read; a brace group of colour alone is not a sprite stereotype
        java.util.regex.Matcher scm = Regex.on(SPRITE_SCALE_OPTION, sm.group(2));
        if (!scm.find()) {
          continue;
        }
        n = Math.min(Double.parseDouble(scm.group(1)), 1000);
      }
      sprite = true;
      spriteName = sm.group(1);
      scale = n;
    }
    FontSpec f = look.stereotypeFont(e);
    if (sprite) {
      org.hl7.fhir.uml.text.Sprite sp = org.hl7.fhir.uml.text.SpriteSet.current().find(spriteName);
      if (sp == null) {
        return null;
      }
      // the text layer scales a sprite by font size / 13: this icon scale makes the factor exactly the option
      org.hl7.fhir.uml.text.TextStyle style = org.hl7.fhir.uml.text.TextStyle.PLAIN
          .withColor(org.hl7.fhir.uml.style.Color.rgb(0, 0, 0))
          .withIcon(new org.hl7.fhir.uml.text.TextStyle.Icon(spriteName, 13 / f.size() * scale, sp, null));
      org.hl7.fhir.uml.text.RichText rt = new org.hl7.fhir.uml.text.RichText(List.of(
          new org.hl7.fhir.uml.text.RichText.Line(List.of(new org.hl7.fhir.uml.text.Run("", style)), Align.CENTER)));
      spriteStereotype.add(e.id());
      return TextBlockLayout.layout(rt, m, org.hl7.fhir.uml.text.LayoutOptions.of(f, Align.CENTER));
    }
    if (hideStereotype) {
      return null;
    }
    StringBuilder sb = new StringBuilder();
    StringBuilder all = new StringBuilder();
    String icon = null;
    for (String st : e.stereotypes()) {
      all.append(all.length() > 0 ? "\n" : "").append('«').append(st).append('»');
      // an ArchiMate element shows the icon of a stereotype the library knows, not its name (corpus RIVO-Noord
      // Functionaliteiten); one it does not know is written (CMP-16/b: implementation-work-package)
      if (e.kind() == ElementKind.ARCHIMATE && org.hl7.fhir.uml.text.SpriteSet.hasArchimate(st)) {
        if (icon == null) {
          icon = st;
        }
        continue;
      }
      sb.append(sb.length() > 0 ? "\n" : "").append('«').append(st).append('»');
    }
    if (sb.length() == 0 && icon != null) {
      // the icon is a 20 x 20 row of its own (description.md 15.1)
      org.hl7.fhir.uml.text.Sprite sp = org.hl7.fhir.uml.text.SpriteSet.useArchimate(icon);
      if (sp != null) {
        org.hl7.fhir.uml.text.TextStyle style = org.hl7.fhir.uml.text.TextStyle.PLAIN
            .withColor(org.hl7.fhir.uml.style.Color.rgb(0, 0, 0))
            .withIcon(new org.hl7.fhir.uml.text.TextStyle.Icon("archimate/" + icon, 13 / f.size(), sp, null));
        org.hl7.fhir.uml.text.RichText rt = new org.hl7.fhir.uml.text.RichText(List.of(
            new org.hl7.fhir.uml.text.RichText.Line(List.of(new org.hl7.fhir.uml.text.Run("", style)), Align.CENTER)));
        archimateIcon.add(e.id());
        return TextBlockLayout.layout(rt, m, org.hl7.fhir.uml.text.LayoutOptions.of(f, Align.CENTER));
      }
    }
    if (sb.length() == 0) {
      // the icon replaces the name but the row keeps its size (PRE-11-archimate-corpus-form: official box 112 x 43.7)
      hiddenStereotype.add(e.id());
      sb = all;
    }
    return TextBlockLayout.layout(CreoleParser.parseLabel(sb.toString()), m,
        org.hl7.fhir.uml.text.LayoutOptions.of(f, Align.CENTER));
  }

  private Label label(Element e) {
    FontSpec f = look.font(e);
    Align align = e.bracketBody() ? Align.LEFT : look.align();
    org.hl7.fhir.uml.text.LayoutOptions opts = org.hl7.fhir.uml.text.LayoutOptions.of(f, align);
    TextLayout name;
    if (e.bracketBody()) {
      List<String> body = new ArrayList<>();
      int indent = -1;
      for (String l : e.body()) {
        if (!l.isBlank()) {
          indent = l.length() - l.stripLeading().length();
          break;
        }
      }
      // the indentation of the first line is dropped from every line (as far as a line has it), the rest of it is
      // kept (corpus ndh insranceplanPayByService, ITI.DSUBm model_MHD2 and model_DSUBonFHIR)
      for (String l : e.body()) {
        int cut = Math.min(indent, l.length() - l.stripLeading().length());
        body.add(closeTags(l.isBlank() ? "\u00a0" : l.substring(cut)));
      }
      name = TextBlockLayout.layout(CreoleParser.parse(String.join("\n", body)), m, opts);
    } else if (e.display().isBlank()) {
      // a label of only spaces: no text at all, a bare 20 x 20 box (corpus bvdh jwg-api, C_Hidden)
      name = new TextLayout(0, 0, List.of(), List.of(), List.of());
    } else {
      // a label of several lines takes the block syntax too: a heading, a rule line (corpus cms-qmd logic-layers,
      // fhir-registry-protocols-ig journeymap)
      String shown = text(norm0(e.display()));
      // a line of just == is a double rule, as the long form is (journeymap)
      shown = Regex.replaceAll(shown, "(?m)^==$", "====");
      name = TextBlockLayout.layout(shown.indexOf('\n') >= 0 ? CreoleParser.parse(shown) : CreoleParser.parseLabel(shown),
          m, opts);
    }
    TextLayout stereo = stereotypeLayout(e);
    // an ArchiMate icon is a 20 wide row
    double stereoW = stereo == null ? 0 : archimateIcon.contains(e.id()) ? 20 : stereo.width();
    double w = Math.max(name.width(), stereoW);
    double minW = look.resolver().number("minclasswidth", Selector.NONE).orElse(0);
    if (minW > 0 && (e.kind() == ElementKind.AGENT || e.kind() == ElementKind.RECTANGLE)) {
      w = Math.max(w, minW);
    }
    // a style rule's MinimumWidth (the ArchiMate library's element rule, 120) is the least width of a label block
    double styleMin = look.resolver().number("defaultminimumwidth", Selector.NONE).orElse(0);
    if (styleMin > 0 && (e.kind() == ElementKind.AGENT || e.kind() == ElementKind.RECTANGLE
        || e.kind() == ElementKind.ARCHIMATE)) {
      w = Math.max(w, styleMin);
    }
    double h = name.height() + (stereo == null ? 0 : stereo.height());
    return new Label(stereo, name, w, h);
  }

  private static ShapeKind shapeKind(ElementKind k) {
    return switch (k) {
      case AGENT, RECTANGLE, ARCHIMATE, PORT -> ShapeKind.RECTANGLE;
      case COMPONENT -> ShapeKind.COMPONENT;
      case NODE -> ShapeKind.NODE;
      case CLOUD -> ShapeKind.CLOUD;
      case FOLDER, PACKAGE -> ShapeKind.FOLDER;
      case FRAME -> ShapeKind.FRAME;
      case DATABASE -> ShapeKind.DATABASE;
      case CARD -> ShapeKind.CARD;
      case STORAGE -> ShapeKind.STORAGE;
      case ARTIFACT -> ShapeKind.ARTIFACT;
      case FILE -> ShapeKind.FILE;
      case COLLECTIONS -> ShapeKind.COLLECTIONS;
      case QUEUE -> ShapeKind.QUEUE;
      case STACK -> ShapeKind.STACK;
      case ACTOR -> ShapeKind.ACTOR;
      case USECASE -> ShapeKind.USECASE;
      case INTERFACE, CIRCLE -> ShapeKind.INTERFACE;
      case PERSON -> ShapeKind.PERSON;
      case HEXAGON, LABEL -> ShapeKind.LABEL;
      case BOUNDARY -> ShapeKind.BOUNDARY;
      case CONTROL -> ShapeKind.CONTROL;
      case ENTITY -> ShapeKind.ENTITY;
      case ACTION -> ShapeKind.ACTION;
      case PROCESS -> ShapeKind.PROCESS;
    };
  }

  private static ContainerShapes.ContainerKind containerKind(ElementKind k) {
    return switch (k) {
      case CARD -> ContainerShapes.ContainerKind.CARD;
      case STORAGE -> ContainerShapes.ContainerKind.STORAGE;
      case ARTIFACT -> ContainerShapes.ContainerKind.ARTIFACT;
      case COMPONENT -> ContainerShapes.ContainerKind.COMPONENT;
      case FRAME -> ContainerShapes.ContainerKind.FRAME;
      case PACKAGE -> ContainerShapes.ContainerKind.PACKAGE;
      case FOLDER -> ContainerShapes.ContainerKind.FOLDER;
      case NODE -> ContainerShapes.ContainerKind.NODE;
      case DATABASE -> ContainerShapes.ContainerKind.DATABASE;
      case FILE -> ContainerShapes.ContainerKind.FILE;
      case QUEUE -> ContainerShapes.ContainerKind.QUEUE;
      case STACK -> ContainerShapes.ContainerKind.STACK;
      case HEXAGON -> ContainerShapes.ContainerKind.HEXAGON;
      case ACTION -> ContainerShapes.ContainerKind.ACTION;
      case PROCESS -> ContainerShapes.ContainerKind.PROCESS;
      default -> ContainerShapes.ContainerKind.RECTANGLE;
    };
  }

  /** The container keyword an element is drawn as: a package follows {@code skinparam packageStyle}. */
  private ElementKind effective(Element e) {
    if (e.kind() != ElementKind.PACKAGE) {
      return e.kind();
    }
    return switch (look.packageStyle()) {
      case "rectangle", "rect" -> ElementKind.RECTANGLE;
      case "folder" -> ElementKind.FOLDER;
      case "frame" -> ElementKind.FRAME;
      case "cloud" -> ElementKind.CLOUD;
      case "database" -> ElementKind.DATABASE;
      case "node" -> ElementKind.NODE;
      case "card" -> ElementKind.CARD;
      case "storage" -> ElementKind.STORAGE;
      case "artifact" -> ElementKind.ARTIFACT;
      case "file" -> ElementKind.FILE;
      default -> ElementKind.PACKAGE;
    };
  }

  private Leaf leaf(Element e) {
    Label lb = label(e);
    ShapeStyle st = look.shape(e, lb.stereo() != null && !spriteStereotype.contains(e.id()) && !archimateIcon.contains(e.id()));
    Shape s = Shapes.entity(shapeKind(e.kind()), lb.width(), lb.height(), st);
    if (e.kind() == ElementKind.PACKAGE) {
      // an empty package without braces: the tab holds the (bold) alias, the quoted label is the body text
      // (spec 4.6, CMP-04/p: tab 25.5 wider than the alias, body 17 below the tab)
      String tabText = text(norm0(e.id().substring(e.id().lastIndexOf('.') + 1)));
      TextLayout tt = TextBlockLayout.layout(CreoleParser.parseLabel(tabText),
          m, org.hl7.fhir.uml.text.LayoutOptions.of(look.containerFont(e), Align.LEFT));
      boolean named = !text(norm0(e.display())).equals(tabText);
      double bodyW = named ? lb.width() : 0;
      double bodyH = named ? lb.height() : 0;
      double w = Math.max(bodyW, tt.width() + 12.5) + 30;
      double h = 22.488 + bodyH + 17;
      ContainerShapes.Outline o = ContainerShapes.outline(ContainerShapes.ContainerKind.PACKAGE, w, h,
          tt.width() + 12.5, st.fill(), st.line(), 2.5);
      List<org.hl7.fhir.uml.draw.Element> els = new ArrayList<>(o.elements());
      els.addAll(TextDrawing.draw(tt, 10, 12.953, look.containerTextColour(e), m));
      s = new Shape(w, h, els, 10, 29.488, false, false);
      lb = named ? lb : new Label(null, TextBlockLayout.layout(CreoleParser.parseLabel(""), m,
          org.hl7.fhir.uml.text.LayoutOptions.of(look.font(e), Align.LEFT)), 0, 0);
    }
    return new Leaf(e, s, lb, s.width(), s.totalHeight(lb.height()));
  }

  // ------------------------------------------------------------------ building

  /** Stops the scene once the deadline has passed; the clock is read every few calls. */
  private void checkTime() {
    if ((++tick & 15) == 0) {
      LayoutClock.check(deadline);
    }
  }

  Body build() {
    // nothing is measured once the deadline has passed (decision 1416)
    LayoutClock.check(deadline);
    for (Element e : elements) {
      if (!e.parent().isEmpty()) {
        clusters.add(e.parent());
      }
    }
    number();
    for (int i = 0; i < d.notes().size(); i++) {
      checkTime();
      Note n = d.notes().get(i);
      noteBoxes.put(i, new NoteBox(n.lines(), n.colour(), null, cl, m));
      if (!n.alias().isEmpty()) {
        noteByAlias.put(n.alias(), i);
      }
    }
    LayoutOptions opt = LayoutOptions.defaults().withLabelledRankGaps().withLongestPair(true)
        .withDirection(d.leftToRight() ? org.hl7.fhir.uml.layout.Direction.LEFT_TO_RIGHT
            : org.hl7.fhir.uml.layout.Direction.TOP_TO_BOTTOM);
    double nodesep = look.resolver().number("nodesep", Selector.NONE).orElse(-1);
    if (nodesep >= 1) {
      opt = opt.withNodeSep(nodesep);
    }
    Map<String, Double> portWidths = new HashMap<>();
    for (var entry : ports.entrySet()) {
      List<Element> row = entry.getValue();
      boolean wideBottomRow = false;
      for (Element port : row) {
        checkTime();
        TextLayout label = TextBlockLayout.layout(CreoleParser.parseLabel(text(norm0(port.display()))), m,
            org.hl7.fhir.uml.text.LayoutOptions.of(look.font(port), Align.CENTER));
        portLabels.put(port.id(), label);
        wideBottomRow |= label.width() > 16 + opt.nodeSep();
      }
      // A long label can fill the gap below a neighbouring square. Reserve the actual label widths for that row.
      wideBottomRow &= row.size() > 1 && portSide(entry.getKey()) == Side.BOTTOM;
      for (Element port : row) {
        double labelWidth = portLabels.get(port.id()).width();
        double width = d.leftToRight() ? Math.max(12, labelWidth) : wideBottomRow ? Math.max(16, labelWidth) : 16;
        portWidths.put(port.id(), width);
      }
    }
    LayoutGraph.Builder gb = LayoutGraph.builder();
    List<String> order = new ArrayList<>(numbers.keySet());
    order.removeIf(k -> k.startsWith("r:"));
    order.sort((a, b) -> Integer.compare(numbers.get(a), numbers.get(b)));
    List<NodeSpec> rightPorts = new ArrayList<>();
    for (String k : order) {
      checkTime();
      if (k.startsWith("e:")) {
        Element e = byId.get(k.substring(2));
        if (e == null) {
          continue;
        }
        if (clusters.contains(e.id())) {
          gb.cluster(clusterSpec(e, portWidths));
        } else if (e.kind() == ElementKind.PORT) {
          Side side = portSide(e.parent());
          NodeSpec spec = new NodeSpec(k, portWidths.get(e.id()), d.leftToRight() ? 24 : 12, NodeShape.PORT,
              clusterOf(e.parent())).onBorder(side);
          if (side == Side.RIGHT) {
            rightPorts.add(spec);
          } else {
            gb.node(spec);
          }
        } else {
          Leaf lf = leaf(e);
          leaves.put(e.id(), lf);
          NodeShape ns = e.kind() == ElementKind.USECASE ? NodeShape.ELLIPSE : NodeShape.RECTANGLE;
          NodeSpec spec = new NodeSpec("e:" + e.id(), lf.width(), lf.height(), ns, clusterOf(e.parent()));
          spec = spec.withFlatFanBox(switch (e.kind()) {
            case AGENT, RECTANGLE, USECASE -> new Box(0, 0, lf.width(), lf.height());
            // The measured TB stick-figure actor includes its name. Wider names and alternate figures are unprobed.
            case ACTOR -> !d.leftToRight() && lf.width() <= 27 && lf.height() <= 78 && lf.shape().height() == 58
                ? new Box(lf.width() / 2 - 13.5, 0, 27, 78) : null;
            default -> null;
          });
          gb.node(e.container() ? spec.asSolo() : spec);
        }
      } else {
        int idx = Integer.parseInt(k.substring(2));
        Note n = d.notes().get(idx);
        if (n.onLink()) {
          continue;
        }
        NoteBox nb = noteBoxes.get(idx);
        gb.node(new NodeSpec(noteNode(idx), nb.width, nb.height, null, clusterOf(noteGroup(n))).withFlatFanBox(null));
      }
    }
    rightPorts.forEach(gb::node);
    // links
    Map<Integer, Integer> linkNote = new HashMap<>();
    for (int i = 0; i < d.notes().size(); i++) {
      checkTime();
      Note n = d.notes().get(i);
      if (n.onLink() && n.linkIndex() >= 0) {
        linkNote.put(n.linkIndex(), i);
      }
    }
    Set<PortNeighbour> incoming = new HashSet<>();
    for (Link l : d.links()) {
      checkTime();
      Element target = byId.get(l.to());
      if (!d.leftToRight() && target != null && target.kind() == ElementKind.PORT
          && l.direction() == null && l.length() > 1 && outsidePortContainer(l.from(), target.parent())) {
        incoming.add(new PortNeighbour(target.parent(), l.from()));
      }
      for (String id : List.of(l.from(), l.to())) {
        String nn = node(id);
        if (nn != null && nn.startsWith("n:")) {
          noteLinkCount.merge(nn, 1, Integer::sum);
        }
      }
    }
    List<Integer> drawn = new ArrayList<>();
    for (int i = 0; i < d.links().size(); i++) {
      checkTime();
      addEdge(gb, i, d.links().get(i), linkNote.get(i), drawn, incoming);
    }
    for (List<Element> row : ports.values()) {
      for (int j = 1; j < row.size(); j++) {
        checkTime();
        // A border occupies one rank. Top-to-bottom descriptions put the first declared port on the right.
        String earlier = "e:" + row.get(j - 1).id();
        String later = "e:" + row.get(j).id();
        gb.edge(EdgeSpec.of("port-row:" + later, d.leftToRight() ? earlier : later,
            d.leftToRight() ? later : earlier).withMinLength(0).withHidden(true));
      }
    }
    for (Map.Entry<Integer, NoteBox> en : noteBoxes.entrySet()) {
      checkTime();
      Note n = d.notes().get(en.getKey());
      if (n.onLink() || n.target().isEmpty()) {
        continue;
      }
      String t = target(n.target());
      if (t == null) {
        continue;
      }
      Side side = switch (n.side()) {
        case "left" -> Side.LEFT;
        case "top" -> Side.TOP;
        case "bottom" -> Side.BOTTOM;
        default -> Side.RIGHT;
      };
      gb.note(new NoteSpec(noteNode(en.getKey()), t, side));
    }
    LayoutGraph graph = gb.build();
    problems.addAll(graph.issues());
    double ranksep = look.resolver().number("ranksep", Selector.NONE).orElse(-1);
    if (ranksep >= 1) {
      opt = opt.withRankSep(ranksep);
    }
    if (limits != null) {
      opt = opt.withBudget(LayoutClock.left(deadline));
    }
    LayoutResult lr = new LayeredLayoutEngine().layout(graph, opt);
    // a layout that ran out of time is the budget error with no image, as for class diagrams (decision 1416); what
    // degrades within the budget (a size cap, a step's own time slice, a step that failed) is still drawn simply and
    // warned about
    LayoutClock.check(deadline);
    if (lr.degraded()) {
      problems.add("a step of the layout reached its limit; a simpler layout was used");
    }
    return draw(lr, drawn, linkNote);
  }

  private ClusterSpec clusterSpec(Element e, Map<String, Double> portWidths) {
    FontSpec f = look.containerFont(e);
    TextLayout t = TextBlockLayout.layout(CreoleParser.parseLabel(text(norm0(e.display()))), m,
        org.hl7.fhir.uml.text.LayoutOptions.of(f, Align.CENTER));
    ContainerShapes.ContainerKind ck = containerKind(effective(e));
    TextLayout stereo = stereotypeLayout(e);
    clusterInfo.put(e.id(), new ClusterInfo(t, stereo, ck));
    double th = Math.max(t.height(), 16.488);
    double top = 26.5 + th + (stereo == null ? 0 : stereo.height());
    double side = 16;
    double bottom = 16;
    double right = side;
    double minWidth = Math.floor(t.width()) + 16;
    double minHeight = 0;
    if (ck == ContainerShapes.ContainerKind.NODE) {
      top += 9;
      side += 10;
      right += 10;
      bottom += 4;
    } else if (ck == ContainerShapes.ContainerKind.DATABASE) {
      top += 15;
    }
    String parent = e.parent().isEmpty() || !clusters.contains(e.parent()) ? null : "g:" + e.parent();
    List<Element> members = ports.get(e.id());
    if (members != null) {
      boolean portOnly = !containersWithContents.contains(e.id());
      // A row must still fit when rank constraints put several ports at the same position along the border.
      switch (portSide(e.id())) {
        case LEFT -> {
          if (portOnly) {
            top = members.size() == 1 ? 37 : 6;
            side = 0;
            right = 0;
            bottom = 6;
            minWidth = Math.ceil(t.width() + 9);
          }
          minHeight = members.size() * 24.0;
        }
        case RIGHT -> { /* the node keeps its normal padding around the child */ }
        case BOTTOM -> {
          if (portOnly) {
            side = 10;
            right = 10;
            top -= 6;
            bottom = 0;
          }
          minWidth = Math.max(minWidth, members.stream().mapToDouble(port -> portWidths.get(port.id())).sum());
        }
        default -> throw new IllegalStateException("Unexpected port border");
      }
    }
    return new ClusterSpec("g:" + e.id(), parent, top, side, right, bottom, minWidth, minHeight);
  }

  private Side portSide(String id) {
    if (d.leftToRight()) {
      return Side.LEFT;
    }
    Element parent = byId.get(id);
    return parent != null && parent.kind() == ElementKind.NODE && containersWithContents.contains(id)
        && ports.get(id).size() == 1
        ? Side.RIGHT : Side.BOTTOM;
  }

  private boolean outsidePortContainer(String id, String container) {
    return !id.equals(container) && !id.startsWith(container + ".");
  }

  private String clusterOf(String g) {
    return g == null || g.isEmpty() || !clusters.contains(g) ? null : "g:" + g;
  }

  /**
   * The container a note is laid out in: the one whose block it was written in. A note written outside the block, even
   * one that names a member, is a root-level node (graph-layout.md 20.4, R-N1); a note on a container sits beside it.
   */
  private String noteGroup(Note n) {
    if (!n.group().isEmpty()) {
      return n.group();
    }
    Element t = n.target().isEmpty() ? null : byId.get(n.target());
    if (t != null && clusters.contains(t.id())) {
      return t.parent().isEmpty() ? null : t.parent();
    }
    return null;
  }

  private String noteNode(int idx) {
    return "n:" + idx;
  }

  /** The layout node of a link end: a leaf, a cluster, or a floating note by alias. */
  private String node(String id) {
    Integer n = noteByAlias.get(id);
    if (byId.containsKey(id)) {
      return (clusters.contains(id) ? "g:" : "e:") + id;
    }
    return n == null ? null : noteNode(n);
  }

  private String target(String id) {
    return node(id);
  }

  private TextLayout labelOf(String text0) {
    // a label of two quotes (the ArchiMate library's default) is a blank label: one no-break space that takes room
    String text = text0.strip().equals("\"\"") ? "\u00A0" : text0;
    // skinparam maxMessageSize writes the link labels, and only them, word by word without breaking them (defaults.md 10)
    double mm = cl.resolver().number("maxmessagesize", org.hl7.fhir.uml.style.Selector.NONE).orElse(0);
    if (mm > 0 && org.hl7.fhir.uml.text.WrapContext.current() <= 0) {
      return org.hl7.fhir.uml.text.WrapContext.with(org.hl7.fhir.uml.text.WrapContext.NEVER_BREAK, () -> LinkDrawing.labelLayout(norm(text), cl, m, Align.LEFT));
    }
    return LinkDrawing.labelLayout(norm(text), cl, m, Align.LEFT);
  }

  /** A quoted label loses its quotes. */
  private static String norm(String s) {
    String t = s.strip();
    if (t.length() >= 2 && t.startsWith("\"") && t.endsWith("\"")) {
      t = t.substring(1, t.length() - 1);
    }
    return t; // written guillemets are converted by the label layout, after its whole-label strip
  }

  private static Size size(TextLayout t) {
    return new Size(t.width(), t.height());
  }

  private boolean pointerNote(String node) {
    return node.startsWith("n:") && noteLinkCount.getOrDefault(node, 0) == 1;
  }

  private void addEdge(LayoutGraph.Builder gb, int i, Link l, Integer noteIdx, List<Integer> drawn,
      Set<PortNeighbour> incoming) {
    String a = node(l.from());
    String b = node(l.to());
    if (a == null || b == null) {
      return;
    }
    Size label = null;
    if (l.label() != null && !l.label().isEmpty()) {
      label = size(labelOf(l.label()));
    }
    if (noteIdx != null) {
      // a note on the link sits in the rank gap, the link's own label above it (graph-layout.md 17.7)
      NoteBox nb = noteBoxes.get(noteIdx);
      double nw = Math.floor(nb.width) + (isFlat(l) || d.leftToRight() ? 6.1 : 2);
      label = new Size(Math.max(label == null ? 0 : label.width(), nw),
          (label == null ? 0 : label.height() + 1.7) + nb.height + 6);
    }
    Size tail = l.fromLabel() == null || l.fromLabel().isEmpty() ? null : size(labelOf(l.fromLabel()));
    Size head = l.toLabel() == null || l.toLabel().isEmpty() ? null : size(labelOf(l.toLabel()));
    Hint hint = l.direction() == null ? Hint.NONE : switch (l.direction()) {
      case UP -> Hint.UP;
      case DOWN -> Hint.DOWN;
      case LEFT -> Hint.LEFT;
      case RIGHT -> Hint.RIGHT;
    };
    Element source = byId.get(l.from());
    if (hint == Hint.NONE && l.length() > 1 && source != null && source.kind() == ElementKind.PORT
        && incoming.contains(new PortNeighbour(source.parent(), l.to()))) {
      // Opposing links to siblings share a rank constraint, but keep their own arrow directions (CMP-09/c).
      hint = Hint.UP;
    }
    boolean noteEnd = pointerNote(a) || pointerNote(b);
    gb.edge(new EdgeSpec("r" + i, a, b, Math.max(0, l.length() - 1), hint, l.hidden(), noteEnd ? null : label,
        noteEnd ? null : tail, noteEnd ? null : head, LinkDrawing.inset(end(l.leftEnd())),
        LinkDrawing.inset(end(l.rightEnd()))).withNoteLabel(noteIdx != null)
        .withFlatFanInsets(LinkDrawing.flatFanInset(end(l.leftEnd())), LinkDrawing.flatFanInset(end(l.rightEnd()))));
    if (!l.hidden() && !noteEnd) {
      drawn.add(i);
    }
  }

  /** A one-dash link (or a left/right hint) keeps its ends on one rank. */
  private static boolean isFlat(Link l) {
    return l.direction() == Direction.LEFT || l.direction() == Direction.RIGHT
        || l.direction() == null && l.length() <= 1;
  }

  private static Relation.End end(LinkEnd e) {
    return Relation.End.valueOf(e.name());
  }

  // ------------------------------------------------------------------ drawing

  private record Drawn(int group, int num, org.hl7.fhir.uml.draw.Element element) {
  }

  private int groupOrder(String id) {
    if (id == null || id.isEmpty()) {
      return -1;
    }
    for (int i = 0; i < elements.size(); i++) {
      if (elements.get(i).id().equals(id)) {
        return i;
      }
    }
    return -1;
  }

  private static String ent(Integer n) {
    return String.format(Locale.ROOT, "ent%04d", n == null ? 0 : n);
  }

  private static String qn(String id) {
    StringBuilder b = new StringBuilder();
    id.codePoints().forEach(c -> b.append(c < 128 && (Character.isLetterOrDigit(c) || "_ .-".indexOf(c) >= 0)
        ? (char) c : '.'));
    return b.toString();
  }

  private String noteName(int idx) {
    Note n = d.notes().get(idx);
    String g = n.group();
    String prefix = g.isEmpty() ? "" : g + ".";
    if (!n.alias().isEmpty()) {
      return prefix + n.alias();
    }
    Integer k = noteNameNumber.get(idx);
    return prefix + "GMN" + (k == null ? idx : k);
  }

  private Body draw(LayoutResult lr, List<Integer> drawn, Map<Integer, Integer> linkNote) {
    List<org.hl7.fhir.uml.draw.Element> out = new ArrayList<>();
    for (Element e : elements) {
      Box b = lr.clusters().get("g:" + e.id());
      if (b == null || !clusters.contains(e.id())) {
        continue;
      }
      out.add(drawCluster(e, b, Markers.of("cluster").qualifiedName(qn(e.id())).id(ent(numbers.get("e:" + e.id())))
          .sourceLine(sourceLine(e.source()))));
    }
    List<Drawn> nodes = new ArrayList<>();
    double left = 0;
    double top = 0;
    double portWidth = 0;
    double portHeight = 0;
    Set<String> above = new HashSet<>();
    if (d.leftToRight()) {
      for (List<Element> row : ports.values()) {
        if (row.size() > 1) {
          row.stream().filter(e -> lr.nodes().containsKey("e:" + e.id()))
              .sorted(java.util.Comparator.comparingDouble(e -> lr.nodes().get("e:" + e.id()).centerY()))
              .limit((row.size() + 1) / 2).forEach(e -> above.add(e.id()));
        }
      }
    }
    for (Map.Entry<Integer, NoteBox> en : noteBoxes.entrySet()) {
      Note n = d.notes().get(en.getKey());
      if (n.onLink()) {
        continue;
      }
      Box b = lr.nodes().get(noteNode(en.getKey()));
      if (b == null) {
        continue;
      }
      Box target = null;
      if (!n.target().isEmpty()) {
        String t = target(n.target());
        if (t != null && !t.startsWith("g:")) {
          target = lr.nodes().get(t);
        }
      } else if (!n.alias().isEmpty()) {
        target = linkedTarget(n.alias(), lr);
      }
      Integer num = numbers.get("n:" + en.getKey());
      String ng = noteGroup(n);
      nodes.add(new Drawn(groupOrder(ng == null || !clusters.contains(ng) ? "" : ng), num == null ? 0 : num,
          en.getValue().draw(b, target, Markers.of("entity").qualifiedName(qn(noteName(en.getKey()))).id(ent(num))
              .sourceLine(sourceLine(n.source())))));
    }
    for (Element e : elements) {
      Leaf lf = leaves.get(e.id());
      Box b = lr.nodes().get("e:" + e.id());
      TextLayout port = portLabels.get(e.id());
      if (b == null || lf == null && port == null) {
        continue;
      }
      Integer num = numbers.get("e:" + e.id());
      Markers markers = Markers.of("entity").qualifiedName(qn(e.id())).id(ent(num)).sourceLine(sourceLine(e.source()));
      org.hl7.fhir.uml.draw.Group drawing;
      if (port != null) {
        double x = b.centerX() - port.width() / 2;
        double y = above.contains(e.id()) ? b.centerY() - 18 - port.height() : b.centerY() + 6;
        drawing = drawPort(e, port, b, x, y, markers);
        left = Math.min(left, x - 7);
        top = Math.min(top, y - 4);
        portWidth = Math.max(portWidth, x + port.width() + 7);
        portHeight = Math.max(portHeight, y + port.height() + 7);
      } else {
        drawing = drawLeaf(lf, b, markers);
      }
      nodes.add(new Drawn(groupOrder(clusters.contains(e.parent()) ? e.parent() : ""), num == null ? 0 : num,
          drawing));
    }
    nodes.sort((p, q) -> p.group() != q.group() ? Integer.compare(p.group(), q.group())
        : Integer.compare(p.num(), q.num()));
    for (Drawn dn : nodes) {
      out.add(dn.element());
    }
    for (int i : drawn) {
      Link l = d.links().get(i);
      EdgeRoute route = lr.edges().get("r" + i);
      if (route == null || route.hidden() || route.path().isEmpty()) {
        continue;
      }
      Integer ln = linkNote.get(i);
      out.add(drawLink(l, i, route, ln == null ? null : noteBoxes.get(ln)));
    }
    // a note on a container is joined by a dashed link
    for (Map.Entry<Integer, NoteBox> en : noteBoxes.entrySet()) {
      Note n = d.notes().get(en.getKey());
      if (n.onLink() || n.target().isEmpty() || !clusters.contains(n.target())) {
        continue;
      }
      Box nb = lr.nodes().get(noteNode(en.getKey()));
      Box cb = lr.clusters().get("g:" + n.target());
      if (nb == null || cb == null) {
        continue;
      }
      int num = numbers.get("n:" + en.getKey()) + 1;
      PathData p = new PathData();
      Coord a = border(cb, nb);
      Coord b = border(nb, cb);
      p.moveTo(a.x(), a.y()).cubicTo((2 * a.x() + b.x()) / 3, (2 * a.y() + b.y()) / 3, (a.x() + 2 * b.x()) / 3,
          (a.y() + 2 * b.y()) / 3, b.x(), b.y());
      // a note above or left of the container is the first end of its link, as an up or left link is
      // (corpus fhir-registry-protocols-ig journeymap, RIVO-Noord Zorgviewer-comp-1)
      String ct = ent(numbers.get("e:" + n.target()));
      String nt = ent(numbers.get("n:" + en.getKey()));
      boolean noteFirst = n.side().equals("left") || n.side().equals("top");
      Markers mk = Markers.of("link").ends(noteFirst ? nt : ct, noteFirst ? ct : nt)
          .id("lnk" + num).linkType("association");
      out.add(new org.hl7.fhir.uml.draw.Group(mk, null, List.of(new PathShape(p, Paint.NONE,
          Stroke.dashed(look.arrowColour(), look.arrowThickness(), 7, 7)))));
    }
    double w = Math.max(Math.max(1, lr.width()), Math.ceil(portWidth)) - left;
    double h = Math.max(Math.max(1, lr.height()), Math.ceil(portHeight)) - top;
    return new Body(left == 0 && top == 0 ? out : DisplayTransform.translate(out, -left, -top), w, h,
        Math.max(Math.max(1, lr.exactWidth()), portWidth) - left,
        Math.max(Math.max(1, lr.exactHeight()), portHeight) - top);
  }

  private org.hl7.fhir.uml.draw.Group drawPort(Element e, TextLayout label, Box b, double x, double y, Markers markers) {
    Shape square = Shapes.port(look.shape(e, false));
    List<org.hl7.fhir.uml.draw.Element> els = new ArrayList<>(TextDrawing.draw(label, x, y, look.textColour(e), m));
    els.addAll(DisplayTransform.translate(square.elements(), b.centerX() - 6, b.centerY() - 6));
    return new org.hl7.fhir.uml.draw.Group(markers, null, LinkDrawing.wrapLink(urlOf(e), els));
  }

  private org.hl7.fhir.uml.draw.Group drawLeaf(Leaf lf, Box b, Markers markers) {
    Element e = lf.element();
    List<org.hl7.fhir.uml.draw.Element> els = new ArrayList<>(DisplayTransform.translate(lf.shape().elements(),
        b.x(), b.y()));
    Shape s = lf.shape();
    Label lb = lf.label();
    double bx = s.textCentered() ? b.x() + s.textX() - lb.width() / 2 : b.x() + s.textX();
    if (s.textCentered()) {
      // a centred block is centred on the entity box (a wider label widens the box)
      bx = b.x() + (b.width() - lb.width()) / 2;
    }
    double y = b.y() + s.textTop();
    Paint fill = look.textColour(e);
    if (lb.stereo() != null && s.textOutside()) {
      // the figure kinds draw their name first and the stereotype above the figure (CMP-06/f, CMP-08/f)
      els.addAll(label(lb.name(), e, bx + (lb.width() - lb.name().width()) / 2, y, fill, b, lf));
      if (!hiddenStereotype.contains(e.id())) {
        els.addAll(drawText(lb.stereo(), bx + (lb.width() - lb.stereo().width()) / 2, b.y(), fill));
      }
    } else {
      if (lb.stereo() != null) {
        if (archimateIcon.contains(e.id())) {
          // the icon sits 10 from the right edge under the library's right stereotype alignment, else it is centred
          boolean right = look.resolver().string("stereotypealignment", Selector.NONE).map(v -> v.strip()
              .equalsIgnoreCase("right")).orElse(false);
          double left = right ? b.right() - 30 : b.x() + (b.width() - 20) / 2;
          els.addAll(drawText(lb.stereo(), left - (lb.stereo().width() - 20) / 2, y, fill));
        } else if (!hiddenStereotype.contains(e.id())) {
          els.addAll(drawText(lb.stereo(), bx + (lb.width() - lb.stereo().width()) / 2, y, fill));
        }
        y += lb.stereo().height();
      }
      els.addAll(label(lb.name(), e, bx + (lb.width() - lb.name().width()) / 2, y, fill, b, lf));
    }
    return new org.hl7.fhir.uml.draw.Group(markers, null, LinkDrawing.wrapLink(urlOf(e), els));
  }

  /**
   * The name block. In a bracket body the horizontal rules span the box (1 inside each edge) in the outline colour
   * (CMP-01/e, CMP-02/d).
   */
  private List<org.hl7.fhir.uml.draw.Element> label(TextLayout t, Element e, double x, double y, Paint fill, Box b,
      Leaf lf) {
    // a use case's label is written whole (THM-05/plain), the other labels word by word
    // a blank line of a bracket body draws a no-break space (corpus ndh insranceplanPayByService)
    List<org.hl7.fhir.uml.draw.Element> els = drawText(t, x, y, fill, e.kind() != ElementKind.USECASE,
        e.bracketBody());
    if (!e.bracketBody()) {
      return els;
    }
    List<org.hl7.fhir.uml.draw.Element> out = new ArrayList<>();
    Paint rulePaint = look.shape(e, false).line().paint();
    for (org.hl7.fhir.uml.draw.Element el : els) {
      if (!(el instanceof org.hl7.fhir.uml.draw.Line)) {
        out.add(el);
      }
    }
    for (TextLayout.RuleLine r : t.rules()) {
      Stroke st = r.kind() == '.' ? new Stroke(rulePaint, 1, new double[] {1, 2}, false) : Stroke.of(rulePaint, 1);
      out.add(new org.hl7.fhir.uml.draw.Line(b.x() + 1, y + r.y(), b.right() - 1, y + r.y(), st));
    }
    return out;
  }

  private org.hl7.fhir.uml.draw.Group drawCluster(Element e, Box b, Markers markers) {
    ClusterInfo ci = clusterInfo.get(e.id());
    TextLayout title = ci.title();
    Stroke st = look.containerStroke(e);
    Paint fill = look.containerFill(e);
    double rx = look.shape(e, false).rx();
    List<org.hl7.fhir.uml.draw.Element> els = new ArrayList<>();
    double tx;
    double ty;
    if (effective(e) == ElementKind.CLOUD) {
      Shape s = Shapes.cloudContainer(b.width(), b.height(), look.shape(e, false).withFill(fill).withLine(st));
      els.addAll(DisplayTransform.translate(s.elements(), b.x(), b.y()));
      tx = b.x() + (b.width() - title.width()) / 2;
      ty = b.y() + 29.769 - 13.535;
    } else {
      ContainerShapes.Outline o = ContainerShapes.outline(ci.kind(), b.width(), b.height(), title.width(), fill, st,
          rx);
      els.addAll(DisplayTransform.translate(o.elements(), b.x(), b.y()));
      tx = b.x() + (o.titleCentred() ? o.titleX() - title.width() / 2 : o.titleX());
      ty = b.y() + o.titleBaseline() - 13.535;
    }
    if (ci.stereo() != null) {
      TextLayout sl = ci.stereo();
      boolean tabbed = ci.kind() == ContainerShapes.ContainerKind.PACKAGE
          || ci.kind() == ContainerShapes.ContainerKind.FOLDER;
      if (tabbed) {
        els.addAll(drawText(sl, b.x() + 10, b.y() + 26, look.containerTextColour(e)));
      } else {
        els.addAll(drawText(sl, b.x() + (b.width() - sl.width()) / 2, ty, look.containerTextColour(e)));
        ty += sl.height();
        tx = b.x() + (b.width() - title.width()) / 2;
      }
    }
    // a title of blanks only is drawn too, as a run of no-break spaces (corpus ITI.Finance `package " " {`)
    List<org.hl7.fhir.uml.draw.Element> tl = drawText(title, tx, ty, look.containerTextColour(e));
    els.addAll(tl.isEmpty() && title.width() > 0 ? drawText(title, tx, ty, look.containerTextColour(e), true, true) : tl);
    return new org.hl7.fhir.uml.draw.Group(markers, null, LinkDrawing.wrapLink(urlOf(e), els));
  }

  private String urlOf(Element e) {
    if (!e.url().isEmpty()) {
      return e.url();
    }
    String last = e.id().substring(e.id().lastIndexOf('.') + 1);
    String u = urls.get(e.id());
    return u != null ? u : urls.get(last);
  }

  /** The node a floating note is joined to by a link, for its pointer. */
  private Box linkedTarget(String alias, LayoutResult lr) {
    Integer idx = noteByAlias.get(alias);
    if (idx == null || !pointerNote(noteNode(idx))) {
      return null;
    }
    for (Link l : d.links()) {
      String other = l.from().equals(alias) ? l.to() : l.to().equals(alias) ? l.from() : null;
      if (other != null) {
        String t = node(other);
        if (t != null) {
          return t.startsWith("g:") ? lr.clusters().get(t) : lr.nodes().get(t);
        }
      }
    }
    return null;
  }

  private String numberKey(String id) {
    if (byId.containsKey(id)) {
      return "e:" + id;
    }
    Integer n = noteByAlias.get(id);
    return n == null ? "e:" + id : "n:" + n;
  }

  private org.hl7.fhir.uml.draw.Group drawLink(Link l, int i, EdgeRoute route, NoteBox note) {
    String e1 = ent(numbers.get(numberKey(l.from())));
    String e2 = ent(numbers.get(numberKey(l.to())));
    Markers mk = (inverted(l) ? Markers.of("link").ends(e2, e1) : Markers.of("link").ends(e1, e2))
        .id("lnk" + numbers.get("r:" + i));
    String type = LinkDrawing.linkType(end(l.leftEnd()), end(l.rightEnd()));
    if (type != null) {
      mk.linkType(type);
    }
    LinkStyle st = l.style();
    Paint colour = look.arrowColour();
    if (!st.colour().isEmpty()) {
      Paint p = ClassLook.parsePaint(st.colour());
      if (p != null) {
        colour = p.isGradient() ? Paint.of(p.text()) : p;
      }
    }
    double width = look.arrowThickness();
    if (st.bold()) {
      width = 2;
    }
    if (st.thickness() > 0) {
      width = st.thickness();
    }
    double[] dash = null;
    if (l.dotted() || st.dashed()) {
      dash = new double[] {7, 7};
    }
    if (st.dotted()) {
      dash = new double[] {1, 3};
    }
    List<org.hl7.fhir.uml.draw.Element> els = new ArrayList<>(
        LinkDrawing.drawRoute(end(l.leftEnd()), end(l.rightEnd()), route, colour, width, dash, inverted(l)));
    Paint fc = cl.arrowFontColour();
    if (note != null && route.label() != null) {
      Box lb = route.label();
      boolean above = isFlat(l) || d.leftToRight();
      double nw = Math.floor(note.width);
      double nh = Math.floor(note.height);
      double nx = above ? Math.round(lb.centerX() - nw / 2) : Math.round(lb.x() + 3);
      double ny = above ? Math.round(lb.y() + 2.3) : Math.round(lb.bottom() - 3 - note.height);
      if (l.label() != null && !l.label().isEmpty()) {
        TextLayout t = labelOf(l.label());
        els.addAll(LinkDrawing.drawLabel(t, nx + (note.width - t.width()) / 2, lb.y(), fc, m));
      }
      els.addAll(note.drawPlain(new Box(nx, ny, nw, nh)));
    } else if (l.label() != null && !l.label().isEmpty() && route.label() != null) {
      els.addAll(LinkDrawing.drawLabel(labelOf(l.label()), route.label().x(), route.label().y(), fc, m));
    }
    List<org.hl7.fhir.uml.draw.Element> head = new ArrayList<>();
    List<org.hl7.fhir.uml.draw.Element> tail = new ArrayList<>();
    if (l.toLabel() != null && !l.toLabel().isEmpty() && route.headLabel() != null) {
      head = LinkDrawing.drawLabel(labelOf(l.toLabel()), route.headLabel().x(), route.headLabel().y(), fc, m);
    }
    if (l.fromLabel() != null && !l.fromLabel().isEmpty() && route.tailLabel() != null) {
      tail = LinkDrawing.drawLabel(labelOf(l.fromLabel()), route.tailLabel().x(), route.tailLabel().y(), fc, m);
    }
    els.addAll(inverted(l) ? tail : head);
    els.addAll(inverted(l) ? head : tail);
    return new org.hl7.fhir.uml.draw.Group(mk, null, els);
  }

  /** The point on {@code from}'s outline facing {@code to}. */
  private static Coord border(Box from, Box to) {
    double cx = to.centerX();
    double cy = to.centerY();
    if (to.x() >= from.right()) {
      return new Coord(from.right(), clamp(cy, from.y(), from.bottom()));
    }
    if (to.right() <= from.x()) {
      return new Coord(from.x(), clamp(cy, from.y(), from.bottom()));
    }
    if (to.y() >= from.bottom()) {
      return new Coord(clamp(cx, from.x(), from.right()), from.bottom());
    }
    return new Coord(clamp(cx, from.x(), from.right()), from.y());
  }

  private static double clamp(double v, double lo, double hi) {
    return Math.max(lo, Math.min(hi, v));
  }
}
