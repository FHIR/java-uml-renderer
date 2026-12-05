"""Helpers for the oracle runner. Standard library only.

PlantUML is only ever run as a separate process (the `plantuml` command, or the jar named by
PLANTUML_JAR); nothing here opens, lists or reads it. Include expansion and error mapping follow
the rules of the publisher's ImageSourceRenderer (HL7, Apache-licensed).
"""
import hashlib
import os
import posixpath
import re
import shutil
import signal
import subprocess
import tempfile

MIN_VERSION = (1, 2026, 1)
LAYOUT_ENGINE = "smetana"
SECURITY_PROFILE = "SANDBOX"
CONFIG_LINES = ["!pragma layout smetana"]
MAX_INCLUDE_DEPTH = 20
SCHEMA = 1

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def sha256(data):
    if isinstance(data, str):
        data = data.encode("utf-8")
    return hashlib.sha256(data).hexdigest()


# ---------------------------------------------------------------- the oracle command

def plantuml_command():
    jar = os.environ.get("PLANTUML_JAR")
    if jar:
        return ["java", "-jar", jar]
    exe = shutil.which("plantuml")
    if not exe:
        raise SystemExit("oracle: `plantuml` not found on the path (or set PLANTUML_JAR)")
    return [exe]


def oracle_env():
    env = dict(os.environ)
    env["PLANTUML_SECURITY_PROFILE"] = SECURITY_PROFILE
    env["JAVA_TOOL_OPTIONS"] = "-Djava.awt.headless=true"
    env.pop("GRAPHVIZ_DOT", None)
    return env


def group_options():
    """Popen options that put the child in a group of its own, so a timeout can kill everything it started (the
    `plantuml` launcher script and its JVM): a new session on POSIX, a new process group on Windows."""
    if os.name == "nt":
        return {"creationflags": subprocess.CREATE_NEW_PROCESS_GROUP}
    return {"start_new_session": True}


def kill_group(p):
    """Kill a child started with group_options() and everything below it. Windows has neither os.killpg nor
    SIGKILL; `taskkill /T /F` ends the process tree there (decision 1397)."""
    if os.name == "nt":
        subprocess.run(["taskkill", "/T", "/F", "/PID", str(p.pid)], stdout=subprocess.DEVNULL,
                       stderr=subprocess.DEVNULL)
        try:
            p.kill()
        except OSError:
            pass
        return
    try:
        os.killpg(p.pid, signal.SIGKILL)
    except ProcessLookupError:
        pass


def run_process(cmd, timeout, cwd=None):
    """Run cmd; returns (returncode, stdout, stderr, timed_out). Kills the whole process group."""
    p = subprocess.Popen(cmd, cwd=cwd, env=oracle_env(), stdin=subprocess.DEVNULL,
                         stdout=subprocess.PIPE, stderr=subprocess.PIPE, **group_options())
    try:
        out, err = p.communicate(timeout=timeout)
        return p.returncode, out.decode("utf-8", "replace"), err.decode("utf-8", "replace"), False
    except subprocess.TimeoutExpired:
        kill_group(p)
        out, err = p.communicate()
        return None, out.decode("utf-8", "replace"), err.decode("utf-8", "replace"), True


def parse_version(text):
    m = re.search(r"version\s+(\d+)\.(\d+)\.(\d+)", text) or re.search(r"Build Version:\s*(\d+)\.(\d+)(?:\.(\d+))?", text)
    if not m:
        return None, None
    nums = tuple(int(g) if g else 0 for g in m.groups())
    return nums, "%d.%d.%d" % nums if m.group(3) else "%d.%d" % nums[:2]


def probe_oracle():
    """Check the version and gather the environment facts recorded in every oracle.json."""
    cmd = plantuml_command()
    rc, out, err, _ = run_process(cmd + ["--version"], 120)
    text = out + err
    nums, shown = parse_version(text)
    if not nums:
        raise SystemExit("oracle: cannot read the PlantUML version from: " + text[:200])
    if nums < MIN_VERSION:
        raise SystemExit("oracle: PlantUML %s is older than the required %d.%d.%d; refusing to run"
                         % (shown, *MIN_VERSION))
    m = re.search(r"(?:Java|java)\s*(?:Runtime Environment\s*)?[:=]?\s*version\s*[:=]?\s*\"?([\w.+-]+)", text)
    java = m.group(1) if m else None
    if not java:
        jr = subprocess.run(["java", "-version"], capture_output=True, text=True)
        m = re.search(r'version "([^"]+)"', jr.stderr)
        java = m.group(1) if m else "unknown"
    rc, fonts, _, _ = run_process(cmd + ["-printfonts"], 300)
    names = sorted(set(l.strip() for l in fonts.splitlines() if l.strip()))
    import platform
    return {
        "artifact": "plantuml",
        "version": shown,
        "command": " ".join(cmd),
        "os": "%s %s (%s)" % (platform.system(), platform.release(), platform.machine()),
        "java": java,
        "font_list_hash": sha256("\n".join(names)),
        "font_count": len(names),
        "layout_engine": LAYOUT_ENGINE,
        "security_profile": SECURITY_PROFILE,
    }


# ---------------------------------------------------------------- include expansion

class Expansion:
    def __init__(self):
        self.lines = []      # expanded lines
        self.origin = []     # (path, line number) for each expanded line
        self.included = set()


class ExpansionError(Exception):
    def __init__(self, line, message):
        super().__init__(message)
        self.line = line
        self.message = message


def read_lines(path):
    with open(path, "rb") as f:
        data = f.read()
    if data.startswith(b"\xef\xbb\xbf"):
        data = data[3:]
    return re.split(r"\r\n|\n|\r", data.decode("utf-8", "replace"))


