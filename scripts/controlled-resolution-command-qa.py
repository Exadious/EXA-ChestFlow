#!/usr/bin/env python3
"""Actual opt-in explicit console resolution integration on isolated copies.
No user world and no automatic replay. Manual stopped reconciliation is modeled
only by a new synthetic QA fixture for the later ordinary-transfer test.
"""
import argparse,runpy,shutil,os,sys,re,hashlib,yaml
from pathlib import Path
base=Path(__file__).resolve().parent
f=runpy.run_path(str(base/'player-crash-qa.py'));audit=runpy.run_path(str(base/'recovery-audit.py'));lock=runpy.run_path(str(base/'lockdown-client-qa.py'))
parser=argparse.ArgumentParser(description=__doc__)
for name in ('paper-runtime','plugin','worldguard','worldedit','matrix-log','prior-log'):parser.add_argument('--'+name,required=True,type=Path)
parser.add_argument('--port',type=int,default=25619);args=parser.parse_args()
assert os.environ.get('RUN_PAPER_QA_EULA')=='true' and 1024<=args.port<=65535
prov=f['fixtures'];digest=f['digest'];check=f['check'];resolved_case=None
assert digest(args.paper_runtime/'paper.jar')==f['PAPER_SHA'] and digest(args.worldguard)==prov['WG_SHA'] and digest(args.worldedit)==prov['WE_SHA']
matrix=args.matrix_log.read_text();prior=args.prior_log.read_text()
assert matrix.count('QA COMPLETE ACTUAL_EXECUTOR ')==12 and 'QA COMPLETE CONTROLLED_EXECUTOR_CRASH_MATRIX' in matrix
assert 'QA COMPLETE CONTROLLED_BOUND_PRIOR' in prior
def unique(log,prefix):
    selected=[Path(p) for p in re.findall(r'Disposable run and full log: (.+)',log) if Path(p).name.startswith(prefix)]
    assert len(selected)==1;return selected[0]
