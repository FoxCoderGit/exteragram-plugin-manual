"""Execute original Python 3.8 bytecode against an explicitly fake Java host.

This checks Python semantics only. It does not emulate Android or ART hooks.
Only locally generated probe plugins are executed.
"""
import builtins
import importlib
import inspect
import json
import re
import sys
import tempfile
import types
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
ROOT = REPO / '.local/reference'
sys.path.insert(0, str(ROOT / 'python'))
sys.path.insert(0, str(ROOT / 'assets/chaquopy/requirements-common.imy'))

def module(name, **attrs):
    obj = types.ModuleType(name)
    obj.__dict__.update(attrs)
    sys.modules[name] = obj
    if '.' in name:
        parent, child = name.rsplit('.', 1)
        if parent not in sys.modules:
            module(parent)
        setattr(sys.modules[parent], child, obj)
    return obj

class Prefs:
    def __init__(self): self.data = {}
    def getBoolean(self, key, default): return self.data.get(key, default)
    def putBoolean(self, key, value): self.data[key] = value; return self
    def remove(self, key): self.data.pop(key, None); return self
    def apply(self): pass

prefs = Prefs()
config = types.SimpleNamespace(preferences=prefs, editor=prefs, pluginsSafeMode=False)
constants = types.SimpleNamespace()
java = (REPO / 'reference/jadx/sources/com/exteragram/messenger/plugins/PluginsConstants.java').read_text(encoding='utf-8')
current = constants
for line in java.splitlines():
    match = re.search(r'public static (?:final )?class (\w+)', line)
    if match:
        current = types.SimpleNamespace()
        setattr(constants, match.group(1), current)
    match = re.search(r'public static final String (\w+) = "([^"]*)";', line)
    if match: setattr(current, match.group(1), match.group(2))

class Controller:
    calls = []
    @classmethod
    def getInstance(cls): return cls()
    def __getattr__(self, name):
        def invoke(*args):
            self.calls.append((name, args))
        return invoke

class Hook: pass
Hook.MethodHookParam = Hook
Hook.Unhook = Hook
module('com.exteragram.messenger', ExteraConfig=config)
module('com.exteragram.messenger.plugins', PluginsController=Controller, PluginsConstants=constants)
module('com.exteragram.messenger.plugins.xposed', PyMethodHook=Hook, PyMethodReplacement=Hook)
module('de.robv.android.xposed', XposedBridge=Hook, XC_MethodHook=Hook)
module('java.lang.reflect', Member=Hook)
module('org.telegram.messenger', BuildVars=types.SimpleNamespace(BUILD_VERSION_STRING='11.12.1'))
logs = []
module('android_utils', log=logs.append)
base = importlib.import_module('base_plugin')
manager = importlib.import_module('plugins_manager').PluginsManager
results = []

def check(name, actual, expected):
    assert actual == expected, (name, actual, expected)
    results.append({'name': name, 'actual': actual, 'expected': expected, 'passed': True})

def make_plugin(strategy, field, value):
    p = base.BasePlugin()
    p.id = 'probe'
    p.enabled = True
    result = base.HookResult(strategy=strategy, **{field: value})
    p.pre_request_hook = lambda *args: result
    p.post_request_hook = lambda *args: result
    p.on_update_hook = lambda *args: result
    p.on_updates_hook = lambda *args: result
    p.on_send_message_hook = lambda *args: result
    return p

