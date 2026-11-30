"""Post for the Blender variants: background, bloom from the emissive logo walls and highlights, grade."""
import OpenEXR, numpy as np, sys
from scipy.ndimage import gaussian_filter
from PIL import Image
V, src, dst = int(sys.argv[1]), sys.argv[2], sys.argv[3]
ch = OpenEXR.File(src).parts[0].channels
px = ch['ViewLayer.Combined'].pixels.astype(np.float32)
emit = np.nan_to_num(ch['ViewLayer.Emit'].pixels.astype(np.float32))[..., :3]
px = np.nan_to_num(px); rgb, a = px[..., :3], px[..., 3:4]
H, W = a.shape[:2]; yy, xx = np.mgrid[0:H, 0:W] / H
P = {1: dict(base=(0.010, 0.010, 0.020), pool=(0.030, 0.020, 0.026), bloom=1.0, tint=(1.03, 0.97, 0.88), shadow=(-0.002, 0, 0.004), exp=1.05),
     2: dict(base=(0.004, 0.012, 0.018), pool=(0.010, 0.034, 0.045), bloom=1.1, tint=(0.95, 1.0, 1.04), shadow=(0, 0.002, 0.005), exp=1.10),
     3: dict(base=(0.008, 0.005, 0.004), pool=(0.040, 0.014, 0.006), bloom=1.25, tint=(1.05, 0.95, 0.85), shadow=(0.003, 0, -0.001), exp=1.15)}[V]
r = np.hypot(xx - 0.49, (yy - 0.47) * 1.05)
bg = np.array(P['base']) + np.array(P['pool']) * np.exp(-(r / 0.42) ** 2)[..., None]
bg = bg * (1 - 0.65 * np.clip(r / 0.75, 0, 1) ** 2)[..., None]
sh = gaussian_filter(np.roll(a[..., 0], (int(H*0.01), int(W*0.004)), (0, 1)), H * 0.016)[..., None]
img = rgb + bg * (1 - 0.55 * sh) * (1 - a)
lum = img @ np.array([0.2126, 0.7152, 0.0722])
hi = img * np.clip((lum - 1.0) / 3.0, 0, 1)[..., None]
hi = hi * (2.0 / np.maximum(lum, 2.0))[..., None]      # cap each pixel's contribution: tiny glints can't flare into blobs
k = H / 1440
img = img + 0.35 * sum(w * gaussian_filter(hi, (s*k, s*k, 0)) for s, w in ((2, 0.30), (7, 0.30), (22, 0.20)))      # highlights: tight, subtle
E = emit * (3.0 / np.maximum(emit @ np.array([0.2126, 0.7152, 0.0722]), 3.0))[..., None]
img = img + P['bloom'] * sum(w * gaussian_filter(E, (s*k, s*k, 0)) for s, w in ((3, 0.22), (10, 0.30), (30, 0.32), (80, 0.26), (180, 0.14)))  # the logo carries the glow
img *= P['exp'] * np.array(P['tint'])
L = np.clip(img @ np.array([0.2126, 0.7152, 0.0722]), 0, 1)
img = img + np.array(P['shadow']) * (1 - np.clip(L * 4, 0, 1))[..., None]
x = np.maximum(img, 0) * 0.92
x = np.clip((x*(2.51*x + 0.03)) / (x*(2.43*x + 0.59) + 0.14), 0, 1)
x *= (1 - 0.18 * np.clip(r / 0.8, 0, 1) ** 2)[..., None]
x = np.where(x <= 0.0031308, 12.92*x, 1.055*np.power(x, 1/2.4) - 0.055)
Image.fromarray((np.clip(x, 0, 1)*255 + .5).astype(np.uint8)).save(dst)
