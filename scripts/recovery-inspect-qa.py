#!/usr/bin/env python3
"""Real Paper recovery report, dirty-start read-only and native player denial."""
import argparse, os, re, runpy, shutil, subprocess, tempfile, time
from pathlib import Path
from qa_protocol_777 import Client

fixtures=runpy.run_path(str(Path(__file__).with_name('client-protection-qa.py')))
pairs=runpy.run_path(str(Path(__file__).with_name('double-client-qa.py')))
check,wait,cmd,send,contains,digest=(fixtures[n] for n in ('check','wait','cmd','send','contains','digest'))
query=pairs['query']; PAPER_SHA=pairs['PAPER_SHA']
NET='4259f351-4d15-445b-bccc-666666666690'
CRAFT='4259f351-4d15-445b-bccc-666666666692'

def run_server(work,phase,log):
    java=str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
    with log.open('wb') as out:
        return subprocess.Popen([java,f'-Dchestflow.qa.phase={phase}','-Dterminal.jline=false','-Dterminal.ansi=false','-Xms512M','-Xmx1500M','-jar','paper.jar','--nogui'],cwd=work,stdin=subprocess.PIPE,stdout=out,stderr=subprocess.STDOUT)

def stop(process):
    if process.poll() is None:
        try:process.stdin.write(b'stop\n');process.stdin.flush()
        except BrokenPipeError:pass
        try:process.wait(30)
        except subprocess.TimeoutExpired:process.terminate();process.wait(10)
    if process.returncode:raise RuntimeError('Unexpected server exit '+str(process.returncode))

def report(process,log,command,end='A clean-looking report does not prove item conservation.'):
    offset=log.stat().st_size;cmd(process,command,.15)
    wait(lambda:end in log.read_bytes()[offset:].decode(errors='replace'),'recovery report not completed')
    return log.read_bytes()[offset:].decode(errors='replace')

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25597)
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA:parser.error('Pinned Paper runtime digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-recovery-qa-'))
    print('Disposable run and full log:',work,flush=True)
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    shutil.copy2(args.paper_runtime/'paper.jar',work)
    for folder in ('cache','libraries','versions'):shutil.copytree(args.paper_runtime/folder,work/folder)
    plugins=work/'plugins';plugins.mkdir()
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
view-distance=3
simulation-distance=3
max-players=2
motd=Isolated ChestFlow recovery QA
""")
    seedlog=work/'seed.log';seed=run_server(work,'recovery-seed',seedlog)
    try:
        wait(lambda:'QA READY RECOVERY_SEED' in seedlog.read_text(errors='replace'),'fixture not durably seeded',90)
        check('Recovery inspection is available only in quarantine.' in seedlog.read_text(errors='replace'),'Normal startup does not expose recovery inspection')
    finally:
        if seed.poll() is None:seed.kill();seed.wait(20)
    state=plugins/'EXA-ChestFlow/state.yml';marker=plugins/'EXA-ChestFlow/state.running'
    original=(digest(state),digest(marker))
    check(marker.exists(),'Actual abrupt stop retains dirty-run marker')
    log=work/'inspect.log';p=run_server(work,'recovery-inspect',log);a=None
    try:
        wait(lambda:'QA READY RECOVERY_INSPECT' in log.read_text(errors='replace'),'quarantined restart not ready',90)
        def snapshot():return query(p,log,'qa-recovery-state','QA RECOVERY STATE ').split()[-5:]
        check(snapshot()==['true','false','true','5','13'],'Dirty startup preserves exact virtual/raw stock, loot table and unloaded chunk')
        groups=report(p,log,'chestflow recovery list')
        check('Recovery groups: 2; page 1/1' in groups and NET in groups and CRAFT in groups and 'pages=2 slots=1 items=13' in groups,'Console lists stable group IDs and virtual item totals without opening storage')
        page1=report(p,log,'chestflow recovery inspect '+NET+' 1')
        page2=report(p,log,'chestflow recovery inspect '+NET+' 2')
        combined=page1+page2
        check('nodes=32 page 1/2' in page1 and 'nodes=32 page 2/2' in page2,'Node report paginates exact 32 known nodes into bounded pages')
        check('RAW_ITEMS slots=1 items=5' in combined and 'RAW_EMPTY' in combined and 'LOCKED' in combined and 'TYPE_MISMATCH STONE' in combined,'Reports raw items, empty nodes, locks and changed material')
        check('LOOT_TABLE_NOT_INSPECTED' in combined and 'CHUNK_UNLOADED' in combined and 'WORLD_MISSING' in combined and 'OUT_OF_BOUNDS' in combined,'Reports loot and every unresolved node without guessing or loading')
        check('CRAFTING_TABLE' in report(p,log,'chestflow recovery inspect '+CRAFT),'Crafting nodes inspected without treating ghost recipes as physical items')
        check('Invalid page: use 1–2' in report(p,log,'chestflow recovery inspect '+NET+' 3'),'Out-of-range page rejected without altering state')
        a=Client('QAOwning',args.port)
        wait(lambda:a.ready.is_set(),'native player not joined',30)
        before=len(a.chats);send(a,'chestflow recovery list')
        check(contains(a,"You don't have permission",before) and not contains(a,'Recovery Fixture',before),'Actual player receives no private recovery inventory data')
        cmd(p,'op QAOwning')
        before=len(a.chats);send(a,'chestflow recovery inspect '+NET)
        check(contains(a,"You don't have permission",before) and not contains(a,'Recovery Fixture',before),'Even actual operator player cannot access local-console-only recovery inspection')
        cmd(p,'deop QAOwning')
        check(snapshot()==['true','false','true','5','13'],'Inspection leaves quarantine, chunk, loot table and both inventories unchanged')
        check((digest(state),digest(marker))==original,'State and dirty marker bytes unchanged during inspection')
        print('QA COMPLETE RECOVERY_INSPECT',flush=True)
    finally:
        if a:a.close()
        stop(p)
    check((digest(state),digest(marker))==original,'State and marker remain byte-identical after quarantined shutdown')

if __name__=='__main__':main()
