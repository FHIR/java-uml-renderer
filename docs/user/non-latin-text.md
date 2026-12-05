# Non-Latin text

About a fifth of the corpus files contain text outside ASCII: accented Latin, Cyrillic, Greek, Hebrew, Arabic, Thai,
Devanagari, Chinese, Japanese and Korean. Such text needs no special syntax. Every example on this page was rendered
with the library.

```plantuml
@startuml
participant "患者" as P
participant "Врач" as D
participant "طبيب" as A
P -> D : 予約を取る
D -> A : Здравствуйте
A -> P : مرحبا
@enduml
```

## What to expect

- **Encoding.** Source files are read as UTF-8; a byte-order mark is dropped and a malformed byte becomes U+FFFD rather
  than an error (SRC-08). The SVG is UTF-8 and characters are written as themselves, with XML escaping only where XML
  needs it.
- **Order.** Text is written in logical (typed) order, one `<text>` element per run. There is no bidirectional
  reordering, no `direction` attribute and no shaping in the SVG; the browser or viewer that displays the SVG lays out
  right-to-left scripts and joins Arabic letters. Alignment is not mirrored for right-to-left text: a centred label
  stays centred, a left-aligned one stays left-aligned.
- **Width.** Every run carries a `textLength` measured on the whole run, so ligatures and joined forms are part of the
  width. In the default mode the width comes from the host's fonts and their fallback for scripts the first font
  lacks, so it can differ between machines; [Cross-platform output and fonts](cross-platform-and-fonts.md) explains this
  and the built-in metrics option.
- **Fonts.** The SVG names the font the diagram asks for (`sans-serif` by default); it does not name a per-script font.
  If a reader's device has no font for a script, the viewer substitutes one.
- **Line height** does not depend on the script.
- **Small rewrites PlantUML also makes.** An en dash `–` typed in the source is drawn as a hyphen-minus `-`; a
  no-break space counts as a blank in syntax and is trimmed at the edges of a label; `<<x>>` is drawn with guillemets
  `«x»`. These are not errors.
- **Escapes.** `<U+2192>` and `&#8594;` give the character they name ([Text and Creole](text-and-creole.md)).

## Built-in font metrics and non-Latin text

With `builtInFontMetrics(true)` the widths come from tables derived from the DejaVu and Liberation fonts. They cover
Latin, Greek and Cyrillic well. A character the tables do not have is one em wide, which is right for most CJK
ideographs and kana. Widths are added character by character with no shaping or ligatures, so Arabic, Hangul, Indic
scripts and emoji sequences can measure differently from the default mode. The SVG still names the requested font and
the viewer draws the text with its own fonts, so the drawn text can be a little wider or narrower than the space laid
out for it. See [Cross-platform output and fonts](cross-platform-and-fonts.md).

## Evidence

Features TXT-12, TXT-13, TXT-19, SRC-08 in [features.md](../features.md) §1 and §3. Behaviour:
[spec/text-nonlatin.md](../spec/text-nonlatin.md) (sections 1, 4 to 9 and 11), [decision 1327](../decisions/1327-nonlatin-implementation.md),
[spec/font-metrics.md](../spec/font-metrics.md) §3 (fixed rules of the built-in measurer).
