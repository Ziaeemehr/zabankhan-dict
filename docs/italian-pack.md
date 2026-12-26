# Italian pack (it/v2)

The Italian bilingual dictionary uses the v2 shard format. The app reads
`it/v2/index.json` and fetches the listed shards on demand.

## Import and validate

Run from the dictionary repository. Set the source to the finished Italian v2
directory from the app's `content-tools` export.

```sh
ITALIAN_V2=/Users/ziaee/git/zabankhan/content-tools/out/it/v2
python3 tools/import_en.py "$ITALIAN_V2" --lang it
python3 tools/add_en_reverse.py --lang it
python3 tools/validate.py --pack it/v2 --lang it --kind v2
```

`python3 tools/publish.py "$ITALIAN_V2" it` is an alternative to the import
command. The importer stages a copy, writes the credits, validates the staged
pack, and swaps it into `it/v2`. Repeating an identical import leaves the
target in place. The importer refuses a smaller pack unless explicitly invoked
with `--allow-shrink`.

Run the reverse step after each import. It lists Persian reverse shards in
`index.json` under `reverse.fa`. The app chooses `reverse-fa-XXXX.json` by
the first normalized Persian character or a two-character shard for a split
prefix. Rows contain the normalized key, entry ID, Italian headword, part of
speech, frequency, IPA, and display meaning. A pack with no Persian meanings
has an empty `reverse.fa` list.

## Credits

- Italian dictionary entries are from English Wiktionary via kaikki.org under
  CC BY-SA 4.0. For the entry history, look up the Italian headword on English
  Wiktionary. [Kaikki Italian dictionary](https://kaikki.org/dictionary/Italian/) · [English Wiktionary](https://en.wiktionary.org/)
- Frequency data is from wordfreq under CC BY-SA 4.0. [wordfreq](https://github.com/rspeer/wordfreq)
- Persian meanings are AI generated.

The pack is shared under CC BY-SA 4.0. Its `index.json` carries the source
and credit text. [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)
