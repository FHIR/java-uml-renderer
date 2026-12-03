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
package org.hl7.fhir.uml.graph.state;

import java.util.List;
import java.util.Map;
import org.hl7.fhir.uml.graph.Directive;
import org.hl7.fhir.uml.graph.HideShow;

/**
 * A parsed state diagram (docs/spec/state.md). Immutable.
 *
 * @param states      every state in order of first appearance
 * @param transitions transitions in source order
 * @param notes       notes in source order
 * @param directives  shared statements (title, legend, skinparam, scale, ...) in source order
 * @param visibility  {@code hide} and {@code show} statements in source order
 * @param leftToRight {@code left to right direction}
 * @param pragmas     pragmas from the preprocessor
 */
public record StateDiagram(List<State> states, List<Transition> transitions, List<StateNote> notes,
    List<Directive> directives, List<HideShow> visibility, boolean leftToRight, Map<String, String> pragmas) {

  public StateDiagram {
    states = List.copyOf(states);
    transitions = List.copyOf(transitions);
    notes = List.copyOf(notes);
    directives = List.copyOf(directives);
    visibility = List.copyOf(visibility);
    pragmas = Map.copyOf(pragmas);
  }

  /** The state with this id, or null. */
  public State state(String id) {
    for (State s : states) {
      if (s.id().equals(id)) {
        return s;
      }
    }
    return null;
  }

  /** True when {@code hide empty description} is in force (the last such statement wins). */
  public boolean hideEmptyDescription() {
    boolean hide = false;
    for (HideShow h : visibility) {
      if (h.isEmptyDescription()) {
        hide = h.action() == HideShow.Action.HIDE;
      }
    }
    return hide;
  }
}
