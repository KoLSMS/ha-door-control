#!/usr/bin/env python3
"""Extract one published version from the shared changelog for GitHub Releases."""
import re
import sys
from pathlib import Path

if len(sys.argv) != 2:
    raise SystemExit("Usage: release-notes.py VERSION")
version = sys.argv[1]
changelog = (Path(__file__).resolve().parents[1] / "CHANGELOG.md").read_text(encoding="utf-8")
headings = list(re.finditer(r"^## (.+)$", changelog, re.MULTILINE))
matches = [i for i, heading in enumerate(headings) if heading.group(1) == version]
if len(matches) != 1:
    raise SystemExit(f"Expected exactly one changelog section for {version}")
index = matches[0]
start = headings[index].end()
end = headings[index + 1].start() if index + 1 < len(headings) else len(changelog)
body = changelog[start:end].strip()
if not body:
    raise SystemExit(f"Empty changelog section for {version}")
if re.search(r"^\s*(?:\*\*)?Deutsch:", body, re.MULTILINE):
    raise SystemExit("Release notes must be written in English only")
print(f"# HA Door Control {version}\n\n{body}")
