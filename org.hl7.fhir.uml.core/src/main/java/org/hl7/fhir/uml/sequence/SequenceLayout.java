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
package org.hl7.fhir.uml.sequence;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.style.Selector;
import org.hl7.fhir.uml.text.Align;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.Guillemets;
import org.hl7.fhir.uml.text.TextLayout;

/**
 * Sequence layout (WP-1.9): turns a {@link SequenceDiagram} into a {@link Placed} model. The numbers come from
 * {@code docs/spec/sequence.md}. Vertical positions depend only on text heights and are computed in one walk over the
 * item tree (the cursor {@code cur} is the y of the previous message line, spec 3.1); horizontal positions come from
 * a constraint list (spec 3.2, formula F1) solved left to right.
 */
final class SequenceLayout {

  private static final double MARGIN = 10;
  private static final double HEAD_PAD = 7;
  private static final double BAR_W = 10;
  private static final int MAX_DEPTH = 120;

  private final SequenceDiagram d;
  private final SeqStyle st;
  private final SeqText tx;
  private final Limits limits;
  private final long deadline;
  private final Placed out = new Placed();

  private final List<Participant> parts = new ArrayList<>();
  private final Map<String, Integer> index = new HashMap<>();
  private int n;

  // ---- fonts
  private FontSpec msgFont;
  private FontSpec noteFont;
  /** {@code skinparam boxPadding}: the first box starts N later, a box clears its right neighbour by 2N more. */
  private double boxPad;
  private FontSpec groupFont;
  private FontSpec groupSmallFont;
  private FontSpec dividerFont;
  private FontSpec delayFont;
  private FontSpec refFont;
  private FontSpec numberFont;
  private FontSpec boxFont;
  /** {@code skinparam Padding}: heads grow by it on every side, messages and delays by twice it (corpus backport-ig). */
  private double pad;
  /** The padding of the participant heads: {@code Padding}, else the theme's (plain narrows the heads by 2 per side). */
  private double headPad;
  /** A theme's extra space between a head and its lifeline, and between the lifeline's end and the tail (plain: 5). */
  private double lifeGap;
  /** A theme that leaves stick figures no margin: its padding, and the left and top margins participants get. */
  private double actorThemePad;
  private double shiftX;
  private double shiftY;
  private double wrapWidth;
  private boolean responseBelow;
  private String align;
  private boolean defaultCenter;
  private String noteAlignment;

  // ---- walk state
  private double cur;
  private double lastMsgY = Double.NaN;
  private boolean autoActivate;
  /** Bottom of the frame closed since the last message, or NaN (a close after it no longer follows the message). */
  private double lastFrameEndY = Double.NaN;
  /** The frame whose closing `end` is the previous item, or null (a following `note left:` binds to it). */
  private Placed.Frame lastEndedFrame;
  /** Where a deactivation lands when a ref or frame ended after the last message, or NaN. */
  private double afterFrameBarY = Double.NaN;
  /** A frame opened after the last message, so an activation is no longer on that message's row. */
  private boolean frameOpenedSinceMessage;
  private int pendingReturn = -1;
  private int msgCount;
  private Placed.Message lastMessage;
  private final List<Bar> openBars = new ArrayList<>();
  private final List<Deque<Bar>> stacks = new ArrayList<>();
  private final List<Bar> doneBars = new ArrayList<>();
  private final Deque<int[]> callStack = new ArrayDeque<>();
  /** The call whose explicit deactivation left no call open, or null. */
  private int[] emptiedCall;
  /** The head a call was drawn with; its return answers with the same kind of head when that is open. */
  private final java.util.Map<int[], Tip> callTips = new java.util.IdentityHashMap<>();
  private final List<Constraint> constraints = new ArrayList<>();
  private double[] minX;
  /** The least x of a lifeline so that a note left of it starts at the margin; met by moving the whole diagram. */
  private double[] leftNoteMin;
  private double[] floorX;
  /** Bars (colours, outermost first) still open at the end of the previous page, per participant; and of this page. */
  private List<List<String>> carryIn;
  private List<List<String>> carryOut;
  private final List<Placed.Frame> frameStack = new ArrayList<>();
  private final Set<Integer> createdPending = new HashSet<>();
  private int createPendingIdx = -1;
  private int numberMode;
  private long[] numbers = {1};
  private long numberStep = 1;
  private String numberFormat;
  private String numberPattern;
  private boolean numbering;
  private long lastNumber;
  private double headBottom;
  private double top0;
  private double lastBottom;
  private final List<Placed.Message> allMessages = new ArrayList<>();
  private final List<Object> frameContent = new ArrayList<>();
  private final Map<Integer, Double> outgoingMax = new HashMap<>();
  private double incomingMax;
  private boolean hasIncoming;
  private final List<Placed.Note> pendingNotes = new ArrayList<>();
  private final List<NoteSpec> noteSpecs = new ArrayList<>();
  private final Map<Placed.Frame, NoteSpec> boundNotes = new java.util.IdentityHashMap<>();
  private final List<DividerSpec> dividerSpecs = new ArrayList<>();
  private double bottomExtra;
  private int pageLimit;

  /** A bar under construction. */
  private static final class Bar {
    final int idx;
    final int level;
    double y1;
    final String color;
    double y2 = Double.NaN;

    Bar(int idx, int level, double y1, String color) {
      this.idx = idx;
      this.level = level;
      this.y1 = y1;
      this.color = color;
    }
  }

  private record Constraint(int lo, int hi, double dist, Placed.Message message) {
    Constraint(int lo, int hi, double dist) {
      this(lo, hi, dist, null);
    }
  }

  /** A lifecycle statement inside a frame: the participant takes part in the frame's extent. */
  private record LifeRef(int index) {
  }

  private static final class NoteSpec {
    Item.Note item;
    int seq;
    int i1;
    int i2;
    double y;
    double h;
    double tw;
    double extraWidth;
    double shadow;
    double textInset;
    TextLayout text;
    int afterSelfLoop;
    Placed.Message selfMsg;
    double w;
    Placed.Frame frame;
    /** The smallest x a note may start at: 15, or 21 inside the left edge of its frame. */
    double leftMin = 15;
    boolean sameRow;
    int sourceLine;
    double loopRight;
    int level;
    /** An rnote holding a list is drawn as an ordinary note (decision 0130). */
    boolean asNote;
    /** The note opened its row of '&' members (decision 1323). */
    boolean rowFirst;
    boolean rowClear;
    /** The note over lanes sits relative to the lane before it, which a box separates from the margin (spec 19.5). */
    boolean boxRel;
    /** The least x of the note's lifeline so that the note starts at its margin, or 0 (see leftNoteMin). */
    double leftNeed;
    /** A note over several lanes whose first named lane lies right of its last: only the text sets its width. */
    boolean reversed;
    /** The frame this `note left:` / `note right:` follows: written after its closing `end`, it sits beside the frame. */
    Placed.Frame bound;
    /** The x the note is given once its frame is measured, or NaN. */
    double fixedX = Double.NaN;
  }

  private static final class DividerSpec {
    Placed.Divider div;
    Placed.Frame frame;
  }

  private SequenceLayout(SequenceDiagram d, SeqStyle st, SeqText tx, Limits limits, long deadline) {
    this.d = d;
    this.st = st;
    this.tx = tx;
    this.limits = limits;
    this.deadline = deadline;
  }

  /** The deadline for a layout that starts now. */
  static long deadlineFor(Limits limits) {
    return LayoutClock.after(limits.layoutBudget());
  }

  /**
   * What every page of a multi-page diagram shares: the minimum gaps between participants (the widest page decides)
   * and the activations carried over each page break. Worked out once per diagram, in one pass over the pages, under
   * one deadline (decision 1200: it used to be redone for every page, which was quadratic in the page count).
   */
  static final class PagePlan {
    private final double[] floor;
    private final List<List<List<String>>> carriedAfter;

    private PagePlan(double[] floor, List<List<List<String>>> carriedAfter) {
      this.floor = floor;
      this.carriedAfter = carriedAfter;
    }
  }

  /** The plan for a diagram of more than one page; null for a single page. */
  static PagePlan plan(SequenceDiagram d, SeqStyle style, SeqText text, Limits limits, double yOffset,
      long deadline) {
    if (d.pageCount() <= 1) {
      return null;
    }
    double[] floor = null;
    List<List<List<String>>> after = new ArrayList<>();
    List<List<String>> carried = null;
    for (int p = 0; p < d.pageCount(); p++) {
      SequenceLayout pre = new SequenceLayout(d, style, text, limits, deadline);
      pre.pageLimit = p;
      pre.top0 = MARGIN + yOffset;
      pre.carryIn = carried;
      pre.run();
      carried = pre.carryOut;
      after.add(carried);
      List<Placed.Head> hs = pre.out.heads;
      if (floor == null) {
        floor = new double[hs.size()];
      }
      for (int i = 0; i < hs.size() && i < floor.length; i++) {
        double g = i == 0 ? hs.get(0).x : hs.get(i).x - hs.get(i - 1).x;
        floor[i] = Math.max(floor[i], g);
      }
    }
    return new PagePlan(floor, after);
  }

  /**
   * Lays out one page of the diagram: the items between {@code newpage} statements numbered {@code page}. {@code plan}
   * is {@link #plan} of the same diagram (null for a single page); {@code deadline} is shared by all pages.
   */
  static Placed layout(SequenceDiagram d, SeqStyle style, SeqText text, Limits limits, int page, double yOffset,
      PagePlan plan, long deadline) {
    SequenceLayout l = new SequenceLayout(d, style, text, limits, deadline);
    l.pageLimit = page;
    l.top0 = MARGIN + yOffset;
    if (plan != null) {
      // every page draws all participants at the same places: the widest page decides
      l.floorX = plan.floor;
      l.carryIn = page >= 1 ? plan.carriedAfter.get(page - 1) : null;
    }
    l.run();
    return l.out;
  }

  // ---------------------------------------------------------------------------------------------- setup

  private void checkBudget() {
    if (LayoutClock.passed(deadline)) {
      throw new LayoutTimeout();
    }
  }

  /** Thrown when the layout budget is exhausted. */
  static final class LayoutTimeout extends RuntimeException {
    private static final long serialVersionUID = 1L;

    LayoutTimeout() {
      super("layout budget exceeded", null, false, false);
    }
  }

  private void run() {
    Selector sel = st.plain();
    msgFont = st.look("arrow", sel, 13, false).font();
    noteFont = st.look("note", sel, 13, false).font();
    String defaultAlignment = SeqStyle.lower(st.string("defaulttextalignment", sel));
    defaultCenter = defaultAlignment.equals("center");
    String specificNoteAlignment = st.string("notetextalignment", sel);
    noteTextLeft = "left".equalsIgnoreCase(specificNoteAlignment);
    noteAlignment = specificNoteAlignment == null ? defaultAlignment : SeqStyle.lower(specificNoteAlignment);
    // the tab text reads GroupHeaderFont*, the secondary label and the else text GroupFont* (decision 0070)
    groupFont = st.look("groupheader", sel, 13, true).font();
    groupSmallFont = st.look("group", sel, 11, true).font();
    dividerFont = st.look("divider", sel, 13, true).font();
    delayFont = st.look("delay", sel, 11, false).font();
    refFont = st.look("reference", sel, 12, false).font();
    numberFont = msgFont; // the number takes the message font (corpus tewhatuora ArrowFontSize 16)
    boxFont = st.look("box", sel, 13, true).font();
    pad = st.number("padding", sel, 0);
    headPad = st.number("padding", sel, st.number("themeparticipantpadding", sel, 0));
    lifeGap = st.number("themelifelinegap", sel, 0);
    actorThemePad = st.number("themeactorpadding", sel, 0);
    shiftX = actorThemePad != 0 ? st.number("themeleftshift", sel, 0) : 0;
    shiftY = actorThemePad != 0 ? st.number("themetopshift", sel, 0) : 0;
    boxPad = st.number("boxpadding", sel, 0);
    out.pad = pad;
    out.headPad = headPad;
    out.actorThemePad = actorThemePad;
    out.actorSkinPad = actorThemePad != 0 ? st.number("padding", sel, 0) : headPad;
    out.headRightMargin = st.number("themeheadrightmargin", sel, 0);
    double mm = st.number("maxmessagesize", sel, 0);
    wrapWidth = mm > 0 ? mm : 0;
    out.wrapped = wrapWidth > 0;
    out.footbox = d.footbox() && !"strictuml".equalsIgnoreCase(st.string("style", st.plain()));
    responseBelow = st.bool("responsemessagebelowarrow", sel, false);
    out.responseBelow = responseBelow;
    String a = st.string("messagealign", sel);
    if (a == null) {
      a = st.string("messagealignment", sel);
    }
    align = a == null ? "left" : a.strip().toLowerCase(Locale.ROOT);

    chooseParticipants();
    n = parts.size();
    minX = new double[n];
    leftNoteMin = new double[n];
    for (int i = 0; i < n; i++) {
      stacks.add(new ArrayDeque<>());
    }
    buildHeads();
    walkPage();
    solveAndPlace();
  }

  private void chooseParticipants() {
    Set<String> used = new HashSet<>();
    if (d.hideUnlinked()) {
      collectUsed(d.items(), used);
    }
    for (Participant p : d.participants()) {
      if (d.hideUnlinked() && !used.contains(p.id())) {
        continue;
      }
      index.put(p.id(), parts.size());
      parts.add(p);
    }
  }

  private void collectUsed(List<Item> items, Set<String> used) {
    ArrayDeque<List<Item>> work = new ArrayDeque<>();
    work.add(items);
    while (!work.isEmpty()) {
      for (Item it : work.poll()) {
        if (it instanceof Item.Message m) {
          if (m.from() != null) {
            used.add(m.from());
          }
          if (m.to() != null) {
            used.add(m.to());
          }
        } else if (it instanceof Item.Note nt) {
          used.addAll(nt.participants());
        } else if (it instanceof Item.Ref r) {
          used.addAll(r.participants());
        } else if (it instanceof Item.Group g) {
          for (Item.Branch b : g.branches()) {
            work.add(b.items());
          }
        }
      }
    }
  }

  // ---------------------------------------------------------------------------------------------- heads

  private void buildHeads() {
    double maxH = 0;
    for (int i = 0; i < n; i++) {
      Participant p = parts.get(i);
      Placed.Head h = new Placed.Head();
      h.index = i;
      h.participant = p;
      h.kind = p.kind();
      h.sourceLine = p.source() == null ? 0 : p.source().line();
      Selector sel = st.selector(p.stereotype());
      boolean actor = p.kind() == ParticipantKind.ACTOR;
      // control, entity, boundary and database read their own font skinparams, not the participant ones (corpus
      // tewhatuora: ParticipantFontSize 16 leaves a control name at 14, decision 0070)
      String fontKey = switch (p.kind()) {
        case ACTOR -> "actor";
        case CONTROL -> "control";
        case ENTITY -> "entity";
        case BOUNDARY -> "boundary";
        case DATABASE -> "database";
        default -> "participant";
      };
      SeqStyle.Look look = st.look(fontKey, sel, 14, false);
      FontSpec f = look.font();
      StringBuilder text = new StringBuilder();
      String stereo = stereotypeText(p.stereotype());
      if (stereo != null) {
        text.append("<i>«").append(stereo).append("»</i>").append('\n');
      }
      if (!p.body().isEmpty()) {
        text.append(String.join("\n", p.body()));
      } else {
        text.append(p.display());
      }
      // a name written between double angle brackets is shown with guillemets (corpus)
      String shown = Guillemets.apply(text.toString());
      // line breaks at the end of a link text add no line (corpus TCF01: "[[url Result\nRecord\n]]")
      shown = Regex.replaceAll(shown, "(?<!\\\\n)(?<!\n)(?:\\\\n|\n)++(?=\\]\\])", "");
      // DefaultTextAlignment left/right also aligns the lines of a multi-line head name (corpus pharm presc-use-case)
      String dta = SeqStyle.lower(st.string("defaulttextalignment", sel));
      Align nameAlign = "left".equals(dta) ? Align.LEFT : "right".equals(dta) ? Align.RIGHT : Align.CENTER;
      TextLayout lay = tx.block(shown, f, nameAlign, 0);
      h.name = lay;
      String tt = text.toString();
      int tb = 0;
      while (tt.endsWith("\\n") || tt.endsWith("\n")) {
        tt = tt.substring(0, tt.length() - (tt.endsWith("\n") ? 1 : 2));
        tb++;
      }
      h.trailingBlank = tb;
      h.nameWidth = lay.width();
      h.plainName = qualifiedName(p.id());
      h.tooltip = plain(p.display());
      h.stereotype = p.stereotype();
      double tw = lay.width();
      double th = lay.height() + tb * tx.lineHeight(f);
      switch (p.kind()) {
        case ACTOR -> {
          String as = SeqStyle.lower(st.string("actorstyle", sel));
          if (as.equals("awesome")) {
            h.width = Math.max(tw + 6, 55);
            h.height = 60 + th;
          } else if (as.equals("hollow")) {
            h.width = Math.max(tw + 6, 26);
            h.height = 33 + th;
          } else {
            // Padding N widens an actor head by 2N and (corpus ehealthsuisse, decision 0130); a theme that pads stick
            // figures (plain, 0.5) pads the 27 minimum by 2 x that and takes neither the participant padding nor the margins
            // participants get (THM-12-plain-actor-heads)
            h.flat = actorThemePad != 0;
            h.width = Math.max(tw + 6 + 2 * (h.flat ? st.number("padding", sel, 0) : headPad), 27 + 2 * actorThemePad);
            h.height = 59 + th + 2 * actorThemePad;
          }
        }
        case BOUNDARY -> {
          h.width = Math.max(tw + 6, 49);
          h.height = 31 + th;
        }
        case CONTROL, ENTITY -> {
          h.width = Math.max(tw + 6, 32);
          h.height = 31 + th;
        }
        case DATABASE -> {
          h.width = Math.max(tw + 6, 36);
          h.height = 45 + th;
        }
        case COLLECTIONS -> {
          h.width = tw + 2 * HEAD_PAD + 4;
          h.height = th + 2 * HEAD_PAD + 4;
        }
        case QUEUE -> {
          h.width = tw + 20;
          h.height = th + 2 * HEAD_PAD;
        }
        default -> {
          h.width = tw + 2 * (HEAD_PAD + headPad);
          h.height = th + 2 * (HEAD_PAD + headPad);
        }
      }
      h.hasTail = out.footbox;
      out.heads.add(h);
      // a created head taller than the rest (an actor) lowers the heads of all the others too (decision 1323)
      maxH = Math.max(maxH, h.flat ? h.height - 2 * shiftY : h.height);
    }
    // boxes shift the heads down
    double boxShift = 0;
    for (int bi = 0; bi < d.boxes().size(); bi++) {
      // each level of nesting adds one title row (decision 1323)
      boxShift = Math.max(boxShift, boxChainHeight(bi, true));
    }
    headBottom = top0 + boxShift + maxH;
    for (Placed.Head h : out.heads) {
      h.top = h.participant.created() ? Double.NaN : headBottom - h.height + (h.flat ? shiftY : 0);
    }
    cur = n == 0 ? top0 + 31.488 : headBottom + 1 + lifeGap;
    lastBottom = headBottom;
  }

  /** The title rows of box {@code bi} and, with {@code self}, of the boxes around it. */
  private double boxChainHeight(int bi, boolean self) {
    double h = 0;
    int c = self ? bi : d.boxes().get(bi).parent();
    for (; c >= 0; c = d.boxes().get(c).parent()) {
      h += boxHeaderHeight(d.boxes().get(c));
    }
    return h;
  }

  private double boxHeaderHeight(Box b) {
    // Padding N lowers the heads of a box by 4N (corpus ehealthsuisse, decision 0130)
    if (b.title() == null || b.title().isBlank()) {
      return 5 + 4 * pad;
    }
    TextLayout t = tx.label(b.title(), boxFont, Align.LEFT, 0);
    return t.height() + 5 + 4 * pad;
  }

  private static String stereotypeText(String s) {
    if (s == null) {
      return null;
    }
    String t = s.strip();
    if (t.startsWith("(")) {
      int q = t.indexOf(')');
      if (q > 0) {
        t = t.substring(q + 1).strip();
      }
    }
    return t.isEmpty() ? null : t;
  }

  private static String plain(String raw) {
    return org.hl7.fhir.uml.text.CreoleParser.parse(raw == null ? "" : raw).plainText().strip();
  }

  // ---------------------------------------------------------------------------------------------- walk

  private int idx(String id) {
    if (id == null) {
      return -1;
    }
    Integer i = index.get(id);
    return i == null ? -1 : i;
  }

