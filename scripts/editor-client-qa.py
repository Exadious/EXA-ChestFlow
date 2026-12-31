#!/usr/bin/env python3
"""Actual native recipe/filter ghost editor and metadata conservation regression; disposable Paper only."""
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

def title(client,name):
    return pairs['title'](client,name)
def view(process,log,client,material,slot=0):
    line=query(process,log,f'qa-view {client.name} {material} {slot}',f'QA VIEW {client.name} {material.upper()} ')
    return tuple(map(int,line.split()[-3:]))
def equip(process,log,client,material,amount,label='-'):
    query(process,log,f'qa-item {client.name} 1 {material} {amount} {label}',f'QA ITEM {client.name} 1')
def click(client,slot):
    client.left_click(slot);time.sleep(.35)
def hopper_menu(process,client,x):
    tp(process,client,x+.5,.5)
    client.sneak(True);time.sleep(.2);client.right_click(x,80,2);time.sleep(.5);client.sneak(False)
    wait(lambda:title(client,'ChestFlow | Hopper rules'),'native hopper editor not opened')
def filter_state(process,log,x):
    line=query(process,log,f'qa-filter {x} 80 2',f'QA FILTER {x} 80 2 ')
    return line.split(' ',5)[-1]
def link(process,log,client,kind,name,x):
    tp(process,client,x+.5,.5);base=len(client.chats)
    send(client,f'{kind} add {name}')
    if not contains(client,'Right-click',base):raise AssertionError('Expected guarded link command')
    client.right_click(x,80,2);time.sleep(.6)
    check(network(process,log,name)==(1,0),f'Native {kind} link registered {name}')
def port(process,client,kind,name,x,y,z):
    tp(process,client,x+.5,z-1.5);start=len(client.chats)
    send(client,f'{kind} port {name}');client.right_click(x,y,z);time.sleep(.5)
    check(contains(client,'Automation port authorized',start),f'Native {kind} port authorized {x},{y},{z}')
def rawitem(process,log,x,y,z,slot,material,amount,label='-'):
    query(process,log,f'qa-rawitem {x} {y} {z} {slot} {material} {amount} {label}',f'QA RAWITEM {x} {y} {z} {slot}')
def stockname(process,log,x,y,z,material,label):
    prefix=f'QA STOCKNAME {x} {y} {z} {material.upper()} {label} '
    return int(query(process,log,f'qa-stockname {x} {y} {z} {material} {label}',prefix).split()[-1])
def networkname(process,log,name,material,label):
    prefix=f'QA NETWORKNAME {name} {material.upper()} {label} '
    return int(query(process,log,f'qa-networkname {name} {material} {label}',prefix).split()[-1])
