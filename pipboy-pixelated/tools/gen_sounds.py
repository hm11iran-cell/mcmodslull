#!/usr/bin/env python3
"""Synthesizes the complete original sound set (CC0). Nothing is sampled from any game or film.
Single source of truth: the CATALOG below drives
  - the .ogg files          src/main/resources/assets/pipboy_pixelated/sounds/fx/<name>[_<theme>]_<n>.ogg
  - sounds.json             (one event per variant so Java can avoid repeating a variant; per-event subtitle keys)
  - lang subtitles          merged into lang/en_us.json
  - the Java enum           src/main/java/dev/pipboy/pixelated/audio/Snd.java
Mono 44.1 kHz Vorbis (q4), 3 ms fades on every sample, RMS-leveled. Needs numpy + ffmpeg (libvorbis).
Run: python3 tools/gen_sounds.py"""
import os, json, subprocess, wave, tempfile, shutil
import numpy as np

SR = 44100
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
RES = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'pipboy_pixelated')
OUT = os.path.join(RES, 'sounds', 'fx')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'dev', 'pipboy', 'pixelated', 'audio', 'Snd.java')
THEMES = ['retro', 'amber', 'blue', 'minimal', 'soft', 'crisp']

# ----------------------------------------------------------------------------- DSP helpers
def t(sec): return np.arange(int(SR * sec)) / SR
def env(sec, attack=0.0005, decay=0.02):
    x = t(sec); return np.minimum(1, x / max(attack, 1e-5)) * np.exp(-x / decay)
def noise(sec, lo, hi, rng):
    n = rng.standard_normal(int(SR * sec)); f = np.fft.rfft(n); fr = np.fft.rfftfreq(len(n), 1 / SR)
    f[(fr < lo) | (fr > hi)] = 0; return np.fft.irfft(f, len(n))
def square(freq, sec, duty=0.5):
    return np.where((t(sec) * freq) % 1.0 < duty, 1.0, -1.0)
def sine(freq, sec): return np.sin(2 * np.pi * freq * t(sec))
def sweep(f0, f1, sec):
    x = t(sec); ph = 2 * np.pi * (f0 * x + (f1 - f0) * x * x / (2 * sec)); return np.sin(ph)
def pad(a, sec):
    out = np.zeros(int(SR * sec)); out[:min(len(a), len(out))] = a[:len(out)]; return out
def add(*xs):
    n = max(len(x) for x in xs); out = np.zeros(n)
    for x in xs: out[:len(x)] += x
    return out
def mix(parts, total):
    out = np.zeros(int(SR * total))
    for off, a in parts:
        s = int(SR * off)
        if s < len(out): e = min(len(out), s + len(a)); out[s:e] += a[:e - s]
    return out
def finish(a, rms_db=-21.0, peak=0.89):
    """3 ms fades, level to an RMS target (about -18 LUFS-ish for short sounds), never clip."""
    n = int(SR * 0.003)
    a = a.copy()
    if len(a) > 2 * n:
        a[:n] *= np.linspace(0, 1, n); a[-n:] *= np.linspace(1, 0, n)
    r = np.sqrt(np.mean(a ** 2)) + 1e-9
    a = a * (10 ** (rms_db / 20) / r)
    m = np.max(np.abs(a));
    if m > peak: a = a * (peak / m)
    return a
def seamless(a):
    """Crossfade the tail into the head so a loop has no click."""
    n = int(SR * 0.05); out = a[:-n].copy()
    out[:n] = out[:n] * np.linspace(0, 1, n) + a[-n:] * np.linspace(1, 0, n)
    return out

# ----------------------------------------------------------------------------- building blocks
def tick(rng, lo, hi, dec, body, bodyf):
    e = env(0.04, 0.0003, dec); tk = noise(0.04, lo, hi, rng) * e
    th = sine(bodyf, 0.06) * env(0.06, 0.0005, 0.012) * body
    return pad(tk, 0.07) + pad(th, 0.07)