  private void walkPage() {
    // Items of the requested page.
    List<Item> items = pageItems();
    boolean firstPage = pageLimit == 0;
    boolean lastPage = pageLimit >= d.pageCount() - 1;
    if (!firstPage && n > 0) {
      out.pageLines.add(new double[] {headBottom + 11});
      cur += 13;
    }
    if (!firstPage && carryIn != null) {
      // a bar left open by the previous page starts again under the heads (SEQ-39/e)
      for (int i = 0; i < n && i < carryIn.size(); i++) {
        for (String c : carryIn.get(i)) {
          activate(i, headBottom + 1, c);
        }
      }
    }
    walk(items, null, 0);
    if (!lastPage && n > 0) {
      out.pageLines.add(new double[] {cur + 18});
      cur += 12;
    }
    // close open bars
    carryOut = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      List<String> open = new ArrayList<>();
      java.util.Iterator<Bar> up = stacks.get(i).descendingIterator();
      while (up.hasNext()) {
        open.add(up.next().color);
      }
      carryOut.add(open);
      for (Bar b : stacks.get(i)) {
        b.y2 = Double.isNaN(lastMsgY) ? cur + 18 : Math.max(lastMsgY, cur) + 18;
        b.y2 = cur + 18;
        doneBars.add(b);
      }
      stacks.get(i).clear();
    }
  }

  private List<Item> pageItems() {
    List<Item> all = d.items();
    if (d.pageCount() <= 1) {
      return all;
    }
    List<Item> page = new ArrayList<>();
    int p = 0;
    for (Item it : all) {
      if (it instanceof Item.NewPage) {
        p++;
        continue;
      }
      if (p == pageLimit) {
        page.add(it);
      }
    }
    return page;
  }

  private void walk(List<Item> items, Placed.Frame frame, int depth) {
    record Position(List<Item> items, int index) {
    }
    Deque<Position> pending = null;
    int ix = 0;
    while (true) {
      if (ix == items.size()) {
        if (pending == null || pending.isEmpty()) {
          return;
        }
        Position next = pending.pop();
        items = next.items();
        ix = next.index();
        continue;
      }
      Item it = items.get(ix++);
      checkBudget();
      if (!(it instanceof Item.Note || it instanceof Item.AutoNumber || it instanceof Item.AutoActivate)) {
        // a 'note left:' / 'note right:' binds to a frame only right after its 'end' (spec 21.6: the previous item);
        // a frame, divider, delay, ref, lifecycle or message in between ends that (decision 1367)
        lastEndedFrame = null;
      }
      if (it instanceof Item.Message m) {
        message(m, frame);
      } else if (it instanceof Item.Return r) {
        returnMessage(r, frame);
      } else if (it instanceof Item.Lifecycle l) {
        lifecycle(l);
        if (frame != null && n > 0) {
          int li = l.participant() == null ? lastIndex() : idx(l.participant());
          if (li >= 0) {
            frame.contents.add(new LifeRef(li));
            noteFrameIndices(frame, li, li);
          }
        }
      } else if (it instanceof Item.Note nt) {
        // a 'note right of P' that an 'activate P' follows sits beside the bar the activation opens at the last
        // message row (corpus fhircast ContentExchange*)
        noteBarFollows = false;
        for (int k = ix; k < items.size() && nt.participants().size() == 1
            && items.get(k) instanceof Item.Lifecycle lc && lc.action() != LifecycleAction.CREATE; k++) {
          if (lc.action() == LifecycleAction.ACTIVATE && nt.participants().get(0).equals(lc.participant())) {
            noteBarFollows = true;
            break;
          }
        }
        note(nt, frame);
        noteBarFollows = false;
      } else if (it instanceof Item.Group g) {
        if (depth >= MAX_DEPTH) {
          // Keep the existing unframed traversal beyond the drawing cutoff, using heap space for pending branches.
          if (pending == null) {
            pending = new ArrayDeque<>();
          }
          pending.push(new Position(items, ix));
          for (int b = g.branches().size() - 1; b >= 0; b--) {
            pending.push(new Position(g.branches().get(b).items(), 0));
          }
          ix = items.size();
        } else {
          group(g, frame, depth);
        }
      } else if (it instanceof Item.Ref r) {
        ref(r, frame);
      } else if (it instanceof Item.Divider dv) {
        divider(dv, frame);
      } else if (it instanceof Item.Delay dl) {
        delay(dl, frame);
      } else if (it instanceof Item.AnchorArrow aa) {
        anchorSpan(aa);
      } else if (it instanceof Item.Spacing sp) {
        cur += sp.pixels();
      } else if (it instanceof Item.AutoNumber an) {
        autonumber(an);
      } else if (it instanceof Item.AutoActivate aa) {
        autoActivate = aa.on();
      }
    }
  }

  // ---- messages

  private void message(Item.Message it, Placed.Frame frame) {
    if (it.hidden() && it.from() == null && it.to() == null) {
      return;
    }
    int a = it.from() == null ? -1 : idx(it.from());
    int b = it.to() == null ? -1 : idx(it.to());
    if (it.from() != null && a < 0 || it.to() != null && b < 0) {
      return; // participant removed (hide unlinked cannot do this, but be safe)
    }
    Placed.Message pm = new Placed.Message();
    pm.item = it;
    pm.fromIndex = a;
    pm.toIndex = b;
    pm.leftTip = it.fromTip();
    pm.rightTip = it.toTip();
    pm.dotted = it.dotted();
    pm.hidden = it.hidden();
    pm.color = it.color();
    pm.reversed = it.reversed();
    pm.self = a >= 0 && a == b;
    pm.sourceLine = it.source() == null ? 0 : it.source().line();
    pm.seq = ++seqCounter;
    pm.idFrom = a >= 0 ? "part" + (parts.get(a).declarationIndex() + 1) : null;
    pm.idTo = b >= 0 ? "part" + (parts.get(b).declarationIndex() + 1) : null;
    messageCommon(pm, it.label(), frame, it.shortcuts(), it.reversed());
  }

  /** An explicit deactivation ends the innermost call into {@code participant}, so a later return skips it. */
  private void popCall(int participant) {
    for (java.util.Iterator<int[]> it = callStack.iterator(); it.hasNext();) {
      int[] c = it.next();
      if (c[0] == participant) {
        it.remove();
        // a return after every call was ended by hand still answers the last one ended (corpus recuperacion-resumen)
        emptiedCall = callStack.isEmpty() ? c : null;
        return;
      }
    }
  }

  /** The head at the callee end of a call. */
  private static Tip callTip(Placed.Message pm) {
    return pm.rightTip;
  }

  private void returnMessage(Item.Return r, Placed.Frame frame) {
    int from;
    int to;
    Tip callHead = null;
    int[] top = callStack.peek();
    if (top != null && top[0] == top[1] && lastMessage != null && !lastMessage.self && lastMessage.fromIndex >= 0
        && lastMessage.toIndex >= 0 && lastMessage.toIndex != top[0]) {
      // a bar opened by hand before the last message answers nothing: the return answers that message (SEQ-09 r-e)
      top = null;
    }
    if (top != null) {
      callStack.pop();
      emptiedCall = null;
      callHead = callTips.remove(top);
      from = top[0];
      to = top[1];
      if (from == to && lastMessage != null && lastMessage.toIndex == from && lastMessage.fromIndex >= 0) {
        to = lastMessage.fromIndex; // the caller was not known when the bar was opened
      }
      pendingReturn = from;
    } else if (emptiedCall != null) {
      from = emptiedCall[0];
      to = emptiedCall[1];
      callHead = callTips.remove(emptiedCall);
      emptiedCall = null;
    } else if (lastMessage != null && lastMessage.fromIndex >= 0 && lastMessage.toIndex >= 0) {
      from = lastMessage.toIndex;
      to = lastMessage.fromIndex;
      callHead = callTip(lastMessage);
    } else {
      return;
    }
    Placed.Message pm = new Placed.Message();
    pm.fromIndex = from;
    pm.toIndex = to;
    pm.leftTip = Tip.NONE;
    pm.rightTip = callHead != null && callHead.head() == Head.THIN && callHead.marker() == Tip.Marker.NONE
        ? callHead : new Tip(Head.FILLED, callHead != null && callHead.marker() == Tip.Marker.CIRCLE ? Tip.Marker.CIRCLE : Tip.Marker.NONE);
    pm.dotted = true;
    pm.self = from == to;
    pm.sourceLine = r.source() == null ? 0 : r.source().line();
    pm.seq = ++seqCounter;
    pm.idFrom = "part" + (parts.get(from).declarationIndex() + 1);
    pm.idTo = "part" + (parts.get(to).declarationIndex() + 1);
    pm.item = new Item.Message(parts.get(from).id(), parts.get(to).id(), End.PARTICIPANT, End.PARTICIPANT, Tip.NONE,
        pm.rightTip, true, null, false, false, false, r.label(), List.of(), false, null, r.source());
    messageCommon(pm, r.label(), frame, List.of(), false);
  }

  /** {@code ..text..}: the text between two short dotted rules (corpus). */
  private static final java.util.regex.Pattern DOTTED_RULE = Regex.compile("^\\.\\.([^.\\n].*?)\\.\\.$");
  static final double RULE_ARM = 7;

  private void messageCommon(Placed.Message pm, String labelRaw, Placed.Frame frame, List<Shortcut> shortcuts,
      boolean reversed) {
    boolean labelled = labelRaw != null && !labelRaw.isBlank();
    // number
    String number = nextNumber();
    pm.number = number;
    java.util.regex.Matcher rule = labelled ? Regex.on(DOTTED_RULE, labelRaw.strip()) : null;
    pm.ruleLabel = rule != null && rule.matches() && !labelRaw.contains("\\n");
    TextLayout label = labelled ? tx.label(pm.ruleLabel ? rule.group(1).strip() : labelRaw, msgFont,
        "center".equals(align) || defaultCenter && !pm.self ? Align.CENTER : Align.LEFT,
        wrapWidth) : null;
    double numW = 0;
    if (number != null) {
      boolean bold = numberFormat == null || numberFormat.toLowerCase(Locale.ROOT).contains("<b>");
      FontSpec nf = numberFont.withBold(bold);
      pm.numberBold = bold;
      pm.numberColor = numberColour();
      numW = tx.width(number, nf);
      pm.numberWidth = numW;
    }
    double lh = tx.lineHeight(msgFont);
    double labelH = label == null ? (number != null ? lh : 0) : label.height();
    if (label != null && number != null) {
      labelH = Math.max(labelH, lh);
    }
    double labelW = label == null ? 0 : label.width() + (pm.ruleLabel && number == null ? 2 * RULE_ARM : 0);
    // a numbered message without a label still carries a blank text after the number, which counts (SEQ-17/d)
    double totalW = number == null ? labelW : (numW + 4 + (label == null ? tx.width(" ", msgFont) : labelW));
    boolean below = responseBelow && reversed && !pm.self;
    pm.below = below;
    double y;
    if (below) {
      y = cur + 12 + (frame == null ? 0 : 0);
      y = cur + 14 + labelH - 17.311 + 0;
      y = Math.max(y, cur + 12);
    } else {
      y = cur + 14 + labelH + 2 * pad;
    }
    for (Shortcut sc : shortcuts) {
      if (sc.action() == LifecycleAction.CREATE && idx(sc.participant()) >= 0) {
        createPendingIdx = idx(sc.participant()); // 'A -> B ** : x' creates B like 'create B' (SEQ-13/c)
      }
    }
    // created participant: head at this message
    int a = pm.fromIndex;
    int b = pm.toIndex;
    // what the message does to bars, heads and crosses is tied to its shaft: if a taller member of its '&' row
    // moves the shaft later, relayoutRow() runs these again with the final y
    List<Runnable> effects = new ArrayList<>();
    if (createPendingIdx >= 0 && b == createPendingIdx) {
      Placed.Head h = out.heads.get(b);
      final double headRise = 21.311 + (labelH > lh ? labelH - lh : 0) + 2 * pad; // decision 1323
      h.top = y - headRise;
      h.tail = true;
      effects.add(() -> h.top = pm.y - headRise);
    }
    boolean parallel = pm.item != null && pm.item.parallel() && lastMessage != null && !Double.isNaN(lastMsgY)
        && !pm.below && !below && rowOpen;
    if (parallel && pm.item.fromEnd() == End.INCOMING && lastMessage.item.fromEnd() == End.INCOMING
        && lastMessage.toIndex >= 0 && lastMessage.toIndex < b) {
      pm.incomingFrom = lastMessage.toIndex;
    }
    double rowStart = cur;
    if (!parallel && lastMessage != null && lastMessage.createdTarget) {
      Placed.Head created = out.heads.get(lastMessage.toIndex);
      double clearance = Math.max(0, created.top + created.height + 22.311 - y);
      rowStart += clearance;
      y += clearance;
      if (createPendingIdx >= 0 && b == createPendingIdx) {
        out.heads.get(b).top += clearance;
      }
    }
    pm.rowM = y;
    if (parallel) {
      // '&' shares the row of the previous message; the row is as tall as its tallest member (decision 1323)
      pm.rowM = rowCur0 + 14 + labelH + 2 * pad;
      if (rowMsgs.size() == 1) {
        parallelRows.add(new ArrayList<>(rowMsgs));
      }
      if (!rowMsgs.isEmpty()) {
        parallelRows.get(parallelRows.size() - 1).add(pm);
      }
      rowMsgs.add(pm);
      relayoutRow();
      y = pm.y;
      // this member's own head effect (the only one so far) is not in rowEffects yet, so relayoutRow() did not run it:
      // a participant it creates starts from the final shaft, like one an earlier member created
      effects.forEach(Runnable::run);
    } else if (!pm.below && !below) {
      rowMsgs.clear();
      rowNotes.clear();
      rowMsgs.add(pm);
      rowCur0 = rowStart;
      pm.rowM = y;
      rowOpen = true;
    } else {
      rowOpen = false;
    }
    pm.y = y;
    pm.label = label == null ? null : new Placed.Block(label, 0, 0);
    // levels before the shortcuts
    int srcBefore = a >= 0 ? stacks.get(a).size() : 0;
    int dstBefore = b >= 0 ? stacks.get(b).size() : 0;
    for (Bar done : doneBars) {
      if (done.idx == a) {
        pm.endedLevel = Math.max(pm.endedLevel, done.level);
      }
    }
    boolean wasReturn = pendingReturn >= 0;
    if (wasReturn) {
      Bar closed = deactivateAt(pendingReturn, y);
      if (closed != null) {
        effects.add(() -> closeBar(closed, pm.y));
      }
      pendingReturn = -1;
    }
    int reached = 0; // the highest bar level a shortcut of a self message reaches on its sender
    for (Shortcut s : shortcuts) {
      int pi = idx(s.participant());
      if (pi < 0) {
        continue;
      }
      switch (s.action()) {
        case ACTIVATE -> {
          Bar opened = activate(pi, pm.self ? y + 13 : y, s.color());
          effects.add(() -> opened.y1 = pm.y + (pm.self ? 13 : 0));
          if (pm.self && pi == a) {
            reached = Math.max(reached, stacks.get(pi).size());
          }
          int[] call = new int[] {pi, a == pi ? b : a};
          callStack.push(call);
          callTips.put(call, callTip(pm));
        }
        case DEACTIVATE -> {
          Bar closed = deactivateAt(pi, y);
          if (closed != null) {
            effects.add(() -> closeBar(closed, pm.y));
          }
          popCall(pi);
        }
        case DESTROY -> {
          List<Bar> closed = destroy(pi, y, y + 8);
          Placed.Head dh = out.heads.get(pi);
          effects.add(() -> {
            dh.destroyY = pm.y;
            dh.destroyEnd = pm.y + 8;
            closed.forEach(bar -> bar.y2 = pm.y);
          });
        }
        case CREATE -> {
          // handled through createPendingIdx
        }
      }
    }
    if (autoActivate && !wasReturn && b >= 0 && a >= 0 && shortcuts.stream().noneMatch(s -> s.action() == LifecycleAction.ACTIVATE)) {
      int[] top = callStack.peek();
      if (pm.dotted && top != null && top[0] == a && top[1] == b) {
        // a dotted reply to the caller ends the call
        callStack.pop();
        Bar closed = deactivateAt(a, y);
        if (closed != null) {
          effects.add(() -> closeBar(closed, pm.y));
        }
      } else if (pm.dotted) {
        // a dotted message answering no open call opens no bar (corpus ClientRegistration-dGA)
      } else {
        Bar opened = activate(b, pm.self ? y + 13 : y, null);
        effects.add(() -> opened.y1 = pm.y + (pm.self ? 13 : 0));
        pm.barOpenedAfter = pm.self; // closing it at once keeps the moved loop (corpus ITI.BasicAudit IUA-processflow)
        int[] call = new int[] {b, a};
        callStack.push(call);
        callTips.put(call, callTip(pm));
      }
    }
    pm.srcLevel = srcBefore;
    pm.srcLevelAfter = a >= 0 ? stacks.get(a).size() : 0;
    if (reached > pm.srcLevelAfter && reached > srcBefore) {
      // 'A -> A ++--': a bar opened and closed at once still moves the loop, the label and the tip (corpus fhircast)
      pm.srcLevelAfter = reached;
      pm.barOpenedAfter = true;
    }
    pm.dstLevel = b >= 0 ? stacks.get(b).size() : 0;
    if (pm.dstLevel < dstBefore && a != b) {
      pm.dstLevel = dstBefore;
    }
    if (createPendingIdx >= 0 && b == createPendingIdx) {
      pm.createdTarget = true;
      createPendingIdx = -1;
    }
    // vertical pitch
    if (!parallel) {
      cur = y + (pm.self ? 13 : 0);
    }
    if (below) {
      // the label hangs under the shaft and takes its height plus 2 (evidence: corpus responseMessageBelowArrow)
      cur = y + labelH + 2;
    }
    if (!effects.isEmpty()) {
      rowEffects.put(pm, effects);
    }
    lastMsgY = y;
    lastFrameEndY = Double.NaN;
    lastEndedFrame = null;
    afterFrameBarY = Double.NaN;
    frameOpenedSinceMessage = false;
    rowBreak = false;
    lastMessage = pm;
    unrelatedDeactivate = false;
    lastNoteTop = Double.NaN;
    msgCount++;
    out.messages.add(pm);
    if (pm.item != null && pm.item.anchor() != null) {
      anchored.put(pm.item.anchor(), pm);
    }
    allMessages.add(pm);
    pm.labelWidth = totalW;
    pm.labelHeight = labelH;
    pm.inFrame = frame != null;
    pm.frame = frame;
    if (frame != null) {
      frame.contents.add(pm);
      noteFrameIndices(frame, a, b);
      int lo = Math.min(a, b);
      int hi = Math.max(a, b);
      if (lo >= 0 && hi == lo + 1 && totalW + 24 > (out.heads.get(lo).width + out.heads.get(hi).width) / 2 + 10) {
        frame.widenedPairs.add(lo);
      }
    }
    addMessageConstraints(pm, totalW, reversed);
  }


  // ---- rows of '&' members (decision 1323)

  private final List<Placed.Message> rowMsgs = new ArrayList<>();
  private final List<List<Placed.Message>> parallelRows = new ArrayList<>();
  private final List<NoteSpec> rowNotes = new ArrayList<>();
  /** What each message did to bars, heads and crosses, redone when a taller member of its row moves its shaft. */
  private final java.util.Map<Placed.Message, List<Runnable>> rowEffects = new java.util.IdentityHashMap<>();
  /** The cursor before the first member of the open row. */
  private double rowCur0;
  /** Whether the last item was a message or an {@code &} note that a further {@code &} joins. */
  private boolean rowOpen;

  /** The height of a note in a row, which is centred on the row's shaft: its text plus 10. */
  private static double rowNoteHeight(NoteSpec ns) {
    return ns.text.height() + 10 + ns.shadow;
  }

  /**
   * Places the members of the open row: the shaft {@code S} is the tallest member's own shaft (a self message's loop
   * starts 2.5 above it, so it counts 2.5 more), a note is centred on it and may lower it; the next row starts after
   * the self loop or the note.
   */
  private void relayoutRow() {
    double s = Double.NEGATIVE_INFINITY;
    boolean anySelf = false;
    for (Placed.Message m : rowMsgs) {
      s = Math.max(s, m.rowM + (m.self ? 2.5 : 0));
      anySelf |= m.self;
    }
    double msgShaft = s;
    // a message label of several lines lowers the shaft; a note that joins the row is placed by the shaft of a
    // one-line label (spec sequence 19.8: first arrow = max(message shaft, 59.5 + 7.65 n))
    double extraLabel = 0;
    for (Placed.Message m : rowMsgs) {
      extraLabel = Math.max(extraLabel, m.labelHeight > 15.311 ? m.labelHeight - 15.311 : 0);
    }
    for (NoteSpec ns : rowNotes) {
      // a note that opened the row sits where a note alone would (13 below the cursor); one that follows a message
      // is 16.312 above that message's shaft
      s = Math.max(s, ns.rowFirst ? rowCur0 + 13 + rowNoteHeight(ns) / 2
          : msgShaft - extraLabel - 16.312 + rowNoteHeight(ns) / 2);
    }
    double next = anySelf ? s - 2.5 + 13 : s;
    for (NoteSpec ns : rowNotes) {
      if (ns.item.position() == Item.NotePosition.RIGHT && !ns.rowClear) {
        // a message of the row that starts right of the note's participant clears the note by 6
        for (Placed.Message m : rowMsgs) {
          int lo = Math.min(m.fromIndex < 0 ? n : m.fromIndex, m.toIndex < 0 ? n : m.toIndex);
          if (lo > ns.i1 && lo < n) {
            constraints.add(new Constraint(ns.i1, lo, 5 + ns.w + ns.shadow + 6));
            ns.rowClear = true;
          }
        }
      }
    }
    for (Placed.Message m : rowMsgs) {
      m.y = m.self ? s - 2.5 : s;
    }
    for (NoteSpec ns : rowNotes) {
      ns.y = s - rowNoteHeight(ns) / 2;
      next = Math.max(next, ns.y + rowNoteHeight(ns) - 3);
      lastNoteTop = ns.y;
    }
    for (Placed.Message m : rowMsgs) {
      List<Runnable> fx = rowEffects.get(m);
      if (fx != null) {
        fx.forEach(Runnable::run);
      }
    }
    cur = next;
    lastMsgY = rowMsgs.get(rowMsgs.size() - 1).y;
    lastBottom = Math.max(lastBottom, cur);
  }

  private void noteFrameIndices(Placed.Frame f, int a, int b) {
    for (Placed.Frame x = f; x != null; x = x.parent) {
      for (int i : new int[] {a, b}) {
        if (i >= 0) {
          x.minIndex = Math.min(x.minIndex, i);
          x.maxIndex = Math.max(x.maxIndex, i);
        }
      }
    }
  }

  /**
   * The label-driven lane gap grows when the destination carries bars. A message that runs to the right arrives at
   * the outer bar's left edge, so the growth is a flat 5 however deep the bars nest (spec 21.1); one that runs to the
   * left arrives at the right edge of the innermost bar, 5 for each level.
   */
  private static double dstGap(Placed.Message pm) {
    return pm.fromIndex < pm.toIndex ? (pm.dstLevel > 0 ? 5 : 0) : 5 * pm.dstLevel;
  }

  private void addMessageConstraints(Placed.Message pm, double w, boolean reversed) {
    int a = pm.fromIndex;
    int b = pm.toIndex;
    if (pm.hidden && w == 0) {
      return;
    }
    if (a >= 0 && b >= 0 && a != b) {
      int lo = Math.min(a, b);
      int hi = Math.max(a, b);
      double need = w + 24 + (w > 0 ? (pm.number != null ? 4 : 2) * pad : 0);
      if (w == 0 && pm.number == null) {
        need = 0;
      }
      // target activated: label-driven distance grows by 5
      need += dstGap(pm) + (a < b ? 0 : pm.srcLevel > 0 ? 5 : 0);
      if (parts.get(hi).created() && b == hi) {
        // the label clears the created head's half width, however many participants the message skips (decision 1323)
        need += out.heads.get(hi).width / 2;
        constraints.add(new Constraint(lo, hi, need, pm));
      } else if (need > 0) {
        constraints.add(new Constraint(lo, hi, need, pm));
      }
    } else if (a >= 0 && a == b) {
      // self message: next lifeline is at least x0 + 50 or label end + 7 away
      double x0off = pm.srcLevel > 0 ? 5 * pm.srcLevel : 0;
      double loop = 42 + 5 * Math.max(0, pm.srcLevelAfter - pm.srcLevel);
      double need = Math.max(x0off + loop + 8,
          x0off + 5 * Math.max(0, pm.srcLevelAfter - pm.srcLevel) + 7 + w + 7
              + (w > 0 ? (pm.number != null ? 4 : 2) * pad : 0));
      // bars that ended before the message still widen the gap, 5 for each level they reached (spec 21.2)
      need += 5 * Math.max(0, pm.endedLevel - Math.max(pm.srcLevel, pm.srcLevelAfter));
      if (pm.reversed) {
        // reversed self message: the loop and label are left of the lifeline (evidence: SEQ-08/f, corpus cow-ig)
        need = Math.max(50, w + 14 + 5 * pm.srcLevel);
        pm.selfNeed = need;
        if (a > 0) {
          constraints.add(new Constraint(a - 1, a, need));
        } else {
          minX[a] = Math.max(minX[a], MARGIN + need);
        }
        return;
      }
      if (a + 1 < n) {
        constraints.add(new Constraint(a, a + 1, need));
      }
      pm.selfNeed = need;
    } else if (a < 0 && b >= 0 && pm.item.fromEnd() == End.INCOMING) {
      double need = incomingDistance(w);
      if (pm.incomingFrom >= 0) {
        constraints.add(new Constraint(pm.incomingFrom, b, need));
      } else {
        minX[b] = Math.max(minX[b], MARGIN + need);
      }
    } else if (a < 0 && b >= 0 && pm.item.fromEnd() == End.LEFT_BORDER) {
      // incoming: A at >= 10 + w + 24
      minX[b] = Math.max(minX[b], MARGIN + w + 24);
      pm.incoming = true;
      hasIncoming = true;
    } else if (b < 0 && a >= 0 && pm.item.toEnd() == End.RIGHT_BORDER) {
      outgoingMax.merge(a, w, Math::max);
      pm.outgoing = true;
    } else if (b < 0 && a >= 0) {
      pm.stub = true;
    } else if (a < 0 && b >= 0) {
      pm.stub = true;
    }
  }

  private double incomingDistance(double width) {
    return width + 24 + 2 * pad;
  }

  // ---- numbering

  private void autonumber(Item.AutoNumber an) {
    switch (an.mode()) {
      case STOP -> numbering = false;
      case RESUME -> {
        numbering = true;
        if (an.format() != null) {
          setNumberFormat(an.format());
        }
        if (an.step() != null) {
          numberStep = an.step();
        }
        numbers = new long[] {lastNumber + numberStep};
      }
      case INC -> {
        numbering = true;
        int lv = an.level() == null || an.level().isEmpty() ? 0 : an.level().charAt(0) - 'A';
        if (lv >= 0 && lv < numbers.length) {
          numbers[lv]++;
          for (int i = lv + 1; i < numbers.length; i++) {
            numbers[i] = 1;
          }
        }
      }
      default -> {
        numbering = true;
        long[] start = {1};
        if (an.start() != null) {
          try {
            String[] parts = Regex.split(an.start(), "\\.");
            start = new long[parts.length];
            for (int i = 0; i < parts.length; i++) {
              start[i] = Long.parseLong(parts[i]);
            }
          } catch (NumberFormatException e) {
            start = new long[] {1};
          }
        }
        numbers = start;
        numberStep = an.step() == null ? 1 : an.step();
        setNumberFormat(an.format());
      }
    }
  }

  private void setNumberFormat(String format) {
    numberFormat = format;
    numberPattern = format == null ? null : withoutFormatTags(format);
  }

  /** Removes a tag from the first opening bracket through the next closing bracket. */
  private static String withoutFormatTags(String format) {
    int start = 0;
    StringBuilder plain = new StringBuilder();
    for (int open = format.indexOf('<'); open >= 0; open = format.indexOf('<', start)) {
      int close = format.indexOf('>', open + 1);
      if (close < 0) {
        break;
      }
      plain.append(format, start, open);
      start = close + 1;
    }
    return start == 0 ? format : plain.append(format, start, format.length()).toString();
  }

  private String nextNumber() {
    if (!numbering) {
      return null;
    }
    int last = numbers.length - 1;
    long v = numbers[last];
    lastNumber = v;
    if (last > 0) {
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < numbers.length; i++) {
        sb.append(i == 0 ? "" : ".").append(numbers[i]);
      }
      numbers[last] = v + numberStep;
      return sb.toString();
    }
    numbers[0] = v + numberStep;
    return formatNumber(v);
  }

  private static final java.util.regex.Pattern FORMAT_COLOUR = Regex.compile(
      "<font\\s+color\\s*=\\s*[\"']?([^>\"'\\s]+)|<color[: ]\\s*([^>\\s]+)",
      java.util.regex.Pattern.CASE_INSENSITIVE);

  /** The colour the number format asks for ({@code <font color=red>} or {@code <color:red>}), else null. */
  private String numberColour() {
    if (numberFormat == null) {
      return null;
    }
    java.util.regex.Matcher m = Regex.on(FORMAT_COLOUR, numberFormat);
    if (!m.find()) {
      return null;
    }
    return m.group(1) != null ? m.group(1) : m.group(2);
  }

  private String formatNumber(long v) {
    if (numberFormat == null) {
      return Long.toString(v);
    }
    String f = numberPattern;
    int s = -1;
    int e = -1;
    for (int i = 0; i < f.length(); i++) {
      char c = f.charAt(i);
      if (c == '0' || c == '#') {
        if (s < 0) {
          s = i;
        }
        e = i + 1;
      } else if (s >= 0) {
        break;
      }
    }
    if (s < 0) {
      return f.isBlank() ? Long.toString(v) : f;
    }
    String run = f.substring(s, e);
    String digits = Long.toString(v);
    int width = run.length();
    boolean zero = run.indexOf('0') >= 0;
    StringBuilder sb = new StringBuilder();
    if (zero) {
      for (int i = digits.length(); i < width; i++) {
        sb.append('0');
      }
    }
    sb.append(digits);
    return f.substring(0, s) + sb + f.substring(e);
  }

  // ---- activation and lifecycle

  /** A {@code deactivate} of a participant outside the last message came after that message (decision 0130). */
  private boolean unrelatedDeactivate;

  private void lifecycle(Item.Lifecycle l) {
    int i = l.participant() == null ? lastIndex() : idx(l.participant());
    if (i < 0) {
      return;
    }
    switch (l.action()) {
      case ACTIVATE -> {
        boolean onLastRow = lastMessage != null && !frameOpenedSinceMessage
            && (lastMessage.fromIndex == i || lastMessage.toIndex == i);
        double y = Double.isNaN(lastMsgY) ? cur + 8 : onLastRow ? lastMsgY : cur + 8;
        boolean afterSelf = onLastRow && lastMessage.self && lastMessage.fromIndex == i && !lastMessage.reversed
            && lastMessage.y == y;
        // the oracle drops the colour of a bar opened after a deactivate of a third participant (gh-dicom-2)
        activate(i, afterSelf ? y + 13 : y, unrelatedDeactivate ? null : l.color());
        if (lastMessage != null && lastMessage.toIndex == i && lastMessage.fromIndex >= 0 && lastMessage.fromIndex != i
            && lastMessage.y == y && !lastMessage.hidden) {
          int lo = Math.min(i, lastMessage.fromIndex);
          int hi = Math.max(i, lastMessage.fromIndex);
          lastMessage.dstLevel = stacks.get(i).size();
          if (lastMessage.createdTarget) {
            out.heads.get(i).createdHeadShift = lastMessage.fromIndex < i ? -5 : 5;
          }
          constraints.add(new Constraint(lo, hi, lastMessage.labelWidth + 24 + dstGap(lastMessage)
              + (lastMessage.fromIndex > i && lastMessage.srcLevel > 0 ? 5 : 0)
              + (lastMessage.labelWidth > 0 ? (lastMessage.number != null ? 4 : 2) * pad * (hi - lo > 1 ? 2 : 1) : 0)));
        }
        if (lastMessage != null && !lastMessage.self && lastMessage.fromIndex == i && lastMessage.toIndex >= 0
            && lastMessage.y == y && !lastMessage.hidden) {
          // a bar opened at the message row on the sender: the shaft leaves from the bar's edge
          lastMessage.srcLevel = stacks.get(i).size();
          if (lastMessage.toIndex < i) {
            // right to left: the label and the next gap move 5 for the sender's bar
            Placed.Message lm = lastMessage;
            double need = lm.labelWidth + 24 + (lm.labelWidth > 0 ? 2 * pad : 0) + dstGap(lm) + 5;
            if (lm.labelWidth > 0 || lm.number != null) {
              constraints.add(new Constraint(lm.toIndex, i, need));
            }
          }
        }
        if (lastMessage != null && lastMessage.self && lastMessage.fromIndex == i && lastMessage.y == y
            && !lastMessage.reversed && !lastMessage.hidden) {
          // a bar opened right after a self message: the loop and label move 5 right, as for 'A -> A ++'
          lastMessage.srcLevelAfter = stacks.get(i).size();
          lastMessage.barOpenedAfter = true;
          double x0off = lastMessage.srcLevel > 0 ? 5 * lastMessage.srcLevel : 0;
          double loop = 42 + 5 * Math.max(0, lastMessage.srcLevelAfter - lastMessage.srcLevel);
          double need = Math.max(x0off + loop + 8, x0off + 5 * Math.max(0, lastMessage.srcLevelAfter - lastMessage.srcLevel) + 7 + lastMessage.labelWidth + 7);
          lastMessage.selfNeed = need;
          if (i + 1 < n) {
            constraints.add(new Constraint(i, i + 1, need));
          }
        }
        int caller = lastMessage != null && lastMessage.toIndex == i ? lastMessage.fromIndex : i;
        int[] call = new int[] {i, caller < 0 ? i : caller};
        boolean sender = lastMessage != null && lastMessage.fromIndex == i && lastMessage.toIndex != i;
        if (!sender) { // activating the sender of the last message does not open a call to answer (corpus)
          callStack.push(call);
          if (lastMessage != null && lastMessage.toIndex == i) {
            callTips.put(call, callTip(lastMessage));
          }
        }
      }
      case DEACTIVATE -> {
        unrelatedDeactivate |= lastMessage != null && lastMessage.fromIndex != i && lastMessage.toIndex != i
            && !lastMessage.self;
        deactivateAt(i, !Double.isNaN(afterFrameBarY) ? afterFrameBarY : Double.isNaN(lastMsgY) ? cur
            : lastMsgY + (lastMessage != null && lastMessage.fromIndex != i && lastMessage.toIndex != i
                && !lastMessage.self ? 8 : 0));
        if (lastMessage != null && lastMessage.self && lastMessage.fromIndex == i && !lastMessage.reversed
            && !lastMessage.barOpenedAfter && Double.isNaN(lastFrameEndY) && Double.isNaN(afterFrameBarY)
            && lastMessage.srcLevelAfter > stacks.get(i).size()) {
          // a bar closed right after a self message: the return line ends at the bar left by then
          lastMessage.srcLevelAfter = stacks.get(i).size();
        }
        popCall(i);
      }
      case DESTROY -> {
        // the cross sits on the shaft of the last message when the participant took part in it; otherwise it has a
        // row of its own, 17 below the cursor, and the next message is 18 lower (decision 1323)
        boolean took = lastMessage != null && !rowBreak && !Double.isNaN(lastMsgY)
            && (lastMessage.fromIndex == i || lastMessage.toIndex == i);
        if (took) {
          destroy(i, lastMsgY, cur + 8);
        } else {
          destroy(i, cur + 17, cur + 8);
          cur += 18;
          lastBottom = Math.max(lastBottom, cur);
        }
      }
      case CREATE -> createPendingIdx = i;
    }
  }

  private int lastIndex() {
    if (lastMessage == null) {
      return -1;
    }
    return lastMessage.toIndex >= 0 ? lastMessage.toIndex : lastMessage.fromIndex;
  }

  private Bar activate(int i, double y, String color) {
    Deque<Bar> s = stacks.get(i);
    Bar b = new Bar(i, s.size() + 1, y, color);
    s.push(b);
    return b;
  }

  private void deactivateTop(int i) {
    deactivateAt(i, Double.isNaN(lastMsgY) ? cur : cur + 0);
  }

  private Bar deactivateAt(int i, double y) {
    Deque<Bar> s = stacks.get(i);
    if (s.isEmpty()) {
      return null;
    }
    Bar b = s.pop();
    closeBar(b, y);
    doneBars.add(b);
    return b;
  }

  private static void closeBar(Bar b, double y) {
    b.y2 = y;
    if (b.y2 <= b.y1) {
      b.y2 = b.y1 + 13;
    }
  }

  /** Set by a frame, divider, delay or ref: a later destroy no longer sits on the last message. */
  private boolean rowBreak;

  /** Destroys the participant; returns the bars it closed. */
  private List<Bar> destroy(int i, double y, double end) {
    Placed.Head h = out.heads.get(i);
    List<Bar> closed = new ArrayList<>();
    if (h.destroyed) {
      return closed;
    }
    h.destroyed = true;
    h.destroyY = y;
    h.destroyEnd = end;
    Deque<Bar> s = stacks.get(i);
    while (!s.isEmpty()) {
      Bar b = s.pop();
      b.y2 = y;
      doneBars.add(b);
      closed.add(b);
    }
    return closed;
  }

  // ---- notes

  private boolean noteBarFollows;
  private int seqCounter;

  private void note(Item.Note it, Placed.Frame frame) {
    NoteSpec ns = new NoteSpec();
    ns.item = it;
    ns.sourceLine = it.source() == null ? 0 : it.source().line();
    ns.seq = ++seqCounter;
    List<Integer> ids = new ArrayList<>();
    for (String p : it.participants()) {
      int i = idx(p);
      if (i >= 0) {
        ids.add(i);
      }
    }
    if (it.position() == Item.NotePosition.ACROSS) {
      ns.i1 = 0;
      ns.i2 = n - 1;
    } else if (ids.isEmpty()) {
      if (lastMessage == null) {
        return;
      }
      int a = lastMessage.fromIndex;
      int b = lastMessage.toIndex;
      if (a < 0) {
        a = b;
      }
      if (b < 0) {
        b = a;
      }
      if (a < 0) {
        return;
      }
      ns.i1 = it.position() == Item.NotePosition.LEFT ? Math.min(a, b) : Math.max(a, b);
      ns.i2 = ns.i1;
    } else {
      ns.i1 = Collections2.min(ids);
      ns.i2 = Collections2.max(ids);
      ns.reversed = ids.size() > 1 && ids.get(0) > ids.get(ids.size() - 1);
    }
    if (n == 0) {
      return;
    }
    if (it.shortForm() && lastEndedFrame != null
        && (it.position() == Item.NotePosition.LEFT || it.position() == Item.NotePosition.RIGHT)) {
      ns.bound = lastEndedFrame;
      boundNotes.put(ns.bound, ns);
    }
    lastEndedFrame = null;
    // the oracle drops the white space before each line of a note and keeps it after (evidence: tab-indented notes in the corpus)
    String raw = dedent(it.text());
    // an empty line in a note is drawn as a text of one non-breaking space (SEQ-21/q); inside a table (rows on both
    // sides) it stays empty, and one after a last row is still a line of its own (corpus fhir-cow-ig ex4)
    String[] noteLines = Regex.split(raw, "\n", -1);
    for (int li = 0; li < noteLines.length; li++) {
      if (noteLines[li].isEmpty()) {
        boolean inTable = li > 0 && li + 1 < noteLines.length && noteLines[li - 1].stripLeading().startsWith("|")
            && noteLines[li + 1].stripLeading().startsWith("|");
        if (!inTable) {
          noteLines[li] = SeqText.NOTE_BLANK;
        }
      }
    }
    raw = String.join("\n", noteLines);
    FontSpec f = it.stereotype() == null ? noteFont : st.look("note", st.selector(it.stereotype()), 13, false).font();
    String styleAlignment = st.noteAlignment(it.stereotype());
    String textAlign = styleAlignment == null ? noteAlignment : styleAlignment;
    Align noteAlign = switch (textAlign) {
      case "center" -> Align.CENTER;
      case "right" -> Align.RIGHT;
      default -> Align.LEFT;
    };
    TextLayout lay = tx.block(raw, f, noteAlign, 0);
    ns.text = lay;
    ns.shadow = st.bool("noteshadowing", st.selector(it.stereotype()), false) ? 3 : 0;
    ns.tw = lay.width();
    double th = lay.height();
    double w;
    double h;
    ns.asNote = it.kind() == Item.NoteKind.RNOTE && !lay.bullets().isEmpty();
    switch (ns.asNote ? Item.NoteKind.NOTE : it.kind()) {
      case HNOTE -> {
        w = lay.width() + 24 + 0;
        h = th + 8;
      }
      case RNOTE -> {
        w = lay.width() + 8;
        h = th + 8;
      }
      default -> {
        // Padding N widens and lengthens a note by 2N and moves its text N right and down (decision 0130)
        double alignmentWidth = noteAlignment.equals("center") ? 9 : 0;
        ns.extraWidth = alignmentWidth + 2 * pad;
        ns.textInset = alignmentWidth + (noteAlignment.equals("right") ? 4 : 0) + pad;
        w = Math.ceil(lay.width() + 20) + ns.extraWidth;
        h = Math.floor(th + 10) + 2 * pad;
      }
    }
    ns.w = w;
    ns.h = h;
    // a short form rnote leaves 2 less than a note (gh-dicom-2: 23.311 high, the next row follows 2 sooner)
    double spacing = th + (it.kind() == Item.NoteKind.RNOTE && it.shortForm() && !ns.asNote ? 8 : 10
        + (it.kind() == Item.NoteKind.NOTE || ns.asNote ? 2 * pad : 0)) + ns.shadow;
    boolean sameRow = it.shortForm() && lastMessage != null && !Double.isNaN(lastMsgY) || it.sameRow();
    if (it.shortForm() && lastMessage != null && lastMessage.self) {
      ns.afterSelfLoop = 1;
      ns.selfMsg = lastMessage;
    }
    double yTop;
    if (ns.bound != null) {
      sameRow = false;
    }
    boolean rowNote = it.sameRow() && !it.shortForm() && !it.legacySlash() && rowOpen && lastMessage != null
        && !Double.isNaN(lastMsgY) && Double.isNaN(lastNoteTop);
    if (ns.bound != null) {
      // beside the frame, 5 below its top, and nothing below it moves (spec 21.6)
      yTop = ns.bound.y1 + 5;
    } else if (rowNote) {
      // an '&' note joins the row of the message before it and is centred on its shaft (decision 1323)
      rowNotes.add(ns);
      ns.sameRow = true;
      relayoutRow();
      yTop = ns.y;
    } else if (sameRow && lastMessage != null) {
      yTop = lastMsgY - 16.311 - (lastMessage.labelHeight > 15.311 ? lastMessage.labelHeight - 15.311 : 0);
      ns.sameRow = true;
      if (it.sameRow() && !it.shortForm() && !Double.isNaN(lastNoteTop)) {
        yTop = lastNoteTop;
      }
      // a note taller than the message row pushes the next item down (evidence: SEQ notes with tree items)
      cur = Math.max(cur, yTop + spacing - 3);
    } else if (it.sameRow() && !Double.isNaN(lastNoteTop)) {
      yTop = lastNoteTop;
      cur = yTop + spacing - 3;
      ns.sameRow = true;
    } else {
      yTop = cur + 13;
      cur = yTop + spacing - 3;
    }
    if (ns.bound == null) {
      lastNoteTop = yTop;
    }
    ns.y = yTop;
    if (!rowNote && ns.bound == null) {
      boolean opens = !sameRow && !it.sameRow() && !it.shortForm() && lastMessage != null;
      rowOpen = opens;
      if (opens) {
        // a plain note may be joined by a following '&' message (decision 1323)
        rowMsgs.clear();
        rowNotes.clear();
        ns.rowFirst = true;
        rowNotes.add(ns);
        rowCur0 = yTop - 13;
      }
    }
    ns.frame = frame;
    ns.leftMin = frame == null ? 15 : 34 + 19 * frame.level;
    if (frame == null && it.position() == Item.NotePosition.LEFT && ns.i1 > 0) {
      // a note left of the lane after a box starts 25 right of the box's last head (corpus RIVO-Noord zorgviewer-ig)
      ns.boxRel = parts.get(ns.i1).boxIndex() < 0 && parts.get(ns.i1 - 1).boxIndex() >= 0;
    }
    if (frame == null && it.position() == Item.NotePosition.OVER) {
      int cb = parts.get(ns.i1).boxIndex();
      if (ns.i1 == 0 && cb >= 0 && ns.i1 == ns.i2) {
        ns.leftMin = 25; // a box at the left edge: the note starts at 25 (spec 19.5)
      } else if (ns.i1 > 0) {
        int pb = parts.get(ns.i1 - 1).boxIndex();
        ns.boxRel = cb >= 0 && cb != pb || cb < 0 && pb >= 0 && ns.i1 == ns.i2;
      }
    }
    ns.h = h;
    // level of activation to the right edge of bar
    if (it.position() == Item.NotePosition.RIGHT || it.position() == Item.NotePosition.LEFT) {
      ns.level = stacks.get(ns.i1).size();
      if (noteBarFollows && it.position() == Item.NotePosition.RIGHT) {
        ns.level++;
      }
    }
    noteSpecs.add(ns);
    if (frame != null) {
      frame.contents.add(ns);
      noteFrameIndices(frame, ns.i1, ns.i2);
    }
    // horizontal constraints
    double wExact = noteFootprint(ns);
    switch (it.position()) {
      case LEFT -> ns.leftNeed = ns.bound != null ? 0 : ns.leftMin + wExact + 6;
      case OVER -> {
        if (ns.i1 == ns.i2) {
          // a note over one participant that does not fit moves every lifeline right (decision 1323)
          ns.leftNeed = ns.leftMin + textNeed(ns) / 2;
        }
      }
      default -> {
      }
    }
    lastBottom = Math.max(lastBottom, yTop + spacing);
    if (ns.bound != null) {
      boundNoteBottom = Math.max(boundNoteBottom, yTop + ns.h + ns.shadow);
    }
  }

  private double lastNoteTop = Double.NaN;
  /**
   * The lowest bottom of a note bound to a frame (it moves nothing below it). One taller than what follows its frame
   * keeps the lifelines running 10 past its drawn bottom (spec 23.20).
   */
  private double boundNoteBottom = Double.NEGATIVE_INFINITY;
  /** How far the whole diagram moved right so that a bound {@code note left:} fits ({@link #boundNoteShift}). */
  private double boundShift;

  /**
   * A `note left:` after a closing `end` ends 6 left of its frame and may not start left of 18: the whole diagram moves
   * right until it does not (spec 21.6). The frames are measured on the lanes as they stand with {@code shift} applied.
   */
  private double boundNoteShift(double[] x, double shift) {
    boolean any = false;
    for (NoteSpec ns : noteSpecs) {
      any |= ns.bound != null && ns.item.position() == Item.NotePosition.LEFT;
    }
    if (!any) {
      return 0;
    }
    for (int i = 0; i < n; i++) {
      Placed.Head h = out.heads.get(i);
      h.x = x[i] + shift;
      h.left = h.x - h.width / 2;
    }
    measureFrameMessages();
    measureFrames();
    double extra = 0;
    for (NoteSpec ns : noteSpecs) {
      if (ns.bound != null && ns.item.position() == Item.NotePosition.LEFT) {
        double w = noteFootprint(ns);
        extra = Math.max(extra, 18 + 19 * ns.bound.level + w + 6 - ns.bound.x1);
      }
    }
    return extra;
  }

  /**
   * How far right of the margin a note must start inside frames: the frame itself starts at x >= 13 and the note
   * sits 22.08 further in, 19 more per enclosing frame (measured on one corpus file, see spec section 6.2).
   */
  private static double frameNoteInset(Placed.Frame f) {
    double inset = 0;
    boolean first = true;
    for (Placed.Frame c = f; c != null; c = c.parent) {
      inset += first ? 20.08 : 19;
      first = false;
    }
    return inset;
  }

  /** Block lines joined with the leading blanks of each line dropped (the reference output trims them). */
  private static String joinStripped(List<String> lines) {
    List<String> out2 = new ArrayList<>();
    for (String l : lines) {
      out2.add(l.stripLeading());
    }
    return String.join("\n", out2);
  }

  // ---- groups

  /** Where the secondary label of a frame starts below the frame top. */
  private static final double GROUP_LABEL_TOP = 2.31;

  private void group(Item.Group g, Placed.Frame parent, int depth) {
    Placed.Frame f = new Placed.Frame();
    f.item = g;
    f.parent = parent;
    f.level = depth;
    f.sourceLine = g.source() == null ? 0 : g.source().line();
    f.seq = ++seqCounter;
    out.frames.add(f);
    if (parent != null) {
      parent.children.add(f);
      parent.contents.add(f);
    }
    double top = cur + 12;
    f.y1 = top;
    frameOpenedSinceMessage = true;
    rowBreak = true;
    rowOpen = false; // a frame, divider, delay or reference ends the row an '&' could join
    String tabText = g.tabText() == null ? g.kind().name().toLowerCase(Locale.ROOT) : g.tabText();
    if (tabText.isBlank()) {
      f.degenerate = true;
    }
    FontSpec tf = groupFont.withBold(true);
    TextLayout tab = tx.label(tabText, tf, Align.LEFT, 0);
    f.tabText = new Placed.Block(tab, 0, 0);
    double spaceW = g.kind() == Item.GroupKind.GROUP && g.label() != null && !g.label().isBlank() && !f.degenerate
        ? tx.width(" ", tf) : 0;
    f.tabWidth = (f.degenerate ? 45 : 45 + tab.width() + spaceW) + 2 * pad;
    double lh = tx.lineHeight(tf);
    // a name of several lines makes the tab as many lines tall (decision 1323)
    f.tabHeight = Math.max(lh, tab.height()) + 2 + 2 * pad; // Padding grows the tab 2N both ways (decision 0100)
    if (g.label() != null && !g.label().isBlank()) {
      f.label = new Placed.Block(bracketLabel(g.label(), g.kind() == Item.GroupKind.GROUP), 0, 0);
    }
    double headBottom = f.tabHeight - 2 * pad; // the taller tab is only drawn: it does not push the rows
    if (f.label != null) {
      if (g.kind() == Item.GroupKind.GROUP) {
        f.labelPadding = 2 * pad;
      }
      // the secondary label hangs 2.31 below the frame top and pushes the rows when it is taller than the tab: a
      // 14 px label by 1.098 (ELGA, decision 0100), a second 11 px line by 10.91 (decision 1323)
      double labelH = f.label.layout().height();
      if (labelH > 1.5 * tx.lineHeight(groupSmallFont)) {
        if (groupSmallFont.size() > 14) {
          // at 18 and 24 px each further label line adds the line height to a one-line header (spec sequence 19.9)
          double lhs = tx.lineHeight(groupSmallFont);
          headBottom += lhs - 15.311 + (Math.round(labelH / lhs) - 1) * lhs;
        } else {
          headBottom = Math.max(headBottom, GROUP_LABEL_TOP + labelH);
        }
      } else if (groupSmallFont.size() >= 14) {
        // a one-line label taller than the default's 15.311 lengthens the header by the difference (14 px: 1.098, the
        // line height 16.409; 18 and 24 px by the same rule; spec sequence 19.9)
        headBottom += tx.lineHeight(groupSmallFont) - 15.311;
      }
    }
    if (f.labelPadding > 0) {
      headBottom = Math.max(headBottom, GROUP_LABEL_TOP + f.label.layout().height() + f.labelPadding);
    }
    cur = top + headBottom + 2;
    boolean first = true;
    for (Item.Branch br : g.branches()) {
      if (!first) {
        f.elseSeq.add(++seqCounter);
        double elseY = cur + 9;
        f.elseLines.add(new double[] {elseY});
        String cond = br.condition();
        if (cond != null && !cond.isBlank()) {
          TextLayout cl = tx.label("[" + cond + "]", groupSmallFont, Align.LEFT, 0);
          f.elseTexts.add(new Placed.Block(cl, 0, elseY));
          cur = elseY - 3 + cl.height();
        } else {
          f.elseTexts.add(null);
          cur = elseY - 3;
        }
      }
      boolean first0 = f.elseLines.isEmpty() && f.elseTexts.isEmpty();
      first = false;
      if (!br.items().isEmpty() || first0 || (pad > 0 && !f.elseLines.isEmpty())) {
        // the first branch always moves down 2N, even an empty one (decision 0100); an empty last 'else' too
        cur += 2 * pad;
      }
      rowOpen = false; // an '&' at the start of a branch does not join the message before the branch
      walk(br.items(), f, depth + 1);
    }
    f.y2 = cur + 8;
    lastFrameEndY = f.y2;
    lastEndedFrame = f;
    rowBreak = true;
    rowOpen = false; // a frame, divider, delay or reference ends the row an '&' could join
    cur = f.y2 + 6;
    lastBottom = Math.max(lastBottom, f.y2);
    f.laneFree = parent != null && f.elseLines.isEmpty()
        && f.contents.stream().allMatch(Placed.Delay.class::isInstance);
    if (f.minIndex == Integer.MAX_VALUE) {
      f.minIndex = 0;
      f.maxIndex = Math.max(0, n - 1);
    }
    if (parent != null && !f.laneFree) {
      for (Placed.Frame x = parent; x != null; x = x.parent) {
        x.minIndex = Math.min(x.minIndex, f.minIndex);
        x.maxIndex = Math.max(x.maxIndex, f.maxIndex);
      }
    }
    out.order.add(f);
  }

  /** The secondary label "[text]"; when the text is a link the oracle draws the link text only, after a bracket gap. */
  /** The secondary label is wrapped in square brackets as source text, so link syntax inside it still applies. */
  private TextLayout bracketLabel(String label, boolean group) {
    // the parser keeps a group's link-style label (double brackets) as written, so it is drawn as it stands
    boolean asWritten = group && label.startsWith("[[") && label.endsWith("]]");
    String wrapped = asWritten ? label : "[" + label + "]";
    if (wrapped.startsWith("[[[")) {
      // a bracket in front of link syntax is plain text, the link starts after it
      List<org.hl7.fhir.uml.text.Run> runs = new ArrayList<>();
      runs.add(new org.hl7.fhir.uml.text.Run("[", org.hl7.fhir.uml.text.TextStyle.PLAIN));
      runs.addAll(org.hl7.fhir.uml.text.CreoleParser.parseInline(wrapped.substring(1)));
      org.hl7.fhir.uml.text.RichText rt = new org.hl7.fhir.uml.text.RichText(
          List.of(new org.hl7.fhir.uml.text.RichText.Line(runs, Align.LEFT)));
      return org.hl7.fhir.uml.text.TextBlockLayout.layout(rt, tx.measurer(),
          org.hl7.fhir.uml.text.LayoutOptions.of(groupSmallFont, Align.LEFT));
    }
    return tx.label(wrapped, groupSmallFont, Align.LEFT, 0);
  }

  private void collectTerms(Placed.Frame f, int extra, boolean insideLeftBoundFrame) {
    NoteSpec bound = boundNotes.get(f);
    insideLeftBoundFrame |= bound != null && bound.item.position() == Item.NotePosition.LEFT;
    int direct = Integer.MAX_VALUE;
    boolean directBar = false;
    for (Object o : f.contents) {
      if (o instanceof Placed.Message m) {
        for (int i : new int[] {m.fromIndex, m.toIndex}) {
          if (i >= 0 && i <= direct) {
            if (i < direct) {
              directBar = false;
            }
            direct = i;
            int lv = i == m.fromIndex ? Math.max(m.srcLevel, m.srcLevelAfter) : m.dstLevel;
            directBar |= lv > 0;
          }
        }
      } else if (o instanceof NoteSpec ns) {
        direct = Math.min(direct, ns.i1);
        if (multiLane(ns) && !ns.reversed) {
          // the heads item of a note over several lanes keeps the frame 16 left of the first head (spec 19.3)
          minX[ns.i1] = Math.max(minX[ns.i1], 13 + 16 + extra + out.heads.get(ns.i1).width / 2);
        }
      } else if (o instanceof Placed.Ref r) {
        direct = Math.min(direct, r.index1);
      } else if (o instanceof LifeRef lr) {
        direct = Math.min(direct, lr.index());
      }
    }
    if (direct != Integer.MAX_VALUE && directBar && !barStartsInside(f, direct)) {
      directBar = false; // a bar opened before the frame does not widen it (decision 0100)
    }
    if (direct != Integer.MAX_VALUE) {
      // a frame that reaches a divider is anchored at the first lane instead (decision 1344, solveAndPlace)
      if (!insideLeftBoundFrame && dividerReach(f) < 0) {
        minX[direct] = Math.max(minX[direct], 13 + 16 + extra + (directBar ? 5 : 0));
      }
    }
    if (f.contents.isEmpty() && n > 0) {
      // a frame with nothing in it still takes room: its left edge is 13, and 19 more for each frame around it, and the
      // first lane's head starts there (spec 21.5)
      minX[0] = Math.max(minX[0], 13 + extra + out.heads.get(0).width / 2);
    }
    for (Placed.Frame c : f.children) {
      collectTerms(c, extra + 19, insideLeftBoundFrame);
    }
  }

  // ---- refs, dividers, delays

  private void ref(Item.Ref r, Placed.Frame frame) {
    if (n == 0) {
      return;
    }
    rowBreak = true;
    rowOpen = false; // a frame, divider, delay or reference ends the row an '&' could join
    Placed.Ref pr = new Placed.Ref();
    pr.item = r;
    pr.sourceLine = r.source() == null ? 0 : r.source().line();
    pr.seq = ++seqCounter;
    int lo = n;
    int hi = -1;
    for (String p : r.participants()) {
      int i = idx(p);
      if (i >= 0) {
        lo = Math.min(lo, i);
        hi = Math.max(hi, i);
      }
    }
    if (hi < 0) {
      lo = 0;
      hi = 0;
    }
    pr.index1 = lo;
    pr.index2 = hi;
    TextLayout lay = tx.block(joinStripped(r.text()), refFont, Align.CENTER, 0);
    pr.text = new Placed.Block(lay, 0, 0);
    pr.textWidth = lay.width();
    double h = tx.lineHeight(st.refTagFont(st.plain())) + lay.height() + 10;
    pr.y1 = cur + 8;
    pr.y2 = pr.y1 + h;
    cur = pr.y2 - 3;
    afterFrameBarY = pr.y2 + 5;
    lastBottom = Math.max(lastBottom, pr.y2);
    out.refs.add(pr);
    if (frame != null) {
      frame.contents.add(pr);
      noteFrameIndices(frame, lo, hi);
    }
    double w = Math.max(63.92, pr.textWidth + 8);
    pr.minWidth = w;
    if (hi > lo) {
      // the frame runs from 2 inside the left head to 2 inside the right head (decision 0070)
      constraints.add(new Constraint(lo, hi, w - out.heads.get(lo).width / 2 - out.heads.get(hi).width / 2 + 4));
    }
    minX[lo] = Math.max(minX[lo], 12 + 9.83);
    out.order.add(pr);
  }

  private void divider(Item.Divider dv, Placed.Frame frame) {
    rowBreak = true;
    rowOpen = false; // a frame, divider, delay or reference ends the row an '&' could join
    frameOpenedSinceMessage = true; // an 'activate' after a divider does not open on the message above it (corpus x)
    Placed.Divider pd = new Placed.Divider();
    pd.item = dv;
    pd.sourceLine = dv.source() == null ? 0 : dv.source().line();
    pd.seq = ++seqCounter;
    String t = dv.text() == null ? "" : dv.text();
    double boxTop = cur + 18;
    pd.y = boxTop;
    if (!t.isBlank()) {
      // "=== text ===" leaves "= text =", which Creole reads as a heading (SEQ-24/h)
      boolean heading = t.length() > 1 && t.charAt(0) == '=' && t.charAt(1) != '=';
      TextLayout lay = heading ? tx.block(t, dividerFont, Align.CENTER, 0) : tx.label(t, dividerFont, Align.LEFT, 0);
      pd.text = new Placed.Block(lay, 0, 0);
      pd.boxWidth = lay.width() + 14 + (!heading && dv.trailingSpace() ? 4.285 : 0); // a heading box is 4.29 narrower (SEQ-24/h)
      pd.boxHeight = lay.height() + 8;
      cur = boxTop + pd.boxHeight + 2;
    } else {
      // no text: a box of 8 (the padding alone), lines at M + 21 and the next message at M + 57.31 (SEQ-24/d)
      pd.boxHeight = 8;
      cur = boxTop + 8 + 2;
    }
    lastBottom = Math.max(lastBottom, cur);
    out.dividers.add(pd);
    DividerSpec ds = new DividerSpec();
    ds.div = pd;
    ds.frame = frame;
    dividerSpecs.add(ds);
    if (frame != null) {
      frame.contents.add(pd);
    }
    out.order.add(pd);
  }

  /** Messages by anchor name (a message written as {@code {a} A -> B}). */
  private final java.util.Map<String, Placed.Message> anchored = new java.util.HashMap<>();

  /** An anchor arrow between two anchored messages; drawn once the participants have their x (SEQ-40/d, m, r). */
  private void anchorSpan(Item.AnchorArrow aa) {
    Placed.Message from = anchored.get(aa.fromAnchor());
    Placed.Message to = anchored.get(aa.toAnchor());
    if (from == null || to == null) {
      return;
    }
    Placed.AnchorSpan sp = new Placed.AnchorSpan();
    sp.from = from;
    sp.to = to;
    sp.sourceLine = aa.source() == null ? 0 : aa.source().line();
    if (aa.label() != null) {
      sp.text = new Placed.Block(tx.label(aa.label(), msgFont, Align.LEFT, 0), 0, 0);
    }
    out.anchorSpans.add(sp);
  }

  private void delay(Item.Delay dl, Placed.Frame frame) {
    rowBreak = true;
    rowOpen = false; // a frame, divider, delay or reference ends the row an '&' could join
    frameOpenedSinceMessage = true;
    Placed.Delay pd = new Placed.Delay();
    pd.item = dl;
    pd.sourceLine = dl.source() == null ? 0 : dl.source().line();
    pd.seq = ++seqCounter;
    double band = 28;
    if (dl.text() != null && !dl.text().isBlank()) {
      TextLayout lay = tx.label(dl.text(), delayFont, Align.CENTER, 0);
      pd.text = new Placed.Block(lay, 0, 0);
      pd.textWidth = lay.width();
      band = 28 + lay.height() - 0.01;
    }
    band += 2 * pad;
    pd.y1 = cur + 8;
    pd.y2 = pd.y1 + band;
    cur = cur + band;
    lastBottom = Math.max(lastBottom, pd.y2);
    out.delays.add(pd);
    if (frame != null) {
      frame.contents.add(pd);
    }
    out.order.add(pd);
  }

  // ---------------------------------------------------------------------------------------------- horizontal

  private void solveAndPlace() {
    double[] gap = new double[Math.max(0, n - 1)];
    for (int i = 0; i + 1 < n; i++) {
      gap[i] = out.heads.get(i).width / 2 + out.heads.get(i + 1).width / 2 + 10;
      if (shiftX > 0) {
        // a theme that indents the diagram gives each plain participant head a margin of that size on both sides, a
        // stick figure none (plain: the lifelines of two participants are 20 farther apart, THM-12-plain-actor-heads);
        // the other shapes were not probed and keep the spacing they had
        gap[i] += (out.heads.get(i).kind == ParticipantKind.PARTICIPANT ? shiftX : 0)
            + (out.heads.get(i + 1).kind == ParticipantKind.PARTICIPANT ? shiftX : 0);
      }
    }
    dividerDepth = -1;
    for (Placed.Frame f : out.frames) {
      if (f.parent == null) {
        dividerDepth = Math.max(dividerDepth, dividerReach(f));
        collectTerms(f, 0, false);
      }
    }
    if (n > 0 && dividerDepth >= 0 && parts.get(0).boxIndex() < 0) {
      // the outermost divider frame is at x = 13 and 16 left of the first head, 19 more per nesting level between it and
      // the frame that holds the divider (spec sequence 20.1)
      minX[0] = Math.max(minX[0], 13 + 16 + 19 * dividerDepth + out.heads.get(0).width / 2);
    }
    boxPadding(gap);
    List<Constraint> cs = new ArrayList<>(constraints);
    addBoxNoteConstraints(gap, cs);
    // a note right of the right-most participant a frame touches keeps the next lifeline outside the frame, which
    // ends 21 beyond the note (corpus davinci-epdx; decision 0070)
    for (NoteSpec ns : noteSpecs) {
      checkBudget();
      if (ns.bound == null && ns.item.position() == Item.NotePosition.RIGHT && ns.i1 + 1 < n && ns.frame != null
          && ns.frame.maxIndex <= ns.i1) {
        double start = ns.level > 0 ? 5 * ns.level + 5 : 5;
        // each enclosing frame ends 25 further right and keeps the next lifeline outside it (spec 19.3 rule 4)
        int outerEnds = outerEnds(ns.frame, ns.i1);
        double tail = 30.5 + 25 * outerEnds;
        if (ns.afterSelfLoop == 1) {
          tail = 23.5 + 25 * outerEnds; // a note after a self message clears the next lifeline by 7 less (corpus authorization-consent)
          start = 55;
          if (ns.selfMsg != null && ns.selfMsg.labelWidth > 0) {
            start = Math.max(start, 7 + 5 * ns.selfMsg.srcLevel + ns.selfMsg.labelWidth + 12);
          }
        }
        gap[ns.i1] = Math.max(gap[ns.i1], start + ns.w + ns.shadow + tail);
      }
    }
    // a note left of the first participant of a box lies inside the box, which starts 6 after the previous head: the
    // note starts 15 after it (corpus medcomdk ehmiTransitionsModel k3)
    for (NoteSpec ns : noteSpecs) {
      if (ns.item.position() == Item.NotePosition.LEFT && ns.i1 >= 1 && parts.get(ns.i1).boxIndex() >= 0
          && parts.get(ns.i1 - 1).boxIndex() != parts.get(ns.i1).boxIndex()) {
        double wExact = noteFootprint(ns);
        // when the lane before is inside a box of its own, this box starts 12 after that one (16 after its head) instead
        // of 6 after a plain head: the note starts 10 further right (corpus RIVO-Noord NutsXzorgviewer, decision 1344)
        double prevBox = parts.get(ns.i1 - 1).boxIndex() >= 0
            && !boxHolds(parts.get(ns.i1 - 1).boxIndex(), parts.get(ns.i1).boxIndex()) ? 10 : 0;
        gap[ns.i1 - 1] = Math.max(gap[ns.i1 - 1], out.heads.get(ns.i1 - 1).width / 2 + 15 + 6 + prevBox + wExact);
      }
    }
    // a note right of a lane inside a box widens the box to 9.75 past the note, and the lane after the box clears the
    // box by 16 (SEQ-27-box-lane-extent e, k; decision 1335)
    for (NoteSpec ns : noteSpecs) {
      checkBudget();
      int bi = parts.get(ns.i1).boxIndex();
      if (rightBoxNote(ns) && bi >= 0) {
        int last = lastOfBox(bi);
        // only a note beside the last member counts (a note right of the first of two members leaves the box alone,
        // corpus davinci-epdx burdenReduction)
        if (last == ns.i1 && last + 1 < n) {
          double start = ns.level > 0 ? 5 * ns.level + 5 : 5;
          // a box that starts at the next lane keeps its title surplus on that side of the head (decision 1344)
          double nextExtra = extraAtFirst()[last + 1];
          cs.add(new Constraint(ns.i1, last + 1,
              start + ns.w + ns.shadow + BOX_NOTE_RIGHT + 16 + out.heads.get(last + 1).width / 2 + 2 * boxPad + nextExtra / 2));
        }
      }
    }
    // a self message that ends a frame's right side: the next lifeline clears the frame (label end + 16) by 9
    for (Placed.Message m : allMessages) {
      if (m.self && !m.reversed && !m.hidden && m.frame != null && m.label != null && m.fromIndex + 1 < n
          && m.frame.maxIndex == m.fromIndex && !noteFollows(m)) {
        double x0off = m.srcLevel > 0 ? 5 * m.srcLevel : 0;
        // each enclosing frame that also ends at this participant ends 25 further right (decision 0100)
        int outer = 0;
        for (Placed.Frame a = m.frame.parent; a != null && a.maxIndex == m.fromIndex; a = a.parent) {
          outer++;
        }
        cs.add(new Constraint(m.fromIndex, m.fromIndex + 1, x0off + 7 + m.labelWidth + 25 + 25 * outer));
      }
    }
    // a reversed self message that is the left-most thing in its frame: the frame starts 16 left of the label and
    // 9 right of the previous lifeline (corpus comm-rest-request)
    for (Placed.Message m : allMessages) {
      if (m.self && m.reversed && !m.hidden && m.frame != null && m.label != null && m.fromIndex > 0
          && m.frame.minIndex == m.fromIndex) {
        cs.add(new Constraint(m.fromIndex - 1, m.fromIndex, m.labelWidth + 32 + 5 * m.srcLevel));
      }
    }
    // a frame wider than its lifelines (a long tab label or else text) keeps the next lifeline 9 outside its right
    // edge; each enclosing frame ending at the same lifeline adds 25 (corpus uzinfocom referral-sequence)
    for (Placed.Frame f : out.frames) {
      if (f.maxIndex < 0 || f.maxIndex + 1 >= n || f.minIndex == Integer.MAX_VALUE || f.degenerate || f.laneFree || singleLaneNote(f) != null) {
        continue;
      }
      double w = frameHeaderWidth(f);
      int k = 0;
      for (Placed.Frame a = f.parent; a != null && a.maxIndex == f.maxIndex; a = a.parent) {
        k++;
      }
      cs.add(new Constraint(f.minIndex, f.maxIndex + 1, w + frameLeftOffset(f) + 25 * k + 9));
    }
    // Keep each span tied to its own start lane. Distributing it over adjacent gaps would make a later
    // increase inside the span move its end even when the full span is already wide enough (spec 23.2).
    List<List<Constraint>> endingAt = new ArrayList<>(n);
    for (int i = 0; i < n; i++) {
      endingAt.add(new ArrayList<>());
    }
    for (Constraint c : cs) {
      if (c.lo >= 0 && c.lo < c.hi && c.hi < n) {
        endingAt.get(c.hi).add(c);
      }
    }
    // the bounds above count from the left edge of the indented diagram; a stick figure has no margin there, so a
    // note or frame at its lane may come 10 nearer the edge (plain, THM-12-plain-actor-heads note-over-actor)
    for (int i = 0; i < n; i++) {
      if (out.heads.get(i).flat) {
        minX[i] -= shiftX;
      }
    }
    applyParallelBounds(gap, endingAt);
    double[] x = solveLaneBounds(gap, endingAt, minX, Set.of());
    resolveNoteShift(x, gap, endingAt);
    placeEverything();
  }

  /**
   * Fix the bounds from overlapping parallel messages before solving the final layout (spec 24.2).
   * The planning pass for a multi-page diagram has already incorporated them into its shared page floor.
   */
  private void applyParallelBounds(double[] gap, List<List<Constraint>> endingAt) {
    if (floorX != null || parallelRows.isEmpty()) {
      return;
    }
    double[] bounds = new double[n];
    Map<Integer, Double> chainBounds = new HashMap<>();
    for (List<Placed.Message> row : parallelRows) {
      checkBudget();
      Placed.Message nearest = nearestReverseSource(row);
      if (nearest != null) {
        double[] base = solveLaneBounds(gap, endingAt, minX.clone(), Set.copyOf(row));
        int target = nearest.toIndex;
        double bound = parallelReference(row, base, nearest.fromIndex);
        double preceding = parallelRequirement(nearest);
        Double earlier = chainBounds.get(target);
        if (earlier != null) {
          bound = Math.max(bound, earlier + preceding);
        }
        for (int i = 1; i < row.size() - 1; i++) {
          preceding += parallelRequirement(row.get(i));
          bound += preceding;
        }
        chainBounds.put(target, bound);
        bounds[target] = Math.max(bounds[target], bound);
        continue;
      }
      if (row.size() != 2) {
        continue;
      }
      Placed.Message first = row.get(0);
      Placed.Message second = row.get(1);
      if (!betweenLanes(first) || !betweenLanes(second) || first.fromIndex == second.fromIndex
          || Math.max(leftLane(first), leftLane(second)) >= Math.min(rightLane(first), rightLane(second))) {
        continue;
      }
      double[] base = solveLaneBounds(gap, endingAt, minX.clone(), Set.copyOf(row));
      Placed.Message outer = rightLane(first) - leftLane(first) >= rightLane(second) - leftLane(second) ? first : second;
      Placed.Message inner = outer == first ? second : first;
      boolean pointsRight = outer.fromIndex < outer.toIndex;
      int lane = leftLane(pointsRight ? inner : outer);
      int reference = rightLane(pointsRight ? outer : inner);
      bounds[lane] = Math.max(bounds[lane], parallelReference(row, base, reference));
    }
    for (int i = 0; i < n; i++) {
      minX[i] = Math.max(minX[i], bounds[i]);
    }
  }

  /** For two reversed messages the source order is immaterial. Longer chains are specified nearest first. */
  private static Placed.Message nearestReverseSource(List<Placed.Message> row) {
    Placed.Message first = row.get(0);
    int target = first.toIndex;
    int previous = target;
    for (Placed.Message m : row) {
      if (!betweenLanes(m) || m.toIndex != target || m.fromIndex <= target
          || (row.size() > 2 && m.fromIndex <= previous)) {
        return null;
      }
      previous = m.fromIndex;
    }
    if (row.size() == 2) {
      Placed.Message second = row.get(1);
      if (first.fromIndex == second.fromIndex) {
        return null;
      }
      return first.fromIndex < second.fromIndex ? first : second;
    }
    return first;
  }

  private static boolean betweenLanes(Placed.Message m) {
    return m.fromIndex >= 0 && m.toIndex >= 0 && !m.self && !m.hidden;
  }

  private static int leftLane(Placed.Message m) {
    return Math.min(m.fromIndex, m.toIndex);
  }

  private static int rightLane(Placed.Message m) {
    return Math.max(m.fromIndex, m.toIndex);
  }

  /** The other rows set the natural lanes; this row contributes its own width only at the reference lane. */
  private double parallelReference(List<Placed.Message> row, double[] base, int reference) {
    double x = base[reference];
    for (Placed.Message m : row) {
      if (rightLane(m) == reference) {
        x = Math.max(x, base[leftLane(m)] + parallelRequirement(m));
      }
    }
    return x;
  }

  private double parallelRequirement(Placed.Message m) {
    return m.labelWidth + 24 + (m.labelWidth > 0 ? 2 * pad : 0);
  }

  private double[] solveLaneBounds(double[] gap, List<List<Constraint>> endingAt, double[] minimums,
      Set<Placed.Message> excluded) {
    double[] x = new double[n];
    for (int round = 0; round < 6; round++) {
      checkBudget();
      for (int i = 0; i < n; i++) {
        double base = i == 0 ? MARGIN + out.heads.get(0).width / 2 - (out.heads.get(0).flat ? shiftX : 0)
            : x[i - 1] + gap[i - 1];
        double fl = 0;
        if (floorX != null && i < floorX.length) {
          fl = i == 0 ? floorX[0] : x[i - 1] + floorX[i];
        }
        x[i] = Math.max(Math.max(base, minimums[i]), fl);
        for (Constraint c : endingAt.get(i)) {
          if (c.message == null || !excluded.contains(c.message)) {
            x[i] = Math.max(x[i], x[c.lo] + c.dist);
          }
        }
        // a 'note left:' written without 'of' never pushes a lane right of an earlier one: it moves the whole diagram
        // (the leftNeed shift below; spec 21.6)
      }
      boolean changed = false;
      // a note beside or over one lane in a frame, not at the first lane: the frame, 21 left of the note, keeps 9 + 25
      // per level clear of the lane before (spec 19.3 rule 4)
      for (NoteSpec ns : noteSpecs) {
        if (framedLeftOf(ns)) {
          int prev = ns.frame.minIndex - 1;
          double bound = x[prev] + 30 + 25 * outerStarts(ns.frame, ns.frame.minIndex);
          double deficit = bound - (x[ns.i1] - 6 - (textNeed(ns) - 1));
          if (deficit > 0.0005) {
            minimums[ns.i1] = Math.max(minimums[ns.i1], x[ns.i1] + deficit);
            changed = true;
          }
          continue;
        }
        if (ns.bound == null && ns.frame != null && ns.i1 > 0 && ns.i1 == ns.i2 && ns.frame.minIndex == ns.i1
            && (ns.item.position() == Item.NotePosition.LEFT || ns.item.position() == Item.NotePosition.OVER)) {
          double wExact = noteFootprint(ns);
          double left = ns.item.position() == Item.NotePosition.LEFT ? x[ns.i1] - 6 - wExact : x[ns.i1] - wExact / 2 - 0.5;
          double bound = x[ns.i1 - 1] + 9 + 25 * outerStarts(ns.frame, ns.i1);
          int prevBox = boxBefore(ns.frame.minIndex);
          if (prevBox >= 0) {
            bound = Math.max(bound, x[ns.i1 - 1] + boxRightOffset(prevBox));
          }
          double deficit = bound - (left - 21);
          if (deficit > 0.0005) {
            minimums[ns.i1] = Math.max(minimums[ns.i1], x[ns.i1] + deficit);
            changed = true;
          }
        }
      }
      // a note over lanes beside a box (spec 19.5): relative to the head before it, and the lane after the box clears it
      for (NoteSpec ns : noteSpecs) {
        if (ns.item.position() == Item.NotePosition.LEFT && ns.boxRel) {
          double left = x[ns.i1] - 6 - (noteFootprint(ns));
          double deficit = x[ns.i1 - 1] + out.heads.get(ns.i1 - 1).width / 2 + 25.0 - left;
          if (deficit > 0.0005) {
            minimums[ns.i1] = Math.max(minimums[ns.i1], x[ns.i1] + deficit);
            changed = true;
          }
          continue;
        }
        if (ns.item.position() != Item.NotePosition.OVER) {
          continue;
        }
        boolean multi = multiLane(ns);
        double left = multi ? x[ns.i1] / 2 + x[ns.i2] / 2 - multiWidth(ns, x[ns.i1], x[ns.i2]) / 2
            : x[ns.i1] - (noteFootprint(ns)) / 2 - 0.5;
        double right = left + (multi ? Math.max(multiWidth(ns, x[ns.i1], x[ns.i2]), 0) : ns.w + ns.shadow);
        if (ns.boxRel && !startsBox(ns)) {
          int cb = parts.get(ns.i1).boxIndex();
          int pb = parts.get(ns.i1 - 1).boxIndex();
          double gapLeft = cb < 0 ? 24.0 : pb < 0 ? (multi ? 20.0 : 15.0) : 26.1;
          double deficit = x[ns.i1 - 1] + out.heads.get(ns.i1 - 1).width / 2 + gapLeft - left;
          if (deficit > 0.0005) {
            minimums[ns.i1] = Math.max(minimums[ns.i1], x[ns.i1] + deficit);
            changed = true;
          }
        }
        int bl = parts.get(ns.i2).boxIndex();
        if (bl >= 0 && ns.i2 + 1 < n && parts.get(ns.i2 + 1).boxIndex() != bl
            && !(multi && !ns.reversed && startsBox(ns))) {
          // the note over the last member of a box: the next lane's head clears it by 9.75 plus the note's padding
          double pad2 = multi ? (headsDriven(ns, x[ns.i1], x[ns.i2]) ? 16 - 5 * (ns.i2 - ns.i1 - 1) : 21) : 16;
          double deficit = right + BOX_NOTE_RIGHT + pad2 + out.heads.get(ns.i2 + 1).width / 2 - x[ns.i2 + 1];
          if (deficit > 0.0005) {
            minimums[ns.i2 + 1] = Math.max(minimums[ns.i2 + 1], x[ns.i2 + 1] + deficit);
            changed = true;
          }
        }
      }
      // a note over one lane that is the rightmost thing of its frame: the lane after clears the frame, 21 right of the
      // note's text width plus 21, by 9 and 25 per enclosing frame that ends there (spec 19.3 rule 4)
      for (NoteSpec ns : noteSpecs) {
        if (ns.frame != null && ns.i1 == ns.i2 && ns.i1 + 1 < n && ns.frame.maxIndex == ns.i1
            && ns.item.position() == Item.NotePosition.OVER) {
          double right = x[ns.i1] + textNeed(ns) / 2 + 21;
          if (singleLaneNote(ns.frame) == ns) {
            double left = x[ns.i1] - textNeed(ns) / 2 - 21;
            right = Math.max(x[ns.i1] + textNeed(ns) / 2 + 21.5, left + frameHeaderWidth(ns.frame));
          }
          double deficit = right + 25 * outerEnds(ns.frame, ns.i1) + 9 - x[ns.i1 + 1];
          if (deficit > 0.0005) {
            minimums[ns.i1 + 1] = Math.max(minimums[ns.i1 + 1], x[ns.i1 + 1] + deficit);
            changed = true;
          }
        }
      }
      // a note over several lanes in a frame, not at the first lane: the frame keeps clear of the lanes beside it (spec
      // 19.3 rule 4); the lanes from the first involved one move, and those after the last one
      for (NoteSpec ns : noteSpecs) {
        if (multiLane(ns) && ns.frame != null) {
          double[] iv = multiInterval(ns, x[ns.i1], x[ns.i2]);
          if (ns.i1 > 0 && ns.frame.minIndex == ns.i1) {
            double deficit = x[ns.i1 - 1] + 9 + 25 * outerStarts(ns.frame, ns.i1) - iv[0];
            if (deficit > 0.0005) {
              minimums[ns.i1] = Math.max(minimums[ns.i1], x[ns.i1] + deficit);
              changed = true;
            }
          }
          if (ns.i2 + 1 < n && ns.frame.maxIndex == ns.i2) {
            double deficit = iv[1] + 25 * outerEnds(ns.frame, ns.i2) + 9 - x[ns.i2 + 1];
            if (deficit > 0.0005) {
              minimums[ns.i2 + 1] = Math.max(minimums[ns.i2 + 1], x[ns.i2 + 1] + deficit);
              changed = true;
            }
          }
        }
      }
      if (!changed) {
        break;
      }
    }
    return x;
  }

  private void resolveNoteShift(double[] x, double[] gap, List<List<Constraint>> endingAt) {
    // a note left of a lifeline that does not fit moves every lifeline right, not only the one it belongs to
    // (corpus gravitate-health e2e-pipeline; decision 0120)
    double shift = 0;
    for (NoteSpec ns : noteSpecs) {
      // a note that is the leftmost thing of its frame, at a lane after the first, moves only the lanes from its own
      // (the frame rule above); any other note moves every lane
      if (ns.leftNeed > 0 && !ns.boxRel && !framedLeftOf(ns) && !(ns.frame != null && ns.i1 > 0 && ns.frame.minIndex == ns.i1)) {
        leftNoteMin[ns.i1] = Math.max(leftNoteMin[ns.i1], ns.leftNeed);
      }
    }
    for (int i = 0; i < n; i++) {
      shift = Math.max(shift, leftNoteMin[i] - (out.heads.get(i).flat ? shiftX : 0) - x[i]);
    }
    // a note over several lanes (outside a frame, or in one from the first lane on) moves every lane right until the
    // note at its natural width reaches the centre bound (spec 19.3 rule 2, 19.4)
    for (NoteSpec ns : noteSpecs) {
      if (multiLane(ns) && !ns.boxRel && !(startsBox(ns) && !ns.reversed && ns.frame == null)
          && (ns.frame == null || ns.i1 == 0)) {
        shift = Math.max(shift, naturalCentreBound(ns) - (x[ns.i1] + x[ns.i2]) / 2);
      }
    }
    pushAfterBoundNotes(x, shift, gap, endingAt);
    boundShift = 0;
    boundShift = boundNoteShift(x, shift);
    shift += boundShift;
    for (int i = 0; i < n; i++) {
      x[i] += shift;
      Placed.Head h = out.heads.get(i);
      h.x = x[i];
      h.left = x[i] - h.width / 2;
    }
  }

  private void pushAfterBoundNotes(double[] x, double shift, double[] gap, List<List<Constraint>> endingAt) {
    List<NoteSpec> nested = new ArrayList<>();
    for (NoteSpec ns : noteSpecs) {
      if (ns.bound != null && ns.bound.parent != null && ns.item.position() == Item.NotePosition.RIGHT) {
        nested.add(ns);
      }
    }
    nested.sort((a, b) -> Integer.compare(a.bound.maxIndex, b.bound.maxIndex));
    for (NoteSpec ns : nested) {
      checkBudget();
      Placed.Frame outer = ns.bound.parent;
      while (outer.parent != null && outer.parent.maxIndex == outer.maxIndex) {
        outer = outer.parent;
      }
      int next = outer.maxIndex + 1;
      if (next >= n) {
        continue;
      }
      double right = simpleFrameRight(ns.bound, x, gap);
      double need;
      if (Double.isNaN(right)) {
        // A contained note or self message contributes an actual item edge, not just the lane span.
        for (int i = 0; i < n; i++) {
          Placed.Head h = out.heads.get(i);
          h.x = x[i] + shift;
          h.left = h.x - h.width / 2;
        }
        measureFrameMessages();
        measureFrames();
        need = outer.x2 - shift + 9;
      } else {
        need = right + 5 + noteFootprint(ns) + 31 + 25 * (ns.bound.level - outer.level - 1) + 6.173;
      }
      if (need > x[next]) {
        x[next] = need;
        for (int i = next + 1; i < n; i++) {
          x[i] = Math.max(x[i], x[i - 1] + gap[i - 1]);
          if (floorX != null && i < floorX.length) {
            x[i] = Math.max(x[i], x[i - 1] + floorX[i]);
          }
          for (Constraint c : endingAt.get(i)) {
            x[i] = Math.max(x[i], x[c.lo] + c.dist);
          }
        }
      }
    }
  }

  /** A frame around one pair of lanes keeps its own label requirements on the natural pair spacing. */
  private static double simpleFrameRight(Placed.Frame f, double[] x, double[] gap) {
    if (f.minIndex + 1 != f.maxIndex) {
      return Double.NaN;
    }
    double left = x[f.minIndex] - 16;
    double right = left + frameHeaderWidth(f);
    for (Object item : f.contents) {
      if (item instanceof Placed.Frame child) {
        right = Math.max(right, simpleFrameRight(child, x, gap) + 25);
      } else if (item instanceof Placed.Message m && !m.self && m.fromIndex >= 0 && m.toIndex >= 0) {
        right = Math.max(right, x[f.minIndex] + Math.max(gap[f.minIndex], m.labelWidth + 24) + 16);
      } else {
        return Double.NaN;
      }
    }
    return right;
  }

  private void measureFrameMessages() {
    Map<Integer, Double> tips = new HashMap<>();
    for (Placed.Message m : allMessages) {
      checkBudget();
      if (m.frame == null) {
        continue;
      }
      Tip left = m.leftTip;
      Tip right = m.rightTip;
      placeMessage(m, tips);
      // The final placement still expects these to be in source-to-target order.
      m.leftTip = left;
      m.rightTip = right;
    }
  }

  private void measureFrames() {
    for (int i = out.frames.size() - 1; i >= 0; i--) {
      checkBudget();
      Placed.Frame f = out.frames.get(i);
      frameExtent(f);
      NoteSpec ns = boundNotes.get(f);
      if (ns != null) {
        ns.fixedX = ns.item.position() == Item.NotePosition.RIGHT
            ? f.x2 + 5 : f.x1 - 6 - noteFootprint(ns);
      }
    }
  }

  private static boolean framedLeftOf(NoteSpec ns) {
    return ns.item.position() == Item.NotePosition.LEFT && !ns.item.participants().isEmpty()
        && ns.frame != null && ns.frame.minIndex > 0;
  }

  private static NoteSpec singleLaneNote(Placed.Frame f) {
    if (f.contents.size() == 1 && f.contents.get(0) instanceof NoteSpec ns && ns.i1 == ns.i2 && ns.bound == null
        && (ns.item.position() == Item.NotePosition.LEFT || ns.item.position() == Item.NotePosition.OVER)) {
      return ns;
    }
    return null;
  }

  /** A wide note on the first lane places the frame header to the left of that lane's normal item edge. */
  private double frameLeftOffset(Placed.Frame frame) {
    double left = -16;
    for (Object item : frame.contents) {
      if (item instanceof NoteSpec ns && ns.item.position() == Item.NotePosition.OVER
          && ns.i1 == frame.minIndex && ns.i2 == ns.i1) {
        left = Math.min(left, -textNeed(ns) / 2 - 21);
      }
    }
    return left;
  }

  private static double frameHeaderWidth(Placed.Frame f) {
    double width = f.tabWidth + 16;
    if (f.label != null) {
      width = Math.max(width, f.tabWidth + 15 + f.label.layout().width() + f.labelPadding + 16);
    }
    for (Placed.Block b : f.elseTexts) {
      if (b != null) {
        width = Math.max(width, 5 + b.layout().width() + 16);
      }
    }
    return width;
  }

  private boolean startsBox(NoteSpec ns) {
    int box = parts.get(ns.i1).boxIndex();
    return box >= 0 && firstOfBox(box) == ns.i1;
  }

  private static boolean rightBoxNote(NoteSpec ns) {
    return ns.item.position() == Item.NotePosition.RIGHT && !ns.item.participants().isEmpty();
  }

  private int boxBefore(int lane) {
    if (lane <= 0 || parts.get(lane).boxIndex() >= 0) {
      return -1;
    }
    int box = parts.get(lane - 1).boxIndex();
    while (box >= 0 && d.boxes().get(box).parent() >= 0) {
      box = d.boxes().get(box).parent();
    }
    return box;
  }

  private double boxRightOffset(int bi) {
    int last = lastOfBox(bi);
    return Math.max(reversedBoxRight[bi], out.heads.get(last).width / 2 + 4 + boxExtra[bi] / 2);
  }

  private void addBoxNoteConstraints(double[] gap, List<Constraint> cs) {
    int boxes = d.boxes().size();
    reversedBoxRight = new double[boxes];
    spanningBoxLeft = new double[boxes];
    spanningBoxRight = new double[boxes];
    double[] natural = new double[n];
    for (int i = 1; i < n; i++) {
      natural[i] = natural[i - 1] + gap[i - 1];
    }
    for (NoteSpec ns : noteSpecs) {
      checkBudget();
      int bi = parts.get(ns.i1).boxIndex();
      if (bi < 0 || ns.item.position() != Item.NotePosition.OVER) {
        continue;
      }
      int last = lastOfBox(bi);
      if (ns.reversed && ns.i1 == last && ns.i2 > last) {
        double offset = (out.heads.get(last).width + out.heads.get(ns.i2).width) / 4 + ns.tw / 2 + 19.5;
        for (int i = last + 1; i < ns.i2; i++) {
          offset += out.heads.get(i).width / 2;
        }
        reversedBoxRight[bi] = Math.max(reversedBoxRight[bi], offset);
        double clearance = ns.i2 == last + 1 ? offset + 12 : 16 + out.heads.get(last + 1).width / 2;
        cs.add(new Constraint(last, last + 1, offset + clearance));
      } else if (!ns.reversed && startsBox(ns)) {
        int first = ns.i1;
        double leftOffset = first == 0 ? 16 + boxPad : out.heads.get(first - 1).width / 2 + 6;
        if (first > 0 && parts.get(first - 1).boxIndex() >= 0) {
          leftOffset += 10;
        }
        if (multiLane(ns) && (ns.frame == null || ns.i2 == last)) {
          int intervening = ns.i2 - first;
          boolean leaves = ns.i2 > last;
          boolean endsInAnotherBox = leaves && parts.get(ns.i2).boxIndex() >= 0;
          double margin = endsInAnotherBox ? 9 : 9 + 5 * intervening + (leaves ? 5 : 0);
          if (leaves && !endsInAnotherBox && first == last) {
            margin += 2.57;
          }
          double span = natural[ns.i2] - natural[first];
          double width = multiWidth(ns, 0, span);
          double need = leftOffset + margin + (width - span) / 2;
          if (ns.frame == null) {
            if (first == 0) {
              minX[first] = Math.max(minX[first], need);
            } else {
              cs.add(new Constraint(first - 1, first, need));
            }
            spanningBoxLeft[bi] = leftOffset;
          }
          if (ns.i2 == last) {
            double right = (width - span) / 2 + margin;
            spanningBoxRight[bi] = Math.max(spanningBoxRight[bi], right);
            if (last + 1 < n) {
              cs.add(new Constraint(last, last + 1, right + 16 + out.heads.get(last + 1).width / 2 + 2 * boxPad));
            }
          }
        } else if (!multiLane(ns) && first > 0) {
          cs.add(new Constraint(first - 1, first, leftOffset + 9 + textNeed(ns) / 2));
        }
      }
    }
  }

  /**
   * Boxes keep their heads at the natural spacing, centre them in a box wider than the heads (a long title), start
   * no further left than x = 16 and sit 16 before the next head or 12 before the next box (evidence: SEQ-27 probes).
   */
  private static final double BOX_PAD_BEFORE = 1;

  /** Whether a note left of the lifeline directly follows the message inside its frame (corpus pharm-supply usecase1). */
  private static boolean noteFollows(Placed.Message m) {
    List<Object> c = m.frame.contents;
    int i = c.indexOf(m);
    int j = i + 1;
    while (i >= 0 && j < c.size() && c.get(j) instanceof LifeRef) {
      j++;
    }
    return i >= 0 && j < c.size() && c.get(j) instanceof NoteSpec ns && ns.item.position() == Item.NotePosition.LEFT;
  }

  /**
   * Per box, how much wider its title makes it than its heads at their natural spacing (decision 1323): an outer box
   * keeps this around its own heads however far the inner boxes push them apart.
   */
  private double[] boxExtra = new double[0];
  private double[] reversedBoxRight;
  private double[] spanningBoxLeft;
  private double[] spanningBoxRight;

  /** Per participant index, the largest title surplus of the boxes that start there; built once after boxPadding. */
  private double[] extraAtFirstCache;

  private double[] extraAtFirst() {
    if (extraAtFirstCache == null) {
      double[] a = new double[n + 1];
      for (int bj = 0; bj < boxExtra.length; bj++) {
        int f = firstOfBox(bj);
        if (f >= 0) {
          a[f] = Math.max(a[f], boxExtra[bj]);
        }
      }
      extraAtFirstCache = a;
    }
    return extraAtFirstCache;
  }

  /** How far a box extends right of a note beside its last lanes. */
  private static final double BOX_NOTE_RIGHT = 9.75;

  /** Whether box {@code outer} is box {@code inner} or one of the boxes around it. */
  private boolean boxHolds(int outer, int inner) {
    for (int cur = inner; cur >= 0; cur = d.boxes().get(cur).parent()) {
      if (cur == outer) {
        return true;
      }
    }
    return false;
  }

  /** Per box, the first and last participant index inside it or one of its inner boxes (-1 when none); built once. */
  private int[] boxFirst;
  private int[] boxLast;

  private void indexBoxes() {
    if (boxFirst != null) {
      return;
    }
    int nb = d.boxes().size();
    boxFirst = new int[nb];
    boxLast = new int[nb];
    java.util.Arrays.fill(boxFirst, -1);
    java.util.Arrays.fill(boxLast, -1);
    for (int i = 0; i < n; i++) {
      checkBudget();
      int guard = 0;
      for (int cur = parts.get(i).boxIndex(); cur >= 0 && guard++ <= nb; cur = d.boxes().get(cur).parent()) {
        if (boxFirst[cur] < 0) {
          boxFirst[cur] = i;
        }
        boxLast[cur] = i;
      }
    }
  }

  /** The first participant index inside box {@code bi} or one of its inner boxes, or -1. */
  private int firstOfBox(int bi) {
    indexBoxes();
    return boxFirst[bi];
  }

  /** The last participant index inside box {@code bi} or one of its inner boxes. */
  private int lastOfBox(int bi) {
    indexBoxes();
    return boxLast[bi];
  }

  private void boxPadding(double[] gap) {
    List<Box> boxes = d.boxes();
    boxExtra = new double[boxes.size()];
    extraAtFirstCache = null;
    // the self messages that widen the last participant of a box, by participant (not scanned again for every box)
    Map<Integer, List<Placed.Message>> selfFrom = new java.util.HashMap<>();
    for (Placed.Message m : allMessages) {
      if (m.self && !m.reversed && !m.hidden) {
        selfFrom.computeIfAbsent(m.fromIndex, k -> new ArrayList<>()).add(m);
      }
    }
    double[] addBefore = new double[n];
    double[] addAfter = new double[n];
    for (int bi = 0; bi < boxes.size(); bi++) {
      checkBudget();
      int first = firstOfBox(bi);
      int last = lastOfBox(bi);
      if (last < 0) {
        continue;
      }
      Box b = boxes.get(bi);
      double span = out.heads.get(first).width / 2 + out.heads.get(last).width / 2;
      for (int i = first; i < last; i++) {
        span += gap[i];
      }
      double extra = 0;
      if (b.title() != null && !b.title().isBlank()) {
        double tw = tx.label(b.title(), boxFont, Align.LEFT, 0).width();
        extra = Math.max(0, tw + 14 + 10 * (last - first + 1) - (span + 8));
      }
      boxExtra[bi] = extra;
      boolean prevInBox = first > 0 && parts.get(first - 1).boxIndex() >= 0;
      // boxes that share the lane they start or end at add to the gap once, as the widest of them (spec 21.4)
      if (first > 0 && !prevInBox) {
        gap[first - 1] += raise(addBefore, first - 1, extra / 2 + BOX_PAD_BEFORE * boxPad);
      } else if (first > 0) {
        gap[first - 1] += raise(addBefore, first - 1, extra / 2);
      }
      if (last + 1 < n) {
        gap[last] += raise(addAfter, last, 10 + extra / 2 + 2 * boxPad);
        // a self message of the last participant widens the box beyond its head: the next head clears it by 16
        for (Placed.Message m : selfFrom.getOrDefault(last, List.of())) {
          double x0off = m.srcLevel > 0 ? 5 * m.srcLevel : 0;
          double loop = 42 + 5 * Math.max(0, m.srcLevelAfter - m.srcLevel);
          double off = Math.max(x0off + loop + 20, m.label == null ? 0 : x0off + 7 + m.labelWidth + 11 + 4 * pad);
          gap[last] = Math.max(gap[last], off + 16 + out.heads.get(last + 1).width / 2);
        }
      }
      // a first box inside a divider frame starts 22 right of the frame (spec sequence 20.1): 19 more than alone
      double shift = first == 0 && dividerDepth >= 0 ? 19 + 19 * dividerDepth : 0;
      minX[first] = Math.max(minX[first], 20 + shift + boxPad + extra / 2 + out.heads.get(first).width / 2);
    }
  }

  /** Raises the amount already added at {@code i} to {@code v}; returns what is still to add (nested boxes add once). */
  private static double raise(double[] added, int i, double v) {
    double delta = Math.max(0, v - added[i]);
    added[i] += delta;
    return delta;
  }

  private double barRight(int lvl) {
    return 5 * lvl;
  }

  private void placeEverything() {
    double maxX = 0;
    double maxY = 0;
    // heads and lifelines
    double lifeEnd = Math.max(cur + 18, lastBottom + 15);
    if (!Double.isNaN(lastMsgY) || !noteSpecs.isEmpty()) {
      lifeEnd = cur + 18;
    }
    for (Placed.Frame f : out.frames) {
      lifeEnd = Math.max(lifeEnd, cur + 18);
    }
    lifeEnd = Math.max(lifeEnd, boundNoteBottom + 10);
    for (Placed.Head h : out.heads) {
      if (h.participant.created() && !Double.isNaN(h.top) && !h.destroyed) {
        // the lifelines run 11 below the bottom of a created head, which can be lower than the last message
        lifeEnd = Math.max(lifeEnd, h.top + h.height + 11);
      }
    }
    for (Placed.AnchorSpan sp : out.anchorSpans) {
      // the lifelines run 20 below the lower end of an anchor arrow (decision 1323)
      lifeEnd = Math.max(lifeEnd, Math.max(sp.y1(), sp.y2()) + 20);
    }
    double tailBottom = lifeEnd;
    for (Placed.Head h : out.heads) {
      boolean created = h.participant.created() && !Double.isNaN(h.top);
      if (Double.isNaN(h.top)) {
        h.top = headBottom - h.height + (h.flat ? shiftY : 0);
      }
      h.lifeStart = created ? h.top : headBottom + 1 + lifeGap;
      h.lifeEnd = h.destroyed ? h.destroyEnd : lifeEnd;
      h.tailTop = lifeEnd + (h.flat ? 0 : lifeGap);
      maxX = Math.max(maxX, h.left + h.width);
      out.headsRight = Math.max(out.headsRight, h.left + h.width - (h.flat ? shiftX : 0));
      if (h.hasTail) {
        tailBottom = Math.max(tailBottom, h.flat ? lifeEnd + h.height - shiftY : lifeEnd + lifeGap + h.height);
      }
    }
    // bars
    for (Bar b : doneBars) {
      Placed.Head h = out.heads.get(b.idx);
      double bx = h.x - 5 + 5 * (b.level - 1);
      out.bars.add(new Placed.Bar(b.idx, b.level, bx, b.y1, b.y2, b.color));
      maxX = Math.max(maxX, bx + BAR_W);
    }
    for (Placed.Head h : out.heads) {
      if (h.destroyed) {
        out.crosses.add(new Placed.Cross(h.x, h.destroyY));
      }
    }
    // messages
    Map<Integer, Double> outTip = new HashMap<>();
    for (Placed.Message m : out.messages) {
      placeMessage(m, outTip);
      if (!m.stub || m.fromIndex < 0) {
        maxX = Math.max(maxX, messageMaxX(m, true));
      } else if (labelledBareOutgoing(m) && !Double.isNaN(m.tipRight)) {
        // Leave 15 from the label to the tip and 2 from the tip to the content edge (spec 24.5).
        maxX = Math.max(maxX, m.labelX + m.labelWidth + 15 + 2);
      }
    }
    // notes
    for (NoteSpec ns : noteSpecs) {
      Placed.Note pn = placeNote(ns);
      out.notes.add(pn);
      double right = pn.x() + pn.width() + ns.shadow;
      if (ns.bound != null) {
        continue; // placed beside its frame below
      }
      maxX = Math.max(maxX, right + 6 - 0.5);
      if (ns.item.position() == Item.NotePosition.RIGHT) {
        // the canvas ends 16 past the note's exact width (not the width the shape is drawn with, which is rounded up),
        // 25.2 past one that follows a frame (the oracle's margin lies in (15.915, 16.17]; spec 21.6)
        double exact = pn.x() + noteFootprint(ns);
        maxX = Math.max(maxX, Math.min(right, exact) + 6);
      }
    }
    // refs
    for (Placed.Ref r : out.refs) {
      Placed.Head h1 = out.heads.get(r.index1);
      Placed.Head h2 = out.heads.get(r.index2);
      double w = Math.max(63.92, r.textWidth + 8);
      if (r.index2 > r.index1) {
        r.x1 = Math.max(12, h1.x - h1.width / 2 + 2);
        r.x2 = Math.max(h2.x + h2.width / 2 - 2, r.x1 + w);
      } else {
        // one participant: 2 inside the head's left edge, extending right (decision 0100; 9.03 for a 22 px head)
        r.x1 = Math.max(12, h1.x - h1.width / 2 + 2);
        r.x2 = r.x1 + w;
      }
      // a ref that stops 2 inside the right head adds nothing to the canvas; a wider one needs 9 more (decision 0100)
      boolean headBound = r.index2 > r.index1 && r.x2 <= h2.x + h2.width / 2 - 2 + 0.01;
      if (!headBound) {
        maxX = Math.max(maxX, r.x2 + 9);
      }
    }
    measureFrames();
    for (Placed.Frame f : out.frames) {
      maxX = Math.max(maxX, f.x2 + 9);
    }
    for (int k = 0; k < noteSpecs.size(); k++) {
      NoteSpec ns = noteSpecs.get(k);
      if (ns.bound == null) {
        continue;
      }
      boolean right = ns.item.position() == Item.NotePosition.RIGHT;
      Placed.Note pn = placeNote(ns);
      out.notes.set(k, pn);
      maxX = Math.max(maxX, pn.x() + pn.width() + (right ? 15.2 : 0));
    }
    // dividers and delays
    for (Placed.AnchorSpan sp : out.anchorSpans) {
      double ax = sp.x(out.heads);
      if (sp.text != null && !Double.isNaN(ax)) {
        // the span label starts 4 right of the arrow; the canvas ends 0.6 past it (maxX carries a 10 margin)
        maxX = Math.max(maxX, ax + 4 + sp.text.layout().width() - 9.4);
      }
    }
    double right = Math.max(maxX, 0);
    double themeExtraWidth = st.number("themeextrawidth", st.plain(), 0);
    for (Placed.Divider dv : out.dividers) {
      if (dv.text != null) {
        // The final canvas gives the label 12 to each bar end and 10 beyond each end (spec 24.6).
        right = Math.max(right, MARGIN + dv.boxWidth + 24 - themeExtraWidth);
      }
    }
    for (Placed.Delay dl : out.delays) {
      right = Math.max(right, dl.textWidth + 2 * MARGIN);
    }
    maxX = Math.max(maxX, right);
    // boxes
    out.lifeEnd = lifeEnd;
    placeBoxes();
    for (Placed.BoxFrame bf : out.boxes) {
      maxX = Math.max(maxX, bf.x2Heads + 6);
      tailBottom = Math.max(tailBottom, bf.y2 + (out.footbox ? 3 : 4));
    }
    // A bare 'A ->' runs to the right edge of everything else, 2 short of it (corpus pharm-supply and RAD.IRA).
    // A label can widen that extent (spec 24.5); an unlabelled arrow alone is 22 right of its lifeline (SEQ-04/k).
    double stubBase = maxX;
    for (Placed.Message m : out.messages) {
      if (m.stub && m.fromIndex >= 0 && !Double.isNaN(m.tipRight)) {
        double want = Math.max(stubBase - 2, out.heads.get(m.fromIndex).x + 22);
        double d = want - m.tipRight;
        m.tipRight += d;
        m.x2 += d;
        m.rx += d;
        maxX = Math.max(maxX, want + 2);
      }
    }
    out.maxX = maxX;
    if (out.footbox) {
      // furniture below the body (caption, legend, footer) counts a figure or cylinder tail 25 shorter (a database
      // is its text plus 20, an actor its text plus 34; evidence: corpus smp-ig uc2 to uc7, pacio-adi uc1 captions)
      double drawn = 0;
      double counted = 0;
      for (Placed.Head h : out.heads) {
        drawn = Math.max(drawn, h.height);
        double fig = h.kind == ParticipantKind.DATABASE || h.kind == ParticipantKind.ACTOR ? 25 : 0;
        counted = Math.max(counted, h.height - fig);
      }
      out.tailSlack = Math.max(0, drawn - counted);
    }
    maxY = tailBottom;
    out.maxY = maxY;
    out.lowestIsTail = out.footbox;
    out.lifeEnd = lifeEnd;
    // delays cut lifelines
    for (Placed.Delay dl : out.delays) {
      for (Placed.Head h : out.heads) {
        if (dl.y1 < h.lifeEnd && dl.y2 > h.lifeStart) {
          h.cuts.add(new double[] {Math.max(dl.y1, h.lifeStart), Math.min(dl.y2, h.lifeEnd)});
        }
      }
    }
  }

  /** A box's width: its heads plus 8, or its title when that is wider (decisions 1323, 1335). */
  private double boxWidth(int bi, int first, int last) {
    Box b = d.boxes().get(bi);
    Placed.Head h1 = out.heads.get(first);
    Placed.Head h2 = out.heads.get(last);
    double span = h2.left + h2.width - h1.left + 8;
    double w = span;
    if (b.title() != null && !b.title().isBlank()) {
      TextLayout tl = tx.label(b.title(), boxFont, Align.LEFT, 0);
      w = Math.max(span, tl.width() + 14 + 10 * (last - first + 1) + 2 * pad);
      // the title's surplus is measured once on the heads at their natural spacing and kept around the heads as the
      // messages spread them (decisions 1323, 1335; SEQ-27-box-lane-extent g to j); an outer box likewise keeps it
      // around the inner boxes
      w = Math.max(w, span + boxExtra[bi]);
    }
    return w;
  }

  /** The left edge a box has before a note pulls it further left. */
  private double boxLeft(int bi) {
    int first = Integer.MAX_VALUE;
    int last = -1;
    for (int i = 0; i < n; i++) {
      for (int cur = parts.get(i).boxIndex(); cur >= 0; cur = d.boxes().get(cur).parent()) {
        if (cur == bi) {
          first = Math.min(first, i);
          last = Math.max(last, i);
        }
      }
    }
    Placed.Head h1 = out.heads.get(first);
    double span = out.heads.get(last).left + out.heads.get(last).width - h1.left + 8;
    return h1.left - 4 - (boxWidth(bi, first, last) - span) / 2;
  }

  private void placeBoxes() {
    List<Box> boxes = d.boxes();
    for (int bi = 0; bi < boxes.size(); bi++) {
      Box b = boxes.get(bi);
      Placed.BoxFrame bf = new Placed.BoxFrame();
      bf.box = b;
      bf.index = bi;
      int first = Integer.MAX_VALUE;
      int last = -1;
      for (int i = 0; i < n; i++) {
        int pb = parts.get(i).boxIndex();
        for (int cur = pb; cur >= 0; cur = boxes.get(cur).parent()) {
          if (cur == bi) {
            first = Math.min(first, i);
            last = Math.max(last, i);
          }
        }
      }
      if (last < 0) {
        continue;
      }
      Placed.Head h1 = out.heads.get(first);
      Placed.Head h2 = out.heads.get(last);
      bf.first = first;
      bf.last = last;
      TextLayout tl = b.title() == null || b.title().isBlank() ? null : tx.label(b.title(), boxFont, Align.LEFT, 0);
      double span = h2.left + h2.width - h1.left + 8;
      double w = boxWidth(bi, first, last);
      bf.x1 = h1.left - 4 - (w - span) / 2;
      bf.x2 = bf.x1 + w;
      bf.x2Heads = bf.x2;
      for (Placed.Message m : out.messages) {
        if (m.self && !m.reversed && m.fromIndex >= first && m.fromIndex <= last) {
          double end = Math.max(m.loopOut + 12, m.label == null ? 0 : m.labelX + m.labelWidth + 11);
          bf.x2 = Math.max(bf.x2, end);
        }
      }
      // a note left of a member pulls the box's left edge to 9 before the note (corpus medcomdk k3), one right of a
      // member pushes the right edge to 9.75 after it (SEQ-27-box-lane-extent e, k)
      double leftEdge = bf.x1;
      if (spanningBoxLeft[bi] > 0) {
        double anchor = spanningBoxLeft[bi] + (first == 0 ? 0 : out.heads.get(first - 1).x);
        double spanLeft = spanningBoxRight[bi] > 0 ? Math.max(anchor, h1.x - spanningBoxRight[bi]) : anchor;
        leftEdge = Math.min(leftEdge, spanLeft);
      }
      bf.x2 = Math.max(bf.x2, h2.x + Math.max(reversedBoxRight[bi], spanningBoxRight[bi]));
      bf.x2Heads = Math.max(bf.x2Heads, h2.x + reversedBoxRight[bi]);
      for (int k = 0; k < noteSpecs.size() && k < out.notes.size(); k++) {
        NoteSpec ns = noteSpecs.get(k);
        if (ns.i1 == first && ns.item.position() == Item.NotePosition.LEFT) {
          leftEdge = Math.min(leftEdge, out.notes.get(k).x() - 9);
        } else if (ns.item.position() == Item.NotePosition.OVER && ns.i1 >= first && ns.i2 <= last) {
          // a note over members of the box lies inside it: the box starts 9 before the note, and ends 9.75 after one over
          // the last member (spec 19.5)
          if (ns.i1 == first && !(spanningBoxLeft[bi] > 0 && multiLane(ns))) {
            leftEdge = Math.min(leftEdge, out.notes.get(k).x() - 9);
          }
          if (ns.i2 == last && !(spanningBoxRight[bi] > 0 && ns.i1 == first && multiLane(ns))) {
            // the box does not widen the canvas: the note's own right edge does
            bf.x2 = Math.max(bf.x2, out.notes.get(k).x() + out.notes.get(k).width() + BOX_NOTE_RIGHT);
          }
        } else if (ns.i1 == last && rightBoxNote(ns)) {
          double noteEdge = out.notes.get(k).x() + noteFootprint(ns) + BOX_NOTE_RIGHT;
          bf.x2 = Math.max(bf.x2, noteEdge);
        }
      }
      bf.x1 = leftEdge;
      bf.y1 = top0 + 1 + boxChainHeight(bi, false);
      // the tallest tail of the diagram sets the bottom (an actor tail is taller than a plain one, also one outside the
      // box; SEQ-27-box-title-span e, corpus ehealthsuisse ch-epr-fhir 3_01_idp)
      double tallest = 0;
      for (Placed.Head hd : out.heads) {
        tallest = Math.max(tallest, hd.height);
      }
      bf.y2 = out.lifeEnd + (out.footbox ? tallest + 7 : 6) + 2 * pad; // 6 without a foot row (corpus)
      bf.title = tl == null ? null : new Placed.Block(tl, 0, 0);
      out.boxes.add(bf);
    }
    nestBoxes();
  }

  /**
   * Nested boxes (decision 1323): an outer box covers the right edge of the boxes in it, and a box that holds the
   * last head of its outer box ends where the outer box ends.
   */
  private void nestBoxes() {
    Map<Integer, Placed.BoxFrame> byIndex = new HashMap<>();
    for (Placed.BoxFrame bf : out.boxes) {
      byIndex.put(bf.index, bf);
    }
    List<Placed.BoxFrame> deepFirst = new ArrayList<>(out.boxes);
    deepFirst.sort((p, q) -> Integer.compare(q.index, p.index));
    for (Placed.BoxFrame bf : deepFirst) {
      Placed.BoxFrame outer = byIndex.get(bf.box.parent());
      if (outer != null) {
        outer.x2 = Math.max(outer.x2, bf.x2);
        outer.x2Heads = Math.max(outer.x2Heads, bf.x2Heads);
      }
    }
    for (Placed.BoxFrame bf : out.boxes) {
      Placed.BoxFrame outer = byIndex.get(bf.box.parent());
      if (outer != null && bf.last == outer.last) {
        bf.x2 = outer.x2;
        bf.x2Heads = Math.max(bf.x2Heads, outer.x2Heads);
      }
    }
    // boxes that start at the same lane form one chain and share the leftmost left edge (spec 21.4)
    Map<Integer, Double> leftOf = new HashMap<>();
    for (Placed.BoxFrame bf : out.boxes) {
      leftOf.merge(bf.first, bf.x1, Math::min);
    }
    for (Placed.BoxFrame bf : out.boxes) {
      bf.x1 = leftOf.get(bf.first);
    }
  }

  /** Whether a bar of participant {@code i} starts inside the frame (a bar from before it does not widen it). */
  private boolean barOpenedInside(Placed.Frame f, int i) {
    for (Placed.Bar b : out.bars) {
      if (b.index() == i && b.y1() >= f.y1 - 0.01 && b.y1() <= f.y2) {
        return true;
      }
    }
    return false;
  }

  /** Whether a bar of participant {@code i} was opened at or below the top of frame {@code f} (finished or open). */
  private boolean barStartsInside(Placed.Frame f, int i) {
    for (Bar b : doneBars) {
      if (b.idx == i && b.y1 >= f.y1 - 0.01) {
        return true;
      }
    }
    for (Bar b : stacks.get(i)) {
      if (b.y1 >= f.y1 - 0.01) {
        return true;
      }
    }
    return false;
  }

  private static boolean hasDivider(Placed.Frame f) {
    for (Object o : f.contents) {
      if (o instanceof Placed.Divider) {
        return true;
      }
    }
    return false;
  }

  /**
   * How many frame levels below {@code f} (0 for {@code f} itself) the deepest frame holding a divider lies, or -1 when
   * neither {@code f} nor a frame inside it holds one (decision 1344, spec sequence 20.1).
   */
  private int dividerReach(Placed.Frame f) {
    Integer known = reachCache.get(f);
    if (known != null) {
      return known;
    }
    int best = hasDivider(f) ? 0 : -1;
    for (Placed.Frame c : f.children) {
      int r = dividerReach(c);
      if (r >= 0) {
        best = Math.max(best, r + 1);
      }
    }
    reachCache.put(f, best);
    return best;
  }

  private final Map<Placed.Frame, Integer> reachCache = new java.util.IdentityHashMap<>();

  /** The deepest nesting of a divider frame in the diagram (0 when only an outermost frame holds one), or -1. */
  private int dividerDepth = -1;

  /** The left edge a divider frame level 0 would have: the first lane's frame, or 22 (and the padding) left of its box. */
  private double dividerAnchor() {
    Placed.Head h0 = out.heads.get(0);
    int bi = parts.get(0).boxIndex();
    if (bi < 0) {
      return h0.left - 16;
    }
    while (d.boxes().get(bi).parent() >= 0) {
      bi = d.boxes().get(bi).parent();
    }
    return boxLeft(bi) - 22 - boxPad;
  }

  /** How far a frame extends beyond a delay text that is wider than the frame would be. */
  private static final double DELAY_FRAME_PAD = 19.48;

  private void frameExtent(Placed.Frame f) {
    if (n == 0) {
      return;
    }
    double leftTerm = Double.MAX_VALUE;
    double rightTerm = 0;
    double delayLeft = Double.MAX_VALUE;
    double delayRight = 0;
    boolean any = false;
    for (Object o : f.contents) {
      if (o instanceof Placed.Message m) {
        for (int i : new int[] {m.fromIndex, m.toIndex}) {
          if (i >= 0) {
            int lv = i == m.fromIndex ? Math.max(m.srcLevel, m.srcLevelAfter) : m.dstLevel;
            leftTerm = Math.min(leftTerm, out.heads.get(i).x - 16 - (lv > 0 && barOpenedInside(f, i) ? 5 : 0));
            // the right-most lifeline of a message inside the frame (spec 6.2); a bar moves it right
            rightTerm = Math.max(rightTerm, out.heads.get(i).x + 16);
            if (m.self && m.reversed && m.label != null) {
              leftTerm = Math.min(leftTerm, m.labelX - 16);
            }
            if (lv > 0 && barOpenedInside(f, i)) {
              rightTerm = Math.max(rightTerm, out.heads.get(i).x + 5 * lv + 16);
            }
            any = true;
          }
        }
        rightTerm = Math.max(rightTerm, messageMaxX(m, false) + 16);
        if (m.self && !m.reversed && !m.hidden && m.label != null && m.fromIndex == n - 1 && m.srcLevel == 0
            && m.srcLevelAfter == 0 && barOpenedInside(f, m.fromIndex)) {
          // a bar of the participant opened inside the frame moves the right end of its bar-less self labels 5
          // (corpus fhircast ContentExchangeBasic, fhir-patient-correction use-case-4)
          rightTerm = Math.max(rightTerm, m.labelX + m.labelWidth + 21 + pad);
        }
      } else if (o instanceof NoteSpec ns && ns.bound != null) {
        if (!Double.isNaN(ns.fixedX)) {
          if (ns.item.position() == Item.NotePosition.RIGHT) {
            rightTerm = Math.max(rightTerm, ns.fixedX + noteFootprint(ns) + 31);
          } else {
            leftTerm = Math.min(leftTerm, ns.fixedX - 24);
          }
          any = true;
        }
      } else if (o instanceof NoteSpec ns && multiLane(ns)) {
        // a note over several lanes gives the note's interval and the heads' (spec 19.3 rule 1)
        Placed.Head first = out.heads.get(ns.i1);
        Placed.Head last = out.heads.get(ns.i2);
        if (ns.i2 == ns.i1 + 1 && headsDriven(ns) && f.widenedPairs.contains(ns.i1)) {
          leftTerm = Math.min(leftTerm, first.left - 16);
          rightTerm = Math.max(rightTerm, last.left + last.width + 16);
        } else {
          double[] iv = multiInterval(ns, first.x, last.x);
          leftTerm = Math.min(leftTerm, iv[0]);
          rightTerm = Math.max(rightTerm, iv[1]);
        }
        any = true;
      } else if (o instanceof NoteSpec ns) {
        double noteLeft = noteX(ns);
        leftTerm = Math.min(leftTerm, noteLeft - 21);
        // the frame ends 36 past the note's text end, i.e. 42 past the note's left edge, whatever lies beside the note
        // (SEQ-19-group-note-right-extent a to l; decision 1335)
        rightTerm = Math.max(rightTerm, noteLeft + noteFootprint(ns)
            + (ns.afterSelfLoop == 1 ? 15 + 7 * ns.level : 22));
        any = true;
      } else if (o instanceof Placed.Ref r) {
        leftTerm = Math.min(leftTerm, r.x1 - 18);
        rightTerm = Math.max(rightTerm, r.x2 + 16);
        any = true;
      } else if (o instanceof LifeRef lr) {
        leftTerm = Math.min(leftTerm, out.heads.get(lr.index()).x - 16);
        rightTerm = Math.max(rightTerm, out.heads.get(lr.index()).x + 16);
        any = true;
      } else if (o instanceof Placed.Delay dl) {
        // a delay counts as a stretch centred on the middle of the diagram's outer lifelines: 16 either side with no
        // text, the text width plus 19.48 either side with one (SEQ-25-delay-in-frame c, g; corpus pharm-supply
        // usecase1; decision 1335)
        double mid = (out.heads.get(0).x + out.heads.get(n - 1).x) / 2;
        double half = dl.text != null ? dl.textWidth / 2 + DELAY_FRAME_PAD : 16;
        delayLeft = Math.min(delayLeft, mid - half);
        delayRight = Math.max(delayRight, mid + half);
        any = true;
      }
    }
    int reach = dividerReach(f);
    if (reach >= 0) {
      // a frame that holds a divider, or holds a frame that does, starts at the first lane of the diagram, not at its
      // own lanes; each level between it and the divider frame sits 19 further left (spec sequence 20.1)
      leftTerm = dividerAnchor() - 19 * reach;
      any = true;
    }
    for (Placed.Frame c : f.children) {
      leftTerm = Math.min(leftTerm, c.x1 - 19);
      rightTerm = Math.max(rightTerm, c.x2 + 25);
      any = true;
    }
    if (!any) {
      // an empty frame (spec 21.5), moved with the whole diagram when a bound 'note left:' needs room (decision 1367)
      leftTerm = 13 + 19 * f.level + boundShift;
      if (!f.laneFree || f.parent.minIndex == 0 && f.parent.maxIndex == n - 1
          && f.parent.contents.stream().allMatch(Placed.Frame.class::isInstance)) {
        rightTerm = out.heads.get(Math.min(Math.max(f.maxIndex, 0), n - 1)).x + 16;
      }
    }
    if (delayLeft != Double.MAX_VALUE) {
      leftTerm = Math.min(leftTerm, delayLeft);
      rightTerm = Math.max(rightTerm, delayRight);
    } else if (leftTerm == Double.MAX_VALUE && any) {
      leftTerm = (out.heads.get(0).x + out.heads.get(n - 1).x) / 2 - 16;
    } else if (leftTerm == Double.MAX_VALUE) {
      leftTerm = out.heads.get(Math.min(f.minIndex, n - 1)).x - 16;
    }
    for (Object o : f.contents) {
      if (o instanceof NoteSpec ns && multiLane(ns)) {
        // a note over several lanes may stand left of the margin without moving the lanes; its frame does not (13, and 19
        // more per enclosing frame; spec 19.3 rule 3)
        leftTerm = Math.max(leftTerm, 13 + 19 * f.level);
      }
    }
    f.x1 = leftTerm;
    f.x2 = Math.max(rightTerm, f.x1 + f.tabWidth + 16);
    for (Object o : f.contents) {
      if (o instanceof Placed.Divider dv && dv.text != null) {
        // a divider text wider than the frame widens it: 31 left of the text box and 25 right of it (spec sequence 20.1)
        f.x2 = Math.max(f.x2, f.x1 + dv.boxWidth + 56);
      }
    }
    if (f.label != null) {
      f.x2 = Math.max(f.x2, f.x1 + f.tabWidth + 15 + f.label.layout().width() + f.labelPadding + 16);
    }
    for (int i = 0; i < f.elseTexts.size(); i++) {
      Placed.Block b = f.elseTexts.get(i);
      if (b != null) {
        f.x2 = Math.max(f.x2, f.x1 + 5 + b.layout().width() + 16);
      }
    }
  }

  // ---- messages geometry

  private static boolean labelledBareOutgoing(Placed.Message m) {
    return m.fromIndex >= 0 && m.item.toEnd() == End.UNSPECIFIED && m.label != null;
  }

  private double messageMaxX(Placed.Message m, boolean canvas) {
    if (m.stub && m.item != null && m.fromIndex >= 0) {
      return out.heads.get(m.fromIndex).x; // a bare 'A ->' runs past the frame (corpus pharm-supply usecase-3)
    }
    double mx = Math.max(m.x1, m.x2);
    if (!Double.isNaN(m.tipRight)) {
      mx = Math.max(mx, m.tipRight);
    }
    if (m.label != null) {
      mx = Math.max(mx, m.labelX + m.labelWidth);
    }
    if (m.self && !m.reversed) {
      mx = Math.max(mx, Math.max(m.loopOut + (canvas ? 8 : 0), m.labelX + m.labelWidth + (m.inFrame ? 0 : 7)));
    }
    return mx;
  }

  private void placeMessage(Placed.Message m, Map<Integer, Double> outTip) {
    int a = m.fromIndex;
    int b = m.toIndex;
    double xa = a >= 0 ? out.heads.get(a).x : Double.NaN;
    double xb = b >= 0 ? out.heads.get(b).x : Double.NaN;
    boolean thinOrOpen;
    double w = m.labelWidth;
    // number x and label x are set per case
    if (m.self) {
      placeSelf(m, xa);
      return;
    }
    boolean ltr;
    double x1;
    double x2;
    Tip tl = m.leftTip;
    Tip tr = m.rightTip;
    // endpoints as drawn on the page
    double ax;
    double bx;
    if (a >= 0 && b >= 0) {
      ltr = a < b;
    } else if (a < 0 && b >= 0) {
      ltr = m.item.fromEnd() != End.RIGHT_BORDER;
    } else {
      ltr = m.item.toEnd() != End.LEFT_BORDER && m.item.toEnd() != End.INCOMING;
    }
    // map from/to tips to page left/right
    Tip pageLeft = ltr ? tl : tr;
    Tip pageRight = ltr ? tr : tl;
    Tip tipL = pageLeft;
    Tip tipR = pageRight;
    int leftIdx = ltr ? a : b;
    int rightIdx = ltr ? b : a;
    int levL = ltr ? m.srcLevel : m.dstLevel;
    int levR = ltr ? m.dstLevel : m.srcLevel;
    double lx;
    double rx;
    if (leftIdx >= 0) {
      lx = out.heads.get(leftIdx).x;
    } else if (m.item.fromEnd() == End.INCOMING && rightIdx >= 0) {
      lx = m.incomingFrom >= 0 ? out.heads.get(m.incomingFrom).x : xb - incomingDistance(w);
    } else {
      lx = MARGIN;
    }
    if (rightIdx >= 0) {
      rx = out.heads.get(rightIdx).x;
    } else if (m.outgoing) {
      double ow = outgoingMax.getOrDefault(a, w);
      rx = lx + 7 + ow + 15 + 2;
    } else {
      // 'A ->' with no target runs to the rightmost lifeline + 22 (corpus pharm-supply usecase-3; SEQ-04/k has one participant)
      rx = (b < 0 && a >= 0 && n > 0 ? out.heads.get(n - 1).x : lx) + 18 + 2;
    }
    boolean leftIsSource = ltr;
    // shaft start (left) and end (right), with heads
    double tipLx = Double.NaN;
    double tipRx = Double.NaN;
    double startX;
    double endX;
    // right end
    boolean hasR = !tipR.isNone();
    boolean hasL = !tipL.isNone();
    double rEdge;
    // a cross or circle at the tail on the right sits at the bar's left edge, not 1 inside it (SEQ-09 g-dst)
    boolean tailMarkerRight = !leftIsSource && tipR.head() == Head.NONE && tipR.marker() != Tip.Marker.NONE;
    if (rightIdx >= 0) {
      if (levR > 0 && tailMarkerRight) {
        rEdge = rx - 5 + 5 * (levR - 1);
      } else if (levR > 0) {
        rEdge = rx - 5 + 5 * (levR - 1);
        if (!leftIsSource) {
          rEdge = rx - 5 - 1; // leaving a bar on the right going left: bar left edge minus 1
          rEdge = rx - 6 + 5 * (levR - 1);
        }
      } else {
        rEdge = rx;
      }
    } else {
      rEdge = rx;
    }
    double lEdge;
    if (leftIdx >= 0) {
      if (levL > 0) {
        lEdge = lx + 5 * levL;
        if (!leftIsSource) {
          lEdge = lx + 5 * levL;
        }
      } else {
        lEdge = lx;
      }
    } else {
      lEdge = lx;
    }
    // right tip
    double rTip = rEdge - 2;
    if (rightIdx >= 0 && levR > 0 && leftIsSource) {
      rTip = rEdge - 2;
    }
    if (rightIdx < 0) {
      rTip = rx - 2;
    }
    if (rightIdx >= 0 && parts.get(rightIdx).created() && m.createdTarget && leftIsSource) {
      Placed.Head h = out.heads.get(rightIdx);
      rTip = h.left - 6 + 4;
    }
    double lTip = lEdge + 1;
    m.shaftLeftBase = lEdge;
    // compute shaft ends
    startX = lEdge;
    endX = rEdge - 1;
    if (hasR) {
      endX = shaftEndAtTip(tipR, rTip, true);
      if (tipR.marker() == Tip.Marker.CROSS) {
        rTip = rEdge - 13 + 0;
        endX = rTip;
      } else if (tipR.marker() == Tip.Marker.CIRCLE) {
        rTip = rTip - 5.5;
        endX = shaftEndAtTip(tipR, rTip, true);
        if (tipR.head() == Head.NONE) {
          // a circle at the tail on the right: the shaft stops 5 short of the lane, as on the left (SEQ-09 g-none)
          endX = rEdge - 5;
        }
      }
    } else if (rightIdx >= 0) {
      endX = rEdge - 1;
      if (leftIsSource) {
        endX = rEdge - 1;
      }
    }
    if (hasL) {
      if (levL > 0 && !leftIsSource) {
        lTip = lEdge + 1;
      }
      startX = shaftStartAtTip(tipL, lTip);
      if (tipL.marker() == Tip.Marker.CROSS) {
        lTip = lEdge + 12;
        startX = lTip;
      } else if (tipL.marker() == Tip.Marker.CIRCLE) {
        lTip = lTip + 5.5;
        startX = shaftStartAtTip(tipL, lTip);
        if (tipL.head() == Head.NONE) {
          startX = lEdge + 4;
        }
      }
    }
    if (leftIdx >= 0 && leftIsSource && levL > 0) {
      startX = Math.max(startX, lEdge);
    }
    if (rightIdx >= 0 && !leftIsSource && levR > 0 && !tailMarkerRight) {
      endX = rx - 6 + 5 * (levR - 1);
    }
    m.x1 = startX;
    m.x2 = endX;
    m.tipLeft = hasL ? lTip : Double.NaN;
    m.tipRight = hasR ? rTip : Double.NaN;
    m.leftTip = tipL;
    m.rightTip = tipR;
    m.ltr = ltr;
    m.markerL = tipL.marker();
    m.markerR = tipR.marker();
    m.lx = lx;
    m.rx = rx;
    // label
    placeLabel(m, lx, rx, ltr, levL, levR);
  }

  private static double shaftEndAtTip(Tip t, double tip, boolean right) {
    return switch (t.head()) {
      case FILLED -> tip - 4;
      case NONE -> tip;
      default -> tip + 1;
    };
  }

  private static double shaftStartAtTip(Tip t, double tip) {
    return switch (t.head()) {
      case FILLED -> tip + 4;
      case NONE -> tip;
      default -> tip - 1;
    };
  }

  private void placeLabel(Placed.Message m, double lx, double rx, boolean ltr, int levL, int levR) {
    double w = m.labelWidth;
    double x;
    if (m.incoming) {
      x = rx - 17 - w;
    } else if (m.outgoing) {
      x = lx + 7;
    } else if (ltr && m.leftTip != null && (m.leftTip.head() != Head.NONE || m.leftTip.marker() == Tip.Marker.CROSS)
        && !m.self) {
      // a head at both ends, or a cross at the tail (spec 21.3): the label clears the left end like a right-to-left
      // message
      x = lx + 17 + 5 * levL;
    } else if (ltr) {
      x = lx + 7 + (levL > 0 && m.item != null && m.srcLevel > 0 ? 5 * levL : 0);
    } else {
      x = lx + 17 + 5 * levL;
    }
    switch (align) {
      case "center" -> {
        double cl = lx + 5 * levL;
        double cr = levR > 0 ? rx - 5 + 5 * (levR - 1) : rx;
        x = (cl + cr) / 2 - w / 2;
      }
      case "right" -> {
        if (!m.incoming && !m.outgoing) {
          x = rx - (ltr ? 17 : 7) - w;
        }
      }
      case "direction" -> {
        if (!ltr && !m.reversedSpelling()) {
          x = rx - 7 - w;
          if (pad > 0 && m.number != null) {
            // under skinparam Padding the right-aligned number clears the bar edge and 4N more (decision 0100)
            x -= 5 * levR + 4 * pad;
          }
          }
      }
      default -> {
      }
    }
    if (defaultCenter && align.equals("left") && m.fromIndex >= 0 && m.toIndex >= 0) {
      x = (lx + rx - w) / 2;
    }
    m.labelWidth = w;
    if (m.number != null) {
      // skinparam Padding: the number moves right by twice it, the text after it by three times (corpus backport-ig)
      m.numberX = x + pad;
      m.labelX = x + 3 * pad;
    } else {
      m.labelX = x + pad;
    }
  }

  private void placeSelf(Placed.Message m, double x) {
    if (m.reversed) {
      // an active bar moves the whole loop and the label left by 5 per level (corpus comm-rest-request)
      double bar = 5 * m.srcLevel;
      m.x1 = x - 1 - bar;
      m.loopOut = x - 42 - bar;
      m.loopBack = x - 2 - bar;
      m.x2 = x - 2 - bar;
      m.tipRight = x - 2 - bar;
      m.tipLeft = Double.NaN;
      m.labelX = x - 7 - bar - m.labelWidth;
      m.numberX = m.labelX;
      m.lx = x;
      m.rx = x;
      m.ltr = false;
      m.selfLoopMaxX = x;
      return;
    }
    double x0 = m.srcLevel > 0 ? x + 5 * m.srcLevel : x;
    double out42 = 42 + 5 * Math.max(0, m.srcLevelAfter - m.srcLevel);
    double back = m.srcLevelAfter > 0 ? x + 5 * m.srcLevelAfter : x;
    if (m.srcLevelAfter < m.srcLevel) {
      back = m.srcLevelAfter > 0 ? x + 5 * m.srcLevelAfter : x;
    }
    m.x1 = x0;
    m.loopOut = x0 + out42;
    m.loopBack = m.srcLevelAfter < m.srcLevel ? back : back + 1;
    m.x2 = m.loopBack;
    m.tipRight = m.loopBack;
    m.tipLeft = Double.NaN;
    m.labelX = x0 + 7 + 5 * Math.max(0, m.srcLevelAfter - m.srcLevel);
    m.numberX = m.labelX;
    if (pad > 0) {
      // skinparam Padding on a self message: the number N right, the text 3N right (corpus patient-correction)
      m.numberX += pad;
      m.labelX += m.number != null ? 3 * pad : pad;
    }
    m.lx = x;
    m.rx = x;
    m.ltr = false;
    m.selfLoopMaxX = Math.max(m.loopOut, m.labelX + m.labelWidth);
  }

  private boolean noteTextLeft;

  private double noteX(NoteSpec ns) {
    if (!Double.isNaN(ns.fixedX)) {
      return ns.fixedX;
    }
    Placed.Head h1 = out.heads.get(ns.i1);
    Placed.Head h2 = out.heads.get(ns.i2);
    double wExact = noteFootprint(ns);
    switch (ns.item.position()) {
      case LEFT:
        return h1.x - 6 - wExact - (ns.level > 0 ? 0 : 0);
      case RIGHT: {
        double base = h1.x + 5;
        if (ns.level > 0) {
          base = h1.x + 5 * ns.level + 5;
        }
        if (ns.afterSelfLoop == 1) {
          base = h1.x + 55;
          if (ns.selfMsg != null && ns.selfMsg.rightTip.marker() == Tip.Marker.CROSS) {
            base += 5 * ns.selfMsg.srcLevel;
          }
          if (ns.selfMsg != null && ns.selfMsg.labelWidth > 0) {
            // a long label pushes the note: it starts 12 after the label (evidence: corpus notes after self messages)
            base = Math.max(base, ns.selfMsg.labelX + ns.selfMsg.labelWidth + 12);
          }
        }
        return base;
      }
      case ACROSS: {
        if (multiLane(ns)) {
          return (h1.x + h2.x) / 2 - multiWidth(ns) / 2;
        }
        return h1.x - 6.84;
      }
      default: {
        double mid = (h1.x + h2.x) / 2;
        if (multiLane(ns)) {
          return mid - multiWidth(ns) / 2;
        }
        return mid - wExact / 2 - 0.5;
      }
    }
  }

  /** How many frames around {@code f} start at lane {@code i}, as {@code f} does (each adds 25 to the clearance; spec 19.3). */
  private static int outerStarts(Placed.Frame f, int i) {
    int k = 0;
    for (Placed.Frame a = f.parent; a != null && a.minIndex >= i; a = a.parent) {
      k++;
    }
    return k;
  }

  /** How many frames around {@code f} end at lane {@code i}, as {@code f} does. */
  private static int outerEnds(Placed.Frame f, int i) {
    int k = 0;
    for (Placed.Frame a = f.parent; a != null && a.maxIndex <= i; a = a.parent) {
      k++;
    }
    return k;
  }

  /** Whether a note spans several lanes (over the first and the last, or across all of them). */
  private static boolean multiLane(NoteSpec ns) {
    Item.NotePosition p = ns.item.position();
    return ns.i2 > ns.i1 && (p == Item.NotePosition.OVER || p == Item.NotePosition.ACROSS);
  }

  /** The width a note over several lanes needs for its text alone (spec 19.2: the text plus 21). */
  private static double noteFootprint(NoteSpec ns) {
    return ns.tw + 20 + ns.extraWidth + ns.shadow;
  }

  private double textNeed(NoteSpec ns) {
    return noteFootprint(ns) + 1;
  }

  /** The heads-driven width of a note over lanes {@code i1} to {@code i2} when those lanes sit at {@code xa}, {@code xb}. */
  private double headsWidth(NoteSpec ns, double xa, double xb) {
    return xb + out.heads.get(ns.i2).width / 2 - (xa - out.heads.get(ns.i1).width / 2) - 10;
  }

  /** The heads-driven width with the lanes at their message-free spacing, heads 10 apart (spec 19.2). */
  private double naturalHeadsWidth(NoteSpec ns) {
    double span = 0;
    for (int j = ns.i1; j < ns.i2; j++) {
      span += out.heads.get(j).width / 2 + out.heads.get(j + 1).width / 2 + 10;
    }
    return span + (out.heads.get(ns.i1).width + out.heads.get(ns.i2).width) / 2 - 10;
  }

  /**
   * The interval a note over several lanes gives the frame around it (spec 19.3 rule 1): the note widened by 16 less
   * 5 per lane in between when the heads set its width, else by 21, and the heads item, which a note whose lanes are
   * named right to left does not have (corpus tewhatuora fhir-sdhr participate-sequence-pmsoptoff).
   */
  private double[] multiInterval(NoteSpec ns, double xa, double xb) {
    Placed.Head ha = out.heads.get(ns.i1);
    Placed.Head hb = out.heads.get(ns.i2);
    double wh = headsWidth(ns, xa, xb);
    double wt = textNeed(ns);
    boolean heads = headsDriven(ns, xa, xb);
    double nw = ns.reversed ? wt : Math.max(wh, wt);
    double np = heads ? 16 - 5 * (ns.i2 - ns.i1 - 1) : 21;
    double mid = (xa + xb) / 2;
    double l = mid - nw / 2 - np;
    double r = mid + nw / 2 + np;
    if (!ns.reversed) {
      l = Math.min(l, xa - ha.width / 2 - 16);
      r = Math.max(r, xb + hb.width / 2 + 16);
    }
    return new double[] {l, r};
  }

  /**
   * The least middle of the two end lanes for which a note over several lanes, at its natural width, sits where the
   * frame (or the margin) lets it (spec 19.3 rule 2, 19.4).
   */
  private double naturalCentreBound(NoteSpec ns) {
    double w0 = Math.max(naturalHeadsWidth(ns), textNeed(ns));
    boolean heads = naturalHeadsDriven(ns);
    int m = ns.i2 - ns.i1 - 1;
    if (ns.frame == null) {
      return (heads ? 10 - 5 * m : 15) + w0 / 2;
    }
    return 13 + 19 * ns.frame.level + (heads ? 16 - 5 * m : 21) + w0 / 2;
  }

  /** The (unrounded) width of a note over several lanes: the larger of the heads span less 10 and the text plus 21. */
  private double multiWidth(NoteSpec ns) {
    return multiWidth(ns, out.heads.get(ns.i1).x, out.heads.get(ns.i2).x);
  }

  private double multiWidth(NoteSpec ns, double xa, double xb) {
    return ns.reversed ? textNeed(ns) : Math.max(headsWidth(ns, xa, xb), textNeed(ns));
  }

  private boolean headsDriven(NoteSpec ns, double xa, double xb) {
    return !ns.reversed && headsWidth(ns, xa, xb) > textNeed(ns) + 0.5;
  }

  /** Whether the heads at their message-free spacing are wider than the text (spec 19.2: the note's {@code W0}). */
  private boolean naturalHeadsDriven(NoteSpec ns) {
    return !ns.reversed && naturalHeadsWidth(ns) > textNeed(ns) + 0.5;
  }

  /** Whether the heads, not the text, give a note over several lanes its width. */
  private boolean headsDriven(NoteSpec ns) {
    return !ns.reversed && headsWidth(ns, out.heads.get(ns.i1).x, out.heads.get(ns.i2).x) > textNeed(ns) + 0.5;
  }

  private Placed.Note placeNote(NoteSpec ns) {
    double x = noteX(ns);
    double w = ns.w;
    double wide = -1;
    if (multiLane(ns) && headsDriven(ns)) {
      // the width is the heads span less 10, rounded down (spec 19.3)
      wide = Math.floor(headsWidth(ns, out.heads.get(ns.i1).x, out.heads.get(ns.i2).x));
      w = wide;
    } else if (ns.item.position() == Item.NotePosition.ACROSS && !multiLane(ns)) {
      w = Math.max(w, out.heads.get(ns.i2).x + 6.44 - x);
    }
    String shape = ns.asNote ? "note"
        : ns.item.kind() == Item.NoteKind.HNOTE ? "hnote" : ns.item.kind() == Item.NoteKind.RNOTE ? "rnote" : "note";
    double textX = x + (shape.equals("hnote") ? 12 : shape.equals("rnote") ? 4 : 6 + ns.textInset);
    if (wide > 0 && !noteTextLeft) {
      // a box widened by the heads keeps its text where the box of the text's own width would be (decision 0120)
      double narrow = noteFootprint(ns);
      textX = (out.heads.get(ns.i1).x + out.heads.get(ns.i2).x) / 2 - narrow / 2 - 0.5 + (shape.equals("hnote") ? 12 : shape.equals("rnote") ? 4 : 6 + ns.textInset);
    }
    double textY = ns.y + (shape.equals("note") ? 5 + pad : 4);
    out.noteSeq.put(ns.item, ns.seq);
    return new Placed.Note(ns.item, x, ns.y, w, ns.h, new Placed.Block(ns.text, textX, textY), textX, textY, shape,
        ns.item.position() == Item.NotePosition.LEFT);
  }

  /** Small replacement for java.util.Collections to keep imports tidy. */
  private static final class Collections2 {
    static int min(List<Integer> l) {
      int m = Integer.MAX_VALUE;
      for (int i : l) {
        m = Math.min(m, i);
      }
      return m;
    }

    static int max(List<Integer> l) {
      int m = Integer.MIN_VALUE;
      for (int i : l) {
        m = Math.max(m, i);
      }
      return m;
    }
  }

  /** The oracle's name for a participant id: letters, digits, underscore, space, dot and hyphen stay; everything else becomes a dot. */
  static String qualifiedName(String id) {
    StringBuilder b = new StringBuilder();
    id.codePoints().forEach(c -> b.append(c < 128 && (Character.isLetterOrDigit(c) || "_ .-".indexOf(c) >= 0) ? (char) c : '.'));
    return b.toString();
  }

  /**
   * The lines of a block with their common indentation removed; what indentation is left counts a tab as eight
   * spaces (evidence: tab-indented notes in the corpus, a deeper line keeps the difference).
   */
  static String dedent(List<String> lines) {
    // the cut is the smallest indentation in characters (a tab counts one, corpus davinci-epdx credential-consent-flow)
    int minInd = Integer.MAX_VALUE;
    for (String l : lines) {
      if (l.isBlank()) {
        continue;
      }
      int k = 0;
      while (k < l.length() && (l.charAt(k) == ' ' || l.charAt(k) == '\t')) {
        k++;
      }
      minInd = Math.min(minInd, k);
    }
    int cut = minInd == Integer.MAX_VALUE ? 0 : minInd;
    StringBuilder sb = new StringBuilder();
    for (int n = 0; n < lines.size(); n++) {
      String l = lines.get(n);
      int k = 0;
      while (k < l.length() && (l.charAt(k) == ' ' || l.charAt(k) == '\t')) {
        k++;
      }
      String rest = l.substring(Math.min(cut, k));
      int ws = 0;
      while (ws < rest.length() && (rest.charAt(ws) == ' ' || rest.charAt(ws) == '\t')) {
        ws++;
      }
      if (n > 0) {
        sb.append('\n');
      }
      if (!rest.isEmpty() && rest.chars().allMatch(c -> c == '\t')) {
        sb.append(SeqText.NOTE_TABS);
      }
      sb.append(rest.substring(0, ws).replace("\t", "        ")).append(rest.substring(ws));
    }
    return sb.toString();
  }
}
