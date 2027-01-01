#!/usr/bin/env python3
"""Three real native clients exercise bounded membership/trust changes."""
import argparse,runpy,os,sys,time,json,uuid,hashlib,yaml
from pathlib import Path
repo=Path(__file__).resolve().parent.parent
sys.path.insert(0,str(repo/'scripts'));f=runpy.run_path(str(repo/'scripts/player-crash-qa.py'))
parser=argparse.ArgumentParser(description=__doc__)
for name in ('paper-runtime','plugin','worldguard','worldedit'):parser.add_argument('--'+name,required=True,type=Path)
parser.add_argument('--port',type=int,default=25622)
args=parser.parse_args()
if os.environ.get('RUN_PAPER_QA_EULA')!='true':parser.error('Only authorized isolated test servers.')
if not 1024<=args.port<=65535:parser.error('Invalid loopback port')
if f['digest'](args.paper_runtime/'paper.jar')!=f['PAPER_SHA'] or f['digest'](args.worldguard)!=f['fixtures']['WG_SHA'] or f['digest'](args.worldedit)!=f['fixtures']['WE_SHA']:parser.error('Pinned runtime/protection digest mismatch')
if yaml.__version__!='6.0.5':parser.error('Use scripts/requirements-recovery-audit.txt')
prod=args.plugin; production_sha=f['digest'](prod)
print('Exact production JAR SHA-256:',production_sha,flush=True)
work,data=f['prepare'](args,'membership-batch','native-three');state=data/'state.yml';props=work/'server.properties';props.write_text(props.read_text().replace('max-players=1','max-players=3'))
def offline(name):return str(uuid.UUID(bytes=hashlib.md5(('OfflinePlayer:'+name).encode()).digest(),version=3))
names=('QAOwning','QAVisitor','QAThird');owner,visitor,third=map(offline,names)
assert owner==f['OWNER_UUID']
whitelist=work/'whitelist.json';whitelist.write_text(json.dumps([{'uuid':offline(name),'name':name} for name in names]))
def snapshot():return yaml.safe_load(state.read_text())
def group(name):return next(n for n in snapshot()['networks'].values() if n['name']==name)
def members(name):return set(group(name)['members'])
def trusted():return set(snapshot().get('trust',{}).get(owner,[]))
def command(a,cmd,expected):
    n=len(a.chats);f['send'](a,cmd);f['wait'](lambda:f['contains'](a,expected,n),'Native command response missing: '+expected,20)
def open_vault(a):
    old=f['open_count'](a);f['send'](a,'cl open QAOwning:Bulk Vault');f['wait'](lambda:f['open_count'](a)>old and a.screen in a.state_ids,'Native remote vault did not open',10)
def deny_vault(a):
    before=f['open_count'](a);command(a,'cl open QAOwning:Bulk Vault','not accessible');assert f['open_count'](a)==before
def connect():
    out=[f['Client'](name,args.port) for name in names]
    for a in out:f['wait'](lambda:a.ready.is_set(),'Native client did not join: '+a.name,30)
    return out