def themed_click(theme, v, rng, scale=1.0, short=False):
    j = 1 + (v - 1) * 0.07 if v else 1
    if theme == 'retro':   a = tick(rng, 2500 * j, 9000, 0.004, 0.7, 170 / j)
    elif theme == 'amber':
        a = tick(rng, 1200 * j, 4500, 0.008, 0.5, 120 / j); a = a + 0.4 * np.roll(a, int(SR * 0.018))
    elif theme == 'blue':  a = pad(sine(1800 * j, 0.03) * env(0.03, 0.0005, 0.012), 0.05)
    elif theme == 'soft':
        # relaxing: rounded, warm, no noise; a gentle sine pluck with a slow-ish attack and a low felt thump
        a = pad(sine(620 * j, 0.09) * env(0.09, 0.004, 0.035) + 0.5 * sine(310 * j, 0.09) * env(0.09, 0.004, 0.05), 0.11) * 0.8
    elif theme == 'crisp':
        # satisfying: bright snap, a tiny noise burst and a short body thock 4 ms later
        snap = pad(noise(0.03, 5500, 12000, rng) * env(0.03, 0.0002, 0.0016), 0.06)
        thock = pad(sine(240 / j, 0.05) * env(0.05, 0.0004, 0.012), 0.06) * 0.8
        a = snap + np.roll(thock, int(SR * 0.004))
    else:                  a = tick(rng, 4000 * j, 8000, 0.002, 0.1, 300) * 0.45
    if short: a = a[:int(SR * 0.03)]
    return a * scale

def themed_lever(theme, up, rng):
    if theme == 'retro':
        clunk = sine(95 if up else 80, 0.12) * env(0.12, 0.001, 0.03) + noise(0.12, 200, 900, rng) * env(0.12, 0.0005, 0.01) * 0.6
        latch = pad(noise(0.03, 3000, 11000, rng) * env(0.03, 0.0002, 0.003), 0.18)
        return mix([(0, clunk), (0.06, latch * 0.9)], 0.18)
    if theme == 'amber':
        return mix([(0, sine(110 if up else 90, 0.1) * env(0.1, 0.001, 0.04)), (0.05, themed_click('amber', 1, rng))], 0.16)
    if theme == 'blue':
        f = (1200, 1800) if up else (1800, 1200)
        return mix([(0, square(f[0], 0.04, 0.5) * env(0.04, 0.001, 0.03)), (0.045, square(f[1], 0.05, 0.5) * env(0.05, 0.001, 0.035))], 0.11) * 0.6
    if theme == 'soft':
        f = (440, 587) if up else (587, 440)
        return mix([(0, pad(sine(f[0], 0.12) * env(0.12, 0.006, 0.05), 0.14) * 0.7), (0.06, pad(sine(f[1], 0.14) * env(0.14, 0.006, 0.06), 0.16) * 0.7)], 0.22)
    if theme == 'crisp':
        return mix([(0, themed_click('crisp', 1, rng) * 1.1), (0.045 if up else 0.04, themed_click('crisp', 3, rng))], 0.12)
    return mix([(0, themed_click('minimal', 1, rng)), (0.05 if up else 0.04, themed_click('minimal', 2, rng))], 0.1)

def themed_confirm(theme, rng):
    if theme == 'retro': return mix([(0, themed_click('retro', 1, rng)), (0.07, themed_click('retro', 2, rng) * 1.1)], 0.16)
    if theme == 'amber': return pad((sine(1320, 0.25) + 0.4 * sine(2640, 0.25)) * env(0.25, 0.001, 0.09), 0.25) * 0.5
    if theme == 'blue':  return mix([(0, square(880, 0.05, 0.25) * env(0.05, 0.001, 0.04)), (0.06, square(1320, 0.08, 0.25) * env(0.08, 0.001, 0.05))], 0.16) * 0.5
    if theme == 'soft':  return mix([(0, pad(sine(523, 0.2) * env(0.2, 0.006, 0.08), 0.22) * 0.6), (0.07, pad(sine(784, 0.22) * env(0.22, 0.006, 0.09), 0.24) * 0.6)], 0.3)
    if theme == 'crisp': return mix([(0, themed_click('crisp', 1, rng)), (0.06, themed_click('crisp', 2, rng) * 1.15)], 0.14)
    return themed_click('minimal', 1, rng) * 0.8

