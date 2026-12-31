#!/usr/bin/env python3
"""Actual production executor, deterministic QA-only callbacks and SIGKILL of isolated Paper.
No production test hooks and no automatic replay. Six actual durability boundaries per direction.
"""
import argparse,runpy,shutil,os,sys,time,json
from pathlib import Path
import yaml
f=runpy.run_path(str(Path(__file__).with_name('player-crash-qa.py')))
audit=runpy.run_path(str(Path(__file__).with_name('recovery-audit.py')))
wait,cmd,send,contains,tp,digest,prepare,run_server,stop,client,check,item_count,report,open_count=(f[n] for n in ('wait','cmd','send','contains','tp','digest','prepare','run_server','stop','client','check','item_count','report','open_count'))
def completed(p,log,command,prefix):
    cmd(p,command,.1)
    wait(lambda:prefix in log.read_text(errors='replace') or 'QA FAIL' in log.read_text(errors='replace'),'QA missing '+prefix,30)
    text=log.read_text(errors='replace')
    if 'QA FAIL' in text:raise AssertionError(text[text.index('QA FAIL'):][:6000])
    return text
def stock(state):
    snap=yaml.safe_load(state.read_text())
    return sum(i['count'] for n in snap['networks'].values() for i in n['items'] if i and i['id']=='minecraft:diamond')
