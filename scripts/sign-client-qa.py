#!/usr/bin/env python3
"""Actual native sign edit and named-tag protection regression; disposable Paper only."""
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
pairs=runpy.run_path(str(Path(__file__).with_name('double-client-qa.py')))
check,wait,cmd,send,contains,tp,digest=(fixtures[n] for n in ('check','wait','cmd','send','contains','tp','digest'))
query,network,stock=(pairs[n] for n in ('query','network','stock'))
PAPER_SHA=pairs['PAPER_SHA']

def sign_fixture(process,x,z=2,material='chest'):
    cmd(process,f'setblock {x} 80 {z} {material}')
    cmd(process,f'setblock {x} 80 {z-1} oak_wall_sign[facing=north]')

def sign_edit(process,client,x,z,name,header='[ChestLink]'):
    tp(process,client,x+.5,z-2.5)
    before=len(client.sign_editors);client.right_click(x,80,z-1)
    wait(lambda:len(client.sign_editors)>before,'native sign editor did not open')
    packed=((x&0x3ffffff)<<38)|(((z-1)&0x3ffffff)<<12)|80
    seen,side=client.sign_editors[-1]
    if seen!=packed:raise AssertionError('editor did not represent requested sign')
    client.update_sign(x,80,z-1,[header,name,'',''],side)
    time.sleep(.8)
    return side

def tag_count(process,log,client):
    offset=log.stat().st_size
    cmd(process,f'clear {client.name} minecraft:name_tag 0')
    def response():
        tail=log.read_bytes()[offset:].decode(errors='replace')
        return re.search(r'Found (\d+) matching item',tail) is not None or 'No items were found' in tail
    # Console dispatch is asynchronous on a loaded server. Wait for the
    # actual response instead of assuming a fixed network/scheduler delay.
    wait(response,'native name tag count response missing',10)
    tail=log.read_bytes()[offset:].decode(errors='replace')
    m=re.search(r'Found (\d+) matching item',tail)
    if m:return int(m[1])
    if 'No items were found' in tail:return 0
    raise AssertionError('Missing native name tag count: '+tail[-600:])

def tag_link(process,log,client,x,label):
    tp(process,client,x+.5,.5)
    query(process,log,f'qa-tag {client.name} {label}',f'QA TAG {client.name} {label}')
    assert tag_count(process,log,client)==2
    client.sneak(True);time.sleep(.25);client.right_click(x,80,2);time.sleep(.5);client.sneak(False)
    time.sleep(.2)

