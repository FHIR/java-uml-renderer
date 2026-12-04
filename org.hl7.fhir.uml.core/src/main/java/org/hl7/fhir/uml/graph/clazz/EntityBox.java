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
package org.hl7.fhir.uml.graph.clazz;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.GlyphOutline;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Point;
import org.hl7.fhir.uml.draw.Polygon;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.furniture.TextDrawing;
import org.hl7.fhir.uml.layout.NodeShape;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.CreoleParser;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.Guillemets;
import org.hl7.fhir.uml.text.LayoutOptions;
import org.hl7.fhir.uml.text.RichText;
import org.hl7.fhir.uml.text.TextBlockLayout;
import org.hl7.fhir.uml.text.TextLayout;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * The size and the drawing of one entity box (class.md sections 1, 2, 9, 10; defaults.md section 6): a header with the
 * spot circle, stereotypes, name and generic, then compartments of members separated by divider lines. Sizes are
 * computed once; {@link #draw} places the box at a position the layout chose.
 */
final class EntityBox {

  /** What is hidden for this entity by {@code hide} statements. */
  record Hidden(boolean circle, boolean stereotype, boolean fields, boolean methods, boolean emptyFields,
      boolean emptyMethods) {
    static final Hidden NONE = new Hidden(false, false, false, false, false, false);
  }

  private static final double HEADER_MIN = 32;
  private static final double ROW_PAD = 4;
  /** Half the height of the empty body of an object (16 in all). */
  private static final double EMPTY_BODY = 8;

  private final Entity e;
  private final ClassLook look;
  private final TextMeasurer m;
  private final ClassLook.InlineStyle inline;
  private final Hidden hidden;
  /** True for an object or a map of an object diagram. */
  private final boolean plain;
  private final List<TextLayout> mapKeys = new ArrayList<>();
  private final List<TextLayout> mapValues = new ArrayList<>();
  private final List<Double> mapRowH = new ArrayList<>();
  private double mapKeyW;

  private final List<TextLayout> stereoLines = new ArrayList<>();
  /** {@code $name} as a stereotype (a sprite). */
  private static final java.util.regex.Pattern SPRITE_STEREOTYPE =
      java.util.regex.Pattern.compile("\\$([A-Za-z0-9_-]+)");
  /** The defined sprite of a class's sprite stereotype, drawn in place of the spot; else null. */
  private org.hl7.fhir.uml.text.Sprite spriteStereo;
  private TextLayout name;
  private TextLayout generic;
  private double textW;
  private double textH;
  private boolean icon;
  private double headerH;
  private double minW;
  private double gap0;
  private final List<Compartment> compartments = new ArrayList<>();
  private boolean memberIcons;
  double width;
  double height;

  /** One compartment: its rows and the separator above it (null for an ordinary divider). */
  private static final class Compartment {
    final List<Member> rows = new ArrayList<>();
    final List<TextLayout> texts = new ArrayList<>();
    /** Per row: the tree depth of a {@code |_} item, or -1. */
    final List<Integer> depth = new ArrayList<>();
    Member separator;
    double height;
  }

  /** Gap above and below a run of tree items; the run at the top of a compartment starts 4 lower still. */
  private static final double TREE_GAP = 2;
  private static final double TREE_BASE = 18;
  private static final double TREE_STEP = 8;

  /** True when the row is a Creole tree item ({@code |_ text}). */
  static boolean isTree(Member mb) {
    return mb.kind() != Member.Kind.SEPARATOR && mb.raw().startsWith("|_");
  }

  /** The text of a tree item after the bar, leading and trailing spaces kept (they count in the width). */
  private static String treeText(Member mb) {
    String t = mb.source() == null ? mb.raw() : mb.source().text().stripLeading();
    if (!t.startsWith("|_")) {
      t = mb.raw();
    }
    return t.substring(2);
  }

  private static int indent(Member mb) {
    String t = mb.source() == null ? "" : mb.source().text();
    int n = 0;
    while (n < t.length() && (t.charAt(n) == ' ' || t.charAt(n) == '\t')) {
      n++;
    }
    return n;
  }

  EntityBox(Entity e, ClassLook look, TextMeasurer m, Hidden hidden, double minClassWidth) {
    this(e, look, m, hidden, minClassWidth, false);
  }

  /**
   * {@code objects}: the entity comes from the object parser (decision 1010), so an object or a map is sized and drawn
   * as docs/spec/object.md describes instead of as a class-family box.
   */
  EntityBox(Entity e, ClassLook look, TextMeasurer m, Hidden hidden, double minClassWidth, boolean objects) {
    this.e = e;
    this.plain = objects && (e.kind() == EntityKind.OBJECT || e.kind() == EntityKind.MAP);
    this.look = look;
    this.m = m;
    this.hidden = hidden == null ? Hidden.NONE : hidden;
    this.inline = ClassLook.InlineStyle.parse(e.colour());
    switch (e.kind()) {
      case DIAMOND -> {
        width = 24;
        height = 24;
      }
      case CIRCLE, LOLLIPOP -> sizeCircle();
      default -> sizeBox(minClassWidth);
    }
  }

  /**
   * The centre of the first field row whose text starts with {@code member} (case ignored), measured from the box
   * top; -1 when there is none. Tree runs and titled separators are not counted (notes on members name plain rows).
   */
  double memberCentre(String member) {
    String want = member.toLowerCase(java.util.Locale.ROOT);
    double cy = headerH;
    FontSpec mf = look.memberFont(e);
    for (Compartment c : compartments) {
      double ry = cy + ROW_PAD;
      if (c.separator != null && !c.separator.text().isEmpty()) {
        ry += 12.488;
      } else if (c.separator != null && c.separator.separator() == '=') {
        ry += 2;
      }
      for (int i = 0; i < c.rows.size(); i++) {
        double rowH = rowHeight(c.texts.get(i), mf);
        Member mb = c.rows.get(i);
        if (mb.kind() == Member.Kind.FIELD && mb.text().toLowerCase(java.util.Locale.ROOT).startsWith(want)) {
          return ry + rowH / 2;
        }
        ry += rowH;
      }
      cy += c.height;
    }
    return -1;
  }

  NodeShape shape() {
    return switch (e.kind()) {
      case DIAMOND -> NodeShape.DIAMOND;
      default -> NodeShape.RECTANGLE;
    };
  }

  private boolean isBoxKind() {
    return e.kind() != EntityKind.DIAMOND && e.kind() != EntityKind.CIRCLE && e.kind() != EntityKind.LOLLIPOP;
  }

  // ------------------------------------------------------------------ sizing

  private void sizeCircle() {
    FontSpec f = look.nameFont(e);
    name = lay(e.display(), f, Align.CENTER);
    width = Math.max(16, name.width());
    height = 16 + 6 + name.height();
  }

  private void sizeBox(double minClassWidth) {
    boolean object = e.kind() == EntityKind.OBJECT || e.kind() == EntityKind.MAP || e.kind() == EntityKind.OTHER;
    icon = !hidden.circle() && !object;
    FontSpec sf = look.stereoFont(e);
    boolean spriteToken = false;
    for (Stereotype s : e.stereotypes()) {
      java.util.regex.Matcher sm = SPRITE_STEREOTYPE.matcher(s.text());
      if (sm.matches()) {
        // a sprite stereotype replaces the spot in a class head and is not shown on an object (spec/sprites.md 5)
        spriteToken = true;
        spriteStereo = object ? null : org.hl7.fhir.uml.text.SpriteSet.current().find(sm.group(1));
      }
    }
    if (!hidden.stereotype() && !spriteToken) {
      for (Stereotype s : e.stereotypes()) {
        if (!s.text().isEmpty()) {
          // a stereotype is one line, whatever the wrap width (defaults.md 10)
          stereoLines.add(lay("«" + s.text() + "»", sf, Align.CENTER, 0, false));
        }
      }
    }
    FontSpec nf = look.nameFont(e);
    if (e.kind() == EntityKind.INTERFACE || e.kind() == EntityKind.ABSTRACT_CLASS) {
      nf = nf.withItalic(true);
    }
    String display = e.display();
    name = lay(display, nf, Align.CENTER);
    if (!e.generic().isEmpty()) {
      generic = lay(e.generic(), new FontSpec(nf.family(), 12, false, true), Align.LEFT);
    }
    textW = name.width();
    textH = name.height();
    for (TextLayout s : stereoLines) {
      textW = Math.max(textW, s.width());
      textH += s.height();
    }
    if (icon) {
      // without the spot circle the head is as high as its text (TXT-15-sprite-families/a-class)
      headerH = spriteStereo != null ? textH + 10 : Math.max(HEADER_MIN, textH + 10);
      gap0 = stereoLines.isEmpty() ? 3 : 1;
      minW = 4 + 22 + gap0 + textW + gap0;
      if (stereoLines.isEmpty()) {
        minW = 29 + textW + 3;
      }
    } else if (plain) {
      headerH = textH + MAP_HEADER_PAD;
      minW = textW + 14;
    } else {
      headerH = textH + 10;
      minW = Math.max(12, textW + 6);
    }
    if (generic != null) {
      minW += generic.width() + 4;
    }
    if (e.kind() == EntityKind.MAP && plain) {
      sizeMap();
      return;
    }
    buildCompartments();
    double rowsW = 0;
    for (Compartment c : compartments) {
      for (int i = 0; i < c.rows.size(); i++) {
        int d = c.depth.get(i);
        if (d >= 0) {
          rowsW = Math.max(rowsW, TREE_BASE + TREE_STEP * d + c.texts.get(i).width());
        } else {
          rowsW = Math.max(rowsW, memberX(c.rows.get(i)) + c.texts.get(i).width() + 6);
        }
      }
      if (c.separator != null && !c.separator.text().isEmpty()) {
        rowsW = Math.max(rowsW, lay(c.separator.text(), look.memberFont(e), Align.LEFT).width() + 20);
      }
    }
    width = Math.max(minW, rowsW);
    if (minClassWidth > 0) {
      width = Math.max(width, minClassWidth);
    }
    height = headerH;
    for (Compartment c : compartments) {
      height += c.height;
    }
  }

  private static final double MAP_HEADER_PAD = 4;
  private static final double MAP_CELL_PAD = 5;
  private static final double MAP_ROW_PAD = 4;
  private static final String NBSP = "\u00A0";

  /** A map: header, then one row per {@code key => value} (docs/spec/object.md section 2). */
  private void sizeMap() {
    FontSpec mf = look.memberFont(e);
    double valueW = 0;
    for (Member row : e.members()) {
      TextLayout k = lay(row.text().isEmpty() ? NBSP : row.text(), mf, Align.LEFT);
      // an anchored row ("key *-> target", flagged by isStatic) has no value cell: its key spans the row
      TextLayout v = row.isStatic() ? null : lay(row.raw().isEmpty() ? NBSP : row.raw(), mf, Align.LEFT);
      mapKeys.add(k);
      mapValues.add(v);
      mapRowH.add(Math.max(k.height(), v == null ? 0 : v.height()) + MAP_ROW_PAD);
      mapKeyW = Math.max(mapKeyW, k.width());
      valueW = Math.max(valueW, v == null ? 0 : v.width());
    }
    width = Math.max(minW, mapKeyW + valueW + 4 * MAP_CELL_PAD);
    height = headerH;
    for (double h : mapRowH) {
      height += h;
    }
  }

  private void drawMap(double x, double y, Paint line, List<Element> out) {
    Stroke s = Stroke.of(line, 1);
    double split = x + 2 * MAP_CELL_PAD + mapKeyW;
    double cy = y + headerH;
    Paint mc = look.memberColour(e, inline);
    for (int i = 0; i < mapKeys.size(); i++) {
      if (i == 0) {
        out.add(new Line(x, cy, x + width, cy, s));
      }
      TextLayout k = mapKeys.get(i);
      TextLayout v = mapValues.get(i);
      double next = cy + mapRowH.get(i);
      if (v == null) {
        out.addAll(drawText(k, x + (width - k.width()) / 2, cy + 2, mc));
      } else {
        out.addAll(drawText(k, x + MAP_CELL_PAD + (mapKeyW - k.width()) / 2, cy + 2, mc));
        out.addAll(drawText(v, split + MAP_CELL_PAD, cy + 2, mc));
        out.add(new Line(split, cy, split, next, s));
      }
      if (i + 1 < mapKeys.size()) {
        out.add(new Line(x, next, x + width, next, s));
      }
      cy = next;
    }
  }

  private double memberX(Member mb) {
    if (e.kind() == EntityKind.ENUM) {
      return 6;
    }
    return memberIcons ? 20 : 6;
  }

  /** A {@code *} member (not bold {@code **}): drawn with a black dot, in any class-like kind but an enum. */
  private boolean mandatory(Member mb) {
    return e.kind() != EntityKind.ENUM && mb.raw().startsWith("*") && !mb.raw().startsWith("**");
  }

  private boolean drawsIcon(Member mb) {
    if (mb.kind() != Member.Kind.FIELD && mb.kind() != Member.Kind.METHOD) {
      return false;
    }
    if (e.kind() == EntityKind.ENUM) {
      return false;
    }
    if (mandatory(mb)) {
      return true;
    }
    return mb.visibility() != Member.Visibility.NONE && look.iconSize() > 0;
  }

  private String memberText(Member mb) {
    String t = mb.text();
    if (mandatory(mb) && t.startsWith("*")) {
      t = t.substring(1).strip();
    }
    if (mb.visibility() != Member.Visibility.NONE && look.iconSize() <= 0) {
      char c = switch (mb.visibility()) {
        case PUBLIC -> '+';
        case PRIVATE -> '-';
        case PROTECTED -> '#';
        case PACKAGE -> '~';
        default -> ' ';
      };
      t = c + t;
    }
    if (mb.isStatic()) {
      t = "__" + t + "__";
    }
    if (mb.isAbstract()) {
      t = "//" + t + "//";
    }
    return t;
  }

  private void buildCompartments() {
    List<Member> ms = e.members();
    // a body holding tree items is laid out as written: compartments only where separators are
    boolean separators = ms.stream().anyMatch(x -> x.kind() == Member.Kind.SEPARATOR || isTree(x));
    for (Member mb : ms) {
      if (drawsIcon(mb)) {
        memberIcons = true;
      }
    }
    FontSpec mf = look.memberFont(e);
    if (separators) {
      Compartment cur = new Compartment();
      compartments.add(cur);
      for (Member mb : ms) {
        if (mb.kind() == Member.Kind.SEPARATOR) {
          cur = new Compartment();
          cur.separator = mb;
          compartments.add(cur);
          continue;
        }
        if (hidden.fields() && mb.kind() == Member.Kind.FIELD || hidden.methods() && mb.kind() == Member.Kind.METHOD) {
          continue;
        }
        cur.rows.add(mb);
      }
      if (hidden.fields() && hidden.methods()) {
        compartments.clear();
      }
    } else {
      Compartment fields = new Compartment();
      Compartment methods = new Compartment();
      Member.Kind last = Member.Kind.FIELD;
      for (Member mb : ms) {
        Member.Kind k = mb.kind() == Member.Kind.BLANK ? last : mb.kind();
        last = k;
        (k == Member.Kind.METHOD ? methods : fields).rows.add(mb);
      }
      boolean fieldsEmpty = fields.rows.stream().allMatch(x -> x.kind() == Member.Kind.BLANK);
      boolean methodsEmpty = methods.rows.stream().allMatch(x -> x.kind() == Member.Kind.BLANK);
      if (plain) {
        compartments.add(fields);
      } else if (!(hidden.fields() || hidden.emptyFields() && fieldsEmpty)) {
        compartments.add(fields);
      }
      if (plain) {
        // an object has no method compartment
      } else if (!(hidden.methods() || hidden.emptyMethods() && methodsEmpty)) {
        compartments.add(methods);
      }
    }
    for (Compartment c : compartments) {
      List<Integer> indents = new ArrayList<>();
      for (Member mb : c.rows) {
        if (isTree(mb)) {
          int in = indent(mb);
          while (!indents.isEmpty() && indents.get(indents.size() - 1) > in) {
            indents.remove(indents.size() - 1);
          }
          if (indents.isEmpty() || indents.get(indents.size() - 1) < in) {
            indents.add(in);
          }
          c.depth.add(indents.size() - 1);
          c.texts.add(lay(treeText(mb), mf, Align.LEFT, minRow(mf)));
          continue;
        }
        indents.clear();
        c.depth.add(-1);
        if (mb.kind() == Member.Kind.BLANK) {
          c.texts.add(new TextLayout(0, m.lineHeight(mf), List.of(), List.of(), List.of()));
        } else {
          c.texts.add(lay(memberText(mb), mf, Align.LEFT, minRow(mf)));
        }
      }
      double h = c.rows.isEmpty() && plain ? 2 * EMPTY_BODY : 2 * ROW_PAD;
      for (TextLayout t : c.texts) {
        h += rowHeight(t, mf);
      }
      for (int i = 0; i < c.rows.size(); i++) {
        if (c.depth.get(i) >= 0) {
          boolean first = i == 0 || c.depth.get(i - 1) < 0;
          boolean lastRow = i + 1 >= c.rows.size() || c.depth.get(i + 1) < 0;
          if (first) {
            h += i == 0 ? TREE_GAP + 4 : TREE_GAP;
          }
          if (lastRow) {
            h += i + 1 >= c.rows.size() ? TREE_GAP - ROW_PAD : TREE_GAP;
          }
        }
      }
      if (c.separator != null && !c.separator.text().isEmpty()) {
        h += 12.488;
      } else if (c.separator != null && c.separator.separator() == '=') {
        h += 2;
      }
      c.height = h;
    }
  }

  /** The least height of a member row (a row of 6 px text is 10 high: TXT-14-icon-font-size). */
  private static final double MIN_ROW = 10;

  /**
   * A row is as high as its text but at least a plain line of the member font (10 at most); a row of nothing but
   * icons is as high as its icons.
   */
  private double rowHeight(TextLayout t, FontSpec f) {
    boolean iconsOnly = !t.texts().isEmpty() && t.texts().stream().allMatch(x -> x.isIcon());
    return iconsOnly ? t.height() : Math.max(t.height(), Math.min(MIN_ROW, m.lineHeight(f)));
  }

  /** The text drawn; a run of only a no-break space (a blank line) carries no text length, as in the oracle. */
  private List<Element> drawText(TextLayout t, double x, double y, Paint colour) {
    List<Element> out = new ArrayList<>();
    for (Element el : TextDrawing.draw(t, x, y, colour, m)) {
      if (plain && el instanceof org.hl7.fhir.uml.draw.TextRun r && r.text().equals(NBSP)) {
        out.add(new org.hl7.fhir.uml.draw.TextRun(r.x(), r.y(), r.text(), r.fontFamily(), r.fontSize(), r.fill(),
            r.bold(), r.italic(), r.decoration(), Double.NaN));
      } else {
        out.add(el);
      }
    }
    return out;
  }

  private double minRow(FontSpec f) {
    return Math.min(MIN_ROW, m.lineHeight(f));
  }

  private TextLayout lay(String raw, FontSpec f, Align a) {
    return lay(raw, f, a, 0);
  }

  private TextLayout lay(String raw, FontSpec f, Align a, double minLine) {
    return lay(raw, f, a, minLine, true);
  }

  private TextLayout lay(String raw, FontSpec f, Align a, double minLine, boolean wrap) {
    // written guillemets show as typographic ones (corpus nuts-foundation: a name holding "<<zib>>" shows «zib»)
    raw = Guillemets.apply(raw);
    if (plain && raw.contains("\\n")) {
      // a blank line of an object row or map cell keeps its height and draws a no-break space (corpus ndh usecase
      // actors: a row ending in "\n" shows one more line)
      String[] parts = raw.split("\\\\n", -1);
      for (int i = 0; i < parts.length; i++) {
        if (parts[i].isBlank()) {
          parts[i] = NBSP;
        }
      }
      raw = String.join("\\n", parts);
    }
    if (raw.contains("\\n")) {
      // a style left open by one line ends with it (corpus fhir-us-ndh OrganizationAffiliationIHE4)
      String[] parts = raw.split("\\\\n", -1);
      for (int i = 0; i < parts.length - 1; i++) {
        parts[i] = CreoleParser.closeTags(parts[i]);
      }
      raw = String.join("\\n", parts);
    }
    RichText rt = CreoleParser.parseLabel(raw);
    if (!raw.isBlank() && rt.plainText().isEmpty() && rt.blocks().stream().allMatch(b -> b instanceof RichText.Line l
        && l.runs().stream().allMatch(r -> r.style().icon() != null && !r.style().icon().known()))) {
      // a line of nothing but unknown icons draws the no-break space of a blank line (spec/openiconic.md 6)
      rt = CreoleParser.parseLabel(NBSP);
    }
    LayoutOptions options = LayoutOptions.of(f, a).withMinLineHeight(minLine);
    return TextBlockLayout.layout(rt, m, wrap ? options : options.withWrapWidth(0));
  }

  // ------------------------------------------------------------------ drawing

  /** The entity drawn with its top-left corner at (x, y), wrapped in its marked group. */
  Group draw(double x, double y, Markers markers) {
    List<Element> out = new ArrayList<>();
    switch (e.kind()) {
      case DIAMOND -> {
        Paint fill = look.entityFill(e, inline);
        Stroke st = look.entityStroke(e, inline).mitred();
        double cx = x + width / 2;
        double cy = y + height / 2;
        out.add(new Polygon(List.of(new Point(cx, y), new Point(x + width, cy), new Point(cx, y + height),
            new Point(x, cy), new Point(cx, y)), fill, st));
      }
      case CIRCLE, LOLLIPOP -> {
        Paint fill = look.entityFill(e, inline);
        Stroke st = look.entityStroke(e, inline);
        double cx = x + width / 2;
        out.add(new Ellipse(cx, y + 8, 8, 8, fill, st));
        out.addAll(TextDrawing.draw(name, x + (width - name.width()) / 2, y + 22, look.nameColour(e, inline), m));
      }
      default -> drawBox(x, y, out);
    }
    List<Element> children = out;
    if (e.link() != null && !(plain && e.hasBody() && !e.members().isEmpty())) {
      // objects and maps with a braced body that has rows draw no class-level anchor at all (spec/class.md 7.1; an empty
      // body, or rows added with {@code name : value} lines, keep it: corpus idea4rc, RelatedPersonConsent)
      LinkSpec ls = LinkSpec.parse(e.link().raw());
      if (ls != null) {
        children = anchorRuns(ls, out);
      }
    }
    return new Group(markers, null, children);
  }

  /**
   * The class-level link as a sequence of anchors (spec/class.md 7.1): the run of drawn items is cut at every
   * visibility glyph group, whose glyph sits in an anchor of its own; the run continues in a new anchor after it.
   */
  private static List<Element> anchorRuns(LinkSpec ls, List<Element> drawn) {
    List<Element> result = new ArrayList<>();
    List<Element> run = new ArrayList<>();
    for (Element el : drawn) {
      if (el instanceof Group g && g.markers().visibilityModifier() != null) {
        if (!run.isEmpty()) {
          result.add(new org.hl7.fhir.uml.draw.Anchor(ls.url(), ls.tooltip(), "_top", run));
          run = new ArrayList<>();
        }
        result.add(new Group(g.markers(), g.tooltip(), List.of(
            new org.hl7.fhir.uml.draw.Anchor(ls.url(), ls.tooltip(), "_top", g.children()))));
      } else {
        run.add(el);
      }
    }
    if (!run.isEmpty()) {
      result.add(new org.hl7.fhir.uml.draw.Anchor(ls.url(), ls.tooltip(), "_top", run));
    }
    return result;
  }

  private void drawBox(double x, double y, List<Element> out) {
    Paint fill = look.entityFill(e, inline);
    Stroke border = look.entityStroke(e, inline);
    double rc = look.roundCorner();
    out.add(new Rect(x, y, width, height, rc, rc, fill, border, 1));
    if (e.kind() == EntityKind.MAP && plain && inline.header() != null) {
      // a map written "#back:X;header:Y": the header band is its own path, rounded at the top only
      // (corpus ansforge mapping_TDDUIOrganization)
      out.add(new org.hl7.fhir.uml.draw.PathShape(new org.hl7.fhir.uml.draw.PathData().moveTo(x + rc, y)
          .lineTo(x + width - rc, y).arcTo(rc, rc, 0, false, true, x + width, y + rc)
          .lineTo(x + width, y + headerH).lineTo(x, y + headerH).lineTo(x, y + rc).arcTo(rc, rc, 0, false, true, x + rc, y),
          inline.header(), Stroke.of(border.paint(), border.width())));
    }
    Paint header = look.headerFill(e);
    // a header colour equal to the body fill draws nothing extra (class.md 15.4, CLS-28-class-header-colour)
    if (header != null && !header.equals(fill)) {
      // header band: rounded rect, a strip squaring its lower corners, then the outline again unfilled
      Stroke hs = Stroke.of(header, border.width());
      out.add(new Rect(x, y, width, headerH, rc, rc, header, hs, 1));
      out.add(new Rect(x, y + headerH - rc, width, rc, 0, 0, header, hs, 1));
      out.add(new Rect(x, y, width, height, rc, rc, Paint.NONE, border, 1));
    }
    double extra = Math.max(0, width - minW);
    double textX;
    if (icon) {
      double gap = Math.min(gap0 + 0.1 * extra, gap0 + 6.5);
      double genericW = generic == null ? 0 : generic.width() + 4;
      double block = 22 + gap + textW;
      double left = (width - genericW) / 2 + 0.5 - block / 2;
      if (extra <= 0) {
        left = 4;
      }
      double cx = x + left + 11;
      double cy = y + headerH / 2;
      Stereotype spot = e.stereotypes().stream().filter(Stereotype::hasSpot).findFirst().orElse(null);
      Paint spotFill = look.spotFill(e, e.kind());
      int letter = ClassLook.spotLetter(e.kind());
      if (spot != null) {
        letter = spot.spotChar().codePointAt(0);
        Paint p = ClassLook.parsePaint(spot.spotColor());
        if (p != null) {
          spotFill = p;
        }
      }
      Paint spotBorder = look.themedSpot(e.kind(), "border");
      double spotR = look.spotRadius();
      if (spriteStereo != null) {
        out.addAll(spriteStereo.elements(cx - spriteStereo.width() / 2.0, cy - spriteStereo.height() / 2.0, 1,
            Paint.BLACK, null));
      } else {
        out.add(new Ellipse(cx, cy, spotR, spotR, spotFill,
            Stroke.of(spotBorder == null ? ClassLook.LINE : spotBorder, 1)));
        PathData glyph = GlyphOutline.spot(letter, cx, cy);
        if (glyph != null) {
          Paint glyphColour = look.themed("themespotglyphcolor");
          if (glyphColour == null) {
            // the spot letter takes the document's default font colour, wherever it is written (CLS-28 order matrix)
            glyphColour = look.defaultFontColour();
          }
          out.add(new PathShape(glyph, glyphColour == null ? Paint.BLACK : glyphColour, null));
        }
      }
      textX = x + left + 22 + gap;
    } else {
      textX = x + (width - textW) / 2;
    }
    double ty = y + (headerH - textH) / 2;
    Paint stc = look.stereoColour(e);
    for (TextLayout s : stereoLines) {
      out.addAll(TextDrawing.draw(s, textX + (textW - s.width()) / 2, ty, stc, m));
      ty += s.height();
    }
    out.addAll(TextDrawing.draw(name, textX + (textW - name.width()) / 2, ty, look.nameColour(e, inline), m));
    if (generic != null) {
      double gx = x + width - generic.width() - 2 + 3 - 2;
      double gy = y - 3;
      out.add(Rect.of(gx, gy, generic.width() + 2, generic.height() + 2, Paint.WHITE,
          Stroke.dashed(ClassLook.LINE, 1, 2, 2)));
      out.addAll(TextDrawing.draw(generic, gx + 1, gy + 1, Paint.BLACK, m));
    }
    if (e.kind() == EntityKind.MAP && plain) {
      drawMap(x, y, border.paint(), out);
      return;
    }
    double cy = y + headerH;
    Stroke divider = Stroke.of(border.paint(), 0.5);
    Paint mc = look.memberColour(e, inline);
    // the title of a separator is written after the rows that follow it (corpus CancerModel, CLS-04/e)
    List<Element> separatorTitles = new ArrayList<>();
    for (int ci = 0; ci < compartments.size(); ci++) {
      Compartment c = compartments.get(ci);
      boolean last = ci == compartments.size() - 1;
      if (c.separator == null) {
        out.add(new Line(x + 1, cy, x + width - 1, cy, divider));
      } else {
        separator(c.separator, x, cy, border.paint(), out, separatorTitles);
      }
      double ry = cy + ROW_PAD;
      if (c.separator != null && !c.separator.text().isEmpty()) {
        ry += 12.488;
      } else if (c.separator != null && c.separator.separator() == '=') {
        ry += 2;
      }
      List<Double> treeCy = new ArrayList<>();
      double treeTop = 0;
      for (int i = 0; i < c.rows.size(); i++) {
        Member mb = c.rows.get(i);
        TextLayout t = c.texts.get(i);
        double rowH = rowHeight(t, look.memberFont(e));
        int d = c.depth.get(i);
        if (d >= 0) {
          if (i == 0 || c.depth.get(i - 1) < 0) {
            ry += i == 0 ? TREE_GAP + 4 : TREE_GAP;
            treeCy.clear();
            treeTop = ry;
          }
          double cyRow = ry + rowH / 2;
          double vx = x + TREE_STEP + TREE_STEP * d;
          // the connector starts at the previous sibling, else the parent, else the top of the run
          double from = d < treeCy.size() ? treeCy.get(d) : d > 0 && d - 1 < treeCy.size() ? treeCy.get(d - 1)
              : treeTop;
          while (treeCy.size() > d) {
            treeCy.remove(treeCy.size() - 1);
          }
          while (treeCy.size() < d) {
            treeCy.add(from);
          }
          treeCy.add(cyRow);
          Stroke ts = Stroke.of(Paint.BLACK, 1);
          out.add(new Rect(vx + 7, cyRow - 1, 2, 2, 0, 0, fill, ts, 1));
          out.add(new Line(vx, cyRow, vx + TREE_STEP, cyRow, ts));
          out.add(new Line(vx, from, vx, cyRow, ts));
          out.addAll(TextDrawing.draw(t, x + TREE_BASE + TREE_STEP * d, ry, mc, m));
          ry += rowH;
          if (i + 1 < c.rows.size() && c.depth.get(i + 1) < 0) {
            ry += TREE_GAP;
          }
          continue;
        }
        if (mb.kind() != Member.Kind.BLANK) {
          if (drawsIcon(mb)) {
            out.add(icon(mb, x + 11, ry + rowH / 2 + (mandatory(mb) ? 1.5 : 0.5)));
          }
          out.addAll(drawText(t, x + memberX(mb), ry, mc));
        } else if (!plain && (followedByContent(ci, i) || i > 0 && c.depth.get(i - 1) >= 0)) {
          // a blank row of a class or enum body that more rows follow draws one no-break space (spec/text-nonlatin.md
          // section 10); trailing blank rows draw nothing (corpus EEHRxF dispense, fhir-cow-ig), unless the row before
          // is a tree row (corpus hl7-be referral hier-requestgroup)
          out.addAll(drawText(lay(NBSP, look.memberFont(e), Align.LEFT, minRow(look.memberFont(e))), x + memberX(mb),
              ry, mc));
        }
        ry += rowH;
      }
      cy += c.height;
      if (last) {
        break;
      }
    }
    out.addAll(separatorTitles);
  }

  /** Per compartment: the last row that is not blank, and whether a later compartment holds anything; lazily, once. */
  private int[] lastContentRow;
  private boolean[] contentAfter;

  /** Whether anything but blank rows follows row {@code i} of compartment {@code ci}: a row, or a separator. */
  private boolean followedByContent(int ci, int i) {
    if (lastContentRow == null) {
      int cn = compartments.size();
      lastContentRow = new int[cn];
      contentAfter = new boolean[cn];
      boolean later = false;
      for (int k = cn - 1; k >= 0; k--) {
        Compartment c = compartments.get(k);
        contentAfter[k] = later;
        int last = -1;
        for (int r = c.rows.size() - 1; r >= 0 && last < 0; r--) {
          if (c.rows.get(r).kind() != Member.Kind.BLANK) {
            last = r;
          }
        }
        lastContentRow[k] = last;
        later |= c.separator != null || last >= 0;
      }
    }
    return i < lastContentRow[ci] || contentAfter[ci];
  }

  private void separator(Member sep, double x, double y, Paint colour, List<Element> out, List<Element> titles) {
    Stroke s = Stroke.of(colour, 1);
    if (sep.separator() == '.') {
      s = Stroke.dashed(colour, 1, 1, 2);
    }
    if (!sep.text().isEmpty()) {
      TextLayout t = lay(sep.text(), look.memberFont(e), Align.LEFT);
      double ly = y + 8.244;
      double tx = x + (width - t.width()) / 2;
      out.add(new Line(x + 1, ly, tx, ly, s));
      titles.addAll(TextDrawing.draw(t, tx, y + 1, look.memberColour(e, inline), m));
      out.add(new Line(tx + t.width(), ly, x + width - 1, ly, s));
      return;
    }
    out.add(new Line(x + 1, y, x + width - 1, y, s));
    if (sep.separator() == '=') {
      out.add(new Line(x + 1, y + 2, x + width - 1, y + 2, s));
    }
  }

  private static Paint themed(Paint themeValue, String fallback) {
    return themeValue != null ? themeValue : Paint.of(fallback);
  }

  private Element icon(Member mb, double cx, double cy) {
    boolean method = mb.kind() == Member.Kind.METHOD;
    double size = look.iconSize();
    // a theme may draw every icon outline in one colour and every method icon in one fill (plain)
    Paint themeLine = look.themed("themeiconbordercolor");
    Paint themeFill = look.themed("themeiconbackgroundcolor");
    double r = size <= 10 ? Math.max(0, 3 * size / 10) : 3 + (size - 10) * 0.5;
    double h = r * 2;
    Element shape;
    String mod;
    if (mandatory(mb)) {
      shape = new Ellipse(cx, cy, 3, 3, Paint.BLACK, Stroke.of(Paint.BLACK, 1));
      return new Group(Markers.none().visibilityModifier("IE_MANDATORY"), null, List.of(shape));
    }
    switch (mb.visibility()) {
      case PRIVATE -> {
        shape = new Rect(cx - r, cy - r, h, h, 0, 0, method ? themed(themeFill, "#F24D5C") : Paint.NONE,
            Stroke.of(themed(themeLine, "#C82930"), 1), 1);
        mod = "PRIVATE";
      }
      case PROTECTED -> {
        shape = new Polygon(List.of(new Point(cx, cy - r - 1), new Point(cx + r + 1, cy), new Point(cx, cy + r + 1),
            new Point(cx - r - 1, cy)), method ? themed(themeFill, "#FF4") : Paint.NONE,
            Stroke.of(themed(themeLine, "#B38D22"), 1).mitred());
        mod = "PROTECTED";
      }
      case PACKAGE -> {
        shape = new Polygon(List.of(new Point(cx, cy - r - 1), new Point(cx - r - 1, cy + r), new Point(cx + r + 1,
            cy + r)), method ? themed(themeFill, "#4177AF") : Paint.NONE,
            Stroke.of(themed(themeLine, "#1963A0"), 1).mitred());
        mod = "PACKAGE_PRIVATE";
      }
      default -> {
        shape = new Ellipse(cx, cy, r, r, method ? themed(themeFill, "#84BE84") : Paint.NONE,
            Stroke.of(themed(themeLine, "#038048"), 1));
        mod = "PUBLIC";
      }
    }
    return new Group(Markers.none().visibilityModifier(mod + (method ? "_METHOD" : "_FIELD")), null,
        List.of(shape));
  }

  /** A {@code [[url{tooltip} label]]} target: the url and the tooltip (the url when none is given). */
  record LinkSpec(String url, String tooltip, String label) {
    static LinkSpec parse(String raw) {
      if (raw == null) {
        return null;
      }
      String s = raw.strip();
      if (s.startsWith("[[") && s.endsWith("]]")) {
        s = s.substring(2, s.length() - 2).strip();
      }
      String tooltip = null;
      String target = null;
      if (s.startsWith("{")) {
        int close = s.indexOf('}');
        if (close > 0) {
          target = s.substring(1, close);
          s = s.substring(close + 1).strip();
        }
      }
      // url{tooltip} label: the tooltip may hold spaces, so it is cut out before splitting off the label
      int ob = s.indexOf('{');
      int sp0 = s.indexOf(' ');
      if (ob > 0 && (sp0 < 0 || ob < sp0)) {
        int cb = s.indexOf('}', ob);
        if (cb > ob) {
          tooltip = s.substring(ob + 1, cb);
          s = s.substring(0, ob) + " " + s.substring(cb + 1).strip();
          s = s.strip();
        }
      }
      int sp = s.indexOf(' ');
      String url = sp < 0 ? s : s.substring(0, sp);
      String label = sp < 0 ? "" : s.substring(sp + 1).strip();
      if (url.isEmpty()) {
        return null;
      }
      return new LinkSpec(url, tooltip == null || tooltip.isEmpty() ? url : tooltip, label);
    }
  }
}
