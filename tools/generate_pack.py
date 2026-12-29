"""Generate original JSP models and UI icons. Standard library only, no third-party assets."""
import json, struct, zlib, zipfile, pathlib, math
OUT=pathlib.Path('src/main/resources/jsp-pack.zip')
OUT.parent.mkdir(parents=True,exist_ok=True)
files={}
def put(path,obj):
    files[path]=json.dumps(obj,ensure_ascii=False,separators=(',',':')).encode('utf-8')
def png(path,w,h,pixels):
    def chunk(tag,data):
        return struct.pack('>I',len(data))+tag+data+struct.pack('>I',zlib.crc32(tag+data)&0xffffffff)
    raw=b''.join(b'\0'+bytes(c for px in pixels[y*w:(y+1)*w] for c in px) for y in range(h))
    files[path]=b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b'')
def rgb(hex):
    return tuple(bytes.fromhex(hex))
def shade(color,f):
    return tuple(max(0,min(255,round(v*f))) for v in color)
def texture(name,color):
    px=[]
    for y in range(16):
        for x in range(16):
            f=.75+.24*x/15+.11*((x+y)%7==0)+.10*(y in (0,15))
            px.append((*shade(color,f),255))
    png('assets/jsp/textures/item/'+name+'.png',16,16,px)
palette=['a5b2bd','7dc788','63b6fa','b684eb','f2c66d','f07177']
for n,c in enumerate(palette):
    texture('metal'+str(n),rgb(c))
    texture('edge'+str(n),shade(rgb(c),1.3))
    texture('gem'+str(n),shade(rgb(c),1.15))
texture('dark',rgb('263343'));texture('gold',rgb('bd914c'));texture('grip',rgb('52403f'));texture('string',rgb('c3c7c7'))
def elem(x1,y1,z1,x2,y2,z2,tex,rot=None):
    d={'from':[x1,y1,z1],'to':[x2,y2,z2],'faces':{f:{'uv':[0,0,16,16],'texture':'#'+tex} for f in ['north','south','east','west','up','down']}}
    if rot:d['rotation']={'origin':rot[0],'axis':rot[1],'angle':rot[2],'rescale':False}
    return d
def sword(dagger=False):
    tip=13 if dagger else 18
    return [elem(7,1,7,9,5,9,'grip'),elem(6.5,0,6.5,9.5,1.6,9.5,'gold'),elem(4.4,5,6.7,11.6,6.1,9.3,'dark'),elem(5,5.6,6.6,11,6.6,9.4,'gold'),elem(6.1,6.3,7.1,9.9,tip-2,8.9,'metal'),elem(6.1,6.4,7.05,6.6,tip-2,8.95,'edge'),elem(9.4,6.4,7.05,9.9,tip-2,8.95,'edge'),elem(6.8,tip-2,7.1,9.2,tip-1,8.9,'metal'),elem(7.3,tip-1,7.2,8.7,tip,8.8,'edge'),elem(7.5,7,6.8,8.5,tip-3,7.2,'dark'),elem(7,5.1,6.2,9,7,6.8,'gem'),elem(7,5.1,9.2,9,7,9.8,'gem')]
def staff():
    return [elem(7.2,0,7.2,8.8,13,8.8,'grip'),elem(6.8,0,6.8,9.2,1.3,9.2,'gold'),elem(6.9,5,6.9,9.1,6.3,9.1,'gold'),elem(6.9,10.5,6.9,9.1,12.5,9.1,'gold'),elem(5.3,12,6.6,6.5,17,9.4,'metal'),elem(9.5,12,6.6,10.7,17,9.4,'metal'),elem(5.8,16,6.7,10.2,17.2,9.3,'gold'),elem(6.5,13,6.5,9.5,16,9.5,'gem'),elem(7.1,16,7.1,8.9,18,8.9,'edge'),elem(6.8,13,6,9.2,15,6.5,'edge'),elem(6.8,13,9.5,9.2,15,10,'edge')]
