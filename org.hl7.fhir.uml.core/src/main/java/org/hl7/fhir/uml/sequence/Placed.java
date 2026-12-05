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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.hl7.fhir.uml.text.TextLayout;

/**
 * The positioned sequence diagram: the output of {@link SequenceLayout}, the input of {@link SequenceDrawing}.
 * Everything is in body coordinates (margin included). Nothing here carries style; colours given in the source travel
 * as text and the drawing resolves them.
 */
final class Placed {

  /** A line of plain text laid out as a block, with the block's top-left corner. */
  record Block(TextLayout layout, double x, double y) {
  }

  /** One participant: head, lifeline and tail. */
  static final class Head {
    int index;
    /** A stick figure in a theme that leaves actors no margin (plain): the head does not take the shift. */
    boolean flat;
    Participant participant;
    ParticipantKind kind;
    /** Width of the head, left edge, top of the head, height of the head. */
    double width;
    double height;
    double left;
    double top;
    /** Lifeline x. */
    double x;
    /** Where the lifeline starts and ends. */
    double lifeStart;
    /** A creation at the start of an activation places its head at the leading edge of the bar. */
    double createdHeadShift;
    double lifeEnd;
    /** Top of the tail. */
    double tailTop;
    boolean tail;
    boolean hasTail;
    /** The name block, in layout coordinates (drawn at head and tail by the drawing code). */
    TextLayout name;
    double nameWidth;
    int trailingBlank;
    String plainName;
    String tooltip;
    /** Gaps in the lifeline (delays): {start, end} pairs. */
    final List<double[]> cuts = new ArrayList<>();
    int sourceLine;
    String stereotype;
    boolean destroyed;
    double destroyY;
    /** Where the lifeline of a destroyed participant ends: 8 below the cursor at the destroy (decision 1323). */
    double destroyEnd;
  }

  record Bar(int index, int level, double x, double y1, double y2, String color) {
  }

  /** The cross of a destroyed participant. */
  record Cross(double x, double y) {
  }

  /** A message with its geometry. {@code x1,x2} are the shaft's ends; the heads are drawn at the tips. */
  static final class Message {
    int fromIndex = -1;
    int toIndex = -1;
    Item.Message item;
    double y;
    /** The shaft the message has alone in its row (decision 1323). */
    double rowM;
    double x1;
    double x2;
    /** Tips: x of the head tip at the left end and at the right end (NaN when there is none). */
    double tipLeft = Double.NaN;
    double tipRight = Double.NaN;
    Tip leftTip = Tip.NONE;
    Tip rightTip = Tip.NONE;
    boolean self;
    boolean selfLeft;
    boolean dotted;
    boolean hidden;
    String color;
    Block label;
    /** The autonumber run and its x. */
    String number;
    double numberX;
    double numberY;
    double numberWidth;
    boolean numberBold = true;
    String numberColor;
    int sourceLine;
    /** Position in the walk over the items, the order the reference output writes elements in. */
    int seq;
    /** Self message: out line end and return end x; drop. */
    double loopOut;
    double loopBack;
    double drop = 13;
    boolean stub;
    String idFrom;
    String idTo;
    int srcLevel;
    int srcLevelAfter;
    /** A bar was opened on the sender right after this self message (its loop and label already moved). */
    boolean barOpenedAfter;
    /** The message sits inside a group frame. */
    boolean inFrame;
    /** The innermost frame holding the message, or null. */
    Frame frame;
    int dstLevel;
    /** The deepest bar level that was opened and closed on the sender's lane before this message. */
    int endedLevel;
    boolean createdTarget;
    double labelWidth;
    double labelHeight;
    double labelX;
    double selfNeed;
    boolean incoming;
    /** Previous target for a chain of parallel incoming arrows. */
    int incomingFrom = -1;
    boolean outgoing;
    boolean ltr;
    double lx;
    double rx;
    double shaftLeftBase;
    Tip.Marker markerL = Tip.Marker.NONE;
    Tip.Marker markerR = Tip.Marker.NONE;
    double selfLoopMaxX;
    /** The label hangs under the shaft (responseMessageBelowArrow with a reversed arrow). */
    boolean below;
    /** The label is {@code ..text..}: its text sits between two short dotted rules. */
    boolean ruleLabel;
    boolean reversed;

    boolean reversedSpelling() {
      return reversed;
    }
  }

  record Note(Item.Note item, double x, double y, double width, double height, Block text, double textX, double textY,
      String shape, boolean leftSide) {
  }

