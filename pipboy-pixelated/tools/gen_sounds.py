#!/usr/bin/env python3
"""Synthesizes the original UI sounds (CC0). Mechanical switch clicks, relay clacks, 8-bit blips.
Nothing here is sampled or derived from any game audio. Needs numpy + ffmpeg (libvorbis)."""
import os, subprocess, wave, tempfile
import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'pipboy_pixelated', 'sounds', 'ui')
rng = np.random.default_rng(7)

def t(sec): return np.arange(int(SR*sec)) / SR
def env(n, attack=0.0005, decay=0.02):
    x = t(n); return np.minimum(1, x/max(attack,1e-5)) * np.exp(-x/decay)
def bandnoise(sec, lo, hi):
    n = rng.standard_normal(int(SR*sec)); f = np.fft.rfft(n); fr = np.fft.rfftfreq(len(n), 1/SR)
    f[(fr<lo)|(fr>hi)] = 0; return np.fft.irfft(f, len(n))
def square(freq, sec, duty=0.5):
    x = t(sec); return np.where((x*freq) % 1.0 < duty, 1.0, -1.0)
def pad(a, sec): 
    out = np.zeros(int(SR*sec)); out[:min(len(a),len(out))] = a[:len(out)]; return out
def norm(a, peak=0.8): return a / (np.max(np.abs(a))+1e-9) * peak

def click():      # tight mechanical switch: noise tick + short body thump
    e = env(0.03, 0.0003, 0.004); tick = bandnoise(0.03, 2500, 9000) * e
    th = np.sin(2*np.pi*170*t(0.05)) * env(0.05, 0.0005, 0.012)
    return norm(pad(tick*1.0, 0.06) + pad(th*0.7, 0.06))
def tab():        # dial ratchet: three quick ticks
    out = np.zeros(int(SR*0.12))
    for i,off in enumerate([0, 0.035, 0.07]):
        c = click()[:int(SR*0.04)] * (1.0 - 0.15*i); s = int(SR*off); out[s:s+len(c)] += c
    return norm(out, 0.7)
def lever():      # heavy toggle: low clunk, then a bright latch click
    clunk = np.sin(2*np.pi*95*t(0.12)) * env(0.12, 0.001, 0.03) + bandnoise(0.12, 200, 900) * env(0.12, 0.0005, 0.01)*0.6
    latch = pad(bandnoise(0.03, 3000, 11000) * env(0.03, 0.0002, 0.003), 0.18)
    out = pad(clunk, 0.18); s = int(SR*0.06); out[s:] += latch[:len(out)-s]*0.9
    return norm(out)
def boot():       # soft 8-bit jingle, quiet
    notes = [262, 330, 392, 523]; out = np.zeros(int(SR*0.62))
    for i,f in enumerate(notes):
        seg = square(f, 0.13, 0.25) * env(0.13, 0.002, 0.07) * 0.5; s = int(SR*i*0.13); out[s:s+len(seg)] += seg
    return norm(out, 0.45)
def blip():       # arcade point
    return norm(square(988, 0.07, 0.5) * env(0.07, 0.001, 0.04), 0.5)
def blip2():      # arcade level up
    a = square(660, 0.06) * env(0.06, 0.001, 0.05); b = square(990, 0.09) * env(0.09, 0.001, 0.06)
    return norm(np.concatenate([a, b]), 0.5)
def over():       # arcade game over: descending 8-bit
    out = np.concatenate([square(f, 0.12, 0.5) * env(0.12, 0.002, 0.09) for f in (440, 349, 262, 175)])
    return norm(out, 0.5)
def error():
    return norm(np.concatenate([square(200, 0.09)*env(0.09,0.001,0.08), square(150, 0.12)*env(0.12,0.001,0.1)]), 0.5)

SOUNDS = dict(click=click, tab=tab, lever=lever, boot=boot, blip=blip, blip2=blip2, over=over, error=error)
os.makedirs(OUT, exist_ok=True)
for name, fn in SOUNDS.items():
    a = fn(); pcm = (np.clip(a, -1, 1) * 32767).astype('<i2')
    with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as tmp: wav = tmp.name
    with wave.open(wav, 'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
    dst = os.path.join(OUT, name + '.ogg')
    subprocess.run(['ffmpeg','-y','-loglevel','error','-i',wav,'-c:a','libvorbis','-q:a','4','-ac','1',dst], check=True)
    os.remove(wav); print(name, os.path.getsize(dst), 'bytes')
