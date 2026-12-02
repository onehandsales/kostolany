#!/usr/bin/env python3
"""검증한 세션 사본을 비어 있는 별도 CODEX_HOME에 복원한다."""
import argparse
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import shlex
import shutil
import sqlite3
import subprocess
import sys

BUNDLE = Path(__file__).resolve().parent


def fail(message):
    raise RuntimeError(message)


def sha256(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def checked_child(parent, relative):
    posix = PurePosixPath(relative)
    if posix.is_absolute() or '..' in posix.parts or '\\' in relative:
        fail('Unsafe backup path: '+relative)
    result = parent.joinpath(*posix.parts)
    if not result.resolve().is_relative_to(parent.resolve()):
        fail('Backup path escapes its directory: '+relative)
    return result


def verify():
    expected = {}
    for line in (BUNDLE/'SHA256SUMS').read_text(encoding='utf-8').splitlines():
        value, separator, relative = line.partition('  ')
        if not separator or len(value) != 64 or relative in expected:
            fail('Invalid checksum record')
        path = checked_child(BUNDLE,relative)
        if path.is_symlink() or not path.is_file() or sha256(path) != value:
            fail('Checksum mismatch: '+relative)
        expected[relative] = value
    actual = {p.relative_to(BUNDLE).as_posix() for p in BUNDLE.rglob('*') if p.is_file() and p.name != 'SHA256SUMS'}
    if actual != set(expected):
        fail('Unlisted or missing files in backup')
    forbidden = {'auth.json','config.toml','.env','cap_sid','installation_id'}
    if any(PurePosixPath(name).name in forbidden for name in actual):
        fail('A credential/configuration file is present')
    manifest = json.loads((BUNDLE/'manifest.json').read_text(encoding='utf-8'))
    if manifest['format'] != 'kostolany-codex-session-transfer-v1':
        fail('Unsupported backup format')
    ids = set(manifest['related_thread_ids'])
    for item in manifest['rollouts']:
        path = checked_child(BUNDLE/'payload',item['relative_path'])
        if sha256(path) != item['backup_sha256'] or path.stat().st_size != item['source_snapshot_bytes']:
            fail('Rollout mismatch')
        count = 0
        with path.open(encoding='utf-8') as stream:
            for line in stream:
                record = json.loads(line)
                if count == 0 and record.get('payload',{}).get('id') != item['thread_id']:
                    fail('Session metadata mismatch')
                count += 1
        if count != item['records']:
            fail('Rollout record count mismatch')
    for name in manifest['database_files']:
        path = checked_child(BUNDLE/'payload',name)
        con = sqlite3.connect(path.as_uri()+'?mode=ro',uri=True)
        try:
            if con.execute('PRAGMA integrity_check').fetchone()[0] != 'ok' or con.execute('PRAGMA foreign_key_check').fetchall():
                fail('Database integrity error: '+name)
            allowed = manifest['database_row_counts'][name]
            for (table,) in con.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'"):
                count = con.execute('SELECT COUNT(*) FROM "'+table+'"').fetchone()[0]
                if table == '_sqlx_migrations':
                    continue
                if count != allowed.get(table,0):
                    fail('Unexpected database rows: '+name+'/'+table)
                if not count:
                    continue
                cols = {r[1] for r in con.execute('PRAGMA table_info("'+table+'")')}
                for key in ('thread_id','session_id','parent_thread_id','child_thread_id'):
                    if key in cols:
                        found = {r[0] for r in con.execute('SELECT DISTINCT "'+key+'" FROM "'+table+'"')}
                        if not found.issubset(ids):
                            fail('Unrelated session rows: '+table)
            if name == 'state_5.sqlite':
                if {r[0] for r in con.execute('SELECT id FROM threads')} != ids:
                    fail('State thread IDs do not match the manifest')
            if name == 'thread_history_1.sqlite':
                for tid,offset,ordinal in con.execute('SELECT thread_id,next_rollout_byte_offset,next_rollout_ordinal FROM thread_history_projection_state'):
                    rollout = next(x for x in manifest['rollouts'] if x['thread_id']==tid)
                    if offset > rollout['source_snapshot_bytes'] or ordinal > rollout['records']:
                        fail('History projection extends beyond the rollout')
        finally:
            con.close()
    for name in ('history.jsonl','session_index.jsonl'):
        records = [json.loads(line) for line in (BUNDLE/'payload'/name).read_text(encoding='utf-8').splitlines()]
        if len(records) != manifest['index_record_counts'][name]:
            fail('Index count mismatch')
        if any(not any(row.get(k) in ids for k in ('id','thread_id','session_id')) for row in records):
            fail('Unrelated index records')
    return manifest,len(expected)


def remap_policy(value, old, new):
    if isinstance(value,str):
        if value.lower()==old.lower():
            return new
        if value.lower().startswith(old.lower()+'\\'):
            return str(Path(new).joinpath(*value[len(old)+1:].split('\\')))
        return value
    if isinstance(value,list):
        return [remap_policy(v,old,new) for v in value]
    if isinstance(value,dict):
        return {k:remap_policy(v,old,new) for k,v in value.items()}
    return value


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--verify-only',action='store_true',help='파일/DB 검증만 수행하고 아무것도 복원하지 않는다.')
    parser.add_argument('--project',type=Path,help='맥북에 준비한 프로젝트 경로')
    parser.add_argument('--codex-home',type=Path,help='비어 있는 별도 Codex 저장 위치')
    args=parser.parse_args()
    manifest,files=verify()
    print('Backup verified:',files,'files; session',manifest['session_id'])
    if args.verify_only:
        return
    if args.project is None:
        fail('--project is required')
    project=args.project.expanduser().resolve()
    if not project.is_dir():
        fail('Prepare the project directory first: '+str(project))
    actual_head=subprocess.check_output(['git','-C',str(project),'rev-parse','HEAD'],text=True).strip()
    if actual_head != manifest['project']['commit']:
        fail('Project HEAD must be '+manifest['project']['commit']+'; found '+actual_head)
    changes=subprocess.check_output(['git','-C',str(project),'status','--porcelain','--','.',':!codex_session'],text=True).strip()
    if changes:
        fail('Project has other changes; preserve/reconcile them before restore.')
    target=(args.codex_home or Path.home()/'.codex-transfers'/manifest['session_id']).expanduser().resolve()
    if target==project or target.is_relative_to(project) or target==BUNDLE or target.is_relative_to(BUNDLE):
        fail('CODEX_HOME must be outside the project and backup directories')
    if target.exists() and (not target.is_dir() or any(target.iterdir())):
        fail('Destination is not empty; no existing Codex data was overwritten: '+str(target))
    target.mkdir(parents=True,exist_ok=True)
    for source in (BUNDLE/'payload').rglob('*'):
        relative=source.relative_to(BUNDLE/'payload')
        destination=target/relative
        if source.is_dir():
            destination.mkdir(parents=True,exist_ok=True)
        elif source.is_file():
            destination.parent.mkdir(parents=True,exist_ok=True)
            shutil.copy2(source,destination)
    con=sqlite3.connect(target/'state_5.sqlite')
    try:
        with con:
            for item in manifest['rollouts']:
                row=con.execute('SELECT sandbox_policy FROM threads WHERE id=?',(item['thread_id'],)).fetchone()
                policy=json.loads(row[0])
                policy=remap_policy(policy,manifest['project']['path'],str(project))
                con.execute('UPDATE threads SET rollout_path=?,cwd=?,sandbox_policy=? WHERE id=?',(str(target/item['relative_path']),str(project),json.dumps(policy,separators=(',',':')),item['thread_id']))
        if con.execute('PRAGMA integrity_check').fetchone()[0]!='ok':
            fail('Restored state DB failed integrity check')
    finally:
        con.close()
    for item in manifest['rollouts']:
        if sha256(target/item['relative_path']) != item['backup_sha256']:
            fail('Restore changed historical rollout bytes')
    if os.name!='nt':
        target.chmod(0o700)
        for path in target.rglob('*'):
            path.chmod(0o700 if path.is_dir() else 0o600)
    receipt={'session_id':manifest['session_id'],'project':str(project),'commit':actual_head,'codex_home':str(target),'historical_rollouts_unchanged':True,'live_resume_tested':False}
    (target/'TRANSFER_RECEIPT.json').write_text(json.dumps(receipt,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    prefix='env '+shlex.quote('CODEX_HOME='+str(target))+' codex'
    print('Restored into:',target)
    print('Sign in separately with the same account:')
    print(prefix+' login')
    print('Then resume:')
    print(prefix+' resume '+manifest['session_id']+' -C '+shlex.quote(str(project)))
    print('No Codex session was started by this script.')


if __name__=='__main__':
    try:
        main()
    except Exception as error:
        print('ERROR:',error,file=sys.stderr)
        sys.exit(1)
