"""Paints the solid detail patches (y >= 36) used by the Stage 4 wrist-model parts.
Idempotent: only touches the area below y=36 of wrist_device.png. Patches are 24x12 so any cuboid up to 6x6x6 unwraps inside them.
  (0,36) METAL   (24,36) BRASS   (0,48) STRAP (stitched)   (24,48) DARK   (0,60) SLAT (dark)   (24,60) BUTTON (amber cap)"""
from PIL import Image, ImageDraw
import pathlib
P = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/pipboy_pixelated/textures/entity/wrist_device.png"
im = Image.open(P).convert("RGBA")
d = ImageDraw.Draw(im)
def patch(x, y, base, hi, lo, stitch=None):
    d.rectangle([x, y, x + 23, y + 11], fill=base)
    d.line([x, y, x + 23, y], fill=hi)
    d.line([x, y + 11, x + 23, y + 11], fill=lo)
    if stitch:
        for sx in range(x + 1, x + 23, 3): d.point((sx, y + 5), fill=stitch)
patch(0, 36, (122, 128, 112, 255), (154, 160, 140, 255), (84, 90, 80, 255))
patch(24, 36, (176, 146, 78, 255), (214, 186, 116, 255), (120, 94, 48, 255))
patch(0, 48, (46, 56, 50, 255), (66, 78, 70, 255), (28, 34, 30, 255), (110, 124, 112, 255))
patch(24, 48, (22, 30, 26, 255), (36, 46, 40, 255), (12, 16, 14, 255))
patch(0, 60, (18, 24, 20, 255), (30, 38, 33, 255), (8, 12, 10, 255))
patch(24, 60, (150, 120, 62, 255), (196, 164, 92, 255), (96, 74, 38, 255))
im.save(P)
print("wrist patches painted", im.size)
