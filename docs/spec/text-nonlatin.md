# Non-Latin and non-ASCII text (TXT-13)

Status: measured 2026-12-03 on the pinned oracle (PlantUML 1.2026.10, Smetana layout, SANDBOX profile, SVG without
metadata, macOS, Java 21, 1,447 fonts; see each `oracle.json`). Written for WP-5.5; implemented 2026-12-03 (section 14.1). This describes what the output looks
like, not how it is produced. Probes are the feature cases `testdata/features/text/TXT-13-<slug>/`, cited as
`13/<slug>` (source `case.puml`, output `official/case.svg`); a few facts come from scratch probes that are not
committed and are marked `scratch`. Related: [defaults.md](defaults.md) section 2 (measurement), [creole-tables.md](creole-tables.md),
[sequence.md](sequence.md) (wrapping, SEQ-35), [sprites.md](sprites.md), [oracle-svg-structure.md](oracle-svg-structure.md).

Conventions: lengths are SVG user units (px); "tl" is the `textLength` the oracle writes; "JDK" means
`java.awt.Font("SansSerif" | "Monospaced" | "Serif" | the named font)` with a fractional-metrics `FontRenderContext`,
the measurement `JdkTextMeasurer` uses. A "text run" is one `<text>` element.

## 1. Headlines

1. **Non-Latin text needs almost no special measurement code on the probe machine.** For 3,777 text runs with a
   non-ASCII character in the 323 non-ASCII corpus files, plus 200 more in the TXT-13 cases, the JDK width equals the
   oracle's `textLength` (within 0.01) for every run except those holding the characters of section 3.2 (two corpus
   runs, both with U+FE0F). The JDK and the oracle use the same
   physical fonts on the same machine, including the font fallback for scripts the first font lacks. Decision 0011's
   "non-Latin is not calibrated" and defaults.md's "characters outside Latin measure 1 em" are both too coarse: the CJK
   ideographs, kana, `→ ← — … ═ ─ │ ⚠ ★ ♥` measure 1 em (13.0 at 13 px), but accented Latin, Cyrillic, Greek, Hebrew,
   Arabic, Thai and Devanagari measure by glyph, and emoji measure 17.0 (1.308 em).
2. **The remaining non-Latin failures are not measurement.** They are source rewrites (`–` is `-`), blank handling (NBSP),
   guillemet conversion (`<<x>>` becomes `«x»`), zero-width characters, and the shape of a few element titles (section 11).
3. Order is logical order; there is no bidi reordering, no shaping attribute, no `direction`, no `unicode-bidi`, and no
   per-script `font-family` in the output (sections 6, 8).
4. Line height does not depend on the script (section 9).

## 2. What fails in the scored corpus

The 323 rendered corpus files that contain a non-ASCII character in the source: 82 miss T1 or T2 in the baseline.
Re-running the comparator on the stored output (nothing re-rendered) gives these causes. Only the first two groups are
text causes; the rest are listed so nobody re-attributes them to TXT-13.

| Group | Files | Tier | Cause | Spec |
|---|---|---|---|---|
| NBSP runs and blank rows | `IHE/pharm-mm`: actors-transactions-dispense, actors-transactions-prescription, arch1-central-rx-system, arch2-pull, arch3-push, actors-example-central-rx-system; `IHE/pharm-supply` actors-transactions; `hl7ch/ch-vacd` ig-dependencies; `hl7-eu/cancer-common` CancerModel (text now equal; T1 still fails on a `!theme vibrant` fill colour); `medizininformatik-initiative/kerndatensatz-dokument` Informationsmodell, Paketabhaengigkeiten (already passing T1 in the baseline: their text sets were equal, so this row listed them wrongly); `hl7-eu/imaging-r4`, `imaging-r5` example-structured-findings (found fixed by the same change) | T1 (object text differs by leading, trailing or whole-blank NBSP) | agent labels whose spaces touch a link, `rectangle "  \l"`, legend table cells of spaces, blank rows of a class body: the oracle draws NBSPs, we draw nothing or a space | section 10 |
| Guillemets | `fhir-ru/RuCoreIG` Class_diagram_with_VMPexample (text now equal; T1 still fails on a missing stroke colour `#000080`, not text); `ansforge/IG-fhir-medicosocial-transfert-donnees-dui` orga_contexte_metier_etude | T1 | `<< x >>` in a member row; `<<x>>` inside a package title in a description diagram | section 11 |
| Not text (other work packages) | `HL7/fhir-saner` (undefined agent `MeasureComputer`); `HL7/fhir-us-ndh` IHE4 (unclosed `<b>`); `HL7Austria` interaction_overview x2 (`port "x" as p1`); `HL7-cz/hdr` composition(-cs) (`allowmixing`, package stereotype); `medcomdk` ehmi-henvisning-lm, henvisningsmodel (a class named like its package: `A.A` object names), use-cases-claude (title size, colour); T2 only: Czech class maps (direction, same rank), uzinfocom (invariants), sfaassn (same rank), Danish sequences k1-k9 (in k1 the `box` frame is 43 px wider in the oracle and the canvas 21 px; textLengths are identical),
`IHE/ITI.PIXm` uc_3 (a `box` title off by 92 px), `IHE/QRPH.CCG` image7 (`<size 16>` lines), Arial sequences (monospace-run baseline 0.3 px) | T1/T2 | layout, creole tags, parsing | their own specs |

