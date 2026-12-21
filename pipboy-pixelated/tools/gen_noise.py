"""Generates textures/gui/noise.png: 128x128 sparse white static (four 64x64 variants used as tiles by the CRT effect)."""
import random, pathlib
from PIL import Image
random.seed(26_1_2)
im = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
px = im.load()
for y in range(128):
    for x in range(128):
        if random.random() < 0.14:
            a = random.choice((24, 40, 64, 96))
            px[x, y] = (255, 255, 255, a)
out = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/pipboy_pixelated/textures/gui/noise.png"
im.save(out); print("wrote", out)
