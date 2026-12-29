"""Build 1.20.1 pack from pinned upstream art, preserving author credits."""
import base64, json, pathlib, zipfile, re
import cairosvg
OUT=pathlib.Path('src/main/resources/jsp-pack.zip')
OUT.parent.mkdir(parents=True,exist_ok=True)
files={}
def put(path,obj):
    files[path]=json.dumps(obj,ensure_ascii=False,separators=(',',':')).encode()
def copy(path,source):
    files[path]=pathlib.Path(source).read_bytes()
vendor=pathlib.Path('vendor')
krab=vendor/'krab'
magic=vendor/'magic'/'src/1.20'
icons=vendor/'icons'
def bb(name):
    d=json.loads((krab/'tools'/f'{name}.bbmodel').read_text(encoding='utf-8'))
    assert d['meta']['model_format']=='java_block'
    width,height=d['resolution']['width'],d['resolution']['height']
    textures={}
    for i,t in enumerate(d['textures']):
        data=base64.b64decode(t['source'].split(',',1)[1])
        assert data.startswith(b'\x89PNG')
        path=f'jsp:item/krab/{name}_{i}'
        files[f'assets/jsp/textures/item/krab/{name}_{i}.png']=data
        textures[str(i)]=path
    textures['particle']=textures['0']
    elements=[]
    for src in d['elements']:
        if src.get('type')!='cube' or src.get('export') is False:continue
        el={k:src[k] for k in ['from','to']}
        assert all(-16<=v<=32 for v in el['from']+el['to']),name
        faces={}
        for face,f in src['faces'].items():
            index=f.get('texture')
            if index is None or index<0:continue
            uv=f['uv']
            ff={'uv':[uv[0]*16/width,uv[1]*16/height,uv[2]*16/width,uv[3]*16/height],'texture':'#'+str(index)}
            if f.get('rotation'):ff['rotation']=f['rotation']
            faces[face]=ff
        el['faces']=faces
        rotation=src.get('rotation',[0,0,0])
        nonzero=[(axis,v) for axis,v in zip('xyz',rotation) if v]
        if nonzero:
            assert len(nonzero)==1 and nonzero[0][1] in [-45,-22.5,22.5,45],name
            el['rotation']={'origin':src['origin'],'axis':nonzero[0][0],'angle':nonzero[0][1],'rescale':src.get('rescale',False)}
        if src.get('shade') is False:el['shade']=False
        elements.append(el)
    model={'parent':'minecraft:item/handheld','textures':textures,'elements':elements,'display':d.get('display',{}),'gui_light':'front'}
    put(f'assets/jsp/models/item/krab/{name}.json',model)
    return 'jsp:item/krab/'+name
def magic_model(name):
    path=f'assets/magic/models/{name}.json'
    if path in files:return 'magic:'+name
    data=json.loads((magic/path).read_text(encoding='utf-8'))
    put(path,data)
    parent=data.get('parent','')
    if parent.startswith('magic:'):magic_model(parent.split(':',1)[1])
    for tex in data.get('textures',{}).values():
        if tex.startswith('magic:'):
            target='assets/magic/textures/'+tex.split(':',1)[1]+'.png'
            copy(target,magic/target)
            if (magic/(target+'.mcmeta')).exists():copy(target+'.mcmeta',magic/(target+'.mcmeta'))
    return 'magic:'+name
