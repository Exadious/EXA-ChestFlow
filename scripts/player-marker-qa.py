#!/usr/bin/env python3
"""Isolated test-only proof of a player's transaction marker and actual inventory save.

No production marker, journal or restoration behavior is added by this probe.
The vanilla and plugin snapshots remain separate. Only disposable test
processes are deliberately killed.
"""
import argparse
import os
from pathlib import Path
import runpy
import shutil
import time
import uuid

fixture=runpy.run_path(str(Path(__file__).with_name('player-crash-qa.py')))
pairs=runpy.run_path(str(Path(__file__).with_name('double-client-qa.py')))
audit=runpy.run_path(str(Path(__file__).with_name('recovery-audit.py')))
check,wait,cmd,send,contains,tp,digest,open_count,prepare,run_server,stop,client,save_vanilla,open_vault=(fixture[n] for n in ('check','wait','cmd','send','contains','tp','digest','open_count','prepare','run_server','stop','client','save_vanilla','open_vault'))
read_nbt=audit['read_nbt']
query=pairs['query']
OWNER=fixture['OWNER_UUID']
KEY='exa-chestflow-qa:transfer-marker'

def full_state(p,log):
    fields=query(p,log,'qa-marker-state','QA MARKER STATE ').split()
    return fields[-7],*map(int,fields[-6:-2]),*fields[-2:]

def state(p,log):
    return full_state(p,log)[:5]

def marker_set(p,log,marker):
    query(p,log,'qa-marker-set '+marker,'QA MARKER SET '+marker)

def locate_marker(value,path=()):
    if isinstance(value,dict):
        for key,child in value.items():
            if key==KEY:
                yield path+(key,),child
            yield from locate_marker(child,path+(key,))
    elif isinstance(value,list):
        for i,child in enumerate(value):
            yield from locate_marker(child,path+(str(i),))

def disk_state(path):
    root=read_nbt(path.read_bytes())
    markers=list(locate_marker(root))
    if len(markers)!=1 or not isinstance(markers[0][1],str):
        raise AssertionError('Expected exactly one test marker in persisted NBT')
    items=[s for s in root['Inventory'] if s['id']=='minecraft:diamond']
    count=sum(s['count'] for s in items)
    if items and (len(items)!=1 or not isinstance(items[0].get('components'),dict)):
        raise AssertionError('Unexpected fixture item structure')
    fields=items[0]['components'] if items else None
    return markers[0][0],markers[0][1],count,fields

def explicit_save(p,log,path):
    line=query(p,log,'qa-marker-save','QA MARKER SAVED ')
    observed=line.split()[-1]
    check(observed==digest(path),'Actual Player.saveData returned, file and directory forced, immediate readback digest exact')
    return observed

