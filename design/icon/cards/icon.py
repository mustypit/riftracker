"""Adaptive-icon layer from look 1: the whole fan inside the 66 dp safe circle of the 108 dp layer."""
import OpenEXR, numpy as np, subprocess, sys
from PIL import Image, ImageDraw
R, cx, cy = np.load('icon_circle.npy'); SAFE = 33.0            # dp radius of the guaranteed-visible circle
S = int(round(R * 108 / (SAFE - 0.5)))                          # half a dp of margin for the glow
ch = OpenEXR.File('v1.exr').parts[0].channels
comb = ch['ViewLayer.Combined'].pixels.astype(np.float32); emit = ch['ViewLayer.Emit'].pixels.astype(np.float32)[..., :3]
big_c = np.zeros((S, S, 4), np.float32); big_e = np.zeros((S, S, 3), np.float32)
ox, oy = int(round(S/2 - cx)), int(round(S/2 - cy))
big_c[oy:oy+1440, ox:ox+1440] = comb; big_e[oy:oy+1440, ox:ox+1440] = emit
OpenEXR.File({'compression': OpenEXR.ZIP_COMPRESSION, 'type': OpenEXR.scanlineimage},
             {'ViewLayer.Combined': big_c, 'ViewLayer.Emit': big_e}).write('layer.exr')
subprocess.run(['python3', '-I', 'post_variant.py', '1', 'layer.exr', 'layer.png'], check=True)
img = Image.open('layer.png').convert('RGB'); print('layer', img.size)
edge = np.asarray(img)[[0, -1]].reshape(-1, 3).mean(0); print('edge colour #%02X%02X%02X' % tuple(int(v) for v in edge))

# previews under launcher masks, at the 72 dp viewport, plus a small home-screen size
def mask(shape, n):
    m = Image.new('L', (n, n), 0); d = ImageDraw.Draw(m)
    if shape == 'circle': d.ellipse((0, 0, n-1, n-1), fill=255)
    elif shape == 'rounded': d.rounded_rectangle((0, 0, n-1, n-1), radius=int(n*0.22), fill=255)
    elif shape == 'squircle':
        t = np.linspace(0, 2*np.pi, 400); p = 4
        xs = np.sign(np.cos(t))*np.abs(np.cos(t))**(2/p); ys = np.sign(np.sin(t))*np.abs(np.sin(t))**(2/p)
        d.polygon([((x+1)/2*(n-1), (y+1)/2*(n-1)) for x, y in zip(xs, ys)], fill=255)
    elif shape == 'teardrop':
        d.ellipse((0, 0, n-1, n-1), fill=255); d.rectangle((n//2, n//2, n-1, n-1), fill=255)
    return m
V = 600; crop = img.crop((int(S*18/108), int(S*18/108), int(S*90/108), int(S*90/108))).resize((V, V), Image.LANCZOS)
sheet = Image.new('RGB', (4*V + 5*30, V + 60 + 160), (236, 238, 242))
for i, sh in enumerate(['circle', 'squircle', 'rounded', 'teardrop']):
    sheet.paste(crop, (30 + i*(V+30), 30), mask(sh, V))
    small = crop.resize((144, 144), Image.LANCZOS); sheet.paste(small, (30 + i*(V+30) + V//2 - 72, V + 50), mask(sh, 144))
# the 66 dp safe circle, drawn on the full layer for checking
chk = img.resize((V, V), Image.LANCZOS); d = ImageDraw.Draw(chk)
c, r66, r72 = V/2, V*33/108, V*36/108
d.ellipse((c-r66, c-r66, c+r66, c+r66), outline=(80, 255, 120), width=2); d.rectangle((c-r72, c-r72, c+r72, c+r72), outline=(255, 90, 90), width=2)
sheet.save('masks.png'); chk.save('safezone.png')
