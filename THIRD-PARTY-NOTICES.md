# Third-party notices

java-uml-renderer is MIT-licensed (see [LICENSE](LICENSE)). It bundles, or generates resources from, the
third-party works below. Each is used under its own licence, from its own upstream, per
[decision 1300](docs/decisions/1300-standard-library-icons-and-scope.md). No part of PlantUML is bundled.

Exact upstream commits and per-file hashes are recorded by the generators in `tools/stdlib/` in
`tools/stdlib/lock/*.lock.json`. A change that bundles a new source updates this file in the same change.

| Work | Upstream | Licence | Used for | Status |
|-|-|-|-|-|
| Archimate-PlantUML | https://github.com/plantuml-stdlib/Archimate-PlantUML (commit `12f7a140bdd4d9f82ec730b8ac51f2294e45f53e`, v3.2.3) | MIT | `jar:archimate/…` SVG sprites (61 + 8 aliases) and the `!include <archimate/…>` library macros and themes | Bundled for the sprites (WP-5.3, `tools/stdlib/gen_archimate_sprites.py`, lock `tools/stdlib/lock/archimate-sprites.lock.json`, resource `org/hl7/fhir/uml/text/sprites/archimate.tsv`); and the library files themselves (`Archimate.puml`, `ArchimateSequenceDiagramSupport.puml`, `ArchimateSprites.puml`, `themes/*.puml`, copied verbatim, so `!include <archimate/…>` works) under `org/hl7/fhir/uml/preproc/stdlib/archimate/` (WP-5.6, `tools/stdlib/gen_archimate_puml.py`, lock `tools/stdlib/lock/archimate-puml.lock.json`) |
| DejaVu Fonts | https://github.com/dejavu-fonts/dejavu-fonts (release 2.37, tag `version_2_37`, commit `0eda8a319c08835009849583cd090bb5b141ce25`) | Bitstream Vera and Arev font licences; DejaVu changes in the public domain (archived `LICENSE`, reproduced below) | Advance widths, vertical metrics and printable ASCII outlines for the opt-in built-in font metrics (`RenderRequest.builtInFontMetrics(true)`, decision 1395): default sans and generic monospace | Bundled as derived data (WP-7.4, `tools/stdlib/gen_fontmetrics.py`, lock `tools/stdlib/lock/fontmetrics-dejavu.lock.json`): every file in `org/hl7/fhir/uml/text/fontmetrics/set-1/`, that is `set-1/advances.bin` and `set-1/spot-outlines.tsv`, wholly under this licence; no font file is bundled |
| Liberation Fonts | https://github.com/liberationfonts/liberation-fonts (release 2.1.5, tag `2.1.5`, commit `4b0192046158094654e865245832c66d2104219e`) | OFL-1.1 (archived `LICENSE`, reproduced below) | Advance widths and vertical metrics for the opt-in built-in font metrics: the Arial-like sans, generic serif and Courier New aliases | Bundled as derived data under OFL-1.1 (WP-7.4, `tools/stdlib/gen_fontmetrics.py`, lock `tools/stdlib/lock/fontmetrics-liberation.lock.json`): every file in `org/hl7/fhir/uml/text/fontmetrics/set-2/`, that is `set-2/advances.bin`, wholly under OFL-1.1; no font file is bundled |
| Material Design Icons | https://github.com/google/material-design-icons (commit `10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7`, 2026-10-23) | Apache-2.0 | Drawings of the `<material/…>` icons whose name the community set shares, from `src/*/*/materialicons/24px.svg` (first choice, decisions 1348 and 1349) | Bundled (WP-5.6, `tools/stdlib/gen_material.py`): 355 drawings in `org/hl7/fhir/uml/text/material/icons.tsv`, `source` column `google` (lock: `tools/stdlib/lock/material-google.lock.json`) |
| Material Design Icons (community) | https://github.com/Templarian/MaterialDesign-SVG (tag `v2.1.19`, commit `78b94a6f95896c0f618b888f95d5cfd6b3e94b5e`, 2017-12-06) | MIT (`LICENSE` at that commit: "Copyright (c) 2017 Austin Andrews") | The names behind `<material/…>` and the drawings Google does not have (decisions 1348 and 1349); the set includes third-party brand logos, bundled for parity with the reference tool (decision 1355) | Bundled (WP-5.6, `tools/stdlib/gen_material.py`): 1,764 drawings (of 2,119 names) in the same `icons.tsv`, `source` column `community` (lock: `tools/stdlib/lock/material-community.lock.json`) |
| Open Iconic | https://github.com/iconic/open-iconic | MIT (icons) | `<&name>` icons in text, from the SVG sources (the SIL OFL font files are not used) | Bundled: `org.hl7.fhir.uml.core/src/main/resources/org/hl7/fhir/uml/text/openiconic/icons.tsv`, generated from commit `1d1e8885c5031874b32f4e480e371ce2b1c24144` (lock: `tools/stdlib/lock/open-iconic.lock.json`) |


