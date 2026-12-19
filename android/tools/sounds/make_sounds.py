"""Makes the app's three short sounds (res/raw/snd_*.wav): our own, no samples, no dependencies.

Run from android/:  python3 tools/sounds/make_sounds.py

right: two bright notes going up (a marimba-like ping), 0.32 s
wrong: two soft low notes going down, quieter, no buzz: "try again", never a telling-off, 0.34 s
done:  three notes up and a held fourth, for a finished chapter or word set, 0.75 s
Mono, 22050 Hz, 16-bit. Each note is a sine with a little of its octave, a 6 ms attack and an exponential fall,
so nothing clicks or rings.
"""
import math
import os
import struct
import wave

RATE = 22050
OUT = "app/src/main/res/raw"


def note(freq, start, length, gain, decay):
    """(start sample, samples) of one soft note."""
    n = int(length * RATE)
    attack = int(0.006 * RATE)
    out = []
    for i in range(n):
        t = i / RATE
        env = min(1.0, i / attack) * math.exp(-t * decay)
        tail = min(1.0, (n - i) / (0.01 * RATE))          # fade the last 10 ms to zero: no click at the cut
        s = math.sin(2 * math.pi * freq * t) + 0.25 * math.sin(4 * math.pi * freq * t)
        out.append(gain * env * tail * s / 1.25)
    return int(start * RATE), out


def render(name, notes, total):
    buf = [0.0] * int(total * RATE)
    for start, samples in notes:
        for i, v in enumerate(samples):
            if start + i < len(buf):
                buf[start + i] += v
    peak = max(abs(v) for v in buf) or 1.0
    scale = min(1.0, 0.89 / peak)                           # about -1 dBFS at most
    path = os.path.join(OUT, f"snd_{name}.wav")
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(v * scale * 32767)) for v in buf))
    print(path, os.path.getsize(path), "bytes")


def main():
    os.makedirs(OUT, exist_ok=True)
    # E6 then A6
    render("right", [note(1318.5, 0.0, 0.16, 0.8, 18), note(1760.0, 0.09, 0.23, 0.9, 14)], 0.32)
    # A4 then F4, softer (the volume in Sounds.kt is lower too)
    render("wrong", [note(440.0, 0.0, 0.17, 0.6, 12), note(349.2, 0.12, 0.22, 0.6, 11)], 0.34)
    # C6 E6 G6, then C7 held
    render("done", [note(1046.5, 0.0, 0.14, 0.7, 16), note(1318.5, 0.1, 0.14, 0.7, 16),
                    note(1568.0, 0.2, 0.14, 0.7, 16), note(2093.0, 0.3, 0.45, 0.8, 7)], 0.75)


if __name__ == "__main__":
    main()