def scenario(args,direction,barrier):
    work,data=prepare(args,'actual-executor-'+direction,barrier);shutil.copy2(args.qa_jar,work/'plugins')
    state,dirty,pending,receipt=data/'state.yml',data/'state.running',data/'transfer-intent.pending',data/'transfer-completion.last'
    player=work/'world/players/data'/(f['OWNER_UUID']+'.dat')
    log=work/'before.log';p=run_server(work,'controlled-executor-probe',log);a=None
    personal_after=barrier in ('both','receipt','removed');virtual_after=barrier not in ('baseline','intent')
    want_pending=barrier not in ('baseline','removed');want_receipt=barrier in ('receipt','removed')
    expected_p=16 if (direction=='deposit' and not personal_after) or (direction=='withdraw' and personal_after) else 0
    expected_s=16 if (direction=='withdraw' and not virtual_after) or (direction=='deposit' and virtual_after) else 0
    try:
        wait(lambda:'QA READY PLAYER_MARKER' in log.read_text(errors='replace') and 'Done (' in log.read_text(errors='replace'),'QA harness not ready',90)
        a=client(args.port);cmd(p,'fill 7 79 -2 12 79 5 stone');cmd(p,'setblock 10 80 2 barrel');tp(p,a,10.5,.5)
        base=len(a.chats);send(a,'cl add CrashVault');check(contains(a,'Right-click',base),'Native owner registration at isolated executable barrier')
        a.right_click(10,80,2);time.sleep(.6)
        prefix='QA EXECUTOR BARRIER '+direction+' '+barrier
        text=completed(p,log,'qa-controlled-execute '+direction+' '+barrier,prefix)
        tx=next(line.split()[-1] for line in text.splitlines() if prefix in line)
        print(prefix+' '+tx,flush=True)
        check(dirty.exists() and pending.exists()==want_pending and receipt.exists()==want_receipt,'Correct dirty, pending and completion witness presence at actual executor barrier')
        selected=(state,dirty,pending,receipt,player)
        exact={path:digest(path) for path in selected if path.exists()}
        p.kill();p.wait(20)
        check(p.returncode!=0 and exact=={path:digest(path) for path in selected if path.exists()},'Real SIGKILL preserves exact selected durable bytes')
    finally:
        if a:a.close()
        if p.poll() is None:stop(p)
    # Preserve the exact stopped pre-login files for subsequent recovery QA.
    evidence_dir=work/'pre-restart-evidence';evidence_dir.mkdir()
    for path,sha in exact.items():
        shutil.copy2(path,evidence_dir/path.name)
        assert digest(evidence_dir/path.name)==sha
    # Independent stopped-copy evidence before any actual restart.
    snap=yaml.safe_load(state.read_text());group=next(iter(snap['networks']))
    nbt=audit['read_nbt'](player.read_bytes());maker=nbt.get('BukkitValues',{}).get('exa-chestflow:transfer-marker')
    check(maker==(tx if personal_after else None) and snap.get('last-recovery-transaction')==(tx if virtual_after else None),'Actual player PDC and catalog marker match expected independent durability boundary')
    audited_args=[sys.executable,str(Path(__file__).with_name('recovery-audit.py')),'--stopped-copy','--state',str(state),'--group',group,'--player',str(player),'--material','minecraft:diamond','--expected-total','16']
    if want_pending:audited_args.extend(['--intent',str(pending)])
    if want_receipt:audited_args.extend(['--receipt',str(receipt)])
    import subprocess
    result=json.loads(subprocess.run(audited_args,check=True,capture_output=True,text=True).stdout)
    check(result['current']['selected_total']==expected_p+expected_s and stock(state)==expected_s,'Independent audit reports actual expected before/partial/after counts; mixed may diverge')
    if want_pending:
        check(result['pending_intent']['transaction_id']==tx and result['pending_intent']['direction']==direction,'Pending journal binds exact transaction and direction')
        bound=result['pending_intent']['bound_before_files']
        check(result['pending_intent']['format']==2 and bound['relative_player_file']=='world/players/data/'+f['OWNER_UUID']+'.dat'
              and bound['prior_receipt_sha256'] is None,'Actual V2 journal binds proved relative path and absent prior receipt')
        if not personal_after:check(bound['before_player_sha256']==digest(player),'Actual durable player BEFORE bytes exactly match V2 journal')
        if not virtual_after:check(bound['before_state_sha256']==digest(state),'Actual entire catalog BEFORE bytes exactly match V2 journal')

    if want_receipt:
        witness=result['completion_receipt']
        check(witness['transaction_id']==tx and witness['storage_marker_matches'] and witness['selected_state_sha256_matches']
              and witness['matching_selected_player_sha256_ids']==[f['OWNER_UUID']]
              and (not want_pending or witness['pending_sha256_matches'] and witness['pending_transaction_matches']),
              'Completion witness binds actual same durable bytes and pending journal when present; not a replay claim')
    log=work/'after.log';p=run_server(work,'controlled-executor-restart',log);a=None
    try:
        wait(lambda:'QA READY PLAYER_MARKER' in log.read_text(errors='replace') and 'Done (' in log.read_text(errors='replace'),'QA restart not ready',90)
        check('ChestFlow quarantine:' in log.read_text(errors='replace'),'Actual dirty restart quarantines every barrier including after pending removal')
        # Local read-only actual classification before the native test player
        # logs in. No recovery mutation or automatic replay.
        if want_pending:
            pe='AFTER' if personal_after else 'BEFORE';se='AFTER' if virtual_after else 'BEFORE'
            assessment='BOTH_BEFORE' if pe==se=='BEFORE' else 'BOTH_AFTER' if pe==se=='AFTER' else 'MIXED_REVIEW'
            evidence='Exact controlled intent '+tx+': player='+pe+' storage='+se+' assessment='+assessment
            selected_now={x:digest(x) for x in (state,dirty,pending,receipt,player) if x.exists()}
            check(evidence in completed(p,log,'chestflow recovery classify',evidence),'Actual local command classifies exact V2 selected participants before player login')
            check(selected_now=={x:digest(x) for x in (state,dirty,pending,receipt,player) if x.exists()},'Exact classification leaves every selected evidence byte unchanged')

        a=client(args.port)
        evidence='QA EXECUTOR STATE '+f'{expected_p} {expected_p} {expected_s} {expected_s} '+(tx if personal_after else 'none')+' '+(tx if virtual_after else 'none')
        text=completed(p,log,'qa-controlled-state',evidence)
        check(evidence in text,'Typed actual reload preserves expected exact metadata-bearing stacks and markers')
        old=len(a.chats);opened=open_count(a);send(a,'cl open CrashVault')
        check(open_count(a)==opened and contains(a,'quarantined',old) and item_count(p,log,a)==expected_p,'Native access refused; no automatic replay')
        tp(p,a,10.5,.5);a.right_click(10,80,2);time.sleep(.5)
        check(open_count(a)==opened,'Physical linked storage remains blocked')
        report(p,log,'chestflow recovery list')
        t=log.read_text(errors='replace')
        if want_receipt:check('Completion witness: valid checksum; transaction='+tx in t,'Local receipt diagnostics explicitly read-only')
    finally:
        if a:a.close()
        stop(p)
    check({x:digest(x) for x in (state,dirty,pending,receipt) if x.exists()}=={x:exact[x] for x in (state,dirty,pending,receipt) if x in exact},'Quarantined normal stop preserves all plugin evidence')
    print('QA COMPLETE ACTUAL_EXECUTOR',direction,barrier,flush=True)
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25613)
    parser.add_argument('--direction',choices=('deposit','withdraw','both'),default='both')
    parser.add_argument('--barrier',choices=('baseline','intent','storage','both','receipt','removed','all'),default='all')
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    prov=f['fixtures']
    if digest(args.paper_runtime/'paper.jar')!=f['PAPER_SHA'] or digest(args.worldguard)!=prov['WG_SHA'] or digest(args.worldedit)!=prov['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True);print('Exact QA JAR SHA-256:',digest(args.qa_jar),flush=True)
    for d in ('deposit','withdraw') if args.direction=='both' else (args.direction,):
        for b in ('baseline','intent','storage','both','receipt','removed') if args.barrier=='all' else (args.barrier,):
            scenario(args,d,b)
    print('QA COMPLETE CONTROLLED_EXECUTOR_CRASH_MATRIX',flush=True)
if __name__=='__main__':main()
