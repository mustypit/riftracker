"""Three fanned cards with a gold frame (multi-step bevel, bronze channel) and an emissive crystal set in a
diamond bezel at the top of each. Every mesh is closed and all quads. Writes OBJ (baked), FBX and USDA
(per-card transforms, so the fan can be re-posed)."""
import math, collections, sys
OUT = sys.argv[1]

class Mesh:
    def __init__(s, name): s.name, s.v, s.f, s.m, s.idx = name, [], [], [], {}
    def vid(s, p):
        k = tuple(round(c, 6) for c in p)
        if k not in s.idx: s.idx[k] = len(s.v); s.v.append(k)
        return s.idx[k]
    def add(s, pts, mat, hint=None):
        ids = [s.vid(p) for p in pts]
        if hint is not None and dot(newell([s.v[i] for i in ids]), hint) < 0: ids = ids[::-1]
        s.f.append(ids); s.m.append(mat)
    def orient(s):
        # make winding consistent across the mesh (flood over shared edges), then point it outward by signed volume
        edge_faces = collections.defaultdict(list)
        for fi, f in enumerate(s.f):
            for k in range(len(f)): edge_faces[frozenset((f[k], f[(k+1) % len(f)]))].append(fi)
        done = {0}; todo = [0]
        while todo:
            fi = todo.pop(); f = s.f[fi]
            for k in range(len(f)):
                a, b = f[k], f[(k+1) % len(f)]
                for g in edge_faces[frozenset((a, b))]:
                    if g in done: continue
                    G = s.f[g]
                    if any(G[j] == a and G[(j+1) % len(G)] == b for j in range(len(G))): s.f[g] = G[::-1]
                    done.add(g); todo.append(g)
        vol = 0
        for f in s.f:
            a = s.v[f[0]]
            for i in range(1, len(f) - 1): vol += dot(a, cross(s.v[f[i]], s.v[f[i+1]]))
        if vol < 0: s.f = [f[::-1] for f in s.f]
    def check(s):
        de = collections.Counter((f[k], f[(k+1) % len(f)]) for f in s.f for k in range(len(f)))
        ok = all(c == 1 and de[(b, a)] == 1 for (a, b), c in de.items()) and all(len(f) == 4 for f in s.f)
        V, E, F = len(s.v), len(de)//2, len(s.f)
        print(f'  {s.name:8s} {V:4d} verts {F:4d} quads  closed+consistent={ok}  Euler={V-E+F}')
        assert ok
def dot(a, b): return sum(x*y for x, y in zip(a, b))
def cross(a, b): return (a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0])
def newell(P):
    n = [0, 0, 0]
    for a, b in zip(P, P[1:] + P[:1]):
        n[0] += (a[1]-b[1])*(a[2]+b[2]); n[1] += (a[2]-b[2])*(a[0]+b[0]); n[2] += (a[0]-b[0])*(a[1]+b[1])
    L = math.sqrt(dot(n, n)) or 1; return [x/L for x in n]

# ---------------- card outline: chamfered rectangle (LoR champion frame), same sampling at every offset ----------------
W, H, CH = 1.25, 1.84, 0.16         # half width / half height / corner chamfer
CA, SA, SB = 2, 14, 22              # segments per chamfer, along top/bottom, along sides
POLY = [(W, H-CH), (W-CH, H), (-W+CH, H), (-W, H-CH), (-W, -H+CH), (-W+CH, -H), (W-CH, -H), (W, -H+CH)]
# band width per edge (chamfer TR, top, chamfer TL, left, chamfer BL, bottom, chamfer BR, right): top is the thick bar
BAND = [0.14, 0.16, 0.14, 0.115, 0.14, 0.16, 0.14, 0.115]   # bottom mirrors the top
def offset_poly(dists):
    n = len(POLY); lines = []
    for i in range(n):
        a, b = POLY[i], POLY[(i+1) % n]; ex, ey = b[0]-a[0], b[1]-a[1]; L = math.hypot(ex, ey)
        nx, ny = -ey/L, ex/L                      # inward normal (polygon is CCW)
        lines.append(((a[0]+nx*dists[i], a[1]+ny*dists[i]), (ex/L, ey/L)))
    pts = []
    for i in range(n):                            # vertex i joins edge i-1 and edge i
        (p, u), (q, v) = lines[i-1], lines[i]
        den = u[0]*v[1]-u[1]*v[0]; t = ((q[0]-p[0])*v[1]-(q[1]-p[1])*v[0])/den
        pts.append((p[0]+u[0]*t, p[1]+u[1]*t))
    return pts
