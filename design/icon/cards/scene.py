"""Rebuild the Karma scene in Blender (camera from the EXR header, fitted card fan and logo) and render a look variant.
bl/bin/python scene.py <variant 1|2|3> <out.exr> [samples] [res]"""
import bpy, bmesh, sys, math, numpy as np, os
from mathutils import Matrix, Vector
V = int(sys.argv[1]); OUT = sys.argv[2]; SPP = int(sys.argv[3]) if len(sys.argv) > 3 else 160; RES = int(sys.argv[4]) if len(sys.argv) > 4 else 1080
D = os.path.dirname(os.path.abspath(__file__)) + '/'
C2W = np.load(D + 'c2w.npy'); FIT = np.load(D + 'fit.npy'); LOGO = np.load(D + 'logo_fit.npy')
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene

# ---- everything is built in the USD (Y-up) space under one root that turns it Z-up for Blender
root = bpy.data.objects.new('usd_root', None); sc.collection.objects.link(root); root.rotation_euler = (math.radians(90), 0, 0)
def empty(name, parent=root):
    e = bpy.data.objects.new(name, None); sc.collection.objects.link(e); e.parent = parent; return e
def import_obj(path, parent):
    before = set(bpy.data.objects)
    bpy.ops.wm.obj_import(filepath=path, forward_axis='Y', up_axis='Z')       # no axis conversion: data stays in USD space
    new = [o for o in bpy.data.objects if o not in before]
    for o in new: o.parent = parent
    return new
cards = []
for name, (ang, tx, ty, tz) in [('card_left', FIT[0]), ('card_right', FIT[1]), ('card_centre', (0, 0, 0, 0))]:
    e = empty(name); e.location = (tx, ty, tz); e.rotation_euler = (0, 0, ang)
    cards.append((e, import_obj(D + 'card.obj', e)))
lg = empty('logo', cards[2][0])
logo = import_obj(D + 'vortex.obj', lg)[0]
ang, s, cx, cy, zf = LOGO[:5]
lg.location = (cx, cy, zf - 0.075 * s); lg.rotation_euler = (0, 0, ang); lg.scale = (s, s, s)
# logo: hard edges between caps and walls, smooth along the curved walls (rebuilt without the OBJ's averaged normals)
bm = bmesh.new(); bm.from_mesh(logo.data)
for f in bm.faces: f.smooth = True
for e in bm.edges:
    if len(e.link_faces) == 2 and e.calc_face_angle(0) > math.radians(40): e.smooth = False
me = bpy.data.meshes.new('vortex'); bm.to_mesh(me); bm.free(); logo.data = me

# ---- camera exactly as Karma's (row-vector camera-to-world from the EXR header; Karma looks down +Z)
X, Y, F, P = (Vector(C2W[i, :3]) for i in range(4))
cam = bpy.data.objects.new('camera1', bpy.data.cameras.new('camera1')); sc.collection.objects.link(cam); cam.parent = root
cam.matrix_parent_inverse = Matrix.Identity(4)
cam.matrix_basis = Matrix(((X.x, Y.x, -F.x, P.x), (X.y, Y.y, -F.y, P.y), (X.z, Y.z, -F.z, P.z), (0, 0, 0, 1)))
cam.data.sensor_fit = 'HORIZONTAL'; cam.data.angle = 2 * math.atan(1 / 7.635409995632404); cam.data.clip_start = 0.5
sc.camera = cam
bpy.context.view_layer.use_pass_emit = True

# ---- render settings
sc.render.engine = 'CYCLES'; sc.cycles.device = 'CPU'; sc.cycles.samples = SPP; sc.cycles.use_denoising = True
sc.cycles.max_bounces = 16; sc.cycles.transmission_bounces = 16; sc.cycles.glossy_bounces = 8; sc.cycles.caustics_refractive = False
sc.render.resolution_x = sc.render.resolution_y = RES; sc.render.film_transparent = True
sc.view_settings.view_transform = 'Standard'                     # linear EXR out; the look is graded in post
sc.render.image_settings.file_format = 'OPEN_EXR_MULTILAYER'; sc.render.image_settings.color_depth = '32'; sc.render.image_settings.color_mode = 'RGBA'

