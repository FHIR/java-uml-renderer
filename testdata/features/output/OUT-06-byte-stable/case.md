# OUT-06 Byte-stable output

Hand-written expectations, no oracle output (see OUT-01 `case.md`). One display list with awkward
numbers: 1.0 is written `1`; 0.1 + 0.2 is written `0.3`; -0.0004 is written `0` (never `-0`);
1234.56789 is written `1234.568`; 2.0006 is written `2.001`. At most three decimals, trailing zeros
removed, never an exponent, never locale dependent. The test also writes the list several times, builds
it through different collection types, and requires identical bytes. Ids come from the caller; the writer
adds no random or time-based ids.