def outline(d):
    """d: a fraction of the band (0 outer edge .. 1 inner edge), or ('abs', x) for a fixed inset."""
    dists = [x[1]]*8 if isinstance(d, tuple) else [d*b for b in BAND]
    if isinstance(d, tuple): dists = [d[1]]*8
    P = offset_poly(dists); lerp = lambda a, b, t: (a[0]+(b[0]-a[0])*t, a[1]+(b[1]-a[1])*t)
    segs = [CA, SA, CA, SB, CA, SA, CA, SB]
    pts = []
    for e in range(8):
        a, b = P[e], P[(e+1) % 8]
        ts = [i/segs[e] for i in range(segs[e])]
        if e == 0: ts = [t for t in ts if t >= 0.5]   # start at the TR chamfer midpoint
        pts += [lerp(a, b, t) for t in ts]
    a, b = P[0], P[1]; pts += [lerp(a, b, i/CA) for i in range(CA) if i/CA < 0.5]
    return pts
N = len(outline(0))

def sweep(mesh, path_at, profile, mats):
    """Closed profile (list of (d, z)) swept along a closed path: a closed quad torus."""
    rings = [path_at(d) for d, _ in profile]
    P = len(profile)
    for k in range(len(rings[0])):
        for p in range(P):
            k1, p1 = (k+1) % len(rings[0]), (p+1) % P
            q = [(*rings[p][k], profile[p][1]), (*rings[p][k1], profile[p][1]),
                 (*rings[p1][k1], profile[p1][1]), (*rings[p1][k], profile[p1][1])]
            mesh.add(q, mats[p])

# Frame profile across the band (0 = outer edge, 1 = art edge) and height: dull bronze outer band,
# bright rounded gold bead, blue-steel lining stepping down to the art.
FRAME = [(0.00, -0.035), (0.00, 0.040), (0.05, 0.064), (0.14, 0.074), (0.42, 0.074), (0.50, 0.066),
         (0.56, 0.078), (0.64, 0.090), (0.72, 0.078), (0.78, 0.060), (0.82, 0.040), (0.97, 0.036),
         (1.00, 0.014), (1.00, -0.035)]
FRAME_M = ['Bronze']*5 + ['Gold']*5 + ['Steel']*4

def card_frame():
    m = Mesh('Frame'); sweep(m, outline, FRAME, FRAME_M); return m

def card_panel():
    """Dark art panel: a closed slab whose faces are quad rings plus a quad grid (no n-gons)."""
    m = Mesh('Panel'); zt, zb = 0.0, -0.03
    out = outline(0.97); nx, ny = SA+CA, SB+CA; X, Y = 0.76, 1.32
    gx = lambda i: -X + 2*X*i/nx; gy = lambda j: -Y + 2*Y*j/ny
    inner = ([(gx(nx-t), gy(ny)) for t in range(nx)] + [(gx(0), gy(ny-t)) for t in range(ny)] +
             [(gx(t), gy(0)) for t in range(nx)] + [(gx(nx), gy(t)) for t in range(ny)])
    RINGS = 3
    loops = [[(o[0]+(i[0]-o[0])*s/RINGS, o[1]+(i[1]-o[1])*s/RINGS) for o, i in zip(out, inner)] for s in range(RINGS+1)]
    for z, up in ((zt, 1), (zb, -1)):
        for s in range(RINGS):
            for k in range(N):
                k1 = (k+1) % N
                m.add([(*loops[s][k], z), (*loops[s][k1], z), (*loops[s+1][k1], z), (*loops[s+1][k], z)], 'Panel', (0, 0, up))
        for i in range(nx):
            for j in range(ny):
                m.add([(gx(i), gy(j), z), (gx(i+1), gy(j), z), (gx(i+1), gy(j+1), z), (gx(i), gy(j+1), z)], 'Panel', (0, 0, up))
    for k in range(N):
        k1 = (k+1) % N; a, b = out[k], out[k1]
        m.add([(*a, zt), (*b, zt), (*b, zb), (*a, zb)], 'Panel', (a[0]+b[0], a[1]+b[1], 0))
    return m

