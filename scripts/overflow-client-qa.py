#!/usr/bin/env python3
"""Actual client overflow binding, veto/mutation, ownership, exact stock and restart QA."""
import argparse
import os
from pathlib import Path
import runpy
import shutil
import tempfile
import time
from qa_protocol_777 import Client

fixtures=runpy.run_path(str(Path(__file__).with_name('client-protection-qa.py')))
pairs=runpy.run_path(str(Path(__file__).with_name('double-client-qa.py')))
furnace=runpy.run_path(str(Path(__file__).with_name('furnace-client-qa.py')))
recovery=runpy.run_path(str(Path(__file__).with_name('recovery-inspect-qa.py')))
check,wait,cmd,send,contains,tp,digest,item_count,open_count=(fixtures[n] for n in ('check','wait','cmd','send','contains','tp','digest','item_count','open_count'))
query,network,stock,title=(pairs[n] for n in ('query','network','stock','title'))
link=furnace['link']
run_server,stop=(recovery[n] for n in ('run_server','stop'))
PAPER_SHA=pairs['PAPER_SHA']
SOURCE='OverflowSource'
TARGET='OverflowTarget'
RENAMED='OverflowRenamed'
FULL=54*64

def state(p,log):
    parts=query(p,log,'qa-overflow-state','QA OVERFLOW STATE ').split()
    return parts[-3],int(parts[-2]),parts[-1]

def mode(p,log,value):
    query(p,log,'qa-overflow-mode '+value,'QA OVERFLOW MODE '+value)

def stockpair(p,log,target=TARGET):
    return network(p,log,SOURCE,'diamond')[1],network(p,log,target,'diamond')[1]

def command(client,value,expected):
    base=len(client.chats);send(client,value)
    return contains(client,expected,base)

def add_diamonds(p,log,a,amount):
    check(item_count(p,log,a)==0,'Owner starts actual deposit without diamonds')
    cmd(p,f'give {a.name} minecraft:diamond {amount}')
    send(a,'cl open '+SOURCE);wait(lambda:title(a,'ChestFlow | '+SOURCE),'source inventory not open')
    a.shift_click(81);time.sleep(.6);a.close_screen()
    check(item_count(p,log,a)==0,f'Actual owner deposits all {amount} diamonds')

def callback(p,log,value):
    offset=log.stat().st_size
    mode(p,log,value)
    wait(lambda:f'QA OVERFLOW CALLBACK {value} DIAMOND 64' in log.read_bytes()[offset:].decode(errors='replace'),f'{value} overflow callback not seen',10)

