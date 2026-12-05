# SRC-02-start-token-attached

Everything attached to `@startuml` up to the first white space is part of the start token, not a name:
`@startuml-dash`, `@startuml_us`, `@startuml:colon`, `@startuml"q"` and `@startuml(foo)` are unnamed and take
`case`, `case_001` to `case_004`. A tab separates like a space (`tabbed.svg`), and a quoted name after an attached
`(id=foo)` is used without its quotes (`quoted name.svg`). The last, plain unnamed block is `case_005`
(spec/image-names.md 2.5, K01, H01). Recorded for decision 1417.