def bar(name, stations, mat):
    """A bevelled bar along x: stations (x, y_inner, y_outer); cross-section of 6 points, ends capped with 2 quads."""
    m = Mesh(name); zb, zt, e = 0.030, 0.100, 0.024
    def sec(x, yi, yo):
        ey = e if yo > yi else -e     # works for a bar along the top or the bottom edge
        return [(x, yi, zb), (x, yo, zb), (x, yo, zt-e), (x, yo-ey, zt), (x, yi+ey, zt), (x, yi, zt-e)]
    S = [sec(*st) for st in stations]
    for a, b in zip(S, S[1:]):
        for p in range(6):
            p1 = (p+1) % 6; m.add([a[p], b[p], b[p1], a[p1]], mat)
    for s, sx in ((S[0], -1), (S[-1], 1)):
        m.add([s[0], s[1], s[2], s[5]], mat, (sx, 0, 0)); m.add([s[2], s[3], s[4], s[5]], mat, (sx, 0, 0))
    return m
def edge_bar(name, side):
    """The champion frame's thick bar along the top (side=1) or bottom (side=-1), with raised shoulders before each corner."""
    xe, yi, yo, ys = W-CH-0.004, side*(H-0.15), side*(H-0.004), side*(H+0.018)
    xs = [(-xe, yo), (-xe+0.03, ys), (-xe+0.26, ys), (-xe+0.36, yo), (-0.45, yo), (0, yo), (0.45, yo), (xe-0.36, yo), (xe-0.26, ys), (xe-0.03, ys), (xe, yo)]
    return bar(name, [(x, yi, y) for x, y in xs], 'PaleGold')

# ---------------- the gem setting at the top edge (where the champion frame has its little point) ----------------
GY, GA, GB = H + 0.03, 0.215, 0.305   # bezel centre y, half width, half height (the icon's 1:1.42 diamond)
def rhombus(d, mids=True):
    s = math.hypot(GA, GB); a, b = GA - d*s/GB, GB - d*s/GA
    c = [(0, GY+b), (-a, GY), (0, GY-b), (a, GY)]
    if not mids: return c
    out = []
    for i in range(4): out += [c[i], ((c[i][0]+c[(i+1) % 4][0])/2, (c[i][1]+c[(i+1) % 4][1])/2)]
    return out
# The seat and crystal sit above the top bar (bar top z = 0.100) so nothing runs through the gem (visible with transmission).
# Original gem and setting, only lifted by LIFT so the bar no longer runs through the gem (the gem may overlap the setting).
LIFT = 0.033
SEAT_Z = 0.080 + LIFT
BEZEL = [(0.000, -0.040)] + [(d, z + LIFT) for d, z in [(0.000, 0.080), (0.014, 0.118), (0.034, 0.138), (0.056, 0.134),
         (0.070, 0.118), (0.080, 0.096), (0.088, 0.078)]] + [(0.088, -0.040)]
def bezel():
    m = Mesh('Bezel'); sweep(m, rhombus, BEZEL, ['PaleGold']*len(BEZEL)); return m
