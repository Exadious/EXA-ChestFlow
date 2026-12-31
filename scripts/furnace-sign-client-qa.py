#!/usr/bin/env python3
"""Native furnace sign authorization, late edit checks, smelting and XP restart."""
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
check,wait,cmd,send,contains,tp,digest=(fixtures[n] for n in ('check','wait','cmd','send','contains','tp','digest'))
network,title=(pairs[n] for n in ('network','title'))
state,xp,link,deposit,grant=(furnace[n] for n in ('state','xp','link','deposit','grant'))
run_server,stop=(recovery[n] for n in ('run_server','stop'))
PAPER_SHA=pairs['PAPER_SHA']

def facility(p,x,z=2,material='furnace'):
    cmd(p,f'setblock {x} 80 {z} {material}')
    cmd(p,f'setblock {x} 80 {z-1} oak_wall_sign[facing=north]')

def edit(p,client,x,z,role,group,last='',east=False):
    sx,sz=(x+1,z) if east else (x,z-1)
    if east:tp(p,client,x+2.5,z+.5)
    else:tp(p,client,x+.5,z-2.5)
    before=len(client.sign_editors);client.right_click(sx,80,sz)
    wait(lambda:len(client.sign_editors)>before,'native furnace sign editor did not open',10)
    packed=((sx&0x3ffffff)<<38)|((sz&0x3ffffff)<<12)|80
    seen,side=client.sign_editors[-1]
    if seen!=packed:raise AssertionError('unexpected sign editor target')
    base=len(client.chats)
    client.update_sign(sx,80,sz,['[FurnaceLink]',role,group,last],side);time.sleep(.7)
    return contains(client,'Furnace grant updated',base)