def themed_hover(theme, v, rng):
    # very quiet and short; 'soft' is the relaxing one (a faint rounded blip), the others are tiny ticks in their own style
    j = 1 + (v - 1) * 0.05
    if theme == 'soft':   return pad(sine(880 * j, 0.07) * env(0.07, 0.012, 0.04), 0.08)
    if theme == 'crisp':  return pad(noise(0.02, 6500, 12000, rng) * env(0.02, 0.0002, 0.0012), 0.03) * 0.8
    if theme == 'retro':  return pad(noise(0.02, 3500, 9000, rng) * env(0.02, 0.0003, 0.002), 0.03) * 0.7
    if theme == 'amber':  return pad(noise(0.03, 1500, 4500, rng) * env(0.03, 0.0004, 0.005), 0.04) * 0.7
    if theme == 'blue':   return pad(sine(2400 * j, 0.025) * env(0.025, 0.002, 0.012), 0.03) * 0.6
    return pad(noise(0.02, 5000, 9000, rng) * env(0.02, 0.0003, 0.0015), 0.03) * 0.5

def themed_tab(theme, v, rng):
    out = np.zeros(int(SR * 0.13))
    for i, off in enumerate([0, 0.035, 0.07]):
        c = themed_click(theme, v + i, rng, 1.0 - 0.15 * i)[:int(SR * 0.045)]; s = int(SR * off); out[s:s + len(c)] += c
    return out

# ----------------------------------------------------------------------------- non-themed sounds
def device_raise(v, rng):
    w = noise(0.28, 300, 2200, rng) * np.sin(np.linspace(0, np.pi, int(SR * 0.28))) * 0.5
    servo = sweep(180, 420, 0.28) * 0.25 * np.sin(np.linspace(0, np.pi, int(SR * 0.28)))
    return mix([(0, w + servo), (0.27, themed_click('retro', 1, rng))], 0.36)
def device_lower(v, rng):
    w = noise(0.28, 300, 2200, rng) * np.sin(np.linspace(0, np.pi, int(SR * 0.28))) * 0.5
    servo = sweep(420, 180, 0.28) * 0.25 * np.sin(np.linspace(0, np.pi, int(SR * 0.28)))
    return mix([(0, w + servo), (0.27, themed_click('retro', 2, rng))], 0.36)
def boot(v, rng):  # 1.2 s: power-on thump, rising blips, soft chime
    thump = add(sine(55, 0.3) * env(0.3, 0.004, 0.08), noise(0.12, 100, 700, rng) * env(0.12, 0.001, 0.03) * 0.5)
    beeps = [(0.30 + i * 0.12, square(f, 0.09, 0.25) * env(0.09, 0.002, 0.06) * 0.5) for i, f in enumerate([392, 494, 587, 784])]
    chime = (sine(1047, 0.5) + 0.4 * sine(1568, 0.5)) * env(0.5, 0.002, 0.18) * 0.5
    return mix([(0, thump * 1.2)] + beeps + [(0.78, chime)], 1.2)
def shutdown(v, rng):
    d = np.concatenate([square(f, 0.06, 0.25) * env(0.06, 0.002, 0.04) for f in (784, 587, 392, 262)]) * 0.5
    pop = pad(noise(0.04, 80, 900, rng) * env(0.04, 0.0003, 0.01), 0.06)
    return mix([(0, d), (0.24, pop)], 0.32)
def scroll_tick(v, rng):  return themed_click('retro', v, rng, 0.45, short=True)
def select_tick(v, rng):  return themed_click('retro', v, rng, 0.6, short=True)
def button_release(v, rng): return themed_click('retro', v + 1, rng, 0.55, short=True)
def slider_tick(v, rng):  return pad(square(1500 + 60 * v, 0.018, 0.5) * env(0.018, 0.0005, 0.008), 0.03) * 0.5
def text_type(v, rng):    return tick(rng, 2000 + 250 * v, 7000, 0.003, 0.4, 210 + 20 * v) * 0.7
def text_delete(v, rng):  return tick(rng, 1500, 5000, 0.004, 0.5, 150) * 0.7
def cancel(v, rng):       return mix([(0, themed_click('retro', 2, rng)), (0.07, themed_click('retro', 1, rng) * 0.7)], 0.16)
def error_buzz(v, rng):
    return np.concatenate([square(200, 0.09) * env(0.09, 0.001, 0.08), square(150, 0.12) * env(0.12, 0.001, 0.1)]) * 0.55
