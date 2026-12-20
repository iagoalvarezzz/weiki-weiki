"""Sintetiza los tonos de alarma integrados (composiciones propias, sin muestras externas).

Requiere numpy y ffmpeg con libvorbis.
  python3 tools/make_tones.py app/src/main/res/raw

Cada tono es un bucle sin cortes: el patrón se sintetiza tres veces seguidas y se guarda el
tramo central, de modo que la cola de reverberación del final continúa al volver a empezar.
Criterio: timbres brillantes y ritmo vivo (agradables, pero no de nana), notas por encima de
~400 Hz porque el altavoz del móvil apenas reproduce graves."""
import os, subprocess, sys, tempfile, wave
import numpy as np

SR = 44100

def hz(note):
    names = {"C": -9, "D": -7, "E": -5, "F": -4, "G": -2, "A": 0, "B": 2}
    n, rest = note[0], note[1:]
    acc = 0
    if rest.startswith("#"): acc, rest = 1, rest[1:]
    elif rest.startswith("b"): acc, rest = -1, rest[1:]
    semis = names[n] + acc + (int(rest) - 4) * 12
    return 440.0 * 2 ** (semis / 12)

def env(n, attack, decay):
    t = np.arange(n) / SR
    a = np.clip(t / attack, 0, 1)
    return a * np.exp(-t / decay)

def modal(f, dur, partials):
    """partials: (relación de frecuencia, amplitud, constante de caída en s)."""
    n = int(dur * SR); t = np.arange(n) / SR; out = np.zeros(n)
    for ratio, amp, dec in partials:
        if f * ratio < SR / 2.2:
            out += amp * np.sin(2 * np.pi * f * ratio * t) * env(n, 0.002, dec)
    return out

def marimba(f, dur=1.2):
    return modal(f, dur, [(1, 1.0, 0.35), (3.93, 0.35, 0.08), (9.2, 0.12, 0.03)])

def glock(f, dur=2.0):
    return modal(f, dur, [(1, 1.0, 0.9), (2.76, 0.45, 0.35), (5.40, 0.25, 0.15), (8.93, 0.12, 0.08)])

def kalimba(f, dur=1.4):
    x = modal(f, dur, [(1, 1.0, 0.55), (2.0, 0.08, 0.2), (5.95, 0.22, 0.05)])
    click = np.random.default_rng(int(f)).standard_normal(int(0.004 * SR)) * np.linspace(0.05, 0, int(0.004 * SR))
    x[:len(click)] += click
    return x

def epiano(f, dur=1.6):
    n = int(dur * SR); t = np.arange(n) / SR
    idx = 1.8 * np.exp(-t / 0.25)
    x = np.sin(2 * np.pi * f * t + idx * np.sin(2 * np.pi * f * t)) * env(n, 0.003, 0.6)
    x += 0.12 * np.sin(2 * np.pi * f * 14 * t) * env(n, 0.001, 0.02) if f * 14 < SR / 2.2 else 0
    return x

def beep(f, dur=0.105):
    n = int(dur * SR); t = np.arange(n) / SR
    x = np.sin(2 * np.pi * f * t) + 0.25 * np.sin(2 * np.pi * 2 * f * t) + 0.08 * np.sin(2 * np.pi * 3 * f * t)
    a = np.clip(t / 0.008, 0, 1) * np.clip((dur - t) / 0.03, 0, 1)
    return x * a

def render(events, length, voice):
    """events: (tiempo en s, nota o lista de notas, volumen)."""
    buf = np.zeros(int(length * 3 * SR) + SR * 3)
    for rep in range(3):
        for t0, notes, vol in events:
            for nt in (notes if isinstance(notes, list) else [notes]):
                s = voice(hz(nt)) * vol
                i = int((t0 + rep * length) * SR)
                buf[i:i + len(s)] += s
    return buf

def reverb(x, mix=0.18):
    out = x.copy()
    for d, g in ((0.0297, 0.7), (0.0371, 0.68), (0.0411, 0.66), (0.0437, 0.64)):
        k = int(d * SR); y = np.zeros_like(x)
        for i in range(0, len(x), k):  # filtro peine por bloques de un retardo
            j = min(i + k, len(x))
            y[i:j] = x[i:j] + (g * y[i - k:j - k] if i >= k else 0)
        out += mix * y / 4
    return out