def bow():
    return [elem(7,6,7,9,10,9,'grip'),elem(6.1,9,7.1,8.4,12.2,8.9,'metal'),elem(4.8,12,7.1,7,15,8.9,'metal'),elem(3.1,15,7.1,5.5,16.7,8.9,'gold'),elem(6.1,3.8,7.1,8.4,7,8.9,'metal'),elem(4.8,1,7.1,7,4,8.9,'metal'),elem(3.1,-.7,7.1,5.5,1,8.9,'gold'),elem(3.8,0,7.8,4.1,16,8.2,'string'),elem(6.5,7.1,6.5,9.5,8.9,7,'gem'),elem(6.5,7.1,9,9.5,8.9,9.5,'gem')]
display={'thirdperson_righthand':{'rotation':[0,-90,55],'translation':[0,4,0.5],'scale':[.85,.85,.85]},'thirdperson_lefthand':{'rotation':[0,90,-55],'translation':[0,4,.5],'scale':[.85,.85,.85]},'firstperson_righthand':{'rotation':[0,-90,25],'translation':[1.1,3.2,1.1],'scale':[.7,.7,.7]},'firstperson_lefthand':{'rotation':[0,90,-25],'translation':[1.1,3.2,1.1],'scale':[.7,.7,.7]},'gui':{'rotation':[12,-15,-38],'translation':[0,-.5,0],'scale':[.76,.76,.76]},'ground':{'translation':[0,3,0],'scale':[.45,.45,.45]},'fixed':{'rotation':[0,180,0],'scale':[.8,.8,.8]}}
overrides={m:[] for m in ('iron_sword','blaze_rod','bow','paper','compass')}
for job,(base,shape) in enumerate([('iron_sword',sword()),('blaze_rod',staff()),('bow',bow()),('iron_sword',sword(True))]):
    for rank in range(6):
        name=f'weapon_{job}_{rank}';cmd=1000+job*10+rank
        model={'textures':{'particle':f'jsp:item/metal{rank}',**{k:f'jsp:item/{k}{rank}' for k in ('metal','edge','gem')},**{k:f'jsp:item/{k}' for k in ('dark','gold','grip','string')}},'elements':shape,'display':display,'gui_light':'front'}
        put('assets/jsp/models/item/'+name+'.json',model)
        overrides[base].append({'predicate':{'custom_model_data':cmd},'model':'jsp:item/'+name})
