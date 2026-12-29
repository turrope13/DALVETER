"""Original, reproducible DALVETER 3-D icon art. Blender 4.3, no external models or images."""
import bpy, math, sys
from mathutils import Vector
from pathlib import Path
out=Path(sys.argv[sys.argv.index('--')+1]);out.mkdir(parents=True,exist_ok=True)
def reset():
    bpy.ops.object.select_all(action='SELECT');bpy.ops.object.delete(use_global=False)
    for m in list(bpy.data.materials):
        if m.users==0: bpy.data.materials.remove(m)
def mat(name,rgb,metal=0.0,rough=.35):
    m=bpy.data.materials.new(name);m.diffuse_color=(*rgb,1);m.use_nodes=True
    p=m.node_tree.nodes.get('Principled BSDF');p.inputs['Base Color'].default_value=(*rgb,1);p.inputs['Metallic'].default_value=metal;p.inputs['Roughness'].default_value=rough
    return m
def apply(o,m,bevel=0):
    o.data.materials.append(m)
    if bevel:
        b=o.modifiers.new('Soft precision edges','BEVEL');b.width=bevel;b.segments=4
        try:o.modifiers.new('Weighted normals','WEIGHTED_NORMAL')
        except:pass
    return o
def cube(loc,dim,m,bevel=.07,rot=0):
    bpy.ops.mesh.primitive_cube_add(size=1,location=loc);o=bpy.context.object;o.dimensions=dim;bpy.ops.object.transform_apply(location=False,rotation=False,scale=True);o.rotation_euler.z=rot
    return apply(o,m,bevel)
def cyl(loc,r,depth,m,bevel=.03,vertices=64):
    bpy.ops.mesh.primitive_cylinder_add(vertices=vertices,radius=r,depth=depth,location=loc);return apply(bpy.context.object,m,bevel)
def sphere(loc,scale,m):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=32,ring_count=16,location=loc);o=bpy.context.object;o.scale=scale;apply(o,m)
    for p in o.data.polygons:p.use_smooth=True
    return o
def prism(points,z0,z1,m,bevel=.03):
    n=len(points);v=[(x,y,z) for z in (z0,z1) for x,y in points];f=[tuple(range(n-1,-1,-1)),tuple(range(n,2*n))]
    f += [(i,(i+1)%n,(i+1)%n+n,i+n) for i in range(n)]
    mesh=bpy.data.meshes.new('solid');mesh.from_pydata(v,[],f);mesh.update();o=bpy.data.objects.new('solid',mesh);bpy.context.collection.objects.link(o);return apply(o,m,bevel)
def roof(m):
    # Vertical gable follows y axis. Front gable is fully visible.
    v=[(-.88,-.65,.91),(.88,-.65,.91),(0,-.65,1.72),(-.88,.65,.91),(.88,.65,.91),(0,.65,1.72)]
    f=[(0,2,1),(3,4,5),(0,1,4,3),(0,3,5,2),(1,2,5,4)]
    mesh=bpy.data.meshes.new('roof');mesh.from_pydata(v,[],f);mesh.update();o=bpy.data.objects.new('roof',mesh);bpy.context.collection.objects.link(o);apply(o,m,.055)
def point(o,target):o.rotation_euler=(Vector(target)-o.location).to_track_quat('-Z','Y').to_euler()
def light(loc,energy,size,color):
    bpy.ops.object.light_add(type='AREA',location=loc);o=bpy.context.object;o.data.energy=energy;o.data.shape='DISK';o.data.size=size;o.data.color=color;point(o,(0,0,.7))
def scene_setup():
    sc=bpy.context.scene;sc.render.engine='CYCLES';sc.cycles.samples=64;sc.cycles.use_denoising=False
    sc.render.resolution_x=192;sc.render.resolution_y=192;sc.render.resolution_percentage=100
    sc.render.image_settings.file_format='PNG';sc.render.image_settings.color_mode='RGBA';sc.render.film_transparent=True
    sc.world.color=(.24,.24,.24)
    sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast'
    bpy.ops.object.camera_add(location=(3.2,-5.4,4.3));cam=bpy.context.object;point(cam,(0,0,.82));cam.data.type='ORTHO';cam.data.ortho_scale=2.65;sc.camera=cam
    light((-3,-4,6),520,4.0,(1.0,.95,.89));light((4,-1,3),260,3.0,(.82,.9,1.0));light((0,4,5),420,3.0,(1.0,1.0,1.0))
    return sc
