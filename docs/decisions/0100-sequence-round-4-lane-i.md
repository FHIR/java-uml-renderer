# 0100 Sequence round 4, lane I: padding, dividers, refs, group frames

Status: provisional (evidence from stored official SVGs only).

## Rules adopted

- `skinparam Padding N`: group tab grows by 2N in width and height, tab text, secondary label and
  else text move by N; the first branch of a group always adds 2N; the group end pad is removed;
  message numbers move +N (self messages +2N); the title text moves +N and the body +2N.
- A frame holding a divider starts 16 left of its lowest head centre minus half width.
- A ref over one head starts 2 inside the head edge; head-bound refs do not widen the canvas.
- Box canvas margin is 6 (was 6.1).
- Else lines and text are written in flow order, at the branch's source line.
- Group labels of 14 px or more push the header 1.098 down.
- The next lifeline stays outside a wide group frame (tab, label and else text widths plus 25 per
  nested ancestor ending at the same lifeline).
- Translucent group body strokes keep the alpha text (`#RGB` expanded to `#RRGGBB` first).

## Result

Corpus sequence: T1 744 to 757, T2 585 to 612. No tier drops against the baseline.

## Not done

Sprites in labels (patient_journey_overview), box titles under `Padding` (ehealthsuisse),
reversed self message label with a bar (tried, no gain), autoactivate bar offsets, notes over two
participants (lane J).
