# Standard library includes and the macro subset (PRE-11, PRE-12, CMP-16 library part)

Behaviour spec for WP-5.6 ([decision 1300](../decisions/1300-standard-library-icons-and-scope.md)). It describes what the
oracle (PlantUML 1.2026.10, `plantuml` 1.2026.10 on macOS, the oracle runner's configuration) shows for
`!include <lib/file>`, for the preprocessor statements the libraries need, and for the two libraries in scope, `archimate` and
`material`. It never says how the reference computes anything. Cases: `testdata/features/preproc/PRE-11-*` and `PRE-12-*`
(each has `official/`; the PRE-12 positive cases and four of the PRE-11 archimate cases also have the expected expansion, see
section 9). Decisions made here: [decision 1313](../decisions/1313-stdlib-spec.md). The `material` library (icon sources, names, glyph
measurement, generator contract) continues in [material.md](material.md) ([decision 1349](../decisions/1349-material-spec.md)).

Method. Everything below was observed on rendered output or on the error the oracle reports. The pinned upstream
`Archimate-PlantUML` clone (MIT, commit `12f7a140bdd4d9f82ec730b8ac51f2294e45f53e`) was read as input, as decision 1300 allows;
the oracle's own packaged library was not opened, and `-preproc` was not used. Claims about "the oracle's library" come from
rendering the same program once through `!include <archimate/Archimate>` and once through the clone's files, and comparing.
A throwaway model of the subset in section 3 (Python, in `scratch/`, not committed) was written only from these
observations; it expands the clone's `Archimate.puml` so that the oracle renders both corpus ArchiMate files, and the six PRE-11
ArchiMate cases it was run on (corpus-form, corpus-packages, elements, relations, special-shapes, groups), with output identical to the stored official SVG (apart from random ids and `data-source-line`).
That is the test that the subset in section 3 is sufficient.

Clean-room note. Two probes made the oracle print diagnostics instead of an image: an unknown library prints a Java stack trace
on stderr, and a deliberately broken call drew a syntax-error image that quotes the line it expanded. Nothing in this spec
uses their content beyond the fact that the call fails.

## 1. Corpus evidence

Grep of `testdata/corpus/src` for `!include <`: 9 files, 6 distinct sources (the `WorldHealthOrganization/smart-trust` files are
byte-identical copies of the `litlfred/smart-trust` ones and have `duplicate_of` in the manifest). No file uses a macro
statement of its own: there is no `!procedure`, `!function`, `!if`, `!while`, `!global` or `!option` anywhere in the corpus. The
macro language is needed only because the library is written in it.

| File | Include | Library calls | Oracle result | Scorecard now |
|---|---|---|---|---|
| `hl7-eu/cancer-common/.../overall-process` | `<archimate/Archimate>` | 4 `Business_Event(id, "text")`, 2 `Business_Process(id, "text")`, 8 `Rel_Triggering(a, b[, "text"])` (6 with a label); `left to right direction`, `scale 0.8` | ok, 1319.2 x 104.8, 6 entities, 8 links, Verdana 12 (9.6 after `scale`), box fill `#FFC`, `rx` 10, stroke 0.4 | T0 fail |
| `RIVO-Noord/zorgviewer-ig/.../Functionaliteiten` | `<archimate/Archimate>` | 17 `Application_Function(id, "two\nline text")` inside 3 `package`s and one `cloud`; `skinparam nodesep 2`, `ranksep 1` | ok, 1690 x 314, 17 entities, 5 clusters, no links, boxes 140 wide (141.277 and 151.766 for wider text), 54.584 high (69.168 for two lines), fill `#C2F0FF`, `rx` 12.5 | T0 fail |
| `litlfred/smart-trust/.../aggregation` | `<material/common>`, `<material/key>`, `<material/key_variant>` | 3 `MA_KEY(Black,1,id,rectangle,"Public Key")`, 3 `MA_KEY_VARIANT(...)` in packages; `hide stereotype`, `title`, `left to right direction` | ok, 504 x 450, 6 entities, 6 clusters, 4 links | T0 fail |
| `.../business_rule_validation` | adds `<material/qrcode>`, `<material/ruler>` | 1 each of `MA_KEY`, `MA_KEY_VARIANT`, `MA_RULER`, `MA_QRCODE`; labels with `[[link text]]` and `\n` | ok, 1248 x 591, 5 entities, 3 clusters, 4 links | T0 fail |
| `.../verification` | `<material/common>`, `key`, `key_variant`, `qrcode` | 1 each of `MA_KEY`, `MA_KEY_VARIANT`, `MA_QRCODE` | ok, 878 x 393, 4 entities, 2 clusters, 3 links | T0 fail |
| `tewhatuora/fhir-sdhr/.../api-logical-overview` | `<C4/C4_Container>` (line 25) | C4 macros, plus URL includes | **error** `Cannot open URL` at line 26 (the first URL include, not the library) | T0 pass |

Every call in the corpus puts the macro name alone on its line. The material calls always use colour `Black`, scale `1` and
shape `rectangle`; the icons are `key`, `key_variant`, `qrcode`, `ruler`.

The six `hl7-eu/xshare-ips-plus` `bdat*` files and WHO `diagram-arrows` use `sprite $x jar:archimate/...`, which needs no macro
language; that is [sprites.md](sprites.md) section 7.

C4: the oracle accepts `<C4/...>` (also `<tupadr3/...>`, `<awslib/...>`), so there is no oracle error to mimic. Under decision
1300 our side reports an error naming the library; the one corpus file stays a T0 pass whichever line the error is on,
because the oracle also errors (T0 compares status and image names only).

## 2. `!include <lib/file>`

A target in angle brackets names a bundled library. Probes `a01` to `a21`, `n01` to `n14`.

| Form | Oracle | Notes |
|---|---|---|
| `<archimate/Archimate>` | includes the library | the main entry |
| `<archimate/Archimate.puml>` | same | the extension is optional |
| `<archimate/themes/shared_style>`, `<archimate/themes/puml-theme-archimate-standard>`, `<archimate/ArchimateSprites>`, `<archimate/ArchimateSequenceDiagramSupport>` | included | sub-directories allowed; each of the five themes and the sequence support is present |
| `<ARCHIMATE/archimate>`, `<MATERIAL/Key>`, `<material/KEY_VARIANT>` | same as lower case | library and file names are case-insensitive |
| `!include_once`, `!include_many`, `!includeurl` with `<...>` | accepted like `!include` | the target is the same |
| the same include twice | no error, no visible change | macros are defined again with the same meaning |
| trailing spaces after `>`; the target given through `!define X <...>` or a `$variable` | accepted | the existing define table applies to the target |
| `<archimate/Nope>`, `<material/nopeicon>`, `<archimate/>`, `<archimate/themes>` (a directory), `!includesub <archimate/Archimate>!X`, `"<archimate/Archimate>"` (quoted) | error `cannot include <target>` at the include line, no image | the message shows the target as written |
| `<nolib/x>`, `<archimate>` (no slash), `<>`, `< archimate/Archimate >` (spaces inside), `<archimate\Archimate>` | error `Fatal parsing error` at the include line, no image | no library name in the message |
| `<C4/...>`, `<tupadr3/...>`, `<awslib/...>` | included | not in scope; our side errors, naming the library |
| `<material/common>` alone | nothing visible | defines the `MA_*` macro family (section 5) |
| `<material/vpn_key>`, `<material/qr_code>`, `<material/straighten>` | error `cannot include` | see section 5.4: the icon names are not Google's |

Line numbers: an error from an include is reported on the include line of the author's file. An error raised inside a library
macro body is reported by the oracle at the library's own line number; the runner maps it to `0` because it is outside the
author's file (for example `Junction_Or(j, "")`, a syntax error inside the macro). Ours reports the call line (decision 1313).

The libraries named as "not supported" (not "unknown") are the ones the reference tool's documentation page lists (plantuml.com/stdlib, read 2026-12-03: archimate, awslib, azure, C4, cloudinsight, cloudogu, edgy, elastic, material, kubernetes, logos, office, osa, tupadr3, aws); the three the oracle was seen to accept are in the table above. This is only the wording of our refusal.

Unknown or unsupported library: an error issue on the include line, no image, naming the library and the file
(`Cannot include <C4/C4_Container>: standard library "C4" is not supported`). The wording is ours; the line and the "no image"
are what T0 checks.

## 3. The macro subset (PRE-12)

What `Archimate.puml`, its `themes/`, and `ArchimateSequenceDiagramSupport.puml` use (counted in the pinned files):
`!procedure`, `!unquoted procedure` (147), `!endprocedure`, `!function`, `!endfunction`, `!return`, `!if`, `!else`, `!endif`,
`!global $x ?= value`, `!global $x = value`, `!$x = value` (including `!$x = "#" + $y` and `!$id = $label` inside a procedure),
`!include` (relative file and `<lib/file>`), `!option handwritten %true()`, the built-ins `%true()`, `%false()`, `%n()`,
`%version()`, the operators `==` and `&&`, and `+` between strings. The decision-1300 list matches; `!elseif`, `||`, `!=` and
the other comparisons are not used by the library but are cheap and shown below. Probes `b` to `l` of the scratch notes; cases
`PRE-12-*`.

### 3.1 Statements

| Statement | Behaviour | Case |
|---|---|---|
| `!procedure N($a, $b="d", $c=0)` ... `!endprocedure` | Defines N. A call line expands to the body lines. Defaults may be strings, numbers, `%true()`, a `$variable`, or `"x" + "y"`. | PRE-12-procedure-args |
| `!unquoted procedure N(...)` | Same, but see 3.2 for how arguments are read. | PRE-12-procedure-args |
| same name, different number of parameters | Both exist; a call picks the definition by its number of arguments. | PRE-12-procedure-overload |
| same name and arity again | The later definition replaces the earlier one, no error, no message. | PRE-12-procedure-overload |
| parameter name without `$` (`!unquoted procedure Lay(e_from, e_to)`) | The bare name is replaced in the body wherever it appears as a whole word. Procedures with `$` parameters are the normal case in the library; the bare form is used by `Lay_*` and `Boundary`. | scratch c10-c12 |
| `!function F($a)` ... `!return expr` ... `!endfunction` | Defines F. `F(...)` is replaced by its value in any text line, also inside a quoted label, and inside a procedure body when that runs. `!$x = F("w")` stores the value. A function may assign local variables before `!return`. | PRE-12-function |
| `!if cond`, `!elseif cond`, `!else`, `!endif` | Selection of lines, nested to any depth, inside and outside procedures. Parentheses around the condition are optional. The lines of branches not taken vanish. A missing `!endif` at the end of the block is accepted silently. | PRE-12-conditionals |
| `!global $x = e` | Sets a global (also from inside a procedure; visible afterwards). | PRE-12-variables |
| `!global $x ?= e` | Sets only when `$x` is not set yet. | PRE-12-variables |
| `!$x = e`, `!$x ?= e` | Outside a procedure the same as `!global` (and it changes an existing global). Inside a procedure it assigns a variable local to that call; the outer variable of the same name is untouched. | PRE-12-variables |
| `!option handwritten %true()` | Accepted. **No visible effect** with `%true()` (the value is `1`); only the word `true` makes shapes sketchy. `LAYOUT_AS_SKETCH()` is therefore a no-op apart from its style block and footer. An unknown option name does not fail; it draws a two-line notice at the top. We accept and ignore the whole statement (a warning is enough). | scratch f01-f06 |
| `!include file` inside a library | Relative to the library file; `!include <lib/file>` as in section 2. | PRE-12-local-library |

### 3.2 Arguments

An argument is cut at the top-level commas (commas inside `"..."` or `(...)` do not split). A call line may use named
arguments `$name = value` in any order and mixed with positional ones; spaces around `=` and around arguments are ignored.

| | `!procedure` (quoted) | `!unquoted procedure` |
|---|---|---|
| bare word `hello` | `hello` | `hello` |
| bare words with spaces `hello world` | not one value (the oracle keeps only the last word, `world`): do not support | `hello world` |
| `"hello world"` | `hello world` (quotes removed) | `hello world` (quotes removed) |
| `1+2` | evaluated: `3` | text: `1+2` |
| `$v` | its value | its value |
| `"pre $v post"` | **not** interpolated: `pre $v post` | interpolated: `pre <value> post` |
| `"pre " + $v` | `pre <value>` | not meaningful (text) |
| a quote inside a string (`"a ""q"" b"`, `"a \"q\" b"`) | odd result (`b` only), do not support | error `unquoted function/procedure cannot use expression` |
| `\n` inside a string | stays as the two characters, a label makes it a line break | same |
| `--\\` (two backslashes) | stays as two backslashes | same: the arrow word `--\\` is valid as written |

Substituted values are not scanned a second time for `$names` (observed: a value `a $b c` reaches the output with `$b`).
Today's preprocessor (decision 0008) rescans up to 10 times; the PRE-12 expansion must not (case PRE-12-string-literals,
`rectangle "$x"` where `$x` holds `a $b c`).