for name in ['home','map','community','reference','settings','preparation']:
    reset()
    dark=mat('graphite',(.035,.045,.055),.35,.27)
    ivory=mat('ceramic',(.83,.86,.88),.12,.28)
    steel=mat('satin',(.31,.36,.4),.6,.33)
    red=mat('signal red',(.8,.012,.022),.18,.27)
    if name=='home':
        cube((0,0,.54),(1.43,1.12,.95),ivory,.10);roof(red)
        cube((0,-.585,.39),(.37,.10,.65),dark,.045)
        cube((-.47,-.60,.66),(.26,.08,.28),steel,.035);cube((.47,-.60,.66),(.26,.08,.28),steel,.035)
        cube((.51,.25,1.29),(.22,.24,.49),dark,.04)
        cube((0,0,.05),(1.62,1.26,.15),dark,.075)
    elif name=='map':
        cyl((0,0,.35),.96,.32,dark,.09);cyl((0,0,.54),.86,.13,steel,.025);cyl((0,0,.64),.76,.10,ivory,.025)
        for i in range(8):
            angle=i*math.pi/4;x=.64*math.sin(angle);y=.64*math.cos(angle)
            cube((x,y,.716),(.055,.11,.025),dark,.008,rot=-angle)
        prism([(-.18,-.03),(.18,-.03),(.0,.61)],.72,.87,red,.025)
        prism([(-.18,.03),(.18,.03),(0,-.59)],.72,.87,dark,.025)
        cyl((0,0,.9),.09,.07,steel,.01,32)
    elif name=='community':
        for x,y,z,body,head in [(-.44,.17,.48,steel,ivory),(.43,-.14,.47,red,ivory)]:
            sphere((x,y,z),(.47,.35,.47),body);sphere((x,y,1.12),(.32,.32,.34),head)
        cube((0,0,.07),(1.8,.92,.16),dark,.13)
    elif name=='reference':
        # Book on two angled slabs, contrasting cover and paper.
        for sign in [-1,1]:
            x=sign*.47;rot=sign*-.10
            cube((x,0,.31),(.95,1.45,.29),dark,.065,rot)
            cube((x,0,.52),(.86,1.34,.21),ivory,.055,rot)
            for j in range(4):cube((x,-.39+j*.24,.64),(.49,.037,.025),steel,.008,rot)
        cube((0,-.52,.68),(.12,.48,.055),red,.02)
        cube((0,0,.28),(.11,1.44,.24),red,.04)
    elif name=='settings':
        points=[]
        for i in range(12):
            for frac,r in [(0,.75),(.17,.95),(.60,.95),(.78,.75)]:
                a=2*math.pi*(i+frac)/12;points.append((r*math.cos(a),r*math.sin(a)))
        prism(points,.27,.68,dark,.042);cyl((0,0,.72),.52,.16,steel,.035);cyl((0,0,.83),.31,.10,red,.03);cyl((0,0,.89),.16,.06,ivory,.015)
    elif name=='preparation':
        cube((0,0,.69),(1.32,.82,1.23),dark,.21)
        cube((0,-.43,.87),(1.15,.22,.71),ivory,.16)
        cube((0,-.55,.38),(.91,.18,.40),steel,.13)
        for x in (-.39,.39):
            cube((x,-.585,.67),(.11,.06,.56),red,.025)
            cube((x,-.63,.43),(.20,.08,.14),ivory,.035)
        cube((0,.41,.69),(.46,.19,.91),steel,.13)
        cube((0,0,1.34),(.39,.25,.11),red,.05)
    sc=scene_setup()
    sc.render.filepath=str(out/(name+'.png'));bpy.ops.render.render(write_still=True)
print('DALVETER_REAL_BLENDER_ICONS',len(list(out.glob('*.png'))))
