#!/usr/bin/env python3
"""Actual external SIGKILL/restart at real production resolution write boundaries.
Uses only stopped copies of actual isolated V2 transfers. Test-only reflection
wraps the real guard to pause; restart uses the actual local console command,
never automatic replay or power-loss qualification.
"""
import argparse,runpy,shutil,os,sys,re,hashlib,yaml,subprocess,zipfile,tempfile
from pathlib import Path
base=Path(__file__).resolve().parent
f=runpy.run_path(str(base/'player-crash-qa.py'));audit=runpy.run_path(str(base/'recovery-audit.py'));lock=runpy.run_path(str(base/'lockdown-client-qa.py'))
parser=argparse.ArgumentParser(description=__doc__)
for name in ('paper-runtime','plugin','worldguard','worldedit','matrix-log','prior-log'):parser.add_argument('--'+name,required=True,type=Path)
parser.add_argument('--port',type=int,default=25620);args=parser.parse_args()
assert os.environ.get('RUN_PAPER_QA_EULA')=='true' and 1024<=args.port<=65535
digest=f['digest'];check=f['check'];prov=f['fixtures']
assert digest(args.paper_runtime/'paper.jar')==f['PAPER_SHA'] and digest(args.worldguard)==prov['WG_SHA'] and digest(args.worldedit)==prov['WE_SHA']
matrix=args.matrix_log.read_text();prior=args.prior_log.read_text()
assert matrix.count('QA COMPLETE ACTUAL_EXECUTOR ')==12 and 'QA COMPLETE CONTROLLED_EXECUTOR_CRASH_MATRIX' in matrix
assert 'QA COMPLETE CONTROLLED_BOUND_PRIOR' in prior
def unique(log,prefix):
    selected=[Path(p) for p in re.findall(r'Disposable run and full log: (.+)',log) if Path(p).name.startswith(prefix)]
    assert len(selected)==1;return selected[0]
prior_dir=unique(prior,'chestflow-player-crash-v2-bound-prior-')
print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
# This helper is compiled independently into a disposable directory; no
# executable fixture is shipped in the production distribution.
helper_dir=Path(tempfile.mkdtemp(prefix='chestflow-resolution-crash-helper-'))
classes=helper_dir/'classes';classes.mkdir();cp=os.pathsep.join(str(jar) for jar in sorted(args.paper_runtime.joinpath('libraries').rglob('*.jar')))
subprocess.run(['javac','-cp',cp,'-d',str(classes),str(base/'qa/RecoveryResolutionCrashProbe.java')],check=True)
helper=helper_dir/'EXA-RecoveryResolutionCrashQA.jar'
with zipfile.ZipFile(helper,'w',zipfile.ZIP_DEFLATED) as z:
    for file in classes.rglob('*.class'):z.write(file,str(file.relative_to(classes)))
    z.writestr('plugin.yml',"name: EXA-RecoveryResolutionCrashQA\nversion: '0.1'\nmain: de.exadious.chestflow.qa.RecoveryResolutionCrashProbe\napi-version: '26.3'\ndepend: [EXA-ChestFlow]\ncommands:\n  qa-resolution-crash: {}\n")
print('Separate QA-only reflection helper SHA-256:',digest(helper),flush=True)
def start(work,phase,log,enabled=False):
    prev=os.environ.get('JAVA_TOOL_OPTIONS')
    if enabled:os.environ['JAVA_TOOL_OPTIONS']=(prev or '')+' -Dchestflow.qa.resolution.crash=true'
    try:return f['run_server'](work,phase,log)
    finally:
        if enabled:
            if prev is None:os.environ.pop('JAVA_TOOL_OPTIONS',None)
            else:os.environ['JAVA_TOOL_OPTIONS']=prev
def command(p,log,cmd,expected,timeout=45):
    offset=log.stat().st_size;f['cmd'](p,cmd,.1)
    f['wait'](lambda:expected in log.read_bytes()[offset:].decode(errors='replace'),'Actual console response missing: '+expected,timeout)
    return log.read_bytes()[offset:].decode(errors='replace')
