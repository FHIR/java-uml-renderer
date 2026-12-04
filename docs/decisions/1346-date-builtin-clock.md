# 1346 `%date()` reads an injectable clock, in UTC

Date: 2026-12-03. Implementation session; the owners may reverse this. Supersedes point 1 of
[1324](1324-stdlib-implementation.md) ("`%date(...)` is left as text") and corrects the unrecorded reversal in
[1342](1342-t1-remaining-implementation.md) point 10. Source: round 4 review (opus I2, codex "date expansion").

## Context

Decision 1342 implemented `%date(fmt)` with the JDK formatter on `new Date()` in the host's default time zone. The
oracle's stored output (`TXT-19-furniture-quotes/g`, corpus `fhir-sdhr`) shows it prints the day the oracle ran. That
made the library's output depend on the wall clock and on the host zone (`%date('zzzz')` wrote the zone name of the
machine into the SVG), which breaks the determinism plan 6.2 asks of the engine and the publisher's build caching, and
nothing in the API let a caller fix it.

## Decision

1. `%date()` stays implemented (it is observable oracle behaviour and a published IG may rely on a year in a footer).
2. The time comes from a `java.time.Clock`: `UmlRenderer.Builder.clock(Clock)` for the renderer and
   `RenderRequest.clock(Clock)` for one request (the request's wins). The default is `Clock.systemUTC()`.
3. The instant is **read once** when a render starts (one `render` call) and handed to the preprocessor, so every
   `%date()` of every block of that source shows the same instant, however long the render takes.
4. The pattern is formatted in **UTC**, whatever the host's default zone; the zone name letters (`z`) therefore read
   `UTC`. The pattern grammar is the JDK's `SimpleDateFormat`; a pattern it rejects leaves the call as text, as before.
   A call with no argument uses `yyyy-MM-dd'T'HH:mm:ss` (not probed on the oracle; our choice).
5. The conformance suites pin the clock to `2026-12-03T12:00:00Z` (`SequenceSuite.FIXED_NOW`), the year the stored oracle
   output was recorded, so snapshots and floors do not change with the day the suites run. The corpus file `fhir-sdhr`
   prints `dd/MM/yyyy` and can match only on the oracle's own day: it stays a scored T1 failure.

## Consequences

- Same source and same clock give the same bytes on every host. Callers that want today's date pass nothing.
- Callers that want a stable build pass `Clock.fixed(...)`.
- `Preprocessor` has a new constructor taking the instant; the older constructors read the system clock once at
  construction (UTC).
- Tests: `Round4ReviewFixesTest` (fixed clock, host zone switched, builder against request clock, one read per render,
  invalid pattern).