def seat():
    m = Mesh('Seat'); c = rhombus(0.082, mids=False); zt, zb = SEAT_Z, -0.040
    m.add([(*p, zt) for p in c], 'Steel', (0, 0, 1)); m.add([(*p, zb) for p in c], 'Steel', (0, 0, -1))
    for i in range(4):
        a, b = c[i], c[(i+1) % 4]
        m.add([(*a, zt), (*b, zt), (*b, zb), (*a, zb)], 'Steel', ((a[0]+b[0])/2, (a[1]+b[1])/2 - GY, 0))
    return m
def crystal():
    m = Mesh('Crystal'); z0 = SEAT_Z; k = 0.30; sc = 0.148
    base = [(0, 1.42), (1, 0), (0, -1.42), (-1, 0)]
    C = [(x*sc, GY + y*sc, z0) for x, y in base]
    mid = lambda a, b, z: ((a[0]+b[0])/2, (a[1]+b[1])/2, z)
    CM = [mid(C[i], C[(i+1) % 4], z0 + 0.045) for i in range(4)]                      # girdle ridge
    A2 = [(p[0]*.45, GY + (p[1]-GY)*.45, z0 + 0.082) for p in CM]                       # table edge
    AC = [(p[0]*.45, GY + (p[1]-GY)*.45, z0 + 0.076) for p in C]
    APEX, CB = (0, GY, z0 + 0.088), (0, GY, z0)                                         # barely domed table
    for i in range(4):
        n = (i+1) % 4
        m.add([C[i], CM[i], A2[i], AC[i]], 'Crystal', (CM[i][0], CM[i][1]-GY, .6))
        m.add([CM[i], C[n], AC[n], A2[i]], 'Crystal', (CM[i][0], CM[i][1]-GY, .6))
        m.add([AC[i], A2[i], APEX, A2[(i-1) % 4]], 'Crystal', (0, 0, 1))
        m.add([C[i], CM[i], CB, CM[(i-1) % 4]], 'Crystal', (0, 0, -1))
    return m

def hex_boss():
    """The hexagonal boss at the bottom centre: bevelled hexagonal slab (sides, bevel ring, top and bottom as 2 quads each)."""
    m = Mesh('HexBoss'); cy, r0, r1 = -H - 0.01, 0.135, 0.078; zb, zm, zt = -0.035, 0.088, 0.118
    hx = lambda r, z: [(r*math.cos(math.radians(60*i)), cy + r*0.82*math.sin(math.radians(60*i)), z) for i in range(6)]
    B, T, I = hx(r0, zb), hx(r0, zm), hx(r1, zt)
    for i in range(6):
        n = (i+1) % 6; mx, my = (B[i][0]+B[n][0])/2, (B[i][1]+B[n][1])/2 - cy
        m.add([B[i], B[n], T[n], T[i]], 'PaleGold', (mx, my, 0))
        m.add([T[i], T[n], I[n], I[i]], 'PaleGold', (mx, my, 1))
    for ring, up in ((I, 1), (B, -1)):
        m.add([ring[0], ring[1], ring[2], ring[3]], 'PaleGold', (0, 0, up)); m.add([ring[3], ring[4], ring[5], ring[0]], 'PaleGold', (0, 0, up))
    return m

parts = [card_frame(), card_panel(), edge_bar('TopBar', 1), edge_bar('BottomBar', -1), bezel(), seat(), crystal()]
print('one card:')
for p in parts: p.orient(); p.check()

# ---------------- the fan: rotate about a pivot below the cards, back cards further back ----------------
PIVOT = (0, -3.1)
CARDS = [('Card', 0.0, 0.0)]   # one card at the origin, upright, facing +Z
def xform(angle, z):
    a = math.radians(angle); c, s = math.cos(a), math.sin(a)
    # rotation about PIVOT = rotate about origin, then translate
    tx = PIVOT[0] - (c*PIVOT[0] - s*PIVOT[1]); ty = PIVOT[1] - (s*PIVOT[0] + c*PIVOT[1])
    return (tx, ty, z), angle
