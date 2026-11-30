"""An original vortex mark: blades swept around the centre, each a tapered crescent with sharp tips.
Writes SVG, a 4096 px PNG (transparent), and a closed extruded mesh (OBJ) ready for VDB from Polygons."""
import math, sys, numpy as np
from shapely.geometry import Polygon
from shapely.ops import unary_union
from PIL import Image, ImageDraw
OUT = sys.argv[1]
N, SWEEP = int(sys.argv[2]) if len(sys.argv) > 2 else 5, math.radians(150)

def blade(phi, r0, r1, w, sweep, steps=240):
    """Centre line spirals outward from r0 to r1 over `sweep`; width swells then tapers to a sharp tip at each end."""
    t = np.linspace(0, 1, steps)
    th = phi + t * sweep
    rc = r0 + (r1 - r0) * t**0.85
    h = w * np.sin(np.pi * t**0.62) ** 1.25            # fat early, long thin outer tip
    outer = np.c_[(rc + h) * np.cos(th), (rc + h) * np.sin(th)]
    inner = np.c_[(rc - h*0.55) * np.cos(th), (rc - h*0.55) * np.sin(th)]   # most of the bulge on the outside
    return Polygon(np.vstack([outer, inner[::-1]])).buffer(0)

parts = []
for k in range(N):
    phi = 2 * math.pi * k / N
    parts.append(blade(phi, 0.30, 1.00, 0.125, SWEEP))           # main blade
    parts.append(blade(phi + 0.62, 0.40, 0.70, 0.045, SWEEP*0.55))  # thin inner sliver riding along it
shape = unary_union(parts)
from shapely import affinity
b = shape.bounds; c = ((b[0]+b[2])/2, (b[1]+b[3])/2); k = 1/max(b[2]-b[0], b[3]-b[1])*2
shape = affinity.scale(affinity.translate(shape, -c[0], -c[1]), k, k, origin=(0, 0))   # centred, 2 units across
shape = shape.buffer(0.0035, quad_segs=6)   # tips end in a tiny rounded point (no zero-width slivers for VDB)
geoms = list(shape.geoms) if shape.geom_type == 'MultiPolygon' else [shape]
print('pieces', len(geoms), 'holes', sum(len(g.interiors) for g in geoms))

# SVG
def ring_d(c): return 'M' + ' L'.join(f'{x*470+512:.2f},{512-y*470:.2f}' for x, y in c.coords) + ' Z'
d = ' '.join(ring_d(g.exterior) + ''.join(' ' + ring_d(i) for i in g.interiors) for g in geoms)
open(OUT + '.svg', 'w').write(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024"><path fill="#F08A12" fill-rule="evenodd" d="{d}"/></svg>\n')

# PNG, supersampled
S = 4096; SS = 2; big = Image.new('L', (S*SS, S*SS), 0); dr = ImageDraw.Draw(big)
tr = lambda c: [((x*0.46+0.5)*S*SS, (0.5-y*0.46)*S*SS) for x, y in c.coords]
for g in geoms:
    dr.polygon(tr(g.exterior), fill=255)
    for i in g.interiors: dr.polygon(tr(i), fill=0)
a = big.resize((S, S), Image.LANCZOS)
img = Image.new('RGBA', (S, S), (240, 138, 18, 0)); img.putalpha(a); img.save(OUT + '.png')
prev = Image.new('RGB', (S, S), (255, 255, 255)); prev.paste(Image.new('RGB', (S, S), (240, 138, 18)), mask=a); prev.resize((900, 900), Image.LANCZOS).save(OUT + '_preview.png')

# closed extruded mesh (Y up, facing +Z, 2 units across, 0.15 deep)
import trimesh
meshes = [trimesh.creation.extrude_polygon(g.simplify(0.0008), 0.15) for g in geoms]
m = trimesh.util.concatenate(meshes); m.apply_translation((0, 0, -0.075)); m.merge_vertices()
print('watertight', m.is_watertight, 'winding ok', m.is_winding_consistent, 'faces', len(m.faces))
m.export(OUT + '.obj')