A default value is evaluated when the procedure is **defined**, a variable used in the body when the procedure is **called**
(probes `j01`, `k01` to `k05`: changing `$SP` after the definition does not change what `$special = $SP` gives; changing it
before a call does change `$SP` used in the body). A default naming a variable that is not set stays as the text `$NAME`.
Consequence for the library: `$ARCH_SPECIAL_SHAPES` must be set **before** the include; set afterwards it has no effect on the
default of `$special` (checked on the real library: set after the include, `Business_Actor(a, "A")` is still a box; the per-call
`$special=%true()` works). Cases PRE-12-variables, PRE-11-archimate-special-shapes.

A procedure may be named with a leading `$` (`!procedure $stakeholder($label, $name="")`, called `$stakeholder("x")`;
`ArchimateSequenceDiagramSupport.puml`). A call must start the line; text after the closing parenthesis is appended after the expansion
(`P(x) : foo` gives the expansion followed by ` : foo`), and two calls on one line expand only the first.

### 3.3 Values and conditions

- `%true()` is `1`, `%false()` is `0`. Equality compares numerically when both sides are numbers, so `"0" == %false()` and
  `0 == %false()` hold; otherwise it compares strings. `$nest=0` against `%false()` is the library's own idiom.
- False values: `0`, the empty string, and a variable that is not set (it keeps its `$name` text, which is not equal to
  anything). A bare `!if 1`, `!if %true()` and `!if $x == 1` (no parentheses) are accepted.
