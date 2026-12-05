# 1414 Owner answers after the M7 hardening round

Date: 2026-12-05. Owner answers to the 18 questions of [decision 1409](1409-m7-hardening-round-status.md#owner-decisions-needed).

## Decisions

**Layout budget and limits**

1. **Description, state and legacy-activity diagrams rendered directly fail with the budget error, as class diagrams
   do.** They produce no image. Their parsers, and the probes that run before the class parse, poll the block
   deadline.
2. **The class and object id length limit gets its own `Limits` field.** Its default value is unchanged (4 Mi
   characters).
3. **When the description parser errs and the class parser then fails on a size limit, the limit failure is
   reported**, as it already is on the activity fallback.

**Cross-platform**

4. **The owner starts the Linux and Windows corpus runs after the next agent pass.** That pass fixes item 18 first.
5. **Linux CI is fixed during the cross-platform work, not now.** Until then, every font-dependent test that fails
   logs the measurements it saw next to the ones it expected. That covers the text, the font, the measured width,
   height and ascent, and the host fingerprint. The CI log becomes the starting evidence. The tests are not skipped
   and their expectations are not changed.
6. **The committed baseline records full platform information.** That means OS name and version, architecture, Java
   vendor and version, the oracle version and fonts, and the host id. A same-host `merge_scorecards.py --approve`
   writes it. Per-host baselines carry the same fields and are still reviewed by the owners before they are
   committed.

**T3**

7. **The T3 near-miss band is narrowed.** The one observed drift is explained and fixed. The new width is set from the
   evidence and recorded.

**Built-in font metrics**

8. **The library API is enough for the first release.** The CLI exposes built-in font metrics, the `Limits` settings
   and a fixed clock.
9. **No additional faces or scripts.**
10. **Built-in mode stays a diagnostic**, with no oracle-parity target.
11. **The POM's `<licenses>` lists the licences of the bundled data** (DejaVu/Bitstream Vera, OFL-1.1, Apache-2.0,
    MIT), alongside the project's MIT licence.

**Hand-over and licences**

12. **Short functional error messages may equal the oracle's text** (for example `Syntax Error?`). IG authors and
    tooling may match on them, and two-word phrases carry no expression. Longer messages are reworded in our own
    words. Amend spec/errors.md and decisions 1328 and 1332 to say so.
13. **The crash-report SVG `testdata/features/activity/ACT-04-switch/official/i.svg` is replaced** with the error status
    only. No committed file names the reference tool's internal classes.
14. **`SvgPath` and `SpriteSvg` are renamed** to names of our own. Update the disclosure.
15. **The seven probe-only `@start` kind entries and the three standard-library names are kept** as disclosed.
16. **The licence questions are deferred** to the owners' licence analysis. This covers
    [licences.md](../handover/licences.md#open-questions): D12, the font licences, brand logos, Apache-2.0 attribution
    inside community icons, committed oracle output, corpus licensing, and the verbatim Archimate files.

**User documentation**

17. **User documentation:**
    - Run a spec session on the image-name clash.
    - D10 is confirmed: Salt, C4 and URL includes are accepted losses.
    - The guide stays in the repository (`docs/user/`) for now.
    - Plan §10's definition of done requires updating `docs/user/` when supported syntax or known differences change.

**Cross-host comparator**

18. **Fix the residual gaps of `compare_hosts.py` and `merge_scorecards.py`** listed in
    [1413](1413-preserve-parser-limits-and-validate-gate-evidence.md#known-residual-gaps-after-the-fifth-review-round)
    before the owners run the cross-host gate.
