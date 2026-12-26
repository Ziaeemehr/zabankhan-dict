#!/usr/bin/env python3
"""Add Persian reverse-search shards to an English, German, Spanish, Italian or Russian v2 pack after import."""
import argparse
import json
from pathlib import Path

import build


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pack", type=Path, nargs="?", help="pack directory (defaults to LANG/v2)")
    parser.add_argument("--lang", choices=("en", "de", "es", "it", "ru"))
    args = parser.parse_args(argv)
    out = args.pack if args.pack is not None else Path(args.lang or "en") / "v2"
    index_path = out / "index.json"
    index = json.loads(index_path.read_text(encoding="utf-8"))
    if args.lang and (index.get("lang") != args.lang or index.get("format") != 2):
        parser.error(f"expected a {args.lang} v2 pack in {out}")

    previous = set(out.glob("reverse-fa-*.json"))
    entries = (entry for key in index["shards"]
               for entry in json.loads((out / f"{key}.json").read_bytes())["entries"])
    keys = build.write_reverse_shards(out, index, entries, split=True)
    staged_index = index_path.with_suffix(".json.tmp")
    staged_index.write_text(build.dumps(index), encoding="utf-8")
    staged_index.replace(index_path)
    for path in previous:
        if path.stem not in keys:
            path.unlink()


if __name__ == "__main__":
    main()
