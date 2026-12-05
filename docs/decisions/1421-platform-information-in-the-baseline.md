# 1421 Record the platform in the committed baseline

Date: 2026-12-05. This implements item 6 of [1414](1414-owner-answers-after-m7.md) (question 6 of
[1409](1409-m7-hardening-round-status.md#owner-decisions-needed)), on top of the host identity of
[1397](1397-cross-platform-readiness.md) and [1410](1410-host-ratchet-and-gate-evidence-fixes.md).

## What was already there

Since 1397 every corpus scorecard written by the conformance suites carries `oracle.host` (`HostIdentity.describe`):
the host id, the OS name and version, the architecture, the Java vendor and version, the JDK font families and font
metrics fingerprint, the font metrics mode, and the oracle's version, OS, OS detail, Java version and fonts. The
writer needed no new field. `merge_scorecards.py --approve` already copied the block into the baseline when the run had
one, and `--approve-host` into the per-host baseline. The committed `testdata/corpus/baseline/scorecard.json` has none
because it was last approved before 1397, so it is matched the legacy way: the OS name, architecture and font families
of its T3 raster host, the oracle version and the oracle fonts (1410).

## Decision

- **The platform fields.** An approved baseline must carry the host id, the T2 determinants of the id, the OS version
  and the Java vendor and version: `PLATFORM_FIELDS` in `merge_scorecards.py` and `HostIdentity.PLATFORM_FIELDS` in
  Java. That covers the owners' list: OS name and version, architecture, Java vendor and version, the oracle version
  and fonts (`oracleVersion`, `oracleFontListHash`), and the host id. The oracle's OS detail and Java version are
  recorded too when the official output names them.
- **Approval requires them.** `--approve` and `--approve-host` refuse a run whose host block is missing, lacks one of
  those fields or has an empty one, holds a field the suites do not write (anything outside the id,
  `HostIdentity.ID_FIELDS` and `HostIdentity.RECORDED_FIELDS`), has an unsafe id, or holds a path into a home
  directory (the user's own, `/Users/`, `/home/` or a leading `~`). The baseline is left untouched. Before, a run
  without a host block was approved and the baseline stayed without platform information.
- **No user-specific data.** The fields are system properties (`os.name`, `os.version`, `os.arch`, `java.vendor`,
  `java.runtime.version`), hashes, and the oracle runner's `platform.system()`, `release()` and `machine()`. None reads
  the user name, the home directory or the machine's network name. The field allowlist and the home-path refusal guard
  that. A value that holds the user name or the network name as a whole word is printed as
  `WARNING platform: <field> ...` at approval, not refused: a Mac may be named `Mac` and a cloud user `ubuntu`, which
  is also a JDK vendor. The first run of this check on the development machine showed the short machine name
  colliding with `Mac OS X`, which is why names warn rather than refuse.
- **The oracle facts follow the run.** `--approve` now also takes the oracle `version` and `fontListHash` from the run,
  with the raster host and the host block. On the baseline's host they are equal, so nothing else changes.
- **Older baselines still load.** A baseline without a host id is matched as before (1397, 1410). The read-only check
  and the Java per-suite ratchet (`Scorecard.regressions(Path, ...)`) now print one line saying so:
  `BASELINE-WITHOUT-PLATFORM: the committed baseline records no host id or platform information; it is matched by its
  T3 raster host, oracle version and oracle fonts (decisions 1397, 1410). A same-host --approve records them (decision
  1421)`. Java and Python print the same text (`Scorecard.legacyBaselineNote`, `legacy_baseline_note`). The built-in
  diagnostic mode does not print it.
- **A baseline with the fields is matched by id first.** This was already the rule of `sameHost` / `same_host`: when
  both sides have an id, the ids decide and the raster host and oracle facts are not consulted for T2. The T3 raster
  host check (1391) still applies on top.
- `compare_hosts.py` reads only the host id and the font metrics mode, so it is unchanged.

The committed baseline is **not** re-approved by this change. The orchestrator re-approves it on the documented host
after all packages of the 1414 pass are merged; that approval writes the fields.

## Evidence

**Unit tests.** Each fails on the code before this change.

| Test | Proves |
|-|-|
| `test_approval_records_the_full_platform_and_the_next_check_matches_by_id` | the legacy check prints the note; `--approve` writes every platform field; the next check passes without the note; then a different id on the same raster host is another host |
| `test_approval_refuses_incomplete_or_user_specific_platform_information` | a missing or empty field, an unknown field, a home path or no host block refuses approval and leaves the baseline byte-identical |
| `test_user_and_machine_names_are_warnings_and_match_whole_words` | names match whole words only, warn and still write; home paths refuse |
| `test_approve_host_records_the_full_platform_and_refuses_an_incomplete_one` | the same for a per-host baseline |
| `HostIdentityTest.aBaselineWithoutPlatformInformationLoadsWithANoteAndOneWithItIsMatchedById` | Java prints the same note, the legacy baseline still ratchets, and with the fields the id decides |
| `HostIdentityTest.theHostBlockCarriesTheFullPlatformAndNothingUserSpecific` | the Java writer's block has exactly the allowed fields, every platform field is set, and no value holds `user.home` or `user.name` (a guard; it passed before too) |

The other Python fixtures now give their runs a complete host block (`platform_block` in the test module), because an
approval needs one.

**Stored bundle, scratch copy.** The orchestrator's stored corpus scorecards
(`scratch/1205-pass/baseline-bundle/`, ten suites written by the Java writer) were merged in a scratch tree holding a
copy of `testdata/corpus/baseline/`, the manifest, and links to the fetched `official/` and to `docs/`. The real
baseline was not touched (`cmp` before and after).

1. Read-only check: exit 0, `BASELINE-WITHOUT-PLATFORM ...`, union 1,699 cases, T0 1,699, T1 1,696, T2 1,658,
   T3 1,014.
2. `--approve`: exit 0, `baseline written`, no warning. The copy's `oracle.host` is `id macosx-aarch64-bb6b15a7138c`,
   `os Mac OS X`, `osVersion 27.2.1`, `arch aarch64`, `javaVendor Microsoft`, `javaVersion 21.0.6+7-LTS`,
   `oracleVersion 1.2026.10`, `oracleOs Darwin`, `oracleOsDetail Darwin 27.2.0 (arm64)`, `oracleJava 21.0.6`, the
   font family, font metrics and oracle font fingerprints, `fontMetrics jdk`. Cases, totals and tolerances are equal to
   the committed baseline's; only `oracle` gained `host`. No value names the user or the home directory.
3. Read-only check again: exit 0, no note, no `HOST:`, `NON-COMPARABLE`, `RETAINED-NEAR-MISS` or `FAIL` line.

The same three steps on a fresh corpus run of this branch (the first T3 run of
[decision 1422](1422-t3-near-miss-band.md)) gave the same result.

## Review fixes

- **Malformed metadata could bypass the home-path check.** An optional field such as `oracleOsDetail` given as an
  object holding `C:\Users\...` was written unchanged. Approval now requires the optional fields to be strings or
  null, requires the T3 raster host to hold exactly its six string fields and a numeric `secondsPerImage`
  (`raster_problems`), and scans every string of both blocks, nested objects and lists included, for home-directory
  paths (`/Users/`, `/home/`, `\Users\`, a leading `~` or the user's own home).
- **The Java privacy test failed for legitimate user names** (`darwin` against the fixture's oracle OS, `ubuntu`
  against an Ubuntu JDK vendor). It now checks provenance instead of text: each field equals a named system property,
  a sentinel passed to `describe`, or a hash of the documented format, plus the home-directory check. Ordinary name
  collisions stay warnings, as in Python.
- **The machine name's first label** (`box-7` of `box-7.example.net`) is a warning marker too, beside the full name.
- **Parity of the field lists:** `test_platform_field_lists_agree_with_the_java_host_identity` reads
  `HostIdentity.java` and `Scorecard.java` and compares `ID_FIELDS`, `RECORDED_FIELDS`, `PLATFORM_FIELDS`,
  `T3_HOST_FIELDS` and `LEGACY_T2_HOST_FIELDS` with the merge's lists.
- **The Java note prints once** per baseline file and JVM.
- `docs/user/cross-platform-and-fonts.md` says the committed baseline records the platform once re-approved.

## Follow-ups for the final docs pass

- `docs/handover/code-map.md` (if it lists `HostIdentity` or `merge_scorecards.py` checks): `PLATFORM_FIELDS`, the
  approval refusal and the `BASELINE-WITHOUT-PLATFORM` note.
- AGENTS.md, Test section: after the integration approval the committed baseline carries `oracle.host`; the sentence
  "a baseline without one is matched the legacy way" then describes only older files.
- `docs/roadmap.md` WP-7.3 status: the committed baseline records the platform once re-approved.
