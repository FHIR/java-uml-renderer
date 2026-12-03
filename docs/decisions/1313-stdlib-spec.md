# 1313 Standard library: interpret the bundled library, expansion origins, material source

Date: 2026-12-03. Work package: WP-5.6, spec session. Evidence: [docs/spec/stdlib.md](../spec/stdlib.md) and the cases
`testdata/features/preproc/PRE-11-*`, `PRE-12-*`. Items marked **owner** need confirmation before implementation starts.

## Decisions

1. **Interpret the library, do not pre-expand it.** The preprocessor gets the PRE-12 subset (spec section 3) and bundles the
   upstream `Archimate.puml`, `themes/` and (optional) sequence support verbatim. Evidence: a model of the subset written only from
   oracle observations expands the pinned clone so that the oracle renders both corpus files and six feature cases identically to the
   stored official SVG, and the oracle's own library renders identically to the clone for all 61 element macros (both shape
   modes), all 75 relationship macros and the five themes. A table of pre-expanded macros would have to be regenerated per library
   release; the interpreter is a few hundred lines. The subset stays closed (decision 1300 D8): `!while`, `!foreach`, `!local`,
   `!assert`, `!definelong` with arguments, other built-ins, `!theme ... from <lib>` are error issues naming the statement.
2. **Origin of expanded lines.** Every line a procedure or function call produces takes the file and line of the **call**, as
   `!definelong` already does (PRE-06). Lines of a library file outside any macro keep the library file and their own line. An
   error inside a macro body is reported at the call line. The oracle reports such errors at the library line, which the runner
   maps to line 0; T0 does not compare lines, and the author's line is the useful one.
3. **Expansion rules that differ from today's `!define` handling:** substituted values are not scanned again for `$names`;
   a parameter default is evaluated when the procedure is defined and a body variable when it is called; quoted and unquoted
   procedures read arguments differently (spec 3.2); `%n()` expands to the two characters `\n`. Spec 3.2 and the cases
   `PRE-12-string-literals`, `PRE-12-variables` are the tests. The existing 10-fold rescan of `!define` values (decision 0008)
   stays for `!define` only.
4. **Unknown library and file.** `<lib/file>` is resolved case-insensitively, extension optional, sub-directories allowed, as
   the oracle does (spec section 2). A library we do not bundle (`C4`, `tupadr3`, `awslib`, ...) and an unknown file are error
   issues on the include line naming the library or the path, no image. C4 stays an accepted loss (decision 1300).
5. **`%version()` and `ArchimateVersion()`.** `%version()` returns a constant equal to the oracle pin (`1.2026.10`), updated with
   it. `ArchimateVersion()` returns whatever the bundled file says (`3.2.1` in the v3.2.3 clone; the oracle's library says
   `3.2.2`): the one visible difference found, no corpus file shows it, and the bundle stays verbatim.
6. **Material is implemented natively, not through macro text.** `<material/common>` switches on the `MA_<ICON>` family;
   `<material/<icon>>` makes the icon known (sprite `ma_<icon>` plus the macro). The macro builds a description element; the
   layout rules are spec 5.2. The icon is drawn as an `<image>` whose `href` is an SVG data URI, with the oracle's integer
   `width`/`height` (`round(51.692 x scale)`), so shape-colour sets and sizes agree and no AWT is needed.
7. **Material source: owner.** The oracle's `material` names are the community Material Design Icons names (`key_variant`,
   `qrcode`, `ruler`; hyphens as underscores), not Google's (`vpn_key`, `qr_code`, `straighten` are rejected by the oracle).
   Decision 1300 section 3 and D13 name `google/material-design-icons` as the source; with it the names used by the corpus do
   not exist. Proposed change: replace that source with the `MaterialDesign-SVG` icons of Templarian/Pictogrammers (icons under
   Apache 2.0 per its `LICENSE`, "Pictogrammers Free License", which has no copyright line; the owner confirms the licence text and
   the pinned release), keeping everything else in section 3 and 4 of decision 1300. Until decided, steps 1 and 2 of the order in
   spec section 6 can proceed; step 3 can start with only the four corpus icons.

## Consequences

- WP-5.6 is split as in spec section 6; steps 1 and 2 repair `overall-process` and `Functionaliteiten` at T0, step 3 the three
  smart-trust files.
- `THIRD-PARTY-NOTICES.md` gets the full text of the Archimate-PlantUML MIT licence in step 2 and the icon licence in step 3.
- Feature expectations: `expected-preproc.pending.txt` for the nine positive PRE-12 cases (renamed to `expected-preproc.txt` when
  the subset is built) follows decision 2 above; the four
  `expected-lines.txt` files of the PRE-11 archimate cases record the expansion without origins.