## Test-only SVG rasterisation

Maven resolves the following dependencies only for tests in `org.hl7.fhir.uml.conformance`. The project
does not bundle or ship these artifacts. They rasterise SVG for T3 and decode embedded PNG images.
The licence declarations come from the published Maven POMs and, for XML Commons, the archives'
`license/` notices.

| Test dependency | Version | Licence |
|-|-|-|
| Apache Batik (`org.apache.xmlgraphics`) modules `batik-transcoder`, `batik-codec`, `batik-anim`, `batik-awt-util`, `batik-bridge`, `batik-constants`, `batik-css`, `batik-dom`, `batik-ext`, `batik-gvt`, `batik-i18n`, `batik-parser`, `batik-script`, `batik-shared-resources`, `batik-svg-dom`, `batik-svggen`, `batik-util`, `batik-xml` | 1.19 | Apache-2.0 |
| Apache XML Graphics Commons (`org.apache.xmlgraphics:xmlgraphics-commons`) | 2.11 | Apache-2.0 |
| Apache Commons IO (`commons-io:commons-io`) | 2.17.0 | Apache-2.0 |
| Apache Commons Logging (`commons-logging:commons-logging`) | 1.3.0 | Apache-2.0 |
| Apache XML Commons XML APIs (`xml-apis:xml-apis`) | 1.4.01 | Apache-2.0, SAX public-domain notice, W3C Software and Document notices for DOM |
| Apache XML Commons XML APIs Extensions (`xml-apis:xml-apis-ext`) | 1.3.04 | Apache-2.0, W3C Software and Document notices for DOM and W3C Software notice for SAC |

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

## DejaVu Fonts

The built-in font metrics resources in the directory `org/hl7/fhir/uml/text/fontmetrics/set-1/`, namely
`org/hl7/fhir/uml/text/fontmetrics/set-1/advances.bin` and `org/hl7/fhir/uml/text/fontmetrics/set-1/spot-outlines.tsv`,
are derived only from DejaVu Sans and DejaVu Sans Mono, and each of these files is wholly under the licence below. They
come from the DejaVu Fonts 2.37 release (https://github.com/dejavu-fonts/dejavu-fonts/releases/tag/version_2_37, tag
`version_2_37`, commit `0eda8a319c08835009849583cd090bb5b141ce25`), TTF archive `dejavu-fonts-ttf-2.37.tar.bz2`
(SHA-256 `fa9ca4d13871dd122f61258a80d01751d603b4d3ee14095d65453b4e846e17d7`). `tools/stdlib/gen_fontmetrics.py`
extracts the advance widths, the vertical metrics and the printable ASCII outlines of the regular and bold faces
from the static regular, bold, oblique and bold-oblique files; `tools/stdlib/lock/fontmetrics-dejavu.lock.json`
records every file read and every output hash. They are modified font data under the licence below and are
distributed only as part of this renderer, not sold by themselves. The resources carry neutral numeric identifiers,
no font names and no hinting programs; nothing in this project is endorsed by the copyright holders named below. The
archive's licence also covers a separate Math face, which is not read. Licence text reproduced verbatim from the
archived `LICENSE` file (SHA-256 `7a083b136e64d064794c3419751e5c7dd10d2f64c108fe5ba161eae5e5958a93`):

