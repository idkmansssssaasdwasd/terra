"""
Synthesizes every custom sound as .ogg (mono, 22.05 kHz), plus sounds.json and lang/en_us.json.
Run:  python3 tools/gen_sounds.py      (needs numpy, scipy and ffmpeg with libvorbis)
To use your own recordings: drop an .ogg with the same name into assets/nightmarenight/sounds/ and skip this script.
"""
import json
import os
import subprocess
import tempfile

import numpy as np
import scipy.signal as sg
from scipy.io import wavfile

SR = 22050
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "nightmarenight")
SND = os.path.join(ROOT, "sounds")
LANG = os.path.join(ROOT, "lang")
os.makedirs(SND, exist_ok=True)
os.makedirs(LANG, exist_ok=True)

# creature id -> (display name, voice, pitch multiplier)
VOICES = {
    'teke_teke': ('Teke Teke', 'static', 1.0), 'kuchisake_onna': ('Kuchisake-onna', 'whisper', 1.0),
    'skinwalker': ('Skinwalker', 'howl', 1.3), 'jersey_devil': ('Jersey Devil', 'screech', 0.9),
    'doppelganger': ('Doppelgänger', 'static', 0.8), 'black_shuck': ('Black Shuck', 'howl', 0.8),
    'wendigo': ('Wendigo', 'roar', 0.9), 'slender_man': ('Slender Man', 'static', 0.6),
    'la_llorona': ('La Llorona', 'wail', 0.9), 'baba_yaga': ('Baba Yaga', 'growl', 1.6),
    'banshee': ('Banshee', 'wail', 1.4), 'krampus': ('Krampus', 'roar', 0.7),
    'headless_horseman': ('Headless Horseman', 'growl', 0.7), 'nuckelavee': ('Nuckelavee', 'roar', 0.6),
    'mothman': ('Mothman', 'screech', 1.1), 'shade': ('Shade', 'whisper', 1.4),
    'el_silbon': ('El Silbón', 'whistle', 1.0), 'kitsune': ('Kitsune of Inari', 'chime', 1.3),
    'domovoi': ('Domovoi', 'hum', 1.0), 'shisa': ('Shisa', 'roar', 0.5), 'garuda': ('Garuda', 'screech', 0.7),
    'valkyrie': ('Valkyrie', 'horn', 1.0), 'anubis': ('Anubis', 'howl', 0.6), 'qilin': ('Qilin', 'chime', 0.9),
}
KINDS = {'ambient': 1.1, 'hurt': 0.4, 'death': 1.3, 'cast': 0.8}


def t_axis(dur):
    return np.arange(int(SR * dur)) / SR


def contour(kind, n):
    x = np.linspace(0, 1, n)
    if kind == 'ambient':
        return 1 + 0.12 * np.sin(np.pi * x)
    if kind == 'hurt':
        return 1.4 * np.exp(-1.2 * x) + 0.0
    if kind == 'death':
        return 1.0 - 0.65 * x ** 0.8
    return 0.7 + 0.8 * x          # cast: rising


def envelope(kind, n):
    x = np.linspace(0, 1, n)
    if kind == 'ambient':
        return np.sin(np.pi * x) ** 0.7
    if kind == 'hurt':
        return np.minimum(1, x * 40) * np.exp(-5 * x)
    if kind == 'death':
        return np.minimum(1, x * 20) * (1 - x) ** 1.4
    return np.minimum(1, x * 6) * np.minimum(1, (1 - x) * 5)


def osc(freq):
    return np.sin(2 * np.pi * np.cumsum(freq) / SR)


def harmonic(freq, k, falloff=1.0):
    out = np.zeros_like(freq)
    for h in range(1, k + 1):
        out += osc(freq * h) / (h ** falloff)
    return out


def bp(x, f, q=4.0):
    f = min(f, SR / 2 - 100)
    b, a = sg.iirpeak(f / (SR / 2), q)
    return sg.lfilter(b, a, x)


def lp(x, f):
    b, a = sg.butter(3, min(f, SR / 2 - 100) / (SR / 2))
    return sg.lfilter(b, a, x)


def hp(x, f):
    b, a = sg.butter(3, f / (SR / 2), btype='high')
    return sg.lfilter(b, a, x)


def finish(x, gain=0.85):
    x = np.nan_to_num(x)
    peak = np.max(np.abs(x)) or 1.0
    x = x / peak * gain
    fade = int(SR * 0.006)
    x[:fade] *= np.linspace(0, 1, fade)
    x[-fade:] *= np.linspace(1, 0, fade)
    return x


