"""Offline lexical/contract checks. This is NOT a PostgreSQL SQL parser or execution test."""
import hashlib,json,re,sys,subprocess,tempfile
from pathlib import Path

HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[3]
TRACE=json.loads((HERE/'traceability.json').read_text())
if '--trace-override' in sys.argv:TRACE=json.loads(Path(sys.argv[sys.argv.index('--trace-override')+1]).read_text())
FILES=list(sorted((HERE.parent/'ddl').glob('*.sql')))
SQL='\n'.join(p.read_text() for p in FILES)
if '--sql-override' in sys.argv:SQL=Path(sys.argv[sys.argv.index('--sql-override')+1]).read_text()
count=0
def check(value,message):
 global count
 count+=1
 if not value:raise AssertionError(message)

def scan(text):
 """Check quote/dollar-quote/comment termination and parentheses, outside SQL literals."""
 i=0;depth=0;statements=0
 while i<len(text):
  if text.startswith('--',i):
   end=text.find('\n',i);i=len(text) if end<0 else end+1;continue
  if text.startswith('/*',i):
   end=text.find('*/',i+2);check(end>=0,'unterminated comment');i=end+2;continue
  m=re.match(r'\$(?:[A-Za-z_][A-Za-z_0-9]*)?\$',text[i:])
  if m:
   end=text.find(m[0],i+len(m[0]));check(end>=0,'unterminated dollar quote');i=end+len(m[0]);continue
  if text[i] in "'\"":
   quote=text[i];i+=1
   while i<len(text):
    if text[i]==quote:
     if i+1<len(text) and text[i+1]==quote:i+=2;continue
     i+=1;break
    i+=1
   else:raise AssertionError('unterminated string')
   continue
  if text[i]=='(':depth+=1
  if text[i]==')':depth-=1;check(depth>=0,'unbalanced parenthesis')
  if text[i]==';':statements+=1
  i+=1
 check(depth==0,'unclosed parenthesis')
 return statements

statements=scan(SQL)
tables={}
for m in re.finditer(r'^CREATE TABLE app\.(\w+) \(\n([\s\S]*?)\n\);',SQL,re.M):
 name,body=m.groups();check(name not in tables,'duplicate table '+name)
 columns={};keys=[]
 for line in body.splitlines():
  if line.startswith('  CONSTRAINT '):
   km=re.search(r'(?:PRIMARY KEY|UNIQUE) \(([^)]+)\)',line)
   if km:keys.append(tuple(km[1].split(',')))
   continue
  c=re.match(r'  (\w+) (.*?)(?:,)?$',line)
  check(bool(c),'unparsed column '+line)
  spec=c[2].rstrip(',');columns[c[1]]={'nullable':' NOT NULL' not in spec,'type':re.split(r' NOT NULL| DEFAULT',spec)[0],'default':spec.split(' DEFAULT ',1)[1] if ' DEFAULT ' in spec else None}
 tables[name]={'columns':columns,'keys':keys,'constraintCount':sum(line.startswith('  CONSTRAINT ') for line in body.splitlines())}
check(len(tables)==len(TRACE['tables'])==73,'table count')
comments={}
for m in re.finditer(r"COMMENT ON (TABLE|COLUMN) app\.([\w.]+) IS '((?:''|[^'])*)';",SQL):
 key=(m[1],m[2]);check(key not in comments,'duplicate comment '+str(key));comments[key]=m[3]
 check(bool(re.search('[가-힣]',m[3])),'missing Korean comment '+str(key))
 check('\n' not in m[3] and '\r' not in m[3],'multiline comment '+str(key))