- Operators: `==`, `!=`, `<`, `<=`, `>`, `>=`, `&&`, `||`, `+`, parentheses, `%not(x)`. A leading `!` is **not** an operator: `!if (!%false())` is
  the error `Unknown built-in function !%false`.
- `+` adds two integers and joins anything else. An integer is up to 18 digits with an optional sign (`-2+3` is `1`); a sum of more digits is an error issue on our side (a limit, not measured).
- `&&` and `||` read the right side but do not evaluate it once the left side has decided (a `%false() && f()` makes no call): our choice for cost and side effects; the oracle's behaviour was not measured.
- Built-ins seen working: `%true() %false() %n() %version() %not() %lower() %upper() %strlen() %substr(s,start,len)
  %string() %intval() %mod() %size() %dec2hex() %date()`. Names are case-sensitive: `%TRUE()` is left as text, no error. Only
  `%true() %false() %n() %version()` are required.
- `%date()` prints the day the oracle ran (`footer %date('yyyy')` gives the year of the run; no argument gives an ISO-like date and
  time, not probed). Ours formats an instant read once per render from an injectable clock (default the system clock) in UTC
  (decision 1346); a format the JDK formatter rejects leaves the call as text. Reproducible output needs a fixed clock.
- `%n()` becomes the two characters backslash and `n` in the expanded line (rendering a label that way equals writing `\n`);
  it is not a real line break. `%version()` is the PlantUML version string, `1.2026.10` here; ours returns a constant
  (decision 1313).