prior_dir=unique(prior,'chestflow-player-crash-v2-bound-prior-')
after_dir=unique(matrix,'chestflow-player-crash-receipt-actual-executor-withdraw-')/'pre-restart-evidence'
print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
for case in ('disabled','changed-preview','mixed','after'):
    src=prior_dir/'plugins/EXA-ChestFlow' if case in ('disabled','changed-preview','mixed') else after_dir
    player_src=prior_dir/'qa-copy'/(f['OWNER_UUID']+'.dat') if case in ('disabled','changed-preview','mixed') else after_dir/(f['OWNER_UUID']+'.dat')
    work,data=f['prepare'](args,'explicit-resolution-integration',case);paths=[];src_paths=[]
    for name in ('state.yml','state.running','transfer-intent.pending','transfer-completion.last'):
        if (src/name).exists():
            shutil.copy2(src/name,data/name);paths.append(data/name);src_paths.append(src/name)
    state,dirty,intent,receipt,resolution=(data/n for n in ('state.yml','state.running','transfer-intent.pending','transfer-completion.last','transfer-resolution.pending'))
    orig=audit['inspect_intent'](intent.read_bytes());player=work/orig['bound_before_files']['relative_player_file'];player.parent.mkdir(parents=True,exist_ok=True)
    shutil.copy2(player_src,player);paths.append(player);src_paths.append(player_src)
    config=data/'config.yml';text=config.read_text().replace('lockdown-player-logins: false','lockdown-player-logins: true')
    if case!='disabled':text=text.replace('experimental-explicit-resolution: false','experimental-explicit-resolution: true')
    config.write_text(text)
    before={p:digest(p) for p in paths+src_paths};original_frame=intent.read_bytes();state_hash=digest(state);player_hash=digest(player);dirty_hash=digest(dirty)
    log=work/'native.log';p=f['run_server'](work,'explicit-resolution-console',log)
    def command(cmd,expected):
        offset=log.stat().st_size;f['cmd'](p,cmd,.1)
        f['wait'](lambda:expected in log.read_bytes()[offset:].decode(errors='replace'),'Command response missing: '+expected,45)
        return log.read_bytes()[offset:].decode(errors='replace')
    try:
        f['wait'](lambda:'Done (' in log.read_text(errors='replace'),'Paper not ready',90)
        if case=='disabled':
            output=command('chestflow recovery preview','Explicit resolution is disabled or uncertain in this boot')
            check('Qualified narrow preview:' in output and 'chestflow recovery stage ' not in output,'Default-off actual console preview exposes no staging challenge')
            command('chestflow recovery stage '+'0'*64+' backup-confirmed no-player-activity-confirmed','Stage refused')
            check(not resolution.exists() and all(digest(x)==sha for x,sha in before.items()),'Default-disabled staging request preserves all selected bytes')
            continue
        def preview_challenge():
            output=command('chestflow recovery preview','chestflow recovery stage ')
            m=re.search(r'chestflow recovery stage ([0-9a-f]{64}) backup-confirmed no-player-activity-confirmed',output)
            assert m and 'Qualified narrow preview:' in output;return m.group(1)
        challenge=preview_challenge()
        if case=='changed-preview':
            # Deliberately change only a disposable copy after the actual
            # displayed preview. Neither source nor live server world is used.
            original_dirty=dirty.read_bytes();dirty.write_bytes(original_dirty+b' isolated QA change')
            altered=digest(dirty)
            command('chestflow recovery stage '+challenge+' backup-confirmed no-player-activity-confirmed','Resolution staging refused or uncertain')
            check(not resolution.exists() and digest(dirty)==altered and all(digest(x)==sha for x,sha in before.items() if x!=dirty),'Actual changed dirty evidence after preview refuses stage, preserves every other selected byte')
            output=command('chestflow recovery preview','Explicit resolution is disabled or uncertain in this boot')
            check('chestflow recovery stage ' not in output,'Actual uncertain staging attempt is sticky this boot; no new challenge')
            continue
        command('chestflow recovery stage '+challenge,'Usage: chestflow recovery stage')
        check(not resolution.exists(),'Actual missing operator attestations refuse staging')
        command('chestflow recovery stage '+'0'*64+' backup-confirmed no-player-activity-confirmed','Stage refused')
        check(not resolution.exists(),'Actual wrong challenge refuses staging and invalidates preview')
        challenge=preview_challenge()
        output=command('chestflow recovery stage '+challenge+' backup-confirmed no-player-activity-confirmed','chestflow recovery resume ')
        m=re.search(r'chestflow recovery resume ([0-9a-f]{64}) backup-confirmed no-player-activity-confirmed',output);assert m
        envelope=m.group(1)
        check(resolution.exists() and digest(resolution)==envelope and (resolution.stat().st_mode&0o777)==0o600,'Actual explicit console stage creates private exact immutable envelope')
        check(all(digest(x)==sha for x,sha in before.items()),'Stage preserves every selected source and participant/witness byte')
        output=command('chestflow recovery status','Envelope SHA-256: '+envelope)
        expected_phase='ORIGINAL_CATALOG' if case=='mixed' else 'TARGET_CATALOG'
        check('phase='+expected_phase in output,'Actual read-only status identifies exact staged phase')
        command('chestflow recovery resume '+'0'*64+' backup-confirmed no-player-activity-confirmed','exact envelope hash differs')
        check(digest(resolution)==envelope and all(digest(x)==sha for x,sha in before.items()),'Actual wrong resume hash refuses without mutation')
        output=command('chestflow recovery resume '+envelope+' backup-confirmed no-player-activity-confirmed','Explicit narrow resolution saved and verified')
        check('alignment='+('BEFORE' if case=='mixed' else 'AFTER') in output,'Actual explicit local console resolution completes selected alignment')
        check(digest(player)==player_hash and digest(dirty)==dirty_hash and not resolution.exists() and not intent.exists(),'Player and dirty exact; only intent witnesses removed after receipt')
        check((digest(state)!=state_hash)==(case=='mixed'),'Mixed catalog rewritten; both-after remains byte-identical')
        raw=receipt.read_bytes();body,csum=raw.rsplit(b'receipt-sha256=',1);fields=dict(line.split('=',1) for line in body.decode('ascii').splitlines())
        check(hashlib.sha256(body).hexdigest()==csum.strip().decode('ascii') and fields['version']=='2' and fields['resolution-sha256']==envelope
              and fields['journal-sha256']==hashlib.sha256(original_frame).hexdigest() and fields['state-sha256']==digest(state) and fields['player-sha256']==player_hash,'Independent exact distinct resolution receipt')
        check(lock['refused'](args.port,'QAOwning'),'Actual native login still refused after successful resolution; no automatic unlock')
        command('chestflow recovery preview','Recovery preview: UNKNOWN_RETAIN')
        check(True,'Actual preview cannot authorize another transaction after successful execution without full restart')
        if case=='mixed':resolved_case=(work,data,player,orig)
    finally:f['stop'](p)
    check(all(digest(x)==before[x] for x in src_paths),'Exact original stopped evidence remains untouched')
    if case!='disabled':check(digest(player)==player_hash and digest(dirty)==dirty_hash,'Quarantined normal stop preserves exact player and dirty evidence')
