#!/usr/bin/env python3
"""Real Silk Touch and block placement checks with disposable protocol-777 clients.

Paper Player.breakBlock uses the actual server break/drop and protection
events. Placement uses native client interactions with actual tagged items.
No production server, real accounts, or external client traffic.
"""
import argparse
import hashlib
import os
from pathlib import Path
import runpy
import shutil
import subprocess
import tempfile
import time
from qa_protocol_777 import Client

fixtures = runpy.run_path(str(Path(__file__).with_name('client-protection-qa.py')))
PAPER_SHA = '4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80'

def digest(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--paper-runtime', required=True, type=Path)
    parser.add_argument('--plugin', required=True, type=Path)
    parser.add_argument('--qa-jar', required=True, type=Path)
    parser.add_argument('--worldguard', required=True, type=Path)
    parser.add_argument('--worldedit', required=True, type=Path)
    parser.add_argument('--port', type=int, default=25587)
    args = parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA') != 'true':
        parser.error('Set RUN_PAPER_QA_EULA=true only for your authorized disposable test server.')
    if (digest(args.paper_runtime/'paper.jar') != PAPER_SHA
            or digest(args.worldguard) != fixtures['WG_SHA']
            or digest(args.worldedit) != fixtures['WE_SHA']):
        parser.error('Pinned Paper/WorldGuard/WorldEdit digest mismatch')
    if not 1024 <= args.port <= 65535:
        parser.error('Invalid loopback port')
    work = Path(tempfile.mkdtemp(prefix='chestflow-silk-qa-'))
    print('Disposable run and full log:', work, flush=True)
    print('Exact production JAR SHA-256:', digest(args.plugin), flush=True)
    shutil.copy2(args.paper_runtime/'paper.jar', work)
    for folder in ('cache','libraries','versions'):
        shutil.copytree(args.paper_runtime/folder, work/folder)
    plugins = work/'plugins'
    (plugins/'bStats').mkdir(parents=True)
    region = plugins/'WorldGuard/worlds/world'
    region.mkdir(parents=True)
    (plugins/'bStats/config.yml').write_text('enabled: false\n')
    (region/'regions.yml').write_text(fixtures['REGIONS'])
    for jar in (args.plugin, args.qa_jar, args.worldguard, args.worldedit):
        shutil.copy2(jar, plugins)
    (work/'eula.txt').write_text('eula=true\n')
    (work/'whitelist.json').write_text(fixtures['WHITELIST'])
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
level-type=minecraft:flat
generate-structures=false
view-distance=3
simulation-distance=3
max-players=2
motd=Isolated ChestFlow Silk QA
""")
    java = str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
    log = work/'scenario.log'
    with log.open('wb') as out:
        process = subprocess.Popen([java,'-Dchestflow.qa.phase=silk-life','-Dterminal.jline=false',
                                    '-Dterminal.ansi=false','-Xms512M','-Xmx1500M','-jar','paper.jar','--nogui'],
                                   cwd=work,stdin=subprocess.PIPE,stdout=out,stderr=subprocess.STDOUT)
        a=b=None
        def wait_for(marker, timeout=30):
            deadline=time.monotonic()+timeout
            while time.monotonic()<deadline:
                content=log.read_text(errors='replace')
                if 'QA FAIL' in content:
                    raise RuntimeError(content[content.rfind('QA FAIL'):][:1500])
                if marker in content:
                    return
                if process.poll() is not None:
                    raise RuntimeError('Test server exited before '+marker)
                time.sleep(.05)
            raise TimeoutError('Timed out waiting for '+marker)
        try:
            wait_for('Done (',90)
            a=Client('QAOwning',args.port)
            b=Client('QAVisitor',args.port)
            end=time.monotonic()+30
            while not (a.ready.is_set() and b.ready.is_set()):
                if a.error or b.error or time.monotonic()>end:
                    raise RuntimeError('Native clients did not join')
                time.sleep(.05)
            for marker,client,x,z in [('VISITOR_PLACE',b,10,5),('DENIED_PLACE',a,3,4),
                                       ('OWNER_PLACE',a,8,5),('DISTANCE_PLACE',a,15,5),
                                       ('ADJACENT_BARREL',a,11,2),('DOUBLE_CHEST',a,14,2)]:
                wait_for('QA READY '+marker)
                until=time.monotonic()+6
                while abs(client.position[0]-(x+.5))>.2 or abs(client.position[2]-(z-1.5))>.2:
                    if time.monotonic()>until: raise RuntimeError('Expected native client teleport not confirmed: '+marker)
                    time.sleep(.05)
                time.sleep(.3)
                client.right_click(x,79,z)
            wait_for('QA COMPLETE SILK_LIFE')
            print('\n'.join(line for line in log.read_text(errors='replace').splitlines() if 'QA PASS' in line or 'QA COMPLETE' in line))
        finally:
            if a: a.close()
            if b: b.close()
            if process.poll() is None:
                try: process.stdin.write(b'stop\n');process.stdin.flush()
                except BrokenPipeError: pass
                try: process.wait(25)
                except subprocess.TimeoutExpired: process.terminate();process.wait(10)
        if process.returncode:
            raise RuntimeError(f'Server exited with code {process.returncode}; inspect {log}')
        if (plugins/'EXA-ChestFlow/state.running').exists():
            raise RuntimeError('Clean shutdown marker persisted unexpectedly')
if __name__=='__main__':
    main()