def apply(p, t, angle):
    a = math.radians(angle); c, s = math.cos(a), math.sin(a)
    return (c*p[0] - s*p[1] + t[0], s*p[0] + c*p[1] + t[1], p[2] + t[2])

# ---------------- normals: smooth across small angles (frame corners), hard on facet edges ----------------
def normals(m, limit=32):
    fn = [newell([m.v[i] for i in f]) for f in m.f]
    by_v = collections.defaultdict(list)
    for fi, f in enumerate(m.f):
        for i in f: by_v[i].append(fi)
    cl = math.cos(math.radians(limit)); out = []
    for fi, f in enumerate(m.f):
        if m.m[fi] == 'Crystal': out.append([fn[fi]]*len(f)); continue   # crystal stays faceted
        row = []
        for i in f:
            n = [0, 0, 0]
            for g in by_v[i]:
                if dot(fn[g], fn[fi]) >= cl: n = [n[k]+fn[g][k] for k in range(3)]
            L = math.sqrt(dot(n, n)); row.append([x/L for x in n])
        out.append(row)
    return out
NRM = {p.name: normals(p) for p in parts}

MATS = {  # base colour, metallic, roughness, emissive
    'PaleGold': ((0.89, 0.70, 0.33), 1.0, 0.22, (0, 0, 0)),   # top bar, bezel, hex boss: warm gold
    'Gold':     ((0.97, 0.80, 0.45), 1.0, 0.18, (0, 0, 0)),   # bright bead
    'Bronze':   ((0.66, 0.50, 0.25), 1.0, 0.34, (0, 0, 0)),   # deeper gold outer band
    'Steel':    ((0.30, 0.35, 0.55), 1.0, 0.35, (0, 0, 0)),   # blue-steel lining against the art
    'Panel':    ((0.067, 0.082, 0.11), 0.0, 0.6, (0, 0, 0)),  # #11151C
    'Crystal': ((0.10, 0.76, 0.71), 0.1, 0.08, (0.10, 0.76, 0.71)),
}
MAT_ORDER = list(MATS)

# ---------------- OBJ (transforms baked) ----------------
with open(OUT + '.mtl', 'w') as f:
    for n, (c, met, rough, e) in MATS.items():
        f.write(f'newmtl {n}\nKd {c[0]} {c[1]} {c[2]}\nKs 1 1 1\nNs {int((1-rough)*400)}\nPm {met}\nPr {rough}\nKe {e[0]} {e[1]} {e[2]}\n\n')
with open(OUT + '.obj', 'w') as f:
    f.write(f'# Three fanned cards, closed all-quad meshes\nmtllib {OUT.split("/")[-1]}.mtl\n')
    vbase = nbase = 1
    for cname, ang, z in CARDS:
        t, ang = xform(ang, z); a = math.radians(ang)
        for p in parts:
            f.write(f'o {cname}_{p.name}\n')
            for v in p.v: f.write('v %.6f %.6f %.6f\n' % apply(v, t, ang))
            nl = []
            for row in NRM[p.name]:
                for n in row: nl.append((math.cos(a)*n[0]-math.sin(a)*n[1], math.sin(a)*n[0]+math.cos(a)*n[1], n[2]))
            for n in nl: f.write('vn %.5f %.5f %.5f\n' % n)
            cur, ni = None, nbase
            for fi, face in enumerate(p.f):
                if p.m[fi] != cur: cur = p.m[fi]; f.write(f'usemtl {cur}\n')
                f.write('f ' + ' '.join(f'{i+vbase}//{ni+k}' for k, i in enumerate(face)) + '\n'); ni += len(face)
            vbase += len(p.v); nbase = ni

