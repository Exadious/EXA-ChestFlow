#!/usr/bin/env python3
"""Actual native-player migration authorization, preview ownership and pair access."""
import argparse
import json
import os
from pathlib import Path
import runpy
import shutil
import tempfile
import time
from qa_protocol_777 import Client

fixtures=runpy.run_path(str(Path(__file__).with_name('client-protection-qa.py')))
pairs=runpy.run_path(str(Path(__file__).with_name('double-client-qa.py')))
recovery=runpy.run_path(str(Path(__file__).with_name('recovery-inspect-qa.py')))
check,wait,cmd,send,contains,tp,open_count,digest,item_count=(fixtures[n] for n in ('check','wait','cmd','send','contains','tp','open_count','digest','item_count'))
pair,title,query=(pairs[n] for n in ('pair','title','query'))
run_server,stop=(recovery[n] for n in ('run_server','stop'))
PAPER_SHA=pairs['PAPER_SHA']
OWNER_UUID='c0136c95-fd10-36b9-b14f-0d5454b95692'

def source_text(x):
    def loc(x):
        return {'==':'LocationInfo','Location':{'==':'org.bukkit.Location','world':'world','x':float(x),'y':80.0,'z':2.0,'yaw':0.0,'pitch':0.0}}
    # JSON is a valid subset of YAML. No old implementation is used.
    chest={'==':'ChestLinkStorage','inventoryName':'MigratedPair','playerUUID':OWNER_UUID,'isPublic':False,
           'members':[],'sortMethod':'OFF','inventory':[{'==':'org.bukkit.inventory.ItemStack','v':2230,'type':'DIAMOND','amount':17}],
           'locationInfo':[loc(x),loc(x+1)]}
    return json.dumps({'chests++':{'==':'ConfigStorage','chests':{OWNER_UUID:{'MigratedPair':chest}}}},indent=2)+'\n'

def clients(port):
    a=Client('QAOwning',port);b=Client('QAVisitor',port)
    wait(lambda:a.ready.is_set() and b.ready.is_set(),'native migration clients not joined',30)
    return a,b

def authorize(p,log,a):
    check(query(p,log,f'qa-perm {a.name} chestflow.admin.migrate true',f'QA PERMISSION {a.name} chestflow.admin.migrate true').endswith('effective=true'),
          f'Explicit test migration permission granted to non-operator {a.name}')

def send_expect(a,command,expected):
    start=len(a.chats);send(a,command)
    wait(lambda:contains(a,expected,start),f'Missing native response: {expected}',8)

def open_half(p,a,x):
    if a.screen is not None:a.close_screen()
    tp(p,a,x+.5,.5);a.right_click(x,80,2)
    wait(lambda:title(a,'ChestFlow | MigratedPair') and a.screen in a.state_ids,'native linked half did not open',10)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25602)
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA or digest(args.worldguard)!=fixtures['WG_SHA'] or digest(args.worldedit)!=fixtures['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-migration-client-'))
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
motd=Isolated ChestFlow migration QA
""")
    state=plugins/'EXA-ChestFlow/state.yml';legacy=plugins/'ChestsPlusPlus/data/storage.yml'
    log=work/'before.log';p=run_server(work,'permission-client',log);a=b=None
    try:
        wait(lambda:'QA READY PERMISSION_CLIENT' in log.read_text(errors='replace'),'migration harness not ready',90)
        a,b=clients(args.port)
        cmd(p,'fill 5 79 -2 14 79 5 stone')
        pair(p,log,6);pair(p,log,10,material='trapped_chest')
        conf=plugins/'EXA-ChestFlow/config.yml'
        config=conf.read_text();assert 'double-chests: false' in config
        conf.write_text(config.replace('double-chests: false','double-chests: true'))
        cmd(p,'chestflow reload')
        legacy.parent.mkdir(parents=True);legacy.write_text(source_text(6))
        before=digest(state) if state.exists() else None
        send_expect(a,'chestflow migrate',"You don't have permission")
        check(not state.exists() if before is None else digest(state)==before,'Unprivileged actual client cannot change target state')
        authorize(p,log,a);authorize(p,log,b)
        send_expect(a,'chestflow migrate','No build permission at legacy node')
        send_expect(a,'chestflow migrate confirm','a dry-run for this sender is required')
        check(not list((plugins/'EXA-ChestFlow').glob('legacy-*.yml')) and (digest(state) if state.exists() else None)==before,
              'Use-only denied half aborts both actual player preview and confirm without backup or state mutation')
        legacy.write_text(source_text(10));original=digest(legacy)
        send_expect(a,'chestflow migrate','No data changed')
        send_expect(b,'chestflow migrate confirm','a dry-run for this sender is required')
        check(not list((plugins/'EXA-ChestFlow').glob('legacy-*.yml')) and (digest(state) if state.exists() else None)==before,
              'Second privileged actual player cannot confirm first player preview')
        send_expect(a,'chestflow migrate confirm','Import completed.')
        backup=plugins/'EXA-ChestFlow'/('legacy-'+original+'.yml')
        check(backup.exists() and digest(backup)==original==digest(legacy),'Actual authorized owner import leaves source and archive byte-identical')
        open_half(p,a,10);open_half(p,a,11)
        check(title(a,'ChestFlow | MigratedPair'),'Both actual imported trapped halves open for recorded owner')
        n=open_count(b);tp(p,b,11.5,.5);b.right_click(11,80,2);time.sleep(.5)
        check(open_count(b)==n,'Other migration-privileged player cannot open private imported pair')
        a.shift_click(0);time.sleep(.5);a.close_screen()
        check(item_count(p,log,a)==17 and item_count(p,log,b)==0,'Real owner extracts exactly 17 imported diamonds, no foreign stock')
        open_half(p,a,10)
        # Native shift extraction may fill the last hotbar slot rather than the first.
        for slot in range(54,90):
            a.shift_click(slot);time.sleep(.12)
        a.close_screen()
        check(item_count(p,log,a)==0,'Real owner returns exact imported stack before restart')
        print('QA COMPLETE MIGRATION_CLIENT',flush=True)
    finally:
        if a:a.close()
        if b:b.close()
        stop(p)
    check(not (plugins/'EXA-ChestFlow/state.running').exists(),'Normal migration shutdown clears dirty marker')
    log=work/'after.log';p=run_server(work,'permission-client',log);a=b=None
    try:
        wait(lambda:'QA READY PERMISSION_CLIENT' in log.read_text(errors='replace'),'restart not ready',90)
        a,b=clients(args.port)
        open_half(p,a,11);a.shift_click(0);time.sleep(.5);a.close_screen()
        check(item_count(p,log,a)==17 and item_count(p,log,b)==0,'Exact stack and owner access persist after real Paper restart')
        n=open_count(b);tp(p,b,10.5,.5);b.right_click(10,80,2);time.sleep(.5)
        check(open_count(b)==n,'Private imported pair continues denying foreign player after restart')
        check(digest(backup)==original==digest(legacy),'Source checksum and original backup remain unchanged after restart')
        print('QA COMPLETE MIGRATION_CLIENT_RESTART',flush=True)
    finally:
        if a:a.close()
        if b:b.close()
        stop(p)

if __name__=='__main__':main()
