#!/usr/bin/env python3
"""Measures the example sprite animations (GIFs drawn on a 7 px grid) and writes the per-frame motion reference used by
SkinMotionTest: duration, vertical lift of the feet, head offset (stretch), hand-flap state and shadow width.

usage: analyze_skin_examples.py out.json a.gif b.gif c.gif d.gif   (idle bounce, hand flap, hop, breathe - in any order)
"""
import json, sys
import numpy as np
from PIL import Image, ImageSequence

B, OX, OY = 7, 6, 6
STAND_TOP, GROUND = 8, 40            # head top row and feet row of the standing pose in the 44x44 native grid


def native(frame):
    a = np.array(frame.convert('RGBA'))
    h, w = (a.shape[0] - OY) // B, (a.shape[1] - OX) // B
    out = np.zeros((h, w, 4), np.uint8)
    for j in range(h):
        for i in range(w):
            out[j, i] = a[OY + B * j + B // 2, OX + B * i + B // 2]
    return out


def shadow_mask(fr):
    h, w, _ = fr.shape
    m = np.zeros((h, w), bool)
    for y in range(h):
        for x in range(w):
            r, g, b, a = map(int, fr[y, x])
            if a and y >= 39 and abs(r - g) < 12 and abs(g - b) < 12 and r < 140:
                m[y, x] = True
    return m


def analyze(path):
    im = Image.open(path)
    durs = [f.info.get('duration') for f in ImageSequence.Iterator(Image.open(path))]
    frames = [native(f) for f in ImageSequence.Iterator(Image.open(path))]
    rows = []
    for fr, d in zip(frames, durs):
        sh = shadow_mask(fr)
        body = (fr[:, :, 3] > 0) & ~sh
        ys, xs = np.where(body)
        top, bottom = int(ys.min()), int(ys.max())
        lift = GROUND - bottom
        stretch = (STAND_TOP - lift) - top            # >0 taller than standing, <0 squashed
        hand = int(body[:, 34:].sum())                # pixels right of the body: the pointing arm / hand
        sy, sx = np.where(sh)
        rows.append({'ms': d, 'lift': lift, 'stretch': stretch, 'hand': hand, 'shadowW': int(sx.max() - sx.min() + 1) if len(sx) else 0})
    return rows


def kind(rows):
    if any(r['hand'] for r in rows): return 'HAND_FLAP'
    if len(rows) == 16: return 'HOP'
    if len(rows) == 8: return 'BOUNCE'
    return 'BREATHE'


if __name__ == '__main__':
    out = sys.argv[1]
    ref = {}
    for p in sys.argv[2:]:
        rows = analyze(p)
        ref[kind(rows)] = rows
    json.dump(ref, open(out, 'w'), indent=1)
    print({k: len(v) for k, v in ref.items()})