def scenario(args,mode,persist):
    suffix='saved' if persist else 'unsaved'
    work,data=prepare(args,mode,'marker-'+suffix)
    shutil.copy2(args.qa_jar,work/'plugins')
    log=work/'before.log';p=run_server(work,'player-marker-probe',log);a=None
    playerdata=work/'world/players/data'/(OWNER+'.dat')
    statefile=data/'state.yml';markerfile=data/'state.running'
    prior=str(uuid.uuid4());after=str(uuid.uuid4());reference=str(uuid.uuid4())
    try:
        wait(lambda:'QA READY PLAYER_MARKER' in log.read_text(errors='replace'),'marker probe not ready',90)
        a=client(args.port)
        cmd(p,'fill 7 79 -2 12 79 5 stone');cmd(p,'setblock 10 80 2 barrel');tp(p,a,10.5,.5)
        base=len(a.chats);send(a,'cl add CrashVault')
        check(contains(a,'Right-click',base),'Native owner receives guarded registration')
        a.right_click(10,80,2);time.sleep(.6)
        query(p,log,'qa-marker-fixture','QA MARKER FIXTURE')
        check(state(p,log)==('none',16,16,0,0),'Test player holds exactly 16 metadata-bearing diamonds')
        marker_set(p,log,reference)
        explicit_save(p,log,playerdata)
        marker_path,ref_marker,ref_count,ref_components=disk_state(playerdata)
        check(ref_marker==reference and ref_count==16 and ref_components is not None,
              'Persisted reference NBT contains exact marker and nonempty item components in the same file')
        if mode=='withdraw':
            open_vault(a);a.shift_click(81);time.sleep(.5);a.close_screen()
            check(state(p,log)==(reference,0,0,16,16),'Native deposit retains complete metadata on the virtual stack')
        base=len(a.chats);send(a,'cl public CrashVault false')
        check(contains(a,'Network updated',base),'Normal plugin checkpoint acknowledged before probe transfer')
        save_vanilla(p,log)  # persist world nodes and previous player state
        marker_set(p,log,prior);before_digest=explicit_save(p,log,playerdata)
        before_count=0 if mode=='withdraw' else 16
        before_virtual=16-before_count
        bpath,bmarker,bcount,bcomponents=disk_state(playerdata)
        check((bpath,bmarker,bcount)==(marker_path,prior,before_count) and
              bcomponents==(ref_components if before_count else None),
              'Explicit prior marker and exact prior stack components present together in player NBT')
        prior_state=(digest(statefile),digest(markerfile))
        before_fingerprints=full_state(p,log)[-2:]
        open_vault(a);a.shift_click(0 if mode=='withdraw' else 81);time.sleep(.5);a.close_screen()
        after_count=16-before_count
        after_virtual=16-after_count
        marker_set(p,log,after)
        check(state(p,log)==(after,after_count,after_count,after_virtual,after_virtual),
              'Actual native transfer and in-memory marker pair exact metadata-bearing items')
        after_fingerprints=full_state(p,log)[-2:]
        check(all(x!=y for x,y in zip(before_fingerprints,after_fingerprints)),
              'Paper inventory codec round-trips exact slots and distinguishes both changed participant inventories')
        if persist:
            saved_digest=explicit_save(p,log,playerdata)
            check(saved_digest!=before_digest,'Explicit Player.saveData replaces prior player file')
            expected=(after,after_count,ref_components if after_count else None)
        else:
            check(digest(playerdata)==before_digest,'Unsaved player marker and inventory remain prior exact bytes on disk')
            saved_digest=before_digest
            expected=(prior,before_count,ref_components if before_count else None)
        path,actual,count,components=disk_state(playerdata)
        check(path==marker_path and (actual,count,components)==expected,
              'Disk readback pairs exact persisted marker with correct metadata-bearing inventory')
        check((digest(statefile),digest(markerfile))==prior_state,'Independently saved plugin snapshot remains prior, not an atomic commit')
        p.kill();p.wait(20)
        check(p.returncode!=0 and digest(playerdata)==saved_digest and markerfile.exists(),'Abrupt disposable stop retains the verified player bytes and dirty marker')
        snapshot=work/'marker-crash-player.dat';shutil.copy2(playerdata,snapshot)
        check(disk_state(snapshot)==(marker_path,*expected),'Same exact marker and item components in the stopped copy')
    finally:
        if a:a.close()
        if p.poll() is None:stop(p)

    log=work/'after.log';p=run_server(work,'player-marker-restart',log);a=None
    try:
        wait(lambda:'QA READY PLAYER_MARKER' in log.read_text(errors='replace'),'marker restart probe not ready',90)
        check('ChestFlow quarantine:' in log.read_text(errors='replace'),'Dirty restart enters quarantine')
        a=client(args.port)
        restored=full_state(p,log)
        check(restored[:5]==(expected[0],expected[1],expected[1],before_virtual,before_virtual),
              'Actual native restart restores persisted marker and exact metadata-bearing player stack')
        check(restored[-2:]==((after_fingerprints[0] if persist else before_fingerprints[0]),before_fingerprints[1]),
              'Candidate Paper codec fingerprints for selected full slot arrays match exact expected states after restart')
        before=open_count(a);base=len(a.chats);send(a,'cl open CrashVault')
        check(open_count(a)==before and contains(a,'quarantined',base),'Player marker is not a recovery override; known storage remains quarantined')
        print('QA MARKER OBSERVED',mode,suffix,'path='+'/'.join(marker_path),'player='+str(restored[1]),'virtual='+str(restored[3]),flush=True)
    finally:
        if a:a.close()
        stop(p)
    check((digest(statefile),digest(markerfile))==prior_state,'Quarantined shutdown preserves exact independent plugin bytes')
    print('QA COMPLETE PLAYER_MARKER_'+mode.upper()+'_'+suffix.upper(),flush=True)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):
        parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25607)
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    prov=fixture['fixtures']
    if digest(args.paper_runtime/'paper.jar')!=fixture['PAPER_SHA'] or digest(args.worldguard)!=prov['WG_SHA'] or digest(args.worldedit)!=prov['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    import yaml
    if yaml.__version__!='6.0.5':parser.error('Use scripts/requirements-recovery-audit.txt')
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    print('Exact QA JAR SHA-256:',digest(args.qa_jar),flush=True)
    for mode in ('withdraw','deposit'):
        for persist in (False,True):scenario(args,mode,persist)

if __name__=='__main__':main()
