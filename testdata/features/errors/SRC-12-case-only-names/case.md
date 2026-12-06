# SRC-12-case-only-names

Three blocks named `Flow`, `flow`, `Flow`: names that differ only in case clash, and the last image wins. One file,
`Flow.svg`, holding the third block (`m3p1`). The first and last spellings agree on purpose, so the stored output does
not depend on whether the reference host's volume ignores case: there the oracle keeps the first spelling with the last
content, which equals ours. Recorded on macOS (a volume that ignores case) with PlantUML 1.2026.10 on 2026-12-06. See spec/image-names.md section 8.6
and decisions 1427 (item 3) and 1431.
