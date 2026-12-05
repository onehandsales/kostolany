"""Specification invariants and negative controls; NOT product, PostgreSQL or provider execution."""
from pathlib import Path
import hashlib, json, re

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
SQL = '\n'.join(p.read_text() for p in sorted((HERE.parent / 'ddl').glob('*.sql')))
TRACE = json.loads((HERE / 'traceability.json').read_text())
OAS = json.loads((HERE.parent / 'openapi/openapi.json').read_text())
REGISTER = json.loads((HERE / 'conditional-register.json').read_text())
count = 0
def check(value, message):
    global count
    count += 1
    if not value: raise AssertionError(message)

def structural(sql):
    for text in [
        'UNIQUE (author_id,intake_sequence)',
        'UNIQUE (producer,consumer,scope_id,schedule_key)',
        "((consumer='digest.schedule')=(schedule_key IS NOT NULL))",
        "consumer<>'digest.schedule' OR (payload IS NOT NULL",
        'gap_count IS NOT NULL AND gap_count=0',
        'pending_count=0 AND quarantined_count=0',
        'FOREIGN KEY (coverage_id,author_id) REFERENCES app.aggregation_coverage (id,user_id)',
        'PRIMARY KEY (resource_id,resource_generation,ordinal)',
        "state<>'ready' OR (num_nonnulls(sha256,duration_ms,byte_length)=3",
        "state<>'sending' OR lease_token IS NOT NULL",
        'num_nonnulls(admission_closed_before,closure_policy_version) IN (0,2)',
    ]:
        if text not in sql: raise AssertionError('Missing independent contract: ' + text)
structural(SQL)
mutations = [
    ('UNIQUE (author_id,intake_sequence)', 'UNIQUE (author_id,event_id)'),
    ('UNIQUE (producer,consumer,scope_id,schedule_key)', 'CHECK (true)'),
    ('gap_count IS NOT NULL AND gap_count=0', 'gap_count=0'),
    ('pending_count=0 AND quarantined_count=0', 'pending_count=0'),
    ('FOREIGN KEY (coverage_id,author_id) REFERENCES app.aggregation_coverage (id,user_id)',
     'FOREIGN KEY (coverage_id) REFERENCES app.aggregation_coverage (id)'),
    ('PRIMARY KEY (resource_id,resource_generation,ordinal)', 'PRIMARY KEY (resource_id,ordinal)'),
    ("state<>'ready' OR (num_nonnulls(sha256,duration_ms,byte_length)=3", "state<>'ready' OR (num_nonnulls(sha256,duration_ms,byte_length)>=0"),
    ("state<>'sending' OR lease_token IS NOT NULL", 'true'),
]
for old, new in mutations:
    failed = False
    try: structural(SQL.replace(old, new))
    except AssertionError: failed = True
    check(failed, 'Mutation unexpectedly passed: ' + old)

# Small specification oracles use synthetic metadata only. They cannot prove collection or SQL behavior.
cases = []
def case(name, actual, expected):
    check(actual == expected, name)
    cases.append({'name': name, 'expected': expected, 'actual': actual})
def may_seal(pending=0, quarantined=0, gaps=0, proof=True, from_=0, until=20, asof=20):
    return pending == quarantined == 0 and gaps is not None and gaps == 0 and proof and 0 <= from_ <= until <= asof
case('known complete input range', may_seal(), True)
case('pending input blocks seal', may_seal(pending=1), False)
case('quarantine blocks seal', may_seal(quarantined=1), False)
case('unknown gaps are not zero', may_seal(gaps=None), False)
case('observed gap blocks seal', may_seal(gaps=1), False)
case('missing collector evidence blocks seal', may_seal(proof=False), False)
case('future covered range is not current proof', may_seal(until=21), False)
def included(author, receipt_author, fact_seq, receipt_seq, fact_cut=100, input_cut=50):
    return author == receipt_author and fact_seq <= fact_cut and receipt_seq <= input_cut
