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

import java.util.List;
import java.util.Objects;

import org.hl7.fhir.uml.source.SourceLine;

/**
 * One thing that happens down the page, in source order. Groups hold their own items, so the list in
 * {@link SequenceDiagram#items()} is a tree. All text is raw (Creole, links and {@code \n} are left to the text
 * package); colours keep their {@code #} spelling and are known to be valid.
 */
public sealed interface Item {

  /** The line the item was written on. */
  SourceLine source();

  /**
   * A message.
   *
   * @param from      sender participant id, or null when that end is not a participant
   * @param to        receiver participant id, or null
   * @param fromEnd   what the sender end is attached to
   * @param toEnd     what the receiver end is attached to
   * @param fromTip   head and marker at the sender end ({@code <->}, {@code o->})
   * @param toTip     head and marker at the receiver end
   * @param dotted    two or more dashes, or {@code [dashed]} / {@code [dotted]}
   * @param color     raw arrow colour, or null
   * @param bold      {@code [bold]}
   * @param hidden    {@code [hidden]}: keeps its row, draws nothing
   * @param reversed  written with the head at the left ({@code B <- A}); sender and receiver are already swapped
   * @param label     raw label after the first colon, or null when absent or empty
   * @param shortcuts activation shortcuts in written order
   * @param parallel  started with {@code &}: same row as the previous message
   * @param anchor    teoz anchor name written before the message ({@code {start} A -> B}), or null
   */
  record Message(String from, String to, End fromEnd, End toEnd, Tip fromTip, Tip toTip, boolean dotted, String color,
      boolean bold, boolean hidden, boolean reversed, String label, List<Shortcut> shortcuts, boolean parallel,
      String anchor, SourceLine source) implements Item {
    public Message {
      shortcuts = List.copyOf(shortcuts);
    }

    /** True when sender and receiver are the same participant. */
    public boolean isSelf() {
      return from != null && from.equals(to);
    }
  }

  /** A teoz anchor arrow {@code {a} <-> {b} : label}. */
  record AnchorArrow(String fromAnchor, String toAnchor, String label, SourceLine source) implements Item {
  }

  /**
   * {@code activate}, {@code deactivate}, {@code destroy} or {@code create}.
   *
   * @param participant the participant id
   * @param color       raw bar colour of {@code activate X #colour}, or null
   */
  record Lifecycle(LifecycleAction action, String participant, String color, SourceLine source) implements Item {
  }

  /** {@code return [label]}. */
  record Return(String label, SourceLine source) implements Item {
  }

  /** The kind of note. */
  enum NoteKind {
    NOTE, HNOTE, RNOTE
  }

  /** Where a note sits. */
  enum NotePosition {
    LEFT, RIGHT, OVER, ACROSS
  }

  /**
   * A note.
   *
   * @param participants ids named after the position; empty for {@code across} and for the short form
   * @param shortForm    {@code note right : text} with no participant: beside the previous message
   * @param color        raw colour, or null
   * @param stereotype  raw {@code <<name>>} text after the position, or null
   * @param text         the lines (a one-line note has one); a blank line inside a block is an empty string
   * @param sameRow      started with {@code &} or {@code /}: on the row of the previous note or message
   * @param legacySlash  started with {@code /} (the oracle draws a deprecation banner)
   */
  record Note(NoteKind kind, NotePosition position, List<String> participants, boolean shortForm, String color,
      String stereotype, List<String> text, boolean sameRow, boolean legacySlash, SourceLine source) implements Item {
    public Note {
      participants = List.copyOf(participants);
      text = List.copyOf(text);
    }
  }

  /** One branch of a group: the first has the group's own condition, later ones come from {@code else}. */
  record Branch(String condition, List<Item> items, SourceLine source, String color) {
    public Branch {
      items = List.copyOf(items);
    }

    public Branch(String condition, List<Item> items, SourceLine source) {
      this(condition, items, source, null);
    }
  }

  /** The keyword of a group. */
  enum GroupKind {
    ALT, OPT, LOOP, GROUP, PAR, BREAK, CRITICAL
  }

  /**
   * A frame. For every kind but {@code group} the keyword is the tab text and the title is the label; for
   * {@code group} the title is the tab text and the bracketed part the label.
   *
   * @param tabText text in the tab, raw (empty for a degenerate title)
   * @param label   the text drawn between {@code [ ]} after the tab, raw ({@code [[link]]} keeps its markup), or null
   * @param color   raw colour (frame body for most kinds, tab for {@code group#c}), or null
   * @param tabColor whether the colour fills the tab (written attached to the keyword) rather than the frame body
   * @param branches at least one; a branch with a null condition is the main one
   */
  record Group(GroupKind kind, String tabText, String label, String color, boolean tabColor, List<Branch> branches,
      SourceLine source)
      implements Item {
    public Group {
      Objects.requireNonNull(kind, "kind");
      branches = List.copyOf(branches);
    }
  }

  /** {@code ref over A, B : text} or the block form. */
  record Ref(List<String> participants, List<String> text, SourceLine source) implements Item {
    public Ref {
      participants = List.copyOf(participants);
      text = List.copyOf(text);
    }
  }

  /**
   * {@code == text ==}; the text is null for {@code ====}. {@code trailingSpace} is true when blanks sit between the
   * text and the closing {@code ==}; they widen the box by one space (corpus).
   */
  record Divider(String text, boolean trailingSpace, SourceLine source) implements Item {
  }

  /** {@code ...} or {@code ... text ...}; the text is null when absent. */
  record Delay(String text, SourceLine source) implements Item {
  }

  /** {@code |||} (25) or {@code ||N||}. */
  record Spacing(int pixels, SourceLine source) implements Item {
  }

  /** What an {@code autonumber} line does. */
  enum AutoNumberMode {
    START, STOP, RESUME, INC
  }

  /**
   * An {@code autonumber} line.
   *
   * @param start the start value as written ({@code 10}, or {@code 1.1.1} for multi-level), or null
   * @param step  the step, or null
   * @param format the format text without quotes (tags kept), or null
   * @param level the letter after {@code inc}, or null
   */
  record AutoNumber(AutoNumberMode mode, String start, Integer step, String format, String level, SourceLine source)
      implements Item {
  }

  /** {@code autoactivate on} / {@code off}. */
  record AutoActivate(boolean on, SourceLine source) implements Item {
  }

  /** {@code newpage [title]}; the title is null when absent. */
  record NewPage(String title, SourceLine source) implements Item {
  }
}
