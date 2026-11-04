import ast
import json
import re
import unittest
from pathlib import Path
from urllib.parse import unquote

ROOT = Path(__file__).resolve().parents[1]


def tracked_candidates():
    return [p for p in ROOT.rglob('*') if p.is_file()
            and not any(part in {'.git', '.local', '__pycache__', '.venv', 'venv'}
                        for part in p.relative_to(ROOT).parts)]


class RepositoryTests(unittest.TestCase):
    def read_json(self, name):
        return json.loads((ROOT / 'reference' / name).read_text(encoding='utf-8'))

    def test_markdown_links(self):
        checked = 0
        for path in tracked_candidates():
            if path.suffix != '.md':
                continue
            text = path.read_text(encoding='utf-8')
            text = re.sub(r'```[\s\S]*?```', '', text)
            text = re.sub(r'`[^`\n]*`', '', text)
            for match in re.finditer(r'\[[^\]]*\]\(([^)]+)\)', text):
                url = match.group(1).split('#', 1)[0]
                if not url or '://' in url or url.startswith('mailto:'):
                    continue
                target = (path.parent / unquote(url)).resolve()
                with self.subTest(document=str(path.relative_to(ROOT)), link=url):
                    self.assertTrue(target.exists(), 'Broken local link: ' + str(target))
                    self.assertTrue(target == ROOT or ROOT in target.parents)
                checked += 1
        self.assertGreater(checked, 200)

    def test_runtime_observations(self):
        data = self.read_json('probe-results.json')
        self.assertEqual(len(data['checks']), 31)
        self.assertTrue(all(row['passed'] and row['actual'] == row['expected'] for row in data['checks']))
        trace = data['install_trace']
        self.assertEqual({kind: sum(row[0] == kind for row in trace)
                          for kind in ['module', 'constructor', 'load', 'unload']},
                         {'module': 2, 'constructor': 3, 'load': 2, 'unload': 2})

    def test_markdown_vectors(self):
        rows = self.read_json('markdown-vectors.json')
        self.assertEqual(len(rows), 26)
        for row in rows:
            self.assertIn('input', row)
            self.assertTrue(('text' in row and 'entities' in row) or 'error_type' in row)
        vectors = {row['input']: row for row in rows}
        self.assertEqual(vectors['**bold**']['entities'], [])
        self.assertEqual(vectors['*\U0001f600*']['entities'][0]['length'], 2)

    def test_dev_vectors(self):
        rows = self.read_json('dev-protocol-vectors.json')
        self.assertEqual(len(rows), 6)
        self.assertEqual(rows[0]['output'], {'#': 1, 'pong': True})
        self.assertEqual(rows[-1]['remaining'], '{"@":')
        self.assertIn('}{', rows[-1]['output_raw'])

    def test_plugin_examples_have_metadata(self):
        examples = list((ROOT / 'examples').glob('*.plugin'))
        self.assertTrue(examples)
        for path in examples:
            tree = ast.parse(path.read_text(encoding='utf-8'))
            metadata = {}
            for node in tree.body:
                if isinstance(node, ast.Assign) and isinstance(node.value, ast.Constant):
                    for target in node.targets:
                        if isinstance(target, ast.Name):
                            metadata[target.id] = node.value.value
            self.assertTrue(metadata.get('__id__'))
            self.assertTrue(metadata.get('__name__'))
            self.assertTrue(any(isinstance(node, ast.ClassDef) for node in tree.body))

    def test_tools_parse_as_python(self):
        for path in (ROOT / 'tools').glob('*.py'):
            with self.subTest(tool=path.name):
                ast.parse(path.read_text(encoding='utf-8'))

    def test_no_executable_analysis_assets(self):
        forbidden = {'.apk', '.apks', '.aab', '.so', '.pyc', '.pyo', '.imy', '.zip', '.exe', '.dll', '.dex', '.egg'}
        for path in tracked_candidates():
            self.assertNotIn(path.suffix.lower(), forbidden, str(path))
            if path.suffix == '.md':
                self.assertNotRegex(path.read_text(encoding='utf-8'), r'(?i)[A-Z]:[\\/]Users[\\/]')

    def test_native_dependencies_have_both_abis(self):
        rows = self.read_json('native/elf-inventory.json')
        index = {row['path']: row for row in rows}
        self.assertEqual(len(index), 6)
        for abi in ['arm64-v8a', 'armeabi-v7a']:
            hook = index['lib/' + abi + '/libaliuhook.so']
            self.assertTrue({'liblsplant.so', 'libc++_shared.so'} <= set(hook['needed']))
            names = {entry['name'] for entry in hook['exports']}
            self.assertIn('Java_de_robv_android_xposed_XposedBridge_hook0', names)
            self.assertIn('DobbyHook', names)


if __name__ == '__main__':
    unittest.main()
