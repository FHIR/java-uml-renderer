# 1439 CI: current actions pinned by commit, Dependabot, and informational test failures on Linux

Date: 2026-12-07. Owner request, with two points from a first-pass external review (actions pinned by tag; build
hygiene). Changes only CI configuration and `tools/ci/`; no application code, test, baseline or test data changed.

## What changed

1. **Current action versions, pinned by commit.** Both workflows (`ci.yml`, `corpus-host-runs.yml`) used
   `actions/checkout@v4`, `actions/setup-java@v4`, `actions/setup-python@v5` and `actions/upload-artifact@v4`, which
   run on Node 20. Each is now the latest release as of 2026-12-07, pinned to the full commit SHA of that release, with
   the tag in a comment:

   | Action | Release | Commit |
   |-|-|-|
   | `actions/checkout` | v7.0.1 | `3d3c42e5aac5ba805825da76410c181273ba90b1` |
   | `actions/setup-java` | v6.3.0 | `d1374f8ac74474200d16ef8ecee22c7ae7a51880` |
   | `actions/setup-python` | v7.1.0 | `6d4fd22b20465ccc0f7354476588e8df7c9ca0e0` |
   | `actions/upload-artifact` | v7.0.2 | `cf430e030ddbb5b0abf93d22962f4752f3646cd9` |

   A tag can be moved to other code by whoever controls the action's repository; a commit SHA cannot. The release
   notes between the old and new majors change runtimes (Node 24, ESM) and add inputs. Of the inputs these workflows
   use, none was removed or renamed (`setup-python` v7 removed `pip-install`, which is not used).
2. **`persist-credentials: false` on every checkout.** No job pushes or calls the GitHub API with git credentials,
   so the token is not left in `.git/config` for later steps. The workflows keep `permissions: contents: read`.
3. **Dependabot** (`.github/dependabot.yml`) proposes weekly updates to the pinned actions, grouped into one pull
   request, so the SHA pins do not go stale silently. It covers `github-actions` only; Maven plugin versions stay
   pinned in the POMs, and the Maven wrapper already checks the SHA-512 of the Maven distribution it downloads.
4. **Linux test failures are informational.** `tools/ci/check_surefire.py` has a new option,
   `--informational-failures`. With it, a test failure or error recorded by a Surefire report or by Maven's result is
   a `::warning::` annotation and the gate passes. Every other check of decision 1429 still fails it: a build step
   that did not succeed (compilation, enforcer, licence header), a missing or unreadable report, a module with tests
   and no result, a fork timeout or crash, report totals that differ from Maven's result, and (in both modes) a
   report that lists more failing or erroring test cases than its header counts, which would otherwise pass as a
   warning. The failing classes and
   cases are still listed in the log, the `FONT-EVIDENCE ` lines are still printed, and the evidence artifact is still
   uploaded. CI's `Check test results` step passes the option. Tests: five new cases in
   `tools/ci/test_check_surefire.py`.

## Why informational, and what remains

The CI runner is Linux. Core's font-dependent tests encode geometry measured with the macOS reference host's JDK
fonts, so they fail there: at `dab3bd42`, 71 of core's 1353 tests (text layout, sequence geometry, Open Iconic and
sprite sizes) and 17 of conformance's 181 (feature and publisher cases compared with the oracle). The
owners decided to fix this during the cross-platform work (decision 1414 item 5). Until then a red job hid every other
signal, so the job is green with warnings instead.

The cost: a real, non-font regression in a test that runs on Linux is now a warning, not a red job. Review the
`Check test results` warnings of a pull request; the failing cases are listed in that step's log.

**Open work (decision 1414 item 5): make the tests pass on Linux and remove `--informational-failures` from
`ci.yml`.** Built-in font metrics (`RenderRequest.builtInFontMetrics(true)`, decision 1396) do not fix this by
themselves. They make measurement host-independent, but the failing tests assert the macOS JDK measurements the oracle
used, and the built-in tables (DejaVu and Liberation metrics) give other widths. Either those tests move to the
built-in measurer with expectations of their own, or they gain per-host expectations; that is the cross-platform
work's decision.
