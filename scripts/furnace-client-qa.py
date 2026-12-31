#!/usr/bin/env python3
"""Actual native furnace grants, WorldGuard and vanilla experience accounting."""
import argparse
import os
from pathlib import Path
import runpy
import shutil
import subprocess
import tempfile
import time
from qa_protocol_777 import Client

fixtures=runpy.run_path(str(Path(__file__).with_name('client-protection-qa.py')))
pairs=runpy.run_path(str(Path(__file__).with_name('double-client-qa.py')))
check,wait,cmd,send,contains,tp,digest=(fixtures[n] for n in ('check','wait','cmd','send','contains','tp','digest'))
query,network,stock,title=(pairs[n] for n in ('query','network','stock','title'))
PAPER_SHA=pairs['PAPER_SHA']

def state(process,log,x,y,z):
    return tuple(map(int,query(process,log,f'qa-furnace {x} {y} {z}',f'QA FURNACE {x} {y} {z} ').split()[-5:]))

def xp(process,log,client):
    return tuple(map(int,query(process,log,f'qa-xp {client.name}',f'QA XP {client.name} ').split()[-2:]))

def link(process,log,client,name,x,y,z):
    tp(process,client,x+.5,z-1.5)
    before=len(client.chats);send(client,f'cl add {name}')
    if not contains(client,'Right-click',before):raise AssertionError('Expected guarded link command')
    client.right_click(x,y,z);time.sleep(.6)
    check(network(process,log,name)==(1,0),f'Native linked {name}')

def grant(process,client,role,name,x,y,z,success=True):
    tp(process,client,x+.5,z-1.5);before=len(client.chats)
    send(client,f'cl furnace {role} {name}');client.right_click(x,y,z);time.sleep(.5)
    ok=contains(client,'Furnace grant updated',before)
    check(ok==success,f'Native furnace {role} {name}: {"authorized" if success else "refused"}')
    if client.screen is not None:client.close_screen()

def deposit(process,log,client,name,material,amount):
    cmd(process,f'clear {client.name}')
    cmd(process,f'give {client.name} minecraft:{material} {amount}')
    send(client,f'cl open {name}');wait(lambda:title(client,f'ChestFlow | {name}'),'linked stock view not opened')
    client.shift_click(81);time.sleep(.5)
    check(network(process,log,name,material)==(1,amount),f'Native player deposits exactly {amount} {material} in {name}')
    client.close_screen()

