"""Optional public map / WorldEdit downloads. Failure leaves the normal RPG artifact usable."""
import hashlib, io, json, pathlib, urllib.request, zipfile, gzip
import nbtlib
out=pathlib.Path('dist/community-maps')
out.mkdir(parents=True,exist_ok=True)
def get(url, limit):
    req=urllib.request.Request(url,headers={'User-Agent':'JSP-RPG/0.6 (https://github.com/sungpil987/JSP-RPG)'})
    with urllib.request.urlopen(req,timeout=25) as response:
        data=response.read(limit+1)
    if len(data)>limit: raise ValueError('Download exceeds limit')
    return data
try:
    page='https://www.schemcraft.com/schematics/mossheart-village-survival-hub/download'
    data=get(page,16_000_000)
    if data.startswith(b'\x1f\x8b'):
        schem=data
    else:
        with zipfile.ZipFile(io.BytesIO(data)) as z:
            entries=[i for i in z.infolist() if i.filename.lower().endswith('.schem') and 0<i.file_size<16_000_000]
            if len(entries)!=1:raise ValueError('Expected one schematic')
            schem=z.read(entries[0])
    if not schem.startswith(b'\x1f\x8b'):raise ValueError('Not gzip NBT')
    original=nbtlib.File.parse(io.BytesIO(gzip.decompress(schem)))
    source=original.get('Schematic',original)
    version=int(source['Version'])
    dimensions=[int(source[k]) for k in ('Width','Height','Length')]
    assert all(0<x<=256 for x in dimensions) and dimensions[0]*dimensions[1]*dimensions[2]<=3_000_000
    dv=int(source.get('DataVersion',0))
    assert 0<dv<=3465, f'Unsupported Minecraft data version {dv}'
    print('Map verified: Sponge schematic',version,'dimensions',dimensions,'Minecraft DataVersion',dv)
    if version==3:
        blocks=source['Blocks']
        tile_entities=nbtlib.List[nbtlib.Compound]()
        for item in blocks.get('BlockEntities',[]):
            tile=nbtlib.Compound(item.get('Data',{}))
            tile['Id']=item['Id'];tile['Pos']=item['Pos'];tile_entities.append(tile)
        converted=nbtlib.File({
            'Version':nbtlib.Int(2),'DataVersion':source['DataVersion'],
            'Width':source['Width'],'Height':source['Height'],'Length':source['Length'],
            'Offset':source.get('Offset',nbtlib.IntArray([0,0,0])),
            'Palette':blocks['Palette'],'PaletteMax':nbtlib.Int(len(blocks['Palette'])),
            'BlockData':blocks['Data'],'BlockEntities':tile_entities,
            'Metadata':nbtlib.Compound()
        },root_name='Schematic',gzipped=True)
        converted.save(out/'haven.schem')
        print('Converted Sponge v3 to v2 for WorldEdit 7.2.15')
    elif version==2:
        (out/'haven.schem').write_bytes(schem)
    else:raise ValueError('Unsupported Sponge format')
    print('Official map obtained:',(out/'haven.schem').stat().st_size,'bytes')
except Exception as e:print('Optional map download unavailable:',e)
try:
    v=json.loads(get('https://api.modrinth.com/v2/version/XL2dgNKo',1_000_000))
    assert '1.20.1' in v['game_versions']
    f=next(f for f in v['files'] if 'bukkit' in f['filename'].lower() and f['hashes'].get('sha512'))
    data=get(f['url'],20_000_000)
    assert hashlib.sha512(data).hexdigest()==f['hashes']['sha512']
    with zipfile.ZipFile(io.BytesIO(data)) as z: assert 'plugin.yml' in z.namelist()
    (out/'worldedit-bukkit-7.2.15.jar').write_bytes(data)
    print('Verified official WorldEdit Bukkit download')
except Exception as e:print('Optional WorldEdit download unavailable:',e)
(out/'CREDITS.txt').write_text('Mossheart Village Survival Hub by BuildSchem, CC BY-NC 4.0: https://www.schemcraft.com/schematics/mossheart-village-survival-hub\nWorldEdit by EngineHub, GPLv3: https://github.com/EngineHub/WorldEdit/tree/7.2.15\n',encoding='utf-8')
