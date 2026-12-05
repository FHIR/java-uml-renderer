"""Shared helpers for the corpus tools. Standard library only."""
import hashlib
import os
import posixpath
import urllib.error
import urllib.parse
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
CORPUS = os.path.join(ROOT, "testdata", "corpus")
MANIFEST = os.path.join(CORPUS, "manifest.csv")
SRC = os.path.join(CORPUS, "src")
SURVEY = os.path.join(ROOT, "docs", "survey", "uml-repos.csv")

COLUMNS = [
    "id", "repo", "ref", "commit", "path", "role", "rendered_by_publisher", "status",
    "sha256", "bytes", "lines", "duplicate_of", "diagram_type", "features", "license",
]


def unique_json_object(entries):
    """Build a JSON object without silently overwriting duplicate keys."""
    obj = {}
    for key, value in entries:
        if key in obj:
            raise ValueError("duplicate JSON key %r" % key)
        obj[key] = value
    return obj


def file_id(repo, path):
    return hashlib.sha1((repo + "/" + path).encode("utf-8")).hexdigest()[:10]


def raw_url(repo, commit, path):
    return "https://raw.githubusercontent.com/%s/%s/%s" % (
        repo, commit, urllib.parse.quote(path))


def download(repo, commit, path, timeout=60):
    """Bytes of the file at that commit, or None if it is not there."""
    req = urllib.request.Request(raw_url(repo, commit, path),
                                 headers={"User-Agent": "corpus-fetch"})
    for attempt in range(3):
        try:
            with urllib.request.urlopen(req, timeout=timeout) as r:
                return r.read()
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return None
            if attempt == 2:
                raise
        except (urllib.error.URLError, TimeoutError):
            if attempt == 2:
                raise
    return None


def local_path(repo, path):
    """Where a corpus file is stored. Refuses anything that would land outside src/."""
    rel = posixpath.normpath(repo + "/" + path)
    if rel.startswith("../") or rel.startswith("/") or "\\" in rel or rel.count("/") < 2:
        raise ValueError("unsafe corpus path: %s %s" % (repo, path))
    full = os.path.join(SRC, *rel.split("/"))
    if not os.path.abspath(full).startswith(os.path.abspath(SRC) + os.sep):
        raise ValueError("unsafe corpus path: %s %s" % (repo, path))
    return full


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def is_rendered(path):
    p = path.lower()
    return p.endswith(".plantuml") or p.endswith(".puml")
