#!/usr/bin/env python3
"""Actual local-console recovery preview on explicitly selected stopped V2 QA copies.
Never applies a plan, changes a participant file, or exits quarantine.
"""
import argparse,runpy,shutil,os,sys,re,subprocess,zipfile
from pathlib import Path
f=runpy.run_path(str(Path(__file__).with_name('player-crash-qa.py')))
lock=runpy.run_path(str(Path(__file__).with_name('lockdown-client-qa.py')))
audit=runpy.run_path(str(Path(__file__).with_name('recovery-audit.py')))
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('paper-runtime','plugin','worldguard','worldedit','matrix-log','prior-log'):parser.add_argument('--'+name,required=True,type=Path)
    parser.add_argument('--legacy-copy',type=Path)
    parser.add_argument('--check-reload',action='store_true',help='Exercise isolated QA-only Bukkit RELOAD-event dispatch on a qualified copy')
    parser.add_argument('--port',type=int,default=25615);args=parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
    if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
    prov=f['fixtures'];digest=f['digest']
    if digest(args.paper_runtime/'paper.jar')!=f['PAPER_SHA'] or digest(args.worldguard)!=prov['WG_SHA'] or digest(args.worldedit)!=prov['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
    print('Exact production JAR SHA-256:',digest(args.plugin),flush=True)
    matrix=args.matrix_log.read_text();prior=args.prior_log.read_text()
    assert matrix.count('QA COMPLETE ACTUAL_EXECUTOR ')==12 and 'QA COMPLETE CONTROLLED_EXECUTOR_CRASH_MATRIX' in matrix
    assert 'QA COMPLETE CONTROLLED_BOUND_PRIOR' in prior
    def unique(log,prefix):
        selected=[Path(p) for p in re.findall(r'Disposable run and full log: (.+)',log) if Path(p).name.startswith(prefix)]
        assert len(selected)==1;return selected[0]
    prior_dir=unique(prior,'chestflow-player-crash-v2-bound-prior-')
    fixture=unique(matrix,'chestflow-player-crash-receipt-actual-executor-withdraw-')/'pre-restart-evidence'
    cases=['mixed','after','no-lockdown','orphan-resolution']
    if args.legacy_copy:cases.append('legacy')
    for case in cases:
        work,data=f['prepare'](args,'controlled-preview',case);paths=[]
        if case=='mixed':
            source=prior_dir/'plugins/EXA-ChestFlow';personal=prior_dir/'qa-copy'/(f['OWNER_UUID']+'.dat')
        elif case=='legacy':
            source=args.legacy_copy/'plugins/EXA-ChestFlow';personal=args.legacy_copy/'world/players/data'/(f['OWNER_UUID']+'.dat')
        else:
            source=fixture;personal=fixture/(f['OWNER_UUID']+'.dat')
        original=audit['inspect_intent']((source/'transfer-intent.pending').read_bytes())
        assert original['format']==(1 if case=='legacy' else 2)
        for name in ('state.yml','state.running','transfer-intent.pending','transfer-completion.last'):
            if case=='orphan-resolution' and name in ('state.running','transfer-intent.pending'):continue
            if (source/name).exists():
                shutil.copy2(source/name,data/name);paths.extend([source/name,data/name])
        path=original['bound_before_files']['relative_player_file'] if case!='legacy' else 'world/players/data/'+personal.name
        player=work/path;player.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(personal,player);paths.extend([personal,player])
        if case=='mixed':assert original['bound_before_files']['before_player_sha256']==digest(player)
        if case!='no-lockdown':
            config=data/'config.yml';config.write_text(config.read_text().replace('lockdown-player-logins: false','lockdown-player-logins: true'))
        resolution=data/'transfer-resolution.pending'
        if case=='orphan-resolution':resolution.write_bytes(b'isolated malformed resolution witness');paths.append(resolution)
        before={p:digest(p) for p in paths}
        lifecycle=case=='after' and args.check_reload
        if lifecycle:
            # Paper 26.3 exposes vanilla datapack reload, not the old
            # /reload confirm plugin command. Exercise the actual Bukkit
            # RELOAD event from a separate disposable QA-only plugin, rather
            # than mislabeling a datapack reload as a complete server restart.
            jars=sorted(args.paper_runtime.joinpath('libraries').rglob('*.jar'))
            cp=os.pathsep.join(str(jar) for jar in jars)
            classes=work/'qa-lifecycle-classes';classes.mkdir()
            java=Path(__file__).with_name('qa')/'RecoveryPreviewLifecycleProbe.java'
            subprocess.run(['javac','-cp',cp,'-d',str(classes),str(java)],check=True)
            helper=work/'plugins/EXA-RecoveryPreviewLifecycleQA.jar'
            with zipfile.ZipFile(helper,'w',zipfile.ZIP_DEFLATED) as z:
                for file in classes.rglob('*.class'):z.write(file,str(file.relative_to(classes)))
                z.writestr('plugin.yml',"name: EXA-RecoveryPreviewLifecycleQA\nversion: '0.1'\nmain: de.exadious.chestflow.qa.RecoveryPreviewLifecycleProbe\napi-version: '26.3'\ndepend: [EXA-ChestFlow]\ncommands:\n  qa-preview-reload-event: {}\n  qa-preview-cycle: {}\n")
            print('Separate lifecycle QA helper SHA-256:',digest(helper),flush=True)
        log=work/'preview.log'
        previous_options=os.environ.get('JAVA_TOOL_OPTIONS')
        if lifecycle:os.environ['JAVA_TOOL_OPTIONS']=(previous_options or '')+' -Dchestflow.qa.preview.lifecycle=true'
        try:p=f['run_server'](work,'controlled-preview',log)
        finally:
            if lifecycle:
                if previous_options is None:os.environ.pop('JAVA_TOOL_OPTIONS',None)
                else:os.environ['JAVA_TOOL_OPTIONS']=previous_options
        def command(expected):
            offset=log.stat().st_size;f['cmd'](p,'chestflow recovery preview',.1)
            f['wait'](lambda:expected in log.read_bytes()[offset:].decode(errors='replace'),'preview result missing: '+expected,20)
            return log.read_bytes()[offset:].decode(errors='replace')
        try:
            f['wait'](lambda:'Done (' in log.read_text(errors='replace'),'Paper not ready',90)
            if case in ('mixed','after'):
                expected='BEFORE; catalog rewrite would be required=true' if case=='mixed' else 'AFTER; catalog rewrite would be required=false'
                content=command('Qualified narrow preview: transaction='+original['transaction_id'])
                f['check']('alignment='+expected in content,f'Actual local console {case} preview chooses exact narrow alignment without applying')
                f['check'](lock['refused'](args.port,'QAOwning'),'Actual opt-in quarantine startup refuses native login')
                command('Qualified narrow preview: transaction='+original['transaction_id'])
                f['check'](True,'Refused pre-login does not count as successful join or change exact preview')
                if lifecycle:
                    offset=log.stat().st_size;f['cmd'](p,'qa-preview-reload-event',.1)
                    f['wait'](lambda:'QA PREVIEW RELOAD EVENT DISPATCHED' in log.read_bytes()[offset:].decode(errors='replace'),'QA RELOAD event stimulus did not complete',30)
                    command('Recovery preview: UNKNOWN_RETAIN')
                    f['check'](True,'Actual Bukkit RELOAD event from separate QA helper is not qualified STARTUP; preview refuses')
                    offset=log.stat().st_size;f['cmd'](p,'qa-preview-cycle',.1)
                    f['wait'](lambda:'QA PREVIEW PLUGIN CYCLE COMPLETE' in log.read_bytes()[offset:].decode(errors='replace'),'Actual isolated plugin cycle did not complete',45)
                    output=log.read_bytes()[offset:].decode(errors='replace')
                    f['check']('re-enabled without a fresh server startup' in output and 'Duplicate network name' not in output,'Actual same-instance re-enable loads fresh catalog and retains quarantine')
                    command('Recovery preview: UNKNOWN_RETAIN')
                    f['check'](True,'Actual same-instance re-enable cannot regain qualified startup preview')
                    f['check'](lock['refused'](args.port,'QAOwning'),'Actual native login still refused after same-instance re-enable')

            else:
                command('Recovery preview: UNKNOWN_RETAIN')
                f['check'](True,f'Actual {case} evidence or startup context refuses preview')
            if case=='orphan-resolution':
                f['check']('existing or unreadable resolution evidence' in log.read_text(errors='replace'),'Orphaned resolution witness forces quarantine even without original intent or dirty marker')
                f['check'](resolution.read_bytes()==b'isolated malformed resolution witness','Orphaned witness preserved')
            f['check'](all(digest(path)==sha for path,sha in before.items()),'Preview preserves all original and selected copied participant/witness bytes')
            f['check'](resolution.exists()==(case=='orphan-resolution'),'Read-only preview does not create resolution evidence')
        finally:f['stop'](p)
        f['check'](all(digest(path)==sha for path,sha in before.items()),'Quarantined normal stop preserves all selected bytes')
    print('QA COMPLETE CONTROLLED_PREVIEW_READ_ONLY',flush=True)
if __name__=='__main__':main()
