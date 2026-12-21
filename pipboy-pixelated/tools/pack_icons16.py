"""Packs edited single-icon PNGs back into the atlas.
  python3 tools/pack_icons16.py <folder with NAME.png files>
Each PNG is 16x16, RGBA. Only the white level and alpha matter: the game tints the icon, so draw in white/grey
(255 = main stroke, ~166 = mid, ~96 = dim) with transparent background. Missing files keep their current art."""
import sys, json, pathlib
from PIL import Image
root = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/pipboy_pixelated/textures/gui"
names = json.load(open(root / "icons16.json"))
names = names["icons"] if isinstance(names, dict) else names
atlas = Image.open(root / "icons16.png").convert("RGBA")
src = pathlib.Path(sys.argv[1]); n = 0
for i, name in enumerate(names):
    f = src / f"{name}.png"
    if f.exists():
        im = Image.open(f).convert("RGBA")
        assert im.size == (16, 16), f"{f.name} must be 16x16"
        atlas.paste(im, ((i % 8) * 16, (i // 8) * 16)); n += 1
atlas.save(root / "icons16.png"); print("packed", n, "icons")
