#!/usr/bin/env python3
"""Actual V2 journal with a prior receipt; read-only exact classification refusals."""
import argparse,runpy,shutil,os,sys,time,json,gzip,struct,hashlib
from pathlib import Path
import yaml
f=runpy.run_path(str(Path(__file__).with_name('player-crash-qa.py')))
audit=runpy.run_path(str(Path(__file__).with_name('recovery-audit.py')))
wait,cmd,send,contains,tp,digest,prepare,run_server,stop,client,check,item_count,open_count=(f[n] for n in ('wait','cmd','send','contains','tp','digest','prepare','run_server','stop','client','check','item_count','open_count'))
def completed(p,log,command,prefix):
    offset=log.stat().st_size;cmd(p,command,.1)
    wait(lambda:prefix in log.read_bytes()[offset:].decode(errors='replace') or 'QA FAIL' in log.read_bytes()[offset:].decode(errors='replace'),'QA missing '+prefix,30)
    text=log.read_bytes()[offset:].decode(errors='replace')
    if 'QA FAIL' in text:raise AssertionError(text[text.index('QA FAIL'):][:6000])
    return text
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for n in ('paper-runtime','plugin','qa-jar','worldguard','worldedit'):parser.add_argument('--'+n,required=True,type=Path)
    parser.add_argument('--port',default=25617,type=int)
    parser.add_argument('--legacy-copy',type=Path,help='Optional explicitly selected completed isolated V1 fixture directory, local diagnosis only')
    args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    prov=f['fixtures']
    if digest(args.paper_runtime/'paper.jar')!=f['PAPER_SHA'] or digest(args.worldguard)!=prov['WG_SHA'] or digest(args.worldedit)!=prov['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True);print('Exact QA JAR SHA-256:',digest(args.qa_jar),flush=True)
    work,data=prepare(args,'bound-prior','v2');shutil.copy2(args.qa_jar,work/'plugins')
    state,dirty,pending,receipt=data/'state.yml',data/'state.running',data/'transfer-intent.pending',data/'transfer-completion.last'
    player=work/'world/players/data'/(f['OWNER_UUID']+'.dat')
    config=data/'config.yml';config.write_text(config.read_text().replace('experimental-controlled-transfer: false','experimental-controlled-transfer: true').replace('experimental-player-data-directory: ""','experimental-player-data-directory: "world/players/data"'))
    def saved(a,op):
        b=len(a.chats);send(a,op);wait(lambda:any(contains(a,x,b) for x in ('Controlled transfer saved','Controlled transfer refused','quarantined')),'native transfer result missing',15)
        assert contains(a,'Controlled transfer saved',b)
    log=work/'before.log';p=run_server(work,'controlled-executor-probe',log);a=None
    try:
        wait(lambda:'QA READY PLAYER_MARKER' in log.read_text(errors='replace') and 'Done (' in log.read_text(errors='replace'),'QA not ready',90)
        a=client(args.port);cmd(p,'fill 7 79 -2 12 79 5 stone');cmd(p,'setblock 10 80 2 barrel');tp(p,a,10.5,.5)
        b=len(a.chats);send(a,'cl add CrashVault');check(contains(a,'Right-click',b),'Native owner registration')
        a.right_click(10,80,2);time.sleep(.6)
        group=next(iter(yaml.safe_load(state.read_text())['networks']));cmd(p,'op QAOwning');cmd(p,'give QAOwning minecraft:diamond 16')
        saved(a,f'chestflow transfer deposit {group} 1 0 0');saved(a,f'chestflow transfer withdraw {group} 1 0 0')
        check(item_count(p,log,a)==16 and not pending.exists(),'Two actual ordinary controlled V2 commands create prior bounded receipt')
        old=yaml.safe_load(state.read_text())['last-recovery-transaction'];old_receipt=digest(receipt)
        cmd(p,'clear QAOwning minecraft:diamond')
        text=completed(p,log,'qa-controlled-execute deposit storage','QA EXECUTOR BARRIER deposit storage')
        tx=next(line.split()[-1] for line in text.splitlines() if 'QA EXECUTOR BARRIER deposit storage' in line)
        selected=(state,dirty,pending,receipt,player);exact={x:digest(x) for x in selected}
        p.kill();p.wait(20)
        check(p.returncode!=0 and exact=={x:digest(x) for x in selected},'Actual SIGKILL preserves all five selected files')
    finally:
        if a:a.close()
        if p.poll() is None:stop(p)
    i=audit['inspect_intent'](pending.read_bytes());bound=i['bound_before_files']
    check(i['format']==2 and i['transaction_id']==tx and i['player']['prior_marker']==old and i['storage']['prior_marker']==old,
          'Actual V2 envelope binds distinct new transaction and both prior markers')
    check(bound['prior_receipt_sha256']==old_receipt==digest(receipt) and bound['before_player_sha256']==digest(player) and bound['relative_player_file']=='world/players/data/'+player.name,
          'Actual prior receipt bytes, exact before player file and proved relative path bound')
    check(yaml.safe_load(state.read_text())['last-recovery-transaction']==tx,'Storage-after catalog has new transaction while receipt stays prior')
    # Preserve native killed fixture evidence before any player logs in. Copy
    # only explicitly selected files to later disposable negative scenarios.
    originals={x.name:x.read_bytes() for x in selected}
    log=work/'restart.log';p=run_server(work,'controlled-executor-restart',log);a=None
    try:
        wait(lambda:'QA READY PLAYER_MARKER' in log.read_text(errors='replace') and 'Done (' in log.read_text(errors='replace'),'QA restart not ready',90)
        prefix='Exact controlled intent '+tx+': player=BEFORE storage=AFTER assessment=MIXED_REVIEW'
        output=completed(p,log,'chestflow recovery classify',prefix)
        check('Bound prior receipt matches=true' in output,'Exact local V2 read-only classification recognizes prior receipt and mixed state')
        check(exact=={x:digest(x) for x in selected},'Exact local inspection before player login writes no evidence files')
        wrong=work/'qa-copy';wrong.mkdir();shutil.copy2(player,wrong/player.name)
        completed(p,log,'chestflow recovery classify qa-copy/'+player.name,'Exact review: UNKNOWN_RETAIN')
        check(digest(wrong/player.name)==digest(player),'V2 refuses explicit alternative copied data path')
        a=client(args.port);base=len(a.chats);send(a,'chestflow recovery classify');check(contains(a,'permission',base),'Actual player cannot invoke local-console exact classification')
        completed(p,log,'chestflow recovery classify','Exact review: UNKNOWN_RETAIN')
        check(item_count(p,log,a)==16,'Online-player console review refuses; actual mixed player stock still untouched')
    finally:
        if a:a.close()
        stop(p)
    check(all(digest(x)==exact[x] for x in (state,dirty,pending,receipt)),'Native stop preserves all four plugin witnesses')
    def copied(mode,original_files,player_id=f['OWNER_UUID']):
        w,d=prepare(args,'bound-review-refusal',mode)
        for file in ('state.yml','state.running','transfer-intent.pending','transfer-completion.last'):
            if file in original_files:(d/file).write_bytes(original_files[file])
        personal=w/'world/players/data'/(player_id+'.dat');personal.parent.mkdir(parents=True,exist_ok=True);personal.write_bytes(original_files[personal.name])
        return w,d,personal
    for mode in ('receipt','player'):
        w,d,personal=copied(mode,originals);r=d/'transfer-completion.last'
        if mode=='receipt':
            raw=r.read_bytes();body=raw[:raw.rindex(b'receipt-sha256=')]
            lines=body.decode('ascii').splitlines();lines=[('state-sha256='+'f'*64) if line.startswith('state-sha256=') else line for line in lines]
            body=('\n'.join(lines)+'\n').encode('ascii');r.write_bytes(body+b'receipt-sha256='+hashlib.sha256(body).hexdigest().encode('ascii')+b'\n')
        else:
            raw=gzip.decompress(personal.read_bytes());assert raw[-1]==0
            name=b'qa_unrelated_non_inventory_field';personal.write_bytes(gzip.compress(raw[:-1]+bytes([3])+struct.pack('>H',len(name))+name+struct.pack('>i',7)+b'\0'))
        files=(d/'state.yml',d/'state.running',d/'transfer-intent.pending',r,personal);before={x:digest(x) for x in files}
        plog=w/'refusal.log';pp=run_server(w,'controlled-refusal',plog)
        try:
            wait(lambda:'Done (' in plog.read_text(errors='replace'),'Paper not ready',90)
            expected='player=UNKNOWN storage=UNKNOWN' if mode=='receipt' else 'player=UNKNOWN storage=AFTER'
            completed(pp,plog,'chestflow recovery classify',expected+' assessment=UNKNOWN_RETAIN')
            check(before=={x:digest(x) for x in files},f'Changed bound {mode} bytes refuse exact classification without rewriting evidence')
        finally:stop(pp)
        check(before=={x:digest(x) for x in files},'Refusal stop preserves all copied witnesses')
    if args.legacy_copy:
        olddir=args.legacy_copy.resolve();olddata=olddir/'plugins/EXA-ChestFlow'
        legacy=olddata/'transfer-intent.pending';li=audit['inspect_intent'](legacy.read_bytes())
        assert li['format']==1 and li['player']['id']==f['OWNER_UUID']
        files={name:(olddata/name).read_bytes() for name in ('state.yml','state.running','transfer-intent.pending')};oldplayer=olddir/'world/players/data'/(f['OWNER_UUID']+'.dat')
        files[oldplayer.name]=oldplayer.read_bytes()
        if (olddata/'transfer-completion.last').exists():files['transfer-completion.last']=(olddata/'transfer-completion.last').read_bytes()
        w,d,personal=copied('legacy',files)
        selected=[d/name for name in files if name!=personal.name]+[personal];before={x:digest(x) for x in selected}
        plog=w/'legacy.log';pp=run_server(w,'controlled-refusal',plog)
        try:
            wait(lambda:'Done (' in plog.read_text(errors='replace'),'Legacy Paper not ready',90)
            completed(pp,plog,'chestflow recovery classify','Exact review: UNKNOWN_RETAIN')
            output=completed(pp,plog,'chestflow recovery classify world/players/data/'+personal.name,'Exact controlled intent '+li['transaction_id'])
            check('legacy explicitly selected; not bound to journal' in output,'Actual V1 legacy file remains diagnostic only with explicit relative selection')
        finally:stop(pp)
        check(before=={x:digest(x) for x in selected},'Legacy exact diagnostic preserves all selected copied bytes')
    print('QA COMPLETE CONTROLLED_BOUND_PRIOR',flush=True)
if __name__=='__main__':main()