# ---------------- USDA (Karma / Solaris friendly: UsdPreviewSurface, per-card Xforms) ----------------
def fl(v): return f'{v:.6g}'
def tup(t): return '(' + ', '.join(fl(x) for x in t) + ')'
import re
snake = lambda n: re.sub(r'(?<!^)(?=[A-Z])', '_', n).lower()   # TopBar -> top_bar
# Hierarchy for Solaris: /root/geo/card/<mesh>, lowercase names, geometry only.
u = ['#usda 1.0\n(\n    defaultPrim = "root"\n    metersPerUnit = 0.1\n    upAxis = "Y"\n)\n\n'
     'def Xform "root"\n{\n    def Xform "geo"\n    {\n        def Xform "card"\n        {\n']
for p in parts:
    I = ' ' * 16
    nl = [tup(n) for row in NRM[p.name] for n in row]
    u.append(f'            def Mesh "{snake(p.name)}"\n            {{\n{I}uniform token subdivisionScheme = "none"\n'
             f'{I}int[] faceVertexCounts = [{", ".join(str(len(fc)) for fc in p.f)}]\n'
             f'{I}int[] faceVertexIndices = [{", ".join(str(i) for fc in p.f for i in fc)}]\n'
             f'{I}point3f[] points = [{", ".join(tup(v) for v in p.v)}]\n'
             f'{I}normal3f[] normals = [{", ".join(nl)}] (\n{I}    interpolation = "faceVarying"\n{I})\n'
             '            }\n')
u.append('        }\n    }\n}\n')
open(OUT + '.usda', 'w').write(''.join(u))

# ---------------- FBX 7.4 ASCII (quads kept; per-card null with the fan transform) ----------------
def arr(name, vals, ind):
    return f'{ind}{name}: *{len(vals)} {{\n{ind}\ta: ' + ','.join(vals) + f'\n{ind}}}\n'
f6 = lambda v: ('%.6f' % v).rstrip('0').rstrip('.') if abs(v) > 1e-9 else '0'
objs, conns, nid = [], [], [100000]
def new_id(): nid[0] += 1; return nid[0]
mat_id = {}
for n, (c, met, rough, e) in MATS.items():
    mat_id[n] = new_id()
    objs.append(f'\tMaterial: {mat_id[n]}, "Material::{n}", "" {{\n\t\tVersion: 102\n\t\tShadingModel: "phong"\n\t\tMultiLayer: 0\n\t\tProperties70:  {{\n'
                f'\t\t\tP: "DiffuseColor", "Color", "", "A",{",".join(map(str, c))}\n\t\t\tP: "EmissiveColor", "Color", "", "A",{",".join(map(str, e))}\n'
                f'\t\t\tP: "EmissiveFactor", "Number", "", "A",{4 if n == "Crystal" else 0}\n\t\t\tP: "SpecularColor", "Color", "", "A",1,1,1\n'
                f'\t\t\tP: "Shininess", "double", "Number", "",{int((1-rough)*100)}\n\t\t\tP: "ReflectionFactor", "Number", "", "A",{met}\n\t\t}}\n\t}}\n')
