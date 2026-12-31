#!/usr/bin/env python3
"""Real two-client storage interactions during mixed native/boosted hoppers and AutoCraft."""
import argparse
import os
from pathlib import Path
import runpy
import shutil
import subprocess
import tempfile
import time
from concurrent.futures import ThreadPoolExecutor
from threading import Barrier
from qa_protocol_777 import Client

fixtures=runpy.run_path(str(Path(__file__).with_name('client-protection-qa.py')))
pairs=runpy.run_path(str(Path(__file__).with_name('double-client-qa.py')))
check,wait,cmd,send,contains,digest,open_count=(fixtures[n] for n in ('check','wait','cmd','send','contains','digest','open_count'))
query,title=(pairs[n] for n in ('query','title'))
PAPER_SHA=pairs['PAPER_SHA']

def read_state(p,log):
    return tuple(map(int,query(p,log,'qa-mixed-state','QA MIXED STATE ').split()[-7:]))

def contested(a,b,slot):
    barrier=Barrier(2)
    def click(client):
        barrier.wait(timeout=3);client.shift_click(slot)
    with ThreadPoolExecutor(max_workers=2) as pool:
        f=pool.submit(click,a);g=pool.submit(click,b);f.result();g.result()
    time.sleep(.5)

def scenario(process,log,port,work):
    a=b=None
    try:
        wait(lambda:'QA READY MIXED_CLIENT' in log.read_text(errors='replace'),'mixed fixture not ready',90)
        a=Client('QAOwning',port);b=Client('QAVisitor',port)
        wait(lambda:a.ready.is_set() and b.ready.is_set(),'clients not joined',30)
        cmd(process,'fill 0 79 -2 4 79 4 stone')
        tp=fixtures['tp'];tp(process,a,1.5,.5);tp(process,b,3.5,.5)
        cmd(process,'gamemode survival QAOwning');cmd(process,'gamemode survival QAVisitor')
        query(process,log,'qa-mixed-setup','QA MIXED SETUP')
        check(read_state(process,log)==(0,0,0,0,0,0,192),'Unpowered and ungranted mixed fixture begins with exact untouched stocks')
        send(a,'cl members add MixedShared QAVisitor')
        send(a,'cl page 2 MixedShared');send(b,'cl page 2 QAOwning:MixedShared')
        wait(lambda:title(a,'ChestFlow | MixedShared') and title(b,'ChestFlow | MixedShared') and a.screen in a.state_ids and b.screen in b.state_ids,'two real second-page clients not ready')
        time.sleep(6)
        query(process,log,'qa-mixed-start','QA MIXED START')
        # Both legitimate viewers send the same shift-click at nearly the same instant.
        contested(a,b,0)
        s=read_state(process,log)
        check(s[4]+s[5]==16 and s[6]==176,'Contested same-slot shift-click transfers exactly one 16-item stack')
        contested(a,b,1)
        s=read_state(process,log)
        check(s[4]+s[5]==32 and s[6]==160,'Second contested slot conserves the second 16-item stack')
        # Each client also performs distinct real clicks; no reliance on who won a race.
        for slot in range(2,8):
            (a if slot%2==0 else b).shift_click(slot);time.sleep(.45)
        s=read_state(process,log)
        check(s[4]>0 and s[5]>0 and s[4]+s[5]==128 and s[6]==64,'Both real clients withdraw items from the same second page without duplication')
        check(s[0]>0 and s[1]>0 and s[2]>0 and s[3]==0,'Native hoppers, boosted hoppers and powered AutoCraft all progress during actual client activity; blocked crafters consume nothing')
        cmd(process,'chestflow version')
        # Four remaining stacks: owner removes two, then revokes member while UI open.
        a.shift_click(8);time.sleep(.4);b.shift_click(9);time.sleep(.4)
        s=read_state(process,log)
        check(s[4]+s[5]==160 and s[6]==32,'Concurrent automation preserves shared storage through further actual withdrawals')
        query(process,log,'qa-mixed-sample','QA MIXED SAMPLE')
        send(a,'cl members remove MixedShared QAVisitor')
        wait(lambda:b.screen is None,'revoked member screen stays open')
        before=open_count(b);send(b,'cl page 2 QAOwning:MixedShared')
        check(open_count(b)==before and title(a,'ChestFlow | MixedShared'),'Live membership revoke closes and prevents re-opening member view, without closing owner')
        a.shift_click(10);time.sleep(.4);a.shift_click(11);time.sleep(.4)
        s=read_state(process,log)
        check(s[4]+s[5]==192 and s[6]==0,'Owner collects remaining two stacks; exactly 192 player diamonds conserved')
        query(process,log,'qa-mixed-unblock','QA MIXED UNBLOCK')
        wait(lambda:read_state(process,log)[3]==192,'blocked crafters did not resume exactly one recipe each',25)
        check(read_state(process,log)[3]==192,'Three formerly saturated crafters resume once, with exact four-plank capacity each')
        # Native hopper throughput is vanilla paced; this is a bounded test, not a TPS target.
        wait(lambda:read_state(process,log)[:4]==(4096,10240,768,192),'mixed routes did not finish exact expected stocks',105)
        s=read_state(process,log)
        check(s[:4]==(4096,10240,768,192) and s[4]+s[5]==192 and s[6]==0,'All 14,336 iron ingots, 192 active recipe inputs and actual player diamonds conserved; blocked craft resumes exactly')
        check(not a.error and not b.error,'Both native clients stayed connected during mixed workload')
        query(process,log,'qa-mixed-finish','QA MIXED FINISH')
        print('QA COMPLETE MIXED_CLIENT',flush=True)
    finally:
        if a:a.close()
        if b:b.close()

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25598)
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA:parser.error('Pinned runtime digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-mixed-qa-'))
    print('Disposable run and full log:',work,flush=True)
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    shutil.copy2(args.paper_runtime/'paper.jar',work)
    for folder in ('cache','libraries','versions'):shutil.copytree(args.paper_runtime/folder,work/folder)
    plugins=work/'plugins';(plugins/'bStats').mkdir(parents=True)
    region=plugins/'WorldGuard/worlds/world';region.mkdir(parents=True)
    (plugins/'bStats/config.yml').write_text('enabled: false\n');(region/'regions.yml').write_text(fixtures['REGIONS'])
    for jar in (args.plugin,args.qa_jar):shutil.copy2(jar,plugins)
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
difficulty=peaceful
view-distance=3
simulation-distance=3
max-players=2
motd=Isolated ChestFlow Mixed QA
""")
    java=str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
    log=work/'scenario.log'
    with log.open('wb') as out:
        process=subprocess.Popen([java,'-Dchestflow.qa.phase=mixed-client','-Dterminal.jline=false',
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