Two things that look like non-Latin causes and are not: the Czech and uzinfocom class diagrams fail T2 on layout only
(their `textLength`s equal the oracle's); the emoji diagrams (`bvdh`, `euridice-org`) fail `I10 gap` invariants only.

Beyond the scored files: **188 corpus files** have a different text between the oracle (NBSP) and us (space) in monospace
runs and other places. T1 normalises whitespace in words, so they pass; this is fidelity only (section 10.1).

## 3. Measurement

### 3.1 Per-script widths (all equal to the JDK)

Width of one character at 13 px, regular face (ten repeats / 10), `13/width-table`. These equal the JDK values to 4
decimals; they are listed as a sanity table, not as data to embed.

| Script / set | Characters : width |
|---|---|
| Latin-1 | é 7.243, ü 8.068, ñ 8.068, ø 7.985, å 7.179, æ 11.064, ß 7.776, ç 6.659, Å 8.969 |
| Latin Extended-A | č 6.659, ě 7.243, ř 5.319, š 6.627, ž 7.452, ů 8.068, ő 7.985, ł 4.266, ğ 8.106, İ 3.745 |
| Cyrillic | Ъ 8.849, ж 9.458, Д 9.909, б 7.751, я 6.792, Ы 10.455, ё 7.243 |
| Greek | α 9.020, Ω 10.340, λ 7.585 |
| Hebrew, Arabic | א 8.385, ש 9.312, ל 6.932; ع 5.628, ر 5.301, ب 4.303, ي 4.378 (repeated, so isolated forms; see 6) |
| Thai, Devanagari | ก 7.800, ม 8.196; अ 9.425, न 6.669 |
| CJK, kana | 中 文 字 日 語 あ ア all 13.000; Hangul 한 11.245 |
| Arrows | → ← 13.000; ↑ ↓ 8.385; ↕ 7.163; ⇒ 11.908 |
| Dashes, quotes | — 13.000; − 10.340; ‐ 7.522; “ ” 5.167; ‘ ’ 4.113; « » 6.811; ‹ › 4.310; „ 5.167 |
| Punctuation, symbols | • 7.287; · 4.113; … 13.000; ° 5.637; ± × 10.334; € £ § 8.220; µ 8.144; © 11.121; ™ 10.493 |
| Math, boxes | ≤ ≥ 10.340; ≠ 10.334; ∞ 12.219; √ 10.493; ═ ─ │ 13.000 |
| Marks | ⚠ ★ ♥ 13.000; ✓ 9.934; ☺ 9.579; ✅ ❌ 17.000 |
| Emoji (surrogate pairs) | 🕐 😀 🙂 👍 all 17.000 |

Widths are additive over code points and linear in font size, as for Latin (defaults.md section 2). Whole strings of
Arabic, Hebrew, Thai, Devanagari, Hangul and Greek equal the JDK's whole-string width (`13/rtl-order`, scratch
`p06`): the oracle measures the string, not letter by letter, and the two agree.

### 3.2 Where the JDK differs, so the measurer must adjust

Found by sweeping code points 0x80-0xFF, 0x2000-0x206F and some others flanked by letters (`13/codepoint-sweep`), single
runs (`13/width-table`) and the corpus. Everything not listed matches.