# ---- looks
LOOK = {
 1: dict(name='royal_ruby', hdri='studio.exr', hdri_strength=0.55, hdri_rot=200, gold=(1.0, 0.60, 0.13), gold_rough=0.22,
         trim=(1.0, 0.66, 0.20), steel=(0.20, 0.07, 0.04), panel=(0.018, 0.016, 0.016), panel_rough=0.55,
         gem=(0.95, 0.07, 0.025), gem_ior=1.77, logo_cap=(1.0, 0.62, 0.14), logo_cap_rough=0.24, logo_glow=(1.0, 0.45, 0.08), glow_w=9.0,
         lights=[('key', (-6, 8, 9), 900, 4, (1, 0.9, 0.78)), ('rim', (7, 3, -4), 700, 3, (1, 0.75, 0.45)), ('fill', (2, -6, 10), 140, 6, (0.8, 0.85, 1))],
         glint=(1, 0.97, 0.92), glint_w=2600),
 2: dict(name='hextech_teal', hdri='night.exr', hdri_strength=0.9, hdri_rot=40, gold=(0.93, 0.83, 0.62), gold_rough=0.16,
         trim=(0.78, 0.66, 0.45), steel=(0.05, 0.10, 0.16), panel=(0.010, 0.016, 0.022), panel_rough=0.35,
         gem=(0.05, 0.85, 0.80), gem_ior=1.62, logo_cap=(0.90, 0.82, 0.62), logo_cap_rough=0.14, logo_glow=(0.10, 0.85, 1.0), glow_w=10.0,
         lights=[('key', (5, 7, 8), 600, 4, (0.75, 0.9, 1)), ('rim_l', (-8, 2, -5), 900, 3, (0.2, 0.8, 1)), ('rim_r', (8, 1, -5), 700, 3, (0.5, 0.4, 1)),
                 ('fill', (-1, -5, 9), 90, 6, (1, 0.9, 0.8))],
         glint=(0.85, 0.97, 1), glint_w=2400, softbox=1800, softbox_col=(0.78, 0.9, 1.0), gem_warm=(0.4, 0.9, 1.0), gem_warm_w=220, gem_fire=0.6),
 3: dict(name='obsidian_ember', hdri='sunset.exr', hdri_strength=0.25, hdri_rot=300, gold=(0.30, 0.22, 0.16), gold_rough=0.32,
         trim=(1.0, 0.55, 0.20), steel=(0.03, 0.02, 0.02), panel=(0.006, 0.005, 0.005), panel_rough=0.75,
         gem=(1.0, 0.38, 0.03), gem_ior=1.6, logo_cap=(0.16, 0.12, 0.10), logo_cap_rough=0.12, logo_glow=(1.0, 0.25, 0.02), glow_w=16.0,
         lights=[('key_low', (-9, -3, 4), 1100, 3, (1, 0.55, 0.25)), ('rim', (6, 5, -6), 1300, 2.5, (1, 0.25, 0.08)), ('top', (0, 9, 6), 220, 5, (1, 0.8, 0.6))],
         glint=(1, 0.85, 0.65), glint_w=2200, softbox=420, softbox_col=(1.0, 0.72, 0.5), gem_warm=(1.0, 0.55, 0.15), gem_warm_w=300, gem_fire=1.4),
}[V]

def principled(name):
    m = bpy.data.materials.new(name); m.use_nodes = True; return m, m.node_tree, m.node_tree.nodes['Principled BSDF']
def bevel_normals(nt, b, r=0.005):
    bv = nt.nodes.new('ShaderNodeBevel'); bv.inputs['Radius'].default_value = r; bv.samples = 6
    nt.links.new(bv.outputs['Normal'], b.inputs['Normal']); return bv
def metal(name, col, rough, bevel=True):
    m, nt, b = principled(name); b.inputs['Base Color'].default_value = (*col, 1); b.inputs['Metallic'].default_value = 1
    b.inputs['Roughness'].default_value = rough
    if bevel: bevel_normals(nt, b)
    return m
def gem_mat():
    m, nt, b = principled('gem')
    b.inputs['Base Color'].default_value = (*LOOK['gem'], 1); b.inputs['Transmission Weight'].default_value = 1
    b.inputs['Roughness'].default_value = 0.0; b.inputs['IOR'].default_value = LOOK['gem_ior']
    b.inputs['Coat Weight'].default_value = 0.6; b.inputs['Coat Roughness'].default_value = 0.0
    # depth: absorb inside so thick parts go deep and dark, thin edges stay bright
    vol = nt.nodes.new('ShaderNodeVolumeAbsorption'); vol.inputs['Color'].default_value = (*LOOK['gem'], 1); vol.inputs['Density'].default_value = 11
    nt.links.new(vol.outputs['Volume'], nt.nodes['Material Output'].inputs['Volume'])
    return m
def panel_mat():
    m, nt, b = principled('panel'); b.inputs['Base Color'].default_value = (*LOOK['panel'], 1); b.inputs['Roughness'].default_value = LOOK['panel_rough']
    b.inputs['Specular IOR Level'].default_value = 0.25          # deep, barely reflective art panel
    b.inputs['Coat Weight'].default_value = 0.0
    return m
