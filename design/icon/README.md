# App icon: Royal Ruby

Three fanned gold cards with ruby gems and a glowing gold vortex on the centre card, rendered in Blender
Cycles. The owner modelled and laid out the scene in Houdini; `cards/` rebuilds it with the same camera.

- `cards_layer.png`: the adaptive-icon layer (1728 px = 108 dp). The whole fan sits inside the 66 dp safe
  circle, so no launcher mask cuts it. Exported to `app/src/main/res/mipmap-*/ic_launcher_foreground.webp`.
  The background colour `@color/icon_background` (#060712) is the render's edge colour.
- `logo.png`: the README logo (the 72 dp visible viewport, 320 px).
- Themed (monochrome) icon: `res/drawable/ic_launcher_monochrome.xml`, the vortex (`cards/vortex.py`
  geometry, 50 dp across).
- `cards/`: everything needed to re-render (see its README). `rune/`: the previous icon (golden rune).

Riot's logos are not used (their policy forbids it); the cards, gem and vortex are original.