def toast_pop(v, rng):    return pad(sweep(500, 900, 0.07) * env(0.07, 0.001, 0.04), 0.09) * 0.6
def popup_open(v, rng):   return pad(sweep(300, 700, 0.09) * env(0.09, 0.002, 0.05) + noise(0.09, 1500, 6000, rng) * env(0.09, 0.002, 0.02) * 0.2, 0.11)
def popup_close(v, rng):  return pad(sweep(700, 300, 0.09) * env(0.09, 0.002, 0.05) + noise(0.09, 1500, 6000, rng) * env(0.09, 0.002, 0.02) * 0.2, 0.11)
def search_open(v, rng):  return mix([(0, themed_click('retro', 1, rng)), (0.04, pad(sweep(600, 1200, 0.08) * env(0.08, 0.001, 0.05), 0.1) * 0.5)], 0.14)
def search_result_move(v, rng): return themed_click('retro', 3, rng, 0.35, short=True)
def search_select(v, rng): return mix([(0, themed_click('retro', 1, rng)), (0.05, pad(square(1320, 0.05, 0.25) * env(0.05, 0.001, 0.03), 0.06) * 0.4)], 0.12)
def color_pick_tick(v, rng): return pad(square(600, 0.02) * env(0.02, 0.0005, 0.01), 0.03) * 0.5   # pitch is set per hue in Java
def copy_success(v, rng): return mix([(0, pad(square(988, 0.05, 0.25) * env(0.05, 0.001, 0.03), 0.06) * 0.5), (0.06, pad(square(1319, 0.07, 0.25) * env(0.07, 0.001, 0.045), 0.08) * 0.5)], 0.15)
def station_change(v, rng):
    sw = sweep(400, 2400, 0.3) * 0.25 * np.sin(np.linspace(0, np.pi, int(SR * 0.3)))
    st = noise(0.3, 800, 9000, rng) * np.sin(np.linspace(0, np.pi, int(SR * 0.3))) * 0.6
    return sw + st
def track_change(v, rng): return themed_click('retro', 2, rng, 0.8)
def radio_play(v, rng):   return mix([(0, themed_click('retro', 1, rng)), (0.03, sine(120, 0.05) * env(0.05, 0.001, 0.02) * 0.4)], 0.1)
def radio_pause(v, rng):  return mix([(0, sine(110, 0.05) * env(0.05, 0.001, 0.02) * 0.4), (0.02, themed_click('retro', 3, rng))], 0.1)
def volume_tick(v, rng):  return pad(sine(900, 0.02) * env(0.02, 0.0005, 0.009), 0.03) * 0.5
def seek_tick(v, rng):    return themed_click('retro', 2, rng, 0.4, short=True)
def led_yellow(v, rng):   return mix([(0, pad(square(880, 0.07, 0.25) * env(0.07, 0.001, 0.05), 0.08) * 0.5), (0.1, pad(square(880, 0.07, 0.25) * env(0.07, 0.001, 0.05), 0.08) * 0.5)], 0.2)
def led_red(v, rng):
    a = square(660, 0.12, 0.5) * env(0.12, 0.002, 0.09); b = square(990, 0.12, 0.5) * env(0.12, 0.002, 0.09)
    return mix([(0, a * 0.55), (0.14, b * 0.55), (0.32, a * 0.55), (0.46, b * 0.55)], 0.6)
def led_green_restore(v, rng): return pad(sine(392, 0.3) * env(0.3, 0.004, 0.12) + 0.3 * sine(784, 0.3) * env(0.3, 0.004, 0.08), 0.32) * 0.5
def glitch_burst(v, rng):
    d = 0.12 + 0.07 * v; n = noise(d, 500, 12000, rng)
    gate = (np.floor(t(d) * (40 + 25 * v)) % 2).astype(float)
    return n * gate * np.exp(-t(d) / (d * 0.7)) * 0.8
def code_stream_loop(v, rng):
    out = np.zeros(int(SR * 2.0))
    for _ in range(26):
        s = int(rng.uniform(0, 1.95) * SR); f = rng.choice([900, 1200, 1500, 1800, 2200])
        c = pad(square(f, 0.015) * env(0.015, 0.0005, 0.007), 0.02) * 0.25; e = min(len(out), s + len(c)); out[s:e] += c[:e - s]
    return seamless(out)
def system_compromised_alarm(v, rng):
    x = t(1.2); lfo = 0.5 + 0.5 * np.sin(2 * np.pi * 2.0 * x - np.pi / 2)
    return (sine(110, 1.2) + 0.5 * sine(165, 1.2)) * lfo * 0.6
