# JSON and YAML

`@startjson` ... `@endjson` and `@startyaml` ... `@endyaml` draw a data structure as nested tables: one box per object or
mapping, one row per key, and arrays or sequences as lists. IGs use them to show example resources. Every example on
this page was rendered with the library.

## JSON

```plantuml
@startjson
#highlight "name"
{
  "resourceType": "Patient",
  "name": [ { "family": "Chalmers", "given": ["Peter", "James"] } ],
  "active": true,
  "deceased": null,
  "multipleBirth": 2
}
@endjson
```

| Construct | Behaviour | Feature |
|-|-|-|
| The body | One JSON value: object, array, string, number, `true`, `false` or `null`. Keys are shown without quotes, in source order; standard escapes are decoded. | JSN-01 |
| Booleans and null | `true` and `false` are drawn with a check-box mark, `null` with the `␀` symbol. | JSN-01 |
| Highlight | `#highlight "key"` before the data marks that row; a path into nested values is written `"a" / "b"`, array positions as quoted numbers (`"entry" / "0" / "resource"`). | JSN-03 |
| Creole in string values | `<b>`, `**bold**`, `//italic//`, `[[url label]]` | JSN-01 |
| Page settings and styles | `title`, `header`, `footer`, `caption`, `legend`; `<style>` with `jsonDiagram { node { BackgroundColor ... } }` | JSN-01 |

```plantuml
@startjson
<style>
jsonDiagram {
  node {
    BackgroundColor #F0FFF0
  }
}
</style>
#highlight "a" / "b"
{"a": {"b": 1}, "c": "x"}
@endjson
```

## YAML

```plantuml
@startyaml
resourceType: Observation
status: final
code:
  coding:
    - system: http://loinc.org
      code: 8867-4
valueQuantity:
  value: 72
  unit: beats/min
@endyaml
```

| Construct | Behaviour | Feature |
|-|-|-|
| Mappings and sequences | `key: value` nested by indentation; `- item` sequences, also of mappings; inline `[x, y, z]` becomes a list | JSN-02 |
| Scalars | Quotes around strings are removed; inner spaces are kept; `#` comments are ignored | JSN-02 |
| Inline mapping | `{k: v}` is shown as text, as PlantUML does | JSN-02 |
| Highlight | `#highlight "key"`, as for JSON | JSN-03 |

## Data that is not understood

Invalid data within the configured limits draws a one-line banner, as in PlantUML, in this renderer's own words (the
line has the same place and length as PlantUML's, its text differs; decision 1434).

| Input | Image text |
|-|-|
| JSON that is truncated, has two top-level values, or is not JSON | `These lines cannot be read as JSON data` |
| YAML with a `---` document marker or a block scalar (`a: |`, `a: >`) | `These lines cannot be read as YAML data` |

```plantuml
@startjson
{ "a": 1,
@endjson
```

If a generated diagram shows that line, check the data with a JSON or YAML validator. An unclosed YAML inline list
(`key: [unclosed`) is not reported either: the text after the colon is shown as a plain value.

Exceeding the element, nesting or SVG character limit produces an error and no image.
See [Limits](error-model.md#limits) for what each limit counts.

## Evidence

Features JSN-01 to JSN-03 in [features.md](../features.md) §13. Behaviour: [spec/data.md](../spec/data.md) (sections 1 to
6). Corpus result: 3 of 4 rendered JSON files and the one YAML file pass T2; the JSON file that does not is described in
[Known differences](differences.md#open-causes-the-maintainers-stopped-on).
