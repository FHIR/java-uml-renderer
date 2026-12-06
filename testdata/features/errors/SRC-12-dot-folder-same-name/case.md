# SRC-12-dot-folder-same-name

Blocks named `./x` and `x`: a `.` folder segment is dropped, so both have the flat name `x` and the second wins. One
file, `x.svg`, holding the second block (`m2p1`); the oracle writes both blocks to the same file. Guards the flat-name
derivation against `._x` or a kept `.` segment. Recorded with PlantUML 1.2026.10 on 2026-12-06. See spec/image-names.md section 8.6
and decisions 1427 (item 4) and 1431.
