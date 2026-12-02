# Corpus

Real PlantUML diagrams from FHIR implementation guide repositories, used to check the renderer against what IG authors actually write.

| Path | Checked in | What it is |
|---|---|---|
| `manifest.csv` | yes | The list: one row per file, pinned to a commit, with its sha256 and the source repository's licence |
| `src/` | no (git-ignored) | The files, at `src/<owner>/<repo>/<path in repo>` |
| `official/` | no (git-ignored) | PlantUML's rendering of each file, produced locally with PlantUML 1.2026.1 or later |
| `baseline/` | yes | The accepted result of our renderer, per file |

The diagram files are not redistributed here. They belong to their source repositories, and more than half of those repositories state no licence (see the `license` column). To get them, review the manifest and run:

```
python3 tools/corpus/fetch.py
```

It downloads each file from GitHub at the pinned commit and verifies its hash. It needs Python 3 and nothing else. `--repo owner/name` fetches one repository; `--check` verifies what is on disk without downloading.

## Manifest columns

| Column | Meaning |
|---|---|
| `id` | Stable short id (hash of repo and path) |
| `repo`, `path` | Where the file comes from |
| `ref`, `commit` | Branch or tag named in the survey; the commit it pointed to when the manifest was built |
| `role` | `diagram` (listed in the survey) or `include` (found by following `!include` lines) |
| `rendered_by_publisher` | `true` for `.plantuml` / `.puml`, the extensions the IG publisher renders |
| `status` | `ok`, or `gone` if the survey's branch no longer exists |
| `sha256`, `bytes`, `lines` | Content identity |
| `duplicate_of` | `id` of an earlier file with identical content |
| `diagram_type`, `features` | From the survey |
| `license` | SPDX id GitHub reports for the repository; `none` if it reports no licence |

## Rebuilding the manifest

`python3 tools/corpus/build_manifest.py --licenses` rebuilds it from `docs/survey/uml-repos.csv`. This moves every pin to the current head of its branch, so review the diff before committing. `--licenses` needs the `gh` CLI.

Built 2026-12-02: 2,067 files available (2,061 diagrams, 1,728 with unique content, and 6 include-only files) from 232 repositories; 4 survey entries gone.