def scenario(process,log,portnum,work,baseline):
    a=b=None
    try:
        wait(lambda:'QA READY EDITOR_CLIENT' in log.read_text(errors='replace'),'editor harness ready',90)
        a=Client('QAOwning',portnum);b=Client('QAVisitor',portnum)
        wait(lambda:a.ready.is_set() and b.ready.is_set(),'native clients logged in',30);time.sleep(1)
        cmd(process,'fill 7 79 -2 23 79 5 stone')
        cmd(process,'setblock 10 80 2 hopper[facing=east]')
        cmd(process,'setblock 11 80 2 barrel')
        cmd(process,'setblock 14 80 2 crafting_table')
        cmd(process,'gamemode survival QAOwning');cmd(process,'gamemode survival QAVisitor')
        equip(process,log,a,'iron_ingot',3,'Allowed')
        hopper_menu(process,a,10);hopper_menu(process,b,10)
        check(view(process,log,a,'iron_ingot')==(0,3,0),'Native hopper editor initial three player sample items, empty cursor and ghost slot')
        click(a,55)
        initial_filter=view(process,log,a,'iron_ingot')
        if baseline:
            check(initial_filter==(0,3,0),'REPRODUCED Alpha.24 filter editor refuses actual own-inventory ordinary pickup')
            a.close_screen();b.close_screen()
        else:
            check(initial_filter==(3,0,0),'Actual filter editor permits ordinary player inventory pickup')
            click(a,0)
            check(view(process,log,a,'iron_ingot')==(3,0,1),'Ghost filter sample is copied as one without consuming any actual sample')
            a.special_click(0,0,2);time.sleep(.25);a.special_click(0,0,6);time.sleep(.25);a.special_click(55,0,6);time.sleep(.25)
            check(view(process,log,a,'iron_ingot')==(3,0,1),'Hotbar swap and collect-to-cursor cannot extract a ghost filter sample')
            a.shift_click(0);time.sleep(.25)
            check(view(process,log,a,'iron_ingot')==(3,0,0),'Intentional shift-clear removes only ghost rule')
            click(a,0)
            a.special_click(55,1,0);time.sleep(.3)
            check(view(process,log,a,'iron_ingot')==(2,1,1),'Ordinary bottom right-click places exactly one real item, ghost unaffected')
            click(a,55)
            check(view(process,log,a,'iron_ingot')==(0,3,1),'Real sample returns to player inventory, ghost retained')
            a.shift_click(55);time.sleep(.25)
            check(view(process,log,a,'iron_ingot')==(0,3,1),'Bottom shift transfer cannot move real samples into ghost inventory')
            click(a,22);wait(lambda:a.screen is None,'filter editor did not close on save')
            check(filter_state(process,log,10)=='1 IRON_INGOT:Allowed:false:false','Native save stores one exact custom-metadata allow rule')
            click(b,22);wait(lambda:b.screen is None,'stale concurrent filter editor did not close')
            check(filter_state(process,log,10)=='1 IRON_INGOT:Allowed:false:false','Stale second player save cannot replace newer rule')
            link(process,log,a,'cl','EditorFilterResult',11)
            port(process,a,'cl','EditorFilterResult',10,80,2)
            cmd(process,'setblock 10 81 2 chest')
            rawitem(process,log,10,81,2,0,'iron_ingot',3,'Allowed')
            rawitem(process,log,10,81,2,1,'iron_ingot',3,'Rejected')
            rawitem(process,log,10,81,2,2,'iron_ingot',2)
            time.sleep(4)
            check(networkname(process,log,'EditorFilterResult','iron_ingot','Allowed')==3 and networkname(process,log,'EditorFilterResult','iron_ingot','Rejected')==0 and networkname(process,log,'EditorFilterResult','iron_ingot','-')==0,'Native exact metadata filter accepts only the sampled named item')
            check(stockname(process,log,10,81,2,'iron_ingot','Allowed')==0 and stockname(process,log,10,81,2,'iron_ingot','Rejected')==3 and stockname(process,log,10,81,2,'iron_ingot','-')==2,'Every rejected metadata variant remains in raw input')
            check(stock(process,log,10,80,2,'iron_ingot')==0 and view(process,log,a,'iron_ingot')[1]==3,'No raw hopper residue or sample loss/duplication; real player keeps three samples')
            # Exact deny wins even when an independently stored allow rule
            # matches the identical metadata. Configure via actual GUI mode.
            hopper_menu(process,a,10);click(a,55);click(a,1);click(a,10);click(a,55);click(a,22)
            wait(lambda:a.screen is None,'combined filter editor did not close')
            check(filter_state(process,log,10)=='2 IRON_INGOT:Allowed:false:false IRON_INGOT:Allowed:true:false','Actual filter mode cycle saves exact allow and deny rules')
            rawitem(process,log,10,81,2,3,'iron_ingot',2,'Allowed');time.sleep(3)
            check(networkname(process,log,'EditorFilterResult','iron_ingot','Allowed')==3 and stockname(process,log,10,81,2,'iron_ingot','Allowed')==2,'Exact deny takes precedence over matching allow in native routing')
            # Replace both ghosts with a material-family rule and verify native
            # routing from a different log type, leaving all rejected iron.
            equip(process,log,a,'oak_log',2)
            hopper_menu(process,a,10);a.shift_click(0);time.sleep(.25);a.shift_click(1);time.sleep(.25)
            click(a,55);click(a,0);click(a,9);click(a,9);click(a,55);click(a,22)
            wait(lambda:a.screen is None,'family filter editor did not close')
            check(filter_state(process,log,10)=='1 OAK_LOG:-:false:true','Actual mode cycling saves a log-family allow rule')
            rawitem(process,log,10,81,2,4,'spruce_log',3);rawitem(process,log,10,81,2,5,'oak_log',2);time.sleep(4)
            check(networkname(process,log,'EditorFilterResult','spruce_log','-')==3 and networkname(process,log,'EditorFilterResult','oak_log','-')==2,'Native family allow accepts both spruce and oak logs')
            check(stockname(process,log,10,81,2,'iron_ingot','Allowed')==2 and stockname(process,log,10,81,2,'iron_ingot','Rejected')==3 and stockname(process,log,10,81,2,'iron_ingot','-')==2 and view(process,log,a,'oak_log')[1]==2,'Seven rejected ingots and two real log samples remain intact')

        link(process,log,a,'ac','GuiRecipe',14)
        equip(process,log,a,'oak_log',4)
        tp(process,a,14.5,.5);a.right_click(14,80,2)
        wait(lambda:title(a,'Recipe | GuiRecipe'),'native recipe editor not opened')
        check(view(process,log,a,'oak_log')==(0,4,0),'Native recipe editor starts with four real player logs')
        click(a,55)
        picked=view(process,log,a,'oak_log')
        if baseline:
            check(picked==(0,4,0),'REPRODUCED Alpha.24 recipe editor refuses own-inventory ordinary pickup')
            print('QA COMPLETE EDITOR_BASELINE_REPRODUCTION',flush=True);return
        check(picked==(4,0,0),'Actual recipe editor permits ordinary own-inventory pickup')
        tp(process,b,14.5,.5);before=fixtures['open_count'](b);b.right_click(14,80,2);time.sleep(.5)
        check(fixtures['open_count'](b)==before,'Unrelated client cannot open owner recipe editor')
        query(process,log,'qa-perm QAVisitor chestflow.admin.bypass true','QA PERMISSION QAVisitor chestflow.admin.bypass true')
        b.right_click(14,80,2);wait(lambda:title(b,'Recipe | GuiRecipe'),'authorized test admin could not open recipe editor')

        click(a,0)
        check(view(process,log,a,'oak_log')==(4,0,1),'Ghost recipe copies one log and preserves entire real cursor')
        click(a,55)
        check(view(process,log,a,'oak_log')==(0,4,1),'Player returns all four real logs without clearing ghost')
        a.special_click(0,0,2);time.sleep(.3);a.special_click(0,0,6);time.sleep(.3)
        check(view(process,log,a,'oak_log')==(0,4,1),'Hotbar swap and double-click cannot modify or extract recipe ghost')
        click(a,22);wait(lambda:a.screen is None,'recipe editor did not close on valid save')
        check(query(process,log,'qa-recipe GuiRecipe','QA RECIPE GuiRecipe ').endswith('OAK_LOG:1'),'Native recipe save persists selected one-log ghost matrix')
        click(b,22);wait(lambda:b.screen is None,'stale concurrent recipe editor did not close')
        check(query(process,log,'qa-recipe GuiRecipe','QA RECIPE GuiRecipe ').endswith('OAK_LOG:1'),'Stale authorized concurrent recipe editor cannot overwrite newer recipe')
        query(process,log,'qa-perm QAVisitor chestflow.admin.bypass unset','QA PERMISSION QAVisitor chestflow.admin.bypass unset')

        cmd(process,'setblock 14 79 2 hopper[facing=down]')
        cmd(process,'setblock 14 78 2 stone')
        cmd(process,'setblock 15 80 2 chest')
        port(process,a,'ac','GuiRecipe',15,80,2);port(process,a,'ac','GuiRecipe',14,79,2)
        cmd(process,'item replace block 15 80 2 container.0 with minecraft:oak_log 2')
        time.sleep(3)
        check(stock(process,log,15,80,2,'oak_log')==0 and stock(process,log,14,79,2,'oak_planks')==8,'Actual scheduled crafting uses player-saved recipe: two logs become eight planks')
        check(view(process,log,a,'oak_log')[1]==4,'Player keeps original four real recipe samples')
        print('QA COMPLETE EDITOR_CLIENT',flush=True)
    finally:
        if a:a.close()
        if b:b.close()

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25596)
    parser.add_argument('--expect-vulnerable',action='store_true')
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    if digest(args.paper_runtime/'paper.jar')!=PAPER_SHA or digest(args.worldguard)!=fixtures['WG_SHA'] or digest(args.worldedit)!=fixtures['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    work=Path(tempfile.mkdtemp(prefix='chestflow-editor-qa-'))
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
motd=Isolated ChestFlow Editor QA
""")
    java=str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
    log=work/'scenario.log'
    with log.open('wb') as out:
        process=subprocess.Popen([java,'-Dchestflow.qa.phase=editor-client','-Dterminal.jline=false',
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
