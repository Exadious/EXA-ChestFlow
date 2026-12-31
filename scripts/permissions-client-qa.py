#!/usr/bin/env python3
"""Real two-client permission and limit tests, isolated Paper only."""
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

fixtures = runpy.run_path(str(Path(__file__).with_name('client-protection-qa.py')))
check, wait, cmd, send, contains, tp, open_count = (fixtures[n] for n in ('check','wait','cmd','send','contains','tp','open_count'))
digest=fixtures['digest']
PAPER_SHA='4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80'

def title(client,name):
    return any(t[0]=='open' and t[1]==client.screen and name.encode() in bytes.fromhex(t[2])
               for t in reversed(client.history) if t[0]=='open')

def click(client,slot,expected):
    old=open_count(client);client.left_click(slot)
    wait(lambda:open_count(client)>old and title(client,expected) and client.screen in client.state_ids,
         'expected screen: '+expected)

def scenario(process,log,port):
    a=b=None
    try:
        wait(lambda:'QA READY PERMISSION_CLIENT' in log.read_text(errors='replace'),'permission harness ready',90)
        a=Client('QAOwning',port);b=Client('QAVisitor',port)
        wait(lambda:a.ready.is_set() and b.ready.is_set(),'both native clients joined',30)
        time.sleep(1)
        def perm(client,node,value):
            before=log.stat().st_size
            cmd(process,f'qa-perm {client.name} {node} {value}')
            wait(lambda:f'QA PERMISSION {client.name} {node} {value}' in log.read_bytes()[before:].decode(errors='replace'),
                 'permission was not applied')
        def link(client,alias,name,x,z=2,success=True):
            tp(process,client,x+.5,z-1.5)
            base=len(client.chats)
            send(client,f'{alias} add {name}')
            check(contains(client,'Right-click',base),'Native protected setup requests block for '+name)
            client.right_click(x,80,z);time.sleep(.6)
            if success:
                check(contains(client,'Linked',base),f'{client.name} links {alias} {name}')
            else:
                check(contains(client,'Network limit reached',base) and not contains(client,'Linked',base),
                      f'{client.name} is denied a new {alias} network beyond its limit')
        cmd(process,'fill 7 79 0 25 79 6 stone')
        for x in (8,10,12,14,20,22):cmd(process,f'setblock {x} 80 2 chest')
        for x in (16,18,24):cmd(process,f'setblock {x} 80 2 crafting_table')
        link(a,'cl','_fur_input',8)
        link(a,'cl','i_cobblestone',10,success=False)
        perm(a,'chestflow.limit.chestlink.3','true');perm(a,'chestflow.limit.chestlink.2','true')
        perm(a,'chestflow.limit.chestlink.5','false')
        link(a,'cl','i_cobblestone',10)
        link(a,'cl','__sort',12)
        link(a,'cl','Fourth',14,success=False)
        link(a,'cl','_fur_input',14)
        link(b,'cl','VisitorOwn',20)
        link(b,'cl','VisitorDenied',22,success=False)
        base=len(a.chats);send(a,'cl list')
        check(all(contains(a,x,base) for x in ('__sort','_fur_input','i_cobblestone')) and not contains(a,'Fourth',base) and not contains(a,'VisitorOwn',base),'Highest granted numeric chest limit overrides configured default; false higher node ignored, owner counts separate and existing network relink allowed')
        perm(a,'chestflow.chestlink.remote','false')
        nb=open_count(a)
        send(a,'cl open __sort');send(a,'cl pages __sort')
        check(open_count(a)==nb,'Remote open and page command deny access')
        send(a,'cl menu');wait(lambda:title(a,'ChestFlow networks') and a.screen in a.state_ids,'browse screen not open')
        data=a.content
        indexes=[data.find(x) for x in (b'__sort',b'_fur_input',b'i_cobblestone')]
        check(-1 not in indexes and indexes==sorted(indexes) and b'local only' in data,'Actual network menu alphabetical ordering and local-only label')
        nb=open_count(a);a.left_click(0);time.sleep(.6)
        check(open_count(a)==nb and title(a,'ChestFlow networks'),'Browse click cannot bypass disabled remote permission')
        a.close_screen();tp(process,a,12.5,.5);a.right_click(12,80,2)
        wait(lambda:title(a,'ChestFlow | __sort'),'local opening blocked')
        check(title(a,'ChestFlow | __sort'),'Remote-denied owner may still physically open linked chest')
        a.close_screen()
        perm(a,'chestflow.chestlink.remote','true')
        send(a,'cl menu');wait(lambda:title(a,'ChestFlow networks') and a.screen in a.state_ids,'menu did not reopen')
        click(a,0,'ChestFlow | __sort')
        check(title(a,'ChestFlow | __sort'),'Authorized remote menu opens selected exact storage')
        perm(a,'chestflow.chestlink.remote','false')
        wait(lambda:a.screen is None,'remote view remained open after permission removal')
        check(a.screen is None,'Previously opened remote storage closes when permission revoked')
        tp(process,a,12.5,.5);a.sneak(True);time.sleep(.3);a.right_click(12,80,2);a.sneak(False)
        wait(lambda:title(a,'Manage | __sort') and a.screen in a.state_ids,'local owner management unavailable')
        click(a,16,'ChestFlow | __sort pages');click(a,0,'ChestFlow | __sort')
        check(title(a,'ChestFlow | __sort'),'Physical owner retains local management and storage-page route without remote permission')
        a.close_screen()
        perm(a,'chestflow.chestlink.remote','true')
        send(a,'cl pages __sort');wait(lambda:title(a,'ChestFlow | __sort pages'),'remote page menu not open')
        perm(a,'chestflow.chestlink.remote','false');wait(lambda:a.screen is None,'remote page menu not closed')
        check(a.screen is None,'Remote page selector closes when remote right revoked')
        perm(a,'chestflow.chestlink.remote','true')
        send(a,'cl menu');wait(lambda:title(a,'ChestFlow networks') and a.screen in a.state_ids,'browse menu not open')
        perm(a,'chestflow.chestlink.menu','false');a.left_click(0);wait(lambda:a.screen is None,'menu right revoked but click not closed')
        check(a.screen is None,'Open browsing view cannot open storage after menu permission revoked')
        perm(a,'chestflow.chestlink.menu','unset')
        link(a,'ac','CraftOne',16)
        link(a,'ac','CraftTwo',18,success=False)
        perm(a,'chestflow.limit.autocraft.2','true')
        link(a,'ac','CraftTwo',18)
        link(a,'ac','CraftThird',24,success=False)
        base=len(a.chats);send(a,'ac list')
        check(contains(a,'CraftOne',base) and contains(a,'CraftTwo',base) and not contains(a,'CraftThird',base),'Actual per-player AutoCraft permission overrides configured limit independently of chest limit')
        perm(a,'chestflow.autocraft.remote','false')
        send(a,'ac menu');wait(lambda:title(a,'ChestFlow crafting') and a.screen in a.state_ids,'craft browse not open')
        nb=open_count(a);a.left_click(0);time.sleep(.5)
        check(open_count(a)==nb and title(a,'ChestFlow crafting'),'Craft menu cannot bypass disabled remote right')
        a.close_screen();tp(process,a,16.5,.5);a.right_click(16,80,2)
        wait(lambda:title(a,'Recipe | CraftOne'),'local recipe unavailable')
        check(title(a,'Recipe | CraftOne'),'Local recipe remains available without remote permission')
        a.close_screen();perm(a,'chestflow.autocraft.remote','true')
        send(a,'ac open CraftOne');wait(lambda:title(a,'Recipe | CraftOne'),'remote recipe failed')
        perm(a,'chestflow.autocraft.remote','false');wait(lambda:a.screen is None,'remote recipe remained open')
        check(a.screen is None,'Previously remote recipe closes on permission revoke')
        check(not a.error and not b.error,'Both native QA clients retained connections')
        print('QA COMPLETE PERMISSION_CLIENT',flush=True)
    finally:
        if a:a.close()
        if b:b.close()

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):
        parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25589);args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA or digest(args.worldguard)!=fixtures['WG_SHA'] or digest(args.worldedit)!=fixtures['WE_SHA']:
        parser.error('Pinned runtime/protection digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-permission-qa-'))
    print('Disposable run and full log:',work,flush=True)
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    shutil.copy2(args.paper_runtime/'paper.jar',work)
    for folder in ('cache','libraries','versions'):shutil.copytree(args.paper_runtime/folder,work/folder)
    plugins=work/'plugins';(plugins/'bStats').mkdir(parents=True)
    (plugins/'bStats/config.yml').write_text('enabled: false\n')
    for jar in (args.plugin,args.qa_jar,args.worldguard,args.worldedit):shutil.copy2(jar,plugins)
    (plugins/'EXA-ChestFlow').mkdir()
    with zipfile.ZipFile(args.plugin) as jar:config=jar.read('config.yml').decode()
    config=config.replace('  chestlink: -1','  chestlink: 1').replace('  autocraft: -1','  autocraft: 1')
    (plugins/'EXA-ChestFlow/config.yml').write_text(config)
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
motd=Isolated ChestFlow Permission QA
""")
    java=str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
    log=work/'scenario.log'
    with log.open('wb') as out:
        process=subprocess.Popen([java,'-Dchestflow.qa.phase=permission-client','-Dterminal.jline=false',
                                  '-Dterminal.ansi=false','-Xms512M','-Xmx1500M','-jar','paper.jar','--nogui'],
                                 cwd=work,stdin=subprocess.PIPE,stdout=out,stderr=subprocess.STDOUT)
        try:scenario(process,log,args.port)
        finally:
            if process.poll() is None:
                try:process.stdin.write(b'stop\n');process.stdin.flush()
                except BrokenPipeError:pass
                try:process.wait(25)
                except subprocess.TimeoutExpired:process.terminate();process.wait(10)
        if process.returncode:raise RuntimeError(f'Server exited with code {process.returncode}; inspect {log}')
        if (plugins/'EXA-ChestFlow/state.running').exists():raise RuntimeError('Clean shutdown marker persisted unexpectedly')
if __name__=='__main__':main()