def logo_mat():
    """Front/back caps: polished metal (keeps reflections and shading). Side walls: emissive, so light spills onto the panel."""
    m, nt, b = principled('logo'); b.inputs['Base Color'].default_value = (*LOOK['logo_cap'], 1); b.inputs['Metallic'].default_value = 1
    b.inputs['Roughness'].default_value = LOOK['logo_cap_rough']; bevel_normals(nt, b, 0.006)
    geo = nt.nodes.new('ShaderNodeNewGeometry'); vt = nt.nodes.new('ShaderNodeVectorTransform')
    vt.vector_type = 'NORMAL'; vt.convert_from = 'WORLD'; vt.convert_to = 'OBJECT'
    sep = nt.nodes.new('ShaderNodeSeparateXYZ'); ab = nt.nodes.new('ShaderNodeMath'); ab.operation = 'ABSOLUTE'
    ramp = nt.nodes.new('ShaderNodeMapRange'); ramp.inputs['From Min'].default_value = 0.85; ramp.inputs['From Max'].default_value = 0.35
    nt.links.new(geo.outputs['Normal'], vt.inputs['Vector']); nt.links.new(vt.outputs['Vector'], sep.inputs['Vector'])
    nt.links.new(sep.outputs['Z'], ab.inputs[0]); nt.links.new(ab.outputs['Value'], ramp.inputs['Value'])
    mul = nt.nodes.new('ShaderNodeMath'); mul.operation = 'MULTIPLY'; mul.inputs[1].default_value = LOOK['glow_w']
    nt.links.new(ramp.outputs['Result'], mul.inputs[0])
    lp = nt.nodes.new('ShaderNodeLightPath'); inv = nt.nodes.new('ShaderNodeMath'); inv.operation = 'SUBTRACT'; inv.inputs[0].default_value = 1
    nt.links.new(lp.outputs['Is Glossy Ray'], inv.inputs[1])
    m2 = nt.nodes.new('ShaderNodeMath'); m2.operation = 'MULTIPLY'; nt.links.new(mul.outputs['Value'], m2.inputs[0]); nt.links.new(inv.outputs['Value'], m2.inputs[1])
    b.inputs['Emission Color'].default_value = (*LOOK['logo_glow'], 1); nt.links.new(m2.outputs['Value'], b.inputs['Emission Strength'])
    return m
M = {'PaleGold': metal('gold', LOOK['gold'], LOOK['gold_rough']), 'Gold': metal('trim', LOOK['trim'], LOOK['gold_rough'] * 0.8),
     'Bronze': metal('gold_dark', tuple(c * 0.8 for c in LOOK['gold']), LOOK['gold_rough'] + 0.08),
     'Steel': metal('steel', LOOK['steel'], 0.3), 'Panel': panel_mat(), 'Crystal': gem_mat()}
foil = metal('foil', (0.97, 0.96, 0.94), 0.04, bevel=False)
fb = foil.node_tree.nodes['Principled BSDF']; fb.inputs['Emission Color'].default_value = (*LOOK['gem'], 1)
fb.inputs['Emission Strength'].default_value = LOOK.get('gem_fire', 0.45)
for e, objs in cards:
    for o in objs:
        for i, slot in enumerate(o.data.materials):
            o.data.materials[i] = foil if 'Seat' in o.name else M.get(slot.name.split('.')[0], M['PaleGold'])
logo.data.materials.clear(); logo.data.materials.append(logo_mat())
GEM_SCALE, GEM_SINK = float(os.environ.get('GEM_SCALE', 1.28)), 0.010
for e, objs in cards:
    cr = next(o for o in objs if 'Crystal' in o.name)
    vs = cr.data.vertices; cy = sum(v.co.y for v in vs) / len(vs); z0 = min(v.co.z for v in vs)
    for v in vs: v.co.x *= GEM_SCALE; v.co.y = cy + (v.co.y - cy) * GEM_SCALE; v.co.z = z0 - GEM_SINK + (v.co.z - z0)
    cr.data.update()

# ---- world: HDRI for reflections and soft light (camera sees transparency; the background is composited in post)
w = bpy.data.worlds.new('dome'); sc.world = w; w.use_nodes = True; nt = w.node_tree
env = nt.nodes.new('ShaderNodeTexEnvironment'); env.image = bpy.data.images.load(os.path.join(bpy.utils.system_resource('DATAFILES', path='studiolights/world'), LOOK['hdri']))
mp = nt.nodes.new('ShaderNodeMapping'); tc = nt.nodes.new('ShaderNodeTexCoord'); mp.inputs['Rotation'].default_value[2] = math.radians(LOOK['hdri_rot'])
nt.links.new(tc.outputs['Generated'], mp.inputs['Vector']); nt.links.new(mp.outputs['Vector'], env.inputs['Vector'])
bg = nt.nodes['Background']; nt.links.new(env.outputs['Color'], bg.inputs['Color']); bg.inputs['Strength'].default_value = LOOK['hdri_strength']

