"""The Sample hand icon (deck's ⋮ menu): three cards fanned out from a pivot at the bottom.
The side cards are cut where the front card covers them, with a gap. Prints the path for RiftIcons."""
import math
from shapely.geometry import box
from shapely import affinity

W, H, R = 8.2, 12, 1.5        # card size and corner radius (24-unit viewport)
PIVOT = (12, 27)              # the fan turns about this point, near the cards' bottom
ANGLE, GAP = 20, 1.2

def card(angle):
    c = box(12 - W / 2 + R, 21 - H + R, 12 + W / 2 - R, 21 - R).buffer(R, resolution=16)
    return affinity.rotate(c, angle, origin=PIVOT)

front = card(0)
cut = front.buffer(GAP, resolution=16)
shape = front.union(card(-ANGLE).difference(cut)).union(card(ANGLE).difference(cut))

def ring(coords):
    pts = list(coords)[:-1]
    return "M" + " L".join(f"{x:.2f} {y:.2f}" for x, y in pts) + "Z"

# Centred in the viewport, without slivers.
x0, y0, x1, y1 = shape.bounds
shape = affinity.translate(shape, 12 - (x0 + x1) / 2, 12 - (y0 + y1) / 2)
k = 20 / max(x1 - x0, y1 - y0)  # 2 units of margin, like Material icons
shape = affinity.scale(shape, k, k, origin=(12, 12))
polys = [g for g in getattr(shape, "geoms", [shape]) if g.area > 1]
print(" ".join(ring(p.exterior.coords) for p in polys))