```
Fonts are (c) Bitstream (see below). DejaVu changes are in public domain.
Glyphs imported from Arev fonts are (c) Tavmjong Bah (see below)


Bitstream Vera Fonts Copyright
------------------------------

Copyright (c) 2003 by Bitstream, Inc. All Rights Reserved. Bitstream Vera is
a trademark of Bitstream, Inc.

Permission is hereby granted, free of charge, to any person obtaining a copy
of the fonts accompanying this license ("Fonts") and associated
documentation files (the "Font Software"), to reproduce and distribute the
Font Software, including without limitation the rights to use, copy, merge,
publish, distribute, and/or sell copies of the Font Software, and to permit
persons to whom the Font Software is furnished to do so, subject to the
following conditions:

The above copyright and trademark notices and this permission notice shall
be included in all copies of one or more of the Font Software typefaces.

The Font Software may be modified, altered, or added to, and in particular
the designs of glyphs or characters in the Fonts may be modified and
additional glyphs or characters may be added to the Fonts, only if the fonts
are renamed to names not containing either the words "Bitstream" or the word
"Vera".

This License becomes null and void to the extent applicable to Fonts or Font
Software that has been modified and is distributed under the "Bitstream
Vera" names.

The Font Software may be sold as part of a larger software package but no
copy of one or more of the Font Software typefaces may be sold by itself.

THE FONT SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS
OR IMPLIED, INCLUDING BUT NOT LIMITED TO ANY WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT OF COPYRIGHT, PATENT,
TRADEMARK, OR OTHER RIGHT. IN NO EVENT SHALL BITSTREAM OR THE GNOME
FOUNDATION BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, INCLUDING
ANY GENERAL, SPECIAL, INDIRECT, INCIDENTAL, OR CONSEQUENTIAL DAMAGES,
WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF
THE USE OR INABILITY TO USE THE FONT SOFTWARE OR FROM OTHER DEALINGS IN THE
FONT SOFTWARE.

Except as contained in this notice, the names of Gnome, the Gnome
Foundation, and Bitstream Inc., shall not be used in advertising or
otherwise to promote the sale, use or other dealings in this Font Software
without prior written authorization from the Gnome Foundation or Bitstream
Inc., respectively. For further information, contact: fonts at gnome dot
org.

Arev Fonts Copyright
------------------------------

Copyright (c) 2006 by Tavmjong Bah. All Rights Reserved.

Permission is hereby granted, free of charge, to any person obtaining
a copy of the fonts accompanying this license ("Fonts") and
associated documentation files (the "Font Software"), to reproduce
and distribute the modifications to the Bitstream Vera Font Software,
including without limitation the rights to use, copy, merge, publish,
distribute, and/or sell copies of the Font Software, and to permit
persons to whom the Font Software is furnished to do so, subject to
the following conditions:

The above copyright and trademark notices and this permission notice
shall be included in all copies of one or more of the Font Software
typefaces.

The Font Software may be modified, altered, or added to, and in
particular the designs of glyphs or characters in the Fonts may be
modified and additional glyphs or characters may be added to the
Fonts, only if the fonts are renamed to names not containing either
the words "Tavmjong Bah" or the word "Arev".

This License becomes null and void to the extent applicable to Fonts
or Font Software that has been modified and is distributed under the 
"Tavmjong Bah Arev" names.

The Font Software may be sold as part of a larger software package but
no copy of one or more of the Font Software typefaces may be sold by
itself.

THE FONT SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO ANY WARRANTIES OF
MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT
OF COPYRIGHT, PATENT, TRADEMARK, OR OTHER RIGHT. IN NO EVENT SHALL
TAVMJONG BAH BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
INCLUDING ANY GENERAL, SPECIAL, INDIRECT, INCIDENTAL, OR CONSEQUENTIAL
DAMAGES, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
FROM, OUT OF THE USE OR INABILITY TO USE THE FONT SOFTWARE OR FROM
OTHER DEALINGS IN THE FONT SOFTWARE.

Except as contained in this notice, the name of Tavmjong Bah shall not
be used in advertising or otherwise to promote the sale, use or other
dealings in this Font Software without prior written authorization
from Tavmjong Bah. For further information, contact: tavmjong @ free
. fr.

TeX Gyre DJV Math
-----------------
Fonts are (c) Bitstream (see below). DejaVu changes are in public domain.

Math extensions done by B. Jackowski, P. Strzelczyk and P. Pianowski
(on behalf of TeX users groups) are in public domain.

Letters imported from Euler Fraktur from AMSfonts are (c) American
Mathematical Society (see below).
Bitstream Vera Fonts Copyright
Copyright (c) 2003 by Bitstream, Inc. All Rights Reserved. Bitstream Vera
is a trademark of Bitstream, Inc.

Permission is hereby granted, free of charge, to any person obtaining a copy
of the fonts accompanying this license (“Fonts”) and associated
documentation
files (the “Font Software”), to reproduce and distribute the Font Software,
including without limitation the rights to use, copy, merge, publish,
distribute,
and/or sell copies of the Font Software, and to permit persons  to whom
the Font Software is furnished to do so, subject to the following
conditions:

The above copyright and trademark notices and this permission notice
shall be
included in all copies of one or more of the Font Software typefaces.

The Font Software may be modified, altered, or added to, and in particular
the designs of glyphs or characters in the Fonts may be modified and
additional
glyphs or characters may be added to the Fonts, only if the fonts are
renamed
to names not containing either the words “Bitstream” or the word “Vera”.

This License becomes null and void to the extent applicable to Fonts or
Font Software
that has been modified and is distributed under the “Bitstream Vera”
names.

The Font Software may be sold as part of a larger software package but
no copy
of one or more of the Font Software typefaces may be sold by itself.

THE FONT SOFTWARE IS PROVIDED “AS IS”, WITHOUT WARRANTY OF ANY KIND, EXPRESS
OR IMPLIED, INCLUDING BUT NOT LIMITED TO ANY WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT OF COPYRIGHT, PATENT,
TRADEMARK, OR OTHER RIGHT. IN NO EVENT SHALL BITSTREAM OR THE GNOME
FOUNDATION
BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, INCLUDING ANY GENERAL,
SPECIAL, INDIRECT, INCIDENTAL, OR CONSEQUENTIAL DAMAGES, WHETHER IN AN
ACTION
OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF THE USE OR
INABILITY TO USE
THE FONT SOFTWARE OR FROM OTHER DEALINGS IN THE FONT SOFTWARE.
Except as contained in this notice, the names of GNOME, the GNOME
Foundation,
and Bitstream Inc., shall not be used in advertising or otherwise to promote
the sale, use or other dealings in this Font Software without prior written
authorization from the GNOME Foundation or Bitstream Inc., respectively.
For further information, contact: fonts at gnome dot org.

AMSFonts (v. 2.2) copyright

The PostScript Type 1 implementation of the AMSFonts produced by and
previously distributed by Blue Sky Research and Y&Y, Inc. are now freely
available for general use. This has been accomplished through the
cooperation
of a consortium of scientific publishers with Blue Sky Research and Y&Y.
Members of this consortium include:

Elsevier Science IBM Corporation Society for Industrial and Applied
Mathematics (SIAM) Springer-Verlag American Mathematical Society (AMS)

In order to assure the authenticity of these fonts, copyright will be
held by
the American Mathematical Society. This is not meant to restrict in any way
the legitimate use of the fonts, such as (but not limited to) electronic
distribution of documents containing these fonts, inclusion of these fonts
into other public domain or commercial font collections or computer
applications, use of the outline data to create derivative fonts and/or
faces, etc. However, the AMS does require that the AMS copyright notice be
removed from any derivative versions of the fonts which have been altered in
any way. In addition, to ensure the fidelity of TeX documents using Computer
Modern fonts, Professor Donald Knuth, creator of the Computer Modern faces,
has requested that any alterations which yield different font metrics be
given a different name.

$Id$
```

