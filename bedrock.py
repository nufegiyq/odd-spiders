# The Bedrock half of the pack. The same formulas as Rig.java. Each creature is its own custom mob.
DOWN=.56
def write(w,LOOKS):
    g_=lambda q: f"{round(q,4)+0:g}"; V='variable.'; t='query.life_time'; ents=[]
    for name,L in LOOKS.items():
        P=lambda n: f"query.property('spider:{n}')"; n=len(L['feet']); cyc=lambda: f"{V}c"
        ease=lambda a,to,k: f"{V}{a} = {V}{a} + ({to} - {V}{a}) * math.min(1, query.delta_time * {k});"
        # Bedrock counts four for every block walked, so one of its steps is four sixteenths
        pre=[ease('cl',P('climb'),7),ease('ar',P('air'),9),ease('bt',P('bite'),14),ease('v',f"math.min(1, query.modified_move_speed) * 4 * (1 - {V}cl) + 3.2 * {P('climb')}",8),
             f"{V}hy = math.clamp(query.target_y_rotation, -{g_(L['look'])}, {g_(L['look'])});",f"{V}hp = math.clamp(query.target_x_rotation, -40, 40);",
             f"{V}sz = -math.min(1, {V}v * 2) * math.clamp(3 + {V}v * 1.1, 3, 7.5);",f"{V}sz = {V}v < 0.05 ? 0 : {V}sz;",
             f"{V}p = math.mod({V}p + math.min(0.5, query.delta_time * 20 * {V}v * {DOWN} / (2 * math.max(1, math.abs({V}sz)))), 1);",
             f"{V}wa = ({P('wall')} * 90 - 90) - query.body_y_rotation;",f"{V}wa = {P('climb')} > 0 ? {V}wa - 360 * math.floor(({V}wa + 180) / 360) : {V}wb;",f"{V}wb = {V}wa;"]
        L2=[f"{V}m = math.min(1, math.abs({V}sz) / 4);",f"{V}bo = 0.35 * {V}m * math.cos({V}p * 720);",f"{V}ti = {g_(L['bite'])} * {V}bt + 9 * {V}ar + 0.8 * math.sin({t} * 70);",f"{V}ro = 1.3 * {V}m * math.sin({V}p * 360) + {g_(L['sway'])} * (1 - {V}m) * math.sin({t} * 55);"]
        A={}
        def put(b,x=0,y=0,z=0,px=0,py=0,pz=0):
            s=lambda q: q if isinstance(q,str) else g_(q); neg=lambda q: '0' if s(q)=='0' else f"-({s(q)})"
            A[b]={"rotation":[neg(x),neg(y),s(z)]}
            if any(s(q)!='0' for q in(px,py,pz)): A[b]["position"]=[neg(px),s(py),s(pz)]
        a=V+'bt'
        put('root',x=f"90 * {V}cl",y=f"-{V}wa * {V}cl",px=f"(11.2 * {V}cl - 9 * math.sin(180 * {V}cl)) * math.sin({V}wa * {V}cl)",py=f"13 * {V}cl",pz=f"(9 * math.sin(180 * {V}cl) - 11.2 * {V}cl) * math.cos({V}wa * {V}cl)")
        put('body',x=f"{g_(L['pitch'])} * (1 - 0.75 * {V}cl) + {V}ti",z=V+'ro',py=V+'bo',pz=f"-{g_(L['lunge'])} * {a}"); put('neck',x=f"{g_(-L['pitch'])} * (1 - 0.75 * {V}cl)"); put('head',x=f"{g_(L['head'])} - {V}hp * 0.7 - {V}ti",y=f"-{V}hy")
        put('abd',x=f"{g_(L['abd'])} + 1.4 * math.sin({t} * 90) - 5 * {V}ar")
        if name=='mantis':
            for q in'rl': put('arm_'+q,x=f"42 * {a} + 1.5 * math.sin({t} * 80)"); put('fore_'+q,x=f"-62 * {a}"); put('claw_'+q,x=f"78 * {a}")
        for sg,q in((1,'r'),(-1,'l')):
            for i,((fx,fz),(hx,hy,hz)) in enumerate(zip(L['feet'],L['hipsat'])):
                k=q+str(i); ph=((i+(0 if q=='l' else 1))%2)*.5+.03*i; front=i*2<n; z=lambda e: f"{V}{e}{k}"
                fy=f"{V}ar * {7 if front else 2}"; fzz=f"{V}ar * {-4 if front else 4}"
                if i==0 and n>2: fy+=f" + 7 * {a}"; fzz+=f" - 5 * {a}"
                L2+=[f"{z('q')} = math.mod({V}p + {g_(ph)}, 1);",f"{z('k')} = math.max(0, {z('q')} - {DOWN}) / {g_(1-DOWN)};",f"{z('u')} = {z('q')} < {DOWN} ? 1 - 2 * {z('q')} / {DOWN} : -math.cos({z('k')} * 180);",
                     f"{z('h')} = {V}bo - ({g_(hz)}) * math.sin({V}ti) + ({g_(sg*hx)}) * math.sin({V}ro);",
                     f"{z('y')} = {g_(hy)} + {z('h')} - ({g_(L['lift'])} * {V}m * math.sin({z('k')} * 180) + {fy});",
                     f"{z('z')} = {g_(fz-hz)} + {z('u')} * {V}sz + {fzz} + {g_(L['lunge'])} * {a};",f"{z('r')} = math.sqrt({g_((fx-hx)**2)} + {z('z')} * {z('z')});",
                     f"{z('b')} = math.acos(math.min(0.998, math.sqrt({z('r')} * {z('r')} + {z('y')} * {z('y')}) / {g_(L['leg'])}));"]
                put('thigh_'+k,x=f"math.atan2({z('r')}, {z('y')}) + {z('b')}",y=f"math.atan2({g_(-sg*(fx-hx))}, -{z('z')})",py=z('h'),pz=f"-{g_(L['lunge'])} * {a}"); put('shin_'+k,x=f"-2 * {z('b')}")
        names=[f"{e}{q}{i}" for e in'qkuhyzrb' for q in'rl' for i in range(n)]+['cl','ar','bt','v','hy','hp','sz','p','wa','wb','m','bo','ti','ro']
        w(f'bpack/animations/{name}.json',{"format_version":"1.8.0","animations":{f"animation.oddspider.{name}":{"loop":True,"bones":A}}})
        w(f'bpack/entity/{name}.entity.json',{"format_version":"1.10.0","minecraft:client_entity":{"description":{"identifier":f"oddspiders:{name}","materials":{"default":"entity_emissive_alpha"},"textures":{"default":f"textures/entity/spider_{name}"},"geometry":{"default":f"geometry.oddspider.{name}"},
          "scripts":{"initialize":[f"{V}{x} = 0;" for x in names],"pre_animation":pre+L2,"animate":["all"]},"animations":{"all":f"animation.oddspider.{name}"},"render_controllers":["controller.render.oddspider"]}}})
    w('bpack/render_controllers/spider.json',{"format_version":"1.8.0","render_controllers":{"controller.render.oddspider":{"geometry":"Geometry.default","materials":[{"*":"Material.default"}],"textures":["Texture.default"]}}})
    w('bpack/manifest.json',{"format_version":2,"header":{"name":"Odd spiders","description":"New looks for spiders","uuid":"3f0a7c1e-92d4-4a5b-8e61-0c7d5b2f9a14","version":[0,1,0],"min_engine_version":[1,21,0]},"modules":[{"type":"resources","uuid":"a84e6b20-1d7f-4c39-b5a2-f36e0d918c57","version":[0,1,0]}]})
    w('bpack/textures/textures_list.json',[f"textures/entity/spider_{k}" for k in LOOKS])
