#!/usr/bin/env python3
"""Native two-player access, creative/open GUI and idle-owner guard qualification."""
import argparse,os,runpy,time
from pathlib import Path
import yaml
f=runpy.run_path(str(Path(__file__).with_name('player-crash-qa.py')))
check,wait,cmd,send,contains,tp,digest,prepare,run_server,stop,client,item_count,open_count,open_vault=(f[n] for n in ('check','wait','cmd','send','contains','tp','digest','prepare','run_server','stop','client','item_count','open_count','open_vault'))
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for n in ('paper-runtime','plugin','worldguard','worldedit'):parser.add_argument('--'+n,required=True,type=Path)
    parser.add_argument('--port',default=25616,type=int);args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    prov=f['fixtures']
    if digest(args.paper_runtime/'paper.jar')!=f['PAPER_SHA'] or digest(args.worldguard)!=prov['WG_SHA'] or digest(args.worldedit)!=prov['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    work,data=prepare(args,'controlled-guards','native');state=data/'state.yml';receipt=data/'transfer-completion.last';pending=data/'transfer-intent.pending'
    properties=work/'server.properties';properties.write_text(properties.read_text().replace('max-players=1','max-players=2'))
    config=data/'config.yml';config.write_text(config.read_text().replace('experimental-controlled-transfer: false','experimental-controlled-transfer: true').replace('experimental-player-data-directory: ""','experimental-player-data-directory: "world/players/data"'))
    def stock():return sum(i['count'] for n in yaml.safe_load(state.read_text())['networks'].values() for i in n['items'] if i and i['id']=='minecraft:diamond')
    def send_result(a,command):
        base=len(a.chats);send(a,command)
        wait(lambda:any(contains(a,x,base) for x in ('Controlled transfer saved','Controlled transfer refused','permission','quarantined')),'controlled transfer result missing',30)
        return base
    log=work/'qa.log';p=run_server(work,'controlled-guard-command',log);a=b=None
    def disconnect(c):
        at=log.stat().st_size;c.close()
        wait(lambda:c.name+' left the game' in log.read_bytes()[at:].decode(errors='replace'),'actual native logout not recorded',10)
    try:
        wait(lambda:'Done (' in log.read_text(errors='replace'),'Paper not ready',90)
        a=client(args.port);cmd(p,'fill 7 79 -2 12 79 5 stone');cmd(p,'setblock 10 80 2 barrel');tp(p,a,10.5,.5)
        first=len(a.chats);send(a,'cl add CrashVault');check(contains(a,'Right-click',first),'Native owner registration')
        a.right_click(10,80,2);time.sleep(.6)
        group=next(iter(yaml.safe_load(state.read_text())['networks']))
        cmd(p,'op QAOwning');cmd(p,'give QAOwning minecraft:diamond 16')
        b=f['Client']('QAVisitor',args.port);wait(lambda:b.ready.is_set(),'second actual client not ready',30)
        cmd(p,'op QAVisitor')
        base=send_result(a,f'chestflow transfer deposit {group} 1 0 0')
        check(contains(a,'Controlled transfer refused',base) and stock()==0 and item_count(p,log,a)==16 and not pending.exists(),'Two actual online players refuse controlled transfer with no mutation')
        disconnect(b);b=None
        cmd(p,'gamemode creative QAOwning')
        base=send_result(a,f'chestflow transfer deposit {group} 1 0 0')
        check(contains(a,'Controlled transfer refused',base) and stock()==0,'Actual creative owner refused')
        cmd(p,'gamemode survival QAOwning')
        open_vault(a);base=send_result(a,f'chestflow transfer deposit {group} 1 0 0')
        check(contains(a,'Controlled transfer refused',base) and stock()==0,'Actual open virtual GUI refuses controlled transfer')
        a.close_screen();time.sleep(.2)
        base=send_result(a,f'chestflow transfer deposit {group} 1 0 0')
        check(contains(a,'Controlled transfer saved',base) and stock()==16 and item_count(p,log,a)==0 and not pending.exists(),'Idle survival owner after guards clears can commit actual transfer')
        stable=(digest(state),digest(receipt))
        disconnect(a);a=None
        b=f['Client']('QAVisitor',args.port);wait(lambda:b.ready.is_set(),'foreign actual player not ready',30)
        base=send_result(b,f'chestflow transfer withdraw {group} 1 0 0')
        check(contains(b,'Controlled transfer refused',base) and stock()==16 and item_count(p,log,b)==0 and (digest(state),digest(receipt))==stable,
              'Foreign actual operator still cannot use owned-network controlled transfer')
        disconnect(b);b=None
        a=client(args.port)
        base=send_result(a,f'chestflow transfer withdraw {group} 1 0 0')
        check(contains(a,'Controlled transfer saved',base) and stock()==0 and item_count(p,log,a)==16 and not pending.exists(),
              'Actual returning owner restores exact stock through reverse controlled move')
    finally:
        if a:a.close()
        if b:b.close()
        stop(p)
    check(not (data/'state.running').exists(),'Clean stop after actual guard and permission tests')
    print('QA COMPLETE CONTROLLED_GUARD_CLIENT',flush=True)
if __name__=='__main__':main()