## Liberation Fonts

The built-in font metrics resource in the directory `org/hl7/fhir/uml/text/fontmetrics/set-2/`, namely
`org/hl7/fhir/uml/text/fontmetrics/set-2/advances.bin`, is derived only from Liberation Sans, Liberation Serif and
Liberation Mono, and the whole file is under the SIL Open Font License 1.1. It comes from the Liberation Fonts 2.1.5
release (https://github.com/liberationfonts/liberation-fonts/releases/tag/2.1.5, tag `2.1.5`, commit
`4b0192046158094654e865245832c66d2104219e`), TTF archive `liberation-fonts-ttf-2.1.5.tar.gz` (SHA-256
`7191c669bf38899f73a2094ed00f7b800553364f90e2637010a69c0e268f25d0`). `tools/stdlib/gen_fontmetrics.py` extracts the
advance widths and vertical metrics of the regular, bold, italic and bold-italic files;
`tools/stdlib/lock/fontmetrics-liberation.lock.json` records every file read and every output hash. This derived
data is redistributed under the SIL Open Font License 1.1, with the licence intact, bundled with this separately
licensed software and not sold by itself. The data carries neutral numeric identifiers; the upstream font names
appear in this project only for attribution and to recognise font family names written in diagrams, never as the name
of the derived data, and nothing in this project is endorsed by the copyright holders named below. Licence text
reproduced verbatim from the archived `LICENSE` file (SHA-256
`93fed46019c38bbe566b479d22148e2e8a1e85ada614accb0211c37b2c61c19b`):