def finish(buf, length):
    seg = buf[int(length * SR): int(2 * length * SR)]
    seg = seg - seg.mean()
    # Igualar sonoridad (RMS) entre tonos: -12 dBFS, fuerte como un tono de alarma comercial.
    # Los picos que pasen de -1 dBFS se bajan con un limitador suave (ganancia que sigue a la
    # envolvente de picos, con 5 ms de anticipación y 60 ms de recuperación), no recortándolos.
    seg *= 10 ** (-12 / 20) / np.sqrt(np.mean(seg ** 2))
    ceiling = 10 ** (-1 / 20)
    look = int(0.005 * SR)
    n = len(seg)
    ext = np.concatenate([seg, seg[:look]])  # circular: el bucle sigue siendo continuo
    gain = np.minimum(1.0, ceiling / np.maximum(np.abs(ext), 1e-9))
    # Mínimo de la ganancia en los próximos 5 ms y media móvil de 5 ms: la ganancia baja en
    # rampa y llega justo a tiempo al pico, sin escalones (que se oirían como clics).
    gmin = np.array([gain[i:i + look].min() for i in range(n)])
    padded = np.concatenate([gmin[-look + 1:], gmin])
    att = np.convolve(padded, np.ones(look) / look, mode="valid")
    rel = np.exp(-1 / (0.06 * SR)); g = np.empty(n); cur = att.min()
    for _ in range(2):  # dos vueltas para que el arranque del bucle herede el estado del final
        for i in range(n):
            cur = att[i] if att[i] < cur else rel * cur + (1 - rel) * att[i]
            g[i] = cur
    seg = seg * g
    return np.clip(seg, -ceiling, ceiling)

def bars(pattern, step):
    return [(i * step, n, v) for i, (n, v) in enumerate(pattern) if n]

TONES = {}

# 1. Marimba: arpegio de pentatónica que sube, 8 corcheas por compás a 138 ppm.
s = 60 / 138 / 2
p = [("C5", 1), ("E5", .8), ("G5", .9), ("A5", .8), ("G5", .9), ("E5", .7), ("D5", .8), ("G5", .9),
     ("C5", 1), ("E5", .8), ("G5", .9), ("C6", 1), ("A5", .8), ("G5", .8), ("E5", .7), (None, 0)]
TONES["tone_marimba"] = (bars(p, s), 16 * s, marimba)

# 2. Campanitas: llamada y respuesta en semicorcheas, en Sol.
s = 60 / 126 / 4
p = [("G5", 1), ("B5", .7), ("D6", .8), ("G6", 1), (None, 0), (None, 0), ("D6", .7), (None, 0),
     ("E6", .9), ("D6", .7), ("B5", .7), ("D6", .9), (None, 0), (None, 0), (None, 0), (None, 0),
     ("G5", 1), ("B5", .7), ("D6", .8), ("G6", 1), (None, 0), (None, 0), ("A6", .8), (None, 0),
     ("G6", 1), (None, 0), (None, 0), (None, 0), (None, 0), (None, 0), (None, 0), (None, 0)]
TONES["tone_campanitas"] = (bars(p, s), 32 * s, glock)

# 3. Kalimba: melodía con síncopa en Re.
s = 60 / 120 / 4
p = [("D5", 1), (None, 0), ("F#5", .8), ("A5", .9), (None, 0), ("B5", .8), ("A5", .7), (None, 0),
     ("F#5", .8), (None, 0), ("E5", .7), ("D5", .9), (None, 0), ("A5", .8), (None, 0), (None, 0),
     ("D5", 1), (None, 0), ("F#5", .8), ("A5", .9), (None, 0), ("D6", 1), ("B5", .8), (None, 0),
     ("A5", .9), (None, 0), ("F#5", .7), ("A5", .9), (None, 0), (None, 0), (None, 0), (None, 0)]
TONES["tone_kalimba"] = (bars(p, s), 32 * s, kalimba)

# 4. Piano eléctrico: acordes partidos que suben (I-V-vi-IV en Do, una octava alta).
s = 60 / 132 / 2
seq = []
for root in (["C5", "E5", "G5"], ["B4", "D5", "G5"], ["C5", "E5", "A5"], ["C5", "F5", "A5"]):
    seq += [(root[0], .8), (root[1], .7), (root[2], .8), (root, .6)]
TONES["tone_piano"] = (bars(seq, s), 16 * s, epiano)

# 5. Digital: pitidos suaves en grupos de dos y cuatro, como un despertador de mesa amable.
s = 0.12
p = [("A5", 1), ("A5", 1), (None, 0), (None, 0), (None, 0), (None, 0),
     ("A5", 1), ("A5", 1), (None, 0), (None, 0), (None, 0), (None, 0),
     ("C#6", 1), ("C#6", 1), ("C#6", 1), ("C#6", 1), (None, 0), (None, 0),
     (None, 0), (None, 0), (None, 0), (None, 0), (None, 0), (None, 0)]
TONES["tone_digital"] = ([(i * s, n, v) for i, (n, v) in enumerate(p) if n], len(p) * s, beep)

if __name__ == "__main__":
    out = sys.argv[1]
    for name, (events, length, voice) in TONES.items():
        seg = finish(reverb(render(events, length, voice)), length)
        with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
            with wave.open(tmp.name, "wb") as w:
                w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
                w.writeframes((np.clip(seg, -1, 1) * 32767).astype("<i2").tobytes())
            subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", tmp.name, "-c:a", "libvorbis", "-q:a", "5",
                            "-metadata", "ANDROID_LOOP=true", os.path.join(out, name + ".ogg")], check=True)
            os.unlink(tmp.name)
        jump = abs(seg[0] - seg[-1])
        rms = 20 * np.log10(np.sqrt(np.mean(seg ** 2)))
        print(f"{name}: {length:.2f} s, RMS {rms:.1f} dBFS, pico {20*np.log10(np.max(np.abs(seg))):.1f} dBFS")
