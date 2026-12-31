"""Small protocol-777 test clients, only localhost disposable test server."""
import socket, struct, hashlib, threading, time, traceback

def vi(n):
    n &= 0xffffffff
    b=bytearray()
    while n>127:
        b.append((n&127)|128); n >>= 7
    b.append(n)
    return bytes(b)

def readvi(b, i=0):
    v=0
    for j in range(5):
        if i+j>=len(b): return None
        x=b[i+j]; v|=(x&127)<<(7*j)
        if not x&128: return v,i+j+1
    raise ValueError('bad varint')

def string(s):
    b=s.encode();return vi(len(b))+b

class Client:
    def __init__(self,name,port=25582):
        self.name=name;self.port=port;self.sock=socket.create_connection(('127.0.0.1',port),timeout=10)
        self.sock.settimeout(.05)
        self.buf=bytearray();self.phase='login';self.ready=threading.Event();self.stop=threading.Event()
        self.lock=threading.Lock();self.screen=None;self.content=None;self.error=None;self.history=[]; self.chats=[]; self.state_ids={}; self.sign_editors=[]; self.teleports=0; self.seq=0; self.position=[0.0]*5
        self.send(0,vi(777)+string('localhost')+struct.pack('>H',port)+vi(2))
        uid=bytearray(hashlib.md5(('OfflinePlayer:'+name).encode()).digest());uid[6]=(uid[6]&15)|0x30;uid[8]=(uid[8]&63)|0x80
        self.send(0,string(name)+uid)
        self.t=threading.Thread(target=self.run,daemon=True);self.t.start()
    def send(self,pid,payload=b''):
        b=vi(pid)+payload
        with self.lock:
            self.sock.sendall(vi(len(b))+b)
    def run(self):
        try:
            last=time.monotonic()
            while not self.stop.is_set():
                try:
                    d=self.sock.recv(65536)
                    if not d: raise EOFError('closed')
                    self.buf.extend(d)
                except socket.timeout: pass
                while self.buf:
                    h=readvi(self.buf)
                    if h is None: break
                    size,i=h
                    if size>16*1024*1024: raise ValueError('oversize')
                    if len(self.buf)<i+size: break
                    b=bytes(self.buf[i:i+size]);del self.buf[:i+size]
                    pid,j=readvi(b); self.handle(pid,b[j:])
                now=time.monotonic()
                if self.phase=='play' and now-last>=.05:
                    self.send(0x0d);last=now
        except Exception as e:
            if not self.stop.is_set():
                self.error=repr(e); print(self.name,'FAIL',repr(e),flush=True); traceback.print_exc()
            self.stop.set()
    def handle(self,pid,p):
        if self.phase=='login':
            print(self.name,self.phase,hex(pid),len(p),flush=True)
            if pid==2:
                self.send(3);self.phase='config'
                self.send(0,string('en_us')+bytes([3])+vi(0)+bytes([1,0x7f])+vi(1)+bytes([0,1])+vi(0))
            elif pid==0: raise ValueError('login disconnect '+p.hex())
            elif pid==3: raise ValueError('unexpected compression')
        elif self.phase=='config':
            if pid!=7:print(self.name,self.phase,hex(pid),len(p),flush=True)
            if pid==0xf:self.send(7,vi(0))
            elif pid==3:self.send(3);self.phase='play'
            elif pid==4:self.send(4,p)
            elif pid==5:self.send(5,p)
            elif pid==2:raise ValueError('config disconnect '+p.hex())
        else:
            if pid==0x49:
                teleport_id,j=readvi(p)
                coords=struct.unpack_from('>ddd',p,j)+struct.unpack_from('>ff',p,j+48)
                flags=struct.unpack_from('>I',p,j+56)[0]
                self.position=[value+(self.position[i] if flags&(1<<i) else 0.0) for i,value in enumerate(coords)]
                self.send(0,vi(teleport_id)+struct.pack('>dddff',*self.position));self.send(0x2c)
                self.teleports+=1;self.ready.set();print(self.name,'teleport',teleport_id,flush=True)
            elif pid==0x2d:self.send(0x1c,p)
            elif pid==0x3e:self.send(0x2d,p)
            elif pid==0xb:self.send(0xb,struct.pack('>f',5.0))
            elif pid==0x20:raise ValueError('play disconnect '+p.hex())
            elif pid==0x3d:
                packed=struct.unpack_from('>Q',p)[0];side=readvi(p,8)[0]
                self.sign_editors.append((packed,side));print(self.name,'SIGN_EDITOR',packed,side,flush=True)
            elif pid==0x3c:
                self.screen=readvi(p)[0];self.history.append(('open',self.screen,p.hex()))
                print(self.name,'SCREEN',self.screen,p.hex()[:300],flush=True)
            elif pid==0x11:
                self.history.append(('close',readvi(p)[0],p.hex()));self.screen=None
                print(self.name,'CLOSE',p.hex(),flush=True)
            elif pid in (0x12,0x14):
                cid,j=readvi(p);state,k=readvi(p,j);self.state_ids[cid]=state
                if pid==0x12:self.content=p;self.history.append(('content',cid,p.hex()))
                else:self.history.append(('slot',cid,p.hex()))
            elif pid==0x7c:self.chats.append(p); print(self.name,'CHAT',p[:350],flush=True)
            elif pid==0x32: print(self.name,'JOIN',flush=True)
    def command(self,c): self.send(7,string(c))
    def close_screen(self):
        if self.screen is not None:
            self.send(0x13,vi(self.screen));self.screen=None
    def shift_click(self,slot):
        assert self.screen is not None
        self.send(0x12,vi(self.screen)+vi(self.state_ids[self.screen])+struct.pack('>hb',slot,0)+vi(1)+vi(0)+b'\x00')
    def left_click(self,slot):
        assert self.screen is not None
        self.send(0x12,vi(self.screen)+vi(self.state_ids[self.screen])+struct.pack('>hb',slot,0)+vi(0)+vi(0)+b'\x00')
    def special_click(self,slot,button,mode):
        assert self.screen is not None
        self.send(0x12,vi(self.screen)+vi(self.state_ids[self.screen])+struct.pack('>hb',slot,button)+vi(mode)+vi(0)+b'\x00')
    def sneak(self,enabled):
        self.send(0x2b, bytes([32 if enabled else 0]))
    def right_click(self,x,y,z):
        self.seq+=1;sequence=self.seq
        packed=((x&0x3ffffff)<<38)|((z&0x3ffffff)<<12)|(y&0xfff)
        self.send(0x42,vi(0)+struct.pack('>Q',packed)+vi(1)+struct.pack('>fff??',.5,1.0,.5,False,False)+vi(sequence))
    def update_sign(self,x,y,z,lines,side):
        assert len(lines)==4 and side in (0,1)
        packed=((x&0x3ffffff)<<38)|((z&0x3ffffff)<<12)|(y&0xfff)
        self.send(0x3e,struct.pack('>Q',packed)+b''.join(string(line) for line in lines)+vi(side))
    def close(self):
        self.stop.set();self.sock.close();self.t.join(1)
