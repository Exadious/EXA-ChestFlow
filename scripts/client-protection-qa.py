#!/usr/bin/env python3
"""Real two-client and WorldGuard test of a local, disposable Paper 26.3 server.

Requires an extracted/cached Paper runtime (paper.jar, versions/, libraries/, cache/),
a built ChestFlow JAR, and the two checksum-pinned EngineHub release JARs.
No real accounts, external servers, production worlds or third-party client libraries.
"""
import argparse
import hashlib
import os
from pathlib import Path
import re
import shutil
import struct
import subprocess
import tempfile
import threading
import time
import zipfile

from qa_protocol_777 import Client, readvi

WG_SHA = "63cd44720f57312dc23bdeddab8996c4a9453f977ed7fece546fedb916e42291"
WE_SHA = "e0ce67d870ad1fef8a40dd9d7926360caf3bb44722438545d6b20b55f82a0c91"
REGIONS = """regions:
  qa-denied:
    min: {x: 0, y: 78, z: 0}
    max: {x: 4, y: 85, z: 4}
    members: {}
    owners: {}
    flags: {chest-access: deny, use: deny, interact: deny}
    type: cuboid
    priority: 10
  qa-use-only:
    min: {x: 5, y: 78, z: 0}
    max: {x: 6, y: 85, z: 4}
    members: {}
    owners: {}
    flags: {chest-access: allow, use: allow, interact: allow, build: deny}
    type: cuboid
    priority: 10
"""
WHITELIST = '[{"uuid":"c0136c95-fd10-36b9-b14f-0d5454b95692","name":"QAOwning"},{"uuid":"7867e513-cf8d-3eff-b160-334635dc6fc2","name":"QAVisitor"}]'