def start(p,port,log):
    wait(lambda:'QA READY OVERFLOW_CLIENT' in log.read_text(errors='replace'),'overflow harness not ready',90)
    a=Client('QAOwning',port);b=Client('QAVisitor',port)
    wait(lambda:a.ready.is_set() and b.ready.is_set(),'clients not joined',30)
    return a,b

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25605)
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA or digest(args.worldguard)!=fixtures['WG_SHA'] or digest(args.worldedit)!=fixtures['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-overflow-client-'))
    print('Disposable run and full log:',work,flush=True)
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    shutil.copy2(args.paper_runtime/'paper.jar',work)
    for folder in ('cache','libraries','versions'):shutil.copytree(args.paper_runtime/folder,work/folder)
    plugins=work/'plugins';(plugins/'bStats').mkdir(parents=True)
    region=plugins/'WorldGuard/worlds/world';region.mkdir(parents=True)
    (plugins/'bStats/config.yml').write_text('enabled: false\n');(region/'regions.yml').write_text(fixtures['REGIONS'])
    for jar in (args.plugin,args.qa_jar,args.worldguard,args.worldedit):shutil.copy2(jar,plugins)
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
max-players=2
motd=Isolated ChestFlow Overflow QA
""")
    log=work/'before.log';p=run_server(work,'overflow-client',log);a=b=None
    try:
        a,b=start(p,args.port,log)
        cmd(p,'fill 8 79 -2 16 79 5 stone')
        for x in (10,12,14):cmd(p,f'setblock {x} 80 2 barrel')
        link(p,log,a,SOURCE,10,80,2);link(p,log,a,TARGET,12,80,2);link(p,log,b,'ForeignOverflow',14,80,2)
        check(command(a,f'cl overflow {SOURCE} -> {SOURCE}','Overflow cycle') and state(p,log)[0]=='none','Native owner cannot bind self overflow')
        check(not command(a,f'cl overflow {SOURCE} -> QAVisitor:ForeignOverflow','Overflow updated') and state(p,log)[0]=='none','Native foreign target refused without binding')
        check(command(a,f'cl overflow {SOURCE} -> {TARGET}','Overflow updated') and state(p,log)[0]==TARGET,'Native owner creates source-target grant')
        check(command(a,f'cl overflow {TARGET} -> {SOURCE}','Overflow cycle') and state(p,log)[0]==TARGET,'Reverse cycle refused; original grant preserved')
        check(not command(b,f'cl overflow off QAOwning:{SOURCE}','Overflow updated') and state(p,log)[0]==TARGET,'Unrelated player cannot revoke owner binding')
        query(p,log,'qa-overflow-seed','QA OVERFLOW SEEDED')
        time.sleep(1)
        check(stockpair(p,log)==(FULL-1,0) and state(p,log)[1]==0,'Synthetic near-full fixture emits no event and moves nothing')
        add_diamonds(p,log,a,1)
        wait(lambda:state(p,log)[1]>0,'native full source emits no move event')
        check(stockpair(p,log)==(FULL,0),'Third-party veto of full-source transfer conserves exact stock')
        callback(p,log,'rewrite')
        check(stockpair(p,log)==(FULL,0) and network(p,log,TARGET,'emerald')==(1,0),'Rewritten event item is refused without replacing diamonds')
        callback(p,log,'target-change')
        check(stockpair(p,log)==(FULL,0) and network(p,log,TARGET,'dirt')==(1,1),'Changed destination snapshot refuses stale plan without overwriting dirt')
        send(a,'cl open '+TARGET);wait(lambda:title(a,'ChestFlow | '+TARGET),'target view not open')
        a.shift_click(0);time.sleep(.5);a.close_screen()
        check(network(p,log,TARGET,'dirt')==(1,0),'Real owner removes fixture dirt')
        callback(p,log,'raw-target')
        check(stockpair(p,log)==(FULL,0) and stock(p,log,12,80,2,'dirt')==1,'Physical target changed during event; virtual transfer refuses')
        cmd(p,'item replace block 12 80 2 container.0 with air')
        callback(p,log,'resize')
        wait(lambda:contains(a,'Storage: 108 slots.'),'callback owner resize failed')
        check(stockpair(p,log)==(FULL,0),'Expanded source is no longer full; stale detached move refused')
        check(command(a,'cl resize 1 '+SOURCE,'Storage: 54 slots.'),'Real owner shrinks unchanged empty page')
        callback(p,log,'reload')
        check(stockpair(p,log)==(FULL,0),'Settings generation changed during event; stale move refused')
        callback(p,log,'revoke')
        check(state(p,log)[0]=='none' and stockpair(p,log)==(FULL,0),'Reentrant native owner revocation refuses already planned transfer')
        check(command(a,f'cl overflow {SOURCE} -> {TARGET}','Overflow updated'),'Owner explicitly rebinds source')
        check(command(a,f'cl members add {TARGET} QAVisitor','Members updated'),'Owner shares only overflow target')
        before=open_count(b);send(b,'cl open QAOwning:'+SOURCE)
        check(open_count(b)==before,'Target member has no access to private source')
        callback(p,log,'allow')
        wait(lambda:stockpair(p,log)==(FULL-64,64),'allowed direct overflow did not complete')
        time.sleep(1)
        check(stockpair(p,log)==(FULL-64,64) and stock(p,log,10,80,2,'diamond')==0 and stock(p,log,12,80,2,'diamond')==0,'Exactly one stack moved; no hidden physical staging or second move')
        send(b,'cl open QAOwning:'+TARGET);wait(lambda:title(b,'ChestFlow | '+TARGET),'recipient target not open')
        b.shift_click(0);time.sleep(.5);b.close_screen()
        check(stockpair(p,log)==(FULL-64,0) and item_count(p,log,b)==64,'Authorized recipient extracts exactly one stack from target')
        send(a,f'cl rename {TARGET} -> {RENAMED}')
        check(state(p,log)[0]==RENAMED and network(p,log,TARGET) is None,'Native rename preserves stable overflow ID')
        print('QA COMPLETE OVERFLOW_CLIENT',flush=True)
    finally:
        if a:a.close()
        if b:b.close()
        stop(p)
    check(not (plugins/'EXA-ChestFlow/state.running').exists(),'Normal stop clears dirty marker')
    log=work/'after.log';p=run_server(work,'overflow-client',log);a=b=None
    try:
        a,b=start(p,args.port,log)
        check(state(p,log)[0]==RENAMED and stockpair(p,log,RENAMED)==(FULL-64,0) and item_count(p,log,b)==64,'Renamed route, exact virtual and actual player stock restored')
        add_diamonds(p,log,a,64)
        wait(lambda:state(p,log)[1]>0,'restart veto not seen')
        check(stockpair(p,log,RENAMED)==(FULL,0),'After clean restart full source again honors veto')
        callback(p,log,'allow')
        wait(lambda:stockpair(p,log,RENAMED)==(FULL-64,64),'renamed destination did not receive stack')
        send(b,'cl open QAOwning:'+RENAMED);wait(lambda:title(b,'ChestFlow | '+RENAMED),'restored target member view not open')
        b.shift_click(0);time.sleep(.5);b.close_screen()
        check(stockpair(p,log,RENAMED)==(FULL-64,0) and item_count(p,log,b)==128 and stock(p,log,12,80,2,'diamond')==0,'All 3520 fixture plus supplied diamonds conserved through second transfer and recipient withdrawal')
        check(command(a,'cl overflow off '+SOURCE,'Overflow updated') and state(p,log)[0]=='none','Native owner revokes restored route')
        print('QA COMPLETE OVERFLOW_RESTART',flush=True)
    finally:
        if a:a.close()
        if b:b.close()
        stop(p)
    check(not (plugins/'EXA-ChestFlow/state.running').exists(),'Restart test finishes with clean marker')

if __name__=='__main__':main()
