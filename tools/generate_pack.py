"""Build 1.20.1 pack from pinned upstream art, preserving author credits."""
import base64, json, pathlib, zipfile, re
import cairosvg
from weapon_models import original_models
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
    for override in data.get('overrides',[]):
        ref=override.get('model','')
        if ref.startswith('magic:'):magic_model(ref.split(':',1)[1])
    return 'magic:'+name
def external(vendor_name, name):
    source=vendor/vendor_name/'assets/minecraft'
    data=json.loads((source/'models/item'/f'{name}.json').read_text(encoding='utf-8'))
    data.pop('parent',None)
    data.pop('overrides',None)
    data.get('display',{}).pop('on_shelf',None)
    for key,value in list(data.get('textures',{}).items()):
        if value.startswith('#'):continue
        texture=value.split(':',1)[-1]
        copy(f'assets/jsp/textures/item/{vendor_name}/{texture}.png',source/'textures'/(texture+'.png'))
        data['textures'][key]=f'jsp:item/{vendor_name}/{texture}'
    for el in data.get('elements',[]):
        rot=el.get('rotation')
        if rot and 'angle' not in rot:
            assert rot.get('x',0)==0 and abs(rot.get('y',0))==180 and rot.get('z',0)==0
            origin=rot['origin'];lo,hi=el['from'],el['to']
            el['from']=[2*origin[0]-hi[0],lo[1],2*origin[2]-hi[2]]
            el['to']=[2*origin[0]-lo[0],hi[1],2*origin[2]-lo[2]]
            faces={}
            for face,f in el['faces'].items():
                mapped={'north':'south','south':'north','east':'west','west':'east'}.get(face,face)
                if face in ('up','down'):f['rotation']=(f.get('rotation',0)+180)%360
                faces[mapped]=f
            el['faces']=faces;el.pop('rotation')
        elif rot and rot.get('angle',0)==0:el.pop('rotation')
    dest=f'item/{vendor_name}/{name}'
    put('assets/jsp/models/'+dest+'.json',data)
    return 'jsp:'+dest
blade=external('lins','netherite_sword')
goldblade=external('hardware','golden_sword')
diamondblade=external('hardware','diamond_sword')
bow=external('hardware','bow')
crossbow=external('hardware','crossbow')
spear=external('hardware','trident')
mace=external('hardware','mace')
staff=magic_model('wands/staff_gandalf')
magicka_staff=magic_model('wands/staff_magicka')
moon=magic_model('wands/moon_wand')
magma=magic_model('wands/magmawand')
green=magic_model('wands/green_wand')
crystal=magic_model('wands/crystalball')
wolf_staff=magic_model('wands/staff_wolf')
lix_staff=magic_model('wands/lixwglow')
riven_staff=magic_model('wands/rivenglow')
longbow=magic_model('bows/longbow/longbow_standby')
egypt_bow=magic_model('bows/egypt/egypt')
skinny_bow=magic_model('bows/skinny/bow')
hookshot=magic_model('wands/hookshot')
dagger=bb('ww1_bayonet')
katana=bb('katana')
lance=bb('pso2_lance1')
nunchaku=bb('ninja_nunchaku')
ninja_claw=bb('ninja_claw')
ninja_baton=bb('ninja_baton')
greatsword=bb('greatsword_mineral')
foulblade=bb('dod_foul_blade')
odachi=bb('odachi')
fox_dagger=bb('young_kitsune_dagger')
sai=bb('ninja_sai')
fightstick=bb('bamboo_fightstick')
baton=bb('toothed_macuahuitl')
axe=bb('pso2_axe1')
ornate_sword=bb('pso2_sword1')
horse_lance=bb('horse_lance')
horse_axe=bb('horse_axe')
original=original_models()
for name,data in original.items():
    put(f'assets/jsp/models/item/original/{name}.json',data)