```
Digitized data copyright (c) 2010 Google Corporation
	with Reserved Font Arimo, Tinos and Cousine.
Copyright (c) 2012 Red Hat, Inc.
	with Reserved Font Name Liberation.

This Font Software is licensed under the SIL Open Font License,
Version 1.1.

This license is copied below, and is also available with a FAQ at:
http://scripts.sil.org/OFL

SIL OPEN FONT LICENSE Version 1.1 - 26 February 2007

PREAMBLE The goals of the Open Font License (OFL) are to stimulate
worldwide development of collaborative font projects, to support the font
creation efforts of academic and linguistic communities, and to provide
a free and open framework in which fonts may be shared and improved in
partnership with others.

The OFL allows the licensed fonts to be used, studied, modified and
redistributed freely as long as they are not sold by themselves.
The fonts, including any derivative works, can be bundled, embedded,
redistributed and/or sold with any software provided that any reserved
names are not used by derivative works.  The fonts and derivatives,
however, cannot be released under any other type of license.  The
requirement for fonts to remain under this license does not apply to
any document created using the fonts or their derivatives.

 

DEFINITIONS
"Font Software" refers to the set of files released by the Copyright
Holder(s) under this license and clearly marked as such.
This may include source files, build scripts and documentation.

"Reserved Font Name" refers to any names specified as such after the
copyright statement(s).

"Original Version" refers to the collection of Font Software components
as distributed by the Copyright Holder(s).

"Modified Version" refers to any derivative made by adding to, deleting,
or substituting ? in part or in whole ?
any of the components of the Original Version, by changing formats or
by porting the Font Software to a new environment.

"Author" refers to any designer, engineer, programmer, technical writer
or other person who contributed to the Font Software.


PERMISSION & CONDITIONS

Permission is hereby granted, free of charge, to any person obtaining a
copy of the Font Software, to use, study, copy, merge, embed, modify,
redistribute, and sell modified and unmodified copies of the Font
Software, subject to the following conditions:

1) Neither the Font Software nor any of its individual components,in
   Original or Modified Versions, may be sold by itself.

2) Original or Modified Versions of the Font Software may be bundled,
   redistributed and/or sold with any software, provided that each copy
   contains the above copyright notice and this license. These can be
   included either as stand-alone text files, human-readable headers or
   in the appropriate machine-readable metadata fields within text or
   binary files as long as those fields can be easily viewed by the user.

3) No Modified Version of the Font Software may use the Reserved Font
   Name(s) unless explicit written permission is granted by the
   corresponding Copyright Holder. This restriction only applies to the
   primary font name as presented to the users.

4) The name(s) of the Copyright Holder(s) or the Author(s) of the Font
   Software shall not be used to promote, endorse or advertise any
   Modified Version, except to acknowledge the contribution(s) of the
   Copyright Holder(s) and the Author(s) or with their explicit written
   permission.

5) The Font Software, modified or unmodified, in part or in whole, must
   be distributed entirely under this license, and must not be distributed
   under any other license. The requirement for fonts to remain under
   this license does not apply to any document created using the Font
   Software.


 
TERMINATION
This license becomes null and void if any of the above conditions are not met.

 

DISCLAIMER
THE FONT SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO ANY WARRANTIES OF
MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT
OF COPYRIGHT, PATENT, TRADEMARK, OR OTHER RIGHT.  IN NO EVENT SHALL THE
COPYRIGHT HOLDER BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
INCLUDING ANY GENERAL, SPECIAL, INDIRECT, INCIDENTAL, OR CONSEQUENTIAL
DAMAGES, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
FROM, OUT OF THE USE OR INABILITY TO USE THE FONT SOFTWARE OR FROM OTHER
DEALINGS IN THE FONT SOFTWARE.

```