def run(direction,barrier,prior_case=False):
    work,data=f['prepare'](args,'resolution-crash-'+direction,barrier+('-prior' if prior_case else ''))
    shutil.copy2(helper,work/'plugins')
    src=prior_dir/'plugins/EXA-ChestFlow' if prior_case else unique(matrix,'chestflow-player-crash-storage-actual-executor-'+direction+'-')/'pre-restart-evidence'
    personal=prior_dir/'qa-copy'/(f['OWNER_UUID']+'.dat') if prior_case else src/(f['OWNER_UUID']+'.dat')
    source_paths=[]
    for name in ('state.yml','state.running','transfer-intent.pending','transfer-completion.last'):
        if (src/name).exists():
            shutil.copy2(src/name,data/name);source_paths.append(src/name)
    state,dirty,intent,receipt,resolution=(data/n for n in ('state.yml','state.running','transfer-intent.pending','transfer-completion.last','transfer-resolution.pending'))
    orig=audit['inspect_intent'](intent.read_bytes());assert orig['format']==2
    player=work/orig['bound_before_files']['relative_player_file'];player.parent.mkdir(parents=True,exist_ok=True)
    shutil.copy2(personal,player);source_paths.append(personal)
    assert orig['bound_before_files']['before_player_sha256']==digest(player)
    reference=work/'qa-reference';reference.mkdir();shutil.copy2(intent,reference/intent.name)
    before={p:digest(p) for p in source_paths+[player,dirty,reference/intent.name]}
    prior_sha=digest(receipt) if receipt.exists() else None
    config=data/'config.yml';config.write_text(config.read_text().replace('lockdown-player-logins: false','lockdown-player-logins: true').replace('experimental-explicit-resolution: false','experimental-explicit-resolution: true'))
    log=work/'before.log';p=start(work,'explicit-resolution-crash',log,True)
    prefix='QA EXECUTION DURABLE BARRIER '+barrier
    try:
        f['wait'](lambda:'Done (' in log.read_text(errors='replace'),'Paper not ready',90)
        output=command(p,log,'chestflow recovery preview','chestflow recovery stage ')
        check('alignment=BEFORE; catalog rewrite would be required=true' in output,'Actual local console creates exact BEFORE preview before QA pause')
        f['cmd'](p,'qa-resolution-crash '+barrier,.1)
        f['wait'](lambda:prefix in log.read_text(errors='replace') or 'QA FAIL ACTUAL_RESOLUTION_CRASH' in log.read_text(errors='replace'),'Production resolution barrier not reached',90)
        content=log.read_text(errors='replace')
        assert prefix in content and 'QA FAIL ACTUAL_RESOLUTION_CRASH' not in content,content[-6000:]
        expected=re.search(r'QA EXECUTION EXPECTED target=([0-9a-f]{64}) player=([0-9a-f]{64}) dirty=([0-9a-f]{64})',content)
        target,personal_hash,dirty_hash=expected.groups()
        assert digest(player)==personal_hash and digest(dirty)==dirty_hash
        assert (digest(state)==target)==(barrier!='staged')
        assert resolution.exists()==(barrier!='resolution-removed')
        assert intent.exists()==(barrier not in ('intent-removed','resolution-removed'))
        if barrier in ('staged','catalog'):assert (digest(receipt) if receipt.exists() else None)==prior_sha
        else:assert receipt.exists() and receipt.read_text().startswith('version=2\n')
        check(True,f'{direction}/{barrier} production exact durable phase before external kill')
        selected=(state,dirty,intent,receipt,resolution,player)
        exact={x:digest(x) for x in selected if x.exists()}
        p.kill();p.wait(20)
        check(p.returncode!=0 and exact=={x:digest(x) for x in selected if x.exists()},'Actual external SIGKILL retains every selected durable byte')
    finally:
        if p.poll() is None:f['stop'](p)
    evidence=work/'pre-restart-evidence';evidence.mkdir()
    for path,sha in exact.items():
        shutil.copy2(path,evidence/path.name);assert digest(evidence/path.name)==sha
    envelope=exact.get(resolution,'')
    log=work/'restart.log';p=start(work,'explicit-resolution-restart',log)
    try:
        f['wait'](lambda:'Done (' in log.read_text(errors='replace'),'Paper not ready after actual kill',90)
        check('ChestFlow quarantine:' in log.read_text(errors='replace'),'Actual dirty restart remains quarantined')
        check(exact=={x:digest(x) for x in selected if x.exists()},'No auto replay or selected file changes on actual startup')
        if envelope:
            phases={'staged':'ORIGINAL_CATALOG','catalog':'TARGET_CATALOG','receipt':'RESOLUTION_RECEIPT_WITH_INTENT','intent-removed':'RESOLUTION_RECEIPT_AFTER_INTENT_REMOVAL'}
            output=command(p,log,'chestflow recovery status','Envelope SHA-256: '+envelope)
            check('phase='+phases[barrier] in output,'Actual local console identifies exact staged phase without writing')
            command(p,log,'chestflow recovery resume '+envelope+' backup-confirmed no-player-activity-confirmed','Explicit narrow resolution saved and verified')
            check(True,'Actual explicit local console resume succeeds after external kill')
        else:
            command(p,log,'chestflow recovery status','Resolution status: UNKNOWN_RETAIN or no staged envelope')
            check(not intent.exists() and not resolution.exists(),'Completed final state has no staged envelope; no replay')
        check(lock['refused'](args.port,'QAOwning'),'Actual login remains refused after explicit recovery or completed phase')
        final={q:digest(q) for q in (state,player,dirty,receipt)}
    finally:f['stop'](p)
    check(final=={q:digest(q) for q in final},'Normal quarantined stop retains final exact witnesses')
    check(before=={x:digest(x) for x in before},'Every source file and selected player/dirty bytes remain unchanged')
    assert digest(state)==target and not intent.exists() and not resolution.exists()
    snapshot=yaml.safe_load(state.read_text());group=orig['storage']['id'];assert group in snapshot['networks']
    stock=sum(i['count'] for n in snapshot['networks'].values() for i in n['items'] if i and i['id']=='minecraft:diamond')
    actual_player=audit['inspect_player'](player.read_bytes(),f['OWNER_UUID'],'minecraft:diamond')
    check(stock==(0 if direction=='deposit' else 16) and actual_player['material_count']==(16 if direction=='deposit' else 0),'Independent exact selected material count conserved after explicit resolution')
    resolved=audit['inspect_receipt'](receipt.read_bytes())
    check(resolved['kind']=='aligned-before' and resolved['transaction_id']==orig['transaction_id'] and resolved['journal_sha256']==digest(reference/intent.name)
          and resolved['state_sha256']==digest(state) and resolved['player_sha256']==digest(player) and (not envelope or resolved['resolution_sha256']==envelope),'Independent distinct resolution receipt and final exact hashes agree')
    print('QA COMPLETE ACTUAL_PRODUCTION_RESOLUTION_CRASH',direction,barrier,prior_case,flush=True)
for direction in ('deposit','withdraw'):
    for barrier in ('staged','catalog','receipt','intent-removed','resolution-removed'):
        run(direction,barrier)
run('deposit','receipt',True)
print('QA COMPLETE PRODUCTION_RESOLUTION_CRASH_MATRIX',flush=True)