def reboot_button_press(v, rng): return mix([(0, sine(90, 0.1) * env(0.1, 0.001, 0.03)), (0.01, noise(0.05, 400, 3000, rng) * env(0.05, 0.0005, 0.01) * 0.6)], 0.14)
def reboot_smack(v, rng):
    th = add(sine(70, 0.25) * env(0.25, 0.001, 0.06), noise(0.08, 300, 2500, rng) * env(0.08, 0.0003, 0.015))
    rat = [(0.05 + 0.03 * i, pad(noise(0.03, 2000, 9000, rng) * env(0.03, 0.0003, 0.006), 0.04) * (0.5 - 0.08 * i)) for i in range(5)]
    return mix([(0, th * 1.2)] + rat, 0.3)
def reboot_success(v, rng): return mix([(0.0, sine(60, 0.2) * env(0.2, 0.004, 0.06)), (0.15, pad(np.concatenate([square(f, 0.08, 0.25) * env(0.08, 0.002, 0.05) for f in (392, 523, 659)]) * 0.5, 0.3))], 0.5)
# games (shared set)
def game_jump(v, rng):  return pad(sweep(260, 620, 0.12) * env(0.12, 0.002, 0.08), 0.13) * 0.5
def game_land(v, rng):  return pad(add(sine(110, 0.08) * env(0.08, 0.001, 0.025), noise(0.05, 300, 2000, rng) * env(0.05, 0.0005, 0.01) * 0.4), 0.09)
def game_pickup(v, rng): return pad(square(988, 0.07, 0.5) * env(0.07, 0.001, 0.04), 0.08) * 0.5
def game_hit(v, rng):   return pad(add(noise(0.12, 200, 3000, rng) * env(0.12, 0.0005, 0.03), sine(140, 0.1) * env(0.1, 0.001, 0.03) * 0.5), 0.13)
def game_break(v, rng): return pad(noise(0.18, 600, 8000, rng) * env(0.18, 0.0005, 0.04), 0.2) * 0.8
def game_powerup(v, rng): return np.concatenate([square(f, 0.06, 0.25) * env(0.06, 0.001, 0.04) for f in (392, 494, 587, 784)]) * 0.5
def game_level_complete(v, rng):
    return np.concatenate([square(f, 0.07, 0.25) * env(0.07, 0.001, 0.05) for f in (523, 659, 784)] + [square(1047, 0.2, 0.25) * env(0.2, 0.001, 0.1)]) * 0.5
def game_over(v, rng): return np.concatenate([square(f, 0.12, 0.5) * env(0.12, 0.002, 0.09) for f in (440, 349, 262, 175)]) * 0.5
def game_menu_move(v, rng): return pad(square(660, 0.03, 0.5) * env(0.03, 0.001, 0.015), 0.04) * 0.45
def game_menu_select(v, rng):
    return mix([(0, pad(square(660, 0.05, 0.5) * env(0.05, 0.001, 0.03), 0.06) * 0.5), (0.05, pad(square(990, 0.06, 0.5) * env(0.06, 0.001, 0.035), 0.07) * 0.5)], 0.12)
def crt_hum_loop(v, rng):
    x = t(2.0); h = sine(50, 2.0) * 0.6 + sine(100, 2.0) * 0.25 + sine(15734, 2.0) * 0.015
    return h   # integer cycles of 50 Hz in 2 s => naturally seamless

