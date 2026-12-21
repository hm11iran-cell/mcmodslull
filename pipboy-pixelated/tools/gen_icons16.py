#!/usr/bin/env python3
"""Original 16x16 detailed icon atlas (CC0). Three tone levels so runtime tinting keeps shading:
  '#' = full, 'o' = mid (~65%), '.' = dim (~38%), '_' = transparent.
Output: textures/gui/icons16.png (8 columns) + icons16.json. Run: python3 tools/gen_icons16.py (needs Pillow)."""
import os, json
from PIL import Image

RES = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'pipboy_pixelated', 'textures', 'gui')
LV = {'#': 255, 'o': 166, '.': 96}
I = {}
def ic(name, art): I[name] = art.strip('\n').split('\n')

ic('stat', """
_____######_____
____#oooooo#____
____#o#oo#o#____
____#oooooo#____
_____#o..o#_____
___##########___
__#oo########o#_
__#o##oooooo##o#
__#o##o####o##o#
__#o##oooooo##o#
__####o####o####
_____#oo##oo#___
_____#oo##oo#___
____##oo##oo##__
____###_##_###__
_______________.
""")
ic('items', """
_____########___
___##oooooooo##_
__#oooooooooooo#
__#o##########o#
__#o#oooooooo#o#
__#o#o######o#o#
__#o#o#....#o#o#
__#o#o#....#o#o#
__#o#o######o#o#
__#o#oooooooo#o#
__#o##########o#
__#oooooooooooo#
___##oooooooo##_
____##########__
_____#.....#____
_____#######____
""")
ic('map', """
________________
_####_######_###
_#oo###oooo###o#
_#oo#oo#oo#oo#o#
_#oo#o#o#o#o#o#_
_#oo#o#oo#oo#o#_
_#o##o#oo#oo##o#
_#o#oo##o###o#o#
_#o#o##ooo#o#o##
_#o###oo#oo##o#_
_#oo#oooo#oo#o#_
_#oo##oo#oo##o#_
_####_######_###
________________
________________
________________
""")
ic('data', """
___########_____
__#oooooooo##___
__#o######o#o#__
__#oooooooo#oo#_
__#o######o####_
__#oooooooo#oo#_
__#o######o#oo#_
__#oooooooo#oo#_
__#o####ooo#oo#_
__#oooooooo#oo#_
__#o######o#oo#_
__#oooooooo#oo#_
__##########oo#_
____#.......###_
____#########___
________________
""")
ic('radio', """
___________####_
__________#o###_
_________#o#____
________#o#_____
_#########o#####
_#oooooooooooo#_
_#o########oo#o#
_#o#oooooo#oo#o#
_#o#o####o#oo#o#
_#o#oooooo#oo#o#
_#o########oo#o#
_#o...oooo.oo#o#
_#oooooooooooo#_
_##############_
__#...........#_
__#############_
""")
ic('guide', """
________________
__####____####__
_#oooo#__#oooo#_
_#o##o####o##o#_
_#oooo#oo#oooo#_
_#o##o#oo#o##o#_
_#oooo#oo#oooo#_
_#o##o#oo#o##o#_
_#oooo#oo#oooo#_
_#o##o#oo#o##o#_
_#oooo#oo#oooo#_
_#.###o##o###.#_
__####oooo####__
______####______
________________
________________
""")
ic('settings', """
_______##_______
____#__##__#____
___###oooo###___
____#oooooo#____
__##oo####oo##__
_##ooo#__#ooo##_
##oooo#__#oooo##
##oooo#__#oooo##
_##ooo#__#ooo##_
__##oo####oo##__
____#oooooo#____
___###oooo###___
____#__##__#____
_______##_______
________________
________________
""")
ic('search', """
_____######_____
___##oooooo##___
__#oo######oo#__
_#oo#______#oo#_
_#o#________#o#_
_#o#________#o#_
_#o#________#o#_
_#oo#______#oo#_
__#oo######oo#__
___##oooooo###__
_____######o###_
___________o###_
____________###_
_____________###
________________
________________
""")
ic('star', """
_______##_______
_______##_______
______####______
______#oo#______
_############___
##oooooooooooo##
_##oooooooooo##_
__##oooooooo##__
___##oooooo##___
___#oooooooo#___
__#ooo####ooo#__
__#oo##__##oo#__
_##o##____##o##_
_###______###___
________________
________________
""")
ic('bookmark', """
____########____
____#oooooo#____
____#oooooo#____
____#o####o#____
____#oooooo#____
____#o####o#____
____#oooooo#____
____#oooooo#____
____#oooooo#____
____#oooooo#____
____#ooo##oo#___
____#oo#__#oo#__
____#o#____#o#__
____##______##__
________________
________________
""")
ic('arrow_l', """
________________
_______#________
______##________
_____#o#________
____#oo#########
___#ooooooooooo#
__#oooooooooooo#
___#ooooooooooo#
____#oo#########
_____#o#________
______##________
_______#________
________________
________________
________________
________________
""")
ic('arrow_r', """
________________
________#_______
________##______
________#o#_____
#########oo#____
#ooooooooooo#___
#oooooooooooo#__
#ooooooooooo#___
#########oo#____
________#o#_____
________##______
________#_______
________________
________________
________________
________________
""")
ic('arrow_u', """
________________
_______##_______
______#oo#______
_____#oooo#_____
____#oooooo#____
___#oooooooo#___
__####oooo####__
_____#oooo#_____
_____#oooo#_____
_____#oooo#_____
_____######_____
________________
________________
________________
________________
________________
""")
ic('arrow_d', """
________________
_____######_____
_____#oooo#_____
_____#oooo#_____
_____#oooo#_____
__####oooo####__
___#oooooooo#___
____#oooooo#____
_____#oooo#_____
______#oo#______
_______##_______
________________
________________
________________
________________
________________
""")
ic('close', """
________________
_###________###_
_#oo#______#oo#_
__#oo#____#oo#__
___#oo#__#oo#___
____#oo##oo#____
_____#oooo#_____
______#oo#______
_____#oooo#_____
____#oo##oo#____
___#oo#__#oo#___
__#oo#____#oo#__
_#oo#______#oo#_
_###________###_
________________
________________
""")
ic('play', """
________________
___##___________
___#o##_________
___#ooo##_______
___#oooooo#_____
___#ooooooooo#__
___#oooooooooo#_
___#ooooooooo#__
___#oooooo#_____
___#ooo##_______
___#o##_________
___##___________
________________
________________
________________
________________
""")
ic('pause', """
________________
__####____####__
__#oo#____#oo#__
__#oo#____#oo#__
__#oo#____#oo#__
__#oo#____#oo#__
__#oo#____#oo#__
__#oo#____#oo#__
__#oo#____#oo#__
__#oo#____#oo#__
__#oo#____#oo#__
__#oo#____#oo#__
__####____####__
________________
________________
________________
""")
ic('next', """
________________
__##______###___
__#o##____#oo#__
__#ooo##__#oo#__
__#oooooo_#oo#__
__#ooooooo#oo#__
__#oooooooooo#__
__#ooooooo#oo#__
__#oooooo_#oo#__
__#ooo##__#oo#__
__#o##____#oo#__
__##______###___
________________
________________
________________
________________
""")
ic('prev', """
________________
__###______##___
__#oo#____##o#__
__#oo#__##ooo#__
__#oo#_oooooo#__
__#oo#ooooooo#__
__#oooooooooo#__
__#oo#ooooooo#__
__#oo#_oooooo#__
__#oo#__##ooo#__
__#oo#____##o#__
__###______##___
________________
________________
________________
________________
""")
ic('volume', """
________________
_______#____#___
______##_____#__
_####_#o__#___#_
_#oo#_#o___#__#_
_#oo##oo_#__#__#
_#oo##oo__#_#__#
_#oo##oo__#_#__#
_#oo##oo_#__#__#
_#oo#_#o___#__#_
_####_#o__#___#_
______##_____#__
_______#____#___
________________
________________
________________
""")
ic('lock', """
_____######_____
____#oooooo#____
___#oo####oo#___
___#o#____#o#___
___#o#____#o#___
___#o#____#o#___
_##############_
_#oooooooooooo#_
_#oooooo##oooo#_
_#ooooo####ooo#_
_#oooooo##oooo#_
_#oooooo##oooo#_
_#oooooooooooo#_
_##############_
________________
________________
""")
ic('led', """
________________
_____######_____
___##oooooo##___
__#ooo####ooo#__
__#oo#####ooo#__
_#oo####oooooo#_
_#oo###ooooooo#_
_#ooooooooooooo#
_#ooooooooooooo#
__#ooooooooooo#_
__#ooooooooooo#_
___##ooooooo##__
_____#######____
________________
________________
________________
""")
ic('heart', """
________________
__####____####__
_#oo###__#o####_
#oo#####o#oo####
#o#oo####ooooo##
#o#oooooooooooo#
#ooooooooooooo##
_#oooooooooooo#_
__#ooooooooooo#_
___#ooooooooo#__
____#ooooooo#___
_____#ooooo#____
______#ooo#_____
_______#o#______
________#_______
________________
""")
ic('hunger', """
________________
_____##_________
____#oo#____##__
____#o#____#o#__
__######__#o#___
_#oooooo###o#___
#oooooooooo#____
#ooo######oo#___
#oo#oooooo#o#___
#oo#o####o#oo#__
#oo#oooooo#oo#__
_#oo######oo#___
__#oooooooo#____
___########_____
________________
________________
""")
ic('xp', """
_____######_____
___##oooooo##___
__#oo######oo#__
_#oo##oooo##oo#_
_#o##oooooo##o#_
#oo#oo####oo#oo#
#o##o##oo##o##o#
#o##o#oooo#o##o#
#oo#oo####oo#oo#
_#o##oooooo##o#_
_#oo##oooo##oo#_
__#oo######oo#__
___##oooooo##___
_____######_____
________________
________________
""")
ic('compass', """
_____######_____
___##oooooo##___
__#oo##oo##oo#__
_#oo#___#__#oo#_
_#o#____##___#o#
#oo#___####___#o
#o#___######___#
#o#__oo####oo_#o
#o#___######___#
#oo#___####___#o
_#o#____##___#o#
_#oo#___#__#oo#_
__#oo##oo##oo#__
___##oooooo##___
_____######_____
________________
""")
ic('waypoint', """
_____######_____
___##oooooo##___
__#oooooooooo#__
_#ooo######ooo#_
_#oo##____##oo#_
_#oo#______#oo#_
_#oo##____##oo#_
_#ooo######ooo#_
__#oooooooooo#__
___#oooooooo#___
____#oooooo#____
_____#oooo#_____
______#oo#______
_______##_______
________________
________________
""")
ic('note', """
_######_________
_#oooo##________
_#o##oo##_______
_#oooooo#####___
_#o####oooooo#__
_#oooooooooooo#_
_#o######oooo#__
_#oooooooooooo#_
_#o####oooooo#__
_#oooooooooooo#_
_#o######oooo#__
_#oooooooooooo#_
_##############_
_____.....#____#
________________
________________
""")
ic('check_off', """
________________
_##############_
_#oooooooooooo#_
_#o##########o#_
_#o#........#o#_
_#o#........#o#_
_#o#........#o#_
_#o#........#o#_
_#o#........#o#_
_#o#........#o#_
_#o##########o#_
_#oooooooooooo#_
_##############_
________________
________________
________________
""")
ic('folder', """
________________
_#####__________
_#oooo#_________
_#oooo##########
_#oooooooooooooo
_#o############o
_#o#oooooooooo#o
_#o#oooooooooo#o
_#o#oooooooooo#o
_#o#oooooooooo#o
_#o#oooooooooo#o
_#oooooooooooooo
_##############_
________________
________________
________________
""")
ic('cover', """
_##############_
_#oooooooooooo#_
_#o##########o#_
_#o#oo#oo#oo#o#_
_#o#o##oo##o#o#_
_#o#oo#oo#oo#o#_
_#o#o######o#o#_
_#o#oooooooo#o#_
_#o#o#o##o#o#o#_
_#o#oo####oo#o#_
_#o#oooooooo#o#_
_#o##########o#_
_#oooooooooooo#_
_##############_
________________
________________
""")
ic('lever_on', """
________________
___________##___
__________#oo#__
_________#oo#___
________#oo#____
_______#oo#_____
______#oo#______
_####_#oo#______
_#oo######oo###_
_#oooooooooooo#_
_#o##########o#_
_#oooooooooooo#_
_##############_
________________
________________
________________
""")
ic('lever_off', """
________________
________________
________________
_##############_
_#oooooooooooo#_
_#o##########o#_
_#oooooooooooo#_
_#oo######oo###_
_####_#oo#______
______#oo#______
_______#oo#_____
________#oo#____
_________#oo#___
__________#oo#__
___________##___
________________
""")
ic('enchant', """
_____##_________
_____##___##____
____####__##____
_####oo####oo###
__##oooooooo##__
___#oo####oo#___
__#ooo#__#ooo#__
_#oooo#__#oooo#_
__#ooo#__#ooo#__
___#oo####oo#___
__##oooooooo##__
_####oo####oo###
____####__##____
_____##___##____
_____##_________
________________
""")

