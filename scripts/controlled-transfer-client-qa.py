#!/usr/bin/env python3
"""Actual native controlled transfer command, isolated pinned Paper only."""
import argparse,runpy,os,time,shutil
from pathlib import Path
import yaml
f=runpy.run_path(str(Path(__file__).with_name('player-crash-qa.py')))
check,wait,cmd,send,contains,tp,digest,prepare,run_server,stop,client,item_count,open_count=(f[n] for n in ('check','wait','cmd','send','contains','tp','digest','prepare','run_server','stop','client','item_count','open_count'))
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--port',type=int,default=25612);args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if digest(args.paper_runtime/'paper.jar')!=f['PAPER_SHA'] or digest(args.worldguard)!=f['fixtures']['WG_SHA'] or digest(args.worldedit)!=f['fixtures']['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    work,data=prepare(args,'controlled-transfer-command','native');state=data/'state.yml';pending=data/'transfer-intent.pending';receipt=data/'transfer-completion.last';dirty=data/'state.running'
    def snapshot():
        return yaml.safe_load(state.read_text())
    def stock():
        return sum(i['count'] for n in snapshot()['networks'].values() for i in n['items'] if i and i['id']=='minecraft:diamond')
    def send_result(a,command):
        base=len(a.chats);send(a,command)
        wait(lambda:any(contains(a,x,base) for x in ('Controlled transfer saved','Controlled transfer refused','permission','quarantined')),'controlled transfer result missing',30)
        return base
    log=work/'before.log';p=run_server(work,'controlled-command',log);a=None
    try:
        wait(lambda:'Done (' in log.read_text(errors='replace'),'Paper not ready',90);a=client(args.port)
        cmd(p,'fill 7 79 -2 12 79 5 stone');cmd(p,'setblock 10 80 2 barrel');tp(p,a,10.5,.5)
        b=len(a.chats);send(a,'cl add CrashVault');check(contains(a,'Right-click',b),'Native registration requested')
        a.right_click(10,80,2);time.sleep(.6)
        group=next(iter(snapshot()['networks']))
        cmd(p,'op QAOwning')
        cmd(p,'give QAOwning minecraft:diamond 16')
        base=send_result(a,f'chestflow transfer deposit {group} 1 0 0')
        check(contains(a,'permission',base) and stock()==0 and item_count(p,log,a)==16,'Default-disabled command refuses without mutation')
        cmd(p,'deop QAOwning')
        config=data/'config.yml';original=config.read_text();config.write_text(original.replace('experimental-controlled-transfer: false','experimental-controlled-transfer: true').replace('experimental-player-data-directory: ""','experimental-player-data-directory: "world/players/data"'))
        cmd(p,'chestflow reload')
        base=send_result(a,f'chestflow transfer deposit {group} 1 0 0')
        check(contains(a,'permission',base) and stock()==0,'Permission required independently of config')
        cmd(p,'op QAOwning')
        # Complete command preflight also refuses unsupported equipment and slots.
        cmd(p,'item replace entity QAOwning armor.head with minecraft:leather_helmet')
        base=send_result(a,f'chestflow transfer deposit {group} 1 0 0')
        check(contains(a,'Controlled transfer refused',base) and stock()==0 and item_count(p,log,a)==16 and not pending.exists(),'Actual equipped owner refused without mutation')
        cmd(p,'item replace entity QAOwning armor.head with minecraft:air')
        base=send_result(a,f'chestflow transfer deposit {group} 1 36 0')
        check(contains(a,'Controlled transfer refused',base) and stock()==0,'Invalid actual player slot refused')
        base=send_result(a,f'chestflow transfer deposit {group} 1 0 0')
        check(contains(a,'Controlled transfer saved',base) and stock()==16 and item_count(p,log,a)==0 and not pending.exists(),'Actual authorized command commits durable player-to-storage transfer')
        first=snapshot()['last-recovery-transaction'];first_receipt=digest(receipt)
        check('transaction='+first in receipt.read_text() and (receipt.stat().st_mode&0o777)==0o600,'Storage marker and private bounded completion witness agree')
        cmd(p,'give QAOwning minecraft:diamond 1')
        base=send_result(a,f'chestflow transfer deposit {group} 1 0 0')
        check(contains(a,'Controlled transfer refused',base) and stock()==16 and item_count(p,log,a)==1 and digest(receipt)==first_receipt and not pending.exists(),'Occupied target refuses before persistence, prior receipt unchanged')
        cmd(p,'clear QAOwning minecraft:diamond')
        base=send_result(a,f'chestflow transfer withdraw {group} 1 0 0')
        check(contains(a,'Controlled transfer saved',base) and stock()==0 and item_count(p,log,a)==16 and not pending.exists(),'Second actual command commits reverse transfer')
        second=snapshot()['last-recovery-transaction'];final_receipt=digest(receipt)
        check(first!=second and 'transaction='+second in receipt.read_text() and first_receipt!=final_receipt,'Only latest completion receipt retained, new exact marker')
    finally:
        if a:a.close()
        stop(p)
    check(not dirty.exists() and not pending.exists(),'Clean normal stop after two actual transfers')
    log=work/'after.log';p=run_server(work,'controlled-command',log);a=None
    try:
        wait(lambda:'Done (' in log.read_text(errors='replace'),'Paper not ready',90)
        check('ChestFlow quarantine:' not in log.read_text(errors='replace'),'Healthy actual restart after completed transfer')
        a=client(args.port);check(item_count(p,log,a)==16 and stock()==0 and snapshot()['last-recovery-transaction']==second and digest(receipt)==final_receipt,'Exact stock, catalog marker and receipt survive actual restart')
        before=open_count(a);send(a,'cl open CrashVault');wait(lambda:open_count(a)>before,'native storage not open')
        check(open_count(a)>before,'Normal native remote open remains available')
        a.close_screen()
        # Wrong path that looks valid and contains a byte-identical actual player file.
        # Unique save nonce must prove which file actually receives Player.saveData.
        wrong_dir=work/'qa-wrong-player-copy';wrong_dir.mkdir()
        player_file=work/'world/players/data'/(f['OWNER_UUID']+'.dat')
        wrong=wrong_dir/player_file.name;shutil.copy2(player_file,wrong);wrong_hash=digest(wrong)
        stable_state=digest(state)
        old_config=config.read_text()
        config.write_text(old_config.replace('experimental-player-data-directory: "world/players/data"','experimental-player-data-directory: "qa-wrong-player-copy"'))
        cmd(p,'chestflow reload')
        base=send_result(a,f'chestflow transfer deposit {group} 1 0 0')
        check(contains(a,'quarantined',base) and item_count(p,log,a)==16 and stock()==0 and not pending.exists(),
              'Wrong configured player-data copy fails save-path proof before any item move or journal; sticky quarantine')
        check(digest(wrong)==wrong_hash and digest(state)==stable_state and digest(receipt)==final_receipt,
              'Wrong-copy refusal leaves all non-participant and completion evidence exactly unchanged')
        config.write_text(old_config)

    finally:
        if a:a.close()
        stop(p)
    check(dirty.exists(),'Wrong-path runtime quarantine leaves durable dirty marker')
    # New isolated directories only: copy known exact catalog with a completed
    # marker and deliberately omit or corrupt the bounded witness before boot.
    for mode in ('absent','corrupt'):
        other,otherdata=prepare(args,'controlled-receipt-gate',mode)
        otherstate=otherdata/'state.yml';shutil.copy2(state,otherstate);expected=digest(otherstate)
        otherreceipt=otherdata/'transfer-completion.last'
        if mode=='corrupt':otherreceipt.write_bytes(b'isolated malformed receipt')
        saved=digest(otherreceipt) if otherreceipt.exists() else None
        plog=other/'gate.log';pp=run_server(other,'controlled-receipt-gate',plog);visitor=None
        try:
            wait(lambda:'Done (' in plog.read_text(errors='replace'),'Receipt gate Paper not ready',90)
            check('completion witness and storage marker disagree or are unreadable' in plog.read_text(errors='replace') and (otherdata/'state.running').exists(),
                  f'Clean startup with {mode} receipt and recorded marker enters quarantine')
            visitor=client(args.port);base=len(visitor.chats);opened=open_count(visitor);send(visitor,'cl open CrashVault')
            check(open_count(visitor)==opened and contains(visitor,'quarantined',base),'Receipt mismatch blocks actual native remote access')
        finally:
            if visitor:visitor.close()
            stop(pp)
        check(digest(otherstate)==expected and (digest(otherreceipt) if otherreceipt.exists() else None)==saved,
              'Receipt mismatch normal stop preserves existing evidence')
    print('QA COMPLETE CONTROLLED_TRANSFER_CLIENT',flush=True)
if __name__=='__main__':main()
