#!/usr/bin/env python3
"""Rebuild the Android Persian search previews after publishing French v2 data."""
import json
from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = root / "fr" / "v2"
index = json.loads((source / "index.json").read_text())
entries = []
for key in index["shards"]:
    for row in json.loads((source / f"{key}.json").read_text())["entries"]:
        senses = [sense[:2] for sense in row[7] if len(sense) > 1 and sense[1].strip()]
        if senses:
            entries.append(row[:6] + [""] + [senses])
assert entries and len({row[0] for row in entries}) == len(entries)
assert any(row[1] == "monde" and any("جهان" in sense[1] for sense in row[7]) for row in entries)
destination = root / "android/app/src/main/assets/fr/dictionary_persian_search.json"
destination.write_text(json.dumps({"entries": entries}, ensure_ascii=False, separators=(",", ":")) + "\n")
print(f"Wrote {len(entries)} Persian search previews ({destination.stat().st_size:,} bytes)")
