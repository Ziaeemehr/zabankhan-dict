# Russian pack (ru/v2)

The Russian bilingual dictionary uses the v2 shard format. The app reads
`ru/v2/index.json` and fetches the listed shards on demand.

## Spelling and shard keys

Headwords carry no stress marks and keep ё; form cells keep the stress. Lookup
folds ё to е and keeps й. Shard file names stay `a-z` and `_`: `shard_key` maps
each Cyrillic letter to one Latin letter (а a, б b, в v, г g, д d, е/ё/э e, ж j,
з z, и i, й/ы y, к k, л l, м m, н n, о o, п p, р r, с s, т t, у/ю u, ф f, х h,
ц c, ч q, ш/щ w, я a, ъ/ь _). Split prefixes work as in the other packs. The app
and the builder must use the same map.

## Import and validate

Run from the dictionary repository. Set the source to the finished Russian v2
directory from the app's `content-tools` export.

```sh
RUSSIAN_V2=/Users/ziaee/git/zabankhan/content-tools/out/ru/v2
python3 tools/import_en.py "$RUSSIAN_V2" --lang ru
python3 tools/add_en_reverse.py --lang ru
python3 tools/validate.py --pack ru/v2 --lang ru --kind v2
```

`python3 tools/publish.py "$RUSSIAN_V2" ru` is an alternative to the import
command. The importer stages a copy, writes the credits, validates the staged
pack, and swaps it into `ru/v2`. Repeating an identical import leaves the
target in place. The importer refuses a smaller pack unless explicitly invoked
with `--allow-shrink`.

Run the reverse step after each import. It lists Persian reverse shards in
`index.json` under `reverse.fa`. The app chooses `reverse-fa-XXXX.json` by
the first normalized Persian character or a two-character shard for a split
prefix. Rows contain the normalized key, entry ID, Russian headword, part of
speech, frequency, IPA, and display meaning. A pack with no Persian meanings
has an empty `reverse.fa` list.

## Credits

- Russian dictionary entries are from English Wiktionary via kaikki.org under
  CC BY-SA 4.0. For the entry history, look up the Russian headword on English
  Wiktionary. [Kaikki Russian dictionary](https://kaikki.org/dictionary/Russian/) · [English Wiktionary](https://en.wiktionary.org/)
- Frequency data is from wordfreq under CC BY-SA 4.0. [wordfreq](https://github.com/rspeer/wordfreq)
- Persian meanings are AI generated.

The pack is shared under CC BY-SA 4.0. Its `index.json` carries the source
and credit text. [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)