columns=0;source_typed_columns=0
for row in TRACE['tables']:
 actual=tables[row['name']];check(('TABLE',row['name']) in comments,'table comment')
 check(actual['constraintCount']==row['constraintCount'],row['id']+' constraint coverage')
 check(set(actual['columns'])=={c['name'] for c in row['columns']},row['id']+' columns')
 for column in row['columns']:
  c=actual['columns'][column['name']];columns+=1
  check(c=={k:column[k] for k in ['nullable','type','default']},row['id']+'.'+column['name']+' type/null/default')
  check(('COLUMN',row['name']+'.'+column['name']) in comments,'column comment '+row['name']+'.'+column['name'])
 # Independent source-table column extraction prevents metadata-only coverage claims.
 if row['id']!='DB-SYS-01':
  src=(ROOT/row['source']).read_text();m=re.search(r'^#{2,3} '+row['id']+r'\b.*$',src,re.M);check(bool(m),row['id']+' source')
  end=re.search(r'^#{2,3} ',src[m.end():],re.M);block=src[m.end():m.end()+end.start()] if end else src[m.end():]
  source_cols=[]
  for line in block.splitlines():
   cells=[v.strip().strip('`') for v in re.split(r'(?<!\\)\|',line)[1:-1]]
   if len(cells)<5 or cells[2] not in ['N','Y','—']:continue
   name=cells[0]
   if name=='C':source_cols+=['created_at','updated_at']
   elif name=='W':source_cols+=['attempts','next_attempt_at','lease_token','lease_until','last_error_code']
   elif re.fullmatch('[a-z][a-z0-9_, ]*',name):source_cols += [v.strip() for v in name.split(',')]
   if name not in ['C','W'] and re.fullmatch('[a-z][a-z0-9_, ]*',name):
    source_type={'H':'bytea','V':'bigint','T':'timestamptz(3)'}.get(cells[1],cells[1])
    for source_name in [v.strip() for v in name.split(',')]:
     c=actual['columns'][source_name]
     check(c['type'].removesuffix(' COLLATE "C"')==source_type,row['id']+'.'+source_name+' independent source type')
     if cells[2] in ['N','Y']:check(c['nullable']==(cells[2]=='Y'),row['id']+'.'+source_name+' independent source NULL')
     source_typed_columns+=1
  check(set(source_cols)==set(actual['columns']),row['id']+' source column coverage')
fks=[];actual_fk_contracts=set()
for m in re.finditer(r'ALTER TABLE app\.(\w+) ADD CONSTRAINT (\w+) FOREIGN KEY \(([^)]+)\) REFERENCES ([\w.]+) \(([^)]+)\) ON UPDATE NO ACTION ON DELETE (RESTRICT|NO ACTION|CASCADE)([^;]*);',SQL):
 table,name,local,target,remote,delete,tail=m.groups();check(len(name.encode())<=63,'truncated constraint identifier')
 local=tuple(local.split(','));remote=tuple(remote.split(','));check(len(local)==len(remote),'FK arity')
 check(all(c in tables[table]['columns'] for c in local),'FK source')
 if target!='auth.users':
  tn=target.removeprefix('app.');check(tn in tables,'missing FK target')
  check(remote in tables[tn]['keys'],'FK references nonunique key '+target+str(remote))
  for a,b in zip(local,remote):check(tables[table]['columns'][a]['type']==tables[tn]['columns'][b]['type'],'FK type mismatch')
 else:check(table=='app_user' and remote==('id',),'unexpected managed FK')
 fks.append(name)
 actual_fk_contracts.add((table,local,target,remote,delete,'DEFERRABLE INITIALLY DEFERRED' in tail))
check(len(fks)==sum(len(t['foreignKeys']) for t in TRACE['tables']),'FK completeness')
expected_fk_contracts={(t['name'],tuple(f['columns'].split(',')),f['target'] if '.' in f['target'] else 'app.'+f['target'],tuple(f['target_columns'].split(',')),f['delete'],f['deferred']) for t in TRACE['tables'] for f in t['foreignKeys']}
check(actual_fk_contracts==expected_fk_contracts,'FK ownership/delete/deferred contract mismatch')
check(not re.search(r'(?:CREATE|ALTER|DROP)\s+(?:TABLE|SCHEMA|VIEW|FUNCTION)\s+(?:auth|storage|realtime)\b',SQL,re.I),'managed schema mutation')
check('auth.sessions' not in SQL,'session FK ownership')
check('CREATE VIEW' not in SQL,'query projection forced into view')
check('CREATE TABLE app.external_connection' not in SQL,'excluded Facebook storage')
check('CREATE TABLE app.connection_operation' not in SQL,'excluded Facebook operation')
check('DEFERRABLE INITIALLY DEFERRED' in SQL,'deferred constraints missing')
index_names=re.findall(r'CREATE (?:UNIQUE )?INDEX (\w+)',SQL)
check(len(index_names)==len(set(index_names)),'duplicate index names')
check(all(len(n.encode())<=63 for n in index_names),'truncated index name')
index_definitions=re.findall(r'CREATE (?:UNIQUE )?INDEX \w+ ON app\.(\w+) ([^;]+);',SQL)
check(len(index_definitions)==len(index_names),'unparsed index')
check(len(index_definitions)==len(set(index_definitions)),'redundant equivalent indexes')
for row in TRACE['tables']:
 check(sum(name==row['name'] for name,definition in index_definitions)==row['indexCount'],row['id']+' index coverage')
