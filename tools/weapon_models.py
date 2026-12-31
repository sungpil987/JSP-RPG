"""Original JSP-RPG Java item geometry; no external asset downloads."""
def cube(x1,y1,z1,x2,y2,z2,texture):
    assert all(-16 <= v <= 32 for v in (x1,y1,z1,x2,y2,z2))
    assert x1<x2 and y1<y2 and z1<z2
    return {'from':[x1,y1,z1],'to':[x2,y2,z2],
            'faces':{face:{'uv':[0,0,16,16],'texture':'#'+texture}
                     for face in ('north','south','east','west','up','down')}}

def model(elements, palette, long=False, bow=False):
    textures={k:'minecraft:block/'+v for k,v in palette.items()}
    textures['particle']=textures['metal']
    # Hold geometry around the handle at (8,8,8); shrink long items in GUI.
    scale=.35 if long else .57 if bow else .72
    hand=.63 if long else .78
    display={
        'gui':{'rotation':[0,-25,40 if not bow else -12],'translation':[0,0,0],'scale':[scale]*3},
        'ground':{'rotation':[0,0,0],'translation':[0,3,0],'scale':[scale]*3},
        'fixed':{'rotation':[0,180,0],'translation':[0,0,0],'scale':[scale]*3},
        'thirdperson_righthand':{'rotation':[0,-90,48],'translation':[0,3,0.5],'scale':[hand]*3},
        'thirdperson_lefthand':{'rotation':[0,90,-48],'translation':[0,3,0.5],'scale':[hand]*3},
        'firstperson_righthand':{'rotation':[0,-90,22],'translation':[1,3,1],'scale':[.58 if long else .68]*3},
        'firstperson_lefthand':{'rotation':[0,90,-22],'translation':[1,3,1],'scale':[.58 if long else .68]*3},
    }
    return {'parent':'minecraft:item/handheld','gui_light':'front','textures':textures,'elements':elements,'display':display}

def polearm(kind):
    palettes=[
        {'shaft':'dark_oak_planks','metal':'iron_block','edge':'gold_block','gem':'lapis_block'},
        {'shaft':'polished_blackstone','metal':'gold_block','edge':'iron_block','gem':'emerald_block'},
        {'shaft':'polished_blackstone','metal':'netherite_block','edge':'gold_block','gem':'amethyst_block'}
    ]
    parts=[cube(7.4,-9,7.4,8.6,19,8.6,'shaft'),cube(7,-10,7,9,-8,9,'edge'),
           cube(6.8,5,6.8,9.2,10,9.2,'shaft'),cube(6.4,4.3,6.4,9.6,5.2,9.6,'edge'),
           cube(6.4,10,6.4,9.6,10.9,9.6,'edge'),cube(6.5,17,6.5,9.5,20,9.5,'metal'),
           cube(7,20,7,9,28,9,'metal'),cube(7.4,28,7.4,8.6,30,8.6,'edge'),
           cube(7.75,30,7.75,8.25,31,8.25,'edge')]
    if kind==0:
        parts += [cube(5.5,21,7.5,10.5,25,8.5,'metal'),cube(6.3,25,7.5,9.7,27,8.5,'edge')]
    if kind>=1:
        parts += [cube(4.5,19,7.2,11.5,22,8.8,'metal'),cube(5,22,7.2,6.5,25,8.8,'edge'),
                  cube(9.5,22,7.2,11,25,8.8,'edge'),cube(6.8,20,6.6,9.2,23,7.2,'gem'),
                  cube(6.8,20,8.8,9.2,23,9.4,'gem')]
    if kind==2:
        parts += [cube(3.5,18,7.2,5,20,8.8,'edge'),cube(11,18,7.2,12.5,20,8.8,'edge'),
                  cube(4.4,16,7.2,6,18,8.8,'metal'),cube(10,16,7.2,11.6,18,8.8,'metal'),
                  cube(7.1,12,7.1,8.9,14,8.9,'gem')]
    return model(parts,palettes[kind],long=True)

def recurve(kind):
    palette={'shaft':'dark_oak_planks' if kind==0 else 'polished_blackstone',
             'metal':'gold_block' if kind==0 else 'netherite_block',
             'edge':'iron_block' if kind==0 else 'gold_block',
             'gem':'emerald_block' if kind==0 else 'amethyst_block','string':'white_wool'}
    parts=[cube(6.8,5.5,7.1,9.2,10.5,8.9,'shaft')]
    # Mirrored stepped limb silhouettes; the string is intentionally separated.
    for side in (-1,1):
        for index,(lo,hi,left,right) in enumerate([(2.5,5.5,7,9),(0,2.5,8,10.5),(-2.5,0,9.5,12),(-4,-2.5,11,14)]):
            y1,y2=(lo,hi) if side==-1 else (16-hi,16-lo)
            parts.append(cube(left,y1,7.3,right,y2,8.7,'metal' if index%2==0 else 'shaft'))
        y1,y2=(-4,-3) if side==-1 else (19,20)
        parts.append(cube(12.8,y1,7,14.4,y2,9,'edge'))
        y1,y2=(3.5,5.5) if side==-1 else (10.5,12.5)
        parts.append(cube(6.2,y1,6.8,9.8,y2,9.2,'edge'))
    parts += [cube(13.65,-3.3,7.86,13.95,19.3,8.14,'string'),
              cube(7,7,6.6,9,9,7.1,'gem'),cube(7,7,8.9,9,9,9.4,'gem')]
    if kind==1:
        parts += [cube(9,1,6.7,11.5,2.3,7.3,'gem'),cube(9,13.7,6.7,11.5,15,7.3,'gem'),
                  cube(9,1,8.7,11.5,2.3,9.3,'gem'),cube(9,13.7,8.7,11.5,15,9.3,'gem')]
    return model(parts,palette,bow=True)

def dagger():
    palette={'shaft':'polished_blackstone','metal':'netherite_block','edge':'iron_block','gem':'amethyst_block'}
    parts=[cube(7.25,3,7.25,8.75,8,8.75,'shaft'),cube(6.75,2,6.75,9.25,3,9.25,'metal'),
           cube(4.5,8,7.2,11.5,9,8.8,'metal'),cube(6,9,7.5,10,14,8.5,'metal'),
           cube(6.6,14,7.5,9.4,16,8.5,'edge'),cube(7.3,16,7.5,8.7,17.5,8.5,'edge'),
           cube(7.4,9,7.2,8.6,14,7.5,'gem'),cube(7.4,9,8.5,8.6,14,8.8,'gem'),
           cube(4,9,7.4,5.5,10,8.6,'edge'),cube(10.5,9,7.4,12,10,8.6,'edge')]
    return model(parts,palette)

def original_models():
    return {'storm_lance':polearm(0),'solar_lance':polearm(1),'astral_lance':polearm(2),
            'emerald_recurve':recurve(0),'astral_recurve':recurve(1),'shadow_fang':dagger()}