| Characters | Oracle | JDK (simple path) | Note |
|---|---|---|---|
| U+FE00-U+FE0F variation selectors (U+FE0F is the emoji selector in `⚠️ ⚕️ ❤️`) | 0 | 9.75 | corpus `HL7/fhir-us-ndh` RelResource `⚕️` tl 8.429 (JDK 18.929); `MII-PRO` `⚠️` |
| U+00AD soft hyphen | 0 | 7.5 | |
| U+180E, U+2065-U+2069 (isolates) | 0 | about 10 | the JDK is right only when the string also has an RTL or bidi trigger |
| U+20E3 combining keycap with U+FE0F: `1️⃣` | 8.22 (just the digit) | 17.97 | `13/emoji`, `13/zero-width` |
| U+2000-U+200A (en, em, thin spaces) as the **only** content of a run | 1/2, 1, 1/5 em (6.5, 13.0, 2.6025 at 13 px) | 0 | flanked by letters the JDK gives the same as the oracle; a run of only these is rare |

Zero in both: U+200B, U+200C-U+200F, U+202A-U+202E, U+2060-U+2064, U+202F (as sole run), U+FEFF, U+034F, and every
combining mark (U+0301 alone is 0; `e` + U+0301 is the width of `e`, 7.243). Both measure the unusual space characters
(NBSP U+00A0, U+3000, U+2002 U+2003 U+2009 inside text) the same, so no rule is needed for them beyond the table.

**What to implement:** before measuring, give width 0 to code points in the variation selector blocks (U+FE00-U+FE0F,
U+E0100-U+E01EF), U+00AD, U+180E, U+2061-U+2069 and U+20E3 (U+E0100-U+E01EF and U+2061-U+2064 were not probed; they are
default-ignorable, so zero is the safe reading). For a run made only of U+2000-U+200A use the em fractions in the table
(only U+2002, U+2003, U+2009 were measured; for the others use the JDK). This is a filter of the width, not of the emitted
text: the text keeps the characters (section 4).

### 3.3 Machine dependence

The oracle writes no fallback list and no font file name. It uses the JVM's font fallback on the machine that renders. A
different machine (Linux CI, other fonts) changes the width of anything outside the first font, so the 1 em width of CJK,
arrows and symbols is a property of this font set, not of the format. The comparison tiers already carry the font-set
hash (`oracle.json`, scorecard); nothing here asks for a tolerance change. The JDK measurer and the oracle agree because
they share the machine's fonts, so a non-Latin test that checks widths against the stored official output passes only
where the font set is the same (same rule as the Latin test `OracleTextWidthTest`).

## 4. Encoding and escaping in the SVG

`13/emoji`, `13/latin-accents`, scratch `p09`.

- The file is UTF-8 without a BOM. Non-ASCII characters are written raw: `é`, `ü`, `⚠`, `😀` (the four-byte sequence, not
  a surrogate pair), `«`, NBSP U+00A0 (raw, never `&#160;`), zero-width and bidi controls (raw). The oracle writes no numeric
  character references at all.
- Text escapes only `&` (`&amp;`) and `<` (`&lt;`). `>`, `"` and `'` are raw in text. In attribute values (`href`, `title`)
  `&` is `&amp;`; a non-ASCII URL is raw: `href="http://example.org/é?x=ü&amp;y=2"`.
- Numeric references in the source become characters: `&#769;` is the combining acute U+0301 (so `e&#769;` is two code
  points), `&#128512;` and `<U+1F600>` are the emoji (decision 0011 section 3).
- A literal tab splits a run into two `<text>` elements; the second starts one tab advance (8 spaces, 32.906 at 13 px)
  after the first starts (scratch `p09`; decision 0011).
- The group attribute is `font-family="sans-serif"`; non-Latin runs add nothing (section 7).

## 5. Source-level rewrites and blanks

### 5.1 En dash is hyphen-minus (`13/en-dash`, `13/codepoint-sweep`)

Every literal U+2013 in the source is U+002D before anything else reads it. Observed in: message labels, notes (one-line
and block), titles, participant and class names (`class "a–b"` and `class "a-b"` are one class), monospace `""m–n""`,
bold `**b–c**`, link URLs and link labels (`href="http://e.example/a-b"`), and arrows: `A –> B`, `A –-> B` draw an
arrow. The sweep over code points 0x80-0xFF and 0x2000-0x206F, plus U+2212, U+3000, U+FEFF and others inside a message
label, changed only U+2013. U+2014 (em), U+2212, U+2010, U+2011, U+2012, U+2015 are untouched (kept in text, 13.0 / 10.34 /
7.52... per section 3.1) and are **not** arrow characters (`A —> B` is a syntax error: `13/arrow-emdash-error`, scratch
`p15`).

