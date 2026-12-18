#!/usr/bin/env python3
"""Add Persian reverse-search shards (reverse-fa-XXXX) to en/v2. Run after tools/import_en.py.
python3 tools/add_en_reverse.py [en/v2]"""
import json, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
import build

out = Path(sys.argv[1] if len(sys.argv) > 1 else "en/v2")
index = json.loads((out / "index.json").read_text(encoding="utf-8"))
for p in out.glob("reverse-fa-*.json"):
    p.unlink()
entries = (e for k in index["shards"] for e in json.loads((out / f"{k}.json").read_bytes())["entries"])
build.write_reverse_shards(out, index, entries, split=True)
(out / "index.json").write_text(build.dumps(index), encoding="utf-8")
