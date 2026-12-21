"""Generates textures/gui/glyphs.png: 128x128, 16 columns of 8px-wide glyph strips (each cell 8x8, a 5x7 random pixel glyph).
Original random glyphs; the overlay scrolls columns of this texture by UV for the 'hacked' code-stream look."""
import random
from PIL import Image
rng = random.Random(1952)
img = Image.new('RGBA', (128, 128), (0, 0, 0, 0)); px = img.load()
for cy in range(16):
    for cx in range(16):
        if rng.random() < 0.18: continue                    # gaps so streams have breathing room
        bright = 255 if rng.random() < 0.2 else (170 if rng.random() < 0.6 else 100)
        for gy in range(7):
            for gx in range(3):                              # left half 3 wide, mirrored to 5 wide
                if rng.random() < 0.5:
                    for x in (gx, 4 - gx): px[cx * 8 + 1 + x, cy * 8 + gy] = (255, 255, 255, bright)
img.save('src/main/resources/assets/pipboy_pixelated/textures/gui/glyphs.png'); print('ok')
