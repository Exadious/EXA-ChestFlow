#!/usr/bin/env python3
"""Real two-client network search, page controls and stale authorization checks."""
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
check,wait,cmd,send,contains,tp,digest,open_count=(fixtures[n] for n in ('check','wait','cmd','send','contains','tp','digest','open_count'))
query,title=(pairs[n] for n in ('query','title'))
PAPER_SHA=pairs['PAPER_SHA']

def screen(client,action,expected):
    prev=client.screen; action()
    wait(lambda:client.screen is not None and client.screen!=prev and title(client,expected) and client.screen in client.state_ids,'new inventory screen did not open: '+expected)
    wait(lambda:client.content is not None and any(t[0]=='content' and t[1]==client.screen for t in reversed(client.history)),'new inventory content not received')
    return client.content

def page(client,slot):
    return screen(client,lambda:client.left_click(slot),'ChestFlow networks')

def scenario(process,log,portnum,work):
    a=b=None
    try:
        wait(lambda:'QA READY BROWSE_CLIENT' in log.read_text(errors='replace'),'browse harness ready',90)
        a=Client('QAOwning',portnum);b=Client('QAVisitor',portnum)
        wait(lambda:a.ready.is_set() and b.ready.is_set(),'native clients logged in',30);time.sleep(1)
        query(process,log,'qa-browse-seed','QA BROWSE SEEDED')
        first=screen(a,lambda:send(a,'cl menu pAgEd RaCk'),'ChestFlow networks')
        names=[f'Paged Rack {i:02d}'.encode() for i in range(45)]
        ix=[first.find(n) for n in names]
        check(-1 not in ix and ix==sorted(ix),'Mixed-case multiword search displays first 45 matching groups alphabetically')
        check(all(n not in first for n in (b'Paged Rack 45',b'Paged Rack 46',b'Paged Rack Private',b'Unrelated',b'Paged Rack Craft')) and b'Next page' in first and b'Previous page' not in first,'First page excludes foreign private, nonmatching and wrong-kind groups')
        second=page(a,53)
        check(all(n in second for n in (b'Paged Rack 45',b'Paged Rack 46',b'QAVisitor: Paged Rack Public',b'Previous page',b'Page 2')) and b'Next page' not in second and b'Paged Rack 44' not in second,'Second page retains search, shows remaining three authorized entries and foreign owner label')
        check(b'Paged Rack Private' not in second and b'Unrelated' not in second and b'Paged Rack Craft' not in second,'Second page does not leak inaccessible/unrelated groups')
        # Foreign owner revokes the public grant after the first client has opened the page.
        start=len(b.chats);send(b,'cl public Paged Rack Public false')
        # Actual selection must recheck access even if the cached icon remains.
        before=open_count(a);a.left_click(2);time.sleep(.6)
        check(open_count(a)==before and title(a,'ChestFlow networks'),'Stale formerly public network icon cannot open after actual owner revokes access')
        first=page(a,45)
        check(b'Paged Rack 00' in first and b'Paged Rack 44' in first and b'Page 1' in first,'Previous page retains same search and ordering')
        second=page(a,53)
        check(b'Paged Rack Public' not in second and b'Paged Rack 45' in second and b'Paged Rack 46' in second,'Refreshed second page removes revoked foreign group')
        screen(a,lambda:a.left_click(1),'ChestFlow | Paged Rack 46')
        check(title(a,'ChestFlow | Paged Rack 46'),'Actual final-page slot opens the corresponding virtual storage, not first-page index')
        a.close_screen()
        empty=screen(a,lambda:send(a,'cl menu definitely-no-match'),'ChestFlow networks')
        check(b'Paged Rack' not in empty and b'Next page' not in empty and b'Previous page' not in empty and b'Page 1' in empty,'No-match search shows empty first page without navigation')
        a.close_screen()
        craft=screen(a,lambda:send(a,'ac menu pAgEd RaCk'),'ChestFlow crafting')
        check(b'Paged Rack Craft' in craft and b'Paged Rack 00' not in craft,'Native crafting search is separate from storage networks')
        screen(a,lambda:a.left_click(0),'Recipe | Paged Rack Craft')
        check(title(a,'Recipe | Paged Rack Craft'),'Found actual AutoCraft group opens native recipe editor')
        print('QA COMPLETE BROWSE_CLIENT',flush=True)
    finally:
        if a:a.close()
        if b:b.close()

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25596)
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA or digest(args.worldguard)!=fixtures['WG_SHA'] or digest(args.worldedit)!=fixtures['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-browse-qa-'))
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
motd=Isolated ChestFlow Browse QA
""")
    java=str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
    log=work/'scenario.log'
    with log.open('wb') as out:
        process=subprocess.Popen([java,'-Dchestflow.qa.phase=browse-client','-Dterminal.jline=false',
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