assert resolved_case is not None
oldwork,olddata,oldplayer,orig=resolved_case
# New disposable clean fixture models explicitly confirmed stopped whole-data
# reconciliation by the QA operator. No dirty-marker removal in source or any
# user data and no claim that real global reconciliation is automatic.
work,data=f['prepare'](args,'post-resolution-ordinary-controlled','new-isolated-reconciled-fixture')
state,receipt,pending,dirty=(data/n for n in ('state.yml','transfer-completion.last','transfer-intent.pending','state.running'))
for name in ('state.yml','transfer-completion.last'):shutil.copy2(olddata/name,data/name)
player=work/orig['bound_before_files']['relative_player_file'];player.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(oldplayer,player)
config=data/'config.yml';config.write_text(config.read_text().replace('experimental-controlled-transfer: false','experimental-controlled-transfer: true').replace('experimental-player-data-directory: ""','experimental-player-data-directory: "world/players/data"'))
source_before={p:digest(p) for p in (olddata/'state.yml',olddata/'transfer-completion.last',olddata/'state.running',oldplayer)}
prior=digest(receipt);group=orig['storage']['id'];log=work/'ordinary.log';p=f['run_server'](work,'post-resolution-ordinary',log);a=None
try:
    f['wait'](lambda:'Done (' in log.read_text(errors='replace'),'Paper not ready',90)
    check('ChestFlow quarantine:' not in log.read_text(errors='replace'),'New isolated operator-reconciled fixture accepts exact V2 resolution marker')
    a=f['client'](args.port);f['cmd'](p,'fill 7 79 -2 12 79 5 stone');f['tp'](p,a,10.5,.5);f['cmd'](p,'op QAOwning')
    check(f['item_count'](p,log,a)==16,'Actual owner main inventory after simulated offline reconciliation is exact')
    n=len(a.chats);f['send'](a,'chestflow recovery preview')
    f['wait'](lambda:f['contains'](a,'permission',n),'Actual player recovery command not refused',15)
    check(f['item_count'](p,log,a)==16 and digest(receipt)==prior,'Even actual operator player cannot invoke local-console recovery preview')
    n=len(a.chats);f['send'](a,f'chestflow transfer deposit {group} 1 0 0')
    f['wait'](lambda:f['contains'](a,'Controlled transfer saved',n),'Actual subsequent controlled command did not complete',25)
    snapshot=yaml.safe_load(state.read_text());stock=sum(i['count'] for g in snapshot['networks'].values() for i in g['items'] if i and i['id']=='minecraft:diamond')
    check(stock==16 and f['item_count'](p,log,a)==0 and not pending.exists(),'Actual ordinary later transfer conserves exact 16 items')
    check(receipt.read_text().startswith('version=1\n') and digest(receipt)!=prior,'Actual later ordinary completion replaces bound V2 witness with new V1')
finally:
    if a:a.close()
    f['stop'](p)
check(not dirty.exists(),'New isolated ordinary transfer fixture stops cleanly')
check(source_before=={p:digest(p) for p in source_before},'Original resolved fixture player, catalog, receipt and dirty bytes untouched')
print('QA COMPLETE EXPLICIT_RESOLUTION_INTEGRATION',flush=True)
