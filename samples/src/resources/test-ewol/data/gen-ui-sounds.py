#!/usr/bin/env python3
"""Generate the sounds of the Showcase's "Motion and sound" page (the sound-* keys of a theme).

Short mono 16-bit 22050 Hz WAVs, the same at each run, written next to this script:
  ui-click.wav   a dry click (a short noise burst over a 2 kHz tick), 25 ms
  ui-hover.wav   a soft high tick, 30 ms
  ui-open.wav    a rising two-note blip, 90 ms
  ui-close.wav   a falling two-note blip, 90 ms
  ui-error.wav   a low buzz in two pulses, 160 ms

Needs nothing but Python 3. Run: ./gen-ui-sounds.py
"""
import math
import os
import random
import struct
import wave

HERE = os.path.dirname(os.path.abspath(__file__))
RATE = 22050


def envelope(index, count, attack=0.002, release=0.5):
    """A fast attack then an exponential decay to silence at the end."""
    time = index / RATE
    rise = min(1.0, time / attack) if attack > 0 else 1.0
    fall = math.exp(-time / (count / RATE * release))
    tail = min(1.0, (count - index) / (RATE * 0.003))
    return rise * fall * tail


def tone(freq, seconds, volume=0.5, release=0.5, noise=0.0, seed=1):
    rng = random.Random(seed)
    count = int(RATE * seconds)
    out = []
    for index in range(count):
        value = math.sin(2 * math.pi * freq * index / RATE)
        if noise:
            value = value * (1 - noise) + (rng.random() * 2 - 1) * noise
        out.append(value * volume * envelope(index, count, release=release))
    return out


def concat(*parts):
    out = []
    for part in parts:
        out.extend(part)
    return out


def write(name, samples):
    path = os.path.join(HERE, name)
    with wave.open(path, "wb") as file:
        file.setnchannels(1)
        file.setsampwidth(2)
        file.setframerate(RATE)
        file.writeframes(b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32767)) for s in samples))
    print("wrote", path)


def main():
    write("ui-click.wav", tone(2000, 0.025, volume=0.6, release=0.25, noise=0.45, seed=7))
    write("ui-hover.wav", tone(3200, 0.030, volume=0.25, release=0.3))
    write("ui-open.wav", concat(tone(660, 0.045, volume=0.4), tone(990, 0.045, volume=0.4)))
    write("ui-close.wav", concat(tone(990, 0.045, volume=0.4), tone(660, 0.045, volume=0.4)))
    write("ui-error.wav", concat(tone(160, 0.07, volume=0.5, release=0.8, noise=0.2, seed=3), [0.0] * int(RATE * 0.02),
                                 tone(160, 0.07, volume=0.5, release=0.8, noise=0.2, seed=4)))


if __name__ == "__main__":
    main()