def digest(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()

def wait(pred, msg, timeout=8):
    until = time.monotonic() + timeout
    while time.monotonic() < until:
        if pred():
            return
        time.sleep(.05)
    raise AssertionError(msg)

def check(ok, label):
    if not ok:
        raise AssertionError(label)
    print("QA PASS", label, flush=True)

def cmd(process, text, delay=.4):
    process.stdin.write((text + "\n").encode())
    process.stdin.flush()
    time.sleep(delay)

def send(client, command):
    client.command(command)
    time.sleep(.5)

def contains(client, text, start=0):
    return any(text.encode() in p for p in client.chats[start:])

def open_count(client):
    return sum(t[0] == 'open' for t in client.history)

def tp(process, client, x, z):
    prev = client.teleports
    cmd(process, f'tp {client.name} {x} 80 {z} 0 0')
    wait(lambda: client.teleports > prev, 'teleport not acknowledged')
    time.sleep(.4)

def item_count(process, log, client):
    offset = log.stat().st_size
    cmd(process, f'clear {client.name} minecraft:diamond 0')
    def find():
        content = log.read_bytes()[offset:].decode(errors='replace')
        found = re.search(r'Found (\d+) matching item\(s\) on player '+client.name, content)
        if found:
            return int(found.group(1))
        if f'No items were found on player {client.name}' in content:
            return 0
        return None
    wait(lambda: find() is not None, f'missing authoritative item count for {client.name}')
    return find()

def slot_observed(client, start, slot, count):
    for typ, screen, data in client.history[start:]:
        if typ != 'slot' or screen != client.screen:
            continue
        p = bytes.fromhex(data)
        _, i = readvi(p)
        _, j = readvi(p, i)
        if struct.unpack_from('>h', p, j)[0] == slot and readvi(p, j+2)[0] == count:
            return True
    return False

def run_scenario(process, log, port, version):
    a = b = None
    try:
        wait(lambda: 'Done (' in log.read_text(errors='replace'), 'server not ready', 90)
        check(all(s in log.read_text(errors='replace') for s in (
            'Enabling WorldGuard v7.0.22', 'Enabling WorldEdit v7.4.6',
            'Enabling EXA-ChestFlow v'+version)), 'Exact plugins enabled')
        a = Client('QAOwning', port)
        b = Client('QAVisitor', port)
        wait(lambda: a.ready.is_set() and b.ready.is_set(), 'both clients must enter play', 30)
        time.sleep(2)
        check(not a.error and not b.error, 'Two actual native protocol-777 clients concurrently connected')
        cmd(process, 'fill 0 79 0 12 79 5 stone')
        cmd(process, 'setblock 2 80 2 chest')
        cmd(process, 'setblock 5 80 2 chest')
        cmd(process, 'setblock 8 80 2 chest')
        cmd(process, 'setblock 7 80 4 barrel')
        cmd(process, 'setblock 6 80 4 hopper[facing=east]')
        tp(process, a, 2.5, .5)
        tp(process, b, 9.5, .5)
        n = open_count(a)
        base = len(a.chats)
        send(a, 'cl add DeniedLink')
        check(contains(a, 'Right-click', base), 'Protection plugin requests permission-sensitive interaction')
        a.right_click(2, 80, 2)
        time.sleep(1)
        check(open_count(a) == n and contains(a, "can't open that here", base), 'WorldGuard explicitly denies protected chest interaction')
        base = len(a.chats)
        send(a, 'cl list')
        check(not contains(a, 'DeniedLink', base), 'WorldGuard denied registration; no network created')
        tp(process, a, 5.5, .5)
        # WorldGuard allows opening but denies building. Native chest access is
        # deliberately still permitted; ChestFlow configuration must not be.
        # Overwrite/consume any outstanding pending link before plain access.
        base = len(a.chats)
        send(a, 'cl add UseOnlyQA')
        a.right_click(5, 80, 2)
        time.sleep(1)
        check(contains(a, "don't have permission", base) and not contains(a, 'Linked', base), 'Opening-only region cannot be claimed as virtual storage')
        base = len(a.chats)
        send(a, 'cl list')
        check(not contains(a, 'UseOnlyQA', base), 'Denied use-only registration leaves no network')
        a.right_click(5, 80, 2)
        wait(lambda: a.screen is not None, 'ordinary native chest use was blocked')
        check(a.screen is not None, 'Ordinary chest opening still works in use-only region')
        a.close_screen()
        tp(process, a, 8.5, .5)
        base = len(a.chats)
        send(a, 'cl add SharedQA')
        a.right_click(8, 80, 2)
        time.sleep(1)
        check(contains(a, 'Linked', base), 'Allowed physical node registered through real interaction')
        tp(process, a, 7.5, 2.5)
        base = len(a.chats)
        send(a, 'cl add SharedQA')
        a.right_click(7, 80, 4)
        time.sleep(.7)
        check(contains(a, 'Linked', base), 'Second allowed node registered next to use-only hopper')
        base = len(a.chats)
        send(a, 'cl port SharedQA')
        a.right_click(6, 80, 4)
        time.sleep(.7)
        check(contains(a, "don't have permission", base) and not contains(a, 'authorized', base), 'Use-only hopper cannot be configured as linked port')
        send(a, 'chestflow filter create QAFilter')
        send(a, 'chestflow filter add QAFilter minecraft:diamond')
        base = len(a.chats)
        send(a, 'chestflow filter apply allow QAFilter')
        a.right_click(6, 80, 4)
        time.sleep(.7)
        check(contains(a, "don't have permission", base) and not contains(a, 'Named filter applied', base), 'Use-only hopper rejects filter configuration')
        # Depot grants must include permission on the exact adjacent rail, not only
        # the otherwise permitted linked chest. Replace the disposable QA hopper.
        cmd(process, 'setblock 6 80 4 rail[shape=north_south]')
        base = len(a.chats)
        send(a, 'cl depot collect SharedQA')
        a.right_click(7, 80, 4)
        time.sleep(.7)
        check(contains(a, 'rail you may build on', base) and not contains(a, 'Minecart depot:', base), 'Allowed node cannot create depot on a build-denied rail')
        cmd(process, 'setblock 6 80 4 air')
        cmd(process, 'setblock 7 80 3 rail[shape=north_south]')
        base = len(a.chats)
        send(a, 'cl depot collect SharedQA')
        a.right_click(7, 80, 4)
        time.sleep(.7)
        check(contains(a, 'Minecart depot: COLLECT', base), 'Actual owner configures exact permitted rail through command and interaction')
        base = len(b.chats)
        send(b, 'cl depot off QAOwning:SharedQA')
        check(contains(b, "don't have permission", base) and not contains(b, 'Right-click', base), 'Unrelated client cannot revoke depot grant')
        base = len(a.chats)
        send(a, 'cl depot off SharedQA')
        a.right_click(7, 80, 4)
        time.sleep(.7)
        check(contains(a, 'Minecart depot: OFF', base), 'Owner revokes grant through real client')
        def title(client, name):
            return any(t[0]=='open' and t[1]==client.screen and name.encode() in bytes.fromhex(t[2])
                       for t in reversed(client.history) if t[0]=='open')
        def click(client, slot, expected):
            old = open_count(client)
            client.left_click(slot)
            wait(lambda: open_count(client)>old and title(client,expected) and client.screen in client.state_ids,
                 'expected management screen: '+expected)
        send(a, 'cl resize 2 SharedQA')
        send(a, 'cl page 2 SharedQA')
        wait(lambda: a.screen is not None, 'owner page not opened')
        check(any(t[0]=='open' and b'(2/2)' in bytes.fromhex(t[2]) for t in a.history), 'Owner opens actual second inventory page')
        nb = open_count(b)
        send(b, 'cl page 2 QAOwning:SharedQA')
        check(open_count(b) == nb, 'Private page denies unrelated client')
        a.close_screen()
        tp(process,a,8.5,.5)
        a.sneak(True)
        time.sleep(.3)
        a.right_click(8,80,2)
        wait(lambda: title(a,'Manage | SharedQA') and a.screen in a.state_ids,'owner sneak-right-click did not open management')
        a.sneak(False)
        check(title(a,'Manage | SharedQA'), 'Real empty-hand sneaking owner opens management locally')
        click(a,16,'ChestFlow | SharedQA pages')
        click(a,1,'(2/2)')
        send(a, 'cl members add SharedQA QAVisitor')
        send(b, 'cl page 2 QAOwning:SharedQA')
        wait(lambda: b.screen is not None, 'member page not opened')
        check(a.screen is not None and b.screen is not None and any(t[0]=='open' and b'(2/2)' in bytes.fromhex(t[2]) for t in b.history), 'Owner and member simultaneously view same virtual page')
        b.close_screen()
        tp(process,b,8.5,.5)
        b.sneak(True)
        time.sleep(.3)
        b.right_click(8,80,2)
        wait(lambda: title(b,'ChestFlow | SharedQA pages') and b.screen in b.state_ids,'member sneak-right-click did not open storage pages')
        b.sneak(False)
        check(title(b,'ChestFlow | SharedQA pages'), 'Real sneaking direct member retains page chooser, not owner menu')
        click(b,1,'(2/2)')
        cmd(process, 'give QAOwning minecraft:diamond 10')
        check(item_count(process, log, a)==10 and item_count(process, log, b)==0, 'Exactly ten real items issued to owner')
        start = len(b.history)
        a.shift_click(81)
        wait(lambda: slot_observed(b, start, 0, 10), 'second client did not receive ten-item slot update')
        check(item_count(process, log, a)==0 and item_count(process, log, b)==0, 'Actual shift-click deposits ten items and propagates slot update to second client')
        t = threading.Thread(target=a.shift_click, args=(0,))
        t.start()
        b.shift_click(0)
        t.join()
        time.sleep(.7)
        ca, cb = item_count(process, log, a), item_count(process, log, b)
        check(ca+cb==10 and sorted((ca,cb))==[0,10], 'Concurrent extraction conserves exactly ten items; one winner and one empty result')
        send(a, 'cl members remove SharedQA QAVisitor')
        wait(lambda: b.screen is None, 'revoked member inventory stayed open')
        check(a.screen is not None, 'Revocation closes only the member view')
        nb = open_count(b)
        send(b, 'cl page 2 QAOwning:SharedQA')
        check(open_count(b) == nb, 'Revoked member cannot reopen page')
        # Owner management uses actual inventory packets, not synthetic Bukkit events.
        send(a, 'cl manage SharedQA')
        wait(lambda: title(a,'Manage | SharedQA') and a.screen in a.state_ids, 'management hub did not open')
        check(title(a,'Manage | SharedQA'), 'Owner opens real management inventory')
        nb = open_count(b)
        send(b, 'cl manage QAOwning:SharedQA')
        check(open_count(b)==nb, 'Unrelated client cannot open owner management')
        click(a, 10, 'Members | SharedQA')
        check(title(a,'Members | SharedQA'), 'Owner opens native member selection')
        a.shift_click(0)
        time.sleep(.5)
        send(b, 'cl page 2 QAOwning:SharedQA')
        check(open_count(b)==nb, 'Shift click cannot grant direct access')
        click(a, 0, 'Members | SharedQA')
        send(b, 'cl page 2 QAOwning:SharedQA')
        wait(lambda: b.screen is not None,'GUI-granted member cannot open network')
        check(title(b,'(2/2)'), 'GUI direct grant permits actual member page')
        nb = open_count(b)
        send(b, 'cl manage QAOwning:SharedQA')
        check(open_count(b)==nb, 'Direct member cannot enter management')
        click(a, 0, 'Members | SharedQA')
        wait(lambda: b.screen is None,'GUI-revoked view did not close')
        check(b.screen is None, 'GUI direct revoke immediately closes member view')
        # An outdated grant control must not revoke a grant made by command.
        send(a, 'cl members add SharedQA QAVisitor')
        click(a, 0, 'Members | SharedQA')
        send(b, 'cl page 2 QAOwning:SharedQA')
        wait(lambda: b.screen is not None,'stale grant incorrectly revoked access')
        check(b.screen is not None, 'Stale grant click cannot reverse a newer command grant')
        click(a,49,'Manage | SharedQA')
        click(a,12,'Manage | SharedQA')
        click(a,10,'Members | SharedQA')
        click(a,0,'Members | SharedQA')
        check(b.screen is not None, 'Direct revoke retains independent public access')
        click(a,49,'Manage | SharedQA')
        click(a,12,'Manage | SharedQA')
        wait(lambda:b.screen is None,'making private did not close unrelated viewer')
        check(b.screen is None, 'GUI private setting closes now-unrelated client')
        offline='00000000-0000-0000-0000-000000000001'
        send(a, 'cl members add SharedQA '+offline)
        click(a,10,'Members | SharedQA')
        check(offline.encode() in a.content,'Existing offline grant is displayed by UUID without a known name')
        click(a,0,'Members | SharedQA')
        base=len(a.chats)
        send(a,'cl members list SharedQA')
        check(contains(a,'Members: []',base),'Offline direct grant can be revoked in real management menu')
        click(a,49,'Manage | SharedQA')
        click(a,16,'ChestFlow | SharedQA pages')
        click(a,1,'(2/2)')
        check(title(a,'(2/2)'), 'Management storage pages preserve original pagination')
        check(item_count(process,log,a)+item_count(process,log,b)==10,
              'Management actions conserve actual player diamond stock')
        # Actual configuration reload closes invalidated virtual viewers/editors
        # and discards pending configuration clicks even if the feature returns.
        config = log.parent/'plugins/EXA-ChestFlow/config.yml'
        def toggle_feature(name, enabled):
            text = config.read_text()
            new, changed = re.subn(r'^  '+re.escape(name)+r': (?:true|false)$',
                                  '  '+name+': '+str(enabled).lower(), text, count=1, flags=re.M)
            if changed != 1:
                raise AssertionError('Expected test configuration key: '+name)
            config.write_text(new)
            cmd(process, 'chestflow reload')
        cmd(process, 'setblock 10 80 2 chest')
        base = len(a.chats)
        send(a, 'cl add ReloadPending')
        check(contains(a, 'Right-click', base), 'Owner has pending command-and-click link before reload')
        toggle_feature('chestlinks', False)
        wait(lambda: a.screen is None, 'disabled linked inventory remained open')
        check(a.screen is None, 'Disabling chestlinks via real reload closes actual virtual view')
        toggle_feature('chestlinks', True)
        tp(process, a, 10.5, .5)
        base = len(a.chats)
        a.right_click(10, 80, 2)
        wait(lambda: a.screen is not None, 'ordinary chest did not open after pending reload')
        check(not contains(a, 'Linked', base), 'Reload invalidates stale pending link even after reenabling')
        a.close_screen()
        base = len(a.chats)
        send(a, 'cl list')
        check(not contains(a, 'ReloadPending', base), 'Stale configuration click did not create a network')
        cmd(process, 'setblock 11 80 4 crafting_table')
        tp(process, a, 11.5, 2.5)
        base = len(a.chats)
        send(a, 'ac add ReloadCraft')
        a.right_click(11, 80, 4)
        time.sleep(.7)
        check(contains(a, 'Linked', base), 'Real owner registers independent AutoCraft table')
        send(a, 'ac manage ReloadCraft')
        wait(lambda: title(a,'Manage | ReloadCraft') and a.screen in a.state_ids, 'AutoCraft management did not open')
        click(a,16,'Recipe | ReloadCraft')
        check(title(a,'Recipe | ReloadCraft'), 'AutoCraft owner management reaches the actual recipe editor')
        send(a, 'ac open ReloadCraft')
        wait(lambda: a.screen is not None, 'real recipe editor did not open')
        check(any(t[0]=='open' and b'Recipe | ReloadCraft' in bytes.fromhex(t[2]) for t in a.history), 'Real native player opens ghost recipe editor')
        # Scoped parties through native ghost controls. Existing commands create
        # named groups while the GUI manages memberships and stable network IDs.
        a.close_screen()
        tp(process,a,10.5,.5)
        send(a,'cl add PrivateQA')
        a.right_click(10,80,2)
        time.sleep(.6)
        send(a,'chestflow party create Farm Workers')
        send(a,'chestflow party menu')
        wait(lambda:title(a,'ChestFlow | Parties') and a.screen in a.state_ids,'party hub did not open')
        click(a,0,'Party | Farm Workers')
        click(a,10,'Party members | Farm Workers')
        click(a,0,'Party members | Farm Workers')
        check(b'Cancel invitation' in a.content,'Owner invites an online player from actual party member GUI')
        send(b,'chestflow party menu')
        wait(lambda:title(b,'ChestFlow | Parties') and b.screen in b.state_ids,'invite hub did not open')
        check(b'Accept invitation' in b.content,'Actual invited player sees explicit acceptance control')
        nb=open_count(b)
        b.shift_click(0)
        time.sleep(.4)
        send(b,'cl page 2 QAOwning:SharedQA')
        check(open_count(b)==nb,'Shift-click cannot accept a party invite or grant storage')
        click(b,0,'ChestFlow | Parties')
        # Owner still sees old cancel-invitation icon. It must not kick a
        # now-accepted member after their independent acceptance.
        click(a,0,'Party members | Farm Workers')
        check(b'Remove member' in a.content,'Stale invitation control does not kick accepted member')
        send(b,'cl page 2 QAOwning:SharedQA')
        wait(lambda:title(b,'(2/2)'),'accepted party member cannot open shared storage')
        check(title(b,'(2/2)'),'Actual accepted party grants default owner-wide access')
        click(a,49,'Party | Farm Workers')
        click(a,12,'Party | Farm Workers')
        wait(lambda:b.screen is None,'switching to empty selected scope retained old access')
        check(b.screen is None,'Switching to selected scope closes unrelated storage view')
        nb=open_count(b)
        send(b,'cl open QAOwning:PrivateQA')
        check(open_count(b)==nb,'Unselected private network denied')
        click(a,16,'Party networks | Farm Workers')
        check(b'PrivateQA' in a.content and b'SharedQA' in a.content and b'ReloadCraft' in a.content,
              'Owner sees chest and craft networks in selected-scope GUI')
        click(a,1,'Party networks | Farm Workers')
        send(b,'cl page 2 QAOwning:SharedQA')
        wait(lambda:title(b,'(2/2)'),'selected network share did not grant real access')
        nb=open_count(b)
        send(b,'cl open QAOwning:PrivateQA')
        check(open_count(b)==nb and title(b,'(2/2)'),'Selected network grants only that storage, not another owner network')
        send(b,'chestflow party revoke Farm Workers -> chest QAOwning:SharedQA')
        check(b.screen is not None,'Non-owner party mutation cannot revoke selected access')
        send(a,'chestflow party grant Farm Workers -> chest PrivateQA')
        click(a,1,'Party networks | Farm Workers')
        send(b,'cl open QAOwning:PrivateQA')
        wait(lambda:title(b,'ChestFlow | PrivateQA'),'stale grant reversed newly granted network')
        check(title(b,'ChestFlow | PrivateQA'),'Stale network grant refreshes without revocation')
        click(a,0,'Party networks | Farm Workers')
        wait(lambda:b.screen is None,'selected GUI revoke left unrelated view open')
        check(b.screen is None,'Party network revoke closes newly unauthorized view')
        send(a,'cl members add SharedQA QAVisitor')
        send(b,'cl page 2 QAOwning:SharedQA')
        wait(lambda:title(b,'(2/2)'),'independent direct grant failed')
        click(a,0,'Party networks | Farm Workers')
        check(b.screen is not None,'Independent direct membership survives party network revoke')
        send(a,'cl members remove SharedQA QAVisitor')
        wait(lambda:b.screen is None,'direct grant revoke left unrelated view open')
        check(b.screen is None,'Removing final independent grant closes storage')
        click(a,2,'Party networks | Farm Workers')
        base=len(a.chats)
        send(a,'chestflow party show Farm Workers')
        check(contains(a,'CRAFT ReloadCraft',base),'Selected craft network persisted under its actual kind')
        send(b,'ac menu')
        wait(lambda:title(b,'ChestFlow crafting') and b.screen in b.state_ids,'shared craft browse not open')
        check(b'ReloadCraft' in b.content,'Accepted party member sees selected craft network in real browse menu')
        b.close_screen()
        click(a,49,'Party | Farm Workers')
        click(a,12,'Party | Farm Workers')
        send(b,'cl open QAOwning:PrivateQA')
        wait(lambda:title(b,'ChestFlow | PrivateQA'),'all-scope did not restore owner-wide access')
        check(title(b,'ChestFlow | PrivateQA'),'All-scope switch restores owner-wide access')
        send(b,'chestflow party menu')
        wait(lambda:title(b,'ChestFlow | Parties') and b.screen in b.state_ids,'member party menu not open')
        click(b,0,'Party | Farm Workers')
        check(b'Leave party' in b.content and b'Members and invitations' not in b.content,'Member details expose leave, not owner controls')
        click(b,22,'ChestFlow | Parties')
        b.close_screen()
        nb=open_count(b)
        send(b,'cl open QAOwning:PrivateQA')
        check(open_count(b)==nb,'Leaving through member UI revokes owner-wide access')
        click(a,10,'Party members | Farm Workers')
        click(a,0,'Party members | Farm Workers')
        click(a,0,'Party members | Farm Workers')
        send(b,'chestflow party menu')
        wait(lambda:title(b,'ChestFlow | Parties') and b.screen in b.state_ids,'party menu unavailable after cancelled invite')
        check(b'Accept invitation' not in b.content,'Owner can cancel pending invitation before acceptance')
        b.close_screen()
        send(a,'ac open ReloadCraft')
        wait(lambda:title(a,'Recipe | ReloadCraft'),'recipe editor not reopened before reload')
        toggle_feature('autocraft', False)
        wait(lambda: a.screen is None, 'disabled AutoCraft ghost editor remained open')
        check(a.screen is None, 'Reload closes stale recipe editor immediately')
        send(a, 'cl page 2 SharedQA')
        wait(lambda: a.screen is not None, 'independent chestlink did not reopen')
        check(a.screen is not None, 'Chestlink page remains available with AutoCraft disabled')
        check(not a.error and not b.error, 'Both client sessions stayed connected')
        check('WorldGuard protection check failed' not in log.read_text(errors='replace'), 'WorldGuard public API resolved throughout, no fail-closed error masking tests')
        print('QA COMPLETE CLIENT_PROTECTION', flush=True)
    finally:
        if a:
            a.close()
        if b:
            b.close()

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--paper-runtime', required=True, type=Path)
    parser.add_argument('--plugin', required=True, type=Path)
    parser.add_argument('--worldguard', required=True, type=Path)
    parser.add_argument('--worldedit', required=True, type=Path)
    parser.add_argument('--port', type=int, default=25582)
    args = parser.parse_args()
    if os.environ.get('RUN_PAPER_QA_EULA') != 'true':
        parser.error('Set RUN_PAPER_QA_EULA=true only for your authorized disposable test server.')
    if digest(args.worldguard) != WG_SHA or digest(args.worldedit) != WE_SHA:
        parser.error('WorldGuard/WorldEdit release checksum mismatch')
    with zipfile.ZipFile(args.plugin) as jar:
        version = re.search(r'^version:\s*[\'"]?([^\'"\s]+)', jar.read('plugin.yml').decode(), re.M).group(1)
    work = Path(tempfile.mkdtemp(prefix='chestflow-client-qa-'))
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
    (region/'regions.yml').write_text(REGIONS)
    for jar in (args.plugin, args.worldguard, args.worldedit):
        shutil.copy2(jar, plugins)
    (work/'eula.txt').write_text('eula=true\n')
    (work/'whitelist.json').write_text(WHITELIST)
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
motd=Isolated ChestFlow QA
""")
    java = str(Path(os.environ['JAVA_HOME'])/'bin/java') if 'JAVA_HOME' in os.environ else 'java'
    log = work/'scenario.log'
    with log.open('wb') as out:
        process = subprocess.Popen([java,'-Dterminal.jline=false','-Dterminal.ansi=false','-Xms512M','-Xmx1500M','-jar','paper.jar','--nogui'],cwd=work,stdin=subprocess.PIPE,stdout=out,stderr=subprocess.STDOUT)
        try:
            run_scenario(process,log,args.port,version)
        finally:
            if process.poll() is None:
                process.stdin.write(b'stop\n')
                process.stdin.flush()
                try:
                    process.wait(20)
                except subprocess.TimeoutExpired:
                    process.terminate()
                    process.wait(10)
        if process.returncode:
            raise RuntimeError(f'Server exited with code {process.returncode}; inspect {log}')

if __name__=='__main__':
    main()