def own(name):return 'jsp:item/original/'+name
sets=[
    ([diamondblade,greatsword,foulblade,odachi,axe,mace],'iron_sword'),
    ([staff,magicka_staff,green,moon,magma,crystal],'blaze_rod'),
    ([bow,longbow,egypt_bow,skinny_bow,own('emerald_recurve'),own('astral_recurve')],'bow'),
    ([dagger,fox_dagger,katana,sai,ninja_claw,own('shadow_fang')],'iron_sword'),
    ([goldblade,diamondblade,ornate_sword,own('radiant_blade'),own('seraph_blade'),own('celestial_blade')],'iron_sword'),
    ([moon,green,magma,wolf_staff,lix_staff,riven_staff],'blaze_rod'),
    ([spear,lance,horse_lance,own('storm_lance'),own('solar_lance'),own('astral_lance')],'iron_sword'),
    ([fightstick,nunchaku,ninja_claw,own('iron_fist'),own('jade_fist'),own('astral_fist')],'iron_sword'),
]
overrides={m:[] for m in ('iron_sword','blaze_rod','bow','paper','compass','gold_nugget','amethyst_shard','phantom_membrane')}
for job,(models,base) in enumerate(sets):
    for rank,model in enumerate(models):
        overrides[base].append({'predicate':{'custom_model_data':1000+job*10+rank},'model':model})
art=[
('delapouite/person','dfba72'),('delapouite/strong-man','6cc8db'),('lorc/crossed-swords','e4bc63'),('lorc/fireball','ce8ef1'),('lorc/anvil','e6b66a'),('lorc/cog','82cda4'),('lorc/crystal-ball','7bb6f1'),('delapouite/exit-door','df8d85'),('lorc/fire-wave','bc87e3'),('delapouite/running-shoe','83d7df'),('lorc/compass','f0cb80'),('lorc/castle','dfba72'),('delapouite/castle-ruins','82cda4'),
('lorc/open-book','dfba72'),('lorc/conversation','8ed5ef'),('lorc/scroll-unfurled','e8c879'),('lorc/hourglass','a8d5b1'),('lorc/engagement-ring','f0cb80'),('lorc/engagement-ring','a9d5b1'),('lorc/engagement-ring','86c8f1'),('lorc/engagement-ring','bb91e8'),('lorc/engagement-ring','ffd577'),('lorc/engagement-ring','ff777f'),('lorc/gem-necklace','f0cb80'),('lorc/gem-necklace','a9d5b1'),('lorc/gem-necklace','86c8f1'),('lorc/gem-necklace','bb91e8'),('lorc/gem-necklace','ffd577'),('lorc/gem-necklace','ff777f'),('lorc/wing-cloak','f0cb80'),('lorc/wing-cloak','a9d5b1'),('lorc/wing-cloak','86c8f1'),('lorc/wing-cloak','bb91e8'),('lorc/wing-cloak','ffd577'),('lorc/wing-cloak','ff777f'),('lorc/locked-chest','ebc67a'),
('lorc/checked-shield','b8d8ef'),('lorc/archery-target','ffca74'),('lorc/crown-coin','ecc875')]
for idx,(source,color) in enumerate(art):
    name='menu_compass' if idx==10 else 'menu_'+str(idx)
    svg=(icons/(source+'.svg')).read_text(encoding='utf-8')
    # Recolor authored foreground; keep the original SVG shapes and black backing.
    svg=re.sub(r'#fff(?:fff)?\b','#'+color,svg,flags=re.I)
    tex='assets/jsp/textures/item/'+name+'.png'
    files[tex]=cairosvg.svg2png(bytestring=svg.encode(),output_width=64,output_height=64)
    model='jsp:item/'+name
    put('assets/jsp/models/item/'+name+'.json',{'parent':'minecraft:item/generated','textures':{'layer0':model}})
    if idx==10:
        base='compass';cmd=9000
    elif source=='lorc/locked-chest':
        base='paper';cmd=9117
    elif source in ('lorc/checked-shield','lorc/archery-target'):
        base='paper';cmd=9118 if source=='lorc/checked-shield' else 9119
    elif source=='lorc/crown-coin':
        base='paper';cmd=9120
    elif idx>=17:
        accessory=(idx-17)//6;rank=(idx-17)%6
        base=('gold_nugget','amethyst_shard','phantom_membrane')[accessory];cmd=9300+accessory*10+rank
    else:
        base='paper';cmd=9100+idx
    overrides[base].append({'predicate':{'custom_model_data':cmd},'model':model})
