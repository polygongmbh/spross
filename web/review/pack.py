#!/usr/bin/env python3
"""Pack one language pair's catalog into a single JSON file for the browser review (see --help)."""
import argparse
import json
import sys
from pathlib import Path

HELP = """\
Writes {catalog-relative path: file text} for every catalog file a language pair's
review reads: each shared JSON file, the two languages' own files, and their audio
manifests. Other languages' files and the recordings themselves stay out; the page
fetches a recording by its catalog-relative path when it plays one.

usage: web/review/pack.py SOURCE TARGET OUT
  e.g. web/review/pack.py en fr web/review/build/dist/js/productionExecutable/pack-en-fr.json
"""

ROOT = Path(__file__).resolve().parents[2] / "catalog"


def pack(source: str, target: str) -> dict[str, str]:
    languages = set(json.loads((ROOT / "languages.json").read_text()))
    pair = {source, target}
    files = {}
    for path in sorted(ROOT.rglob("*.json")):
        rel = path.relative_to(ROOT).as_posix()
        if rel.startswith("audio/"):
            continue
        if path.stem in languages and path.stem not in pair:
            continue
        files[rel] = path.read_text()
    for lang in sorted(pair):
        manifest = ROOT / "audio" / lang / "manifest.json"
        if manifest.exists():
            files[f"audio/{lang}/manifest.json"] = manifest.read_text()
    return files


def main() -> None:
    parser = argparse.ArgumentParser(description=HELP, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("source")
    parser.add_argument("target")
    parser.add_argument("out", type=Path)
    try:
        args = parser.parse_args()
    except SystemExit:
        if "-h" not in sys.argv and "--help" not in sys.argv:
            print("see --help", file=sys.stderr)
        raise
    files = pack(args.source, args.target)
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(json.dumps(files, ensure_ascii=False, separators=(",", ":")))
    print(f"{args.out}: {len(files)} files, {args.out.stat().st_size // 1024} KiB")


if __name__ == "__main__":
    main()