# ---- lights (USD space: x right, y up, z towards the camera side)
def area(name, loc, energy, size, col, target=(0, 0.2, 0), parent=root):
    d = bpy.data.lights.new(name, 'AREA'); d.energy = energy; d.size = size; d.color = col
    o = bpy.data.objects.new(name, d); sc.collection.objects.link(o); o.parent = parent
    o.location = loc; o.rotation_euler = (Vector(target) - Vector(loc)).to_track_quat('-Z', 'Y').to_euler(); return o
for n, loc, e, size, col in LOOK['lights']: area(n, loc, e, size, col)
sb = area('softbox', (3.5, 3.0, 24), LOOK.get('softbox', 2600), 9, LOOK.get('softbox_col', (1, 0.95, 0.88)), target=(0, 0, 0))
sb.data.size_y = 6; sb.data.shape = 'RECTANGLE'
not_gems = bpy.data.collections.new('not_gems')
for o in cards[2][1]:
    if 'Crystal' not in o.name: not_gems.objects.link(o)
not_gems.objects.link(logo)
sb.light_linking.receiver_collection = not_gems

# ---- glints: small hidden lights placed where a gem facet reflects them straight into the camera
bpy.context.view_layer.update()
cam_w = cam.matrix_world.translation
gems = bpy.data.collections.new('gems')
for e, objs in cards:
    for o in objs:
        if 'Crystal' in o.name: gems.objects.link(o)
for e, objs in cards:
    cr = next(o for o in objs if 'Crystal' in o.name)
    mw = cr.matrix_world; faces = sorted(cr.data.polygons, key=lambda p: -p.normal.z)
    cam_right = cam.matrix_world.to_3x3() @ Vector((1, 0, 0))
    best = max(faces[0:4], key=lambda p: (mw @ p.center - mw @ sum((q.center for q in faces[0:4]), Vector()) / 4).dot(cam_right))   # right quad of the table
    for p in [best]:
        c = mw @ p.center; n = (mw.to_3x3() @ p.normal).normalized()
        v = (cam_w - c).normalized(); r = (2 * n.dot(v) * n - v).normalized()
        if n.dot(v) <= 0.05: continue
        d = bpy.data.lights.new('glint', 'AREA'); d.energy = LOOK['glint_w'] / 11; d.size = 0.09; d.color = LOOK['glint']
        o = bpy.data.objects.new('glint', d); sc.collection.objects.link(o)
        d.shape = 'SQUARE'
        o.location = c + r * 7; o.rotation_euler = ((c - o.location).to_track_quat('-Z', 'Y') @ Matrix.Rotation(math.radians(45), 4, 'Z').to_quaternion()).to_euler()
        o.light_linking.receiver_collection = gems               # these lights only reach the gems: crisp sparkle, nothing else

if len(sys.argv) > 5:                                         # crop: x0 x1 y0 y1 as fractions (y from the bottom)
    x0, x1, y0, y1 = map(float, sys.argv[5].split(',')); sc.render.use_border = True; sc.render.use_crop_to_border = True
    sc.render.border_min_x, sc.render.border_max_x, sc.render.border_min_y, sc.render.border_max_y = x0, x1, y0, y1
gl = area('gem_warm', (-5, 9, 6), LOOK.get('gem_warm_w', 260), 2.5, LOOK.get('gem_warm', (1, 0.55, 0.25)), target=(0, 1.9, 0))
gl.light_linking.receiver_collection = gems
for name in os.environ.get('LIGHTS_OFF', '').split(','):
    if name and name in bpy.data.objects: bpy.data.objects[name].hide_render = True
if os.environ.get('NO_WORLD'): sc.world.node_tree.nodes['Background'].inputs['Strength'].default_value = 0
sc.render.filepath = OUT
if os.environ.get('SAVE_BLEND'):
    sc.render.image_settings.file_format = 'PNG'; sc.render.image_settings.color_depth = '16'
    sc.render.filepath = '//render_' + LOOK['name']
    sc.view_settings.view_transform = 'AgX'; sc.view_settings.look = 'AgX - Punchy'   # a nice default view when opened in Blender
    bpy.ops.file.pack_all()                                          # HDRI inside the .blend, so it opens anywhere
    bpy.ops.wm.save_as_mainfile(filepath=os.environ['SAVE_BLEND'], compress=True)
    if os.environ.get('SAVE_USD'):
        bpy.ops.wm.usd_export(filepath=os.environ['SAVE_USD'], export_materials=True, generate_preview_surface=True,
                              export_lights=True, export_cameras=True, selected_objects_only=False, export_textures=False)
    sys.exit(0)
bpy.ops.render.render(write_still=True)
print('rendered', LOOK['name'])
