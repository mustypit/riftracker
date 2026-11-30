# Icon source: fanned cards (Royal Ruby)

| File | What |
|---|---|
| `card_build.py` | Generates one card (frame, panel, top/bottom bars, bezel, seat, crystal): closed all-quad meshes; writes OBJ/USDA/FBX. `python3 card_build.py card` |
| `vortex.py` | The original vortex mark: SVG, PNG and a closed extruded mesh. `python3 vortex.py vortex 5` |
| `card.obj`, `vortex.obj` | The meshes the scene uses |
| `c2w.npy` | The owner's Karma camera (camera-to-world, from the EXR header of `render_test_v01.exr`), 14.92° FOV |
| `fit.npy`, `logo_fit.npy` | Back-card placements and the logo's rotation/scale/position, fitted to that render |
| `scene.py` | Builds the scene in Blender and renders a look: 1 Royal Ruby (the icon), 2 Hextech Teal, 3 Obsidian Ember |
| `post_variant.py` | Background, bloom (mostly from the emission pass, so the logo carries the glow), grade |
| `icon.py` | Centres the fan in a 108 dp layer inside the 66 dp safe circle, posts it, writes mask previews |
| (not in git) | Scene files (`.blend`, USD) stay out of the repo: `scene.py` rebuilds the scene; set `SAVE_BLEND=<path>` to save it |

Re-render (Blender 4.2 as a Python module: `pip install bpy==4.2.0` on Python 3.11; post needs `OpenEXR scipy pillow`):

```bash
python scene.py 1 v1.exr 128 1440
python3 icon.py
```

`icon.py` writes `layer.png` (resize it to the five mipmap sizes 108/162/216/324/432 px) and
`masks.png` / `safezone.png` to check it. Look notes: the logo's caps are metal and only its side walls emit
(hidden from glossy rays, so the gold doesn't mirror hot spots); the softbox lights only the centre card and
logo; each gem gets one small light placed so its table facet reflects a crisp diamond glint into the camera;
gems are scaled 1.28× in the scene so they sit into their settings.