Not rewritten: `&#8211;` and `<U+2013>` give an en dash in the text (`13/en-dash`, the "entity and unicode stay" line). A
`–` escape is written as `-` (the escape is decoded, then rewritten).

Width follows: a label `x–y` is measured as `x-y` (`13/codepoint-sweep` row U+2013: 22.287, hyphen width 4.31 vs the en
dash's 7.2).

### 5.2 NBSP is a blank in syntax and an edge-trimmed blank in labels (`13/nbsp-trim`)

- Between tokens NBSP separates like a space: `A<NBSP>-><NBSP>B : x` draws the arrow. U+3000 does not (syntax error,
  scratch `p15`).
- A **single-line label** (message label, note after `:`) is trimmed of spaces **and NBSP** at both ends:
  `<NBSP><NBSP>nbsp lead` is `nbsp lead`; `trail<NBSP>` is `trail`; a label of only NBSPs is empty (no text). NBSP inside the
  label is kept: `in<NBSP><NBSP><NBSP>side` is one run `in   side`, tl 49.975.
- ASCII spaces in a label: ends trimmed, interior spaces kept as ordinary spaces and **not collapsed** (`a   b` is
  `a   b`, tl 27.701; `13/space-sequence`: `in  side   many    spaces` tl 151.347).
- In a **block note** each line loses its leading ASCII spaces but keeps NBSP: `<NBSP><NBSP>two lead` stays with both
  NBSPs; ` <NBSP>mix` (space then NBSP) is `<NBSP>mix`.
- U+2003, U+3000, U+200B at the start of a label are not blanks: they are kept and measured (`13/zero-width`).

### 5.3 Entity names (`13/entity-names`)

`data-qualified-name` of an entity is the name with every code point outside `[A-Za-z0-9_ -]` replaced by one `.`: `é` is
`.`, `Hé` is `H.`, `日本` is `..`, `Привет` is `......`, `a/b` `a:b` `a$b` are `a.b`, `a<NBSP>b` is `a.b`, and a surrogate
pair is one `.` (`😀x` is `.x`), as is a combining mark (`e` + U+0301 is `e.`). Space and hyphen stay. The shown text is
unchanged (`H` + `é`). Our `ClassScene`, `DescriptionScene`, `StateScene` already do this per code point; the comparator
matches objects by this name, which is why accented names match (they print as `Hlavi.ka zpr.vy`).

## 6. Order, bidi, shaping (`13/rtl-order`)

- Text is emitted in logical (source) order, one `<text>` per run. `مرحبا بالعالم` is one run with the Arabic code points in
  source order; `abc שלום def 123` is one run in source order. There is no `direction`, `unicode-bidi`, `dir`, `xml:lang`
  or `lengthAdjust` change; the SVG consumer reorders.
- A whole run's `textLength` is the whole-string width (Arabic `مرحبا بالعالم` 59.081, Hebrew `שלום עולם` 61.629, mixed
  `abc שלום def 123` 108.735, `(עברית) 12 abc` 90.042). Ligatures are in the measured width: `ﷺ ﻻ` is 26.981. The JDK's
  `getStringBounds` on the whole string gives the same values to 3 decimals, so the existing measurer needs no bidi code,
  but it **must measure the whole run**, never per character or per word (isolated letter forms in 3.1 are for
  repeated characters and differ from joined text).
- Alignment is not mirrored: centred or left text keeps its anchor; RTL does not flip the box or the column order.

## 7. Font family

- No script adds a `font-family`; no fallback list is written. Only a name set by `skinparam defaultFontName`, `<font:x>` or
  `""` appears, as before (defaults.md section 2).
- **A family name that contains whitespace is written in single quotes**: `font-family="'Microsoft JhengHei'"`,
  `'Noto Sans'`; names without whitespace are bare (`Arial`, `SimSun`, `monospace`). The group attribute becomes
  `font-family="sans-serif"` plus each run's own. `13/font-family`, corpus `sfaassn2025-source` (all 11 runs carry the quoted
  name; ours writes it unquoted).
- A font that does not exist measures like the default (`SimSun` on this machine gives 中文 28.0 = 2 x 14), as in defaults.md.

## 8. Single characters, surrogate pairs, combining marks (`13/emoji`, scratch `p06`)

- `textLength` is omitted when the run is one UTF-16 unit: `é` (precomposed), `中`, `→` have none. A run that is one code
  point of two UTF-16 units (`😀`) **has** `textLength="17"`. `e` + U+0301 (two units, one grapheme) has
  `textLength="7.243"`.
