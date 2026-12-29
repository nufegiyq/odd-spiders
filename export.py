# Turns the two models in models/ into one Java pack, one Bedrock pack and rig.txt (every bone, foot and number the plugin needs).
# Needs Pillow (pip install pillow).
import os,json,math,random,shutil,zipfile
from shapes import *
os.chdir(HERE); NS='oddspiders'; GLOW=60; n4=lambda q: round(q,4)+0
# ---- one entry per creature. The numbers that differ; Rig.java and bedrock.py share the formulas.
# y: height of the chest. pitch, head, abd: resting angles. bite: how the body tips when it bites. lunge: how far forward. sway: rocking when still. look: how far the head turns. top: how high his back is once he lies flat.
def spread(R_,ang): return [(math.sin(math.radians(a))*R_,-math.cos(math.radians(a))*R_*1.02) for a in ang]
LOOKS=dict(
 wolf=dict(P=Model('wolf'),y=8,pitch=0,head=0,abd=0,bite=13,lunge=4,sway=.5,look=30,lift=5,top=13.7,feet=spread(20,(33,68,110,146)),hips=[(4.4,.2,(-.36+.24*i)*10) for i in range(4)],leg=30,tall=0),
 mantis=dict(P=Model('mantis'),y=18.5,pitch=50,head=10,abd=-46,bite=-9,lunge=3,sway=3.2,look=60,lift=5,top=22.5,feet=[(18,-1),(16,20)],hips=[(2.6,-1,4),(2.6,-1,7)],leg=32,tall=34))
PATCH=dict(grn=0,horn=1); COLS=dict(grn=('6fa03c','7fb046','608e32'),horn=('1c1614','28201c'))
def patches_in(P): # small plain patches for thin rods, in a free corner of the creature's own texture
    r=random.Random(4)
    for n,k in PATCH.items():
        for y in range(16):
            for x in range(16): assert P.px[112+y][96+k*16+x][3]==0,(P.name,'no room for patches'); P.px[112+y][96+k*16+x]=h(r.choice(COLS[n]))+(255,)
def patch(t,a,b): x=96+PATCH[t]*16; f=lambda q: max(1,min(16,round(q))); return (x,112,x+f(a),112+f(b))
def rod(a,b,w,t): # a square rod in any direction: a box along z, tipped and turned
    D=sub(b,a); L=ln(D); return dict(c=tuple((a[i]+b[i])/2 for i in range(3)),size=(w,w,L),t=t,rot=(-math.degrees(math.asin(D[1]/L)),math.degrees(math.atan2(D[0],D[2])),0))
def rods(pts,w,t):
    out=[]
    for i,(a,b) in enumerate(zip(pts,pts[1:])): d=un(sub(b,a)); out.append(rod(v(a,d,-.15),v(b,d,.15),w[i] if isinstance(w,(list,tuple)) else w,t))
    return out
def inverse(m): R3=[[m[j][i] for j in range(3)] for i in range(3)]; return [R3[i]+[-sum(R3[i][k]*m[k][3] for k in range(3))] for i in range(3)]+[[0,0,0,1]]
def bones(name,L):
    """(bone, parent, pivot, drawn part or None, rods, item name). Resting place: chest level, legs hanging straight down."""
    P,Y=L['P'],L['y']; l=P.chest[2]; O=[('root',None,(0,0,0),None,[],None),('body','root',(0,Y,0),'body',[],'body'),('neck','body',(0,Y,-l/2),None,[],None)]
    fe=[]
    if name=='mantis':
        for sg in(1,-1): fe+=rods([(sg*x,y,z+l/2) for x,y,z in((1.5,4,-12),(4,10,-15),(8,14,-20))],[.8,.7],'grn')
    O+=[('head','neck',(0,Y,-l/2),'head',fe,'head'),('abd','body',(0,Y,l/2),'abd',[],'abd')]
    if name=='mantis': # the folded front legs, kept in the chest's own frame so they lean with it
        back=inverse(mul(tr(0,Y,0),rot(0,L['pitch'])))
        for sg,q in((1,'r'),(-1,'l')):
            a=pt(mul(tr(0,Y,0),rot(0,L['pitch'])),(sg*2.6,-1,-5)); k,e,f,g=(sg*9.5,11.5,-13),(sg*11,21.5,-16),(sg*10.4,16.5,-20.5),(sg*9.6,11.5,-23)
            sp=[]
            for u in(.25,.5,.75): c=tuple(k[i]*(1-u)+e[i]*u for i in range(3)); sp+=[(v(c,(0,-.4,-1),1.4),v(c,(0,-.4,-1),3))]
            a,k,e,f,g=[tuple(pt(back,p)) for p in(a,k,e,f,g)]; sp=[tuple(tuple(pt(back,p)) for p in s) for s in sp]; up=lambda p:(p[0],p[1]+Y,p[2]); rel=lambda o,pts:[sub(p,o) for p in pts]
            O+=[('arm_'+q,'body',up(a),None,rods(rel(a,[a,k]),3,'grn'),'arm_'+q),('fore_'+q,'arm_'+q,up(k),None,rods(rel(k,[k,e]),3.6,'grn')+[r_ for s in sp for r_ in rods(rel(k,s),.7,'horn')],'fore_'+q),('claw_'+q,'fore_'+q,up(e),None,rods(rel(e,[e,f,g]),[2.2,1.6],'grn'),'claw_'+q)]
    for sg,q in((1,'r'),(-1,'l')):
        for i,hp in enumerate(hips(L)): p=(sg*hp[0],hp[1],hp[2]); O+=[(f'thigh_{q}{i}','root',p,'thigh',[],'thigh'),(f'shin_{q}{i}',f'thigh_{q}{i}',(p[0],p[1]-L['leg']/2,p[2]),'shin',[],'shin')]
    return O