### 3.4 Errors the oracle gives (and what we do)

| Source | Oracle | Ours |
|---|---|---|
| a call with too few or too many arguments for every definition (`Two(only)`) | `Function not found Two` at the call line | error at the call line (PRE-12-error-arity) |
| `!endif` or `!else` with no `!if` | `No if related to this endif` / `... else` at that line | error at that line (PRE-12-error-endif) |
| `!return` outside a function | `Compile Error null RETURN` at that line | error at that line (PRE-12-error-return) |
| a name the libraries do not define (`Business_Evnt(a,"x")`, `ma_key(...)`, `MA_KEY(...)` without both includes) | the line is plain text, so `Syntax Error? (Assumed diagram type: ...)` at that line | same (PRE-11-error-archimate-macro-typo, -material-macro-case, -material-no-common) |
| `Business_Event(a)` (a required argument missing) | `Function not found Business_Event` at the call line | PRE-11-error-archimate-macro-arity |
| `!frobnicate x` (unknown statement) | passed on as text: `Syntax Error?` at that line | error at that line |
| `!endprocedure` alone | ignored, no error | ignore |
| `!procedure` never closed | the rest of the file is swallowed; a default "Welcome to PlantUML" diagram results | error naming the statement |
| `!if` never closed | no error | no error |
| `!assert 1 == 2 : bad` | `Assertion error : bad` at that line | outside the subset: error issue naming `!assert` |

Outside the subset, accepted by the oracle and an error issue naming the statement for us (decision 1300 D8): `!while`,
`!foreach`, `!local`, `!assert`, `!dump_memory`, `!log`, `!import`, `!theme ... from <lib>`, and the other
built-ins. `!ifdef $d`/`!ifndef` keep working (decision 0008). `!definelong` with arguments, once on this list, is supported: the oracle expands it (`PRE-06-definelong-call-forms`, block
`definelong-arg`) and so do we (sections 12 and 13; decision [1448](../decisions/1448-doc-corrections-style-errors-definelong-lifeline.md)).

## 4. The `archimate` library

### 4.1 What to bundle

`dist/plantuml-stdlib/stdlib/archimate/` of the pinned clone, verbatim (MIT, copyright line in its `LICENSE`):
`Archimate.puml` (591 lines), `themes/shared_style.puml`, the five `themes/puml-theme-archimate-*.puml`,
`ArchimateSequenceDiagramSupport.puml`, and `ArchimateSprites.puml` (inline SVG sprites, 475 lines). The root-level
`Archimate.puml` of the clone is a stub that includes a URL and is **not** used. `THIRD-PARTY-NOTICES.md` is updated in the
same change.
Only `Archimate.puml` and `themes/shared_style.puml` are needed for the corpus; the themes, the sequence support and the sprite
file are accepted by the oracle (probes `a09`, `a17`, `a20`, `g03`, `g05`, `n03`, `n13`, `t01`) but nothing in the corpus uses
them, so they are optional for 1.0.

### 4.2 Same as the oracle? Yes, with one string

Compared by rendering the same program through the oracle's library and through the clone (with `$ARCH_LOCAL = %true()` so
the clone's files are included, `themes/` beside them):

| Compared | Result |
|---|---|
| the 2 corpus files | identical SVG except `data-source-line` |
| all 61 element macros (`Strategy_`, `Business_`, `Application_`, `Technology_`, `Physical_`, `Motivation_`, `Implementation_`, `Other_`), default shapes | identical |
| the same with `$ARCH_SPECIAL_SHAPES = %true()` | identical |
| all 75 `Rel_*` macros (all arrow words, all four direction suffixes, all `Access`, `Association_dir`) | identical |
| `Grouping`, `Group`, `Other_Grouping`, `Junction_Or/_And`, `Boundary` (2 forms), `Lay_R/D`, `LAYOUT_LEFT_RIGHT/TOP_DOWN/AS_SKETCH`, `$nest`, `$special` | identical (the only SVG difference is a random shadow-filter id) |
| the five themes (`!theme archimate-X from <archimate/themes>` against including the theme file) | identical |
| `ArchimateSequenceDiagramSupport` (`$stakeholder`, `$goal`, `$systemSoftware`, ...) | identical |
| values of all `$ARCH_*` defaults (`$ARCH_LINETYPE` `curve`, `$ARCH_DEFAULT_FONT` `Verdana`, size 12, `$ARCH_ROUND_CORNER` 25, ...) | equal to the clone |
| `ArchimateVersion()` and the `$ARCH_DEBUG` header | oracle **3.2.2**, clone **3.2.1** (its README says v3.2.3; the constant in `Archimate.puml` was not bumped) |

The oracle's `data-source-line` for the entities of `Business_Process`, `Business_Event` and `Application_Function` is 127, 136
and 176, the line numbers of those procedure headers in the clone's `Archimate.puml`: the layout of the file is the same too.

So the oracle bundles Archimate-PlantUML v3.2.2, and the clone at v3.2.3 behaves the same on everything probed. The one visible
difference is the version text; no corpus file shows it. Recommendation: bundle verbatim and accept the difference (decision 1313).