def voice(kind_voice, kind, pitch, seed):
    rng = np.random.default_rng(seed)
    dur = KINDS[kind]
    n = int(SR * dur)
    c = contour(kind, n)
    t = t_axis(dur)
    vib = 1 + 0.02 * np.sin(2 * np.pi * 5.5 * t)
    if kind_voice == 'whistle':
        step = np.where(t > dur * 0.5, 1.26, 1.0) if kind == 'ambient' else 1.0
        x = osc(1100 * pitch * c * vib * step) + 0.15 * osc(2200 * pitch * c * vib * step)
    elif kind_voice == 'howl':
        f = 240 * pitch * (contour('ambient', n) * 1.2 if kind == 'ambient' else c)
        x = bp(harmonic(f * vib, 6), 700, 3) + 0.6 * bp(harmonic(f * vib, 6), 1200, 3) + 0.15 * rng.normal(0, 1, n)
    elif kind_voice == 'wail':
        f = 520 * pitch * c * (1 + 0.035 * np.sin(2 * np.pi * 6 * t))
        x = bp(harmonic(f, 4, 1.2), 950, 3) + 0.3 * osc(f)
    elif kind_voice == 'roar':
        f = 65 * pitch * c
        saw = harmonic(f, 22)
        x = np.tanh(2.5 * lp(saw * (1 + 0.6 * np.sin(2 * np.pi * 28 * t)), 1400) + 0.5 * lp(rng.normal(0, 1, n), 900))
    elif kind_voice == 'screech':
        f = 1800 * pitch * c
        x = osc(f + 400 * np.sin(2 * np.pi * 95 * t)) + 0.35 * hp(rng.normal(0, 1, n), 3000)
    elif kind_voice == 'whisper':
        syl = np.clip(np.sin(2 * np.pi * (6 + 2 * rng.random()) * t + rng.random() * 6) + 0.2, 0, 1)
        x = bp(rng.normal(0, 1, n), 3200 * pitch, 1.5) * syl + 0.4 * bp(rng.normal(0, 1, n), 5200, 2) * syl
    elif kind_voice == 'static':
        hold = rng.integers(2, 14, n // 2 + 1)
        samples = np.repeat(rng.normal(0, 1, len(hold)), hold)[:n]
        gate = (np.sin(2 * np.pi * (9 + 6 * rng.random()) * t) > -0.3).astype(float)
        x = samples * gate + 0.25 * osc(380 * pitch * c) * gate
    elif kind_voice == 'chime':
        x = np.zeros(n)
        base = 880 * pitch * (1.0 if kind != 'death' else 0.6)
        for i, ratio in enumerate([1, 2.76, 5.4, 8.93]):
            x += osc(np.full(n, base * ratio * (c[-1] if kind == 'cast' else 1))) * np.exp(-t * (3 + 2.5 * i)) / (i + 1)
    elif kind_voice == 'growl':
        f = 80 * pitch * c
        x = lp(harmonic(f, 14) * (1 + 0.9 * np.sin(2 * np.pi * 32 * t)), 900) + 0.4 * lp(rng.normal(0, 1, n), 700)
    elif kind_voice == 'hum':
        f = 150 * pitch * c * vib
        x = bp(harmonic(f, 3), 500, 2) + 0.4 * osc(f)
    else:  # horn
        f = 220 * pitch * c
        x = lp(harmonic(f, 12, 0.8), 2200)
    return finish(x * envelope(kind, n))


def bell(freq, dur, decay=2.5):
    t = t_axis(dur)
    out = np.zeros_like(t)
    for i, r in enumerate([1, 2.0, 2.76, 5.4, 8.9]):
        out += np.sin(2 * np.pi * freq * r * t) * np.exp(-t * (decay + 1.4 * i)) / (1 + i * 0.6)
    return out


def place(buf, sig, start):
    i = int(SR * start)
    end = min(len(buf), i + len(sig))
    buf[i:end] += sig[:end - i]


def event_sounds():
    rng = np.random.default_rng(7)
    out = {}
    # nightmare_start: two bell tolls over a low drone
    n = int(SR * 4.5)
    buf = np.zeros(n)
    place(buf, bell(110, 4.0, 1.2), 0.0)
    place(buf, bell(110, 2.8, 1.2) * 0.8, 1.7)
    t = t_axis(4.5)
    buf += 0.25 * lp(harmonic(np.full(n, 55.0), 10), 400) * np.minimum(1, t) * np.exp(-t * 0.4)
    out['nightmare_start'] = finish(buf)
    # nightmare_dawn: rising arpeggio
    buf = np.zeros(int(SR * 3))
    for i, f in enumerate([523, 659, 784, 1046]):
        place(buf, bell(f, 1.6, 3.0) * 0.8, i * 0.28)
    out['nightmare_dawn'] = finish(buf)
    # vote_ping
    buf = np.zeros(int(SR * 0.9))
    place(buf, bell(440, 0.8, 3.5), 0.0)
    place(buf, bell(330, 0.7, 3.5), 0.22)
    out['vote_ping'] = finish(buf)
    # heartbeat: thump-thump x3
    buf = np.zeros(int(SR * 2.6))
    for k in range(3):
        for off in (0.0, 0.26):
            t = t_axis(0.3)
            thump = np.sin(2 * np.pi * (60 - 25 * t / 0.3) * t) * np.exp(-t * 16)
            place(buf, thump, k * 0.85 + off)
    out['heartbeat'] = finish(buf)
    out['whisper'] = voice('whisper', 'death', 1.0, 11)
    out['whisper'] = np.concatenate([out['whisper'], voice('whisper', 'ambient', 0.8, 12)])
    # glitch
    n = int(SR * 0.7)
    hold = rng.integers(2, 30, n // 2 + 1)
    s = np.repeat(rng.normal(0, 1, len(hold)), hold)[:n]
    t = t_axis(0.7)
    gate = (np.sin(2 * np.pi * 17 * t) > 0).astype(float)
    out['glitch'] = finish(s * gate * np.exp(-t * 2) + 0.3 * osc(200 + 600 * rng.random() * (t > 0.3)))
    # wheel_tick: tiny click
    t = t_axis(0.07)
    out['wheel_tick'] = finish((bp(rng.normal(0, 1, len(t)), 2500, 3) + np.sin(2 * np.pi * 1800 * t)) * np.exp(-t * 60))
    # wheel_land: bright chord
    buf = np.zeros(int(SR * 1.2))
    for f in (523, 659, 784):
        place(buf, bell(f, 1.1, 3.0), 0.0)
    out['wheel_land'] = finish(buf)
    return out


def write_ogg(name, samples):
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, name + '.wav')
        wavfile.write(wav, SR, (np.clip(samples, -1, 1) * 32767).astype(np.int16))
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '2', '-ac', '1',
                        os.path.join(SND, name + '.ogg')], check=True)