# ----------------------------------------------------------------------------- catalog
# (key, category, priority 0 low/1 normal/2 critical, variants, themed, loop, subtitle or None, fn, level_db)
UI, RADIO, ALERTS, GAMES, AMB = 'UI', 'RADIO', 'ALERTS', 'GAMES', 'AMBIENCE'
CATALOG = [
    ('device_raise', UI, 1, 1, False, False, 'Pip-Boy servo whirs', device_raise, -21),
    ('device_lower', UI, 1, 1, False, False, 'Pip-Boy servo whirs', device_lower, -21),
    ('boot', UI, 2, 1, False, False, 'Pip-Boy boots', boot, -21),
    ('shutdown', UI, 1, 1, False, False, 'Pip-Boy powers down', shutdown, -22),
    ('tab_switch', UI, 1, 3, True, False, 'Pip-Boy dial clicks', None, -22),
    ('select_tick', UI, 0, 3, True, False, None, None, -26),
    ('scroll_tick', UI, 0, 4, False, False, None, scroll_tick, -28),
    ('button_press', UI, 1, 3, True, False, 'Pip-Boy clicks', None, -22),
    ('button_hover', UI, 0, 3, True, False, None, None, -33),
    ('button_release', UI, 0, 3, False, False, None, button_release, -27),
    ('toggle_on', UI, 1, 1, True, False, 'Pip-Boy switch flips', None, -21),
    ('toggle_off', UI, 1, 1, True, False, 'Pip-Boy switch flips', None, -21),
    ('slider_tick', UI, 0, 3, False, False, None, slider_tick, -27),
    ('text_type', UI, 0, 4, False, False, None, text_type, -27),
    ('text_delete', UI, 0, 2, False, False, None, text_delete, -27),
    ('confirm', UI, 1, 1, True, False, 'Pip-Boy confirms', None, -22),
    ('cancel', UI, 1, 1, False, False, 'Pip-Boy cancels', cancel, -23),
    ('error_buzz', UI, 2, 1, False, False, 'Pip-Boy buzzes', error_buzz, -22),
    ('toast_pop', UI, 1, 1, False, False, 'Pip-Boy notifies', toast_pop, -25),
    ('popup_open', UI, 1, 1, False, False, None, popup_open, -25),
    ('popup_close', UI, 1, 1, False, False, None, popup_close, -25),
    ('search_open', UI, 1, 1, False, False, 'Pip-Boy search opens', search_open, -24),
    ('search_result_move', UI, 0, 1, False, False, None, search_result_move, -29),
    ('search_select', UI, 1, 1, False, False, None, search_select, -24),
    ('color_pick_tick', UI, 0, 1, False, False, None, color_pick_tick, -28),
    ('copy_success', UI, 1, 1, False, False, 'Pip-Boy copies', copy_success, -24),
    ('station_change', RADIO, 1, 1, False, False, 'Pip-Boy tunes', station_change, -24),
    ('track_change', RADIO, 1, 1, False, False, None, track_change, -25),
    ('radio_play', RADIO, 1, 1, False, False, 'Pip-Boy plays', radio_play, -24),
    ('radio_pause', RADIO, 1, 1, False, False, 'Pip-Boy pauses', radio_pause, -24),
    ('volume_tick', RADIO, 0, 1, False, False, None, volume_tick, -28),
    ('seek_tick', RADIO, 0, 1, False, False, None, seek_tick, -28),
    ('led_yellow', ALERTS, 1, 1, False, False, 'Pip-Boy caution', led_yellow, -22),
    ('led_red', ALERTS, 2, 1, False, False, 'Pip-Boy alert', led_red, -21),
    ('led_green_restore', ALERTS, 1, 1, False, False, 'Pip-Boy all clear', led_green_restore, -24),
    ('glitch_burst', ALERTS, 1, 3, False, False, 'Pip-Boy glitches', glitch_burst, -24),
    ('code_stream_loop', ALERTS, 1, 1, False, True, None, code_stream_loop, -30),
    ('system_compromised_alarm', ALERTS, 2, 1, False, False, 'Pip-Boy alarm', system_compromised_alarm, -22),
    ('reboot_button_press', ALERTS, 2, 1, False, False, 'Pip-Boy button thuds', reboot_button_press, -22),
    ('reboot_smack', ALERTS, 2, 1, False, False, 'Pip-Boy is smacked', reboot_smack, -20),
    ('reboot_success', ALERTS, 2, 1, False, False, 'Pip-Boy reboots', reboot_success, -22),
    ('game_jump', GAMES, 1, 1, False, False, None, game_jump, -24),
    ('game_land', GAMES, 0, 1, False, False, None, game_land, -26),
    ('game_pickup', GAMES, 1, 1, False, False, None, game_pickup, -24),
    ('game_hit', GAMES, 1, 1, False, False, None, game_hit, -22),
    ('game_break', GAMES, 1, 1, False, False, None, game_break, -23),
    ('game_powerup', GAMES, 1, 1, False, False, None, game_powerup, -23),
    ('game_level_complete', GAMES, 1, 1, False, False, None, game_level_complete, -22),
    ('game_over', GAMES, 1, 1, False, False, None, game_over, -22),
    ('game_menu_move', GAMES, 0, 1, False, False, None, game_menu_move, -27),
    ('game_menu_select', GAMES, 1, 1, False, False, None, game_menu_select, -24),
    ('crt_hum_loop', AMB, 0, 1, False, True, None, crt_hum_loop, -32),
]

