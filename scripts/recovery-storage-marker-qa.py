#!/usr/bin/env python3
"""Isolated QA for storage-side marker schema, downgrade refusal and pending gate."""
import argparse
import json
import os
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
import time
import uuid
import yaml

f=runpy.run_path(str(Path(__file__).with_name('player-crash-qa.py')))
pairs=runpy.run_path(str(Path(__file__).with_name('double-client-qa.py')))
check,wait,cmd,send,contains,tp,digest,open_count,prepare,run_server,stop,client,open_vault,report,item_count=(f[n] for n in ('check','wait','cmd','send','contains','tp','digest','open_count','prepare','run_server','stop','client','open_vault','report','item_count'))
query=pairs['query']

def read_storage(path,marker):
    d=yaml.safe_load(path.read_text())
    groups=list(d['networks'].values())
    if d['format']!=2 or d['last-recovery-transaction']!=marker or len(groups)!=1:
        raise AssertionError('Unexpected storage transaction snapshot')
    return sum(i['count'] for i in groups[0]['items'] if i and i['id']=='minecraft:diamond')

def ready(log):
    wait(lambda:'QA READY PLAYER_MARKER' in log.read_text(errors='replace'),'storage marker harness not ready',90)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','old-plugin','worldguard','worldedit'):
        parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25608)
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    prov=f['fixtures']
    if digest(args.paper_runtime/'paper.jar')!=f['PAPER_SHA'] or digest(args.worldguard)!=prov['WG_SHA'] or digest(args.worldedit)!=prov['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    if digest(args.old_plugin)!='eefa9e20cf9e9214adfa5b73a9e830d2a9e370d9799783b68d5c67eb297888a8':parser.error('Expected exact prior Alpha.30')
    if yaml.__version__!='6.0.5':parser.error('Use scripts/requirements-recovery-audit.txt')
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    print('Exact QA JAR SHA-256:',digest(args.qa_jar),flush=True)
    work,data=prepare(args,'storage-schema','marker')
    shutil.copy2(args.qa_jar,work/'plugins')
    state=data/'state.yml';dirty=data/'state.running';pending=data/'transfer-intent.pending'
    marker=str(uuid.uuid4())
    log=work/'before.log';p=run_server(work,'player-marker-probe',log);a=None
    try:
        ready(log);a=client(args.port)
        cmd(p,'fill 7 79 -2 12 79 5 stone');cmd(p,'setblock 10 80 2 barrel');tp(p,a,10.5,.5)
        base=len(a.chats);send(a,'cl add CrashVault');check(contains(a,'Right-click',base),'Native owner receives guarded registration')
        a.right_click(10,80,2);time.sleep(.6)
        cmd(p,'give QAOwning minecraft:diamond 16');open_vault(a);a.shift_click(81);time.sleep(.5);a.close_screen()
        check(item_count(p,log,a)==0,'Actual owner deposits exactly 16 diamonds')
        send(a,'cl public CrashVault false')
        check(yaml.safe_load(state.read_text())['format']==1,'Normal snapshot without a transaction remains format 1')
        query(p,log,'qa-storage-marker '+marker,'QA STORAGE MARKER '+marker)
        check(read_storage(state,marker)==16,'Format 2 durably binds exact storage-side marker and stock in same snapshot')
    finally:
        if a:a.close()
        stop(p)
    check(not dirty.exists() and read_storage(state,marker)==16,'Clean shutdown preserves exact format 2 marker and contents')
    log=work/'healthy.log';p=run_server(work,'player-marker-probe',log);a=None
    try:
        ready(log);a=client(args.port)
        open_vault(a);a.shift_click(0);time.sleep(.5);a.close_screen()
        check(item_count(p,log,a)==16,'Healthy format 2 restart allows actual authorized extraction')
        # Vanilla reverse insertion on withdrawal placed the stack in hotbar slot 8 (raw 89).
        open_vault(a);a.shift_click(89);time.sleep(.5);a.close_screen();send(a,'cl public CrashVault false')
        check(item_count(p,log,a)==0 and read_storage(state,marker)==16,'Normal later checkpoint preserves marker through real player transfer')
    finally:
        if a:a.close()
        stop(p)
    check(not dirty.exists(),'Second normal stop is confirmed clean')
    pending.write_bytes(b'isolated torn intent fixture')
    before=(digest(state),digest(pending))
    log=work/'pending.log';p=run_server(work,'player-marker-restart',log);a=None
    try:
        ready(log)
        check('pending or unreadable transfer intent' in log.read_text(errors='replace') and dirty.exists(),
              'Pending evidence forces quarantine even after a confirmed clean prior stop')
        a=client(args.port)
        text=report(p,log,'chestflow recovery list')
        check('Pending intent envelope: unreadable, unsupported or corrupt' in log.read_text(errors='replace'),'Torn intent reported as undecodable, never replayed')
        check(marker in text and 'items=16' in text,'Read-only console identifies storage marker and exact durable stock')
        base=len(a.chats);opens=open_count(a);send(a,'cl open CrashVault')
        check(open_count(a)==opens and contains(a,'quarantined',base),'Pending evidence blocks native remote access')
        tp(p,a,10.5,.5);a.right_click(10,80,2);time.sleep(.5)
        check(open_count(a)==opens,'Pending evidence blocks actual physical access')
        dirty_sha=digest(dirty)
        check((digest(state),digest(pending))==before,'Pending and storage evidence unchanged during quarantine')
    finally:
        if a:a.close()
        stop(p)
    check((digest(state),digest(pending))==before and digest(dirty)==dirty_sha,'Quarantined stop preserves all three files')
    oldwork,olddata=prepare(args,'storage-schema','old-reader')
    # Fresh fixture only; install exactly the previous published JAR in the new isolated directory.
    (oldwork/'plugins'/args.plugin.name).unlink()
    shutil.copy2(args.old_plugin,oldwork/'plugins')
    oldstate=olddata/'state.yml';shutil.copy2(state,oldstate);oldsha=digest(oldstate)
    log=oldwork/'downgrade.log';p=run_server(oldwork,'player-marker-old-reader',log)
    try:
        wait(lambda:'Done (' in log.read_text(errors='replace'),'old test server not ready',90)
        check('Unknown state format' in log.read_text(errors='replace') and digest(oldstate)==oldsha,
              'Exact prior release refuses format 2 rather than silently dropping marker')
    finally:stop(p)
    check(digest(oldstate)==oldsha,'Old reader normal stop leaves unsupported snapshot bytes unchanged')
    validwork,validdata=prepare(args,'storage-schema','valid-intent')
    shutil.copy2(args.qa_jar,validwork/'plugins')
    validstate=validdata/'state.yml';validdirty=validdata/'state.running';validpending=validdata/'transfer-intent.pending'
    shutil.copy2(state,validstate)
    shutil.copy2(data/'transfer-completion.last',validdata/'transfer-completion.last')
    tx=str(uuid.uuid4())
    log=validwork/'valid-create.log';p=run_server(validwork,'player-marker-probe',log);a=None
    try:
        ready(log);a=client(args.port)
        query(p,log,'qa-intent-create '+tx,'QA INTENT CREATED '+tx)
        check(validpending.is_file() and (validpending.stat().st_mode & 0o777)==0o600,'Production journal writes actual Paper bytes exclusively with owner-only permissions')
        check(item_count(p,log,a)==0 and read_storage(validstate,marker)==16,'Journal before mutation leaves exact player and storage stock unchanged')
        exact=(digest(validstate),digest(validpending),digest(validdirty))
        report(p,log,'chestflow recovery list')
        t=log.read_text(errors='replace')
        check('Pending intent envelope: valid checksum and structure; transaction='+tx in t and 'direction=WITHDRAW' in t and 'Participant consistency NOT verified' in t,'Console identifies valid envelope without claiming participant consistency')
    finally:
        if a:a.close()
        stop(p)
    check((digest(validstate),digest(validpending),digest(validdirty))==exact,'Valid intent survives quarantined stop without any evidence rewrite')
    log=validwork/'valid-restart.log';p=run_server(validwork,'player-marker-restart',log);a=None
    try:
        ready(log);a=client(args.port);report(p,log,'chestflow recovery list')
        check('Pending intent envelope: valid checksum and structure; transaction='+tx in log.read_text(errors='replace'),'Valid pending intent stays readable across actual Paper restart')
        base=len(a.chats);opens=open_count(a);send(a,'cl open CrashVault')
        check(open_count(a)==opens and contains(a,'quarantined',base) and item_count(p,log,a)==0,'Valid intent never replays automatically after restart')
    finally:
        if a:a.close()
        stop(p)
    check((digest(validstate),digest(validpending),digest(validdirty))==exact,'Restart and stop preserve valid evidence byte for byte')
    player_path=validwork/'world/players/data'/ (f['OWNER_UUID']+'.dat')
    group=next(iter(yaml.safe_load(validstate.read_text())['networks']))
    selected=(validstate,validpending,validdirty,player_path)
    exact_audit={path:digest(path) for path in selected}
    audited=json.loads(subprocess.run([sys.executable,str(Path(__file__).with_name('recovery-audit.py')),
        '--stopped-copy','--state',str(validstate),'--intent',str(validpending),'--group',group,
        '--player',str(player_path),'--material','minecraft:diamond','--expected-total','16'],
        check=True,capture_output=True,text=True).stdout)
    check(audited['pending_intent']['transaction_id']==tx and audited['pending_intent']['storage']['id']==group
          and audited['pending_intent']['direction']=='withdraw' and 'NOT verified' in audited['pending_intent']['assessment']
          and audited['current']['selected_total']==16,'Independent offline audit validates actual Java envelope without classifying participants')
    check(exact_audit=={path:digest(path) for path in selected},'Independent audit leaves all selected evidence files byte-identical')
    print('QA COMPLETE RECOVERY_STORAGE_MARKER',flush=True)

if __name__=='__main__':main()
