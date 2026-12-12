#!/usr/bin/env python3
"""Pack the catalog's text into one JSON file for the web app (see --help)."""
import json
import sys
from pathlib import Path

HELP = """\
Writes {catalog-relative path: file text} for every JSON file of the catalog but the
audio manifests: everything kern's catalog loader reads, every language, so the
onboarding can offer every pair. The page fetches a pair's two audio manifests on
their own, and each recording by its path when it plays one.

usage: web/app/pack.py OUT
  e.g. web/app/pack.py web/app/build/site/catalog.json
"""

ROOT = Path(__file__).resolve().parents[2] / "catalog"


def pack() -> dict[str, str]:
    files = {}
    for path in sorted(ROOT.rglob("*.json")):
        rel = path.relative_to(ROOT).as_posix()
        if not rel.startswith("audio/"):
            files[rel] = path.read_text()
    return files


def main() -> None:
    if len(sys.argv) == 2 and sys.argv[1] in ("-h", "--help"):
        print(HELP)
        return
    if len(sys.argv) != 2:
        sys.exit("pack.py takes one argument, the file to write (see --help)")
    out = Path(sys.argv[1])
    files = pack()
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(files, ensure_ascii=False, separators=(",", ":")))
    print(f"{out}: {len(files)} files, {out.stat().st_size // 1024} KiB")


if __name__ == "__main__":
    main()