def _unquote(s):
    if len(s) >= 2 and s.startswith('"') and s.endswith('"'):
        return s[1:-1]
    return s


def _inside(path, allowed):
    return any(path.startswith(a + os.sep) for a in allowed)


def _expand(source, file, allowed, exp, depth):
    lines = read_lines(file)
    start, end = 0, len(lines)
    if depth > 0:
        for i, l in enumerate(lines):
            t = l.strip()
            if t.startswith("@startuml") and start == 0:
                start = i + 1
            elif t.startswith("@enduml") and start > 0:
                end = i
                break
    for i in range(start, end):
        line = lines[i]
        t = line.strip()
        kw = (t.split(" ", 1)[0] if " " in t else t).lower()
        if kw in ("!include", "!include_once", "!include_many"):
            target = _unquote(t[len(kw):].strip())
            if not target.startswith("<") and not any(c in target for c in "$%!") and "://" not in target:
                inc = target if os.path.isabs(target) else os.path.join(os.path.dirname(file), target)
                path = os.path.realpath(inc)
                if not _inside(path, allowed):
                    prefix = "" if file == source else "%s line %d: " % (os.path.basename(file), i + 1)
                    raise ExpansionError(i + 1 if file == source else 0,
                        "PlantUML: %sthe diagram includes %s, which isn't in an image source folder, "
                        "so it hasn't been rendered" % (prefix, target))
                if os.path.isfile(inc):
                    if depth >= MAX_INCLUDE_DEPTH:
                        raise ExpansionError(0, "PlantUML: includes are nested more than %d deep, "
                                                "so the diagram hasn't been rendered" % MAX_INCLUDE_DEPTH)
                    if path not in exp.included or kw == "!include_many":
                        exp.included.add(path)
                        _expand(source, inc, allowed, exp, depth + 1)
                    continue
                # a file that isn't there: left for PlantUML, which reports it
        exp.lines.append(line)
        exp.origin.append((file, i + 1))


def expand(source, allowed):
    """Source with its includes in place. Raises ExpansionError where the publisher would refuse."""
    exp = Expansion()
    _expand(source, source, [os.path.realpath(a) for a in allowed], exp, 0)
    return exp


# ---------------------------------------------------------------- rendering one source

def parse_errors(stdout, stderr):
    """Errors from `-stdrpt:1` blocks: protocolVersion / status / lineNumber / label lines."""
    errors, cur = [], None
    for l in (stdout + "\n" + stderr).splitlines():
        if l.startswith("protocolVersion="):
            cur = {}
            errors.append(cur)
        elif cur is not None and "=" in l and l.split("=", 1)[0] in ("status", "lineNumber", "label"):
            k, v = l.split("=", 1)
            cur[k] = v
    return [e for e in errors if e.get("status", "").upper() == "ERROR"]


def render(source, exp, timeout, cmd):
    """Render the expanded source. Returns a dict: status, images [(name, bytes)], errors, notes."""
    work = tempfile.mkdtemp(prefix="oracle-")
    try:
        name = os.path.basename(source)
        text = "\n".join(exp.lines) + "\n"
        with open(os.path.join(work, name), "w", encoding="utf-8", newline="\n") as f:
            f.write(text)
        with open(os.path.join(work, ".config"), "w", encoding="utf-8") as f:
            f.write("\n".join(CONFIG_LINES) + "\n")
        out_dir = os.path.join(work, "out")
        os.mkdir(out_dir)
        rc, out, err, timed_out = run_process(
            cmd + ["--svg", "--disable-metadata", "--no-error-image", "--config", ".config",
                   "-stdrpt:1", "--output-dir", "out", name], timeout, cwd=work)
        result = {"images": [], "errors": [], "returncode": rc}
        if timed_out:
            result["status"] = "timeout"
            result["errors"].append({"line": 0, "message": "PlantUML did not finish within %d s" % timeout})
            return result
        errs = parse_errors(out, err)
        for e in errs:
            n = int(e.get("lineNumber", "0") or 0)
            line, msg = 0, e.get("label", "error in the diagram")
            if 1 <= n <= len(exp.lines):
                f, ln = exp.origin[n - 1]
                if f == source:
                    line = ln
                else:
                    msg += " (at line %d of %s)" % (ln, os.path.basename(f))
            m = {"line": line, "message": "PlantUML: " + msg}
            if m not in result["errors"]:
                result["errors"].append(m)
        for dirpath, _, files in os.walk(out_dir):
            for fn in sorted(files):
                if fn.lower().endswith(".svg"):
                    with open(os.path.join(dirpath, fn), "rb") as f:
                        result["images"].append((fn, f.read()))
        result["images"].sort()
        if not errs and rc == 100 and not result["images"]:
            # No complete @startuml..@enduml block: the publisher gets no blocks, so no image and no issue.
            result["status"] = "no-diagram"
            return result
        if not errs and rc not in (0,):
            msg = {50: "no file found", 100: "no diagram found in the source"}.get(
                rc, "PlantUML exited with code %s" % rc)
            tail = (err or out).strip().splitlines()[-3:]
            result["errors"].append({"line": 0, "message": "PlantUML: " + msg +
                                     ((": " + " | ".join(tail)) if tail and rc not in (100,) else "")})
        elif not errs and not result["images"]:
            result["errors"].append({"line": 0, "message": "PlantUML: no image was produced"})
        result["status"] = "error" if result["errors"] else "ok"
        return result
    finally:
        shutil.rmtree(work, ignore_errors=True)
