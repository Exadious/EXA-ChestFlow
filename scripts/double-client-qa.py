#!/usr/bin/env python3
"""Actual native client permission, hopper and restart QA for opt-in paired chests."""
import argparse
import os
from pathlib import Path
import re
import runpy
import shutil
import subprocess
import tempfile
import time
from qa_protocol_777 import Client

fixtures=runpy.run_path(str(Path(__file__).with_name('client-protection-qa.py')))
check,wait,cmd,send,contains,tp,open_count,digest,item_count=(fixtures[n] for n in ('check','wait','cmd','send','contains','tp','open_count','digest','item_count'))
PAPER_SHA='4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80'

def title(client,name):
    return any(t[0]=='open' and t[1]==client.screen and name.encode() in bytes.fromhex(t[2])
               for t in reversed(client.history) if t[0]=='open')

def query(process,log,command,prefix):
    offset=log.stat().st_size
    cmd(process,command,.15)
    def line():
        return next((s[s.index(prefix):] for s in log.read_bytes()[offset:].decode(errors='replace').splitlines() if prefix in s),None)
    wait(lambda:line() is not None,'missing test query '+prefix)
    return line()

def stock(process,log,x,y,z,material):
    prefix=f'QA STOCK {x} {y} {z} {material.upper()} '
    return int(query(process,log,f'qa-stock {x} {y} {z} {material}',prefix).split()[-1])

def network(process,log,name,material='emerald'):
    line=query(process,log,f'qa-network {name} {material}',f'QA NETWORK {name} ')
    if line.endswith('missing'):return None
    parts=line.split();return int(parts[-3]),int(parts[-1])

def pair(process,log,x,z=2,material="chest"):
    # Chest facing north: left looks east to its right half.
    cmd(process,f'setblock {x} 80 {z} {material}[facing=north,type=left]')
    cmd(process,f'setblock {x+1} 80 {z} {material}[facing=north,type=right]')
    cmd(process,f'setblock {x} 80 {z} {material}[facing=north,type=left]')
    marker=f'PAIR_STATE_{x}'
    offset=log.stat().st_size
    cmd(process,f'execute if block {x} 80 {z} {material}[facing=north,type=left] if block {x+1} 80 {z} {material}[facing=north,type=right] run say {marker}')
    check(marker in log.read_bytes()[offset:].decode(errors='replace'),f'Real reciprocal double chest fixture at {x}/{x+1}')

def click_block(process,client,x,y,z):
    tp(process,client,x+.5,z-1.5)
    client.right_click(x,y,z);time.sleep(.6)

def link(process,log,client,name,x,success=True):
    tp(process,client,x+.5,.5)
    base=len(client.chats);send(client,f'cl add {name}')
    if not contains(client,'Right-click',base):raise AssertionError('Expected guarded registration command')
    client.right_click(x,80,2);time.sleep(.6)
    if success:
        check(contains(client,'both halves',base) and network(process,log,name)==(2,0),f'Native owner links two reciprocal halves atomically: {name}')
    else:
        check(not contains(client,'Linked',base) and network(process,log,name) is None,f'Unsafe pair refused without creating catalog network: {name}')

def port(process,client,x,y,z):
    tp(process,client,x+.5,z-1.5)
    base=len(client.chats);send(client,'cl port PairQA');client.right_click(x,y,z);time.sleep(.5)
    check(contains(client,'Automation port',base),f'Actual owner port command applies for {x},{y},{z}')

