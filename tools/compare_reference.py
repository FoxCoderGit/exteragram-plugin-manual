"""Compare a local original-bytecode run with the published observations."""
import json
import re
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]


def read(path):
    return json.loads(path.read_text(encoding='utf-8'))


def normalized_trace(trace):
    return [[re.sub(r'(?<=_)[0-9a-f]{8}$', '<random>', str(value)) for value in row]
            for row in trace]


def main():
    expected = REPO / 'reference'
    actual = REPO / '.local/reference'
    golden = read(expected / 'probe-results.json')
    local = read(actual / 'probe-results.json')
    if local['checks'] != golden['checks']:
        raise AssertionError('Runtime check results differ from published observations')
    if normalized_trace(local['install_trace']) != normalized_trace(golden['install_trace']):
        raise AssertionError('Lifecycle trace differs after random-ID normalization')
    for filename in ['markdown-vectors.json', 'dev-protocol-vectors.json']:
        if read(actual / filename) != read(expected / filename):
            raise AssertionError(filename + ' differs')
    print('Matched {} checks, lifecycle trace, 26 Markdown vectors, 6 dev vectors'.format(len(local['checks'])))


if __name__ == '__main__':
    main()