for field, method, args in [
    ('request', 'execute_pre_request_hook', ('TL_test', 0, 'original')),
    ('update', 'execute_on_update_hook', ('TL_test', 0, 'original')),
    ('updates', 'execute_on_updates_hook', ('TL_test', 0, 'original')),
    ('params', 'execute_on_send_message_hook', (0, 'original')),
]:
    for strategy in base.HookStrategy:
        p = make_plugin(strategy, field, 'changed')
        manager._plugins = {'probe': p}
        result = getattr(manager, method)(['probe'], *args)
        expected = None if strategy == base.HookStrategy.CANCEL else ('original' if strategy == base.HookStrategy.DEFAULT else 'changed')
        check(method + ':' + strategy.name, getattr(result, field), expected)
    p = make_plugin(base.HookStrategy.MODIFY_FINAL, field, None)
    later = make_plugin(base.HookStrategy.MODIFY, field, 'later')
    manager._plugins = {'probe': p, 'later': later}
    result = getattr(manager, method)(['probe', 'later'], *args)
    check(method + ':MODIFY_FINAL(None) continues', getattr(result, field), 'later')

p = make_plugin(base.HookStrategy.CANCEL, 'response', 'changed')
manager._plugins = {'probe': p}
r = manager.execute_post_request_hook(['probe'], 'TL_test', 0, 'original', 'old_error')
check('post CANCEL ignored', [r.response, r.error], ['original', 'old_error'])
p = make_plugin(base.HookStrategy.MODIFY, 'response', None)
p.post_request_hook = lambda *args: base.HookResult(strategy=base.HookStrategy.MODIFY, response=None, error=None)
manager._plugins = {'probe': p}
r = manager.execute_post_request_hook(['probe'], 'TL_test', 0, 'original', 'old_error')
check('post None keeps original values', [r.response, r.error], ['original', 'old_error'])
p.post_request_hook = lambda *args: base.HookResult(strategy=base.HookStrategy.MODIFY_FINAL)
later = make_plugin(base.HookStrategy.MODIFY, 'response', 'later')
manager._plugins['later'] = later
r = manager.execute_post_request_hook(['probe', 'later'], 'TL_test', 0, 'original', 'old_error')
check('post MODIFY_FINAL(None) stops', r.response, 'original')

metadata = manager._parse_metadata(b'__id__="probe"\n__name__="Probe"\n__version__="1" + ".0"\n')
check('computed metadata ignored', metadata.version, None)
manager._check_min_version(base.PluginMetadata('probe', 'Probe', None, None, None, None, '11.9.0'))
check('bundled packaging version comparison', True, True)

builtins._plugin_probe = []
code = '''import builtins
__id__ = "probe_lifecycle"
__name__ = "Probe lifecycle"
builtins._plugin_probe.append(["module", __name__])
class Probe(BasePlugin):
    def __init__(self):
        super().__init__()
        builtins._plugin_probe.append(["constructor", self.id])
    def on_plugin_load(self):
        builtins._plugin_probe.append(["load", self.id])
    def on_plugin_unload(self):
        builtins._plugin_probe.append(["unload", self.id])
'''
with tempfile.TemporaryDirectory(prefix='extera_probe_') as folder:
    manager._plugins = {}
    manager._plugins_dir = folder
    source = Path(folder) / 'input.plugin'
    source.write_text(code, encoding='utf-8')
    manager.validate_plugin_from_file(str(source))
    check('metadata validation executes no plugin code', len(builtins._plugin_probe), 0)
    manager.load_plugin_from_file(str(source))
    trace = builtins._plugin_probe[:]
    counts = {kind: sum(1 for e in trace if e[0] == kind) for kind in ['module', 'constructor', 'load', 'unload']}
    check('disabled install lifecycle counts', counts, {'module': 2, 'constructor': 3, 'load': 2, 'unload': 2})
    check('new install disabled', manager._plugins['probe_lifecycle'].enabled, False)
    check('install preserves original source file', source.exists(), True)
    p = manager._plugins['probe_lifecycle']
    manager.set_plugin_enabled(p.id, True)
    check('enable keeps same instance', manager._plugins[p.id] is p, True)
    manager.set_plugin_enabled(p.id, False)
    manager.set_plugin_enabled(p.id, True)
    check('re-enable keeps same instance', manager._plugins[p.id] is p, True)
    manager.shutdown()