swords=[bb(n) for n in ['old_world_damaged_sword','odachi','greatsword_mineral','dod_foul_blade','zeke_sword']]
daggers=[bb(n) for n in ['ninja_sai','young_kitsune_dagger']]
staves=[magic_model(n) for n in ['wands/staff_survival','wands/staff_magicka','wands/staff_wolf']]
bows=[magic_model(n) for n in ['bows/longbow/longbow_standby','bows/egypt/egypt']]
sets=[([swords[i] for i in [0,1,2,2,3,4]],'iron_sword'),([staves[i] for i in [0,0,1,1,2,2]],'blaze_rod'),([bows[i] for i in [0,0,0,1,1,1]],'bow'),([daggers[i] for i in [0,0,1,1,1,1]],'iron_sword')]
lance=bb('horse_lance')
claw=bb('ninja_claw')
sets.extend([
    ([swords[i] for i in [0,2,2,3,4,4]],'iron_sword'),
    ([staves[i] for i in [1,1,2,2,2,2]],'blaze_rod'),
    ([lance]*6,'iron_sword'),
    ([claw]*6,'iron_sword'),
])
overrides={m:[] for m in ('iron_sword','blaze_rod','bow','paper','compass')}
for job,(models,base) in enumerate(sets):
    for rank,model in enumerate(models):
        overrides[base].append({'predicate':{'custom_model_data':1000+job*10+rank},'model':model})
art=[
('delapouite/person','dfba72'),('delapouite/strong-man','6cc8db'),('lorc/crossed-swords','e4bc63'),('lorc/fireball','ce8ef1'),('lorc/anvil','e6b66a'),('lorc/cog','82cda4'),('lorc/crystal-ball','7bb6f1'),('delapouite/exit-door','df8d85'),('lorc/fire-wave','bc87e3'),('delapouite/running-shoe','83d7df'),('lorc/compass','f0cb80'),('lorc/castle','dfba72'),('delapouite/castle-ruins','82cda4'),
('lorc/open-book','dfba72'),('lorc/conversation','8ed5ef'),('lorc/scroll-unfurled','e8c879'),('lorc/hourglass','a8d5b1')]
for idx,(source,color) in enumerate(art):
    name='menu_compass' if idx==10 else 'menu_'+str(idx)
    svg=(icons/(source+'.svg')).read_text(encoding='utf-8')
    # Recolor authored foreground; keep the original SVG shapes and black backing.
    svg=re.sub(r'#fff(?:fff)?\b','#'+color,svg,flags=re.I)
    tex='assets/jsp/textures/item/'+name+'.png'
    files[tex]=cairosvg.svg2png(bytestring=svg.encode(),output_width=64,output_height=64)
    model='jsp:item/'+name
    put('assets/jsp/models/item/'+name+'.json',{'parent':'minecraft:item/generated','textures':{'layer0':model}})
    base='compass' if idx==10 else 'paper'
    overrides[base].append({'predicate':{'custom_model_data':9000 if idx==10 else 9100+idx},'model':model})
for base,ov in overrides.items():
    model={'parent':'minecraft:item/handheld' if base in ('iron_sword','blaze_rod') else 'minecraft:item/generated','textures':{'layer0':'minecraft:item/'+('compass_16' if base=='compass' else base)},'overrides':ov}
    if base=='bow':
        model['overrides']=[{'predicate':{'pulling':1},'model':'minecraft:item/bow_pulling_0'},{'predicate':{'pulling':1,'pull':.65},'model':'minecraft:item/bow_pulling_1'},{'predicate':{'pulling':1,'pull':.9},'model':'minecraft:item/bow_pulling_2'}]+ov
    if base=='compass':
        model['overrides']=[{'predicate':{'angle':i/32},'model':f'minecraft:item/compass_{i:02d}'} for i in range(1,32)]+ov
    put('assets/minecraft/models/item/'+base+'.json',model)
put('pack.mcmeta',{'pack':{'pack_format':15,'description':'JSP RPG | community fantasy assets'}})
copy('CREDITS.md','docs/ASSET-LICENSES.md')
with zipfile.ZipFile(OUT,'w',zipfile.ZIP_DEFLATED) as z:
    for path,data in sorted(files.items()):
        info=zipfile.ZipInfo(path,(2020,1,1,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;z.writestr(info,data)
print(f'Generated {OUT} ({len(files)} files, {OUT.stat().st_size} bytes)')