def main():
    sounds_json = {}
    lang = {}
    verbs = {'ambient': 'growls', 'hurt': 'is hurt', 'death': 'dies', 'cast': 'unleashes an ability'}

    for cid, (display, vtype, pitch) in VOICES.items():
        lang['entity.nightmarenight.' + cid] = display
        for kind in KINDS:
            name = '%s_%s' % (cid, kind)
            write_ogg(name, voice(vtype, kind, pitch, sum(map(ord, name))))
            sounds_json[name] = {"sounds": ["nightmarenight:" + name], "subtitle": "subtitles.nightmarenight." + name}
            lang['subtitles.nightmarenight.' + name] = '%s %s' % (display, verbs[kind])

    subtitles = {'nightmare_start': 'A bell tolls', 'nightmare_dawn': 'Dawn chimes', 'vote_ping': 'A vote chimes',
                 'heartbeat': 'A heart beats', 'whisper': 'Something whispers', 'glitch': 'Reality glitches',
                 'wheel_tick': 'Wheel clicks', 'wheel_land': 'Wheel lands'}
    for name, samples in event_sounds().items():
        write_ogg(name, samples)
        sounds_json[name] = {"sounds": ["nightmarenight:" + name], "subtitle": "subtitles.nightmarenight." + name}
        lang['subtitles.nightmarenight.' + name] = subtitles[name]

    with open(os.path.join(ROOT, 'sounds.json'), 'w', encoding='utf-8') as f:
        json.dump(sounds_json, f, indent=1)
    with open(os.path.join(LANG, 'en_us.json'), 'w', encoding='utf-8') as f:
        json.dump(lang, f, indent=1, ensure_ascii=False)
    print('wrote', len(sounds_json), 'sounds')


if __name__ == '__main__':
    main()
