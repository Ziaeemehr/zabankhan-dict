# German pack (de/v2)

The German bilingual dictionary uses the v2 shard format. The app reads
`de/v2/index.json` and fetches the listed shards on demand.

## Import and validate

Run from the dictionary repository. Set the source to the finished German v2
directory from the app's `content-tools` export.

```sh
GERMAN_V2=/Users/ziaee/git/zk-wt-german/content-tools/out/de/v2
python3 tools/import_en.py "$GERMAN_V2" --lang de
python3 tools/add_en_reverse.py --lang de
python3 tools/validate.py --pack de/v2 --lang de --kind v2
```

`python3 tools/publish.py "$GERMAN_V2" de` is an alternative to the import
command. The importer stages a copy, writes the credits, validates the staged
pack, and swaps it into `de/v2`. Repeating an identical import leaves the
target in place. The importer refuses a smaller pack unless explicitly invoked
with `--allow-shrink`.

Run the reverse step after each import. It lists Persian reverse shards in
`index.json` under `reverse.fa`. The app chooses `reverse-fa-XXXX.json` by
the first normalized Persian character or a two-character shard for a split
prefix. Rows contain the normalized key, entry ID, German headword, part of
speech, frequency, IPA, and display meaning. A pack with no Persian meanings
has an empty `reverse.fa` list.

## Credits

- German dictionary entries are from English Wiktionary via kaikki.org under
  CC BY-SA 4.0. For the entry history, look up the German headword on English
  Wiktionary. [Kaikki German dictionary](https://kaikki.org/dictionary/German/) · [English Wiktionary](https://en.wiktionary.org/)
- Frequency data is from wordfreq under CC BY-SA 4.0. [wordfreq](https://github.com/rspeer/wordfreq)
- Persian meanings and example translations are AI generated.
- Some example sentences are from [Tatoeba](https://tatoeba.org/) under
  [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/). `de/v2/tatoeba_credits.tsv` lists the authors.

The pack is shared under CC BY-SA 4.0. Its `index.json` carries the source
and credit text. [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)
