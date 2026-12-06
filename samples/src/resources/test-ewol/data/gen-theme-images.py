#!/usr/bin/env python3
"""Generate the images of the Showcase's "Images" page (themes with images, CSS syntax).

Small procedural PNGs, the same at each run (fixed seeds), written next to this script:
  wood-frame.png       48x48, a wooden frame cut in nine at 16 (rivets in the corners, a dark panel in the middle)
  stone-button.png     48x48, a stone button cut at 14 (lit from the top left)
  stone-button-hover.png  the same, warmer, with a golden rim
  stone-button-down.png   the same, pressed (the light from the bottom right)
  stone-button-checked.png, stone-button-disabled.png  dark stones (gold rim, none) for a checked and a disabled
                       button of the medieval pack, its text kept readable
  parchment.png        64x64, a parchment cut at 20, its edge torn (transparent) and burnt
  pixel-frame.png      12x12, a pixel art frame cut at 4 (to draw with image-rendering: pixelated)
  stone-tile.png       32x32, cobbles that tile without seam
  wood-tile.png        32x32, planks that tile without seam

Needs Pillow. Run: ./gen-theme-images.py [FOLDER] (next to this script by default; the medieval theme pack takes
the same images: ./gen-theme-images.py ../theme/medieval/images)
"""
import math
import os
import random
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.abspath(sys.argv[1]) if len(sys.argv) > 1 else HERE


def clamp(value):
    return max(0, min(255, int(round(value))))


def mix(a, b, t):
    return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


class PeriodicNoise:
    """Value noise on a grid that wraps: an image of the period tiles without seam."""

    def __init__(self, seed, cells, period):
        rnd = random.Random(seed)
        self.cells = cells
        self.period = period
        self.grid = [[rnd.random() for _ in range(cells)] for _ in range(cells)]

    def __call__(self, x, y):
        fx = (x / self.period) * self.cells
        fy = (y / self.period) * self.cells
        x0 = int(math.floor(fx))
        y0 = int(math.floor(fy))
        tx = fx - x0
        ty = fy - y0
        tx = tx * tx * (3 - 2 * tx)
        ty = ty * ty * (3 - 2 * ty)
        c = self.cells
        v00 = self.grid[y0 % c][x0 % c]
        v10 = self.grid[y0 % c][(x0 + 1) % c]
        v01 = self.grid[(y0 + 1) % c][x0 % c]
        v11 = self.grid[(y0 + 1) % c][(x0 + 1) % c]
        return (v00 * (1 - tx) + v10 * tx) * (1 - ty) + (v01 * (1 - tx) + v11 * tx) * ty


def save(name, image):
    path = os.path.join(OUT, name)
    image.save(path, optimize=True)
    print("wrote", path, image.size)


def wood_color(along, across, noise, light=1.0):
    """Wood grain: rings across the board, bent by noise; along runs with the fibres."""
    dark = (96, 58, 30)
    pale = (170, 116, 66)
    # three rings per 16 pixels and a noise of period 16: the middle part of a side (16 pixels) tiles without seam
    ring = 0.5 + 0.5 * math.sin(across * 2 * math.pi * 3 / 16 + noise(along, across) * 7.0)
    ring = ring ** 2.2
    base = mix(dark, pale, 0.25 + 0.6 * ring)
    return tuple(clamp(channel * light) for channel in base)


def wood_frame():
    size, cut = 48, 16
    noise = PeriodicNoise(11, 3, cut)
    image = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            d_left, d_top, d_right, d_bottom = x, y, size - 1 - x, size - 1 - y
            d = min(d_left, d_top, d_right, d_bottom)
            if d < cut - 2:
                # the board of the nearest side: fibres along that side
                horizontal = min(d_top, d_bottom) <= min(d_left, d_right)
                along, across = (x, y) if horizontal else (y, x)
                light = 1.0
                if d == 0:
                    color = (40, 22, 10)
                else:
                    if d == 1:
                        light = 1.35
                    elif d >= cut - 4:
                        light = 0.7
                    color = wood_color(along, across, noise, light)
                # rivets in the corners
                for cx, cy in ((7, 7), (size - 8, 7), (7, size - 8), (size - 8, size - 8)):
                    r = math.hypot(x - cx, y - cy)
                    if r < 3.2:
                        shade = 1.0 - (r / 3.2) * 0.5
                        highlight = 1.0 if (x - cx) + (y - cy) < -1 else 0.0
                        color = mix((70, 70, 76), (220, 214, 200), shade * 0.6 + highlight * 0.4)
                    elif r < 4.0:
                        color = mix(color, (30, 18, 8), 0.6)
                image.putpixel((x, y), color + (255,))
            elif d < cut:
                image.putpixel((x, y), (36, 20, 9, 255))
            else:
                # the panel: dark wood, the grain along x
                color = wood_color(x, y, noise, 0.55)
                image.putpixel((x, y), color + (255,))
    save("wood-frame.png", image)