negative_controls=0
if '--sql-override' not in sys.argv:
 comment=r"COMMENT ON COLUMN app\.profile\.name IS '(?:''|[^'])*';"
 variants=[re.sub(comment,'',SQL)]
 for invalid in ['English only','','한글\n여러 줄']:
  variants.append(re.sub(comment,lambda m:"COMMENT ON COLUMN app.profile.name IS '"+invalid+"';",SQL))
 variants += [SQL.replace('REFERENCES app.app_user (id)','REFERENCES app.profile (version)',1),SQL+"\nSELECT 'unterminated"]
 variants += [SQL+"\nCREATE INDEX review_duplicate_discussion ON app.discussion (story_id) WHERE story_id IS NOT NULL;",re.sub(r',\n  CONSTRAINT db_not_01_3 CHECK [^\n]+\n', '\n', SQL)]
 with tempfile.TemporaryDirectory(prefix='kostolany-ddl-negative-') as directory:
  for i,variant in enumerate(variants):
   file=Path(directory)/f'negative-{i}.sql';file.write_text(variant)
   proc=subprocess.run([sys.executable,str(Path(__file__).resolve()),'--sql-override',str(file)],capture_output=True,text=True)
   check(proc.returncode!=0,'negative control unexpectedly passed');negative_controls+=1
  # Mutating both the manifest and DDL must still fail against the separately authored source table.
  for label,old,new,field,value in [('type','bio varchar(160) NOT NULL','bio varchar(161) NOT NULL','type','varchar(161)'),('null','bio varchar(160) NOT NULL','bio varchar(160)','nullable',True)]:
   manifest=json.loads(json.dumps(TRACE));table=next(t for t in manifest['tables'] if t['name']=='profile');column=next(c for c in table['columns'] if c['name']=='bio');column[field]=value
   manifest_file=Path(directory)/('manifest-'+label+'.json');manifest_file.write_text(json.dumps(manifest))
   file=Path(directory)/('source-negative-'+label+'.sql');check(old in SQL,'source negative fixture');file.write_text(SQL.replace(old,new,1))
   proc=subprocess.run([sys.executable,str(Path(__file__).resolve()),'--sql-override',str(file),'--trace-override',str(manifest_file)],capture_output=True,text=True)
   check(proc.returncode!=0 and 'independent source' in proc.stderr,'independent source negative unexpectedly passed');negative_controls+=1
result={'date':'2026-12-05','result':'passed','tables':len(tables),'columns':columns,'tableComments':sum(k[0]=='TABLE' for k in comments),'columnComments':sum(k[0]=='COLUMN' for k in comments),'foreignKeys':len(fks),'indexes':len(index_names),'constraints':sum(t['constraintCount'] for t in TRACE['tables']),'lexicalStatements':statements,'assertions':count,'negativeControls':negative_controls,'scope':'lexical/coverage/key-reference/type/comment checks only; PostgreSQL grammar parser, apply, constraints and EXPLAIN NOT RUN','sha256':{p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in FILES}}
result['independentSourceTypedColumns']=source_typed_columns
(HERE/'ddl-static-result.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
print(json.dumps(result,ensure_ascii=False,indent=2))
