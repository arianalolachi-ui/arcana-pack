"""Texture of the blocks that spells put up: one tile of solid light. Needs Pillow. Run from anywhere."""
from pathlib import Path

from PIL import Image

OUT = (Path(__file__).resolve().parent.parent / "staves/src/main/resources/assets/arcana_staves/textures/block"
       / "passing_light.png")


def main():
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            shine = (x + y) % 11 in (0, 1)
            colour = (0x6E, 0x44, 0xB8) if edge == 0 else (0xE8, 0xD0, 0xFF) if edge == 1 or shine else (0xB4, 0x86, 0xF0)
            img.putpixel((x, y), (*colour, 255))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    img.save(OUT)
    print(f"wrote {OUT}")


if __name__ == "__main__":
    main()
