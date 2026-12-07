# Reporting security issues

java-uml-renderer is a library and command line that turn diagram source into SVG. We take security bugs seriously,
appreciate your efforts to disclose your findings responsibly, and will make every effort to acknowledge your
contributions.

## Reporting a vulnerability

Please report security vulnerabilities privately rather than opening a public issue. Use the GitHub Security Advisory
["Report a Vulnerability"](https://github.com/FHIR/java-uml-renderer/security/advisories/new) tab. Published
advisories appear on the [GitHub Security Advisories](https://github.com/FHIR/java-uml-renderer/security/advisories)
page.

When reporting, please include as much of the following as you can:

- a description of the vulnerability and its potential impact;
- the diagram source and every included file that trigger it;
- how it was rendered: the Java API request options or the command line, and any non-default `Limits`;
- the library version (`Version.get()` or `--version`, plus the commit if you built it yourself), the JDK and the
  operating system;
- any suggested remediation, if you have one.

## What to expect

The maintainers will reply with the next steps in handling your report. After that first reply they will keep you
informed of progress towards a fix and an announcement, and may ask for more information. Once a fix is available, an
advisory is published crediting you, unless you ask to remain anonymous. Please give us a reasonable opportunity to
address the issue before any public disclosure.

## Scope

The renderer treats every diagram source as untrusted input: rendering must never throw, run beyond its limits, read
files, open network connections or start processes. A diagram that breaks any of these is a security issue, for
example:

- a source that makes `UmlRenderer.render` throw, run out of memory, or exceed its `Limits` (including the layout time
  budget) without an error issue;
- output SVG that carries script, event handlers or external references the source did not ask for;
- the command line reading or writing outside the folders it is allowed to, such as an `!include` that escapes the
  diagram's folder.

No version has been released yet; fixes go to the `main` branch. Report security bugs in third-party works bundled
with the library (see [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)) to the people who maintain them, and
integration issues in the FHIR IG publisher or `org.hl7.fhir.core` to those projects.