def scenario(process,log,port,work,baseline):
    a=b=None
    try:
        wait(lambda:'QA READY SIGN_CLIENT' in log.read_text(errors='replace'),'sign harness ready',90)
        a=Client('QAOwning',port);b=Client('QAVisitor',port)
        wait(lambda:a.ready.is_set() and b.ready.is_set(),'native clients logged in',30);time.sleep(1)
        cmd(process,'fill 5 79 -2 31 79 5 stone')
        for x in (10,12,14,16):sign_fixture(process,x)
        sign_fixture(process,18,material='crafting_table')
        side=sign_edit(process,a,10,2,'SignAllowed')
        check(side==1 and network(process,log,'SignAllowed')==(1,0),'Native front sign edit registers actual chest network')
        check(query(process,log,'qa-sign 10 80 1','QA SIGN 10 80 1 ').endswith('[ChestLink]|SignAllowed'),'Native sign text committed unchanged')
        sign_edit(process,a,12,2,'SignLateVeto')
        check('QA LATE VETO SignLateVeto' in log.read_text(errors='replace'),'Test plugin late veto actually ran')
        veto=network(process,log,'SignLateVeto')
        sign_edit(process,a,14,2,'SignLateRewrite')
        check('QA LATE REWRITE SignLateRewrite' in log.read_text(errors='replace'),'Test plugin late rewrite actually ran')
        rewrite=network(process,log,'SignLateRewrite')
        check(query(process,log,'qa-sign 14 80 1','QA SIGN 14 80 1 ').endswith('[ChestLink]|ChangedByPlugin'),'Actual final sign differs from original submitted text')
        if baseline:
            check(veto==(1,0) and rewrite==(1,0),'REPRODUCED exact Alpha.23 stale captured sign registrations despite late veto and changed text')
            print('QA COMPLETE SIGN_BASELINE_REPRODUCTION',flush=True);return
        check(veto is None,'Late-cancelled real sign cannot create network')
        check(rewrite is None and network(process,log,'ChangedByPlugin') is None,'Late-rewritten real sign cannot create either network automatically')
        cmd(process,'item replace block 16 80 2 container.0 with minecraft:diamond 1')
        sign_edit(process,a,16,2,'SignOccupied')
        check(network(process,log,'SignOccupied') is None and stock(process,log,16,80,2,'diamond')==1,'Occupied chest registration refused and exact raw item retained')
        sign_edit(process,a,18,2,'SignCraft','[AutoCraft]')
        check(network(process,log,'SignCraft')==(1,0),'Native AutoCraft sign registers crafting table')
        # Both endpoints of the sign must be authorized. Chest at x6 is in
        # use-only WorldGuard region, attached sign at x7 is outside it.
        cmd(process,'setblock 6 80 3 chest')
        cmd(process,'setblock 7 80 3 oak_wall_sign[facing=east]')
        tp(process,a,8.5,3.5)
        n=len(a.sign_editors);a.right_click(7,80,3)
        wait(lambda:len(a.sign_editors)>n,'outside region sign editor did not open')
        a.update_sign(7,80,3,['[ChestLink]','SignDeniedBuild','',''],a.sign_editors[-1][1]);time.sleep(.6)
        check(network(process,log,'SignDeniedBuild') is None,'Real sign cannot link use-only region chest lacking BUILD')
        # A task scheduled before production's next-tick task may remove the
        # physical sign or move the player out of range after native editing.
        sign_fixture(process,28)
        sign_edit(process,a,28,2,'SignLateRemoved')
        check('QA SIGN REMOVED SignLateRemoved' in log.read_text(errors='replace') and network(process,log,'SignLateRemoved') is None,'Removed sign before deferred registration cannot link its old target')
        sign_fixture(process,30)
        sign_edit(process,a,30,2,'SignLateTeleport')
        check('QA SIGN TELEPORTED SignLateTeleport' in log.read_text(errors='replace') and network(process,log,'SignLateTeleport') is None,'Player moved out of range before deferred registration cannot link')
        # Actual survival/creative hand interactions on new chests.
        for x in (6,20,22,24,26):cmd(process,f'setblock {x} 80 2 chest')
        cmd(process,'gamemode survival QAOwning')
        tag_link(process,log,a,20,'TagSurvival')
        check(network(process,log,'TagSurvival')==(1,0) and tag_count(process,log,a)==1,'Successful survival tag consumes exactly one of two')
        cmd(process,'item replace block 22 80 2 container.0 with minecraft:diamond 1')
        tag_link(process,log,a,22,'TagOccupied')
        check(network(process,log,'TagOccupied') is None and tag_count(process,log,a)==2 and stock(process,log,22,80,2,'diamond')==1,'Failed occupied survival tag consumes nothing and retains raw item')
        tag_link(process,log,a,6,'TagDeniedBuild')
        check(network(process,log,'TagDeniedBuild') is None and tag_count(process,log,a)==2,'Use-only WorldGuard denial consumes no tag')
        cmd(process,'gamemode creative QAOwning')
        tag_link(process,log,a,24,'TagCreative')
        check(network(process,log,'TagCreative')==(1,0) and tag_count(process,log,a)==2,'Successful creative tag consumes nothing')
        config=work/'plugins/EXA-ChestFlow/config.yml'
        config.write_text(config.read_text().replace('consume-name-tags: true','consume-name-tags: false'))
        cmd(process,'chestflow reload')
        cmd(process,'gamemode survival QAOwning')
        tag_link(process,log,a,26,'TagNoConsume')
        check(network(process,log,'TagNoConsume')==(1,0) and tag_count(process,log,a)==2,'Disabled consumption setting retains both tags in survival')
        # New preformed pair: feature disabled must not consume a tag, enabling
        # permits the same explicit interaction to attach both halves.
        tp(process,a,34.5,.5);cmd(process,'fill 33 79 -2 39 79 5 stone')
        pairs['pair'](process,log,34)
        tag_link(process,log,a,34,'TagPairDisabled')
        check(network(process,log,'TagPairDisabled') is None and tag_count(process,log,a)==2,'Pair disabled refuses actual tag without consumption')
        config.write_text(config.read_text().replace('consume-name-tags: false','consume-name-tags: true').replace('double-chests: false','double-chests: true'))
        cmd(process,'chestflow reload')
        tag_link(process,log,a,34,'TagPairAllowed')
        check(network(process,log,'TagPairAllowed')==(2,0) and tag_count(process,log,a)==1,'Successful survival double-chest tag attaches both halves and consumes one tag')
        cmd(process,'gamemode creative QAOwning');cmd(process,'clear QAOwning minecraft:name_tag')
        pairs['pair'](process,log,37)
        cmd(process,'setblock 37 80 1 oak_wall_sign[facing=north]')
        sign_edit(process,a,37,2,'SignPairAllowed')
        check(network(process,log,'SignPairAllowed')==(2,0),'Native sign opt-in double-chest registration attaches both halves')
        print('QA COMPLETE SIGN_CLIENT',flush=True)
    finally:
        if a:a.close()
        if b:b.close()

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25595)
    parser.add_argument('--expect-vulnerable',action='store_true')
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA or digest(args.worldguard)!=fixtures['WG_SHA'] or digest(args.worldedit)!=fixtures['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-sign-qa-'))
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
motd=Isolated ChestFlow Sign QA
""")
    java=str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
    log=work/'scenario.log'
    with log.open('wb') as out:
        process=subprocess.Popen([java,'-Dchestflow.qa.phase=sign-client','-Dterminal.jline=false',
                                  '-Dterminal.ansi=false','-Xms512M','-Xmx1500M','-jar','paper.jar','--nogui'],
                                 cwd=work,stdin=subprocess.PIPE,stdout=out,stderr=subprocess.STDOUT)
        try:scenario(process,log,args.port,work,args.expect_vulnerable)
        finally:
            if process.poll() is None:
                try:process.stdin.write(b'stop\n');process.stdin.flush()
                except BrokenPipeError:pass
                try:process.wait(25)
                except subprocess.TimeoutExpired:process.terminate();process.wait(10)
        if process.returncode:raise RuntimeError(f'Server exited with code {process.returncode}; inspect {log}')
        if (plugins/'EXA-ChestFlow/state.running').exists():raise RuntimeError('Clean shutdown marker persisted unexpectedly')
if __name__=='__main__':main()