report = {'scope': 'Original Python 3.8 bytecode, fake Java host; no Android/ART validation', 'checks': results, 'install_trace': trace}
(ROOT / 'probe-results.json').write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding='utf-8')
print('Passed {} checks against original bytecode'.format(len(results)))

# Reference outputs from the unmodified parser, with fake TL entity classes.
class TLTypes:
    def __getattr__(self, name): return type(name, (), {})
module('org.telegram.tgnet', TLRPC=TLTypes())
markdown = importlib.import_module('markdown_utils')
samples = ['plain', '*bold*', '**bold**', '_italic_', '__under__', '~strike~', '||secret||',
           '`code`', '```python\nprint(1)\n```', '[site](https://example.com)',
           '![emoji](12345)', '![emoji](tg://emoji?id=12345)', '*a _b_ c*',
           '\\*literal\\*', '\U0001f600 *bold*', '*\U0001f600*', 'a\r\nb',
           '*unclosed', '[bad](link', '`unclosed', '||unclosed', '',
           '[*bold*](https://example.com)', 'a_b_c', '@user_name', '*one* *two*']
vectors = []
for text in samples:
    row = {'input': text}
    try:
        parsed = markdown.parse_markdown(text)
        row['text'] = parsed.text
        row['entities'] = [dict(vars(e), type=e.type.value) for e in parsed.entities]
    except Exception as error:
        row['error_type'] = type(error).__name__
        row['error'] = str(error)
    vectors.append(row)
(ROOT / 'markdown-vectors.json').write_text(json.dumps(vectors, ensure_ascii=False, indent=2), encoding='utf-8')

module('android.view', View=Hook)
settings = importlib.import_module('ui.settings')
api = {}
for mod in [base, settings, markdown]:
    entries = {}
    for name, value in vars(mod).items():
        if name.startswith('_') or getattr(value, '__module__', None) != mod.__name__:
            continue
        try: entries[name] = str(inspect.signature(value))
        except (TypeError, ValueError): continue
        if isinstance(value, type):
            for member, func in vars(value).items():
                if callable(func):
                    try: entries[name + '.' + member] = str(inspect.signature(func))
                    except (TypeError, ValueError): pass
    api[mod.__name__] = entries
(ROOT / 'runtime-signatures.json').write_text(json.dumps(api, ensure_ascii=False, indent=2), encoding='utf-8')
print('Saved {} markdown reference vectors and runtime signatures'.format(len(vectors)))

sys.modules['org.telegram.messenger'].FileLoader = types.SimpleNamespace(
    MEDIA_DIR_FILES=0, getDirectory=lambda _: types.SimpleNamespace(getAbsolutePath=lambda: '/fake/files'))
sys.modules['android_utils'].run_on_ui_thread = lambda fn, delay=0: None
dev = importlib.import_module('dev_server').DevServer
class Socket:
    def __init__(self): self.data = b''
    def sendall(self, value): self.data += value
dev_vectors = []
for command in [{'@': 'ping', '#': 1}, {'@': 'unknown', '#': 'x'},
                {'@': 'enable_plugin', '#': 2}, {'@': 'reload_plugin', '#': 3, 'plugin_id': 'missing'},
                {'@': 'get_plugins', '#': 4}]:
    sock = Socket()
    dev._process_command(command, sock)
    dev_vectors.append({'input': command, 'output': json.loads(sock.data)})
sock = Socket()
remaining = dev._process_buffer(b'{"@":"ping","#":10}{"@":"ping","#":11}{"@":', sock)
assert remaining == b'{"@":'
dev_vectors.append({'input_raw': '{"@":"ping","#":10}{"@":"ping","#":11}{"@":',
                    'output_raw': sock.data.decode(), 'remaining': remaining.decode()})
(ROOT / 'dev-protocol-vectors.json').write_text(json.dumps(dev_vectors, ensure_ascii=False, indent=2), encoding='utf-8')
print('Saved 6 dev protocol reference vectors (no network sockets opened)')