### 4.3 What a macro call expands to (verified)

With `$ARCH_*_FILLCOLOR` holding `#BUSINESS`, `#APPLICATION`, ... (quotes in the variable dropped on use):

| Call | Expanded line |
|---|---|
| `Business_Event(EV_Evidence1, "Evidence")` | `archimate #BUSINESS "Evidence" <<business-event>> as EV_Evidence1` |
| `Application_Function(af1, "Patient\nbanner")` | `archimate #APPLICATION "Patient\nbanner" <<application-function>> as af1` |
| `Other_Grouping(g, "G")` | `archimate #transparent "G" <<other-grouping>> as g` |
| `Rel_Triggering(a, b, "defines")` | `a -->> b : "defines"` |
| `Rel_Triggering(a, b)` | `a -->> b : ""` (a link whose label is one space in the SVG) |
| `Rel_Composition(a, b)`, `_Up`/`_Down`/`_Left`/`_Right` | `a *-- b : ""`, `a *-UP- b : ""`, ... |
| `Rel_Association_dir(a, b, "x")` | `a --\\ b : "x"` (two backslashes) |
| `Lay_R(a, b)` | `a -[hidden]R- b` |
| `Grouping(g, "G")` | `folder "G" <<grouping>> as g` |
| `Boundary(b, "B")` / `Boundary(b, "B", "T")` | `rectangle "==B" <<boundary>> as b` / `rectangle "==B\n<size:10>[T]</size>" <<boundary>> as b` |
| `Junction_Or(j, "x")` | `circle #WhiteSmoke "x" as j` (an empty label is a syntax error, in the oracle too) |
| `LAYOUT_LEFT_RIGHT()` | `left to right direction` |