- Our `SvgWriter.text` already tests `length() == 1` (one UTF-16 unit); that matches.
- ZWJ sequences are one run measured as the sum of their parts: `👨‍👩‍👧` is 51.0 (3 x 17), flags `🇨🇿` 17.0 (the JDK does
  the same; not a flag glyph), skin tone `👍🏽` 17.0, `1️⃣` 8.22 (section 3.2).
- A combining mark has no width of its own; a decomposed string is exactly as wide as the base letters.

## 9. Line height (`13/line-height`)

Heads, message pitch, notes, lifelines and canvas are identical for Latin, CJK, Arabic, Hebrew, Thai, Devanagari, emoji,
Cyrillic and mixed text: in nine one-participant variants (scratch `p08h-*`: name, a self message and a note in the same
script) the head is 30.488 high at y 10 with its text baseline at 30.535, the message baseline is 66.057, the note's 114.367,
the tail box 137.109 and its baseline 157.645, canvas height 179, for every script. `13/line-height` puts nine scripts in
one diagram: all heads are 30.488 high and messages step 29.311. Metrics come from the font as a whole, not from the
glyphs drawn. A tall glyph (Thai tone marks, Devanagari headline, emoji) overflows its line and is not
accommodated. Nothing to implement except not to introduce a script-dependent height.

## 10. Whitespace that becomes NBSP

NBSP (`&#160;` is never used; the raw character) is drawn in these places; the rest of whitespace is trimmed or kept as
ordinary spaces (5.2). Probes `13/space-runs`, `13/space-description`, `13/space-class`, `13/space-sequence`.

1. **Monospace runs.** Every space inside `""x""` becomes NBSP: `""mono  two   three""` is `mono  two   three`
   (tl 133.053, same width as spaces in the monospace face). 188 corpus files differ from us here in the text (T1
   normalises; no score is lost). Leading and trailing spaces of the run are trimmed first.
2. **Whitespace-only run that is drawn.** A table cell of N spaces is N NBSPs (`|     |` is 5 NBSP, tl 22.148 at 14 px,
   i.e. 4.43 each); a header cell `|=  head  |` is the word only. A blank row in a class or enum body (an empty line, or
   a line of spaces) is **one** NBSP (` `, no `textLength`) however many spaces it had, **when something follows it in the
   body** (a member, or a separator `.. title ..`; a blank row at the end of the body draws nothing: corpus `EEHRxF`
   dispense, `fhir-cow-ig` group-*, found by the implementation); `rectangle "   \l"` is 3 NBSP
   (tl 13.289). This is what makes `Informationsmodell`/`Paketabhaengigkeiten` (legend cells) and `CancerModel` (blank rows
   between members and `.. comment ..`) differ.
3. **Spaces next to a link in a quoted description label.** `agent "  [[u t]]"` draws two NBSPs (tl 8.859) before the link
   text; `agent "[[u t]]   "` draws three NBSPs after it (tl 13.289); `a link label " [[u lab]] → "` draws one NBSP before
   `lab`, and the trailing space after `→` is dropped. The same agent label without a link, `"  plain lead"`, **trims** to
   `plain lead`. Spaces between a text and a link (`"a  [[u t]]  b"`) are consumed (no NBSP).
   When the link text has two lines (`" [[u A\nB]] x"`, corpus `pharm-mm` dispense) the leading NBSPs are drawn on the
   **last** line of the link, at the block's left edge, and both link lines start after their width; the implementation
   draws them on the first line (the text set is equal, only a y differs; T2 is unaffected in the corpus). This is what the
   `IHE/pharm-mm` and `pharm-supply` agent labels (`agent " [[... Order Receiver ]]"`) show; T1 object text of those
   differs by exactly this leading NBSP run.
4. Between styled runs a single NBSP text separates them (known, defaults.md section 2, SEQ).
5. Multi-line block note: a line of NBSPs is kept (5.2).

`13/space-sequence` also fixes that titles, legends, participant names and note lines keep interior double spaces as
ordinary spaces (`T  two   spaces  here`, `legend  two  spaces`).

## 11. Guillemets (`13/guillemets`, `13/guillemets-edge`, `13/guillemet-link-label`)

Written `<<` and `>>` become the characters U+00AB and U+00BB **inside the same text run**, in every text context
(member rows, package, rectangle and class titles, notes, message labels, link labels, class names). The element
stereotype (`class X <<S>>`) is a separate italic line (existing behaviour); this section is about `<<x>>` as part of a
label.

