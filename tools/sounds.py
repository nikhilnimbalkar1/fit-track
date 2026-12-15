"""Writes the app's short UI sounds into app/src/main/res/raw as 16-bit mono WAV. Run from the repo root."""
import math, struct, wave, random, os

RATE = 44100
OUT = "app/src/main/res/raw"

def write(name, samples):
    peak = max(1e-9, max(abs(s) for s in samples))
    with wave.open(os.path.join(OUT, name + ".wav"), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s / peak * 0.9)) * 32767)) for s in samples))

def env(i, n, attack=0.003, decay=6.0):
    t = i / RATE
    a = min(1.0, t / attack) if attack > 0 else 1.0
    return a * math.exp(-decay * i / n)

def tone(freqs, ms, decay=5.0, attack=0.004, vol=1.0):
    n = int(RATE * ms / 1000)
    return [vol * env(i, n, attack, decay) * sum(math.sin(2 * math.pi * f * i / RATE) * g for f, g in freqs) for i in range(n)]

random.seed(7)
# Tick: a short, woody click (filtered noise burst plus a high partial).
n = int(RATE * 0.018)
lp = 0.0
tick = []
for i in range(n):
    lp += 0.35 * (random.uniform(-1, 1) - lp)
    tick.append(env(i, n, 0.0005, 9) * (0.7 * lp + 0.5 * math.sin(2 * math.pi * 2400 * i / RATE)))
write("tick", tick)
# Click: a soft UI tap.
write("click", tone([(1800, 0.6), (3600, 0.2)], 14, decay=10, attack=0.0008))
# Beep: countdown 3, 2, 1.
write("beep", tone([(880, 1.0), (1760, 0.15)], 130, decay=3.5))
# Go: rest or timer over, a bright two-note rise.
go = tone([(1046.5, 1.0), (2093, 0.15)], 120, decay=3) + tone([(1568, 1.0), (3136, 0.15)], 320, decay=4)
write("go", go)
# Done: a set logged, a gentle chime.
write("done", tone([(1318.5, 1.0), (1975.5, 0.5), (2637, 0.2)], 260, decay=5))
print("ok")