  /** A frame (group). */
  static final class Frame {
    Item.Group item;
    double x1;
    double x2;
    double y1;
    double y2;
    double tabWidth;
    double tabHeight;
    double labelPadding;
    Block tabText;
    Block label;
    final List<double[]> elseLines = new ArrayList<>();
    final List<Block> elseTexts = new ArrayList<>();
    final List<Integer> elseSeq = new ArrayList<>();
    int level;
    Frame parent;
    final List<Frame> children = new ArrayList<>();
    final List<Object> contents = new ArrayList<>();
    /** First lanes of adjacent pairs widened by a label in this frame. */
    final Set<Integer> widenedPairs = new HashSet<>();
    int minIndex = Integer.MAX_VALUE;
    int maxIndex = -1;
    boolean degenerate;
    /** This nested frame holds only a delay or nothing and has no lane requirements of its own. */
    boolean laneFree;
    int sourceLine;
    /** Position in the walk over the items, the order the reference output writes elements in. */
    int seq;
  }

  static final class Ref {
    Item.Ref item;
    double x1;
    double x2;
    double y1;
    double y2;
    Block text;
    int index1;
    int index2;
    double minWidth;
    double textWidth;
    int sourceLine;
    /** Position in the walk over the items, the order the reference output writes elements in. */
    int seq;
  }

  static final class Divider {
    Item.Divider item;
    double y;
    double boxWidth;
    double boxHeight;
    Block text;
    int sourceLine;
    /** Position in the walk over the items, the order the reference output writes elements in. */
    int seq;
    double boxX;
  }

  /** A teoz anchor arrow: a vertical double arrow between two anchored messages, label to its right. */
  static final class AnchorSpan {
    Message from;
    Message to;
    Block text;
    int sourceLine;

    /** The shaft of an anchored message: a self message's loop starts 2.5 above it (decision 1323). */
    private static double shaft(Message m) {
      return m.y + (m.self ? 2.5 : 0);
    }

    double y1() {
      return shaft(from) + 2;
    }

    double y2() {
      return shaft(to) - 2;
    }

    /** The arrow's x: the mean of the four ends, a self message ending 50 right of its lifeline. */
    double x(List<Head> heads) {
      double sum = 0;
      int n = 0;
      for (Message m : new Message[] {from, to}) {
        for (int k = 0; k < 2; k++) {
          int i = k == 0 ? m.fromIndex : m.toIndex;
          if (i >= 0 && i < heads.size()) {
            sum += heads.get(i).x + (m.self && k == 1 ? 50 : 0);
            n++;
          }
        }
      }
      return n == 0 ? Double.NaN : sum / n;
    }
  }

  static final class Delay {
    Item.Delay item;
    double y1;
    double y2;
    Block text;
    double textWidth;
    int sourceLine;
    /** Position in the walk over the items, the order the reference output writes elements in. */
    int seq;
  }

  static final class BoxFrame {
    Box box;
    int index;
    double x1;
    double x2;
    /** Right edge from the heads and the title alone; self message labels widen the box but not the canvas. */
    double x2Heads;
    double y1;
    double y2;
    Block title;
    int level;
    int first = Integer.MAX_VALUE;
    int last = -1;
  }

  /** The pitch of the banner's monospace lines (SEQ-33: 74.844 high for six lines). */
  static final double BANNER_LINE = 11.6406;

  record Banner(List<String> lines, double width, double height) {
  }

  final List<Head> heads = new ArrayList<>();
  final List<Bar> bars = new ArrayList<>();
  final List<Cross> crosses = new ArrayList<>();
  final List<Message> messages = new ArrayList<>();
  final List<Note> notes = new ArrayList<>();
  final List<Frame> frames = new ArrayList<>();
  final List<Ref> refs = new ArrayList<>();
  final List<Divider> dividers = new ArrayList<>();
  final List<Delay> delays = new ArrayList<>();
  final List<AnchorSpan> anchorSpans = new ArrayList<>();
  final List<BoxFrame> boxes = new ArrayList<>();
  /** Page boundary marks: y values of dashed page separators. */
  final List<double[]> pageLines = new ArrayList<>();
  Banner banner;
  /** Right-most x of anything drawn, and the bottom; the canvas is derived from them. */
  double maxX;
  boolean wrapped;
  boolean footbox;
  boolean responseBelow;
  double maxY;
  double lifeEnd;
  boolean lowestIsTail;
  /** {@code skinparam Padding} (see SequenceLayout). */
  double pad;
  /** The padding of participant heads (the theme\'s unless {@code Padding} is set). */
  double headPad;
  /** The padding a theme gives a stick figure (plain: 0.5) and the {@code Padding} skinparam alone. */
  double actorThemePad;
  double actorSkinPad;
  /** The right edge of the right-most head and the extra margin a theme leaves after it. */
  double headsRight;
  double headRightMargin;
  /** Drawn tail height minus the height furniture below the body counts (figures and cylinders count less). */
  double tailSlack;
  /** Creation order of all drawn items for the draw pass. */
  final List<Object> order = new ArrayList<>();
  /** Walk position of each note, by the identity of its source item. */
  final java.util.Map<Item.Note, Integer> noteSeq = new java.util.IdentityHashMap<>();
}