def themed_fn(key, theme, v, rng):
    if key == 'tab_switch': return themed_tab(theme, v, rng)
    if key == 'select_tick': return themed_click(theme, v, rng, 0.6, short=True)
    if key == 'button_press': return themed_click(theme, v, rng)
    if key == 'toggle_on': return themed_lever(theme, True, rng)
    if key == 'toggle_off': return themed_lever(theme, False, rng)
    if key == 'confirm': return themed_confirm(theme, rng)
    if key == 'button_hover': return themed_hover(theme, v, rng)
    raise KeyError(key)

def write_ogg(a, dst):
    pcm = (np.clip(a, -1, 1) * 32767).astype('<i2')
    with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as tmp: wav = tmp.name
    with wave.open(wav, 'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '4', '-ac', '1', dst], check=True)
    os.remove(wav)

def main():
    shutil.rmtree(OUT, ignore_errors=True); os.makedirs(OUT)
    legacy = os.path.join(RES, 'sounds', 'ui'); shutil.rmtree(legacy, ignore_errors=True)
    sj, subs, total = {}, {}, 0
    for key, cat, prio, nvar, themed, loop, sub, fn, db in CATALOG:
        themes = THEMES if themed else [None]
        for th in themes:
            for v in range(1, nvar + 1):
                rng = np.random.default_rng(sum(map(ord, key)) * 131 + (THEMES.index(th) + 1 if th else 0) * 17 + v)
                a = themed_fn(key, th, v, rng) if themed else fn(v, rng)
                a = finish(a, db) if not loop else a * (10 ** (db / 20) / (np.sqrt(np.mean(a ** 2)) + 1e-9))
                stem = f"{key}{'_' + th if th else ''}_{v}"
                dst = os.path.join(OUT, stem + '.ogg'); write_ogg(a, dst); total += os.path.getsize(dst)
                ev = f"{key}{'.' + th if th else ''}.{v}"
                e = {"sounds": [{"name": f"pipboy_pixelated:fx/{stem}", "stream": False}]}
                if sub: e["subtitle"] = f"subtitles.pipboy_pixelated.{key}"; subs[f"subtitles.pipboy_pixelated.{key}"] = sub
                sj[ev] = e
    # silent placeholder that makes the engine take the streaming path for the radio (audio is supplied by RadioStream)
    write_ogg(np.zeros(int(SR * 0.2)), os.path.join(OUT, 'radio_stream.ogg'))
    sj['radio.stream'] = {"sounds": [{"name": "pipboy_pixelated:fx/radio_stream", "stream": True}]}
    json.dump(sj, open(os.path.join(RES, 'sounds.json'), 'w'), indent=2)
    lp = os.path.join(RES, 'lang', 'en_us.json'); lang = json.load(open(lp)); lang.update(subs)
    json.dump(lang, open(lp, 'w'), indent=2, ensure_ascii=False)
    # Java enum
    lines = []
    for key, cat, prio, nvar, themed, loop, sub, fn, db in CATALOG:
        lines.append(f'    {key.upper()}("{key}", Cat.{cat}, {prio}, {nvar}, {str(themed).lower()}, {str(loop).lower()}, {str(sub is not None).lower()})')
    java = ('package dev.pipboy.pixelated.audio;\n\n/** GENERATED by tools/gen_sounds.py - do not edit by hand. One entry per sound event. */\n'
            'public enum Snd {\n' + ',\n'.join(lines) + ';\n\n'
            '    public enum Cat { UI, RADIO, ALERTS, GAMES, AMBIENCE }\n\n'
            '    public final String key;\n    public final Cat cat;\n    /** 0 low (dropped first), 1 normal, 2 critical (always plays). */\n    public final int priority;\n'
            '    public final int variants;\n    public final boolean themed, loop, subtitled;\n\n'
            '    Snd(String key, Cat cat, int priority, int variants, boolean themed, boolean loop, boolean subtitled) {\n'
            '        this.key = key; this.cat = cat; this.priority = priority; this.variants = variants;\n'
            '        this.themed = themed; this.loop = loop; this.subtitled = subtitled;\n    }\n}\n')
    os.makedirs(os.path.dirname(JAVA), exist_ok=True); open(JAVA, 'w').write(java)
    n = sum(len(f) for _, _, f in os.walk(OUT))
    print(f"{n} files, {total / 1024:.0f} KiB total (budget 2048 KiB), {len(sj)} events")

if __name__ == '__main__':
    main()