def stone_button(name, warm=0.0, rim=None, pressed=False, shade=0.0):
    size, cut = 48, 14
    noise = PeriodicNoise(23, 8, size)
    fine = PeriodicNoise(5, 16, size)
    image = Image.new("RGBA", (size, size))
    base = mix(mix((118, 118, 114), (150, 128, 96), warm), (30, 28, 26), shade)
    for y in range(size):
        for x in range(size):
            d_left, d_top, d_right, d_bottom = x, y, size - 1 - x, size - 1 - y
            d = min(d_left, d_top, d_right, d_bottom)
            grain = 0.82 + 0.25 * noise(x, y) + 0.12 * fine(x, y)
            color = tuple(clamp(channel * grain) for channel in base)
            if d == 0:
                color = (34, 32, 30)
            elif rim is not None and d <= 2:
                color = mix(rim, color, (d - 1) * 0.35)
            elif d < 5:
                # the bevel: lit sides and shaded sides
                lit = min(d_top, d_left) == d
                if pressed:
                    lit = not lit
                strength = (5 - d) / 4.0
                color = mix(color, (236, 232, 220) if lit else (42, 40, 38), 0.55 * strength)
            # a crack or two in the faces
            image.putpixel((x, y), color + (255,))
    save(name, image)


def parchment():
    size, cut = 64, 20
    noise = PeriodicNoise(41, 6, size)
    torn = PeriodicNoise(7, 12, size)
    image = Image.new("RGBA", (size, size))
    paper = (234, 216, 172)
    burnt = (128, 84, 40)
    for y in range(size):
        for x in range(size):
            d = min(x, y, size - 1 - x, size - 1 - y)
            edge = 1.0 + 3.0 * torn(x, y)
            if d < edge:
                image.putpixel((x, y), (0, 0, 0, 0))
                continue
            color = tuple(clamp(channel * (0.9 + 0.14 * noise(x, y))) for channel in paper)
            # burnt toward the torn edge
            heat = max(0.0, 1.0 - (d - edge) / 7.0)
            color = mix(color, burnt, heat * 0.8)
            alpha = 255 if d - edge >= 1 else 170
            image.putpixel((x, y), color + (alpha,))
    save("parchment.png", image)


def pixel_frame():
    # a pixel art frame: gold border, dark inside, a gem in each corner
    rows = [
        "KKKKKKKKKKKK",
        "KRGGGGGGGGRK",
        "KGYYYYYYYYGK",
        "KGYddddddYGK",
        "KGYdbbbbdYGK",
        "KGYdbbbbdYGK",
        "KGYdbbbbdYGK",
        "KGYdbbbbdYGK",
        "KGYddddddYGK",
        "KGYYYYYYYYGK",
        "KRGGGGGGGGRK",
        "KKKKKKKKKKKK",
    ]
    palette = {
        "K": (30, 20, 12, 255),
        "G": (196, 150, 52, 255),
        "Y": (240, 206, 96, 255),
        "R": (200, 40, 48, 255),
        "d": (60, 44, 30, 255),
        "b": (88, 66, 46, 255),
    }
    image = Image.new("RGBA", (12, 12))
    for y, row in enumerate(rows):
        for x, key in enumerate(row):
            image.putpixel((x, y), palette[key])
    save("pixel-frame.png", image)


def stone_tile():
    size = 32
    rnd = random.Random(3)
    seeds = [(rnd.uniform(0, size), rnd.uniform(0, size)) for _ in range(7)]
    tones = [rnd.uniform(0.8, 1.1) for _ in seeds]
    noise = PeriodicNoise(9, 8, size)
    image = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            distances = []
            for index, (sx, sy) in enumerate(seeds):
                dx = min(abs(x + 0.5 - sx), size - abs(x + 0.5 - sx))
                dy = min(abs(y + 0.5 - sy), size - abs(y + 0.5 - sy))
                distances.append((math.hypot(dx, dy), index))
            distances.sort()
            gap = distances[1][0] - distances[0][0]
            tone = tones[distances[0][1]] * (0.9 + 0.2 * noise(x, y))
            if gap < 1.2:
                color = (58, 56, 52)
            else:
                color = tuple(clamp(channel * tone) for channel in (132, 130, 124))
            image.putpixel((x, y), color + (255,))
    save("stone-tile.png", image)


def wood_tile():
    size = 32
    noise = PeriodicNoise(17, 4, size)
    image = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            plank = y // 8
            shift = (plank * 11) % size
            along = (x + shift) % size
            if y % 8 == 7 or (along == 0 and plank % 2 == 0) or (along == 16 and plank % 2 == 1):
                color = (54, 32, 16)
            else:
                # fibres along x; the rings wrap with the period of the plank
                ring = 0.5 + 0.5 * math.sin((y % 8) * 2 * math.pi / 8 * 2 + noise(along, y) * 6)
                color = mix((112, 70, 36), (176, 122, 70), 0.3 + 0.5 * ring)
            image.putpixel((x, y), color + (255,))
    save("wood-tile.png", image)


if __name__ == "__main__":
    wood_frame()
    stone_button("stone-button.png")
    stone_button("stone-button-hover.png", warm=0.35, rim=(232, 190, 84))
    stone_button("stone-button-down.png", warm=0.2, rim=(200, 160, 70), pressed=True)
    # dark stones, so that a gold or a muted text reads on them (contrast 4.5:1 on their mean color)
    stone_button("stone-button-checked.png", warm=0.35, rim=(232, 190, 84), shade=0.6)
    stone_button("stone-button-disabled.png", shade=0.55)
    parchment()
    pixel_frame()
    stone_tile()
    wood_tile()