case('fact within both cutoffs', included('A','A',100,50), True)
case('newer receipt with lower fact sequence excluded', included('A','A',90,51), False)
case('newer fact excluded', included('A','A',101,50), False)
case('another author excluded', included('A','B',90,49), False)
def whole(segments, total, generation=2):
    end = 0
    for ordinal, row in enumerate(segments):
        if row['ordinal'] != ordinal or row['generation'] != generation or row['start'] != end or row['end'] <= end or row['state'] != 'ready': return False
        end = row['end']
    return bool(segments) and end == total
good = [{'ordinal':0,'generation':2,'start':0,'end':5,'state':'ready'}, {'ordinal':1,'generation':2,'start':5,'end':9,'state':'ready'}]
case('whole long body ready', whole(good,9), True)
for name, field, value in [('gap','start',6),('overlap','start',4),('missing ordinal','ordinal',2),('unknown synthesis','state','unknown'),('old generation','generation',1)]:
    bad = [dict(r) for r in good]; bad[1][field] = value
    case(name, whole(bad,9), False)
case('truncated last segment', whole(good,10), False)
case('empty body is not ready audio', whole([],0), False)
def slot(recipient='A', channel='app', frequency='daily', start=0, end=1, policy='v1'):
    return hashlib.sha256(json.dumps([recipient,channel,frequency,start,end],separators=(',',':')).encode()).hexdigest()
case('policy change does not create second same slot', slot(policy='v1') == slot(policy='v2'), True)
case('recipient scope differs', slot() == slot(recipient='B'), False)
case('email and app schedules differ', slot() == slot(channel='email'), False)
case('new interval differs', slot() == slot(start=1,end=2), False)

expected = {'CA-P03','MM-P01','MM-U01','NS-U01','NS-U02','NS-U03'}
check(set(REGISTER['issues']) == expected, 'six distinct issues')
check(sum(len(v['rows']) for v in REGISTER['issues'].values()) == 9, 'nine rows, no double count')
for id, issue in REGISTER['issues'].items():
    check(issue['technicalDecisions'] and issue['remainingEvidence'], id + ' missing concrete scope')
    check(issue['runtime'] == 'not_run' and issue['status'] == 'conditional', id + ' false completion')
    for source in issue['localEvidence']: check((ROOT / source).is_file(), id + ' evidence missing')
ops = {op['x-api-id']: op for value in OAS['paths'].values() for op in value.values() if isinstance(op,dict) and 'x-api-id' in op}
linked = set()
for api, op in ops.items():
    if 'x-conditional-contract' in op:
        contract = op['x-conditional-contract']
        check((ROOT / contract['source']).is_file(), api + ' contract missing')
        check(set(contract['issues']) <= expected, api + ' unknown issue')
        check(contract['providerExecution'] == 'not_run', api + ' false execution')
        linked.update(contract['issues'])
check(linked == expected, 'all six issues connected to OpenAPI')
check(len(TRACE['tables']) == 73 and len(ops) == 115, 'integrated inventory')
check(set(t['id'] for t in TRACE['tables']) >= {'DB-ANA-06','DB-ANA-07','DB-AUD-03'}, 'internal structure missing')
text = (ROOT/'AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md').read_text()
for phrase in ['intake_sequence <= intake_watermark','source_watermark','admission_closed_before','원본 purge','전체 Lifetime','최근 10호','UUIDv4']:
    check(phrase in text, 'missing cross-contract boundary: ' + phrase)
result = {'date':'2026-12-05','result':'passed','assertions':count,'specificationCases':cases,'negativeMutationControls':len(mutations),'issues':6,'conditionalRows':9,'tables':73,'httpOperations':115,'scope':'static source/SQL/OAS links and synthetic contract invariants only; PostgreSQL, FE, providers, collection and delivery not executed'}
(HERE/'conditional-result.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
print(json.dumps({k:v for k,v in result.items() if k!='specificationCases'},ensure_ascii=False,indent=2))
