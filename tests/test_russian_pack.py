"""Russian shard keys and v2 import."""
import json
import tempfile
import unittest
from pathlib import Path

from tests.test_import_en import import_en, write
import build


class RussianPackTests(unittest.TestCase):
    def test_shard_keys(self):
        words = ['стол', 'ёлка', 'йод', 'мои\u0306', 'объект', 'за\u0301мок', 'щи', 'я', 'Ärger', 'cœur']
        self.assertEqual([build.shard_key(word) for word in words],
                         ['st', 'el', 'yo', 'mo', 'ob', 'za', 'wi', 'a_', 'ar', 'c_'])
        self.assertEqual(build.shard_key('мои\u0306', 3), 'moy')

    def test_import(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        root = Path(tmp.name)
        source = root / 'source'
        source.mkdir()
        entry = [1, 'стол', 'noun', 5, '', 'm', '', [['table', 'میز', [], [], [], []]], {}, [], [], []]
        write(source / 'st.json', {'entries': [entry]})
        write(source / 'index.json', {'lang': 'ru', 'format': 2, 'version': 1, 'entries': 1,
                                      'persian': 1, 'shards': ['st']})
        import_en.import_pack(source, root=root, lang='ru')
        index = json.loads((root / 'ru/v2/index.json').read_text())
        self.assertIn('kaikki.org/dictionary/Russian/', index['sources'])
