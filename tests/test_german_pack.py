"""German v2 import and the Persian reverse-search wire format."""
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from tests.test_import_en import TOOLS, import_en, write


def make_pack(directory, words):
    directory.mkdir()
    entries = [
        [i, word, 'noun', 5, '/haʊ̯s/', 'n', '', [['house', 'خانه، كاشانه', [], [], [], []]],
         {}, [], [], []]
        for i, word in enumerate(words, 1)
    ]
    write(directory / 'ha.json', {'entries': entries})
    write(directory / 'index.json', {
        'lang': 'de', 'format': 2, 'version': 1, 'entries': len(entries),
        'persian': len(entries), 'shards': ['ha'],
    })


class GermanPackTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.source = self.root / 'source'
        self.target = self.root / 'de/v2'

    def test_import_credits_idempotence_and_refusal(self):
        make_pack(self.source, ['Haus', 'Hausboot'])
        import_en.import_pack(self.source, root=self.root, lang='de')
        index_path = self.target / 'index.json'
        first = index_path.read_bytes()
        inode = self.target.stat().st_ino
        index = json.loads(first)
        for field in ('sources', 'credits'):
            for text in ('English Wiktionary via kaikki.org (CC BY-SA 4.0',
                         'wordfreq (CC BY-SA 4.0', 'Persian meanings are AI generated'):
                self.assertIn(text, index[field])
        self.assertEqual({p.name for p in self.target.iterdir()}, {'ha.json', 'index.json'})
        self.assertEqual((self.target / 'ha.json').read_bytes(), (self.source / 'ha.json').read_bytes())

        import_en.import_pack(self.source, root=self.root, lang='de')
        invalid = self.root / 'invalid'
        make_pack(invalid, ['Baum'])
        with self.assertRaises(SystemExit):
            import_en.import_pack(invalid, root=self.root, lang='de')
        smaller = self.root / 'smaller'
        make_pack(smaller, ['Haus'])
        with self.assertRaisesRegex(SystemExit, 'refusing'):
            import_en.import_pack(smaller, root=self.root, lang='de')
        self.assertEqual(self.target.stat().st_ino, inode)
        self.assertEqual(index_path.read_bytes(), first)
        self.assertEqual(list(self.target.parent.iterdir()), [self.target])

    def test_spanish_pack_gets_its_own_credits(self):
        make_pack(self.source, ['Haus'])
        index_path = self.source / 'index.json'
        write(index_path, json.loads(index_path.read_text()) | {'lang': 'es'})
        with self.assertRaisesRegex(SystemExit, 'German'):
            import_en.import_pack(self.source, root=self.root, lang='de')
        import_en.import_pack(self.source, root=self.root, lang='es')
        index = json.loads((self.root / 'es/v2/index.json').read_text())
        self.assertEqual(index['lang'], 'es')
        self.assertIn('kaikki.org/dictionary/Spanish/', index['sources'])

    def test_reverse_shards_match_app_layout(self):
        make_pack(self.source, ['Haus'])
        import_en.import_pack(self.source, root=self.root, lang='de')
        stale = self.target / 'reverse-fa-0600.json'
        stale.write_text('[]')
        command = [sys.executable, str(TOOLS / 'add_en_reverse.py'), '--lang', 'de']
        subprocess.run(command, cwd=self.root, check=True, capture_output=True)
        output = {p.name: p.read_bytes() for p in self.target.iterdir()}
        index = json.loads(output['index.json'])
        self.assertEqual(index['shards'], ['ha'])
        self.assertEqual(index['reverse'], {'fa': ['reverse-fa-062e', 'reverse-fa-06a9']})
        self.assertEqual(json.loads(output['reverse-fa-062e.json']),
                         [['خانه', 1, 'Haus', 'noun', 5, '/haʊ̯s/', 'خانه']])
        self.assertEqual(json.loads(output['reverse-fa-06a9.json']),
                         [['کاشانه', 1, 'Haus', 'noun', 5, '/haʊ̯s/', 'كاشانه']])
        self.assertFalse(stale.exists())
        subprocess.run(command, cwd=self.root, check=True, capture_output=True)
        self.assertEqual(output, {p.name: p.read_bytes() for p in self.target.iterdir()})
