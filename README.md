# zabankhan-dict

Dictionary data for the Zabankhan reading app.

- `fr/<key>.json`: French entries, sharded by the first two letters of the headword (accents removed). `fr/index.json` lists the shards and the build version.
- The full SQLite file for offline use is attached to each Release.
- Persian meanings (`fa`) are filled in over time.

## Dictionary licenses and credits

The dictionary packs are shared under CC BY-SA 4.0. French uses English
Wiktionary via kaikki.org and Lexique 3.83, both CC BY-SA 4.0.

The English pack also credits Open English WordNet 2024, the CMU Pronouncing
Dictionary, and Tatoeba. Tatoeba sentence authors are listed in the
`tatoeba_credits.tsv` shipped with each English pack. [English pack credits](docs/english-pack.md#credits-obligations)

The German v2 pack uses English Wiktionary via kaikki.org and wordfreq, both
CC BY-SA 4.0. Persian meanings are AI generated. The pack carries these
credits in `de/v2/index.json`. [German pack credits](docs/german-pack.md#credits)

The Spanish v2 pack has the same sources, licences and credits, in
`es/v2/index.json`. [Spanish pack credits](docs/spanish-pack.md#credits)

The Italian and Russian packs live in
[zabankhan-langs](https://github.com/Ziaeemehr/zabankhan-langs) with the rest of
those languages' content. The build and validation tools here still serve them.

The native-language definitions in `es/monolingual/v1` and `de/monolingual/v1`
come from the Spanish and German Wiktionary via kaikki.org, CC BY-SA 4.0. They
cover headwords of the v2 packs.

## Word families

Download [Démonette-2.0's relations.csv](https://osf.io/download/8qcsw/) and pass it to the v2 build.

```sh
python3 tools/build.py --demonette /path/to/relations.csv
# To update an existing v2 database and re-export its shards:
python3 tools/build.py --from-sqlite --demonette /path/to/relations.csv
# To update the checked-in v2 shards directly:
python3 tools/build.py --refresh-shard-families --demonette /path/to/relations.csv
```

The build matches spellings and parts of speech, keeps documented derivational
links, and follows up to two simple derivation links within the same source
family using lexeme IDs. It selects up to eight relatives per part of speech,
prioritizing direct links then frequency. The direct shard refresh uses the
frequency bands in v2. Common families for *apprendre* and *comprendre* are
also curated so their frequently used forms remain discoverable. It includes
the queried headword in its family. The SQLite
`entry.word_family` column and optional 13th field of a v2 JSON entry hold the
same list of lemma and part-of-speech pairs. Definitions stay in the target
entries. Direct French Wiktionary supplements for 67 common roots live in
`tools/data/fr-family-supplements.json` and are reapplied by the same resolver
during database builds and shard-family refreshes. They use exact lemma/POS
matches and direct bidirectional links, without joining all sibling derivatives.

Word-family data is adapted from Démonette-2 by Fiammetta Namer, Nabil Hathout
and colleagues, Demonext (ANR-17-CE23-0005), [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
[Dataset](https://doi.org/10.17605/OSF.IO/DB2W8) · [Publication](https://www.peren-revues.fr/lexique/1242).
The `calmement` example also uses the documented family in French Wiktionary
([calmement](https://fr.wiktionary.org/wiki/calmement) and
[calme](https://fr.wiktionary.org/wiki/calme), CC BY-SA 4.0).

## Android app

**[Download the latest Android release](https://github.com/Ziaeemehr/zabankhan-dict/releases/latest)** — open **Assets** and download the `.apk` file. This link always points to the latest release.

`android/` holds a standalone dictionary app built on the same lookup code as the
Zabankhan reader. Choose French, English, Spanish, German, Italian or Russian; all but
French and English are experimental. The app downloads shards on demand from the GitHub
Pages site of this repository, or of zabankhan-langs for Italian and Russian, and caches them. Tap the flag to change language, and use the download button to save
the selected dictionary with its native-language definitions, where there are any: French
takes about 185 MB, English 59 MB, German 57 MB, Russian 47 MB, Spanish 44 MB and
Italian 28 MB. A complete
download stays available without checking the network. To fetch a newer edition,
delete the downloads in the app and download again.

Verb entries link to Reverso's online conjugation page.
Dictionary lookup does not depend on Reverso.

```sh
cd android
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew testDebugUnitTest assembleDebug
```

### Android builds and releases

Build and install over Wi-Fi from the repository root:

```sh
scripts/install.sh debug
scripts/install.sh release
# Override the phone address (or use ANDROID_SERIAL for a connected device):
PHONE_IP=192.168.1.71:5555 scripts/install.sh debug
```

The installer uses the reader's saved `~/.android/zabankhan-phone-ip`, falling
back to `192.168.1.71`. Connect USB once and run `adb tcpip 5555` to enable that
port. Alternatively, pair Android Wireless debugging with `adb pair`, then set
`PHONE_IP` to its connection IP and port. Both devices must be on the same network.
Release installation requires the signing environment variables below.
The script preserves data on compatible updates and never uninstalls an app.
Run `bash scripts/test-install.sh` for installer checks using fake adb and Gradle.

The **Android** GitHub Actions workflow tests and builds changes under `android/`.
Download the debug APK from its workflow artifacts for development.

For a signed release, configure these repository Actions secrets:

- `ANDROID_KEYSTORE_BASE64`: Base64-encoded release keystore.
- `ANDROID_KEYSTORE_PASSWORD`: Keystore password.
- `ANDROID_KEY_ALIAS`: Signing alias.
- `ANDROID_KEY_PASSWORD`: Signing-key password.

Keep a secure backup of the keystore and passwords: future updates need the same
key. Never commit signing material. Local release builds use the same credentials
through environment variables, with `ANDROID_KEYSTORE_PATH` pointing to the key.
Without that variable, `assembleRelease` builds an unsigned APK.

Update `APP_VERSION_NAME` and increment `APP_VERSION_CODE` in
`android/gradle.properties`, update `android/RELEASE_NOTES.md`, then push an
`android-v<APP_VERSION_NAME>` tag on the committed source. The workflow tests the
app, builds and verifies the signed APK, and publishes it with SHA-256 checksums.
Each Android release is marked Latest so the download link above updates automatically.

A release APK cannot update an installed debug build because their signing keys
differ. Uninstalling the debug app removes downloaded packs, recent words and
settings. Keep the release key unchanged for subsequent updates in place.
