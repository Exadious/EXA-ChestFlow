#!/usr/bin/env python3
"""Actual native-player containment after an observed write fault and dirty restart."""
import argparse
import os
from pathlib import Path
import runpy
import shutil
import tempfile
import zipfile
from qa_protocol_777 import Client

fixtures=runpy.run_path(str(Path(__file__).with_name('client-protection-qa.py')))
pairs=runpy.run_path(str(Path(__file__).with_name('double-client-qa.py')))
recovery=runpy.run_path(str(Path(__file__).with_name('recovery-inspect-qa.py')))
check,wait,cmd,send,digest=(fixtures[n] for n in ('check','wait','cmd','send','digest'))
query,title=(pairs[n] for n in ('query','title'))
run_server,stop,report=(recovery[n] for n in ('run_server','stop','report'))
PAPER_SHA=pairs['PAPER_SHA']
REASON='ChestFlow recovery maintenance: the server administrator must reconcile data before player access.'

def refused(port,name):
    a=Client(name,port)
    try:
        wait(lambda:a.stop.is_set(),'quarantined player login was not refused',15)
        return not a.ready.is_set() and a.error is not None and REASON.encode().hex() in a.error
    finally:a.close()

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25603)
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA:parser.error('Pinned runtime digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-lockdown-client-'))
    print('Disposable run and full log:',work,flush=True)
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    shutil.copy2(args.paper_runtime/'paper.jar',work)
    for folder in ('cache','libraries','versions'):shutil.copytree(args.paper_runtime/folder,work/folder)
    plugins=work/'plugins';data=plugins/'EXA-ChestFlow';data.mkdir(parents=True)
    for jar in (args.plugin,args.qa_jar):shutil.copy2(jar,plugins)
    with zipfile.ZipFile(args.plugin) as jar:config=jar.read('config.yml').decode()
    check('lockdown-player-logins: false' in config,'New containment feature is opt-in by default')
    (data/'config.yml').write_text(config.replace('lockdown-player-logins: false','lockdown-player-logins: true'))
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
motd=Isolated ChestFlow lockdown QA
""")
    state=data/'state.yml';marker=data/'state.running'
    log=work/'before.log';p=run_server(work,'lockdown-client',log);a=b=None
    try:
        wait(lambda:'QA READY LOCKDOWN_CLIENT' in log.read_text(errors='replace'),'lockdown harness not ready',90)
        a=Client('QAOwning',args.port);b=Client('QAVisitor',args.port)
        wait(lambda:a.ready.is_set() and b.ready.is_set(),'healthy native players not joined',30)
        check(a.ready.is_set() and b.ready.is_set(),'Opted-in maintenance does not restrict a healthy server')
        cmd(p,'op QAVisitor');cmd(p,'fill 7 79 -2 14 79 5 stone')
        fixtures['tp'](p,a,10.5,.5);fixtures['tp'](p,b,12.5,.5)
        query(p,log,'qa-lockdown-seed','QA LOCKDOWN SEEDED')
        original=(digest(state),digest(marker))
        send(a,'cl open LockdownVault');send(b,'cl open QAOwning:LockdownVault')
        wait(lambda:title(a,'ChestFlow | LockdownVault') and title(b,'ChestFlow | LockdownVault'),'native test inventories not open',10)
        check(title(a,'ChestFlow | LockdownVault') and title(b,'ChestFlow | LockdownVault'),'Regular owner and operator member can both use healthy storage')
        query(p,log,'qa-lockdown-fault','QA LOCKDOWN FAULT OBSERVED')
        wait(lambda:a.stop.is_set() and b.stop.is_set(),'real connected players not disconnected from faulted server',15)
        content=log.read_text(errors='replace')
        check(REASON in content and 'ChestFlow persistence fault' in content,'Real observed write failure disconnects both connected players with recovery message')
        a.close();b.close();a=b=None
        check(refused(args.port,'QAOwning'),'Regular player cannot rejoin after live writer fault')
        check(refused(args.port,'QAVisitor'),'Operator cannot bypass opted-in recovery login lockdown')
        groups=report(p,log,'chestflow recovery list')
        check('LockdownVault' in groups and 'items=16' in groups,'Local console read-only inventory inspection remains available')
        check((digest(state),digest(marker))==original and (data/'qa-write-blocker').read_text()=='untouched blocker','Fault and all refused logins preserve exact previous state and dirty marker')
        print('QA COMPLETE LOCKDOWN_LIVE',flush=True)
    finally:
        if a:a.close()
        if b:b.close()
        stop(p)
    check((digest(state),digest(marker))==original,'Shutdown of faulted instance preserves previous snapshot and dirty marker')
    log=work/'after.log';p=run_server(work,'lockdown-client',log)
    try:
        wait(lambda:'QA READY LOCKDOWN_CLIENT' in log.read_text(errors='replace'),'dirty restart not ready',90)
        check('ChestFlow quarantine:' in log.read_text(errors='replace'),'Dirty startup recognizes prior unclean session')
        check(refused(args.port,'QAOwning'),'Regular player refused before entering play on dirty restart')
        check(refused(args.port,'QAVisitor'),'Operator refused before entering play on dirty restart')
        groups=report(p,log,'chestflow recovery list')
        check('LockdownVault' in groups and 'items=16' in groups,'Local console recovery still available with identical durable stock')
        check((digest(state),digest(marker))==original,'Dirty restart and refused logins do not mutate plugin data or marker')
        print('QA COMPLETE LOCKDOWN_RESTART',flush=True)
    finally:stop(p)
    check((digest(state),digest(marker))==original,'Quarantined restart shutdown retains previous durable bytes')

if __name__=='__main__':main()