def scenario(process,log,portnum,phase,work):
    a=b=None
    try:
        wait(lambda:'QA READY DOUBLE_CLIENT' in log.read_text(errors='replace'),'double harness ready',90)
        a=Client('QAOwning',portnum);b=Client('QAVisitor',portnum)
        wait(lambda:a.ready.is_set() and b.ready.is_set(),'native clients logged in',30);time.sleep(1)
        if phase==2:
            check(network(process,log,'PairQA')==(2,6),'Both physical pair nodes and exact six virtual emeralds survive actual restart')
            check(network(process,log,'PairBorder')==(2,0),'Cross-chunk trapped pair retains both registered halves after restart')
            for x in (10,11):
                a.close_screen();click_block(process,a,x,80,2)
                wait(lambda:title(a,'ChestFlow | PairQA'),'pair half not reopened after restart')
            check(title(a,'ChestFlow | PairQA'),'Both halves still open same virtual network after restart')
            a.close_screen()
            tp(process,b,10.5,.5)
            check(query(process,log,'qa-break QAVisitor 10 80 2','QA BREAK QAVisitor 10 80 2 ').endswith('false'),'Foreign actual block break is denied')
            tp(process,a,10.5,.5)
            check(query(process,log,'qa-break QAOwning 10 80 2','QA BREAK QAOwning 10 80 2 ').endswith('true'),'Authorized owner can break one physical half')
            time.sleep(.5)
            check(network(process,log,'PairQA')==(1,6),'Breaking one half detaches exactly one node and retains virtual stock')
            click_block(process,a,11,80,2)
            wait(lambda:title(a,'ChestFlow | PairQA'),'surviving half not accessible')
            check(title(a,'ChestFlow | PairQA'),'Remaining single chest continues existing shared storage')
            print('QA COMPLETE DOUBLE_RESTART',flush=True)
            return
        cmd(process,'fill 5 79 0 34 79 5 stone')
        pair(process,log,6);pair(process,log,10);pair(process,log,14);pair(process,log,18)
        link(process,log,a,'PairDefaultDisabled',10,False)
        config=work/'plugins/EXA-ChestFlow/config.yml'
        text=config.read_text()
        assert 'double-chests: false' in text
        config.write_text(text.replace('double-chests: false','double-chests: true'))
        cmd(process,'chestflow reload')
        # x7 permitted, partner x6 is in WorldGuard's use-only build-denied area.
        link(process,log,a,'PairDeniedBuild',7,False)
        cmd(process,'item replace block 15 80 2 container.0 with minecraft:diamond 1')
        check(stock(process,log,15,80,2,'diamond')==1,'Second raw half contains its test item before registration')
        link(process,log,a,'PairOccupied',14,False)
        check(stock(process,log,15,80,2,'diamond')==1,'Refused pair preserves real raw item')
        link(process,log,a,'PairQA',10)
        for x in (10,11):
            a.close_screen();click_block(process,a,x,80,2)
            wait(lambda:title(a,'ChestFlow | PairQA'),'linked half inaccessible')
        check(title(a,'ChestFlow | PairQA'),'Either linked half opens actual shared virtual inventory')
        nb=open_count(b)
        for x in (10,11):click_block(process,b,x,80,2)
        check(open_count(b)==nb,'Both physical halves deny unrelated client')
        send(a,'cl members add PairQA QAVisitor')
        click_block(process,b,11,80,2)
        wait(lambda:title(b,'ChestFlow | PairQA'),'direct member denied second half')
        cmd(process,'give QAOwning minecraft:diamond 10')
        a.shift_click(81);time.sleep(.5)
        check(network(process,log,'PairQA','diamond')==(2,10),'Ten actual player diamonds enter shared virtual inventory from first client')
        b.shift_click(0);time.sleep(.5)
        check(item_count(process,log,b)==10 and item_count(process,log,a)==0 and network(process,log,'PairQA','diamond')==(2,0),'Second-half member extracts exactly same ten items without duplication')
        a.close_screen();b.close_screen()
        for x in (10,11):
            cmd(process,f'setblock {x} 79 2 hopper[facing=down]')
            cmd(process,f'setblock {x} 78 2 stone')
            cmd(process,f'setblock {x} 80 1 hopper[facing=south]')
            port(process,a,x,80,1)
            cmd(process,f'item replace block {x} 80 1 container.0 with minecraft:emerald 4')
        time.sleep(3)
        check(network(process,log,'PairQA')==(2,8),'Native paired hopper input via both physical halves conserves all eight emeralds')
        check(sum(stock(process,log,x,80,2,'emerald') for x in (10,11))==0,'Neither raw half receives virtual items')
        check(sum(stock(process,log,x,79,2,'emerald') for x in (10,11))==0,'Unauthorized native extraction denied for both halves')
        for x in (10,11):port(process,a,x,79,2)
        time.sleep(3)
        check(sum(stock(process,log,x,79,2,'emerald') for x in (10,11))==8 and network(process,log,'PairQA')==(2,0),'Authorized native extraction from both halves conserves all eight items')
        for x in (10,11):port(process,a,x,79,2)
        send(a,'cl hopper-rate 4 PairQA')
        for x in (10,11):cmd(process,f'item replace block {x} 80 1 container.0 with minecraft:emerald 3')
        time.sleep(2)
        check(network(process,log,'PairQA')==(2,6),'Boosted hopper route also conserves input across both linked halves')
        send(a,'cl hopper-rate 1 PairQA')
        # Real trapped double chest spanning x31/x32 chunk boundary. Both chunks
        # are loaded by the connected owner; no forced chunk load is needed.
        tp(process,a,31.5,.5)
        pair(process,log,31,material='trapped_chest')
        link(process,log,a,'PairBorder',31)
        for x in (31,32):
            a.close_screen();click_block(process,a,x,80,2)
            wait(lambda:title(a,'ChestFlow | PairBorder'),'cross-chunk trapped half inaccessible')
        check(title(a,'ChestFlow | PairBorder'),'Both loaded cross-chunk trapped halves share a real virtual inventory')
        a.close_screen()
        # Independent paired unlink leaves both physical halves ordinary.
        link(process,log,a,'PairUnlink',18)
        prev=a.teleports;cmd(process,'tp QAOwning 18.5 80 0.5 0 45')
        wait(lambda:a.teleports>prev,'unlink target not teleported')
        send(a,'cl unlink')
        check(network(process,log,'PairUnlink')==(0,0),'Single unlink command detaches both reciprocal catalog nodes')
        # Disable opt-in feature without unlinking existing state: no physical access,
        # but the virtual group remains recoverable through authorized remote command.
        config.write_text(config.read_text().replace('double-chests: true','double-chests: false'))
        cmd(process,'chestflow reload')
        a.close_screen();nb=open_count(a);click_block(process,a,10,80,2)
        check(open_count(a)==nb and network(process,log,'PairQA')==(2,6),'Disabling paired access fails closed and retains catalog and virtual stock')
        send(a,'cl open PairQA');wait(lambda:title(a,'ChestFlow | PairQA'),'remote recovery inaccessible')
        check(title(a,'ChestFlow | PairQA'),'Authorized remote recovery remains available with pair feature disabled')
        a.close_screen();config.write_text(config.read_text().replace('double-chests: false','double-chests: true'))
        cmd(process,'chestflow reload')
        check(network(process,log,'PairQA')==(2,6),'Reenabled feature retains exact paired state for restart')
        print('QA COMPLETE DOUBLE_CLIENT',flush=True)
    finally:
        if a:a.close()
        if b:b.close()

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25594);args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA or digest(args.worldguard)!=fixtures['WG_SHA'] or digest(args.worldedit)!=fixtures['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-double-qa-'))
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
gamemode=creative
level-type=minecraft:flat
generate-structures=false
view-distance=3
simulation-distance=3
max-players=2
motd=Isolated ChestFlow Double QA
""")
    java=str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
    for phase in (1,2):
        log=work/f'scenario-{phase}.log'
        with log.open('wb') as out:
            process=subprocess.Popen([java,'-Dchestflow.qa.phase=double-client','-Dterminal.jline=false',
                                      '-Dterminal.ansi=false','-Xms512M','-Xmx1500M','-jar','paper.jar','--nogui'],
                                     cwd=work,stdin=subprocess.PIPE,stdout=out,stderr=subprocess.STDOUT)
            try:scenario(process,log,args.port,phase,work)
            finally:
                if process.poll() is None:
                    try:process.stdin.write(b'stop\n');process.stdin.flush()
                    except BrokenPipeError:pass
                    try:process.wait(25)
                    except subprocess.TimeoutExpired:process.terminate();process.wait(10)
            if process.returncode:raise RuntimeError(f'Server exited with code {process.returncode}; inspect {log}')
            if (plugins/'EXA-ChestFlow/state.running').exists():raise RuntimeError('Clean shutdown marker persisted unexpectedly')
if __name__=='__main__':main()
