# 1438 — File access through a ManagedFileAccess stand-in

Status: accepted (2026-12-06, owner request)

## Context

An external reviewer's preliminary security expectations for the hand-over: any file access is subject to the
`ManagedFileAccess` rules, no network access, no active content, nothing the user passes through left unescaped,
no third-party content carried through, and thorough tests for each. `ManagedFileAccess`
(`org.hl7.fhir.utilities.filesystem`, in `org.hl7.fhir.core`'s `org.hl7.fhir.utilities`, used by the IG publisher)
is the gate the FHIR Java stack sends local file access through. Its host chooses a policy: `DIRECT` (the default),
`MANAGED` (through a host-supplied accessor) or `PROHIBITED`.

The library (`org.hl7.fhir.uml.core`) already opens no file: includes reach it only through the caller's
`IncludeResolver` (decision 0017), and its own resources come from its jar. Only the command line touches the file
system, through `Files` calls on `Path`s. Integration is out of scope (D14), so the real class can't be a dependency
yet. The owner asked for a stand-in with the same API, so that the IO already goes through it before the merge.

## Decision

- **Stand-in classes.** `org.hl7.fhir.uml.cli` holds `org.hl7.fhir.utilities.filesystem.ManagedFileAccess` and
  `CSFile` (`CSFile` because `ManagedFileAccess`'s signatures name it). They use the real classes' package, public
  types and signatures (`org.hl7.fhir.core` at commit `f6d3c3062c`) and are written here from that API, not copied;
  they carry our MIT header. They behave as the real classes do through that API: `DIRECT` opens the path,
  `PROHIBITED` refuses every call with an `IOException` carrying the real class's message, and `MANAGED` calls the
  host's accessor. The real class has no public setter for that accessor or for its allowed-path list, so in both
  the list is always empty and `MANAGED` throws a `NullPointerException`. In both, `inStream(File)` and
  `outStream(File)` skip the policy check: they open a file obtained through the class earlier. On integration both
  stand-ins are deleted and the `org.hl7.fhir.utilities` dependency added; no caller changes.
- **One gate in the CLI.** `ManagedPaths.gate(Path)` passes the absolute, normalized path to
  `ManagedFileAccess.fromPath` and returns `toPath()` of the result. Absolute and normalized because the real class's
  allowed-path check compares string prefixes: a relative path or one with `..` would defeat it. Any
  `RuntimeException` from the policy (the `MANAGED` NPE above) becomes an `IOException`, so a refusal reads like any
  other IO error, with either class. Every `Files` call and `toRealPath` in the CLI takes a gated path, gated on the
  same line:
  - the five `FileOperations.SYSTEM` operations (so the test wrappers, which delegate to it, are gated too);
  - `Main`'s output-folder creation and source read;
  - `ImageWriter`'s same-source check;
  - `FolderIncludeResolver`'s lookups.

  The `Path`-based staged write (CREATE_NEW, no-follow reads, atomic moves; decision 1432) is unchanged: `fromPath`
  is the gate, and the NIO calls then run on the path it returns. On the command line a refusal reads like any other
  IO error (`Cannot create <dir>: …`, `cannot read the file: …`).
- **Includes.** `FolderIncludeResolver` now refuses a target that is outside the diagram's folder by its normalized
  name alone before it asks the file system anything. A target such as a Windows network share (`\\server\share\x`)
  is therefore never looked up; before this change it was probed and then refused. Such a target that does not exist
  now reads "outside the folder" rather than "not found". Symbolic links are still resolved and checked after that.
  A path the policy refuses is reported as refused, with the policy's message ("Cannot include X: Access to files is
  not allowed by local security policy"), not as not found. The real class's allowed-path message names the absolute
  path. That message reaches the author's issues, never an SVG: an error produces no image.
- **The library stays file-free.** Core does not use the stand-in. It never needs one, and keeping it free of file
  APIs is stronger than gating them. The publisher's own `IncludeResolver` applies its policy.

## Tests

- `ManagedFilesTest` (cli; `@Isolated`, saves and restores the policy):
  - `DIRECT` renders.
  - `PROHIBITED` and `MANAGED` stop the run at the output folder and create, read and write nothing.
  - Every `FileOperations.SYSTEM` operation refuses under `PROHIBITED`.
  - The include resolver reports a policy refusal, and refuses out-of-folder targets before any lookup.
  - `everyFileSystemCallIsGated` scans `org/hl7/fhir/uml` (the CLI's own packages) recursively for file system,
    network, process and resource-loading calls (static imports of file APIs count; comments and other imports are
    skipped). It compares them with a reviewed list and requires `gate(` on each call's line. A new call fails it
    until it is gated and listed; so does removing a gate.

  The source read and the include lookups can't be refused separately in a behaviour test: the policy API has no
  per-path refusal, and the output folder (or the include root) is asked first. The scan covers them.
- `NoFileOrNetworkAccessTest` (core): core's main source names no file system, channel, network, RMI, naming, XML,
  image IO, scripting, management, process, `Class.forName`, `System.load*` or `System.getenv` API, and not
  `ManagedFileAccess`. It scans comments too: a false alarm is cheaper than a missed call.

Both checks scan source text, not bytecode. They catch the ordinary spellings, not deliberate evasion (reflection, a
string-built class name), which review has to catch.

## What the gate does not cover

- **The JDK's own file reads.** When text is measured with the host's fonts (the default), AWT reads system font
  files. Core's bundled resources are read with `getResourceAsStream`, which opens the jar (or, in an exploded build,
  class-path files). The CLI's `SecureRandom` may read the OS entropy source. None of these goes through
  `ManagedFileAccess`, nor would it in the FHIR core library. Core uses AWT in `JdkTextMeasurer`,
  `BuiltInTextMeasurer` and `GlyphOutline`. Whether the built-in font metrics mode (decision 1396) avoids every font
  file read was not checked.
- **Hosts that remap paths.** A `MANAGED` accessor could return a file at another location. `Main` takes the include
  root from the source path as given, and the resolver passes already-resolved paths back to the gate. A host that
  stages files elsewhere would need its own `IncludeResolver`. The real class can't have an accessor set today, so
  this is a note for integration.
- **Split package until the swap.** The CLI jar carries a class in `org.hl7.fhir.utilities.filesystem`. With both the
  CLI jar and `org.hl7.fhir.utilities` on one class path, class-path order picks one, and a policy set on the other
  is ignored. The build has no duplicate-class rule. Delete the stand-ins in the same change that adds the dependency.

## Not covered here

The reviewer's other points (no active content, escaping, network, third-party content) are outside this decision.
Where to start for them: `LinkPolicy` and `Xml` in `org.hl7.fhir.uml.svg`, the security rows of traceability §16 and
`THIRD-PARTY-NOTICES.md`. Gathering the evidence for each point into one place for the reviewer is separate work.
