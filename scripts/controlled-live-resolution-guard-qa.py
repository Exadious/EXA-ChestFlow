#!/usr/bin/env python3
"""Actual native controlled transfer refuses an unexpected live resolution witness.
Injects only a synthetic torn witness into an isolated fixture; never restores it.
"""
import argparse,os,runpy,time
from pathlib import Path
import yaml
f=runpy.run_path(str(Path(__file__).with_name('player-crash-qa.py')))
check,wait,cmd,send,contains,tp,digest,prepare,run_server,stop,client,item_count,open_count=(f[n] for n in ('check','wait','cmd','send','contains','tp','digest','prepare','run_server','stop','client','item_count','open_count'))
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for n in ('paper-runtime','plugin','worldguard','worldedit'):parser.add_argument('--'+n,required=True,type=Path)
    parser.add_argument('--port',default=25618,type=int);args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    prov=f['fixtures']
    if digest(args.paper_runtime/'paper.jar')!=f['PAPER_SHA'] or digest(args.worldguard)!=prov['WG_SHA'] or digest(args.worldedit)!=prov['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    work,data=prepare(args,'controlled-live-resolution-guard','native')
    state,receipt,pending,dirty,resolution=(data/n for n in ('state.yml','transfer-completion.last','transfer-intent.pending','state.running','transfer-resolution.pending'))
    config=data/'config.yml';config.write_text(config.read_text().replace('experimental-controlled-transfer: false','experimental-controlled-transfer: true').replace('experimental-player-data-directory: ""','experimental-player-data-directory: "world/players/data"'))
    def stock():return sum(i['count'] for n in yaml.safe_load(state.read_text())['networks'].values() for i in n['items'] if i and i['id']=='minecraft:diamond')
    log=work/'native.log';p=run_server(work,'controlled-live-resolution-guard',log);a=None
    def result(command,expected):
        base=len(a.chats);send(a,command)
        wait(lambda:contains(a,expected,base),'Actual controlled command response missing',30)
    try:
        wait(lambda:'Done (' in log.read_text(errors='replace'),'Paper not ready',90)
        a=client(args.port);cmd(p,'fill 7 79 -2 12 79 5 stone');cmd(p,'setblock 10 80 2 barrel');tp(p,a,10.5,.5)
        first=len(a.chats);send(a,'cl add CrashVault');check(contains(a,'Right-click',first),'Native owner registration in healthy server')
        a.right_click(10,80,2);time.sleep(.6)
        group=next(iter(yaml.safe_load(state.read_text())['networks']))
        cmd(p,'op QAOwning');cmd(p,'give QAOwning minecraft:diamond 16')
        result(f'chestflow transfer deposit {group} 1 0 0','Controlled transfer saved')
        check(stock()==16 and item_count(p,log,a)==0 and not pending.exists(),'Actual healthy narrow deposit completes before synthetic witness')
        player=work/'world/players/data'/(f['OWNER_UUID']+'.dat');before={x:digest(x) for x in (state,receipt,dirty,player)}
        resolution.write_bytes(b'isolated malformed resolution witness')
        before[resolution]=digest(resolution)
        result(f'chestflow transfer withdraw {group} 1 0 0','quarantined')
        check(stock()==16 and item_count(p,log,a)==0 and not pending.exists(),'Unexpected live resolution evidence refuses withdrawal before any mutation or new intent')
        check(all(digest(x)==sha for x,sha in before.items()),'Refusal retains exact participant, receipt, dirty and resolution bytes')
        b=len(a.chats);send(a,'cl open CrashVault');wait(lambda:contains(a,'quarantined',b),'Sticky quarantine did not refuse native remote access',15)
        check(stock()==16,'Subsequent native access remains quarantined')
    finally:
        if a:a.close()
        stop(p)
    # Ordinary logout can update the vanilla file, so only plugin witnesses
    # are required unchanged after the isolated player's controlled logout.
    check(all(digest(x)==sha for x,sha in before.items() if x!=player),'Quarantined normal stop preserves all selected plugin evidence')
    print('QA COMPLETE CONTROLLED_LIVE_RESOLUTION_GUARD',flush=True)
if __name__=='__main__':main()