ic('warning', """
_______##_______
______#oo#______
______#oo#______
_____#oooo#_____
_____#o##o#_____
____#oo##oo#____
____#oo##oo#____
___#ooo##ooo#___
___#oooooooo#___
__#oooo##oooo#__
__#oooo##oooo#__
_#oooooooooooo#_
_#oooooooooooo#_
_##############_
________________
________________
""")

def grid(name):
    return [list(r) for r in I[name]]
def put(g, pts, ch):
    for x, y in pts: g[y][x] = ch
def done(name, g): I[name] = [''.join(r) for r in g]

g = grid('check_off')
put(g, [(5,6),(5,7),(6,7),(6,8),(7,8),(7,9),(8,8),(8,7),(9,7),(9,6),(10,6),(10,5),(11,5),(6,6),(11,4)], '#')
done('check_on', g)

g = [['_'] * 16 for _ in range(16)]
def rect(x, y, w, h, ch):
    for yy in range(y, y + h):
        for xx in range(x, x + w): g[yy][xx] = ch
rect(1, 4, 14, 8, '#'); rect(2, 5, 12, 6, 'o')
rect(0, 8, 3, 5, '#'); rect(1, 9, 1, 3, 'o'); rect(13, 8, 3, 5, '#'); rect(14, 9, 1, 3, 'o')
rect(3, 12, 3, 2, '#'); rect(10, 12, 3, 2, '#')
put(g, [(4,6),(4,7),(4,8),(4,9),(3,7),(5,7),(3,8),(5,8)], '#')
put(g, [(4,5),(4,10)], 'o')
rect(10, 6, 2, 2, '#'); rect(12, 8, 2, 2, '#')
rect(7, 6, 2, 1, '.')
done('games', g)