def start_clients(p,port,log):
    wait(lambda:'QA READY FURNACE_SIGN_CLIENT' in log.read_text(errors='replace'),'native furnace sign harness not ready',90)
    a=Client('QAOwning',port);b=Client('QAVisitor',port)
    wait(lambda:a.ready.is_set() and b.ready.is_set(),'native clients not joined',30)
    return a,b

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25604)
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA or digest(args.worldguard)!=fixtures['WG_SHA'] or digest(args.worldedit)!=fixtures['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-furnace-sign-'))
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
motd=Isolated ChestFlow Furnace Sign QA
""")
    log=work/'before.log';p=run_server(work,'furnace-sign-client',log);a=b=None
    try:
        a,b=start_clients(p,args.port,log)
        # The late-event QA teleport moves the owner +16 blocks from x20.5.
        # Extend the disposable platform through x40 so the native client
        # cannot be kicked for floating while the next deposits are verified.
        cmd(p,'fill 5 78 -2 40 79 6 stone')
        facility(p,10)
        for x,y,z in [(10,81,2),(11,80,2),(10,79,2)]:cmd(p,f'setblock {x} {y} {z} barrel')
        link(p,log,a,'SignOre',10,81,2);link(p,log,a,'SignFuel',11,80,2);link(p,log,a,'SignOutput',10,79,2)
        check(not edit(p,a,10,2,'other','SignOre') and state(p,log,10,80,2)[0]==0,'Unsupported furnace sign role refuses configuration')
        check(not edit(p,a,10,2,'fuel','SignFuel','extra') and state(p,log,10,80,2)[0]==0,'Extra unexpected sign line refuses configuration')
        check(not edit(p,a,10,2,'output','SignOre') and state(p,log,10,80,2)[0]==0,'Wrong adjacent role refuses configuration')
        check(not edit(p,b,10,2,'input','SignOre') and state(p,log,10,80,2)[0]==0,'Foreign actual editor cannot bind another owner group')
        conf=plugins/'EXA-ChestFlow/config.yml'
        config=conf.read_text();assert 'furnace-links: true' in config
        conf.write_text(config.replace('furnace-links: true','furnace-links: false'));cmd(p,'chestflow reload')
        check(not edit(p,a,10,2,'input','SignOre') and state(p,log,10,80,2)[0]==0,'Disabled furnace feature refuses valid sign')
        conf.write_text(config);cmd(p,'chestflow reload')
        # Outside sign and fuel node; actual furnace is in the build-denied use-only region.
        cmd(p,'setblock 6 80 4 furnace');cmd(p,'setblock 7 80 4 oak_wall_sign[facing=east]')
        cmd(p,'setblock 6 80 5 barrel');link(p,log,a,'DeniedFuel',6,80,5)
        check(not edit(p,a,6,4,'fuel','DeniedFuel',east=True) and state(p,log,6,80,4)[0]==0,'Sign outside WorldGuard cannot configure protected use-only furnace')
        # Test-only mock protection plugin invalidates actual submitted sign writes.
        for x,name in [(14,'FurnaceVeto'),(16,'FurnaceRewrite'),(18,'FurnaceRemoved'),(20,'FurnaceTeleport')]:
            facility(p,x);cmd(p,f'setblock {x} 81 2 barrel');link(p,log,a,name,x,81,2)
            result=edit(p,a,x,2,'input',name)
            log_text=log.read_text(errors='replace')
            prefix={'FurnaceVeto':'QA LATE VETO ','FurnaceRewrite':'QA LATE REWRITE ','FurnaceRemoved':'QA SIGN REMOVED ','FurnaceTeleport':'QA SIGN TELEPORTED '}[name]
            check(prefix+name in log_text and not result and state(p,log,x,80,2)[0]==0,'Deferred furnace sign refuses '+name)
        # Seed exact virtual stock before binding so the deposit assertion is
        # not racing the legitimately active furnace transfer.
        deposit(p,log,a,'SignOre','raw_gold',2);deposit(p,log,a,'SignFuel','coal',1)
        # Three explicit owner signs on the same physical furnace.
        for role,group,expected in [('input','SignOre',1),('fuel','SignFuel',2),('output','SignOutput',3)]:
            check(edit(p,a,10,2,role,group) and state(p,log,10,80,2)[0]==expected,'Real owner sign configures '+role+' grant')
        check(not edit(p,b,10,2,'input','SignOre') and state(p,log,10,80,2)[0]==3,'Foreign sign rewrite cannot replace owner grants')
        wait(lambda:network(p,log,'SignOutput','gold_ingot')==(1,2),'two real sign-configured smelts not routed',40)
        check(state(p,log,10,80,2)==(3,2,0,0,0) and xp(p,log,a)==(0,0),'Three sign grants automate two exact gold smelts and preserve unpaid native XP')
        # Removing the configuration sign is not a hidden revoke, while explicit command is.
        cmd(p,'setblock 10 80 1 air')
        check(state(p,log,10,80,2)[0]==3,'Removing instruction sign leaves persistent grants intact')
        grant(p,a,'off','SignOutput',10,80,2)
        grant(p,a,'off','SignOre',10,80,2);deposit(p,log,a,'SignOre','raw_gold',1);grant(p,a,'input','SignOre',10,80,2)
        wait(lambda:state(p,log,10,80,2)==(2,3,0,1,0),'third manual result not retained',30)
        check(network(p,log,'SignOutput','gold_ingot')==(1,2),'Output revoke retains third gold result and first two virtual ingots')
        print('QA COMPLETE FURNACE_SIGN_CLIENT',flush=True)
    finally:
        if a:a.close()
        if b:b.close()
        stop(p)
    check(not (plugins/'EXA-ChestFlow/state.running').exists(),'Normal furnace sign shutdown clears dirty marker')
    log=work/'after.log';p=run_server(work,'furnace-sign-client',log);a=b=None
    try:
        a,b=start_clients(p,args.port,log)
        check(state(p,log,10,80,2)==(2,3,0,1,0) and network(p,log,'SignOutput','gold_ingot')==(1,2),'Exact sign and command grants, recipe records and stored ingots persist through restart')
        # Native furnace XP spawns as ordinary world orbs. A second player must
        # not stand within pickup range: in one run the visitor legitimately
        # collected all three orbs despite the owner extracting the ingot.
        tp(p,b,30.5,.5);tp(p,a,10.5,.5)
        a.right_click(10,80,2);wait(lambda:a.screen is not None,'native furnace did not open after restart')
        a.shift_click(2);time.sleep(.5);a.close_screen()
        wait(lambda:xp(p,log,a)==(3,1),'native extraction did not award three accumulated XP',15)
        check(xp(p,log,b)==(0,0) and state(p,log,10,80,2)==(2,0,0,0,0) and network(p,log,'SignOutput','gold_ingot')==(1,2),'After restart real owner extraction pays exact XP once and conserves all three ingots')
        print('QA COMPLETE FURNACE_SIGN_RESTART',flush=True)
    finally:
        if a:a.close()
        if b:b.close()
        stop(p)
    check(not (plugins/'EXA-ChestFlow/state.running').exists(),'Restart test finishes with clean marker')

if __name__=='__main__':main()
