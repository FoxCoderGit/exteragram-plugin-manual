import sys
if sys.version_info[:2] != (3, 8):
    raise SystemExit('Use CPython 3.8 for the original bytecode')
import dis
import hashlib
import json
import marshal
import types
from pathlib import Path

root = Path(__file__).resolve().parents[1] / '.local/reference'
out = root / 'disassembly'
out.mkdir(exist_ok=True)
for path in (root / 'python').rglob('*.pyc'):
    code = marshal.loads(path.read_bytes()[16:])
    target = out / (str(path.relative_to(root / 'python')).replace('\\', '_').replace('/', '_') + '.txt')
    with target.open('w', encoding='utf-8') as stream:
        dis.dis(code, file=stream)
    parts = out / path.stem
    parts.mkdir(exist_ok=True)
    def split_code(obj, prefix=''):
        name = prefix + obj.co_name.replace('<', '').replace('>', '')
        with (parts / (name + '.txt')).open('w', encoding='utf-8') as stream:
            stream.write('args: ' + repr(obj.co_varnames[:obj.co_argcount + obj.co_kwonlyargcount]) + '\n')
            stream.write('consts: ' + repr([c for c in obj.co_consts if not isinstance(c, types.CodeType)]) + '\n')
            dis.dis(obj, file=stream, depth=0)
        for child in obj.co_consts:
            if isinstance(child, types.CodeType):
                split_code(child, name + '.')
    split_code(code)