- `<<ns>> y` is `«ns» y`; `plain <<x>> end` is `plain «x» end`. Width is that of `«` and `»` (6.811 each at 13 px).
- One space just inside each side is dropped: `<< Spaced >>` is `«Spaced»`; `<<  Two  >>` (two spaces) is `« Two »`
  (one space is kept on each side); `<< >>` is `« »`; `<<A B>>` is `«A B»`. (`13/guillemets` a, b, c, d.)
- Adjacent pairs convert separately: `<<a>><<b>>` is `«a»«b»`. Unpaired `<<` or `>>` stays literal (`<< unclosed`,
  `closing >> only`). Triple brackets: `<<<tri>>>` is `<«tri»>`; nested: `<<a <<nested>> b>>` is `<<a «nested» b>>` (the inner,
  leftmost closed pair converts).
- Real guillemets typed in the source are text: `« real »` keeps its spaces in members, notes, messages and mid-label
  in link labels (`x « sp » y`).
- **Class-diagram link labels only:** a label that, trimmed, begins with `«` and ends with `»` loses that outer pair and
  the blanks inside it: `« request »` shows `request`, `«tight»` shows `tight`, `«d» «e»` shows `d» «e`. A label with a
  second line (`« g »\nsecond`) is not stripped on its first line. The ASCII form `<<i>>` as a whole link label is **not**
  stripped (`«i»`). Sequence messages never strip (`«x»` stays).
- Package and node titles in a description diagram take the same conversion: `package "<<Group>>\nTwo lines"` shows
  `«Group»` (bold, own line, as part of the title text) then `Two lines`.

Our code converts in some contexts only: `LinkDrawing` removes `« x »` anywhere in a link label (the oracle: only a whole
label), `EntityBox` converts without trimming inner spaces (`« Spaced »`), `SequenceLayout` converts without trimming
(`« sp »` where the oracle has `«sp»`) and only on the message line, and `DescriptionScene` converts a title only when it
sets its stereotype (a package title keeps `<<Group>>`).

## 12. Wrapping (`13/wrap-cjk`, `13/wrap-narrow`)

`skinparam wrapWidth 120` (notes) and `maxMessageSize` (messages) wrap non-Latin text; see sequence.md SEQ-35 for the
Latin rules. What is specific here:

- Latin, Cyrillic, Greek, Hebrew, Arabic, Hangul: break at spaces only, greedy, a word is never split. The line holds
  words while their total (with the NBSP separators) is at most the width: `Привет мир это` (46.376 + 4.114 + 25.765 +
  4.114 + 21.023 = 101.4), next word `длинное` on its own line. Each word is a text run and each space between words on the
  same line is a one-character NBSP run (as for Latin).
- CJK ideographs, kana and fullwidth punctuation: a break is allowed between any two characters. Each character is its
  own run (no `textLength`, a single character); a 120 wide note holds 9 characters (9 x 13 = 117), an 80 wide one 6 (78).
  `日本語のテキストと English words 混在 のテスト 文章 です` breaks inside the Japanese, keeps `English words` words whole and
  NBSP separated. No kinsoku rule is visible: the lines broke after a fixed count of characters whatever they were
  (`你好，世界。` / `这是测试，请` / `看结果。再来` / `一次！好的。` at width 80), but no probe put a closing mark at a line
  start, so that is open.
- A Latin word inside CJK stays whole: `中文verylongwordwithoutspacesinside中文` is `中文` / `verylongwordwithoutspacesinside` (213.3
  wide, over the 80 limit) / `中文`.
- Thai (no spaces) is not wrapped at all: one run of 310.5 wide at width 120 and 80.
- Hangul wraps at spaces only (`한국어 텍스트는` then `공백으로 나누어`, width 120).

## 13. Probe index