# Original hand-painted-style pixel icons: each uses a distinct geometric emblem.
colors=['dfba72','6cc8db','e4bc63','ce8ef1','e6b66a','82cda4','7bb6f1','df8d85','bc87e3','83d7df','f0cb80']
def icon(idx,name):
    size=32;px=[(0,0,0,0)]*(size*size);c=rgb(colors[idx]);dark=rgb('202c3c')
    def point(x,y,color):
        if 0<=x<size and 0<=y<size:px[y*size+x]=(*color,255)
    def poly(coords,color):
        for y in range(size):
            for x in range(size):
                inside=False
                for a,b in zip(coords,coords[1:]+coords[:1]):
                    if (a[1]>y+.5)!=(b[1]>y+.5) and x+.5<(b[0]-a[0])*(y+.5-a[1])/(b[1]-a[1])+a[0]:inside=not inside
                if inside:point(x,y,color)
    def rect(x1,y1,x2,y2,color):
        for y in range(y1,y2+1):
            for x in range(x1,x2+1):point(x,y,color)
    poly([(16,1),(29,7),(31,16),(27,26),(16,31),(5,26),(1,16),(3,7)],shade(c,.55))
    poly([(16,3),(27,8),(29,16),(25,25),(16,29),(7,25),(3,16),(5,8)],dark)
    poly([(16,5),(25,10),(27,16),(23,23),(16,27),(9,23),(5,16),(7,10)],shade(c,.22))
    if idx in (0,1):
        poly([(12,7),(20,7),(22,11),(20,16),(12,16),(10,11)],c)
        poly([(8,20),(12,17),(20,17),(24,20),(24,25),(8,25)],c)
        rect(13,9,17,10,shade(c,1.3))
    elif idx==2:
        poly([(6,23),(22,7),(26,6),(25,11),(11,25)],c);poly([(6,7),(10,6),(26,22),(25,26),(21,25)],shade(c,.8))
        rect(6,21,12,23,shade(c,1.3));rect(20,21,26,23,shade(c,1.3))
    elif idx in (3,8):
        poly([(16,5),(20,12),(19,16),(24,12),(25,20),(21,25),(11,25),(7,20),(12,13),(13,18)],c)
        poly([(16,15),(19,20),(17,24),(13,24),(12,20)],shade(c,1.35))
    elif idx==4:
        poly([(7,9),(25,9),(25,13),(20,16),(18,20),(22,23),(22,25),(10,25),(10,23),(14,20),(12,16),(7,13)],c)
        rect(8,10,23,11,shade(c,1.3))
    elif idx==5:
        for a in range(8):
            theta=a*math.pi/4;x=16+round(9*math.cos(theta));y=16+round(9*math.sin(theta));rect(x-2,y-2,x+2,y+2,c)
        for y in range(6,27):
            for x in range(6,27):
                d=(x-16)**2+(y-16)**2
                if 24<=d<=81:point(x,y,c)
    elif idx==6:
        poly([(16,5),(24,10),(24,20),(16,26),(8,20),(8,10)],c)
        poly([(16,9),(20,12),(20,19),(16,22),(12,19),(12,12)],dark);rect(15,10,16,21,shade(c,1.3))
    elif idx==7:
        poly([(8,11),(15,5),(15,10),(24,10),(24,22),(15,22),(15,27),(8,21)],c);rect(12,14,24,17,shade(c,1.2))
    elif idx==9:
        poly([(7,13),(16,7),(25,13),(20,13),(20,19),(25,19),(16,25),(7,19),(12,19),(12,13)],c)
    else:
        poly([(16,5),(22,16),(16,27),(10,16)],c);poly([(16,8),(16,16),(20,16)],shade(c,1.4))
    png('assets/jsp/textures/item/'+name+'.png',size,size,px)
    put('assets/jsp/models/item/'+name+'.json',{'parent':'minecraft:item/generated','textures':{'layer0':'jsp:item/'+name}})
for i in range(10):
    name='menu_'+str(i);icon(i,name);overrides['paper'].append({'predicate':{'custom_model_data':9100+i},'model':'jsp:item/'+name})
icon(10,'menu_compass');overrides['compass'].append({'predicate':{'custom_model_data':9000},'model':'jsp:item/menu_compass'})
for base,ov in overrides.items():
    model={'parent':'minecraft:item/handheld' if base in ('iron_sword','blaze_rod') else 'minecraft:item/generated','textures':{'layer0':'minecraft:item/'+('compass_16' if base=='compass' else base)},'overrides':ov}
    if base=='bow':
        model['display']={'thirdperson_righthand':{'rotation':[-80,260,-40],'translation':[-1,-2,2.5],'scale':[.9,.9,.9]},'firstperson_righthand':{'rotation':[0,-90,25],'translation':[1.13,3.2,1.13],'scale':[.68,.68,.68]}}
        model['overrides']=[{'predicate':{'pulling':1},'model':'minecraft:item/bow_pulling_0'},{'predicate':{'pulling':1,'pull':.65},'model':'minecraft:item/bow_pulling_1'},{'predicate':{'pulling':1,'pull':.9},'model':'minecraft:item/bow_pulling_2'}]+ov
    if base=='compass':
        model['overrides']=[{'predicate':{'angle':i/32},'model':f'minecraft:item/compass_{i:02d}'} for i in range(1,32)]+ov
    put('assets/minecraft/models/item/'+base+'.json',model)
put('pack.mcmeta',{'pack':{'pack_format':15,'description':'JSP-RPG | original fantasy models and interface'}})
with zipfile.ZipFile(OUT,'w',zipfile.ZIP_DEFLATED) as z:
    for path,data in sorted(files.items()):
        info=zipfile.ZipInfo(path,(2020,1,1,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;z.writestr(info,data)
print(f'Generated {OUT} ({len(files)} files, {OUT.stat().st_size} bytes)')