The two files of the corpus use only `archimate ... <<business-event>>`, `<<business-process>>`, `<<application-function>>`
and `-->>`. All 61 element expansions and 75 arrow words are listed by the clone; the verified table is the output of the model
for every procedure in the file (identical to the oracle's picture).

Besides these lines the include contributes, from `themes/shared_style.puml`: `skinparam maxMessageSize 150`,
`skinparam StereotypeAlignment right`, `skinparam lineType curve`, and one `<style>` block with selectors `archimate`, `arrow`
(LineColor, FontColor, FontSize 10), `element` (FontName Verdana, FontSize 12, MaximumWidth 600, MinimumWidth 120,
HorizontalAlignment center, `stereotype { HorizontalAlignment right }`), `folder` (`.group`, `.grouping`), `rectangle`
(`.boundary`, RoundCorner), `root` (BackgroundColor) and one rule per element class (`.business-event { RoundCorner 25 }`,
`.motivation-goal { DiagonalCorner 12 }`, ...). The description renderer must accept all of these (the parser must not
fail on the style block and the three skinparams); the effects the corpus shows are the `rx` of 12.5 / 10, the 12 px Verdana
text and the 140 minimum box width, see [description.md](description.md) 12.2.

### 4.4 Drawing

[description.md](description.md) 12.2 and [sprites.md](sprites.md) 7 cover the `archimate` keyword and the `jar:archimate`
sprites; the oracle draws the stereotype's icon (`<<business-event>>` selects `archimate/business-event`) in the box's top
right corner as a black `path` (`fill="#000"`). This spec adds only: the colour names `#BUSINESS` ... `#IMPLEMENTATION` are the
colour names of description.md 12.2, and `Other_Grouping` uses `#transparent`.

## 5. The `material` library

### 5.1 Interface

- `!include <material/common>` alone defines nothing visible. `!include <material/<icon>>` alone defines the sprite
  `ma_<icon>` (lower case, usable in any label as `<$ma_key>`, `<$ma_key{scale=2}>`, `<color:red><$ma_key></color>`; the sprite
  name is case sensitive, `<$MA_KEY>` draws nothing) and nothing else.
- The macro `MA_<ICON>(color, scale, alias, shape, label)` (icon name upper-cased, underscores kept: `MA_KEY_VARIANT`) exists
  only when **both** `<material/common>` and the icon file have been included. The macro name is case-sensitive; the call
  must be alone on its line.
- It creates one description element `alias` of keyword `shape` whose content is, top to bottom, the icon tinted `color` at
  `scale`, then the label lines, and a stereotype `MA <ICON>` shown above (see 5.3).
- Arguments: `color` is a colour name (`Black`, `red`), `#hex`, or hex without `#`; an unknown name draws black (no error);
  `scale` is a number (`0.5`, `1`, `1.5`, `2`, `3` seen; a non-number is left in the label as the text `<$ma_key{scale=big}>`, `0`
  crashes the tool); `alias` an identifier; `shape` any element keyword (`rectangle` in the corpus; `agent`, `node`, `actor`,
  `database`, `package` accepted and drawn by their own rules); `label` quoted or unquoted, may contain `\n` and `[[link]]`.
  An omitted last argument gives **no label line**; `""` gives a one-line, blank label.
- Including a file twice, or `common` twice, is harmless.

### 5.2 What the picture looks like (cases PRE-11-material-*)

Measured at the default font (sans-serif 14, line height 16.488) with `hide stereotype` unless noted:

- The element is a rectangle with the description defaults (`#F1F1F1`, stroke `#181818` 0.5, `rx` 2.5).
- The icon is one `<image>` with a PNG data URI (RGBA, 8-bit), `width`/`height` the rounded integer of **51.692 x scale**:
  scale 0.5 is 26, 1 is 52, 1.5 is 78, 2 is 103, 3 is 155. The layout uses the unrounded size (25.846, 51.692, 77.538, 103.385,
  155.077).
- Box height: 20 + (16.488 if the stereotype line is shown) + 51.692 x scale + 16.488 x number of label lines. One-line label,
  scale 1, stereotype hidden: 88.181 (the corpus value); with the stereotype 104.669; `""` counts as one blank label line, an omitted argument as none.
- Box width: 20 + max(the widest of: the stereotype line plus 2, the icon width, the label block). The label block is the
  widest label line, where the **first** label line is 4.429 wider than its text (it starts 4.429 to the right of the block's
  left edge, other lines start at the edge). Examples: `Public Key` (69.187) gives 93.616; `Vaccine Credential` (125.768) gives
  150.197; no label and hidden stereotype gives the icon width plus 20 (71.692 at scale 1).
- Placement: the stereotype line is centred in the inner width (box width minus 20); the icon-and-label block is centred as a
  whole; inside it the icon and the lines are left-aligned (a shorter icon sits at the block's left edge). Icon at
  `y = box top + 10 (+ 16.488 if the stereotype is shown)`, label baseline `icon bottom + 13.536` for the first line, 16.488 for
  each further line.
- A label with `[[url text]]` spanning a `\n` (business_rule_validation) produces the link text lines in blue with underline
  as usual, and one extra blank (`\xa0`) text at the left edge of the last line. That is the only case in the corpus.
- Icon pixels: `Black` gives RGB 0,0,0 with anti-aliased alpha; `red` 255,0,0; `#00AA00` 0,170,0. The glyph is the icon's whole 24 x 24
  design grid drawn over the whole PNG, with **no margin** (1 unit = png / 24 pixels; corrected in [material.md](material.md) section 5,
  the earlier text of this bullet said 48 + 2 + 2). Partial-alpha pixels carry the colour blended with the element's fill (`#F1F1F1`),
  not a pure colour.

### 5.3 Stereotype

Without `hide stereotype` the element shows a stereotype line: `«MA KEY»` for `MA_KEY` (66.268 wide), `«MA KEY_VARIANT»`
(133.82) for `MA_KEY_VARIANT`: the text `MA`, a space, then the icon name upper-cased with the underscore kept. All three smart-trust
files hide it. Its height is the ordinary stereotype line; `hide stereotype` removes the line and the space.

### 5.4 Icon names: the library is not Google's

Observed names: accepted `key`, `key_variant`, `qrcode`, `qrcode_scan`, `ruler`, `home`, `home_outline`, `account`,
`account_circle`, `lock`, `settings`, `cloud`, `database`, `email`, `check`, `alert`, `web`, `folder`, `file_document`,
`key_plus`, `key_remove`, `key_change`, `account_key`, `github_circle`, `twitter`, `facebook`, `google_chrome`, `linux`,
`home_assistant`, `fingerprint`, `language_python`, `xml`, `atom`, `rss`, `ticket`, `chart_line`, `hexagon`, `access_point`.
Rejected (`cannot include`): `vpn_key`, `qr_code`, `straighten` (Google's names), `key-variant` (a hyphen), `cog`, `cog_outline`, `cogs`,
`settings_outline`, `ruler_triangle`, `ruler_square`, `qrcode_plus`, `qrcode_minus`, `key_chain`, `key_wireless`, `shield_key`,
`github`, `docker`, `key_arrow_right`, `3d_rotation`, `file_cabinet`, `ab_testing`, `abacus`, `badge_account`, `web_box`.

**Settled by [decision 1348](../decisions/1348-owner-answers-after-m5.md) section 1 and [material.md](material.md): the community set
`MaterialDesign-SVG` (pinned at `v2.1.19`, MIT) supplies the names, Google's `google/material-design-icons` the drawing where it has the same
name.** The observation follows.

These are the names of the **community Material Design Icons** set (Templarian / Pictogrammers `MaterialDesign`, hyphens written
as underscores), in an old snapshot (it has `github_circle` and `home_assistant` but not `github`, `docker`, `cogs`, `cog`). The
four corpus icons are those designs on a 24-unit grid drawn at 2x, as the alpha channel of the PNGs shows (a key lying
diagonally, `key_variant` upright, a QR code of three finder squares, a diagonal ruler). Google's `google/material-design-icons`
has none of `key_variant`, `qrcode`, `ruler`; its names for these designs are `vpn_key`, `qr_code`, `straighten`, which the oracle
**rejects**. Decision 1300 section 3 bundles Google's SVGs; with that source the names the corpus uses do not exist.
**This needed an owner decision** (now made, see above): use the MDI SVGs (`Templarian/MaterialDesign-SVG`, licence file "Pictogrammers Free
License": icons Apache 2.0, fonts Apache 2.0, code MIT, no copyright line in the file; to be confirmed) instead, pinned to a
release near the oracle's snapshot, or an alias table from Google names, which cannot cover `key_variant`. See
[decision 1313](../decisions/1313-stdlib-spec.md).

### 5.5 Judging a generator against the oracle

A regenerated icon will not match pixel for pixel (the oracle's PNG is a 16-level-style bitmap of an older drawing); the
comparator does not read `<image>` content (T1 and T2 ignore it; T3 is tracked). What must match: `<image>` count, `width`,
`height`, `x`, `y` (they follow from the layout rules in 5.2), the box sizes, the stereotype and label text, and colours as
fills of the box. Emitting an `<image>` whose `href` is an SVG data URI of the recoloured icon keeps the shape-colour sets
unchanged (an inline `<path>` would add a fill colour to T1's set), needs no AWT, and keeps the size attributes exact.

## 6. Which corpus files, in what order

| Step | Work | Repairs |
|---|---|---|
| 1 | PRE-12 subset in the preprocessor (sections 3.1 to 3.4), unit and feature cases PRE-12-*, the origin rule of decision 1313 | nothing alone; unblocks 2 |
| 2 | `<lib/file>` resolution (section 2) over bundled resources, `archimate` files (4.1), error issues for other libraries (C4 and the rest) and for unknown files | T0 of `overall-process` and `Functionaliteiten`, provided the description parser takes the expansion (the three skinparams, the style block, `-->>`, `archimate #BUSINESS ... <<x>>`) |
| 3 | `material`: `<material/common>`, icon files for `key`, `key_variant`, `qrcode`, `ruler`, the `MA_*` macros as native elements, the layout rules of 5.2, stereotype 5.3 | T0 of `aggregation`, `business_rule_validation`, `verification` (the three WHO copies follow as duplicates) |
| 4 | Stereotype sprite icons for the two ArchiMate files ([sprites.md](sprites.md) 7, the `jar:archimate` set; this step reads the same SVG resources as `sprite ... jar:archimate/...`) | T1/T2 fidelity of the two ArchiMate files; none of the 5 fails T0 for lack of it |
| 5 | Wider `material`: the rest of the icon set, with Google first and the community set as the supplement ([material.md](material.md)) | no corpus file |
| 6 | Themes from the library (`!theme archimate-X from <archimate/themes>`), the sequence support | no corpus file |

The five files then enter T1/T2 for the first time; any T1 miss needs the usual exception entry or a fix. `tewhatuora`
keeps T0.

Dependency on [sprites.md](sprites.md): the 61 SVG icons come from the same directory and are bundled once; this spec adds
nothing to its geometry. The library macros do not use `sprite ... jar:archimate`; the stereotype icon comes from the keyword
`archimate` and the stereotype name. The `material` sprite `ma_<icon>` is a different kind (a raster-style sprite in the oracle)
and has no counterpart in sprites.md.

## 7. Not measured

- Diagrams that mix a library element with a `!theme` or `skinparam` of the author beyond `skinparam nodesep/ranksep`; the
  effect of `$ARCH_*` overrides other than `$ARCH_SPECIAL_SHAPES` (the variables are plain `!global ?=` defaults).
- Material with `scale` below 0.5 or above 3, colours with alpha, icons beyond the four of the corpus (the names in 5.4 are
  only checked for acceptance, not drawn).
- Every one of the other bundled libraries (`C4`, `tupadr3`, `awslib`, ...): accepted by the oracle, not in scope.
- Error line numbers for failures inside library macro bodies (the oracle reports a library line we do not have).

## 8. Probe index (scratch, not committed)

`scratch/m5/stdlib/`: `a/` include forms and errors; `m/` material; `p/` macro-language probes (`b` to `l`), `diff/` library
against clone comparisons, `exp/` expansions checked against official output, `mini.py` the throwaway model.

## 9. Cases

PRE-12 (all with `official/`; the positive ones with `expected-preproc.pending.txt` in the `FeatureCaseTest` format, verified by
rendering the expansion and comparing it with `official/`; the file is named `.pending` so the unit test does not read it
before the preprocessor has the subset, and the implementation session renamed it to `expected-preproc.txt`, [decision 1324](../decisions/1324-stdlib-implementation.md)): `PRE-12-procedure-args`, `-procedure-overload`, `-function`, `-conditionals`, `-variables`, `-builtins`,
`-string-literals`, `-body-blocks`, `-local-library`; errors `-error-arity`, `-error-endif`, `-error-return`.

PRE-11 archimate: `-archimate-corpus-form`, `-archimate-corpus-packages`, `-archimate-elements`, `-archimate-relations`,
`-archimate-special-shapes`, `-archimate-groups`, `-archimate-include-forms` (7 blocks), `-archimate-with-material`; errors
`-error-archimate-unknown-file`, `-error-unknown-library`, `-error-archimate-no-file`, `-error-archimate-macro-arity`,
`-error-archimate-macro-typo`. `expected-lines.txt` in `-archimate-corpus-form`, `-corpus-packages`, `-elements`, `-relations`:
the library lines and the expansion (comments and blank lines removed, no origins); the implementation names the library file
in its own `expected-preproc.txt`.

PRE-11 material: `-material-corpus-form`, `-material-stereotype-shown`, `-material-scale-colour`, `-material-shapes`,
`-material-labels`, `-material-sprite-direct`, `-material-include-forms`; errors `-error-material-unknown-icon`,
`-error-material-no-common`, `-error-material-macro-case`. Added with [material.md](material.md): `-material-glyph-sets`,
`-material-names`, `-material-macro-forms`; errors `-error-material-hyphen-name`, `-error-material-new-name`,
`-error-material-two-args`, `-error-material-six-args`.

## 10. Implementation notes (decision 1324)

- Blank lines of an included file or a procedure body are output lines like any other (PRE-13); the expected expansion of
  `PRE-12-local-library` lists them. They do not change the picture.
- A standard library file is included once per block, not once per source file.
- `FeatureCaseTest` reads `expected-lines.txt` (the expansion without origins and leading white space): the four PRE-11 archimate
  files pass with the unmodified bundled library.
- Not yet drawn by the description renderer, found while running the library: the arrow words `@-->>`, `--\\` and the tilde
  family (`~->`, `~~`, `~~|>`, `<-~`, `<~~>` and their direction variants), which 35 of the 75 `Rel_*` macros use (`Rel_Assignment`,
  `Rel_Association_dir`, `Rel_Realization` and the whole `Rel_Access*` family, each with its `_Up/_Down/_Left/_Right` variants); an anonymous
  container (`cloud {`) was missing and is now accepted, named `..N` (N = elements made so far + 1); the T1 causes listed in
  decision 1324 (stereotype icon, 140 minimum width from `element { MinimumWidth }`, link label size, cluster fill).

## 11. Implementation notes (decision 1355)

- `material` is built: `<material/common>` and `<material/<icon>>` resolve to the bundled icon set ([material.md](material.md)), an icon include
  defines the sprite `ma_<icon>` (`sprite $ma_<icon> jar:material/<icon>`), and `MA_<ICON>(color, scale, alias, shape, label)` with three to five
  arguments expands, in the preprocessor, to `shape "<color:#..><$ma_<icon>{scale=S}></color>\l label" as alias <<MA ICON>>`. The `\l` form gives
  the layout of 5.2 (left-aligned block, first label line one space in) and keeps the diagram a `DESCRIPTION`; a `[ ... ]` body gives the same
  box but the oracle then calls the diagram `CLASS` (description.md, decision 0800).
- The icon is an `<image>` with an svg data URI, in the colour of the call; the fuzz invariants accept that one `<image>` form only.

## 12. Call forms of `!define` and `!definelong` (spec session 3B, PRE-06-definelong-call-forms, 2026-12-04; decision [1362](../decisions/1362-spec-round-3b.md))

Probe `PRE-06-definelong-call-forms` (16 blocks, 9 images, 5 errors). The first error of `PRE-06-define` in the older case is line 12 for the oracle and 13 for ours: the cause is the rule below, not a line-numbering difference.

**Rule P1 (pinned): a macro defined without parameters, by `!definelong NAME` or `!define NAME()` is called as `NAME()` only**, not bare.
| Block | Result |
|---|---|
| `!definelong BANNER ... !enddefinelong` then a line `BANNER` | `Syntax Error? (Assumed diagram type: sequence)` **at the call line** (5): the bare word is not expanded |
| `!definelong BANNER()` then `BANNER()` | expands (title) |
| `!definelong BANNER` (no parens) then `BANNER()` | expands: the definition with or without parens is called with parens (`definelong-noparen-defined-paren-called`: title `T1`) |
| `BANNER(1)` on a zero-parameter definition | `Function not found BANNER` at the call line (25) |
| `!define B2() A -> B` then `B2` | `Syntax Error?` at the call line (52); `B2()` expands |
| `!define B2(x) A -> x` then `B2(C)` | expands; `B2 (D)` (space before the paren) is a `Syntax Error?` at that line (65) |
| `!define BANNER title Banner` (object-like) then `BANNER` | expands: an object-like macro is called by its bare name |
| inside a message text `X -> Y : BANNER and BANNER() ok` | the bare word stays, `BANNER()` expands (`BANNER and A -> B ok`) |
| `BANNER BANNER` | `Syntax Error?` (neither expands) |
| `!define V value` then `X -> Y : V() V` | `V()` stays literal (`value()`), `V` expands: an object-like macro has no call form |

So the two kinds are disjoint: **object-like** (`!define NAME text`) is expanded by the bare name and never by `NAME()`; **function-like** (`!define NAME(...)` including empty, and `!definelong NAME` with or without parens) only by `NAME(args)` with the exact arity, no space before the paren.
**Our need:** the preprocessor's call lookup distinguishes the two kinds; `!definelong NAME` without parens is function-like with zero parameters. The line-number difference in `PRE-06-define` follows (ours expanded a bare call).

## 13. Implementation notes (decision [1364](../decisions/1364-non-graph-rules-implementation.md))

Section 12 is implemented in `Preprocessor`: `!define N(params) body` and `!definelong N[(params)]` are function-like (`fnDefines`; a parameter-less `!definelong N` is the
zero-parameter case) and are expanded only as `N(args)` with the exact arity, else the error `No matching function for N` at that line; `!define N body` stays object-like and expands by its
bare name. `PRE-06-define` now reports line 12 and expands `BANNER` as text; `PRE-06-definelong-call-forms`, `PRE-07-variables` and `PRE-11-archimate-relations` pass every tier.
The ArchiMate arrow words (`description.md` 16.2: `~`, `@`, `>>`, two backslashes, a single backslash an error) are in `Arrows`; the 26 blocks of `PRE-11-archimate-arrow-words` pass.