counts = collections.Counter()
for cname, ang, z in CARDS:
    t, ang = xform(ang, z)
    null_id, attr_id = new_id(), new_id()
    objs.append(f'\tNodeAttribute: {attr_id}, "NodeAttribute::", "Null" {{\n\t\tTypeFlags: "Null"\n\t}}\n')
    objs.append(f'\tModel: {null_id}, "Model::{cname}", "Null" {{\n\t\tVersion: 232\n\t\tProperties70:  {{\n'
                f'\t\t\tP: "Lcl Translation", "Lcl Translation", "", "A",{",".join(f6(x) for x in t)}\n'
                f'\t\t\tP: "Lcl Rotation", "Lcl Rotation", "", "A",0,0,{f6(ang)}\n\t\t}}\n\t\tShading: Y\n\t\tCulling: "CullingOff"\n\t}}\n')
    conns += [f'\tC: "OO",{attr_id},{null_id}\n', f'\tC: "OO",{null_id},0\n']; counts['Model'] += 1; counts['NodeAttribute'] += 1
    for p in parts:
        gid, mid = new_id(), new_id()
        used = sorted(set(p.m), key=MAT_ORDER.index)
        pvi = []
        for fc in p.f: pvi += [str(i) for i in fc[:-1]] + [str(-fc[-1]-1)]
        nrm = [f6(x) for row in NRM[p.name] for n in row for x in n]
        objs.append(f'\tGeometry: {gid}, "Geometry::{cname}_{p.name}", "Mesh" {{\n')
        objs.append(arr('Vertices', [f6(x) for v in p.v for x in v], '\t\t'))
        objs.append(arr('PolygonVertexIndex', pvi, '\t\t'))
        objs.append('\t\tGeometryVersion: 124\n\t\tLayerElementNormal: 0 {\n\t\t\tVersion: 101\n\t\t\tName: ""\n'
                    '\t\t\tMappingInformationType: "ByPolygonVertex"\n\t\t\tReferenceInformationType: "Direct"\n')
        objs.append(arr('Normals', nrm, '\t\t\t'))
        objs.append('\t\t}\n\t\tLayerElementMaterial: 0 {\n\t\t\tVersion: 101\n\t\t\tName: ""\n\t\t\tMappingInformationType: "ByPolygon"\n'
                    '\t\t\tReferenceInformationType: "IndexToDirect"\n')
        objs.append(arr('Materials', [str(used.index(x)) for x in p.m], '\t\t\t'))
        objs.append('\t\t}\n\t\tLayer: 0 {\n\t\t\tVersion: 100\n\t\t\tLayerElement:  {\n\t\t\t\tType: "LayerElementNormal"\n\t\t\t\tTypedIndex: 0\n\t\t\t}\n'
                    '\t\t\tLayerElement:  {\n\t\t\t\tType: "LayerElementMaterial"\n\t\t\t\tTypedIndex: 0\n\t\t\t}\n\t\t}\n\t}\n')
        objs.append(f'\tModel: {mid}, "Model::{cname}_{p.name}", "Mesh" {{\n\t\tVersion: 232\n\t\tProperties70:  {{\n\t\t}}\n\t\tShading: T\n\t\tCulling: "CullingOff"\n\t}}\n')
        conns += [f'\tC: "OO",{mid},{null_id}\n', f'\tC: "OO",{gid},{mid}\n'] + [f'\tC: "OO",{mat_id[x]},{mid}\n' for x in used]
        counts['Model'] += 1; counts['Geometry'] += 1
counts['Material'] = len(MATS)
defs = ''.join(f'\tObjectType: "{k}" {{\n\t\tCount: {v}\n\t}}\n' for k, v in counts.items())
fbx = ('; FBX 7.4.0 project file\n; Three fanned cards with an emissive crystal, closed all-quad meshes\n'
       'FBXHeaderExtension:  {\n\tFBXHeaderVersion: 1003\n\tFBXVersion: 7400\n\tCreator: "cards3d/build.py"\n}\n'
       'GlobalSettings:  {\n\tVersion: 1000\n\tProperties70:  {\n'
       '\t\tP: "UpAxis", "int", "Integer", "",1\n\t\tP: "UpAxisSign", "int", "Integer", "",1\n'
       '\t\tP: "FrontAxis", "int", "Integer", "",2\n\t\tP: "FrontAxisSign", "int", "Integer", "",1\n'
       '\t\tP: "CoordAxis", "int", "Integer", "",0\n\t\tP: "CoordAxisSign", "int", "Integer", "",1\n'
       '\t\tP: "UnitScaleFactor", "double", "Number", "",10\n\t}\n}\n'
       f'Definitions:  {{\n\tVersion: 100\n\tCount: {sum(counts.values())}\n{defs}}}\n'
       'Objects:  {\n' + ''.join(objs) + '}\nConnections:  {\n' + ''.join(conns) + '}\n')
open(OUT + '.fbx', 'w').write(fbx)
print('wrote', OUT + '.{obj,mtl,usda,fbx}')
