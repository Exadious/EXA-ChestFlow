#!/usr/bin/env python3
"""Isolated test of separately persisted native player and virtual inventory snapshots.

Intentionally slows plugin periodic saves, creates a normal acknowledged checkpoint,
moves one real stack through a protocol client, saves vanilla state, then abruptly ends
only the disposable process. The mismatch is evidence of a remaining release gate,
not a recovery or repair procedure. Never run on a live world.
"""
import argparse
import os
from pathlib import Path
import runpy
import shutil
import subprocess
import tempfile
import time
import zipfile
from qa_protocol_777 import Client

fixtures=runpy.run_path(str(Path(__file__).with_name('client-protection-qa.py')))
pairs=runpy.run_path(str(Path(__file__).with_name('double-client-qa.py')))
recovery=runpy.run_path(str(Path(__file__).with_name('recovery-inspect-qa.py')))
check,wait,cmd,send,contains,tp,open_count,digest,item_count=(fixtures[n] for n in ('check','wait','cmd','send','contains','tp','open_count','digest','item_count'))
title=pairs['title']
run_server,stop,report=(recovery[n] for n in ('run_server','stop','report'))
PAPER_SHA=pairs['PAPER_SHA']
OWNER_UUID='c0136c95-fd10-36b9-b14f-0d5454b95692'
STACK=16

def save_vanilla(p,log):
    offset=log.stat().st_size
    cmd(p,'save-all flush',.2)
    wait(lambda:'Saved the game' in log.read_bytes()[offset:].decode(errors='replace'),'Vanilla save-all flush did not complete',25)

def open_vault(a):
    send(a,'cl open CrashVault')
    wait(lambda:title(a,'ChestFlow | CrashVault') and a.screen in a.state_ids,'native storage did not open',10)

def client(port):
    a=Client('QAOwning',port)
    wait(lambda:a.ready.is_set(),'native survival client not joined',30)
    return a

def prepare(args,mode):
    work=Path(tempfile.mkdtemp(prefix=f'chestflow-player-crash-{mode}-'))
    print('Disposable run and full log:',work,flush=True)
    shutil.copy2(args.paper_runtime/'paper.jar',work)
    for folder in ('cache','libraries','versions'):shutil.copytree(args.paper_runtime/folder,work/folder)
    plugins=work/'plugins';data=plugins/'EXA-ChestFlow';data.mkdir(parents=True)
    region=plugins/'WorldGuard/worlds/world';region.mkdir(parents=True)
    (plugins/'bStats').mkdir()
    (plugins/'bStats/config.yml').write_text('enabled: false\n')
    (region/'regions.yml').write_text(fixtures['REGIONS'])
    for jar in (args.plugin,args.worldguard,args.worldedit):shutil.copy2(jar,plugins)
    with zipfile.ZipFile(args.plugin) as jar:config=jar.read('config.yml').decode()
    assert 'save-interval-ticks: 100' in config
    (data/'config.yml').write_text(config.replace('save-interval-ticks: 100','save-interval-ticks: 72000'))
    (work/'eula.txt').write_text('eula=true\n');(work/'whitelist.json').write_text(fixtures['WHITELIST'])
    (work/'server.properties').write_text(f"""server-ip=127.0.0.1
server-port={args.port}
white-list=true
enforce-whitelist=true
online-mode=false
enforce-secure-profile=false
network-compression-threshold=-1
enable-query=false
enable-rcon=false
spawn-protection=0
gamemode=survival
force-gamemode=true
level-type=minecraft:flat
generate-structures=false
difficulty=peaceful
view-distance=3
simulation-distance=3
max-players=1
motd=Isolated ChestFlow player-save QA
""")
    return work,data