| Probe | What | Used in |
|---|---|---|
| `13/width-table` | 114 notes, ten repeats of a character | 3.1, 3.2 |
| `13/codepoint-sweep` | 252 messages `x<c>y` for U+0080-00FF, U+2000-206F, selected others | 3.2, 5.1 |
| `13/latin-accents`, `13/cyrillic-greek`, `13/cjk`, `13/symbols` | widths per script in labels, titles, notes | 3.1 |
| `13/rtl-order` | Arabic, Hebrew, mixed, ligatures | 6 |
| `13/emoji`, `13/zero-width` | surrogate pairs, ZWJ, flags, VS16, keycap, SHY, isolates | 3.2, 8 |
| `13/en-dash`, `13/arrow-emdash-error` | rewrite and its limits | 5.1 |
| `13/nbsp-trim` | NBSP trimming and syntax | 5.2 |
| `13/space-sequence`, `13/space-class`, `13/space-description`, `13/space-runs` | blanks to NBSP per context | 10 |
| `13/guillemets`, `13/guillemets-edge`, `13/guillemet-link-label` | `<<x>>` conversion | 11 |
| `13/wrap-cjk`, `13/wrap-narrow` | wrapping per script | 12 |
| `13/entity-names` | `data-qualified-name` | 5.3 |
| `13/font-family` | quoted family | 7 |
| `13/line-height` | nine scripts, same heights | 9 |
| `13/accents-class`, `13/accents-description` | accented and Cyrillic/CJK text in a class and a description diagram | families |

`ours/` snapshots were written by the implementation session (decision 1327); `13/wrap-cjk` and `13/wrap-narrow` are
snapshots of the current (non-wrapping) output.

## 14. What an implementation session must change, ranked

Measured against the build of `org.hl7.fhir.uml.core` classes of 2026-12-03 15:22 run on the 26 cases (text sets and
`textLength`s compared with the oracle; canvases listed where they differ). Corpus counts are T1 repairs (files whose
only T1 cause is the item); T2 of those files is already passing unless noted.

1. **Blank and NBSP drawing (section 10), T1 +10.** Whitespace-only drawn runs as NBSP runs (table cells N, class body
   blank row 1, `\l`-only label N); spaces adjacent to a `[[ ]]` link in a quoted description label as NBSP runs; monospace
   spaces as NBSP (fidelity, 188 files). Repairs `IHE/pharm-mm` actors-transactions-dispense, arch1, arch2, arch3
   (T2 already passes), actors-transactions-prescription (T1; T2 fails on direction), `pharm-supply` actors-transactions,
   `MII` Informationsmodell and Paketabhaengigkeiten, `hl7ch` ig-dependencies, `hl7-eu` CancerModel (T1 only; T2 is layout).
   Probes `13/space-runs`, `space-description`, `space-class`: ours misses 5 text runs and has 2 extra there.
2. **One guillemet normaliser used by every family (section 11), T1 +2.** `Guillemets.apply(String)` with the pair rule,
   the one-space trim and the class link-label whole-label strip; call it from `LinkDrawing`, `EntityBox`,
   `SequenceLayout`, `DescriptionScene` (package, rectangle, node titles and notes), the note and the member row.
   Repairs `fhir-ru` Class_diagram_with_VMPexample and `ansforge` orga_contexte_metier_etude. Probes `13/guillemets`,
   `guillemets-edge`, `guillemet-link-label`: ours differs in 5 + 4 + 4 runs and the canvas is 85 px wider than official in
   `13/guillemets`.
3. **Zero-width and unusual measures (section 3.2), 3 corpus files at most.** Width filter in `JdkTextMeasurer.width`:
   variation selectors, U+00AD, U+180E, U+2061-U+2069, U+20E3 contribute 0; U+2000-U+200A runs measure 1/2, 1, 1/5 em
   when the whole run is made of them. `JdkTextMeasurer` is the only place (decision 0011 section 1). Corpus: `RelResource`
   (`⚕️`), `MII-PRO` Entscheidungsbaum (`⚠️`, activity, T1 only). Probes `13/zero-width`, `13/emoji`, `13/codepoint-sweep`.
4. **Font family quoting in `SvgWriter` (section 7), fidelity.** Wrap a family name containing whitespace in single quotes.
   `13/font-family` and the 11 `sfaassn2025-source` runs; not scored (T1 does not compare the family).
5. **En dash everywhere, as a source rewrite (section 5.1), hardening.** Rewrite U+2013 once in `SourceText` (after
   decoding, before the block splitter, so that `A –> B`, URLs, names, mono and notes follow) instead of the title-only
   `CommonCommandParser.titleText`. Today ours fails with a syntax error on `A –> B` (`13/en-dash`), and keeps the en dash
   in class notes (`13/accents-class`) and a description rectangle name (`13/accents-description`). No corpus file is
   scored on it today (the 33 files with an en dash use it in places we already convert), so it is risk reduction, not
   score. `–`, `&#8211;` and `<U+2013>` must still produce a dash (5.1).
