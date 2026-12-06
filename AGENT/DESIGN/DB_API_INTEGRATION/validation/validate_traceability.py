"""Check source hashes, bidirectional trace edges and local document links; no network/DB."""
from pathlib import Path
import hashlib, json, re, unicodedata
from urllib.parse import unquote

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
trace = json.loads((HERE / 'traceability.json').read_text())
oas = json.loads((HERE.parent / 'openapi/openapi.json').read_text())
errors = []
links = 0
cache = {}

def anchors(path):
    if path in cache:
        return cache[path]
    text = path.read_text()
    result = set(re.findall(r'<a\s+(?:name|id)=["\x27]([^"\x27]+)', text))
    seen = {}
    for line in text.splitlines():
        match = re.match(r'^#{1,6}\s+(.+?)\s*#*$', line)
        if not match:
            continue
        heading = re.sub(r'\[([^]]+)\]\([^)]+\)', r'\1', match[1])
        heading = re.sub(r'<[^>]+>', '', heading).lower()
        slug = ''.join(c for c in heading if c in ' -_' or unicodedata.category(c)[0] in 'LN' or c == '\u200d').replace(' ', '-')
        count = seen.get(slug, 0)
        seen[slug] = count + 1
        result.add(slug + (f'-{count}' if count else ''))
    cache[path] = result
    return result

def check_links(path, text):
    global links
    for match in re.finditer(r'!?\[[^\]\n]*\]\((<[^>\n]+>|[^)\n]+)\)', text):
        target = match[1].strip().strip('<>')
        if re.match(r'^(?:[a-zA-Z][a-zA-Z0-9+.-]*:|//)', target):
            continue
        target = unquote(target.split(' "', 1)[0])
        file, _, fragment = target.partition('#')
        dest = (path.parent / file).resolve() if file else path.resolve()
        links += 1
        if not dest.exists():
            errors.append([str(path.relative_to(ROOT)), 'missing file', target])
        elif fragment and dest.suffix == '.md' and fragment not in anchors(dest):
            errors.append([str(path.relative_to(ROOT)), 'missing anchor', target])

for name, expected in trace['sourceHashes'].items():
    assert hashlib.sha256((ROOT / name).read_bytes()).hexdigest() == expected, 'Source changed: ' + name
for name, expected in trace.get('reviewEvidenceHashes', {}).items():
    assert hashlib.sha256((ROOT / name).read_bytes()).hexdigest() == expected, 'Review evidence changed: ' + name

reqs = trace['requirements']
tables = {row['id']: row for row in trace['tables']}
apis = {row['id']: row for row in trace['apis']}
assert len(reqs) == 80 and len(tables) == 73 and len(apis) == 115
assert sum(key.startswith('REQ-') for key in reqs) == 71
assert sum(key.startswith('NFR-') for key in reqs) == 9
for req, row in reqs.items():
    assert row['logicalRelation'], req + ' missing logical relation/boundary'
    for api in row['apis']:
        assert req in apis['API-' + api]['requirements'], (req, api)
    for table in row['tables']:
        assert req in tables[table]['requirements'], (req, table)
for api, row in apis.items():
    assert row['requirements'], api + ' unexplained endpoint'
    for req in row['requirements']:
        assert api.removeprefix('API-') in reqs[req]['apis'], (api, req)
    for table in row['tables']:
        assert api in tables[table]['apis'], (api, table)
for table, row in tables.items():
    assert row['requirements'], table + ' unexplained storage'
    for req in row['requirements']:
        assert table in reqs[req]['tables'], (table, req)
    # 테이블 쪽에만 남은 연결과 존재하지 않는 API도 역방향에서 거절한다.
    for api in row['apis']:
        assert api in apis and table in apis[api]['tables'], (table, api)

status = json.loads((HERE / 'stage5-status.json').read_text())
assert len(status['areas']) == 5
detail = (ROOT / 'TODO/DB_API_DETAIL_CHECKLIST.md').read_text()
account = re.split(r'^## 기능별 작성·대조\n', detail, flags=re.M)[1].split('## 공통 품질 대조', 1)[0]
for row, prefix, source in zip(status['areas'], ['REQ-', 'CA-F', 'LC-F', 'MM-F', 'NS-F'], [account, detail, detail, detail, detail]):
    lines = [line for line in source.splitlines() if line.startswith('| ' + prefix)]
    checks = [re.findall(r'\[([x ])\]', line) for line in lines]
    assert all(len(values) == 2 for values in checks), prefix
    assert (row['rows'], row['written'], row['reviewed']) == (len(lines), sum(v[0] == 'x' for v in checks), sum(v[1] == 'x' for v in checks)), prefix
    remaining = [line.split('|')[1].strip().split()[0] for line, values in zip(lines, checks) if values[1] != 'x']
    assert row['remaining'] == remaining, prefix
assert status['totalAreaRows'] == sum(r['rows'] for r in status['areas']) == 135
assert status['writtenAreaRows'] == sum(r['written'] for r in status['areas']) == 135
assert status['reviewedAreaRows'] == sum(r['reviewed'] for r in status['areas']) == 126
assert status['conditionalRows'] == sum(len(r['remaining']) for r in status['areas']) == 9
assert {x for values in status['issues'].values() for x in values} == {x for row in status['areas'] for x in row['remaining']}
assert len(status['issues']) == 6 and not status['stage5Complete']

documents = {ROOT / name for name in trace['sourceHashes'] if name.endswith('.md')}
documents |= {HERE.parent.parent / 'DB_API_INTEGRATION.md', HERE.parent / 'TRACEABILITY.md', HERE.parent / 'VALIDATION.md', ROOT / 'TODO/DB_API_INTEGRATION_CHECKLIST.md'}
documents.add(ROOT / 'TODO/DB_API_STAGE5_REVIEW.md')
# 서비스6에서 추가한 판정·근거 링크도 같은 검사 범위에 포함한다.
documents.add(ROOT / 'TODO/DB_API_STAGE6_REVIEW.md')
for path in sorted(documents):
    text = path.read_text()
    check_links(path, text)
    explicit = re.findall(r'<a\s+id="([^"]+)"', text)
    assert len(explicit) == len(set(explicit)), 'Duplicate explicit anchors: ' + str(path)
    assert '\ufffd' not in text, 'Invalid Unicode replacement: ' + str(path)
for methods in oas['paths'].values():
    for operation in methods.values():
        check_links(HERE.parent / 'openapi/openapi.json', operation['description'])
        source = operation['x-contract-source']
        assert source['anchor'] in anchors(ROOT / source['path']), source

result = {'date': '2026-12-05', 'requirements': len(reqs), 'tables': len(tables), 'apis': len(apis), 'requirementApiEdges': sum(len(v['apis']) for v in reqs.values()), 'sourceHashes': len(trace['sourceHashes']), 'markdownFiles': len(documents), 'localLinksAndAnchors': links, 'errors': errors, 'result': 'failed' if errors else 'passed', 'scope': 'source/trace/document structure only; no runtime or provider validation'}
result['reviewEvidenceHashes'] = len(trace.get('reviewEvidenceHashes', {}))
result['stage5Progress'] = {'writtenAreaRows': status['writtenAreaRows'], 'reviewedAreaRows': status['reviewedAreaRows'], 'conditionalRows': status['conditionalRows'], 'issues': len(status['issues'])}
(HERE / 'trace-result.json').write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
print(json.dumps(result, ensure_ascii=False, indent=2))
raise SystemExit(bool(errors))