for base,ov in overrides.items():
    model={'parent':'minecraft:item/handheld' if base in ('iron_sword','blaze_rod') else 'minecraft:item/generated','textures':{'layer0':'minecraft:item/'+('compass_16' if base=='compass' else base)},'overrides':ov}
    if base=='bow':
        model['overrides']=[{'predicate':{'pulling':1},'model':'minecraft:item/bow_pulling_0'},{'predicate':{'pulling':1,'pull':.65},'model':'minecraft:item/bow_pulling_1'},{'predicate':{'pulling':1,'pull':.9},'model':'minecraft:item/bow_pulling_2'}]+ov
    if base=='compass':
        model['overrides']=[{'predicate':{'angle':i/32},'model':f'minecraft:item/compass_{i:02d}'} for i in range(1,32)]+ov
    put('assets/minecraft/models/item/'+base+'.json',model)
def validate_model(ref, seen=None):
    seen=set() if seen is None else seen
    if ref in seen:return
    seen.add(ref)
    ns,name=ref.split(':',1)
    path=f'assets/{ns}/models/{name}.json'
    if path not in files:
        assert ns=='minecraft',f'Missing model {ref}'
        return
    d=json.loads(files[path])
    for el in d.get('elements',[]):
        assert all(-16<=x<=32 for x in el['from']+el['to']),(ref,'coordinates')
        rot=el.get('rotation')
        assert not rot or (rot.get('angle') in [-45,-22.5,0,22.5,45] and rot.get('axis') in 'xyz'),(ref,'rotation')
    for tex in d.get('textures',{}).values():
        if tex.startswith('#'):continue
        ns2,name2=tex.split(':',1) if ':' in tex else ('minecraft',tex)
        assert ns2=='minecraft' or f'assets/{ns2}/textures/{name2}.png' in files,(ref,tex)
    if d.get('parent'):validate_model(d['parent'] if ':' in d['parent'] else 'minecraft:'+d['parent'],seen)
    for override in d.get('overrides',[]):
        model=override.get('model')
        if model:validate_model(model if ':' in model else 'minecraft:'+model,seen)
manifest=[]
for job,(models,base) in enumerate(sets):
    assert len(set(models))==6, f'Class {job} repeats a weapon model across rarity ranks'
    for rank,ref in enumerate(models):
        cmd=1000+job*10+rank
        assert any(x['predicate'].get('custom_model_data')==cmd and x['model']==ref for x in overrides[base])
        validate_model(ref)
        manifest.append({'job':job,'rank':rank,'base':base,'cmd':cmd,'model':ref})
for accessory,base in enumerate(('gold_nugget','amethyst_shard','phantom_membrane')):
    for rank in range(6):
        cmd=9300+accessory*10+rank;ref=f'jsp:item/menu_{17+accessory*6+rank}'
        assert any(x['predicate'].get('custom_model_data')==cmd and x['model']==ref for x in overrides[base]),(base,cmd)
        validate_model(ref)
assert len(manifest)==48 and len({entry['cmd'] for entry in manifest})==48
assert {entry['model'] for entry in manifest if entry['model'].startswith('jsp:item/original/')}=={own(name) for name in original}
for name,data in original.items():
    assert len(data['elements'])>=9 and all(key in data['display'] for key in ('gui','firstperson_righthand','thirdperson_righthand'))
    assert all(face['texture'][1:] in data['textures'] for el in data['elements'] for face in el['faces'].values()),name
    assert all(len(el['from'])==3 and len(el['to'])==3 and all(lo<hi for lo,hi in zip(el['from'],el['to'])) for el in data['elements']),name
    validate_model(own(name))
assert len(original)==12
for base in ('iron_sword','blaze_rod','bow'):
    expected=[entry['cmd'] for entry in manifest if entry['base']==base]
    actual=[entry['predicate']['custom_model_data'] for entry in overrides[base]]
    assert actual==sorted(expected),(base,'CMD order matters for Minecraft threshold matching')
put('jsp-weapon-manifest.json',{'schema':1,'weapons':manifest})
print('Verified 48 class/rank weapons and 18 accessory type/rank model bindings with textures')
put('pack.mcmeta',{'pack':{'pack_format':15,'description':'JSP RPG | Weapon Variety 0.109.0'}})
copy('CREDITS.md','docs/ASSET-LICENSES.md')
with zipfile.ZipFile(OUT,'w',zipfile.ZIP_DEFLATED) as z:
    for path,data in sorted(files.items()):
        info=zipfile.ZipInfo(path,(2020,1,1,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;z.writestr(info,data)
print(f'Generated {OUT} ({len(files)} files, {OUT.stat().st_size} bytes)')
