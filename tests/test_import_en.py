"""Checks for the English pack validator and importer on a miniature pack."""
import importlib.util
import json
import sys
import tempfile
import unittest
from pathlib import Path

TOOLS = Path(__file__).resolve().parents[1] / 'tools'
sys.path.insert(0, str(TOOLS))
import import_en  # noqa: E402
from validate import validate_pack  # noqa: E402


def write(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, separators=(',', ':')), 'utf-8')


def make_v2(d, gender=''):
    d.mkdir(parents=True)
    entry = [1, 'cat', 'noun', 5, '/kæt/', gender, '', [['A pet.', 'گربه', [], [], [], []]], {}, [], [], [], '']
    write(d / 'ca.json', {'entries': [entry], 'redirects': {'cats': [[1, 0]]}, 'targets': {'1': ['cat', 'noun']},
                          'form_labels': ['pl']})
    write(d / 'index.json', {'lang': 'en', 'format': 2, 'version': 1, 'entries': 1, 'persian': 1, 'shards': ['ca'],
                             'sources': 's', 'credits': 'c'})


class ImportEnTests(unittest.TestCase):
    def test_valid_pack(self):
        with tempfile.TemporaryDirectory() as tmp:
            make_v2(Path(tmp) / 'v2')
            errors, stats = validate_pack(Path(tmp) / 'v2', 'en', 'v2')
            self.assertEqual((errors, stats['entries'], stats['persian']), ([], 1, 1))

    def test_rejects_gender_wrong_shard_and_count(self):
        with tempfile.TemporaryDirectory() as tmp:
            d = Path(tmp) / 'v2'
            make_v2(d, gender='m')
            (d / 'ca.json').rename(d / 'do.json')
            index = json.loads((d / 'index.json').read_text())
            index.update(shards=['do'], entries=2)
            write(d / 'index.json', index)
            text = ' | '.join(validate_pack(d, 'en', 'v2')[0])
            for part in ('gender must be empty', "belongs in shard ca", 'index entries 2'):
                self.assertIn(part, text)

    def test_import_is_idempotent_and_refuses_bad_source(self):
        with tempfile.TemporaryDirectory() as tmp:
            tmp = Path(tmp)
            make_v2(tmp / 'src' / 'v2')
            (tmp / 'src' / 'tatoeba_credits.tsv').write_text('id\tauthor\turl\n')
            root = tmp / 'repo'
            import_en.import_pack(tmp / 'src' / 'v2', root=root)
            first = (root / 'en/v2/index.json').read_text()
            import_en.import_pack(tmp / 'src' / 'v2', root=root)
            self.assertEqual(first, (root / 'en/v2/index.json').read_text())
            self.assertTrue((root / 'en/v2/tatoeba_credits.tsv').exists())
            self.assertIn('Open English WordNet', json.loads(first)['sources'])
            bad = tmp / 'bad' / 'v2'
            make_v2(bad, gender='f')
            (bad.parent / 'tatoeba_credits.tsv').write_text('x')
            with self.assertRaises(SystemExit):
                import_en.import_pack(bad, root=root)
            self.assertEqual(first, (root / 'en/v2/index.json').read_text())


if __name__ == '__main__':
    unittest.main()
