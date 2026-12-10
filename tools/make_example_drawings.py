#!/usr/bin/env python3
"""Draws the example staff "crescent" (front and side) into drawings/, the way you would in MS Paint.
Also a handy reference for what the converter expects. Needs Pillow."""
import os

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.normpath(os.path.join(HERE, "..", "drawings"))

WOOD = (112, 76, 46)
WRAP = (70, 46, 30)
GOLD = (232, 190, 64)
SILVER = (196, 204, 220)
GEM = (255, 0, 255)  # pure magenta = animated gem
RED = (200, 50, 60)
BG = (255, 255, 255)


def front():
    img = Image.new("RGB", (200, 440), BG)
    d = ImageDraw.Draw(img)
    cx = 100
    d.rectangle([cx - 11, 150, cx + 10, 430], fill=WOOD)             # shaft
    d.rectangle([cx - 11, 330, cx + 10, 366], fill=WRAP)             # grip wrap
    d.rectangle([cx - 17, 140, cx + 16, 156], fill=GOLD)             # collar
    d.ellipse([cx - 54, 40, cx + 54, 148], fill=SILVER)              # crescent: outer disc ...
    d.ellipse([cx - 40, 24, cx + 40, 104], fill=BG)                  # ... minus an inner disc
    d.ellipse([cx - 15, 90, cx + 15, 120], fill=GEM)                 # gem
    d.polygon([(cx + 10, 200), (cx + 48, 214), (cx + 10, 232)], fill=RED)   # pennant on the staff's right
    img.save(os.path.join(OUT, "crescent_front.png"))


def side():
    img = Image.new("RGB", (200, 440), BG)
    d = ImageDraw.Draw(img)
    cx = 100
    # the head's top in the side drawing must line up with the top of the front drawing's crescent tips
    top = Image.open(os.path.join(OUT, "crescent_front.png")).convert("RGB").point(
        lambda v: 255 - v).getbbox()[1]
    d.rectangle([cx - 11, 150, cx + 10, 430], fill=WOOD)
    d.rectangle([cx - 11, 330, cx + 10, 366], fill=WRAP)
    d.rectangle([cx - 17, 140, cx + 16, 156], fill=GOLD)
    d.rectangle([cx - 9, top, cx + 8, 148], fill=SILVER)              # the crescent is a thin plate
    d.ellipse([cx - 15, 90, cx + 15, 120], fill=GEM)                 # gem sticks out both ways
    d.rectangle([cx - 1, 205, cx + 1, 230], fill=RED)                # pennant is thin
    d.polygon([(cx - 11, 250), (cx - 11, 272), (cx - 48, 261)], fill=GOLD)  # spike pointing to the FRONT (left)
    img.save(os.path.join(OUT, "crescent_side.png"))


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    front()
    side()
    print("wrote drawings/crescent_front.png and crescent_side.png")