def scenario(args,mode):
    work,data=prepare(args,mode)
    log=work/'before.log';p=run_server(work,'player-crash',log);a=None
    state=data/'state.yml';marker=data/'state.running'
    try:
        wait(lambda:'Done (' in log.read_text(errors='replace'),'test server not ready',90)
        a=client(args.port)
        cmd(p,'fill 7 79 -2 12 79 5 stone')
        cmd(p,'setblock 10 80 2 barrel')
        tp(p,a,10.5,.5)
        before=len(a.chats);send(a,'cl add CrashVault')
        check(contains(a,'Right-click',before),'Actual owner receives guarded native registration')
        a.right_click(10,80,2);time.sleep(.6)
        wait(lambda:state.is_file(),'structural state not written',5)
        open_vault(a)
        a.close_screen()
        cmd(p,f'give QAOwning minecraft:diamond {STACK}')
        check(item_count(p,log,a)==STACK,'Initial actual survival player holds exactly 16 diamonds')
        if mode=='withdraw':
            open_vault(a);a.shift_click(81);time.sleep(.5);a.close_screen()
            check(item_count(p,log,a)==0,'Actual native deposit removes all 16 player diamonds')
        # A normal durable structural change records the pre-move plugin inventory.
        before=len(a.chats);send(a,'cl public CrashVault false')
        check(contains(a,'Network updated',before),'Acknowledged structural checkpoint is complete')
        save_vanilla(p,log)
        files=list(work.rglob(OWNER_UUID+'.dat'))
        check(len(files)==1,'Vanilla player data file exists after completed flush')
        playerdata=files[0];prior_player=digest(playerdata)
        original=(digest(state),digest(marker))
        open_vault(a);a.shift_click(0 if mode=='withdraw' else 81);time.sleep(.5);a.close_screen()
        expected_player=STACK if mode=='withdraw' else 0
        check(item_count(p,log,a)==expected_player,'Real native shift-click changes player inventory exactly as expected')
        save_vanilla(p,log)
        check(digest(playerdata)!=prior_player,'Vanilla player save changed on disk after actual transfer')
        check((digest(state),digest(marker))==original,'Plugin snapshot and dirty marker remain pre-move bytes')
        # Only the fresh isolated process is intentionally killed while the prior
        # and new disk snapshots differ. No user worlds are involved.
        p.kill();p.wait(20)
        check(p.returncode!=0 and marker.exists(),'Abrupt termination retains dirty-run marker')
    finally:
        if a:a.close()
        if p.poll() is None:stop(p)
    log=work/'after.log';p=run_server(work,'player-crash-restart',log);a=None
    try:
        wait(lambda:'Done (' in log.read_text(errors='replace'),'quarantined restart not ready',90)
        check('ChestFlow quarantine:' in log.read_text(errors='replace'),'Actual restart enters quarantine')
        a=client(args.port)
        check(item_count(p,log,a)==expected_player,'Native player reloads exact independently saved inventory')
        groups=report(p,log,'chestflow recovery list')
        expected_virtual=STACK if mode=='withdraw' else 0
        check('CrashVault' in groups and f'items={expected_virtual}' in groups,'Local console reports old durable virtual inventory count')
        before=open_count(a);base=len(a.chats);send(a,'cl open CrashVault')
        check(open_count(a)==before and contains(a,'quarantined',base),'Quarantine prevents real player from accessing divergent virtual stock')
        tp(p,a,10.5,.5);a.right_click(10,80,2);time.sleep(.5)
        check(open_count(a)==before,'Quarantine also refuses native physical access to prior linked node')
        check((digest(state),digest(marker))==original,'Quarantine inspection and rejected access do not change durable state')
        print(f'QA OBSERVED {mode.upper()} expected_total={STACK} persisted_player={expected_player} persisted_virtual={expected_virtual} persisted_total={expected_player+expected_virtual}',flush=True)
    finally:
        if a:a.close()
        stop(p)
    check((digest(state),digest(marker))==original,'Clean stop of quarantined instance preserves original dirty bytes')
    print('QA COMPLETE PLAYER_CRASH_'+mode.upper(),flush=True)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25601)
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA or digest(args.worldguard)!=fixtures['WG_SHA'] or digest(args.worldedit)!=fixtures['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    for mode in ('withdraw','deposit'):scenario(args,mode)

if __name__=='__main__':main()