## Material Design Icons (Google)

Icons from https://github.com/google/material-design-icons at commit `10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7` (the classic Material
Icons, `src/<category>/<name>/materialicons/24px.svg`). The repository's `LICENSE` is the unmodified Apache License, Version 2.0 text below
(it does not name a copyright holder; the README states that the icons are made available under that licence). Generated resources are
modified (converted) forms of the upstream SVG files. Licence text reproduced verbatim from the upstream `LICENSE` file (SHA-256 of the
file, which has no final newline, `58d1e17ffe5109a7ae296caafcadfdbe6a7d176f0bc4ab01e12a689b0499d8bd`):

```

                                 Apache License
                           Version 2.0, January 2004
                        http://www.apache.org/licenses/

   TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION

   1. Definitions.

      "License" shall mean the terms and conditions for use, reproduction,
      and distribution as defined by Sections 1 through 9 of this document.

      "Licensor" shall mean the copyright owner or entity authorized by
      the copyright owner that is granting the License.

      "Legal Entity" shall mean the union of the acting entity and all
      other entities that control, are controlled by, or are under common
      control with that entity. For the purposes of this definition,
      "control" means (i) the power, direct or indirect, to cause the
      direction or management of such entity, whether by contract or
      otherwise, or (ii) ownership of fifty percent (50%) or more of the
      outstanding shares, or (iii) beneficial ownership of such entity.

      "You" (or "Your") shall mean an individual or Legal Entity
      exercising permissions granted by this License.

      "Source" form shall mean the preferred form for making modifications,
      including but not limited to software source code, documentation
      source, and configuration files.

      "Object" form shall mean any form resulting from mechanical
      transformation or translation of a Source form, including but
      not limited to compiled object code, generated documentation,
      and conversions to other media types.

      "Work" shall mean the work of authorship, whether in Source or
      Object form, made available under the License, as indicated by a
      copyright notice that is included in or attached to the work
      (an example is provided in the Appendix below).

      "Derivative Works" shall mean any work, whether in Source or Object
      form, that is based on (or derived from) the Work and for which the
      editorial revisions, annotations, elaborations, or other modifications
      represent, as a whole, an original work of authorship. For the purposes
      of this License, Derivative Works shall not include works that remain
      separable from, or merely link (or bind by name) to the interfaces of,
      the Work and Derivative Works thereof.

      "Contribution" shall mean any work of authorship, including
      the original version of the Work and any modifications or additions
      to that Work or Derivative Works thereof, that is intentionally
      submitted to Licensor for inclusion in the Work by the copyright owner
      or by an individual or Legal Entity authorized to submit on behalf of
      the copyright owner. For the purposes of this definition, "submitted"
      means any form of electronic, verbal, or written communication sent
      to the Licensor or its representatives, including but not limited to
      communication on electronic mailing lists, source code control systems,
      and issue tracking systems that are managed by, or on behalf of, the
      Licensor for the purpose of discussing and improving the Work, but
      excluding communication that is conspicuously marked or otherwise
      designated in writing by the copyright owner as "Not a Contribution."

      "Contributor" shall mean Licensor and any individual or Legal Entity
      on behalf of whom a Contribution has been received by Licensor and
      subsequently incorporated within the Work.

   2. Grant of Copyright License. Subject to the terms and conditions of
      this License, each Contributor hereby grants to You a perpetual,
      worldwide, non-exclusive, no-charge, royalty-free, irrevocable
      copyright license to reproduce, prepare Derivative Works of,
      publicly display, publicly perform, sublicense, and distribute the
      Work and such Derivative Works in Source or Object form.

   3. Grant of Patent License. Subject to the terms and conditions of
      this License, each Contributor hereby grants to You a perpetual,
      worldwide, non-exclusive, no-charge, royalty-free, irrevocable
      (except as stated in this section) patent license to make, have made,
      use, offer to sell, sell, import, and otherwise transfer the Work,
      where such license applies only to those patent claims licensable
      by such Contributor that are necessarily infringed by their
      Contribution(s) alone or by combination of their Contribution(s)
      with the Work to which such Contribution(s) was submitted. If You
      institute patent litigation against any entity (including a
      cross-claim or counterclaim in a lawsuit) alleging that the Work
      or a Contribution incorporated within the Work constitutes direct
      or contributory patent infringement, then any patent licenses
      granted to You under this License for that Work shall terminate
      as of the date such litigation is filed.

   4. Redistribution. You may reproduce and distribute copies of the
      Work or Derivative Works thereof in any medium, with or without
      modifications, and in Source or Object form, provided that You
      meet the following conditions:

      (a) You must give any other recipients of the Work or
          Derivative Works a copy of this License; and

      (b) You must cause any modified files to carry prominent notices
          stating that You changed the files; and

      (c) You must retain, in the Source form of any Derivative Works
          that You distribute, all copyright, patent, trademark, and
          attribution notices from the Source form of the Work,
          excluding those notices that do not pertain to any part of
          the Derivative Works; and

      (d) If the Work includes a "NOTICE" text file as part of its
          distribution, then any Derivative Works that You distribute must
          include a readable copy of the attribution notices contained
          within such NOTICE file, excluding those notices that do not
          pertain to any part of the Derivative Works, in at least one
          of the following places: within a NOTICE text file distributed
          as part of the Derivative Works; within the Source form or
          documentation, if provided along with the Derivative Works; or,
          within a display generated by the Derivative Works, if and
          wherever such third-party notices normally appear. The contents
          of the NOTICE file are for informational purposes only and
          do not modify the License. You may add Your own attribution
          notices within Derivative Works that You distribute, alongside
          or as an addendum to the NOTICE text from the Work, provided
          that such additional attribution notices cannot be construed
          as modifying the License.

      You may add Your own copyright statement to Your modifications and
      may provide additional or different license terms and conditions
      for use, reproduction, or distribution of Your modifications, or
      for any such Derivative Works as a whole, provided Your use,
      reproduction, and distribution of the Work otherwise complies with
      the conditions stated in this License.

   5. Submission of Contributions. Unless You explicitly state otherwise,
      any Contribution intentionally submitted for inclusion in the Work
      by You to the Licensor shall be under the terms and conditions of
      this License, without any additional terms or conditions.
      Notwithstanding the above, nothing herein shall supersede or modify
      the terms of any separate license agreement you may have executed
      with Licensor regarding such Contributions.

   6. Trademarks. This License does not grant permission to use the trade
      names, trademarks, service marks, or product names of the Licensor,
      except as required for reasonable and customary use in describing the
      origin of the Work and reproducing the content of the NOTICE file.

   7. Disclaimer of Warranty. Unless required by applicable law or
      agreed to in writing, Licensor provides the Work (and each
      Contributor provides its Contributions) on an "AS IS" BASIS,
      WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
      implied, including, without limitation, any warranties or conditions
      of TITLE, NON-INFRINGEMENT, MERCHANTABILITY, or FITNESS FOR A
      PARTICULAR PURPOSE. You are solely responsible for determining the
      appropriateness of using or redistributing the Work and assume any
      risks associated with Your exercise of permissions under this License.

   8. Limitation of Liability. In no event and under no legal theory,
      whether in tort (including negligence), contract, or otherwise,
      unless required by applicable law (such as deliberate and grossly
      negligent acts) or agreed to in writing, shall any Contributor be
      liable to You for damages, including any direct, indirect, special,
      incidental, or consequential damages of any character arising as a
      result of this License or out of the use or inability to use the
      Work (including but not limited to damages for loss of goodwill,
      work stoppage, computer failure or malfunction, or any and all
      other commercial damages or losses), even if such Contributor
      has been advised of the possibility of such damages.

   9. Accepting Warranty or Additional Liability. While redistributing
      the Work or Derivative Works thereof, You may choose to offer,
      and charge a fee for, acceptance of support, warranty, indemnity,
      or other liability obligations and/or rights consistent with this
      License. However, in accepting such obligations, You may act only
      on Your own behalf and on Your sole responsibility, not on behalf
      of any other Contributor, and only if You agree to indemnify,
      defend, and hold each Contributor harmless for any liability
      incurred by, or claims asserted against, such Contributor by reason
      of your accepting any such warranty or additional liability.

   END OF TERMS AND CONDITIONS

   APPENDIX: How to apply the Apache License to your work.

      To apply the Apache License to your work, attach the following
      boilerplate notice, with the fields enclosed by brackets "[]"
      replaced with your own identifying information. (Don't include
      the brackets!)  The text should be enclosed in the appropriate
      comment syntax for the file format. We also recommend that a
      file or class name and description of purpose be included on the
      same "printed page" as the copyright notice for easier
      identification within third-party archives.

   Copyright [yyyy] [name of copyright owner]

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
```

## Material Design Icons (community)

Icons from https://github.com/Templarian/MaterialDesign-SVG, tag `v2.1.19` (commit `78b94a6f95896c0f618b888f95d5cfd6b3e94b5e`),
`svg/*.svg`, converted to the resource format by the generator `tools/stdlib/gen_material.py` (modified: path data only). The brand logos in the set remain the marks of
their owners. The upstream `meta.json` at that commit names `Google` in the `author` field of 485 of the 1,764 icons bundled
from this set (read from the pinned checkout by `gen_material.py`; the names are listed under `upstream_author.google` in
`tools/stdlib/lock/material-community.lock.json`; decision 1368); the Apache-2.0 text of the Google set is reproduced in the
section above. Licence text reproduced verbatim from the repository `LICENSE` at that commit (SHA-256
`3d3124173572322b4dd2d04a1895e2b20079e473e40bc837189c43f0a5f271ec`):

```
MIT License

Copyright (c) 2017 Austin Andrews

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