def hips(L): m=mul(tr(0,L['y'],0),rot(0,L['pitch'])); return [tuple(pt(m,p)) for p in L['hips']]
def local(L,part,c): # cube corner relative to its bone
    o=c['o']; l=L['P'].chest[2]; return (o[0],o[1],o[2]+dict(head=l/2,abd=-l/2).get(part,0)) # head and abdomen are drawn from the middle of the chest
def glowing(P,c,fc): # painted eyes: rectangles of glowing squares on one face
    u,w0,a,hh=P.faces(c)[fc]; on={(i,j):P.px[w0+j][u+i][:3] for j in range(hh) for i in range(a) if P.px[w0+j][u+i][3]==254}; out=[]
    while on:
        i,j=min(on,key=lambda t:(t[1],t[0])); w=1
        while (i+w,j) in on: w+=1
        d=1
        while all((i+x,j+d) in on for x in range(w)): d+=1
        for x in range(w):
            for y in range(d): del on[i+x,j+y]
        out.append((i,j,w,d,u,w0))
    return out
if __name__=='__main__':
    def w(p,o): os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(o,open(p,'w'),indent=1)
    for d in('jpack','bpack'): shutil.rmtree(d,ignore_errors=True)
    A=f'jpack/assets/{NS}'; os.makedirs(A+'/textures/item'); os.makedirs('bpack/textures/entity'); os.makedirs('jpack/assets/minecraft/textures/entity/spider')
    w('jpack/pack.mcmeta',{"pack":{"description":"New looks for spiders","min_format":97,"max_format":97}})
    # The game draws a spider's glowing eyes even when he is invisible (EyesLayer, 26.3). Blank, so they don't float inside the new body. Cave spiders keep painted eyes, without the glow.
    png([[(0,0,0,0)]*64 for _ in range(32)],'jpack/assets/minecraft/textures/entity/spider/spider_eyes.png')
    rig=[]; TINT=[{"type":"minecraft:custom_model_data","index":0,"default":16777215}]; allb={}
    for name,L in LOOKS.items():
        P=L['P']; patches_in(P)
        png([[(tuple(q[:3])+(255,)) if q[3] else (0,0,0,0) for q in r] for r in P.px],f'{A}/textures/item/{name}.png')
        png([[(tuple(q[:3])+((GLOW,) if q[3]==254 else (255,))) if q[3] else (0,0,0,0) for q in r] for r in P.px],f'bpack/textures/entity/spider_{name}.png')
        rig.append(' '.join(['look',name]+[f'{k}={n4(L[k])}' for k in('y','pitch','head','abd','bite','lunge','sway','look','lift','top','leg','tall')])); done=set(); geo=[]
        for i,(f,hp) in enumerate(zip(L['feet'],hips(L))): rig.append(' '.join(map(str,['leg',i,*map(n4,hp),*map(n4,f)])))
        for n,par,pv,part,rd,item in bones(name,L):
            els=[]; cubes=[]
            for c in (P.B[part]['cubes'] if part else ()):
                F=P.faces(c); f={k:(u,vv,u+a,vv+h_) for k,(u,vv,a,h_) in F.items()}; u1,v1,u2,v2=f['down']; f['down']=(u1,v2,u2,v1); o,s,i=local(L,part,c),c['size'],c['inflate']
                blank=lambda k:(lambda x,y,ww,hh: all(P.px[y+j][x+i_][3]==0 for j in range(hh) for i_ in range(ww)))(*F[k])
                els.append({"from":[n4(8+o[k]-i) for k in range(3)],"to":[n4(8+o[k]+s[k]+i) for k in range(3)],"faces":{k:{"uv":[q/8 for q in a],"texture":"#skin","tintindex":0} for k,a in f.items() if not blank(k)}}); uv={}
                for fc in('north','east','west','up'):
                    for gi,gj,gw,gh,u0,v0 in glowing(P,c,fc): # a thin plate in front of each glowing patch, lit by itself
                        W_,H_,D_=s; t=.03
                        if fc=='north': a,b=(o[0]+W_-gi-gw,o[1]+H_-gj-gh,o[2]-t),(o[0]+W_-gi,o[1]+H_-gj,o[2])
                        elif fc=='east': a,b=(o[0]+W_,o[1]+H_-gj-gh,o[2]+D_-gi-gw),(o[0]+W_+t,o[1]+H_-gj,o[2]+D_-gi)
                        elif fc=='west': a,b=(o[0]-t,o[1]+H_-gj-gh,o[2]+gi),(o[0],o[1]+H_-gj,o[2]+gi+gw)
                        else: a,b=(o[0]+gi,o[1]+H_,o[2]+gj),(o[0]+gi+gw,o[1]+H_+t,o[2]+gj+gh)
                        els.append({"from":[n4(8+q) for q in a],"to":[n4(8+q) for q in b],"light_emission":15,"shade":False,"faces":{fc:{"uv":[(u0+gi)/8,(v0+gj)/8,(u0+gi+gw)/8,(v0+gj+gh)/8],"texture":"#skin"}}})
                for k,(a1,b1,a2,b2) in f.items():
                    if not blank(k): uv[k]={"uv":[a2,b2],"uv_size":[a1-a2,b1-b2]} if k in('up','down') else {"uv":[a1,b1],"uv_size":[a2-a1,b2-b1]}
                q={"origin":[n4(-(o[0]+pv[0]+s[0])),n4(o[1]+pv[1]),n4(o[2]+pv[2])],"size":list(s),"uv":uv}
                if i: q["inflate"]=i
                cubes.append(q)
            for r in rd:
                c,s=r['c'],r['size']; F=dict(north=patch(r['t'],s[0],s[1]),south=patch(r['t'],s[0],s[1]),east=patch(r['t'],s[2],s[1]),west=patch(r['t'],s[2],s[1]),up=patch(r['t'],s[0],s[2]),down=patch(r['t'],s[0],s[2]))
                els.append({"from":[n4(8+c[i]-s[i]/2) for i in range(3)],"to":[n4(8+c[i]+s[i]/2) for i in range(3)],"rotation":{"origin":[n4(8+c[i]) for i in range(3)],**dict(zip('xyz',map(n4,r['rot'])))},"faces":{k:{"uv":[q/8 for q in a],"texture":"#skin","tintindex":0} for k,a in F.items()}})
                C=[c[i]+pv[i] for i in range(3)]; cubes.append({"origin":[n4(-C[0]-s[0]/2),n4(C[1]-s[1]/2),n4(C[2]-s[2]/2)],"size":[n4(x) for x in s],"pivot":[n4(-C[0]),n4(C[1]),n4(C[2])],"rotation":[n4(-r['rot'][0]),n4(-r['rot'][1]),n4(r['rot'][2])],"uv":{k:{"uv":[a,b],"uv_size":[a2-a,b2-b]} for k,(a,b,a2,b2) in F.items()}})
            if els and item not in done:
                done.add(item); assert all(-16<=q<=32 for e in els for q in e['from']+e['to']),(name,n,'too big for one piece')
                w(f'{A}/models/item/{name}_{item}.json',{"textures":{"skin":f"{NS}:item/{name}","particle":f"{NS}:item/{name}"},"elements":els}); w(f'{A}/items/{name}_{item}.json',{"model":{"type":"minecraft:model","model":f"{NS}:item/{name}_{item}","tints":TINT}})
            rig.append(' '.join(map(str,['bone',n,par or '-',*map(n4,pv),item if els else '-'])))
            g={"name":n,"pivot":[-pv[0]+0,pv[1],pv[2]]}
            if par: g["parent"]=par
            if cubes: g["cubes"]=cubes
            geo.append(g)
        allb[name]=[b[0] for b in bones(name,L)]
        w(f'bpack/models/entity/{name}.geo.json',{"format_version":"1.12.0","minecraft:geometry":[{"description":{"identifier":f"geometry.oddspider.{name}","texture_width":128,"texture_height":128,"visible_bounds_width":5,"visible_bounds_height":4,"visible_bounds_offset":[0,1,0]},"bones":geo}]})
    open('rig.txt','w').write('\n'.join(rig)+'\n')
    import bedrock; bedrock.write(w,{n:dict(L,hipsat=hips(L)) for n,L in LOOKS.items()})
    shutil.copy(f'{A}/textures/item/wolf.png','jpack/pack.png'); shutil.copy('jpack/pack.png','bpack/pack_icon.png')
    def pack(d,out): # fixed dates, so the same model always gives the same file
        with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
            for r,ds,fs in os.walk(d):
                ds.sort()
                for f in sorted(fs): i=zipfile.ZipInfo(os.path.relpath(os.path.join(r,f),d),(2026,1,1,0,0,0)); i.compress_type=zipfile.ZIP_DEFLATED; z.writestr(i,open(os.path.join(r,f),'rb').read())
    pack('jpack',f'{NS}-java.zip'); pack('bpack',f'{NS}.mcpack'); print({n:sum(1 for b in bones(n,L) if b[5]) for n,L in LOOKS.items()},'pieces; java',os.path.getsize(f'{NS}-java.zip'),'bedrock',os.path.getsize(f'{NS}.mcpack'))