6. **NBSP as syntax whitespace and label trimming (section 5.2), hardening.** The command parsers treat U+00A0 as a
   token separator; single-line labels trim U+00A0 as well as space; block note lines keep it. Today ours reports
   `Syntax Error?` on `A<NBSP>-><NBSP>B` (`13/nbsp-trim`).
7. **Wrap per script (section 12), TXT-18 owner.** In this build `wrapWidth` does not wrap notes at all
   (`13/wrap-cjk`: 8 runs where the oracle has 85); CJK per-character breaking, Thai no-break and Latin-word-in-CJK are
   specified here for when it does.
8. **Nothing to do:** per-script measurement (the JDK equals the oracle), bidi, shaping, line height, textLength omission
   (already one UTF-16 unit), `data-qualified-name` rewriting, raw UTF-8 and escaping. Keep tests that pin these.

**Tolerances and definitions.** No tolerance change is needed. One definition question for the owners: the T1 `text`
check is a multiset of whitespace-normalised words, so it cannot see item 1 in monospace runs (188 files differ in NBSP
vs space) nor an empty NBSP-only run; it does see NBSP in object names, which is why 10 files fail T1 today. Leave it
(the fidelity gap is cosmetic in a browser). Item 1's T2 effect is small (NBSP runs add width to link-adjacent text in
`pharm-mm`: 8.859 px for two NBSPs at 14 px).

### 14.1 Implementation status (2026-12-03, decision 1327)

Items 1-6 are implemented; 7 is left to TXT-18. Of the 26 probes 21 equal the stored output at T0-T2 (`13/guillemets`
lacks only the `<<Tag>>` stereotype line of a class-diagram package; `13/space-sequence` a link followed by two spaces;
`13/width-table` the blank-run rows of U+2000-U+200A and the `--` creole of ten written en dashes; the two wrap probes
are item 7). Corpus T1 1604 to 1615 (+11), T0 and T2 unchanged. Findings that correct this section:

- **Item 1 count.** T1 +11, not +10 +2: pharm-mm x6, pharm-supply, ig-dependencies, ansforge, imaging-r4 and imaging-r5
  example-structured-findings. MII Informationsmodell/Paketabhaengigkeiten, CancerModel and VMPexample were not (or no
  longer only) text failures (section 2).
- **The oracle writes no text of plain spaces.** The stored output holds 269 NBSP-only texts and none of plain spaces, so
  the implementation writes any text of ASCII spaces only as NBSP in `SvgWriter` (section 10 holds as the rule, not per
  context); only the drop of a blank line without ink (a line of spaces beside nothing) is a per-family choice.
- **Titled separator order.** The title of a `.. t ..` separator is written *after* the rows that follow it (`CLS-04/e`,
  `CancerModel`: `f1`, `m1()`, `Group`); this is what made `CancerModel` differ in the T1 object text.
- **Guillemets live outside `CreoleParser`.** `TXT-19-escapes` pins that `parseLabel("<<svc>> stays")` keeps `<<svc>>`
  (a stereotype is not text), so the callers convert (`Guillemets.apply`), and a link label is stripped of a whole
  written pair *before* converting (the corpus `jembi` `<<use>>` labels keep their guillemets).
- A stray `>>` is not converted (`Map<String,List<Integer>>` is written as is; ours converted it before).

## 15. Open

- Em, en and thin space (U+2000-U+200A): only their whole-run width was measured; flanked by letters the JDK is right.
- `13/entity-names`: the official packs the 12 classes in rows with an 18.2 gap and ours with 44; ASCII names of the same
  count were not probed at 12 nodes, so this is a node-packing question, not TXT-13.
- Combining marks across a wrap boundary, RTL words in wrapped lines: not probed (not in the corpus).
- A link `[[url  two  words]]` whose url is followed by **two** spaces is not a link in a sequence message (the text
  stays `[[url  two  words  ]]`, `13/space-sequence`); in a description label (one space after the url) it is.
- The oracle trims only ASCII spaces and NBSP from a drawn run; a run of U+2000-U+200A is kept and measured (3.2), ours
  treats them as blanks (`13/width-table`, not in the corpus).
- Ten written en dashes become `----------`, which the oracle draws as `-` struck through and `-`; ours draws `--`
  struck (creole edge, not in the corpus).
- Literal tabs in class titles and sequence legends (section 4, scratch `p09`): still not probed per context.
- A package stereotype (`package "P" <<Tag>>`) in a class diagram is drawn by the oracle as an italic line in the tab and
  not by ours (`13/guillemets`).
