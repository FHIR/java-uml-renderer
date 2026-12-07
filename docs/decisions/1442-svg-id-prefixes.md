# 1442 SVG id prefixes: off, auto, or the caller's value

Date: 2026-12-07. Owner request, from item 3 of a first-pass external review. Considers the functionality of
[HL7/fhir-ig-publisher#1501](https://github.com/HL7/fhir-ig-publisher/pull/1501); that change was not used.

## Context

The reviewer: element ids are fixed (`g1`, `text-bg-1`, ...), and the id prefix was hard-coded to empty with no API to
set it, so two diagrams on one page can take each other's gradients and filters. HL7/fhir-ig-publisher#1501 asks for
the ids of each publisher image to be unique to that image. It rewrites PlantUML's SVG text with regular expressions,
prefixing ids and their references with the image name. `SvgWriter` already wrote every id through
`SvgOptions.idPrefix`, but every renderer passed `""`.

The owner chose three settings, off by default for compatibility, with an automatic prefix that is as stable as
possible.

## Decision

- **`IdPrefix`** (public): `off()` (the default), `auto()`, `of(String)`. Set it on `UmlRenderer.Builder.idPrefix` or
  `RenderRequest.idPrefix`; the CLI has `--id-prefix off|auto|<prefix>`.
  - `off`: no prefix; the output is byte-identical to before.
  - `auto`: from each image's file name. Drop `.svg`; each character other than an ASCII letter, digit, `_` or `-`
    becomes `_` (a surrogate pair as one); if one was replaced, the result is empty or it does not start with a letter
    or `_`, add `_` and the 8-digit hex 32-bit FNV-1a of the name's UTF-8 bytes, so `a b` and `a_b`, or `1` and `_1`,
    still differ; start with `_` unless the result starts with a letter or `_`; end with `-`. `flow.svg` gives `flow-`,
    `flow_001.svg` gives `flow_001-`. The prefix depends only on the image name, so it is the same on every run, host
    and JDK. Image names are unique in one result (`IMAGE_NAME_REUSED` reports a reuse within one source, decision
    1440); a host that writes the images of many sources into one folder has to keep their names unique itself, as it
    already must for the files. Distinct names then give distinct prefixes, short of a 32-bit hash collision between a
    changed name and one that ends in the same `_` and eight hex digits. The one case it cannot cover is the same image
    included twice on one page.
  - `of(value)`: the caller's prefix: ASCII letters, digits, `_`, `-`, starting with a letter or `_` (anything else is
    an `IllegalArgumentException`). One request can produce several images, so the n-th image (n from 2, in render
    order, counting images later replaced by a clash) gets `value` + n + `-`, and the first gets `value` alone.
- **What is prefixed.** Every `id` the writer writes (`f1`, `gN`, `text-bg-N`, the group ids such as `ent0002`,
  `lnk6`, `part1-head`), every `url(#...)` that names one (the writer builds these from the same ids), and the
  `data-entity-uid`, `data-entity-1` and `data-entity-2` attributes, which name entities. An author's `href`, including
  a `#fragment`, is not changed. Unlike the regular-expression rewrite of #1501, this happens where the ids are
  written, so text that merely looks like an id is never touched. PlantUML writes no `aria-*` id lists, and neither do
  we.
- **Plumbing.** `UmlRenderer` sets an `IdScope` (thread-local, like the other drawing contexts) around each block: a
  function from page index to prefix. The family renderers pass `IdScope.prefix(page)` to `FurnitureResult.options`.
  Outside a scope the prefix is empty, so direct calls to the family renderers are unchanged.

## Tests

`ExternalReviewTest` (core): `off` is byte-identical to the default; with `auto`, every id and reference in a shadowed
activity, a gradient activity and a class diagram starts with its image's prefix, and no id is in two images; `auto`
is stable across renders and differs per page; `of` numbers later images; `IdPrefix.auto` for spaces, leading digits
and non-Latin names; invalid values. `ExternalReviewCliTest`: `--id-prefix auto`, a value and `off`.
