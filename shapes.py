# Small helpers for export.py: sums with points and turns, reading a model from models/, and writing PNG files.
import json,math,os,struct,zlib
from PIL import Image
HERE=os.path.dirname(os.path.abspath(__file__))
def h(c): return tuple(int(c[i:i+2],16) for i in (0,2,4))
v=lambda a,b,k=1: tuple(a[i]+b[i]*k for i in range(3)); sub=lambda a,b: v(a,b,-1); ln=lambda a: math.sqrt(sum(x*x for x in a)); un=lambda a: tuple(x/ln(a) for x in a)
def mul(a,b): return [[sum(a[i][k]*b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]
def tr(x,y,z): return [[1,0,0,x],[0,1,0,y],[0,0,1,z],[0,0,0,1]]
def rot(ax,d):
    c,s=math.cos(math.radians(d)),math.sin(math.radians(d)); m=tr(0,0,0); u,v=(ax+1)%3,(ax+2)%3; m[u][u]=c;m[v][v]=c;m[v][u]=s;m[u][v]=-s; return m
def pt(m,p): return [sum(m[i][k]*p[k] for k in range(3))+m[i][3] for i in range(3)]
class Model:
    """models/NAME.json: every box and where its paint is. models/NAME.png: the paint. An opacity of 254 marks what glows."""
    def __init__(s,name):
        d=json.load(open(f'{HERE}/models/{name}.json')); im=Image.open(f'{HERE}/models/{name}.png').convert('RGBA'); s.name=name; s.chest=d['chest']
        s.B={n:dict(cubes=c) for n,c in d['parts'].items()}; s.px=[[im.getpixel((x,y)) for x in range(128)] for y in range(128)]
    def faces(s,c):
        w,hh,d=c['size']; u,v=c['uv']
        return dict(east=(u,v+d,d,hh),north=(u+d,v+d,w,hh),west=(u+d+w,v+d,d,hh),south=(u+2*d+w,v+d,w,hh),up=(u+d,v,w,d),down=(u+d+w,v,w,d))
def png(px,path):
    raw=b''.join(b'\0'+b''.join(bytes(p) for p in r) for r in px); ch=lambda t,d: struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d))
    open(path,'wb').write(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',len(px[0]),len(px),8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw,9))+ch(b'IEND',b''))