log=work/'before.log';p=f['run_server'](work,'membership-three',log);clients=[]
try:
    f['wait'](lambda:'Done (' in log.read_text(errors='replace'),'Paper not ready',90);clients=connect();a,b,c=clients
    f['cmd'](p,'fill 7 79 -2 14 79 5 stone');f['cmd'](p,'setblock 10 80 2 barrel');f['cmd'](p,'setblock 11 80 2 crafting_table')
    for i,cl in enumerate(clients):f['tp'](p,cl,10.5+i,.5)
    command(a,'cl add Bulk Vault','Right-click');a.right_click(10,80,2);time.sleep(.6)
    command(a,'ac add Bulk Craft','Right-click');a.right_click(11,80,2);time.sleep(.6)
    f['check'](members('Bulk Vault')==set() and members('Bulk Craft')==set(),'Actual owner creates both multiword storage and crafting groups')
    start=f['digest'](state)
    command(a,'cl members add-many Bulk Vault -> QAVisitor UnknownPlayerQA','Unknown player')
    f['check'](f['digest'](state)==start and members('Bulk Vault')==set(),'Unknown after valid player refuses whole batch before persistence')
    command(a,'cl members add-many Bulk Vault -> QAVisitor '+visitor,'Repeated player')
    f['check'](f['digest'](state)==start,'Resolved name/UUID duplicate refuses all')
    command(a,'cl members add-many Bulk Vault -> QAVisitor QAOwning','Unknown player or own ID')
    f['check'](f['digest'](state)==start,'Owner self grant refuses all')
    command(a,'cl members add-many Bulk Vault -> QAVisitor QAThird','Member batch updated')
    f['check'](members('Bulk Vault')=={visitor,third},'Actual bounded batch grants two members in one structural checkpoint')
    open_vault(b);open_vault(c);f['check'](b.screen is not None and c.screen is not None,'Both actual third-party members can use remote storage')
    stable=f['digest'](state)
    command(a,'cl members add-many Bulk Vault -> QAVisitor QAThird','already included')
    command(b,'cl members remove-many QAOwning:Bulk Vault -> QAThird','permission')
    f['check'](f['digest'](state)==stable and members('Bulk Vault')=={visitor,third},'Existing-member and foreign-user requests refuse unchanged')
    command(a,'cl members remove-many Bulk Vault -> QAVisitor '+offline('UnlistedQA'),'not included')
    f['check'](members('Bulk Vault')=={visitor,third} and f['digest'](state)==stable,'Missing selected member refuses entire removal')
    command(a,'chestflow trust add QAThird','Trust updated')
    command(a,'cl members remove-many Bulk Vault -> QAVisitor QAThird','Member batch updated')
    f['wait'](lambda:b.screen is None,'Revoked native visitor view still open',15)
    f['check'](members('Bulk Vault')==set() and c.screen is not None,'Batch removal closes revoked visitor but preserves independently trusted native member view')
    c.close_screen();deny_vault(b);open_vault(c);c.close_screen()
    command(a,'chestflow trust add-many QAVisitor QAThird','already included')
    f['check'](trusted()=={third},'Existing trust member refuses entire grant')
    command(a,'chestflow trust remove QAThird','Trust updated')
    command(a,'chestflow trust add-many QAVisitor QAThird','Trust batch updated')
    f['check'](trusted()=={visitor,third},'Actual bulk owner-wide trust grants both members')
    open_vault(b);open_vault(c)
    command(a,'chestflow trust remove-many QAVisitor QAThird','Trust batch updated')
    f['wait'](lambda:b.screen is None and c.screen is None,'Both revoked native views not closed',15)
    f['check'](trusted()==set(),'Bulk trust removal closes both no-longer-authorized native views')
    command(a,'ac members add-many Bulk Craft -> QAVisitor QAThird','Member batch updated')
    f['check'](members('Bulk Craft')=={visitor,third},'Actual AutoCraft bulk member grant shares the same safe plan')
    command(a,'ac members remove-many Bulk Craft -> QAVisitor QAThird','Member batch updated')
    f['check'](members('Bulk Craft')==set(),'Actual AutoCraft bulk revoke persists')
    command(a,'cl members add Bulk Vault QAVisitor','Members updated')
    f['check'](members('Bulk Vault')=={visitor},'Legacy singular command remains compatible')
finally:
    for x in clients:x.close()
    f['stop'](p)
f['check'](not (data/'state.running').exists(),'Clean stop after actual bulk membership changes')
log=work/'restart.log';p=f['run_server'](work,'membership-three',log);clients=[]
try:
    f['wait'](lambda:'Done (' in log.read_text(errors='replace'),'Paper restart not ready',90);clients=connect();a,b,c=clients
    f['check'](members('Bulk Vault')=={visitor} and members('Bulk Craft')==set() and trusted()==set(),'Exact direct and trust state persists across actual restart')
    open_vault(b);deny_vault(c);f['check'](True,'Actual persisted member accesses storage; removed member cannot')
finally:
    for x in clients:x.close()
    f['stop'](p)
assert f['digest'](prod)==production_sha
print('QA COMPLETE MEMBERSHIP_BATCH_NATIVE',flush=True)
