# Drawing a staff in MS Paint

Two pictures per staff: a **front** view and a **side** view. The converter
(`python3 tools/drawing_to_model.py <name>`) turns them into a 3D model, a "skin" you can put on any staff
with `/staff skin <name>`. `crescent_front.png` and `crescent_side.png` here are a working example
(made by `tools/make_example_drawings.py`); open them side by side before drawing your own.

## The rules

1. **File names:** `<name>_front.png` and `<name>_side.png`, saved as **PNG** (not JPG, which smears colours).
   `<name>` is lowercase letters, digits and `_`.
2. **Upright staff.** The top of the head is at the top of the picture, the bottom of the shaft at the bottom.
3. **Same scale in both pictures.** Use the same canvas size and the same pixel size for the shaft. The
   converter trims empty rows above and below, so what matters is that the head's top and the shaft's bottom
   are at the same heights in both pictures. If they differ by more than a few percent, it warns you.
4. **Background:** leave it white (or any one flat colour), or make it transparent. Whatever colour is in the
   top-left corner counts as background. Do not use that colour for parts of the staff (use 250,250,250 for white
   parts). Holes, like the middle of a ring, show through as real holes.
5. **Centre line.** The shaft's middle, near the bottom of the picture, is the staff's axis. Draw the shaft
   centred in both pictures. The head may lean or be lopsided.
6. **Front picture** = the staff seen from the front. Its right side is the staff's right.
   **Side picture** = the staff seen from its right-hand side, so anything that sticks out toward the
   front of the staff points **left** in the side picture.
7. **Colours.** Flat colours work best (no gradients, no anti-aliasing: use the pencil or shape tools). Up to 64
   different colours are kept; more are merged. The front picture colours the faces you see from the front; the
   side picture colours the faces you see from the side.
8. **Animated gem:** paint it **pure magenta (255, 0, 255)** in whichever picture shows it. It becomes a glowing,
   pulsing gem. Its real colour is chosen when converting: `--gem 255,96,64`.

## How the shape is worked out

A spot is solid only if it is inside the outline in the front picture **and** inside the outline in the side
picture. That means the model is exactly as detailed as the two outlines. It cannot know about things neither
picture shows: a hollow inside, a groove only visible at an angle, or a shape that differs between the two
(a flat disc and a thin plate give a thin disc, which is usually what you want). If something looks wrong
in the preview, check that it is drawn in **both** pictures.

## Size and speed

`--length 24` (default) is the staff's length in model units (16 = one block). Models are capped at 400 parts
(`--max-elements`); a very detailed drawing is built from slightly coarser blocks to stay under that. The
converter prints the part count and writes a preview sheet to `docs/skins/<name>_preview.png` showing your
two drawings next to the model.

## Using it

```
python3 tools/drawing_to_model.py crescent      # convert one staff   (or: --all)
python3 tools/generate_assets.py                # re-writes the staff item definitions to include every skin
```
In game: hold a staff, `/staff skin crescent`, `/staff skin default` to go back.

A skin only changes how the staff looks. Stats, spell slots and mana still come from its tier.