ic('bunker', """
________________
_____######_____
___##oooooo##___
__#oooooooooo#__
_#oooo####oooo#_
_#ooo#....#ooo#_
#oooo#.oo.#oooo#
#oooo#.oo.#oooo#
#oooo#....#oooo#
#oooo#.oo.#oooo#
#oooo#.oo.#oooo#
#oooo######oooo#
################
................
________________
________________
""")

names = ['stat', 'items', 'map', 'data', 'radio', 'guide', 'settings', 'search', 'star', 'bookmark', 'arrow_l', 'arrow_r', 'arrow_u', 'arrow_d', 'close', 'play', 'pause', 'next', 'prev', 'volume', 'lock', 'warning', 'led', 'heart', 'hunger', 'xp', 'compass', 'waypoint', 'note', 'check_off', 'check_on', 'folder', 'cover', 'lever_on', 'lever_off', 'games', 'enchant', 'bunker']
assert set(names)==set(I.keys()), set(I)^set(names)
COLS = 8
rows = (len(names) + COLS - 1) // COLS
img = Image.new('RGBA', (COLS * 16, rows * 16), (0, 0, 0, 0))
px = img.load()
for n, name in enumerate(names):
    art = I[name]
    assert len(art) == 16, (name, len(art))
    for y, row in enumerate(art):
        assert len(row) == 16, (name, y, len(row), row)
        for x, ch in enumerate(row):
            if ch in LV:
                px[(n % COLS) * 16 + x, (n // COLS) * 16 + y] = (255, 255, 255, LV[ch] if False else 255)
                v = LV[ch]
                px[(n % COLS) * 16 + x, (n // COLS) * 16 + y] = (v, v, v, 255)
os.makedirs(RES, exist_ok=True)
img.save(os.path.join(RES, 'icons16.png'))
json.dump({"cell": 16, "columns": COLS, "width": COLS * 16, "height": rows * 16, "icons": names},
          open(os.path.join(RES, 'icons16.json'), 'w'), indent=1)
print(len(names), 'icons', COLS * 16, 'x', rows * 16)
