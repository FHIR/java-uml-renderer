# Third-party notices

java-uml-renderer is MIT-licensed (see [LICENSE](LICENSE)). It bundles, or generates resources from, the
third-party works below. Each is used under its own licence, from its own upstream, per
[decision 1300](docs/decisions/1300-standard-library-icons-and-scope.md). No part of PlantUML is bundled.

Exact upstream commits and per-file hashes are recorded by the generators in `tools/stdlib/` in
`tools/stdlib/lock/*.lock.json`. A change that bundles a new source updates this file in the same change.

| Work | Upstream | Licence | Used for | Status |
|-|-|-|-|-|
| Archimate-PlantUML | https://github.com/plantuml-stdlib/Archimate-PlantUML (commit `12f7a140bdd4d9f82ec730b8ac51f2294e45f53e`, v3.2.3) | MIT | `jar:archimate/…` SVG sprites (61 + 8 aliases) and the `!include <archimate/…>` library macros and themes | Bundled for the sprites (WP-5.3, `tools/stdlib/gen_archimate_sprites.py`, lock `tools/stdlib/lock/archimate-sprites.lock.json`, resource `org/hl7/fhir/uml/text/sprites/archimate.tsv`); and the library files themselves (`Archimate.puml`, `ArchimateSequenceDiagramSupport.puml`, `ArchimateSprites.puml`, `themes/*.puml`, copied verbatim, so `!include <archimate/…>` works) under `org/hl7/fhir/uml/preproc/stdlib/archimate/` (WP-5.6, `tools/stdlib/gen_archimate_puml.py`, lock `tools/stdlib/lock/archimate-puml.lock.json`) |
| Material Design Icons | https://github.com/google/material-design-icons | Apache-2.0 | Icons behind `!include <material/…>`, regenerated from the SVG sources (first choice, decision 1348) | Planned (WP-5.6) |
| Material Design Icons (community) | https://github.com/Templarian/MaterialDesign-SVG | MIT (per owner; licence text confirmed against the pinned release before bundling) | Supplement for `<material/…>` names Google does not have (decision 1348) | Planned (WP-5.6) |
| Open Iconic | https://github.com/iconic/open-iconic | MIT (icons) | `<&name>` icons in text, from the SVG sources (the SIL OFL font files are not used) | Bundled: `org.hl7.fhir.uml.core/src/main/resources/org/hl7/fhir/uml/text/openiconic/icons.tsv`, generated from commit `1d1e8885c5031874b32f4e480e371ce2b1c24144` (lock: `tools/stdlib/lock/open-iconic.lock.json`) |

---

## Archimate-PlantUML

Sprites and the library `.puml` files bundled from commit `12f7a140bdd4d9f82ec730b8ac51f2294e45f53e`, which the generators in `tools/stdlib/` read from the
upstream's own repository (the library files are copied without change). Licence text reproduced from the upstream `LICENSE` file:

```
MIT License

Copyright (c) 2019 Ebby Peter

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Material Design Icons

Copyright Google LLC. Licensed under the Apache License, Version 2.0
(https://www.apache.org/licenses/LICENSE-2.0). The full licence text is reproduced from the upstream
`LICENSE` file by the generator when the resources are bundled. Generated resources are modified
(converted) forms of the upstream SVG files.

## Open Iconic

Icons from https://github.com/iconic/open-iconic at commit `1d1e8885c5031874b32f4e480e371ce2b1c24144`
(`svg/*.svg`), converted to the path-data resource above by `tools/stdlib/gen_openiconic.py`. The font files in
the upstream repository (SIL OFL, `FONT-LICENSE`) are not used. Licence text reproduced verbatim from the
upstream `ICON-LICENSE` file:

```
The MIT License (MIT)

Copyright (c) 2014 Waybury

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in
all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
THE SOFTWARE.
```
