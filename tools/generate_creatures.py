"""Bake FrenchKrab entity models + source animation keyframes into Java 1.20.1 item displays."""
import base64,json,math,pathlib,zipfile
import numpy as np
from scipy.spatial.transform import Rotation
root=pathlib.Path('src/main/resources')
pack=root/'jsp-pack.zip'
vendor=pathlib.Path('vendor/krab/mobs')
with zipfile.ZipFile(pack) as z: files={n:z.read(n) for n in z.namelist()}
def put(path,obj):files[path]=json.dumps(obj,separators=(',',':')).encode()
def vec(v):return np.array(v,dtype=float)
def transform(pos=(0,0,0),rot=(0,0,0),scale=(1,1,1)):
    a=np.eye(4);a[:3,:3]=Rotation.from_euler('xyz',rot,degrees=True).as_matrix()@np.diag(scale);a[:3,3]=pos;return a
def about(origin,rot,position,scale):
    return transform(vec(origin)+vec(position))@transform(rot=rot,scale=scale)@transform(-vec(origin))
def num(value,default):
    try:return float(value)
    except (ValueError,TypeError):return default
def sample(anim,uid,channel,t,default):
    keys=sorted((k for k in anim.get('animators',{}).get(uid,{}).get('keyframes',[]) if k['channel']==channel),key=lambda k:k['time'])
    if not keys:return vec(default)
    def value(k):
        point=k['data_points'][0]
        return vec([num(point.get(a,default[i]),default[i]) for i,a in enumerate('xyz')])
    if t<=keys[0]['time']:return value(keys[0])
    for a,b in zip(keys,keys[1:]):
        if t<=b['time']:
            f=(t-a['time'])/max(1e-8,b['time']-a['time'])
            if a.get('interpolation')=='step':f=0
            return value(a)*(1-f)+value(b)*f
    return value(keys[-1])
# Original asset IDs, normalized rendered sizes in blocks.
sources=[('sprout','tree_monster_small',2.5),('treant','tree_monster',4.0),('crab','krab',1.6),('hornbeast','goated',2.6)]
base='assets/minecraft/models/item/paper.json'
paper=json.loads(files[base]);lines=[];cmd=12000
for mid,source,height in sources:
    d=json.loads((vendor/(source+'.bbmodel')).read_text(encoding='utf-8'))
    cubes={e['uuid']:e for e in d['elements'] if e.get('type')=='cube'}
    groups={};parts=[]
    def walk(nodes,parents=()):
        for n in nodes:
            if isinstance(n,str):
                if n in cubes and cubes[n].get('export',True):parts.append((cubes[n],parents))
                continue
            name=n.get('name','').lower()
            if 'hitbox' in name or name.startswith(('tag_','mount','seat')) or n.get('export') is False:continue
            uid=n['uuid'];groups[uid]=n;walk(n.get('children',[]),parents+(uid,))
    walk(d['outliner'])
    assert parts and len(parts)<=64,(mid,len(parts))
    miny=min(float(c['from'][1]) for c,_ in parts)
    maxy=max(float(c['to'][1]) for c,_ in parts)
    unit=height/max(1,maxy-miny)
    tw,th=d['resolution']['width'],d['resolution']['height']
    textures={}
    for i,t in enumerate(d['textures']):
        path=f'jsp:item/creatures/{mid}/tex{i}'
        data=base64.b64decode(t['source'].split(',',1)[1])
        assert data.startswith(b'\x89PNG')
        files[f'assets/jsp/textures/item/creatures/{mid}/tex{i}.png']=data;textures[str(i)]=path
    textures['particle']=textures['0']
    specs=[]
    for c,parents in parts:
        lo,hi=vec(c['from']),vec(c['to']);center=(lo+hi)/2
        # Zero-thickness authored planes are kept; the renderer supports planar faces.
        size=np.maximum(hi-lo,0.025)
        factor=max(1,float(max(size))/15.5)
        faces={}
        for face,f in c['faces'].items():
            i=f.get('texture')
            if i is None or i<0:continue
            u=f['uv'];ff={'uv':[u[0]*16/tw,u[1]*16/th,u[2]*16/tw,u[3]*16/th],'texture':'#'+str(i)}
            if f.get('rotation'):ff['rotation']=f['rotation']
            faces[face]=ff
        if not faces:continue
        name=f'creatures/{mid}/part{len(specs)}'
        put(f'assets/jsp/models/item/{name}.json',{'textures':textures,'elements':[{'from':(8-size/(2*factor)).tolist(),'to':(8+size/(2*factor)).tolist(),'faces':faces}]})
        paper['overrides'].append({'predicate':{'custom_model_data':cmd},'model':'jsp:item/'+name})
        specs.append((cmd,c,parents,center,factor));cmd+=1
    lines.append('model '+mid+' '+str(len(specs))+' '+ ' '.join(str(q[0]) for q in specs))
    animations={a['name'].lower():a for a in d.get('animations',[])}
    for name in ('idle','walk','attack'):
        anim=animations.get(name) or animations.get('idle') or {}
        frames=max(1,min(60,math.ceil(float(anim.get('length',1))*10)))
        lines.append(f'anim {name} {frames}')
        for frame in range(frames):
            t=frame/10
            for _,c,parents,center,factor in specs:
                mat=np.eye(4)
                for uid in parents:
                    g=groups[uid];rot=vec(g.get('rotation',[0,0,0]))+sample(anim,uid,'rotation',t,[0,0,0])
                    mat=mat@about(g.get('origin',[0,0,0]),rot,sample(anim,uid,'position',t,[0,0,0]),sample(anim,uid,'scale',t,[1,1,1]))
                mat=mat@about(c.get('origin',[0,0,0]),c.get('rotation',[0,0,0]),[0,0,0],[1,1,1])
                pos=(mat@np.r_[center,1])[:3];pos[1]-=miny;pos*=unit
                basis=mat[:3,:3];scales=np.linalg.norm(basis,axis=0);scales=np.maximum(scales,1e-6)
                quat=Rotation.from_matrix(basis/scales).as_quat()
                scale=scales*factor*16*unit
                values=[*pos,*quat,*scale]
                assert np.all(np.isfinite(values))
                lines.append(' '.join(f'{x:.6f}' for x in values))
put(base,paper)
(root/'creature-frames.txt').write_text('\n'.join(lines)+'\n',encoding='utf-8')
with zipfile.ZipFile(pack,'w',zipfile.ZIP_DEFLATED) as z:
    for path,data in sorted(files.items()):
        info=zipfile.ZipInfo(path,(2020,1,1,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;z.writestr(info,data)
print('Baked four community creature models,',cmd-12000,'parts, source idle/walk/attack frames (linear interpolation)')