def scenario(process,log,portnum,work):
    a=b=None
    try:
        wait(lambda:'QA READY FURNACE_CLIENT' in log.read_text(errors='replace'),'furnace harness ready',90)
        a=Client('QAOwning',portnum);b=Client('QAVisitor',portnum)
        wait(lambda:a.ready.is_set() and b.ready.is_set(),'native clients logged in',30);time.sleep(1)
        cmd(process,'fill 5 78 -2 14 79 5 stone')
        cmd(process,'setblock 6 80 2 furnace')
        cmd(process,'setblock 7 80 2 barrel')
        cmd(process,'setblock 10 80 2 furnace')
        cmd(process,'setblock 10 81 2 barrel')
        cmd(process,'setblock 11 80 2 barrel')
        cmd(process,'setblock 10 79 2 barrel')
        cmd(process,'gamemode survival QAOwning');cmd(process,'gamemode survival QAVisitor')
        link(process,log,a,'ProtectedFuel',7,80,2)
        deposit(process,log,a,'ProtectedFuel','coal',2)
        grant(process,a,'fuel','ProtectedFuel',6,80,2,False)
        check(state(process,log,6,80,2)==(0,0,0,0,0),'WorldGuard use-only furnace stores no grant or fuel')
        check(network(process,log,'ProtectedFuel','coal')==(1,2),'Denied grant leaves both virtual coal intact')
        tp(process,a,6.5,.5);a.right_click(6,80,2)
        wait(lambda:a.screen is not None,'WorldGuard use-only furnace did not permit ordinary opening')
        check(a.screen is not None,'WorldGuard use-only furnace remains openable without granting automation')
        a.close_screen()

        link(process,log,a,'GoldOre',10,81,2)
        link(process,log,a,'GoldFuel',11,80,2)
        link(process,log,a,'GoldOutput',10,79,2)
        deposit(process,log,a,'GoldOre','raw_gold',3)
        deposit(process,log,a,'GoldFuel','coal',1)
        check(state(process,log,10,80,2)==(0,0,0,0,0),'Ungranted machine has no ingredients, fuel or recipes')
        grant(process,a,'input','GoldOre',10,80,2)
        grant(process,a,'fuel','GoldFuel',10,80,2)
        grant(process,a,'output','GoldOutput',10,80,2)
        check(state(process,log,10,80,2)[0]==3,'All three native owner grants persisted')
        tp(process,b,10.5,.5);before=len(b.chats);send(b,'cl furnace clear');b.right_click(10,80,2);time.sleep(.5)
        check(not contains(b,'Furnace grant updated',before) and state(process,log,10,80,2)[0]==3,'Unrelated player cannot clear another owner’s three machine grants')
        if b.screen is not None:b.close_screen()
        tp(process,b,14.5,.5)
        wait(lambda:network(process,log,'GoldOutput','gold_ingot')==(1,3),'three real gold smelts not routed',55)
        check(network(process,log,'GoldOre','raw_gold')==(1,0) and network(process,log,'GoldFuel','coal')==(1,0),'Three gold ore and one real fuel consumed')
        check(state(process,log,10,80,2)==(3,3,0,0,0),'Direct extraction leaves native recipe usage count for three smelts')
        check(xp(process,log,a)==(0,0) and xp(process,log,b)==(0,0),'Direct output does not award phantom experience or ingots to either player')
        grant(process,a,'off','GoldOutput',10,80,2)
        check(state(process,log,10,80,2)[0]==2,'Actual output grant revoked while input and fuel remain')
        grant(process,a,'off','GoldOre',10,80,2)
        deposit(process,log,a,'GoldOre','raw_gold',1)
        grant(process,a,'input','GoldOre',10,80,2)
        wait(lambda:state(process,log,10,80,2)==(2,4,0,1,0),'fourth real gold smelt not retained in furnace',25)
        check(network(process,log,'GoldOutput','gold_ingot')==(1,3),'Revoked output leaves fourth ingot in physical result slot')
        tp(process,a,10.5,.5);a.right_click(10,80,2);wait(lambda:a.screen is not None,'native furnace inventory did not open')
        a.shift_click(2);time.sleep(.5);a.close_screen()
        wait(lambda:xp(process,log,a)==(4,1),'native extraction did not award exactly four gold-smelt XP',15)
        check(xp(process,log,a)==(4,1) and xp(process,log,b)==(0,0),'Actual survival result extraction awards four accumulated gold-smelt XP once and one ingot')
        check(state(process,log,10,80,2)==(2,0,0,0,0),'Native XP recipe record cleared after payout; no remaining raw or result items')
        check(network(process,log,'GoldOutput','gold_ingot')==(1,3),'Three virtual ingots plus one player ingot conserved exactly')
        print('QA COMPLETE FURNACE_CLIENT',flush=True)
    finally:
        if a:a.close()
        if b:b.close()

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25599)
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA or digest(args.worldguard)!=fixtures['WG_SHA'] or digest(args.worldedit)!=fixtures['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-furnace-qa-'))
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
motd=Isolated ChestFlow Furnace QA
""")
    java=str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
    log=work/'scenario.log'
    with log.open('wb') as out:
        process=subprocess.Popen([java,'-Dchestflow.qa.phase=furnace-client','-Dterminal.jline=false',
                                  '-Dterminal.ansi=false','-Xms512M','-Xmx1500M','-jar','paper.jar','--nogui'],
                                 cwd=work,stdin=subprocess.PIPE,stdout=out,stderr=subprocess.STDOUT)
        try:scenario(process,log,args.port,work)
        finally:
            if process.poll() is None:
                try:process.stdin.write(b'stop\n');process.stdin.flush()
                except BrokenPipeError:pass
                try:process.wait(25)
                except subprocess.TimeoutExpired:process.terminate();process.wait(10)
        if process.returncode:raise RuntimeError(f'Server exited with code {process.returncode}; inspect {log}')
        if (plugins/'EXA-ChestFlow/state.running').exists():raise RuntimeError('Clean shutdown marker persisted unexpectedly')
if __name__=='__main__':main()
